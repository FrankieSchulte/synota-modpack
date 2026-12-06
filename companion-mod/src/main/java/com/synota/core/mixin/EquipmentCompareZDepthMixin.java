package com.synota.core.mixin;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Fixes Equipment Compare comparison tooltips rendering behind chest/inventory item stack counts
 * when Legendary Tooltips is installed.
 *
 * <p>Inventory slot counts render at {@code z = 300} ({@code 100} from {@code AbstractContainerScreen}
 * + {@code 200} from {@code GuiGraphics.renderItemDecorations}). Legendary Tooltips'
 * {@code fixLayering} offsets tooltips by {@code -(90 + 30 * index)}, pushing comparison tooltip
 * {@code index = 1} down to {@code 400 - 120 = 280 < 300}. Lifting {@code ComparisonTooltips.drawTooltip}
 * by {@code +200} puts primary at {@code 510} and comparisons at {@code 480}, cleanly above all slot
 * overlays while preserving relative tooltip stacking order.
 */
@Pseudo
@Mixin(targets = "com.anthonyhilyard.equipmentcompare.gui.ComparisonTooltips", remap = false)
public abstract class EquipmentCompareZDepthMixin {

    @Inject(method = "drawTooltip", at = @At("HEAD"), require = 0)
    private static void synota$liftComparisonTooltipZ(
            GuiGraphics guiGraphics,
            ClientTooltipPositioner positioner,
            ItemStack stack,
            Rect2i rect,
            List<ClientTooltipComponent> components,
            Font font,
            Screen screen,
            int maxWidth,
            boolean isEquipped,
            int index,
            CallbackInfo ci
    ) {
        if (guiGraphics != null) {
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(0.0F, 0.0F, 200.0F);
        }
    }

    @Inject(method = "drawTooltip", at = @At("RETURN"), require = 0)
    private static void synota$restoreComparisonTooltipZ(
            GuiGraphics guiGraphics,
            ClientTooltipPositioner positioner,
            ItemStack stack,
            Rect2i rect,
            List<ClientTooltipComponent> components,
            Font font,
            Screen screen,
            int maxWidth,
            boolean isEquipped,
            int index,
            CallbackInfo ci
    ) {
        if (guiGraphics != null) {
            guiGraphics.pose().popPose();
        }
    }
}
