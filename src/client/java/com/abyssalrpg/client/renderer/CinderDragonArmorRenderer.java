package com.abyssalrpg.client.renderer;

import com.abyssalrpg.client.model.CinderDragonArmorModel;
import com.abyssalrpg.item.CinderDragonArmorItem;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.renderer.GeoArmorRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib 4.8.3 `GeoArmorRenderer` cho Bộ Giáp Cinder Dragon v5 (Volcanic Ash & Smoldering Embers):
 * - `entityCutoutNoCull`: hiển thị 2 mặt sắc nét cho đôi cánh rồng cắt rách răng cưa & hàng gai sống lưng.
 * - `AutoGlowingGeoLayer`: phát sáng fullbright theo `textures/armor/cinder_dragon_armor_glowmask.png` cho:
 *   khe dung nham trước ngực (+ ngọc lửa & khóa đai), 2 mắt rồng trên mũ, tinh thể lửa ở chóp đuôi,
 *   và các khe nứt than hồng mảnh (`#FF6A00`) loang viền đỏ sẫm chạy dọc giáp vai, cẳng tay và sau gáy mũ.
 * - Kế thừa đầy đủ xoay xương từ `HumanoidModel` sau `PlayerRendererMixin` & `HumanoidModelMixin`
 *   -> tương thích xoay liền khối 100% với `Dual Knife` thế 2 tầng, lướt 15 block & xoay 360°.
 */
public final class CinderDragonArmorRenderer extends GeoArmorRenderer<CinderDragonArmorItem> {
    private static final RenderType BASE_RENDER_TYPE = RenderType.entityCutoutNoCull(CinderDragonArmorModel.TEXTURE);

    public CinderDragonArmorRenderer() {
        super(new CinderDragonArmorModel());
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public RenderType getRenderType(CinderDragonArmorItem animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return CinderDragonArmorModel.TEXTURE.equals(texture) ? BASE_RENDER_TYPE : RenderType.entityCutoutNoCull(texture);
    }
}

