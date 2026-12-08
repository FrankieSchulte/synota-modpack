package com.synota.core.mixin;

import com.synota.core.compat.PlayerReviveWaterFix;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prevents Epic Fight's {@code ControlEngine} from suppressing or consuming vanilla
 * {@code keyAttack} clicks/state while the local player is downed/bleeding out in PlayerRevive,
 * so holding left-click to give up works reliably in Epic Fight 21.17+.
 */
@Pseudo
@Mixin(targets = "yesman.epicfight.client.events.engine.ControlEngine", remap = false)
public abstract class EpicFightBleedingAttackMixin {

    @Inject(method = "shouldDisableVanillaAttack", at = @At("HEAD"), cancellable = true, require = 0)
    private static void synota$allowAttackHoldWhileBleeding(CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && PlayerReviveWaterFix.isPlayerBleeding(mc.player)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "maybeAttack", at = @At("HEAD"), cancellable = true, require = 0)
    private void synota$skipEpicFightAttackWhileBleeding(CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && PlayerReviveWaterFix.isPlayerBleeding(mc.player)) {
            ci.cancel();
        }
    }
}
