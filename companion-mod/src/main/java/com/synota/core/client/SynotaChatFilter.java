package com.synota.core.client;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;

/**
 * Suppresses noisy, unconfigurable mod-join chat notices on login while preserving
 * all gameplay functionality (e.g. pressing Pause still opens Simple Voice Chat setup).
 */
public final class SynotaChatFilter {
    @SubscribeEvent
    public void onSystemChat(ClientChatReceivedEvent.System event) {
        if (event.getMessage() == null) return;
        String text = event.getMessage().getString();
        if (text == null || text.isEmpty()) return;

        // Hardcoded Ender IO alpha banner (no upstream config toggle in EnderIO 8.2.14-beta)
        if (text.contains("Ender IO is in alpha")) {
            event.setCanceled(true);
            return;
        }

        // Simple Voice Chat repeated first-join setup prompt (keybind still works anytime)
        if (text.startsWith("[Simple Voice Chat]") && text.contains("to set up")) {
            event.setCanceled(true);
        }
    }
}
