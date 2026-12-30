package name.icpm.mixin;

import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.stats.StatList;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 饥饿来源移植（移动 / 跳跃 / 攻击）。
 *
 * <p>判决源 {@code EntityPlayer.addMovementStat}（{@code EntityPlayer.java:1613-1658}）、
 * {@code EntityPlayer.java:1273}（攻击）、{@code NetServerHandler.java:297-300}（起跳）。
 *
 * <p><b>量纲</b>：R196 的 {@code hunger} 与 1.12.2 的 {@code foodExhaustionLevel} 同为
 * 「攒满 4.0 扣 1 点」，所以数值可以直接搬，不需要换算。对照表：
 * <table border="1">
 *   <tr><th>行为</th><th>R196</th><th>1.12.2 原版</th></tr>
 *   <tr><td>走路 / 蹲行</td><td>0.01 / 米</td><td>0.01 / 米</td></tr>
 *   <tr><td>冲刺</td><td><b>0.05</b> / 米</td><td>0.1 / 米</td></tr>
 *   <tr><td>游泳 / 潜水</td><td><b>0.015</b> / 米</td><td>0.01 / 米</td></tr>
 *   <tr><td>爬梯</td><td><b>高度 / 10</b></td><td>不消耗</td></tr>
 *   <tr><td>起跳</td><td><b>0.2（冲刺 0.8）</b></td><td>0.05（冲刺 0.2）</td></tr>
 *   <tr><td>攻击</td><td><b>0.3</b></td><td>0.1</td></tr>
 * </table>
 *
 * <p><b>2026-11-04 修正起跳</b>：此前按"R196 跳跃不额外扣饥饿"处理，把 1.12.2 的消耗整个抹掉了。
 * 回查发现 {@code EntityPlayer.jump()} 里确实没有消耗，但服务端处理移动包的
 * {@code NetServerHandler.java:297-300} 会在「上一 tick 在地面、本 tick 离地且向上」时
 * 加 {@code isSprinting() ? 0.8f : 0.2f} —— 就是起跳瞬间。这比原版 1.12.2 高 4 倍，
 * 是 MITE "跳着赶路很费"的体感来源，不能抹。现在按 0.8 / 0.2 覆写。
 *
 * <p>睡眠状态下 R196 把移动距离统计归零（{@code if (this.inBed()) var7 = 0;}），照搬。
 */
@Mixin(EntityPlayer.class)
public abstract class ICPMMovementHungerMixin {

    /**
     * R196 {@code addMovementStat}（{@code EntityPlayer.java:1611-1658}）。
     *
     * <p><b>为什么从 {@code @Overwrite} 改成 {@code @Inject(HEAD, cancellable)}</b>：
     * 这是 {@code EntityPlayer} 上的公共方法，装的其他模组（体力 / 移动 / 背包类）也可能
     * 往这里注入；{@code @Overwrite} 会把目标方法整体替换掉，与别的模组抢同一方法时
     * 轻则对方的注入失效，重则启动即崩（本机装了 33 个模组，无法穷举对方的注入点）。
     * 改成 HEAD 注入后先执行 R196 逻辑、再 {@code cancel()} 跳过原方法体 ——
     * 效果与 {@code @Overwrite} 等价（原方法体本来也不会跑），但不占用「覆写」这一独占语义。
     */
    @Inject(method = "addMovementStat", at = @At("HEAD"), cancellable = true)
    private void icpm$movementHunger(double x, double y, double z, CallbackInfo ci) {
        icpm$runAddMovementStat(x, y, z);
        ci.cancel();
    }

    private void icpm$runAddMovementStat(double x, double y, double z) {
        EntityPlayer self = (EntityPlayer) (Object) this;
        if (self.isRiding()) {
            return;
        }
        if (self.isInsideOfMaterial(Material.WATER)) {
            int distance = Math.round(MathHelper.sqrt(x * x + y * y + z * z) * 100.0F);
            if (distance > 0) {
                self.addStat(StatList.DIVE_ONE_CM, distance);
                self.addExhaustion(0.015F * (float) distance * 0.01F);
            }
        } else if (self.isInWater()) {
            int distance = Math.round(MathHelper.sqrt(x * x + z * z) * 100.0F);
            if (distance > 0) {
                self.addStat(StatList.SWIM_ONE_CM, distance);
                self.addExhaustion(0.015F * (float) distance * 0.01F);
            }
        } else if (self.isOnLadder()) {
            if (y > 0.0D) {
                self.addStat(StatList.CLIMB_ONE_CM, (int) Math.round(y * 100.0D));
                self.addExhaustion((float) y / 10.0F);
            }
        } else if (self.onGround) {
            int distance = Math.round(MathHelper.sqrt(x * x + z * z) * 100.0F);
            if (self.isPlayerSleeping()) {
                distance = 0;
            }
            if (distance > 0) {
                if (self.isSprinting()) {
                    self.addStat(StatList.SPRINT_ONE_CM, distance);
                    self.addExhaustion(0.05F * (float) distance * 0.01F);
                } else if (self.isSneaking()) {
                    // R196 没有蹲行分支（蹲着走就是普通走路），统计保留 1.12.2 的，消耗按走路算
                    self.addStat(StatList.CROUCH_ONE_CM, distance);
                    self.addExhaustion(0.01F * (float) distance * 0.01F);
                } else {
                    self.addStat(StatList.WALK_ONE_CM, distance);
                    self.addExhaustion(0.01F * (float) distance * 0.01F);
                }
            }
        } else {
            int distance = Math.round(MathHelper.sqrt(x * x + z * z) * 100.0F);
            if (distance > 25) {
                self.addStat(StatList.AVIATE_ONE_CM, distance);
            }
        }
    }

    /**
     * R196 {@code NetServerHandler.java:297-300}：起跳瞬间
     * {@code addHungerServerSide(isSprinting() ? 0.8f : 0.2f)}（原文没有乘耐力系数）。
     *
     * <p>1.12.2 的 {@code jump()} 给的是 0.2 / 0.05，这里整体替换成 R196 的值。
     */
    @Redirect(method = "jump()V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;addExhaustion(F)V"))
    private void icpm$jumpHunger(EntityPlayer self, float vanillaAmount) {
        self.addExhaustion(self.isSprinting() ? 0.8F : 0.2F);
    }

    /**
     * R196 {@code EntityPlayer.java:1273}：命中目标后 {@code addHungerServerSide(0.3f * 耐力附魔系数)}。
     * 1.12.2 原版是 0.1。
     */
    @Redirect(method = "attackTargetEntityWithCurrentItem(Lnet/minecraft/entity/Entity;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;addExhaustion(F)V"))
    private void icpm$attackHunger(EntityPlayer self, float vanillaAmount) {
        self.addExhaustion(0.3F * name.icpm.feature.enchantment.ICPMEnchantmentEffects.enduranceHungerModifier(self));
    }
}
