package name.icpm.feature.mob;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;

/**
 * R196 {@code EntityWeb}（吐丝弹射物，1.12.2 移植）。
 *
 * <p>R196：继承 EntityThrowable，命中后把 {@code Block.web}（蛛网）放到命中点，
 * 燃烧态（恶魔蛛 / 着火）时点燃四周。本端忠实复刻该行为。</p>
 */
public class EntityWeb extends EntityThrowable {

    /** 是否燃烧：恶魔蛛或发射者着火时为 true，命中时点燃蛛网与四周。 */
    public boolean burning = false;

    public EntityWeb(World world) {
        super(world);
    }

    public EntityWeb(World world, EntityLivingBase thrower) {
        super(world, thrower);
    }

    public EntityWeb(World world, double x, double y, double z) {
        super(world, x, y, z);
    }

    @Override
    protected void onImpact(RayTraceResult result) {
        if (this.world.isRemote) {
            return;
        }
        if (result.typeOfHit == RayTraceResult.Type.ENTITY
                && result.entityHit instanceof EntityLivingBase) {
            this.placeWeb(result.entityHit.getPosition());
        } else if (result.typeOfHit == RayTraceResult.Type.BLOCK) {
            BlockPos pos = result.getBlockPos();
            if (pos != null) {
                this.placeWeb(pos.offset(result.sideHit));
            }
        }
        this.setDead();
    }

    private void placeWeb(BlockPos pos) {
        if (pos == null) {
            return;
        }
        BlockPos target;
        if (this.world.isAirBlock(pos)) {
            target = pos;
        } else if (this.world.isAirBlock(pos.up())) {
            target = pos.up();
        } else {
            return;
        }
        if (this.world.getBlockState(target).getBlock() != Blocks.WEB) {
            this.world.setBlockState(target, Blocks.WEB.getDefaultState());
        }
        if (this.burning) {
            for (EnumFacing facing : EnumFacing.values()) {
                BlockPos p = target.offset(facing);
                if (this.world.isAirBlock(p)) {
                    this.world.setBlockState(p, Blocks.FIRE.getDefaultState());
                }
            }
        }
    }
}
