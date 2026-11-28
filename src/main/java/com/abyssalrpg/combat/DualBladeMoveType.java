package com.abyssalrpg.combat;

/**
 * Bộ động tác chiến đấu đầy đủ phong cách **Sung Jin-Woo (Shadow Assassin)** cho Dual Knife:
 * - **Chuỗi 5 Hit cơ bản (`COMBO_1..5`)**: Right Quick Slash → Left Reverse Uppercut → Twin Vital Strike (2 hit) → Shadow Spin Slash 360° → Ruler's Authority Slam.
 * - **Tuyệt kỹ `[R]` — Tử Vong Liên Kích (`MUTILATION`, `1.80s` / `36t`)**: Shadow Vanish → Phantom Blitz → Execution Drop.
 * - **4 Nhánh Combo Mở Rộng**:
 *   1. `VITAL_STRIKE_RUSH` (`0.75s` / `15.5t`): Hit 1/2 + Giữ chuột → Nén bóng tối → Đâm liên hoàn 6 nhịp xuyên giáp → Đâm kép đẩy lùi + Bleeding/Wither.
 *   2. `SHADOW_STEP_BACKSTAB` (`0.30s` / `6.5t`): Shift + Đánh → Tan bóng tối `0.15s` → Dịch chuyển sau lưng `1.5b`, xoay 180°, 2 tay cầm ngược cắt chữ X 100% Crit + Stun `0.5s`.
 *   3. `RULERS_DAGGER_TOSS` (`0.85s` / `17.5t`): Hit 1/2 → Đợi `0.25s` → Đánh → Ném xoay 2 đoản đao bay 6b chém 4 hit rồi hút ngược về tay + dash chém dứt điểm.
 *   4. `AIR_1_SPIN` / `AIR_2_WHEEL` / `AIR_3_METEOR`: Không chiến 3 nhịp (Xoay ngang lơ lửng → Cuộn dọc `Pitch +360°` vòng lửa tím → Lao cắm đầu `-1.4` nổ sóng bóng tối).
 * - **Phản Công & Né Đỡ (`DAGGER_DEFLECT_PARRY`, `SHADOW_MIRAGE_DODGE`, `PARRY_LETHAL_COUNTER`)**:
 *   + Đỡ chuẩn nhịp `0.18s` → Hất văng vũ khí địch + chĩa dao vào cổ họng mở khóa Phản Công Đoạt Mệnh; hoặc hóa bóng đen `0.20s` để lại Tàn Ảnh & lướt né `2.5b` quỳ một gối trước đòn diện rộng/chí mạng!
 */
public enum DualBladeMoveType {
    COMBO_1((byte) 0, 5.0F),
    COMBO_2((byte) 1, 5.0F),
    COMBO_3((byte) 2, 5.8F),
    COMBO_4((byte) 3, 6.6F),
    COMBO_5((byte) 4, 9.2F),
    MUTILATION_VANISH((byte) 5, 6.5F),
    MUTILATION_BLITZ((byte) 6, 19.5F),
    MUTILATION_DROP((byte) 7, 13.5F),
    VITAL_STRIKE_RUSH((byte) 8, 15.5F),
    SHADOW_STEP_BACKSTAB((byte) 9, 7.0F),
    RULERS_DAGGER_TOSS((byte) 10, 17.5F),
    AIR_1_SPIN((byte) 11, 5.0F),
    AIR_2_WHEEL((byte) 12, 6.2F),
    AIR_3_METEOR((byte) 13, 16.0F),
    DAGGER_DEFLECT_PARRY((byte) 14, 5.5F),
    SHADOW_MIRAGE_DODGE((byte) 15, 11.5F),
    PARRY_LETHAL_COUNTER((byte) 16, 7.2F);

    public static final int MAIN_COMBO_COUNT = 5;

    public final byte id;
    public final float baseDisplayTicks;

    DualBladeMoveType(byte id, float baseDisplayTicks) {
        this.id = id;
        this.baseDisplayTicks = baseDisplayTicks;
    }

    public static DualBladeMoveType byId(byte id) {
        return switch (id) {
            case 0 -> COMBO_1;
            case 1 -> COMBO_2;
            case 2 -> COMBO_3;
            case 3 -> COMBO_4;
            case 4 -> COMBO_5;
            case 5 -> MUTILATION_VANISH;
            case 6 -> MUTILATION_BLITZ;
            case 7 -> MUTILATION_DROP;
            case 8 -> VITAL_STRIKE_RUSH;
            case 9 -> SHADOW_STEP_BACKSTAB;
            case 10 -> RULERS_DAGGER_TOSS;
            case 11 -> AIR_1_SPIN;
            case 12 -> AIR_2_WHEEL;
            case 13 -> AIR_3_METEOR;
            case 14 -> DAGGER_DEFLECT_PARRY;
            case 15 -> SHADOW_MIRAGE_DODGE;
            case 16 -> PARRY_LETHAL_COUNTER;
            default -> COMBO_1;
        };
    }

    public static DualBladeMoveType comboByIndex(int idx) {
        return switch (Math.floorMod(idx, MAIN_COMBO_COUNT)) {
            case 0 -> COMBO_1;
            case 1 -> COMBO_2;
            case 2 -> COMBO_3;
            case 3 -> COMBO_4;
            default -> COMBO_5;
        };
    }

    public static DualBladeMoveType aerialByIndex(int idx) {
        return switch (Math.floorMod(idx, 3)) {
            case 0 -> AIR_1_SPIN;
            case 1 -> AIR_2_WHEEL;
            default -> AIR_3_METEOR;
        };
    }

    public boolean isBasicCombo() {
        return this.id >= 0 && this.id < MAIN_COMBO_COUNT;
    }

    public boolean isHeavyFinisherOrCyclone() {
        return this == COMBO_4 || this == COMBO_5 || this == VITAL_STRIKE_RUSH
                || this == RULERS_DAGGER_TOSS || this == AIR_3_METEOR || this == PARRY_LETHAL_COUNTER;
    }

    public boolean isMutilationPhase() {
        return this == MUTILATION_VANISH || this == MUTILATION_BLITZ || this == MUTILATION_DROP;
    }

    public boolean isAerialMove() {
        return this == AIR_1_SPIN || this == AIR_2_WHEEL || this == AIR_3_METEOR;
    }

    public boolean isGuardActionMove() {
        return this == DAGGER_DEFLECT_PARRY || this == SHADOW_MIRAGE_DODGE;
    }

    public boolean isLockedSkill() {
        return isMutilationPhase() || this == VITAL_STRIKE_RUSH
                || this == RULERS_DAGGER_TOSS || this == AIR_3_METEOR;
    }
}
