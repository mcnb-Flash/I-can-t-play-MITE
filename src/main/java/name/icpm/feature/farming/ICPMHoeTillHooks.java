package name.icpm.feature.farming;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * ICPM 锄头耕地耐久消耗（R196 规则：一次耕地共扣 50 点耐久）。
 *
 * <p>对应 1.20.1 端 {@code HoeTillDurabilityForgeMixin}（注入 ItemHoe.useOn 的 RETURN：
 * 原版已扣 1 点，额外再扣 49 点，总共 50 点）。
 *
 * <p><b>重要（1.12.2 注册铁律）</b>：{@code HookRegistry.forClass} 按<b>精确类名</b>索引，
 * 钩在基类 {@code Item} 上不会下放到 {@code ItemHoe} 的覆写方法。故此处必须直接挂到
 * {@code net.minecraft.item.ItemHoe}；否则锄头耕地根本不会扣 50 耐久（早期版本就曾误挂基类，
 * 反而会在任意物品右键方块时误扣耐久）。
 */
public final class ICPMHoeTillHooks {

    /** R196：一次耕地的总耐久消耗 */
    private static final int TOTAL_TILL_DURABILITY = 50;

    /** 原版已扣的部分 */
    private static final int VANILLA_COST = 1;

    private ICPMHoeTillHooks() {
    }

    public static int getExtraCost() {
        return TOTAL_TILL_DURABILITY - VANILLA_COST;
    }

    /**
     * RETURN_MODIFY 钩子（注入 ItemHoe.onItemUse 返回处）：签名 (实例, 原返回值, 原参数...) 返回原返回值。
     * 仅当耕地成功（SUCCESS）才对玩家手持物额外扣 49 点（合计 50）。
     */
    public static EnumActionResult onItemUse(ItemHoe hoe,
                                             EnumActionResult result,
                                             EntityPlayer player,
                                             World world,
                                             BlockPos pos,
                                             EnumHand hand,
                                             EnumFacing facing,
                                             float hitX,
                                             float hitY,
                                             float hitZ) {
        if (result == EnumActionResult.SUCCESS && player != null) {
            ItemStack stack = player.getHeldItem(hand);
            if (stack != null && !stack.isEmpty()) {
                // 原版已 damageItem(1)，此处再补 49 → 合计 50
                stack.damageItem(getExtraCost(), player);
            }
        }
        return result;
    }
}
