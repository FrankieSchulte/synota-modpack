package com.synota.core.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "it.hurts.sskirillss.relics.client.screen.description.relic.widgets.BigRelicCardWidget", remap = false)
public abstract class BigRelicCardMixin {
    @ModifyArg(method = "renderItem", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(DDD)V"), index = 2, require = 1)
    private double synota$liftRotatingItem(double z) {
        return z + 50.0;
    }
}
