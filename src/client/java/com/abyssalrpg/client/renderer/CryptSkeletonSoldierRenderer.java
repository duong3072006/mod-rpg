package com.abyssalrpg.client.renderer;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.client.model.CryptSkeletonSoldierGeoModel;
import com.abyssalrpg.entity.mob.CryptSkeletonSoldierEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib 4.8.3 Client Renderer for Lính Xương Cổ Mộ ({@code abyssalrpg:crypt_skeleton_soldier}).
 */
public class CryptSkeletonSoldierRenderer extends GeoEntityRenderer<CryptSkeletonSoldierEntity> {
    private static final ResourceLocation EMISSIVE_TEXTURE =
            AbyssalRpgMod.id("textures/entity/crypt_skeleton_soldier_emissive.png");
    private static final RenderType EMISSIVE_RENDER_TYPE =
            RenderType.entityTranslucentEmissive(EMISSIVE_TEXTURE);

    public CryptSkeletonSoldierRenderer(EntityRendererProvider.Context context) {
        super(context, new CryptSkeletonSoldierGeoModel());
        this.shadowRadius = 0.45f;
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this) {
            @Override
            public void render(
                    PoseStack poseStack,
                    CryptSkeletonSoldierEntity animatable,
                    BakedGeoModel bakedModel,
                    @Nullable RenderType renderType,
                    MultiBufferSource bufferSource,
                    @Nullable VertexConsumer buffer,
                    float partialTick,
                    int packedLight,
                    int packedOverlay
            ) {
                if (animatable.deathTime >= 10) {
                    return;
                }
                getRenderer().reRender(
                        bakedModel, poseStack, bufferSource, animatable, EMISSIVE_RENDER_TYPE,
                        bufferSource.getBuffer(EMISSIVE_RENDER_TYPE), partialTick,
                        LightTexture.FULL_BRIGHT, packedOverlay, 0xFFFFFFFF
                );
            }
        });
    }

    @Override
    public RenderType getRenderType(
            CryptSkeletonSoldierEntity animatable,
            ResourceLocation texture,
            @Nullable MultiBufferSource bufferSource,
            float partialTick
    ) {
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override
    protected float getDeathMaxRotation(CryptSkeletonSoldierEntity animatable) {
        return 0.0f;
    }
}
