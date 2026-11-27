package com.synota.mario64.dimension;

import java.util.Arrays;
import java.util.Optional;

public enum Sm64Stars {
    KING_BOBOMB_SUMMIT(
            "king_bobomb_summit",
            "Big Bob-omb on the Summit",
            "Defeat King Bob-omb atop Bob-omb Summit"
    ),
    CHAIN_CHOMP_FREED(
            "chain_chomp_freed",
            "Behind Chain Chomp's Gate",
            "Ground-pound Chain Chomp's wooden stake 3 times"
    ),
    EIGHT_RED_COINS(
            "eight_red_coins",
            "Find the 8 Red Coins",
            "Collect all 8 Red Coins across Bob-omb Battlefield"
    ),
    FLOATING_SKY_ISLAND(
            "floating_sky_island",
            "Mario Wings to the Sky",
            "Launch up to the Floating Sky Island in Bob-omb Battlefield"
    ),
    CASTLE_SUN_CARPET(
            "castle_sun_carpet",
            "Tower of the Sun Carpet",
            "Stand on Peach's Castle Sun Carpet and look straight up into the light"
    ),
    COURTYARD_MOAT_SECRET(
            "courtyard_moat_secret",
            "Secret of the Castle Moat",
            "Discover the hidden waterfall grotto in Peach's Castle Courtyard moat"
    );

    public static final int TOTAL_STARS = values().length;

    public final String id;
    public final String title;
    public final String hint;

    Sm64Stars(String id, String title, String hint) {
        this.id = id;
        this.title = title;
        this.hint = hint;
    }

    public static Optional<Sm64Stars> byId(String id) {
        return Arrays.stream(values()).filter(s -> s.id.equals(id)).findFirst();
    }
}
