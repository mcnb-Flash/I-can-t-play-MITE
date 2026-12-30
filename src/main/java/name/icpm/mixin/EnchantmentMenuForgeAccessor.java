package name.icpm.mixin;

import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

/**
 * 原版附魔台菜单的私有成员访问器（Forge 1.20.1）。
 *
 * 忠实移植 Fabric EnchantmentMenuAccessor（1.21.11 的 getEnchantmentList 签名带
 * RegistryAccess 参数；1.20.1 为 3 参 (ItemStack, int, int)）。
 *
 * 1.20.1 javap 实测的私有成员：
 *   enchantSlots(Container) / access(ContainerLevelAccess) / random(RandomSource)
 *   / enchantmentSeed(DataSlot) / getEnchantmentList(ItemStack,int,int)
 */
@Mixin(EnchantmentMenu.class)
public interface EnchantmentMenuForgeAccessor {

    @Accessor("enchantSlots")
    Container getEnchantSlots();

    @Accessor("access")
    ContainerLevelAccess getAccess();

    @Accessor("random")
    RandomSource getRandom();

    @Accessor("enchantmentSeed")
    DataSlot getEnchantmentSeed();

    @Invoker("getEnchantmentList")
    List<EnchantmentInstance> invokeGetEnchantmentList(ItemStack stack, int slot, int level);
}
