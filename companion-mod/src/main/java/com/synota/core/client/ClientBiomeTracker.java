package com.synota.core.client;

import com.synota.core.SynotaCore;
import com.synota.core.config.SynotaConfig;
import com.synota.core.progression.BiomeTierResolver;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Watches the local player's biome & dimension smoothly with boundary debouncing,
 * post-dimension loading warmup, per-biome cooldown memory, and live danger-zone tracking.
 */
@EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
public final class ClientBiomeTracker {
    private static ResourceLocation confirmedBiome = null;
    private static ResourceLocation confirmedDimension = null;
    private static ResourceLocation pendingBiome = null;
    private static int pendingTicks = 0;
    private static int tickCounter = 0;
    private static int warmupTicks = 0;
    private static int dimensionArrivalDelay = 0;

    private static final Map<ResourceLocation, Long> lastAnnouncedMs = new HashMap<>();

    private static final int CHECK_INTERVAL_TICKS = 10;
    private static final int DEBOUNCE_TICKS = 20;         // ~1.0s steady in new biome before announcing
    private static final int LOGIN_WARMUP_TICKS = 40;     // ~2.0s after join so initial banner feels cinematic
    private static final int DIMENSION_WARMUP_TICKS = 20; // ~1.0s after dimension change so loading screen clears first

    private ClientBiomeTracker() {}

    public static void reset() {
        confirmedBiome = null;
        confirmedDimension = null;
        pendingBiome = null;
        pendingTicks = 0;
        tickCounter = 0;
        warmupTicks = 0;
        dimensionArrivalDelay = 0;
        lastAnnouncedMs.clear();
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.isPaused()) return;

        if (warmupTicks < LOGIN_WARMUP_TICKS) {
            warmupTicks++;
            return;
        }

        if (dimensionArrivalDelay > 0) {
            dimensionArrivalDelay--;
            if (dimensionArrivalDelay == 0) {
                ResourceLocation dimId = mc.level.dimension().location();
                Holder<Biome> arrivalHolder = mc.level.getBiome(mc.player.blockPosition());
                Optional<ResourceKey<Biome>> keyOpt = arrivalHolder.unwrapKey();
                if (keyOpt.isPresent()) {
                    ResourceLocation biomeId = keyOpt.get().location();
                    confirmedBiome = biomeId;
                    confirmedDimension = dimId;
                    pendingBiome = null;
                    pendingTicks = 0;
                    announceBiome(dimId, arrivalHolder, biomeId, true);
                }
            }
            return;
        }

        tickCounter++;
        if (tickCounter < CHECK_INTERVAL_TICKS) return;
        tickCounter = 0;

        ResourceLocation dimId = mc.level.dimension().location();
        Holder<Biome> biomeHolder = mc.level.getBiome(mc.player.blockPosition());
        Optional<ResourceKey<Biome>> keyOpt = biomeHolder.unwrapKey();
        if (keyOpt.isEmpty()) return;
        ResourceLocation biomeId = keyOpt.get().location();

        boolean dimensionChanged = confirmedDimension != null && !confirmedDimension.equals(dimId);
        if (dimensionChanged) {
            // Wait ~1s so Minecraft's portal/dimension loading screen clears before playing the arrival banner!
            confirmedDimension = dimId;
            confirmedBiome = null;
            pendingBiome = null;
            pendingTicks = 0;
            dimensionArrivalDelay = DIMENSION_WARMUP_TICKS;
            return;
        }

        if (confirmedBiome == null) {
            confirmedBiome = biomeId;
            confirmedDimension = dimId;
            pendingBiome = null;
            pendingTicks = 0;
            announceBiome(dimId, biomeHolder, biomeId, true);
            return;
        }

        if (biomeId.equals(confirmedBiome)) {
            pendingBiome = null;
            pendingTicks = 0;
            return;
        }

        if (biomeId.equals(pendingBiome)) {
            pendingTicks += CHECK_INTERVAL_TICKS;
            if (pendingTicks >= DEBOUNCE_TICKS) {
                confirmedBiome = biomeId;
                confirmedDimension = dimId;
                pendingBiome = null;
                pendingTicks = 0;
                announceBiome(dimId, biomeHolder, biomeId, false);
            }
        } else {
            pendingBiome = biomeId;
            pendingTicks = CHECK_INTERVAL_TICKS;
        }
    }

    private static void announceBiome(ResourceLocation dimId, Holder<Biome> biomeHolder, ResourceLocation biomeId, boolean forceShow) {
        BiomeTierResolver.BiomePresentation pres = BiomeTierResolver.resolvePresentation(
                dimId, biomeHolder, biomeId, ClientProgressState.getBiomeOverrides()
        );
        boolean isDanger = pres.tier().level > ClientProgressState.getPartyTier();

        // Always update live state so the Tier Crest danger indicator stays accurate even when banners are disabled
        ClientProgressState.updateCurrentBiome(pres, isDanger);

        if (!SynotaConfig.CLIENT.enableBiomeBanners.get()) return;

        // Optional river/beach crossing suppression (never suppresses danger zones or forced arrivals)
        if (!forceShow && !isDanger
                && SynotaConfig.CLIENT.suppressMinorRiverBanners.get()
                && BiomeTierResolver.isMinorWaterBiome(biomeId)) {
            return;
        }

        // Per-biome cooldown memory prevents spam when weaving along a biome border
        long nowMs = Util.getMillis();
        long cooldownMs = SynotaConfig.CLIENT.biomeReannounceCooldownSeconds.get() * 1000L;
        if (!forceShow && !isDanger && cooldownMs > 0L) {
            Long last = lastAnnouncedMs.get(biomeId);
            if (last != null && (nowMs - last) < cooldownMs) {
                return;
            }
        }

        lastAnnouncedMs.put(biomeId, nowMs);
        ClientProgressState.showBiomeBanner(pres, isDanger);
    }
}
