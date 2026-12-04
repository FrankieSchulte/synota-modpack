package com.synota.core.mixin;

import com.synota.core.client.EpicFightNonCombatHelper;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prevents Epic Fight from hijacking left-click attack inputs when holding items whose primary
 * combat/utility controls conflict with Epic Fight's forced battle mode (Scorched Guns firearms
 * and Farmer's Delight cooking skillets).
 */
@Pseudo
@Mixin(targets = "yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch", remap = false)
public abstract class EpicFightNonCombatAttackMixin {
    @Inject(method = "canPlayAttackAnimation", at = @At("HEAD"), cancellable = true, require = 0)
    private void synota$yieldToNonEpicFightItems(CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && EpicFightNonCombatHelper.shouldBypassEpicFightControls(mc.player)) {
            cir.setReturnValue(false);
        }
    }
}
