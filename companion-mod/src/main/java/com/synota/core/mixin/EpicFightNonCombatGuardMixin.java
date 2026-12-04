package com.synota.core.mixin;

import com.synota.core.client.EpicFightNonCombatHelper;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Prevents Epic Fight's right-click Guard skill from intercepting aiming (Scorched Guns firearms)
 * or cooking (Farmer's Delight Skillet).
 */
@Pseudo
@Mixin(targets = "yesman.epicfight.client.events.engine.ControlEngine", remap = false)
public abstract class EpicFightNonCombatGuardMixin {
    @Inject(method = "maybeGuard", at = @At("HEAD"), cancellable = true, require = 0)
    private void synota$cancelGuardForFirearmsAndSkillet(CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && EpicFightNonCombatHelper.shouldBypassEpicFightControls(mc.player)) {
            ci.cancel();
        }
    }
}
