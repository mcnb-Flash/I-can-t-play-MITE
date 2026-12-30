package name.icpm.mixin;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/**
 * （已停用）耐力附魔——原实现错误地减"护甲耐久损耗"，R196 实为减"活动饥饿消耗"。
 *
 * <p>判决源：R196 EnchantmentHelper.java:356-357 getEnduranceModifier = 1 - 0.2×level，
 * 消费点全在 EntityPlayer.java:1273/2524、ItemBlock:68、ItemBrick:33、ItemHoe:87 的
 * addHungerServerSide（攻击/放置/投掷/耕地的 hunger 累积），**与护甲耐久无关**。
 * R196 的"减护甲耐久"由 unbreaking（耐久三）承担。
 *
 * <p>正确实现已迁移至 ICPMFoodStats.addActivityHunger（攻击点由 ICPMEnduranceHungerMixin
 * 注入 ServerPlayer.attack TAIL 调用）。本 mixin 保留空壳仅为兼容既有 mixins.json 注册，
 * 不再改写任何耐久数值。空 @Mixin 无任何 @Inject，运行时无副作用。
 */
@Mixin(ItemStack.class)
public abstract class ICPMArmorDurabilityMixin {
}
