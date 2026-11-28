package com.abyssalrpg.entity.mythic.cinder;

import com.abyssalrpg.entity.mythic.CinderDragonBossEntity;
import com.abyssalrpg.network.CinderDragonVfxPayload;
import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.registry.ModEntities;
import com.abyssalrpg.registry.ModSounds;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Đạn Tia Lửa (Eternal Flare Streak) cho kỹ năng "Diệt Long Tinh Quang Trận" (Phase 2 — Hỏa Long Vô Form):
 * - Phóng ra từ 7 vòng phép thuật 2D kiểu Fairy Tail lơ lửng trên không.
 * - Bay thẳng theo vector vận tốc với hạt `FLAME` & `LAVA` thưa thớt (tuyệt đối không khói đen `SMOKE`).
 * - Khi va chạm (`onHitBlock` / `onHitEntity`): gây sát thương lửa bán kính 3.5 blocks + đốt cháy 5 giây,
 *   bung vòng phép 2D & sóng xung kích đỏ cam, đồng thời đặt ngẫu nhiên 4–7 block lửa (`Blocks.FIRE`)
 *   trong bán kính 2.5 blocks quanh điểm chạm (tự dập sạch sau 6 giây).
 */
public class EternalFlareStreakEntity extends Projectile {
    public static final float FLIGHT_SPEED = 2.15f;
    public static final float IMPACT_RADIUS = 3.5f;
    public static final int IGNITE_SECONDS = 5;
    public static final int GROUND_FIRE_DURATION_TICKS = 120; // 6 giây

    private static final EntityDataAccessor<Float> DATA_DIR_X =
            SynchedEntityData.defineId(EternalFlareStreakEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_Y =
            SynchedEntityData.defineId(EternalFlareStreakEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_Z =
            SynchedEntityData.defineId(EternalFlareStreakEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_ENRAGED =
            SynchedEntityData.defineId(EternalFlareStreakEntity.class, EntityDataSerializers.BOOLEAN);

    private float impactDamage = 22.0f;
    private boolean exploded = false;

    public EternalFlareStreakEntity(EntityType<? extends Projectile> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static EternalFlareStreakEntity spawn(ServerLevel level, @Nullable CinderDragonBossEntity owner,
                                                 Vec3 originSky, Vec3 targetGround,
                                                 float damage, boolean enraged) {
        EternalFlareStreakEntity streak = new EternalFlareStreakEntity(ModEntities.ETERNAL_FLARE_STREAK, level);
        Vec3 diff = targetGround.subtract(originSky);
        Vec3 dir = diff.lengthSqr() > 1e-4 ? diff.normalize() : new Vec3(0.0, -1.0, 0.0);

        streak.setOwner(owner);
        streak.setPos(originSky.x, originSky.y, originSky.z);
        streak.setDeltaMovement(dir.scale(FLIGHT_SPEED));
        streak.entityData.set(DATA_DIR_X, (float) dir.x);
        streak.entityData.set(DATA_DIR_Y, (float) dir.y);
        streak.entityData.set(DATA_DIR_Z, (float) dir.z);
        streak.entityData.set(DATA_ENRAGED, enraged);
        streak.impactDamage = damage;
        streak.updateRotationFromDir(dir);
        level.addFreshEntity(streak);
        return streak;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_DIR_X, 0.0f);
        builder.define(DATA_DIR_Y, -1.0f);
        builder.define(DATA_DIR_Z, 0.0f);
        builder.define(DATA_ENRAGED, true);
    }

    public Vec3 getFlightDirection() {
        Vec3 synced = new Vec3(
                this.entityData.get(DATA_DIR_X),
                this.entityData.get(DATA_DIR_Y),
                this.entityData.get(DATA_DIR_Z));
        if (synced.lengthSqr() > 1e-4) {
            return synced.normalize();
        }
        Vec3 vel = this.getDeltaMovement();
        return vel.lengthSqr() > 1e-4 ? vel.normalize() : new Vec3(0.0, -1.0, 0.0);
    }

    public boolean isEnraged() {
        return this.entityData.get(DATA_ENRAGED);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 144.0 * 144.0;
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        if (!super.canHitEntity(target)) return false;
        Entity owner = this.getOwner();
        if (target == owner) return false;
        if (target instanceof CinderDragonBossEntity || target instanceof CinderDragonHitboxPartEntity) return false;
        if (target instanceof EternalFlareStreakEntity) return false;
        if (target instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
        return true;
    }

    private void updateRotationFromDir(Vec3 dir) {
        double horiz = Math.hypot(dir.x, dir.z);
        this.setYRot((float) (Mth.atan2(dir.x, dir.z) * Mth.RAD_TO_DEG));
        this.setXRot((float) (Mth.atan2(dir.y, horiz) * Mth.RAD_TO_DEG));
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 dir = getFlightDirection();
        Vec3 vel = dir.scale(FLIGHT_SPEED);
        this.setDeltaMovement(vel);

        if (this.level().isClientSide) {
            Vec3 next = this.position().add(vel);
            this.setPos(next.x, next.y, next.z);
            return;
        }

        if (this.exploded || this.tickCount > 60) {
            this.discard();
            return;
        }

        ServerLevel sl = (ServerLevel) this.level();
        HitResult hitResult = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hitResult.getType() != HitResult.Type.MISS) {
            this.onHit(hitResult);
            return;
        }

        Vec3 next = this.position().add(vel);
        this.setPos(next.x, next.y, next.z);

        // Hạt lửa thưa thớt dọc đường bay (`FLAME` & `LAVA`, TUYỆT ĐỐI KHÔNG khói đen `SMOKE`!)
        Vec3 trailPos = next.subtract(dir.scale(1.15));
        sl.sendParticles(ParticleTypes.FLAME, trailPos.x, trailPos.y, trailPos.z,
                2, 0.16, 0.16, 0.16, 0.025);
        if (this.tickCount % 2 == 0) {
            sl.sendParticles(ParticleTypes.LAVA, trailPos.x, trailPos.y, trailPos.z,
                    1, 0.12, 0.12, 0.12, 0.02);
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!this.level().isClientSide && this.level() instanceof ServerLevel sl) {
            explodeFlare(sl, result.getLocation(), result.getEntity());
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (!this.level().isClientSide && this.level() instanceof ServerLevel sl) {
            explodeFlare(sl, result.getLocation(), null);
        }
    }

    private void explodeFlare(ServerLevel level, Vec3 impactPos, @Nullable Entity directEntity) {
        if (this.exploded) return;
        this.exploded = true;

        Entity owner = this.getOwner();
        LivingEntity livingOwner = owner instanceof LivingEntity le ? le : null;
        CinderDragonBossEntity dragonOwner = owner instanceof CinderDragonBossEntity cd ? cd : null;

        // 1. Gây sát thương lửa bán kính 3.5 blocks lan toàn bộ mục tiêu & đốt cháy trong 5 giây!
        double r = IMPACT_RADIUS;
        AABB box = new AABB(
                impactPos.x - r, impactPos.y - 2.2, impactPos.z - r,
                impactPos.x + r, impactPos.y + 3.8, impactPos.z + r);
        for (LivingEntity p : level.getEntitiesOfClass(LivingEntity.class, box,
                e -> com.abyssalrpg.entity.AbstractAbyssalBoss.isValidProjectileVictim(owner, e))) {
            if (p.position().add(0.0, 0.9, 0.0).distanceTo(impactPos) <= r + 0.5 || p == directEntity) {
                com.abyssalrpg.combat.KatanaCombatHandler.runUnparryableMagic(() ->
                        p.hurt(livingOwner != null
                                ? level.damageSources().mobAttack(livingOwner)
                                : level.damageSources().onFire(), this.impactDamage));
                p.igniteForSeconds(IGNITE_SECONDS);
                Vec3 away = p.position().subtract(impactPos);
                double h = Math.max(0.1, Math.hypot(away.x, away.z));
                p.setDeltaMovement(p.getDeltaMovement().add((away.x / h) * 0.65, 0.36, (away.z / h) * 0.65));
                p.hurtMarked = true;
            }
        }

        // 2. Âm thanh va chạm & hạt lửa tối giản (0 khói đen!) + vòng phép 2D & sóng đỏ cam tại điểm chạm đất
        level.playSound(null, impactPos.x, impactPos.y, impactPos.z,
                ModSounds.CINDER_SLAM, SoundSource.HOSTILE, 2.0f, 1.08f);
        level.playSound(null, impactPos.x, impactPos.y, impactPos.z,
                SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 1.5f, 0.90f);
        level.sendParticles(ParticleTypes.FLAME, impactPos.x, impactPos.y + 0.25, impactPos.z,
                10, 0.95, 0.35, 0.95, 0.08);
        level.sendParticles(ParticleTypes.LAVA, impactPos.x, impactPos.y + 0.30, impactPos.z,
                5, 0.70, 0.25, 0.70, 0.06);
        ModNetworking.sendCinderDragonVfxNearby(level, CinderDragonVfxPayload.KIND_STARFALL_IMPACT,
                impactPos, Vec3.ZERO, IMPACT_RADIUS, isEnraged());

        // 3. Tạo vết cháy thực tế: quét bán kính 2.5 blocks, đặt ngẫu nhiên 4–7 block `Blocks.FIRE` (tự dập sau 6 giây!)
        igniteGroundFireCluster(level, BlockPos.containing(impactPos), dragonOwner);
        this.discard();
    }

    private void igniteGroundFireCluster(ServerLevel level, BlockPos center, @Nullable CinderDragonBossEntity dragonOwner) {
        List<BlockPos> candidates = new ArrayList<>();
        BlockState fireState = Blocks.FIRE.defaultBlockState();

        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx * dx + dz * dz > 6.25) continue; // bán kính 2.5 blocks
                for (int dy = 2; dy >= -1; dy--) {
                    BlockPos pos = center.offset(dx, dy, dz);
                    BlockPos belowPos = pos.below();
                    if (!level.isInWorldBounds(pos) || !level.isInWorldBounds(belowPos)) continue;
                    if (!level.isEmptyBlock(pos)) continue;
                    BlockState belowState = level.getBlockState(belowPos);
                    if (belowState.isFaceSturdy(level, belowPos, Direction.UP) && fireState.canSurvive(level, pos)) {
                        candidates.add(pos);
                        break;
                    }
                }
            }
        }

        if (candidates.isEmpty()) return;
        Collections.shuffle(candidates);
        int targetCount = Math.min(candidates.size(), 4 + this.random.nextInt(4)); // ngẫu nhiên 4 đến 7 block lửa
        for (int i = 0; i < targetCount; i++) {
            BlockPos firePos = candidates.get(i);
            if (dragonOwner != null && dragonOwner.isAlive()) {
                dragonOwner.igniteTemporaryGroundFire(level, firePos, GROUND_FIRE_DURATION_TICKS);
            } else if (level.isEmptyBlock(firePos) && fireState.canSurvive(level, firePos)) {
                level.setBlock(firePos, fireState, Block.UPDATE_ALL);
            }
        }
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
    }
}
