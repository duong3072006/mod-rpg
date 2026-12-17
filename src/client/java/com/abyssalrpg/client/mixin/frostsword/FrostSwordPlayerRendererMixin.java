package com.abyssalrpg.client.mixin.frostsword;

import com.abyssalrpg.client.weapon.cultivation.frostsword.FrostSwordClientState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Isolated Third-Person Flight Banking & Shift-Crouch Neutralization Mixin for **Băng Hồn Cổ Kiếm**:
 * - Applies smooth sub-tick `±24°` wing banking and flight pitch so the 1.85x sword under the soles
 *   inherits exact root transforms in 1:1 lockstep.
 * - Neutralizes vanilla Shift-crouch posture (`setModelProperties` + `getRenderOffset`) while riding
 *   the sword so holding Shift to descend NEVER bends the torso, splits the waist, or sinks boots into the blade!
 */
@Mixin(PlayerRenderer.class)
public abstract class FrostSwordPlayerRendererMixin {
    @Inject(method = "setModelProperties(Lnet/minecraft/client/player/AbstractClientPlayer;)V", at = @At("TAIL"))
    private void abyssalrpg$suppressCrouchWhileRidingSword(AbstractClientPlayer player, CallbackInfo ci) {
        if (FrostSwordClientState.isPlayerRidingVisually(player.getId())) {
            ((PlayerRenderer) (Object) this).getModel().crouching = false;
        }
    }

    @Inject(method = "getRenderOffset(Lnet/minecraft/client/player/AbstractClientPlayer;F)Lnet/minecraft/world/phys/Vec3;", at = @At("HEAD"), cancellable = true)
    private void abyssalrpg$cancelCrouchOffsetWhileRidingSword(AbstractClientPlayer player, float partialTick,
                                                               CallbackInfoReturnable<Vec3> cir) {
        if (FrostSwordClientState.isPlayerRidingVisually(player.getId())) {
            cir.setReturnValue(Vec3.ZERO);
        }
    }

    @Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("TAIL"))
    private void abyssalrpg$frostSwordFlightBanking(AbstractClientPlayer player, PoseStack poseStack,
                                                    float bob, float yBodyRot, float partialTick,
                                                    float scale, CallbackInfo ci) {
        FrostSwordClientState.SyncedPlayerVisual vis = FrostSwordClientState.getVisual(player.getId());
        if (vis == null) return;

        float mountBlend = Mth.lerp(partialTick, vis.prevMountBlend, vis.mountBlend);
        if (mountBlend > 0.01F) {
            float rollDeg = Mth.lerp(partialTick, vis.prevBankRoll, vis.bankRoll) * mountBlend;
            float pitchDeg = Mth.lerp(partialTick, vis.prevFlightPitch, vis.flightPitch) * mountBlend;

            // Gentle celestial levitation clearance (`+0.12b`) + smooth dynamic banking (`±24°`) + flight pitch
            poseStack.translate(0.0F, 0.12F * mountBlend, 0.0F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(rollDeg));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitchDeg));
        }
    }
}
