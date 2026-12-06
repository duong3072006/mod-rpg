package com.abyssalrpg.combat;

/**
 * Các chiêu thức chiến đấu của **Blue Rose Sword (`abyssalrpg:blue_rose_sword`)**:
 * - Solo 6-Hit Combo (`5 ticks`/hit, cửa sổ `36 ticks`) + 3 đòn ngữ cảnh + 2 Solo Skills (`Sonic Leap` / `Blue Rose Bloom`).
 * - Dual-Blades 6-Hit Combo (`4 ticks`/hit, cửa sổ `34 ticks`) + 2 Dual Skills (`Double Circular` / `Starburst Stream`) + `The Eclipse`.
 */
public enum BlueRoseMoveType {
    // Solo 6-Hit Seamless Combo (5 ticks/đòn, cửa sổ 36 ticks): Hit 1..6 khớp trọn 6 quỹ đạo chuẩn anime!
    ATTACK_1(0, "attack_1", 0.90F, 5.0F, 3.9, 2.0, false, false),
    ATTACK_2(1, "attack_2", 0.90F, 5.0F, 4.0, 2.3, false, false),
    ATTACK_3(2, "attack_3", 0.65F, 5.0F, 4.2, 2.5, false, false),
    ATTACK_4(3, "attack_4", 1.00F, 5.0F, 4.1, 2.2, false, false),
    ATTACK_5(4, "attack_5", 1.05F, 5.0F, 5.1, 2.0, false, false),
    ATTACK_6(26, "attack_5", 1.35F, 5.5F, 4.9, 3.0, false, false),
    AIR_SLASH(5, "air_slash", 1.25F, 5.0F, 4.4, 2.2, true, false),
    DASH_THRUST(6, "dash_thrust", 1.20F, 5.0F, 5.0, 1.8, true, false),
    CROUCH_UPPERCUT(7, "crouch_uppercut", 1.15F, 5.0F, 4.0, 1.9, true, false),
    /** Solo Skill 1 (`RMB`): Sonic Leap (6s CD, 12t cast, 6.5b leap slash, 1.65x + Slowness III 2.5s). */
    WEAPON_ART_1(8, "weapon_art_1", 1.65F, 12.0F, 6.5, 2.4, false, true),
    /** Solo Skill 2 (`R`): Blue Rose Bloom (14s CD, 30t cast, 6.0b circle, freeze 2.5s + shatter 2.5x at 1.5s). */
    WEAPON_ART_2(9, "weapon_art_2", 2.50F, 30.0F, 6.0, 6.0, false, true),
    SHEATHE(10, "sheath", 0.0F, 9.0F, 0.0, 0.0, true, false),
    UNSHEATHE(11, "draw", 0.0F, 7.5F, 0.0, 0.0, true, false),
    DOUBLE_CIRCULAR(13, "weapon_art_1", 1.20F, 8.0F, 6.0, 4.6, false, true),
    STARBURST_STREAM(14, "weapon_art_2", 0.42F, 18.0F, 6.0, 4.5, false, true),
    // Dual-Blades 6-Hit Seamless Combo (4 ticks/đòn siêu tốc, cửa sổ 34 ticks!)
    DUAL_1(15, "attack_1", 0.90F, 4.0F, 4.0, 2.1, false, false),
    DUAL_2(16, "attack_2", 0.90F, 4.0F, 4.0, 2.3, false, false),
    DUAL_3(17, "attack_3", 0.65F, 4.0F, 4.2, 2.6, false, false),
    DUAL_4(18, "attack_4", 1.00F, 4.0F, 4.1, 2.2, false, false),
    DUAL_5(19, "attack_5", 1.05F, 4.0F, 5.1, 2.0, false, false),
    DUAL_6(20, "weapon_art_2", 1.35F, 4.5F, 5.0, 3.2, false, false),
    THE_ECLIPSE(25, "weapon_art_2", 0.35F, 22.0F, 6.5, 4.8, false, true);

    public static final int GROUND_COMBO_COUNT = 6;
    public static final int DUAL_COMBO_COUNT = 6;

    public final int id;
    public final String clipName;
    public final float damageMultiplier;
    public final float baseDisplayTicks;
    public final double reach;
    public final double sweepRadius;
    public final boolean contextualMove;
    public final boolean weaponArt;

    BlueRoseMoveType(int id, String clipName, float damageMultiplier, float baseDisplayTicks,
            double reach, double sweepRadius, boolean contextualMove, boolean weaponArt) {
        this.id = id;
        this.clipName = clipName;
        this.damageMultiplier = damageMultiplier;
        this.baseDisplayTicks = baseDisplayTicks;
        this.reach = reach;
        this.sweepRadius = sweepRadius;
        this.contextualMove = contextualMove;
        this.weaponArt = weaponArt;
    }

    public boolean isDualComboHit() {
        return this.id >= DUAL_1.id && this.id <= DUAL_6.id;
    }

    public int dualComboNumber() {
        return isDualComboHit() ? (this.id - DUAL_1.id + 1) : 0;
    }

    public int comboStepIndex() {
        return switch (this) {
            case ATTACK_1 -> 0;
            case ATTACK_2 -> 1;
            case ATTACK_3 -> 2;
            case ATTACK_4 -> 3;
            case ATTACK_5 -> 4;
            case ATTACK_6 -> 5;
            default -> -1;
        };
    }

    public static BlueRoseMoveType byId(int id) {
        for (BlueRoseMoveType m : values()) {
            if (m.id == id) {
                return m;
            }
        }
        return ATTACK_1;
    }

    public static BlueRoseMoveType selectDualStep(int step) {
        return switch (Math.floorMod(step, DUAL_COMBO_COUNT)) {
            case 1 -> DUAL_2;
            case 2 -> DUAL_3;
            case 3 -> DUAL_4;
            case 4 -> DUAL_5;
            case 5 -> DUAL_6;
            default -> DUAL_1;
        };
    }

    public static BlueRoseMoveType selectAttack(boolean onGround, boolean crouching, boolean sprinting, int step) {
        if (!onGround) {
            return AIR_SLASH;
        }
        if (sprinting) {
            return DASH_THRUST;
        }
        if (crouching) {
            return CROUCH_UPPERCUT;
        }
        return switch (Math.floorMod(step, GROUND_COMBO_COUNT)) {
            case 1 -> ATTACK_2;
            case 2 -> ATTACK_3;
            case 3 -> ATTACK_4;
            case 4 -> ATTACK_5;
            case 5 -> ATTACK_6;
            default -> ATTACK_1;
        };
    }
}
