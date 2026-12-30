package name.icpm.mixin;

import name.icpm.common.ICPMMoonPhase;
import name.icpm.common.ICPMTension;
import name.icpm.entity.ICPMEntities;
import name.icpm.entity.ai.ZombieMiteState;
import name.icpm.entity.monster.GiantZombieEntity;
import name.icpm.ICPMItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/**
 * 僵尸系：生成时按 MITE 规则设置聪明（1/8 天生）与首领（张力×0.05，maxHealth 加成），
 * 并随机持械。血月地表自然刷新的普通僵尸 1/200 替换为巨型僵尸。
 * 挂 Mob.finalizeSpawn（Zombie 自身不重写 finalizeSpawn，用 instanceof 过滤）。
 */
@Mixin(Mob.class)
public abstract class ZombieMiteSpawnForgeMixin {

    @Inject(method = "finalizeSpawn", at = @At("TAIL"))
    private void icpm$finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                    MobSpawnType reason, SpawnGroupData data, CompoundTag tag,
                                    CallbackInfoReturnable<SpawnGroupData> cir) {
        if (!((Object) this instanceof Zombie self)) {
            return;
        }
        if (self.level().isClientSide()) {
            return;
        }
        if (self instanceof GiantZombieEntity) {
            return; // 巨型僵尸自身的 finalizeSpawn 不再进入本替换块
        }

        // 血月地表自然刷新普通僵尸 → 1/200 替换为巨型僵尸
        if (self.getType() == EntityType.ZOMBIE
                && reason == MobSpawnType.NATURAL
                && ICPMMoonPhase.INSTANCE.isBloodMoonNight(self.level())
                && self.level().canSeeSky(self.blockPosition())
                && self.getRandom().nextInt(200) == 0) {
            ServerLevel serverLevel = (ServerLevel) self.level();
            GiantZombieEntity giant = new GiantZombieEntity(
                    ICPMEntities.INSTANCE.getGIANT_ZOMBIE().get(), serverLevel);
            giant.setPos(self.getX(), self.getY(), self.getZ());
            giant.setYRot(self.getYRot());
            giant.setXRot(self.getXRot());
            giant.finalizeSpawn(serverLevel, difficulty, reason, data, tag);
            serverLevel.addFreshEntity(giant);
            self.discard();
            return;
        }

        ZombieMiteState.Entry entry = ZombieMiteState.INSTANCE.get(self);
        // 聪明：1/8 天生概率
        if (self.getRandom().nextInt(8) == 0) {
            entry.setSmart(true);
        }
        // 首领：随区块张力概率（R196: tension * 0.05）
        float tension = ICPMTension.INSTANCE.getTension(self.level(), self);
        if (self.getRandom().nextFloat() < tension * 0.05F) {
            entry.setLeader(true);
            AttributeInstance maxHp = self.getAttribute(Attributes.MAX_HEALTH);
            if (maxHp != null) {
                double bonus = self.getRandom().nextDouble() * 3.0 + 1.0;
                maxHp.addTransientModifier(new AttributeModifier(
                        "icpm:zombie.leader",
                        bonus, AttributeModifier.Operation.ADDITION));
                self.setHealth(self.getMaxHealth());
            }
        }

        // R196 addRandomWeapon：随机持械（锈铁工具未移植，以 flint/silver/wood 系替代）
        if (!self.getMainHandItem().isEmpty()) {
            return;
        }
        boolean villager = self instanceof ZombieVillager;
        float chance = villager ? 0.2F : 0.05F;
        if (self.getRandom().nextFloat() >= chance) {
            return;
        }
        long day = (self.level().getGameTime() + 6000L) / 24000L + 1L;
        List<Item> items = new ArrayList<>();
        List<Integer> weights = new ArrayList<>();
        addWeighted(items, weights, Items.WOODEN_SHOVEL, 1);
        addWeighted(items, weights, ICPMItems.INSTANCE.getFLINT_KNIFE().get(), 2);
        addWeighted(items, weights, ICPMItems.INSTANCE.getFLINT_SHOVEL().get(), 1);
        if (day >= 10L) {
            addWeighted(items, weights, ICPMItems.INSTANCE.getFLINT_HATCHET().get(), 1);
        }
        if (villager) {
            addWeighted(items, weights, ICPMItems.INSTANCE.getSILVER_SCYTHE().get(), 1);
            addWeighted(items, weights, ICPMItems.INSTANCE.getSILVER_MATTOCK().get(), 1);
            if (day >= 10L) addWeighted(items, weights, ICPMItems.INSTANCE.getSILVER_SHOVEL().get(), 1);
            if (day >= 20L) addWeighted(items, weights, ICPMItems.INSTANCE.getSILVER_HATCHET().get(), 1);
        } else {
            addWeighted(items, weights, Items.WOODEN_SWORD, 1);
            addWeighted(items, weights, ICPMItems.INSTANCE.getSILVER_SWORD().get(), 1);
            addWeighted(items, weights, ICPMItems.INSTANCE.getSILVER_DAGGER().get(), 1);
            addWeighted(items, weights, ICPMItems.INSTANCE.getFLINT_AXE().get(), 1);
        }
        int total = 0;
        for (int w : weights) {
            total += w;
        }
        int roll = self.getRandom().nextInt(total);
        for (int i = 0; i < items.size(); i++) {
            roll -= weights.get(i);
            if (roll < 0) {
                self.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(items.get(i)));
                break;
            }
        }
    }

    private static void addWeighted(List<Item> items, List<Integer> weights, Item item, int weight) {
        items.add(item);
        weights.add(weight);
    }
}
