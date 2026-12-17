package com.abyssalrpg.entity.mythic;

import com.abyssalrpg.entity.mythic.wezaemon.KirinMissileEntity;
import com.abyssalrpg.entity.mythic.wezaemon.WezaemonState;
import com.abyssalrpg.entity.vfx.EnergySlashEntity;
import com.abyssalrpg.entity.vfx.LaserBeamEntity;
import com.abyssalrpg.entity.vfx.ShockwaveRingEntity;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.structure.WezaemonArenaManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;

import java.util.UUID;

/**
 * **Kirin — Divine-Era Tactical Golem (`abyssalrpg:kirin_golem`) — Canon 2-Form Phase 2:**
 * Permanently allied as ONE entity with `WezaemonBossEntity` (zero friendly fire, zero mutual targeting)
 * and synchronized via `WezaemonState` (`TrackedData`):
 * - `PHASE2_KIRIN_STEED` (`FORM_WARHORSE`, **`1,500 HP`**, `22` Armor, `100%` KB Res): ~5m clockwork steed venting
 *   pressurized steam (`ParticleTypes.CLOUD`), firing **12 homing micro-missiles** + **sweeping laser beams** during the
 *   **30-second Transformation Countdown**.
 * - **Interactive Rodeo Restraint:** Players right-click Kirin's back (dismounting Wezaemon cleanly to Kirin's flank)
 *   and hold Sneak (`Shift`) / balance for **10 seconds (`200 ticks`)** against violent bucking & pressurized steam-vent
 *   knockbacks to force an overheated/weakened Heavy Bipedal Mecha transformation (`-20%` HP); if the 30s countdown
 *   expires first, Kirin transforms directly into Full-Power Heavy Bipedal Mecha (`2,200 HP`).
 * - `PHASE2B_BIPEDAL_MECHA` (`FORM_MECHA`, **`2,200 HP`**, `24` Armor, **`35.0` Per-Hit Damage Cap**): Mechanical
 *   transformation burst into the Heavy Bipedal Mecha with Wezaemon seated inside the open chest cockpit, firing
 *   **3 alternating shoulder/chest laser cannons continuously**, sweeping a **12-block colossal nodachi arc**, and executing
 *   **jet-assisted ground slams**.
 */
public final class KirinGolemEntity extends AbstractGeoMythicBoss {
    public static final int FORM_WARHORSE = 0;
    public static final int FORM_MECHA    = 2;

    public static final int ACT_IDLE            = 0;
    public static final int ACT_GALLOP_CHARGE   = 1;
    public static final int ACT_MISSILE_BARRAGE = 2;
    public static final int ACT_LASER_SWEEP     = 3;
    public static final int ACT_BUCK_RODEO      = 4;
    public static final int ACT_MECHA_SLASH     = 6;
    public static final int ACT_MECHA_TRIPLE    = 7;
    public static final int ACT_MECHA_JET_SLAM  = 8;
    public static final int ACT_MECHA_STAGGER   = 9;

    public static final float WARHORSE_MAX_HP       = 1500.0F;
    public static final float WARHORSE_ARMOR        = 22.0F;
    public static final float WEAKENED_MECHA_MAX_HP = 1600.0F;
    public static final float WEAKENED_MECHA_ARMOR  = 18.0F; // -25% of 24.0 Armor
    public static final float MECHA_MAX_HP          = 2200.0F;
    public static final float MECHA_ARMOR           = 24.0F;
    public static final float MECHA_DAMAGE_CAP      = 35.0F;
    public static final float MAX_HP                = MECHA_MAX_HP;

    public static final int FUSION_COUNTDOWN_MAX   = 600; // 30 seconds
    public static final int RODEO_TARGET_TICKS     = 200; // 10 consecutive seconds holding Shift/balance
    public static final int MECHA_STAGGER_TICKS    = 60;  // 3.0 seconds electrical stagger (Outcome A)
    public static final int OVERDRIVE_SHIELD_TICKS = 300; // 15.0 seconds Invulnerable Overdrive Shield (Outcome B)
    public static final int TRANSFORM_INVULN_TICKS = 40;  // 2.0 seconds mechanical transformation protection

    private static final EntityDataAccessor<Integer> DATA_STATE =
            SynchedEntityData.defineId(KirinGolemEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FORM =
            SynchedEntityData.defineId(KirinGolemEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION =
            SynchedEntityData.defineId(KirinGolemEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION_TICK =
            SynchedEntityData.defineId(KirinGolemEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FUSION_TICKS =
            SynchedEntityData.defineId(KirinGolemEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_RODEO_PROGRESS =
            SynchedEntityData.defineId(KirinGolemEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TRANSITION_INVULN =
            SynchedEntityData.defineId(KirinGolemEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_OVERDRIVE_SHIELD =
            SynchedEntityData.defineId(KirinGolemEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STAGGER_TICKS =
            SynchedEntityData.defineId(KirinGolemEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_MECHA_WEAKENED =
            SynchedEntityData.defineId(KirinGolemEntity.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    private UUID wezaemonUuid;
    private int aiCooldown = 26;
    private int mechaSkillCycle = 0;
    private int buckTimer = 24;
    private int buckWindow = 0;
    private int steamVentTimer = 42;
    private int unbracedTicks = 0;
    private int actionDuration = 0;
    private int lastSyncedForm = FORM_WARHORSE;
    private boolean dismissedSilently = false;

    public KirinGolemEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level, BossEvent.BossBarColor.BLUE);
        this.xpReward = 260;
    }

    public static AttributeSupplier.Builder createBossAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, Math.min(VANILLA_SAFE_MAX_HEALTH_ATTR, WARHORSE_MAX_HP))
                .add(Attributes.ATTACK_DAMAGE, 22.0)
                .add(Attributes.ARMOR, WARHORSE_ARMOR)
                .add(Attributes.ARMOR_TOUGHNESS, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.43)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.STEP_HEIGHT, 2.0);
    }

    @Override
    public float getColossalScale(int floor) {
        return 1.0F;
    }

    @Override
    public float getBossToughness() {
        return getKirinForm() == FORM_MECHA ? 12.0F : 10.0F;
    }

    @Override
    public float getMaxDamageReduction() {
        return 0.78F;
    }

    @Override
    public void configureForFloor(int floor, @Nullable BlockPos arenaCenter, boolean dungeonBoss) {
        this.configured = true;
        this.floor = Math.max(MIN_TIER, Math.min(MAX_TIER, floor));
        if (arenaCenter != null) {
            this.arenaCenter = arenaCenter.immutable();
        }
        this.dungeonBoss = dungeonBoss;

        boolean isMecha = (getKirinForm() == FORM_MECHA);
        boolean weakened = isMecha && isMechaWeakened();
        float targetMaxHp = isMecha ? (weakened ? WEAKENED_MECHA_MAX_HP : MECHA_MAX_HP) : WARHORSE_MAX_HP;
        float targetArmor = isMecha ? (weakened ? WEAKENED_MECHA_ARMOR : MECHA_ARMOR) : WARHORSE_ARMOR;

        setAttr(Attributes.MAX_HEALTH, Math.min(VANILLA_SAFE_MAX_HEALTH_ATTR, targetMaxHp));
        initializeBossHealth(targetMaxHp);
        setAttr(Attributes.ATTACK_DAMAGE, isMecha ? 24.0 : 20.0);
        setAttr(Attributes.ARMOR, targetArmor);
        setBossDefense(targetArmor);
        setAttr(Attributes.ARMOR_TOUGHNESS, isMecha ? 12.0 : 10.0);
        setAttr(Attributes.MOVEMENT_SPEED, isMecha ? 0.36 : 0.43);
        setAttr(Attributes.KNOCKBACK_RESISTANCE, 1.0);
        setAttr(Attributes.SCALE, 1.0);
        this.xpReward = 260;
        updateKirinBossBar();
    }

    @Override
    protected void actuallyHurt(DamageSource source, float damageAmount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            super.actuallyHurt(source, damageAmount);
            return;
        }
        float beforeHp = this.getHealth();
        super.actuallyHurt(source, damageAmount);
        float afterHp = this.getHealth();
        if (beforeHp - afterHp > MECHA_DAMAGE_CAP) {
            this.setHealth(Math.max(0.0F, beforeHp - MECHA_DAMAGE_CAP));
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_STATE, WezaemonState.PHASE2_KIRIN_STEED.getId());
        builder.define(DATA_FORM, FORM_WARHORSE);
        builder.define(DATA_ACTION, ACT_IDLE);
        builder.define(DATA_ACTION_TICK, 0);
        builder.define(DATA_FUSION_TICKS, FUSION_COUNTDOWN_MAX);
        builder.define(DATA_RODEO_PROGRESS, 0);
        builder.define(DATA_TRANSITION_INVULN, 0);
        builder.define(DATA_OVERDRIVE_SHIELD, 0);
        builder.define(DATA_STAGGER_TICKS, 0);
        builder.define(DATA_MECHA_WEAKENED, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 40.0F));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    // =========================================================================
    // ZERO FRIENDLY FIRE BOND — KIRIN & WEZAEMON ARE ONE ENTITY
    // =========================================================================
    @Override
    public boolean isAlliedTo(Entity other) {
        if (WezaemonBossEntity.isWezaemonOrKirin(other)) {
            return true;
        }
        return super.isAlliedTo(other);
    }

    @Override
    public boolean isValidBossVictim(@Nullable LivingEntity entity) {
        if (WezaemonBossEntity.isWezaemonOrKirin(entity)) {
            return false;
        }
        return super.isValidBossVictim(entity);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (WezaemonBossEntity.isWezaemonOrKirin(target)) {
            return false;
        }
        return super.canAttack(target);
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (WezaemonBossEntity.isWezaemonOrKirin(target)) {
            return;
        }
        super.setTarget(target);
    }

    // =========================================================================
    // SYNCED STATE MACHINE ACCESSORS (`WezaemonState`)
    // =========================================================================
    public WezaemonState getWezaemonState() {
        return WezaemonState.fromId(this.entityData.get(DATA_STATE));
    }

    public int getKirinForm() { return this.entityData.get(DATA_FORM); }
    public int getActionState() { return this.entityData.get(DATA_ACTION); }
    public int getActionTick() { return this.entityData.get(DATA_ACTION_TICK); }
    public int getFusionCountdown() { return this.entityData.get(DATA_FUSION_TICKS); }
    public int getRodeoProgress() { return this.entityData.get(DATA_RODEO_PROGRESS); }
    public int getTransitionInvulnTicks() { return this.entityData.get(DATA_TRANSITION_INVULN); }
    public int getOverdriveShieldTicks() { return this.entityData.get(DATA_OVERDRIVE_SHIELD); }
    public int getMechaStaggerTicks() { return this.entityData.get(DATA_STAGGER_TICKS); }
    public boolean isMechaWeakened() { return this.entityData.get(DATA_MECHA_WEAKENED); }

    public boolean isRodeoSuppressionActive() {
        return this.isAlive()
                && getWezaemonState() == WezaemonState.PHASE2_KIRIN_STEED
                && getKirinForm() == FORM_WARHORSE
                && getFusionCountdown() > 0;
    }

    public void setWezaemonOwner(@Nullable WezaemonBossEntity boss) {
        this.wezaemonUuid = boss != null ? boss.getUUID() : null;
    }

    @Nullable
    public WezaemonBossEntity getWezaemonOwner() {
        if (this.wezaemonUuid == null || !(this.level() instanceof ServerLevel sl)) return null;
        return sl.getEntity(this.wezaemonUuid) instanceof WezaemonBossEntity wb ? wb : null;
    }

    public void syncStateFromWezaemon(WezaemonState state, int invulnTicks) {
        this.entityData.set(DATA_STATE, state.getId());
        this.entityData.set(DATA_TRANSITION_INVULN, Math.max(0, invulnTicks));
        setKirinFormInternal(state.toKirinForm());
    }

    public void setKirinForm(int form) {
        int normalized = (form == FORM_WARHORSE) ? FORM_WARHORSE : FORM_MECHA;
        WezaemonState mapped = (normalized == FORM_MECHA)
                ? WezaemonState.PHASE2B_BIPEDAL_MECHA
                : WezaemonState.PHASE2_KIRIN_STEED;
        this.entityData.set(DATA_STATE, mapped.getId());
        setKirinFormInternal(normalized);
    }

    private void setKirinFormInternal(int form) {
        this.entityData.set(DATA_FORM, form);
        this.entityData.set(DATA_ACTION, ACT_IDLE);
        this.entityData.set(DATA_ACTION_TICK, 0);
        this.actionDuration = 0;
        this.refreshDimensions();
    }

    /** Clean dismissal when Wezaemon drops <= 30% HP directly into Phase 3 Pure Iaido. */
    public void dismissSilentlyForPhase3(ServerLevel sl) {
        this.dismissedSilently = true;
        this.ejectPassengers();
        sl.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 2.2, this.getZ(), 36, 1.8, 1.6, 1.8, 0.10);
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 2.2, this.getZ(), 28, 1.6, 1.6, 1.6, 0.14);
        this.discard();
    }

    /** Clean dismissal when Wezaemon is defeated. */
    public void dismissSilentlyForDefeat(ServerLevel sl) {
        this.dismissedSilently = true;
        this.ejectPassengers();
        sl.sendParticles(ParticleTypes.CHERRY_LEAVES, this.getX(), this.getY() + 2.4, this.getZ(), 30, 2.2, 1.8, 2.2, 0.05);
        sl.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 2.0, this.getZ(), 22, 1.6, 1.4, 1.6, 0.08);
        this.discard();
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return getKirinForm() == FORM_MECHA
                ? EntityDimensions.scalable(3.2F, 6.4F)
                : EntityDimensions.scalable(2.4F, 4.6F); // ~5m Warhorse
    }

    @Override
    public Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dims, float scale) {
        if (passenger instanceof WezaemonBossEntity) {
            return new Vec3(0.0, 2.95 * scale, -0.05);
        }
        return new Vec3(0.0, 3.05 * scale, -0.10);
    }

    @Nullable
    private ServerPlayer getPlayerRider() {
        for (Entity p : this.getPassengers()) {
            if (p instanceof ServerPlayer sp) {
                return sp;
            }
        }
        return null;
    }

    private boolean hasPlayerRider() {
        for (Entity p : this.getPassengers()) {
            if (p instanceof Player) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        if (passenger instanceof WezaemonBossEntity) {
            return this.getPassengers().isEmpty() && getWezaemonState() == WezaemonState.PHASE2_KIRIN_STEED;
        }
        return passenger instanceof Player && isRodeoSuppressionActive() && !hasPlayerRider();
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && isRodeoSuppressionActive() && !hasPlayerRider()) {
            if (!this.level().isClientSide) {
                // If Wezaemon is currently mounted on Kirin, dismount Wezaemon cleanly to Kirin's flank!
                for (Entity pass : this.getPassengers().toArray(Entity[]::new)) {
                    if (pass instanceof WezaemonBossEntity boss) {
                        boss.stopRiding();
                        float yawRad = this.yBodyRot * Mth.DEG_TO_RAD;
                        double sideX = -Mth.cos(yawRad) * 2.4;
                        double sideZ = -Mth.sin(yawRad) * 2.4;
                        boss.setPos(this.getX() + sideX, this.getY() + 0.15, this.getZ() + sideZ);
                        boss.setDeltaMovement(sideX * 0.12, 0.28, sideZ * 0.12);
                        boss.hurtMarked = true;
                    }
                }
                player.startRiding(this, true);
                this.unbracedTicks = 0;
                this.buckTimer = 26;
                this.level().playSound(null, this.getX(), this.getY() + 2.0, this.getZ(),
                        SoundEvents.HORSE_ANGRY, SoundSource.HOSTILE, 1.3F, 0.72F);
                player.displayClientMessage(Component.literal(
                        "§b🐎 ĐÃ LEO LÊN LƯNG KIRIN! §eGiữ SHIFT (Ngồi) 10 giây chống giật mình & xả hơi áp suất để chặn Hợp Thể!")
                        .withStyle(ChatFormatting.BOLD), true);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // 1. Absolute Zero-Friendly-Fire guard against Wezaemon, self, and Kirin missiles!
        if (WezaemonBossEntity.isWezaemonOrKirin(source.getEntity())
                || WezaemonBossEntity.isWezaemonOrKirin(source.getDirectEntity())) {
            return false;
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        // 2. Brief transition protection frames OR Outcome B 15-second Invulnerable Overdrive Shield!
        if (getTransitionInvulnTicks() > 0 || (getKirinForm() == FORM_MECHA && getOverdriveShieldTicks() > 0)) {
            if (this.level() instanceof ServerLevel sl) {
                boolean overdrive = getKirinForm() == FORM_MECHA && getOverdriveShieldTicks() > 0;
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 3.0, this.getZ(),
                        overdrive ? 14 : 8, 1.3, 1.3, 1.3, 0.14);
                if (overdrive) {
                    sl.sendParticles(ParticleTypes.WITCH, this.getX(), this.getY() + 3.0, this.getZ(),
                            10, 1.2, 1.2, 1.2, 0.10);
                    sl.playSound(null, this.getX(), this.getY() + 3.0, this.getZ(),
                            SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.65F, 1.70F);
                }
            }
            return false;
        }
        // 3. Canon Tombguard Stat Equalization: normalize equalized player damage (18-22 basic / 35 skill)!
        amount = WezaemonArenaManager.normalizeEqualizedOutgoingDamage(this, source, amount);

        // 4. In Warhorse form, prevent killing Kirin before transforming — redirect focus to Rodeo!
        if (getKirinForm() == FORM_WARHORSE) {
            float capped = Math.min(amount * 0.25F, Math.max(0.0F, this.getHealth() - 100.0F));
            if (capped <= 0.01F) return false;
            return super.hurt(source, capped);
        }
        return super.hurt(source, amount);
    }

    @Override
    public void tick() {
        super.tick();
        int curForm = getKirinForm();
        if (curForm != this.lastSyncedForm) {
            this.lastSyncedForm = curForm;
            this.refreshDimensions();
        }

        if (this.level().isClientSide) {
            tickClientVfx(curForm);
            return;
        }

        ServerLevel sl = (ServerLevel) this.level();

        // Hard safety: never keep Wezaemon or another Kirin as target!
        if (WezaemonBossEntity.isWezaemonOrKirin(this.getTarget())) {
            this.setTarget(null);
        }

        int inv = getTransitionInvulnTicks();
        if (inv > 0) {
            this.entityData.set(DATA_TRANSITION_INVULN, inv - 1);
            if ((inv % 3) == 0) {
                sl.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 2.4, this.getZ(),
                        8, 1.4, 1.4, 1.4, 0.06);
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 2.6, this.getZ(),
                        10, 1.4, 1.6, 1.4, 0.12);
            }
        }

        WezaemonBossEntity owner = getWezaemonOwner();
        if (owner != null && (!owner.isAlive() || owner.getWezaemonState() == WezaemonState.DEFEATED)) {
            dismissSilentlyForDefeat(sl);
            return;
        }

        // Update active animation timer
        if (this.actionDuration > 0) {
            int nextTick = getActionTick() + 1;
            this.entityData.set(DATA_ACTION_TICK, nextTick);
            if (nextTick >= this.actionDuration) {
                this.entityData.set(DATA_ACTION, ACT_IDLE);
                this.entityData.set(DATA_ACTION_TICK, 0);
                this.actionDuration = 0;
            }
        }

        if (curForm == FORM_MECHA) {
            tickMechaForm(sl, owner);
        } else {
            tickWarhorseForm(sl, owner);
        }
        updateKirinBossBar();
    }

    private void tickClientVfx(int curForm) {
        // 1. Continuous steam venting particles (`ParticleTypes.CLOUD`) from all 4 cylindrical neck heat-vent pipes!
        if ((this.tickCount % 3) == 0 && curForm == FORM_WARHORSE) {
            float yawRad = this.yBodyRot * Mth.DEG_TO_RAD;
            double rightX = -Mth.cos(yawRad), rightZ = -Mth.sin(yawRad);
            double fwdX = -Mth.sin(yawRad), fwdZ = Mth.cos(yawRad);
            double[] ventHeights = {3.55, 3.20};
            double[] ventForward = {1.50, 1.32};
            for (int p = 0; p < 2; p++) {
                for (int side : new int[]{-1, 1}) {
                    double vx = this.getX() + rightX * (side * 0.85) + fwdX * ventForward[p];
                    double vz = this.getZ() + rightZ * (side * 0.85) + fwdZ * ventForward[p];
                    this.level().addParticle(ParticleTypes.CLOUD, vx, this.getY() + ventHeights[p], vz,
                            rightX * side * 0.065 - fwdX * 0.025, 0.085, rightZ * side * 0.065 - fwdZ * 0.025);
                }
            }
        }
        // 2. Outcome B: Visible 15-second Invulnerable Overdrive Shield Aura around Full-Power Bipedal Mecha!
        if (curForm == FORM_MECHA && getOverdriveShieldTicks() > 0) {
            for (int i = 0; i < 4; i++) {
                double ang = (this.tickCount * 0.24) + i * Mth.HALF_PI;
                double elev = 0.75 + ((this.tickCount * 0.10 + i * 1.35) % 5.4);
                double r = 3.15 * Mth.sin(Mth.clamp((float) (elev / 6.2), 0.18F, 0.95F) * Mth.PI);
                double sx = this.getX() + Math.cos(ang) * Math.max(1.85, r);
                double sz = this.getZ() + Math.sin(ang) * Math.max(1.85, r);
                this.level().addParticle((i & 1) == 0 ? ParticleTypes.WITCH : ParticleTypes.SOUL_FIRE_FLAME,
                        sx, this.getY() + elev, sz, 0.0, 0.04, 0.0);
            }
            if ((this.tickCount % 3) == 0) {
                double ang = this.random.nextDouble() * Mth.TWO_PI;
                this.level().addParticle(ParticleTypes.END_ROD,
                        this.getX() + Math.cos(ang) * 3.1,
                        this.getY() + 0.45,
                        this.getZ() + Math.sin(ang) * 3.1,
                        0.0, 0.08, 0.0);
            }
        }
        // 3. Outcome A: Overheated electrical stagger steam-vent sparks during 3s punish window!
        if (curForm == FORM_MECHA && getMechaStaggerTicks() > 0 && (this.tickCount % 2) == 0) {
            this.level().addParticle(ParticleTypes.CLOUD,
                    this.getX() + (this.random.nextDouble() - 0.5) * 2.4,
                    this.getY() + 2.4 + this.random.nextDouble() * 2.4,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 2.4,
                    0.0, 0.09, 0.0);
            this.level().addParticle(ParticleTypes.ELECTRIC_SPARK,
                    this.getX() + (this.random.nextDouble() - 0.5) * 2.6,
                    this.getY() + 1.8 + this.random.nextDouble() * 3.2,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 2.6,
                    (this.random.nextDouble() - 0.5) * 0.2, 0.08, (this.random.nextDouble() - 0.5) * 0.2);
        }
    }

    private void tickWarhorseForm(ServerLevel sl, @Nullable WezaemonBossEntity owner) {
        int cd = getFusionCountdown();
        if (cd > 0) {
            cd--;
            this.entityData.set(DATA_FUSION_TICKS, cd);
        }

        // Interactive Rodeo Restraint Logic while a player is mounted on Kirin's back!
        ServerPlayer rider = getPlayerRider();
        if (rider != null) {
            handleRodeoRider(sl, owner, rider);
            if (getKirinForm() != FORM_WARHORSE) {
                return;
            }
        } else {
            // Must hold for 10 CONSECUTIVE seconds — dismounting or being thrown resets streak cleanly!
            if (getRodeoProgress() > 0) {
                this.entityData.set(DATA_RODEO_PROGRESS, 0);
            }
            // Clear periodic action-bar prompt for unmounted players inside the arena!
            if (cd > 0 && (this.tickCount % 40) == 0) {
                int secs = (cd + 19) / 20;
                Component prompt = Component.literal("§e🐎 Mount and restrain Kirin to stop the fusion! §b(" + secs + "s)");
                for (ServerPlayer sp : sl.getPlayers(p -> p.isAlive() && !p.isSpectator() && p.distanceToSqr(this) <= 44.0 * 44.0)) {
                    sp.displayClientMessage(prompt, true);
                }
            }
        }

        // Outcome B: 30s timer expired -> Perfect Synchronization into Full-Power Bipedal Mecha (2,200 HP + 15s Overdrive Shield)!
        if (cd <= 0) {
            enterBipedalMechaForm(sl, owner, rider, false);
            return;
        }

        // Wait briefly during 2s summon invuln before attacking
        if (getTransitionInvulnTicks() > 10) {
            return;
        }

        // Warhorse Combat AI: rapid gallop + tracking micro-missiles + sweeping laser
        // (Runs seamlessly even while Wezaemon is riding Kirin; pauses only when a player is rodeo-riding!)
        LivingEntity target = findTarget(owner);
        if (target != null && rider == null) {
            double distSq = this.distanceToSqr(target);
            if (distSq > 144.0) {
                this.getNavigation().moveTo(target, 1.32);
            } else if (distSq < 36.0) {
                Vec3 away = this.position().subtract(target.position()).normalize();
                Vec3 tangent = new Vec3(-away.z, 0.0, away.x).scale(9.0);
                this.getNavigation().moveTo(target.getX() + away.x * 8.0 + tangent.x, target.getY(),
                        target.getZ() + away.z * 8.0 + tangent.z, 1.25);
            }
            smoothRotateToward(target.position().subtract(this.position()), 9.0F, 1.2F);

            if (this.aiCooldown > 0) {
                this.aiCooldown--;
            } else if (this.actionDuration == 0) {
                if (this.random.nextFloat() < 0.55F) {
                    fireMissileBarrage(sl, target);
                    this.aiCooldown = 68;
                } else {
                    fireWarhorseLaserSweep(sl, target);
                    this.aiCooldown = 62;
                }
            }
        }
    }

    private void handleRodeoRider(ServerLevel sl, @Nullable WezaemonBossEntity owner, ServerPlayer rider) {
        this.buckTimer--;
        this.steamVentTimer--;
        if (this.buckTimer <= 0) {
            this.buckTimer = 24 + this.random.nextInt(10);
            this.buckWindow = 20;
            startAction(ACT_BUCK_RODEO, 20);
            double ang = this.random.nextDouble() * Mth.TWO_PI;
            this.setDeltaMovement(Math.cos(ang) * 0.92, 0.48, Math.sin(ang) * 0.92);
            this.hurtMarked = true;
            sl.playSound(null, this.getX(), this.getY() + 2.5, this.getZ(),
                    SoundEvents.HORSE_ANGRY, SoundSource.HOSTILE, 1.5F, 0.62F);
            ModNetworking.sendShakeNearby(sl, this.position(), 22.0, 1.05F, 12);
        }

        // Pressurized Steam-Vent Knockback burst: blasts nearby ground allies away & stresses rider grip!
        if (this.steamVentTimer <= 0) {
            this.steamVentTimer = 46 + this.random.nextInt(14);
            this.buckWindow = Math.max(this.buckWindow, 14);
            Vec3 center = this.position();
            sl.sendParticles(ParticleTypes.CLOUD, center.x, center.y + 3.0, center.z, 48, 2.2, 1.2, 2.2, 0.16);
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, center.x, center.y + 2.8, center.z, 22, 1.8, 1.0, 1.8, 0.14);
            ShockwaveRingEntity.spawn(sl, center.add(0.0, 0.35, 0.0), 7.0F, 0xD8FFFF, 14);
            sl.playSound(null, center.x, center.y + 2.8, center.z,
                    SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 1.7F, 0.65F);
            sl.playSound(null, center.x, center.y + 2.8, center.z,
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.85F, 1.35F);
            AABB steamBox = new AABB(center.x - 6.8, center.y - 1.0, center.z - 6.8,
                    center.x + 6.8, center.y + 4.0, center.z + 6.8);
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, steamBox, this::isValidBossVictim)) {
                if (e == rider) continue;
                Vec3 away = e.position().subtract(center);
                double hSq = away.horizontalDistanceSqr();
                if (hSq <= 6.8 * 6.8) {
                    Vec3 dir = hSq > 1e-4 ? new Vec3(away.x, 0.0, away.z).normalize() : new Vec3(0.0, 0.0, 1.0);
                    e.hurt(sl.damageSources().mobAttack(this), 10.0F);
                    e.setDeltaMovement(dir.x * 1.45, 0.48, dir.z * 1.45);
                    e.hurtMarked = true;
                }
            }
            if (!rider.isShiftKeyDown()) {
                this.unbracedTicks += 6;
            }
        }

        boolean holdingSneak = rider.isShiftKeyDown();
        boolean balancing = Math.abs(rider.xxa) > 0.1F || Math.abs(rider.zza) > 0.1F;
        boolean braced = holdingSneak || balancing;

        if (this.buckWindow > 0) {
            this.buckWindow--;
            if (!holdingSneak) {
                this.unbracedTicks += 3;
            } else {
                this.unbracedTicks = Math.max(0, this.unbracedTicks - 1);
            }
        } else if (braced) {
            this.unbracedTicks = Math.max(0, this.unbracedTicks - 1);
        }

        if (this.unbracedTicks >= 16) {
            this.unbracedTicks = 0;
            rider.stopRiding();
            double ang = this.random.nextDouble() * Mth.TWO_PI;
            rider.setDeltaMovement(Math.cos(ang) * 1.30, 0.78, Math.sin(ang) * 1.30);
            rider.hurtMarked = true;
            this.entityData.set(DATA_RODEO_PROGRESS, 0);
            rider.displayClientMessage(Component.literal("§c⚠ THROWN OFF! Hold SHIFT for 10 consecutive seconds to restrain Kirin!"), true);
            return;
        }

        int prog = getRodeoProgress();
        if (braced) {
            prog += holdingSneak ? 1 : 0;
            if (!holdingSneak && (this.tickCount & 1) == 0) prog++;
            this.entityData.set(DATA_RODEO_PROGRESS, Math.min(RODEO_TARGET_TICKS, prog));
        }

        if ((this.tickCount % 3) == 0) {
            int pct = Math.round((prog * 100.0F) / RODEO_TARGET_TICKS);
            int filled = Math.round((prog * 10.0F) / RODEO_TARGET_TICKS);
            StringBuilder bar = new StringBuilder("§b🐎 Kiềm Chế Kirin: §f[");
            for (int i = 0; i < 10; i++) bar.append(i < filled ? "§a█" : "§8░");
            bar.append("§f] §b").append(pct).append("%");
            bar.append(this.buckWindow > 0 ? " §c⚠ GIỮ SHIFT!" : " §7(Giữ SHIFT 10s)");
            rider.displayClientMessage(Component.literal(bar.toString()), true);
        }

        if (prog >= RODEO_TARGET_TICKS) {
            enterBipedalMechaForm(sl, owner, rider, true);
        }
    }

    private void enterBipedalMechaForm(ServerLevel sl, @Nullable WezaemonBossEntity owner,
                                       @Nullable ServerPlayer rider, boolean restrainedByRodeo) {
        this.ejectPassengers();
        if (rider != null) {
            Vec3 away = rider.position().subtract(this.position());
            Vec3 dir = away.lengthSqr() > 1e-4 ? away.normalize() : new Vec3(0.0, 0.0, 1.0);
            rider.setDeltaMovement(dir.x * 0.95, 0.58, dir.z * 0.95);
            rider.hurtMarked = true;
            rider.invulnerableTime = 45;
        }

        setKirinForm(FORM_MECHA);
        this.entityData.set(DATA_MECHA_WEAKENED, restrainedByRodeo);
        this.entityData.set(DATA_FUSION_TICKS, 0);
        this.entityData.set(DATA_RODEO_PROGRESS, 0);
        this.mechaSkillCycle = 0;

        // Outcome A (Rodeo Success): Weakened/Overheated Mecha (1,600 HP, 18 Armor = -25%, 3s electrical stagger, 0 invuln!)
        // Outcome B (30s Expired): Perfect Sync Full-Power Mecha (2,200 HP, 24 Armor, 35.0 Cap, 15s Invulnerable Overdrive Shield!)
        float targetHp = restrainedByRodeo ? WEAKENED_MECHA_MAX_HP : MECHA_MAX_HP;
        float targetArmor = restrainedByRodeo ? WEAKENED_MECHA_ARMOR : MECHA_ARMOR;
        setAttr(Attributes.MAX_HEALTH, Math.min(VANILLA_SAFE_MAX_HEALTH_ATTR, targetHp));
        initializeBossHealth(targetHp);
        setAttr(Attributes.ATTACK_DAMAGE, 24.0);
        setAttr(Attributes.ARMOR, targetArmor);
        setBossDefense(targetArmor);
        setAttr(Attributes.ARMOR_TOUGHNESS, restrainedByRodeo ? 8.0 : 12.0);
        setAttr(Attributes.MOVEMENT_SPEED, 0.36);
        setAttr(Attributes.KNOCKBACK_RESISTANCE, 1.0);

        if (restrainedByRodeo) {
            this.entityData.set(DATA_TRANSITION_INVULN, 0);
            this.entityData.set(DATA_OVERDRIVE_SHIELD, 0);
            this.entityData.set(DATA_STAGGER_TICKS, MECHA_STAGGER_TICKS); // 3.0s free punish window!
            startAction(ACT_MECHA_STAGGER, MECHA_STAGGER_TICKS);
            this.aiCooldown = 14;
        } else {
            this.entityData.set(DATA_TRANSITION_INVULN, 20);
            this.entityData.set(DATA_STAGGER_TICKS, 0);
            this.entityData.set(DATA_OVERDRIVE_SHIELD, OVERDRIVE_SHIELD_TICKS); // 15.0s Invulnerable Overdrive Shield!
            this.aiCooldown = 16;
        }

        if (owner != null) {
            owner.syncStateFromKirin(WezaemonState.PHASE2B_BIPEDAL_MECHA, true,
                    this.position().add(0.0, 3.0, 0.0), restrainedByRodeo ? 0 : TRANSFORM_INVULN_TICKS);
        }

        // Dramatic Mechanical Transformation Burst (steam + lightning + dual shockwave + metallic clanks!)
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
        if (bolt != null) {
            bolt.moveTo(this.getX(), this.getY() + 0.1, this.getZ());
            bolt.setVisualOnly(true);
            sl.addFreshEntity(bolt);
        }
        ShockwaveRingEntity.spawn(sl, this.position().add(0.0, 0.3, 0.0), 13.5F, restrainedByRodeo ? 0xFFB84D : 0x9B4DFF, 26);
        ShockwaveRingEntity.spawn(sl, this.position().add(0.0, 0.6, 0.0), 9.5F, 0x42F5FF, 18);
        if (!restrainedByRodeo) {
            damageNearbyAoE(sl, this.position(), 12.0, 18.0F);
        }
        sl.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 3.0, this.getZ(), 68, 2.4, 2.4, 2.4, 0.15);
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 3.2, this.getZ(), 64, 2.2, 2.4, 2.2, 0.22);
        sl.playSound(null, this.getX(), this.getY() + 3.0, this.getZ(),
                SoundEvents.IRON_GOLEM_REPAIR, SoundSource.HOSTILE, 1.8F, restrainedByRodeo ? 0.55F : 0.78F);
        sl.playSound(null, this.getX(), this.getY() + 3.0, this.getZ(),
                restrainedByRodeo ? SoundEvents.FIRE_EXTINGUISH : SoundEvents.WITHER_SPAWN,
                SoundSource.HOSTILE, 1.6F, restrainedByRodeo ? 0.75F : 1.15F);
        ModNetworking.sendShakeNearby(sl, this.position(), 38.0, 1.45F, 18);
        broadcastArenaMessage(sl, restrainedByRodeo
                ? "§a§l⚡ FUSION DISRUPTED! §bKirin Overheated Mecha (1,600 HP, -25% Armor) — §eSTAGGERED 3.0s! Attack now!"
                : "§5§l⚡ PERFECT SYNCHRONIZATION! §cFull-Power Kirin Mecha (2,200 HP, 24 Armor) — §d15s INVULNERABLE OVERDRIVE SHIELD!");
    }

    private void tickMechaForm(ServerLevel sl, @Nullable WezaemonBossEntity owner) {
        if (owner != null) {
            owner.syncMergedPosition(this.position().add(0.0, 3.0, 0.0));
        }

        // Outcome A: 3-second Overheated Electrical Stagger (free punish window!)
        int stagger = getMechaStaggerTicks();
        if (stagger > 0) {
            stagger--;
            this.entityData.set(DATA_STAGGER_TICKS, stagger);
            this.getNavigation().stop();
            this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
            if ((stagger % 8) == 0) {
                sl.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 3.0, this.getZ(), 10, 1.6, 1.4, 1.6, 0.08);
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 3.0, this.getZ(), 14, 1.6, 1.6, 1.6, 0.16);
                sl.playSound(null, this.getX(), this.getY() + 3.0, this.getZ(),
                        SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 0.85F, 1.25F);
            }
            if (stagger == 0) {
                sl.playSound(null, this.getX(), this.getY() + 3.0, this.getZ(),
                        SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.3F, 0.92F);
                broadcastArenaMessage(sl, "§e⚠ Kirin Overheated Mecha has recovered from stagger!");
            }
            return;
        }

        // Outcome B: 15-second Invulnerable Overdrive Shield countdown & shatter!
        int shield = getOverdriveShieldTicks();
        if (shield > 0) {
            shield--;
            this.entityData.set(DATA_OVERDRIVE_SHIELD, shield);
            if (shield > 0 && (shield % 25) == 0) {
                ShockwaveRingEntity.spawn(sl, this.position().add(0.0, 0.4, 0.0), 8.0F, 0x9B4DFF, 16);
            }
            if (shield == 0) {
                ShockwaveRingEntity.spawn(sl, this.position().add(0.0, 0.4, 0.0), 12.5F, 0x42F5FF, 22);
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 3.2, this.getZ(), 48, 2.2, 2.2, 2.2, 0.22);
                sl.playSound(null, this.getX(), this.getY() + 3.0, this.getZ(),
                        SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.8F, 0.72F);
                sl.playSound(null, this.getX(), this.getY() + 3.0, this.getZ(),
                        SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 1.5F, 0.90F);
                broadcastArenaMessage(sl, "§b§l✦ OVERDRIVE SHIELD DEPLETED! §fKirin Bipedal Mecha is now vulnerable!");
            }
        }

        // Pause offensive AI briefly only during initial non-stagger transform frames
        if (getTransitionInvulnTicks() > 10) {
            return;
        }
        LivingEntity target = findTarget(owner);
        if (target == null) return;

        smoothRotateToward(target.position().subtract(this.position()), 9.5F, 1.2F);
        double distSq = this.distanceToSqr(target);
        if (distSq > 42.0) {
            this.getNavigation().moveTo(target, shield > 0 ? 1.15 : 1.05);
        } else {
            this.getNavigation().stop();
        }

        if (this.aiCooldown > 0) {
            this.aiCooldown--;
        } else if (this.actionDuration == 0) {
            int pattern = this.mechaSkillCycle % 3;
            this.mechaSkillCycle++;
            if (shield > 0) {
                // Overdrive Shield Barrage: cross-sweeping 3-cannon lasers, arena lightning strikes, and 12-block cleaves!
                if (pattern == 0) {
                    fireMechaCrossSweepingCannons(sl, target);
                    this.aiCooldown = 30;
                } else if (pattern == 1) {
                    castMechaArenaLightning(sl, target);
                    this.aiCooldown = 32;
                } else {
                    castMechaMumeiSweep(sl, target);
                    this.aiCooldown = 28;
                }
            } else {
                // Standard Heavy Mecha Combat Rotation: alternating 3 cannons, 12-block cleave, jet-assisted slam!
                if (pattern == 0) {
                    fireMechaTripleLaserCannons(sl, target);
                    this.aiCooldown = 44;
                } else if (pattern == 1 && distSq <= 169.0) {
                    castMechaMumeiSweep(sl, target);
                    this.aiCooldown = 36;
                } else {
                    castMechaJetSlam(sl, target);
                    this.aiCooldown = 46;
                }
            }
        }
    }

    /** Outcome B Overdrive Attack: Cross-sweeping 3-cannon laser barrages converging in an X-sweep! */
    private void fireMechaCrossSweepingCannons(ServerLevel sl, LivingEntity target) {
        startAction(ACT_MECHA_TRIPLE, 34);
        float[] sweepHalfDeg = { 22.0F, 6.0F, -18.0F };
        for (int pulseIdx = 0; pulseIdx < sweepHalfDeg.length; pulseIdx++) {
            final float deg = sweepHalfDeg[pulseIdx];
            int delay = pulseIdx * 7;
            Runnable pulse = () -> {
                if (!this.isAlive() || getKirinForm() != FORM_MECHA) return;
                LivingEntity liveTarget = target.isAlive() ? target : findTarget(getWezaemonOwner());
                if (liveTarget == null) return;
                float yr = this.yBodyRot * Mth.DEG_TO_RAD;
                double rightX = -Mth.cos(yr), rightZ = -Mth.sin(yr);
                double fwdX = -Mth.sin(yr), fwdZ = Mth.cos(yr);
                Vec3 aimCenter = liveTarget.position().add(0.0, liveTarget.getBbHeight() * 0.5, 0.0);

                Vec3[] hardpoints = {
                        this.position().add(rightX * 1.75 + fwdX * 0.90, 4.55, rightZ * 1.75 + fwdZ * 0.90),
                        this.position().add(-rightX * 1.75 + fwdX * 0.90, 4.55, -rightZ * 1.75 + fwdZ * 0.90),
                        this.position().add(fwdX * 0.65, 4.85, fwdZ * 0.65)
                };
                float[] yawOffsets = { +deg, -deg, 0.0F };
                int[] colors = { 0x3EF5FF, 0x3EF5FF, 0xB86BFF };
                for (int i = 0; i < 3; i++) {
                    Vec3 start = hardpoints[i];
                    Vec3 baseDir = aimCenter.subtract(start).normalize();
                    float rad = yawOffsets[i] * Mth.DEG_TO_RAD;
                    Vec3 d = new Vec3(
                            baseDir.x * Mth.cos(rad) - baseDir.z * Mth.sin(rad),
                            baseDir.y,
                            baseDir.x * Mth.sin(rad) + baseDir.z * Mth.cos(rad)).normalize();
                    LaserBeamEntity.spawn(sl, this, start, start.add(d.scale(28.0)),
                            i == 2 ? 0.80F : 0.60F, colors[i], 18, i == 2 ? 17.0F : 14.0F, false);
                }
                sl.playSound(null, this.getX(), this.getY() + 4.6, this.getZ(),
                        SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 1.35F, 1.25F);
            };
            if (delay == 0) {
                pulse.run();
            } else {
                scheduleAction(delay, null, pulse);
            }
        }
    }

    /** Outcome B Overdrive Attack: Arena-wide sky lightning strikes + 11.5-block shockwave! */
    private void castMechaArenaLightning(ServerLevel sl, LivingEntity target) {
        startAction(ACT_MECHA_TRIPLE, 28);
        ShockwaveRingEntity.spawn(sl, this.position().add(0.0, 0.3, 0.0), 12.0F, 0x9B4DFF, 20);
        damageNearbyAoE(sl, this.position(), 11.5, 16.0F);
        sl.playSound(null, this.getX(), this.getY() + 3.0, this.getZ(),
                SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 1.7F, 0.90F);

        for (int wave = 0; wave < 2; wave++) {
            final int wIdx = wave;
            Runnable strikeWave = () -> {
                if (!this.isAlive() || getKirinForm() != FORM_MECHA) return;
                Vec3 anchor = (this.arenaCenter != null)
                        ? new Vec3(this.arenaCenter.getX() + 0.5, this.getY(), this.arenaCenter.getZ() + 0.5)
                        : this.position();
                for (ServerPlayer p : sl.getPlayers(pl -> pl.isAlive() && !pl.isSpectator() && pl.distanceToSqr(this) <= 36.0 * 36.0)) {
                    Vec3 top = new Vec3(p.getX(), p.getY() + 16.0, p.getZ());
                    Vec3 bot = new Vec3(p.getX(), p.getY(), p.getZ());
                    LaserBeamEntity.spawn(sl, this, top, bot, 0.54F, 0xC074FF, 15, 15.0F, false);
                }
                for (int i = 0; i < 6; i++) {
                    double ang = (Mth.TWO_PI * i) / 6.0 + wIdx * 0.52 + this.random.nextDouble() * 0.35;
                    double r = 5.0 + this.random.nextDouble() * 19.0;
                    double sx = anchor.x + Math.cos(ang) * r;
                    double sz = anchor.z + Math.sin(ang) * r;
                    Vec3 top = new Vec3(sx, anchor.y + 16.0, sz);
                    Vec3 bot = new Vec3(sx, anchor.y, sz);
                    LaserBeamEntity.spawn(sl, this, top, bot, 0.50F, 0x9B4DFF, 15, 14.0F, false);
                }
                sl.playSound(null, this.getX(), this.getY() + 3.0, this.getZ(),
                        SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.HOSTILE, 1.4F, 0.95F + wIdx * 0.15F);
            };
            if (wIdx == 0) {
                strikeWave.run();
            } else {
                scheduleAction(10, null, strikeWave);
            }
        }
    }

    /** Warhorse 12-Missile Homing Salvo: 3 crisp staggered volleys of 4 micro-missiles from dorsal pods! */
    private void fireMissileBarrage(ServerLevel sl, LivingEntity target) {
        startAction(ACT_MISSILE_BARRAGE, 28);
        for (int volley = 0; volley < 3; volley++) {
            final int vIdx = volley;
            int delay = volley * 5;
            Runnable launchVolley = () -> {
                if (!this.isAlive() || getKirinForm() != FORM_WARHORSE) return;
                LivingEntity liveTarget = target.isAlive() ? target : findTarget(getWezaemonOwner());
                if (liveTarget == null) return;
                sl.playSound(null, this.getX(), this.getY() + 3.0, this.getZ(),
                        SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.HOSTILE, 1.35F, 1.05F + vIdx * 0.08F);
                float yr = this.yBodyRot * Mth.DEG_TO_RAD;
                for (int i = 0; i < 4; i++) {
                    double side = (i % 2 == 0) ? -0.72 : +0.72;
                    double fwd = -0.45 + (i / 2) * 0.75 + (vIdx - 1) * 0.20;
                    Vec3 origin = this.position().add(
                            -Mth.cos(yr) * side - Mth.sin(yr) * fwd,
                            3.35,
                            -Mth.sin(yr) * side + Mth.cos(yr) * fwd);
                    Vec3 launchDir = new Vec3(side * 0.55, 0.88, (this.random.nextDouble() - 0.5) * 0.45).normalize();
                    KirinMissileEntity.spawn(sl, this, liveTarget, origin, launchDir, 8.0F);
                }
            };
            if (delay == 0) {
                launchVolley.run();
            } else {
                scheduleAction(delay, null, launchVolley);
            }
        }
    }

    /** Warhorse Sweeping Laser Fan: 3 staggered sweeping beams across -18° -> 0° -> +18°! */
    private void fireWarhorseLaserSweep(ServerLevel sl, LivingEntity target) {
        startAction(ACT_LASER_SWEEP, 30);
        float[] sweepAnglesDeg = { -18.0F, 0.0F, 18.0F };
        for (int i = 0; i < sweepAnglesDeg.length; i++) {
            final float deg = sweepAnglesDeg[i];
            int delay = i * 4;
            Runnable fireBeam = () -> {
                if (!this.isAlive() || getKirinForm() != FORM_WARHORSE) return;
                LivingEntity liveTarget = target.isAlive() ? target : findTarget(getWezaemonOwner());
                Vec3 start = this.position().add(0.0, 2.8, 0.0);
                Vec3 aim = (liveTarget != null)
                        ? liveTarget.position().add(0.0, liveTarget.getBbHeight() * 0.5, 0.0)
                        : start.add(this.getLookAngle().scale(16.0));
                Vec3 baseDir = aim.subtract(start).normalize();
                float rad = deg * Mth.DEG_TO_RAD;
                Vec3 dir = new Vec3(
                        baseDir.x * Mth.cos(rad) - baseDir.z * Mth.sin(rad),
                        baseDir.y,
                        baseDir.x * Mth.sin(rad) + baseDir.z * Mth.cos(rad)).normalize();
                LaserBeamEntity.spawn(sl, this, start, start.add(dir.scale(24.0)), 0.62F, 0x3EF5FF, 20, 14.0F, false);
                sl.playSound(null, start.x, start.y, start.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 1.3F, 1.35F);
            };
            if (delay == 0) {
                fireBeam.run();
            } else {
                scheduleAction(delay, null, fireBeam);
            }
        }
    }

    /**
     * Heavy Bipedal Mecha Continuous 3-Cannon Alternating Barrage:
     * Cycles Right Shoulder -> Left Shoulder -> Chest Core twice (6 staggered tracking beams every 5 ticks)!
     */
    private void fireMechaTripleLaserCannons(ServerLevel sl, LivingEntity target) {
        startAction(ACT_MECHA_TRIPLE, 34);
        int[] colors = { 0x3EF5FF, 0x3EF5FF, 0xB86BFF };
        for (int shot = 0; shot < 6; shot++) {
            final int hardpointIdx = shot % 3;
            int delay = shot * 5;
            Runnable fireCannon = () -> {
                if (!this.isAlive() || getKirinForm() != FORM_MECHA) return;
                LivingEntity liveTarget = target.isAlive() ? target : findTarget(getWezaemonOwner());
                if (liveTarget == null) return;

                float yr = this.yBodyRot * Mth.DEG_TO_RAD;
                double rightX = -Mth.cos(yr), rightZ = -Mth.sin(yr);
                double fwdX = -Mth.sin(yr), fwdZ = Mth.cos(yr);

                Vec3 start = switch (hardpointIdx) {
                    case 0 -> this.position().add(rightX * 1.75 + fwdX * 0.90, 4.55, rightZ * 1.75 + fwdZ * 0.90);
                    case 1 -> this.position().add(-rightX * 1.75 + fwdX * 0.90, 4.55, -rightZ * 1.75 + fwdZ * 0.90);
                    default -> this.position().add(fwdX * 0.65, 4.85, fwdZ * 0.65);
                };
                Vec3 aimCenter = liveTarget.position().add(0.0, liveTarget.getBbHeight() * 0.5, 0.0);
                Vec3 dir = aimCenter.subtract(start).normalize();
                boolean isChestCore = (hardpointIdx == 2);
                LaserBeamEntity.spawn(sl, this, start, start.add(dir.scale(28.0)),
                        isChestCore ? 0.80F : 0.56F, colors[hardpointIdx], 20, isChestCore ? 17.0F : 13.0F, false);
                sl.playSound(null, start.x, start.y, start.z,
                        isChestCore ? SoundEvents.WARDEN_SONIC_BOOM : SoundEvents.BEACON_DEACTIVATE,
                        SoundSource.HOSTILE, isChestCore ? 1.35F : 1.15F, isChestCore ? 1.25F : 1.50F);
            };
            if (delay == 0) {
                fireCannon.run();
            } else {
                scheduleAction(delay, null, fireCannon);
            }
        }
    }

    /** Heavy Bipedal Mecha 12-Block Colossal Nodachi Arc Sweep! */
    private void castMechaMumeiSweep(ServerLevel sl, LivingEntity target) {
        startAction(ACT_MECHA_SLASH, 24);
        Vec3 origin = this.position().add(0.0, 2.4, 0.0);
        Vec3 dir = target.position().subtract(this.position());
        Vec3 flat = new Vec3(dir.x, 0.0, dir.z);
        if (flat.lengthSqr() < 1e-4) flat = this.getLookAngle();
        flat = flat.normalize();

        EnergySlashEntity.spawn(sl, this, origin.add(flat.scale(2.0)), flat, 1.75F, 11.5F, 14.0F, 0xD86BFF, 24.0F, false);
        ShockwaveRingEntity.spawn(sl, this.position().add(0.0, 0.3, 0.0), 12.0F, 0x52F6FF, 18);
        AABB sweepBox = this.getBoundingBox().inflate(12.0, 3.0, 12.0);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, sweepBox, this::isValidBossVictim)) {
            Vec3 diff = e.position().subtract(this.position());
            double hDistSq = diff.horizontalDistanceSqr();
            if (hDistSq <= 12.0 * 12.0) {
                Vec3 n = hDistSq > 1e-4 ? new Vec3(diff.x, 0.0, diff.z).normalize() : flat;
                if (n.dot(flat) > -0.15) {
                    e.hurt(sl.damageSources().mobAttack(this), 24.0F);
                    e.setDeltaMovement(n.x * 1.45, 0.45, n.z * 1.45);
                    e.hurtMarked = true;
                }
            }
        }
        sl.playSound(null, this.getX(), this.getY() + 2.5, this.getZ(),
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.8F, 0.58F);
        ModNetworking.sendShakeNearby(sl, this.position(), 28.0, 1.15F, 12);
    }

    /** Heavy Bipedal Mecha Jet-Assisted Ground Slam: thruster launch -> mid-air surge -> 11.5-block seismic crater! */
    private void castMechaJetSlam(ServerLevel sl, LivingEntity target) {
        startAction(ACT_MECHA_JET_SLAM, 34);
        Vec3 dir = target.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
        Vec3 flat = dir.lengthSqr() > 1e-4 ? dir.normalize() : this.getLookAngle().multiply(1.0, 0.0, 1.0).normalize();

        // Ignition & skyward thruster boost
        this.setDeltaMovement(flat.x * 0.55, 0.96, flat.z * 0.55);
        this.hurtMarked = true;
        sl.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 1.0, this.getZ(), 36, 1.4, 0.6, 1.4, 0.12);
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 1.2, this.getZ(), 28, 1.0, 0.8, 1.0, 0.10);
        sl.playSound(null, this.getX(), this.getY() + 2.0, this.getZ(),
                SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.HOSTILE, 1.7F, 0.62F);

        // Mid-air jet dive toward target
        scheduleAction(12, null, () -> {
            if (!this.isAlive() || getKirinForm() != FORM_MECHA) return;
            LivingEntity liveTarget = target.isAlive() ? target : findTarget(getWezaemonOwner());
            Vec3 dive = (liveTarget != null)
                    ? liveTarget.position().subtract(this.position()).multiply(1.0, 0.0, 1.0)
                    : flat;
            Vec3 diveDir = dive.lengthSqr() > 1e-4 ? dive.normalize() : flat;
            this.setDeltaMovement(diveDir.x * 1.15, -1.25, diveDir.z * 1.15);
            this.hurtMarked = true;
            sl.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 2.5, this.getZ(), 20, 1.2, 1.2, 1.2, 0.08);
        });

        // Seismic crater ground impact!
        scheduleAction(20, null, () -> {
            if (!this.isAlive() || getKirinForm() != FORM_MECHA) return;
            Vec3 impact = this.position();
            ShockwaveRingEntity.spawn(sl, impact.add(0.0, 0.25, 0.0), 11.5F, 0x42F5FF, 24);
            ShockwaveRingEntity.spawn(sl, impact.add(0.0, 0.55, 0.0), 8.0F, 0xB86BFF, 18);
            damageNearbyAoE(sl, impact, 11.5, 26.0F);
            sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, impact.x, impact.y + 0.6, impact.z, 2, 1.4, 0.4, 1.4, 0.0);
            sl.sendParticles(ParticleTypes.CLOUD, impact.x, impact.y + 0.8, impact.z, 44, 3.2, 0.8, 3.2, 0.14);
            sl.playSound(null, impact.x, impact.y + 1.0, impact.z,
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.0F, 0.62F);
            ModNetworking.sendShakeNearby(sl, impact, 36.0, 1.65F, 18);
        });
    }

    private void startAction(int act, int ticks) {
        this.entityData.set(DATA_ACTION, act);
        this.entityData.set(DATA_ACTION_TICK, 0);
        this.actionDuration = ticks;
    }

    @Nullable
    private LivingEntity findTarget(@Nullable WezaemonBossEntity owner) {
        LivingEntity t = this.getTarget();
        if (t != null && t.isAlive() && !WezaemonBossEntity.isWezaemonOrKirin(t)) return t;
        if (owner != null && owner.getTarget() != null && owner.getTarget().isAlive()
                && !WezaemonBossEntity.isWezaemonOrKirin(owner.getTarget())) {
            this.setTarget(owner.getTarget());
            return owner.getTarget();
        }
        Player nearest = this.level().getNearestPlayer(this, 48.0);
        if (nearest != null && !nearest.isCreative() && !nearest.isSpectator()) {
            this.setTarget(nearest);
            return nearest;
        }
        return null;
    }

    private void updateKirinBossBar() {
        int form = getKirinForm();
        if (form == FORM_WARHORSE) {
            int secs = (getFusionCountdown() + 19) / 20;
            this.bossEvent.setColor(BossEvent.BossBarColor.YELLOW);
            this.bossEvent.setName(Component.literal("⚡ Kirin — Mecha Fusion Countdown: " + secs + "s [Mount & Hold SHIFT 10s!]"));
            this.bossEvent.setProgress(Mth.clamp(getFusionCountdown() / (float) FUSION_COUNTDOWN_MAX, 0.0F, 1.0F));
        } else if (getOverdriveShieldTicks() > 0) {
            int secs = (getOverdriveShieldTicks() + 19) / 20;
            this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
            this.bossEvent.setName(Component.literal("⚡ KIRIN OVERDRIVE MECHA — INVULNERABLE SHIELD (" + secs + "s)"));
            this.bossEvent.setProgress(Mth.clamp(getOverdriveShieldTicks() / (float) OVERDRIVE_SHIELD_TICKS, 0.0F, 1.0F));
        } else if (getMechaStaggerTicks() > 0) {
            float secs = getMechaStaggerTicks() / 20.0F;
            this.bossEvent.setColor(BossEvent.BossBarColor.RED);
            this.bossEvent.setName(Component.literal(String.format("⚡ Kirin Overheated Mecha — STAGGERED %.1fs! (%d/%d HP)",
                    secs, Math.round(this.getHealth()), Math.round(this.getMaxHealth()))));
            this.bossEvent.setProgress(Mth.clamp(this.getHealth() / this.getMaxHealth(), 0.0F, 1.0F));
        } else {
            this.bossEvent.setColor(BossEvent.BossBarColor.BLUE);
            String label = isMechaWeakened() ? "⚔ Kirin — Overheated Mecha (" : "⚔ Kirin — Heavy Bipedal Mecha (";
            this.bossEvent.setName(Component.literal(label + Math.round(this.getHealth()) + "/" + Math.round(this.getMaxHealth()) + " HP)"));
            this.bossEvent.setProgress(Mth.clamp(this.getHealth() / this.getMaxHealth(), 0.0F, 1.0F));
        }
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        if (this.dismissedSilently) {
            return;
        }
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY() + 2.5, this.getZ(), 2, 1.2, 1.2, 1.2, 0.0);
            sl.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 2.0, this.getZ(), 32, 2.0, 2.0, 2.0, 0.12);
            sl.playSound(null, this.getX(), this.getY() + 2.5, this.getZ(),
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.6F, 0.72F);
            WezaemonBossEntity owner = getWezaemonOwner();
            if (owner != null && owner.isAlive()) {
                owner.onKirinMechaDestroyed(this.position());
            }
        }
    }

    private void damageNearbyAoE(ServerLevel sl, Vec3 center, double radius, float dmg) {
        AABB box = new AABB(center.x - radius, center.y - 1.5, center.z - radius,
                center.x + radius, center.y + 3.5, center.z + radius);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, box, this::isValidBossVictim)) {
            if (e.position().distanceToSqr(center) <= radius * radius) {
                e.hurt(sl.damageSources().mobAttack(this), dmg);
                Vec3 push = e.position().subtract(center);
                if (push.lengthSqr() > 1e-4) {
                    Vec3 n = push.normalize();
                    e.push(n.x * 0.75, 0.35, n.z * 0.75);
                    e.hurtMarked = true;
                }
            }
        }
    }

    private void broadcastArenaMessage(ServerLevel sl, String msg) {
        for (ServerPlayer p : sl.getPlayers(pl -> pl.distanceToSqr(this) <= 64.0 * 64.0)) {
            p.sendSystemMessage(Component.literal(msg));
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "kirin_ctrl", 0, state -> PlayState.STOP));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("WezaemonState", getWezaemonState().getId());
        tag.putInt("KirinForm", getKirinForm());
        tag.putInt("FusionTicks", getFusionCountdown());
        tag.putInt("TransitionInvuln", getTransitionInvulnTicks());
        tag.putInt("OverdriveShieldTicks", getOverdriveShieldTicks());
        tag.putInt("MechaStaggerTicks", getMechaStaggerTicks());
        tag.putBoolean("MechaWeakened", isMechaWeakened());
        if (this.wezaemonUuid != null) tag.putUUID("WezaemonOwner", this.wezaemonUuid);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(DATA_MECHA_WEAKENED, tag.getBoolean("MechaWeakened"));
        if (tag.contains("WezaemonState")) {
            syncStateFromWezaemon(WezaemonState.fromId(tag.getInt("WezaemonState")), tag.getInt("TransitionInvuln"));
        } else {
            setKirinForm(tag.getInt("KirinForm"));
            this.entityData.set(DATA_TRANSITION_INVULN, tag.getInt("TransitionInvuln"));
        }
        this.entityData.set(DATA_FUSION_TICKS, tag.getInt("FusionTicks"));
        this.entityData.set(DATA_OVERDRIVE_SHIELD, tag.getInt("OverdriveShieldTicks"));
        this.entityData.set(DATA_STAGGER_TICKS, tag.getInt("MechaStaggerTicks"));
        if (tag.hasUUID("WezaemonOwner")) this.wezaemonUuid = tag.getUUID("WezaemonOwner");
    }
}
