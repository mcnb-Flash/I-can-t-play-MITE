package name.icpm.feature.mob.spider;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * R196 {@code EntityPhaseSpider}（相位蛛，1.12.2 移植）。
 *
 * <p>R196：{@code EntityPhaseSpider extends EntityWoodSpider}。attackDamage 3.0；
 * 受击时若可闪避（非落/火/魔）且有闪避次数则瞬移脱身、免伤；
 * 闪避次数 2~4，每 100 tick 回复 1；经验值 ×2。</p>
 *
 * <p>平台取舍（记录口径，非跳过）：R196 沿 AI 路径逐点或远离攻击者瞬移（依赖 MITE 路径/方块射线
 * API），本端实现等效的「朝目标附近安全点闪现 + 受击远离攻击者闪避」瞬移，落点合法性以实心地面/
 * 碰撞盒/液体校验保证。</p>
 */
public class EntityPhaseSpider extends EntityWoodSpider {

    private int max_num_evasions;
    private int num_evasions;

    public EntityPhaseSpider(World world) {
        super(world);
        if (world != null && !world.isRemote) {
            this.max_num_evasions = this.num_evasions = this.rand.nextInt(3) + 2;
        }
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(3.0D);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound nbt) {
        super.writeEntityToNBT(nbt);
        nbt.setByte("max_num_evasions", (byte) this.max_num_evasions);
        nbt.setByte("num_evasions", (byte) this.num_evasions);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound nbt) {
        super.readEntityFromNBT(nbt);
        this.max_num_evasions = nbt.getByte("max_num_evasions");
        this.num_evasions = nbt.getByte("num_evasions");
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (this.world.isRemote) {
            return;
        }
        // R196：每 100 tick 回复 1 次闪避（不超过上限）。
        if (this.num_evasions < this.max_num_evasions && this.ticksExisted % 100 == 0) {
            ++this.num_evasions;
        }
        // R196：沿路径/朝目标周期瞬移（简化：朝目标附近安全点闪现）。
        EntityLivingBase target = this.getAttackTarget();
        if (target != null && this.num_evasions > 0 && this.ticksExisted % 80 == 0
                && this.rand.nextFloat() < 0.25F) {
            double dx = target.posX - this.posX;
            double dz = target.posZ - this.posZ;
            double len = Math.sqrt(dx * dx + dz * dz);
            if (len > 1.0D) {
                double nx = this.posX + dx / len * 4.0D;
                double nz = this.posZ + dz / len * 4.0D;
                if (this.tryTeleportTo(nx, this.posY, nz)) {
                    --this.num_evasions;
                }
            }
        }
    }

    public boolean tryTeleportTo(double posX, double posY, double posZ) {
        if (this.isDead || this.getHealth() <= 0.0F) {
            return false;
        }
        int x = MathHelper.floor(posX);
        int z = MathHelper.floor(posZ);
        int y = MathHelper.floor(posY);
        if (y < 1 || !this.world.isBlockLoaded(new BlockPos(x, y, z))) {
            return false;
        }
        // 向下找第一个实心地面作为落脚下方方块
        while (y > 1 && !this.world.getBlockState(new BlockPos(x, y, z)).getMaterial().isSolid()) {
            --y;
            posY -= 1.0D;
        }
        // 头顶实心或脚下液体 → 不可落
        if (this.world.getBlockState(new BlockPos(x, y + 1, z)).getMaterial().isSolid()) {
            return false;
        }
        if (this.world.getBlockState(new BlockPos(x, y, z)).getMaterial().isLiquid()) {
            return false;
        }
        double dx = posX - this.posX;
        double dy = posY - this.posY;
        double dz = posZ - this.posZ;
        AxisAlignedBB bb = this.getEntityBoundingBox().offset(dx, dy, dz);
        if (!this.world.getCollisionBoxes(this, bb).isEmpty()) {
            return false;
        }
        if (this.world.containsAnyLiquid(bb)) {
            return false;
        }
        this.playSound(SoundEvents.ENTITY_ENDERMEN_TELEPORT, 1.0F, 1.0F);
        this.setPosition(posX, posY, posZ);
        return true;
    }

    public boolean tryTeleportAwayFrom(Entity entity, double minDistance) {
        if (this.isDead || this.getHealth() <= 0.0F) {
            return false;
        }
        double minSq = minDistance * minDistance;
        int x = MathHelper.floor(this.posX);
        int y = MathHelper.floor(this.posY);
        int z = MathHelper.floor(this.posZ);
        double threatX = entity == null ? this.posX : entity.posX;
        double threatZ = entity == null ? this.posZ : entity.posZ;
        for (int attempt = 0; attempt < 64; ++attempt) {
            int dx = this.rand.nextInt(11) - 5;
            int dy = this.rand.nextInt(9) - 4;
            int dz = this.rand.nextInt(11) - 5;
            if (Math.abs(dx) < 3 && Math.abs(dz) < 3) {
                continue;
            }
            int tryX = x + dx;
            int tryY = y + dy;
            int tryZ = z + dz;
            double tryPosX = (double) tryX + 0.5D;
            double tryPosZ = (double) tryZ + 0.5D;
            double ddx = tryPosX - threatX;
            double ddz = tryPosZ - threatZ;
            if (ddx * ddx + ddz * ddz < minSq) {
                continue;
            }
            if (tryY < 1 || !this.world.isBlockLoaded(new BlockPos(tryX, tryY, tryZ))) {
                continue;
            }
            if (this.tryTeleportTo(tryPosX, (double) tryY, tryPosZ)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        boolean canEvade = true;
        // R196：落/火/魔（含毒）伤害不可闪避。
        if (source == DamageSource.FALL || source.isFireDamage() || source.isMagicDamage()) {
            canEvade = false;
        }
        if (canEvade && this.num_evasions > 0) {
            --this.num_evasions;
            Entity immediate = source.getImmediateSource();
            if (immediate == null) {
                immediate = source.getTrueSource();
            }
            if (this.tryTeleportAwayFrom(immediate, 3.0D)) {
                return false; // 闪避成功，免伤
            }
        }
        return super.attackEntityFrom(source, amount);
    }

    @Override
    public int getExperiencePoints(EntityPlayer player) {
        return super.getExperiencePoints(player) * 2;
    }
}
