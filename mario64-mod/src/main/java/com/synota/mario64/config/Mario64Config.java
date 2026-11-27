package com.synota.mario64.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class Mario64Config {
    public static final ForgeConfigSpec COMMON_SPEC;
    public static final Common COMMON;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        COMMON = new Common(builder);
        COMMON_SPEC = builder.build();
    }

    private Mario64Config() {}

    public static final class Common {
        public final ForgeConfigSpec.BooleanValue enableMovementWithCapInOverworld;
        public final ForgeConfigSpec.BooleanValue protectDimensionFromGriefing;
        public final ForgeConfigSpec.BooleanValue showN64HudInDimension;

        Common(ForgeConfigSpec.Builder builder) {
            builder.push("gameplay");
            enableMovementWithCapInOverworld = builder
                    .comment("If true, wearing the Red Plumber's Cap allows SM64 movement moves (Triple Jump, Long Jump, Ground Pound, Wall Kick) outside the Mushroom Kingdom dimension. Default false so core pack progression stays balanced.")
                    .define("enableMovementWithCapInOverworld", false);
            protectDimensionFromGriefing = builder
                    .comment("Protect Peach's Castle and Bob-omb Battlefield from block breaking/placing/explosions unless OP in Creative mode.")
                    .define("protectDimensionFromGriefing", true);
            showN64HudInDimension = builder
                    .comment("Display the minimal N64 Star/Coin/Move HUD in the top-right while inside mario64_dimension:mushroom_kingdom.")
                    .define("showN64HudInDimension", true);
            builder.pop();
        }
    }
}
