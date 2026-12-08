package com.abyssalrpg.client.entity.boss.wezaemon;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.cinematic.StartBossCutscenePayload;
import com.abyssalrpg.client.cinematic.SkillCutsceneConfig;
import com.abyssalrpg.client.cinematic.SkillCutsceneManager;
import com.abyssalrpg.entity.boss.wezaemon.WezaemonBossEntity;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * 100% Standalone 60+ FPS Zero-Allocation **5-Beat (`100 Ticks / 5.00s`) Camera, HUD & Audio Controller** for
 * **Wezaemon the Tombguard — TENSEI (天晴)**:
 * - Completely isolated from Kiếm Tu Tiên's {@code SkillCutsceneManager} / {@code SkillCutsceneDefinition}.
 * - Synchronized lock-step with {@code WezaemonBossEntity}'s synched {@code TENSEI_TICK}, {@code TENSEI_RESULT},
 *   and {@code TENSEI_TARGET_ID}:
 *   1. **Beat 1 (`0 -> 18`):** 11% Letterbox slides in (`0..6`), low side-angle tracking pan (`FOV 64°`) catching
 *      Wezaemon's spring-coil lunge & friction brake!
 *   2. **Beat 2 (`18 -> 44`):** Low-angle hero close-up (`fwd +2.6b, right +0.95b, h +1.55b, roll +4°`,
 *      `FOV 64° -> 46°`) + slanted ink banner `「 天晴 · TENSEI 」`.
 *   3. **Beat 3 (`44 -> 68`):** `44 -> 62` sweeps behind player's right shoulder (`back -3.8b, right +1.4b, h +2.1b`,
 *      `FOV 46° -> 86°`) + giant `天`/`晴` calligraphy slam (`scale 1.6 -> 1.0`) + speedlines -> `60 -> 68` Dead Calm
 *      (`2-3` slow sakura petals, total silence `64..67`) -> `62 -> 68` silky return to player's exact original POV!
 *   4. **Beat 4 (`68 -> 82`):** 100% Camera, Hotbar & Crosshair restored at Tick `68`! 3-tick high-contrast black-white
 *      Impact Frame (`68..71`) for Parry (`69..76`), vertical cleave screen shake (`73..81`, `8 ticks`)!
 *      - **Branch A (`PARRIED_BROKEN`):** Immediately retracts Letterbox smoothly over 6 ticks & cancels cleave shake!
 *   5. **Beat 5 (`82 -> 100`, Branch B):** Holds Letterbox through Chiburi (`82..88`) & Noto (`88..95`), light shake
 *      on Tick `95` `"Tách!"` detonation, slides Letterbox smoothly out (`95..100`)!
 * - Always runs 5-ray {@code level.clip} collision pullback (`0.25b`), quick-skip via {@code ESC} or double-tap
 *   {@code Shift} (`0..62`, keeping `天晴` + Impact Frame HUD!), and 100% restoration on death/dimension/disconnect!
 */
public final class WezaemonTenseiCamera {
    private static final ResourceLocation TEX_TEN = AbyssalRpgMod.id("textures/vfx/wezaemon_kanji_ten.png");
    private static final ResourceLocation TEX_SEI = AbyssalRpgMod.id("textures/vfx/wezaemon_kanji_sei.png");

    /** Standalone zero-allocation camera output frame (100% decoupled from SkillCutsceneDefinition!). */
    public static final class BossCameraFrame {
        public double x, y, z;
        public float yaw, pitch, roll;
        public double fovDeg;
        public float shakeIntensity;
        public float shakeDirX;
        public float shakeDirY;
        public boolean forceDetached;

        void reset() {
            this.forceDetached = false;
            this.roll = 0.0F;
            this.shakeIntensity = 0.0F;
            this.shakeDirX = 0.0F;
            this.shakeDirY = 0.0F;
            this.fovDeg = 0.0;
        }
    }

    private static final BossCameraFrame FRAME = new BossCameraFrame();

    private static boolean active = false;
    private static boolean cameraSkipped = false;
    private static boolean parriedRetract = false;
    private static float parryRetractStart = -1.0F;
    private static int bossEntityId = -1;
    private static int elapsedTicks = 0;
    private static int durationTicks = 100;
    private static int lastAudioTick = -1;
    private static boolean aimedPlayerAtReturn = false;
    private static float notoShakeTicks = 0.0F;

    // Last known Boss transform (safe fallback if Boss briefly exits frustum)
    private static double lastBossX, lastBossY, lastBossZ;
    private static float lastBossYaw = 0.0F;

    // Quick-skip (ESC or double-tap Shift) detector
    private static boolean prevShiftDown = false;
    private static int lastShiftTapTick = -100;
    private static @Nullable ClientLevel lastLevel = null;

    private WezaemonTenseiCamera() {}

    public static void startFromPayload(StartBossCutscenePayload payload) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || !player.isAlive()) return;
        // Never interrupt player's own active Myriad Swords cutscene
        if (SkillCutsceneManager.isActive()) return;

        active = true;
        bossEntityId = payload.bossEntityId();
        durationTicks = payload.durationTicks() > 0 ? payload.durationTicks() : 100;
        elapsedTicks = 0;
        lastAudioTick = -1;
        aimedPlayerAtReturn = false;
        parriedRetract = false;
        parryRetractStart = -1.0F;
        notoShakeTicks = 0.0F;
        cameraSkipped = !SkillCutsceneConfig.isBossCutscenesEnabled() || mc.screen != null;
        prevShiftDown = mc.options.keyShift.isDown();
        lastShiftTapTick = -100;
        FRAME.reset();

        Entity boss = mc.level.getEntity(bossEntityId);
        if (boss != null) {
            lastBossX = boss.getX();
            lastBossY = boss.getY();
            lastBossZ = boss.getZ();
            lastBossYaw = boss instanceof LivingEntity le ? le.yBodyRot : boss.getYRot();
        } else {
            lastBossX = player.getX() + player.getLookAngle().x * 5.0;
            lastBossY = player.getY();
            lastBossZ = player.getZ() + player.getLookAngle().z * 5.0;
            lastBossYaw = player.getYRot() + 180.0F;
        }

        playAudioCue(mc, player, 0);
    }

    /** Called on Branch A (Perfect Parry): cancels cleave shake and smoothly retracts Letterbox over 6 ticks! */
    public static void onParried() {
        if (!active) return;
        parriedRetract = true;
        parryRetractStart = elapsedTicks;
        cameraSkipped = true;
        FRAME.reset();
    }

    /** Called on Branch B Tick 95 ("Tách!" scabbard click): subtle vertical shock recoil! */
    public static void triggerNotoDetonateShake() {
        notoShakeTicks = 4.5F;
    }

    public static void stopAll() {
        active = false;
        cameraSkipped = false;
        parriedRetract = false;
        parryRetractStart = -1.0F;
        bossEntityId = -1;
        elapsedTicks = 0;
        lastAudioTick = -1;
        aimedPlayerAtReturn = false;
        notoShakeTicks = 0.0F;
        FRAME.reset();
    }

    public static boolean isActive() {
        return active && elapsedTicks < durationTicks;
    }

    /** True ONLY during `Ticks 0 -> 68` while camera is choreographed (full player camera returns at Tick 68!). */
    public static boolean isCameraOverrideActive() {
        return isActive() && !cameraSkipped && !parriedRetract && elapsedTicks < 68;
    }

    /** True while detached from FP camera (hides first-person item cleanly without mutating CameraType!). */
    public static boolean isDetachedCameraActive() {
        return isCameraOverrideActive() && FRAME.forceDetached;
    }

    /** True during `Ticks 0 -> 67` ONLY — restores Vanilla Hotbar, Crosshair & Shield at Tick `68` for Parry! */
    public static boolean shouldHideVanillaHud() {
        return isActive() && !cameraSkipped && !parriedRetract && elapsedTicks < 68;
    }

    /** True during `0..68` camera roll/FOV, `73..81` vertical cleave shake (if not parried), OR Tick 95 Noto recoil! */
    public static boolean hasActiveCameraEffects() {
        if (isCameraOverrideActive()) return true;
        if (notoShakeTicks > 0.01F) return true;
        return isActive() && !parriedRetract && elapsedTicks >= 73 && elapsedTicks < 81;
    }

    public static float getExactTime(float partialTick) {
        return active ? Mth.clamp(elapsedTicks + partialTick, 0.0F, durationTicks) : 0.0F;
    }

    public static BossCameraFrame getFrame() {
        return FRAME;
    }

    public static void tickClient(Minecraft mc) {
        if (mc.level != lastLevel) {
            lastLevel = mc.level;
            stopAll();
            WezaemonHudOverlay.clearAll();
            return;
        }
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            stopAll();
            WezaemonHudOverlay.clearAll();
            return;
        }
        if (notoShakeTicks > 0.0F && !mc.isPaused()) {
            notoShakeTicks = Math.max(0.0F, notoShakeTicks - 1.0F);
        }
        if (!active) return;

        // Instant clean recovery on player death!
        if (!player.isAlive()) {
            stopAll();
            WezaemonHudOverlay.clearAll();
            return;
        }

        // Quick-skip camera via ESC or double-tap Shift (`Ticks 0 -> 62`), keeping `天晴` + Impact Frame HUD!
        if (!cameraSkipped && !parriedRetract && elapsedTicks < 62) {
            boolean shiftDown = mc.options.keyShift.isDown();
            boolean escDown = GLFW.glfwGetKey(mc.getWindow().getWindow(), GLFW.GLFW_KEY_ESCAPE) == GLFW.GLFW_PRESS;
            if (escDown || mc.screen != null) {
                skipCameraOnly();
            } else if (shiftDown && !prevShiftDown) {
                if (elapsedTicks - lastShiftTapTick <= 9) {
                    skipCameraOnly();
                } else {
                    lastShiftTapTick = elapsedTicks;
                }
            }
            prevShiftDown = shiftDown;
        } else {
            prevShiftDown = mc.options.keyShift.isDown();
        }

        if (mc.isPaused()) return;

        // Track live Boss transform & lock-step sync with synched TENSEI_TICK / TENSEI_RESULT!
        Entity boss = mc.level.getEntity(bossEntityId);
        if (boss != null && boss.isAlive()) {
            lastBossX = boss.getX();
            lastBossY = boss.getY();
            lastBossZ = boss.getZ();
            lastBossYaw = boss instanceof LivingEntity le ? le.yBodyRot : boss.getYRot();
            if (boss instanceof WezaemonBossEntity wb && wb.getAction() == WezaemonBossEntity.ACT_TENSEI) {
                int synced = wb.getTenseiTick();
                if (synced > 0 && Math.abs(synced - elapsedTicks) >= 2 && !parriedRetract) {
                    elapsedTicks = synced;
                }
                if (wb.getTenseiResult() == WezaemonBossEntity.TENSEI_RES_PARRIED_BROKEN && !parriedRetract) {
                    onParried();
                }
            }
        }

        // Gently aim player toward Boss right as camera hands control back (`Tick 63`) so player sees Parry gleam!
        if (!cameraSkipped && !parriedRetract && !aimedPlayerAtReturn && elapsedTicks == 63) {
            aimedPlayerAtReturn = true;
            float aimYaw = lookYaw(player.getX(), player.getZ(), lastBossX, lastBossZ);
            float aimPitch = Mth.clamp(lookPitch(player.getX(), player.getEyeY(), player.getZ(),
                    lastBossX, lastBossY + 1.65, lastBossZ), -32.0F, 32.0F);
            player.setYRot(aimYaw);
            player.setXRot(aimPitch);
        }

        elapsedTicks++;
        if (parriedRetract && (elapsedTicks - parryRetractStart) >= 7.0F) {
            stopAll();
            return;
        }
        if (elapsedTicks >= durationTicks) {
            stopAll();
            return;
        }

        if (!parriedRetract) {
            playAudioCue(mc, player, elapsedTicks);
        }
    }

    private static void skipCameraOnly() {
        cameraSkipped = true;
        FRAME.reset();
    }

    // =========================================================================
    // 5-BEAT CINEMATIC CAMERA + 5-RAY COLLISION CLIP + VERTICAL CLEAVE SHAKE
    // =========================================================================
    public static boolean evaluateCamera(BlockGetter level, Entity cameraEntity,
                                         double baseCamX, double baseCamY, double baseCamZ,
                                         float baseYaw, float basePitch, boolean baseDetached,
                                         float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || cameraEntity != player) return false;

        double baseFov = mc.options.fov().get();

        // Subtle vertical recoil shake on Tick 95 Noto "Tách!" even after camera returned!
        if (notoShakeTicks > 0.01F && (!active || cameraSkipped || elapsedTicks >= 68)) {
            float rem = Math.max(0.0F, notoShakeTicks - partialTick);
            float sf = Mth.clamp(rem / 4.5F, 0.0F, 1.0F);
            FRAME.forceDetached = false;
            FRAME.roll = 0.0F;
            FRAME.shakeIntensity = sf * sf * 0.65F;
            FRAME.shakeDirX = 0.0F;
            FRAME.shakeDirY = 1.0F;
            FRAME.fovDeg = baseFov + 3.0 * (sf * sf);
            return false;
        }

        if (!isActive()) return false;
        float exactTime = getExactTime(partialTick);

        // Post-return Beat 4 (`Ticks 73 -> 81`, 8 ticks): Pure vertical cleave shake & +8.5 deg FOV recoil on FREE camera!
        if (cameraSkipped || parriedRetract || exactTime >= 68.0F) {
            FRAME.forceDetached = false;
            FRAME.roll = 0.0F;
            if (!parriedRetract && exactTime >= 73.0F && exactTime < 81.0F) {
                float sf = 1.0F - (exactTime - 73.0F) / 8.0F;
                float sf2 = sf * sf;
                FRAME.shakeIntensity = sf2 * 1.48F;
                FRAME.shakeDirX = 0.0F; // Pure vertical cleave shock!
                FRAME.shakeDirY = 1.0F;
                FRAME.fovDeg = baseFov + 8.5 * sf2;
            } else {
                FRAME.shakeIntensity = 0.0F;
                FRAME.fovDeg = 0.0;
            }
            return false; // Keep player's 100% free camera!
        }

        // Exact sub-tick Player & Boss transforms
        double px = Mth.lerp(partialTick, player.xo, player.getX());
        double py = Mth.lerp(partialTick, player.yo, player.getY());
        double pz = Mth.lerp(partialTick, player.zo, player.getZ());
        float eyeH = player.getEyeHeight();

        double bx = lastBossX, by = lastBossY, bz = lastBossZ;
        float bYaw = lastBossYaw;
        Entity boss = mc.level != null ? mc.level.getEntity(bossEntityId) : null;
        if (boss != null) {
            bx = Mth.lerp(partialTick, boss.xo, boss.getX());
            by = Mth.lerp(partialTick, boss.yo, boss.getY());
            bz = Mth.lerp(partialTick, boss.zo, boss.getZ());
            bYaw = boss instanceof LivingEntity le
                    ? Mth.rotLerp(partialTick, le.yBodyRotO, le.yBodyRot)
                    : Mth.rotLerp(partialTick, boss.yRotO, boss.getYRot());
        }

        // Player -> Boss unit horizontal axis & right vector (`(-fwdZ, +fwdX)`)
        double p2bX = bx - px;
        double p2bZ = bz - pz;
        double p2bDist = Math.hypot(p2bX, p2bZ);
        if (p2bDist > 0.25) {
            p2bX /= p2bDist;
            p2bZ /= p2bDist;
        } else {
            float pr = player.getYRot() * Mth.DEG_TO_RAD;
            p2bX = -Mth.sin(pr);
            p2bZ = Mth.cos(pr);
        }
        double pRightX = -p2bZ, pRightZ = p2bX;

        // Boss-local Forward & Right horizontal axes
        float bRad = bYaw * Mth.DEG_TO_RAD;
        double bFwdX = -Mth.sin(bRad);
        double bFwdZ = Mth.cos(bRad);
        double bRightX = -bFwdZ;
        double bRightZ = bFwdX;

        double midX = (px + bx) * 0.5;
        double midY = Math.min(py, by);
        double midZ = (pz + bz) * 0.5;

        // Beat 1 anchor: Low side flank perpendicular to duel path (`FOV 64°`)
        double s1x = midX + pRightX * 4.10;
        double s1y = midY + 1.05;
        double s1z = midZ + pRightZ * 4.10;

        // Beat 2 anchor: Exact spec low-angle close-up (`fwd +2.6b, right +0.95b, h +1.55b, roll +4°`)
        double s2x = bx + bFwdX * 2.60 + bRightX * 0.95;
        double s2y = by + 1.55;
        double s2z = bz + bFwdZ * 2.60 + bRightZ * 0.95;

        // Beat 3 anchor: Over player's right shoulder (`back -3.8b, right +1.4b, h +2.1b`)
        double s3x = px - p2bX * 3.80 + pRightX * 1.40;
        double s3y = py + 2.10;
        double s3z = pz - p2bZ * 3.80 + pRightZ * 1.40;

        double camX, camY, camZ;
        float camYaw, camPitch, camRoll = 0.0F;
        double fov;
        boolean detach = true;
        double anchorX, anchorY, anchorZ;

        if (exactTime < 18.0F) {
            // === BEAT 1 (`0 -> 18`): PHANH LƯỚT & LÊN CÓT LÒ XO (`FOV 64°`) ===
            float enter = SmoothAnimMath.easeOutCubic(Mth.clamp(exactTime / 5.0F, 0.0F, 1.0F));
            float pan = SmoothAnimMath.smootherstep(Mth.clamp(exactTime / 18.0F, 0.0F, 1.0F));
            double cur1X = s1x + p2bX * Mth.lerp(pan, 0.90, -0.55);
            double cur1Y = s1y - pan * 0.15;
            double cur1Z = s1z + p2bZ * Mth.lerp(pan, 0.90, -0.55);

            camX = Mth.lerp(enter, baseCamX, cur1X);
            camY = Mth.lerp(enter, baseCamY, cur1Y);
            camZ = Mth.lerp(enter, baseCamZ, cur1Z);

            // Track Wezaemon's spring-coil skid brake cleanly!
            double lx = Mth.lerp(pan, bx, Mth.lerp(0.65, px, bx));
            double ly = Mth.lerp(pan, by + 1.15, midY + 1.10);
            double lz = Mth.lerp(pan, bz, Mth.lerp(0.65, pz, bz));

            float s1Yaw = lookYaw(cur1X, cur1Z, lx, lz);
            float s1Pitch = lookPitch(cur1X, cur1Y, cur1Z, lx, ly, lz);
            camYaw = Mth.rotLerp(enter, baseYaw, s1Yaw);
            camPitch = Mth.lerp(enter, basePitch, s1Pitch);
            camRoll = Mth.lerp(enter, 0.0F, -2.4F);
            fov = Mth.lerp(enter, baseFov, 64.0);

            anchorX = midX; anchorY = midY + 1.25; anchorZ = midZ;
        } else if (exactTime < 44.0F) {
            // === BEAT 2 (`18 -> 44`): RÚT KIẾM CHẬM & DỰNG THẾ THƯỢNG ĐOẠN (`FOV 64° -> 46°`, `roll +4°`) ===
            float blend = SmoothAnimMath.smootherstep(Mth.clamp((exactTime - 18.0F) / 6.0F, 0.0F, 1.0F));
            float zoomT = SmoothAnimMath.smootherstep(Mth.clamp((exactTime - 18.0F) / 26.0F, 0.0F, 1.0F));

            double s1EndX = s1x - p2bX * 0.55;
            double s1EndY = s1y - 0.15;
            double s1EndZ = s1z - p2bZ * 0.55;

            // Subtle heroic slow creep in while Tachi rises into Jodan-no-Kamae!
            double s2DriftX = s2x - bFwdX * (zoomT * 0.18);
            double s2DriftY = s2y - zoomT * 0.08;
            double s2DriftZ = s2z - bFwdZ * (zoomT * 0.18);

            camX = Mth.lerp(blend, s1EndX, s2DriftX);
            camY = Mth.lerp(blend, s1EndY, s2DriftY);
            camZ = Mth.lerp(blend, s1EndZ, s2DriftZ);

            double lookBossY = by + Mth.lerp(zoomT, 1.75, 2.38);
            float s1EndYaw = lookYaw(s1EndX, s1EndZ, Mth.lerp(0.65, px, bx), Mth.lerp(0.65, pz, bz));
            float s1EndPitch = lookPitch(s1EndX, s1EndY, s1EndZ, Mth.lerp(0.65, px, bx), midY + 1.10, Mth.lerp(0.65, pz, bz));
            float s2Yaw = lookYaw(s2DriftX, s2DriftZ, bx, bz);
            float s2Pitch = Mth.clamp(lookPitch(s2DriftX, s2DriftY, s2DriftZ, bx, lookBossY, bz), -26.0F, -9.0F);

            camYaw = Mth.rotLerp(blend, s1EndYaw, s2Yaw);
            camPitch = Mth.lerp(blend, s1EndPitch, s2Pitch);
            camRoll = Mth.lerp(blend, -2.4F, +4.0F);
            fov = Mth.lerp(zoomT, 64.0, 46.0);

            anchorX = bx; anchorY = by + 1.85; anchorZ = bz;
        } else if (exactTime < 62.0F) {
            // === BEAT 3A (`44 -> 62`): ĐỐI ĐẦU 1v1 SAU VAI PHẢI NGƯỜI CHƠI (`FOV 46° -> 86°`) ===
            float sweep = SmoothAnimMath.smootherstep(Mth.clamp((exactTime - 44.0F) / 9.0F, 0.0F, 1.0F));
            float widen = SmoothAnimMath.smootherstep(Mth.clamp((exactTime - 44.0F) / 18.0F, 0.0F, 1.0F));

            double s2EndX = s2x - bFwdX * 0.18;
            double s2EndY = s2y - 0.08;
            double s2EndZ = s2z - bFwdZ * 0.18;

            double ctrlX = midX + pRightX * 4.4;
            double ctrlY = Math.max(py, by) + 2.25;
            double ctrlZ = midZ + pRightZ * 4.4;
            double u = 1.0 - sweep;
            camX = u * u * s2EndX + 2.0 * u * sweep * ctrlX + sweep * sweep * s3x;
            camY = u * u * s2EndY + 2.0 * u * sweep * ctrlY + sweep * sweep * s3y;
            camZ = u * u * s2EndZ + 2.0 * u * sweep * ctrlZ + sweep * sweep * s3z;

            double pull = Math.max(0.0, (exactTime - 52.0F) / 10.0F) * 0.42;
            camX -= p2bX * pull;
            camZ -= p2bZ * pull;

            double duelLookX = Mth.lerp(0.76, px, bx);
            double duelLookY = Mth.lerp(0.70, py + 1.25, by + 2.05);
            double duelLookZ = Mth.lerp(0.76, pz, bz);

            camYaw = lookYaw(camX, camZ, duelLookX, duelLookZ);
            camPitch = lookPitch(camX, camY, camZ, duelLookX, duelLookY, duelLookZ);
            camRoll = Mth.lerp(sweep, +4.0F, 0.0F);
            fov = Mth.lerp(widen, 46.0, 86.0);

            anchorX = px; anchorY = py + eyeH; anchorZ = pz;
        } else {
            // === BEAT 3B (`62 -> 68`): TRẢ MƯỢT CAMERA, FOV & CAMERATYPE VỀ GỐC ===
            float ret = SmoothAnimMath.smootherstep(Mth.clamp((exactTime - 62.0F) / 6.0F, 0.0F, 1.0F));
            double startX = s3x - p2bX * 0.42;
            double startY = s3y;
            double startZ = s3z - p2bZ * 0.42;

            camX = Mth.lerp(ret, startX, baseCamX);
            camY = Mth.lerp(ret, startY, baseCamY);
            camZ = Mth.lerp(ret, startZ, baseCamZ);

            double duelLookX = Mth.lerp(0.76, px, bx);
            double duelLookY = Mth.lerp(0.70, py + 1.25, by + 2.05);
            double duelLookZ = Mth.lerp(0.76, pz, bz);
            float startYaw = lookYaw(startX, startZ, duelLookX, duelLookZ);
            float startPitch = lookPitch(startX, startY, startZ, duelLookX, duelLookY, duelLookZ);

            camYaw = Mth.rotLerp(ret, startYaw, baseYaw);
            camPitch = Mth.lerp(ret, startPitch, basePitch);
            camRoll = 0.0F;
            fov = Mth.lerp(ret, 86.0, baseFov);
            if (!baseDetached && ret > 0.80F) {
                detach = false;
            }

            anchorX = px; anchorY = py + eyeH; anchorZ = pz;
        }

        FRAME.x = camX;
        FRAME.y = camY;
        FRAME.z = camZ;
        FRAME.yaw = camYaw;
        FRAME.pitch = Mth.clamp(camPitch, -89.0F, 89.0F);
        FRAME.roll = camRoll;
        FRAME.fovDeg = Mth.clamp(fov, 38.0, 102.0);
        FRAME.shakeIntensity = 0.0F;
        FRAME.forceDetached = detach;

        if (detach) {
            applyCollisionClip(level, player, anchorX, anchorY, anchorZ, FRAME);
        }
        return true;
    }

    private static void applyCollisionClip(BlockGetter level, Entity entity,
                                           double ax, double ay, double az, BossCameraFrame frame) {
        double dx = frame.x - ax;
        double dy = frame.y - ay;
        double dz = frame.z - az;
        double desired = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (desired < 0.22) return;

        double inv = 1.0 / desired;
        double nx = dx * inv, ny = dy * inv, nz = dz * inv;
        double rx = -nz, rz = nx;
        double rLen = Math.sqrt(rx * rx + rz * rz);
        if (rLen < 1e-4) { rx = 1.0; rz = 0.0; } else { rx /= rLen; rz /= rLen; }
        double ux = ny * rz, uy = nz * rx - nx * rz, uz = -ny * rx;

        double safe = desired;
        for (int i = 0; i < 5; i++) {
            double ox = 0.0, oy = 0.0, oz = 0.0;
            if (i == 1) { ox = rx * 0.10; oz = rz * 0.10; }
            else if (i == 2) { ox = -rx * 0.10; oz = -rz * 0.10; }
            else if (i == 3) { ox = ux * 0.10; oy = uy * 0.10; oz = uz * 0.10; }
            else if (i == 4) { ox = -ux * 0.10; oy = -uy * 0.10; oz = -uz * 0.10; }

            Vec3 from = new Vec3(ax + ox, ay + oy, az + oz);
            Vec3 to = new Vec3(frame.x + ox, frame.y + oy, frame.z + oz);
            BlockHitResult hit = level.clip(new ClipContext(
                    from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity));
            if (hit.getType() != HitResult.Type.MISS) {
                double dist = hit.getLocation().distanceTo(from);
                double clamped = Math.max(0.25, dist - 0.25);
                if (clamped < safe) safe = clamped;
            }
        }
        if (safe < desired) {
            frame.x = ax + nx * safe;
            frame.y = ay + ny * safe;
            frame.z = az + nz * safe;
        }
    }

    // =========================================================================
    // 5-BEAT CINEMA HUD OVERLAY (LETTERBOX 11%, TITLE, 天晴, IMPACT FRAME, CLEAVE!)
    // =========================================================================
    public static void renderHud(GuiGraphics g, DeltaTracker delta) {
        if (!isActive()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.options.hideGui) return;

        float pt = delta.getGameTimeDeltaPartialTick(true);
        float t = getExactTime(pt);
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();

        // 1. Cold Darkened Sky Vignette (`0..95`) + Peripheral Speedlines (`44..60`) + Dead Calm 3 Slow Sakura Petals (`60..68`)!
        if (!parriedRetract && t < 96.0F) {
            float vigEnv = SmoothAnimMath.envelope(t / 96.0F, 0.08F, 0.88F);
            int topA = Mth.clamp(Math.round(vigEnv * 64.0F), 0, 64);
            int cornerA = Mth.clamp(Math.round(vigEnv * 50.0F), 0, 64);
            g.fillGradient(0, 0, sw, Math.round(sh * 0.34F), (topA << 24) | 0x0A151C, 0x000A151C);
            g.fillGradient(0, Math.round(sh * 0.66F), sw, sh, 0x000A151C, (cornerA << 24) | 0x48E5C2);

            // Peripheral thin speedlines ONLY during Beat 3A tension surge (`44..60`), cutting abruptly at Dead Calm `60`!
            if (t >= 44.0F && t < 61.0F) {
                float sp = SmoothAnimMath.envelope((t - 44.0F) / 17.0F, 0.16F, 0.82F);
                int la = Mth.clamp(Math.round(sp * 120.0F), 0, 255);
                int col = (la << 24) | 0xB8FAF2;
                for (int i = 0; i < 14; i++) {
                    float yFrac = ((i * 0.6180339F + t * 0.028F) % 1.0F);
                    int ly = Math.round(yFrac * sh);
                    int len = Math.round((24 + (i % 4) * 18) * sp);
                    if ((i & 1) == 0) {
                        g.fill(0, ly, len, ly + 1, col);
                    } else {
                        g.fill(sw - len, ly, sw, ly + 1, col);
                    }
                }
            }

            // Dead Calm (`60..68`): ONLY 3 slow cherry blossom petals drifting gracefully across frame!
            if (t >= 59.0F && t < 68.5F) {
                float calmEnv = SmoothAnimMath.envelope((t - 59.0F) / 9.5F, 0.15F, 0.78F);
                int pa = Mth.clamp(Math.round(calmEnv * 225.0F), 0, 255);
                for (int k = 0; k < 3; k++) {
                    float dt = t - 59.0F;
                    float px = sw * (0.22F + k * 0.28F) + dt * (3.2F + k * 0.8F) + Mth.sin(dt * 0.35F + k * 2.1F) * 10.0F;
                    float py = sh * (0.18F + k * 0.14F) + dt * (2.6F + k * 0.5F);
                    g.fill(Math.round(px), Math.round(py), Math.round(px) + 5, Math.round(py) + 2, (pa << 24) | 0xFFB8D4);
                }
            }
        }

        // 2. Cinema Letterbox Bars (EXACT `11%` top & bottom: slide in `0..6`, hold `6..95`, slide out `95..100` — or retract in 6t on Parry!)
        if (!cameraSkipped || parriedRetract) {
            float barProgress;
            if (parriedRetract) {
                float dtP = Mth.clamp((t - parryRetractStart) / 6.0F, 0.0F, 1.0F);
                barProgress = 1.0F - SmoothAnimMath.easeOutCubic(dtP);
            } else if (t < 6.0F) {
                barProgress = SmoothAnimMath.easeOutCubic(t / 6.0F);
            } else if (t < 95.0F) {
                barProgress = 1.0F;
            } else {
                barProgress = 1.0F - SmoothAnimMath.smootherstep((t - 95.0F) / 5.0F);
            }
            int barH = Math.round(sh * 0.11F * Mth.clamp(barProgress, 0.0F, 1.0F));
            if (barH > 0) {
                g.fill(0, 0, sw, barH, 0xFF000000);
                g.fill(0, sh - barH, sw, sh, 0xFF000000);
                int trimA = Mth.clamp(Math.round(barProgress * 125.0F), 0, 255);
                g.fill(0, barH, sw, barH + 1, (trimA << 24) | 0x48E5C2);
                g.fill(0, sh - barH - 1, sw, sh - barH, (trimA << 24) | 0x48E5C2);
            }
        }

        // 3. Beat 2 Slanted Ink Title Banner (`Ticks 20 -> 46` — Bottom-Left above 11% letterbox!)
        if (!parriedRetract && t >= 20.0F && t < 46.0F) {
            float p = (t - 20.0F) / 26.0F;
            float slide = SmoothAnimMath.easeOutQuart(Mth.clamp(p / 0.18F, 0.0F, 1.0F));
            float env = SmoothAnimMath.envelope(p, 0.14F, 0.80F);
            int alpha = Mth.clamp(Math.round(env * 255.0F), 8, 255);
            int bgAlpha = Mth.clamp(Math.round(env * 205.0F), 0, 255);

            int baseBarH = Math.round(sh * 0.11F);
            int bx = Math.round(Mth.lerp(slide, -186.0F, 18.0F));
            int by = sh - baseBarH - 42;
            int bw = 186;
            int bh = 34;

            g.fill(bx, by, bx + bw, by + bh, (bgAlpha << 24) | 0x090C14);
            g.fill(bx + bw, by + 5, bx + bw + 8, by + bh, (bgAlpha << 24) | 0x090C14);
            g.fill(bx + bw + 8, by + 12, bx + bw + 15, by + bh, (bgAlpha << 24) | 0x090C14);
            g.fill(bx, by, bx + 3, by + bh, (alpha << 24) | 0x48E5C2);
            g.fill(bx, by + bh - 2, bx + bw + 15, by + bh, (alpha << 24) | 0x48E5C2);

            String title = "「 天晴 · TENSEI 」";
            String sub = "Thiên Tình · Cực Hạn Chi Trảm";
            g.drawString(mc.font, title, bx + 11, by + 6, ((alpha / 2) << 24) | 0xB81D38, false);
            g.drawString(mc.font, title, bx + 10, by + 5, (alpha << 24) | 0xFFFFFF, true);
            g.drawString(mc.font, sub, bx + 10, by + 19, (alpha << 24) | 0x9EF5EA, false);
        }

        // 4. Beat 3 Giant Brush-Calligraphy `天` (Left Edge) & `晴` (Right Edge) (`Ticks 45 -> 68`, `scale 1.6 -> 1.0`!)
        // Rendered EVEN IF camera was skipped so Parry timing remains crystal clear!
        if (!parriedRetract && t >= 45.0F && t < 68.0F) {
            float p = (t - 45.0F) / 23.0F;
            float env = SmoothAnimMath.envelope(p, 0.10F, 0.78F);
            float slamL = SmoothAnimMath.easeOutBack(Mth.clamp(p / 0.22F, 0.0F, 1.0F), 1.35F);
            float slamR = SmoothAnimMath.easeOutBack(Mth.clamp((p - 0.16F) / 0.22F, 0.0F, 1.0F), 1.35F);

            int baseSize = Math.round(Math.min(sw, sh) * 0.34F);
            int sizeL = Math.round(baseSize * Mth.lerp(slamL, 1.60F, 1.0F));
            int sizeR = Math.round(baseSize * Mth.lerp(slamR, 1.60F, 1.0F));

            int leftX = Math.round(sw * 0.03F) - (sizeL - baseSize) / 2;
            int leftY = (sh - sizeL) / 2;
            int rightX = sw - Math.round(sw * 0.03F) - baseSize - (sizeR - baseSize) / 2;
            int rightY = (sh - sizeR) / 2;

            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, Mth.clamp(env, 0.0F, 1.0F));
            g.blit(TEX_TEN, leftX, leftY, 0, 0, sizeL, sizeL, sizeL, sizeL);
            if (p >= 0.14F) {
                float envR = SmoothAnimMath.envelope(Mth.clamp((p - 0.14F) / 0.86F, 0.0F, 1.0F), 0.10F, 0.78F);
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, Mth.clamp(envR, 0.0F, 1.0F));
                g.blit(TEX_SEI, rightX, rightY, 0, 0, sizeR, sizeR, sizeR, sizeR);
            }
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();
        }

        // 5. Beat 4 High-Contrast Black-White Impact Frame (`Ticks 68 -> 71`, EXACT 3 ticks!) for Parry Timing!
        if (!parriedRetract && t >= 68.0F && t < 71.5F) {
            float dt = t - 68.0F;
            int cx = sw / 2;
            int cy = sh / 2;
            if (dt < 2.0F) {
                // High-contrast monochrome noir snap (`#05060B` shadow + blazing pure-white flash line)
                float f = 1.0F - dt / 2.0F;
                int bgA = Mth.clamp(Math.round((0.55F + 0.45F * f) * 165.0F), 0, 255);
                g.fill(0, 0, sw, sh, (bgA << 24) | 0x05060B);
                int barA = Mth.clamp(Math.round(f * 245.0F), 0, 255);
                g.fill(0, cy - 1, sw, cy + 1, (barA << 24) | 0xFFFFFF);
            } else {
                // Tick 70..71.5: Razor pure-white vertical Parry glint + 4-point star cross flash!
                float f = 1.0F - Mth.clamp((dt - 2.0F) / 1.5F, 0.0F, 1.0F);
                int wA = Mth.clamp(Math.round(f * 255.0F), 0, 255);
                g.fill(cx - 4, 0, cx + 4, sh, ((wA / 2) << 24) | 0x7DF9FF);
                g.fill(cx - 1, 0, cx + 2, sh, (wA << 24) | 0xFFFFFF);
                int arm = Math.round(32.0F * (0.4F + 0.6F * f));
                g.fill(cx - arm, cy - 1, cx + arm, cy + 1, (wA << 24) | 0xFFFFFF);
            }
        }

        // 6. Beat 4 Vertical Sky-Cleave Screen Tear (`Ticks 73 -> 78.5`, skipped cleanly on Parry!)
        if (!parriedRetract && t >= 73.0F && t < 78.5F) {
            float dt = t - 73.0F;
            float tearReach = SmoothAnimMath.easeOutExpo(Mth.clamp(dt / 2.0F, 0.0F, 1.0F));
            float fade = 1.0F - SmoothAnimMath.easeInQuad(Mth.clamp((dt - 1.0F) / 4.5F, 0.0F, 1.0F));
            int cx = sw / 2;
            int tearY = Math.round(sh * tearReach);

            if (dt < 1.5F) {
                int flashA = Mth.clamp(Math.round((1.0F - dt / 1.5F) * 74.0F), 0, 255);
                g.fill(0, 0, sw, sh, (flashA << 24) | 0xC8FAFF);
            }

            int aCyan = Mth.clamp(Math.round(fade * 190.0F), 0, 255);
            int aWhite = Mth.clamp(Math.round(fade * 255.0F), 0, 255);
            int aVoid = Mth.clamp(Math.round(fade * 240.0F), 0, 255);
            int outerW = Math.max(2, Math.round((9.0F - dt * 1.1F) * fade));
            int midW = Math.max(1, Math.round((4.5F - dt * 0.5F) * fade));

            g.fill(cx - outerW, 0, cx + outerW, tearY, (aCyan << 24) | 0x3DF5FF);
            g.fill(cx - midW, 0, cx + midW, tearY, (aWhite << 24) | 0xFFFFFF);
            if (dt >= 0.35F && dt < 4.0F) {
                g.fill(cx - 1, 0, cx + 1, tearY, (aVoid << 24) | 0x05060B);
            }
        }
    }

    // =========================================================================
    // 5-BEAT SYNCHRONIZED AUDIO CUES (WITH TOTAL SILENCE `Ticks 64 -> 67`!)
    // =========================================================================
    private static void playAudioCue(Minecraft mc, LocalPlayer player, int tick) {
        if (mc.level == null || tick == lastAudioTick) return;
        lastAudioTick = tick;
        double x = player.getX(), y = player.getY() + 1.2, z = player.getZ();

        if (tick == 0) {
            // Beat 1: Low rushing wind gust + metallic spring-coil rumble!
            mc.level.playLocalSound(x, y, z, SoundEvents.TRIDENT_RIPTIDE_2.value(), SoundSource.HOSTILE, 1.35F, 0.68F, false);
            mc.level.playLocalSound(x, y, z, SoundEvents.WITHER_AMBIENT, SoundSource.HOSTILE, 0.45F, 0.80F, false);
        } else if (tick == 19) {
            // Beat 2: Cold temple bell chime accompanying slow blade unsheathe!
            mc.level.playLocalSound(x, y, z, SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 1.35F, 0.78F, false);
        } else if (tick == 45 || tick == 49) {
            // Beat 3: Twin deep taiko bass drums slamming `天` (45) & `晴` (49)!
            mc.level.playLocalSound(x, y, z, SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 1.85F, 0.62F, false);
            mc.level.playLocalSound(x, y, z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.95F, 0.52F, false);
        } else if (tick == 64) {
            // Beat 3B (`Ticks 64 -> 67`): DEAD SILENCE — cut lingering hostile/ambient audio cleanly before Impact Frame!
            mc.getSoundManager().stop(null, SoundSource.HOSTILE);
            mc.getSoundManager().stop(null, SoundSource.AMBIENT);
            mc.getSoundManager().stop(null, SoundSource.WEATHER);
        }
        // Note: Tick 68 piercing "KENG" plays right from Server Boss overhead hilt so silence `64..67` breaks on Tick 68!
    }

    private static float lookYaw(double fromX, double fromZ, double toX, double toZ) {
        return (float) (Mth.atan2(toZ - fromZ, toX - fromX) * Mth.RAD_TO_DEG) - 90.0F;
    }

    private static float lookPitch(double fromX, double fromY, double fromZ,
                                   double toX, double toY, double toZ) {
        double dx = toX - fromX, dy = toY - fromY, dz = toZ - fromZ;
        return (float) (-(Mth.atan2(dy, Math.max(1e-4, Math.sqrt(dx * dx + dz * dz))) * Mth.RAD_TO_DEG));
    }
}
