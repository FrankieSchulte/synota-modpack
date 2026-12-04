package com.synota.core.mixin;

import com.synota.core.perf.IncendiumTickTagTracker;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Notifies {@link IncendiumTickTagTracker} in O(1) whenever Incendium's {@code in.ticking_entity}
 * tag is added to or removed from a server-side entity.
 */
@Mixin(Entity.class)
public abstract class EntityTagTrackerMixin {
    @Shadow
    public abstract Level level();

    @Inject(method = "addTag(Ljava/lang/String;)Z", at = @At("RETURN"))
    private void synota$onAddTag(String tag, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()
                && IncendiumTickTagTracker.TARGET_TAG.equals(tag)
                && !this.level().isClientSide()) {
            IncendiumTickTagTracker.onTagAdded((Entity) (Object) this);
        }
    }

    @Inject(method = "removeTag(Ljava/lang/String;)Z", at = @At("RETURN"))
    private void synota$onRemoveTag(String tag, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()
                && IncendiumTickTagTracker.TARGET_TAG.equals(tag)
                && !this.level().isClientSide()) {
            IncendiumTickTagTracker.onTagRemoved((Entity) (Object) this);
        }
    }
}
