package com.abyssalrpg.entity.vfx;

import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * **Solar Phoenix Flame Entity (`abyssalrpg:phoenix_flame`)** — Server-Authoritative Skill Projectile
 * for **Ancient Gem Recurve Bow (`abyssalrpg:ancient_gem_bow`)**:
 * - Flies forward with flapping 3D fiery wings along the archer's aim vector (`1.35 blocks/tick`, max `~35 blocks`).
 * - Step-sweeps block collisions and enemy hitboxes each tick (zero wall tunneling).
 * - On hitting a block, an enemy, or reaching its destination distance:
 *   1. Detonates in a colossal Solar Phoenix explosion (`6.5` block AoE damage + knockback + `8s` ignition).
 *   2. Ignites the surrounding terrain (`5.0` block radius real surface fire patches + 4-second scorching inferno field).
 *   3. Triggers shockwave rings & camera shake for nearby players.
 */
public final class PhoenixFlameEntity extends Entity {
    private static final EntityDataAccessor<Float> DATA_DIR_X = SynchedEntityData.defineId(PhoenixFlameEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_Y = SynchedEntityData.defineId(PhoenixFlameEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_Z = SynchedEntityData.defineId(PhoenixFlameEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_DETONATED = SynchedEntityData.defineId(PhoenixFlameEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_DETONATE_TICK = SynchedEntityData.defineId(PhoenixFlameEntity.class, EntityDataSerializers.INT);

    private static final float FLIGHT_SPEED = 1.35F;
    private static final int MAX_FLIGHT_TICKS = 26;       // ~35 blocks max flight before destination detonation
    private static final int LINGER_BURN_TICKS = 80;      // 4 seconds of scorching fire zone after blast
    private static final double BLAST_RADIUS = 7.5;
    private static final int FIRE_SPREAD_RADIUS = 5;

    private Vec3 flightDir = new Vec3(0.0, 0.0, 1.0);
    private float baseDamage = 48.0F;
    @Nullable
    private UUID ownerUuid;
    private final Set<UUID> grazedEntities = new HashSet<>();

    public PhoenixFlameEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static PhoenixFlameEntity spawn(ServerLevel level, LivingEntity owner, Vec3 origin, Vec3 dir, float baseDamage) {
        PhoenixFlameEntity e = new PhoenixFlameEntity(ModEntities.PHOENIX_FLAME, level);
        Vec3 norm = dir.lengthSqr() > 1.0E-6 ? dir.normalize() : new Vec3(0.0, 0.0, 1.0);
        e.setPos(origin.x, origin.y, origin.z);
        e.flightDir = norm;
        e.baseDamage = baseDamage;
        e.ownerUuid = owner != null ? owner.getUUID() : null;
        e.entityData.set(DATA_DIR_X, (float) norm.x);
        e.entityData.set(DATA_DIR_Y, (float) norm.y);
        e.entityData.set(DATA_DIR_Z, (float) norm.z);
        e.entityData.set(DATA_DETONATED, false);
        e.entityData.set(DATA_DETONATE_TICK, -1);
        e.setDeltaMovement(norm.scale(FLIGHT_SPEED));
        level.addFreshEntity(e);
        return e;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_DIR_X, 0.0F);
        builder.define(DATA_DIR_Y, 0.0F);
        builder.define(DATA_DIR_Z, 1.0F);
        builder.define(DATA_DETONATED, false);
        builder.define(DATA_DETONATE_TICK, -1);
    }

    public Vec3 getFlightDirection() {
        Vec3 d = new Vec3(this.entityData.get(DATA_DIR_X), this.entityData.get(DATA_DIR_Y), this.entityData.get(DATA_DIR_Z));
        return d.lengthSqr() > 1.0E-6 ? d.normalize() : new Vec3(0.0, 0.0, 1.0);
    }

    public boolean isDetonated() {
        return this.entityData.get(DATA_DETONATED);
    }

    public int getDetonateTick() {
        return this.entityData.get(DATA_DETONATE_TICK);
    }

    private boolean isValidVictim(@Nullable Entity owner, LivingEntity candidate) {
        if (!candidate.isAlive() || candidate.isInvulnerable() || candidate.isSpectator()) {
            return false;
        }
        if (owner != null) {
            if (candidate == owner) {
                return false;
            }
            if (candidate instanceof TamableAnimal tame && tame.isTame() && owner.getUUID().equals(tame.getOwnerUUID())) {
                return false;
            }
            if (owner.isAlliedTo(candidate)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide) {
            tickClient();
            return;
        }

        ServerLevel sl = (ServerLevel) this.level();
        Entity owner = this.ownerUuid != null ? sl.getEntity(this.ownerUuid) : null;

        if (isDetonated()) {
            tickScorchedField(sl, owner);
            return;
        }

        Vec3 curPos = this.position();
        Vec3 step = this.flightDir.scale(FLIGHT_SPEED);
        Vec3 nextPos = curPos.add(step);

        // 1. Step-sweep block collision (zero wall/ground tunneling)
        BlockHitResult blockHit = sl.clip(new ClipContext(
                curPos, nextPos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        boolean hitBlock = (blockHit.getType() == HitResult.Type.BLOCK);
        Vec3 checkEnd = hitBlock ? blockHit.getLocation() : nextPos;

        // 2. Direct entity collision along the flight segment
        AABB sweepBox = new AABB(curPos, checkEnd).inflate(0.95);
        List<LivingEntity> directTargets = sl.getEntitiesOfClass(LivingEntity.class, sweepBox,
                e -> isValidVictim(owner, e));
        if (!directTargets.isEmpty()) {
            LivingEntity closest = directTargets.get(0);
            double bestDist = closest.position().distanceToSqr(curPos);
            for (int i = 1; i < directTargets.size(); i++) {
                double d = directTargets.get(i).position().distanceToSqr(curPos);
                if (d < bestDist) {
                    bestDist = d;
                    closest = directTargets.get(i);
                }
            }
            Vec3 impact = closest.position().add(0.0, closest.getBbHeight() * 0.5, 0.0);
            detonate(sl, owner, impact);
            return;
        }

        if (hitBlock) {
            Vec3 impact = blockHit.getLocation().add(Vec3.atLowerCornerOf(blockHit.getDirection().getNormal()).scale(0.25));
            detonate(sl, owner, impact);
            return;
        }

        // Advance flying Phoenix smoothly
        this.setDeltaMovement(step);
        this.setPos(nextPos.x, nextPos.y, nextPos.z);

        // Wing-beat graze damage for mobs right under/beside the blazing wings
        AABB grazeBox = this.getBoundingBox().inflate(1.85);
        for (LivingEntity mob : sl.getEntitiesOfClass(LivingEntity.class, grazeBox, e -> isValidVictim(owner, e))) {
            if (this.grazedEntities.add(mob.getUUID())) {
                hurtEntity(sl, owner, mob, 14.0F);
                mob.igniteForSeconds(5.0F);
            }
        }

        // Majestic wing-flap sound during flight
        if (this.tickCount % 6 == 1) {
            sl.playSound(null, nextPos.x, nextPos.y, nextPos.z,
                    SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.72F, 1.55F);
        }

        // Reached destination distance -> detonate at destination spot!
        if (this.tickCount >= MAX_FLIGHT_TICKS) {
            detonate(sl, owner, nextPos);
        }
    }

    private void tickClient() {
        if (!isDetonated()) {
            Vec3 dir = getFlightDirection();
            Vec3 next = this.position().add(dir.scale(FLIGHT_SPEED));
            this.setPos(next.x, next.y, next.z);

            // Crisp fiery feather embers trailing from left & right flapping wings
            Vec3 side = dir.cross(new Vec3(0.0, 1.0, 0.0));
            if (side.lengthSqr() < 1.0E-4) {
                side = new Vec3(1.0, 0.0, 0.0);
            } else {
                side = side.normalize();
            }
            double wingSpread = 1.35;
            double jx = (this.random.nextDouble() - 0.5) * 0.25;
            double jy = (this.random.nextDouble() - 0.5) * 0.25;
            double jz = (this.random.nextDouble() - 0.5) * 0.25;

            this.level().addParticle(ParticleTypes.FLAME,
                    this.getX() + side.x * wingSpread + jx, this.getY() + jy, this.getZ() + side.z * wingSpread + jz,
                    -dir.x * 0.08, 0.02, -dir.z * 0.08);
            this.level().addParticle(ParticleTypes.FLAME,
                    this.getX() - side.x * wingSpread - jx, this.getY() - jy, this.getZ() - side.z * wingSpread - jz,
                    -dir.x * 0.08, 0.02, -dir.z * 0.08);
            this.level().addParticle(ParticleTypes.SMALL_FLAME,
                    this.getX() - dir.x * 0.9, this.getY() + jy * 0.5, this.getZ() - dir.z * 0.9,
                    -dir.x * 0.05, 0.03, -dir.z * 0.05);
        } else {
            int detAge = this.tickCount - getDetonateTick();
            if (detAge >= 0 && detAge < LINGER_BURN_TICKS && this.tickCount % 2 == 0) {
                // Rising glowing embers across the scorched inferno field
                for (int i = 0; i < 3; i++) {
                    double angle = this.random.nextDouble() * Math.PI * 2.0;
                    double rad = Math.sqrt(this.random.nextDouble()) * FIRE_SPREAD_RADIUS;
                    double px = this.getX() + Math.cos(angle) * rad;
                    double pz = this.getZ() + Math.sin(angle) * rad;
                    double py = this.getY() + (this.random.nextDouble() - 0.3) * 0.8;
                    this.level().addParticle(ParticleTypes.FLAME, px, py, pz,
                            (this.random.nextDouble() - 0.5) * 0.03,
                            0.05 + this.random.nextDouble() * 0.07,
                            (this.random.nextDouble() - 0.5) * 0.03);
                }
            }
        }
    }

    private void detonate(ServerLevel sl, @Nullable Entity owner, Vec3 impactPos) {
        this.setDeltaMovement(Vec3.ZERO);
        this.setPos(impactPos.x, impactPos.y, impactPos.z);
        this.entityData.set(DATA_DETONATED, true);
        this.entityData.set(DATA_DETONATE_TICK, this.tickCount);

        // 1. Server-Authoritative AoE Phoenix Explosion Damage + Knockback + Ignition
        AABB blastBox = new AABB(impactPos, impactPos).inflate(BLAST_RADIUS);
        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, blastBox, e -> isValidVictim(owner, e))) {
            double dist = target.position().distanceTo(impactPos);
            if (dist > BLAST_RADIUS) {
                continue;
            }
            float falloff = Mth.clamp(1.0F - (float) (dist / (BLAST_RADIUS * 1.65)), 0.60F, 1.0F);
            // Reset invulnerability frames so mobs grazed right before impact STILL take full explosion blast!
            target.invulnerableTime = 0;
            hurtEntity(sl, owner, target, this.baseDamage * falloff);
            target.igniteForSeconds(10.0F);

            Vec3 push = target.position().subtract(impactPos);
            if (push.lengthSqr() < 1.0E-4) {
                push = new Vec3(0.0, 1.0, 0.0);
            } else {
                push = push.normalize();
            }
            target.setDeltaMovement(target.getDeltaMovement().add(push.x * 0.95 * falloff, 0.45 * falloff, push.z * 0.95 * falloff));
            target.hurtMarked = true;
        }

        // 2. Ignite the surrounding terrain in a blazing ring (real fire blocks hugging ground elevation!)
        igniteSurroundingArea(sl, impactPos);

        // 3. Layered Explosion Sounds + Camera Shake + Shockwave Rings + Flame Plume Burst
        sl.playSound(null, impactPos.x, impactPos.y, impactPos.z,
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.65F, 0.92F);
        sl.playSound(null, impactPos.x, impactPos.y, impactPos.z,
                SoundEvents.DRAGON_FIREBALL_EXPLODE, SoundSource.PLAYERS, 1.45F, 1.15F);
        sl.playSound(null, impactPos.x, impactPos.y, impactPos.z,
                SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.25F, 0.78F);

        ModNetworking.sendShakeNearby(sl, impactPos, 28.0, 1.15F, 16);

        // Expanding fiery shockwave blast rings (no magic circles!)
        ShockwaveRingEntity.spawn(sl, impactPos.add(0.0, 0.15, 0.0), 7.2F, 0xFF6A1A, 16);
        ShockwaveRingEntity.spawn(sl, impactPos.add(0.0, 0.35, 0.0), 4.8F, 0xFFE066, 12);

        // Dramatic explosion + upward flame eruption particles
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, impactPos.x, impactPos.y + 0.5, impactPos.z, 2, 0.6, 0.4, 0.6, 0.0);
        sl.sendParticles(ParticleTypes.FLAME, impactPos.x, impactPos.y + 0.6, impactPos.z, 65, 1.8, 1.2, 1.8, 0.22);
        sl.sendParticles(ParticleTypes.SMALL_FLAME, impactPos.x, impactPos.y + 0.8, impactPos.z, 45, 2.2, 1.4, 2.2, 0.16);
    }

    private void igniteSurroundingArea(ServerLevel sl, Vec3 center) {
        BlockPos origin = BlockPos.containing(center);
        for (int dx = -FIRE_SPREAD_RADIUS; dx <= FIRE_SPREAD_RADIUS; dx++) {
            for (int dz = -FIRE_SPREAD_RADIUS; dz <= FIRE_SPREAD_RADIUS; dz++) {
                double distSq = dx * dx + dz * dz;
                if (distSq > FIRE_SPREAD_RADIUS * FIRE_SPREAD_RADIUS + 1.5) {
                    continue;
                }
                double dist = Math.sqrt(distSq);
                // Denser flames near center, natural scattered blaze around outer perimeter
                float chance = dist < 2.2 ? 0.72F : (dist < 3.8 ? 0.48F : 0.30F);
                if (this.random.nextFloat() > chance) {
                    continue;
                }

                // Find ground surface within ±3 blocks vertically so fire hugs hills/slopes cleanly
                for (int dy = 3; dy >= -3; dy--) {
                    BlockPos firePos = origin.offset(dx, dy, dz);
                    BlockPos belowPos = firePos.below();
                    BlockState state = sl.getBlockState(firePos);
                    BlockState below = sl.getBlockState(belowPos);
                    if ((state.isAir() || state.canBeReplaced()) && !state.liquid()
                            && below.isFaceSturdy(sl, belowPos, Direction.UP)
                            && BaseFireBlock.canBePlacedAt(sl, firePos, Direction.UP)) {
                        sl.setBlock(firePos, BaseFireBlock.getState(sl, firePos), 11);
                        break;
                    }
                }
            }
        }
    }

    private void tickScorchedField(ServerLevel sl, @Nullable Entity owner) {
        int detAge = this.tickCount - getDetonateTick();
        if (detAge >= LINGER_BURN_TICKS) {
            this.discard();
            return;
        }
        // Scorch enemies standing inside the burning area every 10 ticks (0.5s)
        if (detAge > 0 && detAge % 10 == 0) {
            AABB scorchBox = new AABB(this.position(), this.position()).inflate(FIRE_SPREAD_RADIUS, 2.5, FIRE_SPREAD_RADIUS);
            for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, scorchBox, e -> isValidVictim(owner, e))) {
                target.invulnerableTime = 0;
                hurtEntity(sl, owner, target, 6.0F);
                target.igniteForSeconds(5.0F);
            }
        }
    }

    private static void hurtEntity(ServerLevel sl, @Nullable Entity owner, LivingEntity target, float amount) {
        if (owner instanceof Player player) {
            target.hurt(sl.damageSources().playerAttack(player), amount);
        } else if (owner instanceof LivingEntity living) {
            target.hurt(sl.damageSources().mobAttack(living), amount);
        } else {
            target.hurt(sl.damageSources().onFire(), amount);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
