package com.synota.core.config;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

public final class SynotaConfig {
    public static final ForgeConfigSpec CLIENT_SPEC;
    public static final Client CLIENT;

    public static final ForgeConfigSpec SERVER_SPEC;
    public static final Server SERVER;

    static {
        ForgeConfigSpec.Builder clientBuilder = new ForgeConfigSpec.Builder();
        CLIENT = new Client(clientBuilder);
        CLIENT_SPEC = clientBuilder.build();

        ForgeConfigSpec.Builder serverBuilder = new ForgeConfigSpec.Builder();
        SERVER = new Server(serverBuilder);
        SERVER_SPEC = serverBuilder.build();
    }

    private SynotaConfig() {}

    public enum CrestPosition {
        TOP_LEFT,
        BOTTOM_LEFT
    }

    public static final class Client {
        public final ForgeConfigSpec.BooleanValue enableBiomeBanners;
        public final ForgeConfigSpec.BooleanValue enableMilestoneFanfare;
        public final ForgeConfigSpec.BooleanValue enableTierCrestHud;
        public final ForgeConfigSpec.BooleanValue enableTitleWatermark;
        public final ForgeConfigSpec.BooleanValue enableHudSounds;
        public final ForgeConfigSpec.DoubleValue biomeBannerDurationSeconds;
        public final ForgeConfigSpec.IntValue biomeBannerYOffset;
        public final ForgeConfigSpec.EnumValue<CrestPosition> tierCrestPosition;

        Client(ForgeConfigSpec.Builder builder) {
            builder.push("hud");
            enableBiomeBanners = builder
                    .comment("Show animated Valheim-style Biome & Tier entry banners when entering new regions.")
                    .define("enableBiomeBanners", true);
            enableMilestoneFanfare = builder
                    .comment("Show animated center-screen Frontier Guild banners for Tier unlocks and Boss triumphs.")
                    .define("enableMilestoneFanfare", true);
            enableTierCrestHud = builder
                    .comment("Show the compact Frontier Guild Tier Crest medallion on screen.")
                    .define("enableTierCrestHud", true);
            enableTitleWatermark = builder
                    .comment("Show the Frontier Guild pack badge on the Minecraft title screen.")
                    .define("enableTitleWatermark", true);
            enableHudSounds = builder
                    .comment("Play atmospheric harmonic chimes when Biome Banners, Milestones, or Toasts trigger.")
                    .define("enableHudSounds", true);
            biomeBannerDurationSeconds = builder
                    .comment("Total duration (in seconds) that a Biome Entry Banner stays visible.")
                    .defineInRange("biomeBannerDurationSeconds", 4.6, 2.0, 10.0);
            biomeBannerYOffset = builder
                    .comment("Vertical offset (pixels from top of screen) for the Biome Entry Banner.")
                    .defineInRange("biomeBannerYOffset", 24, 6, 120);
            tierCrestPosition = builder
                    .comment("Corner position for the compact Frontier Tier Crest (TOP_LEFT stays clear of minimap).")
                    .defineEnum("tierCrestPosition", CrestPosition.TOP_LEFT);
            builder.pop();
        }
    }

    public static final class Server {
        public final ForgeConfigSpec.BooleanValue enableSelectiveDeathStakes;
        public final ForgeConfigSpec.IntValue unbankedCoinLossPercent;
        public final ForgeConfigSpec.IntValue guildRecoveryFeePercent;
        public final ForgeConfigSpec.BooleanValue dropLostCoinsPhysically;
        public final ForgeConfigSpec.BooleanValue protectSoulboundItems;
        public final ForgeConfigSpec.BooleanValue sendRespawnStakesReport;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> customBiomeTierOverrides;

        Server(ForgeConfigSpec.Builder builder) {
            builder.push("death_stakes");
            enableSelectiveDeathStakes = builder
                    .comment("Enable Selective Death Stakes (unbanked coin risk + soulbound relic protection, compatible with PlayerRevive & Corpse).")
                    .define("enableSelectiveDeathStakes", true);
            unbankedCoinLossPercent = builder
                    .comment("Percentage of loose unbanked coins carried in inventory that are put at risk on full death (banked ATM savings are 100% safe).")
                    .defineInRange("unbankedCoinLossPercent", 35, 0, 100);
            guildRecoveryFeePercent = builder
                    .comment("Percentage of the risked coins claimed as a permanent Frontier Recovery Toll; the remainder scatters physically at the death site.")
                    .defineInRange("guildRecoveryFeePercent", 15, 0, 100);
            dropLostCoinsPhysically = builder
                    .comment("If true, non-tolled risked coins scatter physically on the ground around your body so you or teammates can grab them mid-fight.")
                    .define("dropLostCoinsPhysically", true);
            protectSoulboundItems = builder
                    .comment("If true, items in #synota:soulbound or with NBT tag 'synota_soulbound: 1b' stay in your inventory across death.")
                    .define("protectSoulboundItems", true);
            sendRespawnStakesReport = builder
                    .comment("Show an animated Frontier Death Stakes toast upon respawning summarizing coins scattered/tolled and soulbound items kept.")
                    .define("sendRespawnStakesReport", true);
            builder.pop();

            builder.push("biome_tiers");
            customBiomeTierOverrides = builder
                    .comment("Optional manual biome tier overrides formatted as 'namespace:biome_path=tier' (tier 0-5). Example: 'terralith:volcanic_crater=2'.")
                    .defineListAllowEmpty(
                            List.of("customBiomeTierOverrides"),
                            List.of(),
                            o -> o instanceof String s && s.contains("=")
                    );
            builder.pop();
        }
    }
}
