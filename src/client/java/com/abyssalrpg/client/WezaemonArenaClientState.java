package com.abyssalrpg.client;

import com.abyssalrpg.network.WezaemonArenaSyncPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Client-side state for the active **Wezaemon Moonlit Cherry Blossom Arena** (`34-block` radius).
 */
public final class WezaemonArenaClientState {
    private static boolean active;
    private static boolean equalized;
    private static double centerX;
    private static double centerY;
    private static double centerZ;
    private static float radius = 34.0F;

    private WezaemonArenaClientState() {}

    public static void handleSync(WezaemonArenaSyncPayload payload) {
        active = payload.active();
        equalized = payload.active() && payload.equalized();
        centerX = payload.centerX();
        centerY = payload.centerY();
        centerZ = payload.centerZ();
        radius = payload.radius();
    }

    public static void clear() {
        active = false;
        equalized = false;
    }

    public static boolean isActive() {
        return active;
    }

    /** True while the local player is currently subject to the Tombguard's Oath Equalizer Field (`R <= 34`). */
    public static boolean isEqualizerActive() {
        if (!active || !equalized) {
            return false;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !player.isAlive() || player.isSpectator()) {
            return false;
        }
        double dx = player.getX() - centerX;
        double dz = player.getZ() - centerZ;
        double r = radius + 0.75;
        return (dx * dx + dz * dz) <= r * r;
    }

    public static double getCenterX() { return centerX; }
    public static double getCenterY() { return centerY; }
    public static double getCenterZ() { return centerZ; }
    public static float getRadius()   { return radius; }

    /**
     * Returns true when the local player is inside or near an active Wezaemon Moonlit Arena,
     * locking the local sky atmosphere cleanly to starry midnight (`18000` ticks).
     */
    public static boolean isMoonlitNightLocked() {
        if (!active) {
            return false;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }
        double dx = player.getX() - centerX;
        double dz = player.getZ() - centerZ;
        double maxDist = radius + 28.0;
        return (dx * dx + dz * dz) <= maxDist * maxDist;
    }
}
