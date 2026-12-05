package com.abyssalrpg.client.anim.abyssal;

import com.abyssalrpg.combat.SeaWeaponsMoveType;
import org.jetbrains.annotations.Nullable;

/**
 * 12 trạng thái animation cho **Hải Thần Đinh Ba (`abyssalrpg:sea_trident`)**
 * (toàn bộ đều giữ tay trái cầm Đèn Lồng Biển hoặc vật phẩm tay phụ tự nhiên), đồng bộ 1:1 với {@link SeaWeaponsMoveType}.
 */
public enum AbyssalActionType {
    IDLE("idle", 0.00F, 0.00F, 0.00F, 0.00F, false, false, null),
    TIDAL_COMMAND("tidal_command", 14.0F, 0.18F, 0.54F, 0.72F, false, false, SeaWeaponsMoveType.TIDAL_COMMAND),
    TWIN_ASTRAEA("twin_astraea", 14.5F, 0.18F, 0.56F, 0.74F, false, false, SeaWeaponsMoveType.TWIN_ASTRAEA),
    VORTEX_VOLLEY("vortex_volley", 15.0F, 0.18F, 0.58F, 0.76F, false, false, SeaWeaponsMoveType.VORTEX_VOLLEY),
    HEAVENS_FALL_LANCE("heavens_fall_lance", 14.5F, 0.18F, 0.54F, 0.72F, false, false, SeaWeaponsMoveType.HEAVENS_FALL_LANCE),
    SOVEREIGN_CONVERGENCE("sovereign_convergence", 16.0F, 0.20F, 0.56F, 0.76F, false, false, SeaWeaponsMoveType.SOVEREIGN_CONVERGENCE),
    TIDAL_GLIDE_BARRAGE("tidal_glide_barrage", 13.0F, 0.18F, 0.54F, 0.72F, true, false, SeaWeaponsMoveType.TIDAL_GLIDE_BARRAGE),
    PIERCING_RAIL_LANCE("piercing_rail_lance", 10.0F, 0.20F, 0.64F, 0.78F, true, false, SeaWeaponsMoveType.PIERCING_RAIL_LANCE),
    EVASIVE_RING_WARD("evasive_ring_ward", 9.0F, 0.18F, 0.60F, 0.74F, true, false, SeaWeaponsMoveType.EVASIVE_RING_WARD),
    AERIAL_RAIN_JUDGMENT("aerial_rain_judgment", 14.0F, 0.18F, 0.56F, 0.74F, true, false, SeaWeaponsMoveType.AERIAL_RAIN_JUDGMENT),
    TIDAL_WAVE("tidal_wave", 10.0F, 0.22F, 0.62F, 0.78F, false, false, SeaWeaponsMoveType.TIDAL_WAVE),
    DECA_TRIDENT_BARRAGE("deca_trident_barrage", 18.0F, 0.25F, 0.84F, 0.92F, false, true, SeaWeaponsMoveType.DECA_TRIDENT_BARRAGE);

    public final String clipName;
    public final float durationTicks;
    public final float windupEnd;
    public final float strikeEnd;
    public final float hitStopEnd;
    public final boolean contextual;
    public final boolean weaponArt;
    @Nullable
    public final SeaWeaponsMoveType moveType;

    AbyssalActionType(String clipName, float durationTicks, float windupEnd, float strikeEnd, float hitStopEnd,
                      boolean contextual, boolean weaponArt, @Nullable SeaWeaponsMoveType moveType) {
        this.clipName = clipName;
        this.durationTicks = durationTicks;
        this.windupEnd = windupEnd;
        this.strikeEnd = strikeEnd;
        this.hitStopEnd = hitStopEnd;
        this.contextual = contextual;
        this.weaponArt = weaponArt;
        this.moveType = moveType;
    }

    public static AbyssalActionType fromMoveType(@Nullable SeaWeaponsMoveType move) {
        if (move == null) {
            return IDLE;
        }
        return switch (move) {
            case TIDAL_COMMAND -> TIDAL_COMMAND;
            case TWIN_ASTRAEA -> TWIN_ASTRAEA;
            case VORTEX_VOLLEY -> VORTEX_VOLLEY;
            case HEAVENS_FALL_LANCE -> HEAVENS_FALL_LANCE;
            case SOVEREIGN_CONVERGENCE -> SOVEREIGN_CONVERGENCE;
            case TIDAL_GLIDE_BARRAGE -> TIDAL_GLIDE_BARRAGE;
            case PIERCING_RAIL_LANCE -> PIERCING_RAIL_LANCE;
            case EVASIVE_RING_WARD -> EVASIVE_RING_WARD;
            case AERIAL_RAIN_JUDGMENT -> AERIAL_RAIN_JUDGMENT;
            case TIDAL_WAVE -> TIDAL_WAVE;
            case DECA_TRIDENT_BARRAGE -> DECA_TRIDENT_BARRAGE;
        };
    }

    public SeaWeaponsMoveType toMoveTypeOrDefault() {
        return this.moveType != null ? this.moveType : SeaWeaponsMoveType.TIDAL_COMMAND;
    }
}
