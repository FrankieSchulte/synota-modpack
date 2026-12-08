package com.synota.core.mixin;

import com.synota.core.compat.PlayerReviveServerFixes;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Patches PlayerRevive 2.1.3's {@code PlayerReviveServer.removePlayerAsHelper(Player)}, which
 * removed helpers from {@code revivingPlayers} without sending {@code HelperPacket(null, false)}
 * to clear their client revive overlay (and spuriously posted {@code ReviveCancelEvent} for every
 * online player even when not helping).
 */
@Pseudo
@Mixin(targets = "team.creative.playerrevive.server.PlayerReviveServer", remap = false)
public abstract class PlayerReviveRemoveHelperMixin {

    @Inject(
            method = "removePlayerAsHelper(Lnet/minecraft/world/entity/player/Player;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$removePlayerAsHelperAndSyncClient(Player player, CallbackInfo ci) {
        PlayerReviveServerFixes.removePlayerAsHelperCleanly(player);
        ci.cancel();
    }
}
