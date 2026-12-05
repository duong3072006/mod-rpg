package com.abyssalrpg.client.anim;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.client.renderer.vfx.TogetsuVfxRenderer;
import com.abyssalrpg.combat.TogetsuMoveType;
import com.abyssalrpg.item.TogetsuItem;
import com.abyssalrpg.network.TogetsuSyncPayload;
import com.abyssalrpg.registry.ModItems;
import com.abyssalrpg.util.SmoothAnimMath;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Hệ thống Rig Animation Toàn Thân 2 Hình Thái cho **Togetsu (Trăng Non & Trăng
 * Khuyết / Hợp Nhất Song Nguyệt)**:
 * 1. **Dạng Song Đao (`!fused`):**
 * - Pose đứng/đi chuẩn **Sunraku** trong ảnh mẫu (`SUNRAKU_LEFT_ANGLES` +
 * `SUNRAKU_RIGHT_ANGLES` giải 1:1).
 * - Chạy nhanh (`Sprint`): chuyển mượt sang tư thế chạy **Naruto Run** tốc độ
 * cao, chân chạy hoàn toàn tự nhiên!
 * - 4 nhịp chém song nguyệt nhanh sắc (`DUAL_1..4`), hòa chân tự nhiên khi vừa
 * chạy vừa chém!
 * 2. **Animation Hợp Nhất (`FUSE_TRANSFORM` 18t) & Tách (`UNFUSE_SPLIT` 12t)
 * khi bấm phím `R`:**
 * - `FUSE_TRANSFORM`: `0%..50%` kéo 2 cây đao Trắng–Đen xoắn áp sát trước ngực
 * -> tại mốc `50%` lóe sáng biến thành **1 thanh Đại Đao Song Nguyệt khổng lồ**
 * -> `50%..100%` vung nặng vác lên vai vào thế Đại Kiếm!
 * - `UNFUSE_SPLIT`: `0%..40%` đưa Đại Đao ra trước ngực vặn khớp tách -> tại
 * mốc `40%` tách thành 2 cây đao Trắng–Đen -> `40%..100%` bung 2 tay về tư thế
 * Sunraku!
 * 3. **Dạng Đại Đao Song Nguyệt (`fused`):**
 * - Pose cầm **Đại Kiếm 2 Tay** chuẩn (`FUSED_BLADE_ANGLES` giải 1:1, tay trái
 * ôm chặt vòng tay cầm D kép).
 * - 3 nhịp bổ/quét Đại Kiếm cực nặng (`FUSED_1..3`) + Tuyệt kỹ tối thượng
 * **`CRESCENT_VORPAL`** (nén lực 6 tick zoom FOV `-8.5°` rồi chém phóng sóng 22
 * block bung FOV `+10.5°`!).
 */
public final class TogetsuAnimManager {
    private static final float STANCE_BLEND_OUT = 0.16F;
    private static final float FUSED_BLEND_RATE = 0.18F;
    private static final float SPRINT_BLEND_IN = 0.22F;
    private static final float SPRINT_BLEND_OUT = 0.18F;
    private static final float SNEAK_BLEND_IN = 0.28F;
    private static final float SNEAK_BLEND_OUT = 0.24F;
    private static final float AIR_BLEND_IN = 0.26F;
    private static final float AIR_BLEND_OUT = 0.30F;
    private static final float AIR_ASCEND_RATE = 0.28F;

    // =========================================================================
    // CHỐT CỨNG v14: TOGETSU DUAL — Asymmetric Crescent Guard (Sát Thủ Bất Đối
    // Xứng)
    // Scale 0.65F | bladeRoll = 0° | Khóa khuỷu 1 trục (elbowY = 0, elbowZ = 0) |
    // Đầu 0° | 0% Jitter!
    // =========================================================================
    private static final float SUNRAKU_RIGHT_PITCH = -43.0F;
    private static final float SUNRAKU_RIGHT_ROLL = 0.0F;
    private static final float SUNRAKU_RIGHT_YAW = -18.0F;
    private static final float SUNRAKU_RIGHT_OFF_X = -0.005F;
    private static final float SUNRAKU_RIGHT_OFF_Y = -0.196F;
    private static final float SUNRAKU_RIGHT_OFF_Z = -0.016F;

    private static final float SUNRAKU_LEFT_PITCH = -4.0F;
    private static final float SUNRAKU_LEFT_ROLL = 0.0F;
    private static final float SUNRAKU_LEFT_YAW = 24.0F;
    private static final float SUNRAKU_LEFT_OFF_X = -0.034F;
    private static final float SUNRAKU_LEFT_OFF_Y = -0.172F;
    private static final float SUNRAKU_LEFT_OFF_Z = 0.077F;

    private static final float SUNRAKU_R_ARM_X = -34.0F * Mth.DEG_TO_RAD;
    private static final float SUNRAKU_R_ARM_Y = 22.0F * Mth.DEG_TO_RAD;
    private static final float SUNRAKU_R_ARM_Z = 26.0F * Mth.DEG_TO_RAD;
    private static final float SUNRAKU_R_ELB_X = -34.0F * Mth.DEG_TO_RAD;

    private static final float SUNRAKU_L_ARM_X = 22.0F * Mth.DEG_TO_RAD;
    private static final float SUNRAKU_L_ARM_Y = -72.0F * Mth.DEG_TO_RAD;
    private static final float SUNRAKU_L_ARM_Z = -30.0F * Mth.DEG_TO_RAD;
    private static final float SUNRAKU_L_ELB_X = -36.0F * Mth.DEG_TO_RAD;

    // Bù khớp vai bám khít vào thân contrapposto (+15°, -18°, +3.5°)
    private static final float DUAL_V14_R_POS_X = -0.02F;
    private static final float DUAL_V14_R_POS_Y = -0.37F;
    private static final float DUAL_V14_R_POS_Z = -1.05F;
    private static final float DUAL_V14_L_POS_X = -0.53F;
    private static final float DUAL_V14_L_POS_Y = 0.21F;
    private static final float DUAL_V14_L_POS_Z = 2.04F;

    // =========================================================================
    // DÁNG CHẠY SĂN MỒI SUNRAKU (từ bản trước f218227):
    // Đổ thấp người (`rootPitch=-14°`, `rootY=-0.16`, `bodyX=+20.9°`, `headX=-14.8°`),
    // 2 tay vẩy ngược gọn dọc hông (`rArmX=+0.78/+44.7°`, `lArmX=+0.86/+49.3°`, khuỷu `-0.32/-0.30`)!
    // =========================================================================
    private static final float DUAL_RUN_R_ARM_X = 0.78F;
    private static final float DUAL_RUN_R_ARM_Y = -0.10F;
    private static final float DUAL_RUN_R_ARM_Z = 0.28F;
    private static final float DUAL_RUN_R_ELB_X = -0.32F;
    private static final float DUAL_RUN_L_ARM_X = 0.86F;
    private static final float DUAL_RUN_L_ARM_Y = 0.10F;
    private static final float DUAL_RUN_L_ARM_Z = -0.28F;
    private static final float DUAL_RUN_L_ELB_X = -0.30F;

    private static final float DUAL_RUN_RIGHT_PITCH = -27.90F;
    private static final float DUAL_RUN_RIGHT_ROLL = -32.62F;
    private static final float DUAL_RUN_RIGHT_YAW = 5.40F;
    private static final float DUAL_RUN_RIGHT_OFF_X = 0.0F;
    private static final float DUAL_RUN_RIGHT_OFF_Y = 0.0F;
    private static final float DUAL_RUN_RIGHT_OFF_Z = 0.0F;

    private static final float DUAL_RUN_LEFT_PITCH = -107.45F;
    private static final float DUAL_RUN_LEFT_ROLL = -21.52F;
    private static final float DUAL_RUN_LEFT_YAW = 152.63F;
    private static final float DUAL_RUN_LEFT_OFF_X = 0.0F;
    private static final float DUAL_RUN_LEFT_OFF_Y = 0.0F;
    private static final float DUAL_RUN_LEFT_OFF_Z = 0.0F;

    // =========================================================================
    // CHỐT CỨNG v13: TOGETSU FUSED 2H IDLE (`scale 0.75F`, 1-DOF Elbows)
    // =========================================================================
    private static final float FUSED_R_ARM_X = -34.0F * Mth.DEG_TO_RAD;
    private static final float FUSED_R_ARM_Y = -20.0F * Mth.DEG_TO_RAD;
    private static final float FUSED_R_ARM_Z = 14.0F * Mth.DEG_TO_RAD;
    private static final float FUSED_R_ELB_X = -52.0F * Mth.DEG_TO_RAD;

    private static final float FUSED_L_ARM_X = -100.84F * Mth.DEG_TO_RAD;
    private static final float FUSED_L_ARM_Y = 63.03F * Mth.DEG_TO_RAD;
    private static final float FUSED_L_ARM_Z = -45.84F * Mth.DEG_TO_RAD;
    private static final float FUSED_L_ELB_X = -7.45F * Mth.DEG_TO_RAD;

    private static final float FUSED_BLADE_PITCH = -33.38F;
    private static final float FUSED_BLADE_ROLL = 0.75F;
    private static final float FUSED_BLADE_YAW = 163.03F;
    private static final float FUSED_BLADE_OFF_Y = 0.08F;

    // Dáng chạy Song Nguyệt Hợp Nhất (từ bản trước f218227: vác đại đao sau vai, đổ thấp `rootPitch=-14°`!)
    private static final float FUSED_RUN_BLADE_PITCH = 67.51F;
    private static final float FUSED_RUN_BLADE_ROLL = -56.35F;
    private static final float FUSED_RUN_BLADE_YAW = -37.93F;

    // Pose Gồng Rút Kiếm Zenitsu (Hekireki Issen / Iaijutsu)
    private static final float CHARGE_BLADE_PITCH = -162.55F;
    private static final float CHARGE_BLADE_ROLL = 44.82F;
    private static final float CHARGE_BLADE_YAW = -16.75F;

    // Pose Bùng Nổ Rút Kiếm Ngang (Hekireki Issen)
    private static final float VORPAL_START_PITCH = -62.61F;
    private static final float VORPAL_START_ROLL = 34.84F;
    private static final float VORPAL_START_YAW = 97.14F;
    private static final float VORPAL_END_PITCH = -72.72F;
    private static final float VORPAL_END_ROLL = 36.35F;
    private static final float VORPAL_END_YAW = 107.82F;

    private static final class PlayerState {
        float prevStanceBlend = 0.0F;
        float stanceBlend = 0.0F;
        float prevFusedBlend = 0.0F;
        float fusedBlend = 0.0F;
        float prevSprintBlend = 0.0F;
        float sprintBlend = 0.0F;
        float prevSneakBlend = 0.0F;
        float sneakBlend = 0.0F;
        float prevAirBlend = 0.0F;
        float airBlend = 0.0F;
        float prevAirAscend = 0.5F;
        float airAscend = 0.5F;
        long sprintGraceUntilTick = -1000L;

        boolean attacking = false;
        TogetsuMoveType moveType = TogetsuMoveType.DUAL_1;
        long startTick = -1000L;
        float durationTicks = 11.0F;
        float attackYaw = 0.0F;
        float hitStopTicksLeft = 0.0F;
        float hitStopAccumulated = 0.0F;
        boolean morphFlashSpawned = false;

        boolean hasTransitionFrom = false;
        final FullBodyPose idlePose = new FullBodyPose();
        final FullBodyPose blendFromPose = new FullBodyPose();
        final FullBodyPose lastComputedPose = new FullBodyPose();
        final FullBodyPose reusablePose = new FullBodyPose();
        boolean wasOnGround = true;
        long pendingAirLandingUntilTick = -1000L;
        long lastSeenTick = 0L;

        float getStanceBlend(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevStanceBlend, stanceBlend), 0.0F, 1.0F);
        }

        float getFusedBlend(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevFusedBlend, fusedBlend), 0.0F, 1.0F);
        }

        float getSprintBlend(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevSprintBlend, sprintBlend), 0.0F, 1.0F);
        }

        float getSneakBlend(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevSneakBlend, sneakBlend), 0.0F, 1.0F);
        }

        float getAirBlend(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevAirBlend, airBlend), 0.0F, 1.0F);
        }

        float getAirAscend(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevAirAscend, airAscend), 0.0F, 1.0F);
        }

        float getEffectiveElapsed(long tick, float pt) {
            float raw = (tick - startTick) + pt;
            float frozen = hitStopAccumulated + (hitStopTicksLeft > 0.0F ? Math.min(pt, hitStopTicksLeft) : 0.0F);
            return Math.max(0.0F, raw - frozen);
        }

        boolean isActive(long tick, float pt) {
            if (!attacking)
                return false;
            float elapsed = getEffectiveElapsed(tick, pt);
            return elapsed >= -0.25F && elapsed < durationTicks;
        }

        float getAlpha(long tick, float pt) {
            if (!attacking || durationTicks <= 0.1F)
                return 0.0F;
            float elapsed = getEffectiveElapsed(tick, pt);
            return Mth.clamp(elapsed / durationTicks, 0.0F, 1.0F);
        }
    }

    private static final Int2ObjectOpenHashMap<PlayerState> STATES = new Int2ObjectOpenHashMap<>();
    private static long clientTick = 0L;
    private static ClientLevel lastLevel = null;

    private TogetsuAnimManager() {
    }

    public static long getClientTick() {
        return clientTick;
    }

    public static boolean isHoldingTogetsuReady(@Nullable Player player) {
        return player != null
                && player.isAlive()
                && player.getMainHandItem().is(ModItems.TOGETSU)
                && player.getOffhandItem().isEmpty()
                && !player.isFallFlying()
                && !player.isSwimming()
                && !player.isSleeping()
                && !player.isAutoSpinAttack();
    }

    public static boolean isTogetsuAttacking(@Nullable Player player) {
        if (!isHoldingTogetsuReady(player)) {
            return false;
        }
        PlayerState st = STATES.get(player.getId());
        return st != null && st.attacking;
    }

    @Nullable
    public static FullBodyPose getLastComputedPose(int playerId) {
        PlayerState st = STATES.get(playerId);
        return st != null ? st.lastComputedPose : null;
    }

    public static void triggerHitStop(int playerId, float ticks) {
        PlayerState st = STATES.get(playerId);
        if (st != null && st.attacking) {
            st.hitStopTicksLeft = Math.max(st.hitStopTicksLeft, Mth.clamp(ticks, 0.5F, 3.0F));
        }
    }

    /**
     * Quyết định thời điểm hiển thị 1 thanh Kiếm Cong Song Nguyệt (`true`) hay 2
     * thanh Song Đao (`false`):
     * - Eclipse Hit 4 (`DUAL_4` — Morphing Finisher): tự động ghép mượt sang Kiếm
     * Cong 1 Tay ở `14%..90%` rồi tự tách về Song Đao!
     * - Signature RMB (`CRESCENT_WAVE_SLASH`): tự chuyển nhanh sang Kiếm Cong 1 Tay
     * trong `0%..85%` để rút kiếm phóng sóng!
     * - `FUSE_TRANSFORM` / `UNFUSE_SPLIT` / `CRESCENT_VORPAL`: đồng bộ chính xác
     * mốc ghép/tách!
     */
    public static boolean shouldRenderAsFused(int playerId, ItemStack stack, float partialTick) {
        PlayerState st = STATES.get(playerId);
        if (st != null && st.isActive(clientTick, partialTick)) {
            float alpha = st.getAlpha(clientTick, partialTick);
            if (st.moveType == TogetsuMoveType.CRESCENT_WAVE_SLASH) {
                return alpha < 0.85F || TogetsuItem.isFused(stack);
            }
            if (st.moveType == TogetsuMoveType.FUSE_TRANSFORM) {
                return alpha >= 0.50F;
            }
            if (st.moveType == TogetsuMoveType.UNFUSE_SPLIT) {
                return alpha < 0.40F;
            }
            if (st.moveType == TogetsuMoveType.CRESCENT_VORPAL_CHARGE) {
                return true;
            }
            if (st.moveType == TogetsuMoveType.CRESCENT_VORPAL) {
                return alpha < 0.78F;
            }
        }
        return TogetsuItem.isFused(stack);
    }

    public static boolean shouldMirrorOffhand(Player player, ItemStack mainStack, float partialTick) {
        if (!mainStack.is(ModItems.TOGETSU) || !player.getOffhandItem().isEmpty()) {
            return false;
        }
        return !shouldRenderAsFused(player.getId(), mainStack, partialTick);
    }

    public static float getActionProgress(int playerId, float partialTick) {
        PlayerState st = STATES.get(playerId);
        if (st == null || !st.isActive(clientTick, partialTick)) {
            return 0.0F;
        }
        return st.getAlpha(clientTick, partialTick);
    }

    public static TogetsuMoveType getMoveType(int playerId) {
        PlayerState st = STATES.get(playerId);
        return st != null ? st.moveType : TogetsuMoveType.DUAL_1;
    }

    public static float getSprintBlend(int playerId, float partialTick) {
        PlayerState st = STATES.get(playerId);
        if (st == null)
            return 0.0F;
        float s = st.getSprintBlend(partialTick) * st.getStanceBlend(partialTick);
        return s * s * (3.0F - 2.0F * s);
    }

    public static void clearAll() {
        STATES.clear();
        TogetsuVfxRenderer.clear();
    }

    public static void tickClient(Minecraft mc) {
        clientTick++;
        ClientLevel level = mc.level;
        if (level != lastLevel) {
            lastLevel = level;
            clearAll();
        }
        if (level == null || mc.isPaused()) {
            return;
        }

        for (Player player : level.players()) {
            boolean ready = isHoldingTogetsuReady(player);
            PlayerState st = STATES.get(player.getId());
            if (!ready && st == null) {
                continue;
            }
            if (st == null) {
                st = new PlayerState();
                st.wasOnGround = player.onGround();
                boolean fused = TogetsuItem.isFused(player.getMainHandItem());
                st.fusedBlend = fused ? 1.0F : 0.0F;
                st.prevFusedBlend = st.fusedBlend;
                STATES.put(player.getId(), st);
            }
            st.lastSeenTick = clientTick;
            st.prevStanceBlend = st.stanceBlend;
            st.prevFusedBlend = st.fusedBlend;
            st.prevSprintBlend = st.sprintBlend;
            st.prevSneakBlend = st.sneakBlend;
            st.prevAirBlend = st.airBlend;
            st.prevAirAscend = st.airAscend;

            if (ready) {
                // Zero-Jitter Standard: khóa tức thì stance = 1.0F để không bao giờ lọt frame
                // bob vanilla!
                st.stanceBlend = 1.0F;
                st.prevStanceBlend = 1.0F;
                boolean targetFused = shouldRenderAsFused(player.getId(), player.getMainHandItem(), 0.0F);
                st.fusedBlend = targetFused
                        ? Math.min(1.0F, st.fusedBlend + FUSED_BLEND_RATE)
                        : Math.max(0.0F, st.fusedBlend - FUSED_BLEND_RATE);

                boolean movingFast = player.walkAnimation.speed() > 0.22F
                        || player.getDeltaMovement().horizontalDistanceSqr() > 0.008;
                boolean sprintingNow = !player.isCrouching() && player.isSprinting() && movingFast;
                if (sprintingNow) {
                    st.sprintGraceUntilTick = clientTick + 6L;
                }
                boolean sprintActive = !player.isCrouching() && (sprintingNow
                        || (clientTick <= st.sprintGraceUntilTick && movingFast));
                st.sprintBlend = sprintActive
                        ? Math.min(1.0F, st.sprintBlend + SPRINT_BLEND_IN)
                        : Math.max(0.0F, st.sprintBlend - SPRINT_BLEND_OUT);

                // Sneak Low Guard (v14) & Airborne Falcon Glide (v14 — tách mượt pha nhảy lên /
                // rơi xuống)
                boolean sneakActive = player.isCrouching() && player.onGround();
                st.sneakBlend = sneakActive
                        ? Math.min(1.0F, st.sneakBlend + SNEAK_BLEND_IN)
                        : Math.max(0.0F, st.sneakBlend - SNEAK_BLEND_OUT);

                boolean airActive = !player.onGround() && !player.isInWater()
                        && !player.onClimbable() && !player.isPassenger();
                st.airBlend = airActive
                        ? Math.min(1.0F, st.airBlend + AIR_BLEND_IN)
                        : Math.max(0.0F, st.airBlend - AIR_BLEND_OUT);
                if (airActive) {
                    float targetAsc = player.getDeltaMovement().y >= -0.02 ? 1.0F : 0.0F;
                    st.airAscend = Mth.approach(st.airAscend, targetAsc, AIR_ASCEND_RATE);
                }

                // Cập nhật hit-stop 0.08s (~1.6 ticks) cho cú chém kết liễu Hit 5!
                if (st.attacking && st.hitStopTicksLeft > 0.0F) {
                    float step = Math.min(1.0F, st.hitStopTicksLeft);
                    st.hitStopAccumulated += step;
                    st.hitStopTicksLeft = Math.max(0.0F, st.hitStopTicksLeft - step);
                }

                // Lóe vòng xung kích 2D tối giản (1 quad) trước ngực (1.2 block)
                // đúng thời điểm va chạm của Hit 5 Vorpal Twin-Moon X-Cross Finisher (DUAL_5)!
                if (st.attacking && st.moveType == TogetsuMoveType.DUAL_5 && !st.morphFlashSpawned
                        && st.getAlpha(clientTick, 0.5F) >= 0.40F) {
                    st.morphFlashSpawned = true;
                    float yawRad = player.getYRot() * Mth.DEG_TO_RAD;
                    TogetsuVfxRenderer.spawnFusionShockwave(
                            player.position().add(-Math.sin(yawRad) * 1.2, player.getEyeHeight() - 0.32,
                                    Math.cos(yawRad) * 1.2),
                            false, clientTick);
                }

                // Cho phép hủy sớm khung hồi chiêu khi chạy nước rút (giữ trọn 86% cho Hit 5
                // Đòn Đặc Biệt!)
                float cancelAt = (st.moveType == TogetsuMoveType.DUAL_5) ? 0.86F : 0.62F;
                if (st.attacking && !st.moveType.isLockedSkill() && sprintingNow
                        && st.getAlpha(clientTick, 0.0F) >= cancelAt) {
                    st.attacking = false;
                    st.hasTransitionFrom = false;
                }

                // Đã gỡ combo không chiến mở rộng (DUAL_AIR_SLASH / DUAL_LANDING_DASH)
                st.pendingAirLandingUntilTick = -1000L;
            } else {
                ItemStack main = player.getMainHandItem();
                if (main.is(ModItems.DUAL_KNIFE) || main.is(ModItems.EXCALIBUR)
                        || main.is(ModItems.KATANA) || main.is(ModItems.SEA_TRIDENT)
                        || main.is(ModItems.MURAMASA) || main.is(ModItems.CRIMSON_POLEARM)
                        || main.is(ModItems.NIGHT_SKY_BLADE) || main.is(ModItems.BLUE_ROSE_SWORD)) {
                    st.stanceBlend = 0.0F;
                    st.prevStanceBlend = 0.0F;
                    st.sprintBlend = 0.0F;
                    st.prevSprintBlend = 0.0F;
                    st.sneakBlend = 0.0F;
                    st.prevSneakBlend = 0.0F;
                    st.airBlend = 0.0F;
                    st.prevAirBlend = 0.0F;
                    st.lastComputedPose.reset();
                } else {
                    st.stanceBlend = Math.max(0.0F, st.stanceBlend - STANCE_BLEND_OUT);
                    st.sprintBlend = Math.max(0.0F, st.sprintBlend - SPRINT_BLEND_OUT);
                    st.sneakBlend = Math.max(0.0F, st.sneakBlend - SNEAK_BLEND_OUT);
                    st.airBlend = Math.max(0.0F, st.airBlend - AIR_BLEND_OUT);
                }
                st.attacking = false;
                st.hasTransitionFrom = false;
                st.hitStopTicksLeft = 0.0F;
                st.hitStopAccumulated = 0.0F;
                st.pendingAirLandingUntilTick = -1000L;
                if (st.stanceBlend <= 0.002F && st.prevStanceBlend <= 0.002F) {
                    st.lastComputedPose.reset();
                }
            }
            st.wasOnGround = player.onGround();

            if (st.attacking && st.getEffectiveElapsed(clientTick, 0.0F) >= st.durationTicks + 1.5F) {
                st.attacking = false;
                st.hasTransitionFrom = false;
            }
        }

        if ((clientTick & 31L) == 0L && !STATES.isEmpty()) {
            STATES.int2ObjectEntrySet().removeIf(e -> {
                PlayerState s = e.getValue();
                return (clientTick - s.lastSeenTick) > 60L
                        || (s.stanceBlend <= 0.001F && s.prevStanceBlend <= 0.001F && !s.attacking);
            });
        }
    }

    public static void triggerLocalOptimistic(LocalPlayer player, TogetsuMoveType move, float durationTicks) {
        PlayerState st = STATES.computeIfAbsent(player.getId(), id -> new PlayerState());
        st.lastSeenTick = clientTick;
        startMove(st, player, move, durationTicks, player.getYRot());
    }

    public static void onSyncPacket(ClientLevel level, TogetsuSyncPayload payload) {
        PlayerState st = STATES.computeIfAbsent(payload.playerId(), id -> new PlayerState());
        st.lastSeenTick = clientTick;
        TogetsuMoveType move = TogetsuMoveType.byId(payload.moveId());

        // Bỏ qua lặp animation nếu client vừa dự đoán cục bộ trong vòng 2 tick (nhưng
        // VFX đặc biệt vẫn xử lý ở ClientState!)
        boolean recentSame = st.attacking && st.moveType == move && (clientTick - st.startTick) <= 2L;
        Entity ent = level.getEntity(payload.playerId());
        if (!recentSame || move.isLockedSkill()) {
            // Không restart CRESCENT_VORPAL_CHARGE khi nhận các nhịp mạch năng lượng 10..70
            // ticks!
            if (move == TogetsuMoveType.CRESCENT_VORPAL_CHARGE
                    && st.attacking && st.moveType == TogetsuMoveType.CRESCENT_VORPAL_CHARGE) {
                return;
            }
            // Không restart DUAL_PIN_FLURRY ở từng gói đâm 1..12 (chỉ bắt đầu 1 lần ở cú đè
            // xuống VFX_PIN_IMPACT!)
            if (move == TogetsuMoveType.DUAL_PIN_FLURRY
                    && (payload.vfxKind() == TogetsuSyncPayload.VFX_PIN_STAB_WAXING
                            || payload.vfxKind() == TogetsuSyncPayload.VFX_PIN_STAB_WANING)
                    && st.attacking && st.moveType == TogetsuMoveType.DUAL_PIN_FLURRY) {
                return;
            }
            startMove(st, ent instanceof Player p ? p : null, move, payload.durationTicks(), payload.yawDeg());
        }
    }

    private static void startMove(PlayerState st, @Nullable Player player, TogetsuMoveType move,
            float durationTicks, float yawDeg) {
        boolean chained = st.attacking && (clientTick - st.startTick) < st.durationTicks + 4.0F;
        if (chained) {
            st.blendFromPose.copyFrom(st.lastComputedPose);
            st.hasTransitionFrom = true;
        } else {
            st.hasTransitionFrom = false;
        }
        st.attacking = true;
        st.moveType = move;
        st.startTick = clientTick;
        st.durationTicks = Mth.clamp(durationTicks, 4.5F, 86.0F);
        st.attackYaw = yawDeg;
        st.hitStopTicksLeft = 0.0F;
        st.hitStopAccumulated = 0.0F;
        st.morphFlashSpawned = false;

        if (move == TogetsuMoveType.DUAL_AIR_SLASH) {
            st.pendingAirLandingUntilTick = clientTick + 16L;
        } else if (move != TogetsuMoveType.DUAL_LANDING_DASH) {
            st.pendingAirLandingUntilTick = -1000L;
        }

        if (player != null && !move.isLockedSkill()) {
            TogetsuVfxRenderer.spawnSlashTrail(
                    player.getId(),
                    player.position().add(0.0, player.getBbHeight() * 0.56, 0.0),
                    yawDeg,
                    player.getXRot(),
                    move,
                    st.durationTicks,
                    clientTick);
        }
    }

    @Nullable
    public static FullBodyPose evaluatePose(Player player, float partialTick, float limbSwingAmount, float ageInTicks) {
        PlayerState st = STATES.get(player.getId());
        if (st == null) {
            if (!isHoldingTogetsuReady(player)) {
                return null;
            }
            st = new PlayerState();
            st.wasOnGround = player.onGround();
            st.stanceBlend = 1.0F;
            st.prevStanceBlend = 1.0F;
            boolean fusedInit = TogetsuItem.isFused(player.getMainHandItem());
            st.fusedBlend = fusedInit ? 1.0F : 0.0F;
            st.prevFusedBlend = st.fusedBlend;
            st.lastSeenTick = clientTick;
            STATES.put(player.getId(), st);
        } else if (isHoldingTogetsuReady(player)) {
            st.stanceBlend = 1.0F;
            st.prevStanceBlend = 1.0F;
        }
        float stance = st.getStanceBlend(partialTick);
        if (stance <= 0.002F) {
            st.lastComputedPose.reset();
            return null;
        }

        float fused = st.getFusedBlend(partialTick);
        float sprint = st.getSprintBlend(partialTick);
        float sneak = st.getSneakBlend(partialTick);
        float air = st.getAirBlend(partialTick);
        float airAscend = st.getAirAscend(partialTick);
        float sSmooth = smootherstep(stance);
        float fSmooth = smootherstep(fused);
        float spSmooth = smootherstep(sprint);
        float snSmooth = smootherstep(sneak);
        float airSmooth = smootherstep(air);
        float walkSpeed = player.walkAnimation.speed(partialTick);
        float walkPhase = player.walkAnimation.position(partialTick);

        FullBodyPose pose = st.reusablePose;
        pose.reset();

        buildIdlePose(st.idlePose, sSmooth, fSmooth, spSmooth, snSmooth, airSmooth, airAscend,
                walkSpeed, walkPhase, ageInTicks, player.isCrouching());
        pose.copyFrom(st.idlePose);

        if (st.isActive(clientTick, partialTick)) {
            float alpha = st.getAlpha(clientTick, partialTick);
            if (st.moveType.isDualComboMove()) {
                pose.rootYawDeg = 0.0F;
                pose.rootPitchDeg = 0.0F;
                pose.rootRollDeg = 0.0F;
                pose.rootTranslateY = 0.0F;
                pose.bodyX = 0.0F;
                pose.bodyY = 0.0F;
                pose.bodyZ = 0.0F;
                pose.headAddX = 0.0F;
                pose.headAddY = 0.0F;
                pose.rightLegX = pose.rightLegY = pose.rightLegZ = 0.0F;
                pose.leftLegX = pose.leftLegY = pose.leftLegZ = 0.0F;
                pose.rightBladePitchDeg = pose.rightBladeRollDeg = pose.rightBladeYawDeg = 0.0F;
                pose.leftBladePitchDeg = pose.leftBladeRollDeg = pose.leftBladeYawDeg = 0.0F;
            }
            applyActionPose(pose, st.idlePose, st.moveType, alpha, walkSpeed, spSmooth);

            if (st.moveType.isDualComboMove()) {
                float enterWin = Math.min(2.0F / Math.max(4.0F, st.durationTicks), 0.24F);
                float exitStart = (st.moveType == TogetsuMoveType.DUAL_5) ? 0.80F : 0.72F;
                if (alpha < enterWin) {
                    float enterT = smootherstep(alpha / enterWin);
                    pose.blendFrom(st.hasTransitionFrom ? st.blendFromPose : st.idlePose, enterT);
                } else if (alpha > exitStart) {
                    float backT = smootherstep((alpha - exitStart) / (1.0F - exitStart));
                    pose.blendFrom(st.idlePose, 1.0F - backT);
                    pose.isAttacking = true;
                }
            } else {
                float enterWin = Math.min(2.2F / Math.max(4.0F, st.durationTicks), 0.22F);
                if (alpha < enterWin) {
                    float chainT = smootherstep(alpha / enterWin);
                    pose.blendFrom(st.hasTransitionFrom ? st.blendFromPose : st.idlePose, chainT);
                } else if (alpha > 0.86F) {
                    pose.blendFrom(st.idlePose, 1.0F - smootherstep((alpha - 0.86F) / 0.14F));
                    pose.isAttacking = true;
                }
            }
            if (sSmooth < 0.99F) {
                scalePose(pose, sSmooth);
            }
        }

        st.lastComputedPose.copyFrom(pose);
        return pose;
    }

    private static float smootherstep(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x * x * x * (x * (x * 6.0F - 15.0F) + 10.0F);
    }

    private static float easeOutExpo(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x >= 1.0F ? 1.0F : 1.0F - (float) Math.pow(2.0, -10.0 * x);
    }

    private static void buildIdlePose(FullBodyPose out, float stance, float fused, float sprint,
            float sneak, float air, float airAscend,
            float walkSpeed, float walkPhase, float ageInTicks, boolean crouching) {
        out.reset();
        float moveWeight = Mth.clamp(walkSpeed * 1.35F, 0.0F, 1.0F);
        float idleLeg = Mth.clamp(1.0F - moveWeight * 1.20F, 0.0F, 1.0F) * (1.0F - sprint);
        float crouchScale = Mth.lerp(sneak, 1.0F, 0.55F);

        // A. CHỐT CỨNG v14 TOGETSU DUAL — Asymmetric Crescent Guard (Contrapposto
        // -1.8px, Roll=0°, 1-DOF Elbows, Đầu 0°, 0% Jitter!)
        float contraWeight = (1.0F - moveWeight * 0.35F) * (1.0F - sprint) * (1.0F - air) * (1.0F - sneak * 0.35F);
        float dRootYaw = 0.0F;
        float dRootPitch = 0.0F;
        float dRootY = -0.1125F * crouchScale;
        float dBodyX = (15.0F * Mth.DEG_TO_RAD) * crouchScale;
        float dBodyY = (-18.0F * Mth.DEG_TO_RAD) * contraWeight;
        float dBodyZ = (3.5F * Mth.DEG_TO_RAD) * crouchScale * contraWeight;
        float dHeadX = (-11.0F * Mth.DEG_TO_RAD) * crouchScale;
        float dHeadY = 0.0F;
        float dHeadZ = (-2.0F * Mth.DEG_TO_RAD) * crouchScale * contraWeight;

        float dRArmX = SUNRAKU_R_ARM_X;
        float dRArmY = SUNRAKU_R_ARM_Y;
        float dRArmZ = SUNRAKU_R_ARM_Z;
        float dRElbX = SUNRAKU_R_ELB_X;

        float dLArmX = SUNRAKU_L_ARM_X;
        float dLArmY = SUNRAKU_L_ARM_Y;
        float dLArmZ = SUNRAKU_L_ARM_Z;
        float dLElbX = SUNRAKU_L_ELB_X;

        float dRLegX = -24.0F * Mth.DEG_TO_RAD;
        float dRLegY = -6.0F * Mth.DEG_TO_RAD;
        float dRLegZ = 7.0F * Mth.DEG_TO_RAD;
        float dLLegX = 20.0F * Mth.DEG_TO_RAD;
        float dLLegY = -14.0F * Mth.DEG_TO_RAD;
        float dLLegZ = -7.0F * Mth.DEG_TO_RAD;

        float dualRPitch = SUNRAKU_RIGHT_PITCH;
        float dualRRoll = SUNRAKU_RIGHT_ROLL;
        float dualRYaw = SUNRAKU_RIGHT_YAW;
        float dualROffX = SUNRAKU_RIGHT_OFF_X;
        float dualROffY = SUNRAKU_RIGHT_OFF_Y;
        float dualROffZ = SUNRAKU_RIGHT_OFF_Z;

        float dualLPitch = SUNRAKU_LEFT_PITCH;
        float dualLRoll = SUNRAKU_LEFT_ROLL;
        float dualLYaw = SUNRAKU_LEFT_YAW;
        float dualLOffX = SUNRAKU_LEFT_OFF_X;
        float dualLOffY = SUNRAKU_LEFT_OFF_Y;
        float dualLOffZ = SUNRAKU_LEFT_OFF_Z;

        // A1. v14 SNEAK LOW GUARD (thu gọn 2 tay gập khuỷu sâu -62°/-66°, lưỡi hạ thấp
        // sát sườn, 0% jitter!)
        if (sneak > 0.001F) {
            dRootY = Mth.lerp(sneak, dRootY, -0.05F);
            dBodyY = Mth.lerp(sneak, dBodyY, -14.0F * Mth.DEG_TO_RAD * (1.0F - moveWeight * 0.35F));
            dBodyZ = Mth.lerp(sneak, dBodyZ, 2.5F * Mth.DEG_TO_RAD);
            dHeadX = Mth.lerp(sneak, dHeadX, -15.0F * Mth.DEG_TO_RAD);
            dHeadZ = Mth.lerp(sneak, dHeadZ, -1.5F * Mth.DEG_TO_RAD);

            dRArmX = Mth.lerp(sneak, dRArmX, -20.0F * Mth.DEG_TO_RAD);
            dRArmY = Mth.lerp(sneak, dRArmY, 18.0F * Mth.DEG_TO_RAD);
            dRArmZ = Mth.lerp(sneak, dRArmZ, 20.0F * Mth.DEG_TO_RAD);
            dRElbX = Mth.lerp(sneak, dRElbX, -62.0F * Mth.DEG_TO_RAD);

            dLArmX = Mth.lerp(sneak, dLArmX, 10.0F * Mth.DEG_TO_RAD);
            dLArmY = Mth.lerp(sneak, dLArmY, -58.0F * Mth.DEG_TO_RAD);
            dLArmZ = Mth.lerp(sneak, dLArmZ, -24.0F * Mth.DEG_TO_RAD);
            dLElbX = Mth.lerp(sneak, dLElbX, -66.0F * Mth.DEG_TO_RAD);

            dualRPitch = Mth.rotLerp(sneak, dualRPitch, -30.0F);
            dualRYaw = Mth.rotLerp(sneak, dualRYaw, -16.0F);
            dualLPitch = Mth.rotLerp(sneak, dualLPitch, 8.0F);
            dualLYaw = Mth.rotLerp(sneak, dualLYaw, 20.0F);
        }

        // A2. DÁNG CHẠY SĂN MỒI SUNRAKU (từ bản trước f218227: đổ thấp `rootPitch=-14°`, `rootY=-0.16`, 2 tay vẩy ngược dọc hông theo bước chạy!)
        float strideSin = Mth.sin(walkPhase * 0.6662F) * moveWeight;
        if (sprint > 0.001F) {
            dRootYaw = Mth.lerp(sprint, dRootYaw, 0.0F);
            dRootPitch = Mth.lerp(sprint, dRootPitch, -14.0F * crouchScale);
            dRootY = Mth.lerp(sprint, dRootY, -0.16F * crouchScale);
            dBodyX = Mth.lerp(sprint, dBodyX, (0.2443F + 0.12F) * crouchScale);
            dBodyY = Mth.lerp(sprint, dBodyY, 0.0F);
            dBodyZ = Mth.lerp(sprint, dBodyZ, 0.0F);
            dHeadX = Mth.lerp(sprint, dHeadX, -0.2580F);
            dHeadY = Mth.lerp(sprint, dHeadY, 0.0F);
            dHeadZ = Mth.lerp(sprint, dHeadZ, 0.0F);
            dRArmX = Mth.lerp(sprint, dRArmX, DUAL_RUN_R_ARM_X + strideSin * 0.14F);
            dRArmY = Mth.lerp(sprint, dRArmY, DUAL_RUN_R_ARM_Y);
            dRArmZ = Mth.lerp(sprint, dRArmZ, DUAL_RUN_R_ARM_Z);
            dRElbX = Mth.lerp(sprint, dRElbX, DUAL_RUN_R_ELB_X);
            dLArmX = Mth.lerp(sprint, dLArmX, DUAL_RUN_L_ARM_X - strideSin * 0.14F);
            dLArmY = Mth.lerp(sprint, dLArmY, DUAL_RUN_L_ARM_Y);
            dLArmZ = Mth.lerp(sprint, dLArmZ, DUAL_RUN_L_ARM_Z);
            dLElbX = Mth.lerp(sprint, dLElbX, DUAL_RUN_L_ELB_X);

            dualRPitch = Mth.rotLerp(sprint, dualRPitch, DUAL_RUN_RIGHT_PITCH);
            dualRRoll = Mth.rotLerp(sprint, dualRRoll, DUAL_RUN_RIGHT_ROLL);
            dualRYaw = Mth.rotLerp(sprint, dualRYaw, DUAL_RUN_RIGHT_YAW);
            dualROffX = Mth.lerp(sprint, dualROffX, DUAL_RUN_RIGHT_OFF_X);
            dualROffY = Mth.lerp(sprint, dualROffY, DUAL_RUN_RIGHT_OFF_Y);
            dualROffZ = Mth.lerp(sprint, dualROffZ, DUAL_RUN_RIGHT_OFF_Z);

            dualLPitch = Mth.rotLerp(sprint, dualLPitch, DUAL_RUN_LEFT_PITCH);
            dualLRoll = Mth.rotLerp(sprint, dualLRoll, DUAL_RUN_LEFT_ROLL);
            dualLYaw = Mth.rotLerp(sprint, dualLYaw, DUAL_RUN_LEFT_YAW);
            dualLOffX = Mth.lerp(sprint, dualLOffX, DUAL_RUN_LEFT_OFF_X);
            dualLOffY = Mth.lerp(sprint, dualLOffY, DUAL_RUN_LEFT_OFF_Y);
            dualLOffZ = Mth.lerp(sprint, dualLOffZ, DUAL_RUN_LEFT_OFF_Z);
        }

        // A3. v14 AIRBORNE FALCON GLIDE (pha nhảy lên cuộn lực `airAscend=1` -> pha rơi
        // xuống dang cánh ưng `airAscend=0`, 0% jitter!)
        if (air > 0.001F) {
            dRootPitch = Mth.lerp(air, dRootPitch, 0.0F);
            float asc = smootherstep(airAscend);
            float aRootY = Mth.lerp(asc, -0.05F, -0.025F);
            float aBodyX = Mth.lerp(asc, 16.0F, 14.0F) * Mth.DEG_TO_RAD;
            float aBodyY = Mth.lerp(asc, 0.0F, -10.0F) * Mth.DEG_TO_RAD;
            float aHeadX = Mth.lerp(asc, -12.0F, -10.0F) * Mth.DEG_TO_RAD;

            float aRArmX = Mth.lerp(asc, -16.0F, -38.0F) * Mth.DEG_TO_RAD;
            float aRArmY = Mth.lerp(asc, 18.0F, 22.0F) * Mth.DEG_TO_RAD;
            float aRArmZ = Mth.lerp(asc, 38.0F, 28.0F) * Mth.DEG_TO_RAD;
            float aRElbX = Mth.lerp(asc, -32.0F, -56.0F) * Mth.DEG_TO_RAD;

            float aLArmX = Mth.lerp(asc, -16.0F, 16.0F) * Mth.DEG_TO_RAD;
            float aLArmY = Mth.lerp(asc, -18.0F, -66.0F) * Mth.DEG_TO_RAD;
            float aLArmZ = Mth.lerp(asc, -38.0F, -34.0F) * Mth.DEG_TO_RAD;
            float aLElbX = Mth.lerp(asc, -32.0F, -58.0F) * Mth.DEG_TO_RAD;

            float aRLegX = Mth.lerp(asc, -18.0F, -32.0F) * Mth.DEG_TO_RAD;
            float aRLegY = Mth.lerp(asc, 0.0F, -6.0F) * Mth.DEG_TO_RAD;
            float aRLegZ = Mth.lerp(asc, 10.0F, 8.0F) * Mth.DEG_TO_RAD;
            float aLLegX = Mth.lerp(asc, 24.0F, 18.0F) * Mth.DEG_TO_RAD;
            float aLLegY = Mth.lerp(asc, 0.0F, -10.0F) * Mth.DEG_TO_RAD;
            float aLLegZ = Mth.lerp(asc, -10.0F, -8.0F) * Mth.DEG_TO_RAD;

            float aRPitch = Mth.rotLerp(asc, -26.0F, -52.0F);
            float aRYaw = Mth.rotLerp(asc, -22.0F, -18.0F);
            float aLPitch = Mth.rotLerp(asc, -26.0F, -14.0F);
            float aLYaw = Mth.rotLerp(asc, 22.0F, 24.0F);

            dRootY = Mth.lerp(air, dRootY, aRootY);
            dBodyX = Mth.lerp(air, dBodyX, aBodyX);
            dBodyY = Mth.lerp(air, dBodyY, aBodyY);
            dBodyZ = Mth.lerp(air, dBodyZ, 0.0F);
            dHeadX = Mth.lerp(air, dHeadX, aHeadX);
            dHeadZ = Mth.lerp(air, dHeadZ, 0.0F);

            dRArmX = Mth.lerp(air, dRArmX, aRArmX);
            dRArmY = Mth.lerp(air, dRArmY, aRArmY);
            dRArmZ = Mth.lerp(air, dRArmZ, aRArmZ);
            dRElbX = Mth.lerp(air, dRElbX, aRElbX);
            dLArmX = Mth.lerp(air, dLArmX, aLArmX);
            dLArmY = Mth.lerp(air, dLArmY, aLArmY);
            dLArmZ = Mth.lerp(air, dLArmZ, aLArmZ);
            dLElbX = Mth.lerp(air, dLElbX, aLElbX);

            dRLegX = Mth.lerp(air, dRLegX, aRLegX);
            dRLegY = Mth.lerp(air, dRLegY, aRLegY);
            dRLegZ = Mth.lerp(air, dRLegZ, aRLegZ);
            dLLegX = Mth.lerp(air, dLLegX, aLLegX);
            dLLegY = Mth.lerp(air, dLLegY, aLLegY);
            dLLegZ = Mth.lerp(air, dLLegZ, aLLegZ);

            dualRPitch = Mth.rotLerp(air, dualRPitch, aRPitch);
            dualRRoll = Mth.rotLerp(air, dualRRoll, 0.0F);
            dualRYaw = Mth.rotLerp(air, dualRYaw, aRYaw);
            dualLPitch = Mth.rotLerp(air, dualLPitch, aLPitch);
            dualLRoll = Mth.rotLerp(air, dualLRoll, 0.0F);
            dualLYaw = Mth.rotLerp(air, dualLYaw, aLYaw);
        }

        // B. CHỐT CỨNG v13 TOGETSU FUSED 2H IDLE (0% Jitter, 1-DOF Elbows!)
        float fRootYaw = -12.0F * (1.0F - moveWeight * 0.35F);
        float fRootPitch = 0.0F;
        float fRootY = -0.06F * crouchScale;
        float fBodyX = (10.0F * Mth.DEG_TO_RAD) * crouchScale;
        float fBodyY = (-16.0F * Mth.DEG_TO_RAD) * (1.0F - moveWeight * 0.40F);
        float fHeadX = (-8.0F * Mth.DEG_TO_RAD) * crouchScale;
        float fHeadY = fRootYaw * Mth.DEG_TO_RAD;

        float fRArmX = FUSED_R_ARM_X;
        float fRArmY = FUSED_R_ARM_Y;
        float fRArmZ = FUSED_R_ARM_Z;
        float fRElbX = FUSED_R_ELB_X;

        float fLArmX = FUSED_L_ARM_X;
        float fLArmY = FUSED_L_ARM_Y;
        float fLArmZ = FUSED_L_ARM_Z;
        float fLElbX = FUSED_L_ELB_X;

        if (sprint > 0.001F) {
            // Dáng chạy Song Nguyệt Hợp Nhất từ bản trước f218227: vác đại đao chéo vai, đổ thấp `rootPitch=-14°`!
            fRootYaw = Mth.lerp(sprint, fRootYaw, 0.0F);
            fRootPitch = Mth.lerp(sprint, fRootPitch, -14.0F * crouchScale);
            fRootY = Mth.lerp(sprint, fRootY, -0.10F * crouchScale);
            fBodyX = Mth.lerp(sprint, fBodyX, (0.1571F + 0.12F) * crouchScale);
            fBodyY = Mth.lerp(sprint, fBodyY, -0.056F);
            fHeadX = Mth.lerp(sprint, fHeadX, -0.1960F);
            fHeadY = Mth.lerp(sprint, fHeadY, 0.0F);
            fRArmX = Mth.lerp(sprint, fRArmX, 0.9640F + strideSin * 0.08F);
            fRArmY = Mth.lerp(sprint, fRArmY, -0.1610F);
            fRArmZ = Mth.lerp(sprint, fRArmZ, 0.3600F);
            fRElbX = Mth.lerp(sprint, fRElbX, -2.0500F);
            fLArmX = Mth.lerp(sprint, fLArmX, -0.6070F - strideSin * 0.08F);
            fLArmY = Mth.lerp(sprint, fLArmY, 1.1720F);
            fLArmZ = Mth.lerp(sprint, fLArmZ, 0.1750F);
            fLElbX = Mth.lerp(sprint, fLElbX, -0.1200F);
        }

        out.rootYawDeg = Mth.lerp(fused, dRootYaw, fRootYaw) * stance;
        out.rootPitchDeg = Mth.lerp(fused, dRootPitch, fRootPitch) * stance;
        out.rootTranslateY = Mth.lerp(fused, dRootY, fRootY) * stance;
        out.bodyX = Mth.lerp(fused, dBodyX, fBodyX) * stance;
        out.bodyY = Mth.lerp(fused, dBodyY, fBodyY) * stance;
        out.bodyZ = Mth.lerp(fused, dBodyZ, 0.0F) * stance;
        out.headAddX = Mth.lerp(fused, dHeadX, fHeadX) * stance;
        out.headAddY = Mth.lerp(fused, dHeadY, fHeadY) * stance;
        out.headAddZ = Mth.lerp(fused, dHeadZ, 0.0F) * stance;

        out.rightArmX = Mth.lerp(fused, dRArmX, fRArmX);
        out.rightArmY = Mth.lerp(fused, dRArmY, fRArmY);
        out.rightArmZ = Mth.lerp(fused, dRArmZ, fRArmZ);
        out.leftArmX = Mth.lerp(fused, dLArmX, fLArmX);
        out.leftArmY = Mth.lerp(fused, dLArmY, fLArmY);
        out.leftArmZ = Mth.lerp(fused, dLArmZ, fLArmZ);

        // Khóa khuỷu tay 1 trục tuyệt đối (`elbowY = 0, elbowZ = 0`) cho cả Song Đao &
        // Hợp Nhất 2 Tay!
        out.elbowWeight = stance;
        out.rightElbowX = Mth.lerp(fused, dRElbX, fRElbX);
        out.rightElbowY = 0.0F;
        out.rightElbowZ = 0.0F;
        out.leftElbowX = Mth.lerp(fused, dLElbX, fLElbX);
        out.leftElbowY = 0.0F;
        out.leftElbowZ = 0.0F;

        float dualShoulderW = (1.0F - fused) * contraWeight * stance;
        out.rightArmPosX = DUAL_V14_R_POS_X * dualShoulderW;
        out.rightArmPosY = DUAL_V14_R_POS_Y * dualShoulderW;
        out.rightArmPosZ = DUAL_V14_R_POS_Z * dualShoulderW;
        out.leftArmPosX = DUAL_V14_L_POS_X * dualShoulderW;
        out.leftArmPosY = DUAL_V14_L_POS_Y * dualShoulderW;
        out.leftArmPosZ = DUAL_V14_L_POS_Z * dualShoulderW;

        float fusedOffY = Mth.lerp(sprint, FUSED_BLADE_OFF_Y, 0.0F);
        out.rightBladeOffX = Mth.lerp(fused, dualROffX, 0.0F) * stance;
        out.rightBladeOffY = Mth.lerp(fused, dualROffY, fusedOffY) * stance;
        out.rightBladeOffZ = Mth.lerp(fused, dualROffZ, 0.0F) * stance;

        float dualWeight = (1.0F - fused) * stance;
        out.leftBladeOffX = dualLOffX * dualWeight;
        out.leftBladeOffY = dualLOffY * dualWeight;
        out.leftBladeOffZ = dualLOffZ * dualWeight;

        out.armWeight = stance;

        // Tấn chân bất đối xứng v14 đồng bộ hông contrapposto (-18°) & dáng chân Falcon
        // Glide khi nhảy!
        out.rightLegX = Mth.lerp(fused, dRLegX, 20.0F * Mth.DEG_TO_RAD);
        out.rightLegY = Mth.lerp(fused, dRLegY, 8.0F * Mth.DEG_TO_RAD);
        out.rightLegZ = Mth.lerp(fused, dRLegZ, 10.0F * Mth.DEG_TO_RAD);
        out.leftLegX = Mth.lerp(fused, dLLegX, -20.0F * Mth.DEG_TO_RAD);
        out.leftLegY = Mth.lerp(fused, dLLegY, -8.0F * Mth.DEG_TO_RAD);
        out.leftLegZ = Mth.lerp(fused, dLLegZ, -10.0F * Mth.DEG_TO_RAD);
        float effectiveLegW = Math.max(idleLeg, air * (1.0F - fused) * 0.90F);
        out.legWeight = effectiveLegW * stance;

        float fusedRPitch = Mth.rotLerp(sprint, FUSED_BLADE_PITCH, FUSED_RUN_BLADE_PITCH);
        float fusedRRoll = Mth.rotLerp(sprint, FUSED_BLADE_ROLL, FUSED_RUN_BLADE_ROLL);
        float fusedRYaw = Mth.rotLerp(sprint, FUSED_BLADE_YAW, FUSED_RUN_BLADE_YAW);

        out.rightBladePitchDeg = Mth.rotLerp(fused, dualRPitch, fusedRPitch);
        out.rightBladeRollDeg = Mth.rotLerp(fused, dualRRoll, fusedRRoll);
        out.rightBladeYawDeg = Mth.rotLerp(fused, dualRYaw, fusedRYaw);

        out.leftBladePitchDeg = dualLPitch;
        out.leftBladeRollDeg = dualLRoll;
        out.leftBladeYawDeg = dualLYaw;
    }

    private static void applyActionPose(FullBodyPose out, FullBodyPose idle, TogetsuMoveType move,
            float alpha, float limbSwingAmount, float sprint) {
        float env = DualBladeAnimState.poseHoldEnvelope(alpha);
        float sweep = DualBladeAnimState.poseHoldSweep(alpha);
        float moveWeight = Mth.clamp(limbSwingAmount * 1.35F, 0.0F, 1.0F);
        float runDamp = 1.0F - moveWeight * 0.45F;
        float moveFrac = Mth.clamp(limbSwingAmount * 2.0F, 0.0F, 1.0F);
        float standLegWeight = (1.0F - moveFrac * 0.88F) * (1.0F - sprint);

        out.isAttacking = true;
        out.armWeight = 1.0F;
        out.headAddZ = 0.0F;
        out.rightArmPosX = 0.0F;
        out.rightArmPosY = 0.0F;
        out.rightArmPosZ = 0.0F;
        out.leftArmPosX = 0.0F;
        out.leftArmPosY = 0.0F;
        out.leftArmPosZ = 0.0F;
        out.rightBladeOffX = out.rightBladeOffY = out.rightBladeOffZ = 0.0F;
        out.leftBladeOffX = out.leftBladeOffY = out.leftBladeOffZ = 0.0F;
        out.elbowWeight = 0.0F;
        out.rightElbowX = out.rightElbowY = out.rightElbowZ = 0.0F;
        out.leftElbowX = out.leftElbowY = out.leftElbowZ = 0.0F;

        switch (move) {
            case DUAL_1 -> {
                // Hit 1 v14 (0.28s — Crescent Fang Right): Vặn hông Phải -> Trái (+16° ->
                // -26°),
                // tay phải chém chéo ngực bùng nổ (`easeOutExpo`), tay trái mở sườn giữ thăng
                // bằng, 1-DOF elbows, 0% roll!
                float s = easeOutExpo(Mth.clamp((alpha - 0.14F) / 0.42F, 0.0F, 1.0F));
                float rootYaw = Mth.lerp(s, -12.0F, 14.0F) * (0.76F + 0.24F * runDamp);
                out.rootYawDeg = rootYaw;
                out.rootPitchDeg = 0.0F;
                out.rootRollDeg = 0.0F;
                out.rootTranslateY = Mth.lerp(s, -0.095F, -0.130F) * runDamp;

                out.bodyX = Mth.lerp(s, 10.0F, 18.0F) * Mth.DEG_TO_RAD;
                out.bodyY = Mth.lerp(s, 16.0F, -26.0F) * Mth.DEG_TO_RAD;
                out.bodyZ = Mth.lerp(s, -3.5F, 5.0F) * Mth.DEG_TO_RAD;
                out.headAddX = Mth.lerp(s, -7.0F, -14.0F) * Mth.DEG_TO_RAD;
                out.headAddY = Mth.clamp(rootYaw * Mth.DEG_TO_RAD, -0.85F, 0.85F);
                out.headAddZ = -out.bodyZ * 0.55F;

                out.elbowWeight = 1.0F;
                out.rightArmX = Mth.lerp(s, -78.0F, -26.0F) * Mth.DEG_TO_RAD;
                out.rightArmY = Mth.lerp(s, 30.0F, -38.0F) * Mth.DEG_TO_RAD;
                out.rightArmZ = Mth.lerp(s, 34.0F, -10.0F) * Mth.DEG_TO_RAD;
                out.rightElbowX = Mth.lerp(s, -58.0F, -22.0F) * Mth.DEG_TO_RAD;

                out.leftArmX = Mth.lerp(s, 16.0F, 28.0F) * Mth.DEG_TO_RAD;
                out.leftArmY = Mth.lerp(s, -54.0F, -42.0F) * Mth.DEG_TO_RAD;
                out.leftArmZ = Mth.lerp(s, -30.0F, -34.0F) * Mth.DEG_TO_RAD;
                out.leftElbowX = Mth.lerp(s, -38.0F, -28.0F) * Mth.DEG_TO_RAD;

                out.rightBladePitchDeg = Mth.rotLerp(s, SUNRAKU_RIGHT_PITCH, -100.40F);
                out.rightBladeRollDeg = Mth.rotLerp(s, SUNRAKU_RIGHT_ROLL, -2.34F);
                out.rightBladeYawDeg = Mth.rotLerp(s, SUNRAKU_RIGHT_YAW, 62.52F);
                out.rightBladeOffX = Mth.lerp(s, SUNRAKU_RIGHT_OFF_X, 0.125F);
                out.rightBladeOffY = Mth.lerp(s, SUNRAKU_RIGHT_OFF_Y, -0.107F);
                out.rightBladeOffZ = Mth.lerp(s, SUNRAKU_RIGHT_OFF_Z, -0.062F);

                out.leftBladePitchDeg = SUNRAKU_LEFT_PITCH;
                out.leftBladeRollDeg = SUNRAKU_LEFT_ROLL;
                out.leftBladeYawDeg = SUNRAKU_LEFT_YAW;
                out.leftBladeOffX = SUNRAKU_LEFT_OFF_X;
                out.leftBladeOffY = SUNRAKU_LEFT_OFF_Y;
                out.leftBladeOffZ = SUNRAKU_LEFT_OFF_Z;
                out.firstPersonCameraRollDeg = 0.0F;

                out.legWeight = Mth.clamp(1.0F - moveWeight * 1.15F, 0.0F, 1.0F) * (1.0F - sprint);
                out.rightLegX = Mth.lerp(s, -16.0F, -26.0F) * Mth.DEG_TO_RAD;
                out.rightLegY = -6.0F * Mth.DEG_TO_RAD;
                out.rightLegZ = 8.0F * Mth.DEG_TO_RAD;
                out.leftLegX = Mth.lerp(s, 18.0F, 24.0F) * Mth.DEG_TO_RAD;
                out.leftLegY = -12.0F * Mth.DEG_TO_RAD;
                out.leftLegZ = -8.0F * Mth.DEG_TO_RAD;
            }
            case DUAL_2 -> {
                // Hit 2 v14 (0.28s — Rising Waxing Hook): Bật vai Trái -> Phải (-24° -> +26°),
                // tay trái hất vòng cung Dưới-Trái -> Trên-Phải (`easeOutExpo`), 1-DOF elbows,
                // 0% roll!
                float s = easeOutExpo(Mth.clamp((alpha - 0.14F) / 0.42F, 0.0F, 1.0F));
                float rootYaw = Mth.lerp(s, 14.0F, -14.0F) * (0.76F + 0.24F * runDamp);
                out.rootYawDeg = rootYaw;
                out.rootPitchDeg = 0.0F;
                out.rootRollDeg = 0.0F;
                out.rootTranslateY = Mth.lerp(s, -0.115F, -0.095F) * runDamp;

                out.bodyX = Mth.lerp(s, 16.0F, 10.0F) * Mth.DEG_TO_RAD;
                out.bodyY = Mth.lerp(s, -24.0F, 26.0F) * Mth.DEG_TO_RAD;
                out.bodyZ = Mth.lerp(s, 4.5F, -5.0F) * Mth.DEG_TO_RAD;
                out.headAddX = Mth.lerp(s, -12.0F, -8.0F) * Mth.DEG_TO_RAD;
                out.headAddY = Mth.clamp(rootYaw * Mth.DEG_TO_RAD, -0.85F, 0.85F);
                out.headAddZ = -out.bodyZ * 0.55F;

                out.elbowWeight = 1.0F;
                out.leftArmX = Mth.lerp(s, 18.0F, -78.0F) * Mth.DEG_TO_RAD;
                out.leftArmY = Mth.lerp(s, -34.0F, 34.0F) * Mth.DEG_TO_RAD;
                out.leftArmZ = Mth.lerp(s, -36.0F, 10.0F) * Mth.DEG_TO_RAD;
                out.leftElbowX = Mth.lerp(s, -34.0F, -28.0F) * Mth.DEG_TO_RAD;

                out.rightArmX = Mth.lerp(s, 12.0F, 22.0F) * Mth.DEG_TO_RAD;
                out.rightArmY = Mth.lerp(s, 22.0F, 26.0F) * Mth.DEG_TO_RAD;
                out.rightArmZ = Mth.lerp(s, 28.0F, 32.0F) * Mth.DEG_TO_RAD;
                out.rightElbowX = Mth.lerp(s, -36.0F, -28.0F) * Mth.DEG_TO_RAD;

                out.leftBladePitchDeg = Mth.rotLerp(s, SUNRAKU_LEFT_PITCH, -92.27F);
                out.leftBladeRollDeg = Mth.rotLerp(s, SUNRAKU_LEFT_ROLL, -6.02F);
                out.leftBladeYawDeg = Mth.rotLerp(s, SUNRAKU_LEFT_YAW, -0.95F);
                out.leftBladeOffX = Mth.lerp(s, SUNRAKU_LEFT_OFF_X, 0.007F);
                out.leftBladeOffY = Mth.lerp(s, SUNRAKU_LEFT_OFF_Y, -0.125F);
                out.leftBladeOffZ = Mth.lerp(s, SUNRAKU_LEFT_OFF_Z, -0.129F);

                out.rightBladePitchDeg = -17.41F;
                out.rightBladeRollDeg = -27.15F;
                out.rightBladeYawDeg = 6.71F;
                out.rightBladeOffX = 0.061F;
                out.rightBladeOffY = -0.168F;
                out.rightBladeOffZ = 0.060F;
                out.firstPersonCameraRollDeg = 0.0F;

                out.legWeight = Mth.clamp(1.0F - moveWeight * 1.15F, 0.0F, 1.0F) * (1.0F - sprint);
                out.rightLegX = Mth.lerp(s, -18.0F, 20.0F) * Mth.DEG_TO_RAD;
                out.rightLegY = 8.0F * Mth.DEG_TO_RAD;
                out.rightLegZ = 8.0F * Mth.DEG_TO_RAD;
                out.leftLegX = Mth.lerp(s, 18.0F, -24.0F) * Mth.DEG_TO_RAD;
                out.leftLegY = 6.0F * Mth.DEG_TO_RAD;
                out.leftLegZ = -8.0F * Mth.DEG_TO_RAD;
            }
            case DUAL_3 -> {
                // Hit 3 v14 (0.32s — Twin Scissor Whirl): Bung rộng 2 tay rồi vặn hông cắt kéo
                // kép chữ X
                // trước ngực (cổ tay tách an toàn >= 3.2px, 1-DOF elbows, 0% roll)!
                float s = easeOutExpo(Mth.clamp((alpha - 0.14F) / 0.44F, 0.0F, 1.0F));
                float rootYaw = Mth.lerp(s, -16.0F, 16.0F) * (0.76F + 0.24F * runDamp);
                out.rootYawDeg = rootYaw;
                out.rootPitchDeg = 0.0F;
                out.rootRollDeg = 0.0F;
                out.rootTranslateY = Mth.lerp(s, -0.115F, -0.130F) * runDamp;

                out.bodyX = Mth.lerp(s, 12.0F, 18.0F) * Mth.DEG_TO_RAD;
                out.bodyY = Mth.lerp(s, 24.0F, -28.0F) * Mth.DEG_TO_RAD;
                out.bodyZ = Mth.lerp(s, -4.5F, 5.5F) * Mth.DEG_TO_RAD;
                out.headAddX = Mth.lerp(s, -9.0F, -14.0F) * Mth.DEG_TO_RAD;
                out.headAddY = Mth.clamp(rootYaw * Mth.DEG_TO_RAD, -0.85F, 0.85F);
                out.headAddZ = -out.bodyZ * 0.55F;

                out.elbowWeight = 1.0F;
                out.rightArmX = Mth.lerp(s, -42.0F, -52.0F) * Mth.DEG_TO_RAD;
                out.rightArmY = Mth.lerp(s, 38.0F, -22.0F) * Mth.DEG_TO_RAD;
                out.rightArmZ = Mth.lerp(s, 42.0F, 6.0F) * Mth.DEG_TO_RAD;
                out.rightElbowX = Mth.lerp(s, -44.0F, -28.0F) * Mth.DEG_TO_RAD;

                out.leftArmX = Mth.lerp(s, -34.0F, -48.0F) * Mth.DEG_TO_RAD;
                out.leftArmY = Mth.lerp(s, -38.0F, 22.0F) * Mth.DEG_TO_RAD;
                out.leftArmZ = Mth.lerp(s, -42.0F, -6.0F) * Mth.DEG_TO_RAD;
                out.leftElbowX = Mth.lerp(s, -46.0F, -28.0F) * Mth.DEG_TO_RAD;

                out.rightBladePitchDeg = Mth.rotLerp(s, SUNRAKU_RIGHT_PITCH, -120.47F);
                out.rightBladeRollDeg = Mth.rotLerp(s, SUNRAKU_RIGHT_ROLL, 28.08F);
                out.rightBladeYawDeg = Mth.rotLerp(s, SUNRAKU_RIGHT_YAW, 137.68F);
                out.rightBladeOffX = Mth.lerp(s, SUNRAKU_RIGHT_OFF_X, 0.111F);
                out.rightBladeOffY = Mth.lerp(s, SUNRAKU_RIGHT_OFF_Y, -0.052F);
                out.rightBladeOffZ = Mth.lerp(s, SUNRAKU_RIGHT_OFF_Z, 0.109F);

                out.leftBladePitchDeg = Mth.rotLerp(s, SUNRAKU_LEFT_PITCH, -120.47F);
                out.leftBladeRollDeg = Mth.rotLerp(s, SUNRAKU_LEFT_ROLL, -28.08F);
                out.leftBladeYawDeg = Mth.rotLerp(s, SUNRAKU_LEFT_YAW, -137.68F);
                out.leftBladeOffX = Mth.lerp(s, SUNRAKU_LEFT_OFF_X, -0.111F);
                out.leftBladeOffY = Mth.lerp(s, SUNRAKU_LEFT_OFF_Y, -0.052F);
                out.leftBladeOffZ = Mth.lerp(s, SUNRAKU_LEFT_OFF_Z, 0.109F);
                out.firstPersonCameraRollDeg = 0.0F;

                out.legWeight = Mth.clamp(1.0F - moveWeight * 1.15F, 0.0F, 1.0F) * (1.0F - sprint);
                out.rightLegX = Mth.lerp(s, -18.0F, -26.0F) * Mth.DEG_TO_RAD;
                out.rightLegY = -8.0F * Mth.DEG_TO_RAD;
                out.rightLegZ = 8.0F * Mth.DEG_TO_RAD;
                out.leftLegX = Mth.lerp(s, 18.0F, 24.0F) * Mth.DEG_TO_RAD;
                out.leftLegY = -10.0F * Mth.DEG_TO_RAD;
                out.leftLegZ = -8.0F * Mth.DEG_TO_RAD;
            }
            case DUAL_4 -> {
                // Hit 4 v14 (0.34s — Inverse Reverse-Grip Flurry + Moon Mark):
                // Cả 2 cổ tay xoay ngược cán (Reverse Grip) chém quét song sát tầm thấp -> cao
                // (`easeOutExpo`), 1-DOF elbows, 0% roll!
                float s = easeOutExpo(Mth.clamp((alpha - 0.14F) / 0.44F, 0.0F, 1.0F));
                float rootYaw = Mth.lerp(s, 12.0F, -12.0F) * (0.76F + 0.24F * runDamp);
                out.rootYawDeg = rootYaw;
                out.rootPitchDeg = 0.0F;
                out.rootRollDeg = 0.0F;
                out.rootTranslateY = Mth.lerp(s, -0.125F, -0.140F) * runDamp;

                out.bodyX = Mth.lerp(s, 14.0F, 22.0F) * Mth.DEG_TO_RAD;
                out.bodyY = Mth.lerp(s, -18.0F, 16.0F) * Mth.DEG_TO_RAD;
                out.bodyZ = Mth.lerp(s, 3.5F, -3.5F) * Mth.DEG_TO_RAD;
                out.headAddX = Mth.lerp(s, -10.0F, -17.0F) * Mth.DEG_TO_RAD;
                out.headAddY = Mth.clamp(rootYaw * Mth.DEG_TO_RAD, -0.85F, 0.85F);
                out.headAddZ = -out.bodyZ * 0.55F;

                out.elbowWeight = 1.0F;
                out.rightArmX = Mth.lerp(s, -24.0F, -62.0F) * Mth.DEG_TO_RAD;
                out.rightArmY = Mth.lerp(s, 26.0F, -18.0F) * Mth.DEG_TO_RAD;
                out.rightArmZ = Mth.lerp(s, 30.0F, 8.0F) * Mth.DEG_TO_RAD;
                out.rightElbowX = Mth.lerp(s, -66.0F, -24.0F) * Mth.DEG_TO_RAD;

                out.leftArmX = Mth.lerp(s, -28.0F, -54.0F) * Mth.DEG_TO_RAD;
                out.leftArmY = Mth.lerp(s, -26.0F, 18.0F) * Mth.DEG_TO_RAD;
                out.leftArmZ = Mth.lerp(s, -32.0F, -8.0F) * Mth.DEG_TO_RAD;
                out.leftElbowX = Mth.lerp(s, -64.0F, -26.0F) * Mth.DEG_TO_RAD;

                // Reverse-Grip (lật ngược mũi đao dọc theo cẳng tay vung quét ngược + gắn Moon
                // Mark!)
                out.rightBladePitchDeg = Mth.rotLerp(s, 72.0F, 106.0F);
                out.rightBladeRollDeg = Mth.rotLerp(s, -14.0F, 16.0F);
                out.rightBladeYawDeg = Mth.rotLerp(s, -162.0F, -148.0F);
                out.rightBladeOffX = 0.045F;
                out.rightBladeOffY = 0.035F;
                out.rightBladeOffZ = 0.095F;

                out.leftBladePitchDeg = Mth.rotLerp(s, 76.0F, 110.0F);
                out.leftBladeRollDeg = Mth.rotLerp(s, 14.0F, -16.0F);
                out.leftBladeYawDeg = Mth.rotLerp(s, 162.0F, 148.0F);
                out.leftBladeOffX = -0.045F;
                out.leftBladeOffY = 0.035F;
                out.leftBladeOffZ = 0.095F;
                out.firstPersonCameraRollDeg = 0.0F;

                out.legWeight = Mth.clamp(1.0F - moveWeight * 1.15F, 0.0F, 1.0F) * (1.0F - sprint);
                out.rightLegX = Mth.lerp(s, -22.0F, -28.0F) * Mth.DEG_TO_RAD;
                out.rightLegY = 4.0F * Mth.DEG_TO_RAD;
                out.rightLegZ = 8.0F * Mth.DEG_TO_RAD;
                out.leftLegX = Mth.lerp(s, 20.0F, 26.0F) * Mth.DEG_TO_RAD;
                out.leftLegY = 4.0F * Mth.DEG_TO_RAD;
                out.leftLegZ = -8.0F * Mth.DEG_TO_RAD;
            }
            case DUAL_5 -> {
                // Hit 5 v14 (0.46s — Vorpal Twin-Moon X-Cross Finisher + Hit-Stop + Asymmetric
                // Wide Recoil):
                // - 0..22%: Nén trọng tâm -2.4px bung rộng cả 2 thanh Trắng–Đen ra 2 bên sườn.
                // - 22..46%: Lao chém chữ X cực gắt (`easeOutExpo`) hội tụ trước ngực (×1.60
                // dame + AoE 3.5 block + hit-stop!).
                // - 46..58%: Giữ sắc nét khung va chạm X-Cross.
                // - 58..78%: Bật phản lực bung rộng bất đối xứng (Asymmetric Wide Recoil) ->
                // 78..100% thu mượt về v14 Guard!
                float windT = smootherstep(Mth.clamp(alpha / 0.22F, 0.0F, 1.0F));
                float strikeT = easeOutExpo(Mth.clamp((alpha - 0.22F) / 0.24F, 0.0F, 1.0F));
                float recoilT = smootherstep(Mth.clamp((alpha - 0.58F) / 0.20F, 0.0F, 1.0F));

                out.rootYawDeg = 0.0F;
                out.rootPitchDeg = 0.0F;
                out.rootRollDeg = 0.0F;

                float rY = Mth.lerp(strikeT, -0.145F * windT - 0.1125F * (1.0F - windT), -0.140F);
                out.rootTranslateY = Mth.lerp(recoilT, rY, -0.120F) * runDamp;

                float bX = Mth.lerp(strikeT, 8.0F, 22.0F);
                float bY = Mth.lerp(strikeT, -8.0F, -4.0F);
                float bZ = Mth.lerp(strikeT, 0.0F, 0.0F);
                out.bodyX = Mth.lerp(recoilT, bX, 16.0F) * Mth.DEG_TO_RAD;
                out.bodyY = Mth.lerp(recoilT, bY, -14.0F) * Mth.DEG_TO_RAD;
                out.bodyZ = Mth.lerp(recoilT, bZ, 2.5F) * Mth.DEG_TO_RAD;
                out.headAddX = Mth.lerp(recoilT, Mth.lerp(strikeT, -6.0F, -18.0F), -12.0F) * Mth.DEG_TO_RAD;
                out.headAddY = 0.0F;
                out.headAddZ = -out.bodyZ * 0.55F;

                out.elbowWeight = 1.0F;
                float rAX = Mth.lerp(recoilT, Mth.lerp(strikeT, -54.0F, -48.0F), -24.0F);
                float rAY = Mth.lerp(recoilT, Mth.lerp(strikeT, 34.0F, -24.0F), 28.0F);
                float rAZ = Mth.lerp(recoilT, Mth.lerp(strikeT, 46.0F, 4.0F), 32.0F);
                float rEX = Mth.lerp(recoilT, Mth.lerp(strikeT, -50.0F, -32.0F), -30.0F);

                float lAX = Mth.lerp(recoilT, Mth.lerp(strikeT, -50.0F, -44.0F), 8.0F);
                float lAY = Mth.lerp(recoilT, Mth.lerp(strikeT, -34.0F, 24.0F), -52.0F);
                float lAZ = Mth.lerp(recoilT, Mth.lerp(strikeT, -46.0F, -4.0F), -36.0F);
                float lEX = Mth.lerp(recoilT, Mth.lerp(strikeT, -50.0F, -36.0F), -34.0F);

                out.rightArmX = rAX * Mth.DEG_TO_RAD;
                out.rightArmY = rAY * Mth.DEG_TO_RAD;
                out.rightArmZ = rAZ * Mth.DEG_TO_RAD;
                out.rightElbowX = rEX * Mth.DEG_TO_RAD;

                out.leftArmX = lAX * Mth.DEG_TO_RAD;
                out.leftArmY = lAY * Mth.DEG_TO_RAD;
                out.leftArmZ = lAZ * Mth.DEG_TO_RAD;
                out.leftElbowX = lEX * Mth.DEG_TO_RAD;

                out.rightBladePitchDeg = Mth.rotLerp(recoilT, Mth.rotLerp(strikeT, SUNRAKU_RIGHT_PITCH, -120.47F),
                        -56.0F);
                out.rightBladeRollDeg = Mth.rotLerp(recoilT, Mth.rotLerp(strikeT, 0.0F, 28.08F), 0.0F);
                out.rightBladeYawDeg = Mth.rotLerp(recoilT, Mth.rotLerp(strikeT, SUNRAKU_RIGHT_YAW, 137.68F), -14.0F);
                out.rightBladeOffX = Mth.lerp(recoilT, Mth.lerp(strikeT, SUNRAKU_RIGHT_OFF_X, 0.111F),
                        SUNRAKU_RIGHT_OFF_X);
                out.rightBladeOffY = Mth.lerp(recoilT, Mth.lerp(strikeT, SUNRAKU_RIGHT_OFF_Y, -0.052F),
                        SUNRAKU_RIGHT_OFF_Y);
                out.rightBladeOffZ = Mth.lerp(recoilT, Mth.lerp(strikeT, SUNRAKU_RIGHT_OFF_Z, 0.109F),
                        SUNRAKU_RIGHT_OFF_Z);

                out.leftBladePitchDeg = Mth.rotLerp(recoilT, Mth.rotLerp(strikeT, SUNRAKU_LEFT_PITCH, -120.47F),
                        -12.0F);
                out.leftBladeRollDeg = Mth.rotLerp(recoilT, Mth.rotLerp(strikeT, 0.0F, -28.08F), 0.0F);
                out.leftBladeYawDeg = Mth.rotLerp(recoilT, Mth.rotLerp(strikeT, SUNRAKU_LEFT_YAW, -137.68F), 20.0F);
                out.leftBladeOffX = Mth.lerp(recoilT, Mth.lerp(strikeT, SUNRAKU_LEFT_OFF_X, -0.111F),
                        SUNRAKU_LEFT_OFF_X);
                out.leftBladeOffY = Mth.lerp(recoilT, Mth.lerp(strikeT, SUNRAKU_LEFT_OFF_Y, -0.052F),
                        SUNRAKU_LEFT_OFF_Y);
                out.leftBladeOffZ = Mth.lerp(recoilT, Mth.lerp(strikeT, SUNRAKU_LEFT_OFF_Z, 0.109F),
                        SUNRAKU_LEFT_OFF_Z);

                out.firstPersonCameraRollDeg = 0.0F;
                out.fovOffsetDeg = Mth.lerp(recoilT, Mth.lerp(strikeT, -2.5F * windT, 4.5F), 0.0F) * env;

                out.legWeight = Mth.clamp(1.0F - moveWeight * 1.15F, 0.0F, 1.0F) * (1.0F - sprint);
                out.rightLegX = Mth.lerp(recoilT, -28.0F, -24.0F) * Mth.DEG_TO_RAD;
                out.rightLegY = -6.0F * Mth.DEG_TO_RAD;
                out.rightLegZ = 8.0F * Mth.DEG_TO_RAD;
                out.leftLegX = Mth.lerp(recoilT, 26.0F, 20.0F) * Mth.DEG_TO_RAD;
                out.leftLegY = -12.0F * Mth.DEG_TO_RAD;
                out.leftLegZ = -8.0F * Mth.DEG_TO_RAD;
            }
            case DUAL_SPRINT_THRUST -> {
                // Contextual Sprint v14 (0.35s — Eclipse Piercing Lunge):
                // Rút bật trực tiếp từ Predatory Dash Sprint -> đâm xé gió tay phải cực mạnh
                // (`rElb -12°`),
                // tay trái mở dài ra sau giữ thăng bằng, 1-DOF elbows, 0% roll!
                float s = easeOutExpo(Mth.clamp((alpha - 0.14F) / 0.38F, 0.0F, 1.0F));
                float rootYaw = Mth.lerp(s, -16.0F, 16.0F) * (0.76F + 0.24F * runDamp);
                out.rootPitchDeg = 0.0F;
                out.rootYawDeg = rootYaw;
                out.rootRollDeg = 0.0F;
                out.rootTranslateY = Mth.lerp(s, -0.115F, -0.145F);

                out.bodyX = Mth.lerp(s, 22.0F, 28.0F) * Mth.DEG_TO_RAD;
                out.bodyY = Mth.lerp(s, 22.0F, -24.0F) * Mth.DEG_TO_RAD;
                out.bodyZ = Mth.lerp(s, -3.5F, 3.5F) * Mth.DEG_TO_RAD;
                out.headAddX = Mth.lerp(s, -16.0F, -22.0F) * Mth.DEG_TO_RAD;
                out.headAddY = Mth.clamp(rootYaw * Mth.DEG_TO_RAD, -0.85F, 0.85F);
                out.headAddZ = -out.bodyZ * 0.55F;

                out.elbowWeight = 1.0F;
                out.rightArmX = Mth.lerp(s, 18.0F, -82.0F) * Mth.DEG_TO_RAD;
                out.rightArmY = Mth.lerp(s, 20.0F, -12.0F) * Mth.DEG_TO_RAD;
                out.rightArmZ = Mth.lerp(s, 24.0F, 8.0F) * Mth.DEG_TO_RAD;
                out.rightElbowX = Mth.lerp(s, -60.0F, -12.0F) * Mth.DEG_TO_RAD;

                out.leftArmX = Mth.lerp(s, 24.0F, 36.0F) * Mth.DEG_TO_RAD;
                out.leftArmY = Mth.lerp(s, -22.0F, -26.0F) * Mth.DEG_TO_RAD;
                out.leftArmZ = Mth.lerp(s, -30.0F, -38.0F) * Mth.DEG_TO_RAD;
                out.leftElbowX = Mth.lerp(s, -30.0F, -22.0F) * Mth.DEG_TO_RAD;

                out.legWeight = Mth.clamp(1.0F - moveWeight * 1.15F, 0.0F, 1.0F) * (1.0F - sprint);
                out.rightLegX = -28.0F * Mth.DEG_TO_RAD;
                out.rightLegY = -6.0F * Mth.DEG_TO_RAD;
                out.rightLegZ = 8.0F * Mth.DEG_TO_RAD;
                out.leftLegX = 30.0F * Mth.DEG_TO_RAD;
                out.leftLegY = -10.0F * Mth.DEG_TO_RAD;
                out.leftLegZ = -8.0F * Mth.DEG_TO_RAD;

                out.rightBladePitchDeg = Mth.rotLerp(s, DUAL_RUN_RIGHT_PITCH, -100.40F);
                out.rightBladeRollDeg = Mth.rotLerp(s, DUAL_RUN_RIGHT_ROLL, -2.34F);
                out.rightBladeYawDeg = Mth.rotLerp(s, DUAL_RUN_RIGHT_YAW, 62.52F);
                out.rightBladeOffX = Mth.lerp(s, DUAL_RUN_RIGHT_OFF_X, 0.065F);
                out.rightBladeOffY = Mth.lerp(s, DUAL_RUN_RIGHT_OFF_Y, -0.095F);
                out.rightBladeOffZ = Mth.lerp(s, DUAL_RUN_RIGHT_OFF_Z, -0.065F);

                out.leftBladePitchDeg = DUAL_RUN_LEFT_PITCH;
                out.leftBladeRollDeg = DUAL_RUN_LEFT_ROLL;
                out.leftBladeYawDeg = DUAL_RUN_LEFT_YAW;
                out.leftBladeOffX = DUAL_RUN_LEFT_OFF_X;
                out.leftBladeOffY = DUAL_RUN_LEFT_OFF_Y;
                out.leftBladeOffZ = DUAL_RUN_LEFT_OFF_Z;
                out.firstPersonCameraRollDeg = 0.0F;
            }
            case DUAL_AIR_SLASH -> {
                // Contextual Air v14 (0.38s — Lunar Somersault Cleave):
                // Giơ cao 2 thanh song nguyệt qua đỉnh đầu (-128°, thân ngả -14°) -> bổ dọc
                // chém đôi cực nặng (+28°), 1-DOF elbows!
                float s = easeOutExpo(Mth.clamp((alpha - 0.18F) / 0.36F, 0.0F, 1.0F));
                out.rootYawDeg = 0.0F;
                out.rootPitchDeg = 0.0F;
                out.rootRollDeg = 0.0F;
                out.rootTranslateY = Mth.lerp(s, 0.035F, -0.095F);

                out.bodyX = Mth.lerp(s, -14.0F, 28.0F) * Mth.DEG_TO_RAD;
                out.bodyY = Mth.lerp(s, 0.0F, -8.0F) * Mth.DEG_TO_RAD;
                out.bodyZ = 0.0F;
                out.headAddX = Mth.lerp(s, 10.0F, -22.0F) * Mth.DEG_TO_RAD;
                out.headAddY = 0.0F;

                out.elbowWeight = 1.0F;
                out.rightArmX = Mth.lerp(s, -128.0F, -22.0F) * Mth.DEG_TO_RAD;
                out.rightArmY = Mth.lerp(s, 16.0F, -12.0F) * Mth.DEG_TO_RAD;
                out.rightArmZ = Mth.lerp(s, 24.0F, 14.0F) * Mth.DEG_TO_RAD;
                out.rightElbowX = Mth.lerp(s, -44.0F, -20.0F) * Mth.DEG_TO_RAD;

                out.leftArmX = Mth.lerp(s, -128.0F, -18.0F) * Mth.DEG_TO_RAD;
                out.leftArmY = Mth.lerp(s, -16.0F, 12.0F) * Mth.DEG_TO_RAD;
                out.leftArmZ = Mth.lerp(s, -24.0F, -14.0F) * Mth.DEG_TO_RAD;
                out.leftElbowX = Mth.lerp(s, -44.0F, -20.0F) * Mth.DEG_TO_RAD;

                out.legWeight = 0.92F;
                out.rightLegX = Mth.lerp(s, -34.0F, -22.0F) * Mth.DEG_TO_RAD;
                out.rightLegY = -4.0F * Mth.DEG_TO_RAD;
                out.rightLegZ = 8.0F * Mth.DEG_TO_RAD;
                out.leftLegX = Mth.lerp(s, -24.0F, 26.0F) * Mth.DEG_TO_RAD;
                out.leftLegY = -4.0F * Mth.DEG_TO_RAD;
                out.leftLegZ = -8.0F * Mth.DEG_TO_RAD;

                out.rightBladePitchDeg = Mth.rotLerp(s, -62.0F, -108.0F);
                out.rightBladeRollDeg = Mth.rotLerp(s, 10.0F, -14.0F);
                out.rightBladeYawDeg = Mth.rotLerp(s, 14.0F, 48.0F);
                out.rightBladeOffX = 0.04F;
                out.rightBladeOffY = -0.10F;
                out.rightBladeOffZ = -0.04F;

                out.leftBladePitchDeg = Mth.rotLerp(s, -62.0F, -108.0F);
                out.leftBladeRollDeg = Mth.rotLerp(s, -10.0F, 14.0F);
                out.leftBladeYawDeg = Mth.rotLerp(s, -14.0F, -48.0F);
                out.leftBladeOffX = -0.04F;
                out.leftBladeOffY = -0.10F;
                out.leftBladeOffZ = -0.04F;
                out.firstPersonCameraRollDeg = 0.0F;
            }
            case DUAL_CROUCH_UPPERCUT -> {
                // Contextual Crouch v14 (0.36s — New Moon Rising Fang):
                // Nén cực thấp từ thế ngồi -> bật vươn hất móc cả 2 lưỡi song nguyệt từ dưới
                // lên đỉnh đầu (`-112°`), 1-DOF elbows, 0% roll!
                float s = easeOutExpo(Mth.clamp((alpha - 0.16F) / 0.38F, 0.0F, 1.0F));
                out.rootYawDeg = 0.0F;
                out.rootPitchDeg = 0.0F;
                out.rootRollDeg = 0.0F;
                out.rootTranslateY = Mth.lerp(s, -0.090F, 0.030F);

                out.bodyX = Mth.lerp(s, 22.0F, -8.0F) * Mth.DEG_TO_RAD;
                out.bodyY = -12.0F * Mth.DEG_TO_RAD;
                out.bodyZ = 2.0F * Mth.DEG_TO_RAD;
                out.headAddX = Mth.lerp(s, -18.0F, 6.0F) * Mth.DEG_TO_RAD;
                out.headAddY = 0.0F;
                out.headAddZ = -1.1F * Mth.DEG_TO_RAD;

                out.elbowWeight = 1.0F;
                out.rightArmX = Mth.lerp(s, 14.0F, -112.0F) * Mth.DEG_TO_RAD;
                out.rightArmY = Mth.lerp(s, 20.0F, -14.0F) * Mth.DEG_TO_RAD;
                out.rightArmZ = Mth.lerp(s, 26.0F, 14.0F) * Mth.DEG_TO_RAD;
                out.rightElbowX = Mth.lerp(s, -54.0F, -26.0F) * Mth.DEG_TO_RAD;

                out.leftArmX = Mth.lerp(s, 16.0F, -104.0F) * Mth.DEG_TO_RAD;
                out.leftArmY = Mth.lerp(s, -20.0F, 14.0F) * Mth.DEG_TO_RAD;
                out.leftArmZ = Mth.lerp(s, -26.0F, -14.0F) * Mth.DEG_TO_RAD;
                out.leftElbowX = Mth.lerp(s, -54.0F, -28.0F) * Mth.DEG_TO_RAD;

                out.legWeight = Mth.clamp(1.0F - moveWeight * 1.15F, 0.0F, 1.0F) * (1.0F - sprint);
                out.rightLegX = Mth.lerp(s, -34.0F, -16.0F) * Mth.DEG_TO_RAD;
                out.rightLegY = -6.0F * Mth.DEG_TO_RAD;
                out.rightLegZ = 8.0F * Mth.DEG_TO_RAD;
                out.leftLegX = Mth.lerp(s, 28.0F, 14.0F) * Mth.DEG_TO_RAD;
                out.leftLegY = -10.0F * Mth.DEG_TO_RAD;
                out.leftLegZ = -8.0F * Mth.DEG_TO_RAD;

                out.rightBladePitchDeg = Mth.rotLerp(s, -16.0F, -78.0F);
                out.rightBladeRollDeg = Mth.rotLerp(s, -12.0F, 12.0F);
                out.rightBladeYawDeg = Mth.rotLerp(s, -24.0F, 18.0F);
                out.rightBladeOffX = 0.03F;
                out.rightBladeOffY = -0.14F;
                out.rightBladeOffZ = -0.02F;

                out.leftBladePitchDeg = Mth.rotLerp(s, -16.0F, -78.0F);
                out.leftBladeRollDeg = Mth.rotLerp(s, 12.0F, -12.0F);
                out.leftBladeYawDeg = Mth.rotLerp(s, 24.0F, -18.0F);
                out.leftBladeOffX = -0.03F;
                out.leftBladeOffY = -0.14F;
                out.leftBladeOffZ = -0.02F;
                out.firstPersonCameraRollDeg = 0.0F;
            }
            case DUAL_LANDING_DASH -> {
                // Nhịp cắt ngang tự động khi tiếp đất ngay sau DUAL_AIR_SLASH (1-DOF elbows, 0%
                // roll!)
                float rootYaw = Mth.lerp(sweep, -30.0F, 30.0F) * (0.72F + 0.28F * runDamp);
                out.rootYawDeg = rootYaw;
                out.rootPitchDeg = 0.0F;
                out.rootTranslateY = -0.085F * runDamp;

                out.bodyX = 16.0F * Mth.DEG_TO_RAD;
                out.bodyY = Mth.lerp(sweep, 20.0F, -22.0F) * Mth.DEG_TO_RAD;
                out.headAddX = -12.0F * Mth.DEG_TO_RAD;
                out.headAddY = Mth.clamp(rootYaw * Mth.DEG_TO_RAD, -0.85F, 0.85F);

                out.elbowWeight = 1.0F;
                out.rightArmX = -68.0F * Mth.DEG_TO_RAD;
                out.leftArmX = -64.0F * Mth.DEG_TO_RAD;
                out.rightArmZ = 42.0F * Mth.DEG_TO_RAD;
                out.leftArmZ = -42.0F * Mth.DEG_TO_RAD;
                out.rightArmY = Mth.lerp(sweep, 32.0F, -24.0F) * Mth.DEG_TO_RAD;
                out.leftArmY = Mth.lerp(sweep, -32.0F, 24.0F) * Mth.DEG_TO_RAD;
                out.rightElbowX = -26.0F * Mth.DEG_TO_RAD;
                out.leftElbowX = -26.0F * Mth.DEG_TO_RAD;

                out.legWeight = Mth.clamp(1.0F - moveWeight * 1.15F, 0.0F, 1.0F) * (1.0F - sprint);
                out.rightLegX = -24.0F * Mth.DEG_TO_RAD;
                out.leftLegX = 26.0F * Mth.DEG_TO_RAD;
                out.rightLegZ = 8.0F * Mth.DEG_TO_RAD;
                out.leftLegZ = -8.0F * Mth.DEG_TO_RAD;

                out.rightBladePitchDeg = -120.47F;
                out.rightBladeRollDeg = 28.08F;
                out.rightBladeYawDeg = 137.68F;
                out.leftBladePitchDeg = -120.47F;
                out.leftBladeRollDeg = -28.08F;
                out.leftBladeYawDeg = -137.68F;
                out.firstPersonCameraRollDeg = 0.0F;
            }
            case FUSE_TRANSFORM -> {
                if (alpha < 0.50F) {
                    float t = smootherstep(alpha / 0.50F);
                    float invT = 1.0F - t;
                    out.rootPitchDeg = 0.0F;
                    out.rootTranslateY = Mth.lerp(t, -0.1125F, -0.04F);
                    out.rootYawDeg = 0.0F;
                    out.bodyX = Mth.lerp(t, 15.0F * Mth.DEG_TO_RAD, 0.12F);
                    out.bodyY = Mth.lerp(t, -18.0F * Mth.DEG_TO_RAD, 0.0F);
                    out.bodyZ = Mth.lerp(t, 3.5F * Mth.DEG_TO_RAD, 0.0F);
                    out.headAddX = Mth.lerp(t, -11.0F * Mth.DEG_TO_RAD, -0.04F);
                    out.headAddY = 0.0F;
                    out.headAddZ = Mth.lerp(t, -2.0F * Mth.DEG_TO_RAD, 0.0F);
                    out.rightArmPosX = DUAL_V14_R_POS_X * invT;
                    out.rightArmPosY = DUAL_V14_R_POS_Y * invT;
                    out.rightArmPosZ = DUAL_V14_R_POS_Z * invT;
                    out.leftArmPosX = DUAL_V14_L_POS_X * invT;
                    out.leftArmPosY = DUAL_V14_L_POS_Y * invT;
                    out.leftArmPosZ = DUAL_V14_L_POS_Z * invT;
                    out.rightArmX = Mth.lerp(t, SUNRAKU_R_ARM_X, -1.55F);
                    out.rightArmY = Mth.lerp(t, SUNRAKU_R_ARM_Y, 0.42F);
                    out.rightArmZ = Mth.lerp(t, SUNRAKU_R_ARM_Z, 0.12F);
                    out.leftArmX = Mth.lerp(t, SUNRAKU_L_ARM_X, -1.55F);
                    out.leftArmY = Mth.lerp(t, SUNRAKU_L_ARM_Y, -0.42F);
                    out.leftArmZ = Mth.lerp(t, SUNRAKU_L_ARM_Z, -0.12F);
                    out.elbowWeight = invT;
                    out.rightElbowX = SUNRAKU_R_ELB_X;
                    out.leftElbowX = SUNRAKU_L_ELB_X;
                    out.rightBladeOffX = SUNRAKU_RIGHT_OFF_X * invT;
                    out.rightBladeOffY = SUNRAKU_RIGHT_OFF_Y * invT;
                    out.rightBladeOffZ = SUNRAKU_RIGHT_OFF_Z * invT;
                    out.leftBladeOffX = SUNRAKU_LEFT_OFF_X * invT;
                    out.leftBladeOffY = SUNRAKU_LEFT_OFF_Y * invT;
                    out.leftBladeOffZ = SUNRAKU_LEFT_OFF_Z * invT;
                    out.rightBladePitchDeg = Mth.rotLerp(t, SUNRAKU_RIGHT_PITCH, -18.0F);
                    out.rightBladeRollDeg = Mth.rotLerp(t, SUNRAKU_RIGHT_ROLL, 90.0F);
                    out.rightBladeYawDeg = Mth.rotLerp(t, SUNRAKU_RIGHT_YAW, 0.0F);
                    out.leftBladePitchDeg = Mth.rotLerp(t, SUNRAKU_LEFT_PITCH, 20.0F);
                    out.leftBladeRollDeg = Mth.rotLerp(t, SUNRAKU_LEFT_ROLL, -60.0F);
                    out.leftBladeYawDeg = Mth.rotLerp(t, SUNRAKU_LEFT_YAW, 0.0F);
                    out.fovOffsetDeg = -5.0F * t;
                } else {
                    float settle = smootherstep((alpha - 0.50F) / 0.50F);
                    out.rootYawDeg = Mth.lerp(settle, 0.0F, -12.0F);
                    out.rootPitchDeg = 0.0F;
                    out.rootTranslateY = Mth.lerp(settle, -0.04F, -0.06F);
                    out.bodyX = Mth.lerp(settle, 0.14F, 10.0F * Mth.DEG_TO_RAD);
                    out.bodyY = Mth.lerp(settle, 0.0F, -16.0F * Mth.DEG_TO_RAD);
                    out.bodyZ = 0.0F;
                    out.headAddX = -8.0F * Mth.DEG_TO_RAD;
                    out.headAddY = out.rootYawDeg * Mth.DEG_TO_RAD;
                    out.rightArmX = Mth.lerp(settle, -1.55F, FUSED_R_ARM_X);
                    out.rightArmY = Mth.lerp(settle, 0.45F, FUSED_R_ARM_Y);
                    out.rightArmZ = Mth.lerp(settle, -0.12F, FUSED_R_ARM_Z);
                    out.leftArmX = Mth.lerp(settle, -1.55F, FUSED_L_ARM_X);
                    out.leftArmY = Mth.lerp(settle, -0.45F, FUSED_L_ARM_Y);
                    out.leftArmZ = Mth.lerp(settle, 0.12F, FUSED_L_ARM_Z);
                    out.elbowWeight = settle;
                    out.rightElbowX = FUSED_R_ELB_X;
                    out.leftElbowX = FUSED_L_ELB_X;
                    out.rightBladeOffY = FUSED_BLADE_OFF_Y * settle;
                    out.rightBladePitchDeg = Mth.rotLerp(settle, -12.0F, FUSED_BLADE_PITCH);
                    out.rightBladeRollDeg = Mth.rotLerp(settle, 15.0F, FUSED_BLADE_ROLL);
                    out.rightBladeYawDeg = Mth.rotLerp(settle, 165.0F, FUSED_BLADE_YAW);
                    out.fovOffsetDeg = (1.0F - settle) * 6.5F;
                }
                applyAttackLegs(out, idle, standLegWeight * 0.90F, 0.14F, -0.12F, 0.08F);
            }
            case UNFUSE_SPLIT -> {
                if (alpha < 0.40F) {
                    float t = smootherstep(alpha / 0.40F);
                    float invT = 1.0F - t;
                    out.rightArmX = Mth.lerp(t, FUSED_R_ARM_X, -1.52F);
                    out.rightArmY = Mth.lerp(t, FUSED_R_ARM_Y, 0.45F);
                    out.rightArmZ = Mth.lerp(t, FUSED_R_ARM_Z, -0.10F);
                    out.leftArmX = Mth.lerp(t, FUSED_L_ARM_X, -1.52F);
                    out.leftArmY = Mth.lerp(t, FUSED_L_ARM_Y, -0.45F);
                    out.leftArmZ = Mth.lerp(t, FUSED_L_ARM_Z, 0.10F);
                    out.elbowWeight = invT;
                    out.rightElbowX = FUSED_R_ELB_X;
                    out.leftElbowX = FUSED_L_ELB_X;
                    out.rightBladeOffY = FUSED_BLADE_OFF_Y * invT;
                    out.rightBladePitchDeg = Mth.rotLerp(t, FUSED_BLADE_PITCH, 0.0F);
                    out.rightBladeRollDeg = Mth.rotLerp(t, FUSED_BLADE_ROLL, 0.0F);
                    out.rightBladeYawDeg = Mth.rotLerp(t, FUSED_BLADE_YAW, 0.0F);
                } else {
                    float t = smootherstep((alpha - 0.40F) / 0.60F);
                    out.rootYawDeg = 0.0F;
                    out.rootTranslateY = Mth.lerp(t, 0.0F, -0.1125F);
                    out.bodyX = Mth.lerp(t, 0.0F, 15.0F * Mth.DEG_TO_RAD);
                    out.bodyY = Mth.lerp(t, 0.0F, -18.0F * Mth.DEG_TO_RAD);
                    out.bodyZ = Mth.lerp(t, 0.0F, 3.5F * Mth.DEG_TO_RAD);
                    out.headAddX = Mth.lerp(t, 0.0F, -11.0F * Mth.DEG_TO_RAD);
                    out.headAddY = 0.0F;
                    out.headAddZ = Mth.lerp(t, 0.0F, -2.0F * Mth.DEG_TO_RAD);
                    out.rightArmPosX = DUAL_V14_R_POS_X * t;
                    out.rightArmPosY = DUAL_V14_R_POS_Y * t;
                    out.rightArmPosZ = DUAL_V14_R_POS_Z * t;
                    out.leftArmPosX = DUAL_V14_L_POS_X * t;
                    out.leftArmPosY = DUAL_V14_L_POS_Y * t;
                    out.leftArmPosZ = DUAL_V14_L_POS_Z * t;
                    out.rightArmX = Mth.lerp(t, -1.25F, SUNRAKU_R_ARM_X);
                    out.rightArmY = Mth.lerp(t, -0.25F, SUNRAKU_R_ARM_Y);
                    out.rightArmZ = Mth.lerp(t, 0.30F, SUNRAKU_R_ARM_Z);
                    out.leftArmX = Mth.lerp(t, -1.25F, SUNRAKU_L_ARM_X);
                    out.leftArmY = Mth.lerp(t, 0.25F, SUNRAKU_L_ARM_Y);
                    out.leftArmZ = Mth.lerp(t, -0.30F, SUNRAKU_L_ARM_Z);
                    out.elbowWeight = t;
                    out.rightElbowX = SUNRAKU_R_ELB_X;
                    out.leftElbowX = SUNRAKU_L_ELB_X;
                    out.rightBladeOffX = SUNRAKU_RIGHT_OFF_X * t;
                    out.rightBladeOffY = SUNRAKU_RIGHT_OFF_Y * t;
                    out.rightBladeOffZ = SUNRAKU_RIGHT_OFF_Z * t;
                    out.leftBladeOffX = SUNRAKU_LEFT_OFF_X * t;
                    out.leftBladeOffY = SUNRAKU_LEFT_OFF_Y * t;
                    out.leftBladeOffZ = SUNRAKU_LEFT_OFF_Z * t;
                    out.rightBladePitchDeg = Mth.rotLerp(t, 0.0F, SUNRAKU_RIGHT_PITCH);
                    out.rightBladeRollDeg = Mth.rotLerp(t, 0.0F, SUNRAKU_RIGHT_ROLL);
                    out.rightBladeYawDeg = Mth.rotLerp(t, 0.0F, SUNRAKU_RIGHT_YAW);
                    out.leftBladePitchDeg = Mth.rotLerp(t, 0.0F, SUNRAKU_LEFT_PITCH);
                    out.leftBladeRollDeg = Mth.rotLerp(t, 0.0F, SUNRAKU_LEFT_ROLL);
                    out.leftBladeYawDeg = Mth.rotLerp(t, 0.0F, SUNRAKU_LEFT_YAW);
                }
            }
            case FUSED_1 -> {
                // Song Nguyệt Nhát 1 (0.3s cadence) — Bổ Chém Cắm Xuống Phải -> Trái (Downward
                // Plunging Cleave!):
                // Giơ cao đỉnh đầu-phải (-2.28) rồi bổ cắm thẳng xuống mặt đất (-0.42), đầu
                // khóa 0°!
                float s = snappyStrikeSweep(alpha, 0.14F, 0.50F);
                float e = snappyEnvelope(alpha, 0.08F, 0.78F);
                float rootYaw = Mth.lerp(s, -16.0F, 18.0F);

                out.rootYawDeg = Mth.lerp(e, idle.rootYawDeg, rootYaw);
                out.rootPitchDeg = Mth.lerp(e, idle.rootPitchDeg, 0.0F);
                out.rootTranslateY = Mth.lerp(e, idle.rootTranslateY, lerp3(s, 0.0F, -0.04F, -0.07F));
                out.bodyX = Mth.lerp(e, idle.bodyX, lerp3(s, -0.10F, 0.16F, 0.24F));
                out.bodyY = Mth.lerp(e, idle.bodyY, lerp3(s, 0.18F, 0.0F, -0.20F));
                out.headAddX = 0.0F;
                out.headAddY = Mth.lerp(e, idle.headAddY, Mth.clamp(rootYaw * Mth.DEG_TO_RAD, -0.85F, 0.85F));

                out.rightArmX = Mth.lerp(e, idle.rightArmX, lerp3(s, -2.28F, -1.28F, -0.42F));
                out.rightArmY = Mth.lerp(e, idle.rightArmY, lerp3(s, 0.54F, 0.12F, -0.26F));
                out.rightArmZ = Mth.lerp(e, idle.rightArmZ, lerp3(s, 0.62F, 0.44F, 0.48F));

                out.leftArmX = Mth.lerp(e, idle.leftArmX, lerp3(s, -0.64F, 0.22F, 0.48F));
                out.leftArmY = Mth.lerp(e, idle.leftArmY, lerp3(s, 0.42F, -0.12F, -0.20F));
                out.leftArmZ = Mth.lerp(e, idle.leftArmZ, lerp3(s, -0.26F, -0.42F, -0.48F));

                out.rightBladePitchDeg = Mth.rotLerp(e, idle.rightBladePitchDeg,
                        rotLerp3(s, -104.29F, -105.26F, -82.16F));
                out.rightBladeRollDeg = Mth.rotLerp(e, idle.rightBladeRollDeg, rotLerp3(s, 5.13F, 35.50F, 35.24F));
                out.rightBladeYawDeg = Mth.rotLerp(e, idle.rightBladeYawDeg, rotLerp3(s, -103.17F, -141.26F, -130.15F));
                out.firstPersonCameraRollDeg = 0.0F;
                applyAttackLegs(out, idle, e * standLegWeight, Mth.lerp(s, 0.32F, -0.44F), Mth.lerp(s, -0.28F, 0.48F),
                        0.20F);
            }
            case FUSED_2 -> {
                // Song Nguyệt Nhát 2 (0.3s cadence) — Bổ Chém Cắm Xuống Trái -> Phải (Reverse
                // Downward Plunging Cleave!):
                // Giơ cao đỉnh đầu-trái (-2.26) rồi bổ cắm thẳng xuống chéo phải (-0.42), đầu
                // khóa 0°!
                float s = snappyStrikeSweep(alpha, 0.14F, 0.50F);
                float e = snappyEnvelope(alpha, 0.08F, 0.78F);
                float rootYaw = Mth.lerp(s, 16.0F, -18.0F);

                out.rootYawDeg = Mth.lerp(e, idle.rootYawDeg, rootYaw);
                out.rootPitchDeg = Mth.lerp(e, idle.rootPitchDeg, 0.0F);
                out.rootTranslateY = Mth.lerp(e, idle.rootTranslateY, lerp3(s, 0.0F, -0.04F, -0.07F));
                out.bodyX = Mth.lerp(e, idle.bodyX, lerp3(s, -0.10F, 0.16F, 0.24F));
                out.bodyY = Mth.lerp(e, idle.bodyY, lerp3(s, -0.18F, 0.0F, 0.22F));
                out.headAddX = 0.0F;
                out.headAddY = Mth.lerp(e, idle.headAddY, Mth.clamp(rootYaw * Mth.DEG_TO_RAD, -0.85F, 0.85F));

                out.rightArmX = Mth.lerp(e, idle.rightArmX, lerp3(s, -2.26F, -1.28F, -0.42F));
                out.rightArmY = Mth.lerp(e, idle.rightArmY, lerp3(s, -0.22F, 0.18F, 0.58F));
                out.rightArmZ = Mth.lerp(e, idle.rightArmZ, lerp3(s, 0.46F, 0.42F, 0.48F));

                out.leftArmX = Mth.lerp(e, idle.leftArmX, lerp3(s, -0.72F, 0.20F, 0.48F));
                out.leftArmY = Mth.lerp(e, idle.leftArmY, lerp3(s, 0.46F, -0.12F, -0.22F));
                out.leftArmZ = Mth.lerp(e, idle.leftArmZ, lerp3(s, -0.22F, -0.44F, -0.48F));

                out.rightBladePitchDeg = Mth.rotLerp(e, idle.rightBladePitchDeg,
                        rotLerp3(s, -103.13F, -116.33F, -103.16F));
                out.rightBladeRollDeg = Mth.rotLerp(e, idle.rightBladeRollDeg, rotLerp3(s, -30.42F, 4.14F, 8.60F));
                out.rightBladeYawDeg = Mth.rotLerp(e, idle.rightBladeYawDeg, rotLerp3(s, 169.81F, 173.33F, 134.95F));
                out.firstPersonCameraRollDeg = 0.0F;
                applyAttackLegs(out, idle, e * standLegWeight, Mth.lerp(s, -0.28F, 0.44F), Mth.lerp(s, 0.32F, -0.42F),
                        0.20F);
            }
            case FUSED_3 -> {
                // Song Nguyệt Nhát 3 (0.3s cadence) — Chém Hất Vòng Cung 1 Tay Thanh Thoát
                // (Low-Left -> High-Right Rising Crescent Sweep!):
                // Thay thế hoàn toàn kiểu bổ dọc 2 tay cục mịch: tay phải quét vòng cung rộng
                // mượt ngoài thân, tay trái đánh thăng bằng tự nhiên,
                // đầu khóa 0° nhìn thẳng mục tiêu, 0 xuyên đầu/thân (bC=0 hC=0)!
                float s = snappyStrikeSweep(alpha, 0.12F, 0.50F);
                float e = snappyEnvelope(alpha, 0.08F, 0.80F);
                float rootYaw = lerp3(s, 26.0F, 0.0F, -28.0F);

                out.rootYawDeg = Mth.lerp(e, idle.rootYawDeg, rootYaw);
                out.rootPitchDeg = Mth.lerp(e, idle.rootPitchDeg, 0.0F);
                out.rootTranslateY = Mth.lerp(e, idle.rootTranslateY, lerp3(s, -0.05F, -0.02F, 0.02F));
                out.bodyX = Mth.lerp(e, idle.bodyX, lerp3(s, 0.14F, 0.10F, 0.08F));
                out.bodyY = Mth.lerp(e, idle.bodyY, lerp3(s, -0.24F, 0.0F, 0.26F));
                out.headAddX = 0.0F;
                out.headAddY = Mth.lerp(e, idle.headAddY, Mth.clamp(rootYaw * Mth.DEG_TO_RAD, -0.85F, 0.85F));

                out.rightArmX = Mth.lerp(e, idle.rightArmX, lerp3(s, -0.92F, -1.26F, -1.52F));
                out.rightArmY = Mth.lerp(e, idle.rightArmY, lerp3(s, -0.32F, 0.26F, 0.86F));
                out.rightArmZ = Mth.lerp(e, idle.rightArmZ, lerp3(s, 0.44F, 0.56F, 0.44F));

                out.leftArmX = Mth.lerp(e, idle.leftArmX, lerp3(s, -0.52F, 0.14F, 0.44F));
                out.leftArmY = Mth.lerp(e, idle.leftArmY, lerp3(s, 0.36F, -0.14F, -0.20F));
                out.leftArmZ = Mth.lerp(e, idle.leftArmZ, lerp3(s, -0.22F, -0.44F, -0.48F));

                out.rightBladePitchDeg = Mth.rotLerp(e, idle.rightBladePitchDeg,
                        rotLerp3(s, -58.44F, -70.86F, -77.37F));
                out.rightBladeRollDeg = Mth.rotLerp(e, idle.rightBladeRollDeg, rotLerp3(s, -16.44F, -25.81F, -24.69F));
                out.rightBladeYawDeg = Mth.rotLerp(e, idle.rightBladeYawDeg, rotLerp3(s, 89.10F, 95.57F, 84.23F));
                out.firstPersonCameraRollDeg = 0.0F;
                out.fovOffsetDeg = Mth.lerp(s, -1.5F, 3.0F) * e;
                applyAttackLegs(out, idle, e * standLegWeight, Mth.lerp(s, -0.32F, 0.42F),
                        Mth.lerp(s, 0.34F, -0.44F), 0.20F);
            }
            case CRESCENT_WAVE_SLASH -> {
                // Signature RMB — Quick Crescent Wave Draw-Slash (Trái -> Phải):
                // Đồng bộ 100% rootYaw (+32° -> -34°) & bodyY (-0.28 -> +0.30), thân đứng vững
                // (bodyX=0.16, rootPitch=-3°, head=0°),
                // lưỡi trắng sắc phẳng ngang tuyệt đối (dotE=+1.00, 0 clip!) phóng sóng lưỡi
                // liềm xoay tròn Trắng–Đen!
                float s = snappyStrikeSweep(alpha, 0.16F, 0.48F);
                float e = snappyEnvelope(alpha, 0.10F, 0.78F);
                float rootYaw = Mth.lerp(s, 32.0F, -34.0F);
                float targetPitch = Mth.lerp(s, -3.0F, -2.0F);
                float bodyY = Mth.lerp(s, -0.28F, 0.30F);

                out.rootYawDeg = Mth.lerp(e, idle.rootYawDeg, rootYaw);
                out.rootPitchDeg = Mth.lerp(e, idle.rootPitchDeg, targetPitch);
                out.rootTranslateY = Mth.lerp(e, idle.rootTranslateY, Mth.lerp(s, -0.07F, -0.05F));
                out.bodyX = Mth.lerp(e, idle.bodyX, Mth.lerp(s, 0.16F, 0.14F));
                out.bodyY = Mth.lerp(e, idle.bodyY, bodyY);
                out.headAddX = Mth.lerp(e, idle.headAddX, targetPitch * Mth.DEG_TO_RAD); // Đầu khóa thẳng 0.0°!
                out.headAddY = Mth.lerp(e, idle.headAddY, Mth.clamp(rootYaw * Mth.DEG_TO_RAD, -0.85F, 0.85F));

                out.rightArmX = Mth.lerp(e, idle.rightArmX, Mth.lerp(s, -1.24F, -1.50F));
                out.rightArmY = Mth.lerp(e, idle.rightArmY, Mth.lerp(s, -0.24F, 0.96F));
                out.rightArmZ = Mth.lerp(e, idle.rightArmZ, Mth.lerp(s, 0.52F, 0.44F));

                out.leftArmX = Mth.lerp(e, idle.leftArmX, Mth.lerp(s, -0.62F, 0.48F));
                out.leftArmY = Mth.lerp(e, idle.leftArmY, Mth.lerp(s, 0.44F, -0.20F));
                out.leftArmZ = Mth.lerp(e, idle.leftArmZ, Mth.lerp(s, -0.18F, -0.48F));

                float invE = 1.0F - e;
                out.elbowWeight = idle.elbowWeight * invE;
                out.rightElbowX = idle.rightElbowX;
                out.rightElbowY = idle.rightElbowY;
                out.rightElbowZ = idle.rightElbowZ;
                out.leftElbowX = idle.leftElbowX;
                out.leftElbowY = idle.leftElbowY;
                out.leftElbowZ = idle.leftElbowZ;
                out.rightArmPosZ = idle.rightArmPosZ * invE;
                out.leftArmPosZ = idle.leftArmPosZ * invE;
                out.rightBladeOffX = idle.rightBladeOffX * invE;
                out.rightBladeOffY = idle.rightBladeOffY * invE;
                out.rightBladeOffZ = idle.rightBladeOffZ * invE;
                out.leftBladeOffX = idle.leftBladeOffX * invE;
                out.leftBladeOffY = idle.leftBladeOffY * invE;
                out.leftBladeOffZ = idle.leftBladeOffZ * invE;

                out.rightBladePitchDeg = Mth.rotLerp(e, idle.rightBladePitchDeg, Mth.rotLerp(s, -77.79F, -106.99F));
                out.rightBladeRollDeg = Mth.rotLerp(e, idle.rightBladeRollDeg, Mth.rotLerp(s, -29.84F, -3.75F));
                out.rightBladeYawDeg = Mth.rotLerp(e, idle.rightBladeYawDeg, Mth.rotLerp(s, 122.77F, 105.86F));
                out.firstPersonCameraRollDeg = 0.0F;
                out.fovOffsetDeg = Mth.lerp(s, -2.0F, 4.5F) * e;
                applyAttackLegs(out, idle, e * standLegWeight, Mth.lerp(s, 0.46F, -0.48F), Mth.lerp(s, -0.42F, 0.46F),
                        0.22F);
            }
            case CRESCENT_VORPAL_CHARGE -> {
                // PHA GỒNG LỰC RÚT KIẾM ZENITSU (HEKIREKI ISSEN / IAIJUTSU CROUCH DRAW — 0%
                // Jitter!):
                float enter = DualBladeAnimState.easeOutCubic(Mth.clamp(alpha / 0.16F, 0.0F, 1.0F));
                out.rootPitchDeg = Mth.lerp(enter, idle.rootPitchDeg, -25.0F - alpha * 3.0F);
                out.rootTranslateY = Mth.lerp(enter, idle.rootTranslateY, -0.28F - alpha * 0.04F);
                out.bodyX = Mth.lerp(enter, idle.bodyX, 0.34F + alpha * 0.06F);
                out.bodyY = Mth.lerp(enter, idle.bodyY, -0.32F - alpha * 0.08F);
                out.bodyZ = Mth.lerp(enter, idle.bodyZ, 0.04F);
                out.headAddX = Mth.lerp(enter, idle.headAddX, -0.34F);
                out.headAddY = Mth.lerp(enter, idle.headAddY, 0.26F + alpha * 0.06F);

                out.rightArmX = Mth.lerp(enter, idle.rightArmX, -0.64F);
                out.rightArmY = Mth.lerp(enter, idle.rightArmY, -0.82F - alpha * 0.04F);
                out.rightArmZ = Mth.lerp(enter, idle.rightArmZ, -0.48F);

                out.leftArmX = Mth.lerp(enter, idle.leftArmX, -0.36F);
                out.leftArmY = Mth.lerp(enter, idle.leftArmY, 0.18F);
                out.leftArmZ = Mth.lerp(enter, idle.leftArmZ, -0.14F);

                out.rightBladePitchDeg = Mth.rotLerp(enter, idle.rightBladePitchDeg, CHARGE_BLADE_PITCH);
                out.rightBladeRollDeg = Mth.rotLerp(enter, idle.rightBladeRollDeg, CHARGE_BLADE_ROLL);
                out.rightBladeYawDeg = Mth.rotLerp(enter, idle.rightBladeYawDeg, CHARGE_BLADE_YAW);
                out.firstPersonCameraRollDeg = 0.0F;
                out.fovOffsetDeg = -11.0F * (0.28F * enter + 0.72F * alpha);

                // Giữ chặt thế khuỵu tấn rút kiếm Zenitsu (chân trái bước sâu trước, chân phải
                // đạp dài sau!)
                out.legWeight = enter;
                out.leftLegX = Mth.lerp(enter, idle.leftLegX, -0.82F);
                out.leftLegY = Mth.lerp(enter, idle.leftLegY, -0.18F);
                out.leftLegZ = Mth.lerp(enter, idle.leftLegZ, -0.22F);
                out.rightLegX = Mth.lerp(enter, idle.rightLegX, 0.88F);
                out.rightLegY = Mth.lerp(enter, idle.rightLegY, 0.18F);
                out.rightLegZ = Mth.lerp(enter, idle.rightLegZ, 0.24F);
            }
            case CRESCENT_VORPAL -> {
                // PHA BÙNG NỔ RÚT KIẾM IAIJUTSU TỐI THƯỢNG SAU 3 GIÂY GỒNG (18 TICKS — kiểm
                // chứng 3-frame phẳng ngang: dotEdge=+0.97..0.99, hClip=0!):
                // Rút phăng Đại Đao ngang 180° phẳng từ trái bung rộng sang mạn phải + bung FOV
                // +13° rồi tách về 2 thanh!
                if (alpha < 0.65F) {
                    float cut = DualBladeAnimState.easeOutQuart(Mth.clamp(alpha / 0.28F, 0.0F, 1.0F));
                    out.rootYawDeg = Mth.lerp(cut, 46.0F, -52.0F);
                    out.rootPitchDeg = Mth.lerp(cut, -18.0F, -12.0F);
                    out.rootTranslateY = Mth.lerp(cut, -0.24F, -0.12F);
                    out.bodyX = Mth.lerp(cut, 0.28F, 0.20F);
                    out.bodyY = Mth.lerp(cut, -0.34F, 0.52F);
                    out.bodyZ = Mth.lerp(cut, 0.04F, -0.04F);
                    out.headAddX = Mth.lerp(cut, -0.20F, -0.10F);
                    out.headAddY = Mth.lerp(cut, -0.25F, 0.38F);

                    out.rightArmX = Mth.lerp(cut, -1.46F, -1.52F);
                    out.rightArmY = Mth.lerp(cut, -0.24F, 1.08F);
                    out.rightArmZ = 0.12F;

                    out.leftArmX = Mth.lerp(cut, -0.36F, 0.58F);
                    out.leftArmY = Mth.lerp(cut, 0.18F, -0.22F);
                    out.leftArmZ = Mth.lerp(cut, -0.14F, -0.48F);

                    out.rightBladePitchDeg = Mth.rotLerp(cut, VORPAL_START_PITCH, VORPAL_END_PITCH);
                    out.rightBladeRollDeg = Mth.rotLerp(cut, VORPAL_START_ROLL, VORPAL_END_ROLL);
                    out.rightBladeYawDeg = Mth.rotLerp(cut, VORPAL_START_YAW, VORPAL_END_YAW);
                    out.firstPersonCameraRollDeg = 0.0F;
                    out.fovOffsetDeg = Mth.lerp(cut, -11.0F, 13.0F);

                    out.legWeight = 1.0F;
                    out.leftLegX = Mth.lerp(cut, -0.82F, 0.58F);
                    out.leftLegY = -0.18F;
                    out.leftLegZ = -0.22F;
                    out.rightLegX = Mth.lerp(cut, 0.88F, -0.68F);
                    out.rightLegY = 0.18F;
                    out.rightLegZ = 0.26F;
                } else {
                    float rec = DualBladeAnimState.easeInOutCubic((alpha - 0.65F) / 0.35F);
                    out.rootYawDeg = Mth.lerp(rec, -52.0F, idle.rootYawDeg);
                    out.rootPitchDeg = Mth.lerp(rec, -12.0F, idle.rootPitchDeg);
                    out.rootTranslateY = Mth.lerp(rec, -0.12F, idle.rootTranslateY);
                    out.bodyX = Mth.lerp(rec, 0.20F, idle.bodyX);
                    out.bodyY = Mth.lerp(rec, 0.52F, idle.bodyY);
                    out.bodyZ = Mth.lerp(rec, -0.04F, idle.bodyZ);
                    out.headAddX = Mth.lerp(rec, -0.10F, idle.headAddX);
                    out.headAddY = Mth.lerp(rec, 0.38F, idle.headAddY);

                    out.rightArmX = Mth.lerp(rec, -1.52F, idle.rightArmX);
                    out.rightArmY = Mth.lerp(rec, 1.08F, idle.rightArmY);
                    out.rightArmZ = Mth.lerp(rec, 0.12F, idle.rightArmZ);

                    out.leftArmX = Mth.lerp(rec, 0.58F, idle.leftArmX);
                    out.leftArmY = Mth.lerp(rec, -0.22F, idle.leftArmY);
                    out.leftArmZ = Mth.lerp(rec, -0.48F, idle.leftArmZ);

                    out.rightBladePitchDeg = Mth.rotLerp(rec, VORPAL_END_PITCH, idle.rightBladePitchDeg);
                    out.rightBladeRollDeg = Mth.rotLerp(rec, VORPAL_END_ROLL, idle.rightBladeRollDeg);
                    out.rightBladeYawDeg = Mth.rotLerp(rec, VORPAL_END_YAW, idle.rightBladeYawDeg);
                    out.firstPersonCameraRollDeg = 0.0F;
                    out.fovOffsetDeg = (1.0F - rec) * 13.0F;
                    applyAttackLegs(out, idle, (1.0F - rec) * standLegWeight, -0.68F, 0.58F, 0.24F);
                }
            }
            case DUAL_PIN_LUNGE -> {
                // Pha 1 Chiêu Dạng Thường: Duỗi khuỷu mượt lao tốc độ cao vồ xuống đè kẻ địch!
                float t = smootherstep(alpha);
                float ew = idle.elbowWeight * (1.0F - t);
                out.rootPitchDeg = Mth.lerp(t, idle.rootPitchDeg, -30.0F);
                out.rootTranslateY = Mth.lerp(t, idle.rootTranslateY, -0.18F);
                out.bodyX = Mth.lerp(t, idle.bodyX, 0.46F);
                out.bodyY = Mth.lerp(t, idle.bodyY, 0.0F);
                out.bodyZ = Mth.lerp(t, idle.bodyZ, 0.0F);
                out.headAddX = Mth.lerp(t, idle.headAddX, -0.26F);
                out.rightArmX = Mth.lerp(t, idle.rightArmX, 0.95F);
                out.rightArmY = Mth.lerp(t, idle.rightArmY, 0.28F);
                out.rightArmZ = Mth.lerp(t, idle.rightArmZ, 0.48F);
                out.leftArmX = Mth.lerp(t, idle.leftArmX, 0.95F);
                out.leftArmY = Mth.lerp(t, idle.leftArmY, -0.28F);
                out.leftArmZ = Mth.lerp(t, idle.leftArmZ, -0.48F);
                out.elbowWeight = ew;
                out.rightElbowX = idle.rightElbowX;
                out.rightElbowY = idle.rightElbowY;
                out.rightElbowZ = idle.rightElbowZ;
                out.leftElbowX = idle.leftElbowX;
                out.leftElbowY = idle.leftElbowY;
                out.leftElbowZ = idle.leftElbowZ;
                out.rightArmPosZ = idle.rightArmPosZ * (1.0F - t);
                out.leftArmPosZ = idle.leftArmPosZ * (1.0F - t);
                out.rightBladeOffX = idle.rightBladeOffX * (1.0F - t);
                out.rightBladeOffY = idle.rightBladeOffY * (1.0F - t);
                out.rightBladeOffZ = idle.rightBladeOffZ * (1.0F - t);
                out.leftBladeOffX = idle.leftBladeOffX * (1.0F - t);
                out.leftBladeOffY = idle.leftBladeOffY * (1.0F - t);
                out.leftBladeOffZ = idle.leftBladeOffZ * (1.0F - t);
                out.rightBladePitchDeg = Mth.rotLerp(t, idle.rightBladePitchDeg, -105.0F);
                out.rightBladeRollDeg = Mth.rotLerp(t, idle.rightBladeRollDeg, 0.0F);
                out.rightBladeYawDeg = Mth.rotLerp(t, idle.rightBladeYawDeg, 0.0F);
                out.leftBladePitchDeg = Mth.rotLerp(t, idle.leftBladePitchDeg, 22.0F);
                out.leftBladeRollDeg = Mth.rotLerp(t, idle.leftBladeRollDeg, -16.0F);
                out.leftBladeYawDeg = Mth.rotLerp(t, idle.leftBladeYawDeg, 0.0F);
                out.fovOffsetDeg = 8.5F * t;
                applyAttackLegs(out, idle, 0.95F, 0.72F, -0.64F, 0.24F);
            }
            case DUAL_PIN_FLURRY -> {
                // Pha 2 Chiêu Dạng Thường: Khuỵu thấp đè chặt mục tiêu & ĐÂM LIÊN THANH 12 NHÁT
                // SO LE TRẮNG–ĐEN VÔ ĐỊCH, cuối đòn gập khuỷu thu mượt về thế thủ!
                float endFade = alpha > 0.84F ? (1.0F - smootherstep((alpha - 0.84F) / 0.16F)) : 1.0F;
                float back = 1.0F - endFade;
                // 5 chu kỳ sin = 10 đỉnh đâm so le 2 tay khớp 1:1 với 10 nhát server!
                float wave = Mth.sin(alpha * Mth.TWO_PI * 5.0F);
                float thrustR = Math.max(0.0F, wave);
                float thrustL = Math.max(0.0F, -wave);

                out.rootPitchDeg = Mth.lerp(endFade, idle.rootPitchDeg, -24.0F);
                out.rootTranslateY = Mth.lerp(endFade, idle.rootTranslateY, -0.26F);
                out.bodyX = Mth.lerp(endFade, idle.bodyX, 0.44F);
                out.bodyY = Mth.lerp(endFade, idle.bodyY, wave * 0.34F);
                out.bodyZ = Mth.lerp(endFade, idle.bodyZ, 0.0F);
                out.headAddX = Mth.lerp(endFade, idle.headAddX, 0.22F);
                out.headAddY = Mth.lerp(endFade, idle.headAddY, -wave * 0.24F);

                // Tay phải (Trăng Khuyết Đen) & Tay trái (Trăng Non Trắng) luân phiên đâm xối
                // xả xuống mục tiêu!
                out.rightArmX = Mth.lerp(endFade, idle.rightArmX, Mth.lerp(thrustR, -0.62F, -1.92F));
                out.rightArmY = Mth.lerp(endFade, idle.rightArmY, Mth.lerp(thrustR, -0.32F, 0.22F));
                out.rightArmZ = Mth.lerp(endFade, idle.rightArmZ, Mth.lerp(thrustR, 0.38F, -0.06F));

                out.leftArmX = Mth.lerp(endFade, idle.leftArmX, Mth.lerp(thrustL, -0.62F, -1.92F));
                out.leftArmY = Mth.lerp(endFade, idle.leftArmY, Mth.lerp(thrustL, 0.32F, -0.22F));
                out.leftArmZ = Mth.lerp(endFade, idle.leftArmZ, Mth.lerp(thrustL, -0.38F, 0.06F));

                out.elbowWeight = idle.elbowWeight * back;
                out.rightElbowX = idle.rightElbowX;
                out.rightElbowY = idle.rightElbowY;
                out.rightElbowZ = idle.rightElbowZ;
                out.leftElbowX = idle.leftElbowX;
                out.leftElbowY = idle.leftElbowY;
                out.leftElbowZ = idle.leftElbowZ;
                out.rightArmPosZ = idle.rightArmPosZ * back;
                out.leftArmPosZ = idle.leftArmPosZ * back;
                out.rightBladeOffX = idle.rightBladeOffX * back;
                out.rightBladeOffY = idle.rightBladeOffY * back;
                out.rightBladeOffZ = idle.rightBladeOffZ * back;
                out.leftBladeOffX = idle.leftBladeOffX * back;
                out.leftBladeOffY = idle.leftBladeOffY * back;
                out.leftBladeOffZ = idle.leftBladeOffZ * back;

                // Mũi 2 lưỡi chĩa thẳng về trước hướng đâm xuyên (tay trái giữ Reverse Grip
                // chuẩn Dual Knife!)
                out.rightBladePitchDeg = Mth.rotLerp(endFade, idle.rightBladePitchDeg, 62.0F);
                out.rightBladeRollDeg = Mth.rotLerp(endFade, idle.rightBladeRollDeg, 10.0F);
                out.rightBladeYawDeg = Mth.rotLerp(endFade, idle.rightBladeYawDeg, 0.0F);

                out.leftBladePitchDeg = Mth.rotLerp(endFade, idle.leftBladePitchDeg, 24.0F);
                out.leftBladeRollDeg = Mth.rotLerp(endFade, idle.leftBladeRollDeg, -42.0F);
                out.leftBladeYawDeg = Mth.rotLerp(endFade, idle.leftBladeYawDeg, 14.0F);

                out.firstPersonCameraRollDeg = 0.0F;
                out.fovOffsetDeg = 4.5F * endFade;
                applyAttackLegs(out, idle, 0.96F * endFade, -0.68F, 0.72F, 0.28F);
            }
        }
    }

    /**
     * Snappy sword easing: fast acceleration during strike (0.08s–0.12s), smooth
     * ease-out deceleration into follow-through hold.
     */
    private static float snappyStrikeSweep(float alpha, float windupEnd, float strikeEnd) {
        if (alpha <= windupEnd) {
            return 0.0F;
        }
        if (alpha < strikeEnd) {
            float t = (alpha - windupEnd) / Math.max(0.01F, strikeEnd - windupEnd);
            return DualBladeAnimState.easeOutQuart(t);
        }
        return 1.0F;
    }

    private static float snappyEnvelope(float alpha, float enterEnd, float holdEnd) {
        if (alpha < enterEnd) {
            return DualBladeAnimState.easeOutCubic(alpha / Math.max(0.01F, enterEnd));
        }
        if (alpha <= holdEnd) {
            return 1.0F;
        }
        return 1.0F - DualBladeAnimState.easeInOutCubic((alpha - holdEnd) / Math.max(0.01F, 1.0F - holdEnd));
    }

    private static float lerp3(float t, float a, float b, float c) {
        if (t <= 0.5F) {
            return Mth.lerp(t * 2.0F, a, b);
        }
        return Mth.lerp((t - 0.5F) * 2.0F, b, c);
    }

    private static float rotLerp3(float t, float a, float b, float c) {
        if (t <= 0.5F) {
            return Mth.rotLerp(t * 2.0F, a, b);
        }
        return Mth.rotLerp((t - 0.5F) * 2.0F, b, c);
    }

    private static void applyAttackLegs(FullBodyPose out, FullBodyPose idle, float weight,
            float rightX, float leftX, float spreadZ) {
        out.legWeight = Math.max(idle.legWeight, Mth.clamp(weight, 0.0F, 1.0F));
        out.rightLegX = Mth.lerp(weight, idle.rightLegX, rightX);
        out.rightLegY = Mth.lerp(weight, idle.rightLegY, -0.14F);
        out.rightLegZ = Mth.lerp(weight, idle.rightLegZ, spreadZ);
        out.leftLegX = Mth.lerp(weight, idle.leftLegX, leftX);
        out.leftLegY = Mth.lerp(weight, idle.leftLegY, 0.14F);
        out.leftLegZ = Mth.lerp(weight, idle.leftLegZ, -spreadZ);
    }

    private static void scalePose(FullBodyPose pose, float s) {
        pose.rootYawDeg *= s;
        pose.rootPitchDeg *= s;
        pose.rootRollDeg *= s;
        pose.rootTranslateY *= s;
        pose.bodyX *= s;
        pose.bodyY *= s;
        pose.bodyZ *= s;
        pose.headAddX *= s;
        pose.headAddY *= s;
        pose.headAddZ *= s;
        pose.armWeight *= s;
        pose.elbowWeight *= s;
        pose.rightArmPosX *= s;
        pose.rightArmPosY *= s;
        pose.rightArmPosZ *= s;
        pose.leftArmPosX *= s;
        pose.leftArmPosY *= s;
        pose.leftArmPosZ *= s;
        pose.rightBladeOffX *= s;
        pose.rightBladeOffY *= s;
        pose.rightBladeOffZ *= s;
        pose.leftBladeOffX *= s;
        pose.leftBladeOffY *= s;
        pose.leftBladeOffZ *= s;
        pose.legWeight *= s;
        pose.firstPersonCameraRollDeg *= s;
        pose.fovOffsetDeg *= s;
    }
}
