package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;

/**
 * Switches Eternal Starlight's {@code algaleaves} and {@code marimold_block} from
 * {@code translucent} to {@code cutout_mipped} / {@code cutout} so Iris + Bliss Shaders
 * render them cleanly underwater (in {@code gbuffers_terrain}) instead of sorting them
 * behind the translucent water plane ({@code gbuffers_water}).
 */
public final class EternalStarlightRenderLayerFix {
    private EternalStarlightRenderLayerFix() {}

    @SuppressWarnings("deprecation")
    public static void apply() {
        if (!ModList.get().isLoaded("eternal_starlight")) return;
        int patched = 0;
        Block algaleaves = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("eternal_starlight", "algaleaves"));
        if (algaleaves != Blocks.AIR) {
            ItemBlockRenderTypes.setRenderLayer(algaleaves, RenderType.cutoutMipped());
            patched++;
        }
        Block marimoldBlock = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("eternal_starlight", "marimold_block"));
        if (marimoldBlock != Blocks.AIR) {
            ItemBlockRenderTypes.setRenderLayer(marimoldBlock, RenderType.cutout());
            patched++;
        }
        if (patched > 0) {
            SynotaCore.LOGGER.info("[Synota] Applied underwater cutout render-layer fix for {} Eternal Starlight block(s).", patched);
        }
    }
}
