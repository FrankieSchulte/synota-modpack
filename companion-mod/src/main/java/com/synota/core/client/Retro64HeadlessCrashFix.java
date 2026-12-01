package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.File;
import java.io.FileInputStream;
import java.lang.reflect.Field;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * Prevents Retro64 1.2.4 from crashing Forge 1.20.1 clients with java.awt.HeadlessException
 * on the Title Screen when mods/baserom.us.z64 is not installed.
 *
 * <p>Retro64's clientEvents.onScreenShown() calls SM64EnvManager.getROMFile(), which attempts to
 * open a Swing JDialog when no valid US SM64 ROM is found. Because Minecraft initializes AWT in
 * headless mode during boot, System.setProperty("java.awt.headless", "false") cannot override the
 * cached headless state and new JDialog() throws HeadlessException.
 *
 * <p>If a valid SM64 US ROM (SHA-1 9bef1128717f958171a4afac3ed78ee2bb4e86ce) IS present, this
 * guard does nothing and Retro64 initializes full native libsm64 normally. If absent, it marks
 * clientEvents.initScreenDone = true so players without a ROM can boot and join multiplayer
 * cleanly with the retro64:mcharpacket network channel intact.
 */
public final class Retro64HeadlessCrashFix {
    private static final String SM64_US_ROM_SHA1 = "9bef1128717f958171a4afac3ed78ee2bb4e86ce";

    private Retro64HeadlessCrashFix() {
    }

    public static void apply() {
        if (!ModList.get().isLoaded("retro64")) {
            return;
        }
        try {
            if (hasValidRom()) {
                SynotaCore.LOGGER.info("[Synota] Valid SM64 US ROM detected; leaving Retro64 native initialization enabled.");
                return;
            }
            Class<?> clientEventsCls = Class.forName("com.dylanpdx.retro64.events.clientEvents");
            Field initDoneField = clientEventsCls.getDeclaredField("initScreenDone");
            initDoneField.setAccessible(true);
            initDoneField.setBoolean(null, true);
            SynotaCore.LOGGER.info(
                    "[Synota] No SM64 US ROM (mods/baserom.us.z64) found; suppressed Retro64 headless Swing dialog crash. "
                            + "Multiplayer channel compatibility remains active, and full SM64 mode will auto-enable if a ROM is added."
            );
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Could not apply Retro64 headless crash guard: {}", t.toString());
        }
    }

    private static boolean hasValidRom() {
        // 1. Check Retro64Config.ROM_PATH if configured
        try {
            Class<?> cfgCls = Class.forName("com.dylanpdx.retro64.config.Retro64Config");
            Field romPathField = cfgCls.getField("ROM_PATH");
            Object configVal = romPathField.get(null);
            if (configVal != null) {
                Object rawPath = configVal.getClass().getMethod("get").invoke(configVal);
                if (rawPath instanceof String pathStr && !pathStr.isBlank()) {
                    File f = new File(pathStr);
                    if (f.isFile() && matchesSm64Sha1(f)) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
            // Fall through to mods/ directory scan
        }

        // 2. Scan mods/ for any *64 file matching the canonical SM64 US ROM SHA-1
        File modsDir = FMLPaths.MODSDIR.get().toFile();
        File[] candidates = modsDir.listFiles((dir, name) -> name != null && name.toLowerCase(Locale.ROOT).endsWith("64"));
        if (candidates != null) {
            for (File candidate : candidates) {
                if (candidate.isFile() && matchesSm64Sha1(candidate)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean matchesSm64Sha1(File file) {
        // SM64 US ROM is 8 MiB (8,388,608 bytes); skip obviously tiny/huge files quickly
        long len = file.length();
        if (len < 1_000_000L || len > 64_000_000L) {
            return false;
        }
        try (FileInputStream in = new FileInputStream(file)) {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) {
                md.update(buf, 0, n);
            }
            byte[] digest = md.digest();
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return SM64_US_ROM_SHA1.equals(sb.toString());
        } catch (Throwable ignored) {
            return false;
        }
    }
}
