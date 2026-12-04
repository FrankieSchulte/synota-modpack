package com.synota.core.mixin;

import com.synota.core.perf.SynotaChunkSectionCounts;
import com.synota.core.perf.SynotaVoxySectionCopy;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Allows {@link SynotaVoxySectionCopy} to construct an isolated {@link LevelChunkSection}
 * clone without scanning all 4,096 blocks in {@code recalcBlockCounts()}, copying the source
 * section's already-valid {@code nonEmptyBlockCount}, {@code tickingBlockCount}, and
 * {@code tickingFluidCount} directly in O(1).
 */
@Mixin(LevelChunkSection.class)
public abstract class LevelChunkSectionFastCopyMixin implements SynotaChunkSectionCounts {
    @Shadow
    private short nonEmptyBlockCount;

    @Shadow
    private short tickingBlockCount;

    @Shadow
    private short tickingFluidCount;

    @Override
    public short synota$nonEmptyBlockCount() {
        return this.nonEmptyBlockCount;
    }

    @Override
    public short synota$tickingBlockCount() {
        return this.tickingBlockCount;
    }

    @Override
    public short synota$tickingFluidCount() {
        return this.tickingFluidCount;
    }

    @Inject(method = "recalcBlockCounts", at = @At("HEAD"), cancellable = true)
    private void synota$copyPrecomputedCounts(CallbackInfo ci) {
        LevelChunkSection src = SynotaVoxySectionCopy.FAST_COPY_SOURCE.get();
        if (src instanceof SynotaChunkSectionCounts counts) {
            this.nonEmptyBlockCount = counts.synota$nonEmptyBlockCount();
            this.tickingBlockCount = counts.synota$tickingBlockCount();
            this.tickingFluidCount = counts.synota$tickingFluidCount();
            ci.cancel();
        }
    }
}
