package com.abyssalrpg.client.hud;

import com.abyssalrpg.client.WezaemonArenaClientState;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/**
 * Subtle moonlit HUD status indicator for the canon **Tombguard's Oath: Stats Equalized**
 * field active inside Wezaemon's `34-block` cherry blossom barrier.
 */
public final class TombguardOathHudRenderer {
    private static float fadeAlpha = 0.0F;

    private TombguardOathHudRenderer() {}

    public static void render(GuiGraphics g, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) {
            fadeAlpha = 0.0F;
            return;
        }

        boolean active = WezaemonArenaClientState.isEqualizerActive();
        fadeAlpha = Mth.lerp(0.16F, fadeAlpha, active ? 1.0F : 0.0F);
        if (fadeAlpha < 0.02F) {
            return;
        }

        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(true);
        float time = (mc.level.getGameTime() % 24000L) + partialTick;
        float pulse = 0.5F + 0.5F * Mth.sin(time * 0.14F);

        Font font = mc.font;
        String title = "Tombguard's Oath: Stats Equalized";
        String sub = "HP 40 · ARM 14 · SPD +15% · NO FLIGHT";

        int x = 10;
        int y = 10;
        int iconAreaW = 22;
        int titleW = Math.round(font.width(title) * 0.78F);
        int subW = Math.round(font.width(sub) * 0.66F);
        int panelW = iconAreaW + Math.max(titleW, subW) + 12;
        int panelH = 26;

        int bgTop = withAlpha(0x0B1320, fadeAlpha * 0.82F);
        int bgBot = withAlpha(0x111E30, fadeAlpha * 0.86F);
        int borderCol = withAlpha(lerpRgb(0x66C7C2, 0x99FFF5, pulse), fadeAlpha * 0.88F);
        int accentCol = withAlpha(lerpRgb(0x88D9C8, 0x52F6FF, pulse), fadeAlpha * 0.95F);

        // Panel backdrop + subtle cyan-mint moonlit frame
        g.fillGradient(x, y, x + panelW, y + panelH, bgTop, bgBot);
        g.renderOutline(x, y, panelW, panelH, borderCol);
        g.fill(x + 1, y + 1, x + 3, y + panelH - 1, accentCol);

        // Minimalist Balance Scale Emblem (Tombguard's Oath crest)
        int icx = x + 13;
        int icy = y + 13;
        int iconCore = withAlpha(0xE8FFFF, fadeAlpha);
        int iconGlow = withAlpha(lerpRgb(0x88D9C8, 0x52F6FF, pulse), fadeAlpha);
        // Vertical pillar & base
        g.fill(icx, icy - 6, icx + 1, icy + 5, iconCore);
        g.fill(icx - 3, icy + 5, icx + 4, icy + 6, iconGlow);
        // Horizontal balance beam & apex diamond
        g.fill(icx - 5, icy - 4, icx + 6, icy - 3, iconGlow);
        g.fill(icx - 1, icy - 7, icx + 2, icy - 5, iconCore);
        // Left & right equalized scale pans
        g.fill(icx - 5, icy - 3, icx - 4, icy + 1, iconGlow);
        g.fill(icx + 5, icy - 3, icx + 6, icy + 1, iconGlow);
        g.fill(icx - 7, icy + 1, icx - 2, icy + 2, iconCore);
        g.fill(icx + 3, icy + 1, icx + 8, icy + 2, iconCore);

        // Crisp title & compact stat normalization readout
        int textX = x + iconAreaW + 4;
        int titleCol = withAlpha(lerpRgb(0xDDFBFF, 0xFFFFFF, pulse * 0.5F), fadeAlpha);
        int subCol = withAlpha(0x93D9D6, fadeAlpha * 0.92F);

        drawScaled(g, font, title, textX, y + 4.5F, 0.78F, titleCol);
        drawScaled(g, font, sub, textX, y + 15.0F, 0.66F, subCol);
    }

    private static void drawScaled(GuiGraphics g, Font font, String text, float x, float y, float scale, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(font, text, 0, 0, color, true);
        g.pose().popPose();
    }

    private static int withAlpha(int rgb, float alpha) {
        int a = Mth.clamp(Math.round(alpha * 255.0F), 0, 255);
        return (a << 24) | (rgb & 0x00FFFFFF);
    }

    private static int lerpRgb(int c1, int c2, float t) {
        t = Mth.clamp(t, 0.0F, 1.0F);
        int r = (int) Mth.lerp(t, (c1 >> 16) & 0xFF, (c2 >> 16) & 0xFF);
        int g = (int) Mth.lerp(t, (c1 >> 8) & 0xFF, (c2 >> 8) & 0xFF);
        int b = (int) Mth.lerp(t, c1 & 0xFF, c2 & 0xFF);
        return (r << 16) | (g << 8) | b;
    }
}
