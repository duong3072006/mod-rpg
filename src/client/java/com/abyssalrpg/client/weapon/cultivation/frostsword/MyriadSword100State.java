package com.abyssalrpg.client.weapon.cultivation.frostsword;

import com.abyssalrpg.weapon.cultivation.frostsword.MyriadSwordFormationEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * Zero-Allocation Client-Side Struct-of-Arrays (SoA) state pool for all **100 Phantom Frost Swords**
 * of **Vạn Kiếm Quy Tông** (Ye Shunguang style: 12 Core Wing Swords + 88 Dome Array Swords in 4 concentric rings).
 * All primitive arrays (`float[100]` / `int[100]`) are pre-allocated ONCE and reused across frames
 * with ZERO heap allocations inside `render()`!
 */
public final class MyriadSword100State {
    public static final int VISUAL_SWORD_COUNT = 100;
    public static final int CORE_LOD_COUNT = 28; // 12 Wings + 16 Ring 1 = 28 full-glow + full-trail blades!
    public static final int WING_COUNT = 12;     // 6 left + 6 right symmetrical wings
    public static final int MAX_SIMULTANEOUS_EMBEDDED = 40;

    // 4 Concentric Hemispherical Dome Rings (`16 + 22 + 24 + 26 = 88`, + `12` wings = `100` EXACT!)
    // Spaced ~12 blocks apart (`6 -> 18 -> 30 -> 42 -> 54`, or ~13.4b in multi-target mode -> 10..15 block gap!)
    public static final int[] DOME_RING_COUNTS = {16, 22, 24, 26};
    public static final float[] DOME_RING_RADII = {18.0F, 30.0F, 42.0F, 54.0F};
    public static final float[] DOME_RING_BASE_Y = {2.5F, 4.5F, 7.0F, 10.0F};
    public static final float[] DOME_RING_PEAK_Y = {5.5F, 8.5F, 12.0F, 16.0F};
    // Exact appearance windows aligned cleanly with the existing Phase 1–2 cadence (`0..90`)!
    public static final float[] DOME_RING_START_TICK = {32.0F, 44.0F, 56.0F, 68.0F};
    public static final float[] DOME_RING_END_TICK = {42.0F, 55.0F, 67.0F, 80.0F};

    // Primitive Struct-of-Arrays (pre-allocated ONCE — zero GC pressure in render loop!)
    public final int[] ringIndex = new int[VISUAL_SWORD_COUNT];          // 0 = 12 Wings, 1..4 = 4 Dome Rings
    public final float[] spawnDelayTicks = new float[VISUAL_SWORD_COUNT];
    public final float[] launchTicks = new float[VISUAL_SWORD_COUNT];
    public final int[] launchOrder = new int[VISUAL_SWORD_COUNT];        // 0..99 (outer-to-inner!)

    // Wing-space local offsets (used for indices 0..11 behind caster's shoulders!)
    public final float[] wingSideOffset = new float[VISUAL_SWORD_COUNT]; // Signed left/right distance
    public final float[] wingHeightOffset = new float[VISUAL_SWORD_COUNT];
    public final float[] wingBackOffset = new float[VISUAL_SWORD_COUNT];
    public final float[] wingFanSin = new float[VISUAL_SWORD_COUNT];
    public final float[] wingFanCos = new float[VISUAL_SWORD_COUNT];
    public final float[] wingSign = new float[VISUAL_SWORD_COUNT];       // -1 left, +1 right

    // Sky Dome local coordinates (`X/Y/Z` relative to sky formation center `Y + 50`, concave toward target!)
    public final float[] domeLocalX = new float[VISUAL_SWORD_COUNT];
    public final float[] domeLocalY = new float[VISUAL_SWORD_COUNT];
    public final float[] domeLocalZ = new float[VISUAL_SWORD_COUNT];
    public final float[] domeAzimuthRad = new float[VISUAL_SWORD_COUNT];

    // Deterministic landing scatter & ground embed orientation (`35°..70°`)
    public final float[] embedTiltRad = new float[VISUAL_SWORD_COUNT];
    public final float[] embedYawRad = new float[VISUAL_SWORD_COUNT];
    public final float[] scatterCos = new float[VISUAL_SWORD_COUNT];
    public final float[] scatterSin = new float[VISUAL_SWORD_COUNT];
    public final float[] scatterRadNorm = new float[VISUAL_SWORD_COUNT];
    public final int[] multiPickHash = new int[VISUAL_SWORD_COUNT];
    public final boolean[] waveLead = new boolean[VISUAL_SWORD_COUNT];   // Lead swords carry long trails!

    // Per-frame zero-allocation scratch registers
    public final float[] scratchLand = new float[3];
    public final float[] scratchCenter = new float[3];

    private int initializedEntityId = Integer.MIN_VALUE;
    private int initializedSeed = Integer.MIN_VALUE;
    private boolean initializedSingleMode = false;

    /** Initializes all 100 sword SoA entries ONCE per formation entity (never re-runs per frame!). */
    public void ensureInitialized(MyriadSwordFormationEntity entity) {
        int id = entity.getId();
        int seed = entity.getSeed();
        boolean single = entity.isSingleTarget();
        if (id == this.initializedEntityId && seed == this.initializedSeed && single == this.initializedSingleMode) {
            return;
        }
        this.initializedEntityId = id;
        this.initializedSeed = seed;
        this.initializedSingleMode = single;

        // Ring spacing: `12.0b` per ring in single-target (`6 -> 18 -> 30 -> 42 -> 54`),
        // `13.4b` per ring in multi-target (`6.7 -> 20.2 -> 33.6 -> 47.0 -> 60.5`) — strictly within 10–15 blocks!
        float skyScale = single ? 1.00F : 1.12F;

        // ---------------------------------------------------------------------
        // 1. NHỊP B: 12 CORE WING SWORDS (`indices 0..11`: 6 left + 6 right, Ticks 4 -> 10!)
        //    Symmetrical wing fan from 22° to 115°, radius 1.6 -> 3.0 blocks behind caster shoulders,
        //    plus inner sky-dome crest positions when ascending into the 50-block sky formation!
        // ---------------------------------------------------------------------
        for (int i = 0; i < WING_COUNT; i++) {
            boolean isRight = (i & 1) == 1;
            int rank = i / 2; // 0..5 per wing
            float frac = rank / 5.0F;
            float sign = isRight ? 1.0F : -1.0F;
            float fanDeg = Mth.lerp(frac, 22.0F, 115.0F);
            float fanRad = fanDeg * Mth.DEG_TO_RAD;
            float dist = Mth.lerp(frac, 1.60F, 3.00F);

            this.ringIndex[i] = 0;
            this.spawnDelayTicks[i] = 4.0F + frac * 5.2F + (isRight ? 0.35F : 0.0F); // Ticks 4..10!
            this.wingSign[i] = sign;
            this.wingFanSin[i] = Mth.sin(fanRad);
            this.wingFanCos[i] = Mth.cos(fanRad);
            this.wingSideOffset[i] = sign * Mth.sin(fanRad) * dist;
            this.wingHeightOffset[i] = 1.48F + Mth.cos(fanRad) * dist * 0.72F + frac * 0.38F;
            this.wingBackOffset[i] = 0.72F + frac * 0.52F;

            // Core wing crest slot at the heart of the 50-block sky dome (`R = 6.0b`, 12b inside Ring 1!)
            float crestAngle = (i / (float) WING_COUNT) * Mth.TWO_PI;
            float crestRad = 6.0F * skyScale;
            this.domeAzimuthRad[i] = crestAngle;
            this.domeLocalX[i] = Mth.cos(crestAngle) * crestRad;
            this.domeLocalY[i] = 1.0F + Math.abs(Mth.sin(crestAngle)) * 1.4F;
            this.domeLocalZ[i] = Mth.sin(crestAngle) * crestRad;
        }

        // ---------------------------------------------------------------------
        // 2. NHỊP C: 88 HEMISPHERICAL DOME ARRAY SWORDS (`indices 12..99`)
        //    4 Concentric Dome Rings (`16 + 22 + 24 + 26 = 88`) curving cleanly into an overhead
        //    celestial dome (`concave toward target`), blooming wave-by-wave!
        // ---------------------------------------------------------------------
        int cursor = WING_COUNT;
        for (int r = 0; r < 4; r++) {
            int count = DOME_RING_COUNTS[r];
            float rad = DOME_RING_RADII[r] * skyScale;
            float baseH = DOME_RING_BASE_Y[r];
            float peakH = DOME_RING_PEAK_Y[r];
            float tStart = DOME_RING_START_TICK[r];
            float tEnd = DOME_RING_END_TICK[r];
            float ringPhase = r * 0.28F;

            for (int k = 0; k < count; k++) {
                int idx = cursor++;
                float u = k / (float) count;
                float az = u * Mth.TWO_PI + ringPhase;
                // Hemispherical dome curvature: outer edges dip gently downward/concave toward target while crown arches high!
                float archFactor = 0.5F + 0.5F * Mth.cos(az * 2.0F + r * 0.7F);
                float domeY = Mth.lerp(archFactor, baseH, peakH);

                this.ringIndex[idx] = r + 1; // 1..4
                // Bilateral wave bloom around each ring so both halves sweep open symmetrically!
                float symProgress = (k < count / 2)
                        ? (k / (float) Math.max(1, count / 2 - 1))
                        : ((k - count / 2) / (float) Math.max(1, count - count / 2 - 1));
                this.spawnDelayTicks[idx] = Mth.lerp(symProgress, tStart, tEnd);
                this.domeAzimuthRad[idx] = az;
                this.domeLocalX[idx] = Mth.cos(az) * rad;
                this.domeLocalY[idx] = domeY;
                this.domeLocalZ[idx] = Mth.sin(az) * rad;
            }
        }

        // ---------------------------------------------------------------------
        // 3. PHASE 3 LAUNCH SCHEDULE (OUTER RING 4 -> RING 3 -> RING 2 -> RING 1 -> 12 CORE WINGS!)
        //    5–6 swords detach every 2 ticks across the existing 34-tick barrage window (`90..124`),
        //    with deterministic landing scatter & 35°..70° natural embed angles!
        // ---------------------------------------------------------------------
        for (int i = 0; i < VISUAL_SWORD_COUNT; i++) {
            int order = (VISUAL_SWORD_COUNT - 1) - i; // 0 = outermost Ring 4, 99 = innermost Core Wing!
            this.launchOrder[i] = order;
            int wave = (order * 18) / VISUAL_SWORD_COUNT; // 18 dense waves (5–6 swords per wave every ~2 ticks!)
            int slotInWave = order % 6;
            this.launchTicks[i] = MyriadSwordFormationEntity.PHASE_2_END + wave * 1.9F + slotInWave * 0.28F;
            // Prioritize long bright trails on the 2 lead swords of each wave (plus all 12 core wings!) to stay sharp & clutter-free!
            this.waveLead[i] = (slotInWave < 2) || (i < WING_COUNT);

            int h1 = (i * 73856093) ^ (seed * 19349663);
            int h2 = (i * 19349663) ^ (seed * 83492791);
            int h3 = (i * 83492791) ^ (seed * 297121507);

            float ang = ((h1 & 1023) / 1024.0F) * Mth.TWO_PI;
            this.scatterCos[i] = Mth.cos(ang);
            this.scatterSin[i] = Mth.sin(ang);
            this.scatterRadNorm[i] = ((h2 >>> 4) & 255) / 255.0F;
            this.multiPickHash[i] = h1;

            // Natural 35°..70° embedded tilt distribution on ground impact!
            float tiltDeg = 35.0F + (((h3 >>> 4) & 255) / 255.0F) * 35.0F;
            this.embedTiltRad[i] = tiltDeg * Mth.DEG_TO_RAD;
            this.embedYawRad[i] = ang + (seed & 63) * 0.1F;
        }
    }

    /** Zero-allocation computation of the formation's live center into {@link #scratchCenter}. */
    public void computeLiveCenter(MyriadSwordFormationEntity entity, float partialTick) {
        if (entity.isSingleTarget()) {
            Entity locked = entity.getLockedTargetEntity();
            if (locked != null && locked.isAlive()) {
                this.scratchCenter[0] = (float) Mth.lerp(partialTick, locked.xo, locked.getX());
                this.scratchCenter[1] = (float) Mth.lerp(partialTick, locked.yo, locked.getY());
                this.scratchCenter[2] = (float) Mth.lerp(partialTick, locked.zo, locked.getZ());
                return;
            }
        }
        this.scratchCenter[0] = entity.getTargetX();
        this.scratchCenter[1] = entity.getTargetY();
        this.scratchCenter[2] = entity.getTargetZ();
    }

    /**
     * Zero-allocation computation of landing world position for sword {@code idx} into {@link #scratchLand}.
     * Preserves 100% of existing Single-Target (concentrated) vs Multi-Target (random mob/area) mechanics!
     */
    public void computeLandingWorld(MyriadSwordFormationEntity entity, int idx, float partialTick) {
        float c = this.scatterCos[idx];
        float s = this.scatterSin[idx];
        float rn = this.scatterRadNorm[idx];

        if (entity.isSingleTarget()) {
            float r = 0.22F + rn * ((float) MyriadSwordFormationEntity.SINGLE_TARGET_SPREAD - 0.22F);
            this.scratchLand[0] = this.scratchCenter[0] + c * r;
            this.scratchLand[1] = this.scratchCenter[1];
            this.scratchLand[2] = this.scratchCenter[2] + s * r;
            return;
        }

        int[] multiIds = entity.getMultiTargetIds();
        int h = this.multiPickHash[idx];
        if (multiIds.length > 0 && ((h >>> 12) & 3) != 0) {
            int chosenId = multiIds[Math.floorMod(h >>> 6, multiIds.length)];
            Entity mob = entity.level().getEntity(chosenId);
            if (mob != null && mob.isAlive()) {
                float r = 0.20F + rn * 1.15F;
                this.scratchLand[0] = (float) Mth.lerp(partialTick, mob.xo, mob.getX()) + c * r;
                this.scratchLand[1] = (float) Mth.lerp(partialTick, mob.yo, mob.getY());
                this.scratchLand[2] = (float) Mth.lerp(partialTick, mob.zo, mob.getZ()) + s * r;
                return;
            }
        }

        float r = Mth.sqrt(0.08F + rn * 0.92F) * ((float) MyriadSwordFormationEntity.MULTI_TARGET_RADIUS - 0.6F);
        this.scratchLand[0] = entity.getTargetX() + c * r;
        this.scratchLand[1] = entity.getTargetY();
        this.scratchLand[2] = entity.getTargetZ() + s * r;
    }
}
