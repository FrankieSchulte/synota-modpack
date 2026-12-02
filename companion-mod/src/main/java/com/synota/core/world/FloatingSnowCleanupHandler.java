package com.synota.core.world;

import com.synota.core.SynotaCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Lightweight server-side cleanup for floating {@code minecraft:snow} canopy rings left behind
 * when Streams Reflowing clears or clips modded snowy trees (e.g. Oh The Biomes We've Gone /
 * Terralith) during chunk generation without triggering neighbor updates.
 *
 * <p>Uses palette-level {@link LevelChunkSection#maybeHas(Predicate)} filtering on chunk load
 * and drains a strictly bounded queue (at most 3 already-loaded chunks per tick) without ever
 * force-loading chunks or disturbing valid snow on solid surfaces.
 */
public final class FloatingSnowCleanupHandler {
    private static final int MAX_QUEUED_CHUNKS_PER_DIM = 512;
    private static final int MAX_CHUNKS_PER_TICK = 3;
    private static final int MAX_POPS_PER_TICK = 16;
    private static final int SEA_LEVEL_MARGIN = 4;
    private static final int CLEANUP_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final Predicate<BlockState> IS_SNOW = state -> state.is(Blocks.SNOW);

    private static final class DimensionQueue {
        final ArrayDeque<ChunkPos> deque = new ArrayDeque<>();
        final Set<Long> queuedKeys = new HashSet<>();

        boolean offer(ChunkPos pos) {
            if (deque.size() >= MAX_QUEUED_CHUNKS_PER_DIM) {
                return false;
            }
            long key = pos.toLong();
            if (!queuedKeys.add(key)) {
                return false;
            }
            deque.addLast(pos);
            return true;
        }

        ChunkPos poll() {
            ChunkPos pos = deque.pollFirst();
            if (pos != null) {
                queuedKeys.remove(pos.toLong());
            }
            return pos;
        }

        boolean isEmpty() {
            return deque.isEmpty();
        }
    }

    private final Map<ResourceKey<Level>, DimensionQueue> queues = new HashMap<>();
    private final Object queueLock = new Object();

    @SubscribeEvent
    public void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!Level.OVERWORLD.equals(sl.dimension())) return;
        if (!(event.getChunk() instanceof LevelChunk lc)) return;

        int minY = sl.getChunkSource().getGenerator().getSeaLevel() - SEA_LEVEL_MARGIN;
        if (!hasSnowAtOrAbove(lc, minY)) return;

        enqueue(sl.dimension(), lc.getPos());
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server == null) return;

        int scanned = 0;
        int popped = 0;

        while (scanned < MAX_CHUNKS_PER_TICK && popped < MAX_POPS_PER_TICK) {
            ResourceKey<Level> dimKey = null;
            ChunkPos chunkPos = null;

            synchronized (queueLock) {
                if (queues.isEmpty()) break;
                Iterator<Map.Entry<ResourceKey<Level>, DimensionQueue>> it = queues.entrySet().iterator();
                while (it.hasNext()) {
                    Map.Entry<ResourceKey<Level>, DimensionQueue> entry = it.next();
                    DimensionQueue queue = entry.getValue();
                    chunkPos = queue.poll();
                    if (chunkPos != null) {
                        dimKey = entry.getKey();
                        if (queue.isEmpty()) {
                            it.remove();
                        }
                        break;
                    } else {
                        it.remove();
                    }
                }
            }

            if (dimKey == null || chunkPos == null) break;
            popped++;

            ServerLevel sl = server.getLevel(dimKey);
            if (sl == null) {
                synchronized (queueLock) {
                    queues.remove(dimKey);
                }
                continue;
            }

            // Never force-load an unloaded chunk.
            if (!sl.hasChunk(chunkPos.x, chunkPos.z)) continue;
            LevelChunk lc = sl.getChunkSource().getChunkNow(chunkPos.x, chunkPos.z);
            if (lc == null) continue;

            cleanFloatingSnow(sl, lc);
            scanned++;
        }
    }

    @SubscribeEvent
    public void onLevelUnload(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        synchronized (queueLock) {
            queues.remove(sl.dimension());
        }
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        synchronized (queueLock) {
            queues.clear();
        }
    }

    private void enqueue(ResourceKey<Level> dimension, ChunkPos pos) {
        synchronized (queueLock) {
            DimensionQueue queue = queues.computeIfAbsent(dimension, k -> new DimensionQueue());
            queue.offer(pos);
        }
    }

    private static boolean hasSnowAtOrAbove(LevelChunk lc, int minY) {
        LevelChunkSection[] sections = lc.getSections();
        int minSection = lc.getMinSection();

        for (int i = 0; i < sections.length; i++) {
            int baseY = SectionPos.sectionToBlockCoord(minSection + i);
            if (baseY + 15 < minY) continue;

            LevelChunkSection section = sections[i];
            if (section != null && !section.hasOnlyAir() && section.maybeHas(IS_SNOW)) {
                return true;
            }
        }
        return false;
    }

    private static void cleanFloatingSnow(ServerLevel sl, LevelChunk lc) {
        int minY = sl.getChunkSource().getGenerator().getSeaLevel() - SEA_LEVEL_MARGIN;
        LevelChunkSection[] sections = lc.getSections();
        int minSection = lc.getMinSection();
        ChunkPos chunkPos = lc.getPos();
        int chunkMinX = chunkPos.getMinBlockX();
        int chunkMinZ = chunkPos.getMinBlockZ();

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos belowPos = new BlockPos.MutableBlockPos();
        BlockState air = Blocks.AIR.defaultBlockState();
        int removed = 0;

        // Scan bottom-up across snow-containing sections so any stacked floating snow layers
        // also clear cleanly in a single pass.
        for (int sectionIdx = 0; sectionIdx < sections.length; sectionIdx++) {
            int baseY = SectionPos.sectionToBlockCoord(minSection + sectionIdx);
            if (baseY + 15 < minY) continue;

            LevelChunkSection section = sections[sectionIdx];
            if (section == null || section.hasOnlyAir() || !section.maybeHas(IS_SNOW)) continue;

            int localMinY = Math.max(0, minY - baseY);
            LevelChunkSection belowSection = sectionIdx > 0 ? sections[sectionIdx - 1] : null;

            for (int ly = localMinY; ly < 16; ly++) {
                int worldY = baseY + ly;
                for (int lz = 0; lz < 16; lz++) {
                    int worldZ = chunkMinZ + lz;
                    for (int lx = 0; lx < 16; lx++) {
                        BlockState state = section.getBlockState(lx, ly, lz);
                        if (!state.is(Blocks.SNOW)) continue;

                        BlockState below;
                        if (ly > 0) {
                            below = section.getBlockState(lx, ly - 1, lz);
                        } else if (sectionIdx > 0) {
                            below = (belowSection == null || belowSection.hasOnlyAir())
                                    ? air
                                    : belowSection.getBlockState(lx, 15, lz);
                        } else {
                            continue;
                        }

                        boolean floating = below.isAir();
                        if (!floating && !below.getFluidState().isEmpty()) {
                            belowPos.set(chunkMinX + lx, worldY - 1, worldZ);
                            floating = !Block.isFaceFull(below.getCollisionShape(lc, belowPos), Direction.UP);
                        }

                        if (floating) {
                            pos.set(chunkMinX + lx, worldY, worldZ);
                            sl.setBlock(pos, air, CLEANUP_FLAGS);
                            removed++;
                        }
                    }
                }
            }
        }

        if (removed > 0) {
            SynotaCore.LOGGER.debug("[Synota] Cleaned {} floating snow block(s) in chunk ({}, {})",
                    removed, chunkPos.x, chunkPos.z);
        }
    }
}
