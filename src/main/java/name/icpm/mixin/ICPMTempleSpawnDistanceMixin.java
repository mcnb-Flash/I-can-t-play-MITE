package name.icpm.mixin;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 沙漠金字塔 / 丛林神殿：距世界出生点 &lt; 2000 方块不生成（忠实移植 R196）。
 *
 * R196 源码 StructureScatteredFeatureStart.java:26-42：
 *   double distance_from_world_spawn = par1World.getDistanceFromWorldSpawn(par3 * 16, par4 * 16);
 *   ...
 *   if (var5 == swampland) { components.add(swampHut); }   // 沼泽小屋不受限
 *   else if (非 jungle) { if (distance >= 2000.0) components.add(desertPyramid); }
 *   else { if (distance >= 2000.0) components.add(junglePyramid); }
 *
 * <p>1.21.11 无内置「距出生点最小距离」StructurePlacement（只有 random_spread / concentric_rings），
 * 故注入私有 {@code tryGenerateStructure}（与 {@link ICPMVillageGenerationMixin} 同一注入点），
 * 用结构集成员关系判定当前条目属于 desert_pyramids / jungle_temples，再把 chunk 左上角的方块坐标
 * 与出生点做欧氏距离比较。swamp_huts 结构集不在名单内，因此沼泽小屋行为不受影响。
 */
@Mixin(ChunkGenerator.class)
public abstract class ICPMTempleSpawnDistanceMixin {

    private static final Identifier DESERT_PYRAMIDS = Identifier.fromNamespaceAndPath("minecraft", "desert_pyramids");
    private static final Identifier JUNGLE_TEMPLES = Identifier.fromNamespaceAndPath("minecraft", "jungle_temples");
    private static final double MIN_DISTANCE = 2000.0;

    @Inject(method = "tryGenerateStructure", at = @At("HEAD"), cancellable = true)
    private void icpm$gateTempleBySpawnDistance(
            StructureSet.StructureSelectionEntry entry,
            StructureManager structureManager,
            RegistryAccess registryAccess,
            RandomState randomState,
            StructureTemplateManager structureTemplateManager,
            long seed,
            ChunkAccess chunk,
            ChunkPos chunkPos,
            SectionPos sectionPos,
            ResourceKey<Level> levelKey,
            CallbackInfoReturnable<Boolean> cir) {
        if (!isTempleEntry(registryAccess, entry)) {
            return;
        }

        Object gameInstance = FabricLoader.getInstance().getGameInstance();
        if (!(gameInstance instanceof MinecraftServer server)) {
            return;
        }
        ServerLevel level = server.getLevel(levelKey);
        if (level == null) {
            return;
        }

        // R196 getDistanceFromWorldSpawn(par3*16, par4*16)：chunk 左上角方块坐标到出生点的欧氏距离
        double spawnX = level.getRespawnData().pos().getX();
        double spawnZ = level.getRespawnData().pos().getZ();
        double x = chunkPos.x * 16.0;
        double z = chunkPos.z * 16.0;
        double distance = Math.hypot(x - spawnX, z - spawnZ);
        if (distance < MIN_DISTANCE) {
            cir.setReturnValue(false);
        }
    }

    /** 当前条目是否属于沙漠金字塔或丛林神殿结构集（沼泽小屋刻意排除）。 */
    private static boolean isTempleEntry(RegistryAccess registryAccess, StructureSet.StructureSelectionEntry entry) {
        try {
            Registry<StructureSet> sets = registryAccess.lookupOrThrow(Registries.STRUCTURE_SET);
            StructureSet desert = sets.get(DESERT_PYRAMIDS).map(Holder::value).orElse(null);
            if (desert != null && desert.structures().contains(entry)) {
                return true;
            }
            StructureSet jungle = sets.get(JUNGLE_TEMPLES).map(Holder::value).orElse(null);
            return jungle != null && jungle.structures().contains(entry);
        } catch (Exception e) {
            return false;
        }
    }
}
