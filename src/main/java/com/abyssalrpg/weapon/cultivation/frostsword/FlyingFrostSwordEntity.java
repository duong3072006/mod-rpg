package com.abyssalrpg.weapon.cultivation.frostsword;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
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

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * **Ngự Kiếm Công Kích (`FlyingFrostSwordEntity`)** — 3-Hit Zero-Snap Telekinetic Flying Sword:
 *  1. **Phi Kiếm Khai Phong:** Quadratic Bezier horizontal sweep around target (`100%` sword damage + 3D ice crescent).
 *  2. **Hồi Kiếm Toàn Phong:** Mid-air brake -> `180°` diagonal reverse slash + `8-tick` high-speed orbital whirlwind (`45% x 2`).
 *  3. **Hàn Băng Xuyên Tâm:** Pull back `2.0b` -> `5-tick` rune charge & seal ring -> hyper-speed pierce (`150%` + Slowness I `2.5s`) -> smooth curved recall!
 * Never breaks blocks and never deletes or mutates the owner's original ItemStack!
 */
public final class FlyingFrostSwordEntity extends Entity implements GeoEntity {
    public static final int STATE_HIT1_ARC = 0;
    public static final int STATE_HOVER_CHAIN = 1;
    public static final int STATE_HIT2_REV_SLASH = 2;
    public static final int STATE_HIT2_WHIRLWIND = 3;
    public static final int STATE_HIT3_PULLBACK = 4;
    public static final int STATE_HIT3_PIERCE = 5;
    public static final int STATE_RETURNING = 6;

    public static final int HIT1_TICKS = 14;         // 0.70s — crisp, readable Bezier sweep
    public static final int CHAIN_WINDOW_TICKS = 28; // 1.40s smooth combo window
    public static final int HIT2_SLASH_TICKS = 10;   // 0.50s — clear mid-air brake & diagonal slash
    public static final int HIT2_WHIRL_TICKS = 13;   // 0.65s — readable orbital whirlwind
    public static final int HIT3_CHARGE_TICKS = 8;   // 0.40s — dramatic rune-glow pullback
    public static final int HIT3_PIERCE_TICKS = 11;  // 0.55s — weighted high-impact pierce
    public static final int RETURN_TICKS = 12;       // 0.60s — graceful curved recall

    private static final EntityDataAccessor<Integer> DATA_OWNER_ID =
            SynchedEntityData.defineId(FlyingFrostSwordEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_COMBO_STEP =
            SynchedEntityData.defineId(FlyingFrostSwordEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STATE =
            SynchedEntityData.defineId(FlyingFrostSwordEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_PHANTOM =
            SynchedEntityData.defineId(FlyingFrostSwordEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_RUNE_GLOW =
            SynchedEntityData.defineId(FlyingFrostSwordEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_X =
            SynchedEntityData.defineId(FlyingFrostSwordEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_Y =
            SynchedEntityData.defineId(FlyingFrostSwordEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_Z =
            SynchedEntityData.defineId(FlyingFrostSwordEntity.class, EntityDataSerializers.FLOAT);

    /** Pure client trail hook set by FrostSwordClientInit (zero client class leak in main!). */
    @FunctionalInterface
    public interface ClientTrailHook {
        void recordPoint(int entityId, double x, double y, double z, float dx, float dy, float dz, boolean phantom);
    }

    public static @Nullable ClientTrailHook clientTrailHook;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private @Nullable UUID ownerUuid;
    private int lockedTargetId = -1;
    private int stateTicks = 0;

    private Vec3 bezierP0 = Vec3.ZERO;
    private Vec3 bezierP1 = Vec3.ZERO;
    private Vec3 bezierP2 = Vec3.ZERO;
    private Vec3 anchorTargetPos = Vec3.ZERO;
    private final Set<Integer> hitIdsThisPhase = new HashSet<>();

    // Previous tick blade direction for sub-tick smooth interpolation on client
    private float prevDirX = 0.0F, prevDirY = 0.0F, prevDirZ = 1.0F;

    public FlyingFrostSwordEntity(EntityType<? extends FlyingFrostSwordEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void initForHit1(ServerPlayer owner, @Nullable LivingEntity target, Vec3 aimPoint, boolean phantom) {
        this.ownerUuid = owner.getUUID();
        this.entityData.set(DATA_OWNER_ID, owner.getId());
        this.entityData.set(DATA_PHANTOM, phantom);
        this.lockedTargetId = target != null ? target.getId() : -1;
        this.anchorTargetPos = target != null
                ? target.position().add(0.0, target.getBbHeight() * 0.62, 0.0)
                : aimPoint;

        Vec3 startPos = getOwnerHandPos(owner);
        this.setPos(startPos.x, startPos.y, startPos.z);
        this.xo = startPos.x;
        this.yo = startPos.y;
        this.zo = startPos.z;

        setupHit1Bezier(owner, startPos, this.anchorTargetPos);
        this.entityData.set(DATA_COMBO_STEP, 1);
        this.entityData.set(DATA_STATE, STATE_HIT1_ARC);
        this.entityData.set(DATA_RUNE_GLOW, 0.45F);
        this.stateTicks = 0;
        this.hitIdsThisPhase.clear();
    }

    public boolean canChainNextCombo() {
        int st = getSwordState();
        int step = getComboStep();
        if (step >= 3 || st == STATE_RETURNING || st == STATE_HIT3_PULLBACK || st == STATE_HIT3_PIERCE) {
            return false;
        }
        return st == STATE_HOVER_CHAIN
                || (st == STATE_HIT1_ARC && stateTicks >= 9)
                || (st == STATE_HIT2_WHIRLWIND && stateTicks >= 7);
    }

    /** Zero-Snap transition straight from current mid-air position into Hit 2 or Hit 3! */
    public void chainNextCombo(ServerPlayer owner, @Nullable LivingEntity newTarget, Vec3 aimPoint) {
        int curStep = getComboStep();
        if (newTarget != null && newTarget.isAlive()) {
            this.lockedTargetId = newTarget.getId();
            this.anchorTargetPos = newTarget.position().add(0.0, newTarget.getBbHeight() * 0.62, 0.0);
        } else {
            LivingEntity existing = resolveTarget();
            if (existing != null) {
                this.anchorTargetPos = existing.position().add(0.0, existing.getBbHeight() * 0.62, 0.0);
            } else {
                this.anchorTargetPos = aimPoint;
            }
        }

        Vec3 curPos = this.position();
        this.hitIdsThisPhase.clear();
        this.stateTicks = 0;

        if (curStep == 1) {
            // HIT 2: Hồi Kiếm Toàn Phong — instant mid-air 180° brake & diagonal downward cross-slash!
            Vec3 toTarget = this.anchorTargetPos.subtract(curPos);
            Vec3 flatDir = new Vec3(toTarget.x, 0.0, toTarget.z);
            flatDir = flatDir.lengthSqr() < 1e-4 ? owner.getLookAngle() : flatDir.normalize();
            Vec3 right = flatDir.cross(new Vec3(0.0, 1.0, 0.0));
            right = right.lengthSqr() < 1e-4 ? new Vec3(1.0, 0.0, 0.0) : right.normalize();

            this.bezierP0 = curPos;
            this.bezierP1 = this.anchorTargetPos.add(right.scale(-2.2)).add(0.0, 1.9, 0.0);
            this.bezierP2 = this.anchorTargetPos.add(right.scale(1.8)).add(0.0, -0.55, 0.0);

            this.entityData.set(DATA_COMBO_STEP, 2);
            this.entityData.set(DATA_STATE, STATE_HIT2_REV_SLASH);
            this.entityData.set(DATA_RUNE_GLOW, 0.70F);
            owner.serverLevel().playSound(null, curPos.x, curPos.y, curPos.z,
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 1.55F);
        } else if (curStep == 2) {
            // HIT 3: Hàn Băng Xuyên Tâm — pull back 2.0b in front of target, charge 5 ticks, then hyper-pierce!
            Vec3 fromOwner = this.anchorTargetPos.subtract(owner.getEyePosition());
            Vec3 flat = new Vec3(fromOwner.x, 0.0, fromOwner.z);
            flat = flat.lengthSqr() < 1e-4 ? owner.getLookAngle() : flat.normalize();
            this.bezierP0 = curPos;
            this.bezierP2 = this.anchorTargetPos.subtract(flat.scale(2.15)).add(0.0, 0.15, 0.0);
            this.bezierP1 = this.bezierP0.lerp(this.bezierP2, 0.5).add(0.0, 0.65, 0.0);

            this.entityData.set(DATA_COMBO_STEP, 3);
            this.entityData.set(DATA_STATE, STATE_HIT3_PULLBACK);
            this.entityData.set(DATA_RUNE_GLOW, 1.0F);
            owner.serverLevel().playSound(null, this.bezierP2.x, this.bezierP2.y, this.bezierP2.z,
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2F, 1.65F);

            // Spawn small Frost Seal Charge Ring right in front of blade tip!
            float yawDeg = (float) (Mth.atan2(-flat.x, flat.z) * Mth.RAD_TO_DEG);
            float pitchDeg = (float) (-Math.asin(Mth.clamp(flat.y, -1.0, 1.0)) * Mth.RAD_TO_DEG);
            FrostSwordNetwork.broadcastVfx(owner.serverLevel(), this.bezierP2.x, this.bezierP2.y, this.bezierP2.z,
                    new FrostSwordVfxS2CPayload(FrostSwordVfxS2CPayload.VFX_PIERCE_CHARGE_RING, owner.getId(),
                            this.bezierP2.x + flat.x * 0.7, this.bezierP2.y + flat.y * 0.7, this.bezierP2.z + flat.z * 0.7,
                            yawDeg, pitchDeg, 0.0F, 1.35F));
        }
    }

    private void setupHit1Bezier(ServerPlayer owner, Vec3 startPos, Vec3 targetPos) {
        Vec3 forward = targetPos.subtract(startPos);
        double dist = Math.max(2.0, forward.length());
        Vec3 dir = forward.scale(1.0 / dist);
        Vec3 right = dir.cross(new Vec3(0.0, 1.0, 0.0));
        right = right.lengthSqr() < 1e-4 ? new Vec3(1.0, 0.0, 0.0) : right.normalize();

        double arcOut = Mth.clamp(dist * 0.42, 2.6, 5.2);
        this.bezierP0 = startPos;
        this.bezierP1 = startPos.lerp(targetPos, 0.48).add(right.scale(arcOut)).add(0.0, 0.35, 0.0);
        this.bezierP2 = targetPos.add(right.scale(-2.1)).add(dir.scale(1.1));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_OWNER_ID, -1);
        builder.define(DATA_COMBO_STEP, 1);
        builder.define(DATA_STATE, STATE_HIT1_ARC);
        builder.define(DATA_PHANTOM, false);
        builder.define(DATA_RUNE_GLOW, 0.5F);
        builder.define(DATA_DIR_X, 0.0F);
        builder.define(DATA_DIR_Y, 0.0F);
        builder.define(DATA_DIR_Z, 1.0F);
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
            if (clientTrailHook != null) {
                clientTrailHook.recordPoint(this.getId(), this.getX(), this.getY(), this.getZ(),
                        getDirX(), getDirY(), getDirZ(), isPhantom());
            }
            // Lightweight distance-LOD frost particles on client
            if ((this.tickCount & 1) == 0 && this.random.nextFloat() < 0.7F) {
                this.level().addParticle(ParticleTypes.SNOWFLAKE,
                        this.getX() + (this.random.nextDouble() - 0.5) * 0.25,
                        this.getY() + (this.random.nextDouble() - 0.5) * 0.25,
                        this.getZ() + (this.random.nextDouble() - 0.5) * 0.25,
                        0.0, -0.01, 0.0);
            }
            return;
        }

        ServerPlayer owner = resolveOwner();
        if (owner == null || !owner.isAlive() || owner.level() != this.level()
                || (!isPhantom() && !FrostSoulSwordItem.isHoldingFrostSword(owner))) {
            this.discard();
            return;
        }

        // Refresh moving target anchor smoothly
        LivingEntity locked = resolveTarget();
        if (locked != null && locked.isAlive()) {
            this.anchorTargetPos = locked.position().add(0.0, locked.getBbHeight() * 0.58, 0.0);
        }

        int state = getSwordState();
        this.stateTicks++;

        switch (state) {
            case STATE_HIT1_ARC -> tickHit1Arc(owner);
            case STATE_HOVER_CHAIN -> tickHoverChain(owner);
            case STATE_HIT2_REV_SLASH -> tickHit2RevSlash(owner);
            case STATE_HIT2_WHIRLWIND -> tickHit2Whirlwind(owner);
            case STATE_HIT3_PULLBACK -> tickHit3Pullback(owner);
            case STATE_HIT3_PIERCE -> tickHit3Pierce(owner);
            case STATE_RETURNING -> tickReturning(owner);
            default -> this.discard();
        }
    }

    private void tickHit1Arc(ServerPlayer owner) {
        float t = Mth.clamp((float) this.stateTicks / HIT1_TICKS, 0.0F, 1.0F);
        float ease = t * t * (3.0F - 2.0F * t);
        Vec3 pos = evalQuadBezier(this.bezierP0, this.bezierP1, this.bezierP2, ease);
        Vec3 tan = evalQuadBezierTangent(this.bezierP0, this.bezierP1, this.bezierP2, ease);
        moveAndAlign(pos, tan);

        if (this.stateTicks >= 6 && this.stateTicks <= 12) {
            dealSwordDamageInRadius(owner, pos, 2.35, FrostSoulSwordItem.TELEKINETIC_HIT_MULT, false, 0.35F);
        }
        if (this.stateTicks == 9) {
            float yaw = (float) (Mth.atan2(-tan.x, tan.z) * Mth.RAD_TO_DEG);
            FrostSwordNetwork.broadcastVfx(owner.serverLevel(), this.anchorTargetPos.x, this.anchorTargetPos.y, this.anchorTargetPos.z,
                    new FrostSwordVfxS2CPayload(FrostSwordVfxS2CPayload.VFX_SLASH_ARC_HORIZ, owner.getId(),
                            this.anchorTargetPos.x, this.anchorTargetPos.y, this.anchorTargetPos.z,
                            yaw, 0.0F, 12.0F, 2.4F));
        }

        if (this.stateTicks >= HIT1_TICKS) {
            this.stateTicks = 0;
            this.entityData.set(DATA_STATE, STATE_HOVER_CHAIN);
        }
    }

    private void tickHoverChain(ServerPlayer owner) {
        // Poised hovering near target with subtle figure-8 cultivation resonance waiting for Hit 2 / Hit 3!
        double bob = Math.sin(this.tickCount * 0.35) * 0.14;
        Vec3 hoverPos = this.position().add(0.0, bob * 0.25, 0.0);
        Vec3 aim = this.anchorTargetPos.subtract(hoverPos);
        moveAndAlign(hoverPos, aim);

        if (this.stateTicks >= CHAIN_WINDOW_TICKS) {
            beginReturn(owner);
        }
    }

    private void tickHit2RevSlash(ServerPlayer owner) {
        float t = Mth.clamp((float) this.stateTicks / HIT2_SLASH_TICKS, 0.0F, 1.0F);
        float ease = t * t * (3.0F - 2.0F * t);
        Vec3 pos = evalQuadBezier(this.bezierP0, this.bezierP1, this.bezierP2, ease);
        Vec3 tan = evalQuadBezierTangent(this.bezierP0, this.bezierP1, this.bezierP2, ease);
        moveAndAlign(pos, tan);

        if (this.stateTicks >= 4 && this.stateTicks <= 8) {
            dealSwordDamageInRadius(owner, pos, 2.45, FrostSoulSwordItem.TELEKINETIC_HIT_MULT, false, 0.20F);
        }
        if (this.stateTicks == 6) {
            float yaw = (float) (Mth.atan2(-tan.x, tan.z) * Mth.RAD_TO_DEG);
            FrostSwordNetwork.broadcastVfx(owner.serverLevel(), this.anchorTargetPos.x, this.anchorTargetPos.y, this.anchorTargetPos.z,
                    new FrostSwordVfxS2CPayload(FrostSwordVfxS2CPayload.VFX_SLASH_ARC_DIAG, owner.getId(),
                            this.anchorTargetPos.x, this.anchorTargetPos.y, this.anchorTargetPos.z,
                            yaw, -14.0F, -48.0F, 2.35F));
        }

        if (this.stateTicks >= HIT2_SLASH_TICKS) {
            this.stateTicks = 0;
            this.hitIdsThisPhase.clear();
            this.entityData.set(DATA_STATE, STATE_HIT2_WHIRLWIND);
        }
    }

    private void tickHit2Whirlwind(ServerPlayer owner) {
        // Readable 13-tick orbital whirlwind around target delivering 2 crisp hits (0.8x base each), velocity-aligned!
        double angle = (this.stateTicks / (double) HIT2_WHIRL_TICKS) * Math.PI * 3.0;
        double rad = 1.65;
        double ox = Math.cos(angle) * rad;
        double oz = Math.sin(angle) * rad;
        double oy = Math.sin(angle * 2.0) * 0.35;
        Vec3 pos = this.anchorTargetPos.add(ox, oy, oz);
        Vec3 velTangent = new Vec3(-Math.sin(angle), Math.cos(angle * 2.0) * 0.25, Math.cos(angle));
        moveAndAlign(pos, velTangent);

        if (this.stateTicks == 5 || this.stateTicks == 11) {
            this.hitIdsThisPhase.clear();
            dealSwordDamageInRadius(owner, this.anchorTargetPos, 2.85, FrostSoulSwordItem.TELEKINETIC_HIT_MULT, true, 0.15F);
            owner.serverLevel().playSound(null, pos.x, pos.y, pos.z,
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.85F, 1.75F);
            float yaw = (float) (Mth.atan2(-velTangent.x, velTangent.z) * Mth.RAD_TO_DEG);
            FrostSwordNetwork.broadcastVfx(owner.serverLevel(), this.anchorTargetPos.x, this.anchorTargetPos.y, this.anchorTargetPos.z,
                    new FrostSwordVfxS2CPayload(FrostSwordVfxS2CPayload.VFX_SLASH_ARC_HORIZ, owner.getId(),
                            this.anchorTargetPos.x, this.anchorTargetPos.y + oy, this.anchorTargetPos.z,
                            yaw, 0.0F, this.stateTicks == 5 ? 22.0F : -22.0F, 2.1F));
        }

        if (this.stateTicks >= HIT2_WHIRL_TICKS) {
            this.stateTicks = 0;
            this.entityData.set(DATA_STATE, STATE_HOVER_CHAIN);
        }
    }

    private void tickHit3Pullback(ServerPlayer owner) {
        // Pull back 2.0 blocks in front of target & charge runes for 5 ticks!
        float t = Mth.clamp((float) this.stateTicks / HIT3_CHARGE_TICKS, 0.0F, 1.0F);
        Vec3 pos = this.bezierP0.lerp(this.bezierP2, 1.0F - (1.0F - t) * (1.0F - t));
        Vec3 aim = this.anchorTargetPos.subtract(pos);
        moveAndAlign(pos, aim);

        if (this.stateTicks >= HIT3_CHARGE_TICKS) {
            Vec3 pierceDir = aim.lengthSqr() < 1e-4 ? owner.getLookAngle() : aim.normalize();
            this.bezierP0 = pos;
            this.bezierP2 = this.anchorTargetPos.add(pierceDir.scale(3.6));
            this.bezierP1 = this.bezierP0.lerp(this.bezierP2, 0.5);
            this.stateTicks = 0;
            this.hitIdsThisPhase.clear();
            this.entityData.set(DATA_STATE, STATE_HIT3_PIERCE);
            owner.serverLevel().playSound(null, pos.x, pos.y, pos.z,
                    SoundEvents.TRIDENT_RIPTIDE_2.value(), SoundSource.PLAYERS, 1.15F, 1.55F);
        }
    }

    private void tickHit3Pierce(ServerPlayer owner) {
        float t = Mth.clamp((float) this.stateTicks / HIT3_PIERCE_TICKS, 0.0F, 1.0F);
        float ease = 1.0F - (float) Math.pow(1.0F - t, 3.0);
        Vec3 pos = this.bezierP0.lerp(this.bezierP2, ease);
        Vec3 dir = this.bezierP2.subtract(this.bezierP0);
        moveAndAlign(pos, dir);

        if (this.stateTicks <= 8) {
            List<LivingEntity> victims = dealSwordDamageInRadius(owner, pos, 2.45, FrostSoulSwordItem.TELEKINETIC_HIT_MULT, true, 0.72F);
            for (LivingEntity v : victims) {
                v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 0)); // Slowness I 2.5s
            }
        }
        if (this.stateTicks == 5) {
            float yaw = (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);
            float pitch = (float) (-Math.asin(Mth.clamp(dir.normalize().y, -1.0, 1.0)) * Mth.RAD_TO_DEG);
            FrostSwordNetwork.broadcastVfx(owner.serverLevel(), this.anchorTargetPos.x, this.anchorTargetPos.y, this.anchorTargetPos.z,
                    new FrostSwordVfxS2CPayload(FrostSwordVfxS2CPayload.VFX_PIERCE_BURST, owner.getId(),
                            this.anchorTargetPos.x, this.anchorTargetPos.y, this.anchorTargetPos.z,
                            yaw, pitch, 0.0F, 2.2F));
        }

        if (this.stateTicks >= HIT3_PIERCE_TICKS) {
            beginReturn(owner);
        }
    }

    private void beginReturn(ServerPlayer owner) {
        this.bezierP0 = this.position();
        Vec3 dest = getReturnDestination(owner);
        Vec3 mid = this.bezierP0.lerp(dest, 0.5);
        Vec3 side = owner.getLookAngle().cross(new Vec3(0.0, 1.0, 0.0));
        if (side.lengthSqr() > 1e-4) side = side.normalize();
        this.bezierP1 = mid.add(side.scale(2.2)).add(0.0, 1.1, 0.0);
        this.stateTicks = 0;
        this.entityData.set(DATA_STATE, STATE_RETURNING);
        this.entityData.set(DATA_RUNE_GLOW, 0.35F);
    }

    private void tickReturning(ServerPlayer owner) {
        Vec3 dest = getReturnDestination(owner);
        float t = Mth.clamp((float) this.stateTicks / RETURN_TICKS, 0.0F, 1.0F);
        float ease = t * t * (3.0F - 2.0F * t);
        Vec3 pos = evalQuadBezier(this.bezierP0, this.bezierP1, dest, ease);
        Vec3 tan = evalQuadBezierTangent(this.bezierP0, this.bezierP1, dest, ease);
        moveAndAlign(pos, tan);

        if (this.stateTicks >= RETURN_TICKS || pos.distanceToSqr(dest) < 0.45) {
            owner.serverLevel().playSound(null, owner.getX(), owner.getY() + 1.1, owner.getZ(),
                    SoundEvents.AMETHYST_BLOCK_STEP, SoundSource.PLAYERS, 0.7F, 1.55F);
            this.discard();
        }
    }

    private Vec3 getReturnDestination(ServerPlayer owner) {
        if (FrostSwordCultivationManager.isGuardActive(owner)) {
            Vec3 look = owner.getLookAngle();
            Vec3 flat = new Vec3(look.x, 0.0, look.z);
            if (flat.lengthSqr() > 1e-4) flat = flat.normalize();
            Vec3 right = flat.cross(new Vec3(0.0, 1.0, 0.0));
            if (right.lengthSqr() > 1e-4) right = right.normalize();
            return owner.position().add(0.0, 1.45, 0.0).subtract(flat.scale(0.85)).add(right.scale(0.65));
        }
        return getOwnerHandPos(owner);
    }

    private List<LivingEntity> dealSwordDamageInRadius(ServerPlayer owner, Vec3 center, double radius,
                                                       float damageMultiplier, boolean trimIFrames, float knockback) {
        AABB box = new AABB(center.x - radius, center.y - radius, center.z - radius,
                center.x + radius, center.y + radius, center.z + radius);
        List<LivingEntity> targets = owner.serverLevel().getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && e != owner && !e.isAlliedTo(owner) && !this.hitIdsThisPhase.contains(e.getId()));
        float baseSwordAtk = FrostSwordCultivationManager.getBaseSwordAttack(owner);
        float dmg = baseSwordAtk * damageMultiplier;

        for (LivingEntity target : targets) {
            this.hitIdsThisPhase.add(target.getId());
            if (trimIFrames) {
                target.invulnerableTime = Math.min(target.invulnerableTime, 2);
            }
            FrostSwordCultivationManager.hurtWithArmorPierce(
                    target, owner.damageSources().playerAttack(owner), dmg, FrostSoulSwordItem.SKILL_ARMOR_PIERCE);
            if (knockback > 0.01F) {
                Vec3 push = target.position().subtract(center);
                Vec3 flat = new Vec3(push.x, 0.0, push.z);
                if (flat.lengthSqr() > 1e-4) {
                    flat = flat.normalize();
                    target.push(flat.x * knockback, 0.14, flat.z * knockback);
                    target.hurtMarked = true;
                }
            }
        }
        return targets;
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

    private static Vec3 getOwnerHandPos(Player owner) {
        Vec3 look = owner.getLookAngle();
        Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0));
        if (right.lengthSqr() > 1e-4) right = right.normalize();
        return owner.getEyePosition().add(look.scale(0.85)).add(right.scale(0.45)).add(0.0, -0.22, 0.0);
    }

    private static Vec3 evalQuadBezier(Vec3 p0, Vec3 p1, Vec3 p2, float t) {
        float u = 1.0F - t;
        return new Vec3(
                u * u * p0.x + 2.0F * u * t * p1.x + t * t * p2.x,
                u * u * p0.y + 2.0F * u * t * p1.y + t * t * p2.y,
                u * u * p0.z + 2.0F * u * t * p1.z + t * t * p2.z
        );
    }

    private static Vec3 evalQuadBezierTangent(Vec3 p0, Vec3 p1, Vec3 p2, float t) {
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

    private @Nullable LivingEntity resolveTarget() {
        if (this.lockedTargetId < 0) return null;
        Entity e = this.level().getEntity(this.lockedTargetId);
        return (e instanceof LivingEntity le && le.isAlive()) ? le : null;
    }

    public int getOwnerId() { return this.entityData.get(DATA_OWNER_ID); }
    public int getComboStep() { return this.entityData.get(DATA_COMBO_STEP); }
    public int getSwordState() { return this.entityData.get(DATA_STATE); }
    public boolean isPhantom() { return this.entityData.get(DATA_PHANTOM); }
    public float getRuneGlow() { return this.entityData.get(DATA_RUNE_GLOW); }
    public float getDirX() { return this.entityData.get(DATA_DIR_X); }
    public float getDirY() { return this.entityData.get(DATA_DIR_Y); }
    public float getDirZ() { return this.entityData.get(DATA_DIR_Z); }
    public float getPrevDirX() { return this.prevDirX; }
    public float getPrevDirY() { return this.prevDirY; }
    public float getPrevDirZ() { return this.prevDirZ; }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) this.ownerUuid = tag.getUUID("Owner");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.ownerUuid != null) tag.putUUID("Owner", this.ownerUuid);
    }

    @Override
    public boolean shouldBeSaved() { return false; }

    @Override
    public boolean isPickable() { return false; }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "fly_ctrl", 0, state -> PlayState.STOP));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return this.cache; }
}
