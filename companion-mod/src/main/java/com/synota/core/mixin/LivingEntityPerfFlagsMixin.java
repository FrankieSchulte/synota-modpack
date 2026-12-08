package com.synota.core.mixin;

import com.synota.core.perf.SynotaLivingTickFlags;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Adds two lightweight boolean flags to {@link LivingEntity} for O(1) idle-mob tick fast paths.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityPerfFlagsMixin implements SynotaLivingTickFlags {
    @Unique
    private boolean synota$hadCaelusChest = false;

    @Unique
    private boolean synota$hadArtifactsActivity = false;

    @Override
    public boolean synota$hadCaelusChest() {
        return this.synota$hadCaelusChest;
    }

    @Override
    public void synota$setHadCaelusChest(boolean value) {
        this.synota$hadCaelusChest = value;
    }

    @Override
    public boolean synota$hadArtifactsActivity() {
        return this.synota$hadArtifactsActivity;
    }

    @Override
    public void synota$setHadArtifactsActivity(boolean value) {
        this.synota$hadArtifactsActivity = value;
    }
}
