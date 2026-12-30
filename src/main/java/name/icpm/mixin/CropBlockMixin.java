package name.icpm.mixin;

import name.icpm.common.ICPMClimate;
import name.icpm.common.ICPMFarmlandFertility;
import name.icpm.common.ICPMMoonPhase;
import name.icpm.common.ICPMPlantDisease;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ICPM 作物机制（1.6.4 移植 + 冷知识校准）
 *
 * 1. 病害：随机刻概率患病（基础 0.0005/土豆 0.001 × 温度疾病因子 × 湿度×1.5 × 亮度折扣，
 *    见《MITE种植业大全》）；患病作物停止生长（cancel randomTick），骨粉治疗（见 BoneMealMixin）。
 * 2. 干湿规则：下方耕地未湿润 → 95% 直接结束随机刻（不生长）；5% 情况下若已成熟则以
 *    干旱掉落（作物死亡），未成熟则保持不生长（需浇水）。
 * 3. 肥力/月相/季节：下方耕地肥力加成 + 丰收之月 + 季节加成。
 * 4. 行植与围困：同作物直线相邻（东/西 或 南/北 单侧）→ 生长 ×(1+0.5×格数)，最多两层；
 *    四向或斜向被同作物围困 → ×0.5。
 * 5. 群系温度影响：生长 × 群系影响（默认宜 [0.8,1.2]；甜菜/瓜类等按需），未湿润耕地不适用。
 */
@Mixin(CropBlock.class)
public abstract class CropBlockMixin {

    private static boolean isWetFarmland(Level level, BlockPos below) {
        BlockState s = level.getBlockState(below);
        return s.is(Blocks.FARMLAND) && s.getValue(FarmBlock.MOISTURE) > 0;
    }

    /**
     * 取作物当前生长阶段。
     *
     * 0 修正：1.21.11 的 CropBlock.AGE 常量恒为 AGE_7（0-7），但部分子类使用**自己的** age 属性：
     * BeetrootBlock → AGE_3(0-3)、TorchflowerCropBlock → AGE_2(0-2)、PitcherCropBlock → AGE_4(0-4)。
     * 直接 state.getValue(CropBlock.AGE) 在这些方块上会抛
     * IllegalArgumentException: Cannot get property ... as it does not exist（血月 25% 强制染病时必崩）。
     * 它们的 age 属性名统一为 "age"，故按属性遍历取值。
     */
    private static int cropAge(BlockState state) {
        for (Property<?> p : state.getProperties()) {
            if (p instanceof IntegerProperty ip && "age".equals(p.getName())) {
                return state.getValue(ip);
            }
        }
        return 0;
    }

    /** 是否已成熟：走 CropBlock.isMaxAge（Beetroot 3、Torchflower 2、Pitcher 需 AGE_4+HALF 等特例均正确） */
    private static boolean isMature(BlockState state) {
        return state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
    }

    /** 作物随机刻：干湿 + 病害检查 */
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void icpm$diseaseOnRandomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        // 枯死作物不参与随机刻（R196 BlockCropsDead.setTickRandomly(false)）
        if (state.getBlock() instanceof name.icpm.block.ICPMDeadCropBlock) {
            return;
        }
        ResourceKey<Level> dim = level.dimension();
        boolean mature = isMature(state);
        BlockState below = level.getBlockState(pos.below());
        boolean onFarmland = below.is(Blocks.FARMLAND);
        boolean wet = isWetFarmland(level, pos.below());

        // ===== 干湿规则（R196 BlockCrops.updateTick:83-92：growth_rate==0 且耕地无水）=====
        // R196 语义：5%/随机刻 —— 已成熟 → 按原版掉落表掉落收获物后变空气（setDrought 标记）；
        // 未成熟 → 转枯死作物方块（保留生长进度，无掉落、骨粉无效、无随机刻）。
        if (onFarmland && !wet) {
            if (random.nextFloat() < 0.05f) {
                ICPMPlantDisease.cure(dim, pos);
                if (mature) {
                    // R196 dropBlockAsEntityItem(new BlockBreakInfo(...).setDrought())：按原版掉落表掉收获物
                    Block.dropResources(state, level, pos);
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                } else {
                    level.setBlock(pos, name.icpm.block.ICPMDeadCropBlock.placeState(cropAge(state)), 3);
                }
                ci.cancel();
                return;
            }
            // 0.95 概率直接结束本随机刻（不生长）
            ci.cancel();
            return;
        }

        if (ICPMPlantDisease.isDiseased(dim, pos)) {
            ci.cancel();
            // B1 疫病致死（R196 BlockCrops:93-97）：每随机刻 1/64 转枯死作物方块
            //（成熟的进度 -1，未成熟保持进度）；R196 无掉落。
            if (random.nextInt(64) == 0) {
                int age = cropAge(state);
                int deadAge = mature ? Math.max(0, age - 1) : age;
                level.setBlock(pos, name.icpm.block.ICPMDeadCropBlock.placeState(deadAge), 3);
                ICPMPlantDisease.cure(dim, pos);
                return;
            }
            // B2 邻近传染（R196 BlockCrops.java:99-108）：先 50% 门控（nextBoolean），
            // 通过后于 3×3×3（去掉自身，共 26 格）中**随机取一格**尝试感染；
            // 目标须为作物、非枯死、且尚未患病。R196 **不限制成熟度**（成熟作物同样会被传染）。
            if (random.nextBoolean()) {
                return;
            }
            int dx = random.nextInt(3) - 1;
            int dy = random.nextInt(3) - 1;
            int dz = random.nextInt(3) - 1;
            if (dx == 0 && dy == 0 && dz == 0) {
                return;
            }
            BlockPos neighbor = pos.offset(dx, dy, dz);
            if (!level.isLoaded(neighbor)) {
                return;
            }
            BlockState nState = level.getBlockState(neighbor);
            if (nState.getBlock() instanceof CropBlock
                    && !(nState.getBlock() instanceof name.icpm.block.ICPMDeadCropBlock)
                    && !ICPMPlantDisease.isDiseased(dim, neighbor)) {
                ICPMPlantDisease.infect(dim, neighbor);
            }
            return;
        }
        // 血月之夜：作物大量患病（R196 BlockCrops.java:110：25% 概率，不检查成熟度）
        if (ICPMMoonPhase.isBloodMoonNight(level) && random.nextFloat() < 0.25f) {
            ICPMPlantDisease.infect(dim, pos);
            ci.cancel();
            return;
        }
        // 健康作物患病（R196 BlockCrops.java:113-117：0.0005/t × 温度疾病因子 × (湿度>0.85?1.5)
        // × (1-亮度/16)）。R196 同样不检查 isMature —— 成熟作物也会染病（旧实现的 !mature 门槛错误）。
        {
            boolean potato = state.is(Blocks.POTATOES);
            float chance = (potato ? 0.001f : 0.0005f)
                    * ICPMClimate.diseaseFactor(level, pos)
                    * (ICPMClimate.humidity(level, pos) > 0.85f ? 1.5f : 1.0f)
                    * (1.0f - Math.min(15, level.getMaxLocalRawBrightness(pos)) / 16.0f);
            if (random.nextFloat() < chance) {
                ICPMPlantDisease.infect(dim, pos);
                ci.cancel();
            }
        }
    }

    /**
     * 作物吸收肥力（R196 BlockCrops.java:124）：仅当本次 age 真实推进、且 {@code rand.nextInt(256)==0}
     * 时才消耗下方耕地 1 点肥力。忠实 1/256 概率——旧实现每次生长必扣，与源码注释
     * "长期地力"直接矛盾，也使施肥从持久收益退化为"长一节即失效"。
     */
    @Inject(method = "randomTick", at = @At("TAIL"))
    private void icpm$consumeFertilityOnGrow(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (level.isClientSide()) {
            return;
        }
        if (state.getBlock() instanceof name.icpm.block.ICPMDeadCropBlock) {
            return;
        }
        BlockState now = level.getBlockState(pos);
        if (!(now.getBlock() instanceof CropBlock) || now.getBlock() instanceof name.icpm.block.ICPMDeadCropBlock) {
            return;
        }
        int before = cropAge(state);
        int after = cropAge(now);
        // R196: rand.nextInt(256)==0 才消耗肥力（低概率长期地力）
        if (after > before && random.nextInt(256) == 0
                && ICPMFarmlandFertility.get(level.dimension(), pos.below()) > 0) {
            ICPMFarmlandFertility.consume(level.dimension(), pos.below());
        }
    }

    /** 生长速度：耕地肥力加成 + 群系温度 + 行植/围困（R196 种植规则，冷知识校准） */
    @Inject(method = "getGrowthSpeed", at = @At("RETURN"), cancellable = true)
    private static void icpm$fertilityGrowthBoost(Block block, BlockGetter level, BlockPos pos, CallbackInfoReturnable<Float> cir) {
        if (!(level instanceof Level l)) {
            return;
        }
        float speed = cir.getReturnValue();
        BlockPos below = pos.below();
        // R196 BlockCrops.java:185-187：下方耕地 isFertilized → growth_rate *= 1.5f（乘算）
        if (l.getBlockState(below).is(Blocks.FARMLAND)
                && ICPMFarmlandFertility.isFertilized(l.dimension(), below)) {
            speed *= 1.5f;
        }
        // 忠实收敛（2026-11-23）：已移除"丰收月 +2.0 / 季节 growthBonus"两处自创加成。
        // R196 BlockCrops.getGrowthSpeed(:185-192) 仅含 肥力×1.5 + 温度/湿度 + 全局0.25 + 附近作物，
        // 无季节/丰收月概念（harvestMoon 在 R196 只用于渲染与天气调度）。这两项曾主动改变 R196 作物节奏。

        // ===== R196 群系温度影响（乘算）=====
        float biomeFactor = ICPMClimate.growthFactor(l, pos, 0.8f, 1.2f);
        // ===== 行植与围困 =====
        float rowFactor = 1.0f;
        boolean e = l.getBlockState(pos.east()).is(block);
        boolean w = l.getBlockState(pos.west()).is(block);
        boolean n = l.getBlockState(pos.north()).is(block);
        boolean s = l.getBlockState(pos.south()).is(block);
        boolean diag = l.getBlockState(pos.east().north()).is(block)
                || l.getBlockState(pos.west().north()).is(block)
                || l.getBlockState(pos.east().south()).is(block)
                || l.getBlockState(pos.west().south()).is(block);
        if (diag || (e && w && n && s)) {
            rowFactor = 0.5f; // 被同作物围困 → 减半
        } else {
            int straight = Math.max(
                    (e ? 1 : 0) + (w ? 1 : 0),
                    (n ? 1 : 0) + (s ? 1 : 0));
            if (straight > 0) {
                rowFactor = 1.0f + 0.5f * Math.min(2, straight); // 直线相邻每格 +50%，最多两层
            }
        }
        // R196 BlockGrowingPlant.java:24-26 getGlobalGrowthRateModifierFromMITE()=0.25f：
        // 所有作物/植物的全局生长系数。此前 Fabric 缺失 → 生长快约 4 倍。现忠实乘 0.25。
        final float R196_GLOBAL_GROWTH_MODIFIER = 0.25f;
        cir.setReturnValue(Math.max(0.0f, speed * biomeFactor * rowFactor * R196_GLOBAL_GROWTH_MODIFIER));
    }
}
