package com.synota.core.mixin;

import com.synota.core.perf.SynotaRelicsFastPath;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.function.Predicate;

/**
 * Eliminates Java Stream ({@code ReferencePipeline.toList}) allocations inside
 * {@code RelicStacks$Lookup#select} whenever {@code sources} is empty (99%+ of calls).
 */
@Pseudo
@Mixin(targets = "it.hurts.sskirillss.relics.utils.RelicStacks$Lookup", remap = false)
public abstract class RelicStacksLookupFastEmptyMixin {
    @Shadow
    private LivingEntity entity;

    @Shadow
    private List<?> sources;

    @Inject(
            method = "select(Ljava/util/function/Predicate;)Lit/hurts/sskirillss/relics/utils/RelicStacks;",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void synota$fastEmptySelect(Predicate<?> predicate, CallbackInfoReturnable<Object> cir) {
        if (this.sources == null || this.sources.isEmpty()) {
            Object empty = SynotaRelicsFastPath.newEmptyRelicStacks(this.entity);
            if (empty != null) {
                cir.setReturnValue(empty);
            }
        }
    }
}
