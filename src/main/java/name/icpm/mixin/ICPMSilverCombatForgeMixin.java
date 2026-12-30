package name.icpm.mixin;

import name.icpm.item.ICPMSilverArmor;
import name.icpm.item.ICPMToolProperties;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/**
 * ICPM 银制工具 / 钝器特攻 Mixin（R196 对齐 · Forge 1.20.1）。
 *
 * R196 `EntityPlayer.calcRawMeleeDamageVs`（EntityPlayer.java:1151-1187）：
 * <pre>
 *   if (target.isEntityUndead() &amp;&amp; held_item.hasMaterial(Material.silver)) damage *= 1.25f;   // :1174-1176
 *   if (target instanceof EntitySkeleton &amp;&amp; (held instanceof ItemCudgel || ItemWarHammer)) damage *= 2.0f; // :1177-1179
 * </pre>
 *
 * Forge 1.20.1 无 Fabric 的 {@code hurtServer(ServerLevel, DamageSource, float)}；
 * 改为拦截 {@code hurt(DamageSource, float)} 内部对 {@code actuallyHurt(DamageSource, float)} 的调用，
 * 在 args[2]（伤害量）上叠加 R196 乘区，并用 isClientSide() 守卫确保仅服务端权威生效。
 */
@Mixin(LivingEntity.class)
public class ICPMSilverCombatForgeMixin {

    /** R196：银质武器对亡灵 ×1.25 */
    @Unique
    private static final float ICPM_SILVER_UNDEAD_MULTIPLIER = 1.25f;

    /** R196：短棍 / 战锤对骷髅 ×2.0 */
    @Unique
    private static final float ICPM_BLUNT_SKELETON_MULTIPLIER = 2.0f;

    /**
     * 在 hurt 内部调用 actuallyHurt 的时机修改最终伤害（index 2）。
     * args [0]=source [1]=(未用) [2]=amount；1.20.1 actuallyHurt 签名为 (DamageSource, float)。
     */
    @ModifyArgs(method = "hurt", expect = -1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;actuallyHurt(Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private void icpm$modifyHurtAmount(Args args) {
        LivingEntity self = (LivingEntity) (Object) this;
        // hurt 是客户端也会走到的入口，乘区仅服务端权威（对齐 R196 hurtServer 语义）
        if (self.level().isClientSide()) {
            return;
        }
        DamageSource source = (DamageSource) args.get(0);
        if (source == null) {
            return;
        }
        float amount = (float) args.get(1);
        args.set(1, icpm$applyR196WeaponBonuses(amount, source, self));
    }

    /**
     * R196 近战乘区（`EntityPlayer.calcRawMeleeDamageVs` 尾部，仅玩家近战生效）：
     * ① 银质武器 vs 亡灵 → ×1.25；
     * ② 短棍 / 战锤 vs 骷髅（含 ICPM 骷髅变种，均继承原版 Skeleton） → ×2.0；
     * ③ 悬液近战削弱：`suspended_in_liquid && damage > 1 → 1 + (damage-1)×0.5`。
     * ①②可叠乘；③最后应用。近战判定用 `directEntity == entity`（箭矢/投掷物的直击实体是弹射物，故不受①②影响）。
     */
    @Unique
    private float icpm$applyR196WeaponBonuses(float amount, DamageSource source, LivingEntity victim) {
        net.minecraft.world.entity.Entity attackerEntity = source.getEntity();
        if (!(attackerEntity instanceof Player attacker)) {
            return amount;
        }
        // 仅近战：箭矢/投掷物 的 directEntity 是弹射物本身
        if (source.getDirectEntity() != attacker) {
            return amount;
        }

        ItemStack heldItem = attacker.getMainHandItem();
        float result = amount;

        if (!heldItem.isEmpty()) {
            // ① 银质武器 vs 亡灵 ×1.25
            if (isSilverTool(heldItem.getItem()) && isUndead(victim)) {
                result *= ICPM_SILVER_UNDEAD_MULTIPLIER;
            }
            // ② 短棍 / 战锤 vs 骷髅 ×2.0
            if (victim instanceof Skeleton && isBluntWeapon(heldItem)) {
                result *= ICPM_BLUNT_SKELETON_MULTIPLIER;
            }
        }

        // ③ 悬液近战削弱（R196 Entity.isSuspendedInLiquid：非骑乘、离地、在水/熔岩中）
        if (result > 1.0f && icpm$isSuspendedInLiquid(attacker)) {
            result = 1.0f + (result - 1.0f) * 0.5f;
        }

        return result;
    }

    /** 近似 R196 `Entity.isSuspendedInLiquid()`：非骑乘 + 未着地 + 处于水/熔岩中。 */
    @Unique
    private boolean icpm$isSuspendedInLiquid(Player player) {
        if (player.isPassenger() || player.onGround()) {
            return false;
        }
        return player.isInWater() || player.isInLava();
    }

    /**
     * 是否为 R196 的「钝器」：ItemCudgel（木短棒）或 ItemWarHammer（各材质战锤）/ 棍棒。
     */
    @Unique
    private boolean isBluntWeapon(ItemStack stack) {
        ICPMToolProperties.ToolCategory category = ICPMToolProperties.getToolCategory(stack);
        return category == ICPMToolProperties.ToolCategory.CUDGEL
                || category == ICPMToolProperties.ToolCategory.CLUB
                || category == ICPMToolProperties.ToolCategory.WAR_HAMMER;
    }

    /**
     * 判断实体是否为亡灵生物（R196 getCreatureAttribute()==UNDEAD；1.20.1 对应 getMobType()==MobType.UNDEAD）
     */
    @Unique
    private boolean isUndead(LivingEntity entity) {
        return entity.getMobType() == MobType.UNDEAD;
    }

    /**
     * 判断物品是否为银制工具（ICPMToolProperties 未单列银工具，复用 ICPMSilverArmor 检测）
     */
    @Unique
    private boolean isSilverTool(Item item) {
        return ICPMSilverArmor.INSTANCE.isSilverTool(item);
    }
}
