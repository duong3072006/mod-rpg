package com.abyssalrpg.combat;

/**
 * Các động tác của **Crimson Moon's Semblance (`abyssalrpg:crimson_polearm` — Arlecchino)**:
 * - Dạng Thương (Spear Form): 3 nhịp đâm/quét nhanh gọn (`SPEAR_1..3`).
 * - Dạng Lưỡi Hái (Scythe Form): 3 nhịp chém gặt diện rộng rực đỏ (`SCYTHE_1..3`).
 * - Biến Hình (`TRANSFORM_TO_SCYTHE` `0.32s`, `TRANSFORM_TO_SPEAR` `0.24s`).
 */
public enum CrimsonPolearmMoveType {
    SPEAR_1(0, 6.4F, 1.00F, false, false),
    SPEAR_2(1, 6.4F, 1.12F, false, false),
    SPEAR_3(2, 8.0F, 1.32F, false, false),
    SCYTHE_1(3, 7.2F, 1.08F, true, false),
    SCYTHE_2(4, 7.2F, 1.20F, true, false),
    SCYTHE_3(5, 8.8F, 1.48F, true, false),
    TRANSFORM_TO_SCYTHE(6, 6.4F, 0.0F, true, true),
    TRANSFORM_TO_SPEAR(7, 4.8F, 0.0F, false, true);

    public final byte id;
    public final float baseDisplayTicks;
    public final float damageMultiplier;
    public final boolean scytheForm;
    public final boolean transformMove;

    CrimsonPolearmMoveType(int id, float baseDisplayTicks, float damageMultiplier,
                           boolean scytheForm, boolean transformMove) {
        this.id = (byte) id;
        this.baseDisplayTicks = baseDisplayTicks;
        this.damageMultiplier = damageMultiplier;
        this.scytheForm = scytheForm;
        this.transformMove = transformMove;
    }

    public static CrimsonPolearmMoveType byId(byte id) {
        for (CrimsonPolearmMoveType m : values()) {
            if (m.id == id) {
                return m;
            }
        }
        return SPEAR_1;
    }

    public static CrimsonPolearmMoveType comboByStep(boolean scythe, int step) {
        int idx = Math.floorMod(step, 3);
        if (scythe) {
            return switch (idx) {
                case 1 -> SCYTHE_2;
                case 2 -> SCYTHE_3;
                default -> SCYTHE_1;
            };
        }
        return switch (idx) {
            case 1 -> SPEAR_2;
            case 2 -> SPEAR_3;
            default -> SPEAR_1;
        };
    }
}
