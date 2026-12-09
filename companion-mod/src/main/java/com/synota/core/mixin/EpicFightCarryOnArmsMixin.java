package com.synota.core.mixin;

import com.synota.core.client.CarryOnRenderFixes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Temporarily falls back from Epic Fight's {@code PPlayerRenderer} to vanilla {@code PlayerRenderer}
 * only while a player is actively carrying a mob or block with Carry On. This lets Carry On's
 * {@code HumanoidModelMixin} raise both arms to cradle the carried mob/block in 3rd person and
 * keeps player body yaw 1:1 aligned with Carry On's held object placement.
 */
@Pseudo
@Mixin(targets = "yesman.epicfight.client.world.capabilites.entitypatch.player.AbstractClientPlayerPatch", remap = false)
public abstract class EpicFightCarryOnArmsMixin {

    @Inject(method = "overrideRender()Z", at = @At("RETURN"), cancellable = true, require = 0)
    private void synota$useVanillaCarryArms(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && CarryOnRenderFixes.isEntityPatchCarrying(this)) {
            cir.setReturnValue(false);
        }
    }
}
