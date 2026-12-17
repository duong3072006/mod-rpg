package com.abyssalrpg.client.renderer;

import com.abyssalrpg.client.model.AncientGemBowGeoModel;
import com.abyssalrpg.item.AncientGemBowItem;
import com.abyssalrpg.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib 3D Item Renderer for **Ancient Gem Recurve Bow (`abyssalrpg:ancient_gem_bow`)**:
 * - Single source of truth for transforms (item display JSON is identity, zero double-transforms).
 * - Model space (`ancient_gem_bow.geo.json`): `+Y` = upper limb, `+Z` = bow belly & arrow direction,
 *   `-Z` = bowstring pull direction, leather grip center = `(0.0, 8.0, +3.825)`.
 * - **F5 (Third-Person):**
 *   - Idle (`arm.xRot = 0`): `Rx(+70°) * Ry(180°)` — upright natural archer carry, fist wrapped dead-center on grip,
 *     upper limb clear of shoulder, lower limb clear of ground.
 *   - Drawing (`ArmPose.BOW_AND_ARROW`, `arm.xRot = -90°`): `Ry(180°)` — upright vertical aiming pose pointing straight forward!
 * - **F1 (First-Person):**
 *   - Idle: `Ry(180° + side*14°) * Rx(-12°) * Rz(side*-8°)` — bow front faces forward (`-Z`), sleek lower-right carry.
 *   - Drawing: Cleanly cancels vanilla 2D-bow `case BOW` twist/Z-stretch and presents an aligned 3D ranger aim pose
 *     pointing the blazing arrow straight toward the crosshair `+`.
 * - **100% Static GUI / Hotbar / Fixed / Ground Lock:** Classic 45° diagonal bow silhouette with all bone transforms reset.
 */
public final class AncientGemBowGeoRenderer extends GeoItemRenderer<AncientGemBowItem> {
    private static final float GRIP_Y = 8.0F / 16.0F;
    private static final float GRIP_Z = 3.825F / 16.0F;
    private static final float GUI_MID_Z = 3.7F / 16.0F;

    private static int currentRenderEntityId = -1;

    private boolean activeUsingBow = false;
    private float activeDrawProgress = 0.0F;
    private float activeAgeTicks = 0.0F;
    private boolean staticPerspective = false;

    public AncientGemBowGeoRenderer() {
        super(new AncientGemBowGeoModel());
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    public static void setCurrentRenderEntityId(int entityId) {
        currentRenderEntityId = entityId;
    }

    @Override
    public RenderType getRenderType(AncientGemBowItem animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext transformType, PoseStack poseStack,
                             MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        this.staticPerspective = (transformType == ItemDisplayContext.GUI
                || transformType == ItemDisplayContext.FIXED
                || transformType == ItemDisplayContext.GROUND
                || transformType == ItemDisplayContext.HEAD
                || transformType == ItemDisplayContext.NONE);

        Minecraft mc = Minecraft.getInstance();
        float pt = mc.getTimer().getGameTimeDeltaPartialTick(true);
        this.activeAgeTicks = (mc.level != null ? (mc.level.getGameTime() & 0xFFFFL) : 0L) + pt;

        Player activeHolder = resolveActiveDrawingPlayer(stack, transformType);
        this.activeUsingBow = (activeHolder != null);
        if (activeHolder != null) {
            float usedTicks = (stack.getUseDuration(activeHolder) - activeHolder.getUseItemRemainingTicks()) + pt;
            this.activeDrawProgress = Mth.clamp(usedTicks / 20.0F, 0.0F, 1.0F);
        } else {
            this.activeDrawProgress = 0.0F;
        }

        poseStack.pushPose();
        if (transformType == ItemDisplayContext.GUI) {
            // Classic 45° diagonal bow icon: golden/cyan belly arching top-right, white string bottom-left
            poseStack.translate(0.5F, 0.5F, 0.5F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(45.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(82.0F));
            poseStack.scale(0.56F, 0.56F, 0.56F);
            poseStack.translate(0.0F, -GRIP_Y, -GUI_MID_Z);
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            super.renderByItem(stack, transformType, poseStack, bufferSource, LightTexture.FULL_BRIGHT, packedOverlay);
        } else if (transformType == ItemDisplayContext.FIXED) {
            poseStack.translate(0.5F, 0.5F, 0.5F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(45.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
            poseStack.scale(0.60F, 0.60F, 0.60F);
            poseStack.translate(0.0F, -GRIP_Y, -GUI_MID_Z);
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            super.renderByItem(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay);
        } else if (transformType == ItemDisplayContext.GROUND) {
            poseStack.translate(0.5F, 0.5F, 0.5F);
            poseStack.translate(0.0F, 0.14F, 0.0F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(14.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
            poseStack.scale(0.46F, 0.46F, 0.46F);
            poseStack.translate(0.0F, -GRIP_Y, -GUI_MID_Z);
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            super.renderByItem(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay);
        } else if (transformType.firstPerson()) {
            boolean isLeft = (transformType == ItemDisplayContext.FIRST_PERSON_LEFT_HAND);
            float side = isLeft ? -1.0F : 1.0F;
            poseStack.translate(0.5F, 0.5F, 0.5F);

            if (activeHolder != null) {
                // Cancel vanilla ItemInHandRenderer 2D-bow rotations & Z-stretch so our 3D bow aims cleanly straight forward!
                float f = (float) stack.getUseDuration(activeHolder)
                        - ((float) activeHolder.getUseItemRemainingTicks() - pt + 1.0F);
                float g = f / 20.0F;
                g = Mth.clamp((g * g + g * 2.0F) / 3.0F, 0.0F, 1.0F);

                poseStack.mulPose(Axis.YP.rotationDegrees(side * 45.0F));
                poseStack.scale(1.0F, 1.0F, 1.0F / (1.0F + g * 0.2F));
                poseStack.translate(0.0F, 0.0F, -g * 0.04F);
                poseStack.mulPose(Axis.ZP.rotationDegrees(side * 9.785F));
                poseStack.mulPose(Axis.YP.rotationDegrees(side * -35.3F));
                poseStack.mulPose(Axis.XP.rotationDegrees(13.935F));

                // Heroic 3D archer draw pose in pure Camera Space + vanilla-style bowstring tension vibration!
                float tension = 1.0F - (1.0F - this.activeDrawProgress) * (1.0F - this.activeDrawProgress);
                float vibX = 0.0F;
                float vibY = 0.0F;
                float vibRoll = 0.0F;
                if (g > 0.1F) {
                    float vibAmp = (g - 0.1F) * (activeHolder.isShiftKeyDown() ? 1.35F : 1.0F);
                    vibY = Mth.sin((f - 0.1F) * 1.35F) * 0.0055F * vibAmp;
                    vibX = Mth.cos((f - 0.1F) * 1.85F) * 0.0020F * vibAmp;
                    vibRoll = Mth.sin((f - 0.1F) * 1.50F) * 0.45F * vibAmp;
                }
                poseStack.translate(side * (-0.04F * tension) + vibX,
                        0.08F + 0.03F * tension + vibY,
                        -0.10F + 0.05F * tension);
                poseStack.mulPose(Axis.YP.rotationDegrees(180.0F + side * 6.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(side * -10.0F + vibRoll));
                poseStack.scale(0.58F, 0.58F, 0.58F);
            } else {
                // Clean ergonomic F1 idle carry: bow front faces forward (-Z), white bowstring faces back (+Z)
                poseStack.translate(side * -0.06F, 0.08F, -0.06F);
                poseStack.mulPose(Axis.YP.rotationDegrees(180.0F + side * 14.0F));
                poseStack.mulPose(Axis.XP.rotationDegrees(-12.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(side * -8.0F));
                poseStack.scale(0.56F, 0.56F, 0.56F);
            }

            poseStack.translate(0.0F, -GRIP_Y, -GRIP_Z);
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            super.renderByItem(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay);
        } else {
            // Third-person F5 (right & left hand):
            // Hand basis: IDLE (arm down) -> +Y=FWD, +Z=UP; BOW_AND_ARROW (arm raised -90°) -> +Y=UP, -Z=FWD!
            poseStack.translate(0.5F, 0.5F, 0.5F);
            if (this.activeUsingBow) {
                // Aiming/Drawing: arm is raised horizontally forward -> Ry(180°) stands bow upright facing straight forward!
                poseStack.translate(0.0F, 0.02F, -0.02F);
                poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
                poseStack.scale(0.70F, 0.70F, 0.70F);
            } else {
                // Idle carry matching vanilla bow stance: upper limb forward & slightly up (+18°), lower limb tucked behind hip, belly down-forward!
                poseStack.translate(0.0F, 0.02F, -0.02F);
                poseStack.mulPose(Axis.XP.rotationDegrees(18.0F));
                poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
                poseStack.scale(0.58F, 0.58F, 0.58F);
            }
            poseStack.translate(0.0F, -GRIP_Y, -GRIP_Z);
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            super.renderByItem(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay);
        }
        poseStack.popPose();
    }

    @Nullable
    private Player resolveActiveDrawingPlayer(ItemStack stack, ItemDisplayContext context) {
        if (this.staticPerspective) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        Player holder = null;
        if (context.firstPerson()) {
            holder = mc.player;
        } else if (mc.level != null && currentRenderEntityId != -1) {
            Entity e = mc.level.getEntity(currentRenderEntityId);
            if (e instanceof Player p) {
                holder = p;
            }
        }
        if (holder == null || !holder.isUsingItem() || holder.getUseItemRemainingTicks() <= 0) {
            return null;
        }
        ItemStack useItem = holder.getUseItem();
        if (!useItem.is(ModItems.ANCIENT_GEM_BOW)) {
            return null;
        }
        // Only animate the exact hand that is actively drawing this bow (supports both Right & Left main-arm!)
        boolean isLeftContext = (context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND);
        boolean mainIsLeft = (holder.getMainArm() == HumanoidArm.LEFT);
        InteractionHand contextHand = (isLeftContext == mainIsLeft) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        if (holder.getUsedItemHand() != contextHand) {
            return null;
        }
        if (useItem != stack
                && !(contextHand == InteractionHand.MAIN_HAND && holder.getMainHandItem() == stack)
                && !(contextHand == InteractionHand.OFF_HAND && holder.getOffhandItem() == stack)) {
            return null;
        }
        return holder;
    }

    private static void resetBoneRecursive(GeoBone bone) {
        var snap = bone.getInitialSnapshot();
        if (snap != null) {
            bone.setRotX(snap.getRotX());
            bone.setRotY(snap.getRotY());
            bone.setRotZ(snap.getRotZ());
            bone.setPosX(snap.getOffsetX());
            bone.setPosY(snap.getOffsetY());
            bone.setPosZ(snap.getOffsetZ());
            bone.setScaleX(snap.getScaleX());
            bone.setScaleY(snap.getScaleY());
            bone.setScaleZ(snap.getScaleZ());
        }
        bone.setHidden(false);
        for (GeoBone child : bone.getChildBones()) {
            resetBoneRecursive(child);
        }
    }

    @Override
    public void preRender(PoseStack poseStack, AncientGemBowItem animatable, BakedGeoModel model,
                          @Nullable MultiBufferSource bufferSource, @Nullable VertexConsumer buffer, boolean isReRender,
                          float partialTick, int packedLight, int packedOverlay, int colour) {
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender,
                partialTick, packedLight, packedOverlay, colour);

        // Always reset to clean static snapshot in GUI / Fixed / Ground (100% Static Hotbar Lock!)
        if (this.staticPerspective) {
            for (GeoBone top : model.topLevelBones()) {
                resetBoneRecursive(top);
            }
            model.getBone("upper_flame_wing").ifPresent(b -> b.setHidden(true));
            model.getBone("lower_flame_wing").ifPresent(b -> b.setHidden(true));
            model.getBone("arrow_nocked").ifPresent(b -> b.setHidden(true));
            return;
        }

        float draw = this.activeDrawProgress;
        boolean drawing = this.activeUsingBow && (draw > 0.005F);
        float tension = 1.0F - (1.0F - draw) * (1.0F - draw);

        float limbDeg = 14.0F * tension;
        float limbRad = limbDeg * Mth.DEG_TO_RAD;
        float c = Mth.cos(limbRad);
        float s = Mth.sin(limbRad);

        // Exact flexed nock tracking (matching BuildAncientGemBowAssets.java)
        float uRelY = +12.5F;
        float uRelZ = -4.9F;
        float uNewY = 12.0F + (uRelY * c + uRelZ * s);
        float uNewZ = 4.4F + (-uRelY * s + uRelZ * c);
        float uPosY = uNewY - 24.5F;
        float uPosZ = uNewZ - (-0.5F);
        float lNewY = 16.0F - uNewY;
        float lPosY = lNewY - (-8.5F);
        float lPosZ = uNewZ - (-0.5F);

        float stringCenterZ = Mth.lerp(tension, -0.5F, -10.0F);
        float dyU = 8.0F - uNewY;
        float dzU = stringCenterZ - uNewZ;
        float lenU = Mth.sqrt(dyU * dyU + dzU * dzU);
        float scaleU = lenU / 16.5F;
        float strPitchRad = (float) Math.atan2(-dzU, -dyU);

        // 1. Limb Flexing (`upper_limb` & `lower_limb`)
        model.getBone("upper_limb").ifPresent(b -> b.setRotX(-limbRad));
        model.getBone("lower_limb").ifPresent(b -> b.setRotX(+limbRad));

        // 2. Articulated V-Bent Bowstring (`bowstring_upper` & `bowstring_lower`)
        model.getBone("bowstring_upper").ifPresent(b -> {
            b.setPosY(uPosY);
            b.setPosZ(uPosZ);
            b.setRotX(+strPitchRad);
            b.setScaleY(scaleU);
        });
        model.getBone("bowstring_lower").ifPresent(b -> {
            b.setPosY(lPosY);
            b.setPosZ(lPosZ);
            b.setRotX(-strPitchRad);
            b.setScaleY(scaleU);
        });

        // 3. Draw-Only Style A Phoenix Feather-Flame Wings (`upper_flame_wing` & `lower_flame_wing`)
        float flamePop = drawing ? Mth.clamp(draw / 0.35F, 0.0F, 1.0F) : 0.0F;
        float flameGrow = drawing ? Mth.lerp(flamePop, 0.32F, 0.72F) + 0.36F * tension : 0.0F;
        float flicker = drawing ? (1.0F + 0.065F * Mth.sin(this.activeAgeTicks * 0.55F)) : 0.0F;
        float wingScale = flameGrow * flicker;
        float wingFlutterRad = drawing ? (Mth.sin(this.activeAgeTicks * 0.42F) * 2.6F * Mth.DEG_TO_RAD) : 0.0F;

        model.getBone("upper_flame_wing").ifPresent(b -> {
            b.setHidden(!drawing);
            b.setScaleX(wingScale);
            b.setScaleY(wingScale);
            b.setScaleZ(wingScale);
            b.setRotX(wingFlutterRad);
        });
        model.getBone("lower_flame_wing").ifPresent(b -> {
            b.setHidden(!drawing);
            b.setScaleX(wingScale);
            b.setScaleY(wingScale);
            b.setScaleZ(wingScale);
            b.setRotX(-wingFlutterRad);
        });

        // 4. Draw-Only Blazing Crystal Arrow (`arrow_nocked`) sliding smoothly with the drawn string
        float arrowShiftZ = stringCenterZ - (-0.5F);
        model.getBone("arrow_nocked").ifPresent(b -> {
            b.setHidden(!drawing);
            b.setPosZ(arrowShiftZ);
            b.setScaleX(drawing ? 1.0F : 0.0F);
            b.setScaleY(drawing ? 1.0F : 0.0F);
            b.setScaleZ(drawing ? 1.0F : 0.0F);
        });
    }
}
