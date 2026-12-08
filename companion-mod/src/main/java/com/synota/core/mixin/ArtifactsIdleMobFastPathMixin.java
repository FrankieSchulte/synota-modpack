package com.synota.core.mixin;

import com.synota.core.perf.SynotaEntityTickFastPath;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Short-circuits {@code ArtifactHooks#livingUpdate(LivingEntity)} for non-player mobs with no
 * equipped Curios/Accessories and no held Umbrella, while leaving {@code onKittySlippersLivingUpdate}
 * untouched so creepers still flee players wearing Kitty Slippers.
 */
@Pseudo
@Mixin(targets = "artifacts.event.ArtifactHooks", remap = false)
public abstract class ArtifactsIdleMobFastPathMixin {
    @Inject(
            method = "livingUpdate(Lnet/minecraft/world/entity/LivingEntity;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$skipIdleArtifactsUpdate(LivingEntity living, CallbackInfo ci) {
        if (SynotaEntityTickFastPath.shouldSkipArtifactsLivingUpdate(living)) {
            ci.cancel();
        }
    }
}
