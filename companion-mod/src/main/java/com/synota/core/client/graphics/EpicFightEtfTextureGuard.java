package com.synota.core.client.graphics;

import com.mojang.blaze3d.platform.NativeImage;
import com.synota.core.SynotaCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.io.InputStream;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Prevents Entity Texture Features (ETF) from feeding CEM-remapped entity textures (such as
 * Reimagined's {@code 128x256} {@code optifine/random/entity/skeleton/skeleton2.png}) into Epic
 * Fight's patched entity renderers.
 *
 * <p>Epic Fight replaces vanilla mob renderers (skeletons, zombies, creepers, etc.) with custom
 * skinned OBJ meshes that use vanilla normalized UVs and bypass Entity Model Features (EMF)
 * {@code .jem} models. When a resource pack pairs a custom {@code .jem} model with an expanded-canvas
 * ETF random texture, ETF still swaps the texture on Epic Fight's mesh, causing the mob to sample
 * mostly-transparent regions and appear garbled or nearly invisible.
 *
 * <p>While inside {@code RenderEngine.renderEntityArmatureModel}, any ETF variant whose PNG
 * dimensions do not match the base entity texture's dimensions is rejected so the mob cleanly
 * falls back to its vanilla-UV texture, while vanilla-compatible ETF variants (e.g. Reimagined's
 * 64x64 zombies and 64x32 creepers) and non-Epic-Fight EMF mobs (cows, foxes, boats, etc.) remain
 * completely unaffected.
 */
@EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
public final class EpicFightEtfTextureGuard {
    private static final long UNKNOWN_DIM = -1L;
    private static final ThreadLocal<Integer> PATCHED_RENDER_DEPTH = ThreadLocal.withInitial(() -> 0);
    private static final ConcurrentHashMap<ResourceLocation, Long> DIMENSION_CACHE = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<ResourceLocation, Boolean> LOGGED_REJECTIONS = new ConcurrentHashMap<>();

    private EpicFightEtfTextureGuard() {}

    @EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
    public static final class ModBusEvents {
        private ModBusEvents() {}

        @SubscribeEvent
        public static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((ResourceManagerReloadListener) rm -> clearCaches());
        }
    }

    @SubscribeEvent
    public static void onRenderFramePre(RenderFrameEvent.Pre event) {
        if (PATCHED_RENDER_DEPTH.get() != 0) {
            PATCHED_RENDER_DEPTH.set(0);
        }
    }

    public static void clearCaches() {
        DIMENSION_CACHE.clear();
        LOGGED_REJECTIONS.clear();
    }

    public static void enterPatchedRender() {
        PATCHED_RENDER_DEPTH.set(PATCHED_RENDER_DEPTH.get() + 1);
    }

    public static void exitPatchedRender() {
        int next = PATCHED_RENDER_DEPTH.get() - 1;
        PATCHED_RENDER_DEPTH.set(Math.max(0, next));
    }

    public static boolean isInPatchedRender() {
        return PATCHED_RENDER_DEPTH.get() > 0;
    }

    /**
     * Returns {@code true} if {@code variant} has different texture dimensions from {@code original}
     * and would therefore mis-map onto Epic Fight's vanilla-UV skinned mesh.
     */
    public static boolean isIncompatibleVariant(ResourceLocation original, ResourceLocation variant) {
        if (original == null || variant == null || original.equals(variant)) {
            return false;
        }
        long origPacked = getTextureDimensionsPacked(original);
        long varPacked = getTextureDimensionsPacked(variant);
        if (origPacked == UNKNOWN_DIM || varPacked == UNKNOWN_DIM) {
            return false;
        }
        if (origPacked != varPacked) {
            if (LOGGED_REJECTIONS.putIfAbsent(variant, Boolean.TRUE) == null) {
                SynotaCore.LOGGER.info(
                        "[Synota] Rejected incompatible CEM/ETF texture variant {} ({}x{}) for Epic Fight entity texture {} ({}x{}).",
                        variant, unpackWidth(varPacked), unpackHeight(varPacked),
                        original, unpackWidth(origPacked), unpackHeight(origPacked)
                );
            }
            return true;
        }
        return false;
    }

    private static long getTextureDimensionsPacked(ResourceLocation loc) {
        Long cached = DIMENSION_CACHE.get(loc);
        if (cached != null) {
            return cached;
        }
        long measured = measureTextureDimensions(loc);
        // Only cache known dimensions (or static missing resources); dynamic textures may populate later
        if (measured != UNKNOWN_DIM || !loc.getPath().contains("etf")) {
            DIMENSION_CACHE.put(loc, measured);
        }
        return measured;
    }

    private static long measureTextureDimensions(ResourceLocation loc) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) {
            return UNKNOWN_DIM;
        }
        ResourceManager rm = mc.getResourceManager();
        if (rm != null) {
            long fromRes = readPngDimensionsFromResource(rm, loc);
            if (fromRes != UNKNOWN_DIM) {
                return fromRes;
            }
        }
        // Fallback for ETF dynamically patched textures registered in TextureManager
        try {
            AbstractTexture tex = mc.getTextureManager().getTexture(loc, null);
            if (tex instanceof DynamicTexture dyn) {
                NativeImage img = dyn.getPixels();
                if (img != null && img.getWidth() > 0 && img.getHeight() > 0) {
                    return packDimensions(img.getWidth(), img.getHeight());
                }
            }
        } catch (Throwable ignored) {
        }
        return UNKNOWN_DIM;
    }

    private static long readPngDimensionsFromResource(ResourceManager rm, ResourceLocation loc) {
        Optional<Resource> opt = rm.getResource(loc);
        if (opt.isEmpty()) {
            return UNKNOWN_DIM;
        }
        try (InputStream in = opt.get().open()) {
            byte[] header = in.readNBytes(24);
            return parsePngHeaderDimensions(header);
        } catch (Throwable ignored) {
            return UNKNOWN_DIM;
        }
    }

    /**
     * Parses width and height from the first 24 bytes of a PNG file (signature + IHDR chunk).
     * Package-private for unit testing.
     */
    public static long parsePngHeaderDimensions(byte[] header) {
        if (header == null || header.length < 24) {
            return UNKNOWN_DIM;
        }
        // PNG magic: 89 50 4E 47 0D 0A 1A 0A, IHDR type at bytes 12..15
        if ((header[0] & 0xFF) != 0x89 || header[1] != 'P' || header[2] != 'N' || header[3] != 'G'
                || header[12] != 'I' || header[13] != 'H' || header[14] != 'D' || header[15] != 'R') {
            return UNKNOWN_DIM;
        }
        int width = ((header[16] & 0xFF) << 24)
                | ((header[17] & 0xFF) << 16)
                | ((header[18] & 0xFF) << 8)
                | (header[19] & 0xFF);
        int height = ((header[20] & 0xFF) << 24)
                | ((header[21] & 0xFF) << 16)
                | ((header[22] & 0xFF) << 8)
                | (header[23] & 0xFF);
        if (width <= 0 || height <= 0) {
            return UNKNOWN_DIM;
        }
        return packDimensions(width, height);
    }

    public static long packDimensions(int width, int height) {
        return (((long) width) << 32) | (height & 0xFFFFFFFFL);
    }

    public static int unpackWidth(long packed) {
        return (int) (packed >>> 32);
    }

    public static int unpackHeight(long packed) {
        return (int) packed;
    }
}
