package com.synota.core.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Guards {@link InputConstants#isKeyDown(long, int)} against off-thread GLFW polling and
 * invalid/unbound key codes ({@code key < 0}).
 *
 * Minecraft 1.21.1 builds Creative Inventory &amp; Recipe Book search trees asynchronously on
 * {@code Util.backgroundExecutor()}, firing {@code ItemTooltipEvent} off the render thread.
 * Any mod calling {@code Screen.hasShiftDown() / hasControlDown() / hasAltDown()} during tooltip
 * construction would otherwise invoke {@code GLFW.glfwGetKey} off-thread and crash Creative Search.
 */
@Mixin(InputConstants.class)
public class SynotaInputThreadSafetyMixin {

    @Inject(method = "isKeyDown", at = @At("HEAD"), cancellable = true)
    private static void synota$guardOffThreadKeyPoll(long window, int key, CallbackInfoReturnable<Boolean> cir) {
        if (window == 0L || key < 0 || !RenderSystem.isOnRenderThread()) {
            cir.setReturnValue(false);
        }
    }
}
