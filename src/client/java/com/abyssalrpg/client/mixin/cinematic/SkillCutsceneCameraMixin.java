package com.abyssalrpg.client.mixin.cinematic;

import com.abyssalrpg.client.cinematic.SkillCutsceneDefinition.CameraFrame;
import com.abyssalrpg.client.cinematic.SkillCutsceneManager;
import com.abyssalrpg.client.entity.boss.wezaemon.WezaemonTenseiCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Isolated Cinematic Camera Override Mixin (`Camera.setup`):
 * - Evaluates active cutscene camera position, yaw/pitch, and terrain collision pullback smoothly at 60+ FPS.
 * - Supports both Player Ultimate Cutscenes (`SkillCutsceneManager`) and Boss Ultimate Cutscenes (`WezaemonTenseiCutscene`).
 * - Sets `Camera.detached` during the cutscene so the player's full 3D model renders cleanly even from
 *   First-Person without ever mutating `options.cameraType` (guaranteed 100% safe restoration!).
 */
@Mixin(Camera.class)
public abstract class SkillCutsceneCameraMixin {
    @Shadow private boolean detached;

    @Shadow protected abstract void setRotation(float yRot, float xRot);
    @Shadow protected abstract void setPosition(double x, double y, double z);
    @Shadow public abstract Vec3 getPosition();
    @Shadow public abstract float getYRot();
    @Shadow public abstract float getXRot();

    @Inject(method = "setup", at = @At("TAIL"))
    private void abyssalrpg$applySkillCutsceneCamera(BlockGetter level, Entity entity,
                                                     boolean detached, boolean thirdPersonReverse,
                                                     float partialTick, CallbackInfo ci) {
        if (SkillCutsceneManager.isActive()) {
            Vec3 basePos = this.getPosition();
            if (SkillCutsceneManager.evaluateCamera(
                    level, entity,
                    basePos.x, basePos.y, basePos.z,
                    this.getYRot(), this.getXRot(), this.detached,
                    partialTick)) {
                CameraFrame frame = SkillCutsceneManager.getLastFrame();
                this.detached = frame.forceDetached;
                this.setRotation(frame.yaw, frame.pitch);
                this.setPosition(frame.x, frame.y, frame.z);
            }
            return;
        }

        if (WezaemonTenseiCamera.isActive() || WezaemonTenseiCamera.hasActiveCameraEffects()) {
            Vec3 basePos = this.getPosition();
            if (WezaemonTenseiCamera.evaluateCamera(
                    level, entity,
                    basePos.x, basePos.y, basePos.z,
                    this.getYRot(), this.getXRot(), this.detached,
                    partialTick)) {
                WezaemonTenseiCamera.BossCameraFrame frame = WezaemonTenseiCamera.getFrame();
                this.detached = frame.forceDetached;
                this.setRotation(frame.yaw, frame.pitch);
                this.setPosition(frame.x, frame.y, frame.z);
            }
        }
    }
}
