package com.synota.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Throttles vanilla rain splash particle &amp; VoxelShape collision spawning inside
 * {@link LevelRenderer#tickRain} from Fancy density (100 probes/tick = 2,000/sec) down to Fast
 * density (25 probes/tick = 500/sec), cutting rain CPU collision checks and translucent shader
 * particle overdraw by 75% while preserving ground rain splashes and ambient rain sound.
 */
@Mixin(LevelRenderer.class)
public abstract class RainPerformanceMixin {

    @WrapOperation(
            method = "tickRain(Lnet/minecraft/client/Camera;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/Minecraft;useFancyGraphics()Z"
            )
    )
    private boolean synota$useFastRainSplashDensity(Operation<Boolean> original) {
        return false;
    }
}
