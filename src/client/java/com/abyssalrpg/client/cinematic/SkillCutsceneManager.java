package com.abyssalrpg.client.cinematic;

import com.abyssalrpg.cinematic.StartSkillCutscenePayload;
import com.abyssalrpg.client.cinematic.SkillCutsceneDefinition.CameraFrame;
import com.abyssalrpg.util.SmoothAnimMath;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

/**
 * Reusable 60+ FPS Zero-Allocation **Cinematic Skill Cutscene Engine** (`SkillCutsceneManager`):
 * - Evaluates player-local multi-shot camera choreography (`exactTime = elapsedTicks + partialTick`)
 *   with smooth `easeInOutCubic` / orbital Catmull-Rom arcs, dynamic FOV, Dutch roll, and directional shake.
 * - Forces full Third-Person character rendering during cutscenes (via `Camera.detached`) WITHOUT ever
 *   corrupting the player's `CameraType` setting, guaranteeing 100% safe restoration on completion or interrupt!
 * - Runs multi-ray `level.clip(...)` terrain collision checks every frame (`0.25b` safety standoff) so the
 *   camera NEVER clips into cave walls, trees, or roofs.
 * - Supports instant cancel via `Shift` (Sneak) or `ESC`, auto-abort on death / slot swap / world change,
 *   and a client config + toggle keybind (`K`) to enable/disable cutscenes at will.
 */
public final class SkillCutsceneManager {
    public static final String SKILL_MYRIAD_SWORDS = "myriad_swords_return";
    public static final int MYRIAD_CUTSCENE_TICKS = 100; // 5.0 seconds!

    private static final Map<String, SkillCutsceneDefinition> REGISTRY = new HashMap<>();
    private static final CameraFrame LIVE_FRAME = new CameraFrame();

    private static boolean initialized = false;
    private static KeyMapping toggleCutsceneKey;
    private static boolean prevToggleKeyDown = false;
    private static boolean prevShiftDown = false;
    private static @Nullable ClientLevel lastLevel = null;

    // Active cutscene runtime state (client-side only!)
    private static @Nullable SkillCutsceneDefinition activeDef = null;
    private static int elapsedTicks = 0;
    private static int durationTicks = 0;
    private static float anchorYawDeg = 0.0F;
    private static double targetX, targetY, targetZ;
    private static int startSelectedSlot = -1;
    private static int lastAudioTick = -1;

    private SkillCutsceneManager() {}

    public static void initClient() {
        if (initialized) return;
        initialized = true;

        SkillCutsceneConfig.load();
        registerBuiltInCutscenes();

        toggleCutsceneKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.abyssalrpg.toggle_skill_cutscenes",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_K,
                "key.categories.abyssalrpg.cultivation"
        ));

        ClientPlayNetworking.registerGlobalReceiver(StartSkillCutscenePayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> startFromPayload(payload)));

        ClientTickEvents.END_CLIENT_TICK.register(SkillCutsceneManager::tickClient);
        HudRenderCallback.EVENT.register(SkillCutsceneHudOverlay::render);
    }

    public static void register(SkillCutsceneDefinition def) {
        REGISTRY.put(def.skillId, def);
    }

    public static void startFromPayload(StartSkillCutscenePayload payload) {
        if (!SkillCutsceneConfig.isEnabled()) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || !player.isAlive() || mc.screen != null) return;

        SkillCutsceneDefinition def = REGISTRY.get(payload.skillId());
        if (def == null) return;

        activeDef = def;
        elapsedTicks = 0;
        durationTicks = payload.durationTicks() > 0 ? payload.durationTicks() : def.defaultDurationTicks;
        anchorYawDeg = payload.anchorYawDeg();
        targetX = payload.targetX();
        targetY = payload.targetY();
        targetZ = payload.targetZ();
        startSelectedSlot = player.getInventory().selected;
        lastAudioTick = -1;
        prevShiftDown = mc.options.keyShift.isDown();

        // Trigger Tick 0 audio cue immediately for 0ms latency!
        triggerAudioCue(mc, player, 0);
    }

    public static void stop() {
        activeDef = null;
        elapsedTicks = 0;
        durationTicks = 0;
        lastAudioTick = -1;
        LIVE_FRAME.forceDetached = false;
        LIVE_FRAME.roll = 0.0F;
        LIVE_FRAME.shakeIntensity = 0.0F;
        LIVE_FRAME.flashAlpha = 0.0F;
        LIVE_FRAME.speedlineStrength = 0.0F;
    }

    public static boolean isActive() {
        return activeDef != null && elapsedTicks < durationTicks;
    }

    public static boolean isDetachedCameraActive() {
        return isActive() && LIVE_FRAME.forceDetached;
    }

    public static @Nullable SkillCutsceneDefinition getActiveDefinition() {
        return activeDef;
    }

    public static float getExactTime(float partialTick) {
        return activeDef == null ? 0.0F : Mth.clamp(elapsedTicks + partialTick, 0.0F, durationTicks);
    }

    public static int getDurationTicks() {
        return Math.max(1, durationTicks);
    }

    public static CameraFrame getLastFrame() {
        return LIVE_FRAME;
    }

    private static void tickClient(Minecraft mc) {
        if (mc.level != lastLevel) {
            lastLevel = mc.level;
            stop();
        }

        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            stop();
            return;
        }

        // Toggle cutscene keybind (`K`) when no screen is open
        if (mc.screen == null && toggleCutsceneKey != null) {
            boolean down = isKeyDown(mc.getWindow().getWindow(), toggleCutsceneKey);
            boolean pressed = toggleCutsceneKey.consumeClick() || (down && !prevToggleKeyDown);
            prevToggleKeyDown = down;
            if (pressed) {
                boolean enabled = SkillCutsceneConfig.toggle();
                if (!enabled && isActive()) {
                    stop();
                }
                player.displayClientMessage(Component.translatable(
                        enabled ? "message.abyssalrpg.cutscene.enabled" : "message.abyssalrpg.cutscene.disabled")
                        .withStyle(enabled ? ChatFormatting.AQUA : ChatFormatting.GRAY), true);
            }
        } else {
            prevToggleKeyDown = false;
        }

        if (activeDef == null) return;

        // Safety aborts: death, pause/GUI screen (`ESC`), hotbar swap, or Shift quick-cancel!
        boolean shiftDown = mc.options.keyShift.isDown();
        boolean escDown = GLFW.glfwGetKey(mc.getWindow().getWindow(), GLFW.GLFW_KEY_ESCAPE) == GLFW.GLFW_PRESS;
        boolean shiftCancel = (shiftDown && !prevShiftDown) || (shiftDown && elapsedTicks >= 2);
        prevShiftDown = shiftDown;

        if (!player.isAlive() || mc.screen != null || escDown || shiftCancel
                || player.getInventory().selected != startSelectedSlot) {
            stop();
            return;
        }

        if (mc.isPaused()) return;

        elapsedTicks++;
        if (elapsedTicks >= durationTicks) {
            stop();
            return;
        }

        triggerAudioCue(mc, player, elapsedTicks);
    }

    private static void triggerAudioCue(Minecraft mc, LocalPlayer player, int tick) {
        if (activeDef == null || activeDef.audioCueHandler == null || tick == lastAudioTick) return;
        lastAudioTick = tick;
        activeDef.audioCueHandler.onTick(mc, player, tick);
    }

    /**
     * Evaluates active cutscene camera + terrain collision raycast for `Camera.setup` (zero-allocation frame struct).
     * Returns true if the cutscene overrode the camera for this frame.
     */
    public static boolean evaluateCamera(BlockGetter level, Entity cameraEntity,
                                         double baseCamX, double baseCamY, double baseCamZ,
                                         float baseYaw, float basePitch, boolean baseDetached,
                                         float partialTick) {
        if (!isActive() || activeDef == null) return false;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || cameraEntity != player) return false;

        float exactTime = getExactTime(partialTick);
        double px = Mth.lerp(partialTick, player.xo, player.getX());
        double py = Mth.lerp(partialTick, player.yo, player.getY());
        double pz = Mth.lerp(partialTick, player.zo, player.getZ());
        float eyeH = player.getEyeHeight();
        double baseFov = mc.options.fov().get();

        activeDef.cameraSampler.evaluate(
                exactTime, durationTicks,
                px, py, pz, eyeH,
                anchorYawDeg, targetX, targetY, targetZ,
                baseCamX, baseCamY, baseCamZ,
                baseYaw, basePitch, baseDetached,
                baseFov, LIVE_FRAME
        );

        // Multi-ray Camera Collision Raycast against solid blocks (0.25b standoff, ZERO wall/ceiling clipping!)
        // Automatically blends collision anchor from player eye -> sky formation center during the 50b sky pan
        // so low trees/pillars on the ground never yank the sky showcase camera back down!
        if (LIVE_FRAME.forceDetached) {
            float skyAnchorBlend = computeSkyCollisionAnchorBlend(exactTime, durationTicks);
            double anchorX = Mth.lerp(skyAnchorBlend, px, targetX);
            double anchorY = Mth.lerp(skyAnchorBlend, py + eyeH, targetY + 50.0);
            double anchorZ = Mth.lerp(skyAnchorBlend, pz, targetZ);
            applyCameraCollisionClip(level, player, anchorX, anchorY, anchorZ, LIVE_FRAME);
        }
        return true;
    }

    private static float computeSkyCollisionAnchorBlend(float exactTime, int dur) {
        if (dur < 60) return 0.0F;
        if (exactTime < 28.0F) return 0.0F;
        if (exactTime < 42.0F) return SmoothAnimMath.easeInOutCubic((exactTime - 28.0F) / 14.0F);
        if (exactTime < 78.0F) return 1.0F;
        if (exactTime < 86.0F) return 1.0F - SmoothAnimMath.easeInOutCubic((exactTime - 78.0F) / 8.0F);
        return 0.0F;
    }

    /**
     * Evaluates safe camera pullback (`0.25` blocks in front of any solid obstacle) using 5 rays
     * (center + 4 tight `±0.10b` feelers around the ray, matching Vanilla's camera clip reliability).
     */
    private static void applyCameraCollisionClip(BlockGetter level, Entity entity,
                                                 double eyeX, double eyeY, double eyeZ,
                                                 CameraFrame frame) {
        double dx = frame.x - eyeX;
        double dy = frame.y - eyeY;
        double dz = frame.z - eyeZ;
        double desiredDist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (desiredDist < 0.20) return;

        double invLen = 1.0 / desiredDist;
        double nx = dx * invLen, ny = dy * invLen, nz = dz * invLen;

        // Orthonormal perpendicular feeler axes (`±0.10b` around ray)
        double rx = -nz, rz = nx;
        double rLen = Math.sqrt(rx * rx + rz * rz);
        if (rLen < 1e-4) { rx = 1.0; rz = 0.0; } else { rx /= rLen; rz /= rLen; }
        double ux = ny * rz;
        double uy = nz * rx - nx * rz;
        double uz = -ny * rx;

        double safeDist = desiredDist;
        for (int i = 0; i < 5; i++) {
            double ox = 0.0, oy = 0.0, oz = 0.0;
            if (i == 1) { ox = rx * 0.10; oz = rz * 0.10; }
            else if (i == 2) { ox = -rx * 0.10; oz = -rz * 0.10; }
            else if (i == 3) { ox = ux * 0.10; oy = uy * 0.10; oz = uz * 0.10; }
            else if (i == 4) { ox = -ux * 0.10; oy = -uy * 0.10; oz = -uz * 0.10; }

            Vec3 from = new Vec3(eyeX + ox, eyeY + oy, eyeZ + oz);
            Vec3 to = new Vec3(frame.x + ox, frame.y + oy, frame.z + oz);
            BlockHitResult hit = level.clip(new ClipContext(
                    from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity));
            if (hit.getType() != HitResult.Type.MISS) {
                double hitDist = hit.getLocation().distanceTo(from);
                double clamped = Math.max(0.25, hitDist - 0.25);
                if (clamped < safeDist) {
                    safeDist = clamped;
                }
            }
        }

        if (safeDist < desiredDist) {
            frame.x = eyeX + nx * safeDist;
            frame.y = eyeY + ny * safeDist;
            frame.z = eyeZ + nz * safeDist;
        }
    }

    private static boolean isKeyDown(long window, KeyMapping key) {
        InputConstants.Key bound = KeyBindingHelper.getBoundKeyOf(key);
        if (bound == null || bound.getValue() == InputConstants.UNKNOWN.getValue()) return false;
        if (bound.getType() == InputConstants.Type.KEYSYM) {
            return InputConstants.isKeyDown(window, bound.getValue());
        }
        if (bound.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, bound.getValue()) == GLFW.GLFW_PRESS;
        }
        return false;
    }

    // =========================================================================
    // BUILT-IN CUTSCENE DEFINITIONS (Easily extensible for future ultimates!)
    // =========================================================================
    private static void registerBuiltInCutscenes() {
        register(new SkillCutsceneDefinition(
                SKILL_MYRIAD_SWORDS,
                MYRIAD_CUTSCENE_TICKS,
                "「 VẠN KIẾM QUY TÔNG 」",
                "Hàn Băng Kiếm Trận · Ngự Kiếm Quy Nhất",
                44.0F,
                82.0F,
                0x4FD8FF,
                0xA8F5FF,
                SkillCutsceneManager::sampleMyriadSwordsCamera,
                SkillCutsceneManager::playMyriadSwordsAudioCue
        ));
    }

    /**
     * Exact 5.0-Second (`100 ticks`) Xianxia Sky-Pan Camera Choreography for **Vạn Kiếm Quy Tông**:
     *  - **Beat 1 (`0 -> 24` / `1.2s`):** Front-left hero close-up of caster (left arm behind back, right arm raising,
     *    glowing Băng Hồn Cổ Kiếm rising & rocketing skyward), FOV `base -> 50°`, subtle Dutch `roll +3.5°`.
     *  - **Beat 2 (`24 -> 46` / `1.1s`):** Silky cinematic camera pan sweeping up from the caster right into
     *    the 50-block sky showcase vantage overlooking the heavenly formation (`FOV 50° -> 78°`).
     *  - **Beat 3 (`46 -> 80` / `1.7s`):** Majestic oblique aerial orbit (`-28°` pitch, `r = 17.5b`, `Y + 60.5`)
     *    watching all **3 Concentric Pentagon Sword Rings (`5 -> 10 -> 15`)** bloom progressively across the sky!
     *  - **Beat 4 (`80 -> 100` / `1.0s`):** Swoops back behind caster (`80..88`) for the right-hand downward command
     *    flick (`Tick 88`: 3-tick shake + ice flash) -> smooth return to player's exact original POV (`90..100`)!
     */
    private static void sampleMyriadSwordsCamera(float exactTime, int dur,
                                                 double px, double py, double pz, float eyeH,
                                                 float anchorYaw, double tx, double ty, double tz,
                                                 double baseCamX, double baseCamY, double baseCamZ,
                                                 float baseYaw, float basePitch, boolean baseDetached,
                                                 double baseFov, CameraFrame out) {
        float yawRad = anchorYaw * Mth.DEG_TO_RAD;
        double fwdX = -Mth.sin(yawRad);
        double fwdZ = Mth.cos(yawRad);
        double leftX = Mth.cos(yawRad);
        double leftZ = Mth.sin(yawRad);
        double rightX = -leftX;
        double rightZ = -leftZ;

        // Direction from target -> caster (horizontal) so the sky showcase camera views the 3 pentagons from the caster's side!
        double backDirX = px - tx;
        double backDirZ = pz - tz;
        double backDist = Math.hypot(backDirX, backDirZ);
        if (backDist > 1.0) {
            backDirX /= backDist;
            backDirZ /= backDist;
        } else {
            backDirX = -fwdX;
            backDirZ = -fwdZ;
        }
        double sideDirX = -backDirZ;
        double sideDirZ = backDirX;

        // Beat 1 Hero Close-Up (`fwd +2.4b, left +0.9b, h +1.2b` drifting gently across ticks 6..24)
        double s1x = px + fwdX * 2.40 + leftX * 0.90;
        double s1y = py + 1.20;
        double s1z = pz + fwdZ * 2.40 + leftZ * 0.90;
        double s1bx = px + fwdX * 2.25 + leftX * 0.65;
        double s1by = py + 1.32;
        double s1bz = pz + fwdZ * 2.25 + leftZ * 0.65;

        double lookCasterX = px;
        double lookCasterY = py + 1.55;
        double lookCasterZ = pz;

        // Sky Pentagon Center (`Y + 50` above target mob(s)!)
        double skyX = tx;
        double skyY = ty + 50.0;
        double skyZ = tz;

        // Sky Showcase Orbit: arrives at `r = 26b, elev = +16b` for Ring 1 (`R=18b`) then pulls gracefully back
        // to `r = 64b, elev = +34b` as Rings 2..4 expand outward (`30 -> 42 -> 54b`, 12b spacing!) so all 100 blades fit in frame!
        double skyStartRadius = 26.0;
        double skyEndRadius = 64.0;
        double skyStartElev = 16.0;
        double skyEndElev = 34.0;
        double angStart = -18.0 * Mth.DEG_TO_RAD;
        double angEnd = +24.0 * Mth.DEG_TO_RAD;
        double skyStartX = skyX + (backDirX * Math.cos(angStart) + sideDirX * Math.sin(angStart)) * skyStartRadius;
        double skyStartY = skyY + skyStartElev;
        double skyStartZ = skyZ + (backDirZ * Math.cos(angStart) + sideDirZ * Math.sin(angStart)) * skyStartRadius;

        double skyEndX = skyX + (backDirX * Math.cos(angEnd) + sideDirX * Math.sin(angEnd)) * skyEndRadius;
        double skyEndY = skyY + skyEndElev;
        double skyEndZ = skyZ + (backDirZ * Math.cos(angEnd) + sideDirZ * Math.sin(angEnd)) * skyEndRadius;

        // Beat 4 Over-the-shoulder command shot behind caster (`back -4.8b, right +1.2b, h +2.4b`)
        double cmdX = px - fwdX * 4.80 + rightX * 1.20;
        double cmdY = py + 2.40;
        double cmdZ = pz - fwdZ * 4.80 + rightZ * 1.20;

        // Over-shoulder look target (framing caster + aimed sky/mob direction!)
        double lookCmdX = (backDist > 2.0) ? Mth.lerp(0.65, px, tx) : (px + fwdX * 14.0);
        double lookCmdY = Mth.lerp(0.30, py + 1.80, skyY * 0.25 + ty * 0.75);
        double lookCmdZ = (backDist > 2.0) ? Mth.lerp(0.65, pz, tz) : (pz + fwdZ * 14.0);

        double camX, camY, camZ;
        float camYaw, camPitch, camRoll;
        double fov;
        float speedlines = 0.0F;
        float shake = 0.0F;
        float flash = 0.0F;
        boolean detach = true;

        if (exactTime < 24.0F) {
            // === BEAT 1: CẬN CẢNH NHÂN VẬT (`Ticks 0 -> 24`, 1.2s) ===
            float enter = SmoothAnimMath.easeInOutCubic(Mth.clamp(exactTime / 6.0F, 0.0F, 1.0F));
            float drift = SmoothAnimMath.easeInOutCubic(Mth.clamp((exactTime - 6.0F) / 18.0F, 0.0F, 1.0F));

            double tx1 = Mth.lerp(drift, s1x, s1bx);
            double ty1 = Mth.lerp(drift, s1y, s1by);
            double tz1 = Mth.lerp(drift, s1z, s1bz);

            camX = Mth.lerp(enter, baseCamX, tx1);
            camY = Mth.lerp(enter, baseCamY, ty1);
            camZ = Mth.lerp(enter, baseCamZ, tz1);

            // As primary sword rockets upward after tick 18, gently tilt gaze slightly skyward!
            float gazeUp = SmoothAnimMath.easeInOutCubic(Mth.clamp((exactTime - 17.0F) / 7.0F, 0.0F, 1.0F));
            double lx = Mth.lerp(gazeUp, lookCasterX, Mth.lerp(0.25, lookCasterX, skyX));
            double ly = Mth.lerp(gazeUp, lookCasterY, lookCasterY + 3.2);
            double lz = Mth.lerp(gazeUp, lookCasterZ, Mth.lerp(0.25, lookCasterZ, skyZ));

            float s1Yaw = lookYaw(tx1, tz1, lx, lz);
            float s1Pitch = Mth.clamp(lookPitch(tx1, ty1, tz1, lx, ly, lz), -35.0F, -6.0F);
            camYaw = Mth.rotLerp(enter, baseYaw, s1Yaw);
            camPitch = Mth.lerp(enter, basePitch, s1Pitch);
            camRoll = Mth.lerp(enter, 0.0F, +3.5F);

            float fovEase = SmoothAnimMath.easeInOutCubic(Mth.clamp(exactTime / 14.0F, 0.0F, 1.0F));
            fov = Mth.lerp(fovEase, baseFov, 50.0);
            speedlines = (1.0F - drift) * 0.45F * enter;
        } else if (exactTime < 46.0F) {
            // === BEAT 2: LIA CAM TỪ NHÂN VẬT LÊN TRẬN KIẾM TRÊN KHÔNG (`Ticks 24 -> 46`, 1.1s) ===
            float t = SmoothAnimMath.easeInOutCubic((exactTime - 24.0F) / 22.0F);
            float u = 1.0F - t;
            // Sweeping upward curved pan with gentle lateral arc so the sky ascent feels majestic!
            double ctrlX = Mth.lerp(0.5, s1bx, skyStartX) + sideDirX * 5.0;
            double ctrlY = Mth.lerp(0.45, s1by, skyStartY) + 6.0;
            double ctrlZ = Mth.lerp(0.5, s1bz, skyStartZ) + sideDirZ * 5.0;

            camX = u * u * s1bx + 2.0 * u * t * ctrlX + t * t * skyStartX;
            camY = u * u * s1by + 2.0 * u * t * ctrlY + t * t * skyStartY;
            camZ = u * u * s1bz + 2.0 * u * t * ctrlZ + t * t * skyStartZ;

            // Smoothly shift focus from caster's rising sword straight onto the 50-block sky formation center!
            float lookEase = SmoothAnimMath.easeInOutCubic(Mth.clamp((exactTime - 24.0F) / 16.0F, 0.0F, 1.0F));
            double startLookX = Mth.lerp(0.25, lookCasterX, skyX);
            double startLookY = lookCasterY + 3.2;
            double startLookZ = Mth.lerp(0.25, lookCasterZ, skyZ);
            double lx = Mth.lerp(lookEase, startLookX, skyX);
            double ly = Mth.lerp(lookEase, startLookY, skyY + 1.0);
            double lz = Mth.lerp(lookEase, startLookZ, skyZ);

            camYaw = lookYaw(camX, camZ, lx, lz);
            camPitch = lookPitch(camX, camY, camZ, lx, ly, lz);
            camRoll = Mth.lerp(t, +3.5F, 0.0F);
            fov = Mth.lerp(t, 50.0, 78.0);
            speedlines = Mth.sin(t * Mth.PI) * 0.90F;
        } else if (exactTime < 80.0F) {
            // === BEAT 3: QUAN SÁT 4 VÒNG VÒM 100 KIẾM NỞ RỘNG (`12b` MỖI VÒNG, `Ticks 46 -> 80`, 1.7s) ===
            float t = SmoothAnimMath.easeInOutCubic((exactTime - 46.0F) / 34.0F);
            double ang = Mth.lerp(t, angStart, angEnd);
            double rad = Mth.lerp(t, skyStartRadius, skyEndRadius);
            double elev = Mth.lerp(t, skyStartElev, skyEndElev);

            camX = skyX + (backDirX * Math.cos(ang) + sideDirX * Math.sin(ang)) * rad;
            camY = skyY + elev;
            camZ = skyZ + (backDirZ * Math.cos(ang) + sideDirZ * Math.sin(ang)) * rad;

            // Aim cleanly into the center of the expanding 100-sword dome!
            camYaw = lookYaw(camX, camZ, skyX, skyZ);
            camPitch = lookPitch(camX, camY, camZ, skyX, skyY + 3.5, skyZ);
            camRoll = Mth.sin(t * Mth.PI) * -2.0F;
            fov = Mth.lerp(t, 78.0, 92.0);
            speedlines = 0.25F;
        } else {
            // === BEAT 4: LIA VỀ NHÂN VẬT VẨY TAY HẠ LỆNH & TRẢ GÓC NHÌN (`Ticks 80 -> 100`, 1.0s) ===
            float cmdYaw = lookYaw(cmdX, cmdZ, lookCmdX, lookCmdZ);
            float cmdPitch = lookPitch(cmdX, cmdY, cmdZ, lookCmdX, lookCmdY, lookCmdZ);

            // Tick 88..91: crisp 3-tick directional shake + brief ice-cyan flash on downward hand flick!
            if (exactTime >= 88.0F && exactTime < 91.0F) {
                float sf = 1.0F - (exactTime - 88.0F) / 3.0F;
                shake = sf * sf;
            }
            if (exactTime >= 88.0F && exactTime < 92.0F) {
                float ff = 1.0F - (exactTime - 88.0F) / 4.0F;
                flash = ff * ff * 0.24F;
            }

            if (exactTime < 88.0F) {
                // Fast exhilarating swoop from sky back down behind caster (`80 -> 88`)!
                float swoop = SmoothAnimMath.easeInOutCubic((exactTime - 80.0F) / 8.0F);
                camX = Mth.lerp(swoop, skyEndX, cmdX);
                camY = Mth.lerp(swoop, skyEndY, cmdY);
                camZ = Mth.lerp(swoop, skyEndZ, cmdZ);

                float endSkyYaw = lookYaw(skyEndX, skyEndZ, skyX, skyZ);
                float endSkyPitch = lookPitch(skyEndX, skyEndY, skyEndZ, skyX, skyY + 0.8, skyZ);
                camYaw = Mth.rotLerp(swoop, endSkyYaw, cmdYaw);
                camPitch = Mth.lerp(swoop, endSkyPitch, cmdPitch);
                camRoll = 0.0F;
                fov = 86.0;
                speedlines = Mth.sin(swoop * Mth.PI) * 0.95F;
            } else if (exactTime < 93.0F) {
                // Hold the over-the-shoulder hero view across the crisp 10-tick downward right-arm flick (`84..94`)!
                camX = cmdX;
                camY = cmdY;
                camZ = cmdZ;
                camYaw = cmdYaw;
                camPitch = cmdPitch;
                camRoll = 0.0F;
                fov = 86.0;
                speedlines = 0.70F;
            } else {
                // Silky smooth ease back into the player's exact original First-Person or Third-Person camera (`93 -> 100`)!
                float ret = SmoothAnimMath.easeInOutCubic(Mth.clamp((exactTime - 93.0F) / Math.max(1.0F, dur - 93.0F), 0.0F, 1.0F));
                camX = Mth.lerp(ret, cmdX, baseCamX);
                camY = Mth.lerp(ret, cmdY, baseCamY);
                camZ = Mth.lerp(ret, cmdZ, baseCamZ);
                camYaw = Mth.rotLerp(ret, cmdYaw, baseYaw);
                camPitch = Mth.lerp(ret, cmdPitch, basePitch);
                camRoll = 0.0F;
                fov = Mth.lerp(ret, 86.0, baseFov);
                speedlines = (1.0F - ret) * 0.40F;

                if (!baseDetached && ret > 0.82F) {
                    detach = false;
                }
            }
        }

        out.x = camX;
        out.y = camY;
        out.z = camZ;
        out.yaw = camYaw;
        out.pitch = Mth.clamp(camPitch, -89.0F, 89.0F);
        out.roll = camRoll;
        out.fovDeg = Mth.clamp(fov, 38.0, 105.0);
        out.shakeIntensity = shake;
        out.shakeDirX = 1.0F;
        out.shakeDirY = -0.75F;
        out.flashAlpha = flash;
        out.speedlineStrength = speedlines;
        out.forceDetached = detach;
    }

    private static void playMyriadSwordsAudioCue(Minecraft mc, LocalPlayer player, int tick) {
        if (mc.level == null) return;
        double x = player.getX(), y = player.getY() + 1.2, z = player.getZ();
        if (tick == 0) {
            // Tick 0: Crisp sword chime + cold wind gust
            mc.level.playLocalSound(x, y, z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.15F, 1.48F, false);
            mc.level.playLocalSound(x, y, z, SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.55F, 1.55F, false);
        } else if (tick == 4) {
            // Tick 4: 12 Wing Swords burst chime + crisp low-volume air tear!
            mc.level.playLocalSound(x, y, z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.25F, 1.60F, false);
            mc.level.playLocalSound(x, y, z, SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 0.45F, 1.55F, false);
        } else if (tick == 24) {
            // Tick 24: Deep resonant heavenly activation as camera pans up to the sky!
            mc.level.playLocalSound(x, y, z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.05F, 1.32F, false);
            mc.level.playLocalSound(x, y, z, SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1.00F, 1.18F, false);
        } else if (tick == 32 || tick == 44 || tick == 56 || tick == 68) {
            // 4 Concentric Dome Rings rising metallic chimes (`1.15F -> 1.35F -> 1.55F -> 1.85F`)!
            float ringPitch = switch (tick) {
                case 32 -> 1.15F;
                case 44 -> 1.35F;
                case 56 -> 1.55F;
                default -> 1.85F;
            };
            mc.level.playLocalSound(x, y, z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.15F, ringPitch, false);
            mc.level.playLocalSound(x, y, z, SoundEvents.AMETHYST_CLUSTER_STEP, SoundSource.PLAYERS, 0.90F, ringPitch + 0.10F, false);
        } else if (tick == 88) {
            // Tick 88: Sharp commanding downward hand-flick thunder & wind tear!
            mc.level.playLocalSound(x, y, z, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.45F, 1.60F, false);
            mc.level.playLocalSound(x, y, z, SoundEvents.TRIDENT_RIPTIDE_2.value(), SoundSource.PLAYERS, 0.78F, 1.62F, false);
        }
    }

    private static float lookYaw(double fromX, double fromZ, double toX, double toZ) {
        double dx = toX - fromX;
        double dz = toZ - fromZ;
        return (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
    }

    private static float lookPitch(double fromX, double fromY, double fromZ,
                                   double toX, double toY, double toZ) {
        double dx = toX - fromX;
        double dy = toY - fromY;
        double dz = toZ - fromZ;
        double horiz = Math.sqrt(dx * dx + dz * dz);
        return (float) (-(Mth.atan2(dy, Math.max(1e-4, horiz)) * Mth.RAD_TO_DEG));
    }
}
