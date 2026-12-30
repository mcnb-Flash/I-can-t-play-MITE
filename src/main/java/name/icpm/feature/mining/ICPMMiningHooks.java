package name.icpm.feature.mining;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Enchantments;
import net.minecraft.init.MobEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.FoodStats;
import net.minecraft.util.math.BlockPos;
import name.icpm.feature.level.EnumLevelBonus;
import name.icpm.feature.level.ICPMLevelBonus;

/**
 * R196 挖掘机制②（忠实移植，<b>完全接管</b>原版 {@code EntityPlayer.getDigSpeed}，覆盖而非并存）。
 *
 * <p>判决源 R196 {@code EntityPlayer.getCurrentPlayerStrVsBlock / getRelativeBlockHardness}
 * （EntityPlayer.java:888-962）：
 * <ul>
 *   <li>方块硬度 == 0 → 瞬时破坏（返回 1.0，:896-898）；</li>
 *   <li>闸门：{@code requiresTool = material.requires_tool || block.min_harvest_level > 0}
 *       且无有效工具（手持等级 < 所需等级）→ 速度归零 → getRelativeBlockHardness 在 str&le;0 时返回
 *       -1（不可破坏，<b>无破坏进度，基岩式死方块</b>，:954-956）；</li>
 *   <li>有效工具速度 = {@code held_item.getStrVsBlock}（1.12.2 等价 {@code Item.getDestroySpeed}）；</li>
 *   <li>效率附魔（+var4&sup2;+1）、急迫/挖掘疲劳药水、水中（无水下呼吸）、悬空、无食物能量
 *       各 /5 或乘系数（:918-941）；</li>
 *   <li>HARVESTING 等级加成（每级 +2%）为乘数（:942）。</li>
 * </ul>
 *
 * <p>1.12.2 落点（修复「挖掘没移植」根因）：钩到 {@code EntityPlayer.getDigSpeed(IBlockState, BlockPos)}
 * —— 这是真实挖掘流程（{@code Block.getPlayerRelativeBlockHardness → player.getDigSpeed(state, pos)}）
 * 调用的<b>计算终端</b>。此前钩在 1 参版 {@code getDigSpeed(IBlockState)}（仅委托 2 参版），
 * 挖掘流程直接调 2 参版而绕过它 → 闸门永不被触发。
 *
 * <p>本钩<b>从 {@code getDestroySpeed} 重新计算</b>速度（而非叠在原版 {@code original} 上），实现完全覆盖。
 */
public final class ICPMMiningHooks {

    private ICPMMiningHooks() {
    }

    /**
     * RETURN_MODIFY 钩：{@code state/pos} = 正在挖掘的方块；{@code original} 为原版返回值（已忽略，完全覆盖）。
     */
    public static float onGetDigSpeed(EntityPlayer player, float original, IBlockState state, BlockPos pos) {
        // 创造模式：保持原版瞬时破坏，不施加任何限制（与 R196 创造行为一致）
        if (player.capabilities.isCreativeMode) {
            return original;
        }
        Block block = state.getBlock();

        // R196：block_hardness == 0 → 瞬时破坏（:896-898）
        float hardness = block.getBlockHardness(state, player.world, pos);
        if (hardness <= 0.0F) {
            return 1.0F;
        }

        ItemStack held = player.getHeldItemMainhand();
        boolean hasHeld = held != null && !held.isEmpty();

        // R196 闸门：requiresTool = material.requires_tool || min_harvest_level > 0
        // 门槛与工具类均按 R196 忠实推导（材质默认 + 逐块 delta + 工具类），不依赖原版 getHarvestTool/getHarvestLevel。
        int required = ICPMMiningLevels.getMiteBlockHarvestLevel(block);
        if (required > 0) {
            String toolClass = ICPMMiningLevels.getMiteBlockToolClass(block);
            if (toolClass == null) {
                toolClass = "pickaxe";
            }
            int toolLevel = hasHeld
                    ? held.getItem().getHarvestLevel(held, toolClass, player, state)
                    : -1;
            if (toolLevel < required) {
                // 手持物无效（无工具 / 工具类型不对 / 等级不足）→ 不可破坏（基岩式死方块）
                return 0.0F;
            }
        }

        // R196：有效工具速度 = held_item.getStrVsBlock（1.12.2 等价 Item.getDestroySpeed）
        float str;
        if (hasHeld) {
            str = held.getItem().getDestroySpeed(held, state);
            if (str < 1.0F) {
                // 工具对该方块无效 → 按徒手处理（R196 递归到裸手分支，:906-908）
                str = required > 0 ? 0.0F : 1.0F;
            } else {
                // 效率附魔（R196：var4 = getEfficiencyModifier；str += var4*var4 + 1，:909-913）
                int eff = EnchantmentHelper.getEnchantmentLevel(Enchantments.EFFICIENCY, held);
                if (eff > 0) {
                    str += (float) (eff * eff + 1);
                }
            }
        } else {
            str = required > 0 ? 0.0F : 1.0F;
        }

        // 急迫 / 挖掘疲劳 药水（R196:927-932）
        if (player.isPotionActive(MobEffects.HASTE)) {
            str *= 1.0F + (float) (player.getActivePotionEffect(MobEffects.HASTE).getAmplifier() + 1) * 0.2F;
        }
        if (player.isPotionActive(MobEffects.MINING_FATIGUE)) {
            str *= 1.0F - (float) (player.getActivePotionEffect(MobEffects.MINING_FATIGUE).getAmplifier() + 1) * 0.2F;
        }
        // 水中（无水下呼吸附魔）/ 悬空 / 无食物能量 → /5（R196:933-941）
        if (player.isInsideOfMaterial(Material.WATER) && !EnchantmentHelper.getAquaAffinityModifier(player)) {
            str /= 5.0F;
        }
        if (!player.onGround) {
            str /= 5.0F;
        }
        if (!hasFoodEnergy(player)) {
            str /= 5.0F;
        }
        // HARVESTING 等级加成乘数（R196:942：str *= 1 + getLevelModifier(HARVESTING)）
        str *= 1.0F + ICPMLevelBonus.getLevelModifier(player.experienceLevel, EnumLevelBonus.HARVESTING);

        // R196 用极小值作为「无下限」钳制（:899 / :942 Math.max(..., -3.4e38)）
        return Math.max(str, -3.4028235E38F);
    }

    /** R196 hasFoodEnergy：foodLevel 或 saturationLevel 任一 &gt; 0 即有食物能量（EntityPlayer.java:939）。 */
    private static boolean hasFoodEnergy(EntityPlayer player) {
        FoodStats fs = player.getFoodStats();
        return fs.getFoodLevel() > 0 || fs.getSaturationLevel() > 0.0F;
    }
}
