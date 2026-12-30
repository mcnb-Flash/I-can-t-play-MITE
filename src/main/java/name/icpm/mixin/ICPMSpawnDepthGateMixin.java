package name.icpm.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import name.icpm.common.ICPMMoonPhase;
import name.icpm.entity.ICPMEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * R196 刷怪深度门控（{@code WorldServer.getSuitableCreature}，判决源 WorldServer.java:578-682）。
 *
 * <p>R196 在主世界（{@code check_depth = isOverworld()}）按 y 深度过滤候选怪物，不满足时
 * {@code continue} 重新抽取；血月夜允许部分怪物上地表：
 * <pre>
 * EntityGhoul            : y &gt; 56 &amp;&amp; !can_spawn_ghouls_on_surface     → 跳过
 * EntityWight            : y &gt; 48 &amp;&amp; !can_spawn_wights_on_surface     → 跳过
 * EntityVampireBat       : y &gt; 48 &amp;&amp; !is_blood_moon_up                → 跳过
 * EntityRevenant         : y &gt; 44 &amp;&amp; !can_spawn_revenants_on_surface   → 跳过
 * EntityInvisibleStalker : y &gt; 40                                    → 跳过
 * EntityShadow           : y &gt; 32 &amp;&amp; !can_spawn_shadows_on_surface    → 跳过
 * EntityBlackWidowSpider : rand &lt; 0.5                                → 跳过
 * EntitySpider           : hasSkylight &amp;&amp; rand.nextInt(4)==0 &amp;&amp; isOutdoors → 跳过
 * </pre>
 *
 * <p><b>1.21.1 无 {@code NaturalSpawner.getMobForSpawn} 静态钩子</b>（javap 核实不存在）。
 * 1.21.1 的 {@code spawnCategoryForPosition} 创建实体后经
 * {@link ServerLevel#addFreshEntityWithPassengers(Entity)} 放入世界（字节码核实），
 * 故本 mixin 改为 @WrapOperation 包裹该调用：实体已创建、尚未入世界时按 R196 深度规则判定，
 * 不满足则<b>不调用 original</b>（等价 R196 的 continue / 放弃本次生成）。
 * 用 @WrapOperation 而非 @Redirect：避免与其它 mod（Carpet 等）对同一点的 redirect 独占冲突。
 */
@Mixin(NaturalSpawner.class)
public abstract class ICPMSpawnDepthGateMixin {

    // ⚠️ 必须 static：spawnCategoryForPosition 是静态方法，注入静态方法的 handler 也必须是静态
    // （非静态会报 "non-static callback method ... targets a static method which is not supported"）。
    @WrapOperation(method = "spawnCategoryForPosition(Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/NaturalSpawner$SpawnPredicate;Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)V"))
    private static void icpm$depthGate(ServerLevel level, Entity entity, Operation<Void> original) {
        if (entity instanceof Mob mob && icpm$isDepthGated(level, mob)) {
            return; // R196：深度不满足 → 放弃本次生成（实体不加入世界）
        }
        original.call(level, entity);
    }

    private static boolean icpm$isDepthGated(ServerLevel level, Mob mob) {
        // 仅主世界做深度检查（R196 check_depth = isOverworld()）
        if (!level.dimension().equals(Level.OVERWORLD)) {
            return false;
        }
        BlockPos pos = mob.blockPosition();
        int y = pos.getY();
        boolean bloodMoon = ICPMMoonPhase.isBloodMoonNight(level);
        Biome biome = level.getBiome(pos).value();
        boolean freezing = biome.getBaseTemperature() <= 0.15f;
        boolean desert = level.getBiome(pos).is(Biomes.DESERT);

        ICPMEntities entities = ICPMEntities.INSTANCE;
        if (mob.getType() == entities.getGHOUL() && y > 56 && !bloodMoon) {
            return true;
        }
        if (mob.getType() == entities.getWIGHT() && y > 48 && !(bloodMoon && freezing)) {
            return true;
        }
        if (mob.getType() == entities.getVAMPIRE_BAT() && y > 48 && !bloodMoon) {
            return true;
        }
        if (mob.getType() == entities.getREVENANT() && y > 44 && !bloodMoon) {
            return true;
        }
        if (mob.getType() == entities.getINVISIBLE_STALKER() && y > 40) {
            return true;
        }
        if (mob.getType() == entities.getSHADOW() && y > 32 && !(bloodMoon && desert)) {
            return true;
        }
        if (mob.getType() == entities.getBLACK_WIDOW() && level.random.nextFloat() < 0.5f) {
            return true;
        }
        // R196：普通蜘蛛在露天时 1/4 概率放弃
        return mob.getType() == EntityType.SPIDER && level.random.nextInt(4) == 0 && level.canSeeSky(pos);
    }
}
