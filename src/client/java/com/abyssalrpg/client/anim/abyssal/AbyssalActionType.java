package com.abyssalrpg.client.anim.abyssal;

import com.abyssalrpg.combat.SeaWeaponsMoveType;
import org.jetbrains.annotations.Nullable;

/**
 * Toàn bộ 11 trạng thái/đòn animation của **Hải Thần Đinh Ba (`UPRIGHT_STANDING_STAFF`, 0°) & Đèn Lồng Biển**
 * đồng bộ 1:1 với `abyssal.animation.json`, `abyssal_lantern.animation.json` và `SeaWeaponsMoveType`:
 * - Nhịp Windup ngắn (`21–25%`, smoothstep) -> Strike bẻ dốc (`easeOutExpo`) -> Hit-stop (Hit 5, WA1, WA2) -> Recovery (`easeInOutSine`).
 */
public enum AbyssalActionType {
    IDLE("idle", 0.00F, 0.000F, 0.000F, 0.000F, false, false, false, null),
    ATTACK_1("attack_1", 0.54F, 0.222F, 0.556F, 0.648F, false, false, false, SeaWeaponsMoveType.ATTACK_1),
    ATTACK_2("attack_2", 0.58F, 0.224F, 0.586F, 0.672F, false, false, false, SeaWeaponsMoveType.ATTACK_2),
    ATTACK_3("attack_3", 0.58F, 0.224F, 0.586F, 0.672F, false, false, false, SeaWeaponsMoveType.ATTACK_3),
    ATTACK_4("attack_4", 0.64F, 0.234F, 0.578F, 0.672F, false, false, false, SeaWeaponsMoveType.ATTACK_4),
    ATTACK_5("attack_5", 0.80F, 0.250F, 0.525F, 0.675F, false, false, true, SeaWeaponsMoveType.ATTACK_5),
    AIR_SLASH("air_slash", 0.66F, 0.227F, 0.576F, 0.667F, true, false, false, SeaWeaponsMoveType.AIR_SLASH),
    DASH_THRUST("dash_thrust", 0.56F, 0.232F, 0.571F, 0.679F, true, false, false, SeaWeaponsMoveType.DASH_THRUST),
    CROUCH_UPPERCUT("crouch_uppercut", 0.60F, 0.233F, 0.583F, 0.683F, true, false, true, SeaWeaponsMoveType.CROUCH_UPPERCUT),
    WEAPON_ART_1("weapon_art_1", 0.90F, 0.222F, 0.533F, 0.711F, false, true, true, SeaWeaponsMoveType.WEAPON_ART_1),
    WEAPON_ART_2("weapon_art_2", 0.98F, 0.224F, 0.531F, 0.694F, false, true, true, SeaWeaponsMoveType.WEAPON_ART_2);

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