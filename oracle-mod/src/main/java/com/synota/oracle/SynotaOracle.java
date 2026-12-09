package com.synota.oracle;

import com.mojang.logging.LogUtils;
import com.synota.oracle.admin.VerityAdminManager;
import com.synota.oracle.command.OracleCommands;
import com.synota.oracle.config.OracleClientConfig;
import com.synota.oracle.config.OracleConfig;
import com.synota.oracle.entity.VerityCompanionManager;
import com.synota.oracle.http.OracleHttpClient;
import com.synota.oracle.memory.ConversationMemory;
import com.synota.oracle.memory.VerityPlayerData;
import com.synota.oracle.network.OracleNetwork;
import com.synota.oracle.network.VerityVoiceQueryHandler;
import com.synota.oracle.registry.VerityRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.slf4j.Logger;

/**
 * Verity (Synota Frontier Oracle) — Standalone NeoForge 1.21.1 AI companion mod featuring a physical
 * 3D floating yellow sphere companion ({@code synota_oracle:verity}), pocketable {@code verity_orb},
 * spatial/muffled spoken voice replies, persistent Karma &amp; memory, and live server-side world,
 * entity, Curios, multiblock, Data Component/capability, recipe, and progression diagnostics.
 */
@Mod(SynotaOracle.MOD_ID)
public final class SynotaOracle {
    public static final String MOD_ID = "synota_oracle";
    public static final Logger LOGGER = LogUtils.getLogger();

    private final ConversationMemory memory = new ConversationMemory();
    private final OracleHttpClient httpClient = new OracleHttpClient();

    public SynotaOracle(IEventBus modBus, ModContainer modContainer) {
        // Register 3D Verity companion entity & pocketable Verity Orb item
        VerityRegistry.register(modBus);

        // Registered as COMMON with explicit filename synota_oracle-server.toml so NeoForge ConfigSync
        // NEVER transmits apiKey or endpoint settings to connecting clients.
        modContainer.registerConfig(ModConfig.Type.COMMON, OracleConfig.SERVER_SPEC, OracleConfig.CONFIG_FILENAME);
        modContainer.registerConfig(ModConfig.Type.CLIENT, OracleClientConfig.CLIENT_SPEC, OracleClientConfig.CLIENT_CONFIG_FILENAME);

        // Wire shared server-side memory & HTTP client for optional C2S Push-to-Talk voice queries
        VerityVoiceQueryHandler.init(memory, httpClient);

        modBus.addListener(OracleNetwork::onRegisterPayloads);

        NeoForge.EVENT_BUS.addListener(this::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(this::onServerStarted);
        NeoForge.EVENT_BUS.addListener(this::onServerStopping);
        NeoForge.EVENT_BUS.addListener(this::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(this::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(this::onPlayerClone);
        NeoForge.EVENT_BUS.addListener(this::onPlayerChangedDimension);
        NeoForge.EVENT_BUS.addListener(this::onPlayerTick);

        LOGGER.info("Initialized {} — Verity 3D AI Companion (/verity, /ask, /oracle) ready for NeoForge 1.21.1.", MOD_ID);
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
        VerityVoiceQueryHandler.clearAll();
        VerityCompanionManager.clearCache();
        httpClient.shutdown();
    }

    private void onPlayerLoggedIn(final PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            VerityAdminManager.onPlayerLogin(sp);
        }
    }

    private void onPlayerLoggedOut(final PlayerEvent.PlayerLoggedOutEvent event) {
        memory.onPlayerLogout(event.getEntity().getUUID());
        VerityVoiceQueryHandler.onPlayerLogout(event.getEntity().getUUID());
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

    private void onPlayerTick(final PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer sp && sp.tickCount % 20 == 0) {
            VerityCompanionManager.tickPlayerFollow(sp);
        }
    }
}
