package com.abyssalrpg.client.weapon.cultivation.frostsword;

import com.abyssalrpg.util.SmoothAnimMath;
import com.abyssalrpg.weapon.cultivation.frostsword.FrostSoulSwordItem;
import com.abyssalrpg.weapon.cultivation.frostsword.FrostSwordActionC2SPayload;
import com.abyssalrpg.weapon.cultivation.frostsword.FrostSwordCultivationManager;
import com.abyssalrpg.weapon.cultivation.frostsword.FrostSwordRegistry;
import com.abyssalrpg.weapon.cultivation.frostsword.FrostSwordStateS2CPayload;
import com.abyssalrpg.weapon.cultivation.frostsword.FrostSwordVfxS2CPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

/**
 * Isolated Client State, Keybinds (`R` Flight, `G` Guard, `V` Myriad Swords),
 * and 60+ FPS Exponential-Damping Animation State for **Băng Hồn Cổ Kiếm**.
 * Uses Fabric KeyBindingHelper + bound-key edge detection when holding Frost Soul Sword
 * so `R` / `G` work with ZERO edits to existing weapon keybind handlers!
 */
public final class FrostSwordClientState {
    private static KeyMapping flyKey;
    private static KeyMapping guardKey;
    private static KeyMapping ultKey;

    private static boolean prevFlyDown = false;
    private static boolean prevGuardDown = false;
    private static boolean prevUltDown = false;
    private static boolean prevSpaceDown = false;
    private static long lastSpaceTapTick = -100L;
    private static long clientTick = 0L;

    // Client camera shake for Phase 4 Đại Kiếm Quy Tông impact (within 16 blocks!)
    private static int shakeTicks = 0;
    private static int shakeMaxTicks = 1;
    private static float shakeIntensity = 0.0F;

    // Guard flag so 3rd-person HumanoidModel pose never leaks into 1st-person right hand rendering!
    private static boolean renderingFirstPersonHand = false;

    public static boolean isRenderingFirstPersonHand() {
        return renderingFirstPersonHand;
    }

    public static void setRenderingFirstPersonHand(boolean active) {
        renderingFirstPersonHand = active;
    }

    private static final Map<Integer, SyncedPlayerVisual> PLAYER_VISUALS = new HashMap<>();

    public static final class SyncedPlayerVisual {
        public boolean flying;
        public boolean boosting;
        public boolean guardActive;
        public boolean swordHiddenInHand;
        public boolean ultCasting;
        public boolean dismounting;

        public int mountTicks;
        public int boostTicks;
        public int comboStep;
        public int comboAnimTicks;
        public int ultPhase;
        public int ultPhaseTicks;
        public int ultCooldownTicks;

        public float targetBankRollDeg;
        public float targetFlightPitchDeg;

        // Smooth sub-tick damped client interpolation states (prev -> curr for 60+ FPS!)
        public float prevBankRoll, bankRoll;
        public float prevFlightPitch, flightPitch;
        public float prevMountBlend, mountBlend;
        public float prevBoostBlend, boostBlend;
        public float prevComboBlend, comboBlend;
        public float prevUltBlend, ultBlend;
        public float prevDismountBlend, dismountBlend;
        public long lastUpdateTick;
    }

    private FrostSwordClientState() {}

    public static void initKeybinds() {
        flyKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.abyssalrpg.frost_sword_fly",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_R,
                "key.categories.abyssalrpg.cultivation"));
        guardKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.abyssalrpg.frost_sword_guard",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_G,
                "key.categories.abyssalrpg.cultivation"));
        ultKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.abyssalrpg.frost_sword_ult",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_V,
                "key.categories.abyssalrpg.cultivation"));

        FrostSoulSwordItem.clientFlyKeyName = () -> flyKey != null ? flyKey.getTranslatedKeyMessage().getString() : "R";
        FrostSoulSwordItem.clientGuardKeyName = () -> guardKey != null ? guardKey.getTranslatedKeyMessage().getString() : "G";
        FrostSoulSwordItem.clientUltKeyName = () -> ultKey != null ? ultKey.getTranslatedKeyMessage().getString() : "V";
        FrostSwordCultivationManager.clientRidingPoseCheck = p -> isPlayerRidingVisually(p.getId());
    }

    public static long getClientTick() {
        return clientTick;
    }

    public static void clearAll() {
        PLAYER_VISUALS.clear();
        shakeTicks = 0;
        shakeIntensity = 0.0F;
        FrostSwordVfxRenderer.clear();
    }

    public static SyncedPlayerVisual getVisual(int playerId) {
        return PLAYER_VISUALS.get(playerId);
    }

    public static boolean isSwordHiddenInHand(int playerId) {
        SyncedPlayerVisual v = PLAYER_VISUALS.get(playerId);
        return v != null && v.swordHiddenInHand;
    }

    public static boolean isPlayerFlying(int playerId) {
        SyncedPlayerVisual v = PLAYER_VISUALS.get(playerId);
        return v != null && v.flying;
    }

    public static boolean isPlayerRidingVisually(int playerId) {
        SyncedPlayerVisual v = PLAYER_VISUALS.get(playerId);
        return v != null && (v.flying || v.mountBlend > 0.02F);
    }

    public static boolean hasActiveCultivationPose(int playerId) {
        SyncedPlayerVisual v = PLAYER_VISUALS.get(playerId);
        if (v == null) return false;
        return v.flying || v.mountBlend > 0.01F || v.comboBlend > 0.01F
                || v.ultCasting || v.ultBlend > 0.01F;
    }

    public static float getLocalCameraBankRollDeg(float partialTick) {
        LocalPlayer lp = Minecraft.getInstance().player;
        if (lp == null) return 0.0F;
        SyncedPlayerVisual v = PLAYER_VISUALS.get(lp.getId());
        if (v == null || v.mountBlend < 0.02F) return 0.0F;
        float roll = Mth.lerp(partialTick, v.prevBankRoll, v.bankRoll);
        float blend = Mth.lerp(partialTick, v.prevMountBlend, v.mountBlend);
        return roll * 0.20F * blend; // Gentle ±4.8° flight camera horizon tilt!
    }

    public static float getShakeAmount(float partialTick) {
        if (shakeTicks <= 0) return 0.0F;
        float rem = Math.max(0.0F, shakeTicks - partialTick);
        float frac = rem / Math.max(1.0F, shakeMaxTicks);
        return shakeIntensity * frac * frac;
    }

    public static void handleStatePayload(FrostSwordStateS2CPayload p) {
        SyncedPlayerVisual v = PLAYER_VISUALS.computeIfAbsent(p.playerId(), k -> new SyncedPlayerVisual());
        v.flying = (p.flags() & FrostSwordStateS2CPayload.FLAG_FLYING) != 0;
        v.boosting = (p.flags() & FrostSwordStateS2CPayload.FLAG_BOOSTING) != 0;
        v.guardActive = (p.flags() & FrostSwordStateS2CPayload.FLAG_GUARD_ACTIVE) != 0;
        v.swordHiddenInHand = (p.flags() & FrostSwordStateS2CPayload.FLAG_SWORD_HIDDEN_IN_HAND) != 0;
        boolean wasUlt = v.ultCasting;
        v.ultCasting = (p.flags() & FrostSwordStateS2CPayload.FLAG_ULT_CASTING) != 0;
        v.dismounting = (p.flags() & FrostSwordStateS2CPayload.FLAG_DISMOUNTING) != 0;

        v.mountTicks = p.mountTicks();
        v.boostTicks = p.boostTicks();
        v.comboStep = p.comboStep();
        v.comboAnimTicks = p.comboAnimTicks();
        v.ultPhase = p.ultPhase();
        // Advance smoothly per client tick without 2-tick network jitter; resync if drifted > 2 ticks
        if (!wasUlt || !v.ultCasting || Math.abs(v.ultPhaseTicks - p.ultPhaseTicks()) > 2) {
            v.ultPhaseTicks = p.ultPhaseTicks();
        }
        v.ultCooldownTicks = p.ultCooldownTicks();
        v.targetBankRollDeg = p.bankRollDeg();
        v.targetFlightPitchDeg = p.flightPitchDeg();
        v.lastUpdateTick = clientTick;
    }

    public static void handleVfxPayload(ClientLevel level, FrostSwordVfxS2CPayload p) {
        FrostSwordVfxRenderer.handlePayload(p, clientTick);
        // Trigger crisp client camera shake within 16 blocks on Đại Kiếm Quy Tông grand impact!
        if (p.kind() == FrostSwordVfxS2CPayload.VFX_MYRIAD_GRAND_IMPACT) {
            LocalPlayer lp = Minecraft.getInstance().player;
            if (lp != null) {
                double distSq = lp.distanceToSqr(p.x(), p.y(), p.z());
                if (distSq <= 16.0 * 16.0) {
                    float falloff = 1.0F - (float) (Math.sqrt(distSq) / 16.0);
                    shakeIntensity = Math.max(shakeIntensity, 1.35F * falloff);
                    shakeMaxTicks = 12;
                    shakeTicks = 12;
                }
            }
        }
    }

    public static void tickClient(Minecraft mc) {
        if (mc.isPaused()) return;
        clientTick++;
        if (shakeTicks > 0) shakeTicks--;

        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null) {
            prevFlyDown = prevGuardDown = prevUltDown = prevSpaceDown = false;
            return;
        }

        // 1. Update damped visual interpolations for all tracked players (0.05s = 1 tick dt)
        final float dt = 0.05F;
        for (Player p : level.players()) {
            SyncedPlayerVisual v = PLAYER_VISUALS.get(p.getId());
            if (v == null) continue;

            v.prevBankRoll = v.bankRoll;
            v.prevFlightPitch = v.flightPitch;
            v.prevMountBlend = v.mountBlend;
            v.prevBoostBlend = v.boostBlend;
            v.prevComboBlend = v.comboBlend;
            v.prevUltBlend = v.ultBlend;
            v.prevDismountBlend = v.dismountBlend;

            float targetMount = v.flying ? Mth.clamp(v.mountTicks / (float) FrostSwordCultivationManager.MOUNT_DURATION_TICKS, 0.15F, 1.0F) : 0.0F;
            v.mountBlend = SmoothAnimMath.expDamp(v.mountBlend, targetMount, v.flying ? 14.0F : 22.0F, dt);
            if (!v.flying && v.mountBlend < 0.018F) {
                v.mountBlend = 0.0F;
                v.dismounting = false;
            }
            v.boostBlend = SmoothAnimMath.expDamp(v.boostBlend, v.boosting ? 1.0F : 0.0F, 12.0F, dt);
            if (!v.boosting && v.boostBlend < 0.01F) v.boostBlend = 0.0F;
            v.comboBlend = SmoothAnimMath.expDamp(v.comboBlend, v.comboAnimTicks > 0 ? 1.0F : 0.0F, 18.0F, dt);
            if (v.comboAnimTicks <= 0 && v.comboBlend < 0.01F) v.comboBlend = 0.0F;
            v.ultBlend = SmoothAnimMath.expDamp(v.ultBlend, v.ultCasting ? 1.0F : 0.0F, v.ultCasting ? 24.0F : 12.0F, dt);
            if (!v.ultCasting && v.ultBlend < 0.01F) v.ultBlend = 0.0F;
            v.dismountBlend = SmoothAnimMath.expDamp(v.dismountBlend, (v.dismounting && v.mountBlend > 0.01F) ? 1.0F : 0.0F, 18.0F, dt);
            if (!v.dismounting && v.dismountBlend < 0.01F) v.dismountBlend = 0.0F;
            v.bankRoll = SmoothAnimMath.expDamp(v.bankRoll, v.flying ? v.targetBankRollDeg : 0.0F, 10.0F, dt);
            v.flightPitch = SmoothAnimMath.expDamp(v.flightPitch, v.flying ? v.targetFlightPitchDeg : 0.0F, 10.0F, dt);

            if (v.comboAnimTicks > 0) v.comboAnimTicks--;
            if (v.flying && v.mountTicks < FrostSwordCultivationManager.MOUNT_DURATION_TICKS) v.mountTicks++;
            if (v.ultCasting) v.ultPhaseTicks++;

            // Record dual Frost Ribbon Trails & controlled frost particles while Sword Soaring!
            if (v.flying && !p.isInvisible()) {
                recordFlightSwordTrailsAndParticles(level, p, v);
            }
        }

        // 2. Local player Cultivation Keybinds (only active when holding Frost Soul Sword or riding!)
        boolean holding = FrostSoulSwordItem.isHoldingFrostSword(player);
        SyncedPlayerVisual localVis = PLAYER_VISUALS.get(player.getId());
        boolean localFlying = localVis != null && localVis.flying;

        if (mc.screen != null || player.isSpectator() || (!holding && !localFlying)) {
            prevFlyDown = prevGuardDown = prevUltDown = prevSpaceDown = false;
            return;
        }

        long win = mc.getWindow().getWindow();
        boolean flyDown = isBoundKeyDown(win, flyKey);
        boolean guardDown = isBoundKeyDown(win, guardKey);
        boolean ultDown = isBoundKeyDown(win, ultKey);

        boolean flyPressed = (flyKey != null && flyKey.consumeClick()) || (flyDown && !prevFlyDown);
        boolean guardPressed = (guardKey != null && guardKey.consumeClick()) || (guardDown && !prevGuardDown);
        boolean ultPressed = (ultKey != null && ultKey.consumeClick()) || (ultDown && !prevUltDown);

        prevFlyDown = flyDown;
        prevGuardDown = guardDown;
        prevUltDown = ultDown;

        if (flyPressed) {
            ClientPlayNetworking.send(FrostSwordActionC2SPayload.simple(FrostSwordActionC2SPayload.ACTION_TOGGLE_FLIGHT));
        }
        if (guardPressed && holding) {
            ClientPlayNetworking.send(FrostSwordActionC2SPayload.simple(FrostSwordActionC2SPayload.ACTION_TOGGLE_GUARD));
        }
        if (ultPressed && holding) {
            ClientPlayNetworking.send(FrostSwordActionC2SPayload.simple(FrostSwordActionC2SPayload.ACTION_CAST_MYRIAD));
        }

        // 3. Continuous Sword Soaring Flight Steering + Ngự Phong Boost (`Hold Ctrl` OR double-tap `Space`!)
        if (localFlying) {
            float fwd = (mc.options.keyUp.isDown() ? 1.0F : 0.0F) - (mc.options.keyDown.isDown() ? 1.0F : 0.0F);
            float strafe = (mc.options.keyLeft.isDown() ? 1.0F : 0.0F) - (mc.options.keyRight.isDown() ? 1.0F : 0.0F);
            boolean spaceDown = mc.options.keyJump.isDown();
            float vert = (spaceDown ? 1.0F : 0.0F) - (mc.options.keyShift.isDown() ? 1.0F : 0.0F);

            ClientPlayNetworking.send(new FrostSwordActionC2SPayload(
                    FrostSwordActionC2SPayload.ACTION_FLIGHT_INPUT,
                    fwd, strafe, vert, player.getYRot(), player.getXRot()
            ));

            // Boost trigger: Hold Ctrl (sprint key) while flying forward OR quick Space double-tap!
            boolean spaceEdge = spaceDown && !prevSpaceDown;
            boolean doubleTapSpace = spaceEdge && (clientTick - lastSpaceTapTick <= 7L);
            if (spaceEdge) {
                lastSpaceTapTick = clientTick;
            }
            if ((mc.options.keySprint.isDown() && fwd > 0.1F && !localVis.boosting) || doubleTapSpace) {
                ClientPlayNetworking.send(FrostSwordActionC2SPayload.simple(FrostSwordActionC2SPayload.ACTION_FLIGHT_BOOST));
            }
            prevSpaceDown = spaceDown;
        } else {
            prevSpaceDown = false;
        }
    }

    private static boolean isBoundKeyDown(long window, KeyMapping key) {
        if (key == null) return false;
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

    /** Records 2 sleek Frost Ribbon Trails (blade tip + guard horn span) & <= 2 particles every 2 ticks! */
    private static void recordFlightSwordTrailsAndParticles(ClientLevel level, Player p, SyncedPlayerVisual v) {
        float yawRad = p.yBodyRot * Mth.DEG_TO_RAD;
        double fwdX = -Mth.sin(yawRad);
        double fwdZ = Mth.cos(yawRad);
        double rightX = -Mth.cos(yawRad);
        double rightZ = -Mth.sin(yawRad);
        double baseY = p.getY() - 0.06;

        // Trail 1: Blade Tip Ribbon (`+1.55b` forward)
        FrostSwordVfxRenderer.recordFlightTrail(p.getId() * 2,
                p.getX() + fwdX * 1.55, baseY, p.getZ() + fwdZ * 1.55,
                (float) rightX, 0.0F, (float) rightZ, v.boosting);
        // Trail 2: Crossguard Horn Span Ribbon (`-0.35b` back, slightly wider)
        FrostSwordVfxRenderer.recordFlightTrail(p.getId() * 2 + 1,
                p.getX() - fwdX * 0.35, baseY + 0.02, p.getZ() - fwdZ * 0.35,
                (float) rightX, 0.0F, (float) rightZ, v.boosting);

        // Max 2 particles every 2 ticks (Distance LOD > 48b skips!)
        if ((clientTick & 1L) == 0L) {
            Player cam = Minecraft.getInstance().player;
            if (cam != null && cam.distanceToSqr(p) > 48.0 * 48.0) return;
            level.addParticle(ParticleTypes.SNOWFLAKE,
                    p.getX() - fwdX * 0.65 + (level.random.nextDouble() - 0.5) * 0.55,
                    baseY + 0.04,
                    p.getZ() - fwdZ * 0.65 + (level.random.nextDouble() - 0.5) * 0.55,
                    -fwdX * 0.04, -0.01, -fwdZ * 0.04);
            if (v.boosting || (clientTick & 3L) == 0L) {
                level.addParticle(ParticleTypes.END_ROD,
                        p.getX() - fwdX * 0.9 + (level.random.nextDouble() - 0.5) * 0.35,
                        baseY + 0.05,
                        p.getZ() - fwdZ * 0.9 + (level.random.nextDouble() - 0.5) * 0.35,
                        0.0, 0.0, 0.0);
            }
        }
    }
}
