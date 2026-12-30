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
 * 村庄 60 天生成机制（忠实移植 R196）。
 *
 * R196 源码：MapGenVillage.canSpawnStructureAtCoords 中
 *   if (this.worldObj.getDayOfWorld() < 60) return false;
 * 其中 getDayOfWorld(tick) = (tick + 6000) / 24000 + 1，min_day_for_village_generation = 60。
 *
 * <p><b>死代码修复（2026-10-17）</b>：旧实现注入 {@code ChunkGenerator.createStructures}，并拿
 * 末参 {@code ResourceKey} 与 {@code "minecraft:villages"} 比较。但 javap 核实该参数是
 * <b>ResourceKey&lt;Level&gt;（维度键，如 minecraft:overworld）</b>，不是结构集键 ⇒ 比较永远不成立，
 * 村庄 60 天门控从未生效（死代码）。
 *
 * <p>现改为注入私有 {@code tryGenerateStructure}（每个结构集条目调用一次，1.21.11 签名比 1.21.1
 * 多一个末尾 {@code ResourceKey<Level>}），用 {@code RegistryAccess} 查出 {@code minecraft:villages}
 * 结构集，按 record 成员关系判定当前条目是否属于村庄集，世界天数 &lt; 60 时
 * {@code setReturnValue(false)} 放弃本次生成（不影响同区块其它结构）。
 *
 * <p>1.21.11 API 注意：{@code ResourceLocation} 已改名 {@link Identifier}；
 * {@code Registry.get} 返回 {@code Optional<Holder.Reference>}。
 */
@Mixin(ChunkGenerator.class)
public abstract class ICPMVillageGenerationMixin {

    private static final Identifier VILLAGES_SET_ID = Identifier.fromNamespaceAndPath("minecraft", "villages");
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
            ResourceKey<Level> levelKey,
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
            Registry<StructureSet> sets = registryAccess.lookupOrThrow(Registries.STRUCTURE_SET);
            StructureSet villages = sets.get(VILLAGES_SET_ID).map(Holder::value).orElse(null);
            return villages != null && villages.structures().contains(entry);
        } catch (Exception e) {
            return false;
        }
    }
}
