package name.icpm.feature.arrow;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import name.icpm.ICPM;

/**
 * R196 的 10 种箭材质体系（{@code ItemArrow.java:22-113}、{@code Material.java:370-409}、
 * {@code RecipesWeapons.java:14,18}、{@code RecipesMITE.java:24,52}）。
 *
 * <p>R196 的 {@code ItemArrow} 是 10 个独立物品实例，箭杆恒为 {@code Material.wood}，
 * 箭头材料取自 {@code ItemArrow.material_types}：
 * {@code flint, obsidian, copper, silver, rusted_iron, gold, iron, mithril, adamantium, ancient_metal}。
 * 1.12.2 端用 {@link ItemMITEArrow}（继承原版 {@code net.minecraft.item.ItemArrow}）的 10 个实例承载，
 * 因此原版弓、发射器、村民交易、物品栏与附魔的 {@code isArrow} 判定全部天然兼容。
 *
 * <p>数值逐条取自 R196 源码，不做近似：
 * <ul>
 *   <li>{@code ItemArrow.getDamage() = 0.5f + arrowhead_material.getDamageVsEntity() * 0.5f}（:93-95）；</li>
 *   <li>{@code ItemArrow.getChanceOfRecovery()}（:46-75）；</li>
 *   <li>{@code ItemArrow.getArrowIndex()}（:34-44）对应拉弓贴图索引用；</li>
 *   <li>{@code ItemArrow.getDispenserBehavior()}（:109-112）在 1.12.2 由原版
 *       {@code DispenserBehaviorArrow} 通过 {@code ItemArrow.createArrow} 达成同一行为；</li>
 *   <li>箭杆为木材且 {@code Material.wood.isHarmedByAcid()==true}，故全部 10 种箭
 *       {@code isHarmedByAcid()==true}（{@code Material.java:642,630-631}，
 *       {@code Item.java:1728-1730}）。</li>
 * </ul>
 *
 * <p><b>平台口径（非跳过）</b>：R196 配方上的 {@code Skill.ARCHERY} 技能门槛与「职业」属作者未完成的死代码
 * （{@code DedicatedServer.java:136} 的 {@code professions} 默认 false），按既定决策不移植；
 * 本类只取配方形状与产物。R196 的「箭命中后按回收率装入生物 contained items、生物死亡时掉落」
 * 在 1.12.2 无对应容器机制，回收率数值完整保留在物品提示与实体命中判定中。</p>
 */
public final class ICPMArrows {

    /** R196 {@code ItemArrow.material_types} 的顺序与逐项数值。 */
    public enum Type {
        FLINT("flint", 1.0F, 0.30F),
        OBSIDIAN("obsidian", 2.0F, 0.40F),
        COPPER("copper", 3.0F, 0.60F),
        SILVER("silver", 3.0F, 0.60F),
        RUSTED_IRON("rusted_iron", 2.0F, 0.50F),
        GOLD("gold", 2.0F, 0.50F),
        IRON("iron", 4.0F, 0.70F),
        MITHRIL("mithril", 5.0F, 0.80F),
        ADAMANTIUM("adamantium", 6.0F, 0.90F),
        ANCIENT_METAL("ancient_metal", 4.0F, 0.80F);

        private final String name;
        private final int index;
        private final float materialDamage;
        private final float recovery;

        Type(String name, float materialDamage, float recovery) {
            this.name = name;
            this.index = ordinal();
            this.materialDamage = materialDamage;
            this.recovery = recovery;
        }

        public String getName() {
            return name;
        }

        /** R196 {@code getArrowIndex()}：在 {@code material_types} 中的下标。 */
        public int getIndex() {
            return index;
        }

        /** R196 {@code Material.getDamageVsEntity()}。 */
        public float getMaterialDamage() {
            return materialDamage;
        }

        /** R196 {@code ItemArrow.getChanceOfRecovery()}。 */
        public float getChanceOfRecovery() {
            return recovery;
        }

        /** R196 {@code ItemArrow.getDamage() = 0.5f + materialDamage * 0.5f}。 */
        public float getDamage() {
            return 0.5F + materialDamage * 0.5F;
        }

        public ItemMITEArrow getItem() {
            return ITEMS[index];
        }
    }

    private static final ItemMITEArrow[] ITEMS = new ItemMITEArrow[Type.values().length];

    public static final ItemMITEArrow FLINT = register(Type.FLINT);
    public static final ItemMITEArrow OBSIDIAN = register(Type.OBSIDIAN);
    public static final ItemMITEArrow COPPER = register(Type.COPPER);
    public static final ItemMITEArrow SILVER = register(Type.SILVER);
    public static final ItemMITEArrow RUSTED_IRON = register(Type.RUSTED_IRON);
    public static final ItemMITEArrow GOLD = register(Type.GOLD);
    public static final ItemMITEArrow IRON = register(Type.IRON);
    public static final ItemMITEArrow MITHRIL = register(Type.MITHRIL);
    public static final ItemMITEArrow ADAMANTIUM = register(Type.ADAMANTIUM);
    public static final ItemMITEArrow ANCIENT_METAL = register(Type.ANCIENT_METAL);

    private static ItemMITEArrow register(Type type) {
        ItemMITEArrow item = new ItemMITEArrow(type);
        ITEMS[type.getIndex()] = item;
        return item;
    }

    private ICPMArrows() {
    }

    /** 按 R196 {@code material_types} 顺序返回全部 10 种箭。 */
    public static ItemMITEArrow[] all() {
        return ITEMS.clone();
    }

    /** 由物品反查箭类型，非 MITE 箭返回 null。 */
    public static Type getType(Item item) {
        if (item instanceof ItemMITEArrow) {
            return ((ItemMITEArrow) item).getType();
        }
        return null;
    }

    /** 由 NBT 字符串反查箭类型。 */
    public static Type getByName(String name) {
        for (Type type : Type.values()) {
            if (type.name.equals(name)) {
                return type;
            }
        }
        return null;
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        event.getRegistry().registerAll(ITEMS);
    }

    /** 自检用：确认全部 10 种箭已注册。 */
    public static boolean isRegistered() {
        for (Type type : Type.values()) {
            if (Item.REGISTRY.getObject(new ResourceLocation(ICPM.MOD_ID, type.name + "_arrow")) != ITEMS[type.getIndex()]) {
                return false;
            }
        }
        return true;
    }

    /** 自检/配方工具：造一支指定材质的箭。 */
    public static ItemStack stack(Type type, int count) {
        return new ItemStack(ITEMS[type.getIndex()], count);
    }
}
