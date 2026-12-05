package com.abyssalrpg.client.renderer;

import com.abyssalrpg.client.anim.nightsky.NightSkyActionType;
import com.abyssalrpg.client.anim.nightsky.NightSkyMixinBridge;
import com.abyssalrpg.registry.ModItems;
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

/**
 * Bộ render Góc Nhìn Thứ Nhất (FPP) chuẩn **Kirito (SAO: Alicization)** gọn sâu phối cảnh 3D (`scale = 0.55F`)
 * dùng chung cho cả **Night-Sky Blade** và **Blue Rose Sword** (hỗ trợ hoàn chỉnh Đơn Kiếm & Song Kiếm):
 * - **Idle / Sprint gọn, sâu `-Z`:** Chuôi giấu dưới mép đáy, mũi kiếm chĩa sâu về phía trước-trong chỉ chiếm
 *   ~48–53% chiều cao màn hình (tuyệt đối không dựng đứng chạm nóc), **0% che tâm ngắm (`+`)**, **0% dao động sin** (`AGENTS.md`).
 * - **Combo 5 nhịp *Starburst Stream* + Guard + Parry + Double Circular + Starburst Stream 16-Hit + Sheathe/Unsheathe:**
 *   Mọi đòn vung xoay quanh khớp cổ tay dưới-phải / dưới-trái, nối mượt 100% từ Idle không nhảy khung, kèm `0.06s` hit-stop ở Hit 5.
 * - **Không render vỏ kiếm ở FPP** vì cả 2 vỏ kiếm đã được đeo chéo chữ X áp sát sau lưng nhân vật.
 */
public final class NightSkyFirstPersonRigRenderer {
    /** Tỷ lệ cân đối sắc nét (`~0.76F` FPP, giảm ~16% độ dài quá khổ để cân đối tự nhiên như ảnh mẫu). */
    public static final float FPP_SWORD_SCALE = 0.76F;
    public static final float FPP_SWORD_LENGTH_MULT = 1.00F;

    /** Góc & tọa độ 1 tay trong không gian Camera FPP (tay phải / tay trái độc lập). */
    public record HandFppPose(float tx, float ty, float tz, float yaw, float pitch, float roll, float bladeTwist) {
        static HandFppPose lerp(HandFppPose a, HandFppPose b, float t) {
            return new HandFppPose(
                    Mth.lerp(t, a.tx, b.tx),
                    Mth.lerp(t, a.ty, b.ty),
                    Mth.lerp(t, a.tz, b.tz),
                    Mth.lerp(t, a.yaw, b.yaw),
                    Mth.lerp(t, a.pitch, b.pitch),
                    Mth.lerp(t, a.roll, b.roll),
                    Mth.lerp(t, a.bladeTwist, b.bladeTwist)
            );
        }
    }

    // Tư thế FPP Idle hạ thấp -0.08F gọn gàng (`ty = -0.46F`), lộ trọn chắn kiếm phía trên nắm tay & 0% che '+', 0% dao động sin!
    public static final HandFppPose IDLE_RIGHT = new HandFppPose(+0.56F, -0.46F, -0.74F, -12.0F, -42.0F, +18.0F, +44.0F);
    public static final HandFppPose IDLE_LEFT  = new HandFppPose(-0.56F, -0.46F, -0.74F, +12.0F, -42.0F, -18.0F, -44.0F);

    // Sprint: nghiêng nhẹ sâu về trước & mở rộng biên (0% dao động sin theo AGENTS.md!)
    private static final HandFppPose SPRINT_RIGHT = new HandFppPose(+0.60F, -0.50F, -0.78F, -16.0F, -48.0F, +14.0F, +48.0F);
    private static final HandFppPose SPRINT_LEFT  = new HandFppPose(-0.60F, -0.50F, -0.78F, +16.0F, -48.0F, -14.0F, -48.0F);

    // Đỡ Kiếm (1H Diagonal Guard & Dual X-Guard — hạ thấp giao điểm X hẳn dưới tâm ngắm '+' -> 0% che tầm nhìn!)
    private static final HandFppPose GUARD_1H_RIGHT   = new HandFppPose(+0.38F, -0.50F, -0.74F, +12.0F, -38.0F, +50.0F, +24.0F);
    private static final HandFppPose GUARD_DUAL_RIGHT = new HandFppPose(+0.42F, -0.52F, -0.74F, +10.0F, -38.0F, +50.0F, +26.0F);
    private static final HandFppPose GUARD_DUAL_LEFT  = new HandFppPose(-0.42F, -0.52F, -0.74F, -10.0F, -38.0F, -50.0F, -26.0F);
    private static final HandFppPose GUARD_OVER_RIGHT = new HandFppPose(+0.44F, -0.26F, -0.76F, +6.0F,  -26.0F, +66.0F, +16.0F);
    private static final HandFppPose GUARD_OVER_LEFT  = new HandFppPose(-0.44F, -0.26F, -0.76F, -6.0F,  -26.0F, -66.0F, -16.0F);

    // Sheathe / Unsheathe (vung lên vai ra sau lưng cất vào vỏ chéo chữ X!)
    private static final HandFppPose SHEATHE_RIGHT = new HandFppPose(+0.78F, +0.26F, -0.36F, -26.0F, +16.0F, -24.0F, +30.0F);
    private static final HandFppPose SHEATHE_LEFT  = new HandFppPose(-0.78F, +0.26F, -0.36F, +26.0F, +16.0F, +24.0F, -30.0F);

    // Hit 1: Bổ chéo phải (Top-Right -> Bottom-Left) + đối trọng tay trái
    private static final HandFppPose H1_WIND_R = new HandFppPose(+0.74F, -0.24F, -0.68F, -20.0F, -24.0F, -22.0F, +36.0F);
    private static final HandFppPose H1_END_R  = new HandFppPose(+0.12F, -0.64F, -0.84F, +34.0F, -78.0F, +62.0F, +52.0F);
    private static final HandFppPose RECOIL_L  = new HandFppPose(-0.66F, -0.66F, -0.74F, +18.0F, -66.0F, -20.0F, -46.0F);

    // Hit 2 (Dual): Chém ngược trái (Top-Left -> Bottom-Right) + đối trọng tay phải
    private static final HandFppPose H2_WIND_L = new HandFppPose(-0.74F, -0.24F, -0.68F, +20.0F, -24.0F, +22.0F, -36.0F);
    private static final HandFppPose H2_END_L  = new HandFppPose(-0.12F, -0.64F, -0.84F, -34.0F, -78.0F, -62.0F, -52.0F);
    private static final HandFppPose RECOIL_R  = new HandFppPose(+0.66F, -0.66F, -0.74F, -18.0F, -66.0F, +20.0F, +46.0F);

    // Hit 2 (1H): Quét hất chéo từ thấp-trái lên cao-phải
    private static final HandFppPose H2_1H_DIP_R  = new HandFppPose(+0.16F, -0.68F, -0.78F, +28.0F, -76.0F, +66.0F, +46.0F);
    private static final HandFppPose H2_1H_RISE_R = new HandFppPose(+0.70F, -0.26F, -0.76F, -24.0F, -28.0F, -28.0F, +34.0F);

    // Hit 3 (Dual): Rapid Twin Horizontal Sweep (Phải -> Trái tầm thấp-giữa, 0% che '+')
    private static final HandFppPose H3_WIND_R = new HandFppPose(+0.78F, -0.50F, -0.72F, -36.0F, -68.0F, -58.0F, +56.0F);
    private static final HandFppPose H3_WIND_L = new HandFppPose(-0.22F, -0.56F, -0.72F, -26.0F, -70.0F, -52.0F, -32.0F);
    private static final HandFppPose H3_END_R  = new HandFppPose(+0.06F, -0.54F, -0.82F, +38.0F, -72.0F, +72.0F, +56.0F);
    private static final HandFppPose H3_END_L  = new HandFppPose(-0.76F, -0.50F, -0.80F, +34.0F, -68.0F, +56.0F, -52.0F);

    // Hit 4 (Dual) & Vorpal Thrust (1H / Dash): Thu chuôi -> Đâm sâu dọc -Z sát dưới-phải/trái tâm ngắm '+'
    private static final HandFppPose THRUST_COIL_R = new HandFppPose(+0.58F, -0.64F, -0.56F, -8.0F,  -78.0F, +12.0F, +40.0F);
    private static final HandFppPose THRUST_COIL_L = new HandFppPose(-0.58F, -0.64F, -0.56F, +8.0F,  -78.0F, -12.0F, -40.0F);
    private static final HandFppPose THRUST_PEAK_R = new HandFppPose(+0.34F, -0.44F, -1.16F, +6.0F,  -86.0F, +10.0F, +36.0F);
    private static final HandFppPose THRUST_PEAK_L = new HandFppPose(-0.34F, -0.44F, -1.16F, -6.0F,  -86.0F, -10.0F, -36.0F);

    // Hit 5 (Dual): STARBURST CROSS X-Finisher (Mở rộng 2 cánh -> Chém bắt chéo chữ X + 0.06s hit-stop!)
    private static final HandFppPose H5_WIND_R  = new HandFppPose(+0.78F, -0.32F, -0.68F, -26.0F, -34.0F, -28.0F, +40.0F);
    private static final HandFppPose H5_WIND_L  = new HandFppPose(-0.78F, -0.32F, -0.68F, +26.0F, -34.0F, +28.0F, -40.0F);
    private static final HandFppPose H5_CROSS_R = new HandFppPose(+0.22F, -0.44F, -0.88F, +24.0F, -52.0F, +54.0F, +36.0F);
    private static final HandFppPose H5_CROSS_L = new HandFppPose(-0.22F, -0.44F, -0.88F, -24.0F, -52.0F, -54.0F, -36.0F);

    // Overhead Raise (Weapon Art 2 / Leap Slam / Starburst Hit 15)
    private static final HandFppPose RAISE_R = new HandFppPose(+0.62F, -0.18F, -0.68F, -14.0F, -16.0F, -14.0F, +34.0F);
    private static final HandFppPose RAISE_L = new HandFppPose(-0.62F, -0.18F, -0.68F, +14.0F, -16.0F, +14.0F, -34.0F);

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
        float guard = NightSkyMixinBridge.getGuardBlend(id, partialTicks);
        float overhead = NightSkyMixinBridge.getGuardOverheadBlend(id, partialTicks);
        float sprint = NightSkyMixinBridge.getSprintBlend(id, partialTicks);
        float sheathe = NightSkyMixinBridge.getSheatheBlend(id, partialTicks);
        float actionAlpha = NightSkyMixinBridge.getActionProgress(player);
        NightSkyActionType act = NightSkyMixinBridge.getActiveAction(player);

        renderKiritoFirstPerson(player, mainStack, offStack, dualWield, swordInScabbard,
                guard, overhead, sprint, sheathe, act, actionAlpha, poseStack, buffer, combinedLight);
    }

    /**
     * Điểm render FPP thống nhất cho cả {@link NightSkyFirstPersonRigRenderer} và {@link BlueRoseFirstPersonRigRenderer}.
     */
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
        // Khi kiếm đã tra gọn vào vỏ đeo chéo sau lưng -> không hiện kiếm chắn tầm nhìn FPP!
        if ((swordInScabbard && act != NightSkyActionType.SHEATHE && act != NightSkyActionType.UNSHEATHE)
                || (act == NightSkyActionType.SHEATHE && actionAlpha >= 0.78F)) {
            return;
        }

        HandFppPose rightPose = evaluateHandPose(false, dualWield, guard, overhead, sprint, sheathe, act, actionAlpha);
        renderSwordAtFppPose(player, mainStack, false, rightPose, poseStack, buffer, combinedLight);

        if (dualWield && !offStack.isEmpty()) {
            HandFppPose leftPose = evaluateHandPose(true, true, guard, overhead, sprint, sheathe, act, actionAlpha);
            renderSwordAtFppPose(player, offStack, true, leftPose, poseStack, buffer, combinedLight);
        }
    }

    /** Đánh giá pose FPP cho 1 tay (`isLeft == false` là tay phải, `true` là tay trái). Public để script preview dùng chung! */
    public static HandFppPose evaluateHandPose(
            boolean isLeft,
            boolean dual,
            float guard,
            float overhead,
            float sprint,
            float sheathe,
            @Nullable NightSkyActionType act,
            float alpha
    ) {
        HandFppPose idle = isLeft ? IDLE_LEFT : IDLE_RIGHT;
        HandFppPose spr  = isLeft ? SPRINT_LEFT : SPRINT_RIGHT;
        HandFppPose base = (sprint > 0.001F) ? HandFppPose.lerp(idle, spr, smootherstep(sprint)) : idle;

        if (guard > 0.001F) {
            HandFppPose gFront = isLeft ? GUARD_DUAL_LEFT : (dual ? GUARD_DUAL_RIGHT : GUARD_1H_RIGHT);
            HandFppPose gOver  = isLeft ? GUARD_OVER_LEFT : GUARD_OVER_RIGHT;
            HandFppPose gPose  = (overhead > 0.001F) ? HandFppPose.lerp(gFront, gOver, smootherstep(overhead)) : gFront;
            base = HandFppPose.lerp(base, gPose, smootherstep(guard));
        }

        if (sheathe > 0.001F && act == null) {
            HandFppPose sh = isLeft ? SHEATHE_LEFT : SHEATHE_RIGHT;
            base = HandFppPose.lerp(base, sh, smootherstep(sheathe));
        }

        if (act == null || alpha <= 0.001F || alpha >= 0.999F) {
            return base;
        }

        HandFppPose actPose = evaluateActionHandPose(isLeft, dual, act, alpha, idle);
        if (act != NightSkyActionType.SHEATHE && act != NightSkyActionType.UNSHEATHE
                && act != NightSkyActionType.PARRY_DEFLECT && alpha > 0.84F) {
            float blendBack = smootherstep((alpha - 0.84F) / 0.16F);
            return HandFppPose.lerp(actPose, base, blendBack);
        }
        return actPose;
    }

    private static HandFppPose evaluateActionHandPose(boolean isLeft, boolean dual,
            NightSkyActionType act, float alpha, HandFppPose idle) {
        return switch (act) {
            case ATTACK_1 -> {
                if (!isLeft) {
                    if (alpha < 0.22F) yield HandFppPose.lerp(idle, H1_WIND_R, easeOutCubic(alpha / 0.22F));
                    if (alpha < 0.56F) yield HandFppPose.lerp(H1_WIND_R, H1_END_R, easeOutQuart((alpha - 0.22F) / 0.34F));
                    yield HandFppPose.lerp(H1_END_R, idle, smootherstep((alpha - 0.56F) / 0.44F));
                } else {
                    float w = Mth.sin(Mth.clamp(alpha, 0.0F, 1.0F) * Mth.PI);
                    yield HandFppPose.lerp(idle, RECOIL_L, w * 0.85F);
                }
            }
            case ATTACK_2 -> {
                if (dual) {
                    if (isLeft) {
                        if (alpha < 0.22F) yield HandFppPose.lerp(idle, H2_WIND_L, easeOutCubic(alpha / 0.22F));
                        if (alpha < 0.56F) yield HandFppPose.lerp(H2_WIND_L, H2_END_L, easeOutQuart((alpha - 0.22F) / 0.34F));
                        yield HandFppPose.lerp(H2_END_L, idle, smootherstep((alpha - 0.56F) / 0.44F));
                    } else {
                        float w = Mth.sin(Mth.clamp(alpha, 0.0F, 1.0F) * Mth.PI);
                        yield HandFppPose.lerp(idle, RECOIL_R, w * 0.85F);
                    }
                } else {
                    if (alpha < 0.24F) yield HandFppPose.lerp(idle, H2_1H_DIP_R, easeOutCubic(alpha / 0.24F));
                    if (alpha < 0.60F) yield HandFppPose.lerp(H2_1H_DIP_R, H2_1H_RISE_R, easeOutQuart((alpha - 0.24F) / 0.36F));
                    yield HandFppPose.lerp(H2_1H_RISE_R, idle, smootherstep((alpha - 0.60F) / 0.40F));
                }
            }
            case ATTACK_3 -> {
                if (dual) {
                    HandFppPose w = isLeft ? H3_WIND_L : H3_WIND_R;
                    HandFppPose e = isLeft ? H3_END_L  : H3_END_R;
                    if (alpha < 0.24F) yield HandFppPose.lerp(idle, w, easeOutCubic(alpha / 0.24F));
                    if (alpha < 0.60F) yield HandFppPose.lerp(w, e, easeOutExpo((alpha - 0.24F) / 0.36F));
                    yield HandFppPose.lerp(e, idle, smootherstep((alpha - 0.60F) / 0.40F));
                } else {
                    if (alpha < 0.26F) yield HandFppPose.lerp(idle, H3_WIND_R, easeOutCubic(alpha / 0.26F));
                    if (alpha < 0.60F) yield HandFppPose.lerp(H3_WIND_R, H3_END_R, easeOutExpo((alpha - 0.26F) / 0.34F));
                    yield HandFppPose.lerp(H3_END_R, idle, smootherstep((alpha - 0.60F) / 0.40F));
                }
            }
            case ATTACK_4 -> {
                if (dual) {
                    HandFppPose c = isLeft ? THRUST_COIL_L : THRUST_COIL_R;
                    HandFppPose p = isLeft ? THRUST_PEAK_L : THRUST_PEAK_R;
                    if (alpha < 0.26F) yield HandFppPose.lerp(idle, c, easeOutCubic(alpha / 0.26F));
                    if (alpha < 0.58F) yield HandFppPose.lerp(c, p, easeOutExpo((alpha - 0.26F) / 0.32F));
                    if (alpha < 0.72F) yield p;
                    yield HandFppPose.lerp(p, idle, smootherstep((alpha - 0.72F) / 0.28F));
                } else {
                    if (alpha < 0.30F) yield HandFppPose.lerp(idle, RAISE_R, easeOutCubic(alpha / 0.30F));
                    if (alpha < 0.58F) yield HandFppPose.lerp(RAISE_R, H1_END_R, easeOutQuart((alpha - 0.30F) / 0.28F));
                    yield HandFppPose.lerp(H1_END_R, idle, smootherstep((alpha - 0.58F) / 0.42F));
                }
            }
            case ATTACK_5 -> {
                if (dual) {
                    HandFppPose w = isLeft ? H5_WIND_L  : H5_WIND_R;
                    HandFppPose x = isLeft ? H5_CROSS_L : H5_CROSS_R;
                    if (alpha < 0.24F) yield HandFppPose.lerp(idle, w, easeOutCubic(alpha / 0.24F));
                    if (alpha < 0.46F) yield HandFppPose.lerp(w, x, easeOutExpo((alpha - 0.24F) / 0.22F));
                    if (alpha < 0.59F) yield x; // 0.06s Starburst Cross impact hit-stop hold!
                    yield HandFppPose.lerp(x, idle, smootherstep((alpha - 0.59F) / 0.41F));
                } else {
                    if (alpha < 0.26F) yield HandFppPose.lerp(idle, THRUST_COIL_R, easeOutCubic(alpha / 0.26F));
                    if (alpha < 0.52F) yield HandFppPose.lerp(THRUST_COIL_R, THRUST_PEAK_R, easeOutExpo((alpha - 0.26F) / 0.26F));
                    if (alpha < 0.65F) yield THRUST_PEAK_R; // 0.06s Vorpal impact hold
                    yield HandFppPose.lerp(THRUST_PEAK_R, idle, smootherstep((alpha - 0.65F) / 0.35F));
                }
            }
            case DASH_THRUST -> {
                HandFppPose c = isLeft ? THRUST_COIL_L : THRUST_COIL_R;
                HandFppPose p = isLeft ? THRUST_PEAK_L : THRUST_PEAK_R;
                if (alpha < 0.22F) yield HandFppPose.lerp(idle, c, easeOutCubic(alpha / 0.22F));
                if (alpha < 0.56F) yield HandFppPose.lerp(c, p, easeOutExpo((alpha - 0.22F) / 0.34F));
                yield HandFppPose.lerp(p, idle, smootherstep((alpha - 0.56F) / 0.44F));
            }
            case AIR_SLASH -> {
                HandFppPose r = isLeft ? RAISE_L    : RAISE_R;
                HandFppPose x = isLeft ? H5_CROSS_L : (dual ? H5_CROSS_R : H1_END_R);
                if (alpha < 0.24F) yield HandFppPose.lerp(idle, r, easeOutCubic(alpha / 0.24F));
                if (alpha < 0.64F) yield HandFppPose.lerp(r, x, easeOutExpo((alpha - 0.24F) / 0.40F));
                yield HandFppPose.lerp(x, idle, smootherstep((alpha - 0.64F) / 0.36F));
            }
            case CROUCH_UPPERCUT -> {
                HandFppPose d = isLeft ? H5_CROSS_L : (dual ? H5_CROSS_R : H2_1H_DIP_R);
                HandFppPose r = isLeft ? RAISE_L    : RAISE_R;
                if (alpha < 0.24F) yield HandFppPose.lerp(idle, d, easeOutCubic(alpha / 0.24F));
                if (alpha < 0.62F) yield HandFppPose.lerp(d, r, easeOutExpo((alpha - 0.24F) / 0.38F));
                yield HandFppPose.lerp(r, idle, smootherstep((alpha - 0.62F) / 0.38F));
            }
            case WEAPON_ART_1, DOUBLE_CIRCULAR -> {
                if (alpha < 0.44F) {
                    float u = easeOutQuart(alpha / 0.44F);
                    yield isLeft
                            ? HandFppPose.lerp(H3_WIND_L, H3_END_L, u)
                            : HandFppPose.lerp(H1_WIND_R, H1_END_R, u);
                } else if (alpha < 0.84F) {
                    float u = easeOutQuart((alpha - 0.44F) / 0.40F);
                    yield isLeft
                            ? HandFppPose.lerp(H2_WIND_L, H2_END_L, u)
                            : HandFppPose.lerp(H5_WIND_R, H5_CROSS_R, u);
                } else {
                    HandFppPose x = isLeft ? H5_CROSS_L : H5_CROSS_R;
                    yield HandFppPose.lerp(x, idle, smootherstep((alpha - 0.84F) / 0.16F));
                }
            }
            case WEAPON_ART_2 -> {
                HandFppPose r = isLeft ? RAISE_L    : RAISE_R;
                HandFppPose x = isLeft ? H5_CROSS_L : (dual ? H5_CROSS_R : H1_END_R);
                if (alpha < 0.34F) yield HandFppPose.lerp(idle, r, easeOutCubic(alpha / 0.34F));
                if (alpha < 0.56F) yield HandFppPose.lerp(r, x, easeOutExpo((alpha - 0.34F) / 0.22F));
                if (alpha < 0.76F) yield x;
                yield HandFppPose.lerp(x, idle, smootherstep((alpha - 0.76F) / 0.24F));
            }
            case PARRY_DEFLECT -> {
                HandFppPose g = isLeft ? GUARD_DUAL_LEFT : (dual ? GUARD_DUAL_RIGHT : GUARD_1H_RIGHT);
                HandFppPose w = isLeft ? H5_WIND_L  : H5_WIND_R;
                HandFppPose x = isLeft ? H5_CROSS_L : (dual ? H5_CROSS_R : H1_END_R);
                if (alpha < 0.32F) yield HandFppPose.lerp(g, w, easeOutExpo(alpha / 0.32F));
                if (alpha < 0.68F) yield HandFppPose.lerp(w, x, easeOutExpo((alpha - 0.32F) / 0.36F));
                yield HandFppPose.lerp(x, idle, smootherstep((alpha - 0.68F) / 0.32F));
            }
            case SHEATHE -> {
                HandFppPose sh = isLeft ? SHEATHE_LEFT : SHEATHE_RIGHT;
                yield HandFppPose.lerp(idle, sh, smootherstep(Mth.clamp(alpha / 0.76F, 0.0F, 1.0F)));
            }
            case UNSHEATHE -> {
                HandFppPose sh = isLeft ? SHEATHE_LEFT : SHEATHE_RIGHT;
                yield HandFppPose.lerp(sh, idle, easeOutQuart(Mth.clamp((alpha - 0.20F) / 0.80F, 0.0F, 1.0F)));
            }
            case STARBURST_STREAM -> {
                if (alpha < 0.77F) {
                    float scaled = (alpha / 0.77F) * 14.0F;
                    int beat = Math.min(13, (int) scaled);
                    float e = easeOutQuart(Mth.clamp(scaled - beat, 0.0F, 1.0F));
                    yield switch (beat % 5) {
                        case 0 -> isLeft ? HandFppPose.lerp(idle, RECOIL_L, e) : HandFppPose.lerp(H1_WIND_R, H1_END_R, e);
                        case 1 -> isLeft ? HandFppPose.lerp(H2_WIND_L, H2_END_L, e) : HandFppPose.lerp(idle, RECOIL_R, e);
                        case 2 -> isLeft ? HandFppPose.lerp(H3_WIND_L, H3_END_L, e) : HandFppPose.lerp(H3_WIND_R, H3_END_R, e);
                        case 3 -> isLeft ? HandFppPose.lerp(THRUST_COIL_L, THRUST_PEAK_L, e) : HandFppPose.lerp(THRUST_COIL_R, THRUST_PEAK_R, e);
                        default -> isLeft ? HandFppPose.lerp(H5_WIND_L, H5_CROSS_L, e) : HandFppPose.lerp(H5_WIND_R, H5_CROSS_R, e);
                    };
                } else if (alpha < 0.87F) {
                    float u = easeOutCubic((alpha - 0.77F) / 0.10F);
                    yield isLeft ? HandFppPose.lerp(H5_CROSS_L, RAISE_L, u) : HandFppPose.lerp(H5_CROSS_R, RAISE_R, u);
                } else if (alpha < 0.95F) {
                    float u = easeOutExpo((alpha - 0.87F) / 0.08F);
                    yield isLeft ? HandFppPose.lerp(THRUST_COIL_L, THRUST_PEAK_L, u) : HandFppPose.lerp(THRUST_COIL_R, THRUST_PEAK_R, u);
                } else {
                    float u = smootherstep((alpha - 0.95F) / 0.05F);
                    yield isLeft ? HandFppPose.lerp(THRUST_PEAK_L, idle, u) : HandFppPose.lerp(THRUST_PEAK_R, idle, u);
                }
            }
        };
    }

    private static void renderSwordAtFppPose(AbstractClientPlayer player, ItemStack stack, boolean isLeftHand,
            HandFppPose p, PoseStack poseStack, MultiBufferSource buffer, int combinedLight) {
        // 1. Render cánh tay skin thật của người chơi (`PlayerRenderer.renderRightHand/renderLeftHand`) nắm chắc lấy chuôi kiếm!
        renderGrippingPlayerArm(poseStack, buffer, player, isLeftHand, p, combinedLight);

        // 2. Render kiếm gắn ngay trên nắm tay (chắn kiếm nằm trực tiếp phía trên cổ tay)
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
            NightSkyBladeGeoRenderer.renderThirdPersonDirect(stack,
                    isLeftHand ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                    poseStack, buffer, combinedLight, OverlayTexture.NO_OVERLAY);
        } else if (stack.is(ModItems.BLUE_ROSE_SWORD)) {
            poseStack.scale(FPP_SWORD_SCALE * BlueRoseSwordGeoRenderer.BLADE_DEPTH_X,
                    FPP_SWORD_SCALE * FPP_SWORD_LENGTH_MULT * BlueRoseSwordGeoRenderer.GEO_LENGTH_NORM,
                    FPP_SWORD_SCALE * BlueRoseSwordGeoRenderer.BLADE_WIDTH_Z);
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            BlueRoseSwordGeoRenderer.renderThirdPersonDirect(stack,
                    isLeftHand ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                    poseStack, buffer, combinedLight, OverlayTexture.NO_OVERLAY);
        } else {
            poseStack.scale(0.76F, 0.76F, 0.76F);
            Minecraft.getInstance().getItemRenderer().renderStatic(player, stack,
                    isLeftHand ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                    isLeftHand, poseStack, buffer, player.level(), combinedLight, OverlayTexture.NO_OVERLAY, player.getId());
        }
        poseStack.popPose();
    }

    /**
     * Render cánh tay skin thật của người chơi (`PlayerRenderer#renderRightHand / renderLeftHand`)
     * vươn từ góc dưới-trái / dưới-phải nắm chặt trực tiếp vào phần chuôi kiếm ngay dưới chắn kiếm (chuẩn `image_db74a3.jpg`).
     */
    public static void renderGrippingPlayerArm(PoseStack poseStack, MultiBufferSource buffer,
            AbstractClientPlayer player, boolean isLeftHand, HandFppPose p, int combinedLight) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer playerRenderer)) {
            return;
        }

        float side = isLeftHand ? -1.0F : 1.0F;
        // Đặt nắm tay ôm gọn ngay dưới vòng cổ chắn kiếm, đồng thời đưa vai ra ngoài-bên (`side * 1.06F`)
        // để cổ tay tạo góc tự nhiên (~48°) với thân chuôi -> chuôi & chuôi đáy lùi gọn dưới lòng bàn tay, 0% đâm xuyên cẳng tay!
        Quaternionf swordRot = new Quaternionf()
                .rotateY((float) Math.toRadians(p.yaw))
                .rotateX((float) Math.toRadians(p.pitch))
                .rotateZ((float) Math.toRadians(p.roll));
        Vector3f swordUp = new Vector3f(0.0F, 1.0F, 0.0F).rotate(swordRot).normalize();
        Vector3f gripCam = new Vector3f(p.tx, p.ty, p.tz)
                .fma(+0.085F, swordUp)
                .add(side * 0.015F, -0.010F, +0.010F);
        Vector3f shoulderCam = new Vector3f(side * 1.08F, -0.74F, -0.34F);

        Vector3f delta = new Vector3f(gripCam).sub(shoulderCam);
        float dist = delta.length();
        if (dist < 1e-4F) {
            return;
        }
        Vector3f yArm = new Vector3f(delta).div(dist);
        Vector3f upHint = (Math.abs(yArm.y) > 0.92F) ? new Vector3f(0.0F, 0.0F, -1.0F) : new Vector3f(0.0F, 1.0F, 0.0F);
        Vector3f xArm = new Vector3f(upHint).cross(yArm).normalize();
        Vector3f zArm = new Vector3f(xArm).cross(yArm).normalize();
        Quaternionf armQ = new Matrix3f()
                .setColumn(0, xArm)
                .setColumn(1, yArm)
                .setColumn(2, zArm)
                .getNormalizedRotation(new Quaternionf());

        boolean slim = (player.getSkin().model() == PlayerSkin.Model.SLIM);
        float fistOffX = (isLeftHand ? -1.0F : 1.0F) * (slim ? (5.5F / 16.0F) : (6.0F / 16.0F));
        float fistOffY = slim ? (-11.0F / 16.0F) : (-10.5F / 16.0F);
        float armScaleXZ = 0.42F;
        float armScaleY = Mth.clamp((dist / (10.5F / 16.0F)) * 0.96F, armScaleXZ, 0.78F);

        poseStack.pushPose();
        poseStack.translate(gripCam.x, gripCam.y, gripCam.z);
        poseStack.mulPose(armQ);
        poseStack.scale(armScaleXZ, armScaleY, armScaleXZ);
        poseStack.translate(fistOffX, fistOffY, 0.0F);
        if (isLeftHand) {
            playerRenderer.renderLeftHand(poseStack, buffer, combinedLight, player);
        } else {
            playerRenderer.renderRightHand(poseStack, buffer, combinedLight, player);
        }
        poseStack.popPose();
    }

    private static float smootherstep(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x * x * x * (x * (x * 6.0F - 15.0F) + 10.0F);
    }

    private static float easeOutCubic(float t) {
        float u = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - u * u * u;
    }

    private static float easeOutQuart(float t) {
        float u = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - u * u * u * u;
    }

    private static float easeOutExpo(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return (x >= 1.0F) ? 1.0F : (1.0F - (float) Math.pow(2.0, -10.0 * x));
    }
}
