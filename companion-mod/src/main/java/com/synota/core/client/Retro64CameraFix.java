package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;

/**
 * Fixes Retro64 1.2.4's unconditional F5 camera reset bug.
 *
 * <p>Retro64's {@code clientEvents.onPlayerRender(RenderPlayerEvent.Pre)} forces
 * {@code CameraType.THIRD_PERSON_FRONT -> CameraType.FIRST_PERSON} BEFORE checking whether
 * the local player is actually in SM64 Mario mode, causing F5 to flash the front POV for
 * 1 frame and immediately snap back to first-person for normal Minecraft players.
 *
 * <p>This handler brackets Retro64's NORMAL-priority listener with HIGHEST/LOWEST listeners:
 * if the local player is NOT in Mario mode and started the render event in
 * {@code THIRD_PERSON_FRONT}, it immediately restores {@code THIRD_PERSON_FRONT} right after
 * Retro64 flips it, while preserving Retro64's behavior when Mario mode IS active.
 */
public final class Retro64CameraFix {
    private boolean reflectionChecked = false;
    private boolean reflectionReady = false;
    private Method getIsMCharMethod;
    private boolean restoreFrontCamera = false;

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onRenderPlayerPreHighest(RenderPlayerEvent.Pre event) {
        restoreFrontCamera = false;
        if (!ModList.get().isLoaded("retro64")) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options == null) return;
        if (mc.options.getCameraType() != CameraType.THIRD_PERSON_FRONT) return;
        if (isLocalPlayerMChar(mc.player)) return;

        restoreFrontCamera = true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void onRenderPlayerPreLowest(RenderPlayerEvent.Pre event) {
        if (!restoreFrontCamera) return;
        restoreFrontCamera = false;

        Minecraft mc = Minecraft.getInstance();
        if (mc.options != null && mc.options.getCameraType() == CameraType.FIRST_PERSON) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }
    }

    @SubscribeEvent
    public void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        restoreFrontCamera = false;
    }

    private boolean isLocalPlayerMChar(Player player) {
        if (!reflectionChecked) {
            reflectionChecked = true;
            try {
                Class<?> handlerCls = Class.forName("com.dylanpdx.retro64.RemoteMCharHandler");
                getIsMCharMethod = handlerCls.getMethod("getIsMChar", Player.class);
                reflectionReady = true;
            } catch (Throwable t) {
                SynotaCore.LOGGER.warn("[Synota] Retro64 camera fix reflection setup skipped: {}", t.toString());
            }
        }
        if (!reflectionReady) return false;
        try {
            return Boolean.TRUE.equals(getIsMCharMethod.invoke(null, player));
        } catch (Throwable ignored) {
            return false;
        }
    }
}
