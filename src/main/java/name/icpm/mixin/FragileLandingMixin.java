package name.icpm.mixin;

import name.icpm.entity.monster.BlackWidowEntity;
import name.icpm.entity.monster.WoodSpiderEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 落地缓冲与易碎方块破碎 —— EntityLivingBase.java:940-980（官方反编译 of.java:915-957）。
 *
 * <p>判定顺序严格按原版：
 * <ol>
 *   <li>{@code fall_distance < 0.5f} 或 {@code damage_before_cushioning < 1.0f} 直接返回；</li>
 *   <li>{@code damage_before_cushioning = (fall_distance - 2.5 - 跳跃效果等级) * 2}；</li>
 *   <li>缓冲值 = 落脚方块 + （雪/雪块时）下方方块（空气按 1.0）+ 上方方块，封顶 1.0；
 *       {@code damage = damage_before_cushioning - cushioning * 10; damage *= 1 - cushioning}；</li>
 *   <li>仅当 {@code damage_before_cushioning > 4.0f} 且落脚为玻璃或「下方空气/可通过的雪块」时砸碎方块（有掉落），
 *       砸碎后伤害封顶 5.0；</li>
 *   <li>仅当最终 {@code damage >= 1.0f} 才结算摔伤。</li>
 * </ol>
 *
 * <p>1.21.11：{@code LivingEntity.calculateFallDamage(double, float) -> int}，
 * 与 {@code causeFallDamage} 接收同一个 {@code fallDistance}；返回值只能取整，属平台口径差异。
 */
@Mixin(LivingEntity.class)
public class FragileLandingMixin {

    @Inject(method = "calculateFallDamage", at = @At("RETURN"), cancellable = true)
    private void icpm$r196FallCushion(double fallDistance, float damageMultiplier, CallbackInfoReturnable<Integer> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        Level level = self.level();
        if (level.isClientSide() || fallDistance < 0.5) {
            return;
        }
        // R196 EntityLivingBase.java:942-948
        MobEffectInstance jump = self.getEffect(MobEffects.JUMP_BOOST);
        float jumpLevel = jump != null ? jump.getAmplifier() + 1 : 0.0f;
        float damageBefore = (float) (fallDistance - 2.5 - jumpLevel) * 2.0f;
        if (damageBefore < 1.0f) {
            cir.setReturnValue(0);
            return;
        }

        // R196 EntityLivingBase.java:949 getBlockRestingOn(0.1f)：须着地且未骑乘
        if (!self.onGround() || self.getVehicle() != null) {
            cir.setReturnValue(0);
            return;
        }
        BlockPos foot = self.blockPosition();
        BlockState atFoot = level.getBlockState(foot);
        boolean landedAtFoot = !atFoot.getCollisionShape(level, foot).isEmpty();
        BlockPos landedPos = landedAtFoot ? foot : foot.below();
        BlockState landed = landedAtFoot ? atFoot : level.getBlockState(landedPos);

        // R196 EntityLivingBase.java:952-966
        float cushioning = r196Cushion(landed);
        if (isSnowMaterial(landed)) {
            BlockState below = level.getBlockState(landedPos.below());
            cushioning += !below.blocksMotion() ? 1.0f : r196Cushion(below);
        }
        cushioning += r196Cushion(level.getBlockState(landedPos.above()));
        cushioning = Math.min(cushioning, 1.0f);
        float damage = damageBefore - cushioning * 10.0f;
        damage *= 1.0f - cushioning;

        // R196 EntityLivingBase.java:968-969 EntityArachnid 减伤
        if (self instanceof Spider) {
            damage *= (self instanceof WoodSpiderEntity || self instanceof BlackWidowEntity) ? 0.25f : 0.5f;
        }

        // R196 EntityLivingBase.java:1013-1019：damage_before_cushioning > 4.0f 才砸碎，且下方须为空气/可通过
        boolean brokeFragile = false;
        if (damageBefore > 4.0f && level instanceof ServerLevel serverLevel) {
            boolean snowBlockSuspended = landed.is(Blocks.SNOW_BLOCK)
                    && !level.getBlockState(landedPos.below()).blocksMotion();
            if (landed.is(Blocks.GLASS) || snowBlockSuspended) {
                serverLevel.destroyBlock(landedPos, true, self, 0);
                brokeFragile = true;
            }
        }
        if (brokeFragile && damage > 5.0f) {
            damage = 5.0f;
        }
        // R196 EntityLivingBase.java:1021：damage >= 1.0f 才调用 attackEntityFrom
        cir.setReturnValue(damage >= 1.0f ? Math.max(1, (int) damage) : 0);
    }

    private static boolean isSnowMaterial(BlockState state) {
        return state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW);
    }

    /** R196 Block.java:2478-2501 及各 Block 子类的 setCushioning / BlockSnow.getCushioning。 */
    private static float r196Cushion(BlockState state) {
        if (state.is(Blocks.SNOW)) {
            return 0.2f * state.getValue(SnowLayerBlock.LAYERS);
        }
        if (state.is(Blocks.SNOW_BLOCK)) {
            return 0.8f;
        }
        if (state.is(Blocks.SPONGE) || state.is(Blocks.WET_SPONGE)) {
            return 1.0f;
        }
        if (state.is(BlockTags.WOOL) || state.is(BlockTags.LEAVES)) {
            return 0.8f;
        }
        if (state.is(BlockTags.BEDS)) {
            return 0.6f;
        }
        if (state.is(Blocks.SAND) || state.is(Blocks.RED_SAND)
                || state.is(Blocks.SOUL_SAND) || state.is(Blocks.SOUL_SOIL)
                || state.is(Blocks.FARMLAND) || state.is(Blocks.HAY_BLOCK)
                || state.is(Blocks.BROWN_MUSHROOM_BLOCK) || state.is(Blocks.RED_MUSHROOM_BLOCK)
                || state.is(Blocks.MUSHROOM_STEM)) {
            return 0.4f;
        }
        if (state.is(BlockTags.DIRT) || state.is(Blocks.GRASS_BLOCK)
                || state.is(BlockTags.SAPLINGS) || state.is(BlockTags.CROPS)
                || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS)
                || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN)
                || state.is(Blocks.DEAD_BUSH)) {
            return 0.2f;
        }
        return 0.0f;
    }
}
