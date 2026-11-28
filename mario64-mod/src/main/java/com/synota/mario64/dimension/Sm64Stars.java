package com.synota.mario64.dimension;

import java.util.Arrays;
import java.util.Optional;

public enum Sm64Stars {
    KING_BOBOMB_SUMMIT(
            "king_bobomb_summit",
            "Big Bob-omb on the Summit",
            "Grab King Bob-omb from behind and throw him 3 times atop the Summit",
            true
    ),
    FOOTRACE_WITH_KOOPA(
            "footrace_with_koopa",
            "Footrace with Koopa the Quick",
            "Talk to Koopa the Quick near the starting meadow and beat him to the Summit Flag",
            true
    ),
    FLOATING_SKY_ISLAND(
            "floating_sky_island",
            "Shoot to the Island in the Sky",
            "Use the meadow Launch Cannon to blast onto the Floating Sky Island",
            true
    ),
    EIGHT_RED_COINS(
            "eight_red_coins",
            "Find the 8 Red Coins",
            "Collect all 8 Red Coins across Bob-omb Battlefield",
            true
    ),
    MARIO_WINGS_TO_SKY(
            "mario_wings_to_sky",
            "Mario Wings to the Sky",
            "Grab the Wing Cap on the Sky Island and fly through all 5 Coin Rings",
            true
    ),
    CHAIN_CHOMP_FREED(
            "chain_chomp_freed",
            "Behind Chain Chomp's Gate",
            "Ground-pound Chain Chomp's wooden stake 3 times",
            true
    ),
    ONE_HUNDRED_COINS(
            "one_hundred_coins",
            "100-Coin Power Star",
            "Collect 100 Coins in Course 1 (does not exit the course!)",
            false
    ),
    CASTLE_SUN_CARPET(
            "castle_sun_carpet",
            "Tower of the Wing Cap",
            "Look straight up on the Lobby Sun Carpet to enter the Tower of the Wing Cap and collect all 8 Red Coins!",
            true
    ),
    COURTYARD_MOAT_SECRET(
            "courtyard_moat_secret",
            "Secret of the Castle Moat",
            "Dive into Peach's Castle Courtyard moat to claim the hidden Star",
            false
    ),
    TOAD_LOBBY_SECRET(
            "toad_lobby_secret",
            "Toad's Castle Secret Star",
            "Speak to the Toad in Peach's Castle Grand Lobby once you have collected 3 Power Stars!",
            false
    );

    public static final int TOTAL_STARS = values().length;

    public final String id;
    public final String title;
    public final String hint;
    /** True for standard Course Stars that kick Mario back to Castle Lobby; false for 100-Coin & Castle Secret Stars! */
    public final boolean exitsCourse;

    Sm64Stars(String id, String title, String hint, boolean exitsCourse) {
        this.id = id;
        this.title = title;
        this.hint = hint;
        this.exitsCourse = exitsCourse;
    }

    public static Optional<Sm64Stars> byId(String id) {
        return Arrays.stream(values()).filter(s -> s.id.equals(id)).findFirst();
    }
}
