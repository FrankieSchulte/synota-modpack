package com.synota.core.mixin;

import com.synota.core.compat.SmallShipsConfigGuard;
import net.neoforged.fml.event.config.ModConfigEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Suppresses Small Ships' {@code IllegalStateException: Cannot call getFullPath() on non-file config
 * null at path smallships-server.toml} uncaught exception on server shutdown / world exit by
 * skipping {@link ModConfigEvent.Unloading} and non-file config events before
 * {@code CommonModBus.initRegisterConfigs} calls {@code ModConfig#getFullPath()}.
 */
@Pseudo
@Mixin(targets = "com.talhanation.smallships.neoforge.common.CommonModBus", remap = false)
public abstract class SmallShipsConfigUnloadMixin {

    @Inject(
            method = "initRegisterConfigs(Lnet/neoforged/fml/event/config/ModConfigEvent;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$skipUnloadingConfig(ModConfigEvent event, CallbackInfo ci) {
        if (SmallShipsConfigGuard.shouldSkipConfigEvent(event)) {
            ci.cancel();
        }
    }
}
