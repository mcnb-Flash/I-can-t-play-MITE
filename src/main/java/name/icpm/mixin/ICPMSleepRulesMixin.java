package name.icpm.mixin;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import com.google.common.base.Predicate;

import name.icpm.feature.sleep.ICPMSleepRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collections;
import java.util.List;

/**
 * R196 入睡六道门，挂在 {@link EntityPlayer#trySleep(BlockPos)}。
 *
 * <p>为什么是父类：1.12.2 的 {@code EntityPlayerMP.trySleep} 只是
 * {@code super.trySleep(...)} 之后补发包/统计（字节码 {@code invokespecial EntityPlayer.trySleep}），
 * 判定全在父类；血月那条 {@link ICPMBloodMoonSleepMixin} 挂在子类 HEAD，会先执行并拦掉血月夜，
 * 顺序正合 R196。
 *
 * <p>为什么还要 redirect 掉原版那段 {@code getEntitiesWithinAABB}：
 * 1.12.2 原版"盒内有 {@code EntityMob} 就不让睡"不判寻路，隔墙的怪也会拦人；
 * R196 只认"能走到床边"的怪。不屏蔽原版这段，就会出现"R196 判定放行、原版又拒绝"的矛盾。
 */
@Mixin(EntityPlayer.class)
public abstract class ICPMSleepRulesMixin {

    @Inject(method = "trySleep", at = @At("HEAD"), cancellable = true)
    private void icpm$applyBedRules(BlockPos bedLocation, CallbackInfoReturnable<EntityPlayer.SleepResult> cir) {
        EntityPlayer self = (EntityPlayer) (Object) this;
        if (self.world.isRemote) {
            return;
        }
        EntityPlayer.SleepResult result = ICPMSleepRules.checkBed(self, bedLocation);
        if (result != null) {
            cir.setReturnValue(result);
            cir.cancel();
        }
    }

    /**
     * 屏蔽原版的"附近有怪"检查（只在这个方法内生效），改由 R196 的
     * {@link ICPMSleepRules#findHostileNearBed} 判"能不能走到床边"。
     */
    @Redirect(method = "trySleep",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/World;getEntitiesWithinAABB(Ljava/lang/Class;Lnet/minecraft/util/math/AxisAlignedBB;Lcom/google/common/base/Predicate;)Ljava/util/List;"))
    private List<net.minecraft.entity.Entity> icpm$skipVanillaMobScan(World world, Class<?> entityClass,
            AxisAlignedBB box, Predicate<?> predicate) {
        return Collections.emptyList();
    }
}
