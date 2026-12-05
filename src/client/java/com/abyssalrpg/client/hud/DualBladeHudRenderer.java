package com.abyssalrpg.client.hud;

import com.abyssalrpg.client.DualBladeClientState;
import com.abyssalrpg.client.anim.DualBladeAnimManager;
import com.abyssalrpg.combat.DualBladeCombatHandler;
import com.abyssalrpg.item.DualBladeItem;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * Bảng hiển thị chiêu thức cho **Song Đao Đoản Kích (`abyssalrpg:dual_knife`)**:
 * - Dòng trạng thái trên (Pill): cảnh báo tay phụ bận, Parry Counter 2.2x hoặc Combo 6 nhịp.
 * - Dòng 1: `[R] Spinning Slash` (8.0s CD).
 * - Dòng 2: `[RMB] Đỡ & Parry 2.2x` / Riposte / Thanh nhịp Combo 6 đòn.
 */
public final class DualBladeHudRenderer {
    private DualBladeHudRenderer() {}

    public static void render(GuiGraphics g, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.options.hideGui) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.DUAL_KNIFE)) {
            return;
        }

        float pt = deltaTracker.getGameTimeDeltaPartialTick(true);
        float pulse = WeaponHudHelper.pulse(mc.level.getGameTime(), pt);
        boolean offhandBusy = !player.getOffhandItem().isEmpty();
        boolean parryReady = DualBladeClientState.isParryCounterReady();
        boolean dashing = DualBladeAnimManager.isSpinningSlashDashing(player.getId());
        int comboStep = DualBladeClientState.getActiveComboStep();

        float ultCdFrac = player.getCooldowns().getCooldownPercent(ModItems.DUAL_KNIFE, pt);
        boolean ultReady = ultCdFrac <= 0.005F;

        int panelW = 136;
        int panelH = 29;
        int panelX = WeaponHudHelper.computePanelX(g, player, panelW);
        int panelY = g.guiHeight() - panelH;
        Font font = mc.font;

        int border = (ultReady && !offhandBusy)
                ? WeaponHudHelper.lerpArgb(0xFFE03850, 0xFF4CE8FF, pulse)
                : (offhandBusy ? 0xCCF59E0B : 0xCC9E283C);
        g.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xC810080E);
        g.renderOutline(panelX, panelY, panelW, panelH, border);

        String keyR = DualBladeItem.clientSkillKeyName != null ? DualBladeItem.clientSkillKeyName.get() : "R";

        // Dòng 1: Tuyệt kỹ [R] Spinning Slash (8.0s CD)
        String row1Text;
        float row1Frac;
        int row1Col;
        if (dashing) {
            row1Text = "✦ ĐANG LƯỚT · [LMB] CHÉM CHỮ X!";
            row1Frac = 1.0F;
            row1Col = WeaponHudHelper.lerpArgb(0xFF4CE8FF, 0xFFFFFFFF, pulse);
        } else if (ultReady) {
            row1Text = "[" + keyR + "] Spinning Slash ★";
            row1Frac = 1.0F;
            row1Col = 0xFFFFD8E0;
        } else {
            float remTicks = ultCdFrac * (float) DualBladeCombatHandler.SPINNING_SLASH_COOLDOWN_TICKS;
            row1Text = "[" + keyR + "] Spinning Slash " + WeaponHudHelper.formatSeconds(remTicks);
            row1Frac = 1.0F - ultCdFrac;
            row1Col = 0xFFB88A98;
        }
        WeaponHudHelper.drawRowBar(g, font, panelX + 4, panelY + 3, panelW - 8,
                row1Text, row1Frac, row1Col, 0xAA24101A, 0xFFD92B48, 0xFF56ECFF);

        // Dòng 2: Riposte / Nhịp Combo 6 đòn / Đỡ & Parry [RMB]
        String row2Text;
        float row2Frac;
        int row2Col;
        if (parryReady) {
            row2Text = "✦ RIPOSTE 2.2x [LMB] ★";
            row2Frac = 1.0F;
            row2Col = WeaponHudHelper.lerpArgb(0xFFFFDE66, 0xFFFFFFFF, pulse);
        } else if (comboStep > 0) {
            row2Text = "Combo Thường " + Mth.clamp(comboStep, 1, 6) + "/6 · [RMB] Đỡ";
            row2Frac = DualBladeClientState.getComboRemainingFrac(pt);
            row2Col = 0xFF8EF4FF;
        } else {
            row2Text = "[RMB] Đỡ & Parry 2.2x ★";
            row2Frac = 1.0F;
            row2Col = 0xFFAEEBFF;
        }
        WeaponHudHelper.drawRowBar(g, font, panelX + 4, panelY + 15, panelW - 8,
                row2Text, row2Frac, row2Col, 0xAA101B28, 0xFF2890C4, 0xFF8CF2FF);

        // Pill trạng thái phía trên
        int pillH = 11;
        int pillY = panelY - pillH - 2;
        String pillText;
        int pillBg;
        int pillBorder;
        int pillCol;
        if (offhandBusy) {
            pillText = "⚠ TAY PHỤ BẬN · BỎ ĐỂ DÙNG CHIÊU";
            pillBg = 0xCC2C1A06;
            pillBorder = 0xFFF59E0B;
            pillCol = 0xFFFFDF8A;
        } else if (parryReady) {
            pillText = "✦ PARRY CHUẨN · BẤM [LMB] PHẢN 2.2x";
            pillBg = 0xCC2E1D08;
            pillBorder = WeaponHudHelper.lerpArgb(0xFFFFCC38, 0xFFFFFFFF, pulse);
            pillCol = 0xFFFFF2B0;
        } else if (comboStep > 0) {
            pillText = "ĐỠ PARRY [RMB] · COMBO " + Mth.clamp(comboStep, 1, 6) + "/6";
            pillBg = 0xCC1E0B14;
            pillBorder = 0xFFE63B58;
            pillCol = 0xFFFFCFD8;
        } else {
            pillText = "ĐỠ PARRY [RMB] · COMBO 6 NHỊP";
            pillBg = 0xCC140A12;
            pillBorder = 0xCC3AC6E8;
            pillCol = 0xFFD2F3FF;
        }
        WeaponHudHelper.drawPill(g, font, panelX, pillY, panelW, pillH, pillText, pillBg, pillBorder, pillCol);
    }
}
