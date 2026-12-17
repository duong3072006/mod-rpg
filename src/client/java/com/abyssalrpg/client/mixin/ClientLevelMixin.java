package com.abyssalrpg.client.mixin;

import com.abyssalrpg.client.WezaemonArenaClientState;
import com.abyssalrpg.structure.WezaemonArenaManager;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Locks the local client arena atmosphere to a starry moonlit midnight (`18000` ticks)
 * whenever the player is inside an active **Wezaemon the Tombguard** cherry blossom boss fight.
 */
@Mixin(ClientLevel.ClientLevelData.class)
public abstract class ClientLevelMixin {
    @ModifyReturnValue(method = "getDayTime", at = @At("RETURN"))
    private long abyssalrpg$lockWezaemonMoonlitNight(long original) {
        return WezaemonArenaClientState.isMoonlitNightLocked()
                ? WezaemonArenaManager.MOONLIT_NIGHT_TIME
                : original;
    }
}
