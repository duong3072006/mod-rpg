package com.abyssalrpg.entity.mythic;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.combat.KatanaCombatHandler;
import com.abyssalrpg.config.NightmareKnightConfig;
import com.abyssalrpg.entity.mythic.nightmare.NightmareAttackTiming;
import com.abyssalrpg.entity.mythic.nightmare.NightmareHitboxPartEntity;
import com.abyssalrpg.entity.mythic.nightmare.NightmareSkillGoals;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.network.NightmareVfxPayload;
import com.abyssalrpg.registry.ModSounds;
import com.abyssalrpg.util.SmoothAnimMath;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * BOSS NIGHTMARE KNIGHT v4 (GeckoLib 4.8.3 — Giữ nguyên trọn vẹn Phase 2 Cuồng Bạo!).
 *
 * Kiến trúc chiến đấu & đồng bộ mới:
 * 1. MỘT AnimationController thống nhất (`"main"`) + `startSkill()` nguyên tử (0-tick lag, không bao giờ PlayState.STOP).
 * 2. 5 trạng thái Idle/Rest/Locomotion:
 *    - `knight_combat_idle` (2.60s), `knight_rest_kneel` (4.00s ngoài giao tranh), `knight_walk` (1.60s),
 *      `knight_wing_dash` (0.75s lướt cánh áp sát), `knight_aerial_vault` (0.90s bật nhảy 8 blocks).
 * 3. Combo 6 nhịp Đại Kiếm (`Hit 1..6`) có hitbox quét ngang `12x5x12` blocks (Hit 1, Hit 5) + hồi thế 0.35s về Combat Idle.
 * 4. 8 Kỹ năng Đặc Biệt vòng phép 2D kiểu Fairy Tail đỏ đen (kể cả Tuyệt Kỹ `Eclipse of the Fallen Knight` Pha 2 < 45% HP).
 * 5. 3 Thế Đỡ Đòn & Phản Công:
 *    - `Khiên Cánh Ác Ma` (giảm 80% sát thương trước mặt, phản 40% sát thương + đẩy lùi 6 blocks)
 *    - `Đại Kiếm Gạt Đòn` (40% parry đòn cận chiến -> tia lửa + "CLANG!" + nối thẳng Hit 4 tốc độ 1.5x!)
 *    - `Bóng Ma Ác Mộng` (mất > 15% HP trong 2.0s -> để lại hình nhân đỏ mờ, dịch chuyển 8b sau lưng + nối thẳng Hit 1!)
 * 6. PHASE 2 CUỒNG BẠO ĐƯỢC GIỮ NGUYÊN: <= 5% HP kích hoạt 6.0s bất tử chuyển phase, hồi đầy 7200 HP (1.8x),
 *    Defense 40 -> 72, Damage x1.8, MoveSpeed x1.8, Cooldown /1.8, Enraged Visual + chỉ rơi loot sau Phase 2!
 */
public class NightmareKnightBossEntity extends AbstractGeoMythicBoss {
    public static final float PREVIOUS_BOSS_BENCHMARK_SCALE = 2.5f;
    public static final float SCALE = 3.0f * PREVIOUS_BOSS_BENCHMARK_SCALE;
    public static final float NATIVE_HEIGHT_PX = 52.8f;

    public static final float CORE_COLLISION_WIDTH = 3.8f;
    public static final float CORE_COLLISION_HEIGHT = 6.0f;
    public static final float CORE_EYE_HEIGHT = 21.4f;

    // --- Hằng số tên bone khớp 100% nightmare_knight.geo.json ---
    public static final String ROOT_BONE = "root";
    public static final String BODY_BONE = "body";
    public static final String PELVIS_BONE = "pelvis";
    public static final String TORSO_BONE = "torso";
    public static final String TORSO_UPPER_BONE = "torso_upper";
    public static final String CHEST_BONE = "chest";
    public static final String HEART_BONE = "heart";
    public static final String NECK_BONE = "neck";
    public static final String SHOULDER_L_BONE = "shoulder_l";
    public static final String SHOULDER_R_BONE = "shoulder_r";
    public static final String SPIKES_BACK_BONE = "spikes_back";
    public static final String HEAD_BONE = "head";
    public static final String JAW_BONE = "jaw";
    public static final String HORN_L_BONE = "horn_l";
    public static final String HORN_R_BONE = "horn_r";
    public static final String MANDIBLE_L_BONE = "mandible_l";
    public static final String MANDIBLE_R_BONE = "mandible_r";
    public static final String ARM_L_BONE = "arm_l";
    public static final String ARM_L_UPPER_BONE = "arm_l_upper";
    public static final String ARM_L_LOWER_BONE = "arm_l_lower";
    public static final String HAND_L_BONE = "hand_l";
    public static final String ARM_R_BONE = "arm_r";
    public static final String ARM_R_UPPER_BONE = "arm_r_upper";
    public static final String ARM_R_LOWER_BONE = "arm_r_lower";
    public static final String HAND_R_BONE = "hand_r";
    public static final String WEAPON_BONE = "weapon";
    public static final String SWORD_TIP_BONE = "sword_tip";
    public static final String LEG_L_BONE = "leg_l";
    public static final String THIGH_L_BONE = "thigh_l";
    public static final String KNEE_SPUR_L_BONE = "knee_spur_l";
    public static final String SHIN_L_BONE = "shin_l";
    public static final String ANKLE_HOCK_L_BONE = "ankle_hock_l";
    public static final String FOOT_L_BONE = "foot_l";
    public static final String LEG_R_BONE = "leg_r";
    public static final String THIGH_R_BONE = "thigh_r";
    public static final String KNEE_SPUR_R_BONE = "knee_spur_r";
    public static final String SHIN_R_BONE = "shin_r";
    public static final String ANKLE_HOCK_R_BONE = "ankle_hock_r";
    public static final String FOOT_R_BONE = "foot_r";
    public static final String TAIL_BONE = "tail";
    public static final String WING_L_BONE = "wing_l";
    public static final String WING_L_UPPER_BONE = "wing_l_upper";
    public static final String WING_L_MID_BONE = "wing_l_mid";
    public static final String WING_L_TIP_BONE = "wing_l_tip";
    public static final String WING_R_BONE = "wing_r";
    public static final String WING_R_UPPER_BONE = "wing_r_upper";
    public static final String WING_R_MID_BONE = "wing_r_mid";
    public static final String WING_R_TIP_BONE = "wing_r_tip";
    public static final String CAPE_BONE = "cape";
    public static final String CAPE_UPPER_BONE = "cape_upper";
    public static final String CAPE_MID_BONE = "cape_mid";
    public static final String CAPE_LOWER_BONE = "cape_lower";
    public static final String CAPE_L_BONE = "cape_l";
    public static final String CAPE_R_BONE = "cape_r";
    public static final String TABARD_BONE = "tabard";
    public static final String TABARD_LOWER_BONE = "tabard_lower";

    // --- Màu VFX Đỏ Thẫm Ác Mộng ---
    public static final int COLOR_NIGHTMARE_CRIMSON = 0xDC142C;
    public static final int COLOR_OBSIDIAN_BLOOD = 0x7A0818;
    public static final int COLOR_ENRAGED_FLAME = 0xFF3A1A;

    private static final ResourceLocation PHASE2_DAMAGE_MOD_ID = AbyssalRpgMod.id("nightmare_phase2_damage");
    private static final ResourceLocation PHASE2_SPEED_MOD_ID = AbyssalRpgMod.id("nightmare_phase2_speed");

    // --- 7 Multipart Hitbox Proxy bám xương ---
    public record PartSpec(String name, float modelX, float modelY, float modelZ, float baseWidth, float baseHeight) {}

    public static final PartSpec[] MULTIPART_SPECS = {
            new PartSpec(HEAD_BONE,    0.0f, 46.0f, -1.0f, 4.4f, 5.0f),
            new PartSpec(CHEST_BONE,   0.0f, 34.5f, -1.0f, 7.6f, 6.6f),
            new PartSpec(PELVIS_BONE,  0.0f, 21.0f,  0.2f, 5.0f, 4.8f),
            new PartSpec(ARM_L_BONE,  12.2f, 26.0f, -0.2f, 3.8f, 7.4f),
            new PartSpec(ARM_R_BONE, -12.2f, 26.0f, -0.6f, 4.0f, 7.6f),
            new PartSpec(LEG_L_BONE,   5.8f,  0.0f,  0.0f, 3.5f, 8.2f),
            new PartSpec(LEG_R_BONE,  -5.8f,  0.0f,  0.0f, 3.5f, 8.2f)
    };

    // --- 24 Animation GeckoLib 4.8.3 ---
    private static final RawAnimation ANIM_COMBAT_IDLE        = RawAnimation.begin().thenLoop("animation.nightmare_knight.knight_combat_idle");
    private static final RawAnimation ANIM_REST_KNEEL         = RawAnimation.begin().thenLoop("animation.nightmare_knight.knight_rest_kneel");
    private static final RawAnimation ANIM_WALK               = RawAnimation.begin().thenLoop("animation.nightmare_knight.knight_walk");
    private static final RawAnimation ANIM_WING_DASH          = RawAnimation.begin().thenLoop("animation.nightmare_knight.knight_wing_dash");
    private static final RawAnimation ANIM_AERIAL_VAULT       = RawAnimation.begin().thenPlay("animation.nightmare_knight.knight_aerial_vault");

    private static final RawAnimation ANIM_MELEE_WIDE_SWEEP   = RawAnimation.begin().thenPlay("animation.nightmare_knight.knight_melee_wide_sweep");
    private static final RawAnimation ANIM_MELEE_RISING       = RawAnimation.begin().thenPlay("animation.nightmare_knight.knight_melee_rising_cleave");
    private static final RawAnimation ANIM_MELEE_EXEC_SLAM    = RawAnimation.begin().thenPlay("animation.nightmare_knight.knight_melee_exec_slam");
    private static final RawAnimation ANIM_MELEE_LUNGE_THRUST = RawAnimation.begin().thenPlay("animation.nightmare_knight.knight_melee_lunge_thrust");
    private static final RawAnimation ANIM_MELEE_WHIRLWIND    = RawAnimation.begin().thenPlay("animation.nightmare_knight.knight_melee_wing_whirlwind");
    private static final RawAnimation ANIM_MELEE_DOOM_CROSS   = RawAnimation.begin().thenPlay("animation.nightmare_knight.knight_melee_doom_cross");

    private static final RawAnimation ANIM_SKILL_CRESCENT     = RawAnimation.begin().thenPlay("animation.nightmare_knight.knight_skill_crescent_wave");
    private static final RawAnimation ANIM_SKILL_CROSS_BARRAGE= RawAnimation.begin().thenPlay("animation.nightmare_knight.knight_skill_cross_barrage");
    private static final RawAnimation ANIM_SKILL_SWORD_RAIN   = RawAnimation.begin().thenPlay("animation.nightmare_knight.knight_skill_sword_rain");
    private static final RawAnimation ANIM_SKILL_METEOR_SLAM  = RawAnimation.begin().thenPlay("animation.nightmare_knight.knight_skill_meteor_slam");
    private static final RawAnimation ANIM_SKILL_WING_CHARGE  = RawAnimation.begin().thenPlay("animation.nightmare_knight.knight_skill_wing_charge");
    private static final RawAnimation ANIM_SKILL_SOUL_GRASP   = RawAnimation.begin().thenPlay("animation.nightmare_knight.knight_skill_soul_grasp");
    private static final RawAnimation ANIM_SKILL_DARK_DOMAIN  = RawAnimation.begin().thenPlay("animation.nightmare_knight.knight_skill_dark_domain");
    private static final RawAnimation ANIM_SKILL_ECLIPSE      = RawAnimation.begin().thenPlay("animation.nightmare_knight.knight_skill_eclipse");

    private static final RawAnimation ANIM_GUARD_WING_AEGIS   = RawAnimation.begin().thenPlay("animation.nightmare_knight.knight_guard_wing_aegis");
    private static final RawAnimation ANIM_PARRY_DEFLECT      = RawAnimation.begin().thenPlay("animation.nightmare_knight.knight_parry_deflect");
    private static final RawAnimation ANIM_COUNTER_SHADOW     = RawAnimation.begin().thenPlay("animation.nightmare_knight.knight_counter_shadow");

    private static final RawAnimation ANIM_PHASE_CHANGE       = RawAnimation.begin().thenPlay("animation.nightmare_knight.knight_phase_change");
    private static final RawAnimation ANIM_DEATH              = RawAnimation.begin().thenPlayAndHold("animation.nightmare_knight.knight_death");

    public enum SkillState {
        IDLE(0),
        AERIAL_VAULT(1),
        // 6-Hit Colossal Greatsword Melee Combo
        MELEE_WIDE_SWEEP(2),      // Hit 1: Hoành Tảo Ác Mộng
        MELEE_RISING_CLEAVE(3),   // Hit 2: Nghịch Trảm Xé Gió
        MELEE_EXEC_SLAM(4),       // Hit 3: Trọng Kiếm Giáng Đỉnh
        MELEE_LUNGE_THRUST(5),    // Hit 4: Xuyên Tâm Ác Quỷ
        MELEE_WING_WHIRLWIND(6),  // Hit 5: Huyết Dực Toàn Phong
        MELEE_DOOM_CROSS(7),      // Hit 6: Tử Thần Thập Tự Trảm
        // 8 Signature Skills
        SKILL_CRESCENT_WAVE(8),   // Skill 1: Huyết Nguyệt Kiếm Khí
        SKILL_CROSS_BARRAGE(9),   // Skill 2: Thập Tự Hủy Diệt
        SKILL_SWORD_RAIN(10),     // Skill 3: Địa Ngục Kiếm Trận
        SKILL_METEOR_SLAM(11),    // Skill 4: Ác Mộng Giáng Thế
        SKILL_WING_CHARGE(12),    // Skill 5: Huyết Dực Xung Kích
        SKILL_SOUL_GRASP(13),     // Skill 6: Xiềng Xích Ác Mộng
        SKILL_DARK_DOMAIN(14),    // Skill 7: Lãnh Địa Hắc Ám
        SKILL_ECLIPSE(15),        // Skill 8: Tuyệt Kỹ Nhật Thực Ác Quỷ (Phase 2 < 45% HP)
        // 3 Guard, Parry & Counter
        GUARD_WING_AEGIS(16),     // Guard 1: Khiên Cánh Ác Ma
        PARRY_DEFLECT(17),        // Parry 2: Đại Kiếm Gạt Đòn
        COUNTER_SHADOW(18),       // Counter 3: Bóng Ma Ác Mộng
        // Phase 2 & Death
        PHASE_CHANGE(19),
        DEATH(20);

        public final int id;
        SkillState(int id) { this.id = id; }
        public static SkillState byId(int id) {
            for (SkillState s : values()) {
                if (s.id == id) return s;
            }
            return IDLE;
        }
    }

    private static final EntityDataAccessor<Integer> DATA_SKILL_STATE =
            SynchedEntityData.defineId(NightmareKnightBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_HEAD_ANIM_LOCKED =
            SynchedEntityData.defineId(NightmareKnightBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_REALM_ACTIVE =
            SynchedEntityData.defineId(NightmareKnightBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_WING_DASHING =
            SynchedEntityData.defineId(NightmareKnightBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_RESTING_KNEEL =
            SynchedEntityData.defineId(NightmareKnightBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_ACTION_NONCE =
            SynchedEntityData.defineId(NightmareKnightBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_ACTION_ANIM_SPEED =
            SynchedEntityData.defineId(NightmareKnightBossEntity.class, EntityDataSerializers.FLOAT);

    private static volatile boolean debugLoggingEnabled = false;
    private int lastClientActionNonce = -1;
    private int nextVfxTagId = 1;

    private final List<NightmareHitboxPartEntity> hitboxParts = new ArrayList<>();
    private final EnumMap<SkillState, Integer> skillCooldowns = new EnumMap<>(SkillState.class);
    private final List<ActiveSwordWave> activeWaves = new ArrayList<>();
    private final List<ActiveFallingSword> activeFallingSwords = new ArrayList<>();
    private final List<DamageEvent> recentDamageEvents = new ArrayList<>();

    // --- Chuỗi chiến đấu & nhịp hồi ---
    private SkillState lastSkill1 = SkillState.IDLE;
    private SkillState lastSkill2 = SkillState.IDLE;
    private int globalSkillRestTicks = 18;
    private int meleeComboCursor = 0; // 0..5 xoay vòng 6 nhịp đại kiếm thông minh
    private boolean phase2StatsApplied = false;
    private int outOfCombatTicks = 0;
    private int calmIdleTicks = 0;

    // --- Trạng thái Dark Domain (Skill 7) ---
    private int darkDomainTicksLeft = 0;
    private Vec3 darkDomainCenter = Vec3.ZERO;

    // --- Trạng thái Guard / Parry / Counter ---
    private boolean wingAegisWindowActive = false;
    private boolean shadowVanishInvulnerable = false;
    private int wingAegisReflectDebounceTicks = 0;
    private int consecutiveMeleeHits = 0;
    private long lastMeleeHitTick = -100L;
    private int activeSkillWatchdogTicks = 0;
    @Nullable
    private UUID parryTargetUuid = null;
    @Nullable
    private UUID shadowCounterTargetUuid = null;

    // --- Chống double-hit multipart ---
    private long lastPartHitGameTick = -1L;
    @Nullable
    private UUID lastPartHitAttacker = null;

    // --- Chống kẹt & nhịp bước chân ---
    private Vec3 lastProgressPos = Vec3.ZERO;
    private int stuckTicks = 0;
    private int stuckRecoveryCooldown = 0;
    private int walkStrideTicks = 0;

    // --- Theo dõi đầu & mũi kiếm phía Client (0 cấp phát) ---
    private volatile Vec3 clientSwordTipPos = Vec3.ZERO;
    private double clientSwordTipX, clientSwordTipY, clientSwordTipZ;
    private boolean clientSwordTipValid = false, clientSwordTipDirty = false;
    private float clientTrackedHeadYawDeg = 0.0f;
    private float clientTrackedHeadPitchDeg = 0.0f;

    private record DamageEvent(long tick, float amount) {}

    private static final class ActiveSwordWave {
        Vec3 pos;
        final Vec3 dir;
        final float speedPerTick;
        final float halfWidth;
        final float halfHeight;
        final float damage;
        final double knockBack;
        int ticksLeft;
        final Set<UUID> hitIds = new HashSet<>();

        ActiveSwordWave(Vec3 start, Vec3 dir, float speedPerTick, float halfWidth, float halfHeight,
                        float damage, double knockBack, int lifetimeTicks) {
            this.pos = start;
            this.dir = dir;
            this.speedPerTick = speedPerTick;
            this.halfWidth = halfWidth;
            this.halfHeight = halfHeight;
            this.damage = damage;
            this.knockBack = knockBack;
            this.ticksLeft = lifetimeTicks;
        }
    }

    private static final class ActiveFallingSword {
        final Vec3 impactPos;
        final float damage;
        final int skyTagId;
        int ticksUntilImpact;

        ActiveFallingSword(Vec3 impactPos, float damage, int skyTagId, int ticksUntilImpact) {
            this.impactPos = impactPos;
            this.damage = damage;
            this.skyTagId = skyTagId;
            this.ticksUntilImpact = ticksUntilImpact;
        }
    }

    @SuppressWarnings("this-escape")
    public NightmareKnightBossEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level, BossEvent.BossBarColor.PURPLE);
        this.moveControl = new NightmareSmoothMoveControl(this);
        this.xpReward = 2500;
        applyConfiguredPhase1BaseStats();
        this.refreshDimensions();
    }

    public static AttributeSupplier.Builder createBossAttributes() {
        NightmareKnightConfig cfg = NightmareKnightConfig.get();
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, VANILLA_SAFE_MAX_HEALTH_ATTR)
                .add(Attributes.ATTACK_DAMAGE, cfg.wideSweepDamage)
                .add(Attributes.ARMOR, 0.0)
                .add(Attributes.ARMOR_TOUGHNESS, 0.0)
                .add(Attributes.MOVEMENT_SPEED, cfg.baseMoveSpeed)
                .add(Attributes.FOLLOW_RANGE, cfg.detectionRadius)
                .add(Attributes.KNOCKBACK_RESISTANCE, cfg.knockbackResistance)
                .add(Attributes.STEP_HEIGHT, cfg.stepHeight)
                .add(Attributes.SCALE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SKILL_STATE, SkillState.IDLE.id);
        builder.define(DATA_HEAD_ANIM_LOCKED, false);
        builder.define(DATA_REALM_ACTIVE, false);
        builder.define(DATA_WING_DASHING, false);
        builder.define(DATA_RESTING_KNEEL, false);
        builder.define(DATA_ACTION_NONCE, 0);
        builder.define(DATA_ACTION_ANIM_SPEED, 1.0f);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new BossLockGoal(this));
        this.goalSelector.addGoal(0, new FloatGoal(this));
        NightmareSkillGoals.registerAll(this, this.goalSelector);
        this.goalSelector.addGoal(5, new SafeLookAtPlayerGoal(this, 64.0f));
        this.goalSelector.addGoal(6, new SafeRandomLookGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    private void applyConfiguredPhase1BaseStats() {
        NightmareKnightConfig cfg = NightmareKnightConfig.get();
        setAttr(Attributes.MAX_HEALTH, VANILLA_SAFE_MAX_HEALTH_ATTR);
        setAttr(Attributes.ATTACK_DAMAGE, cfg.wideSweepDamage);
        setAttr(Attributes.ARMOR, 0.0);
        setAttr(Attributes.ARMOR_TOUGHNESS, 0.0);
        setAttr(Attributes.MOVEMENT_SPEED, cfg.baseMoveSpeed);
        setAttr(Attributes.FOLLOW_RANGE, cfg.detectionRadius);
        setAttr(Attributes.KNOCKBACK_RESISTANCE, cfg.knockbackResistance);
        setAttr(Attributes.STEP_HEIGHT, cfg.stepHeight);
        setAttr(Attributes.SCALE, 1.0);

        if (!this.hasEnteredPhase2) {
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
        this.xpReward = 2500;
        Component title = getStandaloneBossTitle();
        this.setCustomName(title);
        this.setCustomNameVisible(true);
        this.bossEvent.setName(title);
        this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
        this.triggerSummonEntrance();
    }

    @Override
    protected Component getStandaloneBossTitle() {
        return Component.translatable("entity.abyssalrpg.nightmare_knight")
                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
    }

    @Override public float getBossToughness() { return NightmareKnightConfig.get().bossToughness; }
    @Override public float getMaxDamageReduction() { return NightmareKnightConfig.get().maxDamageReduction; }
    @Override public float getMinDamagePerHit() { return NightmareKnightConfig.get().minDamagePerHit; }
    public float getConfiguredScale() { return NightmareKnightConfig.get().scale; }
    public float getScaleRatio() { return getConfiguredScale() / SCALE; }

    @Override
    public EntityDimensions getDefaultDimensions(Pose pose) {
        float ratio = getScaleRatio();
        return EntityDimensions.scalable(CORE_COLLISION_WIDTH * ratio, CORE_COLLISION_HEIGHT * ratio)
                .withEyeHeight(CORE_EYE_HEIGHT * ratio);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        float ratio = getScaleRatio();
        double halfW = 24.0 * ratio;
        double topH = 38.0 * ratio;
        return new AABB(
                this.getX() - halfW, this.getY() - 2.0, this.getZ() - halfW,
                this.getX() + halfW, this.getY() + topH, this.getZ() + halfW
        );
    }

    @Override
    protected void spawnAmbientAura(ServerLevel level) {
        // 0 khói bụi nền
    }

    public int nextVfxTagId() {
        int id = this.nextVfxTagId++;
        if (this.nextVfxTagId > 30000) this.nextVfxTagId = 1;
        return id;
    }

    public int getActionNonce() { return this.entityData.get(DATA_ACTION_NONCE); }

    public float getSyncedActionAnimSpeed() {
        float s = this.entityData.get(DATA_ACTION_ANIM_SPEED);
        return Float.isFinite(s) && s >= 0.5f ? s : 1.0f;
    }

    public SkillState getSkillState() {
        return SkillState.byId(this.entityData.get(DATA_SKILL_STATE));
    }

    /**
     * Khởi chạy kỹ năng NGUYÊN TỬ trong đúng 1 tick Server: đồng bộ đồng thời `DATA_SKILL_STATE`,
     * `DATA_ACTION_ANIM_SPEED`, `DATA_HEAD_ANIM_LOCKED` và `DATA_ACTION_NONCE++` -> 0.00-tick lag!
     */
    public void startSkill(SkillState state, float speedOverride) {
        if (state == SkillState.IDLE || state == SkillState.DEATH) {
            this.entityData.set(DATA_SKILL_STATE, state.id);
            this.entityData.set(DATA_ACTION_ANIM_SPEED, 1.0f);
            this.entityData.set(DATA_HEAD_ANIM_LOCKED, state == SkillState.DEATH);
            return;
        }
        boolean p2 = isInPhase2();
        float speed = speedOverride > 0.0f ? speedOverride : NightmareAttackTiming.getAnimSpeed(state, p2);
        float safeSpeed = Mth.clamp(speed, 0.5f, 2.0f);
        this.wingAegisWindowActive = false;
        this.shadowVanishInvulnerable = false;
        this.entityData.set(DATA_WING_DASHING, false);
        this.entityData.set(DATA_RESTING_KNEEL, false);
        this.entityData.set(DATA_HEAD_ANIM_LOCKED, true);
        this.entityData.set(DATA_ACTION_ANIM_SPEED, safeSpeed);
        this.entityData.set(DATA_SKILL_STATE, state.id);
        this.entityData.set(DATA_ACTION_NONCE, this.entityData.get(DATA_ACTION_NONCE) + 1);
    }

    public void startSkill(SkillState state) {
        startSkill(state, -1.0f);
    }

    public void setSkillState(SkillState state) {
        if (state == SkillState.IDLE || state == SkillState.DEATH) {
            this.entityData.set(DATA_SKILL_STATE, state.id);
            this.entityData.set(DATA_ACTION_ANIM_SPEED, 1.0f);
            this.entityData.set(DATA_HEAD_ANIM_LOCKED, state == SkillState.DEATH);
        } else {
            startSkill(state);
        }
    }

    public boolean isInPhase2() {
        return this.phase >= 2 || this.hasEnteredPhase2 || this.getSyncedPhase() >= 2;
    }

    public boolean isWingDashing() { return this.entityData.get(DATA_WING_DASHING); }
    public void setWingDashing(boolean dashing) { this.entityData.set(DATA_WING_DASHING, dashing); }
    public boolean isRestingKneel() { return this.entityData.get(DATA_RESTING_KNEEL); }
    public boolean isRealmActive() { return this.entityData.get(DATA_REALM_ACTIVE); }

    public void setWingAegisWindowActive(boolean active) { this.wingAegisWindowActive = active; }
    public boolean isWingAegisWindowActive() { return this.wingAegisWindowActive && getSkillState() == SkillState.GUARD_WING_AEGIS; }

    public void setShadowVanishInvulnerable(boolean invuln) { this.shadowVanishInvulnerable = invuln; }
    public boolean isShadowVanishInvulnerable() { return this.shadowVanishInvulnerable && getSkillState() == SkillState.COUNTER_SHADOW; }

    @Nullable public UUID getParryTargetUuid() { return this.parryTargetUuid; }
    @Nullable public UUID getShadowCounterTargetUuid() { return this.shadowCounterTargetUuid; }

    public boolean isHeadLockedByAnimation() {
        if (this.isRotationLocked() || !this.isAlive()) return true;
        if (this.entityData.get(DATA_HEAD_ANIM_LOCKED)) return true;
        if (isRestingKneel()) return true;
        return getSkillState() != SkillState.IDLE;
    }

    public void setHeadAnimationLocked(boolean locked) {
        this.entityData.set(DATA_HEAD_ANIM_LOCKED, locked);
    }

    public static boolean isDebugLoggingEnabled() {
        return debugLoggingEnabled || NightmareKnightConfig.get().debugRotationLogs;
    }

    public static void setDebugLoggingEnabled(boolean enabled) {
        debugLoggingEnabled = enabled;
    }

    public void logAttackTiming(String skillName, int swingIdx, double animTick, int rawServerTick,
                                float animSpeed, int winStart, int winEnd, int impactTick, String eventTag) {
        if (!isDebugLoggingEnabled()) return;
        AbyssalRpgMod.LOGGER.info(
                "[NightmareKnight#{} TIMING {}] skill={} swing={} animTick={} (raw={}, speed={}x) win=[{}..{}] impact={}",
                this.getId(), eventTag, skillName, swingIdx,
                String.format("%.2f", animTick), rawServerTick, String.format("%.2f", animSpeed),
                winStart, winEnd, impactTick);
    }

    public int getGlobalSkillRestTicks() { return this.globalSkillRestTicks; }

    public void setGlobalSkillRestTicks(int ticks) {
        this.globalSkillRestTicks = Math.max(0, ticks);
    }

    public int getMeleeComboCursor() { return this.meleeComboCursor; }

    public void advanceMeleeComboCursor() {
        this.meleeComboCursor = (this.meleeComboCursor + 1) % 6;
    }

    public int getSkillCooldown(SkillState state) {
        return this.skillCooldowns.getOrDefault(state, 0);
    }

    public boolean isSkillReady(SkillState state) {
        return getSkillCooldown(state) <= 0;
    }

    public void setSkillCooldown(SkillState state, int phase1Ticks) {
        int ticks;
        if (state == SkillState.SKILL_ECLIPSE) {
            ticks = Math.max(240, phase1Ticks);
        } else if (state == SkillState.GUARD_WING_AEGIS) {
            // Không rút ngắn hồi chiêu Khiên Cánh quá đà ở Phase 2 để tránh boss liên tục bật thủ!
            ticks = Math.max(240, phase1Ticks);
        } else if (state == SkillState.PARRY_DEFLECT) {
            ticks = Math.max(150, phase1Ticks);
        } else if (state == SkillState.COUNTER_SHADOW) {
            ticks = Math.max(200, phase1Ticks);
        } else if (isInPhase2()) {
            ticks = Math.max(24, (int) Math.round(phase1Ticks / NightmareKnightConfig.get().phase2StatMultiplier));
        } else {
            ticks = Math.max(24, phase1Ticks);
        }
        this.skillCooldowns.put(state, ticks);
    }

    public boolean isBlockedByRepeatLimit(SkillState candidate) {
        return candidate != SkillState.IDLE && candidate == this.lastSkill1 && candidate == this.lastSkill2;
    }

    public void recordUsedSkill(SkillState skill) {
        this.lastSkill2 = this.lastSkill1;
        this.lastSkill1 = skill;
    }

    public float scaledDamage(float phase1Damage) {
        if (isInPhase2()) {
            return (float) (phase1Damage * NightmareKnightConfig.get().phase2StatMultiplier);
        }
        return phase1Damage;
    }

    public void finishSkill(int restTicks) {
        this.wingAegisWindowActive = false;
        this.shadowVanishInvulnerable = false;
        this.entityData.set(DATA_HEAD_ANIM_LOCKED, false);
        this.entityData.set(DATA_ACTION_ANIM_SPEED, 1.0f);
        this.entityData.set(DATA_SKILL_STATE, SkillState.IDLE.id);
        this.globalSkillRestTicks = Math.max(6, restTicks);
        snapSyncPrevAngles();
    }

    public void playScaledSound(ServerLevel level, SoundEvent sound, float baseVolume, float pitch) {
        float vol = baseVolume * NightmareKnightConfig.get().soundRangeMultiplier;
        level.playSound(null, this.getX(), this.getY() + 6.0, this.getZ(), sound, SoundSource.HOSTILE, vol, pitch);
    }

    public void triggerScaledShake(ServerLevel level, double baseRadius, float intensity, int durationTicks) {
        double r = baseRadius * NightmareKnightConfig.get().screenShakeRadiusMultiplier;
        ModNetworking.sendShakeNearby(level, this.position(), r, intensity, durationTicks);
    }

    public Vec3 getSwordTipWorldPos() {
        if (this.level().isClientSide && this.clientSwordTipValid) {
            if (this.clientSwordTipDirty) {
                this.clientSwordTipPos = new Vec3(this.clientSwordTipX, this.clientSwordTipY, this.clientSwordTipZ);
                this.clientSwordTipDirty = false;
            }
            if (this.clientSwordTipPos.lengthSqr() > 1.0) {
                return this.clientSwordTipPos;
            }
        }
        return modelPointToWorld(-18.67f, 3.82f, -37.51f, getConfiguredScale());
    }

    public Vec3 getLeftHandWorldPos() {
        return modelPointToWorld(13.3f, 20.8f, -3.5f, getConfiguredScale());
    }

    public Vec3 getChestWorldPos() {
        return modelPointToWorld(0.0f, 34.0f, -4.0f, getConfiguredScale());
    }

    public void updateClientSwordTipPos(double x, double y, double z) {
        this.clientSwordTipX = x;
        this.clientSwordTipY = y;
        this.clientSwordTipZ = z;
        this.clientSwordTipValid = true;
        this.clientSwordTipDirty = true;
    }

    public void stepClientHeadTracking(float targetYawDeg, float targetPitchDeg, boolean locked, float dtSec) {
        stepClientHeadTrackWeight(locked, dtSec);
        float goalYaw = locked ? 0.0f : targetYawDeg;
        float goalPitch = locked ? 0.0f : targetPitchDeg;
        this.clientTrackedHeadYawDeg = Mth.clamp(
                SmoothAnimMath.expDampAngle(this.clientTrackedHeadYawDeg, goalYaw, 11.0f, dtSec), -40.0f, 40.0f);
        // Kẹp góc nhìn đầu: không bao giờ gục đầu cắm xuống ngực! (+4° cúi rất nhẹ nhìn người chơi)
        this.clientTrackedHeadPitchDeg = Mth.clamp(
                SmoothAnimMath.expDamp(this.clientTrackedHeadPitchDeg, goalPitch, 11.0f, dtSec), -14.0f, 22.0f);
    }

    public float getClientTrackedHeadYawDeg() { return this.clientTrackedHeadYawDeg; }
    public float getClientTrackedHeadPitchDeg() { return this.clientTrackedHeadPitchDeg; }

    public List<NightmareHitboxPartEntity> getActiveHitboxParts() { return this.hitboxParts; }

    // --- Đăng ký các đòn sóng kiếm / mưa đại kiếm / lãnh địa chạy trên server ---
    public void spawnSwordWaveHazard(Vec3 start, Vec3 dir, float speedPerTick, float halfWidth, float halfHeight,
                                     float damage, double knockBack, int lifetimeTicks) {
        this.activeWaves.add(new ActiveSwordWave(start, dir, speedPerTick, halfWidth, halfHeight, damage, knockBack, lifetimeTicks));
    }

    public void scheduleFallingSword(Vec3 impactPos, float damage, int skyTagId, int ticksUntilImpact) {
        this.activeFallingSwords.add(new ActiveFallingSword(impactPos, damage, skyTagId, ticksUntilImpact));
    }

    public void activateDarkDomain(Vec3 center, int durationTicks) {
        this.darkDomainCenter = center;
        this.darkDomainTicksLeft = Math.max(this.darkDomainTicksLeft, durationTicks);
        this.entityData.set(DATA_REALM_ACTIVE, true);
    }

    private void ensureAndSyncHitboxParts(ServerLevel level) {
        float scale = getConfiguredScale();
        float ratio = getScaleRatio();

        if (this.hitboxParts.size() != MULTIPART_SPECS.length) {
            discardAllHitboxParts();
            for (PartSpec spec : MULTIPART_SPECS) {
                NightmareHitboxPartEntity part = NightmareHitboxPartEntity.create(
                        level, this, spec.name(), spec.baseWidth() * ratio, spec.baseHeight() * ratio);
                this.hitboxParts.add(part);
            }
        }

        for (int i = 0; i < MULTIPART_SPECS.length; i++) {
            PartSpec spec = MULTIPART_SPECS[i];
            NightmareHitboxPartEntity part = this.hitboxParts.get(i);
            if (part == null || part.isRemoved()) {
                part = NightmareHitboxPartEntity.create(
                        level, this, spec.name(), spec.baseWidth() * ratio, spec.baseHeight() * ratio);
                this.hitboxParts.set(i, part);
            }
            part.setPartDimensions(spec.baseWidth() * ratio, spec.baseHeight() * ratio);
            Vec3 wp = modelPointToWorld(spec.modelX(), spec.modelY(), spec.modelZ(), scale);
            part.syncPositionFromBone(wp.x, wp.y, wp.z, this.yBodyRot);
        }
    }

    private void discardAllHitboxParts() {
        for (NightmareHitboxPartEntity part : this.hitboxParts) {
            if (part != null && !part.isRemoved()) {
                part.discard();
            }
        }
        this.hitboxParts.clear();
    }

    public boolean hurtFromPart(NightmareHitboxPartEntity part, DamageSource source, float amount) {
        if (this.level().isClientSide || !this.isAlive()) {
            return false;
        }
        long now = this.level().getGameTime();
        UUID attackerId = source.getEntity() != null ? source.getEntity().getUUID() : null;
        if (now == this.lastPartHitGameTick && attackerId != null && attackerId.equals(this.lastPartHitAttacker)) {
            return false;
        }
        this.lastPartHitGameTick = now;
        this.lastPartHitAttacker = attackerId;
        return this.hurt(source, amount);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isSpawningIn() || this.isTransitioningPhase() || isShadowVanishInvulnerable()) {
            return false;
        }
        if (source.is(DamageTypeTags.IS_FIRE)
                || source.is(DamageTypeTags.IS_DROWNING)
                || source.is(DamageTypeTags.IS_FALL)) {
            return false;
        }

        NightmareKnightConfig cfg = NightmareKnightConfig.get();
        boolean bypassInvuln = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        LivingEntity attacker = (source.getEntity() instanceof LivingEntity le && le != this) ? le : null;

        // === GUARD 1: KHIÊN CÁNH ÁC MA (Demonic Wing Aegis — giảm 80% sát thương trước mặt, phản 40% + đẩy lùi 6b!) ===
        if (!this.level().isClientSide && !bypassInvuln && isWingAegisWindowActive() && this.level() instanceof ServerLevel sl) {
            boolean frontal = true;
            if (attacker != null) {
                Vec3 toAtk = new Vec3(attacker.getX() - this.getX(), 0.0, attacker.getZ() - this.getZ());
                Vec3 fwd = horizontalLookDir();
                if (toAtk.lengthSqr() > 0.01) {
                    frontal = toAtk.normalize().dot(fwd) >= -0.25;
                }
            }
            if (frontal) {
                float rawIncoming = amount;
                amount *= (1.0f - cfg.wingAegisDamageReduction); // Giảm 80% sát thương!
                if (this.wingAegisReflectDebounceTicks <= 0) {
                    this.wingAegisReflectDebounceTicks = 14;
                    Vec3 fwd = horizontalLookDir();
                    Vec3 shieldPos = this.position().add(fwd.scale(4.2)).add(0.0, 4.0, 0.0);
                    ModNetworking.sendNightmareVfxNearby(sl, NightmareVfxPayload.KIND_AEGIS_REFLECT,
                            shieldPos, fwd, 6.5f, 14);
                    sl.playSound(null, this.getX(), this.getY() + 4.0, this.getZ(),
                            SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 2.2f, 0.72f);
                    playScaledSound(sl, ModSounds.NIGHTMARE_SLAM, 1.3f, 1.35f);
                    if (attacker != null && attacker.isAlive() && isValidBossVictim(attacker)) {
                        float reflected = Mth.clamp(rawIncoming * cfg.wingAegisReflectRatio, 3.0f, 24.0f);
                        KatanaCombatHandler.runUnparryableMagic(() ->
                                attacker.hurt(sl.damageSources().magic(), reflected));
                        Vec3 push = attacker.position().subtract(this.position());
                        Vec3 pushH = new Vec3(push.x, 0.0, push.z);
                        Vec3 pDir = pushH.lengthSqr() > 1e-4 ? pushH.normalize() : fwd;
                        // Đẩy bật vừa phải có debounce 14t để không bắn văng liên hoàn
                        attacker.setDeltaMovement(pDir.x * 0.95, 0.32, pDir.z * 0.95);
                        attacker.hurtMarked = true;
                    }
                }
            }
        }

        // === PARRY 2: ĐẠI KIẾM GẠT ĐÒN (chỉ kích khi bị đánh liên tiếp >= 3 hit -> "CLANG!" + nối Hit 4!) ===
        if (!this.level().isClientSide && !bypassInvuln && attacker != null
                && source.getDirectEntity() == attacker
                && this.distanceTo(attacker) <= 13.0
                && getSkillState() == SkillState.IDLE
                && isSkillReady(SkillState.PARRY_DEFLECT)
                && this.level() instanceof ServerLevel sl) {
            long now = sl.getGameTime();
            if (now - this.lastMeleeHitTick <= 50L) {
                this.consecutiveMeleeHits++;
            } else {
                this.consecutiveMeleeHits = 1;
            }
            this.lastMeleeHitTick = now;

            float effectiveParryChance = Math.min(0.24f, cfg.parryChance);
            if (this.consecutiveMeleeHits >= 3 && this.random.nextFloat() < effectiveParryChance) {
                this.consecutiveMeleeHits = 0;
                this.parryTargetUuid = attacker.getUUID();
                this.setSkillCooldown(SkillState.PARRY_DEFLECT, Math.max(160, cfg.parryCooldown));
                this.facePositionImmediately(attacker.position());
                this.startSkill(SkillState.PARRY_DEFLECT, 1.0f);

                Vec3 fwd = horizontalLookDir();
                Vec3 clashPos = this.position().add(fwd.scale(3.6)).add(0.0, 3.2, 0.0);
                ModNetworking.sendNightmareVfxNearby(sl, NightmareVfxPayload.KIND_PARRY_CLANG,
                        clashPos, fwd, 5.5f, 12);
                sl.playSound(null, clashPos.x, clashPos.y, clashPos.z,
                        ModSounds.KATANA_PARRY, SoundSource.HOSTILE, 2.4f, 0.88f);
                sl.playSound(null, clashPos.x, clashPos.y, clashPos.z,
                        SoundEvents.ANVIL_PLACE, SoundSource.HOSTILE, 1.8f, 1.55f);
                triggerScaledShake(sl, 18.0, 1.2f, 8);

                // Gạt vũ khí + đẩy nhẹ
                Vec3 push = attacker.position().subtract(this.position());
                Vec3 pushH = new Vec3(push.x, 0.0, push.z);
                Vec3 pDir = pushH.lengthSqr() > 1e-4 ? pushH.normalize() : fwd;
                attacker.setDeltaMovement(pDir.x * 0.65, 0.42, pDir.z * 0.65);
                attacker.hurtMarked = true;
                return false; // Chặn 100% sát thương đòn bị gạt!
            }
        }

        // === PHASE 2 DEATH-INTERCEPT (GIỮ NGUYÊN 100%!) ===
        if (!this.level().isClientSide && !this.hasEnteredPhase2 && !bypassInvuln) {
            float threshold = Math.max(1.0f, (float) (this.getMaxHealth() * cfg.phase2TriggerHpRatio));
            float estDmg = estimatePostArmorDamage(source, amount);
            if (this.getHealth() - estDmg <= threshold || this.getHealth() <= threshold) {
                triggerPhase2Transition(threshold);
                return false;
            }
        }

        float hpBefore = this.getHealth();
        boolean ok = super.hurt(source, amount);
        if (ok && !this.level().isClientSide) {
            this.outOfCombatTicks = 0;
            this.calmIdleTicks = 0;
            this.entityData.set(DATA_RESTING_KNEEL, false);
            float actualLost = Math.max(0.0f, hpBefore - this.getHealth());
            if (actualLost > 0.01f && this.isAlive() && !bypassInvuln) {
                trackBurstDamageAndShadowCounter(actualLost, attacker);
            }
        }
        return ok;
    }

    /** Theo dõi sát thương mất trong 2.0s (40t): vượt 15% máu -> kích hoạt Counter 3 (Bóng Ma Ác Mộng)! */
    private void trackBurstDamageAndShadowCounter(float lostHp, @Nullable LivingEntity attacker) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        NightmareKnightConfig cfg = NightmareKnightConfig.get();
        long now = sl.getGameTime();
        this.recentDamageEvents.add(new DamageEvent(now, lostHp));
        long cutoff = now - cfg.shadowCounterWindowTicks;
        float totalRecent = 0.0f;
        Iterator<DamageEvent> it = this.recentDamageEvents.iterator();
        while (it.hasNext()) {
            DamageEvent ev = it.next();
            if (ev.tick() < cutoff) {
                it.remove();
            } else {
                totalRecent += ev.amount();
            }
        }

        SkillState st = getSkillState();
        boolean canInterrupt = st != SkillState.PHASE_CHANGE && st != SkillState.DEATH
                && st != SkillState.SKILL_ECLIPSE && st != SkillState.COUNTER_SHADOW;
        LivingEntity counterTarget = attacker != null ? attacker : this.getTarget();
        if (canInterrupt && counterTarget != null && counterTarget.isAlive()
                && isSkillReady(SkillState.COUNTER_SHADOW)
                && totalRecent > this.getMaxHealth() * cfg.shadowCounterBurstHpRatio) {
            this.recentDamageEvents.clear();
            this.shadowCounterTargetUuid = counterTarget.getUUID();
            this.setSkillCooldown(SkillState.COUNTER_SHADOW, cfg.shadowCounterCooldown);
            this.startSkill(SkillState.COUNTER_SHADOW, 1.0f);
        }
    }

    @Override
    public void knockback(double strength, double x, double z) {
        // Kháng knockback 100%
    }

    private void triggerPhase2Transition(float minFloorHp) {
        NightmareKnightConfig cfg = NightmareKnightConfig.get();
        this.hasEnteredPhase2 = true;
        this.entityData.set(DATA_HAS_ENTERED_PHASE2, true);
        this.transitionStartHp = Math.max(1.0f, Math.min(this.getHealth(), minFloorHp));
        this.setHealth(this.transitionStartHp);

        this.transitionTotalTicks = cfg.phaseTransitionTicks;
        this.entityData.set(DATA_PHASE_TRANS_TICKS, this.transitionTotalTicks);
        this.recentDamageEvents.clear();

        lockCurrentRotation();
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        this.startSkill(SkillState.PHASE_CHANGE, 1.0f);

        if (this.level() instanceof ServerLevel sl) {
            playScaledSound(sl, ModSounds.NIGHTMARE_PHASE_CHANGE, 2.2f, 0.72f);
            triggerScaledShake(sl, 42.0, 2.6f, 45);
            ModNetworking.sendNightmareVfxNearby(sl, NightmareVfxPayload.KIND_FLAT_CIRCLE,
                    this.position(), Vec3.ZERO, 16.0f, 110);
            announceToNearbyWithRadius(sl, Component.literal(
                    "☠ NIGHTMARE KNIGHT gầm vang xé toạc chiến giáp — CUỒNG BẠO PHASE 2 THỨC TỈNH!"
            ).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), cfg.bossBarRadius);
        }
    }

    private void tickPhaseTransition(ServerLevel level) {
        int ticksLeft = this.entityData.get(DATA_PHASE_TRANS_TICKS);
        if (ticksLeft <= 0) {
            return;
        }
        NightmareKnightConfig cfg = NightmareKnightConfig.get();
        this.setDeltaMovement(Vec3.ZERO);
        this.getNavigation().stop();
        this.normalizeAnglesAndSyncPrev();

        float targetP2MaxHp = (float) (cfg.maxHealth * cfg.phase2StatMultiplier);
        if (getBossMaxHealth() < targetP2MaxHp - 1.0f) {
            setBossMaxHealth(targetP2MaxHp);
        }

        int elapsed = this.transitionTotalTicks - ticksLeft;
        float progress = Mth.clamp((float) elapsed / Math.max(1, this.transitionTotalTicks), 0.0f, 1.0f);

        float desiredHp = Mth.lerp(progress, this.transitionStartHp, targetP2MaxHp);
        if (desiredHp > this.getHealth()) {
            this.setHealth(Math.min(targetP2MaxHp, desiredHp));
        }

        int crackTick = Math.round(this.transitionTotalTicks * 0.35f);
        if (elapsed == crackTick) {
            this.entityData.set(DATA_ENRAGED_VISUAL, true);
            this.bossEvent.setColor(BossEvent.BossBarColor.RED);
            playScaledSound(level, ModSounds.NIGHTMARE_ROAR, 2.4f, 0.65f);
            triggerScaledShake(level, 48.0, 3.0f, 35);
            ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_PHASE_BURST,
                    this.position(), horizontalLookDir(), 20.0f, 40);
        }

        ticksLeft--;
        this.entityData.set(DATA_PHASE_TRANS_TICKS, ticksLeft);
        if (ticksLeft <= 0) {
            finalizePhase2Stats(true);
            this.finishSkill(20);
            playScaledSound(level, ModSounds.NIGHTMARE_SLAM, 2.2f, 0.70f);
            ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_SLAM_SHOCKWAVE,
                    this.position(), Vec3.ZERO, 24.0f, 18);
        }
    }

    public void finalizePhase2Stats(boolean healToFull) {
        NightmareKnightConfig cfg = NightmareKnightConfig.get();
        syncPhaseData(2);
        this.hasEnteredPhase2 = true;
        this.phase2StatsApplied = true;
        this.entityData.set(DATA_HAS_ENTERED_PHASE2, true);
        this.entityData.set(DATA_ENRAGED_VISUAL, true);
        this.bossEvent.setColor(BossEvent.BossBarColor.RED);

        float p2MaxHp = (float) (cfg.maxHealth * cfg.phase2StatMultiplier);
        setBossMaxHealth(p2MaxHp);
        if (healToFull) {
            this.setHealth(p2MaxHp);
        }

        float p2Def = (float) (cfg.defense * cfg.phase2StatMultiplier);
        setBossDefense(p2Def);

        double addMult = Math.max(0.0, cfg.phase2StatMultiplier - 1.0);
        applyPermanentMultiplier(Attributes.ATTACK_DAMAGE, PHASE2_DAMAGE_MOD_ID, addMult);
        applyPermanentMultiplier(Attributes.MOVEMENT_SPEED, PHASE2_SPEED_MOD_ID, addMult);
    }

    public Vec3 horizontalLookDir() {
        double rad = this.yBodyRot * Mth.DEG_TO_RAD;
        return new Vec3(-Math.sin(rad), 0.0, Math.cos(rad));
    }

    public boolean dealComboHit(LivingEntity target, DamageSource source, float amount) {
        return this.hurtComboHit(target, source, amount);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(this.level() instanceof ServerLevel sl)) return;
        NightmareKnightConfig cfg = NightmareKnightConfig.get();

        syncBossBarPlayers(sl, cfg.bossBarRadius);

        if (this.isSpawningIn()) {
            ensureAndSyncHitboxParts(sl);
            return;
        }

        SkillState curSkill = getSkillState();
        if (this.wingAegisReflectDebounceTicks > 0) this.wingAegisReflectDebounceTicks--;
        if (curSkill == SkillState.IDLE && !this.isTransitioningPhase()) {
            this.activeSkillWatchdogTicks = 0;
            if (this.globalSkillRestTicks > 0) this.globalSkillRestTicks--;
        } else if (curSkill != SkillState.PHASE_CHANGE && curSkill != SkillState.DEATH && !this.isTransitioningPhase()) {
            if (++this.activeSkillWatchdogTicks > 120) {
                this.activeSkillWatchdogTicks = 0;
                finishSkill(8);
            }
        }
        if (this.stuckRecoveryCooldown > 0) this.stuckRecoveryCooldown--;
        if (!this.skillCooldowns.isEmpty()) {
            for (Map.Entry<SkillState, Integer> e : this.skillCooldowns.entrySet()) {
                if (e.getValue() > 0) e.setValue(e.getValue() - 1);
            }
        }

        if (this.isTransitioningPhase()) {
            tickPhaseTransition(sl);
            ensureAndSyncHitboxParts(sl);
            return;
        }

        ensureAndSyncHitboxParts(sl);
        tickActiveSwordWaves(sl);
        tickActiveFallingSwords(sl);
        tickDarkDomain(sl, cfg);
        tickJaegerFootsteps(sl, cfg);
        tickCalmKneelState();

        if (cfg.terrainDamageEnabled && this.tickCount % 4 == 0 && this.getDeltaMovement().horizontalDistanceSqr() > 0.002) {
            clearSoftBlocksInPath(sl);
        }

        this.outOfCombatTicks = tickOutOfCombatRegen(
                sl, this.outOfCombatTicks,
                cfg.outOfCombatHealRadius, cfg.outOfCombatHealDelayTicks, cfg.outOfCombatHealPerSecond
        );

        tickStuckRecovery(sl);
    }

    /** Tự động chuyển sang Dáng Nghỉ / Canh Gác (`knight_rest_kneel`) khi ngoài giao tranh yên tĩnh > 2.5s! */
    private void tickCalmKneelState() {
        LivingEntity target = this.getTarget();
        boolean inCombat = (target != null && target.isAlive())
                || getSkillState() != SkillState.IDLE
                || this.getDeltaMovement().horizontalDistanceSqr() > 0.0025;
        if (inCombat) {
            this.calmIdleTicks = 0;
            if (isRestingKneel()) {
                this.entityData.set(DATA_RESTING_KNEEL, false);
            }
        } else {
            this.calmIdleTicks++;
            if (this.calmIdleTicks >= 50 && !isRestingKneel()) {
                this.entityData.set(DATA_RESTING_KNEEL, true);
            }
        }
    }

    private void tickActiveSwordWaves(ServerLevel level) {
        if (this.activeWaves.isEmpty()) return;
        Iterator<ActiveSwordWave> it = this.activeWaves.iterator();
        while (it.hasNext()) {
            ActiveSwordWave w = it.next();
            w.pos = w.pos.add(w.dir.scale(w.speedPerTick));
            w.ticksLeft--;

            AABB box = new AABB(
                    w.pos.x - w.halfWidth, w.pos.y - w.halfHeight, w.pos.z - w.halfWidth,
                    w.pos.x + w.halfWidth, w.pos.y + w.halfHeight, w.pos.z + w.halfWidth);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, this::isValidBossVictim)) {
                if (w.hitIds.add(victim.getUUID())) {
                    hurtComboHit(victim, level.damageSources().mobAttack(this), w.damage);
                    victim.setDeltaMovement(victim.getDeltaMovement().add(w.dir.x * w.knockBack, 0.42, w.dir.z * w.knockBack));
                    victim.hurtMarked = true;
                }
            }
            if (w.ticksLeft <= 0) {
                it.remove();
            }
        }
    }

    private void tickActiveFallingSwords(ServerLevel level) {
        if (this.activeFallingSwords.isEmpty()) return;
        Iterator<ActiveFallingSword> it = this.activeFallingSwords.iterator();
        while (it.hasNext()) {
            ActiveFallingSword sw = it.next();
            sw.ticksUntilImpact--;
            if (sw.ticksUntilImpact <= 0) {
                // Xóa ngay vòng phép 2D trên trời khi đại kiếm chạm mặt đất!
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_CLEAR_TAG,
                        sw.impactPos, Vec3.ZERO, 1.0f, sw.skyTagId);
                ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_SLAM_SHOCKWAVE,
                        sw.impactPos, Vec3.ZERO, 5.2f, 12);
                playScaledSound(level, ModSounds.NIGHTMARE_SLAM, 1.05f, 1.15f);

                double r = 4.5;
                AABB box = new AABB(sw.impactPos.x - r, sw.impactPos.y - 1.5, sw.impactPos.z - r,
                        sw.impactPos.x + r, sw.impactPos.y + 6.5, sw.impactPos.z + r);
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, this::isValidBossVictim)) {
                    if (Math.hypot(victim.getX() - sw.impactPos.x, victim.getZ() - sw.impactPos.z) <= r) {
                        hurtComboHit(victim, level.damageSources().mobAttack(this), sw.damage);
                        victim.setDeltaMovement(victim.getDeltaMovement().add(0.0, 0.55, 0.0));
                        victim.hurtMarked = true;
                    }
                }
                it.remove();
            }
        }
    }

    /** Lãnh Địa Hắc Ám (Skill 7): duy trì 18b magic circle + sinh vệt chém không gian ngẫu nhiên mỗi 10 tick! */
    private void tickDarkDomain(ServerLevel level, NightmareKnightConfig cfg) {
        if (this.darkDomainTicksLeft <= 0) {
            if (isRealmActive()) {
                this.entityData.set(DATA_REALM_ACTIVE, false);
            }
            return;
        }
        this.darkDomainTicksLeft--;
        double radius = cfg.darkDomainRadius;

        if (this.darkDomainTicksLeft % 10 == 0) {
            // Ưu tiên chọn vị trí quanh mục tiêu trong vòng phép 18b để tạo áp lực liên tục
            Vec3 slashPos = this.darkDomainCenter;
            LivingEntity target = this.getTarget();
            if (target != null && target.isAlive()
                    && target.position().distanceToSqr(this.darkDomainCenter) <= radius * radius) {
                double jitterR = 1.0 + this.random.nextDouble() * 3.5;
                double ang = this.random.nextDouble() * Math.PI * 2.0;
                slashPos = new Vec3(
                        target.getX() + Math.cos(ang) * jitterR,
                        target.getY() + 1.2,
                        target.getZ() + Math.sin(ang) * jitterR);
            } else {
                double rr = Math.sqrt(this.random.nextDouble()) * (radius - 2.0);
                double ang = this.random.nextDouble() * Math.PI * 2.0;
                slashPos = new Vec3(
                        this.darkDomainCenter.x + Math.cos(ang) * rr,
                        this.darkDomainCenter.y + 1.4,
                        this.darkDomainCenter.z + Math.sin(ang) * rr);
            }

            double yawRad = this.random.nextDouble() * Math.PI * 2.0;
            Vec3 dir = new Vec3(Math.cos(yawRad), 0.0, Math.sin(yawRad));
            int tiltDeg = this.random.nextInt(140) - 70;
            ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_DOMAIN_SLASH,
                    slashPos, dir, 6.5f, tiltDeg);
            level.playSound(null, slashPos.x, slashPos.y, slashPos.z,
                    ModSounds.NIGHTMARE_SLASH, SoundSource.HOSTILE, 1.0f, 1.25f + this.random.nextFloat() * 0.2f);

            float dmg = scaledDamage(cfg.darkDomainSlashDamage);
            AABB box = new AABB(slashPos.x - 3.6, slashPos.y - 2.0, slashPos.z - 3.6,
                    slashPos.x + 3.6, slashPos.y + 3.2, slashPos.z + 3.6);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, this::isValidBossVictim)) {
                hurtComboHit(victim, level.damageSources().mobAttack(this), dmg);
            }
        }
    }

    /** Bước chân uy áp khớp đúng chu kỳ `knight_walk` 1.60s (32 ticks -> đặt chân ở tick 8 & 24). */
    private void tickJaegerFootsteps(ServerLevel level, NightmareKnightConfig cfg) {
        boolean walking = this.isAlive() && this.onGround()
                && getSkillState() == SkillState.IDLE && !isWingDashing() && !isRestingKneel()
                && this.getDeltaMovement().horizontalDistanceSqr() > 0.0025;
        if (!walking) {
            this.walkStrideTicks = 0;
            return;
        }
        this.walkStrideTicks++;
        int phase = this.walkStrideTicks % 32;
        if (phase == 8 || phase == 24) {
            float pitch = (phase == 8) ? 0.44f : 0.48f;
            level.playSound(null, this.getX(), this.getY() + 1.0, this.getZ(),
                    ModSounds.NIGHTMARE_SLAM, SoundSource.HOSTILE, 0.85f * cfg.soundRangeMultiplier, pitch);
            if (cfg.footstepScreenShakeEnabled) {
                ModNetworking.sendShakeNearby(level, this.position(), 26.0, 0.30f, 4);
            }
        }
    }

    private void clearSoftBlocksInPath(ServerLevel level) {
        AABB box = this.getBoundingBox().inflate(1.2, 0.2, 1.2);
        int minX = Mth.floor(box.minX), maxX = Mth.floor(box.maxX);
        int minY = Mth.floor(box.minY), maxY = Mth.floor(Math.min(box.maxY + 2.0, level.getMaxBuildHeight() - 1));
        int minZ = Mth.floor(box.minZ), maxZ = Mth.floor(box.maxZ);
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        int broken = 0;
        for (int y = minY; y <= maxY && broken < 12; y++) {
            for (int x = minX; x <= maxX && broken < 12; x++) {
                for (int z = minZ; z <= maxZ && broken < 12; z++) {
                    mpos.set(x, y, z);
                    BlockState st = level.getBlockState(mpos);
                    if (st.isAir()) continue;
                    if (st.is(BlockTags.LEAVES) || st.is(BlockTags.FLOWERS) || st.is(BlockTags.REPLACEABLE)
                            || st.is(BlockTags.SNOW) || st.is(BlockTags.CLIMBABLE)) {
                        level.destroyBlock(mpos, false, this);
                        broken++;
                    }
                }
            }
        }
    }

    private void tickStuckRecovery(ServerLevel level) {
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive() || getSkillState() != SkillState.IDLE || this.isRotationLocked()) {
            this.stuckTicks = 0;
            this.lastProgressPos = this.position();
            return;
        }
        double distToTarget = this.distanceTo(target);
        if (distToTarget <= 11.0 || distToTarget > NightmareKnightConfig.get().detectionRadius) {
            this.stuckTicks = 0;
            this.lastProgressPos = this.position();
            return;
        }
        if (this.position().distanceToSqr(this.lastProgressPos) >= 1.2) {
            this.stuckTicks = 0;
            this.lastProgressPos = this.position();
            return;
        }

        this.stuckTicks++;
        if (this.stuckTicks >= 55 && this.stuckRecoveryCooldown <= 0) {
            this.stuckTicks = 0;
            this.stuckRecoveryCooldown = 100;
            Vec3 toTarget = target.position().subtract(this.position());
            Vec3 horiz = new Vec3(toTarget.x, 0.0, toTarget.z);
            Vec3 dir = horiz.lengthSqr() > 1e-4 ? horiz.normalize() : new Vec3(0, 0, 1);

            if (distToTarget <= 26.0 && this.onGround()) {
                this.setDeltaMovement(dir.x * 1.35, 1.05, dir.z * 1.35);
                this.hurtMarked = true;
                playScaledSound(level, ModSounds.NIGHTMARE_LEAP, 1.6f, 0.78f);
            } else {
                double step = Math.min(16.0, Math.max(8.0, distToTarget - 9.0));
                Vec3 desired = this.position().add(dir.scale(step));
                Vec3 safe = findSafeLandingPosition(level, desired, this.position(), 8);
                if (safe.distanceToSqr(this.position()) > 4.0) {
                    ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_SHADOW_AFTERIMAGE,
                            this.position(), dir, 4.0f, 16);
                    this.teleportTo(safe.x, safe.y, safe.z);
                    facePositionImmediately(target.position());
                    ModNetworking.sendNightmareVfxNearby(level, NightmareVfxPayload.KIND_SLAM_SHOCKWAVE,
                            safe, dir, 9.0f, 12);
                    playScaledSound(level, ModSounds.NIGHTMARE_REALM, 1.5f, 0.85f);
                }
            }
            this.lastProgressPos = this.position();
        }
    }

    @Override
    protected boolean shouldDropLoot() {
        // Bắt buộc CHỈ rơi loot khi đã vượt qua Phase 2 thực sự!
        return this.hasEnteredPhase2 && super.shouldDropLoot();
    }

    @Override
    public void die(DamageSource source) {
        this.setSkillState(SkillState.DEATH);
        this.setHeadAnimationLocked(true);
        discardAllHitboxParts();
        this.activeWaves.clear();
        this.activeFallingSwords.clear();
        this.darkDomainTicksLeft = 0;
        this.entityData.set(DATA_REALM_ACTIVE, false);
        if (this.level() instanceof ServerLevel sl) {
            playScaledSound(sl, ModSounds.NIGHTMARE_DEATH, 2.5f, 0.72f);
            triggerScaledShake(sl, 56.0, 2.8f, 40);
        }
        super.die(source);
    }

    @Override
    public void remove(RemovalReason reason) {
        discardAllHitboxParts();
        super.remove(reason);
    }

    @Override protected SoundEvent getAmbientSound() { return ModSounds.NIGHTMARE_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.IRON_GOLEM_HURT; }
    @Override protected SoundEvent getDeathSound() { return ModSounds.NIGHTMARE_DEATH; }
    @Override protected float getSoundVolume() { return 1.6f * NightmareKnightConfig.get().soundRangeMultiplier; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        saveSharedGeoBossData(tag);
        tag.putBoolean("NightmarePhase2Applied", this.phase2StatsApplied);
        tag.putInt("NightmareDomainTicks", this.darkDomainTicksLeft);
        tag.putInt("NightmareUltimateCd", getSkillCooldown(SkillState.SKILL_ECLIPSE));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        loadSharedGeoBossData(tag, null, null, null, null, null, null);
        this.phase2StatsApplied = tag.getBoolean("NightmarePhase2Applied");
        this.darkDomainTicksLeft = Math.max(0, tag.getInt("NightmareDomainTicks"));
        this.entityData.set(DATA_REALM_ACTIVE, this.darkDomainTicksLeft > 0);
        if (tag.contains("NightmareUltimateCd")) {
            this.skillCooldowns.put(SkillState.SKILL_ECLIPSE, Math.max(0, tag.getInt("NightmareUltimateCd")));
        }

        if (this.hasEnteredPhase2 && !this.isTransitioningPhase()) {
            float savedHp = this.getHealth();
            finalizePhase2Stats(false);
            this.setHealth(Mth.clamp(savedHp, 1.0f, this.getMaxHealth()));
        } else if (getBossDefense() <= 0.0f) {
            setBossDefense(NightmareKnightConfig.get().defense);
        }
        if (!this.isTransitioningPhase() && this.isAlive()) {
            finishSkill(10);
        }
        this.snapSyncPrevAngles();
    }

    /**
     * MỘT AnimationController duy nhất (`"main"`) không bao giờ trả PlayState.STOP ->
     * 0.00-tick đồng bộ sát thương, chuyển đổi cực mượt về `knight_combat_idle` / `knight_rest_kneel` / `knight_wing_dash`!
     */
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 3, state -> {
            if (!this.isAlive() || getSkillState() == SkillState.DEATH) {
                return state.setAndContinue(ANIM_DEATH);
            }
            SkillState skill = getSkillState();
            if (skill != SkillState.IDLE) {
                int nonce = getActionNonce();
                if (nonce != this.lastClientActionNonce) {
                    this.lastClientActionNonce = nonce;
                    state.getController().forceAnimationReset();
                }
                return state.setAndContinue(rawAnimationForSkill(skill));
            }
            if (isRestingKneel()) {
                return state.setAndContinue(ANIM_REST_KNEEL);
            }
            if (isWingDashing()) {
                return state.setAndContinue(ANIM_WING_DASH);
            }
            if (state.isMoving() || this.getDeltaMovement().horizontalDistanceSqr() > 0.0022) {
                return state.setAndContinue(ANIM_WALK);
            }
            return state.setAndContinue(ANIM_COMBAT_IDLE);
        }).setAnimationSpeedHandler(animatable ->
                animatable.getSkillState() != SkillState.IDLE
                        ? (double) animatable.getSyncedActionAnimSpeed()
                        : 1.0));
    }

    private static RawAnimation rawAnimationForSkill(SkillState skill) {
        return switch (skill) {
            case AERIAL_VAULT -> ANIM_AERIAL_VAULT;
            case MELEE_WIDE_SWEEP -> ANIM_MELEE_WIDE_SWEEP;
            case MELEE_RISING_CLEAVE -> ANIM_MELEE_RISING;
            case MELEE_EXEC_SLAM -> ANIM_MELEE_EXEC_SLAM;
            case MELEE_LUNGE_THRUST -> ANIM_MELEE_LUNGE_THRUST;
            case MELEE_WING_WHIRLWIND -> ANIM_MELEE_WHIRLWIND;
            case MELEE_DOOM_CROSS -> ANIM_MELEE_DOOM_CROSS;
            case SKILL_CRESCENT_WAVE -> ANIM_SKILL_CRESCENT;
            case SKILL_CROSS_BARRAGE -> ANIM_SKILL_CROSS_BARRAGE;
            case SKILL_SWORD_RAIN -> ANIM_SKILL_SWORD_RAIN;
            case SKILL_METEOR_SLAM -> ANIM_SKILL_METEOR_SLAM;
            case SKILL_WING_CHARGE -> ANIM_SKILL_WING_CHARGE;
            case SKILL_SOUL_GRASP -> ANIM_SKILL_SOUL_GRASP;
            case SKILL_DARK_DOMAIN -> ANIM_SKILL_DARK_DOMAIN;
            case SKILL_ECLIPSE -> ANIM_SKILL_ECLIPSE;
            case GUARD_WING_AEGIS -> ANIM_GUARD_WING_AEGIS;
            case PARRY_DEFLECT -> ANIM_PARRY_DEFLECT;
            case COUNTER_SHADOW -> ANIM_COUNTER_SHADOW;
            case PHASE_CHANGE -> ANIM_PHASE_CHANGE;
            case DEATH -> ANIM_DEATH;
            default -> ANIM_COMBAT_IDLE;
        };
    }

    /**
     * MoveControl mượt không bao giờ quay vòng tròn (turnBrake khi góc lệch > 50° + né tường cao).
     */
    public static final class NightmareSmoothMoveControl extends MoveControl {
        private final NightmareKnightBossEntity boss;

        public NightmareSmoothMoveControl(NightmareKnightBossEntity boss) {
            super(boss);
            this.boss = boss;
        }

        @Override
        public void tick() {
            if (boss.isRotationLocked() || boss.getSkillState() != SkillState.IDLE) {
                boss.setZza(0.0f);
                boss.setXxa(0.0f);
                return;
            }
            if (this.operation != Operation.MOVE_TO) {
                boss.setZza(0.0f);
                boss.setXxa(0.0f);
                return;
            }
            this.operation = Operation.WAIT;

            double dx = this.wantedX - boss.getX();
            double dz = this.wantedZ - boss.getZ();
            double horizSq = dx * dx + dz * dz;
            if (horizSq < 0.36) {
                boss.setZza(0.0f);
                return;
            }

            Vec3 desiredDir = new Vec3(dx, 0.0, dz).normalize();
            Vec3 steerDir = computeObstacleAwareSteer(desiredDir);

            float targetYaw = (float) (Mth.atan2(steerDir.z, steerDir.x) * Mth.RAD_TO_DEG) - 90.0f;
            float yawDiff = Math.abs(Mth.wrapDegrees(targetYaw - boss.getYRot()));

            boss.smoothRotateToward(steerDir, 7.5f, (float) NightmareKnightConfig.get().phase2TurnSpeedMultiplier);

            float baseSpeed = (float) (this.speedModifier * boss.getAttributeValue(Attributes.MOVEMENT_SPEED));
            // Phanh mượt khi góc quay lớn để boss thân khổng lồ không quay vòng tròn quanh người chơi!
            float turnBrake = yawDiff > 55.0f ? Mth.clamp(1.0f - (yawDiff - 55.0f) / 110.0f, 0.25f, 1.0f) : 1.0f;
            float effSpeed = baseSpeed * turnBrake;
            boss.setSpeed(effSpeed);
            boss.setZza(effSpeed);

            if (boss.onGround() && isStepOrObstacleAhead(steerDir)) {
                boss.getJumpControl().jump();
            }
        }

        private Vec3 computeObstacleAwareSteer(Vec3 desiredDir) {
            if (!isTallWallAhead(desiredDir, 3.2)) {
                return desiredDir;
            }
            Vec3 left = rotateY(desiredDir, Math.toRadians(55.0));
            Vec3 right = rotateY(desiredDir, Math.toRadians(-55.0));
            boolean leftBlocked = isTallWallAhead(left, 3.5);
            boolean rightBlocked = isTallWallAhead(right, 3.5);
            if (!leftBlocked && rightBlocked) return left;
            if (!rightBlocked && leftBlocked) return right;
            return (boss.getId() % 2 == 0) ? left : right;
        }

        private boolean isStepOrObstacleAhead(Vec3 dir) {
            Level level = boss.level();
            BlockPos ahead = BlockPos.containing(
                    boss.getX() + dir.x * 2.6,
                    boss.getY() + 0.5,
                    boss.getZ() + dir.z * 2.6);
            boolean footBlocked = !level.getBlockState(ahead).getCollisionShape(level, ahead).isEmpty();
            boolean midOpen = level.getBlockState(ahead.above(4)).getCollisionShape(level, ahead.above(4)).isEmpty();
            return footBlocked && midOpen;
        }

        private boolean isTallWallAhead(Vec3 dir, double dist) {
            Level level = boss.level();
            BlockPos base = BlockPos.containing(
                    boss.getX() + dir.x * dist,
                    boss.getY() + 1.0,
                    boss.getZ() + dir.z * dist);
            int solidCount = 0;
            for (int y = 0; y < 5; y++) {
                BlockPos p = base.above(y);
                BlockState st = level.getBlockState(p);
                if (!st.getCollisionShape(level, p).isEmpty() && !st.is(BlockTags.LEAVES)) {
                    solidCount++;
                }
            }
            return solidCount >= 4;
        }
    }
}
