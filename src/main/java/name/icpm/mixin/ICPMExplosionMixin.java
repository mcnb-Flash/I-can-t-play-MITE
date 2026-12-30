package name.icpm.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import name.icpm.feature.livestock.ICPMSpook;

/**
 * R196 {@code Explosion.java:188-201}：爆炸波及范围内的牲畜全部受惊
 * （{@code spooked_until = totalTime + 400 + rand(400)}）。
 *
 * <p>判决源范围按实体尺寸 {@code explosion_size_vs_living_entities} 计算：
 * {@code min = pos - (size*4 - 1)*4}、{@code max = pos + (size*4 + 1)*4}（上下界不对称照抄）。
 * 1.12.2 的 {@code Explosion} 只有一个 {@code size}，即 R196 的实体尺寸参数
 * （苦力怕的双半径由 {@code ICPMCreeperExplosionMixin} 换算）。
 *
 * <p><b>不用 {@code @Shadow} 字段</b>：生产环境里这些字段不是 private，
 * 别名会被 Mixin 拒绝（{@code Non-private field cannot be aliased}）；去掉别名又因
 * {@code @Shadow} 字段不读 refmap 而在生产查不到。故改为：
 * 构造器 {@code (World, Entity, double, double, double, float, boolean, boolean)} RETURN 捕参存表，
 * {@code doExplosionA} RETURN 用 {@code this} 查表结算（见 {@link ICPMSpook#rememberExplosion}）。
 *
 * <p>只对 {@link name.icpm.feature.livestock.ICPMLivestock#isLivestock} 的家畜生效
 * （R196 只遍历 {@code EntityLivestock}）：马、狼不在内。
 */
@Mixin(Explosion.class)
public abstract class ICPMExplosionMixin {

    @Inject(method = "<init>(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;DDDFZZ)V",
            at = @At("RETURN"))
    private void icpm$rememberExplosion(World worldIn, Entity exploderIn, double px, double py, double pz,
                                        float explosionSize, boolean causesFireIn, boolean damagesTerrainIn,
                                        CallbackInfo ci) {
        ICPMSpook.rememberExplosion((Explosion) (Object) this, worldIn, px, py, pz, explosionSize);
    }

    @Inject(method = "doExplosionA", at = @At("RETURN"))
    private void icpm$spookLivestock(CallbackInfo ci) {
        ICPMSpook.spookLivestockInExplosion((Explosion) (Object) this);
    }
}
