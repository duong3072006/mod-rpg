package com.abyssalrpg.client.hud;

import com.abyssalrpg.client.SeaWeaponsClientState;
import com.abyssalrpg.client.TogetsuClientState;
import com.abyssalrpg.combat.SeaWeaponsCombatHandler;
import com.abyssalrpg.item.SeaTridentItem;
import com.abyssalrpg.registry.ModItems;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/**
 * HUD gọn bên trái thanh Hotbar cho **Hải Thần Đinh Ba (`abyssalrpg:sea_trident`)**:
 * - Dòng 1: `[RMB] Sóng Thần` (Hồi chiêu 8.0s).
 * - Dòng 2: `[R] Thập Thương` (Hồi chiêu 11.0s).
 */
public final class SeaWeaponsHudRenderer {
    private SeaWeaponsHudRenderer() {}

    public static void render(GuiGraphics g, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.options.hideGui) return;
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.SEA_TRIDENT)) return;

        long now = mc.level.getGameTime();
        float pt = deltaTracker.getGameTimeDeltaPartialTick(true);
        boolean creative = player.getAbilities().instabuild;
        long waveRem = creative ? 0L : Math.max(0L, SeaTridentItem.getWaveCooldownUntil(stack) - now);
        long skillRem = creative ? 0L : Math.max(0L, SeaTridentItem.getSkillCooldownUntil(stack) - now);
        float waveFrac = 1.0F - Mth.clamp(waveRem / (float) SeaWeaponsCombatHandler.TIDAL_WAVE_COOLDOWN_TICKS, 0.0F, 1.0F);
        float skillFrac = 1.0F - Mth.clamp(skillRem / (float) SeaWeaponsCombatHandler.SKILL_COOLDOWN_TICKS, 0.0F, 1.0F);

        float normalCdFrac = SeaWeaponsClientState.getNormalAttackCooldownRemainingFrac(pt);

        int panelW = 136;
        int panelH = (normalCdFrac > 0.01F) ? 33 : 29;
        int panelX = WeaponHudHelper.computePanelX(g, player, panelW);
        int panelY = g.guiHeight() - panelH;

        g.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xC408131E);
        int border = (waveRem == 0L && skillRem == 0L) ? 0xE82CE0FF : 0xCC2A78A8;
        g.renderOutline(panelX, panelY, panelW, panelH, border);

        Font font = mc.font;
        String keyR = TogetsuClientState.getFuseKeyDisplayName();

        // Dòng 1: [RMB] Sóng Thần (8.0s CD)
        String waveText = (waveRem == 0L)
                ? "[RMB] Sóng Thần ★"
                : String.format(Locale.ROOT, "[RMB] Sóng Thần %.1fs", waveRem / 20.0F);
        WeaponHudHelper.drawRowBar(g, font, panelX + 4, panelY + 3, panelW - 8, waveText, waveFrac,
                waveRem == 0L ? 0xFFA8F6FF : 0xFF7CA8C4, 0xAA0C1D2E, 0xFF38C4FF, 0xFFD8FCFF);

        // Dòng 2: [R] Thập Thương (11.0s CD)
        String row2Text = (skillRem == 0L)
                ? "[" + keyR + "] Thập Thương ★"
                : String.format(Locale.ROOT, "[%s] Thập Thương %.1fs", keyR, skillRem / 20.0F);
        float row2Frac = skillFrac;
        int row2Col = skillRem == 0L ? 0xFF9DF2FF : 0xFF7CA8C4;
        int r2Lo = 0xFF2288BB;
        int r2Hi = 0xFFE8FFFF;
        WeaponHudHelper.drawRowBar(g, font, panelX + 4, panelY + 15, panelW - 8, row2Text, row2Frac, row2Col, 0xAA0C1D2E, r2Lo, r2Hi);

        // Pill trạng thái phía trên đồng nhất bảng Excalibur
        int pillH = 11;
        int pillY = panelY - pillH - 2;
        String pillText = "ĐINH BA PHÉP (32b) · COMBO 5 NHỊP";
        WeaponHudHelper.drawPill(g, font, panelX, pillY, panelW, pillH,
                pillText, 0xCC071826, (waveRem == 0L && skillRem == 0L) ? 0xFF2CE0FF : 0xCC2A78A8, 0xFFD0FAFF);

        // Thanh nhịp 0.8s (16 ticks) đánh thường mảnh gọn ở đáy khung để canh nhịp combo mượt mà
        if (normalCdFrac > 0.01F) {
            int barX = panelX + 4;
            int barY = panelY + 28;
            int barW = panelW - 8;
            float readyFrac = 1.0F - normalCdFrac;
            g.fill(barX, barY, barX + barW, barY + 2, 0xAA0C1D2E);
            int fillW = Math.round(barW * Mth.clamp(readyFrac, 0.0F, 1.0F));
            if (fillW > 0) {
                g.fill(barX, barY, barX + fillW, barY + 2, 0xFF4CE8FF);
            }
        }
    }
}
