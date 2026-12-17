package com.abyssalrpg.client.mixin.frostsword;

import com.abyssalrpg.client.weapon.cultivation.frostsword.FrostSwordClientState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Isolated Camera Bank-Roll & Grand Impact Screen-Shake Mixin for **Băng Hồn Cổ Kiếm**:
 *  - Gentle dynamic camera horizon tilt (`±4.8°`) while Sword Soaring!
 *  - Crisp screen-shake impulse when **Đại Kiếm Quy Tông** slams within `16` blocks!
 */
@Mixin(GameRenderer.class)
public abstract class FrostSwordCameraMixin {
    @Shadow @Final Minecraft minecraft;

    @Inject(method = "bobHurt", at = @At("TAIL"))
    private void abyssalrpg$frostSwordCameraEffects(PoseStack poseStack, float partialTicks, CallbackInfo ci) {
        if (this.minecraft.player == null) return;

        // 1. Dynamic subtle flight bank roll in First-Person
        if (this.minecraft.options.getCameraType().isFirstPerson()) {
            float bank = FrostSwordClientState.getLocalCameraBankRollDeg(partialTicks);
            if (Math.abs(bank) > 0.02F) {
                poseStack.mulPose(Axis.ZP.rotationDegrees(bank));
            }
        }

        // 2. Smooth decaying impact shake for Đại Kiếm Quy Tông within 16 blocks
        float shake = FrostSwordClientState.getShakeAmount(partialTicks);
        if (shake > 0.01F) {
            float t = (FrostSwordClientState.getClientTick() + partialTicks) * 2.8F;
            poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.sin(t * 1.9F) * shake * 2.2F));
            poseStack.mulPose(Axis.XP.rotationDegrees(Mth.cos(t * 2.3F) * shake * 1.4F));
        }
    }
}
