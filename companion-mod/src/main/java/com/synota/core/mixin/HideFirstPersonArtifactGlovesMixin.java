package com.synota.core.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Disables Artifacts &amp; Reliquified Artifacts first-person arm glove rendering unconditionally
 * (defense-in-depth alongside {@code artifacts/client.toml}).
 */
@Pseudo
@Mixin(targets = "artifacts.equipment.client.EquipmentRenderingManager", remap = false)
public abstract class HideFirstPersonArtifactGlovesMixin {

    @Inject(method = "renderArm", at = @At("HEAD"), cancellable = true, require = 0)
    private static void synota$hideFirstPersonArtifactGloves(CallbackInfo ci) {
        ci.cancel();
    }
}
