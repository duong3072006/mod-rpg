package com.abyssalrpg.client.weapon.cultivation.frostsword;

import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/**
 * Renders the **1.85x Enlarged Băng Hồn Cổ Kiếm** flat directly underneath the player's soles (`Y + 0.08` below boots)
 * during **Ngự Kiếm Phi Hành (`Sword Soaring Flight`)**, inheriting exact `PlayerRenderer` banking roll & pitch
 * so both boots stay mathematically locked onto the broad blade face with ZERO foot clipping or drift!
 */
public final class FrostSwordRideFeatureRenderer
        extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    public FrostSwordRideFeatureRenderer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight,
                       AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (player.isInvisible()) return;
        FrostSwordClientState.SyncedPlayerVisual vis = FrostSwordClientState.getVisual(player.getId());
        if (vis == null) return;

        // Only render under-foot sword while flying or smoothly spiraling back to hand right after stopping!
        // Once flying == false AND mountBlend decays cleanly to 0 (<= 0.02F), the sword vanishes 100% under feet!
        float mountBlend = Mth.lerp(partialTick, vis.prevMountBlend, vis.mountBlend);
        if (mountBlend <= 0.02F) return;

        float boostBlend = Mth.lerp(partialTick, vis.prevBoostBlend, vis.boostBlend);

        poseStack.pushPose();
        // 1. Anchor right beneath both soles (`PlayerModel` soles at Y = +1.50; sword rides at Y + 0.08 below soles!)
        float smooth = SmoothAnimMath.smoothstep(mountBlend);

        // During 8-tick Mount/Dismount, sword spirals smoothly between right hand and beneath soles!
        float spiralAngleDeg = (1.0F - smooth) * (vis.flying ? 320.0F : -260.0F);
        float handToFootX = (1.0F - smooth) * -0.45F;
        float handToFootY = Mth.lerp(smooth, 0.72F, 1.50F + 0.08F);
        float handToFootZ = (1.0F - smooth) * -0.25F;

        poseStack.translate(handToFootX, handToFootY, handToFootZ);
        poseStack.mulPose(Axis.YP.rotationDegrees(spiralAngleDeg));

        // 2 & 3: Đã xóa vòng phép thuật dưới kiếm bay & vòng rune tăng tốc.

        // 4. Orient 1.85x Sword FLAT HORIZONTAL pointing FORWARD (-Z in PlayerModel space) with broad face UP!
        //    Verified right-hand rule: RX(-90) maps GeckoLib +Y -> -Z (forward), RY(90) maps GeckoLib +X (broad face) -> +Y (flat)!
        float swordScale = Mth.lerp(smooth, 1.05F, 1.85F);
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
        poseStack.scale(swordScale, swordScale, swordScale);
        // Center mid-blade directly under both soles so pommel sits behind heels & gleaming tip extends in front!
        poseStack.translate(0.0F, -0.58F, 0.0F);

        FrostSoulSwordGeoRenderer.renderWorldSwordDirect(
                poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY,
                false, 1.0F, 0.45F + boostBlend * 0.55F
        );

        poseStack.popPose();
    }
}
