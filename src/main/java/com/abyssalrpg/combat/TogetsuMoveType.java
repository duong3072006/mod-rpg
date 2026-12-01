package com.abyssalrpg.combat;

/**
 * Các động tác animation toàn thân & biến hình của vũ khí **Togetsu (Trăng Non & Trăng Khuyết / Hợp Nhất Song Nguyệt)**.
 */
public enum TogetsuMoveType {
    DUAL_1(0, 5.6F),                // Hit 1 (0.28s): Crescent Fang Right — vặn hông Phải->Trái, Tay Phải chém chéo ngực
    DUAL_2(1, 5.6F),                // Hit 2 (0.28s): Rising Waxing Hook — bật vai Trái->Phải, Tay Trái hất chéo lên
    DUAL_3(2, 6.4F),                // Hit 3 (0.32s): Twin Scissor Whirl — 2 đao bung rộng rồi cắt kéo chữ X
    DUAL_4(3, 6.8F),                // Hit 4 (0.34s): Inverse Reverse-Grip Flurry — đảo ngược lưỡi chém kép + gắn Moon Mark
    FUSE_TRANSFORM(4, 18.0F),
    UNFUSE_SPLIT(5, 12.0F),
    FUSED_1(6, 7.5F),               // Song Nguyệt Hit 1: Bổ chém cắm xuống Phải -> Trái (0.3s cadence!)
    FUSED_2(7, 7.5F),               // Song Nguyệt Hit 2: Bổ chém cắm xuống Trái -> Phải (0.3s cadence!)
    FUSED_3(8, 8.0F),               // Song Nguyệt Hit 3: Chém hất vòng cung 1 tay thanh thoát Thấp-Trái -> Cao-Phải (0.3s cadence!)
    CRESCENT_VORPAL(9, 18.0F),
    DUAL_PIN_LUNGE(10, 6.0F),
    DUAL_PIN_FLURRY(11, 25.0F),
    CRESCENT_VORPAL_CHARGE(12, 40.0F),
    DUAL_5(13, 9.2F),               // Hit 5 (0.46s): Vorpal Twin-Moon X-Cross Finisher (hit-stop + recoil bất đối xứng!)
    DUAL_SPRINT_THRUST(14, 7.0F),   // Contextual Sprint (0.35s): Eclipse Piercing Lunge
    DUAL_AIR_SLASH(15, 7.6F),       // Contextual Air (0.38s): Lunar Somersault Cleave
    DUAL_LANDING_DASH(16, 7.2F),    // Tự nối cắt ngang khi tiếp đất sau Air Slash
    CRESCENT_WAVE_SLASH(17, 10.5F), // Signature RMB: Quick Draw-Slash launching spinning B&W crescent projectile wave!
    DUAL_CROUCH_UPPERCUT(18, 7.2F); // Contextual Crouch (0.36s): New Moon Rising Fang (hất móc song đao từ thế ngồi!)

    public static final int DUAL_COMBO_COUNT = 5;
    public static final int FUSED_COMBO_COUNT = 3;

    public final byte id;
    public final float baseDisplayTicks;

    TogetsuMoveType(int id, float baseDisplayTicks) {
        this.id = (byte) id;
        this.baseDisplayTicks = baseDisplayTicks;
    }

    public boolean isFusedMove() {
        return this == FUSED_1 || this == FUSED_2 || this == FUSED_3
                || this == CRESCENT_VORPAL || this == CRESCENT_VORPAL_CHARGE
                || this == CRESCENT_WAVE_SLASH;
    }

    public boolean isDualComboMove() {
        return this == DUAL_1 || this == DUAL_2 || this == DUAL_3 || this == DUAL_4 || this == DUAL_5
                || this == DUAL_SPRINT_THRUST || this == DUAL_AIR_SLASH
                || this == DUAL_LANDING_DASH || this == DUAL_CROUCH_UPPERCUT;
    }

    public boolean isContextualDualMove() {
        return this == DUAL_SPRINT_THRUST || this == DUAL_AIR_SLASH || this == DUAL_CROUCH_UPPERCUT;
    }

    public boolean isLockedSkill() {
        return this == FUSE_TRANSFORM || this == UNFUSE_SPLIT
                || this == CRESCENT_VORPAL || this == CRESCENT_VORPAL_CHARGE
                || this == DUAL_PIN_LUNGE || this == DUAL_PIN_FLURRY;
    }

    /**
     * Chọn đòn Song Đao v14 (5 nhịp mặt đất + 3 đòn ngữ cảnh Air / Sprint / Crouch):
     * - Trên không: `DUAL_AIR_SLASH` (Lunar Somersault Cleave).
     * - Đang chạy nước rút (nhịp mở màn): `DUAL_SPRINT_THRUST` (Eclipse Piercing Lunge).
     * - Đang ngồi Shift trên mặt đất: `DUAL_CROUCH_UPPERCUT` (New Moon Rising Fang).
     * - Chuỗi 5 nhịp mặt đất: `DUAL_1` -> `DUAL_2` -> `DUAL_3` -> `DUAL_4` (Reverse-Grip + Moon Mark) -> `DUAL_5` (Vorpal X-Cross Finisher).
     */
    public static TogetsuMoveType resolveDualHandMove(boolean rightBlade, boolean onGround, boolean inWater,
                                                      float fallDistance, boolean sprinting, boolean crouching,
                                                      int totalStep, int handVariant) {
        if (!onGround && !inWater) {
            return DUAL_AIR_SLASH;
        }
        if (crouching && onGround) {
            return DUAL_CROUCH_UPPERCUT;
        }
        int mod = Math.floorMod(totalStep, DUAL_COMBO_COUNT);
        if (sprinting && onGround && mod == 0) {
            return DUAL_SPRINT_THRUST;
        }
        return dualByStep(mod);
    }

    public static TogetsuMoveType resolveDualHandMove(boolean rightBlade, boolean onGround, boolean inWater,
                                                      float fallDistance, boolean sprinting,
                                                      int totalStep, int handVariant) {
        return resolveDualHandMove(rightBlade, onGround, inWater, fallDistance, sprinting, false, totalStep, handVariant);
    }

    /** Chọn đòn Eclipse Style (5 nhịp + Sprint Thrust + Air Slash)! */
    public static TogetsuMoveType resolveDualMove(boolean onGround, boolean inWater, float fallDistance,
                                                  boolean sprinting, int step) {
        return resolveDualHandMove(false, onGround, inWater, fallDistance, sprinting, step, step);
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
            default -> FUSED_3;
        };
    }

    public static TogetsuMoveType byId(int id) {
        for (TogetsuMoveType m : values()) {
            if (m.id == id) return m;
        }
        return DUAL_1;
    }
}
