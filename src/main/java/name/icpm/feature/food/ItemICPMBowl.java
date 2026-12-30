package name.icpm.feature.food;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import name.icpm.ICPM;

/**
 * R196 {@code ItemBowl} 的 1.12.2 落地：吃完把碗还回去。
 *
 * <p>判决源：
 * <ul>
 *   <li>{@code ItemBowl.java:26-28} 构造：{@code super(id, Material.wood, contents, 1, 16, 4, "bowls/" + texture)}
 *       ——堆叠上限 1（容器类）；</li>
 *   <li>{@code ItemBowl.java:30-43 onItemUseFinish}：服务端 {@code addFoodValue}；
 *       内容物是牛奶时先 {@code clearActivePotions()}；吃完播 {@code random.burp}；</li>
 *   <li>{@code ItemBowl.java:45-48 getMaxItemUseDuration = 32}（与原版 {@code Item} 默认一致）；</li>
 *   <li>容器回收：{@link #onItemUseFinish} 返回 {@code Items.BOWL}，与 R196
 *       {@code setContainerItem(bowlEmpty)} 等价。</li>
 * </ul>
 *
 * <p>数值全部走 {@link ICPMFoodValues} 表（键 = 注册名），构造函数里的 0 只是占位：
 * {@code ItemFood.onItemUseFinish} 已被 {@code ICPMItemFoodMixin} 重写成 R196 口径，
 * 不再读 {@code healAmount}。
 */
public class ItemICPMBowl extends ItemFood {

    /** 内容物是否为牛奶（R196 {@code contains(Material.milk)}）。 */
    private final boolean milk;

    public ItemICPMBowl(String name, boolean milk) {
        super(0, 0.0F, false);
        setRegistryName("icpm:" + name);
        setTranslationKey(name);
        setMaxStackSize(1);
        this.milk = milk;
        if (milk) {
            // R196 bowlMilk 是 setAlwaysEdible()：饱食已满也能喝
            setAlwaysEdible();
        }
        setCreativeTab(ICPM.CREATIVE_TAB);
    }

    @Override
    public ItemStack onItemUseFinish(ItemStack stack, World worldIn, EntityLivingBase entityLiving) {
        if (!worldIn.isRemote && this.milk && entityLiving instanceof EntityPlayer) {
            // R196 ItemBowl.java:33-35  player.clearActivePotions()
            ((EntityPlayer) entityLiving).curePotionEffects(stack);
        }
        super.onItemUseFinish(stack, worldIn, entityLiving);
        // R196 setContainerItem(bowlEmpty)
        return new ItemStack(Items.BOWL);
    }
}
