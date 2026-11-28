package com.abyssalrpg.entity.vfx;

import com.abyssalrpg.network.ModNetworking;
import com.abyssalrpg.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Vòng Ma Pháp Trận 2D kiểu Fairy Tail (2 tầng xoay ngược chiều nhau):
 * - Chế độ Triệu Hồi Boss (`spawnSummonCircle`, `isSummonMode() == true`): ma pháp trận 2D phẳng sắc nét
 *   dưới chân boss kèm tầng vòng trong nâng nhẹ theo thân boss khi trồi lên, không gây sát thương, không cột khói.
 * - Chế độ Chiến Đấu (`spawn`): ma pháp trận 2D cảnh báo chiêu boss rồi bùng nổ năng lượng.
 */
public class MagicCircleEntity extends Entity {
    private static final EntityDataAccessor<Float> DATA_RADIUS = SynchedEntityData.defineId(MagicCircleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_COLOR = SynchedEntityData.defineId(MagicCircleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CHARGE_TICKS = SynchedEntityData.defineId(MagicCircleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_ERUPTED = SynchedEntityData.defineId(MagicCircleEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SUMMON_MODE = SynchedEntityData.defineId(MagicCircleEntity.class, EntityDataSerializers.BOOLEAN);

    private float damage = 14.0f;
    private boolean applyWither = false;
    private UUID ownerUuid;
    private int eruptedTicks = 0;

    public MagicCircleEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static MagicCircleEntity spawn(ServerLevel level, LivingEntity owner, Vec3 pos, float radius,
                                          int chargeTicks, int rgbColor, float damage, boolean lightning, boolean wither) {
        MagicCircleEntity e = new MagicCircleEntity(ModEntities.MAGIC_CIRCLE, level);
        e.setPos(pos.x, pos.y + 0.04, pos.z);
        e.entityData.set(DATA_RADIUS, radius);
        e.entityData.set(DATA_COLOR, rgbColor);
        e.entityData.set(DATA_CHARGE_TICKS, Math.max(1, chargeTicks));
        e.entityData.set(DATA_SUMMON_MODE, false);
        e.damage = damage;
        e.applyWither = wither;
        e.ownerUuid = owner != null ? owner.getUUID() : null;
        level.addFreshEntity(e);
        return e;
    }

    /** Triệu hồi Đại Ma Pháp Trận 2D kiểu Fairy Tail thuần thẩm mỹ khi Boss xuất hiện! */
    public static MagicCircleEntity spawnSummonCircle(ServerLevel level, LivingEntity owner, Vec3 pos, float radius,
                                                      int chargeTicks, int rgbColor) {
        MagicCircleEntity e = new MagicCircleEntity(ModEntities.MAGIC_CIRCLE, level);
        e.setPos(pos.x, pos.y + 0.03, pos.z);
        e.entityData.set(DATA_RADIUS, radius);
        e.entityData.set(DATA_COLOR, rgbColor);
        e.entityData.set(DATA_CHARGE_TICKS, Math.max(1, chargeTicks));
        e.entityData.set(DATA_SUMMON_MODE, true);
        e.damage = 0.0f;
        e.applyWither = false;
        e.ownerUuid = owner != null ? owner.getUUID() : null;
        level.addFreshEntity(e);
        return e;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_RADIUS, 3.5f);
        builder.define(DATA_COLOR, 0xFF2E63);
        builder.define(DATA_CHARGE_TICKS, 22);
        builder.define(DATA_ERUPTED, false);
        builder.define(DATA_SUMMON_MODE, false);
    }

    public float getRadius() { return entityData.get(DATA_RADIUS); }
    public int getColor() { return entityData.get(DATA_COLOR); }
    public int getChargeTicks() { return entityData.get(DATA_CHARGE_TICKS); }
    public boolean isErupted() { return entityData.get(DATA_ERUPTED); }
    public boolean isSummonMode() { return entityData.get(DATA_SUMMON_MODE); }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) return;

        ServerLevel serverLevel = (ServerLevel) this.level();
        int charge = getChargeTicks();
        if (!isErupted()) {
            if (this.tickCount >= charge) {
                detonate(serverLevel);
            }
        } else {
            eruptedTicks++;
            int fadeDuration = isSummonMode() ? 20 : 14;
            if (eruptedTicks >= fadeDuration) {
                this.discard();
            }
        }
    }

    private void detonate(ServerLevel level) {
        this.entityData.set(DATA_ERUPTED, true);

        // Chế độ Triệu Hồi Boss: chỉ lóe sáng & giãn nhẹ vòng phép Fairy Tail rồi tan biến gọn gàng!
        if (isSummonMode()) {
            return;
        }

        float r = getRadius();
        level.playSound(null, this.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 1.2f, 1.15f);
        ModNetworking.sendShakeNearby(level, this.position(), 26.0, 1.3f, 8);

        ShockwaveRingEntity.spawn(level, this.position(), r * 1.45f, getColor(), 12);
        level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 1.0, this.getZ(), 24, r * 0.4, 2.5, r * 0.4, 0.08);

        if (damage <= 0.01f) {
            return;
        }

        Entity owner = ownerUuid != null ? level.getEntity(ownerUuid) : null;
        AABB box = new AABB(this.getX() - r, this.getY() - 1.5, this.getZ() - r,
                this.getX() + r, this.getY() + 8.0, this.getZ() + r);
        for (LivingEntity p : level.getEntitiesOfClass(LivingEntity.class, box,
                e -> com.abyssalrpg.entity.AbstractAbyssalBoss.isValidProjectileVictim(owner, e))) {
            if (Math.hypot(p.getX() - this.getX(), p.getZ() - this.getZ()) <= r + 0.4) {
                com.abyssalrpg.combat.KatanaCombatHandler.runUnparryableMagic(() ->
                        p.hurt(owner instanceof LivingEntity l ? level.damageSources().mobAttack(l) : level.damageSources().magic(), damage));
                p.setDeltaMovement(p.getDeltaMovement().add(0, 0.55, 0));
                p.hurtMarked = true;
                if (applyWither) {
                    p.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1));
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
                }
            }
        }
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
