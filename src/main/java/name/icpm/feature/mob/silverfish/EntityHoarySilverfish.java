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
 * R196 {@code EntityHoarySilverfish}（灰白蠹虫，{@code EntityHoarySilverfish.java:1-15}）。
 *
 * <p>类本身是空壳，差异全部落在 R196 改过的 {@code EntitySilverfish} 里：</p>
 * <ul>
 *   <li>{@code EntitySilverfish.java:112-113}：命中后给目标缓慢 50 tick、amplifier 5；</li>
 *   <li>{@code :44-47}：非普通蠹虫经验 10（普通 5）；</li>
 *   <li>{@code :226-230} / {@code RenderSilverfish.java:42}：专用 {@code hoary.png} 贴图；</li>
 *   <li>{@code BlockSilverfish.java:102-104}：地下世界破坏伪装方块时生成本变体。</li>
 * </ul>
 *
 * <p><b>平台取舍</b>：1.12.2 的 {@link net.minecraft.block.BlockSilverfish} 没有 MITE 的
 * 5 档 metadata（下界 / 铜 / 地下世界），伪装方块生成变体的入口无法一一对应；
 * 实体本体、命中效果、经验、贴图已落地，生成入口按平台缺表达手段记录。</p>
 */
public class EntityHoarySilverfish extends EntitySilverfish {

    public EntityHoarySilverfish(World world) {
        super(world);
    }

    /** R196 {@code EntitySilverfish.attackEntityAsMob :112-113}。 */
    @Override
    public boolean attackEntityAsMob(Entity target) {
        boolean hit = super.attackEntityAsMob(target);
        if (hit && target instanceof EntityLivingBase) {
            ((EntityLivingBase) target).addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 50, 5));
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
