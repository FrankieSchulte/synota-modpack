package com.synota.core.mixin;

import com.synota.core.client.RollingDownSwimBridge;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Restores 3D vertical swimming (pitch/roll steering plus Space/Shift ascent &amp; descent) when
 * both Epic Fight and Rolling Down in the Deep are installed.
 *
 * <p>Epic Fight's {@code MixinLocalPlayer} overrides {@code LocalPlayer.moveRelative(float, Vec3)}
 * to call {@code EpicFightCameraAPI.getRelativeMove(Vec3, float)} without invoking
 * {@code super.moveRelative(...)}, which bypassed Rolling Down in the Deep's {@code EntityMixin}.
 */
@Pseudo
@Mixin(targets = "yesman.epicfight.api.client.camera.EpicFightCameraAPI", remap = false)
public abstract class EpicFightRollingSwimCompatMixin {

    @Inject(
            method = "getRelativeMove(Lnet/minecraft/world/phys/Vec3;F)Lnet/minecraft/world/phys/Vec3;",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void synota$bridgeRollingDownSwimVelocity(
            Vec3 relative,
            float amount,
            CallbackInfoReturnable<Vec3> cir
    ) {
        Vec3 rollingVelocity = RollingDownSwimBridge.tryComputeRollingSwimVelocity(relative, amount);
        if (rollingVelocity != null) {
            cir.setReturnValue(rollingVelocity);
        }
    }
}
