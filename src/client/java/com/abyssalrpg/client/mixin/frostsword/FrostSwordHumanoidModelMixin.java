package com.abyssalrpg.client.mixin.frostsword;

import com.abyssalrpg.client.weapon.cultivation.frostsword.FrostSwordClientState;
import com.abyssalrpg.util.SmoothAnimMath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Isolated Third-Person Cultivation Pose Mixin (`HumanoidModel.setupAnim`) for **Băng Hồn Cổ Kiếm**:
 *  - **Ngự Kiếm Phi Hành:** Serene Sword-Immortal upright balance on blade with **BOTH arms gracefully
 *    clasped behind the lower back (`hai tay chắp sau lưng`)** and zero torso/shoulder splitting!
 *  - **Shift-Descend Protection:** Suppresses vanilla `crouching` BEFORE `setupAnim` runs and restores
 *    exact standing pivot coordinates so pressing Shift while flying NEVER deforms or breaks the model!
 *  - **Ngự Kiếm Công Kích / Vạn Kiếm Quy Tông:** Smooth Sword-Seal sweeps that transition cleanly back
 *    to hands-behind-back after casting.
 *  - Guarded against First-Person hand rendering (`isRenderingFirstPersonHand`) so 3rd-person arm angles
 *    never leak into First-Person view!
 */
@Mixin(HumanoidModel.class)
public abstract class FrostSwordHumanoidModelMixin<T extends LivingEntity> {
    @Shadow @Final public ModelPart head;
    @Shadow @Final public ModelPart hat;
    @Shadow @Final public ModelPart body;
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightLeg;
    @Shadow @Final public ModelPart leftLeg;
    @Shadow public boolean crouching;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
    private void abyssalrpg$cancelVanillaCrouchBeforeSetup(T entity, float limbSwing, float limbSwingAmount,
                                                           float ageInTicks, float netHeadYaw, float headPitch,
                                                           CallbackInfo ci) {
        if (FrostSwordClientState.isRenderingFirstPersonHand()) return;
        if (entity instanceof Player player && FrostSwordClientState.isPlayerRidingVisually(player.getId())) {
            this.crouching = false;
        }
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void abyssalrpg$applyFrostSwordCultivationPose(T entity, float limbSwing, float limbSwingAmount,
                                                           float ageInTicks, float netHeadYaw, float headPitch,
                                                           CallbackInfo ci) {
        if (FrostSwordClientState.isRenderingFirstPersonHand()) return;
        if (!(entity instanceof Player player)) return;
        FrostSwordClientState.SyncedPlayerVisual vis = FrostSwordClientState.getVisual(player.getId());
        if (vis == null) return;

        float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        float mountBlend = SmoothAnimMath.smoothstep(Mth.lerp(pt, vis.prevMountBlend, vis.mountBlend));
        float boostBlend = SmoothAnimMath.smoothstep(Mth.lerp(pt, vis.prevBoostBlend, vis.boostBlend));
        float comboBlend = SmoothAnimMath.smoothstep(Mth.lerp(pt, vis.prevComboBlend, vis.comboBlend));
        float ultBlend = SmoothAnimMath.smoothstep(Mth.lerp(pt, vis.prevUltBlend, vis.ultBlend));

        if (mountBlend <= 0.01F && comboBlend <= 0.01F && ultBlend <= 0.01F) {
            return;
        }

        float exactTime = entity.tickCount + pt;
        float gentleBreath = Mth.sin(exactTime * 0.14F) * 0.025F;

        // 1. SWORD SOARING IMMORTAL STANCE (standing serene on blade, BOTH arms clasped behind lower back!)
        if (mountBlend > 0.01F) {
            // Hard-lock standing pivot coordinates so Shift/crouch NEVER splits head, torso, arms, or legs!
            this.head.y = Mth.lerp(mountBlend, this.head.y, 0.0F);
            this.body.y = Mth.lerp(mountBlend, this.body.y, 0.0F);
            this.body.z = Mth.lerp(mountBlend, this.body.z, 0.0F);
            this.rightArm.y = Mth.lerp(mountBlend, this.rightArm.y, 2.0F);
            this.leftArm.y = Mth.lerp(mountBlend, this.leftArm.y, 2.0F);
            this.rightArm.z = Mth.lerp(mountBlend, this.rightArm.z, 0.0F);
            this.leftArm.z = Mth.lerp(mountBlend, this.leftArm.z, 0.0F);
            this.rightLeg.y = Mth.lerp(mountBlend, this.rightLeg.y, 12.0F);
            this.leftLeg.y = Mth.lerp(mountBlend, this.leftLeg.y, 12.0F);
            this.rightLeg.z = Mth.lerp(mountBlend, this.rightLeg.z, 0.0F);
            this.leftLeg.z = Mth.lerp(mountBlend, this.leftLeg.z, 0.0F);

            // Dignified upright torso (zero yaw twist so shoulders stay 100% flush with jacket!)
            this.body.yRot = Mth.lerp(mountBlend, this.body.yRot, 0.0F);
            this.body.xRot = Mth.lerp(mountBlend, this.body.xRot, 0.06F * boostBlend);
            this.body.zRot = Mth.lerp(mountBlend, this.body.zRot, 0.0F);

            // Poised surf-balance legs planted cleanly atop the broad Frost Sword face!
            this.rightLeg.xRot = Mth.lerp(mountBlend, this.rightLeg.xRot, -0.14F + gentleBreath * 0.35F);
            this.rightLeg.yRot = Mth.lerp(mountBlend, this.rightLeg.yRot, 0.0F);
            this.rightLeg.zRot = Mth.lerp(mountBlend, this.rightLeg.zRot, +0.05F);
            this.leftLeg.xRot = Mth.lerp(mountBlend, this.leftLeg.xRot, +0.14F - gentleBreath * 0.35F);
            this.leftLeg.yRot = Mth.lerp(mountBlend, this.leftLeg.yRot, 0.0F);
            this.leftLeg.zRot = Mth.lerp(mountBlend, this.leftLeg.zRot, -0.05F);

            // BOTH arms symmetrically clasped behind the small of the lower back (`hai tay chắp sau lưng`)
            // paired with Katana-style 2-segment bent elbows (`FrostSwordBentArmRig`):
            //   Upper arms slope gently down-and-back (`xRot = +0.34F`, slightly flared outward `zRot = ±0.16F` to clear ribs)
            //   while the 6px forearms fold cleanly inward (`elbX = +0.36F`, `elbZ = ∓0.92F`) so wrists meet at the spine
            //   at `X = ±2.0, Y = 8.9, Z = +4.45` (+2.45px clear behind torso back, ZERO clipping!).
            float backPitch = +0.34F + 0.06F * boostBlend + gentleBreath * 0.40F;
            this.rightArm.xRot = Mth.lerp(mountBlend, this.rightArm.xRot, backPitch);
            this.rightArm.yRot = Mth.lerp(mountBlend, this.rightArm.yRot, 0.0F);
            this.rightArm.zRot = Mth.lerp(mountBlend, this.rightArm.zRot, +0.16F);

            this.leftArm.xRot = Mth.lerp(mountBlend, this.leftArm.xRot, backPitch);
            this.leftArm.yRot = Mth.lerp(mountBlend, this.leftArm.yRot, 0.0F);
            this.leftArm.zRot = Mth.lerp(mountBlend, this.leftArm.zRot, -0.16F);
        }

        // 2. TELEKINETIC FLYING SLASH SWORD-SEAL HAND COMMAND (weighted 16-tick sweep + crisp poise hold!)
        if (comboBlend > 0.01F && ultBlend < 0.25F) {
            float p = Mth.clamp(1.0F - ((vis.comboAnimTicks - pt) / 16.0F), 0.0F, 1.0F);
            float sweep = SmoothAnimMath.easeInOutCubic(Mth.clamp(p / 0.72F, 0.0F, 1.0F));
            float rx, ry, rz;
            if (vis.comboStep == 1) {
                // Deliberate left -> right command sweep across chest
                rx = -1.02F;
                ry = Mth.lerp(sweep, +0.68F, -0.74F);
                rz = -0.16F;
            } else if (vis.comboStep == 2) {
                // Crisp diagonal downward reverse command sweep
                rx = Mth.lerp(sweep, -1.78F, -0.56F);
                ry = Mth.lerp(sweep, -0.48F, +0.52F);
                rz = +0.20F;
            } else {
                // Hit 3: Weighted coil -> sharp forward piercing sword-finger thrust!
                float coil = SmoothAnimMath.easeInOutCubic(Mth.clamp(p / 0.30F, 0.0F, 1.0F));
                float lunge = SmoothAnimMath.easeInOutCubic(Mth.clamp((p - 0.30F) / 0.45F, 0.0F, 1.0F));
                rx = Mth.lerp(lunge, Mth.lerp(coil, -1.15F, -1.68F), -1.42F);
                ry = 0.0F;
                rz = 0.04F;
            }
            this.rightArm.xRot = Mth.lerp(comboBlend, this.rightArm.xRot, rx);
            this.rightArm.yRot = Mth.lerp(comboBlend, this.rightArm.yRot, ry);
            this.rightArm.zRot = Mth.lerp(comboBlend, this.rightArm.zRot, rz);
        }

        // 3. MYRIAD SWORDS RETURN — IMMORTAL ONE-HAND COMMAND POSE:
        //    - Left arm stays serenely tucked behind the lower back (`vắt sau lưng`) throughout the entire ultimate!
        //    - Right arm raises high skyward (`0..23`) -> whips sharply downward (`vẩy xuống`, `23..31+`) commanding the blades!
        if (ultBlend > 0.01F) {
            float ut = vis.ultPhaseTicks + pt;

            // Graceful Xianxia aerial hover legs (front knee lifted slightly, back leg poised!)
            if (mountBlend < 0.5F) {
                this.rightLeg.xRot = Mth.lerp(ultBlend, this.rightLeg.xRot, -0.34F + gentleBreath * 0.4F);
                this.rightLeg.zRot = Mth.lerp(ultBlend, this.rightLeg.zRot, +0.06F);
                this.leftLeg.xRot = Mth.lerp(ultBlend, this.leftLeg.xRot, +0.18F - gentleBreath * 0.4F);
                this.leftLeg.zRot = Mth.lerp(ultBlend, this.leftLeg.zRot, -0.05F);
            }

            // Left arm: gracefully tucked behind the small of the back (`1 tay vắt sau lưng`, ZERO clipping!)
            float lX = +0.34F + gentleBreath * 0.35F;
            float lY = 0.0F;
            float lZ = -0.16F;

            // Right arm: raises gracefully overhead (`0..22`), holds skyward poise (`22..84`),
            // then executes a crisp, weighted 10-tick downward whip-flick (`vẩy xuống`, `84..94`) so every frame reads sharp!
            float rX, rY, rZ;
            if (ut < 84.0F) {
                float raise = SmoothAnimMath.easeInOutCubic(Mth.clamp(ut / 22.0F, 0.0F, 1.0F));
                rX = Mth.lerp(raise, -1.10F, -2.92F) + gentleBreath * 0.45F;
                rY = Mth.lerp(raise, +0.22F, +0.08F);
                rZ = Mth.lerp(raise, -0.08F, +0.12F);
            } else if (ut < 98.0F) {
                float flick = SmoothAnimMath.easeInOutCubic(Mth.clamp((ut - 84.0F) / 10.0F, 0.0F, 1.0F));
                rX = Mth.lerp(flick, -2.92F, -0.48F);
                rY = Mth.lerp(flick, +0.08F, +0.16F);
                rZ = Mth.lerp(flick, +0.12F, -0.10F);
            } else {
                float settle = SmoothAnimMath.easeInOutCubic(Mth.clamp((ut - 98.0F) / 10.0F, 0.0F, 1.0F));
                rX = Mth.lerp(settle, -0.48F, -0.78F) + gentleBreath * 0.45F;
                rY = Mth.lerp(settle, +0.16F, +0.12F);
                rZ = Mth.lerp(settle, -0.10F, -0.04F);
            }
            this.rightArm.xRot = Mth.lerp(ultBlend, this.rightArm.xRot, rX);
            this.rightArm.yRot = Mth.lerp(ultBlend, this.rightArm.yRot, rY);
            this.rightArm.zRot = Mth.lerp(ultBlend, this.rightArm.zRot, rZ);
            this.leftArm.xRot = Mth.lerp(ultBlend, this.leftArm.xRot, lX);
            this.leftArm.yRot = Mth.lerp(ultBlend, this.leftArm.yRot, lY);
            this.leftArm.zRot = Mth.lerp(ultBlend, this.leftArm.zRot, lZ);
        }

        // Sync outer PlayerModel skin layers (hat, jacket, sleeves, pants) cleanly in 1:1 lockstep!
        this.hat.copyFrom(this.head);
        if ((Object) this instanceof PlayerModel<?> pm) {
            pm.jacket.copyFrom(this.body);
            pm.rightSleeve.copyFrom(this.rightArm);
            pm.leftSleeve.copyFrom(this.leftArm);
            pm.rightPants.copyFrom(this.rightLeg);
            pm.leftPants.copyFrom(this.leftLeg);
        }
    }
}
