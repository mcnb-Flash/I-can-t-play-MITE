package name.icpm.mixin;

import name.icpm.common.ICPMMoonPhase;
import name.icpm.entity.ICPMEntities;
import name.icpm.entity.monster.InfernalCreeperEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.biome.Biomes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 地狱苦力怕 50% 替换（R196 WorldServer.java 段落）+ 深度门控（合并 ICPMSpawnDepthGateMixin）。
 *
 * <pre>
 * 深度门控（仅主世界，R196 check_depth = isOverworld()）：
 *   Ghoul      : y &gt; 56 &amp;&amp; !bloodMoon                          → 跳过
 *   Wight      : y &gt; 48 &amp;&amp; !(bloodMoon &amp;&amp; freezing)            → 跳过
 *   VampireBat : y &gt; 48 &amp;&amp; !bloodMoon                          → 跳过
 *   Revenant   : y &gt; 44 &amp;&amp; !bloodMoon                          → 跳过
 *   Stalker    : y &gt; 40                                         → 跳过
 *   Shadow     : y &gt; 32 &amp;&amp; !(bloodMoon &amp;&amp; desert)             → 跳过
 *   普通蜘蛛    : canSeeSky &amp;&amp; rand.nextInt(4)==0               → 跳过（1/4）
 *   （BlackWidow 支省略：Forge 未注册该实体）
 * </pre>
 *
 * <p>1.20.1 适配：自然刷怪路径中，addFreshEntityWithPassengers 调用位于 6 参
 * spawnCategoryForPosition 内，故 @Redirect 直接作用于该调用。本 mixin 不影响刷怪蛋 / 刷怪笼 / 命令等其它路径。
 * 不使用 @WrapOperation：Forge 环境无 Carpet 等竞争 redirect 的 mod，@Redirect 独占槽位安全。
 * 深度门控与地狱苦力怕替换共用同一 redirect（同一目标方法只能有一个 @Redirect）。
 */
@Mixin(NaturalSpawner.class)
public abstract class ICPMInfernalCreeperSpawnForgeMixin {

    @Redirect(
        method = "spawnCategoryForPosition(Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/NaturalSpawner$SpawnPredicate;Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;)V",
        at = @At(value = "INVOKE",
                target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)V"))
    private void icpm$infernalCreeperReplace(ServerLevel level, Entity entity) {
        // 深度门控：不满足 R196 深度规则 → 放弃本次生成（实体不加入世界）
        if (entity instanceof Mob mob && icpm$isDepthGated(level, mob)) {
            return;
        }
        Entity toAdd = entity;
        if (entity instanceof Creeper creeper && !(entity instanceof InfernalCreeperEntity)) {
            BlockPos pos = creeper.blockPosition();
            // R196：主世界 + 夜晚 + 露天 → 75% 放弃本次生成
            if (level.dimension().equals(Level.OVERWORLD) && !level.isDay()
                    && level.random.nextInt(4) != 0 && level.canSeeSky(pos)) {
                return;
            }
            // R196：nextInt(40) >= y 的概率 = (40 − y) / 40（y ≥ 40 时为 0），再 50%
            int y = Mth.floor(creeper.getY());
            if (level.random.nextInt(40) >= y && level.random.nextFloat() < 0.5f) {
                InfernalCreeperEntity infernal = new InfernalCreeperEntity(
                        ICPMEntities.INSTANCE.getINFERNAL_CREEPER().get(), level);
                if (infernal != null) {
                    infernal.moveTo(creeper.getX(), creeper.getY(), creeper.getZ(),
                            creeper.getYRot(), creeper.getXRot());
                    infernal.setYHeadRot(creeper.getYHeadRot());
                    infernal.setHealth(infernal.getMaxHealth());
                    toAdd = infernal;
                }
            }
        }
        level.addFreshEntityWithPassengers(toAdd);
    }

    /** R196 主世界刷怪深度门控。返回 true 表示放弃本次生成。 */
    private static boolean icpm$isDepthGated(ServerLevel level, Mob mob) {
        if (!level.dimension().equals(Level.OVERWORLD)) {
            return false;
        }
        BlockPos pos = mob.blockPosition();
        int y = pos.getY();
        boolean bloodMoon = ICPMMoonPhase.INSTANCE.isBloodMoonDay(level);
        boolean freezing = level.getBiome(pos).value().getBaseTemperature() <= 0.15f;
        boolean desert = level.getBiome(pos).is(Biomes.DESERT);
        ICPMEntities e = ICPMEntities.INSTANCE;
        if (mob.getType() == e.getGHOUL().get() && y > 56 && !bloodMoon) {
            return true;
        }
        if (mob.getType() == e.getWIGHT().get() && y > 48 && !(bloodMoon && freezing)) {
            return true;
        }
        if (mob.getType() == e.getVAMPIRE_BAT().get() && y > 48 && !bloodMoon) {
            return true;
        }
        if (mob.getType() == e.getREVENANT().get() && y > 44 && !bloodMoon) {
            return true;
        }
        if (mob.getType() == e.getINVISIBLE_STALKER().get() && y > 40) {
            return true;
        }
        if (mob.getType() == e.getSHADOW().get() && y > 32 && !(bloodMoon && desert)) {
            return true;
        }
        // 普通蜘蛛露天 1/4 放弃
        return mob.getType() == EntityType.SPIDER && level.random.nextInt(4) == 0 && level.canSeeSky(pos);
    }
}
