package com.abyssalrpg.client.renderer.vfx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Bảng tra hình học tính sẵn (**Precomputed Geometry & Bézier LUT**) + bộ dựng **Ấn Ký Thần Thánh Thuật
 * (`SAO Sacred Arts Sigil`)** thuần hình học (không còn ngôi sao 5 cánh phương Tây!) dùng chung cho
 * {@link NightSkySkillRenderer}, {@link BlueRoseSkillRenderer} và {@link DualBladeSkillRenderer}:
 * - **100% Zero-Allocation** trong vòng lặp `render()`, **0 `pushPose/popPose`** cho từng chi tiết.
 * - **Distance LOD:** Tự động giảm một nửa số phân đoạn khi khoảng cách camera > `18.0 block` (`60–144 FPS`).
 */
final class KiritoVfxLut {
    /** Tâm cột trắng tinh khiết `(255,255,255,255)` của `beam.png` (64x64 tại x=31..32). */
    static final float SOLID_U = 0.50F;
    static final float SOLID_V = 0.50F;

    /** Ngưỡng Distance LOD (`18.0 block` -> `324.0`). */
    static final double LOD_DIST_SQ = 18.0 * 18.0;
    static final double MAX_VFX_DIST = 64.0;

    // ── Bảng màu chuẩn phim SAO: Alicization — War of Underworld ─────────────
    static final int[] RGB_NIGHT_VEIL     = { 5, 1, 16 };      // #050110 (mái vòm & màn sương bầu trời đêm alpha 0.30 -> 0)
    static final int[] RGB_GIGAS_CORE     = { 5, 0, 10 };      // #05000A (lõi 12 rễ cổ thụ Gigas Cedar đen tuyền alpha 0.94)
    static final int[] RGB_GIGAS_RIDGE    = { 74, 20, 140 };   // #4A148C (viền phản quang tím thẫm rất mảnh dọc sống rễ)
    static final int[] RGB_MEMORY_VIOLET  = { 234, 128, 252 }; // #EA80FC (ánh tím hồng pha nhẹ trong 28 sợi tơ vàng kim)
    static final int[] RGB_STAR_PALE_GOLD = { 255, 213, 79 };  // #FFD54F (48 đốm ký ức vàng kim bay lên)
    static final int[] RGB_STARRY_DOME    = { 7, 1, 18 };      // #070112
    static final int[] RGB_ABYSS_ROOT     = { 8, 0, 16 };      // #080010 (lõi kiếm khí đen)
    static final int[] RGB_NIGHT_SLASH_DARK = { 13, 2, 20 };   // #0D0214 (vệt chém đen tuyền Night Sky Sword)
    static final int[] RGB_RAZOR_NIGHT_CORE = { 8, 1, 18 };    // #080112 (lõi kiếm khí siêu mảnh Starburst / Eclipse / Double Circular)
    static final int[] RGB_OBSIDIAN_JET   = { 10, 2, 20 };     // #0A0214 (vệt chém & lốc đen tuyền Season 4)
    static final int[] RGB_ECLIPSE_CORE   = { 5, 0, 11 };      // #05000B (lõi đen tuyền Nhật Thực)
    static final int[] RGB_VORPAL_DARK    = { 34, 4, 58 };     // #22043A
    static final int[] RGB_SIGIL_DEEP   = { 74, 20, 140 };    // #4A148C (ấn ký tím thẫm)
    static final int[] RGB_NIGHT_SKY    = { 106, 27, 154 };   // #6A1B9A (viền rễ & cột kiếm khí)
    static final int[] RGB_SIGIL_BRIGHT = { 156, 39, 176 };   // #9C27B0 (ấn ký tím sáng)
    static final int[] RGB_CRIMSON      = { 255, 23, 68 };    // #FF1744 (viền đỏ thẫm Vorpal & Starburst)
    static final int[] RGB_GOLD         = { 255, 213, 79 };   // #FFD54F (ký ức vàng kim & sao)
    static final int[] RGB_AMBER_GOLD   = { 255, 171, 0 };    // #FFAB00 (đuôi sợi vàng kim)
    static final int[] RGB_FLASH_GOLD   = { 255, 248, 225 };  // #FFF8E1

    static final int[] RGB_SAPPHIRE     = { 13, 71, 161 };    // #0D47A1 (tâm hoa hồng xanh)
    static final int[] RGB_OCEAN_ICE    = { 2, 136, 209 };    // #0288D1 (đáy tinh thể băng)
    static final int[] RGB_BLUE_ROSE    = { 0, 176, 255 };    // #00B0FF (ấn ký & tầng giữa hoa hồng)
    static final int[] RGB_ICE_CYAN     = { 0, 229, 255 };    // #00E5FF (đỉnh tinh thể băng)
    static final int[] RGB_ICE_MIST     = { 224, 247, 250 };  // #E0F7FA (viền sáng băng & ấn ký trong)
    static final int[] RGB_FROST_SHEET  = { 179, 229, 252 };  // #B3E5FC (lớp mặt băng sương mờ alpha 0.20)
    static final int[] RGB_SNOW_WHITE   = { 255, 255, 255 };  // #FFFFFF (mép cánh ngoài & sao trắng)
    static final int[] RGB_ROSE_CRIMSON = { 255, 23, 68 };    // #FF1744 (chuyển sắc đỏ pha lê ở 1.1s -> 1.5s!)
    static final int[] RGB_ROSE_PINK    = { 245, 0, 87 };     // #F50057 (đỏ hồng pha lê rực sáng)
    static final int[] RGB_ROSE_MAGENTA = { 224, 64, 251 };   // #E040FB

    // ── Bảng lượng giác vòng tròn tĩnh ───────────────────────────────────────
    static final float[] QUAD_COS   = { 1.0F, 0.0F, -1.0F, 0.0F };
    static final float[] QUAD_SIN   = { 0.0F, 1.0F, 0.0F, -1.0F };
    static final float[] PENTA_COS  = new float[5];
    static final float[] PENTA_SIN  = new float[5];
    static final float[] HEX_COS    = new float[6];
    static final float[] HEX_SIN    = new float[6];
    static final float[] RING12_COS = new float[13];
    static final float[] RING12_SIN = new float[13];
    static final float[] RING18_COS = new float[19];
    static final float[] RING18_SIN = new float[19];
    static final float[] RING24_COS = new float[25];
    static final float[] RING24_SIN = new float[25];
    static final float[] RING36_COS = new float[37];
    static final float[] RING36_SIN = new float[37];

    // ── Bảng hệ số nội suy Bézier bậc 2 (High LOD=14 & Low LOD=7) ────────────
    static final int BEZ_HI = 14;
    static final int BEZ_LO = 7;
    static final float[] BEZ14_U   = new float[BEZ_HI + 1];
    static final float[] BEZ14_W0  = new float[BEZ_HI + 1];
    static final float[] BEZ14_W1  = new float[BEZ_HI + 1];
    static final float[] BEZ14_W2  = new float[BEZ_HI + 1];
    static final float[] BEZ14_SIN = new float[BEZ_HI + 1];

    static final float[] BEZ7_U    = new float[BEZ_LO + 1];
    static final float[] BEZ7_W0   = new float[BEZ_LO + 1];
    static final float[] BEZ7_W1   = new float[BEZ_LO + 1];
    static final float[] BEZ7_W2   = new float[BEZ_LO + 1];
    static final float[] BEZ7_SIN  = new float[BEZ_LO + 1];

    // ── Bảng LUT cung chém siêu mảnh thuôn nhọn 2 đầu (High LOD=10, Low LOD=6 — 0 tính sin trong vòng lặp!) ──
    static final int ARC_HI = 10;
    static final int ARC_LO = 6;
    static final float[] ARC10_U   = new float[ARC_HI + 1];
    static final float[] ARC10_SIN = new float[ARC_HI + 1];
    static final float[] ARC6_U    = new float[ARC_LO + 1];
    static final float[] ARC6_SIN  = new float[ARC_LO + 1];

    // ── Khuôn cánh Hoa Hồng 3D Cúp Khum (4 hàng dọc) ─────────────────────────
    static final float[] PETAL_Y     = { 0.00F, 0.34F, 0.74F, 1.00F };
    static final float[] PETAL_W     = { 0.14F, 0.92F, 1.00F, 0.36F };
    static final float[] PETAL_Z_MID = { 0.00F, -0.06F, -0.02F, +0.20F };
    static final float[] PETAL_Z_EDG = { 0.00F, +0.11F, +0.16F, +0.25F };

    // ── 48 Đốm Ký Ức Vàng Kim & Trắng Bạc (#FFD54F / #FFFFFF) Bay Lên Y: 0.2 -> 3.5b Rồi Hút Vào Kiếm ──
    static final int NIGHT_ORB_COUNT = 48;
    static final float[] NIGHT_ORB_AZ     = new float[NIGHT_ORB_COUNT];
    static final float[] NIGHT_ORB_RAD    = new float[NIGHT_ORB_COUNT];
    static final float[] NIGHT_ORB_Y0     = new float[NIGHT_ORB_COUNT];
    static final float[] NIGHT_ORB_Y1     = new float[NIGHT_ORB_COUNT];
    static final float[] NIGHT_ORB_SIZE   = new float[NIGHT_ORB_COUNT];
    static final float[] NIGHT_ORB_PHASE  = new float[NIGHT_ORB_COUNT];
    static final boolean[] NIGHT_ORB_GOLD = new boolean[NIGHT_ORB_COUNT];

    // ── 12 Nhánh Rễ Cổ Thụ Gigas Cedar Vươn Vòm (#05000A alpha 0.94 + viền mảnh #4A148C, R=3.0..5.8b, Y: 0.0->3.4b) ──
    static final int GIGAS_ROOT_COUNT = 12;
    static final float[] GIGAS_ROOT_ANG      = {
            0.12F, 0.61F, 1.18F, 1.66F, 2.21F, 2.74F,
            3.26F, 3.79F, 4.31F, 4.86F, 5.38F, 5.89F
    };
    static final float[] GIGAS_ROOT_START_R  = {
            3.35F, 5.18F, 4.05F, 5.65F, 3.15F, 4.88F,
            3.78F, 5.52F, 3.22F, 5.28F, 4.32F, 5.74F
    };
    static final float[] GIGAS_ROOT_PEAK_Y   = {
            2.82F, 3.38F, 2.52F, 3.24F, 2.96F, 3.40F,
            2.46F, 3.20F, 2.76F, 3.34F, 2.62F, 3.14F
    };
    static final float[] GIGAS_ROOT_INWARD   = {
            1.38F, 2.12F, 1.58F, 2.04F, 1.28F, 1.96F,
            1.48F, 2.16F, 1.32F, 2.00F, 1.64F, 2.10F
    };
    static final float[] GIGAS_ROOT_SWAY     = {
            +0.74F, -0.84F, +0.66F, -0.78F, +0.82F, -0.68F,
            +0.72F, -0.86F, +0.62F, -0.76F, +0.80F, -0.70F
    };
    static final float[] GIGAS_ROOT_BASE_RAD = {
            0.185F, 0.220F, 0.172F, 0.212F, 0.180F, 0.225F,
            0.168F, 0.210F, 0.178F, 0.218F, 0.175F, 0.205F
    };

    // ── 18 Dải Dây Leo Băng Có Gai Nhọn Tỏa Rộng Khắp Vòng Ấn 10.5b (Blue Rose Bloom) ──
    static final int ICE_VINE_COUNT = 18;
    static final float[] ICE_VINE_ANG  = new float[ICE_VINE_COUNT];
    static final float[] ICE_VINE_LEN  = new float[ICE_VINE_COUNT];
    static final float[] ICE_VINE_SWAY = new float[ICE_VINE_COUNT];

    // ── 9 Cụm Tinh Thể Pha Lê Lớn Quanh Rìa Ngoài Vòng Ấn Mở Rộng (R = 8.45 -> 10.15b, cao x1.25: 2.25 - 3.05b):
    //    Mỗi cụm gồm 1 trụ lục giác chính nghiêng tự nhiên + 3 mảnh pha lê con ở chân trụ + dây leo gai & 3–4 bông hồng leo quanh trụ!
    static final int BLOOM_CLUSTER_COUNT = 9;
    static final float[] BLOOM_CLUSTER_ANG        = { 0.18F, 0.89F, 1.58F, 2.28F, 2.98F, 3.68F, 4.38F, 5.08F, 5.78F };
    static final float[] BLOOM_CLUSTER_DIST       = { 9.10F, 9.85F, 8.65F, 9.65F, 8.85F, 9.95F, 8.75F, 9.55F, 9.25F };
    static final float[] BLOOM_CLUSTER_MAIN_H     = { 2.88F, 2.42F, 3.05F, 2.62F, 2.94F, 2.35F, 2.82F, 2.55F, 2.98F }; // x1.25 taller!
    static final float[] BLOOM_CLUSTER_MAIN_RAD   = { 0.32F, 0.27F, 0.34F, 0.29F, 0.33F, 0.27F, 0.31F, 0.28F, 0.33F };
    static final float[] BLOOM_CLUSTER_MAIN_TILT  = { 0.21F, 0.27F, 0.18F, 0.25F, 0.22F, 0.28F, 0.20F, 0.26F, 0.19F };
    static final int[]   BLOOM_CLUSTER_SUB_COUNT  = { 3, 3, 3, 3, 3, 3, 3, 3, 3 };
    static final int[]   BLOOM_CLUSTER_ROSE_COUNT = { 4, 3, 4, 4, 3, 4, 3, 4, 4 }; // 3–4 bông hồng băng leo quanh mỗi trụ pha lê!

    // ── 42 Bông Hồng Băng Pha Lê Dày Đặc Dọc 18 Nhánh Dây Leo Gai (từ tâm R=1.6b -> vành ngoài R=9.8b, đủ 3 cỡ: Hero / Medium / Bud!) ──
    static final int GARDEN_ROSE_COUNT = 42;
    static final float[] GARDEN_ROSE_ANG   = new float[GARDEN_ROSE_COUNT];
    static final float[] GARDEN_ROSE_DIST  = new float[GARDEN_ROSE_COUNT];
    static final float[] GARDEN_ROSE_Y     = new float[GARDEN_ROSE_COUNT];
    static final float[] GARDEN_ROSE_SCALE = new float[GARDEN_ROSE_COUNT];
    static final float[] GARDEN_ROSE_TILT  = new float[GARDEN_ROSE_COUNT];
    static final int[]   GARDEN_ROSE_VINE  = new int[GARDEN_ROSE_COUNT];
    static final float[] GARDEN_ROSE_FRAC  = new float[GARDEN_ROSE_COUNT];

    // ── 56 Cánh Hoa Hồng Băng Xanh Bay Xoáy Lên + 48 Đốm Băng Lấp Lánh Trên Vườn Hoa 10.5b ──
    static final int FROST_PETAL_COUNT = 56;
    static final float[] FROST_PETAL_AZ    = new float[FROST_PETAL_COUNT];
    static final float[] FROST_PETAL_RAD   = new float[FROST_PETAL_COUNT];
    static final float[] FROST_PETAL_Y0    = new float[FROST_PETAL_COUNT];
    static final float[] FROST_PETAL_Y1    = new float[FROST_PETAL_COUNT];
    static final float[] FROST_PETAL_SIZE  = new float[FROST_PETAL_COUNT];
    static final float[] FROST_PETAL_PHASE = new float[FROST_PETAL_COUNT];

    static final int FROST_MOTE_COUNT = 48;
    static final float[] FROST_MOTE_AZ    = new float[FROST_MOTE_COUNT];
    static final float[] FROST_MOTE_RAD   = new float[FROST_MOTE_COUNT];
    static final float[] FROST_MOTE_Y0    = new float[FROST_MOTE_COUNT];
    static final float[] FROST_MOTE_Y1    = new float[FROST_MOTE_COUNT];
    static final float[] FROST_MOTE_SIZE  = new float[FROST_MOTE_COUNT];
    static final float[] FROST_MOTE_PHASE = new float[FROST_MOTE_COUNT];

    // Legacy 6-node fallback array (giữ tương thích nếu có chỗ tham chiếu)
    static final int OPEN_ROSE_COUNT = 6;
    static final float[] OPEN_ROSE_ANG   = { 0.68F, 1.74F, 2.68F, 3.76F, 4.82F, 5.84F };
    static final float[] OPEN_ROSE_DIST  = { 3.25F, 4.65F, 3.08F, 5.22F, 3.82F, 4.92F };
    static final float[] OPEN_ROSE_Y     = { 0.24F, 0.56F, 0.72F, 0.34F, 0.64F, 0.44F };
    static final float[] OPEN_ROSE_SCALE = { 0.92F, 1.12F, 0.98F, 1.18F, 0.88F, 1.06F };
    static final float[] OPEN_ROSE_TILT  = {
            18.0F * Mth.DEG_TO_RAD, 29.0F * Mth.DEG_TO_RAD, 22.0F * Mth.DEG_TO_RAD,
            34.0F * Mth.DEG_TO_RAD, 16.0F * Mth.DEG_TO_RAD, 27.0F * Mth.DEG_TO_RAD
    };

    // ── 16 Hướng Quả Cầu Lồng Vết Chém Starburst Stream ──────────────────────
    static final float[] CAGE_YAWS = {
            0.0F, 48.0F, -52.0F, 104.0F, -108.0F, 24.0F, -76.0F, 146.0F,
            -28.0F, 84.0F, -142.0F, 36.0F, -98.0F, 164.0F, -62.0F, 122.0F
    };
    static final float[] CAGE_PITCHES = {
            16.0F, -32.0F, 44.0F, -24.0F, 38.0F, -48.0F, 14.0F, -36.0F,
            52.0F, -18.0F, 30.0F, -42.0F, 26.0F, -28.0F, 40.0F, -12.0F
    };
    static final float[] CAGE_ROLLS = {
            28.0F, -38.0F, 62.0F, -54.0F, 18.0F, -72.0F, 46.0F, -24.0F,
            78.0F, -64.0F, 34.0F, -48.0F, 58.0F, -32.0F, 70.0F, -42.0F
    };

    static {
        for (int i = 0; i < 5; i++) {
            float a = (Mth.TWO_PI * i) / 5.0F;
            PENTA_COS[i] = Mth.cos(a);
            PENTA_SIN[i] = Mth.sin(a);
        }
        for (int i = 0; i < 6; i++) {
            float a = (Mth.TWO_PI * i) / 6.0F;
            HEX_COS[i] = Mth.cos(a);
            HEX_SIN[i] = Mth.sin(a);
        }
        fillRing(RING12_COS, RING12_SIN, 12);
        fillRing(RING18_COS, RING18_SIN, 18);
        fillRing(RING24_COS, RING24_SIN, 24);
        fillRing(RING36_COS, RING36_SIN, 36);

        fillBezier(BEZ14_U, BEZ14_W0, BEZ14_W1, BEZ14_W2, BEZ14_SIN, BEZ_HI);
        fillBezier(BEZ7_U, BEZ7_W0, BEZ7_W1, BEZ7_W2, BEZ7_SIN, BEZ_LO);
        for (int i = 0; i <= ARC_HI; i++) {
            float u = i / (float) ARC_HI;
            ARC10_U[i] = u;
            ARC10_SIN[i] = (i == 0 || i == ARC_HI) ? 0.0F : Mth.sin(u * Mth.PI);
        }
        for (int i = 0; i <= ARC_LO; i++) {
            float u = i / (float) ARC_LO;
            ARC6_U[i] = u;
            ARC6_SIN[i] = (i == 0 || i == ARC_LO) ? 0.0F : Mth.sin(u * Mth.PI);
        }

        // Phân bố chuẩn góc vàng Fibonacci cho 48 đốm ký ức (#FFD54F vàng kim & #FFFFFF trắng bạc) bay từ Y=0.2 -> Y=3.5b!
        float goldenAngle = 2.3999632F;
        for (int i = 0; i < NIGHT_ORB_COUNT; i++) {
            float frac = (i + 0.5F) / NIGHT_ORB_COUNT;
            NIGHT_ORB_AZ[i]    = (i * goldenAngle) % Mth.TWO_PI;
            NIGHT_ORB_RAD[i]   = 1.10F + ((i * 11) % NIGHT_ORB_COUNT) / (float) NIGHT_ORB_COUNT * 4.65F; // 1.10 -> 5.75b
            NIGHT_ORB_Y0[i]    = 0.20F + ((i * 7) % 12) * 0.045F;                                        // Y khởi điểm 0.20..0.70b
            NIGHT_ORB_Y1[i]    = 1.55F + frac * 1.95F;                                                   // Y bay lên 1.55..3.50b!
            NIGHT_ORB_SIZE[i]  = 0.032F + (i % 4) * 0.008F;                                              // Đốm sáng tinh tế
            NIGHT_ORB_PHASE[i] = (i * 1.618F) % Mth.TWO_PI;
            NIGHT_ORB_GOLD[i]  = (i % 3 != 0);                                                           // ~2/3 vàng kim #FFD54F, 1/3 trắng bạc #FFFFFF
        }

        for (int i = 0; i < ICE_VINE_COUNT; i++) {
            ICE_VINE_ANG[i] = (Mth.TWO_PI * i) / ICE_VINE_COUNT + ((i % 2 == 0) ? 0.11F : -0.09F);
            ICE_VINE_LEN[i] = 8.15F + (i % 3) * 0.98F; // 8.15 -> 10.11b chạm sát vành ngoài 10.5b!
            ICE_VINE_SWAY[i] = (i % 2 == 0) ? +1.0F : -1.0F;
        }

        // Phân bố dày đặc 42 bông hồng băng 3D dọc theo tất cả 18 nhánh dây leo (từ tâm 1.7b ra tới rìa 9.8b)
        // với 3 kích cỡ đa dạng: Hoa Đại (Hero 1.12..1.38), Hoa Trung (0.78..1.05), Nụ Nhỏ (0.50..0.72)!
        for (int i = 0; i < GARDEN_ROSE_COUNT; i++) {
            int vineIdx = (i * 5 + (i / 18) * 3) % ICE_VINE_COUNT;
            int ringBand = i % 3; // 0: nội khu (1.8..4.0b), 1: trung khu (4.2..7.2b), 2: ngoại khu (7.4..9.7b)
            float frac = switch (ringBand) {
                case 0 -> 0.20F + ((i * 7) % 11) * 0.024F;
                case 1 -> 0.46F + ((i * 11) % 13) * 0.022F;
                default -> 0.72F + ((i * 5) % 11) * 0.023F;
            };
            float dist = Mth.clamp(0.40F + frac * (ICE_VINE_LEN[vineIdx] - 0.40F), 1.65F, 9.85F);
            float angJitter = (((i * 13) % 9) - 4) * 0.042F;
            GARDEN_ROSE_VINE[i]  = vineIdx;
            GARDEN_ROSE_FRAC[i]  = frac;
            GARDEN_ROSE_ANG[i]   = ICE_VINE_ANG[vineIdx] + angJitter;
            GARDEN_ROSE_DIST[i]  = dist;
            int sizeTier = i % 5; // 0: Hero lớn, 1-2: Medium vừa, 3-4: Bud nhỏ duyên dáng
            if (sizeTier == 0) {
                GARDEN_ROSE_SCALE[i] = 1.14F + ((i * 3) % 5) * 0.060F; // 1.14 -> 1.38
                GARDEN_ROSE_Y[i]     = 0.46F + ((i * 5) % 6) * 0.072F; // 0.46 -> 0.82b
            } else if (sizeTier <= 2) {
                GARDEN_ROSE_SCALE[i] = 0.80F + ((i * 7) % 6) * 0.048F; // 0.80 -> 1.04
                GARDEN_ROSE_Y[i]     = 0.28F + ((i * 3) % 6) * 0.062F; // 0.28 -> 0.59b
            } else {
                GARDEN_ROSE_SCALE[i] = 0.52F + ((i * 5) % 5) * 0.048F; // 0.52 -> 0.71
                GARDEN_ROSE_Y[i]     = 0.16F + ((i * 7) % 5) * 0.042F; // 0.16 -> 0.33b
            }
            GARDEN_ROSE_TILT[i] = (14.0F + ((i * 11) % 23)) * Mth.DEG_TO_RAD; // Nghiêng tự nhiên 14°..36°!
        }

        // 56 Cánh hoa hồng băng xanh bay xoáy lên khắp vườn hoa 10.5b
        for (int i = 0; i < FROST_PETAL_COUNT; i++) {
            float frac = (i + 0.5F) / FROST_PETAL_COUNT;
            FROST_PETAL_AZ[i]    = (i * goldenAngle + 0.41F) % Mth.TWO_PI;
            FROST_PETAL_RAD[i]   = 1.20F + ((i * 13) % FROST_PETAL_COUNT) / (float) FROST_PETAL_COUNT * 8.95F; // 1.2 -> 10.15b
            FROST_PETAL_Y0[i]    = 0.18F + ((i * 5) % 10) * 0.065F;
            FROST_PETAL_Y1[i]    = 1.45F + frac * 2.25F; // Bay lượn lên cao 1.45..3.70b!
            FROST_PETAL_SIZE[i]  = 0.068F + (i % 4) * 0.020F;
            FROST_PETAL_PHASE[i] = (i * 1.414F) % Mth.TWO_PI;
        }

        // 48 Đốm băng lấp lánh nhẹ trên mặt sương & quanh trụ pha lê
        for (int i = 0; i < FROST_MOTE_COUNT; i++) {
            float frac = (i + 0.5F) / FROST_MOTE_COUNT;
            FROST_MOTE_AZ[i]    = (i * goldenAngle + 1.17F) % Mth.TWO_PI;
            FROST_MOTE_RAD[i]   = 0.90F + ((i * 17) % FROST_MOTE_COUNT) / (float) FROST_MOTE_COUNT * 9.35F;
            FROST_MOTE_Y0[i]    = 0.15F + ((i * 7) % 11) * 0.055F;
            FROST_MOTE_Y1[i]    = 1.10F + frac * 2.15F;
            FROST_MOTE_SIZE[i]  = 0.030F + (i % 3) * 0.011F;
            FROST_MOTE_PHASE[i] = (i * 1.91F) % Mth.TWO_PI;
        }
    }

    private KiritoVfxLut() {}

    private static void fillRing(float[] cosArr, float[] sinArr, int segs) {
        for (int i = 0; i <= segs; i++) {
            float a = (Mth.TWO_PI * i) / segs;
            cosArr[i] = (i == segs) ? 1.0F : Mth.cos(a);
            sinArr[i] = (i == segs) ? 0.0F : Mth.sin(a);
        }
    }

    private static void fillBezier(float[] uArr, float[] w0, float[] w1, float[] w2, float[] sinArr, int segs) {
        for (int i = 0; i <= segs; i++) {
            float t = i / (float) segs;
            float inv = 1.0F - t;
            uArr[i] = t;
            w0[i] = inv * inv;
            w1[i] = 2.0F * inv * t;
            w2[i] = t * t;
            sinArr[i] = Mth.sin(t * Mth.PI);
        }
    }

    static boolean isFarLod(Vec3 camPos, double wx, double wy, double wz) {
        double dx = wx - camPos.x;
        double dy = wy - camPos.y;
        double dz = wz - camPos.z;
        return (dx * dx + dy * dy + dz * dz) > LOD_DIST_SQ;
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 1. SAO SACRED ARTS SIGIL (THUẦN HÌNH HỌC — 0 NGÔI SAO 5 CÁNH PHƯƠNG TÂY!)
    //    3 vòng tròn đồng tâm mảnh + vạch chia độ cổ ngữ + 2 hình vuông/thoi xoay ngược chiều
    // ═════════════════════════════════════════════════════════════════════════

    /**
     * Dựng **Ấn Ký Thần Thánh Thuật (`SAO Sacred Arts Sigil`)** sắc nét trực tiếp vào `viewMat` (0 `pushPose`, 0 texture):
     * - 3 vòng tròn đồng tâm thanh mảnh (`1.00R`, `0.84R`, `0.56R`).
     * - Viền chia vạch độ cổ ngữ sắc nét giữa vòng ngoài & vòng giữa.
     * - 2 hình vuông/hình thoi lồng ghép xoay ngược chiều nhau ở tâm (`0.54R`).
     * - Hỗ trợ cả nằm ngang trên mặt đất, dựng đứng (Vorpal / Starburst) và chia 2 nửa màu nhị nguyên (`splitDual`).
     */
    static final int SIGIL_MODE_SINGLE = 0;
    /** Nhị nguyên Starburst Stream: nửa Đen-Vàng (#0A0214 / #FFD54F), nửa Xanh Băng (#00E5FF / #FFFFFF). */
    static final int SIGIL_MODE_DUAL_BLACK_GOLD = 1;
    /** Nhị nguyên Cross Block phòng thủ: nửa Vàng-Tím (#9C27B0 / #FFD54F), nửa Xanh Băng (#00B0FF / #E0F7FA). */
    static final int SIGIL_MODE_DUAL_GOLD_VIOLET = 2;
    /** Perfect Parry Flash: rực sáng Vàng Kim (#FFF3B0 / #FFFFFF) – Xanh Băng (#00E5FF / #FFD54F) tại giao điểm 2 kiếm! */
    static final int SIGIL_MODE_PARRY_FLASH = 3;

    static void emitSacredArtsSigil(VertexConsumer vc, Matrix4f mat,
                                    float cx, float cy, float cz,
                                    float axX, float axY, float axZ,
                                    float ayX, float ayY, float ayZ,
                                    float radius, float spinRad, int alpha,
                                    int[] outerRgb, int[] innerRgb,
                                    boolean splitDual, boolean lowLod) {
        emitSacredArtsSigil(vc, mat, cx, cy, cz, axX, axY, axZ, ayX, ayY, ayZ,
                radius, spinRad, alpha, outerRgb, innerRgb,
                splitDual ? SIGIL_MODE_DUAL_BLACK_GOLD : SIGIL_MODE_SINGLE, lowLod);
    }

    static void emitSacredArtsSigil(VertexConsumer vc, Matrix4f mat,
                                    float cx, float cy, float cz,
                                    float axX, float axY, float axZ,
                                    float ayX, float ayY, float ayZ,
                                    float radius, float spinRad, int alpha,
                                    int[] outerRgb, int[] innerRgb,
                                    int splitMode, boolean lowLod) {
        if (alpha <= 2 || radius <= 0.05F) return;
        boolean splitDual = (splitMode != SIGIL_MODE_SINGLE);
        int[] rightOuter = switch (splitMode) {
            case SIGIL_MODE_PARRY_FLASH -> RGB_FLASH_GOLD;
            case SIGIL_MODE_DUAL_GOLD_VIOLET -> RGB_SIGIL_BRIGHT;
            default -> RGB_OBSIDIAN_JET;
        };
        int[] rightInner = (splitMode == SIGIL_MODE_PARRY_FLASH) ? RGB_SNOW_WHITE : RGB_GOLD;
        int[] leftOuter = switch (splitMode) {
            case SIGIL_MODE_PARRY_FLASH -> RGB_ICE_CYAN;
            case SIGIL_MODE_DUAL_GOLD_VIOLET -> RGB_BLUE_ROSE;
            default -> RGB_ICE_CYAN;
        };
        int[] leftInner = switch (splitMode) {
            case SIGIL_MODE_PARRY_FLASH -> RGB_FLASH_GOLD;
            case SIGIL_MODE_DUAL_GOLD_VIOLET -> RGB_ICE_MIST;
            default -> RGB_SNOW_WHITE;
        };

        int segs = lowLod ? 18 : 36;
        float[] rCos = lowLod ? RING18_COS : RING36_COS;
        float[] rSin = lowLod ? RING18_SIN : RING36_SIN;

        float cs = Mth.cos(spinRad), sn = Mth.sin(spinRad);
        float strokeOuter = Math.max(0.024F, radius * 0.022F);
        float strokeMid   = Math.max(0.018F, radius * 0.016F);
        float strokeInner = Math.max(0.015F, radius * 0.014F);

        int alphaOuter = alpha;
        int alphaMid   = Mth.clamp(Math.round(alpha * 0.90F), 0, 210);
        int alphaInner = Mth.clamp(Math.round(alpha * 0.85F), 0, 200);

        // 1. Ba vòng tròn đồng tâm thanh mảnh + viền chia vạch độ cổ ngữ!
        float r1Out = radius,         r1In = radius - strokeOuter;
        float r2Out = radius * 0.84F, r2In = r2Out - strokeMid;
        float r3Out = radius * 0.56F, r3In = r3Out - strokeInner;

        for (int i = 0; i < segs; i++) {
            float c0 = rCos[i] * cs - rSin[i] * sn;
            float s0 = rSin[i] * cs + rCos[i] * sn;
            float c1 = rCos[i + 1] * cs - rSin[i + 1] * sn;
            float s1 = rSin[i + 1] * cs + rCos[i + 1] * sn;

            int[] ringColOuter = outerRgb;
            int[] ringColInner = innerRgb;
            if (splitDual) {
                float midX = 0.5F * (c0 + c1);
                boolean leftIce = (midX >= 0.0F);
                ringColOuter = leftIce ? leftOuter : rightOuter;
                ringColInner = leftIce ? leftInner : rightInner;
            }

            emitSigilArcSeg(vc, mat, cx, cy, cz, axX, axY, axZ, ayX, ayY, ayZ,
                    c0, s0, c1, s1, r1In, r1Out, ringColOuter, alphaOuter);
            emitSigilArcSeg(vc, mat, cx, cy, cz, axX, axY, axZ, ayX, ayY, ayZ,
                    c0, s0, c1, s1, r2In, r2Out, ringColInner, alphaMid);
            emitSigilArcSeg(vc, mat, cx, cy, cz, axX, axY, axZ, ayX, ayY, ayZ,
                    c0, s0, c1, s1, r3In, r3Out, ringColInner, alphaInner);

            float tickIn = radius * ((i % 3 == 0) ? 0.845F : 0.885F);
            float tickOut = radius * ((i % 3 == 0) ? 0.975F : 0.955F);
            float tickHalfW = Math.max(0.012F, radius * ((i % 3 == 0) ? 0.010F : 0.006F));
            emitSigilLine(vc, mat, cx, cy, cz, axX, axY, axZ, ayX, ayY, ayZ,
                    c0 * tickIn, s0 * tickIn, c0 * tickOut, s0 * tickOut,
                    tickHalfW, (i % 3 == 0) ? ringColInner : ringColOuter, alphaMid);

            if ((i & 1) == 0 && !lowLod) {
                float cm = 0.5F * (c0 + c1), sm = 0.5F * (s0 + s1);
                float barR = radius * 0.91F;
                float bx0 = c0 * barR, by0 = s0 * barR;
                float bx1 = cm * barR, by1 = sm * barR;
                emitSigilLine(vc, mat, cx, cy, cz, axX, axY, axZ, ayX, ayY, ayZ,
                        bx0, by0, bx1, by1, tickHalfW * 0.75F, ringColInner, Math.round(alphaMid * 0.78F));
            }
        }

        // 2. Hai hình vuông / hình thoi lồng ghép xoay NGƯỢC CHIỀU nhau ở tâm (0.55R)!
        float sqR = radius * 0.55F;
        float sqHalfW = Math.max(0.016F, radius * 0.013F);
        emitSigilSquare(vc, mat, cx, cy, cz, axX, axY, axZ, ayX, ayY, ayZ,
                sqR, spinRad * 1.35F, sqHalfW, splitDual ? rightInner : outerRgb, splitDual ? leftInner : innerRgb,
                splitDual, alphaOuter);
        emitSigilSquare(vc, mat, cx, cy, cz, axX, axY, axZ, ayX, ayY, ayZ,
                sqR, -spinRad * 1.35F + (Mth.PI * 0.25F), sqHalfW, splitDual ? rightInner : innerRgb,
                splitDual ? leftOuter : outerRgb, splitDual, alphaOuter);

        // 3. Điểm nhấn sao vàng / pha lê dọc vành khi là Ấn Ký Nhị Nguyên
        if (splitDual && !lowLod) {
            for (int k = 0; k < 8; k++) {
                float a = (Mth.TWO_PI * k) / 8.0F + spinRad * 0.6F;
                float ca = Mth.cos(a), sa = Mth.sin(a);
                float px = cx + (axX * ca + ayX * sa) * (radius * 0.70F);
                float py = cy + (axY * ca + ayY * sa) * (radius * 0.70F);
                float pz = cz + (axZ * ca + ayZ * sa) * (radius * 0.70F);
                boolean leftIce = (ca >= 0.0F);
                int[] nodeCol = leftIce ? leftInner : RGB_GOLD;
                emitGlintCross(vc, mat, px, py, pz, radius * 0.042F, nodeCol, Math.min(240, alpha + 45));
            }
        }
    }

    private static void emitSigilArcSeg(VertexConsumer vc, Matrix4f mat,
                                        float cx, float cy, float cz,
                                        float axX, float axY, float axZ,
                                        float ayX, float ayY, float ayZ,
                                        float c0, float s0, float c1, float s1,
                                        float rIn, float rOut, int[] rgb, int a) {
        float x0 = cx + (axX * c0 + ayX * s0) * rIn;
        float y0 = cy + (axY * c0 + ayY * s0) * rIn;
        float z0 = cz + (axZ * c0 + ayZ * s0) * rIn;

        float x1 = cx + (axX * c0 + ayX * s0) * rOut;
        float y1 = cy + (axY * c0 + ayY * s0) * rOut;
        float z1 = cz + (axZ * c0 + ayZ * s0) * rOut;

        float x2 = cx + (axX * c1 + ayX * s1) * rOut;
        float y2 = cy + (axY * c1 + ayY * s1) * rOut;
        float z2 = cz + (axZ * c1 + ayZ * s1) * rOut;

        float x3 = cx + (axX * c1 + ayX * s1) * rIn;
        float y3 = cy + (axY * c1 + ayY * s1) * rIn;
        float z3 = cz + (axZ * c1 + ayZ * s1) * rIn;

        addSolidQuad(vc, mat, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, rgb[0], rgb[1], rgb[2], a);
    }

    private static void emitSigilSquare(VertexConsumer vc, Matrix4f mat,
                                        float cx, float cy, float cz,
                                        float axX, float axY, float axZ,
                                        float ayX, float ayY, float ayZ,
                                        float radius, float rotRad, float halfW,
                                        int[] colA, int[] colB, boolean splitDual, int alpha) {
        for (int i = 0; i < 4; i++) {
            float a0 = rotRad + i * Mth.HALF_PI;
            float a1 = rotRad + (i + 1) * Mth.HALF_PI;
            float u0 = Mth.cos(a0) * radius, v0 = Mth.sin(a0) * radius;
            float u1 = Mth.cos(a1) * radius, v1 = Mth.sin(a1) * radius;
            int[] col = colA;
            if (splitDual) {
                col = ((u0 + u1) >= 0.0F) ? colB : colA;
            } else if ((i & 1) == 1) {
                col = colB;
            }
            emitSigilLine(vc, mat, cx, cy, cz, axX, axY, axZ, ayX, ayY, ayZ, u0, v0, u1, v1, halfW, col, alpha);
        }
    }

    private static void emitSigilLine(VertexConsumer vc, Matrix4f mat,
                                      float cx, float cy, float cz,
                                      float axX, float axY, float axZ,
                                      float ayX, float ayY, float ayZ,
                                      float u0, float v0, float u1, float v1,
                                      float halfW, int[] rgb, int alpha) {
        float du = u1 - u0, dv = v1 - v0;
        float len = Mth.sqrt(du * du + dv * dv);
        if (len < 1e-4F) return;
        float pu = (-dv / len) * halfW;
        float pv = (du / len) * halfW;

        float x0 = cx + axX * (u0 - pu) + ayX * (v0 - pv);
        float y0 = cy + axY * (u0 - pu) + ayY * (v0 - pv);
        float z0 = cz + axZ * (u0 - pu) + ayZ * (v0 - pv);

        float x1 = cx + axX * (u0 + pu) + ayX * (v0 + pv);
        float y1 = cy + axY * (u0 + pu) + ayY * (v0 + pv);
        float z1 = cz + axZ * (u0 + pu) + ayZ * (v0 + pv);

        float x2 = cx + axX * (u1 + pu) + ayX * (v1 + pv);
        float y2 = cy + axY * (u1 + pu) + ayY * (v1 + pv);
        float z2 = cz + axZ * (u1 + pu) + ayZ * (v1 + pv);

        float x3 = cx + axX * (u1 - pu) + ayX * (v1 - pv);
        float y3 = cy + axY * (u1 - pu) + ayY * (v1 - pv);
        float z3 = cz + axZ * (u1 - pu) + ayZ * (v1 - pv);

        addSolidQuad(vc, mat, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, rgb[0], rgb[1], rgb[2], alpha);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 2. ZERO-ALLOCATION PRIMITIVE EMITTERS
    // ═════════════════════════════════════════════════════════════════════════

    /** Đốm sao / hạt sáng hình chữ thập tinh tế 3D (2 mặt chéo chữ +, 0 pushPose, 0 alloc!). */
    static void emitGlintCross(VertexConsumer vc, Matrix4f mat,
                               float cx, float cy, float cz, float halfSize,
                               int[] rgb, int alpha) {
        float thin = halfSize * 0.28F;
        // Cánh đứng XY
        addSolidQuad(vc, mat,
                cx - thin, cy, cz, cx, cy + halfSize, cz,
                cx + thin, cy, cz, cx, cy - halfSize, cz,
                rgb[0], rgb[1], rgb[2], alpha);
        // Cánh ngang XZ
        addSolidQuad(vc, mat,
                cx - halfSize, cy, cz, cx, cy, cz + thin,
                cx + halfSize, cy, cz, cx, cy, cz - thin,
                rgb[0], rgb[1], rgb[2], alpha);
        // Cánh đứng ZY
        addSolidQuad(vc, mat,
                cx, cy, cz - thin, cx, cy + halfSize, cz,
                cx, cy, cz + thin, cx, cy - halfSize, cz,
                rgb[0], rgb[1], rgb[2], alpha);
    }

    static void addSolidGradQuad(VertexConsumer vc, Matrix4f mat,
                                 float x0, float y0, float z0,
                                 float x1, float y1, float z1,
                                 float x2, float y2, float z2,
                                 float x3, float y3, float z3,
                                 int r0, int g0, int b0, int a0,
                                 int r1, int g1, int b1, int a1) {
        vc.addVertex(mat, x0, y0, z0).setColor(r0, g0, b0, a0).setUv(SOLID_U, SOLID_V)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
        vc.addVertex(mat, x1, y1, z1).setColor(r0, g0, b0, a0).setUv(SOLID_U, SOLID_V)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
        vc.addVertex(mat, x2, y2, z2).setColor(r1, g1, b1, a1).setUv(SOLID_U, SOLID_V)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
        vc.addVertex(mat, x3, y3, z3).setColor(r1, g1, b1, a1).setUv(SOLID_U, SOLID_V)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
    }

    static void addSolidQuad(VertexConsumer vc, Matrix4f mat,
                             float x0, float y0, float z0,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3,
                             int r, int g, int b, int a) {
        addSolidGradQuad(vc, mat, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b, a, r, g, b, a);
    }

    static void addBeamGradQuad(VertexConsumer vc, Matrix4f mat,
                                float x0, float y0, float z0,
                                float x1, float y1, float z1,
                                float x2, float y2, float z2,
                                float x3, float y3, float z3,
                                float v0, float v1,
                                int r0, int g0, int b0, int a0,
                                int r1, int g1, int b1, int a1) {
        vc.addVertex(mat, x0, y0, z0).setColor(r0, g0, b0, a0).setUv(0.08F, v0)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
        vc.addVertex(mat, x1, y1, z1).setColor(r0, g0, b0, a0).setUv(0.92F, v0)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
        vc.addVertex(mat, x2, y2, z2).setColor(r1, g1, b1, a1).setUv(0.92F, v1)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
        vc.addVertex(mat, x3, y3, z3).setColor(r1, g1, b1, a1).setUv(0.08F, v1)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
    }

    static void addBeamQuad(VertexConsumer vc, Matrix4f mat,
                            float x0, float y0, float z0,
                            float x1, float y1, float z1,
                            float x2, float y2, float z2,
                            float x3, float y3, float z3,
                            float v0, float v1, int r, int g, int b, int a) {
        addBeamGradQuad(vc, mat, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, v0, v1, r, g, b, a, r, g, b, a);
    }

    static void addUvQuad(VertexConsumer vc, Matrix4f mat,
                          float x0, float y0, float z0,
                          float x1, float y1, float z1,
                          float x2, float y2, float z2,
                          float x3, float y3, float z3,
                          float uMin, float uMax, int r, int g, int b, int a) {
        addUvGradQuad(vc, mat, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3,
                uMin, uMax, r, g, b, a, r, g, b, a);
    }

    /** Vẽ quad dải chém có chuyển sắc sắc nét từ lõi trong (`inRgb`) ra viền lưỡi ngoài (`outRgb`) — 1 draw call duy nhất! */
    static void addUvGradQuad(VertexConsumer vc, Matrix4f mat,
                              float x0, float y0, float z0,
                              float x1, float y1, float z1,
                              float x2, float y2, float z2,
                              float x3, float y3, float z3,
                              float uMin, float uMax,
                              int ir, int ig, int ib, int ia,
                              int or, int og, int ob, int oa) {
        vc.addVertex(mat, x0, y0, z0).setColor(ir, ig, ib, ia).setUv(uMin, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
        vc.addVertex(mat, x1, y1, z1).setColor(or, og, ob, oa).setUv(uMin, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
        vc.addVertex(mat, x2, y2, z2).setColor(or, og, ob, oa).setUv(uMax, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
        vc.addVertex(mat, x3, y3, z3).setColor(ir, ig, ib, ia).setUv(uMax, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
    }

    /** Vẽ mảnh pha lê 3D hình thoi 8 mặt trực tiếp vào `viewMat` (0 pushPose, 0 alloc!). */
    static void emitRotatedDiamondShard(VertexConsumer vc, Matrix4f mat,
                                        float cx, float cy, float cz,
                                        float yawRad, float pitchRad,
                                        float radius, float halfH,
                                        int rLow, int gLow, int bLow,
                                        int rHigh, int gHigh, int bHigh, int a) {
        float cyaw = Mth.cos(yawRad), syaw = Mth.sin(yawRad);
        float cp = Mth.cos(pitchRad), sp = Mth.sin(pitchRad);

        float rx = cyaw,      ry = 0.0F,  rz = -syaw;
        float ux = syaw * sp, uy = cp,    uz = cyaw * sp;
        float fx = syaw * cp, fy = -sp,   fz = cyaw * cp;

        float topX = cx + ux * halfH, topY = cy + uy * halfH, topZ = cz + uz * halfH;
        float botX = cx - ux * halfH, botY = cy - uy * halfH, botZ = cz - uz * halfH;

        for (int i = 0; i < 4; i++) {
            int next = (i + 1) & 3;
            float q0c = QUAD_COS[i] * radius, q0s = QUAD_SIN[i] * radius;
            float q1c = QUAD_COS[next] * radius, q1s = QUAD_SIN[next] * radius;

            float x0 = cx + rx * q0c + fx * q0s;
            float y0 = cy + ry * q0c + fy * q0s;
            float z0 = cz + rz * q0c + fz * q0s;

            float x1 = cx + rx * q1c + fx * q1s;
            float y1 = cy + ry * q1c + fy * q1s;
            float z1 = cz + rz * q1c + fz * q1s;

            float shade = (i % 2 == 0) ? 1.0F : 0.86F;
            int rl = Math.round(rLow * shade), gl = Math.round(gLow * shade), bl = Math.round(bLow * shade);

            addSolidGradQuad(vc, mat, x0, y0, z0, x1, y1, z1, topX, topY, topZ, topX, topY, topZ,
                    rl, gl, bl, a, rHigh, gHigh, bHigh, a);
            addSolidGradQuad(vc, mat, x1, y1, z1, x0, y0, z0, botX, botY, botZ, botX, botY, botZ,
                    rl, gl, bl, a, rLow, gLow, bLow, a);
        }
    }
}
