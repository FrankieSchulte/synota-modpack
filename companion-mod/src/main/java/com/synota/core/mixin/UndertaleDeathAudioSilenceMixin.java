package com.synota.core.mixin;

import com.synota.core.client.UndertaleDeathScreenMultiplayerFix;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Silences all non-Undertale-Death-Screen sounds and boss music while the Undertale Death Screen
 * is open, preventing boss music tick loops (Cataclysm, Mowzie's, Bosses of Mass Destruction, etc.)
 * and multiplayer world audio from playing over the death animation and Determination track.
 */
@Mixin(SoundEngine.class)
public abstract class UndertaleDeathAudioSilenceMixin {

    @Inject(method = "play", at = @At("HEAD"), cancellable = true)
    private void synota$silenceNonDeathSoundsOnPlay(SoundInstance sound, CallbackInfo ci) {
        if (UndertaleDeathScreenMultiplayerFix.isSilencingNonDeathAudio()
                && !UndertaleDeathScreenMultiplayerFix.isAllowedOnDeathScreen(sound)) {
            ci.cancel();
        }
    }

    @Inject(method = "playDelayed", at = @At("HEAD"), cancellable = true)
    private void synota$silenceNonDeathSoundsOnPlayDelayed(SoundInstance sound, int delay, CallbackInfo ci) {
        if (UndertaleDeathScreenMultiplayerFix.isSilencingNonDeathAudio()
                && !UndertaleDeathScreenMultiplayerFix.isAllowedOnDeathScreen(sound)) {
            ci.cancel();
        }
    }
}
