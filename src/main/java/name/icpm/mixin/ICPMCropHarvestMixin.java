package name.icpm.mixin;

import name.icpm.common.ICPMEnchantEffects;
import name.icpm.common.ICPMFarmlandFertility;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ICPM 收获附魔（R196 {@code EnchantmentHarvesting} + {@code BlockCrops.dropBlockAsEntityItem} 移植）：
 * 镰刀/锄/战锄破坏成熟作物时按 R196 概率额外掉落【作物本体】。
 */
@Mixin(ServerPlayerGameMode.class)
public abstract class ICPMCropHarvestMixin {

    /** 破坏前处理（方块仍在）：若为成熟作物且手持收获附魔，额外掉落（R196 收获量加成） */
    @Inject(method = "destroyBlock", at = @At("HEAD"))
    private void icpm$harvestingHead(BlockPos blockPos, CallbackInfoReturnable<Boolean> cir) {
        ServerPlayerGameMode gameMode = (ServerPlayerGameMode) (Object) this;
        ServerPlayer player = ((ServerPlayerGameModeAccessor) gameMode).icpm$getPlayer();
        if (player == null || player.level().isClientSide()) {
            return;
        }
        ServerLevel level = (ServerLevel) player.level();
        BlockState state = level.getBlockState(blockPos);
        if (!(state.getBlock() instanceof CropBlock crop) || !crop.isMaxAge(state)) {
            return;
        }
        // (a) R196 ItemHoe.java:108-114（ItemMattock / ItemScythe 同款）：收获成熟作物时，
        //     以 getEnchantmentLevelFraction(fertility) = 等级/5 的概率把下方耕地重设为已施肥。
        int fertLvl = ICPMEnchantEffects.level(level, player.getMainHandItem(), "fertility");
        if (fertLvl > 0 && player.getRandom().nextFloat() < (float) fertLvl / 5.0f) {
            ICPMFarmlandFertility.add(level.dimension(), blockPos.below(), 1);
        }
        // (b) R196 BlockCrops.java:311-321：
        //     成熟作物掉 getCropItem()（【作物本体】，非种子），quantity = getMatureYield()，
        //     chance = 1.0 + 0.5 * (level/5)（满级 1.5 倍，Block.java:1362-1367 的 >1 额外掉落）。
        //     且要求 ItemTool.isEffectiveAgainstBlock —— 平台表达：harvesting 附魔 tag
        //     (hoe_scythe) 已把可附魔工具限定为 R196 同款三类（hoe/镰/战锄），等价满足。
        int lvl = ICPMEnchantEffects.level(player.level(), player.getMainHandItem(), "harvesting");
        if (lvl <= 0) {
            return;
        }
        // 注：R196 收获**不消耗**耕地肥力 —— 唯一的消耗点是 BlockCrops.java:124-125
        //（作物生长成功时 1/256 概率取消施肥），故此处不再扣肥力。
        ItemLike seed = ((CropBlockAccessor) crop).icpm$getBaseSeedId();
        ItemStack cropItem = null;
        for (ItemStack drop : Block.getDrops(state, level, blockPos, null)) {
            if (!drop.isEmpty() && seed != null && !drop.is(seed.asItem())) {
                cropItem = drop.copy();
                break;
            }
        }
        if (cropItem == null) {
            return;
        }
        // 1.21 原版 loot 已掉本体 1 份；这里补 R196 chance 中的 0.5*(level/5) 额外部分。
        float bonusChance = 0.5f * ((float) lvl / 5.0f);
        if (player.getRandom().nextFloat() >= bonusChance) {
            return;
        }
        double x = blockPos.getX() + 0.5;
        double y = blockPos.getY() + 0.5;
        double z = blockPos.getZ() + 0.5;
        ItemEntity itemEntity = new ItemEntity(level, x, y, z, cropItem);
        itemEntity.setDefaultPickUpDelay();
        level.addFreshEntity(itemEntity);
    }
}
