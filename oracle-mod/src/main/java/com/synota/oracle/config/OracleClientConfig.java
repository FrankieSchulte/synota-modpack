package com.synota.oracle.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Pure client-side visual & audio preferences for Verity ({@code config/synota_oracle-client.toml}).
 * Contains ZERO secrets or backend credentials.
 */
public final class OracleClientConfig {
    public static final String CLIENT_CONFIG_FILENAME = "synota_oracle-client.toml";

    public static final ModConfigSpec CLIENT_SPEC;
    public static final Client CLIENT;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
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
        public final ModConfigSpec.BooleanValue enableVerityHud;
        public final ModConfigSpec.EnumValue<HudCorner> hudCorner;
        public final ModConfigSpec.IntValue hudXOffset;
        public final ModConfigSpec.IntValue hudYOffset;
        public final ModConfigSpec.IntValue faceSizePx;
        public final ModConfigSpec.BooleanValue showWhenIdle;
        public final ModConfigSpec.BooleanValue showSubtitleBubble;
        public final ModConfigSpec.BooleanValue enableVoice;
        public final ModConfigSpec.DoubleValue voiceVolume;
        public final ModConfigSpec.BooleanValue muteNormalVoiceWhileTalkingToVerity;
        public final ModConfigSpec.IntValue voiceQueryMaxSeconds;

        Client(ModConfigSpec.Builder builder) {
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
            muteNormalVoiceWhileTalkingToVerity = builder
                    .comment("When true (default), holding the Talk to Verity push-to-talk key suppresses Simple Voice Chat proximity transmission so talking to Verity does not broadcast to nearby players or trigger Voice Chat Interaction Sculk/Warden alerts.")
                    .define("muteNormalVoiceWhileTalkingToVerity", true);
            voiceQueryMaxSeconds = builder
                    .comment("Maximum push-to-talk recording duration in seconds when asking Verity aloud.")
                    .defineInRange("voiceQueryMaxSeconds", 15, 3, 20);
            builder.pop();
        }
    }
}
