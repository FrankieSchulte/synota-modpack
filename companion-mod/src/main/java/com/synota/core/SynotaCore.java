package com.synota.core;

import com.mojang.logging.LogUtils;
import com.synota.core.client.AtmosphericsShaderCompatHandler;
import com.synota.core.client.ClientModListDisplayTestFix;
import com.synota.core.client.EmbeddiumSynotaTab;
import com.synota.core.client.EternalStarlightRenderLayerFix;
import com.synota.core.client.OrbitalRailgunOculusCompat;
import com.synota.core.client.PlayerReviveClientFixes;
import com.synota.core.client.Retro64CameraFix;
import com.synota.core.client.Retro64HeadlessCrashFix;
import com.synota.core.client.DistantHorizonsBiomeColorHandler;
import com.synota.core.client.SynotaSettingsMigration;
import com.synota.core.client.WeaponTooltipHandler;
import com.synota.core.combat.BossCoopScalingHandler;
import com.synota.core.combat.GearBalanceHandler;
import com.synota.core.command.SynotaCommands;
import com.synota.core.compat.BeeAiUnstuckHandler;
import com.synota.core.compat.EpicFightModeEnforcer;
import com.synota.core.compat.SynotaLeakFixes;
import com.synota.core.config.SynotaConfig;
import com.synota.core.coop.CoopDownedAlertHandler;
import com.synota.core.death.DeathStakesHandler;
import com.synota.core.economy.WalletCoinCondenser;
import com.synota.core.network.SynotaNetwork;
import com.synota.core.progression.BiomeMobScalingHandler;
import com.synota.core.progression.ConvergenceRitualHandler;
import com.synota.core.progression.CoopBossLootHandler;
import com.synota.core.progression.LockedContentHandler;
import com.synota.core.progression.ProgressionSyncHandler;
import com.synota.core.progression.StructureDiscoveryHandler;
import com.synota.core.skills.SkillCombatHandler;
import com.synota.core.skills.SkillModCompatBridge;
import com.synota.core.world.FloatingSnowCleanupHandler;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;

@Mod(SynotaCore.MOD_ID)
public final class SynotaCore {
    public static final String MOD_ID = "synota_core";
    public static final String PACK_DISPLAY_NAME = "ScrubNub Synota's Suite";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SynotaCore(FMLJavaModLoadingContext context) {
        IEventBus modBus = context.getModEventBus();

        context.registerConfig(ModConfig.Type.CLIENT, SynotaConfig.CLIENT_SPEC);
        context.registerConfig(ModConfig.Type.SERVER, SynotaConfig.SERVER_SPEC);

        modBus.addListener(this::onCommonSetup);
        modBus.addListener(this::onConfigReload);

        MinecraftForge.EVENT_BUS.register(new ProgressionSyncHandler());
        MinecraftForge.EVENT_BUS.register(new BiomeMobScalingHandler());
        MinecraftForge.EVENT_BUS.register(new CoopBossLootHandler());
        MinecraftForge.EVENT_BUS.register(new DeathStakesHandler());
        MinecraftForge.EVENT_BUS.register(new WalletCoinCondenser());
        MinecraftForge.EVENT_BUS.register(new LockedContentHandler());
        MinecraftForge.EVENT_BUS.register(new CoopDownedAlertHandler());
        MinecraftForge.EVENT_BUS.register(new StructureDiscoveryHandler());
        MinecraftForge.EVENT_BUS.register(new ConvergenceRitualHandler());
        MinecraftForge.EVENT_BUS.register(new SkillCombatHandler());
        MinecraftForge.EVENT_BUS.register(new EpicFightModeEnforcer());
        MinecraftForge.EVENT_BUS.register(new BeeAiUnstuckHandler());
        MinecraftForge.EVENT_BUS.register(new SynotaLeakFixes());
        MinecraftForge.EVENT_BUS.register(new FloatingSnowCleanupHandler());
        MinecraftForge.EVENT_BUS.register(new GearBalanceHandler());
        MinecraftForge.EVENT_BUS.register(new BossCoopScalingHandler());
        MinecraftForge.EVENT_BUS.addListener(this::onRegisterCommands);

        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            SynotaSettingsMigration.runEarlyFileMigrations();
            OrbitalRailgunOculusCompat orbitalCompat = new OrbitalRailgunOculusCompat();
            modBus.addListener(orbitalCompat::onRegisterReloadListeners);
            MinecraftForge.EVENT_BUS.register(orbitalCompat);
            MinecraftForge.EVENT_BUS.register(new DistantHorizonsBiomeColorHandler());
            MinecraftForge.EVENT_BUS.register(new AtmosphericsShaderCompatHandler());
            MinecraftForge.EVENT_BUS.register(new PlayerReviveClientFixes());
            MinecraftForge.EVENT_BUS.register(new Retro64CameraFix());
            MinecraftForge.EVENT_BUS.register(new WeaponTooltipHandler());
            modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> {
                ClientModListDisplayTestFix.apply();
                Retro64HeadlessCrashFix.apply();
                EternalStarlightRenderLayerFix.apply();
                EmbeddiumSynotaTab.register();
            }));
        });

        LOGGER.info("Initialized {} — Frontier Guild HUD, Roguelike Combat Mastery, Terraria Coins/Wallet Condenser, Biome/Structure Banners, Co-op Alerts & Selective Death Stakes ready.", MOD_ID);
    }

    private void onCommonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            SynotaNetwork.register();
            SkillModCompatBridge.registerDynamicListeners();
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
}
