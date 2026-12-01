package com.abyssalrpg.client.anim.abyssal;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;

/**
 * Khung pose toàn thân bất biến cấp phát-0 cho bộ rig Đinh Ba & Đèn Lồng Biển Sâu:
 * - Chứa struct `KeyPose` đã giải tọa độ 3D chính xác (khóa khuỷu tay 1 trục `elbowY = 0, elbowZ = 0, elbowX <= 0`, đầu nhìn thẳng `0°`).
 * - Chứa `FullBodyPose` tái sử dụng cùng trạng thái phát sáng của Đinh Ba & Đèn Lồng tay phụ.
 */
public final class AbyssalPoseFrame {
    public record KeyPose(
            float rootY, float rootZ, float rootYawDeg,
            float bodyX, float bodyY, float bodyZ,
            float headX, float headY,
            float rLegX, float lLegX, float rKneeX, float lKneeX,
            float rArmX, float rArmY, float rArmZ, float rElbX, float rPosX, float rPosZ,
            float lArmX, float lArmY, float lArmZ, float lElbX, float lPosX, float lPosZ,
            float rbP, float rbR, float rbY, float rOffX, float rOffY, float rOffZ,
            float lbP, float lbR, float lbY, float lOffX, float lOffY, float lOffZ
    ) {}

    public final FullBodyPose bodyPose = new FullBodyPose();
    public AbyssalLoadout loadout = AbyssalLoadout.NONE;
    public AbyssalStance stance = AbyssalStance.STANDING;
    public AbyssalActionType action = AbyssalActionType.IDLE;
    public float actionAlpha = 0.0F;
    public float tridentGlowBoost = 0.0F;
    public float lanternGlowBoost = 0.0F;

    public void reset() {
        this.bodyPose.reset();
        this.loadout = AbyssalLoadout.NONE;
        this.stance = AbyssalStance.STANDING;
        this.action = AbyssalActionType.IDLE;
        this.actionAlpha = 0.0F;
        this.tridentGlowBoost = 0.0F;
        this.lanternGlowBoost = 0.0F;
    }

    public void copyFrom(AbyssalPoseFrame src) {
        this.bodyPose.copyFrom(src.bodyPose);
        this.loadout = src.loadout;
        this.stance = src.stance;
        this.action = src.action;
        this.actionAlpha = src.actionAlpha;
        this.tridentGlowBoost = src.tridentGlowBoost;
        this.lanternGlowBoost = src.lanternGlowBoost;
    }
}
