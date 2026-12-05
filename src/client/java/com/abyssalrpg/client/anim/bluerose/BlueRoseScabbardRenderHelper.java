package com.abyssalrpg.client.anim.bluerose;

import com.abyssalrpg.item.BlueRoseSwordItem;
import com.abyssalrpg.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Trợ giúp hiển thị Vỏ Kiếm Băng Lam (`blue_rose_scabbard`) bên hông nhân vật:
 * - {@link #shouldRenderScabbard(Player)}: trả về `true` khi `blue_rose_sword` đang nằm trên tay hoặc trên hotbar (`0..8`).
 * - {@link #isSwordSheathed(Player, float)}: trả về `true` khi kiếm đang nằm gọn trong vỏ (nằm trên hotbar nhưng không cầm
 *   trên tay chính/phụ, HOẶC đang cầm trên tay chính và bấm `[G]` tra vỏ!).
 * - {@link #shouldMirrorToRightHip(Player)}: tự động chuyển vỏ sang **hông phải** nếu hông trái đang bận đeo vỏ kiếm của
 *   vũ khí tay chính khác (`Night-Sky Blade`, `Excalibur`, `Katana`, `Muramasa`) để 2 vỏ kiếm Song Kiếm KHÔNG BAO GIỜ đâm nhau!
 */
public final class BlueRoseScabbardRenderHelper {
    private static final float[] SCAB_XFORM = new float[7];

    private BlueRoseScabbardRenderHelper() {}

    public static boolean shouldRenderScabbard(@Nullable Player player) {
        if (player == null || !player.isAlive() || player.isSpectator() || player.isInvisible()) {
            return false;
        }
        return BlueRoseComboState.hasBlueRoseOnHotbarOrHands(player);
    }

    public static boolean isSwordSheathed(@Nullable Player player) {
        return isSwordSheathed(player, 1.0F);
    }

    public static boolean isSwordSheathed(@Nullable Player player, float partialTick) {
        if (player == null || !shouldRenderScabbard(player)) {
            return false;
        }
        ItemStack main = player.getMainHandItem();
        if (main.is(ModItems.BLUE_ROSE_SWORD)) {
            return BlueRoseMixinBridge.isSwordInHipScabbard(player, partialTick);
        }
        ItemStack off = player.getOffhandItem();
        if (off.is(ModItems.BLUE_ROSE_SWORD)) {
            // Đang rút ở tay phụ (Song Kiếm!) -> chỉ coi là tra vỏ khi tay chính Night-Sky Blade cũng đang tra vỏ `[G]`
            if (main.is(ModItems.NIGHT_SKY_BLADE)) {
                return com.abyssalrpg.client.anim.nightsky.NightSkyMixinBridge.isSwordInHipScabbard(player, partialTick);
            }
            return BlueRoseSwordItem.isSheathed(off);
        }
        // Nằm trên hotbar nhưng không cầm trên tay chính hay tay phụ -> luôn tra gọn trong vỏ hông!
        return true;
    }

    /**
     * Trả về `true` nếu vỏ Blue Rose cần đeo đối xứng sang **hông phải** (khi hông trái đã có vỏ kiếm khác như Night-Sky Blade,
     * Excalibur, Katana, Muramasa đang hoạt động ở tay chính — cực chuẩn khi Song Kiếm Night-Sky + Blue Rose!).
     */
    public static boolean shouldMirrorToRightHip(@Nullable Player player) {
        if (player == null) {
            return false;
        }
        ItemStack main = player.getMainHandItem();
        if (main.is(ModItems.BLUE_ROSE_SWORD)) {
            return false;
        }
        return main.is(ModItems.NIGHT_SKY_BLADE)
                || main.is(ModItems.EXCALIBUR)
                || main.is(ModItems.KATANA)
                || main.is(ModItems.MURAMASA);
    }

    /**
     * Gắn ma trận thân + góc đeo vỏ hông trái (hoặc hông phải nếu đối xứng) vào `PoseStack` theo `playerModel.body`.
     */
    public static void applyHipScabbardTransform(HumanoidModel<?> playerModel, PoseStack poseStack, float sprintBlend) {
        playerModel.body.translateAndRotate(poseStack);
        com.abyssalrpg.client.anim.nightsky.NightSkyExcaliburRig.fillHipScabbardTransform(
                null, 0.0F, 1.0F, sprintBlend, 0.0F, sprintBlend, false, SCAB_XFORM);
        poseStack.translate(SCAB_XFORM[0], SCAB_XFORM[1], SCAB_XFORM[2]);
        poseStack.mulPose(Axis.YP.rotationDegrees(SCAB_XFORM[4]));
        poseStack.mulPose(Axis.XP.rotationDegrees(SCAB_XFORM[3]));
        poseStack.mulPose(Axis.ZP.rotationDegrees(SCAB_XFORM[5]));
    }
}
