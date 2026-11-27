package com.abyssalrpg.client.model;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.item.CrimsonPolearmItem;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

/**
 * GeckoLib 4.8.3 GeoModel đơn file cho **Crimson Moon's Semblance (`crimson_polearm` — Arlecchino)**:
 * - 1 file model duy nhất (`crimson_polearm.geo.json`) chứa cán thương `Y:[-19..+22]` + khớp bản lề `scythe_hinge [0,18,0]`.
 * - Texture `crimson_polearm_model.png` + lớp phát sáng tự động `AutoGlowingGeoLayer` (`crimson_polearm_model_glowmask.png`).
 */
public final class CrimsonPolearmGeoModel extends GeoModel<CrimsonPolearmItem> {
    public static final ResourceLocation MODEL = AbyssalRpgMod.id("geo/item/crimson_polearm.geo.json");
    public static final ResourceLocation TEXTURE = AbyssalRpgMod.id("textures/item/crimson_polearm_model.png");
    public static final ResourceLocation ANIMATION = AbyssalRpgMod.id("animations/item/crimson_polearm.animation.json");

    @Override
    public ResourceLocation getModelResource(CrimsonPolearmItem animatable, @Nullable GeoRenderer<CrimsonPolearmItem> renderer) {
        return MODEL;
    }

    @Override
    @Deprecated
    public ResourceLocation getModelResource(CrimsonPolearmItem animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(CrimsonPolearmItem animatable, @Nullable GeoRenderer<CrimsonPolearmItem> renderer) {
        return TEXTURE;
    }

    @Override
    @Deprecated
    public ResourceLocation getTextureResource(CrimsonPolearmItem animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(CrimsonPolearmItem animatable) {
        return ANIMATION;
    }
}
