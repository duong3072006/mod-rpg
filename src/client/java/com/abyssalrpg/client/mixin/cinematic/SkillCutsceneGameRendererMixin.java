package com.abyssalrpg.client.mixin.cinematic;

import com.abyssalrpg.client.cinematic.SkillCutsceneDefinition.CameraFrame;
import com.abyssalrpg.client.cinematic.SkillCutsceneManager;
import com.abyssalrpg.client.entity.boss.wezaemon.WezaemonTenseiCamera;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Isolated Cinematic Camera Roll, Directional Shake, Dynamic FOV & First-Person Hand Suppression Mixin
 * (`GameRenderer`) for both Player Skill Cutscenes and Boss Ultimate Cutscenes.
 */
@Mixin(GameRenderer.class)
public abstract class SkillCutsceneGameRendererMixin {
    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void abyssalrpg$hideFirstPersonHandInCutscene(Camera camera, float partialTicks,
                                                          Matrix4f projectionMatrix, CallbackInfo ci) {
        if (SkillCutsceneManager.isDetachedCameraActive() || WezaemonTenseiCamera.isDetachedCameraActive()) {
            ci.cancel();
        }
    }

    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void abyssalrpg$suppressBobViewInCutscene(PoseStack poseStack, float partialTicks, CallbackInfo ci) {
        if (SkillCutsceneManager.isActive() || WezaemonTenseiCamera.isCameraOverrideActive()) {
            ci.cancel();
        }
    }

    @Inject(method = "bobHurt", at = @At("TAIL"))
    private void abyssalrpg$applyCutsceneRollAndShake(PoseStack poseStack, float partialTicks, CallbackInfo ci) {
        float roll, shakeIntensity, shakeDirX, shakeDirY, exactTime;
        if (SkillCutsceneManager.isActive()) {
            CameraFrame frame = SkillCutsceneManager.getLastFrame();
            roll = frame.roll;
            shakeIntensity = frame.shakeIntensity;
            shakeDirX = frame.shakeDirX;
            shakeDirY = frame.shakeDirY;
            exactTime = SkillCutsceneManager.getExactTime(partialTicks);
        } else if (WezaemonTenseiCamera.hasActiveCameraEffects()) {
            WezaemonTenseiCamera.BossCameraFrame frame = WezaemonTenseiCamera.getFrame();
            roll = frame.roll;
            shakeIntensity = frame.shakeIntensity;
            shakeDirX = frame.shakeDirX;
            shakeDirY = frame.shakeDirY;
            exactTime = WezaemonTenseiCamera.getExactTime(partialTicks);
        } else {
            return;
        }

        if (Math.abs(roll) > 0.02F) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(roll));
        }

        if (shakeIntensity > 0.01F) {
            float t = exactTime * 5.2F;
            float rollShake = Mth.sin(t * 2.1F) * shakeIntensity * 2.4F * shakeDirX;
            float pitchShake = Mth.cos(t * 2.7F) * shakeIntensity * 2.2F * shakeDirY;
            if (Math.abs(rollShake) > 0.001F) poseStack.mulPose(Axis.ZP.rotationDegrees(rollShake));
            if (Math.abs(pitchShake) > 0.001F) poseStack.mulPose(Axis.XP.rotationDegrees(pitchShake));
        }
    }

    @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    private double abyssalrpg$applyCutsceneFov(double original, Camera activeRenderInfo,
                                               float partialTicks, boolean useFOVSetting) {
        if (!useFOVSetting) return original;
        if (SkillCutsceneManager.isActive()) {
            double fov = SkillCutsceneManager.getLastFrame().fovDeg;
            return fov > 10.0 ? fov : original;
        }
        if (WezaemonTenseiCamera.hasActiveCameraEffects()) {
            double fov = WezaemonTenseiCamera.getFrame().fovDeg;
            return fov > 10.0 ? fov : original;
        }
        return original;
    }
}
