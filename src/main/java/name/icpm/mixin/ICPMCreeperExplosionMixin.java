package name.icpm.mixin;

import name.icpm.feature.mob.ICPMCreeperHooks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * R196 苦力怕爆炸双半径（原 ASM CALL_REDIRECT，改 mixin @Redirect）。
 *
 * <p>重定向 {@code EntityCreeper.explode()} 内的 {@code World.createExplosion(Entity,DDDFZ)} 调用：
 * 实体伤害半径 = vanilla × 1.1，方块破坏半径按球心距裁剪到 vanilla × 0.715（逻辑见 ICPMCreeperHooks）。
 *
 * <p>注：explode() 为 private，javap -c 实证；@Redirect 可注入任意可见性的目标方法内的 INVOKE。
 * 末位 boolean 是 damagesTerrain（= mobGriefing），非 smoking（详见 ICPMCreeperHooks）。
 */
@Mixin(EntityCreeper.class)
public abstract class ICPMCreeperExplosionMixin {

    @Redirect(method = "explode()V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/World;createExplosion(Lnet/minecraft/entity/Entity;DDDFZ)Lnet/minecraft/world/Explosion;"))
    private Explosion icpm$creeperExplosion(World world, Entity entity, double x, double y, double z,
                                            float radius, boolean damagesTerrain) {
        return ICPMCreeperHooks.onCreateExplosion(world, entity, x, y, z, radius, damagesTerrain);
    }
}
