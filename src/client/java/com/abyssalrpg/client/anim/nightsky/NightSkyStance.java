package com.abyssalrpg.client.anim.nightsky;

/**
 * Thế thủ gốc & hằng số căn chỉnh `ItemInHandLayerMixin` cho **Night-Sky Blade
 * (Kirito — SAO Alicization)**:
 * - Dáng Kiếm Sĩ Đen một tay thanh thoát: thân thẳng thể thao, mũi kiếm xuôi
 * chéo nhẹ ra ngoài bên hông phải,
 * đầu nhìn thẳng `0°`, khóa khuỷu 1 trục (`elbowY = 0, elbowZ = 0, elbowX <=
 * 0`), scale F5 `0.78f`.
 */
public final class NightSkyStance {
    private NightSkyStance() {
    }

    public static final float WEAPON_SCALE = 0.78f;
    public static final float GRIP_OFFSET_Y = 0.0f;
    public static final float BASE_PITCH_DEG = -32.0f;
    public static final float BASE_YAW_DEG = -8.0f;
    public static final float BASE_ROLL_DEG = -16.0f;

    public static NightSkyPoseFrame idlePose() {
        return NightSkyPoseFrame.ofDegrees(
                -1.0f,
                5.0f, -16.0f, 0.0f,
                0.0f, 16.0f,
                -32.0f, -16.0f, 14.0f, -24.0f,
                16.0f, 8.0f, -14.0f, -18.0f,
                -13.0f, 0.0f, 8.0f,
                15.0f, 0.0f, -8.0f,
                0.0f, 0.0f, 0.0f);
    }
}
