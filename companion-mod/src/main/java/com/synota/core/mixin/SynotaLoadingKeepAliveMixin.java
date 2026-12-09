package com.synota.core.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.util.thread.BlockableEventLoop;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Keeps the Windows GLFW message queue responsive during long main-thread task bursts
 * while a {@code LoadingOverlay} (startup resource reload / F3+T reload) is displayed.
 *
 * <p>Because polling only happens on {@code RETURN} of {@link BlockableEventLoop#pollTask()}
 * when a task actually completed on the client render thread (throttled to 250 ms), genuine
 * main-thread deadlocks or infinite loops are NEVER masked — Windows will still honestly mark
 * the window "(Not Responding)" if a single task hangs for &gt;5 seconds.
 */
@Mixin(BlockableEventLoop.class)
public abstract class SynotaLoadingKeepAliveMixin {
    @Unique
    private static final long SYNOTA_POLL_INTERVAL_NS = 250_000_000L;

    @Unique
    private static final AtomicBoolean SYNOTA_POLLING = new AtomicBoolean(false);

    @Unique
    private static long synota$lastPollNanos = 0L;

    @Inject(method = "pollTask", at = @At("RETURN"))
    private void synota$pumpGlfwBetweenLoadingTasks(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if ((Object) this != mc || mc == null || mc.getOverlay() == null) {
            return;
        }
        long now = System.nanoTime();
        if ((now - synota$lastPollNanos) < SYNOTA_POLL_INTERVAL_NS) {
            return;
        }
        if (!SYNOTA_POLLING.compareAndSet(false, true)) {
            return;
        }
        try {
            synota$lastPollNanos = now;
            GLFW.glfwPollEvents();
        } catch (Throwable ignored) {
            // Never disrupt resource reload if window isn't ready
        } finally {
            SYNOTA_POLLING.set(false);
        }
    }
}
