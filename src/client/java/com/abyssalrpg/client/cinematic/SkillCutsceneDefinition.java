package com.abyssalrpg.client.cinematic;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Reusable data-driven descriptor for any skill's cinematic cutscene.
 * Plug new ultimates into {@link SkillCutsceneManager#register(SkillCutsceneDefinition)}
 * without rewriting camera interpolation, wall-collision raycast, HUD letterboxing, or safety hooks!
 */
public final class SkillCutsceneDefinition {
    @FunctionalInterface
    public interface CameraSampler {
        void evaluate(float exactTime, int durationTicks,
                      double playerX, double playerY, double playerZ, float eyeHeight,
                      float anchorYawDeg, double targetX, double targetY, double targetZ,
                      double baseCamX, double baseCamY, double baseCamZ,
                      float baseYaw, float basePitch, boolean baseDetached,
                      double baseFov, CameraFrame out);
    }

    @FunctionalInterface
    public interface AudioCueHandler {
        void onTick(Minecraft mc, LocalPlayer player, int tick);
    }

    /** Zero-allocation scratch container populated every frame by the active cutscene sampler. */
    public static final class CameraFrame {
        public double x, y, z;
        public float yaw, pitch, roll;
        public double fovDeg;
        public float shakeIntensity;
        public float shakeDirX, shakeDirY;
        public float flashAlpha;
        public float speedlineStrength;
        public boolean forceDetached;
    }

    public final String skillId;
    public final int defaultDurationTicks;
    public final String bannerTitle;
    public final String bannerSubtitle;
    public final float bannerStartTick;
    public final float bannerEndTick;
    public final int accentRgb;
    public final int brightAccentRgb;
    public final CameraSampler cameraSampler;
    public final AudioCueHandler audioCueHandler;

    public SkillCutsceneDefinition(String skillId, int defaultDurationTicks,
                                   String bannerTitle, String bannerSubtitle,
                                   float bannerStartTick, float bannerEndTick,
                                   int accentRgb, int brightAccentRgb,
                                   CameraSampler cameraSampler, AudioCueHandler audioCueHandler) {
        this.skillId = skillId;
        this.defaultDurationTicks = defaultDurationTicks;
        this.bannerTitle = bannerTitle;
        this.bannerSubtitle = bannerSubtitle;
        this.bannerStartTick = bannerStartTick;
        this.bannerEndTick = bannerEndTick;
        this.accentRgb = accentRgb;
        this.brightAccentRgb = brightAccentRgb;
        this.cameraSampler = cameraSampler;
        this.audioCueHandler = audioCueHandler;
    }
}
