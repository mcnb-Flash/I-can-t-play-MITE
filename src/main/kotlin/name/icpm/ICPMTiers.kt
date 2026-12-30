package name.icpm

import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceLocation
import net.minecraft.tags.TagKey
import net.minecraft.world.item.Item
import net.minecraft.world.item.Tier
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.level.block.Block
import net.minecraftforge.common.TierSortingRegistry
import java.util.function.Supplier

/**
 * ICPM 工具材质（Forge 1.20.1 Tier 版）。
 *
 * 数值严格基于 ICPM R196 反编译源（EnumEquipmentMaterial / akc.getDamageVsEntity()）：
 *   - durabil/factor：材质耐久系数（见 [name.icpm.common.ICPMDurability.Material]）
 *   - attackDamageBonus：材质基础伤害（flint1 / copper3 / gold2 / silver3 / iron4 / ancient4 / mithril5 / adamantium6）
 *   - enchantmentValue：附魔能力
 *   - harvest level（getLevel）：flint=0(木) / silver·ancient=2(铁) / mithril=3(钻) / adamantium=4(合金)
 *
 * 与 Fabric 1.21.1 差异：1.20.1 的 [Tier] 用 getLevel()+getTag()（无 getIncorrectBlocksForDrops）；
 * 自定义 Tier 必须登记 [TierSortingRegistry] 才能正确判定「是否正确工具→掉落」。
 * 「不正确工具」标签 1.20.1 为 minecraft:needs_iron_tool（铁级）/ needs_diamond_tool（钻级），
 * Forge 额外添 forge:needs_wood_tool / forge:needs_netherite_tool（无 BlockTags.INCORRECT_FOR_* 静态字段）。
 */
class ICPMTier(
    private val uses: Int,
    private val speed: Float,
    private val attackDamageBonus: Float,
    private val level: Int,
    private val enchantmentValue: Int,
    private val incorrectTag: TagKey<Block>,
    repairTag: TagKey<Item>
) : Tier {
    private val repairIngredient: Supplier<Ingredient> = Supplier { Ingredient.of(repairTag) }

    override fun getUses(): Int = uses
    override fun getSpeed(): Float = speed
    override fun getAttackDamageBonus(): Float = attackDamageBonus
    override fun getLevel(): Int = level
    override fun getEnchantmentValue(): Int = enchantmentValue
    override fun getRepairIngredient(): Ingredient = repairIngredient.get()
    override fun getTag(): TagKey<Block> = incorrectTag
}

private fun repairTag(path: String): TagKey<Item> =
    TagKey.create(Registries.ITEM, ResourceLocation(ICPM.MOD_ID, path))

private fun incorrectTag(ns: String, path: String): TagKey<Block> =
    TagKey.create(Registries.BLOCK, ResourceLocation(ns, path))

private fun regTier(
    name: String,
    uses: Int,
    speed: Float,
    atk: Float,
    level: Int,
    ench: Int,
    incorrect: TagKey<Block>,
    rep: TagKey<Item>,
    after: List<Any>,
    before: List<Any>
): Tier = TierSortingRegistry.registerTier(
    ICPMTier(uses, speed, atk, level, ench, incorrect, rep),
    ResourceLocation(ICPM.MOD_ID, name),
    after,
    before
)

object ICPMTiers {
    // 燧石：level 0（木），修复用原版燧石。R196 材质伤害 1.0、附魔 5、耐久系数 1.0。
    val FLINT_TIER: Tier = regTier(
        "flint", 100, 5.0f, 1.0f, 0,
        5, incorrectTag("forge", "needs_wood_tool"), repairTag("repair_flint"),
        listOf<Any>(ResourceLocation("wood")), listOf<Any>(ResourceLocation("stone"))
    )

    // 银：level 2（铁），R196 材质伤害 3.0、附魔 30、耐久系数 4.0。
    val SILVER_TIER: Tier = regTier(
        "silver", 1600, 7.0f, 3.0f, 2,
        30, incorrectTag("minecraft", "needs_iron_tool"), repairTag("repair_silver"),
        listOf<Any>(ResourceLocation("iron")), listOf<Any>(ResourceLocation("diamond"))
    )

    // 锈铁：level 2（铁），R196 材质伤害 2.0、附魔 0（取 1）、耐久系数 4.0、采掘效率 1.25。
    val RUSTED_IRON_TIER: Tier = regTier(
        "rusted_iron", 1600, 5.0f, 2.0f, 2,
        1, incorrectTag("minecraft", "needs_iron_tool"), repairTag("repair_iron"),
        listOf<Any>(ResourceLocation("silver")), listOf<Any>(ResourceLocation("diamond"))
    )

    // 远古金属：level 2（铁），R196 材质伤害 4.0、附魔 40、耐久系数 16.0。
    val ANCIENT_METAL_TIER: Tier = regTier(
        "ancient_metal", 6400, 8.0f, 4.0f, 2,
        40, incorrectTag("minecraft", "needs_iron_tool"), repairTag("repair_ancient_metal"),
        listOf<Any>(ResourceLocation("iron")), listOf<Any>(ResourceLocation("diamond"))
    )

    // 秘银：level 3（钻），R196 材质伤害 5.0、附魔 100、耐久系数 64.0。
    val MITHRIL_TIER: Tier = regTier(
        "mithril", 25600, 10.0f, 5.0f, 3,
        100, incorrectTag("minecraft", "needs_diamond_tool"), repairTag("repair_mithril"),
        listOf<Any>(ResourceLocation("diamond")), listOf<Any>(ResourceLocation("netherite"))
    )

    // 艾德曼：level 4（合金），R196 材质伤害 6.0、附魔 40、耐久系数 256.0。
    val ADAMANTIUM_TIER: Tier = regTier(
        "adamantium", 102400, 12.0f, 6.0f, 4,
        40, incorrectTag("forge", "needs_netherite_tool"), repairTag("repair_adamantium"),
        listOf<Any>(ResourceLocation("netherite")), listOf<Any>()
    )
}
