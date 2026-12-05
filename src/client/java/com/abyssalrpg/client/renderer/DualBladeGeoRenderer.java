package com.abyssalrpg.client.renderer;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.client.anim.DualBladeAnimManager;
import com.abyssalrpg.client.anim.DualBladeAnimState;
import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.client.model.DualBladeGeoModel;
import com.abyssalrpg.combat.DualBladeMoveType;
import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.item.DualBladeItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * GeckoLib 4.8.3 GeoItemRenderer cho Dual Knife Song Sắc (`Đỏ–Đen Răng Sóng Tay Phải + Đen–Bạc Móng Vuốt Đồng Tay Trái`):
 * - `GUI`: vẽ icon 32x32 chữ X sắc nét (đủ cả 2 thanh song dao) kèm foil glint.
 * - `GROUND` / `FIXED` (ném ra đất, treo Item Frame) / `HEAD` / `NONE`: vẽ **ĐỦ CẢ 2 THANH** bắt chéo hình chữ X 3D
 *   (tách nhẹ 2 mặt theo trục X để không trùng mặt Z-fighting, 2 mép lưỡi cắt hướng ra ngoài nổi bật cả thanh Đỏ–Đen lẫn Đen–Bạc!).
 * - **Góc nhìn Thứ 3 (F5 / Multiplayer):**
 *   + Giữ góc ghi đè mặc định `Tool_L = 0°` khớp 100% Display Settings của `dual_knife.json` (Tay Trái Reverse Grip dọc ngoài cẳng tay không xuyên thịt; Tay Phải Forward Grip ôm khít lòng bàn tay).
 *   + Mọi góc xoay động (đảo Forward/Reverse 0.08s, Sprint, Combo, Guard) xoay quanh đúng tâm chuôi `(0.5, 0.5, 0.5)` nên chuôi luôn dính chặt lòng bàn tay!
 *   + Tay Trái render thanh Đen–Bạc Móng Vuốt Đồng (`dual_knife_left.geo.json`), Tay Phải render thanh Đỏ–Đen Răng Sóng (`dual_knife.geo.json`).
 * - **Góc nhìn Thứ 1 (First Person):**
 *   + Tách biệt hoàn toàn khỏi F5: cả 2 tay giữ tư thế cầm kiếm cơ bản đối xứng của Vanilla thông qua `dual_knife.json`.
 * - Lớp `DualBladeEmissiveLayer` phát sáng chọn lọc đúng mép cắt & chi tiết của từng thanh.
 */
public final class DualBladeGeoRenderer extends GeoItemRenderer<DualBladeItem> {
    private static final ResourceLocation GUI_ICON_TEXTURE = AbyssalRpgMod.id("textures/item/dual_knife.png");
    private static final RenderType GUI_ICON_TYPE = RenderType.entityTranslucent(GUI_ICON_TEXTURE);
    private static final RenderType CUTOUT_LEFT_TYPE = RenderType.entityCutoutNoCull(DualBladeGeoModel.TEXTURE_LEFT);
    private static final RenderType CUTOUT_RIGHT_TYPE = RenderType.entityCutoutNoCull(DualBladeGeoModel.TEXTURE_RIGHT);
    private static final RenderType EYES_LEFT_TYPE = RenderType.eyes(DualBladeGeoModel.GLOW_LEFT);
    private static final RenderType EYES_RIGHT_TYPE = RenderType.eyes(DualBladeGeoModel.GLOW_RIGHT);
    private static final float FP_BLADE_SCALE = 0.88F;

    private static final Quaternionf Q_FP_IDLE_L = buildFrame(+0.58F, -0.58F, -0.57F, +0.45F, +0.72F, -0.53F);
    private static final Quaternionf Q_FP_IDLE_R = buildFrame(-0.18F, +0.44F, -0.88F, -0.15F, -0.88F, -0.45F);
    // 1P Naruto / Sunraku Sprint Tuck đồng bộ Togetsu (hạ thấp, mở rộng sang 2 bên và thu nhẹ ra sau)
    private static final Quaternionf Q_FP_SPRINT_L = buildFrame(+0.48F, -0.68F, -0.55F, +0.54F, +0.66F, -0.52F);
    private static final Quaternionf Q_FP_SPRINT_R = buildFrame(+0.18F, +0.16F, -0.97F, -0.26F, -0.95F, -0.18F);
    private static final Quaternionf Q_FP_VANGUARD_SPRINT_L = Q_FP_SPRINT_L;
    private static final Quaternionf Q_FP_VANGUARD_SPRINT_R = Q_FP_SPRINT_R;
    private static final Quaternionf Q_FP_GUARD_L = buildFrame(+0.74F, +0.56F, -0.36F, +0.36F, -0.56F, -0.74F);
    private static final Quaternionf Q_FP_GUARD_R = buildFrame(-0.12F, +0.18F, -0.98F, -0.10F, -0.98F, -0.18F);
    private static final Quaternionf Q_FP_PARRY_L = buildFrame(+0.64F, +0.68F, -0.36F, +0.42F, -0.52F, -0.74F);
    private static final Quaternionf Q_FP_PARRY_R = buildFrame(-0.24F, +0.34F, -0.91F, -0.20F, -0.92F, -0.34F);

    private static final Quaternionf Q_C1_R_START = buildFrame(-0.56F, +0.76F, -0.32F, -0.70F, -0.24F, -0.67F);
    private static final Quaternionf Q_C1_R_END = buildFrame(+0.52F, -0.18F, -0.83F, -0.46F, -0.72F, -0.52F);
    private static final Quaternionf Q_LUNGE_R_START = buildFrame(+0.76F, +0.08F, -0.64F, -0.64F, -0.06F, -0.76F);
    private static final Quaternionf Q_LUNGE_R_END = buildFrame(-0.82F, -0.04F, -0.56F, -0.56F, -0.06F, +0.82F);
    private static final Quaternionf Q_C2_L_START = buildFrame(+0.78F, -0.44F, -0.44F, -0.50F, -0.72F, +0.48F);
    private static final Quaternionf Q_C2_L_END = buildFrame(+0.58F, -0.42F, -0.70F, -0.55F, -0.65F, +0.52F);
    private static final Quaternionf Q_THRUST_L = buildFrame(+0.34F, -0.48F, -0.81F, -0.62F, -0.60F, +0.50F);
    private static final Quaternionf Q_THRUST_R = buildFrame(-0.18F, +0.22F, -0.96F, -0.78F, -0.16F, -0.60F);
    private static final Quaternionf Q_SWEEP_WIDE_L = buildFrame(-0.64F, -0.48F, -0.60F, +0.45F, -0.74F, +0.50F);
    private static final Quaternionf Q_SWEEP_WIDE_R = buildFrame(+0.62F, +0.18F, -0.76F, -0.52F, -0.62F, -0.58F);
    private static final Quaternionf Q_SLAM_WIND_L = buildFrame(+0.72F, -0.46F, -0.52F, -0.54F, -0.72F, +0.44F);
    private static final Quaternionf Q_SLAM_WIND_R = buildFrame(-0.48F, +0.84F, -0.25F, -0.74F, -0.18F, -0.64F);
    private static final Quaternionf Q_SLAM_END_L = buildFrame(+0.68F, -0.44F, -0.59F, -0.46F, -0.74F, +0.49F);
    private static final Quaternionf Q_SLAM_END_R = buildFrame(-0.44F, +0.12F, -0.89F, -0.72F, -0.30F, -0.62F);
    private static final Quaternionf Q_COIL_X_L = buildFrame(+0.78F, -0.44F, -0.44F, -0.52F, -0.70F, +0.49F);
    private static final Quaternionf Q_COIL_X_R = buildFrame(-0.56F, +0.70F, -0.44F, -0.68F, -0.26F, -0.68F);
    private static final Quaternionf Q_PLUNGE_L = buildFrame(+0.68F, -0.50F, -0.54F, -0.50F, -0.68F, +0.54F);
    private static final Quaternionf Q_PLUNGE_R = buildFrame(-0.42F, +0.58F, -0.70F, -0.74F, -0.22F, -0.63F);
    private static final Quaternionf Q_EXEC_RIP_L = buildFrame(+0.72F, -0.48F, -0.50F, -0.48F, -0.74F, +0.47F);
    private static final Quaternionf Q_EXEC_RIP_R = buildFrame(+0.48F, +0.28F, -0.83F, -0.56F, -0.58F, -0.59F);

    private static final Quaternionf Q_FP_C1_R_WIND = buildFrame(+0.46F, +0.74F, -0.48F, -0.68F, -0.44F, -0.58F);
    private static final Quaternionf Q_FP_C1_R_MID = buildFrame(-0.16F, +0.10F, -0.98F, -0.78F, -0.60F, +0.06F);
    private static final Quaternionf Q_FP_C1_R_END = buildFrame(-0.76F, -0.42F, -0.50F, -0.42F, -0.48F, +0.77F);
    private static final Quaternionf Q_FP_C1_L_BRACE = buildFrame(+0.42F, -0.68F, -0.60F, +0.58F, +0.64F, -0.50F);
    private static final Quaternionf Q_FP_C2_L_WIND = buildFrame(+0.22F, -0.78F, -0.58F, +0.74F, +0.48F, -0.47F);
    private static final Quaternionf Q_FP_C2_L_MID = buildFrame(+0.62F, -0.22F, -0.75F, +0.62F, +0.72F, +0.31F);
    private static final Quaternionf Q_FP_C2_L_END = buildFrame(+0.82F, +0.36F, -0.44F, +0.14F, +0.64F, +0.75F);
    private static final Quaternionf Q_FP_C2_R_BRACE = buildFrame(+0.08F, +0.54F, -0.84F, -0.34F, -0.82F, -0.46F);
    private static final Quaternionf Q_FP_C3_L_WIND = buildFrame(-0.14F, -0.76F, -0.63F, +0.74F, +0.40F, -0.54F);
    private static final Quaternionf Q_FP_C3_L_MID = buildFrame(+0.44F, -0.44F, -0.78F, +0.74F, +0.16F, +0.65F);
    private static final Quaternionf Q_FP_C3_L_END = buildFrame(+0.78F, -0.26F, -0.57F, +0.52F, +0.26F, +0.81F);
    private static final Quaternionf Q_LUNGE_R_MID = buildFrame(+0.02F, +0.02F, -1.00F, -0.99F, -0.08F, -0.02F);
    private static final Quaternionf Q_FP_C5_L_START = buildFrame(+0.74F, -0.34F, -0.58F, +0.54F, +0.58F, -0.61F);
    private static final Quaternionf Q_FP_C5_L_MID = buildFrame(+0.28F, -0.26F, -0.92F, +0.88F, +0.34F, +0.32F);
    private static final Quaternionf Q_FP_C5_L_END = buildFrame(-0.56F, -0.24F, -0.79F, +0.74F, +0.26F, -0.62F);

    private record Keyframe(float x, float y, float z, Quaternionf rot) {}

    private static final Keyframe K_C1_R_WIND = new Keyframe(+0.62F, -0.14F, -0.68F, Q_FP_C1_R_WIND);
    private static final Keyframe K_C1_R_MID = new Keyframe(+0.08F, -0.28F, -0.88F, Q_FP_C1_R_MID);
    private static final Keyframe K_C1_R_END = new Keyframe(-0.34F, -0.48F, -0.74F, Q_FP_C1_R_END);
    private static final Keyframe K_C1_L_BRACE = new Keyframe(-0.56F, -0.46F, -0.68F, Q_FP_C1_L_BRACE);
    private static final Keyframe K_C2_L_WIND = new Keyframe(-0.58F, -0.50F, -0.66F, Q_FP_C2_L_WIND);
    private static final Keyframe K_C2_L_MID = new Keyframe(-0.10F, -0.34F, -0.88F, Q_FP_C2_L_MID);
    private static final Keyframe K_C2_L_END = new Keyframe(+0.28F, -0.18F, -0.76F, Q_FP_C2_L_END);
    private static final Keyframe K_C2_R_BRACE = new Keyframe(+0.58F, -0.36F, -0.70F, Q_FP_C2_R_BRACE);
    private static final Keyframe K_C3_R_WIND = new Keyframe(+0.62F, -0.16F, -0.68F, Q_FP_C1_R_WIND);
    private static final Keyframe K_C3_R_MID = new Keyframe(+0.06F, -0.30F, -0.88F, Q_FP_C1_R_MID);
    private static final Keyframe K_C3_R_END = new Keyframe(-0.28F, -0.48F, -0.76F, Q_FP_C1_R_END);
    private static final Keyframe K_C3_L_WIND = new Keyframe(-0.62F, -0.18F, -0.68F, Q_FP_C3_L_WIND);
    private static final Keyframe K_C3_L_MID = new Keyframe(-0.06F, -0.32F, -0.85F, Q_FP_C3_L_MID);
    private static final Keyframe K_C3_L_END = new Keyframe(+0.26F, -0.46F, -0.72F, Q_FP_C3_L_END);
    private static final Keyframe K_C4_R_START = new Keyframe(+0.58F, -0.28F, -0.70F, Q_LUNGE_R_START);
    private static final Keyframe K_C4_R_MID = new Keyframe(+0.06F, -0.30F, -0.88F, Q_LUNGE_R_MID);
    private static final Keyframe K_C4_R_END = new Keyframe(-0.28F, -0.32F, -0.76F, Q_LUNGE_R_END);
    private static final Keyframe K_C4_L_WIND = new Keyframe(-0.56F, -0.50F, -0.66F, Q_FP_C2_L_WIND);
    private static final Keyframe K_C4_L_MID = new Keyframe(-0.08F, -0.34F, -0.88F, Q_FP_C2_L_MID);
    private static final Keyframe K_C4_L_END = new Keyframe(+0.24F, -0.18F, -0.76F, Q_FP_C2_L_END);
    private static final Keyframe K_C5_R_START = new Keyframe(+0.64F, -0.28F, -0.68F, Q_LUNGE_R_START);
    private static final Keyframe K_C5_R_MID = new Keyframe(+0.04F, -0.30F, -0.90F, Q_LUNGE_R_MID);
    private static final Keyframe K_C5_R_END = new Keyframe(-0.36F, -0.32F, -0.76F, Q_LUNGE_R_END);
    private static final Keyframe K_C5_L_START = new Keyframe(-0.46F, -0.36F, -0.72F, Q_FP_C5_L_START);
    private static final Keyframe K_C5_L_MID = new Keyframe(-0.18F, -0.32F, -0.88F, Q_FP_C5_L_MID);
    private static final Keyframe K_C5_L_END = new Keyframe(-0.62F, -0.30F, -0.70F, Q_FP_C5_L_END);
    private static final Keyframe K_C6_R_WIND = new Keyframe(+0.64F, -0.10F, -0.64F, Q_FP_C1_R_WIND);
    private static final Keyframe K_C6_R_MID = new Keyframe(+0.06F, -0.28F, -0.90F, Q_FP_C1_R_MID);
    private static final Keyframe K_C6_R_END = new Keyframe(-0.34F, -0.50F, -0.76F, Q_FP_C1_R_END);
    private static final Keyframe K_C6_L_WIND = new Keyframe(-0.64F, -0.12F, -0.64F, Q_FP_C3_L_WIND);
    private static final Keyframe K_C6_L_MID = new Keyframe(-0.06F, -0.30F, -0.86F, Q_FP_C3_L_MID);
    private static final Keyframe K_C6_L_END = new Keyframe(+0.32F, -0.48F, -0.72F, Q_FP_C3_L_END);
    private static final Keyframe K_LUNGE_R_START = new Keyframe(+0.62F, -0.28F, -0.70F, Q_LUNGE_R_START);
    private static final Keyframe K_LUNGE_R_MID = new Keyframe(+0.08F, -0.31F, -0.90F, Q_LUNGE_R_MID);
    private static final Keyframe K_LUNGE_R_END = new Keyframe(-0.30F, -0.32F, -0.76F, Q_LUNGE_R_END);
    private static final Keyframe K_SPRINT_L_BRACE = new Keyframe(-0.58F, -0.44F, -0.74F, Q_FP_SPRINT_L);

    private static DualBladeGeoRenderer instance;
    private static int currentRenderEntityId = -1;

    private boolean renderingLeftHand;
    private int fpLastEntityId = -1;
    private long fpLastStartTickL = -1L;
    private long fpLastStartTickR = -1L;
    private boolean fpHasCurL = false;
    private boolean fpHasCurR = false;
    private final Vector3f fpCurPosL = new Vector3f();
    private final Vector3f fpCurPosR = new Vector3f();
    private final Quaternionf fpCurRotL = new Quaternionf();
    private final Quaternionf fpCurRotR = new Quaternionf();
    private final Vector3f fpFromPosL = new Vector3f();
    private final Vector3f fpFromPosR = new Vector3f();
    private final Quaternionf fpFromRotL = new Quaternionf();
    private final Quaternionf fpFromRotR = new Quaternionf();

    public static void setCurrentRenderEntityId(int entityId) {
        currentRenderEntityId = entityId;
    }

    public static DualBladeGeoRenderer getOrCreateInstance() {
        if (instance == null) {
            instance = new DualBladeGeoRenderer();
        }
        return instance;
    }

    public DualBladeGeoRenderer() {
        super(new DualBladeGeoModel());
        this.addRenderLayer(new DualBladeEmissiveLayer(this));
        instance = this;
    }

    public boolean isRenderingLeftHand() {
        return this.renderingLeftHand;
    }

    @Override
    public RenderType getRenderType(DualBladeItem animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        if (DualBladeGeoModel.TEXTURE_LEFT.equals(texture)) return CUTOUT_LEFT_TYPE;
        if (DualBladeGeoModel.TEXTURE_RIGHT.equals(texture)) return CUTOUT_RIGHT_TYPE;
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext transformType, PoseStack poseStack,
                             MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        if (transformType == ItemDisplayContext.GUI) {
            renderCrispGuiIcon(stack, poseStack, bufferSource);
            return;
        }

        // Tỷ lệ hiển thị Dual Knife (mặc định `knifeRenderScale = 0.92` từ WeaponsConfig)
        float knifeScale = WeaponsConfig.get().knifeRenderScale;

        // Khi ném ra đất (GROUND), treo khung tranh (FIXED), đội đầu (HEAD) hoặc hiển thị độc lập (NONE):
        // vẽ ĐỦ CẢ 2 THANH bắt chéo hình chữ X 3D thay vì chỉ hiện 1 thanh!
        if (transformType == ItemDisplayContext.GROUND
                || transformType == ItemDisplayContext.FIXED
                || transformType == ItemDisplayContext.HEAD
                || transformType == ItemDisplayContext.NONE) {
            renderDualDisplayPair(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay, knifeScale);
            return;
        }

        boolean isLeftHand = (transformType == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || transformType == ItemDisplayContext.FIRST_PERSON_LEFT_HAND);
        boolean isRightThird = (transformType == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND);
        boolean reverseLeftThird = (transformType == ItemDisplayContext.THIRD_PERSON_LEFT_HAND);
        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);

        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        if (reverseLeftThird) {
            float rev = (currentRenderEntityId != -1)
                    ? DualBladeAnimManager.getLeftReverseGripWeight(currentRenderEntityId, partialTick)
                    : 1.0F;
            float toForward = 1.0F - rev;
            if (toForward > 0.001F) {
                poseStack.mulPose(Axis.ZP.rotationDegrees(-10.0F * toForward));
                poseStack.mulPose(Axis.XP.rotationDegrees(-170.0F * toForward));
            }
            if (currentRenderEntityId != -1) {
                FullBodyPose pose = DualBladeAnimManager.getLastComputedPose(currentRenderEntityId);
                if (pose != null) {
                    if (Math.abs(pose.leftBladePitchDeg) > 0.05F) {
                        poseStack.mulPose(Axis.XP.rotationDegrees(pose.leftBladePitchDeg));
                    }
                    if (Math.abs(pose.leftBladeRollDeg) > 0.05F) {
                        poseStack.mulPose(Axis.ZP.rotationDegrees(pose.leftBladeRollDeg));
                    }
                    if (Math.abs(pose.leftBladeYawDeg) > 0.05F) {
                        poseStack.mulPose(Axis.YP.rotationDegrees(pose.leftBladeYawDeg));
                    }
                }
            }
        } else if (isRightThird) {
            // Hybrid Grip: Tay phải cầm thuận (Forward Grip: rightRev = 0.0) khớp chặt lòng bàn tay!
            float rightRev = (currentRenderEntityId != -1)
                    ? DualBladeAnimManager.getRightReverseGripWeight(currentRenderEntityId, partialTick)
                    : 0.0F;
            if (rightRev > 0.001F) {
                poseStack.translate((0.8F / 16.0F / 0.95F) * rightRev, (-0.3F / 16.0F / 0.95F) * rightRev, 0.0F);
                poseStack.mulPose(Axis.XP.rotationDegrees(170.0F * rightRev));
                poseStack.mulPose(Axis.ZP.rotationDegrees(-10.0F * rightRev));
            }
            if (currentRenderEntityId != -1) {
                FullBodyPose pose = DualBladeAnimManager.getLastComputedPose(currentRenderEntityId);
                if (pose != null) {
                    if (Math.abs(pose.rightBladePitchDeg) > 0.05F) {
                        poseStack.mulPose(Axis.XP.rotationDegrees(pose.rightBladePitchDeg));
                    }
                    if (Math.abs(pose.rightBladeRollDeg) > 0.05F) {
                        poseStack.mulPose(Axis.ZP.rotationDegrees(pose.rightBladeRollDeg));
                    }
                    if (Math.abs(pose.rightBladeYawDeg) > 0.05F) {
                        poseStack.mulPose(Axis.YP.rotationDegrees(pose.rightBladeYawDeg));
                    }
                }
            }
        }
        poseStack.scale(knifeScale, knifeScale, knifeScale);
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        renderSingleBlade(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay, isLeftHand);
        poseStack.popPose();
    }

    /**
     * Render Góc Nhìn Thứ Nhất **Hybrid Grip** (Tay Phải Cầm Thuận Dao Đỏ – Tay Trái Cầm Ngược Dao Xanh),
     * đồng bộ cẳng tay skin thật trong cùng {@code PoseStack} cha và giữ nguyên Deflect Stance / Sprint bobbing.
     */
    public void renderFirstPersonHand(AbstractClientPlayer player, ItemStack stack, boolean isLeftHand,
                                      float partialTick, float equipProgress, PoseStack poseStack,
                                      MultiBufferSource bufferSource, int packedLight) {
        int entityId = player.getId();
        float comboAlpha = DualBladeAnimManager.getAttackProgress(entityId, partialTick);
        DualBladeMoveType move = DualBladeAnimManager.getMoveType(entityId);
        float guardProgress = DualBladeAnimManager.getFirstPersonGuardProgress(entityId, partialTick);
        float sprint = DualBladeAnimManager.getSprintBlend(entityId, partialTick);
        float recoil = DualBladeAnimManager.getGuardRecoil(entityId, partialTick);

        if (entityId != this.fpLastEntityId) {
            this.fpLastEntityId = entityId;
            this.fpHasCurL = false;
            this.fpHasCurR = false;
            this.fpLastStartTickL = -1L;
            this.fpLastStartTickR = -1L;
        }

        // 1. Nền Hybrid Grip Idle đồng bộ góc nhìn thứ 3: trái cầm ngược lộ vuốt đồng, phải cầm thuận hướng mũi tới trước
        float bx = isLeftHand ? -0.52F : +0.52F;
        float by = isLeftHand ? -0.34F : -0.44F;
        float bz = isLeftHand ? -0.76F : -0.78F;
        Quaternionf baseQ = new Quaternionf(isLeftHand ? Q_FP_IDLE_L : Q_FP_IDLE_R);

        // Nhịp thở nhẹ tự nhiên khi đứng yên (không chạy/đỡ/tấn công)
        if (sprint < 0.05F && guardProgress < 0.05F && comboAlpha <= 0.001F) {
            float breathPhase = (player.tickCount + partialTick) * 0.09F + (isLeftHand ? 0.55F : 0.0F);
            by += Mth.sin(breathPhase) * 0.006F;
        }

        // 2. First-Person Sprint (Naruto / Sunraku Sprint Tuck đồng bộ Togetsu)
        float sprintProgress = sprint * (1.0F - guardProgress);
        if (sprintProgress > 0.001F) {
            float walkPhase = player.walkAnimation.position(partialTick);
            float sideSign = isLeftHand ? -1.0F : 1.0F;
            float runBobY = Math.abs(Mth.cos(walkPhase * 0.6662F)) * 0.022F * sprintProgress;
            float runSwayX = Mth.sin(walkPhase * 0.6662F) * 0.014F * sprintProgress;
            float runStepZ = Mth.sin(walkPhase * 0.6662F) * sideSign * 0.018F * sprintProgress;

            bx = Mth.lerp(sprintProgress, bx, isLeftHand ? -0.59F : +0.59F) + runSwayX;
            by = Mth.lerp(sprintProgress, by, isLeftHand ? -0.43F : -0.53F) - runBobY;
            bz = Mth.lerp(sprintProgress, bz, isLeftHand ? -0.70F : -0.72F) + runStepZ;
            slerpShortest(baseQ, isLeftHand ? Q_FP_VANGUARD_SPRINT_L : Q_FP_VANGUARD_SPRINT_R, sprintProgress, baseQ);
        }

        // 3. FP Guard — Deflect Stance khớp 1:1 góc nhìn thứ 3 (trái giơ chéo `/` chắn ngực, phải thủ thấp bên hông)
        if (guardProgress > 0.001F && comboAlpha <= 0.001F) {
            float kick = recoil > 0.01F ? Mth.sin(recoil * Mth.PI) : 0.0F;
            if (isLeftHand) {
                bx = Mth.lerp(guardProgress, bx, -0.46F);
                by = Mth.lerp(guardProgress, by, -0.38F - kick * 0.025F);
                bz = Mth.lerp(guardProgress, bz, -0.76F + kick * 0.055F);
                slerpShortest(baseQ, Q_FP_GUARD_L, guardProgress, baseQ);
            } else {
                bx = Mth.lerp(guardProgress, bx, +0.58F);
                by = Mth.lerp(guardProgress, by, -0.52F);
                bz = Mth.lerp(guardProgress, bz, -0.74F + kick * 0.02F);
                slerpShortest(baseQ, Q_FP_GUARD_R, guardProgress, baseQ);
            }
        }

        float gx = bx;
        float gy = by;
        float gz = bz;
        Quaternionf finalQ = new Quaternionf(baseQ);

        Vector3f curPosStore = isLeftHand ? this.fpCurPosL : this.fpCurPosR;
        Quaternionf curRotStore = isLeftHand ? this.fpCurRotL : this.fpCurRotR;
        Vector3f fromPos = isLeftHand ? this.fpFromPosL : this.fpFromPosR;
        Quaternionf fromQ = isLeftHand ? this.fpFromRotL : this.fpFromRotR;
        boolean hasCur = isLeftHand ? this.fpHasCurL : this.fpHasCurR;

        // 4. Nối đà mượt (0 teleport khi bấm chém liên hoàn) + đường cong 4 pha tự nhiên
        if (comboAlpha > 0.001F) {
            long atkStart = DualBladeAnimManager.getAttackStartTick(entityId);
            long prevStart = isLeftHand ? this.fpLastStartTickL : this.fpLastStartTickR;
            if (atkStart != prevStart) {
                if (hasCur) {
                    fromPos.set(curPosStore);
                    fromQ.set(curRotStore);
                } else {
                    fromPos.set(bx, by, bz);
                    fromQ.set(baseQ);
                }
                if (isLeftHand) {
                    this.fpLastStartTickL = atkStart;
                } else {
                    this.fpLastStartTickR = atkStart;
                }
            }

            float enter = DualBladeAnimState.easeOutCubic(Mth.clamp(comboAlpha / 0.12F, 0.0F, 1.0F));
            float ret = (comboAlpha > 0.78F)
                    ? (1.0F - DualBladeAnimState.easeInOutCubic((comboAlpha - 0.78F) / 0.22F))
                    : 1.0F;
            float tx = bx;
            float ty = by;
            float tz = bz;
            float blend = enter * ret;
            Quaternionf actQ = new Quaternionf(baseQ);
            Vector3f tmpPos = new Vector3f();
            boolean usedDirectCurve = false;

            switch (move) {
                case COMBO_1 -> {
                    if (!isLeftHand) {
                        evalFourPhaseSlash(comboAlpha, 0.08F, 0.20F, 0.42F, 0.68F,
                                fromPos, fromQ, K_C1_R_WIND, K_C1_R_MID, K_C1_R_END,
                                -0.04F, -0.03F, +0.01F, bx, by, bz, baseQ, tmpPos, finalQ);
                    } else {
                        evalBracePose(comboAlpha, 0.66F, fromPos, fromQ, K_C1_L_BRACE,
                                bx, by, bz, baseQ, tmpPos, finalQ);
                    }
                    gx = tmpPos.x;
                    gy = tmpPos.y;
                    gz = tmpPos.z;
                    usedDirectCurve = true;
                }
                case COMBO_2 -> {
                    if (isLeftHand) {
                        evalFourPhaseSlash(comboAlpha, 0.08F, 0.20F, 0.42F, 0.68F,
                                fromPos, fromQ, K_C2_L_WIND, K_C2_L_MID, K_C2_L_END,
                                +0.04F, +0.02F, +0.01F, bx, by, bz, baseQ, tmpPos, finalQ);
                    } else {
                        evalBracePose(comboAlpha, 0.66F, fromPos, fromQ, K_C2_R_BRACE,
                                bx, by, bz, baseQ, tmpPos, finalQ);
                    }
                    gx = tmpPos.x;
                    gy = tmpPos.y;
                    gz = tmpPos.z;
                    usedDirectCurve = true;
                }
                case COMBO_3 -> {
                    if (!isLeftHand) {
                        evalFourPhaseSlash(comboAlpha, 0.08F, 0.22F, 0.44F, 0.68F,
                                fromPos, fromQ, K_C3_R_WIND, K_C3_R_MID, K_C3_R_END,
                                -0.03F, -0.02F, +0.01F, bx, by, bz, baseQ, tmpPos, finalQ);
                    } else {
                        evalFourPhaseSlash(comboAlpha, 0.08F, 0.22F, 0.44F, 0.68F,
                                fromPos, fromQ, K_C3_L_WIND, K_C3_L_MID, K_C3_L_END,
                                +0.03F, -0.02F, +0.01F, bx, by, bz, baseQ, tmpPos, finalQ);
                    }
                    gx = tmpPos.x;
                    gy = tmpPos.y;
                    gz = tmpPos.z;
                    usedDirectCurve = true;
                }
                case COMBO_4 -> {
                    evalCombo4Flurry(comboAlpha, isLeftHand, fromPos, fromQ,
                            bx, by, bz, baseQ, tmpPos, finalQ);
                    gx = tmpPos.x;
                    gy = tmpPos.y;
                    gz = tmpPos.z;
                    usedDirectCurve = true;
                }
                case COMBO_5 -> {
                    if (!isLeftHand) {
                        evalFourPhaseSlash(comboAlpha, 0.08F, 0.26F, 0.52F, 0.72F,
                                fromPos, fromQ, K_C5_R_START, K_C5_R_MID, K_C5_R_END,
                                -0.04F, -0.01F, +0.01F, bx, by, bz, baseQ, tmpPos, finalQ);
                    } else {
                        evalFourPhaseSlash(comboAlpha, 0.08F, 0.30F, 0.56F, 0.74F,
                                fromPos, fromQ, K_C5_L_START, K_C5_L_MID, K_C5_L_END,
                                -0.03F, +0.01F, +0.01F, bx, by, bz, baseQ, tmpPos, finalQ);
                    }
                    gx = tmpPos.x;
                    gy = tmpPos.y;
                    gz = tmpPos.z;
                    usedDirectCurve = true;
                }
                case COMBO_6 -> {
                    if (!isLeftHand) {
                        evalFourPhaseSlash(comboAlpha, 0.12F, 0.26F, 0.46F, 0.74F,
                                fromPos, fromQ, K_C6_R_WIND, K_C6_R_MID, K_C6_R_END,
                                -0.04F, -0.02F, +0.01F, bx, by, bz, baseQ, tmpPos, finalQ);
                    } else {
                        evalFourPhaseSlash(comboAlpha, 0.12F, 0.26F, 0.46F, 0.74F,
                                fromPos, fromQ, K_C6_L_WIND, K_C6_L_MID, K_C6_L_END,
                                +0.04F, -0.02F, +0.01F, bx, by, bz, baseQ, tmpPos, finalQ);
                    }
                    gx = tmpPos.x;
                    gy = tmpPos.y;
                    gz = tmpPos.z;
                    usedDirectCurve = true;
                }
                case GUILLOTINE_DROP -> {
                    float side = isLeftHand ? -1.0F : 1.0F;
                    if (DualBladeAnimManager.isPlunging(entityId)) {
                        float t = DualBladeAnimState.easeOutCubic(
                                Mth.clamp(DualBladeAnimManager.getPlungeAge(entityId, partialTick) / 2.0F, 0.0F, 1.0F));
                        tx = side * Mth.lerp(t, 0.44F, 0.32F);
                        ty = Mth.lerp(t, -0.24F, -0.34F);
                        tz = Mth.lerp(t, -0.74F, -0.78F);
                        slerpShortest(isLeftHand ? Q_COIL_X_L : Q_COIL_X_R,
                                isLeftHand ? Q_PLUNGE_L : Q_PLUNGE_R, t, actQ);
                        blend = 1.0F;
                    } else {
                        float rip = DualBladeAnimState.easeOutExpo(Mth.clamp(comboAlpha / 0.52F, 0.0F, 1.0F));
                        tx = side * Mth.lerp(rip, 0.32F, 0.44F);
                        ty = Mth.lerp(rip, -0.34F, -0.40F);
                        tz = -0.76F;
                        slerpShortest(isLeftHand ? Q_PLUNGE_L : Q_PLUNGE_R,
                                isLeftHand ? Q_EXEC_RIP_L : Q_EXEC_RIP_R, rip, actQ);
                    }
                }
                case LOW_SLIP_LUNGE -> {
                    // Đồng bộ 1:1 với DUAL_SPRINT_THRUST của Togetsu ở 1P: 2 dao chém chéo lệch pha mượt mà (Phải trước -> Trái nối ngay sau)
                    if (!isLeftHand) {
                        evalFourPhaseSlash(comboAlpha, 0.10F, 0.24F, 0.44F, 0.70F,
                                fromPos, fromQ, K_C1_R_WIND, K_C1_R_MID, K_C1_R_END,
                                -0.04F, -0.02F, +0.01F, bx, by, bz, baseQ, tmpPos, finalQ);
                    } else {
                        evalFourPhaseSlash(comboAlpha, 0.22F, 0.36F, 0.56F, 0.78F,
                                fromPos, fromQ, K_C3_L_WIND, K_C3_L_MID, K_C3_L_END,
                                +0.04F, -0.02F, +0.01F, bx, by, bz, baseQ, tmpPos, finalQ);
                    }
                    gx = tmpPos.x;
                    gy = tmpPos.y;
                    gz = tmpPos.z;
                    usedDirectCurve = true;
                }
                case TWIN_SPIRAL_PIERCE -> {
                    float pierce = DualBladeAnimState.easeOutExpo(Mth.clamp(comboAlpha / 0.58F, 0.0F, 1.0F));
                    float side = isLeftHand ? -1.0F : 1.0F;
                    tx = side * Mth.lerp(pierce, 0.46F, 0.22F);
                    ty = -0.28F;
                    tz = Mth.lerp(pierce, -0.70F, -0.84F);
                    actQ.set(isLeftHand ? Q_THRUST_L : Q_THRUST_R);
                    actQ.rotateLocalY(side * comboAlpha * Mth.TWO_PI * 1.6F);
                }
                case REVERSE_SWEEPING_RETREAT -> {
                    float cut = DualBladeAnimState.easeOutExpo(Mth.clamp(comboAlpha / 0.55F, 0.0F, 1.0F));
                    float side = isLeftHand ? -1.0F : 1.0F;
                    tx = side * Mth.lerp(cut, 0.46F, 0.18F);
                    ty = -0.38F;
                    tz = Mth.lerp(cut, -0.74F, -0.82F);
                    slerpShortest(isLeftHand ? Q_C2_L_START : Q_C1_R_START,
                            isLeftHand ? Q_SWEEP_WIDE_L : Q_SWEEP_WIDE_R, cut, actQ);
                }
                case SPINNING_SLASH_DASH -> {
                    float side = isLeftHand ? -1.0F : 1.0F;
                    float whirl = comboAlpha * Mth.TWO_PI * 3.0F;
                    tx = side * (0.42F + 0.06F * Mth.cos(whirl));
                    ty = -0.34F + 0.04F * Mth.sin(whirl);
                    tz = -0.74F;
                    actQ.set(isLeftHand ? Q_SWEEP_WIDE_L : Q_SWEEP_WIDE_R);
                    actQ.rotateLocalY(side * whirl * 0.45F);
                    blend = 1.0F;
                }
                case SPINNING_SLASH_FINISHER -> {
                    float cleave = DualBladeAnimState.easeOutExpo(Mth.clamp(comboAlpha / 0.42F, 0.0F, 1.0F));
                    float side = isLeftHand ? -1.0F : 1.0F;
                    tx = side * Mth.lerp(cleave, 0.18F, 0.58F);
                    ty = Mth.lerp(cleave, -0.22F, -0.36F);
                    tz = Mth.lerp(cleave, -0.72F, -0.78F);
                    slerpShortest(isLeftHand ? Q_COIL_X_L : Q_COIL_X_R,
                            isLeftHand ? Q_EXEC_RIP_L : Q_EXEC_RIP_R, cleave, actQ);
                }
                case DAGGER_DEFLECT_PARRY -> {
                    float snap = DualBladeAnimState.easeOutExpo(Mth.clamp(comboAlpha / 0.42F, 0.0F, 1.0F));
                    float env = comboAlpha > 0.72F
                            ? (1.0F - DualBladeAnimState.easeInOutCubic((comboAlpha - 0.72F) / 0.28F))
                            : 1.0F;
                    if (isLeftHand) {
                        tx = Mth.lerp(snap, -0.46F, -0.56F);
                        ty = Mth.lerp(snap, -0.38F, -0.30F);
                        tz = -0.76F;
                        slerpShortest(Q_FP_GUARD_L, Q_FP_PARRY_L, snap, actQ);
                    } else {
                        tx = Mth.lerp(snap, +0.58F, +0.50F);
                        ty = Mth.lerp(snap, -0.52F, -0.40F);
                        tz = -0.74F;
                        slerpShortest(Q_FP_GUARD_R, Q_FP_PARRY_R, snap, actQ);
                    }
                    blend = env;
                }
                case PARRY_LETHAL_COUNTER -> {
                    float thrust = DualBladeAnimState.easeOutExpo(Mth.clamp(comboAlpha / 0.52F, 0.0F, 1.0F));
                    float side = isLeftHand ? -1.0F : 1.0F;
                    tx = side * Mth.lerp(thrust, 0.46F, 0.22F);
                    ty = Mth.lerp(thrust, -0.32F, -0.28F);
                    tz = Mth.lerp(thrust, -0.68F, -0.82F);
                    actQ.set(isLeftHand ? Q_THRUST_L : Q_THRUST_R);
                }
                default -> {}
            }

            if (!usedDirectCurve) {
                if (blend >= 0.999F) {
                    gx = tx;
                    gy = ty;
                    gz = tz;
                    finalQ.set(actQ);
                } else if (comboAlpha < 0.72F) {
                    gx = Mth.lerp(blend, fromPos.x, tx);
                    gy = Mth.lerp(blend, fromPos.y, ty);
                    gz = Mth.lerp(blend, fromPos.z, tz);
                    slerpShortest(fromQ, actQ, blend, finalQ);
                } else {
                    gx = Mth.lerp(blend, bx, tx);
                    gy = Mth.lerp(blend, by, ty);
                    gz = Mth.lerp(blend, bz, tz);
                    slerpShortest(baseQ, actQ, blend, finalQ);
                }
            }
        } else {
            if (isLeftHand) {
                this.fpLastStartTickL = -1L;
            } else {
                this.fpLastStartTickR = -1L;
            }
            if (guardProgress <= 0.02F) {
                gy -= equipProgress * 0.42F;
            }
        }

        curPosStore.set(gx, gy, gz);
        curRotStore.set(finalQ);
        if (isLeftHand) {
            this.fpHasCurL = true;
        } else {
            this.fpHasCurR = true;
        }

        // 5. Cùng 1 PoseStack cha cho cả Dao + Cẳng tay skin chuẩn Katana!
        poseStack.pushPose();
        poseStack.pushPose();
        poseStack.translate(gx, gy, gz);
        poseStack.mulPose(finalQ);
        poseStack.scale(FP_BLADE_SCALE, FP_BLADE_SCALE, FP_BLADE_SCALE);
        poseStack.translate(-0.5F, -0.51F, -0.5F);
        ItemDisplayContext ctx = isLeftHand
                ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        renderSingleBlade(stack, ctx, poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY, isLeftHand);
        poseStack.popPose();

        if (!player.isInvisible()) {
            renderReverseGripPlayerArm(poseStack, bufferSource, player, isLeftHand, gx, gy, gz, packedLight);
        }
        poseStack.popPose();
    }

    private static void renderReverseGripPlayerArm(PoseStack poseStack, MultiBufferSource bufferSource,
                                                   AbstractClientPlayer player, boolean isLeftHand,
                                                   float gx, float gy, float gz, int packedLight) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer playerRenderer)) {
            return;
        }

        float side = isLeftHand ? -1.0F : 1.0F;
        Vector3f gripCam = new Vector3f(gx, gy, gz);
        float shX = side * 0.60F + (gx - side * 0.52F) * 0.14F;
        float shY = -0.78F + (gy + 0.40F) * 0.10F;
        Vector3f shoulderCam = new Vector3f(shX, shY, +0.06F);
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
        float fistOffX = side * (slim ? (5.5F / 16.0F) : (6.0F / 16.0F));
        float fistOffY = slim ? (-11.0F / 16.0F) : (-10.5F / 16.0F);
        float armScaleXZ = 0.72F;
        float armScaleY = Mth.clamp((dist / (10.5F / 16.0F)) * 0.96F, armScaleXZ, 1.38F);

        poseStack.pushPose();
        poseStack.translate(gx, gy, gz);
        poseStack.mulPose(armQ);
        poseStack.scale(armScaleXZ, armScaleY, armScaleXZ);
        poseStack.translate(fistOffX, fistOffY, 0.0F);
        if (isLeftHand) {
            playerRenderer.renderLeftHand(poseStack, bufferSource, packedLight, player);
        } else {
            playerRenderer.renderRightHand(poseStack, bufferSource, packedLight, player);
        }
        poseStack.popPose();
    }

    private static void lerpKeyframes(Keyframe a, Keyframe b, float u, Vector3f outPos, Quaternionf outQ) {
        outPos.set(Mth.lerp(u, a.x, b.x), Mth.lerp(u, a.y, b.y), Mth.lerp(u, a.z, b.z));
        slerpShortest(a.rot, b.rot, u, outQ);
    }

    private static void lerpFromPos(Vector3f fromPos, Quaternionf fromQ, Keyframe b, float u,
                                    Vector3f outPos, Quaternionf outQ) {
        outPos.set(Mth.lerp(u, fromPos.x, b.x), Mth.lerp(u, fromPos.y, b.y), Mth.lerp(u, fromPos.z, b.z));
        slerpShortest(fromQ, b.rot, u, outQ);
    }

    private static void lerpToBase(Keyframe a, float bx, float by, float bz, Quaternionf baseQ, float u,
                                   Vector3f outPos, Quaternionf outQ) {
        outPos.set(Mth.lerp(u, a.x, bx), Mth.lerp(u, a.y, by), Mth.lerp(u, a.z, bz));
        slerpShortest(a.rot, baseQ, u, outQ);
    }

    /** Đánh giá đường chém cong 4 pha: lấy đà -> bùng tốc qua tâm -> hãm mượt + trôi quán tính -> thu về thế thủ/chạy. */
    private static void evalFourPhaseSlash(float a, float tWind, float tMid, float tEnd, float tHold,
                                           Vector3f fromPos, Quaternionf fromQ,
                                           Keyframe wind, Keyframe mid, Keyframe end,
                                           float driftDx, float driftDy, float driftDz,
                                           float bx, float by, float bz, Quaternionf baseQ,
                                           Vector3f outPos, Quaternionf outQ) {
        float ex = end.x + driftDx;
        float ey = end.y + driftDy;
        float ez = end.z + driftDz;
        if (a < tWind) {
            lerpFromPos(fromPos, fromQ, wind, DualBladeAnimState.easeOutCubic(a / tWind), outPos, outQ);
        } else if (a < tMid) {
            float t = Mth.clamp((a - tWind) / (tMid - tWind), 0.0F, 1.0F);
            float snap = Mth.lerp(0.35F, t, DualBladeAnimState.easeOutCubic(t));
            lerpKeyframes(wind, mid, snap, outPos, outQ);
        } else if (a < tEnd) {
            float u = DualBladeAnimState.easeOutCubic((a - tMid) / (tEnd - tMid));
            lerpKeyframes(mid, end, u, outPos, outQ);
        } else if (a < tHold) {
            float u = DualBladeAnimState.easeOutCubic((a - tEnd) / (tHold - tEnd));
            outPos.set(Mth.lerp(u, end.x, ex), Mth.lerp(u, end.y, ey), Mth.lerp(u, end.z, ez));
            outQ.set(end.rot);
        } else {
            float u = DualBladeAnimState.easeInOutCubic((a - tHold) / (1.0F - tHold));
            outPos.set(Mth.lerp(u, ex, bx), Mth.lerp(u, ey, by), Mth.lerp(u, ez, bz));
            slerpShortest(end.rot, baseQ, u, outQ);
        }
    }

    private static void evalBracePose(float a, float tHold, Vector3f fromPos, Quaternionf fromQ, Keyframe brace,
                                      float bx, float by, float bz, Quaternionf baseQ,
                                      Vector3f outPos, Quaternionf outQ) {
        if (a < 0.12F) {
            lerpFromPos(fromPos, fromQ, brace, DualBladeAnimState.easeOutCubic(a / 0.12F), outPos, outQ);
        } else if (a < tHold) {
            outPos.set(brace.x, brace.y, brace.z);
            outQ.set(brace.rot);
        } else {
            float u = DualBladeAnimState.easeInOutCubic((a - tHold) / (1.0F - tHold));
            lerpToBase(brace, bx, by, bz, baseQ, u, outPos, outQ);
        }
    }

    /** Tam Liên Kích (COMBO_4): 3 nhịp chém phân tách rõ Phải chéo (0t) -> Trái móc ngược (2t) -> Phải cắt ngang (4t). */
    private static void evalCombo4Flurry(float a, boolean isLeftHand, Vector3f fromPos, Quaternionf fromQ,
                                         float bx, float by, float bz, Quaternionf baseQ,
                                         Vector3f outPos, Quaternionf outQ) {
        if (!isLeftHand) {
            if (a < 0.05F) {
                lerpFromPos(fromPos, fromQ, K_C1_R_WIND, DualBladeAnimState.easeOutCubic(a / 0.05F), outPos, outQ);
            } else if (a < 0.14F) {
                float t = Mth.clamp((a - 0.05F) / 0.09F, 0.0F, 1.0F);
                lerpKeyframes(K_C1_R_WIND, K_C1_R_MID, DualBladeAnimState.easeOutCubic(t), outPos, outQ);
            } else if (a < 0.26F) {
                lerpKeyframes(K_C1_R_MID, K_C1_R_END, DualBladeAnimState.easeOutCubic((a - 0.14F) / 0.12F), outPos, outQ);
            } else if (a < 0.40F) {
                lerpKeyframes(K_C1_R_END, K_C4_R_START, DualBladeAnimState.easeInOutCubic((a - 0.26F) / 0.14F), outPos, outQ);
            } else if (a < 0.52F) {
                float t = Mth.clamp((a - 0.40F) / 0.12F, 0.0F, 1.0F);
                lerpKeyframes(K_C4_R_START, K_C4_R_MID, DualBladeAnimState.easeOutCubic(t), outPos, outQ);
            } else if (a < 0.74F) {
                lerpKeyframes(K_C4_R_MID, K_C4_R_END, DualBladeAnimState.easeOutCubic((a - 0.52F) / 0.22F), outPos, outQ);
            } else {
                lerpToBase(K_C4_R_END, bx, by, bz, baseQ, DualBladeAnimState.easeInOutCubic((a - 0.74F) / 0.26F), outPos, outQ);
            }
        } else {
            if (a < 0.16F) {
                lerpFromPos(fromPos, fromQ, K_C4_L_WIND, DualBladeAnimState.easeOutCubic(a / 0.16F), outPos, outQ);
            } else if (a < 0.28F) {
                float t = Mth.clamp((a - 0.16F) / 0.12F, 0.0F, 1.0F);
                lerpKeyframes(K_C4_L_WIND, K_C4_L_MID, DualBladeAnimState.easeOutCubic(t), outPos, outQ);
            } else if (a < 0.48F) {
                lerpKeyframes(K_C4_L_MID, K_C4_L_END, DualBladeAnimState.easeOutCubic((a - 0.28F) / 0.20F), outPos, outQ);
            } else if (a < 0.74F) {
                lerpKeyframes(K_C4_L_END, K_C1_L_BRACE, DualBladeAnimState.easeInOutCubic((a - 0.48F) / 0.26F), outPos, outQ);
            } else {
                lerpToBase(K_C1_L_BRACE, bx, by, bz, baseQ, DualBladeAnimState.easeInOutCubic((a - 0.74F) / 0.26F), outPos, outQ);
            }
        }
    }

    private static Quaternionf buildFrame(float bx, float by, float bz, float ex, float ey, float ez) {
        Vector3f yW = new Vector3f(bx, by, bz).normalize();
        Vector3f edge = new Vector3f(ex, ey, ez);
        edge.fma(-edge.dot(yW), yW).normalize();
        Vector3f zW = new Vector3f(edge).negate();
        Vector3f xW = new Vector3f(yW).cross(zW).normalize();
        zW.set(xW).cross(yW).normalize();
        return new Matrix3f()
                .setColumn(0, xW)
                .setColumn(1, yW)
                .setColumn(2, zW)
                .getNormalizedRotation(new Quaternionf());
    }

    private static void slerpShortest(Quaternionf a, Quaternionf b, float t, Quaternionf out) {
        float clamped = Mth.clamp(t, 0.0F, 1.0F);
        float dot = a.x * b.x + a.y * b.y + a.z * b.z + a.w * b.w;
        if (dot < 0.0F) {
            out.set(-b.x, -b.y, -b.z, -b.w);
            a.slerp(out, clamped, out);
        } else {
            a.slerp(b, clamped, out);
        }
    }

    private void renderDualDisplayPair(ItemStack stack, ItemDisplayContext transformType, PoseStack poseStack,
                                       MultiBufferSource bufferSource, int packedLight, int packedOverlay,
                                       float knifeScale) {
        // Thanh 1: Dao Đỏ–Đen Răng Sóng (nghiêng sang trái -Z, cạnh cắt đỏ hướng ra ngoài, dịch nhẹ +X tránh Z-fighting)
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.scale(knifeScale, knifeScale, knifeScale);
        poseStack.translate(0.055F, 0.26F, 0.0F);
        poseStack.mulPose(Axis.XP.rotationDegrees(-36.0F));
        poseStack.translate(0.0F, -0.26F, 0.0F);
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        renderSingleBlade(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay, false);
        poseStack.popPose();

        // Thanh 2: Dao Đen–Bạc Móng Vuốt Đồng & Vòng Đen (xoay đối xứng sang phải +Z, cạnh bạc & móng đồng hướng ra ngoài, dịch nhẹ -X)
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.scale(knifeScale, knifeScale, knifeScale);
        poseStack.translate(-0.055F, 0.26F, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(-36.0F));
        poseStack.translate(0.0F, -0.26F, 0.0F);
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        renderSingleBlade(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay, true);
        poseStack.popPose();
    }

    private void renderSingleBlade(ItemStack stack, ItemDisplayContext transformType, PoseStack poseStack,
                                   MultiBufferSource bufferSource, int packedLight, int packedOverlay,
                                   boolean leftHandModel) {
        boolean prevLeft = this.renderingLeftHand;
        this.renderingLeftHand = leftHandModel;
        try {
            super.renderByItem(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay);
        } finally {
            this.renderingLeftHand = prevLeft;
        }
    }

    private static void renderCrispGuiIcon(ItemStack stack, PoseStack poseStack, MultiBufferSource bufferSource) {
        poseStack.pushPose();
        VertexConsumer vc = ItemRenderer.getFoilBufferDirect(bufferSource, GUI_ICON_TYPE, true, stack.hasFoil());
        PoseStack.Pose pose = poseStack.last();
        float z = 0.5F;

        vc.addVertex(pose, 0.0F, 0.0F, z)
                .setColor(255, 255, 255, 255).setUv(0.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0.0F, 0.0F, 1.0F);
        vc.addVertex(pose, 1.0F, 0.0F, z)
                .setColor(255, 255, 255, 255).setUv(1.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0.0F, 0.0F, 1.0F);
        vc.addVertex(pose, 1.0F, 1.0F, z)
                .setColor(255, 255, 255, 255).setUv(1.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0.0F, 0.0F, 1.0F);
        vc.addVertex(pose, 0.0F, 1.0F, z)
                .setColor(255, 255, 255, 255).setUv(0.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0.0F, 0.0F, 1.0F);

        poseStack.popPose();
    }

    /** Lớp phát sáng chọn lọc: CHỈ mép cắt & mạch sáng của từng thanh (Xanh Kim Cương tay trái / Đỏ Huyết tay phải) phát sáng! */
    private static final class DualBladeEmissiveLayer extends GeoRenderLayer<DualBladeItem> {
        DualBladeEmissiveLayer(DualBladeGeoRenderer renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, DualBladeItem animatable, BakedGeoModel bakedModel,
                           @Nullable RenderType renderType, MultiBufferSource bufferSource, @Nullable VertexConsumer buffer,
                           float partialTick, int packedLight, int packedOverlay) {
            boolean isLeft = getRenderer() instanceof DualBladeGeoRenderer dual && dual.isRenderingLeftHand();
            RenderType glowType = isLeft ? EYES_LEFT_TYPE : EYES_RIGHT_TYPE;
            Minecraft mc = Minecraft.getInstance();
            float timeSec = (mc.level != null ? ((mc.level.getGameTime() % 240000L) + partialTick) : partialTick) / 20.0F;
            float pulse = Mth.lerp(0.5F - 0.5F * Mth.cos(timeSec * 2.8F), 0.90F, 1.00F);
            int ch = Mth.clamp(Math.round(pulse * 255.0F), 220, 255);
            int packedColor = (ch << 24) | (ch << 16) | (ch << 8) | ch;

            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, glowType,
                    bufferSource.getBuffer(glowType), partialTick, LightTexture.FULL_BRIGHT, packedOverlay, packedColor);
        }
    }
}
