package com.synota.core.mixin;

import com.synota.core.perf.SynotaEnigmaticFastPath;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Short-circuits {@code AnnihilatingSword$Events#onTick(EntityTickEvent$Pre)} when the entity has
 * no active annihilating boost/sweep state and no stale {@code annihilating_boost} modifier to clear.
 */
@Pseudo
@Mixin(targets = "auviotre.enigmatic.legacy.contents.item.tools.AnnihilatingSword$Events", remap = false)
public abstract class EnigmaticAnnihilatingSwordFastPathMixin {

    @Inject(
            method = "onTick(Lnet/neoforged/neoforge/event/tick/EntityTickEvent$Pre;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$fastSkipIdleAnnihilatingTick(EntityTickEvent.Pre event, CallbackInfo ci) {
        if (SynotaEnigmaticFastPath.shouldSkipAnnihilatingTick(event)) {
            ci.cancel();
        }
    }
}
