package com.abyssalrpg.entity.boss.wezaemon;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Isolated Server-Side Cutscene Viewer Protection for Wezaemon's **Tensei (天晴)**:
 * - Protects players viewing the 5.0s Tensei cutscene (`Ticks 0 -> 80`) from stray damage by surrounding mobs
 *   so nobody dies unfairly while the camera pans across the duel — ends cleanly at Tick `80` BEFORE
 *   the Tick `88` Tensei cleave & `85 -> 92` Parry window!
 * - Zero edits to `SkillCutsceneServerManager` or any other boss/weapon!
 */
public final class WezaemonCutsceneProtection {
    private static final Map<UUID, Integer> PROTECTED_TICKS = new HashMap<>();
    private static boolean initialized = false;

    private WezaemonCutsceneProtection() {}

    public static void init() {
        if (initialized) return;
        initialized = true;

        ServerTickEvents.END_SERVER_TICK.register(WezaemonCutsceneProtection::tickServer);

        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer sp && isProtected(sp.getUUID())) {
                if (!source.is(DamageTypes.GENERIC_KILL) && !source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
                    return false;
                }
            }
            return true;
        });

        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> clear(h.getPlayer().getUUID()));
        ServerPlayerEvents.AFTER_RESPAWN.register((o, n, a) -> clear(n.getUUID()));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, o, d) -> clear(p.getUUID()));
    }

    public static void protectViewer(ServerPlayer player, int ticks) {
        if (ticks <= 0) return;
        PROTECTED_TICKS.merge(player.getUUID(), ticks, Math::max);
    }

    public static boolean isProtected(UUID uuid) {
        Integer rem = PROTECTED_TICKS.get(uuid);
        return rem != null && rem > 0;
    }

    public static void clear(UUID uuid) {
        PROTECTED_TICKS.remove(uuid);
    }

    private static void tickServer(MinecraftServer server) {
        if (PROTECTED_TICKS.isEmpty()) return;
        Iterator<Map.Entry<UUID, Integer>> it = PROTECTED_TICKS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Integer> e = it.next();
            int next = e.getValue() - 1;
            if (next <= 0) {
                it.remove();
            } else {
                e.setValue(next);
            }
        }
    }
}
