package name.icpm.feature.throwable;

import java.util.List;

import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;

import name.icpm.ICPM;
import name.icpm.feature.enchantment.ICPMEnchantmentEffects;

/**
 * R196 {@code ItemBrick}（1.12.2 移植，{@code ItemBrick.java:19-51}）。
 *
 * <p>逐条对照：
 * <ul>
 *   <li>构造（{@code :21-26}）：{@code setMaxStackSize(8)}、创造分页、
 *       {@code setCraftingDifficultyAsComponent(100)}（1.12.2 无此系统，记录不引入）；</li>
 *   <li>{@code onItemRightClick}（{@code :29-42}）：服务端非创造模式下消耗 1 个并
 *       {@code addHungerServerSide(0.25f * EnchantmentHelper.getEnduranceModifier(player))}；
 *       播 {@code random.bow}（0.5、0.4/(rand*0.4+0.8)）并生成 {@link EntityBrick}；
 *       客户端 {@code bobItem()} → 1.12.2 用 {@code swingArm(hand)} 近似；</li>
 *   <li>{@code addInformation}（{@code :45-50}）：扩展提示里空一行 +
 *       蓝色 {@code item.tooltip.missileDamage}=1。</li>
 * </ul>
 */
public class ItemBrick extends Item {

    public ItemBrick(String name) {
        super();
        this.setMaxStackSize(8);
        this.setCreativeTab(ICPM.CREATIVE_TAB);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World worldIn, EntityPlayer playerIn, EnumHand handIn) {
        ItemStack stack = playerIn.getHeldItem(handIn);
        if (!worldIn.isRemote) {
            // R196 player.onServer()
            if (!playerIn.capabilities.isCreativeMode) {
                stack.shrink(1);
                playerIn.addExhaustion(0.25F * ICPMEnchantmentEffects.enduranceHungerModifier(playerIn));
            }
            worldIn.playSound(null, playerIn.posX, playerIn.posY, playerIn.posZ,
                    SoundEvents.ENTITY_ARROW_SHOOT, SoundCategory.PLAYERS,
                    0.5F, 0.4F / (worldIn.rand.nextFloat() * 0.4F + 0.8F));
            worldIn.spawnEntity(new EntityBrick(worldIn, playerIn, this));
        } else {
            // R196 player.bobItem()：客户端手持物下压动画；1.12.2 用摆臂动画近似
            playerIn.swingArm(handIn);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @Override
    public void addInformation(ItemStack stack, World worldIn, List<String> tooltip, ITooltipFlag flagIn) {
        if (flagIn.isAdvanced()) {
            tooltip.add("");
            tooltip.add(TextFormatting.BLUE
                    + new TextComponentTranslation("item.tooltip.missileDamage", 1).getFormattedText());
        }
    }
}
