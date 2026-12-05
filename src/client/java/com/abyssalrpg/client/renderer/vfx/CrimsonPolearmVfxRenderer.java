package com.abyssalrpg.client.renderer.vfx;

import com.abyssalrpg.combat.CrimsonPolearmMoveType;
import com.abyssalrpg.config.WeaponsConfig;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Hệ thống VFX Tối Giản (Minimalist VFX) cho **Crimson Moon's Semblance (`crimson_polearm`)**:
 * - **CHỈ dùng Đường Chém / Đường Đâm Nhạt màu đỏ thẫm** cho combo & parry (không rườm rà hạt khói/lửa dày!).
 * - **Vòng Tròn Ma Pháp 2D phong cách Fairy Tail màu đỏ nhạt** (đứng dọc xoay chậm trước mũi thương cho *Xuyên Phá Huyết Nguyệt*
 *   và nằm phẳng bán kính 7 blocks xoay chậm 1.2s dưới đất cho *Ách Nguyệt Thăng Thiên*!).
 */
public final class CrimsonPolearmVfxRenderer {
    private static final class PolearmRenderTypes extends RenderType {
        private static final RenderType PALE_SLASH = RenderType.create(
                "abyssalrpg_crimson_polearm_pale_slash",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                1024,
                false,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(DualBladeTrailRenderer.SLASH_ARC_TEX, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false));

        private static final RenderType FAIRY_CIRCLE = RenderType.create(
                "abyssalrpg_crimson_polearm_fairy_circle",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                1024,
                false,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(VfxRenderHelper.MAGIC_CIRCLE_TEX, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .setLightmapState(LIGHTMAP)
                        .createCompositeState(false));

        private PolearmRenderTypes(String name, VertexFormat fmt, VertexFormat.Mode mode, int buf,
                                   boolean crumble, boolean sort, Runnable setup, Runnable clear) {
            super(name, fmt, mode, buf, crumble, sort, setup, clear);
        }
    }

    private static final class PaleArc {
        final int attackerId;
        final boolean followPlayer;
        final double x, y, z;
        final float yawDeg, rollDeg, pitchDeg;
        final float baseR, tipR, startDeg, endDeg, delayTicks, durationTicks;
        final long startTick;

        PaleArc(int attackerId, boolean followPlayer, Vec3 pos, float yawDeg, float pitchDeg, float rollDeg,
                float baseR, float tipR, float startDeg, float endDeg, long startTick, float delayTicks, float durationTicks) {
            this.attackerId = attackerId;
            this.followPlayer = followPlayer;
            this.x = pos.x; this.y = pos.y; this.z = pos.z;
            this.yawDeg = yawDeg; this.pitchDeg = pitchDeg; this.rollDeg = rollDeg;
            this.baseR = baseR; this.tipR = tipR;
            this.startDeg = startDeg; this.endDeg = endDeg;
            this.startTick = startTick;
            this.delayTicks = delayTicks;
            this.durationTicks = durationTicks;
        }
    }

    private static final class PaleThrust {
        final double x, y, z;
        final float yawDeg, length, halfWidth, offRight, offUp, delayTicks, durationTicks;
        final long startTick;

        PaleThrust(Vec3 pos, float yawDeg, float length, float halfWidth, float offRight, float offUp,
                   long startTick, float delayTicks, float durationTicks) {
            this.x = pos.x; this.y = pos.y; this.z = pos.z;
            this.yawDeg = yawDeg;
            this.length = length;
            this.halfWidth = halfWidth;
            this.offRight = offRight;
            this.offUp = offUp;
            this.startTick = startTick;
            this.delayTicks = delayTicks;
            this.durationTicks = durationTicks;
        }
    }

    private static final class FairyTailCircle {
        final double x, y, z;
        final float yawDeg, radius, spinDegPerTick, delayTicks, durationTicks;
        final boolean verticalAim; // true = đứng dọc trước mũi thương (Spear Skill), false = nằm phẳng dưới đất (Scythe Skill)
        final long startTick;

        FairyTailCircle(Vec3 pos, float yawDeg, float radius, boolean verticalAim,
                        float spinDegPerTick, long startTick, float delayTicks, float durationTicks) {
            this.x = pos.x; this.y = pos.y; this.z = pos.z;
            this.yawDeg = yawDeg;
            this.radius = radius;
            this.verticalAim = verticalAim;
            this.spinDegPerTick = spinDegPerTick;
            this.startTick = startTick;
            this.delayTicks = delayTicks;
            this.durationTicks = durationTicks;
        }
    }

    private static final List<PaleArc> ARCS = new ArrayList<>();
    private static final List<PaleThrust> THRUSTS = new ArrayList<>();
    private static final List<FairyTailCircle> CIRCLES = new ArrayList<>();
    private static final Quaternionf SCRATCH_Q = new Quaternionf();
    private static final float HALF_PI_RAD = 90.0F * Mth.DEG_TO_RAD;

    private CrimsonPolearmVfxRenderer() {}

    public static void clear() {
        ARCS.clear();
        THRUSTS.clear();
        CIRCLES.clear();
    }

    /**
     * Sinh đúng đường chém/đâm nhạt tối giản theo bảng spec cho từng nhịp Combo & Parry!
     */
    public static void spawnMoveVfx(int playerId, Vec3 pos, float yawDeg, CrimsonPolearmMoveType move, long tick) {
        if (!WeaponsConfig.get().enableSlashVfx) {
            return;
        }
        switch (move) {
            // === PHẦN I: DẠNG THƯƠNG (5-Hit Combo + Parry) ===
            case SPEAR_1, SPEAR_PARRY -> {
                // 1 đường vệt đâm thẳng nhạt màu đỏ thẫm chạy dọc theo mũi thương!
                THRUSTS.add(new PaleThrust(pos, yawDeg, 3.4F, 0.14F, 0.18F, 0.05F, tick, 1.5F, 5.5F));
            }
            case SPEAR_2 -> {
                // 1 đường chém mảnh nhạt hình vòng cung hẹp 120° (Trái -> Phải)!
                ARCS.add(new PaleArc(playerId, true, pos, yawDeg, 0.0F, 4.0F,
                        1.72F, 2.38F, -58.0F, +62.0F, tick, 1.2F, 6.0F));
            }
            case SPEAR_3 -> {
                // 3 đường vệt đâm thẳng nhạt song song nhau (Liên Hoàn Tam Thích trong 0.40s)!
                THRUSTS.add(new PaleThrust(pos, yawDeg, 3.5F, 0.11F, +0.16F, +0.16F, tick, 0.5F, 4.8F));
                THRUSTS.add(new PaleThrust(pos, yawDeg, 3.7F, 0.11F,  0.00F,  0.00F, tick, 2.8F, 4.8F));
                THRUSTS.add(new PaleThrust(pos, yawDeg, 3.6F, 0.11F, -0.14F, -0.14F, tick, 5.2F, 4.8F));
            }
            case SPEAR_4 -> {
                // 1 đường chém tròn nhạt khép kín 360° quanh người!
                ARCS.add(new PaleArc(playerId, true, pos, yawDeg, 0.0F, 0.0F,
                        1.85F, 2.55F, 20.0F, -350.0F, tick, 1.0F, 8.2F));
            }
            case SPEAR_5 -> {
                // 1 đường vệt đâm thẳng nhạt kéo dài theo mũi thương khi lướt 3 blocks!
                THRUSTS.add(new PaleThrust(pos, yawDeg, 5.6F, 0.18F, 0.14F, 0.02F, tick, 3.0F, 7.5F));
            }

            // === PHẦN II: DẠNG LƯỠI HÁI — COMBO 4 NHỊP ĐỒNG BỘ 1:1 GÓC NGHIÊNG, CHIỀU QUÉT & NHỊP THỜI GIAN! ===
            case SCYTHE_1 -> {
                // Hit 1 (12.4t | Strike 3.0..7.9t): Phải-Trên (+84°) -> Trái-Dưới (-86°), roll = -26°!
                ARCS.add(new PaleArc(playerId, true, pos, yawDeg, 0.0F, -26.0F,
                        1.75F, 2.94F, +84.0F, -86.0F, tick, 3.0F, 9.0F));
            }
            case SCYTHE_2 -> {
                // Hit 2 (12.4t | Strike 3.0..7.9t): TRÊN CAO BÊN TRÁI (-84°) -> DƯỚI-PHẢI (+84°), roll = +34°!
                ARCS.add(new PaleArc(playerId, true, pos, yawDeg, 0.0F, +34.0F,
                        1.72F, 2.92F, -84.0F, +84.0F, tick, 3.0F, 9.0F));
            }
            case SCYTHE_3 -> {
                // Hit 3 (14.4t | Strike 3.2..9.8t): Trái (-85°) -> Trước (0°) -> Phải (+90°) -> Trọn vòng 360° (+285°)!
                ARCS.add(new PaleArc(playerId, true, pos, yawDeg, 0.0F, -10.0F,
                        1.88F, 3.08F, -85.0F, +285.0F, tick, 3.2F, 11.8F));
            }
            case SCYTHE_4 -> {
                // Hit 4 Kết liễu (17.0t | Slam 4.4..9.5t): Bổ chéo XUỐNG từ Trên-Phải (+88°) -> Dưới-Trái (-86°), roll = -76°!
                ARCS.add(new PaleArc(playerId, true, pos, yawDeg, 0.0F, -76.0F,
                        1.52F, 3.16F, +88.0F, -86.0F, tick, 4.4F, 9.8F));
            }
            case SCYTHE_AIR_SLASH -> {
                // Air Slash (13.6t | Slam 3.3..8.4t): Bổ sập XUỐNG từ Trên-Phải (+86°) -> Dưới-Trái (-86°), roll = -72°!
                ARCS.add(new PaleArc(playerId, true, pos, yawDeg, 0.0F, -72.0F,
                        1.60F, 3.02F, +86.0F, -86.0F, tick, 3.3F, 9.4F));
            }
            case SCYTHE_DASH_THRUST -> {
                // Dash Thrust (12.0t | Sweep 2.6..7.2t): Lao lướt + Quét ngang thấp Phải (+84°) -> Trái (-86°)!
                THRUSTS.add(new PaleThrust(pos, yawDeg, 4.6F, 0.16F, 0.08F, -0.06F, tick, 2.6F, 6.4F));
                ARCS.add(new PaleArc(playerId, true, pos, yawDeg, 0.0F, -14.0F,
                        1.75F, 2.98F, +84.0F, -86.0F, tick, 2.8F, 8.4F));
            }
            case SCYTHE_CROUCH_UPPERCUT -> {
                // Crouch Uppercut (12.8t | Rise 3.1..7.9t): Hất tung LÊN từ Dưới-Trái (-84°) -> Trên-Phải (+86°), roll = -64°!
                ARCS.add(new PaleArc(playerId, true, pos, yawDeg, 0.0F, -64.0F,
                        1.62F, 2.96F, -84.0F, +86.0F, tick, 3.1F, 8.8F));
            }
            case SCYTHE_PARRY -> {
                // Parry Lưỡi Hái: Quét ngang Phải -> Trái khớp nhịp phản đòn!
                ARCS.add(new PaleArc(playerId, true, pos, yawDeg, 0.0F, -12.0F,
                        1.72F, 2.90F, +95.0F, -95.0F, tick, 3.6F, 8.6F));
            }
            default -> {
            }
        }
    }

    /**
     * Sinh VFX Duy Nhất cho các Tuyệt Kỹ (Vòng tròn ma pháp 2D Fairy Tail màu đỏ nhạt + Đường chém/đâm đồng bộ 1:1)!
     */
    public static void spawnSkillVfx(int playerId, Vec3 footPos, float yawDeg, CrimsonPolearmMoveType move, long tick) {
        if (!WeaponsConfig.get().enableSlashVfx) {
            return;
        }
        float rad = yawDeg * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(rad);
        double fz = Mth.cos(rad);
        if (move == CrimsonPolearmMoveType.SPEAR_SKILL_PIERCING_RAY) {
            Vec3 aimPos = footPos.add(fx * 2.15, 1.15, fz * 2.15);
            CIRCLES.add(new FairyTailCircle(aimPos, yawDeg, 1.18F, true, 3.2F, tick, 2.0F, 8.0F));
            Vec3 rayStart = footPos.add(0.0, 1.12, 0.0);
            THRUSTS.add(new PaleThrust(rayStart, yawDeg, 8.8F, 0.24F, 0.0F, 0.0F, tick, 7.0F, 9.0F));
        } else if (move == CrimsonPolearmMoveType.SCYTHE_WEAPON_ART_1) {
            // Tuyệt kỹ 1 (18.0t): Beat 1 R->L tại 3.2..7.6t + Beat 2 xoay 360° L->R tại 7.6..11.5t!
            CIRCLES.add(new FairyTailCircle(footPos.add(0.0, 0.06, 0.0), yawDeg, 4.8F, false, 2.6F, tick, 0.0F, 19.0F));
            Vec3 center = footPos.add(0.0, 1.05, 0.0);
            ARCS.add(new PaleArc(playerId, true, center, yawDeg, 0.0F, -18.0F,
                    1.90F, 3.28F, +92.0F, -92.0F, tick, 3.2F, 8.2F));
            ARCS.add(new PaleArc(playerId, true, center, yawDeg, 0.0F, -10.0F,
                    2.05F, 3.48F, -85.0F, +285.0F, tick, 7.6F, 10.2F));
        } else if (move == CrimsonPolearmMoveType.SCYTHE_WEAPON_ART_2) {
            // Tuyệt kỹ 2 (20.0t | Slam 6.0..11.2t): Vòng ma pháp 7 blocks + Cung bổ XUỐNG khổng lồ (+90° -> -88°)!
            CIRCLES.add(new FairyTailCircle(footPos.add(0.0, 0.06, 0.0), yawDeg, 7.0F, false, 1.9F, tick, 0.0F, 22.0F));
            Vec3 center = footPos.add(0.0, 1.10, 0.0);
            ARCS.add(new PaleArc(playerId, true, center, yawDeg, 0.0F, -80.0F,
                    1.55F, 3.65F, +90.0F, -88.0F, tick, 6.0F, 10.6F));
        }
    }

    /**
     * 3 đường chém nhạt sắc nét cắt ngang trong phạm vi vòng tròn 7 blocks khi lưỡi hái vung xuống (*Ách Nguyệt Thăng Thiên*)!
     */
    public static void spawnBalemoonTripleCuts(Vec3 center, float yawDeg, long tick) {
        if (!WeaponsConfig.get().enableSlashVfx) {
            return;
        }
        ARCS.add(new PaleArc(-1, false, center.add(0.0, 0.55, 0.0), yawDeg, 0.0F, -12.0F,
                2.6F, 6.4F, +88.0F, -88.0F, tick, 0.0F, 8.0F));
        ARCS.add(new PaleArc(-1, false, center.add(0.0, 0.95, 0.0), yawDeg + 58.0F, 0.0F, +18.0F,
                2.4F, 6.2F, -84.0F, +84.0F, tick, 1.2F, 8.0F));
        ARCS.add(new PaleArc(-1, false, center.add(0.0, 0.25, 0.0), yawDeg - 54.0F, 0.0F, -20.0F,
                2.5F, 6.5F, +82.0F, -82.0F, tick, 2.4F, 8.0F));
    }

    public static void renderWorld(WorldRenderContext ctx, long clientTick) {
        if (ARCS.isEmpty() && THRUSTS.isEmpty() && CIRCLES.isEmpty()) {
            return;
        }
        PoseStack ps = ctx.matrixStack();
        MultiBufferSource consumers = ctx.consumers();
        if (ps == null || consumers == null) {
            return;
        }
        float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(true);
        Camera camera = ctx.camera();
        Vec3 camPos = camera.getPosition();

        // 1. Fairy Tail 2D Pale Crimson Magic Circles (Vertical Aiming Circle & 7-Block Ground Circle)
        if (!CIRCLES.isEmpty()) {
            VertexConsumer circleVc = consumers.getBuffer(PolearmRenderTypes.FAIRY_CIRCLE);
            Iterator<FairyTailCircle> cit = CIRCLES.iterator();
            while (cit.hasNext()) {
                FairyTailCircle c = cit.next();
                float rawAge = (clientTick - c.startTick) + pt - c.delayTicks;
                if (rawAge >= c.durationTicks) {
                    cit.remove();
                    continue;
                }
                if (rawAge < 0.0F) {
                    continue;
                }
                if (VfxRenderHelper.isSphereInRange(camera, camPos, c.x, c.y, c.z, c.radius + 1.0, 96.0)) {
                    renderFairyTailCircle(ps, circleVc, camPos, c, rawAge);
                }
            }
        }

        // 2. Minimalist Pale Crimson Slash Arcs & Linear Thrust Streaks
        if (!ARCS.isEmpty() || !THRUSTS.isEmpty()) {
            VertexConsumer slashVc = consumers.getBuffer(PolearmRenderTypes.PALE_SLASH);
            Iterator<PaleArc> ait = ARCS.iterator();
            while (ait.hasNext()) {
                PaleArc a = ait.next();
                float rawAge = (clientTick - a.startTick) + pt - a.delayTicks;
                if (rawAge >= a.durationTicks) {
                    ait.remove();
                    continue;
                }
                if (rawAge < 0.0F) {
                    continue;
                }
                renderPaleArc(ps, slashVc, camera, camPos, a, rawAge / a.durationTicks, pt);
            }

            Iterator<PaleThrust> tit = THRUSTS.iterator();
            while (tit.hasNext()) {
                PaleThrust t = tit.next();
                float rawAge = (clientTick - t.startTick) + pt - t.delayTicks;
                if (rawAge >= t.durationTicks) {
                    tit.remove();
                    continue;
                }
                if (rawAge < 0.0F) {
                    continue;
                }
                if (VfxRenderHelper.isSphereInRange(camera, camPos, t.x, t.y, t.z, t.length + 1.5, 84.0)) {
                    renderPaleThrust(ps, slashVc, camPos, t, rawAge / t.durationTicks);
                }
            }
        }
    }

    private static void renderFairyTailCircle(PoseStack ps, VertexConsumer vc, Vec3 camPos,
                                              FairyTailCircle c, float age) {
        float prog = Mth.clamp(age / c.durationTicks, 0.0F, 1.0F);
        float fadeIn = SmoothAnimMath.smoothstep(Mth.clamp(prog / 0.18F, 0.0F, 1.0F));
        float fadeOut = SmoothAnimMath.smoothstep(1.0F - Mth.clamp((prog - 0.72F) / 0.28F, 0.0F, 1.0F));
        float alpha = fadeIn * fadeOut;
        if (alpha <= 0.01F) {
            return;
        }
        float pop = 0.78F + 0.22F * SmoothAnimMath.easeOutQuad(fadeIn);
        float rOuter = c.radius * pop;
        float rInner = rOuter * 0.64F;

        // Pale crimson Fairy Tail 2D magic circle color (nhẹ mắt, đỏ nhạt thanh lịch!)
        int cr = 228, cg = 58, cb = 74;
        int alOuter = Mth.clamp(Math.round(145.0F * alpha), 0, 255);
        int alInner = Mth.clamp(Math.round(115.0F * alpha), 0, 255);

        ps.pushPose();
        ps.translate(c.x - camPos.x, c.y - camPos.y, c.z - camPos.z);
        if (c.verticalAim) {
            // Đứng dọc đối diện hướng nhìn mũi thương!
            ps.mulPose(SCRATCH_Q.rotationY(-c.yawDeg * Mth.DEG_TO_RAD));
            ps.mulPose(SCRATCH_Q.rotationX(HALF_PI_RAD));
        }

        // FAIRY_CIRCLE uses NO_CULL -> single-sided quad cuts overdraw in half!
        ps.pushPose();
        ps.mulPose(SCRATCH_Q.rotationY(age * c.spinDegPerTick * Mth.DEG_TO_RAD));
        VfxRenderHelper.drawSingleHorizontalQuad(vc, ps.last(), 0.0F, rOuter, cr, cg, cb, alOuter);
        ps.popPose();

        // Counter-rotating inscribed inner sigil ring (signature Fairy Tail dual-layer geometry!)
        ps.pushPose();
        ps.mulPose(SCRATCH_Q.rotationY(-age * c.spinDegPerTick * 1.45F * Mth.DEG_TO_RAD));
        VfxRenderHelper.drawSingleHorizontalQuad(vc, ps.last(), 0.015F, rInner, 248, 128, 138, alInner);
        ps.popPose();

        ps.popPose();
    }

    private static void renderPaleArc(PoseStack ps, VertexConsumer vc, Camera camera, Vec3 camPos,
                                      PaleArc a, float p, float pt) {
        float head = SmoothAnimMath.easeOutCubic(Math.min(1.0F, p * 1.85F));
        float tail = Mth.clamp((p - 0.16F) / 0.84F, 0.0F, 1.0F);
        tail = tail * tail;
        if (head - tail <= 0.02F) {
            return;
        }
        float fade = SmoothAnimMath.envelope(p, 0.16F, 0.50F);

        double ax = a.x, ay = a.y, az = a.z;
        if (a.followPlayer && a.attackerId >= 0) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
                Entity ent = mc.level.getEntity(a.attackerId);
                if (ent != null) {
                    ax = SmoothAnimMath.lerp(pt, ent.xo, ent.getX());
                    ay = SmoothAnimMath.lerp(pt, ent.yo, ent.getY()) + ent.getBbHeight() * 0.60;
                    az = SmoothAnimMath.lerp(pt, ent.zo, ent.getZ());
                }
            }
        }
        if (!VfxRenderHelper.isSphereInRange(camera, camPos, ax, ay, az, a.tipR + 0.8, 80.0)) {
            return;
        }

        ps.pushPose();
        ps.translate(ax - camPos.x, ay - camPos.y, az - camPos.z);
        ps.mulPose(SCRATCH_Q.rotationY(-a.yawDeg * Mth.DEG_TO_RAD));
        ps.mulPose(SCRATCH_Q.rotationX(a.pitchDeg * Mth.DEG_TO_RAD));
        ps.mulPose(SCRATCH_Q.rotationZ(a.rollDeg * Mth.DEG_TO_RAD));

        Matrix4f m = ps.last().pose();
        int segs = Math.abs(a.endDeg - a.startDeg) > 220.0F ? 28 : 16;
        // Màu đỏ thẫm nhạt thanh mảnh (`#D62436` viền ngoài + `#8A1220` trong mờ!)
        int rIn = 138, gIn = 18, bIn = 32;
        int rOut = 226, gOut = 48, bOut = 64;

        for (int i = 0; i < segs; i++) {
            float u0 = i / (float) segs;
            float u1 = (i + 1) / (float) segs;
            float f0 = Mth.lerp(u0, tail, head);
            float f1 = Mth.lerp(u1, tail, head);
            float ang0 = Mth.lerp(f0, a.startDeg, a.endDeg) * Mth.DEG_TO_RAD;
            float ang1 = Mth.lerp(f1, a.startDeg, a.endDeg) * Mth.DEG_TO_RAD;

            float w0 = Mth.sin(u0 * Mth.PI);
            float w1 = Mth.sin(u1 * Mth.PI);
            float rIn0 = Mth.lerp(w0, a.tipR * 0.92F, a.baseR);
            float rIn1 = Mth.lerp(w1, a.tipR * 0.92F, a.baseR);
            int al0 = Mth.clamp(Math.round(188.0F * fade * w0), 0, 255);
            int al1 = Mth.clamp(Math.round(188.0F * fade * w1), 0, 255);

            float sx0 = -Mth.sin(ang0), sz0 = Mth.cos(ang0);
            float sx1 = -Mth.sin(ang1), sz1 = Mth.cos(ang1);

            vc.addVertex(m, sx0 * rIn0, 0.0F, sz0 * rIn0).setColor(rIn, gIn, bIn, al0 / 4).setUv(u0, 0.0F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
            vc.addVertex(m, sx0 * a.tipR, 0.0F, sz0 * a.tipR).setColor(rOut, gOut, bOut, al0).setUv(u0, 1.0F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
            vc.addVertex(m, sx1 * a.tipR, 0.0F, sz1 * a.tipR).setColor(rOut, gOut, bOut, al1).setUv(u1, 1.0F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
            vc.addVertex(m, sx1 * rIn1, 0.0F, sz1 * rIn1).setColor(rIn, gIn, bIn, al1 / 4).setUv(u1, 0.0F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        }
        ps.popPose();
    }

    private static void renderPaleThrust(PoseStack ps, VertexConsumer vc, Vec3 camPos, PaleThrust t, float p) {
        float head = SmoothAnimMath.easeOutCubic(Math.min(1.0F, p * 2.2F));
        float tail = Mth.clamp((p - 0.14F) / 0.86F, 0.0F, 1.0F);
        tail = tail * tail;
        if (head - tail <= 0.02F) {
            return;
        }
        float fade = SmoothAnimMath.envelope(p, 0.15F, 0.52F);
        float z0 = 0.45F + tail * t.length;
        float z1 = 0.45F + head * t.length;
        float w = t.halfWidth * (0.65F + 0.35F * fade);

        int al = Mth.clamp(Math.round(158.0F * fade), 0, 255);
        int alTail = al / 5;
        int r = 224, g = 42, b = 58;

        ps.pushPose();
        ps.translate(t.x - camPos.x, t.y - camPos.y, t.z - camPos.z);
        ps.mulPose(SCRATCH_Q.rotationY(-t.yawDeg * Mth.DEG_TO_RAD));
        ps.translate(-t.offRight, t.offUp, 0.0F);
        Matrix4f m = ps.last().pose();

        // Crossed horizontal + vertical razor-thin pale crimson needle planes (visible cleanly from EVERY angle!)
        // Horizontal ribbon
        vc.addVertex(m, -w * 0.35F, 0.0F, z0).setColor(r, g, b, alTail).setUv(0.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, +w * 0.35F, 0.0F, z0).setColor(r, g, b, alTail).setUv(0.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, +w, 0.0F, z1).setColor(250, 96, 108, al).setUv(1.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, -w, 0.0F, z1).setColor(250, 96, 108, al).setUv(1.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);

        // Vertical ribbon
        vc.addVertex(m, 0.0F, -w * 0.35F, z0).setColor(r, g, b, alTail).setUv(0.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(1, 0, 0);
        vc.addVertex(m, 0.0F, +w * 0.35F, z0).setColor(r, g, b, alTail).setUv(0.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(1, 0, 0);
        vc.addVertex(m, 0.0F, +w, z1).setColor(250, 96, 108, al).setUv(1.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(1, 0, 0);
        vc.addVertex(m, 0.0F, -w, z1).setColor(250, 96, 108, al).setUv(1.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(1, 0, 0);

        ps.popPose();
    }
}
