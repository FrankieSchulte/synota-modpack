import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Zero-dependency Java 17 Pre-Launch Updater for ScrubNub Synota's Suite (Prism Launcher).
 *
 * Reads pack/synota-manifest.json from GitHub Pages, downloads added/changed pack files and
 * CurseForge/Modrinth mods in parallel directly from CDN URLs (zero CurseForge opt-out blocks),
 * verifies SHA-1/SHA-256/SHA-512 hashes, preserves personal configs + synota-keep.txt, and
 * removes retired managed files.
 */
public final class SynotaPrismUpdater {

    private static final String DEFAULT_BASE_URL = "https://frankieschulte.github.io/synota-modpack";
    private static final String USER_AGENT = "SynotaPrismUpdater/1.0";
    private static final int MAX_WORKERS = 8;
    private static final int MAX_RETRIES = 3;
    private static final String SELF_JAR_NAME = "synota-prism-updater.jar";

    private static final class Config {
        Path instanceDir;
        String baseUrl;
        String githubToken;
        boolean dryRun;
        boolean resetConfigs;
        boolean noGui;
    }

    private static final class CachedFileMeta {
        final long size;
        final long mtime;
        final String algo;
        final String hash;

        CachedFileMeta(long size, long mtime, String algo, String hash) {
            this.size = size;
            this.mtime = mtime;
            this.algo = algo;
            this.hash = hash;
        }
    }

    private static final class SyncTask {
        final String relPath;
        final String displayName;
        final List<String> urls;
        final String expectedHash;
        final String algo;
        final boolean isModDownload;
        final boolean setExecutable;

        SyncTask(
                String relPath,
                String displayName,
                List<String> urls,
                String expectedHash,
                String algo,
                boolean isModDownload,
                boolean setExecutable) {
            this.relPath = relPath;
            this.displayName = displayName;
            this.urls = urls;
            this.expectedHash = expectedHash;
            this.algo = algo;
            this.isModDownload = isModDownload;
            this.setExecutable = setExecutable;
        }
    }

    private static final class ProgressWindow {
        private JFrame frame;
        private JProgressBar bar;
        private JLabel statusLabel;
        private final boolean enabled;

        ProgressWindow(boolean enabled) {
            this.enabled = enabled && !GraphicsEnvironment.isHeadless();
        }

        void open(String title, int total) {
            if (!enabled) {
                return;
            }
            try {
                SwingUtilities.invokeAndWait(() -> {
                    try {
                        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                    } catch (Exception ignored) {
                    }
                    frame = new JFrame(title);
                    frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
                    frame.setResizable(false);

                    JPanel panel = new JPanel(new BorderLayout(0, 10));
                    panel.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
                    panel.setPreferredSize(new Dimension(480, 110));

                    JLabel header = new JLabel(title);
                    header.setFont(header.getFont().deriveFont(Font.BOLD, 13f));

                    bar = new JProgressBar(0, Math.max(1, total));
                    bar.setStringPainted(true);
                    bar.setString("0 / " + total);

                    statusLabel = new JLabel("Preparing downloads...");

                    panel.add(header, BorderLayout.NORTH);
                    panel.add(bar, BorderLayout.CENTER);
                    panel.add(statusLabel, BorderLayout.SOUTH);

                    frame.setContentPane(panel);
                    frame.pack();
                    frame.setLocationRelativeTo(null);
                    frame.setVisible(true);
                });
            } catch (Exception ignored) {
            }
        }

        void update(int completed, int total, String message) {
            if (!enabled || frame == null) {
                return;
            }
            SwingUtilities.invokeLater(() -> {
                if (bar != null) {
                    bar.setValue(completed);
                    bar.setString(completed + " / " + total);
                }
                if (statusLabel != null) {
                    statusLabel.setText(message);
                }
            });
        }

        void close() {
            if (!enabled || frame == null) {
                return;
            }
            try {
                SwingUtilities.invokeAndWait(() -> {
                    frame.setVisible(false);
                    frame.dispose();
                    frame = null;
                });
            } catch (Exception ignored) {
            }
        }

        void showError(String title, String message) {
            if (!enabled) {
                return;
            }
            try {
                SwingUtilities.invokeAndWait(
                        () -> JOptionPane.showMessageDialog(null, message, title, JOptionPane.ERROR_MESSAGE));
            } catch (Exception ignored) {
            }
        }
    }

    public static void main(String[] args) {
        int code = run(args);
        System.exit(code);
    }

    private static int run(String[] args) {
        long startNanos = System.nanoTime();
        Config cfg = parseArgs(args);

        System.out.println("============================================================");
        System.out.println("  ScrubNub Synota Modpack — Prism Pre-Launch Updater");
        System.out.println("============================================================");
        System.out.println("Instance: " + cfg.instanceDir);
        if (cfg.dryRun) {
            System.out.println("Mode:     DRY RUN (no files will be modified)");
        }
        if (cfg.resetConfigs) {
            System.out.println("Mode:     RESET CONFIGS (protected configs will be reset)");
        }

        HttpClient http = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(20))
                .build();

        Path statePath = cfg.instanceDir.resolve(".synota-updater-state.json");
        String prevVersion = "(first run)";
        Set<String> prevManaged = new HashSet<>();
        Map<String, CachedFileMeta> prevCache = new HashMap<>();

        if (Files.isRegularFile(statePath)) {
            try {
                Object parsed = JsonParser.parse(Files.readString(statePath, StandardCharsets.UTF_8));
                if (parsed instanceof Map<?, ?> stateMap) {
                    Object verObj = stateMap.get("version");
                    if (verObj != null) {
                        prevVersion = String.valueOf(verObj);
                    }
                    Object mfObj = stateMap.get("managed_files");
                    if (mfObj instanceof List<?> list) {
                        for (Object item : list) {
                            if (item != null) {
                                prevManaged.add(normRel(String.valueOf(item)));
                            }
                        }
                    }
                    Object hcObj = stateMap.get("hash_cache");
                    if (hcObj instanceof Map<?, ?> hcMap) {
                        for (Map.Entry<?, ?> e : hcMap.entrySet()) {
                            if (e.getKey() != null && e.getValue() instanceof Map<?, ?> metaMap) {
                                String k = normRel(String.valueOf(e.getKey()));
                                long size = toLong(metaMap.get("size"), -1);
                                long mtime = toLong(metaMap.get("mtime"), -1);
                                String algo = strOrEmpty(metaMap.get("algo"));
                                String hash = strOrEmpty(metaMap.get("hash")).toLowerCase(Locale.ROOT);
                                if (size >= 0 && mtime >= 0 && !hash.isEmpty()) {
                                    prevCache.put(k, new CachedFileMeta(size, mtime, algo, hash));
                                }
                            }
                        }
                    }
                }
            } catch (Exception ex) {
                System.out.println("[WARN] Previous updater state unreadable; rebuilding cleanly.");
            }
        }

        // Fetch manifest
        String manifestUrl = cfg.baseUrl + "/synota-manifest.json";
        System.out.println("Fetching latest pack manifest from " + manifestUrl + "...");
        Map<String, Object> manifest;
        try {
            byte[] raw = fetchBytes(http, manifestUrl, cfg.githubToken, Duration.ofSeconds(30));
            Object parsed = JsonParser.parse(new String(raw, StandardCharsets.UTF_8));
            if (!(parsed instanceof Map<?, ?>)) {
                throw new IOException("Manifest root is not a JSON object");
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> m = (Map<String, Object>) parsed;
            manifest = m;
        } catch (Exception ex) {
            String reason = (ex.getMessage() != null && !ex.getMessage().isBlank())
                    ? ex.getMessage()
                    : ex.getClass().getSimpleName();
            boolean hasExistingInstall = Files.isRegularFile(statePath) && hasAnyModJars(cfg.instanceDir);
            if (hasExistingInstall) {
                System.out.println("[WARN] Could not reach manifest (" + reason + ").");
                System.out.println("[WARN] Launching existing installed version " + prevVersion + " offline.");
                return 0;
            }
            String errMsg = "Could not fetch Synota pack manifest on first launch:\n"
                    + manifestUrl + "\n\n" + reason
                    + "\n\nCheck your internet connection and try launching again.";
            System.err.println("[ERROR] " + errMsg);
            new ProgressWindow(!cfg.noGui).showError("Synota Modpack Updater Error", errMsg);
            return 1;
        }

        String latestVersion = strOrEmpty(manifest.get("version"));
        String mcVersion = strOrEmpty(manifest.get("minecraft"));
        String loader = strOrEmpty(manifest.get("loader")).toLowerCase(Locale.ROOT);
        boolean isNeoForge = "neoforge".equals(loader) || !strOrEmpty(manifest.get("neoforge")).isEmpty();
        String loaderName = isNeoForge ? "NeoForge" : "Forge";
        String loaderUid = isNeoForge ? "net.neoforged" : "net.minecraftforge";
        String loaderVersion = isNeoForge
                ? (!strOrEmpty(manifest.get("neoforge")).isEmpty() ? strOrEmpty(manifest.get("neoforge")) : strOrEmpty(manifest.get("forge")))
                : strOrEmpty(manifest.get("forge"));

        System.out.println("Installed version: " + prevVersion);
        System.out.println("Latest version:    " + latestVersion + " (MC " + mcVersion + " / " + loaderName + " " + loaderVersion + ")");

        // Check Prism's mmc-pack.json Minecraft & loader versions if present
        checkPrismLoaderVersion(cfg.instanceDir, mcVersion, loaderUid, loaderName, loaderVersion);

        // Build protected patterns
        List<String> patterns = new ArrayList<>();
        Object protObj = manifest.get("protected_paths");
        if (protObj instanceof List<?> list) {
            for (Object item : list) {
                if (item != null) {
                    patterns.add(String.valueOf(item));
                }
            }
        }
        Path keepFile = cfg.instanceDir.resolve("synota-keep.txt");
        int userKeepCount = 0;
        if (Files.isRegularFile(keepFile)) {
            try {
                for (String rawLine : Files.readAllLines(keepFile, StandardCharsets.UTF_8)) {
                    String line = rawLine.trim();
                    if (line.isEmpty() || line.startsWith("#")) {
                        continue;
                    }
                    patterns.add(line);
                    userKeepCount++;
                }
            } catch (IOException ex) {
                System.out.println("[WARN] Failed to read synota-keep.txt: " + ex.getMessage());
            }
        }
        if (userKeepCount > 0) {
            System.out.println("Loaded " + userKeepCount + " custom keep rule(s) from synota-keep.txt");
        }
        List<Pattern> protectedRegexes = new ArrayList<>(patterns.size());
        for (String pat : patterns) {
            protectedRegexes.add(globToRegex(pat));
        }

        Set<String> currentManaged = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        Map<String, CachedFileMeta> newCache = new ConcurrentHashMap<>();
        List<SyncTask> tasks = new ArrayList<>();
        int keptConfigs = 0;
        int cachedCount = 0;

        // Plan Step 1: pack files
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> filesList = (List<Map<String, Object>>) manifest.getOrDefault("files", List.of());
        for (Map<String, Object> entry : filesList) {
            String rel = normRel(strOrEmpty(entry.get("path")));
            if (rel.isEmpty()) {
                continue;
            }
            currentManaged.add(rel);
            Path dest = cfg.instanceDir.resolve(rel);
            boolean exists = Files.isRegularFile(dest);
            if (exists && isProtected(rel, protectedRegexes) && !cfg.resetConfigs) {
                keptConfigs++;
                continue;
            }
            String expected = strOrEmpty(entry.get("sha256")).toLowerCase(Locale.ROOT);
            if (exists && !expected.isEmpty()) {
                if (matchesCachedOrCompute(dest, rel, "sha256", expected, prevCache, newCache)) {
                    cachedCount++;
                    continue;
                }
            }
            String url = cfg.baseUrl + "/" + encodeUrlPath(rel);
            tasks.add(new SyncTask(
                    rel,
                    rel,
                    List.of(url),
                    expected,
                    "sha256",
                    false,
                    rel.endsWith(".command")));
        }

        // Plan Step 2: external downloads (CurseForge + Modrinth mods, resourcepacks, shaderpacks)
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> downloadsList =
                (List<Map<String, Object>>) manifest.getOrDefault("downloads", List.of());
        for (Map<String, Object> dl : downloadsList) {
            String rel = normRel(strOrEmpty(dl.get("target")));
            if (rel.isEmpty()) {
                continue;
            }
            currentManaged.add(rel);
            Path dest = cfg.instanceDir.resolve(rel);
            boolean exists = Files.isRegularFile(dest);
            if (exists && isProtected(rel, protectedRegexes) && !cfg.resetConfigs) {
                keptConfigs++;
                continue;
            }
            String expected = strOrEmpty(dl.get("hash")).toLowerCase(Locale.ROOT);
            String algo = strOrEmpty(dl.get("algo")).toLowerCase(Locale.ROOT);
            if (algo.isEmpty()) {
                algo = "sha1";
            }
            if (exists && !expected.isEmpty()) {
                if (matchesCachedOrCompute(dest, rel, algo, expected, prevCache, newCache)) {
                    cachedCount++;
                    continue;
                }
            }
            List<String> urls = new ArrayList<>();
            Object urlsObj = dl.get("urls");
            if (urlsObj instanceof List<?> list) {
                for (Object u : list) {
                    if (u != null && !String.valueOf(u).isBlank()) {
                        urls.add(String.valueOf(u));
                    }
                }
            }
            String displayName = strOrEmpty(dl.get("name"));
            if (displayName.isEmpty()) {
                displayName = rel;
            }
            tasks.add(new SyncTask(rel, displayName, urls, expected, algo, true, false));
        }

        int updatedFiles = 0;
        int updatedMods = 0;
        int skippedSelfLock = 0;
        List<String> failures = Collections.synchronizedList(new ArrayList<>());

        if (!tasks.isEmpty()) {
            System.out.println("\nSyncing " + tasks.size() + " file(s) with " + Math.min(MAX_WORKERS, tasks.size()) + " worker(s)...");
            ProgressWindow progress = new ProgressWindow(!cfg.noGui && !cfg.dryRun);
            progress.open("ScrubNub Synota Updater — v" + latestVersion, tasks.size());

            AtomicInteger completed = new AtomicInteger(0);
            AtomicInteger filesDone = new AtomicInteger(0);
            AtomicInteger modsDone = new AtomicInteger(0);
            AtomicInteger selfLockDone = new AtomicInteger(0);

            if (cfg.dryRun) {
                for (SyncTask task : tasks) {
                    String tag = task.isModDownload ? "[MOD]   " : "[FILE]  ";
                    System.out.println("  " + tag + " " + task.displayName + " (" + task.relPath + ")");
                    if (task.isModDownload) {
                        modsDone.incrementAndGet();
                    } else {
                        filesDone.incrementAndGet();
                    }
                }
            } else {
                ExecutorService pool = Executors.newFixedThreadPool(Math.min(MAX_WORKERS, tasks.size()));
                List<Future<Void>> futures = new ArrayList<>(tasks.size());
                try {
                    for (SyncTask task : tasks) {
                        futures.add(pool.submit((Callable<Void>) () -> {
                            Path dest = cfg.instanceDir.resolve(task.relPath);
                            try {
                                String actualHash = downloadVerified(http, task, dest, cfg.githubToken);
                                recordCache(dest, task.relPath, task.algo, actualHash, newCache);
                                int c = completed.incrementAndGet();
                                String tag = task.isModDownload ? "[MOD]   " : "[FILE]  ";
                                System.out.println("  " + tag + " (" + c + "/" + tasks.size() + ") " + task.displayName);
                                progress.update(c, tasks.size(), "Synced: " + task.displayName);
                                if (task.isModDownload) {
                                    modsDone.incrementAndGet();
                                } else {
                                    filesDone.incrementAndGet();
                                }
                            } catch (SelfLockException sl) {
                                int c = completed.incrementAndGet();
                                selfLockDone.incrementAndGet();
                                System.out.println("  [INFO]   (" + c + "/" + tasks.size() + ") " + sl.getMessage());
                                progress.update(c, tasks.size(), "Skipped locked updater jar");
                            } catch (Exception ex) {
                                int c = completed.incrementAndGet();
                                String msg = task.relPath + " : " + ex.getMessage();
                                System.err.println("  [FAIL]   (" + c + "/" + tasks.size() + ") " + msg);
                                progress.update(c, tasks.size(), "Failed: " + task.displayName);
                                failures.add(msg);
                            }
                            return null;
                        }));
                    }
                    for (Future<Void> f : futures) {
                        f.get();
                    }
                } catch (Exception ex) {
                    failures.add("Worker execution interrupted: " + ex.getMessage());
                } finally {
                    pool.shutdownNow();
                    progress.close();
                }
            }
            updatedFiles = filesDone.get();
            updatedMods = modsDone.get();
            skippedSelfLock = selfLockDone.get();
        }

        // Step 3: Clean up retired managed files
        int removedCount = 0;
        List<String> retired = new ArrayList<>();
        for (String oldRel : prevManaged) {
            if (!currentManaged.contains(oldRel)
                    && !SELF_JAR_NAME.equalsIgnoreCase(oldRel)
                    && !isProtected(oldRel, protectedRegexes)) {
                retired.add(oldRel);
            }
        }
        Collections.sort(retired);
        for (String oldRel : retired) {
            Path oldPath = cfg.instanceDir.resolve(oldRel);
            if (Files.isRegularFile(oldPath)) {
                System.out.println("  [REMOVE] " + oldRel);
                if (!cfg.dryRun) {
                    try {
                        Files.deleteIfExists(oldPath);
                    } catch (IOException ex) {
                        System.out.println("  [WARN]   Could not remove " + oldRel + ": " + ex.getMessage());
                    }
                }
                removedCount++;
            }
        }

        // Save state on clean run
        if (!cfg.dryRun && failures.isEmpty()) {
            try {
                writeState(statePath, latestVersion, currentManaged, newCache);
            } catch (IOException ex) {
                System.out.println("[WARN] Failed to write updater state: " + ex.getMessage());
            }
        }

        double elapsedSec = (System.nanoTime() - startNanos) / 1_000_000_000.0;
        System.out.println();
        System.out.println("============================================================");
        System.out.printf(Locale.ROOT, "  Summary (v%s) — %.2fs%n", latestVersion, elapsedSec);
        System.out.println("============================================================");
        System.out.println("  Mods/packs downloaded:    " + updatedMods);
        System.out.println("  Pack files updated:       " + updatedFiles);
        System.out.println("  Already up to date:       " + cachedCount);
        System.out.println("  Personal configs kept:    " + keptConfigs);
        System.out.println("  Retired files removed:    " + removedCount);
        if (skippedSelfLock > 0) {
            System.out.println("  Locked self-updates skip: " + skippedSelfLock);
        }

        if (!failures.isEmpty()) {
            System.err.println("  Failures:                 " + failures.size());
            StringBuilder sb = new StringBuilder();
            sb.append("Synota Modpack update failed for ").append(failures.size()).append(" file(s):\n\n");
            int shown = Math.min(8, failures.size());
            for (int i = 0; i < shown; i++) {
                sb.append(" - ").append(failures.get(i)).append("\n");
            }
            if (failures.size() > shown) {
                sb.append(" ... and ").append(failures.size() - shown).append(" more (see Prism console log).");
            }
            new ProgressWindow(!cfg.noGui).showError("Synota Modpack Update Failed", sb.toString());
            return 1;
        }

        System.out.println("All set! Launching ScrubNub Synota's Suite...");
        return 0;
    }

    private static final class SelfLockException extends Exception {
        SelfLockException(String message) {
            super(message);
        }
    }

    private static Config parseArgs(String[] args) {
        Config cfg = new Config();
        String envBase = System.getenv("SYNOTA_BASE_URL");
        cfg.baseUrl = (envBase != null && !envBase.isBlank()) ? trimTrailingSlash(envBase) : DEFAULT_BASE_URL;
        String envToken = System.getenv("SYNOTA_GITHUB_TOKEN");
        cfg.githubToken = (envToken != null) ? envToken.trim() : "";

        Path cliDir = null;
        for (int i = 0; i < args.length; i++) {
            String a = args[i];
            switch (a) {
                case "--dry-run" -> cfg.dryRun = true;
                case "--reset-configs" -> cfg.resetConfigs = true;
                case "--no-gui" -> cfg.noGui = true;
                case "--base-url" -> {
                    if (i + 1 < args.length) {
                        cfg.baseUrl = trimTrailingSlash(args[++i]);
                    }
                }
                case "--instance-dir" -> {
                    if (i + 1 < args.length) {
                        cliDir = Paths.get(args[++i]).toAbsolutePath().normalize();
                    }
                }
                default -> {
                    if (a.startsWith("http://") || a.startsWith("https://") || a.startsWith("file://")) {
                        cfg.baseUrl = trimTrailingSlash(a);
                    }
                }
            }
        }

        if (cliDir != null) {
            cfg.instanceDir = cliDir;
        } else {
            cfg.instanceDir = detectInstanceDir();
        }
        return cfg;
    }

    private static Path detectInstanceDir() {
        String envMcDir = System.getenv("INST_MC_DIR");
        if (envMcDir != null && !envMcDir.isBlank()) {
            Path p = Paths.get(envMcDir).toAbsolutePath().normalize();
            if (Files.isDirectory(p)) {
                return p;
            }
        }
        try {
            URI jarUri = SynotaPrismUpdater.class.getProtectionDomain().getCodeSource().getLocation().toURI();
            Path jarPath = Paths.get(jarUri).toAbsolutePath().normalize();
            if (Files.isRegularFile(jarPath)) {
                return jarPath.getParent();
            }
        } catch (Exception ignored) {
        }
        return Paths.get("").toAbsolutePath().normalize();
    }

    private static void checkPrismLoaderVersion(Path mcDir, String expectedMc, String expectedLoaderUid, String loaderName, String expectedLoaderVersion) {
        if ((expectedMc.isEmpty() && expectedLoaderVersion.isEmpty()) || mcDir.getParent() == null) {
            return;
        }
        Path mmcPack = mcDir.getParent().resolve("mmc-pack.json");
        if (!Files.isRegularFile(mmcPack)) {
            return;
        }
        try {
            Object parsed = JsonParser.parse(Files.readString(mmcPack, StandardCharsets.UTF_8));
            if (!(parsed instanceof Map<?, ?> root)) {
                return;
            }
            Object compsObj = root.get("components");
            if (!(compsObj instanceof List<?> comps)) {
                return;
            }
            String installedMc = "";
            String installedLoader = "";
            boolean foundExpectedLoader = false;
            for (Object c : comps) {
                if (c instanceof Map<?, ?> cm) {
                    String uid = String.valueOf(cm.get("uid"));
                    if ("net.minecraft".equals(uid)) {
                        installedMc = strOrEmpty(cm.get("version"));
                    } else if (expectedLoaderUid.equals(uid)) {
                        installedLoader = strOrEmpty(cm.get("version"));
                        foundExpectedLoader = true;
                    }
                }
            }
            if (!expectedMc.isEmpty() && !installedMc.isEmpty() && !installedMc.equals(expectedMc)) {
                System.out.println();
                System.out.println("!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!");
                System.out.println("  [ACTION NEEDED] Minecraft version changed!");
                System.out.println("  Prism instance has Minecraft " + installedMc + ", pack expects " + expectedMc + " (" + loaderName + " " + expectedLoaderVersion + ")");
                System.out.println("  Import the new Prism Launcher .zip from GitHub Releases!");
                System.out.println("!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!");
                System.out.println();
            } else if (!expectedLoaderVersion.isEmpty() && (!foundExpectedLoader || !installedLoader.equals(expectedLoaderVersion))) {
                System.out.println();
                System.out.println("!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!");
                System.out.println("  [ACTION NEEDED] " + loaderName + " version changed!");
                System.out.println("  Prism instance has " + (foundExpectedLoader ? loaderName + " " + installedLoader : "a different mod loader") + ", pack expects " + loaderName + " " + expectedLoaderVersion);
                System.out.println("  In Prism: Edit Instance -> Version -> " + loaderName + " -> Change Version -> " + expectedLoaderVersion);
                System.out.println("!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!");
                System.out.println();
            }
        } catch (Exception ignored) {
        }
    }

    private static boolean hasAnyModJars(Path instanceDir) {
        Path modsDir = instanceDir.resolve("mods");
        if (!Files.isDirectory(modsDir)) {
            return false;
        }
        try (var stream = Files.list(modsDir)) {
            return stream.anyMatch(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"));
        } catch (IOException ex) {
            return false;
        }
    }

    private static boolean matchesCachedOrCompute(
            Path dest,
            String rel,
            String algo,
            String expectedHash,
            Map<String, CachedFileMeta> prevCache,
            Map<String, CachedFileMeta> newCache) {
        try {
            long size = Files.size(dest);
            long mtime = Files.getLastModifiedTime(dest).toMillis();
            CachedFileMeta cached = prevCache.get(rel);
            if (cached != null
                    && cached.size == size
                    && cached.mtime == mtime
                    && cached.algo.equalsIgnoreCase(algo)
                    && cached.hash.equalsIgnoreCase(expectedHash)) {
                newCache.put(rel, cached);
                return true;
            }
            String actual = computeHash(dest, algo);
            if (actual.equalsIgnoreCase(expectedHash)) {
                newCache.put(rel, new CachedFileMeta(size, mtime, algo, actual));
                return true;
            }
            return false;
        } catch (Exception ex) {
            return false;
        }
    }

    private static void recordCache(
            Path dest, String rel, String algo, String hash, Map<String, CachedFileMeta> newCache) {
        try {
            long size = Files.size(dest);
            long mtime = Files.getLastModifiedTime(dest).toMillis();
            newCache.put(rel, new CachedFileMeta(size, mtime, algo, hash));
        } catch (IOException ignored) {
        }
    }

    private static String downloadVerified(HttpClient http, SyncTask task, Path dest, String githubToken)
            throws Exception {
        if (task.urls.isEmpty()) {
            throw new IOException("No download URLs available");
        }
        Path parent = dest.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        String lastErr = "Unknown error";

        for (String url : task.urls) {
            for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
                Path tmp = null;
                try {
                    tmp = Files.createTempFile(parent, ".synota_", ".tmp");
                    downloadToFile(http, url, tmp, githubToken);

                    String actual = computeHash(tmp, task.algo);
                    if (!task.expectedHash.isEmpty() && !actual.equalsIgnoreCase(task.expectedHash)) {
                        Files.deleteIfExists(tmp);
                        lastErr = "Hash mismatch from " + url + " (expected "
                                + task.expectedHash.substring(0, Math.min(8, task.expectedHash.length()))
                                + ", got " + actual.substring(0, Math.min(8, actual.length())) + ")";
                        break; // Try next mirror URL
                    }

                    try {
                        Files.move(tmp, dest, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                    } catch (IOException atomicEx) {
                        try {
                            Files.move(tmp, dest, StandardCopyOption.REPLACE_EXISTING);
                        } catch (FileSystemException lockEx) {
                            Files.deleteIfExists(tmp);
                            if (SELF_JAR_NAME.equalsIgnoreCase(task.relPath)) {
                                throw new SelfLockException(
                                        "Updater jar is locked while running (Windows); will update on manual run.");
                            }
                            throw lockEx;
                        }
                    }

                    if (task.setExecutable) {
                        trySetExecutable(dest);
                    }
                    return actual;
                } catch (SelfLockException sl) {
                    throw sl;
                } catch (Exception ex) {
                    if (tmp != null) {
                        try {
                            Files.deleteIfExists(tmp);
                        } catch (IOException ignored) {
                        }
                    }
                    lastErr = url + " -> " + ex.getMessage();
                    if (attempt < MAX_RETRIES) {
                        try {
                            Thread.sleep(400L * attempt);
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                            throw ie;
                        }
                    }
                }
            }
        }
        throw new IOException(lastErr);
    }

    private static void downloadToFile(HttpClient http, String url, Path target, String githubToken)
            throws IOException, InterruptedException {
        if (url.startsWith("file://")) {
            Path src = Paths.get(URI.create(url));
            Files.copy(src, target, StandardCopyOption.REPLACE_EXISTING);
            return;
        }
        HttpRequest.Builder rb = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(60))
                .header("User-Agent", USER_AGENT)
                .GET();
        if (!githubToken.isEmpty() && (url.contains("githubusercontent.com") || url.contains("github.com"))) {
            rb.header("Authorization", "Bearer " + githubToken);
        }
        HttpResponse<InputStream> resp = http.send(rb.build(), HttpResponse.BodyHandlers.ofInputStream());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            try (InputStream body = resp.body()) {
                body.readAllBytes();
            }
            throw new IOException("HTTP " + resp.statusCode());
        }
        try (InputStream in = resp.body(); OutputStream out = Files.newOutputStream(target)) {
            in.transferTo(out);
        }
    }

    private static byte[] fetchBytes(HttpClient http, String url, String githubToken, Duration timeout)
            throws IOException, InterruptedException {
        if (url.startsWith("file://")) {
            return Files.readAllBytes(Paths.get(URI.create(url)));
        }
        HttpRequest.Builder rb = HttpRequest.newBuilder(URI.create(url))
                .timeout(timeout)
                .header("User-Agent", USER_AGENT)
                .GET();
        if (!githubToken.isEmpty() && (url.contains("githubusercontent.com") || url.contains("github.com"))) {
            rb.header("Authorization", "Bearer " + githubToken);
        }
        HttpResponse<byte[]> resp = http.send(rb.build(), HttpResponse.BodyHandlers.ofByteArray());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IOException("HTTP " + resp.statusCode());
        }
        return resp.body();
    }

    private static String computeHash(Path file, String algo) throws Exception {
        String jca = switch (algo.toLowerCase(Locale.ROOT)) {
            case "sha1", "sha-1" -> "SHA-1";
            case "sha512", "sha-512" -> "SHA-512";
            case "md5" -> "MD5";
            default -> "SHA-256";
        };
        MessageDigest md = MessageDigest.getInstance(jca);
        byte[] buf = new byte[65536];
        try (InputStream in = new BufferedInputStream(Files.newInputStream(file))) {
            int n;
            while ((n = in.read(buf)) > 0) {
                md.update(buf, 0, n);
            }
        }
        byte[] digest = md.digest();
        StringBuilder sb = new StringBuilder(digest.length * 2);
        for (byte b : digest) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }

    private static void trySetExecutable(Path dest) {
        try {
            Set<PosixFilePermission> perms = new HashSet<>(Files.getPosixFilePermissions(dest));
            perms.add(PosixFilePermission.OWNER_EXECUTE);
            perms.add(PosixFilePermission.GROUP_EXECUTE);
            perms.add(PosixFilePermission.OTHERS_EXECUTE);
            Files.setPosixFilePermissions(dest, perms);
        } catch (UnsupportedOperationException | IOException ignored) {
        }
    }

    private static void writeState(
            Path statePath,
            String version,
            Set<String> managedFiles,
            Map<String, CachedFileMeta> cache)
            throws IOException {
        List<String> sortedManaged = new ArrayList<>(managedFiles);
        sortedManaged.sort(Comparator.naturalOrder());

        List<String> sortedCacheKeys = new ArrayList<>(cache.keySet());
        sortedCacheKeys.sort(Comparator.naturalOrder());

        StringBuilder sb = new StringBuilder(16384);
        sb.append("{\n");
        sb.append("  \"version\": ").append(jsonString(version)).append(",\n");
        sb.append("  \"updated_at\": ").append(jsonString(Instant.now().toString())).append(",\n");
        sb.append("  \"managed_files\": [\n");
        for (int i = 0; i < sortedManaged.size(); i++) {
            sb.append("    ").append(jsonString(sortedManaged.get(i)));
            if (i + 1 < sortedManaged.size()) {
                sb.append(',');
            }
            sb.append('\n');
        }
        sb.append("  ],\n");
        sb.append("  \"hash_cache\": {\n");
        for (int i = 0; i < sortedCacheKeys.size(); i++) {
            String key = sortedCacheKeys.get(i);
            CachedFileMeta meta = cache.get(key);
            sb.append("    ").append(jsonString(key)).append(": {")
                    .append("\"size\": ").append(meta.size).append(", ")
                    .append("\"mtime\": ").append(meta.mtime).append(", ")
                    .append("\"algo\": ").append(jsonString(meta.algo)).append(", ")
                    .append("\"hash\": ").append(jsonString(meta.hash))
                    .append("}");
            if (i + 1 < sortedCacheKeys.size()) {
                sb.append(',');
            }
            sb.append('\n');
        }
        sb.append("  }\n");
        sb.append("}\n");

        Path tmp = Files.createTempFile(statePath.getParent(), ".synota_state_", ".tmp");
        Files.writeString(tmp, sb.toString(), StandardCharsets.UTF_8);
        Files.move(tmp, statePath, StandardCopyOption.REPLACE_EXISTING);
    }

    private static String normRel(String p) {
        String s = p.replace('\\', '/');
        while (s.startsWith("/")) {
            s = s.substring(1);
        }
        return s;
    }

    private static String trimTrailingSlash(String s) {
        String out = s.trim();
        while (out.endsWith("/")) {
            out = out.substring(0, out.length() - 1);
        }
        return out;
    }

    private static String encodeUrlPath(String relPath) {
        String[] segments = normRel(relPath).split("/");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < segments.length; i++) {
            if (i > 0) {
                sb.append('/');
            }
            sb.append(URLEncoder.encode(segments[i], StandardCharsets.UTF_8).replace("+", "%20"));
        }
        return sb.toString();
    }

    private static Pattern globToRegex(String glob) {
        String norm = normRel(glob.trim());
        StringBuilder rx = new StringBuilder("^");
        for (int i = 0; i < norm.length(); i++) {
            char c = norm.charAt(i);
            if (c == '*') {
                if (i + 1 < norm.length() && norm.charAt(i + 1) == '*') {
                    rx.append(".*");
                    i++;
                } else {
                    rx.append("[^/]*");
                }
            } else if (c == '?') {
                rx.append("[^/]");
            } else if ("\\.[]{}()+-^$|".indexOf(c) >= 0) {
                rx.append('\\').append(c);
            } else {
                rx.append(c);
            }
        }
        rx.append('$');
        return Pattern.compile(rx.toString(), Pattern.CASE_INSENSITIVE);
    }

    private static boolean isProtected(String rel, List<Pattern> regexes) {
        String n = normRel(rel);
        for (Pattern rx : regexes) {
            if (rx.matcher(n).matches()) {
                return true;
            }
        }
        return false;
    }

    private static String strOrEmpty(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    private static long toLong(Object o, long fallback) {
        if (o instanceof Number n) {
            return n.longValue();
        }
        if (o != null) {
            try {
                return Long.parseLong(String.valueOf(o));
            } catch (NumberFormatException ignored) {
            }
        }
        return fallback;
    }

    private static String jsonString(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 2);
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
        return sb.toString();
    }

    /** Minimal strict RFC-8259 JSON parser (zero external dependencies). */
    private static final class JsonParser {
        private final String s;
        private int pos;

        private JsonParser(String s) {
            this.s = s;
        }

        static Object parse(String json) {
            JsonParser p = new JsonParser(json);
            Object val = p.parseValue();
            p.skipWs();
            if (p.pos != p.s.length()) {
                throw new IllegalArgumentException("Trailing JSON content at offset " + p.pos);
            }
            return val;
        }

        private Object parseValue() {
            skipWs();
            if (pos >= s.length()) {
                throw new IllegalArgumentException("Unexpected end of JSON");
            }
            char c = s.charAt(pos);
            return switch (c) {
                case '{' -> parseObject();
                case '[' -> parseArray();
                case '"' -> parseString();
                case 't' -> parseLiteral("true", Boolean.TRUE);
                case 'f' -> parseLiteral("false", Boolean.FALSE);
                case 'n' -> parseLiteral("null", null);
                default -> parseNumber();
            };
        }

        private Map<String, Object> parseObject() {
            expect('{');
            Map<String, Object> map = new LinkedHashMap<>();
            skipWs();
            if (peek('}')) {
                pos++;
                return map;
            }
            while (true) {
                skipWs();
                String key = parseString();
                skipWs();
                expect(':');
                Object val = parseValue();
                map.put(key, val);
                skipWs();
                if (peek('}')) {
                    pos++;
                    return map;
                }
                expect(',');
            }
        }

        private List<Object> parseArray() {
            expect('[');
            List<Object> list = new ArrayList<>();
            skipWs();
            if (peek(']')) {
                pos++;
                return list;
            }
            while (true) {
                list.add(parseValue());
                skipWs();
                if (peek(']')) {
                    pos++;
                    return list;
                }
                expect(',');
            }
        }

        private String parseString() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (pos < s.length()) {
                char c = s.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
                    if (pos >= s.length()) {
                        throw new IllegalArgumentException("Unterminated escape in JSON string");
                    }
                    char e = s.charAt(pos++);
                    switch (e) {
                        case '"', '\\', '/' -> sb.append(e);
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'u' -> {
                            if (pos + 4 > s.length()) {
                                throw new IllegalArgumentException("Incomplete \\u escape");
                            }
                            int codePoint = Integer.parseInt(s.substring(pos, pos + 4), 16);
                            sb.append((char) codePoint);
                            pos += 4;
                        }
                        default -> throw new IllegalArgumentException("Invalid escape \\" + e);
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Unterminated JSON string");
        }

        private Object parseLiteral(String lit, Object value) {
            if (!s.startsWith(lit, pos)) {
                throw new IllegalArgumentException("Expected " + lit + " at offset " + pos);
            }
            pos += lit.length();
            return value;
        }

        private Number parseNumber() {
            int start = pos;
            if (peek('-')) {
                pos++;
            }
            while (pos < s.length() && Character.isDigit(s.charAt(pos))) {
                pos++;
            }
            boolean isFloat = false;
            if (peek('.')) {
                isFloat = true;
                pos++;
                while (pos < s.length() && Character.isDigit(s.charAt(pos))) {
                    pos++;
                }
            }
            if (pos < s.length() && (s.charAt(pos) == 'e' || s.charAt(pos) == 'E')) {
                isFloat = true;
                pos++;
                if (peek('+') || peek('-')) {
                    pos++;
                }
                while (pos < s.length() && Character.isDigit(s.charAt(pos))) {
                    pos++;
                }
            }
            String numStr = s.substring(start, pos);
            return isFloat ? Double.parseDouble(numStr) : Long.parseLong(numStr);
        }

        private void skipWs() {
            while (pos < s.length()) {
                char c = s.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\r' || c == '\n') {
                    pos++;
                } else {
                    break;
                }
            }
        }

        private boolean peek(char c) {
            return pos < s.length() && s.charAt(pos) == c;
        }

        private void expect(char c) {
            if (pos >= s.length() || s.charAt(pos) != c) {
                throw new IllegalArgumentException("Expected '" + c + "' at offset " + pos);
            }
            pos++;
        }
    }
}
