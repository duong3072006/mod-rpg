package com.abyssalrpg.client.model;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.client.CerberusArmorClientState;
import com.abyssalrpg.client.anim.GeoArmorElbowSync;
import com.abyssalrpg.item.CerberusArmorItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * GeoModel 3D cho Bộ Giáp Cerberus — Hellhound Warden v4 (`geo/armor/cerberus_armor.geo.json`):
 * - Nguồn điều khiển animation duy nhất phía Client (tích phân pha mượt đơn điệu, 0 giật):
 *   1. Đôi tai sói kéo dài vuốt sắc có khe lửa lòng tai (`cerberus_ear_r/l`): rung nhẹ cảnh giác theo nhịp thở & tốc độ chạy.
 *   2. Lõi Lò Lửa Địa Ngục trung tâm ngực (`cerberus_magma_core`): nhịp đập rực cháy đồng bộ lớp Emissive.
 *   3. Bờm Lông Địa Ngục rách tơi 2 đốt (`cerberus_pelt_upper -> cerberus_pelt_lower`) & 2 xích sắt đứt rủ sau lưng
 *      (`cerberus_back_chain_r/l`): bay phấp phới / đung đưa theo tốc độ chạy, nhảy, cúi người và góc xoay thân (0 xuyên chân!).
 *   4. Song Đao Cánh Tay co rút (`cerberus_arm_blade_r/l`) & đồng bộ khớp khuỷu (`GeoArmorElbowSync`).
 */
public final class CerberusArmorModel extends GeoModel<CerberusArmorItem> {
    public static final ResourceLocation GEO = AbyssalRpgMod.id("geo/armor/cerberus_armor.geo.json");
    public static final ResourceLocation TEXTURE = AbyssalRpgMod.id("textures/armor/cerberus_armor.png");
    public static final ResourceLocation ANIM = AbyssalRpgMod.id("animations/armor/cerberus_armor.animation.json");

    private static final float DEG_TO_RAD = Mth.DEG_TO_RAD;
    private static final float BLADE_TRANSITION_SEC = 0.42F;

    private final Map<Entity, AnimState> states = new WeakHashMap<>();
    private boolean firstPersonArmPass = false;

    private static final class AnimState {
        double lastTimeSec = Double.NaN;
        double phase = 0.0;
        float smoothMove = 0.0F;
        float smoothCrouch = 0.0F;
        float smoothAirLift = 0.0F;
        float smoothTurnSway = 0.0F;
        float lastBodyYaw = Float.NaN;
        float magmaPulse = 0.5F;
        double lastHeadParticleSec = Double.NEGATIVE_INFINITY;
        double lastChestParticleSec = Double.NEGATIVE_INFINITY;

        // Trạng thái trượt co/bung 2 lưỡi đao cánh tay (0.0 = ẩn hoàn toàn trong tay, 1.0 = bung đầy đủ!)
        boolean bladeInit = false;
        float bladeDeploy = 0.0F;
    }

    public float getMagmaPulse(Entity entity) {
        if (entity == null) {
            return 0.55F;
        }
        AnimState st = this.states.get(entity);
        return st != null ? st.magmaPulse : 0.55F;
    }

    public boolean shouldEmitHeadEmbers(Entity entity, double nowSec, double minIntervalSec) {
        if (entity == null) {
            return false;
        }
        AnimState st = this.states.computeIfAbsent(entity, k -> new AnimState());
        if (nowSec - st.lastHeadParticleSec < minIntervalSec && nowSec >= st.lastHeadParticleSec) {
            return false;
        }
        st.lastHeadParticleSec = nowSec;
        return true;
    }

    public boolean shouldEmitChestEmbers(Entity entity, double nowSec, double minIntervalSec) {
        if (entity == null) {
            return false;
        }
        AnimState st = this.states.computeIfAbsent(entity, k -> new AnimState());
        if (nowSec - st.lastChestParticleSec < minIntervalSec && nowSec >= st.lastChestParticleSec) {
            return false;
        }
        st.lastChestParticleSec = nowSec;
        return true;
    }

    public void setFirstPersonArmPass(boolean active) {
        this.firstPersonArmPass = active;
    }

    /**
     * Đồng bộ trạng thái lưỡi đao co rút và giữ cẳng tay thẳng `(0, 0, 0)` cho pass render cánh tay góc nhìn thứ nhất
     * (áp dụng trên cả lớp base lẫn lớp `Emissive` để 0 lệch glowmask!).
     */
    public void syncFirstPersonArm(@Nullable Entity entity) {
        if (entity == null) {
            return;
        }
        AnimState st = this.states.computeIfAbsent(entity, k -> new AnimState());
        if (!st.bladeInit) {
            st.bladeDeploy = CerberusArmorClientState.isBladesActive(entity) ? 1.0F : 0.0F;
            st.bladeInit = true;
        }
        resetForearmStraight();
        applyRetractableArmBlades(st);
    }

    /**
     * Đồng bộ khớp khuỷu & trạng thái Song Đao Cánh Tay từ `CerberusArmorRenderer.applyBaseTransformations`
     * trước cả base pass và emissive pass (bảo đảm khớp 100% kể cả khi game tạm dừng hoặc đang mở kho đồ!).
     */
    public void syncFromBaseModel(@Nullable Entity entity) {
        if (entity == null) {
            return;
        }
        AnimState st = this.states.computeIfAbsent(entity, k -> new AnimState());
        if (!st.bladeInit) {
            st.bladeDeploy = CerberusArmorClientState.isBladesActive(entity) ? 1.0F : 0.0F;
            st.bladeInit = true;
        }
        GeoArmorElbowSync.applyBentElbows(getAnimationProcessor(), entity);
        applyRetractableArmBlades(st);
    }

    private void resetForearmStraight() {
        GeoBone rFore = getAnimationProcessor().getBone(GeoArmorElbowSync.RIGHT_FOREARM_BONE);
        GeoBone lFore = getAnimationProcessor().getBone(GeoArmorElbowSync.LEFT_FOREARM_BONE);
        if (rFore != null) {
            rFore.setRotX(0.0F);
            rFore.setRotY(0.0F);
            rFore.setRotZ(0.0F);
        }
        if (lFore != null) {
            lFore.setRotX(0.0F);
            lFore.setRotY(0.0F);
            lFore.setRotZ(0.0F);
        }
    }

    @Override
    @Deprecated
    public ResourceLocation getModelResource(CerberusArmorItem animatable) {
        return GEO;
    }

    @Override
    @Deprecated
    public ResourceLocation getTextureResource(CerberusArmorItem animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(CerberusArmorItem animatable) {
        return ANIM;
    }

    @Override
    public ResourceLocation getModelResource(CerberusArmorItem animatable, GeoRenderer<CerberusArmorItem> renderer) {
        return GEO;
    }

    @Override
    public ResourceLocation getTextureResource(CerberusArmorItem animatable, GeoRenderer<CerberusArmorItem> renderer) {
        return TEXTURE;
    }

    @Override
    public void setCustomAnimations(CerberusArmorItem animatable, long instanceId,
            AnimationState<CerberusArmorItem> animationState) {
        super.setCustomAnimations(animatable, instanceId, animationState);

        Entity entity = animationState.getData(DataTickets.ENTITY);
        if (entity == null) {
            return;
        }
        // Ở góc nhìn thứ nhất giữ cẳng tay thẳng theo PlayerRenderer.renderHand; ở góc nhìn thứ 3 đồng bộ khuỷu vũ khí!
        if (this.firstPersonArmPass) {
            resetForearmStraight();
        } else {
            GeoArmorElbowSync.applyBentElbows(getAnimationProcessor(), entity);
        }

        AnimState st = this.states.computeIfAbsent(entity, k -> new AnimState());
        double timeSec = (entity.tickCount + animationState.getPartialTick()) / 20.0;

        float dt = 0.0F;
        if (Double.isNaN(st.lastTimeSec) || timeSec < st.lastTimeSec || (timeSec - st.lastTimeSec) > 0.5) {
            st.lastTimeSec = timeSec;
        } else {
            dt = (float) (timeSec - st.lastTimeSec);
            st.lastTimeSec = timeSec;
        }

        float targetMove = 0.0F;
        float targetCrouch = 0.0F;
        float targetAirLift = 0.0F;
        float targetTurnSway = 0.0F;
        boolean combatActive = false;
        if (entity instanceof LivingEntity living) {
            double hSpeed = Math.hypot(living.getDeltaMovement().x, living.getDeltaMovement().z);
            float walkSpd = living.walkAnimation.speed(animationState.getPartialTick());
            targetMove = Mth.clamp((float) Math.max(hSpeed * 4.5, walkSpd * 0.85), 0.0F, 1.0F);
            if (living.isSprinting()) {
                targetMove = Math.max(targetMove, 0.92F);
            }
            if (living.isCrouching()) {
                targetCrouch = 1.0F;
            }
            if (!living.onGround()) {
                double vy = living.getDeltaMovement().y;
                targetAirLift = Mth.clamp((float) (0.35 + Math.max(0.0, -vy) * 1.15), 0.0F, 1.0F);
            }
            float bodyYaw = Mth.rotLerp(animationState.getPartialTick(), living.yBodyRotO, living.yBodyRot);
            if (!Float.isNaN(st.lastBodyYaw) && dt > 0.001F) {
                float yawDelta = Mth.wrapDegrees(bodyYaw - st.lastBodyYaw);
                targetTurnSway = Mth.clamp(yawDelta / Math.max(dt, 0.016F) * 0.0045F, -1.0F, 1.0F);
            }
            st.lastBodyYaw = bodyYaw;
            combatActive = living.swinging || living.hurtTime > 0;
        }

        float lerpAlpha = dt > 0.0F ? (1.0F - (float) Math.exp(-dt * 8.5)) : 0.0F;
        st.smoothMove = Mth.lerp(lerpAlpha, st.smoothMove, targetMove);
        st.smoothCrouch = Mth.lerp(lerpAlpha, st.smoothCrouch, targetCrouch);
        st.smoothAirLift = Mth.lerp(lerpAlpha, st.smoothAirLift, targetAirLift);
        st.smoothTurnSway = Mth.lerp(lerpAlpha, st.smoothTurnSway, targetTurnSway);
        st.phase = (st.phase + dt * (1.85 + st.smoothMove * 1.55)) % 10000.0;

        // Trạng thái co rút / bung ra mượt mà của 2 thanh đao cánh tay (mặc định 0.0 = ẩn hoàn toàn trong tay!)
        float targetDeploy = CerberusArmorClientState.isBladesActive(entity) ? 1.0F : 0.0F;
        if (!st.bladeInit) {
            st.bladeDeploy = targetDeploy;
            st.bladeInit = true;
        } else if (dt > 0.0F) {
            float step = dt / BLADE_TRANSITION_SEC;
            if (st.bladeDeploy < targetDeploy) {
                st.bladeDeploy = Math.min(targetDeploy, st.bladeDeploy + step);
            } else if (st.bladeDeploy > targetDeploy) {
                st.bladeDeploy = Math.max(targetDeploy, st.bladeDeploy - step);
            }
        }

        // 1. Nhịp đập Lõi Lò Lửa Địa Ngục (`cerberus_magma_core`)
        float wave = 0.5F + 0.5F * Mth.sin((float) (st.phase * 1.35));
        float pulse = wave * wave;
        if (combatActive) {
            pulse = Mth.clamp(pulse + 0.25F, 0.0F, 1.0F);
        }
        st.magmaPulse = pulse;

        GeoBone magmaCore = getAnimationProcessor().getBone("cerberus_magma_core");
        if (magmaCore != null) {
            float sc = 0.96F + pulse * 0.10F;
            magmaCore.setScaleX(sc);
            magmaCore.setScaleY(sc);
            magmaCore.setScaleZ(0.96F + pulse * 0.14F);
        }

        // 2. Đôi tai sói nhọn trên mũ hở mặt rung nhẹ cảnh giác theo nhịp thở & tốc độ chạy
        float earSway = Mth.sin((float) (st.phase * 0.90)) * 1.2F
                + Mth.sin((float) (st.phase * 2.8)) * (st.smoothMove * 1.8F);
        GeoBone earR = getAnimationProcessor().getBone("cerberus_ear_r");
        GeoBone earL = getAnimationProcessor().getBone("cerberus_ear_l");
        if (earR != null) {
            earR.setRotX((-st.smoothMove * 4.0F + earSway * 0.45F) * DEG_TO_RAD);
            earR.setRotZ(earSway * DEG_TO_RAD);
        }
        if (earL != null) {
            earL.setRotX((-st.smoothMove * 4.0F - earSway * 0.45F) * DEG_TO_RAD);
            earL.setRotZ(-earSway * DEG_TO_RAD);
        }

        // 3. Song Đao Cánh Tay co rút & Silhouette Lưng (Bờm Lông Rách Tơi + 2 Xích Đứt Rủ)
        applyRetractableArmBlades(st);
        applyBackSilhouetteAnimations(st);
    }

    /**
     * Chuyển động cho Silhouette Lưng độc quyền của Hellhound Warden:
     * - `cerberus_pelt_upper` -> `cerberus_pelt_lower`: Tấm Bờm Lông Địa Ngục rách tơi 2 đốt bay phấp phới (âm rotX = nhấc ra sau +Z, 0 xuyên chân!).
     * - `cerberus_back_chain_r/l`: 2 đoạn xích sắt đứt rủ đung đưa có độ trễ kim loại nặng theo bước chạy & góc quay.
     */
    private void applyBackSilhouetteAnimations(AnimState st) {
        float ph = (float) st.phase;
        float move = st.smoothMove;
        float crouch = st.smoothCrouch;
        float air = st.smoothAirLift;
        float turn = st.smoothTurnSway;

        GeoBone peltUpper = getAnimationProcessor().getBone("cerberus_pelt_upper");
        GeoBone peltLower = getAnimationProcessor().getBone("cerberus_pelt_lower");
        if (peltUpper != null) {
            float upperLift = 3.0F + Mth.sin(ph * 1.10F) * (1.8F + move * 3.0F)
                    + move * 24.0F + air * 20.0F + crouch * 11.0F;
            float upperRoll = Mth.sin(ph * 0.72F) * (1.5F + move * 2.2F) - turn * 7.5F;
            peltUpper.setRotX(-upperLift * DEG_TO_RAD);
            peltUpper.setRotY((turn * 4.0F) * DEG_TO_RAD);
            peltUpper.setRotZ(upperRoll * DEG_TO_RAD);
        }
        if (peltLower != null) {
            float lowerWave = 3.5F + Mth.sin(ph * 1.45F - 0.85F) * (2.6F + move * 5.5F)
                    + move * 16.0F + air * 14.0F;
            float lowerRoll = Mth.sin(ph * 0.92F - 0.90F) * (2.2F + move * 3.8F) - turn * 6.0F;
            peltLower.setRotX(-lowerWave * DEG_TO_RAD);
            peltLower.setRotZ(lowerRoll * DEG_TO_RAD);
        }

        GeoBone chainR = getAnimationProcessor().getBone("cerberus_back_chain_r");
        GeoBone chainL = getAnimationProcessor().getBone("cerberus_back_chain_l");
        float chainSwingR = Mth.sin(ph * 1.75F) * (2.0F + move * 7.0F);
        float chainSwingL = Mth.sin(ph * 1.75F + 2.45F) * (2.0F + move * 7.0F);
        if (chainR != null) {
            float liftR = 2.0F + move * 15.0F + air * 16.0F + crouch * 8.0F + chainSwingR * 0.65F;
            chainR.setRotX(-liftR * DEG_TO_RAD);
            chainR.setRotZ((2.5F + move * 5.0F + Mth.cos(ph * 1.25F) * 2.2F - turn * 8.5F) * DEG_TO_RAD);
        }
        if (chainL != null) {
            float liftL = 2.0F + move * 15.0F + air * 16.0F + crouch * 8.0F + chainSwingL * 0.65F;
            chainL.setRotX(-liftL * DEG_TO_RAD);
            chainL.setRotZ((-2.5F - move * 5.0F - Mth.cos(ph * 1.25F + 1.6F) * 2.2F - turn * 8.5F) * DEG_TO_RAD);
        }
    }

    /**
     * Điều khiển co rút / bung ra của 2 thanh đao cánh tay (`cerberus_arm_blade_r/l`):
     * - Khi `bladeDeploy <= 0.002`: ẩn hoàn toàn (`setHidden(true)`) -> mặc định không có 2 lưỡi đao bên ngoài tay!
     * - Khi đang trượt mở/thu hồi (`0 < bladeDeploy < 1`): trượt ngang từ trong cẳng tay ra ngoài + duỗi dài + mở góc sắc nét.
     */
    private void applyRetractableArmBlades(AnimState st) {
        GeoBone bladeR = getAnimationProcessor().getBone("cerberus_arm_blade_r");
        GeoBone bladeL = getAnimationProcessor().getBone("cerberus_arm_blade_l");
        if (bladeR == null && bladeL == null) {
            return;
        }

        float t = Mth.clamp(st.bladeDeploy, 0.0F, 1.0F);
        float invLinear = 1.0F - t;
        float ease = 1.0F - invLinear * invLinear * invLinear;
        boolean hidden = ease <= 0.002F;

        float inv = 1.0F - ease;
        float slidePx = 2.75F * inv;
        float sx = Mth.lerp(ease, 0.15F, 1.0F);
        float sy = Mth.lerp(ease, 0.18F, 1.0F);
        float sz = Mth.lerp(ease, 0.45F, 1.0F);
        float foldZ = inv * 18.0F * DEG_TO_RAD;

        if (bladeR != null) {
            bladeR.setHidden(hidden);
            if (!hidden) {
                bladeR.setPosX(+slidePx);
                bladeR.setPosY(0.0F);
                bladeR.setPosZ(0.0F);
                bladeR.setScaleX(sx);
                bladeR.setScaleY(sy);
                bladeR.setScaleZ(sz);
                bladeR.setRotX(0.0F);
                bladeR.setRotY(0.0F);
                bladeR.setRotZ(+foldZ);
            }
        }
        if (bladeL != null) {
            bladeL.setHidden(hidden);
            if (!hidden) {
                bladeL.setPosX(-slidePx);
                bladeL.setPosY(0.0F);
                bladeL.setPosZ(0.0F);
                bladeL.setScaleX(sx);
                bladeL.setScaleY(sy);
                bladeL.setScaleZ(sz);
                bladeL.setRotX(0.0F);
                bladeL.setRotY(0.0F);
                bladeL.setRotZ(-foldZ);
            }
        }
    }
}
