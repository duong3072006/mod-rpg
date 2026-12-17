package com.abyssalrpg.client.model;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.entity.vfx.PhantomTridentEntity;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

/**
 * Tái sử dụng 100% file model & texture gốc của **Hải Thần Đinh Ba** cho thực thể **Bản Sao Đinh Ba Phép**
 * (`PhantomTridentEntity`) mà không tạo hay sửa bất kỳ asset model/texture nào.
 */
public final class PhantomTridentGeoModel extends GeoModel<PhantomTridentEntity> {
    public static final ResourceLocation GEO = AbyssalRpgMod.id("geo/item/sea_trident.geo.json");
    public static final ResourceLocation TEX = AbyssalRpgMod.id("textures/item/sea_trident_model.png");
    public static final ResourceLocation GLOW = AbyssalRpgMod.id("textures/item/sea_trident_model_glowmask.png");
    private static final ResourceLocation ANIM = AbyssalRpgMod.id("animations/item/sea_weapons.animation.json");

    @Override
    public ResourceLocation getModelResource(PhantomTridentEntity animatable,
            @Nullable GeoRenderer<PhantomTridentEntity> renderer) {
        return GEO;
    }

    @Override
    @Deprecated
    public ResourceLocation getModelResource(PhantomTridentEntity animatable) {
        return GEO;
    }

    @Override
    public ResourceLocation getTextureResource(PhantomTridentEntity animatable,
            @Nullable GeoRenderer<PhantomTridentEntity> renderer) {
        return TEX;
    }

    @Override
    @Deprecated
    public ResourceLocation getTextureResource(PhantomTridentEntity animatable) {
        return TEX;
    }

    @Override
    public ResourceLocation getAnimationResource(PhantomTridentEntity animatable) {
        return ANIM;
    }
}
