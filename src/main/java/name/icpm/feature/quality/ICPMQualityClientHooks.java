package name.icpm.feature.quality;

import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;

import java.util.List;

/**
 * 品质 tooltip 的 **ASM 注入钩子体**（1.12.2 无 ItemTooltipEvent，只能注入原版方法）。
 *
 * 对应 1.20.1 端 {@code QualityTooltipForgeMixin}（Item.appendHoverText 尾部追加灰色描述符）。
 *
 * ⚠ 本类引用 {@code net.minecraft.client.util.ITooltipFlag}，而 1.12.2 的**服务端 jar 不含**
 * `net/minecraft/client/util/` 任何类 —— 故本类**只能在客户端被加载/调用**
 * （tooltip 渲染本身即客户端行为，服务端永不调用 Item.addInformation，故安全）。
 */
public final class ICPMQualityClientHooks {

    private ICPMQualityClientHooks() {
    }

    /**
     * 注入 Item.addInformation 开头：追加品质描述符与耐久修正百分比。
     *
     * 钩子签名（HEAD）：{@code (Item 实例, ItemStack, World, tooltip 列表, ITooltipFlag)}
     */
    public static void onAddInformation(net.minecraft.item.Item item, ItemStack stack, World world,
                                        List<String> tooltip,
                                        net.minecraft.client.util.ITooltipFlag flag) {
        if (stack == null || stack.isEmpty() || tooltip == null) {
            return;
        }
        if (!ICPMQuality.hasQualityTag(stack)) {
            return; // 只给明确带品质标记的物品显示
        }
        int ordinal = ICPMQuality.getQualityOrdinal(stack);
        tooltip.add(TextFormatting.GRAY + "品质: " + ICPMQuality.getDescriptor(ordinal));

        int maxDamage = stack.getMaxDamage();
        if (maxDamage > 0) {
            float modifier = ICPMQuality.getDurabilityModifier(ordinal);
            int percent = Math.round((modifier - 1.0f) * 100.0f);
            if (percent != 0) {
                tooltip.add(TextFormatting.GRAY + "耐久 " + (percent > 0 ? "+" : "") + percent + "%");
            }
        }
    }
}
