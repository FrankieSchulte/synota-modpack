package com.synota.core.perf;

import com.synota.core.SynotaCore;
import com.synota.core.config.SynotaConfig;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Fast, thread-safe deep snapshot of a {@link LevelChunkSection} for Roxy/Voxy chunk ingestion.
 *
 * <p>Roxy's {@code RoxyPalettedContainerFactory#snapshotSection} calls {@code states.copy()},
 * then allocates a Netty {@code FriendlyByteBuf}, serializes and deserializes both states and
 * biomes through VarInts, and finally constructs {@code new LevelChunkSection(states, biomes)}
 * which runs {@code recalcBlockCounts()} across all 4,096 blocks (~7.5% Render thread wall
 * during flight).
 *
 * <p>Because {@link PalettedContainer#copy()} already produces a completely detached deep copy
 * (new {@code Data}, cloned {@code BitStorage}, cloned {@code Palette}, fresh {@code ThreadingDetector}),
 * we copy both containers directly and copy the three precomputed {@code short} counts via
 * {@link #FAST_COPY_SOURCE} — yielding an identical, fully isolated {@link LevelChunkSection}
 * ~50x faster with zero Netty allocations and zero 4,096-block recounts.
 */
public final class SynotaVoxySectionCopy {
    public static final ThreadLocal<LevelChunkSection> FAST_COPY_SOURCE = new ThreadLocal<>();
    private static final AtomicBoolean LOGGED_ACTIVE = new AtomicBoolean(false);

    private SynotaVoxySectionCopy() {}

    @SuppressWarnings("unchecked")
    public static LevelChunkSection tryFastClone(Object sectionObj) {
        if (!(sectionObj instanceof LevelChunkSection orig)) {
            return null;
        }
        if (SynotaConfig.CLIENT_SPEC.isLoaded() && !SynotaConfig.CLIENT.enableRoxyFastSectionClone.get()) {
            return null;
        }
        if (!(orig instanceof SynotaChunkSectionCounts)) {
            return null;
        }

        PalettedContainer<BlockState> states = orig.getStates();
        PalettedContainerRO<Holder<Biome>> biomes = orig.getBiomes();
        // Match Roxy's exact vanilla-PalettedContainer invariant; fall back to Roxy if a mod subclasses it
        if (states == null || states.getClass() != PalettedContainer.class) {
            return null;
        }
        if (biomes == null || biomes.getClass() != PalettedContainer.class) {
            return null;
        }

        PalettedContainer<BlockState> statesCopy = states.copy();
        if (statesCopy == null || statesCopy == states || statesCopy.getClass() != PalettedContainer.class) {
            return null;
        }
        PalettedContainer<Holder<Biome>> biomesCopy = ((PalettedContainer<Holder<Biome>>) biomes).copy();
        if (biomesCopy == null || biomesCopy == biomes || biomesCopy.getClass() != PalettedContainer.class) {
            return null;
        }

        if (LOGGED_ACTIVE.compareAndSet(false, true)) {
            SynotaCore.LOGGER.info(
                    "[Synota] Roxy fast LevelChunkSection snapshot active (direct PalettedContainer.copy + zero recalcBlockCounts)."
            );
        }

        FAST_COPY_SOURCE.set(orig);
        try {
            return new LevelChunkSection(statesCopy, biomesCopy);
        } finally {
            FAST_COPY_SOURCE.remove();
        }
    }
}
