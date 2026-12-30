package name.icpm.feature.mob;

import java.util.Iterator;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;
import net.minecraftforge.event.ForgeEventFactory;

/**
 * ICPM 苦力怕爆炸双半径（R196 {@code EntityCreeper.java:127-132} 忠实移植）。
 *
 * <p><b>R196 判决源</b>（1.6.4-MITE decompile）：
 * <pre>
 * float explosion_size_vs_blocks          = this.explosionRadius * 0.715f;
 * float explosion_size_vs_living_entities = this.explosionRadius * 1.1f;
 * if (this.getPowered()) {   // 充能苦力怕：两侧再 ×2
 *     worldObj.createExplosion(this, x, y, z, explosion_size_vs_blocks * 2.0f, explosion_size_vs_living_entities * 2.0f, var2);
 * } else {
 *     worldObj.createExplosion(this, x, y, z, explosion_size_vs_blocks, explosion_size_vs_living_entities, var2);
 * }
 * </pre>
 * 即 R196 对苦力怕爆炸有<b>双半径</b>：对方块 ×0.715、对生物 ×1.1（充能时再 ×2）。
 * R196 的 {@code Explosion} 类确有对应两字段（{@code explosion_size_vs_blocks} /
 * {@code explosion_size_vs_living_entities}）：前者参与方块破坏射线，后者参与实体伤害
 * （{@code effective_explosion_size_vs_entities = living * 4.0f}）。
 *
 * <p><b>1.12.2 平台口径（与 1.20.1 / 1.21.11 两树一致）</b>：
 * 1.12.2 的 {@code Explosion} 只有<b>单一</b> {@code private final float size} 字段，
 * 它同时驱动「方块破坏射线」与「实体伤害」，无法像 R196 那样直接写两个半径。
 * 因此按另两树已收工的同一口径落地：
 * <ul>
 *   <li><b>实体伤害半径</b>：{@code size = vanillaRadius × 1.1}（整个 Explosion 用这个 size，
 *       实体 AABB 范围与伤害强度随之 ×1.1）；</li>
 *   <li><b>方块破坏半径</b>：收集完受影响方块后，按「方块中心到爆炸中心的距离
 *       ≤ vanillaRadius × 0.715」裁剪（即 1.20.1 树 {@code shouldBlockExplode} 的球心距裁剪）。</li>
 * </ul>
 * 其中 {@code vanillaRadius} 取 1.12.2 原版苦力怕传入值（普通 3、充能 6，充能 ×2 由
 * 原版 {@code explode()} 负责），与 1.20.1 / 1.21.11 树「以各平台原版爆炸半径为基准」的
 * 口径一致；R196 的绝对数值（1.6.4 尺度，{@code explosionRadius = 1.0f}）不可跨版本照搬，
 * 只取其<b>相对倍率</b>（方块 0.715 / 实体 1.1）。
 *
 * <p><b>跨版本结构系数说明</b>：R196 的 {@code Explosion} 内部实体 AABB 半宽是
 * {@code explosion_size_vs_living_entities × 4.0f}（1.6.4 平台内部系数），
 * 而 1.12.2 的实体 AABB 半宽是 {@code size + 1}（原版结构）。两者不可逐字照搬，
 * 故此处只施加 R196 的<b>相对倍率</b>（实体 ×1.1），这与 1.20.1 / 1.21.11 两树的做法相同。
 *
 * <p><b>1.12.2 API 事实（javap -c 实证，修正旧实现的两个错误）</b>：
 * <ol>
 *   <li>{@code World.createExplosion(Entity,DDDFZ)} 的<b>最后一个 boolean 是
 *       {@code damagesTerrain}</b>（原版 {@code createExplosion} 内部固定
 *       {@code causesFire=false}），<b>不是</b> smoking。旧实现把它当 smoking 传给
 *       {@code newExplosion} 并把 {@code damagesTerrain} 写死 {@code false}，
 *       导致苦力怕爆炸<b>完全不破坏方块</b>（{@code Explosion.doExplosionB} 里
 *       {@code getfield damagesTerrain} 门控方块破坏），且会错误地点燃火焰。
 *       本实现按实证语义正确转发。</li>
 *   <li>{@code Explosion.getAffectedBlockPositions()} 返回<b>活字段</b>
 *       （字节码 {@code getfield affectedBlockPositions → areturn}），
 *       因此可在 {@code doExplosionA}（收集）与 {@code doExplosionB}（破坏）之间
 *       用 {@code iterator().remove()} 裁剪，实现 R196 的方块侧独立半径。</li>
 *   <li>为在 doExplosionA（收集方块）与 doExplosionB（破坏方块 + 实体伤害）之间插入裁剪，
 *       本钩子自行构造 {@code Explosion} 并逐步驱动，与原版 {@code World.newExplosion}
 *       的流程逐行等价（含 {@code ForgeEventFactory.onExplosionStart} 取消检查、
 *       {@code doExplosionA()}、{@code doExplosionB(true)}）。</li>
 * </ol>
 *
 * <p><b>接线</b>：既有 ASM {@code CALL_REDIRECT} 把 {@code EntityCreeper.explode()} 内的
 * {@code World.createExplosion(Entity,DDDFZ)} 调用替换为本钩子（{@code ICPMHooks} 已注册，
 * 勿重复加 Mixin）。
 */
public final class ICPMCreeperHooks {

    /** R196：对方块的爆炸半径倍率（已落地：方块集合按此半径裁剪） */
    public static final float BLOCK_RADIUS_FACTOR = 0.715F;

    /** R196：对生物的爆炸半径倍率（已落地：Explosion.size = vanilla × 1.1） */
    public static final float ENTITY_RADIUS_FACTOR = 1.1F;

    private ICPMCreeperHooks() {
    }

    /**
     * 钩子（CALL_REDIRECT，注入 EntityCreeper.explode() 内的 World.createExplosion 调用）：
     * {@code (World 实例, Entity, double, double, double, float vanillaRadius, boolean damagesTerrain) -> Explosion}
     *
     * @param vanillaRadius 原版苦力怕爆炸半径（普通 3、充能 6）
     * @param damagesTerrain 原版 createExplosion 的末位 boolean（= mobGriefing），决定是否破坏方块
     */
    public static Explosion onCreateExplosion(World world, Entity source, double x, double y, double z,
                                              float vanillaRadius, boolean damagesTerrain) {
        // 非苦力怕来源：与原版 createExplosion 等价（causesFire=false，damagesTerrain 透传）。
        if (!(source instanceof EntityCreeper)) {
            return world.newExplosion(source, x, y, z, vanillaRadius, false, damagesTerrain);
        }

        float entityRadius = vanillaRadius * ENTITY_RADIUS_FACTOR;   // R196：生物侧 ×1.1
        float blockRadius = vanillaRadius * BLOCK_RADIUS_FACTOR;     // R196：方块侧 ×0.715

        // R196 EntityInfernalCreeper.java:23（explosionRadius *= 2.0f）
        // 与 Explosion.java:114（InfernalCreeper / Netherspawn 爆炸 isFlaming = true）。
        // 本端以各平台原版半径为基准（见类注释），故在此叠加 ×2 相对倍率；
        // causesFire 直接传进 Explosion 构造器（1.12.2 第 7 参，javap 实证）。
        boolean infernal = source instanceof name.icpm.feature.mob.creeper.EntityInfernalCreeper
                || source instanceof name.icpm.feature.mob.silverfish.EntityNetherspawn;
        if (infernal) {
            entityRadius *= 2.0F;
            blockRadius *= 2.0F;
        }

        Explosion explosion = new Explosion(world, source, x, y, z, entityRadius, infernal, damagesTerrain);
        // 原版 World.newExplosion 的取消检查（返回 true = 阻止爆炸）。
        if (ForgeEventFactory.onExplosionStart(world, explosion)) {
            return explosion;
        }
        explosion.doExplosionA();                     // 收集受影响方块 + 计算实体伤害范围
        trimAffectedBlocks(explosion, blockRadius);   // R196：方块破坏半径收窄到 ×0.715
        explosion.doExplosionB(true);                 // 破坏方块 + 实体伤害 + 声音/粒子
        return explosion;
    }

    /**
     * 把受影响方块集合裁剪到「方块中心到爆炸中心距离 ≤ blockRadius」。
     * （与 1.20.1 树 {@code IcpmCreeperExplosionCalculator.shouldBlockExplode} 的球心距裁剪同构。）
     *
     * @return 被裁掉的方块数量（自检用）
     */
    public static int trimAffectedBlocks(Explosion explosion, float blockRadius) {
        List<BlockPos> positions = explosion.getAffectedBlockPositions();
        if (positions == null || positions.isEmpty()) {
            return 0;
        }
        Vec3d center = explosion.getPosition();
        double limitSq = (double) blockRadius * (double) blockRadius;
        int removed = 0;
        Iterator<BlockPos> it = positions.iterator();
        while (it.hasNext()) {
            BlockPos pos = it.next();
            double dx = pos.getX() + 0.5D - center.x;
            double dy = pos.getY() + 0.5D - center.y;
            double dz = pos.getZ() + 0.5D - center.z;
            if (dx * dx + dy * dy + dz * dz > limitSq) {
                it.remove();
                removed++;
            }
        }
        return removed;
    }

    /** R196 倍率（自检用） */
    public static float getBlockRadiusFactor() {
        return BLOCK_RADIUS_FACTOR;
    }

    public static float getEntityRadiusFactor() {
        return ENTITY_RADIUS_FACTOR;
    }
}
