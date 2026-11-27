package com.synota.mario64;

import com.synota.mario64.config.Mario64Config;
import com.synota.mario64.network.Sm64Network;
import com.synota.mario64.registry.ModBlocks;
import com.synota.mario64.registry.ModEntities;
import com.synota.mario64.registry.ModFluids;
import com.synota.mario64.registry.ModItems;
import com.synota.mario64.registry.ModSounds;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(Mario64Mod.MOD_ID)
public final class Mario64Mod {
    public static final String MOD_ID = "mario64_dimension";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public Mario64Mod(FMLJavaModLoadingContext context) {
        IEventBus modBus = context.getModEventBus();
        ModSounds.register(modBus);
        ModFluids.register(modBus);
        ModBlocks.register(modBus);
        ModItems.register(modBus);
        ModEntities.register(modBus);
        modBus.addListener(this::onCommonSetup);

        context.registerConfig(ModConfig.Type.COMMON, Mario64Config.COMMON_SPEC);
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(Sm64Network::register);
        LOGGER.info("[mario64_dimension] Initialized Super Mario 64 Dimension (zero-mixin Forge 1.20.1 edition)");
    }
}
