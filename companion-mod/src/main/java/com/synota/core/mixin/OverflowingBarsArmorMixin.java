package com.synota.core.mixin;

import com.synota.core.client.SynotaMultiTierArmorHelper;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces Overflowing Bars' flat vanilla-styled armor and armor toughness bars with Synota 2.0's
 * 8-tier Reimagined-matched beveled steel/gemstone chestplates and shields while preserving
 * Overflowing Bars' row-count badges and layout.
 */
@Pseudo
@Mixin(targets = "fuzs.overflowingbars.client.gui.ArmorBarRenderer", remap = false)
public abstract class OverflowingBarsArmorMixin {

    @Inject(
            method = "renderArmorBar(Lnet/minecraft/client/gui/GuiGraphics;IILnet/minecraft/world/entity/player/Player;Lnet/minecraft/util/profiling/ProfilerFiller;Z)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$renderMultiTierArmorBar(
            GuiGraphics guiGraphics,
            int posX,
            int posY,
            Player player,
            ProfilerFiller profiler,
            boolean unfocused,
            CallbackInfo ci
    ) {
        if (SynotaMultiTierArmorHelper.renderArmorBar(guiGraphics, posX, posY, player, profiler, unfocused)) {
            ci.cancel();
        }
    }

    @Inject(
            method = "renderToughnessBar(Lnet/minecraft/client/gui/GuiGraphics;IILnet/minecraft/world/entity/player/Player;Lnet/minecraft/util/profiling/ProfilerFiller;ZZ)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$renderMultiTierToughnessBar(
            GuiGraphics guiGraphics,
            int posX,
            int posY,
            Player player,
            ProfilerFiller profiler,
            boolean leftSide,
            boolean unfocused,
            CallbackInfo ci
    ) {
        if (SynotaMultiTierArmorHelper.renderToughnessBar(guiGraphics, posX, posY, player, profiler, leftSide, unfocused)) {
            ci.cancel();
        }
    }
}
