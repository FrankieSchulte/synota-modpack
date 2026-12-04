package com.synota.core.mixin;

import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Clamps Farmer's Delight {@code SkilletItem.getBarWidth(ItemStack)} strictly to {@code [0, 13]}.
 *
 * <p>In Farmer's Delight 1.3.4, {@code SkilletItem.getBarWidth()} computes
 * {@code Math.round(13.0F - player.getUseItemRemainingTicks() * 13.0F / getUseDuration(...))}
 * without clamping. Whenever {@code useItemRemainingTicks} goes negative or desyncs during cooking,
 * the orange cooking progress bar overflows out of its hotbar slot into adjacent slots.
 */
@Pseudo
@Mixin(targets = "vectorwing.farmersdelight.common.item.SkilletItem", remap = false)
public abstract class SkilletBarWidthMixin {
    @Inject(method = "getBarWidth", at = @At("RETURN"), cancellable = true, require = 0)
    private void synota$clampSkilletBarWidth(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        int raw = cir.getReturnValueI();
        int clamped = Mth.clamp(raw, 0, 13);
        if (clamped != raw) {
            cir.setReturnValue(clamped);
        }
    }
}
