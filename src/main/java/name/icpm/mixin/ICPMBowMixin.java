package name.icpm.mixin;

import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow.PickupStatus;
import net.minecraft.init.Enchantments;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.World;
import net.minecraftforge.event.ForgeEventFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import name.icpm.feature.arrow.EntityMITEArrow;
import name.icpm.feature.arrow.ICPMArrows;
import name.icpm.feature.enchantment.ICPMEnchantments;

/**
 * R196 {@code ItemBow.java:50-108} 的 1.12.2 落地：拉弓满力 tick、力度公式、箭种与射出。
 *
 * <p>仅在服务端且玩家持仓为 MITE 十种箭之一时接管，其余弹药（原版箭 / 药箭 / 光灵箭）
 * 仍走原版流程，避免破坏 1.12.2 平台内容。客户端不 cancel，继续播放拉弓音效。</p>
 *
 * <ul>
 *   <li>{@code :50-60} {@code getTicksForMaxPull = 20 - 2*quickness_level}、
 *       {@code fraction = min(ticks/ticksForMaxPull, 1)}、{@code (f*f + 2f)/3}；</li>
 *   <li>{@code :84} 射出 {@code EntityMITEArrow}（初速 {@code fraction * 2.0f * 1.5f = fraction * 3.0f}，
 *       与 1.12.2 原版一致）；</li>
 *   <li>{@code :86-97} 满拉暴击、力量/冲击/火焰附魔；</li>
 *   <li>{@code :98-107} 消耗 1 耐久、{@code random.bow} 音效、非创造消耗 1 支箭、生成实体。</li>
 * </ul>
 */
@Mixin(ItemBow.class)
public abstract class ICPMBowMixin {

    /**
     * R196 {@code InventoryPlayer.getReadiedArrow()}：取背包中第一支 MITE 箭。
     * 不影子化 1.12.2 的 {@code findAmmo}（Forge 新增方法，SRG 名不稳定）。
     */
    private static ItemStack findMiteAmmo(EntityPlayer player) {
        for (ItemStack stack : player.inventory.mainInventory) {
            if (!stack.isEmpty() && ICPMArrows.getType(stack.getItem()) != null) {
                return stack;
            }
        }
        for (ItemStack stack : player.inventory.offHandInventory) {
            if (!stack.isEmpty() && ICPMArrows.getType(stack.getItem()) != null) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * R196 {@code ItemBow.java:45}：木弓耐久 32（秘银 128 / 古金属 64 由各自子类构造器覆盖）。
     * 1.12.2 原版弓耐久 384，故统一在构造尾部改成 R196 值。
     */
    @Inject(method = "<init>", at = @At("RETURN"))
    private void icpm$bowDurability(CallbackInfo ci) {
        ((ItemBow) (Object) this).setMaxDamage(32);
    }

    @Inject(method = "onPlayerStoppedUsing(Lnet/minecraft/item/ItemStack;Lnet/minecraft/world/World;Lnet/minecraft/entity/EntityLivingBase;I)V",
            at = @At("HEAD"), cancellable = true)
    private void icpm$releaseMiteArrow(ItemStack bow, World world, EntityLivingBase shooter,
                                       int remainingUseTicks, CallbackInfo ci) {
        if (world.isRemote || !(shooter instanceof EntityPlayer)) {
            return;
        }
        EntityPlayer player = (EntityPlayer) shooter;
        ItemStack ammo = findMiteAmmo(player);
        boolean infinite = player.capabilities.isCreativeMode
                || EnchantmentHelper.getEnchantmentLevel(Enchantments.INFINITY, bow) > 0;
        int charge = 72000 - remainingUseTicks; // R196 ItemBow.getMaxItemUseDuration = 72000
        charge = ForgeEventFactory.onArrowLoose(bow, world, player, charge, !ammo.isEmpty() || infinite);
        if (charge < 0) {
            ci.cancel();
            return;
        }
        ItemStack ammoStack;
        if (!ammo.isEmpty()) {
            ammoStack = ammo;
        } else if (infinite) {
            // R196 ItemBow.java:128-130：创造模式无箭时默认搭燧石箭
            ammoStack = new ItemStack(ICPMArrows.FLINT);
        } else {
            ci.cancel();
            return;
        }
        ICPMArrows.Type type = ICPMArrows.getType(ammoStack.getItem());
        if (type == null) {
            return; // 非 MITE 箭：交回原版处理
        }

        int ticksForMaxPull = 20 - 2 * EnchantmentHelper.getEnchantmentLevel(ICPMEnchantments.QUICKNESS, bow);
        float fraction = Math.min((float) charge / (float) ticksForMaxPull, 1.0F);
        fraction = (fraction * fraction + fraction * 2.0F) / 3.0F;
        if (fraction < 0.1F) {
            ci.cancel();
            return;
        }
        if (fraction > 1.0F) {
            fraction = 1.0F;
        }

        EntityMITEArrow arrow = new EntityMITEArrow(
                world, player, type, fraction * 2.0F, bow.isItemEnchanted());
        if (fraction == 1.0F) {
            arrow.setIsCritical(true);
        }
        int power = EnchantmentHelper.getEnchantmentLevel(Enchantments.POWER, bow);
        if (power > 0) {
            arrow.setDamage(arrow.getDamage() + (double) power * 0.5D + 0.5D);
        }
        int punch = EnchantmentHelper.getEnchantmentLevel(Enchantments.PUNCH, bow);
        if (punch > 0) {
            arrow.setKnockbackStrength(punch);
        }
        if (EnchantmentHelper.getEnchantmentLevel(Enchantments.FLAME, bow) > 0) {
            arrow.setFire(100);
        }
        bow.damageItem(1, player);
        world.playSound(null, player.posX, player.posY, player.posZ,
                SoundEvents.ENTITY_ARROW_SHOOT, SoundCategory.PLAYERS,
                1.0F, 1.0F / (world.rand.nextFloat() * 0.4F + 1.2F) + fraction * 0.5F);
        if (player.capabilities.isCreativeMode) {
            arrow.pickupStatus = PickupStatus.CREATIVE_ONLY;
        } else {
            ammoStack.shrink(1);
            if (ammoStack.isEmpty()) {
                player.inventory.deleteStack(ammoStack);
            }
        }
        world.spawnEntity(arrow);
        player.addStat(StatList.getObjectUseStats(bow.getItem()));
        ci.cancel();
    }
}
