package com.abyssalrpg.client.model;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.entity.mythic.KirinGolemEntity;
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
 * Ultra-Smooth 60–144 FPS Dual-Form Procedural GeoModel for **Kirin (Divine-Era Golem)**:
 * - Uses FPS-independent `SmoothAnimMath.expDamp` + continuous gait phase integration (`dtSec`) across
 *   both canon forms (`kirin_steed`, `kirin_mecha`) with clean reset on form swap!
 * - **Warhorse (`kirin_steed`):** Natural 4-beat gallop stride, elastic body heave, rearing rodeo buck,
 *   coupled neck/head look-tracking, and 2-axis cable tail inertia.
 * - **Bipedal Mecha (`kirin_mecha`):** Heavyweight pelvic weight-shift stride, articulating shoulder laser
 *   cannons (`cannon_left`, `cannon_right`) with lock-on & recoil, 4-stage `animeSlashCurve` + `animeBladeTipLag`
 *   colossal Mumei sweeps, jet-assisted slams, and live cockpit pilot choreography (`pilot_*` bones)!
 */
public final class KirinGolemGeoModel extends GeoModel<KirinGolemEntity> {
    private static final ResourceLocation MODEL_STEED   = AbyssalRpgMod.id("geo/entity/kirin_steed.geo.json");
    private static final ResourceLocation MODEL_MECHA   = AbyssalRpgMod.id("geo/entity/kirin_mecha.geo.json");

    private static final ResourceLocation ANIM_STEED    = AbyssalRpgMod.id("animations/entity/kirin_steed.animation.json");
    private static final ResourceLocation ANIM_MECHA    = AbyssalRpgMod.id("animations/entity/kirin_mecha.animation.json");

    private static final ResourceLocation TEXTURE_STEED = AbyssalRpgMod.id("textures/entity/kirin_steed.png");
    private static final ResourceLocation TEXTURE_GOLEM = AbyssalRpgMod.id("textures/entity/kirin_golem.png");

    private final Map<KirinGolemEntity, SmoothPose> poses = new WeakHashMap<>();

    private static final class SmoothPose {
        boolean initialized;
        WezaemonState lastState;
        float smoothSpeed;
        float gaitPhase;

        // Warhorse quadruped chassis
        float bodyY, bodyX, bodyZ;
        float legFL, legFR, legBL, legBR;
        float neckX, neckY, headX, headY;
        float tail1X, tail1Y, tail2X, tail2Y;

        // Bipedal Mecha & Cockpit Pilot
        float mPelvisY, mPelvisX, mPelvisYRot, mPelvisZ;
        float mTorsoX, mTorsoY, mTorsoZ;
        float mLegR, mLegL;
        float mRArmX, mRArmY, mRArmZ, mMumeiX, mMumeiZ;
        float mLArmX, mLArmY, mLArmZ;
        float mCannonRX, mCannonLX, mCannonRY, mCannonLY;
        float pTorsoX, pTorsoY, pHeadX, pHeadY, pHairY;
        float pRArmX, pRArmY, pRForeX, pLArmX, pLArmY, pLForeX;
    }

    @Override
    public ResourceLocation getModelResource(KirinGolemEntity animatable, GeoRenderer<KirinGolemEntity> renderer) {
        return resolveModel(animatable);
    }

    @Override
    @Deprecated
    public ResourceLocation getModelResource(KirinGolemEntity animatable) {
        return resolveModel(animatable);
    }

    private static ResourceLocation resolveModel(KirinGolemEntity entity) {
        return entity.getWezaemonState() == WezaemonState.PHASE2B_BIPEDAL_MECHA ? MODEL_MECHA : MODEL_STEED;
    }

    @Override
    public ResourceLocation getTextureResource(KirinGolemEntity animatable, GeoRenderer<KirinGolemEntity> renderer) {
        return animatable.getWezaemonState() == WezaemonState.PHASE2B_BIPEDAL_MECHA ? TEXTURE_GOLEM : TEXTURE_STEED;
    }

    @Override
    @Deprecated
    public ResourceLocation getTextureResource(KirinGolemEntity animatable) {
        return animatable.getWezaemonState() == WezaemonState.PHASE2B_BIPEDAL_MECHA ? TEXTURE_GOLEM : TEXTURE_STEED;
    }

    @Override
    public ResourceLocation getAnimationResource(KirinGolemEntity animatable) {
        return animatable.getWezaemonState() == WezaemonState.PHASE2B_BIPEDAL_MECHA ? ANIM_MECHA : ANIM_STEED;
    }

    @Override
    public void setCustomAnimations(KirinGolemEntity entity, long instanceId, AnimationState<KirinGolemEntity> state) {
        super.setCustomAnimations(entity, instanceId, state);
        float pt = state.getPartialTick();
        float dt = entity.consumeClientAnimDtSec(pt);
        float tSec = (float) (SmoothAnimMath.exactTime(entity.tickCount, pt) * 0.05);

        SmoothPose pose = this.poses.computeIfAbsent(entity, k -> new SmoothPose());
        WezaemonState bossState = entity.getWezaemonState();
        if (pose.lastState != bossState) {
            pose.lastState = bossState;
            pose.initialized = false; // Snap cleanly onto the freshly swapped GeoModel skeleton!
        }

        // Smooth locomotion speed from both vanilla walkAnimation & horizontal motion
        float walkSpd = Mth.clamp(entity.walkAnimation.speed(pt) * 1.45F, 0.0F, 1.0F);
        float velSpd = Mth.clamp((float) entity.getDeltaMovement().horizontalDistance() * 4.2F, 0.0F, 1.0F);
        float rawSpeed = Math.max(walkSpd, velSpd);
        pose.smoothSpeed = pose.initialized
                ? SmoothAnimMath.expDamp(pose.smoothSpeed, rawSpeed, 9.5F, dt)
                : rawSpeed;
        float speed = pose.smoothSpeed;

        int act = entity.getActionState();
        float actT = entity.getActionTick() + pt;

        EntityModelData modelData = state.getData(DataTickets.ENTITY_MODEL_DATA);
        float headTrackW = entity.stepClientHeadTrackWeight(
                act == KirinGolemEntity.ACT_BUCK_RODEO || act == KirinGolemEntity.ACT_MECHA_SLASH, dt);
        float lookYawRad = modelData != null
                ? Mth.clamp(modelData.netHeadYaw(), -45.0F, 45.0F) * Mth.DEG_TO_RAD * headTrackW
                : 0.0F;
        float lookPitchRad = modelData != null
                ? Mth.clamp(modelData.headPitch(), -22.0F, 24.0F) * Mth.DEG_TO_RAD * headTrackW
                : 0.0F;

        if (bossState == WezaemonState.PHASE2B_BIPEDAL_MECHA) {
            animateMecha(pose, dt, tSec, speed, act, actT, lookYawRad, lookPitchRad);
        } else {
            animateWarhorse(pose, dt, tSec, speed, act, actT, lookYawRad, lookPitchRad);
        }
        pose.initialized = true;
    }

    private void animateWarhorse(SmoothPose pose, float dt, float tSec, float speed, int act, float actT,
                                 float lookYawRad, float lookPitchRad) {
        // Continuous 4-beat gallop phase integration (never jumps when changing speed!)
        float gallopRate = 10.6F * (0.30F + 0.70F * speed);
        pose.gaitPhase += dt * gallopRate;
        if (pose.gaitPhase > Mth.TWO_PI * 128.0F) pose.gaitPhase -= Mth.TWO_PI * 128.0F;

        float breath = Mth.sin(tSec * 2.6F);
        // Authentic staggered 4-beat equine gallop (front pair slightly offset, hind pair opposing!)
        float tFL = Mth.sin(pose.gaitPhase) * 0.68F * speed;
        float tFR = Mth.sin(pose.gaitPhase + 0.58F) * 0.68F * speed;
        float tBL = Mth.sin(pose.gaitPhase + Mth.PI) * 0.64F * speed;
        float tBR = Mth.sin(pose.gaitPhase + Mth.PI + 0.58F) * 0.64F * speed;

        float tBodyY = Math.abs(Mth.cos(pose.gaitPhase)) * 1.15F * speed + breath * 0.16F;
        float tBodyX = Mth.sin(pose.gaitPhase - 0.35F) * 0.085F * speed;
        float tBodyZ = Mth.cos(pose.gaitPhase) * 0.035F * speed;

        float tNeckX = -0.05F + Mth.sin(pose.gaitPhase - 0.70F) * 0.10F * speed + breath * 0.035F + lookPitchRad * 0.35F;
        float tNeckY = lookYawRad * 0.52F;
        float tHeadX = -tNeckX * 0.45F + lookPitchRad * 0.55F;
        float tHeadY = lookYawRad * 0.48F;

        float tailAmp = 0.20F + 0.28F * speed;
        float tTail1X = -0.10F - 0.26F * speed + Mth.sin(pose.gaitPhase - 0.8F) * 0.12F * speed;
        float tTail1Y = Mth.sin(tSec * 4.4F) * tailAmp;
        float tTail2X = -0.08F - 0.18F * speed + Mth.sin(pose.gaitPhase - 1.6F) * 0.16F * speed;
        float tTail2Y = Mth.sin(tSec * 4.4F - 0.95F) * (tailAmp * 1.45F);

        float bodyStiff = 12.0F;
        float legStiff = 16.0F;

        // Action overlays (smooth envelopes — zero frame snaps!)
        if (act == KirinGolemEntity.ACT_BUCK_RODEO) {
            float p = Mth.clamp(actT / 18.0F, 0.0F, 1.0F);
            float rear = SmoothAnimMath.lerp3(0.0F, 1.0F, 0.0F, p, 0.42F);
            float kick = Mth.sin(p * Mth.TWO_PI);
            tBodyY += rear * 2.4F;
            tBodyX = +0.36F * rear - 0.14F * kick;
            tBodyZ = Mth.sin(p * Mth.TWO_PI * 1.5F) * 0.16F * rear;
            tFL = -0.95F * rear + kick * 0.35F;
            tFR = -0.78F * rear - kick * 0.35F;
            tBL = +0.42F * rear;
            tBR = +0.48F * rear;
            tNeckX += 0.28F * rear;
            tTail1X -= 0.42F * rear;
            bodyStiff = 18.0F;
            legStiff = 20.0F;
        } else if (act == KirinGolemEntity.ACT_MISSILE_BARRAGE) {
            float p = Mth.clamp(actT / 24.0F, 0.0F, 1.0F);
            float brace = SmoothAnimMath.envelope(p, 0.20F, 0.72F);
            tBodyY -= 1.05F * brace;
            tBodyX = -0.10F * brace;
            tNeckX = +0.22F * brace + breath * 0.02F;
            tHeadX = -0.16F * brace;
            bodyStiff = 14.0F;
        } else if (act == KirinGolemEntity.ACT_LASER_SWEEP) {
            float p = Mth.clamp(actT / 26.0F, 0.0F, 1.0F);
            float sweepEnv = SmoothAnimMath.envelope(p, 0.18F, 0.78F);
            float sweepYaw = Mth.lerp(SmoothAnimMath.easeInOutCubic(p), -0.45F, +0.45F) * sweepEnv;
            tNeckY += sweepYaw * 0.65F;
            tHeadY += sweepYaw * 0.55F;
            tBodyX = -0.06F * sweepEnv;
            bodyStiff = 15.0F;
        }

        // Exponentially damp quadruped channels
        if (!pose.initialized) {
            pose.bodyY = tBodyY; pose.bodyX = tBodyX; pose.bodyZ = tBodyZ;
            pose.legFL = tFL; pose.legFR = tFR; pose.legBL = tBL; pose.legBR = tBR;
            pose.neckX = tNeckX; pose.neckY = tNeckY; pose.headX = tHeadX; pose.headY = tHeadY;
            pose.tail1X = tTail1X; pose.tail1Y = tTail1Y; pose.tail2X = tTail2X; pose.tail2Y = tTail2Y;
        } else {
            pose.bodyY = SmoothAnimMath.expDamp(pose.bodyY, tBodyY, bodyStiff, dt);
            pose.bodyX = SmoothAnimMath.expDamp(pose.bodyX, tBodyX, bodyStiff, dt);
            pose.bodyZ = SmoothAnimMath.expDamp(pose.bodyZ, tBodyZ, bodyStiff, dt);
            pose.legFL = SmoothAnimMath.expDamp(pose.legFL, tFL, legStiff, dt);
            pose.legFR = SmoothAnimMath.expDamp(pose.legFR, tFR, legStiff, dt);
            pose.legBL = SmoothAnimMath.expDamp(pose.legBL, tBL, legStiff, dt);
            pose.legBR = SmoothAnimMath.expDamp(pose.legBR, tBR, legStiff, dt);
            pose.neckX = SmoothAnimMath.expDamp(pose.neckX, tNeckX, 13.0F, dt);
            pose.neckY = SmoothAnimMath.expDamp(pose.neckY, tNeckY, 13.0F, dt);
            pose.headX = SmoothAnimMath.expDamp(pose.headX, tHeadX, 15.0F, dt);
            pose.headY = SmoothAnimMath.expDamp(pose.headY, tHeadY, 15.0F, dt);
            pose.tail1X = SmoothAnimMath.expDamp(pose.tail1X, tTail1X, 9.0F, dt);
            pose.tail1Y = SmoothAnimMath.expDamp(pose.tail1Y, tTail1Y, 9.0F, dt);
            pose.tail2X = SmoothAnimMath.expDamp(pose.tail2X, tTail2X, 7.5F, dt);
            pose.tail2Y = SmoothAnimMath.expDamp(pose.tail2Y, tTail2Y, 7.5F, dt);
        }

        GeoBone body = getAnimationProcessor().getBone("body");
        GeoBone fl = getAnimationProcessor().getBone("leg_fl");
        GeoBone fr = getAnimationProcessor().getBone("leg_fr");
        GeoBone bl = getAnimationProcessor().getBone("leg_bl");
        GeoBone br = getAnimationProcessor().getBone("leg_br");
        GeoBone tail1 = getAnimationProcessor().getBone("tail_1");
        GeoBone tail2 = getAnimationProcessor().getBone("tail_2");

        if (body != null) { body.setPosY(pose.bodyY); body.setRotX(pose.bodyX); body.setRotZ(pose.bodyZ); }
        if (fl != null) fl.setRotX(pose.legFL);
        if (fr != null) fr.setRotX(pose.legFR);
        if (bl != null) bl.setRotX(pose.legBL);
        if (br != null) br.setRotX(pose.legBR);
        if (tail1 != null) { tail1.setRotX(pose.tail1X); tail1.setRotY(pose.tail1Y); }
        if (tail2 != null) { tail2.setRotX(pose.tail2X); tail2.setRotY(pose.tail2Y); }

        GeoBone neck = getAnimationProcessor().getBone("neck");
        GeoBone head = getAnimationProcessor().getBone("head");
        if (neck != null) { neck.setRotX(pose.neckX); neck.setRotY(pose.neckY); }
        if (head != null) { head.setRotX(pose.headX); head.setRotY(pose.headY); }
    }

    private void animateMecha(SmoothPose pose, float dt, float tSec, float speed, int act, float actT,
                              float lookYawRad, float lookPitchRad) {
        // Heavyweight mechanical bipedal stride
        float strideRate = 5.4F * (0.35F + 0.65F * speed);
        pose.gaitPhase += dt * strideRate;
        if (pose.gaitPhase > Mth.TWO_PI * 128.0F) pose.gaitPhase -= Mth.TWO_PI * 128.0F;

        float breath = Mth.sin(tSec * 2.0F);
        float stride = Mth.sin(pose.gaitPhase) * speed;
        float stompLift = Math.abs(Mth.cos(pose.gaitPhase)) * speed;

        // Heavy pelvis shift, roll & mechanical stomp bob
        float tPelvisY = -0.35F * speed + stompLift * 0.95F + breath * 0.18F;
        float tPelvisX = -0.06F * speed;
        float tPelvisYRot = stride * 0.14F;
        float tPelvisZ = -stride * 0.065F;

        float tLegR = stride * 0.48F;
        float tLegL = -stride * 0.48F;

        float tTorsoX = -0.05F * speed + breath * 0.025F;
        float tTorsoY = -tPelvisYRot * 0.55F + lookYawRad * 0.25F;
        float tTorsoZ = -tPelvisZ * 0.55F;

        float tRArmX = 0.26F - stride * 0.18F + breath * 0.03F;
        float tRArmY = -0.14F;
        float tRArmZ = -0.10F;
        float tMumeiX = 0.04F;
        float tMumeiZ = 0.0F;

        float tLArmX = 0.22F + stride * 0.22F - breath * 0.03F;
        float tLArmY = +0.12F;
        float tLArmZ = +0.12F;

        // Shoulder laser cannons idle posture (slightly tucked, humming gently)
        float tCanRX = -0.12F + breath * 0.03F;
        float tCanLX = -0.12F + breath * 0.03F;
        float tCanRY = lookYawRad * 0.35F;
        float tCanLY = lookYawRad * 0.35F;

        // Live cockpit pilot Wezaemon seated inside open chest cockpit!
        float tPTorsoX = breath * 0.03F - tTorsoX * 0.3F;
        float tPTorsoY = lookYawRad * 0.28F;
        float tPHeadX = lookPitchRad * 0.60F;
        float tPHeadY = lookYawRad * 0.65F;
        float tPHairY = Mth.sin(tSec * 4.5F) * 0.14F;
        float tPRArmX = 0.48F + breath * 0.05F;
        float tPRArmY = -0.16F;
        float tPRForeX = 0.28F;
        float tPLArmX = 0.36F - breath * 0.04F;
        float tPLArmY = +0.18F;
        float tPLForeX = 0.38F;

        float bodyStiff = 10.0F;
        float armStiff = 12.0F;
        float cannonStiff = 14.0F;

        if (act == KirinGolemEntity.ACT_MECHA_SLASH) {
            // Colossal Mecha Mumei Sweep: 4-stage anime wind-up -> massive horizontal cleave -> blade tip lag!
            float p = Mth.clamp(actT / 24.0F, 0.0F, 1.0F);
            float slash = SmoothAnimMath.animeSlashCurve(p);
            float tipLag = SmoothAnimMath.animeBladeTipLag(p);
            float env = SmoothAnimMath.envelope(p, 0.14F, 0.80F);

            tPelvisY = -1.25F * env;
            tPelvisYRot = Mth.lerp(slash, -0.42F, +0.46F);
            tTorsoX = -0.18F * env;
            tTorsoY = Mth.lerp(slash, -0.58F, +0.66F);
            tTorsoZ = Mth.lerp(slash, -0.10F, +0.12F) * env;

            tRArmX = Mth.lerp(slash, 0.72F, 1.32F);
            tRArmY = Mth.lerp(slash, -1.42F, +1.52F);
            tRArmZ = Mth.lerp(slash, -0.38F, +0.22F);
            tMumeiX = tipLag * 0.22F;
            tMumeiZ = 0.55F * env + tipLag * 0.28F;

            tLArmX = Mth.lerp(slash, 0.65F, -0.35F);
            tLArmZ = 0.42F * env;

            // Pilot synchronizes samurai command swing inside the open chest cockpit!
            tPTorsoY = Mth.lerp(slash, -0.35F, +0.42F);
            tPRArmX = Mth.lerp(slash, 0.68F, 1.15F);
            tPRArmY = Mth.lerp(slash, -0.55F, +0.65F);
            tPLArmX = 0.55F;

            bodyStiff = 16.0F;
            armStiff = 24.0F;
        } else if (act == KirinGolemEntity.ACT_MECHA_TRIPLE) {
            // Continuous 3-Cannon Alternating Barrage (34t): lock-on deployment + alternating left/right recoil!
            float p = Mth.clamp(actT / 34.0F, 0.0F, 1.0F);
            float deploy = SmoothAnimMath.easeOutBack(Mth.clamp(p / 0.24F, 0.0F, 1.0F));
            float env = SmoothAnimMath.envelope(p, 0.12F, 0.84F);
            float recoilR = (p >= 0.16F && p <= 0.86F) ? Mth.sin((p - 0.16F) * 34.0F) * 0.10F : 0.0F;
            float recoilL = (p >= 0.16F && p <= 0.86F) ? Mth.sin((p - 0.16F) * 34.0F + Mth.PI) * 0.10F : 0.0F;

            tPelvisY = -1.10F * env;
            tTorsoX = +0.12F * env - (recoilR + recoilL) * 0.25F;
            tRArmX = Mth.lerp(env, tRArmX, 0.68F);
            tRArmZ = -0.32F * env;
            tLArmX = Mth.lerp(env, tLArmX, 1.08F);
            tLArmZ = +0.36F * env;

            // Cannons elevate sharply to lock onto target and alternate firing recoil!
            tCanRX = Mth.lerp(env, tCanRX, +0.52F * deploy - recoilR);
            tCanLX = Mth.lerp(env, tCanLX, +0.52F * deploy - recoilL);
            tCanRY = lookYawRad * 0.65F;
            tCanLY = lookYawRad * 0.65F;

            // Pilot raises left command arm while steadying Mumei
            tPTorsoX = -0.10F * env;
            tPLArmX = Mth.lerp(env, tPLArmX, 1.18F);
            tPRArmX = Mth.lerp(env, tPRArmX, 0.72F);

            bodyStiff = 14.0F;
            armStiff = 16.0F;
            cannonStiff = 26.0F;
        } else if (act == KirinGolemEntity.ACT_MECHA_JET_SLAM) {
            // Jet-Assisted Ground Slam (34t): crouch ignition -> airborne overhead raise -> seismic crater slam!
            float p = Mth.clamp(actT / 34.0F, 0.0F, 1.0F);
            float launchW = SmoothAnimMath.smootherstep(Mth.clamp(p / 0.30F, 0.0F, 1.0F));
            float slamW = SmoothAnimMath.easeInOutCubic(Mth.clamp((p - 0.48F) / 0.22F, 0.0F, 1.0F));
            float recoverW = SmoothAnimMath.smootherstep(Mth.clamp((p - 0.76F) / 0.24F, 0.0F, 1.0F));

            tPelvisY = Mth.lerp(recoverW, Mth.lerp(slamW, +1.85F * launchW, -2.65F), 0.0F);
            tTorsoX = Mth.lerp(recoverW, Mth.lerp(slamW, +0.26F * launchW, -0.44F), -0.04F);
            tLegR = Mth.lerp(recoverW, Mth.lerp(slamW, -0.42F * launchW, -0.25F), tLegR);
            tLegL = Mth.lerp(recoverW, Mth.lerp(slamW, +0.36F * launchW, +0.32F), tLegL);

            tRArmX = Mth.lerp(recoverW, Mth.lerp(slamW, 2.35F * launchW, 0.45F), tRArmX);
            tRArmZ = Mth.lerp(recoverW, Mth.lerp(slamW, -0.42F, -0.18F), tRArmZ);
            tLArmX = Mth.lerp(recoverW, Mth.lerp(slamW, 2.15F * launchW, 0.55F), tLArmX);
            tLArmZ = Mth.lerp(recoverW, Mth.lerp(slamW, +0.42F, +0.22F), tLArmZ);
            tMumeiX = Mth.lerp(recoverW, Mth.lerp(slamW, -0.35F, +0.52F), tMumeiX);

            tCanRX = Mth.lerp(recoverW, +0.38F * launchW, tCanRX);
            tCanLX = Mth.lerp(recoverW, +0.38F * launchW, tCanLX);

            tPTorsoX = Mth.lerp(recoverW, Mth.lerp(slamW, +0.16F, -0.28F), tPTorsoX);
            tPRArmX = Mth.lerp(recoverW, Mth.lerp(slamW, 1.45F, 0.55F), tPRArmX);
            tPLArmX = Mth.lerp(recoverW, Mth.lerp(slamW, 1.35F, 0.50F), tPLArmX);

            bodyStiff = 20.0F;
            armStiff = 26.0F;
            cannonStiff = 20.0F;
        } else if (act == KirinGolemEntity.ACT_MECHA_STAGGER) {
            // Outcome A: 3-second Overheated Electrical Stagger (slumped chassis, drooping arms/cannons, electric tremor!)
            float p = Mth.clamp(actT / (float) KirinGolemEntity.MECHA_STAGGER_TICKS, 0.0F, 1.0F);
            float env = SmoothAnimMath.envelope(p, 0.12F, 0.85F);
            float shock = Mth.sin(tSec * 28.0F) * 0.045F * env;

            tPelvisY = -2.25F * env;
            tTorsoX = -0.36F * env + shock;
            tTorsoZ = shock * 1.4F;
            tRArmX = Mth.lerp(env, tRArmX, -0.25F) + shock;
            tRArmZ = -0.28F * env;
            tLArmX = Mth.lerp(env, tLArmX, -0.20F) - shock;
            tLArmZ = +0.28F * env;
            tMumeiX = 0.35F * env;
            tCanRX = -0.32F * env + shock;
            tCanLX = -0.32F * env - shock;

            tPTorsoX = -0.24F * env;
            tPHeadX = 0.25F * env;

            bodyStiff = 16.0F;
            armStiff = 18.0F;
            cannonStiff = 18.0F;
        }

        // Exponentially damp all Mecha & Cockpit Pilot channels
        if (!pose.initialized) {
            pose.mPelvisY = tPelvisY; pose.mPelvisX = tPelvisX; pose.mPelvisYRot = tPelvisYRot; pose.mPelvisZ = tPelvisZ;
            pose.mTorsoX = tTorsoX; pose.mTorsoY = tTorsoY; pose.mTorsoZ = tTorsoZ;
            pose.mLegR = tLegR; pose.mLegL = tLegL;
            pose.mRArmX = tRArmX; pose.mRArmY = tRArmY; pose.mRArmZ = tRArmZ; pose.mMumeiX = tMumeiX; pose.mMumeiZ = tMumeiZ;
            pose.mLArmX = tLArmX; pose.mLArmY = tLArmY; pose.mLArmZ = tLArmZ;
            pose.mCannonRX = tCanRX; pose.mCannonLX = tCanLX; pose.mCannonRY = tCanRY; pose.mCannonLY = tCanLY;
            pose.pTorsoX = tPTorsoX; pose.pTorsoY = tPTorsoY; pose.pHeadX = tPHeadX; pose.pHeadY = tPHeadY; pose.pHairY = tPHairY;
            pose.pRArmX = tPRArmX; pose.pRArmY = tPRArmY; pose.pRForeX = tPRForeX;
            pose.pLArmX = tPLArmX; pose.pLArmY = tPLArmY; pose.pLForeX = tPLForeX;
        } else {
            pose.mPelvisY = SmoothAnimMath.expDamp(pose.mPelvisY, tPelvisY, bodyStiff, dt);
            pose.mPelvisX = SmoothAnimMath.expDamp(pose.mPelvisX, tPelvisX, bodyStiff, dt);
            pose.mPelvisYRot = SmoothAnimMath.expDamp(pose.mPelvisYRot, tPelvisYRot, bodyStiff, dt);
            pose.mPelvisZ = SmoothAnimMath.expDamp(pose.mPelvisZ, tPelvisZ, bodyStiff, dt);
            pose.mTorsoX = SmoothAnimMath.expDamp(pose.mTorsoX, tTorsoX, bodyStiff, dt);
            pose.mTorsoY = SmoothAnimMath.expDamp(pose.mTorsoY, tTorsoY, bodyStiff, dt);
            pose.mTorsoZ = SmoothAnimMath.expDamp(pose.mTorsoZ, tTorsoZ, bodyStiff, dt);
            pose.mLegR = SmoothAnimMath.expDamp(pose.mLegR, tLegR, 12.0F, dt);
            pose.mLegL = SmoothAnimMath.expDamp(pose.mLegL, tLegL, 12.0F, dt);

            pose.mRArmX = SmoothAnimMath.expDamp(pose.mRArmX, tRArmX, armStiff, dt);
            pose.mRArmY = SmoothAnimMath.expDamp(pose.mRArmY, tRArmY, armStiff, dt);
            pose.mRArmZ = SmoothAnimMath.expDamp(pose.mRArmZ, tRArmZ, armStiff, dt);
            pose.mMumeiX = SmoothAnimMath.expDamp(pose.mMumeiX, tMumeiX, 24.0F, dt);
            pose.mMumeiZ = SmoothAnimMath.expDamp(pose.mMumeiZ, tMumeiZ, 24.0F, dt);
            pose.mLArmX = SmoothAnimMath.expDamp(pose.mLArmX, tLArmX, armStiff, dt);
            pose.mLArmY = SmoothAnimMath.expDamp(pose.mLArmY, tLArmY, armStiff, dt);
            pose.mLArmZ = SmoothAnimMath.expDamp(pose.mLArmZ, tLArmZ, armStiff, dt);

            pose.mCannonRX = SmoothAnimMath.expDamp(pose.mCannonRX, tCanRX, cannonStiff, dt);
            pose.mCannonLX = SmoothAnimMath.expDamp(pose.mCannonLX, tCanLX, cannonStiff, dt);
            pose.mCannonRY = SmoothAnimMath.expDamp(pose.mCannonRY, tCanRY, cannonStiff, dt);
            pose.mCannonLY = SmoothAnimMath.expDamp(pose.mCannonLY, tCanLY, cannonStiff, dt);

            pose.pTorsoX = SmoothAnimMath.expDamp(pose.pTorsoX, tPTorsoX, 12.0F, dt);
            pose.pTorsoY = SmoothAnimMath.expDamp(pose.pTorsoY, tPTorsoY, 12.0F, dt);
            pose.pHeadX = SmoothAnimMath.expDamp(pose.pHeadX, tPHeadX, 14.0F, dt);
            pose.pHeadY = SmoothAnimMath.expDamp(pose.pHeadY, tPHeadY, 14.0F, dt);
            pose.pHairY = SmoothAnimMath.expDamp(pose.pHairY, tPHairY, 9.0F, dt);
            pose.pRArmX = SmoothAnimMath.expDamp(pose.pRArmX, tPRArmX, 14.0F, dt);
            pose.pRArmY = SmoothAnimMath.expDamp(pose.pRArmY, tPRArmY, 14.0F, dt);
            pose.pRForeX = SmoothAnimMath.expDamp(pose.pRForeX, tPRForeX, 14.0F, dt);
            pose.pLArmX = SmoothAnimMath.expDamp(pose.pLArmX, tPLArmX, 14.0F, dt);
            pose.pLArmY = SmoothAnimMath.expDamp(pose.pLArmY, tPLArmY, 14.0F, dt);
            pose.pLForeX = SmoothAnimMath.expDamp(pose.pLForeX, tPLForeX, 14.0F, dt);
        }

        GeoBone pelvis = getAnimationProcessor().getBone("mecha_pelvis");
        GeoBone torso = getAnimationProcessor().getBone("mecha_torso");
        GeoBone legR = getAnimationProcessor().getBone("mecha_leg_r");
        GeoBone legL = getAnimationProcessor().getBone("mecha_leg_l");
        GeoBone armR = getAnimationProcessor().getBone("mecha_right_arm");
        GeoBone mumei = getAnimationProcessor().getBone("mecha_mumei");
        GeoBone armL = getAnimationProcessor().getBone("mecha_left_arm");
        GeoBone canR = getAnimationProcessor().getBone("cannon_right");
        GeoBone canL = getAnimationProcessor().getBone("cannon_left");

        GeoBone pTorso = getAnimationProcessor().getBone("pilot_torso");
        GeoBone pHead = getAnimationProcessor().getBone("pilot_head");
        GeoBone pHair = getAnimationProcessor().getBone("pilot_hair_back");
        GeoBone pArmR = getAnimationProcessor().getBone("pilot_right_arm");
        GeoBone pForeR = getAnimationProcessor().getBone("pilot_right_forearm");
        GeoBone pArmL = getAnimationProcessor().getBone("pilot_left_arm");
        GeoBone pForeL = getAnimationProcessor().getBone("pilot_left_forearm");

        if (pelvis != null) {
            pelvis.setPosY(pose.mPelvisY);
            pelvis.setRotX(pose.mPelvisX);
            pelvis.setRotY(pose.mPelvisYRot);
            pelvis.setRotZ(pose.mPelvisZ);
        }
        if (torso != null) { torso.setRotX(pose.mTorsoX); torso.setRotY(pose.mTorsoY); torso.setRotZ(pose.mTorsoZ); }
        if (legR != null) legR.setRotX(pose.mLegR);
        if (legL != null) legL.setRotX(pose.mLegL);
        if (armR != null) { armR.setRotX(pose.mRArmX); armR.setRotY(pose.mRArmY); armR.setRotZ(pose.mRArmZ); }
        if (mumei != null) { mumei.setRotX(pose.mMumeiX); mumei.setRotZ(pose.mMumeiZ); }
        if (armL != null) { armL.setRotX(pose.mLArmX); armL.setRotY(pose.mLArmY); armL.setRotZ(pose.mLArmZ); }
        if (canR != null) { canR.setRotX(pose.mCannonRX); canR.setRotY(pose.mCannonRY); }
        if (canL != null) { canL.setRotX(pose.mCannonLX); canL.setRotY(pose.mCannonLY); }

        if (pTorso != null) { pTorso.setRotX(pose.pTorsoX); pTorso.setRotY(pose.pTorsoY); }
        if (pHead != null)  { pHead.setRotX(pose.pHeadX); pHead.setRotY(pose.pHeadY); }
        if (pHair != null)  pHair.setRotY(pose.pHairY);
        if (pArmR != null)  { pArmR.setRotX(pose.pRArmX); pArmR.setRotY(pose.pRArmY); }
        if (pForeR != null) pForeR.setRotX(pose.pRForeX);
        if (pArmL != null)  { pArmL.setRotX(pose.pLArmX); pArmL.setRotY(pose.pLArmY); }
        if (pForeL != null) pForeL.setRotX(pose.pLForeX);
    }
}
