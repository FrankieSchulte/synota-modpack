package com.synota.core.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.synota.core.client.CarryOnRenderFixes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces Carry On's fixed-0.8 / close-up first-person entity framing with screen-safe visual
 * bounds framing so short-hitbox mobs with tall shells/models (such as Hybrid Aquatic's Hermit
 * Crab) and large mobs never clip into the camera lens or block the crosshair/screen.
 */
@Pseudo
@Mixin(targets = "tschipp.carryon.client.render.CarriedObjectRender", remap = false)
public abstract class CarryOnFirstPersonEntityMixin {

    @Inject(
            method = "drawFirstPersonEntity(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/PoseStack;IF)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$drawSafeFirstPersonEntity(
            Player player,
            MultiBufferSource buffer,
            PoseStack matrix,
            int light,
            float partialTicks,
            CallbackInfo ci
    ) {
        CarryOnRenderFixes.renderFirstPersonEntity(player, buffer, matrix, light, partialTicks);
        ci.cancel();
    }
}
