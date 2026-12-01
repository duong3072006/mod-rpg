package com.abyssalrpg.combat;

/**
 * Trọn bộ 10 đòn chiến đấu nhịp nặng & rõ đòn cho cặp vũ khí biển **Hải Thần Đinh Ba (`UPRIGHT_STANDING_STAFF`, 0°) & Đèn Lồng Biển (`abyssalrpg:sea_trident`)**:
 * - **Combo 5 nhịp mặt đất (cửa sổ nối 2.0s = 40 ticks):**
 *   1. `ATTACK_1` (0.54s) — Hạ Thương Đâm Thẳng (*Tidal Snap Thrust*)
 *   2. `ATTACK_2` (0.58s) — Quét Ngang Tầm Xa (*Riptide Long Sweep*)
 *   3. `ATTACK_3` (0.58s) — Hất Chéo Ngược (*Undertow Rising Hook*)
 *   4. `ATTACK_4` (0.64s) — Đâm Xoáy Xuyên Phá (*Vortex Drill Lunge*)
 *   5. `ATTACK_5` (0.80s) — Giáng Kích Đại Xoáy (*Abyssal Maelstrom Slam*, Kết liễu + Hit-Stop 0.12s)
 * - **3 đòn ngữ cảnh:**
 *   - `AIR_SLASH` (0.66s) — *Diving Harpoon Plunge* (`!onGround()`)
 *   - `DASH_THRUST` (0.56s) — *Tidal Surge Lunge* (`isSprinting()`)
 *   - `CROUCH_UPPERCUT` (0.60s) — *Rising Swell Uppercut* (`isCrouching()`)
 * - **2 Tuyệt kỹ:**
 *   - `WEAPON_ART_1` (0.90s) — *Abyssal Whirlpool Waltz* (RMB / `[G]`: Quét vòng 360° + Sóng Thần Tsunami + Hit-Stop 0.16s)
 *   - `WEAPON_ART_2` (0.98s) — *Leviathan Judgment Impale* (`[R]` / `Shift+RMB` / `Shift+[G]`: Giáng đinh ba + 5 Đinh Ba + Hit-Stop 0.16s)
 */
public enum SeaWeaponsMoveType {
    ATTACK_1(0, 10.8F, 1.00F, false, false),
    ATTACK_2(1, 11.6F, 1.10F, false, false),
    ATTACK_3(2, 11.6F, 1.15F, false, false),
    ATTACK_4(3, 12.8F, 1.24F, false, false),
    ATTACK_5(4, 16.0F, 1.45F, false, false),
    AIR_SLASH(5, 13.2F, 1.22F, true, false),
    DASH_THRUST(6, 11.2F, 1.20F, true, false),
    CROUCH_UPPERCUT(7, 12.0F, 1.22F, true, false),
    WEAPON_ART_1(8, 18.0F, 1.75F, false, true),
    WEAPON_ART_2(9, 19.6F, 1.90F, false, true);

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
            case ATTACK_1 -> 0;
            case ATTACK_2 -> 1;
            case ATTACK_3 -> 2;
            case ATTACK_4 -> 3;
            case ATTACK_5 -> 4;
            default -> -1;
        };
    }

    public static SeaWeaponsMoveType byId(byte id) {
        for (SeaWeaponsMoveType t : values()) {
            if (t.id == id) {
                return t;
            }
        }
        return ATTACK_1;
    }

    public static SeaWeaponsMoveType comboByStep(int step) {
        return switch (Math.floorMod(step, GROUND_COMBO_COUNT)) {
            case 0 -> ATTACK_1;
            case 1 -> ATTACK_2;
            case 2 -> ATTACK_3;
            case 3 -> ATTACK_4;
            default -> ATTACK_5;
        };
    }

    public static SeaWeaponsMoveType selectAttack(boolean onGround, boolean crouching, boolean sprinting, int comboStep) {
        if (!onGround) {
            return AIR_SLASH;
        }
        if (crouching) {
            return CROUCH_UPPERCUT;
        }
        if (sprinting) {
            return DASH_THRUST;
        }
        return comboByStep(comboStep);
    }
}
