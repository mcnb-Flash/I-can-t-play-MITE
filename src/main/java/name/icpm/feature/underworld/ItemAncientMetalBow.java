package name.icpm.feature.underworld;

import java.util.List;

import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;

/**
 * R196 {@code Item.bowAncientMetal = new ItemBow(995, Material.ancient_metal)}
 * （{@code Item.java:379}），长死者及其守卫的默认武器（{@code EntityLongdead.java:36}）。
 *
 * <p>逐条对照 {@code ItemBow.java}：
 * <ul>
 *   <li>{@code :45} 耐久 {@code mithril 128 / ancient_metal 64 / 其它 32} → 本物品 64；</li>
 *   <li>{@code :141} 附魔能力取 {@code Material.wood.enchantability}，与 1.12.2 原版弓一致，不覆写；</li>
 *   <li>{@code :184-190} 金属弓在扩展提示里给 {@code +10%} 箭速（秘银 +25%）→ 覆写
 *       {@code addInformation}，用 {@code ITooltipFlag.isAdvanced()} 对应 R196 的
 *       {@code extended_info}；</li>
 *   <li>{@code :169-178} 的 {@code getMaterialForDurability / getMaterialForRepairs /
 *       getNumComponentsForDurability / getRepairCost / hasQuality} 以及
 *       {@code :174} 的 {@code getDamageModifier()}（金属弓 +1）在 1.12.2 的
 *       {@link ItemBow} 里没有对应钩子；后者属于 MITE 箭伤害体系，本端该体系尚未移植，
 *       属独立缺口，不在这里用近似数值顶替。</li>
 * </ul>
 *
 * <p>贴图取 MITE 1.6.4 资源包 {@code items/bows/ancient_metal/standby.png} 与
 * {@code ancient_metal_arrow_0|1|2.png}，模型 overrides 对应 1.12.2 的
 * {@code pulling} / {@code pull} 两个 property。
 */
public class ItemAncientMetalBow extends ItemBow {

    public ItemAncientMetalBow() {
        super();
        this.setMaxDamage(64);
    }

    @Override
    public void addInformation(ItemStack stack, World world, List<String> tooltip, ITooltipFlag flag) {
        if (flag.isAdvanced()) {
            tooltip.add("");
            tooltip.add(TextFormatting.BLUE
                    + new TextComponentTranslation("item.tooltip.velocityBonus", 10).getFormattedText());
        }
        super.addInformation(stack, world, tooltip, flag);
    }
}
