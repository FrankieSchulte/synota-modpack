package com.synota.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.synota.core.client.DistantPlayerClientHelper;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nullable;

/**
 * Allows distant {@code RemotePlayer}s (and their mounts) outside loaded vanilla chunks to pass
 * {@code LevelRenderer.renderLevel}'s compiled-section gate and renders players beyond {@code zFar}
 * via sub-pixel exact camera-relative projective proxy scaling so they never get far-plane clipped
 * and never disturb Iris/Photon/Solas shader {@code far} uniforms.
 */
@Mixin(LevelRenderer.class)
public abstract class DistantPlayerLevelRendererMixin {
    @Shadow
    @Nullable
    private ClientLevel level;

    @Shadow
    @Final
    private EntityRenderDispatcher entityRenderDispatcher;

    @WrapOperation(
            method = "renderLevel",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;isSectionCompiled(Lnet/minecraft/core/BlockPos;)Z"
            ),
            require = 0
    )
    private boolean synota$allowDistantPlayersInUnloadedSections(
            LevelRenderer instance,
            BlockPos pos,
            Operation<Boolean> original
    ) {
        if (original.call(instance, pos)) {
            return true;
        }
        if (DistantPlayerClientHelper.isIrisShadowPass()) {
            return false;
        }
        return DistantPlayerClientHelper.isDistantPlayerAt(this.level, pos);
    }

    @Inject(
            method = "renderEntity(Lnet/minecraft/world/entity/Entity;DDDFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void synota$projectiveProxyDistantPlayer(
            Entity entity,
            double camX,
            double camY,
            double camZ,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            CallbackInfo ci
    ) {
        if (DistantPlayerClientHelper.getClientRenderDistance() <= 0) return;
        if (!DistantPlayerClientHelper.isDistantPlayerOrMount(entity)) return;

        boolean unloaded = DistantPlayerClientHelper.isInUnloadedChunk(entity);
        if (unloaded && DistantPlayerClientHelper.isIrisShadowPass()) {
            ci.cancel();
            return;
        }

        double x = Mth.lerp(partialTick, entity.xOld, entity.getX());
        double y = Mth.lerp(partialTick, entity.yOld, entity.getY());
        double z = Mth.lerp(partialTick, entity.zOld, entity.getZ());

        double dx = x - camX;
        double dy = y - camY;
        double dz = z - camZ;
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);

        double depthFar = DistantPlayerClientHelper.currentDepthFar();
        double scale = DistantPlayerClientHelper.computeProxyScale(dist, depthFar);
        if (scale >= 0.999999) {
            return; // Within safe zFar: render natively at true world position
        }

        float yaw = Mth.lerp(partialTick, entity.yRotO, entity.getYRot());
        float s = (float) scale;

        poseStack.pushPose();
        poseStack.translate(dx * scale, dy * scale, dz * scale);
        poseStack.scale(s, s, s);
        this.entityRenderDispatcher.render(
                entity,
                0.0,
                0.0,
                0.0,
                yaw,
                partialTick,
                poseStack,
                bufferSource,
                this.entityRenderDispatcher.getPackedLightCoords(entity, partialTick)
        );
        poseStack.popPose();
        ci.cancel();
    }
}
