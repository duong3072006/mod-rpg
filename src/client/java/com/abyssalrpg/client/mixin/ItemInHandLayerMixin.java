package com.abyssalrpg.client.mixin;

import com.abyssalrpg.client.anim.CrimsonPolearmAnimManager;
import com.abyssalrpg.client.anim.DualBladeAnimManager;
import com.abyssalrpg.client.anim.DualBladeAnimState.FullBodyPose;
import com.abyssalrpg.client.anim.ExcaliburAnimManager;
import com.abyssalrpg.client.anim.KatanaAnimManager;
import com.abyssalrpg.client.anim.MuramasaAnimManager;
import com.abyssalrpg.client.anim.TogetsuAnimManager;
import com.abyssalrpg.client.anim.abyssal.AbyssalMixinBridge;
import com.abyssalrpg.client.anim.bluerose.BlueRoseMixinBridge;
import com.abyssalrpg.client.anim.nightsky.NightSkyMixinBridge;
import com.abyssalrpg.client.renderer.AncientGemBowGeoRenderer;
import com.abyssalrpg.client.renderer.BlueRoseSwordGeoRenderer;
import com.abyssalrpg.client.renderer.CrimsonPolearmGeoRenderer;
import com.abyssalrpg.client.renderer.DualBladeGeoRenderer;
import com.abyssalrpg.client.renderer.ExcaliburGeoRenderer;
import com.abyssalrpg.client.renderer.KatanaItemRenderer;
import com.abyssalrpg.client.renderer.MuramasaGeoRenderer;
import com.abyssalrpg.client.renderer.NightSkyBladeGeoRenderer;
import com.abyssalrpg.client.renderer.SeaTridentGeoRenderer;
import com.abyssalrpg.client.renderer.TogetsuGeoRenderer;
import com.abyssalrpg.registry.ModItems;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Third-Person True Two-Handed & Blade Cutting-Plane Alignment Mixin
 * (`ItemInHandLayer`).
 */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V", at = @At("HEAD"))
    private void abyssalrpg$beginTogetsuEntityRender(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
            LivingEntity entity, float limbSwing, float limbSwingAmount,
            float partialTicks, float ageInTicks, float netHeadYaw,
            float headPitch, CallbackInfo ci) {
        if (entity instanceof Player player) {
            if (player.getMainHandItem().is(ModItems.DUAL_KNIFE)) {
                DualBladeGeoRenderer.setCurrentRenderEntityId(player.getId());
            } else if (player.getMainHandItem().is(ModItems.TOGETSU)) {
                TogetsuGeoRenderer.setCurrentRenderEntityId(player.getId());
            } else if (player.getMainHandItem().is(ModItems.EXCALIBUR)) {
                ExcaliburGeoRenderer.setCurrentRenderEntityId(player.getId());
            } else if (player.getMainHandItem().is(ModItems.KATANA)) {
                KatanaItemRenderer.setCurrentRenderEntityId(player.getId());
            } else if (player.getMainHandItem().is(ModItems.SEA_TRIDENT)) {
                SeaTridentGeoRenderer.setCurrentRenderEntityId(player.getId());
            } else if (player.getMainHandItem().is(ModItems.MURAMASA)) {
                MuramasaGeoRenderer.setCurrentRenderEntityId(player.getId());
            } else if (player.getMainHandItem().is(ModItems.CRIMSON_POLEARM)) {
                CrimsonPolearmGeoRenderer.setCurrentRenderEntityId(player.getId());
            } else if (player.getMainHandItem().is(ModItems.NIGHT_SKY_BLADE)) {
                NightSkyBladeGeoRenderer.setCurrentRenderEntityId(player.getId());
                if (player.getOffhandItem().is(ModItems.BLUE_ROSE_SWORD)) {
                    BlueRoseSwordGeoRenderer.setCurrentRenderEntityId(player.getId());
                }
            } else if (player.getMainHandItem().is(ModItems.BLUE_ROSE_SWORD)) {
                BlueRoseSwordGeoRenderer.setCurrentRenderEntityId(player.getId());
                if (player.getOffhandItem().is(ModItems.NIGHT_SKY_BLADE)) {
                    NightSkyBladeGeoRenderer.setCurrentRenderEntityId(player.getId());
                }
            } else if (player.getOffhandItem().is(ModItems.NIGHT_SKY_BLADE)) {
                NightSkyBladeGeoRenderer.setCurrentRenderEntityId(player.getId());
            } else if (player.getOffhandItem().is(ModItems.BLUE_ROSE_SWORD)) {
                BlueRoseSwordGeoRenderer.setCurrentRenderEntityId(player.getId());
            }
            if (player.getMainHandItem().is(ModItems.ANCIENT_GEM_BOW)
                    || player.getOffhandItem().is(ModItems.ANCIENT_GEM_BOW)) {
                AncientGemBowGeoRenderer.setCurrentRenderEntityId(player.getId());
            }
        }
    }

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V", at = @At("RETURN"))
    private void abyssalrpg$endTogetsuEntityRender(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
            LivingEntity entity, float limbSwing, float limbSwingAmount,
            float partialTicks, float ageInTicks, float netHeadYaw,
            float headPitch, CallbackInfo ci) {
        if (entity instanceof Player player) {
            // Khi đã rút Katana cầm 2 tay -> hiển thị vỏ kiếm gắn gọn bên hông trái theo
            // thân người (xoay quanh cổ vỏ Koiguchi khi Sayabiki / Noto)!
            if (KatanaAnimManager.shouldDockScabbardAtHip(player, partialTicks)
                    && ((ItemInHandLayer<?, ?>) (Object) this).getParentModel() instanceof HumanoidModel<?> hm) {
                poseStack.pushPose();
                hm.body.translateAndRotate(poseStack);
                float pitchDelta = KatanaAnimManager.getHipScabbardPitchDeltaDeg(player.getId(), partialTicks);
                float offZ = KatanaAnimManager.getHipScabbardOffsetZ(player.getId(), partialTicks);
                KatanaItemRenderer.renderHipScabbard(poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY,
                        pitchDelta, offZ);
                poseStack.popPose();
            } else if (MuramasaAnimManager.shouldDockScabbardAtHip(player, partialTicks)
                    && ((ItemInHandLayer<?, ?>) (Object) this).getParentModel() instanceof HumanoidModel<?> hm) {
                poseStack.pushPose();
                hm.body.translateAndRotate(poseStack);
                float pitchDelta = MuramasaAnimManager.getHipScabbardPitchDeltaDeg(player.getId(), partialTicks);
                float offZ = MuramasaAnimManager.getHipScabbardOffsetZ(player.getId(), partialTicks);
                MuramasaGeoRenderer.renderHipScabbard(player.getMainHandItem(), poseStack, buffer,
                        packedLight, OverlayTexture.NO_OVERLAY, pitchDelta, offZ);
                poseStack.popPose();
            } else if (ExcaliburAnimManager.shouldDockHipAvalon(player)
                    && ((ItemInHandLayer<?, ?>) (Object) this).getParentModel() instanceof HumanoidModel<?> hm) {
                poseStack.pushPose();
                hm.body.translateAndRotate(poseStack);
                boolean swordInAvalon = ExcaliburAnimManager.isSwordInHipAvalon(player.getId(), partialTicks);
                ExcaliburGeoRenderer.renderHipAvalon(poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY,
                        swordInAvalon ? player.getMainHandItem() : ItemStack.EMPTY, player.getId(), partialTicks);
                poseStack.popPose();
            }
            DualBladeGeoRenderer.setCurrentRenderEntityId(-1);
            // (Vỏ kiếm chéo chữ X sau lưng của Night-Sky Blade & Blue Rose Sword đã được vẽ hợp nhất tại BlueRoseScabbardFeatureRenderer!)
            TogetsuGeoRenderer.setCurrentRenderEntityId(-1);
            ExcaliburGeoRenderer.setCurrentRenderEntityId(-1);
            KatanaItemRenderer.setCurrentRenderEntityId(-1);
            SeaTridentGeoRenderer.setCurrentRenderEntityId(-1);
            MuramasaGeoRenderer.setCurrentRenderEntityId(-1);
            CrimsonPolearmGeoRenderer.setCurrentRenderEntityId(-1);
            NightSkyBladeGeoRenderer.setCurrentRenderEntityId(-1);
            BlueRoseSwordGeoRenderer.setCurrentRenderEntityId(-1);
            AncientGemBowGeoRenderer.setCurrentRenderEntityId(-1);
        }
    }

    @WrapOperation(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getOffhandItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack abyssalrpg$mirrorDualBladeToEmptyOffhand(LivingEntity entity, Operation<ItemStack> original) {
        ItemStack realOffhand = original.call(entity);
        if (entity instanceof Player player && entity.getMainHandItem().is(ModItems.SEA_TRIDENT)
                && AbyssalMixinBridge.shouldHideOffhandItem(player)) {
            return ItemStack.EMPTY;
        }
        // Tạm ẩn vật phẩm tay phụ khi đang cầm Thương Xích Nguyệt 2 tay để tránh xuyên vào cán thương (không ảnh hưởng dạng Scythe!)
        if (entity instanceof Player player && entity.getMainHandItem().is(ModItems.CRIMSON_POLEARM)
                && !com.abyssalrpg.item.CrimsonPolearmItem.isScytheForm(entity.getMainHandItem())) {
            return ItemStack.EMPTY;
        }
        // Tạm ẩn mesh kiếm tay phụ trong lúc cắm thanh Night Sky Sword hoặc Blue Rose Sword bằng 2 tay ([R]) để không xuyên hông!
        if (entity instanceof Player player && !realOffhand.isEmpty()) {
            ItemStack mainItem = entity.getMainHandItem();
            if (mainItem.is(ModItems.NIGHT_SKY_BLADE)) {
                float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
                if (NightSkyMixinBridge.shouldHideOffhandSwordForSkill(player, pt)) {
                    return ItemStack.EMPTY;
                }
            } else if (mainItem.is(ModItems.BLUE_ROSE_SWORD)) {
                float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
                if (BlueRoseMixinBridge.shouldHideOffhandSwordForSkill(player, pt)) {
                    return ItemStack.EMPTY;
                }
            }
        }
        if (realOffhand.isEmpty()) {
            ItemStack main = entity.getMainHandItem();
            if (main.is(ModItems.DUAL_KNIFE)) {
                return main;
            }
            if (main.is(ModItems.TOGETSU) && entity instanceof Player player) {
                float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
                if (TogetsuAnimManager.shouldMirrorOffhand(player, main, pt)) {
                    return main;
                }
            }
            if (main.is(ModItems.SEA_TRIDENT) && entity instanceof Player player
                    && AbyssalMixinBridge.shouldMirrorLanternOffhand(player)) {
                return main;
            }
        }
        return realOffhand;
    }

    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void abyssalrpg$alignDualBladeCuttingPlane(LivingEntity entity, ItemStack stack,
            ItemDisplayContext displayContext, HumanoidArm arm,
            PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, CallbackInfo ci) {
        if (displayContext.firstPerson()) {
            return;
        }
        if (entity instanceof Player player && BlueRoseMixinBridge.isHoldingBlueRose(player)
                && ((arm == HumanoidArm.RIGHT && stack.is(ModItems.BLUE_ROSE_SWORD))
                        || (arm == HumanoidArm.LEFT && BlueRoseMixinBridge.isDualWielding(player)
                                && NightSkyMixinBridge.isDualWieldOffhandSword(stack)))) {
            BlueRoseSwordGeoRenderer.setCurrentRenderEntityId(player.getId());
            if (stack.is(ModItems.NIGHT_SKY_BLADE)) {
                NightSkyBladeGeoRenderer.setCurrentRenderEntityId(player.getId());
            }
            float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
            FullBodyPose brPose = BlueRoseMixinBridge.getLastComputedPose(player.getId());
            if (brPose == null) {
                brPose = BlueRoseMixinBridge.evaluateFullBodyPose(player, partialTick, 0.0F,
                        player.tickCount + partialTick);
            }
            if (brPose != null) {
                boolean isLeft = (arm == HumanoidArm.LEFT);
                float p = isLeft ? brPose.leftBladePitchDeg : brPose.rightBladePitchDeg;
                float r = isLeft ? brPose.leftBladeRollDeg : brPose.rightBladeRollDeg;
                float y = isLeft ? brPose.leftBladeYawDeg : brPose.rightBladeYawDeg;
                if (Math.abs(p) > 0.05F) poseStack.mulPose(Axis.XP.rotationDegrees(p));
                if (Math.abs(r) > 0.05F) poseStack.mulPose(Axis.ZP.rotationDegrees(r));
                if (Math.abs(y) > 0.05F) poseStack.mulPose(Axis.YP.rotationDegrees(y));
                float ox = isLeft ? brPose.leftBladeOffX : brPose.rightBladeOffX;
                float oy = isLeft ? brPose.leftBladeOffY : brPose.rightBladeOffY;
                float oz = isLeft ? brPose.leftBladeOffZ : brPose.rightBladeOffZ;
                if (Math.abs(ox) > 1e-4F || Math.abs(oy) > 1e-4F || Math.abs(oz) > 1e-4F) {
                    poseStack.translate(ox, oy, oz);
                }
            }
            return;
        }
        if (entity instanceof Player player && NightSkyMixinBridge.isHoldingNightSky(player)
                && ((arm == HumanoidArm.RIGHT && stack.is(ModItems.NIGHT_SKY_BLADE))
                        || (arm == HumanoidArm.LEFT && NightSkyMixinBridge.isDualWielding(player)
                                && NightSkyMixinBridge.isDualWieldOffhandSword(stack)))) {
            NightSkyBladeGeoRenderer.setCurrentRenderEntityId(player.getId());
            if (stack.is(ModItems.BLUE_ROSE_SWORD)) {
                BlueRoseSwordGeoRenderer.setCurrentRenderEntityId(player.getId());
            }
            float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
            FullBodyPose nsPose = NightSkyMixinBridge.getLastComputedPose(player.getId());
            if (nsPose == null) {
                nsPose = NightSkyMixinBridge.evaluateFullBodyPose(player, partialTick, 0.0F,
                        player.tickCount + partialTick);
            }
            if (nsPose != null) {
                boolean isLeft = (arm == HumanoidArm.LEFT);
                float p = isLeft ? nsPose.leftBladePitchDeg : nsPose.rightBladePitchDeg;
                float r = isLeft ? nsPose.leftBladeRollDeg : nsPose.rightBladeRollDeg;
                float y = isLeft ? nsPose.leftBladeYawDeg : nsPose.rightBladeYawDeg;
                if (Math.abs(p) > 0.05F) poseStack.mulPose(Axis.XP.rotationDegrees(p));
                if (Math.abs(r) > 0.05F) poseStack.mulPose(Axis.ZP.rotationDegrees(r));
                if (Math.abs(y) > 0.05F) poseStack.mulPose(Axis.YP.rotationDegrees(y));
                float ox = isLeft ? nsPose.leftBladeOffX : nsPose.rightBladeOffX;
                float oy = isLeft ? nsPose.leftBladeOffY : nsPose.rightBladeOffY;
                float oz = isLeft ? nsPose.leftBladeOffZ : nsPose.rightBladeOffZ;
                if (Math.abs(ox) > 1e-4F || Math.abs(oy) > 1e-4F || Math.abs(oz) > 1e-4F) {
                    poseStack.translate(ox, oy, oz);
                }
            }
            return;
        }
        if (entity instanceof Player player && arm == HumanoidArm.LEFT
                && NightSkyMixinBridge.isOffhandOnlyKiritoSword(player)
                && (stack.is(ModItems.NIGHT_SKY_BLADE) || stack.is(ModItems.BLUE_ROSE_SWORD))) {
            if (stack.is(ModItems.NIGHT_SKY_BLADE)) {
                NightSkyBladeGeoRenderer.setCurrentRenderEntityId(player.getId());
            } else {
                BlueRoseSwordGeoRenderer.setCurrentRenderEntityId(player.getId());
            }
            float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
            FullBodyPose offPose = NightSkyMixinBridge.getLastOffhandOnlyPose(player.getId());
            if (offPose == null) {
                offPose = NightSkyMixinBridge.evaluateOffhandOnlyPose(player, partialTick, 0.0F,
                        player.tickCount + partialTick);
            }
            if (offPose != null) {
                float p = offPose.leftBladePitchDeg;
                float r = offPose.leftBladeRollDeg;
                float y = offPose.leftBladeYawDeg;
                if (Math.abs(p) > 0.05F) poseStack.mulPose(Axis.XP.rotationDegrees(p));
                if (Math.abs(r) > 0.05F) poseStack.mulPose(Axis.ZP.rotationDegrees(r));
                if (Math.abs(y) > 0.05F) poseStack.mulPose(Axis.YP.rotationDegrees(y));
                float ox = offPose.leftBladeOffX;
                float oy = offPose.leftBladeOffY;
                float oz = offPose.leftBladeOffZ;
                if (Math.abs(ox) > 1e-4F || Math.abs(oy) > 1e-4F || Math.abs(oz) > 1e-4F) {
                    poseStack.translate(ox, oy, oz);
                }
            }
            return;
        }
        boolean isDualKnife = stack.is(ModItems.DUAL_KNIFE);
        boolean isTogetsu = stack.is(ModItems.TOGETSU);
        boolean isExcalibur = stack.is(ModItems.EXCALIBUR);
        boolean isKatana = stack.is(ModItems.KATANA);
        boolean isSeaTrident = stack.is(ModItems.SEA_TRIDENT);
        boolean isMuramasa = stack.is(ModItems.MURAMASA);
        boolean isCrimsonPolearm = stack.is(ModItems.CRIMSON_POLEARM);
        if ((!isDualKnife && !isTogetsu && !isExcalibur && !isKatana && !isSeaTrident && !isMuramasa
                && !isCrimsonPolearm)
                || !(entity instanceof Player player)) {
            return;
        }
        if ((isDualKnife || isTogetsu) && !player.getOffhandItem().isEmpty()) {
            return;
        }
        if ((isExcalibur || isKatana || isMuramasa || isCrimsonPolearm) && arm != HumanoidArm.RIGHT) {
            return;
        }
        if (isDualKnife) {
            // Giữ góc ghi đè Tool_L/Tool_R tại lớp Layer = 0° để khớp 100% Display Settings của Blockbench (`dual_knife.json`);
            // mọi góc xoay động (đảo cầm ngược 0.08s, Sprint, Combo) đều xoay quanh đúng tâm chuôi trong `DualBladeGeoRenderer`!
            DualBladeGeoRenderer.setCurrentRenderEntityId(player.getId());
            return;
        } else if (isTogetsu) {
            TogetsuGeoRenderer.setCurrentRenderEntityId(player.getId());
        } else if (isExcalibur) {
            ExcaliburGeoRenderer.setCurrentRenderEntityId(player.getId());
        } else if (isKatana) {
            KatanaItemRenderer.setCurrentRenderEntityId(player.getId());
        } else if (isSeaTrident) {
            SeaTridentGeoRenderer.setCurrentRenderEntityId(player.getId());
        } else if (isMuramasa) {
            MuramasaGeoRenderer.setCurrentRenderEntityId(player.getId());
        } else if (isCrimsonPolearm) {
            CrimsonPolearmGeoRenderer.setCurrentRenderEntityId(player.getId());
        }
        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        FullBodyPose pose;
        if (isTogetsu) {
            pose = TogetsuAnimManager.getLastComputedPose(player.getId());
            if (pose == null) {
                pose = TogetsuAnimManager.evaluatePose(player, partialTick, 0.0F, player.tickCount + partialTick);
            }
        } else if (isExcalibur) {
            pose = ExcaliburAnimManager.getLastComputedPose(player.getId());
            if (pose == null) {
                pose = ExcaliburAnimManager.evaluatePose(player, partialTick, 0.0F, player.tickCount + partialTick);
            }
        } else if (isKatana) {
            pose = KatanaAnimManager.getLastComputedPose(player.getId());
            if (pose == null) {
                pose = KatanaAnimManager.evaluatePose(player, partialTick, 0.0F, player.tickCount + partialTick);
            }
        } else if (isSeaTrident) {
            pose = AbyssalMixinBridge.getLastComputedPose(player.getId());
            if (pose == null) {
                pose = AbyssalMixinBridge.applyPlayerPose(player, partialTick, 0.0F, player.tickCount + partialTick);
            }
        } else if (isCrimsonPolearm) {
            pose = CrimsonPolearmAnimManager.getLastComputedPose(player.getId());
            if (pose == null) {
                pose = CrimsonPolearmAnimManager.evaluatePose(player, partialTick, 0.0F,
                        player.tickCount + partialTick);
            }
        } else {
            pose = MuramasaAnimManager.getLastComputedPose(player.getId());
            if (pose == null) {
                pose = MuramasaAnimManager.evaluatePose(player, partialTick, 0.0F, player.tickCount + partialTick);
            }
        }
        if (pose == null) {
            return;
        }

        boolean isLeft = (arm == HumanoidArm.LEFT);
        float pitch = isLeft ? pose.leftBladePitchDeg : pose.rightBladePitchDeg;
        float roll = isLeft ? pose.leftBladeRollDeg : pose.rightBladeRollDeg;
        float yaw = isLeft ? pose.leftBladeYawDeg : pose.rightBladeYawDeg;

        if (Math.abs(pitch) > 0.05F) {
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
        }
        if (Math.abs(roll) > 0.05F) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(roll));
        }
        if (Math.abs(yaw) > 0.05F) {
            poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
        }

        float offX = isLeft ? pose.leftBladeOffX : pose.rightBladeOffX;
        float offY = isLeft ? pose.leftBladeOffY : pose.rightBladeOffY;
        float offZ = isLeft ? pose.leftBladeOffZ : pose.rightBladeOffZ;
        if (Math.abs(offX) > 1e-4F || Math.abs(offY) > 1e-4F || Math.abs(offZ) > 1e-4F) {
            poseStack.translate(offX, offY, offZ);
        }
    }
}
