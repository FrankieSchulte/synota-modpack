package com.synota.core;

import com.mojang.logging.LogUtils;
import com.synota.core.attachment.SynotaAttachments;
import com.synota.core.combat.BossCoopScalingHandler;
import com.synota.core.combat.GearBalanceHandler;
import com.synota.core.command.SynotaCommands;
import com.synota.core.compat.BeeAiUnstuckHandler;
import com.synota.core.compat.EpicFightModeEnforcer;
import com.synota.core.compat.PlayerReviveServerFixes;
import com.synota.core.compat.PlayerReviveWaterFix;
import com.synota.core.compat.SynotaLeakFixes;
import com.synota.core.config.SynotaConfig;
import com.synota.core.coop.CoopDownedAlertHandler;
import com.synota.core.death.DeathStakesHandler;
import com.synota.core.economy.WalletCoinCondenser;
import com.synota.core.network.SynotaNetwork;
import com.synota.core.perf.IncendiumTickTagTracker;
import com.synota.core.perf.SynotaCurioSnapshot;
import com.synota.core.progression.BiomeMobScalingHandler;
import com.synota.core.progression.ConvergenceRitualHandler;
import com.synota.core.progression.CoopBossLootHandler;
import com.synota.core.progression.LifeSkillXpHandler;
import com.synota.core.progression.LockedContentHandler;
import com.synota.core.progression.ProgressionSyncHandler;
import com.synota.core.progression.StructureDiscoveryHandler;
import com.synota.core.skills.SkillCombatHandler;
import com.synota.core.skills.SkillModCompatBridge;
import com.synota.core.world.FloatingSnowCleanupHandler;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

@Mod(SynotaCore.MOD_ID)
public final class SynotaCore {
    public static final String MOD_ID = "synota_core";
    public static final String PACK_DISPLAY_NAME = "ScrubNub Synota's Suite";
    public static final Logger LOGGER = LogUtils.getLogger();

    private final LockedContentHandler lockedContentHandler = new LockedContentHandler();

    public SynotaCore(IEventBus modBus, ModContainer modContainer) {
        SynotaAttachments.ATTACHMENT_TYPES.register(modBus);

        modContainer.registerConfig(ModConfig.Type.CLIENT, SynotaConfig.CLIENT_SPEC);
        modContainer.registerConfig(ModConfig.Type.SERVER, SynotaConfig.SERVER_SPEC);

        modBus.addListener(SynotaNetwork::registerPayloads);
        modBus.addListener(com.synota.core.progression.ItemRarityHandler::onModifyDefaultComponents);
        modBus.addListener(this::onCommonSetup);
        modBus.addListener(this::onConfigReload);

        NeoForge.EVENT_BUS.register(new ProgressionSyncHandler());
        NeoForge.EVENT_BUS.register(new BiomeMobScalingHandler());
        NeoForge.EVENT_BUS.register(new CoopBossLootHandler());
        NeoForge.EVENT_BUS.register(new DeathStakesHandler());
        NeoForge.EVENT_BUS.register(new WalletCoinCondenser());
        NeoForge.EVENT_BUS.register(lockedContentHandler);
        NeoForge.EVENT_BUS.register(new CoopDownedAlertHandler());
        NeoForge.EVENT_BUS.register(new StructureDiscoveryHandler());
        NeoForge.EVENT_BUS.register(new LifeSkillXpHandler());
        NeoForge.EVENT_BUS.register(new ConvergenceRitualHandler());
        NeoForge.EVENT_BUS.register(new SkillCombatHandler());
        NeoForge.EVENT_BUS.register(new com.synota.core.skills.DeathSaveHandler());
        NeoForge.EVENT_BUS.register(new EpicFightModeEnforcer());
        NeoForge.EVENT_BUS.register(new PlayerReviveWaterFix());
        NeoForge.EVENT_BUS.register(new PlayerReviveServerFixes());
        NeoForge.EVENT_BUS.register(new BeeAiUnstuckHandler());
        NeoForge.EVENT_BUS.register(new SynotaLeakFixes());
        NeoForge.EVENT_BUS.register(new FloatingSnowCleanupHandler());
        NeoForge.EVENT_BUS.register(new GearBalanceHandler());
        NeoForge.EVENT_BUS.register(new BossCoopScalingHandler());
        NeoForge.EVENT_BUS.register(new IncendiumTickTagTracker());
        NeoForge.EVENT_BUS.addListener(this::onRegisterCommands);

        LOGGER.info("Initialized {} (NeoForge 1.21.1) — Frontier Guild HUD, Roguelike Combat Mastery, Terraria Coins/Wallet Condenser, Biome/Structure Banners, Co-op Alerts & Selective Death Stakes ready.", MOD_ID);
    }

    private void onCommonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            SkillModCompatBridge.registerDynamicListeners();
            lockedContentHandler.registerDynamicModListeners();
            SynotaCurioSnapshot.registerDynamicCurioChangeListener();
        });
    }

    private void onConfigReload(final ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == SynotaConfig.SERVER_SPEC) {
            BiomeMobScalingHandler.invalidateOverrideCache();
            ProgressionSyncHandler.syncAllOnlinePlayers(ServerLifecycleHooks.getCurrentServer());
        }
    }

    private void onRegisterCommands(final RegisterCommandsEvent event) {
        SynotaCommands.register(event.getDispatcher());
    }

    /**
     * Opens a resource bundled inside synota_core's mod JAR.
     * Kept on a non-mixin class so Mixin class remapping never redirects
     * {@code getResourceAsStream} to a vanilla target class's module.
     */
    public static InputStream openBundledResource(String... pathSegments) throws IOException {
        String joined = "/" + String.join("/", pathSegments);
        InputStream stream = SynotaCore.class.getResourceAsStream(joined);
        if (stream != null) {
            return stream;
        }
        var modFile = ModList.get().getModFileById(MOD_ID);
        if (modFile != null) {
            Path resPath = modFile.getFile().findResource(pathSegments);
            if (Files.exists(resPath)) {
                return Files.newInputStream(resPath);
            }
        }
        return null;
    }
}
