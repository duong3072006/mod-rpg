package com.abyssalrpg.entity.boss.wezaemon;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;

/**
 * **Chiến Mã Cơ Giới Kirin (`abyssalrpg:wezaemon_kirin`)** — Phase 2 Summon of Wezaemon the Tombguard:
 * - `120.0 HP`, black-and-white armored robotic steed with glowing cyan horn.
 * - Circles the arena for `25s` (`500 ticks`), alternating between **Light-Energy Missiles** and
 *   **Telegraphed Cyan Laser Beams** (`14-tick` warning telegraph).
 * - Slain before 25s -> non-destructive electric burst, stuns Wezaemon for `2.0s` & strips his `55%` DR for `6.0s`!
 * - Survives full 25s -> transforms into energy & fuses with Wezaemon for `12.0s` Overdrive!
 */
public final class WezaemonKirinEntity extends Monster implements GeoEntity {
    public static final int FUSION_TIMER_TICKS = 500; // 25.0 seconds

    private static final EntityDataAccessor<Integer> DATA_AGE =
            SynchedEntityData.defineId(WezaemonKirinEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_CHARGING_LASER =
            SynchedEntityData.defineId(WezaemonKirinEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_GALLOP_SPEED =
            SynchedEntityData.defineId(WezaemonKirinEntity.class, EntityDataSerializers.FLOAT);

    private static final RawAnimation BASE_ANIM = RawAnimation.begin().thenLoop("animation.wezaemon_kirin.base");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    @Nullable
    private UUID masterUuid;
    private float orbitAngleRad = 0.0F;
    private int attackCooldown = 35;
    private int missileVolleyLeft = 0;
    private int missileVolleyGap = 0;
    private int laserChargeTicks = 0;
    private boolean notifiedMaster = false;

    // Client sub-tick animation accumulator (zero-allocation!)
    public float clientLastAnimTime = -1.0F;
    public float clientGallopPhase = 0.0F;

    public WezaemonKirinEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 40;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 120.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.42D)
                .add(Attributes.ATTACK_DAMAGE, 10.0D)
                .add(Attributes.ARMOR, 6.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.FOLLOW_RANGE, 48.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_AGE, 0);
        builder.define(DATA_CHARGING_LASER, false);
        builder.define(DATA_GALLOP_SPEED, 0.0F);
    }

    public void bindMaster(WezaemonBossEntity master) {
        this.masterUuid = master.getUUID();
        this.orbitAngleRad = this.random.nextFloat() * Mth.TWO_PI;
        this.setTarget(master.getTarget());
    }

    public int getKirinAge() {
        return this.entityData.get(DATA_AGE);
    }

    public boolean isChargingLaser() {
        return this.entityData.get(DATA_CHARGING_LASER);
    }

    public float getSyncedGallopSpeed() {
        return this.entityData.get(DATA_GALLOP_SPEED);
    }

    @Nullable
    private WezaemonBossEntity resolveMaster() {
        if (this.masterUuid == null || !(this.level() instanceof ServerLevel sl)) return null;
        Entity e = sl.getEntity(this.masterUuid);
        return e instanceof WezaemonBossEntity boss && boss.isAlive() ? boss : null;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        if (effect.is(MobEffects.POISON) || effect.is(MobEffects.WITHER) || effect.is(MobEffects.MOVEMENT_SLOWDOWN)) {
            return false;
        }
        return super.canBeAffected(effect);
    }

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
    public boolean removeWhenFarAway(double distToClosestPlayer) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide) {
            if ((this.tickCount & 3) == 0) {
                double d = 0.35;
                this.level().addParticle(ParticleTypes.ELECTRIC_SPARK,
                        this.getX() + (this.random.nextDouble() - 0.5) * 1.1,
                        this.getY() + 0.9 + (this.random.nextDouble() - 0.5) * 0.6,
                        this.getZ() + (this.random.nextDouble() - 0.5) * 1.1,
                        0.0, 0.03 * d, 0.0);
            }
            return;
        }

        ServerLevel sl = (ServerLevel) this.level();
        int age = getKirinAge() + 1;
        this.entityData.set(DATA_AGE, age);

        WezaemonBossEntity master = resolveMaster();
        if (master == null || master.isInClearSkyFinale() || master.getPhase() >= 3) {
            this.discard();
            return;
        }

        // Keep targeting master's active player target
        LivingEntity target = master.getTarget();
        if (target == null || !target.isAlive()) {
            target = sl.getNearestPlayer(this, 36.0);
        }
        this.setTarget(target);

        // 25s Fusion Climax!
        if (age >= FUSION_TIMER_TICKS) {
            if (!this.notifiedMaster) {
                this.notifiedMaster = true;
                WezaemonNetwork.broadcast(sl, this.getX(), this.getY() + 1.4, this.getZ(), 64.0,
                        new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_KIRIN_EVENT, this.getId(),
                                this.getX(), this.getY() + 1.4, this.getZ(),
                                (float) master.getX(), (float) (master.getY() + 1.6), (float) master.getZ(), 1.0F, 1));
                sl.playSound(null, master.getX(), master.getY() + 1.5, master.getZ(),
                        SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 2.2F, 1.35F);
                sl.playSound(null, master.getX(), master.getY() + 1.5, master.getZ(),
                        SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 2.0F, 1.45F);
                master.onKirinFused();
            }
            this.discard();
            return;
        }

        // Smooth dynamic arena orbit around target (11.5b radius)
        Vec3 center = target != null ? target.position() : master.position();
        if (this.laserChargeTicks > 0) {
            this.laserChargeTicks--;
            this.entityData.set(DATA_CHARGING_LASER, true);
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.75, 1.0, 0.75));
            if (target != null) {
                facePoint(target.getX(), target.getY() + 1.0, target.getZ());
            }
            if (this.laserChargeTicks == 0) {
                this.entityData.set(DATA_CHARGING_LASER, false);
            }
        } else {
            this.entityData.set(DATA_CHARGING_LASER, false);
            this.orbitAngleRad += 0.048F;
            double orbitRadius = 11.0;
            double gx = center.x + Math.cos(this.orbitAngleRad) * orbitRadius;
            double gz = center.z + Math.sin(this.orbitAngleRad) * orbitRadius;
            double dx = gx - this.getX();
            double dz = gz - this.getZ();
            double dist = Math.hypot(dx, dz);
            if (dist > 0.35) {
                double spd = Math.min(0.56, 0.24 + dist * 0.045);
                Vec3 cur = this.getDeltaMovement();
                this.setDeltaMovement(
                        Mth.lerp(0.28, cur.x, (dx / dist) * spd),
                        cur.y,
                        Mth.lerp(0.28, cur.z, (dz / dist) * spd));
                float moveYaw = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
                this.setYRot(Mth.rotLerp(0.22F, this.getYRot(), moveYaw));
                this.yBodyRot = this.getYRot();
                this.yHeadRot = this.getYRot();
            }
            if (this.horizontalCollision && this.onGround()) {
                this.jumpFromGround();
            }
        }

        float hSpd = (float) this.getDeltaMovement().horizontalDistance();
        this.entityData.set(DATA_GALLOP_SPEED, hSpd);

        // Missile volley follow-up ticks
        if (this.missileVolleyLeft > 0) {
            if (this.missileVolleyGap > 0) {
                this.missileVolleyGap--;
            } else if (target != null && target.isAlive()) {
                fireLightMissile(sl, target, master);
                this.missileVolleyLeft--;
                this.missileVolleyGap = 5;
            }
        }

        // Attack cadence: alternate Light-Energy Missile Volley and Telegraphed Cyan Laser Beam!
        if (this.attackCooldown > 0) {
            this.attackCooldown--;
        } else if (target != null && target.isAlive()) {
            if (this.random.nextBoolean()) {
                // Start 3-missile volley
                this.missileVolleyLeft = 3;
                this.missileVolleyGap = 0;
                this.attackCooldown = 46;
            } else {
                // Start 14-tick telegraphed Cyan Laser Beam!
                this.laserChargeTicks = 18;
                this.attackCooldown = 54;
                facePoint(target.getX(), target.getY() + 1.0, target.getZ());
                spawnTelegraphedLaser(sl, target, master);
            }
        }
    }

    private void facePoint(double tx, double ty, double tz) {
        double dx = tx - this.getX();
        double dy = ty - (this.getY() + 2.0);
        double dz = tz - this.getZ();
        float yaw = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
        float pitch = (float) (-Mth.atan2(dy, Math.hypot(dx, dz)) * Mth.RAD_TO_DEG);
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
        this.setXRot(Mth.clamp(pitch, -45.0F, 45.0F));
    }

    private void fireLightMissile(ServerLevel sl, LivingEntity target, WezaemonBossEntity master) {
        Vec3 horn = this.position().add(0.0, 2.35, 0.0);
        Vec3 dir = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0).subtract(horn);
        if (dir.lengthSqr() < 1e-4) dir = new Vec3(0.0, 0.0, 1.0);
        dir = dir.normalize().add((this.random.nextDouble() - 0.5) * 0.25, 0.22, (this.random.nextDouble() - 0.5) * 0.25).normalize();

        WezaemonHazardEntity missile = new WezaemonHazardEntity(WezaemonRegistry.WEZAEMON_HAZARD, sl);
        missile.initKirinMissile(master, target, horn, dir);
        sl.addFreshEntity(missile);
        sl.playSound(null, horn.x, horn.y, horn.z,
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.2F, 1.65F);
    }

    private void spawnTelegraphedLaser(ServerLevel sl, LivingEntity target, WezaemonBossEntity master) {
        Vec3 horn = this.position().add(0.0, 2.45, 0.0);
        Vec3 aim = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0).subtract(horn);
        float yaw = (float) (Mth.atan2(-aim.x, aim.z) * Mth.RAD_TO_DEG);
        float pitch = (float) (-Mth.atan2(aim.y, Math.hypot(aim.x, aim.z)) * Mth.RAD_TO_DEG);

        WezaemonHazardEntity laser = new WezaemonHazardEntity(WezaemonRegistry.WEZAEMON_HAZARD, sl);
        laser.initKirinLaser(master, horn, yaw, pitch, 14, 24.0F);
        sl.addFreshEntity(laser);
        sl.playSound(null, horn.x, horn.y, horn.z,
                SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.5F, 1.85F);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!this.level().isClientSide && !this.notifiedMaster) {
            this.notifiedMaster = true;
            ServerLevel sl = (ServerLevel) this.level();
            WezaemonNetwork.broadcast(sl, this.getX(), this.getY() + 1.2, this.getZ(), 64.0,
                    new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_KIRIN_EVENT, this.getId(),
                            this.getX(), this.getY() + 1.2, this.getZ(), 0, 0, 0, 1.0F, 0));
            sl.playSound(null, this.getX(), this.getY() + 1.2, this.getZ(),
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.6F, 1.35F);
            WezaemonBossEntity master = resolveMaster();
            if (master != null) {
                master.onKirinDefeated();
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("KirinAge", getKirinAge());
        if (this.masterUuid != null) tag.putUUID("MasterUuid", this.masterUuid);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(DATA_AGE, tag.getInt("KirinAge"));
        if (tag.hasUUID("MasterUuid")) this.masterUuid = tag.getUUID("MasterUuid");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "kirin_base", 0, state -> state.setAndContinue(BASE_ANIM)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
