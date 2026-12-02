package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Switches Eternal Starlight's {@code algaleaves} and {@code marimold_block} from
 * {@code translucent} to {@code cutout_mipped} / {@code cutout} so Oculus + Bliss Shaders
 * render them cleanly underwater (in {@code gbuffers_terrain}) instead of sorting them
 * behind the translucent water plane ({@code gbuffers_water}).
 */
public final class EternalStarlightRenderLayerFix {
    private EternalStarlightRenderLayerFix() {}

    @SuppressWarnings("deprecation")
    public static void apply() {
        if (!ModList.get().isLoaded("eternal_starlight")) return;
        int patched = 0;
        Block algaleaves = ForgeRegistries.BLOCKS.getValue(
                ResourceLocation.fromNamespaceAndPath("eternal_starlight", "algaleaves"));
        if (algaleaves != null) {
            ItemBlockRenderTypes.setRenderLayer(algaleaves, RenderType.cutoutMipped());
            patched++;
        }
        Block marimoldBlock = ForgeRegistries.BLOCKS.getValue(
                ResourceLocation.fromNamespaceAndPath("eternal_starlight", "marimold_block"));
        if (marimoldBlock != null) {
            ItemBlockRenderTypes.setRenderLayer(marimoldBlock, RenderType.cutout());
            patched++;
        }
        if (patched > 0) {
            SynotaCore.LOGGER.info("[Synota] Applied underwater cutout render-layer fix for {} Eternal Starlight block(s).", patched);
        }
    }
}
