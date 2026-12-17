package com.abyssalrpg.client.renderer;

import com.abyssalrpg.client.model.MumeiGeoModel;
import com.abyssalrpg.item.MumeiItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib 3D Item Renderer for Wezaemon's Legendary Oversized Nodachi **Mumei** (`abyssalrpg:mumei`).
 */
public final class MumeiGeoRenderer extends GeoItemRenderer<MumeiItem> {
    public MumeiGeoRenderer() {
        super(new MumeiGeoModel());
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext transformType, PoseStack poseStack,
                             MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        if (transformType == ItemDisplayContext.GUI) {
            poseStack.translate(0.5F, 0.5F, 0.5F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(-45.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
            poseStack.scale(0.48F, 0.48F, 0.48F);
            poseStack.translate(0.0F, -18.0F / 16.0F, 0.0F);
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            super.renderByItem(stack, transformType, poseStack, bufferSource, LightTexture.FULL_BRIGHT, packedOverlay);
        } else if (transformType.firstPerson()) {
            poseStack.translate(0.5F, 0.5F, 0.5F);
            poseStack.scale(0.74F, 0.84F, 0.74F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-14.0F));
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            super.renderByItem(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay);
        } else if (transformType == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                || transformType == ItemDisplayContext.THIRD_PERSON_LEFT_HAND) {
            poseStack.translate(0.5F, 0.5F, 0.5F);
            poseStack.scale(0.95F, 1.05F, 0.95F);
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            super.renderByItem(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay);
        } else {
            poseStack.translate(0.5F, 0.5F, 0.5F);
            poseStack.scale(0.52F, 0.52F, 0.52F);
            poseStack.translate(0.0F, -8.0F / 16.0F, 0.0F);
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            super.renderByItem(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay);
        }
        poseStack.popPose();
    }
}
