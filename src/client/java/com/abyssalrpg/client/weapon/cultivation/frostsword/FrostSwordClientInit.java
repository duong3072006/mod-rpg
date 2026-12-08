package com.abyssalrpg.client.weapon.cultivation.frostsword;

import com.abyssalrpg.weapon.cultivation.frostsword.FlyingFrostSwordEntity;
import com.abyssalrpg.weapon.cultivation.frostsword.FrostSwordRegistry;
import com.abyssalrpg.weapon.cultivation.frostsword.FrostSwordStateS2CPayload;
import com.abyssalrpg.weapon.cultivation.frostsword.FrostSwordVfxS2CPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/**
 * Self-contained Client Initializer for **Băng Hồn Cổ Kiếm (`abyssalrpg:frost_soul_sword`)**.
 * Called via a single additive line from {@code AbyssalRpgClient.onInitializeClient()} — zero edits to existing weapons!
 */
public final class FrostSwordClientInit {
    private FrostSwordClientInit() {}

    public static void initClient() {
        // 1. Keybinds (R = Flight, G = Guard, V = Myriad Swords Ultimate)
        FrostSwordClientState.initKeybinds();

        // 2. 3D Built-in GeckoLib Item Renderer + Selective Glowmask
        BuiltinItemRendererRegistry.INSTANCE.register(FrostSwordRegistry.FROST_SOUL_SWORD,
                (stack, mode, matrices, vertexConsumers, light, overlay) ->
                        FrostSoulSwordGeoRenderer.getOrCreate().renderByItem(
                                stack, mode, matrices, vertexConsumers, light, overlay));

        // 3. Dedicated Entity Renderers for Flying Sword, Guard Swords, and Myriad Formation
        EntityRendererRegistry.register(FrostSwordRegistry.FLYING_FROST_SWORD, FlyingFrostSwordRenderer::new);
        EntityRendererRegistry.register(FrostSwordRegistry.GUARD_FROST_SWORD, GuardFrostSwordRenderer::new);
        EntityRendererRegistry.register(FrostSwordRegistry.MYRIAD_SWORD_FORMATION, MyriadSwordFormationRenderer::new);
        FlyingFrostSwordEntity.clientTrailHook = FrostSwordVfxRenderer::recordFlyingSwordPoint;

        // 4. 1.85x Riding Sword Feature Layer on PlayerRenderer (Classic & Slim skins!)
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, renderer, helper, ctx) -> {
            if (renderer instanceof PlayerRenderer playerRenderer) {
                helper.register(new FrostSwordRideFeatureRenderer(playerRenderer));
            }
        });

        // 5. World VFX Renderer (Slash Arcs, Spirit Rings, Dual Flight Trails & Flying Sword Ribbons)
        WorldRenderEvents.AFTER_TRANSLUCENT.register(FrostSwordVfxRenderer::renderWorld);

        // 6. Client S2C Receivers
        ClientPlayNetworking.registerGlobalReceiver(FrostSwordStateS2CPayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> FrostSwordClientState.handleStatePayload(payload)));
        ClientPlayNetworking.registerGlobalReceiver(FrostSwordVfxS2CPayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> {
                    if (ctx.client().level != null) {
                        FrostSwordClientState.handleVfxPayload(ctx.client().level, payload);
                    }
                }));

        // 7. Client Tick & Reusable Cinematic Skill Cutscene Engine
        ClientTickEvents.END_CLIENT_TICK.register(FrostSwordClientState::tickClient);
        com.abyssalrpg.client.cinematic.SkillCutsceneManager.initClient();
    }
}
