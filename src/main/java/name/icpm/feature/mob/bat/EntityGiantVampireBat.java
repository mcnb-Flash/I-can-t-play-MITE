package name.icpm.feature.mob.bat;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;

/**
 * R196 {@code EntityGiantVampireBat}（{@code EntityGiantVampireBat.java:1-15}）。
 *
 * <p>R196 里是纯空壳，差异全在 {@code EntityBat} / {@code EntityVampireBat} 的
 * {@code instanceof} 判定里：</p>
 * <ul>
 *   <li>{@code EntityBat.isGiantSized() :364-366} → {@code getScaleFactor() = 2.0}，
 *       体型 1.0×1.8、血量 6、攻击 2、音量加倍（{@code :60-72,115-120}）；</li>
 *   <li>{@code EntityVampireBat.java:86} → 巨蝠吃饱后<b>不</b>进入 1200 tick 饱食冷却；</li>
 *   <li>{@code EntityBat.getExperienceValue :121-129} → 经验 10；</li>
 *   <li>{@code SpawnerAnimals.java:108-110} → 地下世界生成吸血蝙蝠时 1/6 替换为巨蝠。</li>
 * </ul>
 */
public class EntityGiantVampireBat extends EntityVampireBat {

    public EntityGiantVampireBat(World world) {
        super(world);
    }

    @Override
    public int getExperiencePoints(EntityPlayer player) {
        return 10;
    }
}
