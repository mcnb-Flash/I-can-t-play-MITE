package name.icpm.feature.underworld;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

/**
 * R196 {@code EntityLongdeadGuardian.java:14-95}，逐行移植。
 *
 * <p>核心是「远程 / 近战换武器」：生成时若手持古金属弓，就在 {@code stowed_item_stack}
 * 里备一把古金属匕首；之后每 10 tick（{@code ticksExisted + entityId*47}，
 * {@code Entity.java:353-355} 的打散）看与目标的距离，
 * 持弓且距离 &lt; 5 换匕首、持近战且距离 &gt; 6 换回弓；主手空了立即换。
 *
 * <p><b>平台差异（记录口径，不是取舍）</b>：
 * <ul>
 *   <li>R196 {@code ItemDagger} 是独立类，本端匕首复用 {@code ItemSword}
 *       （{@code ICPMAdvancedMetals} 的 {@code dagger} spec），没有 {@code instanceof} 可判；
 *       {@link #canStowItem} 改按 {@code icpm:*_dagger} 注册名判定。</li>
 *   <li>R196 {@code getSkeletonType()} 返回 int（0 普通 / 1 凋零 / 2 MITE 自带木棒型），
 *       1.12.2 把类型拆成 {@code EntitySkeleton} / {@code EntityWitherSkeleton} /
 *       {@code EntityStray} 三个类；本类继承的 {@code EntitySkeleton} 恒等于 0 型，
 *       故 {@code canStowItem} 的类型门恒通过。</li>
 *   <li>R196 {@code canSeeTarget(true)} 的 {@code ignore_leaves} 参数在 1.12.2
 *       {@code EntitySenses.canSee(Entity)} 没有，按「不忽略树叶」处理。</li>
 *   <li>R196 {@code canNeverPickUpItem(Item)} 是 {@code EntityLiving} 的逐件拾取闸门，
 *       1.12.2 只有总开关 {@code canPickUpLoot()}，无逐件钩子；
 *       方法保留为公开判定（供自检/后续接线），未挂到拾取链上。</li>
 *   <li>R196 {@code EntityArrow.java:367} 给守卫射出的箭 {@code min_damage += 3}，
 *       依赖整条 MITE 箭材质/伤害体系（{@code ItemArrow.getDamage()}），
 *       本端该体系尚未移植，属独立缺口，不在本类里用近似数值顶替。</li>
 * </ul>
 */
public class EntityLongdeadGuardian extends EntityLongdead {

    private ItemStack stowedItemStack = ItemStack.EMPTY;

    public EntityLongdeadGuardian(World world) {
        super(world);
    }

    /** {@code EntityLongdeadGuardian.java:22-28 addRandomWeapon}（1.12.2 的装备入口）。 */
    @Override
    protected void setEquipmentBasedOnDifficulty(DifficultyInstance difficulty) {
        super.setEquipmentBasedOnDifficulty(difficulty);
        if (isHoldingRangedWeapon()) {
            Item dagger = getReg("ancient_metal_dagger");
            if (dagger != null) {
                this.stowedItemStack = new ItemStack(dagger);
            }
        }
    }

    /** {@code :30-37 readEntityFromNBT}。 */
    @Override
    public void readEntityFromNBT(NBTTagCompound compound) {
        super.readEntityFromNBT(compound);
        this.stowedItemStack = compound.hasKey("stowed_item_stack")
                ? new ItemStack(compound.getCompoundTag("stowed_item_stack"))
                : ItemStack.EMPTY;
    }

    /** {@code :39-47 writeEntityToNBT}。 */
    @Override
    public void writeEntityToNBT(NBTTagCompound compound) {
        super.writeEntityToNBT(compound);
        if (!this.stowedItemStack.isEmpty()) {
            compound.setTag("stowed_item_stack",
                    this.stowedItemStack.writeToNBT(new NBTTagCompound()));
        }
    }

    public ItemStack getStowedItemStack() {
        return this.stowedItemStack;
    }

    /** {@code :53-57}。 */
    public void swapHeldItemStackWithStowed() {
        ItemStack stowed = this.stowedItemStack;
        this.stowedItemStack = this.getHeldItemMainhand();
        this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, stowed);
    }

    /**
     * {@code :59-64}：普通骷髅型才允许收匕首 / 弓。
     * 1.12.2 把 R196 的三种 {@code SkeletonType} 拆成了 {@code EntitySkeleton} /
     * {@code EntityWitherSkeleton} / {@code EntityStray} 三个类，本类继承的
     * {@code EntitySkeleton} 恒等价于 R196 的 0 型 → 类型门恒通过。
     */
    public boolean canStowItem(Item item) {
        if (item instanceof ItemBow) {
            return true;
        }
        ResourceLocation key = item.getRegistryName();
        return key != null && "icpm".equals(key.getNamespace())
                && key.getPath().endsWith("_dagger");
    }

    /** {@code :66-69}（1.12.2 无逐件拾取钩子，见类注释）。 */
    public boolean canNeverPickUpItem(Item item) {
        return !this.canStowItem(item);
    }

    /** {@code :71-74}。 */
    public boolean isHoldingRangedWeapon() {
        return this.getHeldItemMainhand().getItem() instanceof ItemBow;
    }

    /** {@code :77-95 onLivingUpdate}。 */
    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (this.stowedItemStack.isEmpty()) {
            return;
        }
        ItemStack held = this.getHeldItemMainhand();
        // R196 getTicksExistedWithOffset() = ticksExisted + entityId * 47
        int ticksWithOffset = this.ticksExisted + this.getEntityId() * 47;
        if (!held.isEmpty() && ticksWithOffset % 10 != 0) {
            return;
        }
        if (held.isEmpty()) {
            this.swapHeldItemStackWithStowed();
            return;
        }
        EntityLivingBase target = this.getAttackTarget();
        if (target == null || !this.getEntitySenses().canSee(target)) {
            return;
        }
        double distance = this.getDistance(target);
        if (this.isHoldingRangedWeapon()) {
            if (distance < 5.0D) {
                this.swapHeldItemStackWithStowed();
            }
        } else if (distance > 6.0D) {
            this.swapHeldItemStackWithStowed();
        }
    }
}
