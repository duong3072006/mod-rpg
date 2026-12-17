package com.abyssalrpg.entity.mythic.wezaemon;

import com.abyssalrpg.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Tracking Micro-Missile fired from Kirin Warhorse's hidden dorsal missile pods.
 * Smoothly homes onto its locked target, emits steam/spark trails, and detonates with non-griefing concussive AoE.
 */
public final class KirinMissileEntity extends Entity {
    private static final int MAX_LIFE_TICKS = 76;
    private static final double SPEED = 0.72;
    private static final double HOMING_TURN = 0.14;

    private Vec3 velocity = Vec3.ZERO;
    private float damage = 9.0F;
    @Nullable
    private UUID ownerUuid;
    @Nullable
    private UUID targetUuid;

    public KirinMissileEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static KirinMissileEntity spawn(ServerLevel level, LivingEntity owner, @Nullable LivingEntity target,
                                           Vec3 origin, Vec3 initialDir, float damage) {
        KirinMissileEntity m = new KirinMissileEntity(ModEntities.KIRIN_MISSILE, level);
        m.setPos(origin.x, origin.y, origin.z);
        Vec3 dir = initialDir.lengthSqr() > 1e-4 ? initialDir.normalize() : new Vec3(0.0, 0.5, 1.0).normalize();
        m.velocity = dir.scale(SPEED);
        m.setDeltaMovement(m.velocity);
        m.damage = damage;
        m.ownerUuid = owner != null ? owner.getUUID() : null;
        m.targetUuid = target != null ? target.getUUID() : null;
        level.addFreshEntity(m);
        return m;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public boolean shouldRenderAtSqrDistance(double dist) {
        return dist < 96.0 * 96.0;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            Vec3 dm = this.getDeltaMovement();
            this.setPos(this.getX() + dm.x, this.getY() + dm.y, this.getZ() + dm.z);
            this.level().addParticle(ParticleTypes.CLOUD, this.getX(), this.getY(), this.getZ(), 0.0, 0.01, 0.0);
            if ((this.tickCount & 1) == 0) {
                this.level().addParticle(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY(), this.getZ(), 0.0, 0.02, 0.0);
            }
            return;
        }

        ServerLevel sl = (ServerLevel) this.level();
        Entity owner = this.ownerUuid != null ? sl.getEntity(this.ownerUuid) : null;
        Entity target = this.targetUuid != null ? sl.getEntity(this.targetUuid) : null;

        // Smooth homing turn after brief 6-tick upward launch arc
        if (this.tickCount >= 6 && target instanceof LivingEntity living && living.isAlive()) {
            Vec3 desired = living.position().add(0.0, living.getBbHeight() * 0.5, 0.0)
                    .subtract(this.position());
            if (desired.lengthSqr() > 1e-4) {
                Vec3 curDir = this.velocity.lengthSqr() > 1e-4 ? this.velocity.normalize() : desired.normalize();
                Vec3 nextDir = curDir.lerp(desired.normalize(), HOMING_TURN).normalize();
                this.velocity = nextDir.scale(SPEED);
            }
        }

        this.setDeltaMovement(this.velocity);
        Vec3 next = this.position().add(this.velocity);
        this.setPos(next.x, next.y, next.z);
        this.hasImpulse = true;

        // Check entity collision
        AABB hitBox = this.getBoundingBox().inflate(0.55);
        List<LivingEntity> hits = sl.getEntitiesOfClass(LivingEntity.class, hitBox,
                e -> e.isAlive() && e != owner && !e.isAlliedTo(owner)
                        && !(e instanceof com.abyssalrpg.entity.mythic.WezaemonBossEntity)
                        && !(e instanceof com.abyssalrpg.entity.mythic.KirinGolemEntity));
        if (!hits.isEmpty()) {
            detonate(sl, owner);
            return;
        }

        // Check solid block impact
        BlockPos bp = BlockPos.containing(next.x, next.y, next.z);
        if (this.tickCount >= 6 && !sl.getBlockState(bp).getCollisionShape(sl, bp).isEmpty()) {
            detonate(sl, owner);
            return;
        }

        if (this.tickCount >= MAX_LIFE_TICKS) {
            detonate(sl, owner);
        }
    }

    private void detonate(ServerLevel sl, @Nullable Entity owner) {
        AABB blast = this.getBoundingBox().inflate(2.2);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, blast,
                ent -> ent.isAlive() && ent != owner && !ent.isAlliedTo(owner)
                        && !(ent instanceof com.abyssalrpg.entity.mythic.WezaemonBossEntity)
                        && !(ent instanceof com.abyssalrpg.entity.mythic.KirinGolemEntity))) {
            e.hurt(owner instanceof LivingEntity lo ? sl.damageSources().mobAttack(lo) : sl.damageSources().explosion(null), this.damage);
            Vec3 kb = e.position().subtract(this.position());
            if (kb.lengthSqr() > 1e-4) {
                Vec3 n = kb.normalize();
                e.push(n.x * 0.45, 0.25, n.z * 0.45);
                e.hurtMarked = true;
            }
        }
        sl.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY(), this.getZ(), 1, 0.1, 0.1, 0.1, 0.0);
        sl.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY(), this.getZ(), 6, 0.35, 0.25, 0.35, 0.04);
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY(), this.getZ(), 10, 0.4, 0.4, 0.4, 0.12);
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.75F, 1.35F);
        this.discard();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.damage = tag.getFloat("Damage");
        if (tag.hasUUID("Owner")) this.ownerUuid = tag.getUUID("Owner");
        if (tag.hasUUID("Target")) this.targetUuid = tag.getUUID("Target");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("Damage", this.damage);
        if (this.ownerUuid != null) tag.putUUID("Owner", this.ownerUuid);
        if (this.targetUuid != null) tag.putUUID("Target", this.targetUuid);
    }
}
