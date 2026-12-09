package com.synota.core.mixin;

import com.synota.core.client.SynotaMultiTierHeartsHelper;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces Overflowing Bars' single flat vanilla-orange overflow heart renderer with Synota 2.0's
 * 9-tier Reimagined-matched heart bar (Red → Orange → Yellow → Green → Cyan → Blue → Purple →
 * Magenta → White/Pearl) using matching animated shrunk half-hearts layered over the lower tier.
 */
@Pseudo
@Mixin(targets = "fuzs.overflowingbars.client.gui.HealthBarRenderer", remap = false)
public abstract class OverflowingBarsHeartsMixin {
    @Shadow
    private RandomSource random;

    @Inject(method = "renderHearts", at = @At("HEAD"), cancellable = true, require = 0)
    private void synota$renderMultiTierHearts(
            GuiGraphics guiGraphics,
            Player player,
            int posX,
            int posY,
            int height,
            float maxHealth,
            int currentHealth,
            int displayHealth,
            int absorptionAmount,
            boolean renderHighlight,
            CallbackInfo ci
    ) {
        if (SynotaMultiTierHeartsHelper.renderHearts(
                guiGraphics,
                player,
                this.random,
                posX,
                posY,
                height,
                maxHealth,
                currentHealth,
                displayHealth,
                absorptionAmount,
                renderHighlight
        )) {
            ci.cancel();
        }
    }
}
