package com.synota.core.client;

import com.synota.early.SynotaEarlyWindowBootstrapper;
import com.synota.early.SynotaEarlyWindowProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RareTitleScareAndKeepAliveTest {

    @Test
    void rareScareDiscoversImagesAndPrefersMatchingAudioStem(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("README.txt"), "ignore me", StandardCharsets.UTF_8);
        Files.writeString(dir.resolve(".DS_Store"), "ignore me", StandardCharsets.UTF_8);
        Files.writeString(dir.resolve("config.json"), RareTitleScareManager.defaultConfigJson(), StandardCharsets.UTF_8);
        Files.write(dir.resolve("bonnie.png"), new byte[]{1, 2, 3});
        Files.write(dir.resolve("foxy.jpg"), new byte[]{4, 5, 6});
        Files.write(dir.resolve("springtrap.jpeg"), new byte[]{7, 8, 9});
        Files.write(dir.resolve("scare.ogg"), new byte[]{10, 11});
        Files.write(dir.resolve("bonnie.wav"), new byte[]{12, 13});

        RareTitleScareManager.ScareConfig cfg = RareTitleScareManager.loadConfig(dir);
        assertTrue(cfg.enabled());
        assertEquals(100, cfg.oneInChance());
        assertEquals(10_000L, cfg.durationMillis());
        assertEquals(1_050L, cfg.audioDelayMillis());
        assertTrue(cfg.creepyStaticEffect());
        assertTrue(cfg.triggerOnReturnToTitle());

        List<Path> images = RareTitleScareManager.discoverImages(dir);
        assertEquals(3, images.size());
        assertEquals("bonnie.png", images.get(0).getFileName().toString());
        assertEquals("foxy.jpg", images.get(1).getFileName().toString());
        assertEquals("springtrap.jpeg", images.get(2).getFileName().toString());

        // Matching stem (bonnie.png -> bonnie.wav) wins over generic scare.ogg
        Path bonnieAudio = RareTitleScareManager.selectAudioForImage(dir, dir.resolve("bonnie.png"), new Random(42));
        assertNotNull(bonnieAudio);
        assertEquals("bonnie.wav", bonnieAudio.getFileName().toString());

        // Non-matching stem falls back to available audio clips
        Path foxyAudio = RareTitleScareManager.selectAudioForImage(dir, dir.resolve("foxy.jpg"), new Random(42));
        assertNotNull(foxyAudio);
    }

    @Test
    void rareScareStaysDormantWhenFolderEmptyAndHonorsOdds(@TempDir Path dir) {
        assertTrue(RareTitleScareManager.discoverImages(dir).isEmpty());
        assertNull(RareTitleScareManager.selectAudioForImage(dir, dir.resolve("bonnie.png"), new Random(1)));

        // oneInChance = 1 always triggers; oneInChance = 100 triggers roughly ~1% across 10,000 rolls
        Random rng = new Random(12345L);
        assertTrue(RareTitleScareManager.rollTrigger(1, rng));
        int hits = 0;
        for (int i = 0; i < 10_000; i++) {
            if (RareTitleScareManager.rollTrigger(100, rng)) {
                hits++;
            }
        }
        assertTrue(hits >= 60 && hits <= 150, "Expected ~100 hits out of 10,000 rolls, got " + hits);

        // Return-to-title helper never re-rolls on normal menu returns unless coming from world
        assertFalse(RareTitleScareManager.shouldRollForReturnTransition(null, false));
        assertTrue(RareTitleScareManager.shouldRollForReturnTransition(null, true));
    }

    @Test
    void earlyKeepAliveProviderAndBootstrapperExposeExpectedNames() {
        SynotaEarlyWindowProvider provider = new SynotaEarlyWindowProvider();
        SynotaEarlyWindowBootstrapper bootstrapper = new SynotaEarlyWindowBootstrapper();
        assertEquals("synota_drippy_window", provider.name());
        assertEquals("synota_early_window_bootstrap", bootstrapper.name());
    }
}
