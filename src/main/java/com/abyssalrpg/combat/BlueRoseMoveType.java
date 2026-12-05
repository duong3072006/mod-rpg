package com.abyssalrpg.combat;

/**
 * 13 trạng thái/kiếm kỹ của **Blue Rose Sword (`abyssalrpg:blue_rose_sword`)**:
 * - Combo 5 nhịp mặt đất: `ATTACK_1` .. `ATTACK_5` (Băng Kiếm Thanh Lịch).
 * - 3 đòn ngữ cảnh: `AIR_SLASH`, `DASH_THRUST`, `CROUCH_UPPERCUT`.
 * - 2 Tuyệt Kỹ Băng Giá: Enhance Armament — Frost Bloom (`WEAPON_ART_1`) &
 *   Release Recollection — Blue Rose Freeze (`WEAPON_ART_2`).
 * - Rút/Tra vỏ kiếm & Đỡ/Parry: `SHEATHE` (`sheath`), `UNSHEATHE` (`draw`), `PARRY_DEFLECT`.
 */
public enum BlueRoseMoveType {
    ATTACK_1(0, "attack_1", 1.00F, 5.6F, 3.8, 1.8, false, false),
    ATTACK_2(1, "attack_2", 1.05F, 5.6F, 4.0, 2.2, false, false),
    ATTACK_3(2, "attack_3", 1.12F, 6.0F, 4.0, 2.0, false, false),
    ATTACK_4(3, "attack_4", 1.25F, 6.8F, 4.4, 2.2, false, false),
    ATTACK_5(4, "attack_5", 1.65F, 8.8F, 5.6, 2.2, false, false),
    AIR_SLASH(5, "air_slash", 1.30F, 7.2F, 4.4, 2.2, true, false),
    DASH_THRUST(6, "dash_thrust", 1.25F, 6.0F, 5.0, 1.8, true, false),
    CROUCH_UPPERCUT(7, "crouch_uppercut", 1.20F, 6.4F, 4.0, 1.9, true, false),
    WEAPON_ART_1(8, "weapon_art_1", 2.05F, 11.2F, 7.2, 5.2, false, true),
    WEAPON_ART_2(9, "weapon_art_2", 2.75F, 12.8F, 8.5, 6.2, false, true),
    SHEATHE(10, "sheath", 0.0F, 10.0F, 0.0, 0.0, true, false),
    UNSHEATHE(11, "draw", 0.0F, 8.0F, 0.0, 0.0, true, false),
    PARRY_DEFLECT(12, "idle", 0.0F, 6.0F, 0.0, 0.0, true, false),
    DOUBLE_CIRCULAR(13, "weapon_art_1", 1.55F, 18.0F, 5.2, 5.0, false, true),
    STARBURST_STREAM(14, "weapon_art_2", 2.60F, 48.0F, 6.6, 5.6, false, true);

    public static final int GROUND_COMBO_COUNT = 5;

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

    public int comboStepIndex() {
        return switch (this) {
            case ATTACK_1 -> 0;
            case ATTACK_2 -> 1;
            case ATTACK_3 -> 2;
            case ATTACK_4 -> 3;
            case ATTACK_5 -> 4;
            default -> -1;
        };
    }

    public static BlueRoseMoveType byId(int id) {
        BlueRoseMoveType[] all = values();
        return (id >= 0 && id < all.length) ? all[id] : ATTACK_1;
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
            default -> ATTACK_1;
        };
    }
}
