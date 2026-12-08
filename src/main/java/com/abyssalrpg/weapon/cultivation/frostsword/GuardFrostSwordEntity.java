package com.abyssalrpg.weapon.cultivation.frostsword;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * **Kiếm Hoàn Hộ Thể (`GuardFrostSwordEntity`)** — 3 Semi-Transparent Ice-Blue Phantom Guard Swords (`0.85x`):
 * - Orbits in a `32°`-tilted protective ring behind the player's back (`120°` phase delay + smooth staggered bob).
 * - Automatically detaches to strike any hostile mob within `6.5` blocks (or anyone who attacks the owner)
 *   dealing `5.0` frost damage + crisp ice slash VFX, then arcs cleanly back into orbit (`50 ticks / 2.5s` per-sword CD).
 */
public final class GuardFrostSwordEntity extends Entity implements GeoEntity {
    public static final int MODE_ORBIT = 0;
    public static final int MODE_STRIKE = 1;
    public static final int MODE_RETURN = 2;

    public static final double GUARD_DETECT_RANGE = 6.5;
    public static final float GUARD_ATK_RATIO = FrostSoulSwordItem.SKILL_HIT_MULT; // 0.6 * 25 = 15.0 base DMG (21.0 on 40% crit!)
    public static final int INDIVIDUAL_COOLDOWN_TICKS = 50; // 2.5s

    private static final EntityDataAccessor<Integer> DATA_OWNER_ID =
            SynchedEntityData.defineId(GuardFrostSwordEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SLOT_INDEX =
            SynchedEntityData.defineId(GuardFrostSwordEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MODE =
            SynchedEntityData.defineId(GuardFrostSwordEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_DIR_X =
            SynchedEntityData.defineId(GuardFrostSwordEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_Y =
            SynchedEntityData.defineId(GuardFrostSwordEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_Z =
            SynchedEntityData.defineId(GuardFrostSwordEntity.class, EntityDataSerializers.FLOAT);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private @Nullable UUID ownerUuid;
    private int attackCooldown = 0;
    private int actionTicks = 0;
    private int strikeTargetId = -1;
    private boolean hitDealt = false;

    private Vec3 arcStart = Vec3.ZERO;
    private Vec3 arcCtrl = Vec3.ZERO;
    private Vec3 arcEnd = Vec3.ZERO;

    private float prevDirX = 0.0F, prevDirY = 1.0F, prevDirZ = 0.0F;

    public GuardFrostSwordEntity(EntityType<? extends GuardFrostSwordEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void init(ServerPlayer owner, int slotIndex) {
        this.ownerUuid = owner.getUUID();
        this.entityData.set(DATA_OWNER_ID, owner.getId());
        this.entityData.set(DATA_SLOT_INDEX, slotIndex);
        this.entityData.set(DATA_MODE, MODE_ORBIT);
        this.attackCooldown = slotIndex * 8; // Stagger initial launches gracefully
        Vec3 pos = computeOrbitSlotPos(owner, slotIndex, owner.tickCount);
        this.setPos(pos.x, pos.y, pos.z);
        this.xo = pos.x;
        this.yo = pos.y;
        this.zo = pos.z;
    }

    public boolean isReadyToLaunch() {
        return getMode() == MODE_ORBIT && this.attackCooldown <= 0;
    }

    public void launchAt(ServerPlayer owner, LivingEntity target) {
        this.strikeTargetId = target.getId();
        this.hitDealt = false;
        this.actionTicks = 0;
        this.attackCooldown = INDIVIDUAL_COOLDOWN_TICKS;
        this.arcStart = this.position();
        this.arcEnd = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
        Vec3 side = this.arcEnd.subtract(this.arcStart).cross(new Vec3(0.0, 1.0, 0.0));
        if (side.lengthSqr() > 1e-4) side = side.normalize();
        double sign = (getSlotIndex() % 2 == 0) ? 1.0 : -1.0;
        this.arcCtrl = this.arcStart.lerp(this.arcEnd, 0.45).add(side.scale(sign * 1.45)).add(0.0, 0.55, 0.0);
        this.entityData.set(DATA_MODE, MODE_STRIKE);
        owner.serverLevel().playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.75F, 1.7F + getSlotIndex() * 0.1F);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_OWNER_ID, -1);
        builder.define(DATA_SLOT_INDEX, 0);
        builder.define(DATA_MODE, MODE_ORBIT);
        builder.define(DATA_DIR_X, 0.0F);
        builder.define(DATA_DIR_Y, 1.0F);
        builder.define(DATA_DIR_Z, 0.0F);
    }

    @Override
    public void tick() {
        this.prevDirX = getDirX();
        this.prevDirY = getDirY();
        this.prevDirZ = getDirZ();

        super.tick();
        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();

        if (this.level().isClientSide) {
            if (getMode() != MODE_ORBIT && FlyingFrostSwordEntity.clientTrailHook != null) {
                FlyingFrostSwordEntity.clientTrailHook.recordPoint(this.getId(), this.getX(), this.getY(), this.getZ(),
                        getDirX(), getDirY(), getDirZ(), true);
            }
            return;
        }

        ServerPlayer owner = resolveOwner();
        if (owner == null || !owner.isAlive() || owner.level() != this.level()
                || !FrostSwordCultivationManager.isGuardActive(owner)) {
            this.discard();
            return;
        }

        if (this.attackCooldown > 0) {
            this.attackCooldown--;
        }

        int mode = getMode();
        if (mode == MODE_ORBIT) {
            Vec3 slotPos = computeOrbitSlotPos(owner, getSlotIndex(), owner.tickCount);
            Vec3 smooth = this.position().lerp(slotPos, 0.36);
            // Tip gracefully tilts outward/forward along the 32° halo
            float yawRad = owner.yBodyRot * Mth.DEG_TO_RAD;
            Vec3 fwd = new Vec3(-Mth.sin(yawRad), 0.35, Mth.cos(yawRad));
            moveAndAlign(smooth, fwd);

            // Auto-defense scan staggered by slot index (`tickCount % 6 == slot * 2`) to launch one sword at a time!
            if (this.attackCooldown <= 0 && (this.tickCount % 6 == (getSlotIndex() * 2))) {
                LivingEntity threat = findNearestThreat(owner);
                if (threat != null && FrostSwordCultivationManager.canGuardLaunchNow(owner)) {
                    launchAt(owner, threat);
                }
            }
        } else if (mode == MODE_STRIKE) {
            this.actionTicks++;
            Entity te = this.level().getEntity(this.strikeTargetId);
            if (te instanceof LivingEntity le && le.isAlive()) {
                this.arcEnd = le.position().add(0.0, le.getBbHeight() * 0.55, 0.0);
            }
            float t = Mth.clamp(this.actionTicks / 11.0F, 0.0F, 1.0F);
            float ease = t * t * (3.0F - 2.0F * t);
            Vec3 pos = evalQuad(this.arcStart, this.arcCtrl, this.arcEnd, ease);
            Vec3 tan = evalQuadTan(this.arcStart, this.arcCtrl, this.arcEnd, ease);
            moveAndAlign(pos, tan);

            if (!this.hitDealt && t >= 0.70F) {
                this.hitDealt = true;
                if (te instanceof LivingEntity victim && victim.isAlive() && victim != owner) {
                    float guardDmg = FrostSwordCultivationManager.getBaseSwordAttack(owner) * GUARD_ATK_RATIO;
                    FrostSwordCultivationManager.hurtWithArmorPierce(
                            victim, owner.damageSources().playerAttack(owner), guardDmg, FrostSoulSwordItem.SKILL_ARMOR_PIERCE);
                    owner.serverLevel().playSound(null, pos.x, pos.y, pos.z,
                            SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.75F, 1.65F);
                    float yaw = (float) (Mth.atan2(-tan.x, tan.z) * Mth.RAD_TO_DEG);
                    FrostSwordNetwork.broadcastVfx(owner.serverLevel(), pos.x, pos.y, pos.z,
                            new FrostSwordVfxS2CPayload(FrostSwordVfxS2CPayload.VFX_GUARD_SLASH, owner.getId(),
                                    pos.x, pos.y, pos.z, yaw, 0.0F, (getSlotIndex() - 1) * 28.0F, 1.45F));
                }
            }
            if (this.actionTicks >= 12) {
                this.actionTicks = 0;
                this.arcStart = this.position();
                Vec3 dest = computeOrbitSlotPos(owner, getSlotIndex(), owner.tickCount + 12);
                this.arcCtrl = this.arcStart.lerp(dest, 0.5).add(0.0, 0.9, 0.0);
                this.entityData.set(DATA_MODE, MODE_RETURN);
            }
        } else if (mode == MODE_RETURN) {
            this.actionTicks++;
            Vec3 dest = computeOrbitSlotPos(owner, getSlotIndex(), owner.tickCount);
            float t = Mth.clamp(this.actionTicks / 12.0F, 0.0F, 1.0F);
            float ease = t * t * (3.0F - 2.0F * t);
            Vec3 pos = evalQuad(this.arcStart, this.arcCtrl, dest, ease);
            Vec3 tan = evalQuadTan(this.arcStart, this.arcCtrl, dest, ease);
            moveAndAlign(pos, tan);

            if (this.actionTicks >= 12 || pos.distanceToSqr(dest) < 0.25) {
                this.entityData.set(DATA_MODE, MODE_ORBIT);
                this.actionTicks = 0;
            }
        }
    }

    /** 32°-tilted halo orbit behind player back with 120° phase spacing & staggered bob! */
    public static Vec3 computeOrbitSlotPos(ServerPlayer owner, int slotIndex, int ticks) {
        float bodyYawRad = owner.yBodyRot * Mth.DEG_TO_RAD;
        double fwdX = -Mth.sin(bodyYawRad);
        double fwdZ = Mth.cos(bodyYawRad);
        double rightX = -Mth.cos(bodyYawRad);
        double rightZ = -Mth.sin(bodyYawRad);

        double phase = ticks * 0.085 + slotIndex * (Math.PI * 2.0 / 3.0);
        double radius = 1.28;
        double tiltRad = 32.0 * Mth.DEG_TO_RAD;

        double localX = Math.cos(phase) * radius;
        double ringY = Math.sin(phase) * radius;
        double localY = ringY * Math.cos(tiltRad) + Math.sin(ticks * 0.14 + slotIndex * 2.094) * 0.12;
        double localBack = 0.88 + ringY * Math.sin(tiltRad) * 0.55;

        return new Vec3(
                owner.getX() - fwdX * localBack + rightX * localX,
                owner.getY() + 1.38 + localY,
                owner.getZ() - fwdZ * localBack + rightZ * localX
        );
    }

    private @Nullable LivingEntity findNearestThreat(ServerPlayer owner) {
        AABB box = owner.getBoundingBox().inflate(GUARD_DETECT_RANGE);
        List<LivingEntity> hostiles = owner.serverLevel().getEntitiesOfClass(LivingEntity.class, box, e -> {
            if (!e.isAlive() || e == owner || e.isAlliedTo(owner)) return false;
            if (e instanceof Enemy) return true;
            return e instanceof Mob mob && mob.getTarget() == owner;
        });
        return hostiles.stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(owner)))
                .orElse(null);
    }

    private void moveAndAlign(Vec3 pos, Vec3 dir) {
        this.setPos(pos.x, pos.y, pos.z);
        if (dir.lengthSqr() > 1e-6) {
            Vec3 n = dir.normalize();
            this.entityData.set(DATA_DIR_X, (float) n.x);
            this.entityData.set(DATA_DIR_Y, (float) n.y);
            this.entityData.set(DATA_DIR_Z, (float) n.z);
        }
    }

    private static Vec3 evalQuad(Vec3 p0, Vec3 p1, Vec3 p2, float t) {
        float u = 1.0F - t;
        return new Vec3(
                u * u * p0.x + 2.0F * u * t * p1.x + t * t * p2.x,
                u * u * p0.y + 2.0F * u * t * p1.y + t * t * p2.y,
                u * u * p0.z + 2.0F * u * t * p1.z + t * t * p2.z
        );
    }

    private static Vec3 evalQuadTan(Vec3 p0, Vec3 p1, Vec3 p2, float t) {
        float u = 1.0F - t;
        return new Vec3(
                2.0F * u * (p1.x - p0.x) + 2.0F * t * (p2.x - p1.x),
                2.0F * u * (p1.y - p0.y) + 2.0F * t * (p2.y - p1.y),
                2.0F * u * (p1.z - p0.z) + 2.0F * t * (p2.z - p1.z)
        );
    }

    private @Nullable ServerPlayer resolveOwner() {
        if (!(this.level() instanceof ServerLevel sl)) return null;
        if (this.ownerUuid != null && sl.getServer().getPlayerList().getPlayer(this.ownerUuid) instanceof ServerPlayer sp) {
            return sp;
        }
        int id = this.entityData.get(DATA_OWNER_ID);
        return (id >= 0 && sl.getEntity(id) instanceof ServerPlayer sp) ? sp : null;
    }

    public int getOwnerId() { return this.entityData.get(DATA_OWNER_ID); }
    public int getSlotIndex() { return this.entityData.get(DATA_SLOT_INDEX); }
    public int getMode() { return this.entityData.get(DATA_MODE); }
    public float getDirX() { return this.entityData.get(DATA_DIR_X); }
    public float getDirY() { return this.entityData.get(DATA_DIR_Y); }
    public float getDirZ() { return this.entityData.get(DATA_DIR_Z); }
    public float getPrevDirX() { return this.prevDirX; }
    public float getPrevDirY() { return this.prevDirY; }
    public float getPrevDirZ() { return this.prevDirZ; }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override
    public boolean shouldBeSaved() { return false; }
    @Override
    public boolean isPickable() { return false; }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "guard_ctrl", 0, state -> PlayState.STOP));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return this.cache; }
}
