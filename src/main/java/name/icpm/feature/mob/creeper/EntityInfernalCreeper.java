package name.icpm.feature.mob.creeper;

import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

/**
 * R196 {@code EntityInfernalCreeper}（地狱爬行者，{@code EntityInfernalCreeper.java:1-62}）
 * 的 1.12.2 移植。
 *
 * <p>逐条对照：</p>
 * <ul>
 *   <li>{@code :20-24} 构造按 {@code getScale()} 缩放体型并把 {@code explosionRadius *= 2}；
 *       R196 {@code EntityLivingBase.getScale()} 返回 1.0（{@code :2220-2222}），故体型不变，
 *       爆炸半径翻倍落到 {@link name.icpm.feature.mob.ICPMCreeperHooks} 的分支里；</li>
 *   <li>{@code :27-30} {@code getNaturalDefense} = 基类 + 2（仅对不 bypassMundaneArmor 的伤害），
 *       落 {@code ICPMArmorValueHooks.getTotalProtection}；</li>
 *   <li>{@code :32-48} 火药掉落：{@code rand(4)}，为 0 则改 {@code rand(3)}，
 *       有抢夺加 {@code rand(looting+1)}，非玩家击杀再减 {@code rand(n+1)}，逐个掉落；</li>
 *   <li>{@code :50-52} 碎片粒子 {@code Item.fragsInfernalCreeper}（平台无对应物品，见取舍）；</li>
 *   <li>{@code :54-62} 不怕火/岩浆、经验 ×3。</li>
 * </ul>
 *
 * <p>另有两条不在本类里的 R196 行为，已各自接线：</p>
 * <ul>
 *   <li>{@code Explosion.doExplosionA():114} —— 地狱爬行者 / Netherspawn 爆炸带火，
 *       在 {@code ICPMCreeperHooks.onCreateExplosion} 里以 {@code causesFire=true} 表达；</li>
 *   <li>{@code EntityAICreeperSwell:40,68} —— 起爆判定距离翻倍（16→36 / 触发距离 ×2），
 *       见 {@code ICPMAICreeperSwellMixin}。</li>
 * </ul>
 *
 * <p><b>平台取舍</b>：{@code getFragParticle()} 用的 {@code Item.fragsInfernalCreeper}
 * 是 MITE 独有的碎片物品，1.12.2 侧尚未移植该物品，故碎片粒子不生成（记录口径，不编造替代品）。</p>
 */
public class EntityInfernalCreeper extends EntityCreeper
        implements name.icpm.feature.armor.ICPMNaturalDefense {

    public EntityInfernalCreeper(World world) {
        super(world);
    }

    /** R196 体型缩放系数（{@code EntityLivingBase.getScale()} = 1.0）。 */
    public static float getScale() {
        return 1.0F;
    }

    /** R196 {@code :27-30} 自然防御 +2 由 {@code ICPMArmorValueHooks.getTotalProtection} 施加。 */
    public float getNaturalDefenseBonus(DamageSource source) {
        if (source == null || source.isUnblockable() || source.isDamageAbsolute()) {
            return 0.0F;
        }
        return 2.0F;
    }

    /** R196 {@code :32-48}：火药数量按抢夺与非玩家击杀二次随机。 */
    @Override
    protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
        int numDrops = this.rand.nextInt(4);
        if (numDrops == 0) {
            numDrops = this.rand.nextInt(3);
        }
        if (lootingModifier > 0) {
            numDrops += this.rand.nextInt(lootingModifier + 1);
        }
        if (numDrops > 0 && !wasRecentlyHit) {
            numDrops -= this.rand.nextInt(numDrops + 1);
        }
        for (int i = 0; i < numDrops; ++i) {
            this.dropItem(Items.GUNPOWDER, 1);
        }
    }

    /** 关掉原版爬行者 loot table，避免与 R196 的火药规则重复掉落。 */
    @Override
    protected ResourceLocation getLootTable() {
        return null;
    }

    /** R196 {@code isHarmedByFire/Lava} = false。 */
    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (source != null && source.isFireDamage()) {
            return false;
        }
        return super.attackEntityFrom(source, amount);
    }

    @Override
    public void onLivingUpdate() {
        if (this.isBurning()) {
            this.extinguish();
        }
        super.onLivingUpdate();
    }

    /** R196 {@code getExperienceValue()} × 3。 */
    @Override
    public int getExperiencePoints(EntityPlayer player) {
        return super.getExperiencePoints(player) * 3;
    }
}
