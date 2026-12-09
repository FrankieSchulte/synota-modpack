package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Dedicated client-only entrypoint for NeoForge 1.21.1 (replaces Forge 1.20.1 {@code DistExecutor}).
 * Registers client-only render/compat handlers and runs early config migrations safely off dedicated servers.
 */
@Mod(value = SynotaCore.MOD_ID, dist = Dist.CLIENT)
public final class SynotaCoreClient {
    public SynotaCoreClient(IEventBus modBus, ModContainer modContainer) {
        SynotaSettingsMigration.runEarlyFileMigrations();

        OrbitalRailgunOculusCompat orbitalCompat = new OrbitalRailgunOculusCompat();
        modBus.addListener(orbitalCompat::onRegisterReloadListeners);
        NeoForge.EVENT_BUS.register(orbitalCompat);

        NeoForge.EVENT_BUS.register(new AtmosphericsShaderCompatHandler());
        NeoForge.EVENT_BUS.register(new PlayerReviveClientFixes());
        // Retro64 / Mario 64 dimension hooks are cleanly dormant until retro64 is present on 1.21.1
        NeoForge.EVENT_BUS.register(new Retro64CameraFix());
        NeoForge.EVENT_BUS.register(new WeaponTooltipHandler());
        NeoForge.EVENT_BUS.register(new SynotaTooltipEnhancer());
        NeoForge.EVENT_BUS.register(new SynotaChatFilter());
        NeoForge.EVENT_BUS.register(new RareTitleScareManager());

        modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> {
            ClientModListDisplayTestFix.apply();
            Retro64HeadlessCrashFix.apply();
            EternalStarlightRenderLayerFix.apply();
            VideoSettingsSynotaTab.register();
            LockedFeedbackClientHandler.registerDynamicClientListeners();
        }));
    }
}
