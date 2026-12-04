package com.synota.core.mixin;

import com.synota.core.perf.SynotaCurioCacheHolder;
import com.synota.core.perf.SynotaCurioSnapshot;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Replaces Curios's allocation-heavy {@code itemCacheKey(item.getDefaultInstance())} + per-tick
 * Guava cache lookups on {@code CurioInventoryCapability} with O(1) reads against the persistent
 * {@link SynotaCurioSnapshot} hosted on {@code CurioInventory}.
 */
@Pseudo
@Mixin(targets = "top.theillusivec4.curios.common.capability.CurioInventoryCapability", remap = false)
public abstract class CurioInventoryCapabilityCacheMixin {
    @Shadow
    @Final
    LivingEntity livingEntity;

    @Unique
    private SynotaCurioCacheHolder synota$holder;

    @Unique
    private SynotaCurioCacheHolder synota$getHolder() {
        SynotaCurioCacheHolder holder = this.synota$holder;
        if (holder == null) {
            holder = SynotaCurioSnapshot.getHolderDirect(this.livingEntity);
            this.synota$holder = holder;
        }
        return holder;
    }

    @Unique
    private SynotaCurioSnapshot synota$getSnapshot() {
        SynotaCurioCacheHolder holder = this.synota$getHolder();
        return holder != null ? holder.synota$getOrBuildSnapshot(this.livingEntity) : null;
    }

    @Unique
    private void synota$invalidate() {
        SynotaCurioCacheHolder holder = this.synota$getHolder();
        if (holder != null) {
            holder.synota$invalidateCurioCache();
        }
    }

    @Inject(method = "findFirstCurio(Lnet/minecraft/world/item/Item;)Ljava/util/Optional;", at = @At("HEAD"), cancellable = true, require = 0)
    private void synota$fastFindFirstByItem(Item item, CallbackInfoReturnable<Optional<?>> cir) {
        if (item == null) {
            cir.setReturnValue(Optional.empty());
            return;
        }
        SynotaCurioSnapshot snap = this.synota$getSnapshot();
        if (snap == null) return;

        Optional<Object> hit = snap.findFirst(item);
        if (hit == null) {
            this.synota$invalidate();
            snap = this.synota$getSnapshot();
            if (snap == null) return;
            hit = snap.findFirst(item);
            if (hit == null) return;
        }
        cir.setReturnValue(hit);
    }

    @Inject(method = "findCurios(Lnet/minecraft/world/item/Item;)Ljava/util/List;", at = @At("HEAD"), cancellable = true, require = 0)
    private void synota$fastFindCuriosByItem(Item item, CallbackInfoReturnable<List<?>> cir) {
        if (item == null) {
            cir.setReturnValue(List.of());
            return;
        }
        SynotaCurioSnapshot snap = this.synota$getSnapshot();
        if (snap == null) return;

        List<Object> hits = snap.findAll(item);
        if (hits == null) {
            this.synota$invalidate();
            snap = this.synota$getSnapshot();
            if (snap == null) return;
            hits = snap.findAll(item);
            if (hits == null) return;
        }
        cir.setReturnValue(hits);
    }

    @Inject(method = "findFirstCurio(Ljava/util/function/Predicate;ZLjava/lang/String;)Ljava/util/Optional;", at = @At("HEAD"), cancellable = true, require = 0)
    private void synota$fastFindFirstByPredicate(Predicate<ItemStack> filter, boolean includeInactive, String cacheKey, CallbackInfoReturnable<Optional<?>> cir) {
        if (includeInactive || filter == null) return;
        SynotaCurioSnapshot snap = this.synota$getSnapshot();
        if (snap == null) return;

        Optional<Object> hit = snap.findFirstMatchingActive(filter);
        if (hit == null) {
            this.synota$invalidate();
            snap = this.synota$getSnapshot();
            if (snap == null) return;
            hit = snap.findFirstMatchingActive(filter);
            if (hit == null) return;
        }
        cir.setReturnValue(hit);
    }

    @Inject(method = "setEquippedCurio(Ljava/lang/String;ILnet/minecraft/world/item/ItemStack;)V", at = @At("TAIL"), require = 0)
    private void synota$onSetEquippedCurio(String identifier, int index, ItemStack stack, CallbackInfo ci) {
        this.synota$invalidate();
    }

    @Inject(method = "setCurios(Ljava/util/Map;)V", at = @At("TAIL"), require = 0)
    private void synota$onSetCurios(Map<?, ?> map, CallbackInfo ci) {
        this.synota$invalidate();
    }

    @Inject(method = "reset()V", at = @At("TAIL"), require = 0)
    private void synota$onReset(CallbackInfo ci) {
        this.synota$invalidate();
    }

    @Inject(method = "loadInventory(Lnet/minecraft/nbt/ListTag;)V", at = @At("TAIL"), require = 0)
    private void synota$onLoadInventory(ListTag data, CallbackInfo ci) {
        this.synota$invalidate();
    }

    @Inject(method = "readTag(Lnet/minecraft/nbt/Tag;)V", at = @At("TAIL"), require = 0)
    private void synota$onReadTag(Tag nbt, CallbackInfo ci) {
        this.synota$invalidate();
    }
}
