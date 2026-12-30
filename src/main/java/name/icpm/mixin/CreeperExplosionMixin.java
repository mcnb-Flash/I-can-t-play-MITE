package name.icpm.mixin;

import name.icpm.common.IcpmCreeperExplosionCalculator;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MITE 忠实移植：爬行者爆炸的方块破坏半径收窄为 ×0.715（实体伤害半径维持 ×1.1）。
 * <p>
 * 1.21.1 的 {@link Level#explode} 六参重载返回 {@link Explosion}（非 void，javap 核实），
 * 且 {@code Explosion} 是<b>顶层类</b> {@code net.minecraft.world.level.Explosion}（不是 {@code Level$Explosion}），
 * 故注入描述符以 {@code ;Lnet/minecraft/world/level/Explosion;} 结尾、handler 用
 * {@link CallbackInfoReturnable}。仅当爆炸源是 {@link Creeper} 时取消原调用，改用九参重载
 * 并传入 {@link IcpmCreeperExplosionCalculator}（方块半径由计算器按 0.715/1.1 裁剪），
 * 同时把实体半径放大 ×1.1。其余爆炸（TNT、恶魂火球等）不受影响。
 */
@Mixin(net.minecraft.world.level.Level.class)
public class CreeperExplosionMixin {

    @Inject(
        method = "explode(Lnet/minecraft/world/entity/Entity;DDDFLnet/minecraft/world/level/Level$ExplosionInteraction;)Lnet/minecraft/world/level/Explosion;",
        at = @At("HEAD"),
        cancellable = true
    )
    private void icpm$creeperTwoRadius(Entity source, double x, double y, double z, float radius, Level.ExplosionInteraction interaction, CallbackInfoReturnable<Explosion> cir) {
        if (!(source instanceof Creeper)) {
            return;
        }
        cir.cancel();
        float entityRadius = radius * 1.1F;
        // 1.21.1 六参 explode 返回 Explosion；取消后改走九参重载触发爆炸并回填返回值
        Explosion explosion = source.level().explode(
            source,
            source.damageSources().explosion(source, (LivingEntity) source),
            new IcpmCreeperExplosionCalculator(),
            x, y, z,
            entityRadius,
            false,
            interaction
        );
        cir.setReturnValue(explosion);
    }
}
