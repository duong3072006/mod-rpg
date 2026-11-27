package com.abyssalrpg.combat;

/**
 * Các pha đòn đánh, rút kiếm, vẩy máu tra vỏ & kỹ năng cho **Yêu Đao Muramasa Katana (v3)**:
 * - **Combo 4 Đòn Liền Mạch (LMB):**
 *   1. `COMBO_1` — Rút kiếm chém lướt ngang Trái → Phải (`0.40s / 8t`, Hitbox `t3–5`, nối từ `t5`).
 *   2. `COMBO_2` — Chém chéo 2 tay Trên Phải → Dưới Trái (`0.35s / 7t`, Hitbox `t2–4`, nối từ `t4`).
 *   3. `COMBO_3` — Hất ngược 2 tay Dưới Trái → Trên Phải (`0.35s / 7t`, Hitbox `t2–4`, nối từ `t4`).
 *   4. `COMBO_4` — Xoay người bổ dọc dứt điểm toàn lực (`0.55s / 11t`, Hitbox `t4–6`, reset sau `t9`).
 * - **Draw & Auto-Sheathe:** `DRAW_STANCE` (`0.50s / 10t`) & `CHIBURI_SHEATHE` (`0.90s / 18t`, tự kích hoạt sau `~1.8s` nghỉ).
 * - **Skills (giữ nguyên):** `IAIJUTSU_DRAW` (RMB — Flash trắng mù lòa 10s + sóng 14 block) & `BLOOD_OATH_AWAKEN` (`[R]`).
 */
public enum MuramasaMoveType {
    /** Hit 1 — Rút kiếm chém lướt ngang (Draw Slash, 0.40s / 8t, nối từ tick 5). */
    COMBO_1(0, 8.0F, 1.00F, 5, false),
    /** Hit 2 — Chém chéo 2 tay Trên Phải -> Dưới Trái (Downward Diagonal, 0.35s / 7t, nối từ tick 4). */
    COMBO_2(1, 7.0F, 1.12F, 4, false),
    /** Hit 3 — Chém hất ngược 2 tay Dưới Trái -> Trên Phải (Upward Slash, 0.35s / 7t, nối từ tick 4). */
    COMBO_3(2, 7.0F, 1.24F, 4, false),
    /** Hit 4 — Xoay người bổ dọc dứt điểm toàn lực (Heavy Finisher Slam, 0.55s / 11t, reset sau tick 9). */
    COMBO_4(3, 11.0F, 1.55F, 9, false),
    /** RMB — Nhất Đao Huyết Nguyện (Iaijutsu Draw + 10s White-Screen Flashbang, 16t). */
    IAIJUTSU_DRAW(4, 16.0F, 2.20F, 16, true),
    /** [R] / Shift+RMB — Huyết Thệ Yêu Đao (Demon Possession 12s, 14t). */
    BLOOD_OATH_AWAKEN(5, 14.0F, 0.0F, 14, true),
    /** Rút kiếm & Khóa Thế Thủ 2 Tay (Draw & Stance, 0.50s / 10t). */
    DRAW_STANCE(6, 10.0F, 0.0F, 1, false),
    /** Vẩy máu Chiburi & Tra kiếm vào vỏ Koiguchi (0.90s / 18t, tự chạy sau ~1.8s nghỉ đánh). */
    CHIBURI_SHEATHE(7, 18.0F, 0.0F, 1, false);

    public final int id;
    public final float baseDisplayTicks;
    public final float damageMultiplier;
    public final int cancelWindowTicks;
    public final boolean lockedSkill;

    MuramasaMoveType(int id, float baseDisplayTicks, float damageMultiplier, int cancelWindowTicks, boolean lockedSkill) {
        this.id = id;
        this.baseDisplayTicks = baseDisplayTicks;
        this.damageMultiplier = damageMultiplier;
        this.cancelWindowTicks = cancelWindowTicks;
        this.lockedSkill = lockedSkill;
    }

    public boolean isComboMove() {
        return this == COMBO_1 || this == COMBO_2 || this == COMBO_3 || this == COMBO_4;
    }

    public boolean isCombatMove() {
        return isComboMove() || this == IAIJUTSU_DRAW || this == BLOOD_OATH_AWAKEN;
    }

    public static MuramasaMoveType byId(int id) {
        for (MuramasaMoveType m : values()) {
            if (m.id == id) {
                return m;
            }
        }
        return COMBO_1;
    }

    public static MuramasaMoveType comboByStep(int step) {
        return switch (Math.floorMod(step, 4)) {
            case 0 -> COMBO_1;
            case 1 -> COMBO_2;
            case 2 -> COMBO_3;
            default -> COMBO_4;
        };
    }
}
