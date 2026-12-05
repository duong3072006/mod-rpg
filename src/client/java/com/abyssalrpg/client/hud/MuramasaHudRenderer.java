package com.abyssalrpg.client.hud;

import com.abyssalrpg.client.anim.MuramasaAnimManager;
import com.abyssalrpg.combat.MuramasaCombatHandler;
import com.abyssalrpg.item.MuramasaItem;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Bảng hiển thị chiêu thức cho **Yêu Đao Muramasa (`abyssalrpg:muramasa`)**:
 * - Dòng trạng thái trên (Pill): Trạng thái thức tỉnh Huyết Thệ (+35% ST · 15% Hút Máu) hoặc Chém 3 nhịp / Tra vỏ `[G]`.
 * - Dòng 1: `[RMB] Nhất Đao Huyết Nguyện` (5.5s CD).
 * - Dòng 2: `[R] Huyết Thệ Yêu Đao` (12.0s hiệu lực / 28.0s CD).
 */
public final class MuramasaHudRenderer {
    private MuramasaHudRenderer() {}

    public static void render(GuiGraphics g, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.options.hideGui) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.MURAMASA)) {
            return;
        }

        long now = mc.level.getGameTime();
        float pt = deltaTracker.getGameTimeDeltaPartialTick(true);
        float pulse = WeaponHudHelper.pulse(now, pt);

        boolean creative = player.getAbilities().instabuild;
        boolean awakened = MuramasaItem.isAwakened(stack);
        long awakenRem = awakened ? Math.max(0L, MuramasaItem.getAwakenEndTick(stack) - now) : 0L;
        long awakenCdRem = (!awakened && !creative)
                ? Math.max(0L, MuramasaItem.getAwakenCooldownUntil(stack) - now)
                : 0L;
        long iaiCdRem = creative ? 0L : Math.max(0L, MuramasaItem.getIaiCooldownUntil(stack) - now);
        boolean drawn = MuramasaAnimManager.isDrawn(player.getId());

        String keyR = MuramasaItem.clientAwakenKeyName != null ? MuramasaItem.clientAwakenKeyName.get() : "R";

        int panelW = 136;
        int panelH = 29;
        int panelX = WeaponHudHelper.computePanelX(g, player, panelW);
        int panelY = g.guiHeight() - panelH;
        Font font = mc.font;

        int border = awakened
                ? WeaponHudHelper.lerpArgb(0xFFE62234, 0xFFFFE820, pulse)
                : (iaiCdRem == 0L ? 0xEEFFE038 : 0xCC9E2828);
        g.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xC812070A);
        g.renderOutline(panelX, panelY, panelW, panelH, border);

        // Dòng 1: [RMB] Nhất Đao Huyết Nguyện (5.5s CD)
        String row1Text = (iaiCdRem == 0L)
                ? "[RMB] Nhất Đao Huyết Nguyện ★"
                : "[RMB] Nhất Đao " + WeaponHudHelper.formatSeconds(iaiCdRem);
        float row1Frac = (iaiCdRem == 0L)
                ? 1.0F
                : 1.0F - (iaiCdRem / (float) MuramasaCombatHandler.IAI_COOLDOWN_TICKS);
        int row1Col = (iaiCdRem == 0L) ? 0xFFFFF08A : 0xFFC8A690;
        WeaponHudHelper.drawRowBar(g, font, panelX + 4, panelY + 3, panelW - 8,
                row1Text, row1Frac, row1Col, 0xAA241010, 0xFFD9981E, 0xFFFFF475);

        // Dòng 2: [R] Huyết Thệ Yêu Đao (12s active / 28s CD)
        String row2Text;
        float row2Frac;
        int row2Col;
        int r2Lo = 0xFFC81A2C;
        int r2Hi = 0xFFFF7A66;
        if (awakened && awakenRem > 0L) {
            row2Text = "✦ HUYẾT THỆ CÒN " + WeaponHudHelper.formatSeconds(awakenRem);
            row2Frac = awakenRem / (float) MuramasaCombatHandler.BLOOD_OATH_DURATION_TICKS;
            row2Col = WeaponHudHelper.lerpArgb(0xFFFF6E6E, 0xFFFFF08A, pulse);
            r2Lo = 0xFFE62030;
            r2Hi = 0xFFFFE820;
        } else if (awakenCdRem > 0L) {
            row2Text = "[" + keyR + "] Huyết Thệ " + WeaponHudHelper.formatSeconds(awakenCdRem);
            row2Frac = 1.0F - (awakenCdRem / (float) MuramasaCombatHandler.BLOOD_OATH_COOLDOWN_TICKS);
            row2Col = 0xFFB88488;
        } else {
            row2Text = "[" + keyR + "] Huyết Thệ Yêu Đao ★";
            row2Frac = 1.0F;
            row2Col = 0xFFFFB2B8;
        }
        WeaponHudHelper.drawRowBar(g, font, panelX + 4, panelY + 15, panelW - 8,
                row2Text, row2Frac, row2Col, 0xAA240E12, r2Lo, r2Hi);

        // Pill trạng thái phía trên
        int pillH = 11;
        int pillY = panelY - pillH - 2;
        String pillText;
        int pillBg;
        int pillBorder;
        int pillCol;
        if (awakened && awakenRem > 0L) {
            pillText = "✦ THỨC TỈNH · +35% ST · 15% HÚT MÁU";
            pillBg = 0xCC300A10;
            pillBorder = WeaponHudHelper.lerpArgb(0xFFE62030, 0xFFFFE820, pulse);
            pillCol = 0xFFFFEBA8;
        } else {
            pillText = drawn
                    ? "CHÉM 3 NHỊP [LMB] · TRA VỎ [G]"
                    : "SẴN SÀNG RÚT KIẾM [LMB] · VỎ SAYA";
            pillBg = 0xCC180A0C;
            pillBorder = 0xCCD4A028;
            pillCol = 0xFFFFDF94;
        }
        WeaponHudHelper.drawPill(g, font, panelX, pillY, panelW, pillH, pillText, pillBg, pillBorder, pillCol);
    }
}
