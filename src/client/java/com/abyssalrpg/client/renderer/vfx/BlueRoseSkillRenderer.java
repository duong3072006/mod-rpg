package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.List;

import static com.abyssalrpg.client.renderer.vfx.KiritoVfxLut.*;

/**
 * Renderer gom batch duy nhất (**Single-Batch, Zero `pushPose/popPose`, Precomputed LUT, Distance LOD > 18b**)
 * cho **Blue Rose Sword** chuẩn phim *SAO: Alicization — Enhance Armament: Bloom, Blue Rose*:
 * - `[R]` **Blue Rose Bloom (`Băng Hoa Nở Rộ`, `R = 6.0b`):**
 *   1. Ấn Ký Thần Thánh Thuật (`SAO Sacred Arts Sigil`, `#00B0FF -> #E0F7FA`) + **lớp mặt băng sương mờ
 *      (`#B3E5FC`, `alpha 0.20`, mờ dần về `0.0` ở mép ngoài)** phủ trên cỏ.
 *   2. **7 cụm tinh thể pha lê tự nhiên** quanh rìa ngoài vòng ấn (`R = 4.6 -> 5.8b`); mỗi cụm gồm
 *      **1 trụ lục giác chính nghiêng tự nhiên (`cao 1.5 - 2.3b`)** và **2–3 mảnh pha lê con (`cao 0.45 - 0.95b`)**
 *      mọc chụm ở chân trụ, tách biệt hoàn toàn khỏi hoa hồng.
 *   3. **Hoa hồng băng pha lê chuẩn tỷ lệ (`đường kính 0.55 - 0.85 block`)** kèm **đài hoa băng nhọn nhỏ bên dưới nụ**,
 *      gắn trực tiếp lên thân mục tiêu bị đóng băng hoặc nằm gọn trên các mắt dây leo gai ở độ cao `Y + 0.15 -> Y + 0.75b`
 *      nghiêng tự nhiên `15°–35°`, tương phản pha lê rõ nét (**tâm `#0D47A1` -> thân `#00E5FF` -> viền cánh `#FFFFFF`**).
 *   4. **Chuyển sắc đỏ pha lê (`Crimson Bloom Shift` ở `1.1s -> 1.5s`):** Nội suy mượt sang **đỏ pha lê (`#FF1744`)**
 *      trong `0.4s` cuối trước khi vỡ thành vòng sóng mỏng sát đất (`cao 0.6b`, `alpha 0.55 -> 0.0`) và
 *      **32 mảnh pha lê hình thoi (`alpha 0.75`)** không gây lóa mù màn hình.
 * - `[RMB]` **Sonic Leap (`Băng Ảnh Trảm`, `6.5b`):** giữ nguyên chuẩn anime.
 */
final class BlueRoseSkillRenderer {
    static final class IceDomain {
        final double cx, cy, cz;
        final float radius;
        final long startTick;
        final float durationTicks;

        IceDomain(double cx, double cy, double cz, float radius, long startTick, float durationTicks) {
            this.cx = cx; this.cy = cy; this.cz = cz;
            this.radius = radius; this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    static final class BlueRoseBloomNode {
        final double ox, oy, oz; // Tâm vòng ấn (nơi nhánh dây leo bò xuất phát!)
        final double x, y, z;    // Tọa độ chân mục tiêu / gốc nhánh hoa hồng
        final float outYawRad;   // Góc hướng tỏa ra ngoài từ tâm vòng ấn
        final float outTiltRad;  // Góc nghiêng tự nhiên của bông hoa (15°..35° hướng ra ngoài!)
        final float scale, roseY;
        final boolean wrapTargetBody; // true = dây leo bò từ tâm tới địch & quấn thân nở ở tầm ngực; false = nhánh dây leo đất trống
        final long startTick;
        final float durationTicks;

        BlueRoseBloomNode(double ox, double oy, double oz, double x, double y, double z,
                          float outYawRad, float outTiltRad, float scale, float roseY,
                          boolean wrapTargetBody, long startTick, float durationTicks) {
            this.ox = ox; this.oy = oy; this.oz = oz;
            this.x = x; this.y = y; this.z = z;
            this.outYawRad = outYawRad; this.outTiltRad = outTiltRad;
            this.scale = scale; this.roseY = roseY;
            this.wrapTargetBody = wrapTargetBody;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    static final class IceShatterWave {
        final double cx, cy, cz;
        final float maxRadius;
        final long startTick;
        final float durationTicks;

        IceShatterWave(double cx, double cy, double cz, float maxRadius, long startTick, float durationTicks) {
            this.cx = cx; this.cy = cy; this.cz = cz;
            this.maxRadius = maxRadius; this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    static final class SonicLeapEffect {
        final double ix, iy, iz;
        final float yawDeg, leapDist;
        final long startTick;
        final float durationTicks;

        SonicLeapEffect(double ix, double iy, double iz, float yawDeg, float leapDist,
                        long startTick, float durationTicks) {
            this.ix = ix; this.iy = iy; this.iz = iz;
            this.yawDeg = yawDeg; this.leapDist = leapDist;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private BlueRoseSkillRenderer() {}

    // ═════════════════════════════════════════════════════════════════════════
    // PASS 1: SINGLE-BATCH SOLID / TRANSLUCENT 3D MESHES (0 pushPose/popPose!)
    // ═════════════════════════════════════════════════════════════════════════

    static void renderSolidBatch(Matrix4f viewMat, VertexConsumer vc, Camera camera, Vec3 camPos, double now,
                                 List<IceDomain> domains,
                                 List<BlueRoseBloomNode> roses,
                                 List<IceShatterWave> shatters,
                                 List<SonicLeapEffect> leaps) {
        if (!domains.isEmpty())  renderIceDomainsSolid(viewMat, vc, camera, camPos, now, domains);
        if (!roses.isEmpty())    renderRosesAndConnectingVinesSolid(viewMat, vc, camera, camPos, now, roses);
        if (!shatters.isEmpty()) renderClearIceShatterSolid(viewMat, vc, camera, camPos, now, shatters);
        if (!leaps.isEmpty())    renderSonicLeapsPass(viewMat, vc, camera, camPos, now, leaps, false);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // PASS 2: SINGLE-BATCH ADDITIVE GLOW (CHỈ CHO SONIC LEAP — 0 LÓA MÙ KHI NỔ BĂNG!)
    // ═════════════════════════════════════════════════════════════════════════

    static void renderGlowBatch(Matrix4f viewMat, VertexConsumer vc, Camera camera, Vec3 camPos, double now,
                                List<SonicLeapEffect> leaps) {
        if (!leaps.isEmpty()) {
            renderSonicLeapsPass(viewMat, vc, camera, camPos, now, leaps, true);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 1. BLUE ROSE BLOOM — FROST MIST SHEET (#B3E5FC, alpha 0.20 -> 0.0)
    //    + SACRED ARTS SIGIL + 12 CREEPING THORNY VINES + 14 OUTER RIM CRYSTALS
    // ─────────────────────────────────────────────────────────────────────────

    private static void renderIceDomainsSolid(Matrix4f mat, VertexConsumer vc, Camera camera, Vec3 camPos,
                                              double now, List<IceDomain> domains) {
        for (int idx = 0; idx < domains.size(); idx++) {
            IceDomain d = domains.get(idx);
            float elapsed = (float) (now - d.startTick);
            float age = Mth.clamp(elapsed / d.durationTicks, 0.0F, 1.0F);
            float fade = SmoothAnimMath.envelope(age, 0.07F, 0.90F);
            if (fade <= 0.01F) continue;
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, d.cx, d.cy + 1.2, d.cz, d.radius + 2.0, MAX_VFX_DIST)) continue;

            boolean lowLod = isFarLod(camPos, d.cx, d.cy, d.cz);
            // Chuyển sắc nhẹ ánh đỏ pha lê trên tinh thể ở 0.4s cuối (1.1s -> 1.5s = 22 -> 30 ticks)!
            float crimsonShift = SmoothAnimMath.smoothstep(Mth.clamp((elapsed - 22.0F) / 8.0F, 0.0F, 1.0F));

            float bx = (float) (d.cx - camPos.x);
            float by = (float) (d.cy - camPos.y);
            float bz = (float) (d.cz - camPos.z);

            // A. Lớp Mặt Băng Sương Mờ bán trong suốt nhẹ (#B3E5FC, alpha 0.20, mờ dần về 0.0 ở mép ngoài R=6.0b)!
            // Đặt ở y + 0.024F (ngay dưới ấn ký Sacred Arts tại y + 0.048F) để nhìn rõ nét ấn ký & mặt cỏ đóng băng!
            float frostExpand = SmoothAnimMath.easeOutQuart(Mth.clamp(age / 0.24F, 0.0F, 1.0F));
            float frostOuterR = d.radius * frostExpand;
            float frostInnerR = frostOuterR * 0.72F;
            int fSegs = lowLod ? 12 : 24;
            float[] rCos = lowLod ? RING12_COS : RING24_COS;
            float[] rSin = lowLod ? RING12_SIN : RING24_SIN;
            int frostA = Mth.clamp(Math.round(51.0F * fade), 0, 54); // Đúng alpha = 0.20 (51/255)!

            if (frostA > 1) {
                float fy = by + 0.024F;
                for (int i = 0; i < fSegs; i++) {
                    float c0 = rCos[i], s0 = rSin[i];
                    float c1 = rCos[i + 1], s1 = rSin[i + 1];
                    // Đĩa trong 0 -> 0.72R: mặt băng sương đồng đều alpha 0.20 (#B3E5FC)
                    addSolidQuad(vc, mat,
                            bx, fy, bz, bx, fy, bz,
                            bx + c1 * frostInnerR, fy, bz + s1 * frostInnerR,
                            bx + c0 * frostInnerR, fy, bz + s0 * frostInnerR,
                            RGB_FROST_SHEET[0], RGB_FROST_SHEET[1], RGB_FROST_SHEET[2], frostA);
                    // Vành ngoài 0.72R -> 1.00R: mờ mượt từ alpha 0.20 -> 0.0 ở mép ngoài!
                    addSolidGradQuad(vc, mat,
                            bx + c0 * frostInnerR, fy, bz + s0 * frostInnerR,
                            bx + c1 * frostInnerR, fy, bz + s1 * frostInnerR,
                            bx + c1 * frostOuterR, fy, bz + s1 * frostOuterR,
                            bx + c0 * frostOuterR, fy, bz + s0 * frostOuterR,
                            RGB_FROST_SHEET[0], RGB_FROST_SHEET[1], RGB_FROST_SHEET[2], frostA,
                            RGB_FROST_SHEET[0], RGB_FROST_SHEET[1], RGB_FROST_SHEET[2], 0);
                }
            }

            // B. Ấn Ký Thần Thánh Thuật xanh băng (#00B0FF -> #E0F7FA, alpha 0.58) sắc nét phía trên lớp sương băng!
            float sigilExpand = SmoothAnimMath.easeOutBack(Mth.clamp(age / 0.22F, 0.0F, 1.0F));
            float sigilR = d.radius * Mth.clamp(sigilExpand, 0.08F, 1.03F);
            float sigilSpin = (float) ((now - d.startTick) * 0.032);
            int sigilA = Mth.clamp(Math.round(150.0F * fade), 0, 165);
            emitSacredArtsSigil(vc, mat, bx, by + 0.048F, bz,
                    1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F,
                    sigilR, sigilSpin, sigilA, RGB_BLUE_ROSE, RGB_ICE_MIST, false, lowLod);

            // C. 12 Dải Dây Leo Băng Có Gai Nhọn bò uốn lượn sát mặt cỏ tỏa từ tâm vòng ấn!
            float vineGrow = SmoothAnimMath.easeOutQuart(Mth.clamp(age / 0.36F, 0.0F, 1.0F));
            int vSegs = lowLod ? 6 : 12;
            float maxVineA = 205.0F * fade;
            for (int v = 0; v < ICE_VINE_COUNT; v++) {
                emitGroundThornyIceVine(vc, mat, bx, by, bz,
                        ICE_VINE_ANG[v], ICE_VINE_LEN[v] * vineGrow, ICE_VINE_SWAY[v],
                        v * 1.37F, vSegs, maxVineA, crimsonShift, !lowLod);
            }

            // D. 7 Cụm Tinh Thể Pha Lê Tự Nhiên quanh rìa ngoài vòng ấn (R = 4.6 -> 5.8b):
            //    Mỗi cụm gồm 1 trụ lục giác chính nghiêng tự nhiên (cao 1.5 - 2.3b) + 2–3 mảnh pha lê con (cao 0.45 - 0.95b) mọc chụm ở chân trụ!
            float erupt = SmoothAnimMath.easeOutBack(Mth.clamp(age / 0.28F, 0.0F, 1.0F));
            int bodyA = Mth.clamp(Math.round(164.0F * fade), 0, 182); // pha lê trong suốt rõ khối
            int edgeA = Mth.clamp(Math.round(240.0F * fade), 0, 246); // cạnh phản quang trắng tuyết sắc nét
            int bR = Math.round(Mth.lerp(crimsonShift * 0.35F, RGB_SAPPHIRE[0], RGB_ROSE_CRIMSON[0]));
            int bG = Math.round(Mth.lerp(crimsonShift * 0.35F, RGB_SAPPHIRE[1], RGB_ROSE_CRIMSON[1]));
            int bB = Math.round(Mth.lerp(crimsonShift * 0.35F, RGB_SAPPHIRE[2], RGB_ROSE_CRIMSON[2]));
            int tR = Math.round(Mth.lerp(crimsonShift * 0.42F, RGB_ICE_CYAN[0], RGB_ROSE_PINK[0]));
            int tG = Math.round(Mth.lerp(crimsonShift * 0.42F, RGB_ICE_CYAN[1], RGB_ROSE_PINK[1]));
            int tB = Math.round(Mth.lerp(crimsonShift * 0.42F, RGB_ICE_CYAN[2], RGB_ROSE_PINK[2]));

            float eruptClamped = Mth.clamp(erupt, 0.05F, 1.04F);
            for (int c = 0; c < BLOOM_CLUSTER_COUNT; c++) {
                float ang = BLOOM_CLUSTER_ANG[c];
                float dist = BLOOM_CLUSTER_DIST[c];
                float cx = bx + Mth.cos(ang) * dist;
                float cz = bz + Mth.sin(ang) * dist;
                float mainH = BLOOM_CLUSTER_MAIN_H[c] * eruptClamped;
                float mainRad = BLOOM_CLUSTER_MAIN_RAD[c];
                float mainTilt = BLOOM_CLUSTER_MAIN_TILT[c];

                // Trụ tinh thể lục giác chính nghiêng tự nhiên (cao 1.5 - 2.3 block)
                emitFacetedHexIcePrism(mat, vc, cx, by - 0.06F, cz, ang, mainTilt, mainRad, mainH,
                        bR, bG, bB, tR, tG, tB, bodyA, edgeA, !lowLod);

                // 2 - 3 mảnh pha lê con (cao 0.45 - 0.95 block) mọc chụm sát quanh chân trụ chính!
                int subCount = lowLod ? 1 : BLOOM_CLUSTER_SUB_COUNT[c];
                for (int s = 0; s < subCount; s++) {
                    float subAz = ang + (s - (subCount - 1) * 0.5F) * 1.18F + ((c & 1) == 0 ? 0.36F : -0.36F);
                    float footOff = mainRad * 0.92F + 0.09F + (s % 2) * 0.06F;
                    float sx = cx + Mth.cos(subAz) * footOff;
                    float sz = cz + Mth.sin(subAz) * footOff;
                    float subBaseH = Mth.clamp(0.48F + ((c * 3 + s * 5) % 7) * 0.072F, 0.45F, 0.95F);
                    float subH = subBaseH * eruptClamped;
                    float subRad = 0.115F + (s % 2) * 0.028F;
                    float subTilt = 0.40F + (s % 3) * 0.10F;
                    emitFacetedHexIcePrism(mat, vc, sx, by - 0.06F, sz, subAz, subTilt, subRad, subH,
                            bR, bG, bB, tR, tG, tB, bodyA, edgeA, false);
                }
            }
        }
    }

    /** Phát 1 dải dây leo băng có gai nhọn bò uốn lượn sát mặt cỏ (`Y: 0.05..0.22b`). */
    private static void emitGroundThornyIceVine(VertexConsumer vc, Matrix4f mat,
                                                float cx, float cy, float cz,
                                                float angRad, float maxLen, float swaySign,
                                                float seed, int segs, float maxAlpha,
                                                float crimsonShift, boolean drawThorns) {
        float dirX = Mth.cos(angRad), dirZ = Mth.sin(angRad);
        float perpX = -dirZ, perpZ = dirX;

        int rLow = Math.round(Mth.lerp(crimsonShift * 0.40F, RGB_OCEAN_ICE[0], RGB_ROSE_CRIMSON[0]));
        int gLow = Math.round(Mth.lerp(crimsonShift * 0.40F, RGB_OCEAN_ICE[1], RGB_ROSE_CRIMSON[1]));
        int bLow = Math.round(Mth.lerp(crimsonShift * 0.40F, RGB_OCEAN_ICE[2], RGB_ROSE_CRIMSON[2]));

        float prevX = cx + dirX * 0.28F;
        float prevY = cy + 0.06F;
        float prevZ = cz + dirZ * 0.28F;
        float prevR = 0.040F;
        int prevA = Mth.clamp(Math.round(maxAlpha * 0.65F), 0, 220);

        for (int i = 1; i <= segs; i++) {
            float t = i / (float) segs;
            float dist = 0.28F + t * (maxLen - 0.28F);
            float sway = Mth.sin(t * 9.5F + seed) * 0.34F * t * swaySign;
            float curX = cx + dirX * dist + perpX * sway;
            float curY = cy + 0.06F + 0.13F * Math.abs(Mth.sin(t * 6.5F + seed));
            float curZ = cz + dirZ * dist + perpZ * sway;

            float curR = Mth.lerp(t, 0.040F, 0.014F);
            float tipFade = 1.0F - SmoothAnimMath.smoothstep(Mth.clamp((t - 0.70F) / 0.30F, 0.0F, 1.0F));
            int curA = Mth.clamp(Math.round(maxAlpha * tipFade), 0, 220);

            addSolidGradQuad(vc, mat,
                    prevX, prevY - prevR, prevZ, prevX, prevY + prevR, prevZ,
                    curX,  curY + curR,   curZ,  curX,  curY - curR,   curZ,
                    rLow, gLow, bLow, prevA, RGB_ICE_MIST[0], RGB_ICE_MIST[1], RGB_ICE_MIST[2], curA);
            addSolidGradQuad(vc, mat,
                    prevX - perpX * prevR, prevY, prevZ - perpZ * prevR,
                    prevX + perpX * prevR, prevY, prevZ + perpZ * prevR,
                    curX + perpX * curR,   curY,  curZ + perpZ * curR,
                    curX - perpX * curR,   curY,  curZ - perpZ * curR,
                    rLow, gLow, bLow, prevA, RGB_ICE_MIST[0], RGB_ICE_MIST[1], RGB_ICE_MIST[2], curA);

            if (drawThorns && (i % 2 == 1) && i < segs) {
                float side = ((i & 2) == 0) ? +1.0F : -1.0F;
                float thornLen = 0.21F * (1.0F - t * 0.35F);
                float tx = curX + (perpX * side * 0.85F + dirX * 0.45F) * thornLen;
                float ty = curY + 0.13F * (1.0F - t * 0.3F);
                float tz = curZ + (perpZ * side * 0.85F + dirZ * 0.45F) * thornLen;
                float bw = 0.030F;
                addSolidGradQuad(vc, mat,
                        curX - dirX * bw, curY, curZ - dirZ * bw,
                        curX + dirX * bw, curY, curZ + dirZ * bw,
                        tx, ty, tz, tx, ty, tz,
                        rLow, gLow, bLow, curA, RGB_SNOW_WHITE[0], RGB_SNOW_WHITE[1], RGB_SNOW_WHITE[2], curA);
            }

            prevX = curX; prevY = curY; prevZ = curZ;
            prevR = curR; prevA = curA;
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 2. ROSES TRACKING ENEMIES + VARIED-HEIGHT TILTED OPEN-GROUND ROSES (15°-35°)
    //    + CRIMSON BLOOM SHIFT AT 1.1s -> 1.5s (#00B0FF -> #FF1744 / #F50057)!
    // ─────────────────────────────────────────────────────────────────────────

    private static void renderRosesAndConnectingVinesSolid(Matrix4f mat, VertexConsumer vc, Camera camera, Vec3 camPos,
                                                           double now, List<BlueRoseBloomNode> roses) {
        for (int idx = 0; idx < roses.size(); idx++) {
            BlueRoseBloomNode cr = roses.get(idx);
            float elapsed = (float) (now - cr.startTick);
            float age = Mth.clamp(elapsed / cr.durationTicks, 0.0F, 1.0F);
            float fade = SmoothAnimMath.envelope(age, 0.07F, 0.90F);
            if (fade <= 0.01F) continue;
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, cr.x, cr.y + cr.roseY, cr.z, 3.5, MAX_VFX_DIST)) continue;

            boolean lowLod = isFarLod(camPos, cr.x, cr.y, cr.z);

            // Chuyển sắc đỏ pha lê (Crimson Bloom Shift) CHÍNH XÁC trong 0.4s cuối: 1.1s (22t) -> 1.5s (30t)!
            float crimsonShift = SmoothAnimMath.smoothstep(Mth.clamp((elapsed - 22.0F) / 8.0F, 0.0F, 1.0F));
            float bloomOpen = SmoothAnimMath.easeOutCubic(Mth.clamp(age / 0.85F, 0.0F, 1.0F));
            float vineGrow = SmoothAnimMath.easeOutCubic(Mth.clamp(age / 0.30F, 0.0F, 1.0F));
            float roseScale = cr.scale * Mth.lerp(SmoothAnimMath.easeOutCubic(Mth.clamp(age / 0.28F, 0.0F, 1.0F)), 0.18F, 1.0F);

            float ox = (float) (cr.ox - camPos.x);
            float oy = (float) (cr.oy - camPos.y);
            float oz = (float) (cr.oz - camPos.z);

            float bx = (float) (cr.x - camPos.x);
            float by = (float) (cr.y - camPos.y);
            float bz = (float) (cr.z - camPos.z);

            int vineA = Mth.clamp(Math.round(215.0F * fade), 0, 232);
            int vBaseR = Math.round(Mth.lerp(crimsonShift * 0.65F, RGB_OCEAN_ICE[0], RGB_ROSE_CRIMSON[0]));
            int vBaseG = Math.round(Mth.lerp(crimsonShift * 0.65F, RGB_OCEAN_ICE[1], RGB_ROSE_CRIMSON[1]));
            int vBaseB = Math.round(Mth.lerp(crimsonShift * 0.65F, RGB_OCEAN_ICE[2], RGB_ROSE_CRIMSON[2]));

            // A. Nhánh dây leo băng có gai bò từ TÂM VÒNG ẤN tới đúng vị trí mục tiêu / gốc bông hoa!
            float ddx = bx - ox, ddz = bz - oz;
            float distHoriz = Mth.sqrt(ddx * ddx + ddz * ddz);
            if (distHoriz > 0.35F) {
                float dirX = ddx / distHoriz, dirZ = ddz / distHoriz;
                float perpX = -dirZ, perpZ = dirX;
                int cSegs = lowLod ? 5 : 10;
                float pPrevX = ox, pPrevY = oy + 0.06F, pPrevZ = oz;
                for (int i = 1; i <= cSegs; i++) {
                    float t = (i / (float) cSegs) * vineGrow;
                    float sway = Mth.sin(t * 7.0F + cr.outYawRad) * 0.26F * Mth.sin(t * Mth.PI);
                    float curX = Mth.lerp(t, ox, bx) + perpX * sway;
                    float curZ = Mth.lerp(t, oz, bz) + perpZ * sway;
                    // Nếu là bãi đất trống: cuối nhánh dây leo uốn cong mượt vươn lên đúng độ cao roseY (0.25..0.95b)!
                    float stemLift = (!cr.wrapTargetBody && t > 0.62F)
                            ? SmoothAnimMath.smoothstep((t - 0.62F) / 0.38F) * (cr.roseY - 0.06F)
                            : 0.0F;
                    float curY = Mth.lerp(t, oy + 0.06F, by + 0.06F) + stemLift;
                    float w0 = Mth.lerp(t, 0.042F, 0.026F);
                    addSolidGradQuad(vc, mat,
                            pPrevX, pPrevY - w0, pPrevZ, pPrevX, pPrevY + w0, pPrevZ,
                            curX,   curY + w0,   curZ,   curX,   curY - w0,   curZ,
                            vBaseR, vBaseG, vBaseB, vineA, RGB_ICE_MIST[0], RGB_ICE_MIST[1], RGB_ICE_MIST[2], vineA);
                    addSolidGradQuad(vc, mat,
                            pPrevX - perpX * w0, pPrevY, pPrevZ - perpZ * w0,
                            pPrevX + perpX * w0, pPrevY, pPrevZ + perpZ * w0,
                            curX + perpX * w0,   curY,   curZ + perpZ * w0,
                            curX - perpX * w0,   curY,   curZ - perpZ * w0,
                            vBaseR, vBaseG, vBaseB, vineA, RGB_ICE_MIST[0], RGB_ICE_MIST[1], RGB_ICE_MIST[2], vineA);
                    if (!lowLod && (i % 3 == 1)) {
                        float side = ((i & 1) == 0) ? 1.0F : -1.0F;
                        float tx = curX + (perpX * side * 0.85F + dirX * 0.4F) * 0.18F;
                        float ty = curY + 0.10F;
                        float tz = curZ + (perpZ * side * 0.85F + dirZ * 0.4F) * 0.18F;
                        addSolidGradQuad(vc, mat,
                                curX - dirX * 0.026F, curY, curZ - dirZ * 0.026F,
                                curX + dirX * 0.026F, curY, curZ + dirZ * 0.026F,
                                tx, ty, tz, tx, ty, tz,
                                vBaseR, vBaseG, vBaseB, vineA, RGB_SNOW_WHITE[0], RGB_SNOW_WHITE[1], RGB_SNOW_WHITE[2], vineA);
                    }
                    pPrevX = curX; pPrevY = curY; pPrevZ = curZ;
                }
            }

            // B. Nếu là KẺ ĐỊCH bị đóng băng: quấn xoắn dây leo gai trực tiếp quanh chân/thân lên tầm ngực!
            if (cr.wrapTargetBody) {
                float maxH = (cr.roseY + 0.25F) * vineGrow;
                int vSegs = lowLod ? 6 : 12;
                float vineR = 0.036F;
                for (int v = 0; v < 2; v++) {
                    float phase = cr.outYawRad + v * Mth.PI;
                    for (int i = 0; i < vSegs; i++) {
                        float t0 = i / (float) vSegs;
                        float t1 = (i + 1) / (float) vSegs;
                        float y0 = by + 0.05F + t0 * maxH;
                        float y1 = by + 0.05F + t1 * maxH;
                        float r0 = Mth.lerp(t0, 0.48F, 0.34F);
                        float r1 = Mth.lerp(t1, 0.48F, 0.34F);
                        float a0 = phase + t0 * Mth.TWO_PI * 1.70F;
                        float a1 = phase + t1 * Mth.TWO_PI * 1.70F;
                        float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
                        float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
                        float px0 = bx + c0 * r0, pz0 = bz + s0 * r0;
                        float px1 = bx + c1 * r1, pz1 = bz + s1 * r1;
                        float w0 = vineR * (1.0F - t0 * 0.28F);
                        float w1 = vineR * (1.0F - t1 * 0.28F);

                        addSolidGradQuad(vc, mat,
                                px0, y0 - w0, pz0, px0, y0 + w0, pz0,
                                px1, y1 + w1, pz1, px1, y1 - w1, pz1,
                                vBaseR, vBaseG, vBaseB, vineA, RGB_ICE_MIST[0], RGB_ICE_MIST[1], RGB_ICE_MIST[2], vineA);
                        if (!lowLod && (i % 3 == 1)) {
                            float tx = px1 + c1 * 0.15F, ty = y1 + 0.05F, tz = pz1 + s1 * 0.15F;
                            addSolidGradQuad(vc, mat,
                                    px1, y1 - 0.024F, pz1, px1, y1 + 0.024F, pz1,
                                    tx, ty, tz, tx, ty, tz,
                                    vBaseR, vBaseG, vBaseB, vineA, RGB_SNOW_WHITE[0], RGB_SNOW_WHITE[1], RGB_SNOW_WHITE[2], vineA);
                        }
                    }
                }
            }

            // C. Hoa Hồng Băng Pha Lê Chuẩn Tỷ Lệ (đường kính khóa chặt 0.55 - 0.85 block!)
            //    kèm đài hoa băng nhọn nhỏ bên dưới nụ + tương phản pha lê (#0D47A1 -> #00E5FF -> #FFFFFF)
            //    và chuyển sắc đỏ pha lê (#FF1744) trong 0.4s cuối (1.1s -> 1.5s)!
            float roseX = bx;
            float roseY = by + cr.roseY;
            float roseZ = bz;
            float faceYaw = cr.outYawRad;
            if (cr.wrapTargetBody) {
                // Gắn trực tiếp lên mặt trước thân mục tiêu bị đóng băng (hướng nhẹ về phía người thi triển để nhìn cực rõ!)
                faceYaw = cr.outYawRad + Mth.PI;
                roseX = bx + Mth.cos(faceYaw) * 0.30F;
                roseZ = bz + Mth.sin(faceYaw) * 0.30F;
            }
            float baseSpinRad = faceYaw + age * 0.32F;

            // Hệ trục trực chuẩn của bông hoa nghiêng tự nhiên 15° - 35° (0 pushPose!)
            float co = Mth.cos(faceYaw), so = Mth.sin(faceYaw);
            float ct = Mth.cos(cr.outTiltRad), st = Mth.sin(cr.outTiltRad);
            float stemUx = co * st,  stemUy = ct,  stemUz = so * st;
            float stemRx = co * ct,  stemRy = -st, stemRz = so * ct;
            float stemFx = -so,      stemFy = 0.0F, stemFz = co;

            // Tương phản pha lê sắc nét: Tâm xanh sapphire đậm #0D47A1 -> Thân xanh ngọc #00E5FF -> Viền mép cánh trắng tuyết #FFFFFF!
            int inR = Math.round(Mth.lerp(crimsonShift, RGB_SAPPHIRE[0], RGB_ROSE_CRIMSON[0]));
            int inG = Math.round(Mth.lerp(crimsonShift, RGB_SAPPHIRE[1], RGB_ROSE_CRIMSON[1]));
            int inB = Math.round(Mth.lerp(crimsonShift, RGB_SAPPHIRE[2], RGB_ROSE_CRIMSON[2]));

            int midR = Math.round(Mth.lerp(crimsonShift, RGB_ICE_CYAN[0], RGB_ROSE_CRIMSON[0]));
            int midG = Math.round(Mth.lerp(crimsonShift, RGB_ICE_CYAN[1], RGB_ROSE_PINK[1]));
            int midB = Math.round(Mth.lerp(crimsonShift, RGB_ICE_CYAN[2], RGB_ROSE_PINK[2]));

            int lipR = Math.round(Mth.lerp(crimsonShift * 0.32F, RGB_SNOW_WHITE[0], RGB_ROSE_CRIMSON[0]));
            int lipG = Math.round(Mth.lerp(crimsonShift * 0.32F, RGB_SNOW_WHITE[1], RGB_ROSE_CRIMSON[1]));
            int lipB = Math.round(Mth.lerp(crimsonShift * 0.32F, RGB_SNOW_WHITE[2], RGB_ROSE_CRIMSON[2]));

            int sepalA = Mth.clamp(Math.round(226.0F * fade), 0, 238);
            int innerA = Mth.clamp(Math.round(240.0F * fade), 0, 248);
            int midA   = Mth.clamp(Math.round(228.0F * fade), 0, 238);
            int outerA = Mth.clamp(Math.round(218.0F * fade), 0, 232);

            // 0. Đài hoa băng nhọn nhỏ (5 lá đài sắc nhọn + chén đế pha lê) nâng đỡ ngay bên dưới nụ hoa!
            float calyxOff = -0.022F * roseScale;
            emitPointedIceSepals(mat, vc,
                    roseX + stemUx * calyxOff, roseY + stemUy * calyxOff, roseZ + stemUz * calyxOff,
                    stemRx, stemRy, stemRz, stemUx, stemUy, stemUz, stemFx, stemFy, stemFz,
                    baseSpinRad + 0.31F, 0.21F * roseScale, 0.052F * roseScale,
                    inR, inG, inB, midR, midG, midB, lipR, lipG, lipB, sepalA, lowLod);

            // Tầng 1 (Nụ trong cùng): 5 cánh cúp khép sâu (#0D47A1 -> #00E5FF)
            float h1 = 0.042F * roseScale;
            emitTiltedCuppedRoseTier(mat, vc,
                    roseX + stemUx * h1, roseY + stemUy * h1, roseZ + stemUz * h1,
                    stemRx, stemRy, stemRz, stemUx, stemUy, stemUz, stemFx, stemFy, stemFz,
                    5, baseSpinRad + 0.22F, Mth.lerp(bloomOpen, 12.0F, 26.0F) * Mth.DEG_TO_RAD,
                    0.165F * roseScale, 0.082F * roseScale, 0.025F * roseScale,
                    inR, inG, inB, inR, inG, inB, midR, midG, midB, innerA, lowLod);

            // Tầng 2 (Tầng giữa): 6 cánh cúp xen kẽ (#0D47A1 -> #00E5FF -> viền #FFFFFF)
            float h2 = 0.020F * roseScale;
            emitTiltedCuppedRoseTier(mat, vc,
                    roseX + stemUx * h2, roseY + stemUy * h2, roseZ + stemUz * h2,
                    stemRx, stemRy, stemRz, stemUx, stemUy, stemUz, stemFx, stemFy, stemFz,
                    6, baseSpinRad + 0.56F, Mth.lerp(bloomOpen, 24.0F, 50.0F) * Mth.DEG_TO_RAD,
                    0.245F * roseScale, 0.118F * roseScale, 0.042F * roseScale,
                    inR, inG, inB, midR, midG, midB, lipR, lipG, lipB, midA, lowLod);

            // Tầng 3 (Cánh ngoài): 7 cánh xòe chuẩn đường kính 0.55 - 0.85b (#0D47A1 -> #00E5FF -> mép phát sáng #FFFFFF!)
            emitTiltedCuppedRoseTier(mat, vc,
                    roseX, roseY, roseZ,
                    stemRx, stemRy, stemRz, stemUx, stemUy, stemUz, stemFx, stemFy, stemFz,
                    7, baseSpinRad, Mth.lerp(bloomOpen, 36.0F, 76.0F) * Mth.DEG_TO_RAD,
                    0.305F * roseScale, 0.145F * roseScale, 0.056F * roseScale,
                    inR, inG, inB, midR, midG, midB, lipR, lipG, lipB, outerA, lowLod);
        }
    }

    /**
     * Dựng **đài hoa băng nhọn nhỏ (5 lá đài pha lê sắc cạnh + chén đế)** ôm sát ngay bên dưới nụ hoa hồng!
     */
    private static void emitPointedIceSepals(Matrix4f mat, VertexConsumer vc,
                                             float cx, float cy, float cz,
                                             float sRx, float sRy, float sRz,
                                             float sUx, float sUy, float sUz,
                                             float sFx, float sFy, float sFz,
                                             float startYawRad, float sepalLen, float sepalHalfW,
                                             int inR, int inG, int inB,
                                             int midR, int midG, int midB,
                                             int lipR, int lipG, int lipB,
                                             int alpha, boolean lowLod) {
        int count = 5;
        // Chén đế nhỏ đóng kín đáy hoa chỗ nối với mắt dây leo băng
        float cupR = sepalHalfW * 1.45F;
        float stemBotX = cx - sUx * (sepalLen * 0.34F);
        float stemBotY = cy - sUy * (sepalLen * 0.34F);
        float stemBotZ = cz - sUz * (sepalLen * 0.34F);

        for (int i = 0; i < count; i++) {
            float yaw = startYawRad + (Mth.TWO_PI * i) / count;
            float nextYaw = startYawRad + (Mth.TWO_PI * (i + 1)) / count;
            float c0 = Mth.cos(yaw), s0 = Mth.sin(yaw);
            float c1 = Mth.cos(nextYaw), s1 = Mth.sin(nextYaw);

            float radX = sRx * c0 + sFx * s0;
            float radY = sRy * c0 + sFy * s0;
            float radZ = sRz * c0 + sFz * s0;

            float tanX = -sRx * s0 + sFx * c0;
            float tanY = -sRy * s0 + sFy * c0;
            float tanZ = -sRz * s0 + sFz * c0;

            // Mặt chóp ngược của chén đế pha lê
            if (!lowLod) {
                float r1x = sRx * c1 + sFx * s1;
                float r1y = sRy * c1 + sFy * s1;
                float r1z = sRz * c1 + sFz * s1;
                addSolidGradQuad(vc, mat,
                        cx + radX * cupR, cy + radY * cupR, cz + radZ * cupR,
                        cx + r1x * cupR,  cy + r1y * cupR,  cz + r1z * cupR,
                        stemBotX, stemBotY, stemBotZ, stemBotX, stemBotY, stemBotZ,
                        midR, midG, midB, alpha, inR, inG, inB, alpha);
            }

            // 1 lá đài băng nhọn vươn ngang-hơi chúc xuống đỡ cánh hoa (gốc sapphire -> giữa cyan -> mũi nhọn trắng tuyết!)
            float baseX = cx + radX * (cupR * 0.72F);
            float baseY = cy + radY * (cupR * 0.72F);
            float baseZ = cz + radZ * (cupR * 0.72F);

            float midOut = sepalLen * 0.48F;
            float midDrop = -sepalLen * 0.08F;
            float mx = baseX + radX * midOut + sUx * midDrop;
            float my = baseY + radY * midOut + sUy * midDrop;
            float mz = baseZ + radZ * midOut + sUz * midDrop;

            float tipOut = sepalLen;
            float tipDrop = -sepalLen * 0.30F;
            float tx = baseX + radX * tipOut + sUx * tipDrop;
            float ty = baseY + radY * tipOut + sUy * tipDrop;
            float tz = baseZ + radZ * tipOut + sUz * tipDrop;

            float bw = sepalHalfW * 0.85F;
            float mw = sepalHalfW;

            addSolidGradQuad(vc, mat,
                    baseX - tanX * bw, baseY - tanY * bw, baseZ - tanZ * bw,
                    baseX + tanX * bw, baseY + tanY * bw, baseZ + tanZ * bw,
                    mx + tanX * mw,    my + tanY * mw,    mz + tanZ * mw,
                    mx - tanX * mw,    my - tanY * mw,    mz - tanZ * mw,
                    inR, inG, inB, alpha, midR, midG, midB, alpha);
            addSolidGradQuad(vc, mat,
                    mx - tanX * mw, my - tanY * mw, mz - tanZ * mw,
                    mx + tanX * mw, my + tanY * mw, mz + tanZ * mw,
                    tx, ty, tz, tx, ty, tz,
                    midR, midG, midB, alpha, lipR, lipG, lipB, alpha);
        }
    }

    /**
     * Phát 1 tầng cánh hoa hồng cúp khum 3D xoay theo hệ trục nghiêng tự nhiên `(stemR, stemU, stemF)`
     * với dải tương phản pha lê 3 bậc (**gốc sapphire `#0D47A1` -> thân xanh ngọc `#00E5FF` -> viền sáng `#FFFFFF`**)!
     */
    private static void emitTiltedCuppedRoseTier(Matrix4f mat, VertexConsumer vc,
                                                 float cx, float cy, float cz,
                                                 float sRx, float sRy, float sRz,
                                                 float sUx, float sUy, float sUz,
                                                 float sFx, float sFy, float sFz,
                                                 int petals, float startYawRad, float petalTiltRad,
                                                 float len, float halfW, float ringOffset,
                                                 int rBase, int gBase, int bBase,
                                                 int rMid, int gMid, int bMid,
                                                 int rLip, int gLip, int bLip,
                                                 int alpha, boolean lowLod) {
        float cp = Mth.cos(petalTiltRad);
        float sp = Mth.sin(petalTiltRad);
        float cupScale = halfW * 1.18F;

        for (int p = 0; p < petals; p++) {
            float yaw = startYawRad + (Mth.TWO_PI * p) / petals;
            float cyaw = Mth.cos(yaw);
            float syaw = Mth.sin(yaw);

            float radX = sRx * cyaw + sFx * syaw;
            float radY = sRy * cyaw + sFy * syaw;
            float radZ = sRz * cyaw + sFz * syaw;

            float lx = -sRx * syaw + sFx * cyaw;
            float ly = -sRy * syaw + sFy * cyaw;
            float lz = -sRz * syaw + sFz * cyaw;

            float ux = radX * sp + sUx * cp;
            float uy = radY * sp + sUy * cp;
            float uz = radZ * sp + sUz * cp;

            float nx = radX * cp - sUx * sp;
            float ny = radY * cp - sUy * sp;
            float nz = radZ * cp - sUz * sp;

            float ox = cx + radX * ringOffset;
            float oy = cy + radY * ringOffset;
            float oz = cz + radZ * ringOffset;

            int step = lowLod ? 2 : 1;
            for (int r = 0; r < 3; ) {
                int rNext = Math.min(3, r + step);
                float t0 = PETAL_Y[r], t1 = PETAL_Y[rNext];
                float y0 = t0 * len, y1 = t1 * len;
                float w0 = PETAL_W[r] * halfW, w1 = PETAL_W[rNext] * halfW;
                float zm0 = PETAL_Z_MID[r] * cupScale, zm1 = PETAL_Z_MID[rNext] * cupScale;
                float ze0 = PETAL_Z_EDG[r] * cupScale, ze1 = PETAL_Z_EDG[rNext] * cupScale;

                float m0x = ox + ux * y0 + nx * zm0, m0y = oy + uy * y0 + ny * zm0, m0z = oz + uz * y0 + nz * zm0;
                float l0x = ox + ux * y0 + nx * ze0 - lx * w0, l0y = oy + uy * y0 + ny * ze0 - ly * w0, l0z = oz + uz * y0 + nz * ze0 - lz * w0;
                float r0x = ox + ux * y0 + nx * ze0 + lx * w0, r0y = oy + uy * y0 + ny * ze0 + ly * w0, r0z = oz + uz * y0 + nz * ze0 + lz * w0;

                float m1x = ox + ux * y1 + nx * zm1, m1y = oy + uy * y1 + ny * zm1, m1z = oz + uz * y1 + nz * zm1;
                float l1x = ox + ux * y1 + nx * ze1 - lx * w1, l1y = oy + uy * y1 + ny * ze1 - ly * w1, l1z = oz + uz * y1 + nz * ze1 - lz * w1;
                float r1x = ox + ux * y1 + nx * ze1 + lx * w1, r1y = oy + uy * y1 + ny * ze1 + ly * w1, r1z = oz + uz * y1 + nz * ze1 + lz * w1;

                // Nội suy pha lê 3 bậc sắc nét: gốc (0.0) -> thân xanh ngọc (0.58) -> mép cánh phát sáng trắng tuyết (1.0)!
                int cr0, cg0, cb0, cr1, cg1, cb1;
                if (t0 < 0.58F) {
                    float f = t0 / 0.58F;
                    cr0 = Math.round(Mth.lerp(f, rBase, rMid));
                    cg0 = Math.round(Mth.lerp(f, gBase, gMid));
                    cb0 = Math.round(Mth.lerp(f, bBase, bMid));
                } else {
                    float f = (t0 - 0.58F) / 0.42F;
                    cr0 = Math.round(Mth.lerp(f, rMid, rLip));
                    cg0 = Math.round(Mth.lerp(f, gMid, gLip));
                    cb0 = Math.round(Mth.lerp(f, bMid, bLip));
                }
                if (t1 < 0.58F) {
                    float f = t1 / 0.58F;
                    cr1 = Math.round(Mth.lerp(f, rBase, rMid));
                    cg1 = Math.round(Mth.lerp(f, gBase, gMid));
                    cb1 = Math.round(Mth.lerp(f, bBase, bMid));
                } else {
                    float f = (t1 - 0.58F) / 0.42F;
                    cr1 = Math.round(Mth.lerp(f, rMid, rLip));
                    cg1 = Math.round(Mth.lerp(f, gMid, gLip));
                    cb1 = Math.round(Mth.lerp(f, bMid, bLip));
                }

                addSolidGradQuad(vc, mat, l0x, l0y, l0z, m0x, m0y, m0z, m1x, m1y, m1z, l1x, l1y, l1z,
                        cr0, cg0, cb0, alpha, cr1, cg1, cb1, alpha);
                addSolidGradQuad(vc, mat, m0x, m0y, m0z, r0x, r0y, r0z, r1x, r1y, r1z, m1x, m1y, m1z,
                        cr0, cg0, cb0, alpha, cr1, cg1, cb1, alpha);

                r = rNext;
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 3. CLEAR-VISION BLOOM SHATTER (MỐC 1.5s — 0 LÓA MÙ MÀN HÌNH!)
    //    1 vòng sóng mỏng sát đất (cao 0.6b, alpha 0.55 -> 0.0) + 32 mảnh pha lê hình thoi (alpha 0.75)
    // ─────────────────────────────────────────────────────────────────────────

    private static void renderClearIceShatterSolid(Matrix4f mat, VertexConsumer vc, Camera camera, Vec3 camPos,
                                                   double now, List<IceShatterWave> shatters) {
        for (int idx = 0; idx < shatters.size(); idx++) {
            IceShatterWave sh = shatters.get(idx);
            float age = Mth.clamp((float) ((now - sh.startTick) / sh.durationTicks), 0.0F, 1.0F);
            if (age >= 1.0F) continue;
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, sh.cx, sh.cy + 1.0, sh.cz, sh.maxRadius + 1.5, MAX_VFX_DIST)) continue;

            boolean lowLod = isFarLod(camPos, sh.cx, sh.cy, sh.cz);
            float bx = (float) (sh.cx - camPos.x);
            float by = (float) (sh.cy - camPos.y);
            float bz = (float) (sh.cz - camPos.z);

            // A. 1 Vòng Sóng Xung Kích Băng Mỏng Sát Mặt Đất (cao 0.60b, alpha 0.55 -> 0.0)
            float expand = SmoothAnimMath.easeOutExpo(age);
            float rOuter = Mth.lerp(expand, 0.55F, sh.maxRadius);
            float rInner = Math.max(0.15F, rOuter - Mth.lerp(age, 0.90F, 0.25F));
            float ringH = 0.60F * (1.0F - age * 0.45F);
            float ringFade = 1.0F - SmoothAnimMath.easeInOutCubic(age);
            int ringA = Mth.clamp(Math.round(140.0F * ringFade), 0, 145);

            if (ringA > 2) {
                int segs = lowLod ? 12 : 24;
                float[] rCos = lowLod ? RING12_COS : RING24_COS;
                float[] rSin = lowLod ? RING12_SIN : RING24_SIN;
                for (int i = 0; i < segs; i++) {
                    float c0 = rCos[i], s0 = rSin[i];
                    float c1 = rCos[i + 1], s1 = rSin[i + 1];
                    addSolidGradQuad(vc, mat,
                            bx + c0 * rOuter, by + 0.04F, bz + s0 * rOuter,
                            bx + c1 * rOuter, by + 0.04F, bz + s1 * rOuter,
                            bx + c1 * rOuter, by + 0.04F + ringH, bz + s1 * rOuter,
                            bx + c0 * rOuter, by + 0.04F + ringH, bz + s0 * rOuter,
                            RGB_BLUE_ROSE[0], RGB_BLUE_ROSE[1], RGB_BLUE_ROSE[2], ringA,
                            RGB_ICE_MIST[0], RGB_ICE_MIST[1], RGB_ICE_MIST[2], 0);
                    addSolidGradQuad(vc, mat,
                            bx + c0 * rInner, by + 0.05F, bz + s0 * rInner,
                            bx + c1 * rInner, by + 0.05F, bz + s1 * rInner,
                            bx + c1 * rOuter, by + 0.05F, bz + s1 * rOuter,
                            bx + c0 * rOuter, by + 0.05F, bz + s0 * rOuter,
                            RGB_BLUE_ROSE[0], RGB_BLUE_ROSE[1], RGB_BLUE_ROSE[2], 0,
                            RGB_ICE_MIST[0], RGB_ICE_MIST[1], RGB_ICE_MIST[2], ringA);
                }
            }

            // B. 32 Mảnh Pha Lê Hình Thoi Nhỏ Trong Suốt (alpha 0.75 -> 0.0), xen lẫn mảnh đỏ pha lê từ hoa hồng vỡ!
            float shardFade = 1.0F - SmoothAnimMath.smoothstep(Mth.clamp((age - 0.30F) / 0.70F, 0.0F, 1.0F));
            int shardA = Mth.clamp(Math.round(191.0F * shardFade), 0, 195);
            if (shardA > 2) {
                float shardProg = SmoothAnimMath.easeOutQuart(age);
                int shardStep = lowLod ? 2 : 1;
                for (int i = 0; i < 32; i += shardStep) {
                    float az = (Mth.TWO_PI * i) / 32.0F + (i % 3) * 0.14F;
                    float elev = (12.0F + (i % 5) * 12.0F) * Mth.DEG_TO_RAD;
                    float dist = sh.maxRadius * (0.42F + (i % 5) * 0.14F) * shardProg;
                    float sx = bx + Mth.cos(az) * Mth.cos(elev) * dist;
                    float sy = by + 0.30F + Mth.sin(elev) * dist * 0.65F + Mth.sin(age * Mth.PI) * 0.60F;
                    float sz = bz + Mth.sin(az) * Mth.cos(elev) * dist;
                    float szRad = (0.085F + (i % 3) * 0.028F) * (1.0F - age * 0.42F);
                    float rotYaw = (float) ((now - sh.startTick) * (0.42 + (i % 4) * 0.11) + i * 0.58);
                    float rotPitch = 0.50F + i * 0.31F;

                    int[] lowC = (i % 4 == 0) ? RGB_ROSE_CRIMSON : RGB_OCEAN_ICE;
                    int[] hiC = (i % 4 == 0) ? RGB_ROSE_PINK : RGB_ICE_MIST;
                    emitRotatedDiamondShard(vc, mat, sx, sy, sz, rotYaw, rotPitch, szRad, szRad * 2.0F,
                            lowC[0], lowC[1], lowC[2], hiC[0], hiC[1], hiC[2], shardA);
                }
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 4. SONIC LEAP — CRESCENT ICE SLASH FROM AIR + 8 SMALL FACETED ICE CLUSTERS
    // ─────────────────────────────────────────────────────────────────────────

    private static void renderSonicLeapsPass(Matrix4f mat, VertexConsumer vc, Camera camera, Vec3 camPos,
                                             double now, List<SonicLeapEffect> leaps, boolean glowPass) {
        for (int idx = 0; idx < leaps.size(); idx++) {
            SonicLeapEffect sl = leaps.get(idx);
            float age = Mth.clamp((float) ((now - sl.startTick) / sl.durationTicks), 0.0F, 1.0F);
            float fade = SmoothAnimMath.envelope(age, 0.05F, 0.62F);
            if (fade <= 0.01F) continue;
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, sl.ix, sl.iy + 1.2, sl.iz, sl.leapDist + 5.0, MAX_VFX_DIST)) continue;

            boolean lowLod = isFarLod(camPos, sl.ix, sl.iy, sl.iz);
            float bx = (float) (sl.ix - camPos.x);
            float by = (float) (sl.iy - camPos.y);
            float bz = (float) (sl.iz - camPos.z);

            float yr = sl.yawDeg * Mth.DEG_TO_RAD;
            float fx = -Mth.sin(yr), fz = Mth.cos(yr);
            float lx = Mth.cos(yr),  lz = Mth.sin(yr);

            float waveProg = SmoothAnimMath.easeOutExpo(Mth.clamp(age / 0.38F, 0.0F, 1.0F));
            float waveFade = SmoothAnimMath.envelope(Mth.clamp(age / 0.76F, 0.0F, 1.0F), 0.05F, 0.45F);
            if (waveFade > 0.01F) {
                int cSegs = lowLod ? 8 : 16;
                float rOuter = 3.70F * Mth.lerp(waveProg, 0.55F, 1.05F);
                float thickness = glowPass ? 1.25F : 0.92F;
                float cx = bx + fx * Mth.lerp(waveProg, -sl.leapDist * 0.25F, +1.55F);
                float cy = by + Mth.lerp(waveProg, 1.85F, 0.48F);
                float cz = bz + fz * Mth.lerp(waveProg, -sl.leapDist * 0.25F, +1.55F);
                int cAlpha = Mth.clamp(Math.round((glowPass ? 165.0F : 225.0F) * waveFade), 0, 238);

                float cr = Mth.cos(42.0F * Mth.DEG_TO_RAD);
                float sr = Mth.sin(42.0F * Mth.DEG_TO_RAD);
                float rx = lx * cr, ry = sr, rz = lz * cr;

                for (int i = 0; i < cSegs; i++) {
                    float u0 = i / (float) cSegs;
                    float u1 = (i + 1) / (float) cSegs;
                    float a0 = Mth.lerp(u0, -86.0F, +86.0F) * Mth.DEG_TO_RAD;
                    float a1 = Mth.lerp(u1, -86.0F, +86.0F) * Mth.DEG_TO_RAD;
                    float env0 = Mth.sin(u0 * Mth.PI);
                    float env1 = Mth.sin(u1 * Mth.PI);
                    float ri0 = rOuter - thickness * env0;
                    float ri1 = rOuter - thickness * env1;
                    float s0 = Mth.sin(a0), c0 = Mth.cos(a0);
                    float s1 = Mth.sin(a1), c1 = Mth.cos(a1);

                    float ix0 = cx + rx * (s0 * ri0) + fx * (c0 * ri0);
                    float iy0 = cy + ry * (s0 * ri0);
                    float iz0 = cz + rz * (s0 * ri0) + fz * (c0 * ri0);

                    float ox0 = cx + rx * (s0 * rOuter) + fx * (c0 * rOuter);
                    float oy0 = cy + ry * (s0 * rOuter);
                    float oz0 = cz + rz * (s0 * rOuter) + fz * (c0 * rOuter);

                    float ox1 = cx + rx * (s1 * rOuter) + fx * (c1 * rOuter);
                    float oy1 = cy + ry * (s1 * rOuter);
                    float oz1 = cz + rz * (s1 * rOuter) + fz * (c1 * rOuter);

                    float ix1 = cx + rx * (s1 * ri1) + fx * (c1 * ri1);
                    float iy1 = cy + ry * (s1 * ri1);
                    float iz1 = cz + rz * (s1 * ri1) + fz * (c1 * ri1);

                    int aEdge0 = Math.round(cAlpha * env0);
                    int aEdge1 = Math.round(cAlpha * env1);
                    if (glowPass) {
                        addBeamGradQuad(vc, mat, ix0, iy0, iz0, ox0, oy0, oz0, ox1, oy1, oz1, ix1, iy1, iz1,
                                u0, u1, RGB_ICE_CYAN[0], RGB_ICE_CYAN[1], RGB_ICE_CYAN[2], aEdge0,
                                RGB_SNOW_WHITE[0], RGB_SNOW_WHITE[1], RGB_SNOW_WHITE[2], aEdge1);
                    } else {
                        addSolidGradQuad(vc, mat, ix0, iy0, iz0, ix1, iy1, iz1, ox1, oy1, oz1, ox0, oy0, oz0,
                                RGB_OCEAN_ICE[0], RGB_OCEAN_ICE[1], RGB_OCEAN_ICE[2], aEdge0 / 2,
                                RGB_SNOW_WHITE[0], RGB_SNOW_WHITE[1], RGB_SNOW_WHITE[2], Math.max(aEdge0, aEdge1));
                    }
                }
            }

            if (!glowPass) {
                int bodyA = Mth.clamp(Math.round(160.0F * fade), 0, 180);
                int edgeA = Mth.clamp(Math.round(238.0F * fade), 0, 245);
                float baseYaw = (float) Math.atan2(fz, fx);

                for (int s = 0; s < 8; s++) {
                    float delay = s * 0.028F;
                    float sGrow = SmoothAnimMath.easeOutBack(Mth.clamp((age - delay) / 0.22F, 0.0F, 1.0F));
                    if (sGrow <= 0.02F) continue;
                    float u = s / 7.0F;
                    float zAlong = Mth.lerp(u, -0.45F, +4.40F);
                    float xSide = ((s % 2 == 0) ? 0.34F : -0.34F) + (u - 0.5F) * 0.52F;
                    float px = bx + fx * zAlong + lx * xSide;
                    float pz = bz + fz * zAlong + lz * xSide;
                    float h = (0.82F + (s % 3) * 0.30F + u * 0.24F) * Mth.clamp(sGrow, 0.05F, 1.04F);
                    float rad = 0.13F + (s % 2) * 0.038F;
                    float yaw = baseYaw + ((s % 2 == 0) ? 0.28F : -0.28F);

                    emitFacetedHexIcePrism(mat, vc, px, by - 0.05F, pz, yaw, 0.34F, rad, h,
                            RGB_OCEAN_ICE[0], RGB_OCEAN_ICE[1], RGB_OCEAN_ICE[2],
                            RGB_ICE_CYAN[0], RGB_ICE_CYAN[1], RGB_ICE_CYAN[2],
                            bodyA, edgeA, !lowLod);
                    if (!lowLod) {
                        emitFacetedHexIcePrism(mat, vc, px + lx * ((s % 2 == 0) ? 0.14F : -0.14F), by - 0.05F,
                                pz + lz * ((s % 2 == 0) ? 0.14F : -0.14F),
                                yaw + ((s % 2 == 0) ? 0.55F : -0.55F), 0.56F, rad * 0.65F, h * 0.55F,
                                RGB_OCEAN_ICE[0], RGB_OCEAN_ICE[1], RGB_OCEAN_ICE[2],
                                RGB_ICE_CYAN[0], RGB_ICE_CYAN[1], RGB_ICE_CYAN[2],
                                bodyA, edgeA, false);
                    }
                }
            }
        }
    }

    private static void emitFacetedHexIcePrism(Matrix4f mat, VertexConsumer vc,
                                               float ox, float oy, float oz,
                                               float outYawRad, float tiltRad,
                                               float baseRad, float height,
                                               int bR, int bG, int bB,
                                               int tR, int tG, int tB,
                                               int bodyA, int edgeA, boolean drawAllEdges) {
        float cy = Mth.cos(outYawRad), sy = Mth.sin(outYawRad);
        float ct = Mth.cos(tiltRad),   st = Mth.sin(tiltRad);

        float ux = cy * st,  uy = ct,  uz = sy * st;
        float rx = cy * ct,  ry = -st, rz = sy * ct;
        float fx = -sy,      fy = 0.0F, fz = cy;

        float yMid = height * 0.66F;
        float midRad = baseRad * 0.78F;

        float tipX = ox + ux * height, tipY = oy + uy * height, tipZ = oz + uz * height;
        float midCx = ox + ux * yMid,  midCy = oy + uy * yMid,  midCz = oz + uz * yMid;
        float edgeHalfW = Math.max(0.013F, baseRad * 0.078F);

        for (int i = 0; i < 6; i++) {
            int next = (i + 1) % 6;
            float hc0 = HEX_COS[i], hs0 = HEX_SIN[i];
            float hc1 = HEX_COS[next], hs1 = HEX_SIN[next];

            float b0x = ox + (rx * hc0 + fx * hs0) * baseRad;
            float b0y = oy + (ry * hc0 + fy * hs0) * baseRad;
            float b0z = oz + (rz * hc0 + fz * hs0) * baseRad;

            float b1x = ox + (rx * hc1 + fx * hs1) * baseRad;
            float b1y = oy + (ry * hc1 + fy * hs1) * baseRad;
            float b1z = oz + (rz * hc1 + fz * hs1) * baseRad;

            float m0x = midCx + (rx * hc0 + fx * hs0) * midRad;
            float m0y = midCy + (ry * hc0 + fy * hs0) * midRad;
            float m0z = midCz + (rz * hc0 + fz * hs0) * midRad;

            float m1x = midCx + (rx * hc1 + fx * hs1) * midRad;
            float m1y = midCy + (ry * hc1 + fy * hs1) * midRad;
            float m1z = midCz + (rz * hc1 + fz * hs1) * midRad;

            float shade = (i % 2 == 0) ? 1.0F : 0.80F;
            int rl = Math.round(bR * shade), gl = Math.round(bG * shade), bl = Math.round(bB * shade);
            int rm = Math.round(Mth.lerp(0.62F, rl, tR));
            int gm = Math.round(Mth.lerp(0.62F, gl, tG));
            int bm = Math.round(Mth.lerp(0.62F, bl, tB));

            addSolidGradQuad(vc, mat, b0x, b0y, b0z, b1x, b1y, b1z, m1x, m1y, m1z, m0x, m0y, m0z,
                    rl, gl, bl, bodyA, rm, gm, bm, bodyA);
            addSolidGradQuad(vc, mat, m0x, m0y, m0z, m1x, m1y, m1z, tipX, tipY, tipZ, tipX, tipY, tipZ,
                    rm, gm, bm, bodyA, tR, tG, tB, bodyA);

            if (drawAllEdges || (i & 1) == 0) {
                float tx = -rx * hs0 + fx * hc0, ty = -ry * hs0 + fy * hc0, tz = -rz * hs0 + fz * hc0;
                float nx = (rx * hc0 + fx * hs0) * 0.011F;
                float ny = (ry * hc0 + fy * hs0) * 0.011F;
                float nz = (rz * hc0 + fz * hs0) * 0.011F;
                float eb0x = b0x + nx, eb0y = b0y + ny, eb0z = b0z + nz;
                float em0x = m0x + nx, em0y = m0y + ny, em0z = m0z + nz;
                float wTop = edgeHalfW * 0.35F;

                addSolidGradQuad(vc, mat,
                        eb0x - tx * edgeHalfW, eb0y - ty * edgeHalfW, eb0z - tz * edgeHalfW,
                        eb0x + tx * edgeHalfW, eb0y + ty * edgeHalfW, eb0z + tz * edgeHalfW,
                        em0x + tx * edgeHalfW, em0y + ty * edgeHalfW, em0z + tz * edgeHalfW,
                        em0x - tx * edgeHalfW, em0y - ty * edgeHalfW, em0z - tz * edgeHalfW,
                        RGB_ICE_MIST[0], RGB_ICE_MIST[1], RGB_ICE_MIST[2], Math.round(edgeA * 0.78F),
                        RGB_ICE_MIST[0], RGB_ICE_MIST[1], RGB_ICE_MIST[2], edgeA);
                addSolidGradQuad(vc, mat,
                        em0x - tx * edgeHalfW, em0y - ty * edgeHalfW, em0z - tz * edgeHalfW,
                        em0x + tx * edgeHalfW, em0y + ty * edgeHalfW, em0z + tz * edgeHalfW,
                        tipX + tx * wTop,      tipY + ty * wTop,      tipZ + tz * wTop,
                        tipX - tx * wTop,      tipY - ty * wTop,      tipZ - tz * wTop,
                        RGB_ICE_MIST[0], RGB_ICE_MIST[1], RGB_ICE_MIST[2], edgeA,
                        RGB_SNOW_WHITE[0], RGB_SNOW_WHITE[1], RGB_SNOW_WHITE[2], edgeA);
            }
        }
    }
}
