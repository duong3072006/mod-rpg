package com.abyssalrpg.client.weapon.cultivation.frostsword;

import com.abyssalrpg.weapon.cultivation.frostsword.GuardFrostSwordEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Zero-Allocation Renderer for **Kiếm Hoàn Hộ Thể (`GuardFrostSwordEntity`)**:
 * Renders each of the 3 orbiting phantom Frost Swords at `0.85x` translucent ice-blue tint!
 */
public final class GuardFrostSwordRenderer extends EntityRenderer<GuardFrostSwordEntity> {
    private static final Vector3f SCRATCH_Y = new Vector3f();
    private static final Vector3f SCRATCH_REF = new Vector3f();
    private static final Vector3f SCRATCH_X = new Vector3f();
    private static final Vector3f SCRATCH_Z = new Vector3f();
    private static final Matrix3f SCRATCH_MAT = new Matrix3f();
    private static final Quaternionf SCRATCH_Q = new Quaternionf();

    public GuardFrostSwordRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.0F;
    }

    @Override
    public boolean shouldRender(GuardFrostSwordEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        return frustum.isVisible(entity.getBoundingBoxForCulling().inflate(1.6));
    }

    @Override
    public void render(GuardFrostSwordEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        float dx = Mth.lerp(partialTick, entity.getPrevDirX(), entity.getDirX());
        float dy = Mth.lerp(partialTick, entity.getPrevDirY(), entity.getDirY());
        float dz = Mth.lerp(partialTick, entity.getPrevDirZ(), entity.getDirZ());
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-4F) {
            dx = 0.0F; dy = 1.0F; dz = 0.0F;
        } else {
            dx /= len; dy /= len; dz /= len;
        }

        SCRATCH_Y.set(dx, dy, dz);
        if (Math.abs(dy) > 0.94F) {
            SCRATCH_REF.set(1.0F, 0.0F, 0.0F);
        } else {
            SCRATCH_REF.set(0.0F, 1.0F, 0.0F);
        }
        SCRATCH_X.set(SCRATCH_REF).cross(SCRATCH_Y).normalize();
        SCRATCH_Z.set(SCRATCH_X).cross(SCRATCH_Y).normalize();
        SCRATCH_MAT.setColumn(0, SCRATCH_X).setColumn(1, SCRATCH_Y).setColumn(2, SCRATCH_Z);
        SCRATCH_MAT.getNormalizedRotation(SCRATCH_Q);

        float exactTime = entity.tickCount + partialTick;
        float spawnIn = Mth.clamp(exactTime / 4.0F, 0.0F, 1.0F);

        poseStack.pushPose();
        poseStack.mulPose(SCRATCH_Q);
        if (entity.getMode() == GuardFrostSwordEntity.MODE_ORBIT) {
            poseStack.mulPose(Axis.YP.rotationDegrees(exactTime * 3.0F + entity.getSlotIndex() * 120.0F));
        }
        float scale = 0.85F * spawnIn;
        poseStack.scale(scale, scale, scale);
        poseStack.translate(0.0F, -0.45F, 0.0F);

        FrostSoulSwordGeoRenderer.renderWorldSwordDirect(
                poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY,
                true, 0.78F * spawnIn, 0.75F
        );
        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(GuardFrostSwordEntity entity) {
        return FrostSoulSwordGeoModel.TEXTURE;
    }
}
