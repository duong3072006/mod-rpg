package com.abyssalrpg.weapon.cultivation.frostsword;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Server-authoritative Cultivation State Machine for **Băng Hồn Cổ Kiếm (`abyssalrpg:frost_soul_sword`)**:
 * Manages all 4 Xianxia arts cleanly in complete isolation from every existing weapon/boss in the mod!
 */
public final class FrostSwordCultivationManager {
    public static final int MOUNT_DURATION_TICKS = 8;
    public static final int BOOST_DURATION_TICKS = 30;     // 1.5s
    public static final int BOOST_COOLDOWN_TICKS = 60;     // 3.0s
    public static final int FALL_GRACE_TICKS = 50;         // 2.5s safe landing immunity
    public static final int MYRIAD_COOLDOWN_TICKS = 400;   // 20.0s
    public static final double SLASH_LOCK_RANGE = 20.0;
    public static final double MYRIAD_CAST_RANGE = 36.0;

    private static final Map<UUID, PlayerCultivationState> STATES = new HashMap<>();
    private static final ThreadLocal<Float> ACTIVE_ARMOR_PIERCE = ThreadLocal.withInitial(() -> 0.0F);

    public static float getActiveArmorPierce() {
        return ACTIVE_ARMOR_PIERCE.get();
    }

    /**
     * Live base sword attack power for all **Băng Hồn Cổ Kiếm** skills (`>= 25.0`, scales with Sharpness/Strength buffs):
     * - Telekinetic sword strikes: `0.8x` (`20.0` base)
     * - Skill hits (Guard + Myriad rain): `0.6x` (`15.0` base)
     * - Colossal Sword finisher: `1.2x` (`30.0` base)
     */
    public static float getBaseSwordAttack(ServerPlayer owner) {
        return (float) Math.max(FrostSoulSwordItem.ATTACK_DAMAGE,
                owner.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE));
    }

    /**
     * Deals Frost Sword skill damage with:
     * - `40%` Skill Critical Strike chance (`+40%` Crit Damage -> `x1.40` on crit, with crisp vanilla crit particles + sound),
     * - exact {@code pierceFraction} (e.g. `0.20F` = 20%) armor pierce on BOTH Vanilla armored targets
     *   (via {@code FrostSwordArmorPierceMixin}) AND custom {@link com.abyssalrpg.api.BossDefenseHolder}
     *   mythic bosses — 100% isolated inside `frostsword` with ZERO edits to boss or shared mixin classes!
     */
    public static boolean hurtWithArmorPierce(LivingEntity target, net.minecraft.world.damagesource.DamageSource source,
                                              float rawDamage, float pierceFraction) {
        if (rawDamage <= 0.0F) return false;
        float clampedPierce = Mth.clamp(pierceFraction, 0.0F, 0.90F);

        boolean isCrit = target.getRandom().nextFloat() < FrostSoulSwordItem.SKILL_CRIT_CHANCE;
        float damageBeforeArmor = isCrit ? rawDamage * FrostSoulSwordItem.SKILL_CRIT_DAMAGE_MULT : rawDamage;

        float effectiveRaw = damageBeforeArmor;
        if (clampedPierce > 0.0F && target instanceof com.abyssalrpg.api.BossDefenseHolder holder
                && holder.getBossDefense() > 0.0F) {
            float desiredPostArmor = evalBossPostDefense(holder, damageBeforeArmor, clampedPierce);
            float normalPostArmor = evalBossPostDefense(holder, damageBeforeArmor, 0.0F);
            if (desiredPostArmor > normalPostArmor + 1e-4F) {
                // Monotonic bisection solves exact pre-mitigation raw so BossDefenseHolder yields exact 20%-pierced damage!
                float lo = damageBeforeArmor;
                float hi = damageBeforeArmor * 2.5F;
                while (evalBossPostDefense(holder, hi, 0.0F) < desiredPostArmor && hi < damageBeforeArmor * 8.0F) {
                    hi *= 1.5F;
                }
                for (int i = 0; i < 8; i++) {
                    float mid = 0.5F * (lo + hi);
                    if (evalBossPostDefense(holder, mid, 0.0F) < desiredPostArmor) {
                        lo = mid;
                    } else {
                        hi = mid;
                    }
                }
                effectiveRaw = 0.5F * (lo + hi);
            }
        }

        float prev = ACTIVE_ARMOR_PIERCE.get();
        ACTIVE_ARMOR_PIERCE.set(clampedPierce);
        boolean hit;
        try {
            hit = target.hurt(source, effectiveRaw);
        } finally {
            ACTIVE_ARMOR_PIERCE.set(prev);
        }
        if (hit && isCrit && target.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.CRIT,
                    target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ(),
                    4, 0.35, 0.35, 0.35, 0.15);
            sl.playSound(null, target.getX(), target.getY() + 0.8, target.getZ(),
                    SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS,
                    0.60F, 1.20F + target.getRandom().nextFloat() * 0.14F);
        }
        return hit;
    }

    private static float evalBossPostDefense(com.abyssalrpg.api.BossDefenseHolder holder, float raw, float pierce) {
        float def = Math.max(0.0F, holder.getBossDefense()) * (1.0F - pierce);
        float tough = Math.max(0.0F, holder.getBossToughness()) * (1.0F - pierce);
        float maxRed = Mth.clamp(holder.getMaxDamageReduction(), 0.0F, 0.90F) * (1.0F - pierce);
        float maxPoints = maxRed * 25.0F;
        float denom = 2.0F + tough / 4.0F;
        float points = Mth.clamp(Math.max(def / 5.0F, def - Math.max(0.0F, raw) / denom), 0.0F, maxPoints);
        float reduced = raw * (1.0F - points / 25.0F);
        return Math.max(Math.max(0.0F, holder.getMinDamagePerHit()), reduced);
    }

    private static final class PlayerCultivationState {
        boolean flying = false;
        int mountTicks = 0;       // 0 -> 8 mounting transition
        int dismountTicks = 0;    // smooth return-to-hand recall after cancelling flight
        int boostTicks = 0;
        int boostCooldown = 0;
        int fallGraceTicks = 0;

        float inputForward = 0.0F;
        float inputStrafe = 0.0F;
        float inputVertical = 0.0F;
        float lastYawDeg = 0.0F;
        float bankRollDeg = 0.0F;
        float flightPitchDeg = 0.0F;

        boolean guardToggledOn = false;
        int guardLaunchThrottle = 0;
        final int[] guardEntityIds = {-1, -1, -1};

        int activeFlyingSwordId = -1;
        int comboStep = 0;
        int comboAnimTicks = 0;

        int activeFormationId = -1;
        int ultCooldownTicks = 0;

        int syncTickCounter = 0;
    }

    private FrostSwordCultivationManager() {}

    public static void registerEvents() {
        ServerTickEvents.END_SERVER_TICK.register(FrostSwordCultivationManager::tickServer);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
            if (entity instanceof ServerPlayer sp && source.getEntity() instanceof LivingEntity attacker && attacker != sp) {
                onOwnerDamaged(sp, attacker);
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> cleanupPlayer(handler.getPlayer()));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldP, newP, alive) -> cleanupPlayer(newP));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, o, d) -> cleanupPlayer(p));
    }

    /** Client-side hook registered by FrostSwordClientState so common Player pose mixin stays 100% side-safe! */
    public static volatile Predicate<net.minecraft.world.entity.player.Player> clientRidingPoseCheck = p -> false;

    public static boolean isPlayerFlying(UUID uuid) {
        PlayerCultivationState st = STATES.get(uuid);
        return st != null && st.flying;
    }

    public static boolean isPlayerFlyingAnySide(net.minecraft.world.entity.player.Player player) {
        if (player.level().isClientSide) {
            return clientRidingPoseCheck.test(player);
        }
        return isPlayerFlying(player.getUUID());
    }

    public static boolean hasFallImmunity(UUID uuid) {
        PlayerCultivationState st = STATES.get(uuid);
        return st != null && (st.flying || st.fallGraceTicks > 0 || st.activeFormationId >= 0);
    }

    public static boolean isGuardActive(ServerPlayer player) {
        PlayerCultivationState st = STATES.get(player.getUUID());
        boolean offhandAuto = player.getOffhandItem().is(FrostSwordRegistry.FROST_SOUL_SWORD);
        return offhandAuto || (st != null && st.guardToggledOn && FrostSoulSwordItem.isHoldingFrostSword(player));
    }

    public static boolean canGuardLaunchNow(ServerPlayer player) {
        PlayerCultivationState st = STATES.get(player.getUUID());
        if (st == null || st.guardLaunchThrottle > 0) return false;
        st.guardLaunchThrottle = 8; // Launch guard swords sequentially instead of all 3 at once
        return true;
    }

    public static void handleActionPacket(ServerPlayer player, FrostSwordActionC2SPayload p) {
        switch (p.action()) {
            case FrostSwordActionC2SPayload.ACTION_TOGGLE_FLIGHT -> toggleSwordFlight(player);
            case FrostSwordActionC2SPayload.ACTION_FLIGHT_BOOST -> triggerFlightBoost(player);
            case FrostSwordActionC2SPayload.ACTION_TELEKINETIC_SLASH -> triggerTelekineticSlash(player);
            case FrostSwordActionC2SPayload.ACTION_TOGGLE_GUARD -> toggleSwordGuard(player);
            case FrostSwordActionC2SPayload.ACTION_CAST_MYRIAD -> tryCastMyriadSwords(player);
            case FrostSwordActionC2SPayload.ACTION_FLIGHT_INPUT -> {
                PlayerCultivationState st = STATES.computeIfAbsent(player.getUUID(), k -> new PlayerCultivationState());
                st.inputForward = Mth.clamp(p.forward(), -1.0F, 1.0F);
                st.inputStrafe = Mth.clamp(p.strafe(), -1.0F, 1.0F);
                st.inputVertical = Mth.clamp(p.vertical(), -1.0F, 1.0F);
            }
            default -> {}
        }
    }

    // =========================================================================
    // SKILL 1: NGỰ KIẾM PHI HÀNH (SWORD SOARING FLIGHT)
    // =========================================================================
    public static void toggleSwordFlight(ServerPlayer player) {
        PlayerCultivationState st = STATES.computeIfAbsent(player.getUUID(), k -> new PlayerCultivationState());
        if (st.flying) {
            stopSwordFlight(player, st, true);
            return;
        }
        if (!FrostSoulSwordItem.isHoldingFrostSword(player) || player.isSpectator() || player.isPassenger()) {
            return;
        }
        st.flying = true;
        st.mountTicks = 0;
        st.dismountTicks = 0;
        st.lastYawDeg = player.getYRot();
        st.bankRollDeg = 0.0F;
        st.flightPitchDeg = 0.0F;
        st.fallGraceTicks = FALL_GRACE_TICKS;
        player.setNoGravity(true);
        player.resetFallDistance();
        // Gentle initial upward lift so boots hover cleanly on the 1.85x sword above ground
        Vec3 v = player.getDeltaMovement();
        player.setDeltaMovement(v.x, Math.max(v.y, 0.36), v.z);
        player.hurtMarked = true;

        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.15F, 1.45F);
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.9F, 1.35F);

        FrostSwordNetwork.broadcastVfx(player.serverLevel(), player.getX(), player.getY(), player.getZ(),
                new FrostSwordVfxS2CPayload(FrostSwordVfxS2CPayload.VFX_MOUNT_RING, player.getId(),
                        player.getX(), player.getY() + 0.06, player.getZ(), player.getYRot(), 0.0F, 0.0F, 2.0F));
        syncPlayerState(player, st);
    }

    private static void stopSwordFlight(ServerPlayer player, PlayerCultivationState st, boolean playSound) {
        if (!st.flying) return;
        st.flying = false;
        st.boostTicks = 0;
        st.mountTicks = 0;
        st.dismountTicks = 8;
        st.fallGraceTicks = FALL_GRACE_TICKS; // 2.5s safe landing fall immunity!
        st.bankRollDeg = 0.0F;
        st.flightPitchDeg = 0.0F;
        player.setNoGravity(false);
        player.resetFallDistance();

        if (playSound) {
            player.serverLevel().playSound(null, player.getX(), player.getY() + 0.8, player.getZ(),
                    SoundEvents.AMETHYST_BLOCK_STEP, SoundSource.PLAYERS, 0.85F, 1.55F);
        }
        syncPlayerState(player, st);
    }

    public static void triggerFlightBoost(ServerPlayer player) {
        PlayerCultivationState st = STATES.get(player.getUUID());
        if (st == null || !st.flying || st.boostCooldown > 0) return;

        st.boostTicks = BOOST_DURATION_TICKS;
        st.boostCooldown = BOOST_COOLDOWN_TICKS;
        Vec3 look = player.getLookAngle().normalize();
        player.setDeltaMovement(look.scale(1.48));
        player.hurtMarked = true;

        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.TRIDENT_RIPTIDE_2.value(), SoundSource.PLAYERS, 1.15F, 1.45F);
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.65F);

        FrostSwordNetwork.broadcastVfx(player.serverLevel(), player.getX(), player.getY(), player.getZ(),
                new FrostSwordVfxS2CPayload(FrostSwordVfxS2CPayload.VFX_BOOST_RING, player.getId(),
                        player.getX() - look.x * 1.1, player.getY() + 0.15 - look.y * 0.7, player.getZ() - look.z * 1.1,
                        player.getYRot(), player.getXRot(), 0.0F, 1.65F));
        syncPlayerState(player, st);
    }

    // =========================================================================
    // SKILL 2: NGỰ KIẾM CÔNG KÍCH (TELEKINETIC 3-HIT FLYING SLASH)
    // =========================================================================
    public static void triggerTelekineticSlash(ServerPlayer player) {
        if (!FrostSoulSwordItem.isHoldingFrostSword(player) || player.isSpectator()) return;
        PlayerCultivationState st = STATES.computeIfAbsent(player.getUUID(), k -> new PlayerCultivationState());
        if (st.activeFormationId >= 0) return; // Don't overlap during Myriad Swords Ultimate

        ServerLevel sl = player.serverLevel();
        LivingEntity locked = findConeLockTarget(player, SLASH_LOCK_RANGE, 15.0);
        Vec3 aimPoint = (locked != null)
                ? locked.position().add(0.0, locked.getBbHeight() * 0.58, 0.0)
                : raycastLookPoint(player, SLASH_LOCK_RANGE);

        Entity existing = st.activeFlyingSwordId >= 0 ? sl.getEntity(st.activeFlyingSwordId) : null;
        if (existing instanceof FlyingFrostSwordEntity activeSword && activeSword.isAlive()) {
            if (activeSword.canChainNextCombo()) {
                activeSword.chainNextCombo(player, locked, aimPoint);
                st.comboStep = activeSword.getComboStep();
                st.comboAnimTicks = 16;
                syncPlayerState(player, st);
            }
            return;
        }

        // Launch fresh Hit 1 — Phi Kiếm Khai Phong! (Phantom mode if riding the real blade under feet!)
        FlyingFrostSwordEntity sword = new FlyingFrostSwordEntity(FrostSwordRegistry.FLYING_FROST_SWORD, sl);
        sword.initForHit1(player, locked, aimPoint, st.flying);
        sl.addFreshEntity(sword);

        st.activeFlyingSwordId = sword.getId();
        st.comboStep = 1;
        st.comboAnimTicks = 16;
        sl.playSound(null, player.getX(), player.getY() + 1.2, player.getZ(),
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 1.35F);
        sl.playSound(null, player.getX(), player.getY() + 1.2, player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85F, 1.55F);
        syncPlayerState(player, st);
    }

    // =========================================================================
    // SKILL 3: KIẾM HOÀN HỘ THỂ (ORBITING SWORD GUARD)
    // =========================================================================
    public static void toggleSwordGuard(ServerPlayer player) {
        if (!FrostSoulSwordItem.isHoldingFrostSword(player) || player.isSpectator()) return;
        PlayerCultivationState st = STATES.computeIfAbsent(player.getUUID(), k -> new PlayerCultivationState());
        st.guardToggledOn = !st.guardToggledOn;
        if (st.guardToggledOn) {
            ensureGuardSwordsSpawned(player, st);
            player.serverLevel().playSound(null, player.getX(), player.getY() + 1.2, player.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.05F, 1.5F);
            player.displayClientMessage(Component.translatable("message.abyssalrpg.frost_soul_sword.guard_on")
                    .withStyle(ChatFormatting.AQUA), true);
        } else {
            if (!player.getOffhandItem().is(FrostSwordRegistry.FROST_SOUL_SWORD)) {
                despawnGuardSwords(player.serverLevel(), st);
            }
            player.displayClientMessage(Component.translatable("message.abyssalrpg.frost_soul_sword.guard_off")
                    .withStyle(ChatFormatting.GRAY), true);
        }
        syncPlayerState(player, st);
    }

    private static void onOwnerDamaged(ServerPlayer owner, LivingEntity attacker) {
        if (!isGuardActive(owner)) return;
        PlayerCultivationState st = STATES.get(owner.getUUID());
        if (st == null || attacker.distanceToSqr(owner) > 12.0 * 12.0) return;
        ServerLevel sl = owner.serverLevel();
        for (int id : st.guardEntityIds) {
            if (id >= 0 && sl.getEntity(id) instanceof GuardFrostSwordEntity guard && guard.isAlive() && guard.isReadyToLaunch()) {
                guard.launchAt(owner, attacker);
                return;
            }
        }
    }

    // =========================================================================
    // SKILL 4: TUYỆT KỸ VẠN KIẾM QUY TÔNG (MYRIAD SWORDS RETURN)
    // =========================================================================
    public static void tryCastMyriadSwords(ServerPlayer player) {
        if (!FrostSoulSwordItem.isHoldingFrostSword(player) || player.isSpectator()) return;
        PlayerCultivationState st = STATES.computeIfAbsent(player.getUUID(), k -> new PlayerCultivationState());
        if (st.activeFormationId >= 0) return;

        if (st.ultCooldownTicks > 0) {
            String sec = String.format(Locale.ROOT, "%.1f", st.ultCooldownTicks / 20.0F);
            player.displayClientMessage(Component.translatable("message.abyssalrpg.frost_soul_sword.ult_cd", sec)
                    .withStyle(ChatFormatting.AQUA), true);
            return;
        }

        ServerLevel sl = player.serverLevel();
        // Priority 1: mob inside generous 22° crosshair cone up to 36 blocks
        LivingEntity primaryMob = findConeLockTarget(player, MYRIAD_CAST_RANGE, 22.0);
        Vec3 aimCenter;
        if (primaryMob != null) {
            aimCenter = primaryMob.position();
        } else {
            // Priority 2: closest mob within strike zone around aimed ground point
            Vec3 ray = raycastLookPoint(player, MYRIAD_CAST_RANGE);
            aimCenter = snapToGround(sl, ray);
            double searchR = MyriadSwordFormationEntity.MULTI_TARGET_RADIUS;
            AABB fallbackBox = new AABB(aimCenter.x - searchR, aimCenter.y - 4.0, aimCenter.z - searchR,
                    aimCenter.x + searchR, aimCenter.y + 8.0, aimCenter.z + searchR);
            List<LivingEntity> nearAim = sl.getEntitiesOfClass(LivingEntity.class, fallbackBox,
                    e -> e.isAlive() && e != player && !e.isAlliedTo(player) && e.isAttackable());
            double bestDistSq = Double.MAX_VALUE;
            for (LivingEntity c : nearAim) {
                double dSq = c.distanceToSqr(aimCenter);
                if (dSq < bestDistSq) {
                    bestDistSq = dSq;
                    primaryMob = c;
                }
            }
            // Priority 3: closest nearby enemy within 18b in front of caster so close fights never whiff!
            if (primaryMob == null) {
                Vec3 look = player.getLookAngle().normalize();
                AABB nearBox = player.getBoundingBox().inflate(18.0, 10.0, 18.0);
                List<LivingEntity> nearCaster = sl.getEntitiesOfClass(LivingEntity.class, nearBox,
                        e -> e.isAlive() && e != player && !e.isAlliedTo(player) && e.isAttackable());
                bestDistSq = Double.MAX_VALUE;
                for (LivingEntity c : nearCaster) {
                    Vec3 diff = c.position().subtract(player.position());
                    double dSq = diff.lengthSqr();
                    if (dSq > 1e-4 && diff.normalize().dot(look) > 0.15 && dSq < bestDistSq) {
                        bestDistSq = dSq;
                        primaryMob = c;
                    }
                }
            }
            if (primaryMob != null) {
                aimCenter = primaryMob.position();
            }
        }

        // Gather all enemy mobs in the strike zone to classify Single-Target (concentrated) vs Multi-Target (random rain)!
        double zoneR = MyriadSwordFormationEntity.MULTI_TARGET_RADIUS;
        AABB zoneBox = new AABB(aimCenter.x - zoneR, aimCenter.y - 6.0, aimCenter.z - zoneR,
                aimCenter.x + zoneR, aimCenter.y + 10.0, aimCenter.z + zoneR);
        List<LivingEntity> zoneTargets = sl.getEntitiesOfClass(LivingEntity.class, zoneBox,
                e -> e.isAlive() && e != player && !e.isAlliedTo(player) && e.isAttackable());

        Vec3 targetCenter;
        LivingEntity singleLocked = null;
        if (zoneTargets.size() == 1) {
            singleLocked = zoneTargets.get(0);
            targetCenter = singleLocked.position();
        } else if (zoneTargets.size() >= 2) {
            double sx = 0.0, sy = 0.0, sz = 0.0;
            for (LivingEntity m : zoneTargets) {
                sx += m.getX();
                sy += m.getY();
                sz += m.getZ();
            }
            double inv = 1.0 / zoneTargets.size();
            targetCenter = snapToGround(sl, new Vec3(sx * inv, sy * inv, sz * inv));
        } else {
            targetCenter = snapToGround(sl, aimCenter);
        }

        // Discard any hovering telekinetic combo sword cleanly before summoning the 50b sky formation
        if (st.activeFlyingSwordId >= 0) {
            Entity old = sl.getEntity(st.activeFlyingSwordId);
            if (old != null) old.discard();
            st.activeFlyingSwordId = -1;
        }

        MyriadSwordFormationEntity formation = new MyriadSwordFormationEntity(FrostSwordRegistry.MYRIAD_SWORD_FORMATION, sl);
        formation.init(player, targetCenter, singleLocked, zoneTargets);
        sl.addFreshEntity(formation);

        // Launch exclusive 5.0-second (100-tick) cinematic sky-pan cutscene & cast protection (hover + I-Frames) ONLY for caster!
        com.abyssalrpg.cinematic.SkillCutsceneServerManager.startCutsceneForPlayer(
                player, "myriad_swords_return", 100, 0.65, targetCenter);

        st.activeFormationId = formation.getId();
        st.ultCooldownTicks = MYRIAD_COOLDOWN_TICKS;
        st.fallGraceTicks = Math.max(st.fallGraceTicks, 180);
        player.displayClientMessage(Component.translatable("message.abyssalrpg.frost_soul_sword.ult_cast")
                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), true);
        syncPlayerState(player, st);
    }

    // =========================================================================
    // SERVER TICK LOOP
    // =========================================================================
    public static void tickServer(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            PlayerCultivationState st = STATES.get(player.getUUID());
            boolean holding = FrostSoulSwordItem.isHoldingFrostSword(player);
            boolean offhand = player.getOffhandItem().is(FrostSwordRegistry.FROST_SOUL_SWORD);

            if (st == null) {
                if (offhand) {
                    st = STATES.computeIfAbsent(player.getUUID(), k -> new PlayerCultivationState());
                } else {
                    continue;
                }
            }

            boolean prevDismounting = st.dismountTicks > 0;
            boolean prevComboAnim = st.comboAnimTicks > 0;
            boolean prevHadFlyingSword = st.activeFlyingSwordId >= 0;
            boolean prevHadFormation = st.activeFormationId >= 0;

            if (st.ultCooldownTicks > 0) st.ultCooldownTicks--;
            if (st.boostCooldown > 0) st.boostCooldown--;
            if (st.boostTicks > 0) st.boostTicks--;
            if (st.fallGraceTicks > 0) st.fallGraceTicks--;
            if (st.comboAnimTicks > 0) st.comboAnimTicks--;
            if (st.dismountTicks > 0) st.dismountTicks--;
            if (st.guardLaunchThrottle > 0) st.guardLaunchThrottle--;

            // Validate active entities
            ServerLevel sl = player.serverLevel();
            if (st.activeFlyingSwordId >= 0) {
                Entity e = sl.getEntity(st.activeFlyingSwordId);
                if (e == null || !e.isAlive()) {
                    st.activeFlyingSwordId = -1;
                    st.comboStep = 0;
                }
            }
            if (st.activeFormationId >= 0) {
                Entity e = sl.getEntity(st.activeFormationId);
                if (e == null || !e.isAlive()) {
                    st.activeFormationId = -1;
                }
            }

            // Sword Guard lifecycle (auto-active in offhand OR toggled with [G])
            if (isGuardActive(player) && player.isAlive() && !player.isSpectator()) {
                ensureGuardSwordsSpawned(player, st);
            } else {
                despawnGuardSwords(sl, st);
            }

            // Sword Soaring Flight physics & banking
            if (st.flying) {
                if (!holding || !player.isAlive() || player.isSpectator() || player.isPassenger()) {
                    stopSwordFlight(player, st, false);
                } else {
                    tickSwordFlightPhysics(player, st);
                }
            }

            // Immediate transition sync so client NEVER gets stuck on FLAG_DISMOUNTING / hidden sword!
            boolean transitionEnded = (prevDismounting && st.dismountTicks == 0)
                    || (prevComboAnim && st.comboAnimTicks == 0)
                    || (prevHadFlyingSword && st.activeFlyingSwordId < 0)
                    || (prevHadFormation && st.activeFormationId < 0);

            // Periodic sync (every 2 ticks while active, immediately on transition end, every 10 ticks while cooling down)
            st.syncTickCounter++;
            boolean active = st.flying || st.dismountTicks > 0 || st.activeFlyingSwordId >= 0
                    || st.activeFormationId >= 0 || st.comboAnimTicks > 0 || isGuardActive(player);
            if (transitionEnded) {
                syncPlayerState(player, st);
            } else if (active && (st.syncTickCounter % 2 == 0)) {
                syncPlayerState(player, st);
            } else if (!active && st.ultCooldownTicks > 0 && (st.syncTickCounter % 10 == 0)) {
                syncPlayerState(player, st);
            } else if (!active && st.ultCooldownTicks == 0 && st.fallGraceTicks == 0 && st.syncTickCounter >= 20) {
                syncPlayerState(player, st);
                STATES.remove(player.getUUID());
            }
        }
    }

    private static void tickSwordFlightPhysics(ServerPlayer player, PlayerCultivationState st) {
        if (st.mountTicks < MOUNT_DURATION_TICKS) {
            st.mountTicks++;
        }
        player.setNoGravity(true);
        player.resetFallDistance();

        // Smooth 360° camera-guided Sword Soaring velocity
        Vec3 look = player.getLookAngle();
        Vec3 flatFwd = new Vec3(look.x, 0.0, look.z);
        flatFwd = flatFwd.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0.0F, player.getYRot()) : flatFwd.normalize();
        Vec3 right = flatFwd.cross(new Vec3(0.0, 1.0, 0.0)).normalize();

        double baseSpeed = st.boostTicks > 0 ? 1.38 : 0.78;
        Vec3 wish = Vec3.ZERO;
        if (Math.abs(st.inputForward) > 0.01F) {
            // Follow full 3D camera pitch smoothly when flying forward!
            wish = wish.add(look.scale(st.inputForward * baseSpeed));
        }
        if (Math.abs(st.inputStrafe) > 0.01F) {
            wish = wish.add(right.scale(-st.inputStrafe * baseSpeed * 0.72));
        }
        if (Math.abs(st.inputVertical) > 0.01F) {
            double vSpd = st.inputVertical > 0.0F ? 0.56 : 0.42;
            wish = wish.add(0.0, st.inputVertical * vSpd, 0.0);
        } else if (Math.abs(st.inputForward) < 0.01F && Math.abs(st.inputStrafe) < 0.01F) {
            // Serene celestial hovering bob when stationary in mid-air
            wish = wish.add(0.0, Math.sin(player.tickCount * 0.14) * 0.018, 0.0);
        }

        // Exponential velocity smoothing (silky responsive Xianxia sword glide!)
        Vec3 cur = player.getDeltaMovement();
        double lerpFactor = st.boostTicks > 0 ? 0.34 : 0.24;
        Vec3 next = cur.lerp(wish, lerpFactor);
        player.setDeltaMovement(next);
        player.hurtMarked = true;

        // Dynamic banking (±24°) from turn rate + strafe input & gentle nose pitch!
        float yawDelta = Mth.wrapDegrees(player.getYRot() - st.lastYawDeg);
        st.lastYawDeg = player.getYRot();
        float targetRoll = Mth.clamp(-yawDelta * 2.2F - st.inputStrafe * 15.0F, -24.0F, 24.0F);
        float targetPitch = Mth.clamp((float) (-next.y * 28.0 + st.inputForward * Mth.clamp(player.getXRot() * 0.25F, -14.0F, 14.0F)), -22.0F, 22.0F);
        st.bankRollDeg = Mth.lerp(0.28F, st.bankRollDeg, targetRoll);
        st.flightPitchDeg = Mth.lerp(0.26F, st.flightPitchDeg, targetPitch);

        // Safe auto-dismount if player touches ground intentionally while descending (`Shift`)
        if (st.mountTicks >= MOUNT_DURATION_TICKS && st.inputVertical < -0.5F && player.onGround()) {
            stopSwordFlight(player, st, true);
        }
    }

    private static void ensureGuardSwordsSpawned(ServerPlayer owner, PlayerCultivationState st) {
        ServerLevel sl = owner.serverLevel();
        for (int i = 0; i < 3; i++) {
            Entity existing = st.guardEntityIds[i] >= 0 ? sl.getEntity(st.guardEntityIds[i]) : null;
            if (!(existing instanceof GuardFrostSwordEntity) || !existing.isAlive()) {
                GuardFrostSwordEntity guard = new GuardFrostSwordEntity(FrostSwordRegistry.GUARD_FROST_SWORD, sl);
                guard.init(owner, i);
                sl.addFreshEntity(guard);
                st.guardEntityIds[i] = guard.getId();
            }
        }
    }

    private static void despawnGuardSwords(ServerLevel sl, PlayerCultivationState st) {
        for (int i = 0; i < 3; i++) {
            if (st.guardEntityIds[i] >= 0) {
                Entity existing = sl.getEntity(st.guardEntityIds[i]);
                if (existing != null) existing.discard();
                st.guardEntityIds[i] = -1;
            }
        }
    }

    private static void syncPlayerState(ServerPlayer player, PlayerCultivationState st) {
        int flags = 0;
        if (st.flying) flags |= FrostSwordStateS2CPayload.FLAG_FLYING;
        if (st.boostTicks > 0) flags |= FrostSwordStateS2CPayload.FLAG_BOOSTING;
        if (isGuardActive(player)) flags |= FrostSwordStateS2CPayload.FLAG_GUARD_ACTIVE;
        if (st.dismountTicks > 0) flags |= FrostSwordStateS2CPayload.FLAG_DISMOUNTING;

        int ultPhase = 0;
        int ultPhaseTicks = 0;
        boolean ultActive = false;
        if (st.activeFormationId >= 0 && player.serverLevel().getEntity(st.activeFormationId) instanceof MyriadSwordFormationEntity mf && mf.isAlive()) {
            ultActive = true;
            flags |= FrostSwordStateS2CPayload.FLAG_ULT_CASTING;
            int age = mf.getFormationAge();
            ultPhase = mf.getPhaseForAge(age);
            ultPhaseTicks = age;
        }

        // Hide held sword in hand whenever it is mounted under feet, out in real Telekinetic Slash, or hovering in Ultimate!
        boolean realFlyingOut = false;
        if (st.activeFlyingSwordId >= 0 && player.serverLevel().getEntity(st.activeFlyingSwordId) instanceof FlyingFrostSwordEntity fs && fs.isAlive()) {
            realFlyingOut = !fs.isPhantom();
        }
        if (st.flying || realFlyingOut || ultActive) {
            flags |= FrostSwordStateS2CPayload.FLAG_SWORD_HIDDEN_IN_HAND;
        }

        FrostSwordStateS2CPayload payload = new FrostSwordStateS2CPayload(
                player.getId(), flags, st.mountTicks, st.boostTicks,
                st.comboStep, st.comboAnimTicks, ultPhase, ultPhaseTicks,
                st.ultCooldownTicks, st.bankRollDeg, st.flightPitchDeg
        );
        FrostSwordNetwork.broadcastState(player.serverLevel(), player, payload);
    }

    public static void cleanupPlayer(ServerPlayer player) {
        PlayerCultivationState st = STATES.remove(player.getUUID());
        if (st == null) return;
        if (st.flying) {
            player.setNoGravity(false);
            player.resetFallDistance();
        }
        ServerLevel sl = player.serverLevel();
        despawnGuardSwords(sl, st);
        if (st.activeFlyingSwordId >= 0) {
            Entity e = sl.getEntity(st.activeFlyingSwordId);
            if (e != null) e.discard();
        }
        if (st.activeFormationId >= 0) {
            Entity e = sl.getEntity(st.activeFormationId);
            if (e != null) e.discard();
        }
        // Broadcast clean empty state so clients immediately restore hand sword visibility
        FrostSwordNetwork.broadcastState(sl, player,
                new FrostSwordStateS2CPayload(player.getId(), 0, 0, 0, 0, 0, 0, 0, 0, 0.0F, 0.0F));
    }

    // =========================================================================
    // TARGETING & RAYCAST UTILITIES (ZERO BLOCK BREAKING)
    // =========================================================================
    private static @Nullable LivingEntity findConeLockTarget(ServerPlayer player, double maxRange, double coneHalfDeg) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        double minCos = Math.cos(coneHalfDeg * Mth.DEG_TO_RAD);

        AABB search = player.getBoundingBox().expandTowards(look.scale(maxRange)).inflate(4.5);
        List<LivingEntity> candidates = player.serverLevel().getEntitiesOfClass(LivingEntity.class, search,
                e -> e.isAlive() && e != player && !e.isAlliedTo(player) && e.isAttackable());

        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity c : candidates) {
            Vec3 center = c.position().add(0.0, c.getBbHeight() * 0.55, 0.0);
            Vec3 diff = center.subtract(eye);
            double dist = diff.length();
            if (dist < 0.4 || dist > maxRange) continue;
            double cos = diff.scale(1.0 / dist).dot(look);
            if (cos < minCos) continue;
            if (!player.hasLineOfSight(c)) continue;
            // Prioritize closest to crosshair center, then slightly closer distance
            double anglePenalty = (1.0 - cos) * 38.0;
            double score = anglePenalty + dist * 0.12;
            if (score < bestScore) {
                bestScore = score;
                best = c;
            }
        }
        return best;
    }

    private static Vec3 raycastLookPoint(ServerPlayer player, double maxRange) {
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().scale(maxRange));
        BlockHitResult hit = player.level().clip(new ClipContext(
                start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
    }

    private static Vec3 snapToGround(ServerLevel level, Vec3 point) {
        Vec3 top = new Vec3(point.x, point.y + 4.0, point.z);
        Vec3 bot = new Vec3(point.x, point.y - 24.0, point.z);
        BlockHitResult hit = level.clip(new ClipContext(
                top, bot, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        if (hit.getType() != HitResult.Type.MISS) {
            return new Vec3(point.x, hit.getLocation().y, point.z);
        }
        return point;
    }
}
