package com.synota.core.client;

import com.synota.core.SynotaCore;
import com.synota.core.config.SynotaConfig;
import com.synota.core.progression.BiomeTierResolver;
import com.synota.core.progression.FrontierTier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Optional;

/**
 * Watches the local player's biome & dimension smoothly with boundary debouncing,
 * triggering Valheim-style Biome & Tier Banners on region entry.
 */
@Mod.EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
public final class ClientBiomeTracker {
    private static ResourceLocation confirmedBiome = null;
    private static ResourceLocation confirmedDimension = null;
    private static ResourceLocation pendingBiome = null;
    private static int pendingTicks = 0;
    private static int tickCounter = 0;
    private static int warmupTicks = 0;

    private static final int CHECK_INTERVAL_TICKS = 10;
    private static final int DEBOUNCE_TICKS = 20; // ~1.0s steady in new biome before announcing
    private static final int LOGIN_WARMUP_TICKS = 40; // ~2.0s after join so initial banner feels cinematic

    private ClientBiomeTracker() {}

    public static void reset() {
        confirmedBiome = null;
        confirmedDimension = null;
        pendingBiome = null;
        pendingTicks = 0;
        tickCounter = 0;
        warmupTicks = 0;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!SynotaConfig.CLIENT.enableBiomeBanners.get()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.isPaused()) return;

        if (warmupTicks < LOGIN_WARMUP_TICKS) {
            warmupTicks++;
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

        if (confirmedBiome == null || dimensionChanged) {
            // Immediate announcement on world join (after warmup) or dimension change
            confirmedBiome = biomeId;
            confirmedDimension = dimId;
            pendingBiome = null;
            pendingTicks = 0;
            announceBiome(dimId, biomeId);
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
                announceBiome(dimId, biomeId);
            }
        } else {
            pendingBiome = biomeId;
            pendingTicks = CHECK_INTERVAL_TICKS;
        }
    }

    private static void announceBiome(ResourceLocation dimId, ResourceLocation biomeId) {
        FrontierTier biomeTier = BiomeTierResolver.resolveTier(dimId, biomeId, ClientProgressState.getBiomeOverrides());
        boolean isDanger = biomeTier.level > ClientProgressState.getPartyTier();
        String biomeName = BiomeTierResolver.formatBiomeName(biomeId);
        String regionTag = BiomeTierResolver.formatRegionSource(dimId, biomeId);
        ClientProgressState.showBiomeBanner(biomeName, regionTag, biomeTier, isDanger);
    }
}
