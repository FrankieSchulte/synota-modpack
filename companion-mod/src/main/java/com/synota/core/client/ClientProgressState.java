package com.synota.core.client;

import com.synota.core.SynotaCore;
import com.synota.core.config.SynotaConfig;
import com.synota.core.network.ShowBannerPacket;
import com.synota.core.network.ShowToastPacket;
import com.synota.core.progression.FrontierTier;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side state for synced player progression, Valheim-style Biome Banners,
 * Milestone Fanfare queue, and Frontier Guild Toast cards.
 */
@Mod.EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
public final class ClientProgressState {
    private static volatile int partyTier = 0;
    private static volatile int techTier = 0;
    private static volatile int magicTier = 0;
    private static final Map<String, Integer> biomeOverrides = new ConcurrentHashMap<>();

    private static ActiveBiomeBanner currentBiomeBanner = null;
    private static final Deque<ActiveMilestoneBanner> milestoneQueue = new ArrayDeque<>();
    private static ActiveMilestoneBanner currentMilestone = null;
    private static final List<ActiveToast> activeToasts = new ArrayList<>();

    public record ActiveBiomeBanner(
            String biomeName,
            String regionTag,
            FrontierTier biomeTier,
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

    public record ActiveToast(
            ShowToastPacket.Kind kind,
            String title,
            String subtitle,
            long startMs,
            long durationMs
    ) {}

    private ClientProgressState() {}

    public static void applyServerSync(int party, int tech, int magic, Map<String, Integer> overrides) {
        partyTier = Math.max(0, Math.min(5, party));
        techTier = Math.max(0, Math.min(4, tech));
        magicTier = Math.max(0, Math.min(4, magic));
        biomeOverrides.clear();
        if (overrides != null) {
            biomeOverrides.putAll(overrides);
        }
    }

    public static int getPartyTier() {
        return partyTier;
    }

    public static int getTechTier() {
        return techTier;
    }

    public static int getMagicTier() {
        return magicTier;
    }

    public static Map<String, Integer> getBiomeOverrides() {
        return Collections.unmodifiableMap(biomeOverrides);
    }

    public static void showBiomeBanner(String biomeName, String regionTag, FrontierTier biomeTier, boolean isDanger) {
        if (!SynotaConfig.CLIENT.enableBiomeBanners.get()) return;
        long durMs = Math.round(SynotaConfig.CLIENT.biomeBannerDurationSeconds.get() * 1000.0);
        currentBiomeBanner = new ActiveBiomeBanner(biomeName, regionTag, biomeTier, isDanger, Util.getMillis(), durMs);

        if (isDanger) {
            playUiSound(SoundEvents.BELL_BLOCK, 0.62f, 0.35f);
        } else {
            playUiSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.92f + biomeTier.level * 0.06f, 0.38f);
        }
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
        if (!SynotaConfig.CLIENT.enableMilestoneFanfare.get()) return;
        FrontierTier tier = FrontierTier.byLevel(tierLevel);
        long durMs = (style == ShowBannerPacket.Style.BOSS_TRIUMPH || style == ShowBannerPacket.Style.MILESTONE) ? 5600L : 4400L;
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
            switch (currentMilestone.style()) {
                case MILESTONE -> playUiSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 0.65f);
                case BOSS_TRIUMPH -> {
                    playUiSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.85f, 0.72f);
                    playUiSound(SoundEvents.BEACON_ACTIVATE, 1.15f, 0.40f);
                }
                case DANGER_WARNING -> playUiSound(SoundEvents.BELL_BLOCK, 0.58f, 0.50f);
                case BIOME_PREVIEW -> playUiSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 0.45f);
            }
        }
        return currentMilestone;
    }

    public static void pushToast(ShowToastPacket.Kind kind, String title, String subtitle) {
        long now = Util.getMillis();
        long dur = (kind == ShowToastPacket.Kind.DEATH_STAKES) ? 6500L : 4600L;
        synchronized (activeToasts) {
            if (activeToasts.size() >= 3) {
                activeToasts.remove(0);
            }
            activeToasts.add(new ActiveToast(kind, title, subtitle, now, dur));
        }
        switch (kind) {
            case UNLOCK -> playUiSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.25f, 0.45f);
            case LOCKED -> playUiSound(SoundEvents.CHAIN_BREAK, 0.75f, 0.40f);
            case DEATH_STAKES -> playUiSound(SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 0.75f, 0.45f);
            case INFO -> playUiSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.15f, 0.30f);
        }
    }

    public static List<ActiveToast> snapshotToasts(long nowMs) {
        synchronized (activeToasts) {
            activeToasts.removeIf(t -> nowMs - t.startMs() > t.durationMs());
            return List.copyOf(activeToasts);
        }
    }

    private static void playUiSound(SoundEvent sound, float pitch, float volume) {
        if (!SynotaConfig.CLIENT.enableHudSounds.get()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSoundManager() != null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        partyTier = 0;
        techTier = 0;
        magicTier = 0;
        biomeOverrides.clear();
        currentBiomeBanner = null;
        currentMilestone = null;
        milestoneQueue.clear();
        synchronized (activeToasts) {
            activeToasts.clear();
        }
        ClientBiomeTracker.reset();
    }
}
