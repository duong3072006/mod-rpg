package com.abyssalrpg.structure;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.block.entity.WezaemonAltarBlockEntity;
import com.abyssalrpg.combat.ExcaliburCombatHandler;
import com.abyssalrpg.entity.mythic.KirinGolemEntity;
import com.abyssalrpg.entity.mythic.WezaemonBossEntity;
import com.abyssalrpg.entity.mythic.wezaemon.WezaemonState;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.network.WezaemonArenaSyncPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Server-side lifecycle controller for the **Wezaemon Moonlit Cherry Blossom Graveyard Arena** (`34-block` radius):
 * - Locks local arena atmosphere to **Moonlit Night (`18000` ticks)** while the ritual or fight is active
 * - Spawns continuous drifting cherry blossom petals (`ParticleTypes.CHERRY_LEAVES`), moonlit floor mist,
 *   and translucent cyan perimeter barrier wisps (`SOUL_FIRE_FLAME` / `END_ROD`) at `R = 34`
 * - Enforces gentle `R = 34` perimeter containment for combatant players, Wezaemon, and Kirin
 * - **Wipe / Reset Lifecycle:** If all players die or leave (`R > 36`) for `> 5 seconds` (`100 ticks`),
 *   despawns Wezaemon & Kirin, disables the barrier, restores normal time, and resets `wezaemon_altar` to `IDLE_SEALED`
 * - **Victory Cleanup (`DEFEATED`):** Immediately lowers the barrier & restores normal time, resets the altar,
 *   and maintains a celebratory **30-second (`600-tick`) cherry blossom shower** across the courtyard!
 */
public final class WezaemonArenaManager {
    public static final float ARENA_RADIUS = (float) WezaemonArenaBuilder.ARENA_RADIUS;
    public static final double WIPE_CHECK_RADIUS = 36.0;
    public static final int WIPE_RESET_TICKS = 100;         // 5.0 seconds
    public static final int VICTORY_SHOWER_TICKS = 600;     // 30.0 seconds celebratory cherry blossom shower
    public static final long MOONLIT_NIGHT_TIME = 18000L;

    // Canon Tombguard Stat Equalization ("Equalizer Field") constants
    public static final double EQUALIZED_MAX_HEALTH    = 40.0;   // 20 hearts strictly
    public static final double EQUALIZED_ARMOR_CAP     = 14.0;   // Effective armor capped at 14.0
    public static final double EQUALIZED_SPEED_BONUS   = 0.15;   // +15% base movement speed
    public static final float  EQUALIZED_BASIC_MIN     = 18.0F;  // Standard attacks: 18.0 - 22.0
    public static final float  EQUALIZED_BASIC_MAX     = 22.0F;
    public static final float  EQUALIZED_SKILL_DAMAGE  = 35.0F;  // Weapon skills: 35.0

    private static final ResourceLocation EQUALIZER_HEALTH_MOD = AbyssalRpgMod.id("tombguard_equalizer_max_health");
    private static final ResourceLocation EQUALIZER_ARMOR_MOD  = AbyssalRpgMod.id("tombguard_equalizer_armor");
    private static final ResourceLocation EQUALIZER_SPEED_MOD  = AbyssalRpgMod.id("tombguard_equalizer_speed");

    private static final Map<ResourceKey<Level>, ActiveArena> ACTIVE_ARENAS = new HashMap<>();
    private static final Map<UUID, EqualizedPlayerState> EQUALIZED_PLAYERS = new HashMap<>();

    private static final class EqualizedPlayerState {
        boolean savedMayfly;

        EqualizedPlayerState(boolean savedMayfly) {
            this.savedMayfly = savedMayfly;
        }
    }

    private static final class ActiveArena {
        final BlockPos center;
        @Nullable BlockPos altarPos;
        @Nullable UUID bossUuid;
        int ritualGraceTicks;
        int emptyArenaTicks;
        int victoryShowerTicks;
        int tickCounter;
        final Set<UUID> syncedPlayers = new HashSet<>();
        final Set<UUID> equalizedPlayers = new HashSet<>();

        ActiveArena(BlockPos center, @Nullable BlockPos altarPos, @Nullable UUID bossUuid, int ritualGraceTicks) {
            this.center = center.immutable();
            this.altarPos = altarPos != null ? altarPos.immutable() : null;
            this.bossUuid = bossUuid;
            this.ritualGraceTicks = ritualGraceTicks;
        }
    }

    private WezaemonArenaManager() {}

    public static void beginRitualAtmosphere(ServerLevel sl, BlockPos center, int ritualTicks) {
        ActiveArena existing = ACTIVE_ARENAS.get(sl.dimension());
        if (existing != null) {
            existing.ritualGraceTicks = Math.max(existing.ritualGraceTicks, ritualTicks);
            existing.victoryShowerTicks = 0;
            existing.emptyArenaTicks = 0;
            syncArenaToNearbyPlayers(sl, existing);
            return;
        }
        ActiveArena arena = new ActiveArena(center, null, null, ritualTicks);
        ACTIVE_ARENAS.put(sl.dimension(), arena);
        syncArenaToNearbyPlayers(sl, arena);
    }

    public static void activateArena(ServerLevel sl, BlockPos center, UUID bossUuid) {
        activateArena(sl, center, null, bossUuid);
    }

    public static void activateArena(ServerLevel sl, BlockPos center, @Nullable BlockPos altarPos, UUID bossUuid) {
        ActiveArena existing = ACTIVE_ARENAS.get(sl.dimension());
        if (existing != null && existing.center.distSqr(center) <= 64.0 * 64.0) {
            existing.bossUuid = bossUuid;
            if (altarPos != null) {
                existing.altarPos = altarPos.immutable();
            }
            existing.ritualGraceTicks = 0;
            existing.emptyArenaTicks = 0;
            existing.victoryShowerTicks = 0;
            syncArenaToNearbyPlayers(sl, existing);
            return;
        }
        ActiveArena arena = new ActiveArena(center, altarPos, bossUuid, 0);
        ACTIVE_ARENAS.put(sl.dimension(), arena);
        syncArenaToNearbyPlayers(sl, arena);
    }

    /**
     * Triggered upon Wezaemon's defeat (`WezaemonState.DEFEATED`):
     * - Immediately lowers the 34-block energy barrier & restores normal day/night time
     * - Resets `wezaemon_altar` cleanly back to `IDLE_SEALED`
     * - Keeps a celebratory 30-second (`600-tick`) cherry blossom shower drifting across the arena!
     */
    public static void onBossDefeated(ServerLevel sl, UUID bossUuid) {
        ActiveArena arena = ACTIVE_ARENAS.get(sl.dimension());
        if (arena == null) {
            return;
        }
        if (arena.bossUuid == null || arena.bossUuid.equals(bossUuid)) {
            clearArenaForPlayers(sl, arena);
            resetAltarToSealed(sl, arena);
            arena.bossUuid = null;
            arena.ritualGraceTicks = 0;
            arena.emptyArenaTicks = 0;
            arena.victoryShowerTicks = VICTORY_SHOWER_TICKS;
        }
    }

    /** Legacy immediate deactivation helper (delegates directly to `onBossDefeated`). */
    public static void deactivateForBoss(ServerLevel sl, UUID bossUuid) {
        onBossDefeated(sl, bossUuid);
    }

    public static void onPlayerDisconnect(ServerPlayer player) {
        restorePlayerEqualization(player, false);
        for (ActiveArena arena : ACTIVE_ARENAS.values()) {
            arena.syncedPlayers.remove(player.getUUID());
            arena.equalizedPlayers.remove(player.getUUID());
        }
    }

    public static void onPlayerRespawn(ServerPlayer player) {
        restorePlayerEqualization(player, false);
        for (ActiveArena arena : ACTIVE_ARENAS.values()) {
            arena.equalizedPlayers.remove(player.getUUID());
        }
    }

    /** True while the player is currently inside an active Wezaemon Equalizer Field (`R <= 34`). */
    public static boolean isPlayerEqualized(@Nullable Player player) {
        return player != null && EQUALIZED_PLAYERS.containsKey(player.getUUID());
    }

    /**
     * Canon **Tombguard's Oath** outgoing damage normalization for Wezaemon & Kirin:
     * - Standard attacks from equalized players are normalized into **`18.0–22.0`** damage.
     * - Weapon skills (magic/ability/projectile/true-damage or high-multiplier skill bursts)
     *   are normalized strictly to **`35.0`** damage.
     */
    public static float normalizeEqualizedOutgoingDamage(LivingEntity boss, DamageSource source, float rawDamage) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return rawDamage;
        }
        Player attacker = extractPlayerAttacker(source);
        if (attacker == null || !isPlayerEqualized(attacker)) {
            return rawDamage;
        }
        if (rawDamage <= 0.0F) {
            return 0.0F;
        }
        if (isWeaponSkillDamage(attacker, source, rawDamage)) {
            return EQUALIZED_SKILL_DAMAGE;
        }
        float t = Mth.clamp((rawDamage - 6.0F) / 20.0F, 0.0F, 1.0F);
        return Mth.lerp(t, EQUALIZED_BASIC_MIN, EQUALIZED_BASIC_MAX);
    }

    @Nullable
    private static Player extractPlayerAttacker(DamageSource source) {
        if (source.getEntity() instanceof Player p) {
            return p;
        }
        if (source.getDirectEntity() instanceof Player p) {
            return p;
        }
        return null;
    }

    private static boolean isWeaponSkillDamage(Player attacker, DamageSource source, float rawDamage) {
        if (source.is(DamageTypeTags.BYPASSES_ARMOR)
                || source.is(DamageTypeTags.IS_EXPLOSION)
                || source.is(DamageTypeTags.IS_LIGHTNING)
                || ExcaliburCombatHandler.isTrueDamageActive()) {
            return true;
        }
        Entity direct = source.getDirectEntity();
        if (direct != null && direct != attacker && !(direct instanceof AbstractArrow)) {
            return true;
        }
        double baseAtk = Math.max(4.0, attacker.getAttributeValue(Attributes.ATTACK_DAMAGE));
        return rawDamage >= Math.max(26.0, baseAtk * 1.45);
    }

    public static void tickServer(MinecraftServer server) {
        if (ACTIVE_ARENAS.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<ResourceKey<Level>, ActiveArena>> it = ACTIVE_ARENAS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<ResourceKey<Level>, ActiveArena> entry = it.next();
            ServerLevel sl = server.getLevel(entry.getKey());
            ActiveArena arena = entry.getValue();
            if (sl == null) {
                it.remove();
                continue;
            }

            arena.tickCounter++;

            // Celebratory 30-second Cherry Blossom Shower after victory (barrier already lowered & normal time restored!)
            if (arena.victoryShowerTicks > 0) {
                arena.victoryShowerTicks--;
                if (arena.tickCounter % 2 == 0) {
                    spawnVictoryCherryShower(sl, arena);
                }
                if (arena.victoryShowerTicks <= 0) {
                    it.remove();
                }
                continue;
            }

            if (arena.ritualGraceTicks > 0) {
                arena.ritualGraceTicks--;
            }

            boolean bossActive = isBossOrKirinActive(sl, arena);
            if (!bossActive && arena.ritualGraceTicks <= 0) {
                clearArenaForPlayers(sl, arena);
                resetAltarToSealed(sl, arena);
                it.remove();
                continue;
            }

            // Wipe / Reset Check: if all players in the arena die or leave (R > 36) for > 5 seconds (100t)
            if (bossActive && arena.ritualGraceTicks <= 0) {
                if (hasAlivePlayerInArena(sl, arena)) {
                    arena.emptyArenaTicks = 0;
                } else {
                    arena.emptyArenaTicks++;
                    if (arena.emptyArenaTicks > WIPE_RESET_TICKS) {
                        performArenaWipeReset(sl, arena);
                        it.remove();
                        continue;
                    }
                }
            }

            // 1. Drifting Cherry Blossom Petals, Moonlit Floor Mist & Cyan Barrier Wisps at R = 34
            if (arena.tickCounter % 2 == 0) {
                spawnMoonlitPetalsAndMist(sl, arena);
            }
            if (bossActive && arena.tickCounter % 4 == 0) {
                spawnPerimeterBarrierParticles(sl, arena);
            }

            // 2. Enforce gentle 34-block circular energy barrier & Tombguard Equalizer Field (`R <= 34`)
            if (bossActive) {
                enforceArenaContainment(sl, arena);
                tickEqualizerField(sl, arena);
            } else if (!arena.equalizedPlayers.isEmpty()) {
                clearEqualizationForArena(sl, arena);
            }

            // 3. Periodically sync local starry midnight (`18000`) & barrier cylinder to nearby clients
            if (arena.tickCounter % 10 == 0) {
                syncArenaToNearbyPlayers(sl, arena);
            }
        }
    }

    private static boolean hasAlivePlayerInArena(ServerLevel sl, ActiveArena arena) {
        double cx = arena.center.getX() + 0.5;
        double cz = arena.center.getZ() + 0.5;
        double maxR2 = WIPE_CHECK_RADIUS * WIPE_CHECK_RADIUS;
        for (ServerPlayer sp : sl.players()) {
            if (!sp.isAlive() || sp.isSpectator()) continue;
            double dx = sp.getX() - cx;
            double dz = sp.getZ() - cz;
            if (dx * dx + dz * dz <= maxR2) {
                return true;
            }
        }
        return false;
    }

    private static void performArenaWipeReset(ServerLevel sl, ActiveArena arena) {
        double cx = arena.center.getX() + 0.5;
        double cy = arena.center.getY() + 1.0;
        double cz = arena.center.getZ() + 0.5;
        AABB searchBox = new AABB(cx - 56.0, cy - 20.0, cz - 56.0, cx + 56.0, cy + 40.0, cz + 56.0);

        for (KirinGolemEntity kirin : sl.getEntitiesOfClass(KirinGolemEntity.class, searchBox)) {
            kirin.dismissSilentlyForDefeat(sl);
        }
        for (WezaemonBossEntity boss : sl.getEntitiesOfClass(WezaemonBossEntity.class, searchBox)) {
            if (boss.isPassenger()) {
                boss.stopRiding();
            }
            sl.sendParticles(ParticleTypes.CHERRY_LEAVES, boss.getX(), boss.getY() + 1.6, boss.getZ(),
                    28, 1.5, 1.5, 1.5, 0.04);
            boss.discard();
        }

        clearArenaForPlayers(sl, arena);
        resetAltarToSealed(sl, arena);

        AABB msgBox = new AABB(arena.center).inflate(64.0);
        Component msg = Component.literal("§7✿ Không còn chiến binh nào trong đấu trường — Wezaemon quay về giấc ngủ (§bIDLE_SEALED§7), Bia Mộ đã sẵn sàng triệu hồi lại.");
        for (ServerPlayer sp : sl.getEntitiesOfClass(ServerPlayer.class, msgBox)) {
            sp.displayClientMessage(msg, false);
        }
    }

    private static void resetAltarToSealed(ServerLevel sl, ActiveArena arena) {
        BlockPos altarPos = arena.altarPos;
        if (altarPos == null) {
            altarPos = arena.center.offset(0, 1, WezaemonArenaBuilder.ALTAR_OFFSET_Z);
        }
        if (sl.getBlockEntity(altarPos) instanceof WezaemonAltarBlockEntity altarBe) {
            altarBe.resetToSealed();
        }
    }

    private static boolean isBossOrKirinActive(ServerLevel sl, ActiveArena arena) {
        if (arena.bossUuid != null) {
            Entity e = sl.getEntity(arena.bossUuid);
            if (e instanceof WezaemonBossEntity boss
                    && boss.isAlive()
                    && boss.getWezaemonState() != WezaemonState.DEFEATED) {
                return true;
            }
        }
        AABB box = new AABB(arena.center).inflate(ARENA_RADIUS + 20.0, 32.0, ARENA_RADIUS + 20.0);
        if (!sl.getEntitiesOfClass(WezaemonBossEntity.class, box,
                b -> b.isAlive() && b.getWezaemonState() != WezaemonState.DEFEATED).isEmpty()) {
            return true;
        }
        return !sl.getEntitiesOfClass(KirinGolemEntity.class, box, KirinGolemEntity::isAlive).isEmpty();
    }

    private static void spawnMoonlitPetalsAndMist(ServerLevel sl, ActiveArena arena) {
        RandomSource rng = sl.getRandom();
        double cx = arena.center.getX() + 0.5;
        double cy = arena.center.getY() + 1.0;
        double cz = arena.center.getZ() + 0.5;

        // Continuous drifting cherry blossom petals across the 34-block courtyard
        for (int i = 0; i < 6; i++) {
            double ang = rng.nextDouble() * Mth.TWO_PI;
            double rad = Math.sqrt(rng.nextDouble()) * (ARENA_RADIUS - 1.5);
            double px = cx + Math.cos(ang) * rad;
            double pz = cz + Math.sin(ang) * rad;
            double py = cy + 6.5 + rng.nextDouble() * 11.0;
            sl.sendParticles(ParticleTypes.CHERRY_LEAVES, px, py, pz, 1, 0.35, 0.25, 0.35, 0.015);
        }

        // Low-lying moonlit mist & faint silver-cyan starlight motes
        if (arena.tickCounter % 4 == 0) {
            for (int i = 0; i < 4; i++) {
                double ang = rng.nextDouble() * Mth.TWO_PI;
                double rad = Math.sqrt(rng.nextDouble()) * (ARENA_RADIUS - 2.0);
                double px = cx + Math.cos(ang) * rad;
                double pz = cz + Math.sin(ang) * rad;
                sl.sendParticles(ParticleTypes.CLOUD, px, cy + 0.18, pz, 1, 0.85, 0.06, 0.85, 0.004);
                if (i == 0) {
                    sl.sendParticles(ParticleTypes.END_ROD, px, cy + 0.4 + rng.nextDouble() * 2.4, pz,
                            1, 0.25, 0.25, 0.25, 0.008);
                }
            }
        }
    }

    /** Translucent cyan perimeter energy wall particles (`SOUL_FIRE_FLAME` / `END_ROD`) orbiting `R = 34`. */
    private static void spawnPerimeterBarrierParticles(ServerLevel sl, ActiveArena arena) {
        double cx = arena.center.getX() + 0.5;
        double cy = arena.center.getY() + 1.0;
        double cz = arena.center.getZ() + 0.5;
        double baseAng = (arena.tickCounter * 0.045) % Mth.TWO_PI;
        int samples = 12;
        for (int i = 0; i < samples; i++) {
            double ang = baseAng + (i * Mth.TWO_PI) / samples;
            double px = cx + Math.cos(ang) * ARENA_RADIUS;
            double pz = cz + Math.sin(ang) * ARENA_RADIUS;
            double py = cy + 0.6 + ((arena.tickCounter * 0.14 + i * 0.7) % 5.8);
            sl.sendParticles((i & 1) == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.END_ROD,
                    px, py, pz, 1, 0.12, 0.25, 0.12, 0.006);
        }
    }

    /** Celebratory 30-second cherry blossom shower after Wezaemon's defeat (normal sky & open arena!). */
    private static void spawnVictoryCherryShower(ServerLevel sl, ActiveArena arena) {
        RandomSource rng = sl.getRandom();
        double cx = arena.center.getX() + 0.5;
        double cy = arena.center.getY() + 1.0;
        double cz = arena.center.getZ() + 0.5;
        for (int i = 0; i < 10; i++) {
            double ang = rng.nextDouble() * Mth.TWO_PI;
            double rad = Math.sqrt(rng.nextDouble()) * (ARENA_RADIUS - 1.0);
            double px = cx + Math.cos(ang) * rad;
            double pz = cz + Math.sin(ang) * rad;
            double py = cy + 5.5 + rng.nextDouble() * 12.0;
            sl.sendParticles(ParticleTypes.CHERRY_LEAVES, px, py, pz, 1, 0.45, 0.35, 0.45, 0.02);
        }
        if (arena.tickCounter % 6 == 0) {
            sl.sendParticles(ParticleTypes.END_ROD, cx, cy + 1.6, cz, 3, 1.8, 1.2, 1.8, 0.02);
        }
    }

    private static void enforceArenaContainment(ServerLevel sl, ActiveArena arena) {
        double cx = arena.center.getX() + 0.5;
        double cy = arena.center.getY() + 1.0;
        double cz = arena.center.getZ() + 0.5;
        AABB searchBox = new AABB(cx - 48.0, cy - 16.0, cz - 48.0, cx + 48.0, cy + 36.0, cz + 48.0);

        for (WezaemonBossEntity boss : sl.getEntitiesOfClass(WezaemonBossEntity.class, searchBox, WezaemonBossEntity::isAlive)) {
            if (!boss.isMergedIntoKirin() && !boss.isPassenger()) {
                containEntity(sl, boss, cx, cy, cz, ARENA_RADIUS - 1.2, false);
            }
        }

        for (KirinGolemEntity kirin : sl.getEntitiesOfClass(KirinGolemEntity.class, searchBox, KirinGolemEntity::isAlive)) {
            containEntity(sl, kirin, cx, cy, cz, ARENA_RADIUS - 2.0, false);
        }

        for (ServerPlayer sp : sl.getEntitiesOfClass(ServerPlayer.class, searchBox, p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
            double dx = sp.getX() - cx;
            double dz = sp.getZ() - cz;
            double dist = Math.hypot(dx, dz);
            if (dist > ARENA_RADIUS - 0.6 && dist < ARENA_RADIUS + 3.5) {
                containEntity(sl, sp, cx, cy, cz, ARENA_RADIUS - 0.85, true);
            }
        }
    }

    private static void containEntity(ServerLevel sl, Entity entity,
                                      double cx, double cy, double cz, double maxRadius, boolean isPlayer) {
        double dx = entity.getX() - cx;
        double dz = entity.getZ() - cz;
        double dist = Math.hypot(dx, dz);
        if (dist <= maxRadius || dist < 1e-4) {
            return;
        }
        double nx = dx / dist;
        double nz = dz / dist;
        double clampedX = cx + nx * (maxRadius - 0.25);
        double clampedZ = cz + nz * (maxRadius - 0.25);
        double clampedY = Math.max(cy, entity.getY());

        if (isPlayer && entity instanceof ServerPlayer sp) {
            sp.setDeltaMovement(new Vec3(-nx * 0.45, Math.max(0.08, sp.getDeltaMovement().y), -nz * 0.45));
            sp.hurtMarked = true;
            if (dist > maxRadius + 0.65) {
                sp.teleportTo(clampedX, clampedY, clampedZ);
            }
            if (sp.tickCount % 6 == 0) {
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                        6, 0.3, 0.5, 0.3, 0.03);
                sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.65F, 1.35F);
            }
        } else {
            entity.setPos(clampedX, clampedY, clampedZ);
            Vec3 vel = entity.getDeltaMovement();
            double outward = vel.x * nx + vel.z * nz;
            if (outward > 0.0) {
                entity.setDeltaMovement(vel.x - nx * outward * 1.4, vel.y, vel.z - nz * outward * 1.4);
            }
        }
    }

    // =========================================================================
    // CANON TOMBGUARD STAT EQUALIZATION ("EQUALIZER FIELD", R <= 34 BLOCKS)
    // =========================================================================
    private static void tickEqualizerField(ServerLevel sl, ActiveArena arena) {
        double cx = arena.center.getX() + 0.5;
        double cy = arena.center.getY() + 1.0;
        double cz = arena.center.getZ() + 0.5;
        double eqRadiusSq = ARENA_RADIUS * ARENA_RADIUS;

        Set<UUID> insideNow = new HashSet<>();
        for (ServerPlayer sp : sl.players()) {
            if (!sp.isAlive() || sp.isSpectator()) {
                continue;
            }
            double dx = sp.getX() - cx;
            double dz = sp.getZ() - cz;
            if (dx * dx + dz * dz <= eqRadiusSq) {
                insideNow.add(sp.getUUID());
                boolean newlyEntered = !arena.equalizedPlayers.contains(sp.getUUID());
                applyOrMaintainEqualization(sp, newlyEntered);
                if (newlyEntered) {
                    arena.equalizedPlayers.add(sp.getUUID());
                    ModNetworking.sendWezaemonArenaSync(sp,
                            new WezaemonArenaSyncPayload(true, true, cx, cy, cz, ARENA_RADIUS));
                    arena.syncedPlayers.add(sp.getUUID());
                    sp.displayClientMessage(Component.literal(
                            "§b⚖ Tombguard's Oath: Stats Equalized §7(40 HP · 14 Armor · +15% Speed · No Flight)"), true);
                    sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                            SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.55F, 1.45F);
                }
            }
        }

        // Cleanly restore any player who exited R > 34, died, switched to spectator, or changed dimension!
        Iterator<UUID> it = arena.equalizedPlayers.iterator();
        while (it.hasNext()) {
            UUID id = it.next();
            if (!insideNow.contains(id)) {
                it.remove();
                ServerPlayer sp = sl.getServer().getPlayerList().getPlayer(id);
                if (sp != null) {
                    restorePlayerEqualization(sp, true);
                    boolean stillNearby = sp.level() == sl
                            && sp.distanceToSqr(cx, cy, cz) <= (ARENA_RADIUS + 48.0) * (ARENA_RADIUS + 48.0);
                    ModNetworking.sendWezaemonArenaSync(sp,
                            new WezaemonArenaSyncPayload(stillNearby, false, cx, cy, cz, ARENA_RADIUS));
                } else {
                    EQUALIZED_PLAYERS.remove(id);
                }
            }
        }
    }

    private static void applyOrMaintainEqualization(ServerPlayer sp, boolean onEntry) {
        UUID id = sp.getUUID();
        EqualizedPlayerState st = EQUALIZED_PLAYERS.get(id);
        if (st == null) {
            st = new EqualizedPlayerState(sp.getAbilities().mayfly);
            EQUALIZED_PLAYERS.put(id, st);
        }

        // 1. Max Health Normalization: strictly clamp GENERIC_MAX_HEALTH to 40.0 HP (20 hearts)
        AttributeInstance maxHpAttr = sp.getAttribute(Attributes.MAX_HEALTH);
        if (maxHpAttr != null) {
            float prevMax = Math.max(1.0F, sp.getMaxHealth());
            float hpRatio = Mth.clamp(sp.getHealth() / prevMax, 0.0F, 1.0F);
            if (onEntry || Math.abs(maxHpAttr.getValue() - EQUALIZED_MAX_HEALTH) > 0.05) {
                maxHpAttr.removeModifier(EQUALIZER_HEALTH_MOD);
                double unclampedMax = Math.max(1.0, maxHpAttr.getValue());
                double mult = (EQUALIZED_MAX_HEALTH / unclampedMax) - 1.0;
                if (Math.abs(mult) > 1e-5) {
                    maxHpAttr.addTransientModifier(new AttributeModifier(
                            EQUALIZER_HEALTH_MOD, mult, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
                if (onEntry) {
                    sp.setHealth(Math.max(1.0F, Math.min((float) EQUALIZED_MAX_HEALTH, hpRatio * (float) EQUALIZED_MAX_HEALTH)));
                } else if (sp.getHealth() > (float) EQUALIZED_MAX_HEALTH) {
                    sp.setHealth((float) EQUALIZED_MAX_HEALTH);
                }
            }
        }

        // 2. Armor Cap: cap effective GENERIC_ARMOR at 14.0 (never boosts players below 14.0)
        AttributeInstance armorAttr = sp.getAttribute(Attributes.ARMOR);
        if (armorAttr != null) {
            if (onEntry || armorAttr.getValue() > EQUALIZED_ARMOR_CAP + 0.05
                    || (armorAttr.hasModifier(EQUALIZER_ARMOR_MOD) && armorAttr.getValue() < EQUALIZED_ARMOR_CAP - 0.05)) {
                armorAttr.removeModifier(EQUALIZER_ARMOR_MOD);
                double unclampedArmor = armorAttr.getValue();
                if (unclampedArmor > EQUALIZED_ARMOR_CAP) {
                    double mult = (EQUALIZED_ARMOR_CAP / unclampedArmor) - 1.0;
                    armorAttr.addTransientModifier(new AttributeModifier(
                            EQUALIZER_ARMOR_MOD, mult, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
            }
        }

        // 3. +15% Base Movement Speed for responsive dodging
        AttributeInstance speedAttr = sp.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speedAttr != null && !speedAttr.hasModifier(EQUALIZER_SPEED_MOD)) {
            speedAttr.addTransientModifier(new AttributeModifier(
                    EQUALIZER_SPEED_MOD, EQUALIZED_SPEED_BONUS, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }

        // 4. Flight Restriction: disable Creative, modded wing flight, and Elytra gliding inside the barrier!
        if (sp.getAbilities().mayfly || sp.getAbilities().flying) {
            if (sp.getAbilities().mayfly && !st.savedMayfly && sp.isCreative()) {
                st.savedMayfly = true;
            }
            sp.getAbilities().mayfly = false;
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            sp.fallDistance = 0.0F;
        }
        if (sp.isFallFlying()) {
            sp.stopFallFlying();
            sp.fallDistance = 0.0F;
        }
    }

    private static void restorePlayerEqualization(ServerPlayer sp, boolean notify) {
        EqualizedPlayerState st = EQUALIZED_PLAYERS.remove(sp.getUUID());
        AttributeInstance maxHpAttr = sp.getAttribute(Attributes.MAX_HEALTH);
        boolean hadAny = (st != null);

        if (maxHpAttr != null && maxHpAttr.hasModifier(EQUALIZER_HEALTH_MOD)) {
            hadAny = true;
            float eqMax = Math.max(1.0F, sp.getMaxHealth());
            float ratio = Mth.clamp(sp.getHealth() / eqMax, 0.0F, 1.0F);
            maxHpAttr.removeModifier(EQUALIZER_HEALTH_MOD);
            if (sp.isAlive()) {
                float restoredMax = Math.max(1.0F, sp.getMaxHealth());
                sp.setHealth(Math.min(restoredMax, Math.max(1.0F, ratio * restoredMax)));
            }
        }

        AttributeInstance armorAttr = sp.getAttribute(Attributes.ARMOR);
        if (armorAttr != null && armorAttr.hasModifier(EQUALIZER_ARMOR_MOD)) {
            hadAny = true;
            armorAttr.removeModifier(EQUALIZER_ARMOR_MOD);
        }

        AttributeInstance speedAttr = sp.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speedAttr != null && speedAttr.hasModifier(EQUALIZER_SPEED_MOD)) {
            hadAny = true;
            speedAttr.removeModifier(EQUALIZER_SPEED_MOD);
        }

        // Restore flight ability cleanly for Creative players or players who had flight before entering!
        boolean shouldAllowFlight = sp.isCreative() || sp.isSpectator() || (st != null && st.savedMayfly);
        if (shouldAllowFlight && !sp.getAbilities().mayfly) {
            sp.getAbilities().mayfly = true;
            sp.onUpdateAbilities();
        }

        if (notify && hadAny && sp.isAlive()) {
            sp.displayClientMessage(Component.literal("§a✦ Tombguard's Oath lifted — original stats & flight restored."), true);
        }
    }

    private static void clearEqualizationForArena(ServerLevel sl, ActiveArena arena) {
        for (UUID id : arena.equalizedPlayers) {
            ServerPlayer sp = sl.getServer().getPlayerList().getPlayer(id);
            if (sp != null) {
                restorePlayerEqualization(sp, true);
            } else {
                EQUALIZED_PLAYERS.remove(id);
            }
        }
        arena.equalizedPlayers.clear();
    }

    private static void syncArenaToNearbyPlayers(ServerLevel sl, ActiveArena arena) {
        double cx = arena.center.getX() + 0.5;
        double cy = arena.center.getY() + 1.0;
        double cz = arena.center.getZ() + 0.5;
        double syncRadiusSq = (ARENA_RADIUS + 48.0) * (ARENA_RADIUS + 48.0);
        WezaemonArenaSyncPayload inactivePayload = new WezaemonArenaSyncPayload(false, false, cx, cy, cz, ARENA_RADIUS);

        for (ServerPlayer sp : sl.players()) {
            double d2 = sp.distanceToSqr(cx, cy, cz);
            if (d2 <= syncRadiusSq) {
                boolean eq = arena.equalizedPlayers.contains(sp.getUUID());
                ModNetworking.sendWezaemonArenaSync(sp, new WezaemonArenaSyncPayload(true, eq, cx, cy, cz, ARENA_RADIUS));
                arena.syncedPlayers.add(sp.getUUID());
            } else if (arena.syncedPlayers.remove(sp.getUUID())) {
                ModNetworking.sendWezaemonArenaSync(sp, inactivePayload);
            }
        }
    }

    private static void clearArenaForPlayers(ServerLevel sl, ActiveArena arena) {
        clearEqualizationForArena(sl, arena);
        WezaemonArenaSyncPayload inactivePayload = new WezaemonArenaSyncPayload(
                false, false, arena.center.getX() + 0.5, arena.center.getY() + 1.0, arena.center.getZ() + 0.5, ARENA_RADIUS);
        for (UUID id : arena.syncedPlayers) {
            ServerPlayer sp = sl.getServer().getPlayerList().getPlayer(id);
            if (sp != null) {
                ModNetworking.sendWezaemonArenaSync(sp, inactivePayload);
            }
        }
        arena.syncedPlayers.clear();
    }
}
