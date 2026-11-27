package com.synota.mario64.compat;

import com.synota.mario64.Mario64Mod;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Safe zero-mixin client compatibility bridge for Epic Fight!
 * While inside mario64_dimension:mushroom_kingdom, switches the local player cleanly to
 * Epic Fight's Vanilla Mode (and suppresses the Battle Mode toggle key) so Epic Fight's
 * custom combat animations & player renderer never conflict with Retro64 Mario.
 * Outside the Mushroom Kingdom dimension, Epic Fight is 100% untouched!
 */
public final class EpicFightBridge {
    private static boolean initAttempted = false;
    private static boolean available = false;

    private static Method getInstanceMethod;
    private static Method getPlayerPatchMethod;
    private static Method isEpicFightModeMethod;
    private static Method toVanillaModeMethod;
    private static KeyMapping switchModeKey;

    private EpicFightBridge() {}

    private static void ensureInit() {
        if (initAttempted) {
            return;
        }
        initAttempted = true;
        if (!ModList.get().isLoaded("epicfight")) {
            return;
        }
        try {
            Class<?> clientEngineCls = Class.forName("yesman.epicfight.client.ClientEngine");
            getInstanceMethod = clientEngineCls.getMethod("getInstance");
            getPlayerPatchMethod = clientEngineCls.getMethod("getPlayerPatch");

            Class<?> patchCls = Class.forName("yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch");
            isEpicFightModeMethod = patchCls.getMethod("isEpicFightMode");
            toVanillaModeMethod = patchCls.getMethod("toVanillaMode", boolean.class);

            try {
                Class<?> keysCls = Class.forName("yesman.epicfight.client.input.EpicFightKeyMappings");
                Field f = keysCls.getField("SWITCH_MODE");
                Object km = f.get(null);
                if (km instanceof KeyMapping keyMapping) {
                    switchModeKey = keyMapping;
                }
            } catch (Throwable ignored) {
            }

            available = true;
            Mario64Mod.LOGGER.info("[mario64_dimension] Epic Fight detected — Mushroom Kingdom Vanilla-Mode safety bridge enabled!");
        } catch (Throwable t) {
            Mario64Mod.LOGGER.warn("[mario64_dimension] Epic Fight bridge could not bind reflection handles: {}", t.getMessage());
        }
    }

    /** Called ONLY while the local player is inside mario64_dimension:mushroom_kingdom. */
    public static void enforceVanillaModeInMushroomKingdom() {
        ensureInit();
        if (!available) {
            return;
        }
        try {
            if (switchModeKey != null) {
                switchModeKey.setDown(false);
                while (switchModeKey.consumeClick()) {
                    // Drain battle-mode toggle clicks while inside Mushroom Kingdom
                }
            }
            Object engine = getInstanceMethod.invoke(null);
            if (engine == null) {
                return;
            }
            Object patch = getPlayerPatchMethod.invoke(engine);
            if (patch == null) {
                return;
            }
            boolean inBattleMode = Boolean.TRUE.equals(isEpicFightModeMethod.invoke(patch));
            if (inBattleMode) {
                toVanillaModeMethod.invoke(patch, true);
            }
        } catch (Throwable ignored) {
        }
    }
}
