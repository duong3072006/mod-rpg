package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.entity.vfx.ShockwaveRingEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Đã tắt hoàn toàn render vòng tròn phẳng mở rộng kiểu cũ của Boss
 * (chỉ giữ lại hệ thống Vòng Ma Pháp Trận 2D kiểu Fairy Tail).
 */
public class ShockwaveRingRenderer extends EntityRenderer<ShockwaveRingEntity> {
    public ShockwaveRingRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public boolean shouldRender(ShockwaveRingEntity entity, Frustum frustum, double x, double y, double z) {
        return false;
    }

    @Override
    public void render(ShockwaveRingEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        // Intentional no-op: plain expanding ground rings removed.
    }

    @Override
    public ResourceLocation getTextureLocation(ShockwaveRingEntity entity) {
        return VfxRenderHelper.SHOCKWAVE_TEX;
    }
}

