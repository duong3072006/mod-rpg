package com.abyssalrpg.client.anim.abyssal;

import com.abyssalrpg.combat.SeaWeaponsMoveType;
import org.jetbrains.annotations.Nullable;

/**
 * Toàn bộ 11 trạng thái/đòn animation của **Hải Thần Đinh Ba & Đèn Lồng Biển**
 * đồng bộ 1:1 với `abyssal.animation.json`, `abyssal_lantern.animation.json` và `SeaWeaponsMoveType`.
 */
public enum AbyssalActionType {
    IDLE("idle", 0.00F, 0.00F, 0.00F, 0.00F, false, false, false, null),
    ATTACK_1("attack_1", 0.30F, 0.233F, 0.500F, 0.500F, false, false, false, SeaWeaponsMoveType.ATTACK_1),
    ATTACK_2("attack_2", 0.32F, 0.250F, 0.500F, 0.500F, false, false, false, SeaWeaponsMoveType.ATTACK_2),
    ATTACK_3("attack_3", 0.32F, 0.250F, 0.500F, 0.500F, false, false, false, SeaWeaponsMoveType.ATTACK_3),
    ATTACK_4("attack_4", 0.34F, 0.235F, 0.500F, 0.500F, false, false, false, SeaWeaponsMoveType.ATTACK_4),
    ATTACK_5("attack_5", 0.44F, 0.250F, 0.477F, 0.614F, false, false, true, SeaWeaponsMoveType.ATTACK_5),
    AIR_SLASH("air_slash", 0.38F, 0.237F, 0.500F, 0.526F, true, false, false, SeaWeaponsMoveType.AIR_SLASH),
    DASH_THRUST("dash_thrust", 0.32F, 0.235F, 0.500F, 0.520F, true, false, false, SeaWeaponsMoveType.DASH_THRUST),
    CROUCH_UPPERCUT("crouch_uppercut", 0.34F, 0.235F, 0.500F, 0.530F, true, false, true, SeaWeaponsMoveType.CROUCH_UPPERCUT),
    WEAPON_ART_1("weapon_art_1", 0.54F, 0.222F, 0.463F, 0.667F, false, true, true, SeaWeaponsMoveType.WEAPON_ART_1),
    WEAPON_ART_2("weapon_art_2", 0.60F, 0.267F, 0.500F, 0.667F, false, true, true, SeaWeaponsMoveType.WEAPON_ART_2);

    public final String clipName;
    public final float durationSec;
    public final float durationTicks;
    public final float windupEnd;
    public final float strikeEnd;
    public final float hitStopEnd;
    public final boolean contextual;
    public final boolean weaponArt;
    public final boolean lanternConduit;
    @Nullable
    public final SeaWeaponsMoveType moveType;

    AbyssalActionType(String clipName, float durationSec, float windupEnd, float strikeEnd, float hitStopEnd,
                      boolean contextual, boolean weaponArt, boolean lanternConduit,
                      @Nullable SeaWeaponsMoveType moveType) {
        this.clipName = clipName;
        this.durationSec = durationSec;
        this.durationTicks = durationSec * 20.0F;
        this.windupEnd = windupEnd;
        this.strikeEnd = strikeEnd;
        this.hitStopEnd = hitStopEnd;
        this.contextual = contextual;
        this.weaponArt = weaponArt;
        this.lanternConduit = lanternConduit;
        this.moveType = moveType;
    }

    public static AbyssalActionType fromMoveType(@Nullable SeaWeaponsMoveType move) {
        if (move == null) {
            return IDLE;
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
        };
    }

    public SeaWeaponsMoveType toMoveTypeOrDefault() {
        return this.moveType != null ? this.moveType : SeaWeaponsMoveType.ATTACK_1;
    }
}
