package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Dynamically synchronizes Distant Horizons 3.3.3 LOD grass and foliage colors with:
 * <ol>
 *   <li>Serene Seasons whenever the active SubSeason or TropicalSeason changes (including
 *       initial multiplayer season sync and dimension changes).</li>
 *   <li>Strongly-colored custom biomes (such as {@code terralith:scarlet_mountains},
 *       {@code biomeswevegone:crimson_tundra}, {@code eternal_starlight:scarlet_forest},
 *       {@code ars_elemental:blazing_forest}, etc.) that declare explicit
 *       {@code grassColorOverride} / {@code foliageColorOverride} values — pre-seeding DH's
 *       {@code AbstractDhTintGetter_forge.setStaticColor} cache after biome sync so LODs render
 *       in their true saturated red/purple/pink biome colors instead of defaulting to green.</li>
 * </ol>
 *
 * <p>Uses pure reflection so {@code synota_core} has zero hard compile-time dependency
 * on either Serene Seasons or Distant Horizons.
 */
public final class SereneSeasonsDhSyncHandler {
    private static final int CHECK_INTERVAL_TICKS = 5;
    private static final int INITIAL_JOIN_SYNC_DELAY_TICKS = 40;

    private static final TagKey<Biome> SS_BLACKLISTED_BIOMES =
            TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("sereneseasons", "blacklisted_biomes"));

    private boolean reflectionChecked = false;
    private boolean dhReady = false;
    private boolean ssReady = false;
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
    private Method dhClientLevelGetWrapper;
    private Method dhBlockStateFromMc;
    private Method dhBiomeGetWrapper;
    private Method dhTintSetStaticColor;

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

        if (!ModList.get().isLoaded("distanthorizons")) {
            return;
        }
        ensureReflection();
        if (!dhReady) return;

        ClientLevel prevLevel = lastLevelRef.get();
        if (level != prevLevel) {
            lastLevelRef = new WeakReference<>(level);
            lastSeasonKey = null;
            joinSyncDelayTicks = INITIAL_JOIN_SYNC_DELAY_TICKS;
            clearDhTintCache();
        }

        boolean seasonalDim = ssReady && isDimensionWhitelisted(level);
        if (seasonalDim) {
            String currentSeasonKey = readCurrentSeasonKey(level);
            if (currentSeasonKey != null) {
                if (lastSeasonKey == null) {
                    lastSeasonKey = currentSeasonKey;
                } else if (!currentSeasonKey.equals(lastSeasonKey)) {
                    String previous = lastSeasonKey;
                    lastSeasonKey = currentSeasonKey;
                    joinSyncDelayTicks = -1;
                    refreshDistantHorizonsColors(level);
                    SynotaCore.LOGGER.info(
                            "[Synota] Season changed ({} -> {}) — cleared Distant Horizons tint cache and refreshed LOD foliage/grass colors.",
                            previous, currentSeasonKey
                    );
                    return;
                }
            }
        }

        if (joinSyncDelayTicks > 0) {
            joinSyncDelayTicks -= CHECK_INTERVAL_TICKS;
            if (joinSyncDelayTicks <= 0) {
                joinSyncDelayTicks = -1;
                refreshDistantHorizonsColors(level);
                SynotaCore.LOGGER.info(
                        "[Synota] Synced Distant Horizons LOD biome colors for dimension {} (season={}).",
                        level.dimension().location(), lastSeasonKey != null ? lastSeasonKey : "none"
                );
            }
        }
    }

    @SubscribeEvent
    public void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        resetTracking();
        if (dhReady) {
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
            return level.dimension().equals(Level.OVERWORLD);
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
        if (!ssReady) return null;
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

    private void refreshDistantHorizonsColors(ClientLevel level) {
        clearDhTintCache();
        seedExplicitBiomeColorOverrides(level);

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

    /**
     * Pre-seeds Distant Horizons' {@code AbstractDhTintGetter_forge.COLOR_BY_BLOCK_BIOME_PAIR}
     * with exact {@code grassColorOverride} / {@code foliageColorOverride} tints for every biome
     * that is not seasonally shifted (non-Overworld biomes + {@code sereneseasons:blacklisted_biomes}).
     * Prevents crimson/scarlet/strongly-colored biomes from caching plains-green LOD colors.
     */
    private void seedExplicitBiomeColorOverrides(ClientLevel level) {
        if (level == null || dhClientLevelGetWrapper == null || dhBlockStateFromMc == null
                || dhBiomeGetWrapper == null || dhTintSetStaticColor == null) {
            return;
        }
        try {
            Object levelWrapper = dhClientLevelGetWrapper.invoke(null, level);
            if (levelWrapper == null) return;

            List<Object> grassWrappers = new ArrayList<>();
            addBlockWrapper(grassWrappers, Blocks.GRASS_BLOCK.defaultBlockState(), levelWrapper);
            Block bwgLushGrass = ForgeRegistries.BLOCKS.getValue(
                    ResourceLocation.fromNamespaceAndPath("biomeswevegone", "lush_grass_block"));
            if (bwgLushGrass != null && bwgLushGrass != Blocks.AIR) {
                addBlockWrapper(grassWrappers, bwgLushGrass.defaultBlockState(), levelWrapper);
            }

            List<Object> leafWrappers = new ArrayList<>();
            addBlockWrapper(leafWrappers, Blocks.OAK_LEAVES.defaultBlockState(), levelWrapper);
            addBlockWrapper(leafWrappers, Blocks.JUNGLE_LEAVES.defaultBlockState(), levelWrapper);
            addBlockWrapper(leafWrappers, Blocks.ACACIA_LEAVES.defaultBlockState(), levelWrapper);
            addBlockWrapper(leafWrappers, Blocks.DARK_OAK_LEAVES.defaultBlockState(), levelWrapper);
            addBlockWrapper(leafWrappers, Blocks.MANGROVE_LEAVES.defaultBlockState(), levelWrapper);

            boolean seasonalDim = ssReady && isDimensionWhitelisted(level);
            Registry<Biome> biomeRegistry = level.registryAccess().registryOrThrow(Registries.BIOME);
            int seeded = 0;

            for (Holder.Reference<Biome> holder : biomeRegistry.holders().toList()) {
                // If this biome actively participates in Serene Seasons color shifting, let Serene Seasons drive it
                if (seasonalDim && !holder.is(SS_BLACKLISTED_BIOMES)) {
                    continue;
                }
                Biome biome = holder.value();
                Optional<Integer> grassOverride = biome.getSpecialEffects().getGrassColorOverride();
                Optional<Integer> foliageOverride = biome.getSpecialEffects().getFoliageColorOverride();
                if (grassOverride.isEmpty() && foliageOverride.isEmpty()) {
                    continue;
                }

                Object biomeWrapper = dhBiomeGetWrapper.invoke(null, holder, levelWrapper);
                if (biomeWrapper == null) continue;

                if (grassOverride.isPresent()) {
                    int rgb = 0xFF000000 | (grassOverride.get() & 0xFFFFFF);
                    for (Object gw : grassWrappers) {
                        dhTintSetStaticColor.invoke(null, gw, biomeWrapper, rgb);
                    }
                    seeded++;
                }
                if (foliageOverride.isPresent()) {
                    int rgb = 0xFF000000 | (foliageOverride.get() & 0xFFFFFF);
                    for (Object lw : leafWrappers) {
                        dhTintSetStaticColor.invoke(null, lw, biomeWrapper, rgb);
                    }
                }
            }
            if (seeded > 0) {
                SynotaCore.LOGGER.info("[Synota] Pre-seeded {} strongly-colored biome grass/foliage overrides into Distant Horizons LOD tint cache.", seeded);
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] DH explicit biome color pre-seed skipped: {}", t.toString());
        }
    }

    private void addBlockWrapper(List<Object> list, BlockState state, Object levelWrapper) {
        try {
            Object w = dhBlockStateFromMc.invoke(null, state, levelWrapper);
            if (w != null) list.add(w);
        } catch (Throwable ignored) {
        }
    }

    private void ensureReflection() {
        if (reflectionChecked) return;
        reflectionChecked = true;

        // 1. Distant Horizons handles
        try {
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

            try {
                Class<?> clientLevelWrapCls = Class.forName(
                        "com.seibel.distanthorizons.common.wrappers.world.ClientLevelWrapper_forge"
                );
                Class<?> iLevelWrapCls = Class.forName(
                        "com.seibel.distanthorizons.core.wrapperInterfaces.world.ILevelWrapper"
                );
                Class<?> blockWrapCls = Class.forName(
                        "com.seibel.distanthorizons.common.wrappers.block.BlockStateWrapper_forge"
                );
                Class<?> biomeWrapCls = Class.forName(
                        "com.seibel.distanthorizons.common.wrappers.block.BiomeWrapper_forge"
                );
                Class<?> tintGetterCls = Class.forName(
                        "com.seibel.distanthorizons.common.wrappers.block.AbstractDhTintGetter_forge"
                );
                dhClientLevelGetWrapper = clientLevelWrapCls.getMethod("getWrapper", ClientLevel.class);
                dhBlockStateFromMc = blockWrapCls.getMethod("fromBlockState", BlockState.class, iLevelWrapCls);
                dhBiomeGetWrapper = biomeWrapCls.getMethod("getBiomeWrapper", Holder.class, iLevelWrapCls);
                dhTintSetStaticColor = tintGetterCls.getMethod("setStaticColor", blockWrapCls, biomeWrapCls, Integer.class);
            } catch (Throwable t) {
                SynotaCore.LOGGER.debug("[Synota] DH static biome tint override reflection unavailable: {}", t.toString());
            }

            dhReady = (dhDelayedRenderProxyField != null || dhRenderProxyInstanceField != null);
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Distant Horizons sync reflection setup skipped: {}", t.toString());
        }

        // 2. Serene Seasons handles (optional)
        if (ModList.get().isLoaded("sereneseasons")) {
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
                ssReady = true;
            } catch (Throwable t) {
                SynotaCore.LOGGER.warn("[Synota] Serene Seasons sync reflection setup skipped: {}", t.toString());
            }
        }

        if (dhReady) {
            SynotaCore.LOGGER.info("[Synota] Distant Horizons dynamic biome & seasonal LOD color sync enabled (sereneseasons={}).", ssReady);
        }
    }
}
