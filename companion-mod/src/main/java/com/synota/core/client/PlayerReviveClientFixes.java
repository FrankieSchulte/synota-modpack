package com.synota.core.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.synota.core.SynotaCore;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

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

    @SubscribeEvent
    public void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            cachedLocalPlayerBleeding = false;
            return;
        }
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
