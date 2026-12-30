package name.icpm.feature.mob.undead;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

/**
 * R196 {@code EntityLiving.tryDisableNearbyLightSource()}（{@code EntityLiving.java:1298-1325}）
 * 的 1.12.2 移植：怪物在未被玩家攻击且玩家距离 &gt; 4 格时，掐灭身旁 ±1 范围内的
 * 火把 / 红石火把，或把南瓜灯变回南瓜并掉出火把。
 *
 * <p>只有 {@code EntityShadow} 与 {@code EntityInvisibleStalker} 调用它（R196 调用点仅此两处），
 * 所以放在本包而不是改 {@code EntityLiving} 的 mixin。</p>
 *
 * <p>R196 的 {@code recentlyHit == 0} 判据在 1.12.2 是 protected 字段，
 * 本类在 {@code net.minecraft} 包外无法直读，故由调用方以参数传入。</p>
 */
public final class ICPMLightSourceDisabler {

    private ICPMLightSourceDisabler() {
    }

    /**
     * @param recentlyHit 等价于 R196 的 {@code this.recentlyHit != 0}
     * @return 是否掐灭了一处光源（R196 同样返回 boolean）
     */
    public static boolean tryDisable(EntityLiving entity, boolean recentlyHit) {
        if (entity.world.isRemote || recentlyHit) {
            return false;
        }
        // R196 distanceToNearestPlayer() > 4.0
        if (entity.world.getClosestPlayer(entity.posX, entity.posY, entity.posZ, 4.0D, false) != null) {
            return false;
        }
        int x = MathHelper.floor(entity.posX);
        int y = MathHelper.floor(entity.posY);
        int z = MathHelper.floor(entity.posZ);
        int maxDy = 1 + (int) entity.height;
        for (int dx = -1; dx <= 1; ++dx) {
            for (int dy = -1; dy <= maxDy; ++dy) {
                for (int dz = -1; dz <= 1; ++dz) {
                    BlockPos pos = new BlockPos(x + dx, y + dy, z + dz);
                    IBlockState state = entity.world.getBlockState(pos);
                    Block block = state.getBlock();

                    if (block == Blocks.TORCH || block == Blocks.REDSTONE_TORCH) {
                        entity.world.setBlockToAir(pos);
                        block.dropBlockAsItem(entity.world, pos, state, 0);
                        playPop(entity, pos);
                        return true;
                    }

                    if (block == Blocks.LIT_PUMPKIN) {
                        entity.world.setBlockState(pos, Blocks.PUMPKIN.getDefaultState(), 3);
                        EntityItem item = new EntityItem(entity.world,
                                pos.getX(), pos.getY(), pos.getZ(), new ItemStack(Blocks.TORCH));
                        item.setPickupDelay(10);
                        entity.world.spawnEntity(item);
                        playPop(entity, pos);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** R196：{@code random.pop}，音量 0.05，音调随机 1±0.7 加倍。 */
    private static void playPop(EntityLiving entity, BlockPos pos) {
        entity.world.playSound(null, pos, SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.NEUTRAL, 0.05F,
                ((entity.getRNG().nextFloat() - entity.getRNG().nextFloat()) * 0.7F + 1.0F) * 2.0F);
    }
}
