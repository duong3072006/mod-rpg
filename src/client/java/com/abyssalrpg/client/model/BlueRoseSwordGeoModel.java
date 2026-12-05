package com.abyssalrpg.client.model;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.client.renderer.BlueRoseSwordGeoRenderer;
import com.abyssalrpg.item.BlueRoseSwordItem;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

/**
 * GeckoLib 4.8.3 GeoModel 2 biến thể (Băng Kiếm Hoa Hồng Xanh + Vỏ Kiếm Băng Lam V-Notch) cho **Blue Rose Sword**:
 * - `SWORD`: `geo/item/blue_rose_sword.geo.json` + `textures/item/blue_rose_sword.png` (+ `blue_rose_sword_glowmask.png`).
 * - `SCABBARD`: `geo/item/blue_rose_scabbard.geo.json` + `textures/item/blue_rose_scabbard.png` (+ `blue_rose_scabbard_glowmask.png`).
 */
public final class BlueRoseSwordGeoModel extends GeoModel<BlueRoseSwordItem> {
    public enum Variant {
        SWORD,
        SCABBARD
    }

    public static final ResourceLocation SWORD_MODEL = AbyssalRpgMod.id("geo/item/blue_rose_sword.geo.json");
    public static final ResourceLocation SCABBARD_MODEL = AbyssalRpgMod.id("geo/item/blue_rose_scabbard.geo.json");
    public static final ResourceLocation SWORD_TEXTURE = AbyssalRpgMod.id("textures/item/blue_rose_sword.png");
    public static final ResourceLocation SCABBARD_TEXTURE = AbyssalRpgMod.id("textures/item/blue_rose_scabbard.png");
    public static final ResourceLocation SWORD_ANIMATION = AbyssalRpgMod.id("animations/item/blue_rose_sword.animation.json");
    public static final ResourceLocation SCABBARD_ANIMATION = AbyssalRpgMod.id("animations/item/blue_rose_scabbard.animation.json");

    private static Variant variantOf(@Nullable GeoRenderer<BlueRoseSwordItem> renderer) {
        return renderer instanceof BlueRoseSwordGeoRenderer br ? br.getActiveVariant() : Variant.SWORD;
    }

    @Override
    public ResourceLocation getModelResource(BlueRoseSwordItem animatable, @Nullable GeoRenderer<BlueRoseSwordItem> renderer) {
        return variantOf(renderer) == Variant.SCABBARD ? SCABBARD_MODEL : SWORD_MODEL;
    }

    @Override
    @Deprecated
    public ResourceLocation getModelResource(BlueRoseSwordItem animatable) {
        return SWORD_MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(BlueRoseSwordItem animatable, @Nullable GeoRenderer<BlueRoseSwordItem> renderer) {
        return variantOf(renderer) == Variant.SCABBARD ? SCABBARD_TEXTURE : SWORD_TEXTURE;
    }

    @Override
    @Deprecated
    public ResourceLocation getTextureResource(BlueRoseSwordItem animatable) {
        return SWORD_TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(BlueRoseSwordItem animatable) {
        return SWORD_ANIMATION;
    }
}
