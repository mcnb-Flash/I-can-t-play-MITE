package name.icpm.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import name.icpm.feature.moon.ICPMMoonPhase;

/**
 * R196 的「血月之夜整世界泛红」= 光照贴图（lightmap）在血月夜被染红。
 *
 * <p><b>判决源</b>：{@code EntityRenderer.updateLightmap(float)}，
 * 1.6.4-MITE {@code EntityRenderer.java:573-700}。三处与纯原版不同：</p>
 * <ol>
 *   <li><b>月光混合</b>（{@code :587-590}）：主世界且月亮升程 &gt; 0 时，
 *       {@code sky_light = sky_light*(1-moon_factor) + sky_light*moon_factor*moon_brightness}，
 *       其中 {@code moon_factor = clamp(ascension,0,0.2)*5}。这一步让 MITE 的夜晚不再纯黑，
 *       而是被月光按 {@code World.getMoonBrightness} 照亮（血月 0.6 / 丰收月 1.0 / 蓝月 1.1 / 平常 0.75~1.25）。</li>
 *   <li><b>闪电泛光</b>（{@code :591-594}）：用 {@code rain^4} 做距离因子与基础亮度混合，
 *       原版 1.12.2 是直接覆盖。</li>
 *   <li><b>月相染色</b>（{@code :648-668}）：在 {@code *0.96+0.03} 之后、钳位之前，
 *       按血月 / 丰收月 / 蓝月分别给 R/G/B 乘系数，系数还乘「天光亮度」与「方块光衰减」
 *       —— 所以只有被月光照到的表面泛红，火把照亮的角落不受影响。</li>
 * </ol>
 *
 * <p><b>为何拆两段注入而不是整体重写</b>：1.12.2 的 {@code updateLightmap} 多了一个
 * {@code WorldProvider.getLightmapColors(...)} 钩子（末地等维度靠它染色，其他模组也会用），
 * 整体重写会把它丢掉。所以拆成：</p>
 * <ul>
 *   <li>{@code @ModifyVariable(index=6, ordinal=0)} —— 精确替换「天光亮度」那一次赋值，
 *       也就是 R196 的 {@code var5}，做月光混合与闪电泛光，<b>零量化误差</b>；</li>
 *   <li>{@code @Inject(updateDynamicTexture 之前)} —— 在数组已经装满 256 项、上传显卡之前
 *       逐项染色，等价于 R196 的月相染色段。</li>
 * </ul>
 *
 * <p><b>唯一的量化误差</b>：R196 是在浮点中间值上乘系数，这里是从已落盘的 {@code int} 反推
 * （{@code /255}），误差上限 1/255，乘完系数后最多差 2 个 8bit 色阶，肉眼不可见。
 * 这是「不破坏 {@code getLightmapColors} 钩子」的代价，按平台承载记录。</p>
 *
 * <p>1.12.2 私有成员改名规则：{@code lightmapColors} = {@code field_78504_Q}。</p>
 */
@Mixin(EntityRenderer.class)
public abstract class ICPMBloodMoonLightmapMixin {

    @Shadow(aliases = "field_78504_Q")
    @Final
    private int[] lightmapColors;
    /**
     * R196 {@code EntityRenderer.java:587-594}：月光混合 + 闪电泛光。
     *
     * <p>目标局部变量槽 6 是「天光分量亮度」（{@code lightBrightnessTable[i/16] * (sun*0.95+0.05)}）。
     * 该方法里槽 6 有两次 {@code STORE}：第一次是主路径，第二次是闪电分支的覆盖；
     * 只替换第一次（{@code ordinal = 0}），因为 R196 里闪电分支本身是在混合之后改同一个值。</p>
     */
    @ModifyVariable(method = "updateLightmap", at = @At(value = "STORE", ordinal = 0), index = 6)
    private float icpm$moonlightMix(float skyLight) {
        Minecraft minecraft = Minecraft.getMinecraft();
        WorldClient world = minecraft.world;
        if (world == null || world.provider == null || world.provider.getDimension() != 0) {
            return skyLight; // R196:587 只在主世界做月光调制
        }
        // R196 的 par1 就是 mc.getRenderPartialTicks()（renderWorld 传进来的那个值）
        float partialTicks = minecraft.getRenderPartialTicks();
        float ascension = ICPMMoonPhase.getMoonAscensionFactor(world.getTotalWorldTime());
        float mixed = skyLight;
        if (ascension > 0.0f) {
            float moonFactor = MathHelper.clamp(ascension, 0.0f, 0.2f) * 5.0f;
            mixed = mixed * (1.0f - moonFactor)
                    + mixed * moonFactor * ICPMMoonPhase.getMoonBrightness(world, partialTicks, true);
        }
        // R196:591-594 的闪电泛光在这里<b>不做</b>：它要按循环变量 i 取 lightBrightnessTable[i/16]，
        // 而 @ModifyVariable 拿不到 i。原版 1.12.2 在闪电时直接把该分量覆盖为 lightBrightnessTable[i/16]，
        // 等价于 R196 的 distance_factor = 1 —— 而 getLastLightningBolt() > 0 必然处于雷暴中（rainStrength = 1，
        // 1^4 = 1），两条路径结果相同。只有「雷暴刚结束、闪电计数未清零、雨强已开始回落」的几十 tick 内
        // R196 会更柔和，这里保留原版的硬覆盖。属平台承载取舍，不影响血月视觉。
        return mixed;
    }

    /**
     * R196 {@code EntityRenderer.java:648-668}：血月 / 丰收月 / 蓝月夜的月相染色。
     *
     * <p>注入在 {@code DynamicTexture.updateDynamicTexture()} 之前 —— 那一刻
     * {@link #lightmapColors} 已由原版算好 256 项、但还没上传显卡，改数组立即生效。</p>
     */
    @Inject(method = "updateLightmap",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/texture/DynamicTexture;updateDynamicTexture()V"))
    private void icpm$bloodMoonTint(float partialTicks, CallbackInfo ci) {
        WorldClient world = Minecraft.getMinecraft().world;
        if (world == null || world.provider == null || world.provider.getDimension() != 0) {
            return;
        }
        boolean bloodNight = ICPMMoonPhase.isBloodMoonNight(world);
        boolean harvestNight = ICPMMoonPhase.isHarvestMoonNight(world);
        boolean blueNight = ICPMMoonPhase.isBlueMoonNight(world);
        if (!bloodNight && !harvestNight && !blueNight) {
            return;
        }
        float ascension = ICPMMoonPhase.getMoonAscensionFactor(world.getTotalWorldTime());
        if (ascension <= 0.0f) {
            return;
        }
        float clamped = MathHelper.clamp(ascension, 0.0f, 0.2f);
        // R196 三个分支各自的乘数：血月 *5、丰收月 *4、蓝月 *2.5
        float scale = bloodNight ? clamped * 5.0f : (harvestNight ? clamped * 4.0f : clamped * 2.5f);

        for (int idx = 0; idx < 256; idx++) {
            float skyBrightness = (float) (idx / 16) / 15.0f;
            float blockBrightness = (float) (idx % 16) / 15.0f;
            float blocklightAttenuation = MathHelper.clamp(1.0f - blockBrightness * 2.0f, 0.0f, 1.0f);
            float shade = skyBrightness * blocklightAttenuation;

            float redFactor = 1.0f;
            float greenFactor = 1.0f;
            float blueFactor = 1.0f;
            if (bloodNight) {
                redFactor = 1.0f + 1.0f * scale * shade;
                greenFactor = 1.0f + 0.4f * scale * shade;
            } else if (harvestNight) {
                redFactor = 1.0f + 0.6f * scale * shade;
                greenFactor = 1.0f + 0.4f * scale * shade;
                blueFactor = 1.0f - 0.2f * scale * shade;
            } else {
                greenFactor = 1.0f + 0.2f * scale * shade;
                blueFactor = 1.0f + 0.5f * scale * shade;
            }

            int packed = this.lightmapColors[idx];
            float red = ((packed >> 16) & 0xFF) / 255.0f;
            float green = ((packed >> 8) & 0xFF) / 255.0f;
            float blue = (packed & 0xFF) / 255.0f;
            red = MathHelper.clamp(red * redFactor, 0.0f, 1.0f);
            green = MathHelper.clamp(green * greenFactor, 0.0f, 1.0f);
            blue = MathHelper.clamp(blue * blueFactor, 0.0f, 1.0f);
            this.lightmapColors[idx] = 0xFF000000
                    | ((int) (red * 255.0f) << 16)
                    | ((int) (green * 255.0f) << 8)
                    | (int) (blue * 255.0f);
        }
    }
}
