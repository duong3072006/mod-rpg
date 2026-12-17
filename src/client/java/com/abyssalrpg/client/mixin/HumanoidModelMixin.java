package com.abyssalrpg.client.mixin;

import com.abyssalrpg.client.anim.CrimsonPolearmAnimManager;
import com.abyssalrpg.client.anim.DualBladeAnimManager;
import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.client.anim.ExcaliburAnimManager;
import com.abyssalrpg.client.anim.KatanaAnimManager;
import com.abyssalrpg.client.anim.MuramasaAnimManager;
import com.abyssalrpg.client.anim.TogetsuAnimManager;
import com.abyssalrpg.client.anim.TogetsuBentArmRig;
import com.abyssalrpg.client.anim.abyssal.AbyssalMixinBridge;
import com.abyssalrpg.client.anim.bluerose.BlueRoseMixinBridge;
import com.abyssalrpg.client.anim.nightsky.NightSkyMixinBridge;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Full-Body Bone Rig Mixin (`HumanoidModel.setupAnim` — v2 triệt tiêu hoàn toàn
 * xung đột vanilla):
 * 1. Tại `@At("HEAD")`:
 * - Reset sạch mọi góc xoay dư trên `body` & `legs.zRot` cho Player -> 0 kẹt
 * dáng khi đổi item hotbar.
 * - Khi đang trong animation chém Dual Blade: TẮT HOÀN TOÀN `attackTime` mặc
 * định của vanilla (lưu tạm và đặt = 0.0F)
 * để cú vẩy tay mặc định của vanilla KHÔNG triệt tiêu hay giật chéo với rig 5
 * nhịp toàn thân!
 * 2. Tại `@At("TAIL")`:
 * - Khôi phục `attackTime` gốc để không ảnh hưởng bước sau.
 * - Khi đang tấn công (`pose.isAttacking`): **GÁN TUYỆT ĐỐI** góc xoay cho
 * `body`, `rightArm`, `leftArm` (không `+=` lên vanilla!)
 * và độ ưu tiên cao cho `rightLeg`, `leftLeg`.
 * - Sao chép tường minh sang TOÀN BỘ lớp ngoài `PlayerModel` (`hat`, `jacket`,
 * `leftSleeve`, `rightSleeve`, `leftPants`, `rightPants`)
 * -> `HumanoidArmorLayer.renderArmorPiece` gọi `copyPropertiesTo(armorModel)`
 * ngay sau đó nên giáp & skin bám liền khối 100%!
 */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin<T extends LivingEntity> {
    @Shadow
    @Final
    public ModelPart head;

    @Shadow
    @Final
    public ModelPart hat;

    @Shadow
    @Final
    public ModelPart body;

    @Shadow
    @Final
    public ModelPart rightArm;

    @Shadow
    @Final
    public ModelPart leftArm;

    @Shadow
    @Final
    public ModelPart rightLeg;

    @Shadow
    @Final
    public ModelPart leftLeg;

    @Shadow
    public boolean crouching;

    @Shadow
    public HumanoidModel.ArmPose rightArmPose;

    @Shadow
    public HumanoidModel.ArmPose leftArmPose;

    @Unique
    private float abyssalrpg$savedAttackTime;

    @Unique
    private boolean abyssalrpg$suppressedVanillaSwing;

    @Unique
    private boolean abyssalrpg$suppressedVanillaSpearPose;

    @Unique
    private HumanoidModel.ArmPose abyssalrpg$savedRightArmPose;

    @Unique
    private HumanoidModel.ArmPose abyssalrpg$savedLeftArmPose;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
    private void abyssalrpg$prepareDualBladeRigBeforeVanilla(T entity, float limbSwing, float limbSwingAmount,
            float ageInTicks, float netHeadYaw, float headPitch,
            CallbackInfo ci) {
        this.abyssalrpg$suppressedVanillaSwing = false;
        this.abyssalrpg$suppressedVanillaSpearPose = false;
        if (entity instanceof Player player) {
            this.body.x = 0.0F;
            this.body.y = 0.0F;
            this.body.z = 0.0F;
            this.body.xRot = 0.0F;
            this.body.yRot = 0.0F;
            this.body.zRot = 0.0F;
            this.head.x = 0.0F;
            this.head.y = 0.0F;
            this.head.z = 0.0F;
            this.head.zRot = 0.0F;
            this.rightArm.x = -5.0F;
            this.rightArm.z = 0.0F;
            this.leftArm.x = 5.0F;
            this.leftArm.z = 0.0F;
            this.rightLeg.x = -1.9F;
            this.rightLeg.zRot = 0.0F;
            this.leftLeg.x = 1.9F;
            this.leftLeg.zRot = 0.0F;

            // Chặn đè hoàn toàn dáng giơ tay ném đinh ba mặc định (`UseAnim.SPEAR` /
            // `ArmPose.THROW_SPEAR`) TRƯỚC vanilla setupAnim!
            if (AbyssalMixinBridge.shouldSuppressVanillaSpearPose(player)) {
                this.abyssalrpg$savedRightArmPose = this.rightArmPose;
                this.abyssalrpg$savedLeftArmPose = this.leftArmPose;
                this.rightArmPose = HumanoidModel.ArmPose.EMPTY;
                if (AbyssalMixinBridge.shouldMirrorLanternOffhand(player)
                        || AbyssalMixinBridge.shouldHideOffhandItem(player)) {
                    this.leftArmPose = HumanoidModel.ArmPose.EMPTY;
                }
                this.abyssalrpg$suppressedVanillaSpearPose = true;
            }

            // Tắt hoàn toàn độ vẩy tay mặc định của vanilla (attackTime /
            // setupAttackAnimation) mọi lúc khi cầm vũ khí custom!
            if (DualBladeAnimManager.isDualBladeAttacking(player)
                    || TogetsuAnimManager.isHoldingTogetsuReady(player)
                    || ExcaliburAnimManager.isHoldingExcalibur(player)
                    || KatanaAnimManager.isHoldingKatana(player)
                    || AbyssalMixinBridge.isHoldingAbyssal(player)
                    || MuramasaAnimManager.isHoldingMuramasa(player)
                    || CrimsonPolearmAnimManager.isHoldingCrimsonPolearm(player)
                    || NightSkyMixinBridge.isHoldingNightSky(player)
                    || BlueRoseMixinBridge.isHoldingBlueRose(player)) {
                HumanoidModel<?> self = (HumanoidModel<?>) (Object) this;
                this.abyssalrpg$savedAttackTime = self.attackTime;
                self.attackTime = 0.0F;
                this.abyssalrpg$suppressedVanillaSwing = true;
            }
        }
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void abyssalrpg$applyFullBodyDualBladeRig(T entity, float limbSwing, float limbSwingAmount,
            float ageInTicks, float netHeadYaw, float headPitch,
            CallbackInfo ci) {
        if (this.abyssalrpg$suppressedVanillaSpearPose) {
            this.rightArmPose = this.abyssalrpg$savedRightArmPose;
            this.leftArmPose = this.abyssalrpg$savedLeftArmPose;
            this.abyssalrpg$suppressedVanillaSpearPose = false;
        }
        if (this.abyssalrpg$suppressedVanillaSwing) {
            HumanoidModel<?> self = (HumanoidModel<?>) (Object) this;
            self.attackTime = this.abyssalrpg$savedAttackTime;
            this.abyssalrpg$suppressedVanillaSwing = false;
        }
        if (TogetsuBentArmRig.isRenderingFirstPersonHand()) {
            return;
        }
        if (!(entity instanceof Player player)) {
            return;
        }
        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        // Ưu tiên tuyệt đối vũ khí ĐANG CẦM trên tay phải -> chuyển giữa các vũ khí
        // hotbar tức thì, 0 lọt dáng cũ!
        ItemStack heldMain = player.getMainHandItem();
        boolean isExcaliburPose = false;
        boolean isKiritoWeapon = heldMain.is(ModItems.NIGHT_SKY_BLADE) || heldMain.is(ModItems.BLUE_ROSE_SWORD);
        FullBodyPose pose = null;
        if (heldMain.is(ModItems.BLUE_ROSE_SWORD)) {
            pose = BlueRoseMixinBridge.evaluateFullBodyPose(player, partialTick, limbSwing, limbSwingAmount, ageInTicks);
            isExcaliburPose = (pose != null);
        } else if (heldMain.is(ModItems.NIGHT_SKY_BLADE)) {
            pose = NightSkyMixinBridge.evaluateFullBodyPose(player, partialTick, limbSwing, limbSwingAmount, ageInTicks);
            isExcaliburPose = (pose != null);
        } else if (heldMain.is(ModItems.MURAMASA)) {
            pose = MuramasaAnimManager.evaluatePose(player, partialTick, limbSwingAmount, ageInTicks);
        } else if (heldMain.is(ModItems.CRIMSON_POLEARM)) {
            pose = CrimsonPolearmAnimManager.evaluatePose(player, partialTick, limbSwingAmount, ageInTicks);
        } else if (heldMain.is(ModItems.SEA_TRIDENT)) {
            pose = AbyssalMixinBridge.applyPlayerPose(player, partialTick, limbSwingAmount, ageInTicks);
        } else if (heldMain.is(ModItems.EXCALIBUR)) {
            pose = ExcaliburAnimManager.evaluatePose(player, partialTick, limbSwingAmount, ageInTicks);
            isExcaliburPose = (pose != null);
        } else if (heldMain.is(ModItems.KATANA)) {
            pose = KatanaAnimManager.evaluatePose(player, partialTick, limbSwingAmount, ageInTicks);
        } else if (heldMain.is(ModItems.TOGETSU)) {
            pose = TogetsuAnimManager.evaluatePose(player, partialTick, limbSwingAmount, ageInTicks);
        } else if (heldMain.is(ModItems.DUAL_KNIFE)) {
            pose = DualBladeAnimManager.evaluatePose(player, partialTick, limbSwingAmount, ageInTicks);
        }
        if (pose == null) {
            pose = DualBladeAnimManager.evaluatePose(player, partialTick, limbSwingAmount, ageInTicks);
        }
        if (pose == null) {
            pose = TogetsuAnimManager.evaluatePose(player, partialTick, limbSwingAmount, ageInTicks);
        }
        if (pose == null) {
            pose = ExcaliburAnimManager.evaluatePose(player, partialTick, limbSwingAmount, ageInTicks);
            isExcaliburPose = (pose != null);
        }
        if (pose == null) {
            pose = KatanaAnimManager.evaluatePose(player, partialTick, limbSwingAmount, ageInTicks);
        }
        if (pose == null) {
            pose = AbyssalMixinBridge.applyPlayerPose(player, partialTick, limbSwingAmount, ageInTicks);
        }
        if (pose == null) {
            pose = MuramasaAnimManager.evaluatePose(player, partialTick, limbSwingAmount, ageInTicks);
        }
        if (pose == null) {
            pose = CrimsonPolearmAnimManager.evaluatePose(player, partialTick, limbSwingAmount, ageInTicks);
        }
        if (pose == null) {
            pose = NightSkyMixinBridge.evaluateFullBodyPose(player, partialTick, limbSwingAmount, ageInTicks);
            isExcaliburPose = (pose != null);
        }
        if (pose == null) {
            pose = BlueRoseMixinBridge.evaluateFullBodyPose(player, partialTick, limbSwingAmount, ageInTicks);
            isExcaliburPose = (pose != null);
        }
        if (pose == null && NightSkyMixinBridge.isOffhandOnlyKiritoSword(player)) {
            pose = NightSkyMixinBridge.evaluateOffhandOnlyPose(player, partialTick, limbSwingAmount, ageInTicks);
            isExcaliburPose = (pose != null);
        }
        if (pose == null) {
            pose = NightSkyMixinBridge.evaluateUnarmedBackSheathedPose(player, partialTick, limbSwingAmount, ageInTicks);
            isExcaliburPose = (pose != null);
        }
        if (pose == null) {
            return;
        }
        // Khóa trục khuỷu 1 bậc tự do chuẩn giải phẫu (`elbowY = 0, elbowZ = 0, elbowX <= 0`)
        // cho Night-Sky Blade, Blue Rose Sword, Offhand Single-Wield, Unarmed Back-Sheathed Kirito, Togetsu, Dual Blade, Sea Trident & Lưỡi Hái Xích Nguyệt!
        boolean lockScythe1Dof = heldMain.is(ModItems.CRIMSON_POLEARM)
                && com.abyssalrpg.item.CrimsonPolearmItem.isScytheForm(heldMain);
        boolean lockAbyssal1Dof = heldMain.is(ModItems.SEA_TRIDENT);
        boolean lockKirito1Dof = heldMain.is(ModItems.NIGHT_SKY_BLADE) || heldMain.is(ModItems.BLUE_ROSE_SWORD)
                || pose == NightSkyMixinBridge.getLastOffhandOnlyPose(player.getId())
                || pose == NightSkyMixinBridge.getLastUnarmedPose(player.getId());
        if (lockScythe1Dof || lockAbyssal1Dof || lockKirito1Dof || (!heldMain.is(ModItems.EXCALIBUR)
                && !heldMain.is(ModItems.KATANA) && !heldMain.is(ModItems.MURAMASA)
                && !heldMain.is(ModItems.CRIMSON_POLEARM))) {
            pose.rightElbowY = 0.0F;
            pose.rightElbowZ = 0.0F;
            pose.leftElbowY = 0.0F;
            pose.leftElbowZ = 0.0F;
            if (lockScythe1Dof || lockAbyssal1Dof || lockKirito1Dof) {
                pose.rightElbowX = Math.min(0.0F, pose.rightElbowX);
                pose.leftElbowX = Math.min(0.0F, pose.leftElbowX);
            }
        }
        if (pose.preserveVanillaLeftArm) {
            pose.leftElbowX = 0.0F;
            pose.leftElbowY = 0.0F;
            pose.leftElbowZ = 0.0F;
        }
        if (pose.preserveVanillaRightArm) {
            pose.rightElbowX = 0.0F;
            pose.rightElbowY = 0.0F;
            pose.rightElbowZ = 0.0F;
        }

        // 1. Thân (body): Bảo toàn độ cúi Shift (`crouching`) của vanilla để thân không
        // bị dựng thẳng tách khỏi cặp chân lùi sau (+4px)!
        float vanillaBodyX = this.body.xRot;
        if (this.crouching) {
            this.body.xRot = pose.isAttacking
                    ? Mth.clamp(vanillaBodyX * 0.70F + pose.bodyX * 0.65F, 0.20F, 0.85F)
                    : (vanillaBodyX + pose.bodyX * 0.35F);
            this.body.yRot = pose.bodyY;
            this.body.zRot = pose.bodyZ;
        } else if (pose.isAttacking || pose.overrideVanilla) {
            this.body.xRot = pose.bodyX;
            this.body.yRot = pose.bodyY;
            this.body.zRot = pose.bodyZ;
        } else {
            this.body.xRot += pose.bodyX;
            this.body.yRot += pose.bodyY;
            this.body.zRot += pose.bodyZ;
        }

        // Bù trục xoay thắt lưng (Waist / Lumbar Pivot tại Y = 12px) cho MỌI vũ khí
        // custom & ngồi Shift:
        // - Khi đứng/nghiêng/xoay thân: neo quanh cột sống thắt lưng `(0, 12, lumbarZ)`
        // để phần lưng dưới & hông đít
        // không bao giờ bị vểnh lùi ra sau hay tách bậc khỏi 2 đùi!
        // - `body`, `head`, `rightArm`, `leftArm` dịch chuyển cứng đồng bộ `(waistDx,
        // waistDy, waistDz)` -> giữ 100% khớp vai & tay cầm vũ khí!
        float waistDx = 0.0F;
        float waistDy = 0.0F;
        float waistDz = 0.0F;
        float bx = this.body.xRot;
        float by = this.body.yRot;
        float bz = this.body.zRot;
        boolean hasBodyRot = Math.abs(bx) > 1e-4F || Math.abs(by) > 1e-4F || Math.abs(bz) > 1e-4F;
        float waistWeight = Mth.clamp(1.0F - pose.manualBodyOffsetWeight, 0.0F, 1.0F);
        boolean applyWaistPivot = (isExcaliburPose || this.crouching || hasBodyRot) && waistWeight > 1e-4F;
        if (applyWaistPivot) {
            if (isExcaliburPose || this.crouching) {
                float targetY = 12.0F * Mth.cos(vanillaBodyX);
                float targetZ = 12.0F * Mth.sin(vanillaBodyX);
                float y1 = 12.0F * Mth.cos(bx);
                float z1 = 12.0F * Mth.sin(bx);
                float x2 = z1 * Mth.sin(by);
                float z2 = z1 * Mth.cos(by);
                float x3 = x2 * Mth.cos(bz) - y1 * Mth.sin(bz);
                float y3 = x2 * Mth.sin(bz) + y1 * Mth.cos(bz);
                waistDx = -x3 * waistWeight;
                waistDy = (targetY - y3) * waistWeight;
                waistDz = (targetZ - z2) * waistWeight;
            } else {
                float lumbarZ = bx > 0.0F ? Mth.clamp(Mth.sin(bx) * 4.4F, 0.0F, 1.15F) : 0.0F;
                float cosX = Mth.cos(bx);
                float sinX = Mth.sin(bx);
                float y1 = 12.0F * cosX - lumbarZ * sinX;
                float z1 = 12.0F * sinX + lumbarZ * cosX;
                float cosY = Mth.cos(by);
                float sinY = Mth.sin(by);
                float x2 = z1 * sinY;
                float z2 = z1 * cosY;
                float cosZ = Mth.cos(bz);
                float sinZ = Mth.sin(bz);
                float x3 = x2 * cosZ - y1 * sinZ;
                float y3 = x2 * sinZ + y1 * cosZ;
                waistDx = -x3 * waistWeight;
                waistDy = (12.0F - y3) * waistWeight;
                waistDz = (lumbarZ - z2) * waistWeight;
            }
            this.body.x += waistDx;
            this.body.y += waistDy;
            this.body.z += waistDz;
        }
        this.body.y += pose.bodyPosY;

        // 2. Đầu: khóa thẳng đứng nhìn thẳng mục tiêu khi tấn công (Head Pitch ~ 0°,
        // không bao giờ cúi cắm xuống cỏ!)
        if (pose.isAttacking) {
            this.head.xRot = Mth.clamp(headPitch * Mth.DEG_TO_RAD * 0.45F + pose.headAddX, -0.65F, 0.22F);
            this.head.yRot = Mth.clamp(netHeadYaw * Mth.DEG_TO_RAD + pose.headAddY, -1.25F, 1.25F);
        } else {
            this.head.xRot = Mth.clamp(this.head.xRot + pose.headAddX, -1.25F, 1.25F);
            this.head.yRot = Mth.clamp(this.head.yRot + pose.headAddY, -1.35F, 1.35F);
        }
        // Kirito Torso-Head Counter-Rotation: giữ ánh mắt khóa thẳng vào mục tiêu
        // (0.90F khi xoay vặn thân nhanh ±0.42F trong Starburst Stream / The Eclipse, 0.85F khi đánh thường!)
        if (isKiritoWeapon && Math.abs(this.body.yRot) > 1e-4F) {
            boolean isDualFlurry = false;
            if (heldMain.is(ModItems.NIGHT_SKY_BLADE)) {
                var act = NightSkyMixinBridge.getActiveAction(player, partialTick);
                isDualFlurry = (act != null && act.isDualSkill());
            } else if (heldMain.is(ModItems.BLUE_ROSE_SWORD)) {
                var act = BlueRoseMixinBridge.getActiveAction(player, partialTick);
                isDualFlurry = (act != null && act.isDualSkill());
            }
            float counterFactor = !pose.isAttacking ? 1.0F : (isDualFlurry ? 0.90F : 0.85F);
            float torsoLinkedHeadY = this.head.yRot + this.body.yRot;
            this.head.yRot = Mth.clamp(torsoLinkedHeadY - this.body.yRot * counterFactor, -1.25F, 1.25F);
        }
        this.head.zRot = pose.headAddZ;
        if (applyWaistPivot) {
            this.head.x += waistDx;
            this.head.y += waistDy;
            this.head.z += waistDz;
        }
        this.head.y += pose.headPosY;
        this.head.z += pose.headPosZ;
        this.hat.copyFrom(this.head);

        // 3. Cả 2 tay: GÁN TUYỆT ĐỐI ở ưu tiên cao nhất (OVERRIDE) khi đang chém, giữ
        // đỡ hoặc stance ổn định -> tắt 100% Vanilla Arm Bobbing!
        // Nếu `pose.preserveVanillaLeftArm` bật (tay phụ cầm khiên/đuốc/vật phẩm
        // thường): giữ nguyên góc tay trái vanilla!
        boolean applyRightArm = !pose.preserveVanillaRightArm;
        boolean applyLeftArm = !pose.preserveVanillaLeftArm;
        if (pose.isAttacking || pose.overrideVanilla || pose.armWeight >= 0.999F) {
            if (applyRightArm) {
                this.rightArm.xRot = pose.rightArmX;
                this.rightArm.yRot = pose.rightArmY;
                this.rightArm.zRot = pose.rightArmZ;
            }

            if (applyLeftArm) {
                this.leftArm.xRot = pose.leftArmX;
                this.leftArm.yRot = pose.leftArmY;
                this.leftArm.zRot = pose.leftArmZ;
            }
        } else {
            float aw = pose.armWeight;
            if (aw >= 0.99F) {
                if (applyRightArm) {
                    this.rightArm.xRot = pose.rightArmX;
                    this.rightArm.yRot = pose.rightArmY;
                    this.rightArm.zRot = pose.rightArmZ;
                }

                if (applyLeftArm) {
                    this.leftArm.xRot = pose.leftArmX;
                    this.leftArm.yRot = pose.leftArmY;
                    this.leftArm.zRot = pose.leftArmZ;
                }
            } else if (aw > 0.001F) {
                if (applyRightArm) {
                    this.rightArm.xRot = Mth.lerp(aw, this.rightArm.xRot, pose.rightArmX);
                    this.rightArm.yRot = Mth.lerp(aw, this.rightArm.yRot, pose.rightArmY);
                    this.rightArm.zRot = Mth.lerp(aw, this.rightArm.zRot, pose.rightArmZ);
                }

                if (applyLeftArm) {
                    this.leftArm.xRot = Mth.lerp(aw, this.leftArm.xRot, pose.leftArmX);
                    this.leftArm.yRot = Mth.lerp(aw, this.leftArm.yRot, pose.leftArmY);
                    this.leftArm.zRot = Mth.lerp(aw, this.leftArm.zRot, pose.leftArmZ);
                }
            }
        }
        // Kirito Shoulder Pivot Sync: khi xoay thân body.yRot != 0, đồng bộ lại tọa độ bả vai (±5.0px)
        // theo Mth.cos(body.yRot) & Mth.sin(body.yRot) để 2 vai luôn gắn khít vào thân trên (0 trồi / 0 lún vào ngực!).
        float rShoulderSyncX = 0.0F, rShoulderSyncZ = 0.0F;
        float lShoulderSyncX = 0.0F, lShoulderSyncZ = 0.0F;
        if (isKiritoWeapon && Math.abs(this.body.yRot) > 1e-4F) {
            float cosBodyY = Mth.cos(this.body.yRot);
            float sinBodyY = Mth.sin(this.body.yRot);
            rShoulderSyncX = -5.0F * (cosBodyY - 1.0F);
            rShoulderSyncZ = +5.0F * sinBodyY;
            lShoulderSyncX = +5.0F * (cosBodyY - 1.0F);
            lShoulderSyncZ = -5.0F * sinBodyY;
        }
        this.rightArm.x += (applyRightArm ? pose.rightArmPosX : 0.0F) + waistDx + rShoulderSyncX;
        this.rightArm.y += (applyRightArm ? pose.rightArmPosY : 0.0F) + waistDy;
        this.rightArm.z += (applyRightArm ? pose.rightArmPosZ : 0.0F) + waistDz + rShoulderSyncZ;
        this.leftArm.x += (applyLeftArm ? pose.leftArmPosX : 0.0F) + waistDx + lShoulderSyncX;
        this.leftArm.y += (applyLeftArm ? pose.leftArmPosY : 0.0F) + waistDy;
        this.leftArm.z += (applyLeftArm ? pose.leftArmPosZ : 0.0F) + waistDz + lShoulderSyncZ;

        // 4. Cả 2 chân: khóa cứng chuẩn mặt đất khi giữ thế đỡ OVERRIDE đứng yên, hòa bước chạy mượt khi di chuyển
        if (pose.legSwingScale < 0.999F) {
            this.rightLeg.xRot *= pose.legSwingScale;
            this.leftLeg.xRot *= pose.legSwingScale;
        }
        float lw = pose.legWeight;
        if (lw >= 0.99F || (pose.overrideVanilla && lw >= 0.95F)) {
            this.rightLeg.xRot = pose.rightLegX;
            this.rightLeg.yRot = pose.rightLegY;
            this.rightLeg.zRot = pose.rightLegZ;

            this.leftLeg.xRot = pose.leftLegX;
            this.leftLeg.yRot = pose.leftLegY;
            this.leftLeg.zRot = pose.leftLegZ;
        } else if (lw > 0.001F) {
            this.rightLeg.xRot = Mth.lerp(lw, this.rightLeg.xRot, pose.rightLegX);
            this.rightLeg.yRot = Mth.lerp(lw, this.rightLeg.yRot, pose.rightLegY);
            this.rightLeg.zRot = Mth.lerp(lw, this.rightLeg.zRot, pose.rightLegZ);

            this.leftLeg.xRot = Mth.lerp(lw, this.leftLeg.xRot, pose.leftLegX);
            this.leftLeg.yRot = Mth.lerp(lw, this.leftLeg.yRot, pose.leftLegY);
            this.leftLeg.zRot = Mth.lerp(lw, this.leftLeg.zRot, pose.leftLegZ);
        }
        float legPosScale = (isExcaliburPose ? lw : 1.0F) * (this.crouching ? 0.35F : 1.0F);
        this.rightLeg.y += pose.rightLegPosY * legPosScale;
        this.rightLeg.z += pose.rightLegPosZ * legPosScale;
        this.leftLeg.y += pose.leftLegPosY * legPosScale;
        this.leftLeg.z += pose.leftLegPosZ * legPosScale;

        // 4b. Khớp nối hông-đùi liền mạch (Hip-Socket Tracking + Flush Tuck):
        // Khi thân nghiêng/vặn contrapposto, bám đúng 2 ổ hông (±1.9, 12, 0) của `body` và gài nhẹ đỉnh đùi vào mép đáy thân
        // để xóa 100% khe hở / mặt phẳng cắt ngang thô ở phần đít & hông trên cả skin lẫn giáp!
        if (!isExcaliburPose && !this.crouching && hasBodyRot && pose.manualBodyOffsetWeight < 0.001F
                && Math.abs(pose.rightLegPosZ) < 1e-4F && Math.abs(pose.leftLegPosZ) < 1e-4F) {
            float hipSeamW = Mth.clamp((Math.abs(bx) + Math.abs(by) * 0.85F + Math.abs(bz)) * 2.2F, 0.0F, 1.0F);
            if (hipSeamW > 1e-3F) {
                // Tâm đáy thân (0, 12, 0) sau bù cột sống thắt lưng (dùng đúng góc `by` thực
                // của thân -> không lệch khi vặn mạnh ±75°!)
                float cosX = Mth.cos(bx);
                float sinX = Mth.sin(bx);
                float cosZ = Mth.cos(bz);
                float sinZ = Mth.sin(bz);
                float hipY1 = 12.0F * cosX;
                float hipZ1 = 12.0F * sinX;
                float cX2 = hipZ1 * Mth.sin(by);
                float cZ2 = hipZ1 * Mth.cos(by);
                float waistCenterX = cX2 * cosZ - hipY1 * sinZ + waistDx;
                float waistCenterY = cX2 * sinZ + hipY1 * cosZ + waistDy;
                float waistCenterZ = cZ2 + waistDz;

                // Độ lệch 2 ổ hông (±1.9, 0, 0) quay theo hông kẹp ±31.5° (tránh 2 đùi cắt nhau
                // khi thân vặn 75° lúc chém!)
                float hipBy = Mth.clamp(by, -0.55F, 0.55F);
                float cosHipY = Mth.cos(hipBy);
                float sinHipY = Mth.sin(hipBy);
                float offX = 1.9F * cosHipY * cosZ;
                float offY = 1.9F * cosHipY * sinZ;
                float offZ = -1.9F * sinHipY;

                float rHx3 = waistCenterX - offX;
                float rHy3 = waistCenterY - offY;
                float rHz3 = waistCenterZ - offZ;

                float lHx3 = waistCenterX + offX;
                float lHy3 = waistCenterY + offY;
                float lHz3 = waistCenterZ + offZ;

                float rLegX = this.rightLeg.xRot;
                float lLegX = this.leftLeg.xRot;
                float rLegZ = this.rightLeg.zRot;
                float lLegZ = this.leftLeg.zRot;

                float rBackDrop = Math.max(0.0F, Mth.sin(-rLegX) * 1.95F);
                float rFrontDrop = Math.max(0.0F, Mth.sin(rLegX) * 1.95F);
                float rTuckY = Math.min(1.60F, 0.40F + Math.max(rBackDrop * 0.72F, rFrontDrop * 0.50F)
                        + Math.abs(Mth.sin(rLegZ)) * 0.88F);
                float rFlushZ = rLegX < 0.0F ? Mth.sin(-rLegX) * 1.15F : Mth.sin(rLegX) * 0.10F;

                float lBackDrop = Math.max(0.0F, Mth.sin(-lLegX) * 1.95F);
                float lFrontDrop = Math.max(0.0F, Mth.sin(lLegX) * 1.95F);
                float lTuckY = Math.min(1.60F, 0.35F + Math.max(lBackDrop * 0.72F, lFrontDrop * 0.50F)
                        + Math.abs(Mth.sin(lLegZ)) * 0.88F);
                float lFlushZ = lLegX < 0.0F ? Mth.sin(-lLegX) * 1.15F : Mth.sin(lLegX) * 0.10F;

                this.rightLeg.x += (rHx3 - (-1.9F)) * hipSeamW;
                this.rightLeg.y += ((rHy3 - 12.0F) - rTuckY) * hipSeamW;
                this.rightLeg.z += (rHz3 + rFlushZ) * hipSeamW;

                this.leftLeg.x += (lHx3 - 1.9F) * hipSeamW;
                this.leftLeg.y += ((lHy3 - 12.0F) - lTuckY) * hipSeamW;
                this.leftLeg.z += (lHz3 + lFlushZ) * hipSeamW;
            }
        }

        // 5. Đồng bộ tường minh 100% lớp ngoài của PlayerModel -> không bao giờ tách
        // skin hay giáp!
        if ((Object) this instanceof PlayerModel<?> pm) {
            pm.jacket.copyFrom(this.body);
            pm.rightSleeve.copyFrom(this.rightArm);
            pm.leftSleeve.copyFrom(this.leftArm);
            pm.rightPants.copyFrom(this.rightLeg);
            pm.leftPants.copyFrom(this.leftLeg);
        }
    }
}
