package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.List;

import static com.abyssalrpg.client.renderer.vfx.KiritoVfxLut.*;

/**
 * Renderer gom batch duy nhất (**Single-Batch, Zero `pushPose/popPose`, Precomputed LUT, Distance LOD > 18b**)
 * cho **Night Sky Sword** chuẩn anime *Sword Art Online: Alicization — War of Underworld*:
 * - `[R]` **Night Sky Expansion (`Release Recollection — Dạ Không Chi Kiếm`, `R = 6.0b`):**
 *   1. **Ấn Ký Sacred Arts** (`#4A148C -> #9C27B0`) + **Starry Obsidian Domain**: mái vòm & màn sương bầu trời đêm
 *      bán trong suốt (`#050110`, `alpha 0.30` ở tâm mờ dần về `0.0` ở viền `R = 6.0b`) + **48 đốm ánh sáng vàng kim
 *      & trắng bạc (`#FFD54F`, `#FFFFFF`)** bay lơ lửng từ mặt đất lên (`Y: 0.2 -> 3.5b`) trước khi bị hút vào kiếm.
 *   2. **12 nhánh Rễ Cổ Thụ *Gigas Cedar* Vươn Vòm (`Towering Curved Obsidian Roots`)**: uốn cong tròn trịa, hữu cơ
 *      mọc từ vòng ấn (`R = 3.0 -> 5.8b`) **vươn cao lên không trung (`Y: 0.0 -> 3.4b`) và hơi khum vào trong** như
 *      tán rễ đại thụ khổng lồ (khi có địch trong vùng, 4 nhánh gần nhất tự động uốn cuộn trực tiếp quanh thân địch).
 *      Màu lõi đen tuyền (`#05000A`, `alpha 0.94`) kèm viền phản quang tím thẫm rất mảnh (`#4A148C`), vuốt nhọn mềm (`alpha -> 0.0`).
 *   3. **28 Sợi Tơ Ánh Sáng Vàng Kim Thanh Mảnh (`Slender Golden Incarnation Filaments`)**: độ dày `0.045b` thuôn
 *      nhọn về `0.008b`, độ cong & độ cao ngẫu nhiên tự nhiên xuất phát từ rìa vòng ấn và mục tiêu trúng đòn uốn xoắn
 *      mềm mại hội tụ thẳng vào lưỡi thanh *Night Sky Sword* đang cắm ở tâm (kèm bảo vệ camera near-plane).
 *   4. **Cột năng lượng xoáy trung tâm** mảnh (`r = 0.40b`) bốc thẳng từ thanh Night Sky Sword cắm ở tâm ấn ký.
 * - `[RMB]` **Vorpal Strike (`Đột Kích Hắc Ám`, `7.0b`):** giữ nguyên chuẩn anime.
 */
final class NightSkySkillRenderer {
    // Zero-allocation scratch arrays dùng riêng trên Render Thread cho 28 sợi tơ vàng kim & 12 rễ vòm cổ thụ!
    private static final int MAX_STREAM_PTS = BEZ_HI + 1;
    private static final float[] ST_X  = new float[MAX_STREAM_PTS];
    private static final float[] ST_Y  = new float[MAX_STREAM_PTS];
    private static final float[] ST_Z  = new float[MAX_STREAM_PTS];
    private static final float[] ST_SX = new float[MAX_STREAM_PTS];
    private static final float[] ST_SY = new float[MAX_STREAM_PTS];
    private static final float[] ST_SZ = new float[MAX_STREAM_PTS];
    private static final float[] ST_W  = new float[MAX_STREAM_PTS];
    private static final float[] ST_U  = new float[MAX_STREAM_PTS];
    private static final float[] ST_CF = new float[MAX_STREAM_PTS]; // camera near-plane fade

    private static final int MAX_ROOT_PTS = 18;
    private static final float[] RT_X   = new float[MAX_ROOT_PTS];
    private static final float[] RT_Y   = new float[MAX_ROOT_PTS];
    private static final float[] RT_Z   = new float[MAX_ROOT_PTS];
    private static final float[] RT_RX  = new float[MAX_ROOT_PTS];
    private static final float[] RT_RY  = new float[MAX_ROOT_PTS];
    private static final float[] RT_RZ  = new float[MAX_ROOT_PTS];
    private static final float[] RT_UX  = new float[MAX_ROOT_PTS];
    private static final float[] RT_UY  = new float[MAX_ROOT_PTS];
    private static final float[] RT_UZ  = new float[MAX_ROOT_PTS];
    private static final float[] RT_RAD = new float[MAX_ROOT_PTS];
    private static final int[]   RT_A   = new int[MAX_ROOT_PTS];

    static final class ExpansionDomain {
        final int playerId;
        final double cx, cy, cz;
        final float yawDeg, radius;
        final long startTick;
        final float durationTicks;
        // Danh sách tối đa 8 mục tiêu trong vùng 6.0b để các nhánh rễ gần nhất tự động uốn tới quấn thân!
        final int targetCount;
        final double[] targetX;
        final double[] targetY;
        final double[] targetZ;
        final float[] targetH;
        final int[] rootTargetIdx;

        ExpansionDomain(int playerId, double cx, double cy, double cz, float yawDeg, float radius,
                        long startTick, float durationTicks,
                        int targetCount, double[] targetX, double[] targetY, double[] targetZ,
                        float[] targetH, int[] rootTargetIdx) {
            this.playerId = playerId;
            this.cx = cx; this.cy = cy; this.cz = cz;
            this.yawDeg = yawDeg; this.radius = radius;
            this.startTick = startTick; this.durationTicks = durationTicks;
            this.targetCount = targetCount;
            this.targetX = targetX; this.targetY = targetY; this.targetZ = targetZ;
            this.targetH = targetH; this.rootTargetIdx = rootTargetIdx;
        }
    }

    static final class TargetRootWrap {
        final double x, y, z;
        final float targetHeight, seed;
        final long startTick;
        final float durationTicks;

        TargetRootWrap(double x, double y, double z, float targetHeight, float seed,
                       long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.targetHeight = targetHeight; this.seed = seed;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    static final class GoldenConvergenceStream {
        final int playerId;
        final double cx, cy, cz;
        final double sx, sy, sz;
        final float swirlSign, swirlRadius, peakExtraY, delayTicks, targetYOff;
        final long startTick;
        final float durationTicks;

        GoldenConvergenceStream(int playerId, double cx, double cy, double cz,
                                double sx, double sy, double sz,
                                float swirlSign, float swirlRadius, float peakExtraY,
                                float delayTicks, float targetYOff,
                                long startTick, float durationTicks) {
            this.playerId = playerId;
            this.cx = cx; this.cy = cy; this.cz = cz;
            this.sx = sx; this.sy = sy; this.sz = sz;
            this.swirlSign = swirlSign; this.swirlRadius = swirlRadius;
            this.peakExtraY = peakExtraY; this.delayTicks = delayTicks;
            this.targetYOff = targetYOff;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    static final class VorpalStrikeEffect {
        final double ox, oy, oz;
        final float yawDeg, length;
        final long startTick;
        final float durationTicks;

        VorpalStrikeEffect(double ox, double oy, double oz, float yawDeg, float length,
                           long startTick, float durationTicks) {
            this.ox = ox; this.oy = oy; this.oz = oz;
            this.yawDeg = yawDeg; this.length = length;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private NightSkySkillRenderer() {}

    // ═════════════════════════════════════════════════════════════════════════
    // PASS 1: SINGLE-BATCH SOLID / TRANSLUCENT 3D MESHES (0 pushPose/popPose!)
    // ═════════════════════════════════════════════════════════════════════════

    static void renderSolidBatch(Matrix4f viewMat, VertexConsumer vc, Camera camera, Vec3 camPos,
                                 double now, float partialTick,
                                 List<ExpansionDomain> domains,
                                 List<TargetRootWrap> targetRoots,
                                 List<GoldenConvergenceStream> streams,
                                 List<VorpalStrikeEffect> vorpals) {
        if (!domains.isEmpty())     renderDomainsSolid(viewMat, vc, camera, camPos, now, partialTick, domains);
        if (!targetRoots.isEmpty()) renderTargetRootsSolid(viewMat, vc, camera, camPos, now, targetRoots);
        if (!streams.isEmpty())     renderGoldenConvergence(viewMat, vc, camera, camPos, now, partialTick, streams, false);
        if (!vorpals.isEmpty())     renderVorpalSolid(viewMat, vc, camera, camPos, now, vorpals);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // PASS 2: SINGLE-BATCH ADDITIVE ANIME GLOW (0 pushPose/popPose!)
    // ═════════════════════════════════════════════════════════════════════════

    static void renderGlowBatch(Matrix4f viewMat, VertexConsumer vc, Camera camera, Vec3 camPos,
                                double now, float partialTick,
                                List<ExpansionDomain> domains,
                                List<GoldenConvergenceStream> streams,
                                List<VorpalStrikeEffect> vorpals) {
        if (!domains.isEmpty()) renderDomainsGlow(viewMat, vc, camera, camPos, now, partialTick, domains);
        if (!streams.isEmpty()) renderGoldenConvergence(viewMat, vc, camera, camPos, now, partialTick, streams, true);
        if (!vorpals.isEmpty()) renderVorpalGlow(viewMat, vc, camera, camPos, now, vorpals);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 1. NIGHT SKY EXPANSION — STARRY OBSIDIAN DOMAIN (VEIL + 32 STARS)
    //    + SACRED ARTS SIGIL + 14 JAGGED GIGAS CEDAR ROOTS + SLENDER 0.4b SPIRE
    // ─────────────────────────────────────────────────────────────────────────

    private static void renderDomainsSolid(Matrix4f mat, VertexConsumer vc, Camera camera, Vec3 camPos,
                                           double now, float partialTick, List<ExpansionDomain> domains) {
        Minecraft mc = Minecraft.getInstance();
        for (int idx = 0; idx < domains.size(); idx++) {
            ExpansionDomain d = domains.get(idx);
            float age = Mth.clamp((float) ((now - d.startTick) / d.durationTicks), 0.0F, 1.0F);
            float fade = SmoothAnimMath.envelope(age, 0.09F, 0.72F);
            if (fade <= 0.01F) continue;
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, d.cx, d.cy + 1.8, d.cz, d.radius + 2.0, MAX_VFX_DIST)) continue;

            boolean lowLod = isFarLod(camPos, d.cx, d.cy, d.cz);
            float bx = (float) (d.cx - camPos.x);
            float by = (float) (d.cy - camPos.y);
            float bz = (float) (d.cz - camPos.z);

            float sigilExpand = SmoothAnimMath.easeOutBack(Mth.clamp(age / 0.22F, 0.0F, 1.0F));
            float domainR = d.radius * Mth.clamp(sigilExpand, 0.08F, 1.03F);

            // Vị trí thanh Night Sky Sword cắm thẳng đứng ngay trước mặt người chơi
            float px = bx, py = by + 0.14F, pz = bz;
            if (mc.level != null) {
                Entity e = mc.level.getEntity(d.playerId);
                if (e != null) {
                    float yawRad = Mth.rotLerp(partialTick, e.yRotO, e.getYRot()) * Mth.DEG_TO_RAD;
                    px = (float) (Mth.lerp(partialTick, e.xo, e.getX()) - Mth.sin(yawRad) * 0.45 - camPos.x);
                    py = (float) (Mth.lerp(partialTick, e.yo, e.getY()) + 0.16 - camPos.y);
                    pz = (float) (Mth.lerp(partialTick, e.zo, e.getZ()) + Mth.cos(yawRad) * 0.45 - camPos.z);
                }
            }

            // A. Starry Obsidian Domain (#050110, alpha 0.30 ở tâm mờ dần mượt về 0.0 tại mép R = 6.0b):
            //    Gồm lớp nền đêm sát đất + mái vòm bầu trời đêm bán trong suốt uốn cong mềm phủ trên tán rễ!
            int veilSegs = lowLod ? 12 : 24;
            float[] vCos = lowLod ? RING12_COS : RING24_COS;
            float[] vSin = lowLod ? RING12_SIN : RING24_SIN;
            float veilY = by + 0.024F;
            float rHub = 0.08F;
            float rMid = domainR * 0.56F;
            int aCenter = Mth.clamp(Math.round(77.0F * fade), 0, 79); // đúng chuẩn alpha = 0.30 (77/255)!
            int aMid    = Mth.clamp(Math.round(52.0F * fade), 0, 54); // mờ dần êm mượt -> 0.0 ở mép ngoài!

            for (int i = 0; i < veilSegs; i++) {
                float c0 = vCos[i], s0 = vSin[i];
                float c1 = vCos[i + 1], s1 = vSin[i + 1];
                addSolidGradQuad(vc, mat,
                        bx + c0 * rHub, veilY, bz + s0 * rHub,
                        bx + c1 * rHub, veilY, bz + s1 * rHub,
                        bx + c1 * rMid, veilY, bz + s1 * rMid,
                        bx + c0 * rMid, veilY, bz + s0 * rMid,
                        RGB_NIGHT_VEIL[0], RGB_NIGHT_VEIL[1], RGB_NIGHT_VEIL[2], aCenter,
                        RGB_NIGHT_VEIL[0], RGB_NIGHT_VEIL[1], RGB_NIGHT_VEIL[2], aMid);
                addSolidGradQuad(vc, mat,
                        bx + c0 * rMid,    veilY, bz + s0 * rMid,
                        bx + c1 * rMid,    veilY, bz + s1 * rMid,
                        bx + c1 * domainR, veilY, bz + s1 * domainR,
                        bx + c0 * domainR, veilY, bz + s0 * domainR,
                        RGB_NIGHT_VEIL[0], RGB_NIGHT_VEIL[1], RGB_NIGHT_VEIL[2], aMid,
                        RGB_NIGHT_VEIL[0], RGB_NIGHT_VEIL[1], RGB_NIGHT_VEIL[2], 0);
            }

            // Mái vòm bầu trời đêm bán trong suốt (#050110, alpha 0.30 trên đỉnh vòm mờ mượt về 0.0 ở viền R = 6.0b)
            int domeBands = lowLod ? 3 : 4;
            float domeH = 3.65F * SmoothAnimMath.easeOutQuart(Mth.clamp(age / 0.28F, 0.0F, 1.0F));
            for (int b = 0; b < domeBands; b++) {
                float e0 = (Mth.HALF_PI * b) / domeBands;
                float e1 = (Mth.HALF_PI * (b + 1)) / domeBands;
                float rad0 = domainR * Mth.cos(e0);
                float rad1 = domainR * Mth.cos(e1);
                float y0 = by + 0.04F + domeH * Mth.sin(e0);
                float y1 = by + 0.04F + domeH * Mth.sin(e1);
                float f0 = Mth.sin(e0);
                float f1 = Mth.sin(e1);
                int da0 = Mth.clamp(Math.round(76.0F * f0 * f0 * fade), 0, 77);
                int da1 = Mth.clamp(Math.round(76.0F * f1 * f1 * fade), 0, 77);
                if (da0 <= 0 && da1 <= 0) continue;

                for (int i = 0; i < veilSegs; i++) {
                    float c0 = vCos[i], s0 = vSin[i];
                    float c1 = vCos[i + 1], s1 = vSin[i + 1];
                    addSolidGradQuad(vc, mat,
                            bx + c0 * rad0, y0, bz + s0 * rad0,
                            bx + c1 * rad0, y0, bz + s1 * rad0,
                            bx + c1 * rad1, y1, bz + s1 * rad1,
                            bx + c0 * rad1, y1, bz + s0 * rad1,
                            RGB_NIGHT_VEIL[0], RGB_NIGHT_VEIL[1], RGB_NIGHT_VEIL[2], da0,
                            RGB_NIGHT_VEIL[0], RGB_NIGHT_VEIL[1], RGB_NIGHT_VEIL[2], da1);
                }
            }

            // B. Ấn Ký Thần Thánh Thuật (SAO Sacred Arts Sigil) màu tím thẫm (#4A148C -> #9C27B0, alpha ~0.55) trên mặt đất!
            float sigilSpin = (float) ((now - d.startTick) * 0.028);
            int sigilA = Mth.clamp(Math.round(145.0F * fade), 0, 160);
            emitSacredArtsSigil(vc, mat, bx, by + 0.050F, bz,
                    1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F,
                    domainR, sigilSpin, sigilA, RGB_SIGIL_DEEP, RGB_SIGIL_BRIGHT, false, lowLod);

            // C. 48 Đốm Ánh Sáng Ký Ức Vàng Kim & Trắng Bạc (#FFD54F, #FFFFFF):
            //    Bay lơ lửng từ mặt đất lên (Y: 0.2 -> 3.5b) rồi xoáy cong hội tụ dần vào thanh Night Sky Sword!
            float riseProg = SmoothAnimMath.easeOutCubic(Mth.clamp(age / 0.56F, 0.0F, 1.0F));
            float pullProg = SmoothAnimMath.easeInOutCubic(Mth.clamp((age - 0.40F) / 0.60F, 0.0F, 1.0F));
            float orbExpand = SmoothAnimMath.easeOutQuart(Mth.clamp(age / 0.18F, 0.0F, 1.0F));
            int orbStep = lowLod ? 2 : 1;
            for (int s = 0; s < NIGHT_ORB_COUNT; s += orbStep) {
                float phase = NIGHT_ORB_PHASE[s];
                float az = NIGHT_ORB_AZ[s]
                        + (float) ((now - d.startTick) * (0.032 + (s % 4) * 0.008))
                        + pullProg * 1.65F;
                float baseR = NIGHT_ORB_RAD[s] * orbExpand;
                float curR = Mth.lerp(pullProg, baseR, 0.14F);
                float bob = 0.10F * Mth.sin((float) (now * 0.18 + phase));
                float risenY = Mth.clamp(Mth.lerp(riseProg, NIGHT_ORB_Y0[s], NIGHT_ORB_Y1[s]) + bob, 0.20F, 3.50F);
                float targetOrbY = (py - by) + 0.48F + (s % 5) * 0.09F;
                float orbLocalY = Mth.lerp(pullProg * pullProg, risenY, targetOrbY);

                float ox = Mth.lerp(pullProg * 0.85F, bx, px) + Mth.cos(az) * curR;
                float oy = by + orbLocalY;
                float oz = Mth.lerp(pullProg * 0.85F, bz, pz) + Mth.sin(az) * curR;

                // Bảo vệ camera near-plane: mờ mượt khi sát ống kính
                float camDistSq = ox * ox + oy * oy + oz * oz;
                if (camDistSq < 0.42F) continue;
                float camFade = SmoothAnimMath.smoothstep(Mth.clamp((Mth.sqrt(camDistSq) - 0.65F) / 0.65F, 0.0F, 1.0F));

                float twinkle = 0.66F + 0.34F * Mth.sin((float) (now * 0.34 + phase * 1.9F));
                float pullFade = 1.0F - SmoothAnimMath.smoothstep(Mth.clamp((pullProg - 0.82F) / 0.18F, 0.0F, 1.0F));
                int orbA = Mth.clamp(Math.round(238.0F * twinkle * fade * camFade * pullFade), 0, 245);
                if (orbA <= 3) continue;
                int[] col = NIGHT_ORB_GOLD[s] ? RGB_GOLD : RGB_SNOW_WHITE;
                float sz = NIGHT_ORB_SIZE[s] * (0.85F + 0.32F * twinkle) * (1.0F - pullProg * 0.32F);
                emitGlintCross(vc, mat, ox, oy, oz, sz, col, orbA);
            }

            // D. 12 Nhánh Rễ Cổ Thụ Gigas Cedar Vươn Vòm (#05000A alpha 0.94 + viền phản quang tím thẫm mảnh #4A148C):
            //    Mọc từ vòng ấn (R = 3.0 -> 5.8b), vươn cao lên không trung (Y: 0.0 -> 3.4b) và khum nhẹ vào trong;
            //    nếu có kẻ địch trong vùng, 4 nhánh gần nhất tự động uốn cuộn tròn trịa quanh thân địch!
            float rootGrow = SmoothAnimMath.easeOutQuart(Mth.clamp(age / 0.34F, 0.0F, 1.0F));
            float peakRootA = 240.0F * fade; // đúng chuẩn alpha = 0.94 (240/255)!
            for (int r = 0; r < GIGAS_ROOT_COUNT; r++) {
                int tIdx = (d.rootTargetIdx != null && r < d.rootTargetIdx.length) ? d.rootTargetIdx[r] : -1;
                if (tIdx >= 0 && tIdx < d.targetCount) {
                    float tx = (float) (d.targetX[tIdx] - camPos.x);
                    float ty = (float) (d.targetY[tIdx] - camPos.y);
                    float tz = (float) (d.targetZ[tIdx] - camPos.z);
                    emitCurvedEnemyBindingRoot(vc, mat, bx, by, bz, tx, ty, tz, d.targetH[tIdx],
                            GIGAS_ROOT_ANG[r], GIGAS_ROOT_START_R[r], GIGAS_ROOT_BASE_RAD[r],
                            rootGrow, r * 1.47F, lowLod, peakRootA);
                } else {
                    emitToweringCurvedGigasRoot(vc, mat, bx, by, bz,
                            GIGAS_ROOT_ANG[r], GIGAS_ROOT_START_R[r], GIGAS_ROOT_PEAK_Y[r],
                            GIGAS_ROOT_INWARD[r], GIGAS_ROOT_SWAY[r], GIGAS_ROOT_BASE_RAD[r],
                            rootGrow, lowLod, peakRootA);
                }
            }

            // E. Cột Kiếm Khí Đen-Tím mảnh (bán kính 0.40b) bốc thẳng từ thanh Night Sky Sword cắm ở tâm ấn ký!
            float pillarH = 7.4F * SmoothAnimMath.easeOutExpo(Mth.clamp(age / 0.24F, 0.0F, 1.0F));
            float spin = (float) ((now - d.startTick) * 0.38);
            int pSegs = lowLod ? 8 : 16;
            float pillarAlpha = 148.0F * fade;
            for (int ribbon = 0; ribbon < 2; ribbon++) {
                float phase = ribbon * Mth.PI + spin;
                for (int i = 0; i < pSegs; i++) {
                    float t0 = i / (float) pSegs;
                    float t1 = (i + 1) / (float) pSegs;
                    float y0 = py + t0 * pillarH;
                    float y1 = py + t1 * pillarH;
                    float r0 = Mth.lerp(t0, 0.40F, 0.04F);
                    float r1 = Mth.lerp(t1, 0.40F, 0.04F);
                    float a0 = phase + t0 * Mth.TWO_PI * 2.4F;
                    float a1 = phase + t1 * Mth.TWO_PI * 2.4F;
                    float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
                    float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
                    float env0 = Mth.sin(t0 * Mth.PI);
                    float env1 = Mth.sin(t1 * Mth.PI);
                    int alpha0 = Mth.clamp(Math.round(pillarAlpha * env0 * env0), 0, 165);
                    int alpha1 = Mth.clamp(Math.round(pillarAlpha * env1 * env1), 0, 165);
                    float bh0 = 0.42F * (0.45F + 0.55F * env0);
                    float bh1 = 0.42F * (0.45F + 0.55F * env1);

                    addSolidGradQuad(vc, mat,
                            px + c0 * r0, y0, pz + s0 * r0,
                            px + c0 * r0, y0 + bh0, pz + s0 * r0,
                            px + c1 * r1, y1 + bh1, pz + s1 * r1,
                            px + c1 * r1, y1, pz + s1 * r1,
                            RGB_ABYSS_ROOT[0], RGB_ABYSS_ROOT[1], RGB_ABYSS_ROOT[2], alpha0,
                            RGB_NIGHT_SKY[0], RGB_NIGHT_SKY[1], RGB_NIGHT_SKY[2], alpha1);
                }
            }
        }
    }

    private static void renderDomainsGlow(Matrix4f mat, VertexConsumer vc, Camera camera, Vec3 camPos,
                                          double now, float partialTick, List<ExpansionDomain> domains) {
        Minecraft mc = Minecraft.getInstance();
        for (int idx = 0; idx < domains.size(); idx++) {
            ExpansionDomain d = domains.get(idx);
            float age = Mth.clamp((float) ((now - d.startTick) / d.durationTicks), 0.0F, 1.0F);
            float fade = SmoothAnimMath.envelope(age, 0.09F, 0.70F);
            if (fade <= 0.01F) continue;
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, d.cx, d.cy + 3.5, d.cz, 6.5, MAX_VFX_DIST)) continue;

            boolean lowLod = isFarLod(camPos, d.cx, d.cy, d.cz);
            float px = (float) (d.cx - camPos.x);
            float py = (float) (d.cy + 0.14 - camPos.y);
            float pz = (float) (d.cz - camPos.z);
            if (mc.level != null) {
                Entity e = mc.level.getEntity(d.playerId);
                if (e != null) {
                    float yawRad = Mth.rotLerp(partialTick, e.yRotO, e.getYRot()) * Mth.DEG_TO_RAD;
                    px = (float) (Mth.lerp(partialTick, e.xo, e.getX()) - Mth.sin(yawRad) * 0.42 - camPos.x);
                    py = (float) (Mth.lerp(partialTick, e.yo, e.getY()) + 0.18 - camPos.y);
                    pz = (float) (Mth.lerp(partialTick, e.zo, e.getZ()) + Mth.cos(yawRad) * 0.42 - camPos.z);
                }
            }

            // Lõi sáng mảnh cột kiếm khí trung tâm bốc thẳng từ thanh Night Sky Sword (mờ về 0 ở 2 đầu!)
            float pillarH = 7.4F * SmoothAnimMath.easeOutExpo(Mth.clamp(age / 0.24F, 0.0F, 1.0F));
            float spin = (float) ((now - d.startTick) * 0.25);
            float cs = Mth.cos(spin), sn = Mth.sin(spin);
            int tiers = lowLod ? 6 : 12;
            float maxA = 160.0F * fade;

            for (int i = 0; i < tiers; i++) {
                float t0 = i / (float) tiers;
                float t1 = (i + 1) / (float) tiers;
                float y0 = py + t0 * pillarH;
                float y1 = py + t1 * pillarH;
                float w0 = Mth.lerp(t0, 0.25F, 0.025F);
                float w1 = Mth.lerp(t1, 0.25F, 0.025F);
                int a0 = Mth.clamp(Math.round(maxA * Mth.sin(t0 * Mth.PI)), 0, 170);
                int a1 = Mth.clamp(Math.round(maxA * Mth.sin(t1 * Mth.PI)), 0, 170);

                int r0 = Math.round(Mth.lerp(t0, RGB_GOLD[0], RGB_SIGIL_BRIGHT[0]));
                int g0 = Math.round(Mth.lerp(t0, RGB_GOLD[1], RGB_SIGIL_BRIGHT[1]));
                int b0 = Math.round(Mth.lerp(t0, RGB_GOLD[2], RGB_SIGIL_BRIGHT[2]));
                int r1 = Math.round(Mth.lerp(t1, RGB_GOLD[0], RGB_SIGIL_BRIGHT[0]));
                int g1 = Math.round(Mth.lerp(t1, RGB_GOLD[1], RGB_SIGIL_BRIGHT[1]));
                int b1 = Math.round(Mth.lerp(t1, RGB_GOLD[2], RGB_SIGIL_BRIGHT[2]));

                addBeamGradQuad(vc, mat,
                        px - cs * w0, y0, pz - sn * w0, px + cs * w0, y0, pz + sn * w0,
                        px + cs * w1, y1, pz + sn * w1, px - cs * w1, y1, pz - sn * w1,
                        t0 * 2.0F, t1 * 2.0F, r0, g0, b0, a0, r1, g1, b1, a1);
                addBeamGradQuad(vc, mat,
                        px + sn * w0, y0, pz - cs * w0, px - sn * w0, y0, pz + cs * w0,
                        px - sn * w1, y1, pz + cs * w1, px + sn * w1, y1, pz - cs * w1,
                        t0 * 2.0F, t1 * 2.0F, r0, g0, b0, a0, r1, g1, b1, a1);
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 2. 12 TOWERING CURVED OBSIDIAN ROOTS — RỄ CỔ THỤ GIGAS CEDAR VƯƠN VÒM
    //    (Lõi đen tuyền #05000A alpha 0.94 + viền phản quang tím mảnh #4A148C,
    //     R = 3.0 -> 5.8b, vươn cao Y: 0.0 -> 3.4b khum vào trong, 0% zigzag bẹt!)
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Dựng ống thân rễ cổ thụ tròn trịa 5 cạnh hữu cơ theo chuỗi điểm `RT_*` đã tính sẵn khung trực chuẩn
     * không xoắn (Parallel-Transport Frame) — Zero-Allocation, mượt ở mọi góc uốn vòm 3D!
     */
    private static void emitRoundedRootTubeFromScratch(VertexConsumer vc, Matrix4f mat, int count,
                                                       float centerX, float centerZ) {
        if (count < 2) return;

        // 1. Xây khung trực chuẩn (R, U) không xoắn bám sát tiếp tuyến 3D của thân rễ
        float prevRx = 0.0F, prevRy = 0.0F, prevRz = 0.0F;
        for (int i = 0; i < count; i++) {
            float tx, ty, tz;
            if (i == 0) {
                tx = RT_X[1] - RT_X[0]; ty = RT_Y[1] - RT_Y[0]; tz = RT_Z[1] - RT_Z[0];
            } else if (i == count - 1) {
                tx = RT_X[i] - RT_X[i - 1]; ty = RT_Y[i] - RT_Y[i - 1]; tz = RT_Z[i] - RT_Z[i - 1];
            } else {
                tx = RT_X[i + 1] - RT_X[i - 1]; ty = RT_Y[i + 1] - RT_Y[i - 1]; tz = RT_Z[i + 1] - RT_Z[i - 1];
            }
            float tLen = Mth.sqrt(tx * tx + ty * ty + tz * tz);
            if (tLen < 1e-5F) {
                tx = 0.0F; ty = 1.0F; tz = 0.0F;
            } else {
                tx /= tLen; ty /= tLen; tz /= tLen;
            }

            float rx, ry, rz;
            if (i == 0) {
                // Hướng tham chiếu hướng vào tâm vòng ấn -> đảm bảo trục R hướng vào mặt trong phản quang!
                float hx = centerX - RT_X[0], hy = 0.0F, hz = centerZ - RT_Z[0];
                float hLen = Mth.sqrt(hx * hx + hz * hz);
                if (hLen < 1e-4F) { hx = 1.0F; hz = 0.0F; } else { hx /= hLen; hz /= hLen; }
                // R = normalize(H - T * dot(H, T))
                float dot = hx * tx + hy * ty + hz * tz;
                rx = hx - tx * dot; ry = hy - ty * dot; rz = hz - tz * dot;
                float rLen = Mth.sqrt(rx * rx + ry * ry + rz * rz);
                if (rLen < 1e-4F) {
                    rx = -tz; ry = 0.0F; rz = tx;
                    rLen = Mth.sqrt(rx * rx + rz * rz);
                    if (rLen < 1e-4F) { rx = 1.0F; ry = 0.0F; rz = 0.0F; rLen = 1.0F; }
                }
                rx /= rLen; ry /= rLen; rz /= rLen;
            } else {
                // Parallel-Transport: chiếu prevR vuông góc với tiếp tuyến mới T -> không bao giờ bị xoắn gập!
                float dot = prevRx * tx + prevRy * ty + prevRz * tz;
                rx = prevRx - tx * dot; ry = prevRy - ty * dot; rz = prevRz - tz * dot;
                float rLen = Mth.sqrt(rx * rx + ry * ry + rz * rz);
                if (rLen < 1e-4F) {
                    rx = prevRx; ry = prevRy; rz = prevRz;
                } else {
                    rx /= rLen; ry /= rLen; rz /= rLen;
                }
            }
            // U = T × R
            float ux = ty * rz - tz * ry;
            float uy = tz * rx - tx * rz;
            float uz = tx * ry - ty * rx;

            RT_RX[i] = rx; RT_RY[i] = ry; RT_RZ[i] = rz;
            RT_UX[i] = ux; RT_UY[i] = uy; RT_UZ[i] = uz;
            prevRx = rx; prevRy = ry; prevRz = rz;
        }

        // 2. Phát 5 mặt vỏ cổ thụ tròn trịa màu đen tuyền (#05000A) + 1 dải viền phản quang tím thẫm cực mảnh (#4A148C)
        int cr = RGB_GIGAS_CORE[0], cg = RGB_GIGAS_CORE[1], cb = RGB_GIGAS_CORE[2];
        int rr = RGB_GIGAS_RIDGE[0], rg = RGB_GIGAS_RIDGE[1], rb = RGB_GIGAS_RIDGE[2];

        for (int i = 0; i < count - 1; i++) {
            int a0 = RT_A[i], a1 = RT_A[i + 1];
            if (a0 <= 2 && a1 <= 2) continue;
            float r0 = RT_RAD[i], r1 = RT_RAD[i + 1];

            for (int k = 0; k < 5; k++) {
                int kn = (k + 1) % 5;
                float c0 = PENTA_COS[k],  s0 = PENTA_SIN[k];
                float c1 = PENTA_COS[kn], s1 = PENTA_SIN[kn];

                float x00 = RT_X[i]     + (RT_RX[i]     * c0 + RT_UX[i]     * s0) * r0;
                float y00 = RT_Y[i]     + (RT_RY[i]     * c0 + RT_UY[i]     * s0) * r0;
                float z00 = RT_Z[i]     + (RT_RZ[i]     * c0 + RT_UZ[i]     * s0) * r0;

                float x01 = RT_X[i]     + (RT_RX[i]     * c1 + RT_UX[i]     * s1) * r0;
                float y01 = RT_Y[i]     + (RT_RY[i]     * c1 + RT_UY[i]     * s1) * r0;
                float z01 = RT_Z[i]     + (RT_RZ[i]     * c1 + RT_UZ[i]     * s1) * r0;

                float x11 = RT_X[i + 1] + (RT_RX[i + 1] * c1 + RT_UX[i + 1] * s1) * r1;
                float y11 = RT_Y[i + 1] + (RT_RY[i + 1] * c1 + RT_UY[i + 1] * s1) * r1;
                float z11 = RT_Z[i + 1] + (RT_RZ[i + 1] * c1 + RT_UZ[i + 1] * s1) * r1;

                float x10 = RT_X[i + 1] + (RT_RX[i + 1] * c0 + RT_UX[i + 1] * s0) * r1;
                float y10 = RT_Y[i + 1] + (RT_RY[i + 1] * c0 + RT_UY[i + 1] * s0) * r1;
                float z10 = RT_Z[i + 1] + (RT_RZ[i + 1] * c0 + RT_UZ[i + 1] * s0) * r1;

                // Bóng khối tròn nhẹ giữa các mặt vỏ cổ thụ (#05000A giữ đen tuyền sâu thẳm)
                int bump = (k == 0 || k == 4) ? 4 : (k == 1 || k == 3) ? 2 : 0;
                addSolidGradQuad(vc, mat, x00, y00, z00, x01, y01, z01, x11, y11, z11, x10, y10, z10,
                        cr + bump, cg, cb + bump + 1, a0,
                        cr + bump, cg, cb + bump + 1, a1);
            }

            // Viền phản quang tím thẫm rất mảnh (#4A148C) chạy dọc mặt trong (+R) hướng về ánh sáng thanh kiếm!
            float rimW0 = Math.max(0.006F, r0 * 0.22F);
            float rimW1 = Math.max(0.004F, r1 * 0.22F);
            float lift0 = r0 * 1.035F;
            float lift1 = r1 * 1.035F;
            int ra0 = Math.round(a0 * 0.72F);
            int ra1 = Math.round(a1 * 0.72F);

            float mx0 = RT_X[i]     + RT_RX[i]     * lift0;
            float my0 = RT_Y[i]     + RT_RY[i]     * lift0;
            float mz0 = RT_Z[i]     + RT_RZ[i]     * lift0;
            float mx1 = RT_X[i + 1] + RT_RX[i + 1] * lift1;
            float my1 = RT_Y[i + 1] + RT_RY[i + 1] * lift1;
            float mz1 = RT_Z[i + 1] + RT_RZ[i + 1] * lift1;

            addSolidGradQuad(vc, mat,
                    mx0 - RT_UX[i]     * rimW0, my0 - RT_UY[i]     * rimW0, mz0 - RT_UZ[i]     * rimW0,
                    mx0 + RT_UX[i]     * rimW0, my0 + RT_UY[i]     * rimW0, mz0 + RT_UZ[i]     * rimW0,
                    mx1 + RT_UX[i + 1] * rimW1, my1 + RT_UY[i + 1] * rimW1, mz1 + RT_UZ[i + 1] * rimW1,
                    mx1 - RT_UX[i + 1] * rimW1, my1 - RT_UY[i + 1] * rimW1, mz1 - RT_UZ[i + 1] * rimW1,
                    rr, rg, rb, ra0, rr, rg, rb, ra1);
        }
    }

    /**
     * Dựng 1 trong **12 nhánh Rễ Cổ Thụ *Gigas Cedar* vươn vòm hữu cơ**:
     * Mọc từ vòng ấn (`R = 3.0 -> 5.8b`), uốn cong tròn trịa **vươn cao lên không trung (`Y: 0.0 -> 3.4b`)
     * và khum nhẹ vào trong** như tán đại thụ khổng lồ, đầu ngọn vuốt nhọn mềm (`alpha -> 0.0`)!
     */
    private static void emitToweringCurvedGigasRoot(VertexConsumer vc, Matrix4f mat,
                                                    float cx, float cy, float cz,
                                                    float angRad, float startR, float peakY,
                                                    float inwardPull, float swayAmt, float baseRad,
                                                    float grow, boolean lowLod, float maxAlpha) {
        if (grow <= 0.03F) return;
        float dirX = Mth.cos(angRad), dirZ = Mth.sin(angRad);
        float perpX = -dirZ, perpZ = dirX;

        // Khung Cubic Bézier vươn vòm cổ thụ: gốc ngoài -> vươn cong mạnh lên trời -> khum tròn vào trong!
        float p0x = cx + dirX * startR;
        float p0y = cy - 0.06F;
        float p0z = cz + dirZ * startR;

        float r1 = startR + 0.36F;
        float p1x = cx + dirX * r1 + perpX * (swayAmt * 0.36F);
        float p1y = cy + peakY * 0.44F;
        float p1z = cz + dirZ * r1 + perpZ * (swayAmt * 0.36F);

        float r2 = Math.max(1.60F, startR - inwardPull * 0.56F);
        float p2x = cx + dirX * r2 + perpX * (swayAmt * 0.92F);
        float p2y = cy + peakY * 0.96F;
        float p2z = cz + dirZ * r2 + perpZ * (swayAmt * 0.92F);

        float r3 = Math.max(1.15F, startR - inwardPull);
        float p3x = cx + dirX * r3 + perpX * (swayAmt * 0.52F);
        float p3y = cy + peakY;
        float p3z = cz + dirZ * r3 + perpZ * (swayAmt * 0.52F);

        int segs = lowLod ? 6 : 10;
        int pts = segs + 1;
        for (int i = 0; i < pts; i++) {
            float u = i / (float) segs;
            float t = u * grow;
            RT_X[i] = evalCubic(p0x, p1x, p2x, p3x, t);
            RT_Y[i] = evalCubic(p0y, p1y, p2y, p3y, t);
            RT_Z[i] = evalCubic(p0z, p1z, p2z, p3z, t);

            // Vuốt thon tự nhiên từ gốc đại thụ vững chãi tới ngọn rễ mềm mảnh!
            float radFactor = (1.0F - u) * (0.36F + 0.64F * (1.0F - u * 0.65F));
            RT_RAD[i] = Math.max(0.008F, baseRad * radFactor);

            float baseSoft = (i == 0) ? 0.88F : 1.0F;
            float tipFade = (u > 0.66F) ? (1.0F - SmoothAnimMath.smoothstep((u - 0.66F) / 0.34F)) : 1.0F;
            RT_A[i] = Mth.clamp(Math.round(maxAlpha * baseSoft * tipFade), 0, 242);
        }

        // Lưu điểm tách nhánh phụ trước khi phát ống chính
        float fx = RT_X[segs / 2], fy = RT_Y[segs / 2], fz = RT_Z[segs / 2];
        float fRad = RT_RAD[segs / 2] * 0.66F;

        emitRoundedRootTubeFromScratch(vc, mat, pts, cx, cz);

        // 1 nhánh rễ phụ nhỏ uốn cong mềm mại tách ở lưng vòm hướng vào tán (chỉ vẽ ở Close LOD!)
        if (!lowLod && grow > 0.52F) {
            float subGrow = SmoothAnimMath.easeOutCubic(Mth.clamp((grow - 0.45F) / 0.55F, 0.0F, 1.0F));
            float subSign = (swayAmt >= 0.0F) ? -1.0F : +1.0F;
            float sp0x = fx, sp0y = fy, sp0z = fz;
            float sp1x = fx - dirX * 0.48F + perpX * (subSign * 0.46F);
            float sp1y = fy + 0.42F;
            float sp1z = fz - dirZ * 0.48F + perpZ * (subSign * 0.46F);
            float sp2x = fx - dirX * 0.96F + perpX * (subSign * 0.62F);
            float sp2y = Math.min(cy + 3.40F, fy + 0.72F);
            float sp2z = fz - dirZ * 0.96F + perpZ * (subSign * 0.62F);
            float sp3x = fx - dirX * 1.28F + perpX * (subSign * 0.44F);
            float sp3y = Math.min(cy + 3.40F, fy + 0.64F);
            float sp3z = fz - dirZ * 1.28F + perpZ * (subSign * 0.44F);

            int subPts = 5;
            for (int i = 0; i < subPts; i++) {
                float u = i / (float) (subPts - 1);
                float t = u * subGrow;
                RT_X[i] = evalCubic(sp0x, sp1x, sp2x, sp3x, t);
                RT_Y[i] = evalCubic(sp0y, sp1y, sp2y, sp3y, t);
                RT_Z[i] = evalCubic(sp0z, sp1z, sp2z, sp3z, t);
                RT_RAD[i] = Math.max(0.006F, fRad * (1.0F - u * 0.92F));
                float tipFade = 1.0F - SmoothAnimMath.smoothstep(Mth.clamp((u - 0.35F) / 0.65F, 0.0F, 1.0F));
                RT_A[i] = Mth.clamp(Math.round(maxAlpha * 0.92F * tipFade), 0, 240);
            }
            emitRoundedRootTubeFromScratch(vc, mat, subPts, cx, cz);
        }
    }

    /**
     * 1 trong **4 nhánh rễ cổ thụ gần kẻ địch nhất**: mọc vòm cong mượt từ vành ấn (`R = 3.0..5.8b`)
     * lao vòng cung hữu cơ tới đúng mục tiêu `(tx, ty, tz)` rồi uốn cuộn tròn trịa quanh thân địch!
     */
    private static void emitCurvedEnemyBindingRoot(VertexConsumer vc, Matrix4f mat,
                                                   float cx, float cy, float cz,
                                                   float tx, float ty, float tz, float targetH,
                                                   float angRad, float startR, float baseRad,
                                                   float grow, float seed, boolean lowLod, float maxAlpha) {
        if (grow <= 0.04F) return;
        float dirX = Mth.cos(angRad), dirZ = Mth.sin(angRad);
        float p0x = cx + dirX * startR;
        float p0y = cy - 0.06F;
        float p0z = cz + dirZ * startR;

        // Quỹ đạo tiếp cận uốn vòm cong mềm từ chân rễ vành ấn hướng tới hông mục tiêu (t: 0..0.48)
        float toX = tx - p0x, toZ = tz - p0z;
        float dist = Mth.sqrt(toX * toX + toZ * toZ);
        float ndx = (dist > 1e-4F) ? (toX / dist) : -dirX;
        float ndz = (dist > 1e-4F) ? (toZ / dist) : -dirZ;
        float nPx = -ndz, nPz = ndx;

        float enterAng = (float) Math.atan2(p0z - tz, p0x - tx);
        float wrapR0 = 0.56F;
        float e0x = tx + Mth.cos(enterAng) * wrapR0;
        float e0y = ty + 0.24F;
        float e0z = tz + Mth.sin(enterAng) * wrapR0;

        float arcPeak = Mth.clamp(dist * 0.42F, 0.95F, 2.35F);
        float swaySign = ((Math.round(seed) & 1) == 0) ? +1.0F : -1.0F;
        float c1x = Mth.lerp(0.32F, p0x, e0x) + nPx * (0.58F * swaySign);
        float c1y = Math.max(cy, ty) + arcPeak;
        float c1z = Mth.lerp(0.32F, p0z, e0z) + nPz * (0.58F * swaySign);
        float c2x = Mth.lerp(0.72F, p0x, e0x) + nPx * (0.28F * swaySign);
        float c2y = Math.max(cy, ty) + arcPeak * 0.65F;
        float c2z = Mth.lerp(0.72F, p0z, e0z) + nPz * (0.28F * swaySign);

        int approachSegs = lowLod ? 4 : 6;
        int coilSegs = lowLod ? 5 : 8;
        float wrapH = Mth.clamp(targetH * 0.94F, 1.05F, 2.15F);
        float reachFrac = Mth.clamp(grow / 0.50F, 0.0F, 1.0F);
        float coilFrac = SmoothAnimMath.easeOutQuart(Mth.clamp((grow - 0.42F) / 0.58F, 0.0F, 1.0F));

        int totalPts = 0;
        for (int i = 0; i <= approachSegs; i++) {
            float u = (i / (float) approachSegs) * reachFrac;
            RT_X[totalPts] = evalCubic(p0x, c1x, c2x, e0x, u);
            RT_Y[totalPts] = evalCubic(p0y, c1y, c2y, e0y, u);
            RT_Z[totalPts] = evalCubic(p0z, c1z, c2z, e0z, u);
            RT_RAD[totalPts] = Mth.lerp(u, baseRad, 0.115F);
            RT_A[totalPts] = Mth.clamp(Math.round(maxAlpha * (i == 0 ? 0.90F : 1.0F)), 0, 242);
            totalPts++;
        }

        if (coilFrac > 0.03F) {
            for (int i = 1; i <= coilSegs && totalPts < MAX_ROOT_PTS; i++) {
                float u = (i / (float) coilSegs) * coilFrac;
                float ang = enterAng + swaySign * u * Mth.TWO_PI * 1.45F;
                float rad = Mth.lerp(u, wrapR0, 0.36F);
                RT_X[totalPts] = tx + Mth.cos(ang) * rad;
                RT_Y[totalPts] = ty + 0.24F + u * wrapH;
                RT_Z[totalPts] = tz + Mth.sin(ang) * rad;
                RT_RAD[totalPts] = Math.max(0.010F, Mth.lerp(u, 0.115F, 0.014F));
                float tipFade = (u > 0.68F) ? (1.0F - SmoothAnimMath.smoothstep((u - 0.68F) / 0.32F)) : 1.0F;
                RT_A[totalPts] = Mth.clamp(Math.round(maxAlpha * tipFade), 0, 242);
                totalPts++;
            }
        }

        emitRoundedRootTubeFromScratch(vc, mat, totalPts, tx, tz);
    }

    private static void renderTargetRootsSolid(Matrix4f mat, VertexConsumer vc, Camera camera, Vec3 camPos,
                                               double now, List<TargetRootWrap> targetRoots) {
        for (int idx = 0; idx < targetRoots.size(); idx++) {
            TargetRootWrap tr = targetRoots.get(idx);
            float age = Mth.clamp((float) ((now - tr.startTick) / tr.durationTicks), 0.0F, 1.0F);
            float fade = SmoothAnimMath.envelope(age, 0.08F, 0.72F);
            if (fade <= 0.01F) continue;
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, tr.x, tr.y + 0.8, tr.z, 2.2, MAX_VFX_DIST)) continue;

            boolean lowLod = isFarLod(camPos, tr.x, tr.y, tr.z);
            float bx = (float) (tr.x - camPos.x);
            float by = (float) (tr.y - camPos.y);
            float bz = (float) (tr.z - camPos.z);

            float maxH = Mth.clamp(tr.targetHeight * 0.92F, 1.00F, 1.95F)
                    * SmoothAnimMath.easeOutQuart(Mth.clamp(age / 0.28F, 0.0F, 1.0F));
            int segs = lowLod ? 6 : 10;
            float peakA = 240.0F * fade; // alpha 0.94 đen tuyền tròn trịa!

            for (int v = 0; v < 2; v++) {
                float phase = tr.seed + v * Mth.PI;
                for (int i = 0; i <= segs; i++) {
                    float t = i / (float) segs;
                    float ang = phase + t * Mth.TWO_PI * 1.45F;
                    float rad = Mth.lerp(t, 0.56F, 0.35F);
                    RT_X[i] = bx + Mth.cos(ang) * rad;
                    RT_Y[i] = by + 0.04F + t * maxH;
                    RT_Z[i] = bz + Mth.sin(ang) * rad;
                    RT_RAD[i] = Math.max(0.010F, Mth.lerp(t, 0.105F, 0.012F));
                    float tipFade = (t > 0.68F) ? (1.0F - SmoothAnimMath.smoothstep((t - 0.68F) / 0.32F)) : 1.0F;
                    RT_A[i] = Mth.clamp(Math.round(peakA * (i == 0 ? 0.85F : tipFade)), 0, 242);
                }
                emitRoundedRootTubeFromScratch(vc, mat, segs + 1, bx, bz);
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 3. 28 SLENDER GOLDEN INCARNATION FILAMENTS (#FFD54F, 0.045b -> 0.008b)
    //    Uốn xoắn mềm mại hội tụ thẳng vào lưỡi thanh Night Sky Sword đang cắm ở tâm!
    //    (Ngắt quad độc lập từng sợi + Camera Near-Plane Guard -> 0% tam giác trên trời!)
    // ─────────────────────────────────────────────────────────────────────────

    private static void renderGoldenConvergence(Matrix4f mat, VertexConsumer vc, Camera camera, Vec3 camPos,
                                                double now, float partialTick,
                                                List<GoldenConvergenceStream> streams, boolean glowPass) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        for (int idx = 0; idx < streams.size(); idx++) {
            GoldenConvergenceStream gs = streams.get(idx);
            double localElapsed = now - gs.startTick - gs.delayTicks;
            if (localElapsed < 0.0) continue;
            float age = Mth.clamp((float) (localElapsed / gs.durationTicks), 0.0F, 1.0F);
            if (age >= 1.0F) continue;
            float fade = SmoothAnimMath.envelope(age, 0.08F, 0.76F);
            if (fade <= 0.01F) continue;

            // Đích hội tụ: dọc theo lưỡi thanh Night Sky Sword đang cắm thẳng đứng ngay trước mặt người chơi!
            double tx = gs.cx;
            double ty = gs.cy + gs.targetYOff;
            double tz = gs.cz;
            Entity caster = mc.level.getEntity(gs.playerId);
            if (caster != null) {
                double ex = Mth.lerp(partialTick, caster.xo, caster.getX());
                double ey = Mth.lerp(partialTick, caster.yo, caster.getY());
                double ez = Mth.lerp(partialTick, caster.zo, caster.getZ());
                if ((ex - gs.cx) * (ex - gs.cx) + (ez - gs.cz) * (ez - gs.cz) <= 36.0) {
                    float yawRad = Mth.rotLerp(partialTick, caster.yRotO, caster.getYRot()) * Mth.DEG_TO_RAD;
                    tx = ex - Mth.sin(yawRad) * 0.45;
                    ty = ey + gs.targetYOff;
                    tz = ez + Mth.cos(yawRad) * 0.45;
                }
            }

            double midX = (gs.sx + tx) * 0.5, midY = (gs.sy + ty) * 0.5 + 1.0, midZ = (gs.sz + tz) * 0.5;
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, midX, midY, midZ, 7.5, MAX_VFX_DIST)) continue;

            // Khung quỹ đạo Cubic Bézier uốn xoắn mềm mại với độ cong & độ cao tự nhiên ngẫu nhiên!
            float p0x = (float) (gs.sx - camPos.x);
            float p0y = (float) (gs.sy - camPos.y);
            float p0z = (float) (gs.sz - camPos.z);
            float p3x = (float) (tx - camPos.x);
            float p3y = (float) (ty - camPos.y);
            float p3z = (float) (tz - camPos.z);

            float radX = p0x - p3x, radZ = p0z - p3z;
            float radLen = Mth.sqrt(radX * radX + radZ * radZ);
            if (radLen < 0.15F) continue;
            float tanX = (-radZ / radLen) * gs.swirlSign;
            float tanZ = (radX / radLen) * gs.swirlSign;

            float p1x = Mth.lerp(0.28F, p0x, p3x) + tanX * gs.swirlRadius;
            float p1y = Math.max(p0y, p3y) + gs.peakExtraY;
            float p1z = Mth.lerp(0.28F, p0z, p3z) + tanZ * gs.swirlRadius;

            float p2x = Mth.lerp(0.76F, p0x, p3x) + tanX * (gs.swirlRadius * 0.52F);
            float p2y = Math.max(p0y, p3y) + gs.peakExtraY * 0.48F;
            float p2z = Mth.lerp(0.76F, p0z, p3z) + tanZ * (gs.swirlRadius * 0.52F);

            // Cửa sổ sợi tơ ánh sáng dài mềm (62% quỹ đạo) uốn xoắn trượt thẳng vào lưỡi kiếm!
            float headT = SmoothAnimMath.easeInOutCubic(Mth.clamp(age / 0.88F, 0.0F, 1.0F));
            float tailT = Mth.clamp(headT - 0.62F, 0.0F, headT);
            float spanT = headT - tailT;
            if (spanT < 0.025F) continue;

            boolean lowLod = isFarLod(camPos, midX, midY, midZ);
            int segs = lowLod ? BEZ_LO : BEZ_HI;
            // Đúng chuẩn độ dày 0.045b (halfW = 0.0225F) thuôn nhọn mượt về 0.008b (halfW = 0.004F)!
            float peakHalfW = glowPass ? 0.032F : 0.0225F;
            float tipHalfW  = glowPass ? 0.006F : 0.0040F;
            float maxA = (glowPass ? 128.0F : 228.0F) * fade;
            float baseAng = (float) Math.atan2(radZ, radX);

            // Bước 1: Tính trước toàn bộ đỉnh + vector vuông góc hướng về Camera (Zero-Allocation!)
            for (int i = 0; i <= segs; i++) {
                float u = i / (float) segs;
                float t = tailT + u * spanT;
                // Thêm lực uốn xoắn ốc mềm quanh trục thanh kiếm khi tiến gần lưỡi kiếm (t -> 1)
                float spiralAmp = 0.26F * Mth.sin(t * Mth.PI) * (1.0F - t * 0.55F);
                float spiralAng = baseAng + gs.swirlSign * t * Mth.TWO_PI * 1.15F;
                float x = evalCubic(p0x, p1x, p2x, p3x, t) + Mth.cos(spiralAng) * spiralAmp;
                float y = evalCubic(p0y, p1y, p2y, p3y, t);
                float z = evalCubic(p0z, p1z, p2z, p3z, t) + Mth.sin(spiralAng) * spiralAmp;
                ST_X[i] = x;
                ST_Y[i] = y;
                ST_Z[i] = z;
                ST_U[i] = u;

                // Thuôn nhọn mềm từ 0.045b ở thân sợi về 0.008b ở hai đầu (và khép mịn về 0 ở đúng mút)!
                float env = Mth.sin(u * Mth.PI);
                ST_W[i] = (i == 0 || i == segs)
                        ? tipHalfW * 0.35F
                        : Mth.lerp(env * env, tipHalfW, peakHalfW);

                // Bảo vệ Camera Near-Plane: loại bỏ tuyệt đối mọi quad cắt cận màn hình gây tam giác khổng lồ!
                float camDist = Mth.sqrt(x * x + y * y + z * z);
                ST_CF[i] = (camDist <= 0.58F) ? 0.0F
                        : SmoothAnimMath.smoothstep(Mth.clamp((camDist - 0.58F) / 0.82F, 0.0F, 1.0F));

                float tdx = evalCubicDeriv(p0x, p1x, p2x, p3x, t);
                float tdy = evalCubicDeriv(p0y, p1y, p2y, p3y, t);
                float tdz = evalCubicDeriv(p0z, p1z, p2z, p3z, t);
                float sx = tdy * z - tdz * y;
                float sy = tdz * x - tdx * z;
                float sz = tdx * y - tdy * x;
                float sLen = Mth.sqrt(sx * sx + sy * sy + sz * sz);
                if (sLen < 1e-4F) {
                    sx = -tdz; sy = 0.0F; sz = tdx;
                    sLen = Mth.sqrt(sx * sx + sz * sz);
                }
                if (sLen > 1e-4F) {
                    ST_SX[i] = sx / sLen;
                    ST_SY[i] = sy / sLen;
                    ST_SZ[i] = sz / sLen;
                } else {
                    ST_SX[i] = 1.0F; ST_SY[i] = 0.0F; ST_SZ[i] = 0.0F;
                }
            }

            // Bước 2: Phát từng quad độc lập cho từng đoạn (tuyệt đối KHÔNG nối đỉnh giữa 2 sợi khác nhau!)
            for (int i = 0; i < segs; i++) {
                if (ST_CF[i] <= 0.01F || ST_CF[i + 1] <= 0.01F) continue;
                float dx = ST_X[i + 1] - ST_X[i];
                float dy = ST_Y[i + 1] - ST_Y[i];
                float dz = ST_Z[i + 1] - ST_Z[i];
                if (dx * dx + dy * dy + dz * dz < 1e-6F) continue;

                float u0 = ST_U[i], u1 = ST_U[i + 1];
                float env0 = Mth.sin(u0 * Mth.PI);
                float env1 = Mth.sin(u1 * Mth.PI);
                int a0 = Mth.clamp(Math.round(maxA * env0 * (0.48F + 0.52F * u0) * ST_CF[i]), 0, 236);
                int a1 = Mth.clamp(Math.round(maxA * env1 * (0.48F + 0.52F * u1) * ST_CF[i + 1]), 0, 236);
                if (a0 <= 1 && a1 <= 1) continue;

                // Sợi tơ vàng kim thuần khiết (#FFD54F -> #FFF8E1 ở đầu đang xoáy vào lưỡi kiếm, đuôi hơi ánh #EA80FC)
                int r0, g0, b0, r1, g1, b1;
                if (u0 < 0.30F) {
                    float m = u0 / 0.30F;
                    r0 = Math.round(Mth.lerp(m, RGB_MEMORY_VIOLET[0], RGB_GOLD[0]));
                    g0 = Math.round(Mth.lerp(m, RGB_MEMORY_VIOLET[1], RGB_GOLD[1]));
                    b0 = Math.round(Mth.lerp(m, RGB_MEMORY_VIOLET[2], RGB_GOLD[2]));
                } else {
                    float m = (u0 - 0.30F) / 0.70F;
                    r0 = Math.round(Mth.lerp(m, RGB_GOLD[0], RGB_FLASH_GOLD[0]));
                    g0 = Math.round(Mth.lerp(m, RGB_GOLD[1], RGB_FLASH_GOLD[1]));
                    b0 = Math.round(Mth.lerp(m, RGB_GOLD[2], RGB_FLASH_GOLD[2]));
                }
                if (u1 < 0.30F) {
                    float m = u1 / 0.30F;
                    r1 = Math.round(Mth.lerp(m, RGB_MEMORY_VIOLET[0], RGB_GOLD[0]));
                    g1 = Math.round(Mth.lerp(m, RGB_MEMORY_VIOLET[1], RGB_GOLD[1]));
                    b1 = Math.round(Mth.lerp(m, RGB_MEMORY_VIOLET[2], RGB_GOLD[2]));
                } else {
                    float m = (u1 - 0.30F) / 0.70F;
                    r1 = Math.round(Mth.lerp(m, RGB_GOLD[0], RGB_FLASH_GOLD[0]));
                    g1 = Math.round(Mth.lerp(m, RGB_GOLD[1], RGB_FLASH_GOLD[1]));
                    b1 = Math.round(Mth.lerp(m, RGB_GOLD[2], RGB_FLASH_GOLD[2]));
                }

                float w0 = ST_W[i], w1 = ST_W[i + 1];
                float ax0 = ST_X[i] - ST_SX[i] * w0, ay0 = ST_Y[i] - ST_SY[i] * w0, az0 = ST_Z[i] - ST_SZ[i] * w0;
                float bx0 = ST_X[i] + ST_SX[i] * w0, by0 = ST_Y[i] + ST_SY[i] * w0, bz0 = ST_Z[i] + ST_SZ[i] * w0;
                float bx1 = ST_X[i + 1] + ST_SX[i + 1] * w1, by1 = ST_Y[i + 1] + ST_SY[i + 1] * w1, bz1 = ST_Z[i + 1] + ST_SZ[i + 1] * w1;
                float ax1 = ST_X[i + 1] - ST_SX[i + 1] * w1, ay1 = ST_Y[i + 1] - ST_SY[i + 1] * w1, az1 = ST_Z[i + 1] - ST_SZ[i + 1] * w1;

                if (glowPass) {
                    addBeamGradQuad(vc, mat, ax0, ay0, az0, bx0, by0, bz0, bx1, by1, bz1, ax1, ay1, az1,
                            u0, u1, r0, g0, b0, a0, r1, g1, b1, a1);
                } else {
                    addSolidGradQuad(vc, mat, ax0, ay0, az0, bx0, by0, bz0, bx1, by1, bz1, ax1, ay1, az1,
                            r0, g0, b0, a0, r1, g1, b1, a1);
                }
            }
        }
    }

    private static float evalCubic(float p0, float p1, float p2, float p3, float t) {
        float inv = 1.0F - t;
        float inv2 = inv * inv;
        float t2 = t * t;
        return inv2 * inv * p0 + 3.0F * inv2 * t * p1 + 3.0F * inv * t2 * p2 + t2 * t * p3;
    }

    private static float evalCubicDeriv(float p0, float p1, float p2, float p3, float t) {
        float inv = 1.0F - t;
        return 3.0F * inv * inv * (p1 - p0) + 6.0F * inv * t * (p2 - p1) + 3.0F * t * t * (p3 - p2);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 4. VORPAL STRIKE — JET-BLACK WAVE RIMMED PURPLE-CRIMSON (#FF1744)
    //    + 3 SACRED ARTS SHOCKWAVE RINGS + 24 GOLDEN STARDUST MOTES
    // ─────────────────────────────────────────────────────────────────────────

    private static void renderVorpalSolid(Matrix4f mat, VertexConsumer vc, Camera camera, Vec3 camPos,
                                          double now, List<VorpalStrikeEffect> vorpals) {
        for (int idx = 0; idx < vorpals.size(); idx++) {
            VorpalStrikeEffect d = vorpals.get(idx);
            float age = Mth.clamp((float) ((now - d.startTick) / d.durationTicks), 0.0F, 1.0F);
            float fade = SmoothAnimMath.envelope(age, 0.08F, 0.55F);
            if (fade <= 0.01F) continue;
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, d.ox, d.oy, d.oz, d.length + 2.5, MAX_VFX_DIST)) continue;

            boolean lowLod = isFarLod(camPos, d.ox, d.oy, d.oz);
            float len = d.length * SmoothAnimMath.easeOutExpo(Mth.clamp(age / 0.28F, 0.0F, 1.0F));
            float spinRad = (float) ((now - d.startTick) * 0.36);

            float ox = (float) (d.ox - camPos.x);
            float oy = (float) (d.oy - camPos.y);
            float oz = (float) (d.oz - camPos.z);

            float yr = d.yawDeg * Mth.DEG_TO_RAD;
            float fx = -Mth.sin(yr), fz = Mth.cos(yr);
            float lx = Mth.cos(yr),  lz = Mth.sin(yr);

            // A. 3 Vòng Sóng Xung Kích Sacred Arts đứng dọc sau điểm xuất phát
            for (int r = 0; r < 3; r++) {
                float localAge = Mth.clamp((float) ((now - d.startTick - r * 1.2) / 11.0), 0.0F, 1.0F);
                if (localAge <= 0.0F || localAge >= 1.0F) continue;
                float rFade = SmoothAnimMath.envelope(localAge, 0.08F, 0.50F);
                float ringR = Mth.lerp(SmoothAnimMath.easeOutExpo(localAge), 0.48F, 2.25F - r * 0.22F);
                float zOff = -0.35F + r * 0.78F;
                int ringA = Mth.clamp(Math.round(162.0F * rFade), 0, 175);
                emitSacredArtsSigil(vc, mat,
                        ox + fx * zOff, oy, oz + fz * zOff,
                        lx, 0.0F, lz, 0.0F, 1.0F, 0.0F,
                        ringR, spinRad * (r % 2 == 0 ? 0.5F : -0.6F), ringA,
                        (r == 1) ? RGB_CRIMSON : RGB_SIGIL_DEEP, RGB_SIGIL_BRIGHT, false, lowLod);
            }

            // B. Làn Sóng Kiếm Khí Đen Tuyền (#080010) viền Tím-Đỏ Thẫm (#6A1B9A -> #FF1744) lao thẳng 7.0 block!
            int cSegs = lowLod ? 8 : 16;
            float rBase = 0.78F * Mth.lerp(age, 0.88F, 1.12F);
            float rMid = rBase * 0.52F;
            float rTip = 0.035F;
            float z0 = 0.05F, zMid = 0.05F + (len - 0.05F) * 0.34F;
            int bodyA = Mth.clamp(Math.round(195.0F * fade), 0, 210);
            int tipA = Mth.clamp(Math.round(235.0F * fade), 0, 245);

            for (int i = 0; i < cSegs; i++) {
                float a0 = spinRad + (Mth.TWO_PI * i) / cSegs;
                float a1 = spinRad + (Mth.TWO_PI * (i + 1)) / cSegs;
                float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
                float c1 = Mth.cos(a1), s1 = Mth.sin(a1);

                addSolidGradQuad(vc, mat,
                        ox + lx * (c0 * rBase) + fx * z0,   oy + s0 * rBase, oz + lz * (c0 * rBase) + fz * z0,
                        ox + lx * (c1 * rBase) + fx * z0,   oy + s1 * rBase, oz + lz * (c1 * rBase) + fz * z0,
                        ox + lx * (c1 * rMid)  + fx * zMid, oy + s1 * rMid,  oz + lz * (c1 * rMid)  + fz * zMid,
                        ox + lx * (c0 * rMid)  + fx * zMid, oy + s0 * rMid,  oz + lz * (c0 * rMid)  + fz * zMid,
                        RGB_ABYSS_ROOT[0], RGB_ABYSS_ROOT[1], RGB_ABYSS_ROOT[2], 0,
                        RGB_ABYSS_ROOT[0], RGB_ABYSS_ROOT[1], RGB_ABYSS_ROOT[2], bodyA);
                addSolidGradQuad(vc, mat,
                        ox + lx * (c0 * rMid) + fx * zMid, oy + s0 * rMid, oz + lz * (c0 * rMid) + fz * zMid,
                        ox + lx * (c1 * rMid) + fx * zMid, oy + s1 * rMid, oz + lz * (c1 * rMid) + fz * zMid,
                        ox + lx * (c1 * rTip) + fx * len,  oy + s1 * rTip, oz + lz * (c1 * rTip) + fz * len,
                        ox + lx * (c0 * rTip) + fx * len,  oy + s0 * rTip, oz + lz * (c0 * rTip) + fz * len,
                        RGB_NIGHT_SKY[0], RGB_NIGHT_SKY[1], RGB_NIGHT_SKY[2], bodyA,
                        RGB_CRIMSON[0], RGB_CRIMSON[1], RGB_CRIMSON[2], tipA);
            }

            // 2 dải xoắn viền tím-đỏ thẫm mảnh ôm quanh làn sóng kiếm khí
            int hSegs = lowLod ? 10 : 20;
            float maxRibA = 195.0F * fade;
            for (int strand = 0; strand < 2; strand++) {
                float phase = strand * Mth.PI + spinRad * 0.85F;
                int[] colEdge = (strand == 0) ? RGB_CRIMSON : RGB_SIGIL_BRIGHT;
                for (int i = 0; i < hSegs; i++) {
                    float t0 = i / (float) hSegs;
                    float t1 = (i + 1) / (float) hSegs;
                    float sz0 = t0 * len, sz1 = t1 * len;
                    float rad0 = Mth.lerp(t0, 0.85F, 0.08F);
                    float rad1 = Mth.lerp(t1, 0.85F, 0.08F);
                    float ang0 = phase + t0 * Mth.TWO_PI * 2.5F;
                    float ang1 = phase + t1 * Mth.TWO_PI * 2.5F;
                    float c0 = Mth.cos(ang0), s0 = Mth.sin(ang0);
                    float c1 = Mth.cos(ang1), s1 = Mth.sin(ang1);
                    float env0 = Mth.sin(t0 * Mth.PI);
                    float env1 = Mth.sin(t1 * Mth.PI);
                    float w0 = 0.16F * (0.25F + 0.75F * env0);
                    float w1 = 0.16F * (0.25F + 0.75F * env1);

                    addSolidGradQuad(vc, mat,
                            ox + lx * (c0 * rad0) + fx * sz0,        oy + s0 * rad0,        oz + lz * (c0 * rad0) + fz * sz0,
                            ox + lx * (c0 * (rad0 + w0)) + fx * sz0, oy + s0 * (rad0 + w0), oz + lz * (c0 * (rad0 + w0)) + fz * sz0,
                            ox + lx * (c1 * (rad1 + w1)) + fx * sz1, oy + s1 * (rad1 + w1), oz + lz * (c1 * (rad1 + w1)) + fz * sz1,
                            ox + lx * (c1 * rad1) + fx * sz1,        oy + s1 * rad1,        oz + lz * (c1 * rad1) + fz * sz1,
                            RGB_ABYSS_ROOT[0], RGB_ABYSS_ROOT[1], RGB_ABYSS_ROOT[2], Mth.clamp(Math.round(maxRibA * env0), 0, 205),
                            colEdge[0], colEdge[1], colEdge[2], Mth.clamp(Math.round(maxRibA * env1), 0, 205));
                }
            }

            // C. 24 Đốm Bụi Sao Vàng Kim (#FFD54F / #FFAB00) bay rải dọc đường lướt 7.0 block!
            int dustStep = lowLod ? 2 : 1;
            float drift = SmoothAnimMath.easeOutQuart(age);
            for (int k = 0; k < 24; k += dustStep) {
                float u = (k + 0.4F) / 24.0F;
                float zPos = u * len + drift * 0.45F;
                float swirlA = k * 2.15F + spinRad * 0.65F;
                float rad = (0.24F + (k % 4) * 0.22F) * (0.65F + 0.55F * drift);
                float dx = ox + fx * zPos + lx * (Mth.cos(swirlA) * rad);
                float dy = oy + Mth.sin(swirlA) * rad + drift * 0.25F;
                float dz = oz + fz * zPos + lz * (Mth.cos(swirlA) * rad);
                float sz = (0.045F + (k % 3) * 0.016F) * (1.0F - age * 0.40F);
                int dustA = Mth.clamp(Math.round(230.0F * fade), 0, 240);
                emitGlintCross(vc, mat, dx, dy, dz, sz, (k % 3 == 0) ? RGB_AMBER_GOLD : RGB_GOLD, dustA);
            }
        }
    }

    private static void renderVorpalGlow(Matrix4f mat, VertexConsumer vc, Camera camera, Vec3 camPos,
                                         double now, List<VorpalStrikeEffect> vorpals) {
        for (int idx = 0; idx < vorpals.size(); idx++) {
            VorpalStrikeEffect d = vorpals.get(idx);
            float age = Mth.clamp((float) ((now - d.startTick) / d.durationTicks), 0.0F, 1.0F);
            float fade = SmoothAnimMath.envelope(age, 0.08F, 0.50F);
            if (fade <= 0.01F) continue;
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, d.ox, d.oy, d.oz, d.length + 2.0, MAX_VFX_DIST)) continue;

            float len = d.length * SmoothAnimMath.easeOutExpo(Mth.clamp(age / 0.28F, 0.0F, 1.0F));
            float gw = Mth.lerp(age, 0.34F, 0.10F);
            int glowA = Mth.clamp(Math.round(180.0F * fade), 0, 195);

            float ox = (float) (d.ox - camPos.x);
            float oy = (float) (d.oy - camPos.y);
            float oz = (float) (d.oz - camPos.z);
            float yr = d.yawDeg * Mth.DEG_TO_RAD;
            float fx = -Mth.sin(yr), fz = Mth.cos(yr);
            float lx = Mth.cos(yr),  lz = Mth.sin(yr);

            float zMid = len * 0.26F;
            float zTip = len + 0.40F;

            addBeamGradQuad(vc, mat,
                    ox - lx * (gw * 0.5F), oy, oz - lz * (gw * 0.5F),
                    ox + lx * (gw * 0.5F), oy, oz + lz * (gw * 0.5F),
                    ox + lx * gw + fx * zMid, oy, oz + lz * gw + fz * zMid,
                    ox - lx * gw + fx * zMid, oy, oz - lz * gw + fz * zMid,
                    0.0F, 0.5F, RGB_CRIMSON[0], RGB_CRIMSON[1], RGB_CRIMSON[2], 0,
                    RGB_CRIMSON[0], RGB_CRIMSON[1], RGB_CRIMSON[2], glowA);
            addBeamGradQuad(vc, mat,
                    ox - lx * gw + fx * zMid, oy, oz - lz * gw + fz * zMid,
                    ox + lx * gw + fx * zMid, oy, oz + lz * gw + fz * zMid,
                    ox + lx * (gw * 0.14F) + fx * zTip, oy, oz + lz * (gw * 0.14F) + fz * zTip,
                    ox - lx * (gw * 0.14F) + fx * zTip, oy, oz - lz * (gw * 0.14F) + fz * zTip,
                    0.5F, 1.5F, RGB_CRIMSON[0], RGB_CRIMSON[1], RGB_CRIMSON[2], glowA,
                    RGB_GOLD[0], RGB_GOLD[1], RGB_GOLD[2], glowA);
        }
    }
}
