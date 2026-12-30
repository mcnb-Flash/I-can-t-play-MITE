package name.icpm.mixin;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import name.icpm.feature.food.ICPMFoodHandler;
import name.icpm.feature.food.ICPMFoodValue;
import name.icpm.feature.food.ICPMFoodValues;
import name.icpm.feature.food.ICPMNutrition;

/**
 * {@code ItemFood} 的两个 R196 口径落点。
 *
 * <p>1. <b>吃掉时</b>：R196 走 {@code player.addFoodValue(item)}
 *    （{@code ItemFood.java:52-61 onItemUseFinish}），其中 satiation 要按玩家糖代谢打折、
 *    还要记胰岛素与蛋白质/脂肪/植化素。1.12.2 原版调用的
 *    {@code foodStats.addStats(this, stack)} 拿不到玩家，所以整段重写，改成
 *    {@link ICPMFoodHandler#addFoodValue}。
 *
 * <p>2. <b>开吃前</b>：R196 的 {@code EntityPlayer.canIngest}（{@code EntityPlayer.java:1877-1908}）
 *    比原版 {@code canEat(boolean)} 严格得多——饱食已满时只接受"纯营养"食物，缺蛋白质/植化素时
 *    对含该类营养的食物放行。原版 {@code canEat} 只看 hunger 有没有满。
 *    {@code isAlwaysEdible()} 的食物 R196 同样直接放行，保持原判。
 *
 * <p><b>重写而非 redirect 的理由</b>：redirect 需要 {@code @Local} 从方法体里捞
 * {@code EntityPlayer} 局部变量，MixinBooter 环境下糖类注入的兼容性不如直接重写稳定；
 * 这段方法体只有「加食物值 / 播放咀嚼音 / onFoodEaten / 统计 / 进度 / 消耗一个」六步，
 * 逐行照抄 1.12.2 原字节码反而更可控。
 */
@Mixin(ItemFood.class)
public abstract class ICPMItemFoodMixin {

    @Shadow(aliases = "field_77852_bZ")
    private boolean alwaysEdible;

    /**
     * 原版 {@code ItemFood.onFoodEaten}（SRG {@code func_77849_c}）。
     *
     * <p>为什么用 @Shadow <b>方法</b> 而不是影子字段 {@code potionId/potionEffectProbability}：
     * 那两个字段在 1.12.2 是 <b>protected</b>，而 Mixin 的字段别名只允许目标字段为 private
     * （{@code MixinPreProcessorStandard.attachFields} 判目标 ACC_PRIVATE），
     * 非 private 直接用别名会在启动时抛 {@code Non-private field cannot be aliased}。
     * 方法侧的这条限制只对 {@code @Overwrite} 生效（{@code attachSpecialMethod} 里由
     * {@code SpecialMethod.isOverwrite} 门控），{@code @Shadow} 方法带别名不受限。
     * 效果：potionId 那套逻辑交回原版跑，本类只接管 R196 改过的生肉两例。
     */
    @Shadow(aliases = "func_77849_c")
    protected void onFoodEaten(ItemStack stack, World worldIn, EntityPlayer player) {
        throw new AssertionError("shadow");
    }

    /**
     * R196 的生肉中毒规则（{@code Item.java:228/230}）：
     * {@code chickenRaw} 与 {@code rottenFlesh} 都是 {@code setPotionEffect(Potion.poison, 20, 0, p)}，
     * 20 是<b>秒</b>（{@code ItemFood.onEaten} 里 {@code potionDuration * 20} 换算成 tick）→ 400 tick。
     *
     * <p>1.12.2 原版给的是 <b>hunger 30 秒</b>，不是中毒。其余食物保持原版（毒土豆/蜘蛛眼
     * 在两边都是 poison 5 秒，天然一致）。
     */
    @Inject(method = "onFoodEaten(Lnet/minecraft/item/ItemStack;Lnet/minecraft/world/World;Lnet/minecraft/entity/player/EntityPlayer;)V",
            at = @At("HEAD"), cancellable = true)
    private void icpm$onFoodEaten(ItemStack stack, World worldIn, EntityPlayer player, CallbackInfo ci) {
        if (worldIn.isRemote) {
            return;
        }
        net.minecraft.item.Item item = stack.getItem();
        net.minecraft.potion.Potion poison = net.minecraft.potion.Potion.getPotionById(19);
        // 只有这两例 R196 与 1.12.2 不同（R196 给 poison 400t，1.12.2 给 hunger 30s）；
        // 其余食物（含蜘蛛眼、河豚、模组食物）R196 与 1.12.2 都是「施加自身配置的效果」，
        // 直接放行给原版，避免用影子字段去读 protected 的 potionId。
        if (item == net.minecraft.init.Items.CHICKEN) {
            if (worldIn.rand.nextFloat() < 0.3f) {
                player.addPotionEffect(new net.minecraft.potion.PotionEffect(poison, 400, 0));
            }
            ci.cancel();
        } else if (item == net.minecraft.init.Items.ROTTEN_FLESH) {
            if (worldIn.rand.nextFloat() < 0.8f) {
                player.addPotionEffect(new net.minecraft.potion.PotionEffect(poison, 400, 0));
            }
            ci.cancel();
        }
    }

    /** 1.12.2 {@code ItemFood.onItemUseFinish} 逐行重写，仅把第一步换成 R196 的 addFoodValue。 */
    @Inject(method = "onItemUseFinish", at = @At("HEAD"), cancellable = true)
    private void icpm$onItemUseFinish(ItemStack stack, World worldIn, EntityLivingBase entityLiving,
                                      CallbackInfoReturnable<ItemStack> cir) {
        if (entityLiving instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) entityLiving;
            ICPMFoodHandler.addFoodValue(player, stack);
            worldIn.playSound(null, player.posX, player.posY, player.posZ,
                    SoundEvents.ENTITY_PLAYER_BURP, SoundCategory.PLAYERS, 0.5F,
                    worldIn.rand.nextFloat() * 0.1F + 0.9F);
            this.onFoodEaten(stack, worldIn, player);
            player.addStat(StatList.getObjectUseStats((ItemFood) (Object) this));
            if (player instanceof EntityPlayerMP) {
                CriteriaTriggers.CONSUME_ITEM.trigger((EntityPlayerMP) player, stack);
            }
        }
        stack.shrink(1);
        cir.setReturnValue(stack);
        cir.cancel();
    }

    /**
     * R196 {@code EntityPlayer.canIngest}（{@code EntityPlayer.java:1861-1875}）接管入口。
     *
     * <p>原版 {@code ItemFood.onItemRightClick} 只有「{@code canEat(alwaysEdible)} ? SUCCESS : FAIL」
     * 一个判定（已用 {@code javap} 核过字节码，无其它分支），所以直接接管整个方法的返回值即可，
     * 不需要 redirect：HEAD 里算出结果后把 {@code setActiveHand} 与返回值一并给出，与原版两条分支逐句对应。
     *
     * <p><b>为什么不 redirect {@code canEat}</b>：redirect 的 handler 拿不到 {@link ItemStack}
     * （鱼类的 meta 决定食物数值），而 HEAD 拿得到。
     *
     * <p><b>创造模式能吃</b>：原版 {@code canEat} 第一条是 {@code !capabilities.disableDamage}，
     * 所以原版创造模式吃不了东西；R196 的 {@code canEatAndDrink} 没有这条，创造模式照吃。
     * 这里按 R196 放开。表外物品（{@code value == null}）仍回落原版判定，避免把其它模组的食物一起改了。
     */
    @Inject(method = "onItemRightClick", at = @At("HEAD"), cancellable = true)
    private void icpm$canIngest(World worldIn, EntityPlayer playerIn, EnumHand handIn,
                                CallbackInfoReturnable<ActionResult<ItemStack>> cir) {
        ItemStack stack = playerIn.getHeldItem(handIn);
        if (stack.isEmpty()) {
            return;
        }
        ICPMFoodValue value = ICPMFoodValues.get(stack);
        boolean allowed = value == null
                ? playerIn.canEat(this.alwaysEdible)          // R196 表外物品：保留原版
                : ICPMNutrition.canIngest(playerIn, value, this.alwaysEdible);
        if (allowed) {
            playerIn.setActiveHand(handIn);
            cir.setReturnValue(new ActionResult<>(EnumActionResult.SUCCESS, stack));
        } else {
            cir.setReturnValue(new ActionResult<>(EnumActionResult.FAIL, stack));
        }
    }
}
