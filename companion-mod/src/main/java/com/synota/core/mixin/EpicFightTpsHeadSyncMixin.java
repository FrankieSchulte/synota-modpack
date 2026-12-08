package com.synota.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.synota.core.client.EpicFightTpsHeadSyncHelper;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Syncs Epic Fight decoupled TPS camera look angles (yaw while standing still, and pitch) in
 * {@link LocalPlayer#sendPosition()} so remote players see smooth head movement instead of a
 * permanently frozen head when a player looks around in third-person mode.
 */
@Mixin(LocalPlayer.class)
public abstract class EpicFightTpsHeadSyncMixin {

    @WrapOperation(
            method = "sendPosition()V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/player/LocalPlayer;getYRot()F"
            ),
            require = 1
    )
    private float synota$syncTpsCameraYaw(LocalPlayer instance, Operation<Float> original) {
        return EpicFightTpsHeadSyncHelper.resolveSendYRot(instance, original.call(instance));
    }

    @WrapOperation(
            method = "sendPosition()V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/player/LocalPlayer;getXRot()F"
            ),
            require = 1
    )
    private float synota$syncTpsCameraPitch(LocalPlayer instance, Operation<Float> original) {
        return EpicFightTpsHeadSyncHelper.resolveSendXRot(instance, original.call(instance));
    }
}
