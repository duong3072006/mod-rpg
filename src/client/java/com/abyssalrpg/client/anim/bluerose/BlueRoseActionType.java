package com.abyssalrpg.client.anim.bluerose;

import com.abyssalrpg.client.anim.nightsky.NightSkyActionType;
import com.abyssalrpg.combat.BlueRoseMoveType;

/**
 * Toàn bộ các clip hành động cho **Blue Rose Sword (`abyssalrpg:blue_rose_sword`)**
 * (gồm `draw`, `sheath`, Combo 5 nhịp `attack_1..5`, 3 đòn ngữ cảnh, 2 Tuyệt Kỹ băng giá, và `PARRY_DEFLECT`).
 */
public enum BlueRoseActionType {
    DRAW("draw", 340L, false),
    SHEATH("sheath", 460L, false),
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
    PARRY_DEFLECT("idle", 280L, false),
    DOUBLE_CIRCULAR("weapon_art_1", 900L, false),
    STARBURST_STREAM("weapon_art_2", 2400L, false);

    private final String clipName;
    private final long durationMs;
    private final boolean groundComboStep;

    BlueRoseActionType(String clipName, long durationMs, boolean groundComboStep) {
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

    public NightSkyActionType toNightSkyAction() {
        return switch (this) {
            case DRAW -> NightSkyActionType.UNSHEATHE;
            case SHEATH -> NightSkyActionType.SHEATHE;
            case ATTACK_1 -> NightSkyActionType.ATTACK_1;
            case ATTACK_2 -> NightSkyActionType.ATTACK_2;
            case ATTACK_3 -> NightSkyActionType.ATTACK_3;
            case ATTACK_4 -> NightSkyActionType.ATTACK_4;
            case ATTACK_5 -> NightSkyActionType.ATTACK_5;
            case AIR_SLASH -> NightSkyActionType.AIR_SLASH;
            case DASH_THRUST -> NightSkyActionType.DASH_THRUST;
            case CROUCH_UPPERCUT -> NightSkyActionType.CROUCH_UPPERCUT;
            case WEAPON_ART_1 -> NightSkyActionType.WEAPON_ART_1;
            case WEAPON_ART_2 -> NightSkyActionType.WEAPON_ART_2;
            case PARRY_DEFLECT -> NightSkyActionType.PARRY_DEFLECT;
            case DOUBLE_CIRCULAR -> NightSkyActionType.DOUBLE_CIRCULAR;
            case STARBURST_STREAM -> NightSkyActionType.STARBURST_STREAM;
        };
    }

    public static BlueRoseActionType fromMoveType(BlueRoseMoveType move) {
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
            case SHEATHE -> SHEATH;
            case UNSHEATHE -> DRAW;
            case PARRY_DEFLECT -> PARRY_DEFLECT;
            case DOUBLE_CIRCULAR -> DOUBLE_CIRCULAR;
            case STARBURST_STREAM -> STARBURST_STREAM;
        };
    }

    public static BlueRoseActionType nextGroundStep(BlueRoseActionType previous) {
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
