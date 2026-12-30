package name.icpm.feature.mob.spider;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;

/**
 * R196 {@code EntityBlackWidowSpider}（黑寡妇蛛，1.12.2 移植）。
 *
 * <p>R196：{@code EntityBlackWidowSpider extends EntityWoodSpider}。
 * 仅覆写经验值（×8/5 = 1.6×）；命中剧毒 IV（960 tick）由父类木蛛的
 * {@code isBlackWidowSpider()} 分支提供。</p>
 */
public class EntityBlackWidowSpider extends EntityWoodSpider {

    public EntityBlackWidowSpider(World world) {
        super(world);
    }

    @Override
    public boolean isBlackWidowSpider() {
        return true;
    }

    @Override
    public int getExperiencePoints(EntityPlayer player) {
        return super.getExperiencePoints(player) * 8 / 5;
    }
}
