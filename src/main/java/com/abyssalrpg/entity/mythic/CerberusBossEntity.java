package com.abyssalrpg.entity.mythic;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.combat.KatanaCombatHandler;
import com.abyssalrpg.config.CerberusConfig;
import com.abyssalrpg.entity.mythic.cerberus.CerberusForm;
import com.abyssalrpg.entity.mythic.cerberus.CerberusGroupManager;
import com.abyssalrpg.entity.mythic.cerberus.CerberusGroupManager.EncounterGroup;
import com.abyssalrpg.entity.mythic.cerberus.CerberusSkillGoals;
import com.abyssalrpg.network.CerberusVfxPayload;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.registry.ModEntities;
import com.abyssalrpg.registry.ModSounds;
import com.abyssalrpg.util.SmoothAnimMath;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * BOSS CERBERUS v7 — Chúa Tể Tam Thủ Địa Ngục (GeckoLib 4.8.3):
 * - Pha 1 (`TRIPLE`, 3 đầu):
 *     + Combo 6 Nhịp Cận Chiến (tầm 2.5x) + 7 Kỹ Năng Hỏa Ngục (vòng phép Fairy Tail & Smart Target 3 đầu)
 *       + 3 Thế Đỡ Đòn & Phản Công (Molten Phalanx Guard, Triple-Horn Parry, Hellhound Backstep).
 *     + Cuồng Nộ Tam Thủ (Overdrive ở `< 40% HP`): rực sáng dung nham, +30% tốc độ đánh/chạy, mỗi đòn thường bắn kiếm khí lửa 12b!
 * - Pha 2 — PHÂN THÂN TAM THỦ (`<= 5% HP` hoặc đòn chí mạng):
 *     + Chặn chết -> 5.0s bất tử nổ thành 3 quả cầu lửa bay hình tam giác (ALPHA Đỏ · FIRE Cam Vàng · SHADOW Tím)
 *       -> tách thành 3 cá thể Cerberus 1 đầu (`cerberus_single.geo.json`, scale 0.75x) dùng chung 1 BossBar (`CerberusGroupManager`),
 *       Attack Token (<=1 đòn nặng cùng lúc), 3 chế độ máu (`SPLIT_EQUAL` / `FULL_EACH` / `SHARED_POOL`), rơi Loot/XP 1 lần khi con cuối chết!
 * - Single Unified `AnimationController("main", 1)` + `CerberusSmoothMoveControl` chống quay vòng khi chạy (tốc độ x1.3).
 */
public class CerberusBossEntity extends AbstractGeoMythicBoss {
    public static final float NATIVE_HEIGHT_PX = 77.8f;
    public static final float TARGET_HITBOX_WIDTH = 8.0f;
    public static final float TARGET_HITBOX_HEIGHT = 6.5f;
    public static final float SCALE = 1.49f;
    public static final float BASE_RENDER_SCALE = 1.0f;
    public static final float BASE_WIDTH = TARGET_HITBOX_WIDTH / SCALE;
    public static final float BASE_HEIGHT = TARGET_HITBOX_HEIGHT / SCALE;
    public static final float BASE_EYE_HEIGHT = BASE_HEIGHT * 0.72f;
    private static final float GAMEPLAY_REACH_UNIT = 2.5f;

    public static final int HEAD_COUNT = 3;
    public static final int SINGLE_ACTIVE_HEAD_INDEX = 1; // head_2 (đầu giữa & dạng 1 đầu Phase 2)
    public static final int FULL_HEADS_MASK = (1 << HEAD_COUNT) - 1;

    public static final String[] NECK_BONES = { "neck_1", "neck_2", "neck_3" };
    public static final String[] UPPER_NECK_BONES = { "neck_1_upper", "neck_2_upper", "neck_3_upper" };
    public static final String[] HEAD_BONES = { "head_1", "head_2", "head_3" };
    public static final String[] JAW_BONES = { "jaw_1", "jaw_2", "jaw_3" };

    /** Tọa độ mõm 3 đầu trong không gian Bedrock model (-Z trước, -X trái = head_1, +X phải = head_3). */
    public static final float[][] HEAD_MODEL_MOUTH_PIVOTS = {
            { -24.04f, 42.34f, -55.00f }, // 0 = head_1 (Trái)
            {   0.00f, 47.59f, -62.34f }, // 1 = head_2 (Giữa / Dạng 1 đầu Phase 2)
            {  24.04f, 42.34f, -55.00f }  // 2 = head_3 (Phải)
    };
    public static final float[] TAIL_FIRE_MODEL_PIVOT = { 0.00f, 38.90f,  96.50f };
    public static final float[] TAIL_TIP_MODEL_PIVOT  = { 0.00f, 40.90f, 105.30f };
    public static final float[][] FOOT_PAD_MODEL_PIVOTS = {
            { -19.40f, 0.20f, -16.80f },
            {  19.40f, 0.20f, -16.80f },
            { -17.20f, 0.20f,  22.40f },
            {  17.20f, 0.20f,  22.40f }
    };

    // --- Attribute Modifiers (Idempotent khi load NBT) ---
    private static final ResourceLocation OVERDRIVE_SPEED_MOD_ID = AbyssalRpgMod.id("cerberus_overdrive_speed");
    private static final ResourceLocation OVERDRIVE_DAMAGE_MOD_ID = AbyssalRpgMod.id("cerberus_overdrive_damage");
    private static final ResourceLocation PHASE2_ARMOR_MOD_ID = AbyssalRpgMod.id("cerberus_phase2_armor");
    private static final ResourceLocation PHASE2_DAMAGE_MOD_ID = AbyssalRpgMod.id("cerberus_phase2_damage");
    private static final ResourceLocation PHASE2_SPEED_MOD_ID = AbyssalRpgMod.id("cerberus_phase2_speed");

    // --- Khai báo 23 RawAnimation GeckoLib ---
    private static final RawAnimation ANIM_COMBAT_IDLE = RawAnimation.begin().thenLoop("cerberus_combat_idle");
    private static final RawAnimation ANIM_SLEEP_REST = RawAnimation.begin().thenLoop("cerberus_sleep_rest");
    private static final RawAnimation ANIM_WALK = RawAnimation.begin().thenLoop("cerberus_walk");
    private static final RawAnimation ANIM_GALLOP_SPRINT = RawAnimation.begin().thenLoop("cerberus_gallop_sprint");

    private static final RawAnimation ANIM_TRIPLE_BITE = RawAnimation.begin().thenPlayAndHold("cerberus_triple_bite");
    private static final RawAnimation ANIM_MAGMA_CLAW = RawAnimation.begin().thenPlayAndHold("cerberus_magma_claw_swipe");
    private static final RawAnimation ANIM_CROSS_CLAW = RawAnimation.begin().thenPlayAndHold("cerberus_cross_claw_rend");
    private static final RawAnimation ANIM_POUNCE = RawAnimation.begin().thenPlayAndHold("cerberus_hellhound_pounce");
    private static final RawAnimation ANIM_TAIL_WHIP = RawAnimation.begin().thenPlayAndHold("cerberus_molten_tail_whip");
    private static final RawAnimation ANIM_UPPERCUT = RawAnimation.begin().thenPlayAndHold("cerberus_triple_horn_uppercut");

    private static final RawAnimation ANIM_TRI_BREATH = RawAnimation.begin().thenPlayAndHold("cerberus_tri_breath");
    private static final RawAnimation ANIM_TARTARUS_PRISON = RawAnimation.begin().thenPlayAndHold("cerberus_tartarus_prison");
    private static final RawAnimation ANIM_METEOR_BARRAGE = RawAnimation.begin().thenPlayAndHold("cerberus_meteor_barrage");
    private static final RawAnimation ANIM_TRINITY_BEAM = RawAnimation.begin().thenPlayAndHold("cerberus_trinity_beam");
    private static final RawAnimation ANIM_MAELSTROM_SPIN = RawAnimation.begin().thenPlayAndHold("cerberus_maelstrom_spin");
    private static final RawAnimation ANIM_CHAINS_HADES = RawAnimation.begin().thenPlayAndHold("cerberus_chains_of_hades");
    private static final RawAnimation ANIM_CHTHONIC_SHOCKWAVE = RawAnimation.begin().thenPlayAndHold("cerberus_chthonic_shockwave");
    private static final RawAnimation ANIM_OVERDRIVE = RawAnimation.begin().thenPlayAndHold("cerberus_overdrive");

    private static final RawAnimation ANIM_MOLTEN_PHALANX = RawAnimation.begin().thenPlay("cerberus_molten_phalanx");
    private static final RawAnimation ANIM_HORN_PARRY = RawAnimation.begin().thenPlayAndHold("cerberus_triple_horn_parry");
    private static final RawAnimation ANIM_BACKSTEP = RawAnimation.begin().thenPlayAndHold("cerberus_hellhound_backstep");
    private static final RawAnimation ANIM_LAND_SPAWN = RawAnimation.begin().thenPlayAndHold("cerberus_land_spawn");
    private static final RawAnimation ANIM_DEATH = RawAnimation.begin().thenPlayAndHold("cerberus_death");

    // --- State Machine Toàn Hệ Thống Cerberus ---
    public enum SkillState {
        IDLE(0),
        // II. 6-Hit Melee Combo
        TRIPLE_ALTERNATING_BITE(1),
        MAGMA_CLAW_SWIPE(2),
        CROSS_CLAW_REND(3),
        HELLHOUND_POUNCE(4),
        MOLTEN_TAIL_WHIP(5),
        TRIPLE_HORN_UPPERCUT(6),
        // III. 8 Signature Hellfire Skills
        CERBERUS_TRI_BREATH(7),
        TARTARUS_MAGMA_PRISON(8),
        HELLFIRE_METEOR_BARRAGE(9),
        TRINITY_HELL_BEAM(10),
        INFERNAL_MAELSTROM_SPIN(11),
        CHAINS_OF_HADES(12),
        CHTHONIC_SHOCKWAVE(13),
        CERBERUS_OVERDRIVE(14),
        // IV. 3 Guard / Parry / Counter
        MOLTEN_PHALANX_GUARD(15),
        TRIPLE_HORN_PARRY(16),
        HELLHOUND_BACKSTEP(17),
        // V. Phase 2 Triangle Split & Death
        PHASE_SPLIT(18),
        LAND_SPAWN(19),
        DEATH(20);

        public final int id;

        SkillState(int id) {
            this.id = id;
        }

        public static SkillState byId(int id) {
            for (SkillState s : values()) {
                if (s.id == id) return s;
            }
            return IDLE;
        }
    }

    // --- DataTracker đồng bộ Server <-> Client ---
    private static final EntityDataAccessor<Integer> DATA_FORM =
            SynchedEntityData.defineId(CerberusBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SKILL_STATE =
            SynchedEntityData.defineId(CerberusBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_HAS_SPLIT =
            SynchedEntityData.defineId(CerberusBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_SPLIT_STAGE =
            SynchedEntityData.defineId(CerberusBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_OVERDRIVE =
            SynchedEntityData.defineId(CerberusBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_ACTION_ANIM_SPEED =
            SynchedEntityData.defineId(CerberusBossEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_ACTION_NONCE =
            SynchedEntityData.defineId(CerberusBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SLEEPING =
            SynchedEntityData.defineId(CerberusBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_GALLOPING =
            SynchedEntityData.defineId(CerberusBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_HEAD_ANIM_LOCKED =
            SynchedEntityData.defineId(CerberusBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> DATA_GROUP_ID =
            SynchedEntityData.defineId(CerberusBossEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> DATA_GROUP_TOTAL_HP =
            SynchedEntityData.defineId(CerberusBossEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_GROUP_MAX_HP =
            SynchedEntityData.defineId(CerberusBossEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_GROUP_ALIVE_COUNT =
            SynchedEntityData.defineId(CerberusBossEntity.class, EntityDataSerializers.INT);

    public static final int CUSTOM_DEATH_DURATION = 55;
    public static final int MELEE_INTERVAL_TICKS = 60;
    public static final int MAGIC_INTERVAL_TICKS = 160;

    private static volatile boolean debugLoggingEnabled = false;

    // --- Trạng thái Nhóm, Overdrive (<40%) & Phase 2 Split (<=5%) ---
    private UUID groupId = UUID.randomUUID();
    private boolean hasTriggeredOverdrive = false;
    private int overdriveIntroTicks = 0;
    private boolean hasSplit = false;
    private boolean splitChildrenSpawned = false;
    private boolean finalGroupDeath = true;
    private boolean forceKilledBySharedPool = false;

    private Vec3 splitOriginPos = Vec3.ZERO;
    private final Vec3[] splitLandingTargets = { Vec3.ZERO, Vec3.ZERO, Vec3.ZERO };

    // --- Cooldowns & Runtime ---
    private final Map<SkillState, Integer> skillCooldowns = new EnumMap<>(SkillState.class);
    private int globalSkillRestTicks = 16;
    private int meleeCooldownTicks = 24;
    private int magicCooldownTicks = 80;
    private int activeSkillWatchdogTicks = 0;
    private int outOfCombatTicks = 0;
    private int targetRefreshTicks = 0;
    private int footstepStrideTicks = 0;

    // --- Guard / Parry / Backstep Runtime Trackers ---
    private int phalanxCooldownTicks = 0;
    private int phalanxReflectDebounce = 0;
    private int parryCooldownTicks = 0;
    private int backstepCooldownTicks = 0;
    private int consecutiveCloseHits = 0;
    private long lastCloseHitTick = -100L;

    public boolean pendingMoltenPhalanx = false;
    public boolean pendingTripleHornParry = false;
    public boolean pendingHellhoundBackstep = false;
    public boolean pendingChainTriBreath = false;
    @Nullable
    public UUID counterAttackerId = null;

    private record RecentDamage(long tick, float amount) {}
    private final Deque<RecentDamage> recentDamageWindow = new ArrayDeque<>();

    // --- Overdrive Flame Blade Waves (12 blocks trên mọi đòn đánh thường!) ---
    private static final class ActiveOverdriveWave {
        Vec3 pos;
        final Vec3 dir;
        final float damage;
        double traveled = 0.0;
        final double maxDist = 12.0;
        final Set<UUID> hit = new HashSet<>();

        ActiveOverdriveWave(Vec3 pos, Vec3 dir, float damage) {
            this.pos = pos;
            this.dir = dir;
            this.damage = damage;
        }
    }
    private final List<ActiveOverdriveWave> activeOverdriveWaves = new ArrayList<>();

    // --- Client Cache (zero-allocation bone pos storage) ---
    private final Vec3[] clientHeadWorldPositions = new Vec3[HEAD_COUNT];
    private final double[] clientHeadPosX = new double[HEAD_COUNT];
    private final double[] clientHeadPosY = new double[HEAD_COUNT];
    private final double[] clientHeadPosZ = new double[HEAD_COUNT];
    private final boolean[] clientHeadPosValid = new boolean[HEAD_COUNT];
    private final boolean[] clientHeadPosDirty = new boolean[HEAD_COUNT];
    private final float[] clientTrackedHeadYawDeg = new float[HEAD_COUNT];
    private final float[] clientTrackedHeadPitchDeg = new float[HEAD_COUNT];
    private final float[] clientHeadTrackWeights = new float[]{1.0f, 1.0f, 1.0f};
    private int lastClientActionNonce = -1;
    private volatile boolean pendingClientHeadReset = false;

    @SuppressWarnings("this-escape")
    public CerberusBossEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level, BossEvent.BossBarColor.YELLOW);
        this.moveControl = new CerberusSmoothMoveControl(this);
        this.xpReward = 260;
        for (SkillState s : SkillState.values()) {
            skillCooldowns.put(s, 0);
        }
        this.entityData.set(DATA_GROUP_ID, this.groupId.toString());
        initializeBossHealth((float) CerberusConfig.get().maxHealth);
        this.refreshDimensions();
    }

    public static boolean isDebugLoggingEnabled() {
        return debugLoggingEnabled || CerberusConfig.get().debugRotationLogs;
    }

    public static void setDebugLoggingEnabled(boolean enabled) {
        debugLoggingEnabled = enabled;
    }

    // =========================================================================
    // SINGLE UNIFIED GECKOLIB 4.8.3 ANIMATION CONTROLLER (0-TICK SYNC)
    // =========================================================================
    private static RawAnimation resolveStateAnimation(SkillState st) {
        return switch (st) {
            case TRIPLE_ALTERNATING_BITE -> ANIM_TRIPLE_BITE;
            case MAGMA_CLAW_SWIPE -> ANIM_MAGMA_CLAW;
            case CROSS_CLAW_REND -> ANIM_CROSS_CLAW;
            case HELLHOUND_POUNCE -> ANIM_POUNCE;
            case MOLTEN_TAIL_WHIP -> ANIM_TAIL_WHIP;
            case TRIPLE_HORN_UPPERCUT -> ANIM_UPPERCUT;
            case CERBERUS_TRI_BREATH -> ANIM_TRI_BREATH;
            case TARTARUS_MAGMA_PRISON -> ANIM_TARTARUS_PRISON;
            case HELLFIRE_METEOR_BARRAGE -> ANIM_METEOR_BARRAGE;
            case TRINITY_HELL_BEAM -> ANIM_TRINITY_BEAM;
            case INFERNAL_MAELSTROM_SPIN -> ANIM_MAELSTROM_SPIN;
            case CHAINS_OF_HADES -> ANIM_CHAINS_HADES;
            case CHTHONIC_SHOCKWAVE -> ANIM_CHTHONIC_SHOCKWAVE;
            case CERBERUS_OVERDRIVE, PHASE_SPLIT -> ANIM_OVERDRIVE;
            case MOLTEN_PHALANX_GUARD -> ANIM_MOLTEN_PHALANX;
            case TRIPLE_HORN_PARRY -> ANIM_HORN_PARRY;
            case HELLHOUND_BACKSTEP -> ANIM_BACKSTEP;
            case LAND_SPAWN -> ANIM_LAND_SPAWN;
            case DEATH -> ANIM_DEATH;
            default -> ANIM_COMBAT_IDLE;
        };
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 3, state -> {
            if (!this.isAlive() || this.deathTime > 0 || getSkillState() == SkillState.DEATH) {
                return state.setAndContinue(ANIM_DEATH);
            }
            SkillState st = getSkillState();
            if (st != SkillState.IDLE) {
                int nonce = getActionNonce();
                if (nonce != this.lastClientActionNonce) {
                    this.lastClientActionNonce = nonce;
                    state.getController().forceAnimationReset();
                }
                return state.setAndContinue(resolveStateAnimation(st));
            }
            if (isCerberusSleeping()) {
                return state.setAndContinue(ANIM_SLEEP_REST);
            }
            if (isGallopSprinting()) {
                return state.setAndContinue(ANIM_GALLOP_SPRINT);
            }
            if (state.isMoving() || this.getDeltaMovement().horizontalDistanceSqr() > 0.0020) {
                return state.setAndContinue(ANIM_WALK);
            }
            return state.setAndContinue(ANIM_COMBAT_IDLE);
        }).setAnimationSpeedHandler(anim -> {
            if (anim.getSkillState() != SkillState.IDLE && !anim.isTransitioningPhase()) {
                return (double) anim.getSyncedActionAnimSpeed();
            }
            if (anim.getSkillState() == SkillState.IDLE && !anim.isCerberusSleeping()
                    && (anim.isGallopSprinting() || anim.getDeltaMovement().horizontalDistanceSqr() > 0.0020)) {
                return anim.isOverdriveActive() ? 1.42 : 1.22;
            }
            return 1.0;
        }));
    }

    /**
     * Khởi chạy skill nguyên tử trong ĐÚNG 1 SERVER TICK (đồng bộ cùng 1 gói SynchedEntityData:
     * `DATA_SKILL_STATE` + `DATA_ACTION_ANIM_SPEED` + `DATA_ACTION_NONCE++`) -> loại bỏ 100% độ trễ
     * reset animation 2 tick giữa selector và goal!
     */
    public void startSkill(SkillState state) {
        if (!this.level().isClientSide) {
            float speed = com.abyssalrpg.entity.mythic.cerberus.CerberusAttackTiming.getAnimSpeed(state, isOverdriveActive());
            this.getNavigation().stop();
            this.setCerberusSleeping(false);
            this.setGallopSprinting(false);
            this.setHeadAnimationLocked(true);
            this.setSyncedActionAnimSpeed(speed);
            this.setSkillState(state);
            this.entityData.set(DATA_ACTION_NONCE, this.entityData.get(DATA_ACTION_NONCE) + 1);
            this.activeSkillWatchdogTicks = 0;
        }
    }

    public void playActionAnim(String animKey, float speed) {
        if (!this.level().isClientSide) {
            setSyncedActionAnimSpeed(speed);
            this.entityData.set(DATA_ACTION_NONCE, this.entityData.get(DATA_ACTION_NONCE) + 1);
            this.activeSkillWatchdogTicks = 0;
        }
    }

    public void clearSyncedActionState() {
        setHeadAnimationLocked(false);
        setGallopSprinting(false);
        setSyncedActionAnimSpeed(1.0f);
        setSkillState(SkillState.IDLE);
        this.activeSkillWatchdogTicks = 0;
    }

    // =========================================================================
    // SYNCHED DATA, FORM, SCALE & GROUP ACCESSORS
    // =========================================================================
    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_FORM, CerberusForm.TRIPLE.id());
        builder.define(DATA_SKILL_STATE, SkillState.IDLE.id);
        builder.define(DATA_HAS_SPLIT, false);
        builder.define(DATA_SPLIT_STAGE, 0);
        builder.define(DATA_OVERDRIVE, false);
        builder.define(DATA_ACTION_ANIM_SPEED, 1.0f);
        builder.define(DATA_ACTION_NONCE, 0);
        builder.define(DATA_SLEEPING, false);
        builder.define(DATA_GALLOPING, false);
        builder.define(DATA_HEAD_ANIM_LOCKED, false);
        builder.define(DATA_GROUP_ID, "");
        builder.define(DATA_GROUP_TOTAL_HP, (float) CerberusConfig.get().maxHealth);
        builder.define(DATA_GROUP_MAX_HP, (float) CerberusConfig.get().maxHealth);
        builder.define(DATA_GROUP_ALIVE_COUNT, 1);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_FORM.equals(key)) {
            this.refreshDimensions();
            if (this.level().isClientSide) {
                this.pendingClientHeadReset = true;
                for (int i = 0; i < HEAD_COUNT; i++) {
                    resetClientHeadTracking(i);
                }
            }
        }
    }

    public boolean consumePendingClientHeadReset() {
        if (this.pendingClientHeadReset) {
            this.pendingClientHeadReset = false;
            return true;
        }
        return false;
    }

    public CerberusForm getCerberusForm() { return CerberusForm.byId(this.entityData.get(DATA_FORM)); }
    public void setCerberusForm(CerberusForm form) {
        this.entityData.set(DATA_FORM, form.id());
        this.refreshDimensions();
        applyFormScaledMovementAttributes();
    }

    public SkillState getSkillState() { return SkillState.byId(this.entityData.get(DATA_SKILL_STATE)); }
    public void setSkillState(SkillState state) { this.entityData.set(DATA_SKILL_STATE, state.id); }

    public boolean hasSplit() { return this.hasSplit || this.entityData.get(DATA_HAS_SPLIT); }
    public int getSplitStage() { return this.entityData.get(DATA_SPLIT_STAGE); }
    public boolean isShadowCloaked() { return false; }

    public float getSyncedActionAnimSpeed() { return Mth.clamp(this.entityData.get(DATA_ACTION_ANIM_SPEED), 0.5f, 2.5f); }
    public void setSyncedActionAnimSpeed(float speed) { this.entityData.set(DATA_ACTION_ANIM_SPEED, Mth.clamp(speed, 0.5f, 2.5f)); }
    public int getActionNonce() { return this.entityData.get(DATA_ACTION_NONCE); }

    public boolean isCerberusSleeping() { return this.entityData.get(DATA_SLEEPING); }
    public void setCerberusSleeping(boolean sleeping) { this.entityData.set(DATA_SLEEPING, sleeping); }

    public boolean isGallopSprinting() { return this.entityData.get(DATA_GALLOPING); }
    public void setGallopSprinting(boolean galloping) { this.entityData.set(DATA_GALLOPING, galloping); }

    public void setHeadAnimationLocked(boolean locked) { this.entityData.set(DATA_HEAD_ANIM_LOCKED, locked); }

    /** Overdrive (<40% HP Pha 1) HOẶC đã tách thành 3 cá thể Cuồng Bạo Pha 2! */
    public boolean isOverdriveActive() {
        return this.hasTriggeredOverdrive || this.entityData.get(DATA_OVERDRIVE)
                || this.hasEnteredPhase2() || this.hasSplit();
    }

    public boolean isBlazingEmissive() {
        SkillState st = getSkillState();
        return isOverdriveActive()
                || isTransitioningPhase()
                || st == SkillState.CERBERUS_TRI_BREATH
                || st == SkillState.TRINITY_HELL_BEAM
                || st == SkillState.INFERNAL_MAELSTROM_SPIN
                || st == SkillState.CERBERUS_OVERDRIVE
                || st == SkillState.PHASE_SPLIT
                || st == SkillState.MOLTEN_PHALANX_GUARD;
    }

    @Override
    public boolean isTransitioningPhase() {
        return super.isTransitioningPhase()
                || this.overdriveIntroTicks > 0
                || getSkillState() == SkillState.CERBERUS_OVERDRIVE
                || getSkillState() == SkillState.PHASE_SPLIT
                || getSkillState() == SkillState.LAND_SPAWN;
    }

    public boolean isHeadLockedByAnimation(int headIdx) {
        if (!this.isAlive() || this.deathTime > 0 || this.isSpawningIn()
                || this.isTransitioningPhase() || isCerberusSleeping() || isGallopSprinting()) {
            return true;
        }
        if (this.entityData.get(DATA_HEAD_ANIM_LOCKED)) {
            return true;
        }
        return getSkillState() != SkillState.IDLE;
    }

    public UUID getGroupId() { return this.groupId; }
    public String getSyncedGroupId() {
        String s = this.entityData.get(DATA_GROUP_ID);
        return (s != null && !s.isEmpty()) ? s : this.groupId.toString();
    }
    public float getSyncedGroupTotalHp() {
        return hasSplit() ? this.entityData.get(DATA_GROUP_TOTAL_HP) : this.getHealth();
    }
    public float getSyncedGroupMaxHp() {
        if (hasSplit()) return Math.max(1.0f, this.entityData.get(DATA_GROUP_MAX_HP));
        return Math.max(1.0f, getBossMaxHealth() > 0f ? getBossMaxHealth() : this.getMaxHealth());
    }
    public int getSyncedGroupAliveCount() {
        return hasSplit() ? this.entityData.get(DATA_GROUP_ALIVE_COUNT) : (this.isAlive() ? 1 : 0);
    }

    public void syncGroupHudState(float totalHp, float totalMax, int aliveCount) {
        this.entityData.set(DATA_GROUP_TOTAL_HP, Math.max(0.0f, totalHp));
        this.entityData.set(DATA_GROUP_MAX_HP, Math.max(1.0f, totalMax));
        this.entityData.set(DATA_GROUP_ALIVE_COUNT, Math.max(0, aliveCount));
    }

    public void syncSharedPoolHealth(float poolHp, float poolMaxHp) {
        setBossMaxHealth(poolMaxHp);
        this.setHealth(Mth.clamp(poolHp, 0.0f, poolMaxHp));
    }

    public void forceKillFromSharedPool(DamageSource source, boolean allowRewards) {
        this.forceKilledBySharedPool = true;
        this.finalGroupDeath = allowRewards;
        this.setHealth(0.0f);
        this.die(source);
    }

    public void beginPackHuntSlot(LivingEntity target, int slotIdx, int delayTicks) {}

    @Nullable
    public EncounterGroup getGroup() {
        if (this.level() instanceof ServerLevel sl) {
            return CerberusGroupManager.get(sl.getServer()).getOrCreateGroup(this.groupId);
        }
        return null;
    }

    // --- Scale động theo Form (1.0x TRIPLE / 0.75x Phase 2 Single) ---
    public float getFormScaleRatio() {
        return getCerberusForm().isSplitSingle() ? CerberusConfig.get().splitScaleFactor : 1.0f;
    }

    public float getEffectiveScale() {
        CerberusConfig cfg = CerberusConfig.get();
        return cfg.scale * cfg.visualScaleMultiplier * getFormScaleRatio();
    }

    public float getRelativeScaleFactor() { return getEffectiveScale() / SCALE; }
    public float getGameplayScale() { return GAMEPLAY_REACH_UNIT * getRelativeScaleFactor(); }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return super.getDefaultDimensions(pose).scale(getRelativeScaleFactor());
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        float sc = getGameplayScale();
        return this.getBoundingBox().inflate(10.0 * sc, 6.0 * sc, 10.0 * sc);
    }

    private void applyFormScaledMovementAttributes() {
        CerberusConfig cfg = CerberusConfig.get();
        float sf = getRelativeScaleFactor();
        setAttr(Attributes.FOLLOW_RANGE, cfg.detectionRadius * Math.max(0.65f, sf));
        setAttr(Attributes.STEP_HEIGHT, cfg.stepHeight * Math.max(0.60f, sf));
    }

    // =========================================================================
    // TỌA ĐỘ 3D CHUẨN XÁC CỦA 3 MÕM, ĐUÔI & 4 BÀN CHÂN (KHỚP 100% GECKOLIB)
    // =========================================================================
    public Vec3 cerberusModelPointToWorld(float modelX, float modelY, float modelZ) {
        double unitScale = (BASE_RENDER_SCALE * getEffectiveScale()) / 16.0;
        double rad = this.yBodyRot * Mth.DEG_TO_RAD;
        double fwdX = -Math.sin(rad);
        double fwdZ = Math.cos(rad);
        double leftX = Math.cos(rad);
        double leftZ = Math.sin(rad);

        double wx = this.getX() + (leftX * (-modelX) + fwdX * (-modelZ)) * unitScale;
        double wy = this.getY() + (modelY * unitScale);
        double wz = this.getZ() + (leftZ * (-modelX) + fwdZ * (-modelZ)) * unitScale;
        return new Vec3(wx, wy, wz);
    }

    public Vec3 getBodyForwardHorizontal() {
        double rad = this.yBodyRot * Mth.DEG_TO_RAD;
        return new Vec3(-Math.sin(rad), 0.0, Math.cos(rad)).normalize();
    }

    public Vec3 getBodyRightHorizontal() {
        Vec3 fwd = getBodyForwardHorizontal();
        return new Vec3(-fwd.z, 0.0, fwd.x).normalize();
    }

    public Vec3 getHeadWorldPosition(int headIdx) {
        int idx = getCerberusForm().isSplitSingle()
                ? SINGLE_ACTIVE_HEAD_INDEX
                : Mth.clamp(headIdx, 0, HEAD_COUNT - 1);
        if (this.level().isClientSide && clientHeadPosValid[idx]) {
            if (clientHeadPosDirty[idx] || clientHeadWorldPositions[idx] == null) {
                clientHeadWorldPositions[idx] = new Vec3(clientHeadPosX[idx], clientHeadPosY[idx], clientHeadPosZ[idx]);
                clientHeadPosDirty[idx] = false;
            }
            return clientHeadWorldPositions[idx];
        }
        float[] pivot = HEAD_MODEL_MOUTH_PIVOTS[idx];
        return cerberusModelPointToWorld(pivot[0], pivot[1], pivot[2]);
    }

    public Vec3 getTrinityCenterMouthPosition() {
        return cerberusModelPointToWorld(0.0f, 34.5f, -66.0f);
    }

    public Vec3 getTailFireWorldPosition() {
        return cerberusModelPointToWorld(TAIL_FIRE_MODEL_PIVOT[0], TAIL_FIRE_MODEL_PIVOT[1], TAIL_FIRE_MODEL_PIVOT[2]);
    }

    public Vec3 getTailTipWorldPosition() {
        return cerberusModelPointToWorld(TAIL_TIP_MODEL_PIVOT[0], TAIL_TIP_MODEL_PIVOT[1], TAIL_TIP_MODEL_PIVOT[2]);
    }

    public Vec3 getFootPadWorldPosition(int idx) {
        float[] p = FOOT_PAD_MODEL_PIVOTS[Math.floorMod(idx, FOOT_PAD_MODEL_PIVOTS.length)];
        return cerberusModelPointToWorld(p[0], p[1], p[2]);
    }

    public void updateClientHeadWorldPosition(int headIdx, double wx, double wy, double wz) {
        if (headIdx >= 0 && headIdx < HEAD_COUNT) {
            this.clientHeadPosX[headIdx] = wx;
            this.clientHeadPosY[headIdx] = wy;
            this.clientHeadPosZ[headIdx] = wz;
            this.clientHeadPosValid[headIdx] = true;
            this.clientHeadPosDirty[headIdx] = true;
        }
    }

    public void stepClientHeadTracking(int headIdx, float targetYawDeg, float targetPitchDeg,
                                       float maxYawDeg, float maxPitchDeg, boolean locked, float dtSec) {
        if (headIdx < 0 || headIdx >= HEAD_COUNT) return;
        clientHeadTrackWeights[headIdx] = SmoothAnimMath.expDamp(
                clientHeadTrackWeights[headIdx], locked ? 0.0f : 1.0f, 13.0f, dtSec);
        float goalYaw = locked ? 0.0f : targetYawDeg;
        float goalPitch = locked ? 0.0f : targetPitchDeg;
        clientTrackedHeadYawDeg[headIdx] = Mth.clamp(
                SmoothAnimMath.expDampAngle(clientTrackedHeadYawDeg[headIdx], goalYaw, 10.0f, dtSec),
                -maxYawDeg, maxYawDeg);
        clientTrackedHeadPitchDeg[headIdx] = Mth.clamp(
                SmoothAnimMath.expDamp(clientTrackedHeadPitchDeg[headIdx], goalPitch, 10.0f, dtSec),
                0.0f, maxPitchDeg);
    }

    public float getClientHeadTrackWeight(int headIdx) {
        return (headIdx >= 0 && headIdx < HEAD_COUNT) ? clientHeadTrackWeights[headIdx] : 0.0f;
    }

    public void resetClientHeadTracking(int headIdx) {
        if (headIdx < 0 || headIdx >= HEAD_COUNT) return;
        clientTrackedHeadYawDeg[headIdx] = 0.0f;
        clientTrackedHeadPitchDeg[headIdx] = 0.0f;
        clientHeadTrackWeights[headIdx] = 0.0f;
    }

    public float getClientTrackedHeadYawDeg(int headIdx) {
        return (headIdx >= 0 && headIdx < HEAD_COUNT) ? clientTrackedHeadYawDeg[headIdx] : 0.0f;
    }

    public float getClientTrackedHeadPitchDeg(int headIdx) {
        return (headIdx >= 0 && headIdx < HEAD_COUNT) ? clientTrackedHeadPitchDeg[headIdx] : 0.0f;
    }

    // =========================================================================
    // SMOOTH MOVE CONTROL CHỐNG QUAY VÒNG & NAVIGATION
    // =========================================================================
    private static final class CerberusSmoothMoveControl extends MoveControl {
        private final CerberusBossEntity boss;

        CerberusSmoothMoveControl(CerberusBossEntity boss) {
            super(boss);
            this.boss = boss;
        }

        @Override
        public void tick() {
            if (boss.isRotationLocked() || boss.getSkillState() != SkillState.IDLE) {
                this.operation = Operation.WAIT;
                this.mob.setZza(0.0f);
                this.mob.setXxa(0.0f);
                return;
            }
            if (this.operation != Operation.MOVE_TO) {
                this.mob.setZza(0.0f);
                return;
            }
            this.operation = Operation.WAIT;

            double dx = this.wantedX - this.mob.getX();
            double dy = this.wantedY - this.mob.getY();
            double dz = this.wantedZ - this.mob.getZ();
            double horizSq = dx * dx + dz * dz;
            if (horizSq < 0.36) {
                this.mob.setZza(0.0f);
                return;
            }

            float targetYaw = wrapAngle((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f);
            float maxTurn = boss.isOverdriveActive() ? 15.0f : 12.0f;
            float newYaw = approachAngle(this.mob.getYRot(), targetYaw, maxTurn);
            float newBody = approachAngle(this.mob.yBodyRot, newYaw, maxTurn * 0.92f);
            float rawHead = approachAngle(this.mob.yHeadRot, targetYaw, maxTurn * 1.15f);
            float clampedRelHead = Mth.clamp(Mth.wrapDegrees(rawHead - newBody), -40.0f, 40.0f);
            float newHead = wrapAngle(newBody + clampedRelHead);

            this.mob.setYRot(newYaw);
            this.mob.yRotO = alignPrevAngle(this.mob.yRotO, newYaw);
            this.mob.yBodyRot = newBody;
            this.mob.yBodyRotO = alignPrevAngle(this.mob.yBodyRotO, newBody);
            this.mob.yHeadRot = newHead;
            this.mob.yHeadRotO = alignPrevAngle(this.mob.yHeadRotO, newHead);

            float yawDiff = Math.abs(Mth.wrapDegrees(targetYaw - newYaw));
            float turnBrake = (yawDiff > 50.0f) ? Mth.clamp(1.0f - (yawDiff - 50.0f) / 130.0f, 0.25f, 1.0f) : 1.0f;
            float speed = (float) (this.speedModifier * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED)) * turnBrake;
            this.mob.setSpeed(speed);

            if (dy > this.mob.maxUpStep() && horizSq < Math.max(4.0, this.mob.getBbWidth() * this.mob.getBbWidth())) {
                this.mob.getJumpControl().jump();
            }
        }
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new LargeGeoGroundNavigation(this, level);
    }

    @Override
    protected int getDefaultSpawnEggFloor() {
        return 14;
    }

    @Override
    protected Component getStandaloneBossTitle() {
        CerberusForm form = getCerberusForm();
        if (form.isSplitSingle()) {
            return Component.literal("🔥 Cerberus — " + form.roleSubtitle() + " 🔥")
                    .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(form.accentRgb())).withBold(true));
        }
        if (isOverdriveActive()) {
            return Component.literal("🔥 CERBERUS — CUỒNG NỘ TAM THỦ 🔥")
                    .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(0xFF2E2E)).withBold(true));
        }
        return Component.literal("🔥 Cerberus — Chúa Tể Ba Đầu 🔥")
                .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(0xFF8C1A)).withBold(true));
    }

    public static AttributeSupplier.Builder createBossAttributes() {
        CerberusConfig cfg = CerberusConfig.get();
        float scaleMult = cfg.visualScaleMultiplier;
        return createBaseBossAttributes()
                .add(Attributes.MAX_HEALTH, Math.min(VANILLA_SAFE_MAX_HEALTH_ATTR, cfg.maxHealth))
                .add(Attributes.ATTACK_DAMAGE, cfg.meleeDamage)
                .add(Attributes.ARMOR, cfg.armor)
                .add(Attributes.ARMOR_TOUGHNESS, cfg.armorToughness)
                .add(Attributes.MOVEMENT_SPEED, cfg.baseMoveSpeed)
                .add(Attributes.FOLLOW_RANGE, cfg.detectionRadius * scaleMult)
                .add(Attributes.STEP_HEIGHT, cfg.stepHeight * scaleMult)
                .add(Attributes.KNOCKBACK_RESISTANCE, cfg.knockbackResistance);
    }

    @Override
    public void configureForFloor(int floor, BlockPos arenaCenter, boolean dungeonBoss) {
        super.configureForFloor(floor, arenaCenter, dungeonBoss);
        CerberusConfig cfg = CerberusConfig.get();
        setAttr(Attributes.MAX_HEALTH, Math.min(VANILLA_SAFE_MAX_HEALTH_ATTR, cfg.maxHealth));
        setAttr(Attributes.ATTACK_DAMAGE, cfg.meleeDamage);
        setAttr(Attributes.ARMOR, cfg.armor);
        setAttr(Attributes.ARMOR_TOUGHNESS, cfg.armorToughness);
        setAttr(Attributes.KNOCKBACK_RESISTANCE, cfg.knockbackResistance);
        setAttr(Attributes.MOVEMENT_SPEED, cfg.baseMoveSpeed);
        setAttr(Attributes.SCALE, 1.0);
        applyFormScaledMovementAttributes();

        if (this.hasEnteredPhase2 || getCerberusForm().isSplitSingle()) {
            this.phase = 2;
            applyPhase2Modifiers();
            EncounterGroup grp = getGroup();
            float targetMax = (grp != null) ? grp.getIndividualTargetMaxHp() : (float) (cfg.maxHealth * cfg.phase2StatMultiplier / 3.0);
            setBossMaxHealth(targetMax);
            if (this.getHealth() > targetMax) this.setHealth(targetMax);
            this.bossEvent.setColor(BossEvent.BossBarColor.RED);
        } else {
            initializeBossHealth((float) cfg.maxHealth);
            this.bossEvent.setColor(BossEvent.BossBarColor.YELLOW);
        }
        Component title = getStandaloneBossTitle();
        if (title != null) this.setCustomName(title);
        snapSyncPrevAngles();
        if (this.level() instanceof ServerLevel sl) {
            CerberusGroupManager.get(sl.getServer()).getOrCreateGroup(this.groupId).registerMember(this);
        }
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new BossLockGoal(this));
        this.goalSelector.addGoal(0, new FloatGoal(this));
        CerberusSkillGoals.registerAll(this, this.goalSelector);
        this.goalSelector.addGoal(7, new SafeLookAtPlayerGoal(this, 64.0f));
        this.goalSelector.addGoal(8, new SafeRandomLookGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    // =========================================================================
    // ĐỠ ĐÒN, PHẢN CÔNG, OVERDRIVE (<40% HP) & CHẶN CHẾT PHASE 2 TÁCH 3 CÁ THỂ (<=5% HP)
    // =========================================================================
    private float getOverdriveTriggerThreshold() {
        return Math.max(1.0f, this.getMaxHealth() * (float) CerberusConfig.get().overdriveTriggerHpRatio);
    }

    private float getPhase2SplitThreshold() {
        return Math.max(1.0f, this.getMaxHealth() * (float) CerberusConfig.get().phase2TriggerHpRatio);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        if (source.is(DamageTypeTags.IS_FIRE)
                || source.is(DamageTypeTags.IS_FALL)
                || source.is(DamageTypes.IN_WALL)) {
            return false;
        }
        if (this.isSpawningIn() || this.isTransitioningPhase() || getSplitStage() == 2) {
            return false;
        }

        if (this.isCerberusSleeping()) {
            this.setCerberusSleeping(false);
            this.outOfCombatTicks = 0;
        }

        CerberusConfig cfg = CerberusConfig.get();
        LivingEntity attacker = (source.getEntity() instanceof LivingEntity le) ? le : null;
        float rawIncoming = amount;

        // --- GUARD 1: GIÁP NHAM THẠCH TAM ĐẦU (Molten Phalanx Guard) ---
        if (getSkillState() == SkillState.MOLTEN_PHALANX_GUARD && this.level() instanceof ServerLevel sl) {
            boolean fromFront = true;
            if (attacker != null) {
                Vec3 toAttacker = horizontalAimToward(attacker, getBodyForwardHorizontal());
                fromFront = toAttacker.dot(getBodyForwardHorizontal()) > -0.15;
            }
            if (fromFront) {
                amount = rawIncoming * (1.0f - cfg.moltenPhalanxDamageReduction);
                if (attacker != null && attacker.isAlive() && this.phalanxReflectDebounce <= 0) {
                    this.phalanxReflectDebounce = 12;
                    triggerMoltenPhalanxReflect(sl, attacker, rawIncoming);
                }
            }
        }

        // --- GUARD 2: TAM GIÁC GẠT KIẾM (Triple-Horn Parry) ---
        if (attacker != null && attacker.isAlive() && !source.is(DamageTypeTags.IS_PROJECTILE)
                && getSkillState() == SkillState.IDLE && this.level() instanceof ServerLevel sl) {
            double dist = this.distanceTo(attacker);
            if (dist <= 12.5) {
                long now = sl.getGameTime();
                if (now - this.lastCloseHitTick <= 50L) this.consecutiveCloseHits++;
                else this.consecutiveCloseHits = 1;
                this.lastCloseHitTick = now;

                boolean readyToAttackSoon = this.meleeCooldownTicks <= 12 || this.magicCooldownTicks <= 12;
                float parryChance = Math.min(0.24f, cfg.tripleHornParryChance);
                if (!readyToAttackSoon && this.consecutiveCloseHits >= 3 && this.parryCooldownTicks <= 0
                        && this.random.nextFloat() < parryChance) {
                    this.consecutiveCloseHits = 0;
                    this.parryCooldownTicks = Math.max(160, cfg.tripleHornParryCooldown);
                    this.pendingTripleHornParry = true;
                    this.counterAttackerId = attacker.getUUID();

                    Vec3 clashPos = getHeadWorldPosition(2).lerp(attacker.position().add(0.0, 1.2, 0.0), 0.50);
                    Vec3 dir = horizontalAimToward(attacker, getBodyForwardHorizontal());
                    ModNetworking.sendCerberusVfxNearby(sl, CerberusVfxPayload.KIND_PARRY_CLANG, clashPos, dir, 3.8f, 1);
                    sl.playSound(null, this.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 2.5f, 1.48f);
                    sl.playSound(null, this.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 2.6f, 1.15f);

                    attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 1, false, true, true));
                    attacker.setDeltaMovement(dir.x * 0.45, 0.16, dir.z * 0.45);
                    attacker.hurtMarked = true;
                    return false;
                }
            }
        }

        // --- CHẶN CHẾT PHA 1 -> BẮT ĐẦU CHUỖI PHÂN THÂN PHASE 2 TÁCH 3 CÁ THỂ (<= 5% HP hoặc đòn chí mạng!) ---
        if (!this.hasEnteredPhase2 && !this.hasSplit() && this.level() instanceof ServerLevel serverLevel) {
            float splitHp = getPhase2SplitThreshold();
            float estDmg = estimatePostArmorDamage(source, amount);
            if (this.getHealth() - estDmg <= splitHp) {
                this.setHealth(Math.max(1.0f, Math.min(this.getHealth(), splitHp)));
                beginPhase2SplitTransition(serverLevel);
                return false;
            }
        }

        float hpBefore = this.getHealth();
        boolean applied = super.hurt(source, amount);

        if (applied && this.isAlive() && this.level() instanceof ServerLevel serverLevel) {
            float actualLost = Math.max(0.0f, hpBefore - this.getHealth());

            // Kiểm tra dự phòng Phase 2 Split (<= 5% HP)
            if (!this.hasEnteredPhase2 && !this.hasSplit() && this.getHealth() <= getPhase2SplitThreshold()) {
                this.setHealth(Math.max(1.0f, this.getHealth()));
                beginPhase2SplitTransition(serverLevel);
                return true;
            }

            // Kiểm tra Cuồng Nộ Tam Thủ (Overdrive ở < 40% HP trong Pha 1!)
            if (!this.hasTriggeredOverdrive && !this.hasSplit() && this.getHealth() <= getOverdriveTriggerThreshold()) {
                beginOverdriveTransition(serverLevel);
                return true;
            }

            // Đồng bộ quỹ máu chung SHARED_POOL ở Phase 2
            if (this.hasSplit()) {
                EncounterGroup group = getGroup();
                if (group != null && group.getHealthMode() == CerberusConfig.SplitHealthMode.SHARED_POOL
                        && !group.isApplyingSharedPoolDamage() && actualLost > 0.0f) {
                    group.applySharedPoolDamage(serverLevel, this, source, actualLost);
                }
            }

            // --- GUARD 3: BẬT NHẢY BÙNG NỔ (> 15% HP trong 2.0s) ---
            if (actualLost > 0.0f && getSkillState() != SkillState.HELLHOUND_BACKSTEP
                    && !this.isTransitioningPhase()) {
                long now = serverLevel.getGameTime();
                this.recentDamageWindow.addLast(new RecentDamage(now, actualLost));
                while (!this.recentDamageWindow.isEmpty() && now - this.recentDamageWindow.peekFirst().tick() > 40L) {
                    this.recentDamageWindow.removeFirst();
                }
                float sumLost = 0.0f;
                for (RecentDamage rd : this.recentDamageWindow) sumLost += rd.amount();
                if (sumLost > this.getMaxHealth() * cfg.hellhoundBackstepHpThreshold && this.backstepCooldownTicks <= 0) {
                    this.recentDamageWindow.clear();
                    this.backstepCooldownTicks = cfg.hellhoundBackstepCooldown;
                    this.pendingHellhoundBackstep = true;
                    if (attacker != null) this.counterAttackerId = attacker.getUUID();
                    if (getSkillState() != SkillState.IDLE) {
                        clearSyncedActionState();
                    }
                    return true;
                }
            }

            boolean readyToAttackSoon = this.meleeCooldownTicks <= 12 || this.magicCooldownTicks <= 12;
            if (!readyToAttackSoon && attacker != null && getSkillState() == SkillState.IDLE && this.phalanxCooldownTicks <= 0
                    && !this.pendingTripleHornParry && !this.pendingHellhoundBackstep && !this.pendingMoltenPhalanx
                    && this.consecutiveCloseHits >= 4 && this.random.nextFloat() < 0.25f) {
                this.consecutiveCloseHits = 0;
                this.phalanxCooldownTicks = Math.max(200, cfg.moltenPhalanxCooldown);
                this.pendingMoltenPhalanx = true;
                this.counterAttackerId = attacker.getUUID();
            }
        }
        return applied;
    }

    private void triggerMoltenPhalanxReflect(ServerLevel level, LivingEntity attacker, float rawDamage) {
        CerberusConfig cfg = CerberusConfig.get();
        float reflectDmg = Mth.clamp(rawDamage * cfg.moltenPhalanxReflectRatio, 4.0f, 24.0f);
        Vec3 fwd = getBodyForwardHorizontal();
        Vec3 shieldPos = getTrinityCenterMouthPosition().add(fwd.scale(1.4));

        ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_PHALANX_REFLECT, shieldPos, fwd, 5.2f, 1);
        level.playSound(null, this.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.8f, 1.15f);
        level.playSound(null, attacker.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 2.0f, 0.90f);

        KatanaCombatHandler.runUnparryableMagic(() ->
                attacker.hurt(this.damageSources().inFire(), reflectDmg));
        attacker.igniteForSeconds(3);

        Vec3 push = horizontalAimToward(attacker, fwd);
        attacker.setDeltaMovement(push.x * 0.95, 0.30, push.z * 0.95);
        attacker.hurtMarked = true;
    }

    // =========================================================================
    // CUỒNG NỘ TAM THỦ (OVERDRIVE Ở < 40% HP PHA 1)
    // =========================================================================
    public void beginOverdriveTransition(ServerLevel level) {
        if (this.hasTriggeredOverdrive || this.hasSplit()) return;
        CerberusConfig cfg = CerberusConfig.get();

        this.hasTriggeredOverdrive = true;
        this.pendingMoltenPhalanx = false;
        this.pendingTripleHornParry = false;
        this.pendingHellhoundBackstep = false;
        this.pendingChainTriBreath = false;
        this.consecutiveCloseHits = 0;
        this.entityData.set(DATA_OVERDRIVE, true);
        this.entityData.set(DATA_ENRAGED_VISUAL, true);
        this.setCustomName(getStandaloneBossTitle());

        lockCurrentRotation();
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        this.setCerberusSleeping(false);
        this.setGallopSprinting(false);
        this.setHeadAnimationLocked(true);

        applyPermanentMultiplier(Attributes.MOVEMENT_SPEED, OVERDRIVE_SPEED_MOD_ID, cfg.overdriveMoveSpeedBonus);
        applyPermanentMultiplier(Attributes.ATTACK_DAMAGE, OVERDRIVE_DAMAGE_MOD_ID, 0.25);

        this.overdriveIntroTicks = 40;
        setSkillState(SkillState.CERBERUS_OVERDRIVE);
        playActionAnim("cerberus_overdrive", 1.0f);

        level.playSound(null, this.blockPosition(), ModSounds.CERBERUS_PHASE_CHANGE, SoundSource.HOSTILE, 3.0f, 0.78f);
        ModNetworking.sendShakeNearby(level, this.position(), 88.0, 2.0f, 18);
        announceToNearbyWithRadius(level,
                Component.literal("🔥 CUỒNG NỘ TAM THỦ — CERBERUS BÙNG CHÁY DUNG NHAM (+30% TỐC ĐỘ & KIẾM KHÍ LỬA 12 BLOCKS)! 🔥")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                cfg.bossBarRadius);
    }

    private void tickOverdriveIntro(ServerLevel level) {
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        normalizeAnglesAndSyncPrev();

        int elapsed = 40 - this.overdriveIntroTicks;
        this.overdriveIntroTicks--;

        if (elapsed == 16) {
            ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_OVERDRIVE_BURST,
                    this.position().add(0.0, 0.15, 0.0), Vec3.ZERO, 14.0f, 1);
            level.playSound(null, this.blockPosition(), ModSounds.CERBERUS_ROAR, SoundSource.HOSTILE, 3.4f, 0.65f);
            level.playSound(null, this.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.2f, 0.72f);
            ModNetworking.sendShakeNearby(level, this.position(), 96.0, 2.5f, 18);

            float burstDmg = CerberusConfig.get().overdriveBurstDamage * skillDamageScale();
            damageEntitiesInRadius(level, this.position(), 13.5, burstDmg, 1.45, 0.55, true);
        }

        if (this.overdriveIntroTicks <= 0) {
            this.overdriveIntroTicks = 0;
            clearSyncedActionState();
            snapSyncPrevAngles();
            this.globalSkillRestTicks = 10;
        }
    }

    // =========================================================================
    // PHASE 2: PHÂN THÂN TAM THỦ (5.0s = 100 TICKS -> 3 CẦU LỬA TAM GIÁC -> 3 CÁ THỂ 1 ĐẦU!)
    // =========================================================================
    public void beginPhase2SplitTransition(ServerLevel level) {
        if (this.hasEnteredPhase2 || this.hasSplit()) return;
        CerberusConfig cfg = CerberusConfig.get();

        this.hasEnteredPhase2 = true;
        this.hasTriggeredOverdrive = true;
        this.overdriveIntroTicks = 0;
        this.pendingMoltenPhalanx = false;
        this.pendingTripleHornParry = false;
        this.pendingHellhoundBackstep = false;
        this.pendingChainTriBreath = false;
        this.consecutiveCloseHits = 0;
        this.entityData.set(DATA_HAS_ENTERED_PHASE2, true);
        this.entityData.set(DATA_OVERDRIVE, true);
        this.entityData.set(DATA_ENRAGED_VISUAL, true);
        this.splitChildrenSpawned = false;
        this.splitOriginPos = this.position();

        lockCurrentRotation();
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        this.scheduledActions.clear();
        this.setCerberusSleeping(false);
        this.setGallopSprinting(false);
        this.setHeadAnimationLocked(true);

        // Tính 3 điểm đáp an toàn theo hình tam giác đều quanh người chơi gần nhất
        Player nearest = level.getNearestPlayer(this, cfg.detectionRadius);
        Vec3 anchor = (nearest != null && nearest.isAlive() && !nearest.isSpectator())
                ? nearest.position() : this.position();
        double baseAng = this.getRandom().nextDouble() * Math.PI * 2.0;
        double triRadius = 11.5 * Math.max(1.0, getRelativeScaleFactor());
        for (int i = 0; i < 3; i++) {
            double ang = baseAng + i * (Math.PI * 2.0 / 3.0);
            Vec3 desired = new Vec3(anchor.x + Math.cos(ang) * triRadius, anchor.y, anchor.z + Math.sin(ang) * triRadius);
            this.splitLandingTargets[i] = findSafeLandingPosition(level, desired, this.position(), 8);
        }

        this.transitionStartHp = Math.max(1.0f, this.getHealth());
        this.transitionTotalTicks = Math.max(60, cfg.phaseTransitionTicks); // 100 ticks = 5.0s
        this.entityData.set(DATA_PHASE_TRANS_TICKS, this.transitionTotalTicks);
        this.entityData.set(DATA_SPLIT_STAGE, 1);
        setSkillState(SkillState.PHASE_SPLIT);
        playActionAnim("cerberus_overdrive", 1.0f);

        level.playSound(null, this.blockPosition(), ModSounds.CERBERUS_PHASE_CHANGE, SoundSource.HOSTILE, 3.2f, 0.70f);
        ModNetworking.sendShakeNearby(level, this.position(), 96.0, 2.8f, 32);
        announceToNearbyWithRadius(level,
                Component.literal("⚠ PHASE 2: CERBERUS BỐC CHÁY CUỒNG BẠO — TAM THỦ PHÂN TÁCH THÀNH BA HỎA CẦU! ⚠")
                        .withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                cfg.bossBarRadius);
    }

    private void tickPhase2SplitTransition(ServerLevel level) {
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        normalizeAnglesAndSyncPrev();

        int pTrans = this.entityData.get(DATA_PHASE_TRANS_TICKS);
        int nextTrans = pTrans - 1;
        this.entityData.set(DATA_PHASE_TRANS_TICKS, nextTrans);

        int total = Math.max(60, this.transitionTotalTicks);
        int elapsed = total - nextTrans;
        int stage2Start = (int) Math.round(total * 0.35); // t=35: nổ thành 3 quả cầu lửa
        int stage3Start = (int) Math.round(total * 0.68); // t=68: 3 cầu lửa đáp đất hóa 3 cá thể 1 đầu

        // Cá thể sau khi tách chạy Stage 3 `cerberus_land_spawn` hồi đầy máu và mở AI!
        if (this.hasSplit()) {
            this.entityData.set(DATA_SPLIT_STAGE, 3);
            float prog = Mth.clamp(1.0f - (nextTrans / (float) Math.max(1, total - stage3Start)), 0.0f, 1.0f);
            float targetHp = Mth.lerp(prog, this.transitionStartHp, this.getMaxHealth());
            if (targetHp > this.getHealth()) {
                this.setHealth(Math.min(this.getMaxHealth(), targetHp));
            }
            if (nextTrans <= 0) {
                finishPhase2Unlock();
            }
            return;
        }

        // === STAGE 1 (0..35%): GẦM & BÙNG XOÁY LỬA ===
        if (elapsed < stage2Start) {
            this.entityData.set(DATA_SPLIT_STAGE, 1);
            float u = elapsed / (float) Math.max(1, stage2Start);
            if (elapsed % 5 == 0) {
                float r = (float) ((3.2 + (1.0 - u) * 4.5) * getEffectiveScale());
                ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_SPLIT_SPIRAL,
                        this.position().add(0.0, 0.25 + u * 2.5, 0.0), Vec3.ZERO, r, 0);
            }
            if (elapsed % 12 == 0) {
                ModNetworking.sendShakeNearby(level, this.position(), 88.0, 1.4f, 10);
            }
            return;
        }

        // === STAGE 2 (35%..68%): NỔ THÀNH 3 QUẢ CẦU LỬA BAY HÌNH TAM GIÁC ===
        if (elapsed == stage2Start) {
            this.entityData.set(DATA_SPLIT_STAGE, 2);
            this.noPhysics = true;
            this.splitOriginPos = this.position();

            level.playSound(null, this.blockPosition(), ModSounds.CERBERUS_SPLIT_BURST, SoundSource.HOSTILE, 3.2f, 0.78f);
            ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_SPLIT_EXPLOSION,
                    this.position().add(0.0, 1.0, 0.0), Vec3.ZERO, 13.0f, CerberusForm.ALPHA_HEAD.id());
            ModNetworking.sendShakeNearby(level, this.position(), 96.0, 2.6f, 20);

            CerberusForm[] forms = { CerberusForm.ALPHA_HEAD, CerberusForm.FIRE_HEAD, CerberusForm.SHADOW_HEAD };
            for (int i = 0; i < 3; i++) {
                ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_SPLIT_LAND_CIRCLE,
                        this.splitLandingTargets[i].add(0.0, 0.10, 0.0), Vec3.ZERO, 5.2f, forms[i].id());
            }
        }

        if (elapsed < stage3Start) {
            float u = Mth.clamp((elapsed - stage2Start) / (float) Math.max(1, stage3Start - stage2Start), 0.0f, 1.0f);
            double arcHeight = Math.sin(u * Math.PI) * 9.0;

            Vec3 p0 = splitOriginPos.lerp(splitLandingTargets[0], u).add(0.0, arcHeight, 0.0);
            Vec3 p1 = splitOriginPos.lerp(splitLandingTargets[1], u).add(0.0, arcHeight, 0.0);
            Vec3 p2 = splitOriginPos.lerp(splitLandingTargets[2], u).add(0.0, arcHeight, 0.0);
            this.setPos(p0.x, p0.y, p0.z);

            if (elapsed % 2 == 0) {
                ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_SPLIT_FIREBALL, p0, Vec3.ZERO, 1.8f, CerberusForm.ALPHA_HEAD.id());
                ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_SPLIT_FIREBALL, p1, Vec3.ZERO, 1.8f, CerberusForm.FIRE_HEAD.id());
                ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_SPLIT_FIREBALL, p2, Vec3.ZERO, 1.8f, CerberusForm.SHADOW_HEAD.id());
            }
            return;
        }

        // === STAGE 3 (68%..100%): ĐÁP ĐẤT TÁCH THÀNH 3 CÁ THỂ 1 ĐẦU ===
        if (!this.splitChildrenSpawned) {
            executeTriangleSplitLanding(level, Math.max(20, nextTrans));
        }
        if (nextTrans <= 0) {
            finishPhase2Unlock();
        }
    }

    private void executeTriangleSplitLanding(ServerLevel level, int remainingLockTicks) {
        this.splitChildrenSpawned = true;
        this.noPhysics = false;
        this.hasSplit = true;
        this.entityData.set(DATA_HAS_SPLIT, true);
        this.entityData.set(DATA_SPLIT_STAGE, 3);
        this.entityData.set(DATA_ENRAGED_VISUAL, true);
        this.entityData.set(DATA_OVERDRIVE, true);
        this.phase = 2;

        CerberusConfig cfg = CerberusConfig.get();
        EncounterGroup group = CerberusGroupManager.get(level.getServer()).getOrCreateGroup(this.groupId);
        float totalP2Hp = (float) (cfg.maxHealth * cfg.phase2StatMultiplier);
        group.configurePhase2Split(cfg.splitHealthMode, totalP2Hp);

        Player nearest = level.getNearestPlayer(this, cfg.detectionRadius);
        Vec3 lookTarget = nearest != null ? nearest.position() : this.splitOriginPos;

        // 1. Thực thể gốc hóa thân thành ALPHA_HEAD (Đỏ — Thủ Lĩnh Cận Chiến)
        Vec3 land0 = this.splitLandingTargets[0];
        this.setPos(land0.x, land0.y, land0.z);
        this.setCerberusForm(CerberusForm.ALPHA_HEAD);
        this.applyPhase2Modifiers();
        float eachMax = group.getIndividualTargetMaxHp();
        setBossMaxHealth(eachMax);
        this.transitionStartHp = Math.max(1.0f, eachMax * 0.25f);
        this.setHealth(this.transitionStartHp);
        this.facePositionImmediately(lookTarget);
        this.setCustomName(getStandaloneBossTitle());
        setSkillState(SkillState.LAND_SPAWN);
        playActionAnim("cerberus_land_spawn", 1.0f);
        triggerFireballLandingImpact(level, land0, CerberusForm.ALPHA_HEAD);
        group.registerMember(this);

        // 2. Tạo 2 thực thể con: FIRE_HEAD (Cam Vàng — Hỏa Ngục) & SHADOW_HEAD (Tím — Sát Thủ Kéo Xích)
        CerberusForm[] childForms = { CerberusForm.FIRE_HEAD, CerberusForm.SHADOW_HEAD };
        for (int i = 0; i < 2; i++) {
            Vec3 land = this.splitLandingTargets[i + 1];
            CerberusBossEntity child = ModEntities.CERBERUS.create(level);
            if (child != null) {
                child.moveTo(land.x, land.y, land.z, 0.0f, 0.0f);
                child.initializeAsSplitChild(this.groupId, childForms[i], this.floor, this.arenaCenter, this.dungeonBoss,
                        eachMax, remainingLockTicks, lookTarget);
                level.addFreshEntity(child);
                group.registerMember(child);
            }
            triggerFireballLandingImpact(level, land, childForms[i]);
        }

        group.syncGroupHudToLoadedMembers(level.getServer());
        announceToNearbyWithRadius(level,
                Component.literal("🔥 CERBERUS ĐÃ PHÂN THÂN THÀNH 3 CÁ THỂ CUỒNG BẠO (ALPHA · PYRE · UMBRA)! 🔥")
                        .withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                cfg.bossBarRadius);
    }

    private void initializeAsSplitChild(UUID sharedGroupId, CerberusForm form, int parentFloor,
                                        @Nullable BlockPos parentArena, boolean isDungeon,
                                        float maxHp, int lockTicks, Vec3 facePos) {
        this.configured = true;
        this.groupId = sharedGroupId;
        this.entityData.set(DATA_GROUP_ID, sharedGroupId.toString());
        this.floor = parentFloor;
        this.arenaCenter = parentArena;
        this.dungeonBoss = isDungeon;
        this.phase = 2;
        this.hasEnteredPhase2 = true;
        this.hasTriggeredOverdrive = true;
        this.hasSplit = true;
        this.splitChildrenSpawned = true;
        this.finalGroupDeath = false;

        this.entityData.set(DATA_HAS_ENTERED_PHASE2, true);
        this.entityData.set(DATA_HAS_SPLIT, true);
        this.entityData.set(DATA_OVERDRIVE, true);
        this.entityData.set(DATA_ENRAGED_VISUAL, true);
        this.entityData.set(DATA_SPLIT_STAGE, 3);
        this.entityData.set(DATA_PHASE_TRANS_TICKS, lockTicks);
        this.transitionTotalTicks = CerberusConfig.get().phaseTransitionTicks;
        setSkillState(SkillState.LAND_SPAWN);
        setHeadAnimationLocked(true);

        CerberusConfig cfg = CerberusConfig.get();
        setAttr(Attributes.MAX_HEALTH, Math.min(VANILLA_SAFE_MAX_HEALTH_ATTR, cfg.maxHealth));
        setAttr(Attributes.ATTACK_DAMAGE, cfg.meleeDamage);
        setAttr(Attributes.ARMOR, cfg.armor);
        setAttr(Attributes.ARMOR_TOUGHNESS, cfg.armorToughness);
        setAttr(Attributes.KNOCKBACK_RESISTANCE, cfg.knockbackResistance);
        setAttr(Attributes.MOVEMENT_SPEED, cfg.baseMoveSpeed);
        setAttr(Attributes.SCALE, 1.0);

        setCerberusForm(form);
        applyPhase2Modifiers();
        setBossMaxHealth(maxHp);
        this.transitionStartHp = Math.max(1.0f, maxHp * 0.25f);
        this.setHealth(this.transitionStartHp);
        this.setCustomName(getStandaloneBossTitle());
        this.setCustomNameVisible(true);
        facePositionImmediately(facePos);
        playActionAnim("cerberus_land_spawn", 1.0f);
    }

    private void triggerFireballLandingImpact(ServerLevel level, Vec3 pos, CerberusForm form) {
        level.playSound(null, BlockPos.containing(pos), ModSounds.CERBERUS_ROAR, SoundSource.HOSTILE, 2.5f,
                form == CerberusForm.SHADOW_HEAD ? 1.15f : (form == CerberusForm.FIRE_HEAD ? 0.95f : 0.78f));
        ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_SPLIT_EXPLOSION,
                pos.add(0.0, 0.20, 0.0), Vec3.ZERO, 8.0f, form.id());
        ModNetworking.sendShakeNearby(level, pos, 64.0, 1.75f, 12);

        float landDmg = CerberusConfig.get().splitLandingDamage;
        if (landDmg > 0.01f) {
            damageEntitiesInRadius(level, pos, 5.2, landDmg, 0.65, 0.35, true);
        }
    }

    private void finishPhase2Unlock() {
        this.entityData.set(DATA_SPLIT_STAGE, 0);
        this.entityData.set(DATA_PHASE_TRANS_TICKS, 0);
        this.noPhysics = false;
        this.phase = 2;
        this.setHealth(this.getMaxHealth());
        clearSyncedActionState();
        snapSyncPrevAngles();
        this.globalSkillRestTicks = 12 + this.getRandom().nextInt(14);
        if (this.level() instanceof ServerLevel sl) {
            EncounterGroup grp = getGroup();
            if (grp != null) {
                grp.registerMember(this);
                grp.syncGroupHudToLoadedMembers(sl.getServer());
            }
        }
    }

    private void applyPhase2Modifiers() {
        CerberusConfig cfg = CerberusConfig.get();
        double bonus = Math.max(0.0, cfg.phase2StatMultiplier - 1.0); // +0.5 -> x1.5

        double baseArmor = Math.max(0.0, cfg.armor);
        double maxAllowedArmorBonus = (baseArmor > 0.0) ? Math.max(0.0, (30.0 / baseArmor) - 1.0) : 0.0;
        applyPermanentMultiplier(Attributes.ARMOR, PHASE2_ARMOR_MOD_ID, Math.min(bonus, maxAllowedArmorBonus));

        // Xóa modifier Overdrive cũ trước khi áp Phase 2 để không cộng dồn 2 lần tốc độ!
        removeAttributeModifierIfPresent(Attributes.MOVEMENT_SPEED, OVERDRIVE_SPEED_MOD_ID);
        removeAttributeModifierIfPresent(Attributes.ATTACK_DAMAGE, OVERDRIVE_DAMAGE_MOD_ID);

        applyPermanentMultiplier(Attributes.ATTACK_DAMAGE, PHASE2_DAMAGE_MOD_ID, bonus);
        applyPermanentMultiplier(Attributes.MOVEMENT_SPEED, PHASE2_SPEED_MOD_ID, cfg.overdriveMoveSpeedBonus);
    }

    // =========================================================================
    // KIẾM KHÍ LỬA 12 BLOCKS KHI OVERDRIVE / PHASE 2
    // =========================================================================
    public void launchOverdriveFlameWave(ServerLevel level, Vec3 origin, Vec3 rawDir, int rollStyle) {
        if (!isOverdriveActive()) return;
        Vec3 hDir = new Vec3(rawDir.x, 0.0, rawDir.z);
        if (hDir.lengthSqr() < 1e-4) hDir = getBodyForwardHorizontal();
        else hDir = hDir.normalize();

        double gy = sampleGroundY(level, origin.x, origin.z, origin.y);
        Vec3 startPos = new Vec3(origin.x, gy + 1.55, origin.z);
        float dmg = CerberusConfig.get().overdriveSlashWaveDamage * skillDamageScale();
        this.activeOverdriveWaves.add(new ActiveOverdriveWave(startPos, hDir, dmg));

        ModNetworking.sendCerberusVfxNearby(level, CerberusVfxPayload.KIND_OVERDRIVE_SLASH_WAVE,
                startPos, hDir, 12.0f, rollStyle);
        level.playSound(null, BlockPos.containing(startPos), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 2.0f, 0.78f);
    }

    private void tickActiveOverdriveWaves(ServerLevel level) {
        if (this.activeOverdriveWaves.isEmpty()) return;
        Iterator<ActiveOverdriveWave> it = this.activeOverdriveWaves.iterator();
        while (it.hasNext()) {
            ActiveOverdriveWave w = it.next();
            double step = 1.50;
            Vec3 next = w.pos.add(w.dir.x * step, 0.0, w.dir.z * step);
            double gy = sampleGroundY(level, next.x, next.z, w.pos.y);
            w.pos = new Vec3(next.x, gy + 1.50, next.z);
            w.traveled += step;

            AABB box = new AABB(w.pos.x - 2.6, w.pos.y - 1.6, w.pos.z - 2.6,
                    w.pos.x + 2.6, w.pos.y + 2.2, w.pos.z + 2.6);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, this::isValidBossVictim)) {
                if (w.hit.add(victim.getUUID())) {
                    KatanaCombatHandler.runUnparryableMagic(() ->
                            victim.hurt(this.damageSources().mobAttack(this), w.damage));
                    victim.igniteForSeconds(4);
                    victim.setDeltaMovement(victim.getDeltaMovement().add(w.dir.x * 0.65, 0.22, w.dir.z * 0.65));
                    victim.hurtMarked = true;
                }
            }
            if (w.traveled >= w.maxDist) it.remove();
        }
    }

    // =========================================================================
    // TICK SERVER CHÍNH
    // =========================================================================
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(this.level() instanceof ServerLevel serverLevel)) return;

        CerberusConfig cfg = CerberusConfig.get();
        this.fallDistance = 0.0f;

        if (!this.hasSplit()) {
            syncBossBarPlayers(serverLevel, cfg.bossBarRadius);
        }
        tickActiveOverdriveWaves(serverLevel);

        // Hỗ trợ test trực tiếp bằng /data merge hoặc /damage
        if (!this.hasEnteredPhase2 && !this.hasSplit() && this.isAlive()
                && !this.isSpawningIn() && !this.isTransitioningPhase()) {
            if (this.getHealth() <= getPhase2SplitThreshold()) {
                this.setHealth(Math.max(1.0f, this.getHealth()));
                beginPhase2SplitTransition(serverLevel);
            } else if (!this.hasTriggeredOverdrive && this.getHealth() <= getOverdriveTriggerThreshold()) {
                beginOverdriveTransition(serverLevel);
            }
        }

        // Ưu tiên 1: Chuỗi chuyển Phase 2 tách 3 cá thể (100 ticks)
        if (this.entityData.get(DATA_PHASE_TRANS_TICKS) > 0) {
            tickPhase2SplitTransition(serverLevel);
            return;
        }

        // Ưu tiên 2: Intro bùng nổ Cuồng Nộ Tam Thủ (40 ticks)
        if (this.overdriveIntroTicks > 0) {
            tickOverdriveIntro(serverLevel);
            return;
        }

        // Phân tán mục tiêu khi đã tách 3 cá thể Phase 2 (>= 2 người chơi)
        if (this.hasSplit() && --this.targetRefreshTicks <= 0) {
            this.targetRefreshTicks = 15;
            EncounterGroup group = getGroup();
            if (group != null) {
                Player picked = group.chooseTargetFor(serverLevel, this);
                if (picked != null) {
                    this.setTarget(picked);
                }
            }
        }

        int cdStep = (isOverdriveActive() && this.tickCount % 3 == 0) ? 2 : 1;
        for (SkillState s : SkillState.values()) {
            int cd = skillCooldowns.getOrDefault(s, 0);
            if (cd > 0) skillCooldowns.put(s, Math.max(0, cd - cdStep));
        }
        if (phalanxCooldownTicks > 0) phalanxCooldownTicks--;
        if (phalanxReflectDebounce > 0) phalanxReflectDebounce--;
        if (parryCooldownTicks > 0) parryCooldownTicks--;
        if (backstepCooldownTicks > 0) backstepCooldownTicks--;

        SkillState st = getSkillState();
        if (!this.isTransitioningPhase()) {
            if (!isMeleeState(st) && meleeCooldownTicks > 0) meleeCooldownTicks--;
            if (!isHeavySkillState(st) && magicCooldownTicks > 0) magicCooldownTicks--;
        }
        if (st == SkillState.IDLE && !this.isTransitioningPhase()) {
            if (globalSkillRestTicks > 0) globalSkillRestTicks--;
            activeSkillWatchdogTicks = 0;
        } else if (st != SkillState.CERBERUS_OVERDRIVE && st != SkillState.PHASE_SPLIT
                && st != SkillState.LAND_SPAWN && st != SkillState.DEATH) {
            if (++activeSkillWatchdogTicks > 120) {
                clearSyncedActionState();
            }
        }

        // Quản lý dáng ngủ canh cổng (`cerberus_sleep_rest`) khi không có mục tiêu > 10s
        LivingEntity target = this.getTarget();
        if (target != null && target.isAlive()) {
            this.outOfCombatTicks = 0;
            if (this.isCerberusSleeping()) this.setCerberusSleeping(false);
        } else if (st == SkillState.IDLE && !this.isTransitioningPhase() && !this.isSpawningIn()) {
            if (++this.outOfCombatTicks >= 200 && !this.isCerberusSleeping()) {
                this.setCerberusSleeping(true);
            }
        }

        if (cfg.footstepShakeEnabled && cfg.footstepShakeIntensity > 0.005f
                && this.onGround() && getSplitStage() != 2 && this.getDeltaMovement().horizontalDistanceSqr() > 0.003) {
            int stridePeriod = isGallopSprinting() ? 6 : 12;
            if (++this.footstepStrideTicks >= stridePeriod) {
                this.footstepStrideTicks = 0;
                ModNetworking.sendShakeNearby(serverLevel, this.position(),
                        22.0 * getRelativeScaleFactor(), cfg.footstepShakeIntensity, 4);
            }
        } else {
            this.footstepStrideTicks = 0;
        }
    }

    // =========================================================================
    // CHỐNG ĐÁNH ĐỒNG ĐỘI PHASE 2 & HELPERS CHIẾN ĐẤU
    // =========================================================================
    @Override
    public boolean isValidBossVictim(@Nullable LivingEntity entity) {
        if (!super.isValidBossVictim(entity)) return false;
        if (entity instanceof CerberusBossEntity other && this.groupId.equals(other.groupId)) {
            return false; // 3 cá thể Cerberus Phase 2 cùng nhóm không gây sát thương cho nhau!
        }
        return true;
    }

    public Vec3 horizontalAimToward(@Nullable Entity target, Vec3 fallback) {
        if (target != null) {
            Vec3 d = new Vec3(target.getX() - this.getX(), 0.0, target.getZ() - this.getZ());
            if (d.lengthSqr() > 1e-4) return d.normalize();
        }
        return fallback.horizontalDistanceSqr() > 1e-4 ? new Vec3(fallback.x, 0.0, fallback.z).normalize() : new Vec3(0, 0, 1);
    }

    public void smoothRotateToward(Vec3 dir, float baseMaxDegPerTick) {
        smoothRotateToward(dir, baseMaxDegPerTick, (float) CerberusConfig.get().phase2TurnSpeedMultiplier);
    }

    public double sampleGroundY(ServerLevel level, double x, double z, double fallbackY) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        int startY = Mth.clamp(Mth.floor(fallbackY) + 4, level.getMinBuildHeight() + 2, level.getMaxBuildHeight() - 2);
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos(bx, startY, bz);
        for (int dy = 0; dy <= 14; dy++) {
            mp.setY(startY - dy);
            BlockState st = level.getBlockState(mp);
            if (!st.isAir() && !st.getCollisionShape(level, mp).isEmpty()) {
                return mp.getY() + 1.0;
            }
        }
        int hm = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
        return (hm > level.getMinBuildHeight() + 1) ? hm : fallbackY;
    }

    public void placeSafeSurfaceFire(ServerLevel level, double x, double z, double refY) {
        double gy = sampleGroundY(level, x, z, refY);
        BlockPos bp = BlockPos.containing(x, gy, z);
        if (level.isEmptyBlock(bp) && BaseFireBlock.canBePlacedAt(level, bp, net.minecraft.core.Direction.UP)) {
            level.setBlock(bp, Blocks.FIRE.defaultBlockState(), 3);
        }
    }

    public List<LivingEntity> collectSmartTargets(ServerLevel level, double radius) {
        AABB box = this.getBoundingBox().inflate(radius);
        List<LivingEntity> list = level.getEntitiesOfClass(LivingEntity.class, box,
                e -> isValidBossVictim(e) && e.distanceToSqr(this) <= radius * radius);
        LivingEntity primary = this.getTarget();
        list.sort((a, b) -> {
            if (primary != null) {
                if (a == primary) return -1;
                if (b == primary) return 1;
            }
            return Double.compare(a.distanceToSqr(this), b.distanceToSqr(this));
        });
        return list;
    }

    public int damageEntitiesInRadius(ServerLevel level, Vec3 center, double radius, float damage,
                                      double horizontalKb, double verticalKb, boolean ignite) {
        AABB box = new AABB(center.x - radius, center.y - 3.5, center.z - radius,
                center.x + radius, center.y + 6.5, center.z + radius);
        int hits = 0;
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, this::isValidBossVictim)) {
            Vec3 diff = victim.position().subtract(center);
            if (diff.horizontalDistance() <= radius) {
                KatanaCombatHandler.runUnparryableMagic(() ->
                        victim.hurt(this.damageSources().mobAttack(this), damage));
                if (ignite) victim.igniteForSeconds(4);
                Vec3 push = (diff.horizontalDistanceSqr() > 1e-4)
                        ? new Vec3(diff.x, 0.0, diff.z).normalize()
                        : getBodyForwardHorizontal();
                victim.setDeltaMovement(victim.getDeltaMovement().add(push.x * horizontalKb, verticalKb, push.z * horizontalKb));
                victim.hurtMarked = true;
                hits++;
            }
        }
        return hits;
    }

    public int damageEntitiesInCone(ServerLevel level, Vec3 origin, Vec3 forward, double range, double halfAngleDeg,
                                    float damage, double horizontalKb, double verticalKb, boolean ignite) {
        return damageEntitiesInCone(level, origin, forward, range, halfAngleDeg, damage, horizontalKb, verticalKb, ignite, false);
    }

    public int damageEntitiesInCone(ServerLevel level, Vec3 origin, Vec3 forward, double range, double halfAngleDeg,
                                    float damage, double horizontalKb, double verticalKb, boolean ignite, boolean bypassIframes) {
        Vec3 fwdH = new Vec3(forward.x, 0.0, forward.z);
        if (fwdH.lengthSqr() < 1e-4) fwdH = getBodyForwardHorizontal();
        else fwdH = fwdH.normalize();
        double minCos = Math.cos(Math.toRadians(halfAngleDeg));

        AABB box = new AABB(origin.x - range, origin.y - 3.5, origin.z - range,
                origin.x + range, origin.y + 6.5, origin.z + range);
        int hits = 0;
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, this::isValidBossVictim)) {
            Vec3 to = new Vec3(victim.getX() - origin.x, 0.0, victim.getZ() - origin.z);
            double dist = to.length();
            if (dist <= range) {
                boolean inCone = (dist < 4.5) || (to.scale(1.0 / dist).dot(fwdH) >= minCos);
                if (inCone) {
                    KatanaCombatHandler.runUnparryableMagic(() -> {
                        if (bypassIframes) {
                            this.hurtComboHit(victim, this.damageSources().mobAttack(this), damage);
                        } else {
                            victim.hurt(this.damageSources().mobAttack(this), damage);
                        }
                    });
                    if (ignite) victim.igniteForSeconds(4);
                    Vec3 push = (dist > 1e-3) ? to.scale(1.0 / dist) : fwdH;
                    victim.setDeltaMovement(victim.getDeltaMovement().add(push.x * horizontalKb, verticalKb, push.z * horizontalKb));
                    victim.hurtMarked = true;
                    hits++;
                }
            }
        }
        return hits;
    }

    public int damageEntitiesAlongRay(ServerLevel level, Vec3 start, Vec3 dirNorm, double maxLen, double beamRadius,
                                      float damage, double kb, boolean ignite) {
        Vec3 end = start.add(dirNorm.scale(maxLen));
        AABB box = new AABB(
                Math.min(start.x, end.x) - beamRadius - 1.5, Math.min(start.y, end.y) - beamRadius - 2.0, Math.min(start.z, end.z) - beamRadius - 1.5,
                Math.max(start.x, end.x) + beamRadius + 1.5, Math.max(start.y, end.y) + beamRadius + 2.0, Math.max(start.z, end.z) + beamRadius + 1.5);
        int hits = 0;
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, this::isValidBossVictim)) {
            Vec3 center = victim.position().add(0.0, victim.getBbHeight() * 0.50, 0.0);
            Vec3 rel = center.subtract(start);
            double proj = rel.dot(dirNorm);
            if (proj >= -1.5 && proj <= maxLen + 1.0) {
                Vec3 closest = start.add(dirNorm.scale(Mth.clamp(proj, 0.0, maxLen)));
                double distSq = center.distanceToSqr(closest);
                double hitR = beamRadius + victim.getBbWidth() * 0.55;
                if (distSq <= hitR * hitR) {
                    KatanaCombatHandler.runUnparryableMagic(() ->
                            victim.hurt(this.damageSources().inFire(), damage));
                    if (ignite) victim.igniteForSeconds(5);
                    if (kb > 0.01) {
                        victim.setDeltaMovement(victim.getDeltaMovement().add(dirNorm.x * kb, 0.14, dirNorm.z * kb));
                        victim.hurtMarked = true;
                    }
                    hits++;
                }
            }
        }
        return hits;
    }

    public float skillDamageScale() {
        if (this.hasSplit() || this.phase >= 2) return (float) CerberusConfig.get().phase2StatMultiplier;
        return this.hasTriggeredOverdrive ? 1.20f : 1.0f;
    }

    public int getSkillCooldown(SkillState state) { return skillCooldowns.getOrDefault(state, 0); }

    public void setSkillCooldown(SkillState state, int baseTicks) {
        float div = isOverdriveActive() ? CerberusConfig.get().overdriveAttackSpeedMultiplier : 1.0f;
        skillCooldowns.put(state, Math.max(20, Math.round(baseTicks / div)));
    }

    public int getGlobalSkillRestTicks() { return globalSkillRestTicks; }
    public boolean isMeleeIntervalReady() { return meleeCooldownTicks <= 0; }
    public boolean isMagicIntervalReady() { return magicCooldownTicks <= 0; }
    public boolean isPhalanxReady() { return phalanxCooldownTicks <= 0; }
    public void setPhalanxCooldown(int ticks) { this.phalanxCooldownTicks = Math.max(this.phalanxCooldownTicks, Math.max(160, ticks)); }

    public static boolean isMeleeState(SkillState st) {
        return st == SkillState.TRIPLE_ALTERNATING_BITE
                || st == SkillState.MAGMA_CLAW_SWIPE
                || st == SkillState.CROSS_CLAW_REND
                || st == SkillState.HELLHOUND_POUNCE
                || st == SkillState.MOLTEN_TAIL_WHIP
                || st == SkillState.TRIPLE_HORN_UPPERCUT;
    }

    public static boolean isGuardCounterState(SkillState st) {
        return st == SkillState.MOLTEN_PHALANX_GUARD
                || st == SkillState.TRIPLE_HORN_PARRY
                || st == SkillState.HELLHOUND_BACKSTEP;
    }

    public static boolean isHeavySkillState(SkillState st) {
        return !isMeleeState(st) && !isGuardCounterState(st)
                && st != SkillState.IDLE && st != SkillState.DEATH
                && st != SkillState.CERBERUS_OVERDRIVE && st != SkillState.PHASE_SPLIT && st != SkillState.LAND_SPAWN;
    }

    public void finishSkill(int restTicks) {
        SkillState finished = getSkillState();
        clearSyncedActionState();

        // Trả Heavy Attack Token cho EncounterGroup khi kết thúc đòn nặng ở Phase 2!
        if (this.hasSplit() && (isHeavySkillState(finished) || finished == SkillState.HELLHOUND_POUNCE)) {
            EncounterGroup grp = getGroup();
            if (grp != null) grp.releaseHeavyToken(this.getUUID());
        }

        float speedDiv = isOverdriveActive() ? CerberusConfig.get().overdriveAttackSpeedMultiplier : 1.0f;
        if (isMeleeState(finished)) {
            this.meleeCooldownTicks = Math.max(26, Math.round(MELEE_INTERVAL_TICKS / speedDiv));
        } else if (!isGuardCounterState(finished) && finished != SkillState.IDLE) {
            this.magicCooldownTicks = Math.max(80, Math.round(MAGIC_INTERVAL_TICKS / speedDiv));
            this.meleeCooldownTicks = Math.max(this.meleeCooldownTicks, 24);
        }
        this.globalSkillRestTicks = Math.max(6, Math.round(restTicks / speedDiv));
    }

    // =========================================================================
    // DIE, LOOT 1 LẦN & GROUP LIFECYCLE
    // =========================================================================
    @Override
    public void die(DamageSource damageSource) {
        // Lưới bảo vệ cuối ở Phase 1: không chết nếu chưa tách 3 cá thể (trừ /kill)
        if (!this.hasEnteredPhase2 && !this.hasSplit()
                && !damageSource.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && this.level() instanceof ServerLevel serverLevel) {
            this.setHealth(getPhase2SplitThreshold());
            beginPhase2SplitTransition(serverLevel);
            return;
        }

        clearSyncedActionState();
        this.pendingMoltenPhalanx = false;
        this.pendingTripleHornParry = false;
        this.pendingHellhoundBackstep = false;
        this.pendingChainTriBreath = false;
        setSkillState(SkillState.DEATH);
        setHeadAnimationLocked(true);
        this.activeOverdriveWaves.clear();

        if (this.level() instanceof ServerLevel serverLevel) {
            EncounterGroup group = getGroup();
            if (group != null) {
                if (!this.forceKilledBySharedPool
                        && this.hasSplit()
                        && group.getHealthMode() == CerberusConfig.SplitHealthMode.SHARED_POOL
                        && !group.isApplyingSharedPoolDamage()) {
                    group.applySharedPoolDamage(serverLevel, this, damageSource, Math.max(1.0f, group.getSharedPoolHp()));
                    return;
                }
                if (!this.forceKilledBySharedPool) {
                    this.finalGroupDeath = group.onMemberKilled(serverLevel, this, damageSource);
                } else {
                    boolean groupSaysDrop = group.onMemberKilled(serverLevel, this, damageSource);
                    this.finalGroupDeath = this.finalGroupDeath && groupSaysDrop;
                }
            } else {
                this.finalGroupDeath = true;
            }

            serverLevel.playSound(null, this.blockPosition(), ModSounds.CERBERUS_DEATH, SoundSource.HOSTILE, 2.8f,
                    getCerberusForm().isSplitSingle() ? 0.92f : 0.72f);
            ModNetworking.sendShakeNearby(serverLevel, this.position(), 80.0, this.finalGroupDeath ? 2.5f : 1.4f, 20);

            if (this.finalGroupDeath) {
                announceToNearbyWithRadius(serverLevel,
                        Component.literal("⚔ CERBERUS ĐÃ BỊ HẠ GỤC — TAM THỦ ĐỊA NGỤC TAN BIẾN THÀNH TRO TÀN! ⚔")
                                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                        CerberusConfig.get().bossBarRadius);
            } else {
                announceToNearbyWithRadius(serverLevel,
                        Component.literal("✦ " + getCerberusForm().roleSubtitle() + " đã bị tiêu diệt! (Còn "
                                + (group != null ? group.getAliveMemberCount() : 0) + " cá thể)")
                                .withStyle(getCerberusForm().chatColor()),
                        CerberusConfig.get().bossBarRadius);
            }
        }
        super.die(damageSource);
    }

    @Override protected boolean shouldDropLoot() { return this.finalGroupDeath; }
    @Override public boolean shouldDropExperience() { return this.finalGroupDeath; }
    @Override protected boolean shouldAwardBossDefeatRewards() { return this.finalGroupDeath; }

    @Override
    public void remove(RemovalReason reason) {
        if (this.level() instanceof ServerLevel sl) {
            EncounterGroup group = CerberusGroupManager.get(sl.getServer()).findGroup(this.groupId);
            if (group != null) {
                if (reason == RemovalReason.DISCARDED) {
                    group.onMemberVanished(sl.getServer(), this.getUUID());
                } else if (reason == RemovalReason.UNLOADED_TO_CHUNK
                        || reason == RemovalReason.UNLOADED_WITH_PLAYER
                        || reason == RemovalReason.CHANGED_DIMENSION) {
                    group.onMemberUnloaded(this.getUUID(), this.getHealth());
                } else {
                    group.releaseAllLocks(this.getUUID());
                }
            }
        }
        super.remove(reason);
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        this.setDeltaMovement(Vec3.ZERO);
        if (this.level() instanceof ServerLevel sl) {
            if (this.deathTime == CUSTOM_DEATH_DURATION - 8) {
                ModNetworking.sendCerberusVfxNearby(sl, CerberusVfxPayload.KIND_DEATH_CLIMAX,
                        this.position().add(0.0, 0.25, 0.0), Vec3.ZERO, 12.0f * getFormScaleRatio(), getCerberusForm().id());
            }
            if (this.deathTime >= CUSTOM_DEATH_DURATION && !this.isRemoved()) {
                this.level().broadcastEntityEvent(this, (byte) 60);
                this.remove(Entity.RemovalReason.KILLED);
            }
        }
    }

    @Override protected void spawnAmbientAura(ServerLevel level) {}
    @Override protected SoundEvent getAmbientSound() { return ModSounds.CERBERUS_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.RAVAGER_HURT; }
    @Override protected SoundEvent getDeathSound() { return ModSounds.CERBERUS_DEATH; }

    // =========================================================================
    // SAVE / LOAD NBT
    // =========================================================================
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        saveSharedGeoBossData(tag);
        tag.putInt("CerberusForm", getCerberusForm().id());
        tag.putBoolean("CerberusHasSplit", this.hasSplit());
        tag.putInt("CerberusSplitStage", getSplitStage());
        tag.putBoolean("CerberusSplitSpawned", this.splitChildrenSpawned);
        tag.putBoolean("CerberusOverdrive", this.hasTriggeredOverdrive);
        tag.putUUID("CerberusGroupId", this.groupId);
        tag.putInt("CerberusGlobalRest", this.globalSkillRestTicks);
        tag.putDouble("SplitOrigX", splitOriginPos.x);
        tag.putDouble("SplitOrigY", splitOriginPos.y);
        tag.putDouble("SplitOrigZ", splitOriginPos.z);
        for (int i = 0; i < 3; i++) {
            tag.putDouble("SplitTgtX" + i, splitLandingTargets[i].x);
            tag.putDouble("SplitTgtY" + i, splitLandingTargets[i].y);
            tag.putDouble("SplitTgtZ" + i, splitLandingTargets[i].z);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        loadSharedGeoBossData(tag, null, null, null, null, null, null);
        if (tag.hasUUID("CerberusGroupId")) this.groupId = tag.getUUID("CerberusGroupId");
        this.entityData.set(DATA_GROUP_ID, this.groupId.toString());

        CerberusForm savedForm = CerberusForm.byId(tag.getInt("CerberusForm"));
        this.hasSplit = tag.getBoolean("CerberusHasSplit") || savedForm.isSplitSingle();
        this.hasTriggeredOverdrive = tag.getBoolean("CerberusOverdrive") || this.hasSplit;
        this.entityData.set(DATA_HAS_SPLIT, this.hasSplit);
        this.entityData.set(DATA_OVERDRIVE, this.hasTriggeredOverdrive);
        this.entityData.set(DATA_SPLIT_STAGE, Math.max(0, tag.getInt("CerberusSplitStage")));
        this.splitChildrenSpawned = tag.getBoolean("CerberusSplitSpawned");
        if (tag.contains("CerberusGlobalRest")) this.globalSkillRestTicks = tag.getInt("CerberusGlobalRest");

        if (tag.contains("SplitOrigX")) {
            this.splitOriginPos = new Vec3(tag.getDouble("SplitOrigX"), tag.getDouble("SplitOrigY"), tag.getDouble("SplitOrigZ"));
        }
        for (int i = 0; i < 3; i++) {
            if (tag.contains("SplitTgtX" + i)) {
                this.splitLandingTargets[i] = new Vec3(
                        tag.getDouble("SplitTgtX" + i), tag.getDouble("SplitTgtY" + i), tag.getDouble("SplitTgtZ" + i));
            }
        }

        setAttr(Attributes.MOVEMENT_SPEED, CerberusConfig.get().baseMoveSpeed);
        setCerberusForm(savedForm);
        if (this.hasEnteredPhase2 || this.hasSplit) {
            this.phase = 2;
            applyPhase2Modifiers();
            if (getPhaseTransitionTicks() > 0) {
                setSkillState(this.hasSplit ? SkillState.LAND_SPAWN : SkillState.PHASE_SPLIT);
                setHeadAnimationLocked(true);
            }
        } else if (this.hasTriggeredOverdrive) {
            applyPermanentMultiplier(Attributes.MOVEMENT_SPEED, OVERDRIVE_SPEED_MOD_ID, CerberusConfig.get().overdriveMoveSpeedBonus);
            applyPermanentMultiplier(Attributes.ATTACK_DAMAGE, OVERDRIVE_DAMAGE_MOD_ID, 0.25);
        }
        if (this.level() instanceof ServerLevel sl) {
            EncounterGroup grp = CerberusGroupManager.get(sl.getServer()).getOrCreateGroup(this.groupId);
            grp.registerMember(this);
            if (this.hasSplit && grp.getHealthMode() == CerberusConfig.SplitHealthMode.SHARED_POOL) {
                syncSharedPoolHealth(grp.getSharedPoolHp(), grp.getSharedPoolMaxHp());
            }
        }
        snapSyncPrevAngles();
    }
}
