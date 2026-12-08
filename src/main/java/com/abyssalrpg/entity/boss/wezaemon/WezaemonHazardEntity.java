package com.abyssalrpg.entity.boss.wezaemon;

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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Unified, 100% non-destructive Server-Authoritative Hazard & Projectile entity for **Wezaemon the Tombguard**:
 * Covers every Weather/Sword Skill & Kirin attack without block griefing or entity bloat!
 */
public final class WezaemonHazardEntity extends Entity {
    public static final int KIND_TACHIKAZE          = 1;  // Wind Crescent Slash (16b, 14 dmg, 5s shield break!)
    public static final int KIND_NYUDO_FIST         = 2;  // Giant Cloud Hand (6x4x8 sweep, pierces shield, 18 dmg + KB!)
    public static final int KIND_RAISHO_BOLT        = 3;  // 10t warning ring -> Cyan lightning pillar (10 dmg, no fire!)
    public static final int KIND_KASAIRYU           = 4;  // Undulating lava fire dragon (erupt -> sky -> dive, 11 dmg + 3s burn!)
    public static final int KIND_ASH_CLOUD          = 5;  // Hai-Fubuki giant black ash storm cloud at Y+12
    public static final int KIND_ASH_COLUMN         = 6;  // Black ash pillar (Darkness 3s + Wither I 3s + 4 dmg/s)
    public static final int KIND_SHADOW_SNARE       = 7;  // Tensei black shadow pool (Slowness IV + jump lock 30t!)
    public static final int KIND_TENSEI_WALL        = 8;  // Colossal vertical Sword-Qi Wall (18b x 7b, Parry/Flank/Noto!)
    public static final int KIND_KIRIN_MISSILE      = 9;  // Kirin homing cyan light-energy missile (8 dmg)
    public static final int KIND_KIRIN_LASER        = 10; // Kirin 14t warning line -> cyan laser beam (11 dmg)
    public static final int KIND_KIRIN_MAGIC_CIRCLE = 11; // Black runic summoning circle on ground

    private static final EntityDataAccessor<Integer> DATA_KIND =
            SynchedEntityData.defineId(WezaemonHazardEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_AGE =
            SynchedEntityData.defineId(WezaemonHazardEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_DURATION =
            SynchedEntityData.defineId(WezaemonHazardEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_YAW =
            SynchedEntityData.defineId(WezaemonHazardEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_PITCH =
            SynchedEntityData.defineId(WezaemonHazardEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_PARAM1 =
            SynchedEntityData.defineId(WezaemonHazardEntity.class, EntityDataSerializers.FLOAT); // radius / length
    private static final EntityDataAccessor<Float> DATA_PARAM2 =
            SynchedEntityData.defineId(WezaemonHazardEntity.class, EntityDataSerializers.FLOAT); // telegraph ticks / scale
    private static final EntityDataAccessor<Boolean> DATA_DEFLECTED =
            SynchedEntityData.defineId(WezaemonHazardEntity.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    private UUID ownerUuid;
    @Nullable
    private UUID targetUuid;
    private Vec3 dirVec = new Vec3(0, 0, 1);
    private Vec3 originPos = Vec3.ZERO;
    private final Set<Integer> hitIds = new HashSet<>();

    // Kasairyu undulating spline history (client-only 12-segment dragon wyrm ring buffer, zero alloc!)
    public static final int DRAGON_SEGMENTS = 12;
    public final double[] clientSegX = new double[DRAGON_SEGMENTS];
    public final double[] clientSegY = new double[DRAGON_SEGMENTS];
    public final double[] clientSegZ = new double[DRAGON_SEGMENTS];
    public boolean clientSegInit = false;

    public WezaemonHazardEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_KIND, KIND_TACHIKAZE);
        builder.define(DATA_AGE, 0);
        builder.define(DATA_DURATION, 20);
        builder.define(DATA_YAW, 0.0F);
        builder.define(DATA_PITCH, 0.0F);
        builder.define(DATA_PARAM1, 2.5F);
        builder.define(DATA_PARAM2, 10.0F);
        builder.define(DATA_DEFLECTED, false);
    }

    public int getHazardKind() { return this.entityData.get(DATA_KIND); }
    public int getHazardAge() { return this.entityData.get(DATA_AGE); }
    public int getHazardDuration() { return this.entityData.get(DATA_DURATION); }
    public float getHazardYaw() { return this.entityData.get(DATA_YAW); }
    public float getHazardPitch() { return this.entityData.get(DATA_PITCH); }
    public float getParam1() { return this.entityData.get(DATA_PARAM1); }
    public float getParam2() { return this.entityData.get(DATA_PARAM2); }
    public boolean isDeflected() { return this.entityData.get(DATA_DEFLECTED); }
    public void setDeflected(boolean d) { this.entityData.set(DATA_DEFLECTED, d); }

    private void initCommon(@Nullable WezaemonBossEntity owner, int kind, Vec3 pos, int duration,
                            float yaw, float pitch, float p1, float p2) {
        this.ownerUuid = owner != null ? owner.getUUID() : null;
        this.originPos = pos;
        this.setPos(pos);
        this.xo = pos.x; this.yo = pos.y; this.zo = pos.z;
        this.entityData.set(DATA_KIND, kind);
        this.entityData.set(DATA_AGE, 0);
        this.entityData.set(DATA_DURATION, duration);
        this.entityData.set(DATA_YAW, yaw);
        this.entityData.set(DATA_PITCH, pitch);
        this.entityData.set(DATA_PARAM1, p1);
        this.entityData.set(DATA_PARAM2, p2);
        this.entityData.set(DATA_DEFLECTED, false);
    }

    public void initTachikaze(WezaemonBossEntity owner, Vec3 pos, Vec3 dir) {
        this.dirVec = dir.normalize();
        float yaw = (float) (Mth.atan2(-dirVec.x, dirVec.z) * Mth.RAD_TO_DEG);
        float pitch = (float) (-Mth.atan2(dirVec.y, Math.hypot(dirVec.x, dirVec.z)) * Mth.RAD_TO_DEG);
        initCommon(owner, KIND_TACHIKAZE, pos, 11, yaw, pitch, 3.6F, 1.55F);
    }

    public void initNyudoFist(WezaemonBossEntity owner, Vec3 startPos, Vec3 flatDir) {
        this.dirVec = flatDir.normalize();
        float yaw = (float) (Mth.atan2(-dirVec.x, dirVec.z) * Mth.RAD_TO_DEG);
        initCommon(owner, KIND_NYUDO_FIST, startPos, 16, yaw, 0.0F, 3.0F, 8.0F);
    }

    public void initRaishoBolt(WezaemonBossEntity owner, Vec3 groundPos, int telegraphTicks) {
        initCommon(owner, KIND_RAISHO_BOLT, groundPos, telegraphTicks + 6, 0.0F, 0.0F, 2.35F, (float) telegraphTicks);
    }

    public void initKasairyu(WezaemonBossEntity owner, @Nullable LivingEntity target, Vec3 groundPos, float sideSign) {
        this.targetUuid = target != null ? target.getUUID() : null;
        float yaw = owner.getYRot() + sideSign * 28.0F;
        double rad = yaw * Mth.DEG_TO_RAD;
        this.dirVec = new Vec3(-Mth.sin((float) rad) * 0.45, 0.88, Mth.cos((float) rad) * 0.45).normalize();
        initCommon(owner, KIND_KASAIRYU, groundPos, 56, yaw, -45.0F, 1.35F, sideSign);
    }

    public void initAshCloud(WezaemonBossEntity owner, Vec3 centerPos) {
        initCommon(owner, KIND_ASH_CLOUD, centerPos.add(0.0, 12.0, 0.0), 105, 0.0F, 0.0F, 9.5F, 12.0F);
    }

    public void initAshColumn(WezaemonBossEntity owner, Vec3 groundPos) {
        initCommon(owner, KIND_ASH_COLUMN, groundPos, 66, 0.0F, 0.0F, 2.65F, 12.5F);
    }

    public void initShadowSnare(WezaemonBossEntity owner, Vec3 groundPos) {
        initShadowSnare(owner, groundPos, 82);
    }

    public void initShadowSnare(WezaemonBossEntity owner, Vec3 groundPos, int durationTicks) {
        initCommon(owner, KIND_SHADOW_SNARE, groundPos, durationTicks, 0.0F, 0.0F, 2.8F, (float) Math.max(20, durationTicks - 4));
    }

    public void initTenseiWall(WezaemonBossEntity owner, Vec3 startPos, float yawDeg) {
        double rad = yawDeg * Mth.DEG_TO_RAD;
        this.dirVec = new Vec3(-Mth.sin((float) rad), 0.0, Mth.cos((float) rad)).normalize();
        initCommon(owner, KIND_TENSEI_WALL, startPos, 24, yawDeg, 0.0F, 18.0F, 8.0F);
    }

    public void initKirinMissile(WezaemonBossEntity owner, @Nullable LivingEntity target, Vec3 pos, Vec3 dir) {
        this.targetUuid = target != null ? target.getUUID() : null;
        this.dirVec = dir.normalize();
        float yaw = (float) (Mth.atan2(-dirVec.x, dirVec.z) * Mth.RAD_TO_DEG);
        initCommon(owner, KIND_KIRIN_MISSILE, pos, 48, yaw, 0.0F, 0.85F, 0.95F);
    }

    public void initKirinLaser(WezaemonBossEntity owner, Vec3 origin, float yaw, float pitch,
                               int telegraphTicks, float length) {
        float yRad = yaw * Mth.DEG_TO_RAD;
        float pRad = pitch * Mth.DEG_TO_RAD;
        this.dirVec = new Vec3(
                -Mth.sin(yRad) * Mth.cos(pRad),
                -Mth.sin(pRad),
                Mth.cos(yRad) * Mth.cos(pRad)).normalize();
        initCommon(owner, KIND_KIRIN_LASER, origin, telegraphTicks + 9, yaw, pitch, length, (float) telegraphTicks);
    }

    public void initKirinMagicCircle(WezaemonBossEntity owner, Vec3 groundPos) {
        initCommon(owner, KIND_KIRIN_MAGIC_CIRCLE, groundPos, 40, owner.getYRot(), 0.0F, 4.8F, 1.0F);
    }

    @Nullable
    private WezaemonBossEntity resolveOwner() {
        if (this.ownerUuid == null || !(this.level() instanceof ServerLevel sl)) return null;
        Entity e = sl.getEntity(this.ownerUuid);
        return e instanceof WezaemonBossEntity boss ? boss : null;
    }

    @Nullable
    private LivingEntity resolveTarget() {
        if (this.targetUuid == null || !(this.level() instanceof ServerLevel sl)) return null;
        Entity e = sl.getEntity(this.targetUuid);
        return e instanceof LivingEntity le && le.isAlive() ? le : null;
    }

    private boolean isHostileTarget(Entity e, @Nullable WezaemonBossEntity owner) {
        if (!(e instanceof LivingEntity le) || !le.isAlive()) return false;
        if (le instanceof WezaemonBossEntity || le instanceof WezaemonKirinEntity) return false;
        if (owner != null && e == owner) return false;
        if (le instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
        return true;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        int kind = getHazardKind();
        if (kind == KIND_TENSEI_WALL || kind == KIND_KIRIN_LASER) {
            return this.getBoundingBox().inflate(24.0, 12.0, 24.0);
        }
        if (kind == KIND_ASH_CLOUD || kind == KIND_ASH_COLUMN || kind == KIND_RAISHO_BOLT) {
            return this.getBoundingBox().inflate(12.0, 16.0, 12.0);
        }
        return this.getBoundingBox().inflate(6.0, 6.0, 6.0);
    }

    @Override
    public void tick() {
        super.tick();
        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();

        int kind = getHazardKind();
        int age = getHazardAge();
        int dur = getHazardDuration();

        if (this.level().isClientSide) {
            tickClientParticles(kind, age, dur);
            return;
        }

        ServerLevel sl = (ServerLevel) this.level();
        WezaemonBossEntity owner = resolveOwner();

        switch (kind) {
            case KIND_TACHIKAZE -> tickTachikaze(sl, owner, age);
            case KIND_NYUDO_FIST -> tickNyudoFist(sl, owner, age, dur);
            case KIND_RAISHO_BOLT -> tickRaishoBolt(sl, owner, age);
            case KIND_KASAIRYU -> tickKasairyu(sl, owner, age, dur);
            case KIND_ASH_CLOUD -> tickAshCloud(sl, owner, age);
            case KIND_ASH_COLUMN -> tickAshColumn(sl, owner, age);
            case KIND_SHADOW_SNARE -> tickShadowSnare(sl, owner, age);
            case KIND_TENSEI_WALL -> tickTenseiWall(sl, owner, age);
            case KIND_KIRIN_MISSILE -> tickKirinMissile(sl, owner, age);
            case KIND_KIRIN_LASER -> tickKirinLaser(sl, owner, age);
            case KIND_KIRIN_MAGIC_CIRCLE -> { /* visual ground summoning circle */ }
            default -> {}
        }

        if (age + 1 >= dur) {
            this.discard();
            return;
        }
        this.entityData.set(DATA_AGE, age + 1);
    }

    // -------------------------------------------------------------------------
    // 1. TACHIKAZE — Wind Crescent Slash (16b, 14 dmg, BREAKS SHIELDS 5s!)
    // -------------------------------------------------------------------------
    private void tickTachikaze(ServerLevel sl, @Nullable WezaemonBossEntity owner, int age) {
        Vec3 next = this.position().add(this.dirVec.scale(1.55));
        this.setPos(next);
        AABB box = new AABB(next.x - 2.3, next.y - 1.2, next.z - 2.3, next.x + 2.3, next.y + 1.4, next.z + 2.3);
        List<LivingEntity> hits = sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> isHostileTarget(e, owner) && !this.hitIds.contains(e.getId()));
        for (LivingEntity target : hits) {
            this.hitIds.add(target.getId());
            if (target instanceof Player p && p.isBlocking()) {
                // Signature Tachikaze Guard Break: disables shield for 5 seconds (`100 ticks`)!
                p.getCooldowns().addCooldown(Items.SHIELD, 100);
                p.stopUsingItem();
                sl.playSound(null, p.getX(), p.getY() + 1.0, p.getZ(),
                        SoundEvents.SHIELD_BREAK, SoundSource.HOSTILE, 1.4F, 0.9F);
            }
            var src = owner != null ? this.damageSources().mobAttack(owner) : this.damageSources().magic();
            target.hurt(src, 14.0F);
            target.push(this.dirVec.x * 0.55, 0.18, this.dirVec.z * 0.55);
            target.hurtMarked = true;
        }
    }

    // -------------------------------------------------------------------------
    // 2. NYUDO-GUMO — Giant Cloud Hand (6x4x8 sweep, PIERCES SHIELDS, 18 dmg + KB)
    // -------------------------------------------------------------------------
    private void tickNyudoFist(ServerLevel sl, @Nullable WezaemonBossEntity owner, int age, int dur) {
        float t = Mth.clamp((float) age / Math.max(1, dur - 2), 0.0F, 1.0F);
        float ease = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
        Vec3 pos = this.originPos.add(this.dirVec.scale(ease * 8.0));
        this.setPos(pos);

        if (age >= 1 && age <= dur - 3) {
            AABB box = new AABB(pos.x - 3.0, pos.y - 1.4, pos.z - 3.0, pos.x + 3.0, pos.y + 2.6, pos.z + 3.0);
            List<LivingEntity> hits = sl.getEntitiesOfClass(LivingEntity.class, box,
                    e -> isHostileTarget(e, owner) && !this.hitIds.contains(e.getId()));
            for (LivingEntity target : hits) {
                this.hitIds.add(target.getId());
                // Pierces shields (unblockable cloud crush)!
                if (target instanceof Player p && p.isBlocking()) {
                    p.stopUsingItem();
                    sl.playSound(null, p.getX(), p.getY() + 1.0, p.getZ(),
                            SoundEvents.SHIELD_BREAK, SoundSource.HOSTILE, 1.1F, 0.75F);
                }
                var src = owner != null
                        ? this.damageSources().indirectMagic(this, owner)
                        : this.damageSources().magic();
                target.hurt(src, 18.0F);
                target.push(this.dirVec.x * 1.65, 0.48, this.dirVec.z * 1.65);
                target.hurtMarked = true;
            }
        }
    }

    // -------------------------------------------------------------------------
    // 3. RAISHO — Telegraphed Cyan Lightning Pillar (10t warn -> 10 dmg, NO FIRE!)
    // -------------------------------------------------------------------------
    private void tickRaishoBolt(ServerLevel sl, @Nullable WezaemonBossEntity owner, int age) {
        int telegraph = Math.round(getParam2());
        if (age == telegraph) {
            double x = this.getX(), y = this.getY(), z = this.getZ();
            float rad = getParam1();
            sl.playSound(null, x, y + 1.0, z,
                    SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 1.85F, 1.28F);

            AABB box = new AABB(x - rad, y - 1.5, z - rad, x + rad, y + 6.5, z + rad);
            List<LivingEntity> hits = sl.getEntitiesOfClass(LivingEntity.class, box, e -> isHostileTarget(e, owner));
            for (LivingEntity target : hits) {
                double dx = target.getX() - x, dz = target.getZ() - z;
                if (dx * dx + dz * dz > rad * rad) continue;
                // Light armor-pierce lightning (75% mob + 25% magic, ZERO terrain/fire grief!)
                var phys = owner != null ? this.damageSources().mobAttack(owner) : this.damageSources().lightningBolt();
                target.hurt(phys, 7.5F);
                target.invulnerableTime = 0;
                target.hurt(this.damageSources().indirectMagic(this, owner), 2.5F);
            }
        }
    }

    // -------------------------------------------------------------------------
    // 4. KASAIRYU — Undulating Lava Fire Dragon (Erupt -> Sky -> Homing Dive!)
    // -------------------------------------------------------------------------
    private void tickKasairyu(ServerLevel sl, @Nullable WezaemonBossEntity owner, int age, int dur) {
        LivingEntity target = resolveTarget();
        if (target == null && owner != null) {
            target = owner.getTarget();
        }

        if (age < 12) {
            // Erupt upward from earth fissure
            this.dirVec = this.dirVec.lerp(new Vec3(this.dirVec.x * 0.5, 0.96, this.dirVec.z * 0.5).normalize(), 0.25).normalize();
        } else if (age < 24) {
            // Arc skyward toward peak
            if (target != null) {
                Vec3 toT = target.position().add(0, 7.5, 0).subtract(this.position());
                if (toT.lengthSqr() > 0.25) {
                    this.dirVec = this.dirVec.lerp(toT.normalize(), 0.22).normalize();
                }
            }
        } else if (target != null) {
            // Dive fiercely toward player!
            Vec3 aim = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(this.position());
            if (aim.lengthSqr() > 0.16) {
                this.dirVec = this.dirVec.lerp(aim.normalize(), 0.28).normalize();
            }
        }

        double spd = age < 24 ? 0.72 : 1.08;
        Vec3 next = this.position().add(this.dirVec.scale(spd));
        this.setPos(next);
        this.entityData.set(DATA_YAW, (float) (Mth.atan2(-this.dirVec.x, this.dirVec.z) * Mth.RAD_TO_DEG));
        this.entityData.set(DATA_PITCH, (float) (-Mth.atan2(this.dirVec.y, Math.hypot(this.dirVec.x, this.dirVec.z)) * Mth.RAD_TO_DEG));

        AABB box = new AABB(next.x - 1.85, next.y - 1.5, next.z - 1.85, next.x + 1.85, next.y + 1.85, next.z + 1.85);
        List<LivingEntity> hits = sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> isHostileTarget(e, owner) && !this.hitIds.contains(e.getId()));
        if (!hits.isEmpty()) {
            for (LivingEntity victim : hits) {
                this.hitIds.add(victim.getId());
                var src = owner != null ? this.damageSources().mobAttack(owner) : this.damageSources().onFire();
                victim.hurt(src, 11.0F);
                victim.igniteForSeconds(3.0F);
            }
            sl.playSound(null, next.x, next.y, next.z,
                    SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 1.5F, 0.85F);
            WezaemonNetwork.broadcast(sl, next.x, next.y, next.z, 48.0,
                    new WezaemonEventS2CPayload(WezaemonEventS2CPayload.EVT_SHOCKWAVE, this.getId(),
                            next.x, next.y, next.z, 0.6F, 3.6F, 10.0F, 0.0F, 2));
            this.discard();
        }
    }

    // -------------------------------------------------------------------------
    // 5. HAI-FUBUKI — Giant Volcanic Ash Cloud at Y+12 (3 Ash Columns + 2 Lightning + 1 Dragon!)
    // -------------------------------------------------------------------------
    private void tickAshCloud(ServerLevel sl, @Nullable WezaemonBossEntity owner, int age) {
        if (owner == null || !owner.isAlive()) return;
        LivingEntity target = owner.getTarget();
        if (target == null) target = sl.getNearestPlayer(this, 28.0);
        Vec3 baseCenter = target != null ? target.position() : owner.position();

        // Drop 3 Black Ash Columns (ticks 12, 34, 58)
        if (age == 12 || age == 34 || age == 58) {
            double ox = (age == 12) ? 0.0 : (this.random.nextDouble() - 0.5) * 8.0;
            double oz = (age == 12) ? 0.0 : (this.random.nextDouble() - 0.5) * 8.0;
            WezaemonHazardEntity col = new WezaemonHazardEntity(WezaemonRegistry.WEZAEMON_HAZARD, sl);
            col.initAshColumn(owner, new Vec3(baseCenter.x + ox, baseCenter.y, baseCenter.z + oz));
            sl.addFreshEntity(col);
            sl.playSound(null, baseCenter.x + ox, baseCenter.y + 4.0, baseCenter.z + oz,
                    SoundEvents.WITHER_SHOOT, SoundSource.HOSTILE, 1.35F, 0.62F);
        }
        // Interleave 2 Cyan Raisho Lightning strikes (ticks 26, 68)
        if (age == 26 || age == 68) {
            WezaemonHazardEntity bolt = new WezaemonHazardEntity(WezaemonRegistry.WEZAEMON_HAZARD, sl);
            bolt.initRaishoBolt(owner, baseCenter, 10);
            sl.addFreshEntity(bolt);
        }
        // Follow-up Kasairyu Fire Dragon from ash cloud (tick 48)!
        if (age == 48) {
            WezaemonHazardEntity dragon = new WezaemonHazardEntity(WezaemonRegistry.WEZAEMON_HAZARD, sl);
            dragon.initKasairyu(owner, target, this.position().subtract(0.0, 2.0, 0.0), 0.0F);
            sl.addFreshEntity(dragon);
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 1.6F, 1.15F);
        }
    }

    // -------------------------------------------------------------------------
    // 6. ASH COLUMN — Darkness 3s + Wither I 3s + 4.0 dmg/sec inside pillar
    // -------------------------------------------------------------------------
    private void tickAshColumn(ServerLevel sl, @Nullable WezaemonBossEntity owner, int age) {
        if (age < 8 || (age % 20) != 8) return;
        float rad = getParam1();
        AABB box = new AABB(this.getX() - rad, this.getY() - 1.0, this.getZ() - rad,
                this.getX() + rad, this.getY() + 12.0, this.getZ() + rad);
        List<LivingEntity> hits = sl.getEntitiesOfClass(LivingEntity.class, box, e -> isHostileTarget(e, owner));
        for (LivingEntity target : hits) {
            double dx = target.getX() - this.getX(), dz = target.getZ() - this.getZ();
            if (dx * dx + dz * dz > rad * rad) continue;
            target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0)); // 3s
            target.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));   // 3s
            target.hurt(this.damageSources().indirectMagic(this, owner), 4.0F);
        }
    }

    // -------------------------------------------------------------------------
    // 7. TENSEI SHADOW SNARE — Slowness IV + Jump-Lock for 30 ticks!
    // -------------------------------------------------------------------------
    private void tickShadowSnare(ServerLevel sl, @Nullable WezaemonBossEntity owner, int age) {
        if (age > Math.round(getParam2())) return;
        float rad = getParam1();
        AABB box = new AABB(this.getX() - rad, this.getY() - 1.0, this.getZ() - rad,
                this.getX() + rad, this.getY() + 2.5, this.getZ() + rad);
        List<LivingEntity> hits = sl.getEntitiesOfClass(LivingEntity.class, box, e -> isHostileTarget(e, owner));
        for (LivingEntity target : hits) {
            double dx = target.getX() - this.getX(), dz = target.getZ() - this.getZ();
            if (dx * dx + dz * dz > rad * rad) continue;
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 3, false, false, true)); // Slowness IV
            Vec3 vel = target.getDeltaMovement();
            if (vel.y > 0.05) {
                target.setDeltaMovement(vel.x * 0.4, -0.08, vel.z * 0.4);
                target.hurtMarked = true;
            }
        }
    }

    // -------------------------------------------------------------------------
    // 8. TENSEI WALL — Colossal 18b x 7b Vertical Sword-Qi Wall (Parry / Flank / Delayed Noto!)
    // -------------------------------------------------------------------------
    private void tickTenseiWall(ServerLevel sl, @Nullable WezaemonBossEntity owner, int age) {
        if (isDeflected() || owner == null || age > 8) return;

        // Sweeping front of the 18-block vertical sword wall over ticks 0..6
        double len = getParam1(); // 18.0
        double curReach = Mth.clamp((age + 1) / 5.0, 0.25, 1.0) * len;
        Vec3 fwd = this.dirVec;
        Vec3 right = new Vec3(-fwd.z, 0.0, fwd.x);

        AABB box = new AABB(
                Math.min(this.originPos.x, this.originPos.x + fwd.x * curReach) - 3.5,
                this.originPos.y - 1.5,
                Math.min(this.originPos.z, this.originPos.z + fwd.z * curReach) - 3.5,
                Math.max(this.originPos.x, this.originPos.x + fwd.x * curReach) + 3.5,
                this.originPos.y + getParam2() + 1.0,
                Math.max(this.originPos.z, this.originPos.z + fwd.z * curReach) + 3.5);

        List<LivingEntity> candidates = sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> isHostileTarget(e, owner) && !this.hitIds.contains(e.getId()));

        for (LivingEntity target : candidates) {
            Vec3 rel = target.position().subtract(this.originPos);
            double along = rel.x * fwd.x + rel.z * fwd.z;
            double lateral = Math.abs(rel.x * right.x + rel.z * right.z);
            double angleDeg = Math.toDegrees(Math.atan2(lateral, Math.max(0.5, along)));

            // Path 2: Flank Survival (> 40 deg off forward axis OR outside 2.4b blade corridor)!
            if (along < -0.5 || along > curReach + 1.0 || lateral > 2.4 || angleDeg > 40.0) {
                continue;
            }

            this.hitIds.add(target.getId());
            if (target instanceof ServerPlayer sp) {
                // Path 1: Check 6-tick Perfect Parry Window!
                if (owner.tryResolveTenseiParry(sp)) {
                    this.setDeflected(true);
                    return;
                }
                // Path 3: Direct Hit -> Delayed Noto Slash (detonates 16 ticks later when blade clicks into scabbard!)
                owner.markDelayedNotoVictim(sp);
            } else {
                target.hurt(this.damageSources().indirectMagic(this, owner), 28.0F);
            }
        }
    }

    // -------------------------------------------------------------------------
    // 9. KIRIN LIGHT-ENERGY HOMING MISSILE (8.0 dmg)
    // -------------------------------------------------------------------------
    private void tickKirinMissile(ServerLevel sl, @Nullable WezaemonBossEntity owner, int age) {
        LivingEntity target = resolveTarget();
        if (target != null && age > 3 && age < 32) {
            Vec3 aim = target.position().add(0, target.getBbHeight() * 0.55, 0).subtract(this.position());
            if (aim.lengthSqr() > 0.16) {
                this.dirVec = this.dirVec.lerp(aim.normalize(), 0.16).normalize();
            }
        }
        Vec3 next = this.position().add(this.dirVec.scale(0.88));
        this.setPos(next);
        this.entityData.set(DATA_YAW, (float) (Mth.atan2(-this.dirVec.x, this.dirVec.z) * Mth.RAD_TO_DEG));

        AABB box = new AABB(next.x - 1.05, next.y - 1.05, next.z - 1.05, next.x + 1.05, next.y + 1.05, next.z + 1.05);
        List<LivingEntity> hits = sl.getEntitiesOfClass(LivingEntity.class, box, e -> isHostileTarget(e, owner));
        if (!hits.isEmpty()) {
            for (LivingEntity victim : hits) {
                victim.hurt(this.damageSources().indirectMagic(this, owner), 8.0F);
            }
            sl.playSound(null, next.x, next.y, next.z,
                    SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 1.1F, 1.45F);
            this.discard();
        }
    }

    // -------------------------------------------------------------------------
    // 10. KIRIN TELEGRAPHED CYAN LASER BEAM (14t warning line -> blazing beam, 11 dmg)
    // -------------------------------------------------------------------------
    private void tickKirinLaser(ServerLevel sl, @Nullable WezaemonBossEntity owner, int age) {
        int telegraph = Math.round(getParam2());
        if (age == telegraph) {
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.GUARDIAN_ATTACK, SoundSource.HOSTILE, 1.9F, 1.4F);
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 1.4F, 1.65F);
        }
        if (age >= telegraph && age <= telegraph + 4) {
            double len = getParam1();
            Vec3 end = this.originPos.add(this.dirVec.scale(len));
            AABB box = new AABB(
                    Math.min(this.originPos.x, end.x) - 1.8,
                    Math.min(this.originPos.y, end.y) - 1.8,
                    Math.min(this.originPos.z, end.z) - 1.8,
                    Math.max(this.originPos.x, end.x) + 1.8,
                    Math.max(this.originPos.y, end.y) + 1.8,
                    Math.max(this.originPos.z, end.z) + 1.8);
            List<LivingEntity> hits = sl.getEntitiesOfClass(LivingEntity.class, box,
                    e -> isHostileTarget(e, owner) && !this.hitIds.contains(e.getId()));
            for (LivingEntity victim : hits) {
                Vec3 center = victim.position().add(0, victim.getBbHeight() * 0.5, 0);
                Vec3 rel = center.subtract(this.originPos);
                double t = Mth.clamp(rel.dot(this.dirVec), 0.0, len);
                Vec3 closest = this.originPos.add(this.dirVec.scale(t));
                if (closest.distanceToSqr(center) <= 1.65 * 1.65) {
                    this.hitIds.add(victim.getId());
                    victim.hurt(this.damageSources().indirectMagic(this, owner), 11.0F);
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // ULTRA-LIGHT DISTANCE-LOD CLIENT PARTICLES (`>48b` 50%, `>80b` OFF, <= 10/tick total!)
    // Crisp geometric meshes do the heavy lifting — zero blurry vanilla cloud/smoke spam!
    // -------------------------------------------------------------------------
    private void tickClientParticles(int kind, int age, int dur) {
        if (kind == KIND_KASAIRYU) {
            if (!this.clientSegInit) {
                this.clientSegInit = true;
                for (int i = 0; i < DRAGON_SEGMENTS; i++) {
                    this.clientSegX[i] = this.getX();
                    this.clientSegY[i] = this.getY();
                    this.clientSegZ[i] = this.getZ();
                }
            } else {
                for (int i = DRAGON_SEGMENTS - 1; i > 0; i--) {
                    this.clientSegX[i] = Mth.lerp(0.62, this.clientSegX[i], this.clientSegX[i - 1]);
                    this.clientSegY[i] = Mth.lerp(0.62, this.clientSegY[i], this.clientSegY[i - 1]);
                    this.clientSegZ[i] = Mth.lerp(0.62, this.clientSegZ[i], this.clientSegZ[i - 1]);
                }
                this.clientSegX[0] = this.getX();
                this.clientSegY[0] = this.getY();
                this.clientSegZ[0] = this.getZ();
            }
        }

        // Distance LOD check relative to nearest client player
        Player nearest = this.level().getNearestPlayer(this, 82.0);
        if (nearest == null) return;
        double d2 = nearest.distanceToSqr(this);
        if (d2 > 80.0 * 80.0) return;
        boolean midLod = d2 > 48.0 * 48.0;

        if (kind == KIND_KASAIRYU && (age % (midLod ? 4 : 2)) == 0) {
            this.level().addParticle(this.random.nextBoolean() ? ParticleTypes.FLAME : ParticleTypes.LAVA,
                    this.getX() + (this.random.nextDouble() - 0.5) * 0.45,
                    this.getY() + (this.random.nextDouble() - 0.5) * 0.45,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 0.45, 0.0, 0.03, 0.0);
        } else if (kind == KIND_TACHIKAZE && !midLod && (age & 1) == 0) {
            // Sharp ground dust sparks when razor wind crescent skims low over grass!
            this.level().addParticle(ParticleTypes.CRIT,
                    this.getX() + (this.random.nextDouble() - 0.5) * 1.4,
                    this.getY() - 0.85,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 1.4, 0.0, 0.09, 0.0);
        } else if (kind == KIND_ASH_COLUMN && (age % (midLod ? 6 : 3)) == 0) {
            this.level().addParticle(ParticleTypes.ASH,
                    this.getX() + (this.random.nextDouble() - 0.5) * 2.0,
                    this.getY() + this.random.nextDouble() * 9.0,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 2.0, 0.0, -0.05, 0.0);
        } else if (kind == KIND_KIRIN_MISSILE && !midLod && (age % 3) == 0) {
            this.level().addParticle(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY(), this.getZ(), 0, 0, 0);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
