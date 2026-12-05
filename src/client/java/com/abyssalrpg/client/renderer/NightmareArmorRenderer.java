package com.abyssalrpg.client.renderer;

import com.abyssalrpg.client.model.NightmareArmorModel;
import com.abyssalrpg.item.NightmareArmorItem;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.renderer.GeoArmorRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib 4.8.3 `GeoArmorRenderer` cho Bộ Giáp Nightmare Knight v6 (Sleek Abyssal Black-Blood):
 * - `entityCutoutNoCull`: hiển thị 2 mặt sắc nét cho đôi cánh dơi đỏ rách, áo choàng toàn lưng & khố trước.
 * - `AutoGlowingGeoLayer`: phát sáng fullbright theo `textures/armor/nightmare_armor_glowmask.png` cho:
 *   lõi trái tim **Nightmare Core** trước ngực, **2 viên ngọc ở vai** (+ 2 chốt ruby ngực),
 *   và các **đường khắc cổ ngữ (Runes) màu đỏ rực loang quầng đỏ thẫm (`#7A121B`)** trên lưng mũ, giáp vai & cẳng tay.
 */
public final class NightmareArmorRenderer extends GeoArmorRenderer<NightmareArmorItem> {
    private static final RenderType BASE_RENDER_TYPE = RenderType.entityCutoutNoCull(NightmareArmorModel.TEXTURE);

    public NightmareArmorRenderer() {
        super(new NightmareArmorModel());
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public RenderType getRenderType(NightmareArmorItem animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return NightmareArmorModel.TEXTURE.equals(texture) ? BASE_RENDER_TYPE : RenderType.entityCutoutNoCull(texture);
    }
}
