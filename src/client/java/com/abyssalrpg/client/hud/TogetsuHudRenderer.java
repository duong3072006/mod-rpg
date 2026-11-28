package com.abyssalrpg.client.hud;

import com.abyssalrpg.client.TogetsuClientState;
import com.abyssalrpg.client.anim.TogetsuAnimManager;
import com.abyssalrpg.combat.TogetsuCombatHandler;
import com.abyssalrpg.item.TogetsuGlowStyle;
import com.abyssalrpg.item.TogetsuItem;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/**
 * HUD gọn nhẹ cho **Togetsu (Sunraku Style)**:
 * - Dạng Song Kiếm: hiển thị trạng thái Song Kiếm & phím chuyển dạng `[R]`.
 * - Dạng Hợp Thể Song Nguyệt: hiển thị trạng thái sẵn sàng / thời gian hồi tuyệt kỹ **Nguyệt Luân Xoáy Bão (`[RMB]`)**.
 */
public final class TogetsuHudRenderer {
    private TogetsuHudRenderer() {}

    public static void render(GuiGraphics g, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.options.hideGui) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.TOGETSU)) {
            return;
        }

        boolean fused = TogetsuItem.isFused(stack);
        long gameTime = mc.level.getGameTime();
        int vortexRemTicks = TogetsuItem.getVortexCooldownRemainingTicks(stack, gameTime);
        float totalVortexCd = TogetsuCombatHandler.VORTEX_DURATION_TICKS + TogetsuCombatHandler.VORTEX_COOLDOWN_TICKS;
        float barFrac = fused
                ? (vortexRemTicks > 0 ? Mth.clamp(1.0F - (vortexRemTicks / totalVortexCd), 0.0F, 1.0F) : 1.0F)
                : 1.0F;

        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(true);
        float time = (gameTime % 24000L) + partialTick;
        float pulse = 0.5F + 0.5F * Mth.sin(time * 0.25F);

        int screenW = g.guiWidth();
        int screenH = g.guiHeight();
        int hotbarLeft = screenW / 2 - 91;

        int panelW = 104;
        int panelH = 22;
        boolean offhandOnLeft = !player.getOffhandItem().isEmpty() && player.getMainArm() == HumanoidArm.RIGHT;
        int panelRight = offhandOnLeft ? (hotbarLeft - 33) : (hotbarLeft - 6);
        int panelX = Math.max(4, panelRight - panelW);
        int panelY = screenH - panelH;

        int barW = panelW - 8;
        int barH = 4;
        int barX = panelX + 4;
        int barY = panelY + 14;
        Font font = mc.font;

        TogetsuGlowStyle glowStyle = TogetsuItem.getGlowStyle(stack);
        float timeSec = time / 20.0F;
        int priArgb = 0xFF000000 | glowStyle.resolvePrimaryRgb(TogetsuItem.getCustomPrimaryRgb(stack), timeSec);
        int secArgb = 0xFF000000 | glowStyle.resolveSecondaryRgb(TogetsuItem.getCustomSecondaryRgb(stack), timeSec);
        g.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xB80B0D14);
        int borderCol = fused
                ? lerpArgb(priArgb, secArgb, pulse * 0.75F)
                : (0xCC000000 | (priArgb & 0xFFFFFF));
        g.renderOutline(panelX, panelY, panelW, panelH, borderCol);

        String keyName = TogetsuClientState.getFuseKeyDisplayName();
        String label;
        int labelCol;
        if (fused) {
            if (vortexRemTicks > 0) {
                label = "☾ XOÁY BÃO · " + String.format(Locale.ROOT, "%.1fs", vortexRemTicks / 20.0F);
                labelCol = 0xFFA8D8FF;
            } else {
                label = "✦ SONG NGUYỆT · [RMB]";
                labelCol = lerpArgb(0xFF8CE6FF, 0xFFFFFFFF, pulse);
            }
        } else if (TogetsuAnimManager.getGuardBlend(player.getId(), partialTick) > 0.35F) {
            if (TogetsuAnimManager.getAerialGuardBlend(player.getId(), partialTick) > 0.45F) {
                label = "✦ ĐỠ TRÊN KHÔNG";
            } else if (TogetsuAnimManager.getTonfaGuardBlend(player.getId(), partialTick) > 0.45F) {
                label = "✦ ĐỠ TONFA NGƯỢC";
            } else {
                label = "✦ ĐỠ CHỮ THẬP";
            }
            labelCol = lerpArgb(0xFF9BE8FF, 0xFFFFFFFF, pulse);
        } else {
            label = "☾ SONG KIẾM · [" + keyName + "]";
            labelCol = 0xFFE6EEF8;
        }

        int rawTextW = Math.max(1, font.width(label));
        float maxTextW = panelW - 8.0F;
        float textScale = Math.min(0.72F, maxTextW / rawTextW);
        float centerX = panelX + panelW * 0.5F;
        float textY = panelY + 4.0F;

        g.pose().pushPose();
        g.pose().translate(centerX, textY, 0.0F);
        g.pose().scale(textScale, textScale, 1.0F);
        g.drawString(font, label, -rawTextW / 2, 0, labelCol, true);
        g.pose().popPose();

        g.fill(barX, barY, barX + barW, barY + barH, 0xFF141824);
        int fillW = Mth.clamp(Math.round(barW * barFrac), 0, barW);
        if (fillW > 0) {
            int leftCol = fused
                    ? (vortexRemTicks > 0 ? lerpArgb(0xFF3E4C68, priArgb, 0.55F) : secArgb)
                    : lerpArgb(0xFF3E4C68, priArgb, 0.65F);
            int rightCol = fused ? priArgb : 0xFFFFFFFF;
            g.fillGradient(barX, barY, barX + fillW, barY + barH, rightCol, leftCol);
            g.fill(barX, barY, barX + fillW, barY + 1, 0xCCFFFFFF);
        }
    }

    private static int lerpArgb(int c1, int c2, float t) {
        t = Mth.clamp(t, 0.0F, 1.0F);
        int a = (int) Mth.lerp(t, (c1 >>> 24) & 0xFF, (c2 >>> 24) & 0xFF);
        int r = (int) Mth.lerp(t, (c1 >> 16) & 0xFF, (c2 >> 16) & 0xFF);
        int g = (int) Mth.lerp(t, (c1 >> 8) & 0xFF, (c2 >> 8) & 0xFF);
        int b = (int) Mth.lerp(t, c1 & 0xFF, c2 & 0xFF);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
