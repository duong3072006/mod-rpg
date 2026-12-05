package com.abyssalrpg.client.model;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.client.anim.GeoArmorElbowSync;
import com.abyssalrpg.item.SpiritHydraArmorItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * GeoModel 3D cho Bộ Giáp Spirit Hydra — Abyssal Sovereign (`geo/armor/spirit_hydra_armor.geo.json`):
 * - Nguồn điều khiển animation DUY NHẤT phía Client (0 áp chồng `.animation.json`, tích phân pha mượt đơn điệu):
 *   1. Cặp mang thái dương nhỏ gọn (`hydra_crest_l/r`): phập phồng nhẹ đối xứng.
 *   2. Viên Tinh Thể Linh Hồn cỡ lớn trước ngực (`hydra_soul_core`): nhịp tim kép `lub-dub` sống động.
 *   3. Cổ Áo Vây Cao bán trong suốt (`hydra_collar_l/r`): dập dờn uy nghi sau vai, bung nhẹ khi nhảy.
 *   4. Áo Choàng Thủy Vương xẻ đôi 3 đoạn (`cape_upper -> cape_mid -> cape_lower`): bay lượn mượt theo tốc độ chạy/nhảy/cúi.
 *   5. Vạt trước chân 2 đốt khớp động (`hydra_tabard_front -> hydra_tabard_lower`): đồng bộ nhịp bước chân & sóng lụa chữ S chống xuyên đùi.
 *   6. Khớp gập khuỷu tay 100% (`armorRightForearm/LeftForearm`) qua `GeoArmorElbowSync`.
 */
public final class SpiritHydraArmorModel extends GeoModel<SpiritHydraArmorItem> {
    public static final ResourceLocation GEO = AbyssalRpgMod.id("geo/armor/spirit_hydra_armor.geo.json");
    public static final ResourceLocation TEXTURE = AbyssalRpgMod.id("textures/armor/spirit_hydra_armor.png");
    public static final ResourceLocation ANIM = AbyssalRpgMod.id("animations/armor/spirit_hydra_armor.animation.json");

    private static final float DEG_TO_RAD = Mth.DEG_TO_RAD;
    private static final float TWO_PI = Mth.TWO_PI;
    private static final String[] TAIL_NAMES = { "tail_1", "tail_2", "tail_3", "tail_4", "tail_5", "tail_6" };
    private static final float[] TAIL_YAW_BASE_DEG = { 2.4F, 3.0F, 3.6F, 4.2F, 4.6F, 4.8F };

    private final Map<Entity, EntityAnimState> entityStates = new WeakHashMap<>();

    private static final class EntityAnimState {
        double lastTimeSec = Double.NaN;
        double crestPhase = 0.0;
        double wingPhase = 0.0;
        double capePhase = 0.0;
        double tabardPhase = 0.0;
        double heartPhase = 0.0;
        float lastHeartPulse = 0.0F;
        float smoothMove = 0.0F;
        float smoothSprint = 0.0F;
        float smoothAir = 0.0F;
        float smoothFall = 0.0F;
        float smoothCrouch = 0.0F;
        float smoothLateralSway = 0.0F;
        float lowHpStress = 0.0F;
    }

    public float getCurrentHeartbeatPulse(Entity entity) {
        if (entity == null) {
            return 0.0F;
        }
        EntityAnimState st = this.entityStates.get(entity);
        return st != null ? st.lastHeartPulse : 0.0F;
    }

    @Override
    public ResourceLocation getModelResource(SpiritHydraArmorItem animatable,
            GeoRenderer<SpiritHydraArmorItem> renderer) {
        return GEO;
    }

    @Override
    @Deprecated
    public ResourceLocation getModelResource(SpiritHydraArmorItem animatable) {
        return GEO;
    }

    @Override
    public ResourceLocation getTextureResource(SpiritHydraArmorItem animatable,
            GeoRenderer<SpiritHydraArmorItem> renderer) {
        return TEXTURE;
    }

    @Override
    @Deprecated
    public ResourceLocation getTextureResource(SpiritHydraArmorItem animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(SpiritHydraArmorItem animatable) {
        return ANIM;
    }

    @Override
    public void setCustomAnimations(SpiritHydraArmorItem animatable, long instanceId,
            AnimationState<SpiritHydraArmorItem> animationState) {
        super.setCustomAnimations(animatable, instanceId, animationState);

        Entity entity = animationState.getData(DataTickets.ENTITY);
        GeoArmorElbowSync.applyBentElbows(getAnimationProcessor(), entity);

        GeoBone crestL = getAnimationProcessor().getBone("hydra_crest_l");
        GeoBone crestR = getAnimationProcessor().getBone("hydra_crest_r");
        GeoBone soulCore = getAnimationProcessor().getBone("hydra_soul_core");
        GeoBone collarL = getAnimationProcessor().getBone("hydra_collar_l");
        GeoBone collarR = getAnimationProcessor().getBone("hydra_collar_r");
        GeoBone capeUpper = getAnimationProcessor().getBone("cape_upper");
        GeoBone capeMid = getAnimationProcessor().getBone("cape_mid");
        GeoBone capeLower = getAnimationProcessor().getBone("cape_lower");
        GeoBone tabardFront = getAnimationProcessor().getBone("hydra_tabard_front");
        GeoBone tabardLower = getAnimationProcessor().getBone("hydra_tabard_lower");

        if (crestL == null && soulCore == null && collarL == null && capeUpper == null && tabardFront == null) {
            return;
        }

        float partialTick = animationState.getPartialTick();

        float move = 0.0F;
        float air = 0.0F;
        float smoothFall = 0.0F;
        float crouch = 0.0F;
        float lowHpStress = 0.0F;
        float crestPhase = 0.0F;
        float wingPhase = 0.0F;
        float tabardPhase = 0.0F;
        float heartPulse = 0.0F;
        float heartAmp = 1.0F;

        float walkSpeed = 0.0F;
        float walkPos = 0.0F;
        boolean sprinting = false;
        float sprintBoost = 0.0F;
        float fallLift = 0.0F;
        float crouchClearance = 0.0F;
        float lateralSway = 0.0F;
        float timeSec = partialTick / 20.0F;

        if (entity instanceof LivingEntity living) {
            EntityAnimState st = this.entityStates.computeIfAbsent(living, e -> new EntityAnimState());
            double nowSec = (living.tickCount + partialTick) / 20.0;
            timeSec = (float) nowSec;
            walkSpeed = Mth.clamp(living.walkAnimation.speed(partialTick), 0.0F, 1.0F);
            walkPos = living.walkAnimation.position(partialTick);
            sprinting = living.isSprinting();
            float targetSprint = sprinting ? 1.0F : 0.0F;
            double vy = living.getDeltaMovement().y;
            float targetFall = (!living.onGround() && vy < -0.04) ? (float) Mth.clamp(-vy * 0.85, 0.0, 0.85) : 0.0F;
            float rawBodyYawDelta = Mth.wrapDegrees(living.yBodyRot - living.yBodyRotO);
            float targetSway = Mth.clamp(rawBodyYawDelta * 0.012F, -0.22F, 0.22F);

            double dt;
            if (Double.isNaN(st.lastTimeSec)) {
                dt = 0.0;
                st.lastTimeSec = nowSec;
            } else {
                dt = nowSec - st.lastTimeSec;
                if (dt < -0.5 || dt > 1.0) {
                    dt = 0.0;
                    st.lastTimeSec = nowSec;
                } else if (dt > 0.0) {
                    dt = Math.min(dt, 0.08);
                    st.lastTimeSec = nowSec;
                } else {
                    dt = 0.0;
                }
            }

            float targetMove = Mth.clamp(walkSpeed * (sprinting ? 1.0F : 0.78F), 0.0F, 1.0F);
            float targetAir = living.onGround() ? 0.0F : 1.0F;
            float targetCrouch = living.isCrouching() ? 1.0F : 0.0F;
            float maxHp = Math.max(1.0F, living.getMaxHealth());
            lowHpStress = Mth.clamp((0.55F - (living.getHealth() / maxHp)) / 0.45F, 0.0F, 1.0F);
            st.lowHpStress = lowHpStress;

            if (dt > 0.0) {
                float alphaMove = 1.0F - (float) Math.exp(-dt / 0.22);
                float alphaAir = 1.0F - (float) Math.exp(-dt / 0.14);
                st.smoothMove = Mth.lerp(alphaMove, st.smoothMove, targetMove);
                st.smoothSprint = Mth.lerp(alphaMove, st.smoothSprint, targetSprint);
                st.smoothAir = Mth.lerp(alphaAir, st.smoothAir, targetAir);
                st.smoothFall = Mth.lerp(alphaAir, st.smoothFall, targetFall);
                st.smoothCrouch = Mth.lerp(alphaMove, st.smoothCrouch, targetCrouch);
                st.smoothLateralSway = Mth.lerp(alphaAir, st.smoothLateralSway, targetSway);

                float crestOmega = Mth.lerp(st.smoothMove, TWO_PI / 3.4F, TWO_PI / 1.9F);
                st.crestPhase = (st.crestPhase + dt * crestOmega) % (TWO_PI * 1024.0);

                float wingGroundOmega = Mth.lerp(st.smoothMove, TWO_PI / 3.2F, TWO_PI / 1.45F);
                float wingOmega = Mth.lerp(st.smoothAir, wingGroundOmega, TWO_PI / 1.12F);
                st.wingPhase = (st.wingPhase + dt * wingOmega) % (TWO_PI * 1024.0);

                float windFreq = 2.8F + st.smoothMove * 3.8F;
                st.capePhase = (st.capePhase + dt * windFreq) % (TWO_PI * 1024.0);

                float tabardGroundOmega = Mth.lerp(st.smoothMove, TWO_PI / 2.6F, TWO_PI / 1.15F);
                float tabardOmega = Mth.lerp(st.smoothAir, tabardGroundOmega, TWO_PI / 0.85F);
                st.tabardPhase = (st.tabardPhase + dt * tabardOmega) % (TWO_PI * 1024.0);

                float heartBps = Mth.lerp(Math.max(st.smoothMove, st.smoothAir * 0.85F), 0.90F, 1.32F) + lowHpStress * 0.35F;
                st.heartPhase = (st.heartPhase + dt * heartBps) % 1.0;
            }

            move = st.smoothMove;
            sprintBoost = st.smoothSprint * 0.28F;
            fallLift = st.smoothFall * 0.49F;
            air = st.smoothAir;
            smoothFall = st.smoothFall;
            crouch = st.smoothCrouch;
            crouchClearance = crouch * 0.24F;
            lateralSway = st.smoothLateralSway;
            crestPhase = (float) st.crestPhase;
            wingPhase = (float) st.wingPhase;
            tabardPhase = (float) st.tabardPhase;
            heartPulse = computeCardiacPulse((float) st.heartPhase);
            heartAmp = 1.0F + lowHpStress * 0.22F;
            st.lastHeartPulse = heartPulse;
        }

        // Nhịp tim đập kép `lub-dub` trên Viên Tinh Thể Linh Hồn cỡ lớn (`hydra_soul_core`)!
        if (soulCore != null) {
            float p = heartPulse * heartAmp;
            soulCore.setScaleX(1.0F + p * 0.11F);
            soulCore.setScaleY(1.0F + p * 0.10F);
            soulCore.setScaleZ(1.0F + p * 0.24F);
        }

        // Áo Choàng Thủy Vương xẻ đôi 3 đoạn (pha tích phân đơn điệu — 0 nhảy pha sin!)
        float capeP = (entity instanceof LivingEntity living)
                ? (float) this.entityStates.get(living).capePhase
                : (timeSec * 2.8F);
        float capeWave1 = Mth.sin(capeP) * (0.028F + walkSpeed * 0.045F);
        float capeWave2 = Mth.sin(capeP - 0.85F) * (0.042F + walkSpeed * 0.072F);
        float capeWave3 = Mth.sin(capeP - 1.70F) * (0.060F + walkSpeed * 0.100F);
        float baseLift = 0.05F + walkSpeed * 0.34F + sprintBoost + fallLift + crouchClearance;
        if (capeUpper != null) {
            capeUpper.setRotX(-(baseLift * 0.55F + Math.max(0.0F, capeWave1)));
            capeUpper.setRotZ(lateralSway * 0.40F + Mth.cos(timeSec * 2.0F) * 0.018F);
        }
        if (capeMid != null) {
            capeMid.setRotX(-(baseLift * 0.32F + capeWave2));
            capeMid.setRotZ(lateralSway * 0.50F + Mth.cos(timeSec * 2.0F - 0.7F) * 0.025F);
        }
        if (capeLower != null) {
            capeLower.setRotX(-(baseLift * 0.25F + capeWave3));
            capeLower.setRotZ(lateralSway * 0.60F + Mth.cos(timeSec * 2.0F - 1.4F) * 0.032F);
        }

        // Vạt trước chân 2 đốt khớp động (`hydra_tabard_front -> hydra_tabard_lower`):
        // - Đồng bộ 1:1 nhịp sải bước chân thật (`walkAnimation.position * 0.6662`): mỗi khi đầu gối trái/phải đá tới
        //   đều hất vạt vươn nhẹ về trước (`rotX > 0`) & lắc né sang bên đối diện (`rotZ`) + xoắn lụa (`rotY`)!
        // - Đoạn dưới trễ pha `-0.85 rad` tạo sóng lụa chữ S mềm mại khi chạy, nhảy, rơi tự do & quay người!
        float stridePhase = walkPos * 0.6662F;
        float strideCos = Mth.cos(stridePhase);
        float strideSin = Mth.sin(stridePhase);
        float stepKick = strideCos * strideCos;

        float upperRotX = 0.035F
                + Mth.sin(tabardPhase) * 0.032F
                + move * (0.20F + (sprinting ? 0.14F : 0.0F))
                + move * stepKick * (sprinting ? 0.24F : 0.18F)
                + crouch * 0.34F
                + smoothFall * 0.42F
                + air * Mth.sin(tabardPhase * 1.45F) * 0.085F;
        upperRotX = Mth.clamp(upperRotX, 0.01F, 0.88F);

        float upperRotZ = strideCos * move * (sprinting ? 0.19F : 0.14F)
                - lateralSway * 0.48F
                + Mth.cos(tabardPhase * 0.75F) * 0.022F;
        float upperRotY = strideSin * move * 0.11F - lateralSway * 0.25F;

        if (tabardFront != null) {
            tabardFront.setRotX(upperRotX);
            tabardFront.setRotY(upperRotY);
            tabardFront.setRotZ(upperRotZ);
        }

        if (tabardLower != null) {
            float laggedCos = Mth.cos(stridePhase - 0.85F);
            float laggedSin = Mth.sin(stridePhase - 0.85F);
            float laggedKick = laggedCos * laggedCos;

            float lowerRotX = Mth.sin(tabardPhase - 0.95F) * 0.062F
                    - move * 0.07F
                    + move * (laggedKick - 0.42F) * (sprinting ? 0.34F : 0.26F)
                    + Mth.sin(tabardPhase * 1.35F - 0.95F) * (0.025F + move * 0.065F)
                    + smoothFall * 0.36F
                    + air * Mth.sin(tabardPhase * 1.75F - 0.85F) * 0.16F;
            lowerRotX = Mth.clamp(lowerRotX, Math.max(-0.22F, -upperRotX + 0.02F), 0.52F);

            float lowerRotZ = laggedCos * move * (sprinting ? 0.22F : 0.16F)
                    - lateralSway * 0.68F
                    + Mth.cos(tabardPhase * 0.75F - 0.95F) * 0.032F;
            float lowerRotY = laggedSin * move * 0.13F - lateralSway * 0.20F;

            tabardLower.setRotX(lowerRotX);
            tabardLower.setRotY(lowerRotY);
            tabardLower.setRotZ(lowerRotZ);
        }

        // Đôi mang mũ bán trong suốt (`hydra_crest_l/r`) phập phồng đối xứng nhẹ!
        float crestFlareRad = (Mth.sin(crestPhase) * Mth.lerp(move, 1.8F, 3.0F) + air * 2.2F) * DEG_TO_RAD;
        applyMirroredBone(crestL, crestR, 0.0F, crestFlareRad, 0.0F);

        // Cổ Áo Vây Cao hoàng gia (`hydra_collar_l/r`): phập phồng uy nghi theo nhịp thở & bung nhẹ khi nhảy!
        float collarWave = Mth.sin(wingPhase);
        float collarYawDeg = Mth.lerp(move, 1.8F, 3.8F) * collarWave + air * 5.5F - crouch * 2.0F;
        float collarRollDeg = Mth.lerp(move, 0.9F, 2.0F) * Mth.cos(wingPhase) + air * 2.8F;
        float collarPitchRad = (move * 2.0F + crouch * 3.2F) * DEG_TO_RAD;
        applyMirroredBone(collarL, collarR, collarPitchRad, -collarYawDeg * DEG_TO_RAD, collarRollDeg * DEG_TO_RAD);

        // Chuyển động lắc lượn chữ S tự nhiên cho Đuôi Thủy Quái phía sau lưng (`tail_1..tail_6 -> tail_tip`)!
        applyTailVisualSway(wingPhase, move, air, crouch, lateralSway);
    }

    private void applyTailVisualSway(float phase, float move, float air, float crouch, float lateralSway) {
        float tailLiftDeg = move * 5.0F + air * 7.0F + crouch * 3.5F;
        for (int i = 0; i < TAIL_NAMES.length; i++) {
            GeoBone seg = getAnimationProcessor().getBone(TAIL_NAMES[i]);
            if (seg == null) {
                continue;
            }
            float lag = i * 0.58F;
            float moveScale = 1.0F + move * 0.65F + air * 0.25F;
            // Sóng ngang chữ S mềm mại + quán tính khi rẽ hướng (0 cấp phát mảng!)
            float yawDeg = Mth.sin(phase * 0.90F - lag) * (TAIL_YAW_BASE_DEG[i] * moveScale)
                    - lateralSway * (3.2F + i * 1.4F);
            // Nhấc nhẹ đuôi khi chạy/nhảy/cúi (rotX âm = nhấc ra sau & lên trên +Y/+Z) + nhịp thở dịu
            float pitchDeg = -(tailLiftDeg * (i == 0 ? 0.45F : 0.16F)
                    + Mth.cos(phase * 0.72F - lag) * (0.85F + move * 0.45F));
            float rollDeg = Mth.sin(phase * 0.90F - lag) * (1.1F + move * 0.6F);
            seg.setRotX(pitchDeg * DEG_TO_RAD);
            seg.setRotY(yawDeg * DEG_TO_RAD);
            seg.setRotZ(rollDeg * DEG_TO_RAD);
        }
        GeoBone tip = getAnimationProcessor().getBone("tail_tip");
        if (tip != null) {
            float lag = 6 * 0.58F;
            float moveScale = 1.0F + move * 0.65F + air * 0.25F;
            tip.setRotX(-(Mth.cos(phase * 0.72F - lag) * 1.35F) * DEG_TO_RAD);
            tip.setRotY((Mth.sin(phase * 0.90F - lag) * (4.2F * moveScale) - lateralSway * 8.0F) * DEG_TO_RAD);
            tip.setRotZ((Mth.sin(phase * 0.90F - lag) * 1.8F) * DEG_TO_RAD);
        }
    }

    private static float computeCardiacPulse(float phase01) {
        if (phase01 < 0.17F) {
            float s = Mth.sin((phase01 / 0.17F) * Mth.PI);
            return s * s;
        }
        if (phase01 < 0.23F) {
            float t = (phase01 - 0.17F) / 0.06F;
            return Mth.lerp(t, 0.16F, 0.12F);
        }
        if (phase01 < 0.40F) {
            float s = Mth.sin(((phase01 - 0.23F) / 0.17F) * Mth.PI);
            return 0.12F + 0.56F * (s * s);
        }
        if (phase01 < 0.58F) {
            float t = (phase01 - 0.40F) / 0.18F;
            return 0.12F * (1.0F - t) * (1.0F - t);
        }
        return 0.0F;
    }

    private static void applyMirroredBone(GeoBone left, GeoBone right, float pitchRad, float foldYawRad,
            float liftRollRad) {
        if (left != null) {
            left.setRotX(pitchRad);
            left.setRotY(foldYawRad);
            left.setRotZ(-liftRollRad);
        }
        if (right != null) {
            right.setRotX(pitchRad);
            right.setRotY(-foldYawRad);
            right.setRotZ(liftRollRad);
        }
    }
}
