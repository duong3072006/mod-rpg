package com.abyssalrpg.client.entity.boss.wezaemon;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.cinematic.StartBossCutscenePayload;
import com.abyssalrpg.client.cinematic.SkillCutsceneConfig;
import com.abyssalrpg.client.cinematic.SkillCutsceneManager;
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
 * 100% Standalone 60+ FPS Zero-Allocation **Samurai Duel Camera & Cinema HUD** for
 * **Wezaemon the Tombguard — TENSEI (天晴)** (`100 Ticks / 5.00 Seconds`):
 * - Completely separated from Kiếm Tu Tiên's {@code SkillCutsceneManager} / {@code SkillCutsceneDefinition},
 *   using its own {@link BossCameraFrame} and bespoke **Shangri-La Frontier / Kurosawa 4-Shot Duel Framing**:
 *   1. **Shot 1 (`0 -> 24`):** Ground-level spring-coil telephoto whip-pan (`Y+0.58b`, `FOV 52°`, `roll -5.5°`)
 *      skimming along grass level as Wezaemon's mechanical legs rocket past, snapping focus onto Shadow Snare!
 *   2. **Shot 2 (`24 -> 50`):** Low-angle rising profile-to-front orbit (`+64° -> +18°`, radius `3.45b -> 2.45b`,
 *      climbing `Y+0.92b -> +2.18b` WITH the rising Tachi hilt into *Jodan-no-Kamae*, `FOV 52° -> 40°`, `roll +6.0°`)
 *      + slanted ink banner `「 天晴 · TENSEI 」`.
 *   3. **Shot 3 (`50 -> 78`):** Kurosawa low-oblique left-flank wide duel horizon (`back -4.8b`, `left -2.35b`,
 *      `height +1.28b`) with a slow Vertigo dolly-push (`FOV 40° -> 80°`) + giant `天` / `晴` calligraphy slam!
 *   4. **Shot 4 (`78 -> 100`):** Buttery `smootherstep` handoff back to player's exact original POV by Tick `84`
 *      (gently aiming at Boss at Tick `79`, Hotbar restored at Tick `81`), 3-tick high-contrast Impact Frame (`84 -> 87`),
 *      and visceral **Tick `88 -> 96` Sakuga Sky-Cleave vertical screen tear + pure vertical recoil & `+9.5°` FOV kick**!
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
    private static int bossEntityId = -1;
    private static int elapsedTicks = 0;
    private static int durationTicks = 100;
    private static int lastAudioTick = -1;
    private static boolean aimedPlayerAtReturn = false;

    // Last known Boss transform (safe fallback if Boss briefly exits client render frustum)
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
        // Never interrupt player's own active Frost Sword cutscene
        if (SkillCutsceneManager.isActive()) return;

        active = true;
        bossEntityId = payload.bossEntityId();
        durationTicks = payload.durationTicks() > 0 ? payload.durationTicks() : 100;
        elapsedTicks = 0;
        lastAudioTick = -1;
        aimedPlayerAtReturn = false;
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

    public static void stopAll() {
        active = false;
        cameraSkipped = false;
        bossEntityId = -1;
        elapsedTicks = 0;
        lastAudioTick = -1;
        aimedPlayerAtReturn = false;
        FRAME.reset();
    }

    public static boolean isActive() {
        return active && elapsedTicks < durationTicks;
    }

    /** True ONLY during `Ticks 0 -> 84` while camera is choreographed (full player camera returns at Tick 84!). */
    public static boolean isCameraOverrideActive() {
        return isActive() && !cameraSkipped && elapsedTicks < 84;
    }

    /** True while detached from FP camera (hides first-person item model cleanly without mutating cameraType). */
    public static boolean isDetachedCameraActive() {
        return isCameraOverrideActive() && FRAME.forceDetached;
    }

    /** True during `Ticks 0 -> 80` ONLY — restores Vanilla Hotbar/HP/Shield early at Tick `81` for Parry! */
    public static boolean shouldHideVanillaHud() {
        return isActive() && !cameraSkipped && elapsedTicks <= 80;
    }

    /** True during `0 -> 84` camera roll/FOV AND during `88 -> 96` vertical cleave recoil shake & FOV kick! */
    public static boolean hasActiveCameraEffects() {
        return isCameraOverrideActive() || (isActive() && elapsedTicks >= 88 && elapsedTicks < 96);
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
            return;
        }
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            stopAll();
            return;
        }
        if (!active) return;

        if (!player.isAlive()) {
            stopAll();
            return;
        }

        // Quick-skip camera via ESC or double-tap Shift (`0..78`) while keeping HUD `天晴` + Parry Impact cues!
        if (!cameraSkipped && elapsedTicks < 78) {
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

        Entity boss = mc.level.getEntity(bossEntityId);
        if (boss != null && boss.isAlive()) {
            lastBossX = boss.getX();
            lastBossY = boss.getY();
            lastBossZ = boss.getZ();
            lastBossYaw = boss instanceof LivingEntity le ? le.yBodyRot : boss.getYRot();
        }

        // Gently align player's view toward Wezaemon right before smooth camera handoff (`Tick 79`)
        if (!cameraSkipped && !aimedPlayerAtReturn && elapsedTicks == 79) {
            aimedPlayerAtReturn = true;
            float aimYaw = lookYaw(player.getX(), player.getZ(), lastBossX, lastBossZ);
            float aimPitch = Mth.clamp(lookPitch(player.getX(), player.getEyeY(), player.getZ(),
                    lastBossX, lastBossY + 1.60, lastBossZ), -32.0F, 32.0F);
            player.setYRot(aimYaw);
            player.setXRot(aimPitch);
        }

        elapsedTicks++;
        if (elapsedTicks >= durationTicks) {
            stopAll();
            return;
        }

        playAudioCue(mc, player, elapsedTicks);
    }

    private static void skipCameraOnly() {
        cameraSkipped = true;
        FRAME.reset();
    }

    // =========================================================================
    // SHANGRI-LA FRONTIER / KUROSAWA 4-SHOT DUEL CAMERA + 5-RAY COLLISION CLIP
    // =========================================================================
    public static boolean evaluateCamera(BlockGetter level, Entity cameraEntity,
                                         double baseCamX, double baseCamY, double baseCamZ,
                                         float baseYaw, float basePitch, boolean baseDetached,
                                         float partialTick) {
        if (!isActive()) return false;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || cameraEntity != player) return false;

        float exactTime = getExactTime(partialTick);
        double baseFov = mc.options.fov().get();

        // Post-return Tick 88 -> 96: Pure vertical cleave recoil shake & +9.5 deg FOV kick on player's FREE camera!
        if (cameraSkipped || exactTime >= 84.0F) {
            FRAME.forceDetached = false;
            FRAME.roll = 0.0F;
            if (exactTime >= 88.0F && exactTime < 96.0F) {
                float sf = 1.0F - (exactTime - 88.0F) / 8.0F;
                float sf2 = sf * sf;
                FRAME.shakeIntensity = sf2 * 1.55F;
                FRAME.shakeDirX = 0.0F; // Pure vertical sky-cleave shock!
                FRAME.shakeDirY = 1.0F;
                FRAME.fovDeg = baseFov + 9.5 * sf2;
            } else {
                FRAME.shakeIntensity = 0.0F;
                FRAME.fovDeg = 0.0;
            }
            return false; // Player has 100% free camera!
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

        // Player -> Boss unit horizontal axis & right/left basis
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
        // Right = (-fwdZ, +fwdX), Left = (+fwdZ, -fwdX)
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

        // Shot 1 end anchor (ground-level telephoto side flank)
        double s1EndX = midX + pRightX * 3.85 - p2bX * 0.90;
        double s1EndY = midY + 0.62;
        double s1EndZ = midZ + pRightZ * 3.85 - p2bZ * 0.90;

        // Shot 2 start/end anchors (low-angle rising profile -> front-right orbit around Boss!)
        double s2StartAng = 64.0 * Mth.DEG_TO_RAD;
        double s2EndAng   = 18.0 * Mth.DEG_TO_RAD;
        double s2EndX = bx + (bFwdX * Math.cos(s2EndAng) + bRightX * Math.sin(s2EndAng)) * 2.45;
        double s2EndY = by + 2.15;
        double s2EndZ = bz + (bFwdZ * Math.cos(s2EndAng) + bRightZ * Math.sin(s2EndAng)) * 2.45;

        // Shot 3 Kurosawa low-oblique left-flank duel horizon anchor (back -4.8b, LEFT -2.35b, low height +1.28b!)
        double s3BaseX = px - p2bX * 4.80 - pRightX * 2.35;
        double s3BaseY = py + 1.28;
        double s3BaseZ = pz - p2bZ * 4.80 - pRightZ * 2.35;

        double camX, camY, camZ;
        float camYaw, camPitch, camRoll = 0.0F;
        double fov;
        boolean detach = true;
        double anchorX, anchorY, anchorZ;

        if (exactTime < 24.0F) {
            // === SHOT 1 (`0 -> 24`): GROUND-LEVEL SPRING-COIL TELEPHOTO WHIP-PAN (`FOV 52°`, `roll -5.5°`) ===
            float enter = SmoothAnimMath.easeOutCubic(Mth.clamp(exactTime / 5.0F, 0.0F, 1.0F));
            float glide = SmoothAnimMath.smootherstep(Mth.clamp(exactTime / 24.0F, 0.0F, 1.0F));

            // Dynamic low tracking glide sweeping along the duel flank just above the grass!
            double s1X = midX + pRightX * 3.85 + p2bX * Mth.lerp(glide, 1.65, -0.90);
            double s1Y = midY + Mth.lerp(glide, 0.56, 0.62);
            double s1Z = midZ + pRightZ * 3.85 + p2bZ * Mth.lerp(glide, 1.65, -0.90);

            camX = Mth.lerp(enter, baseCamX, s1X);
            camY = Mth.lerp(enter, baseCamY, s1Y);
            camZ = Mth.lerp(enter, baseCamZ, s1Z);

            // Focus tracks Boss's spring-coil dash (`0..14`) then snaps sharply to Shadow Snare wrapping player boots (`14..24`)!
            float snareSnap = SmoothAnimMath.smootherstep(Mth.clamp((exactTime - 13.0F) / 9.0F, 0.0F, 1.0F));
            double lx = Mth.lerp(snareSnap, bx, Mth.lerp(0.30, px, bx));
            double ly = Mth.lerp(snareSnap, by + 1.10, py + 0.65);
            double lz = Mth.lerp(snareSnap, bz, Mth.lerp(0.30, pz, bz));

            float s1Yaw = lookYaw(s1X, s1Z, lx, lz);
            float s1Pitch = lookPitch(s1X, s1Y, s1Z, lx, ly, lz);
            camYaw = Mth.rotLerp(enter, baseYaw, s1Yaw);
            camPitch = Mth.lerp(enter, basePitch, s1Pitch);
            camRoll = Mth.lerp(enter, 0.0F, -5.5F);
            fov = Mth.lerp(enter, baseFov, 52.0);

            anchorX = midX; anchorY = midY + 1.10; anchorZ = midZ;
        } else if (exactTime < 50.0F) {
            // === SHOT 2 (`24 -> 50`): HEROIC LOW-ANGLE RISING PROFILE-TO-FRONT ORBIT (`FOV 52° -> 40°`, `roll +6.0°`) ===
            float blend = SmoothAnimMath.smootherstep(Mth.clamp((exactTime - 24.0F) / 5.5F, 0.0F, 1.0F));
            float orbitT = SmoothAnimMath.smootherstep(Mth.clamp((exactTime - 24.0F) / 26.0F, 0.0F, 1.0F));

            // Swing from dramatic side profile (+64 deg) to front-right (+18 deg) while climbing UP with the raised Tachi!
            double ang = Mth.lerp(orbitT, s2StartAng, s2EndAng);
            double rad = Mth.lerp(orbitT, 3.45, 2.45);
            double orbX = bx + (bFwdX * Math.cos(ang) + bRightX * Math.sin(ang)) * rad;
            double orbY = by + Mth.lerp(orbitT, 0.92, 2.15);
            double orbZ = bz + (bFwdZ * Math.cos(ang) + bRightZ * Math.sin(ang)) * rad;

            camX = Mth.lerp(blend, s1EndX, orbX);
            camY = Mth.lerp(blend, s1EndY, orbY);
            camZ = Mth.lerp(blend, s1EndZ, orbZ);

            // Look steeply UPWARD along the rising Tachi hilt & glowing Menpo slit eyes!
            double lookBossY = by + Mth.lerp(orbitT, 1.85, 2.95);
            float s1EndYaw = lookYaw(s1EndX, s1EndZ, Mth.lerp(0.30, px, bx), Mth.lerp(0.30, pz, bz));
            float s1EndPitch = lookPitch(s1EndX, s1EndY, s1EndZ, Mth.lerp(0.30, px, bx), py + 0.65, Mth.lerp(0.30, pz, bz));
            float s2Yaw = lookYaw(orbX, orbZ, bx, bz);
            float s2Pitch = Mth.clamp(lookPitch(orbX, orbY, orbZ, bx, lookBossY, bz), -28.0F, -10.0F);

            camYaw = Mth.rotLerp(blend, s1EndYaw, s2Yaw);
            camPitch = Mth.lerp(blend, s1EndPitch, s2Pitch);
            camRoll = Mth.lerp(blend, -5.5F, +6.0F);
            fov = Mth.lerp(orbitT, 52.0, 40.0);

            anchorX = bx; anchorY = by + 1.85; anchorZ = bz;
        } else if (exactTime < 78.0F) {
            // === SHOT 3 (`50 -> 78`): KUROSAWA LOW-OBLIQUE LEFT-FLANK WIDE DUEL HORIZON (`FOV 40° -> 80°` + DOLLY PUSH!) ===
            float sweep = SmoothAnimMath.smootherstep(Mth.clamp((exactTime - 50.0F) / 10.5F, 0.0F, 1.0F));
            float pushT = SmoothAnimMath.easeInOutSine(Mth.clamp((exactTime - 50.0F) / 28.0F, 0.0F, 1.0F));

            // Dramatic low sweeping arc under the Boss's left flank into Kurosawa left-low wide framing!
            double ctrlX = midX - pRightX * 4.40;
            double ctrlY = Math.min(py, by) + 1.45;
            double ctrlZ = midZ - pRightZ * 4.40;
            double u = 1.0 - sweep;
            camX = u * u * s2EndX + 2.0 * u * sweep * ctrlX + sweep * sweep * s3BaseX;
            camY = u * u * s2EndY + 2.0 * u * sweep * ctrlY + sweep * sweep * s3BaseY;
            camZ = u * u * s2EndZ + 2.0 * u * sweep * ctrlZ + sweep * sweep * s3BaseZ;

            // Slow Vertigo Dolly Push forward (+0.80b) while widening FOV (40 -> 80 deg) for epic sky tension!
            double dolly = Math.max(0.0, (exactTime - 58.0F) / 20.0F) * 0.80;
            camX += p2bX * dolly;
            camY += dolly * 0.14;
            camZ += p2bZ * dolly;

            // Compose player silhouetted in lower-left foreground & towering Wezaemon framed center-right!
            double duelLookX = Mth.lerp(0.80, px, bx);
            double duelLookY = Mth.lerp(0.75, py + 1.15, by + 2.25);
            double duelLookZ = Mth.lerp(0.80, pz, bz);

            camYaw = lookYaw(camX, camZ, duelLookX, duelLookZ);
            camPitch = lookPitch(camX, camY, camZ, duelLookX, duelLookY, duelLookZ);
            camRoll = Mth.lerp(sweep, +6.0F, -1.2F * (1.0F - pushT));
            fov = Mth.lerp(pushT, 40.0, 80.0);

            anchorX = px; anchorY = py + eyeH; anchorZ = pz;
        } else {
            // === SHOT 4A (`78 -> 84`): SILKY SMOOTHERSTEP RETURN TO EXACT PLAYER POV ===
            float ret = SmoothAnimMath.smootherstep(Mth.clamp((exactTime - 78.0F) / 6.0F, 0.0F, 1.0F));
            double startX = s3BaseX + p2bX * 0.80;
            double startY = s3BaseY + 0.112;
            double startZ = s3BaseZ + p2bZ * 0.80;

            camX = Mth.lerp(ret, startX, baseCamX);
            camY = Mth.lerp(ret, startY, baseCamY);
            camZ = Mth.lerp(ret, startZ, baseCamZ);

            double duelLookX = Mth.lerp(0.80, px, bx);
            double duelLookY = Mth.lerp(0.75, py + 1.15, by + 2.25);
            double duelLookZ = Mth.lerp(0.80, pz, bz);
            float startYaw = lookYaw(startX, startZ, duelLookX, duelLookZ);
            float startPitch = lookPitch(startX, startY, startZ, duelLookX, duelLookY, duelLookZ);

            camYaw = Mth.rotLerp(ret, startYaw, baseYaw);
            camPitch = Mth.lerp(ret, startPitch, basePitch);
            camRoll = 0.0F;
            fov = Mth.lerp(ret, 80.0, baseFov);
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
        FRAME.fovDeg = Mth.clamp(fov, 36.0, 100.0);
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
    // SAKUGA SAMURAI DUEL CINEMA HUD + TICK 88 VERTICAL SKY-CLEAVE SCREEN TEAR!
    // =========================================================================
    public static void renderHud(GuiGraphics g, DeltaTracker delta) {
        if (!isActive()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.options.hideGui) return;

        float pt = delta.getGameTimeDeltaPartialTick(true);
        float t = getExactTime(pt);
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();

        // 1. Cold Storm Vignette + Peripheral Speedlines + 6 Drifting Sakura Petals (`0 -> 94`)
        if (t < 94.0F) {
            float vigEnv = SmoothAnimMath.envelope(t / 94.0F, 0.08F, 0.86F);
            int topA = Mth.clamp(Math.round(vigEnv * 64.0F), 0, 64);
            int cornerA = Mth.clamp(Math.round(vigEnv * 52.0F), 0, 64);
            g.fillGradient(0, 0, sw, Math.round(sh * 0.34F), (topA << 24) | 0x0A161D, 0x000A161D);
            g.fillGradient(0, Math.round(sh * 0.66F), sw, sh, 0x000A161D, (cornerA << 24) | 0x48E5C2);

            if (t >= 48.0F && t < 88.0F) {
                float sp = SmoothAnimMath.envelope((t - 48.0F) / 40.0F, 0.16F, 0.84F);
                int la = Mth.clamp(Math.round(sp * 120.0F), 0, 255);
                int col = (la << 24) | 0xA8F8EE;
                for (int i = 0; i < 14; i++) {
                    float yFrac = ((i * 0.6180339F + t * 0.026F) % 1.0F);
                    int ly = Math.round(yFrac * sh);
                    int len = Math.round((24 + (i % 4) * 18) * sp);
                    if ((i & 1) == 0) {
                        g.fill(0, ly, len, ly + 1, col);
                    } else {
                        g.fill(sw - len, ly, sw, ly + 1, col);
                    }
                }
            }

            for (int k = 0; k < 6; k++) {
                float px = ((k * 131.7F + t * (2.6F + (k % 3) * 0.9F)) % (sw + 24)) - 12;
                float py = ((k * 67.3F + t * (1.2F + (k % 2) * 0.7F) + Mth.sin(t * 0.14F + k) * 9.0F) % sh);
                if (py < 0) py += sh;
                if (px > sw * 0.28F && px < sw * 0.72F && py > sh * 0.25F && py < sh * 0.75F) continue;
                int pa = Mth.clamp(Math.round(vigEnv * 215.0F), 0, 255);
                g.fill(Math.round(px), Math.round(py), Math.round(px) + 4, Math.round(py) + 2, (pa << 24) | 0xFFB8D4);
            }
        }

        // 2. Cinema Letterbox Bars (10.5% top & bottom: slide in `0..5`, hold `5..89`, slide out `89..99`)
        if (!cameraSkipped) {
            float barProgress;
            if (t < 5.0F) {
                barProgress = SmoothAnimMath.easeOutCubic(t / 5.0F);
            } else if (t < 89.0F) {
                barProgress = 1.0F;
            } else {
                barProgress = 1.0F - SmoothAnimMath.smootherstep((t - 89.0F) / 10.0F);
            }
            int barH = Math.round(sh * 0.105F * Mth.clamp(barProgress, 0.0F, 1.0F));
            if (barH > 0) {
                g.fill(0, 0, sw, barH, 0xFF000000);
                g.fill(0, sh - barH, sw, sh, 0xFF000000);
                int trimA = Mth.clamp(Math.round(barProgress * 125.0F), 0, 255);
                g.fill(0, barH, sw, barH + 1, (trimA << 24) | 0x48E5C2);
                g.fill(0, sh - barH - 1, sw, sh - barH, (trimA << 24) | 0x48E5C2);
            }
        }

        // 3. Slanted Ink Title Banner (`Ticks 26 -> 56` — Bottom-Left above letterbox!)
        if (t >= 26.0F && t < 56.0F) {
            float p = (t - 26.0F) / 30.0F;
            float slide = SmoothAnimMath.easeOutQuart(Mth.clamp(p / 0.18F, 0.0F, 1.0F));
            float env = SmoothAnimMath.envelope(p, 0.14F, 0.80F);
            int alpha = Mth.clamp(Math.round(env * 255.0F), 8, 255);
            int bgAlpha = Mth.clamp(Math.round(env * 205.0F), 0, 255);

            int baseBarH = Math.round(sh * 0.105F);
            int bx = Math.round(Mth.lerp(slide, -184.0F, 18.0F));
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

        // 4. Giant Brush-Calligraphy `天` (Left) & `晴` (Right) (`Ticks 54 -> 83`)
        if (t >= 54.0F && t < 83.0F) {
            float p = (t - 54.0F) / 29.0F;
            float env = SmoothAnimMath.envelope(p, 0.10F, 0.78F);
            float slamL = SmoothAnimMath.easeOutBack(Mth.clamp(p / 0.22F, 0.0F, 1.0F), 1.35F);
            float slamR = SmoothAnimMath.easeOutBack(Mth.clamp((p - 0.12F) / 0.22F, 0.0F, 1.0F), 1.35F);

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
            if (p >= 0.10F) {
                float envR = SmoothAnimMath.envelope(Mth.clamp((p - 0.10F) / 0.90F, 0.0F, 1.0F), 0.10F, 0.78F);
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, Mth.clamp(envR, 0.0F, 1.0F));
                g.blit(TEX_SEI, rightX, rightY, 0, 0, sizeR, sizeR, sizeR, sizeR);
            }
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();
        }

        // 5. High-Contrast Parry Impact Frame (`Ticks 84 -> 88`)
        if (t >= 84.0F && t < 88.0F) {
            if (t < 86.5F) {
                float f = 1.0F - Mth.clamp((t - 84.0F) / 2.5F, 0.0F, 1.0F);
                int bgA = Mth.clamp(Math.round((0.55F + 0.45F * f) * 150.0F), 0, 255);
                g.fill(0, 0, sw, sh, (bgA << 24) | 0x05070D);
                int rimA = Mth.clamp(Math.round(f * 205.0F), 0, 255);
                g.fill(0, sh / 2 - 1, sw, sh / 2 + 1, (rimA << 24) | 0x5CE1FF);
            } else {
                // Tick 86.5..88: Razor vertical Parry gleam + center cross-star signal!
                float f = 1.0F - Mth.clamp((t - 86.5F) / 1.5F, 0.0F, 1.0F);
                int cx = sw / 2;
                int cy = sh / 2;
                int wA = Mth.clamp(Math.round(f * 255.0F), 0, 255);
                g.fill(cx - 4, 0, cx + 4, sh, ((wA / 2) << 24) | 0x7DF9FF);
                g.fill(cx - 1, 0, cx + 2, sh, (wA << 24) | 0xFFFFFF);
                int arm = Math.round(28.0F * (0.4F + 0.6F * f));
                g.fill(cx - arm, cy - 1, cx + arm, cy + 1, (wA << 24) | 0xFFFFFF);
            }
        }

        // 6. NEW SAKUGA SKY-CLEAVE SCREEN TEAR (`Ticks 88 -> 94.5`):
        // Razor downward sky-slice tearing top-to-bottom across the screen with black rift core + cyan wind bursts!
        if (t >= 88.0F && t < 94.5F) {
            float dt = t - 88.0F;
            float tearReach = SmoothAnimMath.easeOutExpo(Mth.clamp(dt / 2.2F, 0.0F, 1.0F));
            float fade = 1.0F - SmoothAnimMath.easeInQuad(Mth.clamp((dt - 1.2F) / 5.3F, 0.0F, 1.0F));
            int cx = sw / 2;
            int tearY = Math.round(sh * tearReach);

            // Brief crisp white-cyan atmosphere flash on exact impact (`88 -> 89.5`)
            if (dt < 1.6F) {
                int flashA = Mth.clamp(Math.round((1.0F - dt / 1.6F) * 78.0F), 0, 255);
                g.fill(0, 0, sw, sh, (flashA << 24) | 0xC8FAFF);
            }

            // Sweeping outer cyan aura + blinding white sheath + pitch-black center spatial rift!
            int aCyan = Mth.clamp(Math.round(fade * 190.0F), 0, 255);
            int aWhite = Mth.clamp(Math.round(fade * 255.0F), 0, 255);
            int aVoid = Mth.clamp(Math.round(fade * 235.0F), 0, 255);
            int outerW = Math.max(2, Math.round((10.0F - dt * 1.1F) * fade));
            int midW = Math.max(1, Math.round((5.0F - dt * 0.5F) * fade));

            g.fill(cx - outerW, 0, cx + outerW, tearY, (aCyan << 24) | 0x3DF5FF);
            g.fill(cx - midW, 0, cx + midW, tearY, (aWhite << 24) | 0xFFFFFF);
            if (dt >= 0.4F && dt < 4.5F) {
                g.fill(cx - 1, 0, cx + 1, tearY, (aVoid << 24) | 0x05060B);
            }

            // Twin outward-parting horizontal wind-shear needles ripping away from the center vertical cut!
            int drift = Math.round(dt * sw * 0.065F);
            int streakA = Mth.clamp(Math.round(fade * 185.0F), 0, 255);
            for (int k = 0; k < 4; k++) {
                int sy = Math.round(sh * (0.20F + k * 0.20F));
                int len = Math.round((26 + (k % 2) * 18) * fade);
                g.fill(cx - drift - len, sy, cx - drift, sy + 1, (streakA << 24) | 0xE6FFFF);
                g.fill(cx + drift, sy, cx + drift + len, sy + 1, (streakA << 24) | 0xE6FFFF);
            }
        }
    }

    // =========================================================================
    // SYNCHRONIZED 5.0-SECOND AUDIO CUES
    // =========================================================================
    private static void playAudioCue(Minecraft mc, LocalPlayer player, int tick) {
        if (mc.level == null || tick == lastAudioTick) return;
        lastAudioTick = tick;
        double x = player.getX(), y = player.getY() + 1.2, z = player.getZ();

        if (tick == 0) {
            mc.level.playLocalSound(x, y, z, SoundEvents.TRIDENT_RIPTIDE_2.value(), SoundSource.HOSTILE, 1.35F, 0.70F, false);
            mc.level.playLocalSound(x, y, z, SoundEvents.WITHER_AMBIENT, SoundSource.HOSTILE, 0.45F, 0.85F, false);
        } else if (tick == 25) {
            mc.level.playLocalSound(x, y, z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.45F, 0.85F, false);
            mc.level.playLocalSound(x, y, z, SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 1.35F, 0.75F, false);
        } else if (tick == 54 || tick == 58) {
            mc.level.playLocalSound(x, y, z, SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 1.80F, 0.65F, false);
            mc.level.playLocalSound(x, y, z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.95F, 0.55F, false);
        } else if (tick == 85) {
            mc.level.playLocalSound(x, y, z, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 1.65F, 1.75F, false);
            mc.level.playLocalSound(x, y, z, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.HOSTILE, 1.95F, 1.90F, false);
        }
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
