package name.icpm.mixin;

import name.icpm.curse.ICPMCurse;
import name.icpm.curse.ICPMCurseManager;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 诅咒——恐惧系（R196 Entity.java:2493 / EntityArachnid:274 / EntityCreeper:226 / EntityWolf:630）：
 * 受 fear_of_* 诅咒的玩家近战攻击对应生物（亡灵/蛛/狼/苦力怕）时，3/4 概率攻击不发起
 * （R196 canBeAttackedBy → false → Minecraft.tryClickEntity:1166 cancel_swing=true，玩家挥空）。
 *
 * <p>忠实性口径：R196 在客户端 Mouse click 判定 canBeAttackedBy（源码要求 client only），
 * 但诅咒状态在 1.21.11 只服务端可查（ICPMCurseManager.isCursed 内建 isClientSide 守卫）。
 * 故在服务端权威的 Player.attack 入口拦截：诅咒命中且 3/4 命中时 ci.cancel() —— 攻击不生效，
 * 与 R196「玩家打不到」功能等价且防作弊。此为平台受限下的忠实映射，非"激怒怪物反咬"
 * （此前 mistake：CurseFearMixin 注入 LivingEntity.hurtServer 做 mob.setTarget，语义完全相反）。
 */
@Mixin(Player.class)
public abstract class CurseFearMixin {

    private static final TagKey<EntityType<?>> UNDEAD =
            TagKey.create(Registries.ENTITY_TYPE, Identifier.parse("minecraft:undead"));

    private static ICPMCurse fearCurseFor(LivingEntity victim) {
        if (victim.getType().is(UNDEAD)) {
            return ICPMCurse.FEAR_OF_UNDEAD;
        }
        if (victim instanceof Spider) {
            return ICPMCurse.FEAR_OF_SPIDERS;
        }
        if (victim instanceof Wolf) {
            return ICPMCurse.FEAR_OF_WOLVES;
        }
        if (victim instanceof Creeper) {
            return ICPMCurse.FEAR_OF_CREEPERS;
        }
        return null;
    }

    /**
     * 服务端玩家近战攻击发起时：目标属于四类恐惧生物之一、且玩家受对应诅咒时，
     * 3/4 概率取消攻击（R196 canBeAttackedBy → false）。
     */
    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void icpm$fearPreventAttack(Entity target, CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (self.level().isClientSide()) {
            return; // 诅咒状态仅服务端可查
        }
        if (!(target instanceof LivingEntity victim)) {
            return;
        }
        ICPMCurse fear = fearCurseFor(victim);
        if (fear == null) {
            return;
        }
        // R196: rand.nextInt(4) > 0 → 3/4 概率 canBeAttackedBy=false
        if (ICPMCurseManager.isCursed(self, fear, true)
                && victim.getRandom().nextInt(4) > 0) {
            ci.cancel(); // 攻击不发起（玩家挥空）
        }
    }
}
