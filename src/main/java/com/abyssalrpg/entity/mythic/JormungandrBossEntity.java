package com.abyssalrpg.entity.mythic;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.combat.KatanaCombatHandler;
import com.abyssalrpg.config.JormungandrConfig;
import com.abyssalrpg.entity.mythic.jormungandr.JormungandrHitboxPartEntity;
import com.abyssalrpg.entity.mythic.jormungandr.JormungandrHitboxPartEntity.PartZone;
import com.abyssalrpg.entity.mythic.jormungandr.JormungandrSkillGoals;
import com.abyssalrpg.entity.mythic.jormungandr.SerpentPath;
import com.abyssalrpg.entity.vfx.ShockwaveRingEntity;
import com.abyssalrpg.network.JormungandrPathSyncPayload;
import com.abyssalrpg.network.JormungandrVfxPayload;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.registry.ModSounds;
import com.abyssalrpg.util.SmoothAnimMath;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.tags.BlockTags;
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
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * BOSS JÖRMUNGANDR v4 — Rắn Hổ Mang Thần Thoại Khổng Lồ (GeckoLib 4.8.3, Rig 2 nhánh từ `pivot_center`).
 *
 * Kiến trúc hoàn chỉnh theo thiết kế:
 * - Model 2 nhánh xương ngược chiều từ `pivot_center`:
 *     + Nhánh trên (5 đốt): `pivot_center -> chest -> neck_1 -> neck_2 -> head` (kèm `jaw`, `tongue`, `hood_left`, `hood_right`, `horn_l/r`).
 *     + Nhánh dưới (8 đốt + đuôi): `pivot_center -> body_1..8 -> tail_tip`.
 * - Locomotion & Rest: `serpent_combat_idle`, `serpent_sleep` (mắt giảm sáng 20%), `serpent_slither_walk`, `serpent_sprint_charge`, `serpent_burrow`.
 * - 5-Hit Melee Combo (giãn nhịp 3.0s / 60t, túi xoay vòng không lặp, aim chuẩn vào người chơi + lan mục tiêu).
 * - 8 Kỹ Năng Đặc Biệt Anime (vòng phép 2D Fairy Tail, luồng lửa độc UV-Scrolling 35b, giãn nhịp 8.0s / 160t, xoay vòng không lặp).
 * - 3 Thế Đỡ Đòn & Phản Công: Khiên Bạnh Cổ Hổ Mang (giảm 80%, phản 35% x 3 gai độc),
 *   Lắc Đầu Gạt Kiếm (35% Parry -> nối Hit 1 tốc +50%), Lột Xác Thuấn Di (mất > 15% HP / 2.0s -> vỏ xác + thuấn di 10b sau lưng quật Hit 3!).
 */
public class JormungandrBossEntity extends AbstractGeoMythicBoss {
    // --- Hằng số tên xương Rig 2 nhánh v5 (4 đốt cổ, 3 tầng mang giọt nước, 14 đốt thân + đuôi ~1.85x) ---
    public static final String PIVOT_CENTER_BONE = "pivot_center";
    public static final String CHEST_BONE = "chest";
    public static final String NECK_1_BONE = "neck_1";
    public static final String NECK_2_BONE = "neck_2";
    public static final String NECK_3_BONE = "neck_3";
    public static final String NECK_4_BONE = "neck_4";
    public static final String HEAD_BONE = "head";
    public static final String JAW_BONE = "jaw";
    public static final String TONGUE_BONE = "tongue";
    public static final String HORN_L_BONE = "horn_l";
    public static final String HORN_R_BONE = "horn_r";
    public static final String HOOD_LEFT_1_BONE = "hood_left_1";
    public static final String HOOD_RIGHT_1_BONE = "hood_right_1";
    public static final String HOOD_LEFT_2_BONE = "hood_left_2";
    public static final String HOOD_RIGHT_2_BONE = "hood_right_2";
    public static final String HOOD_LEFT_3_BONE = "hood_left_3";
    public static final String HOOD_RIGHT_3_BONE = "hood_right_3";
    public static final String BODY_PREFIX = "body_"; // body_1 .. body_14
    public static final String TAIL_TIP_BONE = "tail_tip";
    public static final String LOC_MOUTH_VENOM = "mouth_venom";
    public static final String LOC_TAIL_TIP_FX = "tail_tip_fx";

    public static final float CORE_HEAD_WIDTH = 3.2f;
    public static final float CORE_HEAD_HEIGHT = 4.6f;
    public static final float CORE_EYE_HEIGHT = 3.8f;

    // --- Bảng màu VFX Jörmungandr ---
    public static final int COLOR_SERPENT_VIOLET = 0x8A2CE2;
    public static final int COLOR_HOOD_LAVENDER = 0xC688FF;
    public static final int COLOR_VENOM_GREEN = 0x7CE64F;
    public static final int COLOR_CRIMSON_EYE = 0xE81838;
    public static final int COLOR_ENRAGED_WHITE_VIOLET = 0xEEB8FF;

    private static final ResourceLocation PHASE2_DAMAGE_MOD_ID = AbyssalRpgMod.id("jormungandr_phase2_damage");
    private static final ResourceLocation PHASE2_SPEED_MOD_ID = AbyssalRpgMod.id("jormungandr_phase2_speed");

    // --- 24 Animation GeckoLib 4.8.3 đồng bộ 100% tên trong `jormungandr.animation.json` ---
    private static final RawAnimation ANIM_COMBAT_IDLE = RawAnimation.begin().thenLoop("serpent_combat_idle");
    private static final RawAnimation ANIM_SLEEP = RawAnimation.begin().thenLoop("serpent_sleep");
    private static final RawAnimation ANIM_SLITHER_WALK = RawAnimation.begin().thenLoop("serpent_slither_walk");
    private static final RawAnimation ANIM_SPRINT_CHARGE = RawAnimation.begin().thenLoop("serpent_sprint_charge");
    private static final RawAnimation ANIM_DEATH = RawAnimation.begin().thenPlayAndHold("serpent_death");

    private static final RawAnimation ANIM_BURROW = RawAnimation.begin().thenPlay("serpent_burrow");
    private static final RawAnimation ANIM_EMERGE = RawAnimation.begin().thenPlay("serpent_emerge");
    private static final RawAnimation ANIM_VIPER_STRIKE = RawAnimation.begin().thenPlay("serpent_viper_strike");
    private static final RawAnimation ANIM_HOOD_SWEEP = RawAnimation.begin().thenPlay("serpent_hood_sweep");
    private static final RawAnimation ANIM_TAIL_WHIP = RawAnimation.begin().thenPlay("serpent_tail_whip");
    private static final RawAnimation ANIM_TAIL_SPEAR_SLAM = RawAnimation.begin().thenPlay("serpent_tail_spear_slam");
    private static final RawAnimation ANIM_CONSTRICTOR_SPIN = RawAnimation.begin().thenPlay("serpent_constrictor_spin");

    private static final RawAnimation ANIM_VENOM_ROAR = RawAnimation.begin().thenPlay("serpent_venom_roar");
    private static final RawAnimation ANIM_FANG_BARRAGE = RawAnimation.begin().thenPlay("serpent_fang_barrage");
    private static final RawAnimation ANIM_SUBTERRANEAN_AMBUSH = RawAnimation.begin().thenPlay("serpent_subterranean_ambush");
    private static final RawAnimation ANIM_COILING_DEATH_DOMAIN = RawAnimation.begin().thenPlay("serpent_coiling_death_domain");
    private static final RawAnimation ANIM_HOOD_GALE_SLASH = RawAnimation.begin().thenPlay("serpent_hood_gale_slash");
    private static final RawAnimation ANIM_PHANTOM_MIRAGE = RawAnimation.begin().thenPlay("serpent_phantom_mirage");
    private static final RawAnimation ANIM_GORGON_GLARE = RawAnimation.begin().thenPlay("serpent_gorgon_glare");
    private static final RawAnimation ANIM_WORLD_EATER = RawAnimation.begin().thenPlay("serpent_world_eater");

    private static final RawAnimation ANIM_HOOD_AEGIS = RawAnimation.begin().thenPlay("serpent_hood_aegis");
    private static final RawAnimation ANIM_FANG_DEFLECT = RawAnimation.begin().thenPlay("serpent_fang_deflect");
    private static final RawAnimation ANIM_SHED_SKIN_SLIP = RawAnimation.begin().thenPlay("serpent_shed_skin_slip");
    private static final RawAnimation ANIM_PHASE_CHANGE = RawAnimation.begin().thenPlay("serpent_phase_change");

    public enum SkillState {
        IDLE(0),
        // III. 5-Hit Melee Combo
        VIPER_STRIKE(1),
        HOOD_SWEEP(2),
        TAIL_WHIP(3),
        TAIL_SPEAR_SLAM(4),
        CONSTRICTOR_SPIN(5),
        // IV. 8 Anime & Mythic Serpent Skills
        VENOM_ROAR(6),
        FANG_BARRAGE(7),
        SUBTERRANEAN_AMBUSH(8),
        COILING_DEATH_DOMAIN(9),
        HOOD_GALE_SLASH(10),
        PHANTOM_MIRAGE(11),
        GORGON_GLARE(12),
        WORLD_EATER(13),
        // V. 3 Guard & Counter Mechanics
        HOOD_AEGIS(14),
        FANG_DEFLECT(15),
        SHED_SKIN_SLIP(16),
        // System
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
            SkillState.VIPER_STRIKE,
            SkillState.HOOD_SWEEP,
            SkillState.TAIL_WHIP,
            SkillState.TAIL_SPEAR_SLAM,
            SkillState.CONSTRICTOR_SPIN
    };

    public static final SkillState[] ALL_MAGIC_SKILLS = {
            SkillState.VENOM_ROAR,
            SkillState.FANG_BARRAGE,
            SkillState.SUBTERRANEAN_AMBUSH,
            SkillState.COILING_DEATH_DOMAIN,
            SkillState.HOOD_GALE_SLASH,
            SkillState.PHANTOM_MIRAGE,
            SkillState.GORGON_GLARE,
            SkillState.WORLD_EATER
    };

    private static final EntityDataAccessor<Integer> DATA_SKILL_STATE = SynchedEntityData.defineId(JormungandrBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTIVE_SEGMENTS = SynchedEntityData.defineId(JormungandrBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_BURROWED = SynchedEntityData.defineId(JormungandrBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SLEEPING = SynchedEntityData.defineId(JormungandrBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SPRINTING = SynchedEntityData.defineId(JormungandrBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_HEAD_ANIM_LOCKED = SynchedEntityData.defineId(JormungandrBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_ACTION_SPEED = SynchedEntityData.defineId(JormungandrBossEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<String> DATA_ACTION_ANIM_KEY = SynchedEntityData.defineId(JormungandrBossEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_ACTION_NONCE = SynchedEntityData.defineId(JormungandrBossEntity.class, EntityDataSerializers.INT);

    // --- Tọa độ proxy hitbox trong không gian model v6 S-Curve (6 đốt nâng cong mượt + 12 đốt thân dưới + đuôi!) ---
    private record ProxyBoneSpec(PartZone zone, float mx, float my, float mz, float diameterBlocks) {}
    private static final ProxyBoneSpec[] PROXY_SPECS = {
            new ProxyBoneSpec(PartZone.HEAD,  0.0f, 115.0f, -54.0f, 3.2f),  // 0: Cụm Đầu ngang (+90°, điểm yếu x1.5!)
            new ProxyBoneSpec(PartZone.BODY,  0.0f,  96.0f, -42.5f, 2.4f),  // 1: neck_3..4 + mang trên/giữa
            new ProxyBoneSpec(PartZone.BODY,  0.0f,  56.0f, -37.0f, 2.4f),  // 2: neck_1..2 + mang dưới
            new ProxyBoneSpec(PartZone.BODY,  0.0f,  26.0f, -14.0f, 2.5f),  // 3: body_1..2 (cung nâng S-Curve)
            new ProxyBoneSpec(PartZone.BODY,  0.0f,  13.8f,  24.0f, 2.6f),  // 4: pivot_center (điểm tiếp đất)
            new ProxyBoneSpec(PartZone.BODY,  0.0f,  13.1f,  63.0f, 2.5f),  // 5: body_3..4
            new ProxyBoneSpec(PartZone.BODY,  0.0f,  11.8f, 116.0f, 2.3f),  // 6: body_5..6
            new ProxyBoneSpec(PartZone.BODY,  0.0f,  10.4f, 169.0f, 2.1f),  // 7: body_7..8
            new ProxyBoneSpec(PartZone.TAIL,  0.0f,   8.8f, 221.0f, 1.9f),  // 8: body_9..10 (đuôi x0.75)
            new ProxyBoneSpec(PartZone.TAIL,  0.0f,   7.0f, 272.0f, 1.7f),  // 9: body_11..12
            new ProxyBoneSpec(PartZone.TAIL,  0.0f,   5.2f, 322.0f, 1.5f),  // 10: body_13..14
            new ProxyBoneSpec(PartZone.TAIL,  0.0f,   4.0f, 384.0f, 1.3f),  // 11: tail_tip
    };

    private static volatile boolean debugLoggingEnabled = false;

    // Giữ tương thích với các command/helper cũ
    private final SerpentPath serpentPath = new SerpentPath();
    private final List<JormungandrHitboxPartEntity> proxyParts = new ArrayList<>();
    private final EnumMap<SkillState, Integer> skillCooldowns = new EnumMap<>(SkillState.class);
    private final List<VenomPuddle> venomPuddles = new ArrayList<>();
    private final List<ActiveGaleBlade> activeGaleBlades = new ArrayList<>();
    private final Map<BlockPos, Long> tempFireBlocks = new HashMap<>();
    private final Map<UUID, Long> contactHitCooldowns = new HashMap<>();

    // --- Khoảng cách nhịp chiến đấu chuẩn Fel (Vật lý 3.0s / 60t, Skill Phép 8.0s / 160t) & Túi xoay vòng không lặp ---
    public static final int MELEE_ATTACK_INTERVAL_TICKS = 60;
    public static final int MAGIC_SKILL_INTERVAL_TICKS = 160;
    private final List<SkillState> remainingMeleeBag = new ArrayList<>();
    private final Set<SkillState> usedMeleeInCycle = EnumSet.noneOf(SkillState.class);
    private SkillState lastMeleeSkill = SkillState.IDLE;

    private final List<SkillState> remainingMagicBag = new ArrayList<>();
    private final Set<SkillState> usedMagicInCycle = EnumSet.noneOf(SkillState.class);
    private SkillState lastMagicSkill = SkillState.IDLE;

    private int globalSkillRestTicks = 18;
    private int meleeIntervalTicks = 25;
    private int magicIntervalTicks = 90;
    private boolean phase2StatsApplied = false;
    private int outOfCombatTicks = 0;
    private int calmSleepTicks = 0;

    // --- Theo dõi 3 Thế Đỡ Đòn & Phản Công ---
    private int consecutiveHeadHits = 0;
    private long lastHeadHitTick = -100L;
    private int fangDeflectCooldownTicks = 0;
    private int shedSkinCooldownTicks = 0;
    private int hoodAegisCooldownTicks = 0;
    private int hoodAegisReflectCooldown = 0;
    private boolean pendingFangDeflect = false;
    private boolean pendingShedSkinSlip = false;
    private boolean pendingHoodAegis = false;
    @Nullable private UUID counterAttackerId = null;

    // Cửa sổ trượt 40 ticks (2.0s) đo lượng máu mất để kích hoạt Lột Xác Thuấn Di (> 15% HP)
    private record RecentDamage(long tick, float amount) {}
    private final Deque<RecentDamage> recentDamageWindow = new ArrayDeque<>();

    // Chống double-hit qua proxy chồng nhau & tránh roll Parry 2 lần trên 1 đòn
    private long lastPartHitTick = -1L;
    @Nullable private UUID lastPartHitAttacker = null;
    private boolean suppressHurtParryCheck = false;

    // Chống kẹt địa hình
    private Vec3 lastProgressPos = Vec3.ZERO;
    private int stuckTicks = 0;
    private int stuckRecoveryCooldown = 0;

    // Cache vị trí bone thật trên Client (capture từ GeoBone worldPosition trong renderer!)
    private volatile Vec3 clientMouthWorldPos = null;
    private volatile Vec3 clientTailTipWorldPos = null;
    private int lastClientActionNonce = -1;
    private boolean clientActionWasActive = false;
    private int activeSkillWatchdogTicks = 0;

    private static final class VenomPuddle {
        final Vec3 pos;
        final float radius;
        final float tickDamage;
        int ticksLeft;

        VenomPuddle(Vec3 pos, float radius, float tickDamage, int ticksLeft) {
            this.pos = pos;
            this.radius = radius;
            this.tickDamage = tickDamage;
            this.ticksLeft = ticksLeft;
        }
    }

    private static final class ActiveGaleBlade {
        Vec3 pos;
        final Vec3 dir;
        final double maxDist;
        final float damage;
        double traveled = 0.0;
        final Set<UUID> hit = new HashSet<>();

        ActiveGaleBlade(Vec3 start, Vec3 dir, double maxDist, float damage) {
            this.pos = start;
            this.dir = dir;
            this.maxDist = maxDist;
            this.damage = damage;
        }
    }

    @SuppressWarnings("this-escape")
    public JormungandrBossEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level, BossEvent.BossBarColor.PURPLE);
        this.moveControl = new SerpentSteeringMoveControl(this);
        this.xpReward = 1800;
        applyConfiguredPhase1BaseStats();
        this.refreshDimensions();
    }

    public static AttributeSupplier.Builder createBossAttributes() {
        JormungandrConfig cfg = JormungandrConfig.get();
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, VANILLA_SAFE_MAX_HEALTH_ATTR)
                .add(Attributes.ATTACK_DAMAGE, cfg.viperStrikeDamage)
                .add(Attributes.ARMOR, 0.0)
                .add(Attributes.ARMOR_TOUGHNESS, 0.0)
                .add(Attributes.MOVEMENT_SPEED, cfg.baseMoveSpeed)
                .add(Attributes.FOLLOW_RANGE, cfg.detectionRadius)
                .add(Attributes.KNOCKBACK_RESISTANCE, cfg.knockbackResistance)
                .add(Attributes.STEP_HEIGHT, 3.0)
                .add(Attributes.SCALE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SKILL_STATE, SkillState.IDLE.id);
        builder.define(DATA_ACTIVE_SEGMENTS, JormungandrConfig.get().segmentCountPhase1);
        builder.define(DATA_BURROWED, false);
        builder.define(DATA_SLEEPING, false);
        builder.define(DATA_SPRINTING, false);
        builder.define(DATA_HEAD_ANIM_LOCKED, false);
        builder.define(DATA_ACTION_SPEED, 1.0f);
        builder.define(DATA_ACTION_ANIM_KEY, "");
        builder.define(DATA_ACTION_NONCE, 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new BossLockGoal(this));
        this.goalSelector.addGoal(0, new FloatGoal(this));
        JormungandrSkillGoals.registerAll(this, this.goalSelector);
        this.goalSelector.addGoal(6, new SafeLookAtPlayerGoal(this, 56.0f));
        this.goalSelector.addGoal(7, new SafeRandomLookGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    private void applyConfiguredPhase1BaseStats() {
        JormungandrConfig cfg = JormungandrConfig.get();
        setAttr(Attributes.MAX_HEALTH, VANILLA_SAFE_MAX_HEALTH_ATTR);
        setAttr(Attributes.ATTACK_DAMAGE, cfg.viperStrikeDamage);
        setAttr(Attributes.ARMOR, 0.0);
        setAttr(Attributes.ARMOR_TOUGHNESS, 0.0);
        setAttr(Attributes.MOVEMENT_SPEED, cfg.baseMoveSpeed);
        setAttr(Attributes.FOLLOW_RANGE, cfg.detectionRadius);
        setAttr(Attributes.KNOCKBACK_RESISTANCE, cfg.knockbackResistance);
        setAttr(Attributes.STEP_HEIGHT, 3.0);
        setAttr(Attributes.SCALE, 1.0);

        if (!this.hasEnteredPhase2) {
            setActiveSegmentCount(cfg.segmentCountPhase1);
            setBossDefense(cfg.defense);
            initializeBossHealth((float) cfg.maxHealth);
        }
    }

    @Override
    public void configureForFloor(int floor, BlockPos arenaCenter, boolean dungeonBoss) {
        this.configured = true;
        this.floor = Math.max(1, Math.min(18, floor));
        this.arenaCenter = arenaCenter;
        this.dungeonBoss = dungeonBoss;

        applyConfiguredPhase1BaseStats();
        this.xpReward = 1800;
        Component title = getStandaloneBossTitle();
        this.setCustomName(title);
        this.setCustomNameVisible(true);
        this.bossEvent.setName(title);
        this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
        this.triggerSummonEntrance();
    }

    @Override
    protected Component getStandaloneBossTitle() {
        return Component.translatable("entity.abyssalrpg.jormungandr")
                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD);
    }

    @Override public float getBossToughness() { return JormungandrConfig.get().bossToughness; }
    @Override public float getMaxDamageReduction() { return JormungandrConfig.get().maxDamageReduction; }
    @Override public float getMinDamagePerHit() { return JormungandrConfig.get().minDamagePerHit; }

    @Override
    public EntityDimensions getDefaultDimensions(Pose pose) {
        float sc = getTotalRenderScale();
        return EntityDimensions.scalable(CORE_HEAD_WIDTH * (sc * 0.65f), CORE_HEAD_HEIGHT * (sc * 0.72f))
                .withEyeHeight(CORE_EYE_HEIGHT * (sc * 0.72f));
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        float r = 42.0f * getTotalRenderScale();
        return new AABB(this.getX() - r, this.getY() - 8.0, this.getZ() - r,
                this.getX() + r, this.getY() + 26.0 * getTotalRenderScale(), this.getZ() + r);
    }

    // --- Accessors & Rig Coordinate Helpers ---
    public float getTotalRenderScale() {
        float base = JormungandrConfig.get().getEffectiveVisualScale();
        return (this.phase >= 2 || this.hasEnteredPhase2) ? base * JormungandrConfig.get().lengthFactorPhase2 : base;
    }

    /** Chuyển tọa độ điểm model Bedrock (1/16 block, -Z hướng trước, +X trái) sang tọa độ thế giới theo yaw thân! */
    public Vec3 serpentModelPointToWorld(float mx, float my, float mz) {
        float sc = getTotalRenderScale();
        double pxToBlk = sc / 16.0;
        double rad = this.yBodyRot * Mth.DEG_TO_RAD;
        double fwdX = -Math.sin(rad);
        double fwdZ = Math.cos(rad);
        double leftX = -Math.cos(rad);
        double leftZ = -Math.sin(rad);
        double wx = this.getX() + (leftX * mx + fwdX * (-mz)) * pxToBlk;
        double wy = this.getY() + my * pxToBlk;
        double wz = this.getZ() + (leftZ * mx + fwdZ * (-mz)) * pxToBlk;
        return new Vec3(wx, wy, wz);
    }

    public Vec3 getBodyForwardHorizontal() {
        double rad = this.yBodyRot * Mth.DEG_TO_RAD;
        return new Vec3(-Math.sin(rad), 0.0, Math.cos(rad)).normalize();
    }

    private double clientMouthX, clientMouthY, clientMouthZ;
    private boolean clientMouthValid = false, clientMouthDirty = false;
    private double clientTailX, clientTailY, clientTailZ;
    private boolean clientTailValid = false, clientTailDirty = false;
    private float clientTrackedYawDeg = 0.0f;
    private float clientTrackedLookDownDeg = 0.0f;
    private float clientRattleBlend = 0.0f;
    private long clientLastLocatorFxTick = -1L;

    /** Vị trí miệng thực tế (`mouth_venom` ở đầu cổ S-Curve v6) để bắn Hắc Độc Long Hống, Ánh Nhìn Gorgon & 7 Mũi Nanh! */
    public Vec3 getMouthWorldPos() {
        if (this.level().isClientSide && this.clientMouthValid) {
            if (this.clientMouthDirty || this.clientMouthWorldPos == null) {
                this.clientMouthWorldPos = new Vec3(this.clientMouthX, this.clientMouthY, this.clientMouthZ);
                this.clientMouthDirty = false;
            }
            return this.clientMouthWorldPos;
        }
        return serpentModelPointToWorld(0.0f, 109.5f, -68.4f);
    }

    /** Vị trí chóp đuôi thực tế trong thế giới (cuối `body_14 -> tail_tip`). */
    public Vec3 getTailTipWorldPos() {
        if (this.level().isClientSide && this.clientTailValid) {
            if (this.clientTailDirty || this.clientTailTipWorldPos == null) {
                this.clientTailTipWorldPos = new Vec3(this.clientTailX, this.clientTailY, this.clientTailZ);
                this.clientTailDirty = false;
            }
            return this.clientTailTipWorldPos;
        }
        return serpentModelPointToWorld(0.0f, 4.0f, 421.0f);
    }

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

    public void stepClientHeadAndRattle(float targetYawDeg, float targetLookDownDeg,
                                        boolean headLocked, boolean rattleActive, float dtSec) {
        stepClientHeadTrackWeight(headLocked, dtSec);
        float goalYaw = headLocked ? 0.0f : targetYawDeg;
        float goalLook = headLocked ? 0.0f : targetLookDownDeg;
        this.clientTrackedYawDeg = SmoothAnimMath.expDampAngle(this.clientTrackedYawDeg, goalYaw, 10.0f, dtSec);
        this.clientTrackedLookDownDeg = SmoothAnimMath.expDamp(this.clientTrackedLookDownDeg, goalLook, 10.0f, dtSec);
        this.clientRattleBlend = SmoothAnimMath.expDamp(this.clientRattleBlend, rattleActive ? 1.0f : 0.0f, 9.0f, dtSec);
    }

    public float getClientTrackedYawDeg() { return this.clientTrackedYawDeg; }
    public float getClientTrackedLookDownDeg() { return this.clientTrackedLookDownDeg; }
    public float getClientRattleBlend() { return this.clientRattleBlend; }

    public boolean consumeClientLocatorFxTick(long gameTick) {
        if (this.clientLastLocatorFxTick == gameTick) return false;
        this.clientLastLocatorFxTick = gameTick;
        return true;
    }

    public SerpentPath getSerpentPath() { return this.serpentPath; }
    public SkillState getSkillState() { return SkillState.byId(this.entityData.get(DATA_SKILL_STATE)); }
    public void setSkillState(SkillState st) { this.entityData.set(DATA_SKILL_STATE, st.id); }
    public int getActiveSegmentCount() { return this.entityData.get(DATA_ACTIVE_SEGMENTS); }
    public void setActiveSegmentCount(int count) { this.entityData.set(DATA_ACTIVE_SEGMENTS, Mth.clamp(count, 8, 54)); }
    public boolean isBurrowed() { return this.entityData.get(DATA_BURROWED); }
    public void setBurrowed(boolean burrowed) { this.entityData.set(DATA_BURROWED, burrowed); }
    public boolean isSerpentSleeping() { return this.entityData.get(DATA_SLEEPING); }
    public void setSerpentSleeping(boolean sleeping) { this.entityData.set(DATA_SLEEPING, sleeping); }
    public boolean isSprintingCharge() { return this.entityData.get(DATA_SPRINTING); }
    public void setSprintingCharge(boolean sprinting) { this.entityData.set(DATA_SPRINTING, sprinting); }
    public float getActionSpeedMultiplier() { return this.entityData.get(DATA_ACTION_SPEED); }
    public void setActionSpeedMultiplier(float spd) { this.entityData.set(DATA_ACTION_SPEED, Mth.clamp(spd, 0.5f, 2.5f)); }
    public String getActionAnimKey() { return this.entityData.get(DATA_ACTION_ANIM_KEY); }
    public int getActionNonce() { return this.entityData.get(DATA_ACTION_NONCE); }
    public void setWantRearUp(boolean rear) { /* Giữ chữ ký tương thích */ }
    public void setHeadAnimationLocked(boolean locked) { this.entityData.set(DATA_HEAD_ANIM_LOCKED, locked); }

    public boolean isHeadLockedByAnimation() {
        if (this.isRotationLocked() || !this.isAlive() || isBurrowed() || isSerpentSleeping()) return true;
        if (this.entityData.get(DATA_HEAD_ANIM_LOCKED)) return true;
        SkillState st = getSkillState();
        return st != SkillState.IDLE;
    }

    public float getPhaseThicknessFactor() {
        return (this.phase >= 2 || this.hasEnteredPhase2) ? JormungandrConfig.get().phase2ThicknessScale : 1.0f;
    }

    public boolean isGorgonGlareActive() {
        return getSkillState() == SkillState.GORGON_GLARE;
    }

    @Override
    protected void spawnAmbientAura(ServerLevel level) {
        // Sạch sẽ 0 khói bụi!
    }

    public static boolean isDebugLoggingEnabled() { return debugLoggingEnabled || JormungandrConfig.get().debugLogs; }
    public static void setDebugLoggingEnabled(boolean enabled) { debugLoggingEnabled = enabled; }
    public List<JormungandrHitboxPartEntity> getActiveProxyParts() { return this.proxyParts; }
    public int getGlobalSkillRestTicks() { return this.globalSkillRestTicks; }
    public void setGlobalSkillRestTicks(int ticks) { this.globalSkillRestTicks = Math.max(0, ticks); }
    public int getSkillCooldown(SkillState state) { return this.skillCooldowns.getOrDefault(state, 0); }
    public boolean isSkillReady(SkillState state) { return getSkillCooldown(state) <= 0; }

    public void setSkillCooldown(SkillState state, int baseTicks) {
        int ticks = (this.phase >= 2 || this.hasEnteredPhase2)
                ? Math.max(20, (int) Math.round(baseTicks / JormungandrConfig.get().phase2StatMultiplier))
                : Math.max(24, baseTicks);
        this.skillCooldowns.put(state, ticks);
    }

    public float scaledDamage(float phase1Damage) {
        return (this.phase >= 2 || this.hasEnteredPhase2)
                ? (float) (phase1Damage * JormungandrConfig.get().phase2StatMultiplier)
                : phase1Damage;
    }

    public static boolean isMeleeSkill(SkillState state) {
        return state == SkillState.VIPER_STRIKE
                || state == SkillState.HOOD_SWEEP
                || state == SkillState.TAIL_WHIP
                || state == SkillState.TAIL_SPEAR_SLAM
                || state == SkillState.CONSTRICTOR_SPIN;
    }

    public boolean isMeleeIntervalReady() { return this.meleeIntervalTicks <= 0; }
    public boolean isMagicIntervalReady() { return this.magicIntervalTicks <= 0; }

    // --- Túi xoay vòng không lặp cho 5 Đòn Vật Lý & 8 Kỹ Năng Phép ---
    private void shuffleList(List<SkillState> list) {
        for (int i = list.size() - 1; i > 0; i--) {
            int j = this.random.nextInt(i + 1);
            SkillState tmp = list.get(i);
            list.set(i, list.get(j));
            list.set(j, tmp);
        }
    }

    public SkillState pickNextMeleeFromCycle(List<SkillState> eligible, @Nullable SkillState preferred) {
        SkillState chosen = pickFromCycleBag(this.remainingMeleeBag, this.usedMeleeInCycle, ALL_MELEE_COMBO, eligible, this.lastMeleeSkill, preferred);
        if (chosen != SkillState.IDLE) {
            this.remainingMeleeBag.remove(chosen);
            this.usedMeleeInCycle.add(chosen);
            this.lastMeleeSkill = chosen;
        }
        return chosen;
    }

    public SkillState pickNextMagicFromCycle(List<SkillState> eligible, @Nullable SkillState preferred) {
        SkillState chosen = pickFromCycleBag(this.remainingMagicBag, this.usedMagicInCycle, ALL_MAGIC_SKILLS, eligible, this.lastMagicSkill, preferred);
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
        // Đã dùng hết vòng -> xáo ngẫu nhiên mở vòng mới!
        usedInCycle.clear();
        bag.clear();
        Collections.addAll(bag, fullPool);
        shuffleList(bag);
        if (preferred != null && eligibleNow.contains(preferred) && (preferred != lastUsed || eligibleNow.size() <= 1)) return preferred;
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

    // --- Accessor cho 3 thế đỡ đòn / phản công ---
    public boolean hasPendingFangDeflect() { return this.pendingFangDeflect; }
    public boolean hasPendingShedSkinSlip() { return this.pendingShedSkinSlip; }
    public boolean hasPendingHoodAegis() { return this.pendingHoodAegis; }
    public boolean isHoodAegisReady() { return this.hoodAegisCooldownTicks <= 0; }
    public void setHoodAegisCooldown(int ticks) { this.hoodAegisCooldownTicks = Math.max(this.hoodAegisCooldownTicks, Math.max(160, ticks)); }
    public boolean isReadyToAttackSoon() { return this.meleeIntervalTicks <= 12 || this.magicIntervalTicks <= 12; }

    @Nullable
    public UUID consumeCounterAttackerId() {
        UUID id = this.counterAttackerId;
        this.counterAttackerId = null;
        return id;
    }

    public void consumePendingFangDeflect() { this.pendingFangDeflect = false; }
    public void consumePendingShedSkinSlip() { this.pendingShedSkinSlip = false; }
    public void consumePendingHoodAegis() { this.pendingHoodAegis = false; }

    public void clearSyncedActionState() {
        setHeadAnimationLocked(false);
        setBurrowed(false);
        setSprintingCharge(false);
        setActionSpeedMultiplier(1.0f);
        this.entityData.set(DATA_ACTION_ANIM_KEY, "");
        setSkillState(SkillState.IDLE);
        this.activeSkillWatchdogTicks = 0;
    }

    public void finishSkill(int restTicks) {
        SkillState finished = getSkillState();
        clearSyncedActionState();
        if (isMeleeSkill(finished)) {
            this.meleeIntervalTicks = MELEE_ATTACK_INTERVAL_TICKS; // Đúng 3.0s giữa các đòn vật lý
        } else if (finished != SkillState.IDLE
                && finished != SkillState.HOOD_AEGIS
                && finished != SkillState.FANG_DEFLECT
                && finished != SkillState.SHED_SKIN_SLIP) {
            this.magicIntervalTicks = MAGIC_SKILL_INTERVAL_TICKS;  // Đúng 8.0s giữa các skill phép
            this.meleeIntervalTicks = Math.max(this.meleeIntervalTicks, 36);
        }
        this.globalSkillRestTicks = Math.max(8, Math.min(18, restTicks));
        snapSyncPrevAngles();
    }

    public void playActionAnim(String key) {
        String safeKey = (key == null) ? "" : key;
        this.entityData.set(DATA_ACTION_ANIM_KEY, safeKey);
        this.entityData.set(DATA_ACTION_NONCE, this.entityData.get(DATA_ACTION_NONCE) + 1);
        this.activeSkillWatchdogTicks = 0;
    }

    public void playScaledSound(ServerLevel level, SoundEvent sound, float vol, float pitch) {
        level.playSound(null, this.getX(), this.getY() + 3.0, this.getZ(), sound, SoundSource.HOSTILE, vol * 1.8f, pitch);
    }

    @Override
    public void announceToNearbyWithRadius(ServerLevel level, Component msg, double radius) {
        super.announceToNearbyWithRadius(level, msg, radius);
    }

    public void resetPathAfterSnap(Vec3 pos) {
        this.snapSyncPrevAngles();
    }

    public void applyClientPathSync(JormungandrPathSyncPayload payload) {
        // Giữ tương thích gói tin cũ (rig v4 dùng trực tiếp xương phân cấp GeckoLib)
    }

    public void spawnGaleBlade(Vec3 origin, Vec3 dir, double maxDist, float damage) {
        this.activeGaleBlades.add(new ActiveGaleBlade(origin, dir.normalize(), maxDist, damage));
    }

    public void addVenomPuddle(Vec3 pos, float radius, float tickDamage, int durationTicks) {
        int max = JormungandrConfig.get().maxVenomPuddles;
        while (this.venomPuddles.size() >= max) {
            this.venomPuddles.remove(0);
        }
        this.venomPuddles.add(new VenomPuddle(pos, radius, tickDamage, durationTicks));
    }

    public void igniteTemporaryVenomFire(ServerLevel level, BlockPos center, int durationTicks) {
        BlockState soulFire = Blocks.SOUL_FIRE.defaultBlockState();
        BlockState fire = Blocks.FIRE.defaultBlockState();
        long expire = level.getGameTime() + durationTicks;
        for (int attempt = 0; attempt < 3; attempt++) {
            int ox = attempt == 0 ? 0 : (this.random.nextInt(3) - 1);
            int oz = attempt == 0 ? 0 : (this.random.nextInt(3) - 1);
            int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center.getX() + ox, center.getZ() + oz);
            BlockPos fp = new BlockPos(center.getX() + ox, gy, center.getZ() + oz);
            if (!level.isInWorldBounds(fp) || !level.isInWorldBounds(fp.below())) continue;
            if (!level.isEmptyBlock(fp)) continue;
            if (!level.getBlockState(fp.below()).isFaceSturdy(level, fp.below(), Direction.UP)) continue;
            if (this.tempFireBlocks.size() >= 96) break;
            BlockState toPlace = soulFire.canSurvive(level, fp) ? soulFire : (fire.canSurvive(level, fp) ? fire : null);
            if (toPlace != null) {
                level.setBlock(fp, toPlace, Block.UPDATE_ALL);
                this.tempFireBlocks.put(fp.immutable(), expire);
            }
        }
    }

    // =========================================================================
    // HỆ THỐNG 12 PROXY HITBOX DỌC RIG 2 NHÁNH (HEAD x1.5 / BODY x1.0 / TAIL x0.75)
    // =========================================================================
    private void ensureAndSyncProxyParts(ServerLevel level) {
        int desired = PROXY_SPECS.length;
        boolean activeHit = !isBurrowed();
        float sc = getTotalRenderScale();

        if (this.proxyParts.size() != desired) {
            discardAllProxyParts();
            for (int i = 0; i < desired; i++) {
                this.proxyParts.add(JormungandrHitboxPartEntity.create(level, this, i, PROXY_SPECS[i].zone(), 2.0f));
            }
        }

        boolean sleeping = isSerpentSleeping();
        for (int i = 0; i < desired; i++) {
            JormungandrHitboxPartEntity part = this.proxyParts.get(i);
            ProxyBoneSpec spec = PROXY_SPECS[i];
            if (part == null || part.isRemoved()) {
                part = JormungandrHitboxPartEntity.create(level, this, i, spec.zone(), 2.0f);
                this.proxyParts.set(i, part);
            }
            part.setZone(spec.zone());
            part.setProxyActive(activeHit);

            float my = sleeping ? Math.min(spec.my(), 18.0f) : spec.my();
            Vec3 wp = serpentModelPointToWorld(spec.mx(), my, spec.mz());
            float diam = spec.diameterBlocks() * (sc * 0.72f);
            part.setPartSize(diam, diam);
            part.syncCenterFromPath(wp.x, wp.y, wp.z, this.yBodyRot);
        }
    }

    private void discardAllProxyParts() {
        for (JormungandrHitboxPartEntity p : this.proxyParts) {
            if (p != null && !p.isRemoved()) p.discard();
        }
        this.proxyParts.clear();
    }

    public boolean hurtFromPart(JormungandrHitboxPartEntity part, DamageSource source, float amount) {
        if (this.level().isClientSide || !this.isAlive()) return false;
        long now = this.level().getGameTime();
        UUID attackerId = source.getEntity() != null ? source.getEntity().getUUID() : null;
        if (now == this.lastPartHitTick && attackerId != null && attackerId.equals(this.lastPartHitAttacker)) {
            return false;
        }
        this.lastPartHitTick = now;
        this.lastPartHitAttacker = attackerId;

        // Kiểm tra Parry Lắc Đầu Gạt Kiếm (chỉ roll ĐÚNG 1 LẦN cho đòn đánh vào đầu/cổ!)
        boolean hitHeadOrNeck = (part.getZone() == PartZone.HEAD || part.getProxyIndex() <= 2);
        if (hitHeadOrNeck && tryTriggerFangDeflect(source)) {
            return false;
        }

        float scaledAmt = amount * part.getZoneDamageMultiplier();
        this.suppressHurtParryCheck = true;
        try {
            return this.hurt(source, scaledAmt);
        } finally {
            this.suppressHurtParryCheck = false;
        }
    }

    // =========================================================================
    // SÁT THƯƠNG, MIỄN ĐỘC & 3 THẾ ĐỠ ĐÒN / PHẢN CÔNG (AEGIS, FANG PARRY, SHED-SKIN)
    // =========================================================================
    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        if (effect.is(MobEffects.POISON)) return false;
        return super.canBeAffected(effect);
    }

    private boolean isFrontalAttack(DamageSource source) {
        Entity atk = source.getEntity();
        if (atk == null) return false;
        Vec3 toAtk = atk.position().subtract(this.position());
        double h = Math.hypot(toAtk.x, toAtk.z);
        if (h < 1e-4) return true;
        Vec3 fwd = getBodyForwardHorizontal();
        return ((toAtk.x / h) * fwd.x + (toAtk.z / h) * fwd.z) > 0.15;
    }

    /** V.2. Lắc Đầu Gạt Kiếm (Parry khi bị đánh liên tục cận chiến vào đầu/cổ -> nối Hit 1 nhanh +50%!). */
    private boolean tryTriggerFangDeflect(DamageSource source) {
        if (this.level().isClientSide || this.isTransitioningPhase() || isBurrowed()) return false;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypeTags.IS_PROJECTILE)) return false;
        if (!(source.getEntity() instanceof LivingEntity attacker) || !attacker.isAlive()) return false;
        if (this.fangDeflectCooldownTicks > 0 || getSkillState() != SkillState.IDLE || isReadyToAttackSoon()) return false;
        if (this.distanceTo(attacker) > 12.0) return false;

        long now = this.level().getGameTime();
        if (now - this.lastHeadHitTick <= 60L) {
            this.consecutiveHeadHits++;
        } else {
            this.consecutiveHeadHits = 1;
        }
        this.lastHeadHitTick = now;

        float chance = Math.min(0.24f, JormungandrConfig.get().fangDeflectChance);
        if (this.consecutiveHeadHits >= 3 && this.random.nextFloat() < chance) {
            this.consecutiveHeadHits = 0;
            this.fangDeflectCooldownTicks = 170; // 8.5 giây hồi nội tại
            this.pendingFangDeflect = true;
            this.counterAttackerId = attacker.getUUID();
            setSerpentSleeping(false);

            if (this.level() instanceof ServerLevel sl) {
                Vec3 sparkPos = getMouthWorldPos().lerp(attacker.position().add(0, 1.3, 0), 0.45);
                Vec3 dir = horizontalAimToward(attacker, getBodyForwardHorizontal());
                sl.playSound(null, BlockPos.containing(sparkPos), SoundEvents.ANVIL_PLACE, SoundSource.HOSTILE, 2.0f, 1.48f);
                sl.playSound(null, BlockPos.containing(sparkPos), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 2.4f, 1.15f);
                ModNetworking.sendJormungandrVfxNearby(sl, JormungandrVfxPayload.KIND_FANG_DEFLECT_SPARK, sparkPos, dir, 4.2f, 0);
                // Đẩy nhẹ người tấn công khi bị gạt vũ khí
                attacker.setDeltaMovement(attacker.getDeltaMovement().add(dir.x * 0.70, 0.22, dir.z * 0.70));
                attacker.hurtMarked = true;
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isSpawningIn() || this.isTransitioningPhase()) return false;
        if (source.is(DamageTypeTags.IS_FIRE)
                || source.is(DamageTypeTags.IS_DROWNING)
                || source.is(DamageTypeTags.IS_FALL)) {
            return false;
        }
        if (isBurrowed() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;

        if (!this.level().isClientSide && isSerpentSleeping()) {
            setSerpentSleeping(false);
            this.calmSleepTicks = 0;
        }

        // V.2. Lắc Đầu Gạt Kiếm nếu đánh cận chiến trực tiếp vào thân đầu (không roll lần 2 nếu đã qua hurtFromPart)
        if (!this.level().isClientSide && !this.suppressHurtParryCheck && isFrontalAttack(source) && tryTriggerFangDeflect(source)) {
            return false;
        }

        // V.1. Khiên Bạnh Cổ Hổ Mang (Cobra Hood Aegis): giảm 80% sát thương phía trước & phản 35% bằng 3 gai độc!
        float effectiveAmount = amount;
        if (!this.level().isClientSide
                && getSkillState() == SkillState.HOOD_AEGIS
                && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && isFrontalAttack(source)) {
            JormungandrConfig cfg = JormungandrConfig.get();
            effectiveAmount = amount * (1.0f - cfg.hoodAegisReduction); // Giảm 80%!
            if (this.level() instanceof ServerLevel sl) {
                sl.playSound(null, this.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 2.2f, 0.85f);
                if (this.hoodAegisReflectCooldown <= 0 && source.getEntity() instanceof LivingEntity attacker && isValidBossVictim(attacker)) {
                    this.hoodAegisReflectCooldown = 14;
                    float totalReflect = Mth.clamp(amount * cfg.hoodAegisReflectRatio, 4.0f, 24.0f);
                    Vec3 shieldCenter = serpentModelPointToWorld(0.0f, 48.0f, -24.0f);
                    Vec3 toAtk = attacker.position().add(0, 1.0, 0).subtract(shieldCenter);
                    // Bắn ngược 3 gai độc nhỏ phản 35% sát thương vào người tấn công!
                    for (int s = -1; s <= 1; s++) {
                        Vec3 spread = rotateY(toAtk, Math.toRadians(s * 8.0));
                        ModNetworking.sendJormungandrVfxNearby(sl, JormungandrVfxPayload.KIND_HOOD_AEGIS_SPIKE,
                                shieldCenter.add(0, s * 0.45, 0), spread, 1.0f, s + 1);
                    }
                    KatanaCombatHandler.runUnparryableMagic(() ->
                            attacker.hurt(this.damageSources().mobAttack(this), totalReflect));
                    attacker.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 1));
                }
            }
        }

        // Chặn cái chết chuyển Phase 2
        if (!this.level().isClientSide && !this.hasEnteredPhase2 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            float threshold = Math.max(1.0f, (float) (this.getMaxHealth() * JormungandrConfig.get().phase2TriggerHpRatio));
            float estDmg = estimatePostArmorDamage(source, effectiveAmount);
            if (this.getHealth() - estDmg <= threshold || this.getHealth() <= threshold) {
                triggerPhase2Transition(threshold);
                return false;
            }
        }

        float hpBefore = this.getHealth();
        boolean ok = super.hurt(source, effectiveAmount);
        if (ok && !this.level().isClientSide) {
            this.outOfCombatTicks = 0;
            float lost = Math.max(0.0f, hpBefore - this.getHealth());
            if (lost > 0.01f && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                recordRecentDamageAndCheckShedSkin(source, lost);
            }
        }
        return ok;
    }

    /** V.3. Lột Xác Thuấn Di: nếu mất > 15% máu tối đa trong 2.0s (40 ticks) -> để lại vỏ xác & thuấn di 10b sau lưng! */
    private void recordRecentDamageAndCheckShedSkin(DamageSource source, float lostHp) {
        long now = this.level().getGameTime();
        this.recentDamageWindow.addLast(new RecentDamage(now, lostHp));
        while (!this.recentDamageWindow.isEmpty() && (now - this.recentDamageWindow.peekFirst().tick()) > 40L) {
            this.recentDamageWindow.removeFirst();
        }
        if (this.shedSkinCooldownTicks > 0 || this.isTransitioningPhase() || isBurrowed() || this.pendingShedSkinSlip) {
            return;
        }
        float sum = 0.0f;
        for (RecentDamage rd : this.recentDamageWindow) sum += rd.amount();
        float triggerThreshold = this.getMaxHealth() * JormungandrConfig.get().shedSkinHpLossRatio;
        if (sum >= triggerThreshold) {
            this.recentDamageWindow.clear();
            this.shedSkinCooldownTicks = 220; // 11 giây hồi chiêu
            this.pendingShedSkinSlip = true;
            if (source.getEntity() instanceof LivingEntity le && le.isAlive()) {
                this.counterAttackerId = le.getUUID();
            }
        }
    }

    @Override
    public void knockback(double strength, double x, double z) {
        // Kháng knockback 100%
    }

    private void triggerPhase2Transition(float minFloorHp) {
        JormungandrConfig cfg = JormungandrConfig.get();
        this.hasEnteredPhase2 = true;
        this.pendingFangDeflect = false;
        this.pendingShedSkinSlip = false;
        this.pendingHoodAegis = false;
        this.consecutiveHeadHits = 0;
        this.entityData.set(DATA_HAS_ENTERED_PHASE2, true);
        this.transitionStartHp = Math.max(1.0f, Math.min(this.getHealth(), minFloorHp));
        this.setHealth(this.transitionStartHp);

        this.transitionTotalTicks = cfg.phaseTransitionTicks;
        this.entityData.set(DATA_PHASE_TRANS_TICKS, this.transitionTotalTicks);
        this.setSkillState(SkillState.PHASE_CHANGE);
        this.setHeadAnimationLocked(true);
        this.setBurrowed(false);
        this.setSerpentSleeping(false);
        this.setSprintingCharge(false);

        lockCurrentRotation();
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        this.playActionAnim("phase_change");

        if (this.level() instanceof ServerLevel sl) {
            playScaledSound(sl, ModSounds.JORMUNGANDR_PHASE_CHANGE, 2.2f, 0.72f);
            ModNetworking.sendShakeNearby(sl, this.position(), 72.0, 2.4f, 45);
            ShockwaveRingEntity.spawn(sl, this.position(), 20.0f, COLOR_SERPENT_VIOLET, 20);
            announceToNearbyWithRadius(sl, Component.literal(
                    "☠ JÖRMUNGANDR lột xác cuồng bạo — bùng phát Xà Thần PHASE 2!")
                    .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), cfg.bossBarRadius);
        }
    }

    private void tickPhaseTransition(ServerLevel level) {
        int ticksLeft = this.entityData.get(DATA_PHASE_TRANS_TICKS);
        if (ticksLeft <= 0) return;

        JormungandrConfig cfg = JormungandrConfig.get();
        this.setDeltaMovement(Vec3.ZERO);
        this.getNavigation().stop();
        this.normalizeAnglesAndSyncPrev();

        int elapsed = this.transitionTotalTicks - ticksLeft;
        float progress = Mth.clamp((float) elapsed / Math.max(1, this.transitionTotalTicks), 0.0f, 1.0f);

        float targetP2MaxHp = (float) (cfg.maxHealth * cfg.phase2StatMultiplier);
        if (getBossMaxHealth() < targetP2MaxHp - 1.0f) setBossMaxHealth(targetP2MaxHp);
        float desiredHp = Mth.lerp(progress, this.transitionStartHp, targetP2MaxHp);
        if (desiredHp > this.getHealth()) this.setHealth(Math.min(targetP2MaxHp, desiredHp));

        if (elapsed == Math.round(this.transitionTotalTicks * 0.35f)) {
            this.entityData.set(DATA_ENRAGED_VISUAL, true);
            this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
            playScaledSound(level, ModSounds.JORMUNGANDR_ROAR, 2.3f, 0.68f);
            ModNetworking.sendShakeNearby(level, this.position(), 76.0, 2.8f, 32);
            ShockwaveRingEntity.spawn(level, this.position(), 24.0f, COLOR_ENRAGED_WHITE_VIOLET, 18);
            level.sendParticles(ParticleTypes.DRAGON_BREATH, this.getX(), this.getY() + 3.0, this.getZ(), 24, 3.0, 2.5, 3.0, 0.06);
        }

        ticksLeft--;
        this.entityData.set(DATA_PHASE_TRANS_TICKS, ticksLeft);
        if (ticksLeft <= 0) {
            finalizePhase2Stats(true);
            clearSyncedActionState();
            this.setGlobalSkillRestTicks(18);
            this.snapSyncPrevAngles();
            playScaledSound(level, ModSounds.JORMUNGANDR_FLARE, 2.2f, 0.72f);
            ShockwaveRingEntity.spawn(level, this.position(), 26.0f, COLOR_HOOD_LAVENDER, 18);
        }
    }

    public void finalizePhase2Stats(boolean healToFull) {
        JormungandrConfig cfg = JormungandrConfig.get();
        syncPhaseData(2);
        this.hasEnteredPhase2 = true;
        this.phase2StatsApplied = true;
        this.entityData.set(DATA_HAS_ENTERED_PHASE2, true);
        this.entityData.set(DATA_ENRAGED_VISUAL, true);
        this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);

        float p2MaxHp = (float) (cfg.maxHealth * cfg.phase2StatMultiplier);
        setBossMaxHealth(p2MaxHp);
        if (healToFull) this.setHealth(p2MaxHp);
        setBossDefense((float) (cfg.defense * cfg.phase2StatMultiplier));

        double addMult = Math.max(0.0, cfg.phase2StatMultiplier - 1.0);
        applyPermanentMultiplier(Attributes.ATTACK_DAMAGE, PHASE2_DAMAGE_MOD_ID, addMult);
        applyPermanentMultiplier(Attributes.MOVEMENT_SPEED, PHASE2_SPEED_MOD_ID, addMult);
        this.refreshDimensions();
    }

    // =========================================================================
    // VÒNG LẶP SERVER AI, KIẾM KHÍ CHỮ X, VŨNG ĐỘC, LỬA TẠM THỜI & NGỦ KHI RẢNH
    // =========================================================================
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(this.level() instanceof ServerLevel sl)) return;
        JormungandrConfig cfg = JormungandrConfig.get();

        syncBossBarPlayers(sl, cfg.bossBarRadius);
        ensureAndSyncProxyParts(sl);

        if (this.isSpawningIn()) return;

        if (this.fangDeflectCooldownTicks > 0) this.fangDeflectCooldownTicks--;
        if (this.shedSkinCooldownTicks > 0) this.shedSkinCooldownTicks--;
        if (this.hoodAegisCooldownTicks > 0) this.hoodAegisCooldownTicks--;
        if (this.hoodAegisReflectCooldown > 0) this.hoodAegisReflectCooldown--;
        if (this.stuckRecoveryCooldown > 0) this.stuckRecoveryCooldown--;

        SkillState curSt = getSkillState();
        if (!this.isTransitioningPhase() && curSt != SkillState.DEATH) {
            boolean isGuardOrCounter = curSt == SkillState.HOOD_AEGIS
                    || curSt == SkillState.FANG_DEFLECT
                    || curSt == SkillState.SHED_SKIN_SLIP;
            if (!isMeleeSkill(curSt) && this.meleeIntervalTicks > 0) this.meleeIntervalTicks--;
            if ((curSt == SkillState.IDLE || isMeleeSkill(curSt) || isGuardOrCounter) && this.magicIntervalTicks > 0) {
                this.magicIntervalTicks--;
            }
        }
        if (curSt == SkillState.IDLE && !this.isTransitioningPhase()) {
            this.activeSkillWatchdogTicks = 0;
            if (!getActionAnimKey().isEmpty()) {
                this.entityData.set(DATA_ACTION_ANIM_KEY, "");
            }
            if (this.globalSkillRestTicks > 0) this.globalSkillRestTicks--;
        } else if (curSt != SkillState.DEATH && !this.isTransitioningPhase()) {
            // Watchdog chống kẹt trạng thái skill trên Server/Client (nếu bị gián đoạn bởi khóa xoay hoặc quá thời hạn 6s -> reset sạch về IDLE!)
            this.activeSkillWatchdogTicks++;
            if (this.isRotationLocked() || this.activeSkillWatchdogTicks > 120) {
                finishSkill(8);
            }
        }
        if (!this.skillCooldowns.isEmpty()) {
            int cdStep = (this.tickCount % 2 == 0) ? 2 : 1;
            for (Map.Entry<SkillState, Integer> e : this.skillCooldowns.entrySet()) {
                if (e.getValue() > 0) e.setValue(Math.max(0, e.getValue() - cdStep));
            }
        }

        // Chuyển đổi dáng Ngủ / Cuộn tròn (`serpent_sleep`) khi ngoài giao tranh
        LivingEntity curTarget = this.getTarget();
        if (curTarget != null && curTarget.isAlive()) {
            this.calmSleepTicks = 0;
            if (isSerpentSleeping()) setSerpentSleeping(false);
        } else if (getSkillState() == SkillState.IDLE && !this.isTransitioningPhase()) {
            this.calmSleepTicks++;
            if (this.calmSleepTicks >= 80 && !isSerpentSleeping()) {
                setSerpentSleeping(true);
                setSprintingCharge(false);
                this.getNavigation().stop();
            }
        }

        if (this.isTransitioningPhase()) {
            tickPhaseTransition(sl);
            return;
        }

        if (!isBurrowed() && !isSerpentSleeping() && this.tickCount % 4 == 0 && cfg.contactDamage > 0.0f) {
            tickBodyContactDamage(sl, cfg);
        }
        tickActiveGaleBlades(sl);
        tickVenomPuddles(sl, cfg);
        tickTemporaryFires(sl);

        this.outOfCombatTicks = tickOutOfCombatRegen(
                sl, this.outOfCombatTicks,
                cfg.outOfCombatHealRadius, cfg.outOfCombatHealDelayTicks, cfg.outOfCombatHealPerSecond);
        tickStuckRecovery(sl);
    }

    private void tickActiveGaleBlades(ServerLevel level) {
        if (this.activeGaleBlades.isEmpty()) return;
        Iterator<ActiveGaleBlade> it = this.activeGaleBlades.iterator();
        while (it.hasNext()) {
            ActiveGaleBlade b = it.next();
            double step = 1.85;
            b.pos = b.pos.add(b.dir.scale(step));
            b.traveled += step;

            AABB box = new AABB(b.pos.x - 3.6, b.pos.y - 2.4, b.pos.z - 3.6,
                    b.pos.x + 3.6, b.pos.y + 3.6, b.pos.z + 3.6);
            for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, box, this::isValidBossVictim)) {
                if (b.hit.add(v.getUUID())) {
                    KatanaCombatHandler.runUnparryableMagic(() ->
                            v.hurt(this.damageSources().mobAttack(this), b.damage));
                    v.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1));
                    v.setDeltaMovement(v.getDeltaMovement().add(b.dir.x * 0.95, 0.34, b.dir.z * 0.95));
                    v.hurtMarked = true;
                }
            }
            if (b.traveled >= b.maxDist) {
                it.remove();
            }
        }
    }

    private void tickBodyContactDamage(ServerLevel level, JormungandrConfig cfg) {
        long now = level.getGameTime();
        float dmg = scaledDamage(cfg.contactDamage);
        for (JormungandrHitboxPartEntity part : this.proxyParts) {
            if (part == null || part.isRemoved() || !part.isPickable()) continue;
            AABB box = part.getBoundingBox().inflate(0.2);
            for (LivingEntity p : level.getEntitiesOfClass(LivingEntity.class, box, this::isValidBossVictim)) {
                long lastHit = this.contactHitCooldowns.getOrDefault(p.getUUID(), -1000L);
                if (now - lastHit < cfg.contactCooldownTicks) continue;
                this.contactHitCooldowns.put(p.getUUID(), now);
                p.hurt(level.damageSources().mobAttack(this), dmg);
                Vec3 away = p.position().subtract(part.position());
                double h = Math.max(0.1, Math.hypot(away.x, away.z));
                p.setDeltaMovement(p.getDeltaMovement().add((away.x / h) * 0.42, 0.20, (away.z / h) * 0.42));
                p.hurtMarked = true;
            }
        }
        if (this.contactHitCooldowns.size() > 64) {
            this.contactHitCooldowns.entrySet().removeIf(e -> now - e.getValue() > 200L);
        }
    }

    private void tickVenomPuddles(ServerLevel level, JormungandrConfig cfg) {
        if (this.venomPuddles.isEmpty()) return;
        int poisonTicks = Math.min(80, cfg.venomDurationTicks / 2);
        List<VenomPuddle> snapshot = new ArrayList<>(this.venomPuddles);
        for (VenomPuddle puddle : snapshot) {
            if (!this.venomPuddles.contains(puddle)) continue;
            puddle.ticksLeft--;
            if (puddle.ticksLeft <= 0) {
                this.venomPuddles.remove(puddle);
                continue;
            }
            if (puddle.ticksLeft % 6 == 0) {
                level.sendParticles(ParticleTypes.DRAGON_BREATH,
                        puddle.pos.x, puddle.pos.y + 0.14, puddle.pos.z,
                        3, puddle.radius * 0.55, 0.05, puddle.radius * 0.55, 0.01);
            }
            if (puddle.ticksLeft % 14 == 0) {
                AABB box = new AABB(
                        puddle.pos.x - puddle.radius, puddle.pos.y - 0.8, puddle.pos.z - puddle.radius,
                        puddle.pos.x + puddle.radius, puddle.pos.y + 2.2, puddle.pos.z + puddle.radius);
                for (LivingEntity p : level.getEntitiesOfClass(LivingEntity.class, box, this::isValidBossVictim)) {
                    if (Math.hypot(p.getX() - puddle.pos.x, p.getZ() - puddle.pos.z) <= puddle.radius) {
                        KatanaCombatHandler.runUnparryableMagic(() ->
                                p.hurt(level.damageSources().mobAttack(this), puddle.tickDamage));
                        p.addEffect(new MobEffectInstance(MobEffects.POISON, poisonTicks, 1));
                    }
                }
            }
        }
    }

    private void tickTemporaryFires(ServerLevel level) {
        if (this.tempFireBlocks.isEmpty()) return;
        long now = level.getGameTime();
        Iterator<Map.Entry<BlockPos, Long>> it = this.tempFireBlocks.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Long> e = it.next();
            if (now >= e.getValue()) {
                if (level.isLoaded(e.getKey())) {
                    BlockState st = level.getBlockState(e.getKey());
                    if (st.is(Blocks.SOUL_FIRE) || st.is(Blocks.FIRE)) {
                        level.setBlock(e.getKey(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
                it.remove();
            }
        }
    }

    private void clearTemporaryFires() {
        if (this.level() instanceof ServerLevel sl && !this.tempFireBlocks.isEmpty()) {
            for (BlockPos pos : this.tempFireBlocks.keySet()) {
                if (sl.isLoaded(pos)) {
                    BlockState st = sl.getBlockState(pos);
                    if (st.is(Blocks.SOUL_FIRE) || st.is(Blocks.FIRE)) {
                        sl.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
        this.tempFireBlocks.clear();
    }

    private void tickStuckRecovery(ServerLevel level) {
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive() || getSkillState() != SkillState.IDLE || this.isRotationLocked()) {
            this.stuckTicks = 0;
            this.lastProgressPos = this.position();
            return;
        }
        double dist = this.distanceTo(target);
        if (dist <= 11.0 || dist > JormungandrConfig.get().detectionRadius) {
            this.stuckTicks = 0;
            this.lastProgressPos = this.position();
            return;
        }
        if (this.position().distanceToSqr(this.lastProgressPos) >= 1.0) {
            this.stuckTicks = 0;
            this.lastProgressPos = this.position();
            return;
        }
        this.stuckTicks++;
        if (this.stuckTicks >= 60 && this.stuckRecoveryCooldown <= 0) {
            this.stuckTicks = 0;
            this.stuckRecoveryCooldown = 100;
            Vec3 dir = horizontalAimToward(target, getBodyForwardHorizontal());
            Vec3 desired = this.position().add(dir.scale(Math.min(12.0, Math.max(6.0, dist - 8.0))));
            Vec3 safe = findSafeLandingPosition(level, desired, this.position(), 7);
            if (safe.distanceToSqr(this.position()) > 4.0) {
                this.teleportTo(safe.x, safe.y, safe.z);
                facePositionImmediately(target.position());
            }
            this.lastProgressPos = this.position();
        }
    }

    @Override
    public void die(DamageSource source) {
        this.entityData.set(DATA_ACTION_ANIM_KEY, "");
        this.pendingFangDeflect = false;
        this.pendingShedSkinSlip = false;
        this.pendingHoodAegis = false;
        this.setSkillState(SkillState.DEATH);
        this.setHeadAnimationLocked(true);
        this.setBurrowed(false);
        this.setSerpentSleeping(false);
        this.setSprintingCharge(false);
        this.setActionSpeedMultiplier(1.0f);
        this.activeSkillWatchdogTicks = 0;
        discardAllProxyParts();
        this.venomPuddles.clear();
        this.activeGaleBlades.clear();
        clearTemporaryFires();
        if (this.level() instanceof ServerLevel sl) {
            playScaledSound(sl, ModSounds.JORMUNGANDR_DEATH, 2.4f, 0.72f);
            ModNetworking.sendShakeNearby(sl, this.position(), 72.0, 2.6f, 36);
        }
        super.die(source);
    }

    @Override
    public void remove(RemovalReason reason) {
        discardAllProxyParts();
        this.activeGaleBlades.clear();
        clearTemporaryFires();
        super.remove(reason);
    }

    @Override protected SoundEvent getAmbientSound() { return ModSounds.JORMUNGANDR_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.RAVAGER_HURT; }
    @Override protected SoundEvent getDeathSound() { return ModSounds.JORMUNGANDR_DEATH; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        saveSharedGeoBossData(tag);
        tag.putBoolean("JormPhase2Applied", this.phase2StatsApplied);
        tag.putInt("JormActiveSegments", getActiveSegmentCount());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        loadSharedGeoBossData(tag, null, null, null, null, null, null);
        this.phase2StatsApplied = tag.getBoolean("JormPhase2Applied");
        if (tag.contains("JormActiveSegments")) setActiveSegmentCount(tag.getInt("JormActiveSegments"));
        if (this.hasEnteredPhase2 && !this.isTransitioningPhase()) {
            float savedHp = this.getHealth();
            finalizePhase2Stats(false);
            this.setHealth(Mth.clamp(savedHp, 1.0f, this.getMaxHealth()));
        } else if (getBossDefense() <= 0.0f) {
            setBossDefense(JormungandrConfig.get().defense);
        }
        if (!this.isTransitioningPhase() && this.isAlive()) {
            clearSyncedActionState();
        }
        this.snapSyncPrevAngles();
    }

    // =========================================================================
    // ĐĂNG KÝ GECKOLIB CONTROLLERS (MOVEMENT LUÔN GIỮ DÁNG ĐỨNG S-CURVE + ACTION ĐỒNG BỘ SYNCHED DATA)
    // =========================================================================
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // Controller chính ("movement"): KHÔNG BAO GIỜ trả về PlayState.STOP!
        // Luôn duy trì tư thế đứng chiến đấu chữ S (`serpent_combat_idle` / `serpent_slither_walk`) làm nền bên dưới,
        // đảm bảo GeckoLib 4 không bao giờ reset xương về bind pose 0° nằm bẹp trên đất khi chuyển giao skill!
        controllers.add(new AnimationController<>(this, "movement", 3, state -> {
            if (!this.isAlive() || this.deathTime > 0 || getSkillState() == SkillState.DEATH) {
                return state.setAndContinue(ANIM_DEATH);
            }
            SkillState skill = getSkillState();
            if (skill != SkillState.IDLE || this.isTransitioningPhase()) {
                return state.setAndContinue(ANIM_COMBAT_IDLE);
            }
            if (isSerpentSleeping()) {
                return state.setAndContinue(ANIM_SLEEP);
            }
            if (isSprintingCharge()) {
                return state.setAndContinue(ANIM_SPRINT_CHARGE);
            }
            if (state.isMoving() || this.getDeltaMovement().horizontalDistanceSqr() > 0.004) {
                return state.setAndContinue(ANIM_SLITHER_WALK);
            }
            return state.setAndContinue(ANIM_COMBAT_IDLE);
        }));

        // Controller đòn đánh & kỹ năng ("action", transition = 3 ticks chuyển mượt vào/ra thế chiến đấu S-Curve!):
        controllers.add(new AnimationController<>(this, "action", 3, state -> {
            SkillState skill = getSkillState();
            String animKey = getActionAnimKey();
            if (!this.isAlive() || this.deathTime > 0
                    || skill == SkillState.IDLE || skill == SkillState.DEATH
                    || animKey.isEmpty()) {
                this.clientActionWasActive = false;
                return PlayState.STOP;
            }

            int nonce = getActionNonce();
            if (nonce != this.lastClientActionNonce) {
                this.lastClientActionNonce = nonce;
                this.clientActionWasActive = true;
                state.getController().forceAnimationReset();
            } else if (state.getController().hasAnimationFinished()) {
                // Animation kỹ năng vừa phát xong -> nhả ngay PlayState.STOP để Idle/Walk giữ dáng S-Curve!
                this.clientActionWasActive = false;
                return PlayState.STOP;
            }

            RawAnimation anim = rawAnimationForKey(animKey);
            if (anim == null) {
                this.clientActionWasActive = false;
                return PlayState.STOP;
            }
            this.clientActionWasActive = true;
            return state.setAndContinue(anim);
        }).setAnimationSpeedHandler(animatable -> (double) animatable.getActionSpeedMultiplier()));
    }

    @Nullable
    private static RawAnimation rawAnimationForKey(String key) {
        return switch (key) {
            case "burrow" -> ANIM_BURROW;
            case "emerge" -> ANIM_EMERGE;
            case "viper_strike" -> ANIM_VIPER_STRIKE;
            case "hood_sweep" -> ANIM_HOOD_SWEEP;
            case "tail_whip" -> ANIM_TAIL_WHIP;
            case "tail_spear_slam" -> ANIM_TAIL_SPEAR_SLAM;
            case "constrictor_spin" -> ANIM_CONSTRICTOR_SPIN;
            case "venom_roar" -> ANIM_VENOM_ROAR;
            case "fang_barrage" -> ANIM_FANG_BARRAGE;
            case "subterranean_ambush" -> ANIM_SUBTERRANEAN_AMBUSH;
            case "coiling_death_domain" -> ANIM_COILING_DEATH_DOMAIN;
            case "hood_gale_slash" -> ANIM_HOOD_GALE_SLASH;
            case "phantom_mirage" -> ANIM_PHANTOM_MIRAGE;
            case "gorgon_glare" -> ANIM_GORGON_GLARE;
            case "world_eater" -> ANIM_WORLD_EATER;
            case "hood_aegis" -> ANIM_HOOD_AEGIS;
            case "fang_deflect" -> ANIM_FANG_DEFLECT;
            case "shed_skin_slip" -> ANIM_SHED_SKIN_SLIP;
            case "phase_change" -> ANIM_PHASE_CHANGE;
            default -> null;
        };
    }

    // =========================================================================
    // DIRECT-STEERING MOVE CONTROL (MƯỢT, KHÔNG QUAY VÒNG, TRÁNH TƯỜNG)
    // =========================================================================
    public static final class SerpentSteeringMoveControl extends MoveControl {
        private final JormungandrBossEntity boss;
        private float currentSpeed = 0.0f;

        public SerpentSteeringMoveControl(JormungandrBossEntity boss) {
            super(boss);
            this.boss = boss;
        }

        @Override
        public void tick() {
            if (boss.isRotationLocked() || boss.isSerpentSleeping()) {
                this.currentSpeed = 0.0f;
                boss.setZza(0.0f);
                boss.setXxa(0.0f);
                return;
            }
            if (this.operation != Operation.MOVE_TO) {
                this.currentSpeed = Mth.lerp(0.22f, this.currentSpeed, 0.0f);
                boss.setZza(this.currentSpeed);
                return;
            }
            this.operation = Operation.WAIT;

            double dx = this.wantedX - boss.getX();
            double dz = this.wantedZ - boss.getZ();
            if (dx * dx + dz * dz < 0.36) {
                this.currentSpeed = Mth.lerp(0.28f, this.currentSpeed, 0.0f);
                boss.setZza(this.currentSpeed);
                return;
            }

            Vec3 desiredDir = new Vec3(dx, 0.0, dz).normalize();
            Vec3 steerDir = avoidSolidWall(desiredDir);
            float targetSpeed = (float) (this.speedModifier * boss.getAttributeValue(Attributes.MOVEMENT_SPEED));
            this.currentSpeed = Mth.lerp(0.18f, this.currentSpeed, targetSpeed);

            boss.smoothRotateToward(steerDir, 7.5f, (float) JormungandrConfig.get().phase2TurnSpeedMultiplier);
            boss.setSpeed(this.currentSpeed);
            boss.setZza(this.currentSpeed);

            if (boss.onGround() && isStepAhead(steerDir)) {
                boss.getJumpControl().jump();
            }
        }

        private Vec3 avoidSolidWall(Vec3 dir) {
            if (!isSolidWallAhead(dir, 2.8)) return dir;
            Vec3 left = rotateY(dir, Math.toRadians(50.0));
            Vec3 right = rotateY(dir, Math.toRadians(-50.0));
            boolean lBlk = isSolidWallAhead(left, 3.0);
            boolean rBlk = isSolidWallAhead(right, 3.0);
            if (!lBlk && rBlk) return left;
            if (!rBlk && lBlk) return right;
            return (boss.getId() % 2 == 0) ? left : right;
        }

        private boolean isStepAhead(Vec3 dir) {
            Level lvl = boss.level();
            BlockPos ahead = BlockPos.containing(boss.getX() + dir.x * 2.2, boss.getY() + 0.5, boss.getZ() + dir.z * 2.2);
            BlockState st = lvl.getBlockState(ahead);
            boolean blocked = !st.getCollisionShape(lvl, ahead).isEmpty() && !st.is(BlockTags.LEAVES);
            boolean openAbove = lvl.getBlockState(ahead.above(3)).getCollisionShape(lvl, ahead.above(3)).isEmpty();
            return blocked && openAbove;
        }

        private boolean isSolidWallAhead(Vec3 dir, double dist) {
            Level lvl = boss.level();
            BlockPos base = BlockPos.containing(boss.getX() + dir.x * dist, boss.getY() + 0.8, boss.getZ() + dir.z * dist);
            int solid = 0;
            for (int y = 0; y < 4; y++) {
                BlockState st = lvl.getBlockState(base.above(y));
                if (!st.getCollisionShape(lvl, base.above(y)).isEmpty()
                        && !st.is(BlockTags.LEAVES) && !st.is(BlockTags.REPLACEABLE)) {
                    solid++;
                }
            }
            return solid >= 3;
        }
    }
}
