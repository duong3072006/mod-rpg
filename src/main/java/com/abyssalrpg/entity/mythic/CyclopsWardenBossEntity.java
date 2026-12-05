package com.abyssalrpg.entity.mythic;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.entity.mythic.cyclops.CyclopsSkillGoals;
import com.abyssalrpg.entity.vfx.ShockwaveRingEntity;
import com.abyssalrpg.network.CyclopsVfxPayload;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.util.SmoothAnimMath;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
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
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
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
 * MINI-BOSS CYCLOPS WARDEN — Khổng Lồ Giam Tù v3 (`abyssalrpg:cyclops_warden`):
 * - Dáng đứng uy vệ (`idle`, kẹp góc đầu <= +15°), di chuyển nặng nề (`walk`) & chạy nước rút húc vai lồng sắt (`sprint`).
 * - Combo 4 nhịp: Hoành Tảo Chùy Gai Ngang, Đấm Móc Tay Trái, Đập Chùy Dọc Xuống Đất, Húc Vai Lồng Giam Sắt
 *   (mọi đòn đều tự hồi về đúng tư thế `idle` ở 0.35s cuối, tầm kích hoạt mở rộng 2.5x).
 * - 3 Kỹ năng vòng phép 2D kiểu Fairy Tail màu cam đỏ:
 *   1. Địa Chấn Thiết Chùy (5 mũi gai đá nhọn theo đường thẳng 18 blocks)
 *   2. Hắc Ngục Triệu Hồi (vòng phép cảnh báo dưới chân mục tiêu -> giam cầm/làm chậm 2.0s)
 *   3. Cuồng Nộ Khổng Lồ (gầm đẩy lùi 8 blocks + cường hóa đòn đánh thường phóng thêm vệt sóng đất!)
 * - Đỡ đòn & Phản công: Đưa chùy gai trước ngực giảm 70% sát thương + phản đòn đấm móc; dậm chân sóng đẩy lùi khi bị đánh sau lưng!
 * - Giữ nguyên cơ chế giải thoát Dân Làng khỏi lồng sắt khi bị tiêu diệt!
 */
public class CyclopsWardenBossEntity extends AbstractGeoMythicBoss {
    public static final float RENDER_SCALE = 1.40f;
    public static final float HITBOX_WIDTH = 2.55f;
    public static final float HITBOX_HEIGHT = 4.65f;
    public static final float HITBOX_EYE_HEIGHT = 3.85f;

    public static final float BASE_MAX_HEALTH = 1000.0f;
    public static final float BASE_DEFENSE = 10.0f;
    public static final double BASE_ATTACK_DAMAGE = 10.0;

    // --- Tên bone khớp 100% cyclops_warden.geo.json (55 bones) ---
    public static final String NECK_BONE = "neck";
    public static final String HEAD_BONE = "head";
    public static final String EYELID_UP_BONE = "eyelid_up";
    public static final String EYELID_LO_BONE = "eyelid_lo";
    public static final String CHAIN_1_BONE = "chain_1";
    public static final String CHAIN_2_BONE = "chain_2";
    public static final String CHAIN_3_BONE = "chain_3";
    public static final String CAGE_BODY_BONE = "cage_body";
    public static final String CAGE_DOOR_BONE = "cage_door";
    public static final String PRISONER_BONE = "prisoner";
    public static final String PRISONER_HEAD_BONE = "prisoner_head";
    public static final String KILT_FRONT_C_BONE = "kilt_front_c";
    public static final String KILT_FRONT_L_BONE = "kilt_front_l";
    public static final String KILT_FRONT_R_BONE = "kilt_front_r";
    public static final String KILT_SIDE_L_BONE = "kilt_side_l";
    public static final String KILT_SIDE_R_BONE = "kilt_side_r";
    public static final String KILT_BACK_BONE = "kilt_back";

    public static final int COLOR_EARTH_SHOCK = 0xFF551A;
    public static final int COLOR_CRIMSON_EYE = 0xE82424;
    public static final int COLOR_LIBERATION_GOLD = 0xFFD24A;

    private static final ResourceLocation PHASE2_SPEED_MOD_ID = AbyssalRpgMod.id("cyclops_warden_p2_speed");

    // --- 14 Animation GeckoLib 4.8.3 (1 controller "main" thống nhất, 0-tick lag) ---
    private static final RawAnimation ANIM_IDLE          = RawAnimation.begin().thenLoop("animation.cyclops_warden.idle");
    private static final RawAnimation ANIM_WALK          = RawAnimation.begin().thenLoop("animation.cyclops_warden.walk");
    private static final RawAnimation ANIM_SPRINT        = RawAnimation.begin().thenLoop("animation.cyclops_warden.sprint");
    private static final RawAnimation ANIM_EMERGE        = RawAnimation.begin().thenPlayAndHold("animation.cyclops_warden.emerge");
    private static final RawAnimation ANIM_DEATH         = RawAnimation.begin().thenPlayAndHold("animation.cyclops_warden.death");

    private static final RawAnimation ANIM_MACE_SWEEP    = RawAnimation.begin().thenPlay("animation.cyclops_warden.melee_mace_sweep");
    private static final RawAnimation ANIM_LEFT_HOOK     = RawAnimation.begin().thenPlay("animation.cyclops_warden.melee_left_hook");
    private static final RawAnimation ANIM_MACE_SLAM     = RawAnimation.begin().thenPlay("animation.cyclops_warden.melee_mace_slam");
    private static final RawAnimation ANIM_CAGE_BASH     = RawAnimation.begin().thenPlay("animation.cyclops_warden.melee_cage_bash");

    private static final RawAnimation ANIM_SEISMIC_MACE  = RawAnimation.begin().thenPlay("animation.cyclops_warden.skill_seismic_mace");
    private static final RawAnimation ANIM_DARK_PRISON   = RawAnimation.begin().thenPlay("animation.cyclops_warden.skill_dark_prison");
    private static final RawAnimation ANIM_GIANTS_RAMPAGE= RawAnimation.begin().thenPlay("animation.cyclops_warden.skill_giants_rampage");

    private static final RawAnimation ANIM_GUARD_BLOCK   = RawAnimation.begin().thenPlay("animation.cyclops_warden.guard_mace_block");
    private static final RawAnimation ANIM_BACK_STOMP    = RawAnimation.begin().thenPlay("animation.cyclops_warden.counter_back_stomp");

    private static final int DEATH_DURATION_TICKS = 40;
    private static final int CAGE_BREAK_DEATH_TICK = 14;

    public enum SkillState {
        IDLE(0),
        // Combo 4 nhịp đánh thường
        MELEE_MACE_SWEEP(1),     // Hit 1: Hoành tảo chùy gai ngang
        MELEE_LEFT_HOOK(2),      // Hit 2: Đấm móc tay trái
        MELEE_MACE_SLAM(3),      // Hit 3: Đập chùy dọc xuống đất
        MELEE_CAGE_BASH(4),      // Hit 4: Húc vai lồng giam sắt
        // 3 Kỹ năng đặc trưng
        SKILL_SEISMIC_MACE(5),   // Skill 1: Địa Chấn Thiết Chùy (5 mũi gai đá 18b)
        SKILL_DARK_PRISON(6),    // Skill 2: Hắc Ngục Triệu Hồi (giam cầm/làm chậm 2s)
        SKILL_GIANTS_RAMPAGE(7), // Skill 3: Cuồng Nộ Khổng Lồ (đẩy lùi 8b + cường hóa sóng đất)
        // Đỡ đòn & Phản công
        GUARD_MACE_BLOCK(8),     // Đưa chùy gai trước ngực (-70% dmg + phản đấm móc)
        COUNTER_BACK_STOMP(9),   // Dậm chân sóng đẩy lùi khi bị đánh sau lưng
        DEATH(10);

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
            SynchedEntityData.defineId(CyclopsWardenBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION_NONCE =
            SynchedEntityData.defineId(CyclopsWardenBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_ACTION_ANIM_SPEED =
            SynchedEntityData.defineId(CyclopsWardenBossEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_SPRINTING =
            SynchedEntityData.defineId(CyclopsWardenBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_RAMPAGE_ACTIVE =
            SynchedEntityData.defineId(CyclopsWardenBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_PRISONER_RELEASED =
            SynchedEntityData.defineId(CyclopsWardenBossEntity.class, EntityDataSerializers.BOOLEAN);

    private final EnumMap<SkillState, Integer> skillCooldowns = new EnumMap<>(SkillState.class);
    private final List<PendingStoneSpike> pendingSpikes = new ArrayList<>();
    private final List<ActiveGroundWave> activeGroundWaves = new ArrayList<>();
    private final List<DarkPrisonHold> activePrisons = new ArrayList<>();

    private int globalSkillRestTicks = 16;
    private int meleeComboCursor = 0; // 0..3 xoay vòng Combo 4 nhịp mượt mà
    private SkillState lastSkill = SkillState.IDLE;
    private int rampageTicksLeft = 0;
    private boolean maceGuardWindowActive = false;
    private int activeSkillWatchdogTicks = 0;
    private boolean prisonerReleased = false;
    private boolean phase2Applied = false;
    private int walkStrideTicks = 0;

    // Client-only smooth state
    private int lastClientActionNonce = -1;
    private float clientHeadYawDeg = 0.0f;
    private float clientHeadPitchDeg = 0.0f;
    private int clientReleaseTick = -1;

    private static final class PendingStoneSpike {
        final Vec3 pos;
        final float damage;
        int delayTicks;

        PendingStoneSpike(Vec3 pos, float damage, int delayTicks) {
            this.pos = pos;
            this.damage = damage;
            this.delayTicks = delayTicks;
        }
    }

    private static final class ActiveGroundWave {
        Vec3 pos;
        final Vec3 dir;
        final float speedPerTick;
        final float damage;
        int ticksLeft;
        final Set<UUID> hitIds = new HashSet<>();

        ActiveGroundWave(Vec3 start, Vec3 dir, float speedPerTick, float damage, int lifetimeTicks) {
            this.pos = start;
            this.dir = dir;
            this.speedPerTick = speedPerTick;
            this.damage = damage;
            this.ticksLeft = lifetimeTicks;
        }
    }

    private static final class DarkPrisonHold {
        final UUID victimUuid;
        final Vec3 anchorPos;
        int ticksLeft;

        DarkPrisonHold(UUID victimUuid, Vec3 anchorPos, int ticksLeft) {
            this.victimUuid = victimUuid;
            this.anchorPos = anchorPos;
            this.ticksLeft = ticksLeft;
        }
    }

    @SuppressWarnings("this-escape")
    public CyclopsWardenBossEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level, BossEvent.BossBarColor.YELLOW);
        this.moveControl = new CyclopsSmoothMoveControl(this);
        this.xpReward = 380;
        initializeBossHealth(BASE_MAX_HEALTH);
        setBossDefense(BASE_DEFENSE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SKILL_STATE, SkillState.IDLE.id);
        builder.define(DATA_ACTION_NONCE, 0);
        builder.define(DATA_ACTION_ANIM_SPEED, 1.0f);
        builder.define(DATA_SPRINTING, false);
        builder.define(DATA_RAMPAGE_ACTIVE, false);
        builder.define(DATA_PRISONER_RELEASED, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new BossLockGoal(this));
        this.goalSelector.addGoal(0, new FloatGoal(this));
        CyclopsSkillGoals.registerAll(this, this.goalSelector);
        this.goalSelector.addGoal(5, new SafeLookAtPlayerGoal(this, 36.0f));
        this.goalSelector.addGoal(6, new SafeRandomLookGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new LargeGeoGroundNavigation(this, level);
    }

    @Override
    protected int getDefaultSpawnEggFloor() {
        return 6;
    }

    @Override
    public float getColossalScale(int floor) {
        return 1.0f;
    }

    @Override
    protected Component getStandaloneBossTitle() {
        return Component.literal("⛓ Cyclops Warden — Khổng Lồ Giam Tù ⛓")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
    }

    public static AttributeSupplier.Builder createBossAttributes() {
        return createBaseBossAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0)
                .add(Attributes.ATTACK_DAMAGE, BASE_ATTACK_DAMAGE)
                .add(Attributes.ARMOR, BASE_DEFENSE)
                .add(Attributes.ARMOR_TOUGHNESS, 4.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.STEP_HEIGHT, 1.6)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.92);
    }

    @Override
    public void configureForFloor(int floor, BlockPos arenaCenter, boolean dungeonBoss) {
        super.configureForFloor(floor, arenaCenter, dungeonBoss);
        initializeBossHealth(BASE_MAX_HEALTH);
        setBossDefense(BASE_DEFENSE);
        setAttr(Attributes.ATTACK_DAMAGE, BASE_ATTACK_DAMAGE);
        setAttr(Attributes.ARMOR, BASE_DEFENSE);
        setAttr(Attributes.ARMOR_TOUGHNESS, 4.0);
        setAttr(Attributes.MOVEMENT_SPEED, 0.32);
        setAttr(Attributes.FOLLOW_RANGE, 48.0);
        setAttr(Attributes.STEP_HEIGHT, 1.6);
        setAttr(Attributes.SCALE, 1.0);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(4.0, 2.8, 4.0);
    }

    public SkillState getSkillState() {
        return SkillState.byId(this.entityData.get(DATA_SKILL_STATE));
    }

    public float getSyncedActionAnimSpeed() {
        float s = this.entityData.get(DATA_ACTION_ANIM_SPEED);
        return Float.isFinite(s) && s >= 0.5f ? s : 1.0f;
    }

    public boolean isSprintingState() { return this.entityData.get(DATA_SPRINTING); }
    public void setSprintingState(boolean sprinting) { this.entityData.set(DATA_SPRINTING, sprinting); }
    public boolean isRampageActive() { return this.rampageTicksLeft > 0 || this.entityData.get(DATA_RAMPAGE_ACTIVE); }
    public boolean isPrisonerReleased() { return this.prisonerReleased || this.entityData.get(DATA_PRISONER_RELEASED); }
    public boolean isMaceGuardWindowActive() { return this.maceGuardWindowActive && getSkillState() == SkillState.GUARD_MACE_BLOCK; }
    public void setMaceGuardWindowActive(boolean active) { this.maceGuardWindowActive = active; }

    /** Khởi chạy kỹ năng NGUYÊN TỬ trong đúng 1 tick Server -> 0.00-tick lag! */
    public void startSkill(SkillState state, float speedOverride) {
        if (state == SkillState.IDLE || state == SkillState.DEATH) {
            this.maceGuardWindowActive = false;
            this.entityData.set(DATA_SKILL_STATE, state.id);
            this.entityData.set(DATA_ACTION_ANIM_SPEED, 1.0f);
            return;
        }
        float speed = speedOverride > 0.0f ? speedOverride : (isRampageActive() ? 1.15f : 1.0f);
        this.maceGuardWindowActive = false;
        this.entityData.set(DATA_SPRINTING, false);
        this.entityData.set(DATA_ACTION_ANIM_SPEED, Mth.clamp(speed, 0.5f, 1.8f));
        this.entityData.set(DATA_SKILL_STATE, state.id);
        this.entityData.set(DATA_ACTION_NONCE, this.entityData.get(DATA_ACTION_NONCE) + 1);
    }

    public void startSkill(SkillState state) {
        startSkill(state, -1.0f);
    }

    public void finishSkill(int restTicks) {
        this.maceGuardWindowActive = false;
        this.entityData.set(DATA_ACTION_ANIM_SPEED, 1.0f);
        this.entityData.set(DATA_SKILL_STATE, SkillState.IDLE.id);
        this.globalSkillRestTicks = Math.max(6, restTicks);
        snapSyncPrevAngles();
    }

    public int getGlobalSkillRestTicks() { return this.globalSkillRestTicks; }
    public int getMeleeComboCursor() { return this.meleeComboCursor; }
    public void advanceMeleeComboCursor() { this.meleeComboCursor = (this.meleeComboCursor + 1) % 4; }
    public SkillState getLastSkill() { return this.lastSkill; }
    public void recordUsedSkill(SkillState st) { this.lastSkill = st; }
    public int getSkillCooldown(SkillState st) { return this.skillCooldowns.getOrDefault(st, 0); }
    public boolean isSkillReady(SkillState st) { return getSkillCooldown(st) <= 0; }
    public void setSkillCooldown(SkillState st, int ticks) { this.skillCooldowns.put(st, Math.max(20, ticks)); }

    public Vec3 horizontalLookDir() {
        double rad = this.yBodyRot * Mth.DEG_TO_RAD;
        return new Vec3(-Math.sin(rad), 0.0, Math.cos(rad));
    }

    public boolean dealComboHit(LivingEntity victim, DamageSource source, float amount) {
        return this.hurtComboHit(victim, source, amount);
    }

    public void activateRampage(int durationTicks) {
        this.rampageTicksLeft = Math.max(this.rampageTicksLeft, durationTicks);
        this.entityData.set(DATA_RAMPAGE_ACTIVE, true);
    }

    public void scheduleStoneSpike(Vec3 pos, float damage, int delayTicks) {
        this.pendingSpikes.add(new PendingStoneSpike(pos, damage, delayTicks));
    }

    public void addDarkPrisonHold(LivingEntity victim, Vec3 anchorPos, int durationTicks) {
        this.activePrisons.removeIf(h -> h.victimUuid.equals(victim.getUUID()));
        this.activePrisons.add(new DarkPrisonHold(victim.getUUID(), anchorPos, durationTicks));
    }

    /** Khi đang trong trạng thái Cuồng Nộ Khổng Lồ, mọi đòn đánh thường phóng thêm 1 vệt sóng đất tới trước! */
    public void maybeSpawnRampageGroundWave(ServerLevel level, Vec3 forward) {
        if (!isRampageActive()) return;
        Vec3 start = this.position().add(forward.scale(2.2)).add(0.0, 0.25, 0.0);
        float waveDmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.85f;
        this.activeGroundWaves.add(new ActiveGroundWave(start, forward, 16.0f / 12.0f, waveDmg, 12));
        ModNetworking.sendCyclopsVfxNearby(level, CyclopsVfxPayload.KIND_GROUND_WAVE,
                start, forward, 16.0f, 12);
        level.playSound(null, start.x, start.y, start.z,
                SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 1.3f, 0.72f);
    }

    public float getClientCageDoorOpenProgress(float partialTick) {
        if (!isPrisonerReleased()) {
            this.clientReleaseTick = -1;
            return 0.0f;
        }
        if (this.clientReleaseTick < 0) {
            this.clientReleaseTick = this.tickCount;
        }
        float elapsed = (this.tickCount - this.clientReleaseTick) + partialTick;
        float u = Mth.clamp(elapsed / 8.0f, 0.0f, 1.0f);
        return 1.0f - (1.0f - u) * (1.0f - u) * (1.0f - u);
    }

    public boolean isHeadLockedByAnimation() {
        if (!this.isAlive() || this.isSpawningIn() || this.isTransitioningPhase() || this.isRotationLocked()) {
            return true;
        }
        return getSkillState() != SkillState.IDLE;
    }

    // Trạng thái mượt độc lập FPS cho khố da, xích lồng sắt và mắt Cyclops (tránh nhảy pha sin!)
    private float clientSmoothSpeedFactor = 0.0f;
    private float clientSmoothSkillBoost = 1.0f;
    private float clientSmoothSquint = 0.0f;
    private float clientClothPhase = 0.0f;

    public float stepClientClothState(float rawSpeedFactor, float targetSkillBoost, float targetSquint, float dtSec) {
        this.clientSmoothSpeedFactor = SmoothAnimMath.expDamp(this.clientSmoothSpeedFactor, rawSpeedFactor, 8.0f, dtSec);
        this.clientSmoothSkillBoost = SmoothAnimMath.expDamp(this.clientSmoothSkillBoost, targetSkillBoost, 7.0f, dtSec);
        this.clientSmoothSquint = SmoothAnimMath.expDamp(this.clientSmoothSquint, targetSquint, 10.0f, dtSec);
        float freq = 2.6f + this.clientSmoothSpeedFactor * 2.8f;
        this.clientClothPhase = (this.clientClothPhase + dtSec * freq) % (Mth.TWO_PI * 256.0f);
        return this.clientClothPhase;
    }

    public float getClientSmoothSpeedFactor() { return this.clientSmoothSpeedFactor; }
    public float getClientSmoothSkillBoost() { return this.clientSmoothSkillBoost; }
    public float getClientSmoothSquint() { return this.clientSmoothSquint; }

    public void stepClientHeadTracking(float targetYawDeg, float targetPitchDeg, boolean locked, float dtSec) {
        stepClientHeadTrackWeight(locked, dtSec);
        float goalYaw = locked ? 0.0f : targetYawDeg;
        float goalPitch = locked ? 0.0f : targetPitchDeg;
        this.clientHeadYawDeg = Mth.clamp(
                SmoothAnimMath.expDampAngle(this.clientHeadYawDeg, goalYaw, 11.0f, dtSec), -34.0f, 34.0f);
        // Kẹp góc headPitch tối đa +15° (không cúi gập đầu xuống đất!)
        this.clientHeadPitchDeg = Mth.clamp(
                SmoothAnimMath.expDamp(this.clientHeadPitchDeg, goalPitch, 11.0f, dtSec), -15.0f, 15.0f);
    }

    public float getClientHeadYawDeg() { return this.clientHeadYawDeg; }
    public float getClientHeadPitchDeg() { return this.clientHeadPitchDeg; }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(this.level() instanceof ServerLevel sl)) return;

        SkillState curState = getSkillState();
        if (curState == SkillState.IDLE) {
            this.activeSkillWatchdogTicks = 0;
            if (this.globalSkillRestTicks > 0) {
                this.globalSkillRestTicks--;
            }
        } else if (curState != SkillState.DEATH) {
            if (++this.activeSkillWatchdogTicks > 100) {
                this.activeSkillWatchdogTicks = 0;
                finishSkill(8);
            }
        }
        if (!this.skillCooldowns.isEmpty()) {
            for (Map.Entry<SkillState, Integer> e : this.skillCooldowns.entrySet()) {
                if (e.getValue() > 0) e.setValue(e.getValue() - 1);
            }
        }
        if (this.rampageTicksLeft > 0) {
            this.rampageTicksLeft--;
            if (this.rampageTicksLeft <= 0) {
                this.entityData.set(DATA_RAMPAGE_ACTIVE, false);
            }
        }

        tickPendingStoneSpikes(sl);
        tickActiveGroundWaves(sl);
        tickActiveDarkPrisons(sl);
        tickHeavyFootsteps(sl);
    }

    private void tickPendingStoneSpikes(ServerLevel level) {
        if (this.pendingSpikes.isEmpty()) return;
        Iterator<PendingStoneSpike> it = this.pendingSpikes.iterator();
        while (it.hasNext()) {
            PendingStoneSpike sp = it.next();
            sp.delayTicks--;
            if (sp.delayTicks <= 0) {
                ModNetworking.sendCyclopsVfxNearby(level, CyclopsVfxPayload.KIND_STONE_SPIKE,
                        sp.pos, Vec3.ZERO, 2.2f, 22);
                level.playSound(null, sp.pos.x, sp.pos.y, sp.pos.z,
                        SoundEvents.POINTED_DRIPSTONE_LAND, SoundSource.HOSTILE, 1.5f, 0.58f);
                ModNetworking.sendShakeNearby(level, sp.pos, 18.0, 0.75f, 6);

                double r = 2.6;
                AABB box = new AABB(sp.pos.x - r, sp.pos.y - 1.0, sp.pos.z - r,
                        sp.pos.x + r, sp.pos.y + 4.8, sp.pos.z + r);
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, this::isValidBossVictim)) {
                    if (Math.hypot(victim.getX() - sp.pos.x, victim.getZ() - sp.pos.z) <= r) {
                        hurtComboHit(victim, level.damageSources().mobAttack(this), sp.damage);
                        victim.setDeltaMovement(victim.getDeltaMovement().add(0.0, 0.72, 0.0));
                        victim.hurtMarked = true;
                    }
                }
                it.remove();
            }
        }
    }

    private void tickActiveGroundWaves(ServerLevel level) {
        if (this.activeGroundWaves.isEmpty()) return;
        Iterator<ActiveGroundWave> it = this.activeGroundWaves.iterator();
        while (it.hasNext()) {
            ActiveGroundWave w = it.next();
            w.pos = w.pos.add(w.dir.scale(w.speedPerTick));
            w.ticksLeft--;

            AABB box = new AABB(w.pos.x - 2.0, w.pos.y - 1.0, w.pos.z - 2.0,
                    w.pos.x + 2.0, w.pos.y + 3.0, w.pos.z + 2.0);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, this::isValidBossVictim)) {
                if (w.hitIds.add(victim.getUUID())) {
                    hurtComboHit(victim, level.damageSources().mobAttack(this), w.damage);
                    victim.setDeltaMovement(victim.getDeltaMovement().add(w.dir.x * 0.75, 0.36, w.dir.z * 0.75));
                    victim.hurtMarked = true;
                }
            }
            if (w.ticksLeft <= 0) {
                it.remove();
            }
        }
    }

    private void tickActiveDarkPrisons(ServerLevel level) {
        if (this.activePrisons.isEmpty()) return;
        Iterator<DarkPrisonHold> it = this.activePrisons.iterator();
        while (it.hasNext()) {
            DarkPrisonHold h = it.next();
            h.ticksLeft--;
            Entity ent = level.getEntity(h.victimUuid);
            if (!(ent instanceof LivingEntity victim) || !victim.isAlive() || h.ticksLeft <= 0) {
                it.remove();
                continue;
            }
            // Giam cầm & làm chậm mạnh trong lồng Hắc Ngục suốt 2.0s (40 ticks)!
            Vec3 diff = victim.position().subtract(h.anchorPos);
            double horizDist = Math.hypot(diff.x, diff.z);
            if (horizDist > 2.2) {
                Vec3 pull = h.anchorPos.subtract(victim.position());
                Vec3 pullH = new Vec3(pull.x, 0.0, pull.z).normalize().scale(0.45);
                victim.setDeltaMovement(pullH.x, Math.min(0.0, victim.getDeltaMovement().y), pullH.z);
                victim.hurtMarked = true;
            } else {
                Vec3 v = victim.getDeltaMovement();
                victim.setDeltaMovement(v.x * 0.25, Math.min(0.02, v.y), v.z * 0.25);
                victim.hurtMarked = true;
            }
        }
    }

    private void tickHeavyFootsteps(ServerLevel level) {
        boolean moving = this.isAlive() && this.onGround()
                && getSkillState() == SkillState.IDLE
                && this.getDeltaMovement().horizontalDistanceSqr() > 0.0025;
        if (!moving) {
            this.walkStrideTicks = 0;
            return;
        }
        this.walkStrideTicks++;
        int period = isSprintingState() ? 15 : 26;
        int phase = this.walkStrideTicks % period;
        if (phase == period / 4 || phase == (period * 3) / 4) {
            level.playSound(null, this.getX(), this.getY() + 0.5, this.getZ(),
                    SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 0.9f, isSprintingState() ? 0.72f : 0.58f);
        }
    }

    @Override
    protected void onPhaseTransition(ServerLevel level, int newPhase) {
        super.onPhaseTransition(level, newPhase);
        if (newPhase >= 2 && !this.phase2Applied) {
            this.phase2Applied = true;
            this.hasEnteredPhase2 = true;
            this.entityData.set(DATA_HAS_ENTERED_PHASE2, true);
            this.entityData.set(DATA_ENRAGED_VISUAL, true);
            applyPermanentMultiplier(Attributes.MOVEMENT_SPEED, PHASE2_SPEED_MOD_ID, 0.16);
            if (getSkillState() == SkillState.IDLE) {
                startSkill(SkillState.SKILL_GIANTS_RAMPAGE);
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isSpawningIn()) {
            return false;
        }
        if (source.is(DamageTypeTags.IS_FALL)) {
            return false;
        }

        boolean bypassInvuln = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        LivingEntity attacker = (source.getEntity() instanceof LivingEntity le && le != this) ? le : null;

        // === 1. ĐỠ ĐÒN CHÙY GAI TRƯỚC NGỰC (-70% sát thương + PHẢN ĐÒN ĐẤM MÓC TAY TRÁI!) ===
        if (!this.level().isClientSide && !bypassInvuln && isMaceGuardWindowActive()
                && this.level() instanceof ServerLevel sl) {
            boolean frontal = true;
            if (attacker != null) {
                Vec3 toAtk = new Vec3(attacker.getX() - this.getX(), 0.0, attacker.getZ() - this.getZ());
                if (toAtk.lengthSqr() > 0.01) {
                    frontal = toAtk.normalize().dot(horizontalLookDir()) >= -0.20;
                }
            }
            if (frontal) {
                amount *= 0.30f; // Giảm 70% sát thương!
                Vec3 fwd = horizontalLookDir();
                Vec3 flashPos = this.position().add(fwd.scale(1.8)).add(0.0, 2.5, 0.0);
                ModNetworking.sendCyclopsVfxNearby(sl, CyclopsVfxPayload.KIND_GUARD_COUNTER_FLASH,
                        flashPos, fwd, 3.6f, 10);
                sl.playSound(null, flashPos.x, flashPos.y, flashPos.z,
                        SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 2.0f, 0.68f);
                sl.playSound(null, flashPos.x, flashPos.y, flashPos.z,
                        SoundEvents.ANVIL_PLACE, SoundSource.HOSTILE, 1.3f, 1.35f);
                if (attacker != null && attacker.isAlive() && this.distanceTo(attacker) <= 9.5) {
                    this.facePositionImmediately(attacker.position());
                    // Gán hồi chiêu khiên NGAY trước khi cắt sang đấm móc phản công để không bị 0 cooldown!
                    this.setSkillCooldown(SkillState.GUARD_MACE_BLOCK, 220);
                    this.recordUsedSkill(SkillState.MELEE_LEFT_HOOK);
                    // Phản đòn tức thì bằng Đấm Móc Tay Trái (Hit 2) tốc độ 1.35x!
                    this.startSkill(SkillState.MELEE_LEFT_HOOK, 1.35f);
                }
            }
        }

        boolean ok = super.hurt(source, amount);

        // === 2. DẬM CHÂN TẠO SÓNG XUNG KÍCH ĐẨY LÙI KHI BỊ ĐÁNH SAU LƯNG! ===
        if (ok && !this.level().isClientSide && !bypassInvuln && this.isAlive()
                && attacker != null && attacker.isAlive()
                && getSkillState() == SkillState.IDLE
                && isSkillReady(SkillState.COUNTER_BACK_STOMP)
                && this.distanceTo(attacker) <= 10.0) {
            Vec3 toAtk = new Vec3(attacker.getX() - this.getX(), 0.0, attacker.getZ() - this.getZ());
            if (toAtk.lengthSqr() > 0.01 && toAtk.normalize().dot(horizontalLookDir()) < -0.20) {
                this.setSkillCooldown(SkillState.COUNTER_BACK_STOMP, 100);
                this.startSkill(SkillState.COUNTER_BACK_STOMP, 1.0f);
            }
        }
        return ok;
    }

    @Override
    protected int executeBossSkill(ServerLevel level, LivingEntity target) {
        return 9999; // Toàn bộ chiến đấu do CyclopsSkillGoals điều khiển 0-tick sync
    }

    @Override
    protected void spawnAmbientAura(ServerLevel level) {
        // 0 khói bụi nền
    }

    // =========================================================================
    // GIỮ NGUYÊN CƠ CHẾ GIẢI THOÁT DÂN LÀNG KHỎI LỒNG SẮT KHI CHẾT!
    // =========================================================================
    @Override
    public void die(DamageSource source) {
        this.entityData.set(DATA_SKILL_STATE, SkillState.DEATH.id);
        this.pendingSpikes.clear();
        this.activeGroundWaves.clear();
        this.activePrisons.clear();
        super.die(source);
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.level() instanceof ServerLevel serverLevel && !this.prisonerReleased && this.deathTime >= CAGE_BREAK_DEATH_TICK) {
            releaseCaptiveFromCage(serverLevel);
        }
        if (this.deathTime >= DEATH_DURATION_TICKS && !this.level().isClientSide() && !this.isRemoved()) {
            if (this.level() instanceof ServerLevel serverLevel && !this.prisonerReleased) {
                releaseCaptiveFromCage(serverLevel);
            }
            this.level().broadcastEntityEvent(this, (byte) 60);
            this.remove(RemovalReason.KILLED);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel
                && this.isDeadOrDying() && !this.prisonerReleased && reason == RemovalReason.KILLED) {
            releaseCaptiveFromCage(serverLevel);
        }
        super.remove(reason);
    }

    private void releaseCaptiveFromCage(ServerLevel level) {
        if (this.prisonerReleased) return;
        this.prisonerReleased = true;
        this.entityData.set(DATA_PRISONER_RELEASED, true);

        Vec3 rawCagePos = modelPointToWorld(+4.4f, 18.0f, +14.5f, RENDER_SCALE);
        Vec3 safePos = findSafeLandingPosition(level, rawCagePos, this.position().add(0.0, 0.5, 0.0), 4);

        level.playSound(null, BlockPos.containing(safePos), SoundEvents.CHAIN_BREAK, SoundSource.NEUTRAL, 2.2f, 0.85f);
        level.playSound(null, BlockPos.containing(safePos), SoundEvents.IRON_DOOR_OPEN, SoundSource.NEUTRAL, 2.0f, 0.78f);
        level.playSound(null, BlockPos.containing(safePos), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1.8f, 1.05f);
        level.playSound(null, BlockPos.containing(safePos), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 1.4f, 1.15f);

        BlockParticleOption ironDebris = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BARS.defaultBlockState());
        level.sendParticles(ironDebris, safePos.x, safePos.y + 0.9, safePos.z, 24, 0.65, 0.75, 0.65, 0.18);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, safePos.x, safePos.y + 1.1, safePos.z, 20, 0.6, 0.8, 0.6, 0.16);
        ShockwaveRingEntity.spawn(level, safePos.add(0, 0.25, 0), 5.2f, COLOR_LIBERATION_GOLD, 12);

        Villager freed = EntityType.VILLAGER.create(level);
        if (freed != null) {
            float faceYaw = wrapAngle(this.yBodyRot + 180.0f);
            freed.moveTo(safePos.x, safePos.y + 0.1, safePos.z, faceYaw, 0.0f);
            freed.setVillagerData(freed.getVillagerData()
                    .setType(VillagerType.PLAINS)
                    .setProfession(VillagerProfession.NONE));
            freed.setCustomName(Component.literal("✦ Dân Làng Được Giải Thoát ✦")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            freed.setCustomNameVisible(true);
            freed.setHealth(freed.getMaxHealth());
            freed.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 3, false, false, true));
            freed.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 300, 2, false, false, true));
            freed.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, 1, false, false, true));
            freed.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 600, 0, false, false, true));
            freed.setDeltaMovement(0.0, 0.34, 0.0);
            level.addFreshEntity(freed);
        }

        int emeraldCount = 5 + this.random.nextInt(4);
        ItemEntity emeralds = new ItemEntity(level, safePos.x, safePos.y + 0.6, safePos.z,
                new ItemStack(Items.EMERALD, emeraldCount));
        emeralds.setDeltaMovement((this.random.nextDouble() - 0.5) * 0.2, 0.32, (this.random.nextDouble() - 0.5) * 0.2);
        level.addFreshEntity(emeralds);

        ItemEntity apple = new ItemEntity(level, safePos.x, safePos.y + 0.6, safePos.z,
                new ItemStack(Items.GOLDEN_APPLE, 1 + this.random.nextInt(2)));
        apple.setDeltaMovement((this.random.nextDouble() - 0.5) * 0.2, 0.36, (this.random.nextDouble() - 0.5) * 0.2);
        level.addFreshEntity(apple);

        Component msg = Component.literal("✦ Xiềng xích vỡ tan! Dân làng bị giam trong lồng sắt đã được giải thoát và tặng quà cảm ơn!")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, new AABB(safePos, safePos).inflate(48.0))) {
            player.sendSystemMessage(msg);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        saveSharedGeoBossData(tag);
        tag.putBoolean("CyclopsPrisonerReleased", this.prisonerReleased);
        tag.putBoolean("CyclopsPhase2Applied", this.phase2Applied);
        tag.putInt("CyclopsRampageTicks", this.rampageTicksLeft);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        loadSharedGeoBossData(tag, null, null, null, null, null, null);
        this.prisonerReleased = tag.getBoolean("CyclopsPrisonerReleased");
        this.entityData.set(DATA_PRISONER_RELEASED, this.prisonerReleased);
        this.phase2Applied = tag.getBoolean("CyclopsPhase2Applied");
        this.rampageTicksLeft = Math.max(0, tag.getInt("CyclopsRampageTicks"));
        this.entityData.set(DATA_RAMPAGE_ACTIVE, this.rampageTicksLeft > 0);
        if (this.isAlive()) {
            finishSkill(10);
        }
        this.snapSyncPrevAngles();
    }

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
                return state.setAndContinue(rawAnimationForSkill(skill));
            }
            if (isSprintingState()) {
                return state.setAndContinue(ANIM_SPRINT);
            }
            if (state.isMoving() || this.getDeltaMovement().horizontalDistanceSqr() > 0.0020) {
                return state.setAndContinue(ANIM_WALK);
            }
            return state.setAndContinue(ANIM_IDLE);
        }).setAnimationSpeedHandler(animatable ->
                animatable.getSkillState() != SkillState.IDLE
                        ? (double) animatable.getSyncedActionAnimSpeed()
                        : 1.0));
    }

    private static RawAnimation rawAnimationForSkill(SkillState skill) {
        return switch (skill) {
            case MELEE_MACE_SWEEP -> ANIM_MACE_SWEEP;
            case MELEE_LEFT_HOOK -> ANIM_LEFT_HOOK;
            case MELEE_MACE_SLAM -> ANIM_MACE_SLAM;
            case MELEE_CAGE_BASH -> ANIM_CAGE_BASH;
            case SKILL_SEISMIC_MACE -> ANIM_SEISMIC_MACE;
            case SKILL_DARK_PRISON -> ANIM_DARK_PRISON;
            case SKILL_GIANTS_RAMPAGE -> ANIM_GIANTS_RAMPAGE;
            case GUARD_MACE_BLOCK -> ANIM_GUARD_BLOCK;
            case COUNTER_BACK_STOMP -> ANIM_BACK_STOMP;
            case DEATH -> ANIM_DEATH;
            default -> ANIM_IDLE;
        };
    }

    /** MoveControl mượt chống quay vòng cho thân hình Khổng Lồ Giam Tù. */
    public static final class CyclopsSmoothMoveControl extends MoveControl {
        private final CyclopsWardenBossEntity boss;

        public CyclopsSmoothMoveControl(CyclopsWardenBossEntity boss) {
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
            if (dx * dx + dz * dz < 0.30) {
                boss.setZza(0.0f);
                return;
            }

            Vec3 dir = new Vec3(dx, 0.0, dz).normalize();
            float targetYaw = (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90.0f;
            float yawDiff = Math.abs(Mth.wrapDegrees(targetYaw - boss.getYRot()));

            boss.smoothRotateToward(dir, 9.0f, 1.15f);
            float baseSpeed = (float) (this.speedModifier * boss.getAttributeValue(Attributes.MOVEMENT_SPEED));
            float turnBrake = yawDiff > 50.0f ? Mth.clamp(1.0f - (yawDiff - 50.0f) / 100.0f, 0.25f, 1.0f) : 1.0f;
            float effSpeed = baseSpeed * turnBrake;
            boss.setSpeed(effSpeed);
            boss.setZza(effSpeed);
        }
    }
}
