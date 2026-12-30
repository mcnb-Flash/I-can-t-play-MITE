package name.icpm.mixin;

import name.icpm.feature.tension.ICPMTension;
import name.icpm.feature.tension.ICPMTensionHooks;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.DifficultyInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Random;

/**
 * ICPM 张力系统 · 怪物随机护甲（R196 {@code EntityLiving.addRandomArmor} 忠实移植，1.12.2 端）。
 *
 * <p><b>R196 判决源</b>（1.6.4-MITE decompile，唯一权威）：
 * <pre>
 *   protected void addRandomArmor() {
 *       if (this.rand.nextFloat() &lt; 0.15f * this.worldObj.getLocationTensionFactor(posX, posY, posZ)) {
 *           int var1 = this.rand.nextInt(2);                                   // 起始等级 0..1
 *           float var2 = (this.worldObj.difficultySetting == 3) ? 0.1f : 0.25f; // 中断率
 *           if (this.rand.nextFloat() &lt; 0.095f) ++var1;   // 三次独立升级判定
 *           if (this.rand.nextFloat() &lt; 0.095f) ++var1;
 *           if (this.rand.nextFloat() &lt; 0.095f) ++var1;
 *           for (int var3 = 3; var3 &gt;= 0; --var3) {        // 从头(4)到脚(1)
 *               ItemStack var4 = this.func_130225_q(var3);
 *               if (var3 &lt; 3 &amp;&amp; this.rand.nextFloat() &lt; var2) break;  // 逐层中断
 *               if (var4 != null || (var5 = EntityLiving.getArmorItemForSlot(var3 + 1, var1)) == null) continue;
 *               this.setCurrentItemOrArmor(var3 + 1, new ItemStack(var5).randomizeForMob(this, true));
 *           }
 *       }
 *   }
 * </pre>
 *
 * <p><b>1.12.2 平台差异与本移植口径</b>：
 * <ol>
 *   <li><b>1.12.2 原生 {@code EntityLiving.setEquipmentBasedOnDifficulty(DifficultyInstance)}
 *       与 R196 {@code addRandomArmor} 逐字同构</b>（javap 字节码实测）：同为
 *       「{@code nextFloat() < 0.15f × 因子}」门控 → {@code nextInt(2)} 起始等级 →
 *       三次独立 {@code 0.095f} 升级 → {@code HARD ? 0.1f : 0.25f} 中断率 →
 *       遍历 {@code EntityEquipmentSlot.Type.ARMOR} 槽位 → 查等级表取物品 → 装空槽。
 *       <b>唯一差异</b>：概率因子用 {@code DifficultyInstance.getClampedAdditionalDifficulty()}
 *       （原版按世界时间推算的难度附加量），R196 用<b>张力</b>。</li>
 *   <li>故本 Mixin 采用 <b>@Inject(HEAD)+cancel 整体接管</b> {@code setEquipmentBasedOnDifficulty}，
 *       <b>只把概率因子换成张力</b>，其余槽位/等级/中断率逻辑按原版 1.12.2 语义逐行保留
 *       —— 这样既最小改动，又保证与 R196 结构一致。
 *       （不用 @Redirect 替换 {@code getClampedAdditionalDifficulty}：该方法在
 *       {@code EntityZombie.onInitialSpawn} 等处另有用途，全局改写会波及其他机制。）</li>
 *   <li><b>材质等阶表</b>：R196 用 {@code EntityLiving.getArmorItemForSlot(slot, level)}，
 *       5 档为 leather / chainRustedIron / chainCopper / rustedIron / copper（MITE 专属材质）。
 *       1.12.2 无这些材质 → 沿用 1.12.2 原生 {@code EntityLiving.getArmorByChance(slot, level)}
 *       的 5 档（leather / gold / chainmail / iron / diamond），
 *       <b>槽位与等级语义与 R196 同构</b>（同为 5 档、等级越高材质越好）。
 *       材质保护值的映射口径见 {@code ICPMArmorValueHooks.getMaterialProtection}。</li>
 *   <li><b>召唤边界</b>：R196 中 {@code addRandomArmor} 仅由 {@code EntityZombie} 与
 *       {@code EntitySkeleton} 的 {@code addRandomEquipment} 调用；1.12.2 中
 *       {@code setEquipmentBasedOnDifficulty} 亦仅由 {@code EntityZombie} 调用
 *       （javap 实测：EntityMob / EntitySkeleton / EntitySpider 均无引用）→
 *       <b>召唤边界天然一致</b>，无需额外过滤。</li>
 * </ol>
 */
@Mixin(EntityLiving.class)
public abstract class ICPMTensionArmorMixin {

    /**
     * 整体接管 1.12.2 原版 {@code setEquipmentBasedOnDifficulty}，
     * 唯一改动：把概率因子 {@code DifficultyInstance.getClampedAdditionalDifficulty()}
     * 换成 <b>R196 张力</b>（{@code ICPMTension.getTension}）。
     *
     * <p>其余逻辑（起始等级 nextInt(2)、三次 0.095f 升级、HARD?0.1f:0.25f 中断率、
     * ARMOR 槽位遍历、等级表取物、只填空槽）与 1.12.2 原版逐行一致，
     * 而 1.12.2 原版该方法本身即与 R196 {@code addRandomArmor} 同构。
     */
    @Inject(method = "setEquipmentBasedOnDifficulty", at = @At("HEAD"), cancellable = true)
    private void icpm$equipmentByTension(DifficultyInstance difficulty, CallbackInfo ci) {
        this.icpm$runEquipmentByTension(difficulty);
        ci.cancel();
    }

    private void icpm$runEquipmentByTension(DifficultyInstance difficulty) {
        EntityLiving self = (EntityLiving) (Object) this;
        Random rand = self.world.rand;

        // R196: if (this.rand.nextFloat() < 0.15f * getLocationTensionFactor(...))
        float tension = ICPMTension.getTension(self.world, self);
        if (rand.nextFloat() >= 0.15f * tension) {
            return;
        }

        // R196: int var1 = this.rand.nextInt(2);   起始等级 0..1
        int armorLevel = rand.nextInt(2);
        // R196: float var2 = (difficultySetting == 3) ? 0.1f : 0.25f;   逐层中断率
        float breakChance = (self.world.getDifficulty() == net.minecraft.world.EnumDifficulty.HARD)
                ? 0.1f : 0.25f;
        // R196: 三次独立的 0.095f 升级判定
        if (rand.nextFloat() < 0.095f) {
            ++armorLevel;
        }
        if (rand.nextFloat() < 0.095f) {
            ++armorLevel;
        }
        if (rand.nextFloat() < 0.095f) {
            ++armorLevel;
        }

        boolean first = true;
        // 1.12.2 原版同构：遍历全部槽位，只处理 ARMOR 类型
        for (EntityEquipmentSlot slot : EntityEquipmentSlot.values()) {
            if (slot.getSlotType() != EntityEquipmentSlot.Type.ARMOR) {
                continue;
            }
            // R196: if (var3 < 3 && rand.nextFloat() < var2) break;  —— 首个槽位不中断
            if (!first && rand.nextFloat() < breakChance) {
                break;
            }
            first = false;

            ItemStack current = self.getItemStackFromSlot(slot);
            // R196: if (var4 != null || armor == null) continue;   —— 只填空槽
            if (!current.isEmpty()) {
                continue;
            }
            Item armor = EntityLiving.getArmorByChance(slot, armorLevel);
            if (armor == null) {
                continue;
            }
            ItemStack stack = new ItemStack(armor);
            // R196: new ItemStack(var5).randomizeForMob(this, true)
            //   randomizeForMob(owner, true) 内部先调 owner.enchantEquipment(this)
            //   → 即 R196 的「随机附魔吃张力」，随后再做随机耐久。
            // 1.12.2 无 randomizeForMob → 由 ICPMTensionHooks 复刻这两步。
            ICPMTensionHooks.randomizeForMob(self, stack);
            self.setItemStackToSlot(slot, stack);
        }
    }

    /**
     * 整体接管 1.12.2 原版 {@code setEnchantmentBasedOnDifficulty}，
     * 把「随机附魔概率因子」换成 <b>R196 张力</b>，并把概率系数改回 <b>R196 的 0.1f</b>。
     *
     * <p><b>R196 判决源</b>（{@code EntityLiving.enchantEquipment}，EntityLiving.java:1040-1045）：
     * <pre>
     *   float tension = this.worldObj.getLocationTensionFactor(posX, posY, posZ);
     *   if (this.rand.nextFloat() &lt; 0.1f * tension) {
     *       EnchantmentHelper.addRandomEnchantment(this.rand, item_stack,
     *           (int)(5.0f + tension * (float)this.rand.nextInt(18)));
     *   }
     * </pre>
     *
     * <p><b>1.12.2 原版</b>（javap 字节码实测）：结构与 R196 <b>逐字同构</b> ——
     * 同为「{@code nextFloat() < C × 因子}」门控 → 主手武器 →
     * {@code (int)(5.0f + 因子 × rand.nextInt(18))} 附魔等级 →
     * {@code EnchantmentHelper.addRandomEnchantment}。
     * <b>两处差异</b>：① 概率系数 1.12.2 为 {@code 0.25f}，R196 为 {@code 0.1f}；
     * ② 概率因子 1.12.2 用 {@code DifficultyInstance.getClampedAdditionalDifficulty()}，R196 用张力。
     * 本注入把这两处改回 R196 口径，其余逻辑逐行保留。
     *
     * <p><b>召唤边界</b>：1.12.2 中该方法亦仅由 {@code EntityZombie} 调用（javap 实测），
     * 与 R196 中 {@code enchantEquipment} 经 {@code randomizeForMob} 的实际生效范围一致。
     */
    @Inject(method = "setEnchantmentBasedOnDifficulty", at = @At("HEAD"), cancellable = true)
    private void icpm$enchantByTension(DifficultyInstance difficulty, CallbackInfo ci) {
        this.icpm$runEnchantByTension(difficulty);
        ci.cancel();
    }

    private void icpm$runEnchantByTension(DifficultyInstance difficulty) {
        EntityLiving self = (EntityLiving) (Object) this;
        Random rand = self.world.rand;

        ItemStack mainhand = self.getHeldItemMainhand();
        if (mainhand.isEmpty()) {
            return;
        }

        // R196: float tension = getLocationTensionFactor(...);
        float tension = ICPMTension.getTension(self.world, self);
        // R196: if (this.rand.nextFloat() < 0.1f * tension)
        if (rand.nextFloat() >= 0.1f * tension) {
            return;
        }
        // R196: (int)(5.0f + tension * (float)this.rand.nextInt(18))
        int level = (int) (5.0f + tension * (float) rand.nextInt(18));
        // 1.12.2 签名多一个「允许宝藏附魔」布尔 → 传 true（R196 无宝藏限制）
        ItemStack enchanted = net.minecraft.enchantment.EnchantmentHelper
                .addRandomEnchantment(rand, mainhand, level, true);
        self.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, enchanted);
    }
}
