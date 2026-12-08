package com.synota.core.combat;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Single source of truth for Synota's DPS-driven combat balance across Tiers 0-5 (NeoForge 1.21.1):
 * <ul>
 *   <li>Melee weapon stat overrides (target total attack damage &amp; attack speed)</li>
 *   <li>Melee special-ability / armor-piercing DPS contributions</li>
 *   <li>Ranged weapon (bows, crossbows, lasers, cannons, thrown) stat profiles &amp; damage scaling</li>
 *   <li>Ammo / arrow / dart damage bonuses &amp; special effects</li>
 *   <li>Armor set progression overrides (eliminating tier inversions where T3 &lt; T2 Diamond)</li>
 *   <li>Boss HP rebalance targets aligned with Tier 1-4 expected player DPS &amp; solo TTK</li>
 * </ul>
 *
 * <p>Tier 5 Convergence Apex gear ({@code modern_industrialization:quantum_*}) is intentionally
 * exempt from melee/armor caps so its ultimate endgame payoff stays intact.
 */
public final class CombatBalanceTable {
    private CombatBalanceTable() {}

    public record MeleeOverride(double targetTotalDamage, double targetAttackSpeed) {}

    public record AbilityBonus(double bonusDps, double extraArmorPiercePct, String note) {}

    public record RangedProfile(
            double damagePerProjectile,
            int pellets,
            double shotsPerSec,
            int magSize,
            double reloadSeconds,
            double bonusDps,
            double damageScaleMult,
            String ammoLabel,
            String note
    ) {
        public double effectiveDamagePerProjectile() {
            return damagePerProjectile * damageScaleMult;
        }

        public double totalShotDamage() {
            return effectiveDamagePerProjectile() * Math.max(1, pellets);
        }

        /**
         * Sustained DPS including magazine reload cycle (for magazine weapons) or draw/cooldown cadence.
         */
        public double sustainedDps(double damageMult, double fireRateMult, double reloadSpeedMult) {
            double dmgPerShot = totalShotDamage() * damageMult;
            double rate = Math.max(0.05, shotsPerSec * fireRateMult);
            if (magSize > 0 && reloadSeconds > 0.0) {
                double fireCycle = magSize / rate;
                double reloadCycle = reloadSeconds / Math.max(0.25, reloadSpeedMult);
                return (dmgPerShot * magSize) / (fireCycle + reloadCycle) + bonusDps;
            }
            return dmgPerShot * rate + bonusDps;
        }
    }

    public record AmmoProfile(
            double bonusDamage,
            double dotBonusDps,
            String effectSummary,
            String compatibleWeapons
    ) {}

    public record ArmorPieceTarget(double armor, double toughness, double knockbackRes) {}

    public static final Map<String, MeleeOverride> MELEE_OVERRIDES;
    public static final Map<String, AbilityBonus> MELEE_ABILITIES;
    public static final Map<String, RangedProfile> RANGED_PROFILES;
    public static final Map<String, AmmoProfile> AMMO_PROFILES;
    public static final Map<String, ArmorPieceTarget> ARMOR_OVERRIDES;
    public static final Map<String, Double> BOSS_TARGET_MAX_HP;
    public static final Map<String, Double> BOSS_DAMAGE_MULTIPLIERS;

    static {
        Map<String, MeleeOverride> melee = new LinkedHashMap<>();
        // --- Tier 2 Melee Alignment (target ~11.5-15.0 Est. DPS) ---
        melee.put("aether:zanite_sword", new MeleeOverride(7.5, Double.NaN));                 // 12.0 DPS (was Iron-tier)
        melee.put("naturesaura:infused_iron_sword", new MeleeOverride(7.5, Double.NaN));      // 12.0 DPS (align w/ T2)
        melee.put("naturesaura:sky_sword", new MeleeOverride(8.5, Double.NaN));               // 13.6 DPS
        melee.put("justdirethings:blazegold_sword", new MeleeOverride(8.5, Double.NaN));      // 13.6 DPS

        // --- Tier 3 Melee Alignment (target ~15.0-20.5 Est. DPS) ---
        melee.put("minecraft:netherite_sword", new MeleeOverride(9.5, Double.NaN));           // 15.2 DPS (meaningful jump over Diamond 11.2)
        melee.put("minecraft:netherite_axe", new MeleeOverride(13.5, Double.NaN));            // 13.5 raw + shield break / heavy perks
        melee.put("justdirethings:celestigem_sword", new MeleeOverride(10.0, Double.NaN));    // 16.0 DPS
        melee.put("oritech:electric_mace", new MeleeOverride(13.5, 1.05));                    // 14.2 raw + 2.8 shock slam = 17.0 DPS
        melee.put("evilcraft:vein_sword", new MeleeOverride(9.5, Double.NaN));                // 15.2 DPS
        melee.put("evilcraft:mace_of_distortion", new MeleeOverride(13.0, 1.00));             // 13.0 raw + 3.0 distortion blast = 16.0 DPS
        melee.put("malum:soul_stained_steel_sword", new MeleeOverride(9.5, Double.NaN));      // 15.2 DPS
        melee.put("malum:soul_stained_steel_scythe", new MeleeOverride(11.0, 1.40));          // 15.4 raw + reach/reap
        melee.put("enderio:dark_steel_sword", new MeleeOverride(10.0, Double.NaN));           // 16.0 DPS
        melee.put("forbidden_arcanus:draco_arcanus_sword", new MeleeOverride(11.5, Double.NaN)); // 18.4 DPS
        melee.put("block_factorys_bosses:large_sword", new MeleeOverride(14.5, 1.05));        // 15.2 raw + 2.5 cleave = 17.7 DPS
        melee.put("born_in_chaos_v1:darkwarblade", new MeleeOverride(12.0, 1.30));            // 15.6 raw + 2.0 dark slash = 17.6 DPS
        melee.put("born_in_chaos_v1:nightmare_scythe", new MeleeOverride(11.5, 1.35));        // 15.5 raw + 2.2 reap = 17.7 DPS
        melee.put("born_in_chaos_v1:soulbane", new MeleeOverride(11.5, 1.40));                // 16.1 raw + 2.2 soulfire = 18.3 DPS
        // Simply Swords & Cataclysm Tier 3 unique DPS ceiling trims (keeps T3 uniques in 17.0-20.0 DPS band below T4)
        melee.put("simplyswords:bramblethorn", new MeleeOverride(8.0, Double.NaN));           // 17.6 raw + 1.8 poison = 19.4 DPS (was 21.6)
        melee.put("simplyswords:molten_edge", new MeleeOverride(9.0, Double.NaN));            // 17.1 raw + 2.0 burn = 19.1 DPS (was 21.0)
        melee.put("simplyswords:wickpiercer", new MeleeOverride(9.0, Double.NaN));            // 17.1 raw + 1.8 pierce = 18.9 DPS (was 20.8)
        melee.put("simplyswords:whisperwind", new MeleeOverride(8.5, Double.NaN));            // 17.0 raw + 1.8 gale = 18.8 DPS (was 19.8)
        melee.put("simplyswords:magiblade", new MeleeOverride(8.5, Double.NaN));              // 17.0 raw + 2.0 arcane = 19.0 DPS (was 20.0)
        melee.put("cataclysm:the_incinerator", new MeleeOverride(11.5, 1.35));                // 15.5 raw + flamewave = ~20.0 DPS (was beating T4!)

        // --- Tier 4 Melee Alignment (target ~20.0-27.5 Est. DPS) ---
        melee.put("mekanismtools:osmium_sword", new MeleeOverride(12.5, Double.NaN));         // 20.0 DPS
        melee.put("mekanismtools:refined_glowstone_sword", new MeleeOverride(13.0, Double.NaN)); // 20.8 DPS
        melee.put("mekanismtools:refined_obsidian_sword", new MeleeOverride(14.5, Double.NaN));  // 23.2 DPS
        melee.put("naturesaura:depth_sword", new MeleeOverride(13.0, Double.NaN));            // 20.8 DPS
        melee.put("justdirethings:eclipsealloy_sword", new MeleeOverride(13.5, Double.NaN));  // 21.6 DPS
        melee.put("oritech:promethium_axe", new MeleeOverride(17.0, 1.10));                   // 18.7 raw + 3.0 energy cleave = 21.7 DPS
        melee.put("evilcraft:mace_of_destruction", new MeleeOverride(16.5, 1.05));            // 17.3 raw + 4.0 blood wave = 21.3 DPS
        melee.put("enigmaticlegacyplus:etherium_sword", new MeleeOverride(14.0, Double.NaN)); // 22.4 DPS
        melee.put("enigmaticlegacyplus:annihilating_sword", new MeleeOverride(15.5, Double.NaN)); // 24.8 raw + ability
        melee.put("block_factorys_bosses:knight_sword", new MeleeOverride(14.5, 1.45));       // 21.0 raw + 3.5 soul slash = 24.5 DPS
        melee.put("wom:tormented_mind", new MeleeOverride(15.5, 1.25));                       // 19.4 raw + berserker cleave (fixed ID from wom:torment)
        // Extended Industrialization tools default to 4.0 attack speed (32-84 DPS raw!);
        // bring Tier 2 Steam Chainsaw and Tier 4 electric tools cleanly into their tier budgets.
        melee.put("extended_industrialization:steam_chainsaw", new MeleeOverride(8.5, 1.45));       // 12.3 raw DPS in Tier 2 (was 32.0 raw DPS!)
        melee.put("extended_industrialization:nano_saber", new MeleeOverride(13.0, 1.70));    // 22.1 raw + 3.0 plasma sweep = 25.1 DPS (was 64.0!)
        melee.put("extended_industrialization:ultimate_laser_drill", new MeleeOverride(14.0, 1.35)); // 18.9 raw + 2.5 laser shear = 21.4 DPS (was 84.0!)
        melee.put("extended_industrialization:electric_chainsaw", new MeleeOverride(12.0, 1.25));    // 15.0 raw + 2.5 rotary shred = 17.5 DPS (was 44.0!)
        melee.put("extended_industrialization:electric_mining_drill", new MeleeOverride(8.5, 1.20)); // 10.2 raw (mining tool, was 36.0!)
        MELEE_OVERRIDES = Collections.unmodifiableMap(melee);

        // --- Melee Ability & Armor-Pierce DPS Contributions ---
        Map<String, AbilityBonus> ab = new LinkedHashMap<>();
        ab.put("minecraft:mace", new AbilityBonus(3.0, 15.0, "Smash attack scales with fall distance"));
        ab.put("mowziesmobs:wrought_axe", new AbilityBonus(2.4, 15.0, "Shockwave slam + cleave"));
        ab.put("mowziesmobs:naga_fang_dagger", new AbilityBonus(1.8, 10.0, "Venom DoT on hit"));
        ab.put("mowziesmobs:earthrend_gauntlet", new AbilityBonus(2.5, 10.0, "Seismic uppercut"));
        ab.put("aether:flaming_sword", new AbilityBonus(1.6, 0.0, "Ignites target"));
        ab.put("aether:lightning_sword", new AbilityBonus(2.2, 0.0, "Lightning strike proc"));
        ab.put("aether:holy_sword", new AbilityBonus(2.0, 0.0, "Bonus vs undead"));
        ab.put("aether:vampire_blade", new AbilityBonus(0.8, 0.0, "Life steal on hit"));
        ab.put("aether:hammer_of_kingbdogz", new AbilityBonus(2.5, 0.0, "Ranged hammer wave"));
        ab.put("deep_aether:storm_sword", new AbilityBonus(2.2, 0.0, "Storm knockback arc"));
        ab.put("oritech:electric_mace", new AbilityBonus(2.8, 15.0, "Charged electric slam"));
        ab.put("oritech:chainsaw", new AbilityBonus(3.0, 15.0, "Powered rotary shred"));
        ab.put("oritech:promethium_axe", new AbilityBonus(3.0, 20.0, "Promethium energy cleave"));
        ab.put("evilcraft:mace_of_distortion", new AbilityBonus(3.0, 15.0, "Blood distortion shockwave"));
        ab.put("evilcraft:mace_of_destruction", new AbilityBonus(4.0, 20.0, "Blood destruction nova"));
        ab.put("block_factorys_bosses:ice_gauntlet", new AbilityBonus(2.0, 10.0, "Frost uppercut"));
        ab.put("block_factorys_bosses:sandworm_gauntlet", new AbilityBonus(2.2, 12.0, "Sandburst smash"));
        ab.put("block_factorys_bosses:large_sword", new AbilityBonus(2.5, 15.0, "Heavy sweeping cleave"));
        ab.put("block_factorys_bosses:knight_sword", new AbilityBonus(3.5, 20.0, "Underworld soul slash"));
        ab.put("born_in_chaos_v1:darkwarblade", new AbilityBonus(2.0, 12.0, "Wither-infused cleave"));
        ab.put("born_in_chaos_v1:nightmare_scythe", new AbilityBonus(2.2, 15.0, "Nightmare reap arc"));
        ab.put("born_in_chaos_v1:soulbane", new AbilityBonus(2.2, 12.0, "Soul stratification + infernal fire"));
        ab.put("wom:blackstar", new AbilityBonus(4.0, 20.0, "Void gravity crush"));
        ab.put("malum:weight_of_worlds", new AbilityBonus(3.2, 18.0, "Guaranteed critical cleave on kill"));
        ab.put("malum:edge_of_deliverance", new AbilityBonus(2.8, 15.0, "Alternating critical scythe sweep"));
        ab.put("malum:sundering_anchor", new AbilityBonus(2.6, 15.0, "Homing hatred soul slashes"));
        ab.put("irons_spellbooks:hellrazor", new AbilityBonus(2.4, 12.0, "Infernal spellblade rend"));
        ab.put("irons_spellbooks:magehunter", new AbilityBonus(1.8, 10.0, "Anti-mage rapid strike"));
        ab.put("irons_spellbooks:misery", new AbilityBonus(2.0, 10.0, "Curse-amplified blade"));
        ab.put("irons_spellbooks:twilight_gale", new AbilityBonus(1.8, 8.0, "Gale-infused swift strikes"));
        ab.put("eternal_starlight:rage_of_stars", new AbilityBonus(2.6, 12.0, "Starfall blade burst"));
        ab.put("eternal_starlight:glistering_morning_star", new AbilityBonus(2.5, 15.0, "Radiant flail impact"));
        ab.put("cataclysm:the_incinerator", new AbilityBonus(4.5, 20.0, "Blazing flamewave + burn"));
        ab.put("cataclysm:infernal_forge", new AbilityBonus(3.2, 15.0, "Earthquake slam"));
        ab.put("cataclysm:void_forge", new AbilityBonus(4.0, 18.0, "Void rune eruption"));
        ab.put("cataclysm:brontes", new AbilityBonus(3.5, 15.0, "Thunderstorm strike"));
        ab.put("cataclysm:the_annihilator", new AbilityBonus(4.2, 20.0, "Dual shockwave slam"));
        ab.put("cataclysm:the_immolator", new AbilityBonus(4.2, 20.0, "Molten blaze spin"));
        ab.put("cataclysm:soul_render", new AbilityBonus(4.8, 22.0, "Phantom halberd volley"));
        ab.put("cataclysm:tidal_claws", new AbilityBonus(3.5, 15.0, "Abyssal tentacle grab"));
        ab.put("cataclysm:meat_shredder", new AbilityBonus(5.5, 18.0, "Continuous chainsaw ticks"));
        ab.put("cataclysm:gauntlet_of_guard", new AbilityBonus(3.0, 15.0, "Gravity pull slam"));
        ab.put("cataclysm:gauntlet_of_bulwark", new AbilityBonus(3.4, 15.0, "Blazing charge bash"));
        ab.put("cataclysm:gauntlet_of_maelstrom", new AbilityBonus(3.8, 15.0, "Abyssal vortex"));
        ab.put("cataclysm:ceraunus", new AbilityBonus(4.0, 18.0, "Scylla tidal anchor wave"));
        ab.put("cataclysm:astrape", new AbilityBonus(4.5, 18.0, "Scylla lightning spear bolt"));
        ab.put("cataclysm:ancient_spear", new AbilityBonus(2.5, 12.0, "Sandstorm thrust"));
        ab.put("wom:solar", new AbilityBonus(4.0, 20.0, "Solar ignition combo"));
        ab.put("wom:moonless", new AbilityBonus(3.5, 18.0, "Lunar crescent sweep"));
        ab.put("wom:antitheus", new AbilityBonus(4.5, 22.0, "Blackhole scythe harvest"));
        ab.put("wom:agony", new AbilityBonus(2.8, 25.0, "Armor-piercing spear thrust"));
        ab.put("wom:ruine", new AbilityBonus(2.6, 15.0, "Comet plunge"));
        ab.put("wom:satsujin", new AbilityBonus(3.0, 18.0, "Iaijutsu draw flash"));
        ab.put("wom:tormented_mind", new AbilityBonus(3.5, 18.0, "Berserker cleave"));
        ab.put("enigmaticlegacyplus:ender_slayer", new AbilityBonus(3.5, 20.0, "End-slaying cleave"));
        ab.put("enigmaticlegacyplus:annihilating_sword", new AbilityBonus(4.0, 22.0, "Annihilation rend burst"));
        ab.put("enigmaticlegacyplus:etherium_hammer", new AbilityBonus(3.2, 18.0, "Etherium seismic smash"));
        ab.put("enigmaticlegacyplus:execution_axe", new AbilityBonus(2.8, 20.0, "Executioner decapitate"));
        ab.put("irons_spellbooks:spellbreaker", new AbilityBonus(2.2, 10.0, "Arcane silence slash"));
        ab.put("irons_spellbooks:boreal_blade", new AbilityBonus(1.8, 0.0, "Frostbite chill"));
        ab.put("eternal_starlight:starfire_sword", new AbilityBonus(3.5, 15.0, "Starfire burn wave"));
        ab.put("eternal_starlight:starfire_hammer", new AbilityBonus(3.8, 20.0, "Starfire crater smash"));
        ab.put("eternal_starlight:energy_sword", new AbilityBonus(2.8, 15.0, "Starlight plasma slash"));
        // Simply Swords Uniques
        ab.put("simplyswords:bramblethorn", new AbilityBonus(1.8, 8.0, "Venomous thorn procs"));
        ab.put("simplyswords:emberblade", new AbilityBonus(1.8, 0.0, "Wildfire ignition strikes"));
        ab.put("simplyswords:emberlash", new AbilityBonus(1.6, 0.0, "Rapid scorching flurry"));
        ab.put("simplyswords:molten_edge", new AbilityBonus(2.0, 10.0, "Superheated molten edge"));
        ab.put("simplyswords:wickpiercer", new AbilityBonus(1.8, 12.0, "Armor-piercing sear"));
        ab.put("simplyswords:frostfall", new AbilityBonus(2.0, 0.0, "Freezing frostburst"));
        ab.put("simplyswords:icewhisper", new AbilityBonus(2.2, 8.0, "Glacial halberd chill"));
        ab.put("simplyswords:whisperwind", new AbilityBonus(1.8, 0.0, "Gale dash strike"));
        ab.put("simplyswords:flamewind", new AbilityBonus(2.0, 8.0, "Blazing wind sweep"));
        ab.put("simplyswords:magiblade", new AbilityBonus(2.0, 8.0, "Arcane spell-infused edge"));
        ab.put("simplyswords:magiscythe", new AbilityBonus(2.2, 10.0, "Arcane reap sweep"));
        ab.put("simplyswords:magispear", new AbilityBonus(2.0, 10.0, "Arcane lance thrust"));
        ab.put("simplyswords:brimstone_claymore", new AbilityBonus(3.2, 15.0, "Brimstone fissure cleave"));
        ab.put("simplyswords:watcher_claymore", new AbilityBonus(3.0, 15.0, "Eldritch watcher pulse"));
        ab.put("simplyswords:mjolnir", new AbilityBonus(3.5, 18.0, "Chain lightning hammer slam"));
        ab.put("simplyswords:hearthflame", new AbilityBonus(3.5, 18.0, "Molten eruption smash"));
        ab.put("simplyswords:soulkeeper", new AbilityBonus(3.5, 18.0, "Soul harvest cleave"));
        ab.put("simplyswords:livyatan", new AbilityBonus(3.0, 15.0, "Abyssal freeze cleave"));
        ab.put("simplyswords:arcanethyst", new AbilityBonus(3.2, 15.0, "Amethyst arcane nova"));
        ab.put("simplyswords:thunderbrand", new AbilityBonus(3.2, 15.0, "Stormcaller bolt proc"));
        ab.put("simplyswords:sunfire", new AbilityBonus(3.2, 15.0, "Solar flare slash"));
        ab.put("simplyswords:harbinger", new AbilityBonus(3.0, 15.0, "Crimson omen rend"));
        ab.put("simplyswords:stars_edge", new AbilityBonus(2.8, 12.0, "Starlight flurry combo"));
        ab.put("simplyswords:storms_edge", new AbilityBonus(2.8, 12.0, "Tempest chain strikes"));
        ab.put("simplyswords:caelestis", new AbilityBonus(3.5, 18.0, "Celestial beam cleave"));
        ab.put("simplyswords:awakened_lichblade", new AbilityBonus(3.8, 18.0, "Awakened frostfire rend"));
        ab.put("simplyswords:the_devourer", new AbilityBonus(3.8, 20.0, "Void devourer slam"));
        // Cataclysm: Spellbooks Hybrid Weapons
        ab.put("cataclysm_spellbooks:monstrous_flamberge", new AbilityBonus(3.0, 15.0, "Magmatic spellblade cleave"));
        ab.put("cataclysm_spellbooks:hellfire_forge", new AbilityBonus(3.2, 15.0, "Hellfire shockwave slam"));
        ab.put("cataclysm_spellbooks:spirit_sunderer", new AbilityBonus(3.8, 18.0, "Spectral halberd cleave"));
        ab.put("cataclysm_spellbooks:spellstealer", new AbilityBonus(3.2, 15.0, "Mana-siphoning blade"));
        ab.put("modern_industrialization:quantum_sword", new AbilityBonus(0.0, 100.0, "Tier V Quantum Apex · Infinite Convergence"));
        ab.put("extended_industrialization:nano_saber", new AbilityBonus(3.0, 20.0, "Charged nano plasma sweep"));
        ab.put("extended_industrialization:ultimate_laser_drill", new AbilityBonus(2.5, 15.0, "Superconductor laser shear"));
        ab.put("extended_industrialization:electric_chainsaw", new AbilityBonus(2.5, 15.0, "HV rotary shred"));
        ab.put("extended_industrialization:nano_quantum_saber", new AbilityBonus(0.0, 100.0, "Tier V Quantum Apex · Plasma Convergence"));
        MELEE_ABILITIES = Collections.unmodifiableMap(ab);

        // --- Ranged Weapon Profiles (Exact Verified Stats + Rebalance Multipliers) ---
        Map<String, RangedProfile> ranged = new LinkedHashMap<>();
        // Vanilla Bows, Crossbows & Thrown
        ranged.put("minecraft:bow", new RangedProfile(9.0, 1, 0.90, 0, 0.0, 0.0, 1.0, "Arrow", "Full draw (~1.0s)"));
        ranged.put("minecraft:crossbow", new RangedProfile(9.0, 1, 0.80, 0, 0.0, 0.0, 1.0, "Arrow / Firework", "1.25s load time"));
        ranged.put("minecraft:trident", new RangedProfile(8.0, 1, 1.10, 0, 0.0, 0.0, 1.0, "Self (Thrown)", "Melee + Thrown"));
        ranged.put("caverns_and_chasms:kunai", new RangedProfile(6.0, 1, 2.00, 0, 0.0, 0.0, 1.0, "Self (Thrown)", "Fast throwing blade"));

        // Aether & Deep Aether Ranged
        ranged.put("aether:phoenix_bow", new RangedProfile(10.5, 1, 0.95, 0, 0.0, 1.8, 1.0, "Arrow", "Flaming arrows"));
        ranged.put("deep_aether:storm_bow", new RangedProfile(11.5, 1, 0.95, 0, 0.0, 1.5, 1.0, "Arrow", "High-velocity storm shot"));
        ranged.put("aether:golden_dart_shooter", new RangedProfile(4.0, 1, 2.50, 0, 0.0, 0.0, 1.0, "Golden Dart", "Rapid dart fire"));
        ranged.put("aether:poison_dart_shooter", new RangedProfile(4.0, 1, 2.50, 0, 0.0, 2.0, 1.0, "Poison Dart", "Inflicts Poison"));
        ranged.put("aether:enchanted_dart_shooter", new RangedProfile(6.0, 1, 2.50, 0, 0.0, 0.0, 1.0, "Enchanted Dart", "High-velocity dart"));
        ranged.put("aether:lightning_knife", new RangedProfile(6.5, 1, 2.00, 0, 0.0, 2.0, 1.0, "Consumed Knife", "Calls lightning"));

        // Just Dire Things Tiered Bows & Oritech Laser
        ranged.put("justdirethings:bow_ferricore", new RangedProfile(9.5, 1, 0.95, 0, 0.0, 0.5, 1.0, "Arrow", "Upgradeable T1 bow"));
        ranged.put("justdirethings:bow_blazegold", new RangedProfile(11.0, 1, 1.00, 0, 0.0, 1.5, 1.0, "Arrow", "Blaze-infused T2 bow"));
        ranged.put("justdirethings:bow_celestigem", new RangedProfile(13.0, 1, 1.05, 0, 0.0, 2.5, 1.0, "Arrow + FE", "Celestigem T3 bow"));
        ranged.put("justdirethings:bow_eclipsealloy", new RangedProfile(16.0, 1, 1.15, 0, 0.0, 3.5, 1.0, "Arrow + FE", "Eclipse Alloy T4 bow"));
        ranged.put("oritech:portable_laser", new RangedProfile(7.5, 1, 2.80, 0, 0.0, 1.5, 1.0, "Energy (RF/FE)", "Continuous cutting laser"));

        // Ars / Iron's Spells / Mekanism / Cataclysm / BiC / Bosses' Rise / WoM / Enigmatic Legacy+ / Eternal Starlight / IF / Orbital Railgun
        ranged.put("ars_nouveau:spell_bow", new RangedProfile(9.5, 1, 1.00, 0, 0.0, 2.5, 1.0, "Arrow / Spell", "Casts inscribed spell on hit"));
        ranged.put("ars_nouveau:spell_crossbow", new RangedProfile(10.0, 1, 0.85, 0, 0.0, 2.5, 1.0, "Arrow / Spell", "Casts inscribed spell on hit"));
        ranged.put("irons_spellbooks:autoloader_crossbow", new RangedProfile(9.5, 1, 1.35, 0, 0.0, 0.0, 1.0, "Arrow", "Auto-reloading crossbow"));
        ranged.put("mekanism:electric_bow", new RangedProfile(12.0, 1, 1.25, 0, 0.0, 3.0, 1.35, "Arrow + FE", "High-energy fire mode"));
        ranged.put("cataclysm:cursed_bow", new RangedProfile(14.0, 1, 1.10, 0, 0.0, 2.5, 1.0, "Arrow", "Homing phantom arrows"));
        ranged.put("cataclysm:wrath_of_the_desert", new RangedProfile(13.5, 1, 1.15, 0, 0.0, 3.0, 1.0, "Arrow", "Multi-arrow desert volley"));
        ranged.put("cataclysm:laser_gatling", new RangedProfile(7.0, 1, 3.33, 0, 0.0, 0.0, 1.0, "Redstone", "Rapid-fire laser stream"));
        ranged.put("cataclysm:wither_assault_shoulder_weapon", new RangedProfile(16.0, 1, 0.90, 0, 0.0, 4.0, 1.0, "Cooldown", "Wither missile barrage"));
        ranged.put("cataclysm:void_assault_shoulder_weapon", new RangedProfile(18.0, 1, 0.85, 0, 0.0, 5.0, 1.0, "Cooldown", "Void missile + runes"));
        ranged.put("cataclysm:coral_spear", new RangedProfile(11.0, 1, 1.20, 0, 0.0, 0.0, 1.0, "Self (Thrown)", "Melee + Thrown"));
        ranged.put("cataclysm:coral_bardiche", new RangedProfile(12.5, 1, 1.15, 0, 0.0, 0.0, 1.0, "Self (Thrown)", "Melee + Thrown"));
        ranged.put("cataclysm:ceraunus", new RangedProfile(16.0, 1, 1.05, 0, 0.0, 4.0, 1.0, "Self (Thrown)", "Scylla anchor + wave"));
        ranged.put("cataclysm:astrape", new RangedProfile(16.5, 1, 1.10, 0, 0.0, 4.5, 1.0, "Self (Thrown)", "Scylla lightning spear"));
        ranged.put("block_factorys_bosses:kraken_trident", new RangedProfile(13.0, 1, 1.15, 0, 0.0, 2.0, 1.0, "Self (Thrown)", "Melee + Abyssal Trident"));
        ranged.put("born_in_chaos_v1:pumpkinhandgun", new RangedProfile(14.0, 1, 0.95, 0, 0.0, 2.0, 1.0, "Pumpkin Bullets", "Explosive pumpkin slug"));
        ranged.put("reliquary:handgun", new RangedProfile(8.0, 1, 1.80, 8, 2.0, 0.0, 1.0, "Reliquary Magazine", "Alchemical sidearm"));
        ranged.put("wom:ender_blaster", new RangedProfile(11.0, 1, 2.00, 0, 0.0, 2.0, 1.0, "Energy", "Rapid void blaster"));
        ranged.put("mowziesmobs:blowgun", new RangedProfile(4.0, 1, 1.80, 0, 0.0, 1.8, 1.0, "Blow Dart", "Poison dart"));
        ranged.put("mowziesmobs:spear", new RangedProfile(7.0, 1, 1.20, 0, 0.0, 0.0, 1.0, "Self (Melee/Thrown)", "Early reach spear"));
        ranged.put("enigmaticlegacyplus:dragon_breath_bow", new RangedProfile(16.0, 1, 1.05, 0, 0.0, 4.0, 1.0, "Arrow", "Dragon's Breath volley"));
        ranged.put("enigmaticlegacyplus:ichor_spear", new RangedProfile(15.0, 1, 1.15, 0, 0.0, 3.0, 1.0, "Self (Thrown)", "Melee + Ichor Spear"));
        ranged.put("enigmaticlegacyplus:infernal_spear", new RangedProfile(15.5, 1, 1.15, 0, 0.0, 3.5, 1.0, "Self (Thrown)", "Melee + Infernal Spear"));
        ranged.put("industrialforegoing:infinity_launcher", new RangedProfile(16.0, 1, 1.40, 0, 0.0, 2.0, 1.0, "Biofuel / FE", "Scaling tier launcher"));
        ranged.put("industrialforegoing:infinity_trident", new RangedProfile(16.0, 1, 1.40, 0, 0.0, 2.5, 1.0, "FE (Returning)", "Scaling tier trident"));
        ranged.put("orbital_railgun:orbital_railgun", new RangedProfile(80.0, 1, 1.0 / 120.0, 0, 0.0, 0.0, 1.0, "Orbital Strike (120s CD)", "16-block orbital annihilation beam"));
        // Eternal Starlight Ranged
        ranged.put("eternal_starlight:starfall_longbow", new RangedProfile(12.0, 1, 0.90, 0, 0.0, 2.5, 1.0, "Arrow", "Summons starfall on hit"));
        ranged.put("eternal_starlight:bow_of_blood", new RangedProfile(11.5, 1, 1.00, 0, 0.0, 2.0, 1.0, "Arrow", "Blood-empowered shots"));
        ranged.put("eternal_starlight:crystal_crossbow", new RangedProfile(12.0, 1, 0.85, 0, 0.0, 1.5, 1.0, "Arrow", "Crystal-piercing bolts"));
        ranged.put("eternal_starlight:mechanical_crossbow", new RangedProfile(13.0, 1, 1.10, 0, 0.0, 1.5, 1.0, "Arrow", "High-tension autoload"));
        ranged.put("eternal_starlight:moonring_bow", new RangedProfile(13.5, 1, 1.05, 0, 0.0, 3.0, 1.0, "Arrow", "Lunar energy arrows"));
        ranged.put("eternal_starlight:wilted_crossbow", new RangedProfile(12.5, 1, 0.90, 0, 0.0, 2.0, 1.0, "Arrow", "Inflicts Wither"));
        ranged.put("eternal_starlight:flowglaze_bow", new RangedProfile(12.0, 1, 1.00, 0, 0.0, 2.0, 1.0, "Arrow", "Freezing crystal arrows"));
        ranged.put("eternal_starlight:glistering_bow", new RangedProfile(12.5, 1, 1.00, 0, 0.0, 2.0, 1.0, "Arrow", "Radiant starlight bow"));
        ranged.put("eternal_starlight:unrealium_crossbow", new RangedProfile(15.5, 1, 1.00, 0, 0.0, 3.0, 1.0, "Arrow", "Tier IV Unrealium bolts"));
        ranged.put("eternal_starlight:starfire_crossbow", new RangedProfile(16.0, 1, 1.00, 0, 0.0, 3.5, 1.0, "Arrow", "Tier IV Starfire bolts"));
        ranged.put("eternal_starlight:energy_boomerang", new RangedProfile(12.0, 1, 1.30, 0, 0.0, 1.8, 1.0, "Self (Returning)", "Starlight energy boomerang"));
        ranged.put("malum:sundering_anchor", new RangedProfile(11.5, 1, 1.20, 0, 0.0, 2.6, 1.0, "Self (Homing Thrown)", "Homing soul-cutting anchor"));
        RANGED_PROFILES = Collections.unmodifiableMap(ranged);

        // --- Arrows & Darts ---
        Map<String, AmmoProfile> ammo = new LinkedHashMap<>();
        ammo.put("minecraft:arrow", new AmmoProfile(0.0, 0.0, "Standard projectile (uses bow/crossbow base damage)", "Bows & Crossbows"));
        ammo.put("minecraft:spectral_arrow", new AmmoProfile(0.0, 0.0, "Applies Glowing (10s) to hit targets", "Bows & Crossbows"));
        ammo.put("minecraft:tipped_arrow", new AmmoProfile(0.0, 1.5, "Applies potion effect on hit (Poison/Harming adds bonus dmg)", "Bows & Crossbows"));
        ammo.put("aether:golden_dart", new AmmoProfile(0.0, 0.0, "Base 4.0 dart damage", "Aether Dart Shooters"));
        ammo.put("aether:poison_dart", new AmmoProfile(0.0, 2.0, "Inflicts Poison DoT on hit", "Aether Dart Shooters"));
        ammo.put("aether:enchanted_dart", new AmmoProfile(2.0, 0.0, "+2.0 bonus Ranged Damage over Golden Dart", "Aether Dart Shooters"));
        ammo.put("eternal_starlight:voracious_arrow", new AmmoProfile(1.5, 0.0, "+1.5 bonus Ranged Damage", "Bows & Crossbows"));
        ammo.put("eternal_starlight:aethersent_arrow", new AmmoProfile(2.0, 0.0, "+2.0 bonus Ranged Damage", "Bows & Crossbows"));
        ammo.put("eternal_starlight:air_sac_arrow", new AmmoProfile(0.0, 0.0, "High-knockback air burst", "Bows & Crossbows"));
        ammo.put("eternal_starlight:sonar_bomb", new AmmoProfile(0.0, 0.0, "Sonic reveal & stun", "Thrown"));
        AMMO_PROFILES = Collections.unmodifiableMap(ammo);

        // --- Armor Set Progression Overrides (Zero Tier Regressions!) ---
        Map<String, ArmorPieceTarget> armor = new LinkedHashMap<>();
        // T1 fixes (Target 13-17 armor, 0-2 tough)
        addSet(armor, "mekanismtools:lapis_lazuli", 2, 5, 5, 2, 0.0, 0.0);             // 14 total (was 9)
        addSet(armor, "mekanismtools:bronze", 3, 6, 5, 2, 0.5, 0.0);                   // 16 total, 2 tough (was 18/4)

        // T2 fixes (Target 18-22 armor, 4-10 tough — Diamond is 20/8)
        addSet(armor, "aether:zanite", 3, 8, 5, 3, 1.0, 0.0);                          // 19 total, 4 tough (was 15/0!)
        addSet(armor, "aether:neptune", 3, 8, 6, 3, 2.0, 0.0);                         // 20 total, 8 tough (was 15/4!)
        addSet(armor, "deep_aether:skyjade", 3, 8, 5, 3, 1.5, 0.0);                    // 19 total, 6 tough (was 15/0!)
        addNaturesAuraSet(armor, "naturesaura:infused_iron", 3, 8, 5, 3, 1.5, 0.0);    // 19 total, 6 tough (T2 verdant parity)
        addNaturesAuraSet(armor, "naturesaura:sky", 3, 8, 6, 3, 2.0, 0.0);             // 20 total, 8 tough

        // T3 fixes (Target 21-25 armor, 10-14 tough — ALL strictly >= Diamond 20/8!)
        addSet(armor, "minecraft:netherite", 3, 9, 7, 3, 3.0, 0.1);                    // 22 total, 12 tough, 0.4 KB (true upgrade over Diamond!)
        addSet(armor, "justdirethings:celestigem", 3, 9, 7, 3, 3.0, 0.05);             // 22 total, 12 tough
        addSet(armor, "malum:soul_stained_steel", 4, 9, 6, 4, 3.0, 0.05);              // 23 total, 12 tough (was 18/4!)
        addSet(armor, "forbidden_arcanus:mortem", 3, 9, 6, 3, 2.5, 0.0);               // 21 total, 10 tough (was 11/4!)
        addSet(armor, "forbidden_arcanus:draco_arcanus", 4, 10, 7, 4, 3.5, 0.1);       // 25 total, 14 tough (trimmed from 30!)
        addSet(armor, "eternal_starlight:deepsilver", 3, 9, 6, 3, 2.5, 0.1);           // 21 total, 10 tough (T3 Starlight)
        addSet(armor, "eternal_starlight:thermal_springstone", 3, 9, 7, 3, 2.5, 0.05); // 22 total, 10 tough (T3 Starlight)
        addSet(armor, "eternal_starlight:glacite", 3, 9, 7, 3, 2.5, 0.05);             // 22 total, 10 tough (T3 Starlight)
        addSet(armor, "cataclysm:ignitium", 4, 8, 7, 5, 3.0, 0.1);                     // 24 total, 12 tough, 0.4 KB (reined in from 28/16 so T3 doesn't beat T4!)
        armor.put("cataclysm:ignitium_elytra_chestplate", new ArmorPieceTarget(8, 3.0, 0.1));

        // T4 fixes (Target 26-30 armor, 14-18 tough — ALL strictly > T3!)
        addSet(armor, "mekanismtools:osmium", 4, 10, 8, 4, 3.5, 0.05);                 // 26 total, 14 tough (was 21/12)
        addSet(armor, "mekanismtools:refined_glowstone", 4, 10, 8, 4, 4.0, 0.05);      // 26 total, 16 tough (was 20/0!)
        addSet(armor, "mekanismtools:refined_obsidian", 4, 9, 8, 6, 3.5, 0.1);         // 27 total, 14 tough, 0.4 KB (reined in from 31/20!)
        addNaturesAuraSet(armor, "naturesaura:depth", 4, 10, 8, 4, 3.5, 0.05);         // 26 total, 14 tough (T4 Depth)
        addSet(armor, "eternal_starlight:unrealium", 4, 10, 8, 4, 3.5, 0.1);           // 26 total, 14 tough (T4 Starlight)
        addSet(armor, "justdirethings:eclipsealloy", 5, 9, 8, 5, 4.0, 0.1);            // 27 total, 16 tough
        addSet(armor, "oritech:exo", 5, 9, 8, 5, 4.0, 0.1);                            // 27 total, 16 tough
        addSet(armor, "extended_industrialization:nano", 5, 8, 8, 5, 3.5, 0.1);        // 26 total, 14 tough (aligned w/ T4 from default 24/12)
        addSet(armor, "block_factorys_bosses:knight", 5, 9, 8, 5, 4.0, 0.1);           // 27 total, 16 tough
        addSet(armor, "enigmaticlegacyplus:etherium", 5, 10, 8, 5, 4.5, 0.1);          // 28 total, 18 tough (was 24/16)
        addSet(armor, "forbidden_arcanus:tyr", 5, 11, 9, 5, 4.5, 0.15);                // 30 total, 18 tough (trimmed from 37!)
        ARMOR_OVERRIDES = Collections.unmodifiableMap(armor);

        // --- Boss Max HP Rebalance Targets (Fair Tier 1 Entry -> Challenging Tier 2-4 Curve!) ---
        Map<String, Double> bosses = new LinkedHashMap<>();
        // Tier 1 Frontier Bosses (tuned for Iron/Bronze ~15-16 armor without sloggy HP sponges)
        bosses.put("mowziesmobs:ferrous_wroughtnaut", 110.0);                          // Vanilla 40 HP (back-weakspot only; was 260!)
        bosses.put("mowziesmobs:sculptor", 160.0);                                     // Mountain monastery guardian (T1)
        bosses.put("mowziesmobs:umvuthi", 200.0);                                      // Vanilla 150 HP + healer waves (was 280)
        bosses.put("mowziesmobs:frostmaw", 260.0);                                     // Vanilla 250 HP (was 340)
        bosses.put("bosses_of_mass_destruction:void_blossom", 260.0);                  // Vanilla 350 HP + healing blooms (was 380)
        bosses.put("hybrid_aquatic:karkinos", 260.0);                                  // Ocean Bundle crustacean boss (T1-T2)
        // Tier 2 Aether, Bosses' Rise & BiC Bosses
        bosses.put("block_factorys_bosses:yeti", 400.0);                               // Was 250
        bosses.put("block_factorys_bosses:sandworm", 400.0);                           // Was 200
        bosses.put("aether:slider", 450.0);                                            // Was nerfed to 260
        bosses.put("aether:valkyrie_queen", 540.0);                                    // Was nerfed to 300
        bosses.put("born_in_chaos_v1:lord_pumpkinhead", 580.0);                        // Was nerfed to 360
        bosses.put("born_in_chaos_v1:lord_pumpkinhead_withouta_horse", 380.0);         // Was nerfed to 240
        bosses.put("born_in_chaos_v1:lord_pumpkinhead_head", 200.0);                   // Was nerfed to 140
        bosses.put("aether:sun_spirit", 620.0);                                        // Tier 2 Gatekeeper! Was nerfed to 320
        // Tier 3 Nether, Starlight & Bosses' Rise Bosses
        bosses.put("bosses_of_mass_destruction:gauntlet", 500.0);
        bosses.put("bosses_of_mass_destruction:lich", 520.0);
        bosses.put("eternal_starlight:starlight_golem", 550.0);
        bosses.put("eternal_starlight:permafrost", 560.0);
        bosses.put("eternal_starlight:lunar_monstrosity", 580.0);
        bosses.put("block_factorys_bosses:kraken", 580.0);
        bosses.put("block_factorys_bosses:infernal_dragon", 600.0);                    // Was 250!
        bosses.put("cataclysm:ignis", 680.0);                                          // Tier 3 Gatekeeper
        bosses.put("cataclysm:maledictus", 680.0);
        bosses.put("cataclysm:netherite_monstrosity", 750.0);                          // Tier 3 Gatekeeper
        // Tier 4 Void & Cataclysm Endgame Guardians (strictly tougher than Tier 3!)
        bosses.put("bosses_of_mass_destruction:obsidilith", 680.0);
        bosses.put("cataclysm:ender_guardian", 820.0);                                 // Was 333!
        bosses.put("cataclysm:the_harbinger", 850.0);                                  // Was 390!
        bosses.put("cataclysm:scylla", 850.0);                                         // Was 390!
        bosses.put("block_factorys_bosses:underworld_knight", 880.0);                  // Was 250!
        bosses.put("cataclysm:ancient_remnant", 900.0);
        bosses.put("cataclysm:the_leviathan", 950.0);
        BOSS_TARGET_MAX_HP = Collections.unmodifiableMap(bosses);

        // --- Per-Boss Outgoing Damage Overrides (Applied dynamically to both existing & new bosses) ---
        // Prevents Tier 1 Frontier Guardians from one-shotting players in full Tier 1 Iron/Bronze armor
        // while keeping telegraphed heavy slams genuinely punishing (~55-75% of a player's HP bar).
        Map<String, Double> bossDmg = new LinkedHashMap<>();
        bossDmg.put("mowziesmobs:ferrous_wroughtnaut", 0.60);                          // Vertical slam 30 -> 18 raw (~13.7 HP vs Iron, was 30.4 HP one-shot!)
        bossDmg.put("mowziesmobs:umvuthi", 0.65);                                      // Supernova 30 -> 19.5 raw (~15.4 HP vs Iron); tones beam/sunstrike
        bossDmg.put("mowziesmobs:frostmaw", 0.75);                                     // Leap slam ~22 -> 16.5 raw (~12.0 HP vs Iron, was 22.3 HP one-shot!)
        bossDmg.put("mowziesmobs:sculptor", 0.75);                                     // Trims boulder/pillar burst for Tier 1 duels
        bossDmg.put("bosses_of_mass_destruction:void_blossom", 0.85);                  // Floor spikes 12 -> 10.2 raw (~6.2 HP vs Iron)
        BOSS_DAMAGE_MULTIPLIERS = Collections.unmodifiableMap(bossDmg);
    }

    /** Outgoing damage multiplier for bosses by tier (Tier 1 stays fair 1.0x; Tier 2-5 scale up). */
    public static double bossDamageMultiplierForTier(int tier) {
        return switch (tier) {
            case 1 -> 1.00;
            case 2 -> 1.25;
            case 3 -> 1.40;
            case 4 -> 1.55;
            default -> tier >= 5 ? 1.70 : 1.0;
        };
    }

    /** Resolves per-boss outgoing damage override first, falling back to tier-based scaling. */
    public static double bossDamageMultiplier(String entityId, int tier) {
        if (entityId != null) {
            Double override = BOSS_DAMAGE_MULTIPLIERS.get(entityId);
            if (override != null) {
                return override;
            }
        }
        return bossDamageMultiplierForTier(tier);
    }

    /** Flat bonus armor granted to bosses by tier so endgame players cannot melt bosses without shred/penetration. */
    public static double bossBonusArmorForTier(int tier) {
        return switch (tier) {
            case 1 -> 2.0;
            case 2 -> 6.0;
            case 3 -> 10.0;
            case 4 -> 14.0;
            default -> tier >= 5 ? 16.0 : 0.0;
        };
    }

    /**
     * Computes a smooth damage scale multiplier for Scorched Guns Neoforged firearms so:
     * 1) Extreme sustained-DPS / alpha outliers stay capped inside Synota's Tier 1-4 combat progression curve.
     * 2) Severely underpowered early black-powder / slow-reload Tier 1-2 combat guns (e.g. 2.7-4.8 raw DPS)
     *    receive a gentle floor boost so they remain competitive with Tier 0-1 bows and swords.
     */
    public static double computeScorchedGunScale(int tier, double rawShotDamage, double rawSustainedDps) {
        if (rawShotDamage <= 0.0 || rawSustainedDps <= 0.0) return 1.0;
        double maxSustainedDps;
        double maxShotAlpha;
        double minSustainedDps = 0.0;
        double maxBoost = 1.0;
        switch (tier) {
            case 0, 1 -> {
                maxSustainedDps = 12.0;
                maxShotAlpha = 20.0;
                minSustainedDps = 7.5;
                maxBoost = 1.85;
            }
            case 2 -> {
                maxSustainedDps = 16.0;
                maxShotAlpha = 26.0;
                minSustainedDps = 10.5;
                maxBoost = 1.65;
            }
            case 3 -> {
                maxSustainedDps = 21.5;
                maxShotAlpha = 32.0;
            }
            default -> { // Tier 4+
                maxSustainedDps = 28.0;
                maxShotAlpha = 42.0;
            }
        }
        double dpsScale = rawSustainedDps > maxSustainedDps ? (maxSustainedDps / rawSustainedDps) : 1.0;
        double alphaScale = rawShotDamage > maxShotAlpha ? (maxShotAlpha / rawShotDamage) : 1.0;
        double scale = Math.min(dpsScale, alphaScale);
        if (scale < 0.99) {
            return Math.max(0.12, scale);
        }
        // Gentle floor boost for slow-reloading Tier 1-2 combat firearms (exclude non-combat utility gadgets < 4 dmg)
        if (minSustainedDps > 0.0 && rawShotDamage >= 4.0 && rawSustainedDps < minSustainedDps) {
            double needed = minSustainedDps / rawSustainedDps;
            double alphaRoom = maxShotAlpha / rawShotDamage;
            double boosted = Math.min(maxBoost, Math.min(needed, alphaRoom));
            if (boosted > 1.02) {
                return boosted;
            }
        }
        return 1.0;
    }

    private static void addSet(Map<String, ArmorPieceTarget> map, String prefix,
                               int helm, int chest, int legs, int boots,
                               double tough, double kbRes) {
        map.put(prefix + "_helmet", new ArmorPieceTarget(helm, tough, kbRes));
        map.put(prefix + "_chestplate", new ArmorPieceTarget(chest, tough, kbRes));
        map.put(prefix + "_leggings", new ArmorPieceTarget(legs, tough, kbRes));
        map.put(prefix + "_boots", new ArmorPieceTarget(boots, tough, kbRes));
    }

    private static void addNaturesAuraSet(Map<String, ArmorPieceTarget> map, String prefix,
                                          int helm, int chest, int legs, int boots,
                                          double tough, double kbRes) {
        map.put(prefix + "_helmet", new ArmorPieceTarget(helm, tough, kbRes));
        map.put(prefix + "_chest", new ArmorPieceTarget(chest, tough, kbRes));
        map.put(prefix + "_pants", new ArmorPieceTarget(legs, tough, kbRes));
        map.put(prefix + "_shoes", new ArmorPieceTarget(boots, tough, kbRes));
    }
}
