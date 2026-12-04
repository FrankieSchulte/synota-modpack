package com.synota.core.mixin;

import com.synota.core.perf.SynotaDioramaBakerCap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Caps Diorama's {@code MapLevel.BAKER_COUNT} static initializer ({@code Math.min(4, cores / 3)})
 * so background tile baking stays within the host's CPU and commit-RAM budget.
 */
@Pseudo
@Mixin(targets = "dev.diorama.render.MapLevel", remap = false)
public abstract class DioramaBakerThreadCapMixin {
    @Redirect(
            method = "<clinit>",
            at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(II)I"),
            require = 0
    )
    private static int synota$capDioramaBakerPool(int originalMax, int coresDiv3) {
        return SynotaDioramaBakerCap.computeCappedBakers(originalMax, coresDiv3);
    }
}
