package com.abyssalrpg.combat;

/**
 * Các đòn đánh và kỹ năng của **Song Đao Đoản Kích (Dual Knife)** — Hybrid Grip (Tay Phải Thuận Đỏ / Tay Trái Ngược Xanh):
 * <ul>
 *   <li><b>6-Hit Flexible Normal Combo</b> ({@code COMBO_1..6}): chuỗi 6 đòn tốc độ cao, reset i-frame, cửa sổ giữ chuỗi 28 ticks.</li>
 *   <li><b>4 Nhánh Combo Mở Rộng</b>: {@code GUILLOTINE_DROP} (không chiến), {@code LOW_SLIP_LUNGE} (lướt thấp nối tiếp Hit 3),
 *       {@code TWIN_SPIRAL_PIERCE} (Shift + W, khoan xoắn 5b xé giáp + chảy máu 3s),
 *       {@code REVERSE_SWEEPING_RETREAT} (Shift + S, quét rộng Làm Chậm II + bật lùi 3.5b).</li>
 *   <li><b>Tuyệt Kỹ [R] Spinning Slash (Levi Ackerman)</b>: {@code SPINNING_SLASH_DASH} (lướt cưa xích 7.5b / 14t, vòng phép phẳng)
 *       nối sang {@code SPINNING_SLASH_FINISHER} (vòng phép dựng dọc + chém chữ X khổng lồ xuyên 50% giáp).</li>
 *   <li><b>Deflect Parry & Riposte</b>: {@code DAGGER_DEFLECT_PARRY} & {@code PARRY_LETHAL_COUNTER}.</li>
 * </ul>
 */
public enum DualBladeMoveType {
    COMBO_1((byte) 0),
    COMBO_2((byte) 1),
    COMBO_3((byte) 2),
    COMBO_4((byte) 3),
    COMBO_5((byte) 4),
    COMBO_6((byte) 5),
    GUILLOTINE_DROP((byte) 6),
    LOW_SLIP_LUNGE((byte) 7),
    TWIN_SPIRAL_PIERCE((byte) 8),
    REVERSE_SWEEPING_RETREAT((byte) 9),
    SPINNING_SLASH_DASH((byte) 10),
    SPINNING_SLASH_FINISHER((byte) 11),
    DAGGER_DEFLECT_PARRY((byte) 12),
    PARRY_LETHAL_COUNTER((byte) 13);

    private static final DualBladeMoveType[] VALUES = values();
    private final byte id;

    DualBladeMoveType(byte id) {
        this.id = id;
    }

    public byte id() {
        return this.id;
    }

    public boolean isSpinningSlashPhase() {
        return this == SPINNING_SLASH_DASH || this == SPINNING_SLASH_FINISHER;
    }

    public boolean isShiftExtension() {
        return this == TWIN_SPIRAL_PIERCE || this == REVERSE_SWEEPING_RETREAT;
    }

    public boolean isGuardActionMove() {
        return this == DAGGER_DEFLECT_PARRY || this == PARRY_LETHAL_COUNTER;
    }

    public boolean isExtendedCombo() {
        return this == GUILLOTINE_DROP
                || this == LOW_SLIP_LUNGE
                || this == TWIN_SPIRAL_PIERCE
                || this == REVERSE_SWEEPING_RETREAT;
    }

    public boolean isDoubleStrike() {
        return this == COMBO_3 || this == COMBO_5 || this == COMBO_6
                || this == SPINNING_SLASH_FINISHER || this == TWIN_SPIRAL_PIERCE;
    }

    public boolean isBasicCombo() {
        return this.id >= 0 && this.id <= 5;
    }

    public boolean isLockedSkill() {
        return this == SPINNING_SLASH_DASH
                || this == SPINNING_SLASH_FINISHER
                || this == TWIN_SPIRAL_PIERCE
                || this == REVERSE_SWEEPING_RETREAT
                || this == DAGGER_DEFLECT_PARRY
                || this == PARRY_LETHAL_COUNTER;
    }

    public static DualBladeMoveType byId(byte id) {
        int idx = id & 0xFF;
        if (idx >= 0 && idx < VALUES.length) {
            return VALUES[idx];
        }
        return COMBO_1;
    }
}
