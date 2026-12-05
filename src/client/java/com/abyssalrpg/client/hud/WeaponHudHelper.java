package com.abyssalrpg.client.hud;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

import java.util.Locale;

/**
 * Tiện ích dùng chung để dựng bảng hiển thị chiêu thức gọn bên trái Hotbar
 * đồng nhất phong cách với {@link ExcaliburHudRenderer} & {@link SeaWeaponsHudRenderer}:
 * - Tự né ô tay phụ nếu người chơi để tay phụ bên trái Hotbar.
 * - Tự động co chữ tinh gọn nằm trọn trong khung viền (`panelW`), không bao giờ tràn chữ.
 */
public final class WeaponHudHelper {
    private WeaponHudHelper() {}

    public static int computePanelX(GuiGraphics g, LocalPlayer player, int panelW) {
        int hotbarLeft = g.guiWidth() / 2 - 91;
        boolean offhandOnLeft = !player.getOffhandItem().isEmpty() && player.getMainArm() == HumanoidArm.RIGHT;
        int panelRight = offhandOnLeft ? (hotbarLeft - 33) : (hotbarLeft - 6);
        return Math.max(4, panelRight - panelW);
    }

    public static void drawPill(GuiGraphics g, Font font, int x, int y, int w, int h,
                                String text, int bgArgb, int borderArgb, int textArgb) {
        g.fill(x, y, x + w, y + h, bgArgb);
        g.renderOutline(x, y, w, h, borderArgb);
        drawCenteredScaled(g, font, text, x + w * 0.5F, y + 2.6F, w - 6.0F, 0.65F, textArgb);
    }

    public static void drawRowBar(GuiGraphics g, Font font, int x, int y, int w, String label,
                                  float frac, int textCol, int barBg, int barLo, int barHi) {
        int rawW = Math.max(1, font.width(label));
        float scale = Math.min(0.72F, (float) w / (float) rawW);
        g.pose().pushPose();
        g.pose().translate(x, y, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(font, label, 0, 0, textCol, true);
        g.pose().popPose();

        int barY = y + 8;
        int barH = 3;
        g.fill(x, barY, x + w, barY + barH, barBg);
        int fillW = Mth.clamp(Math.round(w * Mth.clamp(frac, 0.0F, 1.0F)), 0, w);
        if (fillW > 0) {
            if (frac >= 0.99F) {
                g.fillGradient(x, barY, x + fillW, barY + barH, barHi, barLo);
                g.fill(x, barY, x + fillW, barY + 1, 0x99FFFFFF);
            } else {
                g.fill(x, barY, x + fillW, barY + barH, barLo);
            }
        }
    }

    public static void drawCenteredScaled(GuiGraphics g, Font font, String text,
                                          float centerX, float y, float maxWidth, float maxScale, int color) {
        int rawW = Math.max(1, font.width(text));
        float scale = Math.min(maxScale, maxWidth / rawW);
        g.pose().pushPose();
        g.pose().translate(centerX, y, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(font, text, -rawW / 2, 0, color, true);
        g.pose().popPose();
    }

    public static float pulse(long gameTime, float partialTick) {
        float t = (gameTime % 24000L) + partialTick;
        return 0.5F + 0.5F * Mth.sin(t * 0.25F);
    }

    public static String formatSeconds(float ticks) {
        return String.format(Locale.ROOT, "%.1fs", Math.max(0.0F, ticks) / 20.0F);
    }

    public static int lerpArgb(int c1, int c2, float t) {
        t = Mth.clamp(t, 0.0F, 1.0F);
        int a = (int) Mth.lerp(t, (c1 >>> 24) & 0xFF, (c2 >>> 24) & 0xFF);
        int r = (int) Mth.lerp(t, (c1 >> 16) & 0xFF, (c2 >> 16) & 0xFF);
        int gr = (int) Mth.lerp(t, (c1 >> 8) & 0xFF, (c2 >> 8) & 0xFF);
        int b = (int) Mth.lerp(t, c1 & 0xFF, c2 & 0xFF);
        return (a << 24) | (r << 16) | (gr << 8) | b;
    }
}
