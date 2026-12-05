package com.abyssalrpg.entity.mythic;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.combat.KatanaCombatHandler;
import com.abyssalrpg.config.LeviathanConfig;
import com.abyssalrpg.entity.mythic.leviathan.LeviathanAttackTiming;
import com.abyssalrpg.entity.mythic.leviathan.LeviathanSkillGoals;
import com.abyssalrpg.network.LeviathanVfxPayload;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.registry.ModSounds;
import com.abyssalrpg.util.SmoothAnimMath;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * BOSS LEVIATHAN v3 — Thủy Quái Biển Sâu Thần Thoại (GeckoLib 4.8.3, 2.5x Colossal + Phase 2 Cuồng Bạo).
 *
 * Kiến trúc hoàn chỉnh:
 * - I. Dáng đứng lơ lửng biển sâu (`leviathan_combat_idle` 2.80s, cao 1.5–2.0b), dáng ngủ (`leviathan_sleep` 4.00s, giảm sáng 25%),
 *      bơi sóng ngang (`leviathan_swim_walk` 1.40s), xung kích ngư lôi (`leviathan_torpedo_dash` 0.75s) & lặn đáy sâu (`leviathan_abyssal_dive` 1.30s).
 * - II. Combo Đánh Thường 5 Nhịp (tầm 2.5x, aim thẳng người chơi, lan mục tiêu, giãn nhịp 3.0s / 60t, túi xoay vòng không lặp):
 *      Hit 1 Thủy Quái Phệ, Hit 2 Hoành Tảo Vây Đao, Hit 3 Toàn Phong Ngư Lôi (360° barrel roll),
 *      Hit 4 Cự Vĩ Quét Sóng (200°), Hit 5 Hải Vương Trấn Áp.
 * - III. 8 Kỹ Năng Đặc Biệt (vòng phép 2D kiểu Fairy Tail xanh biển sâu - cam vàng, giãn nhịp 8.0s / 160t):
 *      Thủy Long Hống (38b UV-Scrolling), Thủy Ngục Áp Suất (15b + Slowness IV + gai san hô),
 *      Mưa Ngư Lôi Thủy Nhiệt (7 vòng trời + 7 lao + vệt sôi), Đại Hồng Thủy Xung Kích (3 sóng 32b),
 *      Vòng Xoáy Biển Sâu (hút tâm + cắn chí mạng), Pháo Đài Gầm Thét (3 sóng âm 24b phá đạn + stun 1.2s),
 *      Thủy Lôi Độn Thổ (lặn + vòng đỏ đuổi + vọt -85°), Thịnh Nộ Của Biển Cả (cột 10b + 6 chém ánh sáng).
 * - IV. 3 Thế Đỡ Đòn & Phản Công:
 *      Giáp Vảy Áp Suất (-80% ST, phản 40% x 3 gai nước sôi + đẩy 5b),
 *      Vây Đao Gạt Kiếm (35% Parry cận chiến -> nối Hit 1 nhanh +50%),
 *      Sóng Ngầm Thoát Thân (mất >15% HP/2.0s -> đẩy 8b + lướt ngang 10b -> quật ngay Hit 4).
 * - V. Nội tại Thủy Quái (`isInWater() || isInWaterOrRain()`): +30% tốc độ di chuyển & -20% hồi chiêu kỹ năng hệ Thủy!
 */
public class LeviathanBossEntity extends AbstractGeoMythicBoss {
    // --- Kích thước đồng bộ 1 chỗ duy nhất cho EntityType, Renderer, tầm đòn & VFX ---
    public static final float SCALE = 2.5f;
    public static final float BASE_RENDER_SCALE = 1.12f;
    public static final float BASE_WIDTH = 3.2f;
    public static final float BASE_HEIGHT = 2.6f;
    public static final float BASE_EYE_HEIGHT = 2.6f * 0.65f;

    // --- Bảng màu hiệu ứng đồng bộ 100% model (#00D4FF xanh biển sâu & #FF9900 cam vàng thủy nhiệt) ---
    public static final int COLOR_DEEP_OCEAN = 0x00D4FF;
    public static final int COLOR_OCEAN_CYAN = 0x00D4FF;
    public static final int COLOR_EMBER_ORANGE = 0xFF9900;
    public static final int COLOR_GOLD_FLARE = 0xFFF4CC;
    public static final int COLOR_ENRAGED_CRIMSON = 0xFF4812;

    // --- EntityAttributeModifier IDs ---
    private static final ResourceLocation LEGACY_PHASE2_HEALTH_MOD_ID = AbyssalRpgMod.id("leviathan_phase2_health");
    private static final ResourceLocation PHASE2_ARMOR_MOD_ID = AbyssalRpgMod.id("leviathan_phase2_armor");
    private static final ResourceLocation PHASE2_DAMAGE_MOD_ID = AbyssalRpgMod.id("leviathan_phase2_damage");
    private static final ResourceLocation PHASE2_SPEED_MOD_ID = AbyssalRpgMod.id("leviathan_phase2_speed");
    private static final ResourceLocation PHASE2_FLY_SPEED_MOD_ID = AbyssalRpgMod.id("leviathan_phase2_fly_speed");
    private static final ResourceLocation AQUATIC_SPEED_MOD_ID = AbyssalRpgMod.id("leviathan_aquatic_speed");
    private static final ResourceLocation AQUATIC_FLY_SPEED_MOD_ID = AbyssalRpgMod.id("leviathan_aquatic_fly_speed");

    // --- 23 RawAnimation GeckoLib 4.8.3 đồng bộ 100% tên trong `leviathan.animation.json` ---
    private static final RawAnimation ANIM_COMBAT_IDLE = RawAnimation.begin().thenLoop("leviathan_combat_idle");
    private static final RawAnimation ANIM_SLEEP = RawAnimation.begin().thenLoop("leviathan_sleep");
    private static final RawAnimation ANIM_SWIM_WALK = RawAnimation.begin().thenLoop("leviathan_swim_walk");
    private static final RawAnimation ANIM_TORPEDO_DASH = RawAnimation.begin().thenLoop("leviathan_torpedo_dash");
    private static final RawAnimation ANIM_DEATH = RawAnimation.begin().thenPlayAndHold("leviathan_death");

    private static final RawAnimation ANIM_ABYSSAL_DIVE = RawAnimation.begin().thenPlay("leviathan_abyssal_dive");
    private static final RawAnimation ANIM_LUNGE_BITE = RawAnimation.begin().thenPlay("leviathan_lunge_bite");
    private static final RawAnimation ANIM_HYDRO_FIN_SLASH = RawAnimation.begin().thenPlay("leviathan_hydro_fin_slash");
    private static final RawAnimation ANIM_SPIRAL_BARREL_ROLL = RawAnimation.begin().thenPlay("leviathan_spiral_barrel_roll");
    private static final RawAnimation ANIM_TIDAL_TAIL_WHIP = RawAnimation.begin().thenPlay("leviathan_tidal_tail_whip");
    private static final RawAnimation ANIM_ABYSSAL_BODY_SLAM = RawAnimation.begin().thenPlay("leviathan_abyssal_body_slam");

    private static final RawAnimation ANIM_HYDRO_THERMAL_ROAR = RawAnimation.begin().thenPlay("leviathan_hydro_thermal_roar");
    private static final RawAnimation ANIM_ABYSSAL_PRESSURE_DOMAIN = RawAnimation.begin().thenPlay("leviathan_abyssal_pressure_domain");
    private static final RawAnimation ANIM_HYDRO_MAGMA_BARRAGE = RawAnimation.begin().thenPlay("leviathan_hydro_magma_barrage");
    private static final RawAnimation ANIM_TSUNAMI_SURGE = RawAnimation.begin().thenPlay("leviathan_tsunami_surge");
    private static final RawAnimation ANIM_MAELSTROM_VORTEX = RawAnimation.begin().thenPlay("leviathan_maelstrom_vortex");
    private static final RawAnimation ANIM_SONIC_PULSE = RawAnimation.begin().thenPlay("leviathan_sonic_pulse");
    private static final RawAnimation ANIM_SUBMERGED_AMBUSH = RawAnimation.begin().thenPlay("leviathan_submerged_ambush");
    private static final RawAnimation ANIM_CATACLYSM = RawAnimation.begin().thenPlay("leviathan_cataclysm");

    private static final RawAnimation ANIM_SCALE_AEGIS = RawAnimation.begin().thenPlay("leviathan_scale_aegis");
    private static final RawAnimation ANIM_HYDRO_FIN_PARRY = RawAnimation.begin().thenPlay("leviathan_hydro_fin_parry");
    private static final RawAnimation ANIM_RIPTIDE_SLIP = RawAnimation.begin().thenPlay("leviathan_riptide_slip");
    private static final RawAnimation ANIM_PHASE_CHANGE = RawAnimation.begin().thenPlay("leviathan_phase_change");

    // --- State Machine mới: 5 Combo + 8 Kỹ Năng Đặc Biệt + 3 Thế Đỡ Đòn & Phản Công + Hệ Thống ---
    public enum SkillState {
        IDLE(0),
        // II. 5-Hit Melee Combo
        LUNGE_BITE(1),
        HYDRO_FIN_SLASH(2),
        SPIRAL_BARREL_ROLL(3),
        TIDAL_TAIL_WHIP(4),
        ABYSSAL_BODY_SLAM(5),
        // III. 8 Signature Skills
        HYDRO_THERMAL_ROAR(6),
        ABYSSAL_PRESSURE_DOMAIN(7),
        HYDRO_MAGMA_BARRAGE(8),
        TSUNAMI_SURGE(9),
        MAELSTROM_VORTEX(10),
        DEEP_SEA_SONIC_PULSE(11),
        SUBMERGED_AMBUSH(12),
        LEVIATHAN_CATACLYSM(13),
        // IV. 3 Guard & Counter Mechanics
        ABYSSAL_SCALE_AEGIS(14),
        HYDRO_FIN_PARRY(15),
        RIPTIDE_SLIP_COUNTER(16),
        // V. System
        PHASE_CHANGE(17),
        DEATH(18);

        public final int id;
        SkillState(int id) { this.id = id; }

        public static SkillState byId(int id) {
            for (SkillState s : values()) {
                if (s.id == id) return s;
            }
            return IDLE;
        }
    }

    public static final SkillState[] ALL_MELEE_COMBO = {
            SkillState.LUNGE_BITE,
            SkillState.HYDRO_FIN_SLASH,
            SkillState.SPIRAL_BARREL_ROLL,
            SkillState.TIDAL_TAIL_WHIP,
            SkillState.ABYSSAL_BODY_SLAM
    };

    public static final SkillState[] ALL_MAGIC_SKILLS = {
            SkillState.HYDRO_THERMAL_ROAR,
            SkillState.ABYSSAL_PRESSURE_DOMAIN,
            SkillState.HYDRO_MAGMA_BARRAGE,
            SkillState.TSUNAMI_SURGE,
            SkillState.MAELSTROM_VORTEX,
            SkillState.DEEP_SEA_SONIC_PULSE,
            SkillState.SUBMERGED_AMBUSH,
            SkillState.LEVIATHAN_CATACLYSM
    };

    // --- DataTrackers ---
    private static final EntityDataAccessor<Integer> DATA_SKILL_STATE =
            SynchedEntityData.defineId(LeviathanBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_ACTION_ANIM_SPEED =
            SynchedEntityData.defineId(LeviathanBossEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<String> DATA_ACTION_ANIM_KEY =
            SynchedEntityData.defineId(LeviathanBossEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_ACTION_NONCE =
            SynchedEntityData.defineId(LeviathanBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SLEEPING =
            SynchedEntityData.defineId(LeviathanBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_TORPEDO_DASH =
            SynchedEntityData.defineId(LeviathanBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SUBMERGED =
            SynchedEntityData.defineId(LeviathanBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_HEAD_ANIM_LOCKED =
            SynchedEntityData.defineId(LeviathanBossEntity.class, EntityDataSerializers.BOOLEAN);

    public static final int DEFAULT_PHASE_TRANSITION_TICKS = 90;
    public static final int CUSTOM_DEATH_DURATION = 60;

    // --- Khoảng cách nhịp chiến đấu chuẩn Fel (Vật lý 3.0s / 60t, Skill phép 8.0s / 160t) ---
    public static final int MELEE_ATTACK_INTERVAL_TICKS = 60;
    public static final int MAGIC_SKILL_INTERVAL_TICKS = 160;

    private static volatile boolean debugLoggingEnabled = false;
    private volatile Vec3 clientMouthWorldPos = null;
    private volatile Vec3 clientTailTipWorldPos = null;

    // Client-side action controller sync
    private int lastClientActionNonce = -1;
    private boolean clientActionWasActive = false;

    // --- Cooldowns & Túi xoay vòng không lặp ---
    private final Map<SkillState, Integer> skillCooldowns = new EnumMap<>(SkillState.class);
    private final List<SkillState> remainingMeleeBag = new ArrayList<>();
    private final Set<SkillState> usedMeleeInCycle = EnumSet.noneOf(SkillState.class);
    private SkillState lastMeleeSkill = SkillState.IDLE;

    private final List<SkillState> remainingMagicBag = new ArrayList<>();
    private final Set<SkillState> usedMagicInCycle = EnumSet.noneOf(SkillState.class);
    private SkillState lastMagicSkill = SkillState.IDLE;

    private int globalSkillRestTicks = 18;
    private int meleeCooldownTicks = 28;
    private int magicCooldownTicks = 96;
    private int activeSkillWatchdogTicks = 0;

    // --- 3 Thế Đỡ Đòn & Phản Công ---
    private int consecutiveCloseHits = 0;
    private long lastCloseHitTick = -100L;
    private int scaleAegisCooldownTicks = 0;
    private int scaleAegisReflectDebounce = 0;
    private int hydroFinParryCooldownTicks = 0;
    private int riptideSlipCooldownTicks = 0;
    private boolean pendingHydroFinParry = false;
    private boolean pendingRiptideSlip = false;
    private boolean pendingScaleAegis = false;
    private float nextLungeBiteSpeedOverride = 1.0f;
    @Nullable private UUID counterAttackerId = null;

    private record RecentDamage(long tick, float amount) {}
    private final Deque<RecentDamage> recentDamageWindow = new ArrayDeque<>();

    // --- Active World Effects (Sóng Đại Hồng Thủy 32b & Vệt Nước Sôi/Lửa Mưa Ngư Lôi) ---
    private static final class ActiveTsunamiWave {
        Vec3 pos;
        final Vec3 dir;
        final double maxDist;
        final float halfWidth;
        final float damage;
        double traveled = 0.0;
        final Set<UUID> hit = new HashSet<>();

        ActiveTsunamiWave(Vec3 start, Vec3 dir, double maxDist, float halfWidth, float damage) {
            this.pos = start;
            this.dir = dir;
            this.maxDist = maxDist;
            this.halfWidth = halfWidth;
            this.damage = damage;
        }
    }

    private static final class BoilingPatch {
        final Vec3 pos;
        final float radius;
        final float tickDamage;
        int ticksLeft;

        BoilingPatch(Vec3 pos, float radius, float tickDamage, int ticksLeft) {
            this.pos = pos;
            this.radius = radius;
            this.tickDamage = tickDamage;
            this.ticksLeft = ticksLeft;
        }
    }

    private final List<ActiveTsunamiWave> activeTsunamiWaves = new ArrayList<>();
    private final List<BoilingPatch> boilingPatches = new ArrayList<>();

    // --- Di chuyển, lơ lửng & trạng thái ngủ ngoài giao tranh ---
    private Vec3 homeAnchor = null;
    private Vec3 lastProgressPos = null;
    private int stuckTicks = 0;
    private float orbitAngle = 0f;
    private int outOfCombatTicks = 0;

    @SuppressWarnings("this-escape")
    public LeviathanBossEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level, BossEvent.BossBarColor.BLUE);
        this.setNoGravity(true);
        this.moveControl = new LeviathanMoveControl(this);
        this.transitionTotalTicks = DEFAULT_PHASE_TRANSITION_TICKS;
        for (SkillState s : SkillState.values()) {
            skillCooldowns.put(s, 0);
        }
        initializeBossHealth((float) LeviathanConfig.get().maxHealth);
    }

    public static boolean isDebugLoggingEnabled() {
        return debugLoggingEnabled || LeviathanConfig.get().debugRotationLogs;
    }

    public static void setDebugLoggingEnabled(boolean enabled) {
        debugLoggingEnabled = enabled;
    }

    public void smoothRotateToward(Vec3 direction, float baseMaxDegPerTick) {
        super.smoothRotateToward(direction, baseMaxDegPerTick, (float) LeviathanConfig.get().phase2TurnSpeedMultiplier);
    }

    // =========================================================================
    // GECKOLIB 4.8.3 SINGLE UNIFIED CONTROLLER ("main") — 0 XUNG ĐỘT BONE, KHỚP 100% SKILL STATE!
    // =========================================================================
    private static RawAnimation resolveStateAnimation(SkillState st) {
        return switch (st) {
            case LUNGE_BITE -> ANIM_LUNGE_BITE;
            case HYDRO_FIN_SLASH -> ANIM_HYDRO_FIN_SLASH;
            case SPIRAL_BARREL_ROLL -> ANIM_SPIRAL_BARREL_ROLL;
            case TIDAL_TAIL_WHIP -> ANIM_TIDAL_TAIL_WHIP;
            case ABYSSAL_BODY_SLAM -> ANIM_ABYSSAL_BODY_SLAM;
            case HYDRO_THERMAL_ROAR -> ANIM_HYDRO_THERMAL_ROAR;
            case ABYSSAL_PRESSURE_DOMAIN -> ANIM_ABYSSAL_PRESSURE_DOMAIN;
            case HYDRO_MAGMA_BARRAGE -> ANIM_HYDRO_MAGMA_BARRAGE;
            case TSUNAMI_SURGE -> ANIM_TSUNAMI_SURGE;
            case MAELSTROM_VORTEX -> ANIM_MAELSTROM_VORTEX;
            case DEEP_SEA_SONIC_PULSE -> ANIM_SONIC_PULSE;
            case SUBMERGED_AMBUSH -> ANIM_SUBMERGED_AMBUSH;
            case LEVIATHAN_CATACLYSM -> ANIM_CATACLYSM;
            case ABYSSAL_SCALE_AEGIS -> ANIM_SCALE_AEGIS;
            case HYDRO_FIN_PARRY -> ANIM_HYDRO_FIN_PARRY;
            case RIPTIDE_SLIP_COUNTER -> ANIM_RIPTIDE_SLIP;
            case PHASE_CHANGE -> ANIM_PHASE_CHANGE;
            case DEATH -> ANIM_DEATH;
            default -> ANIM_COMBAT_IDLE;
        };
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // Dùng DUY NHẤT 1 AnimationController ("main", transition = 3 ticks) chuyển pha mượt 60+ FPS!
        controllers.add(new AnimationController<>(this, "main", 3, state -> {
            if (!this.isAlive() || this.deathTime > 0 || getSkillState() == SkillState.DEATH) {
                return state.setAndContinue(ANIM_DEATH);
            }
            if (isTransitioningPhase()) {
                return state.setAndContinue(ANIM_PHASE_CHANGE);
            }
            SkillState st = getSkillState();
            if (st != SkillState.IDLE) {
                int nonce = getActionNonce();
                if (nonce != this.lastClientActionNonce) {
                    this.lastClientActionNonce = nonce;
                    this.clientActionWasActive = true;
                    state.getController().forceAnimationReset();
                }
                return state.setAndContinue(resolveStateAnimation(st));
            }
            this.clientActionWasActive = false;
            if (isLeviathanSleeping()) {
                return state.setAndContinue(ANIM_SLEEP);
            }
            if (isTorpedoDashing()) {
                return state.setAndContinue(ANIM_TORPEDO_DASH);
            }
            if (state.isMoving() || this.getDeltaMovement().horizontalDistanceSqr() > 0.0020) {
                return state.setAndContinue(ANIM_SWIM_WALK);
            }
            return state.setAndContinue(ANIM_COMBAT_IDLE);
        }).setAnimationSpeedHandler(anim ->
                (anim.getSkillState() != SkillState.IDLE && !anim.isTransitioningPhase())
                        ? (double) anim.getSyncedActionAnimSpeed()
                        : 1.0));
    }

    public void playActionAnim(String animKey) {
        playActionAnim(animKey, 1.0f);
    }

    public void playActionAnim(String animKey, float speed) {
        if (!this.level().isClientSide) {
            this.setSyncedActionAnimSpeed(speed);
            String safeKey = (animKey == null) ? "" : animKey;
            this.entityData.set(DATA_ACTION_ANIM_KEY, safeKey);
            this.entityData.set(DATA_ACTION_NONCE, this.entityData.get(DATA_ACTION_NONCE) + 1);
            this.activeSkillWatchdogTicks = 0;
        }
    }

    public void clearSyncedActionState() {
        setHeadAnimationLocked(false);
        setSubmerged(false);
        setTorpedoDashing(false);
        setSyncedActionAnimSpeed(1.0f);
        this.entityData.set(DATA_ACTION_ANIM_KEY, "");
        setSkillState(SkillState.IDLE);
        this.activeSkillWatchdogTicks = 0;
    }

    // =========================================================================
    // ACCESSORS, LOCATORS & SYNCHED DATA
    // =========================================================================
    public float getEffectiveScale() {
        return SCALE * LeviathanConfig.get().visualScaleMultiplier;
    }

    public float getTotalRenderScale() {
        return BASE_RENDER_SCALE * getEffectiveScale();
    }

    private double clientMouthX, clientMouthY, clientMouthZ;
    private boolean clientMouthValid = false, clientMouthDirty = false;
    private double clientTailX, clientTailY, clientTailZ;
    private boolean clientTailValid = false, clientTailDirty = false;
    private float clientTrackedYawDeg = 0.0f;
    private float clientTrackedPitchDeg = 0.0f;

    public void updateClientMouthWorldPos(double x, double y, double z) {
        this.clientMouthX = x;
        this.clientMouthY = y;
        this.clientMouthZ = z;
        this.clientMouthValid = true;
        this.clientMouthDirty = true;
    }

    public void updateClientTailWorldPos(double x, double y, double z) {
        this.clientTailX = x;
        this.clientTailY = y;
        this.clientTailZ = z;
        this.clientTailValid = true;
        this.clientTailDirty = true;
    }

    public void updateClientCapturedBones(@Nullable Vec3 mouthPos, @Nullable Vec3 tailPos) {
        if (mouthPos != null) updateClientMouthWorldPos(mouthPos.x, mouthPos.y, mouthPos.z);
        if (tailPos != null) updateClientTailWorldPos(tailPos.x, tailPos.y, tailPos.z);
    }

    public void stepClientHeadTracking(float targetYawDeg, float targetPitchDeg, boolean locked, float dtSec) {
        stepClientHeadTrackWeight(locked, dtSec);
        float goalYaw = locked ? 0.0f : targetYawDeg;
        float goalPitch = locked ? 0.0f : targetPitchDeg;
        this.clientTrackedYawDeg = SmoothAnimMath.expDampAngle(this.clientTrackedYawDeg, goalYaw, 10.0f, dtSec);
        this.clientTrackedPitchDeg = SmoothAnimMath.expDamp(this.clientTrackedPitchDeg, goalPitch, 10.0f, dtSec);
    }

    public float getClientTrackedYawDeg() { return this.clientTrackedYawDeg; }
    public float getClientTrackedPitchDeg() { return this.clientTrackedPitchDeg; }

    public Vec3 getBodyForwardHorizontal() {
        double rad = this.yBodyRot * Mth.DEG_TO_RAD;
        return new Vec3(-Math.sin(rad), 0.0, Math.cos(rad)).normalize();
    }

    public Vec3 getMouthWorldPosition() {
        if (this.level().isClientSide && this.clientMouthValid) {
            if (this.clientMouthDirty || this.clientMouthWorldPos == null) {
                this.clientMouthWorldPos = new Vec3(this.clientMouthX, this.clientMouthY, this.clientMouthZ);
                this.clientMouthDirty = false;
            }
            return this.clientMouthWorldPos;
        }
        float total = getTotalRenderScale();
        double blocksPerPx = total / 16.0;
        double forwardBlocks = 51.3 * blocksPerPx;
        double heightBlocks = 23.9 * blocksPerPx;
        float yawRad = this.yHeadRot * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yawRad);
        double fz = Mth.cos(yawRad);
        return new Vec3(this.getX() + fx * forwardBlocks, this.getY() + heightBlocks, this.getZ() + fz * forwardBlocks);
    }

    public Vec3 getTailTipWorldPosition() {
        if (this.level().isClientSide && this.clientTailValid) {
            if (this.clientTailDirty || this.clientTailTipWorldPos == null) {
                this.clientTailTipWorldPos = new Vec3(this.clientTailX, this.clientTailY, this.clientTailZ);
                this.clientTailDirty = false;
            }
            return this.clientTailTipWorldPos;
        }
        float total = getTotalRenderScale();
        double blocksPerPx = total / 16.0;
        double backBlocks = 125.2 * blocksPerPx;
        double heightBlocks = 26.5 * blocksPerPx;
        float yawRad = this.yBodyRot * Mth.DEG_TO_RAD;
        double bx = Mth.sin(yawRad);
        double bz = -Mth.cos(yawRad);
        return new Vec3(this.getX() + bx * backBlocks, this.getY() + heightBlocks, this.getZ() + bz * backBlocks);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SKILL_STATE, SkillState.IDLE.id);
        builder.define(DATA_ACTION_ANIM_SPEED, 1.0f);
        builder.define(DATA_ACTION_ANIM_KEY, "");
        builder.define(DATA_ACTION_NONCE, 0);
        builder.define(DATA_SLEEPING, false);
        builder.define(DATA_TORPEDO_DASH, false);
        builder.define(DATA_SUBMERGED, false);
        builder.define(DATA_HEAD_ANIM_LOCKED, false);
    }

    public float getSyncedActionAnimSpeed() {
        return Mth.clamp(this.entityData.get(DATA_ACTION_ANIM_SPEED), 0.5f, 2.5f);
    }

    public void setSyncedActionAnimSpeed(float speed) {
        this.entityData.set(DATA_ACTION_ANIM_SPEED, Mth.clamp(speed, 0.5f, 2.5f));
    }

    public String getActionAnimKey() { return this.entityData.get(DATA_ACTION_ANIM_KEY); }
    public int getActionNonce() { return this.entityData.get(DATA_ACTION_NONCE); }

    public SkillState getSkillState() { return SkillState.byId(this.entityData.get(DATA_SKILL_STATE)); }
    public void setSkillState(SkillState state) { this.entityData.set(DATA_SKILL_STATE, state.id); }

    public boolean isLeviathanSleeping() { return this.entityData.get(DATA_SLEEPING); }
    public void setLeviathanSleeping(boolean sleeping) { this.entityData.set(DATA_SLEEPING, sleeping); }

    public boolean isTorpedoDashing() { return this.entityData.get(DATA_TORPEDO_DASH); }
    public void setTorpedoDashing(boolean dashing) { this.entityData.set(DATA_TORPEDO_DASH, dashing); }

    public boolean isSubmerged() { return this.entityData.get(DATA_SUBMERGED); }
    public void setSubmerged(boolean submerged) { this.entityData.set(DATA_SUBMERGED, submerged); }

    public void setHeadAnimationLocked(boolean locked) { this.entityData.set(DATA_HEAD_ANIM_LOCKED, locked); }

    public boolean isAquaticBoostActive() {
        return this.isInWater() || this.isInWaterOrRain();
    }

    public boolean isBlazingEmissive() {
        SkillState st = getSkillState();
        return isTorpedoDashing()
                || isEnragedVisual()
                || isTransitioningPhase()
                || st == SkillState.HYDRO_THERMAL_ROAR
                || st == SkillState.LEVIATHAN_CATACLYSM
                || st == SkillState.SPIRAL_BARREL_ROLL
                || st == SkillState.ABYSSAL_SCALE_AEGIS;
    }

    @Override
    public boolean isTransitioningPhase() {
        return super.isTransitioningPhase() || getSkillState() == SkillState.PHASE_CHANGE;
    }

    public boolean isHeadLockedByAnimation() {
        if (!this.isAlive() || this.deathTime > 0 || this.isSpawningIn()
                || this.isTransitioningPhase() || isLeviathanSleeping() || isSubmerged()) {
            return true;
        }
        if (this.entityData.get(DATA_HEAD_ANIM_LOCKED)) {
            return true;
        }
        return getSkillState() != SkillState.IDLE;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        double eff = getEffectiveScale();
        return this.getBoundingBox().inflate(14.0 * eff, 7.0 * eff, 14.0 * eff);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        LeviathanPathNavigation nav = new LeviathanPathNavigation(this, level);
        nav.setCanOpenDoors(false);
        nav.setCanFloat(true);
        nav.setCanPassDoors(false);
        nav.setMaxVisitedNodesMultiplier(4.0f);
        return nav;
    }

    @Override
    protected int getDefaultSpawnEggFloor() {
        return 15;
    }

    @Override
    public float getColossalScale(int floor) {
        return 1.0f;
    }

    @Override
    protected Component getStandaloneBossTitle() {
        if (isEnragedVisual() || this.phase >= 2) {
            return Component.literal("🔥 LEVIATHAN — CUỒNG BẠO VỰC SÂU 🔥")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
        }
        return Component.literal("🔱 LEVIATHAN — Abyssal Deep-Sea Titan 🔱")
                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
    }

    public static AttributeSupplier.Builder createBossAttributes() {
        LeviathanConfig cfg = LeviathanConfig.get();
        return createBaseBossAttributes()
                .add(Attributes.MAX_HEALTH, Math.min(VANILLA_SAFE_MAX_HEALTH_ATTR, cfg.maxHealth))
                .add(Attributes.ATTACK_DAMAGE, cfg.meleeDamage)
                .add(Attributes.ARMOR, cfg.armor)
                .add(Attributes.ARMOR_TOUGHNESS, cfg.armorToughness)
                .add(Attributes.MOVEMENT_SPEED, cfg.baseMoveSpeed)
                .add(Attributes.FLYING_SPEED, cfg.baseMoveSpeed * 1.45)
                .add(Attributes.FOLLOW_RANGE, cfg.detectionRadius)
                .add(Attributes.STEP_HEIGHT, cfg.stepHeight)
                .add(Attributes.KNOCKBACK_RESISTANCE, cfg.knockbackResistance);
    }

    private float computeTargetBossMaxHealth(boolean phase2) {
        LeviathanConfig cfg = LeviathanConfig.get();
        return (float) (phase2 ? (cfg.maxHealth * cfg.phase2StatMultiplier) : cfg.maxHealth);
    }

    @Override
    public void configureForFloor(int floor, BlockPos arenaCenter, boolean dungeonBoss) {
        super.configureForFloor(floor, arenaCenter, dungeonBoss);
        LeviathanConfig cfg = LeviathanConfig.get();
        setAttr(Attributes.MAX_HEALTH, Math.min(VANILLA_SAFE_MAX_HEALTH_ATTR, cfg.maxHealth));
        removeAttributeModifierIfPresent(Attributes.MAX_HEALTH, LEGACY_PHASE2_HEALTH_MOD_ID);
        setAttr(Attributes.ATTACK_DAMAGE, cfg.meleeDamage);
        setAttr(Attributes.ARMOR, cfg.armor);
        setAttr(Attributes.ARMOR_TOUGHNESS, cfg.armorToughness);
        setAttr(Attributes.KNOCKBACK_RESISTANCE, cfg.knockbackResistance);
        setAttr(Attributes.MOVEMENT_SPEED, cfg.baseMoveSpeed);
        setAttr(Attributes.FLYING_SPEED, cfg.baseMoveSpeed * 1.45);
        setAttr(Attributes.FOLLOW_RANGE, cfg.detectionRadius);
        setAttr(Attributes.STEP_HEIGHT, cfg.stepHeight);
        setAttr(Attributes.SCALE, 1.0);

        if (this.hasEnteredPhase2) {
            setBossMaxHealth(computeTargetBossMaxHealth(true));
            applyPhase2Modifiers();
            this.bossEvent.setColor(BossEvent.BossBarColor.RED);
        } else {
            initializeBossHealth(computeTargetBossMaxHealth(false));
            this.bossEvent.setColor(BossEvent.BossBarColor.BLUE);
        }

        float initYaw = wrapAngle(this.getYRot());
        this.entityData.set(DATA_LOCKED_YAW, initYaw);
        snapSyncPrevAngles();
    }

    // =========================================================================
    // ĐĂNG KÝ AI GOALS (TOÀN BỘ HỆ THỐNG MỚI TRONG LeviathanSkillGoals)
    // =========================================================================
    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new BossLockGoal(this));
        LeviathanSkillGoals.registerAll(this, this.goalSelector);
        this.goalSelector.addGoal(7, new SafeLookAtPlayerGoal(this, 64.0f));
        this.goalSelector.addGoal(8, new SafeRandomLookGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    // =========================================================================
    // HỆ THỐNG PHASE 2 CUỒNG BẠO & 3 THẾ ĐỠ ĐÒN / PHẢN CÔNG TRONG hurt()
    // =========================================================================
    private float getPhase2TriggerThreshold() {
        return Math.max(1.0f, this.getMaxHealth() * (float) LeviathanConfig.get().phase2TriggerHpRatio);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        if (source.is(DamageTypes.IN_WALL) || source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypeTags.IS_FALL)) {
            return false;
        }
        if (this.isSpawningIn() || this.isTransitioningPhase() || this.isSubmerged()) {
            return false;
        }

        // Thức giấc ngay lập tức nếu đang ngủ!
        if (this.isLeviathanSleeping()) {
            this.setLeviathanSleeping(false);
            this.outOfCombatTicks = 0;
        }

        LeviathanConfig cfg = LeviathanConfig.get();
        LivingEntity attacker = (source.getEntity() instanceof LivingEntity le) ? le : null;
        float rawIncoming = amount;

        // --- GUARD 1: GIÁP VẢY ÁP SUẤT (Abyssal Scale Aegis) ---
        // Giảm 80% sát thương nhận vào; phản gai nước sôi có debounce 14t chống phản liên hoàn!
        if (getSkillState() == SkillState.ABYSSAL_SCALE_AEGIS && this.level() instanceof ServerLevel sl) {
            amount = rawIncoming * (1.0f - cfg.scaleAegisDamageReduction);
            if (attacker != null && attacker.isAlive() && this.scaleAegisReflectDebounce <= 0) {
                this.scaleAegisReflectDebounce = 14;
                triggerScaleAegisCounterSpikes(sl, attacker, rawIncoming);
            }
        }

        // --- GUARD 2: VÂY ĐAO GẠT KIẾM (Hydro-Fin Parry) ---
        // Khi bị đánh liên tục >= 3 hit ở tầm gần (<= 12.5b) -> gạt chệch kiếm -> nối Hit 1 nhanh +50%!
        if (attacker != null && attacker.isAlive() && !source.is(DamageTypeTags.IS_PROJECTILE)
                && getSkillState() == SkillState.IDLE && this.level() instanceof ServerLevel sl) {
            double dist = this.distanceTo(attacker);
            if (dist <= 12.5) {
                long now = sl.getGameTime();
                if (now - this.lastCloseHitTick <= 50L) {
                    this.consecutiveCloseHits++;
                } else {
                    this.consecutiveCloseHits = 1;
                }
                this.lastCloseHitTick = now;

                boolean readyToAttackSoon = this.meleeCooldownTicks <= 12 || this.magicCooldownTicks <= 12;
                float effectiveParryChance = Math.min(0.24f, cfg.hydroFinParryChance);
                if (!readyToAttackSoon && this.consecutiveCloseHits >= 3 && this.hydroFinParryCooldownTicks <= 0
                        && this.random.nextFloat() < effectiveParryChance) {
                    this.consecutiveCloseHits = 0;
                    this.hydroFinParryCooldownTicks = Math.max(160, cfg.hydroFinParryCooldown);
                    this.pendingHydroFinParry = true;
                    this.counterAttackerId = attacker.getUUID();

                    Vec3 mid = this.position().add(0, 2.2, 0).lerp(attacker.position().add(0, 1.1, 0), 0.55);
                    Vec3 dir = attacker.position().subtract(this.position());
                    ModNetworking.sendLeviathanVfxNearby(sl, LeviathanVfxPayload.KIND_PARRY_CLANG_SPARK,
                            mid, dir, 3.6f, isEnragedVisual() ? 1 : 0);
                    sl.playSound(null, this.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 2.4f, 1.48f);
                    sl.playSound(null, this.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 2.6f, 1.18f);

                    Vec3 push = horizontalAimToward(attacker, getBodyForwardHorizontal());
                    attacker.setDeltaMovement(attacker.getDeltaMovement().add(push.x * 0.65, 0.25, push.z * 0.65));
                    attacker.hurtMarked = true;
                    return false;
                }
            }
        }

        // Chặn cái chết ở Phase 1 để chuyển Phase 2 Cuồng Bạo
        if (!this.hasEnteredPhase2 && this.level() instanceof ServerLevel serverLevel) {
            float triggerHp = getPhase2TriggerThreshold();
            float estimatedDamage = estimatePostArmorDamage(source, amount);
            if (this.getHealth() - estimatedDamage <= triggerHp) {
                this.setHealth(Math.max(1.0f, Math.min(this.getHealth(), triggerHp)));
                beginPhase2Transition(serverLevel);
                return false;
            }
        }

        float hpBefore = this.getHealth();
        boolean applied = super.hurt(source, amount);

        if (applied && this.isAlive() && this.level() instanceof ServerLevel serverLevel) {
            float actualLost = Math.max(0.0f, hpBefore - this.getHealth());

            // Kiểm tra dự phòng Phase 2
            if (!this.hasEnteredPhase2) {
                float triggerHp = getPhase2TriggerThreshold();
                if (this.getHealth() <= triggerHp) {
                    this.setHealth(Math.max(1.0f, this.getHealth()));
                    beginPhase2Transition(serverLevel);
                    return true;
                }
            }

            // --- GUARD 3: SÓNG NGẦM THOÁT THÂN (Riptide Slip-Counter) ---
            // Kích hoạt khi boss mất > 15% HP tối đa trong 2.0s (40 ticks)!
            if (actualLost > 0.0f && getSkillState() != SkillState.RIPTIDE_SLIP_COUNTER
                    && getSkillState() != SkillState.SUBMERGED_AMBUSH
                    && getSkillState() != SkillState.LEVIATHAN_CATACLYSM) {
                long now = serverLevel.getGameTime();
                this.recentDamageWindow.addLast(new RecentDamage(now, actualLost));
                while (!this.recentDamageWindow.isEmpty() && now - this.recentDamageWindow.peekFirst().tick() > 40L) {
                    this.recentDamageWindow.removeFirst();
                }
                float sumLost = 0.0f;
                for (RecentDamage rd : this.recentDamageWindow) sumLost += rd.amount();
                if (sumLost > this.getMaxHealth() * cfg.riptideSlipHpThreshold && this.riptideSlipCooldownTicks <= 0) {
                    this.recentDamageWindow.clear();
                    this.riptideSlipCooldownTicks = cfg.riptideSlipCooldown;
                    this.pendingRiptideSlip = true;
                    if (attacker != null) {
                        this.counterAttackerId = attacker.getUUID();
                    }
                    // Cắt trạng thái hiện tại để bật ngay thế Sóng Ngầm Thoát Thân!
                    if (getSkillState() != SkillState.IDLE) {
                        clearSyncedActionState();
                    }
                }
            }

            // Nếu bị tấn công dồn dập >= 4 hit khi đang rảnh và Aegis sẵn sàng -> có cơ hội bật Giáp Vảy Áp Suất
            boolean readyToAttackSoon = this.meleeCooldownTicks <= 12 || this.magicCooldownTicks <= 12;
            if (!readyToAttackSoon && attacker != null && getSkillState() == SkillState.IDLE && this.scaleAegisCooldownTicks <= 0
                    && !this.pendingHydroFinParry && !this.pendingRiptideSlip && !this.pendingScaleAegis
                    && this.consecutiveCloseHits >= 4 && this.random.nextFloat() < 0.24f) {
                this.consecutiveCloseHits = 0;
                this.scaleAegisCooldownTicks = Math.max(240, cfg.scaleAegisCooldown);
                this.pendingScaleAegis = true;
                this.counterAttackerId = attacker.getUUID();
            }
        }
        return applied;
    }

    private void triggerScaleAegisCounterSpikes(ServerLevel level, LivingEntity attacker, float rawDamage) {
        LeviathanConfig cfg = LeviathanConfig.get();
        float reflectTotal = Mth.clamp(rawDamage * cfg.scaleAegisReflectRatio, 4.0f, 24.0f);
        Vec3 flankOrigin = this.position().add(0.0, 2.5, 0.0);
        Vec3 toAttacker = attacker.position().add(0.0, attacker.getBbHeight() * 0.55, 0.0).subtract(flankOrigin);
        Vec3 norm = toAttacker.lengthSqr() > 1e-4 ? toAttacker.normalize() : getBodyForwardHorizontal();

        // Lóe sáng vòng phép 2D bên sườn + bắn 3 gai nước sôi về phía kẻ tấn công!
        ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_AEGIS_SHIELD_CIRCLE,
                flankOrigin.add(norm.scale(2.8)), norm, 4.6f, 1);

        Vec3 right = new Vec3(-norm.z, 0.0, norm.x);
        if (right.lengthSqr() < 1e-4) right = new Vec3(1, 0, 0);
        else right = right.normalize();

        for (int i = -1; i <= 1; i++) {
            Vec3 spStart = flankOrigin.add(right.scale(i * 1.45)).add(0.0, (i == 0 ? 0.55 : -0.15), 0.0);
            Vec3 spVec = attacker.position().add(0.0, 1.0, 0.0).subtract(spStart);
            ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_AEGIS_REFLECT_SPIKE,
                    spStart, spVec, (float) Math.max(4.0, spVec.length()), i + 1);
        }

        level.playSound(null, this.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.HOSTILE, 2.2f, 1.35f);
        level.playSound(null, attacker.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 1.6f, 1.25f);

        KatanaCombatHandler.runUnparryableMagic(() ->
                attacker.hurt(this.damageSources().mobAttack(this), reflectTotal));

        // Đẩy lùi vừa phải
        Vec3 pushH = horizontalAimToward(attacker, norm);
        attacker.setDeltaMovement(pushH.x * 0.95, 0.30, pushH.z * 0.95);
        attacker.hurtMarked = true;
    }

    @Override
    public void die(DamageSource damageSource) {
        if (!this.hasEnteredPhase2 && !damageSource.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && this.level() instanceof ServerLevel serverLevel) {
            this.setHealth(getPhase2TriggerThreshold());
            beginPhase2Transition(serverLevel);
            return;
        }

        clearSyncedActionState();
        this.pendingHydroFinParry = false;
        this.pendingRiptideSlip = false;
        this.pendingScaleAegis = false;
        this.consecutiveCloseHits = 0;
        setSkillState(SkillState.DEATH);
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, this.blockPosition(), ModSounds.LEVIATHAN_DEATH, SoundSource.HOSTILE, 3.0f, 0.72f);
            ModNetworking.sendShakeNearby(serverLevel, this.position(), 80.0, 2.5f, 24);
        }
        super.die(damageSource);
    }

    private void beginPhase2Transition(ServerLevel level) {
        if (this.hasEnteredPhase2) return;

        LeviathanConfig cfg = LeviathanConfig.get();
        this.hasEnteredPhase2 = true;
        this.pendingHydroFinParry = false;
        this.pendingRiptideSlip = false;
        this.pendingScaleAegis = false;
        this.consecutiveCloseHits = 0;
        this.entityData.set(DATA_HAS_ENTERED_PHASE2, true);

        float locked = wrapAngle(this.getYRot());
        this.entityData.set(DATA_LOCKED_YAW, locked);
        this.setYRot(locked);
        this.yRotO = locked;
        this.yBodyRot = locked;
        this.yBodyRotO = locked;
        this.yHeadRot = locked;
        this.yHeadRotO = locked;
        this.setXRot(0.0f);
        this.xRotO = 0.0f;

        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        this.scheduledActions.clear();
        this.setSubmerged(false);
        this.setLeviathanSleeping(false);
        this.setTorpedoDashing(false);

        setBossMaxHealth(computeTargetBossMaxHealth(true));

        this.transitionStartHp = Math.max(1.0f, this.getHealth());
        this.transitionTotalTicks = Math.max(40, cfg.phaseTransitionTicks);
        this.entityData.set(DATA_PHASE_TRANS_TICKS, this.transitionTotalTicks);
        setSkillState(SkillState.PHASE_CHANGE);
        playActionAnim("leviathan_phase_change", 1.0f);

        level.playSound(null, this.blockPosition(), ModSounds.LEVIATHAN_PHASE_CHANGE, SoundSource.HOSTILE, 3.2f, 0.70f);
        ModNetworking.sendShakeNearby(level, this.position(), 96.0, 2.4f, 30);
        announceToNearby(level, Component.literal("⚠ LEVIATHAN SẮP NGÃ XUỐNG... NGUỒN NĂNG LƯỢNG BIỂN SÂU ĐANG BÙNG NỔ! ⚠")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
    }

    private void triggerPhase2VisualClimax(ServerLevel level) {
        this.entityData.set(DATA_ENRAGED_VISUAL, true);
        this.bossEvent.setColor(BossEvent.BossBarColor.RED);
        Component enragedName = getStandaloneBossTitle();
        if (enragedName != null) {
            this.setCustomName(enragedName);
        }

        ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_PHASE_PULSE,
                this.position(), Vec3.ZERO, 18.0f * getEffectiveScale(), 1);
        ModNetworking.sendLeviathanVfxNearby(level, LeviathanVfxPayload.KIND_PHASE_CLIMAX,
                this.position().add(0, 0.25, 0), Vec3.ZERO, 10.5f * getEffectiveScale(), 1);
        level.playSound(null, this.blockPosition(), ModSounds.LEVIATHAN_ROAR, SoundSource.HOSTILE, 3.4f, 0.62f);
        ModNetworking.sendShakeNearby(level, this.position(), 100.0, 3.0f, 22);

        announceToNearby(level, Component.literal("🔥 LEVIATHAN HÓA CUỒNG BẠO — PHASE 2: MÁU 2250, GIÁP 30, SỨC MẠNH x1.5! 🔥")
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
    }

    private void completePhase2Transformation(ServerLevel level) {
        if (!isEnragedVisual()) {
            triggerPhase2VisualClimax(level);
        }

        setBossMaxHealth(computeTargetBossMaxHealth(true));
        applyPhase2Modifiers();
        this.setHealth(this.getMaxHealth());

        float burstDmg = LeviathanConfig.get().roarShockwaveDamage * skillDamageScale();
        KatanaCombatHandler.runUnparryableMagic(() ->
                damagePlayersInRadius(level, this.position(), 8.5 * SCALE, burstDmg, 0.85));

        snapSyncPrevAngles();
        clearSyncedActionState();
        this.globalSkillRestTicks = 16;
    }

    private void applyPhase2Modifiers() {
        LeviathanConfig cfg = LeviathanConfig.get();
        double bonus = Math.max(0.0, cfg.phase2StatMultiplier - 1.0);

        removeAttributeModifierIfPresent(Attributes.MAX_HEALTH, LEGACY_PHASE2_HEALTH_MOD_ID);

        double baseArmor = Math.max(0.0, cfg.armor);
        double maxAllowedArmorBonus = (baseArmor > 0.0) ? Math.max(0.0, (30.0 / baseArmor) - 1.0) : 0.0;
        double armorBonus = Math.min(bonus, maxAllowedArmorBonus);
        applyPermanentMultiplier(Attributes.ARMOR, PHASE2_ARMOR_MOD_ID, armorBonus);

        applyPermanentMultiplier(Attributes.ATTACK_DAMAGE, PHASE2_DAMAGE_MOD_ID, bonus);
        applyPermanentMultiplier(Attributes.MOVEMENT_SPEED, PHASE2_SPEED_MOD_ID, bonus);
        applyPermanentMultiplier(Attributes.FLYING_SPEED, PHASE2_FLY_SPEED_MOD_ID, bonus);
    }

    /** Nội tại Thủy Quái: +30% tốc độ di chuyển khi ở trong nước hoặc trời mưa! */
    private void syncAquaticSpeedModifier() {
        boolean wet = isAquaticBoostActive();
        double bonus = LeviathanConfig.get().waterSpeedBonus;
        syncConditionalMultiplier(Attributes.MOVEMENT_SPEED, AQUATIC_SPEED_MOD_ID, bonus, wet);
        syncConditionalMultiplier(Attributes.FLYING_SPEED, AQUATIC_FLY_SPEED_MOD_ID, bonus, wet);
    }

    private void syncConditionalMultiplier(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr,
                                           ResourceLocation id, double amount, boolean active) {
        AttributeInstance inst = this.getAttribute(attr);
        if (inst == null) return;
        boolean has = inst.getModifier(id) != null;
        if (active && !has && amount > 0.0) {
            inst.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        } else if (!active && has) {
            inst.removeModifier(id);
        }
    }

    // =========================================================================
    // TICK SERVER CHÍNH
    // =========================================================================
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(this.level() instanceof ServerLevel serverLevel)) return;

        this.setNoGravity(true);
        this.fallDistance = 0f;
        if (homeAnchor == null) {
            homeAnchor = arenaCenter != null ? Vec3.atBottomCenterOf(arenaCenter) : this.position();
        }

        syncBossBarPlayers(serverLevel, LeviathanConfig.get().bossBarRadius);
        syncAquaticSpeedModifier();

        // Cập nhật sóng Đại Hồng Thủy & vệt nước sôi trên cỏ
        tickActiveTsunamiWaves(serverLevel);
        tickBoilingPatches(serverLevel);

        // Hỗ trợ test nhanh bằng /data merge
        if (!this.hasEnteredPhase2 && this.isAlive() && !this.isSpawningIn() && !this.isTransitioningPhase()) {
            if (this.getHealth() <= getPhase2TriggerThreshold()) {
                this.setHealth(Math.max(1.0f, this.getHealth()));
                beginPhase2Transition(serverLevel);
            }
        }

        // Giảm cooldowns (giảm nhanh hơn khi ở dưới nước/mưa)
        for (SkillState s : SkillState.values()) {
            int cd = skillCooldowns.getOrDefault(s, 0);
            if (cd > 0) skillCooldowns.put(s, cd - 1);
        }
        if (scaleAegisCooldownTicks > 0) scaleAegisCooldownTicks--;
        if (scaleAegisReflectDebounce > 0) scaleAegisReflectDebounce--;
        if (hydroFinParryCooldownTicks > 0) hydroFinParryCooldownTicks--;
        if (riptideSlipCooldownTicks > 0) riptideSlipCooldownTicks--;

        SkillState st = getSkillState();
        if (!this.isTransitioningPhase() && st != SkillState.DEATH) {
            if (!isMeleeSkill(st) && meleeCooldownTicks > 0) meleeCooldownTicks--;
            if ((st == SkillState.IDLE || isMeleeSkill(st) || isGuardOrCounter(st)) && magicCooldownTicks > 0) {
                magicCooldownTicks--;
            }
        }
        if (st == SkillState.IDLE && !this.isTransitioningPhase()) {
            if (globalSkillRestTicks > 0) globalSkillRestTicks--;
            activeSkillWatchdogTicks = 0;
        } else if (st != SkillState.PHASE_CHANGE && st != SkillState.DEATH) {
            // Watchdog chống treo trạng thái skill nếu goal bị gián đoạn bất ngờ
            if (++activeSkillWatchdogTicks > 140) {
                clearSyncedActionState();
            }
        }

        // Quản lý dáng ngủ nghỉ (`leviathan_sleep`) khi không có mục tiêu giao tranh > 11s
        LivingEntity target = this.getTarget();
        if (target != null && target.isAlive()) {
            this.outOfCombatTicks = 0;
            if (this.isLeviathanSleeping()) {
                this.setLeviathanSleeping(false);
            }
        } else if (st == SkillState.IDLE && !this.isTransitioningPhase() && !this.isSpawningIn()) {
            if (++this.outOfCombatTicks >= 220 && !this.isLeviathanSleeping()) {
                this.setLeviathanSleeping(true);
            }
        }

        // Xử lý chuỗi 4.5s chuyển Phase 2 Cuồng Bạo
        int pTrans = this.entityData.get(DATA_PHASE_TRANS_TICKS);
        if (pTrans > 0) {
            this.setDeltaMovement(Vec3.ZERO);
            this.getNavigation().stop();
            normalizeAnglesAndSyncPrev();

            int nextTrans = pTrans - 1;
            this.entityData.set(DATA_PHASE_TRANS_TICKS, nextTrans);

            float progress = 1.0f - (nextTrans / (float) Math.max(1, this.transitionTotalTicks));
            float smooth = progress * progress * (3.0f - 2.0f * progress);
            float targetHp = Mth.lerp(smooth, this.transitionStartHp, this.getMaxHealth());
            if (targetHp > this.getHealth()) {
                this.setHealth(Math.min(this.getMaxHealth(), targetHp));
            }

            if (!isEnragedVisual() && progress >= 0.45f) {
                triggerPhase2VisualClimax(serverLevel);
            }

            logRotationDebugIfEnabled(pTrans);

            if (pTrans % 5 == 0) {
                float r = (float) ((3.0 + (pTrans / (double) Math.max(1, this.transitionTotalTicks)) * 4.0) * getEffectiveScale());
                ModNetworking.sendLeviathanVfxNearby(serverLevel, LeviathanVfxPayload.KIND_PHASE_PULSE,
                        this.position(), Vec3.ZERO, r, isEnragedVisual() ? 1 : 0);
            }
            if (pTrans % 15 == 0) {
                ModNetworking.sendShakeNearby(serverLevel, this.position(), 88.0, 1.35f, 10);
            }
            if (nextTrans <= 0) {
                completePhase2Transformation(serverLevel);
            }
        }
    }

    private void tickActiveTsunamiWaves(ServerLevel level) {
        if (this.activeTsunamiWaves.isEmpty()) return;
        Iterator<ActiveTsunamiWave> it = this.activeTsunamiWaves.iterator();
        while (it.hasNext()) {
            ActiveTsunamiWave w = it.next();
            double step = 1.65;
            Vec3 next = w.pos.add(w.dir.x * step, 0.0, w.dir.z * step);
            double groundY = sampleGroundY(level, next.x, next.z, w.pos.y);
            w.pos = new Vec3(next.x, groundY + 0.15, next.z);
            w.traveled += step;

            AABB hitBox = new AABB(
                    w.pos.x - w.halfWidth, w.pos.y - 1.5, w.pos.z - w.halfWidth,
                    w.pos.x + w.halfWidth, w.pos.y + 4.8, w.pos.z + w.halfWidth);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, hitBox, this::isValidBossVictim)) {
                if (w.hit.add(victim.getUUID())) {
                    KatanaCombatHandler.runUnparryableMagic(() ->
                            victim.hurt(this.damageSources().mobAttack(this), w.damage));
                    victim.setDeltaMovement(victim.getDeltaMovement().add(w.dir.x * 1.45, 0.48, w.dir.z * 1.45));
                    victim.hurtMarked = true;
                }
            }
            if (w.traveled >= w.maxDist) {
                it.remove();
            }
        }
    }

    private void tickBoilingPatches(ServerLevel level) {
        if (this.boilingPatches.isEmpty()) return;
        Iterator<BoilingPatch> it = this.boilingPatches.iterator();
        while (it.hasNext()) {
            BoilingPatch bp = it.next();
            bp.ticksLeft--;
            if (bp.ticksLeft % 14 == 0) {
                AABB box = new AABB(
                        bp.pos.x - bp.radius, bp.pos.y - 1.2, bp.pos.z - bp.radius,
                        bp.pos.x + bp.radius, bp.pos.y + 2.4, bp.pos.z + bp.radius);
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, this::isValidBossVictim)) {
                    double hd = Math.hypot(victim.getX() - bp.pos.x, victim.getZ() - bp.pos.z);
                    if (hd <= bp.radius) {
                        KatanaCombatHandler.runUnparryableMagic(() ->
                                victim.hurt(this.damageSources().inFire(), bp.tickDamage));
                        victim.igniteForSeconds(2.0f);
                    }
                }
            }
            if (bp.ticksLeft <= 0) {
                it.remove();
            }
        }
    }

    public void spawnTsunamiWave(Vec3 startPos, Vec3 horizDir, double maxDist, float halfWidth, float damage) {
        Vec3 norm = new Vec3(horizDir.x, 0.0, horizDir.z);
        norm = norm.lengthSqr() > 1e-4 ? norm.normalize() : getBodyForwardHorizontal();
        this.activeTsunamiWaves.add(new ActiveTsunamiWave(startPos, norm, maxDist, halfWidth, damage));
    }

    public void addBoilingPatch(ServerLevel level, Vec3 pos, float radius, float tickDamage, int durationTicks) {
        while (this.boilingPatches.size() >= 10) {
            this.boilingPatches.remove(0);
        }
        double gy = sampleGroundY(level, pos.x, pos.z, pos.y);
        Vec3 gPos = new Vec3(pos.x, gy + 0.06, pos.z);
        this.boilingPatches.add(new BoilingPatch(gPos, radius, tickDamage, durationTicks));
    }

    public double sampleGroundY(ServerLevel level, double x, double z, double fallbackY) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        if (!level.isLoaded(new BlockPos(bx, Mth.floor(fallbackY), bz))) {
            return fallbackY;
        }
        int hy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
        if (Math.abs(hy - fallbackY) <= 18.0) {
            return hy;
        }
        return fallbackY;
    }

    // =========================================================================
    // HELPER CHỌN SKILL, COOLDOWN (NỘI TẠI NƯỚC -20%) & HỒI KỸ NĂNG
    // =========================================================================
    public static boolean isMeleeSkill(SkillState state) {
        return state == SkillState.LUNGE_BITE
                || state == SkillState.HYDRO_FIN_SLASH
                || state == SkillState.SPIRAL_BARREL_ROLL
                || state == SkillState.TIDAL_TAIL_WHIP
                || state == SkillState.ABYSSAL_BODY_SLAM;
    }

    public static boolean isGuardOrCounter(SkillState state) {
        return state == SkillState.ABYSSAL_SCALE_AEGIS
                || state == SkillState.HYDRO_FIN_PARRY
                || state == SkillState.RIPTIDE_SLIP_COUNTER;
    }

    public boolean isMeleeIntervalReady() { return this.meleeCooldownTicks <= 0; }
    public boolean isMagicIntervalReady() { return this.magicCooldownTicks <= 0; }
    public int getGlobalSkillRestTicks() { return this.globalSkillRestTicks; }
    public void setGlobalSkillRestTicks(int t) { this.globalSkillRestTicks = Math.max(0, t); }
    public boolean isSkillReady(SkillState s) { return this.skillCooldowns.getOrDefault(s, 0) <= 0; }

    public void setSkillCooldown(SkillState state, int baseTicks) {
        LeviathanConfig cfg = LeviathanConfig.get();
        double cd = baseTicks;
        if (this.phase >= 2 || this.hasEnteredPhase2) {
            cd /= cfg.phase2StatMultiplier;
        }
        // Nội tại trong nước hoặc trời mưa: giảm 20% hồi chiêu kỹ năng hệ Thủy!
        if (isAquaticBoostActive()) {
            cd *= (1.0 - cfg.waterCooldownReduction);
        }
        this.skillCooldowns.put(state, Math.max(24, (int) Math.round(cd)));
    }

    public void finishSkill(int restMinTicks) {
        SkillState finished = getSkillState();
        clearSyncedActionState();
        LeviathanConfig cfg = LeviathanConfig.get();
        if (isMeleeSkill(finished)) {
            this.meleeCooldownTicks = MELEE_ATTACK_INTERVAL_TICKS; // 3.0s
        } else if (finished != SkillState.IDLE && !isGuardOrCounter(finished)) {
            int magicInt = MAGIC_SKILL_INTERVAL_TICKS; // 8.0s
            if (isAquaticBoostActive()) {
                magicInt = Math.max(80, (int) Math.round(magicInt * (1.0 - cfg.waterCooldownReduction)));
            }
            this.magicCooldownTicks = magicInt;
            this.meleeCooldownTicks = Math.max(this.meleeCooldownTicks, 32);
        }
        this.globalSkillRestTicks = Math.max(8, Math.min(18, restMinTicks));
        snapSyncPrevAngles();
    }

    public float skillDamageScale() {
        return (this.phase >= 2 || this.hasEnteredPhase2)
                ? (float) LeviathanConfig.get().phase2StatMultiplier
                : 1.0f;
    }

    // --- Túi xoay vòng không lặp cho 5 Đòn Vật Lý & 8 Kỹ Năng Đặc Biệt ---
    private void shuffleList(List<SkillState> list) {
        for (int i = list.size() - 1; i > 0; i--) {
            int j = this.random.nextInt(i + 1);
            SkillState tmp = list.get(i);
            list.set(i, list.get(j));
            list.set(j, tmp);
        }
    }

    public SkillState pickNextMeleeFromCycle(List<SkillState> eligible, @Nullable SkillState preferred) {
        SkillState chosen = pickFromCycleBag(this.remainingMeleeBag, this.usedMeleeInCycle,
                ALL_MELEE_COMBO, eligible, this.lastMeleeSkill, preferred);
        if (chosen != SkillState.IDLE) {
            this.remainingMeleeBag.remove(chosen);
            this.usedMeleeInCycle.add(chosen);
            this.lastMeleeSkill = chosen;
        }
        return chosen;
    }

    public SkillState pickNextMagicFromCycle(List<SkillState> eligible, @Nullable SkillState preferred) {
        SkillState chosen = pickFromCycleBag(this.remainingMagicBag, this.usedMagicInCycle,
                ALL_MAGIC_SKILLS, eligible, this.lastMagicSkill, preferred);
        if (chosen != SkillState.IDLE) {
            this.remainingMagicBag.remove(chosen);
            this.usedMagicInCycle.add(chosen);
            this.lastMagicSkill = chosen;
        }
        return chosen;
    }

    private SkillState pickFromCycleBag(List<SkillState> bag, Set<SkillState> usedInCycle,
                                        SkillState[] fullPool, List<SkillState> eligibleNow,
                                        SkillState lastUsed, @Nullable SkillState preferred) {
        if (eligibleNow.isEmpty()) return SkillState.IDLE;
        for (SkillState s : fullPool) {
            if (!usedInCycle.contains(s) && !bag.contains(s)) {
                bag.add(this.random.nextInt(bag.size() + 1), s);
            }
        }
        if (preferred != null && bag.contains(preferred) && eligibleNow.contains(preferred)) return preferred;
        for (SkillState s : bag) {
            if (eligibleNow.contains(s)) return s;
        }
        usedInCycle.clear();
        bag.clear();
        Collections.addAll(bag, fullPool);
        shuffleList(bag);
        if (preferred != null && eligibleNow.contains(preferred) && (preferred != lastUsed || eligibleNow.size() <= 1)) {
            return preferred;
        }
        if (eligibleNow.size() > 1) {
            for (SkillState s : bag) {
                if (eligibleNow.contains(s) && s != lastUsed) return s;
            }
        }
        for (SkillState s : bag) {
            if (eligibleNow.contains(s)) return s;
        }
        return SkillState.IDLE;
    }

    // --- Guard & Counter handoffs ---
    public boolean hasPendingHydroFinParry() { return this.pendingHydroFinParry; }
    public boolean hasPendingRiptideSlip() { return this.pendingRiptideSlip; }
    public boolean hasPendingScaleAegis() { return this.pendingScaleAegis; }
    public boolean isScaleAegisReady() { return this.scaleAegisCooldownTicks <= 0; }
    public void setScaleAegisCooldown(int ticks) { this.scaleAegisCooldownTicks = Math.max(this.scaleAegisCooldownTicks, Math.max(200, ticks)); }
    public void consumePendingHydroFinParry() { this.pendingHydroFinParry = false; }
    public void consumePendingRiptideSlip() { this.pendingRiptideSlip = false; }
    public void consumePendingScaleAegis() { this.pendingScaleAegis = false; }

    public void setNextLungeBiteSpeedOverride(float spd) { this.nextLungeBiteSpeedOverride = Mth.clamp(spd, 1.0f, 2.0f); }
    public float consumeNextLungeBiteSpeedOverride() {
        float v = this.nextLungeBiteSpeedOverride;
        this.nextLungeBiteSpeedOverride = 1.0f;
        return v;
    }

    @Nullable
    public UUID consumeCounterAttackerId() {
        UUID id = this.counterAttackerId;
        this.counterAttackerId = null;
        return id;
    }

    // --- Movement Anchor Helpers ---
    public Vec3 getHomeAnchor() { return this.homeAnchor != null ? this.homeAnchor : this.position(); }
    public float getOrbitAngle() { return this.orbitAngle; }
    public void advanceOrbitAngle(float delta) { this.orbitAngle += delta; }
    public Vec3 getLastProgressPos() { return this.lastProgressPos; }
    public void setLastProgressPos(Vec3 pos) { this.lastProgressPos = pos; }
    public int getStuckTicks() { return this.stuckTicks; }
    public void setStuckTicks(int t) { this.stuckTicks = t; }

    // --- Aim & Multi-Target Cleave Helpers ---
    public Vec3 aimVectorTowardChest(Vec3 origin, @Nullable LivingEntity target, double maxDownSlope) {
        if (target == null || !target.isAlive()) {
            return getBodyForwardHorizontal();
        }
        Vec3 dst = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
        Vec3 diff = dst.subtract(origin);
        double hd = Math.hypot(diff.x, diff.z);
        if (hd < 1e-4 && Math.abs(diff.y) < 1e-4) {
            return getBodyForwardHorizontal();
        }
        // Kẹp góc cúi để đầu & luồng thủy nhiệt không bao giờ cắm xuống mặt cỏ!
        double clampedY = Mth.clamp(diff.y, -hd * maxDownSlope, hd * 0.55);
        return new Vec3(diff.x, clampedY, diff.z).normalize();
    }

    public int damageEntitiesInRadius(ServerLevel level, Vec3 center, double radius, float damage,
                                      double kbHoriz, double kbUp, boolean unparryableMagic) {
        int hits = 0;
        AABB box = new AABB(center.x - radius, center.y - 4.0, center.z - radius,
                center.x + radius, center.y + 7.5, center.z + radius);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, this::isValidBossVictim)) {
            double hd = Math.hypot(victim.getX() - center.x, victim.getZ() - center.z);
            if (hd <= radius) {
                if (unparryableMagic) {
                    KatanaCombatHandler.runUnparryableMagic(() ->
                            victim.hurt(this.damageSources().mobAttack(this), damage));
                } else {
                    victim.hurt(this.damageSources().mobAttack(this), damage);
                }
                Vec3 push = victim.position().subtract(center);
                Vec3 h = new Vec3(push.x, 0.0, push.z);
                h = h.lengthSqr() > 1e-4 ? h.normalize() : getBodyForwardHorizontal();
                if (kbHoriz > 0.0 || kbUp > 0.0) {
                    victim.setDeltaMovement(victim.getDeltaMovement().add(h.x * kbHoriz, kbUp, h.z * kbHoriz));
                    victim.hurtMarked = true;
                }
                hits++;
            }
        }
        return hits;
    }

    public int damageEntitiesInArc(ServerLevel level, Vec3 origin, Vec3 aimDirHoriz, double range,
                                   double halfAngleDeg, float damage, double kbHoriz, double kbUp,
                                   @Nullable Set<UUID> hitCache) {
        int hits = 0;
        double cosMin = Math.cos(Math.toRadians(halfAngleDeg));
        Vec3 norm = new Vec3(aimDirHoriz.x, 0.0, aimDirHoriz.z);
        norm = norm.lengthSqr() > 1e-4 ? norm.normalize() : getBodyForwardHorizontal();
        AABB box = new AABB(origin.x - range, origin.y - 4.0, origin.z - range,
                origin.x + range, origin.y + 7.0, origin.z + range);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, this::isValidBossVictim)) {
            if (hitCache != null && hitCache.contains(victim.getUUID())) continue;
            Vec3 toV = victim.position().subtract(origin);
            double hd = Math.hypot(toV.x, toV.z);
            if (hd <= range) {
                Vec3 vDir = hd > 1e-3 ? new Vec3(toV.x / hd, 0.0, toV.z / hd) : norm;
                if (hd <= 3.8 || vDir.dot(norm) >= cosMin) {
                    if (hitCache != null) hitCache.add(victim.getUUID());
                    victim.hurt(this.damageSources().mobAttack(this), damage);
                    if (kbHoriz > 0.0 || kbUp > 0.0) {
                        victim.setDeltaMovement(victim.getDeltaMovement().add(vDir.x * kbHoriz, kbUp, vDir.z * kbHoriz));
                        victim.hurtMarked = true;
                    }
                    hits++;
                }
            }
        }
        return hits;
    }

    private void logRotationDebugIfEnabled(int transTicksLeft) {
        logGeoRotationDebug("Leviathan-P2", transTicksLeft, isDebugLoggingEnabled());
    }

    @Override
    public void travel(Vec3 travelVector) {
        if (this.isTransitioningPhase() || this.isSpawningIn()) {
            this.setDeltaMovement(Vec3.ZERO);
            this.calculateEntityAnimation(false);
            return;
        }
        if (this.isEffectiveAi() || this.isControlledByLocalInstance()) {
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(0.88));
        }
        this.calculateEntityAnimation(false);
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        this.setDeltaMovement(0, -0.025 * getEffectiveScale(), 0);
        if (this.level() instanceof ServerLevel serverLevel) {
            if (this.deathTime % 6 == 0) {
                ModNetworking.sendLeviathanVfxNearby(serverLevel, LeviathanVfxPayload.KIND_DEATH_BURST,
                        this.position().add(0, 1.5 * getEffectiveScale(), 0), Vec3.ZERO,
                        3.0f * getEffectiveScale(), isEnragedVisual() ? 1 : 0);
            }
            if (this.deathTime == CUSTOM_DEATH_DURATION - 10) {
                ModNetworking.sendLeviathanVfxNearby(serverLevel, LeviathanVfxPayload.KIND_PHASE_PULSE,
                        this.position(), Vec3.ZERO, 16.0f * getEffectiveScale(), isEnragedVisual() ? 1 : 0);
                ModNetworking.sendLeviathanVfxNearby(serverLevel, LeviathanVfxPayload.KIND_PHASE_CLIMAX,
                        this.position().add(0, 0.25, 0), Vec3.ZERO,
                        8.0f * getEffectiveScale(), isEnragedVisual() ? 1 : 0);
                ModNetworking.sendShakeNearby(serverLevel, this.position(), 96.0, 2.6f, 18);
            }
            if (this.deathTime >= CUSTOM_DEATH_DURATION && !this.isRemoved()) {
                this.level().broadcastEntityEvent(this, (byte) 60);
                this.remove(Entity.RemovalReason.KILLED);
            }
        }
    }

    @Override
    protected void spawnAmbientAura(ServerLevel level) {
        // Sạch sẽ 0 khói bụi trên Server!
    }

    @Override protected SoundEvent getAmbientSound() { return ModSounds.LEVIATHAN_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ELDER_GUARDIAN_HURT; }
    @Override protected SoundEvent getDeathSound() { return ModSounds.LEVIATHAN_DEATH; }

    @Override
    public void announceToNearby(ServerLevel level, Component msg) {
        announceToNearbyWithRadius(level, msg, LeviathanConfig.get().bossBarRadius);
    }

    // =========================================================================
    // LƯU & KHÔI PHỤC NBT
    // =========================================================================
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        saveSharedGeoBossData(tag);
        tag.putInt("LevGlobalRest", this.globalSkillRestTicks);
        tag.putInt("LevCataclysmCd", this.skillCooldowns.getOrDefault(SkillState.LEVIATHAN_CATACLYSM, 0));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        loadSharedGeoBossData(tag, "LevEnteredPhase2", "LevEnragedVisual", "LevPhaseTransTicks",
                "LevTransStartHp", "LevTransTotalTicks", "LevLockedYaw");
        if (tag.contains("LevGlobalRest")) this.globalSkillRestTicks = tag.getInt("LevGlobalRest");
        if (tag.contains("LevCataclysmCd")) {
            this.skillCooldowns.put(SkillState.LEVIATHAN_CATACLYSM, tag.getInt("LevCataclysmCd"));
        }

        if (this.hasEnteredPhase2) {
            this.phase = 2;
            if (getBossMaxHealth() <= 0.0f) {
                setBossMaxHealth(computeTargetBossMaxHealth(true));
            }
            applyPhase2Modifiers();
            if (isEnragedVisual()) {
                this.bossEvent.setColor(BossEvent.BossBarColor.RED);
                Component enragedName = getStandaloneBossTitle();
                if (enragedName != null) {
                    this.setCustomName(enragedName);
                }
            }
            if (getPhaseTransitionTicks() > 0) {
                setSkillState(SkillState.PHASE_CHANGE);
            }
        } else if (getBossMaxHealth() <= 0.0f) {
            setBossMaxHealth(computeTargetBossMaxHealth(false));
        }

        if (tag.contains("Health", Tag.TAG_ANY_NUMERIC)) {
            float savedHp = tag.getFloat("Health");
            if (savedHp > 0.0f) {
                this.setHealth(savedHp);
            }
        }
        if (!this.isTransitioningPhase() && this.isAlive()) {
            clearSyncedActionState();
        }
        snapSyncPrevAngles();
    }

    // =========================================================================
    // NAVIGATION & MOVE CONTROL
    // =========================================================================
    private static class LeviathanPathNavigation extends FlyingPathNavigation {
        public LeviathanPathNavigation(Mob mob, Level level) {
            super(mob, level);
        }

        @Override
        protected PathFinder createPathFinder(int maxVisitedNodes) {
            return super.createPathFinder(Math.max(maxVisitedNodes, 64));
        }
    }

    private static class LeviathanMoveControl extends MoveControl {
        private final LeviathanBossEntity boss;

        public LeviathanMoveControl(LeviathanBossEntity boss) {
            super(boss);
            this.boss = boss;
        }

        @Override
        public void tick() {
            if (this.operation != Operation.MOVE_TO || boss.isSpawningIn() || boss.isTransitioningPhase()
                    || boss.isSubmerged()) {
                return;
            }
            Vec3 delta = new Vec3(this.wantedX, this.wantedY, this.wantedZ).subtract(boss.position());
            double dist = delta.length();
            if (dist < 1.2) {
                this.operation = Operation.WAIT;
                return;
            }
            double maxSpeed = boss.getAttributeValue(Attributes.MOVEMENT_SPEED) * this.speedModifier * 1.65;
            double speed = Math.min(maxSpeed, Math.max(0.14, dist * 0.14));
            boss.setDeltaMovement(boss.getDeltaMovement().lerp(delta.normalize().scale(speed), 0.18));
            boss.smoothRotateToward(delta, 6.2f);
        }
    }
}
