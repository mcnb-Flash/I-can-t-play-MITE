package name.icpm.mixin;

import name.icpm.ICPMItems;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 僵尸系：稀有掉落（R196 dropFewItems 的 rare drop 分支）。
 *
 * <p>挂 {@code dropCustomDeathLoot} 的声明类 {@link LivingEntity}（1.20.1 中 dropCustomDeathLoot
 * 声明于 LivingEntity，Zombie 自身不重写），用 instanceof 过滤。村民僵尸（ZombieVillager，仍 extends
 * Zombie）掉种子类；标准掉铜/银/金/铁粒。
 *
 * <p>1.20.1 适配：dropCustomDeathLoot(DamageSource, int lootingLevel, boolean) 第三参直接为抢夺等级，
 * 无需手动查附魔。掉落池做成方法内局部数组，避免静态初始化访问 ICPMItems 触发注册表未就绪 NPE。
 */
@Mixin(LivingEntity.class)
public abstract class ZombieMiteDropForgeMixin {

    @Inject(method = "dropCustomDeathLoot", at = @At("RETURN"))
    private void icpm$rareDrop(DamageSource source, int lootingLevel, boolean recentlyHit, CallbackInfo ci) {
        if (!((Object) this instanceof Zombie self)) {
            return;
        }
        if (!recentlyHit) {
            return;
        }
        // 基础概率上限：村民僵尸 50、标准 200（R196 getBaseChanceOfRareDrop）
        boolean villager = self instanceof ZombieVillager;
        int base = villager ? 50 : 200;
        // R196 dropFewItems：nextInt(base) < 5 + looting*2（受抢夺 +2/级）
        if (self.getRandom().nextInt(base) >= 5 + lootingLevel * 2) {
            return;
        }
        Item[] pool = villager ? VILLAGER_DROPS() : STANDARD_DROPS();
        Item drop = pool[self.getRandom().nextInt(pool.length)];
        self.spawnAtLocation(new ItemStack(drop));
    }

    private static Item[] STANDARD_DROPS() {
        return new Item[]{
                Items.IRON_NUGGET, Items.GOLD_NUGGET,
                ICPMItems.INSTANCE.getSILVER_NUGGET().get()
        };
    }

    private static Item[] VILLAGER_DROPS() {
        return new Item[]{
                Items.WHEAT_SEEDS, Items.PUMPKIN_SEEDS, Items.MELON_SEEDS,
                Items.CARROT, Items.POTATO
        };
    }
}
