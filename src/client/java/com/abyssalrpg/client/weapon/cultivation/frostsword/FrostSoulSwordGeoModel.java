package com.abyssalrpg.client.weapon.cultivation.frostsword;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.weapon.cultivation.frostsword.FrostSoulSwordItem;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/**
 * GeckoLib 4.8.3 GeoModel for **Băng Hồn Cổ Kiếm (`frost_soul_sword.geo.json`)**.
 */
public final class FrostSoulSwordGeoModel extends GeoModel<FrostSoulSwordItem> {
    public static final ResourceLocation MODEL = AbyssalRpgMod.id("geo/item/frost_soul_sword.geo.json");
    public static final ResourceLocation TEXTURE = AbyssalRpgMod.id("textures/item/frost_soul_sword_model.png");
    public static final ResourceLocation GLOWMASK = AbyssalRpgMod.id("textures/item/frost_soul_sword_model_glowmask.png");
    public static final ResourceLocation ANIMATION = AbyssalRpgMod.id("animations/item/frost_soul_sword.animation.json");

    @Override
    public ResourceLocation getModelResource(FrostSoulSwordItem animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(FrostSoulSwordItem animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(FrostSoulSwordItem animatable) {
        return ANIMATION;
    }
}
