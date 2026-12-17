package com.abyssalrpg.combat;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.item.BlueRoseSwordItem;
import com.abyssalrpg.item.NightSkyBladeItem;
import com.abyssalrpg.network.BlueRoseSyncPayload;
import com.abyssalrpg.network.KiritoSkillVfxPayload;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.network.NightSkySyncPayload;
import com.abyssalrpg.registry.ModItems;
import com.abyssalrpg.registry.ModSounds;
import com.abyssalrpg.util.SmoothAnimMath;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Hệ thống chiến đấu + chống spam + VFX hợp nhất cho **Night Sky Sword** & **Blue Rose Sword** (*SAO: Alicization*):
 * - **Anti-Spam Timing & Global Cast Lock:**
 *   * Song Kiếm (10-Hit Combo): giãn cách `6 ticks` (`0.30s`), cửa sổ `40 ticks` (`2.0s`), hồi thế sau Hit 10 `18 ticks` (`0.90s`).
 *   * Cầm lẻ 1 Kiếm (5-Hit Combo): giãn cách `11 ticks` (`0.55s`), cửa sổ `45 ticks` (`2.25s`), hồi thế sau Hit 5 `20 ticks` (`1.00s`).
 *   * Guard / Perfect Parry: cửa sổ `5 ticks` đầu; nhả nút hoặc hụt Parry áp `parryCooldown = 24 ticks` (`1.20s`).
 *   * Global Cast Lock: `[RMB]` Skill khóa `12–14 ticks` (CD cố định `6.0s` = `120t`); `[R]` Ultimate khóa `26–30 ticks` (CD cố định `14.0s` = `280t`).
 *   * Action Bar HUD: hiển thị liên tục `[RMB] ...s | [R] ...s` khi cầm kiếm.
 */
public final class KiritoDualBladesHandler {
    // Anti-spam pacing & combo windows (ticks)
    public static final long DUAL_ATTACK_PACING_TICKS = 6L;        // 0.30s
    public static final long DUAL_COMBO_WINDOW_TICKS = 40L;        // 2.00s
    public static final long DUAL_FINISHER_RECOVERY_TICKS = 18L;   // 0.90s sau Hit 10

    public static final long SOLO_ATTACK_PACING_TICKS = 11L;       // 0.55s
    public static final long SOLO_COMBO_WINDOW_TICKS = 45L;        // 2.25s
    public static final long SOLO_FINISHER_RECOVERY_TICKS = 20L;   // 1.00s sau Hit 5

    public static final long PERFECT_PARRY_WINDOW_TICKS = 7L;      // 0.35s responsive Perfect Parry window!
    public static final int PERFECT_PARRY_HITSTOP_TICKS = 4;       // 0.20s impact hit-stop frame
    public static final long PARRY_COOLDOWN_TICKS = 24L;           // 1.20s chống spam Parry
    public static final long PARRY_CDR_REDUCE_TICKS = 30L;         // -1.50s hồi chiêu [RMB]/[R] khi Perfect Parry!

    // Fixed Skill Cooldowns & Global Cast Locks (ticks)
    private static final long RMB_SKILL_CD_TICKS = 120L;           // 6.0s cố định
    private static final long R_ULTIMATE_CD_TICKS = 280L;          // 14.0s cố định

    private static final int VORPAL_CAST_TICKS = 12;               // 0.60s
    private static final int SONIC_LEAP_CAST_TICKS = 12;           // 0.60s
    private static final int DOUBLE_CIRCULAR_TOTAL_TICKS = 8;      // 0.40s (lao 6t easeOutQuart, Hit 1 @t2, Hit 2 @t5, mở khóa @t8!)
    private static final int NIGHT_SKY_EXPANSION_CAST_TICKS = 26;  // 1.30s
    private static final int BLUE_ROSE_BLOOM_CAST_TICKS = 30;      // 1.50s (nổ vỡ băng đúng lúc 1.5s!)
    private static final int STARBURST_TOTAL_TICKS = 18;           // 0.90s = 2t lao áp sát + 13t 16 liên trảm (1-2 hit/t) + 3t chốt hạ X!
    private static final int ECLIPSE_TOTAL_TICKS = 22;             // 1.10s = 2t lao áp sát + 27 liên trảm siêu tốc + chốt hạ bổ chéo kép @t20-22!

    // Passives & Buffs — Energy Absorption Scaling (0..100 pts / 0..10 stacks, 3 Tiers)
    public static final int ABSORPTION_MAX_POINTS = 100;
    public static final int ABSORPTION_TIER1_MIN = 30;             // 30-59%: +20% ATK, +1.0 HP/s, +4 Armor
    public static final int ABSORPTION_TIER2_MIN = 60;             // 60-89%: +45% ATK, +2.0 HP/s, +8 Armor, -15% dmg
    public static final int ABSORPTION_TIER3_MIN = 90;             // 90-100%: +80% ATK, +4.0 HP/s + kill heal, +12 Armor, -25% dmg, +50% KB res, +25% diamond waves
    private static final long ABSORPTION_DECAY_DELAY_TICKS = 400L; // 20.0s out of combat before slow decay
    private static final long ABSORPTION_DECAY_INTERVAL_TICKS = 20L; // -2 pts/sec after 20s out of combat
    private static final int ABSORPTION_DECAY_AMOUNT = 2;
    private static final int ABSORPTION_PER_MELEE_HIT = 5;
    private static final int ABSORPTION_PER_DIAMOND_WAVE_HIT = 6;
    private static final int ABSORPTION_PER_KILL = 15;
    private static final int ABSORPTION_PER_FLORA = 2;
    private static final int ABSORPTION_MAX_FLORA_PER_CAST = 18;

    // Dual-Wield `bt5` 5-Minute Wing Flight Synergy
    public static final long WING_FLIGHT_DURATION_TICKS = 6000L;   // 5 minutes = 300s = 6000 ticks
    private static final long WING_FLIGHT_TOGGLE_DEBOUNCE = 10L;

    private static final float NIGHT_SKY_BASE_PIERCE = 0.25F;      // 25% armor pierce
    private static final float VORPAL_STRIKE_PIERCE = 0.50F;       // 50% armor pierce
    private static final float STARBURST_PIERCE = 0.40F;           // 40% armor pierce
    private static final float ECLIPSE_PIERCE = 0.60F;             // 60% armor pierce (The Eclipse 27-Hit!)

    private static final int FROST_TRIGGER_STACKS = 4;
    private static final long FROST_DECAY_TICKS = 160L;            // 8.0s
    private static final long FROST_HARD_FREEZE_TICKS = 30L;       // 1.5s
    private static final double FROST_BURST_RADIUS = 2.5;
    private static final long EXPANSION_ROOT_TICKS = 30L;          // 1.5s trói chân
    private static final long BLOOM_FREEZE_TICKS = 50L;            // 2.5s đóng băng cứng
    private static final int BLOOM_SHATTER_DELAY_TICKS = 30;       // 1.5s nổ vỡ hoa hồng băng!

    private static final long INCARNATION_DURATION_TICKS = 160L;   // 8.0s
    private static final float INCARNATION_CDR_MULT = 0.80F;       // -20% CD
    private static final double INCARNATION_WAVE_RANGE = 4.5;

    // Starburst Stream (18 ticks): Pha 1 (0-2t lao) + Pha 2 (2-15t tung 1-2 hit/tick) + Pha 3 (15-18t chốt hạ X Hit 16)!
    private static final int[] STARBURST_HIT_TICKS = {
            2, 3, 4, 5, 5, 6, 7, 8, 9, 9, 10, 11, 12, 13, 14, 16
    };
    // The Eclipse (22 ticks): Pha 1 (0-2t lao) + 26 liên trảm siêu tốc (ticks 2..19, 1-2 hit/tick) + Hit 27 Bổ Chéo Kép ở tick 20 (20-22t)!
    private static final int[] ECLIPSE_HIT_TICKS = {
            2, 2, 3, 4, 4, 5, 6, 7, 7, 8, 9, 9, 10, 11,
            12, 12, 13, 14, 14, 15, 16, 17, 17, 18, 19, 19, 20
    };
    // Double Circular (8 ticks): Hit 1 tại tick 2, Hit 2 tại tick 5 (lao 6.0b trong 6 ticks đầu easeOutQuart)!
    private static final int[] DOUBLE_CIRCULAR_HIT_TICKS = { 2, 5 };

    // Attribute modifiers
    private static final ResourceLocation DUAL_BLADES_AS_ID = AbyssalRpgMod.id("kirito_dual_blades_attack_speed");
    private static final ResourceLocation INCARNATION_MS_ID = AbyssalRpgMod.id("kirito_incarnation_move_speed");
    private static final ResourceLocation ABSORB_ATK_ID = AbyssalRpgMod.id("night_sky_absorption_attack_damage");
    private static final ResourceLocation ABSORB_ARMOR_ID = AbyssalRpgMod.id("night_sky_absorption_armor");
    private static final ResourceLocation ABSORB_KB_RES_ID = AbyssalRpgMod.id("night_sky_absorption_knockback_resistance");

    private static final AttributeModifier DUAL_BLADES_AS_MOD = new AttributeModifier(
            DUAL_BLADES_AS_ID, 0.25, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private static final AttributeModifier INCARNATION_MS_MOD = new AttributeModifier(
            INCARNATION_MS_ID, 0.20, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    private static final AttributeModifier ABSORB_ATK_T1 = new AttributeModifier(
            ABSORB_ATK_ID, 0.20, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private static final AttributeModifier ABSORB_ATK_T2 = new AttributeModifier(
            ABSORB_ATK_ID, 0.45, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private static final AttributeModifier ABSORB_ATK_T3 = new AttributeModifier(
            ABSORB_ATK_ID, 0.80, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    private static final AttributeModifier ABSORB_ARMOR_T1 = new AttributeModifier(
            ABSORB_ARMOR_ID, 4.0, AttributeModifier.Operation.ADD_VALUE);
    private static final AttributeModifier ABSORB_ARMOR_T2 = new AttributeModifier(
            ABSORB_ARMOR_ID, 8.0, AttributeModifier.Operation.ADD_VALUE);
    private static final AttributeModifier ABSORB_ARMOR_T3 = new AttributeModifier(
            ABSORB_ARMOR_ID, 12.0, AttributeModifier.Operation.ADD_VALUE);

    private static final AttributeModifier ABSORB_KB_RES_T3 = new AttributeModifier(
            ABSORB_KB_RES_ID, 0.50, AttributeModifier.Operation.ADD_VALUE);

    private static final Map<UUID, ActiveSkill> ACTIVE = new HashMap<>();
    private static final Map<UUID, PlayerBuffState> PLAYER_BUFFS = new HashMap<>();
    private static final Map<UUID, FrostTracker> FROST_STACKS = new HashMap<>();
    private static final Map<UUID, IncapacitateEntry> INCAPACITATED = new HashMap<>();
    private static final List<PendingBloomShatter> PENDING_SHATTERS = new ArrayList<>();

    private static final ThreadLocal<Float> ACTIVE_PIERCE = new ThreadLocal<>();

    private KiritoDualBladesHandler() {}

    private static final class PlayerBuffState {
        int absorptionPoints = 0;               // 0..100 Absorption Points (0..10 Stacks)
        long lastAbsorptionCombatTick = -1000L; // Refreshed on combat/absorption; decays after 20s (400t)
        long lastAbsorptionDecayTick = -1000L;
        int lastSyncedAbsorption = -1;
        int lastSyncedTier = -1;
        int lastSyncedFlightFlag = -1;
        float regenAccumulator = 0.0F;

        // Dual-Wield `bt5` 5-Minute Wing Flight Synergy
        long wingFlightUntilTick = -1L;
        long lastFlightToggleTick = -100L;
        int flightLockedTier = 0;               // Locked Tier 2/3 carried over when activating flight at >= 60%
        boolean grantedFlightAbility = false;

        long incarnationUntilTick = -1L;
        int dualComboNextStep = 0;
        long lastDualSwingTick = -100L;
        long nextAllowedAttackTick = -100L;
        long globalCastLockUntilTick = -100L;
        long parryCooldownUntilTick = -100L;
        long bannerHoldUntilTick = -100L;
        // Lưu hồi chiêu trên Server PlayerBuffState thay vì sửa ItemStack CUSTOM_DATA
        // -> Tránh 100% vanilla popup tên kiếm màu tím đè lên chữ [RMB] trên Action Bar!
        long nightSkyArt1CdUntil = 0L;
        long nightSkyArt2CdUntil = 0L;
        long blueRoseArt1CdUntil = 0L;
        long blueRoseArt2CdUntil = 0L;
        String lastHudSignature = "";
        long lastHudSentTick = -100L;
        boolean showingKiritoHud = false;
    }

    private static long getSkillCooldownUntil(ServerPlayer sp, boolean isNightSky, boolean isArt2) {
        PlayerBuffState st = PLAYER_BUFFS.get(sp.getUUID());
        if (st == null) return 0L;
        if (isNightSky) return isArt2 ? st.nightSkyArt2CdUntil : st.nightSkyArt1CdUntil;
        return isArt2 ? st.blueRoseArt2CdUntil : st.blueRoseArt1CdUntil;
    }

    private static void setSkillCooldownUntil(ServerPlayer sp, boolean isNightSky, boolean isArt2, long untilTick) {
        PlayerBuffState st = PLAYER_BUFFS.computeIfAbsent(sp.getUUID(), id -> new PlayerBuffState());
        if (isNightSky) {
            if (isArt2) st.nightSkyArt2CdUntil = untilTick;
            else st.nightSkyArt1CdUntil = untilTick;
        } else {
            if (isArt2) st.blueRoseArt2CdUntil = untilTick;
            else st.blueRoseArt1CdUntil = untilTick;
        }
    }

    private static final class FrostTracker {
        int stacks = 0;
        long expireTick = 0L;
    }

    private static final class IncapacitateEntry {
        final WeakReference<LivingEntity> ref;
        long untilTick;
        boolean iceFreeze;

        IncapacitateEntry(LivingEntity entity, long untilTick, boolean iceFreeze) {
            this.ref = new WeakReference<>(entity);
            this.untilTick = untilTick;
            this.iceFreeze = iceFreeze;
        }
    }

    private static final class PendingBloomShatter {
        final UUID playerId;
        final ServerLevel level;
        final Vec3 center;
        final float damage;
        final double radius;
        final byte style;
        int ticksRemaining;

        PendingBloomShatter(UUID playerId, ServerLevel level, Vec3 center, float damage,
                            double radius, byte style, int ticksRemaining) {
            this.playerId = playerId;
            this.level = level;
            this.center = center;
            this.damage = damage;
            this.radius = radius;
            this.style = style;
            this.ticksRemaining = ticksRemaining;
        }
    }

    private static final class ActiveSkill {
        final UUID playerId;
        final byte skillType;
        final int totalTicks;
        final int[] hitTicks;
        final byte rightStyle;
        final byte leftStyle;
        final Vec3 dashStart;
        final Vec3 dashEnd;
        final int dashTicks;
        @Nullable
        UUID lockedTargetId;
        int elapsedTicks = 0;
        int nextHitIdx = 0;
        boolean landedAnyHit = false;

        ActiveSkill(UUID playerId, byte skillType, int totalTicks, int[] hitTicks,
                    byte rightStyle, byte leftStyle, @Nullable UUID lockedTargetId,
                    Vec3 dashStart, Vec3 dashEnd, int dashTicks) {
            this.playerId = playerId;
            this.skillType = skillType;
            this.totalTicks = totalTicks;
            this.hitTicks = hitTicks;
            this.rightStyle = rightStyle;
            this.leftStyle = leftStyle;
            this.lockedTargetId = lockedTargetId;
            this.dashStart = dashStart;
            this.dashEnd = dashEnd;
            this.dashTicks = dashTicks;
        }
    }

    /** Trả về `true` khi người chơi cầm ĐỒNG THỜI cả **Night Sky Sword** và **Blue Rose Sword** trên 2 tay! */
    public static boolean isKiritoTwinBlades(@Nullable Player player) {
        if (player == null) {
            return false;
        }
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        return (main.is(ModItems.NIGHT_SKY_BLADE) && off.is(ModItems.BLUE_ROSE_SWORD))
                || (main.is(ModItems.BLUE_ROSE_SWORD) && off.is(ModItems.NIGHT_SKY_BLADE));
    }

    public static byte resolveBladeStyle(ItemStack stack) {
        if (stack.is(ModItems.NIGHT_SKY_BLADE)) {
            return KiritoSkillVfxPayload.STYLE_NIGHT_SKY;
        }
        if (stack.is(ModItems.BLUE_ROSE_SWORD)) {
            return KiritoSkillVfxPayload.STYLE_BLUE_ROSE;
        }
        return KiritoSkillVfxPayload.STYLE_GOLD_STEEL;
    }

    public static boolean isSkillActive(@Nullable LivingEntity entity) {
        return entity != null && ACTIVE.containsKey(entity.getUUID());
    }

    public static void onPlayerDisconnect(ServerPlayer player) {
        UUID id = player.getUUID();
        ACTIVE.remove(id);
        PlayerBuffState st = PLAYER_BUFFS.remove(id);
        if (st != null && st.grantedFlightAbility) {
            revokeWingFlightAbility(player);
        }
        removeTransientModifier(player, Attributes.ATTACK_SPEED, DUAL_BLADES_AS_ID);
        removeTransientModifier(player, Attributes.MOVEMENT_SPEED, INCARNATION_MS_ID);
        removeTransientModifier(player, Attributes.ATTACK_DAMAGE, ABSORB_ATK_ID);
        removeTransientModifier(player, Attributes.ARMOR, ABSORB_ARMOR_ID);
        removeTransientModifier(player, Attributes.KNOCKBACK_RESISTANCE, ABSORB_KB_RES_ID);
    }

    public static void onPlayerRespawn(ServerPlayer player) {
        PlayerBuffState st = PLAYER_BUFFS.get(player.getUUID());
        if (st != null) {
            st.wingFlightUntilTick = -1L;
            st.flightLockedTier = 0;
            st.grantedFlightAbility = false;
            st.lastSyncedAbsorption = -1;
            st.lastSyncedTier = -1;
            st.lastSyncedFlightFlag = -1;
        }
        removeTransientModifier(player, Attributes.ATTACK_DAMAGE, ABSORB_ATK_ID);
        removeTransientModifier(player, Attributes.ARMOR, ABSORB_ARMOR_ID);
        removeTransientModifier(player, Attributes.KNOCKBACK_RESISTANCE, ABSORB_KB_RES_ID);
    }

    // =========================================================================
    // 1. GLOBAL CAST LOCK, ATTACK PACING & PARRY ANTI-SPAM
    // =========================================================================

    public static boolean isCastLocked(@Nullable Player player, long now) {
        if (player == null) {
            return false;
        }
        if (ACTIVE.containsKey(player.getUUID())) {
            return true;
        }
        PlayerBuffState st = PLAYER_BUFFS.get(player.getUUID());
        return st != null && now < st.globalCastLockUntilTick;
    }

    /** Kiểm tra chặn spam đòn đánh thường phía Server (gọi từ `PlayerMixin.attack` & `handleAirSlash`). */
    public static boolean isServerAttackBlocked(@Nullable Player player) {
        if (!(player instanceof ServerPlayer sp) || !(sp.level() instanceof ServerLevel sl)) {
            return false;
        }
        ItemStack main = sp.getMainHandItem();
        if (!main.is(ModItems.NIGHT_SKY_BLADE) && !main.is(ModItems.BLUE_ROSE_SWORD)) {
            return false;
        }
        long now = sl.getGameTime();
        if (isCastLocked(sp, now)) {
            return true;
        }
        PlayerBuffState st = PLAYER_BUFFS.get(sp.getUUID());
        return st != null && now < st.nextAllowedAttackTick;
    }

    /** Ghi nhận nhịp giãn cách đánh thường / nghỉ hồi thế sau đòn kết liễu (`Hit 10` = `18t`, `Hit 5` = `20t`). */
    public static void recordAttackPacing(ServerPlayer sp, long now, boolean isDual, boolean isFinisher) {
        PlayerBuffState st = PLAYER_BUFFS.computeIfAbsent(sp.getUUID(), id -> new PlayerBuffState());
        long delay = isDual
                ? (isFinisher ? DUAL_FINISHER_RECOVERY_TICKS : DUAL_ATTACK_PACING_TICKS)
                : (isFinisher ? SOLO_FINISHER_RECOVERY_TICKS : SOLO_ATTACK_PACING_TICKS);
        st.nextAllowedAttackTick = Math.max(st.nextAllowedAttackTick, now + delay);
    }

    public static boolean isParryOffCooldown(ServerPlayer sp, long now) {
        PlayerBuffState st = PLAYER_BUFFS.get(sp.getUUID());
        return st == null || now >= st.parryCooldownUntilTick;
    }

    public static void triggerParryCooldown(ServerPlayer sp, long now) {
        PlayerBuffState st = PLAYER_BUFFS.computeIfAbsent(sp.getUUID(), id -> new PlayerBuffState());
        st.parryCooldownUntilTick = Math.max(st.parryCooldownUntilTick, now + PARRY_COOLDOWN_TICKS);
    }

    /**
     * Emits high-impact **Perfect Parry** juice directly at the crossed blade intersection (`clashPos`):
     * - Bright gold-cyan sigil flash (`SKILL_PARRY_FLASH`)
     * - Metallic clash sparks (`ELECTRIC_SPARK` + `CRIT` + `GLOW`)
     * - Layered bell + steel sword-ring SFX (`KATANA_PARRY` + `BELL_BLOCK` + `ANVIL_PLACE` + `AMETHYST_BLOCK_CHIME`)
     * - Brief `0.2s` (`4-tick`) hit-stop impact frame (`SKILL_HITSTOP`)!
     */
    public static void emitPerfectParryImpactEffects(ServerPlayer player, ServerLevel level,
                                                     Vec3 clashPos, boolean twinBlades, boolean nightSkyMain) {
        // Metallic clash sparks + radiant gold-cyan motes at the blade crossing point
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, clashPos.x, clashPos.y, clashPos.z,
                22, 0.26, 0.24, 0.26, 0.24);
        level.sendParticles(ParticleTypes.CRIT, clashPos.x, clashPos.y, clashPos.z,
                14, 0.22, 0.22, 0.22, 0.28);
        level.sendParticles(ParticleTypes.GLOW, clashPos.x, clashPos.y, clashPos.z,
                8, 0.18, 0.18, 0.18, 0.06);

        // Layered sword-ring + resonant bell chime SFX
        level.playSound(null, clashPos.x, clashPos.y, clashPos.z,
                ModSounds.KATANA_PARRY, SoundSource.PLAYERS, 1.22F, nightSkyMain ? 1.22F : 1.34F);
        level.playSound(null, clashPos.x, clashPos.y, clashPos.z,
                SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1.15F, 1.65F);
        level.playSound(null, clashPos.x, clashPos.y, clashPos.z,
                SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.55F, 1.88F);
        level.playSound(null, clashPos.x, clashPos.y, clashPos.z,
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.90F, 1.78F);

        // Trigger gold-cyan sigil flash & 8-ray clash burst at the crossed blades
        ModNetworking.sendKiritoSkillVfxNearby(level, clashPos, new KiritoSkillVfxPayload(
                player.getId(), KiritoSkillVfxPayload.SKILL_PARRY_FLASH, (byte) (twinBlades ? 1 : 0),
                clashPos.x, clashPos.y, clashPos.z, player.getYRot(), player.getXRot(),
                nightSkyMain ? KiritoSkillVfxPayload.STYLE_NIGHT_SKY : KiritoSkillVfxPayload.STYLE_BLUE_ROSE,
                twinBlades ? KiritoSkillVfxPayload.STYLE_BLUE_ROSE : KiritoSkillVfxPayload.STYLE_NIGHT_SKY));

        // 0.20s (4-tick) hit-stop impact frame on player's parry/deflect animation
        ModNetworking.sendKiritoSkillVfxNearby(level, clashPos, new KiritoSkillVfxPayload(
                player.getId(), KiritoSkillVfxPayload.SKILL_HITSTOP, (byte) PERFECT_PARRY_HITSTOP_TICKS,
                clashPos.x, clashPos.y, clashPos.z, 0.0F, 0.0F, (byte) 0, (byte) 0));
    }

    /** Perfect Parry thành công: giảm ngay `1.5s` (`30 ticks`) hồi chiêu cho cả `[RMB]` và `[R]`! */
    public static void reduceSkillCooldownsOnParry(ServerPlayer sp, long now, long reduceTicks) {
        PlayerBuffState st = PLAYER_BUFFS.computeIfAbsent(sp.getUUID(), id -> new PlayerBuffState());
        if (st.nightSkyArt1CdUntil > now) st.nightSkyArt1CdUntil = Math.max(now, st.nightSkyArt1CdUntil - reduceTicks);
        if (st.nightSkyArt2CdUntil > now) st.nightSkyArt2CdUntil = Math.max(now, st.nightSkyArt2CdUntil - reduceTicks);
        if (st.blueRoseArt1CdUntil > now) st.blueRoseArt1CdUntil = Math.max(now, st.blueRoseArt1CdUntil - reduceTicks);
        if (st.blueRoseArt2CdUntil > now) st.blueRoseArt2CdUntil = Math.max(now, st.blueRoseArt2CdUntil - reduceTicks);
        st.lastHudSignature = "";
        st.bannerHoldUntilTick = Math.max(st.bannerHoldUntilTick, now + 14L);
        sp.displayClientMessage(Component.empty()
                .append(Component.literal("✦ ").withStyle(ChatFormatting.GOLD))
                .append(Component.literal("PERFECT PARRY · BĂNG PHẢN KÍCH 1.35x").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
                .append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal("-1.5s CD").withStyle(ChatFormatting.GREEN)), true);
    }

    /**
     * Phản đòn **Riposte Slash (`1.2x` sát thương)** cho chế độ cầm lẻ 1 kiếm sau khi `Perfect Parry` thành công!
     */
    public static void executeSoloParryRiposte(ServerPlayer sp, ServerLevel sl, @Nullable LivingEntity attacker,
                                               long now, boolean isNightSky) {
        PlayerBuffState st = PLAYER_BUFFS.computeIfAbsent(sp.getUUID(), id -> new PlayerBuffState());
        st.bannerHoldUntilTick = Math.max(st.bannerHoldUntilTick, now + 14L);
        sp.displayClientMessage(Component.empty()
                .append(Component.literal("✦ ").withStyle(isNightSky ? ChatFormatting.GOLD : ChatFormatting.AQUA))
                .append(Component.literal("PERFECT PARRY · RIPOSTE SLASH 1.2x")
                        .withStyle(isNightSky ? ChatFormatting.YELLOW : ChatFormatting.AQUA, ChatFormatting.BOLD)), true);

        byte style = isNightSky ? KiritoSkillVfxPayload.STYLE_NIGHT_SKY : KiritoSkillVfxPayload.STYLE_BLUE_ROSE;
        ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_SOLO_SLASH, (byte) 2,
                sp.getX(), sp.getY() + sp.getBbHeight() * 0.56, sp.getZ(),
                sp.getYRot(), sp.getXRot(), style, style));
        sl.playSound(null, sp.getX(), sp.getY() + 1.1, sp.getZ(),
                SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 0.95F, isNightSky ? 1.22F : 1.35F);

        if (attacker != null && attacker.isAlive() && attacker.distanceToSqr(sp) <= 25.0) {
            double baseDmg = sp.getAttributeValue(Attributes.ATTACK_DAMAGE);
            if (isNightSky) {
                float dmg = (float) (baseDmg * 1.20F * getMemoryDamageMultiplier(sp, now));
                dealPiercingHit(sp, attacker, dmg, NIGHT_SKY_BASE_PIERCE, 0);
                onNightSkyHit(sp, now);
            } else {
                float dmg = (float) (baseDmg * 1.20F);
                attacker.invulnerableTime = 0;
                attacker.hurt(sp.damageSources().playerAttack(sp), dmg);
                onBlueRoseHit(sp, sl, attacker, now);
            }
        }
    }

    /**
     * Phản đòn **Asymmetric Deflect** cho Song Kiếm:
     * - *Night Sky Sword* gạt văng đòn đánh (lóe tia lửa vàng-đen).
     * - *Blue Rose Sword* đâm xoáy phản kích (**`1.35x` sát thương băng** + tích Băng Giá + giảm **`1.5s` cooldown** `[RMB]`/`[R]`)!
     */
    public static void executeDualParryCounterThrust(ServerPlayer sp, ServerLevel sl,
                                                     @Nullable LivingEntity attacker, long now) {
        reduceSkillCooldownsOnParry(sp, now, PARRY_CDR_REDUCE_TICKS);
        ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_DUAL_COMBO, (byte) 5,
                sp.getX(), sp.getY() + sp.getBbHeight() * 0.56, sp.getZ(),
                sp.getYRot(), sp.getXRot(),
                KiritoSkillVfxPayload.STYLE_NIGHT_SKY, KiritoSkillVfxPayload.STYLE_BLUE_ROSE));
        sl.playSound(null, sp.getX(), sp.getY() + 1.1, sp.getZ(),
                SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.90F, 1.48F);

        if (attacker != null && attacker.isAlive() && attacker.distanceToSqr(sp) <= 25.0) {
            float dmg = (float) (sp.getAttributeValue(Attributes.ATTACK_DAMAGE) * 1.35F);
            attacker.invulnerableTime = 0;
            attacker.hurt(sp.damageSources().freeze(), dmg);
            onBlueRoseHit(sp, sl, attacker, now);
            onNightSkyHit(sp, now);
        }
    }

    private static void applyGlobalCastLock(ServerPlayer sp, ServerLevel sl, long now, int durationTicks) {
        PlayerBuffState st = PLAYER_BUFFS.computeIfAbsent(sp.getUUID(), id -> new PlayerBuffState());
        long lockUntil = now + durationTicks;
        st.globalCastLockUntilTick = Math.max(st.globalCastLockUntilTick, lockUntil);
        st.nextAllowedAttackTick = Math.max(st.nextAllowedAttackTick, lockUntil);
        st.bannerHoldUntilTick = Math.max(st.bannerHoldUntilTick, now + 18L);
        sp.stopUsingItem();
        ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_CAST_LOCK, (byte) Math.min(120, durationTicks),
                sp.getX(), sp.getY(), sp.getZ(), 0.0F, 0.0F, (byte) 0, (byte) 0));
    }

    // =========================================================================
    // 2. ARMOR PIERCE & INCAPACITATION HOOKS (LivingEntityMixin & Bosses)
    // =========================================================================

    public static void setPrimaryHitPierce(float pierce) {
        ACTIVE_PIERCE.set(pierce);
    }

    public static void clearPrimaryHitPierce() {
        ACTIVE_PIERCE.remove();
    }

    public static float getActiveArmorPierceFraction(@Nullable LivingEntity victim, @Nullable DamageSource source) {
        Float explicit = ACTIVE_PIERCE.get();
        if (explicit != null) {
            return explicit;
        }
        if (source == null || !(source.getEntity() instanceof Player player)) {
            return 0.0F;
        }
        ItemStack main = player.getMainHandItem();
        if (main.is(ModItems.NIGHT_SKY_BLADE)) {
            return NIGHT_SKY_BASE_PIERCE;
        }
        return 0.0F;
    }

    /** Chặn mob/boss gây sát thương khi đang bị đóng băng cứng / trói chân / khựng Parry! */
    public static boolean isAttackerIncapacitated(@Nullable DamageSource source) {
        if (source == null) {
            return false;
        }
        Entity attacker = source.getEntity();
        if (!(attacker instanceof LivingEntity living) || attacker instanceof Player) {
            return false;
        }
        IncapacitateEntry entry = INCAPACITATED.get(living.getUUID());
        if (entry == null) {
            return false;
        }
        long now = living.level().getGameTime();
        if (now <= entry.untilTick) {
            return true;
        }
        INCAPACITATED.remove(living.getUUID());
        return false;
    }

    /** Đóng băng cứng (`iceFreeze = true`) hoặc trói rễ/khựng Parry (`iceFreeze = false`): khóa di chuyển & tấn công! */
    public static void applyIncapacitate(LivingEntity target, long now, long durationTicks, boolean iceFreeze) {
        if (target == null || !target.isAlive()) {
            return;
        }
        long until = now + durationTicks;
        IncapacitateEntry existing = INCAPACITATED.get(target.getUUID());
        if (existing != null) {
            existing.untilTick = Math.max(existing.untilTick, until);
            existing.iceFreeze = existing.iceFreeze || iceFreeze;
        } else {
            INCAPACITATED.put(target.getUUID(), new IncapacitateEntry(target, until, iceFreeze));
        }
        target.setDeltaMovement(0.0, Math.min(target.getDeltaMovement().y, 0.0), 0.0);
        target.hurtMarked = true;
        if (target instanceof Mob mob) {
            mob.getNavigation().stop();
        }
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, (int) durationTicks, 6, false, false, true));
        if (iceFreeze) {
            target.setTicksFrozen(Math.max(target.getTicksFrozen(), 140));
        }
    }

    /** Miễn sát thương hoàn toàn trong suốt thi triển **Starburst Stream**, **The Eclipse** & pha lướt **Double Circular**! */
    public static boolean tryMitigateSkillDamage(LivingEntity victim, DamageSource source, float amount) {
        if (amount <= 0.0F || source == null || !(victim instanceof ServerPlayer sp)) {
            return false;
        }
        ActiveSkill sk = ACTIVE.get(sp.getUUID());
        if (sk == null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        if (sk.skillType == KiritoSkillVfxPayload.SKILL_STARBURST_STREAM
                || sk.skillType == KiritoSkillVfxPayload.SKILL_THE_ECLIPSE) {
            return true;
        }
        return sk.skillType == KiritoSkillVfxPayload.SKILL_DOUBLE_CIRCULAR && sk.elapsedTicks <= 6;
    }

    // =========================================================================
    // 3. ENERGY ABSORPTION SCALING (0-100 / 3 TIERS), DIAMOND WAVES & WING FLIGHT
    // =========================================================================

    public static boolean isHoldingNightSkyAnywhere(@Nullable Player player) {
        if (player == null) {
            return false;
        }
        return player.getMainHandItem().is(ModItems.NIGHT_SKY_BLADE)
                || player.getOffhandItem().is(ModItems.NIGHT_SKY_BLADE);
    }

    public static int computeAbsorptionTier(int points) {
        if (points >= ABSORPTION_TIER3_MIN) return 3;
        if (points >= ABSORPTION_TIER2_MIN) return 2;
        if (points >= ABSORPTION_TIER1_MIN) return 1;
        return 0;
    }

    public static boolean isWingFlightActive(ServerPlayer sp, long now) {
        PlayerBuffState st = PLAYER_BUFFS.get(sp.getUUID());
        return st != null && now <= st.wingFlightUntilTick;
    }

    /**
     * Trả về cấp Hấp Thụ hiệu lực (`0..3`):
     * - Khi cầm `night_sky_blade`: lấy theo % Hấp Thụ hiện tại (`30/60/90%`).
     * - Khi đang kích hoạt **Bay Cánh Song Kiếm 5 phút (`bt5`)**: giữ nguyên tối thiểu cấp đã khóa (`flightLockedTier` >= 2)
     *   trong suốt toàn bộ thời gian bay!
     */
    public static int getEffectiveAbsorptionTier(ServerPlayer sp, long now) {
        PlayerBuffState st = PLAYER_BUFFS.get(sp.getUUID());
        if (st == null) {
            return 0;
        }
        boolean flying = now <= st.wingFlightUntilTick;
        boolean holdingNightSky = isHoldingNightSkyAnywhere(sp);
        if (!holdingNightSky && !flying) {
            return 0;
        }
        int baseTier = holdingNightSky ? computeAbsorptionTier(st.absorptionPoints) : 0;
        if (flying && st.flightLockedTier > 0) {
            if (baseTier > st.flightLockedTier) {
                st.flightLockedTier = baseTier;
            }
            return Math.max(baseTier, st.flightLockedTier);
        }
        return baseTier;
    }

    /**
     * Sát thương đòn đánh & kỹ năng đã được cộng trực tiếp qua `AttributeModifier` trên `Attributes.ATTACK_DAMAGE`
     * (`+20% / +45% / +80%` theo Tier 1 / 2 / 3), nên trả về `1.0F` để tránh cộng dồn sai tỷ lệ!
     */
    public static float getMemoryDamageMultiplier(ServerPlayer sp, long now) {
        return 1.0F;
    }

    /** Giảm sát thương nhận vào theo cấp Hấp Thụ: Tier 2 = -15%, Tier 3 = -25% (gọi từ `LivingEntityMixin`). */
    public static float applyAbsorptionDamageReduction(LivingEntity victim, @Nullable DamageSource source, float damage) {
        if (damage <= 0.0F || !(victim instanceof ServerPlayer sp) || !(sp.level() instanceof ServerLevel sl)) {
            return damage;
        }
        if (source != null && source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return damage;
        }
        int tier = getEffectiveAbsorptionTier(sp, sl.getGameTime());
        if (tier >= 3) {
            return damage * 0.75F; // +25% incoming damage reduction
        }
        if (tier == 2) {
            return damage * 0.85F; // +15% incoming damage reduction
        }
        return damage;
    }

    public static void addAbsorptionPoints(ServerPlayer sp, long now, int delta) {
        if (delta <= 0 || !isHoldingNightSkyAnywhere(sp)) {
            return;
        }
        PlayerBuffState st = PLAYER_BUFFS.computeIfAbsent(sp.getUUID(), id -> new PlayerBuffState());
        int prevTier = getEffectiveAbsorptionTier(sp, now);
        st.absorptionPoints = Mth.clamp(st.absorptionPoints + delta, 0, ABSORPTION_MAX_POINTS);
        st.lastAbsorptionCombatTick = now;
        st.lastAbsorptionDecayTick = now;
        if (now <= st.wingFlightUntilTick) {
            int curTier = computeAbsorptionTier(st.absorptionPoints);
            if (curTier >= 2 && curTier > st.flightLockedTier) {
                st.flightLockedTier = curTier;
            }
        }
        syncPlayerAttributes(sp, now);
        int nextTier = getEffectiveAbsorptionTier(sp, now);
        if (nextTier > prevTier && sp.level() instanceof ServerLevel sl) {
            sl.playSound(null, sp.getX(), sp.getY() + 1.1, sp.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85F, 1.25F + nextTier * 0.22F);
        }
        syncAbsorptionToClients(sp, now, false);
    }

    public static void onNightSkyHit(ServerPlayer sp, long now) {
        addAbsorptionPoints(sp, now, ABSORPTION_PER_MELEE_HIT);
    }

    /** Hấp thụ năng lượng khi kết liễu mục tiêu (+15% Absorption + hồi máu bùng nổ ở Tầng Tối Đa Tier 3!). */
    public static void onEntityKilled(LivingEntity killed, DamageSource source) {
        if (killed == null || source == null || !(source.getEntity() instanceof ServerPlayer sp)) {
            return;
        }
        if (!(sp.level() instanceof ServerLevel sl) || !sp.isAlive() || killed == sp) {
            return;
        }
        if (!isHoldingNightSkyAnywhere(sp) && !isWingFlightActive(sp, sl.getGameTime())) {
            return;
        }
        long now = sl.getGameTime();
        addAbsorptionPoints(sp, now, ABSORPTION_PER_KILL);
        int tier = getEffectiveAbsorptionTier(sp, now);
        if (tier >= 3) {
            float burstHeal = 4.0F + sp.getMaxHealth() * 0.10F;
            sp.heal(burstHeal);
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.85F, 1.45F);
            ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                    sp.getId(), KiritoSkillVfxPayload.SKILL_DRAIN_STREAM, (byte) 18,
                    killed.getX(), killed.getY() + killed.getBbHeight() * 0.5, killed.getZ(),
                    sp.getYRot(), killed.getBbHeight(),
                    KiritoSkillVfxPayload.STYLE_NIGHT_SKY, KiritoSkillVfxPayload.STYLE_GOLD_STEEL));
        }
    }

    /**
     * Hút năng lượng tự nhiên từ cây cỏ/hoa lá xung quanh (`R = 6` block) khi kích hoạt kỹ năng của Night-Sky Blade:
     * +2 điểm/khối thực vật (tối đa +18 điểm/lần cast) kèm tia năng lượng hội tụ về thanh kiếm!
     */
    public static void absorbNearbyFloraEnergy(ServerPlayer sp, ServerLevel sl, long now) {
        if (!isHoldingNightSkyAnywhere(sp)) {
            return;
        }
        BlockPos origin = sp.blockPosition();
        int gained = 0;
        int streamsSent = 0;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        outer:
        for (int dy = -2; dy <= 4; dy++) {
            for (int dx = -6; dx <= 6; dx += 2) {
                for (int dz = -6; dz <= 6; dz += 2) {
                    if (dx * dx + dz * dz > 36) {
                        continue;
                    }
                    cursor.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    BlockState bs = sl.getBlockState(cursor);
                    if (isEnergyFlora(bs)) {
                        gained += ABSORPTION_PER_FLORA;
                        if (streamsSent < 4) {
                            streamsSent++;
                            ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                                    sp.getId(), KiritoSkillVfxPayload.SKILL_DRAIN_STREAM, (byte) 20,
                                    cursor.getX() + 0.5, cursor.getY() + 0.5, cursor.getZ() + 0.5,
                                    sp.getYRot(), 0.9F,
                                    KiritoSkillVfxPayload.STYLE_NIGHT_SKY, KiritoSkillVfxPayload.STYLE_GOLD_STEEL));
                        }
                        if (gained >= ABSORPTION_MAX_FLORA_PER_CAST) {
                            break outer;
                        }
                    }
                }
            }
        }
        if (gained > 0) {
            addAbsorptionPoints(sp, now, gained);
        }
    }

    private static boolean isEnergyFlora(BlockState bs) {
        if (bs.isAir()) {
            return false;
        }
        return bs.is(BlockTags.LEAVES)
                || bs.is(BlockTags.FLOWERS)
                || bs.is(BlockTags.CROPS)
                || bs.is(BlockTags.SAPLINGS)
                || bs.is(Blocks.SHORT_GRASS)
                || bs.is(Blocks.TALL_GRASS)
                || bs.is(Blocks.FERN)
                || bs.is(Blocks.LARGE_FERN)
                || bs.is(Blocks.VINE)
                || bs.is(Blocks.MOSS_BLOCK)
                || bs.is(Blocks.MOSS_CARPET)
                || bs.is(Blocks.AZALEA)
                || bs.is(Blocks.FLOWERING_AZALEA);
    }

    /**
     * Phóng **4 Sóng Chém Kim Cương Bao Quanh (`4 Surrounding Diamond Slash Waves`)** từ `night_sky_blade`:
     * - Quét 4 hướng bao quanh người chơi (`0° / 90° / 180° / 270°` xoay theo `player.getYRot()`).
     * - Mỗi kẻ địch trúng sóng hồi `+6` điểm Hấp Thụ (`ABSORPTION_PER_DIAMOND_WAVE_HIT`).
     * - Ở **Tier 3 (`90–100%` Max Absorption)**: phóng to bán kính & VFX của cả 4 sóng thêm **`+25%`**!
     */
    public static void castFourDiamondSlashWaves(ServerPlayer sp, ServerLevel sl, long now, float damageMult) {
        if (!isHoldingNightSkyAnywhere(sp)) {
            return;
        }
        int tier = getEffectiveAbsorptionTier(sp, now);
        boolean enlarged = (tier >= 3);
        double scale = enlarged ? 1.25 : 1.00;
        double range = 5.2 * scale;
        double halfWidth = 1.45 * scale;
        float dmg = (float) (sp.getAttributeValue(Attributes.ATTACK_DAMAGE) * damageMult);

        Vec3 center = sp.position().add(0.0, 1.05, 0.0);
        AABB box = new AABB(center.x - range - 1.0, center.y - 1.8, center.z - range - 1.0,
                center.x + range + 1.0, center.y + 2.4, center.z + range + 1.0);
        List<LivingEntity> candidates = sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != sp && e.isAlive() && !e.isAlliedTo(sp));

        float baseYawRad = sp.getYRot() * Mth.DEG_TO_RAD;
        int totalHits = 0;
        for (int w = 0; w < 4; w++) {
            float ang = baseYawRad + (w * Mth.HALF_PI) + (Mth.HALF_PI * 0.5F);
            double dx = -Mth.sin(ang);
            double dz = Mth.cos(ang);
            for (LivingEntity target : candidates) {
                if (!target.isAlive()) {
                    continue;
                }
                double rx = target.getX() - center.x;
                double rz = target.getZ() - center.z;
                double proj = rx * dx + rz * dz;
                if (proj < 0.2 || proj > range + 0.5) {
                    continue;
                }
                double perp = Math.abs(rx * dz - rz * dx);
                if (perp <= halfWidth + target.getBbWidth() * 0.5) {
                    dealPiercingHit(sp, target, dmg, NIGHT_SKY_BASE_PIERCE, 0);
                    target.push(dx * 0.36, 0.14, dz * 0.36);
                    target.hurtMarked = true;
                    totalHits++;
                }
            }
        }
        if (totalHits > 0) {
            addAbsorptionPoints(sp, now, totalHits * ABSORPTION_PER_DIAMOND_WAVE_HIT);
        }

        boolean twin = isKiritoTwinBlades(sp);
        byte scalePct = (byte) (enlarged ? 125 : 100);
        ModNetworking.sendKiritoSkillVfxNearby(sl, center, new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_DIAMOND_WAVES, scalePct,
                center.x, center.y, center.z, sp.getYRot(), (float) tier,
                KiritoSkillVfxPayload.STYLE_NIGHT_SKY,
                twin ? KiritoSkillVfxPayload.STYLE_BLUE_ROSE : KiritoSkillVfxPayload.STYLE_NIGHT_SKY));

        // Bắn hạt sóng kim cương tím đậm & băng lam rõ nét dọc 4 hướng xung quanh nhân vật!
        DustParticleOptions violetDust = new DustParticleOptions(new Vector3f(0.56F, 0.18F, 0.96F), enlarged ? 1.15F : 0.95F);
        DustParticleOptions iceDust = new DustParticleOptions(new Vector3f(0.18F, 0.88F, 1.00F), enlarged ? 1.10F : 0.92F);
        for (int w = 0; w < 4; w++) {
            float ang = baseYawRad + (w * Mth.HALF_PI) + (Mth.HALF_PI * 0.5F);
            double dx = -Mth.sin(ang);
            double dz = Mth.cos(ang);
            double rx = dz;
            double rz = -dx;
            DustParticleOptions waveDust = (twin && (w & 1) == 1) ? iceDust : violetDust;
            for (int step = 1; step <= 4; step++) {
                double d = (1.1 + step * 1.05) * scale;
                double lateral = (step == 2 || step == 3) ? 0.65 * scale : 0.25 * scale;
                sl.sendParticles(waveDust, center.x + dx * d, center.y + 0.05, center.z + dz * d,
                        3, 0.12, 0.14, 0.12, 0.02);
                sl.sendParticles(waveDust, center.x + dx * d + rx * lateral, center.y + 0.05, center.z + dz * d + rz * lateral,
                        1, 0.06, 0.08, 0.06, 0.01);
                sl.sendParticles(waveDust, center.x + dx * d - rx * lateral, center.y + 0.05, center.z + dz * d - rz * lateral,
                        1, 0.06, 0.08, 0.06, 0.01);
            }
            sl.sendParticles(ParticleTypes.END_ROD, center.x + dx * (2.6 * scale), center.y + 0.10, center.z + dz * (2.6 * scale),
                    3, 0.28, 0.18, 0.28, 0.04);
        }
        sl.playSound(null, center.x, center.y, center.z,
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, enlarged ? 0.92F : 1.12F);
    }

    /**
     * Kỹ năng Song Kiếm **`bt5` (Mouse Button 5): Đôi Cánh Bay 5 Phút (`Dual-Wield 5-Minute Wing Flight`)**:
     * - Nếu kích hoạt khi **Hấp Thụ >= 60% (Tier 2 hoặc Tier 3)** -> giữ trọn toàn bộ chỉ số Công / Hồi Máu / Thủ
     *   suốt 5 phút bay và cường hóa hào quang đôi cánh nhị nguyên Ánh Sao Tím + Băng Lam!
     */
    public static boolean tryToggleDualWingFlight(ServerPlayer sp, ServerLevel sl) {
        long now = sl.getGameTime();
        PlayerBuffState st = PLAYER_BUFFS.computeIfAbsent(sp.getUUID(), id -> new PlayerBuffState());
        if (now - st.lastFlightToggleTick < WING_FLIGHT_TOGGLE_DEBOUNCE) {
            return false;
        }
        st.lastFlightToggleTick = now;

        // Nếu đang bay -> nhấn `bt5` lần nữa để hạ cánh / tắt chủ động
        if (now <= st.wingFlightUntilTick) {
            endDualWingFlight(sp, sl, st, now, true);
            return true;
        }

        if (!isKiritoTwinBlades(sp)) {
            st.bannerHoldUntilTick = Math.max(st.bannerHoldUntilTick, now + 24L);
            sp.displayClientMessage(Component.literal("✦ Cần Song Kiếm (Night-Sky + Blue Rose) để mở Đôi Cánh Bay!")
                    .withStyle(ChatFormatting.YELLOW), true);
            return false;
        }

        // Tombguard's Oath Equalizer Field disables modded flight inside Wezaemon's 34-block barrier!
        if (com.abyssalrpg.structure.WezaemonArenaManager.isPlayerEqualized(sp)) {
            st.bannerHoldUntilTick = Math.max(st.bannerHoldUntilTick, now + 24L);
            sp.displayClientMessage(Component.literal("⚖ Tombguard's Oath suppresses flight inside Wezaemon's barrier!")
                    .withStyle(ChatFormatting.AQUA), true);
            return false;
        }

        // Hút năng lượng tự nhiên xung quanh ngay lúc mở cánh!
        absorbNearbyFloraEnergy(sp, sl, now);

        int currentTier = computeAbsorptionTier(st.absorptionPoints);
        st.wingFlightUntilTick = now + WING_FLIGHT_DURATION_TICKS;
        st.flightLockedTier = (currentTier >= 2) ? currentTier : 0; // Carry-over Tier 2/3 khi >= 60%!
        st.bannerHoldUntilTick = Math.max(st.bannerHoldUntilTick, now + 30L);

        grantWingFlightAbility(sp, st);
        sp.setDeltaMovement(sp.getDeltaMovement().x, Math.max(sp.getDeltaMovement().y, 0.55), sp.getDeltaMovement().z);
        sp.hurtMarked = true;

        syncPlayerAttributes(sp, now);
        syncAbsorptionToClients(sp, now, true);
        broadcastWingFlightSync(sl, sp, WING_FLIGHT_DURATION_TICKS, st.flightLockedTier);

        sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.05F, 1.38F);
        sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.95F, 1.65F);

        if (st.flightLockedTier >= 2) {
            sp.displayClientMessage(Component.empty()
                    .append(Component.literal("✦ ").withStyle(ChatFormatting.GOLD))
                    .append(Component.literal("ĐÔI CÁNH SONG KIẾM (5 PHÚT) · CỘNG HƯỞNG HẤP THỤ TIER " + st.flightLockedTier)
                            .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD))
                    .append(Component.literal(" ✦").withStyle(ChatFormatting.AQUA)), true);
        } else {
            sp.displayClientMessage(Component.empty()
                    .append(Component.literal("✦ ").withStyle(ChatFormatting.AQUA))
                    .append(Component.literal("ĐÔI CÁNH SONG KIẾM — BAY 5 PHÚT")
                            .withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD))
                    .append(Component.literal(" ✦").withStyle(ChatFormatting.LIGHT_PURPLE)), true);
        }
        return true;
    }

    private static void grantWingFlightAbility(ServerPlayer sp, PlayerBuffState st) {
        if (!sp.isCreative() && !sp.isSpectator()) {
            sp.getAbilities().mayfly = true;
            sp.getAbilities().flying = true;
            sp.onUpdateAbilities();
            st.grantedFlightAbility = true;
        }
    }

    private static void revokeWingFlightAbility(ServerPlayer sp) {
        if (!sp.isCreative() && !sp.isSpectator()) {
            sp.getAbilities().mayfly = false;
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            sp.fallDistance = 0.0F;
        }
    }

    private static void endDualWingFlight(ServerPlayer sp, ServerLevel sl, PlayerBuffState st, long now, boolean manual) {
        st.wingFlightUntilTick = -1L;
        st.flightLockedTier = 0;
        if (st.grantedFlightAbility) {
            st.grantedFlightAbility = false;
            revokeWingFlightAbility(sp);
        }
        syncPlayerAttributes(sp, now);
        syncAbsorptionToClients(sp, now, true);
        broadcastWingFlightSync(sl, sp, 0L, 0);
        st.bannerHoldUntilTick = Math.max(st.bannerHoldUntilTick, now + 20L);
        sp.displayClientMessage(Component.literal(manual
                ? "✦ Đã thu Đôi Cánh Song Kiếm."
                : "✦ Hết thời gian Đôi Cánh Song Kiếm (5 phút).")
                .withStyle(ChatFormatting.GRAY), true);
    }

    private static void broadcastWingFlightSync(ServerLevel sl, ServerPlayer sp, long remainingTicks, int lockedTier) {
        ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_WING_FLIGHT_SYNC,
                (byte) (remainingTicks > 0L ? 1 : 0),
                sp.getX(), sp.getY(), sp.getZ(),
                (float) remainingTicks, (float) lockedTier,
                (byte) Mth.clamp(lockedTier, 0, 3), KiritoSkillVfxPayload.STYLE_BLUE_ROSE));
    }

    private static void syncAbsorptionToClients(ServerPlayer sp, long now, boolean force) {
        if (!(sp.level() instanceof ServerLevel sl)) {
            return;
        }
        PlayerBuffState st = PLAYER_BUFFS.get(sp.getUUID());
        int pts = (st != null) ? st.absorptionPoints : 0;
        int tier = getEffectiveAbsorptionTier(sp, now);
        boolean flying = st != null && now <= st.wingFlightUntilTick;
        int flightFlag = flying ? (st.flightLockedTier >= 2 ? 2 : 1) : 0;
        if (!force && st != null
                && st.lastSyncedAbsorption == pts
                && st.lastSyncedTier == tier
                && st.lastSyncedFlightFlag == flightFlag) {
            return;
        }
        if (st != null) {
            st.lastSyncedAbsorption = pts;
            st.lastSyncedTier = tier;
            st.lastSyncedFlightFlag = flightFlag;
        }
        ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_ABSORPTION_SYNC, (byte) Mth.clamp(pts, 0, 100),
                sp.getX(), sp.getY(), sp.getZ(), 0.0F, 0.0F,
                (byte) Mth.clamp(tier, 0, 3), (byte) flightFlag));
    }

    public static void onBlueRoseHit(ServerPlayer sp, ServerLevel sl, LivingEntity target, long now) {
        if (target == null || !target.isAlive()) {
            return;
        }
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1, false, false, true));
        FrostTracker ft = FROST_STACKS.computeIfAbsent(target.getUUID(), id -> new FrostTracker());
        if (now > ft.expireTick) {
            ft.stacks = 0;
        }
        ft.stacks++;
        ft.expireTick = now + FROST_DECAY_TICKS;

        if (ft.stacks >= FROST_TRIGGER_STACKS) {
            ft.stacks = 0;
            applyIncapacitate(target, now, FROST_HARD_FREEZE_TICKS, true);
            float burstDmg = (float) (sp.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.45);
            Vec3 c = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
            AABB box = new AABB(c.x - FROST_BURST_RADIUS, c.y - 1.5, c.z - FROST_BURST_RADIUS,
                    c.x + FROST_BURST_RADIUS, c.y + 2.0, c.z + FROST_BURST_RADIUS);
            for (LivingEntity nearby : sl.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e != sp && e.isAlive() && !e.isAlliedTo(sp))) {
                if (nearby.distanceToSqr(target) <= FROST_BURST_RADIUS * FROST_BURST_RADIUS + 0.35) {
                    nearby.invulnerableTime = 0;
                    nearby.hurt(sp.damageSources().freeze(), burstDmg);
                    nearby.setTicksFrozen(Math.max(nearby.getTicksFrozen(), 100));
                }
            }
            sl.playSound(null, c.x, c.y, c.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.85F, 1.45F);
            sl.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85F, 1.75F);
            ModNetworking.sendKiritoSkillVfxNearby(sl, c, new KiritoSkillVfxPayload(
                    sp.getId(), KiritoSkillVfxPayload.SKILL_MAGIC_CIRCLE,
                    KiritoSkillVfxPayload.CIRCLE_ICE_RESONANCE_BURST,
                    c.x, target.getY() + 0.08, c.z,
                    sp.getYRot(), 0.0F, KiritoSkillVfxPayload.STYLE_BLUE_ROSE, KiritoSkillVfxPayload.STYLE_BLUE_ROSE));
        }
    }

    public static boolean isIncarnationActive(ServerPlayer sp, long now) {
        PlayerBuffState st = PLAYER_BUFFS.get(sp.getUUID());
        return st != null && now <= st.incarnationUntilTick;
    }

    public static void activateIncarnation(ServerPlayer sp, ServerLevel sl, long now) {
        if (!isKiritoTwinBlades(sp)) {
            return;
        }
        PlayerBuffState st = PLAYER_BUFFS.computeIfAbsent(sp.getUUID(), id -> new PlayerBuffState());
        boolean wasActive = now <= st.incarnationUntilTick;
        st.incarnationUntilTick = now + INCARNATION_DURATION_TICKS;
        st.bannerHoldUntilTick = Math.max(st.bannerHoldUntilTick, now + 18L);
        syncPlayerAttributes(sp, now);
        if (!wasActive) {
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.90F, 1.60F);
        }
        // Đồng bộ hào quang vàng kim #FFD54F phủ lên 2 lưỡi kiếm trong 8s (160 ticks)!
        ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_INCARNATION_SYNC, (byte) 160,
                sp.getX(), sp.getY(), sp.getZ(), 0.0F, 0.0F,
                KiritoSkillVfxPayload.STYLE_GOLD_STEEL, KiritoSkillVfxPayload.STYLE_GOLD_STEEL));
        sp.displayClientMessage(Component.literal("§6✦ §e§lÝ NIỆM (INCARNATION) §7— §f8.0s §6✦"), true);
    }

    public static long scaleCooldown(ServerPlayer sp, long now, long baseTicks) {
        return isIncarnationActive(sp, now) ? Math.max(20L, Math.round(baseTicks * INCARNATION_CDR_MULT)) : baseTicks;
    }

    public static void fireIncarnationWaveIfActive(ServerPlayer sp, ServerLevel sl, long now, byte style,
                                                   @Nullable Entity excludePrimary) {
        if (!isIncarnationActive(sp, now)) {
            return;
        }
        Vec3 look = sp.getLookAngle().normalize();
        Vec3 origin = sp.getEyePosition().add(0.0, -0.22, 0.0);
        Vec3 end = origin.add(look.scale(INCARNATION_WAVE_RANGE));
        AABB sweepBox = new AABB(origin, end).inflate(1.25);
        float waveDmg = (float) (sp.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.45
                * (style == KiritoSkillVfxPayload.STYLE_NIGHT_SKY ? getMemoryDamageMultiplier(sp, now) : 1.0F));
        float pierce = (style == KiritoSkillVfxPayload.STYLE_NIGHT_SKY) ? NIGHT_SKY_BASE_PIERCE : 0.0F;

        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, sweepBox,
                e -> e != sp && e != excludePrimary && e.isAlive() && !e.isAlliedTo(sp))) {
            Vec3 toT = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0).subtract(origin);
            double proj = toT.dot(look);
            if (proj < 0.0 || proj > INCARNATION_WAVE_RANGE + 0.5) {
                continue;
            }
            if (toT.subtract(look.scale(proj)).lengthSqr() <= 1.35 * 1.35) {
                dealPiercingHit(sp, target, waveDmg, pierce, 0);
                if (style == KiritoSkillVfxPayload.STYLE_NIGHT_SKY) {
                    onNightSkyHit(sp, now);
                } else if (style == KiritoSkillVfxPayload.STYLE_BLUE_ROSE) {
                    onBlueRoseHit(sp, sl, target, now);
                }
            }
        }
        ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_INCARNATION_WAVE, (byte) 1,
                origin.x, origin.y, origin.z,
                sp.getYRot(), sp.getXRot(), style, style));
    }

    // =========================================================================
    // 4. 10-HIT DUAL-BLADES NORMAL COMBO (PACING 6T, WINDOW 40T, RECOVERY 18T)
    // =========================================================================

    public static int advanceDualComboStep(ServerPlayer sp, long now) {
        PlayerBuffState st = PLAYER_BUFFS.computeIfAbsent(sp.getUUID(), id -> new PlayerBuffState());
        if (now - st.lastDualSwingTick > DUAL_COMBO_WINDOW_TICKS) {
            st.dualComboNextStep = 0;
        }
        int hitNumber = (st.dualComboNextStep % 5) + 1;
        st.dualComboNextStep = hitNumber % 5;
        st.lastDualSwingTick = now;
        recordAttackPacing(sp, now, true, hitNumber == 5);
        return hitNumber;
    }

    public static boolean isDualHitRightOnly(int hitNumber) {
        return hitNumber == 1;
    }

    public static boolean isDualHitLeftOnly(int hitNumber) {
        return hitNumber == 2;
    }

    public static boolean isDualHitBothBlades(int hitNumber) {
        return hitNumber == 3 || hitNumber == 4 || hitNumber == 5;
    }

    public static float getDualComboSingleHitMultiplier(int hitNumber) {
        return switch (hitNumber) {
            case 1 -> 0.90F; // Right Diagonal Cleave
            case 2 -> 0.92F; // Left Rising Cross-Slash
            case 3 -> 0.65F; // Double Horizontal Scissor Cross (both blades)
            case 4 -> 0.72F; // Reverse-Grip Twin Uppercut (both blades)
            case 5 -> 0.95F; // 360° Whirlwind Finisher (both blades)
            default -> 0.85F;
        };
    }

    public static float computeDualComboPrimaryDamage(ServerPlayer sp, long now, float vanillaAmount, int hitNumber) {
        boolean rightIsNightSky = sp.getMainHandItem().is(ModItems.NIGHT_SKY_BLADE);
        boolean primaryUsesNightSky = isDualHitRightOnly(hitNumber) ? rightIsNightSky
                : (isDualHitLeftOnly(hitNumber) ? !rightIsNightSky : rightIsNightSky);
        float mult = getDualComboSingleHitMultiplier(hitNumber);
        float memBonus = primaryUsesNightSky ? getMemoryDamageMultiplier(sp, now) : 1.0F;
        return vanillaAmount * mult * memBonus;
    }

    public static void finishDualComboHit(ServerPlayer sp, ServerLevel sl, int hitNumber, @Nullable Entity primaryTarget) {
        long now = sl.getGameTime();
        ItemStack main = sp.getMainHandItem();
        ItemStack off = sp.getOffhandItem();
        byte rStyle = resolveBladeStyle(main);
        byte lStyle = resolveBladeStyle(off);
        boolean rightIsNightSky = main.is(ModItems.NIGHT_SKY_BLADE);
        boolean bothBlades = isDualHitBothBlades(hitNumber);
        boolean rightOnly = isDualHitRightOnly(hitNumber);
        boolean leftOnly = isDualHitLeftOnly(hitNumber);
        boolean primaryIsNightSky = rightOnly ? rightIsNightSky : (leftOnly ? !rightIsNightSky : rightIsNightSky);
        boolean secondaryIsNightSky = !primaryIsNightSky;

        Vec3 flat = horizontalLook(sp);
        double baseDmg = sp.getAttributeValue(Attributes.ATTACK_DAMAGE);
        float hitMult = getDualComboSingleHitMultiplier(hitNumber);
        boolean hitAnyEnemy = false;

        if (primaryTarget instanceof LivingEntity living && living.isAlive()) {
            hitAnyEnemy = true;
            if (primaryIsNightSky) {
                onNightSkyHit(sp, now);
            } else {
                onBlueRoseHit(sp, sl, living, now);
            }
            if (bothBlades) {
                float dmg2 = (float) (baseDmg * hitMult * (secondaryIsNightSky ? getMemoryDamageMultiplier(sp, now) : 1.0F));
                dealPiercingHit(sp, living, dmg2, secondaryIsNightSky ? NIGHT_SKY_BASE_PIERCE : 0.0F, 0);
                if (secondaryIsNightSky) {
                    onNightSkyHit(sp, now);
                } else {
                    onBlueRoseHit(sp, sl, living, now);
                }
            }
            applyDualComboHitImpulse(living, flat, hitNumber);
            living.invulnerableTime = bothBlades ? 0 : 2;
        }

        boolean is360 = (hitNumber == 5);
        double reach = (hitNumber == 4 || hitNumber == 5) ? 4.8 : 4.3;
        double rad = is360 ? 4.6 : (hitNumber == 3 ? 3.1 : 2.6);
        Vec3 center = is360
                ? sp.position().add(0.0, 1.0, 0.0)
                : sp.position().add(0.0, 1.0, 0.0).add(flat.scale(reach * 0.50));
        AABB box = new AABB(center.x - rad, center.y - 1.5, center.z - rad,
                center.x + rad, center.y + 2.2, center.z + rad);
        List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != sp && e != primaryTarget && e.isAlive() && !e.isAlliedTo(sp));

        for (LivingEntity t : targets) {
            if (!is360) {
                Vec3 toT = t.position().subtract(sp.position());
                Vec3 fTo = new Vec3(toT.x, 0.0, toT.z);
                if (fTo.lengthSqr() > 1e-4 && fTo.normalize().dot(flat) < (hitNumber == 6 ? -0.35 : -0.10)) {
                    continue;
                }
            }
            if (t.distanceToSqr(sp) > (reach + 0.8) * (reach + 0.8)) {
                continue;
            }
            hitAnyEnemy = true;
            float dmg1 = (float) (baseDmg * hitMult * (primaryIsNightSky ? getMemoryDamageMultiplier(sp, now) : 1.0F));
            dealPiercingHit(sp, t, dmg1, primaryIsNightSky ? NIGHT_SKY_BASE_PIERCE : 0.0F, 0);
            if (primaryIsNightSky) {
                onNightSkyHit(sp, now);
            } else {
                onBlueRoseHit(sp, sl, t, now);
            }
            if (bothBlades && t.isAlive()) {
                float dmg2 = (float) (baseDmg * hitMult * (secondaryIsNightSky ? getMemoryDamageMultiplier(sp, now) : 1.0F));
                dealPiercingHit(sp, t, dmg2, secondaryIsNightSky ? NIGHT_SKY_BASE_PIERCE : 0.0F, 0);
                if (secondaryIsNightSky) {
                    onNightSkyHit(sp, now);
                } else {
                    onBlueRoseHit(sp, sl, t, now);
                }
            }
            applyDualComboHitImpulse(t, flat, hitNumber);
            t.invulnerableTime = bothBlades ? 0 : 2;
        }

        if (hitNumber == 5 || hitNumber == 9) {
            sp.setDeltaMovement(sp.getDeltaMovement().add(flat.x * 0.42, 0.0, flat.z * 0.42));
            sp.hurtMarked = true;
        } else if (hitNumber == 10) {
            sp.setDeltaMovement(flat.x * 0.34, Math.max(sp.getDeltaMovement().y, 0.26), flat.z * 0.34);
            sp.hurtMarked = true;
        }

        ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_DUAL_COMBO, (byte) hitNumber,
                sp.getX(), sp.getY() + sp.getBbHeight() * 0.56, sp.getZ(),
                sp.getYRot(), sp.getXRot(), rStyle, lStyle));

        playDualComboSound(sl, sp, hitNumber);

        byte waveStyle = primaryIsNightSky ? KiritoSkillVfxPayload.STYLE_NIGHT_SKY : KiritoSkillVfxPayload.STYLE_BLUE_ROSE;
        fireIncarnationWaveIfActive(sp, sl, now, waveStyle, primaryTarget);

        if (hitNumber == 10) {
            if (hitAnyEnemy) {
                sendHitStop(sl, sp, (byte) 3);
            }
            castFourDiamondSlashWaves(sp, sl, now, 0.85F);
            activateIncarnation(sp, sl, now);
        }
    }

    private static void applyDualComboHitImpulse(LivingEntity target, Vec3 flat, int hitNumber) {
        if (hitNumber == 7) {
            Vec3 cur = target.getDeltaMovement();
            target.setDeltaMovement(cur.x * 0.5 + flat.x * 0.18, Math.max(cur.y, 0.30), cur.z * 0.5 + flat.z * 0.18);
            target.hurtMarked = true;
        } else if (hitNumber == 10) {
            target.push(flat.x * 0.65, 0.24, flat.z * 0.65);
            target.hurtMarked = true;
        } else if (hitNumber == 9) {
            target.push(flat.x * 0.42, 0.10, flat.z * 0.42);
            target.hurtMarked = true;
        }
    }

    private static void playDualComboSound(ServerLevel sl, ServerPlayer sp, int hitNumber) {
        if (hitNumber == 10) {
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.05F, 1.15F);
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    ModSounds.KATANA_PARRY, SoundSource.PLAYERS, 0.90F, 1.35F);
        } else if (isDualHitBothBlades(hitNumber)) {
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.95F, 1.25F);
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.55F, 1.55F);
        } else {
            float pitch = 1.08F + (hitNumber * 0.04F);
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.85F, pitch);
        }
    }

    // =========================================================================
    // 5. SOLO SKILLS (NIGHT SKY & BLUE ROSE) — FIXED 6s / 14s CD & GLOBAL CAST LOCK
    // =========================================================================

    /** Night Sky `[RMB]`: **Vorpal Strike** (`12t` cast, `6.0s` CD, `7.0b` dash, `1.8x`, `50%` pierce, `2t` hitstop). */
    public static boolean tryCastVorpalStrike(ServerPlayer sp, ServerLevel sl, ItemStack stack) {
        long now = sl.getGameTime();
        if (isCastLocked(sp, now)) {
            return false;
        }
        long cdUntil = getSkillCooldownUntil(sp, true, false);
        if (!sp.isCreative() && now < cdUntil) {
            sendCooldownReminder(sp, now, stack, true);
            return false;
        }
        unsheatheIfNeeded(sp, sl, stack, true);
        absorbNearbyFloraEnergy(sp, sl, now);
        setSkillCooldownUntil(sp, true, false, now + scaleCooldown(sp, now, RMB_SKILL_CD_TICKS));
        applyGlobalCastLock(sp, sl, now, VORPAL_CAST_TICKS);

        Vec3 flat = horizontalLook(sp);
        Vec3 start = sp.position();
        Vec3 targetPos = computeSafeDashEnd(sp, sl, flat, 7.0);
        double actualDist = Math.max(2.0, targetPos.distanceTo(start));

        sp.teleportTo(targetPos.x, targetPos.y, targetPos.z);
        sp.setDeltaMovement(flat.x * 0.42, Math.max(sp.getDeltaMovement().y, 0.04), flat.z * 0.42);
        sp.hurtMarked = true;

        float dmg = (float) (sp.getAttributeValue(Attributes.ATTACK_DAMAGE) * 1.80F * getMemoryDamageMultiplier(sp, now));
        Vec3 midStart = start.add(0.0, 1.05, 0.0);
        Vec3 midEnd = targetPos.add(0.0, 1.05, 0.0);
        Vec3 seg = midEnd.subtract(midStart);
        double segLen = Math.max(0.1, seg.length());
        Vec3 segDir = seg.scale(1.0 / segLen);
        AABB box = new AABB(midStart, midEnd).inflate(1.65);

        boolean hitAny = false;
        for (LivingEntity t : sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != sp && e.isAlive() && !e.isAlliedTo(sp))) {
            Vec3 rel = t.position().add(0.0, t.getBbHeight() * 0.5, 0.0).subtract(midStart);
            double proj = Mth.clamp(rel.dot(segDir), 0.0, segLen);
            if (rel.subtract(segDir.scale(proj)).lengthSqr() <= 1.85 * 1.85) {
                hitAny = true;
                dealPiercingHit(sp, t, dmg, VORPAL_STRIKE_PIERCE, 0);
                onNightSkyHit(sp, now);
                t.push(flat.x * 0.55, 0.18, flat.z * 0.55);
                t.hurtMarked = true;
            }
        }

        ModNetworking.sendNightSkySyncNearby(sl, sp.position(), new NightSkySyncPayload(
                NightSkySyncPayload.EVENT_WEAPON_ART_1, sp.getId(), (byte) NightSkyMoveType.WEAPON_ART_1.id,
                NightSkyMoveType.WEAPON_ART_1.baseDisplayTicks,
                sp.getX(), sp.getY() + 1.0, sp.getZ(), sp.getYRot()));

        // Gửi 1 gói duy nhất mang điểm xuất phát + độ dài thực tế -> render vòng phép đen-tím + nón rỗng lõi đỏ thẫm #FF2A6D + 2 ruy-băng xoắn!
        byte distDeci = (byte) Mth.clamp((int) Math.round(actualDist * 10.0), 20, 90);
        ModNetworking.sendKiritoSkillVfxNearby(sl, midStart, new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_VORPAL_STRIKE, distDeci,
                midStart.x, midStart.y, midStart.z, sp.getYRot(), 0.0F,
                KiritoSkillVfxPayload.STYLE_NIGHT_SKY, KiritoSkillVfxPayload.STYLE_NIGHT_SKY));

        // Bùng phát 4 Sóng Chém Kim Cương bao quanh người chơi ngay khi kích hoạt chiêu Night-Sky Blade!
        castFourDiamondSlashWaves(sp, sl, now, 0.85F);

        if (hitAny) {
            sendHitStop(sl, sp, (byte) 2);
        }
        sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.05F, 1.20F);
        sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                ModSounds.KATANA_DRAW, SoundSource.PLAYERS, 0.95F, 1.35F);
        stack.hurtAndBreak(1, sp, EquipmentSlot.MAINHAND);
        sp.displayClientMessage(Component.literal("§5✦ §d§lVORPAL STRIKE §5✦"), true);
        return true;
    }

    /** Night Sky `[R]`: **Night Sky Expansion** (`26t` cast, `14.0s` CD, `6.0b`, `2.3x`, hút + trói chân `1.5s`, hồi `15%` HP tối đa). */
    public static boolean tryCastNightSkyExpansion(ServerPlayer sp, ServerLevel sl, ItemStack stack) {
        long now = sl.getGameTime();
        if (isCastLocked(sp, now)) {
            return false;
        }
        long cdUntil = getSkillCooldownUntil(sp, true, true);
        if (!sp.isCreative() && now < cdUntil) {
            sendCooldownReminder(sp, now, stack, true);
            return false;
        }
        unsheatheIfNeeded(sp, sl, stack, true);
        absorbNearbyFloraEnergy(sp, sl, now);
        setSkillCooldownUntil(sp, true, true, now + scaleCooldown(sp, now, R_ULTIMATE_CD_TICKS));
        applyGlobalCastLock(sp, sl, now, NIGHT_SKY_EXPANSION_CAST_TICKS);

        double rad = 6.0;
        Vec3 center = sp.position();
        float dmg = (float) (sp.getAttributeValue(Attributes.ATTACK_DAMAGE) * 2.30F * getMemoryDamageMultiplier(sp, now));

        AABB box = new AABB(center.x - rad, center.y - 1.5, center.z - rad,
                center.x + rad, center.y + 3.2, center.z + rad);
        int hits = 0;
        for (LivingEntity t : sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != sp && e.isAlive() && !e.isAlliedTo(sp))) {
            if (t.distanceToSqr(sp) > (rad + 0.5) * (rad + 0.5)) {
                continue;
            }
            hits++;
            Vec3 pull = center.subtract(t.position());
            Vec3 flatPull = new Vec3(pull.x, 0.0, pull.z);
            if (flatPull.lengthSqr() > 0.35) {
                Vec3 dir = flatPull.normalize();
                t.push(dir.x * 0.42, 0.10, dir.z * 0.42);
                t.hurtMarked = true;
            }
            dealPiercingHit(sp, t, dmg, NIGHT_SKY_BASE_PIERCE, 0);
            onNightSkyHit(sp, now);
            // Trói chân 1.5s (30 ticks) bởi rễ cây hắc ám!
            applyIncapacitate(t, now, EXPANSION_ROOT_TICKS, false);

            // Gửi vị trí chân & chiều cao mục tiêu -> rễ Gigas Cedar đen tuyền góc cạnh cuộn quấn thân + luồng ký ức bay về kiếm!
            if (hits <= 10) {
                ModNetworking.sendKiritoSkillVfxNearby(sl, center, new KiritoSkillVfxPayload(
                        sp.getId(), KiritoSkillVfxPayload.SKILL_DRAIN_STREAM, (byte) 28,
                        t.getX(), t.getY(), t.getZ(),
                        sp.getYRot(), t.getBbHeight(),
                        KiritoSkillVfxPayload.STYLE_NIGHT_SKY, KiritoSkillVfxPayload.STYLE_GOLD_STEEL));
            }
        }
        if (hits > 0) {
            sp.heal(sp.getMaxHealth() * 0.15F);
        }
        // Phóng thêm 4 Sóng Chém Kim Cương bao quanh từ Night-Sky Expansion (+25% kích thước ở Tier 3)!
        castFourDiamondSlashWaves(sp, sl, now, 1.05F);

        // Phủ hào quang vàng kim #FFD54F quanh lưỡi Night Sky Sword trong 8.0s (160 ticks)!
        ModNetworking.sendKiritoSkillVfxNearby(sl, center, new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_INCARNATION_SYNC, (byte) 160,
                center.x, center.y, center.z, 0.0F, 0.0F,
                KiritoSkillVfxPayload.STYLE_GOLD_STEEL, KiritoSkillVfxPayload.STYLE_GOLD_STEEL));

        ModNetworking.sendNightSkySyncNearby(sl, center, new NightSkySyncPayload(
                NightSkySyncPayload.EVENT_WEAPON_ART_2, sp.getId(), (byte) NightSkyMoveType.WEAPON_ART_2.id,
                NightSkyMoveType.WEAPON_ART_2.baseDisplayTicks,
                center.x, center.y + 0.10, center.z, sp.getYRot()));
        ModNetworking.sendKiritoSkillVfxNearby(sl, center, new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_MAGIC_CIRCLE, KiritoSkillVfxPayload.CIRCLE_NIGHT_SKY_EXPANSION,
                center.x, center.y + 0.06, center.z, sp.getYRot(), 0.0F,
                KiritoSkillVfxPayload.STYLE_NIGHT_SKY, KiritoSkillVfxPayload.STYLE_NIGHT_SKY));

        sl.playSound(null, center.x, center.y + 1.0, center.z,
                SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.95F, 0.85F);
        sl.playSound(null, center.x, center.y + 1.0, center.z,
                SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.75F, 1.10F);
        stack.hurtAndBreak(2, sp, EquipmentSlot.MAINHAND);
        sp.displayClientMessage(Component.literal("§5✦ §d§lNIGHT SKY EXPANSION §5✦"), true);
        return true;
    }

    /** Blue Rose `[RMB]`: **Sonic Leap** (`12t` cast, `6.0s` CD, `6.5b` leap cleave, `1.65x` + `Slowness III` `2.5s`). */
    public static boolean tryCastSonicLeap(ServerPlayer sp, ServerLevel sl, ItemStack stack) {
        long now = sl.getGameTime();
        if (isCastLocked(sp, now)) {
            return false;
        }
        long cdUntil = getSkillCooldownUntil(sp, false, false);
        if (!sp.isCreative() && now < cdUntil) {
            sendCooldownReminder(sp, now, stack, false);
            return false;
        }
        unsheatheIfNeeded(sp, sl, stack, false);
        setSkillCooldownUntil(sp, false, false, now + scaleCooldown(sp, now, RMB_SKILL_CD_TICKS));
        applyGlobalCastLock(sp, sl, now, SONIC_LEAP_CAST_TICKS);

        Vec3 flat = horizontalLook(sp);
        Vec3 start = sp.position();
        LivingEntity lockTarget = findNearestFrontTarget(sp, sl, flat, 6.5, 0.25);
        Vec3 dest;
        if (lockTarget != null) {
            Vec3 toT = lockTarget.position().subtract(start);
            double dist = Math.max(0.0, toT.horizontalDistance() - 1.35);
            Vec3 dir = new Vec3(toT.x, 0.0, toT.z).normalize();
            dest = computeSafeDashEnd(sp, sl, dir, Math.min(6.5, dist));
        } else {
            dest = computeSafeDashEnd(sp, sl, flat, 6.5);
        }

        sp.teleportTo(dest.x, dest.y + 0.35, dest.z);
        sp.setDeltaMovement(flat.x * 0.42, -0.18, flat.z * 0.42);
        sp.hurtMarked = true;

        float dmg = (float) (sp.getAttributeValue(Attributes.ATTACK_DAMAGE) * 1.65F);
        Vec3 cleaveCenter = dest.add(0.0, 1.0, 0.0).add(flat.scale(1.1));
        AABB box = new AABB(cleaveCenter.x - 2.6, cleaveCenter.y - 1.6, cleaveCenter.z - 2.6,
                cleaveCenter.x + 2.6, cleaveCenter.y + 2.2, cleaveCenter.z + 2.6);
        for (LivingEntity t : sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != sp && e.isAlive() && !e.isAlliedTo(sp))) {
            t.invulnerableTime = 0;
            t.hurt(sp.damageSources().playerAttack(sp), dmg);
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 2, false, false, true));
            onBlueRoseHit(sp, sl, t, now);
            t.push(flat.x * 0.45, 0.14, flat.z * 0.45);
            t.hurtMarked = true;
        }

        byte leapDistDeci = (byte) Mth.clamp((int) Math.round(Math.max(2.5, dest.distanceTo(start)) * 10.0), 25, 85);
        ModNetworking.sendBlueRoseSyncNearby(sl, dest, new BlueRoseSyncPayload(
                BlueRoseSyncPayload.EVENT_WEAPON_ART_1, sp.getId(), (byte) BlueRoseMoveType.WEAPON_ART_1.id,
                BlueRoseMoveType.WEAPON_ART_1.baseDisplayTicks,
                dest.x, dest.y + 1.0, dest.z, sp.getYRot()));
        ModNetworking.sendKiritoSkillVfxNearby(sl, dest, new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_SONIC_LEAP, leapDistDeci,
                dest.x, dest.y, dest.z, sp.getYRot(), sp.getXRot(),
                KiritoSkillVfxPayload.STYLE_BLUE_ROSE, KiritoSkillVfxPayload.STYLE_BLUE_ROSE));

        sl.playSound(null, dest.x, dest.y + 1.0, dest.z,
                SoundEvents.TRIDENT_RIPTIDE_2.value(), SoundSource.PLAYERS, 0.85F, 1.45F);
        sl.playSound(null, dest.x, dest.y + 1.0, dest.z,
                SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.90F, 1.35F);
        stack.hurtAndBreak(1, sp, EquipmentSlot.MAINHAND);
        sp.displayClientMessage(Component.literal("§b❄ §3§lSONIC LEAP §b❄"), true);
        return true;
    }

    private static final DustParticleOptions BLUE_ROSE_FROST_MIST =
            new DustParticleOptions(new Vector3f(0.70F, 0.92F, 1.00F), 1.35F);
    private static final DustParticleOptions BLUE_ROSE_CYAN_PETAL =
            new DustParticleOptions(new Vector3f(0.18F, 0.86F, 1.00F), 0.92F);
    private static final DustParticleOptions BLUE_ROSE_CRIMSON_PETAL =
            new DustParticleOptions(new Vector3f(1.00F, 0.14F, 0.34F), 0.95F);

    /**
     * Phát sương băng là là mặt đất (`SNOWFLAKE` + bụi sương mờ), đốm băng lấp lánh (`END_ROD`)
     * và cánh hoa hồng băng xanh bay xoáy lên khắp vườn hoa mở rộng `10.5` block!
     */
    private static void spawnBlueRoseGardenMistParticles(ServerLevel sl, Vec3 center, double radius, int ticksLeft) {
        var rng = sl.random;
        boolean crimsonPhase = ticksLeft <= 8;
        DustParticleOptions petalOpt = crimsonPhase ? BLUE_ROSE_CRIMSON_PETAL : BLUE_ROSE_CYAN_PETAL;

        // 1. Sương băng là là sát mặt đất khắp vòng tròn (12 cụm/nhịp)
        for (int i = 0; i < 12; i++) {
            double ang = rng.nextDouble() * Mth.TWO_PI;
            double r = Math.sqrt(rng.nextDouble()) * radius;
            double px = center.x + Math.cos(ang) * r;
            double pz = center.z + Math.sin(ang) * r;
            double py = center.y + 0.08 + rng.nextDouble() * 0.38;
            sl.sendParticles(BLUE_ROSE_FROST_MIST, px, py, pz, 1, 0.18, 0.04, 0.18, 0.01);
        }
        // 2. Bông tuyết & cánh hoa hồng xanh bay xoáy nhẹ lên trên vườn hoa (10 cánh/nhịp)
        for (int i = 0; i < 10; i++) {
            double ang = rng.nextDouble() * Mth.TWO_PI;
            double r = 0.8 + Math.sqrt(rng.nextDouble()) * (radius - 0.8);
            double px = center.x + Math.cos(ang) * r;
            double pz = center.z + Math.sin(ang) * r;
            double py = center.y + 0.25 + rng.nextDouble() * 2.10;
            sl.sendParticles(petalOpt, px, py, pz, 1, 0.08, 0.09, 0.08, 0.025);
            if ((i & 1) == 0) {
                sl.sendParticles(ParticleTypes.SNOWFLAKE, px, py, pz, 1, 0.12, 0.06, 0.12, 0.02);
            }
        }
        // 3. Đốm băng lấp lánh tinh tế trên tán hoa & quanh trụ pha lê rìa ngoài (5 đốm/nhịp)
        for (int i = 0; i < 5; i++) {
            double ang = rng.nextDouble() * Mth.TWO_PI;
            double r = 1.5 + rng.nextDouble() * (radius - 1.2);
            double px = center.x + Math.cos(ang) * r;
            double pz = center.z + Math.sin(ang) * r;
            double py = center.y + 0.45 + rng.nextDouble() * 2.40;
            sl.sendParticles(ParticleTypes.END_ROD, px, py, pz, 1, 0.04, 0.06, 0.04, 0.012);
        }
    }

    /** Blue Rose `[R]`: **Blue Rose Bloom** (`30t` cast, `14.0s` CD, `10.5b`, đóng băng cứng `2.5s`, sau `1.5s` nổ vỡ `2.5x` AOE). */
    public static boolean tryCastBlueRoseBloom(ServerPlayer sp, ServerLevel sl, ItemStack stack) {
        long now = sl.getGameTime();
        if (isCastLocked(sp, now)) {
            return false;
        }
        long cdUntil = getSkillCooldownUntil(sp, false, true);
        if (!sp.isCreative() && now < cdUntil) {
            sendCooldownReminder(sp, now, stack, false);
            return false;
        }
        unsheatheIfNeeded(sp, sl, stack, false);
        setSkillCooldownUntil(sp, false, true, now + scaleCooldown(sp, now, R_ULTIMATE_CD_TICKS));
        applyGlobalCastLock(sp, sl, now, BLUE_ROSE_BLOOM_CAST_TICKS);

        double rad = 10.5;
        Vec3 center = sp.position();
        AABB box = new AABB(center.x - rad, center.y - 1.5, center.z - rad,
                center.x + rad, center.y + 3.6, center.z + rad);
        int roseCount = 0;
        for (LivingEntity t : sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != sp && e.isAlive() && !e.isAlliedTo(sp))) {
            if (t.distanceToSqr(sp) <= (rad + 0.5) * (rad + 0.5)) {
                applyIncapacitate(t, now, BLOOM_FREEZE_TICKS, true);
                if (roseCount < 16) {
                    roseCount++;
                    // Mọc dây leo băng có gai bò từ tâm tới địch + nở hoa hồng xanh pha lê ngay ngang tầm ngực mục tiêu!
                    ModNetworking.sendKiritoSkillVfxNearby(sl, center, new KiritoSkillVfxPayload(
                            sp.getId(), KiritoSkillVfxPayload.SKILL_ICE_ROSE_TARGET, (byte) BLOOM_SHATTER_DELAY_TICKS,
                            t.getX(), t.getY() + 0.04, t.getZ(), t.getYRot(), t.getBbHeight() * 0.58F,
                            KiritoSkillVfxPayload.STYLE_BLUE_ROSE, KiritoSkillVfxPayload.STYLE_BLUE_ROSE));
                }
            }
        }

        // Sau 1.5s (30 ticks), các cụm hoa hồng băng đồng loạt lóe sáng và vỡ tung gây 2.5x ST AOE!
        float shatterDmg = (float) (sp.getAttributeValue(Attributes.ATTACK_DAMAGE) * 2.50F);
        PENDING_SHATTERS.add(new PendingBloomShatter(sp.getUUID(), sl, center, shatterDmg, rad,
                KiritoSkillVfxPayload.STYLE_BLUE_ROSE, BLOOM_SHATTER_DELAY_TICKS));

        ModNetworking.sendBlueRoseSyncNearby(sl, center, new BlueRoseSyncPayload(
                BlueRoseSyncPayload.EVENT_WEAPON_ART_2, sp.getId(), (byte) BlueRoseMoveType.WEAPON_ART_2.id,
                BlueRoseMoveType.WEAPON_ART_2.baseDisplayTicks,
                center.x, center.y + 0.10, center.z, sp.getYRot()));
        ModNetworking.sendKiritoSkillVfxNearby(sl, center, new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_MAGIC_CIRCLE, KiritoSkillVfxPayload.CIRCLE_BLUE_ROSE_BLOOM,
                center.x, center.y + 0.05, center.z, sp.getYRot(), 0.0F,
                KiritoSkillVfxPayload.STYLE_BLUE_ROSE, KiritoSkillVfxPayload.STYLE_BLUE_ROSE));

        sl.playSound(null, center.x, center.y + 1.0, center.z,
                SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1.05F, 0.85F);
        sl.playSound(null, center.x, center.y + 1.0, center.z,
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.30F);
        stack.hurtAndBreak(2, sp, EquipmentSlot.MAINHAND);
        sp.displayClientMessage(Component.literal("§b❄ §3§lBLUE ROSE BLOOM §b❄"), true);
        return true;
    }

    // =========================================================================
    // 6. DUAL-WIELD SKILLS: DOUBLE CIRCULAR (6s CD) & STARBURST STREAM (14s CD)
    // =========================================================================

    public static boolean tryCastDualSkill(ServerPlayer sp, ServerLevel sl, ItemStack mainStack, int artIndex) {
        long now = sl.getGameTime();
        if (isCastLocked(sp, now)) {
            return false;
        }
        boolean isStarburst = (artIndex == 2);
        boolean isNightSkyMain = mainStack.is(ModItems.NIGHT_SKY_BLADE);
        long cdUntil = getSkillCooldownUntil(sp, isNightSkyMain, isStarburst);

        if (!sp.isCreative() && now < cdUntil) {
            sendCooldownReminder(sp, now, mainStack, isNightSkyMain);
            return false;
        }

        unsheatheIfNeeded(sp, sl, mainStack, isNightSkyMain);
        absorbNearbyFloraEnergy(sp, sl, now);

        long cdTicks = scaleCooldown(sp, now, isStarburst ? R_ULTIMATE_CD_TICKS : RMB_SKILL_CD_TICKS);
        long nextCd = now + cdTicks;
        setSkillCooldownUntil(sp, isNightSkyMain, isStarburst, nextCd);

        int totalTicks = isStarburst ? STARBURST_TOTAL_TICKS : DOUBLE_CIRCULAR_TOTAL_TICKS;
        applyGlobalCastLock(sp, sl, now, totalTicks);

        ItemStack offStack = sp.getOffhandItem();
        byte rStyle = resolveBladeStyle(mainStack);
        byte lStyle = resolveBladeStyle(offStack);

        Vec3 flat = horizontalLook(sp);
        Vec3 dashStart = sp.position();
        Vec3 dashEnd = dashStart;
        int dashTicks;
        UUID lockedTargetId = null;

        if (isStarburst) {
            // Khởi ấn: 1 vòng ấn Sacred Arts nhị nguyên mỏng sau lưng + Đôi Cánh Ý Niệm (18 ticks nén siêu tốc!)
            ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                    sp.getId(), KiritoSkillVfxPayload.SKILL_MAGIC_CIRCLE, KiritoSkillVfxPayload.CIRCLE_STARBURST_BACK,
                    sp.getX(), sp.getY() + 1.05, sp.getZ(), sp.getYRot(), 0.0F,
                    KiritoSkillVfxPayload.STYLE_NIGHT_SKY, KiritoSkillVfxPayload.STYLE_BLUE_ROSE));
            ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                    sp.getId(), KiritoSkillVfxPayload.SKILL_INCARNATION_SYNC, (byte) STARBURST_TOTAL_TICKS,
                    sp.getX(), sp.getY(), sp.getZ(), 0.0F, 0.0F,
                    KiritoSkillVfxPayload.STYLE_GOLD_STEEL, KiritoSkillVfxPayload.STYLE_GOLD_STEEL));

            // Pha 1 (Ticks 0 - 2): Lao áp sát siêu tốc tới mục tiêu trong tầm 8.5 block (miễn sát thương lúc lao)!
            dashTicks = 2;
            LivingEntity target = findNearestFrontTarget(sp, sl, flat, 8.5, 0.10);
            if (target != null) {
                lockedTargetId = target.getUUID();
                Vec3 toT = target.position().subtract(dashStart);
                double dist = Math.max(0.0, toT.horizontalDistance() - 1.55);
                Vec3 dir = new Vec3(toT.x, 0.0, toT.z);
                if (dir.lengthSqr() > 1e-4) {
                    dashEnd = computeSafeDashEnd(sp, sl, dir.normalize(), Math.min(8.5, dist));
                }
            } else {
                dashEnd = computeSafeDashEnd(sp, sl, flat, 4.8);
            }
            sp.setDeltaMovement(flat.x * 0.42, 0.04, flat.z * 0.42);
            sp.hurtMarked = true;
            sl.playSound(null, sp.getX(), sp.getY() + 1.1, sp.getZ(),
                    SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.90F, 1.55F);
            sl.playSound(null, sp.getX(), sp.getY() + 1.1, sp.getZ(),
                    ModSounds.KATANA_DRAW, SoundSource.PLAYERS, 1.0F, 1.28F);
            sp.displayClientMessage(Component.literal("§6✦ §b§lSTARBURST STREAM (TINH BỘC LƯU) §6✦"), true);
        } else {
            // Double Circular (8 ticks): Lao vút 6.0 block trong 6 ticks đầu theo đường cong easeOutQuart!
            dashTicks = 6;
            dashEnd = computeSafeDashEnd(sp, sl, flat, 6.0);
            sp.setDeltaMovement(flat.x * 0.72, Math.max(sp.getDeltaMovement().y, 0.08), flat.z * 0.72);
            sp.hurtMarked = true;
            sl.playSound(null, sp.getX(), sp.getY() + 1.1, sp.getZ(),
                    SoundEvents.TRIDENT_RIPTIDE_2.value(), SoundSource.PLAYERS, 0.85F, 1.45F);
            sp.displayClientMessage(Component.literal("§6✦ §b§lDOUBLE CIRCULAR (SONG LUÂN TRẢM) §6✦"), true);
        }

        byte skillType = isStarburst
                ? KiritoSkillVfxPayload.SKILL_STARBURST_STREAM
                : KiritoSkillVfxPayload.SKILL_DOUBLE_CIRCULAR;
        int[] hitTicks = isStarburst ? STARBURST_HIT_TICKS : DOUBLE_CIRCULAR_HIT_TICKS;

        ACTIVE.put(sp.getUUID(), new ActiveSkill(sp.getUUID(), skillType, totalTicks, hitTicks,
                rStyle, lStyle, lockedTargetId, dashStart, dashEnd, dashTicks));

        // Kích hoạt 4 Sóng Chém Kim Cương bao quanh khi sử dụng kỹ năng Song Kiếm cùng Night-Sky Blade!
        if (isHoldingNightSkyAnywhere(sp)) {
            castFourDiamondSlashWaves(sp, sl, now, isStarburst ? 0.95F : 0.80F);
        }

        if (isNightSkyMain) {
            NightSkyMoveType move = isStarburst ? NightSkyMoveType.STARBURST_STREAM : NightSkyMoveType.DOUBLE_CIRCULAR;
            ModNetworking.sendNightSkySyncNearby(sl, sp.position(), new NightSkySyncPayload(
                    isStarburst ? NightSkySyncPayload.EVENT_WEAPON_ART_2 : NightSkySyncPayload.EVENT_WEAPON_ART_1,
                    sp.getId(), (byte) move.id, move.baseDisplayTicks,
                    sp.getX(), sp.getY() + sp.getBbHeight() * 0.60, sp.getZ(), sp.getYRot()));
        } else {
            BlueRoseMoveType move = isStarburst ? BlueRoseMoveType.STARBURST_STREAM : BlueRoseMoveType.DOUBLE_CIRCULAR;
            ModNetworking.sendBlueRoseSyncNearby(sl, sp.position(), new BlueRoseSyncPayload(
                    isStarburst ? BlueRoseSyncPayload.EVENT_WEAPON_ART_2 : BlueRoseSyncPayload.EVENT_WEAPON_ART_1,
                    sp.getId(), (byte) move.id, move.baseDisplayTicks,
                    sp.getX(), sp.getY() + sp.getBbHeight() * 0.60, sp.getZ(), sp.getYRot()));
        }
        return true;
    }

    /**
     * Song Kiếm `[Shift + R]`: **The Eclipse (`Nhật Thực — 27 Liên Trảm`)** — Chỉ kích hoạt khi đang có hào quang `Incarnation`:
     * - Tiêu hao trạng thái `Incarnation` hiện tại để tung **27 nhát chém tốc độ cực đại trong `28 ticks`**
     *   (`0.35x` ST/hit xuyên `60%` giáp, reset `invulnerableTime = 0`).
     * - Vẽ **vòng hào quang Nhật Thực** (lõi đen tuyền viền vàng rực & xanh băng) bao quanh mục tiêu
     *   và dứt điểm bằng đòn bổ chéo kép (`2.2x` sát thương + Hitstop `4 ticks`).
     */
    public static boolean tryCastTheEclipse(ServerPlayer sp, ServerLevel sl, ItemStack mainStack) {
        long now = sl.getGameTime();
        if (!isKiritoTwinBlades(sp) || isCastLocked(sp, now)) {
            return false;
        }
        PlayerBuffState st = PLAYER_BUFFS.computeIfAbsent(sp.getUUID(), id -> new PlayerBuffState());
        if (!isIncarnationActive(sp, now)) {
            st.bannerHoldUntilTick = Math.max(st.bannerHoldUntilTick, now + 24L);
            sp.displayClientMessage(Component.empty()
                    .append(Component.literal("✦ ").withStyle(ChatFormatting.GOLD))
                    .append(Component.literal("Cần trạng thái Ý Niệm (Incarnation) để kích hoạt THE ECLIPSE!")
                            .withStyle(ChatFormatting.YELLOW)), true);
            return false;
        }

        boolean isNightSkyMain = mainStack.is(ModItems.NIGHT_SKY_BLADE);
        unsheatheIfNeeded(sp, sl, mainStack, isNightSkyMain);
        absorbNearbyFloraEnergy(sp, sl, now);

        // Tiêu hao trạng thái Ý Niệm (Incarnation) hiện tại!
        st.incarnationUntilTick = -1L;
        st.lastHudSignature = "";
        syncPlayerAttributes(sp, now);
        ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_INCARNATION_SYNC, (byte) 0,
                sp.getX(), sp.getY(), sp.getZ(), 0.0F, 0.0F,
                KiritoSkillVfxPayload.STYLE_GOLD_STEEL, KiritoSkillVfxPayload.STYLE_GOLD_STEEL));

        applyGlobalCastLock(sp, sl, now, ECLIPSE_TOTAL_TICKS);

        ItemStack offStack = sp.getOffhandItem();
        byte rStyle = resolveBladeStyle(mainStack);
        byte lStyle = resolveBladeStyle(offStack);
        Vec3 flat = horizontalLook(sp);
        Vec3 dashStart = sp.position();
        Vec3 dashEnd = dashStart;
        UUID lockedTargetId = null;

        LivingEntity target = findNearestFrontTarget(sp, sl, flat, 8.5, 0.10);
        Vec3 haloPos = dashStart.add(0.0, 1.10, 0.0).add(flat.scale(2.4));
        if (target != null) {
            lockedTargetId = target.getUUID();
            haloPos = target.position().add(0.0, target.getBbHeight() * 0.52, 0.0);
            Vec3 toT = target.position().subtract(dashStart);
            double dist = Math.max(0.0, toT.horizontalDistance() - 1.55);
            Vec3 dir = new Vec3(toT.x, 0.0, toT.z);
            if (dir.lengthSqr() > 1e-4) {
                dashEnd = computeSafeDashEnd(sp, sl, dir.normalize(), Math.min(8.5, dist));
            }
        } else {
            dashEnd = computeSafeDashEnd(sp, sl, flat, 5.0);
            haloPos = dashEnd.add(0.0, 1.10, 0.0).add(flat.scale(2.0));
        }

        sp.setDeltaMovement(flat.x * 0.45, 0.04, flat.z * 0.45);
        sp.hurtMarked = true;

        // 1 vòng ấn Sacred Arts nhị nguyên mỏng sau lưng + Vòng hào quang Nhật Thực bao quanh mục tiêu!
        ModNetworking.sendKiritoSkillVfxNearby(sl, dashStart, new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_MAGIC_CIRCLE, KiritoSkillVfxPayload.CIRCLE_STARBURST_BACK,
                dashStart.x, dashStart.y + 1.05, dashStart.z, sp.getYRot(), 0.0F,
                KiritoSkillVfxPayload.STYLE_NIGHT_SKY, KiritoSkillVfxPayload.STYLE_BLUE_ROSE));
        ModNetworking.sendKiritoSkillVfxNearby(sl, haloPos, new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_MAGIC_CIRCLE, KiritoSkillVfxPayload.CIRCLE_ECLIPSE_HALO,
                haloPos.x, haloPos.y, haloPos.z, sp.getYRot(), 0.0F,
                KiritoSkillVfxPayload.STYLE_NIGHT_SKY, KiritoSkillVfxPayload.STYLE_BLUE_ROSE));

        sl.playSound(null, sp.getX(), sp.getY() + 1.1, sp.getZ(),
                SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 0.55F, 1.65F);
        sl.playSound(null, sp.getX(), sp.getY() + 1.1, sp.getZ(),
                ModSounds.KATANA_DRAW, SoundSource.PLAYERS, 1.05F, 1.45F);
        sp.displayClientMessage(Component.literal("§6✦ §e§lTHE ECLIPSE (NHẬT THỰC — 27 HITS) §b✦"), true);

        ACTIVE.put(sp.getUUID(), new ActiveSkill(sp.getUUID(), KiritoSkillVfxPayload.SKILL_THE_ECLIPSE,
                ECLIPSE_TOTAL_TICKS, ECLIPSE_HIT_TICKS, rStyle, lStyle, lockedTargetId, dashStart, dashEnd, 2));

        if (isNightSkyMain) {
            ModNetworking.sendNightSkySyncNearby(sl, sp.position(), new NightSkySyncPayload(
                    NightSkySyncPayload.EVENT_WEAPON_ART_2, sp.getId(),
                    (byte) NightSkyMoveType.THE_ECLIPSE.id, NightSkyMoveType.THE_ECLIPSE.baseDisplayTicks,
                    sp.getX(), sp.getY() + sp.getBbHeight() * 0.60, sp.getZ(), sp.getYRot()));
        } else {
            ModNetworking.sendBlueRoseSyncNearby(sl, sp.position(), new BlueRoseSyncPayload(
                    BlueRoseSyncPayload.EVENT_WEAPON_ART_2, sp.getId(),
                    (byte) BlueRoseMoveType.THE_ECLIPSE.id, BlueRoseMoveType.THE_ECLIPSE.baseDisplayTicks,
                    sp.getX(), sp.getY() + sp.getBbHeight() * 0.60, sp.getZ(), sp.getYRot()));
        }
        return true;
    }

    public static void triggerSonicLeapVfx(ServerPlayer sp, ServerLevel sl, ItemStack mainStack) {
        Vec3 flat = horizontalLook(sp);
        sp.setDeltaMovement(flat.x * 0.62, -0.16, flat.z * 0.62);
        sp.hurtMarked = true;
        byte rStyle = resolveBladeStyle(mainStack);
        byte lStyle = resolveBladeStyle(sp.getOffhandItem());
        ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_SONIC_LEAP, (byte) 55,
                sp.getX(), sp.getY(), sp.getZ(),
                sp.getYRot(), sp.getXRot(), rStyle, lStyle));
    }

    // =========================================================================
    // 7. SERVER TICK LOOP (ATTRIBUTES, ACTION BAR HUD, FREEZE, BLOOM, SKILLS)
    // =========================================================================

    public static void tickServer(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        boolean updateHudTick = (server.getTickCount() & 1) == 0;

        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            tickAbsorptionAndFlight(sp, now);
            syncPlayerAttributes(sp, now);
            if (updateHudTick && sp.isAlive() && !sp.isSpectator()) {
                updateActionBarCooldownHud(sp, now);
            }
        }

        // Duy trì đóng băng cứng / trói rễ / khựng Parry
        if (!INCAPACITATED.isEmpty()) {
            Iterator<Map.Entry<UUID, IncapacitateEntry>> it = INCAPACITATED.entrySet().iterator();
            while (it.hasNext()) {
                IncapacitateEntry entry = it.next().getValue();
                LivingEntity target = entry.ref.get();
                if (target == null || !target.isAlive() || target.level().getGameTime() > entry.untilTick) {
                    it.remove();
                    continue;
                }
                target.setDeltaMovement(0.0, Math.min(target.getDeltaMovement().y, 0.0), 0.0);
                target.hurtMarked = true;
                if (target instanceof Mob mob) {
                    mob.getNavigation().stop();
                }
                if (entry.iceFreeze) {
                    target.setTicksFrozen(Math.max(target.getTicksFrozen(), 140));
                }
            }
        }

        // Vụ nổ vỡ hoa hồng băng sau 1.5s (30 ticks) gây 2.5x AOE!
        if (!PENDING_SHATTERS.isEmpty()) {
            Iterator<PendingBloomShatter> sit = PENDING_SHATTERS.iterator();
            while (sit.hasNext()) {
                PendingBloomShatter ps = sit.next();
                ps.ticksRemaining--;
                if (ps.ticksRemaining > 0) {
                    // Phát sương băng là là mặt đất, đốm băng lấp lánh & cánh hoa hồng xanh bay xoáy khắp vườn hoa 10.5b!
                    if ((ps.ticksRemaining & 1) == 0) {
                        spawnBlueRoseGardenMistParticles(ps.level, ps.center, ps.radius, ps.ticksRemaining);
                    }
                    continue;
                }
                sit.remove();
                ServerPlayer sp = server.getPlayerList().getPlayer(ps.playerId);
                if (sp == null || !sp.isAlive()) {
                    continue;
                }
                AABB box = new AABB(ps.center.x - ps.radius, ps.center.y - 1.5, ps.center.z - ps.radius,
                        ps.center.x + ps.radius, ps.center.y + 3.2, ps.center.z + ps.radius);
                for (LivingEntity t : ps.level.getEntitiesOfClass(LivingEntity.class, box,
                        e -> e != sp && e.isAlive() && !e.isAlliedTo(sp))) {
                    if (t.distanceToSqr(ps.center) <= (ps.radius + 0.5) * (ps.radius + 0.5)) {
                        t.invulnerableTime = 0;
                        t.hurt(sp.damageSources().freeze(), ps.damage);
                        t.push(0.0, 0.28, 0.0);
                        t.hurtMarked = true;
                    }
                }
                ps.level.playSound(null, ps.center.x, ps.center.y + 1.0, ps.center.z,
                        SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.25F, 0.95F);
                ps.level.playSound(null, ps.center.x, ps.center.y + 1.0, ps.center.z,
                        SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.15F, 1.25F);
                ModNetworking.sendKiritoSkillVfxNearby(ps.level, ps.center, new KiritoSkillVfxPayload(
                        sp.getId(), KiritoSkillVfxPayload.SKILL_MAGIC_CIRCLE,
                        KiritoSkillVfxPayload.CIRCLE_BLUE_ROSE_SHATTER,
                        ps.center.x, ps.center.y + 0.12, ps.center.z, 0.0F, 0.0F, ps.style, ps.style));
            }
        }

        if ((server.getTickCount() & 63) == 0 && !FROST_STACKS.isEmpty()) {
            FROST_STACKS.entrySet().removeIf(e -> now > e.getValue().expireTick);
        }

        if (ACTIVE.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, ActiveSkill>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            ActiveSkill sk = it.next().getValue();
            ServerPlayer sp = server.getPlayerList().getPlayer(sk.playerId);
            if (sp == null || !sp.isAlive() || sp.isSpectator() || !(sp.level() instanceof ServerLevel sl)) {
                it.remove();
                continue;
            }
            if (!isKiritoTwinBlades(sp)) {
                it.remove();
                continue;
            }

            sk.elapsedTicks++;

            // Lao áp sát mượt theo đường cong easeOutQuart (Double Circular: 6 ticks 6.0b; Starburst / Eclipse: 2 ticks tới mục tiêu 8.5b)!
            if (sk.dashTicks > 0 && sk.elapsedTicks <= sk.dashTicks && sk.dashEnd.distanceToSqr(sk.dashStart) > 0.04) {
                float frac = SmoothAnimMath.easeOutQuart(sk.elapsedTicks / (float) sk.dashTicks);
                Vec3 nextPos = sk.dashStart.lerp(sk.dashEnd, frac);
                Vec3 stepVel = nextPos.subtract(sp.position());
                sp.teleportTo(nextPos.x, nextPos.y, nextPos.z);
                sp.setDeltaMovement(stepVel.x * 0.65, Math.max(0.02, stepVel.y * 0.35), stepVel.z * 0.65);
                sp.hurtMarked = true;
            }

            while (sk.nextHitIdx < sk.hitTicks.length && sk.elapsedTicks >= sk.hitTicks[sk.nextHitIdx]) {
                int hitNumber = sk.nextHitIdx + 1;
                sk.nextHitIdx++;
                if (sk.skillType == KiritoSkillVfxPayload.SKILL_STARBURST_STREAM) {
                    executeStarburstHit(sp, sl, sk, hitNumber);
                } else if (sk.skillType == KiritoSkillVfxPayload.SKILL_THE_ECLIPSE) {
                    executeEclipseHit(sp, sl, sk, hitNumber);
                } else {
                    executeDoubleCircularHit(sp, sl, sk, hitNumber);
                }
            }

            if (sk.elapsedTicks >= sk.totalTicks) {
                // Kết thúc Starburst Stream (hoặc Double Circular trúng địch) -> kích hoạt Ý Niệm 8s!
                // (The Eclipse đã tiêu hao Ý Niệm nên KHÔNG tự kích hoạt lại Ý Niệm!)
                if (sk.skillType == KiritoSkillVfxPayload.SKILL_STARBURST_STREAM
                        || (sk.skillType == KiritoSkillVfxPayload.SKILL_DOUBLE_CIRCULAR && sk.landedAnyHit)) {
                    activateIncarnation(sp, sl, sl.getGameTime());
                }
                it.remove();
            }
        }
    }

    /**
     * Hiển thị 1 lớp Action Bar HUD duy nhất, sắc nét, chống gửi trùng packet cùng tick
     * và dùng `MutableComponent` chuẩn `ChatFormatting` (0 mã `§`, 0 bóng tím/trắng đè chữ `[RMB]`)!
     */
    private static void updateActionBarCooldownHud(ServerPlayer sp, long now) {
        ItemStack main = sp.getMainHandItem();
        boolean isNightSky = main.is(ModItems.NIGHT_SKY_BLADE);
        boolean isBlueRose = main.is(ModItems.BLUE_ROSE_SWORD);
        PlayerBuffState st = PLAYER_BUFFS.get(sp.getUUID());
        if (!isNightSky && !isBlueRose) {
            if (st != null && st.showingKiritoHud) {
                st.showingKiritoHud = false;
                st.lastHudSignature = "";
                st.lastHudSentTick = now;
                sp.displayClientMessage(Component.empty(), true);
            }
            return;
        }
        if (ACTIVE.containsKey(sp.getUUID())) {
            return;
        }
        st = PLAYER_BUFFS.computeIfAbsent(sp.getUUID(), id -> new PlayerBuffState());
        if (now < st.bannerHoldUntilTick || now == st.lastHudSentTick) {
            return;
        }

        long cd1 = getSkillCooldownUntil(sp, isNightSky, false);
        long cd2 = getSkillCooldownUntil(sp, isNightSky, true);
        float rem1 = Math.max(0.0F, (cd1 - now) / 20.0F);
        float rem2 = Math.max(0.0F, (cd2 - now) / 20.0F);

        String rmbVal = rem1 > 0.05F ? String.format(Locale.ROOT, "%.1fs", rem1) : "Sẵn sàng";
        String rVal   = rem2 > 0.05F ? String.format(Locale.ROOT, "%.1fs", rem2) : "Sẵn sàng";
        String incVal = (now <= st.incarnationUntilTick)
                ? String.format(Locale.ROOT, "%.1fs", (st.incarnationUntilTick - now) / 20.0F) : "";
        int absPts    = (isHoldingNightSkyAnywhere(sp) || now <= st.wingFlightUntilTick) ? st.absorptionPoints : 0;
        int absStacks = absPts / 10;
        int effTier   = getEffectiveAbsorptionTier(sp, now);
        String flyVal = "";
        if (now <= st.wingFlightUntilTick) {
            long remSec = Math.max(0L, (st.wingFlightUntilTick - now + 19L) / 20L);
            flyVal = String.format(Locale.ROOT, "%d:%02d", remSec / 60L, remSec % 60L);
        }
        String parVal = (now < st.parryCooldownUntilTick)
                ? String.format(Locale.ROOT, "%.1fs", (st.parryCooldownUntilTick - now) / 20.0F) : "";

        String sig = (isNightSky ? "N|" : "B|") + rmbVal + "|" + rVal + "|" + incVal
                + "|" + absPts + "|" + effTier + "|" + flyVal + "|" + parVal;
        if (sig.equals(st.lastHudSignature) && (now - st.lastHudSentTick) < 24L) {
            return;
        }
        st.lastHudSignature = sig;
        st.lastHudSentTick = now;
        st.showingKiritoHud = true;

        ChatFormatting rKeyColor = isNightSky ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.AQUA;
        MutableComponent msg = Component.empty()
                .append(Component.literal("[RMB] ").withStyle(ChatFormatting.WHITE))
                .append(Component.literal(rmbVal).withStyle(rem1 > 0.05F ? ChatFormatting.GOLD : ChatFormatting.GREEN))
                .append(Component.literal(" | ").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal("[R] ").withStyle(rKeyColor))
                .append(Component.literal(rVal).withStyle(rem2 > 0.05F ? ChatFormatting.GOLD : ChatFormatting.GREEN));

        if (isHoldingNightSkyAnywhere(sp) || !flyVal.isEmpty()) {
            ChatFormatting absColor = switch (effTier) {
                case 3 -> ChatFormatting.GOLD;
                case 2 -> ChatFormatting.LIGHT_PURPLE;
                case 1 -> ChatFormatting.AQUA;
                default -> ChatFormatting.GRAY;
            };
            msg.append(Component.literal(" | ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.literal("[Hấp Thụ: " + absPts + "% | Tầng " + absStacks + "]")
                            .withStyle(effTier >= 3 ? new ChatFormatting[]{absColor, ChatFormatting.BOLD}
                                    : new ChatFormatting[]{absColor}));
        }
        if (!flyVal.isEmpty()) {
            msg.append(Component.literal(" | ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.literal("✦ Bay " + flyVal)
                            .withStyle(st.flightLockedTier >= 2 ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.AQUA));
        }
        if (!incVal.isEmpty()) {
            msg.append(Component.literal(" | ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.literal("✦ Ý Niệm ").withStyle(ChatFormatting.GOLD))
                    .append(Component.literal(incVal).withStyle(ChatFormatting.WHITE));
            if (isKiritoTwinBlades(sp)) {
                msg.append(Component.literal(" [Shift+R]").withStyle(ChatFormatting.YELLOW));
            }
        }
        if (!parVal.isEmpty()) {
            msg.append(Component.literal(" | ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.literal("Parry " + parVal).withStyle(ChatFormatting.GRAY));
        }
        sp.displayClientMessage(msg, true);
    }

    private static void tickAbsorptionAndFlight(ServerPlayer sp, long now) {
        PlayerBuffState st = PLAYER_BUFFS.get(sp.getUUID());
        if (st == null) {
            return;
        }
        if (!(sp.level() instanceof ServerLevel sl)) {
            return;
        }

        // 1. Quản lý hết hạn Bay Cánh Song Kiếm 5 phút (`bt5`)
        if (st.wingFlightUntilTick > 0L) {
            if (!sp.isAlive() || sp.isSpectator() || now > st.wingFlightUntilTick) {
                endDualWingFlight(sp, sl, st, now, false);
            } else {
                if (st.grantedFlightAbility && !sp.getAbilities().mayfly && !sp.isCreative() && !sp.isSpectator()
                        && !com.abyssalrpg.structure.WezaemonArenaManager.isPlayerEqualized(sp)) {
                    sp.getAbilities().mayfly = true;
                    sp.onUpdateAbilities();
                }
                // Đồng bộ lại định kỳ mỗi 40 ticks cho người chơi mới bước vào tầm nhìn
                if ((now % 40L) == 0L) {
                    broadcastWingFlightSync(sl, sp, st.wingFlightUntilTick - now, st.flightLockedTier);
                }
            }
        }

        // 2. Suy giảm chậm Hấp Thụ sau 20 giây (400 ticks) ngoài giao tranh
        if (st.absorptionPoints > 0 && (now - st.lastAbsorptionCombatTick) >= ABSORPTION_DECAY_DELAY_TICKS) {
            if ((now - st.lastAbsorptionDecayTick) >= ABSORPTION_DECAY_INTERVAL_TICKS) {
                st.lastAbsorptionDecayTick = now;
                st.absorptionPoints = Math.max(0, st.absorptionPoints - ABSORPTION_DECAY_AMOUNT);
                syncAbsorptionToClients(sp, now, false);
            }
        }

        // 3. Hồi máu thụ động liên tục theo Tier (Tier 1: +1.0 HP/s, Tier 2: +2.0 HP/s, Tier 3: +4.0 HP/s)
        int effTier = getEffectiveAbsorptionTier(sp, now);
        if (effTier > 0 && sp.isAlive() && !sp.isSpectator() && sp.getHealth() < sp.getMaxHealth()) {
            float hpPerTick = switch (effTier) {
                case 1 -> 1.0F / 20.0F;
                case 2 -> 2.0F / 20.0F;
                default -> 4.0F / 20.0F;
            };
            st.regenAccumulator += hpPerTick;
            if (st.regenAccumulator >= 0.5F) {
                float healAmt = st.regenAccumulator;
                st.regenAccumulator = 0.0F;
                sp.heal(healAmt);
            }
        } else {
            st.regenAccumulator = 0.0F;
        }

        // Đồng bộ trạng thái Hấp Thụ khi người chơi cất/rút kiếm hoặc thay đổi Tier
        syncAbsorptionToClients(sp, now, false);
    }

    private static void sendCooldownReminder(ServerPlayer sp, long now, ItemStack stack, boolean isNightSky) {
        PlayerBuffState st = PLAYER_BUFFS.computeIfAbsent(sp.getUUID(), id -> new PlayerBuffState());
        st.bannerHoldUntilTick = now;
        st.lastHudSignature = "";
        updateActionBarCooldownHud(sp, now);
    }

    private static void syncPlayerAttributes(ServerPlayer sp, long now) {
        boolean twinBlades = isKiritoTwinBlades(sp);
        setTransientModifier(sp, Attributes.ATTACK_SPEED, DUAL_BLADES_AS_MOD, twinBlades);
        boolean incarnation = twinBlades && isIncarnationActive(sp, now);
        setTransientModifier(sp, Attributes.MOVEMENT_SPEED, INCARNATION_MS_MOD, incarnation);

        int tier = getEffectiveAbsorptionTier(sp, now);
        AttributeModifier targetAtk = switch (tier) {
            case 1 -> ABSORB_ATK_T1;
            case 2 -> ABSORB_ATK_T2;
            case 3 -> ABSORB_ATK_T3;
            default -> null;
        };
        AttributeModifier targetArmor = switch (tier) {
            case 1 -> ABSORB_ARMOR_T1;
            case 2 -> ABSORB_ARMOR_T2;
            case 3 -> ABSORB_ARMOR_T3;
            default -> null;
        };
        syncLeveledTransientModifier(sp, Attributes.ATTACK_DAMAGE, ABSORB_ATK_ID, targetAtk);
        syncLeveledTransientModifier(sp, Attributes.ARMOR, ABSORB_ARMOR_ID, targetArmor);
        setTransientModifier(sp, Attributes.KNOCKBACK_RESISTANCE, ABSORB_KB_RES_T3, tier >= 3);
    }

    private static void syncLeveledTransientModifier(
            ServerPlayer sp,
            net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr,
            ResourceLocation id,
            @Nullable AttributeModifier desired) {
        AttributeInstance inst = sp.getAttribute(attr);
        if (inst == null) {
            return;
        }
        AttributeModifier existing = inst.getModifier(id);
        if (desired == null) {
            if (existing != null) {
                inst.removeModifier(id);
            }
            return;
        }
        if (existing != null && Math.abs(existing.amount() - desired.amount()) < 1e-6
                && existing.operation() == desired.operation()) {
            return;
        }
        if (existing != null) {
            inst.removeModifier(id);
        }
        inst.addTransientModifier(desired);
    }

    private static void setTransientModifier(ServerPlayer sp,
                                             net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr,
                                             AttributeModifier mod, boolean active) {
        AttributeInstance inst = sp.getAttribute(attr);
        if (inst == null) {
            return;
        }
        boolean has = inst.hasModifier(mod.id());
        if (active && !has) {
            inst.addTransientModifier(mod);
        } else if (!active && has) {
            inst.removeModifier(mod.id());
        }
    }

    private static void removeTransientModifier(ServerPlayer sp,
                                                net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr,
                                                ResourceLocation id) {
        AttributeInstance inst = sp.getAttribute(attr);
        if (inst != null && inst.hasModifier(id)) {
            inst.removeModifier(id);
        }
    }

    private static void executeDoubleCircularHit(ServerPlayer sp, ServerLevel sl, ActiveSkill sk, int hitNum) {
        long now = sl.getGameTime();
        double baseDmg = sp.getAttributeValue(Attributes.ATTACK_DAMAGE);
        boolean isNightSkyHit = (hitNum == 1);
        float mult = 1.20F; // 1.2x × 2 hits!
        float dmg = (float) (baseDmg * mult * (isNightSkyHit ? getMemoryDamageMultiplier(sp, now) : 1.0F));
        float pierce = isNightSkyHit ? NIGHT_SKY_BASE_PIERCE : 0.0F;
        double rad = 4.6;
        Vec3 flat = horizontalLook(sp);

        Vec3 center = sp.position().add(0.0, 1.0, 0.0);
        AABB box = new AABB(center.x - rad, center.y - 1.6, center.z - rad,
                center.x + rad, center.y + 2.2, center.z + rad);
        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != sp && e.isAlive() && !e.isAlliedTo(sp))) {
            if (target.distanceToSqr(sp) > (rad + 0.5) * (rad + 0.5)) {
                continue;
            }
            sk.landedAnyHit = true;
            dealPiercingHit(sp, target, dmg, pierce, 0);
            if (isNightSkyHit) {
                onNightSkyHit(sp, now);
            } else {
                onBlueRoseHit(sp, sl, target, now);
            }
            Vec3 away = target.position().subtract(sp.position());
            Vec3 dir = new Vec3(away.x, 0.0, away.z);
            dir = dir.lengthSqr() > 1e-4 ? dir.normalize() : flat;
            target.push(dir.x * 0.24, hitNum == 1 ? 0.28 : 0.38, dir.z * 0.24);
            target.hurtMarked = true;
        }

        if (hitNum == 1) {
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 1.32F);
        } else {
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 1.18F);
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85F, 1.65F);
            sp.getMainHandItem().hurtAndBreak(1, sp, EquipmentSlot.MAINHAND);
        }

        ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_DOUBLE_CIRCULAR, (byte) hitNum,
                sp.getX(), sp.getY() + 0.08, sp.getZ(),
                sp.getYRot(), sp.getXRot(), sk.rightStyle, sk.leftStyle));
    }

    private static void executeStarburstHit(ServerPlayer sp, ServerLevel sl, ActiveSkill sk, int hitNum) {
        long now = sl.getGameTime();
        double baseDmg = sp.getAttributeValue(Attributes.ATTACK_DAMAGE);
        Vec3 flat = horizontalLook(sp);
        boolean isHit16 = (hitNum == 16);
        boolean nightSkyBlade = (hitNum % 2 == 1) || isHit16;
        boolean blueRoseBlade = (hitNum % 2 == 0) || isHit16;

        // Xác định tâm lồng ánh sáng (Spatial Slash Lattice) bao quanh mục tiêu!
        Vec3 focalCenter = sp.position().add(0.0, 1.15, 0.0).add(flat.scale(2.2));
        if (sk.lockedTargetId != null) {
            Entity locked = sl.getEntity(sk.lockedTargetId);
            if (locked instanceof LivingEntity lt && lt.isAlive() && lt.distanceToSqr(sp) <= 49.0) {
                focalCenter = lt.position().add(0.0, lt.getBbHeight() * 0.55, 0.0);
                if (lt.distanceToSqr(sp) > 3.5) {
                    Vec3 step = lt.position().subtract(sp.position());
                    Vec3 dir = new Vec3(step.x, 0.0, step.z).normalize();
                    sp.setDeltaMovement(dir.x * 0.28, sp.getDeltaMovement().y * 0.3, dir.z * 0.28);
                    sp.hurtMarked = true;
                }
            }
        } else if (isHit16) {
            sp.setDeltaMovement(flat.x * 0.48, 0.04, flat.z * 0.48);
            sp.hurtMarked = true;
        }

        float mult = isHit16 ? 1.90F : 0.42F; // Hit 16 = 1.9x ST!
        float dmg = (float) (baseDmg * mult * (nightSkyBlade ? getMemoryDamageMultiplier(sp, now) : 1.0F));
        double reach = isHit16 ? 6.4 : 5.6;
        double sweepRad = isHit16 ? 5.0 : 4.2;

        Vec3 center = sp.position().add(0.0, 1.0, 0.0).add(flat.scale(isHit16 ? 2.2 : 1.8));
        AABB box = new AABB(center.x - sweepRad, center.y - 1.8, center.z - sweepRad,
                center.x + sweepRad, center.y + 2.4, center.z + sweepRad);

        boolean hitThisTick = false;
        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != sp && e.isAlive() && !e.isAlliedTo(sp))) {
            Vec3 toTarget = target.position().subtract(sp.position());
            Vec3 flatTo = new Vec3(toTarget.x, 0.0, toTarget.z);
            if (!isHit16 && flatTo.lengthSqr() > 1e-4 && flatTo.normalize().dot(flat) < -0.15) {
                continue;
            }
            if (target.distanceToSqr(sp) > (reach + 0.6) * (reach + 0.6)) {
                continue;
            }
            hitThisTick = true;
            sk.landedAnyHit = true;
            if (sk.lockedTargetId == null) {
                sk.lockedTargetId = target.getUUID();
                focalCenter = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
            }
            dealPiercingHit(sp, target, dmg, STARBURST_PIERCE, 0);
            if (nightSkyBlade) {
                onNightSkyHit(sp, now);
            }
            if (blueRoseBlade) {
                onBlueRoseHit(sp, sl, target, now);
            }
            if (isHit16) {
                Vec3 dir = flatTo.lengthSqr() > 1e-4 ? flatTo.normalize() : flat;
                target.push(dir.x * 0.98, 0.38, dir.z * 0.98);
            } else {
                target.setDeltaMovement(flat.x * 0.06, Math.min(target.getDeltaMovement().y, 0.05), flat.z * 0.06);
            }
            target.hurtMarked = true;
        }

        if (isHit16) {
            if (hitThisTick) {
                sendHitStop(sl, sp, (byte) 2);
            }
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.90F, 1.32F);
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.95F, 1.50F);
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.10F, 1.15F);
            sp.getMainHandItem().hurtAndBreak(2, sp, EquipmentSlot.MAINHAND);
            sp.displayClientMessage(Component.literal("§5✦ §b§lSTARBURST STREAM — 16 HITS!! §5✦"), true);
        } else {
            float pitch = 1.06F + (hitNum - 1) * 0.055F;
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.80F, pitch);
            String accent = (hitNum % 2 == 1) ? "§5" : "§b";
            sp.displayClientMessage(Component.literal(
                    accent + "✦ §fSTARBURST STREAM §7— " + accent + "§l" + hitNum + " §fHITS " + accent + "✦"), true);
        }

        // Gửi tâm lồng ánh sáng (focalCenter) để Spatial Slash Lattice đan quanh mục tiêu và nổ tung ở Nhát 16!
        ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_STARBURST_STREAM, (byte) hitNum,
                focalCenter.x, focalCenter.y, focalCenter.z,
                sp.getYRot(), sp.getXRot(), sk.rightStyle, sk.leftStyle));
    }

    /**
     * Thực thi 27 liên trảm cực tốc của **The Eclipse (`Nhật Thực`)**:
     * - Nhát 1–26: `0.35x` sát thương/hit xuyên `60%` giáp, reset `invulnerableTime = 0`.
     * - Nhát 27 (Đòn Bổ Chéo Kép): `2.2x` sát thương xuyên `60%` giáp + Hitstop `4 ticks` + vỡ tan hào quang Nhật Thực!
     */
    private static void executeEclipseHit(ServerPlayer sp, ServerLevel sl, ActiveSkill sk, int hitNum) {
        long now = sl.getGameTime();
        double baseDmg = sp.getAttributeValue(Attributes.ATTACK_DAMAGE);
        Vec3 flat = horizontalLook(sp);
        boolean isHit27 = (hitNum == 27);
        boolean nightSkyBlade = (hitNum % 2 == 1) || isHit27;
        boolean blueRoseBlade = (hitNum % 2 == 0) || isHit27;

        Vec3 focalCenter = sp.position().add(0.0, 1.15, 0.0).add(flat.scale(2.2));
        if (sk.lockedTargetId != null) {
            Entity locked = sl.getEntity(sk.lockedTargetId);
            if (locked instanceof LivingEntity lt && lt.isAlive() && lt.distanceToSqr(sp) <= 56.0) {
                focalCenter = lt.position().add(0.0, lt.getBbHeight() * 0.55, 0.0);
                if (lt.distanceToSqr(sp) > 3.2) {
                    Vec3 step = lt.position().subtract(sp.position());
                    Vec3 dir = new Vec3(step.x, 0.0, step.z).normalize();
                    sp.setDeltaMovement(dir.x * 0.34, sp.getDeltaMovement().y * 0.25, dir.z * 0.34);
                    sp.hurtMarked = true;
                }
            }
        } else if (isHit27) {
            sp.setDeltaMovement(flat.x * 0.56, 0.06, flat.z * 0.56);
            sp.hurtMarked = true;
        }

        float mult = isHit27 ? 2.20F : 0.35F; // Hit 1..26 = 0.35x | Hit 27 Double Cross Cleave = 2.2x!
        float dmg = (float) (baseDmg * mult * (nightSkyBlade ? getMemoryDamageMultiplier(sp, now) : 1.0F));
        double reach = isHit27 ? 6.8 : 5.8;
        double sweepRad = isHit27 ? 5.4 : 4.4;

        Vec3 center = sp.position().add(0.0, 1.0, 0.0).add(flat.scale(isHit27 ? 2.2 : 1.8));
        AABB box = new AABB(center.x - sweepRad, center.y - 1.8, center.z - sweepRad,
                center.x + sweepRad, center.y + 2.5, center.z + sweepRad);

        boolean hitThisTick = false;
        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != sp && e.isAlive() && !e.isAlliedTo(sp))) {
            Vec3 toTarget = target.position().subtract(sp.position());
            Vec3 flatTo = new Vec3(toTarget.x, 0.0, toTarget.z);
            if (!isHit27 && flatTo.lengthSqr() > 1e-4 && flatTo.normalize().dot(flat) < -0.20) {
                continue;
            }
            if (target.distanceToSqr(sp) > (reach + 0.6) * (reach + 0.6)) {
                continue;
            }
            hitThisTick = true;
            sk.landedAnyHit = true;
            if (sk.lockedTargetId == null) {
                sk.lockedTargetId = target.getUUID();
                focalCenter = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
            }
            dealPiercingHit(sp, target, dmg, ECLIPSE_PIERCE, 0);
            if (nightSkyBlade) {
                onNightSkyHit(sp, now);
            }
            if (blueRoseBlade) {
                onBlueRoseHit(sp, sl, target, now);
            }
            if (isHit27) {
                Vec3 dir = flatTo.lengthSqr() > 1e-4 ? flatTo.normalize() : flat;
                target.push(dir.x * 1.15, 0.42, dir.z * 1.15);
            } else {
                target.setDeltaMovement(flat.x * 0.05, Math.min(target.getDeltaMovement().y, 0.04), flat.z * 0.05);
            }
            target.hurtMarked = true;
        }

        if (isHit27) {
            if (hitThisTick) {
                sendHitStop(sl, sp, (byte) 2);
            }
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 1.05F, 1.25F);
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.05F, 1.45F);
            sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.15F, 1.10F);
            sp.getMainHandItem().hurtAndBreak(2, sp, EquipmentSlot.MAINHAND);
            sp.displayClientMessage(Component.literal("§6✦ §e§lTHE ECLIPSE — 27 HITS!! §b✦"), true);
        } else {
            if ((hitNum & 1) == 1) {
                float pitch = 1.15F + Math.min(0.80F, (hitNum - 1) * 0.032F);
                sl.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                        SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.72F, pitch);
            }
            String accent = (hitNum % 2 == 1) ? "§6" : "§b";
            sp.displayClientMessage(Component.literal(
                    accent + "✦ §fTHE ECLIPSE §7— " + accent + "§l" + hitNum + " §fHITS " + accent + "✦"), true);
        }

        ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_THE_ECLIPSE, (byte) hitNum,
                focalCenter.x, focalCenter.y, focalCenter.z,
                sp.getYRot(), sp.getXRot(), sk.rightStyle, sk.leftStyle));
    }

    // =========================================================================
    // 8. SHARED UTILITIES
    // =========================================================================

    public static void dealPiercingHit(ServerPlayer sp, LivingEntity target, float dmg, float pierce, int resetInvuln) {
        if (target == null || !target.isAlive() || dmg <= 0.0F) {
            return;
        }
        target.invulnerableTime = resetInvuln;
        Float prev = ACTIVE_PIERCE.get();
        ACTIVE_PIERCE.set(pierce);
        try {
            target.hurt(sp.damageSources().playerAttack(sp), dmg);
        } finally {
            if (prev == null) ACTIVE_PIERCE.remove();
            else ACTIVE_PIERCE.set(prev);
        }
    }

    public static void sendHitStop(ServerLevel sl, ServerPlayer sp, byte ticks) {
        ModNetworking.sendKiritoSkillVfxNearby(sl, sp.position(), new KiritoSkillVfxPayload(
                sp.getId(), KiritoSkillVfxPayload.SKILL_HITSTOP, ticks,
                sp.getX(), sp.getY(), sp.getZ(), 0.0F, 0.0F, (byte) 0, (byte) 0));
    }

    private static void unsheatheIfNeeded(ServerPlayer sp, ServerLevel sl, ItemStack stack, boolean isNightSky) {
        if (isNightSky && NightSkyBladeItem.isSheathed(stack)) {
            NightSkyBladeItem.setSheathed(stack, false);
        } else if (!isNightSky && BlueRoseSwordItem.isSheathed(stack)) {
            BlueRoseSwordItem.setSheathed(stack, false);
        }
    }

    @Nullable
    private static LivingEntity findNearestFrontTarget(ServerPlayer sp, ServerLevel sl, Vec3 flat,
                                                       double maxRange, double minDot) {
        AABB box = sp.getBoundingBox().inflate(maxRange, 3.0, maxRange);
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, box,
                ent -> ent != sp && ent.isAlive() && !ent.isAlliedTo(sp))) {
            double dSq = e.distanceToSqr(sp);
            if (dSq > maxRange * maxRange) {
                continue;
            }
            Vec3 toE = e.position().subtract(sp.position());
            Vec3 f = new Vec3(toE.x, 0.0, toE.z);
            double dot = f.lengthSqr() > 1e-4 ? f.normalize().dot(flat) : 1.0;
            if (dot < minDot) {
                continue;
            }
            double score = dSq * (1.5 - dot);
            if (score < bestScore) {
                bestScore = score;
                best = e;
            }
        }
        return best;
    }

    private static Vec3 computeSafeDashEnd(ServerPlayer sp, ServerLevel sl, Vec3 dirFlat, double distance) {
        Vec3 eye = sp.position().add(0.0, 0.9, 0.0);
        Vec3 goal = eye.add(dirFlat.scale(distance));
        BlockHitResult hit = sl.clip(new ClipContext(eye, goal, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
        double actualDist = (hit.getType() == HitResult.Type.BLOCK)
                ? Math.max(0.0, hit.getLocation().distanceTo(eye) - 0.65)
                : distance;
        Vec3 dest = sp.position().add(dirFlat.scale(actualDist));
        BlockPos feet = BlockPos.containing(dest.x, dest.y, dest.z);
        if (!sl.getBlockState(feet).getCollisionShape(sl, feet).isEmpty()
                && sl.getBlockState(feet.above()).getCollisionShape(sl, feet.above()).isEmpty()) {
            dest = new Vec3(dest.x, feet.getY() + 1.02, dest.z);
        }
        return dest;
    }

    private static Vec3 horizontalLook(ServerPlayer sp) {
        Vec3 look = sp.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0, look.z);
        if (flat.lengthSqr() < 1e-4) {
            float yr = sp.getYRot() * Mth.DEG_TO_RAD;
            return new Vec3(-Mth.sin(yr), 0.0, Mth.cos(yr));
        }
        return flat.normalize();
    }
}
