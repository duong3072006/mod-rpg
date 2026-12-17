package com.abyssalrpg.combat;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.entity.mythic.cinder.CinderDragonHitboxPartEntity;
import com.abyssalrpg.entity.mythic.hydra.HydraHitboxPartEntity;
import com.abyssalrpg.entity.mythic.jormungandr.JormungandrHitboxPartEntity;
import com.abyssalrpg.entity.mythic.nightmare.NightmareHitboxPartEntity;
import com.abyssalrpg.network.DualBladeComboPayload;
import com.abyssalrpg.network.DualBladeSlashC2SPayload;
import com.abyssalrpg.network.DualBladeVfxPayload;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.registry.ModDamageTypes;
import com.abyssalrpg.registry.ModEffects;
import com.abyssalrpg.registry.ModEnchantments;
import com.abyssalrpg.registry.ModItems;
import com.abyssalrpg.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Hệ thống chiến đấu Server cho **Song Đao Đoản Kích (Dual Knife)** — Hybrid Grip (Phải Thuận / Trái Ngược):
 * <ul>
 *   <li><b>6-Hit Combo</b> (cửa sổ 28t = 1.4s): Hit 1 (0.85x), Hit 2 (0.90x), Hit 3 (0.65x ×2),
 *       Hit 4 (0.45x ×3), Hit 5 (1.15x 360°), Hit 6 (1.25x ×2 + Hitstop 3t).</li>
 *   <li><b>4 Nhánh Combo Mở Rộng</b>: {@code GUILLOTINE_DROP} (nhảy không cần ngưỡng rơi),
 *       {@code LOW_SLIP_LUNGE} (Sprint+LMB nối thẳng Hit 3),
 *       {@code TWIN_SPIRAL_PIERCE} (Shift+W+LMB, lướt xoắn 5b / 1.8x / Bleed + Armor Shred 3s),
 *       {@code REVERSE_SWEEPING_RETREAT} (Shift+S+LMB, 0.8x + Slow II + bật lùi 3.5b).</li>
 *   <li><b>Spinning Slash (Levi Ackerman)</b> [R]: Cooldown 8s (160t). GĐ 1 lướt cưa xích 7.5b / 14t
 *       (bỏ qua va chạm & i-frame, 5 hit × 0.65x mỗi 2t trong r=2.2b, vệt chém mờ xoay Đỏ–Xanh);
 *       GĐ 2 (tự động ở tick 14 hoặc bấm LMB giữa dash) nổ chém chữ X Đỏ–Xanh 1.6x chí mạng
 *       xuyên 50% giáp qua {@link ModDamageTypes#SPINNING_SLASH_PIERCE} + Hitstop 3t.</li>
 *   <li><b>Deflect Stance & Perfect Parry</b>: Nón đỡ trước mặt 120° ({@code dot >= 0.50}),
 *       giảm 55% sát thương, cửa sổ Perfect Parry 5 ticks mở Riposte 2.2x xuyên 50% giáp.</li>
 * </ul>
 */
public final class DualBladeCombatHandler {
    private DualBladeCombatHandler() {}

    public static final int COMBO_RESET_TICKS = 28;
    public static final long SHIFT_BRANCH_COOLDOWN_TICKS = 35L;
    public static final long PLUNGE_COOLDOWN_TICKS = 20L;
    public static final int PLUNGE_MAX_TICKS = 40;
    public static final long PERFECT_PARRY_WINDOW_TICKS = 5L;
    public static final long PARRY_COUNTER_WINDOW_TICKS = 17L;
    public static final int SPINNING_SLASH_COOLDOWN_TICKS = 160;
    public static final int SPINNING_SLASH_DASH_TICKS = 14;
    public static final int ARMOR_SHRED_DURATION_TICKS = 60;
    private static final double FRONTAL_GUARD_MIN_DOT = 0.50; // cos(60°) -> 120° frontal cone

    private static final ResourceLocation DUAL_KNIFE_SPEED_MOD_ID =
            AbyssalRpgMod.id("dual_knife_offhand_penalty");

    private static final Map<UUID, PlayerCombatState> PLAYER_STATES = new HashMap<>();
    private static final Map<UUID, Long> ARMOR_SHRED_UNTIL = new HashMap<>();
    private static final Map<UUID, BleedTracker> BLEED_TRACKERS = new HashMap<>();
    private static final List<DelayedFollowup> DELAYED_STRIKES = new ArrayList<>();
    private static final List<ActiveSpiralPierce> ACTIVE_SPIRAL_PIERCES = new ArrayList<>();
    private static final Map<UUID, ActiveGuillotineDrop> ACTIVE_GUILLOTINES = new HashMap<>();
    private static final Map<UUID, ActiveSpinningSlash> ACTIVE_SPINNING_SLASHES = new HashMap<>();

    private static final ThreadLocal<ActiveHitContext> ACTIVE_HIT_STACK = new ThreadLocal<>();
    private static final ThreadLocal<Float> ARMOR_PIERCE_OVERRIDE = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> REENTRANT_GUARD_DAMAGE = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private static final class PlayerCombatState {
        int comboStep = 0;
        long lastComboTick = -1000L;
        long lastMainAttackTick = -1000L;
        long lastLungeGameTime = -1000L;
        long shiftBranchCooldownUntil = -1000L;
        long plungeCooldownUntil = -1000L;
        long guardStartTick = -1000L;
        long parryCounterUntilTick = -1000L;
        boolean guarding = false;
        float cachedAtkSpdMod = Float.NaN;
    }

    private static final class BleedTracker {
        WeakReference<Player> attackerRef = new WeakReference<>(null);
        UUID attackerId;
        long lastBleedTick = -1000L;
        float deepWoundsBonus;
    }

    private static final class DelayedFollowup {
        final ServerLevel level;
        final WeakReference<ServerPlayer> playerRef;
        final UUID playerId;
        final UUID targetId;
        final DualBladeMoveType moveType;
        final float baseDamage;
        final float mult;
        final float armorPierce;
        final float lifestealPct;
        final float critChance;
        final float critMult;
        final float deepWoundsBonus;
        final int bleedStacks;
        final boolean triggerHitstop;
        int ticksRemaining;

        DelayedFollowup(ServerLevel level, @Nullable ServerPlayer player, UUID playerId, UUID targetId,
                        DualBladeMoveType moveType, float baseDamage, float mult, float armorPierce,
                        float lifestealPct, float critChance, float critMult, float deepWoundsBonus,
                        int bleedStacks, boolean triggerHitstop, int delayTicks) {
            this.level = level;
            this.playerRef = new WeakReference<>(player);
            this.playerId = playerId;
            this.targetId = targetId;
            this.moveType = moveType;
            this.baseDamage = baseDamage;
            this.mult = mult;
            this.armorPierce = armorPierce;
            this.lifestealPct = lifestealPct;
            this.critChance = critChance;
            this.critMult = critMult;
            this.deepWoundsBonus = deepWoundsBonus;
            this.bleedStacks = bleedStacks;
            this.triggerHitstop = triggerHitstop;
            this.ticksRemaining = delayTicks;
        }
    }

    private static final class ActiveSpiralPierce {
        final ServerLevel level;
        final WeakReference<ServerPlayer> playerRef;
        final UUID playerId;
        final Vec3 dirXZ;
        final float totalDamage;
        final float armorPierce;
        final float lifestealPct;
        final float critChance;
        final float critMult;
        final float deepWoundsBonus;
        final Set<UUID> hitTargets = new HashSet<>();
        int age = 0;
        static final int DURATION = 7;

        ActiveSpiralPierce(ServerLevel level, ServerPlayer player, Vec3 dirXZ, float totalDamage,
                           float armorPierce, float lifestealPct, float critChance, float critMult,
                           float deepWoundsBonus) {
            this.level = level;
            this.playerRef = new WeakReference<>(player);
            this.playerId = player.getUUID();
            this.dirXZ = dirXZ;
            this.totalDamage = totalDamage;
            this.armorPierce = armorPierce;
            this.lifestealPct = lifestealPct;
            this.critChance = critChance;
            this.critMult = critMult;
            this.deepWoundsBonus = deepWoundsBonus;
        }
    }

    private static final class ActiveGuillotineDrop {
        final ServerLevel level;
        final WeakReference<ServerPlayer> playerRef;
        final UUID playerId;
        final double startY;
        final float baseDamage;
        final float armorPierce;
        final float lifestealPct;
        final float critChance;
        final float critMult;
        final float deepWoundsBonus;
        int ticks = 0;

        ActiveGuillotineDrop(ServerLevel level, ServerPlayer player, double startY, float baseDamage,
                             float armorPierce, float lifestealPct, float critChance, float critMult,
                             float deepWoundsBonus) {
            this.level = level;
            this.playerRef = new WeakReference<>(player);
            this.playerId = player.getUUID();
            this.startY = startY;
            this.baseDamage = baseDamage;
            this.armorPierce = armorPierce;
            this.lifestealPct = lifestealPct;
            this.critChance = critChance;
            this.critMult = critMult;
            this.deepWoundsBonus = deepWoundsBonus;
        }
    }

    private static final class ActiveSpinningSlash {
        final ServerLevel level;
        final WeakReference<ServerPlayer> playerRef;
        final UUID playerId;
        final Vec3 dashDirXZ;
        final float baseDamage;
        final float armorPierce;
        final float lifestealPct;
        final float critMult;
        final float deepWoundsBonus;
        int tick = 0;
        int ticksUntilIframesEnd = SPINNING_SLASH_DASH_TICKS + 6;
        boolean finisherTriggered = false;
        float totalHealed = 0.0F;
        final float maxLifesteal;

        ActiveSpinningSlash(ServerLevel level, ServerPlayer player, Vec3 dashDirXZ, ItemStack stack) {
            WeaponsConfig cfg = WeaponsConfig.get();
            this.level = level;
            this.playerRef = new WeakReference<>(player);
            this.playerId = player.getUUID();
            this.dashDirXZ = dashDirXZ;
            int lifeLv = ModEnchantments.getLevel(level, stack, ModEnchantments.LIFESTEAL);
            int pierceLv = ModEnchantments.getLevel(level, stack, ModEnchantments.ARMOR_PIERCE);
            int woundsLv = ModEnchantments.getLevel(level, stack, ModEnchantments.DEEP_WOUNDS);
            this.lifestealPct = cfg.getLifestealPercent(lifeLv);
            this.armorPierce = Mth.clamp(cfg.dashArmorPierceBonus + cfg.getArmorPiercePercent(pierceLv), 0.15F, 0.85F);
            this.critMult = cfg.criticalDamageMultiplier;
            this.deepWoundsBonus = cfg.getDeepWoundsBonus(woundsLv);
            this.baseDamage = (float) Math.max(cfg.dualBladeDamage, player.getAttributeValue(Attributes.ATTACK_DAMAGE));
            this.maxLifesteal = cfg.maxDashLifestealTotal;
        }
    }

    public static final class ActiveHitContext {
        final Player player;
        final LivingEntity target;
        final DualBladeMoveType moveType;
        final float damageMultiplier;
        final float armorPiercePercent;
        final float lifestealPercent;
        final float deepWoundsBleedBonus;
        final boolean isCrit;
        final float critMultiplier;
        final boolean shouldAdvanceCombo;
        final boolean setComboStepToAfterHit;
        final int targetComboStepOverride;
        final ItemStack stack;
        final float baseDamageSnapshot;
        final float critChanceSnapshot;
        float postMitigationDamage = 0.0F;
        boolean hurtSucceeded = false;

        ActiveHitContext(Player player, LivingEntity target, DualBladeMoveType moveType,
                         float damageMultiplier, float armorPiercePercent, float lifestealPercent,
                         float deepWoundsBleedBonus, boolean isCrit, float critMultiplier,
                         boolean shouldAdvanceCombo, boolean setComboStepToAfterHit, int targetComboStepOverride,
                         ItemStack stack, float baseDamageSnapshot, float critChanceSnapshot) {
            this.player = player;
            this.target = target;
            this.moveType = moveType;
            this.damageMultiplier = damageMultiplier;
            this.armorPiercePercent = armorPiercePercent;
            this.lifestealPercent = lifestealPercent;
            this.deepWoundsBleedBonus = deepWoundsBleedBonus;
            this.isCrit = isCrit;
            this.critMultiplier = critMultiplier;
            this.shouldAdvanceCombo = shouldAdvanceCombo;
            this.setComboStepToAfterHit = setComboStepToAfterHit;
            this.targetComboStepOverride = targetComboStepOverride;
            this.stack = stack;
            this.baseDamageSnapshot = baseDamageSnapshot;
            this.critChanceSnapshot = critChanceSnapshot;
        }
    }

    private static @Nullable ServerPlayer resolveActivePlayer(ServerLevel level,
                                                              WeakReference<ServerPlayer> ref,
                                                              UUID playerId) {
        ServerPlayer sp = ref.get();
        if (sp != null && !sp.isRemoved() && sp.isAlive()) {
            return sp;
        }
        ServerPlayer listed = level.getServer().getPlayerList().getPlayer(playerId);
        return (listed != null && !listed.isRemoved() && listed.isAlive()) ? listed : null;
    }

    private static PlayerCombatState stateOf(Player player) {
        return PLAYER_STATES.computeIfAbsent(player.getUUID(), id -> new PlayerCombatState());
    }

    public static @Nullable LivingEntity resolveRealLivingTarget(@Nullable Entity entity) {
        if (entity == null) return null;
        if (entity instanceof NightmareHitboxPartEntity part) return part.getParentBoss();
        if (entity instanceof JormungandrHitboxPartEntity part) return part.getParentBoss();
        if (entity instanceof HydraHitboxPartEntity part) return part.getParentBoss();
        if (entity instanceof CinderDragonHitboxPartEntity part) return part.getParentBoss();
        if (entity instanceof LivingEntity le) return le;
        return null;
    }

    public static boolean isHoldingDualBlade(LivingEntity entity) {
        return entity.getMainHandItem().is(ModItems.DUAL_KNIFE);
    }

    public static boolean isOffhandPenaltyActive(LivingEntity entity) {
        return WeaponsConfig.get().requireEmptyOffhand
                && isHoldingDualBlade(entity)
                && !entity.getOffhandItem().isEmpty();
    }

    public static boolean isPlayerDashing(Player player) {
        ActiveSpinningSlash slash = ACTIVE_SPINNING_SLASHES.get(player.getUUID());
        return slash != null && !slash.finisherTriggered;
    }

    public static boolean isDashInvulnerable(LivingEntity entity, DamageSource source) {
        if (!(entity instanceof Player player)) return false;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        ActiveSpinningSlash slash = ACTIVE_SPINNING_SLASHES.get(player.getUUID());
        return slash != null && slash.ticksUntilIframesEnd > 0;
    }

    // ==================== GUARD (120° / -55% DR) & PERFECT PARRY (5t -> RIPOSTE 2.2x) ====================

    public static void onStartGuard(ServerPlayer player) {
        PlayerCombatState st = stateOf(player);
        st.guarding = true;
        st.guardStartTick = player.level().getGameTime();
        if (player.level() instanceof ServerLevel sl) {
            ModNetworking.sendDualBladeVfxNearby(sl, new DualBladeVfxPayload(
                    DualBladeVfxPayload.KIND_GUARD_STATE, player.getId(),
                    player.getX(), player.getY(), player.getZ(),
                    0.0, 0.0, 0.0, (byte) 1, (byte) 0));
        }
    }

    public static void onReleaseGuard(ServerPlayer player) {
        PlayerCombatState st = stateOf(player);
        st.guarding = false;
        st.guardStartTick = -1000L;
        if (player.level() instanceof ServerLevel sl) {
            ModNetworking.sendDualBladeVfxNearby(sl, new DualBladeVfxPayload(
                    DualBladeVfxPayload.KIND_GUARD_STATE, player.getId(),
                    player.getX(), player.getY(), player.getZ(),
                    0.0, 0.0, 0.0, (byte) 0, (byte) 0));
        }
    }

    /**
     * Nón đỡ trước mặt 120° ({@code dot >= 0.50}):
     * - Trong 5 ticks đầu (Perfect Parry): chặn 100% sát thương + mở Riposte 2.2x xuyên 50% giáp.
     * - Đỡ thường: giảm 55% sát thương (chỉ nhận 45%).
     */
    public static boolean tryGuardOrParryIncomingDamage(LivingEntity self, DamageSource source, float amount) {
        if (REENTRANT_GUARD_DAMAGE.get() || !(self instanceof ServerPlayer player)) {
            return false;
        }
        if (amount <= 0.0F || !isHoldingDualBlade(player)) {
            return false;
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || source.is(DamageTypeTags.IS_FALL)
                || source.is(DamageTypeTags.IS_DROWNING)) {
            return false;
        }
        if (!player.isUsingItem() || !player.getUseItem().is(ModItems.DUAL_KNIFE)) {
            return false;
        }
        if (isOffhandPenaltyActive(player)) {
            return false;
        }

        Vec3 srcPos = source.getSourcePosition();
        if (srcPos == null && source.getEntity() != null) {
            srcPos = source.getEntity().position();
        }
        if (srcPos == null) {
            return false;
        }

        double rad = Math.toRadians(player.getYRot());
        Vec3 lookXZ = new Vec3(-Math.sin(rad), 0.0, Math.cos(rad));
        Vec3 toSrcXZ = new Vec3(srcPos.x - player.getX(), 0.0, srcPos.z - player.getZ());
        if (toSrcXZ.lengthSqr() > 1.0E-4) {
            double dot = toSrcXZ.normalize().dot(lookXZ);
            if (dot < FRONTAL_GUARD_MIN_DOT) {
                return false;
            }
        }

        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        PlayerCombatState st = stateOf(player);
        long guardElapsed = st.guardStartTick > 0L ? (now - st.guardStartTick) : 999L;
        boolean perfectParry = guardElapsed >= 0L && guardElapsed <= PERFECT_PARRY_WINDOW_TICKS;

        if (perfectParry) {
            st.parryCounterUntilTick = now + PARRY_COUNTER_WINDOW_TICKS;
            Entity attacker = source.getEntity();
            if (attacker instanceof LivingEntity livingAttacker && livingAttacker != player) {
                livingAttacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 2, false, false, true));
                livingAttacker.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20, 0, false, false, true));
                Vec3 push = new Vec3(livingAttacker.getX() - player.getX(), 0.0, livingAttacker.getZ() - player.getZ());
                if (push.lengthSqr() > 1.0E-4) {
                    Vec3 n = push.normalize();
                    livingAttacker.push(n.x * 0.45, 0.12, n.z * 0.45);
                }
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.55F, 1.75F);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.DUAL_BLADE_CRIT, SoundSource.PLAYERS, 1.05F, 1.42F);

            Vec3 clashPos = player.position().add(lookXZ.x * 0.85, player.getBbHeight() * 0.58, lookXZ.z * 0.85);
            ModNetworking.sendDualBladeComboNearby(level, player.position(), new DualBladeComboPayload(
                    player.getId(), DualBladeMoveType.DAGGER_DEFLECT_PARRY.id(),
                    6.0F, 1.0F, player.getYRot(), (byte) 1,
                    true, clashPos.x, clashPos.y, clashPos.z));
            ModNetworking.sendDualBladeVfxNearby(level, new DualBladeVfxPayload(
                    DualBladeVfxPayload.KIND_PARRY_CLASH, player.getId(),
                    clashPos.x, clashPos.y, clashPos.z,
                    lookXZ.x, 0.0, lookXZ.z, (byte) 1, (byte) 1));
            return true;
        }

        // Standard Frontal Guard: -55% damage (takes 45%)
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.DUAL_BLADE_SLASH, SoundSource.PLAYERS, 0.72F, 1.45F);
        Vec3 clashPos = player.position().add(lookXZ.x * 0.75, player.getBbHeight() * 0.54, lookXZ.z * 0.75);
        ModNetworking.sendDualBladeVfxNearby(level, new DualBladeVfxPayload(
                DualBladeVfxPayload.KIND_PARRY_CLASH, player.getId(),
                clashPos.x, clashPos.y, clashPos.z,
                lookXZ.x, 0.0, lookXZ.z, (byte) 0, (byte) 0));

        REENTRANT_GUARD_DAMAGE.set(Boolean.TRUE);
        try {
            player.hurt(source, amount * 0.45F);
        } finally {
            REENTRANT_GUARD_DAMAGE.set(Boolean.FALSE);
        }
        return true;
    }

    // ==================== SPINNING SLASH (LEVI ACKERMAN) [R] ====================

    public static boolean startSpinningSlash(ServerPlayer player, ItemStack stack) {
        if (!stack.is(ModItems.DUAL_KNIFE) || !(player.level() instanceof ServerLevel level)) {
            return false;
        }
        WeaponsConfig cfg = WeaponsConfig.get();
        if (cfg.requireEmptyOffhand && !player.getOffhandItem().isEmpty()) {
            return false;
        }
        if (player.getCooldowns().isOnCooldown(ModItems.DUAL_KNIFE) || isPlayerDashing(player)) {
            return false;
        }

        if (player.isUsingItem()) {
            player.stopUsingItem();
            onReleaseGuard(player);
        }

        player.getCooldowns().addCooldown(ModItems.DUAL_KNIFE, SPINNING_SLASH_COOLDOWN_TICKS);
        if (cfg.dashDurabilityCost > 0 && !player.getAbilities().instabuild) {
            stack.hurtAndBreak(cfg.dashDurabilityCost, player, EquipmentSlot.MAINHAND);
        }

        double yawRad = Math.toRadians(player.getYRot());
        Vec3 dashDirXZ = new Vec3(-Math.sin(yawRad), 0.0, Math.cos(yawRad)).normalize();

        ActiveSpinningSlash slash = new ActiveSpinningSlash(level, player, dashDirXZ, stack);
        ACTIVE_SPINNING_SLASHES.put(player.getUUID(), slash);

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.DUAL_BLADE_DASH_CHARGE, SoundSource.PLAYERS, 1.05F, 1.25F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.DUAL_BLADE_DASH_WHOOSH, SoundSource.PLAYERS, 1.10F, 0.92F);

        float dur = computeComboDurationTicks(player.getAttributeValue(Attributes.ATTACK_SPEED), DualBladeMoveType.SPINNING_SLASH_DASH);
        ModNetworking.sendDualBladeComboNearby(level, player.position(), new DualBladeComboPayload(
                player.getId(), DualBladeMoveType.SPINNING_SLASH_DASH.id(),
                dur, 1.0F, player.getYRot(), (byte) 2, false, 0.0, 0.0, 0.0));
        return true;
    }

    private static void triggerSpinningSlashFinisher(ActiveSpinningSlash slash, ServerPlayer player) {
        if (slash.finisherTriggered) return;
        slash.finisherTriggered = true;
        slash.ticksUntilIframesEnd = 6;

        ServerLevel level = slash.level;
        Vec3 curVel = player.getDeltaMovement();
        player.setDeltaMovement(curVel.x * 0.20, Math.max(curVel.y, 0.0), curVel.z * 0.20);
        player.hurtMarked = true;

        double yawRad = Math.toRadians(player.getYRot());
        Vec3 forwardXZ = new Vec3(-Math.sin(yawRad), 0.0, Math.cos(yawRad)).normalize();
        Vec3 finisherPos = player.position().add(forwardXZ.scale(1.45)).add(0.0, 1.05, 0.0);

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.DUAL_BLADE_CROSS_SLASH, SoundSource.PLAYERS, 1.25F, 0.88F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.DUAL_BLADE_CRIT, SoundSource.PLAYERS, 1.15F, 0.78F);

        float dur = computeComboDurationTicks(player.getAttributeValue(Attributes.ATTACK_SPEED), DualBladeMoveType.SPINNING_SLASH_FINISHER);
        ModNetworking.sendDualBladeComboNearby(level, player.position(), new DualBladeComboPayload(
                player.getId(), DualBladeMoveType.SPINNING_SLASH_FINISHER.id(),
                dur, 1.0F, player.getYRot(), (byte) 3, true, finisherPos.x, finisherPos.y, finisherPos.z));
        ModNetworking.sendDualBladeVfxNearby(level, new DualBladeVfxPayload(
                DualBladeVfxPayload.KIND_HITSTOP, player.getId(),
                finisherPos.x, finisherPos.y, finisherPos.z,
                0.0, 0.0, 0.0, (byte) 0, (byte) 3));

        AABB sweepBox = player.getBoundingBox().inflate(4.4, 2.5, 4.4);
        Set<UUID> hitSet = new HashSet<>();
        float finisherDamage = slash.baseDamage * 1.60F * slash.critMult;
        for (Entity cand : level.getEntities(player, sweepBox, e -> e != player && e.isAlive())) {
            LivingEntity real = resolveRealLivingTarget(cand);
            if (real == null || !real.isAlive() || !hitSet.add(real.getUUID())) continue;
            double dist = Math.sqrt(cand.distanceToSqr(player.getX(), player.getY(), player.getZ()));
            if (dist > 4.6) continue;
            float healed = dealHalfArmorBypassDamage(
                    level, player, cand, real, finisherDamage,
                    slash.armorPierce, slash.deepWoundsBonus, slash.lifestealPct, 1);
            slash.totalHealed = Math.min(slash.maxLifesteal, slash.totalHealed + healed);
        }
    }

    /**
     * Chia đôi sát thương: 50% physical (playerAttack) + 50% {@link ModDamageTypes#SPINNING_SLASH_PIERCE}
     * (nằm trong {@code #minecraft:bypasses_armor} & {@code #minecraft:bypasses_cooldown}),
     * đảm bảo xuyên chuẩn xác 50% giáp trên cả quái vanilla lẫn Mythic Bosses.
     */
    private static float dealHalfArmorBypassDamage(ServerLevel level, ServerPlayer attacker,
                                                   Entity hurtEntity, LivingEntity real,
                                                   float totalDamage, float extraArmorPierce,
                                                   float deepWoundsBonus, float lifestealPct,
                                                   int bleedStacks) {
        if (!real.isAlive()) return 0.0F;
        if (deepWoundsBonus > 0.0F && real.hasEffect(ModEffects.BLEEDING)) {
            totalDamage *= (1.0F + deepWoundsBonus);
        }
        float half = totalDamage * 0.5F;
        float hpBefore = real.getHealth();
        real.invulnerableTime = 0;

        ARMOR_PIERCE_OVERRIDE.set(extraArmorPierce);
        try {
            hurtEntity.hurt(attacker.damageSources().playerAttack(attacker), half);
            if (real.isAlive()) {
                real.invulnerableTime = 0;
                hurtEntity.hurt(ModDamageTypes.spinningSlashPierce(level, attacker), half);
            }
        } finally {
            ARMOR_PIERCE_OVERRIDE.remove();
        }

        float actualDealt = Math.max(0.0F, hpBefore - real.getHealth());
        if (real.isAlive() && bleedStacks > 0) {
            applyBleeding(level, attacker, real, bleedStacks, deepWoundsBonus);
        }
        if (actualDealt > 0.0F && lifestealPct > 0.0F) {
            float heal = Math.min(WeaponsConfig.get().maxLifestealPerHit, actualDealt * lifestealPct);
            if (heal > 0.0F) {
                attacker.heal(heal);
            }
            return heal;
        }
        return 0.0F;
    }

    // ==================== ARMOR PIERCE & HIT TRACKING ====================

    public static float getActiveArmorPierceFraction(LivingEntity victim, DamageSource source) {
        long now = victim.level().getGameTime();
        float shredBonus = 0.0F;
        Long until = ARMOR_SHRED_UNTIL.get(victim.getUUID());
        if (until != null) {
            if (now <= until) {
                shredBonus = 0.35F;
            } else {
                ARMOR_SHRED_UNTIL.remove(victim.getUUID());
            }
        }
        Float override = ARMOR_PIERCE_OVERRIDE.get();
        if (override != null) {
            return Math.min(0.90F, override + shredBonus);
        }
        ActiveHitContext ctx = ACTIVE_HIT_STACK.get();
        if (ctx != null) {
            return Math.min(0.90F, ctx.armorPiercePercent + shredBonus);
        }
        return shredBonus;
    }

    public static void recordPostMitigationDamage(LivingEntity victim, DamageSource source, float finalDamage) {
        ActiveHitContext ctx = ACTIVE_HIT_STACK.get();
        if (ctx != null && ctx.target == victim) {
            ctx.postMitigationDamage += Math.max(0.0F, finalDamage);
        }
    }

    public static void onLivingHurtReturn(LivingEntity victim, DamageSource source, boolean hurtSucceeded) {
        ActiveHitContext ctx = ACTIVE_HIT_STACK.get();
        if (ctx != null && ctx.target == victim) {
            ctx.hurtSucceeded = ctx.hurtSucceeded || hurtSucceeded;
        }
    }

    public static int computeHurtResistanceTicks(Player player) {
        return Math.min(WeaponsConfig.get().dualBladeHurtResistanceTicks, 2);
    }

    public static boolean isShiftDirectionalMove(@Nullable DualBladeMoveType move) {
        return move != null && move.isShiftExtension();
    }

    public static boolean canTriggerPlunge(Player player, long now, long cooldownUntilTick) {
        return false;
    }

    public static DualBladeMoveType resolveMoveType(Player player, int comboStep, boolean offhandOccupied) {
        int idx = ((comboStep % 6) + 6) % 6;
        return switch (idx) {
            case 0 -> DualBladeMoveType.COMBO_1;
            case 1 -> DualBladeMoveType.COMBO_2;
            case 2 -> DualBladeMoveType.COMBO_3;
            case 3 -> DualBladeMoveType.COMBO_4;
            case 4 -> DualBladeMoveType.COMBO_5;
            default -> DualBladeMoveType.COMBO_6;
        };
    }

    // ==================== PLAYER.ATTACK() HOOKS (VANILLA / FAKEPLAYER COMPATIBLE) ====================

    public static @Nullable ActiveHitContext beginPlayerAttack(Player player, Entity rawTarget) {
        if (player.level().isClientSide || !isHoldingDualBlade(player)) {
            return null;
        }
        LivingEntity realTarget = resolveRealLivingTarget(rawTarget);
        if (realTarget == null) {
            return null;
        }
        ServerLevel level = (ServerLevel) player.level();
        WeaponsConfig cfg = WeaponsConfig.get();
        PlayerCombatState st = stateOf(player);
        long now = level.getGameTime();

        realTarget.invulnerableTime = 0;

        boolean offhandOccupied = isOffhandPenaltyActive(player);
        if (now - st.lastComboTick > COMBO_RESET_TICKS) {
            st.comboStep = 0;
        }

        DualBladeMoveType move;
        boolean advanceCombo = true;
        boolean overrideStep = false;
        int targetStepOverride = 0;

        if (!offhandOccupied && st.parryCounterUntilTick >= now) {
            move = DualBladeMoveType.PARRY_LETHAL_COUNTER;
            st.parryCounterUntilTick = -1000L;
            advanceCombo = false;
        } else {
            move = resolveMoveType(player, st.comboStep, offhandOccupied);
        }

        ItemStack stack = player.getMainHandItem();
        int lifeLv = ModEnchantments.getLevel(level, stack, ModEnchantments.LIFESTEAL);
        int pierceLv = ModEnchantments.getLevel(level, stack, ModEnchantments.ARMOR_PIERCE);
        int woundsLv = ModEnchantments.getLevel(level, stack, ModEnchantments.DEEP_WOUNDS);
        int critLv = ModEnchantments.getLevel(level, stack, ModEnchantments.CRITICAL_STRIKE);

        float lifestealPct = cfg.getLifestealPercent(lifeLv);
        float armorPiercePct = cfg.getArmorPiercePercent(pierceLv);
        float deepWoundsBleedBonus = cfg.getDeepWoundsBonus(woundsLv);

        float critChance = cfg.getCriticalChance(critLv);
        float critMult = cfg.criticalDamageMultiplier;
        boolean isCrit = move == DualBladeMoveType.PARRY_LETHAL_COUNTER
                || move == DualBladeMoveType.COMBO_6
                || (critChance > 0.0F && level.random.nextFloat() < critChance);

        float mult = damageMultiplierForMove(move);
        float baseDmg = (float) Math.max(cfg.dualBladeDamage, player.getAttributeValue(Attributes.ATTACK_DAMAGE));

        ActiveHitContext ctx = new ActiveHitContext(
                player, realTarget, move, mult, armorPiercePct, lifestealPct,
                deepWoundsBleedBonus, isCrit, critMult, advanceCombo,
                overrideStep, targetStepOverride, stack, baseDmg, critChance);
        ACTIVE_HIT_STACK.set(ctx);
        return ctx;
    }

    private static float damageMultiplierForMove(DualBladeMoveType move) {
        return switch (move) {
            case COMBO_1 -> 0.85F;
            case COMBO_2 -> 0.90F;
            case COMBO_3 -> 0.65F; // x2 = 1.30x
            case COMBO_4 -> 0.45F; // x3 = 1.35x
            case COMBO_5 -> 1.15F; // 360° spin cleave
            case COMBO_6 -> 1.25F; // x2 = 2.50x + Hitstop 3t
            case GUILLOTINE_DROP -> 1.45F;
            case LOW_SLIP_LUNGE -> 1.15F;
            case TWIN_SPIRAL_PIERCE -> 1.80F;
            case REVERSE_SWEEPING_RETREAT -> 0.80F;
            case PARRY_LETHAL_COUNTER -> 1.10F; // Physical 50% of 2.20x; matching 1.10x dealt via SPINNING_SLASH_PIERCE
            default -> 1.00F;
        };
    }

    public static float modifyAttackDamage(float originalAmount) {
        ActiveHitContext ctx = ACTIVE_HIT_STACK.get();
        if (ctx == null) {
            return originalAmount;
        }
        float dmg = originalAmount * ctx.damageMultiplier;
        if (ctx.deepWoundsBleedBonus > 0.0F && ctx.target.hasEffect(ModEffects.BLEEDING)) {
            dmg *= (1.0F + ctx.deepWoundsBleedBonus);
        }
        if (ctx.isCrit) {
            dmg *= ctx.critMultiplier;
        }
        return dmg;
    }

    public static void finishPlayerAttack(@Nullable ActiveHitContext ctx) {
        ACTIVE_HIT_STACK.remove();
        if (ctx == null || ctx.player.level().isClientSide) {
            return;
        }
        ServerLevel level = (ServerLevel) ctx.player.level();
        PlayerCombatState st = stateOf(ctx.player);
        long now = level.getGameTime();
        st.lastComboTick = now;
        st.lastMainAttackTick = now;

        if (ctx.setComboStepToAfterHit) {
            st.comboStep = ctx.targetComboStepOverride;
        } else if (ctx.shouldAdvanceCombo) {
            st.comboStep = (st.comboStep + 1) % 6;
        }

        if (ctx.target.isAlive()) {
            applyBleeding(level, ctx.player, ctx.target, 1, ctx.deepWoundsBleedBonus);
        }

        if (ctx.hurtSucceeded && ctx.postMitigationDamage > 0.0F && ctx.lifestealPercent > 0.0F) {
            float healAmt = Math.min(WeaponsConfig.get().maxLifestealPerHit,
                    ctx.postMitigationDamage * ctx.lifestealPercent);
            if (healAmt > 0.0F) {
                ctx.player.heal(healAmt);
            }
        }
        if (ctx.isCrit) {
            level.playSound(null, ctx.target.getX(), ctx.target.getY(), ctx.target.getZ(),
                    ModSounds.DUAL_BLADE_CRIT, SoundSource.PLAYERS, 0.90F, 1.08F);
        }

        ServerPlayer spOpt = (ctx.player instanceof ServerPlayer sp) ? sp : null;
        UUID pid = ctx.player.getUUID();
        UUID tid = ctx.target.getUUID();
        if (ctx.moveType == DualBladeMoveType.COMBO_3) {
            DELAYED_STRIKES.add(new DelayedFollowup(
                    level, spOpt, pid, tid, DualBladeMoveType.COMBO_3,
                    ctx.baseDamageSnapshot, 0.65F, ctx.armorPiercePercent, ctx.lifestealPercent,
                    ctx.critChanceSnapshot, ctx.critMultiplier, ctx.deepWoundsBleedBonus, 1, false, 2));
        } else if (ctx.moveType == DualBladeMoveType.COMBO_4) {
            DELAYED_STRIKES.add(new DelayedFollowup(
                    level, spOpt, pid, tid, DualBladeMoveType.COMBO_4,
                    ctx.baseDamageSnapshot, 0.45F, ctx.armorPiercePercent, ctx.lifestealPercent,
                    ctx.critChanceSnapshot, ctx.critMultiplier, ctx.deepWoundsBleedBonus, 1, false, 2));
            DELAYED_STRIKES.add(new DelayedFollowup(
                    level, spOpt, pid, tid, DualBladeMoveType.COMBO_4,
                    ctx.baseDamageSnapshot, 0.45F, ctx.armorPiercePercent, ctx.lifestealPercent,
                    ctx.critChanceSnapshot, ctx.critMultiplier, ctx.deepWoundsBleedBonus, 1, false, 4));
        } else if (ctx.moveType == DualBladeMoveType.COMBO_5) {
            strike360Sweep(level, ctx.player, ctx.target, ctx.baseDamageSnapshot * 1.15F,
                    ctx.armorPiercePercent, ctx.deepWoundsBleedBonus, ctx.lifestealPercent);
        } else if (ctx.moveType == DualBladeMoveType.COMBO_6) {
            DELAYED_STRIKES.add(new DelayedFollowup(
                    level, spOpt, pid, tid, DualBladeMoveType.COMBO_6,
                    ctx.baseDamageSnapshot, 1.25F, ctx.armorPiercePercent, ctx.lifestealPercent,
                    ctx.critChanceSnapshot, ctx.critMultiplier, ctx.deepWoundsBleedBonus, 1, true, 2));
        } else if (ctx.moveType == DualBladeMoveType.LOW_SLIP_LUNGE && spOpt != null) {
            applyForwardImpulse(level, spOpt, 0.55);
        } else if (ctx.moveType == DualBladeMoveType.PARRY_LETHAL_COUNTER && spOpt != null) {
            // Second half (1.10x) via SPINNING_SLASH_PIERCE -> true 50% armor bypass on full 2.20x Riposte!
            if (ctx.target.isAlive()) {
                float halfPierceDmg = ctx.baseDamageSnapshot * 1.10F * ctx.critMultiplier;
                if (ctx.deepWoundsBleedBonus > 0.0F && ctx.target.hasEffect(ModEffects.BLEEDING)) {
                    halfPierceDmg *= (1.0F + ctx.deepWoundsBleedBonus);
                }
                float hpBefore = ctx.target.getHealth();
                ctx.target.invulnerableTime = 0;
                ctx.target.hurt(ModDamageTypes.spinningSlashPierce(level, spOpt), halfPierceDmg);
                float dealt = Math.max(0.0F, hpBefore - ctx.target.getHealth());
                if (dealt > 0.0F && ctx.lifestealPercent > 0.0F) {
                    float heal = Math.min(WeaponsConfig.get().maxLifestealPerHit, dealt * ctx.lifestealPercent);
                    if (heal > 0.0F) spOpt.heal(heal);
                }
            }
            sendHitstop(level, spOpt, 3);
        }

        if (ctx.moveType != DualBladeMoveType.LOW_SLIP_LUNGE && ctx.moveType != DualBladeMoveType.GUILLOTINE_DROP) {
            applySafeComboLunge(level, ctx.player, 0.16);
        }

        if (spOpt != null) {
            broadcastComboState(level, spOpt, ctx.moveType, true,
                    ctx.target.getX(), ctx.target.getY() + ctx.target.getBbHeight() * 0.5, ctx.target.getZ());
        }
    }

    // ==================== C2S PACKET DISPATCHER ====================

    public static void handleSlashPacket(ServerPlayer player, DualBladeSlashC2SPayload payload) {
        if (!isHoldingDualBlade(player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        WeaponsConfig cfg = WeaponsConfig.get();
        PlayerCombatState st = stateOf(player);
        long now = level.getGameTime();
        byte action = payload.action();

        ActiveSpinningSlash activeSlash = ACTIVE_SPINNING_SLASHES.get(player.getUUID());
        if (activeSlash != null && !activeSlash.finisherTriggered
                && (action == DualBladeSlashC2SPayload.ACTION_EARLY_SPINNING_FINISHER
                || action == DualBladeSlashC2SPayload.ACTION_ATTACK)) {
            triggerSpinningSlashFinisher(activeSlash, player);
            return;
        }

        if (action == DualBladeSlashC2SPayload.ACTION_CAST_SPINNING_SLASH) {
            startSpinningSlash(player, player.getMainHandItem());
            return;
        }

        boolean offhandOccupied = isOffhandPenaltyActive(player);
        if (action == DualBladeSlashC2SPayload.ACTION_PARRY_COUNTER) {
            if (!offhandOccupied && st.parryCounterUntilTick >= now) {
                executeRiposteCounter(level, player, payload.targetEntityId());
                st.parryCounterUntilTick = -1000L;
            }
            return;
        }

        if (action == DualBladeSlashC2SPayload.ACTION_SHIFT_SPIRAL_PIERCE
                || action == DualBladeSlashC2SPayload.ACTION_SHIFT_RETREAT_CUT) {
            return;
        }

        if (action == DualBladeSlashC2SPayload.ACTION_ATTACK) {
            if (payload.targetEntityId() >= 0 && now - st.lastMainAttackTick <= 1L) {
                return;
            }
            if (now - st.lastComboTick > COMBO_RESET_TICKS) {
                st.comboStep = 0;
            }
            DualBladeMoveType move = resolveMoveType(player, st.comboStep, offhandOccupied);
            st.lastComboTick = now;
            st.lastMainAttackTick = now;

            st.comboStep = (st.comboStep + 1) % 6;
            applySafeComboLunge(level, player, 0.16);

            boolean hitSomething = performWhiffOrArcSweep(level, player, move, cfg);
            broadcastComboState(level, player, move, hitSomething,
                    player.getX(), player.getY() + 1.0, player.getZ());
        }
    }

    private static void executeRiposteCounter(ServerLevel level, ServerPlayer player, int targetEntityId) {
        WeaponsConfig cfg = WeaponsConfig.get();
        ItemStack stack = player.getMainHandItem();
        float pierce = cfg.getArmorPiercePercent(ModEnchantments.getLevel(level, stack, ModEnchantments.ARMOR_PIERCE));
        float life = cfg.getLifestealPercent(ModEnchantments.getLevel(level, stack, ModEnchantments.LIFESTEAL));
        float wounds = cfg.getDeepWoundsBonus(ModEnchantments.getLevel(level, stack, ModEnchantments.DEEP_WOUNDS));
        float baseDmg = (float) Math.max(cfg.dualBladeDamage, player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        float riposteDmg = baseDmg * 2.20F * cfg.criticalDamageMultiplier;

        double yr = Math.toRadians(player.getYRot());
        Vec3 forward = new Vec3(-Math.sin(yr), 0.0, Math.cos(yr)).normalize();
        applyForwardImpulse(level, player, 0.45);

        LivingEntity bestTarget = null;
        if (targetEntityId >= 0) {
            bestTarget = resolveRealLivingTarget(level.getEntity(targetEntityId));
        }
        AABB box = player.getBoundingBox().inflate(3.8, 2.0, 3.8);
        Set<UUID> hit = new HashSet<>();
        for (Entity cand : level.getEntities(player, box, e -> e != player && e.isAlive())) {
            LivingEntity real = resolveRealLivingTarget(cand);
            if (real == null || !real.isAlive() || !hit.add(real.getUUID())) continue;
            if (bestTarget != null && real != bestTarget && cand.distanceToSqr(player) > 10.0) continue;
            dealHalfArmorBypassDamage(level, player, cand, real, riposteDmg, pierce, wounds, life, 2);
        }

        Vec3 center = player.position().add(forward.scale(1.4)).add(0.0, 1.05, 0.0);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.DUAL_BLADE_CROSS_SLASH, SoundSource.PLAYERS, 1.2F, 0.92F);
        broadcastComboState(level, player, DualBladeMoveType.PARRY_LETHAL_COUNTER, true, center.x, center.y, center.z);
        sendHitstop(level, player, 3);
    }

    private static void executeTwinSpiralPierce(ServerLevel level, ServerPlayer player) {
        WeaponsConfig cfg = WeaponsConfig.get();
        ItemStack stack = player.getMainHandItem();
        float pierce = cfg.getArmorPiercePercent(ModEnchantments.getLevel(level, stack, ModEnchantments.ARMOR_PIERCE));
        float life = cfg.getLifestealPercent(ModEnchantments.getLevel(level, stack, ModEnchantments.LIFESTEAL));
        float wounds = cfg.getDeepWoundsBonus(ModEnchantments.getLevel(level, stack, ModEnchantments.DEEP_WOUNDS));
        float critChance = cfg.getCriticalChance(ModEnchantments.getLevel(level, stack, ModEnchantments.CRITICAL_STRIKE));
        float baseDmg = (float) Math.max(cfg.dualBladeDamage, player.getAttributeValue(Attributes.ATTACK_DAMAGE));

        double yr = Math.toRadians(player.getYRot());
        Vec3 forward = new Vec3(-Math.sin(yr), 0.0, Math.cos(yr)).normalize();

        ACTIVE_SPIRAL_PIERCES.add(new ActiveSpiralPierce(
                level, player, forward, baseDmg * 1.80F,
                pierce, life, critChance, cfg.criticalDamageMultiplier, wounds));

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.DUAL_BLADE_DASH_WHOOSH, SoundSource.PLAYERS, 1.05F, 1.38F);
        broadcastComboState(level, player, DualBladeMoveType.TWIN_SPIRAL_PIERCE, false,
                player.getX(), player.getY() + 1.0, player.getZ());
    }

    private static void executeReverseSweepingRetreat(ServerLevel level, ServerPlayer player) {
        WeaponsConfig cfg = WeaponsConfig.get();
        ItemStack stack = player.getMainHandItem();
        float pierce = cfg.getArmorPiercePercent(ModEnchantments.getLevel(level, stack, ModEnchantments.ARMOR_PIERCE));
        float life = cfg.getLifestealPercent(ModEnchantments.getLevel(level, stack, ModEnchantments.LIFESTEAL));
        float wounds = cfg.getDeepWoundsBonus(ModEnchantments.getLevel(level, stack, ModEnchantments.DEEP_WOUNDS));
        float baseDmg = (float) Math.max(cfg.dualBladeDamage, player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        float dmg = baseDmg * 0.80F;

        double yr = Math.toRadians(player.getYRot());
        Vec3 forward = new Vec3(-Math.sin(yr), 0.0, Math.cos(yr)).normalize();
        long now = level.getGameTime();

        AABB box = player.getBoundingBox().inflate(3.5, 1.6, 3.5);
        Set<UUID> hit = new HashSet<>();
        boolean connected = false;
        for (Entity cand : level.getEntities(player, box, e -> e != player && e.isAlive())) {
            LivingEntity real = resolveRealLivingTarget(cand);
            if (real == null || !real.isAlive() || !hit.add(real.getUUID())) continue;
            Vec3 to = cand.position().subtract(player.position());
            Vec3 horiz = new Vec3(to.x, 0.0, to.z);
            if (horiz.lengthSqr() > 3.55 * 3.55) continue;
            if (horiz.lengthSqr() > 1.0E-4 && horiz.normalize().dot(forward) < 0.15) continue;

            connected = true;
            dealStandardDirectHit(level, player, cand, real, dmg, pierce, wounds, life, 1);
            real.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1, false, false, true));
        }

        player.setDeltaMovement(-forward.x * 0.96, 0.22, -forward.z * 0.96);
        player.hurtMarked = true;
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.DUAL_BLADE_SLASH, SoundSource.PLAYERS, 0.95F, 1.28F);
        broadcastComboState(level, player, DualBladeMoveType.REVERSE_SWEEPING_RETREAT, connected,
                player.getX(), player.getY() + 1.0, player.getZ());
        stateOf(player).lastComboTick = now;
    }

    private static void startGuillotineDrop(ServerLevel level, ServerPlayer player) {
        WeaponsConfig cfg = WeaponsConfig.get();
        ItemStack stack = player.getMainHandItem();
        float pierce = cfg.getArmorPiercePercent(ModEnchantments.getLevel(level, stack, ModEnchantments.ARMOR_PIERCE));
        float life = cfg.getLifestealPercent(ModEnchantments.getLevel(level, stack, ModEnchantments.LIFESTEAL));
        float wounds = cfg.getDeepWoundsBonus(ModEnchantments.getLevel(level, stack, ModEnchantments.DEEP_WOUNDS));
        float critChance = cfg.getCriticalChance(ModEnchantments.getLevel(level, stack, ModEnchantments.CRITICAL_STRIKE));
        float baseDmg = (float) Math.max(cfg.dualBladeDamage, player.getAttributeValue(Attributes.ATTACK_DAMAGE));

        Vec3 vel = player.getDeltaMovement();
        player.setDeltaMovement(vel.x * 0.65, -0.82, vel.z * 0.65);
        player.hurtMarked = true;

        ACTIVE_GUILLOTINES.put(player.getUUID(), new ActiveGuillotineDrop(
                level, player, player.getY(), baseDmg,
                pierce, life, critChance, cfg.criticalDamageMultiplier, wounds));
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.DUAL_BLADE_DASH_WHOOSH, SoundSource.PLAYERS, 0.95F, 1.25F);
        broadcastComboState(level, player, DualBladeMoveType.GUILLOTINE_DROP, false,
                player.getX(), player.getY(), player.getZ());
    }

    private static boolean performWhiffOrArcSweep(ServerLevel level, ServerPlayer player, DualBladeMoveType move, WeaponsConfig cfg) {
        ItemStack stack = player.getMainHandItem();
        float pierce = cfg.getArmorPiercePercent(ModEnchantments.getLevel(level, stack, ModEnchantments.ARMOR_PIERCE));
        float life = cfg.getLifestealPercent(ModEnchantments.getLevel(level, stack, ModEnchantments.LIFESTEAL));
        float wounds = cfg.getDeepWoundsBonus(ModEnchantments.getLevel(level, stack, ModEnchantments.DEEP_WOUNDS));
        float baseDmg = (float) Math.max(cfg.dualBladeDamage, player.getAttributeValue(Attributes.ATTACK_DAMAGE));

        double range = (move == DualBladeMoveType.COMBO_5) ? 3.2 : 3.0;
        double minDot = (move == DualBladeMoveType.COMBO_5) ? -1.0 : 0.25;
        double yr = Math.toRadians(player.getYRot());
        Vec3 forward = new Vec3(-Math.sin(yr), 0.0, Math.cos(yr)).normalize();

        AABB box = player.getBoundingBox().inflate(range, 1.6, range);
        Set<UUID> hit = new HashSet<>();
        boolean any = false;
        float dmg = baseDmg * damageMultiplierForMove(move);

        for (Entity cand : level.getEntities(player, box, e -> e != player && e.isAlive())) {
            LivingEntity real = resolveRealLivingTarget(cand);
            if (real == null || !real.isAlive() || !hit.add(real.getUUID())) continue;
            Vec3 to = cand.position().subtract(player.position());
            Vec3 horiz = new Vec3(to.x, 0.0, to.z);
            if (horiz.lengthSqr() > range * range) continue;
            if (minDot > -0.99 && horiz.lengthSqr() > 1.0E-4 && horiz.normalize().dot(forward) < minDot) continue;

            any = true;
            dealStandardDirectHit(level, player, cand, real, dmg, pierce, wounds, life, 1);
            if (move == DualBladeMoveType.COMBO_3) {
                DELAYED_STRIKES.add(new DelayedFollowup(
                        level, player, player.getUUID(), real.getUUID(), move,
                        baseDmg, 0.65F, pierce, life, 0.0F, cfg.criticalDamageMultiplier, wounds, 1, false, 2));
            } else if (move == DualBladeMoveType.COMBO_4) {
                DELAYED_STRIKES.add(new DelayedFollowup(
                        level, player, player.getUUID(), real.getUUID(), move,
                        baseDmg, 0.45F, pierce, life, 0.0F, cfg.criticalDamageMultiplier, wounds, 1, false, 2));
                DELAYED_STRIKES.add(new DelayedFollowup(
                        level, player, player.getUUID(), real.getUUID(), move,
                        baseDmg, 0.45F, pierce, life, 0.0F, cfg.criticalDamageMultiplier, wounds, 1, false, 4));
            } else if (move == DualBladeMoveType.COMBO_6) {
                DELAYED_STRIKES.add(new DelayedFollowup(
                        level, player, player.getUUID(), real.getUUID(), move,
                        baseDmg, 1.25F, pierce, life, 0.0F, cfg.criticalDamageMultiplier, wounds, 1, true, 2));
            }
        }
        if (any && move == DualBladeMoveType.COMBO_6) {
            sendHitstop(level, player, 3);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                move.isDoubleStrike() ? ModSounds.DUAL_BLADE_CROSS_SLASH : ModSounds.DUAL_BLADE_SLASH,
                SoundSource.PLAYERS, 0.85F, 1.08F + level.random.nextFloat() * 0.16F);
        return any;
    }

    private static void strike360Sweep(ServerLevel level, Player player, LivingEntity skipTarget,
                                       float damage, float armorPierce, float deepWoundsBonus, float lifestealPct) {
        if (!(player instanceof ServerPlayer sp)) return;
        AABB box = player.getBoundingBox().inflate(3.25, 1.6, 3.25);
        Set<UUID> hit = new HashSet<>();
        hit.add(skipTarget.getUUID());
        for (Entity cand : level.getEntities(player, box, e -> e != player && e.isAlive())) {
            LivingEntity real = resolveRealLivingTarget(cand);
            if (real == null || !real.isAlive() || !hit.add(real.getUUID())) continue;
            if (cand.distanceToSqr(player) > 3.3 * 3.3) continue;
            dealStandardDirectHit(level, sp, cand, real, damage, armorPierce, deepWoundsBonus, lifestealPct, 1);
        }
    }

    private static float dealStandardDirectHit(ServerLevel level, ServerPlayer attacker,
                                               Entity hurtEntity, LivingEntity real,
                                               float damage, float armorPierce,
                                               float deepWoundsBonus, float lifestealPct,
                                               int bleedStacks) {
        if (!real.isAlive()) return 0.0F;
        if (deepWoundsBonus > 0.0F && real.hasEffect(ModEffects.BLEEDING)) {
            damage *= (1.0F + deepWoundsBonus);
        }
        float hpBefore = real.getHealth();
        real.invulnerableTime = 0;
        ARMOR_PIERCE_OVERRIDE.set(armorPierce);
        try {
            hurtEntity.hurt(attacker.damageSources().playerAttack(attacker), damage);
        } finally {
            ARMOR_PIERCE_OVERRIDE.remove();
        }
        float actual = Math.max(0.0F, hpBefore - real.getHealth());
        if (real.isAlive() && bleedStacks > 0) {
            applyBleeding(level, attacker, real, bleedStacks, deepWoundsBonus);
        }
        if (actual > 0.0F && lifestealPct > 0.0F) {
            float heal = Math.min(WeaponsConfig.get().maxLifestealPerHit, actual * lifestealPct);
            if (heal > 0.0F) {
                attacker.heal(heal);
            }
            return heal;
        }
        return 0.0F;
    }

    // ==================== BLEEDING & MOVEMENT SAFETY ====================

    public static void applyBleeding(ServerLevel level, Player attacker, LivingEntity target,
                                     int stacksToAdd, float deepWoundsBonus) {
        if (!target.isAlive() || stacksToAdd <= 0) return;
        WeaponsConfig cfg = WeaponsConfig.get();
        int maxStacks = cfg.bleedBaseMaxStacks;
        MobEffectInstance existing = target.getEffect(ModEffects.BLEEDING);
        int curAmp = existing != null ? existing.getAmplifier() : -1;
        int newAmp = Math.min(maxStacks - 1, Math.max(0, curAmp + stacksToAdd));

        BleedTracker tracker = BLEED_TRACKERS.computeIfAbsent(target.getUUID(), id -> new BleedTracker());
        tracker.attackerRef = new WeakReference<>(attacker);
        tracker.attackerId = attacker.getUUID();
        tracker.deepWoundsBonus = Math.max(tracker.deepWoundsBonus, deepWoundsBonus);
        target.addEffect(new MobEffectInstance(ModEffects.BLEEDING, cfg.bleedDurationTicks, newAmp, false, false, true));
    }

    public static float getBleedDeepWoundsBonus(LivingEntity entity) {
        BleedTracker t = BLEED_TRACKERS.get(entity.getUUID());
        return t != null ? t.deepWoundsBonus : 0.0F;
    }

    public static boolean consumeBleedTickReady(LivingEntity entity, int intervalTicks) {
        long now = entity.level().getGameTime();
        BleedTracker tracker = BLEED_TRACKERS.computeIfAbsent(entity.getUUID(), id -> new BleedTracker());
        if (now - tracker.lastBleedTick >= intervalTicks) {
            tracker.lastBleedTick = now;
            return true;
        }
        return false;
    }

    public static @Nullable Entity resolveBleedAttacker(LivingEntity victim) {
        BleedTracker t = BLEED_TRACKERS.get(victim.getUUID());
        if (t == null) return null;
        Player ref = t.attackerRef.get();
        if (ref != null && !ref.isRemoved()) {
            return ref;
        }
        if (t.attackerId == null || !(victim.level() instanceof ServerLevel sl)) {
            return null;
        }
        return sl.getPlayerByUUID(t.attackerId);
    }

    public static boolean isForwardStepSafe(ServerLevel level, Player player, double dx, double dz) {
        Vec3 start = player.position().add(0.0, 0.2, 0.0);
        Vec3 end = start.add(dx, 0.0, dz);
        HitResult hit = level.clip(new ClipContext(
                start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.BLOCK) {
            return false;
        }
        BlockPos destBelow = BlockPos.containing(player.getX() + dx, player.getY() - 1.5, player.getZ() + dz);
        BlockPos destBelow2 = destBelow.below();
        BlockState below = level.getBlockState(destBelow);
        return !below.isAir()
                || !level.getBlockState(destBelow2).getCollisionShape(level, destBelow2).isEmpty()
                || !player.onGround();
    }

    private static void applySafeComboLunge(ServerLevel level, Player player, double strength) {
        if (!WeaponsConfig.get().enableComboLunge || player.isShiftKeyDown()) return;
        PlayerCombatState st = stateOf(player);
        long now = level.getGameTime();
        if (now - st.lastLungeGameTime < 3L) return;
        st.lastLungeGameTime = now;

        double yaw = Math.toRadians(player.getYRot());
        double dx = -Math.sin(yaw) * strength;
        double dz = Math.cos(yaw) * strength;
        if (!isForwardStepSafe(level, player, dx, dz)) return;

        Vec3 cur = player.getDeltaMovement();
        player.setDeltaMovement(cur.x * 0.45 + dx, cur.y, cur.z * 0.45 + dz);
        player.hurtMarked = true;
    }

    private static void applyForwardImpulse(ServerLevel level, ServerPlayer player, double strength) {
        double yaw = Math.toRadians(player.getYRot());
        double dx = -Math.sin(yaw) * strength;
        double dz = Math.cos(yaw) * strength;
        if (!isForwardStepSafe(level, player, dx, dz)) return;
        Vec3 cur = player.getDeltaMovement();
        player.setDeltaMovement(cur.x * 0.35 + dx, Math.max(cur.y, 0.04), cur.z * 0.35 + dz);
        player.hurtMarked = true;
    }

    public static float computeComboDurationTicks(double actualAttackSpeed, DualBladeMoveType moveType) {
        if (moveType == DualBladeMoveType.SPINNING_SLASH_DASH) {
            return (float) SPINNING_SLASH_DASH_TICKS;
        }
        if (moveType.isBasicCombo()) {
            // Đồng bộ tốc độ animation 6 đòn đánh thường sát nhịp Attack Speed gốc 2.5 (8.0 ticks/hit), không bị chậm trễ!
            float basicBase = switch (moveType) {
                case COMBO_1, COMBO_2 -> 6.5F;
                case COMBO_3 -> 7.2F;
                case COMBO_4, COMBO_5 -> 8.0F;
                case COMBO_6 -> 8.8F;
                default -> 6.5F;
            };
            float basicSpeedFactor = (float) Mth.clamp(2.5 / Math.max(1.0, actualAttackSpeed), 0.65, 1.35);
            return Math.max(3.5F, basicBase * basicSpeedFactor);
        }
        float base = switch (moveType) {
            case GUILLOTINE_DROP -> 10.0F;
            case LOW_SLIP_LUNGE -> 7.0F;
            case TWIN_SPIRAL_PIERCE -> 9.0F;
            case REVERSE_SWEEPING_RETREAT -> 9.0F;
            case SPINNING_SLASH_DASH -> (float) SPINNING_SLASH_DASH_TICKS;
            case SPINNING_SLASH_FINISHER -> 10.0F;
            case DAGGER_DEFLECT_PARRY -> 6.0F;
            case PARRY_LETHAL_COUNTER -> 9.0F;
            default -> 9.0F;
        };
        float speedFactor = (float) Mth.clamp(3.0 / Math.max(1.0, actualAttackSpeed), 0.72, 1.35);
        return Math.max(4.0F, base * speedFactor);
    }

    private static void broadcastComboState(ServerLevel level, ServerPlayer player, DualBladeMoveType move,
                                            boolean hitConnected, double hx, double hy, double hz) {
        float dur = computeComboDurationTicks(player.getAttributeValue(Attributes.ATTACK_SPEED), move);
        ModNetworking.sendDualBladeComboNearby(level, player.position(), new DualBladeComboPayload(
                player.getId(), move.id(), dur, 1.0F, player.getYRot(), (byte) 0,
                hitConnected, hx, hy, hz));
    }

    private static void sendHitstop(ServerLevel level, Player player, int ticks) {
        ModNetworking.sendDualBladeVfxNearby(level, new DualBladeVfxPayload(
                DualBladeVfxPayload.KIND_HITSTOP, player.getId(),
                player.getX(), player.getY(), player.getZ(),
                0.0, 0.0, 0.0, (byte) 0, (byte) ticks));
    }

    public static void syncPlayerAttributeModifiers(ServerPlayer player, long now) {
        WeaponsConfig cfg = WeaponsConfig.get();
        AttributeInstance atkSpd = player.getAttribute(Attributes.ATTACK_SPEED);
        if (atkSpd == null) return;

        boolean holding = isHoldingDualBlade(player);
        boolean offhandPenalty = holding && isOffhandPenaltyActive(player);
        float desiredDelta = offhandPenalty ? (float) (cfg.offhandOccupiedAttackSpeed - cfg.dualBladeAttackSpeed) : 0.0F;

        PlayerCombatState st = stateOf(player);
        if (Float.compare(st.cachedAtkSpdMod, desiredDelta) != 0) {
            atkSpd.removeModifier(DUAL_KNIFE_SPEED_MOD_ID);
            if (Math.abs(desiredDelta) > 1.0E-4F) {
                atkSpd.addTransientModifier(new AttributeModifier(
                        DUAL_KNIFE_SPEED_MOD_ID, desiredDelta, AttributeModifier.Operation.ADD_VALUE));
            }
            st.cachedAtkSpdMod = desiredDelta;
        }
    }

    // ==================== SERVER TICK ====================

    public static void tickServer(MinecraftServer server) {
        long now = server.overworld().getGameTime();

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            syncPlayerAttributeModifiers(player, now);
            PlayerCombatState st = PLAYER_STATES.get(player.getUUID());
            if (st != null && st.guarding && (!player.isUsingItem() || !player.getUseItem().is(ModItems.DUAL_KNIFE))) {
                onReleaseGuard(player);
            }
        }

        // 1. Delayed Multi-Hit Strikes (COMBO_3, COMBO_4, COMBO_6)
        Iterator<DelayedFollowup> itDelay = DELAYED_STRIKES.iterator();
        while (itDelay.hasNext()) {
            DelayedFollowup d = itDelay.next();
            d.ticksRemaining--;
            if (d.ticksRemaining > 0) continue;
            itDelay.remove();

            ServerPlayer sp = resolveActivePlayer(d.level, d.playerRef, d.playerId);
            Entity ent = d.level.getEntity(d.targetId);
            LivingEntity real = resolveRealLivingTarget(ent);
            if (sp == null || real == null || !real.isAlive()) continue;

            float hitDmg = d.baseDamage * d.mult;
            if (d.critChance > 0.0F && d.level.random.nextFloat() < d.critChance) {
                hitDmg *= d.critMult;
            }
            dealStandardDirectHit(d.level, sp, ent, real, hitDmg, d.armorPierce,
                    d.deepWoundsBonus, d.lifestealPct, d.bleedStacks);
            if (d.triggerHitstop) {
                sendHitstop(d.level, sp, 2);
            }
            d.level.playSound(null, real.getX(), real.getY(), real.getZ(),
                    d.triggerHitstop ? ModSounds.DUAL_BLADE_CROSS_SLASH : ModSounds.DUAL_BLADE_SLASH,
                    SoundSource.PLAYERS, 0.85F, 1.15F + d.level.random.nextFloat() * 0.15F);
        }

        // 2. Shift + W Twin Spiral Pierce (5b dash + 1.8x + Bleed & Armor Shred 3s)
        Iterator<ActiveSpiralPierce> itSpiral = ACTIVE_SPIRAL_PIERCES.iterator();
        while (itSpiral.hasNext()) {
            ActiveSpiralPierce s = itSpiral.next();
            s.age++;
            ServerPlayer sp = resolveActivePlayer(s.level, s.playerRef, s.playerId);
            if (sp == null || !isHoldingDualBlade(sp) || s.age > ActiveSpiralPierce.DURATION) {
                itSpiral.remove();
                continue;
            }
            double stepSpeed = 0.72;
            sp.setDeltaMovement(s.dirXZ.x * stepSpeed, Math.max(sp.getDeltaMovement().y, 0.0), s.dirXZ.z * stepSpeed);
            sp.hurtMarked = true;

            AABB box = sp.getBoundingBox().inflate(1.70, 1.25, 1.70);
            for (Entity cand : s.level.getEntities(sp, box, e -> e != sp && e.isAlive())) {
                LivingEntity real = resolveRealLivingTarget(cand);
                if (real == null || !real.isAlive() || !s.hitTargets.add(real.getUUID())) continue;
                float dmg = s.totalDamage;
                if (s.critChance > 0.0F && s.level.random.nextFloat() < s.critChance) {
                    dmg *= s.critMult;
                }
                dealStandardDirectHit(s.level, sp, cand, real, dmg, s.armorPierce,
                        s.deepWoundsBonus, s.lifestealPct, 2);
                ARMOR_SHRED_UNTIL.put(real.getUUID(), now + ARMOR_SHRED_DURATION_TICKS);
                real.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ARMOR_SHRED_DURATION_TICKS, 0, false, false, true));
                s.level.playSound(null, real.getX(), real.getY(), real.getZ(),
                        ModSounds.DUAL_BLADE_CRIT, SoundSource.PLAYERS, 0.95F, 1.28F);
            }
        }

        // 3. Airborne Falling Guillotine Drop
        Iterator<Map.Entry<UUID, ActiveGuillotineDrop>> itAir = ACTIVE_GUILLOTINES.entrySet().iterator();
        while (itAir.hasNext()) {
            ActiveGuillotineDrop g = itAir.next().getValue();
            g.ticks++;
            ServerPlayer sp = resolveActivePlayer(g.level, g.playerRef, g.playerId);
            if (sp == null || !isHoldingDualBlade(sp) || g.ticks > PLUNGE_MAX_TICKS
                    || sp.isInWater() || sp.getAbilities().flying
                    || sp.isFallFlying() || sp.isPassenger()) {
                itAir.remove();
                continue;
            }
            if (sp.onGround()) {
                double dropDist = Math.max(0.0, g.startY - sp.getY());
                float bonus = (float) Math.min(0.45, dropDist * 0.08);
                float dmg = g.baseDamage * (1.45F + bonus);
                AABB aoe = sp.getBoundingBox().inflate(2.8, 1.5, 2.8);
                Set<UUID> hit = new HashSet<>();
                for (Entity cand : g.level.getEntities(sp, aoe, e -> e != sp && e.isAlive())) {
                    LivingEntity real = resolveRealLivingTarget(cand);
                    if (real == null || !real.isAlive() || !hit.add(real.getUUID())) continue;
                    dealStandardDirectHit(g.level, sp, cand, real, dmg, g.armorPierce,
                            g.deepWoundsBonus, g.lifestealPct, 2);
                }
                sp.fallDistance = 0.0F;
                g.level.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                        ModSounds.DUAL_BLADE_CROSS_SLASH, SoundSource.PLAYERS, 1.05F, 0.90F);
                itAir.remove();
            } else {
                Vec3 vel = sp.getDeltaMovement();
                sp.setDeltaMovement(vel.x, Math.min(vel.y, -0.78), vel.z);
                sp.hurtMarked = true;
            }
        }

        // 4. Spinning Slash (Levi Ackerman): 14t / 7.5b dash, 5 hits x 0.65x every 2t in r=2.2b -> auto Phase 2
        Iterator<ActiveSpinningSlash> itSlash = ACTIVE_SPINNING_SLASHES.values().iterator();
        while (itSlash.hasNext()) {
            ActiveSpinningSlash slash = itSlash.next();
            if (slash.finisherTriggered) {
                slash.ticksUntilIframesEnd--;
                if (slash.ticksUntilIframesEnd <= 0) {
                    itSlash.remove();
                }
                continue;
            }

            ServerPlayer sp = resolveActivePlayer(slash.level, slash.playerRef, slash.playerId);
            if (sp == null || !isHoldingDualBlade(sp) || sp.isSpectator()) {
                itSlash.remove();
                continue;
            }

            slash.tick++;
            if (slash.ticksUntilIframesEnd > 0) slash.ticksUntilIframesEnd--;
            sp.fallDistance = 0.0F;

            double speed = 7.5 / (double) SPINNING_SLASH_DASH_TICKS;
            double dx = slash.dashDirXZ.x * speed;
            double dz = slash.dashDirXZ.z * speed;
            if (isForwardStepSafe(slash.level, sp, dx, dz)) {
                double dragMult = sp.onGround() ? 1.45 : 1.0;
                sp.setDeltaMovement(dx * dragMult, Math.max(sp.getDeltaMovement().y, 0.02), dz * dragMult);
                sp.hurtMarked = true;
                if (!sp.getClass().equals(ServerPlayer.class)) {
                    sp.setPos(sp.getX() + dx, sp.getY(), sp.getZ() + dz);
                }
            }

            if (slash.tick == 2 || slash.tick == 4 || slash.tick == 6 || slash.tick == 8 || slash.tick == 10) {
                AABB aura = sp.getBoundingBox().inflate(2.25, 1.5, 2.25);
                Set<UUID> hit = new HashSet<>();
                float spinDmg = slash.baseDamage * 0.65F;
                for (Entity cand : slash.level.getEntities(sp, aura, e -> e != sp && e.isAlive())) {
                    LivingEntity real = resolveRealLivingTarget(cand);
                    if (real == null || !real.isAlive() || !hit.add(real.getUUID())) continue;
                    double dist = Math.sqrt(cand.distanceToSqr(sp.getX(), sp.getY(), sp.getZ()));
                    if (dist > 2.2 + cand.getBbWidth() * 0.5) continue;

                    float healed = dealStandardDirectHit(
                            slash.level, sp, cand, real, spinDmg, slash.armorPierce,
                            slash.deepWoundsBonus, slash.lifestealPct, 1);
                    slash.totalHealed = Math.min(slash.maxLifesteal, slash.totalHealed + healed);
                }
                slash.level.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                        (slash.tick % 4 == 0) ? ModSounds.DUAL_BLADE_CRIT : ModSounds.DUAL_BLADE_SLASH,
                        SoundSource.PLAYERS, 0.85F, 1.38F);
            }

            if (slash.tick >= SPINNING_SLASH_DASH_TICKS) {
                triggerSpinningSlashFinisher(slash, sp);
            }
        }

        ARMOR_SHRED_UNTIL.entrySet().removeIf(e -> now > e.getValue());
        BLEED_TRACKERS.entrySet().removeIf(e -> e.getValue().lastBleedTick > 0L && now - e.getValue().lastBleedTick > 400L);
    }
}
