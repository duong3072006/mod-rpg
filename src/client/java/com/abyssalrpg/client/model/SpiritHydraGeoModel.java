package com.abyssalrpg.client.model;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.entity.mythic.HydraBossEntity;
import com.abyssalrpg.util.SmoothAnimMath;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;
import software.bernie.geckolib.renderer.GeoRenderer;

/**
 * GeckoLib 4.8.3 GeoModel cho Boss Spirit Hydra 4 Đầu:
 * - Quy tắc vàng #1 (Phase Offset): 4 cổ có độ lệch pha độc lập 0.15s–0.25s khi tracking mục tiêu.
 * - Quy tắc vàng #2 (Clamp Pitch chuẩn dấu GeckoLib 4.8.3):
 *   Trong GeckoLib Java `GeoBone.setRotX(rad)`:
 *     + Dương (+rad) -> NGẨNG ĐẦU LÊN (+Y)
 *     + Âm (-rad) -> CÚI ĐẦU XUỐNG (-Y)
 *   `modelData.headPitch()` mang giá trị `-entity.getXRot()` (nhìn xuống đất = âm).
 *   -> Kẹp cứng góc nhìn xuống `clampedLookDownDeg <= +15.0°` (`Mth.clamp(lookDownDeg, -22.0f, 15.0f)`),
 *      đồng thời bù nâng nhẹ giữ 4 mõm luôn song song mặt đất (cách mặt đất >= 4–10 blocks), KHÔNG BAO GIỜ cắm xuống cỏ!
 * - Khi đang thi triển skill / ngủ / phản đòn / tái sinh (`isHeadLockedByAnimation`), nhả hoàn toàn cho keyframe Blockbench.
 */
public class SpiritHydraGeoModel extends GeoModel<HydraBossEntity> {
    private static final ResourceLocation MODEL =
            AbyssalRpgMod.id("geo/entity/spirit_hydra.geo.json");
    private static final ResourceLocation ANIMATION =
            AbyssalRpgMod.id("animations/entity/spirit_hydra.animation.json");
    private static final ResourceLocation TEX_NORMAL =
            AbyssalRpgMod.id("textures/entity/spirit_hydra.png");
    private static final ResourceLocation TEX_ENRAGED =
            AbyssalRpgMod.id("textures/entity/spirit_hydra_enraged.png");

    private static final float[] HEAD_PHASE_RAD = { 0.0f, 1.35f, 2.75f, 4.15f };
    // Góc Yaw tĩnh của từng cổ + head_orient trong spirit_hydra.geo.json (neck_1..4 + head_orient_1..4)
    private static final float[] HEAD_STATIC_YAW_DEG = { -33.0f, -12.5f, +12.5f, +33.0f };
    private static final String[][] NECK_SEG_BONES = {
            {"neck_1_seg_1", "neck_1_seg_2", "neck_1_seg_3", "neck_1_seg_4", "neck_1_seg_5", "neck_1_seg_6"},
            {"neck_2_seg_1", "neck_2_seg_2", "neck_2_seg_3", "neck_2_seg_4", "neck_2_seg_5", "neck_2_seg_6"},
            {"neck_3_seg_1", "neck_3_seg_2", "neck_3_seg_3", "neck_3_seg_4", "neck_3_seg_5", "neck_3_seg_6"},
            {"neck_4_seg_1", "neck_4_seg_2", "neck_4_seg_3", "neck_4_seg_4", "neck_4_seg_5", "neck_4_seg_6"}
    };
    private final double[] anchorScratch = new double[3];

    @Override
    public ResourceLocation getModelResource(HydraBossEntity animatable, GeoRenderer<HydraBossEntity> renderer) {
        return MODEL;
    }

    @Override
    @Deprecated
    public ResourceLocation getModelResource(HydraBossEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(HydraBossEntity animatable, GeoRenderer<HydraBossEntity> renderer) {
        return animatable.isEnragedVisual() ? TEX_ENRAGED : TEX_NORMAL;
    }

    @Override
    @Deprecated
    public ResourceLocation getTextureResource(HydraBossEntity animatable) {
        return animatable.isEnragedVisual() ? TEX_ENRAGED : TEX_NORMAL;
    }

    @Override
    public ResourceLocation getAnimationResource(HydraBossEntity animatable) {
        return ANIMATION;
    }

    @Override
    public void setCustomAnimations(HydraBossEntity animatable, long instanceId,
                                    AnimationState<HydraBossEntity> animationState) {
        super.setCustomAnimations(animatable, instanceId, animationState);

        EntityModelData modelData = animationState.getData(DataTickets.ENTITY_MODEL_DATA);
        float safeNetYawDeg = (modelData != null) ? Mth.clamp(Mth.wrapDegrees(modelData.netHeadYaw()), -36.0f, 36.0f) : 0.0f;
        // EntityModelData.headPitch() = -entity.xRot (âm = nhìn xuống, dương = nhìn lên)
        // Đổi về góc nhìn xuống chuẩn Minecraft (+ = cúi xuống, - = ngẩng lên) và kẹp cứng tối đa +15°!
        float rawLookDownDeg = (modelData != null) ? -Mth.wrapDegrees(modelData.headPitch()) : 0.0f;
        float clampedLookDownDeg = Mth.clamp(rawLookDownDeg, -22.0f, 15.0f);

        float partialTick = animationState.getPartialTick();
        float dtSec = animatable.consumeClientAnimDtSec(partialTick);
        float time = (float) SmoothAnimMath.exactTime(animatable.tickCount, partialTick);
        int regenHead = animatable.getRegenHeadIndex();
        boolean isRegenSkill = animatable.getSkillState() == HydraBossEntity.SkillState.HYDRA_REGENERATION;
        boolean isFlameRoar = animatable.getSkillState() == HydraBossEntity.SkillState.QUAD_SOUL_FLAME_ROAR;
        float trackBlend = isFlameRoar ? animatable.getFlameRoarTrackBlend(partialTick) : 0.0f;
        float bodyYawDeg = SmoothAnimMath.rotLerp(partialTick, animatable.yBodyRotO, animatable.yBodyRot);

        for (int i = 0; i < HydraBossEntity.HEAD_COUNT; i++) {
            GeoBone neck = getAnimationProcessor().getBone(HydraBossEntity.NECK_BONES[i]);
            GeoBone head = getAnimationProcessor().getBone(HydraBossEntity.HEAD_BONES[i]);
            GeoBone stump = getAnimationProcessor().getBone(HydraBossEntity.STUMP_BONES[i]);

            if (neck != null) {
                neck.setHidden(false);
                neck.setChildrenHidden(false);
            }
            if (head != null) {
                head.setHidden(false);
                head.setTrackingMatrices(true);
            }
            if (stump != null) {
                stump.setHidden(true);
                stump.setTrackingMatrices(false);
            }

            boolean regenThisHead = (regenHead == i && isRegenSkill);
            boolean locked = isFlameRoar || regenThisHead || animatable.isHeadLockedByAnimation(i);
            animatable.stepClientHeadTracking(i, safeNetYawDeg, clampedLookDownDeg, locked, regenThisHead, dtSec);

            // Cúi rũ cổ mượt khi Tái Sinh Đầu Rồng (không giật khung hình, 0 cấp phát String!)
            float droopBlend = SmoothAnimMath.smoothstep(animatable.getClientRegenDroopBlend(i));
            if (droopBlend > 0.002f) {
                String[] segs = NECK_SEG_BONES[i];
                float droopRad = 0.14f * droopBlend;
                for (int s = 0; s < segs.length; s++) {
                    GeoBone seg = getAnimationProcessor().getBone(segs[s]);
                    if (seg != null) {
                        seg.setRotX(seg.getRotX() - droopRad);
                    }
                }
                if (regenThisHead) {
                    continue;
                }
            }

            // Khi đang thi triển Tứ Long Oan Hồn Hống -> từng đầu i bám mượt 60+ FPS (0 cấp phát Vec3/String!)
            if (isFlameRoar) {
                LivingEntity headTarget = animatable.getFlameRoarTarget(i);
                if (headTarget == null) headTarget = animatable.getTarget();
                if (headTarget != null && headTarget.isAlive() && trackBlend > 0.01f) {
                    animatable.fillApproxHeadAnchor(i, partialTick, anchorScratch);
                    double tx = SmoothAnimMath.lerp(partialTick, headTarget.xo, headTarget.getX()) - anchorScratch[0];
                    double ty = (SmoothAnimMath.lerp(partialTick, headTarget.yo, headTarget.getY())
                            + Math.max(0.5, headTarget.getBbHeight() * 0.55)) - anchorScratch[1];
                    double tz = SmoothAnimMath.lerp(partialTick, headTarget.zo, headTarget.getZ()) - anchorScratch[2];
                    double horiz = Math.hypot(tx, tz);

                    float targetYawDeg = (horiz > 1e-3)
                            ? (float) (Mth.atan2(tz, tx) * Mth.RAD_TO_DEG) - 90.0f
                            : bodyYawDeg;
                    // Hệ dấu GeckoLib đã kiểm chứng: rotY = bodyYaw - targetYaw
                    float desiredBoneYawDeg = Mth.wrapDegrees(bodyYawDeg - targetYawDeg);
                    float deltaYawDeg = Mth.clamp(Mth.wrapDegrees(desiredBoneYawDeg - HEAD_STATIC_YAW_DEG[i]), -75.0f, 75.0f);

                    // Góc cúi xuống dương (+ = mục tiêu thấp hơn mõm), kẹp cứng tối đa 45° tránh gãy gập cổ!
                    float rawPitchDownDeg = (float) (Mth.atan2(-ty, Math.max(0.35, horiz)) * Mth.RAD_TO_DEG);
                    float clampedPitchDownDeg = Mth.clamp(rawPitchDownDeg, -26.0f, 45.0f);

                    float neckYawEachRad = ((deltaYawDeg * 0.55f * trackBlend) / 4.0f) * Mth.DEG_TO_RAD;
                    float neckPitchUpEachRad = ((-clampedPitchDownDeg * 0.40f * trackBlend) / 4.0f) * Mth.DEG_TO_RAD;
                    String[] segs = NECK_SEG_BONES[i];
                    for (int s = 2; s < 6; s++) {
                        GeoBone seg = getAnimationProcessor().getBone(segs[s]);
                        if (seg != null) {
                            seg.setRotY(seg.getRotY() + neckYawEachRad);
                            seg.setRotX(seg.getRotX() + neckPitchUpEachRad);
                        }
                    }

                    if (head != null) {
                        float headYawAddDeg = Mth.clamp(deltaYawDeg * 0.45f * trackBlend, -42.0f, 42.0f);
                        float headPitchDownDeg = Mth.clamp(clampedPitchDownDeg * 0.60f * trackBlend, -22.0f, 45.0f);
                        float finalRotY = Mth.clamp(head.getRotY() + headYawAddDeg * Mth.DEG_TO_RAD,
                                -55.0f * Mth.DEG_TO_RAD, 55.0f * Mth.DEG_TO_RAD);
                        // Trong GeckoLib Java: -rotX = cúi xuống -> kẹp tối thiểu -45° để xương đầu không bao giờ gập quá 45°!
                        float finalRotX = Mth.clamp(head.getRotX() - headPitchDownDeg * Mth.DEG_TO_RAD,
                                -45.0f * Mth.DEG_TO_RAD, 28.0f * Mth.DEG_TO_RAD);
                        head.setRotY(finalRotY);
                        head.setRotX(finalRotX);
                        animatable.recordClientHeadDebugAngles(i,
                                finalRotY * Mth.RAD_TO_DEG,
                                -finalRotX * Mth.RAD_TO_DEG);
                    }
                } else if (head != null) {
                    animatable.recordClientHeadDebugAngles(i,
                            head.getRotY() * Mth.RAD_TO_DEG,
                            -head.getRotX() * Mth.RAD_TO_DEG);
                }
                continue;
            }

            float w = SmoothAnimMath.smoothstep(animatable.getClientHeadTrackWeight(i));
            if (w <= 0.002f) {
                if (head != null) {
                    animatable.recordClientHeadDebugAngles(i,
                            head.getRotY() * Mth.RAD_TO_DEG,
                            head.getRotX() * Mth.RAD_TO_DEG);
                }
                continue;
            }

            // Tracking mượt cross-fade cộng thêm trên keyframe cổ đã cân bằng song song mặt đất,
            // kẹp cứng góc cúi xuống <= +15° để KHÔNG BAO GIỜ cắm mõm xuống cỏ!
            float ph = HEAD_PHASE_RAD[i];
            float swayYawDeg = Mth.sin(time * 0.08f + ph) * 4.0f;
            float swayUpDeg = Mth.cos(time * 0.10f + ph) * 1.8f;

            float animPitchDeg = (head != null) ? (head.getRotX() * Mth.RAD_TO_DEG) : 0.0f;
            float animYawDeg = (head != null) ? (head.getRotY() * Mth.RAD_TO_DEG) : 0.0f;

            float smYaw = animatable.getClientHeadTrackYawDeg(i);
            float smLookDown = animatable.getClientHeadTrackLookDownDeg(i);
            float headYawDeg = Mth.clamp(animYawDeg + (smYaw * 0.45f + swayYawDeg) * w, -36.0f, 36.0f);
            float javaHeadPitchUpDeg = Mth.clamp(animPitchDeg + (-smLookDown * 0.55f + swayUpDeg) * w, -15.0f, 22.0f);

            if (head != null) {
                head.setRotY(headYawDeg * Mth.DEG_TO_RAD);
                head.setRotX(javaHeadPitchUpDeg * Mth.DEG_TO_RAD);
            }
            animatable.recordClientHeadDebugAngles(i, headYawDeg, -javaHeadPitchUpDeg);
        }
    }
}
