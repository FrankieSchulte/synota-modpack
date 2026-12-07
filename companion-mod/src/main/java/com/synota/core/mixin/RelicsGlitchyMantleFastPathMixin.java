package com.synota.core.mixin;

import com.synota.core.perf.SynotaRelicsFastPath;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Eliminates per-collision-shape {@code RelicStacks$Lookup} + {@code List.stream().anyMatch(...)}
 * allocations inside {@code GlitchyMantleItem#canWalkOnAir} and {@code #canPhase} whenever the
 * colliding entity definitely does not hold a Glitchy Mantle (99.9%+ of calls).
 */
@Pseudo
@Mixin(targets = "it.hurts.sskirillss.relics.items.relics.back.GlitchyMantleItem", remap = false)
public abstract class RelicsGlitchyMantleFastPathMixin {

    @Inject(
            method = "canWalkOnAir(Lnet/minecraft/world/entity/LivingEntity;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$fastAbsentCanWalkOnAir(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        if (SynotaRelicsFastPath.definitelyLacksGlitchyMantle(entity)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(
            method = "canPhase(Lnet/minecraft/world/entity/LivingEntity;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$fastAbsentCanPhase(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        if (SynotaRelicsFastPath.definitelyLacksGlitchyMantle(entity)) {
            cir.setReturnValue(false);
        }
    }
}
