package com.abyssalrpg.client.entity.boss.wezaemon;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.entity.boss.wezaemon.WezaemonKirinEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

/**
 * 60+ FPS Procedural Gallop & Horn-Aiming Model for **Mechanical Warhorse Kirin (`abyssalrpg:wezaemon_kirin`)**.
 */
public final class WezaemonKirinGeoModel extends GeoModel<WezaemonKirinEntity> {
    private static final ResourceLocation MODEL = AbyssalRpgMod.id("geo/entity/wezaemon_kirin.geo.json");
    private static final ResourceLocation ANIM  = AbyssalRpgMod.id("animations/entity/wezaemon_kirin.animation.json");
    private static final ResourceLocation TEX   = AbyssalRpgMod.id("textures/entity/wezaemon_kirin.png");

    @Override
    public ResourceLocation getModelResource(WezaemonKirinEntity animatable, GeoRenderer<WezaemonKirinEntity> renderer) {
        return MODEL;
    }

    @Override
    @Deprecated
    public ResourceLocation getModelResource(WezaemonKirinEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(WezaemonKirinEntity animatable, GeoRenderer<WezaemonKirinEntity> renderer) {
        return TEX;
    }

    @Override
    @Deprecated
    public ResourceLocation getTextureResource(WezaemonKirinEntity animatable) {
        return TEX;
    }

    @Override
    public ResourceLocation getAnimationResource(WezaemonKirinEntity animatable) {
        return ANIM;
    }

    @Override
    public void setCustomAnimations(WezaemonKirinEntity anim, long instanceId,
                                    AnimationState<WezaemonKirinEntity> state) {
        super.setCustomAnimations(anim, instanceId, state);
        float pt = state.getPartialTick();
        float exact = anim.tickCount + pt;
        float dt = anim.clientLastAnimTime < 0.0F ? 0.33F : Mth.clamp(exact - anim.clientLastAnimTime, 0.001F, 2.5F);
        anim.clientLastAnimTime = exact;

        float spd = Mth.clamp(anim.getSyncedGallopSpeed() * 2.5F, 0.0F, 1.2F);
        boolean charging = anim.isChargingLaser();
        anim.clientGallopPhase += dt * (charging ? 0.14F : (0.18F + spd * 0.45F));
        float ph = anim.clientGallopPhase;

        GeoBone body = getAnimationProcessor().getBone("body");
        if (body != null) {
            body.setPosY(Mth.sin(ph) * 0.9F * spd);
            body.setRotX((charging ? 0.16F : Mth.cos(ph) * 0.11F * spd));
        }

        // 4 articulated mechanical gallop legs (`front pair` leads `back pair` by ~1.1 rad!)
        applyLeg("leg_fl", ph, spd, charging);
        applyLeg("leg_fr", ph + 0.55F, spd, charging);
        applyLeg("leg_bl", ph + 2.75F, spd, charging);
        applyLeg("leg_br", ph + 3.30F, spd, charging);

        // 3-segment S-curved mechanical neck bob & horn aiming
        float neckAim = charging ? -0.18F : Mth.sin(ph - 0.5F) * 0.08F * spd;
        for (int i = 1; i <= 3; i++) {
            GeoBone nb = getAnimationProcessor().getBone("neck_" + i);
            if (nb != null) nb.setRotX(neckAim * (0.4F + i * 0.25F));
        }
        GeoBone head = getAnimationProcessor().getBone("head");
        if (head != null) head.setRotX(charging ? -0.22F : Mth.sin(ph - 1.1F) * 0.06F);
        GeoBone jaw = getAnimationProcessor().getBone("jaw");
        if (jaw != null) jaw.setRotX(charging ? -0.26F : 0.0F);

        // 4-segment phase-delayed cyan energy tail
        for (int i = 1; i <= 4; i++) {
            GeoBone tb = getAnimationProcessor().getBone("tail_" + i);
            if (tb != null) {
                float tp = exact * 0.22F - i * 0.65F;
                tb.setRotX(-0.14F + Mth.sin(tp) * 0.16F);
                tb.setRotY(Mth.cos(tp * 0.8F) * 0.18F);
            }
        }
    }

    private void applyLeg(String name, float phase, float spd, boolean charging) {
        GeoBone upper = getAnimationProcessor().getBone(name);
        GeoBone shin = getAnimationProcessor().getBone(name + "_shin");
        float swing = charging ? 0.0F : Mth.sin(phase) * 0.58F * spd;
        float kneeFlex = charging ? 0.0F : Math.max(0.0F, -Mth.cos(phase)) * 0.62F * spd;
        if (upper != null) upper.setRotX(swing);
        if (shin != null) shin.setRotX(-kneeFlex);
    }
}
