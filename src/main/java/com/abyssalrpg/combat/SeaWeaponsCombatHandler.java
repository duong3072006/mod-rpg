package com.abyssalrpg.combat;

import com.abyssalrpg.entity.mythic.cinder.CinderDragonHitboxPartEntity;
import com.abyssalrpg.entity.mythic.hydra.HydraHitboxPartEntity;
import com.abyssalrpg.entity.mythic.jormungandr.JormungandrHitboxPartEntity;
import com.abyssalrpg.entity.mythic.nightmare.NightmareHitboxPartEntity;
import com.abyssalrpg.entity.vfx.PhantomTridentEntity;
import com.abyssalrpg.item.SeaTridentItem;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.network.SeaWeaponsActionC2SPayload;
import com.abyssalrpg.network.SeaWeaponsSyncPayload;
import com.abyssalrpg.registry.ModDamageTypes;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Trung tâm chiến đấu Server-authoritative cho **Hải Thần Đinh Ba (`abyssalrpg:sea_trident`)**:
 * - **Chuỗi 5 Đòn Đánh Thường (`30 ticks` = `1.5s`, Auto-Aim `15b`):**
 *   1. `TIDAL_COMMAND` (7t, 0.85x) · 2. `TWIN_ASTRAEA` (8t, 0.6x × 2) · 3. `VORTEX_VOLLEY` (9t, 0.5x × 3) ·
 *   4. `HEAVENS_FALL_LANCE` (10t, 1.15x AOE 2.5b, scale 1.25x) · 5. `SOVEREIGN_CONVERGENCE` (14t, 0.55x × 4 + 1.1x + Hitstop 3t).
 * - **4 Combo Mở Rộng:**
 *   - `Sprint+LMB` -> `TIDAL_GLIDE_BARRAGE` (0.75x × 2 -> nối thẳng Hit 3)
 *   - `Shift+W+LMB` (35t CD) -> `PIERCING_RAIL_LANCE` (1.75x, xuyên 50% giáp + rách giáp 3s, xuyên thẳng 16b)
 *   - `Shift+S+LMB` (35t CD) -> `EVASIVE_RING_WARD` (lùi 3.5b + quạt 3 đinh ba 0.65x × 3 + Slowness II 1.5s)
 *   - `!onGround+LMB` -> `AERIAL_RAIN_JUDGMENT` (lơ lửng 4t + 3 đinh ba chéo xuống 0.7x × 3, mũi cuối AOE 2.5b)
 * - **Chuột Phải (`RMB`) — `TIDAL_WAVE` (Triệu Hồi Sóng Thần bản GitHub, CD `7.0s` = `140t`):**
 *   Quét vòng xoáy 360° bán kính `4.4b` (`1.25x`) + tường Sóng Thần 3D cuộn ống rộng `9.6b × cao 5.85b` lao đi `22b` (`1.75x`, hất tung, Làm Chậm II & Suy Yếu).
 * - **Skill `[R]` — `DECA_TRIDENT_BARRAGE` (Thập Thương Thần Phạt, CD `9s` = `180t`, khóa `18b`):**
 *   - Pha 1 (`5t`): Vòng phép lớn `0.4 -> 2.8` sau/trên lưng + triệu hồi 10 bản sao đinh ba xếp vương miện hướng mục tiêu.
 *   - Pha 2 (`10t`): Mỗi 1t phóng 1 bản sao xuyên thấu (`piercing = true`, 1–9: `0.65x` xuyên 50% giáp; mũi 10: `1.3x` scale, `1.2x` chí mạng + Hitstop 3t).
 */
public final class SeaWeaponsCombatHandler {
    public static final int SKILL_COOLDOWN_TICKS = 220; // 11.0s
    public static final int TIDAL_WAVE_COOLDOWN_TICKS = 160; // 8.0s
    public static final float TIDAL_WAVE_RANGE = 14.6F;      // ~14.6b tổng tầm xa (0.75 b/t ở pha 4..20t)
    public static final float TIDAL_WAVE_WIDTH = 13.0F;      // Rộng 13.0 block (-6.5..+6.5), khối sóng 3D khép kín có độ dày
    public static final float TIDAL_WAVE_HEIGHT = 4.6F;      // Cao đỉnh 4.6 block, đầu cuộn vươn +1.6b về trước
    public static final int TIDAL_WAVE_DURATION_TICKS = 26;  // 1.3s (0..4t trào lên, 4..20t lao tới, 20..26t tan)
    public static final int NORMAL_ATTACK_COOLDOWN_TICKS = 16; // 0.8s nhịp đánh thường mượt mà
    public static final int COMBO_RESET_TICKS = 48;            // 2.4s giữ trọn chuỗi Hit 1 -> Hit 5
    public static final int SHIFT_BRANCH_COOLDOWN_TICKS = 35;  // 1.75s
    public static final int ARMOR_SHRED_DURATION_TICKS = 60;   // 3.0s
    public static final double NORMAL_FLIGHT_RANGE = 32.0;     // 32.0 block bay thẳng theo hướng nhìn nhân vật
    public static final double AUTO_AIM_RANGE = 15.0;
    public static final double SKILL_LOCK_RANGE = 18.0;
    public static final double STRAIGHT_MAX_RANGE = 16.0;

    private static final Map<UUID, PlayerSeaState> PLAYER_STATES = new HashMap<>();
    private static final Map<UUID, Long> ARMOR_SHRED_UNTIL = new HashMap<>();
    private static final List<ActiveTidalWave> ACTIVE_WAVES = new ArrayList<>();
    private static final ThreadLocal<ActiveHitContext> ACTIVE_HIT = new ThreadLocal<>();

    private SeaWeaponsCombatHandler() {}

    private static final class PlayerSeaState {
        int nextComboStep = 0;
        long lastSwingTick = -1000L;
        int normalAttackCooldown = 0;
        long normalAttackCooldownUntilTick = -1000L;
        SeaWeaponsMoveType lastMove = SeaWeaponsMoveType.TIDAL_COMMAND;

        long shiftBranchCooldownUntilTick = -1000L;
        long skillActiveUntilTick = -1000L;
        long fallImmuneUntilTick = -1000L;
        int aerialHoverTicks = 0;

        final List<ScheduledSummon> pendingSummons = new ArrayList<>();
    }

    private static final class ActiveTidalWave {
        final UUID ownerId;
        final ServerLevel level;
        final Vec3 origin;
        final Vec3 forward;
        final Vec3 right;
        final float damage;
        final Set<Integer> hitIds = new HashSet<>();
        int tick = 0;

        ActiveTidalWave(ServerPlayer owner, ServerLevel level, Vec3 origin, Vec3 forward, float damage) {
            this.ownerId = owner.getUUID();
            this.level = level;
            this.origin = origin;
            this.forward = forward;
            this.right = new Vec3(-forward.z, 0.0, forward.x);
            this.damage = damage;
        }
    }

    private static final class ScheduledSummon {
        final ServerLevel level;
        int ticksRemaining;
        final Runnable action;

        ScheduledSummon(ServerLevel level, int delayTicks, Runnable action) {
            this.level = level;
            this.ticksRemaining = delayTicks;
            this.action = action;
        }
    }

    public static final class ActiveHitContext {
        final ServerPlayer player;
        final float baseDamage;

        ActiveHitContext(ServerPlayer player, float baseDamage) {
            this.player = player;
            this.baseDamage = baseDamage;
        }
    }

    private static PlayerSeaState stateOf(Player player) {
        return PLAYER_STATES.computeIfAbsent(player.getUUID(), id -> new PlayerSeaState());
    }

    private static float resolveBaseDamage(ServerPlayer player) {
        double attr = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        return (float) Math.max(SeaTridentItem.ATTACK_DAMAGE, attr);
    }

    @Nullable
    public static LivingEntity resolveRealLiving(@Nullable Entity entity) {
        if (entity == null) return null;
        if (entity instanceof NightmareHitboxPartEntity p) return p.getParentBoss();
        if (entity instanceof JormungandrHitboxPartEntity p) return p.getParentBoss();
        if (entity instanceof HydraHitboxPartEntity p) return p.getParentBoss();
        if (entity instanceof CinderDragonHitboxPartEntity p) return p.getParentBoss();
        if (entity instanceof LivingEntity le) return le;
        return null;
    }

    public static boolean isValidTarget(@Nullable ServerPlayer owner, LivingEntity e) {
        if (!e.isAlive() || !e.isAttackable() || e.isSpectator()) {
            return false;
        }
        return owner == null || (e != owner && !owner.isAlliedTo(e));
    }

    public static void applyArmorShred(ServerLevel sl, LivingEntity victim, int durationTicks) {
        if (!victim.isAlive()) return;
        ARMOR_SHRED_UNTIL.put(victim.getUUID(), sl.getGameTime() + Math.max(1, durationTicks));
    }

    /** Trả về hệ số rách giáp (`0.35F` trong 3s) từ `Piercing Rail-Lance` cho LivingEntityMixin & Mythic Bosses. */
    public static float getActiveArmorPierceFraction(LivingEntity victim, DamageSource source) {
        Long until = ARMOR_SHRED_UNTIL.get(victim.getUUID());
        if (until == null) {
            return 0.0F;
        }
        if (victim.level().getGameTime() <= until) {
            return 0.35F;
        }
        ARMOR_SHRED_UNTIL.remove(victim.getUUID());
        return 0.0F;
    }

    private static Vec3 flatLookDir(Player player) {
        Vec3 look = player.getLookAngle();
        Vec3 horiz = new Vec3(look.x, 0.0, look.z);
        return horiz.lengthSqr() > 1.0E-4 ? horiz.normalize() : Vec3.directionFromRotation(0.0F, player.getYRot());
    }

    private static Vec3 flatRightDir(Player player) {
        double yawRad = Math.toRadians(player.getYRot());
        return new Vec3(-Math.cos(yawRad), 0.0, -Math.sin(yawRad)).normalize();
    }

    private static Vec3 cameraRightDir(Player player, Vec3 look) {
        Vec3 r = look.cross(new Vec3(0.0, 1.0, 0.0));
        return r.lengthSqr() > 1.0E-4 ? r.normalize() : flatRightDir(player);
    }

    private static Vec3 cameraUpDir(Vec3 camRight, Vec3 look) {
        Vec3 u = camRight.cross(look);
        return u.lengthSqr() > 1.0E-4 ? u.normalize() : new Vec3(0.0, 1.0, 0.0);
    }

    /** Tâm quy chiếu cao ngang ngực/vai người chơi để đặt vòng phép cách bản thân đúng 0.5–1.0 block. */
    private static Vec3 casterChestAnchor(Player player) {
        return player.getEyePosition().add(0.0, -0.22, 0.0);
    }

    /**
     * Trả về điểm đích chính xác trên tia nhìn tâm ngắm (`+`) trong tầm `maxDist` (`15.0b`):
     * - Nếu tâm ngắm đang chỉ thẳng vào 1 mục tiêu sống -> hướng vào tâm mục tiêu đó (đảm bảo đinh ba từ vòng phép cạnh bên bắn trúng đúng tâm ngắm).
     * - Ngược lại -> lấy điểm dọc tia nhìn (`eye + look * maxDist`, hoặc block nếu >= 2.5b), tuyệt đối không tự bẻ lệch sang quái ở rìa.
     */
    public static Vec3 raycastCrosshairAimPoint(ServerPlayer player, ServerLevel sl, double maxDist) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        Vec3 end = eye.add(look.scale(maxDist));

        double bestDist = maxDist;
        Vec3 bestPoint = null;
        AABB rayBox = new AABB(eye, end).inflate(0.85);
        for (Entity cand : sl.getEntities(player, rayBox, e -> e != player && e.isAlive())) {
            LivingEntity real = resolveRealLiving(cand);
            if (real == null || !isValidTarget(player, real)) continue;
            AABB targetBox = cand.getBoundingBox().inflate(0.32);
            var hit = targetBox.clip(eye, end);
            if (hit.isPresent()) {
                double d = eye.distanceTo(hit.get());
                if (d >= 0.8 && d < bestDist) {
                    bestDist = d;
                    bestPoint = real.getBoundingBox().getCenter();
                }
            }
        }
        if (bestPoint != null) {
            return bestPoint;
        }

        BlockHitResult blockHit = sl.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (blockHit.getType() == HitResult.Type.BLOCK) {
            Vec3 loc = blockHit.getLocation();
            if (loc.distanceToSqr(eye) >= 2.5 * 2.5) {
                return loc;
            }
        }
        return end;
    }

    private static Vec3 computeLookAimDir(Vec3 from, Vec3 aimPoint, Vec3 fallbackLook) {
        Vec3 to = aimPoint.subtract(from);
        return to.lengthSqr() > 1.0E-4 ? to.normalize() : fallbackLook;
    }

    public static boolean isPlayerCastingSkill(Player player) {
        PlayerSeaState st = PLAYER_STATES.get(player.getUUID());
        return st != null && player.level().getGameTime() < st.skillActiveUntilTick;
    }

    // ==================== AUTO-AIM TARGETING (15B / 18B) ====================

    /**
     * Tìm `LivingEntity` hợp lệ nằm gần tia nhìn tâm ngắm nhất trong bán kính `maxRange` (`15.0b` đánh thường / `18.0b` skill).
     */
    @Nullable
    public static LivingEntity findAutoAimTarget(ServerPlayer player, ServerLevel sl, double maxRange) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        AABB box = player.getBoundingBox().inflate(maxRange + 2.0);
        List<Entity> cands = sl.getEntities(player, box, e -> e != player && e.isAlive());

        LivingEntity bestPrimary = null;
        double bestPrimaryScore = Double.MAX_VALUE;
        LivingEntity bestFallback = null;
        double bestFallbackScore = Double.MAX_VALUE;

        for (Entity cand : cands) {
            LivingEntity real = resolveRealLiving(cand);
            if (real == null || !isValidTarget(player, real)) continue;
            Vec3 center = real.getBoundingBox().getCenter();
            Vec3 to = center.subtract(eye);
            double dist = to.length();
            if (dist < 0.1 || dist > maxRange + real.getBbWidth() * 0.5) continue;
            double dot = to.dot(look) / dist;
            if (dot < 0.15) continue;

            double score = (1.0 - dot) * 14.0 + dist * 0.15;
            if (dot >= 0.38) {
                if (score < bestPrimaryScore) {
                    bestPrimaryScore = score;
                    bestPrimary = real;
                }
            } else if (score < bestFallbackScore) {
                bestFallbackScore = score;
                bestFallback = real;
            }
        }
        return bestPrimary != null ? bestPrimary : bestFallback;
    }

    private static Vec3 raycastAimPoint(ServerPlayer player, ServerLevel sl, double maxDist) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        Vec3 end = eye.add(look.scale(maxDist));
        BlockHitResult hit = sl.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return (hit.getType() == HitResult.Type.BLOCK) ? hit.getLocation() : end;
    }

    private static Vec3 computeDirToTarget(Vec3 from, @Nullable LivingEntity target, Vec3 fallbackPoint, Vec3 fallbackDir) {
        Vec3 aim = (target != null && target.isAlive()) ? target.getBoundingBox().getCenter() : fallbackPoint;
        Vec3 to = aim.subtract(from);
        return to.lengthSqr() > 1.0E-4 ? to.normalize() : fallbackDir;
    }

    private static float yawFromDir(Vec3 dir) {
        return (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);
    }

    private static float pitchFromDir(Vec3 dir) {
        double horiz = Math.hypot(dir.x, dir.z);
        return (float) (-Mth.atan2(dir.y, Math.max(1.0E-4, horiz)) * Mth.RAD_TO_DEG);
    }

    // ==================== FALL IMMUNITY ====================

    public static boolean isSkillOrPlungeInvulnerable(LivingEntity self, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(self instanceof ServerPlayer player)) {
            return false;
        }
        PlayerSeaState st = PLAYER_STATES.get(player.getUUID());
        if (st == null) return false;
        long now = player.level().getGameTime();
        if (source.is(DamageTypeTags.IS_FALL) && now <= st.fallImmuneUntilTick) {
            return true;
        }
        return false;
    }

    // ==================== FALLBACK PLAYER.ATTACK() HOOKS (SAFE FOR FAKEPLAYERS/MODS) ====================

    @Nullable
    public static ActiveHitContext beginPlayerAttack(Player player, Entity target) {
        if (player.level().isClientSide || !(player instanceof ServerPlayer sp)) return null;
        if (!sp.getMainHandItem().is(ModItems.SEA_TRIDENT)) return null;
        ActiveHitContext ctx = new ActiveHitContext(sp, resolveBaseDamage(sp));
        ACTIVE_HIT.set(ctx);
        return ctx;
    }

    public static float modifyAttackDamage(float amount) {
        ActiveHitContext ctx = ACTIVE_HIT.get();
        return ctx != null ? ctx.baseDamage : amount;
    }

    public static void finishPlayerAttack(@Nullable ActiveHitContext ctx) {
        ACTIVE_HIT.remove();
    }

    // ==================== C2S ACTION DISPATCHER (MAGIC SUMMONS) ====================

    public static void handleActionPacket(ServerPlayer player, SeaWeaponsActionC2SPayload payload) {
        if (!player.isAlive() || player.isSpectator() || !(player.level() instanceof ServerLevel sl)) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.SEA_TRIDENT)) {
            return;
        }
        PlayerSeaState st = stateOf(player);
        long now = sl.getGameTime();
        if (now < st.skillActiveUntilTick) {
            return;
        }

        switch (payload.actionType()) {
            case SeaWeaponsActionC2SPayload.ACTION_ATTACK -> handleNormalOrContextualAttack(player, sl, st, now);
            case SeaWeaponsActionC2SPayload.ACTION_CAST_TIDAL_WAVE -> tryCastTidalWave(player, sl, stack);
            case SeaWeaponsActionC2SPayload.ACTION_CAST_SKILL -> tryCastDecaTridentBarrage(player, sl, stack);
            default -> {}
        }
    }

    private static void handleNormalOrContextualAttack(ServerPlayer sp, ServerLevel sl, PlayerSeaState st, long now) {
        if (st.normalAttackCooldown > 0 || now < st.normalAttackCooldownUntilTick) {
            return;
        }
        if (now - st.lastSwingTick > COMBO_RESET_TICKS) {
            st.nextComboStep = 0;
        }
        st.lastSwingTick = now;
        st.normalAttackCooldown = NORMAL_ATTACK_COOLDOWN_TICKS;
        st.normalAttackCooldownUntilTick = now + NORMAL_ATTACK_COOLDOWN_TICKS;

        SeaWeaponsMoveType move = SeaWeaponsMoveType.selectAttack(
                sp.onGround(), sp.isInWater(), sp.isFallFlying(), sp.isSprinting(), st.nextComboStep);
        st.lastMove = move;
        st.nextComboStep = SeaWeaponsMoveType.nextStepAfter(move, st.nextComboStep);

        float baseDmg = resolveBaseDamage(sp);
        broadcastCommand(sp, sl, move);

        switch (move) {
            case TIDAL_COMMAND -> executeHit1TidalCommand(sp, sl, baseDmg);
            case TWIN_ASTRAEA -> executeHit2TwinAstraea(sp, sl, st, baseDmg);
            case VORTEX_VOLLEY -> executeHit3VortexVolley(sp, sl, st, baseDmg);
            case HEAVENS_FALL_LANCE -> executeHit4HeavensFall(sp, sl, baseDmg);
            case SOVEREIGN_CONVERGENCE -> executeHit5SovereignConvergence(sp, sl, baseDmg);
            case TIDAL_GLIDE_BARRAGE -> executeSprintGlideBarrage(sp, sl, st, baseDmg);
            case AERIAL_RAIN_JUDGMENT -> executeAerialRainJudgment(sp, sl, st, baseDmg);
            default -> executeHit1TidalCommand(sp, sl, baseDmg);
        }
    }

    // ==================== 5-HIT MAGIC PHANTOM TRIDENT COMBO (NHỊP 0.8s, VÒNG PHÉP TRÊN ĐẦU & LÙI SAU LƯNG, DAME THEO VŨ KHÍ 1.0x KHÔNG TÍNH THEO SỐ ĐINH BA) ====================

    /** Hit 1 — Tidal Command (14t anim, vung Trái -> Phải, 1.0x dame vũ khí): 1 vòng phép trên đầu lùi ra sau -> phóng ngay 15b theo hướng nhìn. */
    private static void executeHit1TidalCommand(ServerPlayer sp, ServerLevel sl, float baseDmg) {
        Set<UUID> castHitTargets = new HashSet<>();
        Vec3 look = sp.getLookAngle().normalize();
        Vec3 flatFwd = flatLookDir(sp);
        Vec3 right = flatRightDir(sp);
        Vec3 spawnPos = sp.position().add(flatFwd.scale(-0.90)).add(right.scale(+0.70)).add(0.0, 2.35, 0.0);
        Vec3 aimPoint = raycastCrosshairAimPoint(sp, sl, NORMAL_FLIGHT_RANGE);
        Vec3 dir = computeLookAimDir(spawnPos, aimPoint, look);

        spawnMagicCircle(sl, sp.getId(), SeaWeaponsSyncPayload.CIRCLE_NORMAL_EMERGE, spawnPos,
                yawFromDir(dir), pitchFromDir(dir), 0.16F, 1.15F, 5.5F);
        PhantomTridentEntity.builder(sl, sp, spawnPos, dir)
                .fallbackPoint(aimPoint)
                .scale(1.00F).speed(2.70F).maxDistance((float) NORMAL_FLIGHT_RANGE)
                .damage(baseDmg).damageMultiplier(1.00F).castHitSet(castHitTargets)
                .groundShockwave(true).homing(false).moveId(SeaWeaponsMoveType.TIDAL_COMMAND.id)
                .spawn();
        playCastSound(sl, sp, 1.24F);
    }

    /** Hit 2 — Twin Astraea (14.5t anim, vung Phải -> Trái, 1.0x dame vũ khí không cộng dồn theo số đinh ba): 2 vòng phép 2 bên trên đầu lùi sau lệch nhau 3t (15b). */
    private static void executeHit2TwinAstraea(ServerPlayer sp, ServerLevel sl, PlayerSeaState st, float baseDmg) {
        Set<UUID> castHitTargets = new HashSet<>();
        Vec3 look = sp.getLookAngle().normalize();
        Vec3 flatFwd = flatLookDir(sp);
        Vec3 right = flatRightDir(sp);
        Vec3 aimPoint = raycastCrosshairAimPoint(sp, sl, NORMAL_FLIGHT_RANGE);

        // Vòng 1 trên đầu bên trái lùi sau, phóng ngay!
        Vec3 leftPos = sp.position().add(flatFwd.scale(-0.92)).add(right.scale(-0.85)).add(0.0, 2.40, 0.0);
        Vec3 dirL = computeLookAimDir(leftPos, aimPoint, look);

        spawnMagicCircle(sl, sp.getId(), SeaWeaponsSyncPayload.CIRCLE_NORMAL_EMERGE, leftPos,
                yawFromDir(dirL), pitchFromDir(dirL), 0.16F, 1.12F, 5.5F);
        PhantomTridentEntity.builder(sl, sp, leftPos, dirL)
                .fallbackPoint(aimPoint)
                .scale(0.98F).speed(2.70F).maxDistance((float) NORMAL_FLIGHT_RANGE)
                .damage(baseDmg).damageMultiplier(1.00F).castHitSet(castHitTargets)
                .groundShockwave(true).homing(false).moveId(SeaWeaponsMoveType.TWIN_ASTRAEA.id)
                .spawn();
        playCastSound(sl, sp, 1.28F);

        // Vòng 2 trên đầu bên phải lùi sau, mở & phóng sau 3 ticks (cùng castHitTargets để 1 mục tiêu chỉ ăn 1 lần sát thương đòn thường)!
        st.pendingSummons.add(new ScheduledSummon(sl, 3, () -> {
            if (!sp.isAlive()) return;
            Vec3 cLook = sp.getLookAngle().normalize();
            Vec3 cFwd = flatLookDir(sp);
            Vec3 cRight = flatRightDir(sp);
            Vec3 rightPos = sp.position().add(cFwd.scale(-0.92)).add(cRight.scale(+0.85)).add(0.0, 2.40, 0.0);
            Vec3 aim = raycastCrosshairAimPoint(sp, sl, NORMAL_FLIGHT_RANGE);
            Vec3 dirR = computeLookAimDir(rightPos, aim, cLook);

            spawnMagicCircle(sl, sp.getId(), SeaWeaponsSyncPayload.CIRCLE_NORMAL_EMERGE, rightPos,
                    yawFromDir(dirR), pitchFromDir(dirR), 0.16F, 1.12F, 5.5F);
            PhantomTridentEntity.builder(sl, sp, rightPos, dirR)
                    .fallbackPoint(aim)
                    .scale(0.98F).speed(2.70F).maxDistance((float) NORMAL_FLIGHT_RANGE)
                    .damage(baseDmg).damageMultiplier(1.00F).castHitSet(castHitTargets)
                    .groundShockwave(true).homing(false).moveId(SeaWeaponsMoveType.TWIN_ASTRAEA.id)
                    .spawn();
            playCastSound(sl, sp, 1.36F);
        }));
    }

    /** Hit 3 — Vortex Volley (15t anim, vung Trái -> Phải, 1.0x dame vũ khí không cộng dồn theo số đinh ba): 1 vòng phép trên đầu lùi sau -> 3 bản sao mỗi 2t (15b). */
    private static void executeHit3VortexVolley(ServerPlayer sp, ServerLevel sl, PlayerSeaState st, float baseDmg) {
        Set<UUID> castHitTargets = new HashSet<>();
        Vec3 look = sp.getLookAngle().normalize();
        Vec3 flatFwd = flatLookDir(sp);
        Vec3 right = flatRightDir(sp);
        Vec3 circlePos = sp.position().add(flatFwd.scale(-0.95)).add(right.scale(+0.55)).add(0.0, 2.50, 0.0);
        Vec3 aim0 = raycastCrosshairAimPoint(sp, sl, NORMAL_FLIGHT_RANGE);
        Vec3 dir0 = computeLookAimDir(circlePos, aim0, look);

        spawnMagicCircle(sl, sp.getId(), SeaWeaponsSyncPayload.CIRCLE_NORMAL_EMERGE, circlePos,
                yawFromDir(dir0), pitchFromDir(dir0), 0.16F, 1.24F, 8.0F);

        for (int i = 0; i < 3; i++) {
            final int shot = i;
            Runnable spawnOne = () -> {
                if (!sp.isAlive()) return;
                Vec3 cLook = sp.getLookAngle().normalize();
                Vec3 cFwd = flatLookDir(sp);
                Vec3 cRight = flatRightDir(sp);
                float lat = (shot == 0) ? 0.0F : (shot == 1 ? +0.18F : -0.18F);
                float yOff = (shot == 2) ? +0.12F : -0.04F;
                Vec3 pos = sp.position().add(cFwd.scale(-0.95)).add(cRight.scale(0.55 + lat)).add(0.0, 2.50 + yOff, 0.0);
                Vec3 aim = raycastCrosshairAimPoint(sp, sl, NORMAL_FLIGHT_RANGE);
                Vec3 d = computeLookAimDir(pos, aim, cLook);
                PhantomTridentEntity.builder(sl, sp, pos, d)
                        .fallbackPoint(aim)
                        .scale(0.96F).speed(2.80F).maxDistance((float) NORMAL_FLIGHT_RANGE)
                        .damage(baseDmg).damageMultiplier(1.00F).castHitSet(castHitTargets)
                        .groundShockwave(true).homing(false).moveId(SeaWeaponsMoveType.VORTEX_VOLLEY.id)
                        .spawn();
                playCastSound(sl, sp, 1.28F + shot * 0.07F);
            };
            if (shot == 0) {
                spawnOne.run();
            } else {
                st.pendingSummons.add(new ScheduledSummon(sl, shot * 2, spawnOne));
            }
        }
    }

    /** Hit 4 — Heaven's Fall Lance (14.5t anim, vung Phải -> Trái, 1.0x dame vũ khí + AOE 2.5b): 1 vòng phép lớn trên đầu lùi sau -> phóng ngay đinh ba 1.22x (15b). */
    private static void executeHit4HeavensFall(ServerPlayer sp, ServerLevel sl, float baseDmg) {
        Set<UUID> castHitTargets = new HashSet<>();
        Vec3 look = sp.getLookAngle().normalize();
        Vec3 flatFwd = flatLookDir(sp);
        Vec3 right = flatRightDir(sp);
        Vec3 spawnPos = sp.position().add(flatFwd.scale(-1.00)).add(right.scale(-0.45)).add(0.0, 2.65, 0.0);
        Vec3 aimPoint = raycastCrosshairAimPoint(sp, sl, NORMAL_FLIGHT_RANGE);
        Vec3 dir = computeLookAimDir(spawnPos, aimPoint, look);

        spawnMagicCircle(sl, sp.getId(), SeaWeaponsSyncPayload.CIRCLE_NORMAL_EMERGE, spawnPos,
                yawFromDir(dir), pitchFromDir(dir), 0.18F, 1.38F, 6.5F);
        PhantomTridentEntity.builder(sl, sp, spawnPos, dir)
                .fallbackPoint(aimPoint)
                .scale(1.22F).speed(2.70F).maxDistance((float) NORMAL_FLIGHT_RANGE)
                .damage(baseDmg).damageMultiplier(1.00F).castHitSet(castHitTargets)
                .groundShockwave(true).homing(false).aoe(2.5F)
                .finisherSound(true).moveId(SeaWeaponsMoveType.HEAVENS_FALL_LANCE.id)
                .spawn();
        playCastSound(sl, sp, 1.02F);
    }

    /** Hit 5 — Sovereign Convergence (16t anim, đại vung Trái -> Phải, 1.0x dame vũ khí không cộng dồn theo 5 đinh ba + Hitstop 3t): 5 vòng phép hình vương miện trên đầu lùi sau lưng -> đồng loạt phóng ngay 15b. */
    private static void executeHit5SovereignConvergence(ServerPlayer sp, ServerLevel sl, float baseDmg) {
        Set<UUID> castHitTargets = new HashSet<>();
        Vec3 look = sp.getLookAngle().normalize();
        Vec3 flatFwd = flatLookDir(sp);
        Vec3 right = flatRightDir(sp);
        Vec3 aimPoint = raycastCrosshairAimPoint(sp, sl, NORMAL_FLIGHT_RANGE);

        float[] degs = { -56.0F, -28.0F, 0.0F, +28.0F, +56.0F };
        for (int i = 0; i < 5; i++) {
            float rad = degs[i] * Mth.DEG_TO_RAD;
            double offR = Mth.sin(rad) * 1.45;
            double offY = 2.25 + Mth.cos(rad) * 0.65; // 2.61 .. 2.90 trên đỉnh đầu
            double offF = -1.05 + Math.abs(Mth.sin(rad)) * 0.20; // -1.05 .. -0.88 lùi sau lưng
            Vec3 spawnPos = sp.position().add(flatFwd.scale(offF)).add(right.scale(offR)).add(0.0, offY, 0.0);
            Vec3 dir = computeLookAimDir(spawnPos, aimPoint, look);
            boolean centerFinisher = (i == 2);

            spawnMagicCircle(sl, sp.getId(), SeaWeaponsSyncPayload.CIRCLE_NORMAL_EMERGE, spawnPos,
                    yawFromDir(dir), pitchFromDir(dir), centerFinisher ? 0.18F : 0.15F, centerFinisher ? 1.25F : 1.00F, 6.5F);
            PhantomTridentEntity.builder(sl, sp, spawnPos, dir)
                    .fallbackPoint(aimPoint)
                    .scale(centerFinisher ? 1.15F : 0.96F)
                    .speed(centerFinisher ? 2.85F : 2.75F)
                    .maxDistance((float) NORMAL_FLIGHT_RANGE)
                    .damage(baseDmg)
                    .damageMultiplier(1.00F)
                    .castHitSet(castHitTargets)
                    .groundShockwave(centerFinisher)
                    .homing(false)
                    .knockback(centerFinisher ? 0.55F : 0.0F)
                    .hitStop(centerFinisher)
                    .finisherSound(centerFinisher)
                    .moveId(SeaWeaponsMoveType.SOVEREIGN_CONVERGENCE.id)
                    .spawn();
        }
        sl.playSound(null, sp.getX(), sp.getY() + 1.4, sp.getZ(),
                SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 0.85F, 1.32F);
        playCastSound(sl, sp, 1.05F);
    }

    // ==================== 4 MAGIC EXTENDED COMBOS ====================

    /** Sprint + LMB -> Tidal Glide Barrage (13t, vung Trái -> Phải, 1.0x dame vũ khí không cộng dồn theo số đinh ba -> nối thẳng Hit 3): vòng phép trên đầu lùi sau, phóng ngay 15b. */
    private static void executeSprintGlideBarrage(ServerPlayer sp, ServerLevel sl, PlayerSeaState st, float baseDmg) {
        Set<UUID> castHitTargets = new HashSet<>();
        Vec3 look = sp.getLookAngle().normalize();
        Vec3 flatFwd = flatLookDir(sp);
        Vec3 right = flatRightDir(sp);
        Vec3 flankPos = sp.position().add(flatFwd.scale(-0.85)).add(right.scale(+0.75)).add(0.0, 2.25, 0.0);
        Vec3 aim0 = raycastCrosshairAimPoint(sp, sl, NORMAL_FLIGHT_RANGE);
        Vec3 dir0 = computeLookAimDir(flankPos, aim0, look);

        spawnMagicCircle(sl, sp.getId(), SeaWeaponsSyncPayload.CIRCLE_NORMAL_EMERGE, flankPos,
                yawFromDir(dir0), pitchFromDir(dir0), 0.16F, 1.12F, 6.5F);
        PhantomTridentEntity.builder(sl, sp, flankPos, dir0)
                .fallbackPoint(aim0)
                .scale(0.98F).speed(2.80F).maxDistance((float) NORMAL_FLIGHT_RANGE)
                .damage(baseDmg).damageMultiplier(1.00F).castHitSet(castHitTargets)
                .groundShockwave(true).homing(false).moveId(SeaWeaponsMoveType.TIDAL_GLIDE_BARRAGE.id)
                .spawn();
        playCastSound(sl, sp, 1.32F);

        st.pendingSummons.add(new ScheduledSummon(sl, 2, () -> {
            if (!sp.isAlive()) return;
            Vec3 cLook = sp.getLookAngle().normalize();
            Vec3 cFwd = flatLookDir(sp);
            Vec3 cRight = flatRightDir(sp);
            Vec3 p = sp.position().add(cFwd.scale(-0.85)).add(cRight.scale(+0.75)).add(0.0, 2.42, 0.0);
            Vec3 aim = raycastCrosshairAimPoint(sp, sl, NORMAL_FLIGHT_RANGE);
            Vec3 d = computeLookAimDir(p, aim, cLook);
            PhantomTridentEntity.builder(sl, sp, p, d)
                    .fallbackPoint(aim)
                    .scale(0.98F).speed(2.80F).maxDistance((float) NORMAL_FLIGHT_RANGE)
                    .damage(baseDmg).damageMultiplier(1.00F).castHitSet(castHitTargets)
                    .groundShockwave(true).homing(false).moveId(SeaWeaponsMoveType.TIDAL_GLIDE_BARRAGE.id)
                    .spawn();
            playCastSound(sl, sp, 1.40F);
        }));
    }

    /** Shift + W + LMB (35t CD) -> Piercing Rail-Lance (Skill: 1.75x dame vũ khí, xuyên 50% giáp + rách giáp 3s, 2 vòng phép đồng trục, xuyên thẳng 16b). */
    private static void handlePiercingRailLance(ServerPlayer sp, ServerLevel sl, PlayerSeaState st, long now) {
        if (now < st.shiftBranchCooldownUntilTick) return;
        st.shiftBranchCooldownUntilTick = now + SHIFT_BRANCH_COOLDOWN_TICKS;
        st.lastSwingTick = now;
        st.lastMove = SeaWeaponsMoveType.PIERCING_RAIL_LANCE;

        float baseDmg = resolveBaseDamage(sp);
        broadcastCommand(sp, sl, SeaWeaponsMoveType.PIERCING_RAIL_LANCE);

        Vec3 look = sp.getLookAngle().normalize();
        Vec3 eye = sp.getEyePosition().add(0.0, -0.10, 0.0);
        Vec3 c1 = eye.add(look.scale(1.30));
        Vec3 c2 = eye.add(look.scale(2.55));
        float yaw = yawFromDir(look);
        float pitch = pitchFromDir(look);

        spawnMagicCircle(sl, sp.getId(), SeaWeaponsSyncPayload.CIRCLE_VERTICAL, c1, yaw, pitch, 0.25F, 1.32F, 6.0F);
        spawnMagicCircle(sl, sp.getId(), SeaWeaponsSyncPayload.CIRCLE_VERTICAL, c2, yaw, pitch, 0.20F, 1.04F, 6.0F);

        PhantomTridentEntity.builder(sl, sp, c1, look)
                .scale(1.16F).speed(2.95F).maxDistance((float) STRAIGHT_MAX_RANGE)
                .damage(baseDmg).damageMultiplier(1.75F)
                .homing(false).piercing(true).halfArmorBypass(true).armorShred(true)
                .knockback(0.35F).finisherSound(true)
                .moveId(SeaWeaponsMoveType.PIERCING_RAIL_LANCE.id)
                .spawn();

        sl.playSound(null, sp.getX(), sp.getY() + 1.2, sp.getZ(),
                SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.72F, 1.55F);
        sl.playSound(null, sp.getX(), sp.getY() + 1.2, sp.getZ(),
                SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.05F, 1.05F);
    }

    /** Shift + S + LMB (35t CD) -> Evasive Ring Ward (Skill: lướt lùi 3.5b + 1 vòng phép bắn tỏa 3 đinh ba hình quạt tính theo từng đinh ba 0.65x × 3 + Slowness II 1.5s). */
    private static void handleEvasiveRingWard(ServerPlayer sp, ServerLevel sl, PlayerSeaState st, long now) {
        if (now < st.shiftBranchCooldownUntilTick) return;
        st.shiftBranchCooldownUntilTick = now + SHIFT_BRANCH_COOLDOWN_TICKS;
        st.lastSwingTick = now;
        st.lastMove = SeaWeaponsMoveType.EVASIVE_RING_WARD;

        float baseDmg = resolveBaseDamage(sp);
        broadcastCommand(sp, sl, SeaWeaponsMoveType.EVASIVE_RING_WARD);

        Vec3 flatFwd = flatLookDir(sp);
        // Lướt lùi ~3.5 block
        sp.setDeltaMovement(-flatFwd.x * 1.08, Math.max(sp.getDeltaMovement().y, 0.18), -flatFwd.z * 1.08);
        sp.hurtMarked = true;

        Vec3 look = sp.getLookAngle().normalize();
        Vec3 circlePos = sp.getEyePosition().add(look.scale(1.35)).add(0.0, -0.10, 0.0);
        spawnMagicCircle(sl, sp.getId(), SeaWeaponsSyncPayload.CIRCLE_VERTICAL, circlePos,
                yawFromDir(look), pitchFromDir(look), 0.25F, 1.45F, 6.0F);

        float[] fanAngles = { -18.0F, 0.0F, +18.0F };
        for (float angDeg : fanAngles) {
            Vec3 fanDir = rotateYaw(look, angDeg);
            PhantomTridentEntity.builder(sl, sp, circlePos, fanDir)
                    .scale(0.98F).speed(2.20F).maxDistance((float) STRAIGHT_MAX_RANGE)
                    .damage(baseDmg).damageMultiplier(0.65F).homing(false)
                    .slowness(30, 1) // Slowness II for 1.5s
                    .moveId(SeaWeaponsMoveType.EVASIVE_RING_WARD.id)
                    .spawn();
        }
        sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 0.80F, 1.38F);
        playCastSound(sl, sp, 1.28F);
    }

    /** !onGround + LMB -> Aerial Rain Judgment (14t, vung Phải -> Trái, 1.0x dame vũ khí không cộng dồn theo 3 đinh ba, mũi cuối AOE 2.5b). */
    private static void executeAerialRainJudgment(ServerPlayer sp, ServerLevel sl, PlayerSeaState st, float baseDmg) {
        Set<UUID> castHitTargets = new HashSet<>();
        st.aerialHoverTicks = 4;
        st.fallImmuneUntilTick = sl.getGameTime() + 30L;
        sp.fallDistance = 0.0F;
        Vec3 curVel = sp.getDeltaMovement();
        sp.setDeltaMovement(curVel.x * 0.55, Math.max(curVel.y * 0.25, 0.06), curVel.z * 0.55);
        sp.hurtMarked = true;

        Vec3 look = sp.getLookAngle().normalize();
        Vec3 flatFwd = flatLookDir(sp);
        Vec3 right = flatRightDir(sp);
        Vec3 baseCirclePos = sp.position().add(flatFwd.scale(-0.90)).add(right.scale(-0.60)).add(0.0, 2.45, 0.0);
        Vec3 aim0 = raycastCrosshairAimPoint(sp, sl, NORMAL_FLIGHT_RANGE);
        Vec3 dir0 = computeLookAimDir(baseCirclePos, aim0, look);

        spawnMagicCircle(sl, sp.getId(), SeaWeaponsSyncPayload.CIRCLE_NORMAL_EMERGE, baseCirclePos,
                yawFromDir(dir0), pitchFromDir(dir0), 0.16F, 1.24F, 7.5F);

        for (int i = 0; i < 3; i++) {
            final int shot = i;
            Runnable fire = () -> {
                if (!sp.isAlive()) return;
                Vec3 cLook = sp.getLookAngle().normalize();
                Vec3 cFwd = flatLookDir(sp);
                Vec3 cRight = flatRightDir(sp);
                float lat = (shot == 0) ? -0.20F : (shot == 1 ? +0.20F : 0.0F);
                Vec3 p = sp.position().add(cFwd.scale(-0.90)).add(cRight.scale(-0.60 + lat)).add(0.0, 2.45, 0.0);
                Vec3 aim = raycastCrosshairAimPoint(sp, sl, NORMAL_FLIGHT_RANGE);
                Vec3 d = computeLookAimDir(p, aim, cLook);
                boolean lastAoe = (shot == 2);

                PhantomTridentEntity.builder(sl, sp, p, d)
                        .fallbackPoint(aim)
                        .scale(lastAoe ? 1.12F : 0.96F).speed(2.80F).maxDistance((float) NORMAL_FLIGHT_RANGE)
                        .damage(baseDmg).damageMultiplier(1.00F).castHitSet(castHitTargets)
                        .groundShockwave(true).homing(false)
                        .aoe(lastAoe ? 2.5F : 0.0F)
                        .finisherSound(lastAoe)
                        .moveId(SeaWeaponsMoveType.AERIAL_RAIN_JUDGMENT.id)
                        .spawn();
                playCastSound(sl, sp, 1.28F + shot * 0.08F);
            };
            if (shot == 0) {
                fire.run();
            } else {
                st.pendingSummons.add(new ScheduledSummon(sl, shot * 2, fire));
            }
        }
    }

    // ==================== CHUỘT PHẢI [RMB]: TRIỆU HỒI SÓNG THẦN 3D ĐA LỚP (TSUNAMI) ====================

    /** Quãng đường sóng đã lao tới (đồng bộ 1:1 giữa Server hitbox & Client 3D Mesh):
     *  - Tick 0..4: trào ra từ vòng phép (`0 -> 1.2b`)
     *  - Tick 4..20: lao tới đúng tốc độ `0.75 blocks/tick` (`1.2 -> 13.2b`)
     *  - Tick 20..26: giảm tốc mượt khi đỉnh sóng cuộn sụp (`13.2 -> 14.6b`). */
    public static double computeTidalWaveDistance(float ageTicks) {
        if (ageTicks <= 0.0F) return 0.0;
        if (ageTicks <= 4.0F) {
            return ageTicks * 0.30;
        }
        if (ageTicks <= 20.0F) {
            return 1.20 + (ageTicks - 4.0) * 0.75;
        }
        double u = Mth.clamp((ageTicks - 20.0) / 6.0, 0.0, 1.0);
        return 13.20 + 1.40 * (1.0 - (1.0 - u) * (1.0 - u));
    }

    /**
     * Triệu hồi **Sóng Thần 3D Cuộn Đa Lớp (`RMB`, CD `4.5s`)**:
     * - Mở cổng vòng phép Fairy Tail (`1.5b` trước mặt, `#1E90FF -> #66F3FF`, `scale 0.2 -> 2.8`, tan trong `0.6s`).
     * - Sóng cuộn 3D rộng `6.2b × cao 3.45b` trào trực tiếp từ tâm vòng phép lao đi `14.6b` trong `26 ticks` (`1.3s`),
     *   cuốn đẩy lùi kẻ địch, gây `1.35x` sát thương phép nước & `Slowness II` (`2.5s`).
     */
    public static boolean tryCastTidalWave(ServerPlayer player, ServerLevel sl, ItemStack stack) {
        long now = sl.getGameTime();
        PlayerSeaState st = stateOf(player);
        if (now < st.skillActiveUntilTick) {
            return false;
        }
        long cdUntil = SeaTridentItem.getWaveCooldownUntil(stack);
        if (!player.getAbilities().instabuild && now < cdUntil) {
            float sec = (cdUntil - now) / 20.0F;
            player.displayClientMessage(Component.translatable("message.abyssalrpg.sea_trident.wave_cd",
                    String.format(java.util.Locale.ROOT, "%.1f", sec)).withStyle(ChatFormatting.AQUA), true);
            return false;
        }
        if (!player.getAbilities().instabuild) {
            SeaTridentItem.setWaveCooldownUntil(stack, now + TIDAL_WAVE_COOLDOWN_TICKS);
            stack.hurtAndBreak(4, player, LivingEntity.getSlotForHand(InteractionHand.MAIN_HAND));
        }

        Vec3 forward = flatLookDir(player);
        // Cổng vòng phép Fairy Tail đặt cách trước mặt người chơi đúng 1.5 block
        Vec3 origin = player.position().add(forward.scale(1.50));
        Vec3 portalCenter = origin.add(0.0, 1.55, 0.0);
        float base = resolveBaseDamage(player);
        st.lastSwingTick = now;
        st.lastMove = SeaWeaponsMoveType.TIDAL_WAVE;

        // 1. Mở vòng phép Fairy Tail tông xanh biển (#2CE0FF, scale 0.2 -> 3.0, 0.6s = 12t)
        spawnMagicCircle(sl, player.getId(), SeaWeaponsSyncPayload.CIRCLE_TSUNAMI_PORTAL, portalCenter,
                player.getYRot(), -8.0F, 0.20F, 3.00F, 12.0F);

        // 2. Sóng Thần 3D cuộn đa lớp trào ra từ tâm vòng phép (1.35x sát thương, Slowness II 2.5s)
        float waveDamage = base * SeaWeaponsMoveType.TIDAL_WAVE.damageMultiplier;
        ACTIVE_WAVES.add(new ActiveTidalWave(player, sl, origin, forward, waveDamage));

        sl.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 1.35F, 0.68F);
        sl.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 1.30F, 0.62F);
        sl.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.CONDUIT_ACTIVATE, SoundSource.PLAYERS, 0.95F, 0.80F);
        ModNetworking.sendShakeNearby(sl, origin, 16.0, 0.65F, 8);
        ModNetworking.sendSeaWeaponsSyncNearby(sl, origin, new SeaWeaponsSyncPayload(
                SeaWeaponsSyncPayload.EVENT_TIDAL_WAVE, player.getId(), SeaWeaponsMoveType.TIDAL_WAVE.id,
                TIDAL_WAVE_DURATION_TICKS, origin.x, origin.y, origin.z,
                player.getYRot(), 0.0F, TIDAL_WAVE_RANGE, TIDAL_WAVE_WIDTH));
        return true;
    }

    // ==================== SKILL THƯƠNG HIỆU [R]: THẬP THƯƠNG THẦN PHẠT (DECA-TRIDENT BARRAGE) ====================

    public static boolean tryCastDecaTridentBarrage(ServerPlayer sp, ServerLevel sl, ItemStack stack) {
        long now = sl.getGameTime();
        PlayerSeaState st = stateOf(sp);
        if (now < st.skillActiveUntilTick) {
            return false;
        }
        long cdUntil = SeaTridentItem.getSkillCooldownUntil(stack);
        if (!sp.getAbilities().instabuild && now < cdUntil) {
            float sec = (cdUntil - now) / 20.0F;
            sp.displayClientMessage(Component.translatable("message.abyssalrpg.sea_trident.skill_cd",
                    String.format(java.util.Locale.ROOT, "%.1f", sec)).withStyle(ChatFormatting.AQUA), true);
            return false;
        }
        if (!sp.getAbilities().instabuild) {
            SeaTridentItem.setSkillCooldownUntil(stack, now + SKILL_COOLDOWN_TICKS);
            stack.hurtAndBreak(5, sp, LivingEntity.getSlotForHand(InteractionHand.MAIN_HAND));
        }

        // Khóa mục tiêu sống gần tâm ngắm nhất trong 18.0 block (hoặc điểm mặt đất tối đa 16.0 block)
        LivingEntity lockedTarget = findAutoAimTarget(sp, sl, SKILL_LOCK_RANGE);
        Vec3 fallbackPoint;
        if (lockedTarget != null) {
            fallbackPoint = lockedTarget.getBoundingBox().getCenter();
        } else {
            Vec3 aim = raycastAimPoint(sp, sl, STRAIGHT_MAX_RANGE);
            double gy = findGroundY(sl, aim.x, aim.y + 1.0, aim.z);
            fallbackPoint = new Vec3(aim.x, gy + 0.35, aim.z);
        }

        st.skillActiveUntilTick = now + 15L;
        st.lastSwingTick = now;
        st.lastMove = SeaWeaponsMoveType.DECA_TRIDENT_BARRAGE;

        float baseDmg = resolveBaseDamage(sp);
        float casterYaw = sp.getYRot();
        Vec3 flatFwd = flatLookDir(sp);
        Vec3 right = flatRightDir(sp);
        Vec3 look = sp.getLookAngle().normalize();

        // Pha 1 (5 ticks): bung 1 vòng phép Fairy Tail cỡ lớn (0.4 -> 2.8) phía sau & trên cao quanh nhân vật, tan mượt 0.35s (7t) sau 15t!
        Vec3 grandCirclePos = sp.position().add(flatFwd.scale(-0.95)).add(0.0, 2.20, 0.0);
        ModNetworking.sendSeaWeaponsSyncNearby(sl, grandCirclePos, new SeaWeaponsSyncPayload(
                SeaWeaponsSyncPayload.EVENT_DECA_START, sp.getId(), SeaWeaponsMoveType.DECA_TRIDENT_BARRAGE.id,
                15.0F, grandCirclePos.x, grandCirclePos.y, grandCirclePos.z,
                casterYaw, 0.0F, 0.40F, 2.80F));

        // Triệu hồi liền 10 bản sao đinh ba xếp hình vương miện/vòng cung trên không;
        // mũi 1..9 bắn lần lượt ở tick 5..13 (0.65x xuyên 50% giáp, piercing=true),
        // mũi 10 (đỉnh vương miện) bắn ở tick 14 (1.3x scale, 1.2x chí mạng + Hitstop 3t + đẩy lùi)!
        float[] crownDegs = { -76.0F, +76.0F, -58.0F, +58.0F, -40.0F, +40.0F, -24.0F, +24.0F, -10.0F, 0.0F };
        for (int i = 0; i < 10; i++) {
            boolean isTenth = (i == 9);
            float rad = crownDegs[i] * Mth.DEG_TO_RAD;
            double radius = isTenth ? 2.55 : (2.15 + (i % 2) * 0.14);
            double offR = Mth.sin(rad) * radius;
            double offY = isTenth ? 3.45 : (1.75 + Mth.cos(rad) * 1.45);
            double offF = isTenth ? -0.55 : (-0.78 + Math.abs(Mth.sin(rad)) * 0.40);

            Vec3 spawnPos = sp.position().add(right.scale(offR)).add(0.0, offY, 0.0).add(flatFwd.scale(offF));
            Vec3 initDir = computeDirToTarget(spawnPos, lockedTarget, fallbackPoint, look);

            PhantomTridentEntity.builder(sl, sp, spawnPos, initDir)
                    .target(lockedTarget).fallbackPoint(fallbackPoint)
                    .hover(5 + i, true, new Vec3(offR, offY, offF), casterYaw)
                    .scale(isTenth ? 1.30F : 1.02F)
                    .speed(isTenth ? 3.15F : 2.95F)
                    .maxDistance(24.0F)
                    .damage(baseDmg)
                    .damageMultiplier(isTenth ? 1.20F : 0.65F)
                    .homing(false)
                    .piercing(true)
                    .halfArmorBypass(true)
                    .knockback(isTenth ? 0.65F : 0.0F)
                    .hitStop(isTenth)
                    .finisherSound(isTenth)
                    .moveId(SeaWeaponsMoveType.DECA_TRIDENT_BARRAGE.id)
                    .spawn();
        }

        sl.playSound(null, sp.getX(), sp.getY() + 1.8, sp.getZ(),
                SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 1.05F, 1.18F);
        sl.playSound(null, sp.getX(), sp.getY() + 1.8, sp.getZ(),
                SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.55F, 1.50F);
        return true;
    }

    // ==================== HELPERS ====================

    private static void broadcastCommand(ServerPlayer sp, ServerLevel sl, SeaWeaponsMoveType move) {
        Vec3 pos = sp.position().add(0.0, sp.getBbHeight() * 0.58, 0.0);
        ModNetworking.sendSeaWeaponsSyncNearby(sl, pos, new SeaWeaponsSyncPayload(
                SeaWeaponsSyncPayload.EVENT_CAST_COMMAND, sp.getId(), move.id, move.baseDisplayTicks,
                pos.x, pos.y, pos.z, sp.getYRot(), sp.getXRot(), 0.0F, 0.0F));
    }

    private static void spawnMagicCircle(ServerLevel sl, int ownerId, byte mode, Vec3 pos,
                                         float yawDeg, float pitchDeg, float startScale, float endScale,
                                         float activeTicks) {
        ModNetworking.sendSeaWeaponsSyncNearby(sl, pos, new SeaWeaponsSyncPayload(
                SeaWeaponsSyncPayload.EVENT_MAGIC_CIRCLE, ownerId, mode, activeTicks,
                pos.x, pos.y, pos.z, yawDeg, pitchDeg, startScale, endScale));
    }

    private static void playCastSound(ServerLevel sl, ServerPlayer sp, float pitch) {
        sl.playSound(null, sp.getX(), sp.getY() + 1.2, sp.getZ(),
                SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.78F, pitch);
    }

    /** Âm thanh tụ ấn vòng phép nhẹ nhàng khi mở vòng phép Fairy Tail trước khi đinh ba phóng đi. */
    private static void playSummonSealSound(ServerLevel sl, ServerPlayer sp, float pitch) {
        sl.playSound(null, sp.getX(), sp.getY() + 1.2, sp.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.55F, pitch);
        sl.playSound(null, sp.getX(), sp.getY() + 1.2, sp.getZ(),
                SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 0.35F, pitch + 0.12F);
    }

    private static Vec3 rotateYaw(Vec3 v, float deg) {
        double rad = Math.toRadians(deg);
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        return new Vec3(v.x * cos - v.z * sin, v.y, v.x * sin + v.z * cos).normalize();
    }

    private static double findGroundY(ServerLevel sl, double x, double startY, double z) {
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(startY), Mth.floor(z));
        for (int dy = 0; dy <= 12; dy++) {
            BlockPos below = mpos.below(dy);
            if (!sl.getBlockState(below).getCollisionShape(sl, below).isEmpty()) {
                return below.getY() + 1.0;
            }
        }
        return startY - 1.5;
    }

    // ==================== SERVER TICK ====================

    public static void tickServer(MinecraftServer server) {
        Iterator<Map.Entry<UUID, PlayerSeaState>> it = PLAYER_STATES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, PlayerSeaState> entry = it.next();
            ServerPlayer sp = server.getPlayerList().getPlayer(entry.getKey());
            PlayerSeaState st = entry.getValue();
            if (sp == null || !sp.isAlive()) {
                st.pendingSummons.clear();
                st.aerialHoverTicks = 0;
                st.normalAttackCooldown = 0;
                continue;
            }
            if (st.normalAttackCooldown > 0) {
                st.normalAttackCooldown--;
            }

            // Lơ lửng nhẹ 4 ticks khi tung Aerial Rain Judgment trên không
            if (st.aerialHoverTicks > 0) {
                st.aerialHoverTicks--;
                sp.fallDistance = 0.0F;
                if (!sp.onGround() && !sp.isInWater()) {
                    Vec3 dm = sp.getDeltaMovement();
                    sp.setDeltaMovement(dm.x * 0.85, Math.max(dm.y * 0.25, 0.02), dm.z * 0.85);
                    sp.hurtMarked = true;
                }
            }

            // Chạy lịch triệu hồi các mũi đinh ba lệch nhịp (Hit 2, Hit 3, Sprint Barrage, Aerial Rain)
            if (!st.pendingSummons.isEmpty()) {
                Iterator<ScheduledSummon> sit = st.pendingSummons.iterator();
                while (sit.hasNext()) {
                    ScheduledSummon s = sit.next();
                    s.ticksRemaining--;
                    if (s.ticksRemaining <= 0) {
                        sit.remove();
                        s.action.run();
                    }
                }
            }
        }

        // Cập nhật Sóng Thần 3D (26t: 0..4t trào lên, 4..20t lao 0.75 b/t cuốn đẩy & 1.35x ST + Slowness II 2.5s, 20..26t tan)
        if (!ACTIVE_WAVES.isEmpty()) {
            Iterator<ActiveTidalWave> waveIt = ACTIVE_WAVES.iterator();
            while (waveIt.hasNext()) {
                ActiveTidalWave w = waveIt.next();
                w.tick++;
                if (w.tick > TIDAL_WAVE_DURATION_TICKS) {
                    waveIt.remove();
                    continue;
                }
                double dist = computeTidalWaveDistance(w.tick);
                Vec3 crestPos = w.origin.add(w.forward.scale(dist));
                ServerPlayer owner = w.level.getServer().getPlayerList().getPlayer(w.ownerId);

                float growScale = (w.tick < 4) ? Mth.lerp(w.tick / 4.0F, 0.25F, 1.0F) : 1.0F;
                float halfW = (TIDAL_WAVE_WIDTH * 0.50F) * growScale; // 6.50b mỗi bên = 13.0b ngang
                float waveH = TIDAL_WAVE_HEIGHT * growScale;          // 4.6b cao khối sóng 3D khép kín

                // Quét sát thương & cuốn đẩy khớp hoàn toàn Hitbox 13.0b ngang × 4.6b cao (tick 1..22)
                if (w.tick <= 22) {
                    AABB box = AABB.ofSize(crestPos.add(0.0, waveH * 0.5, 0.0),
                            halfW * 2.0 + 2.6, waveH + 1.4, halfW * 2.0 + 2.6);
                    for (LivingEntity mob : w.level.getEntitiesOfClass(LivingEntity.class, box, e -> isValidTarget(owner, e))) {
                        if (mob.getY() > w.origin.y + waveH + 0.6 || mob.getY() + mob.getBbHeight() < w.origin.y - 0.5) {
                            continue;
                        }
                        Vec3 rel = mob.position().subtract(crestPos);
                        double along = rel.dot(w.forward);
                        double lateral = Math.abs(rel.dot(w.right));
                        // Khớp chiều sâu khối sóng 3D khép kín (-2.5..+2.2, đầu cuộn +1.6b) + bề ngang 13.0b (-6.5..+6.5)
                        if (along < -2.5 || along > 2.2 || lateral > halfW + mob.getBbWidth() * 0.45) {
                            continue;
                        }
                        if (!w.hitIds.contains(mob.getId())) {
                            w.hitIds.add(mob.getId());
                            mob.invulnerableTime = 0;
                            if (owner != null) {
                                mob.hurt(w.level.damageSources().indirectMagic(owner, owner), w.damage);
                            } else {
                                mob.hurt(w.level.damageSources().magic(), w.damage);
                            }
                            mob.clearFire();
                            mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 1)); // Slowness II 2.5s
                            mob.setDeltaMovement(w.forward.x * 1.25, 0.36, w.forward.z * 1.25);
                            mob.hurtMarked = true;
                        } else if (w.tick <= 20) {
                            // Cuốn đẩy nhẹ kẻ địch dọc theo ngọn sóng khi sóng đi qua
                            Vec3 dm = mob.getDeltaMovement();
                            mob.setDeltaMovement(
                                    Mth.lerp(0.35, dm.x, w.forward.x * 0.92),
                                    Math.max(dm.y, 0.14),
                                    Mth.lerp(0.35, dm.z, w.forward.z * 0.92));
                            mob.hurtMarked = true;
                        }
                    }
                }

                if ((w.tick % 6) == 0 && w.tick <= 20) {
                    w.level.playSound(null, crestPos.x, crestPos.y + 1.4, crestPos.z,
                            SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 1.05F, 0.72F);
                }
            }
        }
    }
}
