package name.icpm.client;

import java.util.Random;

import org.lwjgl.opengl.GL11;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.block.material.Material;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import name.icpm.feature.armor.ICPMArmorValueHooks;
import name.icpm.feature.food.ICPMNutrition;

/**
 * R196 的玩家状态条（护甲 / 血量 / 饱食度 / 坐骑血 / 空气），逐行复刻
 * {@code GuiIngame.java:533-697 func_110327_a(int width, int height)}。
 *
 * <p><b>为什么必须整体覆盖而不是补画</b>：1.12.2 原版/Forge 的这一组条与 MITE 不是同一套数值口径：
 * <ul>
 *   <li>护甲条：R196 画 {@code getTotalProtection(null)}（线性减伤点数，含附魔与抗性药水），
 *       1.12.2 画 {@code getTotalArmorValue()}（每点护甲值 2 分）；</li>
 *   <li>血量条：R196 行数 {@code ceil((maxHealth+absorption)/20)}，行距
 *       {@code max(10-(rows-2),3)}，空槽只画到 {@code maxHealth/2}；
 *       1.12.2 是固定两行、空槽画满；</li>
 *   <li>饱食度条：R196 空槽数 = {@code getNutritionLimit()/2}
 *       （{@code FoodStats.java:190-192}，随经验等级 6..20 → 3..10 格），
 *       填充取 {@code nutrition}；1.12.2 恒为 10 格鸡腿、取 {@code foodLevel}。</li>
 * </ul>
 * 所以这里用 {@link RenderGameOverlayEvent.Pre} 取消 Forge 的 ARMOR / HEALTH / FOOD /
 * HEALTHMOUNT / AIR 五个元素，再在 {@code Post(ALL)} 里按 R196 的单一坐标系一次画完。
 *
 * <p><b>判决源</b>：{@code GuiIngame.java:533-697}；营养上限 {@code FoodStats.java:190-192}；
 * 护甲总量 {@code EntityLivingBase.java:1060-1083}；饥饿判定 {@code EntityPlayer.java:1841-1843}。
 *
 * <p><b>载体差异（记录口径，不是取舍）</b>：
 * <ol>
 *   <li>R196 的 {@code prevHealth} 是 {@code EntityLivingBase} 每 tick 记的上一 tick 血量，
 *       1.12.2 该类没有这个字段（{@code javap -p} 实证）。这里按
 *       {@code GuiIngame.getUpdateCounter()} 的变化在 tick 边界自存一份，语义等价。</li>
 *   <li>R196 的 {@code updateCounter} 是 {@code GuiIngame} 私有帧计数，1.12.2 由
 *       {@code getUpdateCounter()} 暴露，直接取用。</li>
 *   <li>R196 在 {@code renderGameOverlay} 中段画这组条，1.12.2 的 {@code Post(ALL)} 在末尾；
 *       两者都不与其它 HUD 文本争位置（状态条固定在 {@code height-39} 一线）。</li>
 *   <li>{@code drawTexturedModalRect} 的 {@code zLevel} 在 1.12.2 是 {@code Gui} 的 protected
 *       字段且会被其它 HUD 元素改动，这里自带 blit 固定 R196 的 {@code zLevel=-90}，
 *       避免依赖当前状态。</li>
 *   <li>1.12.2 的 {@code GuiIngameForge} 用 {@code left_height/right_height} 给后续 mod 堆叠，
 *       取消五个元素后这两个值不再增长；这是覆盖渲染的必然结果，状态条本身按 R196 固定坐标。</li>
 * </ol>
 */
@SideOnly(Side.CLIENT)
public final class ICPMR196Hud {

    /** R196 {@code GuiIngame.rand}，每次绘制前 {@code setSeed(updateCounter * 312871)}。 */
    private static final Random RAND = new Random();

    private static int lastCounter = Integer.MIN_VALUE;
    private static float lastHealth;
    private static float healthLastTick;
    private static boolean firstDrawLogged;

    private ICPMR196Hud() {
    }

    /**
     * 取消 Forge 的五个条，让 {@link #onPost} 的 R196 版本成为唯一一套。
     * {@code javap -c GuiIngameForge} 实证：每个 {@code renderXxx} 开头取 {@code pre(X)}，
     * 返回值（= {@code EventBus.post} 的 {@code isCanceled()}）为 true 就直接 return。
     */
    @SubscribeEvent
    public static void onPre(RenderGameOverlayEvent.Pre event) {
        switch (event.getType()) {
            case ARMOR:
            case HEALTH:
            case FOOD:
            case HEALTHMOUNT:
            case AIR:
                event.setCanceled(true);
                break;
            default:
                break;
        }
    }

    /** {@code GuiIngameForge.renderGameOverlay} 末尾的 {@code post(ALL)}。 */
    @SubscribeEvent
    public static void onPost(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null || mc.world == null || mc.gameSettings.hideGUI) {
            return;
        }
        // R196 GuiIngame.java:194-196 / 1.12.2 GuiIngameForge 字节码 310-333：同一个闸门
        if (mc.playerController == null || !mc.playerController.shouldDrawHUD()
                || !(mc.getRenderViewEntity() instanceof EntityPlayer)) {
            return;
        }
        render(mc, event.getResolution().getScaledWidth(),
                event.getResolution().getScaledHeight());
    }

    // ---------------------------------------------------------------- 主体

    private static void render(Minecraft mc, int width, int height) {
        EntityPlayer player = mc.player;
        int counter = mc.ingameGUI.getUpdateCounter();
        // 1.12.2 没有 EntityLivingBase.prevHealth，按 tick 边界自存一份（见类注释）
        if (counter != lastCounter) {
            healthLastTick = lastHealth;
            lastHealth = player.getHealth();
            lastCounter = counter;
        }

        // GuiIngame.java:540-565
        boolean blink = player.hurtResistantTime / 3 % 2 == 1;
        if (player.hurtResistantTime < 10) {
            blink = false;
        }
        int health = MathHelper.ceil(player.getHealth());
        int prevHealth = MathHelper.ceil(healthLastTick);
        RAND.setSeed(counter * 312871);

        int nutrition = ICPMNutrition.getNutrition(player);
        int nutritionLimit = ICPMNutrition.getNutritionLimit(player);
        int left = width / 2 - 91;
        int right = width / 2 + 91;
        int bottom = height - 39;
        float maxHealth = (float) player.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH)
                .getAttributeValue();
        float absorption = player.getAbsorptionAmount();
        int rows = MathHelper.ceil((maxHealth + absorption) / 2.0F / 10.0F);
        int rowSpacing = Math.max(10 - (rows - 2), 3);
        int armorY = bottom - (rows - 1) * rowSpacing - 10;
        float absorptionLeft = absorption;

        // GuiIngame.java:560：护甲条读的是 R196 线性减伤总量，damage_source 传 null
        float totalProtection = ICPMArmorValueHooks.getTotalProtection(player, null);
        int protection = MathHelper.ceil(totalProtection);
        int regenHeart = -1;
        if (player.isPotionActive(MobEffects.REGENERATION)) {
            regenHeart = counter % MathHelper.ceil(maxHealth + 5.0F);
        }
        boolean wearingArmor = isWearingArmor(player);

        // 一次性运行期证据：证明 Post(ALL) 真的走到、且 R196 的动态槽数/护甲总量生效。
        // 只有日志能区分「Pre 取消了原版但我们的 Post 没被调用」这种静默空白 HUD。
        if (!firstDrawLogged) {
            firstDrawLogged = true;
            name.icpm.ICPM.LOGGER.info("[ICPM] [R196HUD] 首次绘制 w=" + width + " h=" + height
                    + " rows=" + rows + " nutrition=" + nutrition + "/" + nutritionLimit
                    + " protection=" + protection + " health=" + health);
        }

        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableLighting();
        // Post(ALL) 之前的聊天框 / 玩家列表可能动过纹理开关，显式恢复
        GlStateManager.enableTexture2D();
        mc.getTextureManager().bindTexture(Gui.ICONS);

        // GuiIngame.java:566-578 armor
        for (int i = 0; i < 10; ++i) {
            if (!(totalProtection > 0.0F) && !wearingArmor) {
                continue;
            }
            int x = left + i * 8;
            if (i * 2 + 1 < protection) {
                blit(x, armorY, 34, 9, 9, 9);
            } else if (i * 2 + 1 == protection) {
                blit(x, armorY, 25, 9, 9, 9);
            } else {
                blit(x, armorY, 16, 9, 9, 9);
            }
        }

        // GuiIngame.java:579-629 health
        int hardcoreRow = mc.world.getWorldInfo().isHardcoreModeEnabled() ? 5 : 0;
        for (int i = MathHelper.ceil((maxHealth + absorption) / 2.0F) - 1; i >= 0; --i) {
            int iconU = 16;
            if (player.isPotionActive(MobEffects.POISON)) {
                iconU += 36;
            } else if (player.isPotionActive(MobEffects.WITHER)) {
                iconU += 72;
            }
            int blinkOffset = blink ? 1 : 0;
            int row = MathHelper.ceil((float) (i + 1) / 10.0F) - 1;
            int x = left + i % 10 * 8;
            int y = bottom - row * rowSpacing;
            if (health <= 4) {
                y += RAND.nextInt(2);
            }
            if (i == regenHeart) {
                y -= 2;
            }
            int v = 9 * hardcoreRow;
            if ((float) i < player.getMaxHealth() / 2.0F) {
                blit(x, y, 16 + blinkOffset * 9, v, 9, 9);
            }
            if (blink) {
                if (i * 2 + 1 < prevHealth) {
                    blit(x, y, iconU + 54, v, 9, 9);
                }
                if (i * 2 + 1 == prevHealth) {
                    blit(x, y, iconU + 63, v, 9, 9);
                }
            }
            if (absorptionLeft > 0.0F) {
                if (absorptionLeft == absorption && absorption % 2.0F == 1.0F) {
                    blit(x, y, iconU + 153, v, 9, 9);
                } else {
                    blit(x, y, iconU + 144, v, 9, 9);
                }
                absorptionLeft -= 2.0F;
                continue;
            }
            if (i * 2 + 1 < health) {
                blit(x, y, iconU + 36, v, 9, 9);
            }
            if (i * 2 + 1 == health) {
                blit(x, y, iconU + 45, v, 9, 9);
            }
        }

        // GuiIngame.java:630-682 food / mount health
        Entity riding = player.getRidingEntity();
        if (riding == null || riding instanceof EntityBoat) {
            boolean hungerPotion = player.isPotionActive(MobEffects.HUNGER);
            boolean hungry = ICPMNutrition.isHungry(player);
            for (int i = 0; i < 10; ++i) {
                int y = bottom;
                int iconU = 16;
                int emptyOffset = 0;
                if (hungerPotion) {
                    iconU += 36;
                    emptyOffset = 13;
                }
                // R196 isHungry() = satiation == 0；闪烁周期 nutrition*3+1
                if (hungry && counter % (nutrition * 3 + 1) == 0) {
                    y = bottom + (RAND.nextInt(3) - 1);
                }
                int x = right - i * 8 - 9;
                if (i < nutritionLimit / 2) {
                    blit(x, y, 16 + emptyOffset * 9, 27, 9, 9);
                }
                if (i * 2 + 1 < nutrition) {
                    blit(x, y, iconU + 36, 27, 9, 9);
                }
                if (i * 2 + 1 == nutrition) {
                    blit(x, y, iconU + 45, 27, 9, 9);
                }
            }
        } else if (riding instanceof EntityLivingBase) {
            EntityLivingBase mount = (EntityLivingBase) riding;
            int mountHealth = (int) Math.ceil(mount.getHealth());
            float mountMax = mount.getMaxHealth();
            int hearts = (int) (mountMax + 0.5F) / 2;
            if (hearts > 30) {
                hearts = 30;
            }
            int y = bottom;
            int base = 0;
            while (hearts > 0) {
                int inRow = Math.min(hearts, 10);
                hearts -= inRow;
                for (int i = 0; i < inRow; ++i) {
                    int x = right - i * 8 - 9;
                    blit(x, y, 52, 9, 9, 9);
                    if (i * 2 + 1 + base < mountHealth) {
                        blit(x, y, 52 + 36, 9, 9, 9);
                    }
                    if (i * 2 + 1 + base == mountHealth) {
                        blit(x, y, 52 + 45, 9, 9, 9);
                    }
                }
                y -= 10;
                base += 20;
            }
        }

        // GuiIngame.java:683-695 air
        if (player.isInsideOfMaterial(Material.WATER)) {
            int air = player.getAir();
            int full = MathHelper.ceil((double) (air - 2) * 10.0D / 300.0D);
            int partial = MathHelper.ceil((double) air * 10.0D / 300.0D) - full;
            for (int i = 0; i < full + partial; ++i) {
                blit(right - i * 8 - 9, armorY, i < full ? 16 : 25, 18, 9, 9);
            }
        }

        GlStateManager.disableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** R196 {@code EntityLivingBase.java:1051-1059 isWearingArmor}。 */
    private static boolean isWearingArmor(EntityPlayer player) {
        for (EntityEquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = player.getItemStackFromSlot(slot);
            if (!stack.isEmpty() && stack.getItem() instanceof ItemArmor) {
                return true;
            }
        }
        return false;
    }

    private static final EntityEquipmentSlot[] ARMOR_SLOTS = {
            EntityEquipmentSlot.HEAD, EntityEquipmentSlot.CHEST,
            EntityEquipmentSlot.LEGS, EntityEquipmentSlot.FEET
    };

    /**
     * 等价于 R196 / 1.12.2 的 {@code Gui.drawTexturedModalRect(int,int,int,int,int,int)}，
     * 但把 {@code zLevel} 固定为 -90（{@code GuiIngame.java:177}），不受其它 HUD 元素影响。
     */
    private static void blit(int x, int y, int u, int v, int w, int h) {
        float f = 1.0F / 256.0F;
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        buffer.pos((double) x, (double) (y + h), -90.0D)
                .tex((double) (u * f), (double) ((v + h) * f)).endVertex();
        buffer.pos((double) (x + w), (double) (y + h), -90.0D)
                .tex((double) ((u + w) * f), (double) ((v + h) * f)).endVertex();
        buffer.pos((double) (x + w), (double) y, -90.0D)
                .tex((double) ((u + w) * f), (double) (v * f)).endVertex();
        buffer.pos((double) x, (double) y, -90.0D)
                .tex((double) (u * f), (double) (v * f)).endVertex();
        tessellator.draw();
    }
}
