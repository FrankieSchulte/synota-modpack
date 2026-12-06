package com.synota.core.mixin;

import com.synota.core.client.UndertaleDeathScreenMultiplayerFix;
import net.minecraft.client.sounds.MusicManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Prevents vanilla {@link MusicManager} from starting or ticking background music while the
 * Undertale Death Screen is open.
 */
@Mixin(MusicManager.class)
public abstract class UndertaleDeathMusicSilenceMixin {

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void synota$silenceVanillaMusicOnDeathScreen(CallbackInfo ci) {
        if (UndertaleDeathScreenMultiplayerFix.isSilencingNonDeathAudio()) {
            ci.cancel();
        }
    }
}
