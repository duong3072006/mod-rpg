package com.abyssalrpg.client.entity.boss.wezaemon;

import com.abyssalrpg.entity.boss.wezaemon.WezaemonKirinEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib 4.8.3 Renderer for **Mechanical Warhorse Kirin** with selective `AutoGlowingGeoLayer`.
 */
public final class WezaemonKirinGeoRenderer extends GeoEntityRenderer<WezaemonKirinEntity> {
    public WezaemonKirinGeoRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new WezaemonKirinGeoModel());
        this.shadowRadius = 1.05F;
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public RenderType getRenderType(WezaemonKirinEntity animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }
}
