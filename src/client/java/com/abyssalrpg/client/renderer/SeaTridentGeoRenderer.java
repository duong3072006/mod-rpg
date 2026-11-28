package com.abyssalrpg.client.renderer;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.client.anim.DualBladeAnimState;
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

/**
 * GeckoLib 4.8.3 GeoItemRenderer chuẩn **0% Rung + Cầm Tự Nhiên Kiểu Thương Crimson** cho
 * **Hải Thần Đinh Ba (52.6px, Tay Phải) & Đèn Lồng Biển (scale 0.65f, Tay Trái)**:
 * - **FPP (`FIRST_PERSON_*`):** Render thuần Camera-Space (`Quaternionf` slerpShortest), bảo toàn 100% tâm ngắm (`+`):
 *   - Đinh Ba bên phải theo đúng góc thanh thoát của **Crimson Moon's Semblance Dạng Thương** + cánh tay skin thật trượt vào mượt khi tung 10 đòn!
 *   - Đèn Lồng bên trái đồng bộ lùi gọn khi đâm/quét và nâng cao rực sáng dẫn lực ở Hit 5, WA1, WA2!
 * - **F5 (`THIRD_PERSON_*`):** Ma trận sạch khớp 1:1 với `AbyssalMotionEvaluator` (Trident `scale 1.0 × 0.95`, Lantern `scale 0.65 × 0.95`).
 */
public final class SeaTridentGeoRenderer extends GeoItemRenderer<SeaTridentItem> {
    private static final ResourceLocation GUI_ICON = AbyssalRpgMod.id("textures/item/sea_trident.png");
    private static int currentRenderEntityId = -1;

    // === Pure Camera-Space Orthonormal Quaternions — Trident (matching Crimson Spear FPP, 0% crosshair block!) ===
    private static final Quaternionf Q_TR_IDLE       = buildFrame(+0.24F, +0.76F, -0.60F, -0.26F, +0.58F, +0.77F);
    private static final Quaternionf Q_TR_SPRINT     = buildFrame(+0.18F, +0.44F, -0.88F, -0.22F, +0.86F, +0.46F);
    private static final Quaternionf Q_TR_CROUCH     = buildFrame(+0.26F, +0.62F, -0.74F, -0.24F, +0.72F, +0.65F);

    private static final Quaternionf Q_TR_THRUST_W   = buildFrame(+0.14F, +0.26F, -0.955F, -0.08F, +0.96F, +0.26F);
    private static final Quaternionf Q_TR_THRUST_S   = buildFrame(-0.10F, +0.16F, -0.982F, -0.06F, +0.98F, +0.16F);

    private static final Quaternionf Q_TR_SWEEP_W    = buildFrame(+0.78F, +0.20F, -0.59F, -0.06F, +0.97F, +0.22F);
    private static final Quaternionf Q_TR_SWEEP_M    = buildFrame(+0.02F, +0.08F, -0.996F, +0.00F, +0.996F, +0.08F);
    private static final Quaternionf Q_TR_SWEEP_E    = buildFrame(-0.82F, +0.14F, -0.55F, +0.06F, +0.98F, +0.18F);

    private static final Quaternionf Q_TR_HOOK_W     = buildFrame(-0.70F, -0.34F, -0.63F, +0.26F, +0.82F, -0.51F);
    private static final Quaternionf Q_TR_HOOK_M     = buildFrame(+0.04F, +0.06F, -0.997F, -0.20F, +0.97F, +0.08F);
    private static final Quaternionf Q_TR_HOOK_E     = buildFrame(+0.62F, +0.56F, -0.55F, -0.32F, +0.74F, +0.59F);

    private static final Quaternionf Q_TR_SLAM_W     = buildFrame(+0.18F, +0.84F, -0.51F, -0.10F, +0.52F, +0.85F);
    private static final Quaternionf Q_TR_SLAM_M     = buildFrame(-0.04F, +0.14F, -0.989F, +0.00F, +0.989F, +0.14F);
    private static final Quaternionf Q_TR_SLAM_E     = buildFrame(-0.14F, -0.42F, -0.897F, +0.04F, +0.90F, -0.43F);

    private static final Quaternionf Q_TR_PLUNGE_E   = buildFrame(-0.10F, -0.62F, -0.778F, +0.04F, +0.78F, -0.62F);
    private static final Quaternionf Q_TR_UPPER_W    = buildFrame(-0.46F, -0.48F, -0.746F, +0.28F, +0.78F, -0.56F);
    private static final Quaternionf Q_TR_UPPER_E    = buildFrame(+0.38F, +0.74F, -0.555F, -0.24F, +0.62F, +0.75F);

    // === Pure Camera-Space Quaternions — Sea Lantern (Left Hand, 0% crosshair block!) ===
    private static final Quaternionf Q_LAN_IDLE      = buildFrame(-0.04F, +0.98F, +0.18F, +0.18F, +0.02F, +0.98F);
    private static final Quaternionf Q_LAN_BACK      = buildFrame(-0.12F, +0.96F, +0.26F, +0.24F, +0.04F, +0.97F);
    private static final Quaternionf Q_LAN_CONDUIT   = buildFrame(+0.02F, +0.99F, -0.12F, +0.16F, +0.04F, +0.98F);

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
        return RenderType.entityCutoutNoCull(texture);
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

        boolean isLeftHand = (transformType == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || transformType == ItemDisplayContext.FIRST_PERSON_LEFT_HAND);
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
        float boost = (entityId != -1) ? AbyssalMixinBridge.getCastGlowBoost(entityId, isLeftHand) : 0.0F;
        Variant variant = isLeftHand ? Variant.LANTERN : Variant.TRIDENT;

        int blk = Math.max(LightTexture.block(packedLight), 10);
        int sky = Math.max(LightTexture.sky(packedLight), 12);
        int weaponLight = LightTexture.pack(blk, sky);

        if (isFirstPerson) {
            if (isLeftHand) {
                renderFirstPersonLantern(stack, transformType, entityId, partialTick,
                        poseStack, bufferSource, weaponLight, packedOverlay, boost);
            } else {
                renderFirstPersonTrident(stack, transformType, entityId, partialTick,
                        poseStack, bufferSource, weaponLight, packedLight, packedOverlay, boost);
            }
            return;
        }

        // Third-Person F5: clean exact scale matching SimAbyssalTridentSuite (Trident 1.00 * 0.95, Lantern 0.65 * 0.95)
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        if (isLeftHand) {
            poseStack.scale(0.65F, 0.65F, 0.65F);
        }
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        renderVariant(stack, transformType, poseStack, bufferSource, weaponLight, packedOverlay, variant, boost);
        poseStack.popPose();
    }

    private void renderFirstPersonTrident(ItemStack stack, ItemDisplayContext transformType,
                                          int entityId, float partialTick,
                                          PoseStack poseStack, MultiBufferSource bufferSource,
                                          int weaponLight, int armLight, int packedOverlay, float boost) {
        float sprint = (entityId != -1) ? AbyssalMixinBridge.getSprintBlend(entityId, partialTick) : 0.0F;
        float crouch = (entityId != -1) ? AbyssalMixinBridge.getCrouchBlend(entityId, partialTick) : 0.0F;
        float air    = (entityId != -1) ? AbyssalMixinBridge.getAirBlend(entityId, partialTick) : 0.0F;
        float alpha  = (entityId != -1) ? AbyssalMixinBridge.getActionProgress(entityId, partialTick) : 0.0F;
        AbyssalActionType act = (entityId != -1) ? AbyssalMixinBridge.getActionType(entityId) : AbyssalActionType.IDLE;

        // 1. Sleek Crimson-Spear FPP Idle Framing (long banded shaft bottom-right, 0% crosshair obstruction!)
        float ax = +0.44F, ay = -0.44F, az = -0.88F, sc = 0.42F;
        Quaternionf baseQ = new Quaternionf(Q_TR_IDLE);

        if (crouch > 0.001F) {
            ax = Mth.lerp(crouch, ax, +0.41F);
            ay = Mth.lerp(crouch, ay, -0.48F);
            az = Mth.lerp(crouch, az, -0.90F);
            slerpShortest(baseQ, Q_TR_CROUCH, crouch * 0.60F, baseQ);
        }
        if (air > 0.001F) {
            ay = Mth.lerp(air, ay, ay + 0.025F);
        }
        if (sprint > 0.001F) {
            ax = Mth.lerp(sprint, ax, +0.38F);
            ay = Mth.lerp(sprint, ay, -0.36F);
            az = Mth.lerp(sprint, az, -0.86F);
            slerpShortest(baseQ, Q_TR_SPRINT, sprint, baseQ);
        }

        float fx = ax, fy = ay, fz = az;
        float axialSpinDeg = 0.0F;
        float rGripPx = -2.0F;
        boolean showSwingArm = false;
        Quaternionf finalQ = new Quaternionf(baseQ);

        if (alpha > 0.001F && act != AbyssalActionType.IDLE) {
            showSwingArm = true;
            float wEnd = act.windupEnd;
            float sEnd = act.strikeEnd;
            float hEnd = act.hitStopEnd;
            float[] outPos = {ax, ay, az};

            switch (act) {
                case ATTACK_1 -> evalFppTwoPhase(baseQ, ax, ay, az,
                        Q_TR_THRUST_W, +0.48F, -0.34F, -0.66F,
                        Q_TR_THRUST_S, +0.28F, -0.26F, -1.24F,
                        alpha, wEnd, sEnd, hEnd, finalQ, outPos);
                case ATTACK_2 -> evalFppThreePhase(baseQ, ax, ay, az,
                        Q_TR_SWEEP_W, +0.58F, -0.32F, -0.84F,
                        Q_TR_SWEEP_M, +0.26F, -0.34F, -1.04F,
                        Q_TR_SWEEP_E, +0.02F, -0.34F, -1.00F,
                        alpha, wEnd, sEnd, hEnd, finalQ, outPos);
                case ATTACK_3 -> evalFppThreePhase(baseQ, ax, ay, az,
                        Q_TR_HOOK_W, +0.04F, -0.50F, -0.92F,
                        Q_TR_HOOK_M, +0.28F, -0.34F, -1.04F,
                        Q_TR_HOOK_E, +0.52F, -0.18F, -0.96F,
                        alpha, wEnd, sEnd, hEnd, finalQ, outPos);
                case ATTACK_4 -> {
                    evalFppTwoPhase(baseQ, ax, ay, az,
                            Q_TR_THRUST_W, +0.50F, -0.38F, -0.62F,
                            Q_TR_THRUST_S, +0.26F, -0.26F, -1.30F,
                            alpha, wEnd, sEnd, hEnd, finalQ, outPos);
                    if (alpha < wEnd) {
                        axialSpinDeg = -22.0F * AbyssalMotionEvaluator.smoothstep(alpha / Math.max(0.01F, wEnd));
                    } else if (alpha < sEnd) {
                        float u = AbyssalMotionEvaluator.easeOutExpo((alpha - wEnd) / Math.max(0.01F, sEnd - wEnd));
                        axialSpinDeg = Mth.lerp(u, -22.0F, 388.0F);
                    } else {
                        float rec = AbyssalMotionEvaluator.easeInOutSine((alpha - sEnd) / Math.max(0.01F, 1.0F - sEnd));
                        axialSpinDeg = Mth.lerp(rec, 388.0F, 360.0F);
                    }
                }
                case ATTACK_5 -> evalFppThreePhase(baseQ, ax, ay, az,
                        Q_TR_SLAM_W, +0.44F, -0.10F, -0.82F,
                        Q_TR_SLAM_M, +0.34F, -0.28F, -1.02F,
                        Q_TR_SLAM_E, +0.26F, -0.44F, -1.08F,
                        alpha, wEnd, sEnd, hEnd, finalQ, outPos);
                case AIR_SLASH -> evalFppTwoPhase(baseQ, ax, ay, az,
                        Q_TR_SLAM_W, +0.46F, -0.06F, -0.80F,
                        Q_TR_PLUNGE_E, +0.28F, -0.46F, -1.06F,
                        alpha, wEnd, sEnd, hEnd, finalQ, outPos);
                case DASH_THRUST -> evalFppTwoPhase(baseQ, ax, ay, az,
                        Q_TR_THRUST_W, +0.50F, -0.38F, -0.62F,
                        Q_TR_THRUST_S, +0.26F, -0.28F, -1.34F,
                        alpha, wEnd, sEnd, hEnd, finalQ, outPos);
                case CROUCH_UPPERCUT -> evalFppTwoPhase(baseQ, ax, ay, az,
                        Q_TR_UPPER_W, +0.16F, -0.56F, -0.88F,
                        Q_TR_UPPER_E, +0.48F, -0.14F, -0.98F,
                        alpha, wEnd, sEnd, hEnd, finalQ, outPos);
                case WEAPON_ART_1 -> evalFppThreePhase(baseQ, ax, ay, az,
                        Q_TR_SWEEP_W, +0.62F, -0.30F, -0.82F,
                        Q_TR_SWEEP_M, +0.24F, -0.34F, -1.08F,
                        Q_TR_SWEEP_E, -0.02F, -0.34F, -1.02F,
                        alpha, wEnd, sEnd, hEnd, finalQ, outPos);
                case WEAPON_ART_2 -> evalFppThreePhase(baseQ, ax, ay, az,
                        Q_TR_SLAM_W, +0.44F, -0.04F, -0.80F,
                        Q_TR_SLAM_M, +0.32F, -0.28F, -1.04F,
                        Q_TR_PLUNGE_E, +0.26F, -0.46F, -1.12F,
                        alpha, wEnd, sEnd, hEnd, finalQ, outPos);
                default -> {}
            }
            fx = outPos[0];
            fy = outPos[1];
            fz = outPos[2];
        }

        if (Math.abs(axialSpinDeg) > 0.05F) {
            finalQ.mul(Axis.YP.rotationDegrees(axialSpinDeg));
        }

        // Cancel Vanilla ItemInHandRenderer (+0.56, -0.52, -0.72) & ItemRenderer (-0.5) -> Pure Eye Space!
        poseStack.pushPose();
        poseStack.translate(0.5F - 0.56F, 0.5F + 0.52F, 0.5F + 0.72F);

        poseStack.pushPose();
        poseStack.translate(fx, fy, fz);
        poseStack.mulPose(finalQ);
        poseStack.scale(sc, sc, sc);
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        renderVariant(stack, transformType, poseStack, bufferSource, weaponLight, packedOverlay, Variant.TRIDENT, boost);
        poseStack.popPose();

        // Smooth Crimson/Katana-style Player Skin Right Arm slides in cleanly during attacks!
        if (showSwingArm) {
            AbstractClientPlayer acp = resolveClientPlayer(entityId);
            if (acp != null && !acp.isInvisible()) {
                float enterRet = (alpha < 0.12F) ? (1.0F - DualBladeAnimState.easeOutCubic(alpha / 0.12F)) : 0.0F;
                float exitRet  = (alpha > 0.84F) ? DualBladeAnimState.easeInOutCubic((alpha - 0.84F) / 0.16F) : 0.0F;
                float retract = Math.max(enterRet, exitRet);
                renderKatanaStylePlayerArm(poseStack, bufferSource, acp, fx, fy, fz, sc,
                        rGripPx / 16.0F, finalQ, armLight, retract);
            }
        }
        poseStack.popPose();
    }

    private void renderFirstPersonLantern(ItemStack stack, ItemDisplayContext transformType,
                                          int entityId, float partialTick,
                                          PoseStack poseStack, MultiBufferSource bufferSource,
                                          int weaponLight, int packedOverlay, float boost) {
        float sprint = (entityId != -1) ? AbyssalMixinBridge.getSprintBlend(entityId, partialTick) : 0.0F;
        float alpha  = (entityId != -1) ? AbyssalMixinBridge.getActionProgress(entityId, partialTick) : 0.0F;
        AbyssalActionType act = (entityId != -1) ? AbyssalMixinBridge.getActionType(entityId) : AbyssalActionType.IDLE;

        // Bottom-left Sea Lantern (100% outside center crosshair circle!)
        float lx = -0.44F, ly = -0.18F, lz = -0.86F, lsc = 0.34F;
        Quaternionf lanQ = new Quaternionf(Q_LAN_IDLE);

        if (sprint > 0.001F && alpha <= 0.001F) {
            lx = Mth.lerp(sprint, lx, -0.54F);
            ly = Mth.lerp(sprint, ly, -0.24F);
            lz = Mth.lerp(sprint, lz, -0.84F);
            slerpShortest(lanQ, Q_LAN_BACK, sprint * 0.65F, lanQ);
        }

        if (alpha > 0.001F && act != AbyssalActionType.IDLE) {
            float wEnd = act.windupEnd;
            float sEnd = act.strikeEnd;
            float hEnd = act.hitStopEnd;
            float[] outPos = {lx, ly, lz};

            if (act.lanternConduit) {
                // Hit 5 / Crouch Uppercut / WA1 / WA2: raise glowing Lantern forward-left as energy conduit (still clears crosshair!)
                float peakY = (act == AbyssalActionType.WEAPON_ART_2) ? -0.02F : -0.08F;
                float peakX = (act == AbyssalActionType.WEAPON_ART_1) ? -0.36F : -0.38F;
                evalFppTwoPhase(lanQ, lx, ly, lz,
                        Q_LAN_CONDUIT, peakX, peakY, -0.94F,
                        Q_LAN_CONDUIT, peakX - 0.02F, peakY - 0.04F, -0.96F,
                        alpha, wEnd, sEnd, hEnd, lanQ, outPos);
                lsc = Mth.lerp(Mth.sin(alpha * Mth.PI), 0.34F, 0.37F);
            } else {
                // Thrusts & Sweeps: pull Lantern cleanly back-left counterweight out of Trident's path!
                evalFppTwoPhase(lanQ, lx, ly, lz,
                        Q_LAN_IDLE, -0.48F, -0.20F, -0.84F,
                        Q_LAN_BACK, -0.68F, -0.34F, -0.78F,
                        alpha, wEnd, sEnd, hEnd, lanQ, outPos);
            }
            lx = outPos[0];
            ly = outPos[1];
            lz = outPos[2];
        }

        // Cancel Vanilla Off-Hand ItemInHandRenderer (-0.56, -0.52, -0.72) & ItemRenderer (-0.5) -> Pure Eye Space!
        poseStack.pushPose();
        poseStack.translate(0.5F + 0.56F, 0.5F + 0.52F, 0.5F + 0.72F);
        poseStack.translate(lx, ly, lz);
        poseStack.mulPose(lanQ);
        poseStack.scale(lsc, lsc, lsc);
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        renderVariant(stack, transformType, poseStack, bufferSource, weaponLight, packedOverlay, Variant.LANTERN, boost);
        poseStack.popPose();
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
            float u = AbyssalMotionEvaluator.easeOutExpo((a - wEnd) / Math.max(0.01F, sEnd - wEnd));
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
            float u = AbyssalMotionEvaluator.easeOutExpo((a - wEnd) / Math.max(0.01F, sEnd - wEnd));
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

    private static void renderKatanaStylePlayerArm(PoseStack poseStack, MultiBufferSource bufferSource,
                                                   AbstractClientPlayer acp,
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

        Vector3f shoulderCam = new Vector3f(+0.60F, -0.78F, +0.06F);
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
        float fistOffX = slim ? (5.5F / 16.0F) : (6.0F / 16.0F);
        float fistOffY = slim ? (-11.0F / 16.0F) : (-10.5F / 16.0F);
        float armScaleXZ = 0.68F;
        float armScaleY = Mth.clamp((dist / (10.5F / 16.0F)) * 0.96F, armScaleXZ, 1.38F);

        poseStack.pushPose();
        poseStack.translate(gripCam.x, gripCam.y, gripCam.z);
        poseStack.mulPose(armQ);
        poseStack.scale(armScaleXZ, armScaleY, armScaleXZ);
        poseStack.translate(fistOffX, fistOffY, 0.0F);
        playerRenderer.renderRightHand(poseStack, bufferSource, packedLight, acp);
        poseStack.popPose();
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
        RenderType type = RenderType.entityTranslucent(GUI_ICON);
        VertexConsumer vc = ItemRenderer.getFoilBufferDirect(bufferSource, type, true, stack.hasFoil());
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
            RenderType glowType = RenderType.eyes(glowTex);
            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, glowType,
                    bufferSource.getBuffer(glowType), partialTick, LightTexture.FULL_BRIGHT, packedOverlay, tint);
        }
    }
}
