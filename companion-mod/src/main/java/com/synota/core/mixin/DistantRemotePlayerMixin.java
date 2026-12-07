package com.synota.core.mixin;

import com.synota.core.client.DistantPlayerClientHelper;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Ensures distant {@code RemotePlayer}s (and vehicles ridden by them) in unloaded client chunks:
 * <ol>
 *   <li>Stay in {@code ClientLevel.tickingEntities} via {@link Entity#isAlwaysTicking()} so movement
 *       interpolation ({@code lerpTo}), walking/running leg swings, arm swings, and elytra wings animate smoothly.</li>
 *   <li>Pass {@link Entity#shouldRenderAtSqrDistance(double)} out to {@code distantPlayerRenderDistance}.</li>
 * </ol>
 */
@Mixin(Entity.class)
public abstract class DistantRemotePlayerMixin {

    @Inject(method = "isAlwaysTicking()Z", at = @At("HEAD"), cancellable = true)
    private void synota$keepDistantPlayersTicking(CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (self.level() != null && self.level().isClientSide()
                && DistantPlayerClientHelper.getClientRenderDistance() > 0
                && DistantPlayerClientHelper.isDistantPlayerOrMount(self)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "shouldRenderAtSqrDistance(D)Z", at = @At("HEAD"), cancellable = true)
    private void synota$extendDistantPlayerRenderRange(double distSqr, CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (self.level() == null || !self.level().isClientSide()) return;
        if (!DistantPlayerClientHelper.isDistantPlayerOrMount(self)) return;

        int maxDist = DistantPlayerClientHelper.getClientRenderDistance();
        if (maxDist > 0 && distSqr <= (double) maxDist * (double) maxDist) {
            cir.setReturnValue(true);
        }
    }
}
