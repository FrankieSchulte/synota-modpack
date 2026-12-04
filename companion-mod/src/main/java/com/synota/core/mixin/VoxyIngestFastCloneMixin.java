package com.synota.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.synota.core.perf.RoxySnapshotAdjuster;
import com.synota.core.perf.SynotaVoxySectionCopy;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Game-layer fast section snapshot mixin for Voxy's {@code VoxelIngestService}.
 *
 * <p>Activated only when {@link RoxySnapshotAdjuster} has stripped Roxy's slow ByteBuf
 * round-trip snapshot hooks (so Create/Copycats+ environments or MixinSquared-absent setups
 * never double-clone). Produces a fully isolated {@link LevelChunkSection} copy using
 * {@link SynotaVoxySectionCopy#cloneOrFallback(LevelChunkSection)} before Voxy hands it to
 * background {@code Dedicated Voxy Worker} threads.
 */
@Pseudo
@Mixin(targets = "me.cortex.voxy.common.world.service.VoxelIngestService", remap = false)
public abstract class VoxyIngestFastCloneMixin {

    @WrapOperation(
            method = "enqueueIngest(Lme/cortex/voxy/common/world/WorldEngine;Lnet/minecraft/world/level/chunk/LevelChunk;)Z",
            at = {
                    @At(
                            value = "INVOKE",
                            target = "Lme/cortex/voxy/common/world/service/VoxelIngestService;shouldIngestSection(Lnet/minecraft/world/level/chunk/LevelChunkSection;III)Z",
                            ordinal = 1,
                            remap = false
                    ),
                    @At(
                            value = "INVOKE",
                            target = "Lme/cortex/voxy/common/world/service/VoxelIngestService;shouldIngestSection(Lnet/minecraft/world/level/chunk/LevelChunkSection;III)Z",
                            ordinal = 2,
                            remap = false
                    )
            },
            require = 0,
            remap = false
    )
    private static boolean synota$fastSnapshotChunkSection(
            LevelChunkSection section,
            int sectionX,
            int sectionY,
            int sectionZ,
            Operation<Boolean> original,
            @Local(ordinal = 0) LocalRef<LevelChunkSection> queuedSection
    ) {
        if (!original.call(section, sectionX, sectionY, sectionZ)) {
            return false;
        }
        if (!RoxySnapshotAdjuster.isChunkSnapshotStripped()) {
            return true;
        }
        LevelChunkSection snapshot = SynotaVoxySectionCopy.cloneOrFallback(section);
        if (snapshot == null) {
            return false;
        }
        queuedSection.set(snapshot);
        return true;
    }

    @ModifyVariable(
            method = "rawIngest0(Lme/cortex/voxy/common/world/WorldEngine;Lnet/minecraft/world/level/chunk/LevelChunkSection;IIILnet/minecraft/world/level/chunk/DataLayer;Lnet/minecraft/world/level/chunk/DataLayer;)Z",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0,
            require = 0,
            remap = false
    )
    private LevelChunkSection synota$fastSnapshotRawSection(LevelChunkSection section) {
        if (!RoxySnapshotAdjuster.isRawSnapshotStripped() || section == null) {
            return section;
        }
        LevelChunkSection snapshot = SynotaVoxySectionCopy.cloneOrFallback(section);
        return snapshot != null ? snapshot : section;
    }
}
