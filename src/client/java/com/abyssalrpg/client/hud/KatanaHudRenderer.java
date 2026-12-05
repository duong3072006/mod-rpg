package com.abyssalrpg.client.hud;

import com.abyssalrpg.client.KatanaClientState;
import com.abyssalrpg.combat.KatanaCombatHandler;
import com.abyssalrpg.item.KatanaItem;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Bảng hiển thị chiêu thức cho **Cyber Katana (`abyssalrpg:katana`)**:
 * - Dòng trạng thái trên (Pill): Phản chém 2.2x, Tụ lực Iaido, Delay 360°, Không chiến 3 nhịp, hoặc Tư thế Đã Rút / Tra Vỏ.
 * - Dòng 1: `[R] Nhất Kiếm Tất Sát` (Iaido Blink 6.0s CD — nhắc tra vỏ nếu đang rút kiếm).
 * - Dòng 2: `[G] Rút / Tra Kiếm` hoặc thanh cửa sổ Phản Đòn Chớp Nhoáng (`0.75s`).
 */
public final class KatanaHudRenderer {
    private KatanaHudRenderer() {}

    public static void render(GuiGraphics g, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.options.hideGui) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.KATANA)) {
            return;
        }

        float pt = deltaTracker.getGameTimeDeltaPartialTick(true);
        float pulse = WeaponHudHelper.pulse(mc.level.getGameTime(), pt);
        int pid = player.getId();
        boolean drawn = KatanaClientState.isDrawn(pid, stack);
        boolean charging = KatanaClientState.isIaidoCharging(pid);
        float iaidoCdRem = KatanaClientState.getIaidoCooldownRemainingTicks(pid, pt);
        boolean iaidoReady = iaidoCdRem <= 0.05F;
        float parryRem = KatanaClientState.getParryCounterRemainingTicks(pt);
        boolean delayWindow = KatanaClientState.isDelaySweepWindowOpen();

        String keyR = KatanaItem.clientIaidoKeyName != null ? KatanaItem.clientIaidoKeyName.get() : "R";
        String keyG = KatanaItem.clientSheathKeyName != null ? KatanaItem.clientSheathKeyName.get() : "G";

        int panelW = 136;
        int panelH = 29;
        int panelX = WeaponHudHelper.computePanelX(g, player, panelW);
        int panelY = g.guiHeight() - panelH;
        Font font = mc.font;

        int border = (parryRem > 0.05F || charging)
                ? WeaponHudHelper.lerpArgb(0xFFFFD248, 0xFFFFFFFF, pulse)
                : ((iaidoReady && !drawn) ? 0xEE54ECFF : 0xCC2B86A6);
        g.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xC8081018);
        g.renderOutline(panelX, panelY, panelW, panelH, border);

        // Dòng 1: [R] Nhất Kiếm Tất Sát (Iaido Blink 6.0s CD)
        String row1Text;
        float row1Frac;
        int row1Col;
        int r1Lo = 0xFF2896B8;
        int r1Hi = 0xFF9DF7FF;
        if (charging) {
            row1Text = "✦ ĐANG TỤ NHẤT KIẾM...";
            row1Frac = 1.0F;
            row1Col = WeaponHudHelper.lerpArgb(0xFF72F2FF, 0xFFFFFFFF, pulse);
        } else if (iaidoReady) {
            if (!drawn) {
                row1Text = "[" + keyR + "] Nhất Kiếm Tất Sát ★";
                row1Frac = 1.0F;
                row1Col = 0xFFB8FBFF;
            } else {
                row1Text = "[" + keyR + "] Nhất Kiếm (Tra [" + keyG + "])";
                row1Frac = 1.0F;
                row1Col = 0xFF8CC8DC;
                r1Lo = 0xFF2B6F8A;
                r1Hi = 0xFF66B8D4;
            }
        } else {
            row1Text = "[" + keyR + "] Nhất Kiếm " + WeaponHudHelper.formatSeconds(iaidoCdRem);
            row1Frac = 1.0F - iaidoCdRem / (float) KatanaCombatHandler.IAIDO_BLINK_COOLDOWN_TICKS;
            row1Col = 0xFF7FA6BC;
        }
        WeaponHudHelper.drawRowBar(g, font, panelX + 4, panelY + 3, panelW - 8,
                row1Text, row1Frac, row1Col, 0xAA0C1924, r1Lo, r1Hi);

        // Dòng 2: Phản công Parry hoặc [G] Rút / Tra kiếm
        String row2Text;
        float row2Frac;
        int row2Col;
        int r2Lo = 0xFF2288A8;
        int r2Hi = 0xFFE0FCFF;
        if (parryRem > 0.05F) {
            row2Text = "✦ PHẢN CHÉM [LMB] " + WeaponHudHelper.formatSeconds(parryRem);
            row2Frac = parryRem / (float) KatanaCombatHandler.PARRY_COUNTER_WINDOW_TICKS;
            row2Col = WeaponHudHelper.lerpArgb(0xFFFFDE66, 0xFFFFFFFF, pulse);
            r2Lo = 0xFFE6A21E;
            r2Hi = 0xFFFFF2A0;
        } else if (drawn) {
            row2Text = "[" + keyG + "] Tra Vỏ · Đỡ Chéo [RMB]";
            row2Frac = 1.0F;
            row2Col = 0xFF9DEEFF;
        } else {
            row2Text = "[" + keyG + "] Rút Kiếm · Thế: TRA VỎ";
            row2Frac = 0.55F;
            row2Col = 0xFFB6D8E8;
        }
        WeaponHudHelper.drawRowBar(g, font, panelX + 4, panelY + 15, panelW - 8,
                row2Text, row2Frac, row2Col, 0xAA0C1924, r2Lo, r2Hi);

        // Pill trạng thái phía trên
        int pillH = 11;
        int pillY = panelY - pillH - 2;
        String pillText;
        int pillBg;
        int pillBorder;
        int pillCol;
        if (parryRem > 0.05F) {
            pillText = "✦ PARRY 100% · BẤM [LMB] PHẢN 2.2x";
            pillBg = 0xCC2C2208;
            pillBorder = WeaponHudHelper.lerpArgb(0xFFFFCC38, 0xFFFFFFFF, pulse);
            pillCol = 0xFFFFF2B0;
        } else if (charging) {
            pillText = "✦ KOIGUCHI · ĐANG NÉN NHẤT KIẾM!";
            pillBg = 0xCC0A2430;
            pillBorder = 0xFF72F2FF;
            pillCol = 0xFFE8FFFF;
        } else if (!player.onGround() && !player.isInWater() && !player.isFallFlying()) {
            pillText = "KHÔNG CHIẾN [LMB] · 3 NHỊP BỔ ĐẤT";
            pillBg = 0xCC0A1C28;
            pillBorder = 0xFF4CE8FF;
            pillCol = 0xFFD0F8FF;
        } else if (delayWindow) {
            pillText = "✦ ĐỢI NHỊP · BẤM [LMB] XOAY 360°!";
            pillBg = 0xCC0F2230;
            pillBorder = WeaponHudHelper.lerpArgb(0xFF4CE8FF, 0xFFFFFFFF, pulse);
            pillCol = 0xFFE8FFFF;
        } else if (drawn) {
            pillText = "ĐỠ [RMB] · ĐÂM XUYÊN [GIỮ LMB]";
            pillBg = 0xCC081520;
            pillBorder = 0xCC3AC6E8;
            pillCol = 0xFFC2F2FF;
        } else {
            pillText = "THẾ IAIDO · ĐỠ VỎ SAYA-UKE [RMB]";
            pillBg = 0xCC09121B;
            pillBorder = 0xCC2D88A8;
            pillCol = 0xFFAADAF0;
        }
        WeaponHudHelper.drawPill(g, font, panelX, pillY, panelW, pillH, pillText, pillBg, pillBorder, pillCol);
    }
}
