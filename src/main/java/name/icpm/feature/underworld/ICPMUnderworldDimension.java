package name.icpm.feature.underworld;

import net.minecraft.world.DimensionType;
import net.minecraftforge.common.DimensionManager;

/**
 * 地下世界维度注册（维度 ID -2，对应 R196 的 -2 "Underworld"）。
 *
 * <p>1.12.2 Forge 自定义维度三步走：
 *  {@link DimensionType#register(String, String, int, Class, boolean)} 取得维度类型，
 *  再用 {@link DimensionManager#registerDimension(int, DimensionType)} 绑定维度 ID。
 *
 * <p>{@link #register()} 在 {@code FMLPreInitializationEvent} 中调用一次，
 * 重复调用安全（已注册则跳过）。
 */
public final class ICPMUnderworldDimension {

    /** 维度 ID（与 R196 一致为 -2；1.12.2 原版 -1 地狱 / 0 主世界 / 1 末地，-2 空闲）。 */
    public static final int DIMENSION_ID = -2;

    public static DimensionType DIMENSION_TYPE;

    private ICPMUnderworldDimension() {
    }

    public static void register() {
        if (DIMENSION_TYPE == null) {
            DIMENSION_TYPE = DimensionType.register(
                    "underworld", "_underworld", DIMENSION_ID,
                    ICPMWorldProviderUnderworld.class, false);
        }
        if (!DimensionManager.isDimensionRegistered(DIMENSION_ID)) {
            DimensionManager.registerDimension(DIMENSION_ID, DIMENSION_TYPE);
        }
    }
}
