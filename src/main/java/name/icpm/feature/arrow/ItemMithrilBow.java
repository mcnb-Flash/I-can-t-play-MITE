package name.icpm.feature.arrow;

import java.util.List;

import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;

/**
 * R196 {@code Item.bowMithril = new ItemBow(792, Material.mithril)}
 * （{@code Item.java:378}，{@code RecipesWeapons.java:20}）。
 *
 * <p>{@code ItemBow.java:45} 的耐久 {@code mithril 128 / ancient_metal 64 / 其它 32} → 本物品 128；
 * {@code :184-190} 金属弓扩展提示 {@code +25%}（秘银）→ 覆写 {@code addInformation}；
 * {@code EntityArrow.java:193-195} 秘银弓让玩家射出的箭初速 {@code ×1.25} →
 * 由 {@link EntityMITEArrow#velocityWithBowBonus} 按注册名 {@code bow_mithril} 实现。</p>
 */
public class ItemMithrilBow extends ItemBow {

    public ItemMithrilBow() {
        super();
        this.setMaxDamage(128);
    }

    @Override
    public void addInformation(ItemStack stack, World worldIn, List<String> tooltip, ITooltipFlag flagIn) {
        if (flagIn.isAdvanced()) {
            tooltip.add("");
            tooltip.add(TextFormatting.BLUE
                    + new TextComponentTranslation("item.tooltip.velocityBonus", 25).getFormattedText());
        }
        super.addInformation(stack, worldIn, tooltip, flagIn);
    }
}
