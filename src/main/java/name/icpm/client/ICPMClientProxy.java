package name.icpm.client;

import name.icpm.CommonProxy;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * ICPM 客户端代理（@SidedProxy 的 clientSide）。仅在客户端被实例化，故可直接引用客户端专属类
 * （RenderSkeleton / ICPMClientLang），不会在专用服务器（headless）加载期触发 SideTransformer 拦截。
 */
@SideOnly(Side.CLIENT)
public class ICPMClientProxy extends CommonProxy {

    /**
     * 物品模型注册订阅者。{@code ModelRegistryEvent} 在 preInit 之后派发，
     * 故本方法由 {@code ICPM.preInit} 调用，不能挪到 init。
     */
    @Override
    @SideOnly(Side.CLIENT)
    public void registerClientModels() {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(ICPMItemModels.class);
        name.icpm.ICPM.LOGGER.info("[ICPM] 已订阅 ModelRegistryEvent（物品模型注册）");
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void init(FMLInitializationEvent event) {
        // 骨王渲染器：复用原版骷髅渲染，使 Boss 可见
        RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.underworld.EntityBoneLord.class,
                manager -> new net.minecraft.client.renderer.entity.RenderSkeleton(manager));
        RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.underworld.EntityAncientBoneLord.class,
                manager -> new net.minecraft.client.renderer.entity.RenderSkeleton(manager));
        RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.underworld.EntityLongdead.class,
                manager -> new net.minecraft.client.renderer.entity.RenderSkeleton(manager));
        // R196 RenderManager.java:249 守卫同样用 RenderSkeleton
        RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.underworld.EntityLongdeadGuardian.class,
                manager -> new net.minecraft.client.renderer.entity.RenderSkeleton(manager));
        // 地表 MITE 怪物渲染器：亡魂复用原版僵尸渲染；蜘蛛族复用原版蜘蛛渲染；吐丝弹射物不可见
        RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.mob.EntityRevenant.class,
                manager -> new net.minecraft.client.renderer.entity.RenderZombie(manager));
        RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.mob.spider.EntityWoodSpider.class,
                manager -> new net.minecraft.client.renderer.entity.RenderSpider(manager));
        RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.mob.spider.EntityPhaseSpider.class,
                manager -> new net.minecraft.client.renderer.entity.RenderSpider(manager));
        RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.mob.spider.EntityBlackWidowSpider.class,
                manager -> new net.minecraft.client.renderer.entity.RenderSpider(manager));
        RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.mob.spider.EntityDemonSpider.class,
                manager -> new net.minecraft.client.renderer.entity.RenderSpider(manager));
        RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.mob.EntityWeb.class,
                manager -> new name.icpm.client.EntityWebRender(manager));
        // 亡灵系三兄弟：R196 RenderGhoul/RenderWight/RenderShadow 都用 ModelInvisibleStalker，阴影 0.5
        registerUndeadRenderer(name.icpm.feature.mob.undead.EntityGhoul.class, "ghoul");
        registerUndeadRenderer(name.icpm.feature.mob.undead.EntityWight.class, "wight");
        registerUndeadRenderer(name.icpm.feature.mob.undead.EntityShadow.class, "shadow");
        // 第二批 MITE 生物：狼系 / 地狱爬行者 / 蠹虫变体（R196 RenderManager 注册表的等价接线）
        RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.mob.beast.EntityHellhound.class,
                manager -> new name.icpm.client.render.RenderICPMWolf(manager));
        RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.mob.beast.EntityDireWolf.class,
                manager -> new name.icpm.client.render.RenderICPMWolf(manager));
        RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.mob.creeper.EntityInfernalCreeper.class,
                manager -> new name.icpm.client.render.RenderICPMCreeper(manager));
        RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.mob.silverfish.EntityHoarySilverfish.class,
                manager -> new name.icpm.client.render.RenderICPSilverfish(manager));
        RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.mob.silverfish.EntityCopperspine.class,
                manager -> new name.icpm.client.render.RenderICPSilverfish(manager));
        RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.mob.silverfish.EntityNetherspawn.class,
                manager -> new name.icpm.client.render.RenderICPSilverfish(manager));
        // 第三批：蝙蝠系
        RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.mob.bat.EntityVampireBat.class,
                manager -> new name.icpm.client.render.RenderICPMBat(manager));
        RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.mob.bat.EntityNightwing.class,
                manager -> new name.icpm.client.render.RenderICPMBat(manager));
        RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.mob.bat.EntityGiantVampireBat.class,
                manager -> new name.icpm.client.render.RenderICPMBat(manager));
        // R196 胶质体系（EntityCubic）：立方体模型与原版 ModelSlime 形状一致，直接复用
        registerCubicRenderer(name.icpm.feature.cubic.EntityMiteSlime.class,
                new net.minecraft.client.model.ModelSlime(16), "slime");        registerCubicRenderer(name.icpm.feature.cubic.EntityJelly.class,
                new net.minecraft.client.model.ModelSlime(16), "jelly");
        registerCubicRenderer(name.icpm.feature.cubic.EntityBlob.class,
                new net.minecraft.client.model.ModelSlime(16), "blob");
        registerCubicRenderer(name.icpm.feature.cubic.EntityOoze.class,
                new net.minecraft.client.model.ModelSlime(16), "ooze");
        registerCubicRenderer(name.icpm.feature.cubic.EntityPudding.class,
                new net.minecraft.client.model.ModelSlime(16), "pudding");
        registerCubicRenderer(name.icpm.feature.cubic.EntityMiteMagmaCube.class,
                new net.minecraft.client.model.ModelMagmaCube(), "magma");
        // R196 RenderManager.java:280 RenderSnowball：砖 / 下界砖按种类、胶质球按五色子型取图标
        RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.throwable.EntityBrick.class,
                manager -> new name.icpm.client.render.RenderICPMThrowable<>(
                        manager, name.icpm.feature.throwable.ICPMThrowables.BRICK,
                        entity -> new net.minecraft.item.ItemStack(entity.getModelItem())));
        RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.throwable.EntityGelatinousSphere.class,
                manager -> new name.icpm.client.render.RenderICPMThrowable<>(
                        manager, name.icpm.feature.throwable.ICPMThrowables.GELATINOUS_SPHERE,
                        entity -> new net.minecraft.item.ItemStack(entity.getModelItem(),
                                1, entity.getModelSubtype())));
        // 第五批：R196 土元素体系（RenderEarthElemental：ModelInvisibleStalker + 10 张按类型切换的贴图 + 发光层）
        net.minecraftforge.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.mob.elemental.EntityEarthElemental.class,
                name.icpm.client.render.RenderICPMEarthElemental::new);
        net.minecraftforge.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.mob.elemental.EntityClayGolem.class,
                name.icpm.client.render.RenderICPMEarthElemental::new);
        net.minecraftforge.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                name.icpm.feature.mob.elemental.EntityFireElemental.class,
                name.icpm.client.render.RenderICPMFireElemental::new);
        name.icpm.net.ICPMNetwork.registerClientPackets();
        // 营养 HUD：营养不良 / 糖尿病两个框（R196 InventoryEffectRenderer 的效果栏）
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(name.icpm.client.ICPMFoodHud.class);
        // R196 护甲 / 血量 / 饱食度 / 坐骑血 / 空气条整体覆盖（GuiIngame.func_110327_a）
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(name.icpm.client.ICPMR196Hud.class);
        // vision_dimming 屏幕变暗层（R196 GuiIngame.renderVisionDim）
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(name.icpm.client.ICPMVisionDimHud.class);
        name.icpm.feature.lang.ICPMClientLang.inject();
        name.icpm.ICPM.LOGGER.info("[ICPM] 已注册骨王/亡灵系渲染器（复用原版骷髅渲染）+ 注入 icpm 自带语言文件"
                + " + 注册 R196 状态条 HUD 覆盖 / 营养 HUD / 视野变暗层");
    }

    /**
     * R196 胶质体渲染器：模型沿用原版（形状与 R196 {@code ModelGelatinousCube} 一致）。
     *
     * @param textureName {@code slime}/{@code magma} 走原版贴图；其余走 {@code icpm:textures/entity/slime/<name>.png}
     */
    @SideOnly(Side.CLIENT)
    private static <T extends name.icpm.feature.cubic.EntityCubic> void registerCubicRenderer(
            Class<T> clazz, net.minecraft.client.model.ModelBase model, String textureName) {
        net.minecraft.util.ResourceLocation texture;
        if ("slime".equals(textureName)) {
            texture = new net.minecraft.util.ResourceLocation("textures/entity/slime/slime.png");
        } else if ("magma".equals(textureName)) {
            texture = new net.minecraft.util.ResourceLocation("textures/entity/magmacube.png");
        } else {
            texture = new net.minecraft.util.ResourceLocation("icpm",
                    "textures/entity/slime/" + textureName + ".png");
        }
        RenderingRegistry.registerEntityRenderingHandler(clazz,
                manager -> new name.icpm.client.render.RenderICPMCubic(manager, model, 0.25F, texture));
    }

    /**
     * 亡灵系渲染器：模型 {@code ModelInvisibleStalker}（64×32 biped，手臂前伸），
     * 贴图取 MITE 1.6.4 资源包原图（未做任何重采样/转换）。
     */
    @SideOnly(Side.CLIENT)
    private static <T extends net.minecraft.entity.EntityLiving> void registerUndeadRenderer(
            Class<T> clazz, String textureName) {
        RenderingRegistry.registerEntityRenderingHandler(clazz,
                manager -> new name.icpm.client.render.RenderICPMBiped<T>(manager,
                        new name.icpm.client.model.ModelInvisibleStalker(), 0.5F,
                        new net.minecraft.util.ResourceLocation("icpm",
                                "textures/entity/undead/" + textureName + ".png")));
    }
}
