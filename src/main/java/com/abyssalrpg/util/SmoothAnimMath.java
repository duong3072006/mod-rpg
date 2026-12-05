package com.abyssalrpg.util;

import net.minecraft.util.Mth;

/**
 * Tiện ích toán học Animation 60+ FPS dùng chung cho toàn bộ Boss & Vũ khí:
 * - Chuẩn hóa thời gian thực liên tục theo {@code partialTick} (không bị khựng 20 TPS).
 * - Nội suy 2 đầu tick ({@code prev -> curr}) cho scalar và góc xoay ngắn nhất ({@code rotLerp}).
 * - Damping mũ độc lập tốc độ khung hình ({@code expDamp}) cho head-tracking, banking và khớp phụ.
 * - Bộ hàm đường cong gia tốc (Easing Curves) & hòa trộn trạng thái (Cross-Fade 2–4 ticks).
 * - Tuyệt đối 0 cấp phát bộ nhớ (zero-allocation).
 */
public final class SmoothAnimMath {
    /** Hệ số overshoot của {@link #easeOutBack(float)} tạo đỉnh nảy nhẹ tự nhiên ~1.05. */
    public static final float DEFAULT_BACK_OVERSHOOT = 1.17F;

    private SmoothAnimMath() {}

    // ═════════════════════════════════════════════════════════════════════════
    // 1. SUB-TICK TIME, PROGRESS & INTERPOLATION (PREV -> CURR)
    // ═════════════════════════════════════════════════════════════════════════

    /** Thời gian thực liên tục (độ chính xác double để không tụt precision khi chơi lâu). */
    public static double exactTime(long currentTick, float partialTick) {
        return (double) currentTick + (double) partialTick;
    }

    /** Thời gian thực liên tục dạng float đã trừ mốc gốc {@code startTick} trước khi cộng {@code partialTick}. */
    public static float exactElapsed(long currentTick, long startTick, float partialTick) {
        return Math.max(0.0F, (float) (currentTick - startTick) + partialTick);
    }

    /**
     * Thời gian thực liên tục có đóng băng mượt {@code partialTick} trong lúc HitStop
     * (chống lỗi giật lùi 1 tick ở ranh giới tick).
     */
    public static float exactElapsedWithHitStop(long currentTick, long startTick, float partialTick,
                                                float hitStopAccumulated, float hitStopRemaining) {
        float frozenPt = hitStopRemaining > 0.0F ? Math.min(partialTick, hitStopRemaining) : 0.0F;
        return Math.max(0.0F, ((float) (currentTick - startTick) + partialTick) - hitStopAccumulated - frozenPt);
    }

    /** Tiến độ chuẩn hóa {@code [0..1]} theo thời gian thực liên tục. */
    public static float progress(float exactElapsed, float maxDuration) {
        if (maxDuration <= 1.0E-5F) {
            return 1.0F;
        }
        return Mth.clamp(exactElapsed / maxDuration, 0.0F, 1.0F);
    }

    /** Tiến độ chuẩn hóa {@code [0..1]} trực tiếp từ cặp tick hiện tại / tick bắt đầu / {@code partialTick}. */
    public static float progress(long currentTick, long startTick, float partialTick, float maxDuration) {
        return progress(exactElapsed(currentTick, startTick, partialTick), maxDuration);
    }

    /** Đếm ngược liên tục theo {@code partialTick} cho bộ đếm nguyên còn lại (ví dụ khiên/hào quang/recoil). */
    public static float remaining(int ticksRemaining, float partialTick) {
        return Math.max(0.0F, (float) ticksRemaining - partialTick);
    }

    /** Nội suy tuyến tính 2 đầu tick {@code prev -> curr} theo {@code partialTick}. */
    public static float lerp(float partialTick, float prevValue, float currValue) {
        return Mth.lerp(partialTick, prevValue, currValue);
    }

    /** Nội suy tuyến tính 2 đầu tick {@code prev -> curr} cho tọa độ {@code double}. */
    public static double lerp(float partialTick, double prevValue, double currValue) {
        return Mth.lerp((double) partialTick, prevValue, currValue);
    }

    /** Nội suy 2 đầu tick và kẹp kết quả trong {@code [0..1]}. */
    public static float lerp01(float partialTick, float prevValue, float currValue) {
        return Mth.clamp(Mth.lerp(partialTick, prevValue, currValue), 0.0F, 1.0F);
    }

    /** Nội suy góc (độ) theo cung ngắn nhất {@code prevDeg -> currDeg} bằng {@code Mth.rotLerp}. */
    public static float rotLerp(float partialTick, float prevDeg, float currDeg) {
        return Mth.rotLerp(partialTick, prevDeg, currDeg);
    }

    /**
     * Hệ số damping mũ độc lập tốc độ khung hình (60 FPS, 144 FPS, 240 FPS chuyển động hệt nhau).
     * {@code speedPerSec} càng lớn thì phản hồi càng nhanh (ví dụ 8..16 cho xoay đầu/thân mượt).
     */
    public static float expDampFactor(float speedPerSec, float dtSec) {
        if (dtSec <= 0.0F) {
            return 0.0F;
        }
        if (dtSec >= 0.5F) {
            return 1.0F;
        }
        return 1.0F - (float) Math.exp(-speedPerSec * dtSec);
    }

    /** Làm mượt scalar theo hàm mũ độc lập FPS. */
    public static float expDamp(float current, float target, float speedPerSec, float dtSec) {
        return current + (target - current) * expDampFactor(speedPerSec, dtSec);
    }

    /** Làm mượt góc (độ) theo cung ngắn nhất độc lập FPS. */
    public static float expDampAngle(float currentDeg, float targetDeg, float speedPerSec, float dtSec) {
        float diff = Mth.wrapDegrees(targetDeg - currentDeg);
        return currentDeg + diff * expDampFactor(speedPerSec, dtSec);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 2. EASING CURVES & STATE CROSS-FADING (2–4 TICKS)
    // ═════════════════════════════════════════════════════════════════════════

    /** Smoothstep bậc 3: êm ái cho lấy đà, nhịp thở và hòa trộn trạng thái. */
    public static float smoothstep(float t) {
        float u = Mth.clamp(t, 0.0F, 1.0F);
        return u * u * (3.0F - 2.0F * u);
    }

    /** Smootherstep bậc 5 (đạo hàm bậc 1 & 2 bằng 0 ở 2 đầu): siêu mượt khi đổi thế. */
    public static float smootherstep(float t) {
        float u = Mth.clamp(t, 0.0F, 1.0F);
        return u * u * u * (u * (u * 6.0F - 15.0F) + 10.0F);
    }

    /** Ease-In-Out Sine: nhẹ nhàng cho nhịp thở và hồi thế thủ. */
    public static float easeInOutSine(float t) {
        float u = Mth.clamp(t, 0.0F, 1.0F);
        return 0.5F - 0.5F * Mth.cos(u * Mth.PI);
    }

    /** Ease-In-Out Cubic (không dùng Math.pow): lý tưởng cho wind-up, nhịp thở và thu vũ khí. */
    public static float easeInOutCubic(float t) {
        float u = Mth.clamp(t, 0.0F, 1.0F);
        if (u < 0.5F) {
            return 4.0F * u * u * u;
        }
        float inv = -2.0F * u + 2.0F;
        return 1.0F - (inv * inv * inv) * 0.5F;
    }

    /** Ease-In Quad: tạo gia tốc rơi/lao mạnh dần tự nhiên. */
    public static float easeInQuad(float t) {
        float u = Mth.clamp(t, 0.0F, 1.0F);
        return u * u;
    }

    /** Ease-Out Quad: giảm tốc nhẹ ở cuối pha. */
    public static float easeOutQuad(float t) {
        float u = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - u * u;
    }

    /** Ease-Out Cubic: bung đòn nhanh, dừng êm. */
    public static float easeOutCubic(float t) {
        float u = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - u * u * u;
    }

    /** Ease-Out Quart: bùng nổ sắc bén cho nhát chém, đâm, lướt hoặc cú vồ/quật của Boss. */
    public static float easeOutQuart(float t) {
        float u = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
        float u2 = u * u;
        return 1.0F - u2 * u2;
    }

    /** Ease-Out Expo: cú vung/lao cực gắt đầu pha rồi phanh êm cuối pha. */
    public static float easeOutExpo(float t) {
        float u = Mth.clamp(t, 0.0F, 1.0F);
        return u >= 1.0F ? 1.0F : 1.0F - (float) Math.pow(2.0, -10.0 * u);
    }

    /**
     * Ease-Out Back với biên độ overshoot rất nhẹ (~1.05): tạo độ nảy có trọng lượng cho đòn chốt hạ
     * hoặc động tác vác vũ khí lên vai.
     */
    public static float easeOutBack(float t) {
        return easeOutBack(t, DEFAULT_BACK_OVERSHOOT);
    }

    /** Ease-Out Back tùy biến hệ số {@code c1}. */
    public static float easeOutBack(float t, float c1) {
        float u = Mth.clamp(t, 0.0F, 1.0F);
        float c3 = c1 + 1.0F;
        float d = u - 1.0F;
        return 1.0F + c3 * d * d * d + c1 * d * d;
    }

    /** Trọng số hòa trộn chuyển thế mượt (Cross-Fade trong {@code blendTicks}, chuẩn 2–4 ticks). */
    public static float crossFade(float elapsedTicks, float blendTicks) {
        if (blendTicks <= 1.0E-5F) {
            return 1.0F;
        }
        return smootherstep(elapsedTicks / blendTicks);
    }

    /** Phong bì mờ dần 2 đầu (fade-in tới {@code fadeInEnd}, fade-out từ {@code fadeOutStart}) bằng smoothstep. */
    public static float envelope(float progress, float fadeInEnd, float fadeOutStart) {
        float p = Mth.clamp(progress, 0.0F, 1.0F);
        if (fadeInEnd > 0.0F && p < fadeInEnd) {
            return smoothstep(p / fadeInEnd);
        }
        if (fadeOutStart < 1.0F && p > fadeOutStart) {
            return smoothstep(1.0F - (p - fadeOutStart) / (1.0F - fadeOutStart));
        }
        return 1.0F;
    }

    /** Nội suy 3 mốc mượt cho giá trị scalar (đầu -> đỉnh -> cuối). */
    public static float lerp3(float a, float b, float c, float p, float midP) {
        if (p < midP) {
            return Mth.lerp(smoothstep(p / Math.max(1.0E-5F, midP)), a, b);
        }
        return Mth.lerp(smoothstep((p - midP) / Math.max(1.0E-5F, 1.0F - midP)), b, c);
    }

    /** Nội suy 3 mốc mượt cho góc (độ) theo cung ngắn nhất. */
    public static float rotLerp3(float aDeg, float bDeg, float cDeg, float p, float midP) {
        if (p < midP) {
            return Mth.rotLerp(smoothstep(p / Math.max(1.0E-5F, midP)), aDeg, bDeg);
        }
        return Mth.rotLerp(smoothstep((p - midP) / Math.max(1.0E-5F, 1.0F - midP)), bDeg, cDeg);
    }
}
