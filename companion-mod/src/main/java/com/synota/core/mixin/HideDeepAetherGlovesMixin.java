package com.synota.core.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Disables Deep Aether's {@code SkyjadeGlovesRenderer} overrides for third-person and first-person
 * rendering so Skyjade / Stormforged / Stratus gloves never render weirdly on players.
 */
@Pseudo
@Mixin(targets = "io.github.razordevs.deep_aether.client.renderer.accessory.SkyjadeGlovesRenderer", remap = false)
public abstract class HideDeepAetherGlovesMixin {

    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    private void synota$hideDeepAetherGlovesThirdPerson(CallbackInfo ci) {
        ci.cancel();
    }

    @Inject(method = "renderFirstPerson", at = @At("HEAD"), cancellable = true, require = 0)
    private void synota$hideDeepAetherGlovesFirstPerson(CallbackInfo ci) {
        ci.cancel();
    }
}
