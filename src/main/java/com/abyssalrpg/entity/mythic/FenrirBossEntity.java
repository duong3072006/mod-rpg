package com.abyssalrpg.entity.mythic;

import com.abyssalrpg.combat.KatanaCombatHandler;
import com.abyssalrpg.network.FenrirVfxPayload;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.registry.ModEffects;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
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
import software.bernie.geckolib.animation.RawAnimation;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * BOSS FENRIR — FEL (Thần Sói Bão Tố, đơn giai đoạn — KHÔNG Phase 2):
 * I.   Dáng Đứng Uy Nghiêm (`fel_idle` 2.50s), Nằm Đợi Cơm (`fel_rest_sleep` 4.00s),
 *      Đi Bộ Thần Thú (`fel_walk` 1.40s), Chạy Tốc Độ Thần Thánh (`fel_sprint` 0.65s).
 * II.  6 Đòn Đánh Thường Cận Chiến (chỉ vệt chém mảnh trắng-xanh/bạc, 0 khói bụi):
 *      1. Thần Lang Trảo (`CLAW_SWIPE`)
 *      2. Liên Hoàn Song Trảo (`TWIN_FANG_CLAW`)
 *      3. Toái Cốt Phệ (`CRUSHING_JAW_LUNGE` — xuyên giáp cao)
 *      4. Bờm Gai Xung Kích (`SPIKED_SHOULDER_RAM` — hất ngang + chảy máu)
 *      5. Cuồng Phong Vĩ Trảm (`GALE_TAIL_WHIP` — xoay 180° quét bán nguyệt sau lưng)
 *      6. Thiên Lang Phi Phác (`APEX_POUNCE` — nhảy vồ 8 blocks + sóng chấn động trắng)
 * III. 8 Kỹ Năng Đặc Biệt Đa Nguyên Tố (vòng phép 2D kiểu Fairy Tail sắc nét):
 *      1. Phong Nhận Trảm (`WIND_CUTTER` — 3 lưỡi liềm gió xuyên 25 blocks)
 *      2. Hỏa Ngục Bộc Phá (`HELLFIRE_ROAR` — 2 vòng phép đỏ cam + luồng lửa UV-Scrolling 22 blocks + lửa mặt đất)
 *      3. Băng Ngục Trận (`GLACIAL_PRISON` — đại ma pháp trận r=10b + cột băng + đóng băng Slowness V 3s)
 *      4. Lôi Đình Thiên Phạt (`THUNDERBOLT_JUDGMENT` — 5 vòng phép trời + 5 tia sét sát thương chuẩn + tê liệt)
 *      5. Địa Chấn Thạch Thương (`EARTH_SPIRE_SURGE` — đường thẳng 18b trồi mũi đá hất tung)
 *      6. Thủy Toàn Oa (`AQUA_VORTEX` — xoay 360° + lốc xoáy nước hút tâm & quăng lên trời)
 *      7. Thần Thánh Tịnh Hóa (`SACRED_SANCTUARY` — vòng phép vàng kim + tia sáng x2 Undead/Ác ma + hồi máu Fel)
 *      8. Thần Uy Áp Chế (`SOVEREIGN_ROAR` — Tuyệt Kỹ 3 sóng bạc r=18b, choáng 1.5s + giảm mạnh giáp & sức đánh)
 * IV.  3 Cơ Chế Đỡ Đòn & Phản Dame:
 *      1. Kết Giới Thần Thú (`AEGIS_BARRIER` — giảm 85% ST, phản 40% phép + đẩy bật 4 blocks)
 *      2. Bờm Gai Phản Kích (`SPIKED_MANE_DEFLECT` — 35% Parry cận chiến, tóe lửa + "Klang!", nối Toái Cốt Phệ/Phong Nhận)
 *      3. Thuấn Di Tàn Ảnh (`SHADOW_STEP` — mất >15% HP dịch chuyển 8b sau lưng, nối Cuồng Phong Vĩ Trảm/Thần Lang Trảo)
 */
public class FenrirBossEntity extends AbstractGeoMythicBoss {
    public static final float RENDER_SCALE = 1.85f;
    public static final float HITBOX_WIDTH = 4.6f;
    public static final float HITBOX_HEIGHT = 4.6f;
    public static final float HITBOX_EYE_HEIGHT = 3.9f;
    public static final float BASE_MAX_HEALTH = 4000.0f;

    // --- Hằng số tên bone khớp 100% với fenrir_boss.geo.json (222 bones) ---
    public static final String ROOT_BONE = "root";
    public static final String BODY_BONE = "body";
    public static final String PELVIS_BONE = "pelvis";
    public static final String SPINE_1_BONE = "spine_1";
    public static final String SPINE_2_BONE = "spine_2";
    public static final String SPINE_3_BONE = "spine_3";
    public static final String CHEST_BONE = "chest";
    public static final String NECK_1_BONE = "neck_1";
    public static final String NECK_2_BONE = "neck_2";
    public static final String NECK_3_BONE = "neck_3";
    public static final String NECK_4_BONE = "neck_4";
    public static final String HEAD_BONE = "head";
    public static final String JAW_BONE = "jaw";
    public static final String MANE_TOP_BONE = "mane_top";
    public static final String EYELID_L_UP_BONE = "eyelid_l_up";
    public static final String EYELID_L_LO_BONE = "eyelid_l_lo";
    public static final String EYELID_R_UP_BONE = "eyelid_r_up";
    public static final String EYELID_R_LO_BONE = "eyelid_r_lo";

    // --- 23 Animation GeckoLib mới 100% ---
    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("animation.fenrir_boss.fel_idle");
    private static final RawAnimation ANIM_REST_SLEEP = RawAnimation.begin().thenLoop("animation.fenrir_boss.fel_rest_sleep");
    private static final RawAnimation ANIM_WALK = RawAnimation.begin().thenLoop("animation.fenrir_boss.fel_walk");
    private static final RawAnimation ANIM_SPRINT = RawAnimation.begin().thenLoop("animation.fenrir_boss.fel_sprint");
    private static final RawAnimation ANIM_EMERGE = RawAnimation.begin().thenPlayAndHold("animation.fenrir_boss.emerge");
    private static final RawAnimation ANIM_DEATH = RawAnimation.begin().thenPlayAndHold("animation.fenrir_boss.death");

    private static final RawAnimation ANIM_CLAW_SWIPE = RawAnimation.begin().thenPlay("animation.fenrir_boss.claw_swipe");
    private static final RawAnimation ANIM_TWIN_FANG_CLAW = RawAnimation.begin().thenPlay("animation.fenrir_boss.twin_fang_claw");
    private static final RawAnimation ANIM_CRUSHING_JAW = RawAnimation.begin().thenPlay("animation.fenrir_boss.crushing_jaw_lunge");
    private static final RawAnimation ANIM_SHOULDER_RAM = RawAnimation.begin().thenPlay("animation.fenrir_boss.spiked_shoulder_ram");
    private static final RawAnimation ANIM_GALE_TAIL_WHIP = RawAnimation.begin().thenPlay("animation.fenrir_boss.gale_tail_whip");
    private static final RawAnimation ANIM_APEX_POUNCE = RawAnimation.begin().thenPlay("animation.fenrir_boss.apex_pounce");

    private static final RawAnimation ANIM_WIND_CUTTER = RawAnimation.begin().thenPlay("animation.fenrir_boss.wind_cutter");
    private static final RawAnimation ANIM_HELLFIRE_ROAR = RawAnimation.begin().thenPlay("animation.fenrir_boss.hellfire_roar");
    private static final RawAnimation ANIM_GLACIAL_PRISON = RawAnimation.begin().thenPlay("animation.fenrir_boss.glacial_prison");
    private static final RawAnimation ANIM_THUNDERBOLT = RawAnimation.begin().thenPlay("animation.fenrir_boss.thunderbolt_judgment");
    private static final RawAnimation ANIM_EARTH_SPIRE = RawAnimation.begin().thenPlay("animation.fenrir_boss.earth_spire_surge");
    private static final RawAnimation ANIM_AQUA_VORTEX = RawAnimation.begin().thenPlay("animation.fenrir_boss.aqua_vortex");
    private static final RawAnimation ANIM_SACRED_SANCTUARY = RawAnimation.begin().thenPlay("animation.fenrir_boss.sacred_sanctuary");
    private static final RawAnimation ANIM_SOVEREIGN_ROAR = RawAnimation.begin().thenPlay("animation.fenrir_boss.sovereign_roar");

    private static final RawAnimation ANIM_AEGIS_BARRIER = RawAnimation.begin().thenPlay("animation.fenrir_boss.aegis_barrier");
    private static final RawAnimation ANIM_MANE_DEFLECT = RawAnimation.begin().thenPlay("animation.fenrir_boss.spiked_mane_deflect");
    private static final RawAnimation ANIM_SHADOW_STEP = RawAnimation.begin().thenPlay("animation.fenrir_boss.shadow_step");

    public enum SkillState {
        IDLE(0),
        // II. 6 Basic Melees
        CLAW_SWIPE(1),
        TWIN_FANG_CLAW(2),
        CRUSHING_JAW_LUNGE(3),
        SPIKED_SHOULDER_RAM(4),
        GALE_TAIL_WHIP(5),
        APEX_POUNCE(6),
        // III. 8 Signature Magic Skills
        WIND_CUTTER(7),
        HELLFIRE_ROAR(8),
        GLACIAL_PRISON(9),
        THUNDERBOLT_JUDGMENT(10),
        EARTH_SPIRE_SURGE(11),
        AQUA_VORTEX(12),
        SACRED_SANCTUARY(13),
        SOVEREIGN_ROAR(14),
        // IV. 3 Counters & Barrier
        AEGIS_BARRIER(15),
        SPIKED_MANE_DEFLECT(16),
        SHADOW_STEP(17),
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

    /** Lưỡi liềm gió mỏng xuyên mọi mục tiêu trên đường thẳng 25 blocks (Skill 1: Phong Nhận Trảm). */
    private static final class ActiveWindCrescent {
        Vec3 pos;
        final Vec3 dir;
        double traveled;
        final double maxDist;
        final float damage;
        final Set<UUID> hitEntities = new HashSet<>();

        ActiveWindCrescent(Vec3 start, Vec3 dir, double maxDist, float damage) {
            this.pos = start;
            this.dir = dir.normalize();
            this.traveled = 0.0;
            this.maxDist = maxDist;
            this.damage = damage;
        }
    }

    /** Cột lốc xoáy nước trong suốt hút mục tiêu vào tâm & quăng lên trời (Skill 6: Thủy Toàn Oa). */
    private static final class ActiveAquaVortex {
        Vec3 pos;
        int ticksLeft;
        final float tickDamage;

        ActiveAquaVortex(Vec3 pos, int durationTicks, float tickDamage) {
            this.pos = pos;
            this.ticksLeft = durationTicks;
            this.tickDamage = tickDamage;
        }
    }

    private record DamageSample(long tick, float amount) {}

    private static final EntityDataAccessor<Integer> DATA_SKILL_STATE =
            SynchedEntityData.defineId(FenrirBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION_NONCE =
            SynchedEntityData.defineId(FenrirBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SPRINTING =
            SynchedEntityData.defineId(FenrirBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_AEGIS_TICKS =
            SynchedEntityData.defineId(FenrirBossEntity.class, EntityDataSerializers.INT);

    // --- Khoảng cách nhịp chiến đấu & túi xoay vòng không lặp (Phép 8.0s, Vật lý 3.0s) ---
    private static final int MAGIC_SKILL_INTERVAL_TICKS = 160; // 8.0s giữa các skill phép nguyên tố
    private static final int MELEE_ATTACK_INTERVAL_TICKS = 60; // 3.0s giữa các đòn đánh vật lý
    private static final SkillState[] ALL_MAGIC_SKILLS = {
            SkillState.WIND_CUTTER,
            SkillState.HELLFIRE_ROAR,
            SkillState.GLACIAL_PRISON,
            SkillState.THUNDERBOLT_JUDGMENT,
            SkillState.EARTH_SPIRE_SURGE,
            SkillState.AQUA_VORTEX,
            SkillState.SACRED_SANCTUARY,
            SkillState.SOVEREIGN_ROAR
    };
    private static final SkillState[] ALL_MELEE_SKILLS = {
            SkillState.CLAW_SWIPE,
            SkillState.TWIN_FANG_CLAW,
            SkillState.CRUSHING_JAW_LUNGE,
            SkillState.SPIKED_SHOULDER_RAM,
            SkillState.GALE_TAIL_WHIP,
            SkillState.APEX_POUNCE
    };

    // --- Điều phối chiến đấu thông minh (tách nhịp cận chiến & phép, 0 chồng animation) ---
    private int actionTicksRemaining = 0;
    private int meleeIntervalTicks = 30;
    private int magicIntervalTicks = 100;
    private final List<SkillState> remainingMagicSkills = new ArrayList<>();
    private final Set<SkillState> usedMagicInCycle = EnumSet.noneOf(SkillState.class);
    private SkillState lastMagicSkill = SkillState.IDLE;
    private final List<SkillState> remainingMeleeSkills = new ArrayList<>();
    private final Set<SkillState> usedMeleeInCycle = EnumSet.noneOf(SkillState.class);
    private SkillState lastMeleeSkill = SkillState.IDLE;
    private final Map<SkillState, Integer> skillCooldowns = new HashMap<>();

    // --- Chuỗi phản công tức thì từ Parry / Shadow Step ---
    private SkillState queuedFollowUp = SkillState.IDLE;
    @Nullable
    private UUID queuedTargetUuid = null;

    // --- Theo dõi 3 cơ chế Đỡ Đòn & Phản Dame ---
    private int aegisCooldownTicks = 0;
    private int aegisReflectDebounceTicks = 0;
    private int deflectCooldownTicks = 0;
    private int shadowStepCooldownTicks = 0;
    private int consecutivePressureHits = 0;
    private long lastPressureHitTick = -100L;
    private final Deque<Long> recentMeleeHits = new ArrayDeque<>();
    private final Deque<DamageSample> recentDamageSamples = new ArrayDeque<>();

    // --- Trạng thái xuyên giáp đặc biệt (Toái Cốt Phệ & giảm giáp Thần Uy Áp Chế) ---
    private boolean crushingJawPierceActive = false;
    private final Map<UUID, Long> sovereignArmorBreakUntil = new HashMap<>();

    // --- Thực thể/vùng kỹ năng đang hoạt động phía server ---
    private final List<ActiveWindCrescent> activeWindBlades = new ArrayList<>();
    private final List<ActiveAquaVortex> activeAquaVortices = new ArrayList<>();
    private final Map<BlockPos, Long> tempFireBlocks = new HashMap<>();

    // --- Trạng thái Client (head-tracking mượt, tích phân pha lông & cache vị trí đầu 0 cấp phát) ---
    private int lastClientActionNonce = -1;
    private float clientTrackedHeadYawDeg = 0.0f;
    private float clientTrackedHeadPitchDeg = -8.0f;
    private Vec3 clientHeadWorldPos = Vec3.ZERO;
    private double clientHeadX = 0.0;
    private double clientHeadY = 0.0;
    private double clientHeadZ = 0.0;
    private boolean clientHeadValid = false;
    private boolean clientHeadDirty = false;
    private int lastClientAmbientTick = -100;
    private float clientFurPhase = 0.0f;
    private float clientSmoothSpeedFactor = 0.0f;
    private float clientSmoothSprintFactor = 0.0f;
    private float clientSmoothWindAmp = 0.95f;
    private float clientSmoothErectFactor = 0.0f;
    private float clientSmoothSquint = 0.0f;

    @SuppressWarnings("this-escape")
    public FenrirBossEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level, BossEvent.BossBarColor.BLUE);
        this.xpReward = 900;
        initializeBossHealth(BASE_MAX_HEALTH);
        setBossDefense(28.0f);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SKILL_STATE, SkillState.IDLE.id);
        builder.define(DATA_ACTION_NONCE, 0);
        builder.define(DATA_SPRINTING, false);
        builder.define(DATA_AEGIS_TICKS, 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new FelChaseGoal(this));
        this.goalSelector.addGoal(6, new RandomStrollGoal(this, 0.72, 45) {
            @Override
            public boolean canUse() {
                return !FenrirBossEntity.this.isBusyInAction()
                        && !FenrirBossEntity.this.isResting()
                        && FenrirBossEntity.this.getTarget() == null
                        && super.canUse();
            }
        });
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 28.0f));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new LargeGeoGroundNavigation(this, level);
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
        return Component.literal("⚔ FEL — Fenrir, Thần Sói Bão Tố ⚔")
                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
    }

    public static AttributeSupplier.Builder createBossAttributes() {
        return createBaseBossAttributes()
                .add(Attributes.MAX_HEALTH, 1024.0)
                .add(Attributes.ATTACK_DAMAGE, 26.0)
                .add(Attributes.ARMOR, 20.0)
                .add(Attributes.ARMOR_TOUGHNESS, 12.0)
                .add(Attributes.MOVEMENT_SPEED, 0.36)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.STEP_HEIGHT, 2.6)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    public void configureForFloor(int floor, BlockPos arenaCenter, boolean dungeonBoss) {
        super.configureForFloor(floor, arenaCenter, dungeonBoss);
        int f = Math.max(MIN_TIER, Math.min(MAX_TIER, floor));
        float maxHp = Math.max(BASE_MAX_HEALTH, BASE_MAX_HEALTH + Math.max(0, f - 15) * 200.0f);
        initializeBossHealth(maxHp);
        setBossDefense(28.0f);
        // Sát thương cân bằng đồng bộ cho giáp 35 (6/13/11/5) + xuyên giáp 20% (không bị vọt quá đà)
        setAttr(Attributes.ATTACK_DAMAGE, 26.0);
        setAttr(Attributes.MOVEMENT_SPEED, 0.36);
        setAttr(Attributes.STEP_HEIGHT, 2.6);
        setAttr(Attributes.SCALE, 1.0);
    }

    // --- Fel đơn giai đoạn (KHÔNG Phase 2!) ---
    @Override
    protected int computePhase(float hpRatio) {
        return 1;
    }

    @Override
    protected void onPhaseTransition(ServerLevel level, int newPhase) {
        // Fel không có Phase 2.
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        // Toàn bộ đòn cận chiến đều phát qua 6 Basic Melee Attacks có animation & vệt chém sắc nét!
        return false;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(12.0, 7.0, 12.0);
    }

    public SkillState getSkillState() {
        return SkillState.byId(this.entityData.get(DATA_SKILL_STATE));
    }

    public boolean isBusyInAction() {
        return this.actionTicksRemaining > 0 || getSkillState() != SkillState.IDLE;
    }

    public boolean isFelSprinting() {
        return this.entityData.get(DATA_SPRINTING);
    }

    public boolean isAegisBarrierActive() {
        return this.entityData.get(DATA_AEGIS_TICKS) > 0 || getSkillState() == SkillState.AEGIS_BARRIER;
    }

    public int getAegisTicksRemaining() {
        return this.entityData.get(DATA_AEGIS_TICKS);
    }

    /** Xuyên giáp bổ sung từ Toái Cốt Phệ (50%) hoặc ấn giảm giáp Thần Uy Áp Chế (+25% -> tổng 45%). */
    public float getBonusArmorPierceFraction(@Nullable LivingEntity victim) {
        float extra = 0.0f;
        if (this.crushingJawPierceActive) {
            extra = Math.max(extra, 0.50f);
        }
        if (victim != null && !this.level().isClientSide) {
            Long until = this.sovereignArmorBreakUntil.get(victim.getUUID());
            if (until != null && this.level().getGameTime() <= until) {
                extra = Math.max(extra, 0.45f);
            }
        }
        return extra;
    }

    public static boolean isMagicSkill(SkillState state) {
        return switch (state) {
            case WIND_CUTTER, HELLFIRE_ROAR, GLACIAL_PRISON, THUNDERBOLT_JUDGMENT,
                 EARTH_SPIRE_SURGE, AQUA_VORTEX, SACRED_SANCTUARY, SOVEREIGN_ROAR -> true;
            default -> false;
        };
    }

    public static boolean isMeleeSkill(SkillState state) {
        return switch (state) {
            case CLAW_SWIPE, TWIN_FANG_CLAW, CRUSHING_JAW_LUNGE,
                 SPIKED_SHOULDER_RAM, GALE_TAIL_WHIP, APEX_POUNCE -> true;
            default -> false;
        };
    }

    private void recordSkillUsedInBag(SkillState state) {
        if (isMagicSkill(state)) {
            this.remainingMagicSkills.remove(state);
            this.usedMagicInCycle.add(state);
            this.lastMagicSkill = state;
            this.magicIntervalTicks = MAGIC_SKILL_INTERVAL_TICKS;
        } else if (isMeleeSkill(state)) {
            this.remainingMeleeSkills.remove(state);
            this.usedMeleeInCycle.add(state);
            this.lastMeleeSkill = state;
            this.meleeIntervalTicks = MELEE_ATTACK_INTERVAL_TICKS;
        }
    }

    private void beginAction(SkillState state, int durationTicks) {
        recordSkillUsedInBag(state);
        this.entityData.set(DATA_SKILL_STATE, state.id);
        this.entityData.set(DATA_ACTION_NONCE, this.entityData.get(DATA_ACTION_NONCE) + 1);
        this.entityData.set(DATA_SPRINTING, false);
        this.actionTicksRemaining = durationTicks;
        this.idleRestTicks = 0;
        startCastAnimation(state.id, durationTicks);
    }

    public boolean isHeadLockedByAnimation() {
        if (!this.isAlive() || this.isSpawningIn() || this.isRotationLocked() || this.isResting()) {
            return true;
        }
        return getSkillState() != SkillState.IDLE;
    }

    public float stepClientFurState(float targetSpeed, float targetSprint, float targetWindAmp,
                                    float targetFreqScale, float targetErect, float dtSec) {
        this.clientSmoothSpeedFactor = SmoothAnimMath.expDamp(this.clientSmoothSpeedFactor, targetSpeed, 7.5f, dtSec);
        this.clientSmoothSprintFactor = SmoothAnimMath.expDamp(this.clientSmoothSprintFactor, targetSprint, 7.0f, dtSec);
        this.clientSmoothWindAmp = SmoothAnimMath.expDamp(this.clientSmoothWindAmp, targetWindAmp, 6.5f, dtSec);
        this.clientSmoothErectFactor = SmoothAnimMath.expDamp(this.clientSmoothErectFactor, targetErect, 8.5f, dtSec);
        // Tích phân pha đơn điệu (phase += dt * freqScale): 0 nhảy pha khi đổi tốc độ hay dùng skill!
        this.clientFurPhase = (this.clientFurPhase + dtSec * targetFreqScale) % (Mth.TWO_PI * 256.0f);
        return this.clientFurPhase;
    }

    public float stepClientSquint(float targetSquint, float dtSec) {
        this.clientSmoothSquint = SmoothAnimMath.expDamp(this.clientSmoothSquint, targetSquint, 10.0f, dtSec);
        return this.clientSmoothSquint;
    }

    public float getClientSmoothSpeedFactor() { return this.clientSmoothSpeedFactor; }
    public float getClientSmoothSprintFactor() { return this.clientSmoothSprintFactor; }
    public float getClientSmoothWindAmp() { return this.clientSmoothWindAmp; }
    public float getClientSmoothErectFactor() { return this.clientSmoothErectFactor; }

    public void stepClientHeadTracking(float targetYawDeg, float targetPitchDeg, boolean locked, float dtSec) {
        stepClientHeadTrackWeight(locked, dtSec);
        float goalYaw = locked ? 0.0f : targetYawDeg;
        float clampedTargetPitch = locked ? 0.0f : Mth.clamp(targetPitchDeg, -22.0f, +2.0f);
        this.clientTrackedHeadYawDeg = Mth.clamp(
                SmoothAnimMath.expDampAngle(this.clientTrackedHeadYawDeg, goalYaw, 11.0f, dtSec), -36.0f, 36.0f);
        // Khóa góc pitch để Fel luôn ngẩng cao đầu bề trên, KHÔNG bao giờ cắm mũi xuống đất!
        this.clientTrackedHeadPitchDeg = Mth.clamp(
                SmoothAnimMath.expDamp(this.clientTrackedHeadPitchDeg, clampedTargetPitch, 11.0f, dtSec), -22.0f, +2.0f);
    }

    public float getClientTrackedHeadYawDeg() { return this.clientTrackedHeadYawDeg; }
    public float getClientTrackedHeadPitchDeg() { return this.clientTrackedHeadPitchDeg; }

    public void updateClientHeadWorldPos(double wx, double wy, double wz) {
        this.clientHeadX = wx;
        this.clientHeadY = wy;
        this.clientHeadZ = wz;
        this.clientHeadValid = true;
        this.clientHeadDirty = true;
    }

    public boolean consumeClientAmbientTick() {
        if (this.tickCount - this.lastClientAmbientTick >= 10) {
            this.lastClientAmbientTick = this.tickCount;
            return true;
        }
        return false;
    }

    public Vec3 getMouthWorldPos() {
        if (this.level().isClientSide && this.clientHeadValid) {
            if (this.clientHeadDirty) {
                this.clientHeadWorldPos = new Vec3(this.clientHeadX, this.clientHeadY, this.clientHeadZ);
                this.clientHeadDirty = false;
            }
            if (this.clientHeadWorldPos.lengthSqr() > 1.0) {
                return this.clientHeadWorldPos;
            }
        }
        return modelPointToWorld(0.0f, 41.5f, -44.5f, RENDER_SCALE);
    }

    public Vec3 getChestWorldPos() {
        return modelPointToWorld(0.0f, 31.0f, -24.0f, RENDER_SCALE);
    }

    public Vec3 getRightPawWorldPos() {
        return modelPointToWorld(-9.5f, 18.0f, -20.0f, RENDER_SCALE);
    }

    private Vec3 getForwardHoriz() {
        float yawRad = this.yBodyRot * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(yawRad), 0.0, Mth.cos(yawRad)).normalize();
    }

    // =========================================================================
    // VÒNG TICK SERVER CHÍNH: AI CHIẾN ĐẤU, LƯỠI GIÓ, LỐC NƯỚC, LỬA TẠM & PHẢN ĐÒN
    // =========================================================================
    @Override
    protected void customServerAiStep() {
        if (this.level() instanceof ServerLevel sl) {
            tickActiveWindBlades(sl);
            tickActiveAquaVortices(sl);
            tickTemporaryFires(sl);

            // Giảm toàn bộ cooldowns (khoảng nghỉ 3.0s vật lý & 8.0s phép chỉ đếm sau khi đòn kết thúc!)
            if (this.meleeIntervalTicks > 0 && !isMeleeSkill(getSkillState())) this.meleeIntervalTicks--;
            if (this.magicIntervalTicks > 0 && !isMagicSkill(getSkillState())) this.magicIntervalTicks--;
            if (this.aegisCooldownTicks > 0) this.aegisCooldownTicks--;
            if (this.aegisReflectDebounceTicks > 0) this.aegisReflectDebounceTicks--;
            if (this.deflectCooldownTicks > 0) this.deflectCooldownTicks--;
            if (this.shadowStepCooldownTicks > 0) this.shadowStepCooldownTicks--;
            int aegisLeft = this.entityData.get(DATA_AEGIS_TICKS);
            if (aegisLeft > 0) {
                this.entityData.set(DATA_AEGIS_TICKS, aegisLeft - 1);
            }
            if (!this.skillCooldowns.isEmpty()) {
                this.skillCooldowns.replaceAll((k, v) -> Math.max(0, v - 1));
            }
            if (this.tickCount % 100 == 0 && !this.sovereignArmorBreakUntil.isEmpty()) {
                long now = sl.getGameTime();
                this.sovereignArmorBreakUntil.entrySet().removeIf(e -> e.getValue() < now);
            }

            // Kết thúc action hiện tại -> nối ngay đòn phản công đã xếp hàng nếu có!
            if (this.actionTicksRemaining > 0) {
                this.actionTicksRemaining--;
                if (this.actionTicksRemaining <= 0 && getSkillState() != SkillState.DEATH) {
                    this.entityData.set(DATA_SKILL_STATE, SkillState.IDLE.id);
                    if (this.queuedFollowUp != SkillState.IDLE) {
                        SkillState follow = this.queuedFollowUp;
                        this.queuedFollowUp = SkillState.IDLE;
                        LivingEntity followTarget = resolveQueuedTarget(sl);
                        this.queuedTargetUuid = null;
                        if (followTarget != null && followTarget.isAlive()) {
                            faceTargetImmediate(followTarget);
                            dispatchAction(sl, follow, followTarget);
                        }
                    }
                }
            } else if (getSkillState() != SkillState.IDLE && getSkillState() != SkillState.DEATH) {
                // Failsafe chống kẹt SkillState (vd sau khi reload thế giới)
                this.entityData.set(DATA_SKILL_STATE, SkillState.IDLE.id);
                this.entityData.set(DATA_AEGIS_TICKS, 0);
            }

            // Xoay êm về phía mục tiêu khi đang tung một số kỹ năng định hướng
            LivingEntity curTarget = this.getTarget();
            if (!this.isSpawningIn() && this.isAlive() && curTarget != null && curTarget.isAlive()) {
                SkillState st = getSkillState();
                if (st == SkillState.IDLE || st == SkillState.AEGIS_BARRIER || st == SkillState.SACRED_SANCTUARY) {
                    smoothRotateToward(curTarget.position().subtract(this.position()), 10.0f, 1.0f);
                }
                if (st == SkillState.IDLE && this.actionTicksRemaining <= 0) {
                    decideNextCombatAction(sl, curTarget);
                }
            } else {
                this.entityData.set(DATA_SPRINTING, false);
            }
        }

        // Gọi super (nhưng executeBossSkill trả 9999 nên không xung đột với bộ điều phối mới!)
        this.skillCooldown = 200;
        super.customServerAiStep();
    }

    @Override
    protected int executeBossSkill(ServerLevel level, LivingEntity target) {
        return 9999; // Đã thay bằng bộ điều phối chiến đấu 6 cận chiến + 8 kỹ năng nguyên tố ở trên
    }

    private void faceTargetImmediate(LivingEntity target) {
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        if (dx * dx + dz * dz > 1e-4) {
            float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f;
            float wrapped = wrapAngle(yaw);
            this.setYRot(wrapped);
            this.yBodyRot = wrapped;
            this.yHeadRot = wrapped;
        }
    }

    @Nullable
    private LivingEntity resolveQueuedTarget(ServerLevel level) {
        if (this.queuedTargetUuid != null) {
            Entity e = level.getEntity(this.queuedTargetUuid);
            if (e instanceof LivingEntity le && le.isAlive()) {
                return le;
            }
        }
        return this.getTarget();
    }

    private void setCooldown(SkillState state, int ticks) {
        this.skillCooldowns.put(state, ticks);
    }

    /** Bộ não lựa chọn đòn theo vị trí tương đối & túi xoay vòng không lặp (dùng hết toàn bộ chiêu rồi mới bắt đầu vòng mới ngẫu nhiên). */
    private void decideNextCombatAction(ServerLevel level, LivingEntity target) {
        Vec3 toTarget = target.position().subtract(this.position());
        double dist = Math.hypot(toTarget.x, toTarget.z);
        Vec3 fwd = getForwardHoriz();
        Vec3 toHoriz = dist > 1e-4 ? new Vec3(toTarget.x / dist, 0.0, toTarget.z / dist) : fwd;
        double dot = fwd.x * toHoriz.x + fwd.z * toHoriz.z;
        double absCross = Math.abs(fwd.x * toHoriz.z - fwd.z * toHoriz.x);

        // 1. Ưu tiên Kỹ Năng Phép Nguyên Tố khi đủ nhịp 8.0s (160 ticks) — dùng hết đủ 8 chiêu không lặp, hết vòng tự xáo ngẫu nhiên!
        if (this.magicIntervalTicks <= 0) {
            SkillState chosenMagic = pickNextMagicSkill(dist);
            if (chosenMagic != SkillState.IDLE) {
                faceTargetImmediate(target);
                dispatchAction(level, chosenMagic, target);
                this.magicIntervalTicks = MAGIC_SKILL_INTERVAL_TICKS; // Đúng 8.0s (160 ticks) giữa các skill phép
                this.meleeIntervalTicks = Math.max(this.meleeIntervalTicks, 36);
                return;
            }
        }

        // 2. 6 Đòn Đánh Thường Vật Lý Cận Chiến — giãn nhịp 3.0s (60 ticks) + xoay vòng đủ 6 đòn không lặp!
        if (this.meleeIntervalTicks <= 0 && dist <= 11.0) {
            SkillState chosenMelee = pickNextMeleeSkill(dist, dot, absCross);
            if (chosenMelee != SkillState.IDLE) {
                if (chosenMelee != SkillState.GALE_TAIL_WHIP) {
                    faceTargetImmediate(target);
                }
                dispatchAction(level, chosenMelee, target);
                this.meleeIntervalTicks = MELEE_ATTACK_INTERVAL_TICKS; // Đúng 3.0s (60 ticks) giữa các đòn vật lý
            }
        }
    }

    private void shuffleList(List<SkillState> list) {
        for (int i = list.size() - 1; i > 0; i--) {
            int j = this.random.nextInt(i + 1);
            SkillState tmp = list.get(i);
            list.set(i, list.get(j));
            list.set(j, tmp);
        }
    }

    private SkillState pickFromCycleBag(List<SkillState> bag, Set<SkillState> usedInCycle,
                                        SkillState[] fullPool, List<SkillState> eligibleNow,
                                        SkillState lastUsed, @Nullable SkillState preferred) {
        if (eligibleNow.isEmpty()) return SkillState.IDLE;

        // Bổ sung kỹ năng chưa dùng vào túi nếu thiếu
        for (SkillState s : fullPool) {
            if (!usedInCycle.contains(s) && !bag.contains(s)) {
                bag.add(this.random.nextInt(bag.size() + 1), s);
            }
        }

        // Ưu tiên đòn hợp vị trí nếu nó vẫn còn trong túi chưa dùng của vòng hiện tại
        if (preferred != null && bag.contains(preferred) && eligibleNow.contains(preferred)) {
            return preferred;
        }

        // Lấy chiêu đầu tiên trong túi đã xáo mà đang hợp tầm/điều kiện
        for (SkillState s : bag) {
            if (eligibleNow.contains(s)) {
                return s;
            }
        }

        // Đã dùng hết toàn bộ chiêu hợp lệ trong vòng hiện tại -> mở vòng lặp mới với thứ tự ngẫu nhiên!
        usedInCycle.clear();
        bag.clear();
        Collections.addAll(bag, fullPool);
        shuffleList(bag);

        if (preferred != null && eligibleNow.contains(preferred) && (preferred != lastUsed || eligibleNow.size() <= 1)) {
            return preferred;
        }
        // Tránh lặp liền kề đúng chiêu cuối của vòng trước khi có > 1 chiêu hợp lệ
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
        return SkillState.IDLE;
    }

    private SkillState pickNextMagicSkill(double dist) {
        List<SkillState> eligible = new ArrayList<>();
        if (dist <= 26.0) eligible.add(SkillState.WIND_CUTTER);
        if (dist <= 22.0) eligible.add(SkillState.HELLFIRE_ROAR);
        if (dist <= 16.0) eligible.add(SkillState.GLACIAL_PRISON);
        if (dist <= 30.0) eligible.add(SkillState.THUNDERBOLT_JUDGMENT);
        if (dist <= 19.0) eligible.add(SkillState.EARTH_SPIRE_SURGE);
        if (dist <= 16.0) eligible.add(SkillState.AQUA_VORTEX);
        if (dist <= 26.0) eligible.add(SkillState.SACRED_SANCTUARY);
        if (dist <= 18.0) eligible.add(SkillState.SOVEREIGN_ROAR);

        return pickFromCycleBag(this.remainingMagicSkills, this.usedMagicInCycle,
                ALL_MAGIC_SKILLS, eligible, this.lastMagicSkill, null);
    }

    private SkillState pickNextMeleeSkill(double dist, double dot, double absCross) {
        List<SkillState> eligible = new ArrayList<>();
        if (dist <= 7.2) eligible.add(SkillState.CLAW_SWIPE);
        if (dist <= 7.4) eligible.add(SkillState.TWIN_FANG_CLAW);
        if (dist <= 8.5) eligible.add(SkillState.CRUSHING_JAW_LUNGE);
        if (dist <= 6.8) eligible.add(SkillState.SPIKED_SHOULDER_RAM);
        if (dist <= 8.8) eligible.add(SkillState.GALE_TAIL_WHIP);
        if (dist <= 11.0) eligible.add(SkillState.APEX_POUNCE);

        SkillState preferred = null;
        if (dot < -0.15 && dist <= 8.8) {
            preferred = SkillState.GALE_TAIL_WHIP;
        } else if (dist <= 5.2 && absCross > 0.52) {
            preferred = SkillState.SPIKED_SHOULDER_RAM;
        } else if (dist >= 6.0 && dist <= 11.0) {
            preferred = SkillState.APEX_POUNCE;
        }

        return pickFromCycleBag(this.remainingMeleeSkills, this.usedMeleeInCycle,
                ALL_MELEE_SKILLS, eligible, this.lastMeleeSkill, preferred);
    }

    private void dispatchAction(ServerLevel level, SkillState state, LivingEntity target) {
        switch (state) {
            case CLAW_SWIPE -> performClawSwipe(level, target);
            case TWIN_FANG_CLAW -> performTwinFangClaw(level, target);
            case CRUSHING_JAW_LUNGE -> performCrushingJawLunge(level, target);
            case SPIKED_SHOULDER_RAM -> performSpikedShoulderRam(level, target);
            case GALE_TAIL_WHIP -> performGaleTailWhip(level, target);
            case APEX_POUNCE -> performApexPounce(level, target);
            case WIND_CUTTER -> performWindCutter(level, target);
            case HELLFIRE_ROAR -> performHellfireRoar(level, target);
            case GLACIAL_PRISON -> performGlacialPrison(level, target);
            case THUNDERBOLT_JUDGMENT -> performThunderboltJudgment(level, target);
            case EARTH_SPIRE_SURGE -> performEarthSpireSurge(level, target);
            case AQUA_VORTEX -> performAquaVortex(level, target);
            case SACRED_SANCTUARY -> performSacredSanctuary(level, target);
            case SOVEREIGN_ROAR -> performSovereignRoar(level);
            default -> {}
        }
    }

    // =========================================================================
    // II. 6 ĐÒN ĐÁNH THƯỜNG CẬN CHIẾN (KHÔNG KHÓI BỤI — CHỈ VỆT CHÉM MẢNH)
    // =========================================================================

    /** 1. Thần Lang Trảo (Fenrir Claw Swipe): 0–6b, 3 vệt cào mảnh trắng xanh, đẩy lùi nhẹ. */
    private void performClawSwipe(ServerLevel level, LivingEntity target) {
        beginAction(SkillState.CLAW_SWIPE, 13);
        setCooldown(SkillState.CLAW_SWIPE, 28);
        this.getNavigation().stop();
        level.playSound(null, this.blockPosition(), SoundEvents.WOLF_GROWL, SoundSource.HOSTILE, 1.8f, 0.72f);

        scheduleAction(7, null, () -> {
            if (!this.isAlive()) return;
            if (target != null && target.isAlive()) faceTargetImmediate(target);
            Vec3 fwd = horizontalAimToward(target, getForwardHoriz());
            Vec3 hitOrigin = this.position().add(fwd.scale(2.8)).add(0, 1.8, 0);
            ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_CLAW_SWIPE, hitOrigin, fwd, 6.4f, 0);
            level.playSound(null, this.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.0f, 1.15f);
            damageTargetsInArc(level, this.position(), fwd, 7.6, 130.0, 21.0f, 0.65, 0.22, false, false);
        });
    }

    /** 2. Liên Hoàn Song Trảo (Twin Fang Claw): vả ngang trái (0.25s) -> vả chéo phải (0.45s), chữ X màu bạc. */
    private void performTwinFangClaw(ServerLevel level, LivingEntity target) {
        beginAction(SkillState.TWIN_FANG_CLAW, 17);
        setCooldown(SkillState.TWIN_FANG_CLAW, 38);
        this.getNavigation().stop();
        level.playSound(null, this.blockPosition(), SoundEvents.WOLF_GROWL, SoundSource.HOSTILE, 1.8f, 0.80f);

        // Nhịp 1 (5t = 0.25s): Vả ngang trái -> phải (aim trực tiếp mục tiêu!)
        scheduleAction(5, null, () -> {
            if (!this.isAlive()) return;
            if (target != null && target.isAlive()) faceTargetImmediate(target);
            Vec3 fwd = horizontalAimToward(target, getForwardHoriz());
            Vec3 origin = this.position().add(fwd.scale(2.6)).add(0, 1.9, 0);
            ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_TWIN_FANG_X, origin, fwd, 6.6f, 0);
            level.playSound(null, this.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.0f, 1.25f);
            damageTargetsInArc(level, this.position(), fwd, 7.5, 130.0, 16.0f, 0.45, 0.14, false, false);
        });
        // Nhịp 2 (9t = 0.45s): Vả chéo phải từ trên xuống (xóa i-frame nhịp 1 để đòn 2 luôn nhận đủ dame!)
        scheduleAction(9, null, () -> {
            if (!this.isAlive()) return;
            if (target != null && target.isAlive()) faceTargetImmediate(target);
            Vec3 fwd = horizontalAimToward(target, getForwardHoriz());
            Vec3 origin = this.position().add(fwd.scale(2.8)).add(0, 2.0, 0);
            ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_TWIN_FANG_X, origin, fwd, 7.0f, 1);
            level.playSound(null, this.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.2f, 0.92f);
            damageTargetsInArc(level, this.position(), fwd, 7.8, 125.0, 19.0f, 0.72, 0.26, false, true);
        });
    }

    /** 3. Toái Cốt Phệ (Crushing Jaw Lunge): 3–8b, lao thẳng ngang tầm ngực, ngoạm & giật ngang, sát thương cao xuyên giáp! */
    private void performCrushingJawLunge(ServerLevel level, LivingEntity target) {
        beginAction(SkillState.CRUSHING_JAW_LUNGE, 18);
        setCooldown(SkillState.CRUSHING_JAW_LUNGE, 46);
        this.getNavigation().stop();
        level.playSound(null, this.blockPosition(), SoundEvents.WOLF_GROWL, SoundSource.HOSTILE, 2.0f, 0.56f);

        // 0.20s (4t): Lao thẳng tới trước vừa đủ tầm tiếp cận (không lao vọt qua lưng mục tiêu!)
        scheduleAction(4, null, () -> {
            if (!this.isAlive()) return;
            if (target != null && target.isAlive()) faceTargetImmediate(target);
            Vec3 fwd = horizontalAimToward(target, getForwardHoriz());
            double dist = (target != null && target.isAlive())
                    ? Math.hypot(target.getX() - this.getX(), target.getZ() - this.getZ()) : 5.5;
            double dashSpd = Mth.clamp((dist - 1.5) * 0.24, 0.45, 1.38);
            this.setDeltaMovement(fwd.x * dashSpd, 0.14, fwd.z * dashSpd);
            this.hurtMarked = true;
        });

        // 0.40s (8t): Ngoạm chặt & giật mạnh ngang — aim thẳng vào mục tiêu + lan gọn xung quanh mõm!
        scheduleAction(8, null, () -> {
            if (!this.isAlive()) return;
            if (target != null && target.isAlive()) faceTargetImmediate(target);
            Vec3 fwd = horizontalAimToward(target, getForwardHoriz());
            double biteDist = 3.8;
            if (target != null && target.isAlive()) {
                double td = Math.hypot(target.getX() - this.getX(), target.getZ() - this.getZ());
                biteDist = Mth.clamp(td, 0.6, 5.2);
            }
            Vec3 bitePos = this.position().add(fwd.scale(biteDist)).add(0, 1.5, 0);
            ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_CRUSHING_JAW, bitePos, fwd, 5.0f, 0);
            level.playSound(null, this.blockPosition(), SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.HOSTILE, 2.2f, 0.62f);

            Vec3 right = new Vec3(-fwd.z, 0.0, fwd.x);
            AABB box = new AABB(bitePos.x - 4.6, this.getY() - 2.5, bitePos.z - 4.6,
                    bitePos.x + 4.6, this.getY() + 4.5, bitePos.z + 4.6);
            LivingEntity primary = findClosestTargetInBox(level, bitePos, 4.6);
            for (LivingEntity victim : getHostileTargets(level, box)) {
                if (Math.hypot(victim.getX() - bitePos.x, victim.getZ() - bitePos.z) > 4.6) continue;
                boolean isMain = (victim == primary || victim == target);
                this.crushingJawPierceActive = isMain;
                try {
                    victim.hurt(this.damageSources().mobAttack(this), isMain ? 32.0f : 24.0f);
                } finally {
                    this.crushingJawPierceActive = false;
                }
                victim.setDeltaMovement(victim.getDeltaMovement().add(right.x * 1.15 + fwd.x * 0.45, 0.36, right.z * 1.15 + fwd.z * 0.45));
                victim.hurtMarked = true;
            }
        });
    }

    /** 4. Bờm Gai Xung Kích (Spiked Shoulder Ram): húc ngang sườn bằng bờm gai, hất văng ngang & gây Chảy Máu! */
    private void performSpikedShoulderRam(ServerLevel level, LivingEntity target) {
        beginAction(SkillState.SPIKED_SHOULDER_RAM, 17);
        setCooldown(SkillState.SPIKED_SHOULDER_RAM, 44);
        this.getNavigation().stop();
        level.playSound(null, this.blockPosition(), SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 1.8f, 0.85f);

        scheduleAction(6, null, () -> {
            if (!this.isAlive()) return;
            if (target != null && target.isAlive()) faceTargetImmediate(target);
            Vec3 dir = horizontalAimToward(target, getForwardHoriz());
            double dist = (target != null && target.isAlive())
                    ? Math.hypot(target.getX() - this.getX(), target.getZ() - this.getZ()) : 4.5;
            double ramSpd = Mth.clamp(dist * 0.22, 0.50, 1.18);
            this.setDeltaMovement(dir.x * ramSpd, 0.14, dir.z * ramSpd);
            this.hurtMarked = true;
        });

        scheduleAction(9, null, () -> {
            if (!this.isAlive()) return;
            if (target != null && target.isAlive()) faceTargetImmediate(target);
            Vec3 fwd = horizontalAimToward(target, getForwardHoriz());
            Vec3 sideCenter = this.position().add(fwd.scale(1.4)).add(0, 1.6, 0);
            ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_SHOULDER_RAM, sideCenter, fwd, 6.0f, 0);
            level.playSound(null, this.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.HOSTILE, 2.0f, 0.72f);

            AABB box = new AABB(sideCenter.x - 5.2, this.getY() - 2.0, sideCenter.z - 5.2,
                    sideCenter.x + 5.2, this.getY() + 4.5, sideCenter.z + 5.2);
            for (LivingEntity victim : getHostileTargets(level, box)) {
                double d = Math.hypot(victim.getX() - sideCenter.x, victim.getZ() - sideCenter.z);
                if (d > 5.2) continue;
                victim.hurt(this.damageSources().mobAttack(this), 24.0f);
                victim.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 100, 1, false, true, true));
                Vec3 away = victim.position().subtract(this.position());
                double h = Math.max(0.1, Math.hypot(away.x, away.z));
                victim.setDeltaMovement((away.x / h) * 1.45, 0.42, (away.z / h) * 1.45);
                victim.hurtMarked = true;
            }
        });
    }

    /** 5. Cuồng Phong Vĩ Trảm (Gale Tail Whip): xoay 180° vung đuôi quét bán nguyệt sát đất, quét ngã diện rộng! */
    private void performGaleTailWhip(ServerLevel level, @Nullable LivingEntity target) {
        beginAction(SkillState.GALE_TAIL_WHIP, 18);
        setCooldown(SkillState.GALE_TAIL_WHIP, 42);
        this.getNavigation().stop();
        level.playSound(null, this.blockPosition(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.HOSTILE, 1.6f, 0.90f);

        scheduleAction(9, null, () -> {
            if (!this.isAlive()) return;
            Vec3 sweepDir = horizontalAimToward(target, getForwardHoriz().scale(-1.0));
            ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_GALE_TAIL_WHIP,
                    this.position().add(0, 0.65, 0), sweepDir, 8.8f, 0);
            level.playSound(null, this.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.3f, 0.65f);

            // Quét diện rộng 360° bán kính 9.0b sát mặt đất (gây lan mọi mục tiêu xung quanh!)
            AABB box = this.getBoundingBox().inflate(9.0, 2.5, 9.0);
            for (LivingEntity victim : getHostileTargets(level, box)) {
                double d = Math.hypot(victim.getX() - this.getX(), victim.getZ() - this.getZ());
                if (d <= 9.0) {
                    victim.hurt(this.damageSources().mobAttack(this), 25.0f);
                    victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2, false, true, true));
                    Vec3 away = victim.position().subtract(this.position());
                    double h = Math.max(0.1, Math.hypot(away.x, away.z));
                    victim.setDeltaMovement((away.x / h) * 1.35, 0.52, (away.z / h) * 1.35);
                    victim.hurtMarked = true;
                }
            }
        });
    }

    /** 6. Thiên Lang Phi Phác (Apex Pounce): khuỵu 0.25s, bật nhảy vồ 8 blocks, đáp đất sóng chấn động trắng nhạt! */
    private void performApexPounce(ServerLevel level, LivingEntity target) {
        beginAction(SkillState.APEX_POUNCE, 23);
        setCooldown(SkillState.APEX_POUNCE, 56);
        this.getNavigation().stop();
        level.playSound(null, this.blockPosition(), SoundEvents.WOLF_GROWL, SoundSource.HOSTILE, 2.0f, 0.60f);

        // 0.25s (5t): Bật nhảy vồ thẳng tới mục tiêu (~8 blocks)
        scheduleAction(5, null, () -> {
            if (!this.isAlive()) return;
            Vec3 toT = target != null && target.isAlive() ? target.position().subtract(this.position()) : getForwardHoriz().scale(8.0);
            Vec3 horiz = new Vec3(toT.x, 0.0, toT.z);
            double dist = Mth.clamp(horiz.length(), 2.0, 10.5);
            Vec3 dir = horiz.lengthSqr() > 1e-4 ? horiz.normalize() : getForwardHoriz();
            if (target != null && target.isAlive()) faceTargetImmediate(target);
            double speed = dist * 0.20;
            this.setDeltaMovement(dir.x * speed, 0.72, dir.z * speed);
            this.hurtMarked = true;
            level.playSound(null, this.blockPosition(), SoundEvents.BREEZE_JUMP, SoundSource.HOSTILE, 2.0f, 0.75f);
        });

        // 0.70s (14t): Đáp đất đè hai chân trước hướng chuẩn mục tiêu -> vòng sóng xung kích lan diện rộng!
        scheduleAction(14, null, () -> {
            if (!this.isAlive()) return;
            if (target != null && target.isAlive()) faceTargetImmediate(target);
            Vec3 fwd = horizontalAimToward(target, getForwardHoriz());
            double landDist = 2.2;
            if (target != null && target.isAlive()) {
                double td = Math.hypot(target.getX() - this.getX(), target.getZ() - this.getZ());
                landDist = Mth.clamp(td, 0.0, 4.0);
            }
            Vec3 landPos = this.position().add(fwd.scale(landDist));
            ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_APEX_POUNCE_LAND,
                    landPos.add(0, 0.2, 0), fwd, 7.2f, 0);
            ModNetworking.sendShakeNearby(level, landPos, 32.0, 1.6f, 12);
            level.playSound(null, BlockPos.containing(landPos), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.6f, 0.82f);

            AABB box = new AABB(landPos.x - 7.2, landPos.y - 2.5, landPos.z - 7.2,
                    landPos.x + 7.2, landPos.y + 4.5, landPos.z + 7.2);
            for (LivingEntity victim : getHostileTargets(level, box)) {
                if (Math.hypot(victim.getX() - landPos.x, victim.getZ() - landPos.z) <= 7.2) {
                    victim.hurt(this.damageSources().mobAttack(this), 28.0f);
                    Vec3 away = victim.position().subtract(landPos);
                    double h = Math.max(0.1, Math.hypot(away.x, away.z));
                    victim.setDeltaMovement((away.x / h) * 0.95, 0.45, (away.z / h) * 0.95);
                    victim.hurtMarked = true;
                }
            }
        });
    }

    // =========================================================================
    // III. BỘ 8 KỸ NĂNG ĐẶC BIỆT ĐA NGUYÊN TỐ (FAIRY TAIL 2D MAGIC CIRCLES)
    // =========================================================================

    /** Skill 1: Phong Nhận Trảm (Wind Cutter — Phong Hệ): vòng phép xanh ngọc + 3 lưỡi liềm gió xuyên 25 blocks! */
    private void performWindCutter(ServerLevel level, LivingEntity target) {
        beginAction(SkillState.WIND_CUTTER, 19);
        setCooldown(SkillState.WIND_CUTTER, 95);
        this.getNavigation().stop();
        level.playSound(null, this.blockPosition(), SoundEvents.BREEZE_INHALE, SoundSource.HOSTILE, 2.0f, 1.10f);

        // 0.30s (6t): Trước chân phải lóe lên 1 vòng phép 2D xanh ngọc kiểu Fairy Tail
        scheduleAction(6, null, () -> {
            if (!this.isAlive()) return;
            if (target.isAlive()) faceTargetImmediate(target);
            Vec3 fwd = getForwardHoriz();
            Vec3 circlePos = getRightPawWorldPos().add(fwd.scale(1.6));
            ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_WIND_CUTTER_CIRCLE,
                    circlePos, fwd, 3.2f, 0);
        });

        // 0.55s (11t): Phóng 3 lưỡi liềm gió mỏng xanh bạc bay vút 25 blocks, xuyên mọi mục tiêu!
        scheduleAction(11, null, () -> {
            if (!this.isAlive()) return;
            if (target.isAlive()) faceTargetImmediate(target);
            Vec3 origin = getRightPawWorldPos().add(0, 0.4, 0);
            Vec3 baseAim = target.isAlive()
                    ? target.position().add(0, 1.0, 0).subtract(origin).normalize()
                    : getForwardHoriz();
            double[] spreadDeg = {-11.0, 0.0, +11.0};
            for (int i = 0; i < 3; i++) {
                double rad = Math.toRadians(spreadDeg[i]);
                double cos = Math.cos(rad), sin = Math.sin(rad);
                Vec3 dir = new Vec3(
                        baseAim.x * cos - baseAim.z * sin,
                        Mth.clamp(baseAim.y, -0.25, 0.25),
                        baseAim.x * sin + baseAim.z * cos
                ).normalize();
                this.activeWindBlades.add(new ActiveWindCrescent(origin, dir, 25.0, 28.0f));
                ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_WIND_CUTTER_BLADE,
                        origin, dir, 25.0f, i);
            }
            level.playSound(null, this.blockPosition(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.HOSTILE, 2.3f, 1.25f);
            level.playSound(null, this.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.2f, 1.35f);
        });
    }

    /** Skill 2: Hỏa Ngục Bộc Phá (Hellfire Roar — Hỏa Hệ): 2 vòng phép đỏ cam + luồng lửa UV-Scrolling 22b + lửa mặt cỏ! */
    private void performHellfireRoar(ServerLevel level, LivingEntity target) {
        beginAction(SkillState.HELLFIRE_ROAR, 40);
        setCooldown(SkillState.HELLFIRE_ROAR, 130);
        this.getNavigation().stop();
        level.playSound(null, this.blockPosition(), SoundEvents.BLAZE_AMBIENT, SoundSource.HOSTILE, 2.2f, 0.68f);

        final Vec3 baseFwd = target.isAlive()
                ? new Vec3(target.getX() - this.getX(), 0, target.getZ() - this.getZ()).normalize()
                : getForwardHoriz();

        // 0.20s (4t): 2 vòng phép 2D đỏ cam xoay ngược chiều trước mõm
        scheduleAction(4, null, () -> {
            if (!this.isAlive()) return;
            Vec3 muzzle = getMouthWorldPos().add(baseFwd.scale(1.4));
            ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_HELLFIRE_CIRCLES,
                    muzzle, baseFwd, 3.4f, 0);
            level.playSound(null, this.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 2.2f, 0.72f);
        });

        // 0.45s–1.65s (9t..33t): Phụt luồng lửa xanh/đỏ UV-Scrolling dài 22 blocks quét ngang trước mặt + đốt cháy mặt cỏ!
        for (int t = 9; t <= 33; t += 2) {
            final int currT = t;
            scheduleAction(currT, null, () -> {
                if (!this.isAlive()) return;
                float prog = (currT - 9) / 24.0f;
                double sweepRad = Math.toRadians(Mth.lerp(prog, -24.0f, +24.0f));
                double cos = Math.cos(sweepRad), sin = Math.sin(sweepRad);
                Vec3 sweepDir = new Vec3(
                        baseFwd.x * cos - baseFwd.z * sin,
                        -0.11,
                        baseFwd.x * sin + baseFwd.z * cos
                ).normalize();

                Vec3 muzzle = getMouthWorldPos().add(sweepDir.scale(0.8));
                ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_HELLFIRE_STREAM,
                        muzzle, sweepDir, 22.0f, currT == 9 ? 1 : 0);

                if ((currT - 9) % 4 == 0) {
                    level.playSound(null, this.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.5f, 0.78f);
                    // Sát thương dọc luồng lửa 22 blocks (rộng 2.6b)
                    Set<UUID> hitNow = new HashSet<>();
                    for (double d = 2.0; d <= 22.0; d += 2.2) {
                        Vec3 pt = muzzle.add(sweepDir.scale(d));
                        AABB box = new AABB(pt.x - 2.6, pt.y - 2.5, pt.z - 2.6, pt.x + 2.6, pt.y + 2.8, pt.z + 2.6);
                        for (LivingEntity victim : getHostileTargets(level, box)) {
                            if (hitNow.add(victim.getUUID())) {
                                KatanaCombatHandler.runUnparryableMagic(() ->
                                        victim.hurt(this.damageSources().mobAttack(this), 13.0f));
                                victim.igniteForSeconds(5);
                            }
                        }
                    }
                    // Để lại ngọn lửa cháy thực tế trên mặt cỏ (tự dập sau 6s tránh phá công trình!)
                    for (double d = 5.0; d <= 20.0; d += 4.5) {
                        Vec3 groundPt = muzzle.add(sweepDir.scale(d));
                        igniteGroundCluster(level, BlockPos.containing(groundPt), 1, 120);
                    }
                }
            });
        }
    }

    /** Skill 3: Băng Ngục Trận (Glacial Fang Prison — Băng Hệ): đại ma pháp trận r=10b + cột băng + đóng băng Slowness V 3s! */
    private void performGlacialPrison(ServerLevel level, LivingEntity target) {
        beginAction(SkillState.GLACIAL_PRISON, 24);
        setCooldown(SkillState.GLACIAL_PRISON, 125);
        this.getNavigation().stop();
        level.playSound(null, this.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.6f, 0.55f);

        final Vec3 prisonCenter = target.isAlive() && target.distanceToSqr(this) <= 16.0 * 16.0
                ? target.position()
                : this.position().add(getForwardHoriz().scale(5.0));

        // 0.70s (14t): Dậm mạnh chân trước phải xuống đất -> bung đại ma pháp trận băng 2D r=10b!
        scheduleAction(14, null, () -> {
            if (!this.isAlive()) return;
            int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(prisonCenter.x), Mth.floor(prisonCenter.z));
            Vec3 groundCenter = new Vec3(prisonCenter.x, gy, prisonCenter.z);
            ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_GLACIAL_CIRCLE,
                    groundCenter, Vec3.ZERO, 10.0f, 0);
            ModNetworking.sendShakeNearby(level, groundCenter, 34.0, 1.5f, 12);
            level.playSound(null, BlockPos.containing(groundCenter), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.HOSTILE, 2.2f, 0.65f);
            level.playSound(null, BlockPos.containing(groundCenter), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 2.0f, 0.85f);

            // Sau 4 tick (0.20s): các cột băng nhọn sắc sảo trồi lên đâm xuyên & đóng băng 3s!
            scheduleAction(4, null, () -> {
                if (!this.isAlive()) return;
                level.playSound(null, BlockPos.containing(groundCenter), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2.4f, 0.78f);
                // 14 cột băng 3D phân bố đồng đều trên ma pháp trận r=10b
                for (int i = 0; i < 14; i++) {
                    double ang = (Math.PI * 2.0 * i) / 14.0 + (i % 2) * 0.25;
                    double r = (i < 5) ? (2.2 + (i % 2) * 1.4) : (6.2 + (i % 3) * 1.35);
                    double sx = groundCenter.x + Math.cos(ang) * r;
                    double sz = groundCenter.z + Math.sin(ang) * r;
                    int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(sx), Mth.floor(sz));
                    float height = 4.6f + (i % 3) * 1.3f;
                    ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_GLACIAL_SPIRE,
                            new Vec3(sx, sy, sz), new Vec3(Math.cos(ang) * 0.14, 1.0, Math.sin(ang) * 0.14), height, i);
                }

                AABB box = new AABB(groundCenter.x - 10.2, groundCenter.y - 3.0, groundCenter.z - 10.2,
                        groundCenter.x + 10.2, groundCenter.y + 6.0, groundCenter.z + 10.2);
                for (LivingEntity victim : getHostileTargets(level, box)) {
                    double dx = victim.getX() - groundCenter.x;
                    double dz = victim.getZ() - groundCenter.z;
                    if (dx * dx + dz * dz <= 10.2 * 10.2) {
                        KatanaCombatHandler.runUnparryableMagic(() ->
                                victim.hurt(this.damageSources().mobAttack(this), 32.0f));
                        // Đóng băng (Slowness V = amplifier 4) trong 3 giây (60 ticks) + hiệu ứng tuyết băng!
                        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 4, false, true, true));
                        victim.setTicksFrozen(Math.max(victim.getTicksFrozen(), 180));
                        victim.setDeltaMovement(0.0, 0.42, 0.0);
                        victim.hurtMarked = true;
                    }
                }
            });
        });
    }

    /** Skill 4: Lôi Đình Thiên Phạt (Thunderbolt Judgment — Lôi Hệ): hú trời -45°, 5 vòng phép vàng tím + 5 tia sét chuẩn! */
    private void performThunderboltJudgment(ServerLevel level, LivingEntity target) {
        beginAction(SkillState.THUNDERBOLT_JUDGMENT, 29);
        setCooldown(SkillState.THUNDERBOLT_JUDGMENT, 135);
        this.getNavigation().stop();
        level.playSound(null, this.blockPosition(), SoundEvents.WOLF_HOWL, SoundSource.HOSTILE, 2.5f, 0.54f);

        // 0.40s (8t): Trên trời hiện 5 vòng phép 2D màu vàng tím phía trên mục tiêu
        scheduleAction(8, null, () -> {
            if (!this.isAlive()) return;
            Vec3 center = target.isAlive() ? target.position() : this.position().add(getForwardHoriz().scale(10.0));
            Vec3[] strikePoints = new Vec3[5];
            for (int i = 0; i < 5; i++) {
                double ang = (Math.PI * 2.0 * i) / 4.0 + this.random.nextDouble() * 0.5;
                double r = (i == 0) ? 0.0 : (3.6 + this.random.nextDouble() * 2.6);
                double px = center.x + Math.cos(ang) * r;
                double pz = center.z + Math.sin(ang) * r;
                int py = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(px), Mth.floor(pz));
                strikePoints[i] = new Vec3(px, py, pz);
                ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_THUNDER_SKY_CIRCLE,
                        new Vec3(px, py + 13.5, pz), Vec3.ZERO, 2.8f, i);
            }
            level.playSound(null, BlockPos.containing(center), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 1.5f, 1.35f);

            // 5 tia sét anime sắc nét giáng lần lượt (16t, 18t, 20t, 22t, 24t -> delay +8,+10,+12,+14,+16)
            for (int i = 0; i < 5; i++) {
                final int idx = i;
                final Vec3 ground = strikePoints[i];
                scheduleAction(8 + idx * 2, null, () -> {
                    if (!this.isAlive()) return;
                    ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_THUNDER_BOLT,
                            ground, new Vec3(0, 13.5, 0), 3.2f, idx);
                    level.playSound(null, BlockPos.containing(ground), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 1.9f, 1.05f + idx * 0.06f);
                    ModNetworking.sendShakeNearby(level, ground, 28.0, 1.15f, 8);

                    // Sát thương chuẩn (bỏ qua giáp thường qua indirectMagic) + Tê liệt 2s!
                    AABB box = new AABB(ground.x - 3.2, ground.y - 2.0, ground.z - 3.2,
                            ground.x + 3.2, ground.y + 5.0, ground.z + 3.2);
                    for (LivingEntity victim : getHostileTargets(level, box)) {
                        double dx = victim.getX() - ground.x;
                        double dz = victim.getZ() - ground.z;
                        if (dx * dx + dz * dz <= 3.3 * 3.3) {
                            KatanaCombatHandler.runUnparryableMagic(() ->
                                    victim.hurt(this.damageSources().indirectMagic(this, this), 7.5f));
                            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3, false, true, true));
                            victim.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 40, 2, false, true, true));
                            victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 1, false, true, true));
                        }
                    }
                });
            }
        });
    }

    /** Skill 5: Địa Chấn Thạch Thương (Earth Spire Surge — Thổ Hệ): húc đất, đường thẳng 18b trồi mũi đá hất tung! */
    private void performEarthSpireSurge(ServerLevel level, LivingEntity target) {
        beginAction(SkillState.EARTH_SPIRE_SURGE, 23);
        setCooldown(SkillState.EARTH_SPIRE_SURGE, 115);
        this.getNavigation().stop();
        level.playSound(null, this.blockPosition(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.HOSTILE, 2.0f, 0.58f);

        // 0.55s (11t): Húc đầu & bờm gai xuống đất -> phóng đường sóng lực 18 blocks với 8 cụm mũi nhọn đá!
        scheduleAction(11, null, () -> {
            if (!this.isAlive()) return;
            if (target.isAlive()) faceTargetImmediate(target);
            Vec3 dir = getForwardHoriz();
            Vec3 start = this.position().add(dir.scale(2.8));
            level.playSound(null, this.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.8f, 0.62f);
            ModNetworking.sendShakeNearby(level, start, 36.0, 1.8f, 14);

            final Set<UUID> alreadyHit = new HashSet<>();
            for (int step = 0; step < 8; step++) {
                final int idx = step;
                final double dist = step * 2.25;
                scheduleAction(step, null, () -> {
                    if (!this.isAlive()) return;
                    double sx = start.x + dir.x * dist;
                    double sz = start.z + dir.z * dist;
                    int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(sx), Mth.floor(sz));
                    Vec3 spirePos = new Vec3(sx, sy, sz);
                    float spireHeight = 4.2f + (idx % 3) * 1.15f;
                    ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_EARTH_SPIRE,
                            spirePos, dir, spireHeight, idx);
                    if (idx % 2 == 0) {
                        level.playSound(null, BlockPos.containing(spirePos), SoundEvents.BASALT_BREAK, SoundSource.HOSTILE, 2.0f, 0.65f);
                    }

                    AABB box = new AABB(sx - 2.6, sy - 2.0, sz - 2.6, sx + 2.6, sy + 5.0, sz + 2.6);
                    for (LivingEntity victim : getHostileTargets(level, box)) {
                        if (alreadyHit.add(victim.getUUID())) {
                            KatanaCombatHandler.runUnparryableMagic(() ->
                                    victim.hurt(this.damageSources().mobAttack(this), 29.0f));
                            // Hất tung toàn bộ kẻ địch lên không trung!
                            victim.setDeltaMovement(dir.x * 0.45, 1.12, dir.z * 0.45);
                            victim.hurtMarked = true;
                        }
                    }
                });
            }
        });
    }

    /** Skill 6: Thủy Toàn Oa (Aqua Vortex — Thủy Hệ): xoay 360°, vòng phép xanh biển + cột lốc nước hút & quăng lên trời! */
    private void performAquaVortex(ServerLevel level, LivingEntity target) {
        beginAction(SkillState.AQUA_VORTEX, 25);
        setCooldown(SkillState.AQUA_VORTEX, 130);
        this.getNavigation().stop();
        level.playSound(null, this.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.HOSTILE, 2.0f, 0.78f);

        scheduleAction(10, null, () -> {
            if (!this.isAlive()) return;
            Vec3 vortexPos = target.isAlive() && target.distanceToSqr(this) <= 16.0 * 16.0
                    ? target.position()
                    : this.position().add(getForwardHoriz().scale(5.5));
            int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(vortexPos.x), Mth.floor(vortexPos.z));
            Vec3 groundPos = new Vec3(vortexPos.x, gy, vortexPos.z);

            this.activeAquaVortices.add(new ActiveAquaVortex(groundPos, 56, 11.0f));
            ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_AQUA_VORTEX,
                    groundPos, Vec3.ZERO, 7.5f, 56);
            level.playSound(null, BlockPos.containing(groundPos), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.HOSTILE, 2.2f, 0.72f);
        });
    }

    /** Skill 7: Thần Thánh Tịnh Hóa (Sacred Sanctuary Beam — Thần Thánh): vòng phép vàng kim + tia sáng x2 Undead/Ác ma + hồi máu! */
    private void performSacredSanctuary(ServerLevel level, LivingEntity target) {
        beginAction(SkillState.SACRED_SANCTUARY, 33);
        setCooldown(SkillState.SACRED_SANCTUARY, 155);
        this.getNavigation().stop();
        level.playSound(null, this.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2.2f, 1.18f);

        // 0.20s (4t): Vòng phép 2D lớn vàng kim trước ngực
        scheduleAction(4, null, () -> {
            if (!this.isAlive()) return;
            if (target.isAlive()) faceTargetImmediate(target);
            Vec3 fwd = getForwardHoriz();
            Vec3 chestPos = getChestWorldPos().add(fwd.scale(1.8));
            ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_SANCTUARY_CIRCLE,
                    chestPos, fwd, 4.4f, 0);
        });

        // 0.55s–1.30s (11t..26t): Phóng chùm tia sáng Thần Thánh xuyên thẳng 26 blocks + hồi máu Fel!
        scheduleAction(11, null, () -> {
            if (!this.isAlive()) return;
            // Hồi phục một phần máu cơ bản cho Fel ngay khi phóng thánh quang
            this.heal(60.0f);
            level.playSound(null, this.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 2.4f, 1.05f);
            ModNetworking.sendShakeNearby(level, this.position(), 36.0, 1.35f, 14);
        });

        for (int t = 11; t <= 26; t += 3) {
            final int currT = t;
            scheduleAction(currT, null, () -> {
                if (!this.isAlive()) return;
                Vec3 origin = getChestWorldPos().add(getForwardHoriz().scale(1.8));
                Vec3 aim = target.isAlive()
                        ? target.position().add(0, 1.0, 0).subtract(origin).normalize()
                        : getForwardHoriz();
                ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_SANCTUARY_BEAM,
                        origin, aim, 26.0f, currT == 11 ? 1 : 0);

                Set<UUID> hitThisPulse = new HashSet<>();
                for (double d = 1.5; d <= 26.0; d += 2.0) {
                    Vec3 pt = origin.add(aim.scale(d));
                    AABB box = new AABB(pt.x - 2.3, pt.y - 2.3, pt.z - 2.3, pt.x + 2.3, pt.y + 2.3, pt.z + 2.3);
                    for (LivingEntity victim : getHostileTargets(level, box)) {
                        if (hitThisPulse.add(victim.getUUID())) {
                            boolean demonicOrUndead = isUndeadOrDemon(victim);
                            float dmg = demonicOrUndead ? 28.0f : 14.0f; // Gấp đôi sát thương lên Undead / Ác ma!
                            KatanaCombatHandler.runUnparryableMagic(() ->
                                    victim.hurt(this.damageSources().mobAttack(this), dmg));
                            this.heal(demonicOrUndead ? 40.0f : 22.0f);
                        }
                    }
                }
            });
        }
    }

    /** Skill 8: Thần Uy Áp Chế (Fenrir's Sovereign Roar — Tuyệt Kỹ): 3 sóng trắng bạc 18b, Stun 1.5s, giảm mạnh giáp/sức đánh! */
    private void performSovereignRoar(ServerLevel level) {
        beginAction(SkillState.SOVEREIGN_ROAR, 32);
        setCooldown(SkillState.SOVEREIGN_ROAR, 280);
        this.getNavigation().stop();
        level.playSound(null, this.blockPosition(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 2.6f, 0.62f);

        final Set<UUID> affected = new HashSet<>();
        int[] waveTicks = {11, 16, 21};
        for (int w = 0; w < waveTicks.length; w++) {
            final int waveIdx = w;
            scheduleAction(waveTicks[w], null, () -> {
                if (!this.isAlive()) return;
                Vec3 center = this.position().add(0, 1.4, 0);
                ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_SOVEREIGN_ROAR,
                        center, Vec3.ZERO, 18.0f, waveIdx);
                if (waveIdx == 0) {
                    level.playSound(null, this.blockPosition(), SoundEvents.WOLF_HOWL, SoundSource.HOSTILE, 2.8f, 0.45f);
                    level.playSound(null, this.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2.4f, 0.58f);
                    ModNetworking.sendShakeNearby(level, center, 52.0, 2.6f, 22);
                }

                AABB box = new AABB(center.x - 18.0, center.y - 5.0, center.z - 18.0,
                        center.x + 18.0, center.y + 8.0, center.z + 18.0);
                long armorBreakEnd = level.getGameTime() + 120L; // 6 giây giảm mạnh giáp!
                for (LivingEntity victim : getHostileTargets(level, box)) {
                    double d = Math.hypot(victim.getX() - center.x, victim.getZ() - center.z);
                    if (d <= 18.0 && affected.add(victim.getUUID())) {
                        KatanaCombatHandler.runUnparryableMagic(() ->
                                victim.hurt(this.damageSources().mobAttack(this), 32.0f));
                        // Choáng (Stun) 1.5s (30 ticks): khóa di chuyển, khóa đánh & cooldown vũ khí
                        victim.setDeltaMovement(0.0, Math.min(0.0, victim.getDeltaMovement().y), 0.0);
                        victim.hurtMarked = true;
                        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 6, false, true, true));
                        victim.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 30, 4, false, true, true));
                        // Giảm mạnh sức đánh (Weakness II 6s) & ấn giảm giáp 6s (+25% xuyên giáp lên mục tiêu!)
                        victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 1, false, true, true));
                        this.sovereignArmorBreakUntil.put(victim.getUUID(), armorBreakEnd);
                        if (victim instanceof Player p && !p.getMainHandItem().isEmpty()) {
                            p.getCooldowns().addCooldown(p.getMainHandItem().getItem(), 30);
                        }
                    }
                }
            });
        }
    }

    // =========================================================================
    // IV. HỆ THỐNG ĐỠ ĐÒN & PHẢN DAME (AEGIS BARRIER / MANE DEFLECT / SHADOW STEP)
    // =========================================================================
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isSpawningIn() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypeTags.IS_FALL)) {
            return false;
        }
        // Khi bị đánh lập tức tỉnh khỏi dáng nằm nghỉ!
        this.idleRestTicks = 0;

        if (!this.level().isClientSide && this.level() instanceof ServerLevel sl
                && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && this.isAlive()) {
            Entity attacker = source.getEntity();
            boolean isProjectile = source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() instanceof Projectile;
            boolean isDirectMelee = !isProjectile
                    && source.getDirectEntity() instanceof LivingEntity direct
                    && direct == attacker
                    && attacker.distanceToSqr(this) <= 81.0;

            boolean readyToAttackSoon = this.meleeIntervalTicks <= 15 || this.magicIntervalTicks <= 15;
            boolean wasAlreadyAegis = isAegisBarrierActive();

            // 1. KẾT GIỚI THẦN THÚ (Fenrir's Aegis Barrier): chỉ bật khi chịu áp lực dồn dập hoặc đạn tầm xa (không bật 100% ở hit đầu!)
            if (!wasAlreadyAegis && this.aegisCooldownTicks <= 0
                    && getSkillState() == SkillState.IDLE && !readyToAttackSoon) {
                long now = sl.getGameTime();
                if (now - this.lastPressureHitTick <= 50L) {
                    this.consecutivePressureHits++;
                } else {
                    this.consecutivePressureHits = 1;
                }
                this.lastPressureHitTick = now;

                boolean triggerByProjectile = isProjectile && this.random.nextFloat() < 0.35f;
                boolean triggerByBurst = !isProjectile && amount >= 16.0f
                        && this.consecutivePressureHits >= 4 && this.random.nextFloat() < 0.28f;
                if (triggerByProjectile || triggerByBurst) {
                    this.consecutivePressureHits = 0;
                    activateAegisBarrier(sl);
                }
            }

            // Chỉ chặn/phản các đòn đánh VÀO kết giới đã dựng sẵn (không nuốt chính đòn vừa kích hoạt kết giới!)
            if (wasAlreadyAegis) {
                // Giảm 85% sát thương nhận vào!
                float originalAmount = amount;
                amount *= 0.15f;

                // Phản ngược sát thương phép có debounce 14t (0.7s) chống spam phản đòn liên hoàn!
                if (this.aegisReflectDebounceTicks <= 0
                        && attacker instanceof LivingEntity livingAttacker && livingAttacker.isAlive() && attacker != this) {
                    this.aegisReflectDebounceTicks = 14;
                    Vec3 dir = livingAttacker.position().subtract(this.position());
                    double h = Math.max(0.1, Math.hypot(dir.x, dir.z));
                    Vec3 pushDir = new Vec3(dir.x / h, 0.0, dir.z / h);

                    ModNetworking.sendFenrirVfxNearby(sl, FenrirVfxPayload.KIND_AEGIS_REFLECT,
                            this.position().add(pushDir.scale(2.8)).add(0, 2.0, 0), pushDir, 4.2f, this.getId());
                    sl.playSound(null, this.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 2.2f, 1.35f);
                    sl.playSound(null, this.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 2.0f, 1.10f);

                    float reflected = Mth.clamp(originalAmount * 0.35f, 3.0f, 20.0f);
                    KatanaCombatHandler.runUnparryableMagic(() ->
                            livingAttacker.hurt(this.damageSources().indirectMagic(this, this), reflected));
                    livingAttacker.setDeltaMovement(pushDir.x * 0.95, 0.30, pushDir.z * 0.95);
                    livingAttacker.hurtMarked = true;
                }
            }

            // 2. BỜM GAI PHẢN KÍCH (Spiked Mane Deflect — 22% Parry khi bị đánh cận chiến liên tục 3 hit!)
            if (isDirectMelee && !isAegisBarrierActive() && !readyToAttackSoon
                    && getSkillState() == SkillState.IDLE
                    && this.deflectCooldownTicks <= 0) {
                long now = sl.getGameTime();
                while (!this.recentMeleeHits.isEmpty() && (now - this.recentMeleeHits.peekFirst()) > 45L) {
                    this.recentMeleeHits.pollFirst();
                }
                this.recentMeleeHits.addLast(now);
                if (this.recentMeleeHits.size() >= 3 && this.random.nextFloat() < 0.22f) {
                    this.recentMeleeHits.clear();
                    this.deflectCooldownTicks = 150;
                    triggerSpikedManeDeflect(sl, (LivingEntity) attacker);
                    return false; // Gạt bật hoàn toàn đòn đánh!
                }
            }
        }

        float hpBefore = this.getHealth();
        boolean hurtOk = super.hurt(source, amount);

        // 3. THUẤN DI TÀN ẢNH (Godspeed Shadow Step): mất > 15% HP trong thời gian ngắn -> dịch chuyển 8b sau lưng!
        if (hurtOk && !this.level().isClientSide && this.level() instanceof ServerLevel sl
                && this.isAlive() && this.shadowStepCooldownTicks <= 0
                && getSkillState() != SkillState.SHADOW_STEP) {
            float lost = Math.max(0.0f, hpBefore - this.getHealth());
            if (lost > 0.01f) {
                long now = sl.getGameTime();
                this.recentDamageSamples.addLast(new DamageSample(now, lost));
                while (!this.recentDamageSamples.isEmpty() && (now - this.recentDamageSamples.peekFirst().tick()) > 70L) {
                    this.recentDamageSamples.pollFirst();
                }
                float sumLost = 0.0f;
                for (DamageSample s : this.recentDamageSamples) {
                    sumLost += s.amount();
                }
                if (sumLost >= this.getMaxHealth() * 0.15f) {
                    this.recentDamageSamples.clear();
                    this.shadowStepCooldownTicks = 180;
                    LivingEntity attacker = (source.getEntity() instanceof LivingEntity le && le.isAlive())
                            ? le : this.getTarget();
                    if (attacker != null && attacker.isAlive()) {
                        triggerGodspeedShadowStep(sl, attacker);
                    }
                }
            }
        }

        return hurtOk;
    }

    private void activateAegisBarrier(ServerLevel level) {
        beginAction(SkillState.AEGIS_BARRIER, 30);
        this.entityData.set(DATA_AEGIS_TICKS, 30); // Khớp chính xác 1.5s với action, không còn khiên tàng hình dư thừa!
        this.aegisCooldownTicks = 240;             // 12s hồi chiêu rõ ràng
        this.getNavigation().stop();
        ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_AEGIS_BARRIER_ON,
                this.position().add(0, 2.2, 0), getForwardHoriz(), 4.2f, this.getId());
        level.playSound(null, this.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2.0f, 1.45f);
    }

    private void triggerSpikedManeDeflect(ServerLevel level, LivingEntity attacker) {
        faceTargetImmediate(attacker);
        beginAction(SkillState.SPIKED_MANE_DEFLECT, 9);
        this.getNavigation().stop();

        Vec3 dir = attacker.position().subtract(this.position());
        double h = Math.max(0.1, Math.hypot(dir.x, dir.z));
        Vec3 push = new Vec3(dir.x / h, 0.0, dir.z / h);
        Vec3 clashPos = this.position().add(push.scale(2.5)).add(0, 2.1, 0);

        ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_MANE_DEFLECT, clashPos, push, 3.0f, 0);
        // Tiếng kim loại "Klang!" cực đã tai
        level.playSound(null, this.blockPosition(), SoundEvents.ANVIL_PLACE, SoundSource.HOSTILE, 2.2f, 1.48f);
        level.playSound(null, this.blockPosition(), ModSounds.KATANA_PARRY, SoundSource.HOSTILE, 2.4f, 0.92f);

        // Làm khựng nhẹ người chơi + bật lùi (không khóa cứng tay quá lâu!)
        attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 1, false, true, true));
        attacker.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 10, 0, false, true, true));
        if (attacker instanceof Player p && !p.getMainHandItem().isEmpty()) {
            p.getCooldowns().addCooldown(p.getMainHandItem().getItem(), 6);
        }
        attacker.setDeltaMovement(push.x * 0.72, 0.22, push.z * 0.72);
        attacker.hurtMarked = true;

        // Nối thẳng sang Toái Cốt Phệ (Basic 3) hoặc Phong Nhận Trảm (Skill 1 — chỉ dùng nếu Phong Nhận chưa dùng trong vòng hiện tại!)
        boolean windAvailableInCycle = !this.usedMagicInCycle.contains(SkillState.WIND_CUTTER) && this.magicIntervalTicks <= 0;
        this.queuedFollowUp = (windAvailableInCycle && this.random.nextBoolean())
                ? SkillState.WIND_CUTTER
                : SkillState.CRUSHING_JAW_LUNGE;
        this.queuedTargetUuid = attacker.getUUID();
    }

    private void triggerGodspeedShadowStep(ServerLevel level, LivingEntity attacker) {
        Vec3 startPos = this.position().add(0, 1.8, 0);
        // Dịch chuyển tức thời ra phía sau lưng người chơi (8 blocks)!
        Vec3 look = attacker.getLookAngle();
        Vec3 horizLook = new Vec3(look.x, 0.0, look.z);
        Vec3 behindDir = horizLook.lengthSqr() > 1e-4 ? horizLook.normalize().scale(-1.0) : getForwardHoriz().scale(-1.0);
        Vec3 desired = attacker.position().add(behindDir.scale(8.0));
        Vec3 safeDest = findSafeShadowStepPos(level, desired, attacker.position());

        Vec3 travel = safeDest.add(0, 1.8, 0).subtract(startPos);
        ModNetworking.sendFenrirVfxNearby(level, FenrirVfxPayload.KIND_SHADOW_STEP,
                startPos, travel, (float) travel.length(), 0);
        level.playSound(null, this.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 2.0f, 1.35f);
        level.playSound(null, this.blockPosition(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.HOSTILE, 2.2f, 1.40f);

        this.scheduledActions.clear();
        this.teleportTo(safeDest.x, safeDest.y, safeDest.z);
        this.setDeltaMovement(Vec3.ZERO);
        faceTargetImmediate(attacker);
        beginAction(SkillState.SHADOW_STEP, 10);

        // Nối ngay đòn Cuồng Phong Vĩ Trảm (Basic 5) hoặc Thần Lang Trảo (Basic 1) — ưu tiên đòn chưa dùng trong vòng hiện tại!
        boolean whipUnused = !this.usedMeleeInCycle.contains(SkillState.GALE_TAIL_WHIP);
        boolean clawUnused = !this.usedMeleeInCycle.contains(SkillState.CLAW_SWIPE);
        if (whipUnused && !clawUnused) {
            this.queuedFollowUp = SkillState.GALE_TAIL_WHIP;
        } else if (clawUnused && !whipUnused) {
            this.queuedFollowUp = SkillState.CLAW_SWIPE;
        } else {
            this.queuedFollowUp = this.random.nextBoolean() ? SkillState.GALE_TAIL_WHIP : SkillState.CLAW_SWIPE;
        }
        this.queuedTargetUuid = attacker.getUUID();
    }

    private Vec3 findSafeShadowStepPos(ServerLevel level, Vec3 desired, Vec3 fallback) {
        for (int tries = 0; tries < 6; tries++) {
            double scale = 1.0 - tries * 0.14;
            double tx = Mth.lerp(scale, fallback.x, desired.x);
            double tz = Mth.lerp(scale, fallback.z, desired.z);
            int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(tx), Mth.floor(tz));
            if (Math.abs(gy - fallback.y) <= 8.0) {
                BlockPos feet = BlockPos.containing(tx, gy, tz);
                if (level.isEmptyBlock(feet) && level.isEmptyBlock(feet.above())) {
                    return new Vec3(tx, gy, tz);
                }
            }
        }
        return fallback;
    }

    // =========================================================================
    // TICK CÁC KỸ NĂNG DUY TRÌ (LƯỠI LIỀM GIÓ XUYÊN 25B, LỐC NƯỚC, LỬA TẠM)
    // =========================================================================
    private void tickActiveWindBlades(ServerLevel level) {
        if (this.activeWindBlades.isEmpty()) return;
        Iterator<ActiveWindCrescent> it = this.activeWindBlades.iterator();
        while (it.hasNext()) {
            ActiveWindCrescent b = it.next();
            double step = 2.4;
            Vec3 prev = b.pos;
            b.pos = b.pos.add(b.dir.scale(step));
            b.traveled += step;

            // Quét xuyên qua MỌI mục tiêu trên đoạn bay (pierce!)
            AABB box = new AABB(prev, b.pos).inflate(1.65);
            for (LivingEntity victim : getHostileTargets(level, box)) {
                if (b.hitEntities.add(victim.getUUID())) {
                    KatanaCombatHandler.runUnparryableMagic(() ->
                            victim.hurt(this.damageSources().mobAttack(this), b.damage));
                    victim.setDeltaMovement(victim.getDeltaMovement().add(b.dir.x * 0.55, 0.20, b.dir.z * 0.55));
                    victim.hurtMarked = true;
                }
            }

            if (b.traveled >= b.maxDist) {
                it.remove();
            }
        }
    }

    private void tickActiveAquaVortices(ServerLevel level) {
        if (this.activeAquaVortices.isEmpty()) return;
        Iterator<ActiveAquaVortex> it = this.activeAquaVortices.iterator();
        while (it.hasNext()) {
            ActiveAquaVortex v = it.next();
            v.ticksLeft--;
            if (v.ticksLeft <= 0) {
                // Kết thúc lốc: quăng văng toàn bộ mục tiêu còn trong tâm lên trời!
                AABB burstBox = new AABB(v.pos.x - 7.5, v.pos.y - 1.5, v.pos.z - 7.5,
                        v.pos.x + 7.5, v.pos.y + 13.0, v.pos.z + 7.5);
                for (LivingEntity victim : getHostileTargets(level, burstBox)) {
                    victim.setDeltaMovement(victim.getDeltaMovement().x * 0.5, 1.18, victim.getDeltaMovement().z * 0.5);
                    victim.hurtMarked = true;
                }
                it.remove();
                continue;
            }

            AABB box = new AABB(v.pos.x - 7.8, v.pos.y - 1.5, v.pos.z - 7.8,
                    v.pos.x + 7.8, v.pos.y + 13.0, v.pos.z + 7.8);
            for (LivingEntity victim : getHostileTargets(level, box)) {
                double dx = victim.getX() - v.pos.x;
                double dz = victim.getZ() - v.pos.z;
                double distSq = dx * dx + dz * dz;
                if (distSq > 7.6 * 7.6) continue;

                double dist = Math.max(0.25, Math.sqrt(distSq));
                double pullX = -dx / dist;
                double pullZ = -dz / dist;
                double tangX = -dz / dist;
                double tangZ = dx / dist;
                double dy = victim.getY() - v.pos.y;

                // Hút vào tâm + xoay tròn + nâng bổng lên trời khi gần tâm!
                double vy = (dist < 2.6 && dy < 8.5) ? 0.65 : (dy < 2.0 ? 0.22 : 0.12);
                victim.setDeltaMovement(
                        pullX * 0.34 + tangX * 0.38,
                        Math.max(victim.getDeltaMovement().y, vy),
                        pullZ * 0.34 + tangZ * 0.38
                );
                victim.hurtMarked = true;

                if (v.ticksLeft % 12 == 0) {
                    KatanaCombatHandler.runUnparryableMagic(() ->
                            victim.hurt(this.damageSources().mobAttack(this), v.tickDamage));
                }
            }
        }
    }

    private void igniteGroundCluster(ServerLevel level, BlockPos center, int radiusBlocks, int durationTicks) {
        BlockState fire = Blocks.FIRE.defaultBlockState();
        List<BlockPos> candidates = new ArrayList<>();
        for (int dx = -radiusBlocks; dx <= radiusBlocks; dx++) {
            for (int dz = -radiusBlocks; dz <= radiusBlocks; dz++) {
                for (int dy = 2; dy >= -2; dy--) {
                    BlockPos pos = center.offset(dx, dy, dz);
                    if (!level.isInWorldBounds(pos) || !level.isInWorldBounds(pos.below())) continue;
                    if (!level.isEmptyBlock(pos)) continue;
                    if (level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                            && fire.canSurvive(level, pos)) {
                        candidates.add(pos);
                        break;
                    }
                }
            }
        }
        if (candidates.isEmpty()) return;
        Collections.shuffle(candidates);
        long expireTick = level.getGameTime() + durationTicks;
        int limit = Math.min(candidates.size(), 2);
        for (int i = 0; i < limit; i++) {
            BlockPos fp = candidates.get(i);
            if (level.isEmptyBlock(fp) && fire.canSurvive(level, fp)) {
                level.setBlock(fp, fire, Block.UPDATE_ALL);
                this.tempFireBlocks.put(fp.immutable(), expireTick);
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
                if (level.getBlockState(e.getKey()).is(Blocks.FIRE)) {
                    level.removeBlock(e.getKey(), false);
                }
                it.remove();
            }
        }
    }

    private void extinguishAllTemporaryFires() {
        if (this.level() instanceof ServerLevel sl && !this.tempFireBlocks.isEmpty()) {
            for (BlockPos pos : this.tempFireBlocks.keySet()) {
                if (sl.getBlockState(pos).is(Blocks.FIRE)) {
                    sl.removeBlock(pos, false);
                }
            }
        }
        this.tempFireBlocks.clear();
    }

    // =========================================================================
    // HELPER SÁT THƯƠNG & MỤC TIÊU
    // =========================================================================
    private List<LivingEntity> getHostileTargets(ServerLevel level, AABB box) {
        return level.getEntitiesOfClass(LivingEntity.class, box, e ->
                e.isAlive() && e != this
                        && !(e instanceof Player p && (p.isCreative() || p.isSpectator())));
    }

    private void damageTargetsInArc(ServerLevel level, Vec3 origin, Vec3 forward,
                                    double radius, double arcDegrees, float damage,
                                    double knockHoriz, double knockY, boolean magic) {
        damageTargetsInArc(level, origin, forward, radius, arcDegrees, damage, knockHoriz, knockY, magic, false);
    }

    private void damageTargetsInArc(ServerLevel level, Vec3 origin, Vec3 forward,
                                    double radius, double arcDegrees, float damage,
                                    double knockHoriz, double knockY, boolean magic, boolean resetIframes) {
        double cosHalf = Math.cos(Math.toRadians(arcDegrees * 0.5));
        AABB box = new AABB(origin.x - radius, origin.y - 2.5, origin.z - radius,
                origin.x + radius, origin.y + 4.8, origin.z + radius);
        for (LivingEntity victim : getHostileTargets(level, box)) {
            Vec3 diff = victim.position().subtract(origin);
            double dist = Math.hypot(diff.x, diff.z);
            if (dist > radius) continue;
            if (dist > 2.4) {
                double dot = (diff.x * forward.x + diff.z * forward.z) / dist;
                if (dot < cosHalf) continue;
            }
            if (resetIframes) {
                victim.invulnerableTime = 0;
            }
            if (magic) {
                KatanaCombatHandler.runUnparryableMagic(() ->
                        victim.hurt(this.damageSources().mobAttack(this), damage));
            } else {
                victim.hurt(this.damageSources().mobAttack(this), damage);
            }
            if (knockHoriz > 0 || knockY > 0) {
                double h = Math.max(0.1, dist);
                victim.setDeltaMovement(victim.getDeltaMovement().add(
                        (diff.x / h) * knockHoriz, knockY, (diff.z / h) * knockHoriz));
                victim.hurtMarked = true;
            }
        }
    }

    @Nullable
    private LivingEntity findClosestTargetInBox(ServerLevel level, Vec3 center, double radius) {
        AABB box = new AABB(center.x - radius, center.y - 2.5, center.z - radius,
                center.x + radius, center.y + 3.5, center.z + radius);
        LivingEntity best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (LivingEntity e : getHostileTargets(level, box)) {
            double d = e.distanceToSqr(center);
            if (d < bestDistSq) {
                bestDistSq = d;
                best = e;
            }
        }
        return best;
    }

    private static boolean isUndeadOrDemon(LivingEntity entity) {
        return entity.getType().is(EntityTypeTags.UNDEAD)
                || entity instanceof Blaze
                || entity instanceof Ghast
                || entity instanceof MagmaCube
                || entity instanceof AbstractPiglin
                || entity instanceof Vex;
    }

    @Override
    protected void spawnAmbientAura(ServerLevel level) {
        // Giữ sạch sẽ không khói bụi — chỉ hạt gió siêu thưa khi bật kết giới!
        if (isAegisBarrierActive() && this.tickCount % 6 == 0) {
            level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 2.2, this.getZ(),
                    2, 1.8, 1.2, 1.8, 0.01);
        }
    }

    @Override
    public void die(DamageSource source) {
        this.activeWindBlades.clear();
        this.activeAquaVortices.clear();
        extinguishAllTemporaryFires();
        this.entityData.set(DATA_SKILL_STATE, SkillState.DEATH.id);
        this.entityData.set(DATA_AEGIS_TICKS, 0);
        super.die(source);
    }

    @Override
    public void remove(RemovalReason reason) {
        this.activeWindBlades.clear();
        this.activeAquaVortices.clear();
        extinguishAllTemporaryFires();
        super.remove(reason);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        saveSharedGeoBossData(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        loadSharedGeoBossData(tag, null, null, null, null, null, null);
        if (this.isAlive()) {
            this.actionTicksRemaining = 0;
            this.entityData.set(DATA_SKILL_STATE, SkillState.IDLE.id);
            this.entityData.set(DATA_AEGIS_TICKS, 0);
        }
        this.snapSyncPrevAngles();
    }

    // =========================================================================
    // AI CHASE GOAL (ĐI BỘ THẦN THÚ `fel_walk` vs CHẠY PHI NƯỚC ĐẠI `fel_sprint`)
    // =========================================================================
    private static final class FelChaseGoal extends Goal {
        private final FenrirBossEntity fel;
        private int repathTicks = 0;

        FelChaseGoal(FenrirBossEntity fel) {
            this.fel = fel;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = this.fel.getTarget();
            return t != null && t.isAlive() && !this.fel.isSpawningIn() && !this.fel.isBusyInAction();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void stop() {
            this.fel.getNavigation().stop();
            this.fel.entityData.set(DATA_SPRINTING, false);
        }

        @Override
        public void tick() {
            LivingEntity t = this.fel.getTarget();
            if (t == null) return;
            this.fel.getLookControl().setLookAt(t, 28.0f, 16.0f);
            double dist = Math.hypot(t.getX() - this.fel.getX(), t.getZ() - this.fel.getZ());

            // Chạy tốc độ thần thánh (`fel_sprint`) khi truy đuổi > 7 blocks; đi bộ uy nghi (`fel_walk`) ở tầm gần!
            boolean sprint = dist > 7.2;
            this.fel.entityData.set(DATA_SPRINTING, sprint);

            if (dist <= 4.4) {
                this.fel.getNavigation().stop();
                return;
            }
            if (--this.repathTicks <= 0) {
                this.repathTicks = sprint ? 6 : 10;
                this.fel.getNavigation().moveTo(t, sprint ? 1.42 : 0.96);
            }
        }
    }

    // =========================================================================
    // ĐĂNG KÝ CONTROLLER ANIMATION GECKOLIB 4.8.3 (1 CONTROLLER THỐNG NHẤT, 0 XUNG ĐỘT!)
    // =========================================================================
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 3, state -> {
            SkillState skill = getSkillState();
            if (!this.isAlive() || skill == SkillState.DEATH) {
                return state.setAndContinue(ANIM_DEATH);
            }
            if (this.isSpawningIn()) {
                return state.setAndContinue(ANIM_EMERGE);
            }
            if (skill != SkillState.IDLE) {
                int nonce = this.entityData.get(DATA_ACTION_NONCE);
                if (nonce != this.lastClientActionNonce) {
                    this.lastClientActionNonce = nonce;
                    state.getController().forceAnimationReset();
                }
                RawAnimation anim = rawAnimationForSkill(skill);
                if (anim != null) {
                    return state.setAndContinue(anim);
                }
            }
            double horizSpdSq = this.getDeltaMovement().horizontalDistanceSqr();
            if (state.isMoving() || horizSpdSq > 0.0020) {
                if (isFelSprinting() || horizSpdSq > 0.028) {
                    return state.setAndContinue(ANIM_SPRINT);
                }
                return state.setAndContinue(ANIM_WALK);
            }
            if (this.isResting()) {
                return state.setAndContinue(ANIM_REST_SLEEP);
            }
            return state.setAndContinue(ANIM_IDLE);
        }));
    }

    @Nullable
    private static RawAnimation rawAnimationForSkill(SkillState skill) {
        return switch (skill) {
            case CLAW_SWIPE -> ANIM_CLAW_SWIPE;
            case TWIN_FANG_CLAW -> ANIM_TWIN_FANG_CLAW;
            case CRUSHING_JAW_LUNGE -> ANIM_CRUSHING_JAW;
            case SPIKED_SHOULDER_RAM -> ANIM_SHOULDER_RAM;
            case GALE_TAIL_WHIP -> ANIM_GALE_TAIL_WHIP;
            case APEX_POUNCE -> ANIM_APEX_POUNCE;
            case WIND_CUTTER -> ANIM_WIND_CUTTER;
            case HELLFIRE_ROAR -> ANIM_HELLFIRE_ROAR;
            case GLACIAL_PRISON -> ANIM_GLACIAL_PRISON;
            case THUNDERBOLT_JUDGMENT -> ANIM_THUNDERBOLT;
            case EARTH_SPIRE_SURGE -> ANIM_EARTH_SPIRE;
            case AQUA_VORTEX -> ANIM_AQUA_VORTEX;
            case SACRED_SANCTUARY -> ANIM_SACRED_SANCTUARY;
            case SOVEREIGN_ROAR -> ANIM_SOVEREIGN_ROAR;
            case AEGIS_BARRIER -> ANIM_AEGIS_BARRIER;
            case SPIKED_MANE_DEFLECT -> ANIM_MANE_DEFLECT;
            case SHADOW_STEP -> ANIM_SHADOW_STEP;
            default -> null;
        };
    }
}
