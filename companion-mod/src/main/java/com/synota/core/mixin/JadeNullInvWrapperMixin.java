package com.synota.core.mixin;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Guards Jade's NeoForge {@code IItemHandler} storage iterator against modded block capabilities that
 * return an {@link InvWrapper} wrapping a {@code null} {@link net.minecraft.world.Container}, which
 * otherwise throws an unhandled {@link NullPointerException} inside {@code InvWrapper#getSlots()}.
 */
@Pseudo
@Mixin(targets = "snownee.jade.util.JadeForgeUtils$1", remap = false)
public abstract class JadeNullInvWrapperMixin {

    @Inject(
            method = "getSlotCount(Lnet/neoforged/neoforge/items/IItemHandler;)I",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void synota$guardNullInvSlots(IItemHandler handler, CallbackInfoReturnable<Integer> cir) {
        if (handler instanceof InvWrapper inv && inv.getInv() == null) {
            cir.setReturnValue(0);
        }
    }

    @Inject(
            method = "getItemInSlot(Lnet/neoforged/neoforge/items/IItemHandler;I)Lnet/minecraft/world/item/ItemStack;",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void synota$guardNullInvItem(IItemHandler handler, int index, CallbackInfoReturnable<ItemStack> cir) {
        if (handler instanceof InvWrapper inv && inv.getInv() == null) {
            cir.setReturnValue(ItemStack.EMPTY);
        }
    }
}
