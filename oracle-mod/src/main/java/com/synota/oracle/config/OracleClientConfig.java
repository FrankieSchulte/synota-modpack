package com.synota.oracle.config;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Pure client-side visual & audio preferences for Verity ({@code config/synota_oracle-client.toml}).
 * Contains ZERO secrets or backend credentials.
 */
public final class OracleClientConfig {
    public static final String CLIENT_CONFIG_FILENAME = "synota_oracle-client.toml";

    public static final ForgeConfigSpec CLIENT_SPEC;
    public static final Client CLIENT;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        CLIENT = new Client(builder);
        CLIENT_SPEC = builder.build();
    }

    private OracleClientConfig() {}

    public enum HudCorner {
        BOTTOM_RIGHT,
        TOP_RIGHT,
        BOTTOM_LEFT,
        TOP_LEFT
    }

    public static final class Client {
        public final ForgeConfigSpec.BooleanValue enableVerityHud;
        public final ForgeConfigSpec.EnumValue<HudCorner> hudCorner;
        public final ForgeConfigSpec.IntValue hudXOffset;
        public final ForgeConfigSpec.IntValue hudYOffset;
        public final ForgeConfigSpec.IntValue faceSizePx;
        public final ForgeConfigSpec.BooleanValue showWhenIdle;
        public final ForgeConfigSpec.BooleanValue showSubtitleBubble;
        public final ForgeConfigSpec.BooleanValue enableVoice;
        public final ForgeConfigSpec.DoubleValue voiceVolume;

        Client(ForgeConfigSpec.Builder builder) {
            builder.comment("Verity (Synota Oracle) client-side HUD & voice playback preferences.");
            builder.push("verity_hud");
            enableVerityHud = builder
                    .comment("Show the animated yellow Verity smiley face overlay when Verity is thinking or speaking.")
                    .define("enableVerityHud", true);
            hudCorner = builder
                    .comment("Screen corner for Verity's smiley orb (BOTTOM_RIGHT stays clear of synota_core's top-left Crest/Coins and top-right minimaps).")
                    .defineEnum("hudCorner", HudCorner.BOTTOM_RIGHT);
            hudXOffset = builder
                    .comment("Extra horizontal pixel offset for Verity's HUD orb.")
                    .defineInRange("hudXOffset", 0, -400, 400);
            hudYOffset = builder
                    .comment("Extra vertical pixel offset for Verity's HUD orb.")
                    .defineInRange("hudYOffset", 0, -400, 400);
            faceSizePx = builder
                    .comment("Diameter (in GUI pixels) of Verity's yellow smiley face circle.")
                    .defineInRange("faceSizePx", 46, 24, 96);
            showWhenIdle = builder
                    .comment("If true, Verity stays gently floating in the corner even when idle; if false, Verity pops in whenever you ask a question and glides away afterward.")
                    .define("showWhenIdle", false);
            showSubtitleBubble = builder
                    .comment("Show a compact live caption bubble next to Verity's smiley orb while thinking or speaking.")
                    .define("showSubtitleBubble", true);
            builder.pop();

            builder.push("verity_voice");
            enableVoice = builder
                    .comment("Play Verity's spoken TTS audio replies out loud (can also be toggled in-game via /verity mute).")
                    .define("enableVoice", true);
            voiceVolume = builder
                    .comment("Local volume multiplier for Verity's voice (0.0 = mute, 1.0 = full; also respects Minecraft's Master & Voice volume sliders).")
                    .defineInRange("voiceVolume", 0.90, 0.0, 2.0);
            builder.pop();
        }
    }
}
