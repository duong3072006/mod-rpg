package com.abyssalrpg.cinematic;

import com.abyssalrpg.weapon.cultivation.frostsword.FrostSwordCultivationManager;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Reusable Server-Side Cinematic Cutscene Coordinator & Cast Protection Module:
 * - Sends {@link StartSkillCutscenePayload} EXCLUSIVELY to the casting {@link ServerPlayer} (safe in Multiplayer!).
 * - Grants temporary smooth aerial hover (`+0.65b` with `noGravity`), full damage immunity (I-Frames), and
 *   anti-knockback for the exact cutscene duration (`durationTicks`), automatically restoring normal physics on tick `N + 1`
 *   and cleaning up on disconnect / respawn / dimension change!
 */
public final class SkillCutsceneServerManager {
    private static final class CastProtectionState {
        int ticksRemaining;
        double hoverTargetY;
        boolean restoredNoGravityOnEnd;
    }

    private static final Map<UUID, CastProtectionState> PROTECTED = new HashMap<>();
    private static boolean initialized = false;

    private SkillCutsceneServerManager() {}

    public static void init() {
        if (initialized) return;
        initialized = true;

        PayloadTypeRegistry.playS2C().register(StartSkillCutscenePayload.TYPE, StartSkillCutscenePayload.CODEC);

        ServerTickEvents.END_SERVER_TICK.register(SkillCutsceneServerManager::tickServer);

        // Full I-Frames & anti-knockback during cinematic cutscene cast protection!
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer sp && isProtected(sp.getUUID())) {
                return false;
            }
            return true;
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> clearProtection(handler.getPlayer()));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldP, newP, alive) -> clearProtection(newP));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, o, d) -> clearProtection(p));
    }

    /**
     * Starts a cinematic skill cutscene exclusively for `caster` and applies exact `durationTicks` cast protection.
     */
    public static void startCutsceneForPlayer(ServerPlayer caster, String skillId, int durationTicks,
                                              double hoverBoostY, Vec3 targetFocus) {
        if (durationTicks <= 0) return;

        CastProtectionState st = PROTECTED.computeIfAbsent(caster.getUUID(), k -> new CastProtectionState());
        st.ticksRemaining = durationTicks;
        st.hoverTargetY = caster.getY() + hoverBoostY;
        // Only restore noGravity=false on end if player isn't actively flying in Creative/Spectator/Sword-Flight
        st.restoredNoGravityOnEnd = !caster.isNoGravity();

        if (!FrostSwordCultivationManager.isPlayerFlying(caster.getUUID())) {
            caster.setNoGravity(true);
        }
        caster.resetFallDistance();

        // Send ONLY to the casting player so other players in Multiplayer keep their own camera undisturbed!
        ServerPlayNetworking.send(caster, new StartSkillCutscenePayload(
                skillId,
                durationTicks,
                caster.getYRot(),
                targetFocus.x,
                targetFocus.y,
                targetFocus.z
        ));
    }

    public static boolean isProtected(UUID uuid) {
        CastProtectionState st = PROTECTED.get(uuid);
        return st != null && st.ticksRemaining > 0;
    }

    private static void tickServer(MinecraftServer server) {
        if (PROTECTED.isEmpty()) return;
        Iterator<Map.Entry<UUID, CastProtectionState>> it = PROTECTED.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, CastProtectionState> entry = it.next();
            UUID uuid = entry.getKey();
            CastProtectionState st = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player == null || !player.isAlive()) {
                it.remove();
                continue;
            }

            if (st.ticksRemaining > 0) {
                st.ticksRemaining--;
                player.resetFallDistance();
                if (!FrostSwordCultivationManager.isPlayerFlying(uuid)) {
                    player.setNoGravity(true);
                    double dy = Mth.clamp((st.hoverTargetY - player.getY()) * 0.28, -0.06, 0.16);
                    Vec3 cur = player.getDeltaMovement();
                    player.setDeltaMovement(cur.x * 0.50, dy, cur.z * 0.50);
                    player.hurtMarked = true;
                }
            }

            // On tick N+1 (ticksRemaining reaches 0), cleanly restore normal gravity & physics!
            if (st.ticksRemaining <= 0) {
                restoreGravity(player, st);
                it.remove();
            }
        }
    }

    public static void clearProtection(ServerPlayer player) {
        CastProtectionState st = PROTECTED.remove(player.getUUID());
        if (st != null) {
            restoreGravity(player, st);
        }
    }

    private static void restoreGravity(ServerPlayer player, CastProtectionState st) {
        if (st.restoredNoGravityOnEnd && !FrostSwordCultivationManager.isPlayerFlying(player.getUUID())) {
            player.setNoGravity(false);
        }
        player.resetFallDistance();
    }
}
