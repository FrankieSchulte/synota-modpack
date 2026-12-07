package com.synota.core.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Suppresses Weather Glass's truncated first-join toast and chat notice
 * ("Weather Glass found glass / In ... Off to be safe: turn it on in the settings, Glass from other mods.")
 * while leaving Weather Glass's in-game settings screen fully functional.
 */
@Pseudo
@Mixin(targets = "com.duffopuffo.weatherglass.client.GlassBlocks", remap = false)
public abstract class WeatherGlassSilentToastMixin {

    @Inject(
            method = "toast(Lnet/minecraft/client/Minecraft;Ljava/util/List;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$suppressWeatherGlassToast(Minecraft mc, List<String> mods, CallbackInfo ci) {
        ci.cancel();
    }

    @Inject(
            method = "announce(Lnet/minecraft/client/Minecraft;Ljava/util/List;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$suppressWeatherGlassAnnounce(Minecraft mc, List<String> mods, CallbackInfo ci) {
        ci.cancel();
    }
}
