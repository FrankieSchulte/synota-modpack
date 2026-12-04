package com.synota.core.perf;

/**
 * Duck interface implemented on {@link net.minecraft.world.level.chunk.LevelChunkSection}
 * by {@code LevelChunkSectionFastCopyMixin} to copy precomputed block/fluid counts in O(1)
 * without re-scanning all 4,096 blocks via {@code recalcBlockCounts()}.
 */
public interface SynotaChunkSectionCounts {
    short synota$nonEmptyBlockCount();

    short synota$tickingBlockCount();

    short synota$tickingFluidCount();
}
