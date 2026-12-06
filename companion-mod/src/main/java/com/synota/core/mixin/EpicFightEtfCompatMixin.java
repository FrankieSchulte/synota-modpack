package com.synota.core.mixin;

import com.synota.core.client.graphics.EpicFightEtfTextureGuard;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prevents ETF from swapping an Epic Fight-patched mob's texture to a CEM-expanded variant (such as
 * Reimagined's {@code 128x256} {@code skeleton2.png} on a {@code 64x32} Epic Fight skeleton mesh)
 * that renders garbled or mostly invisible without its corresponding EMF {@code .jem} model.
 */
@Pseudo
@Mixin(targets = "traben.entity_texture_features.utils.ETFUtils2", remap = false)
public abstract class EpicFightEtfCompatMixin {

    @Inject(
            method = "getETFVariantNotNullForInjector(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/resources/ResourceLocation;",
            at = @At("RETURN"),
            cancellable = true,
            require = 0
    )
    private static void synota$rejectIncompatibleCemVariantForEpicFight(
            ResourceLocation original,
            CallbackInfoReturnable<ResourceLocation> cir
    ) {
        if (!EpicFightEtfTextureGuard.isInPatchedRender()) {
            return;
        }
        ResourceLocation variant = cir.getReturnValue();
        if (EpicFightEtfTextureGuard.isIncompatibleVariant(original, variant)) {
            cir.setReturnValue(original);
        }
    }
}
