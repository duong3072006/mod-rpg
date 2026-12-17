package com.abyssalrpg.entity.vfx;

import com.abyssalrpg.combat.SeaWeaponsCombatHandler;
import com.abyssalrpg.combat.SeaWeaponsMoveType;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.network.SeaWeaponsSyncPayload;
import com.abyssalrpg.registry.ModDamageTypes;
import com.abyssalrpg.registry.ModEntities;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Thực thể **Bản Sao Đinh Ba Phép (`abyssalrpg:phantom_trident`)** triệu hồi từ vòng phép Fairy Tail:
 * - Dùng chính model & texture gốc `sea_trident.geo.json` + lớp tint xanh băng `#4CE8FF` (alpha `0.82`).
 * - Tuyệt đối không spawn particle vanilla; chỉ kéo theo 1 dải vệt bay mờ (`alpha 0.45–0.60`, fade `3–4 ticks`).
 * - Hỗ trợ treo ngắm trước khi phóng (`hoverTicks`), khóa mục tiêu Auto-Aim `15b` / `18b`, uốn cong hội tụ,
 *   nổ AOE `2.5b`, làm chậm, rách giáp `3s`, và xuyên thấu đa mục tiêu (`piercing = true`, xuyên `50%` giáp).
 */
public final class PhantomTridentEntity extends Projectile implements GeoEntity {
    @FunctionalInterface
    public interface ClientTrailHook {
        void onPhantomFlightTick(int entityId, Vec3 pos, Vec3 dir, float scale);
    }

    /** Hook client thuần do `AbyssalRpgClient` đăng ký để ghi nhận 1 dải vệt bay mờ duy nhất. */
    @Nullable
    public static ClientTrailHook clientTrailHook = null;

    private static final EntityDataAccessor<Float> DATA_DIR_X =
            SynchedEntityData.defineId(PhantomTridentEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_Y =
            SynchedEntityData.defineId(PhantomTridentEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_Z =
            SynchedEntityData.defineId(PhantomTridentEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_SCALE =
            SynchedEntityData.defineId(PhantomTridentEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_LAUNCHED =
            SynchedEntityData.defineId(PhantomTridentEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_SPEED =
            SynchedEntityData.defineId(PhantomTridentEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_CHARGE_TICKS =
            SynchedEntityData.defineId(PhantomTridentEntity.class, EntityDataSerializers.INT);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    // Server-side flight & combat state
    private WeakReference<ServerPlayer> ownerRef = new WeakReference<>(null);
    private int targetEntityId = -1;
    @Nullable
    private Vec3 lockedFallbackPoint = null;
    private Vec3 chargeAnchorPos = Vec3.ZERO;
    private Vec3 hoverOffsetRightUpFwd = Vec3.ZERO;
    private boolean followOwnerWhileHovering = false;
    private boolean useWorldAnchorOffset = false;
    private boolean trackLookAim = false;
    private float lockedCasterYawDeg = 0.0F;

    // Client-side smooth interpolation & launch tracking
    private int clientFlightTicks = 0;
    private boolean prevClientLaunched = false;
    @Nullable
    private Vec3 prevClientDir = null;
    @Nullable
    private Vec3 currClientDir = null;

    private int chargeTotalTicks = 0;
    private int hoverTicksRemaining = 0;
    private float flightSpeed = 2.05F;
    private float maxDistance = 16.0F;
    private float traveledDistance = 0.0F;
    private float damage = 20.0F;
    private float damageMultiplier = 1.0F;
    @Nullable
    private Set<UUID> sharedCastDamagedTargets = null;
    private boolean homingEnabled = true;
    private boolean piercing = false;
    private boolean halfArmorBypass = false;
    private boolean applyArmorShred = false;
    private int slownessTicks = 0;
    private int slownessAmp = 0;
    private float aoeRadius = 0.0F;
    private float knockback = 0.0F;
    private boolean triggerHitStop = false;
    private boolean finisherSound = false;
    private boolean groundShockwave = false;
    private boolean groundShockwaveSpawned = false;
    private byte sourceMoveId = 0;
    private float curveRight = 0.0F;
    private float curveUp = 0.0F;
    private int flightTicks = 0;
    private final Set<UUID> hitEntities = new HashSet<>();

    public PhantomTridentEntity(EntityType<? extends Projectile> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public static Builder builder(ServerLevel level, ServerPlayer owner, Vec3 spawnPos, Vec3 initialDir) {
        return new Builder(level, owner, spawnPos, initialDir);
    }

    public static final class Builder {
        private final ServerLevel level;
        private final ServerPlayer owner;
        private final Vec3 spawnPos;
        private final Vec3 initialDir;
        private int targetEntityId = -1;
        @Nullable
        private Vec3 fallbackPoint = null;
        private Vec3 hoverOffsetRightUpFwd = Vec3.ZERO;
        private boolean followOwnerWhileHovering = false;
        private boolean useWorldAnchorOffset = false;
        private boolean trackLookAim = false;
        private float lockedCasterYawDeg;
        private int hoverTicks = 0;
        private float scale = 1.0F;
        private float speed = 2.05F;
        private float maxDistance = 16.0F;
        private float damage = 24.0F;
        private float damageMultiplier = 1.0F;
        @Nullable
        private Set<UUID> sharedCastDamagedTargets = null;
        private boolean homing = true;
        private boolean piercing = false;
        private boolean halfArmorBypass = false;
        private boolean applyArmorShred = false;
        private int slownessTicks = 0;
        private int slownessAmp = 0;
        private float aoeRadius = 0.0F;
        private float knockback = 0.0F;
        private boolean hitStop = false;
        private boolean finisherSound = false;
        private boolean groundShockwave = false;
        private byte moveId = 0;
        private float curveRight = 0.0F;
        private float curveUp = 0.0F;

        Builder(ServerLevel level, ServerPlayer owner, Vec3 spawnPos, Vec3 initialDir) {
            this.level = level;
            this.owner = owner;
            this.spawnPos = spawnPos;
            this.initialDir = initialDir.lengthSqr() > 1.0E-4 ? initialDir.normalize() : new Vec3(0.0, 0.0, 1.0);
            this.lockedCasterYawDeg = owner.getYRot();
        }

        public Builder target(@Nullable LivingEntity target) {
            this.targetEntityId = (target != null && target.isAlive()) ? target.getId() : -1;
            return this;
        }

        public Builder fallbackPoint(@Nullable Vec3 pt) { this.fallbackPoint = pt; return this; }
        public Builder charge(int ticks) {
            this.hoverTicks = Math.max(0, ticks);
            this.followOwnerWhileHovering = false;
            this.useWorldAnchorOffset = false;
            this.trackLookAim = false;
            this.hoverOffsetRightUpFwd = Vec3.ZERO;
            return this;
        }
        /** Nhô dần ra khỏi vòng phép (0.5–1.0b quanh chủ nhân) rồi phóng thẳng theo hướng nhìn tâm ngắm. */
        public Builder emerge(int chargeTicks, boolean followOwner, Vec3 relOffsetFromOwnerPos, boolean trackLookAim) {
            this.hoverTicks = Math.max(0, chargeTicks);
            this.followOwnerWhileHovering = followOwner;
            this.useWorldAnchorOffset = followOwner;
            this.hoverOffsetRightUpFwd = relOffsetFromOwnerPos;
            this.trackLookAim = trackLookAim;
            return this;
        }
        public Builder hover(int ticks, boolean followOwner, Vec3 offsetRightUpFwd, float casterYawDeg) {
            this.hoverTicks = Math.max(0, ticks);
            this.followOwnerWhileHovering = followOwner;
            this.useWorldAnchorOffset = false;
            this.trackLookAim = false;
            this.hoverOffsetRightUpFwd = offsetRightUpFwd;
            this.lockedCasterYawDeg = casterYawDeg;
            return this;
        }
        public Builder scale(float s) { this.scale = s; return this; }
        public Builder speed(float s) { this.speed = s; return this; }
        public Builder maxDistance(float d) { this.maxDistance = d; return this; }
        public Builder damage(float dmg) { this.damage = dmg; return this; }
        public Builder damageMultiplier(float mult) { this.damageMultiplier = mult; return this; }
        public Builder castHitSet(@Nullable Set<UUID> hitSet) { this.sharedCastDamagedTargets = hitSet; return this; }
        public Builder homing(boolean h) { this.homing = h; return this; }
        public Builder piercing(boolean p) { this.piercing = p; return this; }
        public Builder halfArmorBypass(boolean b) { this.halfArmorBypass = b; return this; }
        public Builder armorShred(boolean b) { this.applyArmorShred = b; return this; }
        public Builder slowness(int ticks, int amp) { this.slownessTicks = ticks; this.slownessAmp = amp; return this; }
        public Builder aoe(float radius) { this.aoeRadius = radius; return this; }
        public Builder knockback(float kb) { this.knockback = kb; return this; }
        public Builder hitStop(boolean hs) { this.hitStop = hs; return this; }
        public Builder finisherSound(boolean fs) { this.finisherSound = fs; return this; }
        public Builder groundShockwave(boolean gs) { this.groundShockwave = gs; return this; }
        public Builder moveId(byte id) { this.moveId = id; return this; }
        public Builder curve(float right, float up) { this.curveRight = right; this.curveUp = up; return this; }

        public PhantomTridentEntity spawn() {
            PhantomTridentEntity e = new PhantomTridentEntity(ModEntities.PHANTOM_TRIDENT, level);
            e.setOwner(owner);
            e.ownerRef = new WeakReference<>(owner);
            e.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
            e.targetEntityId = targetEntityId;
            e.lockedFallbackPoint = fallbackPoint;
            e.chargeAnchorPos = spawnPos;
            e.hoverOffsetRightUpFwd = hoverOffsetRightUpFwd;
            e.followOwnerWhileHovering = followOwnerWhileHovering;
            e.useWorldAnchorOffset = useWorldAnchorOffset;
            e.trackLookAim = trackLookAim;
            e.lockedCasterYawDeg = lockedCasterYawDeg;
            e.chargeTotalTicks = hoverTicks;
            e.hoverTicksRemaining = hoverTicks;
            e.flightSpeed = speed;
            e.maxDistance = maxDistance;
            e.damage = damage;
            e.damageMultiplier = damageMultiplier;
            e.sharedCastDamagedTargets = sharedCastDamagedTargets;
            e.homingEnabled = homing;
            e.piercing = piercing;
            e.halfArmorBypass = halfArmorBypass;
            e.applyArmorShred = applyArmorShred;
            e.slownessTicks = slownessTicks;
            e.slownessAmp = slownessAmp;
            e.aoeRadius = aoeRadius;
            e.knockback = knockback;
            e.triggerHitStop = hitStop;
            e.finisherSound = finisherSound;
            e.groundShockwave = groundShockwave;
            e.sourceMoveId = moveId;
            e.curveRight = curveRight;
            e.curveUp = curveUp;

            e.entityData.set(DATA_SCALE, scale);
            e.entityData.set(DATA_SPEED, speed);
            e.entityData.set(DATA_CHARGE_TICKS, hoverTicks);
            e.entityData.set(DATA_LAUNCHED, hoverTicks <= 0);
            e.syncDirection(initialDir);
            if (hoverTicks <= 0) {
                e.setDeltaMovement(initialDir.scale(speed));
            } else {
                e.setDeltaMovement(Vec3.ZERO);
            }
            level.addFreshEntity(e);
            return e;
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_DIR_X, 0.0F);
        builder.define(DATA_DIR_Y, 0.0F);
        builder.define(DATA_DIR_Z, 1.0F);
        builder.define(DATA_SCALE, 1.0F);
        builder.define(DATA_LAUNCHED, true);
        builder.define(DATA_SPEED, 2.05F);
        builder.define(DATA_CHARGE_TICKS, 0);
    }

    private void syncDirection(Vec3 dir) {
        Vec3 n = dir.lengthSqr() > 1.0E-5 ? dir.normalize() : new Vec3(0.0, 0.0, 1.0);
        this.entityData.set(DATA_DIR_X, (float) n.x);
        this.entityData.set(DATA_DIR_Y, (float) n.y);
        this.entityData.set(DATA_DIR_Z, (float) n.z);
        double horiz = Math.hypot(n.x, n.z);
        this.setYRot((float) (Mth.atan2(n.x, n.z) * Mth.RAD_TO_DEG));
        this.setXRot((float) (Mth.atan2(n.y, horiz) * Mth.RAD_TO_DEG));
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
    }

    public Vec3 getFlightDirection() {
        Vec3 d = new Vec3(
                this.entityData.get(DATA_DIR_X),
                this.entityData.get(DATA_DIR_Y),
                this.entityData.get(DATA_DIR_Z));
        if (d.lengthSqr() > 1.0E-5) {
            return d.normalize();
        }
        Vec3 vel = this.getDeltaMovement();
        return vel.lengthSqr() > 1.0E-5 ? vel.normalize() : new Vec3(0.0, 0.0, 1.0);
    }

    public float getRenderScale() {
        return this.entityData.get(DATA_SCALE);
    }

    public boolean isLaunched() {
        return this.entityData.get(DATA_LAUNCHED);
    }

    public float getSyncedSpeed() {
        return this.entityData.get(DATA_SPEED);
    }

    public int getChargeTotalTicks() {
        return this.entityData.get(DATA_CHARGE_TICKS);
    }

    public float getClientFlightAge(float partialTick) {
        if (!isLaunched()) {
            return 0.0F;
        }
        return Math.max(0.0F, (this.clientFlightTicks - 1) + partialTick);
    }

    public Vec3 getInterpolatedFlightDirection(float partialTick) {
        if (this.prevClientDir != null && this.currClientDir != null) {
            Vec3 lerped = this.prevClientDir.lerp(this.currClientDir, Mth.clamp(partialTick, 0.0F, 1.0F));
            if (lerped.lengthSqr() > 1.0E-5) {
                return lerped.normalize();
            }
        }
        return getFlightDirection();
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128.0 * 128.0;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            tickClient();
            return;
        }
        tickServer((ServerLevel) this.level());
    }

    private void tickClient() {
        Vec3 dir = getFlightDirection();
        if (this.currClientDir == null) {
            this.prevClientDir = dir;
            this.currClientDir = dir;
        } else {
            this.prevClientDir = this.currClientDir;
            this.currClientDir = dir;
        }
        if (isLaunched()) {
            if (!this.prevClientLaunched) {
                this.clientFlightTicks = 0;
                if (clientTrailHook != null) {
                    clientTrailHook.onPhantomFlightTick(this.getId(), this.position(), dir, getRenderScale());
                }
            }
            this.prevClientLaunched = true;
            this.clientFlightTicks++;
            Vec3 vel = dir.scale(getSyncedSpeed());
            this.setDeltaMovement(vel);
            Vec3 next = this.position().add(vel);
            this.setPos(next.x, next.y, next.z);
            if (clientTrailHook != null) {
                clientTrailHook.onPhantomFlightTick(this.getId(), next, dir, getRenderScale());
            }
        } else {
            this.prevClientLaunched = false;
            this.clientFlightTicks = 0;
        }
    }

    private void tickServer(ServerLevel sl) {
        if (this.tickCount > 110) {
            this.discard();
            return;
        }
        ServerPlayer owner = resolveOwner(sl);

        // Phase A: Nhô dần ra từ mặt phẳng vòng phép Fairy Tail (4–6 ticks) & bám sát hướng nhìn nhân vật!
        if (this.hoverTicksRemaining > 0) {
            this.hoverTicksRemaining--;

            Vec3 basePos = this.chargeAnchorPos;
            if (this.followOwnerWhileHovering && owner != null && owner.isAlive()) {
                if (this.useWorldAnchorOffset) {
                    basePos = owner.position().add(this.hoverOffsetRightUpFwd);
                } else {
                    double yawRad = Math.toRadians(this.lockedCasterYawDeg);
                    Vec3 fwd = new Vec3(-Math.sin(yawRad), 0.0, Math.cos(yawRad));
                    Vec3 right = new Vec3(-Math.cos(yawRad), 0.0, -Math.sin(yawRad));
                    basePos = owner.position()
                            .add(right.scale(hoverOffsetRightUpFwd.x))
                            .add(0.0, hoverOffsetRightUpFwd.y, 0.0)
                            .add(fwd.scale(hoverOffsetRightUpFwd.z));
                }
            }

            if (this.trackLookAim && owner != null && owner.isAlive()) {
                this.lockedFallbackPoint = SeaWeaponsCombatHandler.raycastCrosshairAimPoint(owner, sl, this.maxDistance);
            } else if (this.homingEnabled && owner != null && owner.isAlive()) {
                LivingEntity live = SeaWeaponsCombatHandler.findAutoAimTarget(owner, sl, SeaWeaponsCombatHandler.AUTO_AIM_RANGE);
                if (live != null) {
                    this.targetEntityId = live.getId();
                } else if (this.targetEntityId < 0
                        && this.sourceMoveId != SeaWeaponsMoveType.HEAVENS_FALL_LANCE.id) {
                    Vec3 look = owner.getLookAngle().normalize();
                    this.lockedFallbackPoint = owner.getEyePosition().add(look.scale(this.maxDistance));
                }
            }

            Vec3 curDir = getFlightDirection();
            Vec3 aimPt = resolveCurrentAimPoint(sl);
            if (aimPt != null) {
                Vec3 to = aimPt.subtract(basePos);
                if (to.lengthSqr() > 1.0E-4) {
                    curDir = to.normalize();
                    syncDirection(curDir);
                }
            }

            // Neo chính tâm vòng phép; phần nhô dần thực sự được cắt/trượt mượt 240Hz tại mặt phẳng vòng phép trong PhantomTridentRenderer!
            this.setPos(basePos.x, basePos.y, basePos.z);

            if (this.hoverTicksRemaining == 0) {
                launchNow(sl, owner);
            }
            return;
        }

        // Phase B: High-speed flight + optional auto-aim homing + hit sweep (dừng chính xác ở maxDistance = 15.0b)
        this.flightTicks++;
        Vec3 dir = getFlightDirection();

        if (this.homingEnabled) {
            Vec3 aimPt = resolveCurrentAimPoint(sl);
            if (aimPt != null) {
                Vec3 to = aimPt.subtract(this.position());
                if (to.lengthSqr() > 1.0E-4) {
                    Vec3 desired = to.normalize();
                    if ((Math.abs(curveRight) > 1e-4F || Math.abs(curveUp) > 1e-4F) && flightTicks <= 4) {
                        float decay = 1.0F - (flightTicks - 1) / 4.0F;
                        Vec3 horizRight = new Vec3(-desired.z, 0.0, desired.x);
                        if (horizRight.lengthSqr() > 1e-4) {
                            horizRight = horizRight.normalize();
                            desired = desired.add(horizRight.scale(curveRight * decay))
                                    .add(0.0, curveUp * decay, 0.0).normalize();
                        }
                    }
                    double turn = (flightTicks <= 2) ? 0.55 : 0.72;
                    dir = dir.lerp(desired, turn).normalize();
                    syncDirection(dir);
                }
            }
        }

        Vec3 start = this.position();
        double remaining = Math.max(0.05, this.maxDistance - this.traveledDistance);
        double stepLen = Math.min(this.flightSpeed, remaining);
        Vec3 step = dir.scale(stepLen);
        Vec3 end = start.add(step);
        this.setDeltaMovement(step);

        // 1. Entity hit sweep along segment [start, end]
        double hitRadius = 0.62 * Math.max(1.0F, getRenderScale());
        AABB sweepBox = new AABB(start, end).inflate(hitRadius + 0.55);
        List<Entity> cands = sl.getEntities(this, sweepBox, e -> e != owner && e.isAlive());
        List<HitCandidate> hits = new ArrayList<>();
        for (Entity cand : cands) {
            LivingEntity real = SeaWeaponsCombatHandler.resolveRealLiving(cand);
            if (real == null || !SeaWeaponsCombatHandler.isValidTarget(owner, real)) continue;
            if (this.hitEntities.contains(real.getUUID())) continue;
            AABB box = cand.getBoundingBox().inflate(hitRadius);
            var clip = box.clip(start, end);
            double distSq;
            if (box.contains(start)) {
                distSq = 0.0;
            } else if (clip.isPresent()) {
                distSq = start.distanceToSqr(clip.get());
            } else {
                // Closest point on segment check for fast projectiles
                Vec3 center = box.getCenter();
                double proj = Mth.clamp(center.subtract(start).dot(dir), 0.0, stepLen);
                Vec3 closest = start.add(dir.scale(proj));
                if (!box.contains(closest)) continue;
                distSq = proj * proj;
            }
            hits.add(new HitCandidate(real, distSq));
        }

        hits.sort(Comparator.comparingDouble(h -> h.distSq));
        for (HitCandidate hc : hits) {
            LivingEntity target = hc.entity;
            if (!this.hitEntities.add(target.getUUID())) continue;
            applyHitToTarget(sl, owner, target, dir);
            if (!this.piercing) {
                if (this.aoeRadius > 0.1F) {
                    triggerAoeSplash(sl, owner, target.position().add(0.0, target.getBbHeight() * 0.4, 0.0), target);
                }
                this.setPos(target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ());
                this.discard();
                return;
            }
        }

        // 2. Block collision check
        BlockHitResult blockHit = sl.clip(new ClipContext(
                start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (blockHit.getType() == HitResult.Type.BLOCK) {
            Vec3 hitPos = blockHit.getLocation();
            if (this.aoeRadius > 0.1F) {
                triggerAoeSplash(sl, owner, hitPos, null);
                sl.playSound(null, hitPos.x, hitPos.y, hitPos.z,
                        SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 0.95F, 1.05F);
            } else if (this.groundShockwave && !this.groundShockwaveSpawned) {
                sl.playSound(null, hitPos.x, hitPos.y, hitPos.z,
                        SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 0.58F, 1.28F);
            }
            if (this.groundShockwave && !this.groundShockwaveSpawned) {
                this.groundShockwaveSpawned = true;
                int ownerId = owner != null ? owner.getId() : -1;
                float encodedFace = (float) (blockHit.getDirection().get3DDataValue() + 1);
                ModNetworking.sendSeaWeaponsSyncNearby(sl, hitPos, new SeaWeaponsSyncPayload(
                        SeaWeaponsSyncPayload.EVENT_AOE_RING, ownerId, this.sourceMoveId, 7.0F,
                        hitPos.x, hitPos.y, hitPos.z, 0.0F, 0.0F, 1.55F, encodedFace));
            }
            if (!this.piercing || this.traveledDistance > 2.5F) {
                this.setPos(hitPos.x, hitPos.y, hitPos.z);
                this.discard();
                return;
            }
        }

        this.setPos(end.x, end.y, end.z);
        this.traveledDistance += (float) stepLen;
        if (this.traveledDistance >= this.maxDistance - 1.0E-3F) {
            if (this.aoeRadius > 0.1F && this.hitEntities.isEmpty()) {
                triggerAoeSplash(sl, owner, end, null);
            }
            this.discard();
        }
    }

    private void launchNow(ServerLevel sl, @Nullable ServerPlayer owner) {
        if (this.trackLookAim && owner != null && owner.isAlive()) {
            this.lockedFallbackPoint = SeaWeaponsCombatHandler.raycastCrosshairAimPoint(owner, sl, this.maxDistance);
        }
        Vec3 aimPt = resolveCurrentAimPoint(sl);
        Vec3 dir = getFlightDirection();
        if (aimPt != null) {
            Vec3 to = aimPt.subtract(this.position());
            if (to.lengthSqr() > 1.0E-4) {
                dir = to.normalize();
            }
        }
        syncDirection(dir);
        this.entityData.set(DATA_LAUNCHED, true);
        this.setDeltaMovement(dir.scale(this.flightSpeed));
        float pitch = this.finisherSound ? 0.92F : (1.26F + (this.getId() % 5) * 0.05F);
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, this.finisherSound ? 1.05F : 0.72F, pitch);
    }

    private float computeEffectiveDamage(ServerLevel sl, @Nullable ServerPlayer owner, LivingEntity target, DamageSource src) {
        if (owner != null) {
            ItemStack weapon = owner.getMainHandItem();
            if (weapon.is(ModItems.SEA_TRIDENT)) {
                return EnchantmentHelper.modifyDamage(sl, weapon, target, src, this.damage) * this.damageMultiplier;
            }
        }
        return this.damage * this.damageMultiplier;
    }

    private void applyHitToTarget(ServerLevel sl, @Nullable ServerPlayer owner, LivingEntity target, Vec3 dir) {
        if (!target.isAlive()) return;
        if (this.applyArmorShred) {
            SeaWeaponsCombatHandler.applyArmorShred(sl, target, 60); // 3s Armor Shred
        }
        // Đòn đánh thường chia sẻ sharedCastDamagedTargets để chỉ tính 1 lần sát thương vũ khí cho mỗi mục tiêu (không nhân theo số đinh ba)!
        boolean shouldDealDamage = (this.sharedCastDamagedTargets == null) || this.sharedCastDamagedTargets.add(target.getUUID());
        if (shouldDealDamage) {
            target.invulnerableTime = 0;
            DamageSource primarySrc = (owner != null) ? sl.damageSources().playerAttack(owner) : sl.damageSources().magic();
            float finalDmg = computeEffectiveDamage(sl, owner, target, primarySrc);
            if (this.halfArmorBypass) {
                float half = finalDmg * 0.5F;
                target.hurt(primarySrc, half);
                if (target.isAlive()) {
                    target.invulnerableTime = 0;
                    target.hurt(ModDamageTypes.abyssalLancePierce(sl, owner), half);
                    target.invulnerableTime = 0;
                }
            } else {
                target.hurt(primarySrc, finalDmg);
                target.invulnerableTime = 0;
            }
        }

        if (this.slownessTicks > 0 && target.isAlive()) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, this.slownessTicks, this.slownessAmp, false, false, true));
        }
        if (this.knockback > 0.01F && target.isAlive()) {
            Vec3 horiz = new Vec3(dir.x, 0.0, dir.z);
            Vec3 push = horiz.lengthSqr() > 1e-4 ? horiz.normalize() : Vec3.ZERO;
            target.push(push.x * this.knockback, 0.14, push.z * this.knockback);
            target.hurtMarked = true;
        }
        if (this.triggerHitStop && owner != null) {
            this.triggerHitStop = false;
            ModNetworking.sendSeaWeaponsSyncNearby(sl, target.position(), new SeaWeaponsSyncPayload(
                    SeaWeaponsSyncPayload.EVENT_HIT_STOP, owner.getId(), this.sourceMoveId, 3.0F,
                    target.getX(), target.getY() + 1.0, target.getZ(), owner.getYRot(), 0.0F, 0.0F, 0.0F));
            ModNetworking.sendShakeNearby(sl, owner.position(), 12.0, 0.35F, 4);
        }
        if (shouldDealDamage) {
            sl.playSound(null, target.getX(), target.getY() + 0.8, target.getZ(),
                    this.finisherSound ? SoundEvents.TRIDENT_THUNDER.value() : SoundEvents.TRIDENT_HIT,
                    SoundSource.PLAYERS, this.finisherSound ? 0.90F : 0.78F, this.finisherSound ? 1.32F : 1.38F);
        }
    }

    private void triggerAoeSplash(ServerLevel sl, @Nullable ServerPlayer owner, Vec3 center, @Nullable LivingEntity skipPrimary) {
        AABB box = AABB.ofSize(center, this.aoeRadius * 2.2, this.aoeRadius * 2.2, this.aoeRadius * 2.2);
        double rSq = this.aoeRadius * this.aoeRadius;
        for (LivingEntity mob : sl.getEntitiesOfClass(LivingEntity.class, box, e -> SeaWeaponsCombatHandler.isValidTarget(owner, e))) {
            if (mob == skipPrimary || this.hitEntities.contains(mob.getUUID())) continue;
            if (mob.position().add(0.0, mob.getBbHeight() * 0.5, 0.0).distanceToSqr(center) > rSq + mob.getBbWidth()) {
                continue;
            }
            this.hitEntities.add(mob.getUUID());
            if (this.sharedCastDamagedTargets != null && !this.sharedCastDamagedTargets.add(mob.getUUID())) {
                continue;
            }
            mob.invulnerableTime = 0;
            DamageSource src = (owner != null) ? sl.damageSources().playerAttack(owner) : sl.damageSources().magic();
            float finalDmg = computeEffectiveDamage(sl, owner, mob, src);
            mob.hurt(src, finalDmg);
            mob.invulnerableTime = 0;
            Vec3 away = mob.position().subtract(center);
            Vec3 push = away.horizontalDistanceSqr() > 1e-4 ? new Vec3(away.x, 0, away.z).normalize() : Vec3.ZERO;
            mob.push(push.x * 0.25, 0.14, push.z * 0.25);
        }
        ModNetworking.sendSeaWeaponsSyncNearby(sl, center, new SeaWeaponsSyncPayload(
                SeaWeaponsSyncPayload.EVENT_AOE_RING, owner != null ? owner.getId() : -1, this.sourceMoveId,
                5.0F, center.x, center.y, center.z, 0.0F, 0.0F, this.aoeRadius, 0.0F));
    }

    @Nullable
    private Vec3 resolveCurrentAimPoint(ServerLevel sl) {
        if (this.targetEntityId >= 0) {
            Entity ent = sl.getEntity(this.targetEntityId);
            if (ent instanceof LivingEntity le && le.isAlive()) {
                return le.getBoundingBox().getCenter();
            }
            this.targetEntityId = -1;
        }
        return this.lockedFallbackPoint;
    }

    @Nullable
    private ServerPlayer resolveOwner(ServerLevel sl) {
        ServerPlayer sp = this.ownerRef.get();
        if (sp != null && !sp.isRemoved() && sp.isAlive()) {
            return sp;
        }
        Entity own = this.getOwner();
        if (own instanceof ServerPlayer p && p.isAlive()) {
            this.ownerRef = new WeakReference<>(p);
            return p;
        }
        return null;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "phantom_trident_static", 0, state -> PlayState.STOP));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    private record HitCandidate(LivingEntity entity, double distSq) {}
}
