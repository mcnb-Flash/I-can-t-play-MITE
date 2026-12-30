package name.icpm.feature.entityattributes;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;

/**
 * R196 地基机制④：生物属性（applyEntityAttributes 真值覆写）。
 *
 * <p>判决源：R196 反编译 {@code net/minecraft/src/Entity*.java} 的 {@code applyEntityAttributes()}。
 * 经沿继承链合并（子类覆盖父类）得到 R196 的【有效终值】。权威结论：R196 仅对以下实体做【显式覆写】，
 * 其余实体继承默认（maxHealth=20 / movementSpeed=0.7 / attackDamage=2 / followRange：EntityMob=32，其它=16；
 * 注 R196 默认 movementSpeed 基值 0.7，源码里 0.1 仅限 !isAIEnabled 分支，1.12.2 无此概念故忽略）。
 *
 * <p>R196 显式覆写（1.12.2 对应类）：
 * <ul>
 *   <li>EntityZombie（含 PigZombie/Husk 等子类，R196 即继承）：followRange=40, movementSpeed=0.23, attackDamage=5</li>
 *   <li>EntitySkeleton（含 Stray/WitherSkeleton）：maxHealth=6, movementSpeed=0.3, attackDamage=4</li>
 *   <li>EntitySpider / EntityCaveSpider（R196 EntityArachnid）：maxHealth=12, movementSpeed=1.0, followRange=28, attackDamage=4</li>
 *   <li>EntityCow：maxHealth=20</li>
 *   <li>EntityWolf：movementSpeed=0.4, maxHealth=tamed?12:8, attackDamage=3, followRange=tamed?32:16</li>
 *   <li>EntityHorse：maxHealth=53, movementSpeed=0.225（horseJumpStrength 已由 1.12.2 注册）</li>
 * </ul>
 *
 * <p>平台口径（记录取舍，非跳过）：
 *  - 攻击/护甲等 R196 未显式覆盖的属性（如僵尸护甲、蜘蛛 attackDamage 在 1.12.2 无对应属性注册），
 *    保留 1.12.2 原值；{@code setAttr} 以 {@code getAttributeInstance!=null} 守卫，未注册属性自动跳过不崩。
 *  - R196 动物（猪/羊/鸡/村民…）的 movementSpeed 实际是默认 0.7（R196 不显式设），与 1.12.2 显式 0.2 不同；
 *    本次未对所有动物做「速度归 0.7」的扫荡式覆写，留待用户决定是否扩展。
 *  - 玩家由 {@code ICPMHealthHooks}（ASM retModify）单独处理，此处直接跳过。
 */
public final class ICPMEntityAttributes {

    private ICPMEntityAttributes() {
    }

    /** 应用 R196 生物属性到实体（在 applyEntityAttributes 之后调用，覆盖原版基值）。 */
    public static void apply(EntityLivingBase entity) {
        if (entity instanceof EntityPlayer) {
            return; // 玩家血量上限由 ICPMHealthHooks（ASM）处理
        }

        if (entity instanceof EntityZombie) {
            // R196：followRange=40, movementSpeed=0.23, attackDamage=5（maxHealth 取默认 20）
            setAttr(entity, SharedMonsterAttributes.FOLLOW_RANGE, 40.0);
            setAttr(entity, SharedMonsterAttributes.MOVEMENT_SPEED, 0.23);
            setAttr(entity, SharedMonsterAttributes.ATTACK_DAMAGE, 5.0);
        } else if (entity instanceof EntitySkeleton) {
            // R196：maxHealth=6, movementSpeed=0.3, attackDamage=4
            setAttr(entity, SharedMonsterAttributes.MAX_HEALTH, 6.0);
            setAttr(entity, SharedMonsterAttributes.MOVEMENT_SPEED, 0.3);
            setAttr(entity, SharedMonsterAttributes.ATTACK_DAMAGE, 4.0);
        } else if (entity instanceof EntitySpider) {
            // R196 EntityArachnid：maxHealth=12, movementSpeed=1.0, followRange=28, attackDamage=4
            setAttr(entity, SharedMonsterAttributes.MAX_HEALTH, 12.0);
            setAttr(entity, SharedMonsterAttributes.MOVEMENT_SPEED, 1.0);
            setAttr(entity, SharedMonsterAttributes.FOLLOW_RANGE, 28.0);
            setAttr(entity, SharedMonsterAttributes.ATTACK_DAMAGE, 4.0); // 1.12.2 蜘蛛无此属性时守卫跳过
        } else if (entity instanceof EntityWolf) {
            // R196 EntityWolf：movementSpeed=0.4, attackDamage=3, maxHealth/followRange 按驯服态
            EntityWolf wolf = (EntityWolf) entity;
            setAttr(entity, SharedMonsterAttributes.MOVEMENT_SPEED, 0.4);
            setAttr(entity, SharedMonsterAttributes.ATTACK_DAMAGE, 3.0);
            setAttr(entity, SharedMonsterAttributes.MAX_HEALTH, wolf.isTamed() ? 12.0 : 8.0);
            setAttr(entity, SharedMonsterAttributes.FOLLOW_RANGE, wolf.isTamed() ? 32.0 : 16.0);
        } else if (entity instanceof EntityHorse) {
            // R196 EntityHorse：maxHealth=53, movementSpeed=0.225
            setAttr(entity, SharedMonsterAttributes.MAX_HEALTH, 53.0);
            setAttr(entity, SharedMonsterAttributes.MOVEMENT_SPEED, 0.225);
        } else if (entity instanceof EntityCow) {
            // R196 EntityCow：maxHealth=20（1.12.2 原版 10 → 覆写为 MITE 值）
            setAttr(entity, SharedMonsterAttributes.MAX_HEALTH, 20.0);
        }
    }

    /**
     * 安全设置属性基值：仅当该属性已在实体上注册时设置，避免 Unknown attribute 崩溃。
     *（R196 同款属性在 1.12.2 不一定注册，例如蜘蛛无 ATTACK_DAMAGE、动物无 ATTACK_DAMAGE。）
     */
    private static void setAttr(EntityLivingBase entity, IAttribute attribute, double value) {
        IAttributeInstance instance = entity.getAttributeMap().getAttributeInstance(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }
}
