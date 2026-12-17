package com.abyssalrpg.entity.mythic.wezaemon;

import com.abyssalrpg.entity.mythic.KirinGolemEntity;

/**
 * Synced Boss Activation State Machine for **Wezaemon the Tombguard + Kirin (Divine-Era Golem)**.
 * Synchronized via `SynchedEntityData` (`TrackedData`) on both `WezaemonBossEntity` and `KirinGolemEntity`
 * so server combat logic and client GeckoLib renderers (`wezaemon_boss`, `kirin_steed`, `kirin_mecha`)
 * transition in lockstep with zero visual desync.
 */
public enum WezaemonState {
    /** Dormant / sealed before altar ritual completion. */
    IDLE_SEALED(0),
    /** Phase 1 (100% -> 70% of 1,200 HP): Colossus Weather-Style swordsmanship, Iaido counter & Raiun->Donzen chains. */
    PHASE1_SOLO(1),
    /** Phase 2 (<= 70% HP): Kirin Warhorse (1,500 HP) summoned, 30s Transformation Countdown & 10s Rodeo Restraint active. */
    PHASE2_KIRIN_STEED(2),
    /** Phase 2B: Heavy Bipedal Mecha (2,200 HP) with Wezaemon visibly seated in the open chest cockpit. */
    PHASE2B_BIPEDAL_MECHA(4),
    /** Phase 3 (Mecha HP == 0 or Wezaemon <= 30% HP): 1,000 HP Second-Wind Pure Iaido (+50% speed, 45% deflect, 1 HP Last-Stand Tensei). */
    PHASE3_PURE_IAIDO(5),
    /** Defeated: arena barrier disabled, day/night restored, cherry-blossom dissipation burst. */
    DEFEATED(6);

    private final int id;

    WezaemonState(int id) {
        this.id = id;
    }

    public int getId() {
        return this.id;
    }

    public static WezaemonState fromId(int id) {
        return switch (id) {
            case 0 -> IDLE_SEALED;
            case 1 -> PHASE1_SOLO;
            case 2 -> PHASE2_KIRIN_STEED;
            case 3, 4 -> PHASE2B_BIPEDAL_MECHA;
            case 5 -> PHASE3_PURE_IAIDO;
            case 6 -> DEFEATED;
            default -> PHASE1_SOLO;
        };
    }

    /** True when Wezaemon's body is visually seated inside Kirin's Bipedal Mecha open chest cockpit. */
    public boolean isMergedIntoKirin() {
        return this == PHASE2B_BIPEDAL_MECHA;
    }

    /** True when the boss is actively engaged in combat (neither sealed nor defeated). */
    public boolean isCombatActive() {
        return this != IDLE_SEALED && this != DEFEATED;
    }

    /** Maps this boss state to the matching Kirin GeckoLib model form constant. */
    public int toKirinForm() {
        return this == PHASE2B_BIPEDAL_MECHA
                ? KirinGolemEntity.FORM_MECHA
                : KirinGolemEntity.FORM_WARHORSE;
    }

    /** Maps this state to legacy numeric phase (`1`, `2`, `3`) for HUD compatibility. */
    public int toLegacyPhase() {
        return switch (this) {
            case PHASE2_KIRIN_STEED, PHASE2B_BIPEDAL_MECHA -> 2;
            case PHASE3_PURE_IAIDO, DEFEATED -> 3;
            default -> 1;
        };
    }
}
