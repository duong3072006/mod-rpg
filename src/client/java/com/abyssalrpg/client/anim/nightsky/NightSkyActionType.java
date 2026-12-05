package com.abyssalrpg.client.anim.nightsky;

import com.abyssalrpg.combat.NightSkyMoveType;

/**
 * 10 clip chiến đấu cho **Night-Sky Blade (`abyssalrpg:night_sky_blade`)**
 * (Combo 5 nhịp + 3 ngữ cảnh + 2 Tuyệt Kỹ).
 */
public enum NightSkyActionType {
    ATTACK_1("attack_1", 240L, true),
    ATTACK_2("attack_2", 240L, true),
    ATTACK_3("attack_3", 280L, true),
    ATTACK_4("attack_4", 320L, true),
    ATTACK_5("attack_5", 460L, true),
    AIR_SLASH("air_slash", 360L, false),
    DASH_THRUST("dash_thrust", 300L, false),
    CROUCH_UPPERCUT("crouch_uppercut", 320L, false),
    WEAPON_ART_1("weapon_art_1", 560L, false),
    WEAPON_ART_2("weapon_art_2", 640L, false),
    SHEATHE("idle", 480L, false),
    UNSHEATHE("idle", 380L, false),
    PARRY_DEFLECT("idle", 280L, false),
    DOUBLE_CIRCULAR("weapon_art_1", 900L, false),
    STARBURST_STREAM("weapon_art_2", 2400L, false);

    private final String clipName;
    private final long durationMs;
    private final boolean groundComboStep;

    NightSkyActionType(String clipName, long durationMs, boolean groundComboStep) {
        this.clipName = clipName;
        this.durationMs = durationMs;
        this.groundComboStep = groundComboStep;
    }

    public String clipName() {
        return clipName;
    }

    public long durationMs() {
        return durationMs;
    }

    public float durationTicks() {
        return durationMs / 50.0F;
    }

    public boolean isGroundComboStep() {
        return groundComboStep;
    }

    public boolean isWeaponArt() {
        return this == WEAPON_ART_1 || this == WEAPON_ART_2
                || this == DOUBLE_CIRCULAR || this == STARBURST_STREAM;
    }

    public static NightSkyActionType fromMoveType(NightSkyMoveType move) {
        if (move == null) {
            return ATTACK_1;
        }
        return switch (move) {
            case ATTACK_1 -> ATTACK_1;
            case ATTACK_2 -> ATTACK_2;
            case ATTACK_3 -> ATTACK_3;
            case ATTACK_4 -> ATTACK_4;
            case ATTACK_5 -> ATTACK_5;
            case AIR_SLASH -> AIR_SLASH;
            case DASH_THRUST -> DASH_THRUST;
            case CROUCH_UPPERCUT -> CROUCH_UPPERCUT;
            case WEAPON_ART_1 -> WEAPON_ART_1;
            case WEAPON_ART_2 -> WEAPON_ART_2;
            case SHEATHE -> SHEATHE;
            case UNSHEATHE -> UNSHEATHE;
            case PARRY_DEFLECT -> PARRY_DEFLECT;
            case DOUBLE_CIRCULAR -> DOUBLE_CIRCULAR;
            case STARBURST_STREAM -> STARBURST_STREAM;
        };
    }

    public static NightSkyActionType nextGroundStep(NightSkyActionType previous) {
        if (previous == null || !previous.groundComboStep) {
            return ATTACK_1;
        }
        return switch (previous) {
            case ATTACK_1 -> ATTACK_2;
            case ATTACK_2 -> ATTACK_3;
            case ATTACK_3 -> ATTACK_4;
            case ATTACK_4 -> ATTACK_5;
            default -> ATTACK_1;
        };
    }
}
