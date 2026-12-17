package com.abyssalrpg.client.renderer;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.client.model.KirinGolemGeoModel;
import com.abyssalrpg.entity.mythic.KirinGolemEntity;
import com.abyssalrpg.entity.mythic.wezaemon.WezaemonState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib 4.8.3 GeoEntityRenderer for **Kirin (Divine-Era Golem)** across both canon forms
 * (Warhorse ~5m and Heavy Bipedal Mecha ~6.5m) with emissive cyan/violet glowmask!
 */
public final class KirinGolemGeoRenderer extends GeoEntityRenderer<KirinGolemEntity> {
    private static final ResourceLocation STEED_TEX = AbyssalRpgMod.id("textures/entity/kirin_steed.png");
    private static final ResourceLocation STEED_GLOW_TEX = AbyssalRpgMod.id("textures/entity/kirin_steed_glowmask.png");
    private static final ResourceLocation BASE_TEX = AbyssalRpgMod.id("textures/entity/kirin_golem.png");
    private static final ResourceLocation GLOW_TEX = AbyssalRpgMod.id("textures/entity/kirin_golem_glowmask.png");
    private static final RenderType STEED_RT = RenderType.entityCutoutNoCull(STEED_TEX);
    private static final RenderType STEED_GLOW_RT = RenderType.entityTranslucentEmissive(STEED_GLOW_TEX);
    private static final RenderType BASE_RT = RenderType.entityCutoutNoCull(BASE_TEX);
    private static final RenderType GLOW_RT = RenderType.entityTranslucentEmissive(GLOW_TEX);

    public KirinGolemGeoRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new KirinGolemGeoModel());
        this.shadowRadius = 1.45F;
        this.addRenderLayer(new KirinGlowLayer(this));
    }

    @Override
    public RenderType getRenderType(KirinGolemEntity animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        if (STEED_TEX.equals(texture)) return STEED_RT;
        return BASE_TEX.equals(texture) ? BASE_RT : RenderType.entityCutoutNoCull(texture);
    }

    @Override
    public boolean shouldRender(KirinGolemEntity entity, Frustum camera, double camX, double camY, double camZ) {
        return super.shouldRender(entity, camera, camX, camY, camZ)
                || camera.isVisible(entity.getBoundingBoxForCulling());
    }

    @Override
    public void render(KirinGolemEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        WezaemonState state = entity.getWezaemonState();
        float sc = (state == WezaemonState.PHASE2B_BIPEDAL_MECHA) ? 1.25F : 1.40F; // ~5m Warhorse / ~6.5m Mecha
        this.shadowRadius = (state == WezaemonState.PHASE2B_BIPEDAL_MECHA) ? 1.85F : 1.45F;

        poseStack.pushPose();
        poseStack.scale(sc, sc, sc);
        super.render(entity, Mth.wrapDegrees(entityYaw), partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();
    }

    private static final class KirinGlowLayer extends AutoGlowingGeoLayer<KirinGolemEntity> {
        KirinGlowLayer(GeoRenderer<KirinGolemEntity> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, KirinGolemEntity animatable, BakedGeoModel bakedModel,
                           @Nullable RenderType renderType, MultiBufferSource bufferSource, @Nullable VertexConsumer buffer,
                           float partialTick, int packedLight, int packedOverlay) {
            RenderType glowRt = (animatable.getWezaemonState() == WezaemonState.PHASE2_KIRIN_STEED)
                    ? STEED_GLOW_RT : GLOW_RT;
            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, glowRt,
                    bufferSource.getBuffer(glowRt), partialTick, LightTexture.FULL_BRIGHT, packedOverlay, 0xFFFFFFFF);
        }
    }
}
