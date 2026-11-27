package com.synota.oracle;

import com.mojang.logging.LogUtils;
import com.synota.oracle.command.OracleCommands;
import com.synota.oracle.config.OracleClientConfig;
import com.synota.oracle.config.OracleConfig;
import com.synota.oracle.entity.VerityCompanionManager;
import com.synota.oracle.http.OracleHttpClient;
import com.synota.oracle.memory.ConversationMemory;
import com.synota.oracle.memory.VerityPlayerData;
import com.synota.oracle.network.OracleNetwork;
import com.synota.oracle.registry.VerityRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Verity (Synota Frontier Oracle) — Standalone Forge 1.20.1 AI companion mod featuring a physical
 * 3D floating yellow sphere companion ({@code synota_oracle:verity}), pocketable {@code verity_orb},
 * spatial/muffled spoken voice replies, persistent Karma &amp; memory, and live server-side world,
 * entity, Curios, multiblock, NBT, recipe, and progression diagnostics.
 */
@Mod(SynotaOracle.MOD_ID)
public final class SynotaOracle {
    public static final String MOD_ID = "synota_oracle";
    public static final Logger LOGGER = LogUtils.getLogger();

    private final ConversationMemory memory = new ConversationMemory();
    private final OracleHttpClient httpClient = new OracleHttpClient();

    public SynotaOracle(FMLJavaModLoadingContext context) {
        IEventBus modBus = context.getModEventBus();

        // Register 3D Verity companion entity & pocketable Verity Orb item
        VerityRegistry.register(modBus);

        // Registered as COMMON with explicit filename synota_oracle-server.toml so Forge ConfigSync
        // NEVER transmits apiKey or endpoint settings to connecting clients.
        context.registerConfig(ModConfig.Type.COMMON, OracleConfig.SERVER_SPEC, OracleConfig.CONFIG_FILENAME);
        context.registerConfig(ModConfig.Type.CLIENT, OracleClientConfig.CLIENT_SPEC, OracleClientConfig.CLIENT_CONFIG_FILENAME);

        modBus.addListener(this::onCommonSetup);

        MinecraftForge.EVENT_BUS.addListener(this::onRegisterCommands);
        MinecraftForge.EVENT_BUS.addListener(this::onServerStarted);
        MinecraftForge.EVENT_BUS.addListener(this::onServerStopping);
        MinecraftForge.EVENT_BUS.addListener(this::onPlayerLoggedOut);
        MinecraftForge.EVENT_BUS.addListener(this::onPlayerClone);
        MinecraftForge.EVENT_BUS.addListener(this::onPlayerChangedDimension);
        MinecraftForge.EVENT_BUS.addListener(this::onPlayerTick);

        LOGGER.info("Initialized {} — Verity 3D AI Companion (/verity, /ask, /oracle) ready.", MOD_ID);
    }

    private void onCommonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(OracleNetwork::register);
    }

    private void onRegisterCommands(final RegisterCommandsEvent event) {
        OracleCommands.register(event.getDispatcher(), memory, httpClient);
    }

    private void onServerStarted(final ServerStartedEvent event) {
        OracleConfig.ResolvedBackend backend = OracleConfig.resolveBackend();
        OracleConfig.ResolvedTts tts = OracleConfig.resolveTts(backend);
        LOGGER.info(
                "[Verity] Ready (mode={}, host={}, model={}, personality={}, apiKey={}, voice={}/{})",
                backend.mode().name().toLowerCase(),
                backend.endpointHost(),
                backend.model(),
                OracleConfig.resolvePersonalityMode(),
                backend.apiKeySource(),
                tts.enabled() ? tts.provider() : "off",
                tts.voice()
        );
        if (backend.isRetiredGemini25Model()) {
            LOGGER.warn(
                    "[Verity] Model '{}' is retired by Google for new API keys on generativelanguage.googleapis.com! Run '/oracle setmodel {}' (15 RPM) or '/oracle setmodel gemini-3.8-flash' (5 RPM), or update config/{}.",
                    backend.model(),
                    OracleConfig.DEFAULT_MODEL,
                    OracleConfig.CONFIG_FILENAME
            );
        }
    }

    private void onServerStopping(final ServerStoppingEvent event) {
        memory.clearAll();
        VerityCompanionManager.clearCache();
        httpClient.shutdown();
    }

    private void onPlayerLoggedOut(final PlayerEvent.PlayerLoggedOutEvent event) {
        memory.onPlayerLogout(event.getEntity().getUUID());
    }

    private void onPlayerClone(final PlayerEvent.Clone event) {
        if (event.getOriginal() instanceof ServerPlayer orig && event.getEntity() instanceof ServerPlayer next) {
            VerityPlayerData.copyOnClone(orig, next);
        }
    }

    private void onPlayerChangedDimension(final PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            VerityCompanionManager.handlePlayerChangedDimension(sp);
        }
    }

    private void onPlayerTick(final TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (event.player instanceof ServerPlayer sp && sp.tickCount % 20 == 0) {
            VerityCompanionManager.tickPlayerFollow(sp);
        }
    }
}
