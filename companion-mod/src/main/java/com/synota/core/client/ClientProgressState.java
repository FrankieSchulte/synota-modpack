package com.synota.core.client;

import com.synota.core.SynotaCore;
import com.synota.core.config.SynotaConfig;
import com.synota.core.network.ShowBannerPacket;
import com.synota.core.network.ShowToastPacket;
import com.synota.core.progression.BiomeTierResolver;
import com.synota.core.progression.FrontierTier;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side state for synced player progression, Valheim-style Biome Banners,
 * Milestone Fanfare queue, rhythmic multi-note audio cue scheduler, and Frontier Guild Toast cards.
 */
@Mod.EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
public final class ClientProgressState {
    private static volatile int partyTier = 0;
    private static volatile int techTier = 0;
    private static volatile int magicTier = 0;
    private static volatile boolean hasReceivedInitialSync = false;
    private static volatile long lastTierUpMs = 0L;
    private static volatile long lastLockPulseMs = 0L;

    private static volatile long carriedCopper = 0L;
    private static volatile int unbankedRiskPercent = 35;
    private static volatile long lastCoinDeltaCopper = 0L;
    private static volatile long lastCoinChangeMs = 0L;

    private static volatile BiomeTierResolver.BiomePresentation currentBiomePresentation = null;
    private static volatile boolean currentlyInDangerBiome = false;

    private static final Map<String, Integer> biomeOverrides = new ConcurrentHashMap<>();

    private static ActiveBiomeBanner currentBiomeBanner = null;
    private static final Deque<ActiveMilestoneBanner> milestoneQueue = new ArrayDeque<>();
    private static ActiveMilestoneBanner currentMilestone = null;
    private static final List<ActiveToast> activeToasts = new ArrayList<>();
    private static final List<ScheduledSound> scheduledSounds = new ArrayList<>();

    public record ActiveBiomeBanner(
            String biomeName,
            String regionTag,
            String flavorTag,
            FrontierTier biomeTier,
            int primaryRgb,
            int accentRgb,
            int titleRgb,
            boolean isDanger,
            long startMs,
            long durationMs
    ) {}

    public record ActiveMilestoneBanner(
            ShowBannerPacket.Style style,
            FrontierTier tier,
            String title,
            String subtitle,
            long startMs,
            long durationMs
    ) {}

    public static final class ActiveToast {
        private final ShowToastPacket.Kind kind;
        private final String title;
        private final String subtitle;
        private long startMs;
        private final long durationMs;
        private long lastPulseMs;
        private float currentY = -1.0f;

        public ActiveToast(ShowToastPacket.Kind kind, String title, String subtitle, long startMs, long durationMs) {
            this.kind = kind;
            this.title = title;
            this.subtitle = subtitle;
            this.startMs = startMs;
            this.durationMs = durationMs;
            this.lastPulseMs = startMs;
        }

        public ShowToastPacket.Kind kind() { return kind; }
        public String title() { return title; }
        public String subtitle() { return subtitle; }
        public long startMs() { return startMs; }
        public long durationMs() { return durationMs; }
        public long lastPulseMs() { return lastPulseMs; }

        public void refresh(long nowMs) {
            this.startMs = Math.max(this.startMs, nowMs - 450L);
            this.lastPulseMs = nowMs;
        }

        public float stepY(float targetY) {
            if (currentY < 0.0f) {
                currentY = targetY;
            } else {
                currentY += (targetY - currentY) * 0.22f;
                if (Math.abs(targetY - currentY) < 0.35f) {
                    currentY = targetY;
                }
            }
            return currentY;
        }
    }

    private static final class ScheduledSound {
        final SoundEvent sound;
        final float pitch;
        final float volume;
        int ticksRemaining;

        ScheduledSound(SoundEvent sound, float pitch, float volume, int delayTicks) {
            this.sound = sound;
            this.pitch = pitch;
            this.volume = volume;
            this.ticksRemaining = Math.max(0, delayTicks);
        }
    }

    private ClientProgressState() {}

    public static void applyServerSync(int party, int tech, int magic, Map<String, Integer> overrides) {
        int newParty = Math.max(0, Math.min(5, party));
        int newTech = Math.max(0, Math.min(4, tech));
        int newMagic = Math.max(0, Math.min(4, magic));

        if (hasReceivedInitialSync && (newParty > partyTier || newTech > techTier || newMagic > magicTier)) {
            lastTierUpMs = Util.getMillis();
        }
        hasReceivedInitialSync = true;

        partyTier = newParty;
        techTier = newTech;
        magicTier = newMagic;

        biomeOverrides.clear();
        if (overrides != null) {
            biomeOverrides.putAll(overrides);
        }

        // Re-evaluate danger state immediately when party tier changes
        BiomeTierResolver.BiomePresentation cur = currentBiomePresentation;
        if (cur != null) {
            currentlyInDangerBiome = cur.tier().level > partyTier;
        }
    }

    public static int getPartyTier() { return partyTier; }
    public static int getTechTier() { return techTier; }
    public static int getMagicTier() { return magicTier; }
    public static long getLastTierUpMs() { return lastTierUpMs; }
    public static long getLastLockPulseMs() { return lastLockPulseMs; }
    public static long getCarriedCopper() { return carriedCopper; }
    public static int getUnbankedRiskPercent() { return unbankedRiskPercent; }
    public static long getLastCoinDeltaCopper() { return lastCoinDeltaCopper; }
    public static long getLastCoinChangeMs() { return lastCoinChangeMs; }
    public static boolean isCurrentlyInDangerBiome() { return currentlyInDangerBiome; }
    public static BiomeTierResolver.BiomePresentation getCurrentBiomePresentation() { return currentBiomePresentation; }

    public static void applyCoinBalanceSync(long copper, int riskPct, boolean silentInitial) {
        long clamped = Math.max(0L, copper);
        if (!silentInitial && clamped != carriedCopper) {
            lastCoinDeltaCopper = clamped - carriedCopper;
            lastCoinChangeMs = Util.getMillis();
        }
        carriedCopper = clamped;
        unbankedRiskPercent = Math.max(0, Math.min(100, riskPct));
    }

    public static void triggerLockPulse() {
        lastLockPulseMs = Util.getMillis();
    }

    public static void updateCurrentBiome(BiomeTierResolver.BiomePresentation presentation, boolean isDanger) {
        currentBiomePresentation = presentation;
        currentlyInDangerBiome = isDanger;
    }

    public static Map<String, Integer> getBiomeOverrides() {
        return Collections.unmodifiableMap(biomeOverrides);
    }

    public static void showBiomeBanner(BiomeTierResolver.BiomePresentation pres, boolean isDanger) {
        if (!SynotaConfig.CLIENT.enableBiomeBanners.get()) return;
        long durMs = Math.round(SynotaConfig.CLIENT.biomeBannerDurationSeconds.get() * 1000.0);
        currentBiomeBanner = new ActiveBiomeBanner(
                pres.biomeName(),
                pres.regionLabel(),
                pres.flavorTag(),
                pres.tier(),
                pres.primaryRgb(),
                pres.accentRgb(),
                pres.titleRgb(),
                isDanger,
                Util.getMillis(),
                durMs
        );
        playBiomeArrivalAudio(isDanger ? BiomeTierResolver.SoundProfile.DANGER : pres.soundProfile(), pres.tier().level);
    }

    /**
     * Backwards-compatible overload used for /synota banner ... biome previews.
     */
    public static void showBiomeBanner(String biomeName, String regionTag, FrontierTier biomeTier, boolean isDanger) {
        BiomeTierResolver.BiomePresentation pres = new BiomeTierResolver.BiomePresentation(
                biomeTier,
                biomeName,
                regionTag.isEmpty() ? "Frontier Wilds" : regionTag,
                biomeTier.displayName,
                biomeTier.primaryRgb,
                biomeTier.accentRgb,
                biomeTier.titleRgb,
                isDanger ? BiomeTierResolver.SoundProfile.DANGER
                        : (biomeTier.level >= 4 ? BiomeTierResolver.SoundProfile.ABYSSAL_VOID
                        : (biomeTier.level == 3 ? BiomeTierResolver.SoundProfile.SCORCHED_NETHER
                        : (biomeTier.level == 2 ? BiomeTierResolver.SoundProfile.CELESTIAL_AETHER
                        : BiomeTierResolver.SoundProfile.FRONTIER)))
        );
        showBiomeBanner(pres, isDanger);
    }

    public static ActiveBiomeBanner getActiveBiomeBanner(long nowMs) {
        if (currentBiomeBanner == null) return null;
        if (nowMs - currentBiomeBanner.startMs() > currentBiomeBanner.durationMs()) {
            currentBiomeBanner = null;
            return null;
        }
        return currentBiomeBanner;
    }

    public static void pushMilestoneBanner(ShowBannerPacket.Style style, int tierLevel, String title, String subtitle) {
        FrontierTier tier = FrontierTier.byLevel(tierLevel);
        // Route BIOME_PREVIEW cleanly through the Valheim Biome Banner renderer!
        if (style == ShowBannerPacket.Style.BIOME_PREVIEW) {
            boolean danger = tier.level > partyTier;
            showBiomeBanner(title, subtitle, tier, danger);
            return;
        }
        if (!SynotaConfig.CLIENT.enableMilestoneFanfare.get()) return;
        long durMs = (style == ShowBannerPacket.Style.BOSS_TRIUMPH || style == ShowBannerPacket.Style.MILESTONE) ? 5800L : 4600L;
        milestoneQueue.addLast(new ActiveMilestoneBanner(style, tier, title, subtitle, 0L, durMs));
    }

    public static ActiveMilestoneBanner getActiveMilestone(long nowMs) {
        if (currentMilestone != null && nowMs - currentMilestone.startMs() > currentMilestone.durationMs()) {
            currentMilestone = null;
        }
        if (currentMilestone == null && !milestoneQueue.isEmpty()) {
            ActiveMilestoneBanner next = milestoneQueue.removeFirst();
            currentMilestone = new ActiveMilestoneBanner(
                    next.style(), next.tier(), next.title(), next.subtitle(), nowMs, next.durationMs()
            );
            playMilestoneAudio(currentMilestone.style(), currentMilestone.tier().level);
        }
        return currentMilestone;
    }

    public static void pushToast(ShowToastPacket.Kind kind, String title, String subtitle) {
        if (!SynotaConfig.CLIENT.enableToasts.get()) return;
        long now = Util.getMillis();
        long dur = (kind == ShowToastPacket.Kind.DEATH_STAKES) ? 6800L : 4800L;
        int maxVisible = SynotaConfig.CLIENT.maxVisibleToasts.get();

        synchronized (activeToasts) {
            // Deduplicate identical active LOCKED / INFO toasts so rapid clicks pulse instead of stacking spam
            if (kind == ShowToastPacket.Kind.LOCKED || kind == ShowToastPacket.Kind.INFO) {
                for (ActiveToast existing : activeToasts) {
                    if (existing.kind() == kind && existing.title().equals(title) && existing.subtitle().equals(subtitle)) {
                        existing.refresh(now);
                        if (kind == ShowToastPacket.Kind.LOCKED) {
                            triggerLockPulse();
                            scheduleSound(SoundEvents.CHAIN_BREAK, 0.80f, 0.30f, 0);
                        }
                        return;
                    }
                }
            }
            while (activeToasts.size() >= maxVisible) {
                activeToasts.remove(0);
            }
            activeToasts.add(new ActiveToast(kind, title, subtitle, now, dur));
        }

        switch (kind) {
            case UNLOCK -> {
                scheduleSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.18f, 0.42f, 0);
                scheduleSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.42f, 0.36f, 4);
            }
            case LOCKED -> {
                triggerLockPulse();
                scheduleSound(SoundEvents.CHAIN_BREAK, 0.76f, 0.42f, 0);
                scheduleSound(SoundEvents.NOTE_BLOCK_BASS.value(), 0.62f, 0.28f, 2);
            }
            case DEATH_STAKES -> {
                scheduleSound(SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 0.74f, 0.48f, 0);
                scheduleSound(SoundEvents.BELL_BLOCK, 0.56f, 0.32f, 5);
            }
            case INFO -> scheduleSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.15f, 0.32f, 0);
        }
    }

    public static List<ActiveToast> snapshotToasts(long nowMs) {
        synchronized (activeToasts) {
            activeToasts.removeIf(t -> nowMs - t.startMs() > t.durationMs());
            return List.copyOf(activeToasts);
        }
    }

    private static void playBiomeArrivalAudio(BiomeTierResolver.SoundProfile profile, int tierLevel) {
        switch (profile) {
            case DANGER -> {
                // Subtle, moody low crystalline chime (replaces jarring loud bell; toggleable via enableDangerBiomeSound)
                if (SynotaConfig.CLIENT.enableDangerBiomeSound.get()) {
                    scheduleSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.72f, 0.26f, 0);
                }
            }
            case CELESTIAL_AETHER -> {
                scheduleSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.16f, 0.34f, 0);
                scheduleSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.44f, 0.26f, 5);
            }
            case SCORCHED_NETHER -> {
                scheduleSound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.68f, 0.28f, 0);
                scheduleSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.74f, 0.24f, 5);
            }
            case SOUL_NETHER -> {
                scheduleSound(SoundEvents.SOUL_ESCAPE, 0.92f, 0.34f, 0);
                scheduleSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.76f, 0.22f, 4);
            }
            case TOXIC_NETHER -> {
                scheduleSound(SoundEvents.BREWING_STAND_BREW, 0.86f, 0.28f, 0);
                scheduleSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.84f, 0.24f, 4);
            }
            case CRYSTAL_VOID -> {
                scheduleSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.24f, 0.30f, 0);
                scheduleSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.52f, 0.26f, 4);
                scheduleSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.80f, 0.20f, 8);
            }
            case ABYSSAL_VOID -> {
                scheduleSound(SoundEvents.END_PORTAL_FRAME_FILL, 0.72f, 0.32f, 0);
                scheduleSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.68f, 0.24f, 6);
            }
            case HOMESTEAD -> scheduleSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.92f, 0.30f, 0);
            case FRONTIER -> {
                float base = 0.96f + tierLevel * 0.05f;
                scheduleSound(SoundEvents.AMETHYST_BLOCK_CHIME, base, 0.32f, 0);
                scheduleSound(SoundEvents.AMETHYST_BLOCK_CHIME, base * 1.24f, 0.22f, 5);
            }
        }
    }

    private static void playMilestoneAudio(ShowBannerPacket.Style style, int tierLevel) {
        switch (style) {
            case MILESTONE -> {
                float pitch = 0.96f + Math.min(5, tierLevel) * 0.03f;
                scheduleSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, pitch, 0.65f, 0);
                scheduleSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.15f + tierLevel * 0.04f, 0.36f, 5);
                scheduleSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.32f + tierLevel * 0.05f, 0.42f, 10);
            }
            case BOSS_TRIUMPH -> {
                scheduleSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.86f, 0.72f, 0);
                scheduleSound(SoundEvents.BEACON_ACTIVATE, 1.08f, 0.44f, 4);
                scheduleSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.42f, 0.42f, 10);
            }
            case DANGER_WARNING -> {
                scheduleSound(SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 0.72f, 0.44f, 0);
                scheduleSound(SoundEvents.BELL_BLOCK, 0.56f, 0.48f, 4);
                scheduleSound(SoundEvents.BELL_BLOCK, 0.48f, 0.36f, 11);
            }
            case BIOME_PREVIEW -> scheduleSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.02f, 0.40f, 0);
        }
    }

    public static void scheduleSound(SoundEvent sound, float pitch, float volume, int delayTicks) {
        if (!SynotaConfig.CLIENT.enableHudSounds.get()) return;
        float scaledVol = (float) (volume * SynotaConfig.CLIENT.hudSoundVolume.get());
        if (scaledVol <= 0.005f) return;

        if (delayTicks <= 0) {
            playUiSoundNow(sound, pitch, scaledVol);
        } else {
            synchronized (scheduledSounds) {
                scheduledSounds.add(new ScheduledSound(sound, pitch, scaledVol, delayTicks));
            }
        }
    }

    private static void playUiSoundNow(SoundEvent sound, float pitch, float volume) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSoundManager() != null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        synchronized (scheduledSounds) {
            if (scheduledSounds.isEmpty()) return;
            Iterator<ScheduledSound> it = scheduledSounds.iterator();
            while (it.hasNext()) {
                ScheduledSound s = it.next();
                s.ticksRemaining--;
                if (s.ticksRemaining <= 0) {
                    playUiSoundNow(s.sound, s.pitch, s.volume);
                    it.remove();
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        partyTier = 0;
        techTier = 0;
        magicTier = 0;
        hasReceivedInitialSync = false;
        lastTierUpMs = 0L;
        lastLockPulseMs = 0L;
        carriedCopper = 0L;
        unbankedRiskPercent = 35;
        lastCoinDeltaCopper = 0L;
        lastCoinChangeMs = 0L;
        currentBiomePresentation = null;
        currentlyInDangerBiome = false;
        biomeOverrides.clear();
        currentBiomeBanner = null;
        currentMilestone = null;
        milestoneQueue.clear();
        synchronized (activeToasts) {
            activeToasts.clear();
        }
        synchronized (scheduledSounds) {
            scheduledSounds.clear();
        }
        ClientBiomeTracker.reset();
    }
}
