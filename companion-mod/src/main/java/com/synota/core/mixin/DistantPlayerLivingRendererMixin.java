package com.synota.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.synota.core.client.DistantPlayerClientHelper;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Extends the 64-block nameplate visibility gate in {@link LivingEntityRenderer#shouldShowName}
 * for non-sneaking {@link RemotePlayer}s out to {@code distantPlayerRenderDistance} while preserving
 * all vanilla team visibility, sneaking, and invisibility rules verbatim.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class DistantPlayerLivingRendererMixin {

    @WrapOperation(
            method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;)Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;distanceToSqr(Lnet/minecraft/world/entity/Entity;)D"
            ),
            require = 0
    )
    private double synota$extendDistantPlayerNametagRange(
            EntityRenderDispatcher dispatcher,
            Entity entity,
            Operation<Double> original
    ) {
        double distSq = original.call(dispatcher, entity);
        int maxDist = DistantPlayerClientHelper.getClientRenderDistance();
        if (maxDist > 0
                && entity instanceof RemotePlayer
                && !entity.isDiscrete()
                && distSq <= (double) maxDist * (double) maxDist) {
            return 0.0;
        }
        return distSq;
    }
}
