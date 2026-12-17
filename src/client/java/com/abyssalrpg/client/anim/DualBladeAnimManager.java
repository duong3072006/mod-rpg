package com.abyssalrpg.client.anim;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.client.renderer.vfx.DualBladeTrailRenderer;
import com.abyssalrpg.combat.DualBladeMoveType;
import com.abyssalrpg.network.DualBladeComboPayload;
import com.abyssalrpg.registry.ModItems;
import com.abyssalrpg.util.SmoothAnimMath;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Hệ thống Rig Animation Toàn Thân cho **Dual Knife** (Hybrid Grip: Tay Phải Thuận / Tay Trái Ngược):
 * - Giữ nguyên Deflect Stance Guard và dáng chạy **Asymmetric Vanguard Run**, cập nhật Idle & 6 đòn + 4 nhánh + Spinning Slash.
 * - **Chuỗi 6 Đòn Đánh Thường (`COMBO_1..6`)**: Chém Chéo Phải -> Móc Ngược Trái -> Cắt Chữ X -> Tam Liên Kích -> Xoay 360° -> Bổ Chữ X Nặng.
 * - **4 Nhánh Combo Mở Rộng**: `GUILLOTINE_DROP`, `LOW_SLIP_LUNGE`, `TWIN_SPIRAL_PIERCE`, `REVERSE_SWEEPING_RETREAT`.
 */
public final class DualBladeAnimManager {
    private static final float STANCE_BLEND_IN = 0.24F;
    private static final float STANCE_BLEND_OUT = 0.22F;
    private static final float GUARD_BLEND_IN = 0.28F;
    private static final float GUARD_BLEND_OUT = 0.28F;
    private static final float IDLE_RUN_TRANSITION_STEP = 1.0F / 4.0F;
    private static final float GRIP_FLIP_PER_TICK = 1.0F / 1.6F;

    private static final Int2ObjectOpenHashMap<DualBladeAnimState> STATES = new Int2ObjectOpenHashMap<>();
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

    /** Đang thực hiện GĐ 1 lướt cưa xích Spinning Slash (Levi Ackerman). */
    public static boolean isSpinningSlashDashing(int playerId) {
        DualBladeAnimState st = STATES.get(playerId);
        return st != null && st.isAttackActive(clientTick, 0.0F)
                && st.moveType == DualBladeMoveType.SPINNING_SLASH_DASH;
    }

    public static boolean isPlunging(int playerId) {
        DualBladeAnimState st = STATES.get(playerId);
        return st != null && st.attacking && st.plunging
                && st.moveType == DualBladeMoveType.GUILLOTINE_DROP && st.plungeTicks < 30;
    }

    public static float getPlungeAge(int playerId, float partialTick) {
        DualBladeAnimState st = STATES.get(playerId);
        if (st == null || !st.plunging) return 0.0F;
        return Math.max(0.0F, (clientTick - st.startTick) + partialTick);
    }

    public static void startPlunge(LocalPlayer player, float maxDur) {
        DualBladeAnimState st = STATES.computeIfAbsent(player.getId(), id -> new DualBladeAnimState());
        st.lastSeenTick = clientTick;
        startMove(st, player, DualBladeMoveType.GUILLOTINE_DROP, maxDur, 1.0F, player.getYRot(), 1);
        st.plunging = true;
        st.plungeTicks = 0;
        st.plungeLanded = false;
    }

    public static void setPlungingState(int playerId, boolean plunging) {
        DualBladeAnimState st = STATES.get(playerId);
        if (st != null) {
            st.plunging = plunging;
            if (plunging) {
                st.plungeTicks = 0;
                st.plungeLanded = false;
            }
        }
    }

    public static void onPlungeLanded(int playerId) {
        DualBladeAnimState st = STATES.get(playerId);
        if (st == null || st.plungeLanded) return;
        st.blendFromPose.copyFrom(st.lastComputedPose);
        st.hasTransitionFrom = true;
        st.plunging = false;
        st.plungeTicks = 0;
        st.plungeLanded = true;
        st.attacking = true;
        st.moveType = DualBladeMoveType.GUILLOTINE_DROP;
        st.startTick = clientTick;
        st.durationTicks = 6.5F;
        st.hitStopTicksLeft = 0.0F;
        st.hitStopAccumulated = 0.0F;
    }

    public static void cancelPlunge(int playerId) {
        DualBladeAnimState st = STATES.get(playerId);
        if (st != null && (st.plunging || st.moveType == DualBladeMoveType.GUILLOTINE_DROP)) {
            st.plunging = false;
            st.plungeTicks = 0;
            st.plungeLanded = false;
            if (st.moveType == DualBladeMoveType.GUILLOTINE_DROP) {
                st.attacking = false;
                st.hasTransitionFrom = false;
            }
        }
    }

    /** Kích hoạt đóng băng Hitstop ngắn ở thời điểm va chạm chí mạng (COMBO_6: 3t, Spinning Slash Finisher: 3t). */
    public static void triggerHitStop(int playerId, float ticks) {
        DualBladeAnimState st = STATES.get(playerId);
        if (st != null && st.attacking) {
            st.hitStopTicksLeft = Math.max(st.hitStopTicksLeft, Mth.clamp(ticks, 0.0F, 6.0F));
        }
    }

    /** Trọng số cầm ngược tay trái (`1.0` = Reverse Grip 180°, `0.0` = Forward Grip 0° khi đỡ Deflect Stance). */
    public static float getLeftReverseGripWeight(int playerId, float partialTick) {
        DualBladeAnimState st = STATES.get(playerId);
        if (st == null) return 1.0F;
        if (st.isAttackActive(clientTick, partialTick)) {
            return (st.moveType == DualBladeMoveType.DAGGER_DEFLECT_PARRY) ? 0.0F : 1.0F;
        }
        return Mth.clamp(Mth.lerp(partialTick, st.prevLeftReverseGrip, st.leftReverseGrip), 0.0F, 1.0F);
    }

    /** Trọng số cầm ngược tay phải (`0.0` = Forward Grip mặc định theo chuẩn Hybrid Grip). */
    public static float getRightReverseGripWeight(int playerId, float partialTick) {
        DualBladeAnimState st = STATES.get(playerId);
        if (st == null) return 0.0F;
        if (st.isAttackActive(clientTick, partialTick)) {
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

    /** Tiến độ nội suy mượt 3–4 tick (`ease-out`) cho First-Person Deflect Stance. */
    public static float getFirstPersonGuardProgress(int playerId, float partialTick) {
        DualBladeAnimState st = STATES.get(playerId);
        if (st == null) return 0.0F;
        float raw = Mth.clamp(Mth.lerp(partialTick, st.prevGuardBlend, st.guardBlend), 0.0F, 1.0F);
        float inv = 1.0F - raw;
        return 1.0F - inv * inv;
    }

    public static float getLowGuardBlend(int playerId, float partialTick) {
        DualBladeAnimState st = STATES.get(playerId);
        if (st == null) return 0.0F;
        float lg = st.getLowGuardBlend(partialTick);
        return lg * lg * (3.0F - 2.0F * lg);
    }

    public static float getGuardRecoil(int playerId) {
        return getGuardRecoil(playerId, 0.0F);
    }

    public static float getGuardRecoil(int playerId, float partialTick) {
        DualBladeAnimState st = STATES.get(playerId);
        return st != null ? st.getGuardRecoil(partialTick) : 0.0F;
    }

    public static void triggerGuardBlockRecoil(int playerId) {
        DualBladeAnimState st = STATES.get(playerId);
        if (st != null) {
            st.prevGuardRecoil = st.guardRecoil;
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
            st.prevGuardRecoil = st.guardRecoil;
            st.guardRecoil = Math.max(0.0F, st.guardRecoil - 0.24F);

            boolean activeAtk = st.isAttackActive(clientTick, 0.0F);
            if (ready) {
                st.stanceBlend = Math.min(1.0F, st.stanceBlend + STANCE_BLEND_IN);
                boolean guarding = player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND
                        && (!activeAtk || st.moveType.isGuardActionMove());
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
                    st.sprintGraceUntilTick = clientTick + 7L;
                }
                boolean assassinSprintActive = !guarding && !player.isCrouching()
                        && (sprintingNow || (clientTick <= st.sprintGraceUntilTick && movingFast));
                if (assassinSprintActive) {
                    st.sprintBlend = Math.min(1.0F, st.sprintBlend + IDLE_RUN_TRANSITION_STEP);
                } else {
                    st.sprintBlend = Math.max(0.0F, st.sprintBlend - IDLE_RUN_TRANSITION_STEP);
                }
            } else {
                ItemStack main = player.getMainHandItem();
                if (main.is(ModItems.TOGETSU) || main.is(ModItems.EXCALIBUR)
                        || main.is(ModItems.KATANA) || main.is(ModItems.SEA_TRIDENT)
                        || main.is(ModItems.MURAMASA) || main.is(ModItems.CRIMSON_POLEARM)
                        || main.is(ModItems.NIGHT_SKY_BLADE) || main.is(ModItems.BLUE_ROSE_SWORD)) {
                    st.stanceBlend = 0.0F;
                    st.prevStanceBlend = 0.0F;
                    st.sprintBlend = 0.0F;
                    st.prevSprintBlend = 0.0F;
                    st.guardBlend = 0.0F;
                    st.prevGuardBlend = 0.0F;
                    st.lowGuardBlend = 0.0F;
                    st.prevLowGuardBlend = 0.0F;
                    st.lastComputedPose.reset();
                } else {
                    st.stanceBlend = Math.max(0.0F, st.stanceBlend - STANCE_BLEND_OUT);
                    st.sprintBlend = Math.max(0.0F, st.sprintBlend - 0.22F);
                    st.guardBlend = Math.max(0.0F, st.guardBlend - GUARD_BLEND_OUT);
                    st.lowGuardBlend = Math.max(0.0F, st.lowGuardBlend - GUARD_BLEND_OUT);
                }
                st.attacking = false;
                st.hasTransitionFrom = false;
                st.hitStopTicksLeft = 0.0F;
                st.hitStopAccumulated = 0.0F;
                st.plunging = false;
                st.plungeTicks = 0;
                st.plungeLanded = false;
            }
            st.wasOnGround = player.onGround();

            // Cập nhật mượt góc đảo dao tay trái & tay phải (luôn giữ Reverse Grip 2 tay cho toàn bộ 6 đòn & 4 nhánh)
            float targetLeftRev = (!activeAtk && st.guardBlend > 0.12F) ? 0.0F : 1.0F;
            st.leftReverseGrip = stepTowards(st.leftReverseGrip, targetLeftRev, GRIP_FLIP_PER_TICK);

            float targetRightRev = 0.0F;
            st.rightReverseGrip = stepTowards(st.rightReverseGrip, targetRightRev, GRIP_FLIP_PER_TICK);

            if (st.attacking && st.hitStopTicksLeft > 0.0F) {
                float step = Math.min(1.0F, st.hitStopTicksLeft);
                if (st.hitStopAccumulated < 6.0F) {
                    st.hitStopAccumulated = Math.min(6.0F, st.hitStopAccumulated + step);
                }
                st.hitStopTicksLeft = Math.max(0.0F, st.hitStopTicksLeft - step);
            }

            if (st.plunging) {
                st.plungeTicks++;
                if (player.onGround()) {
                    onPlungeLanded(player.getId());
                } else if (player.isInWater() || player.getAbilities().flying
                        || player.isFallFlying() || player.isPassenger()
                        || player.isUsingItem() || st.plungeTicks >= 30) {
                    cancelPlunge(player.getId());
                }
            } else if (st.attacking
                    && (((clientTick - st.startTick) - st.hitStopAccumulated) >= st.durationTicks
                    || (clientTick - st.startTick) >= st.durationTicks + 8.0F)) {
                st.attacking = false;
                st.hasTransitionFrom = false;
                st.hitStopTicksLeft = 0.0F;
                st.hitStopAccumulated = 0.0F;
                st.plungeLanded = false;
            }
        }

        if ((clientTick & 31L) == 0L && !STATES.isEmpty()) {
            STATES.int2ObjectEntrySet().removeIf(e -> {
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

        boolean recentGuillotine = move == DualBladeMoveType.GUILLOTINE_DROP
                && st.moveType == DualBladeMoveType.GUILLOTINE_DROP
                && (st.plunging || st.plungeLanded)
                && (clientTick - st.startTick) <= 12L;
        boolean recentSameOptimistic = (st.attacking && st.moveType == move && (clientTick - st.startTick) <= 4L)
                || recentGuillotine;

        Entity ent = level.getEntity(payload.playerId());
        if (!recentSameOptimistic) {
            startMove(st, ent instanceof Player p ? p : null, move,
                    payload.durationTicks(), payload.animSpeedMult(), payload.attackYaw(), payload.powerTier());
            if (move == DualBladeMoveType.GUILLOTINE_DROP) {
                boolean airborne = ent instanceof Player p
                        && !p.onGround() && !p.isInWater()
                        && !p.getAbilities().flying && !p.isFallFlying() && !p.isPassenger();
                if (airborne) {
                    st.plunging = true;
                    st.plungeTicks = 0;
                    st.plungeLanded = false;
                } else {
                    st.plunging = false;
                    st.plungeTicks = 0;
                    st.plungeLanded = true;
                    st.durationTicks = 6.5F;
                }
            }
        } else {
            st.durationTicks = Mth.clamp(payload.durationTicks(), 3.2F, 42.0F);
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
        boolean hasPriorPose = st.stanceBlend > 0.05F
                && (st.attacking || st.guardBlend > 0.02F || st.sprintBlend > 0.02F);
        if (hasPriorPose && !move.isSpinningSlashPhase()) {
            st.blendFromPose.copyFrom(st.lastComputedPose);
            st.hasTransitionFrom = true;
        } else {
            st.hasTransitionFrom = false;
        }
        st.attacking = true;
        st.moveType = move;
        st.startTick = clientTick;
        st.durationTicks = Mth.clamp(durationTicks, 3.2F, 42.0F);
        st.animSpeedMult = Mth.clamp(animSpeedMult, 0.5F, 2.5F);
        st.attackYaw = attackYaw;
        st.powerTier = powerTier;
        st.hitStopTicksLeft = 0.0F;
        st.hitStopAccumulated = 0.0F;
        if (move != DualBladeMoveType.GUILLOTINE_DROP) {
            st.plunging = false;
            st.plungeTicks = 0;
            st.plungeLanded = false;
        }

        if (player != null) {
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

    public static long getAttackStartTick(int playerId) {
        DualBladeAnimState st = STATES.get(playerId);
        return (st != null && st.attacking) ? st.startTick : -1L;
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

        // === 1. DÁNG ĐỨNG THIRD-PERSON GỌN THOÁNG (GIỮ NGUYÊN 100%) ===
        float breathPhase = (ageInTicks % 40.0F) / 40.0F;
        float breathSine = 0.5F - 0.5F * Mth.cos(breathPhase * Mth.TWO_PI);
        float walkSpeed = player.walkAnimation.speed(partialTick);
        float moveWeight = Mth.clamp(walkSpeed * 1.35F, 0.0F, 1.0F);
        float walkPhase = player.walkAnimation.position(partialTick);
        float strideSway = Mth.sin(walkPhase * 0.6662F) * moveWeight;
        float rawSprint = st.getSprintBlend(partialTick);
        float sprint = rawSprint * rawSprint * (3.0F - 2.0F * rawSprint);

        pose.overrideVanilla = !player.isCrouching() && w > 0.5F;
        pose.rootYawDeg = 0.0F;
        pose.rootPitchDeg = 0.0F;
        pose.rootTranslateY = 0.0F;

        pose.bodyX = (0.08F + 0.008F * breathSine) * w;
        pose.bodyY = 0.0F;
        pose.bodyZ = 0.0F;
        pose.headAddX = -0.06F * w;
        pose.headAddY = 0.0F;
        pose.headAddZ = 0.0F;

        pose.rightArmPosX = 0.0F;
        pose.rightArmPosY = 0.0F;
        pose.rightArmPosZ = 0.0F;
        pose.leftArmPosX = 0.0F;
        pose.leftArmPosY = 0.0F;
        pose.leftArmPosZ = 0.0F;

        pose.rightArmX = (-0.20F + strideSway * 0.12F) * w;
        pose.rightArmY = -0.06F * w;
        pose.rightArmZ = (0.20F + 0.015F * breathSine) * w;
        pose.rightElbowX = 0.0F;
        pose.rightBladePitchDeg = -10.0F * w;
        pose.rightBladeRollDeg = 6.0F * w;
        pose.rightBladeYawDeg = 0.0F;

        pose.leftArmX = (-0.22F - strideSway * 0.12F) * w;
        pose.leftArmY = 0.12F * w;
        pose.leftArmZ = (-0.20F - 0.015F * breathSine) * w;
        pose.leftElbowX = 0.0F;
        pose.leftBladePitchDeg = 0.0F;
        pose.leftBladeRollDeg = 6.0F * w;
        pose.leftBladeYawDeg = 0.0F;

        float idleLeg = Mth.clamp(1.0F - moveWeight * 1.25F, 0.0F, 1.0F) * (1.0F - sprint) * w;
        pose.leftLegX = -0.14F * idleLeg;
        pose.leftLegY = 0.0F;
        pose.leftLegZ = -0.05F * idleLeg;
        pose.leftLegPosY = 0.0F;
        pose.leftLegPosZ = 0.0F;
        pose.leftKneeX = 0.0F;

        pose.rightLegX = 0.14F * idleLeg;
        pose.rightLegY = 0.0F;
        pose.rightLegZ = 0.05F * idleLeg;
        pose.rightLegPosY = 0.0F;
        pose.rightLegPosZ = 0.0F;
        pose.rightKneeX = 0.0F;

        pose.armWeight = w;
        pose.elbowWeight = 0.0F;
        pose.legWeight = idleLeg;
        pose.kneeWeight = 0.0F;

        // === 1B. DÁNG CHẠY SĂN MỒI SUNRAKU ĐỒNG BỘ 1:1 VỚI TOGETSU ===
        if (sprint > 0.001F) {
            float s = sprint;
            float crouchScale = player.isCrouching() ? 0.55F : 1.0F;
            float strideSin = Mth.sin(walkPhase * 0.6662F) * moveWeight;

            pose.overrideVanilla = !player.isCrouching();
            pose.manualBodyOffsetWeight = 0.0F;
            pose.rootYawDeg = Mth.lerp(s, pose.rootYawDeg, 0.0F);
            pose.rootPitchDeg = Mth.lerp(s, pose.rootPitchDeg, -14.0F * crouchScale * w);
            pose.rootTranslateY = Mth.lerp(s, pose.rootTranslateY, -0.16F * crouchScale * w);

            pose.bodyX = Mth.lerp(s, pose.bodyX, (0.2443F + 0.12F) * crouchScale * w);
            pose.bodyY = Mth.lerp(s, pose.bodyY, 0.0F);
            pose.bodyZ = 0.0F;
            pose.bodyPosY = 0.0F;

            pose.headAddX = Mth.lerp(s, pose.headAddX, -0.2580F * w);
            pose.headAddY = Mth.lerp(s, pose.headAddY, 0.0F);
            pose.headAddZ = 0.0F;
            pose.headPosY = 0.0F;
            pose.headPosZ = 0.0F;

            pose.elbowWeight = s * w;
            pose.armWeight = Math.max(pose.armWeight, s);
            pose.rightArmX = Mth.lerp(s, pose.rightArmX, (0.78F + strideSin * 0.14F) * w);
            pose.rightArmY = Mth.lerp(s, pose.rightArmY, -0.10F * w);
            pose.rightArmZ = Mth.lerp(s, pose.rightArmZ, 0.28F * w);
            pose.rightArmPosY = 0.0F;
            pose.rightElbowX = Mth.lerp(s, pose.rightElbowX, -0.32F * w);

            pose.leftArmX = Mth.lerp(s, pose.leftArmX, (0.86F - strideSin * 0.14F) * w);
            pose.leftArmY = Mth.lerp(s, pose.leftArmY, 0.10F * w);
            pose.leftArmZ = Mth.lerp(s, pose.leftArmZ, -0.28F * w);
            pose.leftArmPosY = 0.0F;
            pose.leftElbowX = Mth.lerp(s, pose.leftElbowX, -0.30F * w);

            pose.leftLegPosZ = 0.0F;
            pose.rightLegPosZ = 0.0F;
            pose.legSwingScale = 1.0F;

            pose.rightBladePitchDeg = Mth.rotLerp(s, pose.rightBladePitchDeg, -27.90F * w);
            pose.rightBladeRollDeg = Mth.rotLerp(s, pose.rightBladeRollDeg, -32.62F * w);
            pose.rightBladeYawDeg = Mth.rotLerp(s, pose.rightBladeYawDeg, 5.40F * w);

            pose.leftBladePitchDeg = Mth.rotLerp(s, pose.leftBladePitchDeg, 58.0F * w);
            pose.leftBladeRollDeg = Mth.rotLerp(s, pose.leftBladeRollDeg, 14.0F * w);
            pose.leftBladeYawDeg = 0.0F;
        }

        // === 2. POSE ĐỠ DEFLECT STANCE (GIỮ NGUYÊN 100%, NỘI SUY SUB-TICK GUARD RECOIL!) ===
        float guard = getGuardBlend(player.getId(), partialTick);
        if (guard > 0.001F && !st.isAttackActive(clientTick, partialTick)) {
            float lowGuard = getLowGuardBlend(player.getId(), partialTick);
            applyAssassinGuardPose(pose, guard, lowGuard, st.getGuardRecoil(partialTick), moveWeight, w);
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
        float runYawScale = 1.0F - moveWeight * 0.45F;

        pose.isAttacking = true;
        pose.armWeight = 1.0F;
        pose.elbowWeight = 1.0F;
        pose.legWeight = w * Mth.clamp(1.0F - moveWeight * 1.15F, 0.0F, 1.0F);
        pose.kneeWeight = pose.legWeight;
        pose.headAddZ = 0.0F;
        pose.bodyPosY = 0.0F;
        pose.headPosY = 0.0F;
        pose.headPosZ = 0.0F;
        pose.manualBodyOffsetWeight = 0.0F;
        pose.legSwingScale = Mth.lerp(sprint, 1.0F, 1.06F);
        pose.rightArmPosX = 0.0F;
        pose.rightArmPosY = 0.0F;
        pose.rightArmPosZ = 0.0F;
        pose.leftArmPosX = 0.0F;
        pose.leftArmPosY = 0.0F;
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
            case COMBO_1 -> applyHit1DiagonalRight(pose, alpha, w, runDamp, runYawScale, sprint);
            case COMBO_2 -> applyHit2ReverseLeftHook(pose, alpha, w, runDamp, runYawScale, sprint);
            case COMBO_3 -> applyHit3DualXCut(pose, alpha, w, runDamp, sprint);
            case COMBO_4 -> applyHit4RapidTriFlurry(pose, alpha, w, runDamp, runYawScale, sprint);
            case COMBO_5 -> applyHit5Spin360Cleave(pose, alpha, w, runDamp);
            case COMBO_6 -> applyHit6HeavyXFinisher(pose, alpha, w, runDamp, moveWeight);
            case GUILLOTINE_DROP -> applyGuillotineDrop(pose, st, alpha, partialTick, w);
            case LOW_SLIP_LUNGE -> applyLowSlipLunge(pose, alpha, w, runDamp, moveWeight, sprint);
            case TWIN_SPIRAL_PIERCE -> applyTwinSpiralPierce(pose, alpha, w);
            case REVERSE_SWEEPING_RETREAT -> applyReverseSweepingRetreat(pose, alpha, w);
            case SPINNING_SLASH_DASH -> applySpinningSlashDash(pose, alpha, w);
            case SPINNING_SLASH_FINISHER -> applySpinningSlashFinisher(pose, alpha, w);
            case DAGGER_DEFLECT_PARRY -> applyDaggerDeflectParry(pose, alpha, w);
            case PARRY_LETHAL_COUNTER -> applyParryLethalCounter(pose, alpha, w, runDamp, runYawScale);
        }

        boolean skipEnter = st.moveType == DualBladeMoveType.COMBO_5
                || st.moveType == DualBladeMoveType.TWIN_SPIRAL_PIERCE
                || st.moveType == DualBladeMoveType.GUILLOTINE_DROP
                || st.moveType.isSpinningSlashPhase();
        // Cross-fade mượt ~2.0–2.4 ticks khi vào đòn (không giật 1 frame khi nối combo hoặc từ Guard -> Đánh!)
        float enterTicks = Math.min(2.2F, st.durationTicks * 0.22F);
        float enterSpan = enterTicks / Math.max(3.2F, st.durationTicks);
        float exitStart = st.moveType.isBasicCombo() ? 0.74F : 0.80F;
        if (!skipEnter && alpha < enterSpan) {
            float enterT = SmoothAnimMath.smootherstep(alpha / enterSpan);
            pose.blendFrom(st.hasTransitionFrom ? st.blendFromPose : st.idleStancePose, enterT);
        } else if (!st.plunging && st.moveType != DualBladeMoveType.SPINNING_SLASH_DASH && alpha > exitStart) {
            float backT = SmoothAnimMath.easeInOutCubic((alpha - exitStart) / (1.0F - exitStart));
            pose.blendFrom(st.idleStancePose, 1.0F - backT);
            pose.isAttacking = true;
        }

        st.lastComputedPose.copyFrom(pose);
        return pose;
    }

    private static void applyAssassinGuardPose(FullBodyPose p, float guard, float lowGuard, float recoil,
                                               float moveWeight, float w) {
        float kick = recoil > 0.01F ? Mth.sin(recoil * Mth.PI) : 0.0F;
        float guardYawDeg = -10.0F;

        p.rootTranslateY = Mth.lerp(guard, p.rootTranslateY, 0.0F);
        p.rootYawDeg = Mth.lerp(guard, p.rootYawDeg, guardYawDeg * w);
        p.rootPitchDeg = Mth.lerp(guard, p.rootPitchDeg, 0.0F);
        p.bodyX = Mth.lerp(guard, p.bodyX, 0.12F * w);
        p.bodyY = 0.0F;
        p.bodyZ = 0.0F;
        p.headAddX = Mth.lerp(guard, p.headAddX, -0.08F * w);
        p.headAddY = Mth.lerp(guard, p.headAddY, (guardYawDeg * Mth.DEG_TO_RAD) * w);
        p.headAddZ = 0.0F;

        p.leftArmX = Mth.lerp(guard, p.leftArmX, (-1.05F - kick * 0.12F) * w);
        p.leftArmY = Mth.lerp(guard, p.leftArmY, 0.52F * w);
        p.leftArmZ = Mth.lerp(guard, p.leftArmZ, -0.08F * w);
        p.leftArmPosX = 0.0F;
        p.leftArmPosY = 0.0F;
        p.leftArmPosZ = 0.0F;
        p.leftElbowX = 0.0F;
        p.leftBladePitchDeg = Mth.lerp(guard, p.leftBladePitchDeg, 4.0F * w);
        p.leftBladeRollDeg = Mth.lerp(guard, p.leftBladeRollDeg, -35.0F * w);
        p.leftBladeYawDeg = 0.0F;

        p.rightArmX = Mth.lerp(guard, p.rightArmX, 0.30F * w);
        p.rightArmY = Mth.lerp(guard, p.rightArmY, -0.10F * w);
        p.rightArmZ = Mth.lerp(guard, p.rightArmZ, 0.30F * w);
        p.rightArmPosX = 0.0F;
        p.rightArmPosY = 0.0F;
        p.rightArmPosZ = 0.0F;
        p.rightElbowX = 0.0F;
        p.rightBladePitchDeg = Mth.lerp(guard, p.rightBladePitchDeg, 16.0F * w);
        p.rightBladeRollDeg = Mth.lerp(guard, p.rightBladeRollDeg, 0.0F);
        p.rightBladeYawDeg = 0.0F;

        p.manualBodyOffsetWeight = Mth.lerp(guard, p.manualBodyOffsetWeight, 0.0F);
        p.bodyPosY = Mth.lerp(guard, p.bodyPosY, 0.0F);
        p.headPosY = Mth.lerp(guard, p.headPosY, 0.0F);
        p.headPosZ = Mth.lerp(guard, p.headPosZ, 0.0F);
        p.legSwingScale = Mth.lerp(guard, p.legSwingScale, 1.0F);

        p.elbowWeight = 0.0F;
        p.kneeWeight = 0.0F;

        float guardLeg = Mth.clamp(1.0F - moveWeight * 1.25F, 0.0F, 1.0F) * w;
        p.leftLegX = Mth.lerp(guard, p.leftLegX, -0.22F * guardLeg);
        p.leftLegY = 0.0F;
        p.leftLegZ = Mth.lerp(guard, p.leftLegZ, -0.08F * guardLeg);
        p.rightLegX = Mth.lerp(guard, p.rightLegX, 0.22F * guardLeg);
        p.rightLegY = 0.0F;
        p.rightLegZ = Mth.lerp(guard, p.rightLegZ, 0.08F * guardLeg);
        p.leftLegPosY = 0.0F;
        p.leftLegPosZ = 0.0F;
        p.rightLegPosY = 0.0F;
        p.rightLegPosZ = 0.0F;
        p.legWeight = Mth.lerp(guard, p.legWeight, guardLeg);
    }

    // ==================== CHUỖI ĐÁNH THƯỜNG 6 ĐÒN KALI/SILAT (REVERSE GRIP 2 TAY) ====================

    // ==================== 6-HIT HYBRID GRIP COMBO (PHẢI THUẬN - TRÁI NGƯỢC) ====================

    /** Hit 1 (0.85x): Chém chéo thuận tay phải từ trên-phải xuống dưới-trái, tay trái thu hông (hoặc nối đà chạy). */
    private static void applyHit1DiagonalRight(FullBodyPose p, float alpha, float w, float runDamp,
                                               float runYawScale, float sprint) {
        float exp = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.46F, 0.0F, 1.0F));
        float rootYaw = Mth.lerp(exp, -18.0F, 24.0F) * runYawScale;

        p.rootYawDeg = rootYaw * w;
        p.rootPitchDeg = 0.0F;
        p.rootRollDeg = (3.5F * exp * runDamp) * w;
        p.rootTranslateY = (-0.04F * runDamp) * w;

        p.bodyX = Mth.lerp(sprint, 0.12F, 0.20F) * w;
        p.bodyY = Mth.lerp(exp, 0.14F, -0.18F) * w;
        p.headAddX = -0.08F * w;
        p.headAddY = Mth.clamp(rootYaw * Mth.DEG_TO_RAD * 0.85F, -0.70F, 0.70F) * w;

        p.rightArmX = Mth.lerp(exp, -1.96F, -0.62F) * w;
        p.rightArmY = Mth.lerp(exp, 0.76F, -0.76F) * w;
        p.rightArmZ = Mth.lerp(exp, -0.22F, -0.28F) * w;
        p.rightElbowX = Mth.lerp(exp, -0.20F, -0.14F) * w;
        p.rightBladePitchDeg = Mth.lerp(exp, -56.0F, -64.0F) * w;
        p.rightBladeRollDeg = Mth.lerp(exp, 12.0F, 16.0F) * w;
        p.rightBladeYawDeg = 52.0F * w;

        p.leftArmX = Mth.lerp(sprint, -0.42F + exp * 0.18F, 0.62F) * w;
        p.leftArmY = Mth.lerp(sprint, 0.28F, 0.14F) * w;
        p.leftArmZ = Mth.lerp(sprint, -0.30F, -0.38F) * w;
        p.leftElbowX = Mth.lerp(sprint, -0.48F, -0.18F) * w;
        p.leftBladePitchDeg = Mth.lerp(sprint, 4.0F, 34.0F) * w;
        p.leftBladeRollDeg = Mth.lerp(sprint, 8.0F, 10.0F) * w;

        p.leftLegX = (-0.34F * runDamp) * w;
        p.leftKneeX = 0.36F;
        p.rightLegX = (0.30F * runDamp) * w;
        p.rightKneeX = 0.32F;
    }

    /** Hit 2 (0.90x): Tay trái cầm ngược vung móc ngang ngực từ dưới-trái lên trên-phải. */
    private static void applyHit2ReverseLeftHook(FullBodyPose p, float alpha, float w, float runDamp,
                                                 float runYawScale, float sprint) {
        float exp = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.46F, 0.0F, 1.0F));
        float rootYaw = Mth.lerp(exp, 20.0F, -24.0F) * runYawScale;

        p.rootYawDeg = rootYaw * w;
        p.rootPitchDeg = 0.0F;
        p.rootRollDeg = (-3.5F * exp * runDamp) * w;
        p.rootTranslateY = (-0.04F * runDamp) * w;

        p.bodyX = Mth.lerp(sprint, 0.14F, 0.20F) * w;
        p.bodyY = Mth.lerp(exp, -0.14F, 0.18F) * w;
        p.headAddX = -0.08F * w;
        p.headAddY = Mth.clamp(rootYaw * Mth.DEG_TO_RAD * 0.85F, -0.70F, 0.70F) * w;

        p.leftArmX = Mth.lerp(exp, -0.74F, -1.68F) * w;
        p.leftArmY = Mth.lerp(exp, -0.76F, 0.80F) * w;
        p.leftArmZ = Mth.lerp(exp, -0.48F, -0.18F) * w;
        p.leftElbowX = Mth.lerp(exp, -0.30F, -0.14F) * w;
        p.leftBladePitchDeg = Mth.lerp(exp, 14.0F, 24.0F) * w;
        p.leftBladeRollDeg = Mth.lerp(exp, -14.0F, -12.0F) * w;

        p.rightArmX = Mth.lerp(sprint, 0.18F + exp * 0.22F, 0.44F) * w;
        p.rightArmY = Mth.lerp(sprint, -0.20F, -0.16F) * w;
        p.rightArmZ = Mth.lerp(sprint, 0.32F, 0.34F) * w;
        p.rightElbowX = Mth.lerp(sprint, -0.45F, -0.32F) * w;
        p.rightBladePitchDeg = Mth.lerp(sprint, 8.0F, -14.0F) * w;
        p.rightBladeRollDeg = Mth.lerp(sprint, 0.0F, 10.0F) * w;

        p.rightLegX = (-0.36F * runDamp) * w;
        p.rightKneeX = 0.40F;
        p.leftLegX = (0.32F * runDamp) * w;
        p.leftKneeX = 0.36F;
    }

    /** Hit 3 (0.65x x2): Kéo cắt chữ X đồng thời 2 tay chéo từ ngoài-trên vào tâm ngực. */
    private static void applyHit3DualXCut(FullBodyPose p, float alpha, float w, float runDamp, float sprint) {
        float slash = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.44F, 0.0F, 1.0F));

        p.rootPitchDeg = 0.0F;
        p.rootTranslateY = (-0.05F * slash * runDamp) * w;
        p.rootTranslateZ = (0.10F * slash * runDamp) * w;

        p.bodyX = Mth.lerp(sprint, Mth.lerp(slash, 0.10F, 0.16F), 0.20F) * w;
        p.headAddX = -0.08F * w;

        p.rightArmX = Mth.lerp(slash, -1.86F, -0.68F) * w;
        p.rightArmY = Mth.lerp(slash, 0.72F, -0.72F) * w;
        p.rightArmZ = Mth.lerp(slash, -0.16F, -0.28F) * w;
        p.rightElbowX = Mth.lerp(slash, -0.18F, -0.16F) * w;
        p.rightBladePitchDeg = Mth.lerp(slash, -54.0F, -62.0F) * w;
        p.rightBladeRollDeg = Mth.lerp(slash, 12.0F, 16.0F) * w;
        p.rightBladeYawDeg = 48.0F * w;

        p.leftArmX = Mth.lerp(slash, -1.82F, -0.68F) * w;
        p.leftArmY = Mth.lerp(slash, -0.72F, 0.72F) * w;
        p.leftArmZ = Mth.lerp(slash, 0.16F, 0.28F) * w;
        p.leftElbowX = Mth.lerp(slash, -0.18F, -0.16F) * w;
        p.leftBladePitchDeg = Mth.lerp(slash, 16.0F, 24.0F) * w;
        p.leftBladeRollDeg = Mth.lerp(slash, -12.0F, -14.0F) * w;

        p.leftLegX = (-0.36F * runDamp) * w;
        p.leftKneeX = 0.40F;
        p.rightLegX = (0.34F * runDamp) * w;
        p.rightKneeX = 0.36F;
    }

    /** Hit 4 (0.45x x3): Tam Liên Kích tốc độ cao dao động 3 nhịp R -> L -> R. */
    private static void applyHit4RapidTriFlurry(FullBodyPose p, float alpha, float w, float runDamp,
                                                float runYawScale, float sprint) {
        float flurryT = Mth.clamp(alpha / 0.78F, 0.0F, 1.0F);
        float oscR = Mth.sin(flurryT * Mth.PI * 3.0F);
        float oscL = Mth.sin(Mth.clamp(flurryT - 0.14F, 0.0F, 1.0F) * Mth.PI * 3.0F);
        float rootYaw = (oscR * 16.0F) * runYawScale;

        p.rootYawDeg = rootYaw * w;
        p.rootPitchDeg = 0.0F;
        p.rootTranslateY = (-0.05F * runDamp) * w;

        p.bodyX = Mth.lerp(sprint, 0.14F, 0.20F) * w;
        p.bodyY = (-oscR * 0.16F) * w;
        p.headAddX = -0.07F * w;
        p.headAddY = Mth.clamp(rootYaw * Mth.DEG_TO_RAD * 0.85F, -0.60F, 0.60F) * w;

        p.rightArmX = (-1.22F - oscR * 0.32F) * w;
        p.rightArmY = (-oscR * 0.68F) * w;
        p.rightArmZ = (0.16F - oscR * 0.24F) * w;
        p.rightElbowX = -0.22F * w;
        p.rightBladePitchDeg = (-58.0F - oscR * 8.0F) * w;
        p.rightBladeRollDeg = 12.0F * w;
        p.rightBladeYawDeg = 52.0F * w;

        p.leftArmX = (-1.18F + oscL * 0.32F) * w;
        p.leftArmY = (oscL * 0.66F) * w;
        p.leftArmZ = (-0.16F + oscL * 0.24F) * w;
        p.leftElbowX = -0.22F * w;
        p.leftBladePitchDeg = (16.0F + oscL * 8.0F) * w;
        p.leftBladeRollDeg = -12.0F * w;

        p.leftLegX = (-0.32F * runDamp) * w;
        p.leftKneeX = 0.36F;
        p.rightLegX = (0.30F * runDamp) * w;
        p.rightKneeX = 0.34F;
    }

    /** Hit 5 (1.15x, 360°): Xoay tròn 360° ngược chiều kim đồng hồ khớp vệt chém Đỏ–Xanh. */
    private static void applyHit5Spin360Cleave(FullBodyPose p, float alpha, float w, float runDamp) {
        float spin = DualBladeAnimState.easeOutCubic(Mth.clamp(alpha / 0.56F, 0.0F, 1.0F));
        float spread = Mth.sin(Mth.clamp(alpha / 0.80F, 0.0F, 1.0F) * Mth.PI);

        p.rootYawDeg = (spin * 360.0F) * w;
        p.rootPitchDeg = 0.0F;
        p.rootRollDeg = (-5.0F * spread * runDamp) * w;
        p.rootTranslateY = (-0.05F * spread * runDamp) * w;

        p.bodyX = (0.14F * spread) * w;
        p.headAddX = -0.06F * w;

        p.rightArmX = (-1.36F) * w;
        p.rightArmY = (-0.25F * spread) * w;
        p.rightArmZ = (1.18F * spread) * w;
        p.rightElbowX = -0.14F * w;
        p.rightBladePitchDeg = -76.0F * w;
        p.rightBladeRollDeg = 0.0F;
        p.rightBladeYawDeg = 82.0F * w;

        p.leftArmX = (-1.36F) * w;
        p.leftArmY = (0.25F * spread) * w;
        p.leftArmZ = (-1.18F * spread) * w;
        p.leftElbowX = -0.14F * w;
        p.leftBladePitchDeg = 14.0F * w;
        p.leftBladeRollDeg = -10.0F * spread * w;

        p.leftLegX = (-0.32F * runDamp) * w;
        p.leftKneeX = 0.36F;
        p.rightLegX = (0.30F * runDamp) * w;
        p.rightKneeX = 0.34F;
    }

    /** Hit 6 (1.25x x2 + Hitstop 3t): Vung cao dang rộng hai bên rồi bổ chéo chữ X dứt điểm cực mạnh. */
    private static void applyHit6HeavyXFinisher(FullBodyPose p, float alpha, float w, float runDamp, float moveWeight) {
        float wind = Mth.clamp(alpha / 0.12F, 0.0F, 1.0F);
        float slash = DualBladeAnimState.easeOutExpo(Mth.clamp((alpha - 0.12F) / 0.34F, 0.0F, 1.0F));
        float hold = DualBladeAnimState.poseHoldEnvelope(alpha);

        p.rootPitchDeg = 0.0F;
        p.rootTranslateY = Mth.lerp(slash, -0.02F, -0.10F * hold) * runDamp * w;
        p.rootTranslateZ = (0.16F * slash * runDamp) * w;

        p.bodyX = Mth.lerp(slash, -0.04F * wind, 0.18F) * w;
        p.headAddX = -0.10F * w;

        if (alpha < 0.12F) {
            float u = DualBladeAnimState.easeOutCubic(wind);
            p.rightArmX = Mth.lerp(u, -0.60F, -2.14F) * w;
            p.rightArmY = Mth.lerp(u, 0.0F, 0.62F) * w;
            p.rightArmZ = Mth.lerp(u, 0.24F, -0.42F) * w;
            p.rightBladePitchDeg = -50.0F * w;
            p.rightBladeRollDeg = 14.0F * w;
            p.rightBladeYawDeg = 44.0F * w;

            p.leftArmX = Mth.lerp(u, -0.60F, -2.10F) * w;
            p.leftArmY = Mth.lerp(u, 0.0F, -0.62F) * w;
            p.leftArmZ = Mth.lerp(u, -0.24F, 0.42F) * w;
            p.leftBladePitchDeg = 14.0F * w;
            p.leftBladeRollDeg = -14.0F * w;
        } else {
            p.rightArmX = Mth.lerp(slash, -2.14F, -0.56F) * w;
            p.rightArmY = Mth.lerp(slash, 0.62F, -0.78F) * w;
            p.rightArmZ = Mth.lerp(slash, -0.42F, -0.32F) * w;
            p.rightBladePitchDeg = Mth.lerp(slash, -50.0F, -64.0F) * w;
            p.rightBladeRollDeg = Mth.lerp(slash, 14.0F, 18.0F) * w;
            p.rightBladeYawDeg = 44.0F * w;

            p.leftArmX = Mth.lerp(slash, -2.10F, -0.58F) * w;
            p.leftArmY = Mth.lerp(slash, -0.62F, 0.78F) * w;
            p.leftArmZ = Mth.lerp(slash, 0.42F, 0.32F) * w;
            p.leftBladePitchDeg = Mth.lerp(slash, 14.0F, 24.0F) * w;
            p.leftBladeRollDeg = -14.0F * w;
        }
        p.rightElbowX = -0.18F * w;
        p.leftElbowX = -0.18F * w;

        float legMix = w * (1.0F - moveWeight * 0.5F);
        p.leftLegX = (-0.42F * legMix);
        p.leftKneeX = 0.46F;
        p.rightLegX = (0.38F * legMix);
        p.rightKneeX = 0.42F;
        p.fovOffsetDeg = (4.0F * slash * hold) * w;
    }

    // ==================== 4 NHÁNH COMBO MỞ RỘNG ====================

    /** Nhảy không chiến (GUILLOTINE_DROP): Giơ song đao rồi lao bổ dốc xuống đất. */
    private static void applyGuillotineDrop(FullBodyPose p, DualBladeAnimState st,
                                            float alpha, float partialTick, float w) {
        if (st.plunging && !st.plungeLanded) {
            float dropAge = st.plungeTicks + partialTick;
            float raise = Mth.clamp(dropAge / 3.0F, 0.0F, 1.0F);
            p.rootPitchDeg = (-7.0F * raise) * w;
            p.bodyX = (0.18F * raise) * w;
            p.headAddX = -0.12F * w;
            p.rightArmX = Mth.lerp(raise, -2.35F, -2.65F) * w;
            p.rightArmZ = 0.32F * w;
            p.rightBladePitchDeg = 22.0F * w;
            p.leftArmX = Mth.lerp(raise, -2.25F, -2.55F) * w;
            p.leftArmZ = -0.32F * w;
            p.leftBladePitchDeg = 10.0F * w;
            p.leftBladeRollDeg = 10.0F * w;
            p.leftLegX = -0.45F * w;
            p.leftKneeX = 0.65F;
            p.rightLegX = 0.30F * w;
            p.rightKneeX = 0.38F;
            return;
        }
        float slam = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.55F, 0.0F, 1.0F));
        p.rootPitchDeg = (-6.0F * (1.0F - slam * 0.5F)) * w;
        p.rootTranslateY = (-0.12F * (1.0F - slam * 0.5F)) * w;
        p.bodyX = 0.22F * w;
        p.headAddX = -0.14F * w;
        p.rightArmX = Mth.lerp(slam, -2.55F, -0.42F) * w;
        p.rightArmZ = Mth.lerp(slam, 0.32F, 0.54F) * w;
        p.rightBladePitchDeg = 26.0F * w;
        p.leftArmX = Mth.lerp(slam, -2.45F, -0.46F) * w;
        p.leftArmZ = Mth.lerp(slam, -0.32F, -0.54F) * w;
        p.leftBladePitchDeg = 10.0F * w;
        p.leftBladeRollDeg = 12.0F * w;
        p.leftLegX = -0.54F * w;
        p.leftKneeX = 0.68F;
        p.rightLegX = 0.44F * w;
        p.rightKneeX = 0.52F;
    }

    /** Sprint + LMB (LOW_SLIP_LUNGE): Đồng bộ 1:1 với DUAL_SPRINT_THRUST (Eclipse Piercing Lunge) của Togetsu. */
    private static void applyLowSlipLunge(FullBodyPose p, float alpha, float w, float runDamp,
                                          float moveWeight, float sprint) {
        float s = DualBladeAnimState.easeOutExpo(Mth.clamp((alpha - 0.14F) / 0.38F, 0.0F, 1.0F));
        float env = DualBladeAnimState.poseHoldEnvelope(alpha);
        float rootYaw = Mth.lerp(s, -16.0F, 16.0F) * (0.76F + 0.24F * runDamp);

        p.rootPitchDeg = 0.0F;
        p.rootYawDeg = rootYaw * w;
        p.rootRollDeg = 0.0F;
        p.rootTranslateY = Mth.lerp(s, -0.115F, -0.145F) * w;

        p.bodyX = Mth.lerp(s, 22.0F, 28.0F) * Mth.DEG_TO_RAD * w;
        p.bodyY = Mth.lerp(s, 22.0F, -24.0F) * Mth.DEG_TO_RAD * w;
        p.bodyZ = Mth.lerp(s, -3.5F, 3.5F) * Mth.DEG_TO_RAD * w;
        p.headAddX = Mth.lerp(s, -16.0F, -22.0F) * Mth.DEG_TO_RAD * w;
        p.headAddY = Mth.clamp(rootYaw * Mth.DEG_TO_RAD, -0.85F, 0.85F) * w;
        p.headAddZ = -p.bodyZ * 0.55F;

        p.elbowWeight = 1.0F;
        p.rightArmX = Mth.lerp(s, 18.0F, -82.0F) * Mth.DEG_TO_RAD * w;
        p.rightArmY = Mth.lerp(s, 20.0F, -12.0F) * Mth.DEG_TO_RAD * w;
        p.rightArmZ = Mth.lerp(s, 24.0F, 8.0F) * Mth.DEG_TO_RAD * w;
        p.rightElbowX = Mth.lerp(s, -60.0F, -12.0F) * Mth.DEG_TO_RAD * w;

        p.leftArmX = Mth.lerp(s, 24.0F, 36.0F) * Mth.DEG_TO_RAD * w;
        p.leftArmY = Mth.lerp(s, -22.0F, -26.0F) * Mth.DEG_TO_RAD * w;
        p.leftArmZ = Mth.lerp(s, -30.0F, -38.0F) * Mth.DEG_TO_RAD * w;
        p.leftElbowX = Mth.lerp(s, -30.0F, -22.0F) * Mth.DEG_TO_RAD * w;

        p.legSwingScale = 1.0F;
        p.legWeight = Mth.clamp(1.0F - moveWeight * 1.15F, 0.0F, 1.0F) * (1.0F - sprint) * w;
        p.kneeWeight = p.legWeight;
        p.rightLegX = -28.0F * Mth.DEG_TO_RAD * w;
        p.rightLegY = -6.0F * Mth.DEG_TO_RAD * w;
        p.rightLegZ = 8.0F * Mth.DEG_TO_RAD * w;
        p.leftLegX = 30.0F * Mth.DEG_TO_RAD * w;
        p.leftLegY = -10.0F * Mth.DEG_TO_RAD * w;
        p.leftLegZ = -8.0F * Mth.DEG_TO_RAD * w;

        p.rightBladePitchDeg = Mth.rotLerp(s, -27.90F, -100.40F) * w;
        p.rightBladeRollDeg = Mth.rotLerp(s, -32.62F, -2.34F) * w;
        p.rightBladeYawDeg = Mth.rotLerp(s, 5.40F, 62.52F) * w;

        p.leftBladePitchDeg = 58.0F * w;
        p.leftBladeRollDeg = 14.0F * w;
        p.leftBladeYawDeg = 0.0F;
        p.fovOffsetDeg = (3.5F * env) * w;
    }

    /** Shift + W + LMB (TWIN_SPIRAL_PIERCE): Lướt khoan xoắn 5b xé giáp + chảy máu 3s. */
    private static void applyTwinSpiralPierce(FullBodyPose p, float alpha, float w) {
        float drill = DualBladeAnimState.easeOutCubic(Mth.clamp(alpha / 0.85F, 0.0F, 1.0F));
        float env = Mth.sin(Mth.clamp(alpha, 0.0F, 1.0F) * Mth.PI);

        p.rootRollDeg = (drill * 720.0F) * w;
        p.rootPitchDeg = (-8.0F * env) * w;
        p.bodyX = (0.20F * env) * w;
        p.headAddX = -0.12F * w;

        p.rightArmX = -1.56F * w;
        p.rightArmZ = 0.14F * w;
        p.rightElbowX = -0.08F * w;
        p.rightBladePitchDeg = 12.0F * w;

        p.leftArmX = -1.44F * w;
        p.leftArmZ = -0.24F * w;
        p.leftElbowX = -0.12F * w;
        p.leftBladePitchDeg = 12.0F * w;
        p.leftBladeRollDeg = 14.0F * env * w;

        p.leftLegX = 0.28F * w;
        p.rightLegX = 0.34F * w;
        p.fovOffsetDeg = (6.0F * env) * w;
    }

    /** Shift + S + LMB (REVERSE_SWEEPING_RETREAT): Quét ngang rộng hai tay hất lùi 3.5b + Làm chậm II. */
    private static void applyReverseSweepingRetreat(FullBodyPose p, float alpha, float w) {
        float sweep = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.52F, 0.0F, 1.0F));
        float hop = Mth.sin(Mth.clamp(alpha, 0.0F, 1.0F) * Mth.PI);
        float rootYaw = Mth.lerp(sweep, -16.0F, 18.0F);

        p.rootYawDeg = rootYaw * w;
        p.rootPitchDeg = (6.0F * hop) * w;
        p.rootTranslateY = (0.10F * hop) * w;
        p.bodyX = (-0.12F * hop) * w;
        p.headAddY = Mth.clamp(rootYaw * Mth.DEG_TO_RAD * 0.80F, -0.55F, 0.55F) * w;

        p.rightArmX = Mth.lerp(sweep, -1.38F, -1.34F) * w;
        p.rightArmY = Mth.lerp(sweep, 0.86F, -0.82F) * w;
        p.rightArmZ = Mth.lerp(sweep, 0.20F, -0.14F) * w;
        p.rightElbowX = -0.14F * w;
        p.rightBladePitchDeg = Mth.lerp(sweep, -80.0F, -82.0F) * w;
        p.rightBladeRollDeg = 0.0F;
        p.rightBladeYawDeg = 85.0F * w;

        p.leftArmX = Mth.lerp(sweep, -1.32F, -1.28F) * w;
        p.leftArmY = Mth.lerp(sweep, -0.82F, 0.80F) * w;
        p.leftArmZ = Mth.lerp(sweep, -0.22F, 0.14F) * w;
        p.leftElbowX = -0.14F * w;
        p.leftBladePitchDeg = Mth.lerp(sweep, 24.0F, 28.0F) * w;
        p.leftBladeRollDeg = -10.0F * w;

        p.leftLegX = (-0.36F * hop) * w;
        p.leftKneeX = 0.45F;
        p.rightLegX = (-0.24F * hop) * w;
        p.rightKneeX = 0.36F;
    }

    // ==================== SPINNING SLASH (LEVI ACKERMAN) & PARRY ====================

    /** GĐ 1 Spinning Slash (14t): Xoay ngang cưa xích 3 vòng liên hoàn trong khi lướt 7.5b! */
    private static void applySpinningSlashDash(FullBodyPose p, float alpha, float w) {
        p.rootYawDeg = (alpha * 1080.0F) * w;
        p.rootPitchDeg = (-8.0F) * w;
        p.rootRollDeg = (-6.0F * Mth.sin(alpha * Mth.PI * 4.0F)) * w;
        p.rootTranslateY = (-0.08F) * w;

        p.bodyX = 0.22F * w;
        p.headAddX = -0.14F * w;

        p.rightArmX = -1.46F * w;
        p.rightArmZ = 1.24F * w;
        p.rightElbowX = -0.10F * w;
        p.rightBladePitchDeg = -76.0F * w;
        p.rightBladeRollDeg = 0.0F;
        p.rightBladeYawDeg = 82.0F * w;

        p.leftArmX = -1.46F * w;
        p.leftArmZ = -1.24F * w;
        p.leftElbowX = -0.10F * w;
        p.leftBladePitchDeg = 14.0F * w;
        p.leftBladeYawDeg = -18.0F * w;

        p.leftLegX = 0.34F * w;
        p.leftKneeX = 0.40F;
        p.rightLegX = 0.38F * w;
        p.rightKneeX = 0.44F;
        p.fovOffsetDeg = 7.5F * w;
    }

    /** GĐ 2 Spinning Slash Finisher: Phanh gấp, bung chém chữ X Đỏ-Xanh khổng lồ trước mặt! */
    private static void applySpinningSlashFinisher(FullBodyPose p, float alpha, float w) {
        float cleave = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.45F, 0.0F, 1.0F));
        float hold = DualBladeAnimState.poseHoldEnvelope(alpha);

        p.rootPitchDeg = 0.0F;
        p.rootTranslateY = (-0.12F * hold) * w;
        p.bodyX = (0.18F * hold) * w;
        p.headAddX = -0.10F * w;

        p.rightArmX = Mth.lerp(cleave, -1.96F, -0.68F) * w;
        p.rightArmY = Mth.lerp(cleave, -0.66F, 0.92F) * w;
        p.rightArmZ = Mth.lerp(cleave, 0.24F, 0.72F) * w;
        p.rightElbowX = Mth.lerp(cleave, -0.16F, -0.14F) * w;
        p.rightBladePitchDeg = Mth.lerp(cleave, -54.0F, -60.0F) * w;
        p.rightBladeRollDeg = Mth.lerp(cleave, -14.0F, -16.0F) * w;
        p.rightBladeYawDeg = -44.0F * w;

        p.leftArmX = Mth.lerp(cleave, -1.92F, -0.68F) * w;
        p.leftArmY = Mth.lerp(cleave, 0.66F, -0.92F) * w;
        p.leftArmZ = Mth.lerp(cleave, -0.24F, -0.72F) * w;
        p.leftElbowX = Mth.lerp(cleave, -0.16F, -0.14F) * w;
        p.leftBladePitchDeg = Mth.lerp(cleave, 14.0F, 22.0F) * w;
        p.leftBladeRollDeg = 14.0F * w;

        p.leftLegX = -0.44F * w;
        p.leftKneeX = 0.50F;
        p.rightLegX = 0.40F * w;
        p.rightKneeX = 0.44F;
        p.fovOffsetDeg = (6.5F * hold) * w;
    }

    private static void applyDaggerDeflectParry(FullBodyPose p, float alpha, float w) {
        float impact = Mth.sin(Mth.clamp(alpha / 0.65F, 0.0F, 1.0F) * Mth.PI);
        p.rootYawDeg = (-14.0F * impact) * w;
        p.rootPitchDeg = 0.0F;
        p.bodyX = (0.12F * impact) * w;
        p.leftArmX = (-1.14F - 0.22F * impact) * w;
        p.leftArmY = (0.56F + 0.14F * impact) * w;
        p.leftArmZ = -0.12F * w;
        p.leftBladePitchDeg = 4.0F * w;
        p.leftBladeRollDeg = (-35.0F - 10.0F * impact) * w;
        p.rightArmX = (0.28F - 0.42F * impact) * w;
        p.rightArmZ = (0.34F + 0.22F * impact) * w;
        p.rightBladePitchDeg = 20.0F * w;
        p.leftLegX = -0.26F * w;
        p.rightLegX = 0.24F * w;
    }

    private static void applyParryLethalCounter(FullBodyPose p, float alpha, float w, float runDamp, float runYawScale) {
        float cleave = DualBladeAnimState.easeOutExpo(Mth.clamp(alpha / 0.45F, 0.0F, 1.0F));
        float hold = DualBladeAnimState.poseHoldEnvelope(alpha);
        float rootYaw = Mth.lerp(cleave, -16.0F, 20.0F) * runYawScale;

        p.rootYawDeg = rootYaw * w;
        p.rootPitchDeg = 0.0F;
        p.rootTranslateY = (-0.10F * hold) * w;
        p.bodyX = (0.18F * hold) * w;
        p.bodyY = Mth.lerp(cleave, 0.14F, -0.16F) * w;
        p.headAddX = -0.10F * w;
        p.headAddY = Mth.clamp(rootYaw * Mth.DEG_TO_RAD * 0.85F, -0.60F, 0.60F) * w;

        p.rightArmX = Mth.lerp(cleave, -1.92F, -0.64F) * w;
        p.rightArmY = Mth.lerp(cleave, 0.68F, -0.74F) * w;
        p.rightArmZ = Mth.lerp(cleave, -0.18F, -0.28F) * w;
        p.rightElbowX = Mth.lerp(cleave, -0.16F, -0.14F) * w;
        p.rightBladePitchDeg = Mth.lerp(cleave, -56.0F, -64.0F) * w;
        p.rightBladeRollDeg = Mth.lerp(cleave, 12.0F, 16.0F) * w;
        p.rightBladeYawDeg = 48.0F * w;

        p.leftArmX = Mth.lerp(cleave, -0.74F, -1.58F) * w;
        p.leftArmY = Mth.lerp(cleave, -0.66F, 0.74F) * w;
        p.leftArmZ = Mth.lerp(cleave, -0.44F, -0.12F) * w;
        p.leftElbowX = Mth.lerp(cleave, -0.22F, -0.14F) * w;
        p.leftBladePitchDeg = Mth.lerp(cleave, 14.0F, 22.0F) * w;
        p.leftBladeRollDeg = -12.0F * w;

        p.leftLegX = (-0.42F * runDamp) * w;
        p.leftKneeX = 0.46F;
        p.rightLegX = (0.38F * runDamp) * w;
        p.rightKneeX = 0.42F;
        p.fovOffsetDeg = (5.0F * hold) * w;
    }
}
