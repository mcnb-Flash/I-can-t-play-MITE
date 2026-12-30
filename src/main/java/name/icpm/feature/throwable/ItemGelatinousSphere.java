package name.icpm.feature.throwable;

import java.util.List;

import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundCategory;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;

import name.icpm.ICPM;
import name.icpm.feature.cubic.ICPMDissolve;
import name.icpm.feature.enchantment.ICPMEnchantmentEffects;

/**
 * R196 {@code ItemGelatinousSphere}（1.12.2 移植，{@code ItemGelatinousSphere.java:24-103}）。
 *
 * <p>即 R196 的 {@code Item.slimeBall}（{@code Item.java:204}）：五种颜色的胶质球，
 * 右键可投掷。
 * <ul>
 *   <li>{@code names = {"green","ochre","crimson","gray","black"}}，
 *       提示名 {@code item.gelatinousSphere.<name>}；</li>
 *   <li>投掷伤害 {@code getAttackDamage(subtype) = subtype &lt; 3 ? subtype + 1 : subtype}
 *       → 1 / 2 / 3 / 3 / 4；</li>
 *   <li>伤害类型 {@code getDamageType(subtype)}（{@code :100-102}）：灰(3) / 黑(4) 为<b>酸液</b>，
 *       绿 / 褐 / 红为<b>胃蛋白酶</b>；</li>
 *   <li>右键与服务端消耗逻辑同 {@link ItemBrick}（{@code :72-86}）。</li>
 * </ul>
 */
public class ItemGelatinousSphere extends Item {

    public static final String[] NAMES = {"green", "ochre", "crimson", "gray", "black"};
    public static final int GREEN = 0;
    public static final int OCHRE = 1;
    public static final int CRIMSON = 2;
    public static final int GRAY = 3;
    public static final int BLACK = 4;

    public ItemGelatinousSphere() {
        super();
        this.setHasSubtypes(true);
        this.setMaxDamage(0);
        this.setCreativeTab(ICPM.CREATIVE_TAB);
    }

    public static int clampSubtype(int subtype) {
        return MathHelper.clamp(subtype, 0, NAMES.length - 1);
    }

    @Override
    public int getMetadata(int damage) {
        return clampSubtype(damage);
    }

    @Override
    public String getTranslationKey(ItemStack stack) {
        if (stack == null) {
            return super.getTranslationKey();
        }
        return super.getTranslationKey(stack) + "." + NAMES[clampSubtype(stack.getMetadata())];
    }

    @Override
    public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (this.isInCreativeTab(tab)) {
            for (int i = 0; i < NAMES.length; ++i) {
                items.add(new ItemStack(this, 1, i));
            }
        }
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World worldIn, EntityPlayer playerIn, EnumHand handIn) {
        ItemStack stack = playerIn.getHeldItem(handIn);
        int subtype = clampSubtype(stack.getMetadata());
        if (!worldIn.isRemote) {
            if (!playerIn.capabilities.isCreativeMode) {
                stack.shrink(1);
                playerIn.addExhaustion(0.25F * ICPMEnchantmentEffects.enduranceHungerModifier(playerIn));
            }
            worldIn.playSound(null, playerIn.posX, playerIn.posY, playerIn.posZ,
                    SoundEvents.ENTITY_ARROW_SHOOT, SoundCategory.PLAYERS,
                    0.5F, 0.4F / (worldIn.rand.nextFloat() * 0.4F + 0.8F));
            worldIn.spawnEntity(new EntityGelatinousSphere(worldIn, playerIn, this, subtype));
        } else {
            playerIn.swingArm(handIn);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    /** R196 {@code getAttackDamage(subtype)}：0→1、1→2、2→3、3→3、4→4。 */
    public int getAttackDamage(int subtype) {
        return subtype < 3 ? subtype + 1 : subtype;
    }

    /** R196 {@code getDamageType(subtype)}：灰/黑为酸液，其余为胃蛋白酶。 */
    public ICPMDissolve.Type getDamageType(int subtype) {
        return subtype == GRAY || subtype == BLACK ? ICPMDissolve.Type.ACID : ICPMDissolve.Type.PEPSIN;
    }

    @Override
    public void addInformation(ItemStack stack, World worldIn, List<String> tooltip, ITooltipFlag flagIn) {
        if (flagIn.isAdvanced()) {
            tooltip.add("");
            tooltip.add(TextFormatting.BLUE
                    + new TextComponentTranslation("item.tooltip.missileDamage",
                            this.getAttackDamage(clampSubtype(stack.getMetadata())))
                            .getFormattedText());
        }
    }
}
