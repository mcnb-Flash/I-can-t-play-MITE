package name.icpm.feature.food;

/**
 * R196 {@code EnumInsulinResistanceLevel} 的完整搬运。
 *
 * <p>判决源 {@code EnumInsulinResistanceLevel.java}：
 * <ul>
 *   <li>三档 {@code mild(48000, 可代谢糖) / moderate(96000, 不可) / severe(144000, 不可)}；</li>
 *   <li>{@code getInsulinResistanceLevel(int)} 从高到低找第一个 {@code resistance >= threshold} 的档；</li>
 *   <li>{@code setInsulinResistance} 里档位<b>只升不降</b>：抗性下降导致算出的档更低时，走 {@code getNext()}
 *       反而再升一档（{@code EntityPlayerMP.java:463-478}），只有抗性归零才清空；</li>
 *   <li>{@code isMoreSevereThan(null)} 恒为真 —— 当前无档时任何档都算"更严重"。</li>
 * </ul>
 *
 * <p>颜色用于 HUD/提示文字，R196 用 {@code EnumChatFormatting} 的 RGB 分量；
 * 此处直接存 0xRRGGBB（YELLOW 0xFFFF55 / GOLD 0xFFAA00 / RED 0xFF5555）。
 */
public enum ICPMInsulinResistanceLevel {

    MILD("mild", 0xFFFF55, 48000, true),
    MODERATE("moderate", 0xFFAA00, 96000, false),
    SEVERE("severe", 0xFF5555, 144000, false);

    /** R196 {@code MITEConstant.insulin_resistance_limit}。 */
    public static final int RESISTANCE_LIMIT = 192000;

    private final String unlocalizedName;
    private final int color;
    private final int threshold;
    private final boolean canMetabolizeFoodSugars;

    ICPMInsulinResistanceLevel(String unlocalizedName, int color, int threshold, boolean canMetabolize) {
        this.unlocalizedName = unlocalizedName;
        this.color = color;
        this.threshold = threshold;
        this.canMetabolizeFoodSugars = canMetabolize;
    }

    public String getUnlocalizedName() {
        return this.unlocalizedName;
    }

    public int getColor() {
        return this.color;
    }

    public int getThreshold() {
        return this.threshold;
    }

    public boolean canMetabolizeFoodSugars() {
        return this.canMetabolizeFoodSugars;
    }

    public boolean isSevere() {
        return this == SEVERE;
    }

    /** {@code EnumInsulinResistanceLevel.java:79-81}：对方阈值更高 → 对方更严重。 */
    public boolean isLessSevereThan(ICPMInsulinResistanceLevel other) {
        return other != null && other.threshold > this.threshold;
    }

    /** {@code EnumInsulinResistanceLevel.java:83-85}：null 视为最轻 → 任何档都更严重。 */
    public boolean isMoreSevereThan(ICPMInsulinResistanceLevel other) {
        return other == null || other.threshold < this.threshold;
    }

    /** {@code getNext()}：往上一档；已是 severe 时返回自身（数组越界防护）。 */
    public ICPMInsulinResistanceLevel getNext() {
        int next = this.ordinal() + 1;
        return next < values().length ? values()[next] : this;
    }

    /** {@code getInsulinResistanceLevel(int)}：从高到低取第一个达标档，未达 mild 阈值返回 null。 */
    public static ICPMInsulinResistanceLevel forResistance(int resistance) {
        for (int i = values().length - 1; i >= 0; --i) {
            if (resistance >= values()[i].threshold) {
                return values()[i];
            }
        }
        return null;
    }

    /** 网络/存档用：0 表示无档，其余为 ordinal+1（R196 {@code getOrdinalForTransmission}）。 */
    public static ICPMInsulinResistanceLevel byOrdinal(int ordinal) {
        int i = ordinal - 1;
        return i < 0 || i >= values().length ? null : values()[i];
    }

    public int transmitOrdinal() {
        return this.ordinal() + 1;
    }
}
