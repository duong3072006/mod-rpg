package com.abyssalrpg.client.renderer;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.client.model.SpiritHydraArmorModel;
import com.abyssalrpg.item.SpiritHydraArmorItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoArmorRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * GeckoLib 4.8.3 `GeoArmorRenderer` cho Bộ Giáp Spirit Hydra — Abyssal Sovereign:
 * - `entityTranslucent`: hiển thị 2 mặt & độ bán trong suốt mượt cho Cổ Áo Vây Cao, mang mũ, áo choàng xẻ đôi và vạt trước chân.
 * - `HydraArmorEmissiveLayer` (`RenderType.entityTranslucentEmissive` + `LightTexture.FULL_BRIGHT`):
 *   phát sáng Xanh Ngọc Linh Hồn theo nhịp đập của Viên Tinh Thể ngực (`hydra_soul_core`) trên mắt mũ, tinh thể ngực,
 *   các vết nứt năng lượng hữu cơ ở sống gáy/bao tay/ống chân & đầu 3 móng vuốt chân.
 */
public final class SpiritHydraArmorRenderer extends GeoArmorRenderer<SpiritHydraArmorItem> {
    private static final ResourceLocation GLOW_TEXTURE =
            AbyssalRpgMod.id("textures/armor/spirit_hydra_armor_glowmask.png");
    private static final RenderType BASE_RENDER_TYPE = RenderType.entityTranslucent(SpiritHydraArmorModel.TEXTURE);
    private static final RenderType GLOW_RENDER_TYPE = RenderType.entityTranslucentEmissive(GLOW_TEXTURE);

    private final SpiritHydraArmorModel hydraModel;

    public SpiritHydraArmorRenderer() {
        this(new SpiritHydraArmorModel());
    }

    private SpiritHydraArmorRenderer(SpiritHydraArmorModel model) {
        super(model);
        this.hydraModel = model;
        this.addRenderLayer(new HydraArmorEmissiveLayer(this));
    }

    @Override
    public RenderType getRenderType(SpiritHydraArmorItem animatable, ResourceLocation texture,
            @Nullable MultiBufferSource bufferSource, float partialTick) {
        return SpiritHydraArmorModel.TEXTURE.equals(texture) ? BASE_RENDER_TYPE : RenderType.entityTranslucent(texture);
    }

    private final class HydraArmorEmissiveLayer extends GeoRenderLayer<SpiritHydraArmorItem> {
        HydraArmorEmissiveLayer(GeoRenderer<SpiritHydraArmorItem> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, SpiritHydraArmorItem animatable, BakedGeoModel bakedModel,
                @Nullable RenderType renderType, MultiBufferSource bufferSource,
                @Nullable VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
            Entity entity = SpiritHydraArmorRenderer.this.getCurrentEntity();
            float glow = Mth.clamp(SpiritHydraArmorRenderer.this.hydraModel.getCurrentHeartbeatPulse(entity), 0.0F, 1.0F);

            int a = Mth.clamp(Math.round(Mth.lerp(glow, 0xC6, 0xF8)), 0, 255);
            int r = Mth.clamp(Math.round(Mth.lerp(glow, 0xB8, 0xF0)), 0, 255);
            int g = Mth.clamp(Math.round(Mth.lerp(glow, 0xDC, 0xFF)), 0, 255);
            int b = Mth.clamp(Math.round(Mth.lerp(glow, 0xE6, 0xFF)), 0, 255);
            int argb = (a << 24) | (r << 16) | (g << 8) | b;

            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, GLOW_RENDER_TYPE,
                    bufferSource.getBuffer(GLOW_RENDER_TYPE), partialTick, LightTexture.FULL_BRIGHT, packedOverlay, argb);
        }
    }
}
