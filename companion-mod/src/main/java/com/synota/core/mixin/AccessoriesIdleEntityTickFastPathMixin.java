package com.synota.core.mixin;

import com.synota.core.perf.SynotaEntityTickFastPath;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Short-circuits {@code AccessoriesEventHandler#onLivingEntityTick(LivingEntity)} for non-player
 * mobs with no Accessories holder data or verified-empty containers, avoiding per-tick HashMap,
 * AttributeBuilder, SlotReference, and String allocations across 1,000+ entities.
 */
@Pseudo
@Mixin(targets = "io.wispforest.accessories.impl.AccessoriesEventHandler", remap = false)
public abstract class AccessoriesIdleEntityTickFastPathMixin {
    @Inject(
            method = "onLivingEntityTick(Lnet/minecraft/world/entity/LivingEntity;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$skipIdleAccessoriesTick(LivingEntity entity, CallbackInfo ci) {
        if (SynotaEntityTickFastPath.shouldSkipAccessoriesTick(entity)) {
            ci.cancel();
        }
    }
}
