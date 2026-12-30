package name.icpm.feature.mob.silverfish;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntitySilverfish;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

/**
 * R196 {@code EntityCopperspine}（铜刺蠹虫，{@code EntityCopperspine.java:1-15}）。
 *
 * <p>空壳类，差异在 R196 {@code EntitySilverfish}：</p>
 * <ul>
 *   <li>{@code :114-115}：命中后给目标中毒 480 tick、amplifier 0；</li>
 *   <li>{@code :44-47}：变体经验 10；</li>
 *   <li>{@code :225-227} / {@code RenderSilverfish.java:42}：专用 {@code copperspine.png} 贴图；</li>
 *   <li>{@code BlockSilverfish.java:99-101}：metadata 4 的伪装方块生成本变体。</li>
 * </ul>
 *
 * <p><b>平台取舍</b>：1.12.2 的伪装方块没有 metadata 4 对应的铜块变体，
 * 生成入口按平台缺表达手段记录（与灰白蠹虫同）。</p>
 */
public class EntityCopperspine extends EntitySilverfish {

    public EntityCopperspine(World world) {
        super(world);
    }

    /** R196 {@code EntitySilverfish.attackEntityAsMob :114-115}。 */
    @Override
    public boolean attackEntityAsMob(Entity target) {
        boolean hit = super.attackEntityAsMob(target);
        if (hit && target instanceof EntityLivingBase) {
            ((EntityLivingBase) target).addPotionEffect(new PotionEffect(MobEffects.POISON, 480, 0));
        }
        return hit;
    }

    /** R196 {@code getExperienceValue()}：变体 10。 */
    @Override
    public int getExperiencePoints(EntityPlayer player) {
        return 10;
    }

    @Override
    protected ResourceLocation getLootTable() {
        return null;
    }
}
