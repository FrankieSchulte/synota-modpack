package com.synota.core.perf;

/**
 * Per-{@link net.minecraft.world.entity.LivingEntity} lightweight state flags used by
 * server-side idle-mob tick fast paths (Caelus, Artifacts) so unequipping an item always
 * allows one final cleanup tick before returning to O(1) idle skipping.
 */
public interface SynotaLivingTickFlags {
    boolean synota$hadCaelusChest();

    void synota$setHadCaelusChest(boolean value);

    boolean synota$hadArtifactsActivity();

    void synota$setHadArtifactsActivity(boolean value);
}
