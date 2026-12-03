// ScrubNub Synota's Suite — Reliquary Economy & Anti-Dupe Guard (NeoForge 1.21.1 / KubeJS 2101.7)
// Disables Alkahestry Tome item duplication recipes (`reliquary:alkahestry_crafting`) which otherwise
// convert cheap Redstone/Glowstone into infinite Diamonds, Emeralds, Gold, Steel, Silver & Nether Stars
// and break Synota's Terraria 100:1 Shipping Bin economy.
// Preserves all Reliquary charms, staffs, chalices, pedestals, Mercy Cross, Fortune Coin, and Alkahestry Altar.
// Strict Rhino var-only ES5 discipline.

ServerEvents.recipes(function (event) {
    event.remove({ type: 'reliquary:alkahestry_crafting' });
});
