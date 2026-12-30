package name.icpm.mixin;

import name.icpm.item.ICPMBucketRules;
import name.icpm.item.ICPMItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 炼药锅容器交互（`BlockCauldron.java:94-169`）：
 * 自定义金属桶（ItemVessel，容量截断到 3）与碗（容量 1）按容量装/取锅水。
 * 玻璃瓶/水瓶/染甲清洗由 1.21 原版 {@code CauldronInteraction} 内建，此处只补 vessel 部分。
 *
 * <p>R196 容量：`ItemBucket` standard_volume=4→截断 3、`ItemBowl`=1（BlockCauldron.java:108-113）。
 * 1.21.11 水位属性为 {@code LayeredCauldronBlock.LEVEL}（1..3）；0 表示空锅方块
 * {@link Blocks#CAULDRON}。
 */
@Mixin(AbstractCauldronBlock.class)
public abstract class CauldronR196Mixin {

    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void icpm$r196Vessel(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                 Player player, InteractionHand hand, BlockHitResult hit,
                                 CallbackInfoReturnable<InteractionResult> cir) {
        if (!(level instanceof ServerLevel) || state.getBlock() != Blocks.WATER_CAULDRON) {
            return;
        }
        Item item = stack.getItem();
        int volume = state.getValue(LayeredCauldronBlock.LEVEL); // 1..3
        ItemStack result = null;
        int newVolume = volume;

        // 空碗装 1 格水（R196 ItemBowl standard_volume=1）
        if (item == Items.BOWL && volume >= 1) {
            result = new ItemStack(ICPMItems.WATER_BOWL);
            newVolume = volume - 1;
        }
        // 水碗倒回锅（容量 1）
        else if (item == ICPMItems.WATER_BOWL && volume < 3) {
            result = new ItemStack(Items.BOWL);
            newVolume = volume + 1;
        }
        // 自定义金属空桶 / 水桶（容量截断到 3）
        else if (item instanceof BucketItem && ICPMBucketRules.isR196Bucket(stack)) {
            String metal = ICPMBucketRules.metalOf(stack);
            String kind = icpm$contentKind(stack, metal);
            if ("empty".equals(kind) && volume >= 3) {
                Item water = ICPMBucketRules.waterBucketOf(metal);
                if (water != null) {
                    result = new ItemStack(water);
                    newVolume = 0;
                }
            } else if ("water".equals(kind) && volume < 3) {
                Item empty = ICPMBucketRules.emptyBucketOf(metal);
                if (empty != null) {
                    result = new ItemStack(empty);
                    newVolume = 3;
                }
            }
        }

        if (result == null) {
            return;
        }
        // 创造模式不消耗容器（R196 BlockCauldron.java:119-121 等），但锅水量照常变化。
        if (!player.isCreative()) {
            ItemStack transformed = ItemUtils.createFilledResult(stack, player, result);
            cir.setReturnValue(InteractionResult.SUCCESS.heldItemTransformedTo(transformed));
        } else {
            cir.setReturnValue(InteractionResult.SUCCESS);
        }
        level.playSound(null, pos,
                newVolume > volume ? SoundEvents.BUCKET_EMPTY : SoundEvents.BUCKET_FILL,
                SoundSource.BLOCKS, 1.0f, 1.0f);
        if (newVolume <= 0) {
            level.setBlockAndUpdate(pos, Blocks.CAULDRON.defaultBlockState());
        } else {
            level.setBlockAndUpdate(pos, Blocks.WATER_CAULDRON.defaultBlockState()
                    .setValue(LayeredCauldronBlock.LEVEL, newVolume));
        }
    }

    /** 区分空/水桶（按 ICPMBuckets 索引比对，避免依赖 BucketItem.getContent 的映射名差异）。 */
    private static String icpm$contentKind(ItemStack stack, String metal) {
        Item item = stack.getItem();
        if (item == ICPMBucketRules.emptyBucketOf(metal)) {
            return "empty";
        }
        if (item == ICPMBucketRules.waterBucketOf(metal)) {
            return "water";
        }
        return "other";
    }
}
