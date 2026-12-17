package com.abyssalrpg.client.weapon.cultivation.frostsword;

import com.abyssalrpg.util.SmoothAnimMath;
import com.abyssalrpg.weapon.cultivation.frostsword.MyriadSwordFormationEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 60+ FPS Zero-Allocation **100-Sword Ye Shunguang Style** Renderer for **Vạn Kiếm Quy Tông (`MyriadSwordFormationEntity`)**:
 *  - **Struct-of-Arrays (`MyriadSword100State`):** Fixed 100-element primitive arrays (`float[100]` / `int[100]`),
 *    ZERO `new Vec3 / Matrix4f / Quaternionf / List` allocations inside `render()`!
 *  - **Nhịp A (`Ticks 0 -> 5`):** Blazing **Horizontal Lens-Flare Streak** (`#E8FBFF -> #5CE1FF`) + crisp expanding
 *    light-pulse ring + scattered 4-point **Star-Glints** behind the caster!
 *  - **Nhịp B (`Ticks 4 -> 10`):** **12 Core Wing Swords** (6 left + 6 right, `22°..115°`, `1.6..3.0b`) snap symmetrically
 *    behind the caster's shoulders, each trailing a `1.8b` outward **Radial Light Streak** (`4 ticks`), then ascending
 *    cleanly into the sky dome crest (`Ticks 20..30`).
 *  - **Nhịp C (`Ticks 32 -> 80`):** **88 Dome Array Swords** erupt in **4 concentric hemispherical dome rings**
 *    (`16 + 22 + 24 + 26 = 88`, total **`100`** swords!). Every sword materializes in 3 crisp stages:
 *      1. `0.00 -> 0.35`: Axial **Light Slit** + blazing **4-Point Cross Glint** at the hilt!
 *      2. `0.35 -> 0.85`: Rapid stretch `(0.25, 1.35, 0.25) -> (1.0, 1.0, 1.0)` + `-0.45b` recoil snap (`easeOutBack`)!
 *      3. `0.85 -> 1.00`: Synchronized target lock + high-frequency resonance `Mth.sin(exactAge * 2.8F + idx * 0.7F)`!
 *  - **Visual LOD:** Inner `28` blades (`12` Wings + `16` Ring 1) render full base + glowmask + streaks; outer `72` blades
 *    render crisp single-pass `FULL_BRIGHT` white-ice phantoms; early ground embeds dissolve smoothly to cap `<= 40` blades!
 */
public final class MyriadSwordFormationRenderer extends EntityRenderer<MyriadSwordFormationEntity> {
    private static final float MATERIALIZE_TICKS = 6.5F;
    private static final float EARLY_EMBED_HOLD_START = 9.0F;
    private static final float EARLY_EMBED_FADE_END = 14.5F;

    // Zero-allocation reusable SoA state + math scratch registers (no heap allocations per frame!)
    private static final MyriadSword100State SOA = new MyriadSword100State();
    private static final Vector3f SCRATCH_Y = new Vector3f();
    private static final Vector3f SCRATCH_REF = new Vector3f();
    private static final Vector3f SCRATCH_X = new Vector3f();
    private static final Vector3f SCRATCH_Z = new Vector3f();
    private static final Matrix3f SCRATCH_MAT = new Matrix3f();
    private static final Quaternionf SCRATCH_Q = new Quaternionf();

    public MyriadSwordFormationRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.0F;
    }

    @Override
    public boolean shouldRender(MyriadSwordFormationEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        return frustum.isVisible(entity.getBoundingBoxForCulling());
    }

    @Override
    public void render(MyriadSwordFormationEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        float exactAge = entity.getFormationAge() + partialTick;
        if (exactAge >= MyriadSwordFormationEntity.TOTAL_DURATION) return;

        SOA.ensureInitialized(entity);
        SOA.computeLiveCenter(entity, partialTick);

        double ox = Mth.lerp(partialTick, entity.xo, entity.getX());
        double oy = Mth.lerp(partialTick, entity.yo, entity.getY());
        double oz = Mth.lerp(partialTick, entity.zo, entity.getZ());

        float relCx = (float) (SOA.scratchCenter[0] - ox);
        float relCy = (float) (SOA.scratchCenter[1] - oy);
        float relCz = (float) (SOA.scratchCenter[2] - oz);

        float skyCx = relCx;
        float skyCy = relCy + MyriadSwordFormationEntity.SKY_ALTITUDE;
        float skyCz = relCz;

        Entity owner = entity.level().getEntity(entity.getOwnerId());
        float yawRad = entity.getCastYaw() * Mth.DEG_TO_RAD;
        float fwdX = -Mth.sin(yawRad);
        float fwdZ = Mth.cos(yawRad);
        float rightX = -Mth.cos(yawRad);
        float rightZ = -Mth.sin(yawRad);

        float ownerRelX = owner != null ? (float) (Mth.lerp(partialTick, owner.xo, owner.getX()) - ox) : skyCx;
        float ownerRelY = owner != null ? (float) (Mth.lerp(partialTick, owner.yo, owner.getY()) - oy) : relCy;
        float ownerRelZ = owner != null ? (float) (Mth.lerp(partialTick, owner.zo, owner.getZ()) - oz) : skyCz;

        float dissolve = exactAge >= MyriadSwordFormationEntity.PHASE_4_END
                ? Mth.clamp((exactAge - MyriadSwordFormationEntity.PHASE_4_END) / 12.0F, 0.0F, 1.0F)
                : 0.0F;
        float aliveAlpha = 1.0F - dissolve;

        // 1. NHỊP A — XUNG CHỚP KHAI ẤN (`Ticks 0 -> 8`): Horizontal Lens-Flare Streak + Light Pulse + 4-Point Star Glints!
        if (exactAge < 10.0F && owner != null) {
            renderBeatASealFlash(poseStack, bufferSource, exactAge,
                    ownerRelX - fwdX * 0.55F, ownerRelY + 1.48F, ownerRelZ - fwdZ * 0.55F,
                    fwdX, fwdZ, rightX, rightZ);
        }

        // 2. PRIMARY REAL BĂNG HỒN CỔ KIẾM (spins behind caster -> rockets up to sky dome heart -> merges into Colossal Sword!)
        if (exactAge < MyriadSwordFormationEntity.PHASE_3_END + 3.0F) {
            renderPrimarySword(entity, exactAge, owner != null,
                    ownerRelX, ownerRelY, ownerRelZ, fwdX, fwdZ, skyCx, skyCy, skyCz,
                    poseStack, bufferSource);
        }

        // 3. ALL 100 YE SHUNGUANG SWORDS (Nhịp B: 12 Core Wings + Nhịp C: 88 Dome Array in 4 Rings -> Phase 3 Barrage!)
        if (exactAge >= 3.8F) {
            render100YeShunguangSwords(entity, partialTick, exactAge, dissolve,
                    owner != null, ownerRelX, ownerRelY, ownerRelZ,
                    fwdX, fwdZ, rightX, rightZ,
                    skyCx, skyCy, skyCz, ox, oy, oz,
                    poseStack, bufferSource);
        }

        // 4. PHASE 4 — 4.85x COLOSSAL HEAVENLY GREATSWORD PLUNGING 54 BLOCKS STRAIGHT DOWN INTO TARGET!
        if (exactAge >= MyriadSwordFormationEntity.PHASE_3_END) {
            renderPhase4ColossalSword(entity, exactAge, dissolve, aliveAlpha, relCx, relCy, relCz, poseStack, bufferSource);
        }
    }

    /**
     * Nhịp A (`Ticks 0 -> 8`): Blazing horizontal lens-flare streak (`#E8FBFF -> #5CE1FF`) cutting behind
     * the caster's shoulders + fast thin light shockwave pulse + scattered 4-point star-glints!
     */
    private static void renderBeatASealFlash(PoseStack poseStack, MultiBufferSource buffers, float exactAge,
                                             float cx, float cy, float cz,
                                             float fwdX, float fwdZ, float rightX, float rightZ) {
        VertexConsumer vc = buffers.getBuffer(FrostSwordVfxRenderer.RIBBON_EYES);
        PoseStack.Pose pose = poseStack.last();

        // 1) Razor-sharp Horizontal Lens-Flare Streak (`Ticks 0 -> 5.5`)
        if (exactAge <= 5.5F) {
            float f = exactAge / 5.5F;
            float expand = SmoothAnimMath.easeOutQuart(Mth.clamp(exactAge / 2.2F, 0.0F, 1.0F));
            float fade = 1.0F - f * f;
            float halfLen = Mth.lerp(expand, 0.55F, 5.6F);
            float coreH = Mth.lerp(f, 0.14F, 0.025F);
            float haloH = Mth.lerp(f, 0.42F, 0.08F);

            int haloA = Mth.clamp(Math.round(fade * 185.0F), 0, 210);
            int coreA = Mth.clamp(Math.round(fade * 255.0F), 0, 255);

            // Outer cyan halo diamond streak (#5CE1FF)
            emitDiamondFlare(vc, pose, cx, cy, cz, rightX, 0.0F, rightZ, 0.0F, 1.0F, 0.0F,
                    halfLen, haloH, 92, 225, 255, haloA);
            // Blazing pure ice-white inner razor core (#E8FBFF)
            emitDiamondFlare(vc, pose, cx, cy, cz, rightX, 0.0F, rightZ, 0.0F, 1.0F, 0.0F,
                    halfLen * 0.85F, coreH, 232, 251, 255, coreA);
            // Secondary cross-plane along forward/up so lens-flare reads even from side camera angles!
            emitDiamondFlare(vc, pose, cx, cy, cz, rightX, 0.0F, rightZ, fwdX, 0.0F, fwdZ,
                    halfLen * 0.80F, coreH * 1.1F, 232, 251, 255, coreA);
            // Center blazing 4-point star burst
            draw4PointStarGlint(vc, pose, cx, cy, cz, rightX, rightZ, fwdX, fwdZ,
                    1.15F * (0.4F + 0.6F * expand), fade);
        }

        // 2) Crisp thin expanding pure light shockwave pulse (`Ticks 0 -> 6.5`, vertical behind caster, NOT a magic rune circle!)
        if (exactAge <= 6.5F) {
            float rf = exactAge / 6.5F;
            float rEase = SmoothAnimMath.easeOutCubic(rf);
            float radius = Mth.lerp(rEase, 0.35F, 4.4F);
            float thickness = Mth.lerp(rf, 0.16F, 0.03F);
            int ringA = Mth.clamp(Math.round((1.0F - rf) * (1.0F - rf) * 215.0F), 0, 225);
            if (ringA > 4) {
                int segs = 24;
                for (int s = 0; s < segs; s++) {
                    float a0 = (s / (float) segs) * Mth.TWO_PI;
                    float a1 = ((s + 1) / (float) segs) * Mth.TWO_PI;
                    float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
                    float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
                    float rIn = Math.max(0.05F, radius - thickness);
                    float rOut = radius + thickness;

                    vc.addVertex(pose, cx + rightX * (c0 * rIn), cy + s0 * rIn, cz + rightZ * (c0 * rIn))
                            .setColor(232, 251, 255, ringA).setUv(0.5F, 0.5F)
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
                    vc.addVertex(pose, cx + rightX * (c0 * rOut), cy + s0 * rOut, cz + rightZ * (c0 * rOut))
                            .setColor(92, 225, 255, 0).setUv(0.5F, 0.5F)
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
                    vc.addVertex(pose, cx + rightX * (c1 * rOut), cy + s1 * rOut, cz + rightZ * (c1 * rOut))
                            .setColor(92, 225, 255, 0).setUv(0.5F, 0.5F)
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
                    vc.addVertex(pose, cx + rightX * (c1 * rIn), cy + s1 * rIn, cz + rightZ * (c1 * rIn))
                            .setColor(232, 251, 255, ringA).setUv(0.5F, 0.5F)
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
                }
            }
        }

        // 3) 10 scattered shimmering 4-point star-glints twinkling around caster (`Ticks 0.5 -> 9.5`)
        for (int s = 0; s < 10; s++) {
            float startT = 0.4F + (s * 0.45F);
            float localT = exactAge - startT;
            if (localT < 0.0F || localT > 5.0F) continue;
            float pulse = Mth.sin((localT / 5.0F) * Mth.PI);
            float ang = s * 2.39996F; // Golden-angle spread
            float dist = 1.1F + (s % 4) * 0.55F;
            float sx = cx + rightX * (Mth.cos(ang) * dist) - fwdX * (0.25F * (s % 3));
            float sy = cy + Mth.sin(ang) * dist * 0.72F + 0.25F;
            float sz = cz + rightZ * (Mth.cos(ang) * dist) - fwdZ * (0.25F * (s % 3));
            draw4PointStarGlint(vc, pose, sx, sy, sz, rightX, rightZ, fwdX, fwdZ, 0.34F * pulse, pulse);
        }
    }

    private static void renderPrimarySword(MyriadSwordFormationEntity entity, float exactAge, boolean hasOwner,
                                           float ownerRelX, float ownerRelY, float ownerRelZ,
                                           float fwdX, float fwdZ, float skyCx, float skyCy, float skyCz,
                                           PoseStack poseStack, MultiBufferSource bufferSource) {
        float mergeFade = exactAge >= MyriadSwordFormationEntity.PHASE_3_END
                ? 1.0F - Mth.clamp((exactAge - MyriadSwordFormationEntity.PHASE_3_END) / 3.0F, 0.0F, 1.0F)
                : 1.0F;

        float backX = ownerRelX - fwdX * 0.62F;
        float backY = ownerRelY + 1.45F + SmoothAnimMath.easeOutBack(Mth.clamp(exactAge / 10.0F, 0.0F, 1.0F)) * 0.90F;
        float backZ = ownerRelZ - fwdZ * 0.62F;

        float highX = skyCx;
        float highY = skyCy + 2.6F + Mth.sin(exactAge * 0.22F) * 0.35F;
        float highZ = skyCz;

        float px, py, pz, pScale, flipDeg, spinDeg;
        if (exactAge < 18.0F && hasOwner) {
            px = backX;
            py = backY;
            pz = backZ;
            pScale = 1.32F * Mth.clamp(exactAge / 5.0F, 0.25F, 1.0F);
            flipDeg = 0.0F;
            spinDeg = exactAge * 20.0F;
        } else if (exactAge < 26.0F && hasOwner) {
            float asc = SmoothAnimMath.easeInOutCubic((exactAge - 18.0F) / 8.0F);
            px = Mth.lerp(asc, backX, highX);
            py = Mth.lerp(asc, backY, highY);
            pz = Mth.lerp(asc, backZ, highZ);
            pScale = Mth.lerp(asc, 1.32F, 2.75F);
            flipDeg = asc * 180.0F;
            spinDeg = 360.0F + asc * 180.0F;
            drawCrossedSkyStreak(poseStack, bufferSource, px, py, pz,
                    highX - backX, highY - backY, highZ - backZ, 9.5F, 0.24F);
        } else {
            px = highX;
            py = highY;
            pz = highZ;
            pScale = 2.75F;
            flipDeg = 180.0F;
            spinDeg = (exactAge - 26.0F) * 3.5F;
        }

        if (mergeFade > 0.03F && pScale > 0.05F) {
            poseStack.pushPose();
            poseStack.translate(px, py, pz);
            poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getCastYaw() + spinDeg));
            poseStack.mulPose(Axis.XP.rotationDegrees(flipDeg));
            poseStack.scale(pScale, pScale, pScale);
            poseStack.translate(0.0F, -0.45F, 0.0F);
            FrostSoulSwordGeoRenderer.renderWorldSwordDirect(
                    poseStack, bufferSource, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    false, mergeFade, 1.0F, true
            );
            poseStack.popPose();
        }
    }

    /**
     * Zero-Allocation Single-Loop 100-Sword Ye Shunguang Renderer:
     *  - `idx 0..11`: 12 Core Wing Swords behind caster -> ascend into sky dome crest (`20..30`).
     *  - `idx 12..99`: 88 Hemispherical Dome Array Swords in 4 concentric rings (`16 + 22 + 24 + 26`).
     *  - Full 3-stage materialization per sword (`Light Slit + Cross Glint` -> `Stretch + Recoil easeOutBack` -> `Lock Resonance`).
     *  - Phase 3 dense outer-to-inner waterfall (`5–6` swords / `2` ticks) + early embed fade capping `<= 40` ground blades!
     */
    private static void render100YeShunguangSwords(MyriadSwordFormationEntity entity, float partialTick,
                                                   float exactAge, float dissolve, boolean hasOwner,
                                                   float ownerRelX, float ownerRelY, float ownerRelZ,
                                                   float fwdX, float fwdZ, float rightX, float rightZ,
                                                   float skyCx, float skyCy, float skyCz,
                                                   double ox, double oy, double oz,
                                                   PoseStack poseStack, MultiBufferSource bufferSource) {
        boolean singleMode = entity.isSingleTarget();
        float flightDur = MyriadSwordFormationEntity.SKY_FLIGHT_TICKS;
        float domeRot = -entity.getCastYaw() * Mth.DEG_TO_RAD + exactAge * 0.006F;
        float cosRot = Mth.cos(domeRot);
        float sinRot = Mth.sin(domeRot);

        PoseStack.Pose rootPose = poseStack.last();

        for (int idx = 0; idx < MyriadSword100State.VISUAL_SWORD_COUNT; idx++) {
            float spawnAt = SOA.spawnDelayTicks[idx];
            if (exactAge < spawnAt) continue;

            int ring = SOA.ringIndex[idx];
            boolean isWing = (ring == 0);
            boolean isCoreLod = (idx < MyriadSword100State.CORE_LOD_COUNT); // 28 inner/core full-glow vs 72 outer 1-pass LOD!

            float ageSinceSpawn = exactAge - spawnAt;
            float progress = Mth.clamp(ageSinceSpawn / MATERIALIZE_TICKS, 0.0F, 1.0F);
            float launchTick = SOA.launchTicks[idx];

            // Compute zero-allocation landing target relative to entity origin
            SOA.computeLandingWorld(entity, idx, partialTick);
            float landX = (float) (SOA.scratchLand[0] - ox);
            float landY = (float) (SOA.scratchLand[1] - oy) + 0.14F;
            float landZ = (float) (SOA.scratchLand[2] - oz);

            // Rotate dome local coordinates around sky center
            float dlx = SOA.domeLocalX[idx];
            float dlz = SOA.domeLocalZ[idx];
            float rotDomeX = skyCx + (dlx * cosRot - dlz * sinRot);
            float rotDomeY = skyCy + SOA.domeLocalY[idx];
            float rotDomeZ = skyCz + (dlx * sinRot + dlz * cosRot);

            // Base perched position (Wing swords start behind caster's shoulders, then soar smoothly into sky dome at ticks 20..30!)
            float perchX, perchY, perchZ;
            float baseScale;
            if (isWing && hasOwner && exactAge < 30.0F) {
                float wBackX = ownerRelX - fwdX * SOA.wingBackOffset[idx] + rightX * SOA.wingSideOffset[idx];
                float wBackY = ownerRelY + SOA.wingHeightOffset[idx];
                float wBackZ = ownerRelZ - fwdZ * SOA.wingBackOffset[idx] + rightZ * SOA.wingSideOffset[idx];

                if (exactAge < 20.0F) {
                    perchX = wBackX;
                    perchY = wBackY;
                    perchZ = wBackZ;
                    baseScale = 1.05F;
                } else {
                    float asc = SmoothAnimMath.easeInOutCubic((exactAge - 20.0F) / 10.0F);
                    perchX = Mth.lerp(asc, wBackX, rotDomeX);
                    perchY = Mth.lerp(asc, wBackY, rotDomeY);
                    perchZ = Mth.lerp(asc, wBackZ, rotDomeZ);
                    baseScale = Mth.lerp(asc, 1.05F, 2.55F);
                }
            } else {
                perchX = rotDomeX;
                perchY = rotDomeY;
                perchZ = rotDomeZ;
                // Grand sky scale (`2.55 -> 3.15`) so blades spaced 12 blocks apart across the 110b dome stay crisp & imposing!
                baseScale = isCoreLod ? 2.60F : (2.65F + ring * 0.14F);
            }

            // Direction vector toward target below
            float toX = landX - perchX;
            float toY = landY - perchY;
            float toZ = landZ - perchZ;
            float toLen = Mth.sqrt(toX * toX + toY * toY + toZ * toZ);
            if (toLen > 1e-4F) { toX /= toLen; toY /= toLen; toZ /= toLen; }
            else { toX = 0.0F; toY = -1.0F; toZ = 0.0F; }

            float curX, curY, curZ;
            float dirX, dirY, dirZ;
            float scaleX = baseScale, scaleY = baseScale, scaleZ = baseScale;
            float alpha;
            boolean drawMesh = true;

            if (exactAge < launchTick) {
                // =============================================================
                // PHASE 1–2: YE SHUNGUANG 3-STAGE MATERIALIZATION & TARGET LOCK
                // =============================================================
                // Orientation: Wing swords fan dramatically outward at birth, then lock cleanly onto target!
                if (isWing && hasOwner && exactAge < 22.0F) {
                    float sign = SOA.wingSign[idx];
                    float fanDirX = rightX * (sign * SOA.wingFanSin[idx]) + fwdX * 0.25F;
                    float fanDirY = SOA.wingFanCos[idx];
                    float fanDirZ = rightZ * (sign * SOA.wingFanSin[idx]) + fwdZ * 0.25F;
                    float lockBlend = SmoothAnimMath.smoothstep(Mth.clamp((exactAge - 14.0F) / 8.0F, 0.0F, 1.0F));
                    dirX = Mth.lerp(lockBlend, fanDirX, toX);
                    dirY = Mth.lerp(lockBlend, fanDirY, toY);
                    dirZ = Mth.lerp(lockBlend, fanDirZ, toZ);
                } else {
                    float aimBlend = SmoothAnimMath.smoothstep(Mth.clamp((progress - 0.55F) / 0.45F, 0.0F, 1.0F));
                    dirX = Mth.lerp(aimBlend, 0.0F, toX);
                    dirY = Mth.lerp(aimBlend, -1.0F, toY);
                    dirZ = Mth.lerp(aimBlend, 0.0F, toZ);
                }
                float dl = Mth.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ);
                if (dl > 1e-4F) { dirX /= dl; dirY /= dl; dirZ /= dl; }

                // Nhịp B: 1.8-block outward Radial Light Streak on each of the 12 Wing Swords (`4 ticks` crisp decay!)
                if (isWing && ageSinceSpawn <= 4.2F && hasOwner) {
                    float rf = ageSinceSpawn / 4.2F;
                    float sign = SOA.wingSign[idx];
                    float rdx = rightX * (sign * SOA.wingFanSin[idx]);
                    float rdy = SOA.wingFanCos[idx];
                    float rdz = rightZ * (sign * SOA.wingFanSin[idx]);
                    float rLen = 1.80F * (0.35F + 0.65F * SmoothAnimMath.easeOutQuart(rf));
                    drawCustomLightStreak(bufferSource.getBuffer(FrostSwordVfxRenderer.RIBBON_EYES), rootPose,
                            perchX + rdx * rLen, perchY + rdy * rLen, perchZ + rdz * rLen,
                            rdx, rdy, rdz, rLen, 0.11F * (1.0F - rf), (1.0F - rf));
                }

                if (progress < 0.35F) {
                    // STAGE 1 (`0.00 -> 0.35`): Razor-thin axial Light Slit + blazing 4-Point Cross Glint at hilt!
                    float p1 = progress / 0.35F;
                    float slitPulse = Mth.sin(p1 * Mth.PI);
                    float slitHalf = baseScale * (0.55F + 0.65F * p1);
                    VertexConsumer slitVc = bufferSource.getBuffer(FrostSwordVfxRenderer.RIBBON_EYES);
                    drawAxialLightSlit(slitVc, rootPose, perchX, perchY, perchZ, dirX, dirY, dirZ,
                            slitHalf, 0.075F * baseScale * (0.4F + 0.6F * slitPulse), 0.65F + 0.35F * slitPulse);
                    // Blazing 4-point star cross-glint right at the hilt!
                    float hiltX = perchX - dirX * (0.42F * baseScale);
                    float hiltY = perchY - dirY * (0.42F * baseScale);
                    float hiltZ = perchZ - dirZ * (0.42F * baseScale);
                    draw4PointStarGlint(slitVc, rootPose, hiltX, hiltY, hiltZ, rightX, rightZ, fwdX, fwdZ,
                            0.42F * baseScale * (0.5F + 0.5F * slitPulse), 0.95F);
                    drawMesh = false;
                    curX = perchX; curY = perchY; curZ = perchZ;
                    alpha = 0.0F;
                } else if (progress < 0.85F) {
                    // STAGE 2 (`0.35 -> 0.85`): Rapid spear stretch `(0.25, 1.35, 0.25) -> (1.0, 1.0, 1.0)`
                    // + `-0.45b` backward kick snapping cleanly into slot via `easeOutBack` overshoot!
                    float p2 = (progress - 0.35F) / 0.50F;
                    float snap = SmoothAnimMath.easeOutBack(p2);
                    float smooth = SmoothAnimMath.easeOutCubic(p2);

                    float sxFactor = Mth.clamp(Mth.lerp(snap, 0.25F, 1.0F), 0.20F, 1.15F);
                    float syFactor = Mth.clamp(Mth.lerp(snap, 1.35F, 1.0F), 0.88F, 1.40F);
                    scaleX = baseScale * sxFactor;
                    scaleY = baseScale * syFactor;
                    scaleZ = baseScale * sxFactor;

                    // Recoil `-0.45b` backward along blade axis then snap crisply forward with overshoot!
                    float recoil = (1.0F - snap) * 0.45F * (isWing ? 1.0F : 1.35F);
                    curX = perchX - dirX * recoil;
                    curY = perchY - dirY * recoil;
                    curZ = perchZ - dirZ * recoil;
                    alpha = (isCoreLod ? 0.92F : 0.78F) * Mth.clamp(0.45F + smooth * 0.55F, 0.0F, 1.0F);

                    // Residual fading hilt star-glint as blade locks in
                    if (p2 < 0.55F) {
                        float gFade = 1.0F - (p2 / 0.55F);
                        float hiltX = curX - dirX * (0.42F * scaleY);
                        float hiltY = curY - dirY * (0.42F * scaleY);
                        float hiltZ = curZ - dirZ * (0.42F * scaleY);
                        draw4PointStarGlint(bufferSource.getBuffer(FrostSwordVfxRenderer.RIBBON_EYES), rootPose,
                                hiltX, hiltY, hiltZ, rightX, rightZ, fwdX, fwdZ,
                                0.36F * baseScale * gFade, gFade);
                    }
                } else {
                    // STAGE 3 (`0.85 -> launch`): Synchronized target lock + high-frequency out-of-phase vibration!
                    float vib = Mth.sin(exactAge * 2.8F + idx * 0.7F) * (isWing ? 0.08F : 0.16F);
                    curX = perchX + dirX * vib;
                    curY = perchY + dirY * vib;
                    curZ = perchZ + dirZ * vib;
                    alpha = isCoreLod ? 0.92F : 0.76F;
                }
            } else if (exactAge < launchTick + flightDur) {
                // =============================================================
                // PHASE 3 IN-FLIGHT: DENSE SWIRLING 100-SWORD SKY WATERFALL!
                // =============================================================
                float f = (exactAge - launchTick) / flightDur;
                float ease = f * f * (1.75F - 0.75F * f);

                // Swirling tangential Bezier mid-control so the 100 swords converge like a spiral cascade!
                float swirlAng = SOA.domeAzimuthRad[idx] + 0.65F;
                float bulge = singleMode ? 1.8F : 2.8F;
                float ctrlX = (perchX + landX) * 0.5F + Mth.cos(swirlAng) * bulge;
                float ctrlY = Mth.lerp(0.36F, perchY, landY);
                float ctrlZ = (perchZ + landZ) * 0.5F + Mth.sin(swirlAng) * bulge;

                float u = 1.0F - ease;
                curX = u * u * perchX + 2.0F * u * ease * ctrlX + ease * ease * landX;
                curY = u * u * perchY + 2.0F * u * ease * ctrlY + ease * ease * landY;
                curZ = u * u * perchZ + 2.0F * u * ease * ctrlZ + ease * ease * landZ;

                dirX = 2.0F * u * (ctrlX - perchX) + 2.0F * ease * (landX - ctrlX);
                dirY = 2.0F * u * (ctrlY - perchY) + 2.0F * ease * (landY - ctrlY);
                dirZ = 2.0F * u * (ctrlZ - perchZ) + 2.0F * ease * (landZ - ctrlZ);

                float flyScale = Mth.lerp(ease, baseScale, 1.24F);
                scaleX = flyScale;
                scaleY = flyScale;
                scaleZ = flyScale;
                alpha = isCoreLod ? 0.94F : 0.80F;

                // Prioritize crisp long light streaks on wave-lead blades so the waterfall shines without blinding the screen!
                if (SOA.waveLead[idx]) {
                    drawCustomLightStreak(bufferSource.getBuffer(FrostSwordVfxRenderer.RIBBON_EYES), rootPose,
                            curX, curY, curZ, dirX, dirY, dirZ,
                            isCoreLod ? 9.2F : 6.8F, isCoreLod ? 0.16F : 0.11F, 0.92F);
                }
            } else {
                // =============================================================
                // EMBEDDED ON GROUND (`35°..70°`) WITH `<= 40` SIMULTANEOUS CAP!
                // =============================================================
                float sinceLand = exactAge - (launchTick + flightDur);
                int order = SOA.launchOrder[idx]; // 0..99 chronological landing order!
                boolean earlyDissolveSword = order < (MyriadSword100State.VISUAL_SWORD_COUNT - MyriadSword100State.MAX_SIMULTANEOUS_EMBEDDED);

                float embedFade = 1.0F;
                if (earlyDissolveSword) {
                    if (sinceLand >= EARLY_EMBED_FADE_END) {
                        continue; // Smoothly vanished well before ground density exceeds 40 blades!
                    }
                    if (sinceLand > EARLY_EMBED_HOLD_START) {
                        embedFade = 1.0F - (sinceLand - EARLY_EMBED_HOLD_START) / (EARLY_EMBED_FADE_END - EARLY_EMBED_HOLD_START);
                    }
                }

                float tiltRad = SOA.embedTiltRad[idx];
                float yawEmbed = SOA.embedYawRad[idx];
                float horiz = Mth.cos(tiltRad);
                dirX = Mth.cos(yawEmbed) * horiz;
                dirY = -Mth.sin(tiltRad);
                dirZ = Mth.sin(yawEmbed) * horiz;

                float embedScale = 1.22F;
                alpha = (isCoreLod ? 0.90F : 0.78F) * embedFade;

                if (dissolve <= 0.001F) {
                    curX = landX;
                    curY = landY + 0.58F;
                    curZ = landZ;
                    scaleX = scaleY = scaleZ = embedScale * (0.75F + 0.25F * embedFade);
                } else {
                    float dEase = dissolve * dissolve;
                    curX = landX;
                    curY = landY + 0.58F + dEase * 8.5F;
                    curZ = landZ;
                    dirX = 0.0F; dirY = 1.0F; dirZ = 0.0F;
                    alpha *= (1.0F - dissolve);
                    float dSc = embedScale * (1.0F - dissolve * 0.50F);
                    scaleX = scaleY = scaleZ = dSc;
                    if (alpha > 0.12F && SOA.waveLead[idx]) {
                        drawCustomLightStreak(bufferSource.getBuffer(FrostSwordVfxRenderer.RIBBON_EYES), rootPose,
                                curX, curY, curZ, 0.0F, 1.0F, 0.0F, 3.6F, 0.09F, alpha);
                    }
                }
            }

            if (!drawMesh || alpha <= 0.04F) continue;

            float dLen = Mth.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ);
            if (dLen < 1e-4F) { dirX = 0.0F; dirY = -1.0F; dirZ = 0.0F; }
            else { dirX /= dLen; dirY /= dLen; dirZ /= dLen; }

            SCRATCH_Y.set(dirX, dirY, dirZ);
            if (Math.abs(dirY) > 0.94F) SCRATCH_REF.set(1.0F, 0.0F, 0.0F);
            else SCRATCH_REF.set(0.0F, 1.0F, 0.0F);
            SCRATCH_X.set(SCRATCH_REF).cross(SCRATCH_Y).normalize();
            SCRATCH_Z.set(SCRATCH_X).cross(SCRATCH_Y).normalize();
            SCRATCH_MAT.setColumn(0, SCRATCH_X).setColumn(1, SCRATCH_Y).setColumn(2, SCRATCH_Z);
            SCRATCH_MAT.getNormalizedRotation(SCRATCH_Q);

            // Local axis scale applied BEFORE rotation in vertex space (zero shear distortion!)
            poseStack.pushPose();
            poseStack.translate(curX, curY, curZ);
            poseStack.mulPose(SCRATCH_Q);
            poseStack.scale(scaleX, scaleY, scaleZ);
            poseStack.translate(0.0F, -0.45F, 0.0F);
            FrostSoulSwordGeoRenderer.renderWorldSwordDirect(
                    poseStack, bufferSource, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    true, alpha, isCoreLod ? 1.0F : 0.70F, isCoreLod
            );
            poseStack.popPose();
        }
    }

    private static void renderPhase4ColossalSword(MyriadSwordFormationEntity entity, float exactAge,
                                                  float dissolve, float aliveAlpha,
                                                  float relCx, float relCy, float relCz,
                                                  PoseStack poseStack, MultiBufferSource bufferSource) {
        float p4 = exactAge - MyriadSwordFormationEntity.PHASE_3_END;
        float spawnIn = Mth.clamp(p4 / 2.5F, 0.0F, 1.0F);
        float dropFrac = Mth.clamp((p4 - 2.0F) / (MyriadSwordFormationEntity.PHASE_4_IMPACT_OFFSET - 2.0F), 0.0F, 1.0F);
        float dropEase = dropFrac * dropFrac * dropFrac;
        float startHeight = MyriadSwordFormationEntity.SKY_ALTITUDE + 4.0F;
        float giantY = relCy + Mth.lerp(dropEase, startHeight, 2.8F);

        float gx = relCx;
        float gy = giantY + dissolve * 4.5F;
        float gz = relCz;
        float gScale = Mth.lerp(dropEase, 4.85F, 3.40F) * spawnIn * (1.0F - dissolve * 0.45F);
        float gAlpha = 0.92F * spawnIn * aliveAlpha;

        if (dropFrac > 0.02F && dropFrac < 0.99F) {
            drawCrossedSkyStreak(poseStack, bufferSource, gx, gy + 1.5F, gz,
                    0.0F, -1.0F, 0.0F, 22.0F, 0.55F);
        }

        if (gAlpha > 0.03F) {
            poseStack.pushPose();
            poseStack.translate(gx, gy, gz);
            poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getCastYaw() + (1.0F - dropFrac) * 120.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(180.0F));
            poseStack.scale(gScale, gScale, gScale);
            poseStack.translate(0.0F, -0.45F, 0.0F);
            FrostSoulSwordGeoRenderer.renderWorldSwordDirect(
                    poseStack, bufferSource, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    true, gAlpha, 1.0F, true
            );
            poseStack.popPose();
        }
    }

    // =========================================================================
    // ZERO-ALLOCATION YE SHUNGUANG LIGHT STREAK, AXIAL SLIT & 4-POINT STAR GLINT PRIMITIVES
    // =========================================================================

    /** Razor-thin crossed axial Light Slit right along the sword's birth axis (`progress 0.0 -> 0.35`). */
    private static void drawAxialLightSlit(VertexConsumer vc, PoseStack.Pose pose,
                                           float cx, float cy, float cz,
                                           float dx, float dy, float dz,
                                           float halfLen, float width, float intensity) {
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-4F) return;
        float ndx = dx / len, ndy = dy / len, ndz = dz / len;
        SCRATCH_Y.set(ndx, ndy, ndz);
        if (Math.abs(ndy) > 0.94F) SCRATCH_REF.set(1.0F, 0.0F, 0.0F);
        else SCRATCH_REF.set(0.0F, 1.0F, 0.0F);
        SCRATCH_X.set(SCRATCH_REF).cross(SCRATCH_Y).normalize();
        SCRATCH_Z.set(SCRATCH_X).cross(SCRATCH_Y).normalize();

        int a = Mth.clamp(Math.round(intensity * 245.0F), 0, 255);
        emitDiamondFlare(vc, pose, cx, cy, cz, ndx, ndy, ndz, SCRATCH_X.x, SCRATCH_X.y, SCRATCH_X.z,
                halfLen, width, 232, 251, 255, a);
        emitDiamondFlare(vc, pose, cx, cy, cz, ndx, ndy, ndz, SCRATCH_Z.x, SCRATCH_Z.y, SCRATCH_Z.z,
                halfLen, width, 92, 225, 255, a);
    }

    /** Crisp 4-pointed diamond cross-star sparkle (`star-glint`) rendered on crossed planes for 360° readability! */
    private static void draw4PointStarGlint(VertexConsumer vc, PoseStack.Pose pose,
                                            float cx, float cy, float cz,
                                            float rightX, float rightZ, float fwdX, float fwdZ,
                                            float size, float intensity) {
        int a = Mth.clamp(Math.round(intensity * 255.0F), 0, 255);
        if (a <= 4 || size <= 0.01F) return;
        float thin = size * 0.16F;
        // Horizontal spike (right axis)
        emitDiamondFlare(vc, pose, cx, cy, cz, rightX, 0.0F, rightZ, 0.0F, 1.0F, 0.0F,
                size, thin, 232, 251, 255, a);
        // Vertical spike (up axis)
        emitDiamondFlare(vc, pose, cx, cy, cz, 0.0F, 1.0F, 0.0F, rightX, 0.0F, rightZ,
                size * 1.15F, thin, 232, 251, 255, a);
        // Depth spike (forward axis) so star stays bright even when looking down from high sky camera!
        emitDiamondFlare(vc, pose, cx, cy, cz, fwdX, 0.0F, fwdZ, rightX, 0.0F, rightZ,
                size * 0.90F, thin, 92, 225, 255, (a * 3) / 4);
    }

    /** Emits a crisp 4-vertex diamond flare quad centered at (cx, cy, cz) along main axis (ax,ay,az) and cross axis (bx,by,bz). */
    private static void emitDiamondFlare(VertexConsumer vc, PoseStack.Pose pose,
                                         float cx, float cy, float cz,
                                         float ax, float ay, float az,
                                         float bx, float by, float bz,
                                         float halfLen, float halfWidth,
                                         int r, int g, int b, int a) {
        vc.addVertex(pose, cx - ax * halfLen, cy - ay * halfLen, cz - az * halfLen)
                .setColor(r, g, b, 0).setUv(0.5F, 0.05F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, cx + bx * halfWidth, cy + by * halfWidth, cz + bz * halfWidth)
                .setColor(r, g, b, a).setUv(0.5F, 0.5F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, cx + ax * halfLen, cy + ay * halfLen, cz + az * halfLen)
                .setColor(r, g, b, 0).setUv(0.5F, 0.95F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, cx - bx * halfWidth, cy - by * halfWidth, cz - bz * halfWidth)
                .setColor(r, g, b, a).setUv(0.5F, 0.5F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    private static void drawCustomLightStreak(VertexConsumer vc, PoseStack.Pose pose,
                                              float x, float y, float z,
                                              float dx, float dy, float dz,
                                              float trailLen, float width, float intensity) {
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-4F || width <= 0.005F) return;
        float ndx = dx / len, ndy = dy / len, ndz = dz / len;

        SCRATCH_Y.set(ndx, ndy, ndz);
        if (Math.abs(ndy) > 0.94F) SCRATCH_REF.set(1.0F, 0.0F, 0.0F);
        else SCRATCH_REF.set(0.0F, 1.0F, 0.0F);
        SCRATCH_X.set(SCRATCH_REF).cross(SCRATCH_Y).normalize();
        SCRATCH_Z.set(SCRATCH_X).cross(SCRATCH_Y).normalize();

        float tailX = x - ndx * trailLen;
        float tailY = y - ndy * trailLen;
        float tailZ = z - ndz * trailLen;
        float tw = width * 0.20F;
        int headA = Mth.clamp(Math.round(intensity * 225.0F), 0, 240);

        emitStreakQuad(vc, pose, x, y, z, tailX, tailY, tailZ, SCRATCH_X.x, SCRATCH_X.y, SCRATCH_X.z, width, tw, headA);
        emitStreakQuad(vc, pose, x, y, z, tailX, tailY, tailZ, SCRATCH_Z.x, SCRATCH_Z.y, SCRATCH_Z.z, width, tw, headA);
    }

    private static void drawCrossedSkyStreak(PoseStack poseStack, MultiBufferSource buffers,
                                             float x, float y, float z,
                                             float dx, float dy, float dz,
                                             float trailLen, float width) {
        drawCustomLightStreak(buffers.getBuffer(FrostSwordVfxRenderer.RIBBON_EYES), poseStack.last(),
                x, y, z, dx, dy, dz, trailLen, width, 1.0F);
    }

    private static void emitStreakQuad(VertexConsumer vc, PoseStack.Pose pose,
                                       float x, float y, float z,
                                       float tx, float ty, float tz,
                                       float sx, float sy, float sz,
                                       float w, float tw, int headA) {
        vc.addVertex(pose, x - sx * w, y - sy * w, z - sz * w).setColor(168, 245, 255, headA).setUv(0.5F, 0.95F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x + sx * w, y + sy * w, z + sz * w).setColor(235, 252, 255, headA).setUv(0.5F, 0.95F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, tx + sx * tw, ty + sy * tw, tz + sz * tw).setColor(92, 225, 255, 0).setUv(0.5F, 0.05F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, tx - sx * tw, ty - sy * tw, tz - sz * tw).setColor(92, 225, 255, 0).setUv(0.5F, 0.05F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    @Override
    public ResourceLocation getTextureLocation(MyriadSwordFormationEntity entity) {
        return FrostSwordVfxRenderer.FORMATION_TEX;
    }
}
