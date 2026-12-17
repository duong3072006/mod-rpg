package com.abyssalrpg.client.renderer;

import com.abyssalrpg.client.anim.nightsky.NightSkyActionType;
import com.abyssalrpg.client.anim.nightsky.NightSkyComboState;
import com.abyssalrpg.client.anim.nightsky.NightSkyMixinBridge;
import com.abyssalrpg.registry.ModItems;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Optional;

/**
 * Bộ render Góc Nhìn Thứ Nhất (FPP) chuẩn **SAO: Alicization 60+ FPS Zero-Allocation** dùng chung cho
 * **Night-Sky Blade** và **Blue Rose Sword** (Đơn Kiếm 5-Hit riêng biệt & Song Kiếm 10-Hit):
 * - **Thay thế hoàn toàn** animation chém bổ củi vanilla.
 * - **Camera Look Sway (`smoothYaw`, `smoothPitch`) & Strafe Tilt:** Độc lập tốc độ khung hình (`SmoothAnimMath.expDamp`).
 * - **Nhịp thở 2 lớp, Walk Figure-8 & Combat Sprint:** Đặt gọn 2 góc dưới thoáng 100% tâm ngắm `+`;
 *   chạy nước rút nghiêng nhẹ mũi kiếm hướng ra ngoài và nhún nhịp nhàng theo bước chân (`walkAnimation`).
 * - **Quỹ đạo chém riêng biệt 1:1 góc nhìn thứ ba** (chéo trên-phải -> dưới-trái, ngang trái -> phải, chém ngược lên,
 *   đâm xoáy thẳng tới, bổ dọc, chém chéo chữ X 2 tay) với đường cong lực anime 4 giai đoạn (`animeSlashCurve`),
 *   nối đòn trực tiếp Pose-to-Pose, `blendOut` 7 ticks cuối combo và quán tính trễ pha mũi kiếm!
 */
public final class NightSkyFirstPersonRigRenderer {
    public static final float FPP_SWORD_SCALE = 0.76F;
    public static final float FPP_SWORD_LENGTH_MULT = 1.00F;

    /** Góc & tọa độ 1 tay trong không gian Camera FPP (bất biến cho hằng số pose). */
    public record HandFppPose(float tx, float ty, float tz, float yaw, float pitch, float roll, float bladeTwist) {}

    /** Buffer mutable tái sử dụng để loại bỏ 100% allocation mỗi frame! */
    private static final class MutableFppPose {
        float tx, ty, tz, yaw, pitch, roll, bladeTwist;

        void set(HandFppPose p) {
            this.tx = p.tx;
            this.ty = p.ty;
            this.tz = p.tz;
            this.yaw = p.yaw;
            this.pitch = p.pitch;
            this.roll = p.roll;
            this.bladeTwist = p.bladeTwist;
        }

        void copyFrom(MutableFppPose src) {
            this.tx = src.tx;
            this.ty = src.ty;
            this.tz = src.tz;
            this.yaw = src.yaw;
            this.pitch = src.pitch;
            this.roll = src.roll;
            this.bladeTwist = src.bladeTwist;
        }

        void setLerp(HandFppPose a, HandFppPose b, float t) {
            this.tx = Mth.lerp(t, a.tx, b.tx);
            this.ty = Mth.lerp(t, a.ty, b.ty);
            this.tz = Mth.lerp(t, a.tz, b.tz);
            this.yaw = Mth.lerp(t, a.yaw, b.yaw);
            this.pitch = Mth.lerp(t, a.pitch, b.pitch);
            this.roll = Mth.lerp(t, a.roll, b.roll);
            this.bladeTwist = Mth.lerp(t, a.bladeTwist, b.bladeTwist);
        }

        void setLerpUnclamped(HandFppPose a, HandFppPose b, float t) {
            this.tx = SmoothAnimMath.lerpUnclamped(t, a.tx, b.tx);
            this.ty = SmoothAnimMath.lerpUnclamped(t, a.ty, b.ty);
            this.tz = SmoothAnimMath.lerpUnclamped(t, a.tz, b.tz);
            this.yaw = SmoothAnimMath.lerpUnclamped(t, a.yaw, b.yaw);
            this.pitch = SmoothAnimMath.lerpUnclamped(t, a.pitch, b.pitch);
            this.roll = SmoothAnimMath.lerpUnclamped(t, a.roll, b.roll);
            this.bladeTwist = SmoothAnimMath.lerpUnclamped(t, a.bladeTwist, b.bladeTwist);
        }

        void lerpTo(HandFppPose target, float t) {
            this.tx = Mth.lerp(t, this.tx, target.tx);
            this.ty = Mth.lerp(t, this.ty, target.ty);
            this.tz = Mth.lerp(t, this.tz, target.tz);
            this.yaw = Mth.lerp(t, this.yaw, target.yaw);
            this.pitch = Mth.lerp(t, this.pitch, target.pitch);
            this.roll = Mth.lerp(t, this.roll, target.roll);
            this.bladeTwist = Mth.lerp(t, this.bladeTwist, target.bladeTwist);
        }

        void lerpTo(MutableFppPose target, float t) {
            this.tx = Mth.lerp(t, this.tx, target.tx);
            this.ty = Mth.lerp(t, this.ty, target.ty);
            this.tz = Mth.lerp(t, this.tz, target.tz);
            this.yaw = Mth.lerp(t, this.yaw, target.yaw);
            this.pitch = Mth.lerp(t, this.pitch, target.pitch);
            this.roll = Mth.lerp(t, this.roll, target.roll);
            this.bladeTwist = Mth.lerp(t, this.bladeTwist, target.bladeTwist);
        }

        /** Nội suy từ `from` (t=0) sang `this` (t=1) để nối đòn trực tiếp Pose-to-Pose! */
        void blendFrom(MutableFppPose from, float t) {
            float k = Mth.clamp(t, 0.0F, 1.0F);
            this.tx = Mth.lerp(k, from.tx, this.tx);
            this.ty = Mth.lerp(k, from.ty, this.ty);
            this.tz = Mth.lerp(k, from.tz, this.tz);
            this.yaw = Mth.lerp(k, from.yaw, this.yaw);
            this.pitch = Mth.lerp(k, from.pitch, this.pitch);
            this.roll = Mth.lerp(k, from.roll, this.roll);
            this.bladeTwist = Mth.lerp(k, from.bladeTwist, this.bladeTwist);
        }

        void blendFrom(HandFppPose from, float t) {
            float k = Mth.clamp(t, 0.0F, 1.0F);
            this.tx = Mth.lerp(k, from.tx, this.tx);
            this.ty = Mth.lerp(k, from.ty, this.ty);
            this.tz = Mth.lerp(k, from.tz, this.tz);
            this.yaw = Mth.lerp(k, from.yaw, this.yaw);
            this.pitch = Mth.lerp(k, from.pitch, this.pitch);
            this.roll = Mth.lerp(k, from.roll, this.roll);
            this.bladeTwist = Mth.lerp(k, from.bladeTwist, this.bladeTwist);
        }
    }

    // Zero-allocation scratch buffers (chỉ chạy trên Render Thread)
    private static final MutableFppPose SCRATCH_BASE = new MutableFppPose();
    private static final MutableFppPose SCRATCH_GUARD = new MutableFppPose();
    private static final MutableFppPose SCRATCH_ACT = new MutableFppPose();
    private static final MutableFppPose SCRATCH_RIGHT = new MutableFppPose();
    private static final MutableFppPose SCRATCH_LEFT = new MutableFppPose();
    private static final MutableFppPose PREV_END_RIGHT = new MutableFppPose();
    private static final MutableFppPose PREV_END_LEFT = new MutableFppPose();
    private static final MutableFppPose LAST_NEUTRAL_RIGHT = new MutableFppPose();
    private static final MutableFppPose LAST_NEUTRAL_LEFT = new MutableFppPose();
    private static final Quaternionf SCRATCH_SWORD_Q = new Quaternionf();
    private static final Quaternionf SCRATCH_ARM_Q = new Quaternionf();
    private static final Matrix3f SCRATCH_MAT3 = new Matrix3f();
    private static final Vector3f SCRATCH_SWORD_UP = new Vector3f();
    private static final Vector3f SCRATCH_GRIP = new Vector3f();
    private static final Vector3f SCRATCH_SHOULDER = new Vector3f();
    private static final Vector3f SCRATCH_DELTA = new Vector3f();
    private static final Vector3f SCRATCH_Y_ARM = new Vector3f();
    private static final Vector3f SCRATCH_X_ARM = new Vector3f();
    private static final Vector3f SCRATCH_Z_ARM = new Vector3f();

    // Camera Look Sway & Strafe Tilt state (FPS-independent, Zero-Allocation)
    private static long lastFrameNanos = 0L;
    private static int swayPlayerId = -1;
    private static float smoothYawDeg = 0.0F;
    private static float smoothPitchDeg = 0.0F;
    private static float smoothStrafe = 0.0F;
    private static float lookLagYawDeg = 0.0F;
    private static float lookLagPitchDeg = 0.0F;

    // Pose-to-Pose FPP chaining snapshot tracker
    private static int lastFppPlayerId = -1;
    @Nullable
    private static NightSkyActionType lastFppAction = null;
    private static float lastFppAlpha = 0.0F;
    private static boolean hasLastNeutralFpp = false;
    private static boolean hasPrevEndFpp = false;

    // Idle gọn góc dưới (hạ ty -0.08F so với trước để thoáng 100% tâm ngắm `+` & nắm chuôi vuông góc cổ tay không xuyên cẳng tay!)
    public static final HandFppPose IDLE_RIGHT = new HandFppPose(+0.56F, -0.56F, -0.76F, -12.0F, -24.0F, +16.0F, +44.0F);
    public static final HandFppPose IDLE_LEFT  = new HandFppPose(-0.56F, -0.56F, -0.76F, +12.0F, -24.0F, -16.0F, -44.0F);
    private static final HandFppPose SPRINT_RIGHT = new HandFppPose(+0.62F, -0.60F, -0.78F, -24.0F, -36.0F, -12.0F, +48.0F);
    private static final HandFppPose SPRINT_LEFT  = new HandFppPose(-0.62F, -0.60F, -0.78F, +24.0F, -36.0F, +12.0F, -48.0F);

    // Cross-Blade Guard FPP (3 ticks smooth cross-fade)
    private static final HandFppPose GUARD_1H_RIGHT   = new HandFppPose(+0.38F, -0.50F, -0.74F, +12.0F, -38.0F, +50.0F, +24.0F);
    private static final HandFppPose GUARD_DUAL_RIGHT = new HandFppPose(+0.40F, -0.50F, -0.74F, +12.0F, -38.0F, +52.0F, +24.0F);
    private static final HandFppPose GUARD_DUAL_LEFT  = new HandFppPose(-0.40F, -0.50F, -0.74F, -12.0F, -38.0F, -52.0F, -24.0F);
    private static final HandFppPose GUARD_OVER_RIGHT = new HandFppPose(+0.44F, -0.26F, -0.76F, +6.0F,  -26.0F, +66.0F, +16.0F);
    private static final HandFppPose GUARD_OVER_LEFT  = new HandFppPose(-0.44F, -0.26F, -0.76F, -6.0F,  -26.0F, -66.0F, -16.0F);

    private static final HandFppPose SHEATHE_RIGHT = new HandFppPose(+0.78F, +0.26F, -0.36F, -26.0F, +16.0F, -24.0F, +30.0F);
    private static final HandFppPose SHEATHE_LEFT  = new HandFppPose(-0.78F, +0.26F, -0.36F, +26.0F, +16.0F, +24.0F, -30.0F);

    // ================= QUỸ ĐẠO CHÉM FPP RIÊNG BIỆT ĐỒNG BỘ 1:1 GÓC NHÌN THỨ BA =================
    // 1. Chéo từ trên-phải -> dưới-trái (Diagonal Slant / Dark Slash)
    private static final HandFppPose H1_WIND_R = new HandFppPose(+0.76F, -0.20F, -0.68F, -22.0F, -22.0F, -24.0F, +36.0F);
    private static final HandFppPose H1_END_R  = new HandFppPose(+0.06F, -0.68F, -0.84F, +38.0F, -78.0F, +66.0F, +52.0F);
    private static final HandFppPose RECOIL_L  = new HandFppPose(-0.66F, -0.64F, -0.74F, +18.0F, -64.0F, -22.0F, -46.0F);

    // 2. Ngang từ trái -> phải (Horizontal Sweep — Left Hand Dual H2 & Right Hand Night Sky Solo H2)
    private static final HandFppPose H2_WIND_L    = new HandFppPose(-0.78F, -0.44F, -0.70F, +30.0F, -62.0F, +56.0F, -40.0F);
    private static final HandFppPose H2_END_L     = new HandFppPose(-0.04F, -0.52F, -0.84F, -38.0F, -74.0F, -66.0F, -54.0F);
    private static final HandFppPose NS_H2_WIND_R = new HandFppPose(-0.06F, -0.52F, -0.76F, +42.0F, -72.0F, +76.0F, +52.0F);
    private static final HandFppPose NS_H2_END_R  = new HandFppPose(+0.78F, -0.46F, -0.80F, -34.0F, -68.0F, -62.0F, +44.0F);
    private static final HandFppPose RECOIL_R     = new HandFppPose(+0.66F, -0.64F, -0.74F, -18.0F, -64.0F, +22.0F, +46.0F);

    // 2b. Blue Rose Solo H2 (Reverse Backhand — lật cổ tay +160° quét ngang ngược trái -> phải)
    private static final HandFppPose BR_H2_WIND_R = new HandFppPose(-0.04F, -0.56F, -0.76F, +44.0F, -74.0F, +70.0F, +160.0F);
    private static final HandFppPose BR_H2_END_R  = new HandFppPose(+0.76F, -0.42F, -0.80F, -36.0F, -66.0F, -64.0F, +175.0F);

    // 3. Bổ thẳng đứng từ trên xuống (Night Sky Solo H3 Vertical Arc)
    private static final HandFppPose NS_H3_OVER_R = new HandFppPose(+0.46F, -0.06F, -0.68F, -4.0F,  -8.0F,  +4.0F,  +38.0F);
    private static final HandFppPose NS_H3_DOWN_R = new HandFppPose(+0.38F, -0.76F, -0.88F, +6.0F,  -104.0F, +8.0F, +42.0F);

    // 4. Chém hất ngược từ dưới lên (Rising Crescent — Blue Rose Solo H3 & Dual H4 Reverse Backhand)
    private static final HandFppPose H2_1H_DIP_R  = new HandFppPose(+0.10F, -0.72F, -0.78F, +30.0F, -82.0F, +68.0F, +46.0F);
    private static final HandFppPose H2_1H_RISE_R = new HandFppPose(+0.72F, -0.20F, -0.76F, -26.0F, -24.0F, -30.0F, +34.0F);
    private static final HandFppPose D4_BACK_DIP_R  = new HandFppPose(+0.10F, -0.72F, -0.78F, +32.0F, -82.0F, +66.0F, +145.0F);
    private static final HandFppPose D4_BACK_RISE_R = new HandFppPose(+0.74F, -0.18F, -0.76F, -26.0F, -22.0F, -32.0F, +170.0F);

    // 5. Quét vòng cung ngang rộng (Whirl Slash / Shadow Crescent / Dual Whirlwind)
    private static final HandFppPose H3_WIND_R = new HandFppPose(+0.80F, -0.48F, -0.72F, -38.0F, -68.0F, -60.0F, +56.0F);
    private static final HandFppPose H3_WIND_L = new HandFppPose(-0.20F, -0.54F, -0.72F, -28.0F, -70.0F, -54.0F, -32.0F);
    private static final HandFppPose H3_END_R  = new HandFppPose(+0.02F, -0.54F, -0.82F, +42.0F, -72.0F, +74.0F, +56.0F);
    private static final HandFppPose H3_END_L  = new HandFppPose(-0.78F, -0.48F, -0.80F, +36.0F, -68.0F, +58.0F, -52.0F);

    // 6. Đâm thẳng & Đâm xoáy về trước (Rage Spike / Glacial Pierce / Spiral Fang / Twin-Blade Thrust)
    private static final HandFppPose THRUST_COIL_R = new HandFppPose(+0.60F, -0.64F, -0.54F, -8.0F,  -78.0F, +12.0F, +40.0F);
    private static final HandFppPose THRUST_COIL_L = new HandFppPose(-0.60F, -0.64F, -0.54F, +8.0F,  -78.0F, -12.0F, -40.0F);
    private static final HandFppPose THRUST_PEAK_R = new HandFppPose(+0.32F, -0.42F, -1.22F, +6.0F,  -86.0F, +10.0F, +36.0F);
    private static final HandFppPose THRUST_PEAK_L = new HandFppPose(-0.32F, -0.42F, -1.22F, -6.0F,  -86.0F, -10.0F, -36.0F);
    private static final HandFppPose SPIRAL_PEAK_R = new HandFppPose(+0.30F, -0.42F, -1.24F, +6.0F,  -88.0F, +8.0F,  +220.0F);
    private static final HandFppPose SPIRAL_PEAK_L = new HandFppPose(-0.30F, -0.42F, -1.24F, -6.0F,  -88.0F, -8.0F,  -220.0F);

    // 7. Chém chéo chữ X 2 tay & Hất móc tay trái (Twin Cross / Glacial Uppercut / Eclipse Finisher)
    private static final HandFppPose H5_WIND_R  = new HandFppPose(+0.80F, -0.28F, -0.68F, -28.0F, -32.0F, -30.0F, +40.0F);
    private static final HandFppPose H5_WIND_L  = new HandFppPose(-0.80F, -0.28F, -0.68F, +28.0F, -32.0F, +30.0F, -40.0F);
    private static final HandFppPose H5_CROSS_R = new HandFppPose(+0.20F, -0.46F, -0.90F, +28.0F, -54.0F, +58.0F, +36.0F);
    private static final HandFppPose H5_CROSS_L = new HandFppPose(-0.20F, -0.46F, -0.90F, -28.0F, -54.0F, -58.0F, -36.0F);
    private static final HandFppPose D7_DIP_L   = new HandFppPose(-0.14F, -0.74F, -0.78F, -30.0F, -84.0F, -64.0F, -44.0F);

    // 8. Góc nhìn thứ nhất Skill Song Kiếm (nửa dưới màn hình — giữ trống hoàn toàn tâm ngắm `+`!)
    private static final HandFppPose FPP_FLURRY_DASH_R   = new HandFppPose(+0.68F, -0.60F, -0.72F, -24.0F, -58.0F, -18.0F, +46.0F);
    private static final HandFppPose FPP_FLURRY_DASH_L   = new HandFppPose(-0.68F, -0.60F, -0.72F, +24.0F, -58.0F, +18.0F, -46.0F);
    private static final HandFppPose FPP_LOW_SLASH_R_A   = new HandFppPose(+0.78F, -0.46F, -0.74F, -32.0F, -52.0F, -44.0F, +44.0F);
    private static final HandFppPose FPP_LOW_SLASH_R_B   = new HandFppPose(+0.10F, -0.72F, -0.88F, +38.0F, -82.0F, +68.0F, +54.0F);
    private static final HandFppPose FPP_LOW_SLASH_L_A   = new HandFppPose(-0.78F, -0.46F, -0.74F, +32.0F, -52.0F, +44.0F, -44.0F);
    private static final HandFppPose FPP_LOW_SLASH_L_B   = new HandFppPose(-0.10F, -0.72F, -0.88F, -38.0F, -82.0F, -68.0F, -54.0F);
    private static final HandFppPose FPP_LOW_REV_R_A     = new HandFppPose(+0.12F, -0.76F, -0.80F, +32.0F, -84.0F, +64.0F, +155.0F);
    private static final HandFppPose FPP_LOW_REV_R_B     = new HandFppPose(+0.76F, -0.48F, -0.82F, -30.0F, -56.0F, -42.0F, +172.0F);
    private static final HandFppPose FPP_LOW_REV_L_A     = new HandFppPose(-0.12F, -0.76F, -0.80F, -32.0F, -84.0F, -64.0F, -155.0F);
    private static final HandFppPose FPP_LOW_REV_L_B     = new HandFppPose(-0.76F, -0.48F, -0.82F, +30.0F, -56.0F, +42.0F, -172.0F);
    private static final HandFppPose FPP_LOW_THRUST_R    = new HandFppPose(+0.34F, -0.58F, -1.24F, +6.0F,  -86.0F, +12.0F, +210.0F);
    private static final HandFppPose FPP_LOW_THRUST_L    = new HandFppPose(-0.34F, -0.58F, -1.24F, -6.0F,  -86.0F, -12.0F, -210.0F);
    private static final HandFppPose FPP_LOW_X_PREP_R    = new HandFppPose(+0.82F, -0.50F, -0.70F, -34.0F, -48.0F, -42.0F, +42.0F);
    private static final HandFppPose FPP_LOW_X_PREP_L    = new HandFppPose(-0.82F, -0.50F, -0.70F, +34.0F, -48.0F, +42.0F, -42.0F);
    private static final HandFppPose FPP_LOW_X_FINAL_R   = new HandFppPose(+0.22F, -0.60F, -0.96F, +28.0F, -68.0F, +62.0F, +36.0F);
    private static final HandFppPose FPP_LOW_X_FINAL_L   = new HandFppPose(-0.22F, -0.60F, -0.96F, -28.0F, -68.0F, -62.0F, -36.0F);

    private static final HandFppPose RAISE_R = new HandFppPose(+0.64F, -0.14F, -0.68F, -14.0F, -14.0F, -16.0F, +34.0F);
    private static final HandFppPose RAISE_L = new HandFppPose(-0.64F, -0.14F, -0.68F, +14.0F, -14.0F, +16.0F, -34.0F);
    private static final HandFppPose PLUNGE_R = new HandFppPose(+0.26F, -0.66F, -0.86F, +10.0F, -118.0F, +12.0F, +32.0F);

    private NightSkyFirstPersonRigRenderer() {}

    public static void render(AbstractClientPlayer player, ItemStack mainStack,
                              float partialTicks, float pitch,
                              PoseStack poseStack, MultiBufferSource buffer, int combinedLight) {
        if (player.isInvisible()) {
            return;
        }
        int id = player.getId();
        ItemStack offStack = player.getOffhandItem();
        boolean dualWield = NightSkyMixinBridge.isDualWielding(player);
        boolean swordInScabbard = NightSkyMixinBridge.isSwordInHipScabbard(player, partialTicks);
        float walkBlend = NightSkyMixinBridge.getWalkBlend(id, partialTicks);
        float guard = NightSkyMixinBridge.getGuardBlend(id, partialTicks);
        float overhead = NightSkyMixinBridge.getGuardOverheadBlend(id, partialTicks);
        float sprint = NightSkyMixinBridge.getSprintBlend(id, partialTicks);
        float sheathe = NightSkyMixinBridge.getSheatheBlend(id, partialTicks);

        Optional<NightSkyComboState.ActiveAction> poseAct = NightSkyMixinBridge.getPoseAction(player, partialTicks);
        NightSkyActionType act = poseAct.map(NightSkyComboState.ActiveAction::action).orElse(null);
        float actionAlpha = poseAct.map(NightSkyComboState.ActiveAction::progress).orElse(0.0F);
        float recoveryBlendOut = poseAct.map(NightSkyComboState.ActiveAction::recoveryBlendOut).orElse(1.0F);

        float rPitchLag = NightSkyMixinBridge.getRightBladePitchLag(id, partialTicks);
        float rRollLag = NightSkyMixinBridge.getRightBladeRollLag(id, partialTicks);
        float lPitchLag = NightSkyMixinBridge.getLeftBladePitchLag(id, partialTicks);
        float lRollLag = NightSkyMixinBridge.getLeftBladeRollLag(id, partialTicks);

        renderKiritoFirstPerson(player, mainStack, offStack, true, dualWield, swordInScabbard, partialTicks,
                walkBlend, guard, overhead, sprint, sheathe,
                act, actionAlpha, recoveryBlendOut,
                rPitchLag, rRollLag, lPitchLag, lRollLag,
                poseStack, buffer, combinedLight);
    }

    /** Overload 14 tham số giữ tương thích ngược. */
    public static void renderKiritoFirstPerson(
            AbstractClientPlayer player,
            ItemStack mainStack,
            ItemStack offStack,
            boolean dualWield,
            boolean swordInScabbard,
            float guard,
            float overhead,
            float sprint,
            float sheathe,
            @Nullable NightSkyActionType act,
            float actionAlpha,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int combinedLight
    ) {
        renderKiritoFirstPerson(player, mainStack, offStack, mainStack.is(ModItems.NIGHT_SKY_BLADE),
                dualWield, swordInScabbard, 0.0F,
                0.0F, guard, overhead, sprint, sheathe,
                act, actionAlpha, 0.0F,
                0.0F, 0.0F, 0.0F, 0.0F,
                poseStack, buffer, combinedLight);
    }

    public static void renderKiritoFirstPerson(
            AbstractClientPlayer player,
            ItemStack mainStack,
            ItemStack offStack,
            boolean isNightSkyMain,
            boolean dualWield,
            boolean swordInScabbard,
            float partialTicks,
            float walkBlend,
            float guard,
            float overhead,
            float sprint,
            float sheathe,
            @Nullable NightSkyActionType act,
            float actionAlpha,
            float recoveryBlendOut,
            float rPitchLag,
            float rRollLag,
            float lPitchLag,
            float lRollLag,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int combinedLight
    ) {
        if ((swordInScabbard && act != NightSkyActionType.SHEATHE && act != NightSkyActionType.UNSHEATHE)
                || (act == NightSkyActionType.SHEATHE && actionAlpha >= 0.78F)) {
            hasPrevEndFpp = false;
            lastFppAction = null;
            return;
        }

        // 1. Cập nhật Camera Look Sway (`smoothYaw`, `smoothPitch`) & Strafe Tilt độc lập FPS
        updateCameraSway(player, partialTicks);

        // 2. Chụp ảnh Pose-to-Pose FPP mỗi khi bắt đầu đòn mới để nối đòn mượt không giật về Idle!
        int playerId = player.getId();
        boolean isCombo = (act != null && act.isComboStep());
        boolean isDualSkill = (act != null && act.isDualSkill());
        boolean actionLive = (act != null) && ((isCombo || isDualSkill)
                ? (actionAlpha > 0.001F && recoveryBlendOut < 0.999F)
                : (actionAlpha > 0.001F && actionAlpha < 0.999F));
        if (playerId != lastFppPlayerId) {
            lastFppPlayerId = playerId;
            lastFppAction = null;
            lastFppAlpha = 0.0F;
            hasLastNeutralFpp = false;
            hasPrevEndFpp = false;
        }
        if (actionLive) {
            boolean newActionStarted = (act != lastFppAction) || (actionAlpha < lastFppAlpha - 0.15F);
            if (newActionStarted && hasLastNeutralFpp) {
                PREV_END_RIGHT.copyFrom(LAST_NEUTRAL_RIGHT);
                PREV_END_LEFT.copyFrom(LAST_NEUTRAL_LEFT);
                hasPrevEndFpp = true;
            }
            lastFppAction = act;
            lastFppAlpha = actionAlpha;
        } else {
            lastFppAction = null;
            lastFppAlpha = 0.0F;
            hasPrevEndFpp = false;
        }

        float ageTicks = player.tickCount + partialTicks;
        float limbPos = player.walkAnimation.position(partialTicks);
        float walkAmp = Mth.clamp(player.walkAnimation.speed(partialTicks), 0.0F, 1.0F);
        boolean lockPlant = (act == NightSkyActionType.WEAPON_ART_2 && actionLive);
        float swayScale = lockPlant ? 0.0F
                : (actionLive && actionAlpha < 0.999F ? 0.35F : (1.0F - 0.55F * guard));

        // 3. Tính & vẽ Tay Phải (Main Hand)
        evaluateHandPoseInto(SCRATCH_RIGHT, false, isNightSkyMain, dualWield,
                walkBlend, guard, overhead, sprint, sheathe,
                actionLive ? act : null, actionAlpha, recoveryBlendOut,
                ageTicks, limbPos, walkAmp);
        LAST_NEUTRAL_RIGHT.copyFrom(SCRATCH_RIGHT);
        applyCameraSwayAndLag(SCRATCH_RIGHT, false, swayScale, lockPlant ? 0.0F : rPitchLag, lockPlant ? 0.0F : rRollLag);
        renderSwordAtFppPose(player, mainStack, false, SCRATCH_RIGHT, poseStack, buffer, combinedLight);

        // 4. Tính & vẽ Tay Trái (Offhand Dual-Wield — giữ nguyên ẩn kiếm phụ khi đang cắm kiếm [R]!)
        boolean hideOffhandForPlant = (act == NightSkyActionType.WEAPON_ART_2 && actionLive
                && (mainStack.is(ModItems.NIGHT_SKY_BLADE) || mainStack.is(ModItems.BLUE_ROSE_SWORD)));
        if (dualWield && !offStack.isEmpty() && !hideOffhandForPlant) {
            evaluateHandPoseInto(SCRATCH_LEFT, true, isNightSkyMain, true,
                    walkBlend, guard, overhead, sprint, sheathe,
                    actionLive ? act : null, actionAlpha, recoveryBlendOut,
                    ageTicks, limbPos, walkAmp);
            LAST_NEUTRAL_LEFT.copyFrom(SCRATCH_LEFT);
            applyCameraSwayAndLag(SCRATCH_LEFT, true, swayScale, lockPlant ? 0.0F : lPitchLag, lockPlant ? 0.0F : lRollLag);
            renderSwordAtFppPose(player, offStack, true, SCRATCH_LEFT, poseStack, buffer, combinedLight);
        } else {
            LAST_NEUTRAL_LEFT.set(IDLE_LEFT);
        }
        hasLastNeutralFpp = true;
    }

    private static void updateCameraSway(AbstractClientPlayer player, float partialTicks) {
        long now = System.nanoTime();
        float dtSec;
        if (lastFrameNanos == 0L || swayPlayerId != player.getId()) {
            dtSec = 0.016F;
            swayPlayerId = player.getId();
            smoothYawDeg = player.getViewYRot(partialTicks);
            smoothPitchDeg = player.getViewXRot(partialTicks);
            smoothStrafe = 0.0F;
        } else {
            dtSec = (now - lastFrameNanos) * 1.0E-9F;
            if (dtSec > 0.25F) {
                smoothYawDeg = player.getViewYRot(partialTicks);
                smoothPitchDeg = player.getViewXRot(partialTicks);
                smoothStrafe = 0.0F;
                dtSec = 0.016F;
            } else {
                dtSec = Mth.clamp(dtSec, 0.0F, 0.05F);
            }
        }
        lastFrameNanos = now;

        float rawYaw = player.getViewYRot(partialTicks);
        float rawPitch = player.getViewXRot(partialTicks);
        smoothYawDeg = SmoothAnimMath.expDampAngle(smoothYawDeg, rawYaw, 13.5F, dtSec);
        smoothPitchDeg = SmoothAnimMath.expDamp(smoothPitchDeg, rawPitch, 13.5F, dtSec);

        // Input ngang `xxa` (+1 khi đi trái A, -1 khi đi phải D) -> nghiêng mượt theo hướng strafe!
        float targetStrafe = Mth.clamp(player.xxa, -1.0F, 1.0F);
        smoothStrafe = SmoothAnimMath.expDamp(smoothStrafe, targetStrafe, 10.5F, dtSec);

        lookLagYawDeg = Mth.clamp(Mth.wrapDegrees(rawYaw - smoothYawDeg), -16.0F, +16.0F);
        lookLagPitchDeg = Mth.clamp(rawPitch - smoothPitchDeg, -14.0F, +14.0F);
    }

    private static void applyCameraSwayAndLag(MutableFppPose pose, boolean isLeft,
                                              float swayScale, float bladePitchLag, float bladeRollLag) {
        if (swayScale > 0.001F) {
            pose.tx += (-lookLagYawDeg * 0.0040F + smoothStrafe * 0.024F) * swayScale;
            pose.ty += (lookLagPitchDeg * 0.0035F) * swayScale;
            pose.yaw += (-lookLagYawDeg * 0.40F) * swayScale;
            pose.pitch += (lookLagPitchDeg * 0.36F) * swayScale;
            pose.roll += (-lookLagYawDeg * 0.24F + smoothStrafe * 5.2F) * swayScale;
        }
        // Quán tính mũi kiếm 2 - 3 ticks đồng bộ từ MixinBridge (phụ thêm cảm giác thép thật!)
        pose.pitch += Mth.clamp(bladePitchLag * 0.42F, -7.5F, +7.5F);
        pose.roll  += Mth.clamp((isLeft ? -bladeRollLag : bladeRollLag) * 0.35F, -6.0F, +6.0F);
    }

    private static void evaluateHandPoseInto(
            MutableFppPose out,
            boolean isLeft,
            boolean isNightSkyMain,
            boolean dual,
            float walkBlend,
            float guard,
            float overhead,
            float sprint,
            float sheathe,
            @Nullable NightSkyActionType act,
            float alpha,
            float recoveryBlendOut,
            float ageTicks,
            float limbPos,
            float walkAmp
    ) {
        HandFppPose idle = isLeft ? IDLE_LEFT : IDLE_RIGHT;
        HandFppPose spr  = isLeft ? SPRINT_LEFT : SPRINT_RIGHT;
        float side = isLeft ? -1.0F : 1.0F;

        // 1. Nền Idle <-> Walk <-> Combat Sprint (4 ticks cross-fade)
        float sprCurve = SmoothAnimMath.easeInOutCubic(sprint);
        if (sprCurve > 0.001F) {
            SCRATCH_BASE.setLerp(idle, spr, sprCurve);
        } else {
            SCRATCH_BASE.set(idle);
        }

        // Nhịp thở 2 lớp mềm mại khi đứng Idle (giữ gọn góc dưới thoáng 100% tâm ngắm `+`!)
        float idleWeight = (1.0F - SmoothAnimMath.smoothstep(sprint))
                * (1.0F - SmoothAnimMath.smoothstep(guard))
                * (1.0F - SmoothAnimMath.smoothstep(sheathe));
        if (idleWeight > 0.005F) {
            float slowBreath = Mth.sin(ageTicks * 0.072F);
            float microSway  = Mth.sin(ageTicks * 0.145F + 0.85F);
            float tipLagSin  = Mth.sin(ageTicks * 0.072F - 0.55F);
            SCRATCH_BASE.tx += side * (slowBreath * 0.0045F + microSway * 0.0018F) * idleWeight;
            SCRATCH_BASE.ty += (slowBreath * 0.0110F + microSway * 0.0032F) * idleWeight;
            SCRATCH_BASE.pitch += tipLagSin * 1.55F * idleWeight;
            SCRATCH_BASE.roll  += side * microSway * 0.85F * idleWeight;
        }

        // Đi bộ (Walk Figure-8 bob nhẹ theo bước chân)
        float walkWeight = walkBlend * (1.0F - sprint) * (1.0F - guard) * (1.0F - sheathe);
        if (walkWeight > 0.005F) {
            float wAmp = Math.max(walkAmp, 0.25F * walkWeight) * SmoothAnimMath.easeInOutCubic(walkWeight);
            float stepCos = Mth.cos(limbPos * 0.6662F) * wAmp;
            float stepBob = Math.abs(Mth.sin(limbPos * 0.6662F)) * wAmp;
            float stepLag = Mth.cos(limbPos * 0.6662F - 0.55F) * wAmp;
            SCRATCH_BASE.tx += stepCos * 0.020F;
            SCRATCH_BASE.ty -= stepBob * 0.022F;
            SCRATCH_BASE.pitch -= stepBob * 3.0F + side * stepLag * 1.6F;
            SCRATCH_BASE.roll  += stepLag * 2.2F;
        }

        // Chạy nước rút (Sprint — nghiêng nhẹ mũi kiếm ra ngoài + nhún nhịp nhàng theo bước chân!)
        float sprBobWeight = sprCurve * (1.0F - guard) * (1.0F - sheathe);
        if (sprBobWeight > 0.005F) {
            float sAmp = Math.max(walkAmp, 0.65F) * sprBobWeight;
            float sCos = Mth.cos(limbPos * 0.6662F) * sAmp;
            float sBob = Math.abs(Mth.sin(limbPos * 0.6662F)) * sAmp;
            float sLag = Mth.cos(limbPos * 0.6662F - 0.55F) * sAmp;
            SCRATCH_BASE.tx += side * (0.016F * sBob) + sCos * 0.026F;
            SCRATCH_BASE.ty -= 0.038F * sBob;
            SCRATCH_BASE.tz += side * (0.022F * sCos);
            SCRATCH_BASE.pitch += -5.2F * sBob + side * sLag * 3.6F;
            SCRATCH_BASE.roll  += side * (-3.4F * sBob) + sLag * 2.4F;
        }

        // 2. Guard (3 ticks smooth cross-fade)
        if (guard > 0.001F) {
            HandFppPose gFront = isLeft ? GUARD_DUAL_LEFT : (dual ? GUARD_DUAL_RIGHT : GUARD_1H_RIGHT);
            HandFppPose gOver  = isLeft ? GUARD_OVER_LEFT : GUARD_OVER_RIGHT;
            if (overhead > 0.001F) {
                SCRATCH_GUARD.setLerp(gFront, gOver, SmoothAnimMath.smootherstep(overhead));
            } else {
                SCRATCH_GUARD.set(gFront);
            }
            SCRATCH_BASE.lerpTo(SCRATCH_GUARD, SmoothAnimMath.easeInOutCubic(guard));
        }

        if (sheathe > 0.001F && act == null) {
            HandFppPose sh = isLeft ? SHEATHE_LEFT : SHEATHE_RIGHT;
            SCRATCH_BASE.lerpTo(sh, SmoothAnimMath.smootherstep(sheathe));
        }

        if (act == null) {
            out.copyFrom(SCRATCH_BASE);
            return;
        }

        // 3. Chiêu thức / Combo FPP đồng bộ 1:1 góc nhìn thứ ba (Pose-to-Pose + 4-Stage Anime Curve!)
        float clampedAlpha = Mth.clamp(alpha, 0.0F, 1.0F);
        MutableFppPose prevEnd = hasPrevEndFpp ? (isLeft ? PREV_END_LEFT : PREV_END_RIGHT) : null;
        evaluateActionHandPoseInto(SCRATCH_ACT, prevEnd, isLeft, isNightSkyMain, dual, act, clampedAlpha, idle);

        if (act.isComboStep() || act.isDualSkill()) {
            // Nhịp thở siêu nhẹ khi đang giữ thế cuối nối đòn combo
            if (act.isComboStep() && clampedAlpha >= 0.72F) {
                float holdBreath = Mth.sin(ageTicks * 0.11F) * 0.008F * (1.0F - recoveryBlendOut);
                SCRATCH_ACT.ty += holdBreath;
                SCRATCH_ACT.pitch += holdBreath * 90.0F;
            }
            // Combo: blendOut 7 ticks | Dual Skill: cross-fade 3 ticks về Idle (ngắt mượt ngay nếu Guard/Sprint)!
            float interrupt = (clampedAlpha >= 0.999F) ? Math.max(guard, sprint) : 0.0F;
            float effectiveRec = Mth.clamp(Math.max(recoveryBlendOut, interrupt), 0.0F, 1.0F);
            if (effectiveRec > 0.001F) {
                SCRATCH_ACT.lerpTo(SCRATCH_BASE, SmoothAnimMath.easeInOutCubic(effectiveRec));
            }
        } else if (act != NightSkyActionType.SHEATHE && act != NightSkyActionType.UNSHEATHE
                && act != NightSkyActionType.PARRY_DEFLECT && clampedAlpha > 0.84F) {
            float blendBack = SmoothAnimMath.easeInOutCubic((clampedAlpha - 0.84F) / 0.16F);
            SCRATCH_ACT.lerpTo(SCRATCH_BASE, blendBack);
        }

        out.copyFrom(SCRATCH_ACT);
    }

    /**
     * Đánh giá 1 quỹ đạo chém FPP theo đúng đường cong lực anime 4 giai đoạn:
     * - `0.00 -> 0.22`: Chuyển thẳng Pose-to-Pose từ `prevEnd` sang tư thế lấy đà nén lực (`-0.14`).
     * - `0.22 -> 0.55`: Bùng nổ quất cực nhanh `-0.14 -> +1.08` (`easeOutExpo`).
     * - `0.55 -> 0.72`: Mũi kiếm vẩy vượt ngưỡng `+8%` rồi thu hồi êm `+1.08 -> +1.00`.
     * - `0.72 -> 1.00`: Giữ chắc tư thế cuối (`+1.00`) sẵn sàng nối tiếp đòn sau!
     */
    private static void evalFppAnimeSlash(
            MutableFppPose out, @Nullable MutableFppPose prevEnd,
            HandFppPose defaultFrom, HandFppPose wind, HandFppPose end,
            float alpha, boolean isLeft
    ) {
        float curve = SmoothAnimMath.animeSlashCurve(alpha);
        out.setLerpUnclamped(wind, end, curve);
        if (alpha < 0.22F) {
            float toWind = SmoothAnimMath.easeInOutCubic(alpha / 0.22F);
            if (prevEnd != null) {
                out.blendFrom(prevEnd, toWind);
            } else {
                out.blendFrom(defaultFrom, toWind);
            }
        }
        float tipLag = SmoothAnimMath.animeBladeTipLag(alpha);
        out.pitch += tipLag * 8.5F;
        out.roll  += (isLeft ? +1.0F : -1.0F) * tipLag * 4.2F;
    }

    /** Tư thế thu giữ thăng bằng của tay không chém (nối mượt từ `prevEnd`, không snap). */
    private static void evalFppSupportRecoil(
            MutableFppPose out, @Nullable MutableFppPose prevEnd,
            HandFppPose idle, HandFppPose recoil, float alpha
    ) {
        float w = SmoothAnimMath.smoothstep(Mth.clamp(alpha / 0.55F, 0.0F, 1.0F));
        out.setLerp(idle, recoil, w * 0.78F);
        if (alpha < 0.24F && prevEnd != null) {
            out.blendFrom(prevEnd, SmoothAnimMath.easeInOutCubic(alpha / 0.24F));
        }
    }

    private static void evaluateActionHandPoseInto(
            MutableFppPose out, @Nullable MutableFppPose prevEnd,
            boolean isLeft, boolean isNightSkyMain, boolean dual,
            NightSkyActionType act, float alpha, HandFppPose idle
    ) {
        switch (act) {
            // ================= 10-HIT DUAL-BLADES FPP COMBO =================
            case DUAL_1 -> {
                // Hit 1 (Right): Chém chéo từ trên-phải -> dưới-trái
                if (!isLeft) evalFppAnimeSlash(out, prevEnd, idle, H1_WIND_R, H1_END_R, alpha, false);
                else evalFppSupportRecoil(out, prevEnd, idle, RECOIL_L, alpha);
            }
            case DUAL_2 -> {
                // Hit 2 (Left): Quét ngang từ trái -> phải
                if (isLeft) evalFppAnimeSlash(out, prevEnd, idle, H2_WIND_L, H2_END_L, alpha, true);
                else evalFppSupportRecoil(out, prevEnd, idle, RECOIL_R, alpha);
            }
            case DUAL_3 -> {
                // Hit 3 (Both): Chém chéo chữ X đồng thời 2 tay!
                HandFppPose w = isLeft ? H5_WIND_L : H5_WIND_R;
                HandFppPose x = isLeft ? H5_CROSS_L : H5_CROSS_R;
                evalFppAnimeSlash(out, prevEnd, idle, w, x, alpha, isLeft);
            }
            case DUAL_4 -> {
                // Hit 4 (Right): Lật cổ tay chém ngược hất chéo từ dưới-trái lên trên-phải!
                if (!isLeft) evalFppAnimeSlash(out, prevEnd, H1_END_R, D4_BACK_DIP_R, D4_BACK_RISE_R, alpha, false);
                else evalFppSupportRecoil(out, prevEnd, idle, RECOIL_L, alpha);
            }
            case DUAL_5 -> {
                // Hit 5 (Left): Đâm xoáy băng thẳng tới bằng tay trái (bladeTwist xoáy 180°)!
                if (isLeft) evalFppAnimeSlash(out, prevEnd, idle, THRUST_COIL_L, SPIRAL_PEAK_L, alpha, true);
                else evalFppSupportRecoil(out, prevEnd, idle, RECOIL_R, alpha);
            }
            case DUAL_6 -> {
                // Hit 6 (Right): Chém vòng cung ngang rộng từ phải sang trái!
                if (!isLeft) evalFppAnimeSlash(out, prevEnd, idle, H3_WIND_R, H3_END_R, alpha, false);
                else evalFppSupportRecoil(out, prevEnd, idle, RECOIL_L, alpha);
            }
            case DUAL_7 -> {
                // Hit 7 (Left): Chém hất mạnh từ dưới lên cao bằng tay trái!
                if (isLeft) evalFppAnimeSlash(out, prevEnd, idle, D7_DIP_L, RAISE_L, alpha, true);
                else evalFppSupportRecoil(out, prevEnd, idle, RECOIL_R, alpha);
            }
            case DUAL_8 -> {
                // Hit 8 (Both): Xoay vòng chém quét ngang kép cả 2 lưỡi!
                HandFppPose w = isLeft ? H3_WIND_L : H3_WIND_R;
                HandFppPose e = isLeft ? H3_END_L : H3_END_R;
                evalFppAnimeSlash(out, prevEnd, idle, w, e, alpha, isLeft);
            }
            case DUAL_9, DASH_THRUST -> {
                // Hit 9 (Both): Thu kiếm 2 bên -> Đâm thẳng song song về tâm ngắm!
                HandFppPose c = isLeft ? THRUST_COIL_L : THRUST_COIL_R;
                HandFppPose p = isLeft ? THRUST_PEAK_L : THRUST_PEAK_R;
                evalFppAnimeSlash(out, prevEnd, idle, c, p, alpha, isLeft);
            }
            case DUAL_10 -> {
                // Hit 10 Finisher (Both): Giơ cao 2 kiếm -> Bổ chéo chữ X chốt hạ đầy uy lực!
                HandFppPose r = isLeft ? RAISE_L : RAISE_R;
                HandFppPose x = isLeft ? H5_CROSS_L : H5_CROSS_R;
                evalFppAnimeSlash(out, prevEnd, idle, r, x, alpha, isLeft);
            }

            // ================= SOLO 5-HIT COMBO (ĐỒNG BỘ 1:1 NIGHT SKY vs BLUE ROSE) =================
            case ATTACK_1 -> {
                // Solo Hit 1: Chém chéo từ trên-phải -> dưới-trái
                if (!isLeft) evalFppAnimeSlash(out, prevEnd, idle, H1_WIND_R, H1_END_R, alpha, false);
                else evalFppSupportRecoil(out, prevEnd, idle, RECOIL_L, alpha);
            }
            case ATTACK_2 -> {
                if (dual) {
                    if (isLeft) evalFppAnimeSlash(out, prevEnd, idle, H2_WIND_L, H2_END_L, alpha, true);
                    else evalFppSupportRecoil(out, prevEnd, idle, RECOIL_R, alpha);
                } else if (isNightSkyMain) {
                    // Night Sky Hit 2: Chém ngang từ trái -> phải ngang tầm ngực!
                    evalFppAnimeSlash(out, prevEnd, H1_END_R, NS_H2_WIND_R, NS_H2_END_R, alpha, false);
                } else {
                    // Blue Rose Hit 2: Lật cổ tay Reverse Backhand quét ngang trái -> phải!
                    evalFppAnimeSlash(out, prevEnd, H1_END_R, BR_H2_WIND_R, BR_H2_END_R, alpha, false);
                }
            }
            case ATTACK_3 -> {
                if (dual) {
                    HandFppPose w = isLeft ? H5_WIND_L : H5_WIND_R;
                    HandFppPose x = isLeft ? H5_CROSS_L : H5_CROSS_R;
                    evalFppAnimeSlash(out, prevEnd, idle, w, x, alpha, isLeft);
                } else if (isNightSkyMain) {
                    // Night Sky Hit 3: Bổ thẳng đứng từ trên đỉnh đầu xuống!
                    evalFppAnimeSlash(out, prevEnd, NS_H2_END_R, NS_H3_OVER_R, NS_H3_DOWN_R, alpha, false);
                } else {
                    // Blue Rose Hit 3: Chém hất ngược từ dưới-trái lên trên-phải (Rising Crescent)!
                    evalFppAnimeSlash(out, prevEnd, BR_H2_END_R, H2_1H_DIP_R, H2_1H_RISE_R, alpha, false);
                }
            }
            case ATTACK_4 -> {
                if (dual) {
                    HandFppPose c = isLeft ? THRUST_COIL_L : THRUST_COIL_R;
                    HandFppPose p = isLeft ? THRUST_PEAK_L : THRUST_PEAK_R;
                    evalFppAnimeSlash(out, prevEnd, idle, c, p, alpha, isLeft);
                } else if (isNightSkyMain) {
                    // Night Sky Hit 4 (Rage Spike): Co lực -> Đâm thẳng mũi kiếm về tâm ngắm!
                    evalFppAnimeSlash(out, prevEnd, NS_H3_DOWN_R, THRUST_COIL_R, THRUST_PEAK_R, alpha, false);
                } else {
                    // Blue Rose Hit 4 (Whirl Slash): Quét ngang diện rộng cực mượt!
                    evalFppAnimeSlash(out, prevEnd, H2_1H_RISE_R, H3_WIND_R, H3_END_R, alpha, false);
                }
            }
            case ATTACK_5 -> {
                if (dual) {
                    HandFppPose r = isLeft ? RAISE_L : RAISE_R;
                    HandFppPose x = isLeft ? H5_CROSS_L : H5_CROSS_R;
                    evalFppAnimeSlash(out, prevEnd, idle, r, x, alpha, isLeft);
                } else if (isNightSkyMain) {
                    // Night Sky Hit 5 (Savage Fulcrum Finisher): Hất chéo ngược lên -> Bổ chéo chữ X chốt hạ!
                    if (alpha < 0.42F) {
                        evalFppAnimeSlash(out, prevEnd, THRUST_PEAK_R, H2_1H_DIP_R, H2_1H_RISE_R, alpha / 0.42F, false);
                    } else {
                        float u = (alpha - 0.42F) / 0.58F;
                        float curve = SmoothAnimMath.animeSlashCurve(0.18F + u * 0.82F);
                        float normC = Mth.clamp((curve + 0.14F) / 1.14F, 0.0F, 1.08F);
                        out.setLerpUnclamped(H1_WIND_R, H1_END_R, normC);
                        out.pitch += SmoothAnimMath.animeBladeTipLag(0.18F + u * 0.82F) * 9.5F;
                    }
                } else {
                    // Blue Rose Hit 5 (Glacial Pierce Finisher): Đâm xoáy 180° thẳng tới!
                    evalFppAnimeSlash(out, prevEnd, H3_END_R, THRUST_COIL_R, SPIRAL_PEAK_R, alpha, false);
                }
            }
            case AIR_SLASH -> {
                HandFppPose r = isLeft ? RAISE_L : RAISE_R;
                HandFppPose x = isLeft ? H5_CROSS_L : (dual ? H5_CROSS_R : H1_END_R);
                evalFppAnimeSlash(out, prevEnd, idle, r, x, alpha, isLeft);
            }
            case CROUCH_UPPERCUT -> {
                HandFppPose d = isLeft ? D7_DIP_L : (dual ? H5_CROSS_R : H2_1H_DIP_R);
                HandFppPose r = isLeft ? RAISE_L : RAISE_R;
                evalFppAnimeSlash(out, prevEnd, idle, d, r, alpha, isLeft);
            }

            // ================= SOLO & DUAL SKILLS (GIỮ NGUYÊN 100% POSE CẮM KIẾM [R]!) =================
            case WEAPON_ART_1 -> {
                HandFppPose c = isLeft ? THRUST_COIL_L : THRUST_COIL_R;
                HandFppPose p = isLeft ? THRUST_PEAK_L : THRUST_PEAK_R;
                if (alpha < 0.22F) out.setLerp(idle, c, SmoothAnimMath.easeInOutCubic(alpha / 0.22F));
                else if (alpha < 0.56F) out.setLerp(c, p, SmoothAnimMath.easeOutExpo((alpha - 0.22F) / 0.34F));
                else out.setLerp(p, idle, SmoothAnimMath.easeInOutCubic((alpha - 0.56F) / 0.44F));
            }
            case WEAPON_ART_2 -> {
                // Solo Skill 2: Night Sky Expansion / Blue Rose Bloom (Cắm thẳng đứng thanh kiếm giữ suốt 16 ticks đầu!)
                if (alpha < 0.08F) out.setLerp(idle, PLUNGE_R, SmoothAnimMath.easeOutQuart(alpha / 0.08F));
                else if (alpha < 0.58F) out.set(PLUNGE_R);
                else out.setLerp(PLUNGE_R, idle, SmoothAnimMath.easeInOutCubic((alpha - 0.58F) / 0.42F));
            }
            case DOUBLE_CIRCULAR -> {
                // Song Luân Trảm FPP (8 ticks): 2 nhát quét vòng tốc độ cao ở nửa dưới màn hình (thoáng 100% tâm `+`!)
                if (alpha < 0.50F) {
                    float u = SmoothAnimMath.easeOutQuart(alpha / 0.50F);
                    if (isLeft) out.setLerp(FPP_LOW_SLASH_L_A, FPP_LOW_SLASH_L_B, u);
                    else out.setLerp(FPP_LOW_SLASH_R_A, FPP_LOW_SLASH_R_B, u);
                } else {
                    float u = SmoothAnimMath.easeOutQuart((alpha - 0.50F) / 0.50F);
                    if (isLeft) out.setLerp(FPP_LOW_REV_L_A, FPP_LOW_REV_L_B, u);
                    else out.setLerp(FPP_LOW_REV_R_A, FPP_LOW_REV_R_B, u);
                }
                float tipLag = SmoothAnimMath.animeBladeTipLag(alpha);
                out.pitch += tipLag * 9.5F;
                out.roll  += (isLeft ? +1.0F : -1.0F) * tipLag * 5.0F;
            }
            case PARRY_DEFLECT -> {
                HandFppPose g = isLeft ? GUARD_DUAL_LEFT : (dual ? GUARD_DUAL_RIGHT : GUARD_1H_RIGHT);
                HandFppPose w = isLeft ? H5_WIND_L : H5_WIND_R;
                HandFppPose x = isLeft ? H5_CROSS_L : (dual ? H5_CROSS_R : H1_END_R);
                if (alpha < 0.32F) out.setLerp(g, w, SmoothAnimMath.easeOutExpo(alpha / 0.32F));
                else if (alpha < 0.68F) out.setLerp(w, x, SmoothAnimMath.easeOutQuart((alpha - 0.32F) / 0.36F));
                else out.setLerp(x, idle, SmoothAnimMath.easeInOutCubic((alpha - 0.68F) / 0.32F));
            }
            case SHEATHE -> out.setLerp(idle, isLeft ? SHEATHE_LEFT : SHEATHE_RIGHT,
                    SmoothAnimMath.smootherstep(Mth.clamp(alpha / 0.76F, 0.0F, 1.0F)));
            case UNSHEATHE -> out.setLerp(isLeft ? SHEATHE_LEFT : SHEATHE_RIGHT, idle,
                    SmoothAnimMath.easeOutQuart(Mth.clamp((alpha - 0.20F) / 0.80F, 0.0F, 1.0F)));
            case STARBURST_STREAM -> {
                // Tinh Bộc Lưu FPP (18 ticks): Lao thấp (0-2t) -> 8 góc chém đan chéo siêu tốc nửa dưới (2-15t) -> X-Cross easeOutBack 1.06 (15-18t)!
                if (alpha < 0.111F) {
                    float u = SmoothAnimMath.easeOutQuart(alpha / 0.111F);
                    out.setLerp(idle, isLeft ? FPP_FLURRY_DASH_L : FPP_FLURRY_DASH_R, u);
                } else if (alpha < 0.833F) {
                    float scaled = ((alpha - 0.111F) / 0.722F) * 15.0F;
                    int beat = Math.min(14, (int) scaled);
                    float bt = Mth.clamp(scaled - beat, 0.0F, 1.0F);
                    evalFppDualFlurryBeat(out, isLeft, beat, bt);
                } else {
                    float u = Mth.clamp((alpha - 0.833F) / 0.167F, 0.0F, 1.0F);
                    float bounce = SmoothAnimMath.easeOutBack(Mth.clamp(u / 0.55F, 0.0F, 1.0F), 1.06F);
                    out.setLerpUnclamped(
                            isLeft ? FPP_LOW_X_PREP_L : FPP_LOW_X_PREP_R,
                            isLeft ? FPP_LOW_X_FINAL_L : FPP_LOW_X_FINAL_R, bounce);
                    out.pitch += SmoothAnimMath.animeBladeTipLag(Mth.clamp(u / 0.75F, 0.0F, 1.0F)) * 8.5F;
                }
            }
            case THE_ECLIPSE -> {
                // Nhật Thực FPP (22 ticks): Lao thấp (0-2t) -> 26 liên trảm 8 góc nửa dưới (2-20t) -> Bổ Chéo Kép easeOutBack 1.06 (20-22t)!
                if (alpha < 0.091F) {
                    float u = SmoothAnimMath.easeOutQuart(alpha / 0.091F);
                    out.setLerp(idle, isLeft ? FPP_FLURRY_DASH_L : FPP_FLURRY_DASH_R, u);
                } else if (alpha < 0.909F) {
                    float scaled = ((alpha - 0.091F) / 0.818F) * 26.0F;
                    int beat = Math.min(25, (int) scaled);
                    float bt = Mth.clamp(scaled - beat, 0.0F, 1.0F);
                    evalFppDualFlurryBeat(out, isLeft, beat, bt);
                } else {
                    float u = Mth.clamp((alpha - 0.909F) / 0.091F, 0.0F, 1.0F);
                    float bounce = SmoothAnimMath.easeOutBack(Mth.clamp(u / 0.58F, 0.0F, 1.0F), 1.06F);
                    out.setLerpUnclamped(
                            isLeft ? FPP_LOW_X_PREP_L : FPP_LOW_X_PREP_R,
                            isLeft ? FPP_LOW_X_FINAL_L : FPP_LOW_X_FINAL_R, bounce);
                    out.pitch += SmoothAnimMath.animeBladeTipLag(Mth.clamp(u / 0.78F, 0.0F, 1.0F)) * 9.0F;
                }
            }
        }
    }

    /**
     * 8 góc chém FPP đan chéo trái/phải tốc độ siêu thanh ở nửa dưới màn hình (`ty <= -0.46F`),
     * giữ trống 100% tâm ngắm `+` không che khuất tầm nhìn!
     */
    private static void evalFppDualFlurryBeat(MutableFppPose out, boolean isLeft, int beat, float bt) {
        float e = SmoothAnimMath.easeOutExpo(bt);
        switch (beat & 7) {
            case 0 -> {
                if (!isLeft) out.setLerp(FPP_LOW_SLASH_R_A, FPP_LOW_SLASH_R_B, e);
                else out.setLerp(FPP_FLURRY_DASH_L, RECOIL_L, e);
            }
            case 1 -> {
                if (isLeft) out.setLerp(FPP_LOW_SLASH_L_A, FPP_LOW_SLASH_L_B, e);
                else out.setLerp(FPP_FLURRY_DASH_R, RECOIL_R, e);
            }
            case 2 -> {
                if (!isLeft) out.setLerp(FPP_LOW_REV_R_A, FPP_LOW_REV_R_B, e);
                else out.setLerp(RECOIL_L, FPP_FLURRY_DASH_L, e);
            }
            case 3 -> {
                if (isLeft) out.setLerp(THRUST_COIL_L, FPP_LOW_THRUST_L, e);
                else out.setLerp(RECOIL_R, FPP_FLURRY_DASH_R, e);
            }
            case 4 -> out.setLerp(isLeft ? FPP_LOW_X_PREP_L : FPP_LOW_X_PREP_R,
                    isLeft ? FPP_LOW_X_FINAL_L : FPP_LOW_X_FINAL_R, e);
            case 5 -> {
                if (!isLeft) out.setLerp(FPP_LOW_X_PREP_R, FPP_LOW_SLASH_R_B, e);
                else out.setLerp(FPP_FLURRY_DASH_L, RECOIL_L, e);
            }
            case 6 -> {
                if (isLeft) out.setLerp(FPP_LOW_REV_L_A, FPP_LOW_REV_L_B, e);
                else out.setLerp(FPP_FLURRY_DASH_R, RECOIL_R, e);
            }
            default -> {
                if (!isLeft) out.setLerp(FPP_LOW_SLASH_R_A, FPP_LOW_THRUST_R, e);
                else out.setLerp(FPP_LOW_REV_L_A, FPP_LOW_SLASH_L_B, e);
            }
        }
        float tipLag = SmoothAnimMath.animeBladeTipLag(bt);
        out.pitch += tipLag * 8.0F;
        out.roll  += (isLeft ? +1.0F : -1.0F) * tipLag * 4.0F;
    }

    private static void renderSwordAtFppPose(AbstractClientPlayer player, ItemStack stack, boolean isLeftHand,
                                             MutableFppPose p, PoseStack poseStack, MultiBufferSource buffer, int combinedLight) {
        renderGrippingPlayerArmRaw(poseStack, buffer, player, isLeftHand,
                p.tx, p.ty, p.tz, p.yaw, p.pitch, p.roll, combinedLight);

        poseStack.pushPose();
        poseStack.translate(p.tx, p.ty, p.tz);
        poseStack.mulPose(Axis.YP.rotationDegrees(p.yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(p.pitch));
        poseStack.mulPose(Axis.ZP.rotationDegrees(p.roll));
        poseStack.mulPose(Axis.YP.rotationDegrees(p.bladeTwist));

        if (stack.is(ModItems.NIGHT_SKY_BLADE)) {
            poseStack.scale(FPP_SWORD_SCALE * NightSkyBladeGeoRenderer.BLADE_DEPTH_X,
                    FPP_SWORD_SCALE * FPP_SWORD_LENGTH_MULT,
                    FPP_SWORD_SCALE * NightSkyBladeGeoRenderer.BLADE_WIDTH_Z);
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            NightSkyBladeGeoRenderer.setCurrentRenderEntityId(player.getId());
            try {
                NightSkyBladeGeoRenderer.renderThirdPersonDirect(stack,
                        isLeftHand ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                        poseStack, buffer, combinedLight, OverlayTexture.NO_OVERLAY);
            } finally {
                NightSkyBladeGeoRenderer.setCurrentRenderEntityId(-1);
            }
        } else if (stack.is(ModItems.BLUE_ROSE_SWORD)) {
            poseStack.scale(FPP_SWORD_SCALE * BlueRoseSwordGeoRenderer.BLADE_DEPTH_X,
                    FPP_SWORD_SCALE * FPP_SWORD_LENGTH_MULT * BlueRoseSwordGeoRenderer.GEO_LENGTH_NORM,
                    FPP_SWORD_SCALE * BlueRoseSwordGeoRenderer.BLADE_WIDTH_Z);
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            BlueRoseSwordGeoRenderer.setCurrentRenderEntityId(player.getId());
            try {
                BlueRoseSwordGeoRenderer.renderThirdPersonDirect(stack,
                        isLeftHand ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                        poseStack, buffer, combinedLight, OverlayTexture.NO_OVERLAY);
            } finally {
                BlueRoseSwordGeoRenderer.setCurrentRenderEntityId(-1);
            }
        } else {
            poseStack.scale(0.76F, 0.76F, 0.76F);
            Minecraft.getInstance().getItemRenderer().renderStatic(player, stack,
                    isLeftHand ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                    isLeftHand, poseStack, buffer, player.level(), combinedLight, OverlayTexture.NO_OVERLAY, player.getId());
        }
        poseStack.popPose();
    }

    /** Public compatibility wrapper for GeoItemRenderer fallback path (0 allocations!). */
    public static void renderGrippingPlayerArm(PoseStack poseStack, MultiBufferSource buffer,
                                               AbstractClientPlayer player, boolean isLeftHand, HandFppPose p, int combinedLight) {
        renderGrippingPlayerArmRaw(poseStack, buffer, player, isLeftHand,
                p.tx, p.ty, p.tz, p.yaw, p.pitch, p.roll, combinedLight);
    }

    private static void renderGrippingPlayerArmRaw(PoseStack poseStack, MultiBufferSource buffer,
                                                   AbstractClientPlayer player, boolean isLeftHand,
                                                   float tx, float ty, float tz, float yaw, float pitch, float roll,
                                                   int combinedLight) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer playerRenderer)) {
            return;
        }

        float side = isLeftHand ? -1.0F : 1.0F;
        SCRATCH_SWORD_Q.identity()
                .rotateY(yaw * Mth.DEG_TO_RAD)
                .rotateX(pitch * Mth.DEG_TO_RAD)
                .rotateZ(roll * Mth.DEG_TO_RAD);
        SCRATCH_SWORD_UP.set(0.0F, 1.0F, 0.0F).rotate(SCRATCH_SWORD_Q).normalize();

        // Đặt tâm nắm đấm bám ngay sát dưới chắn kiếm (trên đoạn chuôi cầm), giữ phần đuôi chuôi/pommel
        // thò gọn dưới lòng bàn tay/cổ tay — 0% đâm xuyên dọc mặt trên cẳng tay!
        SCRATCH_GRIP.set(tx, ty, tz)
                .fma(+0.052F, SCRATCH_SWORD_UP);
        SCRATCH_SHOULDER.set(side * 1.12F, ty - 0.38F, tz + 0.42F);

        SCRATCH_DELTA.set(SCRATCH_GRIP).sub(SCRATCH_SHOULDER);
        float dist = SCRATCH_DELTA.length();
        if (dist < 1e-4F) {
            return;
        }
        SCRATCH_Y_ARM.set(SCRATCH_DELTA).div(dist);

        // Khóa góc cổ tay gần vuông góc với trục chuôi kiếm (góc >= 66°, |Y_ARM · SWORD_UP| <= 0.40)
        // để cẳng tay hướng chéo tự nhiên từ góc dưới màn hình lên nắm đấm mà chuôi dưới vẫn thoát gọn
        // dưới lòng bàn tay — KHÔNG BAO GIỜ xuyên vào ống tay áo!
        float align = SCRATCH_Y_ARM.dot(SCRATCH_SWORD_UP);
        float clampedAlign = Mth.clamp(align, -0.20F, +0.40F);
        if (align != clampedAlign) {
            SCRATCH_Y_ARM.fma(-(align - clampedAlign), SCRATCH_SWORD_UP);
            if (SCRATCH_Y_ARM.lengthSquared() < 1e-4F) {
                SCRATCH_Y_ARM.set(-side, 0.0F, 0.0F);
            } else {
                SCRATCH_Y_ARM.normalize();
            }
        }

        // Trục +Z_ARM (mặt dưới/ngón út của nắm đấm) chiếu thẳng theo -SWORD_UP vuông góc Y_ARM ->
        // lưỡi kiếm trồi chuẩn từ mặt ngón cái (-Z_ARM), đuôi chuôi & pommel giấu gọn dưới cổ tay (+Z_ARM)!
        float yDotUp = SCRATCH_Y_ARM.dot(SCRATCH_SWORD_UP);
        SCRATCH_Z_ARM.set(-SCRATCH_SWORD_UP.x, -SCRATCH_SWORD_UP.y, -SCRATCH_SWORD_UP.z)
                .fma(+yDotUp, SCRATCH_Y_ARM);
        if (SCRATCH_Z_ARM.lengthSquared() < 1e-4F) {
            SCRATCH_Z_ARM.set(0.0F, -1.0F, 0.0F);
        } else {
            SCRATCH_Z_ARM.normalize();
        }
        SCRATCH_X_ARM.set(SCRATCH_Y_ARM).cross(SCRATCH_Z_ARM).normalize();
        SCRATCH_Z_ARM.set(SCRATCH_X_ARM).cross(SCRATCH_Y_ARM).normalize();
        SCRATCH_MAT3.setColumn(0, SCRATCH_X_ARM)
                .setColumn(1, SCRATCH_Y_ARM)
                .setColumn(2, SCRATCH_Z_ARM)
                .getNormalizedRotation(SCRATCH_ARM_Q);

        boolean slim = (player.getSkin().model() == PlayerSkin.Model.SLIM);
        float fistOffX = (isLeftHand ? -1.0F : 1.0F) * (slim ? (5.5F / 16.0F) : (6.0F / 16.0F));
        float fistOffY = -11.0F / 16.0F;
        float armScaleXZ = 0.44F;
        float armScaleY = Mth.clamp((dist / (11.0F / 16.0F)) * 0.90F, armScaleXZ, 0.66F);

        poseStack.pushPose();
        poseStack.translate(SCRATCH_GRIP.x, SCRATCH_GRIP.y, SCRATCH_GRIP.z);
        poseStack.mulPose(SCRATCH_ARM_Q);
        poseStack.scale(armScaleXZ, armScaleY, armScaleXZ);
        poseStack.translate(fistOffX, fistOffY, 0.0F);
        if (isLeftHand) {
            playerRenderer.renderLeftHand(poseStack, buffer, combinedLight, player);
        } else {
            playerRenderer.renderRightHand(poseStack, buffer, combinedLight, player);
        }
        poseStack.popPose();
    }
}
