package com.synota.core.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.synota.core.SynotaCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.stream.Stream;

/**
 * Coordinates the rare FNaF-style boot/title-screen stare easter egg.
 *
 * <p>Drop {@code .png}/{@code .jpg} images and optional {@code .ogg}/{@code .wav} audio clips into
 * {@code config/synota/rare_screens/}. When reaching the {@link TitleScreen} after launch (or
 * returning from a world/server disconnect), rolls a configurable 1-in-N chance (default 1/100)
 * to briefly display a random staring screen + scary audio before handing off to the real
 * {@link TitleScreen}.
 *
 * <p>Press {@code Ctrl + Shift + F9} on the Title Screen at any time to preview it immediately.
 */
public final class RareTitleScareManager {
    public static final String CONFIG_SUBDIR = "synota/rare_screens";
    public static final String CONFIG_FILENAME = "config.json";
    public static final int DEFAULT_ONE_IN_CHANCE = 100;
    public static final double DEFAULT_DURATION_SECONDS = 10.0;
    public static final double DEFAULT_AUDIO_DELAY_SECONDS = 1.05;
    public static final float DEFAULT_VOLUME = 0.9f;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public record ScareConfig(
            boolean enabled,
            int oneInChance,
            double durationSeconds,
            double audioDelaySeconds,
            float volume,
            boolean creepyStaticEffect,
            boolean triggerOnReturnToTitle
    ) {
        public static final ScareConfig DEFAULT = new ScareConfig(
                true,
                DEFAULT_ONE_IN_CHANCE,
                DEFAULT_DURATION_SECONDS,
                DEFAULT_AUDIO_DELAY_SECONDS,
                DEFAULT_VOLUME,
                true,
                true
        );

        public long durationMillis() {
            double clamped = Math.max(1.0, Math.min(30.0, durationSeconds));
            return Math.round(clamped * 1000.0);
        }

        public long audioDelayMillis() {
            double maxDelay = Math.max(0.0, durationSeconds - 0.5);
            double clamped = Math.max(0.0, Math.min(maxDelay, audioDelaySeconds));
            return Math.round(clamped * 1000.0);
        }
    }

    private final Random random = new Random();
    private boolean bootScareEvaluated = false;
    private boolean sawLoadingOverlay = false;
    private boolean pendingReturnToTitleRoll = false;
    private boolean bypassNextTitleOpen = false;

    public static Path getScareDirectory() {
        return FMLPaths.CONFIGDIR.get().resolve("synota").resolve("rare_screens");
    }

    public static ScareConfig loadConfig(Path dir) {
        Path cfgPath = dir.resolve(CONFIG_FILENAME);
        if (!Files.isRegularFile(cfgPath)) {
            return ScareConfig.DEFAULT;
        }
        try {
            String raw = Files.readString(cfgPath, StandardCharsets.UTF_8);
            JsonObject obj = JsonParser.parseString(raw).getAsJsonObject();
            boolean enabled = !obj.has("enabled") || obj.get("enabled").getAsBoolean();
            int oneIn = obj.has("one_in_chance") ? Math.max(1, obj.get("one_in_chance").getAsInt()) : DEFAULT_ONE_IN_CHANCE;
            double duration = obj.has("duration_seconds")
                    ? Math.max(1.0, Math.min(30.0, obj.get("duration_seconds").getAsDouble()))
                    : DEFAULT_DURATION_SECONDS;
            double audioDelay = obj.has("audio_delay_seconds")
                    ? Math.max(0.0, Math.min(15.0, obj.get("audio_delay_seconds").getAsDouble()))
                    : DEFAULT_AUDIO_DELAY_SECONDS;
            float vol = obj.has("volume")
                    ? (float) Math.max(0.0, Math.min(2.0, obj.get("volume").getAsDouble()))
                    : DEFAULT_VOLUME;
            boolean staticFx = !obj.has("creepy_static_effect") || obj.get("creepy_static_effect").getAsBoolean();
            boolean onReturn = !obj.has("trigger_on_return_to_title") || obj.get("trigger_on_return_to_title").getAsBoolean();
            return new ScareConfig(enabled, oneIn, duration, audioDelay, vol, staticFx, onReturn);
        } catch (Exception ex) {
            SynotaCore.LOGGER.warn("[Synota RareScare] Could not parse {}: {}", cfgPath, ex.getMessage());
            return ScareConfig.DEFAULT;
        }
    }

    public static List<Path> discoverImages(Path dir) {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        List<Path> found = new ArrayList<>();
        try (Stream<Path> stream = Files.list(dir)) {
            stream.filter(Files::isRegularFile).forEach(p -> {
                String name = p.getFileName().toString();
                if (name.startsWith(".") || name.startsWith("_")) {
                    return;
                }
                String lower = name.toLowerCase(Locale.ROOT);
                if (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
                    found.add(p);
                }
            });
        } catch (IOException ex) {
            SynotaCore.LOGGER.warn("[Synota RareScare] Failed listing images in {}: {}", dir, ex.getMessage());
        }
        found.sort(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)));
        return found;
    }

    public static List<Path> discoverAudioFiles(Path dir) {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        List<Path> found = new ArrayList<>();
        try (Stream<Path> stream = Files.list(dir)) {
            stream.filter(Files::isRegularFile).forEach(p -> {
                String name = p.getFileName().toString();
                if (name.startsWith(".") || name.startsWith("_")) {
                    return;
                }
                String lower = name.toLowerCase(Locale.ROOT);
                if (lower.endsWith(".ogg") || lower.endsWith(".wav")) {
                    found.add(p);
                }
            });
        } catch (IOException ex) {
            SynotaCore.LOGGER.warn("[Synota RareScare] Failed listing audio in {}: {}", dir, ex.getMessage());
        }
        found.sort(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)));
        return found;
    }

    /**
     * Prefers an audio clip matching the chosen image's stem (e.g. {@code bonnie.png} -> {@code bonnie.ogg}),
     * otherwise selects randomly among any {@code .ogg}/{@code .wav} clips in the folder.
     */
    public static Path selectAudioForImage(Path dir, Path imagePath, Random rng) {
        List<Path> audioFiles = discoverAudioFiles(dir);
        if (audioFiles.isEmpty()) {
            return null;
        }
        String imgStem = stripExtension(imagePath.getFileName().toString()).toLowerCase(Locale.ROOT);
        for (Path audio : audioFiles) {
            String audioStem = stripExtension(audio.getFileName().toString()).toLowerCase(Locale.ROOT);
            if (audioStem.equals(imgStem)) {
                return audio;
            }
        }
        return audioFiles.get(rng.nextInt(audioFiles.size()));
    }

    public static boolean shouldRollForReturnTransition(Screen currentScreen, boolean wasInWorld) {
        if (currentScreen instanceof RareTitleScareScreen) {
            return false;
        }
        if (wasInWorld) {
            return true;
        }
        return currentScreen instanceof DisconnectedScreen
                || currentScreen instanceof GenericMessageScreen
                || currentScreen instanceof ProgressScreen
                || currentScreen instanceof ReceivingLevelScreen;
    }

    public static boolean rollTrigger(int oneInChance, Random rng) {
        int safeN = Math.max(1, oneInChance);
        return rng.nextInt(safeN) == 0;
    }

    private static String stripExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(0, dot) : filename;
    }

    public void allowNextTitleScreenWithoutRoll() {
        this.bypassNextTitleOpen = true;
    }

    @SubscribeEvent
    public void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) {
            return;
        }
        if (mc.level != null) {
            this.pendingReturnToTitleRoll = true;
        }
        if (mc.getOverlay() != null) {
            this.sawLoadingOverlay = true;
            return;
        }

        // Initial launch completion: trigger the exact tick LoadingOverlay finishes onto TitleScreen
        if (!this.bootScareEvaluated && mc.screen instanceof TitleScreen titleScreen) {
            this.bootScareEvaluated = true;
            // Signal early-window Log4j2 GLFW pump to detach cleanly now that TitleScreen is live
            System.setProperty("synota.earlyLoading.complete", "true");
            if (this.sawLoadingOverlay) {
                tryTriggerScare(mc, titleScreen, false);
            }
        }
    }

    @SubscribeEvent
    public void onScreenOpening(ScreenEvent.Opening event) {
        if (!(event.getNewScreen() instanceof TitleScreen titleScreen)) {
            return;
        }
        if (this.bypassNextTitleOpen) {
            this.bypassNextTitleOpen = false;
            this.pendingReturnToTitleRoll = false;
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getOverlay() != null) {
            // Initial launch is handled cleanly by onClientTick once LoadingOverlay disappears
            return;
        }
        if (!this.bootScareEvaluated) {
            this.bootScareEvaluated = true;
            System.setProperty("synota.earlyLoading.complete", "true");
            RareTitleScareScreen scare = buildScareScreen(titleScreen, false);
            if (scare != null) {
                event.setNewScreen(scare);
            }
            return;
        }

        boolean wasInWorld = this.pendingReturnToTitleRoll;
        this.pendingReturnToTitleRoll = false;
        if (!shouldRollForReturnTransition(event.getCurrentScreen(), wasInWorld)) {
            return;
        }

        Path dir = getScareDirectory();
        ScareConfig cfg = loadConfig(dir);
        if (!cfg.triggerOnReturnToTitle()) {
            return;
        }
        RareTitleScareScreen scare = buildScareScreen(titleScreen, false);
        if (scare != null) {
            event.setNewScreen(scare);
        }
    }

    @SubscribeEvent
    public void onTitleKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        if (!(event.getScreen() instanceof TitleScreen titleScreen)) {
            return;
        }
        if (event.getKeyCode() == GLFW.GLFW_KEY_F9 && Screen.hasControlDown() && Screen.hasShiftDown()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && tryTriggerScare(mc, titleScreen, true)) {
                event.setCanceled(true);
            }
        }
    }

    private boolean tryTriggerScare(Minecraft mc, TitleScreen titleScreen, boolean forcePreview) {
        RareTitleScareScreen scare = buildScareScreen(titleScreen, forcePreview);
        if (scare == null) {
            return false;
        }
        mc.setScreen(scare);
        return true;
    }

    private RareTitleScareScreen buildScareScreen(TitleScreen targetTitleScreen, boolean forcePreview) {
        Path dir = getScareDirectory();
        ScareConfig cfg = loadConfig(dir);
        if (!forcePreview && !cfg.enabled()) {
            return null;
        }
        List<Path> images = discoverImages(dir);
        if (images.isEmpty()) {
            if (forcePreview) {
                SynotaCore.LOGGER.info("[Synota RareScare] Preview pressed, but no .png/.jpg images found in {}", dir);
            }
            return null;
        }
        if (!forcePreview && !rollTrigger(cfg.oneInChance(), this.random)) {
            return null;
        }
        Path chosenImage = images.get(this.random.nextInt(images.size()));
        Path chosenAudio = selectAudioForImage(dir, chosenImage, this.random);
        SynotaCore.LOGGER.info("[Synota RareScare] Triggering rare title scare '{}' (audio={}, force={}).",
                chosenImage.getFileName(),
                chosenAudio != null ? chosenAudio.getFileName() : "none",
                forcePreview);
        return new RareTitleScareScreen(this, targetTitleScreen, chosenImage, chosenAudio, cfg);
    }

    public static String defaultConfigJson() {
        JsonObject obj = new JsonObject();
        obj.addProperty("enabled", DEFAULT_ONE_IN_CHANCE > 0);
        obj.addProperty("one_in_chance", DEFAULT_ONE_IN_CHANCE);
        obj.addProperty("duration_seconds", DEFAULT_DURATION_SECONDS);
        obj.addProperty("audio_delay_seconds", DEFAULT_AUDIO_DELAY_SECONDS);
        obj.addProperty("volume", DEFAULT_VOLUME);
        obj.addProperty("creepy_static_effect", true);
        obj.addProperty("trigger_on_return_to_title", true);
        return GSON.toJson(obj) + "\n";
    }
}
