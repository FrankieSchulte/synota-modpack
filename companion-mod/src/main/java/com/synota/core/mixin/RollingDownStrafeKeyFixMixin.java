package com.synota.core.mixin;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;

/**
 * Fixes a mapping-port typo in {@code rolling-down-in-the-deep-0.2.1+1.21.1-neoforge}, where
 * {@code StrafeRollModifiers.applyStrafeRoll} checked {@code options.keyLeft.isDown() && !options.keyLeft.isDown()}
 * in both left and right strafe branches (always false) instead of comparing {@code keyLeft} vs {@code keyRight}.
 */
@Pseudo
@Mixin(targets = "dev.enjarai.rollingdowninthedeep.StrafeRollModifiers", remap = false)
public abstract class RollingDownStrafeKeyFixMixin {

    @Redirect(
            method = "applyStrafeRoll(Lnl/enjarai/doabarrelroll/api/rotation/RotationInstant;Lnl/enjarai/doabarrelroll/api/event/RollContext;)Lnl/enjarai/doabarrelroll/api/rotation/RotationInstant;",
            slice = @Slice(
                    to = @At(
                            value = "FIELD",
                            target = "Ldev/enjarai/rollingdowninthedeep/config/SwimConfig;strafeRollStrength:D",
                            opcode = Opcodes.GETFIELD,
                            ordinal = 0
                    )
            ),
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/Options;keyLeft:Lnet/minecraft/client/KeyMapping;",
                    opcode = Opcodes.GETFIELD,
                    ordinal = 1
            ),
            require = 0
    )
    private static KeyMapping synota$fixLeftStrafeRightKeyCheck(Options options) {
        return options.keyRight;
    }

    @Redirect(
            method = "applyStrafeRoll(Lnl/enjarai/doabarrelroll/api/rotation/RotationInstant;Lnl/enjarai/doabarrelroll/api/event/RollContext;)Lnl/enjarai/doabarrelroll/api/rotation/RotationInstant;",
            slice = @Slice(
                    from = @At(
                            value = "FIELD",
                            target = "Ldev/enjarai/rollingdowninthedeep/config/SwimConfig;strafeYawStrength:D",
                            opcode = Opcodes.GETFIELD,
                            ordinal = 0
                    )
            ),
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/Options;keyLeft:Lnet/minecraft/client/KeyMapping;",
                    opcode = Opcodes.GETFIELD,
                    ordinal = 0
            ),
            require = 0
    )
    private static KeyMapping synota$fixRightStrafeRightKeyCheck(Options options) {
        return options.keyRight;
    }
}
