package com.abyssalrpg.client.entity.boss.wezaemon;

import com.abyssalrpg.cinematic.StartBossCutscenePayload;
import com.abyssalrpg.entity.boss.wezaemon.WezaemonEventS2CPayload;
import com.abyssalrpg.entity.boss.wezaemon.WezaemonRegistry;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

/**
 * 100% Self-Contained Client Initializer for **Wezaemon the Tombguard (`abyssalrpg:wezaemon`)**.
 * Hooked via a single additive line from {@code AbyssalRpgClient.onInitializeClient()}!
 */
public final class WezaemonClientInit {
    private WezaemonClientInit() {}

    public static void initClient() {
        EntityRendererRegistry.register(WezaemonRegistry.WEZAEMON, WezaemonGeoRenderer::new);
        EntityRendererRegistry.register(WezaemonRegistry.WEZAEMON_KIRIN, WezaemonKirinGeoRenderer::new);
        EntityRendererRegistry.register(WezaemonRegistry.WEZAEMON_HAZARD, WezaemonHazardRenderer::new);

        WorldRenderEvents.AFTER_TRANSLUCENT.register(WezaemonVfxRenderer::renderWorld);
        HudRenderCallback.EVENT.register(WezaemonTenseiCamera::renderHud);
        HudRenderCallback.EVENT.register(WezaemonHudOverlay::render);

        ClientPlayNetworking.registerGlobalReceiver(WezaemonEventS2CPayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> WezaemonVfxRenderer.handlePayload(payload)));
        ClientPlayNetworking.registerGlobalReceiver(StartBossCutscenePayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> WezaemonTenseiCamera.startFromPayload(payload)));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            WezaemonTenseiCamera.tickClient(client);
            if (client.level != null && !client.isPaused()) {
                WezaemonVfxRenderer.tickClient();
                WezaemonHudOverlay.tickClient();
            }
        });
    }
}
