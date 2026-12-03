package com.synota.oracle.compat.voicechat;

import com.synota.oracle.SynotaOracle;
import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * Optional Simple Voice Chat plugin for {@code synota_oracle}.
 *
 * <p>Discovered exclusively by Simple Voice Chat via {@link ForgeVoicechatPlugin}; NEVER referenced
 * directly by any other class in {@code synota_oracle}, so the mod loads and runs 100% cleanly if
 * Simple Voice Chat is absent. Delegates client-only hooks to {@link VerityVoicechatClientBridge}
 * behind a {@link FMLEnvironment#dist} check so dedicated servers never touch client classes.
 */
@ForgeVoicechatPlugin
public final class VerityVoicechatPlugin implements VoicechatPlugin {
    @Override
    public String getPluginId() {
        return SynotaOracle.MOD_ID;
    }

    @Override
    public void initialize(VoicechatApi api) {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            VerityVoicechatClientBridge.onInitialize();
        }
        SynotaOracle.LOGGER.info("[Verity] Hooked into Simple Voice Chat API for Push-to-Talk voice queries.");
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            VerityVoicechatClientBridge.registerClientEvents(registration);
        }
    }
}
