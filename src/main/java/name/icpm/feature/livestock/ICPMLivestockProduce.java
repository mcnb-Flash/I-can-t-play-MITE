package name.icpm.feature.livestock;

import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.init.SoundEvents;

/**
 * R196 各畜种的 {@code produceGoods}。
 *
 * <p>判决源：{@code EntityCow.java:110-113}、{@code EntitySheep.java:266-268}、
 * {@code EntityPig.java:211-213}、{@code EntityChicken.java:102-115 / 202-208}。
 *
 * <p>产出的驱动在 {@link ICPMLivestock#tick}：每 100 tick 里，只要
 * {@code rand.nextInt(10) > 0}（九成概率）且这次 wellness 结算后状态良好，
 * 产出计数就 +1。所以一头吃得好、住得宽、喝得到水的动物，平均每 111 tick 攒一点。
 *
 * <p>牛把点数直接存成"奶量"（0..100，一桶要 100）；鸡要攒到 100 才可能掉羽毛、
 * 攒到 200 才可能下蛋，而且羽毛是 1/500、蛋是 1/20 的骰子 —— 一天下来大概一个蛋。
 */
public final class ICPMLivestockProduce {

    private static final String TAG_MILK = "milk";
    private static final String TAG_FEATHERS = "num_feathers";
    private static final String TAG_MAX_FEATHERS = "max_num_feathers";

    /** R196 {@code EntityCow} 构造里的 {@code setMilk(100)}。 */
    private static final int INITIAL_MILK = 100;
    /** R196 {@code ItemBucket} 的 {@code standard_volume} = 4，挤一桶要 {@code 4 * 25}。 */
    public static final int MILK_PER_BUCKET = 100;

    private static final int FEATHER_THRESHOLD = 100;
    private static final int EGG_THRESHOLD = 200;

    private ICPMLivestockProduce() {
    }

    public static void produceGoods(EntityAnimal animal) {
        if (animal.world.isRemote) {
            return;
        }
        if (animal instanceof EntityCow) {
            produceMilk((EntityCow) animal);
        } else if (animal instanceof EntityChicken) {
            produceChickenGoods((EntityChicken) animal);
        } else if (animal instanceof EntitySheep || animal instanceof EntityPig) {
            // R196：羊和猪的 produceGoods 只把计数清零（羊毛与肉由别的途径决定）
            ICPMLivestock.setProductionCounter(animal, 0);
        }
    }

    private static void produceMilk(EntityCow cow) {
        setMilk(cow, getMilk(cow) + ICPMLivestock.getProductionCounter(cow));
        ICPMLivestock.setProductionCounter(cow, 0);
    }

    private static void produceChickenGoods(EntityChicken chicken) {
        NBTTagCompound tag = milkTag(chicken);
        int counter = ICPMLivestock.getProductionCounter(chicken);

        if (counter >= FEATHER_THRESHOLD && chicken.getRNG().nextInt(FEATHER_THRESHOLD * 5) == 0) {
            gainFeather(chicken, tag);
            ICPMLivestock.setProductionCounter(chicken, counter - FEATHER_THRESHOLD);
            return;
        }
        if (counter >= EGG_THRESHOLD && chicken.getRNG().nextInt(20) == 0) {
            chicken.playSound(SoundEvents.ENTITY_CHICKEN_EGG, 1.0F,
                    (chicken.getRNG().nextFloat() - chicken.getRNG().nextFloat()) * 0.2F + 1.0F);
            chicken.entityDropItem(new ItemStack(Items.EGG), 0.0F);
            ICPMLivestock.setProductionCounter(chicken, counter - EGG_THRESHOLD);
        }
    }

    /** R196 {@code gainFeather}：身上没满就先挂身上，满了才掉出来。 */
    private static void gainFeather(EntityChicken chicken, NBTTagCompound tag) {
        ensureFeathers(chicken, tag);
        int current = tag.getInteger(TAG_FEATHERS);
        int max = tag.getInteger(TAG_MAX_FEATHERS);
        if (current < max) {
            tag.setInteger(TAG_FEATHERS, current + 1);
        } else {
            chicken.entityDropItem(new ItemStack(Items.FEATHER), 0.0F);
        }
    }

    /**
     * R196 {@code EntityChicken} 构造里的羽毛上限：
     * {@code rand(2)+1}，若结果大于 1 再掷一次硬币决定是否退回 1 —— 实际是 75% 为 1、25% 为 2。
     */
    private static void ensureFeathers(EntityChicken chicken, NBTTagCompound tag) {
        if (tag.getBoolean("feathers_initialized")) {
            return;
        }
        int max = chicken.getRNG().nextInt(2) + 1;
        if (max > 1 && chicken.getRNG().nextInt(2) == 0) {
            max--;
        }
        tag.setInteger(TAG_MAX_FEATHERS, max);
        tag.setInteger(TAG_FEATHERS, max);
        tag.setBoolean("feathers_initialized", true);
    }

    // ------------------------------------------------------------------ 奶量

    /** R196 {@code getMilk}：客户端读同步位，服务端读 NBT。 */
    public static int getMilk(EntityCow cow) {
        if (cow.world.isRemote) {
            return cow.getDataManager().get(ICPMLivestock.milkKey(cow));
        }
        NBTTagCompound tag = milkTag(cow);
        if (!tag.getBoolean("milk_initialized")) {
            tag.setInteger(TAG_MILK, INITIAL_MILK);
            tag.setBoolean("milk_initialized", true);
            cow.getDataManager().set(ICPMLivestock.milkKey(cow), INITIAL_MILK);
        }
        return tag.getInteger(TAG_MILK);
    }

    /** R196 {@code setMilk}：夹到 0..100 并同步。 */
    public static void setMilk(EntityCow cow, int value) {
        int clamped = Math.max(0, Math.min(100, value));
        milkTag(cow).setInteger(TAG_MILK, clamped);
        if (!cow.world.isRemote) {
            cow.getDataManager().set(ICPMLivestock.milkKey(cow), clamped);
        }
    }

    private static NBTTagCompound milkTag(EntityAnimal animal) {
        NBTTagCompound root = animal.getEntityData();
        if (root.getTagId("ICPM_Livestock") != 10) {
            root.setTag("ICPM_Livestock", new NBTTagCompound());
        }
        return root.getCompoundTag("ICPM_Livestock");
    }
}
