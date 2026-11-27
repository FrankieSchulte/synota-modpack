package com.synota.mario64.client.sm64;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.synota.mario64.Mario64Mod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.FastColor;
import net.minecraftforge.fml.loading.FMLPaths;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Pure-Java runtime Super Mario 64 US ROM (baserom.us.z64) MIO0 decompressor & N64 texture decoder!
 * Zero copyrighted texture bytes are bundled inside mario64_dimension.jar — every authentic 1996 N64
 * texture (Peach's Castle, Grand Lobby marble, Bob-omb Battlefield, actors, and the 64x64 Bob-omb Painting)
 * is decoded directly at runtime from the player's local mods/baserom.us.z64 (or Retro64's ROM path).
 * Falls back gracefully to clean average-color textures if no local ROM is present.
 */
public final class Sm64RomTextureLoader {
    private static final String US_ROM_SHA1 = "9bef1128717f958171a4afac3ed78ee2bb4e86ce";
    private static final ResourceLocation ROM_MANIFEST_ID =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "sm64/rom_manifest.json");

    private static boolean romSearchAttempted = false;
    private static byte[] romBytes = null;
    private static final Map<Integer, byte[]> MIO0_CACHE = new HashMap<>();
    private static final Map<String, ResourceLocation> TEXTURE_CACHE = new HashMap<>();

    private static ResourceLocation whiteTexture = null;
    private static ResourceLocation bobombPaintingTexture = null;
    private static boolean bobombPaintingAttempted = false;
    private static int nextTexId = 1;

    private Sm64RomTextureLoader() {}

    public static boolean isRomLoaded() {
        ensureRomLoaded();
        return romBytes != null;
    }

    public static void ensureRomLoaded() {
        if (romSearchAttempted) {
            return;
        }
        romSearchAttempted = true;
        Path romPath = locateRomFile();
        if (romPath == null) {
            Mario64Mod.LOGGER.warn("[mario64_dimension] No local baserom.us.z64 found in mods/ — using fallback N64 vertex colors. "
                    + "Place your legally owned SM64 US ROM at mods/baserom.us.z64 for authentic 1996 N64 textures!");
            return;
        }
        try {
            byte[] data = Files.readAllBytes(romPath);
            if (data.length >= 0x400000) {
                romBytes = data;
                Mario64Mod.LOGGER.info("[mario64_dimension] Loaded local SM64 ROM ({} bytes) from {} for runtime N64 texture extraction!",
                        data.length, romPath.getFileName());
            }
        } catch (Exception ex) {
            Mario64Mod.LOGGER.error("[mario64_dimension] Failed to read SM64 ROM at {}: {}", romPath, ex.getMessage());
        }
    }

    private static Path locateRomFile() {
        // 1. Ask Retro64's SM64EnvManager.getROMFile() if Retro64 is installed!
        try {
            Class<?> envCls = Class.forName("com.dylanpdx.retro64.SM64EnvManager");
            Method getRom = envCls.getMethod("getROMFile");
            Object res = getRom.invoke(null);
            if (res instanceof File f && f.isFile()) {
                return f.toPath();
            }
        } catch (Throwable ignored) {
        }

        // 2. Standard paths inside game dir & mods/
        Path gameDir = FMLPaths.GAMEDIR.get();
        Path modsDir = gameDir.resolve("mods");
        Path[] candidates = new Path[]{
                modsDir.resolve("baserom.us.z64"),
                modsDir.resolve("sm64.us.z64"),
                gameDir.resolve("baserom.us.z64"),
                gameDir.resolve("sm64.us.z64")
        };
        for (Path p : candidates) {
            if (Files.isRegularFile(p)) {
                return p;
            }
        }

        // 3. Scan mods/ for any 8 MiB .z64 matching the official US ROM SHA-1
        if (Files.isDirectory(modsDir)) {
            try (DirectoryStream<Path> ds = Files.newDirectoryStream(modsDir, "*.z64")) {
                for (Path p : ds) {
                    if (Files.size(p) == 8_388_608L && US_ROM_SHA1.equals(sha1Hex(p))) {
                        return p;
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private static String sha1Hex(Path path) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] digest = md.digest(Files.readAllBytes(path));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b & 0xFF));
            }
            return sb.toString();
        } catch (Exception ex) {
            return "";
        }
    }

    /** Returns a shared 1x1 pure-white texture for untextured vertex-colored N64 meshes. */
    public static ResourceLocation getWhiteTexture() {
        if (whiteTexture == null) {
            NativeImage img = new NativeImage(NativeImage.Format.RGBA, 1, 1, false);
            img.setPixelRGBA(0, 0, FastColor.ABGR32.color(255, 255, 255, 255));
            DynamicTexture dyn = new WrappedDynamicTexture(img, GL11.GL_REPEAT, GL11.GL_REPEAT, false);
            whiteTexture = ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "sm64_rom_white");
            Minecraft.getInstance().getTextureManager().register(whiteTexture, dyn);
        }
        return whiteTexture;
    }

    /** Decodes (or retrieves from cache) an N64 texture descriptor straight from local baserom.us.z64. */
    public static ResourceLocation getTexture(Sm64BinaryMesh.TexDesc desc) {
        String key = desc.mio0Off() + ":" + desc.innerOff() + ":" + desc.width() + "x" + desc.height()
                + ":" + desc.fmt() + ":" + desc.wrapS() + ":" + desc.wrapT();
        ResourceLocation cached = TEXTURE_CACHE.get(key);
        if (cached != null) {
            return cached;
        }

        ensureRomLoaded();
        NativeImage image = null;
        if (romBytes != null) {
            try {
                byte[] source = (desc.mio0Off() >= 0) ? decompressMio0(desc.mio0Off()) : romBytes;
                if (source != null) {
                    image = decodeN64Pixels(source, desc.innerOff(), desc.width(), desc.height(), desc.fmt());
                }
            } catch (Exception ex) {
                Mario64Mod.LOGGER.warn("[mario64_dimension] Failed to decode N64 texture {}: {}", key, ex.getMessage());
            }
        }

        if (image == null) {
            image = new NativeImage(NativeImage.Format.RGBA, 2, 2, false);
            int abgr = FastColor.ABGR32.color(desc.fbA(), desc.fbB(), desc.fbG(), desc.fbR());
            for (int y = 0; y < 2; y++) {
                for (int x = 0; x < 2; x++) {
                    image.setPixelRGBA(x, y, abgr);
                }
            }
        }

        int glWrapS = toGlWrap(desc.wrapS());
        int glWrapT = toGlWrap(desc.wrapT());
        DynamicTexture dyn = new WrappedDynamicTexture(image, glWrapS, glWrapT, true);
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "sm64_rom_tex_" + (nextTexId++));
        Minecraft.getInstance().getTextureManager().register(id, dyn);
        TEXTURE_CACHE.put(key, id);
        return id;
    }

    /**
     * Decodes & stitches the authentic 1996 64x64 Bob-omb Battlefield painting from rom_manifest.json
     * (top 64x32 + bottom 64x32). Returns null if no local ROM is present so PaintingPortalRenderer
     * cleanly falls back to its bundled stylized texture.
     */
    public static ResourceLocation getBobombPaintingTexture() {
        if (bobombPaintingAttempted) {
            return bobombPaintingTexture;
        }
        bobombPaintingAttempted = true;
        ensureRomLoaded();
        if (romBytes == null) {
            return null;
        }

        try {
            InputStream stream = openModResource(ROM_MANIFEST_ID, "/assets/mario64_dimension/sm64/rom_manifest.json");
            if (stream == null) {
                return null;
            }
            JsonObject root;
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                root = JsonParser.parseReader(reader).getAsJsonObject();
            }
            JsonObject topObj = root.getAsJsonObject("bob_painting_top");
            JsonObject botObj = root.getAsJsonObject("bob_painting_bottom");
            if (topObj == null || botObj == null) {
                return null;
            }

            NativeImage topImg = decodeFromManifestEntry(topObj);
            NativeImage botImg = decodeFromManifestEntry(botObj);
            if (topImg == null || botImg == null) {
                if (topImg != null) topImg.close();
                if (botImg != null) botImg.close();
                return null;
            }

            int w = topImg.getWidth();
            int h = topImg.getHeight() + botImg.getHeight();
            NativeImage stitched = new NativeImage(NativeImage.Format.RGBA, w, h, false);
            for (int y = 0; y < topImg.getHeight(); y++) {
                for (int x = 0; x < w; x++) {
                    stitched.setPixelRGBA(x, y, topImg.getPixelRGBA(x, y));
                }
            }
            for (int y = 0; y < botImg.getHeight(); y++) {
                for (int x = 0; x < w; x++) {
                    stitched.setPixelRGBA(x, topImg.getHeight() + y, botImg.getPixelRGBA(x, y));
                }
            }
            topImg.close();
            botImg.close();

            DynamicTexture dyn = new WrappedDynamicTexture(stitched, GL12.GL_CLAMP_TO_EDGE, GL12.GL_CLAMP_TO_EDGE, true);
            bobombPaintingTexture = ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "sm64_rom_bob_painting");
            Minecraft.getInstance().getTextureManager().register(bobombPaintingTexture, dyn);
            Mario64Mod.LOGGER.info("[mario64_dimension] Decoded authentic 1996 64x64 Bob-omb Battlefield painting from local ROM!");
            return bobombPaintingTexture;
        } catch (Exception ex) {
            Mario64Mod.LOGGER.warn("[mario64_dimension] Could not decode ROM Bob-omb painting: {}", ex.getMessage());
            return null;
        }
    }

    private static NativeImage decodeFromManifestEntry(JsonObject obj) {
        int mio0Off = obj.get("mio0_off").getAsInt();
        int innerOff = obj.get("inner_off").getAsInt();
        int w = obj.get("w").getAsInt();
        int h = obj.get("h").getAsInt();
        int fmt = obj.get("fmt_id").getAsInt();
        byte[] src = (mio0Off >= 0) ? decompressMio0(mio0Off) : romBytes;
        if (src == null) {
            return null;
        }
        return decodeN64Pixels(src, innerOff, w, h, fmt);
    }

    static InputStream openModResource(ResourceLocation id, String classpathFallback) {
        try {
            Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(id);
            if (res.isPresent()) {
                return res.get().open();
            }
        } catch (Exception ignored) {
        }
        return Sm64RomTextureLoader.class.getResourceAsStream(classpathFallback);
    }

    /**
     * Pure-Java N64 MIO0 LZSS decompressor (standard SM64 segment format).
     * Results are cached per MIO0 ROM offset so each segment decompresses only once.
     */
    private static byte[] decompressMio0(int offset) {
        byte[] cached = MIO0_CACHE.get(offset);
        if (cached != null) {
            return cached;
        }
        if (romBytes == null || offset < 0 || offset + 16 > romBytes.length) {
            return null;
        }
        if (romBytes[offset] != 'M' || romBytes[offset + 1] != 'I'
                || romBytes[offset + 2] != 'O' || romBytes[offset + 3] != '0') {
            return null;
        }

        int uncompLen = readBE32(romBytes, offset + 4);
        int compOff = readBE32(romBytes, offset + 8);
        int uncompOff = readBE32(romBytes, offset + 12);
        if (uncompLen <= 0 || uncompLen > 4 * 1024 * 1024) {
            return null;
        }

        byte[] out = new byte[uncompLen];
        int outPos = 0;
        int layoutPos = offset + 16;
        int compPos = offset + compOff;
        int rawPos = offset + uncompOff;
        int bitsLeft = 0;
        int curBits = 0;

        while (outPos < uncompLen) {
            if (bitsLeft == 0) {
                curBits = readBE32(romBytes, layoutPos);
                layoutPos += 4;
                bitsLeft = 32;
            }
            if ((curBits & 0x80000000) != 0) {
                out[outPos++] = romBytes[rawPos++];
            } else {
                int b0 = romBytes[compPos++] & 0xFF;
                int b1 = romBytes[compPos++] & 0xFF;
                int len = ((b0 >> 4) & 0x0F) + 3;
                int dist = (((b0 & 0x0F) << 8) | b1) + 1;
                for (int i = 0; i < len && outPos < uncompLen; i++) {
                    out[outPos] = out[outPos - dist];
                    outPos++;
                }
            }
            curBits <<= 1;
            bitsLeft--;
        }

        MIO0_CACHE.put(offset, out);
        return out;
    }

    private static int readBE32(byte[] data, int off) {
        return ((data[off] & 0xFF) << 24)
                | ((data[off + 1] & 0xFF) << 16)
                | ((data[off + 2] & 0xFF) << 8)
                | (data[off + 3] & 0xFF);
    }

    /**
     * Decodes raw N64 texture bytes (RGBA16, IA16, IA8, I8, RGBA32, IA4, I4) into a Minecraft NativeImage.
     */
    private static NativeImage decodeN64Pixels(byte[] src, int off, int w, int h, int fmt) {
        if (w <= 0 || h <= 0 || off < 0) {
            return null;
        }
        int count = w * h;
        NativeImage img = new NativeImage(NativeImage.Format.RGBA, w, h, false);

        switch (fmt) {
            case 0 -> { // RGBA16 (5-5-5-1, big-endian)
                if (off + count * 2 > src.length) { img.close(); return null; }
                for (int i = 0; i < count; i++) {
                    int p = ((src[off + i * 2] & 0xFF) << 8) | (src[off + i * 2 + 1] & 0xFF);
                    int r = expand5((p >> 11) & 0x1F);
                    int g = expand5((p >> 6) & 0x1F);
                    int b = expand5((p >> 1) & 0x1F);
                    int a = (p & 1) != 0 ? 255 : 0;
                    img.setPixelRGBA(i % w, i / w, FastColor.ABGR32.color(a, b, g, r));
                }
            }
            case 1 -> { // IA16 (8-bit intensity, 8-bit alpha)
                if (off + count * 2 > src.length) { img.close(); return null; }
                for (int i = 0; i < count; i++) {
                    int inten = src[off + i * 2] & 0xFF;
                    int a = src[off + i * 2 + 1] & 0xFF;
                    img.setPixelRGBA(i % w, i / w, FastColor.ABGR32.color(a, inten, inten, inten));
                }
            }
            case 2 -> { // IA8 (4-bit intensity, 4-bit alpha)
                if (off + count > src.length) { img.close(); return null; }
                for (int i = 0; i < count; i++) {
                    int b = src[off + i] & 0xFF;
                    int inten = ((b >> 4) & 0x0F) * 17;
                    int a = (b & 0x0F) * 17;
                    img.setPixelRGBA(i % w, i / w, FastColor.ABGR32.color(a, inten, inten, inten));
                }
            }
            case 3 -> { // I8 (8-bit grayscale, opaque)
                if (off + count > src.length) { img.close(); return null; }
                for (int i = 0; i < count; i++) {
                    int inten = src[off + i] & 0xFF;
                    img.setPixelRGBA(i % w, i / w, FastColor.ABGR32.color(255, inten, inten, inten));
                }
            }
            case 4 -> { // RGBA32
                if (off + count * 4 > src.length) { img.close(); return null; }
                for (int i = 0; i < count; i++) {
                    int r = src[off + i * 4] & 0xFF;
                    int g = src[off + i * 4 + 1] & 0xFF;
                    int b = src[off + i * 4 + 2] & 0xFF;
                    int a = src[off + i * 4 + 3] & 0xFF;
                    img.setPixelRGBA(i % w, i / w, FastColor.ABGR32.color(a, b, g, r));
                }
            }
            case 5 -> { // IA4 (3-bit intensity, 1-bit alpha, 2 pixels per byte)
                if (off + (count + 1) / 2 > src.length) { img.close(); return null; }
                for (int i = 0; i < count; i++) {
                    int byt = src[off + (i >> 1)] & 0xFF;
                    int nib = (i & 1) == 0 ? (byt >> 4) : (byt & 0x0F);
                    int inten = (((nib >> 1) & 0x07) * 255) / 7;
                    int a = (nib & 1) != 0 ? 255 : 0;
                    img.setPixelRGBA(i % w, i / w, FastColor.ABGR32.color(a, inten, inten, inten));
                }
            }
            case 6 -> { // I4 (4-bit grayscale, 2 pixels per byte)
                if (off + (count + 1) / 2 > src.length) { img.close(); return null; }
                for (int i = 0; i < count; i++) {
                    int byt = src[off + (i >> 1)] & 0xFF;
                    int nib = (i & 1) == 0 ? (byt >> 4) : (byt & 0x0F);
                    int inten = nib * 17;
                    img.setPixelRGBA(i % w, i / w, FastColor.ABGR32.color(255, inten, inten, inten));
                }
            }
            default -> {
                img.close();
                return null;
            }
        }
        return img;
    }

    private static int expand5(int v) {
        return (v << 3) | (v >> 2);
    }

    private static int toGlWrap(int wrapMode) {
        return switch (wrapMode) {
            case 1 -> GL14.GL_MIRRORED_REPEAT;
            case 2 -> GL12.GL_CLAMP_TO_EDGE;
            default -> GL11.GL_REPEAT;
        };
    }

    /**
     * DynamicTexture subclass that applies authentic N64 texture wrap modes (REPEAT / MIRROR / CLAMP)
     * and crisp N64 bilinear filtering upon OpenGL upload!
     */
    private static final class WrappedDynamicTexture extends DynamicTexture {
        private final int glWrapS;
        private final int glWrapT;
        private final boolean linearFilter;

        WrappedDynamicTexture(NativeImage pixels, int glWrapS, int glWrapT, boolean linearFilter) {
            super(pixels);
            this.glWrapS = glWrapS;
            this.glWrapT = glWrapT;
            this.linearFilter = linearFilter;
            applyGlParams();
        }

        @Override
        public void upload() {
            super.upload();
            applyGlParams();
        }

        private void applyGlParams() {
            this.bind();
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, glWrapS);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, glWrapT);
            int filter = linearFilter ? GL11.GL_LINEAR : GL11.GL_NEAREST;
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
        }
    }
}
