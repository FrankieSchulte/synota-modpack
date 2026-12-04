package com.synota.core.mixin;

import com.synota.core.perf.SynotaRelicsFastPath;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

/**
 * Accelerates Relics' {@code RelicStacks} by:
 * <ul>
 *   <li>Short-circuiting {@code of(LivingEntity, Item, String, Predicate)} and
 *       {@code lookup(LivingEntity, Item, String)} in O(1) when the entity definitely lacks the
 *       queried relic item (eliminating per-mob-tick container scans and stream allocations).</li>
 *   <li>Short-circuiting Stream-backed operations ({@code filter}, {@code getStacks},
 *       {@code contains}, {@code any}, {@code count}, {@code sum}, {@code max}, {@code min})
 *       when {@code entries} is empty.</li>
 * </ul>
 */
@Pseudo
@Mixin(targets = "it.hurts.sskirillss.relics.utils.RelicStacks", remap = false)
public abstract class RelicStacksFastEmptyMixin {
    @Shadow
    private List<?> entries;

    @Inject(
            method = "of(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/Item;Ljava/lang/String;Ljava/util/function/Predicate;)Lit/hurts/sskirillss/relics/utils/RelicStacks;",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$fastEmptyOf(
            LivingEntity entity,
            Item item,
            String ability,
            Predicate<?> predicate,
            CallbackInfoReturnable<Object> cir
    ) {
        if (SynotaRelicsFastPath.definitelyLacksRelic(entity, item)) {
            Object empty = SynotaRelicsFastPath.newEmptyRelicStacks(entity);
            if (empty != null) {
                cir.setReturnValue(empty);
            }
        }
    }

    @Inject(
            method = "lookup(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/Item;Ljava/lang/String;)Lit/hurts/sskirillss/relics/utils/RelicStacks$Lookup;",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$fastEmptyLookup(
            LivingEntity entity,
            Item item,
            String ability,
            CallbackInfoReturnable<Object> cir
    ) {
        if (SynotaRelicsFastPath.definitelyLacksRelic(entity, item)) {
            Object empty = SynotaRelicsFastPath.newEmptyLookup(entity);
            if (empty != null) {
                cir.setReturnValue(empty);
            }
        }
    }

    @Inject(
            method = "filter(Ljava/util/function/Predicate;)Lit/hurts/sskirillss/relics/utils/RelicStacks;",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void synota$fastEmptyFilter(Predicate<?> predicate, CallbackInfoReturnable<Object> cir) {
        if (this.entries == null || this.entries.isEmpty()) {
            cir.setReturnValue(this);
        }
    }

    @Inject(
            method = "getStacks()Ljava/util/List;",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void synota$fastEmptyGetStacks(CallbackInfoReturnable<List<ItemStack>> cir) {
        if (this.entries == null || this.entries.isEmpty()) {
            cir.setReturnValue(List.of());
        }
    }

    @Inject(
            method = "contains(Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void synota$fastEmptyContains(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (this.entries == null || this.entries.isEmpty()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(
            method = "any(Ljava/lang/String;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void synota$fastEmptyAny(String rank, CallbackInfoReturnable<Boolean> cir) {
        if (this.entries == null || this.entries.isEmpty()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(
            method = "count(Ljava/lang/String;)I",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void synota$fastEmptyCount(String rank, CallbackInfoReturnable<Integer> cir) {
        if (this.entries == null || this.entries.isEmpty()) {
            cir.setReturnValue(0);
        }
    }

    @Inject(
            method = "sum(Ljava/util/function/ToDoubleFunction;)D",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void synota$fastEmptySum(ToDoubleFunction<?> fn, CallbackInfoReturnable<Double> cir) {
        if (this.entries == null || this.entries.isEmpty()) {
            cir.setReturnValue(0.0D);
        }
    }

    @Inject(
            method = "max(Ljava/util/function/ToDoubleFunction;)D",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void synota$fastEmptyMax(ToDoubleFunction<?> fn, CallbackInfoReturnable<Double> cir) {
        if (this.entries == null || this.entries.isEmpty()) {
            cir.setReturnValue(0.0D);
        }
    }

    @Inject(
            method = "min(Ljava/util/function/ToDoubleFunction;)D",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void synota$fastEmptyMin(ToDoubleFunction<?> fn, CallbackInfoReturnable<Double> cir) {
        if (this.entries == null || this.entries.isEmpty()) {
            cir.setReturnValue(0.0D);
        }
    }
}
