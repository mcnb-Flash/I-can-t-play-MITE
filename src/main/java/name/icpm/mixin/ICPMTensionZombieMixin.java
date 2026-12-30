package name.icpm.mixin;

import name.icpm.feature.tension.ICPMTensionHooks;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.world.DifficultyInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ICPM 张力系统 · 僵尸首领（R196 {@code EntityZombie.onSpawnWithEgg} 忠实移植，1.12.2 端）。
 *
 * <p><b>R196 判决源</b>（1.6.4-MITE decompile，唯一权威）——{@code EntityZombie.java:305-317}：
 * <pre>
 *   public EntityLivingData onSpawnWithEgg(EntityLivingData par1EntityLivingData) {
 *       EntityLivingData data1 = super.onSpawnWithEgg(par1EntityLivingData);
 *       float var2 = this.worldObj.getLocationTensionFactor(this.posX, this.posY, this.posZ);
 *       this.setCanPickUpLoot(true);
 *       if (data1 == null) {
 *           data1 = new EntityZombieGroupData(this, rand.nextFloat() &lt; 0.05f, rand.nextFloat() &lt; 0.05f, null);
 *       }
 *       ...
 *       this.addRandomEquipment();                      // → addRandomWeapon + addRandomArmor（张力相关）
 *       ...
 *       if (this.rand.nextFloat() &lt; var2 * 0.05f) {   // ← 首领僵尸分支
 *           this.getEntityAttribute(field_110186_bp).applyModifier(
 *               new AttributeModifier("Leader zombie bonus", this.rand.nextDouble() * 0.25 + 0.5, 0));
 *           this.getEntityAttribute(SharedMonsterAttributes.maxHealth).applyModifier(
 *               new AttributeModifier("Leader zombie bonus", this.rand.nextDouble() * 3.0 + 1.0, 2));
 *       }
 *       return data1;
 *   }
 * </pre>
 *
 * <p><b>1.12.2 落点与口径</b>：
 * <ul>
 *   <li>注入 {@code EntityZombie.onInitialSpawn} 的 <b>TAIL</b>（1.12.2 中
 *       {@code onInitialSpawn} 即 R196 {@code onSpawnWithEgg} 的对应物）。</li>
 *   <li>R196 的首领分支在方法<b>末尾无条件执行</b>（不在 isChild / GroupData 分支内），
 *       故本 Mixin 挂在 TAIL，同样无条件执行。</li>
 *   <li>R196 中「{@code addRandomEquipment()} → addRandomArmor」的张力护甲部分，
 *       已由 {@link ICPMTensionArmorMixin} 在 1.12.2 的
 *       {@code EntityLiving.setEquipmentBasedOnDifficulty} 层接管
 *       （该方法 1.12.2 中仅被 EntityZombie 调用，与 R196 的召唤边界一致），
 *       本 Mixin 不重复处理护甲。</li>
 *   <li>属性操作码：1.12.2 为 {@code 0=ADDITION / 1=MULTIPLY_BASE / 2=MULTIPLY_TOTAL}，
 *       R196 的 {@code 0} → {@code ADDITION}、{@code 2} → {@code MULTIPLY_TOTAL}，一一对应。</li>
 * </ul>
 */
@Mixin(EntityZombie.class)
public abstract class ICPMTensionZombieMixin {

    /**
     * R196 {@code EntityZombie.onSpawnWithEgg} 末尾的首领僵尸分支：
     * {@code if (rand.nextFloat() < tension * 0.05f)} → 加击退抗性与 maxHealth。
     */
    @Inject(method = "onInitialSpawn", at = @At("TAIL"))
    private void icpm$tensionZombieLeader(DifficultyInstance difficulty,
                                          IEntityLivingData data,
                                          CallbackInfoReturnable<IEntityLivingData> cir) {
        EntityZombie self = (EntityZombie) (Object) this;
        ICPMTensionHooks.applyZombieLeaderBonus(self);
    }
}
