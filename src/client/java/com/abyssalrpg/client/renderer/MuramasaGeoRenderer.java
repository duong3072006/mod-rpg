package com.abyssalrpg.client.renderer;

import com.abyssalrpg.AbyssalRpgMod;
import com.abyssalrpg.client.anim.DualBladeAnimState;
import com.abyssalrpg.client.anim.MuramasaAnimManager;
import com.abyssalrpg.client.model.MuramasaGeoModel;
import com.abyssalrpg.client.model.MuramasaGeoModel.Variant;
import com.abyssalrpg.combat.MuramasaMoveType;
import com.abyssalrpg.item.MuramasaItem;
import com.abyssalrpg.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * GeckoLib 4.8.3 GeoItemRenderer cho **Yêu Đao Muramasa Katana & Vỏ Kiếm Rồng Đỏ (Saya)**
 * đồng bộ 1:1 kiến trúc Camera-Space Quaternion Slerp, cánh tay skin thật góc nhìn thứ nhất & vỏ đeo hông trái
 * của **Damascus Katana (`KatanaItemRenderer`)**:
 * - Căn trục 1:1: xoay `RotY(180°)` + scale `0.904F` / `0.912F` đưa cạnh lưỡi vàng phát sáng (`-Z`) của `muramasa.geo.json`
 *   về đúng trục `+Z` lưỡi sắc & đồng trục 100% bên trong vỏ rồng đỏ (`muramasa_scabbard.geo.json`)!
 * - Cắt mặt phẳng Y theo cube (`renderCube`) giúp lưỡi đen-vàng rút/tra mượt khỏi miệng vỏ Koiguchi mà không xuyên thành vỏ!
 */
public final class MuramasaGeoRenderer extends GeoItemRenderer<MuramasaItem> {
    private static final ResourceLocation GUI_ICON = AbyssalRpgMod.id("textures/item/muramasa.png");
    private static final RenderType GUI_ICON_TYPE = RenderType.entityTranslucent(GUI_ICON);
    private static final RenderType CUTOUT_KATANA_TYPE = RenderType.entityCutoutNoCull(MuramasaGeoModel.TEX_KATANA);
    private static final RenderType CUTOUT_SCAB_TYPE = RenderType.entityCutoutNoCull(MuramasaGeoModel.TEX_SCABBARD);
    private static final RenderType EYES_KATANA_TYPE = RenderType.eyes(MuramasaGeoModel.GLOW_KATANA);
    private static final RenderType EYES_SCAB_TYPE = RenderType.eyes(MuramasaGeoModel.GLOW_SCABBARD);

    // --- Exact 1:1 Axis Alignment Constants (Verified vs katana_mesh.json!) ---
    // Sword: Pommel Y=-0.286, Tsuba Y=+0.2185, Tip Y=+1.5966, Yellow Sharp Edge -> +Z, Sori Curve -> -Z
    private static final float SWORD_SCALE = 0.904F;
    private static final float SWORD_OFFSET_Y = +0.040F;
    private static final float SWORD_OFFSET_Z = +0.020F;
    private static final float TSUBA_DAMASCUS_Y = 0.2185F;

    // Scabbard: Koiguchi Mouth Y=+0.2185 (flush with Tsuba!), Kojiri Tail Y=+1.6578, Coaxial Sori Curve -> -Z
    private static final float SCAB_SCALE = 0.912F;
    private static final float SCAB_OFFSET_Y = +0.365F;
    private static final float SCAB_OFFSET_Z = +0.020F;

    // --- Exact Camera-Space Quaternions (1:1 Damascus Katana, +Y = tip, +Z = glowing yellow cutting edge!) ---
    private static final Quaternionf Q_SHEATH_IDLE = new Quaternionf(+0.94754F, -0.28275F, -0.11662F, +0.09286F);
    private static final Quaternionf Q_DRAWN_IDLE  = new Quaternionf(+0.00015F, +0.90920F, -0.30747F, -0.28074F);

    // Hit 1: Draw Slash Left -> Right slightly upward (0.40s / 8 ticks)
    private static final Quaternionf Q_H1_UNLOCK   = new Quaternionf(+0.29747F, -0.25843F, -0.89588F, -0.20522F);
    private static final Quaternionf Q_H1_CLEAR    = new Quaternionf(+0.65257F, -0.70178F, +0.15511F, -0.23999F);
    private static final Quaternionf Q_H1_MID      = new Quaternionf(+0.38858F, -0.59547F, +0.26280F, -0.65220F);
    private static final Quaternionf Q_H1_END      = new Quaternionf(+0.17951F, -0.20889F, +0.53629F, -0.79783F);

    // Hit 2: Downward Diagonal Top-Right -> Bottom-Left (0.35s / 7 ticks)
    private static final Quaternionf Q_H2_WIND     = new Quaternionf(+0.24939F, +0.91555F, -0.13508F, -0.28519F);
    private static final Quaternionf Q_H2_MID      = new Quaternionf(-0.00206F, +0.81411F, -0.42450F, -0.39626F);
    private static final Quaternionf Q_H2_END      = new Quaternionf(-0.07387F, +0.35836F, -0.79655F, -0.48128F);

    // Hit 3: Upward Diagonal Bottom-Left -> Top-Right (0.35s / 7 ticks)
    private static final Quaternionf Q_H3_DIP      = new Quaternionf(-0.81876F, +0.48884F, +0.00207F, +0.30111F);
    private static final Quaternionf Q_H3_MID      = new Quaternionf(-0.52836F, +0.55857F, -0.02306F, +0.63899F);
    private static final Quaternionf Q_H3_END      = new Quaternionf(-0.15731F, +0.16071F, -0.30866F, +0.92420F);

    // Hit 4: Overhead Vertical Finisher Slam (0.55s / 11 ticks)
    private static final Quaternionf Q_H4_HIGH     = new Quaternionf(+0.03351F, +0.96435F, +0.26080F, -0.02976F);
    private static final Quaternionf Q_H4_MID      = new Quaternionf(-0.03535F, +0.88769F, -0.45729F, -0.04058F);
    private static final Quaternionf Q_H4_IMPACT   = new Quaternionf(-0.03856F, +0.46348F, -0.87749F, -0.11713F);

    // Chiburi & Sheathe (0.90s / 18 ticks, Roll 180° edge-UP Noto!)
    private static final Quaternionf Q_CHIB_TEMPLE = new Quaternionf(-0.01777F, +0.87456F, -0.31368F, +0.36936F);
    private static final Quaternionf Q_CHIB_FLICK  = new Quaternionf(+0.03581F, +0.27465F, -0.83028F, +0.48365F);
    private static final Quaternionf Q_NOTO_GUIDE  = new Quaternionf(+0.28673F, -0.42944F, -0.78607F, -0.33979F);
    private static final Quaternionf Q_NOTO_ALIGN  = new Quaternionf(+0.29747F, -0.25843F, -0.89588F, -0.20522F);

    // Skills: Iaijutsu Blink & Blood Oath Raise
    private static final Quaternionf Q_IAIDO_BLINK = new Quaternionf(+0.78845F, +0.45594F, -0.41007F, -0.04805F);
    private static final Quaternionf Q_OATH_RAISE  = new Quaternionf(-0.18060F, +0.08484F, -0.37005F, +0.90733F);

    private static int currentRenderEntityId = -1;
    private static @Nullable MuramasaGeoRenderer instance;

    private Variant activeVariant = Variant.KATANA;
    private boolean awakenedActive = false;
    private float glowBoost = 0.0F;
    private float clipMaxGeoY = 10.0F;

    public MuramasaGeoRenderer() {
        super(new MuramasaGeoModel());
        this.addRenderLayer(new MuramasaEmissiveLayer(this));
        instance = this;
    }

    private static MuramasaGeoRenderer getOrCreateInstance() {
        if (instance == null) {
            instance = new MuramasaGeoRenderer();
        }
        return instance;
    }

    public static void setCurrentRenderEntityId(int entityId) {
        currentRenderEntityId = entityId;
    }

    public Variant getActiveVariant() {
        return this.activeVariant;
    }

    public boolean isAwakenedActive() {
        return this.awakenedActive;
    }

    public float getGlowBoost() {
        return this.glowBoost;
    }

    @Override
    public RenderType getRenderType(MuramasaItem animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        if (MuramasaGeoModel.TEX_KATANA.equals(texture)) return CUTOUT_KATANA_TYPE;
        if (MuramasaGeoModel.TEX_SCABBARD.equals(texture)) return CUTOUT_SCAB_TYPE;
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override
    public void renderCube(PoseStack poseStack, GeoCube cube, VertexConsumer buffer,
                           int packedLight, int packedOverlay, int colour) {
        if (this.clipMaxGeoY < 2.0F && this.activeVariant == Variant.KATANA) {
            float minY = Float.POSITIVE_INFINITY;
            for (GeoQuad quad : cube.quads()) {
                if (quad == null) {
                    continue;
                }
                for (GeoVertex v : quad.vertices()) {
                    float vy = v.position().y();
                    if (vy < minY) {
                        minY = vy;
                    }
                }
            }
            if (minY > this.clipMaxGeoY) {
                return;
            }
        }
        super.renderCube(poseStack, cube, buffer, packedLight, packedOverlay, colour);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext transformType, PoseStack poseStack,
                             MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        if (transformType == ItemDisplayContext.GUI) {
            renderCrispGuiIcon(stack, poseStack, bufferSource);
            return;
        }
        boolean awakened = MuramasaItem.isAwakened(stack);

        if (transformType == ItemDisplayContext.GROUND
                || transformType == ItemDisplayContext.FIXED
                || transformType == ItemDisplayContext.HEAD
                || transformType == ItemDisplayContext.NONE) {
            poseStack.pushPose();
            poseStack.translate(0.5F, 0.42F, 0.5F);
            poseStack.scale(0.95F, 0.95F, 0.95F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-16.0F));
            renderAlignedSword(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay, awakened, 0.0F, 10.0F);
            poseStack.pushPose();
            poseStack.translate(0.0F, 0.0F, -0.09F);
            renderAlignedScabbard(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay, awakened, 0.0F);
            poseStack.popPose();
            poseStack.popPose();
            return;
        }

        boolean isFirstPerson = (transformType == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                || transformType == ItemDisplayContext.FIRST_PERSON_LEFT_HAND);
        boolean isLeftHand = (transformType == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || transformType == ItemDisplayContext.FIRST_PERSON_LEFT_HAND);

        int entityId = currentRenderEntityId;
        if (entityId == -1) {
            var lp = Minecraft.getInstance().player;
            if (lp != null && (isFirstPerson || lp.getMainHandItem().is(ModItems.MURAMASA))) {
                entityId = lp.getId();
            }
        }

        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        float boost = (entityId != -1) ? MuramasaAnimManager.getGlowBoost(entityId, partialTick) : 0.0F;
        float drawBlend = (entityId != -1) ? MuramasaAnimManager.getDrawBlend(entityId, partialTick) : 0.0F;

        int blk = Math.max(LightTexture.block(packedLight), (boost > 0.2F || awakened) ? 14 : 11);
        int sky = Math.max(LightTexture.sky(packedLight), 13);
        int effectiveLight = LightTexture.pack(blk, sky);

        if (isFirstPerson) {
            renderFirstPersonMuramasa(stack, transformType, entityId, isLeftHand, partialTick, drawBlend, awakened, boost,
                    poseStack, bufferSource, effectiveLight, packedLight, packedOverlay);
            return;
        }

        // Góc nhìn thứ 3 (F5): 1:1 Damascus Katana!
        float revealFrac = (!isLeftHand && entityId != -1)
                ? MuramasaAnimManager.getBladeRevealFraction(entityId, partialTick)
                : 1.0F;
        boolean gradualDraw = revealFrac < 0.995F;
        float revealMaxY = gradualDraw ? (TSUBA_DAMASCUS_Y + revealFrac * 1.44F) : 10.0F;
        boolean showHandScabbard = !isLeftHand && (gradualDraw || drawBlend < 0.72F);

        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        renderAlignedSword(stack, transformType, poseStack, bufferSource, effectiveLight, packedOverlay, awakened, boost, revealMaxY);
        if (showHandScabbard) {
            poseStack.pushPose();
            float scabOffset = gradualDraw ? (revealFrac * 1.44F) : (drawBlend * 1.45F);
            poseStack.translate(0.0F, +scabOffset, 0.0F);
            renderAlignedScabbard(stack, transformType, poseStack, bufferSource, effectiveLight, packedOverlay, awakened, boost);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    private void renderFirstPersonMuramasa(ItemStack stack, ItemDisplayContext transformType,
                                           int entityId, boolean isLeftHand, float partialTick,
                                           float drawBlend, boolean awakened, float boost,
                                           PoseStack poseStack, MultiBufferSource bufferSource,
                                           int effectiveLight, int armLight, int packedOverlay) {
        float alpha = (entityId != -1) ? MuramasaAnimManager.getActionProgress(entityId, partialTick) : 0.0F;
        MuramasaMoveType move = (entityId != -1) ? MuramasaAnimManager.getMoveType(entityId) : MuramasaMoveType.COMBO_1;
        float sprint = (entityId != -1) ? MuramasaAnimManager.getSprintBlend(entityId, partialTick) : 0.0F;

        // 1) HIT 1: Rút kiếm chém lướt ngang hơi chếch lên Trái -> Phải (1:1 Damascus HIT_1_DRAW)
        if (alpha > 0.001F && (move == MuramasaMoveType.COMBO_1 || move == MuramasaMoveType.DRAW_STANCE) && !isLeftHand) {
            boolean fromSheathed = (entityId != -1) && MuramasaAnimManager.isHit1FromSheathed(entityId);
            float ihx, ihy, ihz, isc = 0.96F;
            Quaternionf swordQ = new Quaternionf();
            float scabDrop = fromSheathed ? 0.0F : 1.0F;

            if (alpha < 0.30F) {
                float u = DualBladeAnimState.easeOutCubic(alpha / 0.30F);
                ihx = Mth.lerp(u, fromSheathed ? -0.52F : 0.56F, -0.46F);
                ihy = Mth.lerp(u, fromSheathed ? -0.28F : -0.66F, -0.26F);
                ihz = Mth.lerp(u, fromSheathed ? -0.66F : -0.82F, -0.68F);
                slerpShortest(fromSheathed ? Q_SHEATH_IDLE : Q_DRAWN_IDLE, Q_H1_UNLOCK, u, swordQ);
            } else if (alpha < 0.45F) {
                float u = easeOutExpo((alpha - 0.30F) / 0.15F);
                ihx = Mth.lerp(u, -0.46F, -0.14F);
                ihy = Mth.lerp(u, -0.26F, -0.14F);
                ihz = Mth.lerp(u, -0.68F, -0.78F);
                slerpShortest(Q_H1_UNLOCK, Q_H1_CLEAR, u, swordQ);
                scabDrop = fromSheathed ? Mth.lerp(u, 0.0F, 0.85F) : 1.0F;
            } else if (alpha < 0.60F) {
                float s = easeOutExpo((alpha - 0.45F) / 0.15F);
                if (s < 0.5F) {
                    float u = s * 2.0F;
                    ihx = Mth.lerp(u, -0.14F, +0.08F);
                    ihy = Mth.lerp(u, -0.14F, -0.32F);
                    ihz = Mth.lerp(u, -0.78F, -0.84F);
                    slerpShortest(Q_H1_CLEAR, Q_H1_MID, u, swordQ);
                } else {
                    float u = (s - 0.5F) * 2.0F;
                    ihx = Mth.lerp(u, +0.08F, +0.46F);
                    ihy = Mth.lerp(u, -0.32F, -0.22F);
                    ihz = Mth.lerp(u, -0.84F, -0.80F);
                    slerpShortest(Q_H1_MID, Q_H1_END, u, swordQ);
                }
                scabDrop = 1.0F;
            } else if (alpha < 0.85F) {
                ihx = +0.46F;
                ihy = -0.22F;
                ihz = -0.80F;
                swordQ.set(Q_H1_END);
                scabDrop = 1.0F;
            } else {
                float u = DualBladeAnimState.easeInOutCubic((alpha - 0.85F) / 0.15F);
                ihx = Mth.lerp(u, +0.46F, 0.56F);
                ihy = Mth.lerp(u, -0.22F, -0.66F);
                ihz = Mth.lerp(u, -0.80F, -0.82F);
                isc = Mth.lerp(u, 0.96F, 1.00F);
                slerpShortest(Q_H1_END, Q_DRAWN_IDLE, u, swordQ);
                scabDrop = 1.0F;
            }

            poseStack.pushPose();
            poseStack.translate(0.5F - 0.56F, 0.5F + 0.52F, 0.5F + 0.72F);

            if (fromSheathed && scabDrop < 0.85F) {
                float sx = (alpha < 0.30F) ? ihx : (-0.46F - scabDrop * 0.36F);
                float sy = (alpha < 0.30F) ? ihy : (-0.26F - scabDrop * 0.42F);
                float sz = (alpha < 0.30F) ? ihz : -0.68F;
                Quaternionf scabQ = (alpha < 0.30F) ? swordQ : Q_H1_UNLOCK;
                poseStack.pushPose();
                poseStack.translate(sx, sy, sz);
                poseStack.mulPose(scabQ);
                poseStack.scale(0.96F, 0.96F, 0.96F);
                renderAlignedScabbard(stack, transformType, poseStack, bufferSource, effectiveLight, packedOverlay, awakened, boost);
                poseStack.popPose();
                renderFirstPersonPlayerArm(poseStack, bufferSource, entityId, true,
                        sx, sy, sz, 0.96F, +0.40F, scabQ, armLight, Mth.clamp(scabDrop * 1.15F, 0.0F, 1.0F));
            }

            float revealFrac = (entityId != -1) ? MuramasaAnimManager.getBladeRevealFraction(entityId, partialTick) : 1.0F;
            float revealMaxY = (revealFrac >= 0.995F) ? 10.0F : (TSUBA_DAMASCUS_Y + revealFrac * 1.44F);
            poseStack.pushPose();
            poseStack.translate(ihx, ihy, ihz);
            poseStack.mulPose(swordQ);
            poseStack.scale(isc, isc, isc);
            renderAlignedSword(stack, transformType, poseStack, bufferSource, effectiveLight, packedOverlay, awakened, 1.0F, revealMaxY);
            poseStack.popPose();

            float retract = (alpha > 0.88F) ? ((alpha - 0.88F) / 0.12F) : 0.0F;
            renderFirstPersonPlayerArm(poseStack, bufferSource, entityId, false,
                    ihx, ihy, ihz, isc, +0.06F, swordQ, armLight, retract);
            poseStack.popPose();
            return;
        }

        // 2) VẨY MÁU & TRA KIẾM VÀO VỎ (1:1 Damascus CHIBURI_NOTO, 0.90s / 18 ticks)
        if (alpha > 0.001F && move == MuramasaMoveType.CHIBURI_SHEATHE && !isLeftHand) {
            float chx, chy, chz, csc = 0.96F;
            Quaternionf swordQ = new Quaternionf();
            float scabVis;

            if (alpha < 0.089F) {
                float u = DualBladeAnimState.easeOutCubic(alpha / 0.089F);
                chx = Mth.lerp(u, 0.56F, 0.44F);
                chy = Mth.lerp(u, -0.66F, -0.06F);
                chz = Mth.lerp(u, -0.82F, -0.80F);
                slerpShortest(Q_DRAWN_IDLE, Q_CHIB_TEMPLE, u, swordQ);
                scabVis = 0.0F;
            } else if (alpha < 0.167F) {
                float flick = easeOutExpo((alpha - 0.089F) / 0.078F);
                chx = Mth.lerp(flick, 0.44F, 0.34F);
                chy = Mth.lerp(flick, -0.06F, -0.30F);
                chz = -0.80F;
                slerpShortest(Q_CHIB_TEMPLE, Q_CHIB_FLICK, flick, swordQ);
                scabVis = 0.0F;
            } else if (alpha < 0.278F) {
                chx = 0.34F;
                chy = -0.30F;
                chz = -0.80F;
                swordQ.set(Q_CHIB_FLICK);
                scabVis = 0.0F;
            } else if (alpha < 0.611F) {
                float u = DualBladeAnimState.easeInOutCubic((alpha - 0.278F) / 0.333F);
                chx = Mth.lerp(u, 0.34F, +0.24F);
                chy = Mth.lerp(u, -0.30F, -0.14F);
                chz = Mth.lerp(u, -0.80F, -0.76F);
                slerpShortest(Q_CHIB_FLICK, Q_NOTO_GUIDE, u, swordQ);
                scabVis = DualBladeAnimState.easeOutCubic(Mth.clamp((alpha - 0.34F) / 0.20F, 0.0F, 1.0F));
            } else if (alpha < 0.889F) {
                float push = DualBladeAnimState.easeInOutCubic((alpha - 0.611F) / 0.278F);
                chx = Mth.lerp(push, +0.24F, -0.43F);
                chy = Mth.lerp(push, -0.14F, -0.23F);
                chz = Mth.lerp(push, -0.76F, -0.68F);
                slerpShortest(Q_NOTO_GUIDE, Q_NOTO_ALIGN, push, swordQ);
                scabVis = 1.0F;
            } else {
                float lock = DualBladeAnimState.easeInOutCubic((alpha - 0.889F) / 0.111F);
                chx = Mth.lerp(lock, -0.43F, -0.52F);
                chy = Mth.lerp(lock, -0.23F, -0.28F);
                chz = Mth.lerp(lock, -0.68F, -0.66F);
                slerpShortest(Q_NOTO_ALIGN, Q_SHEATH_IDLE, lock, swordQ);
                scabVis = 1.0F;
            }

            poseStack.pushPose();
            poseStack.translate(0.5F - 0.56F, 0.5F + 0.52F, 0.5F + 0.72F);

            if (scabVis > 0.02F) {
                float sDrop = (1.0F - scabVis) * 0.42F;
                float sx = (alpha >= 0.889F) ? chx : (-0.46F - sDrop * 0.5F);
                float sy = (alpha >= 0.889F) ? chy : (-0.26F - sDrop);
                float sz = (alpha >= 0.889F) ? chz : -0.68F;
                Quaternionf scabQ = (alpha >= 0.889F) ? swordQ : Q_NOTO_ALIGN;
                poseStack.pushPose();
                poseStack.translate(sx, sy, sz);
                poseStack.mulPose(scabQ);
                poseStack.scale(0.96F, 0.96F, 0.96F);
                renderAlignedScabbard(stack, transformType, poseStack, bufferSource, effectiveLight, packedOverlay, awakened, boost);
                poseStack.popPose();
                float lRetract = Math.max(1.0F - scabVis, (alpha > 0.90F) ? ((alpha - 0.90F) / 0.10F) : 0.0F);
                renderFirstPersonPlayerArm(poseStack, bufferSource, entityId, true,
                        sx, sy, sz, 0.96F, +0.40F, scabQ, armLight, lRetract);
            }

            float revealFrac = (entityId != -1) ? MuramasaAnimManager.getBladeRevealFraction(entityId, partialTick) : 1.0F;
            float revealMaxY = (revealFrac >= 0.995F) ? 10.0F : (TSUBA_DAMASCUS_Y + revealFrac * 1.44F);
            poseStack.pushPose();
            poseStack.translate(chx, chy, chz);
            poseStack.mulPose(swordQ);
            poseStack.scale(csc, csc, csc);
            renderAlignedSword(stack, transformType, poseStack, bufferSource, effectiveLight, packedOverlay, awakened, boost, revealMaxY);
            poseStack.popPose();

            float rRetract = (alpha > 0.90F) ? ((alpha - 0.90F) / 0.10F) : 0.0F;
            renderFirstPersonPlayerArm(poseStack, bufferSource, entityId, false,
                    chx, chy, chz, csc, +0.06F, swordQ, armLight, rRetract);
            poseStack.popPose();
            return;
        }

        // 3) RMB — NHẤT ĐAO HUYẾT NGUYỆN (`IAIJUTSU_DRAW` — Coiled Iaido -> Blink Slash -> Noto tra kiếm!)
        if (alpha > 0.001F && move == MuramasaMoveType.IAIJUTSU_DRAW && !isLeftHand) {
            float chx, chy, chz, csc = 0.96F;
            Quaternionf swordQ = new Quaternionf();
            float scabVis;
            boolean scabFollowsSword = false;

            if (alpha < 0.30F) {
                float u = DualBladeAnimState.easeOutCubic(alpha / 0.30F);
                chx = Mth.lerp(u, -0.52F, -0.46F);
                chy = Mth.lerp(u, -0.28F, -0.26F);
                chz = Mth.lerp(u, -0.66F, -0.68F);
                slerpShortest(Q_SHEATH_IDLE, Q_H1_UNLOCK, u, swordQ);
                scabVis = 1.0F;
                scabFollowsSword = true;
            } else if (alpha < 0.40F) {
                float u = easeOutExpo((alpha - 0.30F) / 0.10F);
                chx = Mth.lerp(u, -0.46F, 0.44F);
                chy = Mth.lerp(u, -0.26F, -0.34F);
                chz = Mth.lerp(u, -0.68F, -0.78F);
                slerpShortest(Q_H1_UNLOCK, Q_IAIDO_BLINK, u, swordQ);
                scabVis = 1.0F - u;
            } else if (alpha < 0.56F) {
                chx = 0.44F; chy = -0.34F; chz = -0.78F;
                swordQ.set(Q_IAIDO_BLINK);
                scabVis = 0.0F;
            } else if (alpha < 0.72F) {
                float u = DualBladeAnimState.easeInOutCubic((alpha - 0.56F) / 0.16F);
                chx = Mth.lerp(u, 0.44F, +0.24F);
                chy = Mth.lerp(u, -0.34F, -0.14F);
                chz = Mth.lerp(u, -0.78F, -0.76F);
                slerpShortest(Q_IAIDO_BLINK, Q_NOTO_GUIDE, u, swordQ);
                scabVis = DualBladeAnimState.easeOutCubic(Mth.clamp((alpha - 0.60F) / 0.12F, 0.0F, 1.0F));
            } else if (alpha < 0.92F) {
                float push = DualBladeAnimState.easeInOutCubic((alpha - 0.72F) / 0.20F);
                chx = Mth.lerp(push, +0.24F, -0.43F);
                chy = Mth.lerp(push, -0.14F, -0.23F);
                chz = Mth.lerp(push, -0.76F, -0.68F);
                slerpShortest(Q_NOTO_GUIDE, Q_NOTO_ALIGN, push, swordQ);
                scabVis = 1.0F;
            } else {
                float lock = DualBladeAnimState.easeInOutCubic((alpha - 0.92F) / 0.08F);
                chx = Mth.lerp(lock, -0.43F, -0.52F);
                chy = Mth.lerp(lock, -0.23F, -0.28F);
                chz = Mth.lerp(lock, -0.68F, -0.66F);
                slerpShortest(Q_NOTO_ALIGN, Q_SHEATH_IDLE, lock, swordQ);
                scabVis = 1.0F;
                scabFollowsSword = true;
            }

            poseStack.pushPose();
            poseStack.translate(0.5F - 0.56F, 0.5F + 0.52F, 0.5F + 0.72F);

            if (scabVis > 0.02F) {
                float sDrop = (1.0F - scabVis) * 0.42F;
                float sx = scabFollowsSword ? chx : (-0.46F - sDrop * 0.5F);
                float sy = scabFollowsSword ? chy : (-0.26F - sDrop);
                float sz = scabFollowsSword ? chz : -0.68F;
                Quaternionf scabQ = scabFollowsSword ? swordQ : Q_NOTO_ALIGN;
                poseStack.pushPose();
                poseStack.translate(sx, sy, sz);
                poseStack.mulPose(scabQ);
                poseStack.scale(0.96F, 0.96F, 0.96F);
                renderAlignedScabbard(stack, transformType, poseStack, bufferSource, effectiveLight, packedOverlay, awakened, boost);
                poseStack.popPose();
                float lRetract = Math.max(1.0F - scabVis, (alpha > 0.92F) ? ((alpha - 0.92F) / 0.08F) : 0.0F);
                renderFirstPersonPlayerArm(poseStack, bufferSource, entityId, true,
                        sx, sy, sz, 0.96F, +0.40F, scabQ, armLight, lRetract);
            }

            float revealFrac = (entityId != -1) ? MuramasaAnimManager.getBladeRevealFraction(entityId, partialTick) : 1.0F;
            float revealMaxY = (revealFrac >= 0.995F) ? 10.0F : (TSUBA_DAMASCUS_Y + revealFrac * 1.44F);
            poseStack.pushPose();
            poseStack.translate(chx, chy, chz);
            poseStack.mulPose(swordQ);
            poseStack.scale(csc, csc, csc);
            renderAlignedSword(stack, transformType, poseStack, bufferSource, effectiveLight, packedOverlay, awakened, 1.0F, revealMaxY);
            poseStack.popPose();

            float rRetract = (alpha > 0.92F) ? ((alpha - 0.92F) / 0.08F) : 0.0F;
            renderFirstPersonPlayerArm(poseStack, bufferSource, entityId, false,
                    chx, chy, chz, csc, +0.06F, swordQ, armLight, rRetract);
            poseStack.popPose();
            return;
        }

        // 4) HIT 2, HIT 3, HIT 4 & HUYẾT THỆ (`BLOOD_OATH_AWAKEN`) — 1:1 Damascus Katana Camera-Space + 2 Tay Skin Thật!
        if (alpha > 0.001F && !isLeftHand) {
            float ax = 0.56F, ay = -0.66F, az = -0.82F, asc = 0.96F;
            Quaternionf swordQ = new Quaternionf();

            switch (move) {
                case COMBO_2 -> {
                    if (alpha < 0.286F) {
                        float u = DualBladeAnimState.easeOutCubic(alpha / 0.286F);
                        ax = Mth.lerp(u, +0.46F, +0.50F);
                        ay = Mth.lerp(u, -0.22F, -0.06F);
                        az = -0.80F;
                        slerpShortest(Q_H1_END, Q_H2_WIND, u, swordQ);
                    } else if (alpha < 0.571F) {
                        float s = easeOutExpo((alpha - 0.286F) / 0.285F);
                        if (s < 0.5F) {
                            float u = s * 2.0F;
                            ax = Mth.lerp(u, +0.50F, +0.22F);
                            ay = Mth.lerp(u, -0.06F, -0.30F);
                            az = Mth.lerp(u, -0.80F, -0.84F);
                            slerpShortest(Q_H2_WIND, Q_H2_MID, u, swordQ);
                        } else {
                            float u = (s - 0.5F) * 2.0F;
                            ax = Mth.lerp(u, +0.22F, -0.24F);
                            ay = Mth.lerp(u, -0.30F, -0.38F);
                            az = Mth.lerp(u, -0.84F, -0.82F);
                            slerpShortest(Q_H2_MID, Q_H2_END, u, swordQ);
                        }
                    } else if (alpha < 0.829F) {
                        ax = -0.24F;
                        ay = -0.38F;
                        az = -0.82F;
                        swordQ.set(Q_H2_END);
                    } else {
                        float u = DualBladeAnimState.easeInOutCubic((alpha - 0.829F) / 0.171F);
                        ax = Mth.lerp(u, -0.24F, 0.56F);
                        ay = Mth.lerp(u, -0.38F, -0.66F);
                        az = -0.82F;
                        asc = Mth.lerp(u, 0.96F, 1.00F);
                        slerpShortest(Q_H2_END, Q_DRAWN_IDLE, u, swordQ);
                    }
                }
                case COMBO_3 -> {
                    if (alpha < 0.229F) {
                        float u = DualBladeAnimState.easeOutCubic(alpha / 0.229F);
                        ax = Mth.lerp(u, -0.24F, -0.26F);
                        ay = Mth.lerp(u, -0.38F, -0.42F);
                        az = -0.82F;
                        slerpShortest(Q_H2_END, Q_H3_DIP, u, swordQ);
                    } else if (alpha < 0.514F) {
                        float s = easeOutExpo((alpha - 0.229F) / 0.285F);
                        if (s < 0.5F) {
                            float u = s * 2.0F;
                            ax = Mth.lerp(u, -0.26F, +0.16F);
                            ay = Mth.lerp(u, -0.42F, -0.34F);
                            az = Mth.lerp(u, -0.82F, -0.84F);
                            slerpShortest(Q_H3_DIP, Q_H3_MID, u, swordQ);
                        } else {
                            float u = (s - 0.5F) * 2.0F;
                            ax = Mth.lerp(u, +0.16F, +0.46F);
                            ay = Mth.lerp(u, -0.34F, -0.08F);
                            az = Mth.lerp(u, -0.84F, -0.80F);
                            slerpShortest(Q_H3_MID, Q_H3_END, u, swordQ);
                        }
                    } else if (alpha < 0.800F) {
                        ax = +0.46F; ay = -0.08F; az = -0.80F;
                        swordQ.set(Q_H3_END);
                    } else {
                        float u = DualBladeAnimState.easeInOutCubic((alpha - 0.800F) / 0.200F);
                        ax = Mth.lerp(u, +0.46F, 0.56F);
                        ay = Mth.lerp(u, -0.08F, -0.66F);
                        az = Mth.lerp(u, -0.80F, -0.82F);
                        asc = Mth.lerp(u, 0.96F, 1.00F);
                        slerpShortest(Q_H3_END, Q_DRAWN_IDLE, u, swordQ);
                    }
                }
                case COMBO_4 -> {
                    if (alpha < 0.327F) {
                        float u = DualBladeAnimState.easeInOutCubic(alpha / 0.327F);
                        ax = Mth.lerp(u, +0.46F, +0.18F);
                        ay = -0.08F;
                        az = -0.80F;
                        slerpShortest(Q_H3_END, Q_H4_HIGH, u, swordQ);
                    } else if (alpha < 0.545F) {
                        float s = DualBladeAnimState.easeOutQuart((alpha - 0.327F) / 0.218F);
                        if (s < 0.48F) {
                            float u = s / 0.48F;
                            ax = Mth.lerp(u, +0.18F, +0.16F);
                            ay = Mth.lerp(u, -0.08F, -0.30F);
                            az = Mth.lerp(u, -0.80F, -0.84F);
                            slerpShortest(Q_H4_HIGH, Q_H4_MID, u, swordQ);
                        } else {
                            float u = (s - 0.48F) / 0.52F;
                            ax = Mth.lerp(u, +0.16F, +0.12F);
                            ay = Mth.lerp(u, -0.30F, -0.40F);
                            az = Mth.lerp(u, -0.84F, -0.86F);
                            slerpShortest(Q_H4_MID, Q_H4_IMPACT, u, swordQ);
                        }
                    } else if (alpha < 0.727F) {
                        ax = +0.12F; ay = -0.40F; az = -0.86F;
                        swordQ.set(Q_H4_IMPACT);
                    } else {
                        float u = DualBladeAnimState.easeInOutCubic((alpha - 0.727F) / 0.273F);
                        ax = Mth.lerp(u, +0.12F, 0.56F);
                        ay = Mth.lerp(u, -0.40F, -0.66F);
                        az = Mth.lerp(u, -0.86F, -0.82F);
                        asc = Mth.lerp(u, 0.96F, 1.00F);
                        slerpShortest(Q_H4_IMPACT, Q_DRAWN_IDLE, u, swordQ);
                    }
                }
                case BLOOD_OATH_AWAKEN -> {
                    if (alpha < 0.34F) {
                        float u = DualBladeAnimState.easeOutQuart(alpha / 0.34F);
                        ax = Mth.lerp(u, 0.56F, +0.34F);
                        ay = Mth.lerp(u, -0.66F, -0.22F);
                        az = Mth.lerp(u, -0.82F, -0.78F);
                        slerpShortest(Q_DRAWN_IDLE, Q_OATH_RAISE, u, swordQ);
                    } else if (alpha < 0.68F) {
                        ax = +0.34F; ay = -0.22F; az = -0.78F;
                        swordQ.set(Q_OATH_RAISE);
                    } else {
                        float u = DualBladeAnimState.easeInOutCubic((alpha - 0.68F) / 0.32F);
                        ax = Mth.lerp(u, +0.34F, 0.56F);
                        ay = Mth.lerp(u, -0.22F, -0.66F);
                        az = Mth.lerp(u, -0.78F, -0.82F);
                        asc = Mth.lerp(u, 0.96F, 1.00F);
                        slerpShortest(Q_OATH_RAISE, Q_DRAWN_IDLE, u, swordQ);
                    }
                }
                default -> swordQ.set(Q_DRAWN_IDLE);
            }

            poseStack.pushPose();
            poseStack.translate(0.5F - 0.56F, 0.5F + 0.52F, 0.5F + 0.72F);

            poseStack.pushPose();
            poseStack.translate(ax, ay, az);
            poseStack.mulPose(swordQ);
            poseStack.scale(asc, asc, asc);
            renderAlignedSword(stack, transformType, poseStack, bufferSource, effectiveLight, packedOverlay, awakened, boost, 10.0F);
            poseStack.popPose();

            float retract = (alpha > 0.88F) ? ((alpha - 0.88F) / 0.12F) : 0.0F;
            renderFirstPersonPlayerArm(poseStack, bufferSource, entityId, false,
                    ax, ay, az, asc, +0.06F, swordQ, armLight, retract);
            renderFirstPersonPlayerArm(poseStack, bufferSource, entityId, true,
                    ax, ay, az, asc, -0.15F, swordQ, armLight, retract);
            poseStack.popPose();
            return;
        }

        // 5) Dáng Idle (Tra vỏ Iaido <-> Rút kiếm Chudan) & Sprint — 1:1 Damascus Katana!
        float hx = Mth.lerp(drawBlend, -0.52F, 0.56F);
        float hy = Mth.lerp(drawBlend, -0.28F, -0.66F);
        float hz = Mth.lerp(drawBlend, -0.66F, -0.82F);
        float sc = Mth.lerp(drawBlend, 0.96F, 1.00F);

        Quaternionf idleQ = new Quaternionf();
        slerpShortest(Q_SHEATH_IDLE, Q_DRAWN_IDLE, drawBlend, idleQ);

        if (sprint > 0.001F && drawBlend > 0.5F) {
            float s = sprint * drawBlend;
            hx += 0.04F * s;
            hy -= 0.04F * s;
            hz -= 0.03F * s;
            idleQ.rotateLocalZ(-6.0F * s * Mth.DEG_TO_RAD).rotateLocalX(-5.0F * s * Mth.DEG_TO_RAD);
        }

        float side = isLeftHand ? -1.0F : 1.0F;
        float camHx = side * hx;
        float revealMaxY = (drawBlend < 0.72F) ? (TSUBA_DAMASCUS_Y + drawBlend * 1.44F) : 10.0F;

        poseStack.pushPose();
        poseStack.translate(0.5F - side * 0.56F, 0.5F + 0.52F, 0.5F + 0.72F);

        poseStack.pushPose();
        poseStack.translate(camHx, hy, hz);
        poseStack.mulPose(idleQ);
        poseStack.scale(sc, sc, sc);
        renderAlignedSword(stack, transformType, poseStack, bufferSource, effectiveLight, packedOverlay, awakened, boost, revealMaxY);
        if (drawBlend < 0.72F) {
            poseStack.pushPose();
            poseStack.translate(0.0F, +drawBlend * 1.45F, 0.0F);
            renderAlignedScabbard(stack, transformType, poseStack, bufferSource, effectiveLight, packedOverlay, awakened, boost);
            poseStack.popPose();
        }
        poseStack.popPose();
        poseStack.popPose();
    }

    /**
     * Render cánh tay thật (`PlayerRenderer#renderRightHand / renderLeftHand`) mang đúng skin & lớp áo tay ngoài
     * của `AbstractClientPlayer` (hỗ trợ cả Classic 4px & Slim Alex 3px) nắm chặt chuôi Muramasa hoặc vỏ rồng đỏ Saya!
     */
    private static void renderFirstPersonPlayerArm(PoseStack poseStack, MultiBufferSource bufferSource,
                                                   int entityId, boolean isLeftHand,
                                                   float hx, float hy, float hz, float swordScale,
                                                   float gripLocalY, Quaternionf swordQ,
                                                   int packedLight, float retractFrac) {
        if (retractFrac >= 0.99F) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        AbstractClientPlayer acp = null;
        if (mc.level != null && entityId != -1 && mc.level.getEntity(entityId) instanceof AbstractClientPlayer p) {
            acp = p;
        } else if (mc.player != null) {
            acp = mc.player;
        }
        if (acp == null || acp.isInvisible()) {
            return;
        }
        if (!(mc.getEntityRenderDispatcher().getRenderer(acp) instanceof PlayerRenderer playerRenderer)) {
            return;
        }

        Vector3f gripCam = new Vector3f(0.0F, gripLocalY * swordScale, 0.0F);
        swordQ.transform(gripCam).add(hx, hy, hz);

        float side = isLeftHand ? -1.0F : 1.0F;
        Vector3f shoulderCam = new Vector3f(side * 0.60F, -0.78F, +0.06F);

        Vector3f delta = new Vector3f(gripCam).sub(shoulderCam);
        float dist = delta.length();
        if (dist < 1e-4F) {
            return;
        }
        Vector3f yArm = new Vector3f(delta).div(dist);

        float retract = Mth.clamp(retractFrac, 0.0F, 1.0F);
        if (retract > 0.001F) {
            gripCam.fma(-retract * 0.32F, yArm);
        }

        Vector3f upHint = (Math.abs(yArm.y) > 0.92F) ? new Vector3f(0.0F, 0.0F, -1.0F) : new Vector3f(0.0F, 1.0F, 0.0F);
        Vector3f xArm = new Vector3f(upHint).cross(yArm).normalize();
        Vector3f zArm = new Vector3f(xArm).cross(yArm).normalize();
        Quaternionf armQ = new Matrix3f()
                .setColumn(0, xArm)
                .setColumn(1, yArm)
                .setColumn(2, zArm)
                .getNormalizedRotation(new Quaternionf());

        boolean slim = (acp.getSkin().model() == PlayerSkin.Model.SLIM);
        float fistOffX = (isLeftHand ? -1.0F : 1.0F) * (slim ? (5.5F / 16.0F) : (6.0F / 16.0F));
        float fistOffY = slim ? (-11.0F / 16.0F) : (-10.5F / 16.0F);
        float armScaleXZ = 0.68F;
        float armScaleY = Mth.clamp((dist / (10.5F / 16.0F)) * 0.96F, armScaleXZ, 1.38F);

        poseStack.pushPose();
        poseStack.translate(gripCam.x, gripCam.y, gripCam.z);
        poseStack.mulPose(armQ);
        poseStack.scale(armScaleXZ, armScaleY, armScaleXZ);
        poseStack.translate(fistOffX, fistOffY, 0.0F);
        if (isLeftHand) {
            playerRenderer.renderLeftHand(poseStack, bufferSource, packedLight, acp);
        } else {
            playerRenderer.renderRightHand(poseStack, bufferSource, packedLight, acp);
        }
        poseStack.popPose();
    }

    /** Vẽ Vỏ Kiếm Rồng Đỏ Muramasa gắn gọn bên hông trái theo xương thân `hm.body` (1:1 Damascus Katana!). */
    public static void renderHipScabbard(ItemStack stack, PoseStack poseStack, MultiBufferSource bufferSource,
                                         int packedLight, int packedOverlay,
                                         float pitchDeltaDeg, float offZ) {
        if (stack.isEmpty()) {
            return;
        }
        int blk = Math.max(LightTexture.block(packedLight), 10);
        int sky = Math.max(LightTexture.sky(packedLight), 12);
        int effectiveLight = LightTexture.pack(blk, sky);

        poseStack.pushPose();
        poseStack.translate(0.31F, 0.62F, -0.06F + offZ);
        poseStack.mulPose(Axis.YP.rotationDegrees(14.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(76.0F + pitchDeltaDeg));
        poseStack.mulPose(Axis.ZP.rotationDegrees(-10.0F));
        poseStack.scale(0.92F, 0.92F, 0.92F);
        poseStack.translate(0.0F, -0.20F, 0.0F);
        getOrCreateInstance().renderAlignedScabbard(stack, ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                poseStack, bufferSource, effectiveLight, packedOverlay, MuramasaItem.isAwakened(stack), 0.0F);
        poseStack.popPose();
    }

    private void renderAlignedSword(ItemStack stack, ItemDisplayContext transformType, PoseStack poseStack,
                                    MultiBufferSource bufferSource, int packedLight, int packedOverlay,
                                    boolean awakened, float boost, float clipMaxDamascusY) {
        float geoClipY = (clipMaxDamascusY < 2.0F)
                ? ((clipMaxDamascusY - SWORD_OFFSET_Y) / SWORD_SCALE)
                : 10.0F;
        poseStack.pushPose();
        poseStack.translate(0.0F, SWORD_OFFSET_Y, SWORD_OFFSET_Z);
        poseStack.scale(SWORD_SCALE, SWORD_SCALE, SWORD_SCALE);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.translate(-0.5F, -0.51F, -0.5F);
        renderVariant(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay,
                Variant.KATANA, awakened, boost, geoClipY);
        poseStack.popPose();
    }

    private void renderAlignedScabbard(ItemStack stack, ItemDisplayContext transformType, PoseStack poseStack,
                                       MultiBufferSource bufferSource, int packedLight, int packedOverlay,
                                       boolean awakened, float boost) {
        poseStack.pushPose();
        poseStack.translate(0.0F, SCAB_OFFSET_Y, SCAB_OFFSET_Z);
        poseStack.scale(SCAB_SCALE, SCAB_SCALE, SCAB_SCALE);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.translate(-0.5F, -0.51F, -0.5F);
        renderVariant(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay,
                Variant.SCABBARD, awakened, boost, 10.0F);
        poseStack.popPose();
    }

    private void renderVariant(ItemStack stack, ItemDisplayContext transformType, PoseStack poseStack,
                               MultiBufferSource bufferSource, int packedLight, int packedOverlay,
                               Variant variant, boolean awakened, float boost, float geoClipY) {
        Variant prevVar = this.activeVariant;
        boolean prevAwk = this.awakenedActive;
        float prevBoost = this.glowBoost;
        float prevClip = this.clipMaxGeoY;
        this.activeVariant = variant;
        this.awakenedActive = awakened;
        this.glowBoost = boost;
        this.clipMaxGeoY = geoClipY;
        try {
            super.renderByItem(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay);
        } finally {
            this.activeVariant = prevVar;
            this.awakenedActive = prevAwk;
            this.glowBoost = prevBoost;
            this.clipMaxGeoY = prevClip;
        }
    }

    private static void slerpShortest(Quaternionf a, Quaternionf b, float t, Quaternionf out) {
        float dot = a.x * b.x + a.y * b.y + a.z * b.z + a.w * b.w;
        if (dot < 0.0F) {
            out.set(-b.x, -b.y, -b.z, -b.w);
            a.slerp(out, Mth.clamp(t, 0.0F, 1.0F), out);
        } else {
            a.slerp(b, Mth.clamp(t, 0.0F, 1.0F), out);
        }
    }

    private static float easeOutExpo(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return (x >= 1.0F) ? 1.0F : (1.0F - (float) Math.pow(2.0, -10.0 * x));
    }

    private static void renderCrispGuiIcon(ItemStack stack, PoseStack poseStack, MultiBufferSource bufferSource) {
        poseStack.pushPose();
        VertexConsumer vc = ItemRenderer.getFoilBufferDirect(bufferSource, GUI_ICON_TYPE, true, stack.hasFoil());
        PoseStack.Pose pose = poseStack.last();
        float z = 0.5F;
        vc.addVertex(pose, 0.0F, 0.0F, z).setColor(255, 255, 255, 255).setUv(0.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
        vc.addVertex(pose, 1.0F, 0.0F, z).setColor(255, 255, 255, 255).setUv(1.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
        vc.addVertex(pose, 1.0F, 1.0F, z).setColor(255, 255, 255, 255).setUv(1.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
        vc.addVertex(pose, 0.0F, 1.0F, z).setColor(255, 255, 255, 255).setUv(0.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
        poseStack.popPose();
    }

    private static final class MuramasaEmissiveLayer extends GeoRenderLayer<MuramasaItem> {
        MuramasaEmissiveLayer(MuramasaGeoRenderer renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, MuramasaItem animatable, BakedGeoModel bakedModel,
                           @Nullable RenderType renderType, MultiBufferSource bufferSource,
                           @Nullable VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
            if (!(getRenderer() instanceof MuramasaGeoRenderer mr)) {
                return;
            }
            Variant var = mr.getActiveVariant();
            boolean awakened = mr.isAwakenedActive();
            float boost = mr.getGlowBoost();
            Minecraft mc = Minecraft.getInstance();
            float timeSec = (mc.level != null ? ((mc.level.getGameTime() % 240000L) + partialTick) : partialTick) / 20.0F;

            float pulse = Mth.lerp(0.5F - 0.5F * Mth.cos(timeSec * (awakened ? 5.0F : 2.6F)), 0.86F, 1.00F);
            pulse = Mth.clamp(pulse + boost * 0.25F, 0.0F, 1.0F);
            int r = Mth.clamp(Math.round(255.0F * pulse), 0, 255);
            int g = Mth.clamp(Math.round((awakened && var == Variant.KATANA ? 172.0F : 255.0F) * pulse), 0, 255);
            int b = Mth.clamp(Math.round((awakened && var == Variant.KATANA ? 76.0F : 255.0F) * pulse), 0, 255);
            int col = FastColor.ARGB32.color(255, r, g, b);

            RenderType glowType = (var == Variant.SCABBARD) ? EYES_SCAB_TYPE : EYES_KATANA_TYPE;
            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, glowType,
                    bufferSource.getBuffer(glowType), partialTick, LightTexture.FULL_BRIGHT, packedOverlay, col);
        }
    }
}
