package name.icpm.entity

import net.minecraft.core.BlockPos
import net.minecraft.util.RandomSource
import net.minecraft.world.Difficulty
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.MobCategory
import net.minecraft.world.entity.MobSpawnType
import net.minecraft.world.entity.SpawnPlacements
import net.minecraft.world.entity.monster.Monster
import net.minecraft.world.level.ServerLevelAccessor
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraftforge.event.entity.EntityAttributeCreationEvent
import net.minecraftforge.eventbus.api.SubscribeEvent
import net.minecraftforge.registries.DeferredRegister
import net.minecraftforge.registries.ForgeRegistries
import net.minecraftforge.registries.RegistryObject
import name.icpm.ICPM
import name.icpm.entity.monster.BlobEntity
import name.icpm.entity.monster.GelatinousCubeEntity
import name.icpm.entity.monster.JellyEntity
import name.icpm.entity.monster.OozeEntity
import name.icpm.entity.monster.PuddingEntity
import name.icpm.entity.projectile.BrickEntity
import name.icpm.entity.projectile.GelatinousSphereEntity
import name.icpm.entity.projectile.ICPMArrowEntity
import name.icpm.entity.projectile.ICPMWebEntity
import name.icpm.entity.monster.AncientBoneLordEntity
import name.icpm.entity.monster.AnnihilationSkeletonEntity
import name.icpm.entity.monster.BoneLordEntity
import name.icpm.entity.monster.ClayGolemEntity
import name.icpm.entity.monster.DireWolfEntity
import name.icpm.entity.monster.EarthElementalEntity
import name.icpm.entity.monster.FireElementalEntity
import name.icpm.entity.monster.GhoulEntity
import name.icpm.entity.monster.GiantZombieEntity
import name.icpm.entity.monster.HellhoundEntity
import name.icpm.entity.monster.HoarySilverfishEntity
import name.icpm.entity.monster.InfernalCreeperEntity
import name.icpm.entity.monster.InvisibleStalkerEntity
import name.icpm.entity.monster.ICPMSkeletonVariant
import name.icpm.entity.monster.LongdeadEntity
import name.icpm.entity.monster.LongdeadGuardianEntity
import name.icpm.entity.monster.MinerZombieEntity
import name.icpm.entity.monster.NightwingEntity
import name.icpm.entity.monster.RevenantEntity
import name.icpm.entity.monster.ShadowEntity
import name.icpm.entity.monster.VampireBatEntity
import name.icpm.entity.monster.WightEntity

/**
 * ICPM · Forge 1.20.1 实体类型注册（DeferredRegister）。
 *
 * 本批次：凝胶立方族（jelly/blob/ooze/pudding）+ 4 个抛射物（gelatinous_sphere / brick / icpm_arrow / web）。
 * 其余怪物（骷髅/蜘蛛变种、土元素、地狱犬、火元素等）将在后续批次移植。
 *
 * 与原版差异：
 *  - 用 DeferredRegister + EntityAttributeCreationEvent + SpawnPlacements（FMLCommonSetupEvent.enqueueWork）。
 *  - 自然群系生成暂未接入（Forge 1.20.1 已移除 BiomeLoadingEvent，需走 BiomeModifier），
 *    留 TODO；生成蛋仍可用（SpawnPlacements 已注册）。
 */
object ICPMEntities {

    val ENTITIES: DeferredRegister<EntityType<*>> =
        DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ICPM.MOD_ID)

    // ==================== 凝胶立方族 ====================
    val JELLY: RegistryObject<EntityType<JellyEntity>> = ENTITIES.register("jelly") {
        EntityType.Builder.of({ t, l -> JellyEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.5f, 0.5f).clientTrackingRange(10).build("jelly")
    }
    val BLOB: RegistryObject<EntityType<BlobEntity>> = ENTITIES.register("blob") {
        EntityType.Builder.of({ t, l -> BlobEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.5f, 0.5f).clientTrackingRange(10).build("blob")
    }
    val OOZE: RegistryObject<EntityType<OozeEntity>> = ENTITIES.register("ooze") {
        EntityType.Builder.of({ t, l -> OozeEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.5f, 0.5f).clientTrackingRange(10).build("ooze")
    }
    val PUDDING: RegistryObject<EntityType<PuddingEntity>> = ENTITIES.register("pudding") {
        EntityType.Builder.of({ t, l -> PuddingEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.5f, 0.5f).clientTrackingRange(10).build("pudding")
    }

    // ==================== 抛射物 ====================
    val GELATINOUS_SPHERE: RegistryObject<EntityType<GelatinousSphereEntity>> = ENTITIES.register("gelatinous_sphere") {
        EntityType.Builder.of({ t, l -> GelatinousSphereEntity(t, l) }, MobCategory.MISC)
            .sized(0.25f, 0.25f).clientTrackingRange(4).updateInterval(10).build("gelatinous_sphere")
    }
    val BRICK: RegistryObject<EntityType<BrickEntity>> = ENTITIES.register("brick") {
        EntityType.Builder.of({ t, l -> BrickEntity(t, l) }, MobCategory.MISC)
            .sized(0.25f, 0.25f).clientTrackingRange(4).updateInterval(10).build("brick")
    }
    val ICPM_ARROW: RegistryObject<EntityType<ICPMArrowEntity>> = ENTITIES.register("icpm_arrow") {
        EntityType.Builder.of({ t, l -> ICPMArrowEntity(t, l) }, MobCategory.MISC)
            .sized(0.5f, 0.5f).clientTrackingRange(4).updateInterval(20).build("icpm_arrow")
    }
    val WEB: RegistryObject<EntityType<ICPMWebEntity>> = ENTITIES.register("web") {
        EntityType.Builder.of({ t, l -> ICPMWebEntity(t, l) }, MobCategory.MISC)
            .sized(0.25f, 0.25f).clientTrackingRange(4).updateInterval(10).build("web")
    }

    // ==================== R196 骷髅变种族 ====================
    val LONGDEAD: RegistryObject<EntityType<LongdeadEntity>> = ENTITIES.register("longdead") {
        EntityType.Builder.of({ t, l -> LongdeadEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.6f, 1.99f).clientTrackingRange(8).build("longdead")
    }
    val LONGDEAD_GUARDIAN: RegistryObject<EntityType<LongdeadGuardianEntity>> = ENTITIES.register("longdead_guardian") {
        EntityType.Builder.of({ t, l -> LongdeadGuardianEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.6f, 1.99f).clientTrackingRange(8).build("longdead_guardian")
    }
    val BONE_LORD: RegistryObject<EntityType<BoneLordEntity>> = ENTITIES.register("bone_lord") {
        EntityType.Builder.of({ t, l -> BoneLordEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.6f, 1.99f).clientTrackingRange(8).build("bone_lord")
    }
    val ANCIENT_BONE_LORD: RegistryObject<EntityType<AncientBoneLordEntity>> = ENTITIES.register("ancient_bone_lord") {
        EntityType.Builder.of({ t, l -> AncientBoneLordEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.6f, 1.99f).clientTrackingRange(8).build("ancient_bone_lord")
    }
    val ANNIHILATION_SKELETON: RegistryObject<EntityType<AnnihilationSkeletonEntity>> = ENTITIES.register("annihilation_skeleton") {
        EntityType.Builder.of({ t, l -> AnnihilationSkeletonEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.6f, 1.99f).clientTrackingRange(8).build("annihilation_skeleton")
    }

    // ==================== 地狱犬 / 土元素 ====================
    val HELLHOUND: RegistryObject<EntityType<HellhoundEntity>> = ENTITIES.register("hellhound") {
        EntityType.Builder.of({ t, l -> HellhoundEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.6f, 0.85f).clientTrackingRange(8).build("hellhound")
    }
    val EARTH_ELEMENTAL: RegistryObject<EntityType<EarthElementalEntity>> = ENTITIES.register("earth_elemental") {
        EntityType.Builder.of({ t, l -> EarthElementalEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.6f, 1.95f).clientTrackingRange(8).build("earth_elemental")
    }

    // ==================== R196 新增怪物 ====================
    val GHOUL: RegistryObject<EntityType<GhoulEntity>> = ENTITIES.register("ghoul") {
        EntityType.Builder.of({ t, l -> GhoulEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.6f, 1.95f).clientTrackingRange(8).build("ghoul")
    }
    val WIGHT: RegistryObject<EntityType<WightEntity>> = ENTITIES.register("wight") {
        EntityType.Builder.of({ t, l -> WightEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.6f, 1.95f).clientTrackingRange(8).build("wight")
    }
    val SHADOW: RegistryObject<EntityType<ShadowEntity>> = ENTITIES.register("shadow") {
        EntityType.Builder.of({ t, l -> ShadowEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.6f, 1.95f).clientTrackingRange(8).build("shadow")
    }
    val INVISIBLE_STALKER: RegistryObject<EntityType<InvisibleStalkerEntity>> = ENTITIES.register("invisible_stalker") {
        EntityType.Builder.of({ t, l -> InvisibleStalkerEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.6f, 1.95f).clientTrackingRange(8).build("invisible_stalker")
    }
    val REVENANT: RegistryObject<EntityType<RevenantEntity>> = ENTITIES.register("revenant") {
        EntityType.Builder.of({ t, l -> RevenantEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.6f, 1.95f).clientTrackingRange(8).build("revenant")
    }
    val CLAY_GOLEM: RegistryObject<EntityType<ClayGolemEntity>> = ENTITIES.register("clay_golem") {
        EntityType.Builder.of({ t, l -> ClayGolemEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.6f, 1.95f).clientTrackingRange(8).build("clay_golem")
    }
    val VAMPIRE_BAT: RegistryObject<EntityType<VampireBatEntity>> = ENTITIES.register("vampire_bat") {
        EntityType.Builder.of({ t, l -> VampireBatEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.5f, 0.9f).clientTrackingRange(8).build("vampire_bat")
    }
    val NIGHTWING: RegistryObject<EntityType<NightwingEntity>> = ENTITIES.register("nightwing") {
        EntityType.Builder.of({ t, l -> NightwingEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.5f, 0.9f).clientTrackingRange(8).build("nightwing")
    }

    // ==================== 矿工僵尸 / 巨型僵尸 / 火元素 / 地狱苦力怕 / 恐狼 / 灰银鱼 ====================
    val MINER_ZOMBIE: RegistryObject<EntityType<MinerZombieEntity>> = ENTITIES.register("miner_zombie") {
        EntityType.Builder.of({ t, l -> MinerZombieEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.6f, 1.95f).clientTrackingRange(8).build("miner_zombie")
    }
    // 巨型僵尸不独立刷怪：仅由 ZombieMiteSpawnMixin 在血月地表自然生成时替换普通僵尸。
    val GIANT_ZOMBIE: RegistryObject<EntityType<GiantZombieEntity>> = ENTITIES.register("giant_zombie") {
        EntityType.Builder.of({ t, l -> GiantZombieEntity(t, l) }, MobCategory.MONSTER)
            .sized(3.6f, 11.7f).clientTrackingRange(16).build("giant_zombie")
    }
    val FIRE_ELEMENTAL: RegistryObject<EntityType<FireElementalEntity>> = ENTITIES.register("fire_elemental") {
        EntityType.Builder.of({ t, l -> FireElementalEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.6f, 1.95f).clientTrackingRange(8).build("fire_elemental")
    }
    val INFERNAL_CREEPER: RegistryObject<EntityType<InfernalCreeperEntity>> = ENTITIES.register("infernal_creeper") {
        EntityType.Builder.of({ t, l -> InfernalCreeperEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.6f, 1.7f).clientTrackingRange(8).build("infernal_creeper")
    }
    val DIRE_WOLF: RegistryObject<EntityType<DireWolfEntity>> = ENTITIES.register("dire_wolf") {
        EntityType.Builder.of({ t, l -> DireWolfEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.6f, 0.85f).clientTrackingRange(8).build("dire_wolf")
    }
    val HOARY_SILVERFISH: RegistryObject<EntityType<HoarySilverfishEntity>> = ENTITIES.register("hoary_silverfish") {
        EntityType.Builder.of({ t, l -> HoarySilverfishEntity(t, l) }, MobCategory.MONSTER)
            .sized(0.4f, 0.3f).clientTrackingRange(8).build("hoary_silverfish")
    }

    // 注：@Mod.EventBusSubscriber 嵌套对象在 Forge+Kotlin 下不保证被自动扫描到，
    // 改由 ICPM.kt 显式 bus.register(...) 挂载（见 ICPM.kt init）。
    object AttributeRegistration {
        @SubscribeEvent
        fun onAttributes(event: EntityAttributeCreationEvent) {
            event.put(JELLY.get(), GelatinousCubeEntity.createAttributes().build())
            event.put(BLOB.get(), GelatinousCubeEntity.createAttributes().build())
            event.put(OOZE.get(), GelatinousCubeEntity.createAttributes().build())
            event.put(PUDDING.get(), GelatinousCubeEntity.createAttributes().build())

            // R196 骷髅变种族（共用基类属性，各变种在 finalizeSpawn 覆写具体数值）
            event.put(LONGDEAD.get(), ICPMSkeletonVariant.createAttributes().build())
            event.put(LONGDEAD_GUARDIAN.get(), ICPMSkeletonVariant.createAttributes().build())
            event.put(BONE_LORD.get(), ICPMSkeletonVariant.createAttributes().build())
            event.put(ANCIENT_BONE_LORD.get(), ICPMSkeletonVariant.createAttributes().build())
            event.put(ANNIHILATION_SKELETON.get(), ICPMSkeletonVariant.createAttributes().build())

            event.put(HELLHOUND.get(), HellhoundEntity.createAttributes().build())
            event.put(EARTH_ELEMENTAL.get(), EarthElementalEntity.createAttributes().build())
            event.put(GHOUL.get(), GhoulEntity.createAttributes().build())
            event.put(WIGHT.get(), WightEntity.createAttributes().build())
            event.put(SHADOW.get(), ShadowEntity.createAttributes().build())
            event.put(INVISIBLE_STALKER.get(), InvisibleStalkerEntity.createAttributes().build())
            event.put(REVENANT.get(), RevenantEntity.createAttributes().build())
            event.put(CLAY_GOLEM.get(), ClayGolemEntity.createAttributes().build())
            event.put(VAMPIRE_BAT.get(), VampireBatEntity.createAttributes().build())
            event.put(NIGHTWING.get(), NightwingEntity.createAttributes().build())
            event.put(MINER_ZOMBIE.get(), MinerZombieEntity.createAttributes().build())
            event.put(GIANT_ZOMBIE.get(), GiantZombieEntity.createAttributes().build())
            event.put(FIRE_ELEMENTAL.get(), FireElementalEntity.createAttributes().build())
            event.put(INFERNAL_CREEPER.get(), InfernalCreeperEntity.createAttributes().build())
            event.put(DIRE_WOLF.get(), DireWolfEntity.createAttributes().build())
            event.put(HOARY_SILVERFISH.get(), HoarySilverfishEntity.createAttributes().build())
        }
    }

    // 注：FMLCommonSetupEvent 属 MOD 总线，原 bus=FORGE 标注错误且嵌套对象扫描不稳定，
    // 改由 ICPM.kt 显式 bus.register(...) 挂载（见 ICPM.kt init）。
    object SpawnRegistration {
        @SubscribeEvent
        fun onSetup(event: net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent) {
            event.enqueueWork {
                registerGel(JELLY.get())
                registerGel(BLOB.get())
                registerGel(OOZE.get())
                registerGel(PUDDING.get())
            }
        }
    }

    private fun registerGel(type: EntityType<*>) {
        @Suppress("UNCHECKED_CAST")
        val t = type as EntityType<Mob>
        SpawnPlacements.register(
            t, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES
            ) { p, l, r, pos, rs -> gelPredicate(p, l, r, pos, rs) }
    }

    private fun gelPredicate(
        t: EntityType<Mob>, l: ServerLevelAccessor, r: MobSpawnType,
        p: BlockPos, rs: RandomSource
    ): Boolean {
        if (l.getDifficulty() == Difficulty.PEACEFUL) return false
        if (MobSpawnType.SPAWNER == r) return Mob.checkMobSpawnRules(t, l, r, p, rs)
        if (t == OOZE.get() || t == PUDDING.get()) {
            if (!l.getBlockState(p.below()).`is`(Blocks.STONE)) return false
        }
        if (l.getMaxLocalRawBrightness(p) > rs.nextInt(32)) return false
        val blv = l.getMaxLocalRawBrightness(p)
        val underOpenSky = l.canSeeSky(p.above())
        if (blv > rs.nextInt(if (underOpenSky) 8 else 5)) return false
        return Mob.checkMobSpawnRules(t, l, r, p, rs)
    }
}
