package com.synota.core.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.IOException;
import java.io.InputStream;

/**
 * Replaces Minecraft's hardcoded MOJANG STUDIOS loading overlay logo with
 * Synota's custom SYNOTA STUDIOS logo across all loading screens (initial
 * modpack startup, F3+T reloads, resource pack reloads, etc.).
 *
 * Vanilla's {@code LoadingOverlay$LogoTexture.getTextureImage} reads directly
 * from {@code Minecraft.getInstance().getVanillaPackResources()}, bypassing
 * resource packs completely. Intercepting it here and reading the pre-packed
 * 512x512 stacked PNG straight from the synota_core mod JAR guarantees the
 * custom logo is always available even before resource packs finish loading.
 */
@Mixin(targets = "net.minecraft.client.gui.screens.LoadingOverlay$LogoTexture")
public abstract class SynotaLoadingLogoMixin extends SimpleTexture {

    private static final Logger SYNOTA_LOGO_LOGGER = LoggerFactory.getLogger("synota_core");
    private static final String SYNOTA_LOGO_RESOURCE =
            "/assets/synota_core/textures/gui/synota_studios_logo.png";

    protected SynotaLoadingLogoMixin(ResourceLocation location) {
        super(location);
    }

    @Inject(method = "getTextureImage", at = @At("HEAD"), cancellable = true)
    private void synota$loadCustomStudiosLogo(
            ResourceManager resourceManager,
            CallbackInfoReturnable<SimpleTexture.TextureImage> cir) {
        try (InputStream stream = SynotaLoadingLogoMixin.class.getResourceAsStream(SYNOTA_LOGO_RESOURCE)) {
            if (stream != null) {
                NativeImage image = NativeImage.read(stream);
                cir.setReturnValue(new SimpleTexture.TextureImage(new TextureMetadataSection(true, true), image));
            } else {
                SYNOTA_LOGO_LOGGER.warn("Synota loading logo resource missing: {}", SYNOTA_LOGO_RESOURCE);
            }
        } catch (IOException e) {
            SYNOTA_LOGO_LOGGER.error("Failed to load Synota loading logo, falling back to vanilla", e);
        }
    }
}
