package com.abyssalrpg.client.renderer;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.client.anim.abyssal.AbyssalActionType;
import com.abyssalrpg.client.anim.abyssal.AbyssalMixinBridge;
import com.abyssalrpg.client.anim.abyssal.AbyssalMotionEvaluator;
import com.abyssalrpg.client.model.SeaTridentGeoModel;
import com.abyssalrpg.client.model.SeaTridentGeoModel.Variant;
import com.abyssalrpg.item.SeaTridentItem;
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
import net.minecraft.util.FastColor;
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

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * GeckoLib 4.8.3 GeoItemRenderer cho **Hải Thần Đinh Ba & Đăng Hải (`abyssalrpg:sea_trident`)**:
 * - **GIỮ NGUYÊN 100% Idle / Sprint / Đèn Lồng Biển (`lsc = 0.44F` 1P / `0.65F` 3P).**
 * - **Đồng bộ 1:1 Góc Nhìn Thứ Nhất ↔ Góc Nhìn Thứ Ba:**
 *   Đánh thường (Hit 1–5, Sprint, Air) & `[RMB]` Sóng Thần vung vòng cung Trái ↔ Phải mượt (Quadratic Bézier + `sweepCurve`),
 *   kèm cross-fade chuyển tiếp `2.2 ticks` giữa các nhịp combo nối tiếp (0 giật, 0 nhảy khung, 0 che tâm ngắm `+`).
 */
public final class SeaTridentGeoRenderer extends GeoItemRenderer<SeaTridentItem> {
    private static final ResourceLocation GUI_ICON = AbyssalRpgMod.id("textures/item/sea_trident.png");
    private static final RenderType GUI_ICON_TYPE = RenderType.entityTranslucent(GUI_ICON);
    private static final Map<ResourceLocation, RenderType> CUTOUT_CACHE = new IdentityHashMap<>();
    private static final Map<ResourceLocation, RenderType> EYES_CACHE = new IdentityHashMap<>();
    private static final float[] SCRATCH_POS = new float[3];
    private static int currentRenderEntityId = -1;

    private static final class FppPoseMemory {
        long lastStartTick = -1000L;
        boolean hasLastPose = false;
        float lastX, lastY, lastZ;
        final Quaternionf lastQ = new Quaternionf();
        boolean hasBlendFrom = false;
        float fromX, fromY, fromZ;
        final Quaternionf fromQ = new Quaternionf();
    }

    private static final Int2ObjectOpenHashMap<FppPoseMemory> FPP_MEM = new Int2ObjectOpenHashMap<>();

    public static void clearFirstPersonMemory() {
        FPP_MEM.clear();
    }

    // Pure Camera-Space Orthonormal Quaternions synced 1:1 with 3P (upright shoulder-rest Idle & Sprint + full L<->R sweeps)
    private static final Quaternionf Q_TR_IDLE       = buildFrame(-0.16F, +0.97F, -0.18F, +0.16F, +0.20F, +0.97F);

    // Synced 1P <-> 3P Alternating Left <-> Right Arc Sweep Frames (0% crosshair block, full lower-FOV arc!)
    private static final Quaternionf Q_TR_SWEEP_LEFT  = buildFrame(-0.68F, +0.34F, -0.65F, +0.14F, +0.89F, +0.43F);
    private static final Quaternionf Q_TR_SWEEP_MID   = buildFrame(+0.02F, +0.20F, -0.979F, +0.18F, +0.96F, +0.21F);
    private static final Quaternionf Q_TR_SWEEP_RIGHT = buildFrame(+0.62F, +0.28F, -0.733F, -0.10F, +0.94F, +0.32F);

    // Extended Combo / Skill Camera-Space Quaternions
    private static final Quaternionf Q_TR_CMD_RAISE    = buildFrame(-0.16F, +0.86F, -0.48F, +0.24F, +0.46F, +0.85F);
    private static final Quaternionf Q_TR_CMD_OVERHEAD = buildFrame(-0.08F, +0.97F, -0.22F, +0.18F, +0.22F, +0.96F);
    private static final Quaternionf Q_TR_CMD_SWEEP_IN = buildFrame(-0.62F, +0.48F, -0.62F, +0.18F, +0.84F, +0.51F);
    private static final Quaternionf Q_TR_CMD_SWEEP_OUT= buildFrame(+0.52F, +0.34F, -0.78F, -0.06F, +0.94F, +0.34F);
    private static final Quaternionf Q_TR_CMD_POINT    = buildFrame(-0.08F, +0.10F, -0.992F, +0.28F, +0.95F, +0.08F);

    private Variant activeVariant = Variant.TRIDENT;
    private float glowBoost = 0.0F;

    public SeaTridentGeoRenderer() {
        super(new SeaTridentGeoModel());
        this.addRenderLayer(new SeaEmissiveLayer(this));
    }

    public static void setCurrentRenderEntityId(int entityId) {
        currentRenderEntityId = entityId;
    }

    public Variant getActiveVariant() {
        return this.activeVariant;
    }

    public float getGlowBoost() {
        return this.glowBoost;
    }

    @Override
    public RenderType getRenderType(SeaTridentItem animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return CUTOUT_CACHE.computeIfAbsent(texture, RenderType::entityCutoutNoCull);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext transformType, PoseStack poseStack,
                             MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        if (transformType == ItemDisplayContext.GUI) {
            renderCrispGuiIcon(stack, poseStack, bufferSource);
            return;
        }

        if (transformType == ItemDisplayContext.GROUND
                || transformType == ItemDisplayContext.FIXED
                || transformType == ItemDisplayContext.HEAD
                || transformType == ItemDisplayContext.NONE) {
            poseStack.pushPose();
            poseStack.translate(0.5F, 0.5F, 0.5F);
            poseStack.translate(-0.14F, 0.04F, 0.0F);
            poseStack.scale(0.58F, 0.58F, 0.58F);
            poseStack.mulPose(Axis.YP.rotationDegrees(16.0F));
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            renderVariant(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay, Variant.TRIDENT, 0.0F);
            poseStack.popPose();

            poseStack.pushPose();
            poseStack.translate(0.5F, 0.5F, 0.5F);
            poseStack.translate(0.28F, 0.08F, 0.06F);
            poseStack.scale(0.62F, 0.62F, 0.62F);
            poseStack.mulPose(Axis.YP.rotationDegrees(-28.0F));
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            renderVariant(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay, Variant.LANTERN, 0.0F);
            poseStack.popPose();
            return;
        }

        boolean isFirstPerson = (transformType == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || transformType == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND);

        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        int entityId = currentRenderEntityId;
        if (entityId == -1) {
            var lp = Minecraft.getInstance().player;
            if (lp != null && lp.getMainHandItem() == stack) {
                entityId = lp.getId();
            }
        }

        int blk = Math.max(LightTexture.block(packedLight), 10);
        int sky = Math.max(LightTexture.sky(packedLight), 12);
        int weaponLight = LightTexture.pack(blk, sky);

        if (isFirstPerson) {
            if (transformType == ItemDisplayContext.FIRST_PERSON_LEFT_HAND) {
                float lanternBoost = (entityId != -1) ? AbyssalMixinBridge.getCastGlowBoost(entityId, true, partialTick) : 0.0F;
                renderFirstPersonLantern(stack, transformType, entityId, partialTick,
                        poseStack, bufferSource, weaponLight, packedLight, packedOverlay, lanternBoost);
            } else {
                float boost = (entityId != -1) ? AbyssalMixinBridge.getCastGlowBoost(entityId, false, partialTick) : 0.0F;
                renderFirstPersonTrident(stack, transformType, entityId, partialTick,
                        poseStack, bufferSource, weaponLight, packedLight, packedOverlay, boost);
            }
            return;
        }

        // Third-Person F5: giữ nguyên 100% kích thước Đèn Lồng Biển gốc + nội suy sub-tick partialTick!
        boolean isLeftHand = (transformType == ItemDisplayContext.THIRD_PERSON_LEFT_HAND);
        Variant variant = isLeftHand ? Variant.LANTERN : Variant.TRIDENT;
        float boost = (entityId != -1) ? AbyssalMixinBridge.getCastGlowBoost(entityId, isLeftHand, partialTick) : 0.0F;
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        if (isLeftHand) {
            poseStack.scale(0.65F, 0.65F, 0.65F);
        }
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        renderVariant(stack, transformType, poseStack, bufferSource, weaponLight, packedOverlay, variant, boost);
        poseStack.popPose();
    }

    /**
     * Render Đèn Lồng Biển góc nhìn thứ nhất đúng 1:1 bản cập nhật GitHub (`c4eff5f`):
     * - Cánh tay trái thu gọn cố định tại góc dưới-trái (`-0.56, -0.14, -0.86`), giữ nguyên size `lsc = 0.44F`.
     * - Đứng yên tĩnh `0%` rung; khi chạy chỉ lắc nhẹ quanh đúng tâm vòng quai `lantern_ring`.
     */
    private void renderFirstPersonLantern(ItemStack stack, ItemDisplayContext transformType,
                                          int entityId, float partialTick,
                                          PoseStack poseStack, MultiBufferSource bufferSource,
                                          int weaponLight, int armLight, int packedOverlay, float boost) {
        float sprint = (entityId != -1) ? AbyssalMixinBridge.getSprintBlend(entityId, partialTick) : 0.0F;
        float alpha  = (entityId != -1) ? AbyssalMixinBridge.getActionProgress(entityId, partialTick) : 0.0F;
        AbyssalActionType act = (entityId != -1) ? AbyssalMixinBridge.getActionType(entityId, partialTick) : AbyssalActionType.IDLE;

        // Lower-left relaxed downward lantern carry synced to 3P hanging left arm (exact lsc = 0.44F!)
        final float lx = -0.52F;
        float ly = -0.32F;
        float lz = -0.86F;
        final float lsc = 0.44F;
        final float lanYawDeg = +12.0F;
        float lanPitchDeg = +4.0F;
        float swayRollDeg = 0.0F;

        AbstractClientPlayer acp = resolveClientPlayer(entityId);

        if (alpha > 0.001F && act == AbyssalActionType.TIDAL_WAVE) {
            // Đồng bộ tay trái nâng Đèn Lồng Biển về trước-trên khi triệu hồi Sóng Thần giống 3P!
            float env = Mth.sin(alpha * Mth.PI);
            float pendulum = Mth.sin(alpha * Mth.TWO_PI) * env;
            ly += 0.16F * env;
            lz -= 0.08F * env;
            swayRollDeg = +10.0F * pendulum;
            lanPitchDeg += 8.5F * env;
        } else if (alpha > 0.001F && act != AbyssalActionType.IDLE) {
            // Đánh thường Trái <-> Phải: đèn lồng đung đưa quán tính nhẹ theo đà vung vai giống 3P!
            float env = Mth.sin(alpha * Mth.PI);
            float dirSign = isRightToLeftSweep(act) ? -1.0F : 1.0F;
            ly += 0.02F * env;
            swayRollDeg = dirSign * 4.5F * env;
        } else if (sprint > 0.001F) {
            // Nhịp đung đưa nhẹ theo bước chạy đồng bộ tay trái vung tự nhiên ở 3P (giữ gọn góc dưới-trái)
            float walkPos = (acp != null) ? acp.walkAnimation.position(partialTick) : 0.0F;
            float stepCos = Mth.cos(walkPos * 0.6662F);
            float stepSin = Mth.sin(walkPos * 0.6662F);
            ly += (-0.018F - 0.016F * Math.abs(stepCos)) * sprint;
            lz += (0.022F * stepCos) * sprint;
            swayRollDeg = (6.0F * stepSin) * sprint;
            lanPitchDeg += (3.5F + 4.5F * stepCos) * sprint;
        }

        // Cancel Vanilla Off-Hand ItemInHandRenderer (-0.56, -0.52, -0.72) & ItemRenderer (-0.5) -> Pure Eye Space!
        poseStack.pushPose();
        poseStack.translate(0.5F + 0.56F, 0.5F + 0.52F, 0.5F + 0.72F);

        // === UNIFIED STATIONARY PARENT POSESTACK AT TOP HANDLE RING ===
        poseStack.pushPose();
        poseStack.translate(lx, ly, lz);

        // Child 1: Natural left forearm rising from lower-left corner matching right forearm thickness
        if (acp != null && !acp.isInvisible()) {
            renderFirstPersonLanternLeftArm(poseStack, bufferSource, acp, armLight, lx, ly, lz);
        }

        // Child 2: Abyssal Sea Lantern hanging directly below fist — ONLY sways gently around ring pivot!
        poseStack.pushPose();
        if (Math.abs(swayRollDeg) > 0.05F) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(swayRollDeg));
        }
        poseStack.mulPose(Axis.YP.rotationDegrees(lanYawDeg));
        poseStack.mulPose(Axis.XP.rotationDegrees(lanPitchDeg));
        poseStack.scale(lsc, lsc, lsc);
        poseStack.translate(0.0F, -1.35F / 16.0F, 0.0F);
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        renderVariant(stack, transformType, poseStack, bufferSource, weaponLight, packedOverlay, Variant.LANTERN, boost);
        poseStack.popPose();

        poseStack.popPose(); // End unified parent PoseStack
        poseStack.popPose(); // End Eye Space cancel
    }

    /**
     * Vẽ cẳng tay trái skin thật nối tự nhiên từ góc vai dưới-trái lên quai Đèn Lồng Biển,
     * đồng tỷ lệ độ dày với tay phải (`armScaleXZ = 0.58F`) thay cho thanh tay gầy nằm ngang.
     */
    private static void renderFirstPersonLanternLeftArm(PoseStack poseStack, MultiBufferSource bufferSource,
                                                        AbstractClientPlayer acp, int packedLight,
                                                        float lx, float ly, float lz) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.getEntityRenderDispatcher().getRenderer(acp) instanceof PlayerRenderer playerRenderer)) {
            return;
        }
        Vector3f shoulderCam = new Vector3f(-0.64F, -0.84F, +0.06F);
        Vector3f delta = new Vector3f(lx, ly, lz).sub(shoulderCam);
        float dist = Math.max(0.25F, delta.length());
        Vector3f yArm = delta.normalize();
        Vector3f upHint = (Math.abs(yArm.y) > 0.92F) ? new Vector3f(0.0F, 0.0F, -1.0F) : new Vector3f(0.0F, 1.0F, 0.0F);
        Vector3f xArm = new Vector3f(upHint).cross(yArm).normalize();
        Vector3f zArm = new Vector3f(xArm).cross(yArm).normalize();
        Quaternionf armQ = new Matrix3f()
                .setColumn(0, xArm)
                .setColumn(1, yArm)
                .setColumn(2, zArm)
                .getNormalizedRotation(new Quaternionf());
        armQ.mul(Axis.YP.rotationDegrees(-10.0F));

        boolean slim = (acp.getSkin().model() == PlayerSkin.Model.SLIM);
        float fistOffX = slim ? (-5.5F / 16.0F) : (-6.0F / 16.0F);
        float fistOffY = slim ? (-11.2F / 16.0F) : (-10.8F / 16.0F);
        float armScaleXZ = 0.58F;
        float armScaleY = Mth.clamp((dist / (10.8F / 16.0F)) * 0.90F, 0.58F, 1.32F);

        poseStack.pushPose();
        poseStack.mulPose(armQ);
        poseStack.scale(armScaleXZ, armScaleY, armScaleXZ);
        poseStack.translate(fistOffX, fistOffY, 0.0F);
        playerRenderer.renderLeftHand(poseStack, bufferSource, packedLight, acp);
        poseStack.popPose();
    }

    private void renderFirstPersonTrident(ItemStack stack, ItemDisplayContext transformType,
                                          int entityId, float partialTick,
                                          PoseStack poseStack, MultiBufferSource bufferSource,
                                          int weaponLight, int armLight, int packedOverlay, float boost) {
        float sprint = (entityId != -1) ? AbyssalMixinBridge.getSprintBlend(entityId, partialTick) : 0.0F;
        float alpha  = (entityId != -1) ? AbyssalMixinBridge.getActionProgress(entityId, partialTick) : 0.0F;
        AbyssalActionType act = (entityId != -1) ? AbyssalMixinBridge.getActionType(entityId, partialTick) : AbyssalActionType.IDLE;

        AbstractClientPlayer acp = resolveClientPlayer(entityId);

        Minecraft mc = Minecraft.getInstance();
        float timeSec = (mc.level != null ? ((mc.level.getGameTime() % 240000L) + partialTick) : partialTick) / 20.0F;
        float idleBreathY = (alpha <= 0.001F && sprint < 0.25F)
                ? Mth.sin(timeSec * 2.1F) * 0.008F * (1.0F - sprint)
                : 0.0F;

        // 1. Idle (Upright right-shoulder stance synced with 3P front view — left hand naturally rests below holding Sea Lantern)
        float ax = +0.54F, ay = -0.49F + idleBreathY, az = -0.90F, sc = 0.45F;
        Quaternionf baseQ = new Quaternionf(Q_TR_IDLE);
        float rGripPx = -2.0F;

        if (sprint > 0.001F) {
            // First-Person Sprint: giữ gọn cây đinh ba ở góc dưới-phải màn hình (giữ dáng vác vai Q_TR_IDLE,
            // tuyệt đối không che tâm ngắm '+'), chỉ thêm độ nhún nhẹ theo nhịp bước chạy tạo cảm giác tốc độ!
            float walkPos = (acp != null) ? acp.walkAnimation.position(partialTick) : (timeSec * 12.0F);
            float stepSin = Mth.sin(walkPos * 0.6662F);
            float stepCos = Mth.cos(walkPos * 0.6662F);
            ax += (0.014F + 0.012F * stepSin) * sprint;
            ay += (-0.010F - 0.018F * Math.abs(stepCos)) * sprint;
            az += (0.010F * stepCos) * sprint;
            baseQ.mul(Axis.XP.rotationDegrees((-2.2F + 2.0F * stepCos) * sprint));
            baseQ.mul(Axis.ZP.rotationDegrees((-1.6F * stepSin) * sprint));
        }

        float fx = ax, fy = ay, fz = az;
        Quaternionf finalQ = new Quaternionf(baseQ);

        if (alpha > 0.001F && act != AbyssalActionType.IDLE) {
            float wEnd = act.windupEnd;
            float sEnd = act.strikeEnd;
            float hEnd = act.hitStopEnd;
            float[] outPos = SCRATCH_POS;
            outPos[0] = ax;
            outPos[1] = ay;
            outPos[2] = az;

            sc = 0.48F;
            rGripPx = -2.5F;

            switch (act) {
                // Đánh thường (lẻ: Trái -> Phải, chẵn: Phải -> Trái) & Sóng Thần — đồng bộ 1:1 với 3P evalArcSweep!
                case TIDAL_COMMAND -> evalFppArcSweep(baseQ, ax, ay, az,
                        Q_TR_SWEEP_LEFT, -0.14F, -0.37F, -0.84F,
                        Q_TR_SWEEP_MID,  +0.20F, -0.42F, -0.96F,
                        Q_TR_SWEEP_RIGHT,+0.58F, -0.35F, -0.86F,
                        alpha, wEnd, sEnd, hEnd, +1.00F, finalQ, outPos);
                case TWIN_ASTRAEA -> evalFppArcSweep(baseQ, ax, ay, az,
                        Q_TR_SWEEP_RIGHT,+0.58F, -0.35F, -0.86F,
                        Q_TR_SWEEP_MID,  +0.20F, -0.42F, -0.96F,
                        Q_TR_SWEEP_LEFT, -0.14F, -0.37F, -0.84F,
                        alpha, wEnd, sEnd, hEnd, -1.00F, finalQ, outPos);
                case VORTEX_VOLLEY -> evalFppArcSweep(baseQ, ax, ay, az,
                        Q_TR_SWEEP_LEFT, -0.16F, -0.37F, -0.84F,
                        Q_TR_SWEEP_MID,  +0.20F, -0.42F, -0.98F,
                        Q_TR_SWEEP_RIGHT,+0.60F, -0.34F, -0.86F,
                        alpha, wEnd, sEnd, hEnd, +1.06F, finalQ, outPos);
                case HEAVENS_FALL_LANCE -> evalFppArcSweep(baseQ, ax, ay, az,
                        Q_TR_SWEEP_RIGHT,+0.60F, -0.34F, -0.86F,
                        Q_TR_SWEEP_MID,  +0.18F, -0.42F, -0.98F,
                        Q_TR_SWEEP_LEFT, -0.16F, -0.36F, -0.84F,
                        alpha, wEnd, sEnd, hEnd, -1.12F, finalQ, outPos);
                case SOVEREIGN_CONVERGENCE -> evalFppArcSweep(baseQ, ax, ay, az,
                        Q_TR_SWEEP_LEFT, -0.18F, -0.36F, -0.84F,
                        Q_TR_SWEEP_MID,  +0.20F, -0.43F, -1.00F,
                        Q_TR_SWEEP_RIGHT,+0.62F, -0.33F, -0.88F,
                        alpha, wEnd, sEnd, hEnd, +1.18F, finalQ, outPos);
                case TIDAL_GLIDE_BARRAGE -> evalFppArcSweep(baseQ, ax, ay, az,
                        Q_TR_SWEEP_LEFT, -0.12F, -0.38F, -0.82F,
                        Q_TR_SWEEP_MID,  +0.20F, -0.42F, -0.94F,
                        Q_TR_SWEEP_RIGHT,+0.56F, -0.35F, -0.86F,
                        alpha, wEnd, sEnd, hEnd, +0.95F, finalQ, outPos);
                case AERIAL_RAIN_JUDGMENT -> evalFppArcSweep(baseQ, ax, ay, az,
                        Q_TR_SWEEP_RIGHT,+0.58F, -0.35F, -0.86F,
                        Q_TR_SWEEP_MID,  +0.20F, -0.42F, -0.96F,
                        Q_TR_SWEEP_LEFT, -0.14F, -0.37F, -0.84F,
                        alpha, wEnd, sEnd, hEnd, -1.00F, finalQ, outPos);
                case TIDAL_WAVE -> evalFppArcSweep(baseQ, ax, ay, az,
                        Q_TR_SWEEP_LEFT, -0.16F, -0.35F, -0.82F,
                        Q_TR_SWEEP_MID,  +0.20F, -0.40F, -0.98F,
                        Q_TR_SWEEP_RIGHT,+0.62F, -0.33F, -0.90F,
                        alpha, wEnd, sEnd, hEnd, +1.10F, finalQ, outPos);
                case PIERCING_RAIL_LANCE -> evalFppTwoPhase(baseQ, ax, ay, az,
                        Q_TR_CMD_RAISE, +0.46F, -0.30F, -0.78F,
                        Q_TR_CMD_POINT, +0.32F, -0.30F, -1.16F,
                        alpha, wEnd, sEnd, hEnd, finalQ, outPos);
                case EVASIVE_RING_WARD -> evalFppTwoPhase(baseQ, ax, ay, az,
                        Q_TR_CMD_SWEEP_IN, +0.30F, -0.34F, -0.76F,
                        Q_TR_CMD_SWEEP_OUT, +0.58F, -0.36F, -0.86F,
                        alpha, wEnd, sEnd, hEnd, finalQ, outPos);
                case DECA_TRIDENT_BARRAGE -> {
                    if (alpha < 0.28F) {
                        float u = AbyssalMotionEvaluator.easeOutCubic(Math.min(1.0F, alpha / 0.16F));
                        slerpShortest(baseQ, Q_TR_CMD_OVERHEAD, u, finalQ);
                        outPos[0] = Mth.lerp(u, ax, +0.48F);
                        outPos[1] = Mth.lerp(u, ay, -0.12F);
                        outPos[2] = Mth.lerp(u, az, -0.78F);
                    } else if (alpha < 0.86F) {
                        float u = AbyssalMotionEvaluator.easeOutExpo(Math.min(1.0F, (alpha - 0.28F) / 0.12F));
                        slerpShortest(Q_TR_CMD_OVERHEAD, Q_TR_CMD_POINT, u, finalQ);
                        float pulse = Math.max(0.0F, Mth.sin(((alpha - 0.28F) / 0.58F) * Mth.TWO_PI * 5.0F));
                        outPos[0] = Mth.lerp(u, +0.48F, +0.34F);
                        outPos[1] = Mth.lerp(u, -0.12F, -0.30F);
                        outPos[2] = Mth.lerp(u, -0.78F, -1.06F) - 0.05F * pulse;
                    } else {
                        float u = AbyssalMotionEvaluator.easeInOutSine((alpha - 0.86F) / 0.14F);
                        slerpShortest(Q_TR_CMD_POINT, baseQ, u, finalQ);
                        outPos[0] = Mth.lerp(u, +0.34F, ax);
                        outPos[1] = Mth.lerp(u, -0.30F, ay);
                        outPos[2] = Mth.lerp(u, -1.06F, az);
                    }
                }
                default -> {}
            }
            fx = outPos[0];
            fy = outPos[1];
            fz = outPos[2];

            // Cross-fade 1:1 giống 3P (AbyssalMixinBridge.enterTicks = min(2.2, dur*0.22)): nối Trái <-> Phải không hề giật khung!
            if (entityId != -1) {
                FppPoseMemory mem = FPP_MEM.computeIfAbsent(entityId, id -> new FppPoseMemory());
                long startTick = AbyssalMixinBridge.getActionStartTick(entityId);
                if (startTick != mem.lastStartTick) {
                    if (mem.hasLastPose) {
                        mem.fromX = mem.lastX;
                        mem.fromY = mem.lastY;
                        mem.fromZ = mem.lastZ;
                        mem.fromQ.set(mem.lastQ);
                        mem.hasBlendFrom = true;
                    } else {
                        mem.hasBlendFrom = false;
                    }
                    mem.lastStartTick = startTick;
                }
                float elapsed = AbyssalMixinBridge.getActionElapsed(entityId, partialTick);
                float enterTicks = Math.min(2.2F, AbyssalMixinBridge.getActionDurationTicks(entityId) * 0.22F);
                if (mem.hasBlendFrom && elapsed < enterTicks) {
                    float b = AbyssalMotionEvaluator.smoothstep(elapsed / Math.max(0.01F, enterTicks));
                    fx = Mth.lerp(b, mem.fromX, fx);
                    fy = Mth.lerp(b, mem.fromY, fy);
                    fz = Mth.lerp(b, mem.fromZ, fz);
                    slerpShortest(mem.fromQ, finalQ, b, finalQ);
                }
            }
        }

        if (entityId != -1) {
            FppPoseMemory mem = FPP_MEM.computeIfAbsent(entityId, id -> new FppPoseMemory());
            mem.lastX = fx;
            mem.lastY = fy;
            mem.lastZ = fz;
            mem.lastQ.set(finalQ);
            mem.hasLastPose = true;
        }

        poseStack.pushPose();
        poseStack.translate(0.5F - 0.56F, 0.5F + 0.52F, 0.5F + 0.72F);

        poseStack.pushPose();
        poseStack.translate(fx, fy, fz);
        poseStack.mulPose(finalQ);
        poseStack.scale(sc, sc, sc);
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        renderVariant(stack, transformType, poseStack, bufferSource, weaponLight, packedOverlay, Variant.TRIDENT, boost);
        poseStack.popPose();

        if (acp != null && !acp.isInvisible()) {
            renderForearmOnShaft(poseStack, bufferSource, acp, false, fx, fy, fz, sc,
                    rGripPx / 16.0F, finalQ, armLight, 0.0F);
        }

        poseStack.popPose();
    }

    private static void renderForearmOnShaft(PoseStack poseStack, MultiBufferSource bufferSource,
                                             AbstractClientPlayer acp, boolean isLeftHand,
                                             float hx, float hy, float hz, float wepScale,
                                             float gripLocalY, Quaternionf wepQ,
                                             int packedLight, float retractFrac) {
        if (retractFrac >= 0.99F) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.getEntityRenderDispatcher().getRenderer(acp) instanceof PlayerRenderer playerRenderer)) {
            return;
        }
        Vector3f gripCam = new Vector3f(0.0F, gripLocalY * wepScale, 0.0F);
        wepQ.transform(gripCam).add(hx, hy, hz);

        float side = isLeftHand ? -1.0F : 1.0F;
        Vector3f shoulderCam = new Vector3f(side * 0.62F, -0.82F, +0.06F);
        Vector3f delta = new Vector3f(gripCam).sub(shoulderCam);
        float dist = delta.length();
        if (dist < 1e-4F) {
            return;
        }
        Vector3f yArm = new Vector3f(delta).div(dist);

        float retract = Mth.clamp(retractFrac, 0.0F, 1.0F);
        if (retract > 0.001F) {
            gripCam.fma(-retract * 0.34F, yArm);
        }

        Vector3f upHint = (Math.abs(yArm.y) > 0.92F) ? new Vector3f(0.0F, 0.0F, -1.0F) : new Vector3f(0.0F, 1.0F, 0.0F);
        Vector3f xArm = new Vector3f(upHint).cross(yArm).normalize();
        Vector3f zArm = new Vector3f(xArm).cross(yArm).normalize();
        Quaternionf armQ = new Matrix3f()
                .setColumn(0, xArm)
                .setColumn(1, yArm)
                .setColumn(2, zArm)
                .getNormalizedRotation(new Quaternionf());

        boolean slim = (acp.getSkin().model() == PlayerSkin.Model.SLIM);
        float fistOffX = side * (slim ? (5.5F / 16.0F) : (6.0F / 16.0F));
        float fistOffY = slim ? (-11.0F / 16.0F) : (-10.5F / 16.0F);
        float armScaleXZ = 0.66F;
        float armScaleY = Mth.clamp((dist / (10.5F / 16.0F)) * 0.96F, armScaleXZ, 1.48F);

        poseStack.pushPose();
        poseStack.translate(gripCam.x, gripCam.y, gripCam.z);
        poseStack.mulPose(armQ);
        poseStack.scale(armScaleXZ, armScaleY, armScaleXZ);
        poseStack.translate(fistOffX, fistOffY, 0.0F);
        if (isLeftHand) {
            playerRenderer.renderLeftHand(poseStack, bufferSource, packedLight, acp);
        } else {
            playerRenderer.renderRightHand(poseStack, bufferSource, packedLight, acp);
        }
        poseStack.popPose();
    }

    private static boolean isRightToLeftSweep(AbyssalActionType act) {
        return act == AbyssalActionType.TWIN_ASTRAEA
                || act == AbyssalActionType.HEAVENS_FALL_LANCE
                || act == AbyssalActionType.AERIAL_RAIN_JUDGMENT;
    }

    /**
     * Đường vung vòng cung 1P đồng bộ 1:1 với 3P `AbyssalMotionEvaluator.evalArcSweep`:
     * dùng Quadratic Bézier (de Casteljau) cho cả vị trí và Quaternion để quỹ đạo Trái ↔ Phải mượt tuyệt đối, không gãy góc ở giữa!
     */
    private static void evalFppArcSweep(Quaternionf idleQ, float ix, float iy, float iz,
                                        Quaternionf startQ, float sx, float sy, float sz,
                                        Quaternionf midQ, float mx, float my, float mz,
                                        Quaternionf endQ, float ex, float ey, float ez,
                                        float a, float wEnd, float sEnd, float hEnd,
                                        float dirScale, Quaternionf outQ, float[] outPos) {
        float driftX = dirScale * 0.035F;
        float driftZ = -0.020F * Math.abs(dirScale);
        if (a < wEnd) {
            float u = AbyssalMotionEvaluator.smoothstep(a / Math.max(0.01F, wEnd));
            slerpShortest(idleQ, startQ, u, outQ);
            outPos[0] = Mth.lerp(u, ix, sx);
            outPos[1] = Mth.lerp(u, iy, sy);
            outPos[2] = Mth.lerp(u, iz, sz);
        } else if (a < sEnd) {
            float u = AbyssalMotionEvaluator.sweepCurve((a - wEnd) / Math.max(0.01F, sEnd - wEnd));
            // Quadratic Bézier position (de Casteljau): mượt C-vô-cùng qua điểm giữa
            float p01x = Mth.lerp(u, sx, mx), p01y = Mth.lerp(u, sy, my), p01z = Mth.lerp(u, sz, mz);
            float p12x = Mth.lerp(u, mx, ex), p12y = Mth.lerp(u, my, ey), p12z = Mth.lerp(u, mz, ez);
            outPos[0] = Mth.lerp(u, p01x, p12x);
            outPos[1] = Mth.lerp(u, p01y, p12y);
            outPos[2] = Mth.lerp(u, p01z, p12z);
            // Spherical Quadratic Bézier Quaternion
            Quaternionf q01 = new Quaternionf();
            Quaternionf q12 = new Quaternionf();
            slerpShortest(startQ, midQ, u, q01);
            slerpShortest(midQ, endQ, u, q12);
            slerpShortest(q01, q12, u, outQ);
        } else if (a < hEnd) {
            float drift = AbyssalMotionEvaluator.easeOutCubic((a - sEnd) / Math.max(0.01F, hEnd - sEnd));
            outQ.set(endQ);
            outPos[0] = ex + driftX * drift;
            outPos[1] = ey;
            outPos[2] = ez + driftZ * drift;
        } else {
            float u = AbyssalMotionEvaluator.easeInOutSine((a - hEnd) / Math.max(0.01F, 1.0F - hEnd));
            slerpShortest(endQ, idleQ, u, outQ);
            outPos[0] = Mth.lerp(u, ex + driftX, ix);
            outPos[1] = Mth.lerp(u, ey, iy);
            outPos[2] = Mth.lerp(u, ez + driftZ, iz);
        }
    }

    private static void evalFppHold(Quaternionf idleQ, float ix, float iy, float iz,
                                    Quaternionf holdQ, float hx, float hy, float hz,
                                    float a, float wEnd, float hEnd,
                                    Quaternionf outQ, float[] outPos) {
        if (a < wEnd) {
            float u = AbyssalMotionEvaluator.easeOutCubic(a / Math.max(0.01F, wEnd));
            slerpShortest(idleQ, holdQ, u, outQ);
            outPos[0] = Mth.lerp(u, ix, hx);
            outPos[1] = Mth.lerp(u, iy, hy);
            outPos[2] = Mth.lerp(u, iz, hz);
        } else if (a < hEnd) {
            outQ.set(holdQ);
            float pulse = Mth.sin(((a - wEnd) / Math.max(0.01F, hEnd - wEnd)) * Mth.PI);
            outPos[0] = hx;
            outPos[1] = hy + 0.025F * pulse;
            outPos[2] = hz - 0.03F * pulse;
        } else {
            float u = AbyssalMotionEvaluator.easeInOutSine((a - hEnd) / Math.max(0.01F, 1.0F - hEnd));
            slerpShortest(holdQ, idleQ, u, outQ);
            outPos[0] = Mth.lerp(u, hx, ix);
            outPos[1] = Mth.lerp(u, hy, iy);
            outPos[2] = Mth.lerp(u, hz, iz);
        }
    }

    private static void evalFppTwoPhase(Quaternionf idleQ, float ix, float iy, float iz,
                                        Quaternionf windQ, float wx, float wy, float wz,
                                        Quaternionf strikeQ, float sx, float sy, float sz,
                                        float a, float wEnd, float sEnd, float hEnd,
                                        Quaternionf outQ, float[] outPos) {
        if (a < wEnd) {
            float u = AbyssalMotionEvaluator.smoothstep(a / Math.max(0.01F, wEnd));
            slerpShortest(idleQ, windQ, u, outQ);
            outPos[0] = Mth.lerp(u, ix, wx);
            outPos[1] = Mth.lerp(u, iy, wy);
            outPos[2] = Mth.lerp(u, iz, wz);
        } else if (a < sEnd) {
            float u = AbyssalMotionEvaluator.easeOutCubic((a - wEnd) / Math.max(0.01F, sEnd - wEnd));
            slerpShortest(windQ, strikeQ, u, outQ);
            outPos[0] = Mth.lerp(u, wx, sx);
            outPos[1] = Mth.lerp(u, wy, sy);
            outPos[2] = Mth.lerp(u, wz, sz);
        } else if (a < hEnd) {
            outQ.set(strikeQ);
            outPos[0] = sx; outPos[1] = sy; outPos[2] = sz;
        } else {
            float u = AbyssalMotionEvaluator.easeInOutSine((a - hEnd) / Math.max(0.01F, 1.0F - hEnd));
            slerpShortest(strikeQ, idleQ, u, outQ);
            outPos[0] = Mth.lerp(u, sx, ix);
            outPos[1] = Mth.lerp(u, sy, iy);
            outPos[2] = Mth.lerp(u, sz, iz);
        }
    }

    private static void evalFppThreePhase(Quaternionf idleQ, float ix, float iy, float iz,
                                          Quaternionf windQ, float wx, float wy, float wz,
                                          Quaternionf midQ, float mx, float my, float mz,
                                          Quaternionf endQ, float ex, float ey, float ez,
                                          float a, float wEnd, float sEnd, float hEnd,
                                          Quaternionf outQ, float[] outPos) {
        if (a < wEnd) {
            float u = AbyssalMotionEvaluator.smoothstep(a / Math.max(0.01F, wEnd));
            slerpShortest(idleQ, windQ, u, outQ);
            outPos[0] = Mth.lerp(u, ix, wx);
            outPos[1] = Mth.lerp(u, iy, wy);
            outPos[2] = Mth.lerp(u, iz, wz);
        } else if (a < sEnd) {
            float u = AbyssalMotionEvaluator.easeOutCubic((a - wEnd) / Math.max(0.01F, sEnd - wEnd));
            if (u < 0.5F) {
                float k = u * 2.0F;
                slerpShortest(windQ, midQ, k, outQ);
                outPos[0] = Mth.lerp(k, wx, mx);
                outPos[1] = Mth.lerp(k, wy, my);
                outPos[2] = Mth.lerp(k, wz, mz);
            } else {
                float k = (u - 0.5F) * 2.0F;
                slerpShortest(midQ, endQ, k, outQ);
                outPos[0] = Mth.lerp(k, mx, ex);
                outPos[1] = Mth.lerp(k, my, ey);
                outPos[2] = Mth.lerp(k, mz, ez);
            }
        } else if (a < hEnd) {
            outQ.set(endQ);
            outPos[0] = ex; outPos[1] = ey; outPos[2] = ez;
        } else {
            float u = AbyssalMotionEvaluator.easeInOutSine((a - hEnd) / Math.max(0.01F, 1.0F - hEnd));
            slerpShortest(endQ, idleQ, u, outQ);
            outPos[0] = Mth.lerp(u, ex, ix);
            outPos[1] = Mth.lerp(u, ey, iy);
            outPos[2] = Mth.lerp(u, ez, iz);
        }
    }

    @Nullable
    private static AbstractClientPlayer resolveClientPlayer(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && entityId != -1 && mc.level.getEntity(entityId) instanceof AbstractClientPlayer p) {
            return p;
        }
        return mc.player;
    }

    private static Quaternionf buildFrame(float sx, float sy, float sz, float fzx, float fzy, float fzz) {
        Vector3f yW = new Vector3f(sx, sy, sz).normalize();
        Vector3f zW = new Vector3f(fzx, fzy, fzz);
        zW.fma(-zW.dot(yW), yW).normalize();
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

    private void renderVariant(ItemStack stack, ItemDisplayContext transformType, PoseStack poseStack,
                               MultiBufferSource bufferSource, int packedLight, int packedOverlay,
                               Variant variant, float boost) {
        Variant prevVar = this.activeVariant;
        float prevBoost = this.glowBoost;
        this.activeVariant = variant;
        this.glowBoost = boost;
        try {
            super.renderByItem(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay);
        } finally {
            this.activeVariant = prevVar;
            this.glowBoost = prevBoost;
        }
    }

    private static void renderCrispGuiIcon(ItemStack stack, PoseStack poseStack, MultiBufferSource bufferSource) {
        poseStack.pushPose();
        VertexConsumer vc = ItemRenderer.getFoilBufferDirect(bufferSource, GUI_ICON_TYPE, true, stack.hasFoil());
        PoseStack.Pose pose = poseStack.last();
        float z = 0.5F;
        vc.addVertex(pose, 0.0F, 0.0F, z).setColor(255, 255, 255, 255).setUv(0.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
        vc.addVertex(pose, 1.0F, 0.0F, z).setColor(255, 255, 255, 255).setUv(1.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
        vc.addVertex(pose, 1.0F, 1.0F, z).setColor(255, 255, 255, 255).setUv(1.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
        vc.addVertex(pose, 0.0F, 1.0F, z).setColor(255, 255, 255, 255).setUv(0.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
        poseStack.popPose();
    }

    private static final class SeaEmissiveLayer extends GeoRenderLayer<SeaTridentItem> {
        SeaEmissiveLayer(SeaTridentGeoRenderer renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, SeaTridentItem animatable, BakedGeoModel bakedModel,
                           @Nullable RenderType renderType, MultiBufferSource bufferSource,
                           @Nullable VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
            if (!(getRenderer() instanceof SeaTridentGeoRenderer sr)) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            float timeSec = (mc.level != null ? ((mc.level.getGameTime() % 240000L) + partialTick) : partialTick) / 20.0F;
            float basePulse = 0.84F + 0.16F * Mth.sin(timeSec * 2.6F);
            float intensity = Mth.clamp(basePulse + sr.getGlowBoost() * 0.45F, 0.0F, 1.0F);
            int c = Mth.clamp(Math.round(255.0F * intensity), 0, 255);
            int tint = FastColor.ARGB32.color(255, c, c, 255);

            ResourceLocation glowTex = SeaTridentGeoModel.glowFor(sr.getActiveVariant());
            RenderType glowType = EYES_CACHE.computeIfAbsent(glowTex, RenderType::eyes);
            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, glowType,
                    bufferSource.getBuffer(glowType), partialTick, LightTexture.FULL_BRIGHT, packedOverlay, tint);
        }
    }
}
