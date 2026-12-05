package com.abyssalrpg.client.model;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.client.renderer.NightSkyBladeGeoRenderer;
import com.abyssalrpg.item.NightSkyBladeItem;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

/**
 * GeckoLib 4.8.3 GeoModel 2 biến thể (Kiếm Đen + Vỏ Kiếm V-Notch đeo hông trái) cho **Night-Sky Blade** (1:1 Insomnia.blend GLB):
 * - `SWORD`: `geo/item/night_sky_blade.geo.json` (89 cubes, `39.0px`, `starlight_core` & `starlight_aura`).
 * - `SCABBARD`: `geo/item/night_sky_scabbard.geo.json` (15 cubes, vỏ sơn mài đen-tím + miệng cổ V-notch kim loại tối).
 * - Dùng chung atlas `256x256` (`night_sky_blade.png`) + `AutoGlowingGeoLayer` đọc `night_sky_blade_glowmask.png`.
 */
public final class NightSkyBladeGeoModel extends GeoModel<NightSkyBladeItem> {
    public enum Variant {
        SWORD,
        SCABBARD
    }

    public static final ResourceLocation SWORD_MODEL = AbyssalRpgMod.id("geo/item/night_sky_blade.geo.json");
    public static final ResourceLocation SCABBARD_MODEL = AbyssalRpgMod.id("geo/item/night_sky_scabbard.geo.json");
    public static final ResourceLocation TEXTURE = AbyssalRpgMod.id("textures/item/night_sky_blade.png");
    public static final ResourceLocation ANIMATION = AbyssalRpgMod.id("animations/item/night_sky_blade.animation.json");

    private static Variant variantOf(@Nullable GeoRenderer<NightSkyBladeItem> renderer) {
        return renderer instanceof NightSkyBladeGeoRenderer nr ? nr.getActiveVariant() : Variant.SWORD;
    }

    @Override
    public ResourceLocation getModelResource(NightSkyBladeItem animatable, @Nullable GeoRenderer<NightSkyBladeItem> renderer) {
        return variantOf(renderer) == Variant.SCABBARD ? SCABBARD_MODEL : SWORD_MODEL;
    }

    @Override
    @Deprecated
    public ResourceLocation getModelResource(NightSkyBladeItem animatable) {
        return SWORD_MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(NightSkyBladeItem animatable, @Nullable GeoRenderer<NightSkyBladeItem> renderer) {
        return TEXTURE;
    }

    @Override
    @Deprecated
    public ResourceLocation getTextureResource(NightSkyBladeItem animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(NightSkyBladeItem animatable) {
        return ANIMATION;
    }
}
