package name.icpm.feature.food;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.util.FoodStats;

/**
 * R196 {@code FoodStats.addFoodValue} + {@code EntityPlayer.addFoodValue} 的落地点。
 *
 * <p>判决源：
 * <ul>
 *   <li>{@code FoodStats.java:31-38}：{@code addSatiation(item.getSatiation(player))} →
 *       {@code addNutrition(item.getNutrition())} → 服务端再做
 *       {@code addInsulinResistance(item.getInsulinResponse())} 与 {@code addNutrients(item)}；</li>
 *   <li>{@code Item.java:1246-1253}：{@code getSatiation(player)} 在玩家不能代谢糖时打折；</li>
 *   <li>{@code Item.java:1649-1661}：三种营养按 {@code nutrition * 8000} 入库。</li>
 * </ul>
 *
 * <p>为什么不用 1.12.2 的 {@code FoodStats.addStats(ItemFood, ItemStack)}：它拿不到玩家，
 * 而 R196 的饱腹打折、胰岛素抵抗、营养入库全都要玩家上下文。所以入口改挂在
 * {@code ItemFood.onItemUseFinish}（有 {@code EntityLivingBase}）。{@code addStats(IF)} 仍保留给
 * 无物品上下文的投喂。
 */
public final class ICPMFoodHandler {

    private ICPMFoodHandler() {
    }

    /**
     * 吃下一份食物。客户端与服务端都会调用（客户端也要更新 HUD 的饱食度），
     * 但只有服务端写营养账本 —— 与 R196「{@code player.onServer()} 才 addFoodValue」一致。
     */
    public static void addFoodValue(EntityPlayer player, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        ICPMFoodValue value = ICPMFoodValues.get(stack);
        if (value == null) {
            // R196 没有这个物品 → 退回原版 ItemFood 的两参数语义（hunger + saturationModifier）
            if (stack.getItem() instanceof ItemFood) {
                ItemFood food = (ItemFood) stack.getItem();
                player.getFoodStats().addStats(food.getHealAmount(stack), food.getSaturationModifier(stack));
            }
            return;
        }
        apply(player, value, stack);
    }

    /** 直接按六元组投喂（蛋糕片、碗类等没有 ItemFood 实例的路径）。 */
    public static void apply(EntityPlayer player, ICPMFoodValue value) {
        apply(player, value, ItemStack.EMPTY);
    }

    public static void apply(EntityPlayer player, ICPMFoodValue value, ItemStack eaten) {
        FoodStats stats = player.getFoodStats();
        int limit = ICPMNutrition.getNutritionLimit(player);

        // addSatiation(item.getSatiation(player))：糖代谢障碍时打折
        int satiation = ICPMNutrition.effectiveSatiation(player, value);
        stats.setFoodSaturationLevel(Math.min(stats.getSaturationLevel() + satiation, limit));

        // addNutrition(item.getNutrition())
        stats.setFoodLevel(Math.min(stats.getFoodLevel() + value.nutrition, limit));

        if (!player.world.isRemote) {
            ICPMNutrition.addInsulinResistance(player, value.insulinResponse());
            ICPMNutrition.addNutrients(player, value, eaten);
        }
    }

    /** 蛋糕：R196 一片是 {@code new ItemFood(2, 2, 1000/6, true, egg_fats(false), false)}（{@code BlockCake.java:100}）。 */
    public static final ICPMFoodValue CAKE_SLICE = new ICPMFoodValue(2, 2, 166, true, false, false);

    public static void eatCakeSlice(EntityPlayer player) {
        apply(player, CAKE_SLICE);
    }
}
