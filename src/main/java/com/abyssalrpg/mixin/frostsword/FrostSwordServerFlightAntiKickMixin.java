package com.abyssalrpg.mixin.frostsword;

import com.abyssalrpg.weapon.cultivation.frostsword.FrostSwordCultivationManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Isolated anti-flight-kick safeguard so Survival players soaring on **Băng Hồn Cổ Kiếm**
 * are NEVER disconnected by vanilla's `aboveGroundTickCount` flight check!
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class FrostSwordServerFlightAntiKickMixin {
    @Shadow
    public ServerPlayer player;

    @Shadow
    private int aboveGroundTickCount;

    @Inject(method = "tick", at = @At("HEAD"))
    private void abyssalrpg$frostSwordPreventFlightKick(CallbackInfo ci) {
        if (this.player != null && FrostSwordCultivationManager.hasFallImmunity(this.player.getUUID())) {
            this.aboveGroundTickCount = 0;
        }
    }
}
