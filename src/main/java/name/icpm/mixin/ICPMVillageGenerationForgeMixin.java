package name.icpm.mixin;

import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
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
import net.minecraftforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 村庄 60 天生成机制（忠实移植 R196，Forge 1.20.1 适配）。
 *
 * R196 源码：MapGenVillage.canSpawnStructureAtCoords 中
 *   if (this.worldObj.getDayOfWorld() < 60) return false;
 * 其中 getDayOfWorld(tick) = (tick + 6000) / 24000 + 1，min_day_for_village_generation = 60。
 *
 * <p>移植自 Fabric ICPMVillageGenerationMixin（该版本已含 2026-10-17 死代码修复：注入
 * 私有 {@code tryGenerateStructure} 而非 {@code createStructures}）。
 *
 * <p><b>1.20.1 适配点</b>：
 * <ul>
 *   <li>{@code tryGenerateStructure} 签名 9 参（1.21.11 为 10 参，末尾多 {@code ResourceKey<Level>}）——javap 实测确认；</li>
 *   <li>{@code Identifier} → {@link ResourceLocation}；</li>
 *   <li>{@code RegistryAccess.lookupOrThrow} → {@code registryOrThrow}；</li>
 *   <li>{@code Registry.get} 直接返 {@code Optional<StructureSet>}（非 Optional&lt;Holder.Reference&gt;）；</li>
 *   <li>取服务器：FabricLoader → Forge {@link ServerLifecycleHooks#getCurrentServer()}。</li>
 * </ul>
 */
@Mixin(ChunkGenerator.class)
public abstract class ICPMVillageGenerationForgeMixin {

    private static final ResourceLocation VILLAGES_SET_ID = ResourceLocation.fromNamespaceAndPath("minecraft", "villages");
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

        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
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
            // 1.20.1：RegistryAccess.registryOrThrow 返 Registry；Registry.get 直接返可空 T（非 Optional）
            Registry<StructureSet> sets = registryAccess.registryOrThrow(Registries.STRUCTURE_SET);
            StructureSet villages = sets.get(VILLAGES_SET_ID);
            return villages != null && villages.structures().contains(entry);
        } catch (Exception e) {
            return false;
        }
    }
}
