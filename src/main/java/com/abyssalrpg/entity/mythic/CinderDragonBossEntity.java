package com.abyssalrpg.entity.mythic;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.config.CinderDragonConfig;
import com.abyssalrpg.entity.mythic.cinder.CinderDragonHitboxPartEntity;
import com.abyssalrpg.entity.mythic.cinder.CinderDragonSkillGoals;
import com.abyssalrpg.entity.mythic.cinder.DragonAttackTiming;
import com.abyssalrpg.entity.mythic.cinder.EternalFlareStreakEntity;
import com.abyssalrpg.network.CinderDragonVfxPayload;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.registry.ModSounds;
import com.abyssalrpg.util.SmoothAnimMath;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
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
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.ArrayDeque;
import java.util.ArrayList;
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
 * BOSS CINDER DRAGON (`abyssalrpg:cinder_dragon`, GeckoLib 4.8.3):
 * - Khóa góc nhìn đầu (`isCastingSkill()` ép `netHeadPitch = 0`, triệt tiêu 100% lỗi cắm đầu xuống đất).
 * - Tầm kích hoạt & Hitbox mở rộng gấp 2.5 lần (cận chiến 10–18 blocks, kỹ năng đặc biệt 18–40 blocks).
 * - 6 Đòn Đánh Thường tối giản VFX (chỉ vệt chém sắc nét, không khói, không vòng phép).
 * - 4 Kỹ Năng Đặc Biệt anime với vòng phép thuật 2D kiểu Fairy Tail (ký tự cổ + ngôi sao 8 cánh xoay ngược chiều).
 * - 3 Cơ Chế Đỡ Đòn & Phản Công rõ ràng (Thiết Dực Bích chặn 80% + phản đạn, Hắc Giác Gạt Kiếm, Bạo Phong Bật Nhảy).
 * - Giữ nguyên Phase 2 "Hỏa Long Vô Form" (cận tử <= 5% HP -> 5.5s bất tử biến hình, 4590 HP, Def 34, ×1.7, +4 chiêu Phase 2).
 * - Không triệu hồi quái phụ, không gọi sét đánh.
 */
public class CinderDragonBossEntity extends AbstractGeoMythicBoss {
    public static final float SCALE = 5.35f;

    public static final float CORE_COLLISION_WIDTH = 3.6f;
    public static final float CORE_COLLISION_HEIGHT = 4.4f;
    public static final float CORE_EYE_HEIGHT = 6.2f;

    public static final String NECK_1_BONE = "neck_1";
    public static final String NECK_2_BONE = "neck_2";
    public static final String NECK_3_BONE = "neck_3";
    public static final String NECK_4_BONE = "neck_4";
    public static final String HEAD_BONE = "head";
    public static final String MOUTH_FLAME_BONE = "mouth_flame";

    public static final int COLOR_CINDER_ORANGE = 0xFF6A14;
    public static final int COLOR_CRIMSON_FLAME = 0xD42416;
    public static final int COLOR_WHITE_HOT = 0xFFF0A0;

    private static final ResourceLocation PHASE2_SPEED_MOD_ID = AbyssalRpgMod.id("cinder_dragon_phase2_speed");

    public record PartSpec(String name, float modelX, float modelY, float modelZ,
                           float baseWidth, float baseHeight, float damageMultiplier) {}

    public static final PartSpec[] MULTIPART_SPECS = {
            new PartSpec("head_neck",   0.0f, 12.0f, -44.0f, 5.0f, 5.2f, 1.25f),
            new PartSpec("body_chest",  0.0f,  0.5f, -11.5f, 7.6f, 7.2f, 1.00f),
            new PartSpec("body_rear",   0.0f,  0.5f, +14.0f, 7.2f, 6.8f, 1.00f),
            new PartSpec("wing_l",     38.0f, 21.0f,  -4.0f, 8.2f, 6.0f, 0.85f),
            new PartSpec("wing_r",    -38.0f, 21.0f,  -4.0f, 8.2f, 6.0f, 0.85f),
            new PartSpec("tail_mid",    0.0f,  2.0f, +42.0f, 4.4f, 4.4f, 0.85f),
            new PartSpec("tail_tip",    0.0f,  7.5f, +72.0f, 5.0f, 5.2f, 0.85f),
            new PartSpec("leg_fl",    +14.0f,  0.0f, -17.2f, 4.2f, 5.2f, 1.00f),
            new PartSpec("leg_fr",    -14.0f,  0.0f, -17.2f, 4.2f, 5.2f, 1.00f),
            new PartSpec("neck_low",    0.0f,  5.5f, -28.0f, 5.4f, 5.2f, 1.00f)
    };

    private static final RawAnimation ANIM_EMERGE = RawAnimation.begin().thenPlayAndHold("animation.cinder_dragon.dragon_emerge");
    private static final RawAnimation ANIM_COMBAT_IDLE = RawAnimation.begin().thenLoop("animation.cinder_dragon.dragon_combat_idle");
    private static final RawAnimation ANIM_SLEEP = RawAnimation.begin().thenLoop("animation.cinder_dragon.dragon_sleep");
    private static final RawAnimation ANIM_WALK = RawAnimation.begin().thenLoop("animation.cinder_dragon.dragon_walk");
    private static final RawAnimation ANIM_RUN = RawAnimation.begin().thenLoop("animation.cinder_dragon.dragon_run");
    private static final RawAnimation ANIM_FLY = RawAnimation.begin().thenLoop("animation.cinder_dragon.dragon_fly");
    private static final RawAnimation ANIM_HOVER = RawAnimation.begin().thenLoop("animation.cinder_dragon.hover");
    private static final RawAnimation ANIM_DEATH = RawAnimation.begin().thenPlayAndHold("animation.cinder_dragon.dragon_death");

    public enum SkillState {
        IDLE(0, null, false),
        // II. 6 Đòn Đánh Thường (2.5x Scale)
        ATTACK_CRIMSON_CLAW(1, "attack_crimson_claw", false),
        ATTACK_TWIN_CLAW_CROSS(2, "attack_twin_claw_cross", false),
        ATTACK_PREDATOR_BITE(3, "attack_predator_bite", false),
        ATTACK_CRESCENT_TAIL(4, "attack_crescent_tail", false),
        ATTACK_METEOR_TAIL_SLAM(5, "attack_meteor_tail_slam", false),
        ATTACK_SKYWARD_HORN_TOSS(6, "attack_skyward_horn_toss", false),
        // III. 4 Kỹ Năng Đặc Biệt (Fairy Tail 2D Magic Circles & 2.5x Scale)
        SKILL_CRIMSON_ROAR(7, "skill_crimson_roar", false),
        SKILL_ABYSSAL_GRAVITY(8, "skill_abyssal_gravity", false),
        SKILL_ETERNAL_STARFALL(9, "skill_eternal_starfall", false),
        SKILL_CRIMSON_BLITZ(10, "skill_crimson_blitz", false),
        // IV. 3 Kiểu Đỡ Đòn & Phản Công
        GUARD_AEGIS_WING(11, "guard_aegis_wing", true),
        PARRY_HORN_CROSS(12, "parry_horn_cross", false),
        EVADE_GALE_REPULSE(13, "evade_gale_repulse", false),
        // V. Phase 2 "Hỏa Long Vô Form": 4 Chiêu Độc Quyền + Biến Hình
        SKYFALL_INFERNO(14, "skyfall_inferno", false),
        SCORCHED_EARTH_BEAM(15, "beam", false),
        CATACLYSM_WING_DIVE(16, "dive", false),
        ASHEN_SUPERNOVA(17, "supernova", false),
        PHASE_CHANGE(18, "phase_change", false);

        public final int id;
        @Nullable
        public final String animKey;
        public final boolean loopAnim;
        @Nullable
        public final RawAnimation rawAnimation;

        SkillState(int id, @Nullable String animKey, boolean loopAnim) {
            this.id = id;
            this.animKey = animKey;
            this.loopAnim = loopAnim;
            if (animKey != null) {
                String fullKey = "animation.cinder_dragon." + animKey;
                this.rawAnimation = loopAnim
                        ? RawAnimation.begin().thenLoop(fullKey)
                        : RawAnimation.begin().thenPlay(fullKey);
            } else {
                this.rawAnimation = null;
            }
        }

        public static SkillState byId(int id) {
            for (SkillState s : values()) {
                if (s.id == id) return s;
            }
            return IDLE;
        }
    }

    private static final EntityDataAccessor<Integer> DATA_SKILL_STATE =
            SynchedEntityData.defineId(CinderDragonBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_FLYING =
            SynchedEntityData.defineId(CinderDragonBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_HOVERING =
            SynchedEntityData.defineId(CinderDragonBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SLEEPING =
            SynchedEntityData.defineId(CinderDragonBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_RUNNING =
            SynchedEntityData.defineId(CinderDragonBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_THROAT_EMISSIVE =
            SynchedEntityData.defineId(CinderDragonBossEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_ACTION_SPEED =
            SynchedEntityData.defineId(CinderDragonBossEntity.class, EntityDataSerializers.FLOAT);

    public static final int CUSTOM_DEATH_DURATION = 44; // 2.20s khớp `dragon_death`
    private static volatile boolean debugLoggingEnabled = false;

    private final List<CinderDragonHitboxPartEntity> hitboxParts = new ArrayList<>();
    private long lastPartHitTick = -1L;
    @Nullable
    private UUID lastPartHitAttacker = null;

    /** Mũi lao năng lượng bắn từ 7 vòng phép 2D Fairy Tail trên không (Diệt Long Tinh Quang Trận). */
    public static final class PendingStarfallSpear {
        public final Vec3 originSky;
        public final Vec3 targetGround;
        public final float impactRadius;
        public final float damage;
        public int chargeTicksLeft;
        public int flightTicksLeft;
        public boolean launched;

        public PendingStarfallSpear(Vec3 originSky, Vec3 targetGround, float impactRadius, float damage,
                                    int chargeTicksLeft, int flightTicksLeft) {
            this.originSky = originSky;
            this.targetGround = targetGround;
            this.impactRadius = impactRadius;
            this.damage = damage;
            this.chargeTicksLeft = chargeTicksLeft;
            this.flightTicksLeft = flightTicksLeft;
            this.launched = false;
        }
    }

    /** Vệt lửa tạm trên đất cho Phase 2 (3–4s, không phá khối). */
    public static final class FirePatch {
        public final Vec3 pos;
        public final float radius;
        public int ticksLeft;
        public final float tickDamage;

        public FirePatch(Vec3 pos, float radius, int ticksLeft, float tickDamage) {
            this.pos = pos;
            this.radius = radius;
            this.ticksLeft = ticksLeft;
            this.tickDamage = tickDamage;
        }
    }

    private static final class TemporaryFireBlock {
        final BlockPos pos;
        int ticksLeft;

        TemporaryFireBlock(BlockPos pos, int ticksLeft) {
            this.pos = pos;
            this.ticksLeft = ticksLeft;
        }
    }

    private record DamageSample(long tick, float amount) {}

    private final List<PendingStarfallSpear> pendingStarfallSpears = new ArrayList<>();
    private final List<FirePatch> activeFirePatches = new ArrayList<>();
    private final List<TemporaryFireBlock> temporaryFireBlocks = new ArrayList<>();
    private final Set<UUID> reflectedProjectileIds = new HashSet<>();

    private static final List<SkillState> ALL_MELEE_SKILLS = List.of(
            SkillState.ATTACK_CRIMSON_CLAW,
            SkillState.ATTACK_TWIN_CLAW_CROSS,
            SkillState.ATTACK_PREDATOR_BITE,
            SkillState.ATTACK_CRESCENT_TAIL,
            SkillState.ATTACK_METEOR_TAIL_SLAM,
            SkillState.ATTACK_SKYWARD_HORN_TOSS
    );
    private static final List<SkillState> PHASE1_SPECIAL_SKILLS = List.of(
            SkillState.SKILL_ABYSSAL_GRAVITY,
            SkillState.SKILL_CRIMSON_BLITZ
    );
    private static final List<SkillState> PHASE2_SPECIAL_SKILLS_BASE = List.of(
            SkillState.SKILL_CRIMSON_ROAR,
            SkillState.SKILL_ABYSSAL_GRAVITY,
            SkillState.SKILL_ETERNAL_STARFALL,
            SkillState.SKILL_CRIMSON_BLITZ,
            SkillState.SKYFALL_INFERNO,
            SkillState.SCORCHED_EARTH_BEAM,
            SkillState.CATACLYSM_WING_DIVE
    );

    private final Map<SkillState, Integer> skillCooldowns = new EnumMap<>(SkillState.class);
    private final List<SkillState> remainingSpecialSkills = new ArrayList<>();
    private final Set<SkillState> usedSpecialInCycle = EnumSet.noneOf(SkillState.class);
    private SkillState lastSpecialSkill = SkillState.IDLE;
    private final List<SkillState> remainingMeleeSkills = new ArrayList<>();
    private final Set<SkillState> usedMeleeInCycle = EnumSet.noneOf(SkillState.class);
    private SkillState lastMeleeSkill = SkillState.IDLE;
    private SkillState pendingChosenSpecial = SkillState.IDLE;
    private SkillState pendingChosenMelee = SkillState.IDLE;
    private int choiceExpireTicks = 0;
    private int specialSkillRestTicks = 100; // Khởi đầu 5.0s, sau mỗi skill đặc biệt/phép nghỉ đúng 8.0s (160 ticks)
    private int meleeAttackRestTicks = 30;   // Khởi đầu 1.5s, sau mỗi đòn vật lý nghỉ đúng 3.0s (60 ticks)
    private int outOfCombatTicks = 0;
    private int sleepIdleTicks = 0;

    // --- Hắc Giác Gạt Kiếm (Parry trên hit 3 trong 1.5s -> nối thẳng Long Hàm Xé Xác 1.4x) ---
    private final Deque<Long> recentMeleeHitTicks = new ArrayDeque<>();
    private int parryInternalCooldown = 0;
    private boolean pendingParryCounter = false;
    private int pendingParryTimeoutTicks = 0;
    @Nullable
    private UUID parryAttackerUuid = null;

    // --- Bạo Phong Bật Nhảy (> 15% máu trong 2.0s -> sóng 12b đẩy 10b + nhảy lùi 14b) ---
    private final Deque<DamageSample> recentDamageSamples = new ArrayDeque<>();
    private int repulseCooldownTicks = 0;
    private boolean pendingGaleRepulse = false;
    private int pendingRepulseTimeoutTicks = 0;
    private int aegisReflectDebounceTicks = 0;
    private int activeSkillWatchdogTicks = 0;

    private Vec3 lastAnchorPos = Vec3.ZERO;
    private int stuckTicks = 0;

    // --- Client head tracking, flight banking & mouth locator (zero-allocation) ---
    private float clientHeadYawDeg = 0.0f;
    private float clientHeadPitchDeg = 0.0f;
    private float clientFlightBankDeg = 0.0f;
    private float clientSmoothThroatEmissive = 0.0f;
    private Vec3 clientMouthFlamePos = Vec3.ZERO;
    private double clientMouthX = 0.0;
    private double clientMouthY = 0.0;
    private double clientMouthZ = 0.0;
    private boolean hasClientMouthFlamePos = false;
    private boolean clientMouthPosDirty = false;
    private boolean customDeathStarted = false;
    private float lockedBreathYawDeg = 0.0f;
    private float breathSweepAngleDeg = 0.0f;
    private float lockedBreathPitchDy = -0.06f;
    private long lastFootstepTick = -100L;

    @SuppressWarnings("this-escape")
    public CinderDragonBossEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level, BossEvent.BossBarColor.YELLOW);
        this.xpReward = 320;
        this.moveControl = new DragonGroundMoveControl(this);
        for (SkillState s : SkillState.values()) {
            this.skillCooldowns.put(s, 0);
        }
        if (!level.isClientSide) {
            CinderDragonConfig cfg = CinderDragonConfig.get();
            setBossDefense(cfg.defense);
            initializeBossHealth((float) cfg.maxHealth);
            syncStepHeight();
        }
    }

    public static AttributeSupplier.Builder createBossAttributes() {
        CinderDragonConfig cfg = CinderDragonConfig.get();
        return createBaseBossAttributes()
                .add(Attributes.MAX_HEALTH, VANILLA_SAFE_MAX_HEALTH_ATTR)
                .add(Attributes.ATTACK_DAMAGE, cfg.predatorBiteDamage)
                .add(Attributes.ARMOR, 0.0)
                .add(Attributes.ARMOR_TOUGHNESS, 0.0)
                .add(Attributes.MOVEMENT_SPEED, cfg.baseMoveSpeed)
                .add(Attributes.FOLLOW_RANGE, cfg.detectionRadius)
                .add(Attributes.KNOCKBACK_RESISTANCE, cfg.knockbackResistance)
                .add(Attributes.STEP_HEIGHT, cfg.stepHeight);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SKILL_STATE, SkillState.IDLE.id);
        builder.define(DATA_FLYING, false);
        builder.define(DATA_HOVERING, false);
        builder.define(DATA_SLEEPING, false);
        builder.define(DATA_RUNNING, false);
        builder.define(DATA_THROAT_EMISSIVE, 0.0f);
        builder.define(DATA_ACTION_SPEED, 1.0f);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new LargeGeoGroundNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new BossLockGoal(this));
        this.goalSelector.addGoal(1, new FloatGoal(this));

        // IV. Ưu tiên phản công tức thì (Parry / Gale Repulse); Thiết Dực Bích xếp dưới Skill Đặc Biệt để không đè đòn tấn công!
        this.goalSelector.addGoal(1, new CinderDragonSkillGoals.ParryHornCrossGoal(this));
        this.goalSelector.addGoal(1, new CinderDragonSkillGoals.EvadeGaleRepulseGoal(this));

        // V. Tuyệt kỹ Phase 2 (khi HP <= 25%)
        this.goalSelector.addGoal(2, new CinderDragonSkillGoals.AshenSupernovaGoal(this));

        // III. Toàn bộ Kỹ Năng Đặc Biệt (đồng mức ưu tiên 3 + chọn xoay vòng công bằng theo trọng số, cách nhau ~8s!)
        this.goalSelector.addGoal(3, new CinderDragonSkillGoals.CrimsonRoarGoal(this));
        this.goalSelector.addGoal(3, new CinderDragonSkillGoals.EternalStarfallGoal(this));
        this.goalSelector.addGoal(3, new CinderDragonSkillGoals.ScorchedEarthBeamGoal(this));
        this.goalSelector.addGoal(3, new CinderDragonSkillGoals.SkyfallInfernoGoal(this));
        this.goalSelector.addGoal(3, new CinderDragonSkillGoals.CataclysmWingDiveGoal(this));
        this.goalSelector.addGoal(3, new CinderDragonSkillGoals.CrimsonBlitzGoal(this));
        this.goalSelector.addGoal(3, new CinderDragonSkillGoals.AbyssalGravityGoal(this));

        // Phòng thủ Thiết Dực Bích (ưu tiên 4: nhường Skill Đặc Biệt, chỉ bật phản ứng khi có đạn bay tới!)
        this.goalSelector.addGoal(4, new CinderDragonSkillGoals.AegisWingGuardGoal(this));

        // II. 6 Đòn Đánh Vật Lý Thường (đồng mức ưu tiên 5 + chọn xoay vòng công bằng, cách nhau ~3s!)
        this.goalSelector.addGoal(5, new CinderDragonSkillGoals.CrescentTailGoal(this));
        this.goalSelector.addGoal(5, new CinderDragonSkillGoals.MeteorTailSlamGoal(this));
        this.goalSelector.addGoal(5, new CinderDragonSkillGoals.SkywardHornTossGoal(this));
        this.goalSelector.addGoal(5, new CinderDragonSkillGoals.PredatorBiteGoal(this));
        this.goalSelector.addGoal(5, new CinderDragonSkillGoals.TwinClawCrossGoal(this));
        this.goalSelector.addGoal(5, new CinderDragonSkillGoals.CrimsonClawGoal(this));

        // Di chuyển
        this.goalSelector.addGoal(7, new CinderDragonSkillGoals.DragonLocomotionGoal(this));
        this.goalSelector.addGoal(8, new SafeLookAtPlayerGoal(this, 48.0f));
        this.goalSelector.addGoal(9, new SafeRandomLookGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false,
                e -> e instanceof Player p && !p.isCreative() && !p.isSpectator()));
    }

    public float getConfiguredScale() { return CinderDragonConfig.get().getEffectiveScale(); }
    public float getScaleRatio() { return getConfiguredScale() / SCALE; }

    @Override
    public EntityDimensions getDefaultDimensions(Pose pose) {
        float r = getScaleRatio();
        return EntityDimensions.scalable(CORE_COLLISION_WIDTH * r, CORE_COLLISION_HEIGHT * r)
                .withEyeHeight(CORE_EYE_HEIGHT * r);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        double r = getScaleRatio();
        return this.getBoundingBox().inflate(42.0 * r, 26.0 * r, 42.0 * r);
    }

    @Override
    protected int getDefaultSpawnEggFloor() { return 18; }

    @Override
    public void configureForFloor(int floor, @Nullable BlockPos arenaCenter, boolean dungeonBoss) {
        super.configureForFloor(floor, arenaCenter, dungeonBoss);
        CinderDragonConfig cfg = CinderDragonConfig.get();
        boolean p2 = this.hasEnteredPhase2();
        if (p2) {
            this.setCustomName(Component.literal("🔥 Cinder Dragon — Hỏa Long Vô Form 🔥")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            this.bossEvent.setColor(BossEvent.BossBarColor.RED);
        } else {
            this.setCustomName(Component.translatable("entity.abyssalrpg.cinder_dragon")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            this.bossEvent.setColor(BossEvent.BossBarColor.YELLOW);
        }
        this.bossEvent.setName(this.getDisplayName());

        setBossDefense(computeTargetBossDefense(p2));
        initializeBossHealth(computeTargetBossMaxHealth(p2));
        syncStepHeight();
        applyPhase2AttributeModifiers(p2);

        var dmgInst = this.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmgInst != null) dmgInst.setBaseValue(cfg.predatorBiteDamage);
        var spdInst = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (spdInst != null) spdInst.setBaseValue(cfg.baseMoveSpeed);
        var followInst = this.getAttribute(Attributes.FOLLOW_RANGE);
        if (followInst != null) followInst.setBaseValue(cfg.detectionRadius);
        var kbInst = this.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (kbInst != null) kbInst.setBaseValue(cfg.knockbackResistance);
    }

    private void syncStepHeight() {
        var step = this.getAttribute(Attributes.STEP_HEIGHT);
        if (step != null) step.setBaseValue(CinderDragonConfig.get().stepHeight);
    }

    // --- Công thức Phase 2 "Hỏa Long Vô Form" ---
    public float computeTargetBossMaxHealth(boolean phase2) {
        CinderDragonConfig cfg = CinderDragonConfig.get();
        return (float) (phase2 ? cfg.maxHealth * cfg.phase2HealthMultiplier : cfg.maxHealth);
    }

    public float computeTargetBossDefense(boolean phase2) {
        CinderDragonConfig cfg = CinderDragonConfig.get();
        return (float) (phase2 ? cfg.defense * cfg.phase2DefenseMultiplier : cfg.defense);
    }

    public float scaleSkillDamage(float basePhase1Damage) {
        if (this.hasEnteredPhase2()) {
            return (float) (basePhase1Damage * CinderDragonConfig.get().phase2DamageMultiplier);
        }
        return basePhase1Damage;
    }

    public int scaleCooldown(int basePhase1Ticks) {
        if (this.hasEnteredPhase2()) {
            return Math.max(16, (int) Math.round(basePhase1Ticks / CinderDragonConfig.get().phase2CooldownDivisor));
        }
        return basePhase1Ticks;
    }

    @Override public float getBossToughness() { return CinderDragonConfig.get().bossToughness; }
    @Override public float getMaxDamageReduction() { return CinderDragonConfig.get().maxDamageReduction; }
    @Override public float getMinDamagePerHit() { return CinderDragonConfig.get().minDamagePerHit; }

    // --- Trạng thái đồng bộ & Khóa Góc Nhìn Đầu (`isCastingSkill`) ---
    public SkillState getSkillState() { return SkillState.byId(this.entityData.get(DATA_SKILL_STATE)); }

    public void setSkillState(SkillState state) {
        this.entityData.set(DATA_SKILL_STATE, state.id);
        if (state != SkillState.IDLE) {
            setSleeping(false);
            this.pendingChosenSpecial = SkillState.IDLE;
            this.pendingChosenMelee = SkillState.IDLE;
            this.choiceExpireTicks = 0;
            if (isSpecialSkill(state)) {
                this.remainingSpecialSkills.remove(state);
                this.usedSpecialInCycle.add(state);
                this.lastSpecialSkill = state;
            } else if (isBasicMeleeAttack(state)) {
                this.remainingMeleeSkills.remove(state);
                this.usedMeleeInCycle.add(state);
                this.lastMeleeSkill = state;
            }
        }
        if (state != SkillState.GUARD_AEGIS_WING) this.reflectedProjectileIds.clear();
    }

    /** Quy tắc I: Khi đang thi triển bất kỳ skill/đòn nào -> ép `netHeadPitch = 0`, tuyệt đối không cắm đầu! */
    public boolean isCastingSkill() {
        return getSkillState() != SkillState.IDLE
                || this.isTransitioningPhase()
                || this.isRotationLocked()
                || this.isSleeping()
                || this.isDeadOrDying();
    }

    public boolean isFlying() { return this.entityData.get(DATA_FLYING); }
    public boolean isHovering() { return this.entityData.get(DATA_HOVERING); }

    public void setFlying(boolean flying) {
        setFlying(flying, false);
    }

    public void setFlying(boolean flying, boolean hovering) {
        boolean prev = isFlying();
        this.entityData.set(DATA_FLYING, flying);
        this.entityData.set(DATA_HOVERING, flying && hovering);
        this.setNoGravity(flying);
        if (flying) {
            setSleeping(false);
            setRunning(false);
            this.fallDistance = 0.0f;
            if (!prev && this.level() instanceof ServerLevel sl) {
                sl.playSound(null, this.blockPosition(), ModSounds.CINDER_WING_FLAP, SoundSource.HOSTILE, 2.4f, 0.78f);
            }
        }
    }

    public boolean isSleeping() { return this.entityData.get(DATA_SLEEPING); }

    public void setSleeping(boolean sleeping) {
        if (this.entityData.get(DATA_SLEEPING) != sleeping) {
            this.entityData.set(DATA_SLEEPING, sleeping);
        }
        if (!sleeping) this.sleepIdleTicks = 0;
    }

    public boolean isRunning() { return this.entityData.get(DATA_RUNNING); }

    public void setRunning(boolean running) {
        if (this.entityData.get(DATA_RUNNING) != running) {
            this.entityData.set(DATA_RUNNING, running);
        }
    }

    /** Trạng thái Thiết Dực Bích (`guard_aegis_wing`). */
    public boolean isWingGuarding() {
        return getSkillState() == SkillState.GUARD_AEGIS_WING;
    }

    public float getThroatEmissive() { return this.entityData.get(DATA_THROAT_EMISSIVE); }

    public void setThroatEmissive(float glow) {
        this.entityData.set(DATA_THROAT_EMISSIVE, Mth.clamp(glow, 0.0f, 1.0f));
    }

    public float getActionSpeedMultiplier() { return this.entityData.get(DATA_ACTION_SPEED); }

    public void setActionSpeedMultiplier(float mult) {
        this.entityData.set(DATA_ACTION_SPEED, Mth.clamp(mult, 0.5f, 2.0f));
    }

    public void setBreathSweepState(float lockedYawDeg, float sweepOffsetDeg, float pitchDy) {
        this.lockedBreathYawDeg = lockedYawDeg;
        this.breathSweepAngleDeg = sweepOffsetDeg;
        this.lockedBreathPitchDy = Mth.clamp(pitchDy, -0.22f, 0.14f);
    }

    // --- Tọa độ xương thế giới thật (khớp 100% `cinder_dragon.geo.json`) ---
    public Vec3 getMouthFlameWorldPos() {
        double sc = getConfiguredScale();
        Vec3 base = modelPointToWorld(0.0f, 17.1f, -47.4f, sc);
        if (getSkillState() == SkillState.SKILL_CRIMSON_ROAR && Math.abs(this.breathSweepAngleDeg) > 0.5f) {
            Vec3 pivot = modelPointToWorld(0.0f, 15.6f, -17.2f, sc);
            Vec3 rel = base.subtract(pivot);
            return pivot.add(rotateY(rel, -Math.toRadians(this.breathSweepAngleDeg * 0.72f)));
        }
        return base;
    }

    public Vec3 getFrontPawsWorldPos() {
        return modelPointToWorld(0.0f, 2.0f, -18.0f, getConfiguredScale());
    }

    public Vec3 getChestFrontWorldPos() {
        return modelPointToWorld(0.0f, 11.5f, -20.0f, getConfiguredScale());
    }

    public Vec3 getTailTipWorldPos() {
        return modelPointToWorld(0.0f, 3.0f, +64.0f, getConfiguredScale());
    }

    public Vec3 getRearAnchorWorldPos() {
        return modelPointToWorld(0.0f, 2.0f, +24.0f, getConfiguredScale());
    }

    public Vec3 getLeftWingTipWorldPos() {
        return modelPointToWorld(+36.0f, 13.0f, -10.0f, getConfiguredScale());
    }

    public Vec3 getRightWingTipWorldPos() {
        return modelPointToWorld(-36.0f, 13.0f, -10.0f, getConfiguredScale());
    }

    public Vec3 getMouthFlameDirection() {
        double yawRad = (this.lockedBreathYawDeg + this.breathSweepAngleDeg) * Mth.DEG_TO_RAD;
        double dx = -Math.sin(yawRad);
        double dz = Math.cos(yawRad);
        double dy = isFlying() ? -0.45 : this.lockedBreathPitchDy;
        return new Vec3(dx, dy, dz).normalize();
    }

    public Vec3 getBodyForwardHorizontal() {
        double rad = this.yBodyRot * Mth.DEG_TO_RAD;
        return new Vec3(-Math.sin(rad), 0.0, Math.cos(rad)).normalize();
    }

    public void updateClientMouthFlamePos(double x, double y, double z) {
        this.clientMouthX = x;
        this.clientMouthY = y;
        this.clientMouthZ = z;
        this.hasClientMouthFlamePos = true;
        this.clientMouthPosDirty = true;
    }

    public Vec3 getClientMouthFlamePos() {
        if (this.hasClientMouthFlamePos) {
            if (this.clientMouthPosDirty) {
                this.clientMouthFlamePos = new Vec3(this.clientMouthX, this.clientMouthY, this.clientMouthZ);
                this.clientMouthPosDirty = false;
            }
            return this.clientMouthFlamePos;
        }
        return getMouthFlameWorldPos();
    }

    public boolean isHeadLockedByAnimation() {
        return isCastingSkill();
    }

    public void stepClientHeadTracking(float targetYawDeg, float targetPitchDeg, boolean locked, float dtSec) {
        stepClientHeadTrackWeight(locked, dtSec);
        float goalYaw = locked ? 0.0f : targetYawDeg;
        float goalPitch = locked ? 0.0f : targetPitchDeg;
        this.clientHeadYawDeg = SmoothAnimMath.expDampAngle(this.clientHeadYawDeg, goalYaw, 11.0f, dtSec);
        this.clientHeadPitchDeg = SmoothAnimMath.expDamp(this.clientHeadPitchDeg, goalPitch, 11.0f, dtSec);
    }

    public float stepClientFlightBank(float targetBankDeg, float dtSec) {
        this.clientFlightBankDeg = SmoothAnimMath.expDamp(this.clientFlightBankDeg, targetBankDeg, 7.5f, dtSec);
        return this.clientFlightBankDeg;
    }

    public float getSmoothedThroatEmissive(float dtSec) {
        this.clientSmoothThroatEmissive = SmoothAnimMath.expDamp(
                this.clientSmoothThroatEmissive, getThroatEmissive(), 10.0f, dtSec);
        return this.clientSmoothThroatEmissive;
    }

    public float getClientHeadYawDeg() { return this.clientHeadYawDeg; }
    public float getClientHeadPitchDeg() { return this.clientHeadPitchDeg; }

    public static boolean isDebugLoggingEnabled() { return debugLoggingEnabled || CinderDragonConfig.get().debugLogs; }
    public static void setDebugLoggingEnabled(boolean enabled) { debugLoggingEnabled = enabled; }
    public List<CinderDragonHitboxPartEntity> getActiveHitboxParts() { return this.hitboxParts; }

    // --- Cờ phản xạ Đỡ Đòn & Phản Công ---
    public boolean hasPendingParryCounter() {
        return this.pendingParryCounter && !this.isRotationLocked() && !this.isTransitioningPhase() && this.isAlive();
    }

    @Nullable
    public UUID consumePendingParryCounter() {
        this.pendingParryCounter = false;
        this.pendingParryTimeoutTicks = 0;
        UUID id = this.parryAttackerUuid;
        this.parryAttackerUuid = null;
        return id;
    }

    public boolean hasPendingGaleRepulse() {
        return this.pendingGaleRepulse && !this.isRotationLocked() && !this.isTransitioningPhase() && this.isAlive();
    }

    public void consumePendingGaleRepulse() {
        this.pendingGaleRepulse = false;
        this.pendingRepulseTimeoutTicks = 0;
    }

    public boolean isReadyToAttackSoon() {
        return this.meleeAttackRestTicks <= 16 || this.specialSkillRestTicks <= 16;
    }

    public void startGuardAegisCooldown() {
        int cd = Math.max(240, CinderDragonConfig.get().aegisWingCooldown);
        this.skillCooldowns.put(SkillState.GUARD_AEGIS_WING, Math.max(this.skillCooldowns.getOrDefault(SkillState.GUARD_AEGIS_WING, 0), cd));
    }

    /** Toàn bộ chiêu liên quan đến lửa được khóa khỏi Phase 1 và đẩy hoàn toàn sang Phase 2 ("Hỏa Long Vô Form")! */
    public static boolean isFireSkill(SkillState state) {
        return switch (state) {
            case SKILL_CRIMSON_ROAR,
                 SKILL_ETERNAL_STARFALL,
                 SKYFALL_INFERNO,
                 SCORCHED_EARTH_BEAM,
                 CATACLYSM_WING_DIVE,
                 ASHEN_SUPERNOVA -> true;
            default -> false;
        };
    }

    /** 6 Đòn đánh vật lý thường (nghỉ ~3s giữa các đòn). */
    public static boolean isBasicMeleeAttack(SkillState state) {
        return switch (state) {
            case ATTACK_CRIMSON_CLAW,
                 ATTACK_TWIN_CLAW_CROSS,
                 ATTACK_PREDATOR_BITE,
                 ATTACK_CRESCENT_TAIL,
                 ATTACK_METEOR_TAIL_SLAM,
                 ATTACK_SKYWARD_HORN_TOSS -> true;
            default -> false;
        };
    }

    /** Các kỹ năng đặc biệt / phép & lửa (nghỉ ~8s giữa các skill). */
    public static boolean isSpecialSkill(SkillState state) {
        return switch (state) {
            case SKILL_CRIMSON_ROAR,
                 SKILL_ABYSSAL_GRAVITY,
                 SKILL_ETERNAL_STARFALL,
                 SKILL_CRIMSON_BLITZ,
                 SKYFALL_INFERNO,
                 SCORCHED_EARTH_BEAM,
                 CATACLYSM_WING_DIVE,
                 ASHEN_SUPERNOVA -> true;
            default -> false;
        };
    }

    public boolean isSkillOffCooldown(SkillState state) {
        if (isFireSkill(state) && !this.hasEnteredPhase2()) return false;
        return this.skillCooldowns.getOrDefault(state, 0) <= 0;
    }

    public boolean canUseSkill(SkillState state) {
        if (isFireSkill(state) && !this.hasEnteredPhase2()) return false;
        if (this.isRotationLocked() || this.isTransitioningPhase() || this.getSkillState() != SkillState.IDLE) return false;
        if (this.pendingParryCounter || this.pendingGaleRepulse) return false;
        if (this.skillCooldowns.getOrDefault(state, 0) > 0) return false;
        if (isSpecialSkill(state)) {
            return this.specialSkillRestTicks <= 0 && this.pendingChosenSpecial == state;
        }
        if (isBasicMeleeAttack(state)) {
            return this.meleeAttackRestTicks <= 0
                    && this.pendingChosenSpecial == SkillState.IDLE
                    && this.pendingChosenMelee == state;
        }
        return true;
    }

    public void markSkillUsed(SkillState state, int baseCooldownTicks) {
        CinderDragonConfig cfg = CinderDragonConfig.get();
        if (isSpecialSkill(state)) {
            this.skillCooldowns.put(state, 0);
            this.specialSkillRestTicks = cfg.specialSkillIntervalTicks; // Đúng 8.0s (160 ticks) cả Phase 1 & Phase 2
            this.meleeAttackRestTicks = Math.max(this.meleeAttackRestTicks, 36);
        } else if (isBasicMeleeAttack(state)) {
            this.skillCooldowns.put(state, 0);
            this.meleeAttackRestTicks = cfg.meleeAttackIntervalTicks; // Đúng 3.0s (60 ticks) giữa các đòn vật lý
        } else if (state == SkillState.GUARD_AEGIS_WING) {
            this.skillCooldowns.put(state, Math.max(240, Math.max(baseCooldownTicks, cfg.aegisWingCooldown)));
            this.meleeAttackRestTicks = Math.min(this.meleeAttackRestTicks, 12);
        } else {
            this.skillCooldowns.put(state, scaleCooldown(baseCooldownTicks));
            this.meleeAttackRestTicks = Math.max(this.meleeAttackRestTicks, 24);
        }
    }

    public void markUltimateUsed() {
        CinderDragonConfig cfg = CinderDragonConfig.get();
        this.skillCooldowns.put(SkillState.ASHEN_SUPERNOVA, 0);
        this.specialSkillRestTicks = cfg.specialSkillIntervalTicks; // Đúng 8.0s (160 ticks)
        this.meleeAttackRestTicks = Math.max(this.meleeAttackRestTicks, 36);
    }

    private int jitterInterval(int baseTicks, int halfSpread, int minTicks) {
        int spread = Math.max(0, halfSpread);
        int offset = spread > 0 ? (this.random.nextInt(spread * 2 + 1) - spread) : 0;
        return Math.max(minTicks, baseTicks + offset);
    }

    /**
     * Bộ điều phối xoay vòng chiêu không lặp (Shuffle-Bag):
     * - Chiêu nguyên tố / đặc biệt: cách nhau đúng 5.0s (100 ticks), dùng hết toàn bộ chiêu trong vòng mới bắt đầu vòng mới ngẫu nhiên.
     * - Đòn vật lý cận chiến: giữ nguyên khoảng cách ~1.3s (26 ticks), cũng xoay vòng hết các đòn trước khi lặp lại.
     * - Giữ nguyên quy tắc khóa cứng: Phase 1 chỉ dùng chiêu phi-lửa, Phase 2 mở toàn bộ chiêu lửa, KHÔNG dùng Scorched Earth Breath khi < 18b!
     */
    private void tickFairSkillDispatcher(@Nullable LivingEntity target) {
        if (this.choiceExpireTicks > 0) {
            this.choiceExpireTicks--;
            if (this.choiceExpireTicks <= 0) {
                this.pendingChosenSpecial = SkillState.IDLE;
                this.pendingChosenMelee = SkillState.IDLE;
            }
        }

        if (target == null || !target.isAlive() || this.isFlying()
                || this.isRotationLocked() || this.isTransitioningPhase()
                || this.pendingParryCounter || this.pendingGaleRepulse
                || getSkillState() != SkillState.IDLE) {
            return;
        }

        Vec3 toT = target.position().subtract(this.position());
        double centerDist = Math.hypot(toT.x, toT.z);
        Vec3 fwd = getBodyForwardHorizontal();
        double frontDot = centerDist > 1e-4 ? (toT.x * fwd.x + toT.z * fwd.z) / centerDist : 1.0;
        double frontDist = Math.hypot(target.getX() - getFrontPawsWorldPos().x,
                target.getZ() - getFrontPawsWorldPos().z);
        double minFrontDist = Math.min(centerDist, frontDist);

        boolean p2 = this.hasEnteredPhase2();
        float hpRatio = this.getHealth() / Math.max(1.0f, this.getMaxHealth());
        CinderDragonConfig cfg = CinderDragonConfig.get();

        // 1. Ưu tiên Kỹ Năng Đặc Biệt / Nguyên Tố khi đủ nhịp 5.0s (100 ticks)
        if (this.specialSkillRestTicks <= 0 && this.pendingChosenSpecial == SkillState.IDLE) {
            List<SkillState> specialPool = new ArrayList<>(p2 ? PHASE2_SPECIAL_SKILLS_BASE : PHASE1_SPECIAL_SKILLS);
            if (p2 && hpRatio <= cfg.ultimateHpThreshold) {
                specialPool.add(SkillState.ASHEN_SUPERNOVA);
            }

            List<SkillState> specialEligible = new ArrayList<>();
            if (centerDist <= 18.0 && isSkillOffCooldown(SkillState.SKILL_ABYSSAL_GRAVITY)) {
                specialEligible.add(SkillState.SKILL_ABYSSAL_GRAVITY);
            }
            if (centerDist >= 8.0 && centerDist <= 38.0 && frontDot > 0.10
                    && isSkillOffCooldown(SkillState.SKILL_CRIMSON_BLITZ)) {
                specialEligible.add(SkillState.SKILL_CRIMSON_BLITZ);
            }
            if (p2) {
                if (centerDist >= 6.0 && centerDist <= 38.0 && isSkillOffCooldown(SkillState.SKILL_CRIMSON_ROAR)) {
                    specialEligible.add(SkillState.SKILL_CRIMSON_ROAR);
                }
                if (centerDist <= 42.0 && isSkillOffCooldown(SkillState.SKILL_ETERNAL_STARFALL)) {
                    specialEligible.add(SkillState.SKILL_ETERNAL_STARFALL);
                }
                if (centerDist <= 44.0 && isSkillOffCooldown(SkillState.SKYFALL_INFERNO)) {
                    specialEligible.add(SkillState.SKYFALL_INFERNO);
                }
                if (centerDist <= 42.0 && isSkillOffCooldown(SkillState.CATACLYSM_WING_DIVE)) {
                    specialEligible.add(SkillState.CATACLYSM_WING_DIVE);
                }
                // KHÓA CỨNG KHÔNG dùng Scorched Earth Breath khi địch đứng quá sát (< 18 blocks)!
                if (centerDist >= 18.0 && centerDist <= 46.0 * getScaleRatio()
                        && isSkillOffCooldown(SkillState.SCORCHED_EARTH_BEAM)) {
                    specialEligible.add(SkillState.SCORCHED_EARTH_BEAM);
                }
                if (hpRatio <= cfg.ultimateHpThreshold && centerDist <= 40.0
                        && isSkillOffCooldown(SkillState.ASHEN_SUPERNOVA)) {
                    specialEligible.add(SkillState.ASHEN_SUPERNOVA);
                }
            }

            if (!specialEligible.isEmpty()) {
                this.pendingChosenSpecial = pickFromCycleBag(
                        this.remainingSpecialSkills, this.usedSpecialInCycle,
                        specialPool, specialEligible, this.lastSpecialSkill);
                this.pendingChosenMelee = SkillState.IDLE;
                this.choiceExpireTicks = 12;
                return;
            }
        }

        // 2. 6 Đòn Đánh Vật Lý Thường (giữ nguyên nhịp ~1.3s + xoay vòng không lặp hết các đòn!)
        if (this.meleeAttackRestTicks <= 0 && this.pendingChosenMelee == SkillState.IDLE) {
            List<SkillState> meleeEligible = new ArrayList<>();
            if (frontDot > 0.20 && minFrontDist <= 16.5 && isSkillOffCooldown(SkillState.ATTACK_CRIMSON_CLAW)) {
                meleeEligible.add(SkillState.ATTACK_CRIMSON_CLAW);
            }
            if (frontDot > 0.35 && minFrontDist <= 16.5 && isSkillOffCooldown(SkillState.ATTACK_TWIN_CLAW_CROSS)) {
                meleeEligible.add(SkillState.ATTACK_TWIN_CLAW_CROSS);
            }
            if (frontDot > 0.40 && centerDist >= 3.0 && centerDist <= 20.25
                    && isSkillOffCooldown(SkillState.ATTACK_PREDATOR_BITE)) {
                meleeEligible.add(SkillState.ATTACK_PREDATOR_BITE);
            }
            if (frontDot > 0.35 && minFrontDist <= 15.0 && isSkillOffCooldown(SkillState.ATTACK_SKYWARD_HORN_TOSS)) {
                meleeEligible.add(SkillState.ATTACK_SKYWARD_HORN_TOSS);
            }
            if (frontDot < 0.25 && centerDist <= 24.0 && isSkillOffCooldown(SkillState.ATTACK_CRESCENT_TAIL)) {
                meleeEligible.add(SkillState.ATTACK_CRESCENT_TAIL);
            }
            if (frontDot < -0.10 && centerDist >= 7.5 && centerDist <= 27.75
                    && isSkillOffCooldown(SkillState.ATTACK_METEOR_TAIL_SLAM)) {
                meleeEligible.add(SkillState.ATTACK_METEOR_TAIL_SLAM);
            }

            if (meleeEligible.isEmpty() && centerDist <= 22.0) {
                if (frontDot >= 0.0 && isSkillOffCooldown(SkillState.ATTACK_CRIMSON_CLAW)) {
                    meleeEligible.add(SkillState.ATTACK_CRIMSON_CLAW);
                } else if (isSkillOffCooldown(SkillState.ATTACK_CRESCENT_TAIL)) {
                    meleeEligible.add(SkillState.ATTACK_CRESCENT_TAIL);
                }
            }

            if (!meleeEligible.isEmpty()) {
                this.pendingChosenMelee = pickFromCycleBag(
                        this.remainingMeleeSkills, this.usedMeleeInCycle,
                        ALL_MELEE_SKILLS, meleeEligible, this.lastMeleeSkill);
                this.choiceExpireTicks = 10;
            }
        }
    }

    private void shuffleSkillList(List<SkillState> list) {
        for (int i = list.size() - 1; i > 0; i--) {
            int j = this.random.nextInt(i + 1);
            SkillState tmp = list.get(i);
            list.set(i, list.get(j));
            list.set(j, tmp);
        }
    }

    private SkillState pickFromCycleBag(List<SkillState> bag, Set<SkillState> usedInCycle,
                                        List<SkillState> fullPool, List<SkillState> eligibleNow,
                                        SkillState lastUsed) {
        if (eligibleNow.isEmpty()) return SkillState.IDLE;

        // Đồng bộ danh sách trong túi theo pool hiện tại (hỗ trợ tự nạp Ashen Supernova khi xuống <= 45% HP!)
        bag.removeIf(s -> !fullPool.contains(s));
        for (SkillState s : fullPool) {
            if (!usedInCycle.contains(s) && !bag.contains(s)) {
                bag.add(this.random.nextInt(bag.size() + 1), s);
            }
        }

        // Chọn chiêu chưa dùng đầu tiên theo thứ tự ngẫu nhiên đang hợp tầm/điều kiện
        for (SkillState s : bag) {
            if (eligibleNow.contains(s)) {
                return s;
            }
        }

        // Hết toàn bộ chiêu hợp lệ trong vòng hiện tại -> mở vòng lặp mới bằng 1 chiêu ngẫu nhiên (tránh lặp liền kề!)
        usedInCycle.clear();
        bag.clear();
        bag.addAll(fullPool);
        shuffleSkillList(bag);

        if (eligibleNow.size() > 1) {
            for (SkillState s : bag) {
                if (eligibleNow.contains(s) && s != lastUsed) {
                    return s;
                }
            }
        }
        for (SkillState s : bag) {
            if (eligibleNow.contains(s)) {
                return s;
            }
        }
        return eligibleNow.get(0);
    }

    public void addPendingStarfallSpear(Vec3 originSky, Vec3 targetGround, float impactRadius,
                                        float damage, int chargeTicks, int flightTicks) {
        if (this.pendingStarfallSpears.size() >= 24) {
            this.pendingStarfallSpears.remove(0);
        }
        this.pendingStarfallSpears.add(new PendingStarfallSpear(
                originSky, targetGround, impactRadius, damage, chargeTicks, flightTicks));
    }

    public void addFirePatch(Vec3 pos, float radius, int durationTicks, float tickDamage) {
        if (this.activeFirePatches.size() >= 24) {
            this.activeFirePatches.remove(0);
        }
        this.activeFirePatches.add(new FirePatch(pos, radius, durationTicks, tickDamage));
    }

    // =========================================================================
    // TICK CHÍNH: KHÓA PITCH, PHASE 2, THIẾT DỰC BÍCH PHẢN ĐẠN, MƯA LAO, MULTIPART
    // =========================================================================
    @Override
    public void tick() {
        super.tick();

        // Quy tắc I: Ép pitch đầu = 0 khi thi triển bất kỳ skill nào (chống 100% lỗi cắm đầu xuống đất)!
        if (isCastingSkill()) {
            this.setXRot(0.0f);
            this.xRotO = 0.0f;
        } else {
            this.setXRot(Mth.clamp(this.getXRot(), -22.0f, 8.0f));
        }

        if (!(this.level() instanceof ServerLevel sl)) return;

        if (!this.isTransitioningPhase() && !this.isRotationLocked()) {
            SkillState curState = getSkillState();
            if (this.specialSkillRestTicks > 0 && !isSpecialSkill(curState)) {
                this.specialSkillRestTicks--;
            }
            if (this.meleeAttackRestTicks > 0 && !isBasicMeleeAttack(curState)) {
                this.meleeAttackRestTicks--;
            }
            if (curState == SkillState.IDLE) {
                this.activeSkillWatchdogTicks = 0;
            } else if (curState != SkillState.PHASE_CHANGE) {
                if (++this.activeSkillWatchdogTicks > 140) {
                    this.activeSkillWatchdogTicks = 0;
                    setActionSpeedMultiplier(1.0f);
                    setSkillState(SkillState.IDLE);
                }
            }
        }
        if (this.parryInternalCooldown > 0) this.parryInternalCooldown--;
        if (this.repulseCooldownTicks > 0) this.repulseCooldownTicks--;
        if (this.aegisReflectDebounceTicks > 0) this.aegisReflectDebounceTicks--;
        if (this.pendingParryCounter) {
            if (++this.pendingParryTimeoutTicks > 20) {
                this.pendingParryCounter = false;
                this.pendingParryTimeoutTicks = 0;
                this.parryAttackerUuid = null;
            }
        } else {
            this.pendingParryTimeoutTicks = 0;
        }
        if (this.pendingGaleRepulse) {
            if (++this.pendingRepulseTimeoutTicks > 20) {
                this.pendingGaleRepulse = false;
                this.pendingRepulseTimeoutTicks = 0;
            }
        } else {
            this.pendingRepulseTimeoutTicks = 0;
        }

        for (Map.Entry<SkillState, Integer> e : this.skillCooldowns.entrySet()) {
            if (e.getValue() > 0) e.setValue(e.getValue() - 1);
        }

        if (this.isSpawningIn()) {
            tickVolcanicEmergence(sl);
        } else if (this.isTransitioningPhase()) {
            tickPhase2Transition(sl);
        } else if (getSkillState() == SkillState.IDLE && getThroatEmissive() > 0.0f) {
            setThroatEmissive(Math.max(0.0f, getThroatEmissive() - 0.10f));
        }

        LivingEntity target = this.getTarget();
        tickFairSkillDispatcher(target);
        boolean inCombat = (target != null && target.isAlive())
                || getSkillState() != SkillState.IDLE
                || isSpawningIn()
                || isTransitioningPhase()
                || isFlying()
                || this.getDeltaMovement().horizontalDistanceSqr() > 0.004;
        if (inCombat) {
            if (isSleeping()) setSleeping(false);
            this.sleepIdleTicks = 0;
        } else {
            this.sleepIdleTicks++;
            if (this.sleepIdleTicks >= 80 && !isSleeping()) {
                setSleeping(true);
            }
        }

        // Thiết Dực Bích: phản ngược lại toàn bộ mũi tên / đạn bay vào mặt trước!
        if (isWingGuarding()) {
            reflectFrontalProjectiles(sl);
        }

        if (this.isAlive() && !this.isRemoved()) {
            ensureAndSyncHitboxParts(sl);
        } else {
            clearHitboxParts();
        }

        tickPendingStarfallSpears(sl);
        tickFirePatches(sl);
        tickTemporaryFireBlocks(sl);

        CinderDragonConfig cfg = CinderDragonConfig.get();
        if (this.tickCount % 5 == 0) {
            syncBossBarPlayers(sl, cfg.bossBarRadius);
        }
        this.outOfCombatTicks = tickOutOfCombatRegen(sl, this.outOfCombatTicks,
                cfg.outOfCombatHealRadius, cfg.outOfCombatHealDelayTicks, cfg.outOfCombatHealPerSecond);

        if (!isFlying() && !isRotationLocked() && !isTransitioningPhase() && getSkillState() == SkillState.IDLE) {
            if (target != null && target.isAlive() && this.distanceToSqr(target) > 144.0) {
                if (this.position().distanceToSqr(this.lastAnchorPos) < 1.2) {
                    this.stuckTicks++;
                    if (this.stuckTicks >= 60) {
                        this.stuckTicks = 0;
                        Vec3 toTarget = target.position().subtract(this.position());
                        Vec3 h = new Vec3(toTarget.x, 0, toTarget.z);
                        if (h.lengthSqr() > 1e-4) {
                            Vec3 step = h.normalize().scale(0.58);
                            this.setDeltaMovement(step.x, 0.45, step.z);
                            this.hurtMarked = true;
                        }
                    }
                } else {
                    this.lastAnchorPos = this.position();
                    this.stuckTicks = 0;
                }
            } else {
                this.stuckTicks = 0;
            }
        }
    }

    /** Đồng bộ âm thanh, phát sáng cổ họng và tia dung nham chuẩn nhịp cho hoạt ảnh trồi lên 3.20s (64 ticks)! */
    private void tickVolcanicEmergence(ServerLevel sl) {
        int rem = getSpawnAnimTicks();
        int elapsed = SPAWN_ANIM_DURATION - rem;
        float ratio = getScaleRatio();

        // 1. Giai đoạn phá tầng đất (0..32 ticks): nứt vỡ mặt đất & phun tia dung nham mảnh dọc miệng hố (0 khói đen!)
        if (elapsed == 2) {
            ModNetworking.sendCinderDragonVfxNearby(sl, CinderDragonVfxPayload.KIND_DIVE_IMPACT,
                    this.position().add(0, 0.05, 0), Vec3.ZERO, 10.5f * ratio, isEnragedVisual());
        }
        if (elapsed <= 32) {
            setThroatEmissive(0.15f + (elapsed / 32.0f) * 0.45f);
            if (elapsed % 2 == 0) {
                double ringR = (2.8 + (elapsed / 32.0) * 4.5) * ratio;
                for (int i = 0; i < 4; i++) {
                    double ang = this.random.nextDouble() * Math.PI * 2.0;
                    double rad = ringR * (0.55 + this.random.nextDouble() * 0.55);
                    double px = this.getX() + Math.cos(ang) * rad;
                    double pz = this.getZ() + Math.sin(ang) * rad;
                    sl.sendParticles(ParticleTypes.LAVA, px, this.getY() + 0.35, pz, 1, 0.25, 0.40, 0.25, 0.08);
                    sl.sendParticles(ParticleTypes.FLAME, px, this.getY() + 0.55, pz, 2, 0.35, 0.65, 0.35, 0.07);
                }
            }
        }

        // 2. Nhịp bung rộng đôi cánh 31 block (tick 32 = 1.60s)
        if (elapsed == 32) {
            sl.playSound(null, this.blockPosition(), ModSounds.CINDER_WING_FLAP, SoundSource.HOSTILE, 3.0f, 0.72f);
            ModNetworking.sendShakeNearby(sl, this.position(), 56.0 * ratio, 1.4f, 12);
        }

        // 3. Đỉnh điểm vươn ngực gầm vang trời (tick 38 = 1.90s -> 52 = 2.60s)
        if (elapsed == 38) {
            setThroatEmissive(1.0f);
            sl.playSound(null, this.blockPosition(), ModSounds.CINDER_ROAR, SoundSource.HOSTILE, 3.4f, 0.76f);
            ModNetworking.sendCinderDragonVfxNearby(sl, CinderDragonVfxPayload.KIND_DIVE_IMPACT,
                    this.position().add(0, 0.05, 0), Vec3.ZERO, 13.5f * ratio, isEnragedVisual());
            ModNetworking.sendShakeNearby(sl, this.position(), 74.0 * ratio, 2.4f, 22);
            for (int i = 0; i < 24; i++) {
                double ang = (Math.PI * 2.0 * i) / 24.0;
                double rad = (3.5 + this.random.nextDouble() * 5.0) * ratio;
                sl.sendParticles(ParticleTypes.FLAME,
                        this.getX() + Math.cos(ang) * rad, this.getY() + 1.2 + this.random.nextDouble() * 3.0,
                        this.getZ() + Math.sin(ang) * rad, 2, 0.3, 0.6, 0.3, 0.14);
                if (i % 2 == 0) {
                    sl.sendParticles(ParticleTypes.LAVA,
                            this.getX() + Math.cos(ang) * rad * 0.75, this.getY() + 0.8,
                            this.getZ() + Math.sin(ang) * rad * 0.75, 1, 0.2, 0.3, 0.2, 0.08);
                }
            }
        } else if (elapsed > 38 && elapsed <= 52) {
            setThroatEmissive(0.84f + 0.16f * Mth.sin(elapsed * 0.55f));
        }

        // 4. Đập 2 chi trước xuống mặt đất dứt khoát (tick 57 = 2.85s) rồi thu về tư thế chiến đấu mượt
        if (elapsed == 57) {
            Vec3 front = getFrontPawsWorldPos();
            sl.playSound(null, BlockPos.containing(front), ModSounds.CINDER_SLAM, SoundSource.HOSTILE, 2.8f, 0.68f);
            ModNetworking.sendCinderDragonVfxNearby(sl, CinderDragonVfxPayload.KIND_EMBER_IMPACT,
                    front.add(0, 0.05, 0), Vec3.ZERO, 7.5f * ratio, isEnragedVisual());
            ModNetworking.sendShakeNearby(sl, front, 48.0 * ratio, 1.75f, 12);
            for (int i = 0; i < 16; i++) {
                double ang = (Math.PI * 2.0 * i) / 16.0;
                sl.sendParticles(ParticleTypes.FLAME,
                        front.x + Math.cos(ang) * 3.8 * ratio, front.y + 0.25,
                        front.z + Math.sin(ang) * 3.8 * ratio, 2, 0.25, 0.2, 0.25, 0.09);
            }
        } else if (elapsed > 52) {
            float cool = Mth.clamp(1.0f - (elapsed - 52) / 12.0f, 0.0f, 1.0f);
            setThroatEmissive(cool * 0.75f);
        }
    }

    /** Phản ngược toàn bộ mũi tên / đạn bay từ phía trước khi đang bật Thiết Dực Bích! */
    private void reflectFrontalProjectiles(ServerLevel level) {
        double s = getScaleRatio();
        Vec3 fwd = getBodyForwardHorizontal();
        Vec3 shieldCenter = getChestFrontWorldPos().add(fwd.scale(4.5 * s));
        AABB box = new AABB(
                shieldCenter.x - 8.5 * s, shieldCenter.y - 6.0 * s, shieldCenter.z - 8.5 * s,
                shieldCenter.x + 8.5 * s, shieldCenter.y + 6.5 * s, shieldCenter.z + 8.5 * s);
        for (Projectile proj : level.getEntitiesOfClass(Projectile.class, box,
                p -> p.isAlive() && p.getOwner() != this && !this.reflectedProjectileIds.contains(p.getUUID()))) {
            Vec3 toProj = proj.position().subtract(this.position());
            double h = Math.hypot(toProj.x, toProj.z);
            double dot = h > 1e-4 ? (toProj.x * fwd.x + toProj.z * fwd.z) / h : 1.0;
            if (dot > CinderDragonConfig.get().aegisWingDotThreshold) {
                reflectSingleProjectile(level, proj);
            }
        }
    }

    private void reflectSingleProjectile(ServerLevel level, Projectile proj) {
        this.reflectedProjectileIds.add(proj.getUUID());
        Entity origOwner = proj.getOwner();
        Vec3 reflDir;
        if (origOwner != null && origOwner.isAlive()) {
            reflDir = origOwner.position().add(0, origOwner.getBbHeight() * 0.5, 0)
                    .subtract(proj.position()).normalize();
        } else {
            Vec3 vel = proj.getDeltaMovement();
            reflDir = vel.lengthSqr() > 1e-4 ? vel.scale(-1.0).normalize() : getBodyForwardHorizontal();
        }
        double speed = Math.max(1.8, proj.getDeltaMovement().length() * 1.25);
        proj.setOwner(this);
        proj.setDeltaMovement(reflDir.scale(speed));
        proj.hurtMarked = true;
        ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_AEGIS_REFLECT_FLASH,
                proj.position(), reflDir, 3.2f, isEnragedVisual());
        level.playSound(null, proj.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 2.0f, 1.28f);
        level.playSound(null, proj.blockPosition(), ModSounds.KATANA_PARRY, SoundSource.HOSTILE, 1.8f, 1.10f);
    }

    private void tickPendingStarfallSpears(ServerLevel level) {
        if (this.pendingStarfallSpears.isEmpty()) return;
        List<PendingStarfallSpear> snapshot = new ArrayList<>(this.pendingStarfallSpears);
        for (PendingStarfallSpear spear : snapshot) {
            if (!this.pendingStarfallSpears.contains(spear)) continue;
            spear.chargeTicksLeft--;
            if (spear.chargeTicksLeft > 0) continue;
            this.pendingStarfallSpears.remove(spear);

            // Phóng thực thể Tia Lửa (EternalFlareStreakEntity) trực tiếp từ tâm vòng phép 2D Fairy Tail trên không!
            level.playSound(null, spear.originSky.x, spear.originSky.y, spear.originSky.z,
                    ModSounds.CINDER_FIREBALL, SoundSource.HOSTILE, 2.2f, 1.18f);
            EternalFlareStreakEntity.spawn(level, this, spear.originSky, spear.targetGround,
                    spear.damage, isEnragedVisual());
        }
    }

    /** Giữ tầm nhìn Cinder Dragon hoàn toàn sạch sẽ — TUYỆT ĐỐI KHÔNG spawn hạt khói đen `SMOKE`! */
    @Override
    protected void spawnAmbientAura(ServerLevel level) {
        // Intentional no-op: no black smoke clutter.
    }

    /**
     * Phun hạt lửa tối giản (`FLAME`, `SMALL_FLAME`, `LAVA` thưa — TUYỆT ĐỐI KHÔNG khói đen)
     * và đốt cháy tạm thời ngẫu nhiên các ngọn lửa `Blocks.FIRE` trên bề mặt đất bị luồng lửa quét qua!
     */
    public void spawnBreathEmbersAndIgniteGround(ServerLevel level, Vec3 origin, Vec3 dir,
                                                 double length, double maxRadius, boolean igniteGround) {
        if (length < 2.0) return;

        // 1. Hạt lửa & tàn lửa tối giản dọc theo luồng khạc (7 điểm thưa, không gây mù màn hình, 0 khói!)
        int samples = 7;
        for (int i = 1; i <= samples; i++) {
            double frac = i / (double) samples;
            double dist = 2.8 + frac * (length - 2.8);
            double coneR = 0.45 + frac * maxRadius * 0.72;
            Vec3 p = origin.add(dir.scale(dist));
            double ox = (this.random.nextDouble() - 0.5) * coneR;
            double oy = (this.random.nextDouble() - 0.5) * coneR * 0.65;
            double oz = (this.random.nextDouble() - 0.5) * coneR;

            level.sendParticles(ParticleTypes.FLAME, p.x + ox, p.y + oy, p.z + oz,
                    1, coneR * 0.25, coneR * 0.18, coneR * 0.25, 0.035);
            level.sendParticles(ParticleTypes.SMALL_FLAME, p.x - ox * 0.6, p.y - oy * 0.5, p.z - oz * 0.6,
                    1, coneR * 0.30, coneR * 0.22, coneR * 0.30, 0.045);
            if (this.random.nextFloat() < 0.34f) {
                level.sendParticles(ParticleTypes.LAVA, p.x + ox * 0.5, p.y + oy * 0.5, p.z + oz * 0.5,
                        1, 0.15, 0.15, 0.15, 0.04);
            }
        }

        if (!igniteGround) return;

        // 2. Raycast điểm luồng lửa chạm thẳng mặt đất/vật cản -> đặt lửa cháy tạm thời
        Vec3 end = origin.add(dir.scale(length));
        BlockHitResult hit = level.clip(new ClipContext(
                origin, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockPos hitPos = hit.getBlockPos();
            igniteTemporaryGroundFire(level, hitPos.above(), 55 + this.random.nextInt(35));
            BlockPos jitter = hitPos.offset(this.random.nextInt(3) - 1, 0, this.random.nextInt(3) - 1);
            igniteTemporaryGroundFire(level, jitter.above(), 45 + this.random.nextInt(35));
        }

        // 3. Ngẫu nhiên đặt thêm vài ngọn lửa `Blocks.FIRE` trên bề mặt block sát dưới luồng lửa quét qua
        int groundChecks = 3;
        for (int i = 0; i < groundChecks; i++) {
            double dist = 5.0 + this.random.nextDouble() * Math.max(4.0, length - 6.0);
            double coneR = 0.6 + (dist / length) * maxRadius * 0.85;
            Vec3 pt = origin.add(dir.scale(dist));
            int bx = Mth.floor(pt.x + (this.random.nextDouble() - 0.5) * coneR * 1.4);
            int bz = Mth.floor(pt.z + (this.random.nextDouble() - 0.5) * coneR * 1.4);
            int startY = Mth.floor(pt.y);
            for (int dy = 0; dy <= 5; dy++) {
                BlockPos firePos = new BlockPos(bx, startY - dy, bz);
                BlockPos belowPos = firePos.below();
                if (!level.isInWorldBounds(firePos) || !level.isInWorldBounds(belowPos)) break;
                BlockState at = level.getBlockState(firePos);
                BlockState below = level.getBlockState(belowPos);
                if (at.isAir() && below.isFaceSturdy(level, belowPos, Direction.UP)) {
                    if (this.random.nextFloat() < 0.58f) {
                        igniteTemporaryGroundFire(level, firePos, 45 + this.random.nextInt(35));
                    }
                    break;
                }
                if (!at.isAir() && !at.is(Blocks.FIRE)) {
                    break;
                }
            }
        }
    }

    public void igniteTemporaryGroundFire(ServerLevel level, BlockPos pos, int durationTicks) {
        if (!level.isInWorldBounds(pos)) return;
        BlockState cur = level.getBlockState(pos);
        if (cur.is(Blocks.FIRE)) {
            for (TemporaryFireBlock tf : this.temporaryFireBlocks) {
                if (tf.pos.equals(pos)) {
                    tf.ticksLeft = Math.max(tf.ticksLeft, durationTicks);
                    return;
                }
            }
            return;
        }
        if (!cur.isAir()) return;
        BlockPos belowPos = pos.below();
        if (!level.isInWorldBounds(belowPos)) return;
        BlockState below = level.getBlockState(belowPos);
        if (!below.isFaceSturdy(level, belowPos, Direction.UP)) return;
        BlockState fireState = Blocks.FIRE.defaultBlockState();
        if (!fireState.canSurvive(level, pos)) return;

        if (this.temporaryFireBlocks.size() >= 160) {
            TemporaryFireBlock oldest = this.temporaryFireBlocks.remove(0);
            if (level.getBlockState(oldest.pos).is(Blocks.FIRE)) {
                level.setBlock(oldest.pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        level.setBlock(pos, fireState, Block.UPDATE_ALL);
        this.temporaryFireBlocks.add(new TemporaryFireBlock(pos.immutable(), Math.max(20, durationTicks)));
    }

    private void tickTemporaryFireBlocks(ServerLevel level) {
        if (this.temporaryFireBlocks.isEmpty()) return;
        Iterator<TemporaryFireBlock> it = this.temporaryFireBlocks.iterator();
        while (it.hasNext()) {
            TemporaryFireBlock tf = it.next();
            tf.ticksLeft--;
            if (tf.ticksLeft <= 0) {
                if (level.isLoaded(tf.pos) && level.getBlockState(tf.pos).is(Blocks.FIRE)) {
                    level.setBlock(tf.pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
                it.remove();
            }
        }
    }

    private void clearTemporaryFireBlocks() {
        if (this.temporaryFireBlocks.isEmpty()) return;
        if (this.level() instanceof ServerLevel sl) {
            for (TemporaryFireBlock tf : this.temporaryFireBlocks) {
                if (sl.isLoaded(tf.pos) && sl.getBlockState(tf.pos).is(Blocks.FIRE)) {
                    sl.setBlock(tf.pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
        this.temporaryFireBlocks.clear();
    }

    private void tickFirePatches(ServerLevel level) {
        if (this.activeFirePatches.isEmpty()) return;
        Iterator<FirePatch> it = this.activeFirePatches.iterator();
        while (it.hasNext()) {
            FirePatch fp = it.next();
            fp.ticksLeft--;
            if (fp.ticksLeft <= 0) {
                it.remove();
                continue;
            }
            if (fp.ticksLeft % 10 == 0) {
                AABB box = new AABB(fp.pos.x - fp.radius, fp.pos.y - 1.0, fp.pos.z - fp.radius,
                        fp.pos.x + fp.radius, fp.pos.y + 2.5, fp.pos.z + fp.radius);
                for (LivingEntity p : level.getEntitiesOfClass(LivingEntity.class, box, this::isValidBossVictim)) {
                    if (p.position().distanceTo(fp.pos) <= fp.radius + 0.5) {
                        com.abyssalrpg.combat.KatanaCombatHandler.runUnparryableMagic(() ->
                                p.hurt(this.damageSources().mobAttack(this), fp.tickDamage));
                        p.igniteForSeconds(3);
                    }
                }
            }
            if (fp.ticksLeft % 14 == 0) {
                ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_FIRE_PATCH,
                        fp.pos, Vec3.ZERO, fp.radius, isEnragedVisual());
            }
        }
    }

    @Override
    public void travel(Vec3 travelVector) {
        if (isFlying()) {
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(0.92));
            this.calculateEntityAnimation(false);
        } else {
            super.travel(travelVector);
        }
    }

    private void ensureAndSyncHitboxParts(ServerLevel level) {
        float ratio = getScaleRatio();
        if (this.hitboxParts.size() != MULTIPART_SPECS.length) {
            clearHitboxParts();
            for (PartSpec spec : MULTIPART_SPECS) {
                this.hitboxParts.add(CinderDragonHitboxPartEntity.create(
                        level, this, spec.name(),
                        spec.baseWidth() * ratio, spec.baseHeight() * ratio, spec.damageMultiplier()));
            }
        }
        double totalScale = getConfiguredScale();
        boolean flying = isFlying();
        boolean sleeping = isSleeping();
        for (int i = 0; i < MULTIPART_SPECS.length; i++) {
            CinderDragonHitboxPartEntity part = this.hitboxParts.get(i);
            PartSpec spec = MULTIPART_SPECS[i];
            if (part.isRemoved() || part.level() != level) {
                part = CinderDragonHitboxPartEntity.create(
                        level, this, spec.name(),
                        spec.baseWidth() * ratio, spec.baseHeight() * ratio, spec.damageMultiplier());
                this.hitboxParts.set(i, part);
            }
            float yOff = spec.modelY();
            if (sleeping) {
                yOff = Math.max(0.0f, yOff - 7.5f);
            } else if (flying && (spec.name().equals("wing_l") || spec.name().equals("wing_r"))) {
                yOff += 6.0f;
            }
            Vec3 wp = modelPointToWorld(spec.modelX(), yOff, spec.modelZ(), totalScale);
            part.setPartDimensions(spec.baseWidth() * ratio, spec.baseHeight() * ratio);
            part.syncPositionFromBone(wp.x, wp.y, wp.z, this.yBodyRot);
        }
    }

    public void clearHitboxParts() {
        for (CinderDragonHitboxPartEntity part : this.hitboxParts) {
            if (part != null && !part.isRemoved()) part.discard();
        }
        this.hitboxParts.clear();
    }

    // =========================================================================
    // IV. 3 CƠ CHẾ ĐỠ ĐÒN / PHẢN CÔNG + PHASE 2 VÔ FORM DEATH-INTERCEPT
    // =========================================================================
    public boolean hurtFromPart(CinderDragonHitboxPartEntity part, DamageSource source, float amount) {
        if (this.level().isClientSide || !this.isAlive() || this.isRemoved()) return false;
        long now = this.level().getGameTime();
        UUID attackerId = source.getEntity() != null ? source.getEntity().getUUID() : null;
        if (now == this.lastPartHitTick && attackerId != null && attackerId.equals(this.lastPartHitAttacker)) {
            return false;
        }
        this.lastPartHitTick = now;
        this.lastPartHitAttacker = attackerId;

        float scaledAmount = amount * part.getDamageMultiplier();
        boolean result = this.hurt(source, scaledAmount);
        if (result) {
            this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
        }
        return result;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING)) {
            return false;
        }
        if (this.isTransitioningPhase() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        if (isSleeping()) {
            setSleeping(false);
        }

        if (!this.level().isClientSide && this.level() instanceof ServerLevel sl
                && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            CinderDragonConfig cfg = CinderDragonConfig.get();
            Entity attackerEnt = source.getEntity();
            boolean isProjectile = source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() instanceof Projectile;
            boolean isDirectMelee = !isProjectile
                    && source.getDirectEntity() instanceof LivingEntity directAttacker
                    && directAttacker == attackerEnt;
            boolean isRangedWave = !isDirectMelee && attackerEnt != null
                    && attackerEnt.distanceToSqr(this) > 100.0; // > 10 blocks tầm xa / kiếm khí

            // 1. Thiết Dực Bích (`guard_aegis_wing`): chặn 80% sát thương cận chiến & PHẢN NGƯỢC đạn/kiếm khí!
            if (isWingGuarding() && computeAttackDotProduct(source) > cfg.aegisWingDotThreshold) {
                Vec3 fwd = getBodyForwardHorizontal();
                Vec3 shieldPos = getChestFrontWorldPos().add(fwd.scale(4.2 * getScaleRatio()));
                ModNetworking.sendCinderDragonVfxNearby(sl, CinderDragonVfxPayload.KIND_AEGIS_REFLECT_FLASH,
                        shieldPos, fwd, 4.5f, isEnragedVisual());
                sl.playSound(null, this.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 2.2f, 0.88f);
                if (isProjectile) {
                    if (source.getDirectEntity() instanceof Projectile p && !this.reflectedProjectileIds.contains(p.getUUID())) {
                        reflectSingleProjectile(sl, p);
                    }
                    return false;
                }
                if (isRangedWave) {
                    if (attackerEnt instanceof LivingEntity livingAttacker && livingAttacker.isAlive()
                            && this.aegisReflectDebounceTicks <= 0) {
                        this.aegisReflectDebounceTicks = 14;
                        float reflectedDmg = Mth.clamp(amount * 0.35f, 4.0f, 22.0f);
                        com.abyssalrpg.combat.KatanaCombatHandler.runUnparryableMagic(() ->
                                livingAttacker.hurt(this.damageSources().indirectMagic(this, this), reflectedDmg));
                        sl.playSound(null, livingAttacker.blockPosition(), ModSounds.KATANA_PARRY, SoundSource.HOSTILE, 2.0f, 1.15f);
                    }
                    amount *= cfg.aegisWingDamageMultiplier; // Giảm 80% sát thương thay vì miễn nhiễm hoàn toàn
                } else {
                    amount *= cfg.aegisWingDamageMultiplier; // Chặn 80% sát thương cận chiến!
                }
            }

            // 2. Hắc Giác Gạt Kiếm (`parry_horn_cross`): gạt đòn khi bị đánh cận chiến liên tục 3 hit trong 1.5s!
            if (isDirectMelee && !isFlying() && !isWingGuarding()
                    && getSkillState() == SkillState.IDLE
                    && !isReadyToAttackSoon()
                    && this.parryInternalCooldown <= 0
                    && !this.pendingParryCounter) {
                long now = sl.getGameTime();
                while (!this.recentMeleeHitTicks.isEmpty() && (now - this.recentMeleeHitTicks.peekFirst()) > cfg.parryWindowTicks) {
                    this.recentMeleeHitTicks.pollFirst();
                }
                this.recentMeleeHitTicks.addLast(now);
                float effectiveParryChance = Math.min(0.22f, cfg.parryChance);
                if (this.recentMeleeHitTicks.size() >= cfg.parryRequiredMeleeHits
                        && this.random.nextFloat() < effectiveParryChance) {
                    this.recentMeleeHitTicks.clear();
                    this.parryInternalCooldown = Math.max(150, cfg.parryInternalCooldown);
                    this.pendingParryCounter = true;
                    this.pendingParryTimeoutTicks = 0;
                    this.parryAttackerUuid = attackerEnt.getUUID();

                    Vec3 sparkPos = attackerEnt.position().add(0, 1.5, 0)
                            .lerp(getMouthFlameWorldPos(), 0.40);
                    Vec3 dir = attackerEnt.position().subtract(this.position()).normalize();
                    ModNetworking.sendCinderDragonVfxNearby(sl, CinderDragonVfxPayload.KIND_HORN_PARRY_CIRCLE,
                            sparkPos, dir, 3.2f, isEnragedVisual());
                    sl.playSound(null, this.blockPosition(), SoundEvents.ANVIL_PLACE, SoundSource.HOSTILE, 2.2f, 1.42f);
                    sl.playSound(null, this.blockPosition(), ModSounds.KATANA_PARRY, SoundSource.HOSTILE, 2.4f, 0.80f);

                    // Làm khựng nhẹ người chơi (không khóa cứng tốc đánh để giữ nhịp giao tranh mượt!)
                    if (attackerEnt instanceof LivingEntity living) {
                        int stagger = Math.min(10, Math.max(6, cfg.parryPlayerStaggerTicks));
                        living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, stagger, 1, false, true, true));
                        living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, stagger, 0, false, true, true));
                        if (living instanceof Player p && !p.getMainHandItem().isEmpty()) {
                            p.getCooldowns().addCooldown(p.getMainHandItem().getItem(), Math.min(6, stagger));
                        }
                    }

                    Vec3 push = new Vec3(dir.x, 0, dir.z);
                    if (push.lengthSqr() > 1e-4) {
                        push = push.normalize();
                        attackerEnt.setDeltaMovement(attackerEnt.getDeltaMovement().add(push.x * 0.65, 0.22, push.z * 0.65));
                        attackerEnt.hurtMarked = true;
                    }
                    return false;
                }
            }

            // 3. Chặn cái chết Phase 1 -> Kích hoạt biến hình Phase 2 "Hỏa Long Vô Form"!
            if (!this.hasEnteredPhase2()) {
                float est = estimatePostArmorDamage(source, amount);
                float threshold = (float) Math.max(1.0, this.getMaxHealth() * cfg.phase2TriggerHpRatio);
                if (this.getHealth() - est <= threshold) {
                    triggerPhase2Transition(sl);
                    return true;
                }
            }
        }

        float hpBefore = this.getHealth();
        boolean hurtApplied = super.hurt(source, amount);

        // 4. Bạo Phong Bật Nhảy (`evade_gale_repulse`): mất > 15% máu trong 2.0s!
        if (hurtApplied && !this.level().isClientSide && this.level() instanceof ServerLevel sl
                && this.isAlive() && !this.isFlying() && !this.isTransitioningPhase()
                && this.repulseCooldownTicks <= 0 && !this.pendingGaleRepulse) {
            float lost = Math.max(0.0f, hpBefore - this.getHealth());
            if (lost > 0.01f) {
                long now = sl.getGameTime();
                CinderDragonConfig cfg = CinderDragonConfig.get();
                this.recentDamageSamples.addLast(new DamageSample(now, lost));
                while (!this.recentDamageSamples.isEmpty() && (now - this.recentDamageSamples.peekFirst().tick()) > cfg.repulseWindowTicks) {
                    this.recentDamageSamples.pollFirst();
                }
                float totalLoss = 0.0f;
                for (DamageSample ds : this.recentDamageSamples) totalLoss += ds.amount();
                if (totalLoss > this.getMaxHealth() * cfg.repulseHpLossThreshold) {
                    this.recentDamageSamples.clear();
                    this.repulseCooldownTicks = cfg.repulseCooldown;
                    this.pendingGaleRepulse = true;
                }
            }
        }
        return hurtApplied;
    }

    private void triggerPhase2Transition(ServerLevel level) {
        CinderDragonConfig cfg = CinderDragonConfig.get();
        this.hasEnteredPhase2 = true;
        this.phase = 2;
        this.entityData.set(DATA_HAS_ENTERED_PHASE2, true);

        this.pendingParryCounter = false;
        this.parryAttackerUuid = null;
        this.pendingGaleRepulse = false;
        this.recentMeleeHitTicks.clear();
        this.recentDamageSamples.clear();
        this.pendingStarfallSpears.clear();
        this.reflectedProjectileIds.clear();
        setSleeping(false);
        setRunning(false);
        setActionSpeedMultiplier(1.0f);

        if (isFlying()) {
            Vec3 safe = findSafeLandingPosition(level, this.position(), this.position(), 8);
            this.setPos(safe.x, safe.y, safe.z);
            setFlying(false, false);
        }
        lockCurrentRotation();
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        this.scheduledActions.clear();

        float p2Max = computeTargetBossMaxHealth(true);
        setBossMaxHealth(p2Max);
        this.setHealth(Math.max(1.0f, this.getHealth()));

        this.transitionStartHp = this.getHealth();
        this.transitionTotalTicks = Math.max(100, cfg.phaseTransitionTicks);
        this.entityData.set(DATA_PHASE_TRANS_TICKS, this.transitionTotalTicks);
        setSkillState(SkillState.PHASE_CHANGE);
        setThroatEmissive(1.0f);

        level.playSound(null, this.blockPosition(), ModSounds.CINDER_PHASE_CHANGE, SoundSource.HOSTILE, 3.2f, 0.74f);
        if (cfg.enableFootstepShake) {
            ModNetworking.sendShakeNearby(level, this.position(), 72.0 * cfg.screenShakeRadiusMultiplier, 2.2f, 28);
        }
        announceToNearbyWithRadius(level,
                Component.literal("⚠ CINDER DRAGON BỪNG CHÁY VÔ FORM — GIÁP ĐÁ NỨT TOÁC LỘ LÕI DUNG NHAM! ⚠")
                        .withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                cfg.bossBarRadius);
    }

    private void tickPhase2Transition(ServerLevel level) {
        int rem = this.entityData.get(DATA_PHASE_TRANS_TICKS);
        if (rem <= 0) return;

        int elapsed = this.transitionTotalTicks - rem;
        float progress = Mth.clamp((float) elapsed / Math.max(1, this.transitionTotalTicks), 0.0f, 1.0f);

        float targetHp = Mth.lerp(progress, this.transitionStartHp, this.getMaxHealth());
        if (targetHp > this.getHealth()) {
            this.setHealth(targetHp);
        }
        setThroatEmissive(0.65f + 0.35f * Mth.sin(elapsed * 0.35f));

        if (elapsed == 60) {
            this.entityData.set(DATA_ENRAGED_VISUAL, true);
            this.bossEvent.setColor(BossEvent.BossBarColor.RED);
            this.setCustomName(Component.literal("🔥 Cinder Dragon — Hỏa Long Vô Form 🔥")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            this.bossEvent.setName(this.getDisplayName());
            level.playSound(null, this.blockPosition(), ModSounds.CINDER_ROAR, SoundSource.HOSTILE, 3.6f, 0.72f);
            if (CinderDragonConfig.get().enableFootstepShake) {
                ModNetworking.sendShakeNearby(level, this.position(), 88.0 * CinderDragonConfig.get().screenShakeRadiusMultiplier, 2.8f, 36);
            }
            ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_PHASE_BURST,
                    this.position().add(0, 0.08, 0), Vec3.ZERO, 20.0f * getScaleRatio(), true);
        } else if (elapsed % 14 == 0) {
            ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_PHASE_BURST,
                    this.position().add(0, 0.08, 0), Vec3.ZERO, 9.0f * getScaleRatio(), elapsed >= 60);
        }

        if (isDebugLoggingEnabled() && elapsed % 15 == 0) {
            logGeoRotationDebug("CINDER_P2", rem, true);
        }

        rem--;
        this.entityData.set(DATA_PHASE_TRANS_TICKS, rem);

        if (rem == 0) {
            this.entityData.set(DATA_ENRAGED_VISUAL, true);
            this.setHealth(this.getMaxHealth());
            setBossDefense(computeTargetBossDefense(true));
            applyPhase2AttributeModifiers(true);
            setSkillState(SkillState.IDLE);
            setThroatEmissive(0.35f);
            this.remainingSpecialSkills.clear();
            this.usedSpecialInCycle.clear();
            this.lastSpecialSkill = SkillState.IDLE;
            this.remainingMeleeSkills.clear();
            this.usedMeleeInCycle.clear();
            this.lastMeleeSkill = SkillState.IDLE;
            this.pendingChosenSpecial = SkillState.IDLE;
            this.pendingChosenMelee = SkillState.IDLE;
            this.specialSkillRestTicks = 80; // 4.0s sau khi gầm biến hình -> tung chiêu lửa Phase 2 đầu tiên, sau đó cách nhau 8.0s!
            this.meleeAttackRestTicks = 30;
            for (SkillState s : SkillState.values()) {
                this.skillCooldowns.put(s, 0);
            }
            snapSyncPrevAngles();
        }
    }

    private void applyPhase2AttributeModifiers(boolean phase2) {
        if (phase2) {
            double speedBonus = Math.max(0.0, CinderDragonConfig.get().phase2SpeedMultiplier - 1.0);
            applyPermanentMultiplier(Attributes.MOVEMENT_SPEED, PHASE2_SPEED_MOD_ID, speedBonus);
        } else {
            removeAttributeModifierIfPresent(Attributes.MOVEMENT_SPEED, PHASE2_SPEED_MOD_ID);
        }
    }

    private double computeAttackDotProduct(DamageSource source) {
        Vec3 srcPos = source.getSourcePosition();
        if (srcPos == null && source.getEntity() != null) {
            srcPos = source.getEntity().position();
        }
        if (srcPos == null) return 1.0;
        Vec3 toSrc = srcPos.subtract(this.position());
        double h = Math.hypot(toSrc.x, toSrc.z);
        if (h < 1e-4) return 1.0;
        Vec3 fwd = getBodyForwardHorizontal();
        return (toSrc.x * fwd.x + toSrc.z * fwd.z) / h;
    }

    @Override
    public void die(DamageSource source) {
        clearHitboxParts();
        this.pendingStarfallSpears.clear();
        this.activeFirePatches.clear();
        clearTemporaryFireBlocks();
        this.reflectedProjectileIds.clear();
        setFlying(false, false);
        setSleeping(false);
        setRunning(false);
        setSkillState(SkillState.IDLE);
        super.die(source);
    }

    @Override
    public void kill() {
        clearHitboxParts();
        this.pendingStarfallSpears.clear();
        this.activeFirePatches.clear();
        clearTemporaryFireBlocks();
        super.kill();
    }

    @Override
    protected void tickDeath() {
        if (!this.customDeathStarted) {
            this.customDeathStarted = true;
            setFlying(false, false);
            setSleeping(false);
            setSkillState(SkillState.IDLE);
            clearHitboxParts();
            if (this.level() instanceof ServerLevel sl) {
                sl.playSound(null, this.blockPosition(), ModSounds.CINDER_DEATH, SoundSource.HOSTILE, 3.0f, 0.75f);
                ModNetworking.sendCinderDragonVfxNearby(sl, CinderDragonVfxPayload.KIND_DEATH_BURST,
                        this.position().add(0, 2.0, 0), Vec3.ZERO, 12.0f, isEnragedVisual());
            }
        }
        this.deathTime++;
        if (this.deathTime >= CUSTOM_DEATH_DURATION && !this.level().isClientSide && !this.isRemoved()) {
            this.level().broadcastEntityEvent(this, (byte) 60);
            this.remove(RemovalReason.KILLED);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        clearHitboxParts();
        this.pendingStarfallSpears.clear();
        this.activeFirePatches.clear();
        clearTemporaryFireBlocks();
        super.remove(reason);
    }

    @Override protected SoundEvent getAmbientSound() { return ModSounds.CINDER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.CINDER_HURT; }
    @Override protected SoundEvent getDeathSound() { return ModSounds.CINDER_DEATH; }
    @Override protected float getSoundVolume() { return 2.4f; }
    @Override public float getVoicePitch() { return 0.76f + (this.random.nextFloat() - this.random.nextFloat()) * 0.05f; }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        if (this.isFlying() || this.isSleeping()) return;
        long now = this.level().getGameTime();
        long minInterval = isRunning() ? 8L : 15L;
        if (now - this.lastFootstepTick < minInterval) return;
        this.lastFootstepTick = now;
        float pitch = (isRunning() ? 0.80f : 0.72f) + this.random.nextFloat() * 0.08f;
        this.playSound(ModSounds.CINDER_SLAM, isRunning() ? 1.4f : 1.2f, pitch);
        if (this.level() instanceof ServerLevel sl && CinderDragonConfig.get().enableFootstepShake) {
            ModNetworking.sendShakeNearby(sl, this.position(),
                    28.0 * CinderDragonConfig.get().screenShakeRadiusMultiplier * getScaleRatio(),
                    isRunning() ? 0.45f : 0.34f, 6);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        saveSharedGeoBossData(tag);
        tag.putBoolean("CinderFlying", isFlying());
        tag.putInt("CinderUltCd", this.skillCooldowns.getOrDefault(SkillState.ASHEN_SUPERNOVA, 0));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        loadSharedGeoBossData(tag, null, null, null, null, null, null);
        boolean p2 = this.hasEnteredPhase2();
        float expectedMax = computeTargetBossMaxHealth(p2);
        if (getBossMaxHealth() <= 0.0f) {
            setBossMaxHealth(expectedMax);
        }
        setBossDefense(computeTargetBossDefense(p2));
        applyPhase2AttributeModifiers(p2);
        syncStepHeight();
        if (p2 && !isTransitioningPhase()) {
            this.bossEvent.setColor(BossEvent.BossBarColor.RED);
            this.setCustomName(Component.literal("🔥 Cinder Dragon — Hỏa Long Vô Form 🔥")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            this.bossEvent.setName(this.getDisplayName());
        }
        this.skillCooldowns.put(SkillState.ASHEN_SUPERNOVA, Math.max(0, tag.getInt("CinderUltCd")));
        setFlying(false, false);
        setSleeping(false);
        setRunning(false);
        setActionSpeedMultiplier(1.0f);
        if (!this.isTransitioningPhase() && this.isAlive()) {
            setSkillState(SkillState.IDLE);
        }
        snapSyncPrevAngles();
    }

    // =========================================================================
    // GECKOLIB 4.8.3 CONTROLLERS (25 ANIMATIONS ĐỒNG BỘ 0-TICK)
    // =========================================================================
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "locomotion", 4, state -> {
            if (this.isDeadOrDying()) {
                return state.setAndContinue(ANIM_DEATH);
            }
            if (this.isSpawningIn()) {
                return state.setAndContinue(ANIM_EMERGE);
            }
            if (this.isFlying()) {
                return state.setAndContinue(this.isHovering() ? ANIM_HOVER : ANIM_FLY);
            }
            if (this.isSleeping()) {
                return state.setAndContinue(ANIM_SLEEP);
            }
            boolean moving = state.isMoving() || this.getDeltaMovement().horizontalDistanceSqr() > 0.0025;
            if (moving) {
                return state.setAndContinue(this.isRunning() ? ANIM_RUN : ANIM_WALK);
            }
            return state.setAndContinue(ANIM_COMBAT_IDLE);
        }));

        AnimationController<CinderDragonBossEntity> actionCtrl = new AnimationController<>(this, "action", 3, state -> {
            if (this.isDeadOrDying() || this.isSpawningIn()) {
                return PlayState.STOP;
            }
            SkillState sk = this.getSkillState();
            if (sk == SkillState.IDLE || sk.rawAnimation == null) {
                return PlayState.STOP;
            }
            return state.setAndContinue(sk.rawAnimation);
        });
        actionCtrl.setAnimationSpeedHandler(animatable ->
                (double) DragonAttackTiming.getAnimSpeed(
                        animatable.getSkillState(),
                        animatable.hasEnteredPhase2(),
                        animatable.getActionSpeedMultiplier()));
        controllers.add(actionCtrl);
    }

    private static final class DragonGroundMoveControl extends MoveControl {
        private final CinderDragonBossEntity dragon;

        DragonGroundMoveControl(CinderDragonBossEntity dragon) {
            super(dragon);
            this.dragon = dragon;
        }

        @Override
        public void tick() {
            if (dragon.isRotationLocked() || dragon.isTransitioningPhase() || dragon.isFlying() || dragon.isSleeping()) {
                this.operation = Operation.WAIT;
                return;
            }
            super.tick();
            dragon.normalizeAnglesAndSyncPrev();
        }
    }
}
