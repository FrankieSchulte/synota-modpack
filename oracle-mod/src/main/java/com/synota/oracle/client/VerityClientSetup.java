package com.synota.oracle.client;

import com.synota.oracle.SynotaOracle;
import com.synota.oracle.registry.VerityRegistry;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Registers Verity's shader-safe 3D sphere entity renderer on the client mod event bus.
 */
@Mod.EventBusSubscriber(modid = SynotaOracle.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class VerityClientSetup {
    private VerityClientSetup() {}

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(VerityRegistry.VERITY_ENTITY.get(), VeritySphereRenderer::new);
    }
}
