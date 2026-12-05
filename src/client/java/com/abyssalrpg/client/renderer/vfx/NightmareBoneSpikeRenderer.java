package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.entity.mythic.nightmare.NightmareBoneSpikeEntity;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

/**
 * Renderer 3D hình chóp gai xương / hắc diện thạch nhọn cho {@link NightmareBoneSpikeEntity}
 * (dùng chung cho Bone Spike Eruption, Bone Cage, Spike Storm và Ultimate Nightmare Descent).
 */
public final class NightmareBoneSpikeRenderer extends EntityRenderer<NightmareBoneSpikeEntity> {
    private static final Quaternionf SCRATCH_Q = new Quaternionf();

    public NightmareBoneSpikeRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.45f;
    }

    @Override
    public boolean shouldRender(NightmareBoneSpikeEntity entity, Frustum frustum, double x, double y, double z) {
        double r = Math.max(1.2, entity.getSpikeRadius() + 0.8);
        double h = Math.max(2.0, entity.getSpikeHeight() + 0.8);
        return frustum.isVisible(entity.getBoundingBoxForCulling().inflate(r, 0.5, r).expandTowards(0.0, h, 0.0));
    }

    @Override
    public void render(NightmareBoneSpikeEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        float emerge = entity.getEmergeFraction(partialTick);
        float h = entity.getSpikeHeight() * emerge;
        float r = entity.getSpikeRadius();
        if (h < 0.08f) return;

        boolean enraged = entity.isEnraged();
        boolean cage = entity.isCageMode();

        int outerRgb = cage ? 0xD2C6B2 : (enraged ? 0x3A1216 : 0x261E24);
        int coreRgb = enraged ? 0xFF3A1A : 0xD91628;
        float smoothYaw = SmoothAnimMath.rotLerp(partialTick, entity.yRotO, entity.getYRot());

        poseStack.pushPose();
        poseStack.mulPose(SCRATCH_Q.rotationY(smoothYaw * Mth.DEG_TO_RAD));

        // Vỏ gai xương chóp lục giác nhọn
        VertexConsumer outerVc = buffers.getBuffer(VfxRenderHelper.EMISSIVE_BEAM);
        VfxRenderHelper.drawCylinder(outerVc, poseStack.last(), 6,
                0.0f, r, h, 0.04f,
                0.0f, 1.0f,
                VfxRenderHelper.r(outerRgb), VfxRenderHelper.g(outerRgb), VfxRenderHelper.b(outerRgb), 240);

        // Vòng sáng khe nứt đỏ ở gốc gai
        VertexConsumer glowVc = buffers.getBuffer(VfxRenderHelper.EYES_SHOCKWAVE);
        VfxRenderHelper.drawCylinder(glowVc, poseStack.last(), 6,
                0.0f, r * 1.05f, h * 0.48f, r * 0.35f,
                0.0f, 1.0f,
                VfxRenderHelper.r(coreRgb), VfxRenderHelper.g(coreRgb), VfxRenderHelper.b(coreRgb),
                enraged ? 215 : 150);

        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(NightmareBoneSpikeEntity entity) {
        return VfxRenderHelper.BEAM_TEX;
    }
}

