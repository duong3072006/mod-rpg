package com.abyssalrpg.client.anim;

import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.client.renderer.vfx.SeaWeaponsVfxRenderer;
import com.abyssalrpg.combat.SeaWeaponsMoveType;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Hệ thống Rig Animation Toàn Thân cho cặp vũ khí biển **Hải Thần Đinh Ba (Tay Phải) & Đèn Lồng Biển (Tay Trái)**:
 * - **Đứng / Đi bộ:** Tay phải cầm Đinh Ba uy phong ngang hông-trước; tay trái nâng nhẹ Đèn Lồng Biển phía trước-trái soi đường!
 * - **Chạy nước rút:** Tay phải kẹp Đinh Ba xuôi lùi sau xé gió; tay trái giữ Đèn Lồng gọn bên trước-trái.
 * - **Combo 3 nhịp Đinh Ba (LMB):** Đâm thẳng (`THRUST_1`) -> Quét ngang sóng lam (`SWEEP_2`) -> Giáng đinh ba (`TRIDENT_SLAM_3`).
 * - **Sóng Triều (RMB — Đèn Lồng tay trái):** Tay trái giơ cao Đèn Lồng sáng rực rồi đẩy mạnh về trước dựng Tường Sóng Triều 18 block!
 * - **Xoáy Nước (`[R]` / `Shift+RMB` — Đinh Ba tay phải):** Tay phải xoay giơ cao Đinh Ba rồi đâm cắm thẳng xuống đáy triệu hồi Xoáy Nước!
 */
public final class SeaWeaponsAnimManager {
    private static final float STANCE_BLEND_RATE = 0.16F;
    private static final float SPRINT_BLEND_RATE = 0.18F;

    private static final class PlayerState {
        float prevStance = 0.0F;
        float stance = 0.0F;
        float prevSprint = 0.0F;
        float sprint = 0.0F;

        boolean attacking = false;
        SeaWeaponsMoveType move = SeaWeaponsMoveType.THRUST_1;
        long startTick = -1000L;
        float durationTicks = 10.0F;
        float hitStopLeft = 0.0F;
        float hitStopAcc = 0.0F;

        final FullBodyPose idlePose = new FullBodyPose();
        final FullBodyPose lastComputedPose = new FullBodyPose();
        final FullBodyPose reusablePose = new FullBodyPose();
        long lastSeenTick = 0L;

        float getStance(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevStance, stance), 0.0F, 1.0F);
        }

        float getSprint(float pt) {
            return Mth.clamp(Mth.lerp(pt, prevSprint, sprint), 0.0F, 1.0F);
        }

        float getElapsed(long tick, float pt) {
            float raw = (tick - startTick) + pt;
            float frozen = hitStopAcc + (hitStopLeft > 0.0F ? Math.min(pt, hitStopLeft) : 0.0F);
            return Math.max(0.0F, raw - frozen);
        }

        boolean isActive(long tick, float pt) {
            if (!attacking) return false;
            float e = getElapsed(tick, pt);
            return e >= -0.25F && e < durationTicks;
        }

        float getAlpha(long tick, float pt) {
            if (!attacking || durationTicks <= 0.1F) return 0.0F;
            return Mth.clamp(getElapsed(tick, pt) / durationTicks, 0.0F, 1.0F);
        }
    }

    private static final Map<Integer, PlayerState> STATES = new HashMap<>();
    private static long clientTick = 0L;
    private static ClientLevel lastLevel = null;

    private SeaWeaponsAnimManager() {}

    public static long getClientTick() {
        return clientTick;
    }

    public static boolean isHoldingSeaWeapons(@Nullable Player player) {
        return player != null
                && player.isAlive()
                && player.getMainHandItem().is(ModItems.SEA_TRIDENT)
                && !player.isFallFlying()
                && !player.isSwimming()
                && !player.isSleeping()
                && !player.isAutoSpinAttack();
    }

    public static boolean shouldMirrorLanternOffhand(@Nullable Player player) {
        return player != null
                && player.getMainHandItem().is(ModItems.SEA_TRIDENT)
                && player.getOffhandItem().isEmpty();
    }

    @Nullable
    public static FullBodyPose getLastComputedPose(int playerId) {
        PlayerState st = STATES.get(playerId);
        return (st != null && st.stance > 0.002F) ? st.lastComputedPose : null;
    }

    public static float getActionProgress(int playerId, float pt) {
        PlayerState st = STATES.get(playerId);
        return (st != null && st.isActive(clientTick, pt)) ? st.getAlpha(clientTick, pt) : 0.0F;
    }

    public static SeaWeaponsMoveType getMoveType(int playerId) {
        PlayerState st = STATES.get(playerId);
        return st != null ? st.move : SeaWeaponsMoveType.THRUST_1;
    }

    public static float getSprintBlend(int playerId, float pt) {
        PlayerState st = STATES.get(playerId);
        return st != null ? smootherstep(st.getSprint(pt) * st.getStance(pt)) : 0.0F;
    }

    public static float getCastGlowBoost(int playerId, boolean isLantern) {
        PlayerState st = STATES.get(playerId);
        if (st == null || !st.isActive(clientTick, 0.0F)) return 0.0F;
        float a = st.getAlpha(clientTick, 0.0F);
        if (isLantern && st.move == SeaWeaponsMoveType.LANTERN_TIDAL_WAVE) {
            return Mth.sin(a * Mth.PI);
        }
        if (!isLantern && st.move == SeaWeaponsMoveType.TRIDENT_WHIRLPOOL) {
            return Mth.sin(a * Mth.PI);
        }
        return 0.0F;
    }

    public static void triggerMove(int playerId, SeaWeaponsMoveType move, float durationTicks) {
        PlayerState st = STATES.computeIfAbsent(playerId, id -> new PlayerState());
        st.lastSeenTick = clientTick;
        st.attacking = true;
        st.move = move;
        st.startTick = clientTick;
        st.durationTicks = Mth.clamp(durationTicks, 5.0F, 40.0F);
        st.hitStopLeft = 0.0F;
        st.hitStopAcc = 0.0F;
    }

    public static void triggerHitStop(int playerId, float ticks) {
        PlayerState st = STATES.get(playerId);
        if (st != null && st.attacking) {
            st.hitStopLeft = Math.max(st.hitStopLeft, Mth.clamp(ticks, 0.5F, 3.0F));
        }
    }

    public static void clearAll() {
        STATES.clear();
        SeaWeaponsVfxRenderer.clear();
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
            boolean holding = isHoldingSeaWeapons(player);
            PlayerState st = STATES.get(player.getId());
            if (!holding && st == null) continue;
            if (st == null) {
                st = new PlayerState();
                STATES.put(player.getId(), st);
            }
            st.lastSeenTick = clientTick;
            st.prevStance = st.stance;
            st.prevSprint = st.sprint;

            if (holding) {
                // Instant stance lock on frame 0 -> zero equip wobble (AGENTS.md Zero-Jitter Standard)
                st.stance = 1.0F;
                st.prevStance = 1.0F;
                boolean sprinting = !player.isCrouching() && player.isSprinting()
                        && (player.walkAnimation.speed() > 0.20F || player.getDeltaMovement().horizontalDistanceSqr() > 0.008);
                st.sprint = sprinting
                        ? Math.min(1.0F, st.sprint + SPRINT_BLEND_RATE)
                        : Math.max(0.0F, st.sprint - SPRINT_BLEND_RATE);
                if (st.attacking && st.hitStopLeft > 0.0F) {
                    float step = Math.min(1.0F, st.hitStopLeft);
                    st.hitStopAcc += step;
                    st.hitStopLeft = Math.max(0.0F, st.hitStopLeft - step);
                }
                if (st.attacking && st.getElapsed(clientTick, 0.0F) >= st.durationTicks + 1.0F) {
                    st.attacking = false;
                }
            } else {
                var main = player.getMainHandItem();
                if (main.is(ModItems.DUAL_KNIFE) || main.is(ModItems.TOGETSU)
                        || main.is(ModItems.EXCALIBUR) || main.is(ModItems.MURAMASA)
                        || main.is(ModItems.CRIMSON_POLEARM)) {
                    st.stance = 0.0F;
                    st.prevStance = 0.0F;
                    st.sprint = 0.0F;
                    st.prevSprint = 0.0F;
                    st.lastComputedPose.reset();
                } else {
                    st.stance = Math.max(0.0F, st.stance - STANCE_BLEND_RATE);
                    st.sprint = Math.max(0.0F, st.sprint - SPRINT_BLEND_RATE);
                }
                st.attacking = false;
                if (st.stance <= 0.001F) {
                    st.lastComputedPose.reset();
                }
            }
        }
        if ((clientTick & 31L) == 0L && !STATES.isEmpty()) {
            STATES.entrySet().removeIf(e ->
                    (clientTick - e.getValue().lastSeenTick) > 60L
                            || (e.getValue().stance <= 0.001F && e.getValue().prevStance <= 0.001F && !e.getValue().attacking));
        }
    }

    @Nullable
    public static FullBodyPose evaluatePose(Player player, float partialTick, float limbSwingAmount, float ageInTicks) {
        PlayerState st = STATES.get(player.getId());
        boolean holding = isHoldingSeaWeapons(player);
        if (st == null) {
            if (!holding) return null;
            st = new PlayerState();
            st.stance = 1.0F;
            st.prevStance = 1.0F;
            st.lastSeenTick = clientTick;
            STATES.put(player.getId(), st);
        }
        float stance = holding ? 1.0F : smootherstep(st.getStance(partialTick));
        if (stance <= 0.002F) {
            st.lastComputedPose.reset();
            return null;
        }

        float sprint = smootherstep(st.getSprint(partialTick));
        float walkSpeed = Mth.clamp(player.walkAnimation.speed(partialTick), 0.0F, 1.0F);
        boolean crouching = player.isCrouching();
        boolean hasLantern = player.getOffhandItem().isEmpty();
        FullBodyPose pose = st.reusablePose;
        pose.reset();

        // 1. Locked v13 Poseidon Upright Pillar + Low Sea Lantern (strict 1-DOF elbows, 0% jitter)
        buildIdlePose(st.idlePose, stance, sprint, walkSpeed, crouching, hasLantern);
        pose.copyFrom(st.idlePose);

        // 2. Upgraded 3-Hit Trident Combo + Sea Skills
        if (st.isActive(clientTick, partialTick)) {
            float alpha = st.getAlpha(clientTick, partialTick);
            applyActionPose(pose, st.idlePose, st.move, alpha, hasLantern);
        }
        st.lastComputedPose.copyFrom(pose);
        return pose;
    }

    private static void buildIdlePose(FullBodyPose out, float stance, float sprint, float walkSpeed,
                                      boolean crouching, boolean hasLantern) {
        out.reset();
        // Zero-Jitter Standard: NO stride oscillation or lantern pendulum wobble on idle/walk/sprint!
        float rYaw = Mth.lerp(sprint, -8.0F, 0.0F);
        out.rootTranslateY = Mth.lerp(sprint, 0.0F, -0.05F) * stance;
        out.rootYawDeg = rYaw * stance;
        out.rootPitchDeg = 0.0F;
        out.bodyX = Mth.lerp(sprint, 0.02F, 15.0F * Mth.DEG_TO_RAD) * stance;
        out.bodyY = Mth.lerp(sprint, -0.10F, 0.0F) * stance;
        out.headAddY = (rYaw * Mth.DEG_TO_RAD) * stance; // Exact World Head Yaw = 0°
        out.headAddX = Mth.lerp(sprint, 0.0F, -12.0F * Mth.DEG_TO_RAD) * stance;

        float idleLeg = stance * Mth.clamp(1.0F - walkSpeed * 2.4F, 0.0F, 1.0F) * (1.0F - sprint) * (crouching ? 0.0F : 1.0F);
        out.legWeight = idleLeg;
        out.rightLegX = 0.12F;
        out.rightLegY = 0.0F;
        out.rightLegZ = 0.09F;
        out.leftLegX = -0.12F;
        out.leftLegY = 0.0F;
        out.leftLegZ = -0.09F;

        // Strict 1-DOF Bent-Elbow Rig (elbowY = 0, elbowZ = 0)
        out.elbowWeight = stance;

        // Right Arm (Poseidon Upright Trident -> Smooth Forward-Up Sprint, zero flip!)
        out.rightArmX = Mth.lerp(sprint, -0.52F, -18.0F * Mth.DEG_TO_RAD);
        out.rightArmY = Mth.lerp(sprint, 0.08F, 8.0F * Mth.DEG_TO_RAD);
        out.rightArmZ = Mth.lerp(sprint, 0.34F, 22.0F * Mth.DEG_TO_RAD);
        out.rightElbowX = Mth.lerp(sprint, -0.96F, -46.0F * Mth.DEG_TO_RAD);
        out.rightBladePitchDeg = Mth.rotLerp(sprint, -3.60F, -24.42F);
        out.rightBladeRollDeg = Mth.rotLerp(sprint, -22.48F, -21.10F);
        out.rightBladeYawDeg = Mth.rotLerp(sprint, 15.20F, 22.48F);
        out.rightBladeOffX = 0.0F;
        out.rightBladeOffY = Mth.lerp(sprint, 0.18F, 0.14F);
        out.rightBladeOffZ = 0.0F;

        // Left Arm (Low Relaxed Sea Lantern, rock-steady outside left hip)
        if (hasLantern) {
            out.leftArmX = Mth.lerp(sprint, -0.16F, -14.0F * Mth.DEG_TO_RAD);
            out.leftArmY = Mth.lerp(sprint, -0.06F, -4.0F * Mth.DEG_TO_RAD);
            out.leftArmZ = Mth.lerp(sprint, -0.24F, -20.0F * Mth.DEG_TO_RAD);
            out.leftElbowX = Mth.lerp(sprint, -0.44F, -28.0F * Mth.DEG_TO_RAD);
            out.leftBladePitchDeg = Mth.rotLerp(sprint, 54.78F, 46.55F);
            out.leftBladeRollDeg = Mth.rotLerp(sprint, 13.73F, 19.95F);
            out.leftBladeYawDeg = Mth.rotLerp(sprint, 4.46F, -4.26F);
            out.leftBladeOffX = 0.0F;
            out.leftBladeOffY = 0.0F;
            out.leftBladeOffZ = 0.0F;
        } else {
            out.leftArmX = -0.12F;
            out.leftArmZ = -0.10F;
            out.leftElbowX = -0.22F;
        }
        out.armWeight = stance;
    }

    private static void applyActionPose(FullBodyPose out, FullBodyPose idle, SeaWeaponsMoveType move,
                                        float alpha, boolean hasLantern) {
        float ret = (alpha > 0.78F) ? (1.0F - DualBladeAnimState.easeInOutCubic((alpha - 0.78F) / 0.22F)) : 1.0F;
        out.isAttacking = true;
        out.armWeight = 1.0F;
        out.legWeight = 0.45F * ret;
        out.elbowWeight = 1.0F;
        out.rightBladeOffX = 0.0F;
        out.rightBladeOffZ = 0.0F;
        out.leftBladeOffX = out.leftBladeOffY = out.leftBladeOffZ = 0.0F;

        switch (move) {
            case THRUST_1 -> {
                // attack_1: Đâm thẳng tầm trung | Đèn Lồng tay trái giữ ổn định ngoài sườn trái (0 va thân!)
                float thrust = easeOutExpo(Mth.clamp((alpha - 0.10F) / 0.40F, 0.0F, 1.0F));
                out.rootTranslateY = -0.06F * ret;
                out.rootYawDeg = Mth.lerp(thrust, 12.0F, -16.0F) * ret;
                out.bodyX = Mth.lerp(thrust, 0.04F, 14.0F * Mth.DEG_TO_RAD) * ret;
                out.bodyY = Mth.lerp(thrust, -16.0F * Mth.DEG_TO_RAD, 16.0F * Mth.DEG_TO_RAD) * ret;
                out.headAddY = out.rootYawDeg * Mth.DEG_TO_RAD;
                out.headAddX = -10.0F * Mth.DEG_TO_RAD * ret;

                out.rightArmX = Mth.lerp(thrust, -24.0F, -84.0F) * Mth.DEG_TO_RAD;
                out.rightArmY = Mth.lerp(thrust, 12.0F, -4.0F) * Mth.DEG_TO_RAD;
                out.rightArmZ = Mth.lerp(thrust, 28.0F, 6.0F) * Mth.DEG_TO_RAD;
                out.rightElbowX = Mth.lerp(thrust, -56.0F, -10.0F) * Mth.DEG_TO_RAD;
                out.rightBladeOffY = Mth.lerp(thrust, 0.16F, 0.12F);
                out.rightBladePitchDeg = Mth.rotLerp(thrust, -30.0F, -90.12F);
                out.rightBladeRollDeg = Mth.rotLerp(thrust, -10.0F, 10.52F);
                out.rightBladeYawDeg = Mth.rotLerp(thrust, 12.0F, 6.57F);

                out.leftArmX = -10.0F * Mth.DEG_TO_RAD;
                out.leftArmY = -6.0F * Mth.DEG_TO_RAD;
                out.leftArmZ = -22.0F * Mth.DEG_TO_RAD;
                out.leftElbowX = -28.0F * Mth.DEG_TO_RAD;
                out.leftBladePitchDeg = 49.58F;
                out.leftBladeRollDeg = 21.87F;
                out.leftBladeYawDeg = 9.53F;
                out.rightLegX = 28.0F * Mth.DEG_TO_RAD;
                out.rightLegZ = 10.0F * Mth.DEG_TO_RAD;
                out.leftLegX = -28.0F * Mth.DEG_TO_RAD;
                out.leftLegZ = -10.0F * Mth.DEG_TO_RAD;
            }
            case SWEEP_2 -> {
                // attack_2: Quét ngang cán thương | Đèn Lồng tay trái tách gọn ngoài sườn trái
                float sweep = easeOutExpo(Mth.clamp((alpha - 0.08F) / 0.46F, 0.0F, 1.0F));
                out.rootTranslateY = -0.06F * ret;
                out.rootYawDeg = Mth.lerp(sweep, -22.0F, 20.0F) * ret;
                out.bodyX = 12.0F * Mth.DEG_TO_RAD * ret;
                out.bodyY = Mth.lerp(sweep, 22.0F * Mth.DEG_TO_RAD, -20.0F * Mth.DEG_TO_RAD) * ret;
                out.headAddY = out.rootYawDeg * Mth.DEG_TO_RAD;
                out.headAddX = -8.0F * Mth.DEG_TO_RAD * ret;

                out.rightArmX = -62.0F * Mth.DEG_TO_RAD;
                out.rightArmY = Mth.lerp(sweep, 46.0F, -40.0F) * Mth.DEG_TO_RAD;
                out.rightArmZ = Mth.lerp(sweep, 34.0F, -8.0F) * Mth.DEG_TO_RAD;
                out.rightElbowX = -16.0F * Mth.DEG_TO_RAD;
                out.rightBladeOffY = 0.14F;
                out.rightBladePitchDeg = Mth.rotLerp(sweep, -84.0F, -78.08F);
                out.rightBladeRollDeg = Mth.rotLerp(sweep, 18.0F, -4.07F);
                out.rightBladeYawDeg = Mth.rotLerp(sweep, 14.0F, -10.26F);

                out.leftArmX = 6.0F * Mth.DEG_TO_RAD;
                out.leftArmY = -8.0F * Mth.DEG_TO_RAD;
                out.leftArmZ = -26.0F * Mth.DEG_TO_RAD;
                out.leftElbowX = -26.0F * Mth.DEG_TO_RAD;
                out.leftBladePitchDeg = 66.12F;
                out.leftBladeRollDeg = 25.73F;
                out.leftBladeYawDeg = -28.89F;
                out.rightLegX = -22.0F * Mth.DEG_TO_RAD;
                out.rightLegZ = 12.0F * Mth.DEG_TO_RAD;
                out.leftLegX = 24.0F * Mth.DEG_TO_RAD;
                out.leftLegZ = -12.0F * Mth.DEG_TO_RAD;
            }
            case TRIDENT_SLAM_3 -> {
                // attack_3: Lao người đâm xoáy 360° mũi Đinh Ba | Đèn Lồng tay trái giữ tĩnh ngoài sườn trái!
                float drill = easeOutExpo(Mth.clamp((alpha - 0.10F) / 0.44F, 0.0F, 1.0F));
                float spinDeg = 360.0F * Mth.clamp((alpha - 0.10F) / 0.50F, 0.0F, 1.0F);
                out.rootTranslateY = -0.10F * ret;
                out.rootYawDeg = Mth.lerp(drill, 18.0F, -22.0F) * ret;
                out.bodyX = 20.0F * Mth.DEG_TO_RAD * ret;
                out.bodyY = Mth.lerp(drill, -20.0F * Mth.DEG_TO_RAD, 20.0F * Mth.DEG_TO_RAD) * ret;
                out.headAddY = out.rootYawDeg * Mth.DEG_TO_RAD;
                out.headAddX = -16.0F * Mth.DEG_TO_RAD * ret;

                out.rightArmX = Mth.lerp(drill, -20.0F, -92.0F) * Mth.DEG_TO_RAD;
                out.rightArmY = -2.0F * Mth.DEG_TO_RAD;
                out.rightArmZ = Mth.lerp(drill, 28.0F, 4.0F) * Mth.DEG_TO_RAD;
                out.rightElbowX = Mth.lerp(drill, -64.0F, -6.0F) * Mth.DEG_TO_RAD;
                out.rightBladeOffY = 0.10F;
                out.rightBladePitchDeg = -95.19F;
                out.rightBladeRollDeg = 19.86F;
                out.rightBladeYawDeg = 49.27F + spinDeg;

                out.leftArmX = 12.0F * Mth.DEG_TO_RAD;
                out.leftArmY = -8.0F * Mth.DEG_TO_RAD;
                out.leftArmZ = -28.0F * Mth.DEG_TO_RAD;
                out.leftElbowX = -26.0F * Mth.DEG_TO_RAD;
                out.leftBladePitchDeg = 71.77F;
                out.leftBladeRollDeg = 27.70F;
                out.leftBladeYawDeg = 12.96F;
                out.rightLegX = 34.0F * Mth.DEG_TO_RAD;
                out.rightLegZ = 12.0F * Mth.DEG_TO_RAD;
                out.leftLegX = -36.0F * Mth.DEG_TO_RAD;
                out.leftLegZ = -12.0F * Mth.DEG_TO_RAD;
            }
            case LANTERN_TIDAL_WAVE -> {
                float raise = DualBladeAnimState.easeOutCubic(Mth.clamp(alpha / 0.28F, 0.0F, 1.0F));
                float surge = DualBladeAnimState.easeOutQuart(Mth.clamp((alpha - 0.26F) / 0.34F, 0.0F, 1.0F));
                out.bodyY = Mth.lerp(surge, 0.38F * raise, -0.44F) * ret;
                out.bodyX = Mth.lerp(surge, -0.10F * raise, 0.20F) * ret;
                out.leftArmX = Mth.lerp(surge, -2.08F * raise, -1.28F);
                out.leftArmY = Mth.lerp(surge, -0.18F, 0.14F);
                out.leftArmZ = Mth.lerp(surge, -0.34F, -0.10F);
                out.leftElbowX = Mth.lerp(surge, -0.28F, -0.16F);
                out.leftBladePitchDeg = Mth.lerp(surge, 106.0F * raise, 82.0F);
                out.rightArmX = Mth.lerp(surge, 0.22F * raise, 0.40F);
                out.rightArmZ = 0.30F;
                out.rightElbowX = -0.30F;
                out.rightBladePitchDeg = -34.0F;
                out.rightBladeRollDeg = -20.0F;
                out.rightBladeYawDeg = 15.0F;
                out.rightBladeOffY = 0.16F;
            }
            case TRIDENT_WHIRLPOOL -> {
                float raise = DualBladeAnimState.easeOutCubic(Mth.clamp(alpha / 0.24F, 0.0F, 1.0F));
                float cmd = DualBladeAnimState.easeOutQuart(Mth.clamp((alpha - 0.62F) / 0.20F, 0.0F, 1.0F));
                out.bodyX = Mth.lerp(cmd, -0.18F * raise, 0.14F) * ret;
                out.bodyY = Mth.lerp(cmd, -0.22F * raise, 0.24F) * ret;
                out.headAddX = Mth.lerp(cmd, -0.24F * raise, 0.04F) * ret;
                out.rightArmX = Mth.lerp(cmd, Mth.lerp(raise, -0.14F, -3.02F), -1.32F);
                out.rightArmY = Mth.lerp(cmd, -0.06F * raise, 0.06F);
                out.rightArmZ = Mth.lerp(cmd, 0.14F * raise, 0.12F);
                out.rightElbowX = Mth.lerp(cmd, Mth.lerp(raise, -0.34F, -0.10F), -0.18F);
                out.rightBladePitchDeg = Mth.lerp(cmd, Mth.lerp(raise, -3.60F, -90.0F), -10.0F);
                out.rightBladeRollDeg = -18.0F;
                out.rightBladeYawDeg = 15.0F;
                out.rightBladeOffY = 0.16F;
                out.leftArmX = hasLantern ? Mth.lerp(cmd, -0.58F * raise, -0.36F) : -0.32F;
                out.leftArmZ = -0.22F;
                out.leftElbowX = -0.52F;
                out.leftBladePitchDeg = 54.78F;
                out.leftBladeRollDeg = 13.73F;
                out.leftBladeYawDeg = 4.46F;
            }
        }
        if (ret < 0.99F) {
            out.blendFrom(idle, ret);
        }
    }

    private static float easeOutExpo(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x >= 0.999F ? 1.0F : 1.0F - (float) Math.pow(2.0, -10.0 * x);
    }

    private static float smootherstep(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x * x * x * (x * (x * 6.0F - 15.0F) + 10.0F);
    }
}
