package com.synota.core.mixin;

import com.synota.core.perf.SynotaCurioBacklink;
import com.synota.core.perf.SynotaCurioCacheHolder;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Invalidates the owning {@link SynotaCurioCacheHolder} whenever any Curios slot stack is set,
 * inserted, extracted, resized, deserialized, or synced via {@code DynamicStackHandler}.
 */
@Pseudo
@Mixin(targets = "top.theillusivec4.curios.common.inventory.DynamicStackHandler", remap = false)
public abstract class DynamicStackHandlerInvalidationMixin extends ItemStackHandler implements SynotaCurioBacklink {
    @Unique
    private SynotaCurioCacheHolder synota$cacheOwner;

    @Override
    public void synota$bindCurioCacheOwner(SynotaCurioCacheHolder owner) {
        this.synota$cacheOwner = owner;
    }

    @Unique
    private void synota$invalidateOwner() {
        SynotaCurioCacheHolder owner = this.synota$cacheOwner;
        if (owner != null) {
            owner.synota$invalidateCurioCache();
        }
    }

    @Override
    protected void onContentsChanged(int slot) {
        super.onContentsChanged(slot);
        this.synota$invalidateOwner();
    }

    @Override
    protected void onLoad() {
        super.onLoad();
        this.synota$invalidateOwner();
    }

    @Override
    public void setSize(int size) {
        super.setSize(size);
        this.synota$invalidateOwner();
    }

    @Inject(method = "grow(I)V", at = @At("TAIL"), require = 0)
    private void synota$onGrow(int amount, CallbackInfo ci) {
        this.synota$invalidateOwner();
    }

    @Inject(method = "shrink(I)V", at = @At("TAIL"), require = 0)
    private void synota$onShrink(int amount, CallbackInfo ci) {
        this.synota$invalidateOwner();
    }

    @Inject(method = "setPreviousStackInSlot(ILnet/minecraft/world/item/ItemStack;)V", at = @At("TAIL"), require = 0)
    private void synota$onPreviousStackUpdated(int slot, ItemStack stack, CallbackInfo ci) {
        this.synota$invalidateOwner();
    }
}
