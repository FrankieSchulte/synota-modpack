package com.synota.core.mixin;

import com.synota.core.perf.SynotaCurioSnapshot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/**
 * Eliminates 70+ per-lookup {@code *RelicStackReference} object allocations inside Relics'
 * {@code SlottedRelicContainer.visitRelics} (which discards the reference and only inspects
 * {@link ItemStack}s implementing {@code IRelicItem}).
 *
 * <p>For {@code CuriosRelicContainer}, reads directly from {@link SynotaCurioSnapshot}'s
 * pre-filtered {@code relicStacks} array in O(1). For {@code InventoryRelicContainer} and
 * {@code HandRelicContainer}, scans vanilla lists directly with zero allocations. Any custom
 * third-party {@code SlottedRelicContainer} subclass falls through untouched.
 */
@Pseudo
@Mixin(targets = "it.hurts.sskirillss.relics.api.relic_containers.SlottedRelicContainer", remap = false)
public abstract class SlottedRelicContainerFastVisitMixin {
    @Inject(
            method = "visitRelics(Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void synota$fastVisitRelics(LivingEntity entity, Consumer<ItemStack> consumer, CallbackInfo ci) {
        if (SynotaCurioSnapshot.tryFastVisitRelics(this, entity, consumer)) {
            ci.cancel();
        }
    }
}
