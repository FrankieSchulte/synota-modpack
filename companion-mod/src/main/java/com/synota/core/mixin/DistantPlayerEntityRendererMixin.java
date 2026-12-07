package com.synota.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.synota.core.client.DistantPlayerClientHelper;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Handles three client rendering requirements for distant {@link RemotePlayer}s beyond loaded chunks:
 * <ol>
 *   <li>Tests frustum visibility using the projective proxy AABB (bypassing both {@code zFar} frustum
 *       clipping and Sodium's loaded-section entity culling while preserving FOV culling).</li>
 *   <li>Provides natural daylight/ambient light coordinates in unloaded chunks (where Minecraft's
 *       light engine otherwise returns {@code 0}, making distant players pitch black).</li>
 *   <li>Extends NeoForge's nameplate distance check for non-sneaking distant players.</li>
 * </ol>
 */
@Mixin(EntityRenderer.class)
public abstract class DistantPlayerEntityRendererMixin<T extends Entity> {

    @Inject(
            method = "shouldRender(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDD)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private void synota$shouldRenderDistantPlayer(
            T entity,
            Frustum frustum,
            double camX,
            double camY,
            double camZ,
            CallbackInfoReturnable<Boolean> cir
    ) {
        int maxDist = DistantPlayerClientHelper.getClientRenderDistance();
        if (maxDist <= 0 || !DistantPlayerClientHelper.isDistantPlayerOrMount(entity)) return;

        double dx = entity.getX() - camX;
        double dy = entity.getY() - camY;
        double dz = entity.getZ() - camZ;
        double distSq = dx * dx + dy * dy + dz * dz;

        boolean unloaded = DistantPlayerClientHelper.isInUnloadedChunk(entity);
        double depthFar = DistantPlayerClientHelper.currentDepthFar();
        double proxyDist = DistantPlayerClientHelper.computeProxyDistance(depthFar);

        // Leave close-range players inside loaded chunks completely to vanilla + Sodium
        if (!unloaded && distSq <= proxyDist * proxyDist) {
            return;
        }

        if (DistantPlayerClientHelper.isIrisShadowPass()) {
            cir.setReturnValue(false);
            return;
        }

        if (distSq > (double) maxDist * (double) maxDist) {
            cir.setReturnValue(false);
            return;
        }

        if (entity.noCulling) {
            cir.setReturnValue(true);
            return;
        }

        AABB aabb = entity.getBoundingBoxForCulling().inflate(0.5);
        if (aabb.hasNaN() || aabb.getSize() == 0.0) {
            aabb = new AABB(
                    entity.getX() - 2.0, entity.getY() - 2.0, entity.getZ() - 2.0,
                    entity.getX() + 2.0, entity.getY() + 2.0, entity.getZ() + 2.0
            );
        }

        double dist = Math.sqrt(distSq);
        double scale = DistantPlayerClientHelper.computeProxyScale(dist, depthFar);
        AABB testAabb = DistantPlayerClientHelper.scaleAabbTowardCamera(aabb, camX, camY, camZ, scale);
        cir.setReturnValue(frustum.isVisible(testAabb));
    }

    @Inject(method = "getSkyLightLevel(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/BlockPos;)I", at = @At("HEAD"), cancellable = true)
    private void synota$unloadedDistantPlayerSkyLight(T entity, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if (DistantPlayerClientHelper.isDistantPlayerOrMount(entity)
                && !entity.level().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
            cir.setReturnValue(entity.level().dimensionType().hasSkyLight() ? 15 : 0);
        }
    }

    @Inject(method = "getBlockLightLevel(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/BlockPos;)I", at = @At("HEAD"), cancellable = true)
    private void synota$unloadedDistantPlayerBlockLight(T entity, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if (DistantPlayerClientHelper.isDistantPlayerOrMount(entity)
                && !entity.level().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
            cir.setReturnValue(entity.isOnFire() ? 15 : 4);
        }
    }

    @WrapOperation(
            method = "renderNameTag(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/network/chat/Component;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IF)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/neoforged/neoforge/client/ClientHooks;isNameplateInRenderDistance(Lnet/minecraft/world/entity/Entity;D)Z"
            ),
            require = 0
    )
    private boolean synota$allowDistantPlayerNameplate(Entity entity, double squareDistance, Operation<Boolean> original) {
        if (original.call(entity, squareDistance)) {
            return true;
        }
        int maxDist = DistantPlayerClientHelper.getClientRenderDistance();
        return maxDist > 0
                && entity instanceof RemotePlayer
                && !entity.isDiscrete()
                && squareDistance <= (double) maxDist * (double) maxDist;
    }
}
