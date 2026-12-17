package com.abyssalrpg.client.model;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.item.AncientGemBowItem;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

/**
 * GeckoLib 4.8.x GeoModel for **Ancient Gem Recurve Bow (`abyssalrpg:ancient_gem_bow`)**
 * with Style A Phoenix Feather-Flame Wings (`64x32` texture + emissive glowmask).
 */
public final class AncientGemBowGeoModel extends GeoModel<AncientGemBowItem> {
    private static final ResourceLocation MODEL   = AbyssalRpgMod.id("geo/item/ancient_gem_bow.geo.json");
    private static final ResourceLocation TEXTURE = AbyssalRpgMod.id("textures/item/ancient_gem_bow.png");
    private static final ResourceLocation ANIM    = AbyssalRpgMod.id("animations/item/ancient_gem_bow.animation.json");

    @Override
    public ResourceLocation getModelResource(AncientGemBowItem animatable, GeoRenderer<AncientGemBowItem> renderer) {
        return MODEL;
    }

    @Override
    @Deprecated
    public ResourceLocation getModelResource(AncientGemBowItem animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(AncientGemBowItem animatable, GeoRenderer<AncientGemBowItem> renderer) {
        return TEXTURE;
    }

    @Override
    @Deprecated
    public ResourceLocation getTextureResource(AncientGemBowItem animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(AncientGemBowItem animatable) {
        return ANIM;
    }
}
