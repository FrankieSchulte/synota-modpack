package com.synota.core.compat;

import com.synota.core.SynotaCore;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * Fail-safe server-side static GC-root memory leak guards for third-party mod interactions.
 * Currently clears:
 * - AStages x FastWorkbench: dev.shadowsoffire.fastbench.util.FastBenchUtil.astages$player,
 *   which retains the last crafting ServerPlayer across respawns, disconnects, and server shutdowns.
 */
public final class SynotaLeakFixes {
    private static final int SWEEP_INTERVAL_TICKS = 200;

    private static volatile boolean fastBenchFieldResolved = false;
    private static volatile boolean loggedCleared = false;
    private static Field fastBenchAStagesPlayerField = null;

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        clearFastBenchPlayerUnconditionally();
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        clearFastBenchPlayerIfMatches(event.getEntity());
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        clearFastBenchPlayerIfMatches(event.getEntity());
    }

    @SubscribeEvent
    public void onPlayerClone(PlayerEvent.Clone event) {
        clearFastBenchPlayerIfMatches(event.getOriginal());
        clearFastBenchPlayerIfMatches(event.getEntity());
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        if (server == null || server.getTickCount() % SWEEP_INTERVAL_TICKS != 0) return;
        clearFastBenchPlayerIfStale();
    }

    private static void clearFastBenchPlayerUnconditionally() {
        Field field = resolveFastBenchPlayerField();
        if (field == null) return;
        try {
            if (field.get(null) != null) {
                field.set(null, null);
                logFirstClear();
            }
        } catch (Throwable ignored) {
        }
    }

    private static void clearFastBenchPlayerIfMatches(Entity target) {
        Field field = resolveFastBenchPlayerField();
        if (field == null) return;
        try {
            Object val = field.get(null);
            if (val == null) return;
            boolean matches = (val == target)
                    || isStaleEntity(val)
                    || (target instanceof Player tp
                        && val instanceof Player vp
                        && vp.getUUID().equals(tp.getUUID()));
            if (matches) {
                field.set(null, null);
                logFirstClear();
            }
        } catch (Throwable ignored) {
        }
    }

    private static void clearFastBenchPlayerIfStale() {
        Field field = resolveFastBenchPlayerField();
        if (field == null) return;
        try {
            Object val = field.get(null);
            if (val != null && isStaleEntity(val)) {
                field.set(null, null);
                logFirstClear();
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean isStaleEntity(Object val) {
        if (val instanceof ServerPlayer sp) {
            return sp.isRemoved() || sp.hasDisconnected();
        }
        if (val instanceof Entity entity) {
            return entity.isRemoved();
        }
        return false;
    }

    private static void logFirstClear() {
        if (!loggedCleared) {
            loggedCleared = true;
            SynotaCore.LOGGER.info("[Synota] Cleared stale FastBenchUtil.astages$player static ServerPlayer reference.");
        }
    }

    private static Field resolveFastBenchPlayerField() {
        if (fastBenchFieldResolved) {
            return fastBenchAStagesPlayerField;
        }
        synchronized (SynotaLeakFixes.class) {
            if (fastBenchFieldResolved) {
                return fastBenchAStagesPlayerField;
            }
            fastBenchFieldResolved = true;
            try {
                Class<?> utilCls = Class.forName("dev.shadowsoffire.fastbench.util.FastBenchUtil");
                Field f = utilCls.getDeclaredField("astages$player");
                if (Modifier.isStatic(f.getModifiers())) {
                    f.setAccessible(true);
                    fastBenchAStagesPlayerField = f;
                }
            } catch (Throwable t) {
                SynotaCore.LOGGER.debug("[Synota] FastBenchUtil.astages$player not present: {}", t.getMessage());
            }
            return fastBenchAStagesPlayerField;
        }
    }
}
