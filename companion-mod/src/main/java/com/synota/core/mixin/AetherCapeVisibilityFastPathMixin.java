package com.synota.core.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Eliminates Aether's Render-Thread {@code ForkJoinPool} stall inside
 * {@code AetherMixinHooks#isCapeVisible(LivingEntity)}, which passes {@code parallel = true} to
 * {@link java.util.stream.StreamSupport#stream(java.util.Spliterator, boolean)} twice on 1-slot
 * Accessories containers every time {@code AbstractClientPlayer#getSkin()} or
 * {@code Player#isModelPartShown()} is queried (10+ times per frame per player).
 *
 * <p>Switching both streams to sequential ({@code parallel = false}) preserves exact cape visibility
 * semantics while eliminating ~1.43% Render Thread {@code ForkJoinTask.invoke} stalls.
 */
@Pseudo
@Mixin(targets = "com.aetherteam.aether.mixin.AetherMixinHooks", remap = false)
public abstract class AetherCapeVisibilityFastPathMixin {

    @ModifyArg(
            method = "isCapeVisible(Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/item/ItemStack;",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/stream/StreamSupport;stream(Ljava/util/Spliterator;Z)Ljava/util/stream/Stream;"
            ),
            index = 1,
            require = 0
    )
    private static boolean synota$avoidParallelCapeStream(boolean parallel) {
        return false;
    }
}
