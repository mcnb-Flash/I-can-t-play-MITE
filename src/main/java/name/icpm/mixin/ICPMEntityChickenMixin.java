package name.icpm.mixin;

import net.minecraft.entity.passive.EntityChicken;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 关掉 1.12.2 原版鸡「每 6000~12000 tick 下一颗蛋」的逻辑；产蛋由 R196 的
 * {@code EntityChicken.produceGoods()} 独占（本工程 {@code ICPMLivestockProduce}）。
 * 不关的话一只鸡会同时走两条产蛋线，产量翻倍。
 *
 * <p><b>R196 判决源</b> {@code EntityChicken.java:87-115}：
 * {@code onLivingUpdate()} 里只有翅膀动画与 {@code motionY *= 0.6}，
 * <b>没有任何下蛋计时器</b>；下蛋在 {@code produceGoods()} 里，由
 * {@code production_counter >= 200 && rand.nextInt(20) == 0} 触发
 * （{@code :108-114}），另有羽毛线 {@code :102-106}。
 * 1.12.2 原版把下蛋整段塞进了 {@code onLivingUpdate()} 尾部
 * （javap 偏移 139-229：{@code --timeUntilNextEgg <= 0} → {@code playSound}
 * → {@code dropItem(Items.EGG,1)} → 重置计时器）。</p>
 *
 * <p><b>2026-11-06 生产崩溃修复</b>：原实现用
 * {@code @Shadow(aliases="field_70887_j") private int timeUntilNextEgg;}
 * 在 HEAD 每 tick 顶回 1000000。但 1.12.2 该字段是
 * <b>{@code public int timeUntilNextEgg;}</b>（javap 实证），
 * {@code MixinPreProcessorStandard.attachFields} 对非 private 目标带 aliases 直接抛
 * {@code InvalidMixinException: Non-private field cannot be aliased. Found field_70887_j}，
 * 导致 {@code EntityChicken} 加载失败、客户端在 {@code Bootstrap} 阶段闪退。
 * 去掉 aliases 改走 refmap（方案 B）在本工程同样不可行：
 * {@code @Shadow} 字段查找走 {@code RemapperChain}、不读 refmap，生产 SRG 环境下
 * 用 MCP 名 {@code timeUntilNextEgg} 根本查不到（2026-11-05 三次生产崩溃实证）。</p>
 *
 * <p><b>为什么用 {@code @Redirect} 而不是 {@code @Inject(TAIL)}</b>：
 * 蛋是在 {@code onLivingUpdate()} 方法体<b>内部</b>生成的（偏移 210 的
 * {@code dropItem}），TAIL 注入时蛋已经掉出来，拦不住。这里把该方法内唯一的
 * {@code isChickenJockey()} 判定重定向为 {@code true}，让整个原版下蛋分支
 * （计时器递减 / 音效 / 掉蛋 / 计时器重置）永不进入，
 * 等价于 R196 里「这个分支压根不存在」，且<b>完全不碰原版字段</b>。
 * 前半段翅膀动画照常执行；{@code isChickenJockey()} 在别处的调用不受本 redirect 影响。</p>
 */
@Mixin(EntityChicken.class)
public abstract class ICPMEntityChickenMixin {

    @Redirect(method = "onLivingUpdate()V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/entity/passive/EntityChicken;isChickenJockey()Z"))
    private boolean icpm$disableVanillaEggTimer(EntityChicken chicken) {
        return true;
    }
}
