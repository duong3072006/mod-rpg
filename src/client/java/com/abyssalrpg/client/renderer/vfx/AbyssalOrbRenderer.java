package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.entity.vfx.AbyssalOrbEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

/**
 * Renders a Stunning 3D Spinning Crystalline Plasma Orb surrounded by
 * Counter-Rotating Gyroscopic Arcane Rune Halo Rings!
 */
public class AbyssalOrbRenderer extends EntityRenderer<AbyssalOrbEntity> {
    private static final Quaternionf SCRATCH_Q = new Quaternionf();

    public AbyssalOrbRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(AbyssalOrbEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        float age = entity.tickCount + partialTick;
        float size = entity.getOrbSize();
        float pulse = 1.0f + Mth.sin(age * 0.55f) * 0.12f;
        int rgb = entity.getColor();
        int cr = VfxRenderHelper.r(rgb), cg = VfxRenderHelper.g(rgb), cb = VfxRenderHelper.b(rgb);

        // 1. Inner White-Hot Spinning Crystal Core
        VertexConsumer beamGlow = buffers.getBuffer(VfxRenderHelper.EYES_BEAM);
        poseStack.pushPose();
        poseStack.mulPose(SCRATCH_Q.rotationY(age * (14f * Mth.DEG_TO_RAD)));
        poseStack.mulPose(SCRATCH_Q.rotationX(age * (9f * Mth.DEG_TO_RAD)));
        VfxRenderHelper.drawOctahedron(beamGlow, poseStack.last(), size * 0.46f * pulse,
                VfxRenderHelper.mixWhite(cr, 0.80f), VfxRenderHelper.mixWhite(cg, 0.80f), VfxRenderHelper.mixWhite(cb, 0.80f), 255);
        poseStack.popPose();

        // 2. Outer Counter-Rotating Translucent Plasma Shell
        VertexConsumer beamTrans = buffers.getBuffer(VfxRenderHelper.EMISSIVE_BEAM);
        poseStack.pushPose();
        poseStack.mulPose(SCRATCH_Q.rotationY(-age * (11f * Mth.DEG_TO_RAD)));
        poseStack.mulPose(SCRATCH_Q.rotationZ(age * (13f * Mth.DEG_TO_RAD)));
        VfxRenderHelper.drawOctahedron(beamTrans, poseStack.last(), size * 0.82f * pulse,
                cr, cg, cb, 195);
        poseStack.popPose();

        // 3. Two Orthogonal Gyroscopic Spinning Arcane Halo Rings!
        VertexConsumer ringGlow = buffers.getBuffer(VfxRenderHelper.EYES_MAGIC_CIRCLE);
        poseStack.pushPose();
        poseStack.mulPose(SCRATCH_Q.rotationX((35f + age * 10f) * Mth.DEG_TO_RAD));
        poseStack.mulPose(SCRATCH_Q.rotationY(age * (15f * Mth.DEG_TO_RAD)));
        VfxRenderHelper.drawHorizontalQuad(ringGlow, poseStack.last(), 0f, size * 1.45f,
                VfxRenderHelper.mixWhite(cr, 0.40f), VfxRenderHelper.mixWhite(cg, 0.40f), VfxRenderHelper.mixWhite(cb, 0.40f), 210);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.mulPose(SCRATCH_Q.rotationZ((-40f - age * 12f) * Mth.DEG_TO_RAD));
        poseStack.mulPose(SCRATCH_Q.rotationX((90f + age * 7f) * Mth.DEG_TO_RAD));
        VfxRenderHelper.drawHorizontalQuad(ringGlow, poseStack.last(), 0f, size * 1.25f,
                cr, cg, cb, 185);
        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(AbyssalOrbEntity entity) {
        return VfxRenderHelper.BEAM_TEX;
    }
}

