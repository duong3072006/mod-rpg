package com.abyssalrpg.client.mixin.frostsword;

import com.abyssalrpg.client.anim.TogetsuBentArmRig;
import com.abyssalrpg.client.weapon.cultivation.frostsword.FrostSwordBentArmRig;
import com.abyssalrpg.client.weapon.cultivation.frostsword.FrostSwordBentArmRig.BentArms;
import com.abyssalrpg.client.weapon.cultivation.frostsword.FrostSwordBentArmRig.ElbowPose;
import com.abyssalrpg.client.weapon.cultivation.frostsword.FrostSwordClientState;
import com.google.common.collect.ImmutableList;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Isolated Katana-style 2-Segment Articulated Bent-Elbow PlayerModel Mixin for **Băng Hồn Cổ Kiếm**.
 * - Activates ONLY during Frost Sword riding (`hai tay chắp sau lưng`), Telekinetic Slash, or Vạn Kiếm Quy Tông.
 * - Never interferes with Katana, Togetsu, Kirito, Excalibur, Sea Trident, or Dual Knife rigs!
 */
@Mixin(PlayerModel.class)
public abstract class FrostSwordPlayerModelMixin<T extends LivingEntity> extends HumanoidModel<T> {
    @Shadow @Final public ModelPart leftSleeve;
    @Shadow @Final public ModelPart rightSleeve;

    @Unique private BentArms abyssalrpg$fsBentArms;
    @Unique private ImmutableList<ModelPart> abyssalrpg$fsCachedBodyParts;
    @Unique private final ElbowPose abyssalrpg$fsElbowScratch = new ElbowPose();
    @Unique private boolean abyssalrpg$fsBentActive;
    @Unique private boolean abyssalrpg$fsHidVanillaArms;
    @Unique private boolean abyssalrpg$fsSavedRightArmVis;
    @Unique private boolean abyssalrpg$fsSavedLeftArmVis;
    @Unique private boolean abyssalrpg$fsSavedRightSleeveVis;
    @Unique private boolean abyssalrpg$fsSavedLeftSleeveVis;
    @Unique private float abyssalrpg$fsRElbX, abyssalrpg$fsRElbY, abyssalrpg$fsRElbZ;
    @Unique private float abyssalrpg$fsLElbX, abyssalrpg$fsLElbY, abyssalrpg$fsLElbZ;

    protected FrostSwordPlayerModelMixin(ModelPart root) {
        super(root);
    }

    @Inject(method = "<init>(Lnet/minecraft/client/model/geom/ModelPart;Z)V", at = @At("TAIL"))
    private void abyssalrpg$initFrostSwordBentArms(ModelPart root, boolean slim, CallbackInfo ci) {
        this.abyssalrpg$fsBentArms = FrostSwordBentArmRig.createBentArms(slim);
    }

    @ModifyReturnValue(method = "bodyParts", at = @At("RETURN"))
    private Iterable<ModelPart> abyssalrpg$appendFrostSwordBentArms(Iterable<ModelPart> original) {
        if (this.abyssalrpg$fsBentArms == null) {
            return original;
        }
        if (this.abyssalrpg$fsCachedBodyParts == null) {
            ImmutableList.Builder<ModelPart> builder = ImmutableList.builder();
            builder.addAll(original);
            builder.addAll(this.abyssalrpg$fsBentArms.allParts());
            this.abyssalrpg$fsCachedBodyParts = builder.build();
        }
        return this.abyssalrpg$fsCachedBodyParts;
    }

    @Inject(method = "setAllVisible(Z)V", at = @At("TAIL"))
    private void abyssalrpg$resetFrostSwordBentArmsOnVis(boolean visible, CallbackInfo ci) {
        this.abyssalrpg$fsBentActive = false;
        this.abyssalrpg$fsHidVanillaArms = false;
        if (this.abyssalrpg$fsBentArms != null) {
            this.abyssalrpg$fsBentArms.setVisible(false);
        }
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void abyssalrpg$applyFrostSwordBentElbows(T entity, float limbSwing, float limbSwingAmount,
                                                      float ageInTicks, float netHeadYaw, float headPitch,
                                                      CallbackInfo ci) {
        if (this.abyssalrpg$fsHidVanillaArms) {
            this.rightArm.visible = this.abyssalrpg$fsSavedRightArmVis;
            this.leftArm.visible = this.abyssalrpg$fsSavedLeftArmVis;
            this.rightSleeve.visible = this.abyssalrpg$fsSavedRightSleeveVis;
            this.leftSleeve.visible = this.abyssalrpg$fsSavedLeftSleeveVis;
            this.abyssalrpg$fsHidVanillaArms = false;
        }
        this.abyssalrpg$fsBentActive = false;
        if (this.abyssalrpg$fsBentArms != null) {
            this.abyssalrpg$fsBentArms.setVisible(false);
        }

        if (FrostSwordClientState.isRenderingFirstPersonHand() || TogetsuBentArmRig.isRenderingFirstPersonHand()) {
            return;
        }
        if (!(entity instanceof Player player) || this.abyssalrpg$fsBentArms == null) {
            return;
        }
        // Yield politely if another weapon's articulated arm rig already took ownership of the arms
        if (!this.rightArm.visible && !this.leftArm.visible) {
            return;
        }
        if (!FrostSwordBentArmRig.evaluateElbowPose(player, this.abyssalrpg$fsElbowScratch)) {
            return;
        }

        this.abyssalrpg$fsRElbX = this.abyssalrpg$fsElbowScratch.rightElbX;
        this.abyssalrpg$fsRElbY = this.abyssalrpg$fsElbowScratch.rightElbY;
        this.abyssalrpg$fsRElbZ = this.abyssalrpg$fsElbowScratch.rightElbZ;
        this.abyssalrpg$fsLElbX = this.abyssalrpg$fsElbowScratch.leftElbX;
        this.abyssalrpg$fsLElbY = this.abyssalrpg$fsElbowScratch.leftElbY;
        this.abyssalrpg$fsLElbZ = this.abyssalrpg$fsElbowScratch.leftElbZ;

        this.abyssalrpg$fsSavedRightArmVis = this.rightArm.visible;
        this.abyssalrpg$fsSavedLeftArmVis = this.leftArm.visible;
        this.abyssalrpg$fsSavedRightSleeveVis = this.rightSleeve.visible;
        this.abyssalrpg$fsSavedLeftSleeveVis = this.leftSleeve.visible;

        this.abyssalrpg$fsBentArms.syncFrom(
                this.rightArm, this.leftArm,
                this.abyssalrpg$fsSavedRightArmVis, this.abyssalrpg$fsSavedLeftArmVis,
                this.abyssalrpg$fsSavedRightSleeveVis, this.abyssalrpg$fsSavedLeftSleeveVis,
                this.abyssalrpg$fsRElbX, this.abyssalrpg$fsRElbY, this.abyssalrpg$fsRElbZ,
                this.abyssalrpg$fsLElbX, this.abyssalrpg$fsLElbY, this.abyssalrpg$fsLElbZ
        );
        this.rightArm.visible = false;
        this.leftArm.visible = false;
        this.rightSleeve.visible = false;
        this.leftSleeve.visible = false;
        this.abyssalrpg$fsHidVanillaArms = true;
        this.abyssalrpg$fsBentActive = true;
    }

    @Inject(method = "translateToHand(Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V", at = @At("TAIL"))
    private void abyssalrpg$applyFrostSwordElbowToHand(HumanoidArm side, PoseStack poseStack, CallbackInfo ci) {
        if (!this.abyssalrpg$fsBentActive) {
            return;
        }
        boolean left = (side == HumanoidArm.LEFT);
        float ex = left ? this.abyssalrpg$fsLElbX : this.abyssalrpg$fsRElbX;
        float ey = left ? this.abyssalrpg$fsLElbY : this.abyssalrpg$fsRElbY;
        float ez = left ? this.abyssalrpg$fsLElbZ : this.abyssalrpg$fsRElbZ;

        poseStack.translate(0.0F, 4.0F / 16.0F, 0.0F);
        if (ez != 0.0F) {
            poseStack.mulPose(Axis.ZP.rotation(ez));
        }
        if (ey != 0.0F) {
            poseStack.mulPose(Axis.YP.rotation(ey));
        }
        if (ex != 0.0F) {
            poseStack.mulPose(Axis.XP.rotation(ex));
        }
        poseStack.translate(0.0F, -4.0F / 16.0F, 0.0F);
    }
}
