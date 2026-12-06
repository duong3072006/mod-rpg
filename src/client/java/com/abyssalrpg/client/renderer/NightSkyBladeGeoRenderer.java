package com.abyssalrpg.client.renderer;

import com.abyssalrpg.client.anim.nightsky.NightSkyMixinBridge;
import com.abyssalrpg.client.model.NightSkyBladeGeoModel;
import com.abyssalrpg.client.model.NightSkyBladeGeoModel.Variant;
import com.abyssalrpg.item.NightSkyBladeItem;
import com.abyssalrpg.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib 4.8.3 GeoItemRenderer cho **Night-Sky Blade
 * (`abyssalrpg:night_sky_blade`)** — Kiến trúc Excalibur 1 Tay + Song Kiếm:
 * - Góc nhìn thứ nhất tay chính (và tay phụ khi Song Kiếm) được render đồng bộ
 * 100% F5 ↔ FPP tại {@link NightSkyFirstPersonRigRenderer}.
 * - Góc nhìn thứ nhất khi cầm ở tay phụ kết hợp vũ khí khác ở tay chính: hiển
 * thị gọn góc dưới-trái, 0% che tâm ngắm `+`.
 * - Góc nhìn thứ ba F5: tự áp tỷ lệ cân đối (`0.82F`), nhận trực tiếp
 * `rightBlade* / leftBlade*` từ `ItemInHandLayerMixin`,
 * và hỗ trợ vỏ kiếm xanh navy 3 pha trượt bên hông trái (và đối xứng hông phải
 * khi cầm 2 thanh Night-Sky Blade!).
 */
public final class NightSkyBladeGeoRenderer extends GeoItemRenderer<NightSkyBladeItem> {
    /** Góc nhìn thứ 3 (F5): giữ nguyên 100% chiều rộng & độ dày (`1.0F`), CHỈ thu ngắn trục chiều dài Y về `0.72F`! */
    public static final float THIRD_PERSON_SCALE = 1.00F;
    public static final float THIRD_PERSON_LENGTH_MULT = 0.72F;
    /** Dịch tâm cầm nắm dọc trục Y để lòng bàn tay ôm sát ngay dưới Crossguard, đuôi chuôi nhô ~0.12 block sau nắm đấm. */
    public static final float THIRD_PERSON_GRIP_Y = -0.075F;
    public static final float FPP_GRIP_Y = -0.045F;
    public static final float BLADE_DEPTH_X = 1.00F;
    public static final float BLADE_WIDTH_Z = 1.00F;
    private static final float BACK_SCABBARD_SCALE = 0.72F;
    private static final float BACK_SCABBARD_LENGTH_MULT = 0.72F;

    private static int currentRenderEntityId = -1;
    private static @Nullable NightSkyBladeGeoRenderer instance;

    private Variant activeVariant = Variant.SWORD;
    private boolean hideSheathedBladeBone = false;

    public NightSkyBladeGeoRenderer() {
        super(new NightSkyBladeGeoModel());
        this.addRenderLayer(new NightSkyEmissiveLayer(this));
        instance = this;
    }

    private static NightSkyBladeGeoRenderer getOrCreateInstance() {
        if (instance == null) {
            instance = new NightSkyBladeGeoRenderer();
        }
        return instance;
    }

    public static void setCurrentRenderEntityId(int entityId) {
        currentRenderEntityId = entityId;
    }

    public static int getCurrentRenderEntityId() {
        return currentRenderEntityId;
    }

    public Variant getActiveVariant() {
        return this.activeVariant;
    }

    public static int computeNaturalWeaponLight(int packedLight) {
        int blk = Math.max(LightTexture.block(packedLight), 2);
        int sky = Math.max(LightTexture.sky(packedLight), 4);
        return LightTexture.pack(blk, sky);
    }

    /**
     * Vẽ trực tiếp mô hình 3D Night-Sky Blade ở tư thế Third-Person (dùng chung cho
     * F5 & NightSkyFirstPersonRigRenderer!).
     */
    public static void renderThirdPersonDirect(ItemStack stack, ItemDisplayContext context,
            PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        int weaponLight = computeNaturalWeaponLight(packedLight);
        getOrCreateInstance().renderVariant(stack, context, poseStack, bufferSource,
                weaponLight, packedOverlay, Variant.SWORD);
    }

    @Override
    public RenderType getRenderType(NightSkyBladeItem animatable, ResourceLocation texture,
            @Nullable MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext transformType, PoseStack poseStack,
            MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        if (transformType == ItemDisplayContext.GUI) {
            poseStack.pushPose();
            poseStack.translate(0.5F, 0.5F, 0.5F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(-45.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
            // Co trục chiều dài Y = 0.72F trong không gian cục bộ (áp trước góc xoay -45° -> 0% méo hình bình hành!)
            poseStack.scale(0.54F, 0.54F * THIRD_PERSON_LENGTH_MULT, 0.54F);
            poseStack.translate(0.0F, -15.75F / 16.0F, 0.0F);
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            renderVariant(stack, transformType, poseStack, bufferSource, LightTexture.FULL_BRIGHT, packedOverlay,
                    Variant.SWORD);
            poseStack.popPose();
            return;
        }

        if (transformType == ItemDisplayContext.GROUND
                || transformType == ItemDisplayContext.FIXED
                || transformType == ItemDisplayContext.HEAD
                || transformType == ItemDisplayContext.NONE) {
            poseStack.pushPose();
            poseStack.translate(0.5F, 0.5F, 0.5F);
            if (transformType == ItemDisplayContext.FIXED) {
                poseStack.mulPose(Axis.ZP.rotationDegrees(-45.0F));
                poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
                poseStack.scale(0.56F, 0.56F * THIRD_PERSON_LENGTH_MULT, 0.56F);
                poseStack.translate(0.0F, -15.75F / 16.0F, 0.0F);
            } else {
                poseStack.mulPose(Axis.YP.rotationDegrees(18.0F));
                poseStack.mulPose(Axis.XP.rotationDegrees(-12.0F));
                poseStack.scale(0.52F, 0.52F * THIRD_PERSON_LENGTH_MULT, 0.52F);
                poseStack.translate(0.0F, -6.0F / 16.0F, 0.0F);
            }
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            renderVariant(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay, Variant.SWORD);
            poseStack.popPose();
            return;
        }

        int weaponLight = computeNaturalWeaponLight(packedLight);
        boolean isFirstPerson = (transformType == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                || transformType == ItemDisplayContext.FIRST_PERSON_LEFT_HAND);
        boolean isLeftHand = (transformType == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || transformType == ItemDisplayContext.THIRD_PERSON_LEFT_HAND);

        if (isFirstPerson) {
            // Nhánh dự phòng cho tay phụ — đồng bộ FPP rộng/dày 1.0F × dài 0.72F, ôm khít dưới chắn tay
            float side = isLeftHand ? -1.0F : 1.0F;
            NightSkyFirstPersonRigRenderer.HandFppPose p = isLeftHand
                    ? NightSkyFirstPersonRigRenderer.IDLE_LEFT
                    : NightSkyFirstPersonRigRenderer.IDLE_RIGHT;
            poseStack.pushPose();
            poseStack.translate(0.5F - side * 0.56F, 0.5F + 0.52F, 0.5F + 0.72F);
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                NightSkyFirstPersonRigRenderer.renderGrippingPlayerArm(
                        poseStack, bufferSource, mc.player, isLeftHand, p, packedLight);
            }
            poseStack.translate(p.tx(), p.ty(), p.tz());
            poseStack.mulPose(Axis.YP.rotationDegrees(p.yaw()));
            poseStack.mulPose(Axis.XP.rotationDegrees(p.pitch()));
            poseStack.mulPose(Axis.ZP.rotationDegrees(p.roll()));
            poseStack.mulPose(Axis.YP.rotationDegrees(p.bladeTwist()));
            poseStack.translate(0.0F, FPP_GRIP_Y, 0.0F);
            poseStack.scale(NightSkyFirstPersonRigRenderer.FPP_SWORD_SCALE * BLADE_DEPTH_X,
                    NightSkyFirstPersonRigRenderer.FPP_SWORD_SCALE * NightSkyFirstPersonRigRenderer.FPP_SWORD_LENGTH_MULT,
                    NightSkyFirstPersonRigRenderer.FPP_SWORD_SCALE * BLADE_WIDTH_Z);
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            renderVariant(stack, transformType, poseStack, bufferSource, weaponLight, packedOverlay, Variant.SWORD);
            poseStack.popPose();
            return;
        }

        // Third-Person F5: ẩn kiếm trên tay khi đã tra gọn vào vỏ xanh navy bên hông!
        if (currentRenderEntityId != -1) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.level.getEntity(currentRenderEntityId) instanceof Player p) {
                float pt = mc.getTimer().getGameTimeDeltaPartialTick(true);
                if (!isLeftHand && NightSkyMixinBridge.shouldHideHandSword(p, pt)) {
                    return;
                }
                if (isLeftHand && NightSkyMixinBridge.shouldHideOffhandNightSky(p, pt)) {
                    return;
                }
            }
        }

        // Third-Person F5: giữ nguyên rộng/dày `1.0F`, CHỈ co chiều dài trục Y về `0.72F` + căn Grip Pivot ôm sát Crossguard
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.translate(0.0F, THIRD_PERSON_GRIP_Y, 0.0F);
        poseStack.scale(THIRD_PERSON_SCALE * BLADE_DEPTH_X,
                THIRD_PERSON_SCALE * THIRD_PERSON_LENGTH_MULT,
                THIRD_PERSON_SCALE * BLADE_WIDTH_Z);
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        renderVariant(stack, transformType, poseStack, bufferSource, weaponLight, packedOverlay, Variant.SWORD);
        poseStack.popPose();
    }

    /**
     * Vẽ Vỏ Kiếm Xanh Navy áp sát sau lưng theo chuẩn **Kirito Crossed-X Back
     * Scabbard** (0% xuyên chân/bắp chân khi đứng, đi & chạy!):
     * - Gắn theo `playerModel.body`, `Z = +0.185F` (hoặc `+0.220F` khi đối xứng),
     * nghiêng chéo `roll = ±36°`, `pitch = +8° + 12° * sprintBlend`.
     * - Khi `swordInScabbard == true`: ẩn xương `blade` trên pass kiếm để **CHỈ
     * phần chuôi & chắn kiếm** nhô lên trên vai,
     * tuyệt đối không bao giờ lòi lưỡi trần xuyên qua chân!
     */
    public static void renderBackScabbard(ItemStack stack, PoseStack poseStack, MultiBufferSource bufferSource,
            int packedLight, int packedOverlay, boolean swordInScabbard, boolean leftShoulderMirror,
            float sprintBlend) {
        if (stack.isEmpty() || !stack.is(ModItems.NIGHT_SKY_BLADE)) {
            return;
        }
        int effectiveLight = computeNaturalWeaponLight(packedLight);
        NightSkyBladeGeoRenderer renderer = getOrCreateInstance();

        poseStack.pushPose();
        poseStack.translate(leftShoulderMirror ? +0.26F : -0.26F, 0.13F, leftShoulderMirror ? +0.220F : +0.185F);
        poseStack.mulPose(Axis.ZP.rotationDegrees(leftShoulderMirror ? +36.0F : -36.0F));
        poseStack.mulPose(
                Axis.XP.rotationDegrees(+14.0F + 12.0F * net.minecraft.util.Mth.clamp(sprintBlend, 0.0F, 1.0F)));
        poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
        // Đồng bộ bao kiếm sau lưng: giữ nguyên độ rộng/dày (1.0F) và co riêng trục chiều dài Y = 0.72F trước các phép xoay!
        poseStack.scale(BACK_SCABBARD_SCALE, BACK_SCABBARD_SCALE * BACK_SCABBARD_LENGTH_MULT, BACK_SCABBARD_SCALE);
        poseStack.translate(0.0F, -4.4F / 16.0F, 0.0F);

        poseStack.pushPose();
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        renderer.renderVariant(stack, ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                poseStack, bufferSource, effectiveLight, packedOverlay, Variant.SCABBARD, false);
        poseStack.popPose();

        if (swordInScabbard) {
            poseStack.pushPose();
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            renderer.renderVariant(stack, ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                    poseStack, bufferSource, effectiveLight, packedOverlay, Variant.SWORD, true);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    /** Legacy 6-arg alias delegating cleanly with sprint = 0. */
    public static void renderBackScabbard(ItemStack stack, PoseStack poseStack, MultiBufferSource bufferSource,
            int packedLight, int packedOverlay, boolean swordInScabbard, boolean leftShoulderMirror) {
        renderBackScabbard(stack, poseStack, bufferSource, packedLight, packedOverlay, swordInScabbard,
                leftShoulderMirror, 0.0F);
    }

    /** Legacy alias delegating cleanly to {@link #renderBackScabbard}. */
    public static void renderHipScabbard(@Nullable Player player, ItemStack stack,
            PoseStack poseStack, MultiBufferSource bufferSource,
            int packedLight, int packedOverlay, float partialTicks,
            boolean swordInScabbard, boolean rightHipMirror) {
        renderBackScabbard(stack, poseStack, bufferSource, packedLight, packedOverlay, swordInScabbard, rightHipMirror,
                0.0F);
    }

    @Override
    public void preRender(PoseStack poseStack, NightSkyBladeItem animatable, BakedGeoModel model,
            @Nullable MultiBufferSource bufferSource, @Nullable VertexConsumer buffer, boolean isReRender,
            float partialTick, int packedLight, int packedOverlay, int colour) {
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender,
                partialTick, packedLight, packedOverlay, colour);
        model.getBone("blade").ifPresent(bone -> bone.setHidden(this.hideSheathedBladeBone));
    }

    private void renderVariant(ItemStack stack, ItemDisplayContext transformType, PoseStack poseStack,
            MultiBufferSource bufferSource, int packedLight, int packedOverlay,
            Variant variant) {
        renderVariant(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay, variant, false);
    }

    private void renderVariant(ItemStack stack, ItemDisplayContext transformType, PoseStack poseStack,
            MultiBufferSource bufferSource, int packedLight, int packedOverlay,
            Variant variant, boolean hideBlade) {
        Variant prev = this.activeVariant;
        boolean prevHide = this.hideSheathedBladeBone;
        this.activeVariant = variant;
        this.hideSheathedBladeBone = hideBlade;
        try {
            super.renderByItem(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay);
            if (variant == Variant.SWORD && !hideBlade && currentRenderEntityId != -1) {
                com.abyssalrpg.client.renderer.vfx.KiritoVfxRenderer.renderIncarnationBladeAura(
                        poseStack, bufferSource, currentRenderEntityId, 0.22F, 2.20F, 0.088F);
            }
        } finally {
            this.activeVariant = prev;
            this.hideSheathedBladeBone = prevHide;
        }
    }

    /**
     * `AutoGlowingGeoLayer` bật pass ánh kim mép sắc mảnh (`night_sky_blade_glowmask.png`)
     * CHỈ trên lưỡi kiếm (`Variant.SWORD`) để tạo đường phản quang sắc nét như bản 3D Sketchfab,
     * đồng thời bỏ qua hoàn toàn trên vỏ kiếm (`Variant.SCABBARD`).
     */
    private static final class NightSkyEmissiveLayer extends AutoGlowingGeoLayer<NightSkyBladeItem> {
        NightSkyEmissiveLayer(GeoRenderer<NightSkyBladeItem> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, NightSkyBladeItem animatable, BakedGeoModel bakedModel,
                @Nullable RenderType renderType, MultiBufferSource bufferSource, @Nullable VertexConsumer buffer,
                float partialTick, int packedLight, int packedOverlay) {
            if (this.getRenderer() instanceof NightSkyBladeGeoRenderer ns && ns.getActiveVariant() == Variant.SCABBARD) {
                return;
            }
            super.render(poseStack, animatable, bakedModel, renderType, bufferSource, buffer,
                    partialTick, packedLight, packedOverlay);
        }
    }
}
