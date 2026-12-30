package name.icpm.feature.fall;

import net.minecraft.block.Block;
import net.minecraft.block.BlockGlass;
import net.minecraft.block.BlockStainedGlass;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;

/**
 * ICPM 脆弱落地（R196 忠实移植）。
 *
 * <p><b>R196 判决源</b>（1.6.4-MITE decompile，EntityLivingBase.java:1013-1018）：
 * <pre>
 * if (damage_before_cushioning &gt; 4.0f &amp;&amp; !worldObj.isRemote &amp;&amp; block_landed_on_info != null
 *     &amp;&amp; (block_landed_on_info.block == Block.glass
 *         || (block_landed_on_info.block == Block.blockSnow
 *             &amp;&amp; worldObj.isAirOrPassableBlock(x, y - 1, z, true))) {
 *     worldObj.destroyBlock(new BlockBreakInfo(...).setCollidedWith(this), true);   // 掉落 = true
 *     if (damage &gt; 5.0f) {
 *         damage = 5.0f;
 *     }
 * }
 * ...
 * if (damage &gt;= 1.0f) {
 *     if (damage &gt;= getMaxHealth() * 0.5f) { has_taken_massive_fall_damage = true; }
 *     this.attackEntityFrom(new Damage(DamageSource.fall, damage));
 * }
 * </pre>
 *
 * <p><b>R196 规则要点</b>：
 * <ol>
 *   <li>触发门槛：<b>减伤前</b>的摔落伤害 &gt; 4.0（1.12.2 传入 attackEntityFrom 的即为减伤前值）；</li>
 *   <li>易碎方块 = <b>玻璃</b>（1.6.4 的 Block.glass 含所有染色变体）
 *       或 <b>雪块</b>（且雪块下方必须是「空气或非固体方块」）；<b>不含玻璃板</b>；</li>
 *   <li>效果：砸碎该方块（<b>产生掉落</b>，R196 用 destroyBlock(info, true)），
 *       并把摔落伤害封顶到 <b>5.0</b>。</li>
 * </ol>
 *
 * <p><b>1.12.2 平台差异与实现口径</b>：1.12.2 没有 {@code calculateFallDamage}，
 * 摔落伤害在 {@code EntityLivingBase.fall(FF)V} 内算好后直接以
 * {@code attackEntityFrom(DamageSource.FALL, amount)} 施加；且 {@code EntityPlayer}
 * <b>覆写了</b> {@code fall} 与 {@code attackEntityFrom}（精确类名索引 → 钩子挂基类对玩家无效）。
 * 故本实现用 <b>CALL_REDIRECT</b> 改写 {@code EntityLivingBase.fall} 内部的那次
 * {@code attackEntityFrom} 调用：玩家经 {@code EntityPlayer.fall → super.fall} 同样命中该调用点，
 * 一处改动即覆盖玩家与生物。
 *
 * <p>钩子内调用 {@code self.attackEntityFrom(...)} 而非原方法——该调用点位于钩子方法体内，
 * 不在被重定向的 {@code fall} 内，故不会递归。
 */
public final class ICPMFragileLandingHooks {

    /** R196：减伤前伤害大于该值才触发脆弱落地 */
    public static final float TRIGGER_THRESHOLD = 4.0F;

    /** R196：脆弱方块上的摔落伤害上限 */
    public static final float FALL_CAP_ON_FRAGILE = 5.0F;

    private ICPMFragileLandingHooks() {
    }

    /**
     * 钩子（CALL_REDIRECT，注入 {@code EntityLivingBase.fall(FF)V} 内对
     * {@code attackEntityFrom(DamageSource,F)Z} 的调用）：
     * {@code (实例, 原参数...) -> 原返回值}
     */
    public static boolean onFallAttack(EntityLivingBase self, DamageSource source, float amount) {
        if (self != null && source == DamageSource.FALL && amount > TRIGGER_THRESHOLD
                && self.world != null) {
            BlockPos landed = self.getPosition().down();
            if (isFragileLanding(self.world, landed)) {
                // R196：方块被砸碎（产生掉落）
                self.world.destroyBlock(landed, true);
                if (amount > FALL_CAP_ON_FRAGILE) {
                    amount = FALL_CAP_ON_FRAGILE;
                }
            }
        }
        // 走原版扣血（此处不在被重定向的 fall() 内 → 无递归）
        return self.attackEntityFrom(source, amount);
    }

    /**
     * R196 易碎落地判定：
     * 玻璃（1.6.4 的 Block.glass 含染色变体 → 1.12.2 为 BlockGlass + BlockStainedGlass）；
     * 或雪块，且雪块下方为「空气或非固体方块」（R196 isAirOrPassableBlock(..., true)）。
     */
    public static boolean isFragileLanding(net.minecraft.world.World world, BlockPos landed) {
        if (world == null || landed == null) {
            return false;
        }
        IBlockState state = world.getBlockState(landed);
        Block block = state.getBlock();
        if (!isFragile(block)) {
            return false;
        }
        if (block != Blocks.SNOW) {
            // 玻璃无附加条件
            return true;
        }
        // 雪块：下方必须是空气或非固体方块（R196 isAirOrPassableBlock(x, y-1, z, true)）
        // R196 的 Block.isSolid(world,x,y,z) 实为「材质是否固体」→ 1.12.2 对应 Material.isSolid()
        BlockPos under = landed.down();
        IBlockState underState = world.getBlockState(under);
        return !underState.getMaterial().isSolid();
    }

    /** R196 易碎方块判定：玻璃（含染色）/ 雪块（不含玻璃板） */
    public static boolean isFragile(Block block) {
        if (block == null) {
            return false;
        }
        if (block instanceof BlockGlass || block instanceof BlockStainedGlass) {
            return true;
        }
        // 1.12.2：Blocks.SNOW = 雪块（Blocks.SNOW_LAYER 是薄雪层，R196 无此物）
        return block == Blocks.SNOW;
    }
}
