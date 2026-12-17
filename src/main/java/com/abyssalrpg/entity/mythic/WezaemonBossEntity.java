package com.abyssalrpg.entity.mythic;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.entity.mythic.wezaemon.KirinMissileEntity;
import com.abyssalrpg.entity.mythic.wezaemon.WezaemonState;
import com.abyssalrpg.entity.vfx.EnergySlashEntity;
import com.abyssalrpg.entity.vfx.LaserBeamEntity;
import com.abyssalrpg.entity.vfx.ShockwaveRingEntity;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.registry.ModEntities;
import com.abyssalrpg.registry.ModItems;
import com.abyssalrpg.structure.WezaemonArenaManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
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
import org.joml.Vector3f;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;

import java.util.Arrays;
import java.util.UUID;

/**
 * **Wezaemon the Tombguard (`abyssalrpg:wezaemon_boss`) — Seven Colossi Endgame Raid Boss (`WezaemonState`):**
 * - `IDLE_SEALED`: Dormant during altar ritual or sealed state (invulnerable, cherry petals drifting).
 * - `PHASE1_SOLO` (`100% -> 70%` of `1,200 HP`, `20` Armor, `100%` KB Res, `30.0` Damage Cap):
 *   Colossus Weather-Style swordsmanship with `1.2s` Iaido Counter-Stance (`> 3` hits in `2s` -> armor-piercing
 *   **Seiten** counter-slash) and chained `Raiun -> Donzen` combos.
 * - `PHASE2_KIRIN_STEED` (`<= 70% HP`): 2s transition invulnerability + cyan-white steam & lightning burst,
 *   summons `KirinGolemEntity` Warhorse (`1,500 HP`, `22` Armor), mounts up, and starts the **30-second** Mecha Countdown
 *   (`10s` Shift rodeo restraint weakens the upcoming Mecha form by 20% HP).
 * - `PHASE2B_BIPEDAL_MECHA`: Heavy Bipedal Mecha (`2,200 HP`, `24` Armor, `35.0` Damage Cap)
 *   with Wezaemon seated in the open chest cockpit.
 * - `PHASE3_PURE_IAIDO`: Dedicated **`1,000 HP`** Second-Wind health bar (`22` Armor, `50%` armor-pierce resistance,
 *   `25.0` Damage Cap, `+50%` movement & attack speed), **`45%` frontal sword deflection** (`85%` damage block +
 *   360° **Kaiten** whirlwind retaliation), seamless 4-hit chains (`Raiun -> Seiten -> Kaiten -> Donzen`), and a
 *   **Mandatory `1 HP` Last-Stand Tensei Gate** (`12-block` knockback pulse -> `1.8s` wind-pull `Tensei` `20-block` vertical beam).
 * - `DEFEATED`: Disables 34-block arena barriers, restores day/night cycle, dismisses any linked Kirin,
 *   plays a cherry-blossom dissipation burst, and drops `mumei` + `kirin_core`.
 */
public final class WezaemonBossEntity extends AbstractGeoMythicBoss {
    public static final float PHASE1_MAX_HP      = 1200.0F;
    public static final float MAX_HP             = PHASE1_MAX_HP;
    public static final float PHASE1_ARMOR       = 20.0F;
    public static final float PHASE1_DAMAGE_CAP  = 30.0F;

    public static final float PHASE3_MAX_HP      = 1000.0F;
    public static final float PHASE3_ARMOR       = 22.0F;
    public static final float PHASE3_DAMAGE_CAP  = 25.0F;

    public static final float HITBOX_WIDTH = 0.95F;
    public static final float HITBOX_HEIGHT = 2.65F;
    public static final float HITBOX_EYE_HEIGHT = 2.25F;
    public static final float RENDER_SCALE = 1.15F;

    public static final int PHASE_1_SOLO   = 1;
    public static final int PHASE_2_KIRIN  = 2;
    public static final int PHASE_3_TENSEI = 3;

    public static final int SKILL_IDLE           = 0;
    public static final int SKILL_SEITEN         = 1;
    public static final int SKILL_DONZEN         = 2;
    public static final int SKILL_RAIUN          = 3;
    public static final int SKILL_TENSEI_CHARGE  = 4;
    public static final int SKILL_TENSEI_SLASH   = 5;
    public static final int SKILL_IAIDO_GUARD    = 6;
    public static final int SKILL_SEITEN_COUNTER = 7;
    public static final int SKILL_KAITEN         = 8;

    private static final ResourceLocation PHASE3_SPEED_MOD = AbyssalRpgMod.id("wezaemon_phase3_speed");
    private static final ResourceLocation PHASE3_ATK_SPEED_MOD = AbyssalRpgMod.id("wezaemon_phase3_attack_speed");
    public static final int IAIDO_GUARD_TICKS = 24;               // 1.2 seconds counter-guard window
    private static final long IAIDO_HIT_WINDOW_TICKS = 40L;       // 2.0 seconds burst window
    private static final int IAIDO_HIT_THRESHOLD = 4;             // > 3 hits in 2s triggers Iaido guard
    public static final int TENSEI_CHARGE_TICKS = 36;             // 1.8 seconds wind-pull Iaido charge
    private static final double TENSEI_RANGE = 20.0;              // 20-block vertical sky-splitting beam
    private static final double LAST_STAND_KNOCKBACK_RADIUS = 12.0;
    private static final int LAST_STAND_INVULN_TICKS = 60;        // 3.0s covers 36t charge + 18t slash + 6t poise
    private static final int SUMMON_TRANSITION_INVULN_TICKS = 40; // 2.0 seconds Kirin summon protection

    private static final DustParticleOptions VIOLET_TENSEI_DUST =
            new DustParticleOptions(new Vector3f(0.71F, 0.36F, 1.0F), 1.35F);
    private static final DustParticleOptions WHITE_TENSEI_DUST =
            new DustParticleOptions(new Vector3f(0.95F, 0.99F, 1.0F), 1.25F);
    private static final DustParticleOptions CYAN_GUARD_DUST =
            new DustParticleOptions(new Vector3f(0.55F, 0.96F, 1.0F), 1.25F);

    private static final EntityDataAccessor<Integer> DATA_STATE =
            SynchedEntityData.defineId(WezaemonBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(WezaemonBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SKILL =
            SynchedEntityData.defineId(WezaemonBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SKILL_TICK =
            SynchedEntityData.defineId(WezaemonBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_MERGED =
            SynchedEntityData.defineId(WezaemonBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_TRANSITION_INVULN =
            SynchedEntityData.defineId(WezaemonBossEntity.class, EntityDataSerializers.INT);

    @Nullable
    private UUID kirinUuid;
    private int skillDuration = 0;
    private int skillCooldown = 26;
    private int tenseiCooldown = 120;
    private int comboCounter = 0;
    private Vec3 dashDir = Vec3.ZERO;
    private boolean droppedRewardsAtCenter = false;

    // Phase 1 Iaido Counter-Stance tracking (> 3 hits within 2 seconds)
    private final long[] recentHitTicks = new long[8];
    private int recentHitCursor = 0;
    private int iaidoGuardCooldown = 0;

    // Chained combo queue (P1: Raiun -> Donzen; P3: Raiun -> Seiten -> Kaiten -> Donzen)
    private int queuedChainSkill = SKILL_IDLE;
    private int queuedChainDelay = 0;
    private int phase3ChainStep = 0;

    // Phase 3 Frontal Deflection cooldown & Mandatory 1 HP Last-Stand Tensei Gate
    private int deflectCooldown = 0;
    private boolean hasTriggeredLastStandTensei = false;

    public WezaemonBossEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level, BossEvent.BossBarColor.WHITE);
        this.xpReward = 420;
    }

    public static AttributeSupplier.Builder createBossAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, Math.min(VANILLA_SAFE_MAX_HEALTH_ATTR, PHASE1_MAX_HP))
                .add(Attributes.ATTACK_DAMAGE, 18.0)
                .add(Attributes.ATTACK_SPEED, 4.0)
                .add(Attributes.ARMOR, PHASE1_ARMOR)
                .add(Attributes.ARMOR_TOUGHNESS, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.35)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.STEP_HEIGHT, 1.5);
    }

    @Override
    public float getColossalScale(int floor) {
        return 1.0F;
    }

    @Override
    public float getBossToughness() {
        return getWezaemonState() == WezaemonState.PHASE3_PURE_IAIDO ? 12.0F : 10.0F;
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

        boolean isP3 = (getWezaemonState() == WezaemonState.PHASE3_PURE_IAIDO);
        float targetMaxHp = isP3 ? PHASE3_MAX_HP : PHASE1_MAX_HP;
        float targetArmor = isP3 ? PHASE3_ARMOR : PHASE1_ARMOR;

        setAttr(Attributes.MAX_HEALTH, Math.min(VANILLA_SAFE_MAX_HEALTH_ATTR, targetMaxHp));
        initializeBossHealth(targetMaxHp);
        setAttr(Attributes.ATTACK_DAMAGE, isP3 ? 22.0 : 18.0);
        setAttr(Attributes.ARMOR, targetArmor);
        setBossDefense(targetArmor);
        setAttr(Attributes.ARMOR_TOUGHNESS, isP3 ? 12.0 : 10.0);
        setAttr(Attributes.MOVEMENT_SPEED, 0.35);
        setAttr(Attributes.KNOCKBACK_RESISTANCE, 1.0);
        setAttr(Attributes.SCALE, 1.0);
        this.xpReward = 420;
        updateWezaemonBossBar();
    }

    public float getActiveDamageCap() {
        return getWezaemonState() == WezaemonState.PHASE3_PURE_IAIDO ? PHASE3_DAMAGE_CAP : PHASE1_DAMAGE_CAP;
    }

    /**
     * Phase 3 grants **50% Armor-Piercing Resistance**:
     * - Weapon armor-pierce fractions are halved (`pierce * 0.50F`).
     * - Armor-bypassing / True Damage sources (excluding `/kill`) still suffer `50%` of Wezaemon's defense reduction!
     */
    @Override
    protected float computeCustomDefenseDamage(DamageSource source, float rawDamage) {
        if (getWezaemonState() == WezaemonState.PHASE3_PURE_IAIDO) {
            if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                return rawDamage;
            }
            if (source.is(DamageTypeTags.BYPASSES_ARMOR)
                    || com.abyssalrpg.combat.ExcaliburCombatHandler.isTrueDamageActive()) {
                float fullReduction = computeEffectiveDefensePoints(rawDamage, 0.0F) / 25.0F;
                float resisted = rawDamage * (1.0F - fullReduction * 0.50F);
                return rawDamage > 0.0F ? Math.max(getMinDamagePerHit(), resisted) : 0.0F;
            }
            float pierce = Math.max(
                    Math.max(
                            com.abyssalrpg.combat.DualBladeCombatHandler.getActiveArmorPierceFraction(this, source),
                            com.abyssalrpg.combat.TogetsuCombatHandler.getActiveArmorPierceFraction(this, source)),
                    Math.max(
                            com.abyssalrpg.combat.KatanaCombatHandler.getActiveArmorPierceFraction(this, source),
                            Math.max(
                                    com.abyssalrpg.combat.SeaWeaponsCombatHandler.getActiveArmorPierceFraction(this, source),
                                    com.abyssalrpg.combat.KiritoDualBladesHandler.getActiveArmorPierceFraction(this, source))));
            float reduction = computeEffectiveDefensePoints(rawDamage, pierce * 0.50F) / 25.0F;
            float reduced = rawDamage * (1.0F - reduction);
            return rawDamage > 0.0F ? Math.max(getMinDamagePerHit(), reduced) : 0.0F;
        }
        return super.computeCustomDefenseDamage(source, rawDamage);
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
        float cap = getActiveDamageCap();
        if (beforeHp - afterHp > cap) {
            afterHp = Math.max(0.0F, beforeHp - cap);
            this.setHealth(afterHp);
        }

        // Mandatory 1 HP Last-Stand Tensei Gate in Phase 3: Wezaemon CANNOT be slain until he executes Tensei!
        if (getWezaemonState() == WezaemonState.PHASE3_PURE_IAIDO
                && !this.hasTriggeredLastStandTensei
                && this.getHealth() <= 1.0F) {
            this.setHealth(1.0F);
            this.hasTriggeredLastStandTensei = true;
            if (this.level() instanceof ServerLevel sl) {
                triggerLastStandTensei(sl);
            }
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_STATE, WezaemonState.PHASE1_SOLO.getId());
        builder.define(DATA_PHASE, PHASE_1_SOLO);
        builder.define(DATA_SKILL, SKILL_IDLE);
        builder.define(DATA_SKILL_TICK, 0);
        builder.define(DATA_MERGED, false);
        builder.define(DATA_TRANSITION_INVULN, 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 40.0F));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    // =========================================================================
    // ZERO FRIENDLY FIRE BOND — WEZAEMON & KIRIN ARE ONE ENTITY
    // =========================================================================
    public static boolean isWezaemonOrKirin(@Nullable Entity entity) {
        return entity instanceof WezaemonBossEntity
                || entity instanceof KirinGolemEntity
                || entity instanceof KirinMissileEntity;
    }

    @Override
    public boolean isAlliedTo(Entity other) {
        if (isWezaemonOrKirin(other)) {
            return true;
        }
        return super.isAlliedTo(other);
    }

    @Override
    public boolean isValidBossVictim(@Nullable LivingEntity entity) {
        if (isWezaemonOrKirin(entity)) {
            return false;
        }
        return super.isValidBossVictim(entity);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (isWezaemonOrKirin(target)) {
            return false;
        }
        if (!getWezaemonState().isCombatActive()) {
            return false;
        }
        return super.canAttack(target);
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (isWezaemonOrKirin(target)) {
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

    public void setWezaemonState(WezaemonState newState) {
        this.entityData.set(DATA_STATE, newState.getId());
        int legacyPhase = newState.toLegacyPhase();
        this.entityData.set(DATA_PHASE, legacyPhase);
        syncPhaseData(legacyPhase);
    }

    public int getBossPhase() { return this.entityData.get(DATA_PHASE); }
    public int getSkillState() { return this.entityData.get(DATA_SKILL); }
    public int getSkillTick() { return this.entityData.get(DATA_SKILL_TICK); }
    public boolean isMergedIntoKirin() {
        return this.entityData.get(DATA_MERGED) || getWezaemonState().isMergedIntoKirin();
    }
    public int getTransitionInvulnTicks() { return this.entityData.get(DATA_TRANSITION_INVULN); }
    public void setTransitionInvulnTicks(int ticks) { this.entityData.set(DATA_TRANSITION_INVULN, Math.max(0, ticks)); }

    /** Binds Wezaemon to the Moonlit Cherry Blossom Arena center `(0, 0, 0)` for Kirin's rift summon & victory loot! */
    public void setArenaCenter(@Nullable BlockPos center) {
        this.arenaCenter = center != null ? center.immutable() : null;
    }

    @Nullable
    public BlockPos getArenaCenter() {
        return this.arenaCenter;
    }

    /** Places Wezaemon in `IDLE_SEALED` before awakening from the Tombstone Altar. */
    public void sealAtAltar() {
        setWezaemonState(WezaemonState.IDLE_SEALED);
        this.entityData.set(DATA_SKILL, SKILL_IDLE);
        this.entityData.set(DATA_SKILL_TICK, 0);
        this.skillDuration = 0;
        setTransitionInvulnTicks(20);
    }

    /** Clean transition `IDLE_SEALED -> PHASE1_SOLO` at the climax of the 3-second Altar Awakening ritual. */
    public void awakenFromAltar(ServerLevel sl) {
        setWezaemonState(WezaemonState.PHASE1_SOLO);
        setTransitionInvulnTicks(20); // Brief 1s awakening poise
        this.skillCooldown = 26;
        sl.sendParticles(ParticleTypes.CHERRY_LEAVES, this.getX(), this.getY() + 1.8, this.getZ(),
                40, 2.8, 1.6, 2.8, 0.04);
    }

    @Nullable
    public KirinGolemEntity getLinkedKirin() {
        if (this.kirinUuid == null || !(this.level() instanceof ServerLevel sl)) {
            return null;
        }
        return sl.getEntity(this.kirinUuid) instanceof KirinGolemEntity k ? k : null;
    }

    /** Called by KirinGolemEntity to synchronize fused/unfused state across both entities atomically. */
    public void syncStateFromKirin(WezaemonState newState, boolean merged, Vec3 pos, int invulnTicks) {
        setWezaemonState(newState);
        if (invulnTicks > 0) {
            setTransitionInvulnTicks(invulnTicks);
        }
        setMergedIntoKirin(merged, pos);
    }

    public void setMergedIntoKirin(boolean merged, Vec3 pos) {
        if (merged && this.isPassenger()) {
            this.stopRiding();
        }
        this.entityData.set(DATA_MERGED, merged);
        this.setInvisible(merged);
        this.noPhysics = merged;
        this.setPos(pos.x, pos.y, pos.z);
        this.setDeltaMovement(Vec3.ZERO);
        if (merged) {
            this.entityData.set(DATA_SKILL, SKILL_IDLE);
            this.entityData.set(DATA_SKILL_TICK, 0);
            this.skillDuration = 0;
        }
    }

    public void syncMergedPosition(Vec3 pos) {
        this.setPos(pos.x, pos.y, pos.z);
        this.setDeltaMovement(Vec3.ZERO);
    }

    /** Called by KirinGolemEntity when Bipedal Mecha HP reaches 0 -> `PHASE3_PURE_IAIDO`! */
    public void onKirinMechaDestroyed(Vec3 ejectPos) {
        if (getWezaemonState() == WezaemonState.PHASE3_PURE_IAIDO || getWezaemonState() == WezaemonState.DEFEATED) {
            return;
        }
        this.kirinUuid = null;
        enterPhase3PureIaido(ejectPos, true);
    }

    private void enterPhase3PureIaido(Vec3 ejectPos, boolean fromMechaDestruction) {
        if (this.isPassenger()) {
            this.stopRiding();
        }
        setMergedIntoKirin(false, ejectPos.add(0.0, 0.4, 0.0));
        setWezaemonState(WezaemonState.PHASE3_PURE_IAIDO);
        this.entityData.set(DATA_HAS_ENTERED_PHASE2, true);
        this.entityData.set(DATA_ENRAGED_VISUAL, true);
        setTransitionInvulnTicks(34); // 1.7s Final Awakening protection frames
        this.setDeltaMovement(0.0, 0.58, 0.0);
        this.hurtMarked = true;
        this.skillCooldown = 14;
        this.tenseiCooldown = 75;
        this.queuedChainSkill = SKILL_IDLE;
        this.queuedChainDelay = 0;
        this.phase3ChainStep = 0;
        this.hasTriggeredLastStandTensei = false;

        // Dedicated 1,000 HP Second-Wind Phase 3 health bar + 22 Armor + 100% KB resistance!
        setAttr(Attributes.MAX_HEALTH, Math.min(VANILLA_SAFE_MAX_HEALTH_ATTR, PHASE3_MAX_HP));
        initializeBossHealth(PHASE3_MAX_HP);
        setAttr(Attributes.ATTACK_DAMAGE, 22.0);
        setAttr(Attributes.ARMOR, PHASE3_ARMOR);
        setBossDefense(PHASE3_ARMOR);
        setAttr(Attributes.ARMOR_TOUGHNESS, 12.0);
        setAttr(Attributes.KNOCKBACK_RESISTANCE, 1.0);

        // Permanent +50% movement speed & +50% attack speed boost in Phase 3!
        AttributeInstance spd = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (spd != null) {
            spd.removeModifier(PHASE3_SPEED_MOD);
            spd.addPermanentModifier(new AttributeModifier(PHASE3_SPEED_MOD, 0.50, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        AttributeInstance atkSpd = this.getAttribute(Attributes.ATTACK_SPEED);
        if (atkSpd != null) {
            atkSpd.removeModifier(PHASE3_ATK_SPEED_MOD);
            atkSpd.addPermanentModifier(new AttributeModifier(PHASE3_ATK_SPEED_MOD, 0.50, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }

        if (this.level() instanceof ServerLevel sl) {
            // If triggered directly by <= 30% HP while Kirin was still active, cleanly dismiss Kirin!
            if (!fromMechaDestruction) {
                KirinGolemEntity activeKirin = getLinkedKirin();
                if (activeKirin != null && activeKirin.isAlive()) {
                    activeKirin.dismissSilentlyForPhase3(sl);
                }
                this.kirinUuid = null;
            }

            // Ejection radial shockwave knockback pushing nearby enemies back!
            ShockwaveRingEntity.spawn(sl, ejectPos.add(0.0, 0.25, 0.0), 12.0F, 0xB45CFF, 24);
            ShockwaveRingEntity.spawn(sl, ejectPos.add(0.0, 0.45, 0.0), 9.0F, 0xE8FFFF, 18);
            AABB pushBox = new AABB(ejectPos.x - 11.5, ejectPos.y - 2.0, ejectPos.z - 11.5,
                    ejectPos.x + 11.5, ejectPos.y + 4.5, ejectPos.z + 11.5);
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, pushBox, this::isValidBossVictim)) {
                Vec3 away = e.position().subtract(ejectPos);
                double distSq = away.horizontalDistanceSqr();
                if (distSq <= 11.5 * 11.5) {
                    Vec3 dir = distSq > 1e-4 ? new Vec3(away.x, 0.0, away.z).normalize() : new Vec3(0.0, 0.0, 1.0);
                    e.setDeltaMovement(dir.x * 1.45, 0.58, dir.z * 1.45);
                    e.hurtMarked = true;
                }
            }
            sl.sendParticles(ParticleTypes.WITCH, ejectPos.x, ejectPos.y + 1.4, ejectPos.z,
                    48, 1.8, 1.4, 1.8, 0.14);
            sl.sendParticles(ParticleTypes.END_ROD, ejectPos.x, ejectPos.y + 1.4, ejectPos.z,
                    42, 1.6, 1.6, 1.6, 0.12);
            sl.sendParticles(ParticleTypes.CHERRY_LEAVES, ejectPos.x, ejectPos.y + 2.0, ejectPos.z,
                    44, 3.0, 1.8, 3.0, 0.05);
            sl.playSound(null, ejectPos.x, ejectPos.y + 1.5, ejectPos.z,
                    SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 1.6F, 1.12F);
            sl.playSound(null, ejectPos.x, ejectPos.y + 1.5, ejectPos.z,
                    SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 1.2F, 1.35F);
            ModNetworking.sendShakeNearby(sl, ejectPos, 38.0, 1.4F, 18);
            broadcastArenaMessage(sl, "§d§l⚔ THỨC TỈNH CUỐI CÙNG — GIAI ĐOẠN 3 (1,000 HP): KIẾM THUẬT THUẦN TÚY (+50% TỐC ĐỘ, PHẢN KIẾM 45%) & TUYỆT KỸ TENSEI!");
        }
    }

    /**
     * Mandatory 1 HP Last-Stand Tensei Gate: invulnerability + 12-block knockback pulse + guaranteed 1.8s wind-pull Tensei!
     */
    private void triggerLastStandTensei(ServerLevel sl) {
        Vec3 pos = this.position();
        setTransitionInvulnTicks(LAST_STAND_INVULN_TICKS);
        this.queuedChainSkill = SKILL_IDLE;
        this.queuedChainDelay = 0;
        this.phase3ChainStep = 0;
        this.setDeltaMovement(0.0, 0.0, 0.0);

        // 12-block radial knockback pulse clearing space for the final Sky Clear!
        ShockwaveRingEntity.spawn(sl, pos.add(0.0, 0.25, 0.0), (float) LAST_STAND_KNOCKBACK_RADIUS, 0xB45CFF, 26);
        ShockwaveRingEntity.spawn(sl, pos.add(0.0, 0.50, 0.0), 9.0F, 0xF0FFFF, 20);
        AABB pushBox = new AABB(
                pos.x - LAST_STAND_KNOCKBACK_RADIUS, pos.y - 2.5, pos.z - LAST_STAND_KNOCKBACK_RADIUS,
                pos.x + LAST_STAND_KNOCKBACK_RADIUS, pos.y + 5.0, pos.z + LAST_STAND_KNOCKBACK_RADIUS);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, pushBox, this::isValidBossVictim)) {
            Vec3 away = e.position().subtract(pos);
            double distSq = away.horizontalDistanceSqr();
            if (distSq <= LAST_STAND_KNOCKBACK_RADIUS * LAST_STAND_KNOCKBACK_RADIUS) {
                Vec3 dir = distSq > 1e-4 ? new Vec3(away.x, 0.0, away.z).normalize() : new Vec3(0.0, 0.0, 1.0);
                e.setDeltaMovement(dir.x * 1.75, 0.62, dir.z * 1.75);
                e.hurtMarked = true;
            }
        }
        sl.sendParticles(ParticleTypes.WITCH, pos.x, pos.y + 1.4, pos.z, 52, 2.2, 1.4, 2.2, 0.16);
        sl.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + 1.6, pos.z, 46, 2.0, 1.6, 2.0, 0.14);
        sl.playSound(null, pos.x, pos.y + 1.5, pos.z,
                SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 1.9F, 1.25F);
        sl.playSound(null, pos.x, pos.y + 1.5, pos.z,
                SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 2.0F, 0.72F);
        ModNetworking.sendShakeNearby(sl, pos, 40.0, 1.6F, 20);

        startSkill(SKILL_TENSEI_CHARGE, TENSEI_CHARGE_TICKS);
        this.tenseiCooldown = 999;
        broadcastArenaMessage(sl, "§d§l⚔ TUYỆT MỆNH NHẤT KÍCH (1 HP) — WEZAEMON BÙNG NỔ LỰC ĐẨY & TỤ LỰC §f§lTENSEI (SKY CLEAR)!");
    }

    /** Instant armor-piercing Seiten counter-slash when struck during Phase 1 Iaido Guard! */
    private void triggerSeitenCounter(ServerLevel sl, @Nullable Entity attacker) {
        this.iaidoGuardCooldown = 70;
        this.queuedChainSkill = SKILL_IDLE;
        this.queuedChainDelay = 0;

        Vec3 look;
        if (attacker != null) {
            Vec3 toAtk = attacker.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
            look = toAtk.lengthSqr() > 1e-4 ? toAtk.normalize() : this.getLookAngle().multiply(1.0, 0.0, 1.0).normalize();
            smoothRotateToward(toAtk, 180.0F, 1.5F);
        } else {
            look = this.getLookAngle().multiply(1.0, 0.0, 1.0);
            look = look.lengthSqr() > 1e-4 ? look.normalize() : new Vec3(0.0, 0.0, 1.0);
        }

        startSkill(SKILL_SEITEN_COUNTER, 14);
        this.skillCooldown = 22;

        Vec3 origin = this.position().add(0.0, 1.45, 0.0);
        EnergySlashEntity.spawn(sl, this, origin.add(look.scale(1.1)), look, 1.85F, 7.6F, 4.0F, 0xC8FFFF, 0.0F, false);
        ShockwaveRingEntity.spawn(sl, this.position().add(0.0, 0.25, 0.0), 7.5F, 0x88F7FF, 16);

        AABB cone = this.getBoundingBox().inflate(7.5, 2.5, 7.5);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, cone, this::isValidBossVictim)) {
            Vec3 diff = e.position().subtract(this.position());
            double hDistSq = diff.horizontalDistanceSqr();
            if (hDistSq > 7.5 * 7.5) continue;
            Vec3 dir = hDistSq > 1e-4 ? new Vec3(diff.x, 0.0, diff.z).normalize() : look;
            if (dir.dot(look) >= -0.10 || e == attacker) {
                // Armor-piercing counter-slash + heavy knockback!
                e.hurt(sl.damageSources().indirectMagic(this, this), 22.0F);
                e.setDeltaMovement(dir.x * 1.65, 0.50, dir.z * 1.65);
                e.hurtMarked = true;
            }
        }
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, origin.x, origin.y, origin.z, 34, 1.2, 0.8, 1.2, 0.20);
        sl.sendParticles(ParticleTypes.SWEEP_ATTACK, origin.x + look.x * 2.2, origin.y, origin.z + look.z * 2.2, 4, 0.8, 0.2, 0.8, 0.0);
        sl.playSound(null, origin.x, origin.y, origin.z,
                SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.3F, 1.75F);
        sl.playSound(null, origin.x, origin.y, origin.z,
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.7F, 1.45F);
        ModNetworking.sendShakeNearby(sl, origin, 24.0, 1.15F, 10);
        broadcastArenaMessage(sl, "§b§l⚡ PHẢN ĐÒN SEITEN (XUYÊN GIÁP)!");
    }

    /** 360° Kaiten whirlwind slash — used for Phase 3 45% frontal deflect retaliation & step 3 of the 4-hit chain! */
    private void executeKaitenWhirlwind(ServerLevel sl, Vec3 forward) {
        Vec3 pos = this.position();
        Vec3 mid = pos.add(0.0, 1.4, 0.0);
        Vec3 opposite = forward.scale(-1.0);
        EnergySlashEntity.spawn(sl, this, mid.add(forward.scale(1.0)), forward, 1.75F, 7.2F, 8.0F, 0xB45CFF, 0.0F, false);
        EnergySlashEntity.spawn(sl, this, mid.add(opposite.scale(1.0)), opposite, 1.75F, 7.2F, -8.0F, 0x88F7FF, 0.0F, false);
        ShockwaveRingEntity.spawn(sl, pos.add(0.0, 0.22, 0.0), 7.5F, 0xB45CFF, 16);

        AABB ring = this.getBoundingBox().inflate(7.5, 2.2, 7.5);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, ring, this::isValidBossVictim)) {
            Vec3 away = e.position().subtract(pos);
            double hDistSq = away.horizontalDistanceSqr();
            if (hDistSq <= 7.5 * 7.5) {
                Vec3 dir = hDistSq > 1e-4 ? new Vec3(away.x, 0.0, away.z).normalize() : forward;
                e.hurt(sl.damageSources().mobAttack(this), 20.0F);
                e.setDeltaMovement(dir.x * 1.15, 0.36, dir.z * 1.15);
                e.hurtMarked = true;
            }
        }
        sl.sendParticles(ParticleTypes.SWEEP_ATTACK, mid.x, mid.y, mid.z, 8, 2.4, 0.3, 2.4, 0.0);
        sl.sendParticles(ParticleTypes.WITCH, mid.x, mid.y, mid.z, 26, 2.2, 0.6, 2.2, 0.12);
        sl.playSound(null, mid.x, mid.y, mid.z,
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.6F, 1.25F);
        sl.playSound(null, mid.x, mid.y, mid.z,
                SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.HOSTILE, 1.2F, 1.35F);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // 1. Absolute Zero-Friendly-Fire guard against Kirin, Kirin missiles, and self!
        if (isWezaemonOrKirin(source.getEntity()) || isWezaemonOrKirin(source.getDirectEntity())) {
            return false;
        }
        // 2. Allow /kill (BYPASSES_INVULNERABILITY), block damage during sealed/merged/transition frames
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            WezaemonState state = getWezaemonState();
            if (state == WezaemonState.IDLE_SEALED || isMergedIntoKirin() || getTransitionInvulnTicks() > 0) {
                if (this.level() instanceof ServerLevel sl && getTransitionInvulnTicks() > 0) {
                    sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 1.5, this.getZ(),
                            6, 0.5, 0.7, 0.5, 0.08);
                }
                return false;
            }

            // 3. Phase 1 Iaido Counter-Stance: striking Wezaemon during 1.2s guard triggers instant armor-piercing Seiten!
            if (this.level() instanceof ServerLevel sl && getSkillState() == SKILL_IAIDO_GUARD) {
                triggerSeitenCounter(sl, source.getEntity());
                return false;
            }

            // 3.5. Canon Tombguard Stat Equalization: normalize equalized player damage (18-22 basic / 35 skill)!
            amount = WezaemonArenaManager.normalizeEqualizedOutgoingDamage(this, source, amount);

            // 4. Phase 3 Frontal Sword Deflection (45% chance): block 85% damage & immediately retaliate with 360° Kaiten!
            if (this.level() instanceof ServerLevel sl
                    && state == WezaemonState.PHASE3_PURE_IAIDO
                    && this.deflectCooldown <= 0
                    && getSkillState() != SKILL_TENSEI_CHARGE
                    && getSkillState() != SKILL_TENSEI_SLASH
                    && getSkillState() != SKILL_KAITEN
                    && !source.is(DamageTypeTags.IS_PROJECTILE)
                    && source.getDirectEntity() instanceof LivingEntity attacker
                    && !isWezaemonOrKirin(attacker)) {
                Vec3 forward = Vec3.directionFromRotation(0.0F, this.getYRot()).normalize();
                Vec3 toAtk = attacker.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
                double dot = toAtk.lengthSqr() > 1e-4 ? forward.dot(toAtk.normalize()) : 1.0;
                if (dot >= 0.30 && this.random.nextFloat() < 0.45F) {
                    amount *= 0.15F; // 85% damage blocked!
                    this.deflectCooldown = 22;
                    sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 1.5, this.getZ(),
                            22, 0.65, 0.65, 0.65, 0.18);
                    sl.playSound(null, this.getX(), this.getY() + 1.5, this.getZ(),
                            SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1.5F, 1.45F);
                    sl.playSound(null, this.getX(), this.getY() + 1.5, this.getZ(),
                            SoundEvents.ANVIL_PLACE, SoundSource.HOSTILE, 1.0F, 1.9F);
                    startSkill(SKILL_KAITEN, 14);
                    this.skillCooldown = 14;
                    this.queuedChainSkill = SKILL_IDLE;
                    this.phase3ChainStep = 0;
                    executeKaitenWhirlwind(sl, forward);
                }
            }
        }

        boolean hit = super.hurt(source, amount);
        if (hit && !this.level().isClientSide && this.isAlive()) {
            ServerLevel sl = (ServerLevel) this.level();
            WezaemonState state = getWezaemonState();
            float hpRatio = this.getHealth() / this.getMaxHealth();

            // Final Awakening trigger: <= 30% HP -> PHASE3_PURE_IAIDO (even if Kirin is still in Warhorse!)
            if (hpRatio <= 0.30F && state != WezaemonState.PHASE3_PURE_IAIDO && state != WezaemonState.DEFEATED) {
                enterPhase3PureIaido(this.position(), false);
            } else if (state == WezaemonState.PHASE1_SOLO && hpRatio <= 0.70F) {
                enterPhase2SummonKirin(sl);
            } else if (state == WezaemonState.PHASE1_SOLO
                    && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                    && this.iaidoGuardCooldown <= 0
                    && getSkillState() != SKILL_IAIDO_GUARD
                    && getSkillState() != SKILL_SEITEN_COUNTER) {
                // Phase 1 anti-burst Iaido Counter-Stance: > 3 hits within 2 seconds (40 ticks)
                long now = sl.getGameTime();
                this.recentHitTicks[this.recentHitCursor++ & 7] = now;
                int recentCount = 0;
                for (long stamp : this.recentHitTicks) {
                    if (stamp > 0L && (now - stamp) <= IAIDO_HIT_WINDOW_TICKS) {
                        recentCount++;
                    }
                }
                if (recentCount >= IAIDO_HIT_THRESHOLD) {
                    Arrays.fill(this.recentHitTicks, 0L);
                    this.queuedChainSkill = SKILL_IDLE;
                    this.queuedChainDelay = 0;
                    startSkill(SKILL_IAIDO_GUARD, IAIDO_GUARD_TICKS);
                    this.iaidoGuardCooldown = 80;
                    this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
                    ShockwaveRingEntity.spawn(sl, this.position().add(0.0, 0.22, 0.0), 4.8F, 0x88F7FF, 16);
                    sl.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 1.45, this.getZ(),
                            18, 0.65, 0.75, 0.65, 0.05);
                    sl.playSound(null, this.getX(), this.getY() + 1.5, this.getZ(),
                            SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.5F, 1.65F);
                    broadcastArenaMessage(sl, "§f§l⚔ WEZAEMON VÀO THẾ PHẢN ĐÒN IAIDO (1.2s) — ĐÁNH VÀO SẼ ĂN SEITEN XUYÊN GIÁP!");
                }
            }
        }
        return hit;
    }

    private void enterPhase2SummonKirin(ServerLevel sl) {
        setWezaemonState(WezaemonState.PHASE2_KIRIN_STEED);
        setTransitionInvulnTicks(SUMMON_TRANSITION_INVULN_TICKS); // 2.0s transition invulnerability!
        this.entityData.set(DATA_SKILL, SKILL_IDLE);
        this.entityData.set(DATA_SKILL_TICK, 0);
        this.skillDuration = 0;

        KirinGolemEntity kirin = ModEntities.KIRIN_GOLEM.create(sl);
        if (kirin != null) {
            // Reserve the open arena center (0, 0, 0) for Kirin's Phase 2 rift summon when inside an arena!
            Vec3 spawnPos = (this.arenaCenter != null)
                    ? new Vec3(this.arenaCenter.getX() + 0.5, this.arenaCenter.getY() + 1.05, this.arenaCenter.getZ() + 0.5)
                    : this.position().add(2.2, 0.15, 1.8);
            kirin.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, this.getYRot(), 0.0F);
            kirin.setWezaemonOwner(this);
            kirin.syncStateFromWezaemon(WezaemonState.PHASE2_KIRIN_STEED, SUMMON_TRANSITION_INVULN_TICKS);
            if (this.getTarget() != null && !isWezaemonOrKirin(this.getTarget())) {
                kirin.setTarget(this.getTarget());
            }
            sl.addFreshEntity(kirin);
            this.kirinUuid = kirin.getUUID();

            // Mount Wezaemon cleanly onto Kirin's back (players right-clicking Kirin auto-dismount Wezaemon for Rodeo!)
            this.startRiding(kirin, true);

            // Burst of cyan-white steam & lightning particles + visual lightning bolt at Kirin summon!
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
            if (bolt != null) {
                bolt.moveTo(spawnPos.x, spawnPos.y + 0.1, spawnPos.z);
                bolt.setVisualOnly(true);
                sl.addFreshEntity(bolt);
            }
            sl.sendParticles(ParticleTypes.CLOUD, spawnPos.x, spawnPos.y + 1.8, spawnPos.z,
                    48, 2.2, 1.4, 2.2, 0.12);
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, spawnPos.x, spawnPos.y + 2.2, spawnPos.z,
                    44, 1.8, 1.8, 1.8, 0.18);
            sl.sendParticles(ParticleTypes.END_ROD, spawnPos.x, spawnPos.y + 2.0, spawnPos.z,
                    28, 1.5, 1.6, 1.5, 0.10);
        }

        ShockwaveRingEntity.spawn(sl, this.position().add(0.0, 0.25, 0.0), 11.5F, 0x3EF5FF, 24);
        ShockwaveRingEntity.spawn(sl, this.position().add(0.0, 0.45, 0.0), 8.0F, 0xE8FFFF, 18);
        sl.playSound(null, this.getX(), this.getY() + 2.0, this.getZ(),
                SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 1.6F, 1.0F);
        sl.playSound(null, this.getX(), this.getY() + 2.0, this.getZ(),
                SoundEvents.HORSE_ANGRY, SoundSource.HOSTILE, 1.4F, 0.72F);
        broadcastArenaMessage(sl, "§b§l⚡ GIAI ĐOẠN 2: WEZAEMON TRIỆU HỒI & CƯỠI THẦN CƠ KIRIN (1,500 HP)! Chuột phải cưỡi lên Kirin & giữ SHIFT 10s trong 30s để chặn Hợp Thể!");
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            tickClientVfx();
            return;
        }

        ServerLevel sl = (ServerLevel) this.level();

        // Hard safety: never keep Kirin or another Wezaemon as target!
        if (isWezaemonOrKirin(this.getTarget())) {
            this.setTarget(null);
        }

        int inv = getTransitionInvulnTicks();
        if (inv > 0) {
            this.entityData.set(DATA_TRANSITION_INVULN, inv - 1);
            if ((inv % 4) == 0) {
                sl.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 1.3, this.getZ(),
                        4, 0.65, 0.85, 0.65, 0.04);
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 1.5, this.getZ(),
                        5, 0.7, 0.9, 0.7, 0.08);
            }
        }
        if (this.iaidoGuardCooldown > 0) this.iaidoGuardCooldown--;
        if (this.deflectCooldown > 0) this.deflectCooldown--;

        updateWezaemonBossBar();

        WezaemonState state = getWezaemonState();
        if (state == WezaemonState.IDLE_SEALED || state == WezaemonState.DEFEATED) {
            this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
            if (state == WezaemonState.IDLE_SEALED && (this.tickCount % 6) == 0) {
                sl.sendParticles(ParticleTypes.CHERRY_LEAVES, this.getX(), this.getY() + 2.4, this.getZ(),
                        2, 1.2, 0.8, 1.2, 0.01);
            }
            return;
        }

        if (isMergedIntoKirin()) {
            this.setDeltaMovement(Vec3.ZERO);
            // Safety fallback if Kirin disappeared unexpectedly
            if (this.kirinUuid == null || sl.getEntity(this.kirinUuid) == null) {
                onKirinMechaDestroyed(this.position());
            }
            return;
        }

        // Wait during 2s summon transition invuln frames before unleashing attacks
        if (inv > 10 && state == WezaemonState.PHASE2_KIRIN_STEED) {
            return;
        }

        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive() || isWezaemonOrKirin(target)) {
            Player nearest = this.level().getNearestPlayer(this, 48.0);
            if (nearest != null && !nearest.isCreative() && !nearest.isSpectator()) {
                this.setTarget(nearest);
                target = nearest;
            } else {
                target = null;
            }
        }

        if (this.skillDuration > 0) {
            tickActiveSkill(sl, target);
            return;
        }

        if (target == null) return;
        boolean p3 = (state == WezaemonState.PHASE3_PURE_IAIDO);
        Vec3 toTarget = target.position().subtract(this.position());
        smoothRotateToward(toTarget, p3 ? 18.0F : 12.0F, 1.35F);
        double distSq = this.distanceToSqr(target);

        // Execute queued chained combo skill with minimal recovery pause (P1: Raiun->Donzen, P3: Raiun->Seiten->Kaiten->Donzen)
        if (!this.isPassenger() && this.queuedChainSkill != SKILL_IDLE) {
            if (this.queuedChainDelay > 0) {
                this.queuedChainDelay--;
                return;
            }
            int nextSkill = this.queuedChainSkill;
            this.queuedChainSkill = SKILL_IDLE;
            launchChainedSkill(sl, target, nextSkill, p3);
            return;
        }

        // When mounted on Kirin Warhorse, let Kirin control locomotion while Wezaemon launches Seiten wind crescents!
        if (this.isPassenger()) {
            if (this.skillCooldown > 0) {
                this.skillCooldown--;
                return;
            }
            if (distSq <= 24.0 * 24.0) {
                startSkill(SKILL_SEITEN, 18);
                this.skillCooldown = 40;
            }
            return;
        }

        if (distSq > 12.0) {
            this.getNavigation().moveTo(target, p3 ? 1.58 : 1.22);
        } else {
            this.getNavigation().stop();
        }

        if (p3 && this.tenseiCooldown > 0) {
            this.tenseiCooldown--;
        }
        if (this.skillCooldown > 0) {
            this.skillCooldown--;
            return;
        }

        // Phase 3 signature: periodic 1.8s wind-pull Iaido sheath charge -> TENSEI (Sky Clear) 20-block vertical beam!
        if (p3 && this.tenseiCooldown <= 0 && distSq <= 400.0) {
            startSkill(SKILL_TENSEI_CHARGE, TENSEI_CHARGE_TICKS);
            this.tenseiCooldown = 165;
            ShockwaveRingEntity.spawn(sl, this.position().add(0.0, 0.2, 0.0), 7.0F, 0xB45CFF, 20);
            sl.playSound(null, this.getX(), this.getY() + 1.5, this.getZ(),
                    SoundEvents.BEACON_AMBIENT, SoundSource.HOSTILE, 1.5F, 1.55F);
            broadcastArenaMessage(sl, "§d§l⚔ WEZAEMON THU KIẾM VÀO VỎ — HÚT GIÓ TỤ LỰC TUYỆT KỸ: §f§lTENSEI (SKY CLEAR)!");
            return;
        }

        if (p3) {
            // Phase 3 Seamless 4-Hit Chain: Raiun -> Seiten -> Kaiten -> Donzen!
            this.phase3ChainStep = 1;
            launchChainedSkill(sl, target, SKILL_RAIUN, true);
        } else {
            // Phase 1 Colossus Swordsmanship: alternate Seiten and chained Raiun -> Donzen combo!
            int choice = this.comboCounter % 2;
            this.comboCounter++;
            if (choice == 0) {
                // Chained Raiun -> Donzen with minimal 3-tick recovery pause!
                this.queuedChainSkill = SKILL_DONZEN;
                this.queuedChainDelay = 3;
                launchChainedSkill(sl, target, SKILL_RAIUN, false);
            } else {
                startSkill(SKILL_SEITEN, 18);
                this.skillCooldown = 28;
            }
        }
    }

    private void launchChainedSkill(ServerLevel sl, LivingEntity target, int skill, boolean p3) {
        Vec3 toTarget = target.position().subtract(this.position());
        Vec3 flat = new Vec3(toTarget.x, 0.0, toTarget.z);
        Vec3 dir = flat.lengthSqr() > 1e-4 ? flat.normalize() : this.getLookAngle().multiply(1.0, 0.0, 1.0).normalize();
        smoothRotateToward(toTarget, 180.0F, 1.5F);

        switch (skill) {
            case SKILL_RAIUN -> {
                this.dashDir = dir;
                startSkill(SKILL_RAIUN, p3 ? 14 : 20);
                if (p3 && this.phase3ChainStep == 1) {
                    this.queuedChainSkill = SKILL_SEITEN;
                    this.queuedChainDelay = 2;
                    this.phase3ChainStep = 2;
                }
                this.skillCooldown = p3 ? 16 : 30;
            }
            case SKILL_SEITEN -> {
                startSkill(SKILL_SEITEN, p3 ? 12 : 18);
                if (p3 && this.phase3ChainStep == 2) {
                    this.queuedChainSkill = SKILL_KAITEN;
                    this.queuedChainDelay = 2;
                    this.phase3ChainStep = 3;
                }
                this.skillCooldown = p3 ? 16 : 28;
            }
            case SKILL_KAITEN -> {
                startSkill(SKILL_KAITEN, 14);
                executeKaitenWhirlwind(sl, dir);
                if (p3 && this.phase3ChainStep == 3) {
                    this.queuedChainSkill = SKILL_DONZEN;
                    this.queuedChainDelay = 2;
                    this.phase3ChainStep = 4;
                }
                this.skillCooldown = 16;
            }
            case SKILL_DONZEN -> {
                startSkill(SKILL_DONZEN, p3 ? 16 : 24);
                this.setDeltaMovement(dir.x * 0.42, 0.74, dir.z * 0.42);
                this.hurtMarked = true;
                this.phase3ChainStep = 0;
                this.skillCooldown = p3 ? 20 : 32;
            }
            default -> {
                startSkill(SKILL_SEITEN, p3 ? 12 : 18);
                this.skillCooldown = p3 ? 16 : 28;
            }
        }
    }

    private void tickClientVfx() {
        if (isMergedIntoKirin()) {
            return;
        }
        int sk = getSkillState();
        // Crisp cyan-silver Iaido guard glint ring during 1.2s Phase 1 counter-stance!
        if (sk == SKILL_IAIDO_GUARD) {
            for (int i = 0; i < 3; i++) {
                double ang = (this.tickCount * 0.45) + i * (Mth.TWO_PI / 3.0);
                this.level().addParticle(CYAN_GUARD_DUST,
                        this.getX() + Math.cos(ang) * 1.35,
                        this.getY() + 1.15,
                        this.getZ() + Math.sin(ang) * 1.35,
                        0.0, 0.02, 0.0);
            }
            return;
        }
        // Distinct Violet-White Aura & Spiraling Wind-Pull Charging Ring VFX during 1.8s Tensei Iaido Charge!
        if (sk == SKILL_TENSEI_CHARGE) {
            float prog = Mth.clamp(getSkillTick() / (float) TENSEI_CHARGE_TICKS, 0.0F, 1.0F);
            double ringR = Mth.lerp(prog, 4.4, 1.15);
            for (int i = 0; i < 4; i++) {
                double ang = (this.tickCount * 0.38) + i * (Mth.HALF_PI);
                double px = this.getX() + Math.cos(ang) * ringR;
                double pz = this.getZ() + Math.sin(ang) * ringR;
                this.level().addParticle((i & 1) == 0 ? VIOLET_TENSEI_DUST : WHITE_TENSEI_DUST,
                        px, this.getY() + 0.18 + (i % 2) * 0.15, pz, 0.0, 0.03, 0.0);
                // Inward converging violet-white energy streaks + swirling wind toward the sheathed Mumei
                double sx = this.getX() + Math.cos(ang + 0.4) * (ringR + 1.4);
                double sz = this.getZ() + Math.sin(ang + 0.4) * (ringR + 1.4);
                this.level().addParticle((i & 1) == 0 ? ParticleTypes.WITCH : ParticleTypes.END_ROD,
                        sx, this.getY() + 0.6 + this.random.nextDouble() * 1.8, sz,
                        -Math.cos(ang + 0.4) * 0.22, 0.03, -Math.sin(ang + 0.4) * 0.22);
            }
        } else if (getWezaemonState() == WezaemonState.PHASE3_PURE_IAIDO && (this.tickCount % 3) == 0) {
            // Subtle persistent violet-white Iaido aura in Phase 3
            double ang = this.random.nextDouble() * Mth.TWO_PI;
            double r = 0.55 + this.random.nextDouble() * 0.55;
            this.level().addParticle((this.tickCount % 6 == 0) ? VIOLET_TENSEI_DUST : WHITE_TENSEI_DUST,
                    this.getX() + Math.cos(ang) * r,
                    this.getY() + 0.35 + this.random.nextDouble() * 1.9,
                    this.getZ() + Math.sin(ang) * r,
                    0.0, 0.04, 0.0);
        }
    }

    private void startSkill(int skill, int duration) {
        this.entityData.set(DATA_SKILL, skill);
        this.entityData.set(DATA_SKILL_TICK, 0);
        this.skillDuration = duration;
    }

    private void tickActiveSkill(ServerLevel sl, @Nullable LivingEntity target) {
        int sk = getSkillState();
        int t = getSkillTick() + 1;
        this.entityData.set(DATA_SKILL_TICK, t);
        if (target != null && sk != SKILL_TENSEI_SLASH) {
            smoothRotateToward(target.position().subtract(this.position()), 14.0F, 1.35F);
        }

        Vec3 look = (target != null)
                ? target.position().subtract(this.position()).multiply(1.0, 0.0, 1.0)
                : this.getLookAngle().multiply(1.0, 0.0, 1.0);
        if (look.lengthSqr() < 1e-4) look = new Vec3(0.0, 0.0, 1.0);
        look = look.normalize();

        switch (sk) {
            case SKILL_SEITEN -> {
                // Seiten: fast horizontal wind crescent slash
                int hitTick = (this.skillDuration <= 14) ? 4 : 6;
                if (t == hitTick) {
                    EnergySlashEntity.spawn(sl, this, this.position().add(0.0, 1.45, 0.0).add(look.scale(1.2)),
                            look, 1.75F, 6.4F, 6.0F, 0x88F7FF, 18.0F, false);
                    sl.playSound(null, this.getX(), this.getY() + 1.5, this.getZ(),
                            SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.5F, 1.35F);
                }
            }
            case SKILL_DONZEN -> {
                // Donzen: spring-leg leap -> ground-cracking overhead slam
                int diveTick = (this.skillDuration <= 18) ? 7 : 10;
                int impactTick = (this.skillDuration <= 18) ? 10 : 14;
                if (t == diveTick) {
                    this.setDeltaMovement(look.x * 1.05, -0.92, look.z * 1.05);
                    this.hurtMarked = true;
                }
                if (t == impactTick) {
                    Vec3 impact = this.position().add(look.scale(2.2));
                    ShockwaveRingEntity.spawn(sl, impact.add(0.0, 0.15, 0.0), 7.2F, 0x62E8FF, 18);
                    AABB slamBox = new AABB(impact.x - 7.2, impact.y - 1.5, impact.z - 7.2,
                            impact.x + 7.2, impact.y + 3.2, impact.z + 7.2);
                    for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, slamBox, this::isValidBossVictim)) {
                        if (e.position().distanceToSqr(impact) <= 7.2 * 7.2) {
                            e.hurt(sl.damageSources().mobAttack(this), 22.0F);
                            e.push(0.0, 0.62, 0.0);
                            e.hurtMarked = true;
                        }
                    }
                    sl.sendParticles(ParticleTypes.EXPLOSION, impact.x, impact.y + 0.5, impact.z, 2, 0.6, 0.2, 0.6, 0.0);
                    sl.playSound(null, impact.x, impact.y, impact.z,
                            SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.35F, 0.85F);
                    ModNetworking.sendShakeNearby(sl, impact, 26.0, 1.2F, 12);
                }
            }
            case SKILL_RAIUN -> {
                // Raiun: high-speed dark-violet lightning dash-slash through target
                int startDash = (this.skillDuration <= 16) ? 3 : 5;
                int endDash = (this.skillDuration <= 16) ? 9 : 11;
                if (t >= startDash && t <= endDash) {
                    this.setDeltaMovement(this.dashDir.x * 1.62, 0.05, this.dashDir.z * 1.62);
                    this.hurtMarked = true;
                    sl.sendParticles(ParticleTypes.WITCH, this.getX(), this.getY() + 1.3, this.getZ(),
                            10, 0.4, 0.6, 0.4, 0.08);
                    AABB dashHit = this.getBoundingBox().inflate(2.4, 1.0, 2.4);
                    for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, dashHit, this::isValidBossVictim)) {
                        e.hurt(sl.damageSources().mobAttack(this), 20.0F);
                        e.push(this.dashDir.x * 0.78, 0.34, this.dashDir.z * 0.78);
                        e.hurtMarked = true;
                    }
                    if (t == startDash + 2) {
                        EnergySlashEntity.spawn(sl, this, this.position().add(0.0, 1.4, 0.0),
                                this.dashDir, 1.65F, 5.2F, 42.0F, 0x8E2DE2, 16.0F, false);
                        sl.playSound(null, this.getX(), this.getY() + 1.5, this.getZ(),
                                SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.HOSTILE, 1.35F, 1.25F);
                    }
                }
            }
            case SKILL_IAIDO_GUARD -> {
                // 1.2s Iaido counter-guard stance: poised & motionless, waiting for an attacker to strike!
                this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
                if (t % 6 == 0) {
                    sl.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 1.35, this.getZ(),
                            5, 0.55, 0.55, 0.55, 0.02);
                }
            }
            case SKILL_SEITEN_COUNTER, SKILL_KAITEN -> {
                this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
            }
            case SKILL_TENSEI_CHARGE -> {
                // 1.8-second (36-tick) wind-pull Iaido sheath charge with violet-white aura & pulsing rings!
                this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
                // Active 18-block wind-pull vacuum drawing fighters toward the line of fire!
                AABB pullBox = this.getBoundingBox().inflate(18.0, 6.0, 18.0);
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, pullBox, this::isValidBossVictim)) {
                    Vec3 toward = this.position().subtract(e.position());
                    double hDist = Math.sqrt(toward.horizontalDistanceSqr());
                    if (hDist > 2.5 && hDist <= 18.0) {
                        double pullStr = Mth.lerp((hDist - 2.5) / 15.5, 0.14, 0.075);
                        Vec3 dir = new Vec3(toward.x, 0.0, toward.z).normalize();
                        e.push(dir.x * pullStr, 0.0, dir.z * pullStr);
                        e.hurtMarked = true;
                    }
                }
                if (t == 1 || t == 12 || t == 24 || t == 34) {
                    int ringColor = (t == 12 || t == 34) ? 0xF0FFFF : 0xB45CFF;
                    float ringRad = (t == 34) ? 8.5F : 5.8F;
                    ShockwaveRingEntity.spawn(sl, this.position().add(0.0, 0.22, 0.0), ringRad, ringColor, 16);
                }
                if (t % 6 == 0) {
                    sl.sendParticles(ParticleTypes.WITCH, this.getX(), this.getY() + 1.35, this.getZ(),
                            16, 1.5, 1.1, 1.5, 0.08);
                    sl.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 1.35, this.getZ(),
                            14, 1.4, 1.0, 1.4, 0.05);
                    sl.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.6, this.getZ(),
                            6, 3.2, 0.5, 3.2, 0.04);
                    sl.playSound(null, this.getX(), this.getY() + 1.4, this.getZ(),
                            SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.25F, 0.85F + (t / (float) TENSEI_CHARGE_TICKS) * 0.90F);
                }
                if (t >= TENSEI_CHARGE_TICKS) {
                    unleashTenseiSkyClear(sl, look);
                    startSkill(SKILL_TENSEI_SLASH, 18);
                    return;
                }
            }
            case SKILL_TENSEI_SLASH -> {
                this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
            }
            default -> {}
        }

        if (t >= this.skillDuration) {
            this.entityData.set(DATA_SKILL, SKILL_IDLE);
            this.entityData.set(DATA_SKILL_TICK, 0);
            this.skillDuration = 0;
        }
    }

    /**
     * **TENSEI (Sky Clear):** Massive 20-block vertical sky-splitting slash beam tearing through the battlefield!
     */
    private void unleashTenseiSkyClear(ServerLevel sl, Vec3 forward) {
        Vec3 start = this.position().add(0.0, 1.5, 0.0);
        Vec3 end = start.add(forward.scale(TENSEI_RANGE));

        // 1. Massive 20-block violet-white core beam + upper sky-splitting vertical wall beam
        LaserBeamEntity.spawn(sl, this, start, end, 1.20F, 0xF0FFFF, 26, 28.0F, false);
        LaserBeamEntity.spawn(sl, this, start.add(0.0, 3.6, 0.0), end.add(0.0, 8.0, 0.0), 0.92F, 0xB45CFF, 22, 20.0F, false);
        // 2. Vertical 90° Sky-Splitting Crescent Wave sweeping 20 blocks!
        EnergySlashEntity.spawn(sl, this, start.add(forward.scale(1.2)), forward, 1.95F, 10.5F, 90.0F, 0xD8B4FF, 28.0F, false);
        // 3. Direct 20-block corridor slash damage (ensures crisp hit registration along the entire vertical beam)
        Vec3 midBeam = start.add(forward.scale(TENSEI_RANGE * 0.5));
        AABB corridor = new AABB(
                midBeam.x - TENSEI_RANGE * 0.6, start.y - 2.0, midBeam.z - TENSEI_RANGE * 0.6,
                midBeam.x + TENSEI_RANGE * 0.6, start.y + 10.0, midBeam.z + TENSEI_RANGE * 0.6);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, corridor, this::isValidBossVictim)) {
            Vec3 rel = e.position().subtract(this.position());
            double proj = rel.x * forward.x + rel.z * forward.z;
            if (proj >= -1.0 && proj <= TENSEI_RANGE + 1.0) {
                double perpX = rel.x - forward.x * proj;
                double perpZ = rel.z - forward.z * proj;
                if (perpX * perpX + perpZ * perpZ <= 2.75 * 2.75) {
                    e.hurt(sl.damageSources().indirectMagic(this, this), 26.0F);
                    e.push(forward.x * 1.25, 0.65, forward.z * 1.25);
                    e.hurtMarked = true;
                }
            }
        }
        // 4. Shockwave & towering sky-split particle curtain along all 20 blocks
        ShockwaveRingEntity.spawn(sl, this.position().add(0.0, 0.25, 0.0), 12.5F, 0xB45CFF, 26);
        for (int step = 1; step <= (int) TENSEI_RANGE; step++) {
            Vec3 p = start.add(forward.scale(step));
            sl.sendParticles(ParticleTypes.END_ROD, p.x, p.y + 2.8, p.z, 7, 0.28, 4.4, 0.28, 0.06);
            sl.sendParticles(ParticleTypes.WITCH, p.x, p.y + 2.0, p.z, 6, 0.32, 3.2, 0.32, 0.07);
            sl.sendParticles(ParticleTypes.CLOUD, p.x, p.y - 0.8, p.z, 3, 0.45, 0.45, 0.45, 0.05);
        }
        sl.playSound(null, this.getX(), this.getY() + 2.0, this.getZ(),
                SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 2.2F, 0.80F);
        sl.playSound(null, this.getX(), this.getY() + 2.0, this.getZ(),
                SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 1.9F, 1.15F);
        ModNetworking.sendShakeNearby(sl, this.position(), 44.0, 2.0F, 24);
    }

    @Override
    public void die(DamageSource cause) {
        setWezaemonState(WezaemonState.DEFEATED);
        if (this.isPassenger()) {
            this.stopRiding();
        }
        if (this.level() instanceof ServerLevel sl) {
            // 1. Cleanly remove any remaining linked Kirin without re-triggering Phase 3
            KirinGolemEntity linked = getLinkedKirin();
            if (linked != null && linked.isAlive()) {
                linked.dismissSilentlyForDefeat(sl);
            }
            this.kirinUuid = null;

            // 2. Immediately lower the 34-block barrier, restore normal day/night time, and start 30s celebratory cherry shower!
            WezaemonArenaManager.onBossDefeated(sl, this.getUUID());

            // 3. Victory Cleanup: Drop `mumei` and `kirin_core` cleanly at the open arena center `(0, 0, 0)`!
            if (this.arenaCenter != null) {
                double rx = this.arenaCenter.getX() + 0.5;
                double ry = this.arenaCenter.getY() + 1.35;
                double rz = this.arenaCenter.getZ() + 0.5;
                ItemEntity mumeiDrop = new ItemEntity(sl, rx - 0.55, ry, rz, new ItemStack(ModItems.MUMEI));
                mumeiDrop.setDeltaMovement(0.0, 0.22, 0.0);
                mumeiDrop.setGlowingTag(true);
                mumeiDrop.setUnlimitedLifetime();
                sl.addFreshEntity(mumeiDrop);

                ItemEntity coreDrop = new ItemEntity(sl, rx + 0.55, ry, rz, new ItemStack(ModItems.KIRIN_CORE, 2));
                coreDrop.setDeltaMovement(0.0, 0.22, 0.0);
                coreDrop.setGlowingTag(true);
                coreDrop.setUnlimitedLifetime();
                sl.addFreshEntity(coreDrop);

                this.droppedRewardsAtCenter = true;
                ShockwaveRingEntity.spawn(sl, new Vec3(rx, ry - 0.1, rz), 8.0F, 0xFFB8DC, 26);
                sl.sendParticles(ParticleTypes.END_ROD, rx, ry + 0.8, rz, 36, 0.8, 1.4, 0.8, 0.06);
            }

            // 4. Final Cherry-Blossom Dissipation Burst & solemn bell resonance
            Vec3 pos = this.position();
            ShockwaveRingEntity.spawn(sl, pos.add(0.0, 0.25, 0.0), 14.0F, 0xFFB8DC, 32);
            ShockwaveRingEntity.spawn(sl, pos.add(0.0, 0.55, 0.0), 10.0F, 0x88D9C8, 24);
            sl.sendParticles(ParticleTypes.CHERRY_LEAVES, pos.x, pos.y + 1.8, pos.z,
                    120, 4.2, 2.6, 4.2, 0.08);
            sl.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + 1.5, pos.z,
                    55, 1.8, 2.2, 1.8, 0.11);
            sl.sendParticles(ParticleTypes.CLOUD, pos.x, pos.y + 1.0, pos.z,
                    28, 2.0, 1.0, 2.0, 0.06);
            sl.playSound(null, pos.x, pos.y + 1.6, pos.z,
                    SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 2.2F, 0.58F);
            sl.playSound(null, pos.x, pos.y + 1.6, pos.z,
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.6F, 1.15F);
            broadcastArenaMessage(sl, "§d§l✿ WEZAEMON THE TOMBGUARD ĐÃ NGÃ XUỐNG — MÀN ĐÊM ANH ĐÀO TAN BIẾN! (Rơi: Mumei & Kirin Core)");
        }
        super.die(cause);
    }

    @Override
    protected void dropFromLootTable(DamageSource damageSource, boolean hitByPlayer) {
        if (this.droppedRewardsAtCenter) {
            // `mumei` and `kirin_core` were placed ceremonially at the arena center (0, 0, 0); grant bonus ancient scraps!
            if (this.level() instanceof ServerLevel sl && this.arenaCenter != null) {
                ItemEntity shards = new ItemEntity(sl,
                        this.arenaCenter.getX() + 0.5, this.arenaCenter.getY() + 1.25, this.arenaCenter.getZ() + 0.5,
                        new ItemStack(net.minecraft.world.item.Items.NETHERITE_SCRAP, 4));
                shards.setDeltaMovement(0.0, 0.2, 0.0);
                sl.addFreshEntity(shards);
            }
            return;
        }
        super.dropFromLootTable(damageSource, hitByPlayer);
    }

    private void updateWezaemonBossBar() {
        WezaemonState state = getWezaemonState();
        String suffix = switch (state) {
            case IDLE_SEALED            -> " [Phong Ấn Lăng Mộ]";
            case PHASE2_KIRIN_STEED     -> " [Giai Đoạn 2 — Thần Cơ Kirin]";
            case PHASE2B_BIPEDAL_MECHA  -> " [Khoang Lái Bipedal Mecha]";
            case PHASE3_PURE_IAIDO      -> " [Giai Đoạn 3 — Thiên Thanh Tensei!]";
            case DEFEATED               -> " [Đã Bị Đánh Bại]";
            default                     -> " [Giai Đoạn 1 — Kiếm Đạo]";
        };
        this.bossEvent.setColor(state == WezaemonState.PHASE3_PURE_IAIDO ? BossEvent.BossBarColor.PINK : BossEvent.BossBarColor.WHITE);
        this.bossEvent.setName(Component.literal("⚔ Wezaemon the Tombguard" + suffix));
        this.bossEvent.setProgress(Mth.clamp(this.getHealth() / this.getMaxHealth(), 0.0F, 1.0F));
    }

    private void broadcastArenaMessage(ServerLevel sl, String msg) {
        for (ServerPlayer p : sl.getPlayers(pl -> pl.distanceToSqr(this) <= 64.0 * 64.0)) {
            p.sendSystemMessage(Component.literal(msg));
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "wezaemon_ctrl", 0, state -> PlayState.STOP));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("WezaemonState", getWezaemonState().getId());
        tag.putInt("WezaemonPhase", getBossPhase());
        tag.putBoolean("MergedIntoKirin", isMergedIntoKirin());
        tag.putInt("TransitionInvuln", getTransitionInvulnTicks());
        tag.putBoolean("HasTriggeredLastStand", this.hasTriggeredLastStandTensei);
        if (this.kirinUuid != null) tag.putUUID("KirinUuid", this.kirinUuid);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("WezaemonState")) {
            setWezaemonState(WezaemonState.fromId(tag.getInt("WezaemonState")));
        } else {
            int legacy = Math.max(1, tag.getInt("WezaemonPhase"));
            WezaemonState restored = switch (legacy) {
                case PHASE_2_KIRIN  -> WezaemonState.PHASE2_KIRIN_STEED;
                case PHASE_3_TENSEI -> WezaemonState.PHASE3_PURE_IAIDO;
                default             -> WezaemonState.PHASE1_SOLO;
            };
            setWezaemonState(restored);
        }
        this.entityData.set(DATA_MERGED, tag.getBoolean("MergedIntoKirin"));
        setTransitionInvulnTicks(tag.getInt("TransitionInvuln"));
        this.hasTriggeredLastStandTensei = tag.getBoolean("HasTriggeredLastStand");
        if (tag.hasUUID("KirinUuid")) this.kirinUuid = tag.getUUID("KirinUuid");
    }
}
