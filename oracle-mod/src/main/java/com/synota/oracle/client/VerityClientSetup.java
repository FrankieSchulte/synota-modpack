package com.synota.oracle.client;

import com.synota.oracle.SynotaOracle;
import com.synota.oracle.registry.VerityRegistry;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Registers Verity's shader-safe 3D sphere entity renderer on the client mod event bus.
 */
@EventBusSubscriber(modid = SynotaOracle.MOD_ID, value = Dist.CLIENT)
public final class VerityClientSetup {
    private VerityClientSetup() {}

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(VerityRegistry.VERITY_ENTITY.get(), VeritySphereRenderer::new);
    }
}
