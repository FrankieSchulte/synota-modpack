package com.synota.core.mixin;

import com.synota.core.client.DistantPlayerClientHelper;
import net.minecraft.client.player.RemotePlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Extends {@link RemotePlayer#shouldRenderAtSqrDistance(double)} (which overrides {@code Entity}
 * without calling {@code super}) out to {@code distantPlayerRenderDistance} blocks.
 */
@Mixin(RemotePlayer.class)
public abstract class DistantRemotePlayerRangeMixin {

    @Inject(method = "shouldRenderAtSqrDistance(D)Z", at = @At("HEAD"), cancellable = true)
    private void synota$extendRemotePlayerRenderDistance(double distSqr, CallbackInfoReturnable<Boolean> cir) {
        int maxDist = DistantPlayerClientHelper.getClientRenderDistance();
        if (maxDist > 0 && distSqr <= (double) maxDist * (double) maxDist) {
            cir.setReturnValue(true);
        }
    }
}
