package com.abyssalrpg.client;

import com.abyssalrpg.client.anim.DualBladeAnimManager;
import com.abyssalrpg.client.renderer.vfx.DualBladeTrailRenderer;
import com.abyssalrpg.combat.DualBladeCombatHandler;
import com.abyssalrpg.combat.DualBladeMoveType;
import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.network.DualBladeComboPayload;
import com.abyssalrpg.network.DualBladeDashVfxPayload;
import com.abyssalrpg.network.DualBladeSlashC2SPayload;
import com.abyssalrpg.network.DualBladeVfxPayload;
import com.abyssalrpg.registry.ModEffects;
import com.abyssalrpg.registry.ModItems;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Cầu nối Client & bộ nhận diện Input Trigger đầy đủ cho Song Đao **Sung Jin-Woo (Shadow Assassin)**:
 * - `LMB` thường: Chuỗi 5 Hit **Shadow Assassin Combo**.
 * - `Hit 1/2 → Giữ chuột trái (>= 5t)`: **Vital Strike Rush** (6 hit xuyên giáp + xuất huyết).
 * - `Shift + LMB`: **Shadow Step Backstab** (Stealth + sau lưng 100% Crit + Stun `0.5s`).
 * - `Hit 1/2 → Đợi 0.25s → LMB`: **Ruler's Authority Dagger Toss** (ném 2 đoản đao xoay máy cưa 6b hút về tay).
 * - `Trên không → LMB ×3`: **Aerial Shadow Reaper** (Xoay ngang lơ lửng → Cuộn dọc 360° → Thiên Thạch Đen).
 * - `Giữ / Bấm Chuột Phải`: **Shadow Cross Block** / **Low Reverse Sweep Guard** / **Dagger Deflect Parry (`0.18s`)** / **Shadow Mirage Dodge** + mở khóa **Phản Công Đoạt Mệnh**.
 * - `Phím Kỹ Năng [R]`: **Tử Vong Liên Kích (Mutilation)**!
 */
public final class DualBladeClientState {
    private static final DustParticleOptions SHADOW_INDIGO =
            new DustParticleOptions(new Vector3f(0.294F, 0.000F, 0.510F), 0.92F);
    private static final DustParticleOptions SHADOW_VIOLET =
            new DustParticleOptions(new Vector3f(0.541F, 0.169F, 0.886F), 0.86F);
    private static final DustParticleOptions MONARCH_LIGHTNING =
            new DustParticleOptions(new Vector3f(0.580F, 0.000F, 0.827F), 1.08F);
    private static final DustParticleOptions BLOOD_DARK =
            new DustParticleOptions(new Vector3f(0.66F, 0.06F, 0.09F), 0.88F);
    private static final DustParticleOptions CRIT_VIOLET_WHITE =
            new DustParticleOptions(new Vector3f(0.92F, 0.78F, 1.00F), 1.05F);

    private static long lastSwingTick = -100L;
    private static long lastAirSwingTick = -100L;
    private static long parryCounterUntilTick = -1000L;
    private static boolean wasAttackKeyDown = false;
    private static int attackHoldTicks = 0;
    private static boolean vitalRushTriggeredThisHold = false;
    private static int localPredictedStep = 0;
    private static int localAirStep = 0;
    private static DualBladeMoveType lastLocalMove = DualBladeMoveType.COMBO_1;

    private DualBladeClientState() {}

    /** Được gọi từ `TogetsuClientState` khi người chơi bấm phím Kỹ Năng `[R]` / `[Mouse4]` lúc đang cầm Dual Knife! */
    public static void onSpecialSkillKeyPressed(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.screen != null || player.isSpectator()) return;
        if (!player.getMainHandItem().is(ModItems.DUAL_KNIFE)) return;
        ClientPlayNetworking.send(new DualBladeSlashC2SPayload(DualBladeSlashC2SPayload.ACTION_CAST_MUTILATION, -1));
    }

    private static DualBladeMoveType predictNextLocalMove(LocalPlayer player, boolean offhandOccupied, long tick) {
        if (offhandOccupied) {
            return DualBladeMoveType.COMBO_1;
        }
        if (tick <= parryCounterUntilTick) {
            return DualBladeMoveType.PARRY_LETHAL_COUNTER;
        }
        boolean airborne = !player.onGround() && !player.isInWater() && !player.isFallFlying() && !player.isPassenger();
        if (airborne) {
            if (tick - lastAirSwingTick > 24L) {
                localAirStep = 0;
            }
            return DualBladeMoveType.aerialByIndex(localAirStep);
        }
        if (player.isShiftKeyDown()) {
            return DualBladeMoveType.SHADOW_STEP_BACKSTAB;
        }
        long elapsed = tick - lastSwingTick;
        if ((lastLocalMove == DualBladeMoveType.COMBO_1 || lastLocalMove == DualBladeMoveType.COMBO_2)
                && elapsed >= DualBladeCombatHandler.DELAY_TOSS_MIN_TICKS
                && elapsed <= DualBladeCombatHandler.DELAY_TOSS_MAX_TICKS) {
            return DualBladeMoveType.RULERS_DAGGER_TOSS;
        }
        if (elapsed > 44L) {
            localPredictedStep = 0;
        }
        return DualBladeMoveType.comboByIndex(localPredictedStep);
    }

    private static void applyLocalMoveKinematics(LocalPlayer player, DualBladeMoveType move, boolean offhandOccupied, long tick) {
        lastLocalMove = move;
        if (move == DualBladeMoveType.PARRY_LETHAL_COUNTER) {
            parryCounterUntilTick = -1000L;
            localPredictedStep = 0;
        } else if (move == DualBladeMoveType.AIR_1_SPIN) {
            localAirStep = 1;
            lastAirSwingTick = tick;
            localPredictedStep = 0;
            Vec3 cur = player.getDeltaMovement();
            player.setDeltaMovement(cur.x * 0.65, 0.05, cur.z * 0.65);
        } else if (move == DualBladeMoveType.AIR_2_WHEEL) {
            localAirStep = 2;
            lastAirSwingTick = tick;
            localPredictedStep = 0;
            Vec3 cur = player.getDeltaMovement();
            player.setDeltaMovement(cur.x * 0.55, 0.05, cur.z * 0.55);
        } else if (move == DualBladeMoveType.AIR_3_METEOR) {
            localAirStep = 0;
            lastAirSwingTick = tick;
            localPredictedStep = 0;
            Vec3 fwd = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
            player.setDeltaMovement(fwd.x * 0.18, -1.40, fwd.z * 0.18);
        } else if (!offhandOccupied && move.isBasicCombo()) {
            localPredictedStep = (move.id + 1) % DualBladeMoveType.MAIN_COMBO_COUNT;
        } else {
            localPredictedStep = 0;
        }
    }

    public static void onClientAirSwing(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused() || mc.screen != null
                || player.isSpectator() || player.isHandsBusy()) {
            return;
        }
        if (!player.getMainHandItem().is(ModItems.DUAL_KNIFE)) return;

        long tick = DualBladeAnimManager.getClientTick();
        if (tick <= parryCounterUntilTick && player.getOffhandItem().isEmpty()) {
            triggerLocalParryCounter(player, tick);
            return;
        }
        if (player.isUsingItem()) return;

        DualBladeMoveType cur = DualBladeAnimManager.getMoveType(player.getId());
        if (cur.isLockedSkill() && DualBladeAnimManager.getAttackProgress(player.getId(), 0.0F) > 0.001F) {
            return;
        }

        double actualSpd = Math.max(1.2, player.getAttributeValue(Attributes.ATTACK_SPEED));
        long minInterval = Math.max(4L, Math.round(20.0 / actualSpd) - 2L);
        if (tick - lastSwingTick < minInterval) return;

        boolean offhandOccupied = !player.getOffhandItem().isEmpty();
        DualBladeMoveType move = predictNextLocalMove(player, offhandOccupied, tick);
        lastSwingTick = tick;
        float dur = DualBladeCombatHandler.computeComboDurationTicks(actualSpd, move);

        DualBladeAnimManager.triggerLocalOptimistic(player, move, dur, (float) (actualSpd / 2.5));
        applyLocalMoveKinematics(player, move, offhandOccupied, tick);
        ClientPlayNetworking.send(new DualBladeSlashC2SPayload(DualBladeSlashC2SPayload.ACTION_ATTACK, -1));
    }

    private static void triggerLocalParryCounter(LocalPlayer player, long tick) {
        parryCounterUntilTick = -1000L;
        lastSwingTick = tick;
        DualBladeAnimManager.triggerLocalOptimistic(player, DualBladeMoveType.PARRY_LETHAL_COUNTER,
                DualBladeMoveType.PARRY_LETHAL_COUNTER.baseDisplayTicks, 1.0F);
        applyLocalMoveKinematics(player, DualBladeMoveType.PARRY_LETHAL_COUNTER, false, tick);
        player.swing(InteractionHand.MAIN_HAND);
        player.resetAttackStrengthTicker();
        ClientPlayNetworking.send(new DualBladeSlashC2SPayload(DualBladeSlashC2SPayload.ACTION_PARRY_COUNTER, -1));
    }

    public static void tickClient(Minecraft mc) {
        DualBladeAnimManager.tickClient(mc);
        long tick = DualBladeAnimManager.getClientTick();

        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null || mc.isPaused()) {
            wasAttackKeyDown = false;
            attackHoldTicks = 0;
            vitalRushTriggeredThisHold = false;
            return;
        }

        if (WeaponsConfig.get().enableBleedParticles && (tick % 9L) == 0L) {
            spawnNearbyBleedDroplets(level, player);
        }
        if (WeaponsConfig.get().enableSlashVfx && (tick % 3L) == 0L) {
            spawnShadowAuraWisps(mc, level, player);
        }

        if (!player.getMainHandItem().is(ModItems.DUAL_KNIFE) || mc.screen != null || player.isSpectator()) {
            wasAttackKeyDown = false;
            attackHoldTicks = 0;
            vitalRushTriggeredThisHold = false;
            return;
        }

        if (player.onGround() && !DualBladeAnimManager.isAirDiveActive(player.getId()) && (tick - lastAirSwingTick) > 4L) {
            localAirStep = 0;
        }

        boolean attackDown = mc.options.keyAttack.isDown();
        boolean justPressed = attackDown && !wasAttackKeyDown;
        wasAttackKeyDown = attackDown;
        if (attackDown) {
            attackHoldTicks++;
        } else {
            attackHoldTicks = 0;
            vitalRushTriggeredThisHold = false;
        }

        // Phản Công Đoạt Mệnh khi vừa bấm LMB trong cửa sổ 0.85s sau Parry / Mirage Dodge!
        if (justPressed && tick <= parryCounterUntilTick && player.getOffhandItem().isEmpty()) {
            triggerLocalParryCounter(player, tick);
            return;
        }

        if (player.isUsingItem()) {
            return;
        }

        DualBladeMoveType cur = DualBladeAnimManager.getMoveType(player.getId());
        if (cur.isLockedSkill() && DualBladeAnimManager.getAttackProgress(player.getId(), 0.0F) > 0.001F) {
            return;
        }

        if (!attackDown) return;

        HitResult hit = mc.hitResult;
        if (hit != null && hit.getType() == HitResult.Type.BLOCK) return;

        boolean offhandOccupied = !player.getOffhandItem().isEmpty();
        double actualSpd = Math.max(1.2, player.getAttributeValue(Attributes.ATTACK_SPEED));

        // Nhánh 1 — Vital Strike Rush: Hit 1/2 → Giữ chuột trái (>= 5 ticks)!
        boolean holdVitalEligible = !offhandOccupied && player.onGround()
                && (lastLocalMove == DualBladeMoveType.COMBO_1 || lastLocalMove == DualBladeMoveType.COMBO_2)
                && (tick - lastSwingTick) >= 3L
                && (tick - lastSwingTick) <= 30L;
        if (!vitalRushTriggeredThisHold && holdVitalEligible && attackHoldTicks >= 5) {
            vitalRushTriggeredThisHold = true;
            lastSwingTick = tick;
            DualBladeAnimManager.triggerLocalOptimistic(player, DualBladeMoveType.VITAL_STRIKE_RUSH,
                    DualBladeMoveType.VITAL_STRIKE_RUSH.baseDisplayTicks, 1.0F);
            applyLocalMoveKinematics(player, DualBladeMoveType.VITAL_STRIKE_RUSH, false, tick);
            player.swing(InteractionHand.MAIN_HAND);
            player.resetAttackStrengthTicker();
            ClientPlayNetworking.send(new DualBladeSlashC2SPayload(DualBladeSlashC2SPayload.ACTION_HOLD_VITAL_RUSH, -1));
            return;
        }

        if (justPressed && hit instanceof EntityHitResult) {
            long minInt = Math.max(4L, Math.round(20.0 / actualSpd) - 2L);
            if (tick - lastSwingTick < minInt) return;
            DualBladeMoveType move = predictNextLocalMove(player, offhandOccupied, tick);
            lastSwingTick = tick;
            float dur = DualBladeCombatHandler.computeComboDurationTicks(actualSpd, move);
            DualBladeAnimManager.triggerLocalOptimistic(player, move, dur, (float) (actualSpd / 2.5));
            applyLocalMoveKinematics(player, move, offhandOccupied, tick);
            return;
        }

        // Tắt auto Hold-to-Slash ngay sau Hit 1/2 để người chơi giữ chuột kích hoạt Vital Strike Rush dễ dàng!
        boolean allowAutoHold = WeaponsConfig.get().enableHoldToSlash && !holdVitalEligible;
        if (!justPressed && !allowAutoHold) return;
        if (player.getAttackStrengthScale(0.0F) < 0.92F) return;
        if (tick - lastSwingTick < 4L) return;

        int targetId = -1;
        if (hit instanceof EntityHitResult ehr && ehr.getEntity().isAlive() && ehr.getEntity().isAttackable()) {
            targetId = ehr.getEntity().getId();
        }
        DualBladeMoveType move = predictNextLocalMove(player, offhandOccupied, tick);
        lastSwingTick = tick;
        float dur = DualBladeCombatHandler.computeComboDurationTicks(actualSpd, move);
        DualBladeAnimManager.triggerLocalOptimistic(player, move, dur, (float) (actualSpd / 2.5));
        applyLocalMoveKinematics(player, move, offhandOccupied, tick);

        player.swing(InteractionHand.MAIN_HAND);
        player.resetAttackStrengthTicker();
        ClientPlayNetworking.send(new DualBladeSlashC2SPayload(DualBladeSlashC2SPayload.ACTION_ATTACK, targetId));
    }

    public static void handleComboPayload(ClientLevel level, DualBladeComboPayload payload) {
        DualBladeAnimManager.onComboPacket(level, payload);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getId() == payload.playerId()) {
            DualBladeMoveType m = payload.moveType();
            lastLocalMove = m;
            if (m.isBasicCombo()) {
                localPredictedStep = (m.id + 1) % DualBladeMoveType.MAIN_COMBO_COUNT;
            } else if (!m.isGuardActionMove()) {
                localPredictedStep = 0;
            }
        }
    }

    public static void handleVfxPayload(ClientLevel level, DualBladeVfxPayload p) {
        long tick = DualBladeAnimManager.getClientTick();
        Vec3 pos = new Vec3(p.x(), p.y(), p.z());
        Minecraft mc = Minecraft.getInstance();
        switch (p.kind()) {
            case DualBladeVfxPayload.KIND_CRIT_STRIKE -> {
                DualBladeTrailRenderer.spawnCritBurst(pos, tick);
                spawnCritParticles(level, pos);
            }
            case DualBladeVfxPayload.KIND_MUTILATION_VANISH -> spawnShadowVanishBurst(level, pos, p.comboStep() == 1);
            case DualBladeVfxPayload.KIND_MUTILATION_AFTERIMAGE -> {
                Vec3 targetCenter = new Vec3(p.dirY(), pos.y + 0.45, p.dirZ());
                DualBladeTrailRenderer.spawnShadowAfterimage(
                        level, p.attackerId(), pos, p.dirX(), p.comboStep(), targetCenter, tick);
                spawnAfterimageSmoke(level, pos);
            }
            case DualBladeVfxPayload.KIND_MUTILATION_EXECUTION -> {
                float radius = Math.max(3.5F, p.dirX());
                DualBladeTrailRenderer.spawnExecutionShockwave(pos, radius, tick);
                spawnExecutionExplosionParticles(level, pos, radius);
            }
            case DualBladeVfxPayload.KIND_HIT5_RULER_SLAM -> {
                DualBladeTrailRenderer.spawnHit5RulerXBurst(pos, p.dirX(), tick);
                spawnHit5ExplosionParticles(level, pos);
            }
            case DualBladeVfxPayload.KIND_VITAL_PIERCE_RINGS -> {
                DualBladeTrailRenderer.spawnVitalPierceRings(p.attackerId(), pos, p.dirX(), p.dirY(), tick);
                spawnShadowVanishBurst(level, pos, false);
            }
            case DualBladeVfxPayload.KIND_BACKSTAB_SMOKE_X -> {
                if (p.comboStep() == 0) {
                    spawnShadowVanishBurst(level, pos, true);
                } else {
                    DualBladeTrailRenderer.spawnBackstabCrossX(pos, p.dirX(), tick);
                    spawnCritParticles(level, pos);
                }
            }
            case DualBladeVfxPayload.KIND_DAGGER_TOSS_FLIGHT -> {
                DualBladeTrailRenderer.spawnRulersDaggerTossFlight(
                        p.attackerId(), pos, p.dirX(), p.dirY(), Math.max(4.5F, p.dirZ()), tick);
            }
            case DualBladeVfxPayload.KIND_AIR_METEOR_IMPACT -> {
                float radius = Math.max(3.6F, p.dirX());
                DualBladeTrailRenderer.spawnExecutionShockwave(pos, radius, tick);
                spawnExecutionExplosionParticles(level, pos, radius);
            }
            case DualBladeVfxPayload.KIND_PARRY_DEFLECT_SPARK -> {
                DualBladeTrailRenderer.spawnParryDeflectBurst(pos, p.dirX(), tick);
                spawnCritParticles(level, pos);
                if (mc.player != null && mc.player.getId() == p.attackerId()) {
                    parryCounterUntilTick = tick + DualBladeCombatHandler.PARRY_COUNTER_WINDOW_TICKS;
                }
            }
            case DualBladeVfxPayload.KIND_MIRAGE_DECOY_SHATTER -> {
                DualBladeTrailRenderer.spawnMirageDecoyShatter(level, p.attackerId(), pos, p.dirX(), tick);
                spawnShadowVanishBurst(level, pos.add(0.0, 0.9, 0.0), true);
                if (mc.player != null && mc.player.getId() == p.attackerId()) {
                    parryCounterUntilTick = tick + DualBladeCombatHandler.PARRY_COUNTER_WINDOW_TICKS;
                }
            }
            case DualBladeVfxPayload.KIND_GUARD_BLOCK_SPARK -> {
                DualBladeAnimManager.triggerGuardBlockRecoil(p.attackerId());
                DualBladeTrailRenderer.spawnImpactSparks(pos, tick);
                spawnAfterimageSmoke(level, pos);
            }
            default -> {}
        }
    }

    public static void handleDashVfxPayload(ClientLevel level, DualBladeDashVfxPayload p) {
        DualBladeTrailRenderer.spawnMutilationBlitzFlurry(p, DualBladeAnimManager.getClientTick());
    }

    private static void spawnShadowAuraWisps(Minecraft mc, ClientLevel level, LocalPlayer localPlayer) {
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        AABB box = localPlayer.getBoundingBox().inflate(24.0);
        RandomSource rng = level.random;
        for (Player p : level.getEntitiesOfClass(Player.class, box,
                pl -> pl.isAlive() && pl.getMainHandItem().is(ModItems.DUAL_KNIFE) && pl.getOffhandItem().isEmpty())) {
            if (DualBladeAnimManager.isShadowVanished(p.getId())) continue;
            if (p == localPlayer && firstPerson) continue;
            float yawRad = p.yBodyRot * Mth.DEG_TO_RAD;
            double rightX = -Math.cos(yawRad);
            double rightZ = -Math.sin(yawRad);
            double fwdX = -Math.sin(yawRad);
            double fwdZ = Math.cos(yawRad);

            boolean rightBlade = rng.nextBoolean();
            double side = rightBlade ? 1.0 : -1.0;
            double fwdOff = rightBlade ? 0.36 : -0.22;
            double bx = p.getX() + rightX * (0.46 * side) + fwdX * fwdOff + (rng.nextDouble() - 0.5) * 0.16;
            double by = p.getY() + (rightBlade ? 0.88 : 0.78) + rng.nextDouble() * 0.32;
            double bz = p.getZ() + rightZ * (0.46 * side) + fwdZ * fwdOff + (rng.nextDouble() - 0.5) * 0.16;
            level.addParticle(rng.nextBoolean() ? SHADOW_INDIGO : SHADOW_VIOLET, bx, by, bz,
                    (rng.nextDouble() - 0.5) * 0.012, 0.026 + rng.nextDouble() * 0.018, (rng.nextDouble() - 0.5) * 0.012);

            double shoulderSide = rng.nextBoolean() ? 0.36 : -0.36;
            double sx = p.getX() + rightX * shoulderSide + (rng.nextDouble() - 0.5) * 0.14;
            double sy = p.getY() + 1.32 + rng.nextDouble() * 0.18;
            double sz = p.getZ() + rightZ * shoulderSide + (rng.nextDouble() - 0.5) * 0.14;
            level.addParticle(rng.nextInt(3) == 0 ? ParticleTypes.SMOKE : SHADOW_INDIGO, sx, sy, sz,
                    (rng.nextDouble() - 0.5) * 0.008, 0.022 + rng.nextDouble() * 0.016, (rng.nextDouble() - 0.5) * 0.008);
        }
    }

    private static void spawnShadowVanishBurst(ClientLevel level, Vec3 pos, boolean dissolveBurst) {
        if (!WeaponsConfig.get().enableSlashVfx) return;
        RandomSource rng = level.random;
        int count = dissolveBurst ? 28 : 14;
        for (int i = 0; i < count; i++) {
            double ang = rng.nextDouble() * Math.PI * 2.0;
            double r = 0.15 + rng.nextDouble() * (dissolveBurst ? 0.75 : 0.50);
            double dy = (rng.nextDouble() - 0.4) * 1.35;
            DustParticleOptions dust = (i % 2 == 0) ? SHADOW_INDIGO : SHADOW_VIOLET;
            level.addParticle(dust, pos.x + Math.cos(ang) * r, pos.y + dy, pos.z + Math.sin(ang) * r,
                    Math.cos(ang) * 0.06, 0.04 + rng.nextDouble() * 0.06, Math.sin(ang) * 0.06);
            if (i % 3 == 0) {
                level.addParticle(ParticleTypes.LARGE_SMOKE, pos.x + Math.cos(ang) * r * 0.6, pos.y + dy * 0.7,
                        pos.z + Math.sin(ang) * r * 0.6, 0.0, 0.04, 0.0);
            }
        }
    }

    private static void spawnAfterimageSmoke(ClientLevel level, Vec3 pos) {
        if (!WeaponsConfig.get().enableSlashVfx) return;
        RandomSource rng = level.random;
        for (int i = 0; i < 6; i++) {
            double ox = (rng.nextDouble() - 0.5) * 0.7;
            double oy = 0.3 + rng.nextDouble() * 1.2;
            double oz = (rng.nextDouble() - 0.5) * 0.7;
            level.addParticle(i % 2 == 0 ? SHADOW_VIOLET : MONARCH_LIGHTNING,
                    pos.x + ox, pos.y + oy, pos.z + oz,
                    (rng.nextDouble() - 0.5) * 0.05, 0.04, (rng.nextDouble() - 0.5) * 0.05);
        }
    }

    private static void spawnExecutionExplosionParticles(ClientLevel level, Vec3 pos, float radius) {
        if (!WeaponsConfig.get().enableSlashVfx) return;
        RandomSource rng = level.random;
        int ring = 34;
        for (int i = 0; i < ring; i++) {
            double ang = (Math.PI * 2.0 * i) / ring;
            double speed = 0.28 + rng.nextDouble() * 0.22;
            DustParticleOptions dust = (i % 3 == 0) ? MONARCH_LIGHTNING : (i % 2 == 0 ? SHADOW_VIOLET : SHADOW_INDIGO);
            level.addParticle(dust, pos.x + Math.cos(ang) * 0.4, pos.y + 0.25, pos.z + Math.sin(ang) * 0.4,
                    Math.cos(ang) * speed, 0.08 + rng.nextDouble() * 0.14, Math.sin(ang) * speed);
            if (i % 4 == 0) {
                level.addParticle(ParticleTypes.LARGE_SMOKE, pos.x + Math.cos(ang) * (radius * 0.35),
                        pos.y + 0.35, pos.z + Math.sin(ang) * (radius * 0.35),
                        Math.cos(ang) * 0.12, 0.10, Math.sin(ang) * 0.12);
            }
        }
        level.addParticle(ParticleTypes.EXPLOSION_EMITTER, pos.x, pos.y + 0.5, pos.z, 0.0, 0.0, 0.0);
    }

    private static void spawnHit5ExplosionParticles(ClientLevel level, Vec3 pos) {
        if (!WeaponsConfig.get().enableSlashVfx) return;
        RandomSource rng = level.random;
        for (int i = 0; i < 18; i++) {
            double ang = (Math.PI * 2.0 * i) / 18.0;
            DustParticleOptions dust = (i % 2 == 0) ? MONARCH_LIGHTNING : SHADOW_VIOLET;
            level.addParticle(dust, pos.x + Math.cos(ang) * 0.35, pos.y + (rng.nextDouble() - 0.4) * 0.6,
                    pos.z + Math.sin(ang) * 0.35,
                    Math.cos(ang) * 0.18, 0.06 + rng.nextDouble() * 0.10, Math.sin(ang) * 0.18);
        }
    }

    private static void spawnNearbyBleedDroplets(ClientLevel level, LocalPlayer player) {
        AABB box = player.getBoundingBox().inflate(24.0);
        RandomSource rng = level.random;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
                ent -> ent.isAlive() && ent.hasEffect(ModEffects.BLEEDING))) {
            int count = 1 + (rng.nextInt(3) == 0 ? 1 : 0);
            double w = Math.min(2.2, Math.max(0.45, e.getBbWidth() * 0.55));
            double h = Math.min(3.5, Math.max(0.6, e.getBbHeight() * 0.75));
            for (int i = 0; i < count; i++) {
                double px = e.getX() + (rng.nextDouble() - 0.5) * w;
                double py = e.getY() + 0.25 + rng.nextDouble() * h;
                double pz = e.getZ() + (rng.nextDouble() - 0.5) * w;
                level.addParticle(BLOOD_DARK, px, py, pz, 0.0, -0.05, 0.0);
            }
        }
    }

    private static void spawnCritParticles(ClientLevel level, Vec3 pos) {
        if (!WeaponsConfig.get().enableSlashVfx) return;
        RandomSource rng = level.random;
        for (int i = 0; i < 7; i++) {
            double ang = (Math.PI * 2.0 * i) / 7.0;
            DustParticleOptions dust = (i % 2 == 0) ? CRIT_VIOLET_WHITE : MONARCH_LIGHTNING;
            level.addParticle(dust,
                    pos.x + Math.cos(ang) * 0.35,
                    pos.y + (rng.nextDouble() - 0.5) * 0.30,
                    pos.z + Math.sin(ang) * 0.35,
                    Math.cos(ang) * 0.13, 0.08 + rng.nextDouble() * 0.06, Math.sin(ang) * 0.13);
        }
        level.addParticle(ParticleTypes.CRIT, pos.x, pos.y, pos.z, 0.0, 0.12, 0.0);
    }
}
