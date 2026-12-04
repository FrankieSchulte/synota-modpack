package com.synota.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.synota.core.config.SynotaConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Iterator;

/**
 * Adds a per-tick time budget (default 1.5 ms normal / 1.0 ms fast flight) and snapshot count cap
 * to Diorama's {@code MapSession.tickSession} (replacing Diorama's unbounded 24-snapshots-per-tick
 * burst on the Render thread), and defers far-edge chunk scheduling during >15 blocks/s flight so
 * rapid travel never stalls frame pacing.
 */
@Pseudo
@Mixin(targets = "dev.diorama.MapSession", remap = false)
public abstract class DioramaChunkThrottleMixin {
    // 15 blocks/s at 20 TPS = 0.75 blocks/tick -> 0.5625 blocks^2/tick^2
    @Unique
    private static final double SYNOTA$FAST_FLIGHT_DIST_SQ = 0.75 * 0.75;
    @Unique
    private static final double SYNOTA$TELEPORT_DIST_SQ = 128.0 * 128.0;

    @Unique
    private static volatile boolean synota$fastFlightActive = false;

    @Unique
    private long synota$deadlineNanos = Long.MAX_VALUE;

    @Unique
    private int synota$snapshotsTakenThisTick = 0;

    @Unique
    private int synota$maxSnapshotsThisTick = 24;

    @Unique
    private boolean synota$throttleEnabledThisTick = false;

    @Unique
    private double synota$lastViewerX = 0.0;

    @Unique
    private double synota$lastViewerZ = 0.0;

    @Unique
    private boolean synota$hasLastPos = false;

    @Unique
    private int synota$fastFlightHoldTicks = 0;

    @Inject(method = "tickSession(Lnet/minecraft/client/Minecraft;)V", at = @At("HEAD"), require = 0)
    private void synota$beginTickBudget(Minecraft mc, CallbackInfo ci) {
        this.synota$snapshotsTakenThisTick = 0;

        boolean loaded = SynotaConfig.CLIENT_SPEC.isLoaded();
        boolean enabled = !loaded || SynotaConfig.CLIENT.enableDioramaChunkThrottle.get();
        this.synota$throttleEnabledThisTick = enabled;
        if (!enabled) {
            synota$fastFlightActive = false;
            this.synota$deadlineNanos = Long.MAX_VALUE;
            this.synota$maxSnapshotsThisTick = 24;
            return;
        }

        Entity viewer = mc != null ? mc.getCameraEntity() : null;
        if (viewer == null && mc != null) {
            viewer = mc.player;
        }
        if (viewer != null) {
            double vx = viewer.getX();
            double vz = viewer.getZ();
            if (this.synota$hasLastPos) {
                double dx = vx - this.synota$lastViewerX;
                double dz = vz - this.synota$lastViewerZ;
                double distSq = dx * dx + dz * dz;
                if (distSq > SYNOTA$TELEPORT_DIST_SQ) {
                    this.synota$fastFlightHoldTicks = 0;
                } else if (distSq >= SYNOTA$FAST_FLIGHT_DIST_SQ) {
                    this.synota$fastFlightHoldTicks = 10; // 0.5 s hysteresis to prevent jitter flapping
                } else if (this.synota$fastFlightHoldTicks > 0) {
                    this.synota$fastFlightHoldTicks--;
                }
            }
            this.synota$lastViewerX = vx;
            this.synota$lastViewerZ = vz;
            this.synota$hasLastPos = true;
        } else {
            this.synota$hasLastPos = false;
            this.synota$fastFlightHoldTicks = 0;
        }

        boolean fastFlight = this.synota$fastFlightHoldTicks > 0;
        synota$fastFlightActive = fastFlight;

        double budgetMs = fastFlight
                ? (loaded ? SynotaConfig.CLIENT.dioramaFastFlightBudgetMs.get() : 1.0)
                : (loaded ? SynotaConfig.CLIENT.dioramaTickBudgetMs.get() : 1.5);
        this.synota$maxSnapshotsThisTick = fastFlight
                ? (loaded ? SynotaConfig.CLIENT.dioramaFastFlightMaxSnapshotsPerTick.get() : 4)
                : (loaded ? SynotaConfig.CLIENT.dioramaMaxSnapshotsPerTick.get() : 8);
        this.synota$deadlineNanos = System.nanoTime() + (long) (budgetMs * 1_000_000.0);
    }

    @WrapOperation(
            method = "tickSession(Lnet/minecraft/client/Minecraft;)V",
            at = @At(value = "INVOKE", target = "Ljava/util/Iterator;hasNext()Z"),
            require = 0
    )
    private boolean synota$enforceSnapshotBudget(Iterator<?> iterator, Operation<Boolean> original) {
        if (this.synota$throttleEnabledThisTick && this.synota$snapshotsTakenThisTick >= 1) {
            if (this.synota$snapshotsTakenThisTick >= this.synota$maxSnapshotsThisTick
                    || System.nanoTime() >= this.synota$deadlineNanos) {
                return false;
            }
        }
        return original.call(iterator);
    }

    @Inject(
            method = "tickSession(Lnet/minecraft/client/Minecraft;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Ldev/diorama/data/ChunkSnapshot;take(Lnet/minecraft/world/level/chunk/LevelChunk;Lnet/minecraft/client/multiplayer/ClientLevel;)Ldev/diorama/data/ChunkSnapshot;",
                    shift = At.Shift.AFTER
            ),
            require = 0
    )
    private void synota$countSnapshotTaken(Minecraft mc, CallbackInfo ci) {
        this.synota$snapshotsTakenThisTick++;
    }

    @Inject(
            method = "chunkLoaded(Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/world/level/chunk/LevelChunk;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$deferFarChunksDuringFastFlight(ClientLevel level, LevelChunk chunk, CallbackInfo ci) {
        if (!synota$fastFlightActive || chunk == null) {
            return;
        }
        boolean loaded = SynotaConfig.CLIENT_SPEC.isLoaded();
        if (loaded && !SynotaConfig.CLIENT.enableDioramaChunkThrottle.get()) {
            return;
        }
        int maxRadius = loaded ? SynotaConfig.CLIENT.dioramaFastFlightSkipChunkRadius.get() : 6;
        if (maxRadius <= 0) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.level() != level) {
            return;
        }
        ChunkPos pos = chunk.getPos();
        int playerCx = player.blockPosition().getX() >> 4;
        int playerCz = player.blockPosition().getZ() >> 4;
        int chebyshev = Math.max(Math.abs(pos.x - playerCx), Math.abs(pos.z - playerCz));
        if (chebyshev > maxRadius) {
            // Skip immediate scheduling; Diorama's 40-tick sweepLoadedChunks backfills nearby chunks once the player approaches/slows
            ci.cancel();
        }
    }
}
