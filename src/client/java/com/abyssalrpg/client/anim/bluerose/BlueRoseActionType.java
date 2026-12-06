package com.abyssalrpg.client.anim.bluerose;

import com.abyssalrpg.client.anim.nightsky.NightSkyActionType;
import com.abyssalrpg.combat.BlueRoseMoveType;

/**
 * Các hành động chiến đấu chuẩn 60+ FPS (`durationTicks` theo `SmoothAnimMath`) cho **Blue Rose Sword**:
 * - Đơn kiếm: `DRAW` / `SHEATH` + Combo **6 Hit** (`5 ticks`/hit, cửa sổ `36 ticks`) + 3 đòn ngữ cảnh + Sonic Leap + Blue Rose Bloom.
 * - Song kiếm (Kirito Dual Blades): Combo **6 Hit** (`4 ticks`/hit, cửa sổ `34 ticks`) + Double Circular + Starburst Stream + The Eclipse.
 */
public enum BlueRoseActionType {
    DRAW("draw", 7.5F, false, false),
    SHEATH("sheath", 9.0F, false, false),
    ATTACK_1("attack_1", 5.0F, true, false),
    ATTACK_2("attack_2", 5.0F, true, false),
    ATTACK_3("attack_3", 5.0F, true, false),
    ATTACK_4("attack_4", 5.0F, true, false),
    ATTACK_5("attack_5", 5.0F, true, false),
    ATTACK_6("attack_5", 5.5F, true, false),
    AIR_SLASH("air_slash", 5.0F, false, false),
    DASH_THRUST("dash_thrust", 5.0F, false, false),
    CROUCH_UPPERCUT("crouch_uppercut", 5.0F, false, false),
    WEAPON_ART_1("weapon_art_1", 12.0F, false, false),
    WEAPON_ART_2("weapon_art_2", 30.0F, false, false),
    DOUBLE_CIRCULAR("weapon_art_1", 8.0F, false, false),
    STARBURST_STREAM("weapon_art_2", 18.0F, false, false),
    THE_ECLIPSE("weapon_art_2", 22.0F, false, false),
    // Dual-Blades 6-Hit Seamless Combo (4 ticks/đòn cực nhanh!)
    DUAL_1("attack_1", 4.0F, false, true),
    DUAL_2("attack_2", 4.0F, false, true),
    DUAL_3("attack_3", 4.0F, false, true),
    DUAL_4("attack_4", 4.0F, false, true),
    DUAL_5("attack_5", 4.0F, false, true),
    DUAL_6("weapon_art_2", 4.5F, false, true);

    private final String clipName;
    private final float durationTicks;
    private final boolean groundComboStep;
    private final boolean dualComboStep;

    BlueRoseActionType(String clipName, float durationTicks, boolean groundComboStep, boolean dualComboStep) {
        this.clipName = clipName;
        this.durationTicks = durationTicks;
        this.groundComboStep = groundComboStep;
        this.dualComboStep = dualComboStep;
    }

    public String clipName() { return clipName; }
    public float durationTicks() { return durationTicks; }
    public long durationMs() { return (long) (durationTicks * 50.0F); }
    public boolean isGroundComboStep() { return groundComboStep; }
    public boolean isDualComboStep() { return dualComboStep; }
    public boolean isComboStep() { return groundComboStep || dualComboStep; }
    public boolean isComboFinisher() { return this == ATTACK_6 || this == DUAL_6; }
    public boolean isComboChainableStep() { return isComboStep() && !isComboFinisher(); }

    public boolean isDualSkill() {
        return this == DOUBLE_CIRCULAR || this == STARBURST_STREAM || this == THE_ECLIPSE;
    }

    public boolean isWeaponArt() {
        return this == WEAPON_ART_1 || this == WEAPON_ART_2 || isDualSkill();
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
            case ATTACK_6 -> NightSkyActionType.ATTACK_6;
            case AIR_SLASH -> NightSkyActionType.AIR_SLASH;
            case DASH_THRUST -> NightSkyActionType.DASH_THRUST;
            case CROUCH_UPPERCUT -> NightSkyActionType.CROUCH_UPPERCUT;
            case WEAPON_ART_1 -> NightSkyActionType.WEAPON_ART_1;
            case WEAPON_ART_2 -> NightSkyActionType.WEAPON_ART_2;
            case DOUBLE_CIRCULAR -> NightSkyActionType.DOUBLE_CIRCULAR;
            case STARBURST_STREAM -> NightSkyActionType.STARBURST_STREAM;
            case THE_ECLIPSE -> NightSkyActionType.THE_ECLIPSE;
            case DUAL_1 -> NightSkyActionType.DUAL_1;
            case DUAL_2 -> NightSkyActionType.DUAL_2;
            case DUAL_3 -> NightSkyActionType.DUAL_3;
            case DUAL_4 -> NightSkyActionType.DUAL_4;
            case DUAL_5 -> NightSkyActionType.DUAL_5;
            case DUAL_6 -> NightSkyActionType.DUAL_6;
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
            case ATTACK_6 -> ATTACK_6;
            case AIR_SLASH -> AIR_SLASH;
            case DASH_THRUST -> DASH_THRUST;
            case CROUCH_UPPERCUT -> CROUCH_UPPERCUT;
            case WEAPON_ART_1 -> WEAPON_ART_1;
            case WEAPON_ART_2 -> WEAPON_ART_2;
            case SHEATHE -> SHEATH;
            case UNSHEATHE -> DRAW;
            case DOUBLE_CIRCULAR -> DOUBLE_CIRCULAR;
            case STARBURST_STREAM -> STARBURST_STREAM;
            case THE_ECLIPSE -> THE_ECLIPSE;
            case DUAL_1 -> DUAL_1;
            case DUAL_2 -> DUAL_2;
            case DUAL_3 -> DUAL_3;
            case DUAL_4 -> DUAL_4;
            case DUAL_5 -> DUAL_5;
            case DUAL_6 -> DUAL_6;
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
            case ATTACK_5 -> ATTACK_6;
            default -> ATTACK_1;
        };
    }

    public static BlueRoseActionType nextDualStep(BlueRoseActionType previous) {
        if (previous == null || !previous.dualComboStep) {
            return DUAL_1;
        }
        return switch (previous) {
            case DUAL_1 -> DUAL_2;
            case DUAL_2 -> DUAL_3;
            case DUAL_3 -> DUAL_4;
            case DUAL_4 -> DUAL_5;
            case DUAL_5 -> DUAL_6;
            default -> DUAL_1;
        };
    }
}
