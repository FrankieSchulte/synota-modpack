package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Dynamically synchronizes Distant Horizons 3.3.3 LOD grass and foliage colors with
 * Serene Seasons whenever the active SubSeason or TropicalSeason changes (including
 * initial multiplayer season sync and dimension changes).
 *
 * <p>How it works: Distant Horizons resolves LOD foliage/grass tints through Minecraft's
 * {@code BlockColors} / {@code BiomeColors} resolvers (which Serene Seasons hooks), but
 * caches the resulting RGB per {@code (BlockState, Biome)} pair inside
 * {@code AbstractDhTintGetter_forge.COLOR_BY_BLOCK_BIOME_PAIR} and bakes them into
 * in-memory GPU LOD render meshes. When the season changes, clearing only the tint cache
 * and DH's in-memory render cache ({@code clearRenderDataCache()}) re-tints every distant
 * forest smoothly from the local SQLite database with zero LOD data loss or server re-sync.
 *
 * <p>Uses pure reflection so {@code synota_core} has zero hard compile-time dependency
 * on either Serene Seasons or Distant Horizons.
 */
public final class SereneSeasonsDhSyncHandler {
    private static final int CHECK_INTERVAL_TICKS = 5;
    // Wait ~2s after entering a whitelisted level so multiplayer SyncSeasonCyclePacket and
    // biome tags have settled before doing a single initial LOD tint refresh.
    private static final int INITIAL_JOIN_SYNC_DELAY_TICKS = 40;

    private boolean reflectionChecked = false;
    private boolean reflectionReady = false;
    private int tickCounter = 0;

    private WeakReference<ClientLevel> lastLevelRef = new WeakReference<>(null);
    private String lastSeasonKey = null;
    private int joinSyncDelayTicks = -1;

    // Serene Seasons reflection handles
    private Method ssGetSeasonStateMethod;
    private Method ssGetSubSeasonMethod;
    private Method ssGetTropicalSeasonMethod;
    private Field ssModConfigSeasonsField;
    private Method ssIsDimensionWhitelistedMethod;

    // Distant Horizons reflection handles
    private Method dhClearCachedTintsMethod;
    private Field dhDelayedRenderProxyField;
    private Field dhRenderProxyInstanceField;

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (++tickCounter < CHECK_INTERVAL_TICKS) return;
        tickCounter = 0;

        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            resetTracking();
            return;
        }

        if (!ModList.get().isLoaded("sereneseasons") || !ModList.get().isLoaded("distanthorizons")) {
            return;
        }
        ensureReflection();
        if (!reflectionReady) return;

        ClientLevel prevLevel = lastLevelRef.get();
        if (level != prevLevel) {
            lastLevelRef = new WeakReference<>(level);
            lastSeasonKey = null;
            joinSyncDelayTicks = INITIAL_JOIN_SYNC_DELAY_TICKS;
            clearDhTintCache();
        }

        if (!isDimensionWhitelisted(level)) {
            joinSyncDelayTicks = -1;
            return;
        }

        String currentSeasonKey = readCurrentSeasonKey(level);
        if (currentSeasonKey == null) {
            return;
        }

        if (lastSeasonKey == null) {
            lastSeasonKey = currentSeasonKey;
            return;
        }

        if (!currentSeasonKey.equals(lastSeasonKey)) {
            String previous = lastSeasonKey;
            lastSeasonKey = currentSeasonKey;
            joinSyncDelayTicks = -1;
            refreshDistantHorizonsColors();
            SynotaCore.LOGGER.info(
                    "[Synota] Season changed ({} -> {}) — cleared Distant Horizons tint cache and refreshed LOD foliage/grass colors.",
                    previous, currentSeasonKey
            );
            return;
        }

        if (joinSyncDelayTicks > 0) {
            joinSyncDelayTicks -= CHECK_INTERVAL_TICKS;
            if (joinSyncDelayTicks <= 0) {
                joinSyncDelayTicks = -1;
                refreshDistantHorizonsColors();
                SynotaCore.LOGGER.info(
                        "[Synota] Synced Distant Horizons LOD colors for active season ({}).",
                        currentSeasonKey
                );
            }
        }
    }

    @SubscribeEvent
    public void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        resetTracking();
        if (reflectionReady) {
            clearDhTintCache();
        }
    }

    private void resetTracking() {
        lastLevelRef = new WeakReference<>(null);
        lastSeasonKey = null;
        joinSyncDelayTicks = -1;
    }

    private boolean isDimensionWhitelisted(ClientLevel level) {
        if (ssModConfigSeasonsField == null || ssIsDimensionWhitelistedMethod == null) {
            return true;
        }
        try {
            Object seasonsCfg = ssModConfigSeasonsField.get(null);
            if (seasonsCfg == null) return true;
            return Boolean.TRUE.equals(ssIsDimensionWhitelistedMethod.invoke(seasonsCfg, level.dimension()));
        } catch (Throwable ignored) {
            return true;
        }
    }

    private String readCurrentSeasonKey(ClientLevel level) {
        try {
            Object state = ssGetSeasonStateMethod.invoke(null, level);
            if (state == null) return null;
            Object subSeason = ssGetSubSeasonMethod.invoke(state);
            Object tropicalSeason = ssGetTropicalSeasonMethod.invoke(state);
            if (subSeason == null || tropicalSeason == null) return null;
            return subSeason + "|" + tropicalSeason;
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] Failed reading Serene Seasons state: {}", t.toString());
            return null;
        }
    }

    private void clearDhTintCache() {
        if (dhClearCachedTintsMethod == null) return;
        try {
            dhClearCachedTintsMethod.invoke(null);
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] Failed clearing Distant Horizons tint cache: {}", t.toString());
        }
    }

    private void refreshDistantHorizonsColors() {
        clearDhTintCache();

        Object renderProxy = null;
        try {
            if (dhDelayedRenderProxyField != null) {
                renderProxy = dhDelayedRenderProxyField.get(null);
            }
        } catch (Throwable ignored) {
        }
        if (renderProxy == null) {
            try {
                if (dhRenderProxyInstanceField != null) {
                    renderProxy = dhRenderProxyInstanceField.get(null);
                }
            } catch (Throwable ignored) {
            }
        }
        if (renderProxy == null) {
            return;
        }

        try {
            Method clearRenderDataCache = renderProxy.getClass().getMethod("clearRenderDataCache");
            clearRenderDataCache.invoke(renderProxy);
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Failed clearing Distant Horizons render data cache: {}", t.toString());
        }
    }

    private void ensureReflection() {
        if (reflectionChecked) return;
        reflectionChecked = true;
        try {
            Class<?> seasonHelperCls = Class.forName("sereneseasons.api.season.SeasonHelper");
            Class<?> seasonStateCls = Class.forName("sereneseasons.api.season.ISeasonState");
            ssGetSeasonStateMethod = seasonHelperCls.getMethod("getSeasonState", Level.class);
            ssGetSubSeasonMethod = seasonStateCls.getMethod("getSubSeason");
            ssGetTropicalSeasonMethod = seasonStateCls.getMethod("getTropicalSeason");

            try {
                Class<?> modConfigCls = Class.forName("sereneseasons.init.ModConfig");
                ssModConfigSeasonsField = modConfigCls.getField("seasons");
                Class<?> seasonsCfgCls = Class.forName("sereneseasons.config.SeasonsConfig");
                ssIsDimensionWhitelistedMethod = seasonsCfgCls.getMethod("isDimensionWhitelisted", ResourceKey.class);
            } catch (Throwable ignored) {
                ssModConfigSeasonsField = null;
                ssIsDimensionWhitelistedMethod = null;
            }

            try {
                Class<?> colorCacheCls = Class.forName(
                        "com.seibel.distanthorizons.common.wrappers.block.ClientBlockStateColorCache_forge"
                );
                dhClearCachedTintsMethod = colorCacheCls.getMethod("clearCachedTints");
            } catch (Throwable ignored) {
                Class<?> tintGetterCls = Class.forName(
                        "com.seibel.distanthorizons.common.wrappers.block.AbstractDhTintGetter_forge"
                );
                dhClearCachedTintsMethod = tintGetterCls.getMethod("clear");
            }

            try {
                Class<?> dhDelayedCls = Class.forName("com.seibel.distanthorizons.api.DhApi$Delayed");
                dhDelayedRenderProxyField = dhDelayedCls.getField("renderProxy");
            } catch (Throwable ignored) {
                dhDelayedRenderProxyField = null;
            }

            try {
                Class<?> dhProxyCls = Class.forName("com.seibel.distanthorizons.core.render.DhApiRenderProxy");
                dhRenderProxyInstanceField = dhProxyCls.getField("INSTANCE");
            } catch (Throwable ignored) {
                dhRenderProxyInstanceField = null;
            }

            reflectionReady = (dhDelayedRenderProxyField != null || dhRenderProxyInstanceField != null);
            if (reflectionReady) {
                SynotaCore.LOGGER.info("[Synota] Serene Seasons <-> Distant Horizons dynamic LOD tint sync enabled.");
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Serene Seasons <-> DH sync reflection setup skipped: {}", t.toString());
        }
    }
}
