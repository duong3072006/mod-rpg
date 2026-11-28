package com.abyssalrpg.combat;

/**
 * Toàn bộ bộ động tác chiến đấu, phòng thủ & combo mở rộng của **Togetsu (Sunraku Style)**:
 * - **Phần I — Dạng Song Kiếm**: 5 hit cơ bản (`DUAL_1..5`), 5 Thế Đỡ (`DUAL_GUARD_PARRY`, `DUAL_GUARD_GALE_STEP`),
 *   và 4 nhánh mở rộng (`DUAL_FLURRY`, `DUAL_WALTZ`, `DUAL_BACKSTAB`, `DUAL_AIR_1..3`).
 * - **Biến hình**: `FUSE_TRANSFORM` (`0.50s`), `UNFUSE_SPLIT` (`0.40s`).
 * - **Phần II — Dạng Hợp Thể (`Twin Moon`)**: 4 hit cơ bản (`FUSED_1..4`), Tuyệt kỹ `CRESCENT_VORTEX` (`1.60s`),
 *   và 4 nhánh mở rộng (`FUSED_BUZZSAW`, `FUSED_BOOMERANG`, `FUSED_LAUNCHER`, `FUSED_AIR_1..3`).
 */
public enum TogetsuMoveType {
    // --- PHẦN I: DẠNG SONG KIẾM CƠ BẢN (5 HIT) ---
    DUAL_1(0, 5.0F),
    DUAL_2(1, 5.0F),
    DUAL_3(2, 6.4F),
    DUAL_4(3, 5.6F),
    DUAL_5(4, 9.0F),

    // --- CHUYỂN DẠNG (TRANSFORM) ---
    FUSE_TRANSFORM(5, 10.0F),
    UNFUSE_SPLIT(6, 8.0F),

    // --- PHẦN II: DẠNG HỢP THỂ CƠ BẢN (4 HIT + CRESCENT VORTEX) ---
    FUSED_1(7, 7.0F),
    FUSED_2(8, 7.0F),
    FUSED_3(9, 9.0F),
    FUSED_4(10, 11.0F),
    CRESCENT_VORTEX(11, 32.0F),

    // --- PHÒNG THỦ SONG KIẾM (DUAL BLADES GUARD REACTIONS) ---
    DUAL_GUARD_PARRY(12, 6.5F),
    DUAL_GUARD_GALE_STEP(13, 6.0F),

    // --- PHẦN I MỞ RỘNG: 4 NHÁNH SONG KIẾM ---
    DUAL_FLURRY(14, 17.0F),       // Hold sau Hit 1/2: Thousand Cuts Flurry (0.85s — 6 nhịp đâm siêu tốc + đâm kép kết thúc)
    DUAL_WALTZ(15, 11.6F),        // Delay 0.25s sau Hit 1/2: Low Sweeping Waltz (0.58s — trượt cắt chân 1.5b + bật xoay 360° hất tung)
    DUAL_BACKSTAB(16, 8.4F),      // Shift + Đánh: Step & Backstab (0.42s — lướt ra sau lưng đâm chí mạng)
    DUAL_AIR_1(17, 5.0F),         // Không chiến 1: Chém chéo chữ X giữ độ cao (0.22s, motionY = 0.05)
    DUAL_AIR_2(18, 9.6F),         // Không chiến 2: Xoay tròn con quay Pitch +90° 360° chém 3 hit (0.48s)
    DUAL_AIR_3(19, 16.0F),        // Không chiến 3: Lao cắm song kiếm (motionY = -1.4 -> chạm đất sóng bụi & tia lửa)

    // --- PHẦN II MỞ RỘNG: 4 NHÁNH ĐẠI ĐAO HỢP THỂ (TWIN MOON) ---
    FUSED_BUZZSAW(20, 14.0F),     // Hold sau Hit 1/2: Crescent Buzzsaw (0.70s — dash 1.2b + xoay Roll 1080° 5 hit + gạt tên)
    FUSED_BOOMERANG(21, 21.0F),   // Delay 0.30s sau Hit 1/2: Boomerang Crescent Throw (1.05s — ném bay 7b & bắt chém quét 360°)
    FUSED_LAUNCHER(22, 8.0F),     // Shift + Đánh: Crescent Moon Launcher (0.40s — phóng lên trời motionY = 0.65 hất tung địch)
    FUSED_AIR_1(23, 6.0F),        // Không chiến 1: Quét ngang 2 đầu lưỡi liên tiếp 2 hit (0.28s)
    FUSED_AIR_2(24, 11.0F),       // Không chiến 2: Xoay lộn nhào dọc Pitch +360° vòng tròn thẳng đứng (0.55s)
    FUSED_AIR_3(25, 16.0F);       // Không chiến 3: Thiên Nguyệt Giáng Thế (motionY = -1.3 -> chạm đất sóng trăng 3.5b!)

    public static final int DUAL_COMBO_COUNT = 5;
    public static final int FUSED_COMBO_COUNT = 4;

    public final byte id;
    public final float baseDisplayTicks;

    TogetsuMoveType(int id, float baseDisplayTicks) {
        this.id = (byte) id;
        this.baseDisplayTicks = baseDisplayTicks;
    }

    public boolean isFusedMove() {
        return this == FUSED_1 || this == FUSED_2 || this == FUSED_3
                || this == FUSED_4 || this == CRESCENT_VORTEX
                || this == FUSED_BUZZSAW || this == FUSED_BOOMERANG
                || this == FUSED_LAUNCHER
                || this == FUSED_AIR_1 || this == FUSED_AIR_2 || this == FUSED_AIR_3;
    }

    public boolean isDualComboMove() {
        return this == DUAL_1 || this == DUAL_2 || this == DUAL_3
                || this == DUAL_4 || this == DUAL_5;
    }

    public boolean isDualExtendedMove() {
        return this == DUAL_FLURRY || this == DUAL_WALTZ || this == DUAL_BACKSTAB
                || this == DUAL_AIR_1 || this == DUAL_AIR_2 || this == DUAL_AIR_3;
    }

    public boolean isDualGuardMove() {
        return this == DUAL_GUARD_PARRY || this == DUAL_GUARD_GALE_STEP;
    }

    public boolean isAirDiveMove() {
        return this == DUAL_AIR_3 || this == FUSED_AIR_3;
    }

    public boolean isLockedSkill() {
        return this == FUSE_TRANSFORM || this == UNFUSE_SPLIT || this == CRESCENT_VORTEX
                || this == DUAL_FLURRY || this == FUSED_BUZZSAW || this == FUSED_BOOMERANG
                || this == DUAL_AIR_3 || this == FUSED_AIR_3;
    }

    public static TogetsuMoveType dualByStep(int step) {
        return switch (Math.floorMod(step, DUAL_COMBO_COUNT)) {
            case 0 -> DUAL_1;
            case 1 -> DUAL_2;
            case 2 -> DUAL_3;
            case 3 -> DUAL_4;
            default -> DUAL_5;
        };
    }

    public static TogetsuMoveType fusedByStep(int step) {
        return switch (Math.floorMod(step, FUSED_COMBO_COUNT)) {
            case 0 -> FUSED_1;
            case 1 -> FUSED_2;
            case 2 -> FUSED_3;
            default -> FUSED_4;
        };
    }

    public static TogetsuMoveType byId(int id) {
        for (TogetsuMoveType m : values()) {
            if (m.id == id) {
                return m;
            }
        }
        return DUAL_1;
    }
}
