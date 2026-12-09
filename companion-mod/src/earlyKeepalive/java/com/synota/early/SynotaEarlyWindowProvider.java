package com.synota.early;

import net.neoforged.neoforgespi.earlywindow.ImmediateWindowProvider;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.Property;
import org.lwjgl.glfw.GLFW;

import java.util.Optional;
import java.util.ServiceLoader;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Delegating {@link ImmediateWindowProvider} that wraps {@code drippy_early_window} (with stock
 * {@code fmlearlywindow} fallback) and prevents false Windows "(Not Responding)" ghost windows
 * during heavy modded launches WITHOUT masking genuine main-thread hangs.
 *
 * <p>Why Windows falsely flags "(Not Responding)" while Drippy's looping loading bar keeps moving:
 * <ol>
 *   <li>Drippy creates the GLFW/Win32 HWND on the {@code main} thread and animates the loading bar
 *       on a separate {@code renderThread}. During FML mod discovery, scanning, and Mixin prep
 *       (before {@code BackgroundWaiter.runAndTick}), the {@code main} thread never calls
 *       {@link GLFW#glfwPollEvents()} for 5+ seconds.</li>
 *   <li>Inside {@code DrippyEarlyWindowProvider.setupMinecraftWindow()}, Drippy clears its internal
 *       {@code ticker} to a no-op {@code EMPTY_TICK}, disabling NeoForge's 50 ms
 *       {@code ImmediateWindowHandler.renderTick()} poll loop during {@code ClientModLoader.begin()}.</li>
 * </ol>
 *
 * <p>How this fix stays 100% honest:
 * <ul>
 *   <li><b>No background watchdog ever fakes {@code glfwPollEvents()}</b> (and GLFW prohibits
 *       off-thread polling on Windows anyway).</li>
 *   <li>{@link GLFW#glfwPollEvents()} is ONLY called on the owning {@code main} thread when that
 *       thread itself makes real forward progress (emitting startup log messages or returning to
 *       NeoForge's {@link #periodicTick()} loop), throttled to every {@value #POLL_INTERVAL_NS} ns.</li>
 *   <li>If the {@code main} thread actually deadlocks or freezes for &gt;5 seconds, no progress
 *       callback runs and Windows legitimately reports "(Not Responding)".</li>
 *   <li>Automatically detaches the Log4j2 progress appender as soon as the initial loading overlay
 *       completes (or {@code synota.earlyLoading.complete=true} is set), leaving zero runtime cost.</li>
 * </ul>
 */
public final class SynotaEarlyWindowProvider implements ImmediateWindowProvider {
    public static final String PROVIDER_NAME = "synota_drippy_window";
    public static final String COMPLETE_PROPERTY = "synota.earlyLoading.complete";
    private static final long POLL_INTERVAL_NS = 250_000_000L; // 250 ms (well under Windows' 5s ghost timeout)
    private static final String APPENDER_NAME = "SynotaEarlyGlfwPump";

    private static final Logger LOGGER = LogManager.getLogger();

    private volatile ImmediateWindowProvider delegate;
    private volatile Thread mainThread;
    private volatile boolean windowReady;
    private volatile boolean handedOff;
    private volatile boolean loadingActive;
    private volatile long lastPollNanos;
    private final AtomicBoolean polling = new AtomicBoolean(false);
    private volatile AbstractAppender attachedAppender;

    @Override
    public String name() {
        return PROVIDER_NAME;
    }

    @Override
    public Runnable initialize(String[] arguments) {
        this.mainThread = Thread.currentThread();
        this.delegate = resolveDelegate();
        LOGGER.info("[Synota Early KeepAlive] Delegating early loading window to '{}'.", this.delegate.name());

        Runnable initResult = this.delegate.initialize(arguments);
        this.windowReady = true;
        this.loadingActive = true;
        this.lastPollNanos = System.nanoTime();
        attachLog4jProgressPump();
        return initResult;
    }

    @Override
    public void updateFramebufferSize(IntConsumer width, IntConsumer height) {
        ImmediateWindowProvider d = this.delegate;
        if (d != null) {
            d.updateFramebufferSize(width, height);
        }
    }

    @Override
    public long setupMinecraftWindow(
            IntSupplier width,
            IntSupplier height,
            Supplier<String> title,
            LongSupplier monitor
    ) {
        long handle = this.delegate.setupMinecraftWindow(width, height, title, monitor);
        this.handedOff = true;
        this.windowReady = handle != 0L;
        pumpMainThreadIfDue(true);
        return handle;
    }

    @Override
    public boolean positionWindow(
            Optional<Object> monitor,
            IntConsumer widthSetter,
            IntConsumer heightSetter,
            IntConsumer xSetter,
            IntConsumer ySetter
    ) {
        ImmediateWindowProvider d = this.delegate;
        return d != null && d.positionWindow(monitor, widthSetter, heightSetter, xSetter, ySetter);
    }

    @Override
    public <T> Supplier<T> loadingOverlay(
            Supplier<?> mc,
            Supplier<?> ri,
            Consumer<Optional<Throwable>> ex,
            boolean fade
    ) {
        Consumer<Optional<Throwable>> wrappedEx = err -> {
            markLoadingComplete();
            if (ex != null) {
                ex.accept(err);
            }
        };
        return this.delegate.loadingOverlay(mc, ri, wrappedEx, fade);
    }

    @Override
    public void updateModuleReads(ModuleLayer layer) {
        ImmediateWindowProvider d = this.delegate;
        if (d != null) {
            d.updateModuleReads(layer);
        }
    }

    @Override
    public void periodicTick() {
        ImmediateWindowProvider d = this.delegate;
        if (d != null) {
            d.periodicTick();
        }
        // DrippyEarlyWindowProvider clears its ticker to EMPTY_TICK in setupMinecraftWindow(),
        // silencing NeoForge's 50 ms ClientModLoader.begin() poll loop. Restore GLFW polling
        // while initial loading is still actively advancing on the main thread.
        if (this.handedOff && this.loadingActive) {
            pumpMainThreadIfDue(false);
        }
    }

    @Override
    public String getGLVersion() {
        ImmediateWindowProvider d = this.delegate;
        return d != null ? d.getGLVersion() : "4.6";
    }

    @Override
    public void crash(String message) {
        markLoadingComplete();
        ImmediateWindowProvider d = this.delegate;
        if (d != null) {
            d.crash(message);
        }
    }

    private void pumpMainThreadIfDue(boolean force) {
        if (!this.loadingActive || !this.windowReady) {
            return;
        }
        if (Boolean.getBoolean(COMPLETE_PROPERTY)) {
            markLoadingComplete();
            return;
        }
        if (Thread.currentThread() != this.mainThread) {
            return;
        }
        long now = System.nanoTime();
        if (!force && (now - this.lastPollNanos) < POLL_INTERVAL_NS) {
            return;
        }
        if (!this.polling.compareAndSet(false, true)) {
            return;
        }
        try {
            this.lastPollNanos = now;
            GLFW.glfwPollEvents();
        } catch (Throwable ignored) {
            // Never disrupt startup if GLFW isn't ready or already torn down
        } finally {
            this.polling.set(false);
        }
    }

    private void markLoadingComplete() {
        if (!this.loadingActive && this.attachedAppender == null) {
            return;
        }
        this.loadingActive = false;
        detachLog4jProgressPump();
    }

    private void attachLog4jProgressPump() {
        try {
            if (!(LogManager.getContext(false) instanceof LoggerContext ctx)) {
                return;
            }
            Configuration config = ctx.getConfiguration();
            if (config == null || config.getRootLogger() == null) {
                return;
            }
            AbstractAppender appender = new AbstractAppender(APPENDER_NAME, null, null, true, Property.EMPTY_ARRAY) {
                @Override
                public void append(LogEvent event) {
                    pumpMainThreadIfDue(false);
                }
            };
            appender.start();
            config.addAppender(appender);
            config.getRootLogger().addAppender(appender, null, null);
            this.attachedAppender = appender;
        } catch (Throwable t) {
            LOGGER.debug("[Synota Early KeepAlive] Skipping optional Log4j2 early pump: {}", t.toString());
        }
    }

    private void detachLog4jProgressPump() {
        AbstractAppender appender = this.attachedAppender;
        if (appender == null) {
            return;
        }
        this.attachedAppender = null;
        try {
            if (LogManager.getContext(false) instanceof LoggerContext ctx) {
                Configuration config = ctx.getConfiguration();
                if (config != null && config.getRootLogger() != null) {
                    config.getRootLogger().removeAppender(APPENDER_NAME);
                }
            }
            appender.stop();
        } catch (Throwable ignored) {
        }
    }

    private ImmediateWindowProvider resolveDelegate() {
        ModuleLayer layer = SynotaEarlyWindowProvider.class.getModule().getLayer();
        ServiceLoader<ImmediateWindowProvider> loader = layer != null
                ? ServiceLoader.load(layer, ImmediateWindowProvider.class)
                : ServiceLoader.load(ImmediateWindowProvider.class);

        ImmediateWindowProvider fmlFallback = null;
        ImmediateWindowProvider anyFallback = null;
        for (ServiceLoader.Provider<ImmediateWindowProvider> provider : loader.stream().toList()) {
            if (provider.type() == SynotaEarlyWindowProvider.class) {
                continue;
            }
            ImmediateWindowProvider candidate;
            try {
                candidate = provider.get();
            } catch (Throwable t) {
                LOGGER.warn("[Synota Early KeepAlive] Failed instantiating candidate provider {}: {}",
                        provider.type().getName(), t.toString());
                continue;
            }
            String candidateName = candidate.name();
            if ("drippy_early_window".equals(candidateName)) {
                return candidate;
            }
            if ("fmlearlywindow".equals(candidateName)) {
                fmlFallback = candidate;
            } else if (!"dummyprovider".equals(candidateName) && anyFallback == null) {
                anyFallback = candidate;
            }
        }
        if (fmlFallback != null) {
            return fmlFallback;
        }
        if (anyFallback != null) {
            return anyFallback;
        }
        throw new IllegalStateException("[Synota Early KeepAlive] No delegate ImmediateWindowProvider found (expected drippy_early_window or fmlearlywindow).");
    }
}
