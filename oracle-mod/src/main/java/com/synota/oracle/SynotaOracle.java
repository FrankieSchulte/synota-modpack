package com.synota.oracle;

import com.mojang.logging.LogUtils;
import com.synota.oracle.command.OracleCommands;
import com.synota.oracle.config.OracleClientConfig;
import com.synota.oracle.config.OracleConfig;
import com.synota.oracle.http.OracleHttpClient;
import com.synota.oracle.memory.ConversationMemory;
import com.synota.oracle.network.OracleNetwork;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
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
 * Verity (Synota Frontier Oracle) — Standalone Forge 1.20.1 AI companion mod with live server-side
 * world, entity, Curios, multiblock, NBT, recipe, and progression diagnostics, animated yellow
 * smiley HUD, and pluggable spoken voice replies.
 */
@Mod(SynotaOracle.MOD_ID)
public final class SynotaOracle {
    public static final String MOD_ID = "synota_oracle";
    public static final Logger LOGGER = LogUtils.getLogger();

    private final ConversationMemory memory = new ConversationMemory();
    private final OracleHttpClient httpClient = new OracleHttpClient();

    public SynotaOracle(FMLJavaModLoadingContext context) {
        IEventBus modBus = context.getModEventBus();

        // Registered as COMMON with explicit filename synota_oracle-server.toml so Forge ConfigSync
        // NEVER transmits apiKey or endpoint settings to connecting clients.
        context.registerConfig(ModConfig.Type.COMMON, OracleConfig.SERVER_SPEC, OracleConfig.CONFIG_FILENAME);
        context.registerConfig(ModConfig.Type.CLIENT, OracleClientConfig.CLIENT_SPEC, OracleClientConfig.CLIENT_CONFIG_FILENAME);

        modBus.addListener(this::onCommonSetup);

        MinecraftForge.EVENT_BUS.addListener(this::onRegisterCommands);
        MinecraftForge.EVENT_BUS.addListener(this::onServerStarted);
        MinecraftForge.EVENT_BUS.addListener(this::onServerStopping);
        MinecraftForge.EVENT_BUS.addListener(this::onPlayerLoggedOut);

        LOGGER.info("Initialized {} — Verity AI Companion (/verity, /ask, /oracle) ready.", MOD_ID);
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
                "[Verity] Ready (mode={}, host={}, model={}, apiKey={}, voice={}/{})",
                backend.mode().name().toLowerCase(),
                backend.endpointHost(),
                backend.model(),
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
        httpClient.shutdown();
    }

    private void onPlayerLoggedOut(final PlayerEvent.PlayerLoggedOutEvent event) {
        memory.onPlayerLogout(event.getEntity().getUUID());
    }
}
