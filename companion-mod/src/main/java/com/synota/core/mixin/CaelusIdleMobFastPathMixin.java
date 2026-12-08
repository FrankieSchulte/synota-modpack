package com.synota.core.mixin;

import com.synota.core.perf.SynotaEntityTickFastPath;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Short-circuits {@code CaelusEvents#livingTick(LivingEntity)} for non-player mobs wearing no
 * chest item (after allowing one cleanup tick if a chest item was previously equipped).
 */
@Pseudo
@Mixin(targets = "com.illusivesoulworks.caelus.common.CaelusEvents", remap = false)
public abstract class CaelusIdleMobFastPathMixin {
    @Inject(
            method = "livingTick(Lnet/minecraft/world/entity/LivingEntity;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$skipIdleCaelusTick(LivingEntity living, CallbackInfo ci) {
        if (SynotaEntityTickFastPath.shouldSkipCaelusTick(living)) {
            ci.cancel();
        }
    }
}
