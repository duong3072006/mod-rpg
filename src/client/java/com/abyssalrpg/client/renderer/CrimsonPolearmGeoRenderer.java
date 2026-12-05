package com.abyssalrpg.client.renderer;

import com.abyssalrpg.client.anim.CrimsonPolearmAnimManager;
import com.abyssalrpg.client.anim.DualBladeAnimState;
import com.abyssalrpg.client.model.CrimsonPolearmGeoModel;
import com.abyssalrpg.combat.CrimsonPolearmMoveType;
import com.abyssalrpg.item.CrimsonPolearmItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib 4.8.3 GeoItemRenderer chuẩn **0% Rung + Model Tay Cầm Mượt 1:1 Damascus Katana (`KatanaItemRenderer`)**
 * cho **Crimson Moon's Semblance (`crimson_polearm`)**:
 * - **Dáng Idle / Sprint / Guard FPP:** Thanh thoát, gọn mắt như Katana — cán vũ khí đi lên tự nhiên từ mép dưới-phải,
 *   lưỡi hái chĩa sang trái thoáng tầm ngắm, KHÔNG còn đôi cánh tay kéo dẹt chắn khung hình khi đứng chờ!
 * - **Khi Đánh / Skill / Parry FPP:** Hiển thị cánh tay mang đúng skin người chơi (`PlayerRenderer#renderRightHand/renderLeftHand`)
 *   dùng chuẩn tỷ lệ mượt của Katana (`armScaleXZ = 0.68F`, `armScaleY ∈ [0.68..1.38]`, `shoulderCam = (±0.60, -0.78, +0.06)`),
 *   lướt vào êm đầu đòn và thu mượt xuống dưới mép màn hình ở 14% cuối đòn (0% khựng giật!).
 */
public final class CrimsonPolearmGeoRenderer extends GeoItemRenderer<CrimsonPolearmItem> {
    private static int currentRenderEntityId = -1;

    // === Pure Camera-Space Orthonormal Quaternions (Spear: tilted gently UP-LEFT showing ornate crimson head clear of '+'; Scythe untouched!) ===
    private static final Quaternionf Q_SPEAR_IDLE     = buildFrame(-0.22F, +0.94F, -0.26F, -0.94F, -0.24F, +0.25F);
    private static final Quaternionf Q_SCYTHE_IDLE    = buildFrame(+0.24F, +0.78F, -0.58F, -0.86F, +0.28F, -0.42F);
    private static final Quaternionf Q_SPEAR_SPRINT   = buildFrame(-0.26F, +0.76F, -0.59F, -0.92F, -0.24F, +0.30F);
    private static final Quaternionf Q_SCYTHE_SPRINT  = buildFrame(+0.28F, +0.66F, -0.70F, -0.86F, +0.28F, -0.42F);
    private static final Quaternionf Q_SNEAK          = buildFrame(+0.28F, +0.62F, -0.73F, -0.88F, +0.24F, -0.40F);

    // Guard Quaternions: Spear = dựng đứng hơi nghiêng về trước (~72°) lộ mặt kim cương vàng bên phải tâm '+'; Scythe giữ nguyên 100%!
    private static final Quaternionf Q_SPEAR_GUARD    = buildFrame(+0.04F, +0.95F, -0.30F, -0.82F, +0.16F, -0.55F);
    private static final Quaternionf Q_SCYTHE_GUARD   = buildFrame(-0.68F, +0.70F, -0.22F, -0.64F, -0.68F, -0.36F);

    // Combat & Skill Keyframe Quaternions (100% CUTTING-EDGE ALIGNED — sharp crescent `negZ` ALWAYS leads slash motion!)
    private static final Quaternionf Q_THRUST_WIND    = buildFrame(+0.18F, +0.40F, -0.898F, -0.34F, -0.88F, -0.33F);
    private static final Quaternionf Q_THRUST_IMPACT  = buildFrame(-0.18F, +0.42F, -0.889F, -0.88F, +0.26F, +0.39F);
    // Horizontal Left -> Right Orbit (`+X` leading cutting edge!)
    private static final Quaternionf Q_SWEEP_LR_START = buildFrame(-0.68F, +0.10F, -0.72F, +0.72F, -0.16F, -0.67F);
    private static final Quaternionf Q_SWEEP_LR_MID   = buildFrame(+0.02F, +0.08F, -0.996F, +0.97F, -0.22F, +0.00F);
    private static final Quaternionf Q_SWEEP_LR_END   = buildFrame(+0.72F, +0.16F, -0.67F, +0.66F, -0.18F, +0.73F);
    // Diagonal Top-Right -> Bottom-Left Cleave (`-X, -Y` leading cutting edge!)
    private static final Quaternionf Q_SWEEP_RL_START = buildFrame(+0.66F, +0.46F, -0.59F, -0.60F, -0.38F, -0.70F);
    private static final Quaternionf Q_SWEEP_RL_MID   = buildFrame(+0.00F, +0.06F, -0.998F, -0.88F, -0.47F, -0.02F);
    private static final Quaternionf Q_SWEEP_RL_END   = buildFrame(-0.70F, -0.24F, -0.67F, -0.54F, -0.36F, +0.76F);
    // Diagonal Top-Left -> Bottom-Right Cleave (`+X, -Y` leading cutting edge — Hit 2 Balemoon Cross!)
    private static final Quaternionf Q_DIAG_LR_START  = buildFrame(-0.66F, +0.46F, -0.59F, +0.52F, -0.44F, -0.73F);
    private static final Quaternionf Q_DIAG_LR_MID    = buildFrame(+0.00F, +0.06F, -0.998F, +0.82F, -0.57F, -0.02F);
    private static final Quaternionf Q_DIAG_LR_END    = buildFrame(+0.70F, -0.26F, -0.67F, +0.52F, -0.38F, +0.76F);
    // Rising Diagonal Bottom-Left -> Top-Right Reap (`+X, +Y` leading cutting edge — Crouch Uppercut!)
    private static final Quaternionf Q_REV_LOW        = buildFrame(-0.64F, -0.34F, -0.69F, +0.52F, +0.56F, -0.64F);
    private static final Quaternionf Q_REV_MID        = buildFrame(+0.00F, +0.04F, -0.999F, +0.82F, +0.57F, +0.02F);
    private static final Quaternionf Q_REV_HIGH       = buildFrame(+0.64F, +0.48F, -0.60F, +0.46F, +0.42F, +0.78F);
    // Overhead Guillotine Slam (`-Y` leading cutting edge straight down!)
    private static final Quaternionf Q_SLAM_HIGH      = buildFrame(+0.20F, +0.86F, -0.47F, -0.24F, -0.44F, -0.86F);
    private static final Quaternionf Q_SLAM_MID       = buildFrame(-0.06F, +0.14F, -0.988F, -0.26F, -0.96F, -0.10F);
    private static final Quaternionf Q_SLAM_IMPACT    = buildFrame(-0.22F, -0.54F, -0.81F, -0.22F, -0.78F, +0.58F);
    private static final Quaternionf Q_SKILL_AIM      = buildFrame(-0.08F, +0.34F, -0.937F, -0.92F, +0.22F, +0.32F);
    private static final Quaternionf Q_TRANSFORM_APEX = buildFrame(+0.34F, +0.78F, -0.52F, -0.82F, +0.34F, -0.46F);

    private float activeScytheScale = 0.0F;
    private float activeScytheTiltRad = 0.0F;
    private float activeGlowScaleY = 1.0F;
    private float activeGlowScaleZ = 1.0F;

    public CrimsonPolearmGeoRenderer() {
        super(new CrimsonPolearmGeoModel());
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    public static void setCurrentRenderEntityId(int entityId) {
        currentRenderEntityId = entityId;
    }

    private static final java.util.Map<ResourceLocation, RenderType> CUTOUT_CACHE = new java.util.IdentityHashMap<>();

    @Override
    public RenderType getRenderType(CrimsonPolearmItem animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return CUTOUT_CACHE.computeIfAbsent(texture, RenderType::entityCutoutNoCull);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext transformType, PoseStack poseStack,
                             MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        int entityId = currentRenderEntityId;
        if (entityId == -1) {
            var lp = Minecraft.getInstance().player;
            if (lp != null && lp.getMainHandItem() == stack) {
                entityId = lp.getId();
            }
        }

        boolean isDisplayOnly = (transformType == ItemDisplayContext.GUI
                || transformType == ItemDisplayContext.GROUND
                || transformType == ItemDisplayContext.FIXED
                || transformType == ItemDisplayContext.HEAD
                || transformType == ItemDisplayContext.NONE);

        float prevScale = this.activeScytheScale;
        float prevTilt = this.activeScytheTiltRad;
        float prevGlowY = this.activeGlowScaleY;
        float prevGlowZ = this.activeGlowScaleZ;
        if (isDisplayOnly) {
            this.activeScytheScale = CrimsonPolearmItem.isScytheForm(stack) ? 1.0F : 0.0F;
            this.activeScytheTiltRad = 0.0F;
            this.activeGlowScaleY = 1.0F;
            this.activeGlowScaleZ = 1.0F;
        } else {
            this.activeScytheScale = CrimsonPolearmAnimManager.getScytheHingeScale(entityId, stack, partialTick);
            this.activeScytheTiltRad = CrimsonPolearmAnimManager.getScytheHingeTiltRad(entityId, stack, partialTick);
            this.activeGlowScaleY = CrimsonPolearmAnimManager.getScytheGlowScaleY(entityId, partialTick);
            this.activeGlowScaleZ = CrimsonPolearmAnimManager.getScytheGlowScaleZ(entityId, partialTick);
        }

        boolean isFirstPerson = (transformType == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                || transformType == ItemDisplayContext.FIRST_PERSON_LEFT_HAND);

        int blk = Math.max(LightTexture.block(packedLight), 10);
        int sky = Math.max(LightTexture.sky(packedLight), 12);
        int effectiveLight = LightTexture.pack(blk, sky);

        try {
            if (isFirstPerson) {
                boolean isLeftHand = (transformType == ItemDisplayContext.FIRST_PERSON_LEFT_HAND);
                renderFirstPersonKatanaStyle(stack, transformType, entityId, isLeftHand, partialTick,
                        poseStack, bufferSource, effectiveLight, packedLight, packedOverlay);
                return;
            }
            super.renderByItem(stack, transformType, poseStack, bufferSource,
                    isDisplayOnly ? packedLight : effectiveLight, packedOverlay);
        } finally {
            this.activeScytheScale = prevScale;
            this.activeScytheTiltRad = prevTilt;
            this.activeGlowScaleY = prevGlowY;
            this.activeGlowScaleZ = prevGlowZ;
        }
    }

    private void renderFirstPersonKatanaStyle(ItemStack stack, ItemDisplayContext transformType,
                                              int entityId, boolean isLeftHand, float partialTick,
                                              PoseStack poseStack, MultiBufferSource bufferSource,
                                              int weaponLight, int armLight, int packedOverlay) {
        float form   = CrimsonPolearmAnimManager.getFormBlend(entityId, stack, partialTick);
        float sprint = (entityId != -1) ? CrimsonPolearmAnimManager.getSprintBlend(entityId, partialTick) : 0.0F;
        float guard  = (entityId != -1) ? CrimsonPolearmAnimManager.getGuardBlend(entityId, partialTick) : 0.0F;
        float sneak  = (entityId != -1) ? CrimsonPolearmAnimManager.getSneakBlend(entityId, partialTick) : 0.0F;
        float air    = (entityId != -1) ? CrimsonPolearmAnimManager.getAirBlend(entityId, partialTick) : 0.0F;
        float alpha  = (entityId != -1) ? CrimsonPolearmAnimManager.getActionProgress(entityId, partialTick) : 0.0F;
        CrimsonPolearmMoveType move = (entityId != -1) ? CrimsonPolearmAnimManager.getMoveType(entityId) : CrimsonPolearmMoveType.SPEAR_1;

        // 1. First-Person Framing: Spear gọn ở góc dưới-phải, mũi thương nghiêng chéo nhẹ lên trên-trái lộ rõ đầu thương Xích Nguyệt & trống tâm '+'; Scythe giữ nguyên 100%!
        float ax = Mth.lerp(form, +0.58F, +0.52F);
        float ay = Mth.lerp(form, -0.54F, -0.28F);
        float az = Mth.lerp(form, -0.96F, -0.90F);
        float sc = Mth.lerp(form,  0.42F,  0.52F);

        Quaternionf baseQ = new Quaternionf();
        slerpShortest(Q_SPEAR_IDLE, Q_SCYTHE_IDLE, form, baseQ);

        // 2. Sneak Low Guard (0% sine wobble)
        if (sneak > 0.001F) {
            ax = Mth.lerp(sneak, ax, ax - 0.02F);
            ay = Mth.lerp(sneak, ay, ay - 0.045F);
            az = Mth.lerp(sneak, az, az - 0.03F);
            slerpShortest(baseQ, Q_SNEAK, sneak * 0.50F, baseQ);
        }

        // 3. Airborne Subtle Poise (0% sine bob)
        if (air > 0.001F) {
            ay = Mth.lerp(air, ay, ay + 0.025F);
            az = Mth.lerp(air, az, az - 0.02F);
        }

        // 4. Sprint Pose (Spear: giữ gọn góc dưới-phải + nhún nhẹ theo bước chạy; Scythe: giữ nguyên 100%)
        if (sprint > 0.001F) {
            float sx = Mth.lerp(form, +0.54F, +0.48F);
            float sy = Mth.lerp(form, -0.56F, -0.30F);
            float sz = Mth.lerp(form, -0.94F, -0.92F);
            ax = Mth.lerp(sprint, ax, sx);
            ay = Mth.lerp(sprint, ay, sy);
            az = Mth.lerp(sprint, az, sz);
            Quaternionf sprintQ = new Quaternionf();
            slerpShortest(Q_SPEAR_SPRINT, Q_SCYTHE_SPRINT, form, sprintQ);
            slerpShortest(baseQ, sprintQ, sprint, baseQ);

            float spearSprint = sprint * (1.0F - form);
            if (spearSprint > 0.001F) {
                AbstractClientPlayer spAcp = resolveClientPlayer(entityId);
                float walkPos = (spAcp != null) ? spAcp.walkAnimation.position(partialTick) : 0.0F;
                float stepCos = Mth.cos(walkPos * 0.6662F);
                float stepSin = Mth.sin(walkPos * 0.6662F);
                ax += (0.012F * stepSin) * spearSprint;
                ay += (-0.016F * Math.abs(stepCos)) * spearSprint;
                az += (0.010F * stepCos) * spearSprint;
            }
        }

        // 5. Guard Pose (`[RMB]`: Spear dựng đứng hơi nghiêng về trước cạnh phải tâm '+' + 2 tay ghì chặt; Scythe 45° giữ nguyên 100%!)
        if (guard > 0.001F && alpha <= 0.001F) {
            float gx = Mth.lerp(form, +0.24F, +0.10F);
            float gy = Mth.lerp(form, -0.24F, -0.24F);
            float gz = Mth.lerp(form, -0.78F, -0.82F);
            ax = Mth.lerp(guard, ax, gx);
            ay = Mth.lerp(guard, ay, gy);
            az = Mth.lerp(guard, az, gz);
            Quaternionf guardQ = new Quaternionf();
            slerpShortest(Q_SPEAR_GUARD, Q_SCYTHE_GUARD, form, guardQ);
            slerpShortest(baseQ, guardQ, guard, baseQ);
        }

        float fx = ax, fy = ay, fz = az, fsc = sc;
        float rGripPx = -3.0F;
        float lGripPx = -8.5F;
        boolean showSwingHands = false;
        boolean twoHandedSwing = false;
        Quaternionf finalQ = new Quaternionf(baseQ);

        // 6. Combat Moves, Contextual Moves, Weapon Arts & Parries (0% Crosshair Block, 2-Handed 0.68F Katana Hands!)
        if (alpha > 0.001F && !isLeftHand) {
            float env = (alpha > 0.78F && !move.scytheForm && !move.skillMove)
                    ? (1.0F - DualBladeAnimState.easeInOutCubic((alpha - 0.78F) / 0.22F))
                    : 1.0F;
            Quaternionf actQ = new Quaternionf(baseQ);
            float tx = ax, ty = ay, tz = az;
            showSwingHands = !move.transformMove;
            twoHandedSwing = !move.transformMove;

            switch (move) {
                case TRANSFORM_TO_SCYTHE -> {
                    float lift = Mth.sin(alpha * Mth.PI);
                    tx = ax - 0.04F * lift;
                    ty = ay + 0.07F * lift;
                    tz = az - 0.05F * lift;
                    slerpShortest(baseQ, Q_TRANSFORM_APEX, lift * 0.70F, actQ);
                    env = 1.0F;
                }
                case TRANSFORM_TO_SPEAR -> {
                    float dip = Mth.sin(alpha * Mth.PI);
                    tx = ax + 0.03F * dip;
                    ty = ay - 0.05F * dip;
                    tz = az + 0.03F * dip;
                    slerpShortest(baseQ, Q_SPEAR_IDLE, Mth.clamp(alpha * 1.2F, 0.0F, 1.0F), actQ);
                    env = 1.0F;
                }

                // === PHẦN I: DẠNG THƯƠNG (2-HANDED!) ===
                case SPEAR_1, SPEAR_PARRY -> {
                    float windEnd = (move == CrimsonPolearmMoveType.SPEAR_PARRY) ? 0.30F : 0.20F;
                    if (alpha < windEnd) {
                        float u = DualBladeAnimState.easeOutCubic(alpha / windEnd);
                        tx = Mth.lerp(u, ax, (move == CrimsonPolearmMoveType.SPEAR_PARRY) ? +0.46F : +0.36F);
                        ty = Mth.lerp(u, ay, -0.32F);
                        tz = Mth.lerp(u, az, -0.70F);
                        rGripPx = -2.5F;
                        slerpShortest(baseQ, Q_THRUST_WIND, u, actQ);
                    } else {
                        float t = easeOutExpo(Mth.clamp((alpha - windEnd) / 0.32F, 0.0F, 1.0F));
                        tx = Mth.lerp(t, +0.36F, +0.20F);
                        ty = Mth.lerp(t, -0.32F, -0.24F);
                        tz = Mth.lerp(t, -0.70F, -1.04F);
                        rGripPx = Mth.lerp(t, -2.5F, -3.5F);
                        slerpShortest(Q_THRUST_WIND, Q_THRUST_IMPACT, t, actQ);
                    }
                    lGripPx = rGripPx - 5.5F;
                }
                case SPEAR_2 -> {
                    if (alpha < 0.16F) {
                        float u = DualBladeAnimState.easeOutCubic(alpha / 0.16F);
                        tx = Mth.lerp(u, ax, -0.18F);
                        ty = Mth.lerp(u, ay, -0.26F);
                        tz = Mth.lerp(u, az, -0.84F);
                        slerpShortest(baseQ, Q_SWEEP_LR_START, u, actQ);
                    } else {
                        float s = easeOutExpo(Mth.clamp((alpha - 0.16F) / 0.42F, 0.0F, 1.0F));
                        if (s < 0.5F) {
                            float u = s * 2.0F;
                            tx = Mth.lerp(u, -0.18F, +0.14F);
                            ty = Mth.lerp(u, -0.26F, -0.24F);
                            tz = Mth.lerp(u, -0.84F, -0.98F);
                            slerpShortest(Q_SWEEP_LR_START, Q_SWEEP_LR_MID, u, actQ);
                        } else {
                            float u = (s - 0.5F) * 2.0F;
                            tx = Mth.lerp(u, +0.14F, +0.44F);
                            ty = Mth.lerp(u, -0.24F, -0.20F);
                            tz = Mth.lerp(u, -0.98F, -0.86F);
                            slerpShortest(Q_SWEEP_LR_MID, Q_SWEEP_LR_END, u, actQ);
                        }
                    }
                    rGripPx = -3.0F;
                    lGripPx = -8.5F;
                }
                case SPEAR_3 -> {
                    float jabPhase = Mth.clamp(alpha / 0.78F, 0.0F, 1.0F) * 3.0F;
                    float frac = jabPhase - Mth.floor(Math.min(2.999F, jabPhase));
                    float jab = (frac < 0.44F)
                            ? easeOutExpo(frac / 0.44F)
                            : (1.0F - DualBladeAnimState.easeInOutCubic((frac - 0.44F) / 0.56F));
                    tx = Mth.lerp(jab, +0.32F, +0.18F);
                    ty = Mth.lerp(jab, -0.30F, -0.22F);
                    tz = Mth.lerp(jab, -0.74F, -1.06F);
                    rGripPx = Mth.lerp(jab, -2.5F, -3.5F);
                    lGripPx = rGripPx - 5.5F;
                    slerpShortest(Q_THRUST_WIND, Q_THRUST_IMPACT, jab, actQ);
                }
                case SPEAR_4 -> {
                    float s = easeOutExpo(Mth.clamp((alpha - 0.08F) / 0.50F, 0.0F, 1.0F));
                    if (s < 0.5F) {
                        float u = s * 2.0F;
                        tx = Mth.lerp(u, +0.46F, +0.12F);
                        ty = Mth.lerp(u, -0.22F, -0.24F);
                        tz = Mth.lerp(u, -0.84F, -0.96F);
                        slerpShortest(Q_SWEEP_RL_START, Q_SWEEP_RL_MID, u, actQ);
                    } else {
                        float u = (s - 0.5F) * 2.0F;
                        tx = Mth.lerp(u, +0.12F, -0.24F);
                        ty = Mth.lerp(u, -0.24F, -0.26F);
                        tz = Mth.lerp(u, -0.96F, -0.86F);
                        slerpShortest(Q_SWEEP_RL_MID, Q_SWEEP_RL_END, u, actQ);
                    }
                    rGripPx = -3.0F;
                    lGripPx = -8.5F;
                }
                case SPEAR_5 -> {
                    if (alpha < 0.24F) {
                        float u = DualBladeAnimState.easeOutCubic(alpha / 0.24F);
                        tx = Mth.lerp(u, ax, +0.38F);
                        ty = Mth.lerp(u, ay, -0.34F);
                        tz = Mth.lerp(u, az, -0.66F);
                        rGripPx = -2.5F;
                        slerpShortest(baseQ, Q_THRUST_WIND, u, actQ);
                    } else {
                        float t = easeOutExpo(Mth.clamp((alpha - 0.24F) / 0.34F, 0.0F, 1.0F));
                        tx = Mth.lerp(t, +0.38F, +0.18F);
                        ty = Mth.lerp(t, -0.34F, -0.22F);
                        tz = Mth.lerp(t, -0.66F, -1.12F);
                        rGripPx = Mth.lerp(t, -2.5F, -4.0F);
                        slerpShortest(Q_THRUST_WIND, Q_THRUST_IMPACT, t, actQ);
                    }
                    lGripPx = rGripPx - 5.5F;
                }
                case SPEAR_SKILL_PIERCING_RAY -> {
                    if (alpha < 0.37F) {
                        float u = DualBladeAnimState.easeOutCubic(alpha / 0.37F);
                        tx = Mth.lerp(u, ax, +0.34F);
                        ty = Mth.lerp(u, ay, -0.24F);
                        tz = Mth.lerp(u, az, -0.68F);
                        rGripPx = -2.5F;
                        slerpShortest(baseQ, Q_SKILL_AIM, u, actQ);
                    } else if (alpha < 0.65F) {
                        float u = easeOutExpo((alpha - 0.37F) / 0.22F);
                        tx = Mth.lerp(u, +0.34F, +0.18F);
                        ty = Mth.lerp(u, -0.24F, -0.22F);
                        tz = Mth.lerp(u, -0.68F, -1.16F);
                        rGripPx = Mth.lerp(u, -2.5F, -4.0F);
                        slerpShortest(Q_SKILL_AIM, Q_THRUST_IMPACT, u, actQ);
                    } else {
                        float u = DualBladeAnimState.easeInOutCubic((alpha - 0.65F) / 0.35F);
                        tx = Mth.lerp(u, +0.18F, ax);
                        ty = Mth.lerp(u, -0.22F, ay);
                        tz = Mth.lerp(u, -1.16F, az);
                        rGripPx = -3.0F;
                        slerpShortest(Q_THRUST_IMPACT, baseQ, u, actQ);
                    }
                    lGripPx = rGripPx - 5.5F;
                    env = 1.0F;
                }

                // === PHẦN II: DẠNG LƯỠI HÁI — CHÉM CHẬM RÕ NHÁT, XOAY LƯỠI ĐÚNG HƯỚNG 1:1 VỚI AURA & F5! ===
                case SCYTHE_1, SCYTHE_PARRY -> {
                    // Hit 1 — Crimson Harvest (0.62s): Quét chéo Phải-Trên -> Giữa -> Trái-Dưới, lưỡi sắc dẫn hướng Trái-Dưới!
                    float windEnd = (move == CrimsonPolearmMoveType.SCYTHE_PARRY) ? 0.28F : 0.24F;
                    float strikeEnd = (move == CrimsonPolearmMoveType.SCYTHE_PARRY) ? 0.72F : 0.64F;
                    float holdEnd = 0.76F;
                    if (alpha < windEnd) {
                        float u = smoothstep(alpha / windEnd);
                        tx = Mth.lerp(u, ax, +0.54F);
                        ty = Mth.lerp(u, ay, -0.20F);
                        tz = Mth.lerp(u, az, -0.84F);
                        slerpShortest(baseQ, Q_SWEEP_RL_START, u, actQ);
                    } else if (alpha < strikeEnd) {
                        float s = DualBladeAnimState.easeOutCubic((alpha - windEnd) / (strikeEnd - windEnd));
                        if (s < 0.50F) {
                            float u = s * 2.0F;
                            tx = Mth.lerp(u, +0.54F, +0.14F);
                            ty = Mth.lerp(u, -0.20F, -0.34F);
                            tz = Mth.lerp(u, -0.84F, -1.00F);
                            slerpShortest(Q_SWEEP_RL_START, Q_SWEEP_RL_MID, u, actQ);
                        } else {
                            float u = (s - 0.50F) * 2.0F;
                            tx = Mth.lerp(u, +0.14F, -0.30F);
                            ty = Mth.lerp(u, -0.34F, -0.38F);
                            tz = Mth.lerp(u, -1.00F, -0.88F);
                            slerpShortest(Q_SWEEP_RL_MID, Q_SWEEP_RL_END, u, actQ);
                        }
                    } else if (alpha < holdEnd) {
                        tx = -0.30F; ty = -0.38F; tz = -0.88F;
                        actQ.set(Q_SWEEP_RL_END);
                    } else {
                        float r = easeInOutSine((alpha - holdEnd) / (1.0F - holdEnd));
                        tx = Mth.lerp(r, -0.30F, ax);
                        ty = Mth.lerp(r, -0.38F, ay);
                        tz = Mth.lerp(r, -0.88F, az);
                        slerpShortest(Q_SWEEP_RL_END, baseQ, r, actQ);
                    }
                    rGripPx = -3.0F; lGripPx = -8.5F; env = 1.0F;
                }
                case SCYTHE_2 -> {
                    // Hit 2 — Balemoon Cross (0.62s): Chém chéo từ TRÊN CAO BÊN TRÁI -> GIỮA -> DƯỚI-PHẢI, lưỡi sắc hướng Phải-Xuống!
                    if (alpha < 0.24F) {
                        float u = smoothstep(alpha / 0.24F);
                        tx = Mth.lerp(u, ax, -0.30F);
                        ty = Mth.lerp(u, ay, -0.18F);
                        tz = Mth.lerp(u, az, -0.84F);
                        slerpShortest(baseQ, Q_DIAG_LR_START, u, actQ);
                    } else if (alpha < 0.64F) {
                        float s = DualBladeAnimState.easeOutCubic((alpha - 0.24F) / 0.40F);
                        if (s < 0.50F) {
                            float u = s * 2.0F;
                            tx = Mth.lerp(u, -0.30F, +0.14F);
                            ty = Mth.lerp(u, -0.18F, -0.34F);
                            tz = Mth.lerp(u, -0.84F, -1.00F);
                            slerpShortest(Q_DIAG_LR_START, Q_DIAG_LR_MID, u, actQ);
                        } else {
                            float u = (s - 0.50F) * 2.0F;
                            tx = Mth.lerp(u, +0.14F, +0.54F);
                            ty = Mth.lerp(u, -0.34F, -0.38F);
                            tz = Mth.lerp(u, -1.00F, -0.88F);
                            slerpShortest(Q_DIAG_LR_MID, Q_DIAG_LR_END, u, actQ);
                        }
                    } else if (alpha < 0.76F) {
                        tx = +0.54F; ty = -0.38F; tz = -0.88F;
                        actQ.set(Q_DIAG_LR_END);
                    } else {
                        float r = easeInOutSine((alpha - 0.76F) / 0.24F);
                        tx = Mth.lerp(r, +0.54F, ax);
                        ty = Mth.lerp(r, -0.38F, ay);
                        tz = Mth.lerp(r, -0.88F, az);
                        slerpShortest(Q_DIAG_LR_END, baseQ, r, actQ);
                    }
                    rGripPx = -3.0F; lGripPx = -8.5F; env = 1.0F;
                }
                case SCYTHE_3 -> {
                    // Hit 3 — Crimson Orbit (0.72s): Quét ngang 3 điểm Trái -> Giữa -> Phải, lưỡi sắc dẫn hướng PHẢI!
                    if (alpha < 0.22F) {
                        float u = smoothstep(alpha / 0.22F);
                        tx = Mth.lerp(u, ax, -0.30F);
                        ty = Mth.lerp(u, ay, -0.34F);
                        tz = Mth.lerp(u, az, -0.86F);
                        slerpShortest(baseQ, Q_SWEEP_LR_START, u, actQ);
                    } else if (alpha < 0.68F) {
                        float s = DualBladeAnimState.easeOutCubic((alpha - 0.22F) / 0.46F);
                        if (s < 0.45F) {
                            float u = s / 0.45F;
                            tx = Mth.lerp(u, -0.30F, +0.14F);
                            ty = Mth.lerp(u, -0.34F, -0.34F);
                            tz = Mth.lerp(u, -0.86F, -1.00F);
                            slerpShortest(Q_SWEEP_LR_START, Q_SWEEP_LR_MID, u, actQ);
                        } else {
                            float u = (s - 0.45F) / 0.55F;
                            tx = Mth.lerp(u, +0.14F, +0.54F);
                            ty = Mth.lerp(u, -0.34F, -0.28F);
                            tz = Mth.lerp(u, -1.00F, -0.88F);
                            slerpShortest(Q_SWEEP_LR_MID, Q_SWEEP_LR_END, u, actQ);
                        }
                    } else if (alpha < 0.78F) {
                        tx = +0.54F; ty = -0.28F; tz = -0.88F;
                        actQ.set(Q_SWEEP_LR_END);
                    } else {
                        float r = easeInOutSine((alpha - 0.78F) / 0.22F);
                        tx = Mth.lerp(r, +0.54F, ax);
                        ty = Mth.lerp(r, -0.28F, ay);
                        tz = Mth.lerp(r, -0.88F, az);
                        slerpShortest(Q_SWEEP_LR_END, baseQ, r, actQ);
                    }
                    rGripPx = -3.0F; lGripPx = -8.5F; env = 1.0F;
                }
                case SCYTHE_4 -> {
                    // Hit 4 (Kết liễu) — Crimson Guillotine (0.85s): Nâng cao -> Bổ chéo 3 điểm lưỡi hướng XUỐNG -> Hit-Stop 0.15s!
                    if (alpha < 0.26F) {
                        float u = smoothstep(alpha / 0.26F);
                        tx = Mth.lerp(u, ax, +0.34F);
                        ty = Mth.lerp(u, ay, -0.06F);
                        tz = Mth.lerp(u, az, -0.84F);
                        rGripPx = -3.0F;
                        slerpShortest(baseQ, Q_SLAM_HIGH, u, actQ);
                    } else if (alpha < 0.56F) {
                        float slam = DualBladeAnimState.easeOutCubic((alpha - 0.26F) / 0.30F);
                        if (slam < 0.45F) {
                            float u = slam / 0.45F;
                            tx = Mth.lerp(u, +0.34F, +0.24F);
                            ty = Mth.lerp(u, -0.06F, -0.24F);
                            tz = Mth.lerp(u, -0.84F, -0.96F);
                            slerpShortest(Q_SLAM_HIGH, Q_SLAM_MID, u, actQ);
                        } else {
                            float u = (slam - 0.45F) / 0.55F;
                            tx = Mth.lerp(u, +0.24F, +0.16F);
                            ty = Mth.lerp(u, -0.24F, -0.44F);
                            tz = Mth.lerp(u, -0.96F, -1.02F);
                            slerpShortest(Q_SLAM_MID, Q_SLAM_IMPACT, u, actQ);
                        }
                        rGripPx = Mth.lerp(slam, -3.0F, -3.6F);
                    } else if (alpha < 0.74F) {
                        tx = +0.16F; ty = -0.44F; tz = -1.02F; rGripPx = -3.6F;
                        actQ.set(Q_SLAM_IMPACT);
                    } else {
                        float r = easeInOutSine((alpha - 0.74F) / 0.26F);
                        tx = Mth.lerp(r, +0.16F, ax);
                        ty = Mth.lerp(r, -0.44F, ay);
                        tz = Mth.lerp(r, -1.02F, az);
                        rGripPx = -3.0F;
                        slerpShortest(Q_SLAM_IMPACT, baseQ, r, actQ);
                    }
                    lGripPx = rGripPx - 5.5F; env = 1.0F;
                }
                case SCYTHE_AIR_SLASH -> {
                    // Đánh trên không (0.68s): Giơ cao -> Bổ sập 3 điểm lưỡi hướng XUỐNG!
                    if (alpha < 0.24F) {
                        float u = smoothstep(alpha / 0.24F);
                        tx = Mth.lerp(u, ax, +0.36F);
                        ty = Mth.lerp(u, ay, -0.06F);
                        tz = Mth.lerp(u, az, -0.84F);
                        slerpShortest(baseQ, Q_SLAM_HIGH, u, actQ);
                    } else if (alpha < 0.62F) {
                        float s = DualBladeAnimState.easeOutCubic((alpha - 0.24F) / 0.38F);
                        if (s < 0.45F) {
                            float u = s / 0.45F;
                            tx = Mth.lerp(u, +0.36F, +0.18F);
                            ty = Mth.lerp(u, -0.06F, -0.24F);
                            tz = Mth.lerp(u, -0.84F, -0.96F);
                            slerpShortest(Q_SLAM_HIGH, Q_SLAM_MID, u, actQ);
                        } else {
                            float u = (s - 0.45F) / 0.55F;
                            tx = Mth.lerp(u, +0.18F, -0.18F);
                            ty = Mth.lerp(u, -0.24F, -0.42F);
                            tz = Mth.lerp(u, -0.96F, -1.00F);
                            slerpShortest(Q_SLAM_MID, Q_SLAM_IMPACT, u, actQ);
                        }
                    } else if (alpha < 0.74F) {
                        tx = -0.18F; ty = -0.42F; tz = -1.00F;
                        actQ.set(Q_SLAM_IMPACT);
                    } else {
                        float r = easeInOutSine((alpha - 0.74F) / 0.26F);
                        tx = Mth.lerp(r, -0.18F, ax);
                        ty = Mth.lerp(r, -0.42F, ay);
                        tz = Mth.lerp(r, -1.00F, az);
                        slerpShortest(Q_SLAM_IMPACT, baseQ, r, actQ);
                    }
                    rGripPx = -3.0F; lGripPx = -8.5F; env = 1.0F;
                }
                case SCYTHE_DASH_THRUST -> {
                    // Chạy đánh (0.60s): Lao lướt tầm thấp quét 3 điểm Phải -> Giữa -> Trái!
                    if (alpha < 0.22F) {
                        float u = smoothstep(alpha / 0.22F);
                        tx = Mth.lerp(u, ax, +0.50F);
                        ty = Mth.lerp(u, ay, -0.34F);
                        tz = Mth.lerp(u, az, -0.78F);
                        slerpShortest(baseQ, Q_SWEEP_RL_START, u, actQ);
                    } else if (alpha < 0.60F) {
                        float s = DualBladeAnimState.easeOutCubic((alpha - 0.22F) / 0.38F);
                        if (s < 0.50F) {
                            float u = s * 2.0F;
                            tx = Mth.lerp(u, +0.50F, +0.14F);
                            ty = Mth.lerp(u, -0.34F, -0.36F);
                            tz = Mth.lerp(u, -0.78F, -1.10F);
                            slerpShortest(Q_SWEEP_RL_START, Q_SWEEP_RL_MID, u, actQ);
                        } else {
                            float u = (s - 0.50F) * 2.0F;
                            tx = Mth.lerp(u, +0.14F, -0.26F);
                            ty = Mth.lerp(u, -0.36F, -0.38F);
                            tz = Mth.lerp(u, -1.10F, -1.04F);
                            slerpShortest(Q_SWEEP_RL_MID, Q_SWEEP_RL_END, u, actQ);
                        }
                    } else if (alpha < 0.74F) {
                        tx = -0.26F; ty = -0.38F; tz = -1.04F;
                        actQ.set(Q_SWEEP_RL_END);
                    } else {
                        float r = easeInOutSine((alpha - 0.74F) / 0.26F);
                        tx = Mth.lerp(r, -0.26F, ax);
                        ty = Mth.lerp(r, -0.38F, ay);
                        tz = Mth.lerp(r, -1.04F, az);
                        slerpShortest(Q_SWEEP_RL_END, baseQ, r, actQ);
                    }
                    rGripPx = -3.2F; lGripPx = -8.7F; env = 1.0F;
                }
                case SCYTHE_CROUCH_UPPERCUT -> {
                    // Ngồi đánh (0.64s): Thu thấp trái -> Hất tung 3 điểm Trái-Dưới -> Giữa -> Phải-Trên!
                    if (alpha < 0.24F) {
                        float u = smoothstep(alpha / 0.24F);
                        tx = Mth.lerp(u, ax, -0.26F);
                        ty = Mth.lerp(u, ay, -0.44F);
                        tz = Mth.lerp(u, az, -0.86F);
                        slerpShortest(baseQ, Q_REV_LOW, u, actQ);
                    } else if (alpha < 0.62F) {
                        float s = DualBladeAnimState.easeOutCubic((alpha - 0.24F) / 0.38F);
                        if (s < 0.50F) {
                            float u = s * 2.0F;
                            tx = Mth.lerp(u, -0.26F, +0.14F);
                            ty = Mth.lerp(u, -0.44F, -0.28F);
                            tz = Mth.lerp(u, -0.86F, -0.98F);
                            slerpShortest(Q_REV_LOW, Q_REV_MID, u, actQ);
                        } else {
                            float u = (s - 0.50F) * 2.0F;
                            tx = Mth.lerp(u, +0.14F, +0.48F);
                            ty = Mth.lerp(u, -0.28F, -0.10F);
                            tz = Mth.lerp(u, -0.98F, -0.94F);
                            slerpShortest(Q_REV_MID, Q_REV_HIGH, u, actQ);
                        }
                    } else if (alpha < 0.74F) {
                        tx = +0.48F; ty = -0.10F; tz = -0.94F;
                        actQ.set(Q_REV_HIGH);
                    } else {
                        float r = easeInOutSine((alpha - 0.74F) / 0.26F);
                        tx = Mth.lerp(r, +0.48F, ax);
                        ty = Mth.lerp(r, -0.10F, ay);
                        tz = Mth.lerp(r, -0.94F, az);
                        slerpShortest(Q_REV_HIGH, baseQ, r, actQ);
                    }
                    rGripPx = -3.0F; lGripPx = -8.5F; env = 1.0F;
                }
                case SCYTHE_WEAPON_ART_1 -> {
                    // Tuyệt kỹ 1 — Masque of Red Death (0.90s): Quét 2 nhịp rộng R->L + L->R + Hit-Stop!
                    if (alpha < 0.18F) {
                        float u = smoothstep(alpha / 0.18F);
                        tx = Mth.lerp(u, ax, +0.52F);
                        ty = Mth.lerp(u, ay, -0.24F);
                        tz = Mth.lerp(u, az, -0.84F);
                        slerpShortest(baseQ, Q_SWEEP_RL_START, u, actQ);
                    } else if (alpha < 0.42F) {
                        float s = DualBladeAnimState.easeOutCubic((alpha - 0.18F) / 0.24F);
                        if (s < 0.50F) {
                            float u = s * 2.0F;
                            tx = Mth.lerp(u, +0.52F, +0.14F);
                            ty = Mth.lerp(u, -0.24F, -0.34F);
                            tz = Mth.lerp(u, -0.84F, -0.98F);
                            slerpShortest(Q_SWEEP_RL_START, Q_SWEEP_RL_MID, u, actQ);
                        } else {
                            float u = (s - 0.50F) * 2.0F;
                            tx = Mth.lerp(u, +0.14F, -0.28F);
                            ty = Mth.lerp(u, -0.34F, -0.36F);
                            tz = Mth.lerp(u, -0.98F, -0.90F);
                            slerpShortest(Q_SWEEP_RL_MID, Q_SWEEP_RL_END, u, actQ);
                        }
                    } else if (alpha < 0.64F) {
                        float s = DualBladeAnimState.easeOutCubic((alpha - 0.42F) / 0.22F);
                        if (s < 0.45F) {
                            float u = s / 0.45F;
                            tx = Mth.lerp(u, -0.28F, +0.14F);
                            ty = Mth.lerp(u, -0.36F, -0.34F);
                            tz = Mth.lerp(u, -0.90F, -0.98F);
                            slerpShortest(Q_SWEEP_LR_START, Q_SWEEP_LR_MID, u, actQ);
                        } else {
                            float u = (s - 0.45F) / 0.55F;
                            tx = Mth.lerp(u, +0.14F, +0.52F);
                            ty = Mth.lerp(u, -0.34F, -0.28F);
                            tz = Mth.lerp(u, -0.98F, -0.90F);
                            slerpShortest(Q_SWEEP_LR_MID, Q_SWEEP_LR_END, u, actQ);
                        }
                    } else if (alpha < 0.78F) {
                        tx = +0.52F; ty = -0.28F; tz = -0.90F;
                        actQ.set(Q_SWEEP_LR_END);
                    } else {
                        float r = easeInOutSine((alpha - 0.78F) / 0.22F);
                        tx = Mth.lerp(r, +0.52F, ax);
                        ty = Mth.lerp(r, -0.28F, ay);
                        tz = Mth.lerp(r, -0.90F, az);
                        slerpShortest(Q_SWEEP_LR_END, baseQ, r, actQ);
                    }
                    rGripPx = -3.0F; lGripPx = -8.5F; env = 1.0F;
                }
                case SCYTHE_WEAPON_ART_2 -> {
                    // Tuyệt kỹ 2 — Balemoon Rising Burst (1.00s): Bật nhảy giơ cao -> Giáng bổ 3 điểm + Hit-Stop!
                    if (alpha < 0.30F) {
                        float u = smoothstep(alpha / 0.30F);
                        tx = Mth.lerp(u, ax, +0.34F);
                        ty = Mth.lerp(u, ay, -0.04F);
                        tz = Mth.lerp(u, az, -0.84F);
                        rGripPx = -3.0F;
                        slerpShortest(baseQ, Q_SLAM_HIGH, u, actQ);
                    } else if (alpha < 0.56F) {
                        float slam = DualBladeAnimState.easeOutCubic((alpha - 0.30F) / 0.26F);
                        if (slam < 0.45F) {
                            float u = slam / 0.45F;
                            tx = Mth.lerp(u, +0.34F, +0.24F);
                            ty = Mth.lerp(u, -0.04F, -0.24F);
                            tz = Mth.lerp(u, -0.84F, -0.98F);
                            slerpShortest(Q_SLAM_HIGH, Q_SLAM_MID, u, actQ);
                        } else {
                            float u = (slam - 0.45F) / 0.55F;
                            tx = Mth.lerp(u, +0.24F, +0.16F);
                            ty = Mth.lerp(u, -0.24F, -0.44F);
                            tz = Mth.lerp(u, -0.98F, -1.04F);
                            slerpShortest(Q_SLAM_MID, Q_SLAM_IMPACT, u, actQ);
                        }
                        rGripPx = Mth.lerp(slam, -3.0F, -3.8F);
                    } else if (alpha < 0.74F) {
                        tx = +0.16F; ty = -0.44F; tz = -1.04F; rGripPx = -3.8F;
                        actQ.set(Q_SLAM_IMPACT);
                    } else {
                        float r = easeInOutSine((alpha - 0.74F) / 0.26F);
                        tx = Mth.lerp(r, +0.16F, ax);
                        ty = Mth.lerp(r, -0.44F, ay);
                        tz = Mth.lerp(r, -1.04F, az);
                        rGripPx = -3.0F;
                        slerpShortest(Q_SLAM_IMPACT, baseQ, r, actQ);
                    }
                    lGripPx = rGripPx - 5.5F; env = 1.0F;
                }
            }

            fx = Mth.lerp(env, ax, tx);
            fy = Mth.lerp(env, ay, ty);
            fz = Mth.lerp(env, az, tz);
            slerpShortest(baseQ, actQ, env, finalQ);
        }

        // 7. Cancel Vanilla ItemInHandRenderer (+0.56, -0.52, -0.72) & ItemRenderer (-0.5) -> Pure Eye Space!
        float side = isLeftHand ? -1.0F : 1.0F;
        poseStack.pushPose();
        poseStack.translate(0.5F - side * 0.56F, 0.5F + 0.52F, 0.5F + 0.72F);

        poseStack.pushPose();
        poseStack.translate(side * fx, fy, fz);
        if (isLeftHand) {
            poseStack.scale(-1.0F, 1.0F, 1.0F);
        }
        poseStack.mulPose(finalQ);
        poseStack.scale(fsc, fsc, fsc);
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        super.renderByItem(stack, transformType, poseStack, bufferSource, weaponLight, packedOverlay);
        poseStack.popPose();

        // 8. Smooth Player Hands: dạng Thương hiển thị gọn cụm tay phải cầm cán ở góc dưới-phải khi Idle/Sprint; khi vung đòn hiển thị 2 tay mượt (Scythe Idle giữ nguyên 100%)!
        if (showSwingHands && !isLeftHand) {
            AbstractClientPlayer acp = resolveClientPlayer(entityId);
            if (acp != null && !acp.isInvisible()) {
                float enterRetract = (alpha < 0.10F) ? (1.0F - DualBladeAnimState.easeOutCubic(alpha / 0.10F)) : 0.0F;
                float exitRetract = (alpha > 0.86F) ? DualBladeAnimState.easeInOutCubic((alpha - 0.86F) / 0.14F) : 0.0F;
                float retract = Math.max(enterRetract, exitRetract);
                float rightRetract = (form < 0.5F) ? 0.0F : retract;
                renderKatanaStylePlayerArm(poseStack, bufferSource, acp, false,
                        fx, fy, fz, fsc, rGripPx / 16.0F, finalQ, armLight, rightRetract);
                if (twoHandedSwing && (form < 0.5F || acp.getOffhandItem().isEmpty())) {
                    renderKatanaStylePlayerArm(poseStack, bufferSource, acp, true,
                            fx, fy, fz, fsc, lGripPx / 16.0F, finalQ, armLight, retract);
                }
            }
        } else if (!isLeftHand && form < 0.98F) {
            float spearW = 1.0F - form;
            if (spearW > 0.02F) {
                AbstractClientPlayer acp = resolveClientPlayer(entityId);
                if (acp != null && !acp.isInvisible()) {
                    // Tay phải luôn nắm chắc thân thương (Idle/Sprint: -4.5px; khi Đỡ [RMB] trượt lên +0.5px ghì thân trên)
                    float rightRetract = 1.0F - smoothstep(spearW);
                    float rightGripY = Mth.lerp(guard, -4.5F, +0.5F) / 16.0F;
                    renderKatanaStylePlayerArm(poseStack, bufferSource, acp, false,
                            fx, fy, fz, fsc, rightGripY, finalQ, armLight, rightRetract);

                    // Khi Đỡ [RMB] dạng Thương: nội suy mượt cẳng tay trái vào nắm chặt cán dưới (-5.5px), giữ trống hoàn toàn tâm '+'!
                    float spearGuardW = spearW * guard;
                    if (spearGuardW > 0.02F) {
                        float leftRetract = 1.0F - smoothstep(spearGuardW);
                        renderKatanaStylePlayerArm(poseStack, bufferSource, acp, true,
                                fx, fy, fz, fsc, -5.5F / 16.0F, finalQ, armLight, leftRetract);
                    }
                }
            }
        }
        poseStack.popPose();
    }

    @Nullable
    private static AbstractClientPlayer resolveClientPlayer(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && entityId != -1 && mc.level.getEntity(entityId) instanceof AbstractClientPlayer p) {
            return p;
        }
        return mc.player;
    }

    /**
     * Render cánh tay thật (`PlayerRenderer#renderRightHand / renderLeftHand`) khớp **1:1 tỷ lệ mượt Damascus Katana**:
     * - `armScaleXZ = 0.68F`, `armScaleY ∈ [0.68F .. 1.38F]`, `shoulderCam = (side * 0.60F, -0.78F, +0.06F)`
     * - Hỗ trợ đầy đủ cả skin Classic (4px), Alex Slim (3px) & lớp áo tay ngoài (`sleeve`)
     * - Trượt vào/ra mượt theo `retractFrac` (0% biến mất đột ngột, 0% kéo dẹt thành đôi đũa!).
     */
    private static void renderKatanaStylePlayerArm(PoseStack poseStack, MultiBufferSource bufferSource,
                                                   AbstractClientPlayer acp, boolean isLeftHand,
                                                   float hx, float hy, float hz, float wepScale,
                                                   float gripLocalY, Quaternionf wepQ,
                                                   int packedLight, float retractFrac) {
        if (retractFrac >= 0.99F) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.getEntityRenderDispatcher().getRenderer(acp) instanceof PlayerRenderer playerRenderer)) {
            return;
        }

        Vector3f gripCam = new Vector3f(0.0F, gripLocalY * wepScale, 0.0F);
        wepQ.transform(gripCam).add(hx, hy, hz);

        float side = isLeftHand ? -1.0F : 1.0F;
        Vector3f shoulderCam = new Vector3f(side * 0.60F, -0.78F, +0.06F);

        Vector3f delta = new Vector3f(gripCam).sub(shoulderCam);
        float dist = delta.length();
        if (dist < 1e-4F) {
            return;
        }
        Vector3f yArm = new Vector3f(delta).div(dist);

        float retract = Mth.clamp(retractFrac, 0.0F, 1.0F);
        if (retract > 0.001F) {
            gripCam.fma(-retract * 0.34F, yArm);
        }

        Vector3f upHint = (Math.abs(yArm.y) > 0.92F) ? new Vector3f(0.0F, 0.0F, -1.0F) : new Vector3f(0.0F, 1.0F, 0.0F);
        Vector3f xArm = new Vector3f(upHint).cross(yArm).normalize();
        Vector3f zArm = new Vector3f(xArm).cross(yArm).normalize();
        Quaternionf armQ = new Matrix3f()
                .setColumn(0, xArm)
                .setColumn(1, yArm)
                .setColumn(2, zArm)
                .getNormalizedRotation(new Quaternionf());

        boolean slim = (acp.getSkin().model() == PlayerSkin.Model.SLIM);
        float fistOffX = (isLeftHand ? -1.0F : 1.0F) * (slim ? (5.5F / 16.0F) : (6.0F / 16.0F));
        float fistOffY = slim ? (-11.0F / 16.0F) : (-10.5F / 16.0F);
        float armScaleXZ = 0.68F;
        float armScaleY = Mth.clamp((dist / (10.5F / 16.0F)) * 0.96F, armScaleXZ, 1.38F);

        poseStack.pushPose();
        poseStack.translate(gripCam.x, gripCam.y, gripCam.z);
        poseStack.mulPose(armQ);
        poseStack.scale(armScaleXZ, armScaleY, armScaleXZ);
        poseStack.translate(fistOffX, fistOffY, 0.0F);
        if (isLeftHand) {
            playerRenderer.renderLeftHand(poseStack, bufferSource, packedLight, acp);
        } else {
            playerRenderer.renderRightHand(poseStack, bufferSource, packedLight, acp);
        }
        poseStack.popPose();
    }

    private static Quaternionf buildFrame(float sx, float sy, float sz, float bnx, float bny, float bnz) {
        Vector3f yW = new Vector3f(sx, sy, sz).normalize();
        Vector3f nz = new Vector3f(bnx, bny, bnz);
        nz.fma(-nz.dot(yW), yW).normalize();
        Vector3f zW = new Vector3f(nz).negate();
        Vector3f xW = new Vector3f(yW).cross(zW).normalize();
        zW.set(xW).cross(yW).normalize();
        return new Matrix3f()
                .setColumn(0, xW)
                .setColumn(1, yW)
                .setColumn(2, zW)
                .getNormalizedRotation(new Quaternionf());
    }

    private static void slerpShortest(Quaternionf a, Quaternionf b, float t, Quaternionf out) {
        float clamped = Mth.clamp(t, 0.0F, 1.0F);
        float dot = a.x * b.x + a.y * b.y + a.z * b.z + a.w * b.w;
        if (dot < 0.0F) {
            out.set(-b.x, -b.y, -b.z, -b.w);
            a.slerp(out, clamped, out);
        } else {
            a.slerp(b, clamped, out);
        }
    }

    private static float smoothstep(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    private static float easeInOutSine(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return -0.5F * (Mth.cos(Mth.PI * x) - 1.0F);
    }

    private static float easeOutExpo(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return (x >= 1.0F) ? 1.0F : (1.0F - (float) Math.pow(2.0, -10.0 * x));
    }

    @Override
    public void renderRecursively(PoseStack poseStack, CrimsonPolearmItem animatable, GeoBone bone,
                                  RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                                  boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
        String name = bone.getName();
        if ("scythe_hinge".equals(name)) {
            float sc = this.activeScytheScale;
            if (sc <= 0.004F) {
                return;
            }
            float oldSx = bone.getScaleX();
            float oldSy = bone.getScaleY();
            float oldSz = bone.getScaleZ();
            float oldRx = bone.getRotX();
            bone.setScaleX(oldSx * sc);
            bone.setScaleY(oldSy * sc);
            bone.setScaleZ(oldSz * sc);
            bone.setRotX(oldRx + this.activeScytheTiltRad);
            try {
                super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer,
                        isReRender, partialTick, packedLight, packedOverlay, colour);
            } finally {
                bone.setScaleX(oldSx);
                bone.setScaleY(oldSy);
                bone.setScaleZ(oldSz);
                bone.setRotX(oldRx);
            }
            return;
        }
        if ("scythe_blade_glow".equals(name)
                && (Math.abs(this.activeGlowScaleY - 1.0F) > 1e-4F || Math.abs(this.activeGlowScaleZ - 1.0F) > 1e-4F)) {
            float oldSy = bone.getScaleY();
            float oldSz = bone.getScaleZ();
            bone.setScaleY(oldSy * this.activeGlowScaleY);
            bone.setScaleZ(oldSz * this.activeGlowScaleZ);
            try {
                super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer,
                        isReRender, partialTick, packedLight, packedOverlay, colour);
            } finally {
                bone.setScaleY(oldSy);
                bone.setScaleZ(oldSz);
            }
            return;
        }
        super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer,
                isReRender, partialTick, packedLight, packedOverlay, colour);
    }
}
