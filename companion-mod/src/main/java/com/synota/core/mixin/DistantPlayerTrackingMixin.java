package com.synota.core.mixin;

import com.synota.core.config.SynotaConfig;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerPlayerConnection;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;

/**
 * Extends server-side entity tracking ONLY for other {@link ServerPlayer} entities (and vehicles
 * currently ridden by a {@link ServerPlayer}) out to {@code distantPlayerVisibilityRange} blocks
 * (default 2,048), bypassing the server's chunk view-distance clamp so friends can see each other
 * moving across distant Voxy/Roxy landscapes without increasing mob/item tracking overhead.
 */
@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity")
public abstract class DistantPlayerTrackingMixin {
    @Shadow
    @Final
    ServerEntity serverEntity;

    @Shadow
    @Final
    Entity entity;

    @Shadow
    @Final
    private Set<ServerPlayerConnection> seenBy;

    @Inject(method = "updatePlayer(Lnet/minecraft/server/level/ServerPlayer;)V", at = @At("HEAD"), cancellable = true)
    private void synota$trackDistantPlayers(ServerPlayer viewer, CallbackInfo ci) {
        if (viewer == this.entity) return;
        if (!synota$isTrackablePlayerOrMount(this.entity)) return;

        int maxRange;
        try {
            maxRange = SynotaConfig.SERVER.distantPlayerVisibilityRange.get();
        } catch (IllegalStateException ignored) {
            // Config spec not yet bound during early startup
            return;
        }
        if (maxRange <= 0) return;

        Vec3 delta = viewer.position().subtract(this.entity.position());
        double horizDistSq = delta.x * delta.x + delta.z * delta.z;
        double maxRangeSq = (double) maxRange * (double) maxRange;

        if (horizDistSq <= maxRangeSq && this.entity.broadcastToPlayer(viewer)) {
            if (this.seenBy.add(viewer.connection)) {
                this.serverEntity.addPairing(viewer);
            }
            ci.cancel();
        }
        // Outside maxRange or hidden (e.g. spectator): fall through to vanilla updatePlayer for clean unpairing
    }

    @Unique
    private static boolean synota$isTrackablePlayerOrMount(Entity entity) {
        if (entity instanceof ServerPlayer) return true;
        if (entity == null || !entity.isVehicle()) return false;
        for (Entity passenger : entity.getIndirectPassengers()) {
            if (passenger instanceof ServerPlayer) {
                return true;
            }
        }
        return false;
    }
}
