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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * **Tuyệt Kỹ: Vạn Kiếm Quy Tông (`MyriadSwordFormationEntity`)** — 50-Block Heavenly Sword Descent (`106 ticks`):
 *  - Spawns **~50 blocks directly above the targeted mob(s)** (`SKY_ALTITUDE = 50.0F`), NEVER near the player!
 *  - **Single-Target Mode (1 mob):** Live-tracks that mob and concentrates ALL 28 diving swords + the
 *    Phase 4 Colossal Heavenly Greatsword tightly onto that single mob!
 *  - **Multi-Target Mode (2+ mobs, or empty ground):** Fans the 28-sword sky canopy across the mob group
 *    and rains swords **randomly distributed** across the targets (both visually and in hit detection!).
 *  - **ZERO block breaking** across all phases.
 */
public final class MyriadSwordFormationEntity extends Entity {
    public static final int SWORD_COUNT = 30; // 3 Concentric Pentagon Rings: 5 + 10 + 15 = 30 swords!
    public static final float SKY_ALTITUDE = 50.0F;
    public static final double MULTI_TARGET_RADIUS = 9.5;
    public static final double SINGLE_TARGET_SPREAD = 1.45;
    public static final double SINGLE_STRIKE_HIT_RADIUS = 2.8;
    public static final double MULTI_STRIKE_HIT_RADIUS = 3.4;
    public static final double GRAND_IMPACT_RADIUS_SINGLE = 7.0;
    public static final double GRAND_IMPACT_RADIUS_MULTI = 9.5;

    // Synchronized 1:1 with the 5.0-second (`100 ticks`) Sky-Pan Cutscene:
    //  - Phase 1 (`0..28`): Primary sword spins behind caster (`0..18`) & rockets up to Y+50 (`18..26`)
    //  - Phase 2 (`28..90`): 3 Concentric Pentagon Rings bloom progressively (`34..48`, `50..65`, `66..80`) -> aim lock (`80..90`)
    //  - Phase 3 (`90..130`): All 30 Pentagon swords plunge 50b in 15 pairs (`launch 90..118`, `impact 98..126`)!
    //  - Phase 4 (`130..150`): Colossal Heavenly Greatsword plunges 54b & slams at tick `140`!
    //  - Phase 5 (`150..162`): Clean spirit dissolve!
    public static final int PHASE_1_END = 28;
    public static final int PHASE_2_END = 90;
    public static final int PHASE_3_END = 136;
    public static final int PHASE_4_IMPACT_OFFSET = 14; // Colossal sword plunges cleanly over 12 ticks, impacts at age = 150
    public static final int PHASE_4_END = 158;
    public static final int TOTAL_DURATION = 170;
    public static final float SKY_FLIGHT_TICKS = 12.0F; // 0.60s crisp readable 50-block sky plunge!

    private static final EntityDataAccessor<Integer> DATA_OWNER_ID =
            SynchedEntityData.defineId(MyriadSwordFormationEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_AGE =
            SynchedEntityData.defineId(MyriadSwordFormationEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_TARGET_X =
            SynchedEntityData.defineId(MyriadSwordFormationEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TARGET_Y =
            SynchedEntityData.defineId(MyriadSwordFormationEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TARGET_Z =
            SynchedEntityData.defineId(MyriadSwordFormationEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_CAST_YAW =
            SynchedEntityData.defineId(MyriadSwordFormationEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_SEED =
            SynchedEntityData.defineId(MyriadSwordFormationEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SINGLE_TARGET =
            SynchedEntityData.defineId(MyriadSwordFormationEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_LOCKED_TARGET_ID =
            SynchedEntityData.defineId(MyriadSwordFormationEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> DATA_MULTI_TARGET_IDS =
            SynchedEntityData.defineId(MyriadSwordFormationEntity.class, EntityDataSerializers.STRING);

    private @Nullable UUID ownerUuid;
    private double floatTargetY;
    private boolean grandImpactFired = false;

    // Client-side lightweight cache for parsed multi-target IDs (zero per-frame string splitting!)
    private String cachedTargetIdsStr = "";
    private int[] cachedMultiTargetIds = new int[0];

    public MyriadSwordFormationEntity(EntityType<? extends MyriadSwordFormationEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void init(ServerPlayer owner, Vec3 targetCenter, @Nullable LivingEntity singleLocked,
                     List<LivingEntity> zoneTargets) {
        this.ownerUuid = owner.getUUID();
        this.floatTargetY = owner.getY() + 0.55;
        boolean singleMode = (singleLocked != null && zoneTargets.size() <= 1);

        StringBuilder idsCsv = new StringBuilder();
        int cap = Math.min(zoneTargets.size(), 16);
        for (int i = 0; i < cap; i++) {
            if (i > 0) idsCsv.append(',');
            idsCsv.append(zoneTargets.get(i).getId());
        }

        this.entityData.set(DATA_OWNER_ID, owner.getId());
        this.entityData.set(DATA_AGE, 0);
        this.entityData.set(DATA_TARGET_X, (float) targetCenter.x);
        this.entityData.set(DATA_TARGET_Y, (float) targetCenter.y);
        this.entityData.set(DATA_TARGET_Z, (float) targetCenter.z);
        this.entityData.set(DATA_CAST_YAW, owner.getYRot());
        this.entityData.set(DATA_SEED, owner.getRandom().nextInt(100000));
        this.entityData.set(DATA_SINGLE_TARGET, singleMode);
        this.entityData.set(DATA_LOCKED_TARGET_ID, singleMode ? singleLocked.getId() : -1);
        this.entityData.set(DATA_MULTI_TARGET_IDS, idsCsv.toString());

        // Anchor entity directly at target center (formation renders 50b overhead!)
        this.setPos(targetCenter.x, targetCenter.y, targetCenter.z);
        this.xo = targetCenter.x;
        this.yo = targetCenter.y;
        this.zo = targetCenter.z;

        // Subtle activation chime at caster + booming heavenly formation chime over target!
        owner.serverLevel().playSound(null, owner.getX(), owner.getY() + 1.5, owner.getZ(),
                SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2F, 1.45F);
        owner.serverLevel().playSound(null, targetCenter.x, targetCenter.y + 4.0, targetCenter.z,
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 3.0F, 1.15F);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_OWNER_ID, -1);
        builder.define(DATA_AGE, 0);
        builder.define(DATA_TARGET_X, 0.0F);
        builder.define(DATA_TARGET_Y, 0.0F);
        builder.define(DATA_TARGET_Z, 0.0F);
        builder.define(DATA_CAST_YAW, 0.0F);
        builder.define(DATA_SEED, 1);
        builder.define(DATA_SINGLE_TARGET, false);
        builder.define(DATA_LOCKED_TARGET_ID, -1);
        builder.define(DATA_MULTI_TARGET_IDS, "");
    }

    @Override
    public void tick() {
        super.tick();
        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();

        if (this.level().isClientSide) {
            spawnClientDistanceLodParticles();
            return;
        }

        int age = getFormationAge();
        ServerPlayer owner = resolveOwner();
        if (owner == null || !owner.isAlive() || owner.level() != this.level()) {
            this.discard();
            return;
        }

        // Single-Target live tracking: keep sky formation & concentrated strikes locked straight over the mob!
        if (isSingleTarget()) {
            LivingEntity locked = resolveLockedTarget();
            if (locked != null && locked.isAlive() && locked.level() == this.level()) {
                this.entityData.set(DATA_TARGET_X, (float) locked.getX());
                this.entityData.set(DATA_TARGET_Y, (float) locked.getY());
                this.entityData.set(DATA_TARGET_Z, (float) locked.getZ());
            }
        }
        this.setPos(getTargetX(), getTargetY(), getTargetZ());

        // Cast hover (+0.65b) & I-Frames during ticks 0..31 are managed by SkillCutsceneServerManager!
        // Only apply gentle fallback levitation if protection already ended early during Phase 1-2.
        if (age < PHASE_2_END
                && !com.abyssalrpg.cinematic.SkillCutsceneServerManager.isProtected(owner.getUUID())
                && !FrostSwordCultivationManager.isPlayerFlying(owner.getUUID())) {
            double dy = Mth.clamp((this.floatTargetY - owner.getY()) * 0.28, -0.08, 0.16);
            Vec3 cur = owner.getDeltaMovement();
            owner.setDeltaMovement(cur.x * 0.65, dy, cur.z * 0.65);
            owner.hurtMarked = true;
            owner.resetFallDistance();
        }

        // Nhịp B (Tick 4): Crisp 12-Wing burst chime + soft air tear!
        if (age == 4) {
            owner.serverLevel().playSound(null, owner.getX(), owner.getY() + 1.5, owner.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.35F, 1.60F);
            owner.serverLevel().playSound(null, owner.getX(), owner.getY() + 1.5, owner.getZ(),
                    SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 0.55F, 1.55F);
        }

        // Nhịp C (Ticks 32, 44, 56, 68): Ascending harmonic metallic chimes across the 4 Concentric Dome Rings (`1.15 -> 1.85`)!
        if (age >= PHASE_1_END && age < PHASE_2_END) {
            if (age == 32 || age == 44 || age == 56 || age == 68) {
                float pitch = switch (age) {
                    case 32 -> 1.15F;
                    case 44 -> 1.35F;
                    case 56 -> 1.55F;
                    default -> 1.85F;
                };
                owner.serverLevel().playSound(null, getTargetX(), getTargetY() + 14.0, getTargetZ(),
                        SoundEvents.AMETHYST_CLUSTER_STEP, SoundSource.PLAYERS, 3.0F, pitch);
                owner.serverLevel().playSound(null, getTargetX(), getTargetY() + 14.0, getTargetZ(),
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 2.8F, pitch);
            }
            if (age == 80) {
                owner.serverLevel().playSound(null, getTargetX(), getTargetY() + 14.0, getTargetZ(),
                        SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 3.4F, 1.85F);
            }
        }

        // Phase 3: Vạn Kiếm Tề Phát (`90..129`, 40 ticks)
        // 30 Pentagon swords launch in 15 pairs every 2 ticks (`90..118`) and plunge 50b in `8` ticks -> impact `98..126`!
        if (age >= PHASE_2_END && age < PHASE_3_END) {
            int p3 = age - PHASE_2_END;
            if (p3 == 0) {
                owner.serverLevel().playSound(null, owner.getX(), owner.getY() + 1.5, owner.getZ(),
                        SoundEvents.TRIDENT_RIPTIDE_2.value(), SoundSource.PLAYERS, 1.35F, 1.4F);
                owner.serverLevel().playSound(null, getTargetX(), getTargetY() + 14.0, getTargetZ(),
                        SoundEvents.TRIDENT_RIPTIDE_2.value(), SoundSource.PLAYERS, 3.4F, 1.3F);
            }
            int impactStart = Math.round(SKY_FLIGHT_TICKS); // 8
            if (p3 >= impactStart && p3 <= impactStart + 28 && ((p3 - impactStart) % 2 == 0)) {
                int waveIndex = (p3 - impactStart) / 2; // 0..14 (15 pairs = 30 swords)
                dealSwordPairImpactDamage(owner, waveIndex * 2);
            }
        }

        // Phase 4: Đại Kiếm Quy Tông (`74..93`, 20 ticks) — Colossal Heavenly Sword plunges 54b & slams at age `84`!
        if (age == PHASE_3_END) {
            owner.serverLevel().playSound(null, getTargetX(), getTargetY() + 20.0, getTargetZ(),
                    SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 3.8F, 0.82F);
        }
        if (age == PHASE_3_END + PHASE_4_IMPACT_OFFSET && !this.grandImpactFired) {
            this.grandImpactFired = true;
            triggerGrandColossalImpact(owner);
        }

        // Phase 5: Recall Dissolve (`94..105`, 12 ticks)
        if (age == PHASE_4_END) {
            owner.serverLevel().playSound(null, getTargetX(), getTargetY() + 2.0, getTargetZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 2.8F, 1.65F);
        }

        if (age + 1 >= TOTAL_DURATION) {
            this.discard();
            return;
        }
        this.entityData.set(DATA_AGE, age + 1);
    }

    /**
     * Applies damage cleanly matched to the 2 falling swords landing on this tick:
     * - Single-target mode: concentrated strikes directly onto the locked mob (+ immediate proximity).
     * - Multi-target mode: strikes randomly distributed across the mobs hit by each sword's random landing spot!
     */
    private void dealSwordPairImpactDamage(ServerPlayer owner, int firstSwordIdx) {
        ServerLevel sl = owner.serverLevel();
        if (isSingleTarget()) {
            LivingEntity locked = resolveLockedTarget();
            double tx = (locked != null && locked.isAlive()) ? locked.getX() : getTargetX();
            double ty = (locked != null && locked.isAlive()) ? locked.getY() : getTargetY();
            double tz = (locked != null && locked.isAlive()) ? locked.getZ() : getTargetZ();

            AABB box = new AABB(tx - SINGLE_STRIKE_HIT_RADIUS, ty - 2.0, tz - SINGLE_STRIKE_HIT_RADIUS,
                    tx + SINGLE_STRIKE_HIT_RADIUS, ty + 5.0, tz + SINGLE_STRIKE_HIT_RADIUS);
            List<LivingEntity> hits = sl.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && e != owner && !e.isAlliedTo(owner));
            if (locked != null && locked.isAlive() && !hits.contains(locked)) {
                hits = new ArrayList<>(hits);
                hits.add(locked);
            }
            float singleWaveDmg = FrostSwordCultivationManager.getBaseSwordAttack(owner) * FrostSoulSwordItem.SKILL_HIT_MULT; // 0.6x base = 15.0/hit (21.0 on 40% crit!)
            for (LivingEntity target : hits) {
                target.invulnerableTime = Math.min(target.invulnerableTime, 2);
                FrostSwordCultivationManager.hurtWithArmorPierce(
                        target, owner.damageSources().playerAttack(owner), singleWaveDmg, FrostSoulSwordItem.SKILL_ARMOR_PIERCE);
            }
            sl.playSound(null, tx, ty + 0.8, tz,
                    SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 2.2F, 1.30F + (firstSwordIdx % 6) * 0.05F);
            return;
        }

        // Multi-target mode: each of the 2 falling swords strikes its own randomly chosen target / drop coordinate!
        for (int s = 0; s < 2; s++) {
            int idx = firstSwordIdx + s;
            if (idx >= SWORD_COUNT) break;
            Vec3 land = computeLandingPos(idx, 1.0F);
            AABB box = new AABB(land.x - MULTI_STRIKE_HIT_RADIUS, land.y - 2.5, land.z - MULTI_STRIKE_HIT_RADIUS,
                    land.x + MULTI_STRIKE_HIT_RADIUS, land.y + 7.5, land.z + MULTI_STRIKE_HIT_RADIUS);
            List<LivingEntity> hits = sl.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && e != owner && !e.isAlliedTo(owner));
            float multiStrikeDmg = FrostSwordCultivationManager.getBaseSwordAttack(owner) * FrostSoulSwordItem.SKILL_HIT_MULT; // 0.6x base = 15.0/hit (21.0 on 40% crit!)
            for (LivingEntity target : hits) {
                double dx = target.getX() - land.x;
                double dz = target.getZ() - land.z;
                if (dx * dx + dz * dz > MULTI_STRIKE_HIT_RADIUS * MULTI_STRIKE_HIT_RADIUS) continue;
                target.invulnerableTime = Math.min(target.invulnerableTime, 2);
                FrostSwordCultivationManager.hurtWithArmorPierce(
                        target, owner.damageSources().playerAttack(owner), multiStrikeDmg, FrostSoulSwordItem.SKILL_ARMOR_PIERCE);
            }
            if (s == 0) {
                sl.playSound(null, land.x, land.y + 0.8, land.z,
                        SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 2.2F, 1.25F + (idx % 7) * 0.05F);
            }
        }
    }

    private void triggerGrandColossalImpact(ServerPlayer owner) {
        double tx = getTargetX(), ty = getTargetY(), tz = getTargetZ();
        double radius = isSingleTarget() ? GRAND_IMPACT_RADIUS_SINGLE : GRAND_IMPACT_RADIUS_MULTI;
        AABB box = new AABB(tx - radius, ty - 3.5, tz - radius,
                tx + radius, ty + 8.5, tz + radius);
        List<LivingEntity> targets = owner.serverLevel().getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && e != owner && !e.isAlliedTo(owner));
        float grandSlamDmg = FrostSwordCultivationManager.getBaseSwordAttack(owner) * FrostSoulSwordItem.ULT_FINISHER_MULT; // 1.2x base = 30.0 finisher (42.0 on 40% crit!)
        for (LivingEntity target : targets) {
            double dx = target.getX() - tx;
            double dz = target.getZ() - tz;
            if (dx * dx + dz * dz > radius * radius) continue;
            target.invulnerableTime = 0;
            FrostSwordCultivationManager.hurtWithArmorPierce(
                    target, owner.damageSources().playerAttack(owner), grandSlamDmg, FrostSoulSwordItem.SKILL_ARMOR_PIERCE);
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 1)); // Slowness II 3.5s
            Vec3 away = new Vec3(dx, 0.0, dz);
            if (away.lengthSqr() > 1e-4) {
                away = away.normalize();
                target.push(away.x * 0.65, 0.35, away.z * 0.65);
                target.hurtMarked = true;
            }
        }
        owner.serverLevel().playSound(null, tx, ty + 1.0, tz,
                SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 3.6F, 1.15F);
        owner.serverLevel().playSound(null, tx, ty + 1.0, tz,
                SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 3.0F, 0.72F);
        owner.serverLevel().playSound(null, tx, ty + 1.0, tz,
                SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 3.2F, 0.85F);

        FrostSwordNetwork.broadcastVfx(owner.serverLevel(), tx, ty, tz,
                new FrostSwordVfxS2CPayload(FrostSwordVfxS2CPayload.VFX_MYRIAD_GRAND_IMPACT, owner.getId(),
                        tx, ty + 0.08, tz, getCastYaw(), 0.0F, 0.0F, (float) radius));
    }

    /** Controlled Distance-LOD client particles (`<= 8` particles/tick, halved > 48b) so 100 swords stay 60+ FPS! */
    private void spawnClientDistanceLodParticles() {
        int age = getFormationAge();
        if (age >= PHASE_4_END) return;

        Entity camEntity = this.level().getEntity(getOwnerId());
        double distSq = (camEntity != null) ? camEntity.distanceToSqr(getTargetX(), getTargetY(), getTargetZ()) : 0.0;
        boolean distant = distSq > 48.0 * 48.0;
        if (distant && (age & 1) == 1) return;

        // Nhịp A–B subtle caster star-sparks (`<= 2` END_ROD every 2 ticks)
        if (age < 14 && (age & 1) == 0 && camEntity != null) {
            this.level().addParticle(ParticleTypes.END_ROD,
                    camEntity.getX() + (this.random.nextDouble() - 0.5) * 3.0,
                    camEntity.getY() + 1.2 + this.random.nextDouble() * 1.4,
                    camEntity.getZ() + (this.random.nextDouble() - 0.5) * 3.0,
                    0.0, 0.04, 0.0);
        }

        // Phase 3 controlled frost impact sparks (<= 4 SNOWFLAKE + 1 SOUL_FIRE_FLAME = max 5/tick, halved > 48b!)
        int impactStart = Math.round(SKY_FLIGHT_TICKS);
        if (age >= PHASE_2_END + impactStart && age < PHASE_3_END && (age & 1) == 0) {
            int waveIdx = Math.min((SWORD_COUNT / 2) - 1, (age - PHASE_2_END - impactStart) / 2);
            Vec3 land = computeLandingPos(waveIdx * 2, 1.0F);
            int count = distant ? 1 : 3;
            for (int k = 0; k < count; k++) {
                this.level().addParticle(ParticleTypes.SNOWFLAKE,
                        land.x + (this.random.nextDouble() - 0.5) * 0.85,
                        land.y + 0.25,
                        land.z + (this.random.nextDouble() - 0.5) * 0.85,
                        (this.random.nextDouble() - 0.5) * 0.16, 0.12, (this.random.nextDouble() - 0.5) * 0.16);
            }
            if (!distant || (age & 3) == 0) {
                this.level().addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                        land.x, land.y + 0.20, land.z,
                        (this.random.nextDouble() - 0.5) * 0.06, 0.10, (this.random.nextDouble() - 0.5) * 0.06);
            }
        }
    }

    /**
     * Computes deterministic landing position for sword `index` (shared 1:1 between Server & Client!):
     *  - **Single-Target Mode:** Tightly concentrated (`0.22..1.45b`) right onto the locked mob's live position!
     *  - **Multi-Target Mode:** Randomly distributed across the tracked multi-target mobs (`~75%` homing onto
     *    a random mob with small `±1.1b` scatter + `~25%` random sky-rain scatter across the `9.5b` zone).
     */
    public Vec3 computeLandingPos(int index, float partialTick) {
        int h = (index * 73856093) ^ (getSeed() * 19349663);
        int h2 = (index * 19349663) ^ (getSeed() * 83492791);
        double ang = ((h & 1023) / 1024.0) * Math.PI * 2.0;
        double radRand = ((h2 >>> 4) & 255) / 255.0;

        if (isSingleTarget()) {
            double cx = getTargetX();
            double cy = getTargetY();
            double cz = getTargetZ();
            Entity locked = getLockedTargetEntity();
            if (locked != null && locked.isAlive()) {
                cx = Mth.lerp(partialTick, locked.xo, locked.getX());
                cy = Mth.lerp(partialTick, locked.yo, locked.getY());
                cz = Mth.lerp(partialTick, locked.zo, locked.getZ());
            }
            double r = 0.22 + radRand * (SINGLE_TARGET_SPREAD - 0.22);
            return new Vec3(cx + Math.cos(ang) * r, cy, cz + Math.sin(ang) * r);
        }

        // Multi-target mode: pick random mob from synced target list OR random area scatter!
        int[] multiIds = getMultiTargetIds();
        if (multiIds.length > 0 && ((h >>> 12) & 3) != 0) {
            int chosenId = multiIds[Math.floorMod(h >>> 6, multiIds.length)];
            Entity mob = this.level().getEntity(chosenId);
            if (mob != null && mob.isAlive()) {
                double mx = Mth.lerp(partialTick, mob.xo, mob.getX());
                double my = Mth.lerp(partialTick, mob.yo, mob.getY());
                double mz = Mth.lerp(partialTick, mob.zo, mob.getZ());
                double r = 0.20 + radRand * 1.15;
                return new Vec3(mx + Math.cos(ang) * r, my, mz + Math.sin(ang) * r);
            }
        }

        // Random scatter across the multi-target area
        double r = Math.sqrt(0.08 + radRand * 0.92) * (MULTI_TARGET_RADIUS - 0.6);
        return new Vec3(getTargetX() + Math.cos(ang) * r, getTargetY(), getTargetZ() + Math.sin(ang) * r);
    }

    public Vec3 getLiveCenter(float partialTick) {
        if (isSingleTarget()) {
            Entity locked = getLockedTargetEntity();
            if (locked != null && locked.isAlive()) {
                return new Vec3(
                        Mth.lerp(partialTick, locked.xo, locked.getX()),
                        Mth.lerp(partialTick, locked.yo, locked.getY()),
                        Mth.lerp(partialTick, locked.zo, locked.getZ())
                );
            }
        }
        return new Vec3(getTargetX(), getTargetY(), getTargetZ());
    }

    public float computeEmbedTiltDeg(int index) {
        int h = (index * 83492791) ^ (getSeed() * 297121507);
        return 62.0F + (((h >>> 4) & 255) / 255.0F) * 22.0F; // Steep 62°..84° vertical sky-drop impalement!
    }

    public int getPhaseForAge(float exactAge) {
        if (exactAge < PHASE_1_END) return 1;
        if (exactAge < PHASE_2_END) return 2;
        if (exactAge < PHASE_3_END) return 3;
        if (exactAge < PHASE_4_END) return 4;
        return 5;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        double tx = getTargetX(), ty = getTargetY(), tz = getTargetZ();
        double minX = Math.min(this.getX(), tx);
        double minY = Math.min(this.getY(), ty);
        double minZ = Math.min(this.getZ(), tz);
        double maxX = Math.max(this.getX(), tx);
        double maxY = Math.max(this.getY(), ty);
        double maxZ = Math.max(this.getZ(), tz);

        // Include caster so Shot 1's floating Primary Sword behind the player's back is NEVER culled!
        Entity owner = this.level().getEntity(getOwnerId());
        if (owner != null) {
            minX = Math.min(minX, owner.getX());
            minY = Math.min(minY, owner.getY());
            minZ = Math.min(minZ, owner.getZ());
            maxX = Math.max(maxX, owner.getX());
            maxY = Math.max(maxY, owner.getY());
            maxZ = Math.max(maxZ, owner.getZ());
        }
        return new AABB(minX - 72.0, minY - 6.0, minZ - 72.0,
                maxX + 72.0, maxY + SKY_ALTITUDE + 36.0, maxZ + 72.0);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSqr) {
        // Keep the wide 110b heavenly 100-sword dome visible from across the entire boss arena (up to 256 blocks away!)
        return distanceSqr < 256.0 * 256.0;
    }

    private @Nullable ServerPlayer resolveOwner() {
        if (!(this.level() instanceof ServerLevel sl)) return null;
        if (this.ownerUuid != null && sl.getServer().getPlayerList().getPlayer(this.ownerUuid) instanceof ServerPlayer sp) {
            return sp;
        }
        int id = this.entityData.get(DATA_OWNER_ID);
        return (id >= 0 && sl.getEntity(id) instanceof ServerPlayer sp) ? sp : null;
    }

    private @Nullable LivingEntity resolveLockedTarget() {
        int id = this.entityData.get(DATA_LOCKED_TARGET_ID);
        return (id >= 0 && this.level().getEntity(id) instanceof LivingEntity le) ? le : null;
    }

    public @Nullable Entity getLockedTargetEntity() {
        int id = this.entityData.get(DATA_LOCKED_TARGET_ID);
        return id >= 0 ? this.level().getEntity(id) : null;
    }

    public int[] getMultiTargetIds() {
        String raw = this.entityData.get(DATA_MULTI_TARGET_IDS);
        if (!raw.equals(this.cachedTargetIdsStr)) {
            this.cachedTargetIdsStr = raw;
            if (raw.isEmpty()) {
                this.cachedMultiTargetIds = new int[0];
            } else {
                String[] parts = raw.split(",");
                int[] parsed = new int[parts.length];
                int n = 0;
                for (String p : parts) {
                    try {
                        parsed[n++] = Integer.parseInt(p);
                    } catch (NumberFormatException ignored) {}
                }
                if (n == parsed.length) {
                    this.cachedMultiTargetIds = parsed;
                } else {
                    int[] trimmed = new int[n];
                    System.arraycopy(parsed, 0, trimmed, 0, n);
                    this.cachedMultiTargetIds = trimmed;
                }
            }
        }
        return this.cachedMultiTargetIds;
    }

    public int getOwnerId() { return this.entityData.get(DATA_OWNER_ID); }
    public int getFormationAge() { return this.entityData.get(DATA_AGE); }
    public float getTargetX() { return this.entityData.get(DATA_TARGET_X); }
    public float getTargetY() { return this.entityData.get(DATA_TARGET_Y); }
    public float getTargetZ() { return this.entityData.get(DATA_TARGET_Z); }
    public float getCastYaw() { return this.entityData.get(DATA_CAST_YAW); }
    public int getSeed() { return this.entityData.get(DATA_SEED); }
    public boolean isSingleTarget() { return this.entityData.get(DATA_SINGLE_TARGET); }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override
    public boolean shouldBeSaved() { return false; }
    @Override
    public boolean isPickable() { return false; }
}
