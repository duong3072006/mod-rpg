package com.abyssalrpg.client.renderer;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.entity.mob.SoulfireArrowEntity;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Client renderer for Mũi Tên Hồn Hỏa ({@code abyssalrpg:soulfire_arrow}) projectiles.
 */
public class SoulfireArrowRenderer extends ArrowRenderer<SoulfireArrowEntity> {
    private static final ResourceLocation TEXTURE_LOCATION =
            AbyssalRpgMod.id("textures/entity/projectiles/soulfire_arrow.png");

    public SoulfireArrowRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(SoulfireArrowEntity entity) {
        return TEXTURE_LOCATION;
    }
}
