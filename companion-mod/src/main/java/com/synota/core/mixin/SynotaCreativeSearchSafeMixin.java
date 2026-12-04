package com.synota.core.mixin;

import com.synota.core.SynotaCore;
import net.minecraft.ChatFormatting;
import net.minecraft.client.multiplayer.SessionSearchTrees;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.stream.Stream;

/**
 * Makes {@link SessionSearchTrees#getTooltipLines} resilient against individual modded items
 * whose tooltip builders throw when queried asynchronously with {@code player == null} during
 * Creative Inventory or Recipe Book search tree indexing.
 *
 * Instead of letting one broken item fail the entire {@code CompletableFuture} and crash the
 * client on search, faulty items safely fall back to indexing their display name.
 */
@Mixin(SessionSearchTrees.class)
public class SynotaCreativeSearchSafeMixin {

    @Inject(method = "getTooltipLines", at = @At("HEAD"), cancellable = true)
    private static void synota$safeSearchTooltipLines(
            Stream<ItemStack> stacks,
            Item.TooltipContext context,
            TooltipFlag flag,
            CallbackInfoReturnable<Stream<String>> cir
    ) {
        Stream<String> safeStream = stacks
                .<Component>flatMap(stack -> {
                    if (stack == null || stack.isEmpty()) {
                        return Stream.empty();
                    }
                    try {
                        List<Component> lines = stack.getTooltipLines(context, null, flag);
                        return lines != null ? lines.stream() : Stream.empty();
                    } catch (Throwable t) {
                        SynotaCore.LOGGER.debug("[Synota] Creative search tooltip fallback for {}: {}", stack.getItem(), t.toString());
                        try {
                            return Stream.of(stack.getHoverName());
                        } catch (Throwable ignored) {
                            return Stream.empty();
                        }
                    }
                })
                .map(comp -> {
                    if (comp == null) return "";
                    try {
                        String stripped = ChatFormatting.stripFormatting(comp.getString());
                        return stripped != null ? stripped.trim() : "";
                    } catch (Throwable ignored) {
                        return "";
                    }
                })
                .filter(s -> !s.isEmpty());
        cir.setReturnValue(safeStream);
    }
}
