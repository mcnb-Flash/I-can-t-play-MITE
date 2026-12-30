package name.icpm.feature.enchantment;

import net.minecraft.block.Block;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockLog;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityFishHook;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemTool;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import name.icpm.feature.farming.ICPMDeadCropBlock;
import name.icpm.feature.farming.ICPMFertilizedFarmland;
import name.icpm.feature.farming.ICPMMiteCropRules;
import name.icpm.feature.farming.ICPMPlantDisease;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.ArrowLooseEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * ICPM 自定义附魔效果落地（R196 行为 → 1.12.2 事件钩子）。
 *
 * <p><b>设计原则（与本项目铁律一致）</b>：
 * 全部效果逻辑逐条回查 R196 反编译源码（见各方法注释里的 {@code 文件:行} 判决源），
 * 不做猜测式实现；原版缺失的 MITE 专用物品（cudgel/war_hammer/scythe/knife/dagger/mattock/
 * cuirass/leggings 细分）按 1.12.2 最接近物品代理（sword/axe/handle/armor+槽），
 * 平台受限处一律在注释中记录口径与取舍，<b>不跳过</b>。
 *
 * <p><b>实现路径</b>：全部效果走 Forge 事件总线，不新增 mixin。其中
 * {@code fishing_fortune} 的「咬钩频率」经 {@link EntityFishHook#setLureSpeed(int)}
 * 落地（1.12.2 原版中 lure 直接缩短咬钩等待 {@code field_146039_cu -= lure*20}），
 * 与 R196「{@code chance_in *= 0.9^level}」的<b>实际效果（鱼更快上钩）逐字等价</b>。
 *
 * <p><b>R196 概率公式对照</b>：
 * <ul>
 *   <li>{@code stun}：{@code (double)level > Math.random()*10} → 命中率 {@code level/10}；</li>
 *   <li>{@code vampiric}：{@code Math.random()*10 > level} 才不回血 → 回血率 {@code 1-level/10}；</li>
 *   <li>{@code disarming}：{@code rand < levelFraction(disarming)} = {@code level/5}；</li>
 *   <li>{@code poison}：{@code rand < levelFraction(poison)} = {@code level/5}；</li>
 *   <li>{@code harvesting}：额外产量 {@code level/10}（R196 {@code fraction*0.5 = level/5*0.5}）；</li>
 *   <li>{@code butchering}：额外掉落 {@code rand.nextInt(1+level)}；</li>
 *   <li>{@code arrow_recovery}：{@code rand.nextInt(5) < level}；</li>
 *   <li>{@code quickness}：满拉所需 tick {@code 20 - 2*level}（R196 {@code 20 - levelFractionOfInteger(quickness,10)}）。</li>
 * </ul>
 *
 * @author ICPM
 */
public final class ICPMEnchantmentEffects {

    /** 统一随机数源（服务端逻辑单线程，单例足够）。 */
    private static final Random RNG = new Random();

    /**
     * {@code speed} 附魔属性修饰的固定 UUID（用于增量更新，避免 modifier 叠加）。
     * R196：{@code PlayerCapabilities.walkSpeed *= 1 + level*0.05}。
     */
    private static final UUID SPEED_UUID =
            UUID.fromString("9c1b4f3e-1c3a-4b2d-8e7a-1f2b3c4d5e6f");

    /** 附魔等级 / 最大等级 = 5 的通用分母（disarming/poison/true_flight 概率/插值用）。 */
    private static final double MAX5 = 5.0;

    /** 各玩家上次应用的 speed 等级（用于增量更新修饰符）。 */
    private static final Map<EntityPlayer, Integer> LAST_SPEED_LEVEL = new WeakHashMap<>();

    /** tree_felling 重入保护（destroyBlock 会同步再触发 BreakEvent，必须拦截）。 */
    private static boolean treeFellingActive = false;

    private ICPMEnchantmentEffects() {
    }

    /** 客户端侧跳过（所有玩法变更只在逻辑服务端生效，避免双端重复/不同步）。 */
    private static boolean isClient(Entity entity) {
        return entity == null || entity.getEntityWorld() == null || entity.getEntityWorld().isRemote;
    }

    // ====================================================================
    //  攻击类：stun / vampiric / disarming（LivingHurtEvent）
    // ====================================================================

    /**
     * R196 {@code EntityMob.java:102-105} / {@code EntityPlayer.java:1226-1229}：
     * 攻击者武器带 stun 时，{@code (double)stunning > Math.random()*10} →
     * 给<b>受害者</b>上减速（{@code moveSlowdown}，时长 {@code level*50} tick，等级 {@code level*5}）。
     */
    @SubscribeEvent
    public static void onStun(LivingHurtEvent event) {
        EntityLivingBase victim = event.getEntityLiving();
        if (victim == null || isClient(victim)) {
            return;
        }
        if (event.getSource().isProjectile()) {
            return; // R196 仅在近战攻击方法内触发，排除箭/火球等
        }
        Entity attacker = event.getSource().getTrueSource();
        if (!(attacker instanceof EntityLivingBase)) {
            return;
        }
        int level = EnchantmentHelper.getEnchantmentLevel(
                ICPMEnchantments.STUN, ((EntityLivingBase) attacker).getHeldItemMainhand());
        if (level <= 0) {
            return;
        }
        if (RNG.nextDouble() * 10.0 < (double) level) {
            victim.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, level * 50, level * 5));
        }
    }

    /**
     * R196 {@code EnchantmentHelper.getVampiricTransfer}（:325-339）+ 调用点
     * {@code EntityMob.java:106} / {@code EntityPlayer.java:1230}：
     * 攻击者武器带 vampiric 时，{@code Math.random()*10 > level} 则不回血，
     * 否则回血 {@code floor(damage*0.5*random)}（至少 1），回血施加于<b>攻击者</b>。
     */
    @SubscribeEvent
    public static void onVampiric(LivingHurtEvent event) {
        EntityLivingBase victim = event.getEntityLiving();
        if (victim == null || isClient(victim)) {
            return;
        }
        if (event.getSource().isProjectile()) {
            return;
        }
        Entity attacker = event.getSource().getTrueSource();
        if (!(attacker instanceof EntityLivingBase)) {
            return;
        }
        float damage = event.getAmount();
        if (damage <= 0.0F) {
            return;
        }
        int level = EnchantmentHelper.getEnchantmentLevel(
                ICPMEnchantments.VAMPIRIC, ((EntityLivingBase) attacker).getHeldItemMainhand());
        if (level <= 0) {
            return;
        }
        if (RNG.nextDouble() * 10.0 > (double) level) {
            return; // R196：未触发回血
        }
        int transfer = (int) ((double) (damage * 0.5F) * RNG.nextDouble());
        if (transfer < 1) {
            transfer = 1;
        }
        ((EntityLivingBase) attacker).heal((float) transfer);
    }

    /**
     * R196 {@code EntityPlayer.java:1215-1220}：
     * 攻击者武器带 disarming 时，{@code rand < levelFraction(disarming)}（= {@code level/5}），
     * 且受害者为生物 → 随机掉落并清空其一件装备，并设 {@code ticks_disarmed=40}。
     * 1.12.2 无 {@code ticks_disarmed} 机制（见下方「平台受限口径」），仅做掉落+清空。
     */
    @SubscribeEvent
    public static void onDisarming(LivingHurtEvent event) {
        EntityLivingBase victim = event.getEntityLiving();
        if (victim == null || isClient(victim)) {
            return;
        }
        if (event.getSource().isProjectile()) {
            return;
        }
        Entity attacker = event.getSource().getTrueSource();
        if (!(attacker instanceof EntityLivingBase)) {
            return;
        }
        int level = EnchantmentHelper.getEnchantmentLevel(
                ICPMEnchantments.DISARMING, ((EntityLivingBase) attacker).getHeldItemMainhand());
        if (level <= 0) {
            return;
        }
        if (RNG.nextDouble() >= (double) level / MAX5) {
            return;
        }
        EntityEquipmentSlot[] slots = {
                EntityEquipmentSlot.MAINHAND, EntityEquipmentSlot.OFFHAND,
                EntityEquipmentSlot.HEAD, EntityEquipmentSlot.CHEST,
                EntityEquipmentSlot.LEGS, EntityEquipmentSlot.FEET
        };
        List<EntityEquipmentSlot> filled = new ArrayList<>();
        for (EntityEquipmentSlot slot : slots) {
            ItemStack eq = victim.getItemStackFromSlot(slot);
            if (eq != null && !eq.isEmpty()) {
                filled.add(slot);
            }
        }
        if (filled.isEmpty()) {
            return;
        }
        EntityEquipmentSlot target = filled.get(RNG.nextInt(filled.size()));
        ItemStack dropped = victim.getItemStackFromSlot(target).copy();
        victim.setItemStackToSlot(target, ItemStack.EMPTY);
        World world = victim.getEntityWorld();
        if (world != null && !world.isRemote) {
            EntityItem entityItem = new EntityItem(world, victim.posX,
                    victim.posY + 0.5, victim.posZ, dropped);
            world.spawnEntity(entityItem);
        }
        // 平台受限口径：R196 ticks_disarmed=40（被缴械后短暂无法重新装备）在 1.12.2 无等价落点，
        // 故仅做「掉落+清空」这一核心行为，未复刻 40 tick 禁装窗口。
    }

    // ====================================================================
    //  掉落类：butchering（LivingDropsEvent）
    // ====================================================================

    /**
     * R196 {@code DamageSource.getButcheringModifier} + 调用点
     * {@code EntityCow.java:128} / {@code EntityPig.java:145} / {@code EntitySheep.java:120} /
     * {@code EntityHorse.java:539} / {@code EntityArachnid.java:226}：
     * 攻击者武器带 butchering 时，额外掉落 {@code rand.nextInt(1+level)} 件该生物的主产物。
     */
    @SubscribeEvent
    public static void onButchering(LivingDropsEvent event) {
        if (isClient(event.getEntityLiving())) {
            return;
        }
        Entity responsible = event.getSource().getTrueSource();
        if (!(responsible instanceof EntityLivingBase)) {
            return;
        }
        int level = EnchantmentHelper.getEnchantmentLevel(
                ICPMEnchantments.BUTCHERING, ((EntityLivingBase) responsible).getHeldItemMainhand());
        if (level <= 0) {
            return;
        }
        net.minecraft.item.Item[] drops = butcheringDrops(event.getEntityLiving());
        if (drops == null || drops.length == 0) {
            return;
        }
        int extra = RNG.nextInt(1 + level);
        if (extra <= 0) {
            return;
        }
        World world = event.getEntityLiving().getEntityWorld();
        if (world == null || world.isRemote) {
            return;
        }
        for (net.minecraft.item.Item item : drops) {
            EntityItem entityItem = new EntityItem(world, event.getEntityLiving().posX,
                    event.getEntityLiving().posY + 0.5, event.getEntityLiving().posZ,
                    new ItemStack(item, extra));
            event.getDrops().add(entityItem);
        }
    }

    /** R196 butchering 的各生物主产物映射（按实体类名匹配，免引大量实体类）。 */
    private static net.minecraft.item.Item[] butcheringDrops(EntityLivingBase victim) {
        String name = victim.getClass().getSimpleName();
        switch (name) {
            case "EntityCow":
                return new net.minecraft.item.Item[]{Items.BEEF, Items.LEATHER};
            case "EntityPig":
                return new net.minecraft.item.Item[]{Items.PORKCHOP};
            case "EntitySheep":
                return new net.minecraft.item.Item[]{Items.MUTTON, Item.getItemFromBlock(Blocks.WOOL)};
            case "EntityChicken":
                return new net.minecraft.item.Item[]{Items.CHICKEN, Items.FEATHER};
            case "EntityRabbit":
                return new net.minecraft.item.Item[]{Items.RABBIT};
            case "EntityHorse":
            case "EntityDonkey":
            case "EntityMule":
            case "EntityLlama":
            case "EntityZombieHorse":
            case "EntitySkeletonHorse":
                return new net.minecraft.item.Item[]{Items.LEATHER};
            case "EntitySpider":
            case "EntityCaveSpider":
                return new net.minecraft.item.Item[]{Items.STRING, Items.SPIDER_EYE};
            default:
                return null;
        }
    }

    // ====================================================================
    //  采集类：tree_felling（BreakEvent）/ harvesting + fertility（HarvestDropsEvent / RightClickBlock）
    // ====================================================================

    /**
     * R196 {@code ItemInWorldManager.java:174-181}：
     * 用带 tree_felling 的斧头砍原木时，向上逐格（最多 level 格）自动伐木。
     * 重入保护防止 destroyBlock 同步再触发本钩。
     */
    @SubscribeEvent
    public static void onTreeFelling(BlockEvent.BreakEvent event) {
        EntityPlayer player = event.getPlayer();
        if (player == null || isClient(player)) {
            return;
        }
        if (treeFellingActive) {
            return;
        }
        if (!(event.getState().getBlock() instanceof BlockLog)) {
            return;
        }
        int level = EnchantmentHelper.getEnchantmentLevel(
                ICPMEnchantments.TREE_FELLING, player.getHeldItemMainhand());
        if (level <= 0) {
            return;
        }
        treeFellingActive = true;
        try {
            World world = event.getWorld();
            BlockPos pos = event.getPos();
            for (int dy = 1; dy <= level; ++dy) {
                BlockPos up = pos.up(dy);
                if (world.getBlockState(up).getBlock() instanceof BlockLog) {
                    world.destroyBlock(up, true); // 掉落原木物品
                }
            }
        } finally {
            treeFellingActive = false;
        }
    }

    /**
     * R196 {@code BlockCrops.dropBlockAsEntityItem}（{@code BlockCrops.java:297-330}）
     * —— 作物收获掉落的<b>完整规则</b>，同时承载 harvesting 附魔。
     *
     * <pre>
     * 非玩家破坏           → 保留 1.12.2 原版掉落（R196 只处理 BlockBreakInfo 有收获者的情形）
     * 枯死作物             → 0
     * 染病（isBlighted）    → 0
     * growth == 0          → 1 个种子
     * 中间生长阶段          → 0
     * 成熟                 → getMatureYield() 份作物，每份再按 level/10 概率 +1
     * </pre>
     *
     * <p><b>这里同时修掉两个旧偏差</b>：
     * <ol>
     *   <li>旧实现按「数量 × level/10」取整追加，等级 1~4 时取整后几乎恒为 0，
     *       等于附魔不生效；R196 是<b>每份掉落独立再掷一次</b>
     *       （{@code Block.dropBlockAsEntityItem} 里 {@code if (chance > 1.0f && rand.nextFloat() < chance - 1.0f)}），
     *       即 frac = level/5×0.5 = level/10。</li>
     *   <li>旧实现没判工具是否有效，徒手也能触发；R196 要求
     *       {@code tool != null && tool.isEffectiveAgainstBlock(block, metadata)}
     *       （{@code BlockCrops.java:311}）。1.12.2 侧等价判据：
     *       手持工具/锄且 {@code getDestroySpeed > 1.0F}。</li>
     * </ol>
     *
     * <p><b>平台口径</b>：1.12.2 的成熟作物原本还会额外掉 0~3 个种子，
     * R196 成熟时<b>不掉种子</b>，这里按 R196 清空重建，种子一并去掉。
     */
    @SubscribeEvent
    public static void onHarvesting(BlockEvent.HarvestDropsEvent event) {
        EntityPlayer player = event.getHarvester();
        if (player == null || isClient(player)) {
            return;
        }
        IBlockState state = event.getState();
        Block block = state.getBlock();
        if (!(block instanceof BlockCrops)) {
            return;
        }
        List<ItemStack> drops = event.getDrops();
        World world = event.getWorld();
        BlockPos pos = event.getPos();
        drops.clear();
        if (block instanceof ICPMDeadCropBlock) {
            return; // 枯死作物无掉落
        }
        if (ICPMPlantDisease.INSTANCE.isDiseased(world, pos)) {
            return; // 染病不掉落
        }
        BlockCrops crops = (BlockCrops) block;
        int age = state.getValue(BlockCrops.AGE); // getAge 是 protected，直接读 AGE 属性等价
        if (age == 0) {
            // R196：刚种下的作物被挖掉只还 1 个种子
            drops.add(new ItemStack(crops.getItemDropped(state, RNG, 0)));
            return;
        }
        if (!crops.isMaxAge(state)) {
            return; // 中间生长阶段不掉落
        }
        Item cropItem = crops.getItemDropped(state, RNG, 0);
        int yield = ICPMMiteCropRules.matureYield(crops);
        float extra = harvestingFraction(player, state);
        for (int i = 0; i < yield; ++i) {
            drops.add(new ItemStack(cropItem));
            if (extra > 0.0F && RNG.nextFloat() < extra) {
                drops.add(new ItemStack(cropItem));
            }
        }
    }

    /**
     * R196 {@code EnchantmentHelper.getEnchantmentLevelFraction(harvesting, stack) * 0.5f}
     * 加上 {@code ItemTool.isEffectiveAgainstBlock} 的门槛。
     *
     * @return 每份掉落的额外掉落概率（0 表示无加成）
     */
    private static float harvestingFraction(EntityPlayer player, IBlockState state) {
        ItemStack held = player.getHeldItemMainhand();
        if (held.isEmpty()) {
            return 0.0F;
        }
        int level = EnchantmentHelper.getEnchantmentLevel(ICPMEnchantments.HARVESTING, held);
        if (level <= 0) {
            return 0.0F;
        }
        Item item = held.getItem();
        if (!(item instanceof ItemTool) && !(item instanceof ItemHoe)) {
            return 0.0F;
        }
        if (item.getDestroySpeed(held, state) <= 1.0F) {
            return 0.0F;
        }
        return (float) level / (float) ICPMHarvestingEnchantment.MAX_LEVEL * 0.5F;
    }

    /**
     * R196 {@code ItemHoe.java:88-91}：翻耕泥土/草方块时，
     * {@code Math.random() < levelFraction(fertility)} → 把这块新耕地标记为「已施肥」。
     *
     * <p><b>时机说明</b>：Forge 的 {@code RightClickBlock} 在 {@code ItemHoe.onItemUse} 之前触发，
     * 此刻方块还是泥土。这里判断的条件与原版 {@code ItemHoe} 完全一致（主手锄头、
     * 目标是泥土/草/草径、上方为空气），满足才按其概率<b>预先</b>标记该坐标；
     * 随后原版把泥土变成耕地，标记即生效。若原版因故没翻耕成功，该坐标仍是泥土，
     * {@link ICPMFertilizedFarmland#isFertilized} 的自净逻辑会把它清掉，不会留下幽灵标记。
     */
    @SubscribeEvent
    public static void onFertilityTill(PlayerInteractEvent.RightClickBlock event) {
        EntityPlayer player = event.getEntityPlayer();
        if (player == null || isClient(player) || event.getHand() != EnumHand.MAIN_HAND) {
            return;
        }
        ItemStack held = event.getItemStack();
        if (!(held.getItem() instanceof ItemHoe)) {
            return;
        }
        World world = event.getWorld();
        BlockPos pos = event.getPos();
        Block target = world.getBlockState(pos).getBlock();
        if (target != Blocks.DIRT && target != Blocks.GRASS && target != Blocks.GRASS_PATH) {
            return;
        }
        if (!world.isAirBlock(pos.up())) {
            return;
        }
        int level = EnchantmentHelper.getEnchantmentLevel(ICPMEnchantments.FERTILITY, held);
        if (level <= 0) {
            return;
        }
        if (RNG.nextFloat() < (float) level / (float) ICPMFertilityEnchantment.MAX_LEVEL) {
            ICPMFertilizedFarmland.setFertilized(world, pos, true);
        }
    }

    /**
     * R196 {@code ItemHoe.java:108-115}：用锄头<b>破坏成熟作物</b>时，
     * 按 {@code levelFraction(fertility)} 概率把下方耕地标记为已施肥。
     */
    @SubscribeEvent
    public static void onFertilityHoeHarvest(BlockEvent.BreakEvent event) {
        EntityPlayer player = event.getPlayer();
        if (player == null || isClient(player)) {
            return;
        }
        ItemStack held = player.getHeldItemMainhand();
        if (!(held.getItem() instanceof ItemHoe)) {
            return;
        }
        Block block = event.getState().getBlock();
        if (!(block instanceof BlockCrops) || block instanceof ICPMDeadCropBlock) {
            return;
        }
        if (!((BlockCrops) block).isMaxAge(event.getState())) {
            return;
        }
        int level = EnchantmentHelper.getEnchantmentLevel(ICPMEnchantments.FERTILITY, held);
        if (level <= 0) {
            return;
        }
        BlockPos below = event.getPos().down();
        if (event.getWorld().getBlockState(below).getBlock() != Blocks.FARMLAND) {
            return;
        }
        if (RNG.nextFloat() < (float) level / (float) ICPMFertilityEnchantment.MAX_LEVEL) {
            ICPMFertilizedFarmland.setFertilized(event.getWorld(), below, true);
        }
    }

    /**
     * R196 {@code BlockFarmland.java:110-120}：已施肥的耕地被踩不会退化成泥土
     * （原版 {@code onFallenUpon} 里 {@code wetness>0 || isFertilized} 就直接 return）。
     */
    @SubscribeEvent
    public static void onFertilizedFarmlandTrample(BlockEvent.FarmlandTrampleEvent event) {
        World world = event.getWorld();
        if (world == null || world.isRemote) {
            return;
        }
        if (ICPMFertilizedFarmland.isFertilized(world, event.getPos())) {
            event.setCanceled(true);
        }
    }

    // ====================================================================
    //  弓箭类：arrow_recovery + quickness（ArrowLooseEvent）
    //          true_flight + poison（EntityJoinWorldEvent / ProjectileImpactEvent）
    // ====================================================================

    /**
     * R196 {@code EntityLivingBase.java:1233}：{@code rand.nextInt(5) < level} → 回收一支箭。
     * 在 ArrowLooseEvent 内（弹药尚未被消耗）补回一支箭，等价于「回收」。
     */
    @SubscribeEvent
    public static void onArrowRecovery(ArrowLooseEvent event) {
        EntityPlayer player = event.getEntityPlayer();
        if (player == null || isClient(player)) {
            return;
        }
        int level = EnchantmentHelper.getEnchantmentLevel(
                ICPMEnchantments.ARROW_RECOVERY, event.getBow());
        if (level <= 0) {
            return;
        }
        if (RNG.nextInt(5) < level) {
            // R196 EntityLivingBase.java:1229-1238：回收的是当前搭的箭种，不是固定原版箭
            ItemStack recovered = null;
            for (ItemStack stack : player.inventory.mainInventory) {
                if (name.icpm.feature.arrow.ICPMArrows.getType(stack.getItem()) != null) {
                    recovered = new ItemStack(stack.getItem());
                    break;
                }
            }
            player.inventory.addItemStackToInventory(
                    recovered == null ? new ItemStack(Items.ARROW) : recovered);
        }
    }

    /**
     * R196 {@code ItemBow.getTicksForMaxPull}（:51）：
     * {@code 20 - levelFractionOfInteger(quickness,10) = 20 - 2*level}
     * → 满拉所需 tick 减少 {@code 2*level}。经 ArrowLooseEvent.setCharge 抬升蓄力值，
     * 使同蓄力时间下更快达到满力（与 R196 实测一致：1.12.2 的
     * {@code ItemBow.onPlayerStoppedUsing} 在事件后重读 {@code i = event.getCharge()} 再算箭速）。
     */
    @SubscribeEvent
    public static void onQuickness(ArrowLooseEvent event) {
        EntityPlayer player = event.getEntityPlayer();
        if (player == null || isClient(player)) {
            return;
        }
        int level = EnchantmentHelper.getEnchantmentLevel(
                ICPMEnchantments.QUICKNESS, event.getBow());
        if (level <= 0) {
            return;
        }
        int charge = event.getCharge() + 2 * level;
        if (charge > 20) {
            charge = 20;
        }
        event.setCharge(charge);
    }

    /** 箭矢上记录的 true_flight 等级 NBT 键。 */
    private static final String TF_KEY = "icpm_true_flight";
    /** 箭矢上记录的 poison 等级 NBT 键。 */
    private static final String POISON_KEY = "icpm_poison";

    /**
     * R196 {@code EntityArrow.java:164}：
     * {@code wander} 随 effective_level（= {@code levelFractionOfInteger(true_flight,40)}，满级 40）减小 → 更准。
     * 1.12.2 在箭生成时按构造参数加了散布，本钩按 level/5 比例把箭速方向插值向瞄准方向靠拢，
     * 满级（5）即完全精准；并暂存 poison 等级供命中时结算。
     */
    @SubscribeEvent
    public static void onArrowSpawn(EntityJoinWorldEvent event) {
        Entity entity = event.getEntity();
        if (!(entity instanceof EntityArrow)) {
            return;
        }
        if (entity.getEntityWorld() != null && entity.getEntityWorld().isRemote) {
            return; // 仅逻辑服务端矫正，避免双端重复
        }
        EntityArrow arrow = (EntityArrow) entity;
        Entity shooter = arrow.shootingEntity;
        if (!(shooter instanceof EntityLivingBase)) {
            return;
        }
        EntityLivingBase slb = (EntityLivingBase) shooter;
        ItemStack bow = slb.getHeldItemMainhand();
        int tf = EnchantmentHelper.getEnchantmentLevel(ICPMEnchantments.TRUE_FLIGHT, bow);
        int poison = EnchantmentHelper.getEnchantmentLevel(ICPMEnchantments.POISON, bow);
        NBTTagCompound data = arrow.getEntityData();
        if (tf > 0) {
            data.setInteger(TF_KEY, tf);
            double speed = Math.sqrt(arrow.motionX * arrow.motionX
                    + arrow.motionY * arrow.motionY + arrow.motionZ * arrow.motionZ);
            if (speed > 1.0E-6D) {
                Vec3d look = slb.getLookVec();
                double f = (double) tf / MAX5; // 0..1
                arrow.motionX = arrow.motionX * (1.0D - f) + look.x * speed * f;
                arrow.motionY = arrow.motionY * (1.0D - f) + look.y * speed * f;
                arrow.motionZ = arrow.motionZ * (1.0D - f) + look.z * speed * f;
                arrow.velocityChanged = true;
            }
        }
        if (poison > 0) {
            data.setInteger(POISON_KEY, poison);
        }
    }

    /**
     * R196 {@code EntityArrow.java:427-428}：命中生物时
     * {@code rand < levelFraction(poison)}（= {@code level/5}）→
     * 上毒（时长 {@code 160 + levelFractionOfInteger(poison,240)} = {@code 160 + 48*level}，等级 0）。
     */
    @SubscribeEvent
    public static void onArrowImpact(ProjectileImpactEvent.Arrow event) {
        EntityArrow arrow = event.getArrow();
        if (arrow.getEntityWorld() != null && arrow.getEntityWorld().isRemote) {
            return;
        }
        int poison = arrow.getEntityData().getInteger(POISON_KEY);
        if (poison <= 0) {
            return;
        }
        RayTraceResult ray = event.getRayTraceResult();
        if (ray == null || !(ray.entityHit instanceof EntityLivingBase)) {
            return;
        }
        EntityLivingBase target = (EntityLivingBase) ray.entityHit;
        if (RNG.nextDouble() < (double) poison / MAX5) {
            target.addPotionEffect(new PotionEffect(MobEffects.POISON, 160 + 48 * poison, 0));
        }
    }

    // ====================================================================
    //  持续类：speed / regeneration / endurance / fishing_fortune（PlayerTickEvent）
    // ====================================================================

    /**
     * R196 持续效果汇总：
     * <ul>
     *   <li>{@code speed}（{@code PlayerCapabilities.java:63}）：
     *       {@code walkSpeed *= 1 + level*0.05} → 经 MOVEMENT_SPEED 的 MULTIPLY_BASE 修饰符落地；</li>
     *   <li>{@code regeneration}（{@code FoodStats.java:87}）：
     *       {@code heal_progress += base*(1+level*0.5)} → 由 {@code ICPMFoodStatsMixin} 在回血进度里乘算；</li>
     *   <li>{@code endurance}（{@code addHungerServerSide(x*getEnduranceModifier)}，
     *       {@code getEnduranceModifier = 1 - level*0.2}）→ 周期性回退少量饥饿值近似；</li>
     *   <li>{@code fishing_fortune}（{@code EntityFishHook.java:189-192}，{@code chance_in *= 0.9^level}）
     *       → 经 {@link EntityFishHook#setLureSpeed(int)} 缩短咬钩等待，效果等价。</li>
     * </ul>
     */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        EntityPlayer player = event.player;
        if (player == null || isClient(player)) {
            return;
        }
        applySpeed(player);
        applyFishingFortune(player);
    }

    /** speed：MOVEMENT_SPEED 的 MULTIPLY_BASE 修饰符（amount = level*0.05），增量更新避免叠加。 */
    private static void applySpeed(EntityPlayer player) {
        int level = EnchantmentHelper.getMaxEnchantmentLevel(ICPMEnchantments.SPEED, player);
        IAttributeInstance attr = player.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED);
        if (level <= 0) {
            if (attr.getModifier(SPEED_UUID) != null) {
                attr.removeModifier(SPEED_UUID);
            }
            LAST_SPEED_LEVEL.remove(player);
            return;
        }
        Integer last = LAST_SPEED_LEVEL.get(player);
        if (last == null || last != level) {
            if (attr.getModifier(SPEED_UUID) != null) {
                attr.removeModifier(SPEED_UUID);
            }
            attr.applyModifier(new AttributeModifier(
                    SPEED_UUID, "icpm:speed", (double) level * 0.05D, 1));
            LAST_SPEED_LEVEL.put(player, level);
        }
    }

    /**
     * regeneration：R196 {@code EnchantmentHelper.getRegenerationModifier}
     * （{@code EnchantmentHelper.java:344-346}）= {@code 1.0f + level * 0.5f}，
     * 直接乘在 {@code FoodStats} 的回血进度增量上（{@code FoodStats.java:87}）。
     *
     * <p>2026-11-04 修正：此前没有移植整段回血进度，只能退化成"每 100 tick 直接 heal 一次"的近似。
     * 现在 {@code ICPMFoodStatsMixin.tickHealing} 已经是 R196 的进度制，改为真正乘系数，删掉近似。
     */
    public static float regenerationHealModifier(EntityPlayer player) {
        int level = EnchantmentHelper.getMaxEnchantmentLevel(ICPMEnchantments.REGENERATION, player);
        return 1.0F + (float) level * 0.5F;
    }

    /**
     * endurance：R196 {@code EnchantmentHelper.getEnduranceModifier}
     * （{@code EnchantmentHelper.java:356-358}）= {@code 1.0f - level * 0.2f}，
     * 乘在攻击、放置方块、拉弓等动作饥饿上。
     *
     * <p>2026-11-04 修正：此前用「每 tick 退 0.005*level 饥饿」近似，是因为当时没有动作饥饿的拦截点。
     * 现在 {@code ICPMMovementHungerMixin} 已经接住了攻击/放置/移动三处，改为真正乘系数，删掉近似。
     */
    public static float enduranceHungerModifier(EntityPlayer player) {
        int level = EnchantmentHelper.getMaxEnchantmentLevel(ICPMEnchantments.ENDURANCE, player);
        return 1.0F - (float) level * 0.2F;
    }

    /** fishing_fortune：缩短咬钩等待（1.12.2 lure 直接减少等待 tick），效果等价于 R196 的更高咬钩率。 */
    private static void applyFishingFortune(EntityPlayer player) {
        EntityFishHook hook = player.fishEntity;
        if (hook == null) {
            return;
        }
        int level = EnchantmentHelper.getEnchantmentLevel(
                ICPMEnchantments.FISHING_FORTUNE, player.getHeldItemMainhand());
        if (level <= 0) {
            return;
        }
        hook.setLureSpeed(level);
    }
}
