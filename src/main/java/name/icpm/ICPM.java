package name.icpm;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.init.Biomes;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * ICPM —— MITE/R196 机制移植到 Minecraft 1.12.2（Forge）。
 *
 * 与 1.20.1 端同源的第三棵树。与另两端的关键差异：
 *  - Java 8 目标（1.12.2 运行期即 Java 8）；
 *  - 无原生 mixin：所有对原版类的注入由 MixinBooter 提供的 mixin 实现
 *    （见 name.icpm.mixin 包，配置见 src/main/resources/mixins.icpm.json）；
 *  - 无 DataComponents：物品实例属性（NBT/自定义字段）一律走 NBT。
 *
 * 本类是模组入口（@Mod 容器），只负责注册与生命周期；机制逻辑放各功能包。
 * 客户端专属初始化（骨王渲染器、语言注入）通过 @SidedProxy 隔离到 ICPMClientProxy，
 * 避免专用服务器加载期引用客户端类被 SideTransformer 拦截而崩服。
 */
@Mod(modid = ICPM.MOD_ID, name = ICPM.MOD_NAME, version = ICPM.VERSION, acceptedMinecraftVersions = "[1.12.2]")
public class ICPM {

    public static final String MOD_ID = "icpm";
    public static final String MOD_NAME = "ICPM (I can't play MITE)";
    public static final String VERSION = "1.0.0";

    public static final Logger LOGGER = LogManager.getLogger("ICPM");

    /** ICPM 创造模式分页（MITE 物品归拢到这里，不再散落原版分页）。 */
    public static final CreativeTabs CREATIVE_TAB = new CreativeTabs("icpm") {
        @Override
        public ItemStack createIcon() {
            return new ItemStack(name.icpm.feature.items.ICPMItems.GLASS_SHARD);
        }
    };

    @Mod.Instance(MOD_ID)
    public static ICPM instance;

    /** @SidedProxy：服务端注入 CommonProxy（空实现），客户端注入 ICPMClientProxy（渲染/本地化）。 */
    @SidedProxy(clientSide = "name.icpm.client.ICPMClientProxy", serverSide = "name.icpm.CommonProxy")
    public static CommonProxy proxy;

    public ICPM() {
        LOGGER.info("[ICPM] 1.12.2 移植端启动，版本 {}", VERSION);

        // 事件订阅（1.12.2 的 @Mod.EventBusSubscriber 在 Kotlin/嵌套对象下不保证被扫描到，故显式注册）
        // 游戏事件（TickEvent 等）走 MinecraftForge 总线
        MinecraftForge.EVENT_BUS.register(new name.icpm.feature.difficulty.ICPMDifficultyHandler());
        MinecraftForge.EVENT_BUS.register(new name.icpm.feature.fuel.ICPMFuelHandler());
        MinecraftForge.EVENT_BUS.register(new name.icpm.feature.glass.ICPMGlassShardHandler());
        // 草类/枯灌木掉落（R196：高草 20% 小麦种子、枯灌木 5% 木棍）
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.drops.ICPMGrassDropHandler.class);
        // 物品注册：本类的静态 @SubscribeEvent 订阅 RegistryEvent.Register<Item>
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.items.ICPMItems.class);
        // 附魔注册：RegistryEvent.Register<Enchantment>（R196 穿刺附魔 icpm:piercing）
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.enchantment.ICPMEnchantments.class);
        // 自定义附魔效果落地（R196 15 个附魔的玩法钩子，全事件驱动）
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.enchantment.ICPMEnchantmentEffects.class);
        // 方块注册：RegistryEvent.Register<Block>（枯死作物 icpm:dead_crop，作物病害子系统）
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.farming.ICPMBlocks.class);
        // 铜模块注册（1.12.2 自建铜内容，贴图取自 MITE 1.6.4 原版材质包）
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.copper.ICPMCopperBlocks.class);
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.copper.ICPMCopperItems.class);
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.copper.ICPMCopperTools.class);
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.copper.ICPMCopperArmor.class);
        // R196 投掷物：砖 / 下界砖 / 五色黏液球（ItemBrick + ItemGelatinousSphere）及其配方
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.throwable.ICPMThrowables.class);
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.throwable.ICPMThrowableRecipes.class);
        // R196 十种箭材质 + 伤害体系 + 秘银弓与箭/弓配方
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.arrow.ICPMArrows.class);
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.arrow.ICPMArrowRecipes.class);
        // 燧石系注册（R196 最早工具层级：燧石岩/片/工具/箭/钓竿 + 砾石掉落改写）
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.flint.ICPMFlintItems.class);
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.flint.ICPMFlintDropHandler.class);
        // 进阶金属注册（银/古金属/秘银/艾德曼：工具/护甲/存储块，R196 数值集中注入）
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.metals.ICPMAdvancedMetals.class);
        // 锁甲体系（R196：7 种金属 × [锁链 + 四件套]，铜已由 feature/copper 实现）
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.metals.ICPMChainGear.class);
        // 亡灵系生物音效（R196 imported.mob.{ghoul,wight,shadow}.* → icpm:mob.*）
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.mob.undead.ICPMUndeadSounds.class);
        // 新增生物：地狱犬音效 + 爬行者膨胀 AI 替换 / 打火石点狼
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.mob.ICPMMobSounds.class);
        MinecraftForge.EVENT_BUS.register(new name.icpm.feature.mob.ICPMMobEvents());
        // R196 营养体系（satiation/nutrition/蛋白质/植化素/胰岛素抵抗）的登录初始化与客户端同步
        MinecraftForge.EVENT_BUS.register(new name.icpm.feature.food.ICPMFoodEvents());
        // 床规则（R196 入睡六道门 + 睡梦中被打断 + 白天可睡）
        MinecraftForge.EVENT_BUS.register(new name.icpm.feature.sleep.ICPMSleepHandler());

        MinecraftForge.EVENT_BUS.register(new name.icpm.feature.livestock.ICPMLivestockEvents());
        // R196 EntityAnimalWatcher 挖方块 AI（土元素 / 食尸鬼 / 僵尸）
        MinecraftForge.EVENT_BUS.register(new name.icpm.feature.watcher.ICPMWatcherEvents());
        // MITE 独有食物物品（奶酪/面团/巧克力/水果/十几种碗类）+ 食物合成链 + 空碗取水
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.food.ICPMFoodItems.class);
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.food.ICPMFoodRecipes.class);
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.food.ICPMBowlInteraction.class);
        // 废弃原版木/石工具合成表（MITE 科技树：燧石→铜→金属）
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.ICPMVanillaRecipeRemover.class);
        // 地下世界模块注册（R196 维度 -2 "Underworld"，1.12.2 从零构建）
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.underworld.ICPMMiteOreBlocks.class);
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.underworld.ICPMBiomeUnderworld.class);
        // 地下世界传送门（主世界↔地下世界，打火石点燃 + 触碰传送 + 自动配对门）
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.underworld.ICPMUnderworldPortal.class);
        MinecraftForge.EVENT_BUS.register(name.icpm.feature.underworld.ICPMUnderworldPortalHandler.class);
        // 双总线注册：1.12.2 的 TickEvent 走 MinecraftForge 总线；部分版本也从 FML 总线派发
        net.minecraftforge.fml.common.FMLCommonHandler.instance().bus()
                .register(new name.icpm.feature.difficulty.ICPMDifficultyHandler());
        // 自检存活探针（第 200 tick 输出一次生成器调度计数，证明 HEAD 注入被原版真实调用）
        MinecraftForge.EVENT_BUS.register(name.icpm.selfcheck.ICPMSelfTest.class);
    }

    /**
     * 服务端启动中：注册 {@code /icpm_selftest} 自检命令。
     * 注意：1.12.2 的 FML 生命周期事件（FMLServerStartingEvent 等）不是新 Event 子类，
     * 无法通过 @SubscribeEvent 注册，必须用 @Mod.EventHandler 方法（FML 反射调用）。
     */
    @net.minecraftforge.fml.common.Mod.EventHandler
    public void serverStarting(net.minecraftforge.fml.common.event.FMLServerStartingEvent event) {
        event.registerServerCommand(new name.icpm.selfcheck.ICPMSelfTestCommand());
    }

    /** 服务端启动完成：自动跑一遍 mixin 注入自检，结果进日志与控制台。 */
    @net.minecraftforge.fml.common.Mod.EventHandler
    public void serverStarted(net.minecraftforge.fml.common.event.FMLServerStartedEvent event) {
        net.minecraft.server.MinecraftServer srv =
                net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance();
        name.icpm.feature.food.ICPMFoodValues.validate();
        name.icpm.selfcheck.ICPMSelfTest.run(srv, srv, true);
    }

    /**
     * 注册自定义合成配方工厂（icpm:shield_attach 装盾配方）。
     * 必须在数据包/配方加载前注册（CraftingHelper 的工厂表在 FMLPreInitialization 期间可用）。
     */
    @net.minecraftforge.fml.common.Mod.EventHandler
    public void preInit(net.minecraftforge.fml.common.event.FMLPreInitializationEvent event) {
        // 网络包：vision_dimming 的 S→C 增量与 C→S 上报（R196 Packet8UpdateHealth /
        // Packet85SimpleSignal）。两个 handler 都不引用客户端类，故两端统一在 preInit 注册，
        // 保证发包时两端都有 discriminator。
        name.icpm.net.ICPMNetwork.registerCommonPackets();
        LOGGER.info("[ICPM] 已注册 vision_dimming 同步包 (id=1/2)");
        // 物品模型注册订阅者必须赶在 ModelRegistryEvent 之前（preInit 之后即派发），
        // 客户端代理里挂到总线上，服务端为空实现。
        proxy.registerClientModels();
        net.minecraftforge.common.crafting.CraftingHelper.register(
                new net.minecraft.util.ResourceLocation(MOD_ID, "shield_attach"),
                new name.icpm.feature.shield.ShieldAttachRecipe.Serializer());
        LOGGER.info("[ICPM] 已注册装盾配方工厂 icpm:shield_attach");
        // 铜矿石世界生成（R196 1.6.4 原值：主世界 copper/silver/mithril）
        net.minecraftforge.fml.common.registry.GameRegistry.registerWorldGenerator(
                new name.icpm.feature.copper.ICPMCopperOreGenerator(), 0);
        LOGGER.info("[ICPM] 已注册主世界 MITE 矿石世界生成器");
        // 地下世界维度注册（R196 维度 -2 "Underworld"）
        name.icpm.feature.underworld.ICPMUnderworldDimension.register();
        LOGGER.info("[ICPM] 已注册地下世界维度 (id=-2)");
        // 地下世界怪物实体注册（R196 EntityBoneLord / EntityAncientBoneLord）
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "bone_lord"),
                name.icpm.feature.underworld.EntityBoneLord.class, "bone_lord", 0, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "ancient_bone_lord"),
                name.icpm.feature.underworld.EntityAncientBoneLord.class, "ancient_bone_lord", 1, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "longdead"),
                name.icpm.feature.underworld.EntityLongdead.class, "longdead", 2, this, 64, 1, true);
        LOGGER.info("[ICPM] 已注册地下世界怪物实体 bone_lord / ancient_bone_lord / longdead");
        // 地表 MITE 怪物（R196 BiomeGenBase 全局加入）：亡魂 + 蜘蛛族 + 吐丝弹射物
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "revenant"),
                name.icpm.feature.mob.EntityRevenant.class, "revenant", 3, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "web"),
                name.icpm.feature.mob.EntityWeb.class, "web", 4, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "wood_spider"),
                name.icpm.feature.mob.spider.EntityWoodSpider.class, "wood_spider", 5, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "phase_spider"),
                name.icpm.feature.mob.spider.EntityPhaseSpider.class, "phase_spider", 6, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "black_widow_spider"),
                name.icpm.feature.mob.spider.EntityBlackWidowSpider.class, "black_widow_spider", 7, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "demon_spider"),
                name.icpm.feature.mob.spider.EntityDemonSpider.class, "demon_spider", 8, this, 64, 1, true);
        // 亡灵系（R196 EntityGhoul / EntityWight / EntityShadow）
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "ghoul"),
                name.icpm.feature.mob.undead.EntityGhoul.class, "ghoul", 9, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "wight"),
                name.icpm.feature.mob.undead.EntityWight.class, "wight", 10, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "shadow"),
                name.icpm.feature.mob.undead.EntityShadow.class, "shadow", 11, this, 64, 1, true);
        LOGGER.info("[ICPM] 已注册地表怪物实体 revenant / wood_spider / phase_spider / black_widow_spider / demon_spider / web / ghoul / wight / shadow");
        // R196 EntityList.java:296-320 新增生物（第二批：狼系 / 地狱爬行者 / 蠹虫变体）
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "hellhound"),
                name.icpm.feature.mob.beast.EntityHellhound.class, "hellhound", 12, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "dire_wolf"),
                name.icpm.feature.mob.beast.EntityDireWolf.class, "dire_wolf", 13, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "infernal_creeper"),
                name.icpm.feature.mob.creeper.EntityInfernalCreeper.class, "infernal_creeper", 14, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "hoary_silverfish"),
                name.icpm.feature.mob.silverfish.EntityHoarySilverfish.class, "hoary_silverfish", 15, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "copperspine"),
                name.icpm.feature.mob.silverfish.EntityCopperspine.class, "copperspine", 16, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "netherspawn"),
                name.icpm.feature.mob.silverfish.EntityNetherspawn.class, "netherspawn", 17, this, 64, 1, true);
        LOGGER.info("[ICPM] 已注册第二批生物 hellhound / dire_wolf / infernal_creeper / hoary_silverfish / copperspine / netherspawn");
        // 第三批：蝙蝠系（R196 BiomeGenBase.java:154-155 洞穴表 / SpawnerAnimals.java:108-110 巨蝠替换）
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "vampire_bat"),
                name.icpm.feature.mob.bat.EntityVampireBat.class, "vampire_bat", 18, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "nightwing"),
                name.icpm.feature.mob.bat.EntityNightwing.class, "nightwing", 19, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "giant_vampire_bat"),
                name.icpm.feature.mob.bat.EntityGiantVampireBat.class, "giant_vampire_bat", 20, this, 64, 1, true);
        LOGGER.info("[ICPM] 已注册第三批生物 vampire_bat / nightwing / giant_vampire_bat");
        // 第四批：R196 胶质体系（EntityCubic → EntityGelatinousCube → 具体种类）
        // 绿史莱姆与岩浆怪不单独注册生成表，改由生成期类替换接管（保持原版权重 100 不动）
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "slime"),
                name.icpm.feature.cubic.EntityMiteSlime.class, "slime", 21, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "jelly"),
                name.icpm.feature.cubic.EntityJelly.class, "jelly", 22, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "blob"),
                name.icpm.feature.cubic.EntityBlob.class, "blob", 23, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "ooze"),
                name.icpm.feature.cubic.EntityOoze.class, "ooze", 24, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "pudding"),
                name.icpm.feature.cubic.EntityPudding.class, "pudding", 25, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "magma_cube"),
                name.icpm.feature.cubic.EntityMiteMagmaCube.class, "magma_cube", 26, this, 64, 1, true);
        LOGGER.info("[ICPM] 已注册第四批生物 slime / jelly / blob / ooze / pudding / magma_cube");
        // 第五批：R196 土元素体系（EntityEarthElemental → EntityClayGolem）
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "earth_elemental"),
                name.icpm.feature.mob.elemental.EntityEarthElemental.class, "earth_elemental", 27, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "clay_golem"),
                name.icpm.feature.mob.elemental.EntityClayGolem.class, "clay_golem", 28, this, 64, 1, true);
        LOGGER.info("[ICPM] 已注册第五批生物 earth_elemental / clay_golem");
        // 第六批：R196 火元素（无生成表，唯一入口是流动岩浆 tick，见 ICPMLavaSpawnMixin）
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "fire_elemental"),
                name.icpm.feature.mob.elemental.EntityFireElemental.class, "fire_elemental", 29, this, 64, 1, true);
        LOGGER.info("[ICPM] 已注册第六批生物 fire_elemental");
        // 第八批：R196 SpawnerAnimals.java:112-113 的长死者守卫（1/6 生成替换，不单独加生成表）
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "longdead_guardian"),
                name.icpm.feature.underworld.EntityLongdeadGuardian.class, "longdead_guardian", 30, this, 64, 1, true);
        LOGGER.info("[ICPM] 已注册第八批生物 longdead_guardian");
        // 第九批：R196 投掷物（EntityBrick / EntityGelatinousSphere）
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "brick"),
                name.icpm.feature.throwable.EntityBrick.class, "brick", 31, this, 64, 1, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "gelatinous_sphere"),
                name.icpm.feature.throwable.EntityGelatinousSphere.class, "gelatinous_sphere", 32, this, 64, 1, true);
        LOGGER.info("[ICPM] 已注册第九批投掷物 brick / gelatinous_sphere");
        // 第十批：R196 箭矢伤害体系承载实体
        EntityRegistry.registerModEntity(new ResourceLocation(MOD_ID, "mite_arrow"),
                name.icpm.feature.arrow.EntityMITEArrow.class, "mite_arrow", 33, this, 64, 10, true);
        // 全局地表生成（R196 权重；黑寡妇仅丛林，对应 BiomeGenJungle）
        EntityRegistry.addSpawn(name.icpm.feature.mob.EntityRevenant.class, 10, 1, 1, EnumCreatureType.MONSTER);
        EntityRegistry.addSpawn(name.icpm.feature.mob.spider.EntityWoodSpider.class, 20, 1, 1, EnumCreatureType.MONSTER);
        EntityRegistry.addSpawn(name.icpm.feature.mob.spider.EntityPhaseSpider.class, 5, 1, 4, EnumCreatureType.MONSTER);
        EntityRegistry.addSpawn(name.icpm.feature.mob.spider.EntityDemonSpider.class, 10, 1, 1, EnumCreatureType.MONSTER);
        EntityRegistry.addSpawn(name.icpm.feature.mob.spider.EntityBlackWidowSpider.class, 10, 1, 1, EnumCreatureType.MONSTER, Biomes.JUNGLE);
        // R196 BiomeGenBase.java:156-162：Ghoul / Wight / Shadow 均以权重 10、1~1 只加入全局怪物表
        EntityRegistry.addSpawn(name.icpm.feature.mob.undead.EntityGhoul.class, 10, 1, 1, EnumCreatureType.MONSTER);
        EntityRegistry.addSpawn(name.icpm.feature.mob.undead.EntityWight.class, 10, 1, 1, EnumCreatureType.MONSTER);
        EntityRegistry.addSpawn(name.icpm.feature.mob.undead.EntityShadow.class, 10, 1, 1, EnumCreatureType.MONSTER);
        // R196 BiomeGenBase.java:160：地狱犬全局怪物表 10 / 1~2
        EntityRegistry.addSpawn(name.icpm.feature.mob.beast.EntityHellhound.class, 10, 1, 2, EnumCreatureType.MONSTER);
        // R196 BiomeGenSnow.java:20（1/1~3）与 BiomeGenTaiga.java:20（5/1~3）：恐走按群系走生物表
        EntityRegistry.addSpawn(name.icpm.feature.mob.beast.EntityDireWolf.class, 1, 1, 3,
                EnumCreatureType.CREATURE, Biomes.ICE_PLAINS, Biomes.ICE_MOUNTAINS,
                Biomes.MUTATED_ICE_FLATS, Biomes.FROZEN_RIVER, Biomes.COLD_BEACH);
        EntityRegistry.addSpawn(name.icpm.feature.mob.beast.EntityDireWolf.class, 5, 1, 3,
                EnumCreatureType.CREATURE, Biomes.TAIGA, Biomes.TAIGA_HILLS, Biomes.COLD_TAIGA,
                Biomes.COLD_TAIGA_HILLS, Biomes.REDWOOD_TAIGA, Biomes.REDWOOD_TAIGA_HILLS,
                Biomes.MUTATED_TAIGA, Biomes.MUTATED_TAIGA_COLD, Biomes.MUTATED_REDWOOD_TAIGA,
                Biomes.MUTATED_REDWOOD_TAIGA_HILLS);
        // R196 BiomeGenBase.java:154-155：吸血蝙蝠 20 / 8~8、夜翼 4 / 1~4 加入洞穴生物表。
        // 平台取舍：1.12.2 的 EnumCreatureType 没有 CAVE_CREATURE，本端以 AMBIENT 承载
        // （原版蝙蝠即走 AMBIENT），R196 的洞穴专属调度按平台缺表达手段记录。
        EntityRegistry.addSpawn(name.icpm.feature.mob.bat.EntityVampireBat.class, 20, 8, 8, EnumCreatureType.AMBIENT);
        EntityRegistry.addSpawn(name.icpm.feature.mob.bat.EntityNightwing.class, 4, 1, 4, EnumCreatureType.AMBIENT);
        // R196 BiomeGenBase.java:165-169：果冻 30 / 红团块 30 / 灰软泥 20 / 黑布丁 30，均 1~4 只
        EntityRegistry.addSpawn(name.icpm.feature.cubic.EntityJelly.class, 30, 1, 4, EnumCreatureType.MONSTER);
        EntityRegistry.addSpawn(name.icpm.feature.cubic.EntityBlob.class, 30, 1, 4, EnumCreatureType.MONSTER);
        EntityRegistry.addSpawn(name.icpm.feature.cubic.EntityOoze.class, 20, 1, 4, EnumCreatureType.MONSTER);
        EntityRegistry.addSpawn(name.icpm.feature.cubic.EntityPudding.class, 30, 1, 4, EnumCreatureType.MONSTER);
        // R196 BiomeGenBase.java:168-169：土元素 10 / 1~1、黏土元素 50 / 1~1，全局怪物表。
        // 两者的「脚下必须是石头/黑曜石/下界岩/末地石（黏土元素：黏土块）」由各自 getCanSpawnHere 过滤。
        EntityRegistry.addSpawn(name.icpm.feature.mob.elemental.EntityEarthElemental.class, 10, 1, 1, EnumCreatureType.MONSTER);
        EntityRegistry.addSpawn(name.icpm.feature.mob.elemental.EntityClayGolem.class, 50, 1, 1, EnumCreatureType.MONSTER);
        LOGGER.info("[ICPM] 已加入地表怪物全局生成（蜘蛛族/亡魂/食尸鬼/尸妖/暗影/地狱犬；恐狼限雪原与针叶林；蝙蝠系走 AMBIENT）");
        // 地基机制②：挖掘等级限制——套用 R196 各材质/逐块 min_harvest_level（见 ICPMMiningLevels）
        name.icpm.feature.mining.ICPMMiningLevels.applyMiteHarvestLevels();
        LOGGER.info("[ICPM] 已套用 R196 挖掘等级限制");
    }

    /**
     * 初始化阶段：客户端专属逻辑（骨王渲染器、语言注入）已隔离到 ICPMClientProxy，
     * 通过 @SidedProxy 在客户端自动执行；服务端此处仅走公共代理（空实现），不会加载客户端类。
     */
    @net.minecraftforge.fml.common.Mod.EventHandler
    public void init(net.minecraftforge.fml.common.event.FMLInitializationEvent event) {
        LOGGER.info("[ICPM] 网络通道 icpm 已建立（营养账本同步；客户端包处理器在客户端代理注册）");
        proxy.init(event);
    }
}
