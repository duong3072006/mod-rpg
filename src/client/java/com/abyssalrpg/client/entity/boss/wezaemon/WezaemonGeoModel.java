package com.abyssalrpg.client.entity.boss.wezaemon;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.entity.boss.wezaemon.WezaemonBossEntity;
import com.abyssalrpg.util.SmoothAnimMath;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;
import software.bernie.geckolib.renderer.GeoRenderer;

/**
 * 60+ FPS Zero-Allocation Fluid Sakuga Procedural GeckoLib Model for **Wezaemon the Tombguard**:
 * - **42 Actively Articulated Joints**: 34 hierarchically damped body/armor bones (3-segment spine
 *   {@code abdomen -> torso -> chest}, articulated {@code right_clavicle / left_clavicle}, elastic spring-coil
 *   shins with {@code scaleY} compression, articulated hands/fingers/thumbs, flared front/side/back tassets,
 *   trailing scabbard) + 8 fluid nape spirit-ribbon segments!
 * - **4-Tier Kinetic Chain Damping**: Core/Legs lead ({@code 1.15x}) -> Spine/Clavicles flow ({@code 0.92x}) ->
 *   Weapon Limbs whip explosively ({@code 1.28x}) with {@link SmoothAnimMath#animeBladeTipLag} -> Secondary
 *   Armor/Scabbard follow through softly ({@code 0.48x}), eliminating all robotic stiffness.
 * - Verified against GeckoLib 4.8.3 baked bone space ({@code right = +X}, {@code left = -X}, {@code forward = -Z},
 *   {@code back = +Z}, {@code up = +Y}; rotation order {@code R_z * R_y * R_x}):
 *   <ul>
 *     <li>Spine pitch: {@code rotX < 0} leans FORWARD, {@code rotX > 0} arches BACKWARD.</li>
 *     <li>Spine yaw: {@code rotY > 0} turns LEFT (drives right shoulder forward), {@code rotY < 0} turns RIGHT.</li>
 *     <li>Spine roll: {@code rotZ > 0} tilts LEFT, {@code rotZ < 0} tilts RIGHT.</li>
 *     <li>Clavicle right ({@code +X}): {@code rotZ > 0} shrugs UP, {@code rotY > 0} protracts FORWARD.</li>
 *     <li>Clavicle left ({@code -X}): {@code rotZ < 0} shrugs UP, {@code rotY < 0} protracts FORWARD.</li>
 *     <li>Arms hanging {@code -Y}: {@code rotX > 0} swings FORWARD; right {@code rotZ < 0} moves INWARD;
 *         right forearm bent forward {@code rotY > 0} folds INWARD across chest.</li>
 *     <li>Spirit ribbons ({@code +Z}): {@code rotX > 0} drapes smoothly BACKWARD/DOWNWARD.</li>
 *   </ul>
 */
public final class WezaemonGeoModel extends GeoModel<WezaemonBossEntity> {
    private static final ResourceLocation MODEL       = AbyssalRpgMod.id("geo/entity/wezaemon.geo.json");
    private static final ResourceLocation ANIM        = AbyssalRpgMod.id("animations/entity/wezaemon.animation.json");
    private static final ResourceLocation TEX_NORMAL  = AbyssalRpgMod.id("textures/entity/wezaemon.png");
    private static final ResourceLocation TEX_CRACKED = AbyssalRpgMod.id("textures/entity/wezaemon_cracked.png");

    // 34 Articulated Procedural Rig Indices (matches WezaemonBossEntity.RIG_BONE_COUNT = 34)
    private static final int B_PELVIS        = 0;
    private static final int B_ABDOMEN       = 1;
    private static final int B_TORSO         = 2;
    private static final int B_CHEST         = 3;
    private static final int B_NECK          = 4;
    private static final int B_HEAD          = 5;
    private static final int B_R_CLAVICLE    = 6;
    private static final int B_R_ARM         = 7;
    private static final int B_R_FOREARM     = 8;
    private static final int B_R_HAND        = 9;
    private static final int B_R_FINGERS     = 10;
    private static final int B_R_THUMB       = 11;
    private static final int B_L_CLAVICLE    = 12;
    private static final int B_L_ARM         = 13;
    private static final int B_L_FOREARM     = 14;
    private static final int B_L_HAND        = 15;
    private static final int B_L_FINGERS     = 16;
    private static final int B_L_THUMB       = 17;
    private static final int B_TACHI         = 18;
    private static final int B_SCABBARD      = 19;
    private static final int B_R_LEG         = 20;
    private static final int B_R_KNEE        = 21;
    private static final int B_R_COIL        = 22;
    private static final int B_L_LEG         = 23;
    private static final int B_L_KNEE        = 24;
    private static final int B_L_COIL        = 25;
    private static final int B_WAIST_FRONT   = 26;
    private static final int B_WAIST_B1      = 27;
    private static final int B_WAIST_B2      = 28;
    private static final int B_WAIST_B3      = 29;
    private static final int B_WAIST_L       = 30;
    private static final int B_WAIST_R       = 31;
    private static final int B_SODE_R        = 32;
    private static final int B_SODE_L        = 33;

    // 4-Tier Per-Bone Kinetic Damping Multipliers (Core leads -> Spine flows -> Limbs whip -> Armor lags!)
    private static final float TIER_CORE      = 1.15F;
    private static final float TIER_SPINE     = 0.92F;
    private static final float TIER_LIMB      = 1.28F;
    private static final float TIER_SECONDARY = 0.48F;

    private static final String[] BONE_NAMES = {
            "pelvis", "abdomen", "torso", "chest", "neck", "head",
            "right_clavicle", "right_arm", "right_forearm", "right_hand", "right_fingers", "right_thumb",
            "left_clavicle", "left_arm", "left_forearm", "left_hand", "left_fingers", "left_thumb",
            "tachi_blade_bone", "scabbard_bone",
            "right_leg", "right_knee", "right_coil_shin",
            "left_leg", "left_knee", "left_coil_shin",
            "waist_front", "waist_back_1", "waist_back_2", "waist_back_3", "waist_left", "waist_right",
            "sode_pauldron_right", "sode_pauldron_left"
    };

    private static final float[] BONE_TIER_MULT = {
            TIER_CORE, TIER_SPINE, TIER_SPINE, TIER_SPINE, TIER_SPINE, TIER_SPINE,
            TIER_SPINE, TIER_LIMB, TIER_LIMB, TIER_LIMB, TIER_LIMB, TIER_LIMB,
            TIER_SPINE, TIER_LIMB, TIER_LIMB, TIER_LIMB, TIER_LIMB, TIER_LIMB,
            TIER_LIMB, TIER_SECONDARY,
            TIER_CORE, TIER_CORE, TIER_CORE,
            TIER_CORE, TIER_CORE, TIER_CORE,
            TIER_SECONDARY, TIER_SECONDARY, TIER_SECONDARY, TIER_SECONDARY, TIER_SECONDARY, TIER_SECONDARY,
            TIER_SECONDARY, TIER_SECONDARY
    };

    private static final String[] RIBBON_LEFT = {
            "spirit_ribbon_left_1", "spirit_ribbon_left_2", "spirit_ribbon_left_3", "spirit_ribbon_left_4"
    };
    private static final String[] RIBBON_RIGHT = {
            "spirit_ribbon_right_1", "spirit_ribbon_right_2", "spirit_ribbon_right_3", "spirit_ribbon_right_4"
    };

    // Pre-allocated zero-GC scratch arrays
    private final float[] tgtX  = new float[WezaemonBossEntity.RIG_BONE_COUNT];
    private final float[] tgtY  = new float[WezaemonBossEntity.RIG_BONE_COUNT];
    private final float[] tgtZ  = new float[WezaemonBossEntity.RIG_BONE_COUNT];
    private final float[] tgtPX = new float[WezaemonBossEntity.RIG_BONE_COUNT];
    private final float[] tgtPY = new float[WezaemonBossEntity.RIG_BONE_COUNT];
    private final float[] tgtPZ = new float[WezaemonBossEntity.RIG_BONE_COUNT];
    private final float[] tgtSY = new float[WezaemonBossEntity.RIG_BONE_COUNT];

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
        return animatable.isUndeadPhase() ? TEX_CRACKED : TEX_NORMAL;
    }

    @Override
    @Deprecated
    public ResourceLocation getTextureResource(WezaemonBossEntity animatable) {
        return animatable.isUndeadPhase() ? TEX_CRACKED : TEX_NORMAL;
    }

    @Override
    public ResourceLocation getAnimationResource(WezaemonBossEntity animatable) {
        return ANIM;
    }

    private void setTgtDeg(int idx, float rx, float ry, float rz) {
        tgtX[idx] = rx * Mth.DEG_TO_RAD;
        tgtY[idx] = ry * Mth.DEG_TO_RAD;
        tgtZ[idx] = rz * Mth.DEG_TO_RAD;
    }

    private void addTgtDeg(int idx, float rx, float ry, float rz) {
        tgtX[idx] += rx * Mth.DEG_TO_RAD;
        tgtY[idx] += ry * Mth.DEG_TO_RAD;
        tgtZ[idx] += rz * Mth.DEG_TO_RAD;
    }

    private static float easeInExpo(float t) {
        float u = Mth.clamp(t, 0.0F, 1.0F);
        if (u <= 0.0F) return 0.0F;
        if (u >= 1.0F) return 1.0F;
        return (float) Math.pow(2.0, 10.0 * (u - 1.0));
    }

    /**
     * FK-verified Two-Handed Kendo Overhead Grip (`0 = JODAN +135`, `1 = COMPRESS +150`, `2 = MID CLEAVE`, `3 = LOW FINISH`).
     * Guarantees BOTH {@code right_hand} (upper hilt under Tsuba) and {@code left_hand} (lower hilt above pommel)
     * stay locked tightly onto the crimson Tachi handle (`< 0.1 BB` error at keyframes) with the blade dead-center in {@code X = 0}!
     */
    private void applyTwoHandGrip(float phase, float tremorDeg, float overshootDeg) {
        float cShrug, rx, rz, rfx, rfy, lx, lz, lfx, lfy, tx, ty, tz;
        if (phase <= 1.0F) {
            float t = Mth.clamp(phase, 0.0F, 1.0F);
            cShrug = Mth.lerp(t, 15.0F, 18.0F);
            rx  = Mth.lerp(t, 135.0F, 150.0F);
            rz  = 0.0F;
            rfx = Mth.lerp(t, 20.0F, 50.0F);
            rfy = 14.0F;
            lx  = Mth.lerp(t, 92.0F, 108.5F);
            lz  = Mth.lerp(t, 0.0F, -1.5F);
            lfx = Mth.lerp(t, 65.5F, 90.5F);
            lfy = Mth.lerp(t, -13.0F, -13.5F);
            tx  = Mth.lerp(t, -48.0F, -71.5F);
            ty  = Mth.lerp(t, -23.0F, -26.0F);
            tz  = Mth.lerp(t, 10.0F, 11.5F);
        } else if (phase <= 2.0F) {
            float t = Mth.clamp(phase - 1.0F, 0.0F, 1.0F);
            cShrug = Mth.lerp(t, 18.0F, 4.0F);
            rx  = Mth.lerp(t, 150.0F, 86.0F);
            rz  = Mth.lerp(t, 0.0F, 13.0F);
            rfx = Mth.lerp(t, 50.0F, 48.0F);
            rfy = 14.0F;
            lx  = Mth.lerp(t, 108.5F, 59.0F);
            lz  = Mth.lerp(t, -1.5F, 5.0F);
            lfx = Mth.lerp(t, 90.5F, 92.0F);
            lfy = Mth.lerp(t, -13.5F, -34.5F);
            tx  = Mth.lerp(t, -71.5F, -113.0F);
            ty  = Mth.lerp(t, -26.0F, 14.0F);
            tz  = Mth.lerp(t, 11.5F, 22.5F);
        } else {
            float t = Mth.clamp(phase - 2.0F, 0.0F, 1.0F);
            cShrug = Mth.lerp(t, 4.0F, -8.0F);
            rx  = Mth.lerp(t, 86.0F, 22.0F);
            rz  = Mth.lerp(t, 13.0F, 0.0F);
            rfx = Mth.lerp(t, 48.0F, 42.5F);
            rfy = Mth.lerp(t, 14.0F, 24.0F);
            lx  = Mth.lerp(t, 59.0F, -5.5F);
            lz  = Mth.lerp(t, 5.0F, -8.0F);
            lfx = Mth.lerp(t, 92.0F, 66.0F);
            lfy = Mth.lerp(t, -34.5F, -41.0F);
            tx  = Mth.lerp(t, -113.0F, -57.5F);
            ty  = Mth.lerp(t, 14.0F, -26.0F);
            tz  = Mth.lerp(t, 22.5F, 26.0F);
        }

        setClavicles(cShrug, 14.0F, cShrug, 14.0F);
        setTgtDeg(B_R_ARM,     rx + tremorDeg + overshootDeg, 0.0F, rz + tremorDeg * 0.4F);
        setTgtDeg(B_R_FOREARM, rfx, rfy, 0.0F);
        setTgtDeg(B_R_HAND,    0.0F, 0.0F, 0.0F);
        setTgtDeg(B_R_FINGERS, 74.0F, 0.0F, 0.0F);
        setTgtDeg(B_R_THUMB,   38.0F, 0.0F, 0.0F);

        setTgtDeg(B_L_ARM,     lx + tremorDeg + overshootDeg, 0.0F, lz - tremorDeg * 0.4F);
        setTgtDeg(B_L_FOREARM, lfx, lfy, 0.0F);
        setTgtDeg(B_L_HAND,    0.0F, 0.0F, 0.0F);
        setTgtDeg(B_L_FINGERS, 74.0F, 0.0F, 0.0F);
        setTgtDeg(B_L_THUMB,   38.0F, 0.0F, 0.0F);

        setTgtDeg(B_TACHI, tx + tremorDeg * 1.15F + overshootDeg * 1.2F, ty, tz + tremorDeg * 0.4F);
    }

    /** FK-verified Two-Handed Earth Plunge (`Kasairyu`: `0 = JODAN` -> `1 = Vertical Earth Stab`)! */
    private void applyTwoHandEarthPlunge(float u) {
        float t = Mth.clamp(u, 0.0F, 1.0F);
        float cShrug = Mth.lerp(t, 15.0F, -4.0F);
        setClavicles(cShrug, 14.0F, cShrug, 14.0F);
        setTgtDeg(B_R_ARM,     Mth.lerp(t, 135.0F, 54.0F), 0.0F, Mth.lerp(t, 0.0F, -7.0F));
        setTgtDeg(B_R_FOREARM, Mth.lerp(t, 20.0F, 32.0F), Mth.lerp(t, 14.0F, 24.0F), 0.0F);
        setTgtDeg(B_R_HAND,    0.0F, 0.0F, 0.0F);
        setTgtDeg(B_R_FINGERS, 74.0F, 0.0F, 0.0F);
        setTgtDeg(B_R_THUMB,   38.0F, 0.0F, 0.0F);

        setTgtDeg(B_L_ARM,     Mth.lerp(t, 92.0F, 44.0F), 0.0F, Mth.lerp(t, 0.0F, -15.0F));
        setTgtDeg(B_L_FOREARM, Mth.lerp(t, 65.5F, 88.5F), Mth.lerp(t, -13.0F, -27.5F), 0.0F);
        setTgtDeg(B_L_HAND,    0.0F, 0.0F, 0.0F);
        setTgtDeg(B_L_FINGERS, 74.0F, 0.0F, 0.0F);
        setTgtDeg(B_L_THUMB,   38.0F, 0.0F, 0.0F);

        setTgtDeg(B_TACHI, Mth.lerp(t, -48.0F, -135.0F), Mth.lerp(t, -23.0F, -4.0F), Mth.lerp(t, 10.0F, 22.5F));
    }

    /**
     * Distributes spine pitch/yaw/roll organically across all 3 articulated spine segments
     * ({@code abdomen 30% -> torso 38% -> chest 32%}) for fluid S-curve martial posture!
     */
    private void setSpineDeg(float pitchDeg, float yawDeg, float rollDeg) {
        setTgtDeg(B_ABDOMEN, pitchDeg * 0.30F, yawDeg * 0.28F, rollDeg * 0.36F);
        setTgtDeg(B_TORSO,   pitchDeg * 0.38F, yawDeg * 0.40F, rollDeg * 0.38F);
        setTgtDeg(B_CHEST,   pitchDeg * 0.32F, yawDeg * 0.32F, rollDeg * 0.26F);
    }

    /**
     * Sets shoulder clavicle shrug & protraction cleanly in semantic space:
     * {@code shrugUp > 0} lifts shoulder UP; {@code protractFwd > 0} reaches shoulder FORWARD.
     */
    private void setClavicles(float rShrugUp, float rProtractFwd, float lShrugUp, float lProtractFwd) {
        setTgtDeg(B_R_CLAVICLE, 0.0F,  rProtractFwd,  rShrugUp);
        setTgtDeg(B_L_CLAVICLE, 0.0F, -lProtractFwd, -lShrugUp);
    }

    @Override
    public void setCustomAnimations(WezaemonBossEntity anim, long instanceId,
                                    AnimationState<WezaemonBossEntity> state) {
        super.setCustomAnimations(anim, instanceId, state);
        float pt = state.getPartialTick();
        float exactTick = anim.tickCount + pt;
        float dtTicks = anim.clientLastAnimTime < 0.0F
                ? 0.33F
                : Mth.clamp(exactTick - anim.clientLastAnimTime, 0.001F, 2.5F);
        anim.clientLastAnimTime = exactTick;
        float dtSec = dtTicks * 0.05F;
        anim.clientLastDtSec = dtSec;
        float timeSec = exactTick * 0.05F;

        GeoBone tipBone = getAnimationProcessor().getBone("sword_tip_tracker");
        if (tipBone != null) tipBone.setTrackingMatrices(true);

        boolean sheathed = anim.isSheathed();
        boolean broken = anim.isBladeBroken();
        GeoBone shHilt = getAnimationProcessor().getBone("sheathed_hilt_bone");
        if (shHilt != null) shHilt.setHidden(!sheathed);
        GeoBone tachiRoot = getAnimationProcessor().getBone("tachi_blade_bone");
        if (tachiRoot != null) tachiRoot.setHidden(sheathed);
        GeoBone tachiUpper = getAnimationProcessor().getBone("tachi_blade_upper");
        if (tachiUpper != null) tachiUpper.setHidden(sheathed || broken);

        for (int i = 0; i < WezaemonBossEntity.RIG_BONE_COUNT; i++) {
            tgtX[i] = 0.0F; tgtY[i] = 0.0F; tgtZ[i] = 0.0F;
            tgtPX[i] = 0.0F; tgtPY[i] = 0.0F; tgtPZ[i] = 0.0F;
            tgtSY[i] = 1.0F;
        }

        float breath = Mth.sin(timeSec * 2.05F);
        float breathHalf = Mth.sin(timeSec * 1.02F);
        float moveSpd = Mth.clamp(anim.getMoveSpeedVisual() * 2.8F, 0.0F, 1.0F);
        float actExact = anim.getActionTick() + pt;
        int act = anim.getAction();

        // Natural baseline posture: scabbard tucked along left hip, subtle breathing wave through chest & clavicles
        setTgtDeg(B_SCABBARD, 28.0F + moveSpd * 7.0F, 6.0F, 0.0F);
        setTgtDeg(B_ABDOMEN, breath * 0.7F, 0.0F, 0.0F);
        setTgtDeg(B_CHEST, breath * 1.6F, 0.0F, 0.0F);
        setClavicles(breath * 1.1F, 0.0F, breath * 1.1F, 0.0F);

        float dampSpeed = 16.0F;
        boolean lockHead = false;
        float ribbonWind = 1.0F + moveSpd * 1.4F;
        float tenseiWhiplash = 0.0F;
        float coilCompressR = 1.0F;
        float coilCompressL = 1.0F;

        switch (act) {
            case WezaemonBossEntity.ACT_IDLE -> {
                if (sheathed) {
                    // Fluid Heroic Samurai Contrapposto Idle:
                    // Subtle S-curve weight shift between hips and shoulders, alive breathing,
                    // right slim palm poised across chest, left hand hovering calmly near burgundy scabbard!
                    float sway = breathHalf;
                    tgtPX[B_PELVIS] = sway * 0.28F;
                    tgtPY[B_PELVIS] = breath * 0.22F;
                    setTgtDeg(B_PELVIS, 0.0F, -2.5F + sway * 1.8F, -1.6F * sway);
                    setSpineDeg(breath * 1.5F, 2.5F - sway * 2.2F, 2.2F * sway);
                    addTgtDeg(B_CHEST, breath * 1.1F, 0.0F, 0.0F);
                    setClavicles(0.8F + breath * 1.2F, 3.5F, -0.5F + breath * 0.9F, 1.5F);

                    setTgtDeg(B_R_ARM, 16.0F + breath * 1.8F, 0.0F, -6.5F + sway * 1.2F);
                    setTgtDeg(B_R_FOREARM, 78.0F - breath * 1.2F, 54.0F, -8.0F);
                    setTgtDeg(B_R_HAND, -6.0F + breath * 1.5F, 0.0F, -18.0F);
                    setTgtDeg(B_R_FINGERS, 3.0F + breath * 2.0F, 0.0F, 0.0F);
                    setTgtDeg(B_R_THUMB, 2.0F, 0.0F, 0.0F);

                    setTgtDeg(B_L_ARM, 12.0F + breath * 1.1F, 0.0F, -4.0F - sway * 1.0F);
                    setTgtDeg(B_L_FOREARM, 26.0F + breath * 1.0F, -10.0F, 8.0F);
                    setTgtDeg(B_L_HAND, 8.0F, 0.0F, 8.0F);
                    setTgtDeg(B_L_FINGERS, 18.0F, 0.0F, 0.0F);
                    setTgtDeg(B_L_THUMB, 12.0F, 0.0F, 0.0F);

                    setTgtDeg(B_R_LEG, -1.5F, -5.0F, 2.8F + sway * 1.4F);
                    setTgtDeg(B_R_KNEE, -3.0F, 0.0F, 0.0F);
                    setTgtDeg(B_L_LEG, 2.0F, 5.0F, -2.8F + sway * 1.4F);
                    setTgtDeg(B_L_KNEE, -4.5F, 0.0F, 0.0F);
                    coilCompressR = 1.0F - breath * 0.015F;
                    coilCompressL = 1.0F + breath * 0.015F;
                } else {
                    // Flowing Drawn-Tachi Chudan-no-Kamae Combat Stance (alive poise, ready to spring!)
                    float poise = breathHalf;
                    tgtPX[B_PELVIS] = -0.35F + poise * 0.25F;
                    tgtPY[B_PELVIS] = -0.75F + breath * 0.28F;
                    setTgtDeg(B_PELVIS, -3.0F, -10.0F, -1.5F);
                    setSpineDeg(-5.0F + breath * 1.6F, 18.0F + poise * 2.5F, 2.5F);
                    setClavicles(2.0F + breath * 1.4F, 6.0F, -1.0F + breath * 1.0F, -3.0F);

                    setTgtDeg(B_R_ARM, 30.0F + breath * 2.2F, 8.0F, 10.0F);
                    setTgtDeg(B_R_FOREARM, 34.0F - breath * 1.4F, 16.0F, -4.0F);
                    setTgtDeg(B_R_HAND, -12.0F + breath * 1.5F, 0.0F, -4.0F);
                    setTgtDeg(B_R_FINGERS, 58.0F, 0.0F, 0.0F);
                    setTgtDeg(B_R_THUMB, 26.0F, 0.0F, 0.0F);
                    setTgtDeg(B_TACHI, -16.0F + breath * 1.4F, -8.0F, 0.0F);

                    setTgtDeg(B_L_ARM, 18.0F + breath * 1.3F, -12.0F, -9.0F);
                    setTgtDeg(B_L_FOREARM, 38.0F, -14.0F, 6.0F);
                    setTgtDeg(B_L_HAND, 6.0F, 0.0F, 10.0F);
                    setTgtDeg(B_L_FINGERS, 24.0F, 0.0F, 0.0F);

                    setTgtDeg(B_R_LEG, 10.0F, -8.0F, 5.5F);
                    setTgtDeg(B_R_KNEE, -14.0F, 0.0F, 0.0F);
                    setTgtDeg(B_L_LEG, -10.0F, 8.0F, -5.0F);
                    setTgtDeg(B_L_KNEE, -10.0F, 0.0F, 0.0F);
                    coilCompressR = 0.96F;
                    coilCompressL = 0.97F;
                }

                // Fluid Elastic Spring-Skate Stride when approaching target!
                if (moveSpd > 0.05F) {
                    float stridePhase = timeSec * 8.4F;
                    float sSin = Mth.sin(stridePhase);
                    float sCos = Mth.cos(stridePhase);
                    float dblBounce = Math.abs(sSin);
                    tgtPX[B_PELVIS] += sCos * 0.55F * moveSpd;
                    tgtPY[B_PELVIS] = Mth.lerp(moveSpd, tgtPY[B_PELVIS], -1.25F + dblBounce * 0.72F);
                    tgtPZ[B_PELVIS] = -0.65F * moveSpd;
                    setTgtDeg(B_PELVIS, -4.0F * moveSpd, -sSin * 9.0F * moveSpd, sCos * 3.5F * moveSpd);
                    setSpineDeg(-14.0F * moveSpd, sSin * 11.0F * moveSpd + (sheathed ? 0.0F : 12.0F), -sCos * 4.0F * moveSpd);
                    setClavicles(2.0F * moveSpd, sSin * 5.0F * moveSpd, 2.0F * moveSpd, -sSin * 5.0F * moveSpd);

                    float rLeg = sSin * 20.0F * moveSpd;
                    float lLeg = -sSin * 20.0F * moveSpd;
                    float rKnee = -10.0F * moveSpd - Math.max(0.0F, -sCos) * 18.0F * moveSpd;
                    float lKnee = -10.0F * moveSpd - Math.max(0.0F,  sCos) * 18.0F * moveSpd;
                    setTgtDeg(B_R_LEG, rLeg, -4.0F, 4.0F);
                    setTgtDeg(B_R_KNEE, rKnee, 0.0F, 0.0F);
                    setTgtDeg(B_R_COIL, Math.max(0.0F, sCos) * 8.0F * moveSpd, 0.0F, 0.0F);
                    setTgtDeg(B_L_LEG, lLeg, 4.0F, -4.0F);
                    setTgtDeg(B_L_KNEE, lKnee, 0.0F, 0.0F);
                    setTgtDeg(B_L_COIL, Math.max(0.0F, -sCos) * 8.0F * moveSpd, 0.0F, 0.0F);

                    // Dynamic spring-coil compression on plant foot!
                    coilCompressR = 1.0F - Math.max(0.0F,  sSin) * 0.09F * moveSpd;
                    coilCompressL = 1.0F - Math.max(0.0F, -sSin) * 0.09F * moveSpd;

                    // Subtle arm swing while gliding (preserves right-arm poise cleanly)
                    if (!sheathed) {
                        addTgtDeg(B_R_ARM, -10.0F * moveSpd - sSin * 4.0F * moveSpd, 0.0F, 6.0F * moveSpd);
                        addTgtDeg(B_L_ARM,  sSin * 12.0F * moveSpd, 0.0F, -4.0F * moveSpd);
                    } else {
                        addTgtDeg(B_L_ARM,  sSin * 8.0F * moveSpd, 0.0F, 0.0F);
                    }
                }
            }

            case WezaemonBossEntity.ACT_BURST_DASH -> {
                // Elastic spring-coil coil-down (0..2t) -> explosive horizontal rocket lunge!
                dampSpeed = 26.0F;
                ribbonWind = 4.6F;
                float launch = SmoothAnimMath.easeOutBack(actExact / 5.0F, 1.0F);
                tgtPY[B_PELVIS] = Mth.lerp(Mth.clamp(actExact / 4.0F, 0.0F, 1.0F), -3.2F, -2.4F);
                tgtPZ[B_PELVIS] = -1.6F * Mth.clamp(launch, 0.0F, 1.15F);
                setTgtDeg(B_PELVIS, -8.0F, -12.0F, -4.0F);
                setSpineDeg(-28.0F, 26.0F, 5.0F);
                setTgtDeg(B_NECK, 10.0F, -8.0F, 0.0F);
                setTgtDeg(B_HEAD, 16.0F, -14.0F, -2.0F);
                setClavicles(4.0F, -10.0F, 5.0F, 14.0F);

                setTgtDeg(B_R_ARM, -24.0F, -12.0F, 20.0F);
                setTgtDeg(B_R_FOREARM, 52.0F, 18.0F, 0.0F);
                setTgtDeg(B_R_HAND, -14.0F, 0.0F, -8.0F);
                setTgtDeg(B_R_FINGERS, 62.0F, 0.0F, 0.0F);
                setTgtDeg(B_TACHI, -18.0F, -14.0F, 6.0F);

                setTgtDeg(B_L_ARM, 32.0F, -14.0F, -12.0F);
                setTgtDeg(B_L_FOREARM, 42.0F, -10.0F, 6.0F);
                setTgtDeg(B_L_FINGERS, 30.0F, 0.0F, 0.0F);

                setTgtDeg(B_R_LEG, 26.0F, -6.0F, 6.0F);
                setTgtDeg(B_R_KNEE, -34.0F, 0.0F, 0.0F);
                setTgtDeg(B_R_COIL, -10.0F, 0.0F, 0.0F);
                setTgtDeg(B_L_LEG, -28.0F, 6.0F, -6.0F);
                setTgtDeg(B_L_KNEE, -20.0F, 0.0F, 0.0F);
                setTgtDeg(B_L_COIL, 12.0F, 0.0F, 0.0F);
                coilCompressR = actExact < 2.5F ? 0.84F : 0.94F;
                coilCompressL = actExact < 2.5F ? 0.86F : 1.05F;
            }

            case WezaemonBossEntity.ACT_HEAD_SLASH -> {
                // High horizontal decapitation sweep with full hip-to-shoulder coil + blade tip whip!
                dampSpeed = 30.0F;
                ribbonWind = 3.4F;
                float t = Mth.clamp(actExact / 10.0F, 0.0F, 1.0F);
                float u = SmoothAnimMath.animeSlashCurve(t);
                float whip = SmoothAnimMath.animeBladeTipLag(t);
                float yawSwing = SmoothAnimMath.lerpUnclamped(u, -62.0F, 76.0F);

                tgtPY[B_PELVIS] = -1.1F - Math.max(0.0F, u) * 0.4F;
                tgtPZ[B_PELVIS] = -0.9F * Mth.clamp(u, 0.0F, 1.0F);
                setTgtDeg(B_PELVIS, -4.0F, yawSwing * 0.32F, -3.5F * Mth.clamp(u, -0.2F, 1.0F));
                setSpineDeg(-8.0F, yawSwing * 0.72F, 4.0F * (u - 0.35F));
                setClavicles(7.0F, SmoothAnimMath.lerpUnclamped(u, -14.0F, 20.0F), 2.0F, SmoothAnimMath.lerpUnclamped(u, 10.0F, -14.0F));

                setTgtDeg(B_R_ARM, 84.0F, yawSwing * 0.82F, 76.0F - u * 10.0F);
                setTgtDeg(B_R_FOREARM, Mth.lerp(Mth.clamp(u, 0.0F, 1.0F), 34.0F, 10.0F), 0.0F, 0.0F);
                setTgtDeg(B_R_HAND, -8.0F, whip * 22.0F, 0.0F);
                setTgtDeg(B_R_FINGERS, 66.0F, 0.0F, 0.0F);
                setTgtDeg(B_TACHI, 0.0F, -22.0F + whip * 26.0F, 82.0F);

                setTgtDeg(B_L_ARM, 22.0F, -yawSwing * 0.38F, -16.0F);
                setTgtDeg(B_L_FOREARM, 42.0F, -8.0F, 0.0F);
                setTgtDeg(B_L_FINGERS, 32.0F, 0.0F, 0.0F);

                setTgtDeg(B_R_LEG, 18.0F, -10.0F, 6.0F);
                setTgtDeg(B_R_KNEE, -22.0F, 0.0F, 0.0F);
                setTgtDeg(B_L_LEG, -14.0F, 10.0F, -6.0F);
                setTgtDeg(B_L_KNEE, -16.0F, 0.0F, 0.0F);
                coilCompressR = 0.92F;
                coilCompressL = 0.96F;
            }

            case WezaemonBossEntity.ACT_COMBO_1 -> {
                // Rising diagonal slash (low-right -> high-left) with spring push-off & blade whip!
                dampSpeed = 32.0F;
                ribbonWind = 2.8F;
                float t = Mth.clamp(actExact / 7.0F, 0.0F, 1.0F);
                float u = SmoothAnimMath.fastSlashCurve3Phase(t);
                float whip = SmoothAnimMath.fastBladeTipInertia(t);

                tgtPY[B_PELVIS] = SmoothAnimMath.lerpUnclamped(u, -2.0F, -0.4F);
                tgtPZ[B_PELVIS] = -0.8F * Mth.clamp(u, 0.0F, 1.0F);
                setTgtDeg(B_PELVIS, -4.0F, SmoothAnimMath.lerpUnclamped(u, -16.0F, 14.0F), SmoothAnimMath.lerpUnclamped(u, -4.0F, 5.0F));
                setSpineDeg(SmoothAnimMath.lerpUnclamped(u, -15.0F, 9.0F), SmoothAnimMath.lerpUnclamped(u, -42.0F, 44.0F), SmoothAnimMath.lerpUnclamped(u, -6.0F, 8.0F));
                setClavicles(SmoothAnimMath.lerpUnclamped(u, -4.0F, 12.0F), SmoothAnimMath.lerpUnclamped(u, -12.0F, 16.0F),
                        SmoothAnimMath.lerpUnclamped(u, 4.0F, -2.0F), SmoothAnimMath.lerpUnclamped(u, 8.0F, -12.0F));

                setTgtDeg(B_R_ARM, SmoothAnimMath.lerpUnclamped(u, -14.0F, 122.0F), SmoothAnimMath.lerpUnclamped(u, -36.0F, 36.0F), SmoothAnimMath.lerpUnclamped(u, 34.0F, -28.0F));
                setTgtDeg(B_R_FOREARM, SmoothAnimMath.lerpUnclamped(u, 46.0F, 10.0F), 0.0F, 0.0F);
                setTgtDeg(B_R_HAND, whip * 18.0F, 0.0F, 0.0F);
                setTgtDeg(B_R_FINGERS, 66.0F, 0.0F, 0.0F);
                setTgtDeg(B_TACHI, SmoothAnimMath.lerpUnclamped(u, 18.0F, -24.0F) + whip * 24.0F, 0.0F, 30.0F);

                setTgtDeg(B_L_ARM, SmoothAnimMath.lerpUnclamped(u, 22.0F, -12.0F), -16.0F, -12.0F);
                setTgtDeg(B_L_FOREARM, 38.0F, 0.0F, 0.0F);
                setTgtDeg(B_R_LEG, 16.0F, -6.0F, 6.0F);
                setTgtDeg(B_R_KNEE, -20.0F + u * 8.0F, 0.0F, 0.0F);
                setTgtDeg(B_L_LEG, -14.0F, 6.0F, -6.0F);
                setTgtDeg(B_L_KNEE, -14.0F, 0.0F, 0.0F);
                coilCompressR = Mth.lerp(Mth.clamp(u, 0.0F, 1.0F), 0.88F, 1.04F);
                coilCompressL = 0.96F;
            }

            case WezaemonBossEntity.ACT_COMBO_2 -> {
                // Reverse cross-horizontal backhand cleave (high-left -> far-right) with counter-hip torque!
                dampSpeed = 32.0F;
                ribbonWind = 3.4F;
                float t = Mth.clamp(actExact / 8.0F, 0.0F, 1.0F);
                float u = SmoothAnimMath.fastSlashCurve3Phase(t);
                float whip = SmoothAnimMath.fastBladeTipInertia(t);

                tgtPY[B_PELVIS] = -1.4F;
                tgtPZ[B_PELVIS] = -1.0F * Mth.clamp(u, 0.0F, 1.0F);
                setTgtDeg(B_PELVIS, -4.0F, SmoothAnimMath.lerpUnclamped(u, 22.0F, -24.0F), SmoothAnimMath.lerpUnclamped(u, 4.0F, -5.0F));
                setSpineDeg(-10.0F, SmoothAnimMath.lerpUnclamped(u, 60.0F, -66.0F), SmoothAnimMath.lerpUnclamped(u, 6.0F, -7.0F));
                setClavicles(6.0F, SmoothAnimMath.lerpUnclamped(u, 18.0F, -18.0F), 2.0F, SmoothAnimMath.lerpUnclamped(u, -10.0F, 14.0F));

                setTgtDeg(B_R_ARM, 76.0F, SmoothAnimMath.lerpUnclamped(u, 64.0F, -76.0F), 76.0F);
                setTgtDeg(B_R_FOREARM, Mth.lerp(Mth.clamp(u, 0.0F, 1.0F), 28.0F, 10.0F), 0.0F, 0.0F);
                setTgtDeg(B_R_HAND, 0.0F, -whip * 20.0F, 0.0F);
                setTgtDeg(B_R_FINGERS, 66.0F, 0.0F, 0.0F);
                setTgtDeg(B_TACHI, 0.0F, 18.0F - whip * 28.0F, 84.0F);

                setTgtDeg(B_L_ARM, 28.0F, SmoothAnimMath.lerpUnclamped(u, -16.0F, 26.0F), -18.0F);
                setTgtDeg(B_L_FOREARM, 36.0F, 0.0F, 0.0F);
                setTgtDeg(B_R_LEG, 20.0F, -8.0F, 7.0F);
                setTgtDeg(B_R_KNEE, -24.0F, 0.0F, 0.0F);
                setTgtDeg(B_L_LEG, -18.0F, 8.0F, -7.0F);
                setTgtDeg(B_L_KNEE, -18.0F, 0.0F, 0.0F);
                coilCompressR = 0.93F;
                coilCompressL = 0.92F;
            }

            case WezaemonBossEntity.ACT_COMBO_3 -> {
                // Two-handed overhead vertical cleave with FK-locked two-hand hilt grip!
                dampSpeed = actExact >= 6.8F && actExact < 12.0F ? 42.0F : 20.0F;
                ribbonWind = actExact >= 7.0F ? 3.8F : 2.0F;
                float u;
                float overshoot = 0.0F;
                if (actExact < 7.0F) {
                    u = SmoothAnimMath.easeInOutCubic(actExact / 7.0F);
                    coilCompressR = Mth.lerp(u, 0.95F, 1.04F);
                    coilCompressL = coilCompressR;
                } else if (actExact < 12.0F) {
                    float st = (actExact - 7.0F) / 5.0F;
                    u = 1.0F + SmoothAnimMath.easeOutExpo(st) * 2.0F;
                    overshoot = st > 0.72F ? -4.5F * Mth.sin(((st - 0.72F) / 0.28F) * Mth.PI) : 0.0F;
                    coilCompressR = Mth.lerp(SmoothAnimMath.easeOutExpo(st), 1.04F, 0.84F);
                    coilCompressL = coilCompressR;
                } else {
                    float rec = SmoothAnimMath.smoothstep((actExact - 12.0F) / 5.0F);
                    u = 3.0F;
                    coilCompressR = Mth.lerp(rec, 0.84F, 0.96F);
                    coilCompressL = coilCompressR;
                }
                float w = Mth.clamp(u, 0.0F, 1.0F);
                float s = Mth.clamp((u - 1.0F) * 0.5F, 0.0F, 1.0F);
                float spinePitch = u < 1.0F ? Mth.lerp(w, 2.0F, 18.0F) : Mth.lerp(s, 18.0F, -40.0F);

                tgtPY[B_PELVIS] = u < 1.0F ? Mth.lerp(w, -0.5F, 0.4F) : Mth.lerp(s, 0.4F, -2.8F);
                tgtPZ[B_PELVIS] = u < 1.0F ? 0.5F * w : -1.5F * s;
                setSpineDeg(spinePitch, 0.0F, 0.0F);
                applyTwoHandGrip(u, 0.0F, overshoot);

                setTgtDeg(B_R_LEG, u < 1.0F ? 12.0F : 26.0F, -6.0F, 8.0F);
                setTgtDeg(B_R_KNEE, u < 1.0F ? -16.0F : -36.0F, 0.0F, 0.0F);
                setTgtDeg(B_L_LEG, u < 1.0F ? -12.0F : -20.0F, 6.0F, -8.0F);
                setTgtDeg(B_L_KNEE, u < 1.0F ? -14.0F : -24.0F, 0.0F, 0.0F);
            }

            case WezaemonBossEntity.ACT_REAR_SPIN -> {
                dampSpeed = 34.0F;
                ribbonWind = 4.4F;
                float u = SmoothAnimMath.easeOutQuart(actExact / 10.0F);
                float whip = SmoothAnimMath.fastBladeTipInertia(actExact / 10.0F);
                tgtPY[B_PELVIS] = -1.4F;
                setTgtDeg(B_PELVIS, -4.0F, u * 360.0F, -4.0F);
                setSpineDeg(-12.0F, 18.0F * (1.0F - u), 6.0F);
                setClavicles(6.0F, 14.0F, 4.0F, -10.0F);
                setTgtDeg(B_R_ARM, 78.0F, 0.0F, 82.0F);
                setTgtDeg(B_R_FOREARM, 12.0F, 0.0F, 0.0F);
                setTgtDeg(B_R_FINGERS, 66.0F, 0.0F, 0.0F);
                setTgtDeg(B_TACHI, 0.0F, whip * 24.0F, 84.0F);
                setTgtDeg(B_L_ARM, 28.0F, -18.0F, -24.0F);
                setTgtDeg(B_L_FOREARM, 44.0F, 0.0F, 0.0F);
                setTgtDeg(B_R_LEG, 16.0F, 0.0F, 8.0F);
                setTgtDeg(B_R_KNEE, -22.0F, 0.0F, 0.0F);
                setTgtDeg(B_L_LEG, -16.0F, 0.0F, -8.0F);
                setTgtDeg(B_L_KNEE, -18.0F, 0.0F, 0.0F);
                coilCompressR = 0.92F;
                coilCompressL = 0.94F;
            }

            case WezaemonBossEntity.ACT_PALM_REPEL -> {
                // Crisp open-palm shockwave thrust driven from hip & right clavicle!
                dampSpeed = 28.0F;
                ribbonWind = 2.8F;
                float u = SmoothAnimMath.easeOutBack(actExact / 8.0F, 1.0F);
                float u01 = Mth.clamp(u, 0.0F, 1.0F);
                tgtPY[B_PELVIS] = -1.2F * u01;
                tgtPZ[B_PELVIS] = -0.9F * u01;
                setTgtDeg(B_PELVIS, -4.0F * u01, -10.0F * u01, 0.0F);
                setSpineDeg(-12.0F * u01, -28.0F * u01, -4.0F * u01);
                setClavicles(4.0F * u01, 20.0F * u, 0.0F, -10.0F * u01);
                setTgtDeg(B_R_ARM, SmoothAnimMath.lerpUnclamped(u, 22.0F, 94.0F), 10.0F, 4.0F);
                setTgtDeg(B_R_FOREARM, Mth.lerp(u01, 74.0F, 6.0F), 0.0F, 0.0F);
                setTgtDeg(B_R_HAND, -70.0F * u01, 0.0F, 0.0F);
                setTgtDeg(B_R_FINGERS, -10.0F * u01, 0.0F, 0.0F);
                setTgtDeg(B_L_ARM, -14.0F * u01, -8.0F, -10.0F);
                setTgtDeg(B_L_FOREARM, 42.0F, 0.0F, 0.0F);
                setTgtDeg(B_R_LEG, 18.0F * u01, -6.0F, 6.0F);
                setTgtDeg(B_R_KNEE, -22.0F * u01, 0.0F, 0.0F);
                coilCompressR = 0.92F;
            }

            case WezaemonBossEntity.ACT_TACHIKAZE -> {
                // Deep Iaido crouch (0..11.5) -> spring coils compressed to 0.83 -> 3t lightning draw (11.5..17) -> smooth Noto!
                ribbonWind = actExact >= 11.0F && actExact <= 17.5F ? 5.2F : 1.8F;
                if (actExact < 11.5F) {
                    dampSpeed = 20.0F;
                    float c = SmoothAnimMath.easeInOutCubic(actExact / 10.0F);
                    float tension = actExact > 7.5F ? Mth.sin(exactTick * 3.8F) * 1.4F : 0.0F;
                    tgtPY[B_PELVIS] = -3.6F * c;
                    tgtPZ[B_PELVIS] = 0.6F * c;
                    setTgtDeg(B_PELVIS, -8.0F * c, 12.0F * c, -4.0F * c);
                    setSpineDeg(-24.0F * c, 32.0F * c + tension, 5.0F * c);
                    setTgtDeg(B_NECK, 8.0F * c, -10.0F * c, 0.0F);
                    setTgtDeg(B_HEAD, 14.0F * c, -22.0F * c, -3.0F * c);
                    setClavicles(4.0F * c, 12.0F * c, -2.0F * c, 10.0F * c);

                    setTgtDeg(B_R_LEG, 28.0F * c, -6.0F, 6.0F);
                    setTgtDeg(B_R_KNEE, -44.0F * c, 0.0F, 0.0F);
                    setTgtDeg(B_R_COIL, -8.0F * c, 0.0F, 0.0F);
                    setTgtDeg(B_L_LEG, -24.0F * c, 6.0F, -6.0F);
                    setTgtDeg(B_L_KNEE, -34.0F * c, 0.0F, 0.0F);
                    setTgtDeg(B_L_COIL, 10.0F * c, 0.0F, 0.0F);
                    coilCompressR = Mth.lerp(c, 1.0F, 0.83F);
                    coilCompressL = Mth.lerp(c, 1.0F, 0.85F);

                    setTgtDeg(B_SCABBARD, 10.0F, 14.0F, 0.0F);
                    setTgtDeg(B_L_ARM, 34.0F, -14.0F, 8.0F);
                    setTgtDeg(B_L_FOREARM, 44.0F, 0.0F, 0.0F);
                    setTgtDeg(B_L_FINGERS, 56.0F, 0.0F, 0.0F);
                    setTgtDeg(B_R_ARM, 38.0F, 0.0F, -28.0F);
                    setTgtDeg(B_R_FOREARM, 76.0F, 54.0F, 0.0F);
                    setTgtDeg(B_R_FINGERS, 64.0F, 0.0F, 0.0F);
                } else if (actExact < 17.5F) {
                    dampSpeed = 46.0F;
                    float st = Mth.clamp((actExact - 11.5F) / 3.5F, 0.0F, 1.0F);
                    float u = SmoothAnimMath.easeOutBack(st, 0.9F);
                    float whip = SmoothAnimMath.fastBladeTipInertia(st);
                    tgtPY[B_PELVIS] = Mth.lerp(Mth.clamp(st, 0.0F, 1.0F), -3.2F, -1.6F);
                    tgtPZ[B_PELVIS] = -1.6F * Mth.clamp(st, 0.0F, 1.0F);
                    setTgtDeg(B_PELVIS, -4.0F, SmoothAnimMath.lerpUnclamped(u, 20.0F, -28.0F), 4.0F);
                    setSpineDeg(-14.0F, SmoothAnimMath.lerpUnclamped(u, 48.0F, -74.0F), -6.0F);
                    setClavicles(8.0F, SmoothAnimMath.lerpUnclamped(u, 18.0F, -20.0F), 2.0F, 12.0F);

                    setTgtDeg(B_R_ARM, 82.0F, SmoothAnimMath.lerpUnclamped(u, 44.0F, -78.0F), 78.0F);
                    setTgtDeg(B_R_FOREARM, 8.0F, 0.0F, 0.0F);
                    setTgtDeg(B_R_HAND, 0.0F, -whip * 22.0F, 0.0F);
                    setTgtDeg(B_R_FINGERS, 68.0F, 0.0F, 0.0F);
                    setTgtDeg(B_TACHI, 0.0F, 22.0F - whip * 28.0F, 82.0F);
                    setTgtDeg(B_L_ARM, 26.0F, -16.0F, -16.0F);
                    setTgtDeg(B_L_FOREARM, 38.0F, 0.0F, 0.0F);
                    setTgtDeg(B_R_LEG, 24.0F, -10.0F, 8.0F);
                    setTgtDeg(B_R_KNEE, -26.0F, 0.0F, 0.0F);
                    setTgtDeg(B_L_LEG, -22.0F, 10.0F, -8.0F);
                    setTgtDeg(B_L_KNEE, -16.0F, 0.0F, 0.0F);
                    coilCompressR = 1.05F;
                    coilCompressL = 0.94F;
                } else {
                    // Calm samurai Noto (sheathing slide back into scabbard!)
                    dampSpeed = 14.0F;
                    float n = SmoothAnimMath.easeInOutCubic((actExact - 17.5F) / 7.5F);
                    tgtPY[B_PELVIS] = Mth.lerp(n, -1.6F, 0.0F);
                    setSpineDeg(Mth.lerp(n, -8.0F, 0.0F), Mth.lerp(n, -20.0F, 12.0F), 0.0F);
                    setClavicles(2.0F, 8.0F * n, 0.0F, 4.0F);
                    setTgtDeg(B_R_ARM, Mth.lerp(n, 44.0F, 28.0F), 0.0F, Mth.lerp(n, 10.0F, -22.0F));
                    setTgtDeg(B_R_FOREARM, Mth.lerp(n, 22.0F, 64.0F), 46.0F * n, 0.0F);
                    setTgtDeg(B_L_ARM, 22.0F, -10.0F, 4.0F);
                    setTgtDeg(B_L_FOREARM, 36.0F, 0.0F, 0.0F);
                }
            }

            case WezaemonBossEntity.ACT_NYUDO_GUMO -> {
                // 18t deep right-hip coil & fist chamber -> explosive straight seismic punch!
                dampSpeed = actExact >= 17.5F ? 36.0F : 16.0F;
                ribbonWind = actExact >= 17.5F ? 4.4F : 2.2F;
                if (actExact < 18.0F) {
                    float c = SmoothAnimMath.easeInOutCubic(actExact / 18.0F);
                    float tremble = actExact > 12.0F ? Mth.sin(exactTick * 3.6F) * 1.5F : 0.0F;
                    tgtPY[B_PELVIS] = -2.4F * c;
                    tgtPZ[B_PELVIS] = 0.8F * c;
                    setTgtDeg(B_PELVIS, -6.0F * c, 18.0F * c, -4.0F * c);
                    setSpineDeg(-10.0F * c, 44.0F * c + tremble, 5.0F * c);
                    setClavicles(2.0F * c, -16.0F * c, 6.0F * c, 14.0F * c);

                    setTgtDeg(B_R_ARM, -34.0F * c, 12.0F, 16.0F);
                    setTgtDeg(B_R_FOREARM, 98.0F * c, 0.0F, 0.0F);
                    setTgtDeg(B_R_FINGERS, 80.0F * c, 0.0F, 0.0F);
                    setTgtDeg(B_R_THUMB, 44.0F * c, 0.0F, 0.0F);
                    setTgtDeg(B_L_ARM, 70.0F * c, -12.0F, -8.0F);
                    setTgtDeg(B_L_FOREARM, 18.0F, 0.0F, 0.0F);
                    setTgtDeg(B_L_FINGERS, 14.0F, 0.0F, 0.0F);
                    setTgtDeg(B_R_LEG, 18.0F * c, -8.0F, 8.0F);
                    setTgtDeg(B_R_KNEE, -28.0F * c, 0.0F, 0.0F);
                    setTgtDeg(B_L_LEG, -22.0F * c, 8.0F, -8.0F);
                    setTgtDeg(B_L_KNEE, -24.0F * c, 0.0F, 0.0F);
                    coilCompressR = Mth.lerp(c, 1.0F, 0.86F);
                    coilCompressL = Mth.lerp(c, 1.0F, 0.88F);
                } else {
                    float st = Mth.clamp((actExact - 18.0F) / 5.0F, 0.0F, 1.0F);
                    float p = SmoothAnimMath.easeOutBack(st, 0.9F);
                    float p01 = Mth.clamp(p, 0.0F, 1.0F);
                    tgtPY[B_PELVIS] = -1.9F;
                    tgtPZ[B_PELVIS] = -1.7F * p01;
                    setTgtDeg(B_PELVIS, -8.0F, SmoothAnimMath.lerpUnclamped(p, 18.0F, -20.0F), 4.0F);
                    setSpineDeg(-18.0F, SmoothAnimMath.lerpUnclamped(p, 44.0F, -48.0F), -6.0F);
                    setClavicles(5.0F, SmoothAnimMath.lerpUnclamped(p, -16.0F, 24.0F), 0.0F, -14.0F * p01);

                    setTgtDeg(B_R_ARM, SmoothAnimMath.lerpUnclamped(p, -30.0F, 98.0F), 0.0F, -4.0F);
                    setTgtDeg(B_R_FOREARM, Mth.lerp(p01, 94.0F, 4.0F), 0.0F, 0.0F);
                    setTgtDeg(B_R_FINGERS, 82.0F, 0.0F, 0.0F);
                    setTgtDeg(B_R_THUMB, 46.0F, 0.0F, 0.0F);
                    setTgtDeg(B_L_ARM, -28.0F * p01, 0.0F, -12.0F);
                    setTgtDeg(B_L_FOREARM, 66.0F * p01, 0.0F, 0.0F);
                    setTgtDeg(B_R_LEG, 24.0F, -8.0F, 8.0F);
                    setTgtDeg(B_R_KNEE, -30.0F, 0.0F, 0.0F);
                    setTgtDeg(B_L_LEG, -24.0F, 8.0F, -8.0F);
                    setTgtDeg(B_L_KNEE, -16.0F, 0.0F, 0.0F);
                    coilCompressR = 0.90F;
                    coilCompressL = 1.05F;
                }
            }

            case WezaemonBossEntity.ACT_RAISHO -> {
                // Two-handed overhead lightning draw -> roaring vertical sky-splitter slam (BOTH hands welded to hilt!)
                dampSpeed = actExact >= 15.5F ? 42.0F : 16.0F;
                ribbonWind = 3.6F;
                if (actExact < 16.0F) {
                    float c = SmoothAnimMath.easeOutCubic(actExact / 14.0F);
                    float hum = actExact > 9.0F ? Mth.sin(exactTick * 3.5F) * 1.1F : 0.0F;
                    tgtPY[B_PELVIS] = -0.8F * c;
                    setSpineDeg(Mth.lerp(c, 4.0F, 16.0F), hum * 0.4F, 0.0F);
                    applyTwoHandGrip(c * 0.85F, hum, 0.0F);
                    setTgtDeg(B_R_LEG, 14.0F * c, -6.0F, 7.0F);
                    setTgtDeg(B_R_KNEE, -18.0F * c, 0.0F, 0.0F);
                    setTgtDeg(B_L_LEG, -14.0F * c, 6.0F, -7.0F);
                    setTgtDeg(B_L_KNEE, -16.0F * c, 0.0F, 0.0F);
                    coilCompressR = 1.02F;
                    coilCompressL = 1.02F;
                } else {
                    float st = Mth.clamp((actExact - 16.0F) / 5.0F, 0.0F, 1.0F);
                    float p = SmoothAnimMath.easeOutExpo(st);
                    float ov = st > 0.72F ? -4.5F * Mth.sin(((st - 0.72F) / 0.28F) * Mth.PI) : 0.0F;
                    tgtPY[B_PELVIS] = Mth.lerp(p, -0.8F, -2.8F);
                    tgtPZ[B_PELVIS] = -1.4F * p;
                    setSpineDeg(Mth.lerp(p, 16.0F, -42.0F), 0.0F, 0.0F);
                    applyTwoHandGrip(0.85F + p * 2.15F, 0.0F, ov);
                    setTgtDeg(B_R_LEG, 24.0F, -6.0F, 8.0F);
                    setTgtDeg(B_R_KNEE, -34.0F, 0.0F, 0.0F);
                    setTgtDeg(B_L_LEG, -20.0F, 6.0F, -8.0F);
                    setTgtDeg(B_L_KNEE, -24.0F, 0.0F, 0.0F);
                    coilCompressR = 0.85F;
                    coilCompressL = 0.87F;
                }
            }

            case WezaemonBossEntity.ACT_OHSHIKE -> {
                // Driving palm-thrust cyclone dash with forward shoulder extension!
                dampSpeed = 24.0F;
                ribbonWind = 3.8F;
                float u = SmoothAnimMath.easeOutBack(actExact / 7.0F, 0.9F);
                float u01 = Mth.clamp(u, 0.0F, 1.0F);
                tgtPY[B_PELVIS] = -2.2F * u01;
                tgtPZ[B_PELVIS] = -1.4F * u01;
                setTgtDeg(B_PELVIS, -6.0F, -12.0F, -3.0F);
                setSpineDeg(-24.0F * u01, -22.0F * u01, -4.0F * u01);
                setClavicles(4.0F, 22.0F * u, 2.0F, -12.0F * u01);
                setTgtDeg(B_R_ARM, SmoothAnimMath.lerpUnclamped(u, 32.0F, 96.0F), 8.0F, -4.0F);
                setTgtDeg(B_R_FOREARM, Mth.lerp(u01, 60.0F, 8.0F), 0.0F, 0.0F);
                setTgtDeg(B_R_HAND, -64.0F * u01, 0.0F, 0.0F);
                setTgtDeg(B_R_FINGERS, -8.0F, 0.0F, 0.0F);
                setTgtDeg(B_L_ARM, -20.0F * u01, 0.0F, -14.0F);
                setTgtDeg(B_L_FOREARM, 46.0F, 0.0F, 0.0F);
                setTgtDeg(B_R_LEG, 24.0F, -6.0F, 6.0F);
                setTgtDeg(B_R_KNEE, -30.0F, 0.0F, 0.0F);
                setTgtDeg(B_L_LEG, -24.0F, 6.0F, -6.0F);
                setTgtDeg(B_L_KNEE, -18.0F, 0.0F, 0.0F);
                coilCompressR = 0.88F;
                coilCompressL = 1.02F;
            }

            case WezaemonBossEntity.ACT_SUMMON_KIRIN -> {
                // Noble commanding beckon calling forth Kirin!
                dampSpeed = 14.0F;
                ribbonWind = 2.8F;
                float u = SmoothAnimMath.easeInOutCubic(actExact / 14.0F);
                setSpineDeg(8.0F * u, -8.0F * u, 2.0F * u);
                setClavicles(8.0F * u, 10.0F * u, 0.0F, -2.0F);
                setTgtDeg(B_R_ARM, Mth.lerp(u, 20.0F, 84.0F), 18.0F * u, 16.0F * u);
                setTgtDeg(B_R_FOREARM, Mth.lerp(u, 60.0F, 20.0F), 0.0F, 0.0F);
                setTgtDeg(B_R_HAND, -34.0F * u, 0.0F, -20.0F * u);
                setTgtDeg(B_R_FINGERS, -6.0F * u, 0.0F, 0.0F);
                setTgtDeg(B_L_ARM, 16.0F, -8.0F, -6.0F);
                setTgtDeg(B_L_FOREARM, 30.0F, -10.0F, 8.0F);
            }

            case WezaemonBossEntity.ACT_TENKI_YOHOU -> {
                // Skyward Weather-Call Roar: deep coiled compression -> sudden explosive outward shockwave!
                lockHead = true;
                dampSpeed = actExact >= 29.5F ? 30.0F : 16.0F;
                ribbonWind = 5.0F;
                if (actExact < 30.0F) {
                    float c = SmoothAnimMath.easeInOutCubic(actExact / 16.0F);
                    float vib = Mth.sin(exactTick * 2.9F) * 2.2F;
                    tgtPY[B_PELVIS] = -2.6F * c;
                    setTgtDeg(B_PELVIS, -6.0F * c, 0.0F, 0.0F);
                    setSpineDeg(18.0F * c, vib, 0.0F);
                    setTgtDeg(B_NECK, 10.0F * c, -vib * 0.4F, 0.0F);
                    setTgtDeg(B_HEAD, 18.0F * c, -vib * 0.6F, 0.0F);
                    setClavicles(10.0F * c, -12.0F * c, 10.0F * c, -12.0F * c);
                    setTgtDeg(B_R_ARM, 30.0F * c, 0.0F, 52.0F * c);
                    setTgtDeg(B_R_FOREARM, 42.0F * c, 0.0F, 0.0F);
                    setTgtDeg(B_L_ARM, 30.0F * c, 0.0F, -52.0F * c);
                    setTgtDeg(B_L_FOREARM, 42.0F * c, 0.0F, 0.0F);
                    setTgtDeg(B_R_LEG, 16.0F * c, -8.0F, 12.0F * c);
                    setTgtDeg(B_R_KNEE, -26.0F * c, 0.0F, 0.0F);
                    setTgtDeg(B_L_LEG, 16.0F * c, 8.0F, -12.0F * c);
                    setTgtDeg(B_L_KNEE, -26.0F * c, 0.0F, 0.0F);
                    coilCompressR = Mth.lerp(c, 1.0F, 0.85F);
                    coilCompressL = coilCompressR;
                } else {
                    float b = SmoothAnimMath.easeOutBack((actExact - 30.0F) / 6.0F, 1.1F);
                    tgtPY[B_PELVIS] = Mth.lerp(Mth.clamp(b, 0.0F, 1.0F), -2.6F, -0.4F);
                    setSpineDeg(Mth.lerp(Mth.clamp(b, 0.0F, 1.0F), 18.0F, -14.0F), 0.0F, 0.0F);
                    setTgtDeg(B_HEAD, 6.0F, 0.0F, 0.0F);
                    setClavicles(12.0F, 8.0F, 12.0F, 8.0F);
                    setTgtDeg(B_R_ARM, 68.0F, 0.0F, 78.0F);
                    setTgtDeg(B_R_FOREARM, 12.0F, 0.0F, 0.0F);
                    setTgtDeg(B_L_ARM, 68.0F, 0.0F, -78.0F);
                    setTgtDeg(B_L_FOREARM, 12.0F, 0.0F, 0.0F);
                    coilCompressR = 1.06F;
                    coilCompressL = 1.06F;
                }
            }

            case WezaemonBossEntity.ACT_KASAIRYU -> {
                // Two-handed Tachi vertical earth-plunge unleashing Flame Wyrms (BOTH hands locked to hilt!)
                dampSpeed = 26.0F;
                ribbonWind = 3.6F;
                float u = SmoothAnimMath.easeOutCubic(Mth.clamp(actExact / 14.0F, 0.0F, 1.0F));
                tgtPY[B_PELVIS] = -3.2F * u;
                tgtPZ[B_PELVIS] = -1.1F * u;
                setSpineDeg(Mth.lerp(u, 8.0F, -28.0F), 0.0F, 0.0F);
                applyTwoHandEarthPlunge(u);
                setTgtDeg(B_R_LEG, 24.0F * u, -6.0F, 8.0F);
                setTgtDeg(B_R_KNEE, -38.0F * u, 0.0F, 0.0F);
                setTgtDeg(B_L_LEG, -18.0F * u, 6.0F, -8.0F);
                setTgtDeg(B_L_KNEE, -26.0F * u, 0.0F, 0.0F);
                coilCompressR = Mth.lerp(u, 1.0F, 0.84F);
                coilCompressL = Mth.lerp(u, 1.0F, 0.86F);
            }

            case WezaemonBossEntity.ACT_HAI_FUBUKI -> {
                // Imperial Sky-Point summoning Pyroclastic Ash Blizzard!
                dampSpeed = 18.0F;
                ribbonWind = 4.0F;
                float u = SmoothAnimMath.easeOutCubic(actExact / 10.0F);
                setSpineDeg(12.0F * u, 16.0F * u, -4.0F * u);
                setTgtDeg(B_NECK, 6.0F * u, 0.0F, 0.0F);
                setTgtDeg(B_HEAD, 14.0F * u, -6.0F * u, 0.0F);
                setClavicles(16.0F * u, 6.0F * u, -2.0F, -6.0F * u);
                setTgtDeg(B_R_ARM, Mth.lerp(u, 40.0F, 172.0F), 0.0F, 8.0F);
                setTgtDeg(B_R_FOREARM, 6.0F, 0.0F, 0.0F);
                setTgtDeg(B_R_FINGERS, 68.0F, 0.0F, 0.0F);
                setTgtDeg(B_TACHI, 80.0F * u, 0.0F, 0.0F);
                setTgtDeg(B_L_ARM, 18.0F, -10.0F, -12.0F);
                setTgtDeg(B_L_FOREARM, 36.0F, 0.0F, 0.0F);
            }

            case WezaemonBossEntity.ACT_SEITEN_AWAKEN -> {
                // Phase 3 Seiten Taisei Awakening: deep mechanical surge & head thrown skyward!
                lockHead = true;
                dampSpeed = 20.0F;
                ribbonWind = 5.4F;
                float u = SmoothAnimMath.easeOutBack(actExact / 12.0F, 1.0F);
                float u01 = Mth.clamp(u, 0.0F, 1.0F);
                float vib = Mth.sin(exactTick * 3.4F) * 1.8F;
                tgtPY[B_PELVIS] = -1.8F * u01;
                setSpineDeg(16.0F * u01, vib, 0.0F);
                setTgtDeg(B_NECK, 10.0F * u01, 0.0F, 0.0F);
                setTgtDeg(B_HEAD, 16.0F * u01, -vib, 0.0F);
                setClavicles(12.0F * u01, -10.0F * u01, 12.0F * u01, -10.0F * u01);
                setTgtDeg(B_R_ARM, 48.0F * u01, 0.0F, 52.0F * u01);
                setTgtDeg(B_R_FOREARM, 24.0F, 0.0F, 0.0F);
                setTgtDeg(B_L_ARM, 48.0F * u01, 0.0F, -52.0F * u01);
                setTgtDeg(B_L_FOREARM, 24.0F, 0.0F, 0.0F);
                setTgtDeg(B_R_LEG, 16.0F * u01, -6.0F, 10.0F);
                setTgtDeg(B_R_KNEE, -22.0F * u01, 0.0F, 0.0F);
                setTgtDeg(B_L_LEG, 16.0F * u01, 6.0F, -10.0F);
                setTgtDeg(B_L_KNEE, -22.0F * u01, 0.0F, 0.0F);
                coilCompressR = 0.88F;
                coilCompressL = 0.88F;
            }

            case WezaemonBossEntity.ACT_TENSEI -> {
                // EXACT 5-BEAT / 100-TICK TENSEI CHOREOGRAPHY (Driven by synched TENSEI_TICK & TENSEI_RESULT):
                // - Branch A (`PARRIED_BROKEN`): Violent recoil UP to `+80 deg`, blade shattered, staggers backward!
                // - Beat 1 (`0..18`): Burst lunge -> hard brake (`spine -22 deg`, `coil_shin scaleY 1.0 -> 0.88`, hands on scabbard & hilt!)
                // - Beat 2 (`18..44`): Slow commanding Tachi draw (`18..30`, `coil -> 1.0`) -> Jodan-no-Kamae (`30..44`, `+135 deg`!)
                // - Beat 3 (`44..68`): Pull deep `+150 deg` + `±0.8 deg` micro-tremor (`44..60`) -> Dead Calm (`60..68`)!
                // - Beat 4 (`68..82`): 3t Impact stillness -> 4-tick `easeInExpo` vertical cleave (`72..76`: `+150 -> -35 deg`, `spine -45 deg`)
                //   + `6 deg` overshoot & 2-tick elastic brake (`76..78`) + 3-tick delayed ribbon/waist whiplash (`75..82`)!
                // - Beat 5 (`82..100`, Branch B): Chiburi right flick (`82..88`) -> Noto smooth slide (`88..95`) -> Zero-Snap Idle (`95..100`)!
                lockHead = true;
                int tTick = anim.getTenseiTick();
                float tt = (tTick > 0 ? tTick : anim.getActionTick()) + pt;
                int tRes = anim.getTenseiResult();

                if (tRes == WezaemonBossEntity.TENSEI_RES_PARRIED_BROKEN) {
                    // BRANCH A — PARRIED & BROKEN BLADE RECOIL (`+80 deg` violent knock-up & stagger back!)
                    dampSpeed = 38.0F;
                    ribbonWind = 4.8F;
                    float sway = Mth.sin(exactTick * 2.8F) * 4.5F;
                    tgtPY[B_PELVIS] = -1.8F;
                    tgtPZ[B_PELVIS] = 1.6F;
                    setTgtDeg(B_PELVIS, 6.0F, sway, 3.0F);
                    setSpineDeg(24.0F, sway * 1.1F, -4.0F);
                    setTgtDeg(B_NECK, 8.0F, 0.0F, 0.0F);
                    setTgtDeg(B_HEAD, 18.0F, -sway, 4.0F);
                    setClavicles(14.0F, -14.0F, 12.0F, -12.0F);

                    // Arms & shattered Tachi jolted violently UPWARD to +80 deg!
                    setTgtDeg(B_R_ARM, 118.0F, -16.0F, 26.0F);
                    setTgtDeg(B_R_FOREARM, 24.0F, 0.0F, 0.0F);
                    setTgtDeg(B_R_FINGERS, 58.0F, 0.0F, 0.0F);
                    setTgtDeg(B_TACHI, 80.0F, 0.0F, 14.0F);
                    setTgtDeg(B_L_ARM, 96.0F, 18.0F, -28.0F);
                    setTgtDeg(B_L_FOREARM, 30.0F, 0.0F, 0.0F);

                    setTgtDeg(B_R_LEG, 20.0F, -8.0F, 8.0F);
                    setTgtDeg(B_R_KNEE, -26.0F, 0.0F, 0.0F);
                    setTgtDeg(B_L_LEG, -22.0F, 8.0F, -8.0F);
                    setTgtDeg(B_L_KNEE, -24.0F, 0.0F, 0.0F);
                    coilCompressR = 0.88F;
                    coilCompressL = 0.94F;
                } else if (tt < 18.0F) {
                    // BEAT 1 (`0 -> 18`): Explosive dash -> hard brake (`spine -22 deg`, `coil_shin scaleY: 1.0 -> 0.88`)!
                    dampSpeed = 24.0F;
                    ribbonWind = tt < 14.0F ? 5.2F : 3.2F;
                    float brake = SmoothAnimMath.easeOutCubic(Mth.clamp((tt - 6.0F) / 10.0F, 0.0F, 1.0F));
                    tgtPY[B_PELVIS] = Mth.lerp(brake, -1.6F, -3.1F);
                    tgtPZ[B_PELVIS] = Mth.lerp(brake, -1.5F, -0.7F);
                    setTgtDeg(B_PELVIS, -6.0F, 10.0F * brake, -3.0F);
                    setSpineDeg(-22.0F, 24.0F * brake, 3.0F);
                    setTgtDeg(B_NECK, 8.0F, -6.0F * brake, 0.0F);
                    setTgtDeg(B_HEAD, 14.0F, -14.0F * brake, 0.0F);
                    setClavicles(3.0F, 10.0F * brake, -2.0F, 10.0F * brake);

                    // Left hand clamps burgundy scabbard tight; right hand rests poised on sheathed hilt!
                    setTgtDeg(B_SCABBARD, 12.0F, 12.0F, 0.0F);
                    setTgtDeg(B_L_ARM, 32.0F, -14.0F, 8.0F);
                    setTgtDeg(B_L_FOREARM, 44.0F, 0.0F, 0.0F);
                    setTgtDeg(B_L_FINGERS, 64.0F, 0.0F, 0.0F);
                    setTgtDeg(B_R_ARM, 38.0F, 0.0F, -26.0F);
                    setTgtDeg(B_R_FOREARM, 74.0F, 52.0F, 0.0F);
                    setTgtDeg(B_R_FINGERS, 66.0F, 0.0F, 0.0F);

                    setTgtDeg(B_R_LEG, 26.0F, -6.0F, 7.0F);
                    setTgtDeg(B_R_KNEE, -42.0F, 0.0F, 0.0F);
                    setTgtDeg(B_L_LEG, -24.0F, 6.0F, -7.0F);
                    setTgtDeg(B_L_KNEE, -34.0F, 0.0F, 0.0F);
                    // Mechanical spring-coil compression 1.0 -> 0.88 like winding up a steel spring!
                    coilCompressR = Mth.lerp(brake, 1.00F, 0.88F);
                    coilCompressL = Mth.lerp(brake, 1.00F, 0.88F);
                } else if (tt < 30.0F) {
                    // BEAT 2A (`18 -> 30`): Stand tall (`coil 0.88 -> 1.0`) & draw long Tachi in wide commanding arc!
                    dampSpeed = 14.0F;
                    ribbonWind = 4.6F;
                    float p = SmoothAnimMath.smootherstep((tt - 18.0F) / 12.0F);
                    float wideArc = Mth.sin(p * Mth.PI);
                    tgtPY[B_PELVIS] = Mth.lerp(p, -3.1F, -0.4F);
                    tgtPZ[B_PELVIS] = Mth.lerp(p, -0.7F, 0.2F);
                    setTgtDeg(B_PELVIS, Mth.lerp(p, -6.0F, 0.0F), Mth.lerp(p, 10.0F, -6.0F), 0.0F);
                    setSpineDeg(Mth.lerp(p, -22.0F, 4.0F), Mth.lerp(p, 24.0F, -10.0F), -3.0F * wideArc);
                    setTgtDeg(B_NECK, Mth.lerp(p, 8.0F, 2.0F), 0.0F, 0.0F);
                    setTgtDeg(B_HEAD, Mth.lerp(p, 14.0F, -4.0F), Mth.lerp(p, -14.0F, 6.0F), 0.0F);
                    setClavicles(Mth.lerp(p, 3.0F, 10.0F), Mth.lerp(p, 10.0F, -4.0F) + wideArc * 10.0F,
                            Mth.lerp(p, -2.0F, 6.0F), 6.0F);

                    setTgtDeg(B_SCABBARD, Mth.lerp(p, 12.0F, 28.0F), Mth.lerp(p, 12.0F, 6.0F), 0.0F);
                    // Wide commanding unsheathe sweep + wrist flip pointing blade tip skyward!
                    setTgtDeg(B_R_ARM, Mth.lerp(p, 38.0F, 108.0F), -14.0F * wideArc, Mth.lerp(p, -26.0F, 6.0F) + wideArc * 36.0F);
                    setTgtDeg(B_R_FOREARM, Mth.lerp(p, 74.0F, 26.0F), Mth.lerp(p, 52.0F, 0.0F), 0.0F);
                    setTgtDeg(B_R_HAND, Mth.lerp(p, -6.0F, 12.0F), 0.0F, -12.0F * wideArc);
                    setTgtDeg(B_R_FINGERS, 70.0F, 0.0F, 0.0F);
                    setTgtDeg(B_TACHI, Mth.lerp(p, -24.0F, 34.0F), 0.0F, 0.0F);

                    setTgtDeg(B_L_ARM, Mth.lerp(p, 32.0F, 72.0F), Mth.lerp(p, -14.0F, 14.0F), Mth.lerp(p, 8.0F, 12.0F));
                    setTgtDeg(B_L_FOREARM, Mth.lerp(p, 44.0F, 30.0F), 0.0F, 0.0F);
                    setTgtDeg(B_L_FINGERS, 56.0F, 0.0F, 0.0F);

                    setTgtDeg(B_R_LEG, Mth.lerp(p, 26.0F, 10.0F), -6.0F, 7.0F);
                    setTgtDeg(B_R_KNEE, Mth.lerp(p, -42.0F, -12.0F), 0.0F, 0.0F);
                    setTgtDeg(B_L_LEG, Mth.lerp(p, -24.0F, -10.0F), 6.0F, -7.0F);
                    setTgtDeg(B_L_KNEE, Mth.lerp(p, -34.0F, -12.0F), 0.0F, 0.0F);
                    coilCompressR = Mth.lerp(p, 0.88F, 1.00F);
                    coilCompressL = Mth.lerp(p, 0.88F, 1.00F);
                } else if (tt < 44.0F) {
                    // BEAT 2B (`30 -> 44`): BOTH hands clasp tightly onto the Tachi hilt -> straight overhead Jodan-no-Kamae (`+135 deg`)!
                    dampSpeed = 14.0F;
                    ribbonWind = 5.6F; // Ribbons & back waist plates whipped hard backward!
                    float p = SmoothAnimMath.smootherstep((tt - 30.0F) / 14.0F);
                    tgtPY[B_PELVIS] = Mth.lerp(p, -0.4F, -1.6F);
                    tgtPZ[B_PELVIS] = Mth.lerp(p, 0.2F, 0.5F);
                    setTgtDeg(B_PELVIS, -4.0F * p, 0.0F, 0.0F);
                    setSpineDeg(Mth.lerp(p, 4.0F, 10.0F), Mth.lerp(p, -10.0F, 0.0F), 0.0F);
                    setTgtDeg(B_NECK, Mth.lerp(p, 2.0F, -3.0F), 0.0F, 0.0F);
                    // Head lowered slightly so fierce cyan-red eyes glare under Kabuto brow!
                    setTgtDeg(B_HEAD, Mth.lerp(p, -4.0F, -11.0F), 0.0F, 0.0F);

                    // Blend smoothly from Beat 2A draw into exact FK-locked Jodan two-hand grip (`phase = 0.0`)!
                    setClavicles(Mth.lerp(p, 10.0F, 15.0F), Mth.lerp(p, 4.0F, 14.0F),
                            Mth.lerp(p, 6.0F, 15.0F), Mth.lerp(p, 6.0F, 14.0F));
                    setTgtDeg(B_R_ARM,     Mth.lerp(p, 108.0F, 135.0F), 0.0F, Mth.lerp(p, 6.0F, 0.0F));
                    setTgtDeg(B_R_FOREARM, Mth.lerp(p, 26.0F, 20.0F), Mth.lerp(p, 0.0F, 14.0F), 0.0F);
                    setTgtDeg(B_R_HAND,    Mth.lerp(p, 12.0F, 0.0F), 0.0F, 0.0F);
                    setTgtDeg(B_R_FINGERS, 74.0F, 0.0F, 0.0F);
                    setTgtDeg(B_R_THUMB,   38.0F, 0.0F, 0.0F);

                    setTgtDeg(B_L_ARM,     Mth.lerp(p, 72.0F, 92.0F), Mth.lerp(p, 14.0F, 0.0F), Mth.lerp(p, 12.0F, 0.0F));
                    setTgtDeg(B_L_FOREARM, Mth.lerp(p, 30.0F, 65.5F), Mth.lerp(p, 0.0F, -13.0F), 0.0F);
                    setTgtDeg(B_L_HAND,    0.0F, 0.0F, 0.0F);
                    setTgtDeg(B_L_FINGERS, 74.0F, 0.0F, 0.0F);
                    setTgtDeg(B_L_THUMB,   38.0F, 0.0F, 0.0F);

                    setTgtDeg(B_TACHI, Mth.lerp(p, 10.0F, -48.0F), Mth.lerp(p, 0.0F, -23.0F), Mth.lerp(p, 0.0F, 10.0F));

                    setTgtDeg(B_R_LEG, Mth.lerp(p, 10.0F, 16.0F), -6.0F, 9.0F);
                    setTgtDeg(B_R_KNEE, Mth.lerp(p, -12.0F, -24.0F), 0.0F, 0.0F);
                    setTgtDeg(B_L_LEG, Mth.lerp(p, -10.0F, -16.0F), 6.0F, -9.0F);
                    setTgtDeg(B_L_KNEE, Mth.lerp(p, -12.0F, -20.0F), 0.0F, 0.0F);
                    coilCompressR = Mth.lerp(p, 1.00F, 0.94F);
                    coilCompressL = Mth.lerp(p, 1.00F, 0.94F);
                } else if (tt < 68.0F) {
                    // BEAT 3 (`44 -> 68`): Pull deep `+150 deg` behind nape (BOTH hands locked to hilt!) + `±0.8 deg` micro-tremor -> Dead Calm!
                    dampSpeed = 20.0F;
                    boolean deadCalm = tt >= 60.0F;
                    ribbonWind = deadCalm ? 0.45F : 5.8F;
                    float pull = SmoothAnimMath.easeInOutCubic(Mth.clamp((tt - 44.0F) / 16.0F, 0.0F, 1.0F));
                    float tremor = deadCalm ? (Mth.sin(tt * 3.5F) * 0.22F) : (Mth.sin(tt * 3.5F) * 0.80F);

                    tgtPY[B_PELVIS] = -1.6F - pull * 0.9F;
                    tgtPZ[B_PELVIS] = 0.5F + pull * 0.6F;
                    setTgtDeg(B_PELVIS, -5.0F, 0.0F, 0.0F);
                    setSpineDeg(10.0F + pull * 8.0F, 0.0F, 0.0F);
                    setTgtDeg(B_NECK, -3.0F, 0.0F, 0.0F);
                    setTgtDeg(B_HEAD, -11.0F - pull * 4.0F, 0.0F, 0.0F);

                    // Exact FK two-hand grip compressing from Jodan (0.0) -> Max Compression (1.0)!
                    applyTwoHandGrip(pull, tremor, 0.0F);

                    setTgtDeg(B_R_LEG, 16.0F + pull * 5.0F, -6.0F, 9.0F);
                    setTgtDeg(B_R_KNEE, -24.0F - pull * 8.0F, 0.0F, 0.0F);
                    setTgtDeg(B_L_LEG, -16.0F - pull * 4.0F, 6.0F, -9.0F);
                    setTgtDeg(B_L_KNEE, -20.0F - pull * 6.0F, 0.0F, 0.0F);
                    coilCompressR = 0.94F - pull * 0.06F;
                    coilCompressL = 0.94F - pull * 0.06F;
                } else if (tt < 72.0F) {
                    // BEAT 4A (`68 -> 72`): Impact Frame hair-trigger stillness at peak `+150 deg` (BOTH hands welded to hilt!)
                    dampSpeed = 24.0F;
                    ribbonWind = 0.40F;
                    tgtPY[B_PELVIS] = -2.5F;
                    tgtPZ[B_PELVIS] = 1.1F;
                    setTgtDeg(B_PELVIS, -5.0F, 0.0F, 0.0F);
                    setSpineDeg(18.0F, 0.0F, 0.0F);
                    setTgtDeg(B_NECK, -3.0F, 0.0F, 0.0F);
                    setTgtDeg(B_HEAD, -15.0F, 0.0F, 0.0F);
                    applyTwoHandGrip(1.0F, 0.0F, 0.0F);
                    setTgtDeg(B_R_LEG, 21.0F, -6.0F, 9.0F);
                    setTgtDeg(B_R_KNEE, -32.0F, 0.0F, 0.0F);
                    setTgtDeg(B_L_LEG, -20.0F, 6.0F, -9.0F);
                    setTgtDeg(B_L_KNEE, -26.0F, 0.0F, 0.0F);
                    coilCompressR = 0.88F;
                    coilCompressL = 0.88F;
                } else if (tt < 82.0F) {
                    // BEAT 4B (`72 -> 76` EXACT 4-TICK `easeInExpo` TWO-HANDED CLEAVE + `76 -> 78` 6-DEG OVERSHOOT + `78 -> 82` LOW HOLD!)
                    float slashU = Mth.clamp((tt - 72.0F) / 4.0F, 0.0F, 1.0F);
                    float e = easeInExpo(slashU);
                    float overshootDeg = (tt >= 76.0F && tt < 78.0F)
                            ? (-6.0F * Mth.sin(((tt - 76.0F) / 2.0F) * Mth.PI))
                            : 0.0F;
                    float holdTremor = tt >= 78.0F ? Mth.sin(tt * 3.2F) * 0.55F : 0.0F;

                    dampSpeed = tt < 78.0F ? 92.0F : 22.0F;
                    ribbonWind = tt < 75.0F ? 1.8F : 5.2F;
                    if (tt >= 75.0F) {
                        tenseiWhiplash = Mth.sin(Mth.clamp((tt - 75.0F) / 7.0F, 0.0F, 1.0F) * Mth.PI);
                    }

                    tgtPY[B_PELVIS] = Mth.lerp(e, -2.5F, -3.6F);
                    tgtPZ[B_PELVIS] = Mth.lerp(e, 1.1F, -2.4F);
                    setTgtDeg(B_PELVIS, Mth.lerp(e, -5.0F, -12.0F), 0.0F, 0.0F);
                    // Spine plunges forward to EXACT `-45 deg`!
                    setSpineDeg(Mth.lerp(e, 18.0F, -45.0F) + overshootDeg * 0.35F, 0.0F, 0.0F);
                    setTgtDeg(B_NECK, Mth.lerp(e, -3.0F, 16.0F), 0.0F, 0.0F);
                    setTgtDeg(B_HEAD, Mth.lerp(e, -15.0F, 22.0F), 0.0F, 0.0F);

                    // Both hands stay LOCKED ONTO THE HILT sweeping cleanly from COMPRESS (1.0) -> MID (2.0) -> LOW FINISH (3.0)!
                    applyTwoHandGrip(1.0F + e * 2.0F, holdTremor, overshootDeg);

                    // Right leg stomps strongly forward into anchor stance!
                    setTgtDeg(B_R_LEG, Mth.lerp(e, 21.0F, 34.0F), -6.0F, 10.0F);
                    setTgtDeg(B_R_KNEE, Mth.lerp(e, -32.0F, -46.0F), 0.0F, 0.0F);
                    setTgtDeg(B_L_LEG, Mth.lerp(e, -20.0F, -28.0F), 6.0F, -10.0F);
                    setTgtDeg(B_L_KNEE, Mth.lerp(e, -26.0F, -24.0F), 0.0F, 0.0F);
                    coilCompressR = Mth.lerp(e, 0.88F, 0.82F);
                    coilCompressL = Mth.lerp(e, 0.88F, 0.90F);
                } else if (tt < 88.0F) {
                    // BEAT 5A (`82 -> 88` — CHIBURI): Stand tall majestically + crisp diagonal right Tachi flick!
                    dampSpeed = 16.0F;
                    ribbonWind = 2.0F;
                    float p = SmoothAnimMath.smootherstep((tt - 82.0F) / 6.0F);
                    float flick = SmoothAnimMath.easeOutBack(Mth.clamp((tt - 83.5F) / 3.8F, 0.0F, 1.0F), 1.1F);
                    tgtPY[B_PELVIS] = Mth.lerp(p, -3.6F, 0.0F);
                    tgtPZ[B_PELVIS] = Mth.lerp(p, -2.4F, 0.0F);
                    setTgtDeg(B_PELVIS, Mth.lerp(p, -12.0F, 0.0F), Mth.lerp(p, -8.0F, -4.0F), 0.0F);
                    setSpineDeg(Mth.lerp(p, -45.0F, 2.0F), Mth.lerp(p, -10.0F, -8.0F), 0.0F);
                    setTgtDeg(B_NECK, Mth.lerp(p, 16.0F, 0.0F), 0.0F, 0.0F);
                    setTgtDeg(B_HEAD, Mth.lerp(p, 22.0F, 0.0F), 6.0F * p, 0.0F);
                    setClavicles(Mth.lerp(p, -10.0F, 4.0F), Mth.lerp(p, 18.0F, -4.0F),
                            Mth.lerp(p, -10.0F, 0.0F), 4.0F);

                    // Crisp right-hand diagonal flick shaking light droplets off the blade (Zero-Snap from LOW FINISH!)
                    setTgtDeg(B_R_ARM, Mth.lerp(p, 22.0F, 42.0F), SmoothAnimMath.lerpUnclamped(flick, 0.0F, -36.0F),
                            SmoothAnimMath.lerpUnclamped(flick, 0.0F, 46.0F));
                    setTgtDeg(B_R_FOREARM, Mth.lerp(p, 42.5F, 24.0F), Mth.lerp(p, 24.0F, 0.0F), 0.0F);
                    setTgtDeg(B_R_HAND, -8.0F * p, -14.0F * flick, 12.0F * flick);
                    setTgtDeg(B_R_FINGERS, 66.0F, 0.0F, 0.0F);
                    setTgtDeg(B_TACHI, SmoothAnimMath.lerpUnclamped(flick, -57.5F, -16.0F), Mth.lerp(p, -26.0F, -16.0F), 26.0F);

                    // Left hand releases lower hilt and returns cleanly to burgundy scabbard
                    setTgtDeg(B_L_ARM, Mth.lerp(p, -5.5F, 24.0F), Mth.lerp(p, 0.0F, -12.0F), Mth.lerp(p, -8.0F, 6.0F));
                    setTgtDeg(B_L_FOREARM, Mth.lerp(p, 66.0F, 38.0F), Mth.lerp(p, -41.0F, 0.0F), 0.0F);
                    setTgtDeg(B_L_FINGERS, 46.0F, 0.0F, 0.0F);

                    setTgtDeg(B_R_LEG, Mth.lerp(p, 34.0F, 0.0F), -4.0F, 3.0F);
                    setTgtDeg(B_R_KNEE, Mth.lerp(p, -46.0F, -3.0F), 0.0F, 0.0F);
                    setTgtDeg(B_L_LEG, Mth.lerp(p, -28.0F, 0.0F), 4.0F, -3.0F);
                    setTgtDeg(B_L_KNEE, Mth.lerp(p, -24.0F, -4.0F), 0.0F, 0.0F);
                    coilCompressR = Mth.lerp(p, 0.82F, 1.00F);
                    coilCompressL = Mth.lerp(p, 0.90F, 1.00F);
                } else if (tt < 95.0F) {
                    // BEAT 5B (`88 -> 95` — NOTO): Rest blade spine on burgundy scabbard mouth & glide smoothly home!
                    dampSpeed = 16.0F;
                    ribbonWind = 1.4F;
                    float n = SmoothAnimMath.smootherstep((tt - 88.0F) / 7.0F);
                    setSpineDeg(Mth.lerp(n, 2.0F, 0.0F), Mth.lerp(n, -8.0F, 14.0F), 0.0F);
                    setClavicles(Mth.lerp(n, 4.0F, 2.0F), Mth.lerp(n, -4.0F, 8.0F), 0.0F, 6.0F);
                    setTgtDeg(B_SCABBARD, Mth.lerp(n, 24.0F, 14.0F), Mth.lerp(n, 8.0F, 14.0F), 0.0F);

                    setTgtDeg(B_R_ARM, Mth.lerp(n, 42.0F, 34.0F), Mth.lerp(n, -36.0F, 0.0F), Mth.lerp(n, 46.0F, -24.0F));
                    setTgtDeg(B_R_FOREARM, Mth.lerp(n, 24.0F, 74.0F), Mth.lerp(n, 0.0F, 52.0F), 0.0F);
                    setTgtDeg(B_R_HAND, -6.0F, 0.0F, -10.0F * n);
                    setTgtDeg(B_R_FINGERS, Mth.lerp(n, 66.0F, 52.0F), 0.0F, 0.0F);
                    setTgtDeg(B_TACHI, Mth.lerp(n, -16.0F, -24.0F), 0.0F, 0.0F);

                    setTgtDeg(B_L_ARM, 28.0F, -12.0F, 6.0F);
                    setTgtDeg(B_L_FOREARM, 42.0F, 0.0F, 0.0F);
                    setTgtDeg(B_L_FINGERS, 58.0F, 0.0F, 0.0F);
                    setTgtDeg(B_R_LEG, -1.5F, -5.0F, 2.8F);
                    setTgtDeg(B_R_KNEE, -3.0F, 0.0F, 0.0F);
                    setTgtDeg(B_L_LEG, 2.0F, 5.0F, -2.8F);
                    setTgtDeg(B_L_KNEE, -4.5F, 0.0F, 0.0F);
                } else {
                    // BEAT 5C (`95 -> 100` — THU THẾ): Zero-Snap lift of open right palm across chest straight into Idle!
                    dampSpeed = 14.0F;
                    ribbonWind = 1.1F;
                    float s = SmoothAnimMath.smootherstep((tt - 95.0F) / 5.0F);
                    setSpineDeg(0.0F, Mth.lerp(s, 14.0F, 2.5F), 0.0F);
                    setClavicles(1.0F, Mth.lerp(s, 8.0F, 3.5F), 0.0F, Mth.lerp(s, 6.0F, 1.5F));
                    setTgtDeg(B_SCABBARD, Mth.lerp(s, 14.0F, 28.0F), Mth.lerp(s, 14.0F, 6.0F), 0.0F);

                    setTgtDeg(B_R_ARM, Mth.lerp(s, 34.0F, 16.0F), 0.0F, Mth.lerp(s, -24.0F, -6.5F));
                    setTgtDeg(B_R_FOREARM, Mth.lerp(s, 74.0F, 78.0F), Mth.lerp(s, 52.0F, 54.0F), -8.0F * s);
                    setTgtDeg(B_R_HAND, -6.0F, 0.0F, Mth.lerp(s, -10.0F, -18.0F));
                    setTgtDeg(B_R_FINGERS, Mth.lerp(s, 52.0F, 3.0F), 0.0F, 0.0F);
                    setTgtDeg(B_R_THUMB, 2.0F, 0.0F, 0.0F);

                    setTgtDeg(B_L_ARM, Mth.lerp(s, 28.0F, 12.0F), 0.0F, Mth.lerp(s, 6.0F, -4.0F));
                    setTgtDeg(B_L_FOREARM, Mth.lerp(s, 42.0F, 26.0F), -10.0F * s, 8.0F * s);
                    setTgtDeg(B_L_HAND, 8.0F, 0.0F, 8.0F);
                    setTgtDeg(B_L_FINGERS, Mth.lerp(s, 58.0F, 18.0F), 0.0F, 0.0F);
                    setTgtDeg(B_R_LEG, -1.5F, -5.0F, 2.8F);
                    setTgtDeg(B_R_KNEE, -3.0F, 0.0F, 0.0F);
                    setTgtDeg(B_L_LEG, 2.0F, 5.0F, -2.8F);
                    setTgtDeg(B_L_KNEE, -4.5F, 0.0F, 0.0F);
                }
            }

            case WezaemonBossEntity.ACT_STUNNED -> {
                // Organic staggered stagger sway with slack clavicles & rhythmic dizzy breathing!
                lockHead = true;
                dampSpeed = 12.0F;
                float sway = Mth.sin(timeSec * 4.6F);
                float sway2 = Mth.cos(timeSec * 2.3F);
                tgtPX[B_PELVIS] = sway * 0.45F;
                tgtPY[B_PELVIS] = -2.6F + Math.abs(sway) * 0.35F;
                setTgtDeg(B_PELVIS, -6.0F, sway2 * 4.0F, sway * 2.5F);
                setSpineDeg(-22.0F + breath * 2.5F, sway2 * 5.0F, sway * 4.5F);
                setTgtDeg(B_NECK, -10.0F, 0.0F, -sway * 2.0F);
                setTgtDeg(B_HEAD, -16.0F + breath * 2.0F, -sway * 6.0F, -sway * 3.0F);
                setClavicles(-6.0F, 6.0F, -6.0F, 6.0F);
                setTgtDeg(B_R_ARM, 14.0F, 0.0F, 18.0F + sway * 3.0F);
                setTgtDeg(B_R_FOREARM, 20.0F, 0.0F, 0.0F);
                setTgtDeg(B_L_ARM, 14.0F, 0.0F, -18.0F + sway * 3.0F);
                setTgtDeg(B_L_FOREARM, 20.0F, 0.0F, 0.0F);
                setTgtDeg(B_R_LEG, 18.0F, -6.0F, 6.0F);
                setTgtDeg(B_R_KNEE, -28.0F, 0.0F, 0.0F);
                setTgtDeg(B_L_LEG, 14.0F, 6.0F, -6.0F);
                setTgtDeg(B_L_KNEE, -24.0F, 0.0F, 0.0F);
                coilCompressR = 0.90F;
                coilCompressL = 0.91F;
            }

            case WezaemonBossEntity.ACT_CLEAR_SKY_FINALE -> {
                // Peaceful majestic Clear Sky Finale: upright contrapposto, reaching slim open palm to catch a sakura petal!
                lockHead = true;
                dampSpeed = 7.2F;
                ribbonWind = 1.4F;
                float ft = anim.getFinaleTicks() + pt;
                float reach = SmoothAnimMath.smootherstep((ft - 10.0F) / 36.0F);
                float close = SmoothAnimMath.smootherstep((ft - 54.0F) / 22.0F);
                tgtPY[B_PELVIS] = breath * 0.18F;
                setSpineDeg(5.0F * reach + breath * 1.0F, 7.0F * reach, -2.0F * reach);
                setTgtDeg(B_NECK, Mth.lerp(close, 5.0F * reach, -2.0F), 2.0F * reach, 0.0F);
                setTgtDeg(B_HEAD, Mth.lerp(close, 12.0F * reach, -6.0F), 3.0F * reach, -2.0F * close);
                setClavicles(4.0F * reach, 8.0F * reach, 0.0F, 0.0F);
                setTgtDeg(B_R_ARM, Mth.lerp(reach, 16.0F, 58.0F), 6.0F * reach, -6.0F * reach);
                setTgtDeg(B_R_FOREARM, Mth.lerp(reach, 34.0F, 24.0F), 14.0F * reach, 0.0F);
                setTgtDeg(B_R_HAND, -16.0F * reach, -10.0F * reach, -142.0F * reach);
                setTgtDeg(B_R_FINGERS, Mth.lerp(close, -8.0F, 68.0F), 0.0F, 0.0F);
                setTgtDeg(B_R_THUMB, Mth.lerp(close, -8.0F, 34.0F), 0.0F, 0.0F);
                setTgtDeg(B_L_ARM, 12.0F, 0.0F, -4.0F);
                setTgtDeg(B_L_FOREARM, 26.0F, -10.0F, 8.0F);
                setTgtDeg(B_L_FINGERS, 16.0F, 0.0F, 0.0F);
            }
        }

        // Apply spring-coil compression cleanly to both coil shin bones
        tgtSY[B_R_COIL] = Mth.clamp(coilCompressR, 0.78F, 1.08F);
        tgtSY[B_L_COIL] = Mth.clamp(coilCompressL, 0.78F, 1.08F);

        // Velocity-driven secondary physics for armor tassets, pauldrons & scabbard!
        float curTorsoYaw = tgtY[B_ABDOMEN] + tgtY[B_TORSO] + tgtY[B_CHEST];
        float rawYawVel = dtSec > 0.0005F ? Mth.clamp((curTorsoYaw - anim.clientPrevTorsoYaw) / dtSec, -14.0F, 14.0F) : 0.0F;
        anim.clientPrevTorsoYaw = curTorsoYaw;
        anim.clientTorsoYawVel = SmoothAnimMath.expDamp(anim.clientTorsoYawVel, rawYawVel, 8.0F, dtSec);
        float swirlDrag = anim.clientTorsoYawVel;

        // Dynamic front/side/back hip tasset flare (never clips rising thighs, trails behind spin!)
        float maxThighForward = Math.max(0.0F, Math.max(tgtX[B_R_LEG], tgtX[B_L_LEG]));
        float maxThighBack = Math.max(0.0F, Math.max(-tgtX[B_R_LEG], -tgtX[B_L_LEG]));
        tgtX[B_WAIST_FRONT] = Math.min(0.46F, maxThighForward * 0.65F + moveSpd * 0.08F);
        tgtZ[B_WAIST_FRONT] = Mth.clamp(-swirlDrag * 0.035F, -0.22F, 0.22F);

        float backBillow = (2.5F + moveSpd * 10.0F + ribbonWind * 2.6F + tenseiWhiplash * 26.0F) * Mth.DEG_TO_RAD + maxThighBack * 0.42F;
        tgtX[B_WAIST_B1] = backBillow * 0.85F;
        tgtX[B_WAIST_B2] = backBillow * 0.72F + Mth.sin(timeSec * 5.2F) * 0.025F * ribbonWind;
        tgtX[B_WAIST_B3] = backBillow * 0.58F + Mth.sin(timeSec * 5.2F - 0.8F) * 0.035F * ribbonWind;
        tgtY[B_WAIST_B1] = Mth.clamp(-swirlDrag * 0.025F, -0.18F, 0.18F);
        tgtY[B_WAIST_B2] = Mth.clamp(-swirlDrag * 0.032F, -0.22F, 0.22F);
        tgtY[B_WAIST_B3] = Mth.clamp(-swirlDrag * 0.040F, -0.26F, 0.26F);

        tgtZ[B_WAIST_L] = -moveSpd * 0.12F - Math.max(0.0F, -tgtZ[B_L_LEG]) * 0.55F + Mth.clamp(-swirlDrag * 0.02F, -0.14F, 0.14F);
        tgtZ[B_WAIST_R] =  moveSpd * 0.12F + Math.max(0.0F,  tgtZ[B_R_LEG]) * 0.55F + Mth.clamp(-swirlDrag * 0.02F, -0.14F, 0.14F);

        // Scabbard trails behind body turns & leg stride softly
        tgtX[B_SCABBARD] += Mth.clamp(maxThighBack * 0.25F, 0.0F, 0.22F);
        tgtY[B_SCABBARD] += Mth.clamp(-swirlDrag * 0.04F, -0.24F, 0.24F);

        // Dynamic sode pauldron flare outward & slightly back when raising arms!
        float rArmLift = Math.max(0.0F, tgtX[B_R_ARM]);
        float lArmLift = Math.max(0.0F, tgtX[B_L_ARM]);
        tgtZ[B_SODE_R] =  Math.min(0.48F, rArmLift * 0.16F + Math.max(0.0F,  tgtZ[B_R_CLAVICLE]) * 0.35F);
        tgtZ[B_SODE_L] = -Math.min(0.48F, lArmLift * 0.16F + Math.max(0.0F, -tgtZ[B_L_CLAVICLE]) * 0.35F);

        // Smooth Head-Tracking distributed across neck (35%) & head (65%) when not locked by dramatic cinematics
        EntityModelData modelData = state.getData(DataTickets.ENTITY_MODEL_DATA);
        float targetHeadYaw = (!lockHead && modelData != null) ? Mth.clamp(Mth.wrapDegrees(modelData.netHeadYaw()), -42.0F, 42.0F) : 0.0F;
        float targetHeadPitch = (!lockHead && modelData != null) ? Mth.clamp(Mth.wrapDegrees(modelData.headPitch()), -18.0F, 22.0F) : 0.0F;
        anim.clientTrackedYawDeg = SmoothAnimMath.expDampAngle(anim.clientTrackedYawDeg, targetHeadYaw, 10.5F, dtSec);
        anim.clientTrackedPitchDeg = SmoothAnimMath.expDamp(anim.clientTrackedPitchDeg, targetHeadPitch, 10.5F, dtSec);
        anim.clientHeadWeight = SmoothAnimMath.expDamp(anim.clientHeadWeight, lockHead ? 0.0F : 1.0F, 9.0F, dtSec);
        float hw = SmoothAnimMath.smoothstep(anim.clientHeadWeight);
        if (hw > 0.005F) {
            float hy = anim.clientTrackedYawDeg * Mth.DEG_TO_RAD * hw;
            float hp = anim.clientTrackedPitchDeg * Mth.DEG_TO_RAD * hw;
            tgtY[B_NECK] += hy * 0.35F;
            tgtX[B_NECK] += hp * 0.35F;
            tgtY[B_HEAD] += hy * 0.65F;
            tgtX[B_HEAD] += hp * 0.65F;
        }

        // Prevent backward 360-degree unwinding when exiting ACT_REAR_SPIN!
        if (act != WezaemonBossEntity.ACT_REAR_SPIN && Math.abs(anim.rigRotY[B_PELVIS]) > Mth.PI) {
            anim.rigRotY[B_PELVIS] = Mth.wrapDegrees(anim.rigRotY[B_PELVIS] * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
        }

        // Apply 4-Tier Hierarchical Kinetic Chain Damping!
        boolean firstInit = !anim.rigInitialized;
        anim.rigInitialized = true;
        for (int i = 0; i < WezaemonBossEntity.RIG_BONE_COUNT; i++) {
            float alpha = firstInit
                    ? 1.0F
                    : SmoothAnimMath.expDampFactor(dampSpeed * BONE_TIER_MULT[i], dtSec);
            anim.rigRotX[i]   += (tgtX[i]  - anim.rigRotX[i])   * alpha;
            anim.rigRotY[i]   += (tgtY[i]  - anim.rigRotY[i])   * alpha;
            anim.rigRotZ[i]   += (tgtZ[i]  - anim.rigRotZ[i])   * alpha;
            anim.rigPosX[i]   += (tgtPX[i] - anim.rigPosX[i])   * alpha;
            anim.rigPosY[i]   += (tgtPY[i] - anim.rigPosY[i])   * alpha;
            anim.rigPosZ[i]   += (tgtPZ[i] - anim.rigPosZ[i])   * alpha;
            anim.rigScaleY[i] = firstInit
                    ? tgtSY[i]
                    : anim.rigScaleY[i] + (tgtSY[i] - anim.rigScaleY[i]) * alpha;

            GeoBone bone = getAnimationProcessor().getBone(BONE_NAMES[i]);
            if (bone != null) {
                bone.setRotX(anim.rigRotX[i]);
                bone.setRotY(anim.rigRotY[i]);
                bone.setRotZ(anim.rigRotZ[i]);
                if (i == B_PELVIS) {
                    bone.setPosX(anim.rigPosX[i]);
                    bone.setPosY(anim.rigPosY[i]);
                    bone.setPosZ(anim.rigPosZ[i]);
                } else if (i == B_R_COIL || i == B_L_COIL) {
                    bone.setScaleY(anim.rigScaleY[i]);
                }
            }
        }

        // 2 Flowing 4-Segment Cyan Spirit Ribbons behind Nape (velocity-coupled sway + 3-tick Tensei whiplash, NEVER clipping Kabuto!)
        float waveFreq = 3.1F + ribbonWind * 1.35F;
        float ampY = (8.0F + ribbonWind * 3.8F) * Mth.DEG_TO_RAD;
        float ampX = (3.8F + ribbonWind * 1.5F) * Mth.DEG_TO_RAD;
        float baseDrapeSeg0 = Mth.clamp(18.0F - ribbonWind * 2.2F - tenseiWhiplash * 12.0F, 3.0F, 18.0F) * Mth.DEG_TO_RAD;
        float baseDrapeTail = Mth.clamp(5.0F - ribbonWind * 0.6F - tenseiWhiplash * 3.0F, 1.5F, 5.0F) * Mth.DEG_TO_RAD;
        float ribbonYawLag = Mth.clamp(-swirlDrag * 0.045F, -0.32F, 0.32F);
        float whipOutY = tenseiWhiplash * 0.58F;

        for (int s = 0; s < 4; s++) {
            float phaseL = timeSec * waveFreq - s * 0.68F;
            float phaseR = timeSec * waveFreq - s * 0.68F + 1.15F;
            float segGain = 0.72F + s * 0.24F;
            float drapeX = (s == 0 ? baseDrapeSeg0 : baseDrapeTail);

            GeoBone bl = getAnimationProcessor().getBone(RIBBON_LEFT[s]);
            if (bl != null) {
                bl.setRotX(Math.max(0.02F, drapeX + Mth.sin(phaseL) * ampX * segGain));
                bl.setRotY((s == 0 ? -0.14F - whipOutY : -whipOutY * 0.35F) + Mth.cos(phaseL * 0.85F) * ampY * segGain + ribbonYawLag * segGain);
                bl.setRotZ(Mth.sin(phaseL * 0.6F) * 0.13F * segGain + whipOutY * 0.25F);
            }
            GeoBone br = getAnimationProcessor().getBone(RIBBON_RIGHT[s]);
            if (br != null) {
                br.setRotX(Math.max(0.02F, drapeX + Mth.sin(phaseR) * ampX * segGain));
                br.setRotY((s == 0 ? 0.14F + whipOutY : whipOutY * 0.35F) - Mth.cos(phaseR * 0.85F) * ampY * segGain + ribbonYawLag * segGain);
                br.setRotZ(-Mth.sin(phaseR * 0.6F) * 0.13F * segGain - whipOutY * 0.25F);
            }
        }
    }
}
