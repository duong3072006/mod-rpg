package com.abyssalrpg.client.cinematic;

import com.abyssalrpg.client.cinematic.SkillCutsceneDefinition.CameraFrame;
import com.abyssalrpg.util.SmoothAnimMath;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * Zero-Allocation Pure `GuiGraphics` Cinematic HUD Overlay (registered via Fabric `HudRenderCallback`):
 *  - Smooth `11%` top & bottom cinema **Letterbox Bars** (`4 ticks` slide-in, `6 ticks` slide-out).
 *  - **Frost Vignette** (`#4FD8FF`, max alpha `0.28`) around the 4 outer edges/corners + peripheral white-cyan **Speedlines**
 *    during camera sweeps (never obstructing the center focal zone!).
 *  - Crisp slanted Xianxia **Skill Banner** (`Ticks 9 -> 26`) above the bottom letterbox bar with sweeping sword-light streak,
 *    glowing main title `「 VẠN KIẾM QUY TÔNG 」`, and subtle subtitle `Hàn Băng Kiếm Trận · Ngự Kiếm Quy Nhất`.
 */
public final class SkillCutsceneHudOverlay {
    private static final int SPEEDLINE_COUNT = 18;

    private SkillCutsceneHudOverlay() {}

    public static void render(GuiGraphics g, DeltaTracker deltaTracker) {
        if (!SkillCutsceneManager.isActive()) return;
        SkillCutsceneDefinition def = SkillCutsceneManager.getActiveDefinition();
        if (def == null) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;

        float pt = deltaTracker.getGameTimeDeltaPartialTick(true);
        float exactTime = SkillCutsceneManager.getExactTime(pt);
        int dur = SkillCutsceneManager.getDurationTicks();
        CameraFrame frame = SkillCutsceneManager.getLastFrame();

        int w = g.guiWidth();
        int h = g.guiHeight();
        if (w <= 0 || h <= 0) return;

        // 1. Cinema Envelope (Letterbox: 6 ticks slide-in, hold across 5s cutscene, 8 ticks slide-out!)
        float inTicks = dur >= 60 ? 6.0F : 4.0F;
        float outTicks = dur >= 60 ? 8.0F : 6.0F;
        float inFrac = SmoothAnimMath.easeOutCubic(Mth.clamp(exactTime / inTicks, 0.0F, 1.0F));
        float outFrac = exactTime > (dur - outTicks)
                ? 1.0F - SmoothAnimMath.easeInOutCubic(Mth.clamp((exactTime - (dur - outTicks)) / outTicks, 0.0F, 1.0F))
                : 1.0F;
        float barEnv = inFrac * outFrac;
        int maxBarH = Math.max(14, Math.round(h * 0.11F));
        int barH = Math.round(maxBarH * barEnv);

        int accentRgb = def.accentRgb & 0xFFFFFF;
        int brightRgb = def.brightAccentRgb & 0xFFFFFF;

        // 2. Frost Vignette (translucent #4FD8FF max alpha 0.28 around 4 screen margins, clear center!)
        float vigAlpha = 0.28F * barEnv;
        int vigA = Mth.clamp(Math.round(vigAlpha * 255.0F), 0, 72);
        if (vigA > 2) {
            int vigCol = (vigA << 24) | accentRgb;
            int vigZero = accentRgb; // alpha = 0
            int edgeV = Math.max(24, h / 5);
            int edgeH = Math.max(30, w / 6);

            // Top & bottom frost atmosphere glow right beneath the cinema bars
            g.fillGradient(0, barH, w, barH + edgeV, vigCol, vigZero);
            g.fillGradient(0, h - barH - edgeV, w, h - barH, vigZero, vigCol);

            // 4-corner soft frost framing strips (left & right peripheral margins)
            int steps = 6;
            for (int i = 0; i < steps; i++) {
                float f = 1.0F - (i / (float) steps);
                int sa = Math.round(vigA * f * f * 0.85F);
                if (sa <= 1) continue;
                int sc = (sa << 24) | accentRgb;
                int x0 = (edgeH * i) / steps;
                int x1 = (edgeH * (i + 1)) / steps;
                g.fill(x0, barH, x1, h - barH, sc);
                g.fill(w - x1, barH, w - x0, h - barH, sc);
            }
        }

        // 3. Peripheral Frost Speedlines during camera sweeps (outer left/right edges only, center 100% open!)
        if (frame.speedlineStrength > 0.03F && barEnv > 0.15F) {
            renderPeripheralSpeedlines(g, w, h, barH, exactTime, frame.speedlineStrength * barEnv, accentRgb, brightRgb);
        }

        // 4. Brief Crisp Ice-Cyan Command Flash at Tick 23 (`Shot 3`)
        if (frame.flashAlpha > 0.01F) {
            int fa = Mth.clamp(Math.round(frame.flashAlpha * 255.0F), 0, 70);
            g.fill(0, 0, w, h, (fa << 24) | brightRgb);
        }

        // 5. Cinema Letterbox Bars (11% top & bottom) + hairline luminous frost border
        if (barH > 0) {
            g.fill(0, 0, w, barH, 0xFF000000);
            g.fill(0, h - barH, w, h, 0xFF000000);
            int lineA = Mth.clamp(Math.round(135.0F * barEnv), 0, 150);
            int lineCol = (lineA << 24) | accentRgb;
            g.fill(0, barH, w, barH + 1, lineCol);
            g.fill(0, h - barH - 1, w, h - barH, lineCol);
        }

        // 6. Xianxia Skill Banner (`Ticks 9 -> 26`, bottom-left cleanly above lower letterbox bar!)
        if (exactTime >= def.bannerStartTick && exactTime <= def.bannerEndTick) {
            renderSkillBanner(g, mc.font, w, h, barH, exactTime, def);
        }
    }

    private static void renderPeripheralSpeedlines(GuiGraphics g, int w, int h, int barH,
                                                   float exactTime, float strength,
                                                   int accentRgb, int brightRgb) {
        int innerH = Math.max(1, h - barH * 2);
        int maxLineLen = Math.max(24, Math.round(w * 0.16F));
        for (int i = 0; i < SPEEDLINE_COUNT; i++) {
            // Deterministic pseudo-random Y & phase per streak (zero allocations!)
            int hash = (i * 0x9E3779B9) ^ 0x5A17;
            float yFrac = ((hash >>> 8) & 255) / 255.0F;
            int y = barH + 6 + Math.round(yFrac * Math.max(1, innerH - 12));
            boolean rightSide = (i & 1) == 1;

            float speed = 0.24F + (((hash >>> 16) & 63) / 63.0F) * 0.22F;
            float phase = (exactTime * speed + (hash & 255) / 255.0F) % 1.0F;
            float pulse = Mth.sin(phase * Mth.PI);
            int alpha = Mth.clamp(Math.round(strength * pulse * 155.0F), 0, 175);
            if (alpha <= 6) continue;

            int len = Math.round(maxLineLen * (0.45F + 0.55F * pulse));
            int col = (alpha << 24) | ((i % 3 == 0) ? brightRgb : accentRgb);
            int thickness = (i % 4 == 0) ? 2 : 1;

            if (!rightSide) {
                int xStart = Math.round((phase - 0.18F) * maxLineLen * 0.6F);
                g.fill(Math.max(0, xStart), y, Math.max(0, xStart + len), y + thickness, col);
            } else {
                int xEnd = w - Math.round((phase - 0.18F) * maxLineLen * 0.6F);
                g.fill(Math.min(w, xEnd - len), y, Math.min(w, xEnd), y + thickness, col);
            }
        }
    }

    private static void renderSkillBanner(GuiGraphics g, Font font, int w, int h, int barH,
                                          float exactTime, SkillCutsceneDefinition def) {
        float localT = exactTime - def.bannerStartTick;
        float totalBannerDur = Math.max(1.0F, def.bannerEndTick - def.bannerStartTick);

        float slideIn = SmoothAnimMath.easeOutQuart(Mth.clamp(localT / 3.5F, 0.0F, 1.0F));
        float fadeOut = exactTime > (def.bannerEndTick - 3.5F)
                ? 1.0F - SmoothAnimMath.easeInOutCubic(Mth.clamp((exactTime - (def.bannerEndTick - 3.5F)) / 3.5F, 0.0F, 1.0F))
                : 1.0F;
        float alpha = slideIn * fadeOut;
        if (alpha <= 0.02F) return;

        float titleScale = 1.42F;
        int titleW = Math.round(font.width(def.bannerTitle) * titleScale);
        int subW = font.width(def.bannerSubtitle);
        int contentW = Math.max(titleW, subW);
        int ribbonW = contentW + 46;
        int ribbonH = 38;

        int slideOffsetX = Math.round((1.0F - slideIn) * -72.0F);
        int baseX = 16 + slideOffsetX;
        int baseY = h - barH - ribbonH - 10;

        // 1. Slanted dark ink-ice ribbon (stepped parallelogram with clean diagonal sword-cut right edge!)
        int bgAlpha = Mth.clamp(Math.round(alpha * 192.0F), 0, 210);
        int bgCol = (bgAlpha << 24) | 0x07131E;
        int frostTrimAlpha = Mth.clamp(Math.round(alpha * 225.0F), 0, 240);
        int frostTrimCol = (frostTrimAlpha << 24) | 0x6CE5FF;
        int frostSoftCol = (Mth.clamp(Math.round(alpha * 88.0F), 0, 110) << 24) | 0x4FD8FF;

        for (int row = 0; row < ribbonH; row++) {
            int slant = (ribbonH - row) / 2; // Crisp diagonal slash cut on right edge!
            int rx0 = Math.max(0, baseX - (row / 6));
            int rx1 = baseX + ribbonW - slant;
            if (rx1 > rx0) {
                g.fill(rx0, baseY + row, rx1, baseY + row + 1, bgCol);
            }
        }
        // Subtle inner icy sheen band along upper half of ink scroll
        g.fill(Math.max(0, baseX), baseY + 1, baseX + ribbonW - (ribbonH / 2), baseY + 3, frostSoftCol);
        // Vertical glowing frost-cyan accent pillar on left edge
        g.fill(Math.max(0, baseX - 3), baseY, Math.max(0, baseX), baseY + ribbonH, frostTrimCol);
        // Razor-sharp cyan underline beneath main title
        int divY = baseY + 22;
        int divW = Math.round((ribbonW - 22) * slideIn);
        g.fill(baseX + 8, divY, baseX + 8 + divW, divY + 1, frostTrimCol);

        // 2. Gleaming horizontal Sword-Light Streak sweeping across the banner on reveal (`localT 0.5 -> 7.0`)!
        if (localT >= 0.5F && localT <= 7.5F) {
            float sf = (localT - 0.5F) / 7.0F;
            float sEase = SmoothAnimMath.easeOutCubic(sf);
            int streakLen = 68;
            int sx = baseX - 10 + Math.round(sEase * (ribbonW + 30));
            int streakA = Mth.clamp(Math.round((1.0F - sf) * alpha * 230.0F), 0, 245);
            int streakCore = (streakA << 24) | 0xFFFFFF;
            int streakGlow = ((streakA / 2) << 24) | 0x6CE5FF;
            g.fill(sx - streakLen, divY - 1, sx, divY + 2, streakGlow);
            g.fill(sx - (streakLen / 2), divY, sx + 4, divY + 1, streakCore);
        }

        // 3. Main Xianxia Skill Title (1.42x crisp glowing ice-white with cyan aura shadow & subtle expansion!)
        int textA = Mth.clamp(Math.round(alpha * 255.0F), 4, 255);
        int glowA = Mth.clamp(Math.round(alpha * 145.0F), 4, 200);
        int mainColor = (textA << 24) | 0xF2FDFF;
        int glowColor = (glowA << 24) | 0x4FD8FF;
        int deepShadow = (Mth.clamp(Math.round(alpha * 210.0F), 4, 230) << 24) | 0x092438;
        float subtleExpand = 1.0F + Mth.clamp(localT / totalBannerDur, 0.0F, 1.0F) * 0.035F;

        g.pose().pushPose();
        g.pose().translate(baseX + 8.0F, baseY + 5.0F, 0.0F);
        g.pose().scale(titleScale * subtleExpand, titleScale, 1.0F);
        // Subtle cyan outline glow + crisp main white-ice typography
        g.drawString(font, def.bannerTitle, 1, 1, deepShadow, false);
        g.drawString(font, def.bannerTitle, -1, 0, glowColor, false);
        g.drawString(font, def.bannerTitle, 1, 0, glowColor, false);
        g.drawString(font, def.bannerTitle, 0, 0, mainColor, false);
        g.pose().popPose();

        // 4. Refined subtitle cleanly beneath the cyan divider
        int subA = Mth.clamp(Math.round(alpha * 220.0F), 4, 235);
        int subColor = (subA << 24) | 0xB6EEFF;
        g.drawString(font, def.bannerSubtitle, baseX + 12, baseY + 26, subColor, true);
    }
}
