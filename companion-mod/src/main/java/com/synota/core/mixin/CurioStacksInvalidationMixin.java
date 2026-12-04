package com.synota.core.mixin;

import com.synota.core.perf.SynotaCurioBacklink;
import com.synota.core.perf.SynotaCurioCacheHolder;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Invalidates the owning {@link SynotaCurioCacheHolder} whenever a {@code CurioStacksHandler}
 * changes slot active states, resizes, syncs from server, or deserializes NBT.
 */
@Pseudo
@Mixin(targets = "top.theillusivec4.curios.common.inventory.CurioStacksHandler", remap = false)
public abstract class CurioStacksInvalidationMixin implements SynotaCurioBacklink {
    @Shadow
    private boolean update;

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

    @Inject(method = "deserializeNBT(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("TAIL"), require = 0)
    private void synota$onDeserialize(CompoundTag nbt, CallbackInfo ci) {
        this.synota$invalidateOwner();
    }

    @Inject(method = "applySyncTag(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("TAIL"), require = 0)
    private void synota$onSync(CompoundTag tag, CallbackInfo ci) {
        this.synota$invalidateOwner();
    }

    @Inject(method = "resize(I)V", at = @At("TAIL"), require = 0)
    private void synota$onResize(int newSize, CallbackInfo ci) {
        this.synota$invalidateOwner();
    }

    @Inject(method = "activateSlot(I)V", at = @At("TAIL"), require = 0)
    private void synota$onActivateSlot(int index, CallbackInfo ci) {
        this.synota$invalidateOwner();
    }

    @Inject(method = "deactivateSlot(I)V", at = @At("TAIL"), require = 0)
    private void synota$onDeactivateSlot(int index, CallbackInfo ci) {
        this.synota$invalidateOwner();
    }

    @Inject(method = "update()V", at = @At("HEAD"), require = 0)
    private void synota$onUpdateHead(CallbackInfo ci) {
        if (this.update) {
            this.synota$invalidateOwner();
        }
    }
}
