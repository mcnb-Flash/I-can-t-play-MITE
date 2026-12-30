package name.icpm.mixin;

import name.icpm.common.ICPMEnchantEffects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ICPM 弓/弩附魔（R196 EntityArrow 移植，1.20.1 版）：
 * 中毒（箭命中附加中毒）、回收（命中概率返还箭矢）、真飞行（箭矢精准）、迅捷（箭矢加速）。
 *
 * <p>1.20.1 差异：{@code AbstractArrow} 无 1.21 的 {@code weaponItem} 字段。
 * 在 {@code shoot} HEAD 时通过 {@code arrow.getOwner()} 读取持有者主手物品（发射瞬间弓/弩仍在手中，
 * 且 {@code setOwner} 已在 {@code shoot} 之前执行），把武器附魔等级写入箭实体 Forge 持久数据
 * {@code getPersistentData()}；命中与飞行时从此读取。弓与弩走同一通道，无需分别注入。
 */
@Mixin(AbstractArrow.class)
public abstract class ICPMArrowEnchantForgeMixin {

    private static int levelOf(CompoundTag data, String path) {
        if (data == null || !data.contains("icpm_" + path)) {
            return 0;
        }
        return data.getInt("icpm_" + path);
    }

    /** 发射瞬间捕获武器附魔等级（弓/弩均经此通道）。 */
    @Inject(method = "shoot", at = @At("HEAD"))
    private void icpm$captureWeapon(CallbackInfo ci) {
        AbstractArrow arrow = (AbstractArrow) (Object) this;
        CompoundTag data = arrow.getPersistentData();
        if (data == null) {
            return;
        }
        Entity owner = arrow.getOwner();
        ItemStack weapon = ItemStack.EMPTY;
        if (owner instanceof LivingEntity living) {
            weapon = living.getMainHandItem();
        }
        data.putInt("icpm_poison", ICPMEnchantEffects.INSTANCE.level(arrow.level(), weapon, "poison"));
        data.putInt("icpm_recovery", ICPMEnchantEffects.INSTANCE.level(arrow.level(), weapon, "arrow_recovery"));
        data.putInt("icpm_flight", ICPMEnchantEffects.INSTANCE.level(arrow.level(), weapon, "true_flight"));
        data.putInt("icpm_quick", ICPMEnchantEffects.INSTANCE.level(arrow.level(), weapon, "quickness"));
    }

    /** 命中实体：中毒 + 回收（读取发射时写入的持久数据）。 */
    @Inject(method = "onHitEntity", at = @At("TAIL"))
    private void icpm$arrowEffects(EntityHitResult entityHitResult, CallbackInfo ci) {
        AbstractArrow arrow = (AbstractArrow) (Object) this;
        CompoundTag data = arrow.getPersistentData();
        if (data == null || !(arrow.level() instanceof ServerLevel)) {
            return;
        }
        Entity target = entityHitResult.getEntity();
        int poison = levelOf(data, "poison");
        if (poison > 0 && target instanceof LivingEntity living && arrow.level().random.nextFloat() < poison / 10.0f) {
            living.addEffect(new MobEffectInstance(MobEffects.POISON, 160 + poison * 240, 0));
        }
        int recovery = levelOf(data, "recovery");
        if (recovery > 0 && arrow.level().random.nextFloat() < recovery * 0.15f) {
            Entity owner = arrow.getOwner();
            if (owner instanceof Player player && !player.getInventory().add(new ItemStack(Items.ARROW))) {
                player.drop(new ItemStack(Items.ARROW), false);
            }
        }
    }

    /**
     * 真飞行（精准） + 迅捷（加速）：改写传给 Projectile.shoot 的 velocity(索引3) / inaccuracy(索引4)。
     * AbstractArrow.shoot 内部调用 super.shoot(d,e,f,g,h)（即 Projectile.shoot），拦截该调用改写。
     */
    @ModifyArgs(method = "shoot",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/projectile/Projectile;shoot(DDDFF)V"))
    private void icpm$modifyShootArgs(Args args) {
        AbstractArrow arrow = (AbstractArrow) (Object) this;
        CompoundTag data = arrow.getPersistentData();
        if (data == null) {
            return;
        }
        float velocity = (float) args.get(3);
        float inaccuracy = (float) args.get(4);
        int flight = levelOf(data, "flight");
        if (flight > 0) {
            inaccuracy = inaccuracy * Math.max(0.05f, 1.0f - flight * 0.15f);
        }
        int quick = levelOf(data, "quick");
        if (quick > 0) {
            velocity = velocity * (1.0f + quick * 0.06f);
        }
        args.set(3, velocity);
        args.set(4, inaccuracy);
    }
}
