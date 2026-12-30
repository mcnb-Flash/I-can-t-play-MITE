package name.icpm.mixin;

import name.icpm.feature.farming.ICPMDeadCropBlock;
import name.icpm.feature.farming.ICPMFertilizedFarmland;
import name.icpm.feature.farming.ICPMMiteCropRules;
import name.icpm.feature.farming.ICPMPlantDisease;
import name.icpm.feature.moon.ICPMMoonPhase;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.ForgeHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

/**
 * ICPM 作物病害机制（R196 BlockCrops.updateTick 忠实移植，1.12.2 端）。
 *
 * <p>判决源（唯一）：R196 {@code BlockCrops.java}（1.6.4 MITE 反编译）。三处核心行为：
 * <ol>
 *   <li><b>旱死</b>：耕地干燥（moisture==0）时 5%/随机刻 —— 成熟变空气，未成熟转枯死方块；
 *       其余 95% 直接结束本随机刻（不生长）。</li>
 *   <li><b>疫病(blight)</b>：染病作物 1/64/随机刻 转枯死方块（成熟进度 -1，未成熟保持）；
 *       50% 门控后于 3×3×3 随机一格尝试传染邻近作物；骨粉可治愈。</li>
 *   <li><b>感染</b>：血月夜露天 25% 直接染病；健康作物基础感染率
 *       {@code chanceOfBlightPerRandomTick()}(小麦 5e-4 / 土豆 1e-3) × 群系温湿因子 × (1-光照/16)。</li>
 * </ol>
 *
 * <p>群系温湿因子（R196 {@code getBlightChanceModifierForBiome}）与温度生长因子均可直算于
 * Biome 温度/湿度/亮度，<b>不依赖任何外部子系统</b>，故本机制在 1.12.2 可独立忠实落地。
 *
 * <p>平台口径记录（非跳过）：R196 用 metadata bit8 存 blight；1.12.2 改内存集合（见 ICPMPlantDisease）。
 * 光照取 {@code world.getLight(pos.up())}（综合光）近似 R196 的 block light，已记录。
 * 血月感染沿用 R196 的"非专用服务端"限制（单机 mod 行为一致）。
 *
 * <p>实现说明：本类对 {@code updateTick} 采用 <b>@Inject(HEAD) + ci.cancel()</b> 整体接管。
 * 2026-11-05 生产实测：{@code @Overwrite} 走不通 —— 目标方法在生产环境叫 {@code func_180650_b}，
 * 而 {@code @Overwrite} 的成员查找走 RemapperChain（不读 refmap），{@code aliases} 又只对
 * private 目标开放，{@code updateTick} 是 public，两条路同时堵死，启动即崩。
 * HEAD 注入的 {@code method=} 字符串走 refmap（生产可用），cancel 后原方法体不执行，语义等同整体覆写。
 */
@Mixin(BlockCrops.class)
public abstract class ICPMPlantDiseaseMixin {

    /** 骨粉治愈：染病作物被骨粉作用时解 blight 且不再生长（对应 R196 BlockCrops.fertilize）。 */
    @Inject(method = "grow(Lnet/minecraft/world/World;Ljava/util/Random;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)V",
            at = @At("HEAD"), cancellable = true)
    private void icpm$boneMealCure(World world, Random rand, BlockPos pos, IBlockState state, CallbackInfo ci) {
        if (ICPMPlantDisease.INSTANCE.isDiseased(world, pos)) {
            ICPMPlantDisease.INSTANCE.cure(world, pos);
            ci.cancel();
        }
    }

    /** 骨粉对染病作物可用（即便已成熟，R196 仍可治愈）。 */
    @Inject(method = "canUseBonemeal", at = @At("RETURN"), cancellable = true)
    private void icpm$bonemealUsableIfDiseased(World world, Random rand, BlockPos pos, IBlockState state, CallbackInfoReturnable<Boolean> cir) {
        if (ICPMPlantDisease.INSTANCE.isDiseased(world, pos)) {
            cir.setReturnValue(true);
        }
    }

    /**
     * 完全接管 BlockCrops.updateTick（R196 BlockCrops.updateTick 忠实复刻）。
     *
     * <p>HEAD 注入 + {@code ci.cancel()}：取消后原版生长逻辑一行都不执行，
     * 与 R196「整体接管该方法」的语义一致；且注入目标字符串能走 refmap，生产环境可解析。
     */
    @Inject(method = "updateTick", at = @At("HEAD"), cancellable = true)
    private void icpm$miteCropTick(World world, BlockPos pos, IBlockState state, Random rand, CallbackInfo ci) {
        this.icpm$runCropTick(world, pos, state, rand);
        ci.cancel();
    }

    private void icpm$runCropTick(World world, BlockPos pos, IBlockState state, Random rand) {
        BlockCrops self = (BlockCrops) (Object) this;
        // 枯死作物不参与随机刻（setTickRandomly(false) 已保证，双保险）
        if (self instanceof ICPMDeadCropBlock) {
            return;
        }
        if (!world.isAreaLoaded(pos, 1)) {
            return;
        }

        // getAge 是 protected，mixin 非子类不可调用；getMetaFromState 对作物等同返回 age（BlockCrops.getMetaFromState 直接 return getAge）
        int age = self.getMetaFromState(state);
        boolean mature = self.isMaxAge(state);
        // R196 getGrowthRate：整条公式（3×3 耕地权重、行植 /2、施肥 ×1.5、温度修正、
        // 湿度 1.0、全局 ×0.25、邻近修正 0.5/0.75/1.0），见 ICPMMiteCropRules。
        float growthRate = ICPMMiteCropRules.growthRate(self, world, pos);
        // 旱死的触发条件：growthRate 为 0（下方耕地无水）且 4 格内没有水源/冰雪
        boolean dry = growthRate == 0.0F && !ICPMMiteCropRules.isWaterNearby(world, pos.down());

        // ===== 旱死（R196: growth_rate==0 且耕地无水）=====
        if (dry) {
            if (rand.nextFloat() < 0.05f) {
                ICPMPlantDisease.INSTANCE.cure(world, pos);
                if (mature) {
                    // 成熟：变空气（原版 harvest 掉落逻辑在破坏时触发；此处直接清除，与 R196 setBlock AIR 一致）
                    world.setBlockToAir(pos);
                } else {
                    world.setBlockState(pos, ICPMDeadCropBlock.placeState(age), 3);
                }
                return;
            }
            return; // 95% 直接结束本随机刻（不生长）
        }

        // ===== 疫病（R196 isBlighted 分支）=====
        if (ICPMPlantDisease.INSTANCE.isDiseased(world, pos)) {
            if (rand.nextInt(64) == 0) {
                // 1/64 转枯死方块：成熟 age-1，未成熟保持；并治愈该株（R196 自然清除 blight）
                int deadAge = mature ? Math.max(0, age - 1) : age;
                world.setBlockState(pos, ICPMDeadCropBlock.placeState(deadAge), 3);
                ICPMPlantDisease.INSTANCE.cure(world, pos);
                return;
            }
            if (rand.nextBoolean()) {
                return; // 50% 门控：本随机刻仅不生长
            }
            // 50% 内：3×3×3 随机一格传染邻近健康作物
            int dx = rand.nextInt(3) - 1;
            int dy = rand.nextInt(3) - 1;
            int dz = rand.nextInt(3) - 1;
            if (dx == 0 && dy == 0 && dz == 0) {
                return;
            }
            BlockPos nb = pos.add(dx, dy, dz);
            IBlockState nState = world.getBlockState(nb);
            if (nState.getBlock() instanceof BlockCrops
                    && !(nState.getBlock() instanceof ICPMDeadCropBlock)
                    && !ICPMPlantDisease.INSTANCE.isDiseased(world, nb)) {
                ICPMPlantDisease.INSTANCE.infect(world, nb);
            }
            return;
        }

        // ===== 血月夜 25% 感染（R196；仅露天/非专用服务端）=====
        if (!mature && ICPMMoonPhase.isBloodMoonNight(world) && rand.nextFloat() < 0.25f
                && world.canSeeSky(pos) && !world.getMinecraftServer().isDedicatedServer()) {
            ICPMPlantDisease.INSTANCE.infect(world, pos);
            return;
        }

        // ===== 健康作物基础感染（R196 chanceOfBlightPerRandomTick × 群系因子 × (1-光照/16)）=====
        // R196 里「基础感染」与「生长」是 if / else-if 关系：感染掷骰失败才进入生长分支。
        int lightAbove = world.getLight(pos.up());
        boolean infected;
        if (!mature) {
            boolean potato = state.getBlock() == Blocks.POTATOES;
            float base = potato ? 0.001f : 0.0005f;
            Biome biome = world.getBiome(pos);
            float temp = biome.getTemperature(pos);
            float delta = temp < 1.0f ? (1.0f - temp) : (temp > 1.2f ? (temp - 1.2f) : 0.0f);
            float blightMod = Math.max((1.0f - delta) * (biome.isHighHumidity() ? 1.5f : 1.0f), 0.0f);
            infected = rand.nextFloat() < base * blightMod * (1.0f - Math.min(15, lightAbove) / 16.0f);
        } else {
            infected = false;
        }
        if (infected) {
            ICPMPlantDisease.INSTANCE.infect(world, pos);
            return;
        }

        // ===== 健康作物生长（R196 BlockCrops.updateTick 生长分支）=====
        // 亮度门槛：R196 isLightLevelSuitableForGrowth 要求「等于 15」（BlockGrowingPlant:90-95，
        // min=max=15），比 1.12.2 原版的「≥9」严得多 —— 作物必须在满亮度下才长。
        if (!ICPMMiteCropRules.isLightLevelSuitableForGrowth(lightAbove)) {
            return;
        }
        if (growthRate == 0.0F || mature) {
            return;
        }
        if (ForgeHooks.onCropsGrowPre(world, pos, state, rand.nextInt((int) (25.0F / growthRate) + 1) == 0)) {
            world.setBlockState(pos, self.withAge(age + 1), 2);
            // R196 BlockCrops.java:124-126：每次成功生长有 1/256 概率把下方施肥耕地降回普通耕地
            if (rand.nextInt(256) == 0 && ICPMFertilizedFarmland.isFertilized(world, pos.down())) {
                ICPMFertilizedFarmland.setFertilized(world, pos.down(), false);
            }
            ForgeHooks.onCropsGrowPost(world, pos, state, world.getBlockState(pos));
        }
    }
}
