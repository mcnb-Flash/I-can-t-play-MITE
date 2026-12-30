package name.icpm.mixin;

import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 附魔词条互斥判定访问器（Forge 1.20.1）。
 *
 * 1.21.11 有公开的 {@code Enchantment.areCompatible(Holder, Holder)}；
 * 1.20.1 只有 protected 的 {@code Enchantment.checkCompatibility(Enchantment)}，
 * 故用 @Invoker 暴露（返回 true = 可共存）。
 */
@Mixin(Enchantment.class)
public interface EnchantmentForgeAccessor {

    @Invoker("checkCompatibility")
    boolean icpm$checkCompatibility(Enchantment other);
}
