package com.synota.core.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Disables Relics &amp; Reliquified Artifacts wearable render layers ({@code HandsLayer},
 * {@code BackLayer}, {@code BeltLayer}, etc.) on player models. Relics attaches its own
 * {@code EquippableRelicLayer} subclasses directly to {@code PlayerRenderer}, bypassing both
 * {@code CuriosLayer} and Artifacts' client config.
 */
@Pseudo
@Mixin(targets = "it.hurts.sskirillss.relics.client.layer.EquippableRelicLayer", remap = false)
public abstract class HideRelicsPlayerRenderMixin {

    @Inject(
            method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void synota$hideRelicsOnPlayers(
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            LivingEntity livingEntity,
            float limbSwing,
            float limbSwingAmount,
            float partialTicks,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            CallbackInfo ci
    ) {
        if (livingEntity instanceof Player) {
            ci.cancel();
        }
    }
}
