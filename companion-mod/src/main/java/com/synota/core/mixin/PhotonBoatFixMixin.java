package com.synota.core.mixin;

import com.synota.core.client.graphics.PhotonShaderState;
import net.minecraft.client.renderer.entity.BoatRenderer;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Prevents boat {@code RenderType.waterMask()} quads from rendering during Iris's shadow pass.
 *
 * <p>Iris maps {@code getRendertypeWaterMaskShader()} to {@code SHADOW_ENTITIES_CUTOUT} when
 * {@code ShadowRenderer.ACTIVE} is {@code true}. Because {@code water_mask} uses {@code NO_TEXTURE},
 * Photon's {@code shadow.fsh} samples whatever texture was last bound and casts a solid rectangular
 * shadow lid across the inside of every boat whenever entity shadows are enabled.
 */
@Mixin(BoatRenderer.class)
public abstract class PhotonBoatFixMixin {

    @Redirect(
            method = "render(Lnet/minecraft/world/entity/vehicle/Boat;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/vehicle/Boat;isUnderWater()Z"
            )
    )
    private boolean synota$skipBoatWaterMaskInShadowPass(Boat boat) {
        if (PhotonShaderState.isIrisShadowPassActive()) {
            return true;
        }
        return boat.isUnderWater();
    }
}
