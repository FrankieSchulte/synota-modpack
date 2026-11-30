package com.synota.core.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Lightweight server-side AI unstuck nudge for Productive Bees spawned under tree canopies.
 * Every 60 ticks, inspects Productive Bees within 24 blocks of online players (zero chunk loads).
 * If a bee stays stationary (< 0.15 blocks) for 2 consecutive checks (~6 seconds) while under
 * foliage/solid blocks or with no active navigation path, gently nudges it toward nearby open air
 * and restarts navigation so it resumes normal flight and pollination.
 */
public final class BeeAiUnstuckHandler {
    private static final int CHECK_INTERVAL_TICKS = 60;
    private static final double SCAN_RADIUS = 24.0;
    private static final double STUCK_DIST_SQ = 0.15 * 0.15;
    private static final int REQUIRED_STUCK_CHECKS = 2;
    private static final int STALE_TRACK_TICKS = 600;
    private static final double NUDGE_SPEED = 0.12;
    private static final int[] DY_OFFSETS = {0, -1, 1, 2};
    private static final int[][] CARDINAL_DIRS = {
            {1, 0}, {1, 1}, {0, 1}, {-1, 1},
            {-1, 0}, {-1, -1}, {0, -1}, {1, -1}
    };

    private record TrackedBee(Vec3 lastPos, int stuckChecks, int lastSeenTick) {}

    private final Map<UUID, TrackedBee> trackedBees = new HashMap<>();

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!ModList.get().isLoaded("productivebees")) return;

        MinecraftServer server = event.getServer();
        if (server == null) return;
        int tick = server.getTickCount();
        if (tick % CHECK_INTERVAL_TICKS != 0) return;

        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (players.isEmpty()) return;

        Set<UUID> visitedThisPass = new HashSet<>();
        for (ServerPlayer sp : players) {
            if (sp.isSpectator()) continue;
            ServerLevel level = sp.serverLevel();
            AABB box = sp.getBoundingBox().inflate(SCAN_RADIUS);
            List<Bee> bees = level.getEntitiesOfClass(Bee.class, box, BeeAiUnstuckHandler::isCandidateProductiveBee);
            for (Bee bee : bees) {
                UUID id = bee.getUUID();
                if (!visitedThisPass.add(id)) continue;
                checkAndNudgeBee(level, bee, id, tick);
            }
        }

        if (tick % STALE_TRACK_TICKS == 0 && !trackedBees.isEmpty()) {
            trackedBees.entrySet().removeIf(e -> (tick - e.getValue().lastSeenTick()) > STALE_TRACK_TICKS);
        }
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        trackedBees.clear();
    }

    private static boolean isCandidateProductiveBee(Bee bee) {
        if (!bee.isAlive() || bee.isRemoved() || bee.isNoAi() || bee.isLeashed() || bee.isPassenger() || bee.isSleeping()) {
            return false;
        }
        ResourceLocation typeKey = ForgeRegistries.ENTITY_TYPES.getKey(bee.getType());
        return typeKey != null && "productivebees".equals(typeKey.getNamespace());
    }

    private void checkAndNudgeBee(ServerLevel level, Bee bee, UUID id, int tick) {
        Vec3 curPos = bee.position();
        TrackedBee prev = trackedBees.get(id);
        if (prev == null || curPos.distanceToSqr(prev.lastPos()) >= STUCK_DIST_SQ) {
            trackedBees.put(id, new TrackedBee(curPos, 0, tick));
            return;
        }

        int stuckCount = prev.stuckChecks() + 1;
        if (stuckCount < REQUIRED_STUCK_CHECKS) {
            trackedBees.put(id, new TrackedBee(curPos, stuckCount, tick));
            return;
        }

        boolean noActivePath = bee.getNavigation().isDone() || !bee.getNavigation().isInProgress();
        boolean obstructedAbove = isObstructedAbove(level, bee.blockPosition());
        if (obstructedAbove || noActivePath) {
            BlockPos openTarget = findOpenAirTarget(level, bee.blockPosition(), bee.getRandom());
            if (openTarget != null) {
                bee.getNavigation().stop();
                Vec3 targetCenter = Vec3.atCenterOf(openTarget);
                Vec3 dir = targetCenter.subtract(curPos);
                double len = dir.length();
                if (len > 1.0E-4) {
                    Vec3 impulse = dir.scale(NUDGE_SPEED / len);
                    bee.setDeltaMovement(bee.getDeltaMovement().add(impulse));
                    bee.hurtMarked = true;
                }
                bee.getNavigation().moveTo(targetCenter.x, targetCenter.y, targetCenter.z, 1.0);
            }
        }

        // Reset counter so the bee has another ~6s window to fly freely before any re-nudge
        trackedBees.put(id, new TrackedBee(curPos, 0, tick));
    }

    private static boolean isObstructedAbove(ServerLevel level, BlockPos pos) {
        for (int dy = 1; dy <= 2; dy++) {
            BlockPos check = pos.above(dy);
            if (!level.isLoaded(check)) continue;
            BlockState state = level.getBlockState(check);
            if (!state.isAir() && (state.is(BlockTags.LEAVES) || state.blocksMotion())) {
                return true;
            }
        }
        return false;
    }

    private static BlockPos findOpenAirTarget(ServerLevel level, BlockPos origin, RandomSource rng) {
        BlockPos fallback = null;
        int startAngle = rng.nextInt(CARDINAL_DIRS.length);

        for (int dist = 2; dist <= 4; dist++) {
            for (int i = 0; i < CARDINAL_DIRS.length; i++) {
                int[] d = CARDINAL_DIRS[(startAngle + i) % CARDINAL_DIRS.length];
                for (int dy : DY_OFFSETS) {
                    BlockPos candidate = origin.offset(d[0] * dist, dy, d[1] * dist);
                    if (!level.isLoaded(candidate)) continue;
                    if (!level.getBlockState(candidate).isAir()) continue;
                    BlockPos above = candidate.above();
                    if (!level.isLoaded(above) || !level.getBlockState(above).isAir()) continue;

                    // Strongly prefer a spot with clear air above it (escaping tight leaf canopies)
                    if (!isObstructedAbove(level, candidate)) {
                        return candidate;
                    }
                    if (fallback == null) {
                        fallback = candidate;
                    }
                }
            }
        }
        return fallback;
    }
}
