package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.entity.vfx.LaserBeamEntity;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Renders a Continuous 3D Volumetric Dragon-Breath / Soul-Annihilation Laser Beam:
 * Rotating plasma outer sheath + white-hot core + muzzle arcane sigil + impact blast flare!
 */
public class LaserBeamRenderer extends EntityRenderer<LaserBeamEntity> {
    private static final Vector3f UP_AXIS = new Vector3f(0f, 1f, 0f);
    private static final Vector3f SCRATCH_DIR = new Vector3f();
    private static final Quaternionf SCRATCH_ALIGN = new Quaternionf();
    private static final Quaternionf SCRATCH_Q = new Quaternionf();

    public LaserBeamRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public boolean shouldRender(LaserBeamEntity entity, Frustum frustum, double x, double y, double z) {
        Vec3 start = entity.position();
        Vec3 end = entity.getEndPos();
        double pad = Math.max(1.5, entity.getBeamRadius() * 2.8 + 1.0);
        AABB bounds = new AABB(
                Math.min(start.x, end.x) - pad, Math.min(start.y, end.y) - pad, Math.min(start.z, end.z) - pad,
                Math.max(start.x, end.x) + pad, Math.max(start.y, end.y) + pad, Math.max(start.z, end.z) + pad
        );
        return frustum.isVisible(bounds);
    }

    @Override
    public void render(LaserBeamEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        double sx = SmoothAnimMath.lerp(partialTick, entity.xo, entity.getX());
        double sy = SmoothAnimMath.lerp(partialTick, entity.yo, entity.getY());
        double sz = SmoothAnimMath.lerp(partialTick, entity.zo, entity.getZ());
        Vec3 end = entity.getEndPos();
        double dx = end.x - sx;
        double dy = end.y - sy;
        double dz = end.z - sz;
        float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 0.05f) return;

        float age = entity.tickCount + partialTick;
        float maxLife = Math.max(4f, entity.getMaxLife());
        float envIn = SmoothAnimMath.smoothstep(Mth.clamp(age / 3.0f, 0f, 1f));
        float envOut = SmoothAnimMath.smoothstep(Mth.clamp((maxLife - age) / 4.5f, 0f, 1f));
        float envelope = Math.min(envIn, envOut);
        if (envelope <= 0.01f) return;

        float pulse = 1.0f + Mth.sin(age * 1.4f) * 0.14f;
        float radius = entity.getBeamRadius() * envelope * pulse;
        int rgb = entity.getColor();
        int cr = VfxRenderHelper.r(rgb), cg = VfxRenderHelper.g(rgb), cb = VfxRenderHelper.b(rgb);
        float scroll = -age * 0.35f;

        float invLen = 1.0f / length;
        SCRATCH_DIR.set((float) dx * invLen, (float) dy * invLen, (float) dz * invLen);
        SCRATCH_ALIGN.rotationTo(UP_AXIS, SCRATCH_DIR);

        poseStack.pushPose();
        poseStack.mulPose(SCRATCH_ALIGN);

        // 1. Muzzle Casting Arcane Magic Circle right in front of the Boss's jaw!
        VertexConsumer sigilGlow = buffers.getBuffer(VfxRenderHelper.EYES_MAGIC_CIRCLE);
        poseStack.pushPose();
        poseStack.mulPose(SCRATCH_Q.rotationY(age * (18f * Mth.DEG_TO_RAD)));
        VfxRenderHelper.drawHorizontalQuad(sigilGlow, poseStack.last(), 0.15f, radius * 2.6f,
                VfxRenderHelper.mixWhite(cr, 0.55f), VfxRenderHelper.mixWhite(cg, 0.55f), VfxRenderHelper.mixWhite(cb, 0.55f),
                (int) (envelope * 235));
        poseStack.popPose();

        // 2. Outer Rotating Colored Plasma Sheath (10-sided volumetric cylinder)
        VertexConsumer beamTrans = buffers.getBuffer(VfxRenderHelper.EMISSIVE_BEAM);
        poseStack.pushPose();
        poseStack.mulPose(SCRATCH_Q.rotationY(age * (20f * Mth.DEG_TO_RAD)));
        VfxRenderHelper.drawCylinder(beamTrans, poseStack.last(), 10,
                0f, radius * 1.15f, length, radius * 1.35f,
                scroll, scroll + length * 0.28f, cr, cg, cb, (int) (envelope * 205));
        poseStack.popPose();

        // 3. Counter-Rotating Mid Spiral Halo
        VertexConsumer beamGlow = buffers.getBuffer(VfxRenderHelper.EYES_BEAM);
        poseStack.pushPose();
        poseStack.mulPose(SCRATCH_Q.rotationY(-age * (30f * Mth.DEG_TO_RAD)));
        VfxRenderHelper.drawCylinder(beamGlow, poseStack.last(), 8,
                0f, radius * 0.85f, length, radius * 0.95f,
                scroll * 1.4f, scroll * 1.4f + length * 0.34f,
                VfxRenderHelper.mixWhite(cr, 0.35f), VfxRenderHelper.mixWhite(cg, 0.35f), VfxRenderHelper.mixWhite(cb, 0.35f),
                (int) (envelope * 195));
        poseStack.popPose();

        // 4. Inner Blinding White-Hot Laser Core!
        poseStack.pushPose();
        poseStack.mulPose(SCRATCH_Q.rotationY(age * (38f * Mth.DEG_TO_RAD)));
        VfxRenderHelper.drawCylinder(beamGlow, poseStack.last(), 6,
                0f, radius * 0.45f, length, radius * 0.45f,
                scroll * 2.0f, scroll * 2.0f + length * 0.40f,
                VfxRenderHelper.mixWhite(cr, 0.85f), VfxRenderHelper.mixWhite(cg, 0.85f), VfxRenderHelper.mixWhite(cb, 0.85f),
                (int) (envelope * 255));
        poseStack.popPose();

        // 5. Impact Energy Core Flare at beam endpoint!
        poseStack.pushPose();
        poseStack.translate(0f, length, 0f);
        poseStack.mulPose(SCRATCH_Q.rotationY(age * (22f * Mth.DEG_TO_RAD)));
        poseStack.mulPose(SCRATCH_Q.rotationX(age * (16f * Mth.DEG_TO_RAD)));
        VfxRenderHelper.drawOctahedron(beamGlow, poseStack.last(), radius * 1.65f,
                VfxRenderHelper.mixWhite(cr, 0.70f), VfxRenderHelper.mixWhite(cg, 0.70f), VfxRenderHelper.mixWhite(cb, 0.70f),
                (int) (envelope * 235));
        poseStack.popPose();

        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(LaserBeamEntity entity) {
        return VfxRenderHelper.BEAM_TEX;
    }
}

