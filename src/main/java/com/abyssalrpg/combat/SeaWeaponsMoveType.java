package com.abyssalrpg.combat;

/**
 * Hệ thống 11 chiêu thức cho **Hải Thần Đinh Ba (`abyssalrpg:sea_trident`)**:
 * - **Chuỗi 5 Đòn Đánh Thường (`GROUND_COMBO_COUNT = 5`, cửa sổ `30 ticks` = `1.5s`, Auto-Aim `15b`):**
 *   1. `TIDAL_COMMAND` (7t, 0.85x) · 2. `TWIN_ASTRAEA` (8t, 0.60x × 2) · 3. `VORTEX_VOLLEY` (9t, 0.50x × 3) ·
 *   4. `HEAVENS_FALL_LANCE` (10t, 1.15x, AOE 2.5b) · 5. `SOVEREIGN_CONVERGENCE` (14t, 0.55x × 4 + 1.10x, Hitstop 3t).
 * - **4 Combo Mở Rộng:**
 *   - `TIDAL_GLIDE_BARRAGE` (`Sprint+LMB`, 7t, 0.75x × 2) -> nối thẳng sang **Hit 3 (`VORTEX_VOLLEY`)**.
 *   - `PIERCING_RAIL_LANCE` (`Shift+W+LMB`, 10t, 1.75x xuyên 50% giáp + rách giáp 3s, 35t CD).
 *   - `EVASIVE_RING_WARD` (`Shift+S+LMB`, 9t, 0.65x × 3 hình quạt + Slowness II 1.5s, 35t CD).
 *   - `AERIAL_RAIN_JUDGMENT` (`!onGround+LMB`, 10t, 0.70x × 3, mũi cuối AOE 2.5b).
 * - **Chuột Phải (`RMB`) — `TIDAL_WAVE` (Triệu Hồi Sóng Thần — bản GitHub, CD 7.0s):** Quét 360° quanh thân + tường Sóng Thần 3D cuộn ống rộng 9.6b × cao 5.85b lao đi 22b.
 * - **Skill Thương Hiệu `[R]` — `DECA_TRIDENT_BARRAGE` (Thập Thương Thần Phạt, CD 9.0s, khóa 18b):** Vòng phép lớn + 10 bản sao đinh ba xuyên thấu.
 */
public enum SeaWeaponsMoveType {
    TIDAL_COMMAND(0, 14.0F, 1.00F, false, false),
    TWIN_ASTRAEA(1, 14.5F, 1.00F, false, false),
    VORTEX_VOLLEY(2, 15.0F, 1.00F, false, false),
    HEAVENS_FALL_LANCE(3, 14.5F, 1.00F, false, false),
    SOVEREIGN_CONVERGENCE(4, 16.0F, 1.00F, false, false),
    TIDAL_GLIDE_BARRAGE(5, 13.0F, 1.00F, true, false),
    PIERCING_RAIL_LANCE(6, 10.0F, 1.75F, true, false),
    EVASIVE_RING_WARD(7, 9.0F, 0.65F, true, false),
    AERIAL_RAIN_JUDGMENT(8, 14.0F, 1.00F, true, false),
    TIDAL_WAVE(9, 10.0F, 1.35F, false, false),
    DECA_TRIDENT_BARRAGE(10, 18.0F, 0.65F, false, true);

    public static final int GROUND_COMBO_COUNT = 5;

    public final byte id;
    public final float baseDisplayTicks;
    public final float damageMultiplier;
    public final boolean contextualMove;
    public final boolean lockedSkill;

    SeaWeaponsMoveType(int id, float baseDisplayTicks, float damageMultiplier,
                       boolean contextualMove, boolean lockedSkill) {
        this.id = (byte) id;
        this.baseDisplayTicks = baseDisplayTicks;
        this.damageMultiplier = damageMultiplier;
        this.contextualMove = contextualMove;
        this.lockedSkill = lockedSkill;
    }

    public int comboStepIndex() {
        return switch (this) {
            case TIDAL_COMMAND -> 0;
            case TWIN_ASTRAEA -> 1;
            case VORTEX_VOLLEY -> 2;
            case HEAVENS_FALL_LANCE -> 3;
            case SOVEREIGN_CONVERGENCE -> 4;
            default -> -1;
        };
    }

    public boolean isShiftExtension() {
        return this == PIERCING_RAIL_LANCE || this == EVASIVE_RING_WARD;
    }

    public static SeaWeaponsMoveType byId(byte id) {
        for (SeaWeaponsMoveType t : values()) {
            if (t.id == id) {
                return t;
            }
        }
        return TIDAL_COMMAND;
    }

    public static SeaWeaponsMoveType comboByStep(int step) {
        return switch (Math.floorMod(step, GROUND_COMBO_COUNT)) {
            case 0 -> TIDAL_COMMAND;
            case 1 -> TWIN_ASTRAEA;
            case 2 -> VORTEX_VOLLEY;
            case 3 -> HEAVENS_FALL_LANCE;
            default -> SOVEREIGN_CONVERGENCE;
        };
    }

    public static SeaWeaponsMoveType selectAttack(boolean onGround, boolean inWater,
                                                  boolean fallFlying, boolean sprinting, int comboStep) {
        return comboByStep(comboStep);
    }

    public static int nextStepAfter(SeaWeaponsMoveType move, int currentStep) {
        int idx = move.comboStepIndex();
        if (idx >= 0) {
            return (idx + 1) % GROUND_COMBO_COUNT;
        }
        return 0;
    }
}
