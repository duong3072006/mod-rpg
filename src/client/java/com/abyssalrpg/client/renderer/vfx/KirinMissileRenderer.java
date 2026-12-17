package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.entity.mythic.wezaemon.KirinMissileEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * Glowing Divine-Era Micro-Missile Warhead Renderer (`KirinMissileEntity`).
 */
public final class KirinMissileRenderer extends EntityRenderer<KirinMissileEntity> {
    private static final ResourceLocation TEX = AbyssalRpgMod.id("textures/vfx/beam.png");
    private static final RenderType RT = RenderType.entityTranslucentEmissive(TEX);

    public KirinMissileRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public ResourceLocation getTextureLocation(KirinMissileEntity entity) {
        return TEX;
    }

    @Override
    public void render(KirinMissileEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        Matrix4f m = poseStack.last().pose();
        VertexConsumer vc = buffer.getBuffer(RT);
        float s = 0.28F;
        vc.addVertex(m, -s, -s, 0.0F).setColor(66, 245, 255, 240).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, +s, -s, 0.0F).setColor(235, 252, 255, 255).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, +s, +s, 0.0F).setColor(66, 245, 255, 240).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, -s, +s, 0.0F).setColor(235, 252, 255, 255).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        poseStack.popPose();
    }
}
