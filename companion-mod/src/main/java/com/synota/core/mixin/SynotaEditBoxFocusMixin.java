package com.synota.core.mixin;

import com.synota.core.client.SynotaTypingLockTracker;
import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tracks focus and active text input on every {@link EditBox} (including overlay boxes like
 * JEI's {@code GuiTextFieldFilter} that are not attached to {@code Screen.children()}) so
 * movement keys are reliably locked whenever the player is typing anywhere.
 */
@Mixin(EditBox.class)
public class SynotaEditBoxFocusMixin {

    @Inject(method = "setFocused", at = @At("TAIL"))
    private void synota$trackEditBoxFocus(boolean focused, CallbackInfo ci) {
        SynotaTypingLockTracker.onEditBoxFocusChanged((EditBox) (Object) this, focused);
    }

    @Inject(method = "charTyped", at = @At("HEAD"))
    private void synota$trackEditBoxChar(char codePoint, int modifiers, CallbackInfoReturnable<Boolean> cir) {
        SynotaTypingLockTracker.onEditBoxInput((EditBox) (Object) this);
    }

    @Inject(method = "keyPressed", at = @At("HEAD"))
    private void synota$trackEditBoxKey(int keyCode, int scanCode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
        SynotaTypingLockTracker.onEditBoxInput((EditBox) (Object) this);
    }
}
