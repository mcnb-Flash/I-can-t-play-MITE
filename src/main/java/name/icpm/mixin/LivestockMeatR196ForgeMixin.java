package name.icpm.mixin;

import name.icpm.common.ICPMEnchantEffects;
import name.icpm.entity.LivestockState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Donkey;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Mule;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A4 · 牛/猪/羊/马掉落 R196 全量对齐 —— R196 EntityCow/EntityPig/EntitySheep/EntityHorse.dropFewItems 忠实移植：
 * 不健康动物不掉肉（仅皮革/羊毛）。燃烧→熟食。马额外掉皮革 1..3 + 牛肉。
 * 取代 vanilla 常掉 1..3 肉。
 * 1.20.1 dropFromLootTable 无 ServerLevel 形参，level 从实体自取（掉落仅服务端）。
 */
@Mixin(LivingEntity.class)
public abstract class LivestockMeatR196ForgeMixin {

    @Inject(method = "dropFromLootTable(Lnet/minecraft/world/damagesource/DamageSource;Z)V",
            at = @At("HEAD"), cancellable = true)
    private void icpm$r196LivestockMeat(DamageSource damageSource, boolean recentlyHitByPlayer, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        ServerLevel level = (ServerLevel) self.level();
        if (self instanceof Cow cow) {
            if (cow.isBaby()) {
                ci.cancel();
                return;
            }
            dropLeatherR196(cow, level);
            if (!isWell(self)) {
                ci.cancel();
                return;
            }
            int count = cowMeatCount(level, damageSource);
            ItemStack meat = new ItemStack(cow.isOnFire() ? Items.COOKED_BEEF : Items.BEEF, count);
            cow.spawnAtLocation(meat);
            ci.cancel();
            return;
        }
        if (self instanceof Pig pig) {
            if (pig.isBaby()) {
                ci.cancel();
                return;
            }
            if (!isWell(self)) {
                ci.cancel();
                return;
            }
            int count = pigMeatCount(level, damageSource);
            ItemStack meat = new ItemStack(pig.isOnFire() ? Items.COOKED_PORKCHOP : Items.PORKCHOP, count);
            pig.spawnAtLocation(meat);
            ci.cancel();
            return;
        }
        if (self instanceof Sheep sheep) {
            if (sheep.isBaby()) {
                ci.cancel();
                return;
            }
            if (!sheep.isSheared() && !sheep.isOnFire() && level.random.nextInt(2) == 0) {
                Item wool = woolForColor(sheep);
                if (wool != null) {
                    sheep.spawnAtLocation(new ItemStack(wool, 1));
                }
            }
            if (isWell(self)) {
                int count = sheepMeatCount(level, damageSource);
                ItemStack meat = new ItemStack(sheep.isOnFire() ? Items.COOKED_MUTTON : Items.MUTTON, count);
                sheep.spawnAtLocation(meat);
            }
            if (level.random.nextInt(2) == 0) {
                sheep.spawnAtLocation(new ItemStack(Items.LEATHER, 1));
            }
            ci.cancel();
            return;
        }
        if (self instanceof Horse || self instanceof Donkey || self instanceof Mule) {
            AbstractHorse horse = (AbstractHorse) self;
            if (horse.isBaby()) {
                ci.cancel();
                return;
            }
            int leather = level.random.nextInt(3) + 1;
            for (int i = 0; i < leather; i++) {
                horse.spawnAtLocation(new ItemStack(Items.LEATHER, 1));
            }
            int numDrops = 1 + level.random.nextInt(1 + butcheringLevel(level, damageSource));
            if (horse instanceof Horse) {
                numDrops += level.random.nextInt(2);
            }
            Item beef = horse.isOnFire() ? Items.COOKED_BEEF : Items.BEEF;
            for (int i = 0; i < numDrops; i++) {
                horse.spawnAtLocation(new ItemStack(beef, 1));
            }
            ci.cancel();
        }
    }

    private static void dropLeatherR196(Cow cow, ServerLevel level) {
        int n = level.random.nextInt(3) + 1;
        cow.spawnAtLocation(new ItemStack(Items.LEATHER, n));
    }

    private static int cowMeatCount(ServerLevel level, DamageSource damageSource) {
        int butcher = butcheringLevel(level, damageSource);
        int count = level.random.nextInt(3) + 1 + level.random.nextInt(butcher + 1);
        if (count == 1 && level.random.nextInt(2) == 0) {
            count++;
        }
        return count;
    }

    private static int pigMeatCount(ServerLevel level, DamageSource damageSource) {
        int butcher = butcheringLevel(level, damageSource);
        return level.random.nextInt(3) + 1 + level.random.nextInt(butcher + 1);
    }

    private static int sheepMeatCount(ServerLevel level, DamageSource damageSource) {
        int butcher = butcheringLevel(level, damageSource);
        int count = level.random.nextInt(2) + level.random.nextInt(butcher + 1);
        if (count < 1) {
            count = 1;
        }
        return count;
    }

    private static Item woolForColor(Sheep sheep) {
        try {
            String name = sheep.getColor().getName();
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("minecraft", name + "_wool"));
            return item == Items.AIR ? Items.WHITE_WOOL : item;
        } catch (Exception e) {
            return Items.WHITE_WOOL;
        }
    }

    private static int butcheringLevel(ServerLevel level, DamageSource damageSource) {
        Entity attacker = damageSource == null ? null : damageSource.getEntity();
        if (attacker instanceof Player player) {
            return ICPMEnchantEffects.INSTANCE.level(level, player.getMainHandItem(), "butchering");
        }
        return 0;
    }

    private static boolean isWell(Entity self) {
        return LivestockState.Companion.get(self).isWell();
    }
}
