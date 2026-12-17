package com.abyssalrpg.client.model;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.item.MumeiItem;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

public final class MumeiGeoModel extends GeoModel<MumeiItem> {
    private static final ResourceLocation MODEL = AbyssalRpgMod.id("geo/item/mumei.geo.json");
    private static final ResourceLocation TEXTURE = AbyssalRpgMod.id("textures/item/mumei.png");
    private static final ResourceLocation ANIM = AbyssalRpgMod.id("animations/item/mumei.animation.json");

    @Override
    public ResourceLocation getModelResource(MumeiItem animatable, GeoRenderer<MumeiItem> renderer) { return MODEL; }

    @Override
    @Deprecated
    public ResourceLocation getModelResource(MumeiItem animatable) { return MODEL; }

    @Override
    public ResourceLocation getTextureResource(MumeiItem animatable, GeoRenderer<MumeiItem> renderer) { return TEXTURE; }

    @Override
    @Deprecated
    public ResourceLocation getTextureResource(MumeiItem animatable) { return TEXTURE; }

    @Override
    public ResourceLocation getAnimationResource(MumeiItem animatable) { return ANIM; }
}
