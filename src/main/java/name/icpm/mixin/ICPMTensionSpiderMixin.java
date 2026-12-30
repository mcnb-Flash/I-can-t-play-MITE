package name.icpm.mixin;

import name.icpm.feature.tension.ICPMTensionHooks;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.world.DifficultyInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ICPM 张力系统 · 蜘蛛随机药水（R196 {@code EntitySpider.onSpawnWithEgg} 忠实移植，1.12.2 端）。
 *
 * <p><b>R196 判决源</b>（1.6.4-MITE decompile，唯一权威）——{@code EntitySpider.java:38-55}：
 * <pre>
 *   public EntityLivingData onSpawnWithEgg(EntityLivingData par1EntityLivingData) {
 *       EntityLivingData data1 = super.onSpawnWithEgg(par1EntityLivingData);
 *       if (this.worldObj.rand.nextInt(100) == 0) {            // 1/100 骑骷髅（R196 原生，1.12.2 同构）
 *           EntitySkeleton sk = this.getMountedSkeleton();
 *           this.worldObj.spawnEntityInWorld(sk);
 *           sk.mountEntity(this);
 *       }
 *       if (data1 == null) {
 *           data1 = new SpiderEffectsGroupData();
 *           if (this.worldObj.difficultySetting &gt; 2
 *               &amp;&amp; this.worldObj.rand.nextFloat() &lt; 0.1f * this.worldObj.getLocationTensionFactor(...)) {
 *               ((SpiderEffectsGroupData)data1).func_111104_a(this.worldObj.rand);
 *           }
 *       }
 *       if (data1 instanceof SpiderEffectsGroupData &amp;&amp; (var4 = field_111105_a) &gt; 0
 *           &amp;&amp; Potion.potionTypes[var4] != null) {
 *           this.addPotionEffect(new PotionEffect(var4, Integer.MAX_VALUE));
 *       }
 *       return data1;
 *   }
 * </pre>
 *
 * <p><b>1.12.2 落点与口径</b>：
 * <ul>
 *   <li>注入 {@code EntitySpider.onInitialSpawn} 的 <b>TAIL</b>（1.12.2 中
 *       {@code onInitialSpawn} 即 R196 {@code onSpawnWithEgg} 的对应物）。</li>
 *   <li>1.12.2 原生 {@code EntitySpider.onInitialSpawn} 同样有「1/100 骑骷髅」逻辑（javap 实测），
 *       与 R196 同构 → <b>不动</b>，本 Mixin 只补 R196 的张力药水分支。</li>
 *   <li>1.12.2 原生<b>没有</b>蜘蛛随机药水机制 → R196 的 {@code SpiderEffectsGroupData} 分支
 *       在 1.12.2 无对应物，本 Mixin 即为该分支的落地（药水四选一 + 无限时长）。</li>
 *   <li>药水选择严格按 R196 {@code SpiderEffectsGroupData.func_111104_a} 的判定链实现
 *       （见 {@link ICPMTensionHooks#pickSpiderPotion}），不擅自修正 R196 的不可达分支。</li>
 * </ul>
 */
@Mixin(EntitySpider.class)
public abstract class ICPMTensionSpiderMixin {

    /**
     * R196 {@code EntitySpider.onSpawnWithEgg} 的张力药水分支。
     *
     * <p>R196 用 {@code this.worldObj.rand}（世界随机数），本移植用实体自身随机数
     * （{@code self.getRandom()}）—— 1.12.2 二者同源（Entity 的 rand 即 world.rand 的封装），
     * 不影响概率分布。
     */
    @Inject(method = "onInitialSpawn", at = @At("TAIL"))
    private void icpm$tensionSpiderPotion(DifficultyInstance difficulty,
                                          net.minecraft.entity.IEntityLivingData data,
                                          CallbackInfoReturnable<net.minecraft.entity.IEntityLivingData> cir) {
        EntitySpider self = (EntitySpider) (Object) this;
        ICPMTensionHooks.applySpiderTensionPotion(self);
    }
}
