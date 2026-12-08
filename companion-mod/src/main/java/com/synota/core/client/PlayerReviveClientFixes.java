package com.synota.core.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.synota.core.SynotaCore;
import com.synota.core.compat.PlayerReviveWaterFix;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;

/**
 * Client-side stability fixes for PlayerRevive 2.0.x bleed-out mechanics:
 * <ol>
 *   <li>Prevents Absolute AFK Cinema from activating (and immediately stops it if active)
 *       while the local player is downed/bleeding out.</li>
 *   <li>Restores OpenGL blend state after PlayerRevive's {@code ReviveEventClient.render()}
 *       calls {@code RenderSystem.disableBlend()} during {@code RenderGuiOverlayEvent.Post},
 *       preventing HUD overlay corruption/flicker on subsequent overlay elements.</li>
 * </ol>
 */
public final class PlayerReviveClientFixes {
    private boolean reviveChecked = false;
    private boolean reviveReady = false;
    private MethodHandle getBleedingHandle;
    private MethodHandle isBleedingHandle;
    private boolean cachedLocalPlayerBleeding = false;

    private boolean afkChecked = false;
    private boolean afkReady = false;
    private Method idleTouchMethod;
    private Object cinemaInstance;
    private Method cinemaIsActiveMethod;
    private Method cinemaStopMethod;

    private static volatile boolean helpHudReflectionChecked = false;
    private static volatile boolean helpHudReflectionReady = false;
    private static Field helpActiveField;
    private static Field helpTargetField;
    private static Object prConfigObj;
    private static Field prCfgReviveField;
    private static Field prCfgMaxDistanceField;

    /**
     * Pure helper for unit testing stale rescuer revive HUD dismissal conditions.
     */
    public static boolean shouldClearHelpHud(
            boolean helpActive,
            boolean localPlayerValid,
            boolean localAlive,
            boolean localSpectator,
            boolean localBleeding,
            boolean targetPresent,
            boolean targetRemoved,
            boolean targetAlive,
            boolean targetBleeding,
            double distance,
            double maxDistance
    ) {
        if (!helpActive) return false;
        if (!localPlayerValid || !localAlive || localSpectator || localBleeding) {
            return true;
        }
        if (!targetPresent || targetRemoved || !targetAlive || !targetBleeding) {
            return true;
        }
        return !Double.isFinite(distance) || distance > Math.max(1.0, maxDistance) + 0.75;
    }

    /**
     * Immediately clears {@code ReviveEventClient.helpActive} and {@code helpTarget} whenever the
     * rescuer has walked out of range, or the downed target died, was revived, logged out, or left
     * the dimension — fixing PlayerRevive 2.1.3 leaving the revive container stuck on screen.
     */
    public static void sanitizeStaleHelpHud(Minecraft mc) {
        if (!ensureHelpHudReflection()) return;
        try {
            boolean helpActive = helpActiveField.getBoolean(null);
            if (!helpActive) return;

            Player local = mc != null ? mc.player : null;
            if (local == null || mc.level == null) {
                clearHelpHudState();
                return;
            }
            boolean localBleeding = PlayerReviveWaterFix.isPlayerBleeding(local);
            Object targetUuidObj = helpTargetField.get(null);
            Player target = (targetUuidObj instanceof UUID uuid) ? mc.level.getPlayerByUUID(uuid) : null;
            boolean targetBleeding = target != null && PlayerReviveWaterFix.isPlayerBleeding(target);
            double dist = target != null ? local.distanceTo(target) : Double.POSITIVE_INFINITY;
            double maxDist = getConfiguredMaxDistance();

            if (shouldClearHelpHud(
                    true,
                    true,
                    local.isAlive(),
                    local.isSpectator(),
                    localBleeding,
                    target != null,
                    target != null && target.isRemoved(),
                    target != null && target.isAlive(),
                    targetBleeding,
                    dist,
                    maxDist
            )) {
                clearHelpHudState();
            }
        } catch (Throwable ignored) {
        }
    }

    public static void clearHelpHudState() {
        if (!ensureHelpHudReflection()) return;
        try {
            helpActiveField.setBoolean(null, false);
            helpTargetField.set(null, null);
        } catch (Throwable ignored) {
        }
    }

    private static double getConfiguredMaxDistance() {
        try {
            if (prConfigObj != null && prCfgReviveField != null && prCfgMaxDistanceField != null) {
                Object rev = prCfgReviveField.get(prConfigObj);
                if (rev != null) {
                    double d = prCfgMaxDistanceField.getDouble(rev);
                    if (Double.isFinite(d) && d > 0.0) return d;
                }
            }
        } catch (Throwable ignored) {
        }
        return 3.0;
    }

    private static boolean ensureHelpHudReflection() {
        if (helpHudReflectionChecked) return helpHudReflectionReady;
        synchronized (PlayerReviveClientFixes.class) {
            if (helpHudReflectionChecked) return helpHudReflectionReady;
            helpHudReflectionChecked = true;
            if (!ModList.get().isLoaded("playerrevive")) return false;
            try {
                Class<?> clientCls = Class.forName("team.creative.playerrevive.client.ReviveEventClient");
                helpActiveField = clientCls.getField("helpActive");
                helpTargetField = clientCls.getField("helpTarget");
                try {
                    Class<?> prMain = Class.forName("team.creative.playerrevive.PlayerRevive");
                    prConfigObj = prMain.getField("CONFIG").get(null);
                    if (prConfigObj != null) {
                        prCfgReviveField = prConfigObj.getClass().getField("revive");
                        prCfgMaxDistanceField = prCfgReviveField.getType().getField("maxDistance");
                    }
                } catch (Throwable ignored) {
                }
                helpHudReflectionReady = true;
            } catch (Throwable t) {
                SynotaCore.LOGGER.debug("[Synota] PlayerRevive help HUD reflection unavailable: {}", t.getMessage());
            }
            return helpHudReflectionReady;
        }
    }

    @SubscribeEvent
    public void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        cachedLocalPlayerBleeding = false;
        clearHelpHudState();
    }

    @SubscribeEvent
    public void onClientClone(ClientPlayerNetworkEvent.Clone event) {
        cachedLocalPlayerBleeding = false;
        clearHelpHudState();
    }

    @SubscribeEvent
    public void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            cachedLocalPlayerBleeding = false;
            clearHelpHudState();
            return;
        }
        sanitizeStaleHelpHud(mc);
        boolean bleeding = queryLocalPlayerBleeding(mc.player);
        cachedLocalPlayerBleeding = bleeding;
        if (!bleeding) return;

        suppressAfkCinema();
    }

    @SubscribeEvent
    public void onMovementInputUpdate(MovementInputUpdateEvent event) {
        if (!cachedLocalPlayerBleeding) return;
        Player player = event.getEntity();
        if (player == null) return;
        if (player.isInWater() || player.isUnderWater()) {
            // Prevent actively swimming or diving underwater while bleeding out; passive buoyancy floats to surface
            event.getInput().forwardImpulse = 0.0f;
            event.getInput().leftImpulse = 0.0f;
            event.getInput().up = false;
            event.getInput().down = false;
            event.getInput().left = false;
            event.getInput().right = false;
            event.getInput().jumping = false;
            event.getInput().shiftKeyDown = false;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onRenderGuiLayerPost(RenderGuiLayerEvent.Post event) {
        if (!cachedLocalPlayerBleeding) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        // PlayerRevive's ReviveEventClient.render() disables blending and never re-enables it
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
    }

    private boolean queryLocalPlayerBleeding(Player player) {
        if (!reviveChecked) {
            reviveChecked = true;
            if (!ModList.get().isLoaded("playerrevive")) return false;
            try {
                Class<?> srvCls = Class.forName("team.creative.playerrevive.server.PlayerReviveServer");
                Class<?> bleedingIface = Class.forName("team.creative.playerrevive.api.IBleeding");
                MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                getBleedingHandle = lookup.findStatic(srvCls, "getBleeding", MethodType.methodType(bleedingIface, Player.class));
                isBleedingHandle = lookup.findVirtual(bleedingIface, "isBleeding", MethodType.methodType(boolean.class));
                reviveReady = true;
            } catch (Throwable t) {
                SynotaCore.LOGGER.warn("[Synota] PlayerRevive client reflection setup skipped: {}", t.toString());
            }
        }
        if (!reviveReady) return false;
        try {
            Object bleeding = getBleedingHandle.invoke(player);
            return bleeding != null && Boolean.TRUE.equals(isBleedingHandle.invoke(bleeding));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void suppressAfkCinema() {
        if (!afkChecked) {
            afkChecked = true;
            try {
                Class<?> idleCls = Class.forName("de.delinked.absoluteafkcinema.client.IdleTracker");
                Class<?> ctrlCls = Class.forName("de.delinked.absoluteafkcinema.client.CinemaController");
                idleTouchMethod = idleCls.getMethod("touch");
                Field instField = ctrlCls.getField("INSTANCE");
                cinemaInstance = instField.get(null);
                cinemaIsActiveMethod = ctrlCls.getMethod("isActive");
                cinemaStopMethod = ctrlCls.getMethod("stop");
                afkReady = (cinemaInstance != null);
            } catch (ClassNotFoundException ignored) {
                // Absolute AFK Cinema not installed
            } catch (Throwable t) {
                SynotaCore.LOGGER.warn("[Synota] AFK Cinema bleed-out guard reflection skipped: {}", t.toString());
            }
        }
        if (!afkReady) return;
        try {
            idleTouchMethod.invoke(null);
            if (Boolean.TRUE.equals(cinemaIsActiveMethod.invoke(cinemaInstance))) {
                cinemaStopMethod.invoke(cinemaInstance);
            }
        } catch (Throwable ignored) {
        }
    }
}
