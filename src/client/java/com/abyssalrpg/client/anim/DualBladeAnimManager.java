package com.abyssalrpg.client.anim;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.client.renderer.vfx.DualBladeTrailRenderer;
import com.abyssalrpg.combat.DualBladeMoveType;
import com.abyssalrpg.network.DualBladeComboPayload;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * Hệ thống Rig Animation Toàn Thân toàn diện chuẩn **Sung Jin-Woo (Shadow Assassin)** cho Dual Knife:
 * - **Idle & Combat Stance**: Khom người (`Pitch +15°`, `Yaw -20°`, `Body Y: -2.5u`), tay phải Forward Grip — tay trái Reverse Grip, đảo cổ tay mượt `0.08s`.
 * - **5-Hit Shadow Assassin Combo (`EaseOutExpo`)**: `COMBO_1..5`.
 * - **4 Nhánh Combo Mở Rộng**:
 *   1. `VITAL_STRIKE_RUSH`: Nén bóng tối (`Pitch +25°`, `Yaw -30°`, `Body Y -3.5u`) → Đâm 6 nhịp luân phiên (`Z -4.5u / +2.0u`) → Đâm kép đẩy lùi.
 *   2. `SHADOW_STEP_BACKSTAB`: Cúi gập tan vào bóng tối (`0.15s`) → Xuất hiện sau lưng 2 tay Reverse Grip cắt cổ chữ X.
 *   3. `RULERS_DAGGER_TOSS`: Xoay vặn `+40° → -40°` ném 2 đoản đao (`scale = 0` trong `0.15s–0.65s`) → Hút về tay (`scale = 1`) chém dứt điểm.
 *   4. `AIR_1_SPIN` / `AIR_2_WHEEL` (`Pitch +360°`, 2 tay Reverse Grip) / `AIR_3_METEOR` (`Pitch -10°` lao cắm đầu).
 * - **4 Pose Đỡ & Né Phản Công**:
 *   1. `Shadow Cross Block` (Giữ RMB): `Body Y -3.0u`, `Pitch +18°`, 2 cẳng tay chữ X (`Pitch -100°`, `Yaw ±35°`), **cả 2 dao Reverse Grip**!
 *   2. `Dagger Deflect Parry` (`0.18s`): Thu dao sát sườn (`0–0.05s`) → Xoay giật `Yaw +35°`, tay trái hất văng vũ khí địch, tay phải chĩa mũi vào cổ họng!
 *   3. `Shadow Mirage Dodge`: Tan rã `scale = 0` (`0.2s`) để lại Tàn Ảnh → Quỳ một gối (`Body Y -3.5u`), tay chống đất, tay cầm ngược dao sẵn sàng phản kích!
 *   4. `Low Reverse Sweep Guard` (`Shift + Giữ RMB`): Sụp cực thấp (`Body Y -4.5u`), chân phải xoạc ngang, 2 dao cầm ngược chúc xuống (`Pitch +35°`) trước đầu gối!
 * - **Tuyệt kỹ `[R]` — Tử Vong Liên Kích (`MUTILATION`)**: Shadow Vanish → Phantom Blitz → Execution Drop!
 */
public final class DualBladeAnimManager {
    private static final float STANCE_BLEND_IN = 0.24F;
    private static final float STANCE_BLEND_OUT = 0.22F;
    private static final float GUARD_BLEND_IN = 0.34F;
    private static final float GUARD_BLEND_OUT = 0.28F;
    private static final float IDLE_RUN_TRANSITION_STEP = 1.0F / 4.0F; // transitionLength = 4 ticks (0.20s mượt, không giật cục!)
    private static final float GRIP_FLIP_PER_TICK = 1.0F / 1.6F; // 0.08s = 1.6 ticks!
    private static final DustParticleOptions SHADOW_AURA_DUST =
            new DustParticleOptions(new Vector3f(0x5A / 255.0F, 0x00 / 255.0F, 0x9D / 255.0F), 0.6F);

    private static final Map<Integer, DualBladeAnimState> STATES = new HashMap<>();
    private static long clientTick = 0L;
    private static ClientLevel lastLevel = null;

    private DualBladeAnimManager() {}

    public static long getClientTick() {
        return clientTick;
    }

    public static boolean isDualWieldReady(Player player) {
        return player != null
                && player.isAlive()
                && player.getMainHandItem().is(ModItems.DUAL_KNIFE)
                && player.getOffhandItem().isEmpty()
                && !player.isFallFlying()
                && !player.isSwimming()
                && !player.isSleeping()
                && !player.isAutoSpinAttack();
    }

    public static boolean isDualBladeAttacking(Player player) {
        return isDualWieldReady(player);
    }

    @Nullable
    public static FullBodyPose getLastComputedPose(int playerId) {
        DualBladeAnimState st = STATES.get(playerId);
        if (st == null || (st.stanceBlend <= 0.001F && st.prevStanceBlend <= 0.001F)) {
            return null;
        }
        return st.lastComputedPose;
    }

    /** Nhân vật & dao tan biến hoàn toàn (`scale = 0` / tàng hình) trong Mutilation Blitz, Backstab Stealth (`0.15s`), và Mirage Dodge (`0.20s`)! */
    public static boolean isShadowVanished(int playerId) {
        DualBladeAnimState st = STATES.get(playerId);
        if (st == null || !st.attacking) return false;
        float elapsed = (clientTick - st.startTick);
        if (elapsed < -0.25F || elapsed >= st.durationTicks + 0.5F) return false;
        float alpha = Mth.clamp(elapsed / Math.max(1.0F, st.durationTicks), 0.0F, 1.0F);
        if (st.moveType == DualBladeMoveType.MUTILATION_BLITZ) return true;
        if (st.moveType == DualBladeMoveType.MUTILATION_VANISH) return alpha >= 0.86F;
        if (st.moveType == DualBladeMoveType.SHADOW_STEP_BACKSTAB) return elapsed >= 0.5F && elapsed <= 3.2F;
        if (st.moveType == DualBladeMoveType.SHADOW_MIRAGE_DODGE) return elapsed >= 0.0F && elapsed <= 4.0F;
        return false;
    }

    /** Ẩn 2 thanh đoản đao trên tay (`scale = 0`) trong lúc đang bay xoay máy cưa của **Ruler's Authority Dagger Toss** (`0.15s – 0.65s`)! */
    public static boolean isDaggersThrownOut(int playerId, float partialTick) {
        DualBladeAnimState st = STATES.get(playerId);
        if (st == null || !st.isAttackActive(clientTick, partialTick)) return false;
        if (st.moveType != DualBladeMoveType.RULERS_DAGGER_TOSS) return false;
        float alpha = st.getAttackAlpha(clientTick, partialTick);
        return alpha >= 0.17F && alpha <= 0.76F;
    }

    public static boolean isAirDiveActive(int playerId) {
        DualBladeAnimState st = STATES.get(playerId);
        return st != null && st.attacking && st.moveType == DualBladeMoveType.AIR_3_METEOR
                && (clientTick - st.startTick) < st.durationTicks;
    }

    /** Trọng số cầm ngược tay trái (`1.0` = Reverse Grip 180°, `0.0` = Forward Grip 0°), đảo mượt `0.08s` (`1.6t`). */
    public static float getLeftReverseGripWeight(int playerId, float partialTick) {
        DualBladeAnimState st = STATES.get(playerId);
        if (st == null) return 1.0F;
        if (st.isAttackActive(clientTick, partialTick)) {
            float elapsed = (clientTick - st.startTick) + partialTick;
            float alpha = st.getAttackAlpha(clientTick, partialTick);
            if (st.moveType == DualBladeMoveType.COMBO_3
                    || st.moveType == DualBladeMoveType.COMBO_5
                    || st.moveType == DualBladeMoveType.VITAL_STRIKE_RUSH
                    || st.moveType == DualBladeMoveType.AIR_3_METEOR
                    || st.moveType == DualBladeMoveType.PARRY_LETHAL_COUNTER) {
                float flipIn = Mth.clamp(elapsed / 1.6F, 0.0F, 1.0F);
                float flipOut = alpha > 0.84F ? Mth.clamp((alpha - 0.84F) / 0.16F, 0.0F, 1.0F) : 0.0F;
                float forward = DualBladeAnimState.easeOutCubic(flipIn) * (1.0F - DualBladeAnimState.easeInOutCubic(flipOut));
                return Mth.clamp(1.0F - forward, 0.0F, 1.0F);
            }
            if (st.moveType == DualBladeMoveType.MUTILATION_DROP) {
                if (alpha < 0.65F) return 0.0F;
                return DualBladeAnimState.easeInOutCubic(Mth.clamp((alpha - 0.65F) / 0.29F, 0.0F, 1.0F));
            }
            if (st.moveType == DualBladeMoveType.SHADOW_STEP_BACKSTAB
                    || st.moveType == DualBladeMoveType.AIR_2_WHEEL
                    || st.moveType == DualBladeMoveType.DAGGER_DEFLECT_PARRY
                    || st.moveType == DualBladeMoveType.SHADOW_MIRAGE_DODGE) {
                return 1.0F;
            }
        }
        return Mth.clamp(Mth.lerp(partialTick, st.prevLeftReverseGrip, st.leftReverseGrip), 0.0F, 1.0F);
    }

    /** Trọng số cầm ngược tay phải (`0.0` = Forward Grip mặc định, `1.0` = Reverse Grip cho Shadow Cross Block, Low Guard, Backstab X, Air Wheel, Mirage Kneel!). */
    public static float getRightReverseGripWeight(int playerId, float partialTick) {
        DualBladeAnimState st = STATES.get(playerId);
        if (st == null) return 0.0F;
        if (st.isAttackActive(clientTick, partialTick)) {
            float alpha = st.getAttackAlpha(clientTick, partialTick);
            if (st.moveType == DualBladeMoveType.SHADOW_STEP_BACKSTAB) {
                return alpha >= 0.36F ? 1.0F : DualBladeAnimState.easeOutCubic(alpha / 0.36F);
            }
            if (st.moveType == DualBladeMoveType.AIR_2_WHEEL) {
                float fadeOut = alpha > 0.82F ? (1.0F - (alpha - 0.82F) / 0.18F) : 1.0F;
                return Mth.clamp(fadeOut, 0.0F, 1.0F);
            }
            if (st.moveType == DualBladeMoveType.SHADOW_MIRAGE_DODGE) {
                float fadeOut = alpha > 0.82F ? (1.0F - (alpha - 0.82F) / 0.18F) : 1.0F;
                return Mth.clamp(fadeOut, 0.0F, 1.0F);
            }
            return 0.0F;
        }
        return Mth.clamp(Mth.lerp(partialTick, st.prevRightReverseGrip, st.rightReverseGrip), 0.0F, 1.0F);
    }

    public static float getGuardBlend(int playerId, float partialTick) {
        DualBladeAnimState st = STATES.get(playerId);
        if (st == null) return 0.0F;
        float g = st.getGuardBlend(partialTick) * st.getStanceBlend(partialTick);
        return g * g * (3.0F - 2.0F * g);
    }

    public static float getLowGuardBlend(int playerId, float partialTick) {
        DualBladeAnimState st = STATES.get(playerId);
        if (st == null) return 0.0F;
        float lg = st.getLowGuardBlend(partialTick);
        return lg * lg * (3.0F - 2.0F * lg);
    }

    public static float getGuardRecoil(int playerId) {
        DualBladeAnimState st = STATES.get(playerId);
        return st != null ? st.guardRecoil : 0.0F;
    }

    public static void triggerGuardBlockRecoil(int playerId) {
        DualBladeAnimState st = STATES.get(playerId);
        if (st != null) {
            st.guardRecoil = 1.0F;
        }
    }

    public static void clearAll() {
        STATES.clear();
        DualBladeTrailRenderer.clear();
    }

    public static void tickClient(Minecraft mc) {
        clientTick++;
        ClientLevel level = mc.level;
        if (level != lastLevel) {
            lastLevel = level;
            clearAll();
        }
        if (level == null || mc.isPaused()) return;

        for (Player player : level.players()) {
            boolean ready = isDualWieldReady(player);
            DualBladeAnimState st = STATES.get(player.getId());
            if (!ready && st == null) continue;
            if (st == null) {
                st = new DualBladeAnimState();
                st.wasOnGround = player.onGround();
                STATES.put(player.getId(), st);
            }
            st.lastSeenTick = clientTick;
            st.prevStanceBlend = st.stanceBlend;
            st.prevSprintBlend = st.sprintBlend;
            st.prevLeftReverseGrip = st.leftReverseGrip;
            st.prevRightReverseGrip = st.rightReverseGrip;
            st.prevGuardBlend = st.guardBlend;
            st.prevLowGuardBlend = st.lowGuardBlend;
            st.guardRecoil = Math.max(0.0F, st.guardRecoil - 0.24F);

            if (ready) {
                st.stanceBlend = Math.min(1.0F, st.stanceBlend + STANCE_BLEND_IN);
                boolean guarding = player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND
                        && (!st.attacking || st.moveType.isGuardActionMove());
                if (guarding) {
                    st.guardBlend = Math.min(1.0F, st.guardBlend + GUARD_BLEND_IN);
                    if (player.isShiftKeyDown()) {
                        st.lowGuardBlend = Math.min(1.0F, st.lowGuardBlend + GUARD_BLEND_IN);
                    } else {
                        st.lowGuardBlend = Math.max(0.0F, st.lowGuardBlend - GUARD_BLEND_OUT);
                    }
                } else {
                    st.guardBlend = Math.max(0.0F, st.guardBlend - GUARD_BLEND_OUT);
                    st.lowGuardBlend = Math.max(0.0F, st.lowGuardBlend - GUARD_BLEND_OUT);
                }

                boolean movingFast = player.walkAnimation.speed() > 0.20F
                        || player.getDeltaMovement().horizontalDistanceSqr() > 0.006;
                boolean sprintingNow = !guarding && !player.isCrouching() && player.isSprinting() && movingFast;
                if (sprintingNow) {
                    st.sprintGraceUntilTick = clientTick + 5L;
                }
                boolean assassinSprintActive = !guarding && !player.isCrouching()
                        && (sprintingNow || (clientTick <= st.sprintGraceUntilTick && movingFast));
                if (assassinSprintActive) {
                    st.sprintBlend = Math.min(1.0F, st.sprintBlend + IDLE_RUN_TRANSITION_STEP);
                } else {
                    st.sprintBlend = Math.max(0.0F, st.sprintBlend - IDLE_RUN_TRANSITION_STEP);
                }

                // Hiệu ứng hạt bóng tối Shadow Monarch Aura (#5A009D + SQUID_INK / PORTAL) mỗi 5 ticks khi đứng yên cầm song đao!
                if (!isShadowVanished(player.getId())
                        && player.getDeltaMovement().horizontalDistanceSqr() < 0.001
                        && (clientTick % 5L) == 0L) {
                    RandomSource rng = player.getRandom();
                    int count = 1 + rng.nextInt(2); // 1–2 hạt mỗi 5 ticks
                    for (int i = 0; i < count; i++) {
                        double ang = rng.nextDouble() * Math.PI * 2.0;
                        double rad = 0.32 + rng.nextDouble() * 0.28;
                        double px = player.getX() + Math.cos(ang) * rad;
                        double py = player.getY() + 0.08 + rng.nextDouble() * 0.35;
                        double pz = player.getZ() + Math.sin(ang) * rad;
                        double vy = 0.048 + rng.nextDouble() * 0.032; // Bay lơ lửng từ chân lên ngang vai
                        if (i == 0) {
                            level.addParticle(SHADOW_AURA_DUST, px, py, pz, 0.0, vy, 0.0);
                        } else if (rng.nextBoolean()) {
                            level.addParticle(ParticleTypes.SQUID_INK, px, py, pz,
                                    (rng.nextDouble() - 0.5) * 0.015, vy * 0.9, (rng.nextDouble() - 0.5) * 0.015);
                        } else {
                            level.addParticle(ParticleTypes.PORTAL, px, py + 0.55, pz,
                                    (rng.nextDouble() - 0.5) * 0.08, 0.08 + rng.nextDouble() * 0.06, (rng.nextDouble() - 0.5) * 0.08);
                        }
                    }
                }
            } else {
                st.stanceBlend = Math.max(0.0F, st.stanceBlend - STANCE_BLEND_OUT);
                st.sprintBlend = Math.max(0.0F, st.sprintBlend - 0.22F);
                st.guardBlend = Math.max(0.0F, st.guardBlend - GUARD_BLEND_OUT);
                st.lowGuardBlend = Math.max(0.0F, st.lowGuardBlend - GUARD_BLEND_OUT);
                st.attacking = false;
                st.hasTransitionFrom = false;
            }
            st.wasOnGround = player.onGround();

            // Cập nhật mượt góc đảo dao tay trái & tay phải
            float targetLeftRev = 1.0F;
            if (st.attacking && (st.moveType == DualBladeMoveType.COMBO_3
                    || st.moveType == DualBladeMoveType.COMBO_5
                    || st.moveType == DualBladeMoveType.MUTILATION_DROP
                    || st.moveType == DualBladeMoveType.VITAL_STRIKE_RUSH
                    || st.moveType == DualBladeMoveType.AIR_3_METEOR
                    || st.moveType == DualBladeMoveType.PARRY_LETHAL_COUNTER)) {
                targetLeftRev = 0.0F;
            }
            st.leftReverseGrip = stepTowards(st.leftReverseGrip, targetLeftRev, GRIP_FLIP_PER_TICK);

            float targetRightRev = st.guardBlend > 0.12F ? 1.0F : 0.0F;
            if (st.attacking && (st.moveType == DualBladeMoveType.SHADOW_STEP_BACKSTAB
                    || st.moveType == DualBladeMoveType.AIR_2_WHEEL
                    || st.moveType == DualBladeMoveType.SHADOW_MIRAGE_DODGE)) {
                targetRightRev = 1.0F;
            }
            st.rightReverseGrip = stepTowards(st.rightReverseGrip, targetRightRev, GRIP_FLIP_PER_TICK);

            if (st.attacking && (clientTick - st.startTick) >= st.durationTicks + 1.0F) {
                st.attacking = false;
                st.hasTransitionFrom = false;
            }
        }

        if ((clientTick & 31L) == 0L && !STATES.isEmpty()) {
            STATES.entrySet().removeIf(e -> {
                DualBladeAnimState s = e.getValue();
                return (clientTick - s.lastSeenTick) > 60L
                        || (s.stanceBlend <= 0.001F && s.prevStanceBlend <= 0.001F && !s.attacking);
            });
        }
    }

    private static float stepTowards(float current, float target, float step) {
        if (current < target) return Math.min(target, current + step);
        if (current > target) return Math.max(target, current - step);
        return current;
    }

    public static void onComboPacket(ClientLevel level, DualBladeComboPayload payload) {
        DualBladeAnimState st = STATES.computeIfAbsent(payload.playerId(), id -> new DualBladeAnimState());
        st.lastSeenTick = clientTick;
        DualBladeMoveType move = payload.moveType();

        if (payload.hitConnected()) {
            DualBladeTrailRenderer.spawnImpactSparks(
                    new Vec3(payload.hitX(), payload.hitY(), payload.hitZ()), clientTick);
        }

        boolean recentSameOptimistic = st.attacking
                && st.moveType == move
                && (clientTick - st.startTick) <= 2L;

        Entity ent = level.getEntity(payload.playerId());
        if (!recentSameOptimistic) {
            startMove(st, ent instanceof Player p ? p : null, move,
                    payload.durationTicks(), payload.animSpeedMult(), payload.attackYaw(), payload.powerTier());
        } else {
            st.durationTicks = Mth.clamp(payload.durationTicks(), 4.2F, 24.0F);
            st.animSpeedMult = Mth.clamp(payload.animSpeedMult(), 0.5F, 2.5F);
            st.powerTier = payload.powerTier();
        }
    }

    public static void triggerLocalOptimistic(LocalPlayer player, DualBladeMoveType move,
                                              float durationTicks, float speedMult) {
        DualBladeAnimState st = STATES.computeIfAbsent(player.getId(), id -> new DualBladeAnimState());
        st.lastSeenTick = clientTick;
        startMove(st, player, move, durationTicks, speedMult, player.getYRot(), st.powerTier);
    }

    private static void startMove(DualBladeAnimState st, @Nullable Player player, DualBladeMoveType move,
                                  float durationTicks, float animSpeedMult, float attackYaw, int powerTier) {
        boolean chained = st.attacking && (clientTick - st.startTick) < st.durationTicks + 4.0F;
        if (chained && !move.isMutilationPhase() && !move.isGuardActionMove()) {
            st.blendFromPose.copyFrom(st.lastComputedPose);
            st.hasTransitionFrom = true;
        } else {
            st.hasTransitionFrom = false;
        }
        st.attacking = true;
        st.moveType = move;
        st.startTick = clientTick;
        st.durationTicks = Mth.clamp(durationTicks, 4.2F, 24.0F);
        st.animSpeedMult = Mth.clamp(animSpeedMult, 0.5F, 2.5F);
        st.attackYaw = attackYaw;
        st.powerTier = powerTier;

        if (player != null && !move.isMutilationPhase() && move != DualBladeMoveType.SHADOW_MIRAGE_DODGE) {
            DualBladeTrailRenderer.spawnMoveTrail(
                    player.getId(),
                    player.position().add(0.0, player.getBbHeight() * 0.54, 0.0),
                    attackYaw,
                    player.getXRot(),
                    move,
                    st.durationTicks,
                    powerTier,
                    clientTick
            );
        }
    }

    public static float getAttackProgress(int playerId, float partialTick) {
        DualBladeAnimState st = STATES.get(playerId);
        if (st == null || !st.isAttackActive(clientTick, partialTick)) return 0.0F;
        return st.getAttackAlpha(clientTick, partialTick);
    }

    public static DualBladeMoveType getMoveType(int playerId) {
        DualBladeAnimState st = STATES.get(playerId);
        return st != null ? st.moveType : DualBladeMoveType.COMBO_1;
    }

    public static float getSprintBlend(int playerId, float partialTick) {
        DualBladeAnimState st = STATES.get(playerId);
        if (st == null) return 0.0F;
        float s = st.getSprintBlend(partialTick) * st.getStanceBlend(partialTick);
        return s * s * (3.0F - 2.0F * s);
    }

    @Nullable
    public static FullBodyPose evaluatePose(Player player, float partialTick, float limbSwingAmount, float ageInTicks) {
        DualBladeAnimState st = STATES.get(player.getId());
        if (st == null) return null;
        float stance = st.getStanceBlend(partialTick);
        if (stance <= 0.001F) return null;
        float w = stance * stance * (3.0F - 2.0F * stance);

        FullBodyPose pose = st.reusablePose;
        pose.reset();

        // === 1. SHADOW MONARCH IDLE STANCE (ASYMMETRICAL LOW-CENTER, LOOP 2.0s / 40 TICKS EASE-IN-OUT-SINE) ===
        // Mốc 0.0s -> 1.0s (breathSine = 1.0) -> 2.0s (breathSine = 0.0):
        // Body Y -1.5u (-0.4u nhịp thở), Body Pitch +10° (+2° nhịp thở), Body Yaw -25°;
        // Head bù trừ Pitch -8°, Yaw +22°, Roll +3°; Hai chân nhấc Pos Y +1.5u (+0.4u) dính chặt mặt đất!
        float breathPhase = (ageInTicks % 40.0F) / 40.0F;
        float breathSine = 0.5F - 0.5F * Mth.cos(breathPhase * Mth.TWO_PI); // EaseInOutSine 0 -> 1 -> 0 trong 2.0s!
        float walkSpeed = player.walkAnimation.speed(partialTick);
        float moveWeight = Mth.clamp(walkSpeed * 1.35F, 0.0F, 1.0F);
        float walkPhase = player.walkAnimation.position(partialTick);
        float strideSway = Mth.sin(walkPhase * 0.6662F) * moveWeight;
        float strideBob = Math.abs(Mth.cos(walkPhase * 0.6662F)) * 0.020F * moveWeight;
        float rawSprint = st.getSprintBlend(partialTick);
        float sprint = rawSprint * rawSprint * (3.0F - 2.0F * rawSprint);

        float dropUnits = (Mth.lerp(moveWeight, 1.5F, 0.85F) + 0.4F * breathSine * (1.0F - moveWeight * 0.5F))
                * (1.0F - sprint);
        float bodyYaw = Mth.lerp(moveWeight, -0.4363F, -0.1745F) * (1.0F - sprint); // Yaw -25° khi đứng chờ

        pose.rootYawDeg = 0.0F;
        pose.rootPitchDeg = 0.0F;
        pose.rootTranslateY = (-dropUnits / 16.0F + strideBob) * w;

        pose.bodyX = (0.1745F + 0.0349F * breathSine) * w; // Pitch +10° (+2° tại mốc 1.0s)
        pose.bodyY = (bodyYaw + strideSway * 0.08F) * w;   // Yaw -25° nghiêng sát thủ sang trái
        pose.headAddX = -0.1396F * w;                      // Head Pitch -8° nhìn thẳng mục tiêu
        pose.headAddY = (-bodyYaw * (22.0F / 25.0F) - strideSway * 0.06F) * w; // Head Yaw +22° bù trừ thân
        pose.headAddZ = 0.0524F * (1.0F - sprint) * w;     // Head Roll +3° nghiêng lạnh lùng

        // Giữ 2 khớp vai bám liền thân khi xoay Body Yaw -25° (công thức gốc Vanilla HumanoidModel)
        float shoulderTrack = (1.0F - sprint) * w;
        pose.rightArmPosX = (-5.0F * Mth.cos(pose.bodyY) + 5.0F) * shoulderTrack;
        pose.rightArmPosZ = (5.0F * Mth.sin(pose.bodyY)) * shoulderTrack;
        pose.leftArmPosX = (5.0F * Mth.cos(pose.bodyY) - 5.0F) * shoulderTrack;
        pose.leftArmPosZ = (-5.0F * Mth.sin(pose.bodyY)) * shoulderTrack;

        // Tay phải – Cầm thuận mở góc (Pitch -35°, Yaw -10°, Roll +18° +3° nhịp thở -> hoàn toàn ngoài cơ thể)
        pose.rightArmX = (-0.6109F + strideSway * 0.14F) * w;
        pose.rightArmY = (-0.1745F + strideSway * 0.04F) * w;
        pose.rightArmZ = (0.3142F + 0.0524F * breathSine) * w;
        pose.rightElbowX = (-0.21F - 0.03F * breathSine) * w;
        pose.rightBladePitchDeg = 0.0F;
        pose.rightBladeRollDeg = 0.0F;
        pose.rightBladeYawDeg = 0.0F;

        // Tay trái – Cầm ngược tách bắp tay (Pitch +22°, Yaw +15°, Roll -22° -3° nhịp thở, Tool_L = 0° -> 0 xuyên vai/bắp tay!)
        pose.leftArmX = (0.3840F - strideSway * 0.16F) * w;
        pose.leftArmY = (0.2618F - strideSway * 0.04F) * w;
        pose.leftArmZ = (-0.3840F - 0.0524F * breathSine) * w;
        pose.leftElbowX = (-0.14F + 0.02F * breathSine) * w;
        pose.leftBladePitchDeg = 0.0F;
        pose.leftBladeRollDeg = 0.0F;
        pose.leftBladeYawDeg = 0.0F;

        // Trục chân mở rộng thế đứng & nhấc Position Y lên +1.5u (+0.4u nhịp thở) để bàn chân dính chặt mặt đất!
        float idleLeg = Mth.clamp(1.0F - moveWeight * 1.25F, 0.0F, 1.0F) * (1.0F - sprint) * w;
        float groundCompY = -dropUnits * w; // ModelPart +Y hướng xuống -> giá trị âm nhấc chân lên trên bù trừ Body Y!
        pose.leftLegX = -0.2793F * idleLeg; // Pitch -16°
        pose.leftLegY = -0.1745F * idleLeg; // Yaw -10°
        pose.leftLegZ = 0.0F;
        pose.leftLegPosY = groundCompY;
        pose.leftLegPosZ = -1.0F * idleLeg; // Position Z: -1.0
        pose.leftKneeX = 0.21F;

        pose.rightLegX = 0.3142F * idleLeg; // Pitch +18°
        pose.rightLegY = 0.2618F * idleLeg; // Yaw +15°
        pose.rightLegZ = 0.0F;
        pose.rightLegPosY = groundCompY;
        pose.rightLegPosZ = 1.0F * idleLeg; // Position Z: +1.0
        pose.rightKneeX = 0.24F;

        pose.armWeight = w;
        pose.elbowWeight = w;
        pose.legWeight = idleLeg * 0.98F;
        pose.kneeWeight = idleLeg * 0.94F;

        // === 1B. DÁNG CHẠY SÁT THỦ SUNG JIN-WOO (ASSASSIN SPRINT / RUN — CHUYỂN MƯỢT 4 TICKS / 0.20s) ===
        // Body Pitch +22° (+0.3840 rad), Head Pitch -18° (-0.3142 rad), Body Y -2.0u (-0.125F),
        // RightArm & LeftArm kéo thẳng sau lưng Pitch +45° (+0.7854 rad), Roll ±15° (±0.2618 rad), 2 lưỡi dao xuôi hẳn về phía sau!
        if (sprint > 0.001F) {
            float s = sprint;
            float runBob = strideBob * 1.25F;
            float runSway = strideSway * 0.08F;

            pose.rootTranslateY = Mth.lerp(s, pose.rootTranslateY, (-0.1250F + runBob) * w); // Body Y: -2.0 units!
            pose.rootYawDeg = Mth.lerp(s, pose.rootYawDeg, 0.0F);
            pose.rootPitchDeg = Mth.lerp(s, pose.rootPitchDeg, -4.0F * w);

            pose.bodyX = Mth.lerp(s, pose.bodyX, 0.3840F * w);          // Body Pitch +22°!
            pose.bodyY = Mth.lerp(s, pose.bodyY, runSway * w);
            pose.headAddX = Mth.lerp(s, pose.headAddX, -0.3142F * w);   // Head Pitch -18° nhìn thẳng!
            pose.headAddY = Mth.lerp(s, pose.headAddY, -runSway * 0.5F * w);
            pose.headAddZ = Mth.lerp(s, pose.headAddZ, 0.0F);

            // Hai tay kéo thẳng sau lưng (Pitch +45° = +0.7854 rad, Roll ±15° = ±0.2618 rad), duỗi thẳng khuỷu!
            pose.rightArmX = Mth.lerp(s, pose.rightArmX, (0.7854F + runBob * 1.1F + runSway * 0.5F) * w);
            pose.rightArmY = Mth.lerp(s, pose.rightArmY, 0.0F);
            pose.rightArmZ = Mth.lerp(s, pose.rightArmZ, (0.2618F + 0.015F * breathSine) * w);
            pose.rightElbowX = Mth.lerp(s, pose.rightElbowX, 0.0F);

            pose.leftArmX = Mth.lerp(s, pose.leftArmX, (0.7854F + runBob * 1.1F - runSway * 0.5F) * w);
            pose.leftArmY = Mth.lerp(s, pose.leftArmY, 0.0F);
            pose.leftArmZ = Mth.lerp(s, pose.leftArmZ, (-0.2618F - 0.015F * breathSine) * w);
            pose.leftElbowX = Mth.lerp(s, pose.leftElbowX, 0.0F);

            // Hai lưỡi đoản đao xoay quanh đúng tâm chuôi xuôi thẳng đối xứng về phía sau lưng (0 xuyên vai/tay)!
            pose.rightBladePitchDeg = Mth.lerp(s, pose.rightBladePitchDeg, -130.0F * w);
            pose.rightBladeRollDeg = 0.0F;
            pose.rightBladeYawDeg = 0.0F;

            pose.leftBladePitchDeg = Mth.lerp(s, pose.leftBladePitchDeg, 60.0F * w);
            pose.leftBladeRollDeg = 0.0F;
            pose.leftBladeYawDeg = 0.0F;
        }

        // === 2. CÁC POSE ĐỠ TĨNH (SHADOW CROSS BLOCK & LOW REVERSE SWEEP GUARD) ===
        float guard = getGuardBlend(player.getId(), partialTick);
        if (guard > 0.001F && !st.isAttackActive(clientTick, partialTick)) {
            float lowGuard = getLowGuardBlend(player.getId(), partialTick);
            applyAssassinGuardPose(pose, guard, lowGuard, st.guardRecoil, moveWeight, w);
            st.lastComputedPose.copyFrom(pose);
            return pose;
        }

        if (!st.isAttackActive(clientTick, partialTick)) {
            st.lastComputedPose.copyFrom(pose);
            return pose;
        }

        st.idleStancePose.copyFrom(pose);

        float alpha = st.getAttackAlpha(clientTick, partialTick);
        float runDamp = 1.0F - moveWeight * 0.40F;

        pose.isAttacking = true;
        pose.armWeight = 1.0F;
        pose.elbowWeight = 1.0F;
        pose.legWeight = w * Mth.clamp(1.0F - moveWeight * 1.15F, 0.0F, 1.0F);
        pose.kneeWeight = pose.legWeight;
        pose.headAddZ = 0.0F;
        pose.rightArmPosX = 0.0F;
        pose.rightArmPosZ = 0.0F;
        pose.leftArmPosX = 0.0F;
        pose.leftArmPosZ = 0.0F;
        pose.rightLegPosY = 0.0F;
        pose.rightLegPosZ = 0.0F;
        pose.leftLegPosY = 0.0F;
        pose.leftLegPosZ = 0.0F;
        pose.rightBladePitchDeg = 0.0F;
        pose.rightBladeRollDeg = 0.0F;
        pose.rightBladeYawDeg = 0.0F;
        pose.leftBladePitchDeg = 0.0F;
        pose.leftBladeRollDeg = 0.0F;
        pose.leftBladeYawDeg = 0.0F;

        switch (st.moveType) {
            case COMBO_1 -> applyHit1RightQuickSlash(pose, alpha, w, runDamp);
            case COMBO_2 -> applyHit2LeftReverseUppercut(pose, alpha, w, runDamp);
            case COMBO_3 -> applyHit3TwinVitalStrike(pose, alpha, w, runDamp);
            case COMBO_4 -> applyHit4ShadowSpinSlash360(pose, alpha, w, runDamp);
            case COMBO_5 -> applyHit5RulersAuthoritySlam(pose, alpha, w, runDamp, moveWeight);
            case MUTILATION_VANISH -> applyMutilationVanish(pose, alpha, w);
            case MUTILATION_BLITZ -> applyMutilationBlitzHidden(pose, alpha, w);
            case MUTILATION_DROP -> applyMutilationExecutionDrop(pose, alpha, w);
            case VITAL_STRIKE_RUSH -> applyVitalStrikeRush(pose, alpha, w, runDamp);
            case SHADOW_STEP_BACKSTAB -> applyShadowStepBackstab(pose, alpha, w);
            case RULERS_DAGGER_TOSS -> applyRulersDaggerToss(pose, alpha, w, runDamp);
            case AIR_1_SPIN -> applyAir1SpinSlash(pose, alpha, w);
            case AIR_2_WHEEL -> applyAir2ShadowWheel(pose, alpha, w);
            case AIR_3_METEOR -> applyAir3BlackMeteor(pose, alpha, w);
            case DAGGER_DEFLECT_PARRY -> applyDaggerDeflectParry(pose, alpha, w);
            case SHADOW_MIRAGE_DODGE -> applyShadowMirageDodge(pose, alpha, w);
            case PARRY_LETHAL_COUNTER -> applyParryLethalCounter(pose, alpha, w, runDamp);
        }

        // Cross-fade đầu/cuối mượt cho đòn đánh (trừ đòn có biến mất/xoay toàn vòng)
        boolean smoothEdges = !st.moveType.isMutilationPhase()
                && st.moveType != DualBladeMoveType.SHADOW_STEP_BACKSTAB
                && st.moveType != DualBladeMoveType.SHADOW_MIRAGE_DODGE;
        if (smoothEdges) {
            if (st.moveType != DualBladeMoveType.COMBO_4 && st.moveType != DualBladeMoveType.AIR_2_WHEEL && alpha < 0.12F) {
                float enterT = DualBladeAnimState.easeOutCubic(alpha / 0.12F);
                pose.blendFrom(st.hasTransitionFrom ? st.blendFromPose : st.idleStancePose, enterT);
            } else if (alpha > 0.80F && st.moveType != DualBladeMoveType.AIR_3_METEOR) {
                float backT = DualBladeAnimState.easeInOutCubic((alpha - 0.80F) / 0.20F);
                pose.blendFrom(st.idleStancePose, 1.0F - backT);
                pose.isAttacking = true;
            }
        }

        st.lastComputedPose.copyFrom(pose);
        return pose;
    }

    /**
     * **Pose 1 — Shadow Cross Block (Đỡ Trực Diện Chữ X Cầm Ngược)** & **Pose 4 — Low Reverse Sweep Guard (`Shift + Giữ RMB`)**:
     * - Cross Block: `Body Y -3.0u` (`-0.1875`), gù thủ `Pitch +18°`, 2 cẳng tay chữ X trước mặt (`Pitch -100°`, `Yaw ±35°`), **CẢ 2 DAO CẦM NGƯỢC** gạt trượt dọc cẳng tay!
     * - Low Sweep Guard: `Body Y -4.5u` (`-0.2813`), chân phải xoạc ngang, 2 dao cầm ngược chúc xuống (`Pitch +35°`) bắt chéo trước đầu gối!
     */
    private static void applyAssassinGuardPose(FullBodyPose p, float guard, float lowGuard, float recoil,
                                               float moveWeight, float w) {
        float kick = recoil > 0.01F ? Mth.sin(recoil * Mth.PI) : 0.0F;
        float low = lowGuard;

        // Shadow Cross Block (low=0) -> Low Reverse Sweep Guard (low=1)
        float rootY = Mth.lerp(low, -0.1875F, -0.2813F); // -3.0u -> -4.5u!
        float rootYaw = Mth.lerp(low, 6.0F, -14.0F);
        float bodyX = Mth.lerp(low, 0.3142F, 0.480F);   // Pitch +18° -> +27.5°!
        float headX = Mth.lerp(low, -0.20F, -0.32F);

        // Cross Block: 2 cẳng tay chữ X trước mặt (Pitch -100° = -1.745 rad, Yaw ±35° = ±0.611 rad)
        // Low Guard: 2 đoản đao cầm ngược chúc xuống (Pitch +35° = +0.611 rad tổng -> tay hạ chéo trước đầu gối!)
        float rArmX = Mth.lerp(low, -1.18F - kick * 0.14F, -0.46F + kick * 0.10F);
        float rArmY = Mth.lerp(low, -0.6109F, -0.58F);
        float rArmZ = Mth.lerp(low, 0.24F, 0.18F);
        float rElbX = Mth.lerp(low, -0.56F, -0.22F);

        float lArmX = Mth.lerp(low, -1.18F - kick * 0.14F, -0.46F + kick * 0.10F);
        float lArmY = Mth.lerp(low, 0.6109F, 0.58F);
        float lArmZ = Mth.lerp(low, -0.24F, -0.18F);
        float lElbX = Mth.lerp(low, -0.56F, -0.22F);

        p.rootTranslateY = Mth.lerp(guard, p.rootTranslateY, rootY * w);
        p.rootYawDeg = Mth.lerp(guard, p.rootYawDeg, rootYaw * w);
        p.rootPitchDeg = Mth.lerp(guard, p.rootPitchDeg, (-6.0F - low * 6.0F) * w);
        p.bodyX = Mth.lerp(guard, p.bodyX, bodyX * w);
        p.bodyY = Mth.lerp(guard, p.bodyY, (low * 0.16F) * w);
        p.headAddX = Mth.lerp(guard, p.headAddX, headX * w);
        p.headAddY = Mth.lerp(guard, p.headAddY, (-rootYaw * Mth.DEG_TO_RAD * 0.72F) * w);
        p.headAddZ = Mth.lerp(guard, p.headAddZ, 0.0F);

        p.rightArmX = Mth.lerp(guard, p.rightArmX, rArmX * w);
        p.rightArmY = Mth.lerp(guard, p.rightArmY, rArmY * w);
        p.rightArmZ = Mth.lerp(guard, p.rightArmZ, rArmZ * w);
        p.rightArmPosX = Mth.lerp(guard, p.rightArmPosX, 0.0F);
        p.rightArmPosZ = Mth.lerp(guard, p.rightArmPosZ, 0.0F);
        p.rightElbowX = Mth.lerp(guard, p.rightElbowX, rElbX * w);

        p.leftArmX = Mth.lerp(guard, p.leftArmX, lArmX * w);
        p.leftArmY = Mth.lerp(guard, p.leftArmY, lArmY * w);
        p.leftArmZ = Mth.lerp(guard, p.leftArmZ, lArmZ * w);
        p.leftArmPosX = Mth.lerp(guard, p.leftArmPosX, 0.0F);
        p.leftArmPosZ = Mth.lerp(guard, p.leftArmPosZ, -0.55F * w); // Chống Z-fighting khi 2 lưỡi dao bắt chéo sát nhau!
        p.leftElbowX = Mth.lerp(guard, p.leftElbowX, lElbX * w);
        p.rightLegPosY = Mth.lerp(guard, p.rightLegPosY, 0.0F);
        p.rightLegPosZ = Mth.lerp(guard, p.rightLegPosZ, 0.0F);
        p.leftLegPosY = Mth.lerp(guard, p.leftLegPosY, 0.0F);
        p.leftLegPosZ = Mth.lerp(guard, p.leftLegPosZ, 0.0F);

        // Hai lưỡi dao cầm ngược hướng chéo ra ngoài dọc theo cẳng tay (Cross Block) / chúc mũi xuống trước gối (Low Sweep Guard)
        p.rightBladePitchDeg = Mth.lerp(guard, p.rightBladePitchDeg, Mth.lerp(low, 16.0F, 35.0F) * w);
        p.rightBladeRollDeg = Mth.lerp(guard, p.rightBladeRollDeg, Mth.lerp(low, 22.0F, 18.0F) * w);
        p.leftBladePitchDeg = Mth.lerp(guard, p.leftBladePitchDeg, Mth.lerp(low, 16.0F, 35.0F) * w);
        p.leftBladeRollDeg = Mth.lerp(guard, p.leftBladeRollDeg, Mth.lerp(low, -22.0F, -18.0F) * w);

        // Chân trụ thủ linh hoạt (khi Low Sweep Guard: chân phải xoạc ngang cực thấp!)
        float legOverride = Math.max(Mth.clamp(1.0F - moveWeight * 1.15F, 0.0F, 1.0F), low * 0.92F) * guard * w;
        if (legOverride > 0.01F) {
            p.leftLegX = Mth.lerp(low, -0.52F, -0.84F) * w;
            p.leftLegZ = Mth.lerp(low, -0.18F, -0.22F) * w;
            p.leftKneeX = Mth.lerp(low, 0.68F, 1.18F);

            p.rightLegX = Mth.lerp(low, 0.56F, 0.32F) * w;
            p.rightLegZ = Mth.lerp(low, 0.18F, 0.66F) * w; // Chân phải xoạc ngang rõ nét!
            p.rightKneeX = Mth.lerp(low, 0.68F, 0.80F);

            p.legWeight = Math.max(p.legWeight, legOverride);
            p.kneeWeight = Math.max(p.kneeWeight, legOverride);
        }
    }

    // ==================== 5-HIT SHADOW ASSASSIN COMBO ====================

    private static void applyHit1RightQuickSlash(FullBodyPose p, float alpha, float w, float runDamp) {
        float exp = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.65F, 0.0F, 1.0F));
        float rootYaw = Mth.lerp(exp, -18.0F, 35.0F) * (0.72F + 0.28F * runDamp);

        p.rootYawDeg = rootYaw * w;
        p.rootPitchDeg = (-10.0F * runDamp) * w;
        p.rootRollDeg = (-7.0F * exp * runDamp) * w;
        p.rootTranslateY = (-0.1563F * runDamp) * w;

        p.bodyX = 0.28F * w;
        p.bodyY = Mth.lerp(exp, 0.20F, -0.34F) * w;
        p.headAddX = -0.18F * w;
        p.headAddY = Mth.clamp(-rootYaw * Mth.DEG_TO_RAD * 0.75F, -0.80F, 0.80F) * w;

        p.rightArmX = Mth.lerp(exp, -1.78F, -1.16F) * w;
        p.rightArmY = Mth.lerp(exp, 0.68F, -1.12F) * w;
        p.rightArmZ = Mth.lerp(exp, 0.86F, 0.28F) * w;
        p.rightElbowX = Mth.lerp(exp, -0.44F, -0.20F) * w;
        p.rightBladePitchDeg = -58.0F * w;
        p.rightBladeRollDeg = 68.0F * w;

        p.leftArmX = 0.56F * w;
        p.leftArmY = 0.16F * w;
        p.leftArmZ = -0.42F * w;
        p.leftElbowX = -0.34F * w;

        p.leftLegX = -0.52F * w;
        p.leftKneeX = 0.58F;
        p.rightLegX = 0.62F * w;
        p.rightKneeX = 0.62F;
        p.firstPersonCameraRollDeg = -2.4F * exp * w;
    }

    private static void applyHit2LeftReverseUppercut(FullBodyPose p, float alpha, float w, float runDamp) {
        float exp = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.66F, 0.0F, 1.0F));
        float rootYaw = Mth.lerp(exp, 26.0F, -40.0F) * (0.72F + 0.28F * runDamp);

        p.rootYawDeg = rootYaw * w;
        p.rootPitchDeg = (-5.0F * runDamp) * w;
        p.rootRollDeg = (9.0F * exp * runDamp) * w;
        p.rootTranslateY = (-0.0625F * runDamp) * w;

        p.bodyX = 0.18F * w;
        p.bodyY = Mth.lerp(exp, -0.26F, 0.38F) * w;
        p.headAddX = -0.14F * w;
        p.headAddY = Mth.clamp(-rootYaw * Mth.DEG_TO_RAD * 0.72F, -0.82F, 0.82F) * w;

        p.leftArmX = Mth.lerp(exp, 0.42F, -1.96F) * w;
        p.leftArmY = Mth.lerp(exp, -0.40F, 0.96F) * w;
        p.leftArmZ = Mth.lerp(exp, -0.58F, -0.18F) * w;
        p.leftElbowX = Mth.lerp(exp, -0.68F, -0.28F) * w;
        p.leftBladePitchDeg = 22.0F * w;
        p.leftBladeRollDeg = -58.0F * w;
        p.leftBladeYawDeg = 18.0F * w;

        p.rightArmX = 0.46F * w;
        p.rightArmY = -0.18F * w;
        p.rightArmZ = 0.38F * w;
        p.rightElbowX = -0.32F * w;

        p.leftLegX = 0.44F * w;
        p.leftKneeX = 0.48F;
        p.rightLegX = -0.46F * w;
        p.rightKneeX = 0.50F;
        p.firstPersonCameraRollDeg = 2.6F * exp * w;
    }

    private static void applyHit3TwinVitalStrike(FullBodyPose p, float alpha, float w, float runDamp) {
        float thrustR = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.46F, 0.0F, 1.0F));
        float thrustL = DualBladeAnimState.easeOutExpo(Mth.clamp((alpha - 0.44F) / 0.42F, 0.0F, 1.0F));
        float retractR = DualBladeAnimState.easeOutCubic(Mth.clamp((alpha - 0.48F) / 0.34F, 0.0F, 1.0F));

        float rootYaw = Mth.lerp(thrustL, 22.0F * thrustR, -24.0F) * (0.76F + 0.24F * runDamp);
        p.rootYawDeg = rootYaw * w;
        p.rootPitchDeg = (-12.0F * runDamp) * w;
        p.rootTranslateY = (-0.2188F * runDamp) * w;

        p.bodyX = 0.38F * w;
        p.bodyY = Mth.lerp(thrustL, -0.22F * thrustR, 0.24F) * w;
        p.headAddX = -0.24F * w;
        p.headAddY = Mth.clamp(-rootYaw * Mth.DEG_TO_RAD * 0.72F, -0.68F, 0.68F) * w;

        float rExt = thrustR * (1.0F - 0.45F * retractR);
        p.rightArmX = Mth.lerp(rExt, -0.45F, -1.52F) * w;
        p.rightArmY = Mth.lerp(rExt, -0.22F, -0.06F) * w;
        p.rightArmZ = Mth.lerp(rExt, 0.24F, 0.06F) * w;
        p.rightArmPosZ = (-2.4F * rExt) * w;
        p.rightElbowX = Mth.lerp(rExt, -0.95F, -0.08F) * w;
        p.rightBladePitchDeg = -78.0F * w;
        p.rightBladeRollDeg = 8.0F * w;

        p.leftArmX = Mth.lerp(thrustL, -0.42F, -1.54F) * w;
        p.leftArmY = Mth.lerp(thrustL, 0.24F, 0.08F) * w;
        p.leftArmZ = Mth.lerp(thrustL, -0.26F, -0.06F) * w;
        p.leftArmPosZ = (-2.6F * thrustL) * w;
        p.leftElbowX = Mth.lerp(thrustL, -1.02F, -0.08F) * w;
        p.leftBladePitchDeg = -78.0F * w;
        p.leftBladeRollDeg = -8.0F * w;

        p.leftLegX = -0.68F * w;
        p.leftKneeX = 0.82F;
        p.rightLegX = 0.78F * w;
        p.rightKneeX = 0.76F;
        p.firstPersonCameraRollDeg = (thrustL > 0.1F ? 1.8F : -1.8F) * w;
    }

    private static void applyHit4ShadowSpinSlash360(FullBodyPose p, float alpha, float w, float runDamp) {
        float spin = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.84F, 0.0F, 1.0F));
        float env = alpha < 0.82F ? 1.0F : (1.0F - DualBladeAnimState.easeInOutCubic((alpha - 0.82F) / 0.18F));

        p.rootYawDeg = (-40.0F - 360.0F * spin) * w;
        p.rootPitchDeg = (-10.0F * runDamp * env) * w;
        p.rootRollDeg = (-8.0F * Mth.sin(spin * Mth.TWO_PI) * runDamp * env) * w;
        p.rootTranslateY = (-0.165F * runDamp * env) * w;

        p.bodyX = (0.28F * env) * w;
        p.bodyY = (0.18F * env) * w;
        p.headAddX = (-0.18F * env) * w;

        p.rightArmX = -1.36F * w;
        p.rightArmY = -0.18F * w;
        p.rightArmZ = 1.42F * w;
        p.rightElbowX = -0.18F * w;

        p.leftArmX = -1.32F * w;
        p.leftArmY = 0.22F * w;
        p.leftArmZ = -1.42F * w;
        p.leftElbowX = -0.18F * w;

        p.rightBladePitchDeg = -70.0F * w;
        p.rightBladeRollDeg = 82.0F * w;
        p.leftBladePitchDeg = 14.0F * w;
        p.leftBladeRollDeg = -74.0F * w;
        p.leftBladeYawDeg = 16.0F * w;

        p.leftLegX = -0.58F * w;
        p.leftKneeX = 0.66F;
        p.rightLegX = 0.58F * w;
        p.rightKneeX = 0.66F;
        p.firstPersonCameraRollDeg = -3.4F * Mth.sin(spin * Mth.TWO_PI) * env * w;
    }

    private static void applyHit5RulersAuthoritySlam(FullBodyPose p, float alpha, float w, float runDamp, float moveWeight) {
        float leapPhase = Mth.clamp(alpha / 0.44F, 0.0F, 1.0F);
        float leapArc = Mth.sin(leapPhase * Mth.PI);
        float windup = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.34F, 0.0F, 1.0F));
        float slam = alpha < 0.34F
                ? 0.0F
                : DualBladeAnimState.easeOutExpo(Mth.clamp((alpha - 0.34F) / 0.32F, 0.0F, 1.0F));

        p.rootTranslateY = (0.1563F * leapArc - 0.175F * runDamp * slam) * w;
        p.rootYawDeg = Mth.lerp(slam, -16.0F * windup, 10.0F) * w;
        p.rootPitchDeg = (10.0F * leapArc * (1.0F - slam) - 18.0F * slam) * w;
        p.rootRollDeg = (-12.0F * leapArc * (1.0F - slam)) * w;

        p.bodyX = (-0.12F * leapArc * (1.0F - slam) + 0.40F * slam) * w;
        p.bodyY = Mth.lerp(slam, -0.14F, 0.10F) * w;
        p.headAddX = (-0.16F * slam) * w;

        float armX = Mth.lerp(slam, -2.705F * windup, -0.78F);
        float armZ = Mth.lerp(slam, 0.42F * windup, -0.34F);
        float armY = Mth.lerp(slam, -0.24F * windup, -0.96F);
        float elbowX = Mth.lerp(slam, -0.24F, -0.36F);

        p.rightArmX = armX * w;
        p.rightArmY = armY * w;
        p.rightArmZ = armZ * w;
        p.rightElbowX = elbowX * w;

        p.leftArmX = armX * w;
        p.leftArmY = -armY * w;
        p.leftArmZ = -armZ * w;
        p.leftElbowX = elbowX * w;

        p.rightBladePitchDeg = Mth.lerp(slam, -22.0F, -64.0F) * w;
        p.rightBladeRollDeg = (48.0F * slam) * w;
        p.leftBladePitchDeg = Mth.lerp(slam, -22.0F, -64.0F) * w;
        p.leftBladeRollDeg = (-48.0F * slam) * w;

        p.legWeight = w * Math.max(leapArc * 0.90F, Mth.clamp(1.0F - moveWeight * 1.15F, 0.0F, 1.0F));
        p.kneeWeight = p.legWeight;
        p.leftLegX = Mth.lerp(slam, -0.96F * leapArc, -0.58F) * w;
        p.leftKneeX = Mth.lerp(slam, 1.18F, 0.72F);
        p.rightLegX = Mth.lerp(slam, 0.42F * leapArc, 0.68F) * w;
        p.rightKneeX = Mth.lerp(slam, 0.88F, 0.72F);
        p.firstPersonCameraRollDeg = 2.8F * Mth.sin(Mth.clamp((alpha - 0.30F) / 0.45F, 0.0F, 1.0F) * Mth.PI) * w;
    }

    // ==================== 4 NHÁNH COMBO MỞ RỘNG ====================

    /**
     * **Nhánh 1 — Vital Strike Rush (`0.75s` / `15.5t`)**:
     * - `0.00–0.19` (`0.00–0.14s`): Hạ cực thấp (`Body Y -3.5u`), `Pitch +25°`, xoay vai trái (`Yaw -30°`), kéo 2 dao sát sườn (`Pitch -90°`).
     * - `0.19–0.73` (`0.14–0.55s`): Chu kỳ đảo tay tốc độ cao (`0.07s`/nhịp, 6 nhịp): `RightArm Z -4.5u` thì `LeftArm Z +2.0u` và đảo ngược!
     * - `0.73–1.00` (`0.55–0.75s`): Đâm kép 2 tay cực mạnh đẩy lùi mục tiêu!
     */
    private static void applyVitalStrikeRush(FullBodyPose p, float alpha, float w, float runDamp) {
        p.rootTranslateY = (-0.2188F * runDamp) * w; // Body Y -3.5u!
        p.rootPitchDeg = (-12.0F * runDamp) * w;
        p.bodyX = 0.4363F * w; // Pitch +25°!
        p.headAddX = -0.26F * w;

        p.leftLegX = -0.68F * w;
        p.leftKneeX = 0.82F;
        p.rightLegX = 0.78F * w;
        p.rightKneeX = 0.78F;

        if (alpha < 0.19F) {
            float coil = DualBladeAnimState.easeOutCubic(alpha / 0.19F);
            p.rootYawDeg = (30.0F * coil) * w; // Blockbench Yaw -30° -> +30°!
            p.bodyY = (-0.28F * coil) * w;
            p.headAddY = (-0.42F * coil) * w;

            p.rightArmX = -0.42F * w;
            p.rightArmY = -0.18F * w;
            p.rightArmZ = 0.24F * w;
            p.rightElbowX = -1.15F * w;
            p.rightArmPosZ = 1.8F * coil;

            p.leftArmX = -0.42F * w;
            p.leftArmY = 0.18F * w;
            p.leftArmZ = -0.24F * w;
            p.leftElbowX = -1.15F * w;
            p.leftArmPosZ = 1.8F * coil;

            p.rightBladePitchDeg = -82.0F * w;
            p.leftBladePitchDeg = -82.0F * w;
            return;
        }

        if (alpha < 0.73F) {
            // 6 nhịp đâm luân phiên siêu tốc (0.07s/nhịp): Z -4.5u <-> +2.0u!
            float flurryT = (alpha - 0.19F) / 0.54F;
            float wave = Mth.sin(flurryT * Mth.TWO_PI * 3.0F); // 6 cực trị đâm phải–trái liên tiếp!
            float rPunch = Mth.clamp(wave * 0.5F + 0.5F, 0.0F, 1.0F);
            float lPunch = 1.0F - rPunch;

            p.rootYawDeg = (wave * 18.0F) * w;
            p.bodyY = (-wave * 0.22F) * w;
            p.headAddY = (-wave * 0.24F) * w;

            p.rightArmX = Mth.lerp(rPunch, -0.52F, -1.56F) * w;
            p.rightArmY = -0.10F * w;
            p.rightArmZ = 0.12F * w;
            p.rightElbowX = Mth.lerp(rPunch, -1.04F, -0.06F) * w;
            p.rightArmPosZ = Mth.lerp(rPunch, 2.0F, -4.5F) * w;

            p.leftArmX = Mth.lerp(lPunch, -0.52F, -1.56F) * w;
            p.leftArmY = 0.10F * w;
            p.leftArmZ = -0.12F * w;
            p.leftElbowX = Mth.lerp(lPunch, -1.04F, -0.06F) * w;
            p.leftArmPosZ = Mth.lerp(lPunch, 2.0F, -4.5F) * w;

            p.rightBladePitchDeg = -84.0F * w;
            p.leftBladePitchDeg = -84.0F * w;
            p.firstPersonCameraRollDeg = (wave * 2.2F) * w;
            return;
        }

        // GĐ 3 (0.55–0.75s): Đâm kép 2 tay cực mạnh đẩy lùi!
        float fin = DualBladeAnimState.easeOutExpo(Mth.clamp((alpha - 0.73F) / 0.18F, 0.0F, 1.0F));
        p.rootYawDeg = 0.0F;
        p.bodyY = 0.0F;
        p.rightArmX = -1.58F * w;
        p.rightArmY = -0.14F * w;
        p.rightArmZ = 0.08F * w;
        p.rightElbowX = -0.05F * w;
        p.rightArmPosZ = (-4.8F * fin) * w;

        p.leftArmX = -1.58F * w;
        p.leftArmY = 0.14F * w;
        p.leftArmZ = -0.08F * w;
        p.leftElbowX = -0.05F * w;
        p.leftArmPosZ = (-4.8F * fin) * w;

        p.rightBladePitchDeg = -84.0F * w;
        p.leftBladePitchDeg = -84.0F * w;
        p.fovOffsetDeg = (5.5F * fin) * w;
    }

    /**
     * **Nhánh 2 — Shadow Step Backstab (`0.30s`)**:
     * - `0.00–0.42`: Cúi gập (`Pitch +30°`, `Body Y -4.0u`), bật tàng hình Stealth.
     * - `0.42–1.00`: Xuất hiện sau lưng mục tiêu — 2 tay **Reverse Grip** vung ngang từ ngoài vào trong cắt chữ X sắc lẹm ngang cổ/vai!
     */
    private static void applyShadowStepBackstab(FullBodyPose p, float alpha, float w) {
        if (alpha < 0.42F) {
            float fold = DualBladeAnimState.easeOutCubic(alpha / 0.42F);
            p.rootTranslateY = (-0.250F * fold) * w; // Body Y -4.0u
            p.bodyX = (0.5236F * fold) * w;          // Pitch +30°
            p.headAddX = (0.28F * fold) * w;
            p.rightArmX = (-0.85F * fold) * w;
            p.leftArmX = (-0.85F * fold) * w;
            p.rightElbowX = (-0.65F * fold) * w;
            p.leftElbowX = (-0.65F * fold) * w;
            p.fovOffsetDeg = -6.0F * fold * w;
            return;
        }
        float slash = DualBladeAnimState.easeOutExpo(Mth.clamp((alpha - 0.42F) / 0.40F, 0.0F, 1.0F));
        p.rootTranslateY = -0.18F * w;
        p.rootPitchDeg = -10.0F * w;
        p.bodyX = 0.30F * w;
        p.headAddX = -0.18F * w;

        // Cả 2 tay cầm ngược vung ngang từ ngoài vào trong cắt chữ X sắc lẹm ngang cổ/vai!
        p.rightArmX = -1.48F * w;
        p.rightArmY = Mth.lerp(slash, 0.85F, -1.18F) * w;
        p.rightArmZ = Mth.lerp(slash, 1.05F, 0.18F) * w;
        p.rightElbowX = -0.26F * w;
        p.rightBladePitchDeg = 18.0F * w;
        p.rightBladeRollDeg = 64.0F * w;

        p.leftArmX = -1.48F * w;
        p.leftArmY = Mth.lerp(slash, -0.85F, 1.18F) * w;
        p.leftArmZ = Mth.lerp(slash, -1.05F, -0.18F) * w;
        p.leftElbowX = -0.26F * w;
        p.leftBladePitchDeg = 18.0F * w;
        p.leftBladeRollDeg = -64.0F * w;

        p.leftLegX = -0.58F * w;
        p.leftKneeX = 0.70F;
        p.rightLegX = 0.62F * w;
        p.rightKneeX = 0.66F;
        p.fovOffsetDeg = (6.5F * (1.0F - slash * 0.4F)) * w;
    }

    /**
     * **Nhánh 3 — Ruler's Authority Dagger Toss (`0.85s` / `17.5t`)**:
     * - `0.00–0.26`: Xoay vặn mạnh từ phải sang trái (`Yaw +40° → -40°`), vung 2 tay ném cặp đoản đao!
     * - `0.26–0.76`: Dao ẩn (`scale = 0`), nhân vật mở tay điều khiển từ xa (Ruler's Authority) hút dao ngược về!
     * - `0.76–1.00`: Bắt dao (`scale = 1`) + lướt chém chéo dứt điểm!
     */
    private static void applyRulersDaggerToss(FullBodyPose p, float alpha, float w, float runDamp) {
        if (alpha < 0.26F) {
            float toss = DualBladeAnimState.easeOutExpo(alpha / 0.26F);
            float rootYaw = Mth.lerp(toss, -40.0F, 40.0F); // Blockbench Yaw +40° -> -40°!
            p.rootYawDeg = rootYaw * w;
            p.rootTranslateY = -0.14F * w;
            p.bodyX = 0.26F * w;
            p.bodyY = Mth.lerp(toss, 0.34F, -0.34F) * w;
            p.headAddY = Mth.clamp(-rootYaw * Mth.DEG_TO_RAD * 0.72F, -0.78F, 0.78F) * w;

            p.rightArmX = Mth.lerp(toss, -0.45F, -1.62F) * w;
            p.rightArmY = Mth.lerp(toss, 0.55F, -0.62F) * w;
            p.rightArmZ = Mth.lerp(toss, 0.92F, 0.24F) * w;
            p.rightElbowX = -0.20F * w;

            p.leftArmX = Mth.lerp(toss, -0.45F, -1.62F) * w;
            p.leftArmY = Mth.lerp(toss, -0.55F, 0.62F) * w;
            p.leftArmZ = Mth.lerp(toss, -0.92F, -0.24F) * w;
            p.leftElbowX = -0.20F * w;
            return;
        }
        if (alpha < 0.76F) {
            // Tư thế Ruler's Authority điều khiển cặp đoản đao xoay máy cưa từ xa (2 tay mở hướng về phía trước, kéo dần về khi hút dao!)
            float hold = (alpha - 0.26F) / 0.50F;
            float pull = Mth.clamp((hold - 0.55F) / 0.45F, 0.0F, 1.0F);
            p.rootYawDeg = Mth.lerp(pull, 22.0F, -16.0F) * w;
            p.rootTranslateY = -0.15F * w;
            p.bodyX = 0.22F * w;
            p.headAddX = -0.14F * w;

            p.rightArmX = Mth.lerp(pull, -1.48F, -0.96F) * w;
            p.rightArmY = -0.18F * w;
            p.rightArmZ = Mth.lerp(pull, 0.48F, 0.28F) * w;
            p.rightElbowX = Mth.lerp(pull, -0.16F, -0.62F) * w;

            p.leftArmX = Mth.lerp(pull, -1.48F, -0.96F) * w;
            p.leftArmY = 0.18F * w;
            p.leftArmZ = Mth.lerp(pull, -0.48F, -0.28F) * w;
            p.leftElbowX = Mth.lerp(pull, -0.16F, -0.62F) * w;
            return;
        }
        // Bắt dao (`scale = 1`) + Lướt chém chéo dứt điểm!
        float fin = DualBladeAnimState.easeOutExpo(Mth.clamp((alpha - 0.76F) / 0.20F, 0.0F, 1.0F));
        float rootYaw = Mth.lerp(fin, -28.0F, 42.0F) * (0.75F + 0.25F * runDamp);
        p.rootYawDeg = rootYaw * w;
        p.rootPitchDeg = -12.0F * w;
        p.rootTranslateY = -0.18F * w;
        p.bodyX = 0.34F * w;
        p.bodyY = Mth.lerp(fin, 0.28F, -0.36F) * w;

        p.rightArmX = Mth.lerp(fin, -2.05F, -0.78F) * w;
        p.rightArmY = Mth.lerp(fin, 0.42F, -1.10F) * w;
        p.rightArmZ = 0.72F * w;
        p.rightElbowX = -0.24F * w;
        p.rightBladePitchDeg = -62.0F * w;
        p.rightBladeRollDeg = 64.0F * w;

        p.leftArmX = Mth.lerp(fin, -1.85F, -0.92F) * w;
        p.leftArmY = Mth.lerp(fin, -0.42F, 0.96F) * w;
        p.leftArmZ = -0.72F * w;
        p.leftElbowX = -0.24F * w;
        p.leftBladePitchDeg = 20.0F * w;
        p.leftBladeRollDeg = -58.0F * w;
    }

    /** **Nhánh 4 Air Hit 1**: Xoay ngang trên không (`Yaw -45°`), chém chéo 2 dao giữ lơ lửng (`motionY = 0.05`). */
    private static void applyAir1SpinSlash(FullBodyPose p, float alpha, float w) {
        float exp = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.68F, 0.0F, 1.0F));
        p.rootYawDeg = Mth.lerp(exp, -20.0F, 45.0F) * w; // Blockbench Yaw -45°!
        p.rootPitchDeg = -10.0F * w;
        p.rootRollDeg = (-14.0F * exp) * w;
        p.bodyX = 0.24F * w;

        p.rightArmX = Mth.lerp(exp, -1.90F, -0.96F) * w;
        p.rightArmY = Mth.lerp(exp, 0.56F, -1.04F) * w;
        p.rightArmZ = 0.74F * w;
        p.rightElbowX = -0.26F * w;
        p.rightBladePitchDeg = -58.0F * w;
        p.rightBladeRollDeg = 62.0F * w;

        p.leftArmX = Mth.lerp(exp, -0.95F, -1.80F) * w;
        p.leftArmY = Mth.lerp(exp, -0.52F, 0.88F) * w;
        p.leftArmZ = -0.74F * w;
        p.leftElbowX = -0.26F * w;
        p.leftBladePitchDeg = 18.0F * w;
        p.leftBladeRollDeg = -58.0F * w;

        p.legWeight = 1.0F;
        p.kneeWeight = 1.0F;
        p.leftLegX = -0.78F * w;
        p.leftKneeX = 1.10F;
        p.rightLegX = 0.35F * w;
        p.rightKneeX = 0.96F;
        p.firstPersonCameraRollDeg = -3.0F * exp * w;
    }

    /** **Nhánh 4 Air Hit 2**: Cuộn tròn thân dọc `Pitch +360°`, 2 tay **Reverse Grip** chém vòng tròn lửa tím! */
    private static void applyAir2ShadowWheel(FullBodyPose p, float alpha, float w) {
        float flip = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.82F, 0.0F, 1.0F));
        p.rootPitchDeg = (-360.0F * flip) * w; // Cuộn dọc 1 vòng trọn 360°!
        p.rootTranslateY = 0.10F * Mth.sin(flip * Mth.PI) * w;
        p.bodyX = 0.42F * w;

        p.rightArmX = -1.48F * w;
        p.rightArmY = -0.22F * w;
        p.rightArmZ = 1.18F * w;
        p.rightElbowX = -0.34F * w;
        p.rightBladePitchDeg = 22.0F * w;
        p.rightBladeRollDeg = 74.0F * w;

        p.leftArmX = -1.48F * w;
        p.leftArmY = 0.22F * w;
        p.leftArmZ = -1.18F * w;
        p.leftElbowX = -0.34F * w;
        p.leftBladePitchDeg = 22.0F * w;
        p.leftBladeRollDeg = -74.0F * w;

        p.legWeight = 1.0F;
        p.kneeWeight = 1.0F;
        p.leftLegX = -1.10F * w;
        p.leftKneeX = 1.38F;
        p.rightLegX = -0.95F * w;
        p.rightKneeX = 1.38F;
    }

    /** **Nhánh 4 Air Hit 3 — Thiên Thạch Đen**: Chĩa thẳng 2 mũi dao xuống đất (`Pitch -10°`), lao cắm đầu (`motionY = -1.4`)! */
    private static void applyAir3BlackMeteor(FullBodyPose p, float alpha, float w) {
        p.legWeight = 1.0F;
        p.kneeWeight = 1.0F;
        p.rootPitchDeg = -18.0F * w;
        p.bodyX = 0.34F * w;
        p.headAddX = 0.26F * w;

        // Pitch -10° = -0.1745 rad -> 2 mũi đoản đao chĩa thẳng đứng xuống đất!
        p.rightArmX = -0.1745F * w;
        p.rightArmY = -0.24F * w;
        p.rightArmZ = 0.16F * w;
        p.rightElbowX = -0.12F * w;
        p.rightBladePitchDeg = -84.0F * w;

        p.leftArmX = -0.1745F * w;
        p.leftArmY = 0.24F * w;
        p.leftArmZ = -0.16F * w;
        p.leftElbowX = -0.12F * w;
        p.leftBladePitchDeg = -84.0F * w;

        p.leftLegX = -0.64F * w;
        p.leftKneeX = 1.04F;
        p.rightLegX = -0.38F * w;
        p.rightKneeX = 1.12F;
        p.fovOffsetDeg = 7.5F * w;
    }

    // ==================== PARRY, MIRAGE DODGE & LETHAL COUNTER ====================

    /**
     * **Pose 2 — Dagger Deflect Parry (`0.18s`)**:
     * - GĐ 1 (`0.00–0.28`): Hai tay thu sát hai bên sườn.
     * - GĐ 2 (`0.28–1.00`): Xoay giật sang bên (`Yaw +35°` -> `rootYawDeg -35°`), `LeftArm` hất ngược đập văng vũ khí địch, `RightArm` chĩa mũi dao thẳng vào cổ họng đối phương!
     */
    private static void applyDaggerDeflectParry(FullBodyPose p, float alpha, float w) {
        if (alpha < 0.28F) {
            float pull = DualBladeAnimState.easeOutCubic(alpha / 0.28F);
            p.rootTranslateY = (-0.18F * pull) * w;
            p.bodyX = 0.28F * w;
            p.rightArmX = -0.35F * w;
            p.rightElbowX = -1.15F * w;
            p.leftArmX = -0.35F * w;
            p.leftElbowX = -1.15F * w;
            return;
        }
        float snap = DualBladeAnimState.easeOutExpo(Mth.clamp((alpha - 0.28F) / 0.45F, 0.0F, 1.0F));
        p.rootYawDeg = (-35.0F * snap) * w; // Blockbench Yaw +35° -> -35°!
        p.rootTranslateY = -0.16F * w;
        p.bodyX = 0.26F * w;
        p.bodyY = (0.34F * snap) * w;
        p.headAddY = (0.48F * snap) * w;

        // LeftArm: vung hất ngược từ dưới lên trên đập văng vũ khí đối phương sang bên!
        p.leftArmX = Mth.lerp(snap, 0.22F, -2.08F) * w;
        p.leftArmY = Mth.lerp(snap, 0.45F, -0.78F) * w;
        p.leftArmZ = Mth.lerp(snap, -0.25F, -0.92F) * w;
        p.leftElbowX = -0.28F * w;
        p.leftBladePitchDeg = 22.0F * w;
        p.leftBladeRollDeg = -46.0F * w;

        // RightArm: chĩa thẳng mũi đoản đao vào cổ họng đối phương, sẵn sàng Phản Công Đoạt Mệnh!
        p.rightArmX = -1.56F * w;
        p.rightArmY = (0.28F * snap) * w;
        p.rightArmZ = 0.08F * w;
        p.rightElbowX = -0.10F * w;
        p.rightArmPosZ = (-2.6F * snap) * w;
        p.rightBladePitchDeg = -82.0F * w;

        p.leftLegX = -0.54F * w;
        p.leftKneeX = 0.66F;
        p.rightLegX = 0.58F * w;
        p.rightKneeX = 0.62F;
    }

    /**
     * **Pose 3 — Shadow Mirage Dodge (`0.55s`)**:
     * - `0.00–0.36` (`0.00–0.20s`): Nhân vật tan rã (`scale = 0`, `isShadowVanished = true`) trong lúc Tàn Ảnh bị chém vỡ ở chỗ cũ.
     * - `0.36–1.00`: Xuất hiện cách `2.5b` trong tư thế **quỳ một gối (`Body Y -3.5u`)**, một tay chống đất, tay kia cầm ngược đoản đao sẵn sàng phản kích!
     */
    private static void applyShadowMirageDodge(FullBodyPose p, float alpha, float w) {
        p.legWeight = 1.0F;
        p.kneeWeight = 1.0F;
        if (alpha < 0.36F) {
            p.fovOffsetDeg = 9.0F * w;
            return;
        }
        float rise = alpha < 0.72F ? 0.0F : DualBladeAnimState.easeInOutCubic((alpha - 0.72F) / 0.28F);
        p.rootTranslateY = Mth.lerp(rise, -0.2188F - 0.10F, -0.1563F) * w; // Body Y -3.5u quỳ sâu -> đứng dậy!
        p.rootYawDeg = Mth.lerp(rise, 26.0F, 20.0F) * w;
        p.rootPitchDeg = Mth.lerp(rise, -12.0F, -4.0F) * w;

        p.bodyX = Mth.lerp(rise, 0.48F, 0.2618F) * w;
        p.headAddX = Mth.lerp(rise, -0.24F, -0.1745F) * w;

        // Tay trái chống xuống đất giữ trụ khi trượt lướt!
        p.leftArmX = Mth.lerp(rise, -0.35F, 0.4363F) * w;
        p.leftArmY = Mth.lerp(rise, -0.18F, 0.14F) * w;
        p.leftArmZ = Mth.lerp(rise, -0.38F, -0.3491F) * w;
        p.leftElbowX = Mth.lerp(rise, -0.06F, -0.24F) * w;

        // Tay phải cầm ngược đoản đao kéo ngang sườn sẵn sàng phản kích chớp nhoáng!
        p.rightArmX = Mth.lerp(rise, -0.82F, -0.68F) * w;
        p.rightArmY = Mth.lerp(rise, 0.46F, -0.2618F) * w;
        p.rightArmZ = Mth.lerp(rise, 0.62F, 0.14F) * w;
        p.rightElbowX = Mth.lerp(rise, -0.52F, -0.454F) * w;
        p.rightBladePitchDeg = 18.0F * (1.0F - rise) * w;

        // Quỳ một gối sắc nét
        p.leftLegX = Mth.lerp(rise, -0.98F, -0.3840F) * w;
        p.leftKneeX = Mth.lerp(rise, 1.24F, 0.46F);
        p.rightLegX = Mth.lerp(rise, 0.66F, 0.4887F) * w;
        p.rightKneeX = Mth.lerp(rise, 1.36F, 0.54F);
    }

    /** **Phản Công Đoạt Mệnh** (LMB ngay trong `0.85s` sau Parry / Mirage Dodge): Đâm xoắn chớp nhoáng xuyên cổ họng! */
    private static void applyParryLethalCounter(FullBodyPose p, float alpha, float w, float runDamp) {
        float thrust = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.52F, 0.0F, 1.0F));
        p.rootYawDeg = Mth.lerp(thrust, -30.0F, 34.0F) * (0.76F + 0.24F * runDamp) * w;
        p.rootPitchDeg = -14.0F * w;
        p.rootTranslateY = -0.20F * w;
        p.bodyX = 0.40F * w;
        p.bodyY = Mth.lerp(thrust, 0.28F, -0.32F) * w;

        p.rightArmX = -1.60F * w;
        p.rightArmY = Mth.lerp(thrust, 0.20F, -0.14F) * w;
        p.rightArmZ = 0.10F * w;
        p.rightElbowX = -0.06F * w;
        p.rightArmPosZ = (-4.5F * thrust) * w;
        p.rightBladePitchDeg = -84.0F * w;

        p.leftArmX = -1.42F * w;
        p.leftArmY = Mth.lerp(thrust, -0.36F, 0.54F) * w;
        p.leftArmZ = -0.26F * w;
        p.leftElbowX = -0.22F * w;
        p.leftArmPosZ = (-2.6F * thrust) * w;
        p.leftBladePitchDeg = -80.0F * w;

        p.leftLegX = -0.72F * w;
        p.leftKneeX = 0.84F;
        p.rightLegX = 0.80F * w;
        p.rightKneeX = 0.78F;
        p.fovOffsetDeg = (7.0F * (1.0F - alpha * 0.45F)) * w;
    }

    // ==================== TUYỆT KỸ MUTILATION ====================

    private static void applyMutilationVanish(FullBodyPose p, float alpha, float w) {
        float coil = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.68F, 0.0F, 1.0F));
        p.rootTranslateY = (-0.250F * coil) * w;
        p.rootPitchDeg = (-14.0F * coil) * w;
        p.bodyX = (0.48F * coil) * w;
        p.headAddX = (0.42F * coil) * w;

        p.rightArmX = (-1.10F * coil) * w;
        p.rightArmY = (-0.78F * coil) * w;
        p.rightArmZ = (0.26F * coil) * w;
        p.rightElbowX = (-0.56F * coil) * w;

        p.leftArmX = (-1.10F * coil) * w;
        p.leftArmY = (0.78F * coil) * w;
        p.leftArmZ = (-0.26F * coil) * w;
        p.leftElbowX = (-0.56F * coil) * w;
        p.leftArmPosZ = -0.45F * coil;

        p.rightBladePitchDeg = -28.0F * coil * w;
        p.rightBladeRollDeg = 42.0F * coil * w;
        p.leftBladePitchDeg = 20.0F * coil * w;
        p.leftBladeRollDeg = -42.0F * coil * w;

        p.legWeight = 1.0F;
        p.kneeWeight = 1.0F;
        p.leftLegX = (-0.78F * coil) * w;
        p.leftKneeX = 1.08F;
        p.rightLegX = (0.86F * coil) * w;
        p.rightKneeX = 1.02F;
        p.fovOffsetDeg = -7.0F * coil * w;
    }

    private static void applyMutilationBlitzHidden(FullBodyPose p, float alpha, float w) {
        p.fovOffsetDeg = 10.5F * Mth.sin(Mth.clamp(alpha, 0.0F, 1.0F) * Mth.PI) * w;
        p.legWeight = 1.0F;
        p.kneeWeight = 1.0F;
    }

    private static void applyMutilationExecutionDrop(FullBodyPose p, float alpha, float w) {
        p.legWeight = 1.0F;
        p.kneeWeight = 1.0F;

        if (alpha < 0.36F) {
            float plunge = DualBladeAnimState.easeOutCubic(alpha / 0.36F);
            p.rootTranslateY = (0.04F * (1.0F - plunge)) * w;
            p.rootPitchDeg = -16.0F * w;
            p.bodyX = 0.30F * w;
            p.headAddX = 0.24F * w;

            p.rightArmX = -0.1745F * w;
            p.rightArmY = -0.26F * w;
            p.rightArmZ = 0.16F * w;
            p.rightElbowX = -0.14F * w;
            p.rightBladePitchDeg = -84.0F * w;
            p.rightBladeRollDeg = 12.0F * w;

            p.leftArmX = -0.1745F * w;
            p.leftArmY = 0.26F * w;
            p.leftArmZ = -0.16F * w;
            p.leftElbowX = -0.14F * w;
            p.leftBladePitchDeg = -84.0F * w;
            p.leftBladeRollDeg = -12.0F * w;

            p.leftLegX = -0.62F * w;
            p.leftKneeX = 0.96F;
            p.rightLegX = -0.34F * w;
            p.rightKneeX = 1.12F;
            p.fovOffsetDeg = (8.0F * (1.0F - plunge * 0.3F)) * w;
            return;
        }

        float rise = alpha < 0.56F ? 0.0F : DualBladeAnimState.easeInOutCubic((alpha - 0.56F) / 0.44F);
        float kneel = 1.0F - rise;

        p.rootTranslateY = Mth.lerp(rise, -0.35F, -0.1563F) * w;
        p.rootYawDeg = Mth.lerp(rise, -12.0F, 20.0F) * w;
        p.rootPitchDeg = Mth.lerp(rise, -14.0F, -4.0F) * w;

        p.bodyX = Mth.lerp(rise, 0.46F, 0.2618F) * w;
        p.bodyY = Mth.lerp(rise, 0.12F, -0.14F) * w;
        p.headAddX = Mth.lerp(rise, 0.12F, -0.1745F) * w;
        p.headAddY = Mth.lerp(rise, -0.10F, -0.28F) * w;

        float wristFlourish = Mth.sin(Mth.clamp((alpha - 0.65F) / 0.30F, 0.0F, 1.0F) * Mth.PI);
        p.rightArmX = Mth.lerp(rise, -0.62F, -0.68F) * w;
        p.rightArmY = Mth.lerp(rise, -0.32F, -0.2618F) * w;
        p.rightArmZ = Mth.lerp(rise, 0.28F, 0.14F) * w;
        p.rightElbowX = Mth.lerp(rise, -0.18F, -0.454F) * w;
        p.rightBladePitchDeg = Mth.lerp(rise, -76.0F, -18.0F) * w;

        p.leftArmX = Mth.lerp(rise, -0.54F, 0.4363F) * w;
        p.leftArmY = Mth.lerp(rise, 0.36F, 0.14F) * w;
        p.leftArmZ = Mth.lerp(rise, -0.34F, -0.3491F) * w;
        p.leftElbowX = Mth.lerp(rise, -0.24F, -0.24F - wristFlourish * 0.35F) * w;
        p.leftBladePitchDeg = Mth.lerp(rise, -74.0F, 8.0F) * w;
        p.leftBladeRollDeg = (-18.0F * wristFlourish) * w;

        p.leftLegX = Mth.lerp(rise, -1.02F, -0.3840F) * w;
        p.leftKneeX = Mth.lerp(rise, 1.24F, 0.46F);
        p.leftLegZ = -0.14F * w;

        p.rightLegX = Mth.lerp(rise, 0.62F, 0.4887F) * w;
        p.rightKneeX = Mth.lerp(rise, 1.38F, 0.54F);
        p.rightLegZ = 0.14F * w;
        p.fovOffsetDeg = (4.0F * kneel) * w;
    }
}
