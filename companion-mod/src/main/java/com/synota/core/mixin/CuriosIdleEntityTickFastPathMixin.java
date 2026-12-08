package com.synota.core.mixin;

import com.synota.core.perf.SynotaEntityTickFastPath;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Short-circuits {@code CuriosEventHandler#tick(EntityTickEvent$Post)} for non-player entities
 * that have no Curios inventory attached (or a verified-empty snapshot).
 */
@Pseudo
@Mixin(targets = "top.theillusivec4.curios.common.event.CuriosEventHandler", remap = false)
public abstract class CuriosIdleEntityTickFastPathMixin {
    @Inject(
            method = "tick(Lnet/neoforged/neoforge/event/tick/EntityTickEvent$Post;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void synota$skipIdleCuriosTick(EntityTickEvent.Post event, CallbackInfo ci) {
        if (SynotaEntityTickFastPath.shouldSkipCuriosTick(event)) {
            ci.cancel();
        }
    }
}
