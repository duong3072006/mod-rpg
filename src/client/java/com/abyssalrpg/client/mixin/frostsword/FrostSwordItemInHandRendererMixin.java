package com.abyssalrpg.client.mixin.frostsword;

import com.abyssalrpg.client.weapon.cultivation.frostsword.FrostSwordClientState;
import com.abyssalrpg.util.SmoothAnimMath;
import com.abyssalrpg.weapon.cultivation.frostsword.FrostSwordRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Isolated First-Person Sword-Seal (`Kiếm Quyết`) Hand Animation & Sword Hiding Mixin for **Băng Hồn Cổ Kiếm**:
 * - Uses the **EXACT same First-Person arm model, thickness (`armScaleXZ = 0.68F`), dynamic length stretch
 *   (`armScaleY <= 1.38F`), off-screen shoulder anchor (`side * 0.60F, -0.78F, +0.06F`), and smooth retract**
 *   as **Damascus Katana** (`KatanaItemRenderer.renderFirstPersonPlayerArm`)!
 * - Renders a clean lower-right Sword-Control hand during flight/boost & 3-hit Telekinetic Slash sweeps,
 *   plus **BOTH hands** (`renderRightHand` + `renderLeftHand`) during **Vạn Kiếm Quy Tông**!
 * - Guarded by `FrostSwordClientState.setRenderingFirstPersonHand(true/false)` so 3rd-person poses never leak in.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class FrostSwordItemInHandRendererMixin {
    @Unique private static final Vector3f ABYSSAL_SHOULDER = new Vector3f();
    @Unique private static final Vector3f ABYSSAL_WRIST = new Vector3f();
    @Unique private static final Vector3f ABYSSAL_DELTA = new Vector3f();
    @Unique private static final Vector3f ABYSSAL_Y_ARM = new Vector3f();
    @Unique private static final Vector3f ABYSSAL_UP = new Vector3f();
    @Unique private static final Vector3f ABYSSAL_X_ARM = new Vector3f();
    @Unique private static final Vector3f ABYSSAL_Z_ARM = new Vector3f();
    @Unique private static final Matrix3f ABYSSAL_BASIS = new Matrix3f();
    @Unique private static final Quaternionf ABYSSAL_Q = new Quaternionf();

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void abyssalrpg$firstPersonSwordSealHand(AbstractClientPlayer player, float partialTicks,
                                                     float pitch, InteractionHand hand, float swingProgress,
                                                     ItemStack stack, float equippedProgress,
                                                     PoseStack poseStack, MultiBufferSource buffer,
                                                     int combinedLight, CallbackInfo ci) {
        if (!stack.is(FrostSwordRegistry.FROST_SOUL_SWORD)) return;
        if (!FrostSwordClientState.isSwordHiddenInHand(player.getId())) return;

        // Always hide duplicate sword in offhand when deployed
        if (hand == InteractionHand.OFF_HAND) {
            ci.cancel();
            return;
        }

        FrostSwordClientState.SyncedPlayerVisual vis = FrostSwordClientState.getVisual(player.getId());
        if (vis == null || player.isInvisible()) {
            ci.cancel();
            return;
        }
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer pr)) {
            ci.cancel();
            return;
        }

        float exactTime = player.tickCount + partialTicks;
        float boostBlend = SmoothAnimMath.smoothstep(Mth.lerp(partialTicks, vis.prevBoostBlend, vis.boostBlend));
        float comboBlend = SmoothAnimMath.smoothstep(Mth.lerp(partialTicks, vis.prevComboBlend, vis.comboBlend));
        float ultBlend = SmoothAnimMath.smoothstep(Mth.lerp(partialTicks, vis.prevUltBlend, vis.ultBlend));
        float breathY = Mth.sin(exactTime * 0.14F) * 0.009F;

        // Base poised Katana-scale right hand tucked cleanly in lower-right quadrant (clear of crosshair '+')
        float wx = Mth.lerp(boostBlend, +0.46F, +0.40F);
        float wy = Mth.lerp(boostBlend, -0.44F + breathY, -0.34F + breathY * 0.5F);
        float wz = Mth.lerp(boostBlend, -0.78F, -0.94F);
        float rightRetract = 0.0F;

        boolean renderLeftSealHand = false;
        float lx = -0.36F, ly = -0.34F, lz = -0.84F;
        float leftRetract = 1.0F;

        if (comboBlend > 0.01F && ultBlend < 0.20F) {
            float p = Mth.clamp(1.0F - ((vis.comboAnimTicks - partialTicks) / 16.0F), 0.0F, 1.0F);
            float sweep = SmoothAnimMath.easeInOutCubic(Mth.clamp(p / 0.72F, 0.0F, 1.0F));
            if (vis.comboStep == 1) {
                // Hit 1: Weighted Katana-style left -> right telekinetic command sweep + poise follow-through
                wx = Mth.lerp(comboBlend, wx, Mth.lerp(sweep, +0.10F, +0.58F));
                wy = Mth.lerp(comboBlend, wy, Mth.lerp(sweep, -0.36F, -0.30F));
                wz = Mth.lerp(comboBlend, wz, -0.84F);
            } else if (vis.comboStep == 2) {
                // Hit 2: Crisp diagonal upper-right -> lower-left reverse slash command
                wx = Mth.lerp(comboBlend, wx, Mth.lerp(sweep, +0.56F, +0.10F));
                wy = Mth.lerp(comboBlend, wy, Mth.lerp(sweep, -0.18F, -0.48F));
                wz = Mth.lerp(comboBlend, wz, -0.84F);
            } else {
                // Hit 3: Deliberate coil-back -> readable Katate-tsuki forward piercing thrust!
                float coil = SmoothAnimMath.easeInOutCubic(Mth.clamp(p / 0.30F, 0.0F, 1.0F));
                float lunge = SmoothAnimMath.easeInOutCubic(Mth.clamp((p - 0.30F) / 0.45F, 0.0F, 1.0F));
                float tx = Mth.lerp(lunge, +0.36F, +0.24F);
                float ty = Mth.lerp(lunge, -0.38F, -0.26F);
                float tz = Mth.lerp(lunge, Mth.lerp(coil, -0.78F, -0.58F), -1.14F);
                wx = Mth.lerp(comboBlend, wx, tx);
                wy = Mth.lerp(comboBlend, wy, ty);
                wz = Mth.lerp(comboBlend, wz, tz);
            }
        } else if (ultBlend > 0.01F) {
            // Left arm is serenely tucked behind the back (`vắt sau lưng`); right arm raises gracefully (`0..22`) then sweeps down (`84..94`)!
            float ut = vis.ultPhaseTicks + partialTicks;
            if (ut < 84.0F) {
                float raise = SmoothAnimMath.easeInOutCubic(Mth.clamp(ut / 22.0F, 0.0F, 1.0F));
                wx = Mth.lerp(ultBlend, wx, Mth.lerp(raise, +0.42F, +0.34F));
                wy = Mth.lerp(ultBlend, wy, Mth.lerp(raise, -0.34F, -0.06F) + breathY);
                wz = Mth.lerp(ultBlend, wz, Mth.lerp(raise, -0.80F, -0.88F));
            } else if (ut < 98.0F) {
                float flick = SmoothAnimMath.easeInOutCubic(Mth.clamp((ut - 84.0F) / 10.0F, 0.0F, 1.0F));
                wx = Mth.lerp(ultBlend, wx, Mth.lerp(flick, +0.34F, +0.40F));
                wy = Mth.lerp(ultBlend, wy, Mth.lerp(flick, -0.06F, -0.58F));
                wz = Mth.lerp(ultBlend, wz, Mth.lerp(flick, -0.88F, -0.82F));
            } else {
                float settle = SmoothAnimMath.easeInOutCubic(Mth.clamp((ut - 98.0F) / 10.0F, 0.0F, 1.0F));
                wx = Mth.lerp(ultBlend, wx, Mth.lerp(settle, +0.40F, +0.44F));
                wy = Mth.lerp(ultBlend, wy, Mth.lerp(settle, -0.58F, -0.44F) + breathY);
                wz = Mth.lerp(ultBlend, wz, -0.80F);
            }
        }

        // Render right hand using Katana's exact First-Person player arm model
        abyssalrpg$renderKatanaStyleArm(poseStack, buffer, pr, player, false, wx, wy, wz, combinedLight, rightRetract);
        if (renderLeftSealHand && leftRetract < 0.99F) {
            abyssalrpg$renderKatanaStyleArm(poseStack, buffer, pr, player, true, lx, ly, lz, combinedLight, leftRetract);
        }

        ci.cancel();
    }

    /**
     * Exact 1:1 mirror of `KatanaItemRenderer.renderFirstPersonPlayerArm` (zero-allocation):
     * - Shoulder anchored behind camera at `(side * 0.60F, -0.78F, +0.06F)` so the base NEVER detaches
     * - Full authentic Minecraft/Katana thickness (`armScaleXZ = 0.68F`) & smooth reach (`armScaleY <= 1.38F`)
     * - Full support for Classic 4px & Slim Alex 3px skins + outer sleeve layer!
     */
    @Unique
    private static void abyssalrpg$renderKatanaStyleArm(PoseStack poseStack, MultiBufferSource buffer,
                                                        PlayerRenderer pr, AbstractClientPlayer player,
                                                        boolean isLeftHand,
                                                        float wx, float wy, float wz,
                                                        int combinedLight, float retractFrac) {
        if (retractFrac >= 0.99F) {
            return;
        }
        float side = isLeftHand ? -1.0F : 1.0F;
        ABYSSAL_SHOULDER.set(side * 0.60F, -0.78F, +0.06F);
        ABYSSAL_WRIST.set(wx, wy, wz);
        ABYSSAL_DELTA.set(ABYSSAL_WRIST).sub(ABYSSAL_SHOULDER);
        float dist = ABYSSAL_DELTA.length();
        if (dist < 1e-4F) {
            return;
        }

        ABYSSAL_Y_ARM.set(ABYSSAL_DELTA).div(dist);
        float retract = Mth.clamp(retractFrac, 0.0F, 1.0F);
        if (retract > 0.001F) {
            ABYSSAL_WRIST.fma(-retract * 0.32F, ABYSSAL_Y_ARM);
        }

        if (Math.abs(ABYSSAL_Y_ARM.y) > 0.92F) {
            ABYSSAL_UP.set(0.0F, 0.0F, -1.0F);
        } else {
            ABYSSAL_UP.set(0.0F, 1.0F, 0.0F);
        }
        ABYSSAL_X_ARM.set(ABYSSAL_UP).cross(ABYSSAL_Y_ARM).normalize();
        ABYSSAL_Z_ARM.set(ABYSSAL_X_ARM).cross(ABYSSAL_Y_ARM).normalize();
        ABYSSAL_BASIS.setColumn(0, ABYSSAL_X_ARM)
                .setColumn(1, ABYSSAL_Y_ARM)
                .setColumn(2, ABYSSAL_Z_ARM)
                .getNormalizedRotation(ABYSSAL_Q);

        boolean slim = (player.getSkin().model() == PlayerSkin.Model.SLIM);
        float fistOffX = side * (slim ? (5.5F / 16.0F) : (6.0F / 16.0F));
        float fistOffY = slim ? (-11.0F / 16.0F) : (-10.5F / 16.0F);
        float armScaleXZ = 0.68F;
        float armScaleY = Mth.clamp((dist / (10.5F / 16.0F)) * 0.96F, armScaleXZ, 1.38F);

        poseStack.pushPose();
        poseStack.translate(ABYSSAL_WRIST.x, ABYSSAL_WRIST.y, ABYSSAL_WRIST.z);
        poseStack.mulPose(ABYSSAL_Q);
        poseStack.scale(armScaleXZ, armScaleY, armScaleXZ);
        poseStack.translate(fistOffX, fistOffY, 0.0F);
        FrostSwordClientState.setRenderingFirstPersonHand(true);
        try {
            if (isLeftHand) {
                pr.renderLeftHand(poseStack, buffer, combinedLight, player);
            } else {
                pr.renderRightHand(poseStack, buffer, combinedLight, player);
            }
        } finally {
            FrostSwordClientState.setRenderingFirstPersonHand(false);
        }
        poseStack.popPose();
    }
}
