package com.abyssalrpg.client.model;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.config.JormungandrConfig;
import com.abyssalrpg.entity.mythic.JormungandrBossEntity;
import com.abyssalrpg.util.SmoothAnimMath;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;
import software.bernie.geckolib.renderer.GeoRenderer;

/**
 * GeckoLib 4.8.3 GeoModel Rig 2 nhánh phân cấp cho Boss Jörmungandr v4:
 * - Nhánh trên (5 đốt): `pivot_center -> chest -> neck_1 -> neck_2 -> head` (kèm `jaw`, `tongue`, `hood_left`, `hood_right`, `horn_l/r`).
 * - Nhánh dưới (8 đốt + chóp đuôi): `pivot_center -> body_1..8 -> tail_tip`.
 * - Bật `setTrackingMatrices(true)` trên các locator (`mouth_venom`, `tail_tip_fx`) để Renderer chụp chính xác tọa độ thế giới
 *   phục vụ VFX Hắc Độc Long Hống, Ánh Nhìn Gorgon & giọt nọc độc gọn nhẹ (0 khói mù).
 * - Theo dõi đầu mượt & khóa kẹp góc cúi theo đúng dấu GeckoLib 4.8.3 (`+rotX` ngẩng, `-rotX` cúi) để mõm rắn luôn hướng tầm mắt người chơi.
 */
public class JormungandrGeoModel extends GeoModel<JormungandrBossEntity> {
    private static final ResourceLocation MODEL = AbyssalRpgMod.id("geo/entity/jormungandr.geo.json");
    private static final ResourceLocation ANIMATION = AbyssalRpgMod.id("animations/entity/jormungandr.animation.json");
    private static final ResourceLocation TEX_NORMAL = AbyssalRpgMod.id("textures/entity/jormungandr.png");
    private static final ResourceLocation TEX_ENRAGED = AbyssalRpgMod.id("textures/entity/jormungandr_enraged.png");

    private static final DustParticleOptions VENOM_DRIP_GREEN =
            new DustParticleOptions(new Vector3f(0.42f, 0.92f, 0.34f), 0.72f);
    private static final DustParticleOptions VENOM_MIST_VIOLET =
            new DustParticleOptions(new Vector3f(0.68f, 0.34f, 0.96f), 0.76f);
    private static final DustParticleOptions TAIL_SPARK_P2 =
            new DustParticleOptions(new Vector3f(0.86f, 0.44f, 1.00f), 0.72f);

    @Override
    public ResourceLocation getModelResource(JormungandrBossEntity animatable, GeoRenderer<JormungandrBossEntity> renderer) {
        return MODEL;
    }

    @Override
    @Deprecated
    public ResourceLocation getModelResource(JormungandrBossEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(JormungandrBossEntity animatable, GeoRenderer<JormungandrBossEntity> renderer) {
        return animatable.isEnragedVisual() ? TEX_ENRAGED : TEX_NORMAL;
    }

    @Override
    @Deprecated
    public ResourceLocation getTextureResource(JormungandrBossEntity animatable) {
        return animatable.isEnragedVisual() ? TEX_ENRAGED : TEX_NORMAL;
    }

    @Override
    public ResourceLocation getAnimationResource(JormungandrBossEntity animatable) {
        return ANIMATION;
    }

    @Override
    public void setCustomAnimations(JormungandrBossEntity animatable, long instanceId,
                                    AnimationState<JormungandrBossEntity> animationState) {
        super.setCustomAnimations(animatable, instanceId, animationState);

        // Bật tracking matrix cho các locator để Renderer chụp chính xác tọa độ thế giới
        GeoBone mouthLoc = getAnimationProcessor().getBone(JormungandrBossEntity.LOC_MOUTH_VENOM);
        if (mouthLoc != null) {
            mouthLoc.setTrackingMatrices(true);
        }
        GeoBone tailLoc = getAnimationProcessor().getBone(JormungandrBossEntity.LOC_TAIL_TIP_FX);
        if (tailLoc != null) {
            tailLoc.setTrackingMatrices(true);
        }

        float partialTick = animationState.getPartialTick();
        float dtSec = animatable.consumeClientAnimDtSec(partialTick);
        JormungandrBossEntity.SkillState skill = animatable.getSkillState();

        boolean headLocked = animatable.isHeadLockedByAnimation() || animatable.isSerpentSleeping();
        EntityModelData data = animationState.getData(DataTickets.ENTITY_MODEL_DATA);
        float targetYawDeg = (!headLocked && data != null) ? Mth.clamp(Mth.wrapDegrees(data.netHeadYaw()), -35.0f, 35.0f) : 0.0f;
        float targetLookDownDeg = (!headLocked && data != null) ? Mth.clamp(-Mth.wrapDegrees(data.headPitch()), -22.0f, 18.0f) : 0.0f;
        boolean rattle = !animatable.isSerpentSleeping() && animatable.isAlive() && (animatable.isEnragedVisual()
                || skill == JormungandrBossEntity.SkillState.TAIL_WHIP
                || skill == JormungandrBossEntity.SkillState.TAIL_SPEAR_SLAM
                || skill == JormungandrBossEntity.SkillState.CONSTRICTOR_SPIN);
        animatable.stepClientHeadAndRattle(targetYawDeg, targetLookDownDeg, headLocked, rattle, dtSec);

        // 1. Theo dõi hướng nhìn tự nhiên cross-fade mượt cho cổ trên & đầu (0 giật khi đổi skill / ngủ!)
        float w = SmoothAnimMath.smoothstep(animatable.getClientHeadTrackWeight());
        if (w > 0.002f) {
            float clampedYawDeg = animatable.getClientTrackedYawDeg() * w;
            float clampedLookDownDeg = animatable.getClientTrackedLookDownDeg() * w;

            // Với Rig S-Curve v6/v7, chia nhẹ góc nhìn qua `neck_3` (30%), `neck_4` (20%) và `head` (50%)!
            GeoBone neck3 = getAnimationProcessor().getBone(JormungandrBossEntity.NECK_3_BONE);
            if (neck3 != null) {
                neck3.setRotZ(neck3.getRotZ() - (clampedYawDeg * 0.30f) * Mth.DEG_TO_RAD);
            }
            GeoBone neck4 = getAnimationProcessor().getBone(JormungandrBossEntity.NECK_4_BONE);
            if (neck4 != null) {
                neck4.setRotZ(neck4.getRotZ() - (clampedYawDeg * 0.20f) * Mth.DEG_TO_RAD);
            }
            GeoBone head = getAnimationProcessor().getBone(JormungandrBossEntity.HEAD_BONE);
            if (head != null) {
                head.setRotY(head.getRotY() + (clampedYawDeg * 0.50f) * Mth.DEG_TO_RAD);
                head.setRotX(head.getRotX() - clampedLookDownDeg * Mth.DEG_TO_RAD);
            }
        }

        // 2. Rung nhẹ chóp đuôi có envelope mượt khi Phase 2 hoặc thi triển đòn quật đuôi
        GeoBone tailBone = getAnimationProcessor().getBone(JormungandrBossEntity.TAIL_TIP_BONE);
        float rattleW = SmoothAnimMath.smoothstep(animatable.getClientRattleBlend());
        if (tailBone != null && rattleW > 0.005f) {
            float shake = Mth.sin((float) SmoothAnimMath.exactTime(animatable.tickCount, partialTick) * 1.45f) * 0.20f * rattleW;
            tailBone.setRotY(tailBone.getRotY() + shake);
        }

        // 3. Hạt độc & tia tím siêu gọn neo đúng locator `mouth_venom` / `tail_tip_fx` (theo từng entity!)
        long gameTick = animatable.level().getGameTime();
        if (JormungandrConfig.get().jormungandrFancyEffects
                && animatable.isAlive()
                && !animatable.isBurrowed()
                && !animatable.isSerpentSleeping()
                && animatable.consumeClientLocatorFxTick(gameTick)) {
            emitLocatorEffects(animatable, gameTick);
        }
    }

    private void emitLocatorEffects(JormungandrBossEntity entity, long gameTick) {
        Level level = entity.level();
        RandomSource rng = entity.getRandom();
        boolean enraged = entity.isEnragedVisual();

        int mouthInterval = enraged ? 5 : 9;
        if ((gameTick + entity.getId()) % mouthInterval == 0) {
            Vec3 mouth = entity.getMouthWorldPos();
            DustParticleOptions drip = (enraged && rng.nextInt(3) == 0) ? VENOM_MIST_VIOLET : VENOM_DRIP_GREEN;
            level.addParticle(drip,
                    mouth.x + (rng.nextDouble() - 0.5) * 0.24,
                    mouth.y - 0.08,
                    mouth.z + (rng.nextDouble() - 0.5) * 0.24,
                    0.0, -0.05, 0.0);
        }

        if (enraged && (gameTick + entity.getId()) % 8 == 0) {
            Vec3 tailTip = entity.getTailTipWorldPos();
            level.addParticle(TAIL_SPARK_P2,
                    tailTip.x + (rng.nextDouble() - 0.5) * 0.18,
                    tailTip.y + 0.12,
                    tailTip.z + (rng.nextDouble() - 0.5) * 0.18,
                    (rng.nextDouble() - 0.5) * 0.025, 0.03, (rng.nextDouble() - 0.5) * 0.025);
        }
    }
}
