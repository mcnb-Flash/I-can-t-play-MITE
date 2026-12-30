package name.icpm.feature.mob.elemental;

import net.minecraft.block.Block;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.init.Blocks;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

/**
 * R196 {@code EntityClayGolem}（黏土傀儡，{@code EntityClayGolem.java:1-43}）的 1.12.2 移植。
 *
 * <p>除下面五处覆写外，其余行为全部来自 {@link EntityEarthElemental}：</p>
 * <ul>
 *   <li>{@code :18-22} 攻击力 6（基类 12），生命仍是 30；</li>
 *   <li>{@code :24-27} 自然防御：硬化态 2.0，普通态 0；</li>
 *   <li>{@code :29-32} 只能生成在黏土块上；</li>
 *   <li>{@code :34-37} 出生定类型：受热 → 硬化黏土，否则普通黏土；</li>
 *   <li>{@code :39-42} 永远是"非岩浆"（它会硬化，不会喷岩浆）。</li>
 * </ul>
 *
 * <p>注意 R196 的 {@code convertToNormal} 对黏土打「不该被调用」日志：
 * 黏土由热转冷不走回普通态，只靠 {@code heat} 掉到 100 以下让 {@code isHardenedClay()} 转假。
 * 本端 {@link EntityEarthElemental#convertToNormal(boolean)} 已按同一口径提前返回。</p>
 */
public class EntityClayGolem extends EntityEarthElemental {

    public EntityClayGolem(World world) {
        super(world);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(6.0D);
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(30.0D);
    }

    /** R196 {@code :24-27}：硬化黏土才有 2 点自然防御。 */
    @Override
    public float getNaturalDefenseBonus(DamageSource source) {
        if (source != null && (source.isUnblockable() || source.isDamageAbsolute())) {
            return 0.0F;
        }
        return this.isHardenedClay() ? 2.0F : 0.0F;
    }

    /** R196 {@code :29-32}。 */
    @Override
    public boolean isValidBlock(Block block) {
        return block == Blocks.CLAY;
    }

    /** R196 {@code :34-37}：只有普通 / 硬化两态，不起岩浆。 */
    @Override
    public void setTypeForBlock(Block block, boolean heated) {
        this.setType(heated ? CLAY_HARDENED : CLAY_NORMAL);
    }

    /** R196 {@code :39-42}。 */
    @Override
    public boolean isMagma() {
        return false;
    }
}
