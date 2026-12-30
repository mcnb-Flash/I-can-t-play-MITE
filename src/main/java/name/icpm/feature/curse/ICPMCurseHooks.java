package name.icpm.feature.curse;

import net.minecraft.block.Block;
import net.minecraft.block.BlockVine;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.init.MobEffects;
import net.minecraft.world.World;

/**
 * ICPM 诅咒被动效果的 ASM 钩子体（1.12.2）。
 *
 * 对应 1.20.1 端 {@code CursePassiveForgeMixin}（Player.canEat + tick）。
 *
 * <p><b>R196 语义</b>：
 * <ul>
 *   <li>厌食动物 / 厌食植物 / 禁饮 —— R196 {@code Item.isIngestionForbiddenByCurse}（Curse 食物禁忌）；</li>
 *   <li>无法屏息：空气不可能超过 90（R196 setAir 上限）；</li>
 *   <li>植物缠绕：脚下藤蔓/可替换植物 → 减速（R196 藤蔓 ×0.2 / 植物 ×0.4）；</li>
 *   <li>末影人敌视：附近末影人 1/3 概率锁定玩家。</li>
 * </ul>
 */
public final class ICPMCurseHooks {

    /** R196：无法屏息时的空气上限 */
    private static final int BREATH_CAP = 90;

    /** R196：藤蔓缠绕的减速等级（×0.2 ≈ amplifier 5） */
    private static final int ENTANGLEMENT_VINE_AMP = 5;

    /** R196：植物缠绕的减速等级（×0.4 ≈ amplifier 3） */
    private static final int ENTANGLEMENT_PLANT_AMP = 3;

    /** R196：末影人敌视扫描半径（格） */
    private static final double ENDERMEN_RANGE = 16.0D;

    private ICPMCurseHooks() {
    }

    /**
     * 钩子（HEAD_CANCEL_IF，注入 EntityPlayer.canEat(boolean)）：
     * 返回 true = 取消原方法（canEat 返回默认值 false，即「不能吃」）；false = 放行。
     *
     * <p><b>为何不用 HEAD_CANCEL_WITH_VALUE</b>：该位置只支持**引用**返回类型，
     * 而 canEat 返回 boolean —— 原登记会被注入器跳过并告警
     * 「HEAD_CANCEL_WITH_VALUE 仅支持引用返回类型」，即钩子从未生效（第十七批审计抓出）。
     * 语义上 HEAD_CANCEL_IF 恰好等价：取消 → 返回 false = 禁止进食。
     */
    public static boolean onCanEat(EntityPlayer player, boolean ignoreHunger) {
        if (player == null) {
            return false;
        }
        ItemStack hand = player.getHeldItemMainhand();
        if (hand == null || hand.isEmpty()) {
            hand = player.getHeldItemOffhand();
        }
        if (hand == null || hand.isEmpty()) {
            return false;
        }
        return ICPMCurseManager.forbidsFood(player, hand);
    }

    /**
     * 钩子（HEAD，注入 EntityPlayer.onLivingUpdate()）：
     * 被动效果（按 R196 的 5 / 10 / 40 tick 节流）。
     */
    public static void onLivingUpdate(EntityPlayer player) {
        if (player == null || player.world == null || player.world.isRemote) {
            return;
        }
        int tick = player.ticksExisted;

        // 每 5 tick：无法屏息 —— 空气不可能超过 90
        if (tick % 5 == 0 && ICPMCurseManager.isCursed(player, ICPMCurse.CANNOT_HOLD_BREATH, false)) {
            if (player.getAir() > BREATH_CAP) {
                player.setAir(BREATH_CAP);
            }
        }

        // 每 10 tick：植物缠绕（需在地面）
        if (tick % 10 == 0 && player.onGround
                && ICPMCurseManager.isCursed(player, ICPMCurse.ENTANGLEMENT, true)) {
            BlockPos pos = player.getPosition();
            Block feet = player.world.getBlockState(pos).getBlock();
            Block below = player.world.getBlockState(pos.down()).getBlock();
            boolean vine = feet == Blocks.VINE || below == Blocks.VINE;
            boolean plants = isReplaceablePlant(feet) || isReplaceablePlant(below);
            if (vine || plants) {
                int amp = vine ? ENTANGLEMENT_VINE_AMP : ENTANGLEMENT_PLANT_AMP;
                player.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 25, amp, true, false));
            }
        }

        // 每 40 tick：末影人敌视 —— 附近末影人 1/3 概率锁定玩家
        if (tick % 40 == 0 && ICPMCurseManager.isCursed(player, ICPMCurse.ENDERMEN_AGGRO, true)) {
            AxisAlignedBB box = new AxisAlignedBB(player.getPosition()).grow(ENDERMEN_RANGE);  // 1.12.2 叫 grow（1.14+ 才叫 expand）
            for (EntityEnderman ender : player.world.getEntitiesWithinAABB(EntityEnderman.class, box)) {
                if (ender.isEntityAlive() && ender.getAttackTarget() == null
                        && ender.getRNG().nextInt(3) == 0) {
                    ender.setAttackTarget(player);
                }
            }
        }
    }

    /** 1.12.2 无 replaceable_plants 标签，按可被植物生长替代的方块集合近似 */
    private static boolean isReplaceablePlant(Block block) {
        return block == Blocks.TALLGRASS
                || block == Blocks.YELLOW_FLOWER
                || block == Blocks.RED_FLOWER
                || block == Blocks.DEADBUSH
                || block == Blocks.SNOW_LAYER;
    }
}
