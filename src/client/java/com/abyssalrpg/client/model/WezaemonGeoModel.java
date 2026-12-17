package com.abyssalrpg.client.model;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.entity.mythic.WezaemonBossEntity;
import com.abyssalrpg.entity.mythic.wezaemon.WezaemonState;
import com.abyssalrpg.util.SmoothAnimMath;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;
import software.bernie.geckolib.renderer.GeoRenderer;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Ultra-Smooth 60–144 FPS Procedural GeoModel for **Wezaemon the Tombguard** (`wezaemon_boss.geo.json`):
 * - FPS-independent exponential damping (`SmoothAnimMath.expDamp` driven by `consumeClientAnimDtSec`)
 *   across all 16 bones so Idle <-> Walk/Sprint <-> Skills <-> Mounted transitions NEVER snap on 1 frame.
 * - Full-body samurai weight & kinematics: `pelvis` stance drops & hip twist, `torso` counter-torque,
 *   smooth `head` look-tracking, `hip_scabbard` follow-through, 3-segment phase-delayed Kabuto `ribbon_1..3`
 *   & `hair_back` cloth inertia, and 4-stage `animeSlashCurve` + `animeBladeTipLag` on `Seiten`, `Donzen`,
 *   `Raiun`, `Tensei Charge`, and `Tensei Sky Clear`!
 */
public final class WezaemonGeoModel extends GeoModel<WezaemonBossEntity> {
    private static final ResourceLocation MODEL = AbyssalRpgMod.id("geo/entity/wezaemon_boss.geo.json");
    private static final ResourceLocation TEXTURE = AbyssalRpgMod.id("textures/entity/wezaemon_boss.png");
    private static final ResourceLocation ANIM = AbyssalRpgMod.id("animations/entity/wezaemon_boss.animation.json");

    private final Map<WezaemonBossEntity, SmoothPose> poses = new WeakHashMap<>();

    private static final class SmoothPose {
        boolean initialized;
        float smoothSpeed;
        float gaitPhase;

        float pelvisY, pelvisX, pelvisYRot, pelvisZ;
        float torsoX, torsoY, torsoZ;
        float headX, headY, headZ;
        float hairX, hairY;
        float rib1X, rib1Y, rib2X, rib2Y, rib3X, rib3Y;
        float scabX, scabY, scabZ;
        float rArmX, rArmY, rArmZ, rForeX, rForeY, rForeZ;
        float lArmX, lArmY, lArmZ, lForeX, lForeY, lForeZ;
        float bladeX, bladeY, bladeZ;
        float rLegX, rLegY, rLegZ, lLegX, lLegY, lLegZ;
    }

    @Override
    public ResourceLocation getModelResource(WezaemonBossEntity animatable, GeoRenderer<WezaemonBossEntity> renderer) {
        return MODEL;
    }

    @Override
    @Deprecated
    public ResourceLocation getModelResource(WezaemonBossEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(WezaemonBossEntity animatable, GeoRenderer<WezaemonBossEntity> renderer) {
        return TEXTURE;
    }

    @Override
    @Deprecated
    public ResourceLocation getTextureResource(WezaemonBossEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(WezaemonBossEntity animatable) {
        return ANIM;
    }

    @Override
    public void setCustomAnimations(WezaemonBossEntity entity, long instanceId, AnimationState<WezaemonBossEntity> state) {
        super.setCustomAnimations(entity, instanceId, state);
        float pt = state.getPartialTick();
        float dt = entity.consumeClientAnimDtSec(pt);
        float timeSec = (float) (SmoothAnimMath.exactTime(entity.tickCount, pt) * 0.05);

        SmoothPose pose = this.poses.computeIfAbsent(entity, k -> new SmoothPose());

        // Smooth locomotion speed from both vanilla interpolated walkAnimation & horizontal motion
        float walkSpd = Mth.clamp(entity.walkAnimation.speed(pt) * 1.45F, 0.0F, 1.0F);
        float velSpd = Mth.clamp((float) entity.getDeltaMovement().horizontalDistance() * 4.2F, 0.0F, 1.0F);
        float rawSpeed = entity.isPassenger() ? 0.0F : Math.max(walkSpd, velSpd);
        pose.smoothSpeed = pose.initialized
                ? SmoothAnimMath.expDamp(pose.smoothSpeed, rawSpeed, 10.0F, dt)
                : rawSpeed;
        float speed = pose.smoothSpeed;

        int skill = entity.getSkillState();
        float skT = entity.getSkillTick() + pt;
        WezaemonState bossState = entity.getWezaemonState();
        boolean p3 = (bossState == WezaemonState.PHASE3_PURE_IAIDO);
        boolean sealed = (bossState == WezaemonState.IDLE_SEALED);
        boolean mounted = entity.isPassenger();

        // Advance continuous gait phase smoothly so stride speed never jumps when speed changes!
        float strideRate = (p3 ? 11.4F : 8.8F) * (0.35F + 0.65F * speed);
        pose.gaitPhase += dt * strideRate;
        if (pose.gaitPhase > Mth.TWO_PI * 128.0F) {
            pose.gaitPhase -= Mth.TWO_PI * 128.0F;
        }

        // Smooth head-tracking toward player/target (fades cleanly during intense attacks)
        EntityModelData modelData = state.getData(DataTickets.ENTITY_MODEL_DATA);
        float headTrackW = entity.stepClientHeadTrackWeight(
                sealed || skill == WezaemonBossEntity.SKILL_DONZEN || skill == WezaemonBossEntity.SKILL_TENSEI_SLASH, dt);
        float lookYawRad = modelData != null
                ? Mth.clamp(modelData.netHeadYaw(), -48.0F, 48.0F) * Mth.DEG_TO_RAD * headTrackW
                : 0.0F;
        float lookPitchRad = modelData != null
                ? Mth.clamp(modelData.headPitch(), -25.0F, 28.0F) * Mth.DEG_TO_RAD * headTrackW
                : 0.0F;

        // ── Base Idle / Combat Stance & Agile Spring-Leg Locomotion ──
        float breath = Mth.sin(timeSec * (p3 ? 3.1F : 2.2F));
        float breathCos = Mth.cos(timeSec * (p3 ? 3.1F : 2.2F));
        float stride = Mth.sin(pose.gaitPhase) * speed;
        float strideLift = Math.abs(Mth.cos(pose.gaitPhase)) * speed;

        // Target transforms (in Bedrock radians / units)
        float tPelvisY = mounted ? -2.2F : (-0.35F * speed + strideLift * 0.65F + breath * 0.14F);
        float tPelvisX = mounted ? 0.05F : (-0.08F * speed);
        float tPelvisYRot = mounted ? 0.0F : (stride * 0.14F + (p3 ? -0.10F : -0.06F));
        float tPelvisZ = mounted ? 0.0F : (-stride * 0.045F);

        float tTorsoX = sealed ? 0.04F : (-0.10F * speed + breath * 0.028F + (p3 ? -0.06F : 0.0F));
        float tTorsoY = -tPelvisYRot * 0.65F + (p3 ? 0.14F : 0.08F);
        float tTorsoZ = -tPelvisZ * 0.5F;

        float tHeadX = lookPitchRad - tTorsoX * 0.55F + breath * 0.015F;
        float tHeadY = lookYawRad - tTorsoY * 0.55F;
        float tHeadZ = -tTorsoZ * 0.45F;

        // Right arm: composed low-guard Nodachi stance (ready to draw or sweep)
        float tRArmX = mounted ? 0.46F : (0.32F - stride * 0.24F + breath * 0.03F);
        float tRArmY = mounted ? -0.32F : (-0.16F + (p3 ? -0.08F : 0.0F));
        float tRArmZ = mounted ? -0.26F : (-0.14F - 0.06F * speed);
        float tRForeX = mounted ? 0.28F : (0.26F + 0.10F * speed + breathCos * 0.025F);
        float tRForeY = 0.0F, tRForeZ = 0.0F;

        // Left arm: balanced samurai off-hand poised near hip scabbard
        float tLArmX = mounted ? 0.52F : (-0.08F + stride * 0.30F - breath * 0.025F);
        float tLArmY = mounted ? -0.22F : (0.14F + (p3 ? 0.08F : 0.0F));
        float tLArmZ = mounted ? 0.18F : (0.14F + 0.06F * speed);
        float tLForeX = mounted ? 0.44F : (0.22F + 0.14F * speed);
        float tLForeY = 0.0F, tLForeZ = 0.0F;

        float tBladeX = mounted ? 0.16F : (0.04F + breath * 0.015F);
        float tBladeY = 0.0F;
        float tBladeZ = mounted ? 0.10F : 0.0F;

        float tScabX = -stride * 0.14F - 0.08F * speed;
        float tScabY = -tPelvisYRot * 0.35F;
        float tScabZ = 0.04F * stride;

        float tRLegX, tRLegY = 0.0F, tRLegZ;
        float tLLegX, tLLegY = 0.0F, tLLegZ;
        if (mounted) {
            tRLegX = -0.78F; tRLegZ = -0.30F;
            tLLegX = -0.78F; tLLegZ = +0.30F;
        } else {
            // Spring-leg agile stride with subtle stance width
            tRLegX = stride * 0.58F - 0.05F;
            tLLegX = -stride * 0.58F + 0.05F;
            tRLegZ = -0.05F;
            tLLegZ = +0.05F;
        }

        // Dynamic stiffness: snappy during explosive attack frames, silky smooth during transitions/recovery!
        float bodyStiff = 12.0F;
        float armStiff = 14.0F;
        float bladeStiff = 16.0F;

        switch (skill) {
            case WezaemonBossEntity.SKILL_SEITEN -> {
                // Seiten (Horizontal Wind Crescent): 4-stage anime wind-up -> explosive wide sweep -> follow-through!
                float dur = p3 ? 14.0F : 20.0F;
                float p = Mth.clamp(skT / dur, 0.0F, 1.0F);
                float slash = SmoothAnimMath.animeSlashCurve(p);
                float tipLag = SmoothAnimMath.animeBladeTipLag(p);
                float env = SmoothAnimMath.envelope(p, 0.12F, 0.80F);

                tPelvisY = -1.15F * env;
                tPelvisX = -0.14F * env;
                tPelvisYRot = Mth.lerp(slash, -0.58F, +0.62F);
                tTorsoX = Mth.lerp(slash, -0.08F, -0.22F);
                tTorsoY = Mth.lerp(slash, -0.68F, +0.82F);
                tTorsoZ = Mth.lerp(slash, -0.12F, +0.16F);
                tHeadY = -tTorsoY * 0.65F;

                tRArmX = Mth.lerp(slash, 0.85F, 1.28F);
                tRArmY = Mth.lerp(slash, -1.55F, +1.58F);
                tRArmZ = Mth.lerp(slash, -0.55F, +0.25F);
                tRForeX = Mth.lerp(SmoothAnimMath.smoothstep(p), 0.55F, 0.10F);

                tLArmX = Mth.lerp(slash, 0.58F, -0.45F);
                tLArmY = Mth.lerp(slash, -0.35F, +0.55F);
                tLArmZ = 0.28F;
                tLForeX = 0.42F;

                tBladeX = tipLag * 0.22F;
                tBladeZ = 0.68F * env + tipLag * 0.26F;
                tScabY = -tPelvisYRot * 0.45F;

                if (!mounted) {
                    tRLegX = -0.22F * env;
                    tLLegX = +0.28F * env;
                    tRLegZ = -0.14F * env;
                    tLLegZ = +0.14F * env;
                }
                bodyStiff = 20.0F;
                armStiff = 28.0F;
                bladeStiff = 30.0F;
            }
            case WezaemonBossEntity.SKILL_DONZEN -> {
                // Donzen (Spring-Leg Leap -> Ground-Cracking Overhead Slam): smooth 3-phase arc (no hard 0.55 snap!)
                float dur = p3 ? 18.0F : 26.0F;
                float p = Mth.clamp(skT / dur, 0.0F, 1.0F);
                float raiseW = SmoothAnimMath.easeOutCubic(Mth.clamp(p / 0.46F, 0.0F, 1.0F));
                float slamW = SmoothAnimMath.easeOutExpo(Mth.clamp((p - 0.46F) / 0.22F, 0.0F, 1.0F));
                float recoverW = SmoothAnimMath.smoothstep(Mth.clamp((p - 0.72F) / 0.28F, 0.0F, 1.0F));

                float armArc = Mth.lerp(slamW, Mth.lerp(raiseW, 0.35F, 2.68F), -0.82F);
                armArc = Mth.lerp(recoverW, armArc, 0.32F);
                float torsoArc = Mth.lerp(slamW, Mth.lerp(raiseW, -0.05F, +0.34F), -0.48F);
                torsoArc = Mth.lerp(recoverW, torsoArc, -0.04F);
                float dip = Mth.lerp(slamW, Mth.lerp(raiseW, -0.4F, +1.2F), -2.4F);
                dip = Mth.lerp(recoverW, dip, 0.0F);

                tPelvisY = dip;
                tPelvisX = torsoArc * 0.35F;
                tTorsoX = torsoArc;
                tTorsoY = 0.0F;
                tHeadX = -torsoArc * 0.45F;

                // Two-handed overhead grip converging toward center
                tRArmX = armArc;
                tRArmY = Mth.lerp(recoverW, +0.26F, -0.14F);
                tRArmZ = Mth.lerp(recoverW, +0.12F, -0.12F);
                tRForeX = Mth.lerp(slamW, 0.48F, 0.06F);

                tLArmX = armArc * 0.94F;
                tLArmY = Mth.lerp(recoverW, -0.34F, +0.14F);
                tLArmZ = Mth.lerp(recoverW, -0.14F, +0.14F);
                tLForeX = Mth.lerp(slamW, 0.56F, 0.16F);

                float impactLag = (p >= 0.44F && p <= 0.74F)
                        ? SmoothAnimMath.animeBladeTipLag((p - 0.44F) / 0.30F) : 0.0F;
                tBladeX = Mth.lerp(slamW, -0.25F, +0.42F) * (1.0F - recoverW) + impactLag * 0.25F;
                tScabX = +0.22F * slamW * (1.0F - recoverW);

                if (!mounted) {
                    tRLegX = Mth.lerp(slamW, -0.35F * raiseW, -0.42F) * (1.0F - recoverW);
                    tLLegX = Mth.lerp(slamW, +0.25F * raiseW, +0.48F) * (1.0F - recoverW);
                    tRLegZ = -0.14F * (1.0F - recoverW);
                    tLLegZ = +0.14F * (1.0F - recoverW);
                }
                bodyStiff = 22.0F;
                armStiff = 28.0F;
                bladeStiff = 30.0F;
            }
            case WezaemonBossEntity.SKILL_RAIUN -> {
                // Raiun (Dark-Violet Lightning Dash-Slash): low crouch coil -> lightning lunge -> diagonal slash follow-through!
                float dur = p3 ? 16.0F : 22.0F;
                float p = Mth.clamp(skT / dur, 0.0F, 1.0F);
                float coil = SmoothAnimMath.smoothstep(Mth.clamp(p / 0.24F, 0.0F, 1.0F));
                float dashSlash = SmoothAnimMath.animeSlashCurve(Mth.clamp((p - 0.20F) / 0.58F, 0.0F, 1.0F));
                float tipLag = SmoothAnimMath.animeBladeTipLag(Mth.clamp((p - 0.20F) / 0.58F, 0.0F, 1.0F));
                float env = SmoothAnimMath.envelope(p, 0.15F, 0.80F);

                tPelvisY = -1.95F * env;
                tPelvisX = -0.34F * env;
                tPelvisYRot = Mth.lerp(dashSlash, -0.65F * coil, +0.58F);
                tPelvisZ = -0.14F * env;

                tTorsoX = -0.52F * env;
                tTorsoY = Mth.lerp(dashSlash, -0.62F * coil, +0.68F);
                tTorsoZ = Mth.lerp(dashSlash, -0.22F, +0.24F) * env;
                tHeadX = +0.36F * env;
                tHeadY = -tTorsoY * 0.72F;

                tRArmX = Mth.lerp(dashSlash, 0.45F, 1.38F);
                tRArmY = Mth.lerp(dashSlash, -1.15F, +1.05F);
                tRArmZ = Mth.lerp(dashSlash, -0.45F, +0.18F);
                tRForeX = Mth.lerp(dashSlash, 0.42F, 0.08F);

                tLArmX = Mth.lerp(dashSlash, 0.25F, -0.82F);
                tLArmY = Mth.lerp(dashSlash, -0.25F, +0.42F);
                tLArmZ = 0.28F;
                tLForeX = 0.34F;

                tBladeX = tipLag * 0.24F;
                tBladeZ = 0.48F * env + tipLag * 0.22F;
                tScabX = +0.35F * env;

                if (!mounted) {
                    tRLegX = -0.55F * env;
                    tLLegX = +0.62F * env;
                    tRLegZ = -0.18F * env;
                    tLLegZ = +0.18F * env;
                }
                bodyStiff = 22.0F;
                armStiff = 28.0F;
                bladeStiff = 30.0F;
            }
            case WezaemonBossEntity.SKILL_IAIDO_GUARD -> {
                // Phase 1 1.2s (24t) Iaido Counter-Guard Stance: sharp crouched sheath lock awaiting strike!
                float p = Mth.clamp(skT / (float) WezaemonBossEntity.IAIDO_GUARD_TICKS, 0.0F, 1.0F);
                float settle = SmoothAnimMath.smootherstep(Mth.clamp(p / 0.22F, 0.0F, 1.0F));
                float pulse = Mth.sin(timeSec * 16.0F) * 0.012F;

                tPelvisY = -1.45F * settle;
                tPelvisX = -0.18F * settle;
                tPelvisYRot = +0.44F * settle;

                tTorsoX = -0.22F * settle + pulse;
                tTorsoY = +0.56F * settle;
                tTorsoZ = -0.08F * settle;
                tHeadX = +0.16F * settle;
                tHeadY = -tTorsoY * 0.82F;

                tRArmX = Mth.lerp(settle, 0.34F, 0.72F);
                tRArmY = Mth.lerp(settle, -0.14F, +0.86F);
                tRArmZ = Mth.lerp(settle, -0.12F, +0.20F);
                tRForeX = Mth.lerp(settle, 0.24F, 0.66F);

                tLArmX = Mth.lerp(settle, -0.08F, 0.58F);
                tLArmY = Mth.lerp(settle, 0.14F, -0.45F);
                tLArmZ = 0.08F;
                tLForeX = Mth.lerp(settle, 0.22F, 0.52F);

                tBladeX = Mth.lerp(settle, 0.04F, -0.58F);
                tBladeZ = Mth.lerp(settle, 0.0F, -0.20F);
                tScabX = +0.22F * settle;
                tScabY = -0.16F * settle;

                if (!mounted) {
                    tRLegX = -0.38F * settle;
                    tLLegX = +0.44F * settle;
                    tRLegZ = -0.18F * settle;
                    tLLegZ = +0.18F * settle;
                }
                bodyStiff = 20.0F;
                armStiff = 24.0F;
                bladeStiff = 26.0F;
            }
            case WezaemonBossEntity.SKILL_SEITEN_COUNTER -> {
                // Explosive 14t Armor-Piercing Seiten Counter-Slash drawn straight from the hip!
                float p = Mth.clamp(skT / 14.0F, 0.0F, 1.0F);
                float slash = SmoothAnimMath.animeSlashCurve(p);
                float tipLag = SmoothAnimMath.animeBladeTipLag(p);
                float env = SmoothAnimMath.envelope(p, 0.10F, 0.82F);

                tPelvisY = -1.65F * env;
                tPelvisYRot = Mth.lerp(slash, +0.52F, -0.82F);
                tTorsoX = -0.26F * env;
                tTorsoY = Mth.lerp(slash, +0.68F, -0.98F);
                tTorsoZ = Mth.lerp(slash, -0.14F, +0.20F) * env;
                tHeadY = -tTorsoY * 0.72F;

                tRArmX = Mth.lerp(slash, 0.68F, 1.48F);
                tRArmY = Mth.lerp(slash, +0.86F, -1.55F);
                tRArmZ = Mth.lerp(slash, +0.18F, -0.42F);
                tRForeX = Mth.lerp(slash, 0.58F, 0.04F);

                tLArmX = Mth.lerp(slash, 0.58F, -0.78F);
                tLArmY = Mth.lerp(slash, -0.45F, +0.52F);
                tLForeX = 0.28F;

                tBladeX = tipLag * 0.28F;
                tBladeZ = 0.58F * env + tipLag * 0.25F;
                tScabX = -0.28F * env;

                if (!mounted) {
                    tRLegX = -0.44F * env;
                    tLLegX = +0.52F * env;
                    tRLegZ = -0.18F * env;
                    tLLegZ = +0.18F * env;
                }
                bodyStiff = 28.0F;
                armStiff = 36.0F;
                bladeStiff = 38.0F;
            }
            case WezaemonBossEntity.SKILL_KAITEN -> {
                // Phase 3 360° Kaiten Whirlwind Slash: full 360° samurai spin with horizontal Mumei cleave!
                float p = Mth.clamp(skT / 14.0F, 0.0F, 1.0F);
                float spin = SmoothAnimMath.easeOutExpo(p) * Mth.TWO_PI;
                float env = SmoothAnimMath.envelope(p, 0.10F, 0.85F);

                tPelvisY = -1.40F * env;
                tPelvisYRot = spin;
                tTorsoX = -0.28F * env;
                tTorsoY = 0.28F * env;
                tTorsoZ = 0.16F * env;
                tHeadY = -0.22F * env;

                tRArmX = 1.45F * env + 0.32F * (1.0F - env);
                tRArmY = -0.85F * env;
                tRArmZ = -0.45F * env;
                tRForeX = 0.06F;

                tLArmX = -0.52F * env;
                tLArmZ = 0.52F * env;
                tLForeX = 0.24F;

                tBladeX = 0.14F * env;
                tBladeZ = 0.88F * env;
                tScabX = +0.34F * env;

                if (!mounted) {
                    tRLegX = -0.35F * env;
                    tLLegX = +0.42F * env;
                    tRLegZ = -0.18F * env;
                    tLLegZ = +0.18F * env;
                }
                bodyStiff = 32.0F;
                armStiff = 34.0F;
                bladeStiff = 36.0F;
            }
            case WezaemonBossEntity.SKILL_TENSEI_CHARGE -> {
                // 1.8s (36t) Iconic Crouched Wind-Pull Iaido Sheath Charge: progressively deeper crouch + coiled energy hum!
                float p = Mth.clamp(skT / (float) WezaemonBossEntity.TENSEI_CHARGE_TICKS, 0.0F, 1.0F);
                float settle = SmoothAnimMath.smootherstep(Mth.clamp(p / 0.24F, 0.0F, 1.0F));
                float deepCoil = SmoothAnimMath.easeInOutSine(Mth.clamp((p - 0.24F) / 0.76F, 0.0F, 1.0F));
                float chargePulse = Mth.sin(timeSec * 14.0F) * 0.014F * p;

                tPelvisY = Mth.lerp(deepCoil, -1.65F, -2.55F) * settle;
                tPelvisX = -0.22F * settle;
                tPelvisYRot = Mth.lerp(deepCoil, +0.32F, +0.48F) * settle;

                tTorsoX = Mth.lerp(deepCoil, -0.24F, -0.38F) * settle + chargePulse;
                tTorsoY = Mth.lerp(deepCoil, +0.46F, +0.62F) * settle;
                tTorsoZ = -0.10F * settle;
                tHeadX = +0.20F * settle;
                tHeadY = -tTorsoY * 0.78F;

                // Right hand crosses smoothly to the left hip hilt; left hand locks firmly onto the scabbard mouth!
                tRArmX = Mth.lerp(settle, 0.34F, 0.68F + 0.08F * deepCoil);
                tRArmY = Mth.lerp(settle, -0.14F, +0.78F + 0.08F * deepCoil);
                tRArmZ = Mth.lerp(settle, -0.12F, +0.18F);
                tRForeX = Mth.lerp(settle, 0.24F, 0.62F);

                tLArmX = Mth.lerp(settle, -0.08F, 0.62F);
                tLArmY = Mth.lerp(settle, 0.14F, -0.48F);
                tLArmZ = 0.08F;
                tLForeX = Mth.lerp(settle, 0.22F, 0.50F);

                tBladeX = Mth.lerp(settle, 0.04F, -0.62F);
                tBladeZ = Mth.lerp(settle, 0.0F, -0.22F);
                tScabX = +0.24F * settle;
                tScabY = -0.18F * settle;

                if (!mounted) {
                    tRLegX = -0.46F * settle;
                    tLLegX = +0.52F * settle;
                    tRLegZ = -0.20F * settle;
                    tLLegZ = +0.20F * settle;
                }
                bodyStiff = 12.0F;
                armStiff = 14.0F;
                bladeStiff = 16.0F;
            }
            case WezaemonBossEntity.SKILL_TENSEI_SLASH -> {
                // TENSEI (Sky Clear): Explosive vertical-diagonal Iaido draw tearing skyward + dramatic follow-through!
                float p = Mth.clamp(skT / 18.0F, 0.0F, 1.0F);
                float draw = SmoothAnimMath.animeSlashCurve(Mth.clamp(p / 0.76F, 0.0F, 1.0F));
                float tipLag = SmoothAnimMath.animeBladeTipLag(Mth.clamp(p / 0.76F, 0.0F, 1.0F));
                float recover = SmoothAnimMath.smoothstep(Mth.clamp((p - 0.76F) / 0.24F, 0.0F, 1.0F));

                tPelvisY = Mth.lerp(recover, Mth.lerp(SmoothAnimMath.easeOutExpo(p), -2.4F, +0.35F), 0.0F);
                tPelvisYRot = Mth.lerp(recover, Mth.lerp(draw, +0.48F, -0.64F), 0.0F);
                tTorsoX = Mth.lerp(recover, Mth.lerp(draw, -0.38F, +0.32F), -0.04F);
                tTorsoY = Mth.lerp(recover, Mth.lerp(draw, +0.62F, -0.82F), 0.08F);
                tTorsoZ = Mth.lerp(recover, Mth.lerp(draw, -0.14F, +0.18F), 0.0F);
                tHeadX = -tTorsoX * 0.45F;
                tHeadY = -tTorsoY * 0.72F;

                tRArmX = Mth.lerp(recover, Mth.lerp(draw, 0.55F, 2.75F), 0.34F);
                tRArmY = Mth.lerp(recover, Mth.lerp(draw, +0.75F, -0.45F), -0.16F);
                tRArmZ = Mth.lerp(recover, Mth.lerp(draw, +0.15F, -0.25F), -0.14F);
                tRForeX = Mth.lerp(recover, Mth.lerp(draw, 0.55F, 0.05F), 0.26F);

                tLArmX = Mth.lerp(recover, Mth.lerp(draw, 0.62F, -0.68F), -0.08F);
                tLArmY = Mth.lerp(recover, Mth.lerp(draw, -0.48F, +0.45F), 0.14F);
                tLForeX = Mth.lerp(recover, 0.32F, 0.22F);

                tBladeX = Mth.lerp(recover, +0.52F + tipLag * 0.35F, 0.04F);
                tBladeZ = Mth.lerp(recover, tipLag * 0.18F, 0.0F);
                tScabX = Mth.lerp(recover, -0.32F, 0.0F);

                if (!mounted) {
                    tRLegX = Mth.lerp(recover, -0.32F, 0.0F);
                    tLLegX = Mth.lerp(recover, +0.38F, 0.0F);
                    tRLegZ = Mth.lerp(recover, -0.18F, -0.05F);
                    tLLegZ = Mth.lerp(recover, +0.18F, +0.05F);
                }
                bodyStiff = 26.0F;
                armStiff = 34.0F;
                bladeStiff = 36.0F;
            }
            default -> {}
        }

        // Flowing 3-segment mint-cyan Kabuto ribbon (#88D9C8) & dark hair bundle with wave lag + attack gust!
        float gust = 0.32F + 0.55F * speed
                + (p3 ? 0.25F : 0.0F)
                + (skill == WezaemonBossEntity.SKILL_TENSEI_CHARGE ? 0.85F : 0.0F)
                + (skill == WezaemonBossEntity.SKILL_TENSEI_SLASH
                        || skill == WezaemonBossEntity.SKILL_RAIUN
                        || skill == WezaemonBossEntity.SKILL_KAITEN
                        || skill == WezaemonBossEntity.SKILL_SEITEN_COUNTER ? 0.98F : 0.0F);
        float wFreq = p3 ? 6.6F : 5.2F;
        float tRib1X = -0.10F - 0.18F * gust + Mth.sin(timeSec * wFreq * 0.85F) * 0.08F * gust;
        float tRib1Y = Mth.sin(timeSec * wFreq) * 0.22F * gust - tTorsoY * 0.25F;
        float tRib2X = -0.06F - 0.12F * gust + Mth.sin(timeSec * wFreq * 0.85F - 0.85F) * 0.12F * gust;
        float tRib2Y = Mth.sin(timeSec * wFreq - 0.85F) * 0.34F * gust - tTorsoY * 0.18F;
        float tRib3X = -0.04F - 0.08F * gust + Mth.sin(timeSec * wFreq * 0.85F - 1.70F) * 0.16F * gust;
        float tRib3Y = Mth.sin(timeSec * wFreq - 1.70F) * 0.46F * gust;
        float tHairX = -0.10F * gust + Mth.sin(timeSec * (wFreq - 0.8F)) * 0.07F * gust;
        float tHairY = Mth.sin(timeSec * (wFreq - 0.4F) - 0.45F) * 0.14F * gust - tTorsoY * 0.16F;

        // Exponentially damp every channel independently of FPS (snap cleanly on frame 0)
        if (!pose.initialized) {
            pose.initialized = true;
            pose.pelvisY = tPelvisY; pose.pelvisX = tPelvisX; pose.pelvisYRot = tPelvisYRot; pose.pelvisZ = tPelvisZ;
            pose.torsoX = tTorsoX; pose.torsoY = tTorsoY; pose.torsoZ = tTorsoZ;
            pose.headX = tHeadX; pose.headY = tHeadY; pose.headZ = tHeadZ;
            pose.hairX = tHairX; pose.hairY = tHairY;
            pose.rib1X = tRib1X; pose.rib1Y = tRib1Y; pose.rib2X = tRib2X; pose.rib2Y = tRib2Y; pose.rib3X = tRib3X; pose.rib3Y = tRib3Y;
            pose.scabX = tScabX; pose.scabY = tScabY; pose.scabZ = tScabZ;
            pose.rArmX = tRArmX; pose.rArmY = tRArmY; pose.rArmZ = tRArmZ;
            pose.rForeX = tRForeX; pose.rForeY = tRForeY; pose.rForeZ = tRForeZ;
            pose.lArmX = tLArmX; pose.lArmY = tLArmY; pose.lArmZ = tLArmZ;
            pose.lForeX = tLForeX; pose.lForeY = tLForeY; pose.lForeZ = tLForeZ;
            pose.bladeX = tBladeX; pose.bladeY = tBladeY; pose.bladeZ = tBladeZ;
            pose.rLegX = tRLegX; pose.rLegY = tRLegY; pose.rLegZ = tRLegZ;
            pose.lLegX = tLLegX; pose.lLegY = tLLegY; pose.lLegZ = tLLegZ;
        } else {
            pose.pelvisY = SmoothAnimMath.expDamp(pose.pelvisY, tPelvisY, bodyStiff, dt);
            pose.pelvisX = SmoothAnimMath.expDamp(pose.pelvisX, tPelvisX, bodyStiff, dt);
            pose.pelvisYRot = SmoothAnimMath.expDamp(pose.pelvisYRot, tPelvisYRot, bodyStiff, dt);
            pose.pelvisZ = SmoothAnimMath.expDamp(pose.pelvisZ, tPelvisZ, bodyStiff, dt);

            pose.torsoX = SmoothAnimMath.expDamp(pose.torsoX, tTorsoX, bodyStiff, dt);
            pose.torsoY = SmoothAnimMath.expDamp(pose.torsoY, tTorsoY, bodyStiff, dt);
            pose.torsoZ = SmoothAnimMath.expDamp(pose.torsoZ, tTorsoZ, bodyStiff, dt);

            pose.headX = SmoothAnimMath.expDamp(pose.headX, tHeadX, 14.0F, dt);
            pose.headY = SmoothAnimMath.expDamp(pose.headY, tHeadY, 14.0F, dt);
            pose.headZ = SmoothAnimMath.expDamp(pose.headZ, tHeadZ, 12.0F, dt);

            pose.hairX = SmoothAnimMath.expDamp(pose.hairX, tHairX, 9.0F, dt);
            pose.hairY = SmoothAnimMath.expDamp(pose.hairY, tHairY, 9.0F, dt);
            pose.rib1X = SmoothAnimMath.expDamp(pose.rib1X, tRib1X, 10.0F, dt);
            pose.rib1Y = SmoothAnimMath.expDamp(pose.rib1Y, tRib1Y, 10.0F, dt);
            pose.rib2X = SmoothAnimMath.expDamp(pose.rib2X, tRib2X, 8.5F, dt);
            pose.rib2Y = SmoothAnimMath.expDamp(pose.rib2Y, tRib2Y, 8.5F, dt);
            pose.rib3X = SmoothAnimMath.expDamp(pose.rib3X, tRib3X, 7.2F, dt);
            pose.rib3Y = SmoothAnimMath.expDamp(pose.rib3Y, tRib3Y, 7.2F, dt);

            pose.scabX = SmoothAnimMath.expDamp(pose.scabX, tScabX, 10.0F, dt);
            pose.scabY = SmoothAnimMath.expDamp(pose.scabY, tScabY, 10.0F, dt);
            pose.scabZ = SmoothAnimMath.expDamp(pose.scabZ, tScabZ, 10.0F, dt);

            pose.rArmX = SmoothAnimMath.expDamp(pose.rArmX, tRArmX, armStiff, dt);
            pose.rArmY = SmoothAnimMath.expDamp(pose.rArmY, tRArmY, armStiff, dt);
            pose.rArmZ = SmoothAnimMath.expDamp(pose.rArmZ, tRArmZ, armStiff, dt);
            pose.rForeX = SmoothAnimMath.expDamp(pose.rForeX, tRForeX, armStiff, dt);
            pose.rForeY = SmoothAnimMath.expDamp(pose.rForeY, tRForeY, armStiff, dt);
            pose.rForeZ = SmoothAnimMath.expDamp(pose.rForeZ, tRForeZ, armStiff, dt);

            pose.lArmX = SmoothAnimMath.expDamp(pose.lArmX, tLArmX, armStiff, dt);
            pose.lArmY = SmoothAnimMath.expDamp(pose.lArmY, tLArmY, armStiff, dt);
            pose.lArmZ = SmoothAnimMath.expDamp(pose.lArmZ, tLArmZ, armStiff, dt);
            pose.lForeX = SmoothAnimMath.expDamp(pose.lForeX, tLForeX, armStiff, dt);
            pose.lForeY = SmoothAnimMath.expDamp(pose.lForeY, tLForeY, armStiff, dt);
            pose.lForeZ = SmoothAnimMath.expDamp(pose.lForeZ, tLForeZ, armStiff, dt);

            pose.bladeX = SmoothAnimMath.expDamp(pose.bladeX, tBladeX, bladeStiff, dt);
            pose.bladeY = SmoothAnimMath.expDamp(pose.bladeY, tBladeY, bladeStiff, dt);
            pose.bladeZ = SmoothAnimMath.expDamp(pose.bladeZ, tBladeZ, bladeStiff, dt);

            pose.rLegX = SmoothAnimMath.expDamp(pose.rLegX, tRLegX, 15.0F, dt);
            pose.rLegY = SmoothAnimMath.expDamp(pose.rLegY, tRLegY, 14.0F, dt);
            pose.rLegZ = SmoothAnimMath.expDamp(pose.rLegZ, tRLegZ, 14.0F, dt);
            pose.lLegX = SmoothAnimMath.expDamp(pose.lLegX, tLLegX, 15.0F, dt);
            pose.lLegY = SmoothAnimMath.expDamp(pose.lLegY, tLLegY, 14.0F, dt);
            pose.lLegZ = SmoothAnimMath.expDamp(pose.lLegZ, tLLegZ, 14.0F, dt);
        }

        // Apply smoothed transforms to all bones
        GeoBone pelvis = getAnimationProcessor().getBone("pelvis");
        GeoBone torso = getAnimationProcessor().getBone("torso");
        GeoBone head = getAnimationProcessor().getBone("head");
        GeoBone hairBack = getAnimationProcessor().getBone("hair_back");
        GeoBone hipScabbard = getAnimationProcessor().getBone("hip_scabbard");
        GeoBone rArm = getAnimationProcessor().getBone("right_arm");
        GeoBone lArm = getAnimationProcessor().getBone("left_arm");
        GeoBone rForearm = getAnimationProcessor().getBone("right_forearm");
        GeoBone lForearm = getAnimationProcessor().getBone("left_forearm");
        GeoBone rLeg = getAnimationProcessor().getBone("right_leg");
        GeoBone lLeg = getAnimationProcessor().getBone("left_leg");
        GeoBone blade = getAnimationProcessor().getBone("mumei_blade");
        GeoBone rib1 = getAnimationProcessor().getBone("ribbon_1");
        GeoBone rib2 = getAnimationProcessor().getBone("ribbon_2");
        GeoBone rib3 = getAnimationProcessor().getBone("ribbon_3");

        if (pelvis != null) {
            pelvis.setPosY(pose.pelvisY);
            pelvis.setRotX(pose.pelvisX);
            pelvis.setRotY(pose.pelvisYRot);
            pelvis.setRotZ(pose.pelvisZ);
        }
        if (torso != null) { torso.setRotX(pose.torsoX); torso.setRotY(pose.torsoY); torso.setRotZ(pose.torsoZ); }
        if (head != null)  { head.setRotX(pose.headX); head.setRotY(pose.headY); head.setRotZ(pose.headZ); }
        if (hairBack != null) { hairBack.setRotX(pose.hairX); hairBack.setRotY(pose.hairY); }
        if (rib1 != null) { rib1.setRotX(pose.rib1X); rib1.setRotY(pose.rib1Y); }
        if (rib2 != null) { rib2.setRotX(pose.rib2X); rib2.setRotY(pose.rib2Y); }
        if (rib3 != null) { rib3.setRotX(pose.rib3X); rib3.setRotY(pose.rib3Y); }
        if (hipScabbard != null) { hipScabbard.setRotX(pose.scabX); hipScabbard.setRotY(pose.scabY); hipScabbard.setRotZ(pose.scabZ); }
        if (rArm != null) { rArm.setRotX(pose.rArmX); rArm.setRotY(pose.rArmY); rArm.setRotZ(pose.rArmZ); }
        if (lArm != null) { lArm.setRotX(pose.lArmX); lArm.setRotY(pose.lArmY); lArm.setRotZ(pose.lArmZ); }
        if (rForearm != null) { rForearm.setRotX(pose.rForeX); rForearm.setRotY(pose.rForeY); rForearm.setRotZ(pose.rForeZ); }
        if (lForearm != null) { lForearm.setRotX(pose.lForeX); lForearm.setRotY(pose.lForeY); lForearm.setRotZ(pose.lForeZ); }
        if (blade != null) { blade.setRotX(pose.bladeX); blade.setRotY(pose.bladeY); blade.setRotZ(pose.bladeZ); }
        if (rLeg != null) { rLeg.setRotX(pose.rLegX); rLeg.setRotY(pose.rLegY); rLeg.setRotZ(pose.rLegZ); }
        if (lLeg != null) { lLeg.setRotX(pose.lLegX); lLeg.setRotY(pose.lLegY); lLeg.setRotZ(pose.lLegZ); }
    }
}
