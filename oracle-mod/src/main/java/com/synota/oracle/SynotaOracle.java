package com.synota.oracle;

import com.mojang.logging.LogUtils;
import com.synota.oracle.command.OracleCommands;
import com.synota.oracle.config.OracleConfig;
import com.synota.oracle.http.OracleHttpClient;
import com.synota.oracle.memory.ConversationMemory;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Synota Frontier Oracle — Standalone Forge 1.20.1 AI helper mod with live server-side
 * world, multiblock, BlockEntity NBT, and progression diagnostics.
 */
@Mod(SynotaOracle.MOD_ID)
public final class SynotaOracle {
    public static final String MOD_ID = "synota_oracle";
    public static final Logger LOGGER = LogUtils.getLogger();

    private final ConversationMemory memory = new ConversationMemory();
    private final OracleHttpClient httpClient = new OracleHttpClient();

    public SynotaOracle(FMLJavaModLoadingContext context) {
        // Registered as COMMON with explicit filename synota_oracle-server.toml so Forge ConfigSync
        // NEVER transmits apiKey or endpoint settings to connecting clients.
        context.registerConfig(ModConfig.Type.COMMON, OracleConfig.SERVER_SPEC, OracleConfig.CONFIG_FILENAME);

        MinecraftForge.EVENT_BUS.addListener(this::onRegisterCommands);
        MinecraftForge.EVENT_BUS.addListener(this::onServerStarted);
        MinecraftForge.EVENT_BUS.addListener(this::onServerStopping);
        MinecraftForge.EVENT_BUS.addListener(this::onPlayerLoggedOut);

        LOGGER.info("Initialized {} — Standalone AI Helper (/ask, /oracle) ready.", MOD_ID);
    }

    private void onRegisterCommands(final RegisterCommandsEvent event) {
        OracleCommands.register(event.getDispatcher(), memory, httpClient);
    }

    private void onServerStarted(final ServerStartedEvent event) {
        OracleConfig.ResolvedBackend backend = OracleConfig.resolveBackend();
        LOGGER.info(
                "[Synota Oracle] Ready (mode={}, host={}, model={}, apiKey={})",
                backend.mode().name().toLowerCase(),
                backend.endpointHost(),
                backend.model(),
                backend.apiKeySource()
        );
    }

    private void onServerStopping(final ServerStoppingEvent event) {
        memory.clearAll();
        httpClient.shutdown();
    }

    private void onPlayerLoggedOut(final PlayerEvent.PlayerLoggedOutEvent event) {
        memory.onPlayerLogout(event.getEntity().getUUID());
    }
}
