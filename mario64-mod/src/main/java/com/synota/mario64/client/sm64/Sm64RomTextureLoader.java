package com.synota.mario64.client.sm64;

import com.google.gson.JsonArray;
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
 * level/actor texture, the 64x64 Bob-omb Painting, the 248x248 sunny SM64 water_skybox panorama,
 * the segment2 HUD glyphs & icons, the 8-wedge Power Meter, and the 4-frame spinning Coins are all
 * extracted directly at runtime from each player's local mods/baserom.us.z64!
 */
public final class Sm64RomTextureLoader {
    private static final String US_ROM_SHA1 = "9bef1128717f958171a4afac3ed78ee2bb4e86ce";
    private static final ResourceLocation ROM_MANIFEST_ID =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "sm64/rom_manifest.json");

    private static boolean romSearchAttempted = false;
    private static byte[] romBytes = null;
    private static JsonObject manifestJson = null;
    private static boolean manifestLoaded = false;

    private static final Map<Integer, byte[]> MIO0_CACHE = new HashMap<>();
    private static final Map<String, ResourceLocation> TEXTURE_CACHE = new HashMap<>();
    private static final Map<String, ResourceLocation> HUD_CACHE = new HashMap<>();
    private static final Map<String, ResourceLocation> MENU_FONT_CACHE = new HashMap<>();
    private static final Map<String, ResourceLocation> SKYBOX_CACHE = new HashMap<>();
    private static final Map<String, ResourceLocation> PAINTING_CACHE = new HashMap<>();

    private static ResourceLocation whiteTexture = null;
    private static ResourceLocation peachLetterLeft = null;
    private static ResourceLocation peachLetterRight = null;
    private static ResourceLocation peachSignature = null;
    private static boolean peachLetterAttempted = false;
    private static final ResourceLocation[] COIN_FRAMES = new ResourceLocation[4];
    private static boolean coinFramesAttempted = false;
    private static final String[] PARTICLE_NAMES = {
            "sparkle", "walk_smoke", "stomp_smoke", "explosion", "flame", "water_splash", "water_bubble"
    };
    private static final ResourceLocation[][] PARTICLE_FRAMES = new ResourceLocation[PARTICLE_NAMES.length][];
    private static boolean particlesAttempted = false;
    private static ResourceLocation powerMeterLeft = null;
    private static ResourceLocation powerMeterRight = null;
    private static final ResourceLocation[] POWER_METER_SEGS = new ResourceLocation[8];
    private static boolean powerMeterAttempted = false;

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

    private static JsonObject getManifest() {
        if (manifestLoaded) {
            return manifestJson;
        }
        manifestLoaded = true;
        try (InputStream stream = openModResource(ROM_MANIFEST_ID, "/assets/mario64_dimension/sm64/rom_manifest.json")) {
            if (stream != null) {
                try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                    manifestJson = JsonParser.parseReader(reader).getAsJsonObject();
                }
            }
        } catch (Exception ex) {
            Mario64Mod.LOGGER.warn("[mario64_dimension] Could not read rom_manifest.json: {}", ex.getMessage());
        }
        return manifestJson;
    }

    private static Path locateRomFile() {
        try {
            Class<?> envCls = Class.forName("com.dylanpdx.retro64.SM64EnvManager");
            Method getRom = envCls.getMethod("getROMFile");
            Object res = getRom.invoke(null);
            if (res instanceof File f && f.isFile()) {
                return f.toPath();
            }
        } catch (Throwable ignored) {
        }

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

        DynamicTexture dyn = new WrappedDynamicTexture(image, toGlWrap(desc.wrapS()), toGlWrap(desc.wrapT()), true);
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "sm64_rom_tex_" + (nextTexId++));
        Minecraft.getInstance().getTextureManager().register(id, dyn);
        TEXTURE_CACHE.put(key, id);
        return id;
    }

    /** Decodes & stitches ANY of the 14 authentic 1996 Castle Paintings from local ROM (e.g. "bob", "wf", "jrb", "ccm", ...). */
    public static ResourceLocation getPaintingTexture(String paintingKey) {
        if (paintingKey == null || paintingKey.isEmpty()) {
            return null;
        }
        if (PAINTING_CACHE.containsKey(paintingKey)) {
            return PAINTING_CACHE.get(paintingKey);
        }
        ensureRomLoaded();
        JsonObject root = getManifest();
        if (romBytes == null || root == null) {
            return null;
        }
        try {
            JsonObject topObj = null;
            JsonObject botObj = null;
            JsonObject singleObj = null;
            if (root.has("paintings") && root.getAsJsonObject("paintings").has(paintingKey)) {
                JsonObject p = root.getAsJsonObject("paintings").getAsJsonObject(paintingKey);
                if (p.has("top") && p.has("bottom")) {
                    topObj = p.getAsJsonObject("top");
                    botObj = p.getAsJsonObject("bottom");
                } else if (p.has("single")) {
                    singleObj = p.getAsJsonObject("single");
                }
            } else if ("bob".equals(paintingKey)) {
                topObj = root.getAsJsonObject("bob_painting_top");
                botObj = root.getAsJsonObject("bob_painting_bottom");
            }

            NativeImage finalImg = null;
            if (topObj != null && botObj != null) {
                NativeImage topImg = decodeFromManifestEntry(topObj);
                NativeImage botImg = decodeFromManifestEntry(botObj);
                if (topImg != null && botImg != null) {
                    int w = topImg.getWidth();
                    int h = topImg.getHeight() + botImg.getHeight();
                    finalImg = new NativeImage(NativeImage.Format.RGBA, w, h, false);
                    for (int y = 0; y < topImg.getHeight(); y++) {
                        for (int x = 0; x < w; x++) {
                            finalImg.setPixelRGBA(x, y, topImg.getPixelRGBA(x, y));
                        }
                    }
                    for (int y = 0; y < botImg.getHeight(); y++) {
                        for (int x = 0; x < w; x++) {
                            finalImg.setPixelRGBA(x, topImg.getHeight() + y, botImg.getPixelRGBA(x, y));
                        }
                    }
                }
                if (topImg != null) topImg.close();
                if (botImg != null) botImg.close();
            } else if (singleObj != null) {
                finalImg = decodeFromManifestEntry(singleObj);
            }

            if (finalImg == null) {
                PAINTING_CACHE.put(paintingKey, null);
                return null;
            }
            DynamicTexture dyn = new WrappedDynamicTexture(finalImg, GL12.GL_CLAMP_TO_EDGE, GL12.GL_CLAMP_TO_EDGE, true);
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "sm64_rom_painting_" + paintingKey);
            Minecraft.getInstance().getTextureManager().register(id, dyn);
            PAINTING_CACHE.put(paintingKey, id);
            return id;
        } catch (Exception ex) {
            Mario64Mod.LOGGER.warn("[mario64_dimension] Could not decode ROM painting '{}': {}", paintingKey, ex.getMessage());
            PAINTING_CACHE.put(paintingKey, null);
            return null;
        }
    }

    /** Backwards-compatible alias for the Course 1 Bob-omb Battlefield painting. */
    public static ResourceLocation getBobombPaintingTexture() {
        return getPaintingTexture("bob");
    }

    /**
     * Extracts & stitches ANY of the 10 authentic 1996 248x248 N64 skyboxes straight from baserom.us.z64
     * using each MIO0 block's exact 80-entry (8x10) segment-0x0A tile pointer table (handles both standard
     * 64-tile skyboxes AND deduplicated skyboxes like bbh, clouds & bitfs cleanly!).
     */
    public static ResourceLocation getSkyboxTexture(String skyboxId) {
        if (skyboxId == null || skyboxId.isEmpty()) {
            return null;
        }
        if (SKYBOX_CACHE.containsKey(skyboxId)) {
            return SKYBOX_CACHE.get(skyboxId);
        }
        ensureRomLoaded();
        JsonObject root = getManifest();
        if (romBytes == null || root == null) {
            return null;
        }
        try {
            JsonObject sky = null;
            if (root.has("skyboxes") && root.getAsJsonObject("skyboxes").has(skyboxId)) {
                sky = root.getAsJsonObject("skyboxes").getAsJsonObject(skyboxId);
            } else if ("water".equals(skyboxId) && root.has("skybox_water")) {
                sky = root.getAsJsonObject("skybox_water");
            }
            if (sky == null) {
                SKYBOX_CACHE.put(skyboxId, null);
                return null;
            }
            int mio0Off = sky.get("mio0_off").getAsInt();
            byte[] dec = decompressMio0(mio0Off);
            if (dec == null || dec.length < 320 + 2048) {
                SKYBOX_CACHE.put(skyboxId, null);
                return null;
            }

            // Read exact 80-entry (8 rows x 10 cols) segment-0x0A pointer table at the last 320 bytes of the MIO0 block!
            int ptrTableBase = dec.length - 320;
            final int cols = 8;
            final int rows = 8;
            final int step = 31;
            NativeImage pano = new NativeImage(NativeImage.Format.RGBA, cols * step, rows * step, false);
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    int ptr = readBE32(dec, ptrTableBase + (r * 10 + c) * 4);
                    int tileOff = ptr & 0x00FFFFFF;
                    if (tileOff < 0 || tileOff + 32 * 32 * 2 > dec.length) {
                        continue;
                    }
                    for (int ty = 0; ty < step; ty++) {
                        for (int tx = 0; tx < step; tx++) {
                            int idx = tileOff + (ty * 32 + tx) * 2;
                            int p = ((dec[idx] & 0xFF) << 8) | (dec[idx + 1] & 0xFF);
                            int cr = expand5((p >> 11) & 0x1F);
                            int cg = expand5((p >> 6) & 0x1F);
                            int cb = expand5((p >> 1) & 0x1F);
                            pano.setPixelRGBA(c * step + tx, r * step + ty, FastColor.ABGR32.color(255, cb, cg, cr));
                        }
                    }
                }
            }
            DynamicTexture dyn = new WrappedDynamicTexture(pano, GL11.GL_REPEAT, GL12.GL_CLAMP_TO_EDGE, true);
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "sm64_rom_skybox_" + skyboxId);
            Minecraft.getInstance().getTextureManager().register(id, dyn);
            SKYBOX_CACHE.put(skyboxId, id);
            Mario64Mod.LOGGER.info("[mario64_dimension] Decoded authentic 1996 248x248 SM64 {}_skybox from local ROM!", skyboxId);
            return id;
        } catch (Exception ex) {
            Mario64Mod.LOGGER.warn("[mario64_dimension] Could not decode SM64 skybox '{}': {}", skyboxId, ex.getMessage());
            SKYBOX_CACHE.put(skyboxId, null);
            return null;
        }
    }

    public static ResourceLocation getWaterSkyboxTexture() {
        return getSkyboxTexture("water");
    }

    /** Returns one of the 4 authentic 1996 32x32 IA16 spinning Coin animation frames from baserom.us.z64. */
    public static ResourceLocation getCoinFrameTexture(int frameIndex) {
        if (!coinFramesAttempted) {
            coinFramesAttempted = true;
            ensureRomLoaded();
            JsonObject root = getManifest();
            if (romBytes != null && root != null && root.has("coin_frames")) {
                JsonArray arr = root.getAsJsonArray("coin_frames");
                for (int i = 0; i < Math.min(4, arr.size()); i++) {
                    NativeImage img = decodeFromManifestEntry(arr.get(i).getAsJsonObject());
                    if (img != null) {
                        DynamicTexture dyn = new WrappedDynamicTexture(img, GL12.GL_CLAMP_TO_EDGE, GL12.GL_CLAMP_TO_EDGE, true);
                        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "sm64_rom_coin_" + i);
                        Minecraft.getInstance().getTextureManager().register(id, dyn);
                        COIN_FRAMES[i] = id;
                    }
                }
            }
        }
        return COIN_FRAMES[Math.floorMod(frameIndex, 4)];
    }

    /** Returns an authentic 1996 16x16 RGBA16 colorful SM64 HUD glyph (exact US offsets from hud_chars!). */
    public static ResourceLocation getHudSprite(String key) {
        if (HUD_CACHE.containsKey(key)) {
            return HUD_CACHE.get(key);
        }
        ensureRomLoaded();
        JsonObject root = getManifest();
        if (romBytes == null || root == null) {
            return null;
        }

        NativeImage img = null;
        if (root.has("hud_chars")) {
            JsonObject hc = root.getAsJsonObject("hud_chars");
            String lookup = (key.length() == 1) ? key.toUpperCase() : key;
            if (hc.has(lookup)) {
                img = decodeFromManifestEntry(hc.getAsJsonObject(lookup));
            }
        }
        if (img == null && root.has("hud_segment2")) {
            JsonObject hud = root.getAsJsonObject("hud_segment2");
            int mio0Off = hud.get("mio0_off").getAsInt();
            int innerOff = -1;
            if (key.length() == 1) {
                char ch = Character.toUpperCase(key.charAt(0));
                if (ch >= '0' && ch <= '9') {
                    innerOff = hud.get("digits_start").getAsInt() + (ch - '0') * 0x200;
                }
            } else if (hud.has(key)) {
                innerOff = hud.get(key).getAsInt();
            }
            if (innerOff >= 0) {
                byte[] dec = decompressMio0(mio0Off);
                if (dec != null) {
                    img = decodeN64Pixels(dec, innerOff, 16, 16, 0);
                }
            }
        }
        if (img == null) {
            HUD_CACHE.put(key, null);
            return null;
        }
        DynamicTexture dyn = new WrappedDynamicTexture(img, GL12.GL_CLAMP_TO_EDGE, GL12.GL_CLAMP_TO_EDGE, false);
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "sm64_rom_hud_" + (nextTexId++));
        Minecraft.getInstance().getTextureManager().register(id, dyn);
        HUD_CACHE.put(key, id);
        return id;
    }

    private static void ensureParticlesLoaded() {
        if (particlesAttempted) {
            return;
        }
        particlesAttempted = true;
        ensureRomLoaded();
        JsonObject root = getManifest();
        if (romBytes == null || root == null || !root.has("particles")) {
            return;
        }
        JsonObject parts = root.getAsJsonObject("particles");
        for (int t = 0; t < PARTICLE_NAMES.length; t++) {
            String key = PARTICLE_NAMES[t];
            if (!parts.has(key) || !parts.get(key).isJsonArray()) {
                continue;
            }
            JsonArray arr = parts.getAsJsonArray(key);
            ResourceLocation[] frames = new ResourceLocation[arr.size()];
            for (int f = 0; f < arr.size(); f++) {
                NativeImage img = decodeFromManifestEntry(arr.get(f).getAsJsonObject());
                if (img != null) {
                    DynamicTexture dyn = new WrappedDynamicTexture(img, GL12.GL_CLAMP_TO_EDGE, GL12.GL_CLAMP_TO_EDGE, true);
                    ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "sm64_rom_ptcl_" + key + "_" + f);
                    Minecraft.getInstance().getTextureManager().register(id, dyn);
                    frames[f] = id;
                }
            }
            PARTICLE_FRAMES[t] = frames;
        }
    }

    public static int getParticleFrameCount(int particleType) {
        ensureParticlesLoaded();
        if (particleType < 0 || particleType >= PARTICLE_FRAMES.length || PARTICLE_FRAMES[particleType] == null) {
            return 1;
        }
        return Math.max(1, PARTICLE_FRAMES[particleType].length);
    }

    public static ResourceLocation getParticleFrame(int particleType, int frameIndex) {
        ensureParticlesLoaded();
        if (particleType < 0 || particleType >= PARTICLE_FRAMES.length) {
            return null;
        }
        ResourceLocation[] frames = PARTICLE_FRAMES[particleType];
        if (frames == null || frames.length == 0) {
            return null;
        }
        return frames[Math.floorMod(frameIndex, frames.length)];
    }

    /** Returns an authentic 1996 8x16 IA4 US dialog/menu font glyph (0-9, A-Z, a-z, punctuation, star_filled, star_hollow). */
    public static ResourceLocation getMenuFontGlyph(String key) {
        if (MENU_FONT_CACHE.containsKey(key)) {
            return MENU_FONT_CACHE.get(key);
        }
        ensureRomLoaded();
        JsonObject root = getManifest();
        if (romBytes == null || root == null || !root.has("menu_font")) {
            return null;
        }
        JsonObject mf = root.getAsJsonObject("menu_font");
        if (!mf.has(key)) {
            MENU_FONT_CACHE.put(key, null);
            return null;
        }
        // Always enforce exact N64 8x16 IA4 glyph dimensions (64 bytes)!
        JsonObject entry = mf.getAsJsonObject(key);
        byte[] src = (entry.get("mio0_off").getAsInt() >= 0) ? decompressMio0(entry.get("mio0_off").getAsInt()) : romBytes;
        NativeImage img = (src != null) ? decodeN64Pixels(src, entry.get("inner_off").getAsInt(), 8, 16, entry.get("fmt_id").getAsInt()) : null;
        if (img == null) {
            MENU_FONT_CACHE.put(key, null);
            return null;
        }
        DynamicTexture dyn = new WrappedDynamicTexture(img, GL12.GL_CLAMP_TO_EDGE, GL12.GL_CLAMP_TO_EDGE, false);
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "sm64_rom_font_" + (nextTexId++));
        Minecraft.getInstance().getTextureManager().register(id, dyn);
        MENU_FONT_CACHE.put(key, id);
        return id;
    }

    private static void ensurePeachLetterLoaded() {
        if (peachLetterAttempted) {
            return;
        }
        peachLetterAttempted = true;
        ensureRomLoaded();
        JsonObject root = getManifest();
        if (romBytes == null || root == null || !root.has("peach_letter")) {
            return;
        }
        JsonObject pl = root.getAsJsonObject("peach_letter");
        if (pl.has("left") && pl.get("left").isJsonObject()) {
            NativeImage img = decodeFromManifestEntry(pl.getAsJsonObject("left"));
            if (img != null) {
                peachLetterLeft = ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "sm64_rom_peach_letter_l");
                Minecraft.getInstance().getTextureManager().register(peachLetterLeft,
                        new WrappedDynamicTexture(img, GL12.GL_CLAMP_TO_EDGE, GL12.GL_CLAMP_TO_EDGE, true));
            }
        }
        if (pl.has("right") && pl.get("right").isJsonObject()) {
            NativeImage img = decodeFromManifestEntry(pl.getAsJsonObject("right"));
            if (img != null) {
                peachLetterRight = ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "sm64_rom_peach_letter_r");
                Minecraft.getInstance().getTextureManager().register(peachLetterRight,
                        new WrappedDynamicTexture(img, GL12.GL_CLAMP_TO_EDGE, GL12.GL_CLAMP_TO_EDGE, true));
            }
        }
        if (pl.has("signature") && pl.get("signature").isJsonObject()) {
            NativeImage img = decodeFromManifestEntry(pl.getAsJsonObject("signature"));
            if (img != null) {
                peachSignature = ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "sm64_rom_peach_sig");
                Minecraft.getInstance().getTextureManager().register(peachSignature,
                        new WrappedDynamicTexture(img, GL12.GL_CLAMP_TO_EDGE, GL12.GL_CLAMP_TO_EDGE, false));
            }
        }
    }

    public static ResourceLocation getPeachLetterLeft() {
        ensurePeachLetterLoaded();
        return peachLetterLeft;
    }

    public static ResourceLocation getPeachLetterRight() {
        ensurePeachLetterLoaded();
        return peachLetterRight;
    }

    public static ResourceLocation getPeachSignature() {
        ensurePeachLetterLoaded();
        return peachSignature;
    }

    private static void ensurePowerMeterLoaded() {
        if (powerMeterAttempted) {
            return;
        }
        powerMeterAttempted = true;
        ensureRomLoaded();
        JsonObject root = getManifest();
        if (romBytes == null || root == null || !root.has("power_meter")) {
            return;
        }
        JsonObject pm = root.getAsJsonObject("power_meter");
        int mio0Off = pm.get("mio0_off").getAsInt();
        byte[] dec = decompressMio0(mio0Off);
        if (dec == null) {
            return;
        }
        NativeImage leftImg = decodeN64Pixels(dec, pm.get("left").getAsInt(), 32, 64, 0);
        if (leftImg != null) {
            powerMeterLeft = ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "sm64_rom_pm_left");
            Minecraft.getInstance().getTextureManager().register(powerMeterLeft,
                    new WrappedDynamicTexture(leftImg, GL12.GL_CLAMP_TO_EDGE, GL12.GL_CLAMP_TO_EDGE, true));
        }
        NativeImage rightImg = decodeN64Pixels(dec, pm.get("right").getAsInt(), 32, 64, 0);
        if (rightImg != null) {
            powerMeterRight = ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "sm64_rom_pm_right");
            Minecraft.getInstance().getTextureManager().register(powerMeterRight,
                    new WrappedDynamicTexture(rightImg, GL12.GL_CLAMP_TO_EDGE, GL12.GL_CLAMP_TO_EDGE, true));
        }
        JsonArray segs = pm.getAsJsonArray("segments");
        for (int i = 0; i < Math.min(8, segs.size()); i++) {
            NativeImage sImg = decodeN64Pixels(dec, segs.get(i).getAsInt(), 32, 32, 0);
            if (sImg != null) {
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "sm64_rom_pm_seg_" + (i + 1));
                Minecraft.getInstance().getTextureManager().register(id,
                        new WrappedDynamicTexture(sImg, GL12.GL_CLAMP_TO_EDGE, GL12.GL_CLAMP_TO_EDGE, true));
                POWER_METER_SEGS[i] = id;
            }
        }
    }

    public static ResourceLocation getPowerMeterLeft() {
        ensurePowerMeterLoaded();
        return powerMeterLeft;
    }

    public static ResourceLocation getPowerMeterRight() {
        ensurePowerMeterLoaded();
        return powerMeterRight;
    }

    /** Returns the 32x32 Power Meter wedge pie slice texture for wedges 1..8 (or null for 0). */
    public static ResourceLocation getPowerMeterSegment(int wedges) {
        ensurePowerMeterLoaded();
        if (wedges < 1 || wedges > 8) {
            return null;
        }
        return POWER_METER_SEGS[wedges - 1];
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

    private static NativeImage decodeN64Pixels(byte[] src, int off, int w, int h, int fmt) {
        if (w <= 0 || h <= 0 || off < 0) {
            return null;
        }
        int count = w * h;
        NativeImage img = new NativeImage(NativeImage.Format.RGBA, w, h, false);

        switch (fmt) {
            case 0 -> { // RGBA16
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
            case 1 -> { // IA16
                if (off + count * 2 > src.length) { img.close(); return null; }
                for (int i = 0; i < count; i++) {
                    int inten = src[off + i * 2] & 0xFF;
                    int a = src[off + i * 2 + 1] & 0xFF;
                    img.setPixelRGBA(i % w, i / w, FastColor.ABGR32.color(a, inten, inten, inten));
                }
            }
            case 2 -> { // IA8
                if (off + count > src.length) { img.close(); return null; }
                for (int i = 0; i < count; i++) {
                    int b = src[off + i] & 0xFF;
                    int inten = ((b >> 4) & 0x0F) * 17;
                    int a = (b & 0x0F) * 17;
                    img.setPixelRGBA(i % w, i / w, FastColor.ABGR32.color(a, inten, inten, inten));
                }
            }
            case 3 -> { // I8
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
            case 5 -> { // IA4
                if (off + (count + 1) / 2 > src.length) { img.close(); return null; }
                for (int i = 0; i < count; i++) {
                    int byt = src[off + (i >> 1)] & 0xFF;
                    int nib = (i & 1) == 0 ? (byt >> 4) : (byt & 0x0F);
                    int inten = (((nib >> 1) & 0x07) * 255) / 7;
                    int a = (nib & 1) != 0 ? 255 : 0;
                    img.setPixelRGBA(i % w, i / w, FastColor.ABGR32.color(a, inten, inten, inten));
                }
            }
            case 6 -> { // I4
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
