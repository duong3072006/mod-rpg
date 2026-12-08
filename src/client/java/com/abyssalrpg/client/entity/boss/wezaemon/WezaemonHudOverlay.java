package com.abyssalrpg.client.entity.boss.wezaemon;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.entity.boss.wezaemon.WezaemonEventS2CPayload;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * 60+ FPS Zero-Allocation Cinematic HUD Overlay for **Wezaemon the Tombguard — TENSEI (天晴)**:
 * 1. Phase 1 (`extra = 1`): Cold darkened storm atmosphere + Boss subtitle `「 Thiên Tình — Cực Hạn Chi Trảm 」`.
 * 2. Phase 2 (`extra = 2`): Huge authentic brush-calligraphy Kanji **`天`** (left) & **`晴`** (right)
 *    with cyan-crimson glow & cherry blossom petals sweeping past the screen edges!
 * 3. Impact Frame (`extra = 3`, 3 ticks): High-contrast Parry timing cue flash!
 * 4. Perfect Parry (`extra = 4`): Gold-cyan parry burst flash!
 * 5. Delayed Noto Slash (`extra = 5`, 16 ticks): Crimson-white vertical slash wound across screen until blade clicks shut!
 * 6. Clear Sky Finale (`extra = 6`, 90 ticks): Instant clear bright warm sky & soft sakura petal rim!
 */
public final class WezaemonHudOverlay {
    private static final ResourceLocation TEX_TEN = AbyssalRpgMod.id("textures/vfx/wezaemon_kanji_ten.png");
    private static final ResourceLocation TEX_SEI = AbyssalRpgMod.id("textures/vfx/wezaemon_kanji_sei.png");

    private static float darkSkyTicks = 0.0F;
    private static float darkSkyMax = 85.0F;
    private static float kanjiTicks = 0.0F;
    private static float impactTicks = 0.0F;
    private static float parryFlashTicks = 0.0F;
    private static float notoSlashTicks = 0.0F;
    private static float notoCrossTicks = 0.0F;
    private static float clearSkyTicks = 0.0F;

    private WezaemonHudOverlay() {}

    public static void clearAll() {
        darkSkyTicks = 0.0F;
        kanjiTicks = 0.0F;
        impactTicks = 0.0F;
        parryFlashTicks = 0.0F;
        notoSlashTicks = 0.0F;
        notoCrossTicks = 0.0F;
        clearSkyTicks = 0.0F;
    }

    public static void tickClient() {
        if (darkSkyTicks > 0.0F) darkSkyTicks = Math.max(0.0F, darkSkyTicks - 1.0F);
        if (kanjiTicks > 0.0F) kanjiTicks = Math.max(0.0F, kanjiTicks - 1.0F);
        if (impactTicks > 0.0F) impactTicks = Math.max(0.0F, impactTicks - 1.0F);
        if (parryFlashTicks > 0.0F) parryFlashTicks = Math.max(0.0F, parryFlashTicks - 1.0F);
        if (notoSlashTicks > 0.0F) notoSlashTicks = Math.max(0.0F, notoSlashTicks - 1.0F);
        if (notoCrossTicks > 0.0F) notoCrossTicks = Math.max(0.0F, notoCrossTicks - 1.0F);
        if (clearSkyTicks > 0.0F) clearSkyTicks = Math.max(0.0F, clearSkyTicks - 1.0F);
    }

    public static void onTenseiEvent(WezaemonEventS2CPayload p) {
        switch (p.extra()) {
            case 1 -> { darkSkyMax = Math.max(20.0F, p.p1()); darkSkyTicks = darkSkyMax; clearSkyTicks = 0.0F; }
            case 2 -> kanjiTicks = 26.0F;
            case 3 -> impactTicks = 3.5F;
            case 4 -> {
                parryFlashTicks = 12.0F;
                darkSkyTicks = Math.min(darkSkyTicks, 10.0F);
                notoSlashTicks = 0.0F;
                notoCrossTicks = 0.0F;
                WezaemonTenseiCamera.onParried();
            }
            case 5 -> notoSlashTicks = Math.max(4.0F, p.p1());
            case 6 -> {
                darkSkyTicks = 0.0F; kanjiTicks = 0.0F; impactTicks = 0.0F;
                notoSlashTicks = 0.0F; notoCrossTicks = 0.0F; clearSkyTicks = 90.0F;
                WezaemonTenseiCamera.stopAll();
            }
            case 7 -> {
                // EXACT Tick 95 Noto "Tách!" scabbard click -> blazing crimson-white Cross (`+`) + subtle recoil shake!
                notoSlashTicks = 0.0F;
                notoCrossTicks = Math.max(5.0F, p.p1());
                WezaemonTenseiCamera.triggerNotoDetonateShake();
            }
            default -> {}
        }
    }

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.options.hideGui) return;
        float pt = delta.getGameTimeDeltaPartialTick(true);
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();

        boolean cinemaActive = WezaemonTenseiCamera.isActive();

        // 1. Cold Dark Storm Sky Vignette + Subtitle (`Ticks 0 -> 85`, skipped if standalone cinema HUD already draws it)
        if (!cinemaActive && darkSkyTicks > 0.0F) {
            float rem = Math.max(0.0F, darkSkyTicks - pt);
            float p = 1.0F - rem / Math.max(1.0F, darkSkyMax);
            float env = SmoothAnimMath.envelope(p, 0.12F, 0.85F);
            int topAlpha = Mth.clamp(Math.round(env * 108.0F), 0, 255);
            g.fillGradient(0, 0, sw, sh / 2, (topAlpha << 24) | 0x070B14, 0x00070B14);
            g.fillGradient(0, sh / 2, sw, sh, 0x00070B14, (Math.round(topAlpha * 0.72F) << 24) | 0x050811);

            if (p < 0.78F) {
                float textEnv = SmoothAnimMath.envelope(p / 0.78F, 0.12F, 0.82F);
                int ta = Mth.clamp(Math.round(textEnv * 255.0F), 8, 255);
                Component sub = Component.translatable("message.abyssalrpg.wezaemon.tensei_subtitle");
                int tw = mc.font.width(sub);
                int cx = sw / 2;
                int cy = Math.round(sh * 0.18F);
                g.fill(cx - tw / 2 - 14, cy - 4, cx + tw / 2 + 14, cy + 13, ((ta / 2) << 24) | 0x080D18);
                g.fill(cx - tw / 2 - 12, cy + 12, cx + tw / 2 + 12, cy + 13, (ta << 24) | 0x5CE1FF);
                g.drawCenteredString(mc.font, sub, cx, cy, (ta << 24) | 0xEAFBFF);
            }
        }

        // 2. Huge Authentic Brush-Calligraphy Kanji `天` (Left) & `晴` (Right) + Flying Sakura Petals!
        if (!cinemaActive && kanjiTicks > 0.0F) {
            float rem = Math.max(0.0F, kanjiTicks - pt);
            float p = 1.0F - rem / 26.0F;
            float env = SmoothAnimMath.envelope(p, 0.16F, 0.74F);
            float slam = SmoothAnimMath.easeOutBack(Math.min(1.0F, p / 0.24F), 1.35F);
            int size = Math.round(Math.min(sw, sh) * 0.40F * Mth.lerp(slam, 1.38F, 1.0F));
            int yPos = (sh - size) / 2;
            int leftX = Math.round(sw * 0.08F);
            int rightX = sw - leftX - size;

            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, Mth.clamp(env, 0.0F, 1.0F));
            g.blit(TEX_TEN, leftX, yPos, 0, 0, size, size, size, size);
            g.blit(TEX_SEI, rightX, yPos, 0, 0, size, size, size, size);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();

            // Sweeping pink cherry petals along screen edges!
            for (int k = 0; k < 10; k++) {
                float px = ((k * 97.3F + p * sw * 1.4F) % (sw + 24)) - 12;
                float py = ((k * 53.7F + p * sh * 0.9F) % sh);
                int pa = Mth.clamp(Math.round(env * 210.0F), 0, 255);
                g.fill(Math.round(px), Math.round(py), Math.round(px) + 4, Math.round(py) + 2, (pa << 24) | 0xFFB7D5);
            }
        }

        // 3. 3-Tick Golden Parry Impact Frame (high-contrast snap + razor cyan-white flash line!)
        if (!cinemaActive && impactTicks > 0.0F) {
            float rem = Math.max(0.0F, impactTicks - pt);
            float inten = Mth.clamp(rem / 3.5F, 0.0F, 1.0F);
            int bgA = Mth.clamp(Math.round(inten * 165.0F), 0, 255);
            g.fill(0, 0, sw, sh, (bgA << 24) | 0x05060B);
            int barA = Mth.clamp(Math.round(inten * 245.0F), 0, 255);
            int midY = sh / 2;
            g.fill(0, midY - 2, sw, midY + 2, (barA << 24) | 0xD8FFFF);
            g.fill(0, midY - 5, sw, midY + 5, ((barA / 2) << 24) | 0x5CE1FF);
        }

        // 4. Perfect Parry Gold-Cyan Flash!
        if (parryFlashTicks > 0.0F) {
            float rem = Math.max(0.0F, parryFlashTicks - pt);
            float f = SmoothAnimMath.easeOutQuad(rem / 12.0F);
            int fa = Mth.clamp(Math.round(f * 135.0F), 0, 255);
            g.fill(0, 0, sw, sh, (fa << 24) | 0xFFF2B8);
        }

        // 5A. Delayed Noto Pending Vertical Cut Mark (`Ticks 73 -> 95`: razor crimson-white cut warning until "Tách!")
        if (notoSlashTicks > 0.0F) {
            float rem = Math.max(0.0F, notoSlashTicks - pt);
            int cx = sw / 2;
            float pulse = 0.72F + 0.28F * Mth.sin(rem * 0.9F);
            int aRed = Mth.clamp(Math.round(pulse * 225.0F), 0, 255);
            g.fill(cx - 3, 0, cx + 3, sh, ((aRed / 2) << 24) | 0xE6192E);
            g.fill(cx - 1, 0, cx + 1, sh, (aRed << 24) | 0xFFFFFF);
        }

        // 5B. EXACT Tick 95 Noto "Tách!" Detonation: Razor Crimson-White Cross (`+`) Flash!
        if (notoCrossTicks > 0.0F) {
            float rem = Math.max(0.0F, notoCrossTicks - pt);
            float f = Mth.clamp(rem / 6.0F, 0.0F, 1.0F);
            int cx = sw / 2;
            int cy = sh / 2;
            int a = Mth.clamp(Math.round(f * 255.0F), 0, 255);
            int arm = Math.round(Math.min(sw, sh) * (0.26F + (1.0F - f) * 0.28F));
            g.fill(cx - 6, cy - arm, cx + 6, cy + arm, ((a / 2) << 24) | 0xE6192E);
            g.fill(cx - 2, cy - arm, cx + 2, cy + arm, (a << 24) | 0xFFFFFF);
            g.fill(cx - arm, cy - 6, cx + arm, cy + 6, ((a / 2) << 24) | 0xE6192E);
            g.fill(cx - arm, cy - 2, cx + arm, cy + 2, (a << 24) | 0xFFFFFF);
        }

        // 6. Clear Sky Finale — Warm Luminous White-Sakura Glow!
        if (clearSkyTicks > 0.0F) {
            float rem = Math.max(0.0F, clearSkyTicks - pt);
            float p = 1.0F - rem / 90.0F;
            float env = SmoothAnimMath.envelope(p, 0.08F, 0.72F);
            int topA = Mth.clamp(Math.round(env * 58.0F), 0, 255);
            g.fillGradient(0, 0, sw, sh / 2, (topA << 24) | 0xFFEBF5, 0x00FFEBF5);
        }
    }
}
