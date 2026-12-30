package name.icpm.mixin;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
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
 * 村庄 60 天生成机制（忠实移植 R196）。
 *
 * R196 源码：MapGenVillage.canSpawnStructureAtCoords 中
 *   if (this.worldObj.getDayOfWorld() < 60) return false;
 * 其中 getDayOfWorld(tick) = (tick + 6000) / 24000 + 1，min_day_for_village_generation = 60。
 *
 * <p><b>1.21.1 注入点</b>（javap 核实，与 1.21.11 不同）：
 * 1.21.11 用 {@code ChunkGenerator.createStructures(..., ResourceKey<Level>)}，末参是<b>维度键</b>而非
 * 结构集键 —— 旧实现拿它比 "minecraft:villages" 永远不成立（村庄门控实为死代码，本次移植一并修正）。
 * 1.21.1 的 {@code createStructures} 只有 5 参（无该键），其内部
 * {@code possibleStructureSets().forEach(...)} 逐条目委托给私有
 * {@code tryGenerateStructure(StructureSet$StructureSelectionEntry, ...)}。
 * 故本 mixin 改注入 {@code tryGenerateStructure}：用 {@code RegistryAccess} 查出
 * {@code minecraft:villages} 结构集，按 record 成员关系判定当前条目是否属于村庄集，
 * 世界天数 &lt; 60 时 {@code setReturnValue(false)} 放弃本次生成（不影响同区块其它结构）。
 */
@Mixin(ChunkGenerator.class)
public abstract class ICPMVillageGenerationMixin {

    private static final ResourceLocation VILLAGES_SET_ID = ResourceLocation.parse("minecraft:villages");
    private static final long MIN_DAY_FOR_VILLAGE = 60L;

    @Inject(method = "tryGenerateStructure", at = @At("HEAD"), cancellable = true)
    private void icpm$gateVillage(
            StructureSet.StructureSelectionEntry entry,
            StructureManager structureManager,
            RegistryAccess registryAccess,
            RandomState randomState,
            StructureTemplateManager structureTemplateManager,
            long seed,
            ChunkAccess chunk,
            ChunkPos chunkPos,
            SectionPos sectionPos,
            CallbackInfoReturnable<Boolean> cir) {
        if (!isVillagesEntry(registryAccess, entry)) {
            return;
        }
        Object gameInstance = FabricLoader.getInstance().getGameInstance();
        if (!(gameInstance instanceof MinecraftServer server)) {
            return;
        }
        ServerLevel overworld = server.getLevel(Level.OVERWORLD);
        if (overworld == null) {
            return;
        }
        long gameTime = overworld.getGameTime();
        int day = (int) ((gameTime + 6000L) / 24000L) + 1; // 与 R196 getDayOfWorld 对齐
        if (day < MIN_DAY_FOR_VILLAGE) {
            cir.setReturnValue(false);
        }
    }

    /** 当前条目是否属于 minecraft:villages 结构集（查注册表按成员关系判定，数据包改动也自动跟随）。 */
    private static boolean isVillagesEntry(RegistryAccess registryAccess, StructureSet.StructureSelectionEntry entry) {
        try {
            Registry<StructureSet> sets = registryAccess.registryOrThrow(Registries.STRUCTURE_SET);
            StructureSet villages = sets.get(ResourceKey.create(Registries.STRUCTURE_SET, VILLAGES_SET_ID));
            return villages != null && villages.structures().contains(entry);
        } catch (Exception e) {
            return false;
        }
    }
}
