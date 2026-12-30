package name.icpm.mixin;

import name.icpm.ICPMItems;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 黑曜石收割判定（Forge 1.20.1 移植），对应 Fabric 的 ICPMToolHarvestMixin。
 *
 * 版本差异关键：Fabric 1.21.11 的 Item.isCorrectToolForDrops(ItemStack, BlockState) 在 1.20.1 不存在；
 * 1.20.1 仅有 Player.hasCorrectToolForDrops(BlockState)（无 ItemStack 形参，但 Player 可经
 * getMainHandItem() 拿到手持物）。故注入点改为 Player.hasCorrectToolForDrops。
 *
 * ICPM 规则：黑曜石需要镐类工具，等级 >= 3（铁镐即可破坏并掉落）。
 * ICPMToolRulesForgeMixin 已放行铁镐的破坏速度（等级 3.0 >= 3.0），此处补回掉落判定，
 * 否则原版 Obsidian 属 NEEDS_DIAMOND_TOOL 标签，铁镐能裂开却不掉落。
 *
 * 注意：1.20.1 无原版铜工具、无 NETHERITE_WAR_HAMMER，故排除这两个分支。
 */
@Mixin(Player.class)
public abstract class ICPMToolHarvestForgeMixin {

    // Mixin 编译期不继承 Player，目标类继承的 LivingEntity.getMainHandItem 须 shadow 才能经 this 调用。
    // shadow 方法声明为 abstract，故本 mixin 类亦须声明为 abstract（Mixin 运行期由目标类实现）。
    @Shadow
    public abstract ItemStack getMainHandItem();

    @Inject(method = "hasCorrectToolForDrops", at = @At("HEAD"), cancellable = true, require = 1)
    private void icpm$allowObsidianHarvest(BlockState state, CallbackInfoReturnable<Boolean> cir) {
        Block block = state.getBlock();
        if (block != Blocks.OBSIDIAN && block != Blocks.CRYING_OBSIDIAN) {
            return;
        }
        if (icpm$isIronOrBetterPickaxe(this.getMainHandItem())) {
            cir.setReturnValue(true);
        }
    }

    @Unique
    private boolean icpm$isIronOrBetterPickaxe(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();

        // 原版铁/钻石/下界合金镐（等级 3+）
        if (item == Items.IRON_PICKAXE || item == Items.DIAMOND_PICKAXE ||
            item == Items.NETHERITE_PICKAXE) {
            return true;
        }

        // ICPM 远古金属/秘银/艾德曼镐（等级 3.5 / 4 / 5）
        if (item == ICPMItems.INSTANCE.getANCIENT_METAL_PICKAXE().get() ||
            item == ICPMItems.INSTANCE.getMITHRIL_PICKAXE().get() ||
            item == ICPMItems.INSTANCE.getADAMANTIUM_PICKAXE().get()) {
            return true;
        }

        // 战争锤按镐类计（铁 3 / 锈蚀铁 3 / 远古金属 3.5 / 秘银 4 / 艾德曼 5）
        if (item == ICPMItems.INSTANCE.getIRON_WAR_HAMMER().get() ||
            item == ICPMItems.INSTANCE.getRUSTED_IRON_WAR_HAMMER().get() ||
            item == ICPMItems.INSTANCE.getANCIENT_METAL_WAR_HAMMER().get() ||
            item == ICPMItems.INSTANCE.getMITHRIL_WAR_HAMMER().get() ||
            item == ICPMItems.INSTANCE.getADAMANTIUM_WAR_HAMMER().get()) {
            return true;
        }

        return false;
    }
}
