package com.synota.core.mixin;

import com.synota.core.client.CarryOnRenderFixes;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Moves Carry On's third-person carried mob &amp; block rendering from {@code AFTER_PARTICLES}
 * (where Iris/Photon shaders have already closed the opaque deferred G-buffer pass and Carry On
 * disables depth testing on a glint-only buffer source) to {@code AFTER_ENTITIES} using
 * Minecraft's shared entity {@code BufferSource} with depth testing enabled.
 */
@Pseudo
@Mixin(targets = "tschipp.carryon.events.ClientEvents", remap = false)
public abstract class CarryOnThirdPersonStageMixin {

    @Inject(
            method = "onRenderLevel(Lnet/neoforged/neoforge/client/event/RenderLevelStageEvent;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$redirectCarryOnThirdPersonRender(RenderLevelStageEvent event, CallbackInfo ci) {
        RenderLevelStageEvent.Stage stage = event.getStage();
        if (stage == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            CarryOnRenderFixes.renderThirdPerson(event);
            ci.cancel();
        } else if (stage == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            // Suppress Carry On's legacy post-translucent / no-depth pass to prevent double rendering.
            ci.cancel();
        }
    }
}
