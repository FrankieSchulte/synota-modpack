package com.synota.core.mixin;

import com.synota.core.client.SynotaTypingLockTracker;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prevents InvMove from passing WASD / Space / Sprint movement keys through whenever
 * ANY text field is focused (JEI search bar, Creative Search, FTB Library text inputs,
 * Sophisticated Storage/Backpack search, Refined Storage grids, etc.).
 */
@Pseudo
@Mixin(targets = "me.pieking1215.invmove.InvMove", remap = false)
public class SynotaInvMoveTypingLockMixin {

    @Inject(
            method = "allowMovementInScreen(Lnet/minecraft/client/gui/screens/Screen;)Z",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void synota$blockMovementWhileTyping(Screen screen, CallbackInfoReturnable<Boolean> cir) {
        if (SynotaTypingLockTracker.isAnyTextInputFocused(screen)) {
            SynotaTypingLockTracker.releaseMovementKeys();
            cir.setReturnValue(false);
        }
    }
}
