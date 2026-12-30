package name.icpm.feature.tension;

import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.init.MobEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

/**
 * ICPM 张力系统 · 行为钩子层（R196 判决源对应，1.12.2 端）。
 *
 * <p>本类承载 R196 中「吃张力」的全部消费点（判决源：1.6.4-MITE decompile）：
 * <ol>
 *   <li>{@code EntityLiving.enchantEquipment(ItemStack)}（EntityLiving.java:1040-1045）——
 *       随机附魔，概率 {@code 0.1 × 张力}，等级 {@code (int)(5 + 张力 × rand.nextInt(18))}；</li>
 *   <li>{@code ItemStack.randomizeForMob(EntityLiving, boolean)}（ItemStack.java:943-950）——
 *       「先 enchantEquipment，再随机耐久」的组合动作；</li>
 *   <li>{@code ItemStack.applyRandomItemStackDamageForMob(EntityLiving)}（ItemStack.java:905-928）——
 *       随机耐久：已附魔 {@code 0.5f}，未附魔 {@code 0.7f} 为基数，再 {@code +0.3f × rand}；</li>
 *   <li>{@code EntitySpider.onSpawnWithEgg}（EntitySpider.java:47）——
 *       困难难度下 {@code 0.1 × 张力} 概率给蜘蛛随机药水（四选一，无限时长）；</li>
 *   <li>{@code EntityZombie.onSpawnWithEgg}（EntityZombie.java:306-317）——
 *       {@code 张力 × 0.05} 概率成为「首领僵尸」：额外 maxHealth 与击退抗性。</li>
 * </ol>
 *
 * <p><b>1.12.2 平台口径</b>：
 * <ul>
 *   <li>1.12.2 无 {@code ItemStack.randomizeForMob} → 本类提供等价的
 *       {@link #randomizeForMob}（附魔 + 随机耐久两步），语义与 R196 一致；</li>
 *   <li>1.12.2 的 {@code EnchantmentHelper.addRandomEnchantment(Random, ItemStack, int, boolean)}
 *       与 R196 {@code addRandomEnchantment(Random, ItemStack, int)} 参数结构一致
 *       （javap 实测），仅多一个「允许宝藏附魔」布尔 → 本移植传 {@code true}（R196 无宝藏限制）。</li>
 * </ul>
 */
public final class ICPMTensionHooks {

    /** R196：随机附魔基础概率系数（{@code 0.1f * tension}） */
    public static final float ENCHANT_CHANCE_FACTOR = 0.1f;

    /** R196：随机附魔等级基数（{@code 5 + tension * rand.nextInt(18)}） */
    public static final int ENCHANT_LEVEL_BASE = 5;

    /** R196：随机附魔等级的随机上界基数（{@code rand.nextInt(18)}） */
    public static final int ENCHANT_LEVEL_SPAN = 18;

    /** R196：蜘蛛药水概率系数（困难难度下 {@code 0.1f * tension}） */
    public static final float SPIDER_POTION_CHANCE_FACTOR = 0.1f;

    /** R196：僵尸首领概率系数（{@code tension * 0.05f}） */
    public static final float ZOMBIE_LEADER_CHANCE_FACTOR = 0.05f;

    private ICPMTensionHooks() {
    }

    // ---------------------------------------------------------------- 附魔

    /**
     * R196 {@code EntityLiving.enchantEquipment(ItemStack)}（EntityLiving.java:1040-1045）：
     *
     * <pre>
     *   float tension = this.worldObj.getLocationTensionFactor(posX, posY, posZ);
     *   if (this.rand.nextFloat() &lt; 0.1f * tension) {
     *       EnchantmentHelper.addRandomEnchantment(this.rand, item_stack,
     *           (int)(5.0f + tension * (float)this.rand.nextInt(18)));
     *   }
     * </pre>
     *
     * @param owner 装备持有者（生物）
     * @param stack 待附魔的物品栈
     * @return 是否成功施加了附魔
     */
    public static boolean enchantEquipment(EntityLiving owner, ItemStack stack) {
        if (owner == null || stack == null || stack.isEmpty()) {
            return false;
        }
        float tension = ICPMTension.getTension(owner.world, owner);
        if (owner.world.rand.nextFloat() >= ENCHANT_CHANCE_FACTOR * tension) {
            return false;
        }
        int level = computeEnchantLevel(tension, owner.world.rand);
        EnchantmentHelper.addRandomEnchantment(owner.world.rand, stack, level, true);
        return true;
    }

    /**
     * R196 {@code (int)(5.0f + tension * (float)rand.nextInt(18))} —— 传入附魔等级的计算式。
     *
     * <p><b>注意</b>：这是<b>传入</b> {@code EnchantmentHelper.addRandomEnchantment} 的等级参数，
     * <b>不是</b>物品上最终的附魔等级 —— 后者由
     * {@code buildEnchantmentList} 按各附魔自身的 min/maxEnchantability 与 maxLevel 决定
     * （R196 {@code getEnchantmentDatas} 与 1.12.2 同构，实际等级常低于传入值）。
     * 本方法抽出为 public 便于自检直接断言 R196 公式本身。
     *
     * @param tension 张力值
     * @param rand 随机源
     * @return 传入附魔等级
     */
    public static int computeEnchantLevel(float tension, java.util.Random rand) {
        return (int) (ENCHANT_LEVEL_BASE + tension * (float) rand.nextInt(ENCHANT_LEVEL_SPAN));
    }

    /**
     * R196 {@code ItemStack.randomizeForMob(EntityLiving owner, boolean may_be_enchanted)}
     * （ItemStack.java:943-950）：
     *
     * <pre>
     *   public ItemStack randomizeForMob(EntityLiving owner, boolean may_be_enchanted) {
     *       if (may_be_enchanted) { owner.enchantEquipment(this); }
     *       this.applyRandomItemStackDamageForMob(owner);
     *       return this;
     *   }
     * </pre>
     *
     * <p>1.12.2 无此方法 → 本类复刻「先附魔（吃张力）→ 再随机耐久」两步。
     *
     * @param owner 装备持有者（生物）
     * @param stack 待随机化的物品栈（原地修改）
     */
    public static void randomizeForMob(EntityLiving owner, ItemStack stack) {
        if (owner == null || stack == null || stack.isEmpty()) {
            return;
        }
        // R196: if (may_be_enchanted) owner.enchantEquipment(this);
        enchantEquipment(owner, stack);
        // R196: this.applyRandomItemStackDamageForMob(owner);
        applyRandomItemStackDamageForMob(owner, stack);
    }

    /**
     * R196 {@code ItemStack.applyRandomItemStackDamageForMob(EntityLiving owner)}
     * （ItemStack.java:905-928）。
     *
     * <p>R196 原文关键行：
     * <pre>
     *   float fraction_damaged = (this.isItemEnchanted() ? 0.5f : 0.7f) + 0.3f * owner.rand.nextFloat();
     *   int damage = (int)((float)this.getMaxDamage() * fraction_damaged);
     *   if (damage &gt;= this.getMaxDamage()) { damage = this.getMaxDamage() - 1; }
     *   this.setItemDamage(damage);
     * </pre>
     *
     * <p><b>1.12.2 口径</b>：R196 前半段的「品质降级」分支（木材/皮革且品质≥average且未附魔则降一档）
     * 依赖 R196 独有的 Item 品质体系；1.12.2 端品质在本树已由 {@code ICPMQuality} 以 NBT 承载，
     * 但 R196 那条降级判定同时要求「物品材质为 wood/leather」，1.12.2 原版 Item 无该材质分类
     * → 该子分支无对应表达手段，<b>记录为平台差异，本批不实现</b>；
     * 随机耐久的主干（附魔与否的基数差异 + 0.3f 随机 + 上限夹到 maxDamage−1）逐行移植。
     *
     * @param owner 装备持有者（提供随机数）
     * @param stack 物品栈（原地修改耐久）
     */
    public static void applyRandomItemStackDamageForMob(EntityLiving owner, ItemStack stack) {
        if (owner == null || stack == null || stack.isEmpty()) {
            return;
        }
        if (!stack.isItemStackDamageable()) {
            return;
        }
        int maxDamage = stack.getMaxDamage();
        if (maxDamage <= 0) {
            return;
        }
        // R196: (isItemEnchanted() ? 0.5f : 0.7f) + 0.3f * rand.nextFloat()
        boolean enchanted = stack.isItemEnchanted();
        float fractionDamaged = (enchanted ? 0.5f : 0.7f) + 0.3f * owner.world.rand.nextFloat();
        int damage = (int) ((float) maxDamage * fractionDamaged);
        // R196: if (damage >= maxDamage) damage = maxDamage - 1;
        if (damage >= maxDamage) {
            damage = maxDamage - 1;
        }
        stack.setItemDamage(damage);
    }

    // ---------------------------------------------------------------- 蜘蛛药水

    /**
     * R196 {@code EntitySpider.onSpawnWithEgg}（EntitySpider.java:47）的药水分支：
     *
     * <pre>
     *   if (this.worldObj.difficultySetting &gt; 2
     *       &amp;&amp; this.worldObj.rand.nextFloat() &lt; 0.1f * this.worldObj.getLocationTensionFactor(...)) {
     *       ((SpiderEffectsGroupData)par1EntityLivingData1).func_111104_a(this.worldObj.rand);
     *   }
     *   ...
     *   if (par1EntityLivingData1 instanceof SpiderEffectsGroupData &amp;&amp; (var4 = field_111105_a) &gt; 0
     *       &amp;&amp; Potion.potionTypes[var4] != null) {
     *       this.addPotionEffect(new PotionEffect(var4, Integer.MAX_VALUE));
     *   }
     * </pre>
     *
     * <p>药水四选一（R196 {@code SpiderEffectsGroupData.func_111104_a}）：
     * {@code nextInt(4)} → 0/1 速度、2 力量、3 再生、其余 隐身（无限时长）。
     *
     * @param spider 蜘蛛实体
     * @return 是否施加了药水
     */
    public static boolean applySpiderTensionPotion(net.minecraft.entity.monster.EntitySpider spider) {
        if (spider == null || spider.world == null) {
            return false;
        }
        // R196: difficultySetting > 2（困难）
        if (spider.world.getDifficulty().getId() <= 2) {
            return false;
        }
        float tension = ICPMTension.getTension(spider.world, spider);
        if (spider.world.rand.nextFloat() >= SPIDER_POTION_CHANCE_FACTOR * tension) {
            return false;
        }
        // R196: SpiderEffectsGroupData.func_111104_a(rand) —— 四选一
        Potion potion = pickSpiderPotion(spider.world.rand);
        // R196: new PotionEffect(var4, Integer.MAX_VALUE) —— 无限时长
        spider.addPotionEffect(new PotionEffect(potion, Integer.MAX_VALUE, 0));
        return true;
    }

    /**
     * R196 {@code SpiderEffectsGroupData.func_111104_a(Random)} 的药水选择表。
     *
     * <p>R196 原文：
     * <pre>
     *   int var2 = par1Random.nextInt(4);
     *   if (var2 &lt;= 1)      this.field_111105_a = Potion.moveSpeed.id;
     *   else if (var2 &lt;= 2) this.field_111105_a = Potion.damageBoost.id;
     *   else if (var2 &lt;= 3) this.field_111105_a = Potion.regeneration.id;
     *   else if (var2 &lt;= 4) this.field_111105_a = Potion.invisibility.id;
     * </pre>
     *
     * <p>注意 R196 的判定链用 {@code <=} 且初值是 {@code nextInt(4)}（0..3），
     * 故 {@code var2 &lt;= 1} → 速度（2/4）、{@code == 2} → 力量（1/4）、
     * {@code == 3} → 再生（1/4）、{@code else} 分支（{@code var2 &lt;= 4}）实际<b>不可达</b>。
     * 本移植<b>严格按 R196 判定链</b>实现 → 速度 50% / 力量 25% / 再生 25%，
     * 隐身分支在 R196 中即不可达（不擅自修正，忠实判决源）。
     */
    public static Potion pickSpiderPotion(java.util.Random rand) {
        int roll = rand.nextInt(4);
        if (roll <= 1) {
            return MobEffects.SPEED;
        }
        if (roll <= 2) {
            return MobEffects.STRENGTH;
        }
        if (roll <= 3) {
            return MobEffects.REGENERATION;
        }
        // R196 的 else 分支在 nextInt(4) 下不可达；保留以完整对应判决源结构
        return MobEffects.INVISIBILITY;
    }

    // ---------------------------------------------------------------- 僵尸首领

    /**
     * R196 {@code EntityZombie.onSpawnWithEgg}（EntityZombie.java:306-317）的首领分支：
     *
     * <pre>
     *   float var2 = this.worldObj.getLocationTensionFactor(posX, posY, posZ);
     *   ...
     *   if (this.rand.nextFloat() &lt; var2 * 0.05f) {
     *       this.getEntityAttribute(field_110186_bp).applyModifier(
     *           new AttributeModifier("Leader zombie bonus", this.rand.nextDouble() * 0.25 + 0.5, 0));
     *       this.getEntityAttribute(SharedMonsterAttributes.maxHealth).applyModifier(
     *           new AttributeModifier("Leader zombie bonus", this.rand.nextDouble() * 3.0 + 1.0, 2));
     *   }
     * </pre>
     *
     * <p>R196 {@code field_110186_bp} = 击退抗性（knockbackResistance）。
     *
     * <p><b>1.12.2 口径</b>：属性修饰符的操作码在 1.12.2 为 {@code 0=ADDITION / 1=MULTIPLY_BASE / 2=MULTIPLY_TOTAL}，
     * R196 的 {@code 0} → {@code ADDITION}、{@code 2} → {@code MULTIPLY_TOTAL}，一一对应。
     *
     * @param zombie 僵尸实体
     * @return 是否成为首领僵尸
     */
    public static boolean applyZombieLeaderBonus(net.minecraft.entity.monster.EntityZombie zombie) {
        if (zombie == null || zombie.world == null) {
            return false;
        }
        float tension = ICPMTension.getTension(zombie.world, zombie);
        if (zombie.world.rand.nextFloat() >= tension * ZOMBIE_LEADER_CHANCE_FACTOR) {
            return false;
        }
        // R196: knockbackResistance += rand.nextDouble() * 0.25 + 0.5   （op 0 = ADDITION）
        IAttributeInstance knockback = zombie.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE);
        if (knockback != null) {
            knockback.applyModifier(new AttributeModifier(
                    "icpm:leader zombie bonus", zombie.world.rand.nextDouble() * 0.25 + 0.5, 0));
        }
        // R196: maxHealth += rand.nextDouble() * 3.0 + 1.0              （op 2 = MULTIPLY_TOTAL）
        IAttributeInstance maxHealth = zombie.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.applyModifier(new AttributeModifier(
                    "icpm:leader zombie bonus", zombie.world.rand.nextDouble() * 3.0 + 1.0, 2));
            // 加了 maxHealth 后必须把当前血量拉满，否则新上限下会呈现「半血」假象
            zombie.setHealth(zombie.getMaxHealth());
        }
        return true;
    }
}
