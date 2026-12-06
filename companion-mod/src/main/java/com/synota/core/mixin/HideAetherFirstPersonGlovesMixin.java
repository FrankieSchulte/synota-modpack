package com.synota.core.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Disables The Aether &amp; Deep Aether's {@code GlovesRenderer} in both third-person and
 * first-person arm rendering so Aether gloves never render weirdly on player models or arms.
 */
@Pseudo
@Mixin(targets = "com.aetherteam.aether.client.renderer.accessory.GlovesRenderer", remap = false)
public abstract class HideAetherFirstPersonGlovesMixin {

    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    private void synota$hideAetherGlovesThirdPerson(CallbackInfo ci) {
        ci.cancel();
    }

    @Inject(method = "renderOnFirstPerson", at = @At("HEAD"), cancellable = true, require = 0)
    private void synota$hideAetherGlovesOnFirstPerson(CallbackInfo ci) {
        ci.cancel();
    }

    @Inject(method = "renderFirstPerson", at = @At("HEAD"), cancellable = true, require = 0)
    private void synota$hideAetherGlovesFirstPerson(CallbackInfo ci) {
        ci.cancel();
    }
}
