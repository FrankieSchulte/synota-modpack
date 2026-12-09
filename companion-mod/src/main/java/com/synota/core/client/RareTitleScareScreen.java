package com.synota.core.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.synota.core.SynotaCore;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;

import javax.imageio.ImageIO;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.SourceDataLine;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Fullscreen FNaF-style rare boot stare screen that displays a random animatronic image from
 * {@code config/synota/rare_screens/} with optional eerie static/micro-twitch and {@code .ogg}/{@code .wav}
 * audio for a few seconds before cutting straight to the real {@link TitleScreen}.
 */
public final class RareTitleScareScreen extends Screen {
    private static final ResourceLocation SCARE_TEXTURE_ID =
            ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "dynamic/rare_title_scare");

    private final RareTitleScareManager manager;
    private final TitleScreen targetTitleScreen;
    private final Path imagePath;
    private final Path audioPath;
    private final RareTitleScareManager.ScareConfig config;
    private final Random fxRng = new Random();
    private final AtomicBoolean stopAudioFlag = new AtomicBoolean(false);

    private DynamicTexture dynamicTexture;
    private int imageWidth = 0;
    private int imageHeight = 0;
    private long openedAtMs = 0L;
    private boolean finished = false;
    private Thread audioThread;

    public RareTitleScareScreen(
            RareTitleScareManager manager,
            TitleScreen targetTitleScreen,
            Path imagePath,
            Path audioPath,
            RareTitleScareManager.ScareConfig config
    ) {
        super(Component.empty());
        this.manager = manager;
        this.targetTitleScreen = targetTitleScreen;
        this.imagePath = imagePath;
        this.audioPath = audioPath;
        this.config = config;
    }

    @Override
    protected void init() {
        super.init();
        if (this.openedAtMs == 0L) {
            this.openedAtMs = Util.getMillis();
            if (!loadTexture()) {
                finishToTitleScreen();
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc != null) {
                try {
                    mc.getMusicManager().stopPlaying();
                } catch (Throwable ignored) {
                }
            }
            if (this.audioPath != null) {
                startAudioThread(this.audioPath);
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.openedAtMs > 0L && (Util.getMillis() - this.openedAtMs) >= this.config.durationMillis()) {
            finishToTitleScreen();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long elapsed = this.openedAtMs > 0L ? (Util.getMillis() - this.openedAtMs) : 0L;
        if (elapsed >= this.config.durationMillis()) {
            finishToTitleScreen();
            return;
        }

        // Pure pitch-black fullscreen backdrop
        graphics.fill(0, 0, this.width, this.height, 0xFF000000);

        if (this.dynamicTexture != null && this.imageWidth > 0 && this.imageHeight > 0) {
            // Aspect-fit onto pitch-black canvas so faces are never cropped on wider or narrower windows
            double scaleX = this.width / (double) this.imageWidth;
            double scaleY = this.height / (double) this.imageHeight;
            double scale = Math.min(scaleX, scaleY);
            int drawW = Math.max(1, (int) Math.round(this.imageWidth * scale));
            int drawH = Math.max(1, (int) Math.round(this.imageHeight * scale));
            int drawX = (this.width - drawW) / 2;
            int drawY = (this.height - drawH) / 2;

            boolean twitchFrame = false;
            boolean blackoutPulse = false;
            if (this.config.creepyStaticEffect()) {
                // Occasional split-second FNaF-style micro-twitch / frame slip
                long slice = elapsed / 55L;
                this.fxRng.setSeed(slice * 0x9E3779B97F4A7C15L ^ 0x517CC1B727220A95L);
                twitchFrame = this.fxRng.nextInt(14) == 0;
                blackoutPulse = this.fxRng.nextInt(38) == 0;
                if (twitchFrame) {
                    drawX += this.fxRng.nextInt(11) - 5;
                    drawY += this.fxRng.nextInt(5) - 2;
                }
            }

            if (!blackoutPulse) {
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                graphics.blit(
                        SCARE_TEXTURE_ID,
                        drawX, drawY,
                        drawW, drawH,
                        0.0f, 0.0f,
                        this.imageWidth, this.imageHeight,
                        this.imageWidth, this.imageHeight
                );
                RenderSystem.disableBlend();
            }

            if (this.config.creepyStaticEffect()) {
                renderFnafStaticOverlay(graphics, elapsed, twitchFrame);
            }
        }
    }

    private void renderFnafStaticOverlay(GuiGraphics graphics, long elapsed, boolean twitchFrame) {
        // Subtle CRT scanlines
        for (int y = 0; y < this.height; y += 3) {
            graphics.fill(0, y, this.width, y + 1, 0x24000000);
        }

        // Occasional horizontal VHS static tear bars
        this.fxRng.setSeed((elapsed / 40L) * 31337L);
        int barCount = twitchFrame ? 6 : 2;
        for (int i = 0; i < barCount; i++) {
            int y = this.fxRng.nextInt(Math.max(1, this.height));
            int h = 1 + this.fxRng.nextInt(twitchFrame ? 8 : 3);
            int alpha = twitchFrame ? (0x28 + this.fxRng.nextInt(0x38)) : (0x10 + this.fxRng.nextInt(0x18));
            int shade = 0xB8 + this.fxRng.nextInt(0x48);
            int argb = (alpha << 24) | (shade << 16) | (shade << 8) | shade;
            graphics.fill(0, y, this.width, Math.min(this.height, y + h), argb);
        }

        // Subtle dark border vignette bands so the staring eyes pop in the center
        int borderH = Math.max(16, this.height / 10);
        graphics.fillGradient(0, 0, this.width, borderH, 0xAA000000, 0x00000000);
        graphics.fillGradient(0, this.height - borderH, this.width, this.height, 0x00000000, 0xAA000000);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        // Unskippable for the first 1.0s so accidental presses don't miss the scare
        return this.openedAtMs > 0L && (Util.getMillis() - this.openedAtMs) >= 1_000L;
    }

    @Override
    public void onClose() {
        finishToTitleScreen();
    }

    @Override
    public void removed() {
        super.removed();
        stopAudio();
        releaseTexture();
    }

    private void finishToTitleScreen() {
        if (this.finished) {
            return;
        }
        this.finished = true;
        stopAudio();
        releaseTexture();
        this.manager.allowNextTitleScreenWithoutRoll();
        Minecraft mc = Minecraft.getInstance();
        if (mc != null) {
            mc.setScreen(this.targetTitleScreen);
        }
    }

    private boolean loadTexture() {
        try {
            NativeImage nativeImage = readImageToNativeImage(this.imagePath);
            if (nativeImage == null) {
                return false;
            }
            this.imageWidth = nativeImage.getWidth();
            this.imageHeight = nativeImage.getHeight();
            this.dynamicTexture = new DynamicTexture(nativeImage);
            Minecraft.getInstance().getTextureManager().register(SCARE_TEXTURE_ID, this.dynamicTexture);
            return true;
        } catch (Exception ex) {
            SynotaCore.LOGGER.warn("[Synota RareScare] Failed to load scare image {}: {}", this.imagePath, ex.getMessage());
            return false;
        }
    }

    private void releaseTexture() {
        DynamicTexture tex = this.dynamicTexture;
        this.dynamicTexture = null;
        if (tex != null) {
            try {
                Minecraft mc = Minecraft.getInstance();
                if (mc != null) {
                    mc.getTextureManager().release(SCARE_TEXTURE_ID);
                }
            } catch (Throwable ignored) {
            }
            try {
                tex.close();
            } catch (Throwable ignored) {
            }
        }
    }

    /**
     * Reads {@code .png} via {@link NativeImage} directly and seamlessly converts {@code .jpg}/{@code .jpeg}
     * (or non-standard PNGs) via {@link ImageIO} into ABGR {@link NativeImage} pixels.
     */
    static NativeImage readImageToNativeImage(Path path) throws IOException {
        String lower = path.getFileName().toString().toLowerCase(Locale.ROOT);
        if (lower.endsWith(".png")) {
            try (InputStream in = Files.newInputStream(path)) {
                return NativeImage.read(in);
            } catch (IOException ignored) {
                // Fall through to ImageIO for unusual PNG color profiles
            }
        }
        BufferedImage buffered = ImageIO.read(path.toFile());
        if (buffered == null) {
            return null;
        }
        int w = buffered.getWidth();
        int h = buffered.getHeight();
        NativeImage img = new NativeImage(NativeImage.Format.RGBA, w, h, false);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = buffered.getRGB(x, y);
                int a = (argb >>> 24) & 0xFF;
                int r = (argb >>> 16) & 0xFF;
                int g = (argb >>> 8) & 0xFF;
                int b = argb & 0xFF;
                // NativeImage.setPixelRGBA packs ABGR in little-endian memory order
                int abgr = (a << 24) | (b << 16) | (g << 8) | r;
                img.setPixelRGBA(x, y, abgr);
            }
        }
        return img;
    }

    private void startAudioThread(Path clipPath) {
        this.stopAudioFlag.set(false);
        Thread worker = new Thread(() -> playAudioBlocking(clipPath), "synota-rare-scare-audio");
        worker.setDaemon(true);
        this.audioThread = worker;
        worker.start();
    }

    private void stopAudio() {
        this.stopAudioFlag.set(true);
        Thread t = this.audioThread;
        this.audioThread = null;
        if (t != null) {
            t.interrupt();
        }
    }

    private void playAudioBlocking(Path clipPath) {
        SourceDataLine line = null;
        try {
            long startAtMs = this.openedAtMs + this.config.audioDelayMillis();
            DecodedPcm decoded = decodeAudioFile(clipPath);
            if (decoded == null || decoded.pcmBytes.length == 0) {
                return;
            }
            // Wait cleanly until the configured start delay elapses (decoded in parallel so start timing is exact)
            while (!this.stopAudioFlag.get() && !Thread.currentThread().isInterrupted()) {
                long remaining = startAtMs - Util.getMillis();
                if (remaining <= 0L) {
                    break;
                }
                Thread.sleep(Math.min(25L, remaining));
            }
            if (this.stopAudioFlag.get() || Thread.currentThread().isInterrupted()) {
                return;
            }
            DataLine.Info info = new DataLine.Info(SourceDataLine.class, decoded.format);
            if (!AudioSystem.isLineSupported(info)) {
                SynotaCore.LOGGER.warn("[Synota RareScare] Audio format unsupported by output device: {}", decoded.format);
                return;
            }
            line = (SourceDataLine) AudioSystem.getLine(info);
            line.open(decoded.format);
            line.start();

            float gain = computeEffectiveGain();
            byte[] scaled = applyGainPcm16Le(decoded.pcmBytes, gain);
            int chunkBytes = Math.max(1024, (int) (decoded.format.getFrameRate() * decoded.format.getFrameSize() * 0.025));
            chunkBytes -= (chunkBytes % Math.max(1, decoded.format.getFrameSize()));
            if (chunkBytes <= 0) {
                chunkBytes = decoded.format.getFrameSize() * 256;
            }

            int pos = 0;
            while (pos < scaled.length && !this.stopAudioFlag.get() && !Thread.currentThread().isInterrupted()) {
                int len = Math.min(chunkBytes, scaled.length - pos);
                line.write(scaled, pos, len);
                pos += len;
            }
            if (!this.stopAudioFlag.get() && !Thread.currentThread().isInterrupted()) {
                line.drain();
            } else {
                line.flush();
            }
        } catch (Throwable ex) {
            if (!this.stopAudioFlag.get()) {
                SynotaCore.LOGGER.warn("[Synota RareScare] Audio playback failed for {}: {}", clipPath.getFileName(), ex.getMessage());
            }
        } finally {
            if (line != null) {
                try {
                    line.stop();
                    line.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private float computeEffectiveGain() {
        float base = this.config.volume();
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.options != null) {
                float master = mc.options.getSoundSourceVolume(SoundSource.MASTER);
                return Math.max(0.0f, Math.min(2.0f, master * base));
            }
        } catch (Throwable ignored) {
        }
        return Math.max(0.0f, Math.min(2.0f, base));
    }

    private static byte[] applyGainPcm16Le(byte[] pcm, float gain) {
        if (Math.abs(gain - 1.0f) < 0.01f) {
            return pcm;
        }
        byte[] out = new byte[pcm.length];
        for (int i = 0; i + 1 < pcm.length; i += 2) {
            short sample = (short) ((pcm[i] & 0xFF) | ((pcm[i + 1] & 0xFF) << 8));
            int scaled = Math.round(sample * gain);
            if (scaled > 32767) {
                scaled = 32767;
            } else if (scaled < -32768) {
                scaled = -32768;
            }
            out[i] = (byte) (scaled & 0xFF);
            out[i + 1] = (byte) ((scaled >>> 8) & 0xFF);
        }
        return out;
    }

    private record DecodedPcm(AudioFormat format, byte[] pcmBytes) {}

    private static DecodedPcm decodeAudioFile(Path path) throws Exception {
        String lower = path.getFileName().toString().toLowerCase(Locale.ROOT);
        if (lower.endsWith(".ogg")) {
            try (InputStream raw = new BufferedInputStream(Files.newInputStream(path));
                 JOrbisAudioStream ogg = new JOrbisAudioStream(raw)) {
                AudioFormat fmt = ogg.getFormat();
                ByteBuffer buf = ogg.readAll();
                byte[] bytes = new byte[buf.remaining()];
                buf.get(bytes);
                return new DecodedPcm(fmt, bytes);
            }
        }
        if (lower.endsWith(".wav")) {
            try (InputStream raw = new BufferedInputStream(Files.newInputStream(path));
                 AudioInputStream baseIn = AudioSystem.getAudioInputStream(raw)) {
                AudioFormat srcFmt = baseIn.getFormat();
                AudioFormat pcmFmt = new AudioFormat(
                        AudioFormat.Encoding.PCM_SIGNED,
                        srcFmt.getSampleRate(),
                        16,
                        srcFmt.getChannels(),
                        srcFmt.getChannels() * 2,
                        srcFmt.getSampleRate(),
                        false
                );
                try (AudioInputStream pcmIn = AudioSystem.getAudioInputStream(pcmFmt, baseIn)) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] tmp = new byte[8192];
                    int read;
                    while ((read = pcmIn.read(tmp)) != -1) {
                        out.write(tmp, 0, read);
                    }
                    return new DecodedPcm(pcmFmt, out.toByteArray());
                }
            }
        }
        return null;
    }
}
