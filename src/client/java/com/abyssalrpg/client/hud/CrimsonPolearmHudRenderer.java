package com.abyssalrpg.client.hud;

import com.abyssalrpg.client.CrimsonPolearmClientState;
import com.abyssalrpg.combat.CrimsonPolearmCombatHandler;
import com.abyssalrpg.item.CrimsonPolearmItem;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Bảng hiển thị chiêu thức cho **Lưỡi Hái Xích Nguyệt / Thương Quý Tộc (`abyssalrpg:crimson_polearm`)**:
 * - Dòng trạng thái trên (Pill): Dạng Lưỡi Hái (4 nhịp) hoặc Dạng Thương (5 nhịp) + Đỡ Parry `[RMB]`.
 * - Dòng 1: Tuyệt kỹ dạng hiện tại — `[G] Xuyên Phá` (Thương 6s) hoặc `[G] Masque / [Shift+G] Balemoon` (Lưỡi Hái 5s/8s).
 * - Dòng 2: `[R] Đổi Dạng` (Thương ↔ Lưỡi Hái) + Đỡ & Parry `[RMB]`.
 */
public final class CrimsonPolearmHudRenderer {
    private CrimsonPolearmHudRenderer() {}

    public static void render(GuiGraphics g, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.options.hideGui) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.CRIMSON_POLEARM)) {
            return;
        }

        long now = mc.level.getGameTime();
        float pt = deltaTracker.getGameTimeDeltaPartialTick(true);
        float pulse = WeaponHudHelper.pulse(now, pt);
        boolean scythe = CrimsonPolearmItem.isScytheForm(stack);
        boolean holdingShift = player.isShiftKeyDown();

        float skillCdRem = CrimsonPolearmClientState.getSkillCooldownRemainingTicks(scythe, pt);
        float skillCdTotal = CrimsonPolearmClientState.getSkillCooldownTotalTicks(scythe);
        boolean skillReady = skillCdRem <= 0.05F;

        long transformCd = Math.max(0L, CrimsonPolearmItem.getTransformCooldownUntil(stack) - now);

        String keyR = CrimsonPolearmItem.clientTransformKeyName != null ? CrimsonPolearmItem.clientTransformKeyName.get() : "R";
        String keyG = CrimsonPolearmItem.clientSkillKeyName != null ? CrimsonPolearmItem.clientSkillKeyName.get() : "G";

        int panelW = 138;
        int panelH = 29;
        int panelX = WeaponHudHelper.computePanelX(g, player, panelW);
        int panelY = g.guiHeight() - panelH;
        Font font = mc.font;

        int border = skillReady
                ? (scythe ? WeaponHudHelper.lerpArgb(0xFFDC143C, 0xFFFF7A90, pulse) : 0xFFE86A78)
                : 0xCC7A2232;
        g.fill(panelX, panelY, panelX + panelW, panelY + panelH, scythe ? 0xC814060A : 0xC8100A0E);
        g.renderOutline(panelX, panelY, panelW, panelH, border);

        // Dòng 1: Tuyệt kỹ đặc trưng [G] / [Shift+G]
        String row1Text;
        float row1Frac;
        int row1Col;
        if (skillReady) {
            if (!scythe) {
                row1Text = "[" + keyG + "] Xuyên Phá Huyết Nguyệt ★";
                row1Col = 0xFFFFCCD5;
            } else if (holdingShift) {
                row1Text = "[Shift+" + keyG + "] Balemoon Burst ★";
                row1Col = WeaponHudHelper.lerpArgb(0xFFFF7A90, 0xFFFFFFFF, pulse);
            } else {
                row1Text = "[" + keyG + "] Masque · [Shift+" + keyG + "] Burst ★";
                row1Col = 0xFFFFB8C6;
            }
            row1Frac = 1.0F;
        } else {
            String skillTitle = !scythe ? "Xuyên Phá" : (holdingShift ? "Balemoon" : "Tuyệt Kỹ Hái");
            row1Text = "[" + keyG + "] " + skillTitle + " " + WeaponHudHelper.formatSeconds(skillCdRem);
            row1Frac = 1.0F - (skillCdRem / skillCdTotal);
            row1Col = 0xFFB88490;
        }
        WeaponHudHelper.drawRowBar(g, font, panelX + 4, panelY + 3, panelW - 8,
                row1Text, row1Frac, row1Col, 0xAA240A12, 0xFFCC183A, 0xFFFF889E);

        // Dòng 2: [R] Đổi Dạng + kỹ thuật phụ
        String row2Text;
        float row2Frac;
        int row2Col;
        if (transformCd > 0L) {
            row2Text = "[" + keyR + "] Đang Chuyển Dạng " + WeaponHudHelper.formatSeconds(transformCd);
            row2Frac = 1.0F - (transformCd / (float) CrimsonPolearmCombatHandler.TRANSFORM_COOLDOWN_TICKS);
            row2Col = 0xFFC8A0A8;
        } else if (scythe) {
            row2Text = "[" + keyR + "] Đổi Thương · Đỡ Chéo [RMB]";
            row2Frac = 1.0F;
            row2Col = 0xFFF2D4DC;
        } else {
            row2Text = "[" + keyR + "] Đổi Lưỡi Hái · Đỡ Thẳng [RMB]";
            row2Frac = 1.0F;
            row2Col = 0xFFE2E6F2;
        }
        WeaponHudHelper.drawRowBar(g, font, panelX + 4, panelY + 15, panelW - 8,
                row2Text, row2Frac, row2Col, 0xAA1E1218, 0xFF983044, 0xFFE6DCE2);

        // Pill trạng thái dạng vũ khí phía trên
        int pillH = 11;
        int pillY = panelY - pillH - 2;
        String pillText = scythe
                ? "✦ DẠNG LƯỠI HÁI (4 NHỊP) · PARRY [RMB]"
                : "DẠNG THƯƠNG QUÝ TỘC (5 NHỊP) · PARRY [RMB]";
        int pillBg = scythe ? 0xCC2C0810 : 0xCC16141C;
        int pillBorder = scythe ? 0xFFFF4664 : 0xCCB8BCC8;
        int pillCol = scythe ? 0xFFFFD0DA : 0xFFE6E8F0;
        WeaponHudHelper.drawPill(g, font, panelX, pillY, panelW, pillH, pillText, pillBg, pillBorder, pillCol);
    }
}
