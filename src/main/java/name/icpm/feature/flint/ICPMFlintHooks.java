package name.icpm.feature.flint;

import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemFlintAndSteel;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;

/**
 * R196 ItemFlintAndSteel 忠实移植（对应 1.20.1 端 ICPMFlintDurabilityMixin + ICPMFlintIgniteMixin）：
 * 1) 最大耐久固定 16（原版 64）—— 注入 ItemStack.getMaxDamage() 的 RETURN_MODIFY；
 * 2) 手持打火石右键动物 → 点燃 6 秒（120 tick）—— 注入 EntityPlayer.interactOn(Entity, EnumHand) 的
 *    HEAD_CANCEL_WITH_VALUE（返回 SUCCESS 取消原交互并点燃；返回 null 放行原版交互）。
 *
 * <p>R196 涵盖 Chicken / Sheep(!已剪毛) / Wolf。Hellhound / DireWolf 等 1.12.2 无对应原版实体，略。
 */
public final class ICPMFlintHooks {

    private ICPMFlintHooks() {
    }

    /** 打火石点燃时长（秒，R196 为 6） */
    public static final int FIRE_SECONDS = 6;
    private static final int FIRE_TICKS = FIRE_SECONDS * 20;

    /** ItemStack.getMaxDamage() RETURN_MODIFY：打火石耐久固定 16（R196 setMaxDamage(16)） */
    public static int onGetMaxDamage(ItemStack stack, int original) {
        if (original <= 0) {
            return original;
        }
        if (stack.getItem() instanceof ItemFlintAndSteel) {
            return 16;
        }
        return original;
    }

    /** 是否为打火石（自检用） */
    public static boolean isFlint(ItemStack stack) {
        return stack.getItem() instanceof ItemFlintAndSteel;
    }

    /**
     * 对目标动物点燃的 tick 数；0 表示不点燃（非目标动物 / 已剪毛的羊）。
     * 抽出来便于自检，避免在自检里构造 EntityPlayer。
     */
    public static int igniteTicksFor(Entity target) {
        if (target instanceof EntityChicken) {
            return FIRE_TICKS;
        }
        if (target instanceof EntitySheep && !((EntitySheep) target).getSheared()) {
            return FIRE_TICKS;
        }
        if (target instanceof EntityWolf) {
            return FIRE_TICKS;
        }
        return 0;
    }

    /**
     * EntityPlayer.interactOn(Entity, EnumHand) HEAD_CANCEL_WITH_VALUE：
     * 手持打火石右键动物 → 点燃并返回 SUCCESS；否则返回 null 放行原版交互。
     */
    public static EnumActionResult onInteractOn(EntityPlayer player, Entity target, EnumHand hand) {
        if (player.world.isRemote) {
            return null; // 仅服务端点燃，避免集成端重复触发
        }
        ItemStack held = player.getHeldItem(hand);
        if (!(held.getItem() instanceof ItemFlintAndSteel)) {
            return null;
        }
        int ticks = igniteTicksFor(target);
        if (ticks > 0) {
            target.setFire(ticks);
            return EnumActionResult.SUCCESS;
        }
        return null;
    }
}
