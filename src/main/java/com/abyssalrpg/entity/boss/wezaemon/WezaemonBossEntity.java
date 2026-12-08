package com.abyssalrpg.entity.boss.wezaemon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * **Wezaemon the Tombguard (`abyssalrpg:wezaemon` · 墓守のウェザエモン)** — Unique Colossus Boss:
 * - Full 3-Phase State Machine (`Machine P1 -> Kirin P2 -> Undead Cracked P3 -> Seiten Taisei -> Tensei -> Clear Sky Finale`).
 * - Complete Weather & Sword Technique arsenal with readable telegraphs, Crouch-dodgeable Head-Height Slash,
 *   Shield-breaking Tachikaze, Unblockable Nyudo-Gumo, Telegraphed Raisho, Armor-scaling Ohshike,
 *   Healing/Smite-interruptible Tenki Yohou, Kasairyu + Hai-Fubuki combo, and 6-tick Parryable TENSEI!
 * - 100% isolated inside `com.abyssalrpg.entity.boss.wezaemon`, ZERO block destruction, ZERO natural spawning.
 */
public final class WezaemonBossEntity extends Monster implements GeoEntity {
    public static final float HITBOX_WIDTH = 0.96F;
    public static final float HITBOX_HEIGHT = 2.68F;
    public static final float HITBOX_EYE_HEIGHT = 2.40F;
    public static final double BASE_MOVE_SPEED = 0.36D;

    // -------------------------------------------------------------------------
    // ACTION STATE IDs (Synced to Client 60+ FPS Zero-Snap Procedural Rig!)
    // -------------------------------------------------------------------------
    public static final int ACT_IDLE               = 0;
    public static final int ACT_BURST_DASH         = 1;
    public static final int ACT_HEAD_SLASH         = 2;
    public static final int ACT_COMBO_1            = 3;
    public static final int ACT_COMBO_2            = 4;
    public static final int ACT_COMBO_3            = 5;
    public static final int ACT_REAR_SPIN          = 6;
    public static final int ACT_PALM_REPEL         = 7;
    public static final int ACT_TACHIKAZE          = 8;
    public static final int ACT_NYUDO_GUMO         = 9;
    public static final int ACT_RAISHO             = 10;
    public static final int ACT_OHSHIKE            = 11;
    public static final int ACT_SUMMON_KIRIN       = 12;
    public static final int ACT_TENKI_YOHOU        = 13;
    public static final int ACT_KASAIRYU           = 14;
    public static final int ACT_HAI_FUBUKI         = 15;
    public static final int ACT_SEITEN_AWAKEN      = 16;
    public static final int ACT_TENSEI             = 17;
    public static final int ACT_STUNNED            = 18;
    public static final int ACT_CLEAR_SKY_FINALE   = 19;

    // -------------------------------------------------------------------------
    // TENSEI 5-BEAT SYNCHED STATE CONSTANTS (0..100 Ticks)
    // -------------------------------------------------------------------------
    public static final int TENSEI_RES_CHARGING       = 0;
    public static final int TENSEI_RES_CLEAVING       = 1;
    public static final int TENSEI_RES_PARRIED_BROKEN = 2;
    public static final int TENSEI_RES_NOTO_DETONATE  = 3;

    // -------------------------------------------------------------------------
    // SYNCHED ENTITY DATA
    // -------------------------------------------------------------------------
    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(WezaemonBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION =
            SynchedEntityData.defineId(WezaemonBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION_TICK =
            SynchedEntityData.defineId(WezaemonBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SHEATHED =
            SynchedEntityData.defineId(WezaemonBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_BLADE_BROKEN =
            SynchedEntityData.defineId(WezaemonBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_KIRIN_FUSED =
            SynchedEntityData.defineId(WezaemonBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SEITEN_ACTIVE =
            SynchedEntityData.defineId(WezaemonBossEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_FINALE_TICKS =
            SynchedEntityData.defineId(WezaemonBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_MOVE_SPEED_VIS =
            SynchedEntityData.defineId(WezaemonBossEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_TENSEI_TICK =
            SynchedEntityData.defineId(WezaemonBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TENSEI_RESULT =
            SynchedEntityData.defineId(WezaemonBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TENSEI_TARGET_ID =
            SynchedEntityData.defineId(WezaemonBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_TENSEI_STRUCK =
            SynchedEntityData.defineId(WezaemonBossEntity.class, EntityDataSerializers.BOOLEAN);

    private static final RawAnimation BASE_ANIM = RawAnimation.begin().thenLoop("animation.wezaemon.base");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("bossbar.abyssalrpg.wezaemon.phase1"),
            BossEvent.BossBarColor.BLUE,
            BossEvent.BossBarOverlay.NOTCHED_10
    );

    // Server State Machine Timers & Cooldowns
    private int actionTicks = 0;
    private int recoveryTicks = 0;
    private int stunTicks = 0;
    private boolean openedCombat = false;
    private boolean phase2Triggered = false;
    private boolean phase3Triggered = false;
    private boolean seitenTriggered = false;
    private boolean tenseiResolved = false;
    private boolean tenseiParried = false;
    private int parryRecoilTicks = 0;
    @Nullable
    private UUID parryVictorUuid = null;
    private boolean lootDroppedInFinale = false;

    private int cdTachikaze = 60;
    private int cdNyudoGumo = 90;
    private int cdRaisho = 130;
    private int cdOhshike = 110;
    private int cdTenkiYohou = 0;
    private int cdKasairyu = 40;
    private int cdBurstDash = 50;

    private int raishoStormTicks = 0;      // 90 ticks (4.5s) active lightning rain
    private int kasairyuFollowupTicks = 0; // 40 ticks (2.0s) until Hai-Fubuki triggers!
    private int kirinBreakDrTicks = 0;     // 120 ticks (6.0s) no 55% DR after killing Kirin
    private int kirinFusionTicks = 0;      // 240 ticks (12.0s) Kirin fusion overdrive!
    private int seitenRemainingTicks = 0;  // 300 ticks (15.0s) Seiten Taisei chain!
    private int seitenChainIdx = 0;
    private int behindBackTicks = 0;

    private Vec3 dashDir = Vec3.ZERO;
    private Vec3 tenseiDashStart = Vec3.ZERO;
    private Vec3 tenseiDashEnd = Vec3.ZERO;
    private boolean dashLeadsToTachikaze = false;
    private float tenseiAimYaw = 0.0F;
    private boolean ohshikeHitDone = false;
    @Nullable
    private UUID activeKirinUuid;
    private final Set<UUID> delayedNotoVictims = new HashSet<>();
    private final Set<UUID> tenseiParticipants = new HashSet<>();
    @Nullable
    private DamageSource finaleKillerSource;

    // -------------------------------------------------------------------------
    // ZERO-ALLOCATION CLIENT PROCEDURAL RIG STATE (60+ FPS SmoothAnimMath)
    // -------------------------------------------------------------------------
    public static final int RIG_BONE_COUNT = 34;
    public final float[] rigRotX = new float[RIG_BONE_COUNT];
    public final float[] rigRotY = new float[RIG_BONE_COUNT];
    public final float[] rigRotZ = new float[RIG_BONE_COUNT];
    public final float[] rigPosX = new float[RIG_BONE_COUNT];
    public final float[] rigPosY = new float[RIG_BONE_COUNT];
    public final float[] rigPosZ = new float[RIG_BONE_COUNT];
    public final float[] rigScaleY = new float[RIG_BONE_COUNT];
    public boolean rigInitialized = false;
    public float clientLastAnimTime = -1.0F;
    public float clientLastDtSec = 0.016F;
    public float clientTrackedYawDeg = 0.0F;
    public float clientTrackedPitchDeg = 0.0F;
    public float clientHeadWeight = 1.0F;
    public float clientPrevTorsoYaw = 0.0F;
    public float clientTorsoYawVel = 0.0F;
    public float clientEmissive = 0.85F;
    public double clientSwordTipX, clientSwordTipY, clientSwordTipZ;
    public boolean clientHasSwordTip = false;

    public WezaemonBossEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 500;
        this.bossEvent.setDarkenScreen(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 600.0D)
                .add(Attributes.ATTACK_DAMAGE, 12.0D)
                .add(Attributes.MOVEMENT_SPEED, BASE_MOVE_SPEED)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.ARMOR, 10.0D)
                .add(Attributes.FOLLOW_RANGE, 48.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, 1);
        builder.define(DATA_ACTION, ACT_IDLE);
        builder.define(DATA_ACTION_TICK, 0);
        builder.define(DATA_SHEATHED, true);
        builder.define(DATA_BLADE_BROKEN, false);
        builder.define(DATA_KIRIN_FUSED, false);
        builder.define(DATA_SEITEN_ACTIVE, false);
        builder.define(DATA_FINALE_TICKS, 0);
        builder.define(DATA_MOVE_SPEED_VIS, 0.0F);
        builder.define(DATA_TENSEI_TICK, 0);
        builder.define(DATA_TENSEI_RESULT, TENSEI_RES_CHARGING);
        builder.define(DATA_TENSEI_TARGET_ID, -1);
        builder.define(DATA_TENSEI_STRUCK, false);
    }

    public int getPhase() { return this.entityData.get(DATA_PHASE); }
    public int getAction() { return this.entityData.get(DATA_ACTION); }
    public int getActionTick() { return this.entityData.get(DATA_ACTION_TICK); }
    public boolean isSheathed() { return this.entityData.get(DATA_SHEATHED); }
    public boolean isBladeBroken() { return this.entityData.get(DATA_BLADE_BROKEN); }
    public boolean isKirinFused() { return this.entityData.get(DATA_KIRIN_FUSED); }
    public boolean isSeitenActive() { return this.entityData.get(DATA_SEITEN_ACTIVE); }
    public int getFinaleTicks() { return this.entityData.get(DATA_FINALE_TICKS); }
    public float getMoveSpeedVisual() { return this.entityData.get(DATA_MOVE_SPEED_VIS); }
    public int getTenseiTick() { return this.entityData.get(DATA_TENSEI_TICK); }
    public int getTenseiResult() { return this.entityData.get(DATA_TENSEI_RESULT); }
    public int getTenseiTargetId() { return this.entityData.get(DATA_TENSEI_TARGET_ID); }
    public boolean isTenseiTargetStruck() { return this.entityData.get(DATA_TENSEI_STRUCK); }
    public boolean isUndeadPhase() { return getPhase() >= 3; }
    public boolean isInClearSkyFinale() { return getAction() == ACT_CLEAR_SKY_FINALE || getFinaleTicks() > 0; }

    /** Dynamic Machine (P1-2) -> Undead (P3) switch so Splash Potion of Healing harms Wezaemon in Phase 3! */
    @Override
    public boolean isInvertedHealAndHarm() {
        return isUndeadPhase();
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        if (effect.is(MobEffects.POISON) || effect.is(MobEffects.WITHER) || effect.is(MobEffects.MOVEMENT_SLOWDOWN)) {
            return false;
        }
        return super.canBeAffected(effect);
    }

    /** Strips all visible potion swirl particles (ambient=false, visible=false, showIcon=false) so purple circles never cover Wezaemon! */
    @Override
    public boolean addEffect(MobEffectInstance effect, @Nullable Entity source) {
        if (!canBeAffected(effect)) return false;
        MobEffectInstance silent = new MobEffectInstance(
                effect.getEffect(), effect.getDuration(), effect.getAmplifier(),
                false, false, false);
        return super.addEffect(silent, source);
    }

    @Override
    public void forceAddEffect(MobEffectInstance effect, @Nullable Entity source) {
        if (!canBeAffected(effect)) return;
        MobEffectInstance silent = new MobEffectInstance(
                effect.getEffect(), effect.getDuration(), effect.getAmplifier(),
                false, false, false);
        super.forceAddEffect(silent, source);
    }

    @Override
    protected void updateInvisibilityStatus() {
        if (!this.getActiveEffects().isEmpty()) {
            boolean anyVisible = false;
            for (MobEffectInstance inst : this.getActiveEffects()) {
                if (inst.isVisible() || inst.isAmbient()) {
                    anyVisible = true;
                    break;
                }
            }
            if (anyVisible) {
                for (MobEffectInstance inst : new java.util.ArrayList<>(this.getActiveEffects())) {
                    if (inst.isVisible() || inst.isAmbient()) {
                        super.forceAddEffect(new MobEffectInstance(
                                inst.getEffect(), inst.getDuration(), inst.getAmplifier(),
                                false, false, false), null);
                    }
                }
                return;
            }
        }
        super.updateInvisibilityStatus();
    }

    @Override
    public boolean removeWhenFarAway(double dist) { return false; }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public void knockback(double strength, double x, double z) {
        // Super Armor: 100% knockback resistance unless actively stunned/interrupted!
        if (getAction() == ACT_STUNNED) {
            super.knockback(strength * 0.25, x, z);
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    // -------------------------------------------------------------------------
    // CALLBACKS FROM KIRIN WARHORSE
    // -------------------------------------------------------------------------
    public void onKirinDefeated() {
        this.activeKirinUuid = null;
        this.kirinBreakDrTicks = 120; // 6.0s without 55% DR!
        if (!isInClearSkyFinale() && getAction() != ACT_TENSEI) {
            enterStun(40); // 2.0s stun!
        }
        if (this.level() instanceof ServerLevel sl) {
            broadcastBossMsg(sl, "message.abyssalrpg.wezaemon.kirin_broken", ChatFormatting.AQUA);
        }
    }

    public void onKirinFused() {
        this.activeKirinUuid = null;
        this.kirinFusionTicks = 240; // 12.0s overdrive!
        this.entityData.set(DATA_KIRIN_FUSED, true);
        if (this.level() instanceof ServerLevel sl) {
            broadcastBossMsg(sl, "message.abyssalrpg.wezaemon.kirin_fused", ChatFormatting.LIGHT_PURPLE);
        }
    }

    // -------------------------------------------------------------------------
    // CALLBACKS FROM TENSEI WALL (5-BEAT PARRY `69..76` & DELAYED NOTO `95`)
    // -------------------------------------------------------------------------
    public boolean tryResolveTenseiParry(ServerPlayer player) {
        if (getAction() != ACT_TENSEI || this.tenseiParried) return false;
        int t = this.actionTicks;
        // Exact Perfect Parry Window: Ticks 69 -> 76!
        if (t < 69 || t > 76) return false;

        boolean shieldParry = false;
        if (player.isUsingItem() && player.getUseItem().getUseAnimation() == UseAnim.BLOCK) {
            int used = player.getUseItem().getUseDuration(player) - player.getUseItemRemainingTicks();
            if (used <= 12) shieldParry = true;
        }
        boolean swingParry = player.swinging && player.swingTime <= 5;
        if (!shieldParry && !swingParry) return false;

        executeTenseiParrySuccess(player);
        return true;
    }

    private void executeTenseiParrySuccess(ServerPlayer player) {
        if (this.tenseiParried) return;
        this.tenseiParried = true;
        this.tenseiResolved = true;
        this.parryRecoilTicks = 0;
        this.parryVictorUuid = player.getUUID();
        this.delayedNotoVictims.clear();

        this.entityData.set(DATA_TENSEI_RESULT, TENSEI_RES_PARRIED_BROKEN);
        this.entityData.set(DATA_TENSEI_STRUCK, false);
        this.entityData.set(DATA_BLADE_BROKEN, true);
        this.entityData.set(DATA_SEITEN_ACTIVE, false);
        player.invulnerableTime = Math.max(player.invulnerableTime, 25);

        ServerLevel sl = (ServerLevel) this.level();
        // Deflect & shatter any active Tensei wall immediately!
        for (WezaemonHazardEntity hz : sl.getEntitiesOfClass(WezaemonHazardEntity.class, this.getBoundingBox().inflate(28.0))) {
            if (hz.getHazardKind() == WezaemonHazardEntity.KIND_TENSEI_WALL) {
                hz.setDeflected(true);
            }
        }

        // Wezaemon staggers backward ~2 blocks!
        Vec3 away = this.position().subtract(player.position());
        Vec3 flatAway = away.horizontalDistanceSqr() > 1e-4
                ? new Vec3(away.x, 0.0, away.z).normalize()
                : horizontalForward(this.tenseiAimYaw).scale(-1.0);
        this.setDeltaMovement(flatAway.x * 0.72, 0.14, flatAway.z * 0.72);
        this.hurtMarked = true;

        // Branch A VFX: Giant white-gold-cyan Cross Flash + 12 metallic sparks + upper blade shatter spinning skyward!
        WezaemonNetwork.broadcast(sl, this.getX(), this.getY() + 1.8, this.getZ(), 64.0,
                new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_TENSEI_HUD, this.getId(),
                        player.getX(), player.getY() + 1.3, player.getZ(), 0, 0, 0, 1.0F, 4));
        WezaemonNetwork.broadcast(sl, this.getX(), this.getY() + 1.8, this.getZ(), 64.0,
                new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_BLADE_SHATTER, this.getId(),
                        this.getX(), this.getY() + 2.0, this.getZ(), this.getYRot(), 0, 0, 1.0F, 0));
        WezaemonNetwork.broadcast(sl, player.getX(), player.getY() + 1.0, player.getZ(), 64.0,
                new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_SHOCKWAVE, this.getId(),
                        player.getX(), player.getY() + 1.15, player.getZ(), 0.8F, 9.5F, 14.0F, 0.0F, 3));

        sl.playSound(null, player.getX(), player.getY() + 1.2, player.getZ(),
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 2.5F, 1.45F);
        sl.playSound(null, this.getX(), this.getY() + 1.8, this.getZ(),
                SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 2.2F, 1.55F);
        sl.playSound(null, this.getX(), this.getY() + 1.8, this.getZ(),
                SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2.4F, 1.25F);

        broadcastBossMsg(sl, "message.abyssalrpg.wezaemon.tensei_parried", ChatFormatting.GOLD);
    }

    public void markDelayedNotoVictim(ServerPlayer player) {
        if (this.tenseiParried) return;
        this.delayedNotoVictims.add(player.getUUID());
        this.entityData.set(DATA_TENSEI_TARGET_ID, player.getId());
        this.entityData.set(DATA_TENSEI_STRUCK, true);
        // Pin subtle red-white vertical cut mark until EXACT Noto scabbard click at Tick 95!
        float remTicks = Math.max(4.0F, 95.0F - this.actionTicks);
        WezaemonNetwork.sendToPlayer(player,
                new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_TENSEI_HUD, this.getId(),
                        player.getX(), player.getY() + 1.2, player.getZ(), remTicks, 0, 0, 1.0F, 5));
        if (this.level() instanceof ServerLevel sl) {
            sl.playSound(null, player.getX(), player.getY() + 1.2, player.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.8F, 1.75F);
        }
    }

    // -------------------------------------------------------------------------
    // DAMAGE HANDLING: MACHINE 55% DR, UNDEAD SMITE/HEALING, INTERRUPTS, 1 HP LOCK
    // -------------------------------------------------------------------------
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInClearSkyFinale()) return false;
        if (this.level().isClientSide) return super.hurt(source, amount);

        ServerLevel sl = (ServerLevel) this.level();
        boolean isSacredHeal = isHealingPotionDamage(source);
        int smiteLevel = getAttackerSmiteLevel(source);

        // 1. Check Perfect Counter-Attack Parry during Tensei Parry window (Ticks 69 -> 76)!
        if (getAction() == ACT_TENSEI && !this.tenseiParried
                && this.actionTicks >= 69 && this.actionTicks <= 76
                && source.getEntity() instanceof ServerPlayer sp) {
            executeTenseiParrySuccess(sp);
            return false;
        }
        // Keep Boss locked stably in Tensei setup cutscene (Ticks 0 -> 68, immune to stagger/interrupt)!
        if (getAction() == ACT_TENSEI && this.actionTicks <= 68 && !source.is(DamageTypes.GENERIC_KILL)) {
            return false;
        }

        // 2. Check Ohshike Lunging Rush Counter-Interrupt!
        if (getAction() == ACT_OHSHIKE && this.actionTicks >= 4 && this.actionTicks <= 15 && amount >= 6.0F) {
            sl.playSound(null, this.getX(), this.getY() + 1.5, this.getZ(),
                    SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1.5F, 1.15F);
            Vec3 away = source.getEntity() != null
                    ? this.position().subtract(source.getEntity().position()).normalize()
                    : this.getLookAngle().scale(-1.0);
            this.setDeltaMovement(away.x * 0.55, 0.12, away.z * 0.55);
            this.hurtMarked = true;
            enterAction(ACT_IDLE);
            this.recoveryTicks = 22;
        }

        // 3. Phase 3 Undead: Smite Bonus + Splash Potion of Healing Bonus + Tenki Yohou Interrupt!
        float finalAmt = amount;
        if (isUndeadPhase()) {
            if (smiteLevel > 0) {
                finalAmt += smiteLevel * 2.5F;
            }
            if (isSacredHeal) {
                finalAmt = Math.max(finalAmt, 24.0F);
                sl.playSound(null, this.getX(), this.getY() + 1.8, this.getZ(),
                        SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 1.8F, 1.4F);
            }
            // Interrupt Tenki Yohou charging (30 ticks) with Splash Healing Potion OR Smite >= 15 dmg!
            if (getAction() == ACT_TENKI_YOHOU && this.actionTicks < 30
                    && (isSacredHeal || (smiteLevel > 0 && finalAmt >= 15.0F))) {
                broadcastBossMsg(sl, "message.abyssalrpg.wezaemon.tenki_interrupted", ChatFormatting.AQUA);
                sl.playSound(null, this.getX(), this.getY() + 1.8, this.getZ(),
                        SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2.0F, 0.9F);
                enterStun(50); // 2.5s stun!
            }
        } else {
            // Phase 1-2 Machine Super Armor: 55% damage reduction unless Kirin was slain (6s window)!
            if (this.kirinBreakDrTicks <= 0 && !source.is(DamageTypes.GENERIC_KILL)) {
                finalAmt *= 0.45F;
            }
        }

        // 4. Final Threshold 1.0 HP Lock until Tensei is resolved!
        if (!this.tenseiResolved && !source.is(DamageTypes.GENERIC_KILL)) {
            float maxAllowed = Math.max(0.0F, this.getHealth() - 1.0F);
            if (finalAmt >= maxAllowed) {
                finalAmt = maxAllowed;
                // Ensure Seiten Taisei -> Tensei triggers immediately if player burst down to 1 HP!
                if (!this.seitenTriggered) {
                    triggerSeitenTaisei(sl);
                }
            }
        }

        // 5. Intercept Lethal Blow AFTER Tensei is resolved -> launch 90-tick CLEAR SKY FINALE!
        if (this.tenseiResolved && !source.is(DamageTypes.GENERIC_KILL)
                && (this.getHealth() - finalAmt) <= 0.5F) {
            beginClearSkyFinale(sl, source);
            return true;
        }

        boolean ok = finalAmt <= 0.001F || super.hurt(source, finalAmt);
        if (ok) {
            checkPhaseThresholds(sl);
        }
        return ok;
    }

    private boolean isHealingPotionDamage(DamageSource source) {
        if (source.getDirectEntity() instanceof ThrownPotion tp) {
            PotionContents pc = tp.getItem().get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
            if (pc != null) {
                for (MobEffectInstance eff : pc.getAllEffects()) {
                    if (eff.is(MobEffects.HEAL)) return true;
                }
            }
        }
        if (isUndeadPhase() && (source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC))
                && (source.getDirectEntity() instanceof ThrownPotion
                || source.getDirectEntity() instanceof net.minecraft.world.entity.AreaEffectCloud)) {
            return true;
        }
        return false;
    }

    private int getAttackerSmiteLevel(DamageSource source) {
        if (source.getEntity() instanceof LivingEntity attacker) {
            ItemStack stack = attacker.getMainHandItem();
            if (!stack.isEmpty()) {
                var reg = this.level().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
                var smite = reg.getHolder(Enchantments.SMITE).orElse(null);
                if (smite != null) {
                    return EnchantmentHelper.getItemEnchantmentLevel(smite, stack);
                }
            }
        }
        return 0;
    }

    private void checkPhaseThresholds(ServerLevel sl) {
        float ratio = this.getHealth() / this.getMaxHealth();
        if (!this.phase2Triggered && ratio <= 0.65F) {
            this.phase2Triggered = true;
            this.entityData.set(DATA_PHASE, 2);
            updateBossBarStyle();
            enterAction(ACT_SUMMON_KIRIN);
            broadcastBossMsg(sl, "message.abyssalrpg.wezaemon.phase2", ChatFormatting.LIGHT_PURPLE);
        }
        if (!this.phase3Triggered && ratio <= 0.35F) {
            this.phase3Triggered = true;
            this.phase2Triggered = true;
            this.entityData.set(DATA_PHASE, 3);
            this.entityData.set(DATA_KIRIN_FUSED, false);
            this.kirinFusionTicks = 0;
            updateBossBarStyle();
            // Dismiss lingering Kirin cleanly on Phase 3 awakening
            if (this.activeKirinUuid != null) {
                Entity k = sl.getEntity(this.activeKirinUuid);
                if (k != null) k.discard();
                this.activeKirinUuid = null;
            }
            sl.playSound(null, this.getX(), this.getY() + 1.8, this.getZ(),
                    SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 2.0F, 1.15F);
            WezaemonNetwork.broadcast(sl, this.getX(), this.getY() + 0.1, this.getZ(), 64.0,
                    new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_SHOCKWAVE, this.getId(),
                            this.getX(), this.getY() + 0.1, this.getZ(), 1.0F, 11.0F, 16.0F, 0.0F, 1));
            broadcastBossMsg(sl, "message.abyssalrpg.wezaemon.phase3", ChatFormatting.RED);
            // Open Phase 3 immediately with Tenki Yohou!
            enterAction(ACT_TENKI_YOHOU);
            this.cdTenkiYohou = 500;
        }
        if (!this.seitenTriggered && ratio <= 0.15F && !this.tenseiResolved) {
            triggerSeitenTaisei(sl);
        }
    }

    private void triggerSeitenTaisei(ServerLevel sl) {
        this.seitenTriggered = true;
        this.phase2Triggered = true;
        this.phase3Triggered = true;
        this.entityData.set(DATA_PHASE, 3);
        updateBossBarStyle();
        this.seitenRemainingTicks = 300; // 15.0s non-stop relentless combo chain -> Tensei!
        this.seitenChainIdx = 0;
        enterAction(ACT_SEITEN_AWAKEN);
        broadcastBossMsg(sl, "message.abyssalrpg.wezaemon.seiten_taisei", ChatFormatting.DARK_RED);
    }

    private void beginClearSkyFinale(ServerLevel sl, @Nullable DamageSource killer) {
        if (isInClearSkyFinale()) return;
        this.finaleKillerSource = killer;
        this.setHealth(0.5F);
        this.entityData.set(DATA_FINALE_TICKS, 1);
        this.entityData.set(DATA_BLADE_BROKEN, true);
        this.entityData.set(DATA_SEITEN_ACTIVE, false);
        this.entityData.set(DATA_KIRIN_FUSED, false);
        this.entityData.set(DATA_SHEATHED, true);
        enterAction(ACT_CLEAR_SKY_FINALE);
        this.setDeltaMovement(Vec3.ZERO);
        this.bossEvent.setProgress(0.0F);
        this.bossEvent.setColor(BossEvent.BossBarColor.WHITE);

        // Clear all lingering dark hazards + broadcast Clear Sky Cherry Blossom Finale!
        for (WezaemonHazardEntity hz : sl.getEntitiesOfClass(WezaemonHazardEntity.class, this.getBoundingBox().inflate(48.0))) {
            hz.discard();
        }
        WezaemonNetwork.broadcast(sl, this.getX(), this.getY() + 1.5, this.getZ(), 72.0,
                new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_TENSEI_HUD, this.getId(),
                        this.getX(), this.getY() + 1.5, this.getZ(), 90.0F, 0, 0, 1.0F, 6));
        sl.playSound(null, this.getX(), this.getY() + 1.5, this.getZ(),
                SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 2.2F, 1.15F);
        sl.playSound(null, this.getX(), this.getY() + 1.5, this.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 2.4F, 1.35F);
    }

    @Override
    public void die(DamageSource source) {
        if (!this.level().isClientSide && !this.lootDroppedInFinale && !source.is(DamageTypes.GENERIC_KILL)) {
            beginClearSkyFinale((ServerLevel) this.level(), source);
            return;
        }
        super.die(source);
    }

    @Override
    protected void tickDeath() {
        // Prevent vanilla red sideways flop during Clear Sky Finale!
        if (isInClearSkyFinale()) return;
        super.tickDeath();
    }

    // -------------------------------------------------------------------------
    // MAIN SERVER & CLIENT TICK
    // -------------------------------------------------------------------------
    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide) {
            tickClientAmbient();
            return;
        }

        ServerLevel sl = (ServerLevel) this.level();

        // Sync BossBar HP & Phase Title smoothly
        if (isInClearSkyFinale()) {
            tickClearSkyFinale(sl);
            return;
        }
        this.bossEvent.setProgress(Mth.clamp(this.getHealth() / this.getMaxHealth(), 0.0F, 1.0F));
        updateBossBarStyle();

        // Decrement cooldowns & active timers
        if (this.cdTachikaze > 0) this.cdTachikaze--;
        if (this.cdNyudoGumo > 0) this.cdNyudoGumo--;
        if (this.cdRaisho > 0) this.cdRaisho--;
        if (this.cdOhshike > 0) this.cdOhshike--;
        if (this.cdTenkiYohou > 0) this.cdTenkiYohou--;
        if (this.cdKasairyu > 0) this.cdKasairyu--;
        if (this.cdBurstDash > 0) this.cdBurstDash--;
        if (this.kirinBreakDrTicks > 0) this.kirinBreakDrTicks--;
        if (this.recoveryTicks > 0) this.recoveryTicks--;

        // Kirin Fusion 12s Overdrive speed buff
        if (this.kirinFusionTicks > 0) {
            this.kirinFusionTicks--;
            var spd = this.getAttribute(Attributes.MOVEMENT_SPEED);
            if (spd != null) spd.setBaseValue(BASE_MOVE_SPEED * 1.25D);
            if (this.kirinFusionTicks == 0) {
                this.entityData.set(DATA_KIRIN_FUSED, false);
                if (spd != null) spd.setBaseValue(BASE_MOVE_SPEED);
            }
        }

        // Active Raisho 4.5s lightning barrage (every 7 ticks under all players within 24b!)
        if (this.raishoStormTicks > 0) {
            this.raishoStormTicks--;
            if ((this.raishoStormTicks % 7) == 0) {
                for (ServerPlayer sp : sl.players()) {
                    if (!sp.isCreative() && !sp.isSpectator() && sp.distanceToSqr(this) <= 24.0 * 24.0) {
                        WezaemonHazardEntity bolt = new WezaemonHazardEntity(WezaemonRegistry.WEZAEMON_HAZARD, sl);
                        bolt.initRaishoBolt(this, sp.position(), 10);
                        sl.addFreshEntity(bolt);
                    }
                }
            }
        }

        // Active Kasairyu -> 2.0s delayed Hai-Fubuki trigger!
        if (this.kasairyuFollowupTicks > 0) {
            this.kasairyuFollowupTicks--;
            if (this.kasairyuFollowupTicks == 0 && getAction() != ACT_TENSEI && getAction() != ACT_STUNNED) {
                enterAction(ACT_HAI_FUBUKI);
            }
        }

        // Seiten Taisei countdown -> forces TENSEI at 0!
        if (isSeitenActive() && getAction() != ACT_TENSEI && getAction() != ACT_SEITEN_AWAKEN) {
            if (this.seitenRemainingTicks > 0) {
                this.seitenRemainingTicks--;
            } else {
                enterAction(ACT_TENSEI);
            }
        }

        // Acquire nearest survival player within 42 blocks
        LivingEntity target = resolveCombatTarget(sl);
        this.setTarget(target);

        // Track if player lingers behind Wezaemon's back (> 30 ticks -> Rear Spin / Palm Repel!)
        if (target != null && getAction() == ACT_IDLE) {
            double distSqr = this.distanceToSqr(target);
            if (distSqr <= 4.6 * 4.6) {
                Vec3 fwd = horizontalForward(this.yBodyRot);
                Vec3 toT = target.position().subtract(this.position());
                Vec3 flat = new Vec3(toT.x, 0, toT.z).normalize();
                if (fwd.dot(flat) < -0.35) {
                    this.behindBackTicks++;
                } else {
                    this.behindBackTicks = Math.max(0, this.behindBackTicks - 2);
                }
            } else {
                this.behindBackTicks = 0;
            }
        } else {
            this.behindBackTicks = 0;
        }

        // Execute current action state machine
        int act = getAction();
        this.actionTicks++;
        this.entityData.set(DATA_ACTION_TICK, this.actionTicks);

        switch (act) {
            case ACT_IDLE -> tickIdleAndDecide(sl, target);
            case ACT_BURST_DASH -> tickBurstDash(sl, target);
            case ACT_HEAD_SLASH -> tickHeadSlash(sl, target);
            case ACT_COMBO_1 -> tickCombo1(sl, target);
            case ACT_COMBO_2 -> tickCombo2(sl, target);
            case ACT_COMBO_3 -> tickCombo3(sl, target);
            case ACT_REAR_SPIN -> tickRearSpin(sl, target);
            case ACT_PALM_REPEL -> tickPalmRepel(sl, target);
            case ACT_TACHIKAZE -> tickTachikaze(sl, target);
            case ACT_NYUDO_GUMO -> tickNyudoGumo(sl, target);
            case ACT_RAISHO -> tickRaisho(sl, target);
            case ACT_OHSHIKE -> tickOhshike(sl, target);
            case ACT_SUMMON_KIRIN -> tickSummonKirin(sl, target);
            case ACT_TENKI_YOHOU -> tickTenkiYohou(sl, target);
            case ACT_KASAIRYU -> tickKasairyu(sl, target);
            case ACT_HAI_FUBUKI -> tickHaiFubuki(sl, target);
            case ACT_SEITEN_AWAKEN -> tickSeitenAwaken(sl, target);
            case ACT_TENSEI -> tickTensei(sl, target);
            case ACT_STUNNED -> tickStunned();
            default -> enterAction(ACT_IDLE);
        }

        this.entityData.set(DATA_MOVE_SPEED_VIS, (float) this.getDeltaMovement().horizontalDistance());
    }

    // -------------------------------------------------------------------------
    // IDLE, SPRING-LEG GLIDE & TACTICAL AI DECIDER
    // -------------------------------------------------------------------------
    private void tickIdleAndDecide(ServerLevel sl, @Nullable LivingEntity target) {
        if (target == null) {
            this.entityData.set(DATA_SHEATHED, true);
            this.openedCombat = false;
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.8, 1.0, 0.8));
            return;
        }

        faceTargetSmooth(target, 0.28F);
        double dist = this.distanceTo(target);

        // Smooth Spring-Leg Glide toward target (never clunky hopping!)
        if (dist > 3.1) {
            Vec3 to = target.position().subtract(this.position());
            Vec3 flat = new Vec3(to.x, 0.0, to.z);
            if (flat.lengthSqr() > 1e-4) {
                flat = flat.normalize();
                double spd = (isKirinFused() || isSeitenActive()) ? 0.44 : 0.34;
                Vec3 cur = this.getDeltaMovement();
                this.setDeltaMovement(Mth.lerp(0.32, cur.x, flat.x * spd), cur.y, Mth.lerp(0.32, cur.z, flat.z * spd));
            }
            if (this.horizontalCollision && this.onGround()) {
                this.jumpFromGround();
            }
        } else {
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.72, 1.0, 0.72));
        }

        if (this.recoveryTicks > 0) return;

        // 1. Seiten Taisei Relentless Fixed Skill Chain (only 12 ticks gap!)
        if (isSeitenActive()) {
            if (this.seitenRemainingTicks <= 0) {
                enterAction(ACT_TENSEI);
                return;
            }
            switch (this.seitenChainIdx % 4) {
                case 0 -> { this.dashLeadsToTachikaze = true; startBurstDash(target); }
                case 1 -> enterAction(ACT_NYUDO_GUMO);
                case 2 -> enterAction(ACT_RAISHO);
                case 3 -> enterAction(ACT_KASAIRYU);
            }
            this.seitenChainIdx++;
            return;
        }

        // 2. Opening Engagement Head-Height Slash!
        if (!this.openedCombat) {
            this.openedCombat = true;
            if (dist > 5.0) {
                this.dashLeadsToTachikaze = false;
                startBurstDash(target);
            } else {
                enterAction(ACT_HEAD_SLASH);
            }
            return;
        }

        // 3. Rear Counterattack if player hugged behind Wezaemon's back for 30+ ticks!
        if (this.behindBackTicks >= 30 && dist <= 4.6) {
            this.behindBackTicks = 0;
            enterAction(this.random.nextBoolean() ? ACT_REAR_SPIN : ACT_PALM_REPEL);
            return;
        }

        // 4. Weather & Sword Skills by Priority & Range
        if (isUndeadPhase() && this.cdTenkiYohou <= 0 && dist <= 16.0) {
            this.cdTenkiYohou = 500; // 25s
            enterAction(ACT_TENKI_YOHOU);
            return;
        }
        if (isUndeadPhase() && this.cdKasairyu <= 0 && dist <= 22.0) {
            this.cdKasairyu = 320; // 16s
            enterAction(ACT_KASAIRYU);
            return;
        }
        if (this.cdTachikaze <= 0 && dist >= 4.0 && dist <= 16.5) {
            this.cdTachikaze = 140; // 7s
            enterAction(ACT_TACHIKAZE);
            return;
        }
        if (this.cdNyudoGumo <= 0 && dist <= 8.5) {
            this.cdNyudoGumo = 180; // 9s
            enterAction(ACT_NYUDO_GUMO);
            return;
        }
        if (this.cdRaisho <= 0 && dist <= 24.0) {
            this.cdRaisho = 240; // 12s
            enterAction(ACT_RAISHO);
            return;
        }
        if (this.cdOhshike <= 0 && dist <= 6.2) {
            this.cdOhshike = 200; // 10s
            enterAction(ACT_OHSHIKE);
            return;
        }

        // 5. Burst Dash gap-closer -> chains into Crouch-Dodgeable Head-Height Slash!
        if (dist >= 6.8 && this.cdBurstDash <= 0) {
            this.cdBurstDash = 75;
            this.dashLeadsToTachikaze = false;
            startBurstDash(target);
            return;
        }

        // 6. Close-Range 3-Hit Tachi Swordsmanship Combo!
        if (dist <= 4.2) {
            enterAction(ACT_COMBO_1);
        }
    }

    // -------------------------------------------------------------------------
    // BASIC MOVEMENT & MELEE SKILLS (BURST DASH, HEAD SLASH, 3-HIT COMBO, REAR COUNTER)
    // -------------------------------------------------------------------------
    private void startBurstDash(LivingEntity target) {
        Vec3 to = target.position().subtract(this.position());
        Vec3 flat = new Vec3(to.x, 0, to.z);
        this.dashDir = flat.lengthSqr() > 1e-4 ? flat.normalize() : horizontalForward(this.getYRot());
        faceTargetImmediate(target);
        enterAction(ACT_BURST_DASH);
        if (this.level() instanceof ServerLevel sl) {
            sl.playSound(null, this.getX(), this.getY() + 1.0, this.getZ(),
                    SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.HOSTILE, 1.35F, 1.55F);
            WezaemonNetwork.broadcast(sl, this.getX(), this.getY() + 0.08, this.getZ(), 56.0,
                    new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_SHOCKWAVE, this.getId(),
                            this.getX(), this.getY() + 0.08, this.getZ(), 0.5F, 3.2F, 8.0F, 0.0F, 0));
        }
    }

    private void tickBurstDash(ServerLevel sl, @Nullable LivingEntity target) {
        if (target != null) {
            double dist = this.distanceTo(target);
            if (dist > 2.6) {
                Vec3 to = target.position().subtract(this.position());
                Vec3 flat = new Vec3(to.x, 0, to.z).normalize();
                this.dashDir = flat;
                faceTargetImmediate(target);
                this.setDeltaMovement(flat.x * 1.42, this.getDeltaMovement().y, flat.z * 1.42);
            } else {
                this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
            }
        }
        // Leave 3 translucent cyan-white afterimages during the burst dash!
        if (this.actionTicks == 1 || this.actionTicks == 3 || this.actionTicks == 5) {
            WezaemonNetwork.broadcast(sl, this.getX(), this.getY(), this.getZ(), 56.0,
                    new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_AFTERIMAGE, this.getId(),
                            this.getX(), this.getY(), this.getZ(), this.yBodyRot, ACT_BURST_DASH, 0.65F, 0.0F, 0));
        }
        if (this.actionTicks >= 7 || (target != null && this.distanceTo(target) <= 3.0 && this.actionTicks >= 3)) {
            this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
            if (this.dashLeadsToTachikaze) {
                this.dashLeadsToTachikaze = false;
                enterAction(ACT_TACHIKAZE);
            } else {
                enterAction(ACT_HEAD_SLASH);
            }
        }
    }

    /** Opening Head-Height Horizontal Slash (Y + 1.45 -> 1.90) — Authentic Shift/Crouch Dodge! */
    private void tickHeadSlash(ServerLevel sl, @Nullable LivingEntity target) {
        this.entityData.set(DATA_SHEATHED, false);
        this.setDeltaMovement(this.getDeltaMovement().multiply(0.7, 1.0, 0.7));
        if (target != null && this.actionTicks <= 5) faceTargetSmooth(target, 0.45F);

        if (this.actionTicks == 6) {
            Vec3 fwd = horizontalForward(this.getYRot());
            Vec3 center = this.position().add(fwd.scale(2.1)).add(0.0, 1.55, 0.0);
            WezaemonNetwork.broadcast(sl, center.x, center.y, center.z, 56.0,
                    new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_SLASH_ARC, this.getId(),
                            center.x, center.y, center.z, this.getYRot(), 0.0F, 3.0F, 3.3F, 0));
            sl.playSound(null, center.x, center.y, center.z,
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.6F, 1.55F);

            AABB box = new AABB(center.x - 2.9, this.getY(), center.z - 2.9, center.x + 2.9, this.getY() + 2.8, center.z + 2.9);
            for (LivingEntity victim : sl.getEntitiesOfClass(LivingEntity.class, box, this::isValidVictim)) {
                // Authentic Wezaemon Mechanic: Sneak/Crouch ducks cleanly under the head-height slash!
                if (victim instanceof Player p && (p.isCrouching() || p.getPose() == Pose.CROUCHING)) {
                    sl.playSound(null, p.getX(), p.getY() + 1.5, p.getZ(),
                            SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, 0.9F, 1.85F);
                    if (p instanceof ServerPlayer sp) {
                        sp.displayClientMessage(
                                Component.translatable("message.abyssalrpg.wezaemon.crouch_dodge").withStyle(ChatFormatting.AQUA),
                                true);
                    }
                    continue;
                }
                victim.hurt(this.damageSources().mobAttack(this), 13.0F);
                maybeFireKirinFusionBonus(sl, victim);
            }
        }
        if (this.actionTicks >= 12) {
            finishAction(isSeitenActive() ? 10 : 12);
        }
    }

    private void tickCombo1(ServerLevel sl, @Nullable LivingEntity target) {
        this.entityData.set(DATA_SHEATHED, false);
        if (target != null && this.actionTicks <= 3) faceTargetSmooth(target, 0.5F);
        if (this.actionTicks == 4) {
            performMeleeSweep(sl, 3.6, 12.0F, 0.35F, -36.0F, 0);
        }
        if (this.actionTicks >= 7) {
            if (target != null && this.distanceTo(target) <= 5.2) {
                enterAction(ACT_COMBO_2);
            } else {
                finishAction(10);
            }
        }
    }

    private void tickCombo2(ServerLevel sl, @Nullable LivingEntity target) {
        this.entityData.set(DATA_SHEATHED, false);
        if (target != null && this.actionTicks <= 4) faceTargetSmooth(target, 0.5F);
        if (this.actionTicks == 5) {
            performMeleeSweep(sl, 4.0, 13.0F, 0.45F, 8.0F, 0);
        }
        if (this.actionTicks >= 8) {
            if (target != null && this.distanceTo(target) <= 5.4) {
                enterAction(ACT_COMBO_3);
            } else {
                finishAction(12);
            }
        }
    }

    private void tickCombo3(ServerLevel sl, @Nullable LivingEntity target) {
        this.entityData.set(DATA_SHEATHED, false);
        if (target != null && this.actionTicks <= 6) faceTargetSmooth(target, 0.45F);
        if (this.actionTicks == 8) {
            // Two-handed overhead vertical cleave + stone dust burst!
            performMeleeSweep(sl, 4.3, 16.0F, 0.72F, 90.0F, isUndeadPhase() ? 1 : 0);
            Vec3 fwd = horizontalForward(this.getYRot());
            Vec3 slam = this.position().add(fwd.scale(2.4));
            sl.playSound(null, slam.x, slam.y, slam.z,
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.9F, 1.35F);
            WezaemonNetwork.broadcast(sl, slam.x, slam.y + 0.08, slam.z, 56.0,
                    new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_SHOCKWAVE, this.getId(),
                            slam.x, slam.y + 0.08, slam.z, 0.4F, 3.6F, 10.0F, 0.0F, 0));
        }
        if (this.actionTicks >= 23) { // 11 ticks strike + 12 ticks clear punish window!
            finishAction(isSeitenActive() ? 12 : 8);
        }
    }

    private void tickRearSpin(ServerLevel sl, @Nullable LivingEntity target) {
        this.entityData.set(DATA_SHEATHED, false);
        if (this.actionTicks == 5) {
            if (target != null) faceTargetImmediate(target);
            WezaemonNetwork.broadcast(sl, this.getX(), this.getY() + 1.35, this.getZ(), 56.0,
                    new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_SLASH_ARC, this.getId(),
                            this.getX(), this.getY() + 1.35, this.getZ(), this.getYRot(), 0.0F, 6.0F, 4.2F, 0));
            sl.playSound(null, this.getX(), this.getY() + 1.3, this.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.7F, 1.15F);
            AABB box = this.getBoundingBox().inflate(3.9, 1.0, 3.9);
            for (LivingEntity v : sl.getEntitiesOfClass(LivingEntity.class, box, this::isValidVictim)) {
                v.hurt(this.damageSources().mobAttack(this), 13.5F);
                Vec3 push = v.position().subtract(this.position());
                Vec3 flat = new Vec3(push.x, 0, push.z).normalize();
                v.push(flat.x * 0.95, 0.25, flat.z * 0.95);
                v.hurtMarked = true;
            }
        }
        if (this.actionTicks >= 13) finishAction(10);
    }

    private void tickPalmRepel(ServerLevel sl, @Nullable LivingEntity target) {
        if (target != null && this.actionTicks <= 4) faceTargetImmediate(target);
        if (this.actionTicks == 5) {
            WezaemonNetwork.broadcast(sl, this.getX(), this.getY() + 1.4, this.getZ(), 56.0,
                    new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_PALM_REPEL, this.getId(),
                            this.getX(), this.getY() + 1.4, this.getZ(), this.getYRot(), 0, 0, 1.0F, 0));
            sl.playSound(null, this.getX(), this.getY() + 1.4, this.getZ(),
                    SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.HOSTILE, 1.7F, 1.1F);
            AABB box = this.getBoundingBox().inflate(4.4, 1.2, 4.4);
            for (LivingEntity v : sl.getEntitiesOfClass(LivingEntity.class, box, this::isValidVictim)) {
                v.hurt(this.damageSources().mobAttack(this), 9.0F);
                Vec3 push = v.position().subtract(this.position());
                Vec3 flat = push.horizontalDistanceSqr() > 1e-4 ? new Vec3(push.x, 0, push.z).normalize() : horizontalForward(this.getYRot());
                v.push(flat.x * 1.45, 0.36, flat.z * 1.45); // Knocks back ~5 blocks!
                v.hurtMarked = true;
            }
        }
        if (this.actionTicks >= 12) finishAction(10);
    }

    // -------------------------------------------------------------------------
    // 7 SIGNATURE WEATHER & SWORD SKILLS
    // -------------------------------------------------------------------------

    /** 1. TACHIKAZE (断風) — 11t Iaido telegraph + hilt glint KENG -> 2t lightning draw + Shield Break! */
    private void tickTachikaze(ServerLevel sl, @Nullable LivingEntity target) {
        this.setDeltaMovement(this.getDeltaMovement().multiply(0.65, 1.0, 0.65));
        if (target != null && this.actionTicks <= 11) faceTargetSmooth(target, 0.55F);

        if (this.actionTicks == 1) {
            this.entityData.set(DATA_SHEATHED, true);
        }
        if (this.actionTicks == 6) {
            // 4-point white-cyan star glint at hilt + metallic "KENG" telegraph!
            Vec3 hiltPos = this.position().add(0.0, 1.45, 0.0);
            WezaemonNetwork.broadcast(sl, hiltPos.x, hiltPos.y, hiltPos.z, 64.0,
                    new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_IAIDO_GLINT, this.getId(),
                            hiltPos.x, hiltPos.y, hiltPos.z, 1.35F, 0, 0, 0, 0));
            sl.playSound(null, hiltPos.x, hiltPos.y, hiltPos.z,
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.HOSTILE, 1.8F, 1.95F);
            sl.playSound(null, hiltPos.x, hiltPos.y, hiltPos.z,
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.8F, 1.75F);
        }
        if (this.actionTicks == 12) {
            // Instant 2-tick Iaido lightning draw!
            this.entityData.set(DATA_SHEATHED, false);
            Vec3 aim = target != null
                    ? target.position().add(0, target.getBbHeight() * 0.55, 0).subtract(this.position().add(0, 1.45, 0))
                    : horizontalForward(this.getYRot());
            if (aim.lengthSqr() < 1e-4) aim = horizontalForward(this.getYRot());
            aim = aim.normalize();

            WezaemonHazardEntity crescent = new WezaemonHazardEntity(WezaemonRegistry.WEZAEMON_HAZARD, sl);
            crescent.initTachikaze(this, this.position().add(0, 1.45, 0).add(aim.scale(1.4)), aim);
            sl.addFreshEntity(crescent);

            WezaemonNetwork.broadcast(sl, this.getX(), this.getY() + 1.45, this.getZ(), 64.0,
                    new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_SLASH_ARC, this.getId(),
                            this.getX() + aim.x * 1.8, this.getY() + 1.45, this.getZ() + aim.z * 1.8,
                            this.getYRot(), 0.0F, 3.0F, 4.4F, 0));
            sl.playSound(null, this.getX(), this.getY() + 1.45, this.getZ(),
                    SoundEvents.TRIDENT_THROW.value(), SoundSource.HOSTILE, 2.0F, 1.65F);
            sl.playSound(null, this.getX(), this.getY() + 1.45, this.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.0F, 1.45F);
            maybeFireKirinFusionBonus(sl, target);
        }
        if (this.actionTicks == 17) {
            // Immediate clean Noto resheathe!
            this.entityData.set(DATA_SHEATHED, true);
        }
        if (this.actionTicks >= 21) {
            finishAction(isSeitenActive() ? 12 : 14);
        }
    }

    /** 2. NYUDO-GUMO (入道雲) — 18t mist chamber -> Giant Cloud Hand (6x4x8, Pierces Shield!) */
    private void tickNyudoGumo(ServerLevel sl, @Nullable LivingEntity target) {
        this.entityData.set(DATA_SHEATHED, true);
        this.setDeltaMovement(this.getDeltaMovement().multiply(0.6, 1.0, 0.6));
        if (target != null && this.actionTicks <= 15) faceTargetSmooth(target, 0.45F);

        if (this.actionTicks == 1) {
            sl.playSound(null, this.getX(), this.getY() + 1.5, this.getZ(),
                    SoundEvents.BREEZE_CHARGE, SoundSource.HOSTILE, 1.6F, 0.85F);
        }
        if (this.actionTicks == 18) {
            Vec3 fwd = horizontalForward(this.getYRot());
            WezaemonHazardEntity hand = new WezaemonHazardEntity(WezaemonRegistry.WEZAEMON_HAZARD, sl);
            hand.initNyudoFist(this, this.position().add(fwd.scale(1.8)).add(0.0, 1.4, 0.0), fwd);
            sl.addFreshEntity(hand);
            sl.playSound(null, this.getX(), this.getY() + 1.5, this.getZ(),
                    SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.HOSTILE, 2.2F, 0.72F);
            WezaemonNetwork.broadcast(sl, this.getX(), this.getY() + 0.1, this.getZ(), 64.0,
                    new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_SHOCKWAVE, this.getId(),
                            this.getX(), this.getY() + 0.1, this.getZ(), 0.8F, 5.2F, 12.0F, 0.0F, 0));
        }
        if (this.actionTicks >= 28) {
            finishAction(isSeitenActive() ? 12 : 18);
        }
    }

    /** 3. RAISHO (雷鐘) — 16t two-handed overhead lightning charge -> 4.5s cyan thunderclap storm! */
    private void tickRaisho(ServerLevel sl, @Nullable LivingEntity target) {
        this.entityData.set(DATA_SHEATHED, false);
        this.setDeltaMovement(this.getDeltaMovement().multiply(0.6, 1.0, 0.6));
        if (target != null && this.actionTicks <= 14) faceTargetSmooth(target, 0.4F);

        if (this.actionTicks == 1) {
            sl.playSound(null, this.getX(), this.getY() + 2.5, this.getZ(),
                    SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.7F, 1.55F);
        }
        if (this.actionTicks == 16) {
            this.raishoStormTicks = 90; // 4.5s continuous telegraphed cyan strikes!
            sl.playSound(null, this.getX(), this.getY() + 1.2, this.getZ(),
                    SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 2.4F, 1.15F);
            WezaemonNetwork.broadcast(sl, this.getX(), this.getY() + 0.1, this.getZ(), 64.0,
                    new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_SHOCKWAVE, this.getId(),
                            this.getX(), this.getY() + 0.1, this.getZ(), 1.0F, 9.0F, 14.0F, 0.0F, 1));
        }
        if (this.actionTicks >= 24) {
            finishAction(isSeitenActive() ? 12 : 14);
        }
    }

    /** 4. OHSHIKE (大時化) — 14t open-palm rush; grabs & slams for `10.0 + armor * 0.65`! */
    private void tickOhshike(ServerLevel sl, @Nullable LivingEntity target) {
        this.entityData.set(DATA_SHEATHED, true);
        if (this.actionTicks == 1) {
            this.ohshikeHitDone = false;
            sl.playSound(null, this.getX(), this.getY() + 1.4, this.getZ(),
                    SoundEvents.BREEZE_INHALE, SoundSource.HOSTILE, 1.5F, 1.1F);
        }
        if (target != null && this.actionTicks <= 14) {
            faceTargetSmooth(target, 0.55F);
        }
        if (this.actionTicks >= 10 && this.actionTicks <= 18 && !this.ohshikeHitDone) {
            Vec3 fwd = horizontalForward(this.getYRot());
            this.setDeltaMovement(fwd.x * 0.92, this.getDeltaMovement().y, fwd.z * 0.92);
            AABB grabBox = this.getBoundingBox().inflate(1.6, 0.5, 1.6);
            List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, grabBox, this::isValidVictim);
            if (!victims.isEmpty()) {
                this.ohshikeHitDone = true;
                LivingEntity victim = victims.get(0);
                // Armor-scaling Tidal Rush slam: 10.0 + armorPoints * 0.65 (punishes passive face-tanking!)
                float dmg = 10.0F + victim.getArmorValue() * 0.65F;
                victim.hurt(this.damageSources().mobAttack(this), dmg);
                victim.push(fwd.x * 1.1, 0.42, fwd.z * 1.1);
                victim.hurtMarked = true;
                sl.playSound(null, victim.getX(), victim.getY() + 0.5, victim.getZ(),
                        SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.5F, 0.95F);
                WezaemonNetwork.broadcast(sl, victim.getX(), victim.getY() + 0.1, victim.getZ(), 64.0,
                        new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_SHOCKWAVE, this.getId(),
                                victim.getX(), victim.getY() + 0.1, victim.getZ(), 0.7F, 6.2F, 14.0F, 0.0F, 0));
            }
        }
        if (this.actionTicks >= 24) {
            finishAction(isSeitenActive() ? 12 : 16);
        }
    }

    /** Phase 2: Summon Mechanical Warhorse Kirin via Vertical Tech Glitch-Rift (ZERO Magic Circles!) */
    private void tickSummonKirin(ServerLevel sl, @Nullable LivingEntity target) {
        this.entityData.set(DATA_SHEATHED, true);
        if (this.actionTicks == 1) {
            Vec3 back = horizontalForward(this.getYRot()).scale(-0.85);
            this.setDeltaMovement(back.x, 0.15, back.z);
            Vec3 riftPos = this.position().add(horizontalForward(this.getYRot()).scale(3.6));
            WezaemonHazardEntity rift = new WezaemonHazardEntity(WezaemonRegistry.WEZAEMON_HAZARD, sl);
            rift.initKirinMagicCircle(this, riftPos);
            sl.addFreshEntity(rift);
            sl.playSound(null, riftPos.x, riftPos.y + 1.5, riftPos.z,
                    SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2.0F, 1.35F);
        } else {
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.7, 1.0, 0.7));
        }
        if (this.actionTicks == 22) {
            Vec3 spawnPos = this.position().add(horizontalForward(this.getYRot()).scale(4.2));
            WezaemonKirinEntity kirin = new WezaemonKirinEntity(WezaemonRegistry.WEZAEMON_KIRIN, sl);
            kirin.setPos(spawnPos.x, this.getY() + 0.2, spawnPos.z);
            kirin.bindMaster(this);
            sl.addFreshEntity(kirin);
            this.activeKirinUuid = kirin.getUUID();
            sl.playSound(null, spawnPos.x, spawnPos.y + 1.5, spawnPos.z,
                    SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 2.2F, 1.25F);
            WezaemonNetwork.broadcast(sl, spawnPos.x, this.getY() + 0.1, spawnPos.z, 64.0,
                    new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_SHOCKWAVE, this.getId(),
                            spawnPos.x, this.getY() + 0.1, spawnPos.z, 0.8F, 7.5F, 14.0F, 0.0F, 1));
        }
        if (this.actionTicks >= 32) {
            finishAction(10);
        }
    }

    /** 5. TENKI YOHOU (天鬼夜咆) — 30t roar charge (interruptible by Healing Potion / Smite!) -> 14b 20 dmg blast! */
    private void tickTenkiYohou(ServerLevel sl, @Nullable LivingEntity target) {
        this.entityData.set(DATA_SHEATHED, false);
        this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
        if (this.actionTicks == 1) {
            sl.playSound(null, this.getX(), this.getY() + 2.0, this.getZ(),
                    SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 2.4F, 1.15F);
            broadcastBossMsg(sl, "message.abyssalrpg.wezaemon.tenki_charge", ChatFormatting.DARK_AQUA);
        }
        if (this.actionTicks == 30) {
            sl.playSound(null, this.getX(), this.getY() + 1.5, this.getZ(),
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.5F, 0.68F);
            WezaemonNetwork.broadcast(sl, this.getX(), this.getY() + 0.15, this.getZ(), 72.0,
                    new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_SHOCKWAVE, this.getId(),
                            this.getX(), this.getY() + 0.15, this.getZ(), 1.2F, 14.5F, 18.0F, 0.0F, 1));
            AABB box = this.getBoundingBox().inflate(14.0, 5.0, 14.0);
            for (LivingEntity v : sl.getEntitiesOfClass(LivingEntity.class, box, this::isValidVictim)) {
                if (v.distanceToSqr(this) > 14.0 * 14.0) continue;
                v.hurt(this.damageSources().indirectMagic(this, this), 20.0F); // Armor-piercing roar shockwave!
                Vec3 away = v.position().subtract(this.position());
                Vec3 flat = away.horizontalDistanceSqr() > 1e-4 ? new Vec3(away.x, 0, away.z).normalize() : new Vec3(1, 0, 0);
                v.push(flat.x * 1.2, 0.38, flat.z * 1.2);
                v.hurtMarked = true;
            }
        }
        if (this.actionTicks >= 40) {
            finishAction(isSeitenActive() ? 12 : 16);
        }
    }

    /** 6A. KASAIRYU (火砕龍) — 16t two-handed sword plunge -> 2 Lava Fire Dragons -> chains Hai-Fubuki after 2.0s! */
    private void tickKasairyu(ServerLevel sl, @Nullable LivingEntity target) {
        this.entityData.set(DATA_SHEATHED, false);
        this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
        if (target != null && this.actionTicks <= 12) faceTargetSmooth(target, 0.45F);

        if (this.actionTicks == 16) {
            Vec3 base = this.position();
            Vec3 right = new Vec3(-horizontalForward(this.getYRot()).z, 0, horizontalForward(this.getYRot()).x);
            for (float side : new float[]{-1.0F, 1.0F}) {
                WezaemonHazardEntity dragon = new WezaemonHazardEntity(WezaemonRegistry.WEZAEMON_HAZARD, sl);
                dragon.initKasairyu(this, target, base.add(right.scale(side * 2.2)).add(0, 0.4, 0), side);
                sl.addFreshEntity(dragon);
            }
            sl.playSound(null, base.x, base.y + 1.0, base.z,
                    SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2.2F, 1.05F);
            WezaemonNetwork.broadcast(sl, base.x, base.y + 0.1, base.z, 64.0,
                    new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_SHOCKWAVE, this.getId(),
                            base.x, base.y + 0.1, base.z, 0.8F, 6.8F, 14.0F, 0.0F, 2));
            this.kasairyuFollowupTicks = 40; // 2.0s later -> Hai-Fubuki!
        }
        if (this.actionTicks >= 24) {
            finishAction(isSeitenActive() ? 12 : 14);
        }
    }

    /** 6B. HAI-FUBUKI (灰吹雪) — Point Tachi skyward, red eye flash -> Giant Black Ash Storm Cloud at Y+12! */
    private void tickHaiFubuki(ServerLevel sl, @Nullable LivingEntity target) {
        this.entityData.set(DATA_SHEATHED, false);
        this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
        if (target != null && this.actionTicks <= 10) faceTargetSmooth(target, 0.5F);

        if (this.actionTicks == 12) {
            Vec3 center = target != null ? target.position() : this.position();
            WezaemonHazardEntity cloud = new WezaemonHazardEntity(WezaemonRegistry.WEZAEMON_HAZARD, sl);
            cloud.initAshCloud(this, center);
            sl.addFreshEntity(cloud);
            sl.playSound(null, center.x, center.y + 8.0, center.z,
                    SoundEvents.WITHER_AMBIENT, SoundSource.HOSTILE, 2.2F, 0.65F);
        }
        if (this.actionTicks >= 22) {
            finishAction(isSeitenActive() ? 12 : 16);
        }
    }

    /** 7A. SEITEN TAISEI AWAKEN (10 ticks black aura eruption -> cyan + crimson dual overdrive!) */
    private void tickSeitenAwaken(ServerLevel sl, @Nullable LivingEntity target) {
        this.entityData.set(DATA_SHEATHED, false);
        this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
        if (this.actionTicks == 1) {
            sl.playSound(null, this.getX(), this.getY() + 1.8, this.getZ(),
                    SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 2.2F, 1.35F);
            WezaemonNetwork.broadcast(sl, this.getX(), this.getY() + 0.15, this.getZ(), 72.0,
                    new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_SHOCKWAVE, this.getId(),
                            this.getX(), this.getY() + 0.15, this.getZ(), 0.8F, 10.5F, 16.0F, 0.0F, 2));
        }
        if (this.actionTicks >= 10) {
            this.entityData.set(DATA_SEITEN_ACTIVE, true);
            finishAction(4);
        }
    }

    // -------------------------------------------------------------------------
    // 7B. ULTIMATE TECHNIQUE: TENSEI (天晴 — EXACT 5-BEAT / 100 TICKS / 5.00 SECONDS!)
    // Synchronized via `DATA_TENSEI_TICK`, `DATA_TENSEI_RESULT`, `DATA_TENSEI_TARGET_ID`:
    // - Beat 1 (`0..18`): Spring-leg burst dash to 4.8b + hard friction brake (4 sparks + dust) + 65t Shadow Snare.
    // - Beat 2 (`18..44`): Slow commanding Tachi unsheathe (`18..30`) -> two-handed Jodan-no-Kamae (`30..44`, `+135 deg`).
    // - Beat 3 (`44..68`): Pull back `+150 deg` + micro-tremble + crimson arcs (`44..60`) -> Dead Calm (`60..68`, silence `64..67`).
    //   Camera & Hotbar 100% restored at Tick `68`!
    // - Beat 4 (`68..82`): 3t Impact Frame + hilt star glint KENG (`68..71`), Perfect Parry window (`69..76`),
    //   4-tick `easeInExpo` vertical cleave (`72..76`, `+150 -> -35 deg`) + Smear Frame (`72..74`) + `18b x 8b` Wall (`73`).
    //   -> Branch A (`PARRIED_BROKEN`): Recoil `+80 deg`, blade breaks & spins up, stagger back 2b, skip Beat 5 -> Finale/Stun!
    //   -> Branch B (`NOTO_DETONATE`): Hold low crouch (`76..82`), pin red-white vertical cut mark on struck victims!
    // - Beat 5 (`82..100`, Branch B only): Chiburi flick (`82..88`) -> Noto smooth slide (`88..95`) ->
    //   Tick `95` sharp "Tách!" scabbard click detonates `28.0` armor-piercing Cross `+` -> Idle hand lift (`95..100`)!
    // -------------------------------------------------------------------------
    private void tickTensei(ServerLevel sl, @Nullable LivingEntity target) {
        int t = this.actionTicks;
        this.entityData.set(DATA_TENSEI_TICK, Math.min(100, t));

        // BRANCH A (`PARRIED_BROKEN`): Recoil stagger (`+80 deg`) for 10 ticks, skip Beat 5 -> Clear Sky Finale (if 1 HP) or Stun!
        if (this.tenseiParried) {
            this.parryRecoilTicks++;
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.76, 1.0, 0.76));
            if (this.parryRecoilTicks >= 10) {
                if (this.getHealth() <= 1.5F) {
                    ServerPlayer victor = this.parryVictorUuid != null
                            ? sl.getServer().getPlayerList().getPlayer(this.parryVictorUuid) : null;
                    DamageSource ds = victor != null
                            ? this.damageSources().playerAttack(victor)
                            : this.damageSources().generic();
                    beginClearSkyFinale(sl, ds);
                } else {
                    enterStun(55);
                }
            }
            return;
        }

        this.setDeltaMovement(0, this.getDeltaMovement().y, 0);

        // BEAT 1 START (Tick 1): Sheathed spring-coil lunge + 68t stray-mob protection + 65t Shadow Snare!
        if (t == 1) {
            this.entityData.set(DATA_SHEATHED, true); // Starts SHEATHED for Beat 1 dash & Beat 2 slow unsheathe!
            this.entityData.set(DATA_TENSEI_RESULT, TENSEI_RES_CHARGING);
            this.entityData.set(DATA_TENSEI_TARGET_ID, target != null ? target.getId() : -1);
            this.entityData.set(DATA_TENSEI_STRUCK, false);
            this.tenseiParried = false;
            this.parryRecoilTicks = 0;
            this.parryVictorUuid = null;
            this.delayedNotoVictims.clear();
            this.tenseiParticipants.clear();

            this.tenseiDashStart = this.position();
            if (target != null) {
                Vec3 dir = this.position().subtract(target.position());
                Vec3 flat = dir.horizontalDistanceSqr() > 1e-4 ? new Vec3(dir.x, 0, dir.z).normalize() : new Vec3(0, 0, 1);
                this.tenseiDashEnd = new Vec3(target.getX() + flat.x * 4.8, target.getY(), target.getZ() + flat.z * 4.8);
                faceTargetImmediate(target);
                this.tenseiAimYaw = this.getYRot();
            } else {
                this.tenseiDashEnd = this.position();
                this.tenseiAimYaw = this.getYRot();
            }

            // Broadcast `StartBossCutscenePayload(boss.getId(), 100)` & protect viewers in 32b during Ticks 0..68!
            WezaemonNetwork.broadcastBossCutscene(sl, this.getX(), this.getY() + 1.5, this.getZ(), 32.0, this.getId(), 100);
            for (ServerPlayer sp : sl.players()) {
                if (!sp.isCreative() && !sp.isSpectator() && sp.distanceToSqr(this) <= 32.0 * 32.0) {
                    WezaemonCutsceneProtection.protectViewer(sp, 68);
                    if (sp.distanceToSqr(this) <= 16.0 * 16.0) {
                        this.tenseiParticipants.add(sp.getUUID());
                        WezaemonHazardEntity snare = new WezaemonHazardEntity(WezaemonRegistry.WEZAEMON_HAZARD, sl);
                        snare.initShadowSnare(this, sp.position(), 65); // Slowness IV + jump-lock for 65 ticks!
                        sl.addFreshEntity(snare);
                    }
                }
            }
        }

        // BEAT 1 (Ticks 2 -> 14): Explosive Spring-Leg Burst Dash gliding to 4.8b in front of target + hard skid brake at Tick 14!
        if (t >= 2 && t <= 14) {
            float p = (t - 1.0F) / 13.0F;
            float ease = 1.0F - (1.0F - p) * (1.0F - p) * (1.0F - p);
            double nx = Mth.lerp(ease, this.tenseiDashStart.x, this.tenseiDashEnd.x);
            double ny = Mth.lerp(ease, this.tenseiDashStart.y, this.tenseiDashEnd.y);
            double nz = Mth.lerp(ease, this.tenseiDashStart.z, this.tenseiDashEnd.z);
            this.setPos(nx, ny, nz);
            if (t == 3 || t == 7 || t == 11) {
                WezaemonNetwork.broadcast(sl, nx, ny, nz, 56.0,
                        new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_AFTERIMAGE, this.getId(),
                                nx, ny, nz, this.yBodyRot, ACT_BURST_DASH, 0.72F, 0.0F, 0));
            }
            if (t == 14) {
                // Hard spring-coil skid brake: white dust streaks + 4 friction spark needles sliding forward!
                WezaemonNetwork.broadcast(sl, nx, ny + 0.08, nz, 64.0,
                        new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_SHOCKWAVE, this.getId(),
                                nx, ny + 0.08, nz, this.tenseiAimYaw, 3.8F, 7.0F, 0.0F, 4));
                sl.playSound(null, nx, ny + 0.4, nz,
                        SoundEvents.GRINDSTONE_USE, SoundSource.HOSTILE, 1.65F, 1.35F);
            }
        }

        // BEAT 2 (Tick 19): Slowly unsheathe the long Tachi from the burgundy scabbard!
        if (t == 19) {
            this.entityData.set(DATA_SHEATHED, false);
            sl.playSound(null, this.getX(), this.getY() + 1.5, this.getZ(),
                    SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.HOSTILE, 1.85F, 1.45F);
            sl.playSound(null, this.getX(), this.getY() + 1.5, this.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.55F, 0.95F);
        }

        // Track target gently through Beat 2, then LOCK aim cleanly at Tick 44 so flanking > 40 deg is 100% fair!
        if (t > 1 && t <= 44 && target != null) {
            faceTargetSmooth(target, 0.30F);
            this.tenseiAimYaw = this.getYRot();
        } else {
            this.setYRot(this.tenseiAimYaw);
            this.yBodyRot = this.tenseiAimYaw;
            this.yHeadRot = this.tenseiAimYaw;
        }

        // BEAT 4 START (Tick 68): Overhead Tsuba 4-Point White Star Glint + Razor Metallic "KENG" Parry Signal!
        if (t == 68) {
            Vec3 hiltPos = this.position().add(0.0, 2.85, 0.0);
            WezaemonNetwork.broadcast(sl, hiltPos.x, hiltPos.y, hiltPos.z, 64.0,
                    new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_IAIDO_GLINT, this.getId(),
                            hiltPos.x, hiltPos.y, hiltPos.z, 1.75F, 0, 0, 0, 0));
            sl.playSound(null, hiltPos.x, hiltPos.y, hiltPos.z,
                    SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 1.85F, 1.85F);
            sl.playSound(null, hiltPos.x, hiltPos.y, hiltPos.z,
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.HOSTILE, 2.0F, 1.95F);
        }

        // ACTIVE PERFECT PARRY WINDOW (Ticks 69 -> 76): Shield newly raised OR weapon counter-swing!
        if (t >= 69 && t <= 76) {
            for (ServerPlayer sp : sl.players()) {
                if (!sp.isCreative() && !sp.isSpectator() && sp.distanceToSqr(this) <= 12.0 * 12.0) {
                    if (tryResolveTenseiParry(sp)) {
                        return;
                    }
                }
            }
        }

        // BEAT 4 — 4-TICK EXPLOSIVE VERTICAL CLEAVE (Ticks 72 -> 76, `easeInExpo`)!
        if (t == 72) {
            this.entityData.set(DATA_TENSEI_RESULT, TENSEI_RES_CLEAVING);
        }

        // TICK 73: SPAWN COLOSSAL `18b x 8b` VERTICAL TENSEI SWORD-QI WALL!
        if (t == 73) {
            WezaemonHazardEntity wall = new WezaemonHazardEntity(WezaemonRegistry.WEZAEMON_HAZARD, sl);
            wall.initTenseiWall(this, this.position().add(0.0, 0.1, 0.0), this.tenseiAimYaw);
            sl.addFreshEntity(wall);
            sl.playSound(null, this.getX(), this.getY() + 1.5, this.getZ(),
                    SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 3.0F, 1.25F);
            sl.playSound(null, this.getX(), this.getY() + 1.5, this.getZ(),
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.9F, 0.95F);
            sl.playSound(null, this.getX(), this.getY() + 1.5, this.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.8F, 0.65F);
        }

        // TICK 76: Lock Branch B (`NOTO_DETONATE`) — Boss holds low crouch with trembling blade tip (`76..82`)!
        if (t == 76) {
            this.entityData.set(DATA_TENSEI_RESULT, TENSEI_RES_NOTO_DETONATE);
        }

        // BEAT 5 (Tick 85 — Chiburi): Flick cyan-crimson light droplets cleanly off Tachi blade!
        if (t == 85) {
            Vec3 right = new Vec3(-horizontalForward(this.tenseiAimYaw).z, 0.0, horizontalForward(this.tenseiAimYaw).x);
            Vec3 tip = this.position().add(right.scale(1.1)).add(0.0, 1.55, 0.0);
            WezaemonNetwork.broadcast(sl, tip.x, tip.y, tip.z, 56.0,
                    new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_SHOCKWAVE, this.getId(),
                            tip.x, tip.y, tip.z, this.tenseiAimYaw, 2.4F, 8.0F, 0.0F, 5));
            sl.playSound(null, tip.x, tip.y, tip.z,
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.25F, 1.85F);
        }

        // BEAT 5 (Tick 95 — EXACT NOTO CLICK "Tách!"): Sheathe Tachi + Small Cross Glint + Detonate Delayed `28.0` Damage!
        if (t == 95) {
            this.entityData.set(DATA_SHEATHED, true);
            Vec3 scabbardPos = this.position().add(0.0, 1.38, 0.0);
            WezaemonNetwork.broadcast(sl, scabbardPos.x, scabbardPos.y, scabbardPos.z, 64.0,
                    new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_IAIDO_GLINT, this.getId(),
                            scabbardPos.x, scabbardPos.y, scabbardPos.z, 0.85F, 0, 0, 0, 0));
            sl.playSound(null, scabbardPos.x, scabbardPos.y, scabbardPos.z,
                    SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.HOSTILE, 2.3F, 1.95F);
            sl.playSound(null, scabbardPos.x, scabbardPos.y, scabbardPos.z,
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.9F, 1.65F);

            for (UUID uid : this.delayedNotoVictims) {
                ServerPlayer victim = sl.getServer().getPlayerList().getPlayer(uid);
                if (victim != null && victim.isAlive() && !victim.isCreative() && !victim.isSpectator()) {
                    victim.invulnerableTime = 0;
                    victim.hurt(this.damageSources().indirectMagic(this, this), 28.0F);
                    // 3D Crimson-White Cross (`+`) burst on victim + HUD Cross flash & recoil shake!
                    WezaemonNetwork.broadcast(sl, victim.getX(), victim.getY() + 1.1, victim.getZ(), 64.0,
                            new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_SHOCKWAVE, this.getId(),
                                    victim.getX(), victim.getY() + 1.1, victim.getZ(), 0.5F, 3.2F, 10.0F, 0.0F, 6));
                    WezaemonNetwork.sendToPlayer(victim,
                            new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_TENSEI_HUD, this.getId(),
                                    victim.getX(), victim.getY() + 1.2, victim.getZ(), 6.0F, 0, 0, 1.0F, 7));
                    sl.playSound(null, victim.getX(), victim.getY() + 1.0, victim.getZ(),
                            SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.4F, 1.15F);
                }
            }
            this.delayedNotoVictims.clear();
            this.entityData.set(DATA_TENSEI_TARGET_ID, -1);
            this.entityData.set(DATA_TENSEI_STRUCK, false);
        }

        // TICK 100: Resolve Tensei cleanly!
        if (t >= 100) {
            boolean anySurvivor = false;
            for (UUID uid : this.tenseiParticipants) {
                ServerPlayer sp = sl.getServer().getPlayerList().getPlayer(uid);
                if (sp != null && sp.isAlive() && !sp.isSpectator()) {
                    anySurvivor = true;
                    break;
                }
            }
            this.entityData.set(DATA_SEITEN_ACTIVE, false);
            if (anySurvivor || this.tenseiParticipants.isEmpty()) {
                this.tenseiResolved = true;
                broadcastBossMsg(sl, "message.abyssalrpg.wezaemon.tensei_survived", ChatFormatting.GOLD);
                finishAction(18);
            } else {
                this.setHealth(this.getMaxHealth() * 0.20F);
                this.seitenTriggered = false;
                this.tenseiResolved = false;
                broadcastBossMsg(sl, "message.abyssalrpg.wezaemon.tensei_reset", ChatFormatting.RED);
                finishAction(30);
            }
        }
    }

    // -------------------------------------------------------------------------
    // STUN & 90-TICK CLEAR SKY FINALE (CHERRY BLOSSOM RAIN + CATCHING PETAL!)
    // -------------------------------------------------------------------------
    private void tickStunned() {
        this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
        if (this.stunTicks > 0) {
            this.stunTicks--;
        } else {
            finishAction(8);
        }
    }

    private void tickClearSkyFinale(ServerLevel sl) {
        this.setDeltaMovement(Vec3.ZERO);
        int ft = getFinaleTicks();
        this.entityData.set(DATA_FINALE_TICKS, ft + 1);
        this.actionTicks = ft;
        this.entityData.set(DATA_ACTION_TICK, ft);

        if (ft == 62) {
            // Final noble praise quote in soft gold + wind chime!
            broadcastBossMsg(sl, "message.abyssalrpg.wezaemon.clear_sky_quote", ChatFormatting.YELLOW);
            sl.playSound(null, this.getX(), this.getY() + 1.8, this.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 2.5F, 1.55F);
            sl.playSound(null, this.getX(), this.getY() + 1.8, this.getZ(),
                    SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 2.0F, 1.45F);
        }

        if (ft >= 90) {
            if (!this.lootDroppedInFinale) {
                this.lootDroppedInFinale = true;
                // Luminous cherry blossom & white light ascension burst!
                sl.sendParticles(ParticleTypes.CHERRY_LEAVES,
                        this.getX(), this.getY() + 1.5, this.getZ(), 48, 1.2, 1.4, 1.2, 0.08);
                sl.sendParticles(ParticleTypes.END_ROD,
                        this.getX(), this.getY() + 1.5, this.getZ(), 28, 0.9, 1.2, 0.9, 0.09);
                DamageSource ds = this.finaleKillerSource != null
                        ? this.finaleKillerSource
                        : this.damageSources().generic();
                this.dropAllDeathLoot(sl, ds);
                ExperienceOrb.award(sl, this.position().add(0, 1.0, 0), 500);
            }
            this.bossEvent.removeAllPlayers();
            this.discard();
        }
    }

    // -------------------------------------------------------------------------
    // HELPERS
    // -------------------------------------------------------------------------
    private void performMeleeSweep(ServerLevel sl, double reach, float dmg, float kb, float slashRoll, int colorStyle) {
        Vec3 fwd = horizontalForward(this.getYRot());
        Vec3 center = this.position().add(fwd.scale(reach * 0.58)).add(0.0, 1.45, 0.0);
        WezaemonNetwork.broadcast(sl, center.x, center.y, center.z, 56.0,
                new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_SLASH_ARC, this.getId(),
                        center.x, center.y, center.z, this.getYRot(), 0.0F, slashRoll, (float) reach, colorStyle));
        sl.playSound(null, center.x, center.y, center.z,
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.6F, 1.25F);

        AABB box = new AABB(center.x - reach * 0.72, this.getY() - 0.5, center.z - reach * 0.72,
                center.x + reach * 0.72, this.getY() + 3.0, center.z + reach * 0.72);
        LivingEntity firstHit = null;
        for (LivingEntity victim : sl.getEntitiesOfClass(LivingEntity.class, box, this::isValidVictim)) {
            victim.hurt(this.damageSources().mobAttack(this), dmg);
            if (kb > 0.01F) {
                victim.push(fwd.x * kb, 0.16, fwd.z * kb);
                victim.hurtMarked = true;
            }
            if (firstHit == null) firstHit = victim;
        }
        maybeFireKirinFusionBonus(sl, firstHit != null ? firstHit : this.getTarget());
    }

    /** During 12s Kirin Fusion, every sword swing fires bonus thunder orbs & horizontal cyan laser wave! */
    private void maybeFireKirinFusionBonus(ServerLevel sl, @Nullable LivingEntity target) {
        if (!isKirinFused()) return;
        Vec3 origin = this.position().add(0.0, 1.55, 0.0);
        Vec3 fwd = target != null
                ? target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(origin).normalize()
                : horizontalForward(this.getYRot());
        for (float ang : new float[]{-18.0F, 18.0F}) {
            Vec3 rot = fwd.yRot(ang * Mth.DEG_TO_RAD);
            WezaemonHazardEntity orb = new WezaemonHazardEntity(WezaemonRegistry.WEZAEMON_HAZARD, sl);
            orb.initKirinMissile(this, target, origin.add(rot.scale(1.2)), rot);
            sl.addFreshEntity(orb);
        }
        WezaemonHazardEntity laser = new WezaemonHazardEntity(WezaemonRegistry.WEZAEMON_HAZARD, sl);
        laser.initKirinLaser(this, origin.add(fwd.scale(1.1)), this.getYRot(), 0.0F, 6, 16.0F);
        sl.addFreshEntity(laser);
    }

    private void enterAction(int act) {
        this.entityData.set(DATA_ACTION, act);
        this.actionTicks = 0;
        this.entityData.set(DATA_ACTION_TICK, 0);
        if (act != ACT_TENSEI) {
            this.entityData.set(DATA_TENSEI_TICK, 0);
            this.entityData.set(DATA_TENSEI_RESULT, TENSEI_RES_CHARGING);
            this.entityData.set(DATA_TENSEI_TARGET_ID, -1);
            this.entityData.set(DATA_TENSEI_STRUCK, false);
        }
    }

    private void enterStun(int ticks) {
        this.stunTicks = ticks;
        enterAction(ACT_STUNNED);
    }

    private void finishAction(int recTicks) {
        this.recoveryTicks = recTicks;
        enterAction(ACT_IDLE);
    }

    private boolean isValidVictim(LivingEntity e) {
        if (!e.isAlive() || e == this || e instanceof WezaemonKirinEntity) return false;
        if (e instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
        return true;
    }

    @Nullable
    private LivingEntity resolveCombatTarget(ServerLevel sl) {
        LivingEntity cur = this.getTarget();
        if (cur != null && cur.isAlive() && !(cur instanceof Player p && (p.isCreative() || p.isSpectator()))
                && cur.distanceToSqr(this) <= 44.0 * 44.0) {
            return cur;
        }
        Player nearest = null;
        double best = 42.0 * 42.0;
        for (ServerPlayer sp : sl.players()) {
            if (sp.isAlive() && !sp.isCreative() && !sp.isSpectator()) {
                double d2 = sp.distanceToSqr(this);
                if (d2 < best) {
                    best = d2;
                    nearest = sp;
                }
            }
        }
        return nearest;
    }

    private void faceTargetSmooth(LivingEntity target, float alpha) {
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        float yaw = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
        this.setYRot(Mth.rotLerp(alpha, this.getYRot(), yaw));
        this.yBodyRot = this.getYRot();
        this.yHeadRot = this.getYRot();
    }

    private void faceTargetImmediate(LivingEntity target) {
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        float yaw = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
    }

    private static Vec3 horizontalForward(float yawDeg) {
        float rad = yawDeg * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(rad), 0.0, Mth.cos(rad));
    }

    private void updateBossBarStyle() {
        int ph = getPhase();
        if (ph <= 1) {
            this.bossEvent.setColor(BossEvent.BossBarColor.BLUE);
            this.bossEvent.setName(Component.translatable("bossbar.abyssalrpg.wezaemon.phase1")
                    .withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
        } else if (ph == 2) {
            this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
            this.bossEvent.setName(Component.translatable("bossbar.abyssalrpg.wezaemon.phase2")
                    .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        } else {
            this.bossEvent.setColor(BossEvent.BossBarColor.RED);
            this.bossEvent.setName(Component.translatable("bossbar.abyssalrpg.wezaemon.phase3")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        }
    }

    private void broadcastBossMsg(ServerLevel sl, String langKey, ChatFormatting fmt) {
        Component msg = Component.translatable(langKey).withStyle(fmt, ChatFormatting.BOLD);
        for (ServerPlayer sp : sl.players()) {
            if (sp.distanceToSqr(this) <= 64.0 * 64.0) {
                sp.displayClientMessage(msg, true);
                sp.sendSystemMessage(msg);
            }
        }
    }

    /** Ultra-light ambient cherry blossoms + strict Distance LOD (`>48b` 50%, `>80b` OFF, `<= 10 particles/tick`!) */
    private void tickClientAmbient() {
        Player nearest = this.level().getNearestPlayer(this, 82.0);
        if (nearest == null) return;
        double d2 = nearest.distanceToSqr(this);
        if (d2 > 80.0 * 80.0) return;
        boolean midLod = d2 > 48.0 * 48.0;

        // Gentle drifting cherry blossom leaves around Wezaemon (1 petal every 5-10 ticks)
        if ((this.tickCount % (midLod ? 10 : 5)) == 0) {
            this.level().addParticle(ParticleTypes.CHERRY_LEAVES,
                    this.getX() + (this.random.nextDouble() - 0.5) * 4.2,
                    this.getY() + 2.2 + this.random.nextDouble() * 1.6,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 4.2,
                    (this.random.nextDouble() - 0.5) * 0.04, -0.025, (this.random.nextDouble() - 0.5) * 0.04);
        }
        int act = getAction();
        if (act == ACT_RAISHO && getActionTick() < 16 && !midLod && (this.tickCount & 1) == 0) {
            this.level().addParticle(ParticleTypes.ELECTRIC_SPARK,
                    this.getX() + (this.random.nextDouble() - 0.5) * 0.7,
                    this.getY() + 3.0 + this.random.nextDouble() * 1.4,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 0.7, 0, 0.05, 0);
        } else if (isInClearSkyFinale()) {
            // Peaceful cherry blossom shower capped cleanly (<= 6 petals/tick close, <= 3 mid-range!)
            int count = midLod ? 3 : 6;
            for (int i = 0; i < count; i++) {
                double rx = (this.random.nextDouble() - 0.5) * 30.0;
                double rz = (this.random.nextDouble() - 0.5) * 30.0;
                this.level().addParticle(ParticleTypes.CHERRY_LEAVES,
                        this.getX() + rx, this.getY() + 6.0 + this.random.nextDouble() * 8.0, this.getZ() + rz,
                        0.03, -0.04, 0.02);
            }
            if (!midLod && (this.tickCount & 1) == 0) {
                this.level().addParticle(ParticleTypes.END_ROD,
                        this.getX() + (this.random.nextDouble() - 0.5) * 2.0,
                        this.getY() + 0.9 + this.random.nextDouble() * 1.8,
                        this.getZ() + (this.random.nextDouble() - 0.5) * 2.0, 0, 0.04, 0);
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("WezPhase", getPhase());
        tag.putBoolean("WezP2", this.phase2Triggered);
        tag.putBoolean("WezP3", this.phase3Triggered);
        tag.putBoolean("WezSeiten", this.seitenTriggered);
        tag.putBoolean("WezTenseiResolved", this.tenseiResolved);
        tag.putBoolean("WezBroken", isBladeBroken());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("WezPhase")) this.entityData.set(DATA_PHASE, Math.max(1, tag.getInt("WezPhase")));
        this.phase2Triggered = tag.getBoolean("WezP2");
        this.phase3Triggered = tag.getBoolean("WezP3");
        this.seitenTriggered = tag.getBoolean("WezSeiten");
        this.tenseiResolved = tag.getBoolean("WezTenseiResolved");
        this.entityData.set(DATA_BLADE_BROKEN, tag.getBoolean("WezBroken"));
        updateBossBarStyle();
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "wezaemon_base", 0, state -> state.setAndContinue(BASE_ANIM)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
