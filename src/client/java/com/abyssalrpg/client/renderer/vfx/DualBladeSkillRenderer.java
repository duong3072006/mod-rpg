package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.client.anim.bluerose.BlueRoseMixinBridge;
import com.abyssalrpg.client.anim.nightsky.NightSkyMixinBridge;
import com.abyssalrpg.combat.KiritoDualBladesHandler;
import com.abyssalrpg.registry.ModItems;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.List;

import static com.abyssalrpg.client.renderer.vfx.KiritoVfxLut.*;

/**
 * Renderer gom batch duy nhất (**Single-Batch, Zero `pushPose/popPose`, Precomputed LUT, Distance LOD > 18b**)
 * cho toàn bộ hệ thống Song Kiếm Kirito chuẩn anime *SAO: Alicization — War of Underworld (Season 4)*:
 * - **Cross Block Shield Sigil:** Vòng ấn Sacred Arts phòng thủ mỏng (`R = 1.1b`, `alpha 0.35`, nửa Vàng-Tím nửa Xanh Băng)
 *   xoay nhẹ trước giao điểm chữ X khi giữ `[RMB]`.
 * - **Perfect Parry Clash Flash:** Tia lóe sáng vàng kim (`#FFD54F`) – xanh băng (`#00E5FF`) tại giao điểm kiếm.
 * - **`[RMB]` Double Circular (`6.0b`):** 2 vòng lốc xoáy chém đồng tâm (ngoài Đen tuyền `#0A0214` viền vàng kim `#FFD54F`,
 *   trong Xanh băng `#00E5FF` viền trắng `#FFFFFF`).
 * - **`[R]` Starburst Stream (`16 Liên Trảm`):** Vòng ấn Sacred Arts nhị nguyên (nửa Đen-Vàng, nửa Xanh Băng) sau lưng,
 *   lồng 16 vết chém 3D (Đen-Vàng & Xanh-Trắng) và sóng kiếm khí chữ X khổng lồ (`4.5b`) vỡ tan thành pha lê.
 * - **`[Shift + R]` The Eclipse (`27 Liên Trảm`):** Vòng hào quang **Nhật Thực** (lõi đen tuyền `#05000B`, vành vàng rực `#FFD54F`
 *   & cung trăng xanh băng `#00E5FF`) bao quanh mục tiêu + 27 vết chém siêu tốc + đòn Bổ Chéo Kép chốt hạ!
 */
final class DualBladeSkillRenderer {
    static final class DualBackSigil {
        final int playerId;
        final double fx, fy, fz;
        final float yawDeg, radius;
        final long startTick;
        final float durationTicks;

        DualBackSigil(int playerId, double fx, double fy, double fz, float yawDeg, float radius,
                      long startTick, float durationTicks) {
            this.playerId = playerId;
            this.fx = fx; this.fy = fy; this.fz = fz;
            this.yawDeg = yawDeg; this.radius = radius;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    static final class BinaryVortex {
        final int playerId;
        final double fx, fy, fz;
        final float yawDeg;
        final boolean outerBlackGold;
        final long startTick;
        final float durationTicks;

        BinaryVortex(int playerId, double fx, double fy, double fz, float yawDeg, boolean outerBlackGold,
                     long startTick, float durationTicks) {
            this.playerId = playerId;
            this.fx = fx; this.fy = fy; this.fz = fz;
            this.yawDeg = yawDeg;
            this.outerBlackGold = outerBlackGold;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    static final class SphericalCageArc {
        final int playerId;
        final double cx, cy, cz;
        final float yawDeg, pitchDeg, rollDeg, radius;
        final boolean nightSky;
        final double startTick;
        double shatterTick = -1.0;
        final float maxLifetimeTicks;

        SphericalCageArc(int playerId, double cx, double cy, double cz,
                         float yawDeg, float pitchDeg, float rollDeg, float radius,
                         boolean nightSky, double startTick, float maxLifetimeTicks) {
            this.playerId = playerId;
            this.cx = cx; this.cy = cy; this.cz = cz;
            this.yawDeg = yawDeg; this.pitchDeg = pitchDeg; this.rollDeg = rollDeg;
            this.radius = radius; this.nightSky = nightSky;
            this.startTick = startTick; this.maxLifetimeTicks = maxLifetimeTicks;
        }
    }

    static final class StarburstXWave {
        final double ox, oy, oz;
        final float yawDeg, pitchDeg, width, travelRange;
        final boolean doubleCross;
        final long startTick;
        final float durationTicks;

        StarburstXWave(double ox, double oy, double oz, float yawDeg, float pitchDeg,
                       float width, float travelRange, boolean doubleCross,
                       long startTick, float durationTicks) {
            this.ox = ox; this.oy = oy; this.oz = oz;
            this.yawDeg = yawDeg; this.pitchDeg = pitchDeg;
            this.width = width; this.travelRange = travelRange;
            this.doubleCross = doubleCross;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    static final class ParryClashFlash {
        final double x, y, z;
        final float yawDeg;
        final long startTick;
        final float durationTicks;

        ParryClashFlash(double x, double y, double z, float yawDeg, long startTick, float durationTicks) {
            this.x = x; this.y = y; this.z = z;
            this.yawDeg = yawDeg; this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    static final class EclipseHalo {
        final int playerId;
        final double cx, cy, cz;
        final float yawDeg, radius;
        final long startTick;
        long shatterTick = -1L;
        final float durationTicks;

        EclipseHalo(int playerId, double cx, double cy, double cz, float yawDeg, float radius,
                    long startTick, float durationTicks) {
            this.playerId = playerId;
            this.cx = cx; this.cy = cy; this.cz = cz;
            this.yawDeg = yawDeg; this.radius = radius;
            this.startTick = startTick; this.durationTicks = durationTicks;
        }
    }

    private DualBladeSkillRenderer() {}

    // ═════════════════════════════════════════════════════════════════════════
    // PASS 1: SINGLE-BATCH SOLID / TRANSLUCENT 3D MESHES (0 pushPose/popPose!)
    // ═════════════════════════════════════════════════════════════════════════

    static void renderSolidBatch(Matrix4f viewMat, VertexConsumer vc, Camera camera, Vec3 camPos,
                                 double now, float partialTick,
                                 List<DualBackSigil> backSigils,
                                 List<BinaryVortex> vortices,
                                 List<SphericalCageArc> cageArcs,
                                 List<StarburstXWave> xWaves,
                                 List<ParryClashFlash> parryFlashes,
                                 List<EclipseHalo> eclipseHalos) {
        renderCrossBlockSigils(viewMat, vc, camera, camPos, now, partialTick, false);
        if (!backSigils.isEmpty())   renderDualBackSigils(viewMat, vc, camera, camPos, now, partialTick, backSigils);
        if (!vortices.isEmpty())     renderBinaryVortices(viewMat, vc, camera, camPos, now, partialTick, vortices, false);
        if (!eclipseHalos.isEmpty()) renderEclipseHalos(viewMat, vc, camera, camPos, now, eclipseHalos, false);
        if (!cageArcs.isEmpty())     renderSphericalCage(viewMat, vc, camera, camPos, now, cageArcs, false);
        if (!xWaves.isEmpty())       renderStarburstXWaves(viewMat, vc, camera, camPos, now, xWaves, false);
        if (!parryFlashes.isEmpty()) renderParryFlashes(viewMat, vc, camera, camPos, now, parryFlashes, false);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // PASS 2: SINGLE-BATCH ADDITIVE ANIME GLOW (0 pushPose/popPose!)
    // ═════════════════════════════════════════════════════════════════════════

    static void renderGlowBatch(Matrix4f viewMat, VertexConsumer vc, Camera camera, Vec3 camPos,
                                double now, float partialTick,
                                List<BinaryVortex> vortices,
                                List<SphericalCageArc> cageArcs,
                                List<StarburstXWave> xWaves,
                                List<ParryClashFlash> parryFlashes,
                                List<EclipseHalo> eclipseHalos) {
        renderCrossBlockSigils(viewMat, vc, camera, camPos, now, partialTick, true);
        if (!vortices.isEmpty())     renderBinaryVortices(viewMat, vc, camera, camPos, now, partialTick, vortices, true);
        if (!eclipseHalos.isEmpty()) renderEclipseHalos(viewMat, vc, camera, camPos, now, eclipseHalos, true);
        if (!cageArcs.isEmpty())     renderSphericalCage(viewMat, vc, camera, camPos, now, cageArcs, true);
        if (!xWaves.isEmpty())       renderStarburstXWaves(viewMat, vc, camera, camPos, now, xWaves, true);
        if (!parryFlashes.isEmpty()) renderParryFlashes(viewMat, vc, camera, camPos, now, parryFlashes, true);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 0. CROSS BLOCK DEFENSIVE SACRED ARTS SIGIL (R = 1.1b, alpha 0.35, nửa Vàng-Tím / Xanh Băng)
    // ─────────────────────────────────────────────────────────────────────────

    static boolean anyPlayerCrossBlocking(float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return false;
        List<? extends Player> players = mc.level.players();
        for (int i = 0; i < players.size(); i++) {
            Player p = players.get(i);
            if (!p.isAlive() || p.isSpectator() || !KiritoDualBladesHandler.isKiritoTwinBlades(p)) continue;
            float g = getDualGuardBlend(p, partialTick);
            if (g > 0.04F) return true;
        }
        return false;
    }

    private static float getDualGuardBlend(Player p, float pt) {
        if (p.getMainHandItem().is(ModItems.NIGHT_SKY_BLADE)) {
            return NightSkyMixinBridge.getGuardBlend(p.getId(), pt);
        }
        if (p.getMainHandItem().is(ModItems.BLUE_ROSE_SWORD)) {
            return BlueRoseMixinBridge.getGuardBlend(p.getId(), pt);
        }
        return 0.0F;
    }

    private static void renderCrossBlockSigils(Matrix4f mat, VertexConsumer vc, Camera camera, Vec3 camPos,
                                               double now, float partialTick, boolean glowPass) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        List<? extends Player> players = mc.level.players();
        // Slight forward tilt (+14 deg) matching the forward-projected crossed blade plane!
        final float tiltSin = Mth.sin(14.0F * Mth.DEG_TO_RAD);
        final float tiltCos = Mth.cos(14.0F * Mth.DEG_TO_RAD);
        for (int i = 0; i < players.size(); i++) {
            Player p = players.get(i);
            if (!p.isAlive() || p.isSpectator() || !KiritoDualBladesHandler.isKiritoTwinBlades(p)) continue;
            float guard = getDualGuardBlend(p, partialTick);
            float parryFlash = KiritoVfxRenderer.getParrySigilFlashIntensity(p.getId(), now);
            float effectivePresence = Math.max(guard, parryFlash);
            if (effectivePresence <= 0.04F) continue;
            if (glowPass && parryFlash <= 0.02F) continue;

            boolean isLocalFpp = (p == mc.player && mc.options.getCameraType().isFirstPerson());

            float yawDeg = Mth.rotLerp(partialTick, p.yRotO, p.getYRot());
            float yr = yawDeg * Mth.DEG_TO_RAD;
            float fx = -Mth.sin(yr), fz = Mth.cos(yr);
            float lx =  Mth.cos(yr), lz = Mth.sin(yr);
            // Tilted up-vector leaning +14 deg forward so the magic ring sits flush with the crossed X-guard blades
            float ux = fx * tiltSin;
            float uy = tiltCos;
            float uz = fz * tiltSin;

            // Anchored directly to the crossed blade intersection (z - 0.45 blocks ahead of chest in 3PP!)
            float fwdDist = isLocalFpp ? 0.72F : 0.45F;
            double cx = Mth.lerp(partialTick, p.xo, p.getX()) + fx * fwdDist;
            double cy = Mth.lerp(partialTick, p.yo, p.getY()) + p.getBbHeight() * (isLocalFpp ? 0.72 : 0.72);
            double cz = Mth.lerp(partialTick, p.zo, p.getZ()) + fz * fwdDist;
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, cx, cy, cz, 1.6, MAX_VFX_DIST)) continue;

            boolean lowLod = isFarLod(camPos, cx, cy, cz);
            float scale = SmoothAnimMath.easeOutBack(Mth.clamp(effectivePresence, 0.0F, 1.0F));
            float rad = (1.06F + parryFlash * 0.24F) * Mth.clamp(scale, 0.15F, 1.04F);
            float spinRad = (float) (now * (0.048 + parryFlash * 0.14));

            boolean flashing = (parryFlash > 0.08F);
            int mode = flashing ? SIGIL_MODE_PARRY_FLASH : SIGIL_MODE_DUAL_GOLD_VIOLET;
            int alpha;
            if (glowPass) {
                alpha = Mth.clamp(Math.round((isLocalFpp ? 150.0F : 205.0F) * parryFlash), 0, 215);
            } else {
                float baseA = isLocalFpp ? 72.0F : 96.0F;
                alpha = Mth.clamp(Math.round(Mth.lerp(parryFlash, baseA * guard, isLocalFpp ? 185.0F : 238.0F)), 0, 240);
            }

            emitSacredArtsSigil(vc, mat,
                    (float) (cx - camPos.x), (float) (cy - camPos.y), (float) (cz - camPos.z),
                    lx, 0.0F, lz, ux, uy, uz,
                    rad, spinRad, alpha,
                    flashing ? RGB_FLASH_GOLD : RGB_SIGIL_BRIGHT,
                    flashing ? RGB_ICE_CYAN : RGB_BLUE_ROSE,
                    mode, lowLod);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 1. DUAL-COLOR SPLIT SAO SACRED ARTS SIGIL BEHIND BACK (STARBURST STREAM)
    //    Nửa Đen-Vàng (#0A0214 / #FFD54F), nửa Xanh Băng (#00E5FF / #FFFFFF)!
    // ─────────────────────────────────────────────────────────────────────────

    private static void renderDualBackSigils(Matrix4f mat, VertexConsumer vc, Camera camera, Vec3 camPos,
                                             double now, float partialTick, List<DualBackSigil> sigils) {
        Minecraft mc = Minecraft.getInstance();
        for (int idx = 0; idx < sigils.size(); idx++) {
            DualBackSigil s = sigils.get(idx);
            if (now < s.startTick) continue;
            float age = Mth.clamp((float) ((now - s.startTick) / s.durationTicks), 0.0F, 1.0F);
            float fade = SmoothAnimMath.envelope(age, 0.10F, 0.76F);
            if (fade <= 0.01F) continue;

            double cx = s.fx, cy = s.fy, cz = s.fz;
            float yawDeg = s.yawDeg;
            if (mc.level != null) {
                Entity e = mc.level.getEntity(s.playerId);
                if (e != null) {
                    yawDeg = Mth.rotLerp(partialTick, e.yRotO, e.getYRot());
                    float yr = yawDeg * Mth.DEG_TO_RAD;
                    cx = Mth.lerp(partialTick, e.xo, e.getX()) + Mth.sin(yr) * 0.85;
                    cy = Mth.lerp(partialTick, e.yo, e.getY()) + e.getBbHeight() * 0.68;
                    cz = Mth.lerp(partialTick, e.zo, e.getZ()) - Mth.cos(yr) * 0.85;
                }
            }
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, cx, cy, cz, s.radius + 1.0, MAX_VFX_DIST)) continue;

            boolean lowLod = isFarLod(camPos, cx, cy, cz);
            float expand = SmoothAnimMath.easeOutBack(Mth.clamp(age / 0.16F, 0.0F, 1.0F));
            float rad = s.radius * Mth.clamp(expand, 0.08F, 1.04F);
            float spinRad = (float) ((now - s.startTick) * 0.065);
            int alpha = Mth.clamp(Math.round(132.0F * fade), 0, 140); // Mỏng thanh thoát ~0.52!

            float yr = yawDeg * Mth.DEG_TO_RAD;
            float lx = Mth.cos(yr), lz = Mth.sin(yr);

            emitSacredArtsSigil(vc, mat,
                    (float) (cx - camPos.x), (float) (cy - camPos.y), (float) (cz - camPos.z),
                    lx, 0.0F, lz, 0.0F, 1.0F, 0.0F,
                    rad, spinRad, alpha, RGB_OBSIDIAN_JET, RGB_ICE_CYAN, SIGIL_MODE_DUAL_BLACK_GOLD, lowLod);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 2. DOUBLE CIRCULAR — SINGLE-BATCH RAZOR-THIN CONCENTRIC BLADE ARCS
    //    (Bề rộng tâm 0.22b vuốt nhọn 0.0 hai đầu, alpha 0.65 -> 0 trong 4.5t, 0 pushPose!)
    // ─────────────────────────────────────────────────────────────────────────

    private static void renderBinaryVortices(Matrix4f mat, VertexConsumer vc, Camera camera, Vec3 camPos,
                                             double now, float partialTick,
                                             List<BinaryVortex> vortices, boolean glowPass) {
        Minecraft mc = Minecraft.getInstance();
        for (int idx = 0; idx < vortices.size(); idx++) {
            BinaryVortex v = vortices.get(idx);
            if (now < v.startTick) continue;
            float age = Mth.clamp((float) ((now - v.startTick) / v.durationTicks), 0.0F, 1.0F);
            float fade = 1.0F - SmoothAnimMath.easeInOutCubic(age);
            if (fade <= 0.01F) continue;

            double cx = v.fx, cy = v.fy, cz = v.fz;
            if (mc.level != null) {
                Entity e = mc.level.getEntity(v.playerId);
                if (e != null) {
                    cx = Mth.lerp(partialTick, e.xo, e.getX());
                    cy = Mth.lerp(partialTick, e.yo, e.getY()) + (v.outerBlackGold ? 1.05 : 0.88);
                    cz = Mth.lerp(partialTick, e.zo, e.getZ());
                }
            }
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, cx, cy, cz, 4.8, MAX_VFX_DIST)) continue;

            boolean lowLod = isFarLod(camPos, cx, cy, cz);
            float bx = (float) (cx - camPos.x);
            float by = (float) (cy - camPos.y);
            float bz = (float) (cz - camPos.z);

            // Xoay CÙNG chiều xoay thân của nhân vật (từ Phải -> Trước -> Trái) với 2 lưỡi kiếm đối xứng 180° theo yawDeg!
            float baseAngDeg = v.yawDeg + (v.outerBlackGold ? -90.0F : +90.0F);
            float headSweep = SmoothAnimMath.easeOutExpo(Mth.clamp(age / 0.52F, 0.0F, 1.0F));
            float tailSweep = SmoothAnimMath.easeInOutCubic(Mth.clamp((age - 0.16F) / 0.84F, 0.0F, 1.0F));
            float startAng = (baseAngDeg + tailSweep * 240.0F) * Mth.DEG_TO_RAD;
            float endAng   = (baseAngDeg + headSweep * 390.0F) * Mth.DEG_TO_RAD;
            float tiltY    = v.outerBlackGold ? +0.26F : -0.22F;
            float rOuter   = v.outerBlackGold ? 3.85F : 2.65F;
            // Bề rộng tâm chuẩn 0.22 block vuốt nhọn 0.0 hai đầu mũi (lõi Translucent 0.22b, viền sáng Additive 0.09b!)
            float maxWidth = glowPass ? 0.095F : 0.22F;

            int[] coreCol = v.outerBlackGold ? RGB_RAZOR_NIGHT_CORE : RGB_ICE_CYAN;
            int[] rimCol  = v.outerBlackGold ? RGB_GOLD             : RGB_SNOW_WHITE;
            // Alpha chuẩn 0.65 (166/255) giảm nhanh về 0
            float baseA = (glowPass ? 128.0F : 166.0F) * fade;

            int segs = lowLod ? ARC_LO : ARC_HI;
            float[] uLut = lowLod ? ARC6_U : ARC10_U;
            float[] envLut = lowLod ? ARC6_SIN : ARC10_SIN;

            for (int i = 0; i < segs; i++) {
                float u0 = uLut[i], u1 = uLut[i + 1];
                float env0 = envLut[i], env1 = envLut[i + 1];
                float a0 = Mth.lerp(u0, startAng, endAng);
                float a1 = Mth.lerp(u1, startAng, endAng);
                float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
                float c1 = Mth.cos(a1), s1 = Mth.sin(a1);

                float ri0 = rOuter - maxWidth * env0;
                float ri1 = rOuter - maxWidth * env1;
                float y0 = by + (u0 - 0.5F) * tiltY;
                float y1 = by + (u1 - 0.5F) * tiltY;

                int aSeg0 = Mth.clamp(Math.round(baseA * env0), 0, 172);
                int aSeg1 = Mth.clamp(Math.round(baseA * env1), 0, 172);
                if (aSeg0 == 0 && aSeg1 == 0) continue;

                float ix0 = bx + c0 * ri0, iz0 = bz + s0 * ri0;
                float ox0 = bx + c0 * rOuter, oz0 = bz + s0 * rOuter;
                float ox1 = bx + c1 * rOuter, oz1 = bz + s1 * rOuter;
                float ix1 = bx + c1 * ri1, iz1 = bz + s1 * ri1;

                if (glowPass) {
                    addBeamGradQuad(vc, mat, ix0, y0, iz0, ox0, y0, oz0, ox1, y1, oz1, ix1, y1, iz1,
                            u0, u1, rimCol[0], rimCol[1], rimCol[2], aSeg0, rimCol[0], rimCol[1], rimCol[2], aSeg1);
                } else {
                    int aIn = Math.round(Math.max(aSeg0, aSeg1) * 0.72F);
                    int aOut = Math.max(aSeg0, aSeg1);
                    addSolidGradQuad(vc, mat, ix0, y0, iz0, ix1, y1, iz1, ox1, y1, oz1, ox0, y0, oz0,
                            coreCol[0], coreCol[1], coreCol[2], aIn, rimCol[0], rimCol[1], rimCol[2], aOut);
                }
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 3. STARBURST STREAM & THE ECLIPSE — SINGLE-BATCH RAZOR-THIN SLASH ARCS
    //    - Bề rộng tâm 0.22 block vuốt nhọn về 0.0 ở 2 đầu mũi (Precomputed LUT, 0 pushPose!)
    //    - Alpha 0.65 giảm nhanh về 0 trong 4 ticks sau mỗi hit (lệch pha sub-tick cho 1-2 hit/t!)
    //    - Night Sky: Lõi #080112 viền #FFD54F | Blue Rose: Lõi #00E5FF viền #FFFFFF
    //    - Hit cuối: Lóe sáng lồng vết chém đúng 2 ticks rồi tan biến sạch!
    // ─────────────────────────────────────────────────────────────────────────

    private static void renderSphericalCage(Matrix4f mat, VertexConsumer vc, Camera camera, Vec3 camPos,
                                            double now, List<SphericalCageArc> arcs, boolean glowPass) {
        for (int idx = 0; idx < arcs.size(); idx++) {
            SphericalCageArc s = arcs.get(idx);
            if (now < s.startTick) continue;
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, s.cx, s.cy, s.cz, 6.0, MAX_VFX_DIST)) continue;

            boolean flashing = (s.shatterTick >= 0.0);
            float age = Mth.clamp((float) ((now - s.startTick) / s.maxLifetimeTicks), 0.0F, 1.0F);
            float flashAge = flashing ? Mth.clamp((float) ((now - s.shatterTick) / 2.0), 0.0F, 1.0F) : 0.0F;
            float lifeFade = flashing
                    ? (1.0F - SmoothAnimMath.smoothstep(flashAge))
                    : (1.0F - SmoothAnimMath.easeInOutCubic(age));
            if (lifeFade <= 0.01F) continue;

            boolean lowLod = isFarLod(camPos, s.cx, s.cy, s.cz);
            float appear = SmoothAnimMath.easeOutExpo(Mth.clamp((float) ((now - s.startTick) / 1.15), 0.0F, 1.0F));
            float flashBoost = flashing ? (1.0F - flashAge) : 0.0F;
            float rad = s.radius + (flashing ? SmoothAnimMath.easeOutQuart(flashAge) * 0.45F : 0.0F);
            // Bề rộng tâm đúng 0.22 block vuốt nhọn 0.0 hai đầu mũi (viền sáng Additive 0.085b gọn nhẹ fill-rate!)
            float thickness = (glowPass ? 0.085F : 0.22F) * (1.0F + flashBoost * 0.22F);

            int[] coreBase = s.nightSky ? RGB_RAZOR_NIGHT_CORE : RGB_ICE_CYAN;
            int[] rimBase  = s.nightSky ? RGB_GOLD             : RGB_SNOW_WHITE;

            int br = flashing ? Math.round(Mth.lerp(flashBoost * 0.55F, coreBase[0], rimBase[0])) : coreBase[0];
            int bg = flashing ? Math.round(Mth.lerp(flashBoost * 0.55F, coreBase[1], rimBase[1])) : coreBase[1];
            int bb = flashing ? Math.round(Mth.lerp(flashBoost * 0.55F, coreBase[2], rimBase[2])) : coreBase[2];
            int er = flashing ? Math.round(Mth.lerp(flashBoost * 0.60F, rimBase[0], RGB_SNOW_WHITE[0])) : rimBase[0];
            int eg = flashing ? Math.round(Mth.lerp(flashBoost * 0.60F, rimBase[1], RGB_SNOW_WHITE[1])) : rimBase[1];
            int eb = flashing ? Math.round(Mth.lerp(flashBoost * 0.60F, rimBase[2], RGB_SNOW_WHITE[2])) : rimBase[2];

            // Alpha chuẩn 0.65 (166/255) cho thân kiếm khí, lóe nhẹ khi hit cuối trong 2 ticks
            float maxA = ((glowPass ? 124.0F : 166.0F) + 48.0F * flashBoost) * lifeFade;

            float yr = -s.yawDeg * Mth.DEG_TO_RAD;
            float pr = s.pitchDeg * Mth.DEG_TO_RAD;
            float rr = s.rollDeg * Mth.DEG_TO_RAD;

            float cy = Mth.cos(yr), sy = Mth.sin(yr);
            float cp = Mth.cos(pr), sp = Mth.sin(pr);
            float cr = Mth.cos(rr), sr = Mth.sin(rr);

            float ax = cy * cr + sy * sp * sr;
            float ay = cp * sr;
            float az = -sy * cr + cy * sp * sr;

            float fx = sy * cp;
            float fy = -sp;
            float fz = cy * cp;

            float bx = (float) (s.cx - camPos.x);
            float by = (float) (s.cy - camPos.y);
            float bz = (float) (s.cz - camPos.z);

            int segs = lowLod ? ARC_LO : ARC_HI;
            float[] uLut = lowLod ? ARC6_U : ARC10_U;
            float[] envLut = lowLod ? ARC6_SIN : ARC10_SIN;
            float halfSweep = 78.0F * appear;

            for (int i = 0; i < segs; i++) {
                float u0 = uLut[i], u1 = uLut[i + 1];
                float env0 = envLut[i], env1 = envLut[i + 1];
                float a0 = Mth.lerp(u0, -halfSweep, +halfSweep) * Mth.DEG_TO_RAD;
                float a1 = Mth.lerp(u1, -halfSweep, +halfSweep) * Mth.DEG_TO_RAD;
                float ri0 = rad - thickness * env0;
                float ri1 = rad - thickness * env1;
                float s0 = Mth.sin(a0), c0 = Mth.cos(a0);
                float s1 = Mth.sin(a1), c1 = Mth.cos(a1);

                float ix0 = bx + ax * (s0 * ri0) + fx * (c0 * ri0);
                float iy0 = by + ay * (s0 * ri0) + fy * (c0 * ri0);
                float iz0 = bz + az * (s0 * ri0) + fz * (c0 * ri0);

                float ox0 = bx + ax * (s0 * rad) + fx * (c0 * rad);
                float oy0 = by + ay * (s0 * rad) + fy * (c0 * rad);
                float oz0 = bz + az * (s0 * rad) + fz * (c0 * rad);

                float ox1 = bx + ax * (s1 * rad) + fx * (c1 * rad);
                float oy1 = by + ay * (s1 * rad) + fy * (c1 * rad);
                float oz1 = bz + az * (s1 * rad) + fz * (c1 * rad);

                float ix1 = bx + ax * (s1 * ri1) + fx * (c1 * ri1);
                float iy1 = by + ay * (s1 * ri1) + fy * (c1 * ri1);
                float iz1 = bz + az * (s1 * ri1) + fz * (c1 * ri1);

                int aSeg0 = Mth.clamp(Math.round(maxA * env0), 0, 215);
                int aSeg1 = Mth.clamp(Math.round(maxA * env1), 0, 215);
                if (aSeg0 == 0 && aSeg1 == 0) continue;

                if (glowPass) {
                    addBeamGradQuad(vc, mat, ix0, iy0, iz0, ox0, oy0, oz0, ox1, oy1, oz1, ix1, iy1, iz1,
                            u0, u1, er, eg, eb, aSeg0, er, eg, eb, aSeg1);
                } else {
                    int aIn = Math.round(Math.max(aSeg0, aSeg1) * 0.72F);
                    int aOut = Math.max(aSeg0, aSeg1);
                    addSolidGradQuad(vc, mat, ix0, iy0, iz0, ix1, iy1, iz1, ox1, oy1, oz1, ox0, oy0, oz0,
                            br, bg, bb, aIn, er, eg, eb, aOut);
                }
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 4. STARBURST HIT 16 & ECLIPSE HIT 27 — RAZOR-THIN X-CROSS FINISHER + 2-TICK GLINT
    //    (Đã loại bỏ hoàn toàn 36 mảnh vỡ 3D nặng GPU -> giữ 60–144 FPS ổn định!)
    // ─────────────────────────────────────────────────────────────────────────

    private static void renderStarburstXWaves(Matrix4f mat, VertexConsumer vc, Camera camera, Vec3 camPos,
                                              double now, List<StarburstXWave> xWaves, boolean glowPass) {
        for (int idx = 0; idx < xWaves.size(); idx++) {
            StarburstXWave xw = xWaves.get(idx);
            if (now < xw.startTick) continue;
            float age = Mth.clamp((float) ((now - xw.startTick) / xw.durationTicks), 0.0F, 1.0F);
            float fade = 1.0F - SmoothAnimMath.easeInOutCubic(age);
            if (fade <= 0.01F) continue;
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, xw.ox, xw.oy, xw.oz, xw.travelRange + 4.0, MAX_VFX_DIST)) continue;

            boolean lowLod = isFarLod(camPos, xw.ox, xw.oy, xw.oz);
            float travel = SmoothAnimMath.easeOutExpo(age) * xw.travelRange;
            float yr = xw.yawDeg * Mth.DEG_TO_RAD;
            float prEff = xw.pitchDeg * Mth.DEG_TO_RAD * 0.45F;

            float fx = -Mth.sin(yr) * Mth.cos(prEff);
            float fy = -Mth.sin(prEff);
            float fz =  Mth.cos(yr) * Mth.cos(prEff);

            float lx = Mth.cos(yr);
            float ly = 0.0F;
            float lz = Mth.sin(yr);

            float ux = -Mth.sin(yr) * Mth.sin(prEff);
            float uy =  Mth.cos(prEff);
            float uz =  Mth.cos(yr) * Mth.sin(prEff);

            float halfSpan = xw.width * 0.50F * Mth.lerp(SmoothAnimMath.easeOutBack(Mth.clamp(age / 0.25F, 0.0F, 1.0F), 1.06F), 0.50F, 1.06F);
            // Bề rộng lưỡi cung chữ X sắc mảnh thuôn nhọn 2 đầu (0.28b thân / 0.11b lõi sáng Additive)
            float bladeDepth = glowPass ? 0.14F : 0.30F;
            int alpha = Mth.clamp(Math.round((glowPass ? 148.0F : 178.0F) * fade), 0, 195);
            int segs = lowLod ? ARC_LO : ARC_HI;
            float[] uLut = lowLod ? ARC6_U : ARC10_U;
            float[] envLut = lowLod ? ARC6_SIN : ARC10_SIN;
            int layers = xw.doubleCross ? 2 : 1;

            for (int layer = 0; layer < layers; layer++) {
                float zOff = (layer == 0) ? (travel - 0.85F) : (travel - 1.55F);
                float wx = (float) (xw.ox - camPos.x) + fx * zOff;
                float wy = (float) (xw.oy - camPos.y) + fy * zOff;
                float wz = (float) (xw.oz - camPos.z) + fz * zOff;
                float layerSpan = (layer == 0) ? halfSpan : (halfSpan * 0.86F);
                float angleDelta = (layer == 0) ? 0.0F : 12.0F;

                for (int arm = 0; arm < 2; arm++) {
                    boolean isNightArm = (arm == 0);
                    float rollRad = ((isNightArm ? +42.0F : -42.0F) + (isNightArm ? angleDelta : -angleDelta)) * Mth.DEG_TO_RAD;
                    float cr = Mth.cos(rollRad), sr = Mth.sin(rollRad);

                    float ax = lx * cr + ux * sr,  ay = ly * cr + uy * sr,  az = lz * cr + uz * sr;
                    float bx = -lx * sr + ux * cr, by = -ly * sr + uy * cr, bz = -lz * sr + uz * cr;

                    int[] innerC = isNightArm ? RGB_RAZOR_NIGHT_CORE : RGB_ICE_CYAN;
                    int[] edgeC  = isNightArm ? RGB_GOLD             : RGB_SNOW_WHITE;

                    for (int i = 0; i < segs; i++) {
                        float u0 = uLut[i], u1 = uLut[i + 1];
                        float env0 = envLut[i], env1 = envLut[i + 1];
                        float s0 = Mth.lerp(u0, -1.0F, +1.0F) * layerSpan;
                        float s1 = Mth.lerp(u1, -1.0F, +1.0F) * layerSpan;

                        float zF0 = env0 * 0.85F, zF1 = env1 * 0.85F;
                        float zB0 = zF0 - bladeDepth * env0, zB1 = zF1 - bladeDepth * env1;
                        float th0 = (glowPass ? 0.055F : 0.075F) * env0;
                        float th1 = (glowPass ? 0.055F : 0.075F) * env1;

                        float f0x = wx + ax * s0 + fx * zF0, f0y = wy + ay * s0 + fy * zF0, f0z = wz + az * s0 + fz * zF0;
                        float f1x = wx + ax * s1 + fx * zF1, f1y = wy + ay * s1 + fy * zF1, f1z = wz + az * s1 + fz * zF1;
                        float b0x = wx + ax * s0 + fx * zB0, b0y = wy + ay * s0 + fy * zB0, b0z = wz + az * s0 + fz * zB0;
                        float b1x = wx + ax * s1 + fx * zB1, b1y = wy + ay * s1 + fy * zB1, b1z = wz + az * s1 + fz * zB1;

                        int aSeg0 = Math.round(alpha * env0);
                        int aSeg1 = Math.round(alpha * env1);
                        if (aSeg0 == 0 && aSeg1 == 0) continue;
                        if (glowPass) {
                            addBeamGradQuad(vc, mat, b0x, b0y, b0z, f0x, f0y, f0z, f1x, f1y, f1z, b1x, b1y, b1z,
                                    u0, u1, edgeC[0], edgeC[1], edgeC[2], aSeg0, edgeC[0], edgeC[1], edgeC[2], aSeg1);
                        } else {
                            int aIn = Math.round(Math.max(aSeg0, aSeg1) * 0.68F);
                            int aOut = Math.max(aSeg0, aSeg1);
                            addSolidGradQuad(vc, mat,
                                    b0x + bx * th0, b0y + by * th0, b0z + bz * th0,
                                    b1x + bx * th1, b1y + by * th1, b1z + bz * th1,
                                    f1x, f1y, f1z, f0x, f0y, f0z,
                                    innerC[0], innerC[1], innerC[2], aIn, edgeC[0], edgeC[1], edgeC[2], aOut);
                        }
                    }
                }
            }

            // Lóe sáng lồng vết chém sắc gọn đúng 2 ticks tại tâm chữ X rồi tan biến (chỉ 2 quad, 0 mảnh vỡ 3D!)
            if (glowPass && (now - xw.startTick) < 2.0) {
                float flashFade = 1.0F - SmoothAnimMath.smoothstep((float) ((now - xw.startTick) / 2.0));
                int glintA = Mth.clamp(Math.round(195.0F * flashFade), 0, 205);
                if (glintA > 2) {
                    float gx = (float) (xw.ox - camPos.x);
                    float gy = (float) (xw.oy - camPos.y);
                    float gz = (float) (xw.oz - camPos.z);
                    float len = xw.width * 0.42F * (0.75F + 0.35F * (1.0F - flashFade));
                    float hw = 0.08F * flashFade;
                    addBeamQuad(vc, mat,
                            gx - lx * len - ux * hw, gy - uy * hw, gz - lz * len - uz * hw,
                            gx - lx * len + ux * hw, gy + uy * hw, gz - lz * len + uz * hw,
                            gx + lx * len + ux * hw, gy + uy * hw, gz + lz * len + uz * hw,
                            gx + lx * len - ux * hw, gy - uy * hw, gz + lz * len - uz * hw,
                            0.0F, 1.0F, RGB_GOLD[0], RGB_GOLD[1], RGB_GOLD[2], glintA);
                    addBeamQuad(vc, mat,
                            gx - lx * hw - ux * len, gy - uy * len, gz - lz * hw - uz * len,
                            gx + lx * hw - ux * len, gy - uy * len, gz + lz * hw - uz * len,
                            gx + lx * hw + ux * len, gy + uy * len, gz + lz * hw + uz * len,
                            gx - lx * hw + ux * len, gy + uy * len, gz - lz * hw + uz * len,
                            0.0F, 1.0F, RGB_SNOW_WHITE[0], RGB_SNOW_WHITE[1], RGB_SNOW_WHITE[2], glintA);
                }
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 5. PERFECT PARRY CLASH FLASH (TIA LÓE SÁNG VÀNG KIM – XANH BĂNG TẠI GIAO ĐIỂM X)
    // ─────────────────────────────────────────────────────────────────────────

    private static void renderParryFlashes(Matrix4f mat, VertexConsumer vc, Camera camera, Vec3 camPos,
                                           double now, List<ParryClashFlash> flashes, boolean glowPass) {
        for (int idx = 0; idx < flashes.size(); idx++) {
            ParryClashFlash pf = flashes.get(idx);
            float age = Mth.clamp((float) ((now - pf.startTick) / pf.durationTicks), 0.0F, 1.0F);
            float fade = 1.0F - SmoothAnimMath.easeInOutCubic(age);
            if (fade <= 0.01F) continue;
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, pf.x, pf.y, pf.z, 2.2, MAX_VFX_DIST)) continue;

            float cx = (float) (pf.x - camPos.x);
            float cy = (float) (pf.y - camPos.y);
            float cz = (float) (pf.z - camPos.z);
            float yr = pf.yawDeg * Mth.DEG_TO_RAD;
            float lx = Mth.cos(yr), lz = Mth.sin(yr);

            float expand = SmoothAnimMath.easeOutExpo(age);
            // 1. Vòng xung kích va chạm thanh mảnh chia 2 sắc Vàng kim (#FFD54F) – Xanh băng (#00E5FF)
            if (!glowPass) {
                float rOut = Mth.lerp(expand, 0.16F, 1.42F);
                float rIn  = Math.max(0.05F, rOut - Mth.lerp(age, 0.12F, 0.03F));
                int ringA  = Mth.clamp(Math.round(215.0F * fade), 0, 225);
                for (int i = 0; i < 18; i++) {
                    float c0 = RING18_COS[i], s0 = RING18_SIN[i];
                    float c1 = RING18_COS[i + 1], s1 = RING18_SIN[i + 1];
                    int[] col = ((c0 + c1) >= 0.0F) ? RGB_ICE_CYAN : RGB_GOLD;
                    addSolidQuad(vc, mat,
                            cx + lx * (c0 * rIn),  cy + s0 * rIn,  cz + lz * (c0 * rIn),
                            cx + lx * (c0 * rOut), cy + s0 * rOut, cz + lz * (c0 * rOut),
                            cx + lx * (c1 * rOut), cy + s1 * rOut, cz + lz * (c1 * rOut),
                            cx + lx * (c1 * rIn),  cy + s1 * rIn,  cz + lz * (c1 * rIn),
                            col[0], col[1], col[2], ringA);
                }
            }

            // 2. Tia lóe sáng chéo 8 hướng vàng kim & xanh băng rực sắc tại giao điểm 2 kiếm!
            float rayLen = Mth.lerp(expand, 0.25F, 1.65F);
            float rayW   = Mth.lerp(age, glowPass ? 0.11F : 0.065F, 0.012F);
            int rayA     = Mth.clamp(Math.round((glowPass ? 185.0F : 235.0F) * fade), 0, 245);
            for (int r = 0; r < 8; r++) {
                float ang = (Mth.TWO_PI * r) / 8.0F + 0.39F;
                float ca = Mth.cos(ang), sa = Mth.sin(ang);
                float len = rayLen * ((r % 2 == 0) ? 1.0F : 0.62F);
                float dx = lx * ca, dy = sa, dz = lz * ca;
                float px = -lx * sa * rayW, py = ca * rayW, pz = -lz * sa * rayW;
                int[] col = (r % 2 == 0) ? RGB_GOLD : RGB_ICE_CYAN;
                float tx = cx + dx * len, ty = cy + dy * len, tz = cz + dz * len;
                if (glowPass) {
                    addBeamGradQuad(vc, mat,
                            cx - px, cy - py, cz - pz, cx + px, cy + py, cz + pz,
                            tx, ty, tz, tx, ty, tz,
                            0.0F, 1.0F, RGB_SNOW_WHITE[0], RGB_SNOW_WHITE[1], RGB_SNOW_WHITE[2], rayA,
                            col[0], col[1], col[2], 0);
                } else {
                    addSolidGradQuad(vc, mat,
                            cx - px, cy - py, cz - pz, cx + px, cy + py, cz + pz,
                            tx, ty, tz, tx, ty, tz,
                            RGB_SNOW_WHITE[0], RGB_SNOW_WHITE[1], RGB_SNOW_WHITE[2], rayA,
                            col[0], col[1], col[2], 0);
                }
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 6. THE ECLIPSE HALO (VÒNG HÀO QUANG NHẬT THỰC: LÕI ĐEN TUYỀN VIỀN VÀNG RỰC & XANH BĂNG)
    // ─────────────────────────────────────────────────────────────────────────

    private static void renderEclipseHalos(Matrix4f mat, VertexConsumer vc, Camera camera, Vec3 camPos,
                                           double now, List<EclipseHalo> halos, boolean glowPass) {
        for (int idx = 0; idx < halos.size(); idx++) {
            EclipseHalo h = halos.get(idx);
            if (now < h.startTick) continue;
            if (!VfxRenderHelper.isSphereInRange(camera, camPos, h.cx, h.cy, h.cz, h.radius + 3.0, MAX_VFX_DIST)) continue;

            boolean lowLod = isFarLod(camPos, h.cx, h.cy, h.cz);
            boolean shattering = (h.shatterTick >= 0L);
            float shatterAge = shattering ? Mth.clamp((float) ((now - h.shatterTick) / 2.0), 0.0F, 1.0F) : 0.0F;
            float age = Mth.clamp((float) ((now - h.startTick) / h.durationTicks), 0.0F, 1.0F);
            float fade = shattering
                    ? (1.0F - SmoothAnimMath.smoothstep(shatterAge))
                    : SmoothAnimMath.envelope(age, 0.08F, 0.84F);
            if (fade <= 0.01F) continue;

            float expand = SmoothAnimMath.easeOutBack(Mth.clamp(age / 0.16F, 0.0F, 1.0F));
            float baseR = h.radius * Mth.clamp(expand, 0.12F, 1.03F)
                    + (shattering ? SmoothAnimMath.easeOutQuart(shatterAge) * 0.65F : 0.0F);
            float spin = (float) ((now - h.startTick) * 0.12);

            float cx = (float) (h.cx - camPos.x);
            float cy = (float) (h.cy - camPos.y);
            float cz = (float) (h.cz - camPos.z);

            // Mặt phẳng hào quang nghiêng 16° bao quanh mục tiêu đầy kịch tính!
            float yr = h.yawDeg * Mth.DEG_TO_RAD;
            float tilt = 16.0F * Mth.DEG_TO_RAD;
            float cyaw = Mth.cos(yr), syaw = Mth.sin(yr);
            float ct = Mth.cos(tilt), st = Mth.sin(tilt);
            float axX = cyaw,      axY = 0.0F, axZ = syaw;
            float ayX = -syaw * ct, ayY = st,  ayZ = cyaw * ct;

            int segs = lowLod ? 18 : 36;
            float[] rCos = lowLod ? RING18_COS : RING36_COS;
            float[] rSin = lowLod ? RING18_SIN : RING36_SIN;
            float cs = Mth.cos(spin), sn = Mth.sin(spin);

            if (!glowPass) {
                // 1. Vành lõi Nhật Thực đen tuyền (#05000B, alpha 0.88)
                int coreA = Mth.clamp(Math.round(224.0F * fade), 0, 232);
                float cIn = baseR * 0.78F, cOut = baseR * 0.96F;
                // 2. Viền nhật hoa vàng rực (#FFD54F -> #FFF8E1) ngoài cùng + cung trăng xanh băng (#00E5FF) bên trong!
                int goldA = Mth.clamp(Math.round(225.0F * fade), 0, 236);
                int iceA  = Mth.clamp(Math.round(215.0F * fade), 0, 228);
                float gOut = baseR * 1.16F;
                float iIn  = baseR * 0.65F;

                for (int i = 0; i < segs; i++) {
                    float c0 = rCos[i] * cs - rSin[i] * sn;
                    float s0 = rSin[i] * cs + rCos[i] * sn;
                    float c1 = rCos[i + 1] * cs - rSin[i + 1] * sn;
                    float s1 = rSin[i + 1] * cs + rCos[i + 1] * sn;

                    // Lõi đen tuyền
                    emitRingBand(vc, mat, cx, cy, cz, axX, axY, axZ, ayX, ayY, ayZ,
                            c0, s0, c1, s1, cIn, cOut, RGB_ECLIPSE_CORE, coreA, RGB_ECLIPSE_CORE, coreA);
                    // Vành nhật hoa vàng rực bên ngoài (mờ dần về 0 ở mép ngoài)
                    emitRingBand(vc, mat, cx, cy, cz, axX, axY, axZ, ayX, ayY, ayZ,
                            c0, s0, c1, s1, cOut, gOut, RGB_GOLD, goldA, RGB_FLASH_GOLD, 0);
                    // Vành xanh băng bên trong (mờ dần về 0 vào tâm)
                    emitRingBand(vc, mat, cx, cy, cz, axX, axY, axZ, ayX, ayY, ayZ,
                            c0, s0, c1, s1, iIn, cIn, RGB_ICE_CYAN, 0, RGB_ICE_CYAN, iceA);
                }
            } else {
                // Pass GLOW_ADD: quầng nhật hoa vàng rực & xanh băng lấp lánh nhẹ dọc mép Nhật Thực
                int glowA = Mth.clamp(Math.round(135.0F * fade), 0, 150);
                float gIn = baseR * 0.93F, gOut = baseR * 1.24F;
                float iIn = baseR * 0.60F, iOut = baseR * 0.80F;
                for (int i = 0; i < segs; i++) {
                    float c0 = rCos[i] * cs - rSin[i] * sn;
                    float s0 = rSin[i] * cs + rCos[i] * sn;
                    float c1 = rCos[i + 1] * cs - rSin[i + 1] * sn;
                    float s1 = rSin[i + 1] * cs + rCos[i + 1] * sn;
                    emitRingBandGlow(vc, mat, cx, cy, cz, axX, axY, axZ, ayX, ayY, ayZ,
                            c0, s0, c1, s1, gIn, gOut, RGB_GOLD, glowA, RGB_FLASH_GOLD, 0);
                    emitRingBandGlow(vc, mat, cx, cy, cz, axX, axY, axZ, ayX, ayY, ayZ,
                            c0, s0, c1, s1, iIn, iOut, RGB_ICE_CYAN, 0, RGB_SNOW_WHITE, Math.round(glowA * 0.82F));
                }
            }
        }
    }

    private static void emitRingBand(VertexConsumer vc, Matrix4f mat,
                                     float cx, float cy, float cz,
                                     float axX, float axY, float axZ,
                                     float ayX, float ayY, float ayZ,
                                     float c0, float s0, float c1, float s1,
                                     float rIn, float rOut,
                                     int[] inRgb, int inA, int[] outRgb, int outA) {
        float x0 = cx + (axX * c0 + ayX * s0) * rIn;
        float y0 = cy + (axY * c0 + ayY * s0) * rIn;
        float z0 = cz + (axZ * c0 + ayZ * s0) * rIn;

        float x1 = cx + (axX * c1 + ayX * s1) * rIn;
        float y1 = cy + (axY * c1 + ayY * s1) * rIn;
        float z1 = cz + (axZ * c1 + ayZ * s1) * rIn;

        float x2 = cx + (axX * c1 + ayX * s1) * rOut;
        float y2 = cy + (axY * c1 + ayY * s1) * rOut;
        float z2 = cz + (axZ * c1 + ayZ * s1) * rOut;

        float x3 = cx + (axX * c0 + ayX * s0) * rOut;
        float y3 = cy + (axY * c0 + ayY * s0) * rOut;
        float z3 = cz + (axZ * c0 + ayZ * s0) * rOut;

        addSolidGradQuad(vc, mat, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3,
                inRgb[0], inRgb[1], inRgb[2], inA, outRgb[0], outRgb[1], outRgb[2], outA);
    }

    private static void emitRingBandGlow(VertexConsumer vc, Matrix4f mat,
                                         float cx, float cy, float cz,
                                         float axX, float axY, float axZ,
                                         float ayX, float ayY, float ayZ,
                                         float c0, float s0, float c1, float s1,
                                         float rIn, float rOut,
                                         int[] inRgb, int inA, int[] outRgb, int outA) {
        float x0 = cx + (axX * c0 + ayX * s0) * rIn;
        float y0 = cy + (axY * c0 + ayY * s0) * rIn;
        float z0 = cz + (axZ * c0 + ayZ * s0) * rIn;

        float x1 = cx + (axX * c1 + ayX * s1) * rIn;
        float y1 = cy + (axY * c1 + ayY * s1) * rIn;
        float z1 = cz + (axZ * c1 + ayZ * s1) * rIn;

        float x2 = cx + (axX * c1 + ayX * s1) * rOut;
        float y2 = cy + (axY * c1 + ayY * s1) * rOut;
        float z2 = cz + (axZ * c1 + ayZ * s1) * rOut;

        float x3 = cx + (axX * c0 + ayX * s0) * rOut;
        float y3 = cy + (axY * c0 + ayY * s0) * rOut;
        float z3 = cz + (axZ * c0 + ayZ * s0) * rOut;

        addBeamGradQuad(vc, mat, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3,
                0.0F, 1.0F, inRgb[0], inRgb[1], inRgb[2], inA, outRgb[0], outRgb[1], outRgb[2], outA);
    }
}
