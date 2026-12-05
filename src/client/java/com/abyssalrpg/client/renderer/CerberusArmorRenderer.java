package com.abyssalrpg.client.renderer;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.client.model.CerberusArmorModel;
import com.abyssalrpg.item.CerberusArmorItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoArmorRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * GeckoLib 4.8.3 `GeoArmorRenderer` cho Bộ Giáp Cerberus — Hellhound Warden v4:
 * - `entityTranslucent`: hiển thị 2 mặt & chuyển mờ mượt cho gấu rách Tấm Bờm Lông Địa Ngục sau lưng,
 *   mắt xích sắt 3D lỗ rỗng (ngực, vai, thắt lưng) và tà giáp/lông hông vát chéo.
 * - `CerberusArmorEmissiveLayer` (`RenderType.entityTranslucentEmissive` + `LightTexture.FULL_BRIGHT`):
 *   giữ nguyên độ sáng rực (`#FFF2A6 -> #FF6A00 -> #6E0F0F`, không bị xỉn nâu cam!) cho mắt mũ, khe sáng lòng tai,
 *   vết cào chữ V sau gáy, Lõi Lò Lửa ngực, khóa thắt lưng, khe nứt vai/tay/chân/gót & viền cháy bờm lưng.
 * - `renderFinal` (trên slot `HEAD` & `CHEST`): tàn lửa tinh gọn thưa (`SMALL_FLAME` / `ASH` / `SOUL` nhẹ)
 *   tỏa nhẹ quanh vành trán mũ sói, 2 giáp vai xích sắt và gấu bờm lưng (0 che khuất mặt hay giáp chân!).
 */
public final class CerberusArmorRenderer extends GeoArmorRenderer<CerberusArmorItem> {
    private static final ResourceLocation GLOW_TEXTURE =
            AbyssalRpgMod.id("textures/armor/cerberus_armor_glowmask.png");
    private static final RenderType BASE_RENDER_TYPE = RenderType.entityTranslucent(CerberusArmorModel.TEXTURE);
    private static final RenderType GLOW_RENDER_TYPE = RenderType.entityTranslucentEmissive(GLOW_TEXTURE);
    private static final String[] HIDDEN_IN_FIRST_PERSON = {
            "cerberus_pauldron_r",
            "cerberus_pauldron_l",
            "cerberus_wrist_chain_r",
            "cerberus_wrist_chain_l"
    };

    private final CerberusArmorModel cerberusModel;
    /** 0 = render bình thường (góc nhìn thứ 3 / kho đồ), +1 = tay phải góc nhìn thứ nhất, -1 = tay trái góc nhìn thứ nhất. */
    private int firstPersonArmMode = 0;

    public CerberusArmorRenderer() {
        this(new CerberusArmorModel());
    }

    private CerberusArmorRenderer(CerberusArmorModel model) {
        super(model);
        this.cerberusModel = model;
        this.addRenderLayer(new CerberusArmorEmissiveLayer(this));
    }

    /**
     * Render trực tiếp cánh tay giáp Cerberus 3D (ống giáp bắp tay + cẳng tay nứt nham thạch sắc cạnh + còng sắt cổ tay +
     * găng tay móng vuốt sói + lớp Emissive & Song Đao co rút) ở góc nhìn thứ nhất (`PlayerRenderer.renderHand`),
     * tự động ẩn giáp vai bờm lông xích sắt (`cerberus_pauldron_r/l`) và xích cổ tay (`cerberus_wrist_chain_r/l`)
     * để tay góc nhìn thứ nhất gọn sắc, không bị khối cầu vai che màn hình!
     */
    public void renderFirstPersonArm(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight,
            AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> playerModel,
            ItemStack chestStack, boolean isRightArm) {
        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        this.firstPersonArmMode = isRightArm ? 1 : -1;
        this.cerberusModel.setFirstPersonArmPass(true);
        try {
            this.prepForRender(player, chestStack, EquipmentSlot.CHEST, playerModel, bufferSource,
                    partialTick, 0.0F, 0.0F, 0.0F, 0.0F);
            RenderType renderType = this.getRenderType(
                    this.animatable, this.getTextureLocation(this.animatable), bufferSource, partialTick);
            VertexConsumer buffer = ItemRenderer.getArmorFoilBuffer(bufferSource, renderType, chestStack.hasFoil());
            this.defaultRender(poseStack, this.animatable, bufferSource, renderType, buffer,
                    0.0F, partialTick, packedLight);
        } finally {
            this.firstPersonArmMode = 0;
            this.cerberusModel.setFirstPersonArmPass(false);
            this.animatable = null;
            setFirstPersonOnlyHiddenBones(false);
        }
    }

    private void setFirstPersonOnlyHiddenBones(boolean hidden) {
        for (String boneName : HIDDEN_IN_FIRST_PERSON) {
            GeoBone bone = this.cerberusModel.getAnimationProcessor().getBone(boneName);
            if (bone != null) {
                bone.setHidden(hidden);
            }
        }
    }

    @Override
    protected void applyBaseModel(HumanoidModel<?> baseModel) {
        super.applyBaseModel(baseModel);
        if (this.firstPersonArmMode != 0) {
            // Đảm bảo pass tay góc nhìn thứ nhất không bao giờ dính `young = true` mặc định của EntityModel khi mới vào game!
            this.young = false;
            this.crouching = false;
            this.riding = false;
        }
    }

    @Override
    public void scaleModelForBaby(PoseStack poseStack, CerberusArmorItem animatable, float partialTick, boolean isReRender) {
        if (this.firstPersonArmMode != 0) {
            return;
        }
        super.scaleModelForBaby(poseStack, animatable, partialTick, isReRender);
    }

    @Override
    protected void applyBoneVisibilityBySlot(EquipmentSlot currentSlot) {
        if (this.firstPersonArmMode != 0) {
            setAllBonesVisible(false);
            setBoneVisible(this.firstPersonArmMode > 0 ? this.rightArm : this.leftArm, true);
            setFirstPersonOnlyHiddenBones(true);
            return;
        }
        super.applyBoneVisibilityBySlot(currentSlot);
        setFirstPersonOnlyHiddenBones(false);
    }

    @Override
    protected void applyBaseTransformations(HumanoidModel<?> baseModel) {
        super.applyBaseTransformations(baseModel);
        if (this.firstPersonArmMode != 0) {
            GeoBone activeArm = this.firstPersonArmMode > 0 ? this.rightArm : this.leftArm;
            if (activeArm != null) {
                activeArm.updateRotation(0.0F, 0.0F, 0.0F);
                activeArm.updatePosition(0.0F, 0.0F, 0.0F);
            }
            this.cerberusModel.syncFirstPersonArm(this.currentEntity);
            return;
        }
        this.cerberusModel.syncFromBaseModel(this.currentEntity);
    }

    @Override
    public RenderType getRenderType(CerberusArmorItem animatable, ResourceLocation texture,
            @Nullable MultiBufferSource bufferSource, float partialTick) {
        return CerberusArmorModel.TEXTURE.equals(texture) ? BASE_RENDER_TYPE : RenderType.entityTranslucent(texture);
    }

    @Override
    public void renderFinal(PoseStack poseStack, CerberusArmorItem animatable, BakedGeoModel model,
            MultiBufferSource bufferSource, @Nullable VertexConsumer buffer, float partialTick,
            int packedLight, int packedOverlay, int colour) {
        super.renderFinal(poseStack, animatable, model, bufferSource, buffer, partialTick, packedLight, packedOverlay, colour);

        if (this.firstPersonArmMode != 0) {
            return;
        }
        EquipmentSlot slot = this.getCurrentSlot();
        if (slot != EquipmentSlot.HEAD && slot != EquipmentSlot.CHEST) {
            return;
        }
        Entity entity = this.getCurrentEntity();
        if (!(entity instanceof LivingEntity living) || !living.isAlive() || living.isInWater()) {
            return;
        }
        if (!(living.level() instanceof ClientLevel level)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused() || mc.screen instanceof AbstractContainerScreen<?>) {
            return;
        }

        boolean localFirstPerson = (living == mc.player) && mc.options.getCameraType().isFirstPerson();
        double nowSec = (living.tickCount + partialTick) / 20.0;
        double hSpeed = Math.hypot(living.getDeltaMovement().x, living.getDeltaMovement().z);
        RandomSource rng = level.random;

        double ex = Mth.lerp(partialTick, living.xo, living.getX());
        double ey = Mth.lerp(partialTick, living.yo, living.getY());
        double ez = Mth.lerp(partialTick, living.zo, living.getZ());

        // 1. Mũ Sói Hở Mặt (`HEAD`): tàn lửa nhỏ thưa (`SMALL_FLAME` / `ASH`) tỏa nhẹ từ đỉnh vành trán sói (trên tầm mắt, tắt ở 1st-person!)
        if (slot == EquipmentSlot.HEAD) {
            if (localFirstPerson) {
                return;
            }
            double headInterval = hSpeed > 0.08 ? 0.26 : 0.38;
            if (!this.cerberusModel.shouldEmitHeadEmbers(living, nowSec, headInterval)) {
                return;
            }
            float headYawRad = Mth.rotLerp(partialTick, living.yHeadRotO, living.yHeadRot) * Mth.DEG_TO_RAD;
            double fwdX = -Mth.sin(headYawRad);
            double fwdZ = Mth.cos(headYawRad);
            double rightX = -Mth.cos(headYawRad);
            double rightZ = -Mth.sin(headYawRad);

            double mx = ex + fwdX * 0.36 + rightX * ((rng.nextDouble() - 0.5) * 0.24);
            double my = ey + living.getEyeHeight() + 0.16 + rng.nextDouble() * 0.08;
            double mz = ez + fwdZ * 0.36 + rightZ * ((rng.nextDouble() - 0.5) * 0.24);
            if (rng.nextFloat() < 0.58F) {
                level.addParticle(ParticleTypes.SMALL_FLAME, mx, my, mz,
                        fwdX * 0.010 + (rng.nextDouble() - 0.5) * 0.008,
                        0.014 + rng.nextDouble() * 0.010,
                        fwdZ * 0.010 + (rng.nextDouble() - 0.5) * 0.008);
            } else {
                level.addParticle(ParticleTypes.ASH, mx, my + 0.03, mz,
                        fwdX * 0.008, 0.010 + rng.nextDouble() * 0.008, fwdZ * 0.008);
            }
            return;
        }

        // 2. Giáp Ngực (`CHEST`): tàn lửa nhỏ thưa quanh khe lửa 2 giáp vai xích sắt & gấu rách Tấm Bờm Lông sau lưng!
        //    (KHÔNG spawn FLAME cỡ lớn hay vòng bụi quanh chân/ủng để lộ rõ 100% giáp chân, khiên gối nanh sói & 3 móng vuốt!)
        double chestInterval = hSpeed > 0.08 ? 0.18 : 0.28;
        if (!this.cerberusModel.shouldEmitChestEmbers(living, nowSec, chestInterval)) {
            return;
        }

        float bodyYawRad = Mth.rotLerp(partialTick, living.yBodyRotO, living.yBodyRot) * Mth.DEG_TO_RAD;
        double fwdX = -Mth.sin(bodyYawRad);
        double fwdZ = Mth.cos(bodyYawRad);
        double backX = -fwdX;
        double backZ = -fwdZ;
        double rightX = -Mth.cos(bodyYawRad);
        double rightZ = -Mth.sin(bodyYawRad);
        double crouchOffset = living.isCrouching() ? -0.22 : 0.0;

        // (a) Luân phiên 1 tàn lửa nhỏ từ khe nứt / viền lông của 1 trong 2 giáp vai xích sắt (chỉ ở góc nhìn thứ 3!)
        if (!localFirstPerson) {
            double sideSign = rng.nextBoolean() ? 1.0 : -1.0;
            double sx = ex + rightX * (sideSign * 0.48) + backX * 0.06 + (rng.nextDouble() - 0.5) * 0.08;
            double sy = ey + 1.38 + crouchOffset + (rng.nextDouble() - 0.5) * 0.06;
            double sz = ez + rightZ * (sideSign * 0.48) + backZ * 0.06 + (rng.nextDouble() - 0.5) * 0.08;
            double driftX = (backX * 0.008) + (rightX * sideSign * 0.006);
            double driftZ = (backZ * 0.008) + (rightZ * sideSign * 0.006);

            float roll = rng.nextFloat();
            if (roll < 0.56F) {
                level.addParticle(ParticleTypes.SMALL_FLAME, sx, sy, sz,
                        driftX, 0.012 + rng.nextDouble() * 0.010, driftZ);
            } else if (roll < 0.88F) {
                level.addParticle(ParticleTypes.ASH, sx, sy + 0.02, sz,
                        driftX * 0.7, 0.009 + rng.nextDouble() * 0.008, driftZ * 0.7);
            } else {
                level.addParticle(ParticleTypes.SOUL, sx, sy + 0.02, sz,
                        driftX * 0.5, 0.012 + rng.nextDouble() * 0.008, driftZ * 0.5);
            }
        }

        // (b) 1 tàn than hồng nhẹ bay tỏa từ mép gấu rách cháy của Tấm Bờm Lông Địa Ngục sau lưng
        double hemSide = (rng.nextDouble() - 0.5) * 0.62;
        double hemBack = (localFirstPerson ? 0.44 : 0.34) + rng.nextDouble() * 0.14;
        double px = ex + backX * hemBack + rightX * hemSide;
        double py = ey + 0.70 + crouchOffset + rng.nextDouble() * 0.26;
        double pz = ez + backZ * hemBack + rightZ * hemSide;
        if (rng.nextFloat() < 0.58F) {
            level.addParticle(ParticleTypes.SMALL_FLAME, px, py, pz,
                    backX * 0.012 + (rng.nextDouble() - 0.5) * 0.008,
                    0.014 + rng.nextDouble() * 0.014,
                    backZ * 0.012 + (rng.nextDouble() - 0.5) * 0.008);
        } else {
            level.addParticle(ParticleTypes.ASH, px, py, pz,
                    backX * 0.010 + (rng.nextDouble() - 0.5) * 0.010,
                    0.010 + rng.nextDouble() * 0.012,
                    backZ * 0.010 + (rng.nextDouble() - 0.5) * 0.010);
        }
    }

    private final class CerberusArmorEmissiveLayer extends GeoRenderLayer<CerberusArmorItem> {
        CerberusArmorEmissiveLayer(GeoRenderer<CerberusArmorItem> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, CerberusArmorItem animatable, BakedGeoModel bakedModel,
                @Nullable RenderType renderType, MultiBufferSource bufferSource,
                @Nullable VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
            Entity entity = CerberusArmorRenderer.this.getCurrentEntity();
            float pulse = Mth.clamp(CerberusArmorRenderer.this.cerberusModel.getMagmaPulse(entity), 0.0F, 1.0F);
            // Giữ biên độ sáng cao (0xEC..0xFF) để lõi vàng trắng #FFF2A6 -> #FF6A00 luôn rực sáng, 0 bị xỉn nâu cam!
            int a = Mth.clamp(Math.round(Mth.lerp(pulse, 0xEC, 0xFF)), 0, 255);
            int r = 0xFF;
            int g = Mth.clamp(Math.round(Mth.lerp(pulse, 0xEE, 0xFF)), 0, 255);
            int b = Mth.clamp(Math.round(Mth.lerp(pulse, 0xE4, 0xFF)), 0, 255);
            int argb = (a << 24) | (r << 16) | (g << 8) | b;

            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, GLOW_RENDER_TYPE,
                    bufferSource.getBuffer(GLOW_RENDER_TYPE), partialTick, LightTexture.FULL_BRIGHT, packedOverlay, argb);
        }
    }
}

