package com.synota.core.config;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

public final class SynotaConfig {
    public static final ModConfigSpec CLIENT_SPEC;
    public static final Client CLIENT;

    public static final ModConfigSpec SERVER_SPEC;
    public static final Server SERVER;

    static {
        ModConfigSpec.Builder clientBuilder = new ModConfigSpec.Builder();
        CLIENT = new Client(clientBuilder);
        CLIENT_SPEC = clientBuilder.build();

        ModConfigSpec.Builder serverBuilder = new ModConfigSpec.Builder();
        SERVER = new Server(serverBuilder);
        SERVER_SPEC = serverBuilder.build();
    }

    private SynotaConfig() {}

    public enum CrestPosition {
        TOP_LEFT,
        BOTTOM_LEFT,
        TOP_RIGHT,
        BOTTOM_RIGHT
    }

    public enum CoinHudMode {
        AUTO,
        ALWAYS,
        OFF
    }

    public static final class Client {
        public final ModConfigSpec.BooleanValue enableBiomeBanners;
        public final ModConfigSpec.BooleanValue enableMilestoneFanfare;
        public final ModConfigSpec.BooleanValue enableTierCrestHud;
        public final ModConfigSpec.BooleanValue enableGuildSummaryDrawer;
        public final ModConfigSpec.EnumValue<CoinHudMode> coinHudMode;
        public final ModConfigSpec.BooleanValue enableToasts;
        public final ModConfigSpec.BooleanValue enableLockedItemHud;
        public final ModConfigSpec.BooleanValue suppressDuplicateLockChat;
        public final ModConfigSpec.BooleanValue enableTitleWatermark;
        public final ModConfigSpec.BooleanValue enableHudSounds;
        public final ModConfigSpec.BooleanValue enableDangerBiomeSound;
        public final ModConfigSpec.DoubleValue hudSoundVolume;
        public final ModConfigSpec.DoubleValue biomeBannerDurationSeconds;
        public final ModConfigSpec.IntValue biomeBannerYOffset;
        public final ModConfigSpec.IntValue biomeReannounceCooldownSeconds;
        public final ModConfigSpec.BooleanValue suppressMinorRiverBanners;
        public final ModConfigSpec.EnumValue<CrestPosition> tierCrestPosition;
        public final ModConfigSpec.IntValue tierCrestXOffset;
        public final ModConfigSpec.IntValue tierCrestYOffset;
        public final ModConfigSpec.IntValue maxVisibleToasts;
        public final ModConfigSpec.BooleanValue autoOpenSkillDraftOnLevelUp;
        public final ModConfigSpec.BooleanValue enableSkillHudOverlays;
        public final ModConfigSpec.BooleanValue enableDioramaChunkThrottle;
        public final ModConfigSpec.DoubleValue dioramaTickBudgetMs;
        public final ModConfigSpec.DoubleValue dioramaFastFlightBudgetMs;
        public final ModConfigSpec.IntValue dioramaMaxSnapshotsPerTick;
        public final ModConfigSpec.IntValue dioramaFastFlightMaxSnapshotsPerTick;
        public final ModConfigSpec.IntValue dioramaFastFlightSkipChunkRadius;
        public final ModConfigSpec.IntValue dioramaMaxBakerThreads;
        public final ModConfigSpec.BooleanValue enableRoxyFastSectionClone;
        public final ModConfigSpec.IntValue distantPlayerRenderDistance;

        Client(ModConfigSpec.Builder builder) {
            builder.push("hud");
            enableBiomeBanners = builder
                    .comment("Show animated Valheim-style Biome & Tier entry banners when entering new regions.")
                    .define("enableBiomeBanners", true);
            enableMilestoneFanfare = builder
                    .comment("Show animated center-screen Frontier Guild banners for Tier unlocks, Sealed Portals, and Boss triumphs.")
                    .define("enableMilestoneFanfare", true);
            enableTierCrestHud = builder
                    .comment("Show the compact Frontier Guild Tier Crest medallion (with Tech/Magic pips and danger indicator) on screen.")
                    .define("enableTierCrestHud", true);
            enableGuildSummaryDrawer = builder
                    .comment("Show the expandable Frontier Guild Summary Drawer on Pause Screen and when hovering the Tier Crest in Inventory/Container screens (zero extra keybinds).")
                    .define("enableGuildSummaryDrawer", true);
            coinHudMode = builder
                    .comment("Display mode for the live Terraria Coin HUD counter (AUTO = fades in for 5.5s on coin changes & always shows in Inventory/Market screens; ALWAYS = persistent; OFF = disabled).")
                    .defineEnum("coinHudMode", CoinHudMode.AUTO);
            enableToasts = builder
                    .comment("Show animated slide-in Frontier Guild notification toast cards.")
                    .define("enableToasts", true);
            enableLockedItemHud = builder
                    .comment("Show a compact Frontier lock pill above the hotbar when holding an under-tiered item and promote AStages lock messages to HUD feedback.")
                    .define("enableLockedItemHud", true);
            suppressDuplicateLockChat = builder
                    .comment("Suppress raw duplicate 'Locked' / 'Portal is sealed' system chat lines when promoted into a Frontier HUD Toast or Banner.")
                    .define("suppressDuplicateLockChat", true);
            enableTitleWatermark = builder
                    .comment("Legacy option (unused): the title screen crest badge was removed to avoid overlapping the title logo.")
                    .define("enableTitleWatermark", false);
            enableHudSounds = builder
                    .comment("Play subtle atmospheric chimes and chords when Biome Banners, Milestones, or Toasts trigger.")
                    .define("enableHudSounds", true);
            enableDangerBiomeSound = builder
                    .comment("Play a subtle low atmospheric chime when entering a biome above your current Party Tier (set false for silence).")
                    .define("enableDangerBiomeSound", true);
            hudSoundVolume = builder
                    .comment("Master volume multiplier for Synota Core HUD audio cues (0.0 = mute, 1.0 = default, 2.0 = loud).")
                    .defineInRange("hudSoundVolume", 1.0, 0.0, 2.0);
            biomeBannerDurationSeconds = builder
                    .comment("Total duration (in seconds) that a Biome Entry Banner stays visible.")
                    .defineInRange("biomeBannerDurationSeconds", 4.6, 2.0, 10.0);
            biomeBannerYOffset = builder
                    .comment("Vertical offset (pixels from top of screen) for the Biome Entry Banner.")
                    .defineInRange("biomeBannerYOffset", 24, 6, 120);
            biomeReannounceCooldownSeconds = builder
                    .comment("Cooldown (seconds) before re-announcing the same safe biome when crossing borders back and forth (bypassed on dimension change or danger biomes).")
                    .defineInRange("biomeReannounceCooldownSeconds", 45, 0, 300);
            suppressMinorRiverBanners = builder
                    .comment("Avoid interrupting exploration with banners when briefly crossing narrow rivers or beaches.")
                    .define("suppressMinorRiverBanners", true);
            tierCrestPosition = builder
                    .comment("Corner position for the compact Frontier Tier Crest (TOP_LEFT stays clear of most minimaps).")
                    .defineEnum("tierCrestPosition", CrestPosition.TOP_LEFT);
            tierCrestXOffset = builder
                    .comment("Additional horizontal pixel offset for the Tier Crest (positive moves right, negative moves left).")
                    .defineInRange("tierCrestXOffset", 0, -200, 200);
            tierCrestYOffset = builder
                    .comment("Additional vertical pixel offset for the Tier Crest (positive moves down, negative moves up).")
                    .defineInRange("tierCrestYOffset", 0, -200, 200);
            maxVisibleToasts = builder
                    .comment("Maximum number of Frontier Guild toast cards stacked on screen simultaneously.")
                    .defineInRange("maxVisibleToasts", 3, 1, 5);
            autoOpenSkillDraftOnLevelUp = builder
                    .comment("If true, automatically opens the 3-card Roguelike Combat Mastery draft screen on level-up. Default false keeps combat uninterrupted (use K to open queued drafts).")
                    .define("autoOpenSkillDraftOnLevelUp", false);
            enableSkillHudOverlays = builder
                    .comment("Show the Pending Skill Draft indicator pill and Equipped Active Ability cooldown slots beside the hotbar.")
                    .define("enableSkillHudOverlays", true);
            builder.pop();

            builder.push("performance");
            enableDioramaChunkThrottle = builder
                    .comment("Apply a per-tick time budget and flight-speed cap to Diorama minimap chunk snapshotting to eliminate Render thread spikes during rapid travel.")
                    .define("enableDioramaChunkThrottle", true);
            dioramaTickBudgetMs = builder
                    .comment("Maximum milliseconds per client tick Diorama may spend snapshotting queued chunks during normal movement.")
                    .defineInRange("dioramaTickBudgetMs", 1.5, 0.25, 10.0);
            dioramaFastFlightBudgetMs = builder
                    .comment("Maximum milliseconds per client tick Diorama may spend snapshotting queued chunks while flying faster than 15 blocks/s.")
                    .defineInRange("dioramaFastFlightBudgetMs", 1.0, 0.25, 10.0);
            dioramaMaxSnapshotsPerTick = builder
                    .comment("Maximum number of Diorama chunk snapshots processed per client tick during normal movement (Diorama default is 24).")
                    .defineInRange("dioramaMaxSnapshotsPerTick", 8, 1, 24);
            dioramaFastFlightMaxSnapshotsPerTick = builder
                    .comment("Maximum number of Diorama chunk snapshots processed per client tick while flying faster than 15 blocks/s.")
                    .defineInRange("dioramaFastFlightMaxSnapshotsPerTick", 4, 1, 24);
            dioramaFastFlightSkipChunkRadius = builder
                    .comment("While moving faster than 15 blocks/s, defer immediate Diorama scheduling for chunks beyond this Chebyshev chunk radius (0 = disable distance deferral; Diorama's 2s sweep still fills chunks once you slow down).")
                    .defineInRange("dioramaFastFlightSkipChunkRadius", 6, 0, 32);
            dioramaMaxBakerThreads = builder
                    .comment("Cap Diorama's background tile-baker thread pool size to reduce CPU contention and Windows commit pressure (0 = auto hardware cap: 1 thread on <=16 GB RAM or <=8 CPU threads, 2 threads on >16 GB RAM & >8 threads; 1-4 = manual cap).")
                    .defineInRange("dioramaMaxBakerThreads", 0, 0, 4);
            enableRoxyFastSectionClone = builder
                    .comment("Use fast zero-recalc PalettedContainer.copy() for Roxy/Voxy chunk-section snapshots instead of Netty FriendlyByteBuf serialization + 4096-block recount (~7.5% Render thread win during flight).")
                    .define("enableRoxyFastSectionClone", true);
            distantPlayerRenderDistance = builder
                    .comment("Maximum client render and nametag distance (in blocks) for other players beyond loaded chunks so you can watch distant friends moving across Voxy/Roxy landscapes (0 = vanilla render distance only).")
                    .defineInRange("distantPlayerRenderDistance", 2048, 0, 4096);
            builder.pop();
        }
    }

    public static final class Server {
        public final ModConfigSpec.BooleanValue enableSelectiveDeathStakes;
        public final ModConfigSpec.IntValue unbankedCoinLossPercent;
        public final ModConfigSpec.IntValue guildRecoveryFeePercent;
        public final ModConfigSpec.BooleanValue dropLostCoinsPhysically;
        public final ModConfigSpec.BooleanValue glowScatteredCoins;
        public final ModConfigSpec.BooleanValue riskWalletCoins;
        public final ModConfigSpec.BooleanValue keepWalletsSoulbound;
        public final ModConfigSpec.BooleanValue protectSoulboundItems;
        public final ModConfigSpec.BooleanValue sendRespawnStakesReport;

        public final ModConfigSpec.BooleanValue enableWalletAutoCondense;

        public final ModConfigSpec.BooleanValue enableLockedOreBreakFeedback;
        public final ModConfigSpec.IntValue lockedOreHintCooldownSeconds;
        public final ModConfigSpec.BooleanValue enableStructureDiscoveryBanners;

        public final ModConfigSpec.BooleanValue enableCoopDownedAlerts;
        public final ModConfigSpec.IntValue coopDownedAlertRadius;
        public final ModConfigSpec.BooleanValue enableCoopBossLootSharing;
        public final ModConfigSpec.BooleanValue enableCoopBossScaling;
        public final ModConfigSpec.DoubleValue coopBossHpPerExtraPlayer;
        public final ModConfigSpec.DoubleValue coopBossDamagePerExtraPlayer;
        public final ModConfigSpec.IntValue coopBossScalingRadius;
        public final ModConfigSpec.IntValue coopBossMaxScaledPlayers;
        public final ModConfigSpec.IntValue distantPlayerVisibilityRange;

        public final ModConfigSpec.ConfigValue<List<? extends String>> customBiomeTierOverrides;

        Server(ModConfigSpec.Builder builder) {
            builder.push("death_stakes");
            enableSelectiveDeathStakes = builder
                    .comment("Enable Selective Death Stakes (unbanked coin risk + soulbound relic/wallet protection, compatible with PlayerRevive & Corpse).")
                    .define("enableSelectiveDeathStakes", true);
            unbankedCoinLossPercent = builder
                    .comment("Percentage of total unbanked coins (loose + coin piles/blocks + wallets) put at risk on full death. Banked ATM savings are 100% safe.")
                    .defineInRange("unbankedCoinLossPercent", 35, 0, 100);
            guildRecoveryFeePercent = builder
                    .comment("Percentage of the risked coins claimed as a permanent Frontier Recovery Toll; the remainder scatters physically at the death site.")
                    .defineInRange("guildRecoveryFeePercent", 15, 0, 100);
            dropLostCoinsPhysically = builder
                    .comment("If true, non-tolled risked coins scatter physically on the ground around your body so you or teammates can grab them mid-fight.")
                    .define("dropLostCoinsPhysically", true);
            glowScatteredCoins = builder
                    .comment("If true, physically scattered death-stakes coins emit a subtle glowing outline so players can spot them in dark arenas.")
                    .define("glowScatteredCoins", true);
            riskWalletCoins = builder
                    .comment("If true, unbanked coins stored inside carried or equipped Lightman's Currency wallets are included in death-stakes coin risk (skipped automatically if Lightman's coinDropPercent gamerule > 0).")
                    .define("riskWalletCoins", true);
            keepWalletsSoulbound = builder
                    .comment("If true, Lightman's Currency wallet items remain soulbound across death (both carried in inventory and equipped in the wallet slot), while unbanked coins inside still respect death stakes.")
                    .define("keepWalletsSoulbound", true);
            protectSoulboundItems = builder
                    .comment("If true, items in #synota:soulbound, with custom_data 'synota_soulbound: 1b', or with a Soulbound enchantment stay in your inventory across death.")
                    .define("protectSoulboundItems", true);
            sendRespawnStakesReport = builder
                    .comment("Show an animated Frontier Death Stakes toast upon respawning summarizing coins scattered/tolled and soulbound items kept.")
                    .define("sendRespawnStakesReport", true);
            builder.pop();

            builder.push("economy");
            enableWalletAutoCondense = builder
                    .comment("Automatically condense 100:1 Terraria coin chains (Copper -> Silver -> Gold -> Platinum) inside carried and equipped Lightman's Currency wallets.")
                    .define("enableWalletAutoCondense", true);
            builder.pop();

            builder.push("progression");
            enableLockedOreBreakFeedback = builder
                    .comment("When an under-tiered player breaks a disguised tier-locked ore vein (#synota:tier_1_ores .. tier_4_ores), show a subtle rate-limited Frontier Toast explaining why it crumbled to stone.")
                    .define("enableLockedOreBreakFeedback", true);
            lockedOreHintCooldownSeconds = builder
                    .comment("Minimum seconds between disguised locked-ore break hints per player & tier.")
                    .defineInRange("lockedOreHintCooldownSeconds", 45, 5, 300);
            enableStructureDiscoveryBanners = builder
                    .comment("Show a one-time Valheim-style discovery banner when a player first enters a major boss citadel or signature landmark.")
                    .define("enableStructureDiscoveryBanners", true);
            builder.pop();

            builder.push("coop");
            enableCoopDownedAlerts = builder
                    .comment("Alert nearby teammates with a directional HUD toast when a player goes downed via PlayerRevive.")
                    .define("enableCoopDownedAlerts", true);
            coopDownedAlertRadius = builder
                    .comment("Maximum block radius in the same dimension to alert teammates when a player is downed (0 = entire dimension).")
                    .defineInRange("coopDownedAlertRadius", 256, 0, 2048);
            enableCoopBossLootSharing = builder
                    .comment("When multiple players fight a boss together, roll an independent personal boss loot share for each additional participating teammate.")
                    .define("enableCoopBossLootSharing", true);
            enableCoopBossScaling = builder
                    .comment("Enable light proximity-based co-op boss scaling when multiple alive survival players fight a boss together.")
                    .define("enableCoopBossScaling", true);
            coopBossHpPerExtraPlayer = builder
                    .comment("Fractional bonus Max HP added to a boss for each additional nearby player beyond the first (0.45 = +45% HP per extra player).")
                    .defineInRange("coopBossHpPerExtraPlayer", 0.45, 0.0, 2.0);
            coopBossDamagePerExtraPlayer = builder
                    .comment("Fractional outgoing damage bonus added to a boss for each additional nearby player beyond the first (0.08 = +8% damage per extra player).")
                    .defineInRange("coopBossDamagePerExtraPlayer", 0.08, 0.0, 1.0);
            coopBossScalingRadius = builder
                    .comment("Block radius around an engaged boss within which alive survival players count toward co-op boss scaling.")
                    .defineInRange("coopBossScalingRadius", 48, 16, 128);
            coopBossMaxScaledPlayers = builder
                    .comment("Maximum number of nearby players counted toward co-op boss scaling (default 6 -> max 3.25x HP & 1.40x damage).")
                    .defineInRange("coopBossMaxScaledPlayers", 6, 2, 16);
            distantPlayerVisibilityRange = builder
                    .comment("Maximum horizontal distance (in blocks) at which other players (and their mounts) remain entity-tracked across unloaded chunks so friends can be seen moving around far away (0 = vanilla tracking range).")
                    .defineInRange("distantPlayerVisibilityRange", 2048, 0, 4096);
            builder.pop();

            builder.push("biome_tiers");
            customBiomeTierOverrides = builder
                    .comment("Optional manual biome tier overrides formatted as 'namespace:biome_path=tier' or wildcard 'namespace:*=tier' (tier 0-5). Example: 'terralith:volcanic_crater=2'.")
                    .defineListAllowEmpty(
                            "customBiomeTierOverrides",
                            List::of,
                            () -> "",
                            o -> o instanceof String s && s.contains("=")
                    );
            builder.pop();
        }
    }
}
