package name.icpm.common;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * 作物病害 / 耕地肥力状态持久化（1.21.11 平台手段，忠实 R196 随方块存档语义）。
 *
 * <p>R196 判决源：
 * <ul>
 *   <li>{@code BlockCrops.java:244-282} —— 病害存方块 metadata bit 8，随区块存档；</li>
 *   <li>{@code BlockFarmland.java:213-225} —— 施肥位存 metadata bit 8，随区块存档。</li>
 * </ul>
 *
 * <p>1.21 作物 / 耕地方块没有空闲 metadata bit，故用本 SavedData 按维度存位置集合。
 * 静态内存 Map（{@link ICPMPlantDisease} / {@link ICPMFarmlandFertility}）仍是运行时权威，
 * 本类只作 IO 载体：<b>世界加载</b>时把 SavedData 灌入内存，<b>卸载 / 定时 / 关服</b>时
 * 从内存回写并 {@link #setDirty()}。这样既不改动任何调用点，又让状态跨重启 / 区块卸载保留。
 */
public final class ICPMCropStateSavedData extends SavedData {

    /** 病害 / 施肥位置的 "x,y,z" 编码（避免引入 BlockPos codec 的命名映射差异）。 */
    private final Set<String> diseased = new HashSet<>();
    private final Set<String> fertilized = new HashSet<>();

    private static final Codec<ICPMCropStateSavedData> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.STRING.listOf().fieldOf("diseased").forGetter(d -> new ArrayList<>(d.diseased)),
                    Codec.STRING.listOf().fieldOf("fertilized").forGetter(d -> new ArrayList<>(d.fertilized))
            ).apply(instance, (dis, fer) -> {
                ICPMCropStateSavedData data = new ICPMCropStateSavedData();
                data.diseased.addAll(dis);
                data.fertilized.addAll(fer);
                return data;
            }));

    public static final SavedDataType<ICPMCropStateSavedData> TYPE =
            new SavedDataType<>("icpm_crop_state", ICPMCropStateSavedData::new, CODEC, DataFixTypes.LEVEL);

    private ICPMCropStateSavedData() {
    }

    private static String key(BlockPos pos) {
        return pos.getX() + "," + pos.getY() + "," + pos.getZ();
    }

    private static BlockPos parse(String s) {
        String[] parts = s.split(",");
        return new BlockPos(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
    }

    /** 世界加载：SavedData → 静态内存 Map（幂等：重复调用不会叠加）。 */
    public static void restore(ServerLevel level) {
        ICPMCropStateSavedData data = level.getDataStorage().computeIfAbsent(TYPE);
        ResourceKey<Level> dim = level.dimension();
        for (String s : data.diseased) {
            ICPMPlantDisease.infect(dim, parse(s));
        }
        for (String s : data.fertilized) {
            ICPMFarmlandFertility.add(dim, parse(s), 1);
        }
    }

    /** 保存指定维度：静态内存 Map → SavedData，并标记脏由 MC 自动写盘。 */
    public static void persist(ServerLevel level) {
        ICPMCropStateSavedData data = level.getDataStorage().computeIfAbsent(TYPE);
        ResourceKey<Level> dim = level.dimension();
        data.diseased.clear();
        data.fertilized.clear();
        for (BlockPos pos : ICPMPlantDisease.positions(dim)) {
            data.diseased.add(key(pos));
        }
        for (BlockPos pos : ICPMFarmlandFertility.positions(dim)) {
            data.fertilized.add(key(pos));
        }
        data.setDirty();
    }

    /** 保存所有已加载维度。 */
    public static void persistAll(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            persist(level);
        }
    }

    /** 定时兜底：每 600 tick（30 秒）回写一次，防崩溃 / 强制退出丢失。 */
    private static int ticks = 0;

    public static void onServerTick(MinecraftServer server) {
        if (++ticks >= 600) {
            ticks = 0;
            persistAll(server);
        }
    }
}
