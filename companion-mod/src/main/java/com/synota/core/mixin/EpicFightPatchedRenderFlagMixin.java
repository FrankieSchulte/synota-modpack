package com.synota.core.mixin;

import com.synota.core.client.graphics.EpicFightEtfTextureGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Marks when Epic Fight is actively rendering a patched entity armature model so
 * {@link EpicFightEtfCompatMixin} can reject incompatible CEM/ETF texture variants that expect a
 * custom EMF {@code .jem} mesh instead of Epic Fight's vanilla-UV mesh.
 */
@Pseudo
@Mixin(targets = "yesman.epicfight.client.events.engine.RenderEngine", remap = false)
public abstract class EpicFightPatchedRenderFlagMixin {

    @Inject(method = "renderEntityArmatureModel", at = @At("HEAD"), require = 0)
    private void synota$enterEpicFightPatchedRender(CallbackInfo ci) {
        EpicFightEtfTextureGuard.enterPatchedRender();
    }

    @Inject(method = "renderEntityArmatureModel", at = @At("RETURN"), require = 0)
    private void synota$exitEpicFightPatchedRender(CallbackInfo ci) {
        EpicFightEtfTextureGuard.exitPatchedRender();
    }
}
