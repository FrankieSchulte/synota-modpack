package com.synota.oracle.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.synota.oracle.SynotaOracle;
import com.synota.oracle.registry.VerityRegistry;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

/**
 * Registers Verity's shader-safe 3D sphere entity renderer and Push-to-Talk keybind on the client mod event bus.
 */
@EventBusSubscriber(modid = SynotaOracle.MOD_ID, value = Dist.CLIENT)
public final class VerityClientSetup {
    public static final String KEY_CATEGORY = "key.categories.synota_oracle";
    public static final String KEY_TALK_TO_VERITY_ID = "key.synota_oracle.talk_to_verity";

    public static final KeyMapping TALK_TO_VERITY_KEY = new KeyMapping(
            KEY_TALK_TO_VERITY_ID,
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_RBRACKET,
            KEY_CATEGORY
    );

    private VerityClientSetup() {}

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(VerityRegistry.VERITY_ENTITY.get(), VeritySphereRenderer::new);
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(TALK_TO_VERITY_KEY);
    }
}
