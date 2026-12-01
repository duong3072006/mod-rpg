package com.abyssalrpg.combat;

/**
 * Bộ động tác chuẩn cho **Crimson Moon's Semblance (`abyssalrpg:crimson_polearm`)**:
 * - **PHẦN I — Dạng 1: Thương Quý Tộc (`SPEAR FORM`):**
 *   - Combo Đánh Thường 5 nhịp: `SPEAR_1` → `SPEAR_2` → `SPEAR_3` → `SPEAR_4` → `SPEAR_5`.
 *   - Skill Đặc Trưng: `SPEAR_SKILL_PIERCING_RAY` (*Xuyên Phá Huyết Nguyệt*).
 *   - Đỡ & Parry: `SPEAR_PARRY`.
 * - **PHẦN II — Dạng 2: Lưỡi Hái Xích Nguyệt (`SCYTHE FORM` — Combo 4 Nhịp Mặt Đất + 3 Đòn Ngữ Cảnh + 2 Tuyệt Kỹ):**
 *   - **Combo 4 nhịp mặt đất (cửa sổ 1.5s):**
 *     1. `SCYTHE_1` (`scythe_attack_1`, 0.62s — *Crimson Harvest*, chém chéo từ trên-phải xuống dưới-trái)
 *     2. `SCYTHE_2` (`scythe_attack_2`, 0.62s — *Balemoon Cross*, chém chéo từ trên cao bên trái xuống dưới-phải)
 *     3. `SCYTHE_3` (`scythe_attack_3`, 0.72s — *Crimson Orbit*, xoay ngang toàn vòng 360°)
 *     4. `SCYTHE_4` (`scythe_attack_4`, 0.85s — *Crimson Guillotine*, bổ chéo nặng kết liễu + Hit-Stop 0.15s)
 *   - **3 đòn ngữ cảnh:** `SCYTHE_AIR_SLASH` (0.68s), `SCYTHE_DASH_THRUST` (0.60s), `SCYTHE_CROUCH_UPPERCUT` (0.64s).
 *   - **2 tuyệt kỹ:** `SCYTHE_WEAPON_ART_1` (0.90s — *Masque of Red Death*), `SCYTHE_WEAPON_ART_2` (1.00s — *Balemoon Rising Burst*).
 *   - **Parry:** `SCYTHE_PARRY`.
 */
public enum CrimsonPolearmMoveType {
    // === PHẦN I: DẠNG 1 – THƯƠNG QUÝ TỘC ===
    SPEAR_1(0, 10.0F, 1.00F, false, false, false, false, false),
    SPEAR_2(1, 10.0F, 1.12F, false, false, false, false, false),
    SPEAR_3(2, 11.0F, 1.25F, false, false, false, false, false),
    SPEAR_4(3, 12.0F, 1.35F, false, false, false, false, false),
    SPEAR_5(4, 14.0F, 1.62F, false, false, false, false, false),
    SPEAR_SKILL_PIERCING_RAY(5, 19.0F, 2.55F, false, false, true, false, false),
    SPEAR_PARRY(6, 12.0F, 1.85F, false, false, false, true, false),

    // === PHẦN II: DẠNG 2 – LƯỠI HÁI XÍCH NGUYỆT (4-HIT COMBO + 3 CONTEXTUAL + 2 WEAPON ARTS + PARRY) ===
    SCYTHE_1(7,  12.4F, 1.10F, true, false, false, false, false),   // 0.62s — Crimson Harvest (Trên-Phải -> Dưới-Trái)
    SCYTHE_2(8,  12.4F, 1.20F, true, false, false, false, false),   // 0.62s — Balemoon Cross (Trên-Trái -> Dưới-Phải)
    SCYTHE_3(9,  14.4F, 1.38F, true, false, false, false, false),   // 0.72s — Crimson Orbit (360°)
    SCYTHE_4(10, 17.0F, 1.88F, true, false, false, false, false),   // 0.85s — Crimson Guillotine (Kết liễu + Hit-Stop)

    SCYTHE_AIR_SLASH(11,       13.6F, 1.48F, true, false, false, false, true), // 0.68s — !onGround()
    SCYTHE_DASH_THRUST(12,     12.0F, 1.38F, true, false, false, false, true), // 0.60s — isSprinting()
    SCYTHE_CROUCH_UPPERCUT(13, 12.8F, 1.44F, true, false, false, false, true), // 0.64s — isCrouching()

    SCYTHE_WEAPON_ART_1(14,   18.0F, 2.40F, true, false, true,  false, false), // 0.90s — Masque of Red Death
    SCYTHE_WEAPON_ART_2(15,   20.0F, 2.95F, true, false, true,  false, false), // 1.00s — Balemoon Rising Burst

    SCYTHE_PARRY(16, 13.5F, 2.00F, true, false, false, true, false),

    // === BIẾN HÌNH ===
    TRANSFORM_TO_SCYTHE(17, 6.4F, 0.0F, true,  true, false, false, false),
    TRANSFORM_TO_SPEAR(18,  6.4F, 0.0F, false, true, false, false, false);

    public static final int SPEAR_COMBO_COUNT = 5;
    public static final int SCYTHE_COMBO_COUNT = 4;

    public final byte id;
    public final float baseDisplayTicks;
    public final float damageMultiplier;
    public final boolean scytheForm;
    public final boolean transformMove;
    public final boolean skillMove;
    public final boolean parryMove;
    public final boolean contextualMove;

    CrimsonPolearmMoveType(int id, float baseDisplayTicks, float damageMultiplier,
                           boolean scytheForm, boolean transformMove, boolean skillMove,
                           boolean parryMove, boolean contextualMove) {
        this.id = (byte) id;
        this.baseDisplayTicks = baseDisplayTicks;
        this.damageMultiplier = damageMultiplier;
        this.scytheForm = scytheForm;
        this.transformMove = transformMove;
        this.skillMove = skillMove;
        this.parryMove = parryMove;
        this.contextualMove = contextualMove;
    }

    public static int comboCount(boolean scythe) {
        return scythe ? SCYTHE_COMBO_COUNT : SPEAR_COMBO_COUNT;
    }

    public int comboStepIndex() {
        return switch (this) {
            case SPEAR_1, SCYTHE_1 -> 0;
            case SPEAR_2, SCYTHE_2 -> 1;
            case SPEAR_3, SCYTHE_3 -> 2;
            case SPEAR_4, SCYTHE_4 -> 3;
            case SPEAR_5 -> 4;
            default -> -1;
        };
    }

    public boolean isLockedAction() {
        return this.skillMove || this.parryMove;
    }

    public static CrimsonPolearmMoveType byId(byte id) {
        for (CrimsonPolearmMoveType m : values()) {
            if (m.id == id) {
                return m;
            }
        }
        return SPEAR_1;
    }

    public static CrimsonPolearmMoveType comboByStep(boolean scythe, int step) {
        if (scythe) {
            return switch (Math.floorMod(step, SCYTHE_COMBO_COUNT)) {
                case 1 -> SCYTHE_2;
                case 2 -> SCYTHE_3;
                case 3 -> SCYTHE_4;
                default -> SCYTHE_1;
            };
        }
        return switch (Math.floorMod(step, SPEAR_COMBO_COUNT)) {
            case 1 -> SPEAR_2;
            case 2 -> SPEAR_3;
            case 3 -> SPEAR_4;
            case 4 -> SPEAR_5;
            default -> SPEAR_1;
        };
    }

    /**
     * Chọn đòn đánh chuẩn cho Dạng Lưỡi Hái (ưu tiên đòn ngữ cảnh Air / Crouch / Sprint trước combo mặt đất 4 nhịp).
     */
    public static CrimsonPolearmMoveType selectScytheAttack(boolean onGround, boolean crouching, boolean sprinting, int comboStep) {
        if (!onGround) {
            return SCYTHE_AIR_SLASH;
        }
        if (crouching) {
            return SCYTHE_CROUCH_UPPERCUT;
        }
        if (sprinting) {
            return SCYTHE_DASH_THRUST;
        }
        return comboByStep(true, comboStep);
    }
}
