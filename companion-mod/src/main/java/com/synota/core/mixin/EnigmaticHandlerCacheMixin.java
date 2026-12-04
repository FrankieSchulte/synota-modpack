package com.synota.core.mixin;

import com.synota.core.perf.SynotaCurioSnapshot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Accelerates Enigmatic Legacy+'s hot per-tick {@code EnigmaticHandler.getCurio} and
 * {@code EnigmaticHandler.hasCurio} checks:
 * <ul>
 *   <li>{@code getCurio} reads directly from {@link SynotaCurioSnapshot} without instantiating
 *       a fresh {@code CurioInventoryCapability} or {@code Optional}.</li>
 *   <li>{@code hasCurio} checks equipped state FIRST before running {@code canUse(entity, item.getDefaultInstance())},
 *       eliminating ~99% of {@code ItemStack} allocations and nested {@code isTheCursedOne}/{@code isTheWorthyOne}
 *       checks when the entity is not wearing that curio.</li>
 * </ul>
 */
@Pseudo
@Mixin(targets = "auviotre.enigmatic.legacy.handlers.EnigmaticHandler", remap = false)
public interface EnigmaticHandlerCacheMixin {
    @Inject(
            method = "getCurio(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/ItemLike;)Lnet/minecraft/world/item/ItemStack;",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$fastGetCurio(LivingEntity entity, ItemLike item, CallbackInfoReturnable<ItemStack> cir) {
        if (entity == null || item == null) {
            cir.setReturnValue(ItemStack.EMPTY);
            return;
        }
        ItemStack found = SynotaCurioSnapshot.findFirstActiveStackDirect(entity, item.asItem());
        if (found != null) {
            cir.setReturnValue(found);
        }
    }

    @Inject(
            method = "hasCurio(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/ItemLike;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$fastHasCurio(LivingEntity entity, ItemLike item, CallbackInfoReturnable<Boolean> cir) {
        if (entity == null || item == null) {
            cir.setReturnValue(false);
            return;
        }
        ItemStack found = SynotaCurioSnapshot.findFirstActiveStackDirect(entity, item.asItem());
        if (found != null && found.isEmpty()) {
            // Not equipped -> guaranteed false without allocating getDefaultInstance() or calling canUse()
            cir.setReturnValue(false);
        }
    }
}
