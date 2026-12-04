package com.synota.core.mixin;

import com.synota.core.perf.SynotaVoxySectionCopy;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Replaces Roxy's heavy {@code RoxyCopycatsCompat#cloneSection} (Netty ByteBuf round-trip
 * + 4,096-block {@code recalcBlockCounts()}) with {@link SynotaVoxySectionCopy#tryFastClone}.
 * Falls back transparently to Roxy's original implementation for non-standard containers.
 */
@Pseudo
@Mixin(targets = "net.rasanovum.roxy.compat.RoxyCopycatsCompat", remap = false)
public abstract class RoxySectionCloneFastPathMixin {
    @Inject(
            method = "cloneSection(Ljava/lang/Object;)Ljava/lang/Object;",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$fastCloneSection(Object section, CallbackInfoReturnable<Object> cir) {
        LevelChunkSection fast = SynotaVoxySectionCopy.tryFastClone(section);
        if (fast != null) {
            cir.setReturnValue(fast);
        }
    }
}
