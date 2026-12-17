package com.abyssalrpg.client.renderer;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.client.model.WezaemonGeoModel;
import com.abyssalrpg.entity.mythic.WezaemonBossEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib 4.8.3 GeoEntityRenderer for **Wezaemon the Tombguard** (`wezaemon_boss.geo.json`)
 * with emissive cyan eyes, chest core, and blade highlight (`wezaemon_boss_glowmask.png`).
 */
public final class WezaemonGeoRenderer extends GeoEntityRenderer<WezaemonBossEntity> {
    private static final ResourceLocation BASE_TEX = AbyssalRpgMod.id("textures/entity/wezaemon_boss.png");
    private static final ResourceLocation GLOW_TEX = AbyssalRpgMod.id("textures/entity/wezaemon_boss_glowmask.png");
    private static final RenderType BASE_RT = RenderType.entityCutoutNoCull(BASE_TEX);
    private static final RenderType GLOW_RT = RenderType.entityTranslucentEmissive(GLOW_TEX);

    public WezaemonGeoRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new WezaemonGeoModel());
        this.shadowRadius = 0.65F;
        this.addRenderLayer(new WezaemonGlowLayer(this));
    }

    @Override
    public RenderType getRenderType(WezaemonBossEntity animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return BASE_TEX.equals(texture) ? BASE_RT : RenderType.entityCutoutNoCull(texture);
    }

    @Override
    public void render(WezaemonBossEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        if (entity.isMergedIntoKirin() || entity.getWezaemonState().isMergedIntoKirin()) {
            return;
        }
        poseStack.pushPose();
        float sc = WezaemonBossEntity.RENDER_SCALE;
        poseStack.scale(sc, sc, sc);
        super.render(entity, Mth.wrapDegrees(entityYaw), partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();
    }

    private static final class WezaemonGlowLayer extends AutoGlowingGeoLayer<WezaemonBossEntity> {
        WezaemonGlowLayer(GeoRenderer<WezaemonBossEntity> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, WezaemonBossEntity animatable, BakedGeoModel bakedModel,
                           @Nullable RenderType renderType, MultiBufferSource bufferSource, @Nullable VertexConsumer buffer,
                           float partialTick, int packedLight, int packedOverlay) {
            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, GLOW_RT,
                    bufferSource.getBuffer(GLOW_RT), partialTick, LightTexture.FULL_BRIGHT, packedOverlay, 0xFFFFFFFF);
        }
    }
}
