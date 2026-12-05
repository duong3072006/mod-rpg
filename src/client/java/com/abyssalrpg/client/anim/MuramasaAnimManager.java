package com.abyssalrpg.client.anim;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.client.renderer.vfx.MuramasaVfxRenderer;
import com.abyssalrpg.combat.MuramasaMoveType;
import com.abyssalrpg.registry.ModItems;
import com.abyssalrpg.registry.ModSounds;
import com.abyssalrpg.util.SmoothAnimMath;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Hệ thống Rig Animation Toàn Thân 2 Khớp (Khuỷu tay + Đầu gối) đồng bộ 1:1 với
 * **Damascus Katana**
 * cho **Yêu Đao Muramasa Katana (`abyssalrpg:muramasa`)** + Chống Rung 0%:
 * - **Sheathed Idle (`KP_SHEATHED_IDLE`):** Tư thế Iaido tay trái giữ vỏ kiếm
 * rồng đỏ, tay phải đặt trên chuôi sẵn sàng rút.
 * - **Drawn Combat Idle (`KP_CHUDAN_STANCE`):** Tư thế 2 tay Samurai
 * Chudan-no-kamae (tay trái ôm Kashira, vỏ kiếm rồng đỏ đeo gọn hông trái).
 * - **Sprint (`fillUprightSprintPose`):** Dáng chạy nước rút 2 tay chuẩn
 * Damascus Katana.
 * - **Combo 4 Đòn Liền Mạch (`COMBO_1..4`):** Khớp 1:1 `HIT_1_DRAW`,
 * `HIT_2_DOWN_DIAG`, `HIT_3_UP_DIAG`, `HIT_4_FINISHER`.
 * - **Chiburi & Noto (`CHIBURI_SHEATHE`):** Tự động vẩy máu & tra kiếm vào vỏ
 * sau `1.8s` (36 ticks) rời giao tranh hoặc bấm phím `[G]`.
 * - **Skills Muramasa (giữ nguyên toàn bộ cơ chế):**
 * - RMB `IAIJUTSU_DRAW` (Nhất Đao Huyết Nguyện + Flash trắng mù lòa 10s):
 * Coiled draw → Iaido Blink pose → Noto tra kiếm.
 * - `[R]` `BLOOD_OATH_AWAKEN` (Huyết Thệ Yêu Đao 12s): Vung cao tụ huyết quang
 * → trả mượt về Chudan-no-kamae.
 */
public final class MuramasaAnimManager {
    public static final long AUTO_SHEATH_IDLE_TICKS = 36L; // 1.8s rời giao tranh tự Chiburi & Noto giống Damascus
                                                           // Katana!

    private record KeyPose(
            float rootY,
            float bodyX, float bodyY, float bodyZ,
            float headX, float headY,
            float rLegX, float lLegX, float rKneeX, float lKneeX,
            float rArmX, float rArmY, float rArmZ, float rElbX, float rElbY, float rElbZ, float rPosX, float rPosZ,
            float lArmX, float lArmY, float lArmZ, float lElbX, float lElbY, float lElbZ, float lPosX, float lPosZ,
            float bladeP, float bladeR, float bladeY, float bladeOffY) {
    }

    // --- 0. Dáng nền (Sheathed Idle & Chudan-no-kamae — 1:1 Damascus Katana) ---
    private static final KeyPose KP_SHEATHED_IDLE = new KeyPose(
            +0.0000F, +0.000F, +0.000F, +0.000F, +0.000F, +0.000F,
            +0.140F, -0.140F, +0.00F, +0.00F,
            -0.560F, -0.740F, +0.060F, -0.440F, +0.000F, -0.340F, +0.00F, -0.40F,
            +0.312F, +0.930F, +0.090F, -1.137F, +0.000F, +0.009F, +0.02F, +0.18F,
            -176.98F, +50.36F, -122.02F, +0.000F);

    private static final KeyPose KP_CHUDAN_STANCE = new KeyPose(
            -0.1250F, +0.070F, +0.262F, +0.000F, -0.035F, -0.209F,
            -0.436F, +0.436F, +0.34F, +0.26F,
            -0.920F, -0.340F, +0.060F, -0.300F, +0.000F, -0.180F, +0.00F, -0.45F,
            -0.848F, +0.754F, +0.128F, -0.043F, +0.000F, +0.186F, -0.25F, -0.39F,
            -21.26F, -12.41F, +157.94F, -0.050F);

    // --- 1. HIT 1: Rút kiếm chém lướt ngang hơi chếch lên (0.40s / 8 ticks) ---
    private static final KeyPose KP_H1_UNLOCK = new KeyPose(
            -0.0938F, +0.087F, -0.262F, +0.000F, +0.070F, +0.175F,
            +0.244F, -0.244F, +0.28F, +0.28F,
            -0.740F, -0.680F, +0.200F, -0.500F, +0.000F, -0.440F, +0.40F, -0.48F,
            +0.297F, +0.828F, +0.036F, -1.383F, +0.000F, -0.070F, +0.02F, +0.21F,
            +167.72F, +56.04F, -128.75F, +0.000F);

    private static final KeyPose KP_H1_MID = new KeyPose(
            -0.1125F, +0.105F, +0.175F, +0.000F, -0.035F, -0.140F,
            -0.244F, +0.244F, +0.36F, +0.28F,
            -0.900F, -0.320F, +0.260F, -0.580F, +0.000F, -0.480F, +0.00F, -0.42F,
            +1.049F, +0.013F, +0.100F, -1.192F, +0.000F, -0.015F, -0.02F, +0.00F,
            -73.38F, -4.69F, +76.35F, -0.040F);

    private static final KeyPose KP_H1_END_HOLD = new KeyPose(
            -0.1000F, +0.070F, +0.611F, +0.000F, -0.035F, -0.489F,
            -0.436F, +0.384F, +0.36F, +0.26F,
            -1.280F, +0.420F, +0.340F, -0.540F, +0.000F, -0.280F, +0.00F, -0.22F,
            +0.661F, +0.318F, +0.080F, -1.124F, +0.000F, -0.009F, -0.01F, +0.06F,
            -104.49F, -54.61F, +87.84F, -0.040F);

    // --- 2. HIT 2: Chém chéo Trên Phải -> Dưới Trái (0.35s / 7 ticks) ---
    private static final KeyPose KP_H2_WINDUP = new KeyPose(
            -0.0750F, -0.087F, +0.698F, +0.000F, +0.035F, -0.559F,
            -0.244F, +0.279F, +0.34F, +0.24F,
            -2.060F, +0.100F, +0.140F, -0.540F, +0.000F, -0.140F, +0.42F, -0.25F,
            -1.972F, +0.937F, -0.008F, +0.000F, +0.000F, +0.159F, -0.60F, -1.20F,
            -22.60F, -31.42F, -150.71F, -0.050F);

    private static final KeyPose KP_H2_MID = new KeyPose(
            -0.1125F, +0.209F, +0.035F, +0.000F, -0.105F, -0.035F,
            +0.175F, -0.314F, +0.34F, +0.42F,
            -0.820F, -0.240F, +0.100F, -0.480F, +0.000F, -0.140F, +0.15F, -0.45F,
            -1.058F, +0.913F, +0.032F, +0.000F, +0.000F, +0.109F, -0.22F, -0.43F,
            -56.77F, -29.27F, -141.37F, -0.050F);

    private static final KeyPose KP_H2_END = new KeyPose(
            -0.1250F, +0.209F, -0.611F, +0.000F, -0.105F, +0.489F,
            +0.419F, -0.524F, +0.24F, +0.48F,
            -0.380F, -0.340F, -0.060F, -0.880F, +0.000F, +0.260F, +0.40F, -0.42F,
            -1.221F, +1.064F, +0.095F, +0.000F, +0.000F, +0.163F, -0.60F, -1.20F,
            -112.04F, +29.73F, -130.68F, -0.050F);

    // --- 3. HIT 3: Chém hất ngược Dưới Trái -> Trên Phải (0.35s / 7 ticks) ---
    private static final KeyPose KP_H3_DIP_FLIP = new KeyPose(
            -0.1562F, +0.279F, -0.611F, -0.087F, -0.140F, +0.489F,
            +0.454F, -0.559F, +0.48F, +0.62F,
            -0.340F, -0.360F, -0.080F, -0.820F, +0.000F, +0.220F, +0.42F, -0.40F,
            -1.138F, +1.075F, +0.093F, +0.000F, +0.000F, +0.164F, -0.60F, -1.20F,
            -102.91F, +27.58F, +48.45F, -0.050F);

    private static final KeyPose KP_H3_MID = new KeyPose(
            -0.0625F, +0.070F, +0.070F, +0.000F, -0.035F, -0.070F,
            -0.314F, +0.279F, +0.30F, +0.24F,
            -1.420F, -0.060F, +0.160F, -0.340F, +0.000F, -0.140F, +0.15F, -0.40F,
            -1.718F, +1.012F, +0.034F, +0.000F, +0.000F, +0.162F, -0.60F, -1.20F,
            -123.24F, +7.92F, +52.92F, -0.050F);

    private static final KeyPose KP_H3_END_HIGH = new KeyPose(
            +0.0187F, -0.105F, +0.698F, +0.000F, +0.035F, -0.559F,
            -0.611F, +0.524F, +0.24F, +0.16F,
            -2.120F, +0.140F, +0.180F, -0.560F, +0.000F, -0.140F, +0.42F, -0.24F,
            -2.072F, +0.940F, -0.084F, -0.078F, +0.000F, +0.409F, -0.04F, -0.17F,
            -88.87F, -41.59F, +29.84F, -0.050F);

    // --- 4. HIT 4: Xoay người bổ dọc dứt điểm (0.55s / 11 ticks) ---
    private static final KeyPose KP_H4_OVERHEAD = new KeyPose(
            +0.0625F, -0.314F, +0.000F, +0.000F, -0.175F, +0.000F,
            -0.209F, +0.244F, +0.16F, +0.16F,
            -2.880F, +0.180F, +0.340F, -0.360F, +0.000F, -0.140F, +0.60F, -0.15F,
            -2.371F, +0.910F, -0.247F, -0.285F, +0.000F, +0.448F, +0.02F, +0.13F,
            -34.16F, -20.97F, +160.39F, -0.050F);

    private static final KeyPose KP_H4_MID = new KeyPose(
            -0.0938F, +0.175F, +0.000F, +0.000F, -0.070F, +0.000F,
            -0.489F, +0.419F, +0.56F, +0.44F,
            -0.740F, -0.280F, -0.040F, -0.440F, +0.000F, +0.060F, +0.40F, -0.45F,
            -0.999F, +0.959F, +0.047F, +0.000F, +0.000F, +0.140F, -0.45F, -0.77F,
            -57.57F, -13.54F, +177.79F, -0.050F);

    private static final KeyPose KP_H4_IMPACT = new KeyPose(
            -0.2188F, +0.489F, +0.000F, +0.000F, -0.140F, +0.000F,
            -0.803F, +0.698F, +0.88F, +0.68F,
            -0.160F, -0.260F, -0.060F, -0.920F, +0.000F, +0.100F, +0.45F, -0.45F,
            -0.891F, +0.868F, +0.182F, -0.224F, +0.000F, +0.359F, -0.42F, -0.23F,
            -115.30F, -6.77F, -167.59F, -0.050F);

    // --- 5. Vẩy máu & Tra kiếm vào vỏ (Chiburi & Noto — 0.90s / 18 ticks) ---
    private static final KeyPose KP_CHIB_P1A_TEMPLE = new KeyPose(
            -0.0312F, +0.000F, +0.140F, +0.000F, +0.000F, -0.105F,
            -0.209F, +0.209F, +0.14F, +0.14F,
            -2.050F, +0.160F, +0.300F, -0.780F, +0.000F, -0.180F, +0.00F, -0.20F,
            +0.656F, +0.277F, +0.095F, -1.106F, +0.000F, -0.007F, -0.02F, +0.10F,
            -127.14F, -27.49F, +158.68F, -0.040F);

    private static final KeyPose KP_CHIB_P1B_FLICK = new KeyPose(
            -0.0312F, +0.035F, -0.105F, +0.000F, +0.000F, +0.070F,
            -0.175F, +0.175F, +0.12F, +0.12F,
            -0.580F, +0.340F, +0.360F, -0.760F, +0.000F, -0.160F, +0.00F, -0.15F,
            +0.873F, +0.080F, +0.124F, -1.158F, +0.000F, -0.015F, -0.02F, +0.06F,
            -127.49F, -27.13F, +159.54F, -0.040F);

    private static final KeyPose KP_CHIB_P2_NOTO_TIP = new KeyPose(
            -0.0312F, +0.087F, -0.175F, +0.000F, +0.209F, -0.349F,
            -0.105F, +0.140F, +0.10F, +0.10F,
            -0.920F, +0.260F, +0.140F, -0.440F, +0.000F, -0.340F, +0.00F, -0.42F,
            +0.708F, -0.145F, +0.116F, -1.092F, +0.000F, -0.003F, -0.02F, +0.08F,
            +139.93F, +49.77F, -145.82F, -0.020F);

    private static final KeyPose KP_CHIB_P3A_PAUSE = new KeyPose(
            -0.0125F, +0.052F, -0.105F, +0.000F, +0.105F, -0.175F,
            +0.105F, -0.105F, +0.05F, +0.05F,
            -0.640F, -0.680F, +0.100F, -0.480F, +0.000F, -0.400F, +0.20F, -0.44F,
            +0.287F, +0.856F, +0.069F, -1.260F, +0.000F, -0.040F, +0.02F, +0.18F,
            +174.96F, +50.41F, -124.11F, +0.000F);

    // --- 6. Nhất Đao Huyết Nguyện (Iaido Blink Snap Pose) & Huyết Thệ Awaken Pose
    // ---
    private static final KeyPose KP_IAIDO_BLINK_POSE = new KeyPose(
            -0.0750F, +0.105F, +0.663F, +0.000F, +0.000F, -0.524F,
            -0.489F, +0.454F, +0.24F, +0.22F,
            +0.480F, +0.720F, +0.440F, -0.260F, +0.000F, -0.100F, +0.00F, +0.10F,
            +1.241F, +0.042F, +0.132F, -1.294F, +0.000F, -0.010F, -0.01F, +0.00F,
            -87.54F, -38.16F, -62.23F, -0.040F);

    private static final KeyPose KP_BLOOD_OATH_RAISE = new KeyPose(
            -0.0750F, +0.105F, +0.611F, +0.000F, -0.070F, -0.489F,
            -0.524F, +0.559F, +0.34F, +0.30F,
            -1.660F, +0.260F, +0.260F, -0.400F, +0.000F, -0.220F, +0.36F, -0.44F,
            -1.777F, +0.903F, -0.047F, +0.000F, +0.000F, +0.126F, -0.76F, -1.20F,
            -70.54F, -51.42F, +38.33F, -0.040F);

    // --- 7. Chạy nước rút (`Sprint` — 1:1 Damascus Katana) ---
    private static final float SPRINT_P = 147.63F, SPRINT_R = -22.62F, SPRINT_Y = 170.58F;
    private static final float SPRINT_OFF_X = -0.0300F, SPRINT_OFF_Y = 0.0295F, SPRINT_OFF_Z = 0.0490F;

    private static final class MuramasaState {
        float prevStance = 1.0F;
        float stance = 1.0F;
        float prevDrawBlend = 0.0F;
        float drawBlend = 0.0F;
        boolean drawn = false;
        float prevSprint = 0.0F;
        float sprint = 0.0F;
        long sprintGraceUntilTick = -1000L;

        boolean wasHolding = false;
        boolean active = false;
        MuramasaMoveType move = MuramasaMoveType.COMBO_1;
        boolean hit1FromSheathed = false;
        long startTick = -1000L;
        float durationTicks = 8.0F;
        long lastCombatTick = -1000L;
        long lastSeenTick = 0L;
        boolean playedChiburiCue = false;
        boolean playedNotoClick = false;

        final FullBodyPose sheathedPose = new FullBodyPose();
        final FullBodyPose drawnPose = new FullBodyPose();
        final FullBodyPose basePose = new FullBodyPose();
        final FullBodyPose sprintPose = new FullBodyPose();
        final FullBodyPose actionPose = new FullBodyPose();
        final FullBodyPose blendFrom = new FullBodyPose();
        final FullBodyPose lastPose = new FullBodyPose();
        final FullBodyPose outPose = new FullBodyPose();
        boolean hasBlendFrom = false;
    }

    private static final Int2ObjectOpenHashMap<MuramasaState> STATES = new Int2ObjectOpenHashMap<>();
    private static long clientTickCounter = 0L;

    private MuramasaAnimManager() {
    }

    public static long getClientTick() {
        return clientTickCounter;
    }

    public static void clearAll() {
        STATES.clear();
    }

    public static boolean isHoldingMuramasa(@Nullable Player player) {
        return player != null
                && player.isAlive()
                && player.getMainHandItem().is(ModItems.MURAMASA)
                && !player.isSleeping()
                && !player.isSwimming()
                && !player.isFallFlying();
    }

    /**
     * Vỏ kiếm Muramasa đeo hông trái khi đã rút (1:1 Damascus Katana), không nhân
     * bản vào tay phụ!
     */
    public static boolean shouldMirrorScabbardOffhand(@Nullable Player player) {
        return false;
    }

    public static boolean isMoveActive(int playerId, MuramasaMoveType move) {
        MuramasaState st = STATES.get(playerId);
        return st != null && st.active && st.move == move;
    }

    public static boolean isHit1FromSheathed(int playerId) {
        MuramasaState st = STATES.get(playerId);
        return st != null && st.active && st.move == MuramasaMoveType.COMBO_1 && st.hit1FromSheathed;
    }

    @Nullable
    public static FullBodyPose getLastComputedPose(int playerId) {
        MuramasaState st = STATES.get(playerId);
        return (st != null && (st.stance > 0.002F || st.prevStance > 0.002F || st.active)) ? st.lastPose : null;
    }

    public static boolean isDrawn(int playerId) {
        MuramasaState st = STATES.get(playerId);
        return st != null && st.drawn;
    }

    public static float getDrawBlend(int playerId, float partialTick) {
        MuramasaState st = STATES.get(playerId);
        if (st == null) {
            return 0.0F;
        }
        if (st.active && st.move == MuramasaMoveType.COMBO_1) {
            if (!st.hit1FromSheathed) {
                return 1.0F;
            }
            float alpha = Mth.clamp(
                    ((clientTickCounter - st.startTick) + partialTick) / Math.max(1.0F, st.durationTicks), 0.0F, 1.0F);
            if (alpha < 0.30F) {
                return smootherstep(alpha / 0.30F) * 0.09F;
            }
            if (alpha < 0.45F) {
                return Mth.lerp(easeOutExpo((alpha - 0.30F) / 0.15F), 0.09F, 1.0F);
            }
            return 1.0F;
        }
        if (st.active && st.move == MuramasaMoveType.IAIJUTSU_DRAW) {
            float alpha = Mth.clamp(
                    ((clientTickCounter - st.startTick) + partialTick) / Math.max(1.0F, st.durationTicks), 0.0F, 1.0F);
            if (alpha < 0.30F) {
                return smootherstep(alpha / 0.30F) * 0.095F;
            }
            if (alpha < 0.40F) {
                return Mth.lerp(easeOutExpo((alpha - 0.30F) / 0.10F), 0.095F, 1.0F);
            }
            if (alpha < 0.72F) {
                return 1.0F;
            }
            if (alpha < 0.92F) {
                return Mth.lerp(smootherstep((alpha - 0.72F) / 0.20F), 1.0F, 0.085F);
            }
            return Mth.lerp(smootherstep((alpha - 0.92F) / 0.08F), 0.085F, 0.0F);
        }
        if (st.active && st.move == MuramasaMoveType.CHIBURI_SHEATHE) {
            float alpha = Mth.clamp(
                    ((clientTickCounter - st.startTick) + partialTick) / Math.max(1.0F, st.durationTicks), 0.0F, 1.0F);
            if (alpha < 0.611F) {
                return 1.0F;
            }
            if (alpha < 0.889F) {
                return Mth.lerp(smootherstep((alpha - 0.611F) / 0.278F), 1.0F, 0.085F);
            }
            return Mth.lerp(smootherstep(Mth.clamp((alpha - 0.889F) / 0.095F, 0.0F, 1.0F)), 0.085F, 0.0F);
        }
        return smootherstep(Mth.clamp(Mth.lerp(partialTick, st.prevDrawBlend, st.drawBlend), 0.0F, 1.0F));
    }

    public static float getBladeRevealFraction(int playerId, float partialTick) {
        MuramasaState st = STATES.get(playerId);
        if (st == null) {
            return 0.0F;
        }
        if (!st.active) {
            return st.drawn ? 1.0F : 0.0F;
        }
        float alpha = Mth.clamp(((clientTickCounter - st.startTick) + partialTick) / Math.max(1.0F, st.durationTicks),
                0.0F, 1.0F);
        if (st.move == MuramasaMoveType.COMBO_1 && st.hit1FromSheathed) {
            if (alpha < 0.30F) {
                return smootherstep(alpha / 0.30F) * 0.09F;
            }
            if (alpha < 0.45F) {
                return Mth.lerp(easeOutExpo((alpha - 0.30F) / 0.15F), 0.09F, 1.00F);
            }
            return 1.0F;
        }
        if (st.move == MuramasaMoveType.IAIJUTSU_DRAW) {
            if (alpha < 0.30F) {
                return smootherstep(alpha / 0.30F) * 0.095F;
            }
            if (alpha < 0.40F) {
                return Mth.lerp(easeOutExpo((alpha - 0.30F) / 0.10F), 0.095F, 1.00F);
            }
            if (alpha < 0.72F) {
                return 1.0F;
            }
            if (alpha < 0.92F) {
                return Mth.lerp(smootherstep((alpha - 0.72F) / 0.20F), 0.99F, 0.085F);
            }
            return Mth.lerp(smootherstep((alpha - 0.92F) / 0.08F), 0.085F, 0.0F);
        }
        if (st.move == MuramasaMoveType.CHIBURI_SHEATHE) {
            if (alpha < 0.611F) {
                return 1.0F;
            }
            if (alpha < 0.889F) {
                return Mth.lerp(smootherstep((alpha - 0.611F) / 0.278F), 0.99F, 0.085F);
            }
            return Mth.lerp(smootherstep(Mth.clamp((alpha - 0.889F) / 0.095F, 0.0F, 1.0F)), 0.085F, 0.0F);
        }
        return 1.0F;
    }

    public static boolean shouldDockScabbardAtHip(Player player, float partialTick) {
        if (!isHoldingMuramasa(player)) {
            return false;
        }
        MuramasaState st = STATES.get(player.getId());
        if (st == null) {
            return false;
        }
        if (st.active && st.move == MuramasaMoveType.CHIBURI_SHEATHE) {
            float alpha = Mth.clamp(
                    ((clientTickCounter - st.startTick) + partialTick) / Math.max(1.0F, st.durationTicks), 0.0F, 1.0F);
            return alpha < 0.611F;
        }
        if (st.active && st.move == MuramasaMoveType.IAIJUTSU_DRAW) {
            float alpha = Mth.clamp(
                    ((clientTickCounter - st.startTick) + partialTick) / Math.max(1.0F, st.durationTicks), 0.0F, 1.0F);
            return alpha >= 0.40F && alpha < 0.72F;
        }
        if (getBladeRevealFraction(player.getId(), partialTick) < 0.995F) {
            return false;
        }
        return getDrawBlend(player.getId(), partialTick) >= 0.72F;
    }

    public static float getHipScabbardPitchDeltaDeg(int playerId, float partialTick) {
        MuramasaState st = STATES.get(playerId);
        if (st == null || !st.active) {
            return 0.0F;
        }
        float alpha = Mth.clamp(((clientTickCounter - st.startTick) + partialTick) / Math.max(1.0F, st.durationTicks),
                0.0F, 1.0F);
        if (st.move == MuramasaMoveType.COMBO_1 && st.hit1FromSheathed) {
            if (alpha < 0.72F) {
                return +40.0F;
            }
            return Mth.lerp(smootherstep((alpha - 0.72F) / 0.28F), +40.0F, 0.0F);
        }
        if (st.move == MuramasaMoveType.IAIJUTSU_DRAW) {
            if (alpha < 0.56F) {
                return +36.0F;
            }
            if (alpha < 0.72F) {
                return Mth.lerp(smootherstep((alpha - 0.56F) / 0.16F), +36.0F, -18.0F);
            }
            return -18.0F;
        }
        if (st.move == MuramasaMoveType.CHIBURI_SHEATHE) {
            if (alpha >= 0.278F && alpha < 0.611F) {
                return Mth.lerp(smootherstep((alpha - 0.278F) / 0.333F), 0.0F, -20.0F);
            }
        }
        return 0.0F;
    }

    public static float getHipScabbardOffsetZ(int playerId, float partialTick) {
        MuramasaState st = STATES.get(playerId);
        if (st == null || !st.active) {
            return 0.0F;
        }
        float alpha = Mth.clamp(((clientTickCounter - st.startTick) + partialTick) / Math.max(1.0F, st.durationTicks),
                0.0F, 1.0F);
        if (st.move == MuramasaMoveType.COMBO_1 && st.hit1FromSheathed) {
            if (alpha < 0.72F) {
                return +0.12F;
            }
            return Mth.lerp(smootherstep((alpha - 0.72F) / 0.28F), +0.12F, 0.0F);
        }
        if (st.move == MuramasaMoveType.IAIJUTSU_DRAW) {
            if (alpha < 0.56F) {
                return +0.14F;
            }
            if (alpha < 0.72F) {
                return Mth.lerp(smootherstep((alpha - 0.56F) / 0.16F), +0.14F, -0.08F);
            }
            return -0.08F;
        }
        if (st.move == MuramasaMoveType.CHIBURI_SHEATHE) {
            if (alpha >= 0.278F && alpha < 0.611F) {
                return Mth.lerp(smootherstep((alpha - 0.278F) / 0.333F), 0.0F, -0.10F);
            }
        }
        return 0.0F;
    }

    public static float getActionProgress(int playerId, float partialTick) {
        MuramasaState st = STATES.get(playerId);
        if (st == null || !st.active) {
            return 0.0F;
        }
        return SmoothAnimMath.progress(clientTickCounter, st.startTick, partialTick, Math.max(1.0F, st.durationTicks));
    }

    public static MuramasaMoveType getMoveType(int playerId) {
        MuramasaState st = STATES.get(playerId);
        return st != null ? st.move : MuramasaMoveType.COMBO_1;
    }

    public static float getSprintBlend(int playerId, float partialTick) {
        MuramasaState st = STATES.get(playerId);
        if (st == null) {
            return 0.0F;
        }
        return smootherstep(Mth.clamp(Mth.lerp(partialTick, st.prevSprint, st.sprint), 0.0F, 1.0F));
    }

    public static float getGlowBoost(int playerId) {
        return getGlowBoost(playerId, 0.0F);
    }

    public static float getGlowBoost(int playerId, float partialTick) {
        MuramasaState st = STATES.get(playerId);
        if (st == null || !st.active) {
            return 0.0F;
        }
        float alpha = SmoothAnimMath.progress(clientTickCounter, st.startTick, partialTick, Math.max(1.0F, st.durationTicks));
        float env = SmoothAnimMath.envelope(alpha, 0.10F, 0.78F);
        if (st.move == MuramasaMoveType.IAIJUTSU_DRAW || st.move == MuramasaMoveType.BLOOD_OATH_AWAKEN) {
            return 1.0F * env;
        }
        if (st.move == MuramasaMoveType.COMBO_4 || st.move == MuramasaMoveType.COMBO_1) {
            return 0.72F * env;
        }
        return st.move.isComboMove() ? (0.42F * env) : 0.0F;
    }

    public static void triggerMove(int playerId, MuramasaMoveType move, float durationTicks) {
        MuramasaState existing = STATES.get(playerId);
        boolean wasSheathed = (existing == null) || !existing.drawn;
        triggerMove(playerId, move, durationTicks, wasSheathed && move == MuramasaMoveType.COMBO_1);
    }

    public static void triggerMove(int playerId, MuramasaMoveType move, float durationTicks, boolean fromSheathed) {
        if (move == MuramasaMoveType.DRAW_STANCE) {
            move = MuramasaMoveType.COMBO_1;
            fromSheathed = true;
            durationTicks = MuramasaMoveType.COMBO_1.baseDisplayTicks;
        }
        MuramasaState st = STATES.computeIfAbsent(playerId, k -> new MuramasaState());
        st.blendFrom.copyFrom(st.lastPose);
        st.hasBlendFrom = (st.stance > 0.05F);
        st.active = true;
        st.move = move;
        st.hit1FromSheathed = (move == MuramasaMoveType.COMBO_1) && (fromSheathed || !st.drawn);
        st.startTick = clientTickCounter;
        st.durationTicks = Math.max(4.0F, durationTicks);
        st.lastSeenTick = clientTickCounter;
        st.playedChiburiCue = false;
        st.playedNotoClick = false;

        if (move == MuramasaMoveType.CHIBURI_SHEATHE) {
            st.drawn = false;
            st.drawBlend = 1.0F;
            st.prevDrawBlend = 1.0F;
        } else if (move == MuramasaMoveType.IAIJUTSU_DRAW) {
            st.drawn = false; // Kết thúc Iaijutsu sẽ trượt Noto tra gọn vào vỏ rồng đỏ!
            st.drawBlend = 0.0F;
            st.prevDrawBlend = 0.0F;
            st.lastCombatTick = clientTickCounter;
        } else if (st.hit1FromSheathed) {
            st.drawn = true;
            st.drawBlend = 0.0F;
            st.prevDrawBlend = 0.0F;
            st.lastCombatTick = clientTickCounter;
        } else {
            st.drawn = true;
            st.drawBlend = 1.0F;
            st.prevDrawBlend = Math.max(st.prevDrawBlend, 0.85F);
            st.lastCombatTick = clientTickCounter;
        }
    }

    /**
     * Đảo trạng thái Rút (`Nukitsuke`) / Vẩy máu & Tra vỏ (`Chiburi & Noto`) khi
     * bấm phím `[G]`.
     */
    public static void toggleSheathManual(Player player) {
        MuramasaState st = STATES.computeIfAbsent(player.getId(), k -> new MuramasaState());
        if (st.active && st.move.lockedSkill) {
            return;
        }
        if (st.drawn) {
            triggerMove(player.getId(), MuramasaMoveType.CHIBURI_SHEATHE,
                    MuramasaMoveType.CHIBURI_SHEATHE.baseDisplayTicks, false);
        } else {
            triggerMove(player.getId(), MuramasaMoveType.COMBO_1, MuramasaMoveType.COMBO_1.baseDisplayTicks, true);
            if (player.level() != null) {
                player.level().playLocalSound(player.getX(), player.getY() + 1.1, player.getZ(),
                        ModSounds.KATANA_DRAW, SoundSource.PLAYERS, 1.05F, 1.18F, false);
            }
            MuramasaVfxRenderer.spawnSlashArc(player.getId(),
                    player.position().add(0.0, player.getBbHeight() * 0.64, 0.0),
                    player.getYRot(), player.getXRot(), MuramasaMoveType.DRAW_STANCE, false, clientTickCounter);
        }
    }

    public static void tickClient(Minecraft mc) {
        if (mc.level == null) {
            STATES.clear();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        clientTickCounter++;

        for (Player player : mc.level.players()) {
            boolean holding = isHoldingMuramasa(player);
            MuramasaState st = STATES.get(player.getId());
            if (!holding && st == null) {
                continue;
            }
            if (st == null) {
                st = new MuramasaState();
                st.drawn = false;
                st.drawBlend = 0.0F;
                st.prevDrawBlend = 0.0F;
                fillKeyPose(st.lastPose, KP_SHEATHED_IDLE, 1.0F, 0.0F);
                STATES.put(player.getId(), st);
            }
            st.lastSeenTick = clientTickCounter;
            st.prevStance = st.stance;
            st.prevDrawBlend = st.drawBlend;
            st.prevSprint = st.sprint;

            if (holding) {
                // Khóa stance tức thì 1.0F (0 rung, 0 lọt vẩy tay vanilla trên frame đầu tiên!)
                st.stance = 1.0F;
                st.prevStance = 1.0F;
                if (!st.wasHolding) {
                    st.wasHolding = true;
                    st.drawn = false;
                    st.drawBlend = 0.0F;
                    st.prevDrawBlend = 0.0F;
                    fillKeyPose(st.lastPose, KP_SHEATHED_IDLE, 1.0F, 0.0F);
                }
            } else {
                st.wasHolding = false;
                st.active = false;
                st.drawn = false;
                st.drawBlend = 0.0F;
                st.prevDrawBlend = 0.0F;
                st.sprint = 0.0F;
                st.prevSprint = 0.0F;
                ItemStack held = player.getMainHandItem();
                if (held.is(ModItems.DUAL_KNIFE) || held.is(ModItems.TOGETSU)
                        || held.is(ModItems.EXCALIBUR) || held.is(ModItems.KATANA)
                        || held.is(ModItems.SEA_TRIDENT) || held.is(ModItems.CRIMSON_POLEARM)
                        || held.is(ModItems.NIGHT_SKY_BLADE)) {
                    st.stance = 0.0F;
                    st.prevStance = 0.0F;
                } else {
                    st.stance = Mth.clamp(st.stance - 0.28F, 0.0F, 1.0F);
                }
                continue;
            }

            boolean drawnNow = (st.active && st.move != MuramasaMoveType.CHIBURI_SHEATHE
                    && st.move != MuramasaMoveType.IAIJUTSU_DRAW)
                    || st.drawn;
            st.drawBlend = drawnNow
                    ? Math.min(1.0F, st.drawBlend + 0.26F)
                    : Math.max(0.0F, st.drawBlend - 0.16F);

            boolean movingFast = player.walkAnimation.speed() > 0.18F
                    || player.getDeltaMovement().horizontalDistanceSqr() > 0.006;
            boolean sprintingNow = player.isSprinting() && !player.isCrouching()
                    && !player.isPassenger() && !st.active;
            if (sprintingNow) {
                st.sprintGraceUntilTick = clientTickCounter + 8L;
            }
            boolean sprintActive = !player.isCrouching() && !player.isPassenger() && !st.active
                    && (sprintingNow || (clientTickCounter <= st.sprintGraceUntilTick && movingFast));
            st.sprint = sprintActive
                    ? Math.min(1.0F, st.sprint + 0.18F)
                    : Math.max(0.0F, st.sprint - 0.16F);

            if (st.active) {
                float elapsed = clientTickCounter - st.startTick;
                float alpha = Mth.clamp(elapsed / Math.max(1.0F, st.durationTicks), 0.0F, 1.0F);

                if (st.move == MuramasaMoveType.CHIBURI_SHEATHE) {
                    if (!st.playedChiburiCue && alpha >= 0.09F) {
                        st.playedChiburiCue = true;
                        mc.level.playLocalSound(player.getX(), player.getY() + 1.1, player.getZ(),
                                ModSounds.KATANA_SLASH, SoundSource.PLAYERS, 0.50F, 1.66F, false);
                        spawnChiburiDroplets(player, clientTickCounter);
                    }
                    if (!st.playedNotoClick && alpha >= 0.94F) {
                        st.playedNotoClick = true;
                        mc.level.playLocalSound(player.getX(), player.getY() + 1.0, player.getZ(),
                                ModSounds.KATANA_SHEATH, SoundSource.PLAYERS, 1.10F, 1.18F, false);
                    }
                } else if (st.move == MuramasaMoveType.IAIJUTSU_DRAW) {
                    if (!st.playedNotoClick && alpha >= 0.92F) {
                        st.playedNotoClick = true;
                        mc.level.playLocalSound(player.getX(), player.getY() + 1.0, player.getZ(),
                                ModSounds.KATANA_SHEATH, SoundSource.PLAYERS, 1.15F, 1.24F, false);
                    }
                }

                if (elapsed >= st.durationTicks) {
                    if (st.move == MuramasaMoveType.CHIBURI_SHEATHE || st.move == MuramasaMoveType.IAIJUTSU_DRAW) {
                        st.drawn = false;
                        st.drawBlend = 0.0F;
                        st.prevDrawBlend = 0.0F;
                    }
                    st.active = false;
                    st.hasBlendFrom = false;
                }
            } else if (st.drawn && (clientTickCounter - st.lastCombatTick) >= AUTO_SHEATH_IDLE_TICKS) {
                // Tự vẩy máu Chiburi & tra kiếm vào vỏ rồng đỏ sau 1.8s ngừng đánh — 1:1
                // Damascus Katana!
                triggerMove(player.getId(), MuramasaMoveType.CHIBURI_SHEATHE,
                        MuramasaMoveType.CHIBURI_SHEATHE.baseDisplayTicks, false);
            }
        }

        STATES.int2ObjectEntrySet().removeIf(entry -> {
            MuramasaState st = entry.getValue();
            return (clientTickCounter - st.lastSeenTick) > 60L
                    || (st.stance <= 0.001F && st.prevStance <= 0.001F && !st.active);
        });
    }

    private static void spawnChiburiDroplets(Player player, long tick) {
        float yawRad = player.yBodyRot * Mth.DEG_TO_RAD;
        double fwdX = -Mth.sin(yawRad);
        double fwdZ = Mth.cos(yawRad);
        double rightX = -Mth.cos(yawRad);
        double rightZ = -Mth.sin(yawRad);
        Vec3 base = player.position().add(rightX * 0.68 + fwdX * 0.55, 1.25, rightZ * 0.68 + fwdZ * 0.55);
        for (int i = 0; i < 8; i++) {
            float u = i / 7.0F;
            boolean crimson = (i % 3 != 0);
            MuramasaVfxRenderer.spawnSparkle(
                    base.x + rightX * (u * 0.55),
                    base.y - u * 0.42,
                    base.z + rightZ * (u * 0.55),
                    (float) (rightX * (0.09 + u * 0.06) + fwdX * 0.03),
                    -0.06F - u * 0.04F,
                    (float) (rightZ * (0.09 + u * 0.06) + fwdZ * 0.03),
                    crimson ? 0.080F : 0.070F,
                    crimson ? 225 : 255,
                    crimson ? 28 : 234,
                    crimson ? 36 : 48,
                    tick, 7.0F);
        }
    }

    @Nullable
    public static FullBodyPose evaluatePose(Player player, float partialTick, float limbSwingAmount, float ageInTicks) {
        MuramasaState st = STATES.get(player.getId());
        if (st == null) {
            if (!isHoldingMuramasa(player)) {
                return null;
            }
            st = new MuramasaState();
            st.wasHolding = true;
            st.lastSeenTick = clientTickCounter;
            fillKeyPose(st.lastPose, KP_SHEATHED_IDLE, 1.0F, 0.0F);
            STATES.put(player.getId(), st);
        }
        float stance = Mth.clamp(Mth.lerp(partialTick, st.prevStance, st.stance), 0.0F, 1.0F);
        if (stance <= 0.002F && !st.active) {
            return null;
        }

        float draw = smootherstep(Mth.clamp(Mth.lerp(partialTick, st.prevDrawBlend, st.drawBlend), 0.0F, 1.0F));
        float sprint = smootherstep(Mth.clamp(Mth.lerp(partialTick, st.prevSprint, st.sprint), 0.0F, 1.0F));
        float walkSpeed = player.walkAnimation.speed(partialTick);

        fillKeyPose(st.sheathedPose, KP_SHEATHED_IDLE, 1.0F, 0.0F);
        fillKeyPose(st.drawnPose, KP_CHUDAN_STANCE, 1.0F, 0.85F);
        st.basePose.copyFrom(st.sheathedPose);
        if (draw > 0.001F) {
            st.basePose.blendFrom(st.drawnPose, 1.0F - draw);
        }

        float sprintDrawW = sprint * SmoothAnimMath.smoothstep((draw - 0.35F) / 0.35F);
        if (sprintDrawW > 0.001F) {
            fillUprightSprintPose(st.sprintPose);
            st.basePose.blendFrom(st.sprintPose, 1.0F - sprintDrawW);
        }

        FullBodyPose out = st.outPose;
        if (st.active) {
            float alpha = SmoothAnimMath.progress(clientTickCounter, st.startTick, partialTick, Math.max(1.0F, st.durationTicks));
            fillActionPose(st.actionPose, st.move, alpha, st.hit1FromSheathed);
            out.copyFrom(st.actionPose);

            float enterSpan = Math.min(2.0F / Math.max(4.0F, st.durationTicks), 0.24F);
            if (st.move == MuramasaMoveType.CHIBURI_SHEATHE || st.move == MuramasaMoveType.IAIJUTSU_DRAW) {
                if (alpha < enterSpan && st.hasBlendFrom) {
                    out.blendFrom(st.blendFrom, smootherstep(alpha / enterSpan));
                } else if (alpha > 0.92F) {
                    out.blendFrom(st.sheathedPose, 1.0F - smootherstep((alpha - 0.92F) / 0.08F));
                }
            } else {
                if (alpha < enterSpan && st.hasBlendFrom) {
                    out.blendFrom(st.blendFrom, smootherstep(alpha / enterSpan));
                } else if (alpha > 0.86F) {
                    out.blendFrom(st.basePose, 1.0F - smootherstep((alpha - 0.86F) / 0.14F));
                }
            }
            out.isAttacking = true;
            out.overrideVanilla = true;
        } else {
            out.copyFrom(st.basePose);
            out.isAttacking = false;
            out.overrideVanilla = false;
            out.armWeight = smootherstep(stance);
            out.bodyX *= out.armWeight;
            out.bodyY *= out.armWeight;
            out.bodyZ *= out.armWeight;
            out.headAddX *= out.armWeight;
            out.headAddY *= out.armWeight;
            out.headAddZ *= out.armWeight;
            out.rightArmPosX *= out.armWeight;
            out.rightArmPosY *= out.armWeight;
            out.rightArmPosZ *= out.armWeight;
            out.leftArmPosX *= out.armWeight;
            out.leftArmPosY *= out.armWeight;
            out.leftArmPosZ *= out.armWeight;
            float standFactor = 1.0F - Mth.clamp(walkSpeed * 2.5F, 0.0F, 1.0F);
            out.legWeight = smootherstep(stance) * standFactor * (1.0F - sprint);
            out.kneeWeight *= out.legWeight;
            out.rootTranslateY *= out.legWeight;
            out.rootTranslateZ *= out.armWeight;
            out.rightLegPosY *= out.legWeight;
            out.rightLegPosZ *= out.legWeight;
            out.leftLegPosY *= out.legWeight;
            out.leftLegPosZ *= out.legWeight;
        }

        // Tuân thủ Zero-Jitter Weapon Standard: không bao giờ nghiêng lắc camera roll
        // trên các đòn đánh!
        out.firstPersonCameraRollDeg = 0.0F;

        st.lastPose.copyFrom(out);
        return out;
    }

    private static void fillActionPose(FullBodyPose p, MuramasaMoveType move, float alpha, boolean hit1FromSheathed) {
        p.reset();
        switch (move) {
            case COMBO_1, DRAW_STANCE -> {
                // HIT 1: Rút kiếm chém lướt ngang hơi chếch lên (1:1 Damascus HIT_1_DRAW, 0.40s
                // / 8 ticks)
                if (alpha < 0.30F) {
                    float u = smootherstep(alpha / 0.30F);
                    lerpKeyPose(p, hit1FromSheathed ? KP_SHEATHED_IDLE : KP_CHUDAN_STANCE, KP_H1_UNLOCK, u, 1.0F, 0.90F,
                            0.94F);
                } else if (alpha < 0.45F) {
                    float u = easeOutExpo((alpha - 0.30F) / 0.15F);
                    lerpKeyPose(p, KP_H1_UNLOCK, KP_H1_MID, u, 1.0F, 0.96F, 0.96F);
                    p.fovOffsetDeg = u * 2.4F;
                } else if (alpha < 0.60F) {
                    float u = easeOutExpo((alpha - 0.45F) / 0.15F);
                    lerpKeyPose(p, KP_H1_MID, KP_H1_END_HOLD, u, 1.0F, 0.96F, 0.96F);
                    p.fovOffsetDeg = 2.4F + Mth.sin(u * Mth.PI) * 1.4F;
                } else if (alpha < 0.85F) {
                    fillKeyPose(p, KP_H1_END_HOLD, 1.0F, 0.94F);
                    p.armWeight = 1.0F;
                    p.legWeight = 0.94F;
                } else {
                    float u = smootherstep((alpha - 0.85F) / 0.15F);
                    lerpKeyPose(p, KP_H1_END_HOLD, KP_CHUDAN_STANCE, u, 1.0F, 0.90F, 0.90F);
                }
            }
            case COMBO_2 -> {
                // HIT 2: Chém chéo Trên Phải -> Dưới Trái (1:1 Damascus HIT_2_DOWN_DIAG, 0.35s
                // / 7 ticks, 0 rung!)
                if (alpha < 0.286F) {
                    float u = smootherstep(alpha / 0.286F);
                    lerpKeyPose(p, KP_H1_END_HOLD, KP_H2_WINDUP, u, 1.0F, 0.92F, 0.94F);
                } else if (alpha < 0.571F) {
                    float s = easeOutExpo((alpha - 0.286F) / 0.285F);
                    if (s < 0.5F) {
                        lerpKeyPose(p, KP_H2_WINDUP, KP_H2_MID, s * 2.0F, 1.0F, 0.96F, 0.96F);
                    } else {
                        lerpKeyPose(p, KP_H2_MID, KP_H2_END, (s - 0.5F) * 2.0F, 1.0F, 0.96F, 0.96F);
                    }
                    p.fovOffsetDeg = Mth.sin(s * Mth.PI) * 2.6F;
                } else if (alpha < 0.829F) {
                    fillKeyPose(p, KP_H2_END, 1.0F, 0.96F);
                    p.armWeight = 1.0F;
                    p.legWeight = 0.96F;
                } else {
                    float u = smootherstep((alpha - 0.829F) / 0.171F);
                    lerpKeyPose(p, KP_H2_END, KP_CHUDAN_STANCE, u, 1.0F, 0.90F, 0.90F);
                }
            }
            case COMBO_3 -> {
                // HIT 3: Hất ngược Dưới Trái -> Trên Phải (1:1 Damascus HIT_3_UP_DIAG, 0.35s /
                // 7 ticks)
                if (alpha < 0.229F) {
                    float u = smootherstep(alpha / 0.229F);
                    lerpKeyPose(p, KP_H2_END, KP_H3_DIP_FLIP, u, 1.0F, 0.98F, 0.96F);
                } else if (alpha < 0.514F) {
                    float s = easeOutExpo((alpha - 0.229F) / 0.285F);
                    if (s < 0.5F) {
                        lerpKeyPose(p, KP_H3_DIP_FLIP, KP_H3_MID, s * 2.0F, 1.0F, 0.96F, 0.96F);
                    } else {
                        lerpKeyPose(p, KP_H3_MID, KP_H3_END_HIGH, (s - 0.5F) * 2.0F, 1.0F, 0.92F, 0.96F);
                    }
                    p.fovOffsetDeg = Mth.sin(s * Mth.PI) * 2.8F;
                } else if (alpha < 0.800F) {
                    fillKeyPose(p, KP_H3_END_HIGH, 1.0F, 0.92F);
                    p.armWeight = 1.0F;
                    p.legWeight = 0.92F;
                } else {
                    float u = smootherstep((alpha - 0.800F) / 0.200F);
                    lerpKeyPose(p, KP_H3_END_HIGH, KP_CHUDAN_STANCE, u, 1.0F, 0.88F, 0.88F);
                }
            }
            case COMBO_4 -> {
                // HIT 4: Bổ dọc dứt điểm toàn lực (1:1 Damascus HIT_4_FINISHER, 0.55s / 11
                // ticks, 0 rung!)
                if (alpha < 0.327F) {
                    float u = smootherstep(alpha / 0.327F);
                    lerpKeyPose(p, KP_H3_END_HIGH, KP_H4_OVERHEAD, u, 1.0F, 0.88F, 0.95F);
                } else if (alpha < 0.545F) {
                    float s = easeOutQuart((alpha - 0.327F) / 0.218F);
                    if (s < 0.48F) {
                        lerpKeyPose(p, KP_H4_OVERHEAD, KP_H4_MID, s / 0.48F, 1.0F, 1.0F, 1.0F);
                    } else {
                        lerpKeyPose(p, KP_H4_MID, KP_H4_IMPACT, (s - 0.48F) / 0.52F, 1.0F, 1.0F, 1.0F);
                    }
                    p.fovOffsetDeg = Mth.sin(s * Mth.PI) * 5.6F;
                } else if (alpha < 0.727F) {
                    fillKeyPose(p, KP_H4_IMPACT, 1.0F, 1.0F);
                    p.armWeight = 1.0F;
                    p.legWeight = 1.0F;
                } else {
                    float u = smootherstep((alpha - 0.727F) / 0.273F);
                    lerpKeyPose(p, KP_H4_IMPACT, KP_CHUDAN_STANCE, u, 1.0F, 0.95F, 0.95F);
                }
            }
            case IAIJUTSU_DRAW -> {
                // RMB — Nhất Đao Huyết Nguyện (Flash Trắng Mù Lòa 10s + Lướt Chém 14 block):
                // Gồng rút Iaido (0..30%) -> Bùng nổ Iaido Blink pose (30..56%) -> Trượt Noto
                // tra kiếm vào vỏ (56..100%)!
                if (alpha < 0.30F) {
                    float u = smootherstep(alpha / 0.30F);
                    lerpKeyPose(p, KP_SHEATHED_IDLE, KP_H1_UNLOCK, u, 1.0F, 0.92F, 0.94F);
                    p.fovOffsetDeg = -4.5F * u;
                } else if (alpha < 0.40F) {
                    float u = easeOutExpo((alpha - 0.30F) / 0.10F);
                    lerpKeyPose(p, KP_H1_UNLOCK, KP_IAIDO_BLINK_POSE, u, 1.0F, 0.96F, 0.96F);
                    p.fovOffsetDeg = Mth.lerp(u, -4.5F, +8.0F);
                } else if (alpha < 0.56F) {
                    fillKeyPose(p, KP_IAIDO_BLINK_POSE, 1.0F, 0.94F);
                    p.armWeight = 1.0F;
                    p.legWeight = 0.94F;
                    p.fovOffsetDeg = 8.0F * (1.0F - (alpha - 0.40F) / 0.16F);
                } else if (alpha < 0.72F) {
                    float u = smootherstep((alpha - 0.56F) / 0.16F);
                    lerpKeyPose(p, KP_IAIDO_BLINK_POSE, KP_CHIB_P2_NOTO_TIP, u, 1.0F, 0.72F, 0.80F);
                } else if (alpha < 0.92F) {
                    float push = smootherstep((alpha - 0.72F) / 0.20F);
                    lerpKeyPose(p, KP_CHIB_P2_NOTO_TIP, KP_CHIB_P3A_PAUSE, push, 1.0F, 0.45F, 0.70F);
                } else {
                    float lock = smootherstep((alpha - 0.92F) / 0.08F);
                    lerpKeyPose(p, KP_CHIB_P3A_PAUSE, KP_SHEATHED_IDLE, lock, 1.0F, (1.0F - lock) * 0.25F, 0.65F);
                }
            }
            case BLOOD_OATH_AWAKEN -> {
                // [R] — Huyết Thệ Yêu Đao: Dựng cao 2 tay tụ huyết quang -> trả mượt về
                // Chudan-no-kamae!
                if (alpha < 0.34F) {
                    float u = easeOutQuart(alpha / 0.34F);
                    lerpKeyPose(p, KP_CHUDAN_STANCE, KP_BLOOD_OATH_RAISE, u, 1.0F, 0.92F, 0.94F);
                    p.fovOffsetDeg = 7.0F * u;
                } else if (alpha < 0.68F) {
                    fillKeyPose(p, KP_BLOOD_OATH_RAISE, 1.0F, 0.94F);
                    p.armWeight = 1.0F;
                    p.legWeight = 0.94F;
                    p.fovOffsetDeg = 7.0F * (1.0F - (alpha - 0.34F) / 0.34F);
                } else {
                    float u = smootherstep((alpha - 0.68F) / 0.32F);
                    lerpKeyPose(p, KP_BLOOD_OATH_RAISE, KP_CHUDAN_STANCE, u, 1.0F, 0.88F, 0.88F);
                }
            }
            case CHIBURI_SHEATHE -> {
                // Vẩy máu Chiburi & Tra kiếm vào vỏ Koiguchi (1:1 Damascus CHIBURI_NOTO, 0.90s
                // / 18 ticks)
                if (alpha < 0.089F) {
                    float u = smootherstep(alpha / 0.089F);
                    lerpKeyPose(p, KP_CHUDAN_STANCE, KP_CHIB_P1A_TEMPLE, u, 1.0F, 0.70F, 0.78F);
                } else if (alpha < 0.167F) {
                    float flick = easeOutExpo((alpha - 0.089F) / 0.078F);
                    lerpKeyPose(p, KP_CHIB_P1A_TEMPLE, KP_CHIB_P1B_FLICK, flick, 1.0F, 0.65F, 0.76F);
                } else if (alpha < 0.278F) {
                    fillKeyPose(p, KP_CHIB_P1B_FLICK, 1.0F, 0.65F);
                    p.armWeight = 1.0F;
                    p.legWeight = 0.76F;
                } else if (alpha < 0.611F) {
                    float u = smootherstep((alpha - 0.278F) / 0.333F);
                    lerpKeyPose(p, KP_CHIB_P1B_FLICK, KP_CHIB_P2_NOTO_TIP, u, 1.0F, 0.55F, 0.72F);
                } else if (alpha < 0.889F) {
                    float push = smootherstep((alpha - 0.611F) / 0.278F);
                    lerpKeyPose(p, KP_CHIB_P2_NOTO_TIP, KP_CHIB_P3A_PAUSE, push, 1.0F, 0.35F, 0.68F);
                } else {
                    float lock = smootherstep((alpha - 0.889F) / 0.111F);
                    lerpKeyPose(p, KP_CHIB_P3A_PAUSE, KP_SHEATHED_IDLE, lock, 1.0F, (1.0F - lock) * 0.25F,
                            0.65F * (1.0F - lock * 0.5F));
                }
            }
        }
    }

    private static void fillKeyPose(FullBodyPose p, KeyPose k, float elbowW, float kneeW) {
        p.reset();
        p.rootTranslateY = k.rootY;
        p.bodyX = k.bodyX;
        p.bodyY = k.bodyY;
        p.bodyZ = k.bodyZ;
        p.headAddX = k.headX;
        p.headAddY = k.headY;

        p.rightLegX = k.rLegX;
        p.leftLegX = k.lLegX;
        p.rightLegZ = +0.10F;
        p.leftLegZ = -0.10F;
        p.rightKneeX = k.rKneeX;
        p.leftKneeX = k.lKneeX;
        p.kneeWeight = kneeW;

        p.rightArmX = k.rArmX;
        p.rightArmY = k.rArmY;
        p.rightArmZ = k.rArmZ;
        p.rightElbowX = k.rElbX;
        p.rightElbowY = k.rElbY;
        p.rightElbowZ = k.rElbZ;
        p.rightArmPosX = k.rPosX;
        p.rightArmPosZ = k.rPosZ;

        p.leftArmX = k.lArmX;
        p.leftArmY = k.lArmY;
        p.leftArmZ = k.lArmZ;
        p.leftElbowX = k.lElbX;
        p.leftElbowY = k.lElbY;
        p.leftElbowZ = k.lElbZ;
        p.leftArmPosX = k.lPosX;
        p.leftArmPosZ = k.lPosZ;
        p.elbowWeight = elbowW;

        p.rightBladePitchDeg = k.bladeP;
        p.rightBladeRollDeg = k.bladeR;
        p.rightBladeYawDeg = k.bladeY;
        p.rightBladeOffY = k.bladeOffY;
    }

    private static void lerpKeyPose(FullBodyPose p, KeyPose a, KeyPose b, float t,
            float elbowW, float kneeW, float legW) {
        p.reset();
        p.armWeight = 1.0F;
        p.legWeight = legW;
        p.elbowWeight = elbowW;
        p.kneeWeight = kneeW;

        p.rootTranslateY = Mth.lerp(t, a.rootY, b.rootY);
        p.bodyX = Mth.lerp(t, a.bodyX, b.bodyX);
        p.bodyY = Mth.lerp(t, a.bodyY, b.bodyY);
        p.bodyZ = Mth.lerp(t, a.bodyZ, b.bodyZ);
        p.headAddX = Mth.lerp(t, a.headX, b.headX);
        p.headAddY = Mth.lerp(t, a.headY, b.headY);

        p.rightLegX = Mth.lerp(t, a.rLegX, b.rLegX);
        p.leftLegX = Mth.lerp(t, a.lLegX, b.lLegX);
        p.rightLegZ = +0.11F;
        p.leftLegZ = -0.11F;
        p.rightKneeX = Mth.lerp(t, a.rKneeX, b.rKneeX);
        p.leftKneeX = Mth.lerp(t, a.lKneeX, b.lKneeX);

        p.rightArmX = Mth.lerp(t, a.rArmX, b.rArmX);
        p.rightArmY = Mth.lerp(t, a.rArmY, b.rArmY);
        p.rightArmZ = Mth.lerp(t, a.rArmZ, b.rArmZ);
        p.rightElbowX = Mth.lerp(t, a.rElbX, b.rElbX);
        p.rightElbowY = Mth.lerp(t, a.rElbY, b.rElbY);
        p.rightElbowZ = Mth.lerp(t, a.rElbZ, b.rElbZ);
        p.rightArmPosX = Mth.lerp(t, a.rPosX, b.rPosX);
        p.rightArmPosZ = Mth.lerp(t, a.rPosZ, b.rPosZ);

        p.leftArmX = Mth.lerp(t, a.lArmX, b.lArmX);
        p.leftArmY = Mth.lerp(t, a.lArmY, b.lArmY);
        p.leftArmZ = Mth.lerp(t, a.lArmZ, b.lArmZ);
        p.leftElbowX = Mth.lerp(t, a.lElbX, b.lElbX);
        p.leftElbowY = Mth.lerp(t, a.lElbY, b.lElbY);
        p.leftElbowZ = Mth.lerp(t, a.lElbZ, b.lElbZ);
        p.leftArmPosX = Mth.lerp(t, a.lPosX, b.lPosX);
        p.leftArmPosZ = Mth.lerp(t, a.lPosZ, b.lPosZ);

        p.rightBladePitchDeg = Mth.rotLerp(t, a.bladeP, b.bladeP);
        p.rightBladeRollDeg = Mth.rotLerp(t, a.bladeR, b.bladeR);
        p.rightBladeYawDeg = Mth.rotLerp(t, a.bladeY, b.bladeY);
        p.rightBladeOffY = Mth.lerp(t, a.bladeOffY, b.bladeOffY);
    }

    private static void fillUprightSprintPose(FullBodyPose p) {
        p.reset();
        p.rightArmX = -0.80F;
        p.rightArmY = -0.52F;
        p.rightArmZ = +0.12F;
        p.rightArmPosZ = +0.50F;

        p.leftArmX = -0.98F;
        p.leftArmY = +0.72F;
        p.leftArmZ = -0.10F;
        p.leftArmPosZ = -0.50F;

        p.rightBladePitchDeg = SPRINT_P;
        p.rightBladeRollDeg = SPRINT_R;
        p.rightBladeYawDeg = SPRINT_Y;
        p.rightBladeOffX = SPRINT_OFF_X;
        p.rightBladeOffY = SPRINT_OFF_Y;
        p.rightBladeOffZ = SPRINT_OFF_Z;
        p.fovOffsetDeg = 2.2F;
    }

    private static float smootherstep(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x * x * x * (x * (x * 6.0F - 15.0F) + 10.0F);
    }

    private static float easeOutQuart(float t) {
        float u = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - u * u * u * u;
    }

    private static float easeOutExpo(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x >= 1.0F ? 1.0F : 1.0F - (float) Math.pow(2.0, -10.0 * x);
    }
}
