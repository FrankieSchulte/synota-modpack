package com.synota.core.combat;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Single source of truth for Synota's DPS-driven combat balance across Tiers 0-5:
 * <ul>
 *   <li>Melee weapon stat overrides (target total attack damage &amp; attack speed)</li>
 *   <li>Melee special-ability / armor-piercing DPS contributions</li>
 *   <li>Ranged weapon (guns, bows, crossbows, cannons, thrown) stat profiles &amp; damage scaling</li>
 *   <li>Ammo / bullet / arrow / dart damage bonuses &amp; special effects</li>
 *   <li>Armor set progression overrides (eliminating tier inversions where T3 &lt; T2 Diamond)</li>
 *   <li>Boss HP rebalance targets aligned with Tier 1-4 expected player DPS &amp; solo TTK</li>
 * </ul>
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

    static {
        Map<String, MeleeOverride> melee = new LinkedHashMap<>();
        // --- Tier 2 Melee Alignment (target ~11.5-15.0 Est. DPS) ---
        melee.put("aether:zanite_sword", new MeleeOverride(7.5, Double.NaN));              // 12.0 DPS (was Iron-tier)
        melee.put("botania:manasteel_sword", new MeleeOverride(7.5, Double.NaN));          // 12.0 DPS (was Iron-tier)
        melee.put("terramity:sapphire_sword", new MeleeOverride(7.5, Double.NaN));         // 12.0 DPS
        melee.put("terramity:topaz_sword", new MeleeOverride(7.5, Double.NaN));            // 12.0 DPS
        melee.put("terramity:excalibur", new MeleeOverride(10.0, 1.20));                   // 12.0 raw + 2.2 beam = 14.2 DPS (moved T4->T2!)
        melee.put("terramity:gobs_claymore", new MeleeOverride(14.5, 0.90));               // 13.1 raw + 1.8 = 14.9 DPS (was 6.7!)

        // --- Tier 3 Melee Alignment (target ~15.0-20.5 Est. DPS) ---
        melee.put("minecraft:netherite_sword", new MeleeOverride(9.5, Double.NaN));        // 15.2 DPS (meaningful jump over Diamond 11.2)
        melee.put("minecraft:netherite_axe", new MeleeOverride(13.5, Double.NaN));         // 13.5 raw + shield break / heavy perks
        melee.put("botania:elementium_sword", new MeleeOverride(9.5, Double.NaN));         // 15.2 DPS (was 9.6!)
        melee.put("terramity:ruby_sword", new MeleeOverride(9.5, Double.NaN));             // 15.2 DPS (was 11.2!)
        melee.put("terramity:iridium_sword", new MeleeOverride(10.0, Double.NaN));         // 16.0 DPS (was 14.4)
        melee.put("terramity:hellspec_sword", new MeleeOverride(10.5, Double.NaN));        // 16.8 DPS
        melee.put("terramity:conductite_sword", new MeleeOverride(11.0, Double.NaN));      // 17.6 DPS
        melee.put("terramity:hellrok_gigaton_hammer", new MeleeOverride(16.5, 0.95));      // 15.7 raw + 2.8 slam = 18.5 DPS (was 10.8!)
        melee.put("terramity:hero_sword", new MeleeOverride(12.0, 1.45));                  // 17.4 raw + 1.5 = 18.9 DPS (moved T1->T3!)
        melee.put("malum:soul_stained_steel_sword", new MeleeOverride(9.5, Double.NaN));   // 15.2 DPS
        melee.put("malum:soul_stained_steel_scythe", new MeleeOverride(11.0, 1.40));       // 15.4 raw + reach/reap
        melee.put("bloodmagic:soulsword", new MeleeOverride(10.0, Double.NaN));            // 16.0 DPS
        melee.put("enderio:dark_steel_sword", new MeleeOverride(10.0, Double.NaN));        // 16.0 DPS
        melee.put("forbidden_arcanus:reinforced_deorum_sword", new MeleeOverride(10.0, Double.NaN));
        melee.put("forbidden_arcanus:draco_arcanus_sword", new MeleeOverride(11.5, Double.NaN)); // 18.4 DPS

        // --- Tier 4 Melee Alignment (target ~20.0-27.5 Est. DPS) ---
        melee.put("terramity:onyx_sword", new MeleeOverride(12.5, Double.NaN));            // 20.0 DPS (was 11.2 Diamond-tier!)
        melee.put("terramity:void_sword", new MeleeOverride(13.0, Double.NaN));            // 20.8 DPS (was 16.0)
        melee.put("terramity:reverium_sword", new MeleeOverride(13.5, Double.NaN));        // 21.6 DPS (was 17.6)
        melee.put("terramity:exodium_sword", new MeleeOverride(14.5, Double.NaN));         // 23.2 DPS (was 17.6)
        melee.put("terramity:guiding_moonlight", new MeleeOverride(15.5, 1.25));           // 19.4 raw + 3.5 wave = 22.9 DPS (was 13.2!)
        melee.put("terramity:devastation", new MeleeOverride(17.5, 1.20));                 // 21.0 raw + 3.0 blast = 24.0 DPS
        melee.put("terramity:murasama", new MeleeOverride(14.0, 1.75));                    // 24.5 raw + 2.5 dash = 27.0 DPS (trimmed from 28.8 raw)
        melee.put("botania:terra_sword", new MeleeOverride(12.5, Double.NaN));             // 20.0 raw + 3.0 mana beam = 23.0 DPS
        melee.put("mekanismtools:osmium_sword", new MeleeOverride(12.5, Double.NaN));      // 20.0 DPS
        melee.put("mekanismtools:refined_glowstone_sword", new MeleeOverride(13.0, Double.NaN)); // 20.8 DPS
        melee.put("mekanismtools:refined_obsidian_sword", new MeleeOverride(14.5, Double.NaN));  // 23.2 DPS
        melee.put("enigmaticlegacy:etherium_sword", new MeleeOverride(14.0, Double.NaN));  // 22.4 DPS
        MELEE_OVERRIDES = Collections.unmodifiableMap(melee);

        // --- Melee Ability & Armor-Pierce DPS Contributions ---
        Map<String, AbilityBonus> ab = new LinkedHashMap<>();
        ab.put("mowziesmobs:wrought_axe", new AbilityBonus(2.4, 15.0, "Shockwave slam + cleave"));
        ab.put("mowziesmobs:naga_fang_dagger", new AbilityBonus(1.8, 10.0, "Venom DoT on hit"));
        ab.put("mowziesmobs:earthrend_gauntlet", new AbilityBonus(2.5, 10.0, "Seismic uppercut"));
        ab.put("aether:flaming_sword", new AbilityBonus(1.6, 0.0, "Ignites target"));
        ab.put("aether:lightning_sword", new AbilityBonus(2.2, 0.0, "Lightning strike proc"));
        ab.put("aether:holy_sword", new AbilityBonus(2.0, 0.0, "Bonus vs undead"));
        ab.put("aether:vampire_blade", new AbilityBonus(0.8, 0.0, "Life steal on hit"));
        ab.put("aether:hammer_of_kingbdogz", new AbilityBonus(2.5, 0.0, "Ranged hammer wave"));
        ab.put("deep_aether:storm_sword", new AbilityBonus(2.2, 0.0, "Storm knockback arc"));
        ab.put("terramity:excalibur", new AbilityBonus(2.2, 10.0, "Radiant sword beam"));
        ab.put("terramity:gobs_claymore", new AbilityBonus(1.8, 12.0, "Heavy cleave slam"));
        ab.put("terramity:icebrand", new AbilityBonus(1.8, 0.0, "Frost slash wave"));
        ab.put("terramity:crescent_moonblade", new AbilityBonus(2.0, 0.0, "Lunar arc slash"));
        ab.put("terramity:hero_sword", new AbilityBonus(1.5, 10.0, "Heroic strike aura"));
        ab.put("terramity:duskrok_greatsword", new AbilityBonus(2.6, 15.0, "Dusk shockwave"));
        ab.put("terramity:hellrok_gigaton_hammer", new AbilityBonus(2.8, 20.0, "Seismic crater slam"));
        ab.put("terramity:stratus_storm_ruler", new AbilityBonus(3.0, 10.0, "Tempest wind wave"));
        ab.put("terramity:guiding_moonlight", new AbilityBonus(3.5, 15.0, "Moonlight energy wave"));
        ab.put("terramity:devastation", new AbilityBonus(3.0, 20.0, "Explosive slam"));
        ab.put("terramity:murasama", new AbilityBonus(2.5, 25.0, "High-frequency dash slash"));
        ab.put("terramity:unholy_lance", new AbilityBonus(3.2, 20.0, "Unholy impale charge"));
        ab.put("terramity:axe_of_unholy_divinity", new AbilityBonus(3.5, 20.0, "Divine rend burst"));
        ab.put("terramity:sword_of_the_imprisoned", new AbilityBonus(14.0, 20.0, "Soul-burst proc scaling"));
        ab.put("botania:star_sword", new AbilityBonus(2.6, 0.0, "Falling star barrage"));
        ab.put("botania:thunder_sword", new AbilityBonus(2.8, 0.0, "Chain lightning arc"));
        ab.put("botania:terra_sword", new AbilityBonus(3.0, 10.0, "Mana beam projectile"));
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
        ab.put("cataclysm:ceraunus", new AbilityBonus(4.0, 15.0, "Tidal anchor wave"));
        ab.put("cataclysm:astrape", new AbilityBonus(4.5, 15.0, "Lightning spear bolt"));
        ab.put("cataclysm:ancient_spear", new AbilityBonus(2.5, 12.0, "Sandstorm thrust"));
        ab.put("wom:solar", new AbilityBonus(4.0, 20.0, "Solar ignition combo"));
        ab.put("wom:moonless", new AbilityBonus(3.5, 18.0, "Lunar crescent sweep"));
        ab.put("wom:antitheus", new AbilityBonus(4.5, 22.0, "Blackhole scythe harvest"));
        ab.put("wom:agony", new AbilityBonus(2.8, 25.0, "Armor-piercing spear thrust"));
        ab.put("wom:ruine", new AbilityBonus(2.6, 15.0, "Comet plunge"));
        ab.put("wom:satsujin", new AbilityBonus(3.0, 18.0, "Iaijutsu draw flash"));
        ab.put("wom:torment", new AbilityBonus(3.5, 18.0, "Berserker cleave"));
        ab.put("enigmaticlegacy:ender_slayer", new AbilityBonus(3.5, 20.0, "End-slaying cleave"));
        ab.put("enigmaticlegacy:astral_breaker", new AbilityBonus(3.0, 15.0, "Astral shockwave"));
        ab.put("enigmaticlegacy:the_infinitum", new AbilityBonus(5.0, 25.0, "Eldritch siphon burst"));
        ab.put("irons_spellbooks:spellbreaker", new AbilityBonus(2.2, 10.0, "Arcane silence slash"));
        ab.put("irons_spellbooks:boreal_blade", new AbilityBonus(1.8, 0.0, "Frostbite chill"));
        MELEE_ABILITIES = Collections.unmodifiableMap(ab);

        // --- Ranged Weapon Profiles (Exact Bytecode Stats + Rebalance Multipliers) ---
        Map<String, RangedProfile> ranged = new LinkedHashMap<>();
        // Vanilla Bows, Crossbows & Thrown
        ranged.put("minecraft:bow", new RangedProfile(9.0, 1, 0.90, 0, 0.0, 0.0, 1.0, "Arrow", "Full draw (~1.0s)"));
        ranged.put("minecraft:crossbow", new RangedProfile(9.0, 1, 0.80, 0, 0.0, 0.0, 1.0, "Arrow / Firework", "1.25s load time"));
        ranged.put("minecraft:trident", new RangedProfile(8.0, 1, 1.10, 0, 0.0, 0.0, 1.0, "Self (Thrown)", "Melee + Thrown"));

        // Aether / Deep Aether / Aether Redux Ranged
        ranged.put("aether:phoenix_bow", new RangedProfile(10.5, 1, 0.95, 0, 0.0, 1.8, 1.0, "Arrow", "Flaming arrows"));
        ranged.put("deep_aether:storm_bow", new RangedProfile(11.5, 1, 0.95, 0, 0.0, 1.5, 1.0, "Arrow", "High-velocity storm shot"));
        ranged.put("aether_redux:subzero_crossbow", new RangedProfile(11.0, 1, 0.85, 0, 0.0, 1.6, 1.0, "Arrow", "Freezes target"));
        ranged.put("aether:golden_dart_shooter", new RangedProfile(4.0, 1, 2.50, 0, 0.0, 0.0, 1.0, "Golden Dart", "Rapid dart fire"));
        ranged.put("aether:poison_dart_shooter", new RangedProfile(4.0, 1, 2.50, 0, 0.0, 2.0, 1.0, "Poison Dart", "Inflicts Poison"));
        ranged.put("aether:enchanted_dart_shooter", new RangedProfile(6.0, 1, 2.50, 0, 0.0, 0.0, 1.0, "Enchanted Dart", "High-velocity dart"));
        ranged.put("aether_redux:veridium_dart_shooter", new RangedProfile(5.5, 1, 2.50, 0, 0.0, 0.0, 1.0, "Any Dart", "Fast dart launcher"));
        ranged.put("aether_redux:infused_veridium_dart_shooter", new RangedProfile(7.0, 1, 2.80, 0, 0.0, 0.0, 1.0, "Any Dart", "Empowered rapid fire"));
        ranged.put("aether:lightning_knife", new RangedProfile(6.5, 1, 2.00, 0, 0.0, 2.0, 1.0, "Consumed Knife", "Calls lightning"));

        // Terramity Firearms & Heavy Ordnance (Derived from bytecode *RightclickedProcedure)
        // Tier 1 Guns (~9.0-11.5 sustained DPS)
        ranged.put("terramity:flintlock_pistol", new RangedProfile(19.5, 1, 1.43, 1, 3.80, 0.0, 1.00, "Copper Round", "High alpha, slow reload"));
        ranged.put("terramity:basic_pistol", new RangedProfile(8.5, 1, 4.00, 5, 2.40, 0.0, 0.90, "Copper Round", "Fast sidearm"));
        ranged.put("terramity:blunderbuss", new RangedProfile(2.2, 8, 0.87, 1, 1.50, 0.0, 1.00, "Copper Round", "8-pellet close blast"));
        ranged.put("terramity:flare_gun", new RangedProfile(6.0, 1, 1.67, 1, 1.35, 2.0, 1.00, "Copper Round", "Ignites target & area"));

        // Tier 2 Guns (~11.5-14.5 sustained DPS)
        ranged.put("terramity:basic_rifle", new RangedProfile(8.5, 1, 1.54, 5, 2.40, 0.0, 1.45, "Gold Round", "Marksman rifle (rebalanced)"));
        ranged.put("terramity:plague_pistol", new RangedProfile(12.0, 1, 2.00, 7, 2.25, 2.2, 0.90, "Gold Round", "Poison/Wither burst"));
        ranged.put("terramity:sawed_off_shotgun", new RangedProfile(4.5, 6, 2.86, 2, 1.60, 0.0, 0.65, "Daemonium Shotshells", "6-pellet close burst"));
        ranged.put("terramity:pump_action_shotgun", new RangedProfile(4.2, 6, 1.40, 5, 3.20, 0.0, 0.72, "Daemonium Shotshells", "6-pellet tactical spread"));
        ranged.put("terramity:handcannon", new RangedProfile(18.0, 1, 0.62, 0, 0.0, 2.0, 1.00, "Throwing Bomb", "Explosive cannonball"));

        // Tier 3 Guns (~15.0-19.5 sustained DPS)
        ranged.put("terramity:advanced_pistol", new RangedProfile(8.0, 1, 3.33, 15, 4.00, 0.0, 1.12, "Gold Round", "15-round tactical pistol"));
        ranged.put("terramity:suppressed_advanced_pistol", new RangedProfile(7.4, 1, 3.33, 15, 4.00, 0.5, 1.15, "Gold Round", "Suppressed low-spread"));
        ranged.put("terramity:advanced_automatic_rifle", new RangedProfile(5.0, 1, 4.44, 30, 2.90, 0.0, 1.08, "Gold Round", "Full-auto assault rifle"));
        ranged.put("terramity:advanced_burst_rifle", new RangedProfile(5.5, 3, 1.80, 30, 2.85, 0.0, 1.05, "Gold Round", "3-round precision burst"));
        ranged.put("terramity:elite_rifle", new RangedProfile(17.5, 1, 0.69, 5, 2.05, 0.0, 1.65, "Gold Round", "Heavy DMR (rebalanced)"));
        ranged.put("terramity:anti_material_rifle", new RangedProfile(28.5, 1, 0.80, 4, 4.15, 0.0, 1.35, "Dimlite Round", "Armor-piercing sniper"));
        ranged.put("terramity:conductite_laser_rifle", new RangedProfile(8.0, 1, 2.22, 100, 2.60, 0.0, 1.02, "Battery Charge", "100-shot laser carbine"));
        ranged.put("terramity:vulcan", new RangedProfile(4.0, 1, 5.00, 27, 1.75, 1.5, 1.15, "Iridium Round", "Shadowflame minigun"));
        ranged.put("terramity:rocket_launcher", new RangedProfile(24.0, 1, 0.62, 1, 2.15, 4.0, 1.00, "Virentium Rocket", "High-explosive AoE"));
        ranged.put("terramity:meteor_cannon", new RangedProfile(28.0, 1, 0.71, 1, 1.65, 5.0, 1.00, "Virentium Rocket", "Meteor impact blast"));
        ranged.put("terramity:railgun", new RangedProfile(40.0, 1, 0.044, 0, 0.0, 0.0, 1.25, "Energy Charge", "Piercing railbeam (22.5s CD)"));

        // Tier 4 Guns (~20.0-26.5 sustained DPS)
        ranged.put("terramity:antimatter_rifle", new RangedProfile(44.0, 1, 0.56, 5, 2.75, 0.0, 1.25, "Antimatter Round", "Endgame antimatter sniper"));

        // Botania / Ars / Iron's Spells / Mekanism / Cataclysm / BiC / WoM / Eternal Starlight / Mowzie / IF / Orbital Railgun
        ranged.put("botania:livingwood_bow", new RangedProfile(9.5, 1, 1.00, 0, 0.0, 0.0, 1.0, "Arrow", "Self-repairing w/ Mana"));
        ranged.put("botania:crystal_bow", new RangedProfile(11.5, 1, 1.25, 0, 0.0, 0.0, 1.20, "Mana (No Arrows)", "Fast mana arrows"));
        ranged.put("botania:mana_gun", new RangedProfile(10.0, 1, 1.60, 0, 0.0, 0.0, 1.0, "Mana Burst Lens", "Customizable lens burst"));
        ranged.put("botania:flare_chakram", new RangedProfile(12.0, 1, 1.20, 0, 0.0, 1.8, 1.0, "Self (Returning)", "Bouncing fiery chakram"));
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
        ranged.put("born_in_chaos_v1:pumpkinhandgun", new RangedProfile(14.0, 1, 0.95, 0, 0.0, 2.0, 1.0, "Pumpkin Bullets", "Explosive pumpkin slug"));
        ranged.put("mynethersdelight:powder_cannon", new RangedProfile(16.0, 1, 0.90, 0, 0.0, 3.0, 1.0, "Gunpowder", "Blast shotgun cannon"));
        ranged.put("wom:ender_blaster", new RangedProfile(11.0, 1, 2.00, 0, 0.0, 2.0, 1.0, "Energy", "Rapid void blaster"));
        ranged.put("mowziesmobs:blowgun", new RangedProfile(4.0, 1, 1.80, 0, 0.0, 1.8, 1.0, "Blow Dart", "Poison dart"));
        ranged.put("mowziesmobs:spear", new RangedProfile(7.0, 1, 1.20, 0, 0.0, 0.0, 1.0, "Self (Melee/Thrown)", "Early reach spear"));
        ranged.put("bloodmagic:throwing_dagger", new RangedProfile(9.0, 1, 1.80, 0, 0.0, 0.0, 1.0, "Consumed", "Fast thrown dagger"));
        ranged.put("bloodmagic:throwing_dagger_syringe", new RangedProfile(9.0, 1, 1.80, 0, 0.0, 2.5, 1.0, "Consumed", "Applies potion flask"));
        ranged.put("tconstruct:flint_shuriken", new RangedProfile(4.5, 1, 2.20, 0, 0.0, 0.0, 1.0, "Consumed", "Fast throwing star"));
        ranged.put("tconstruct:quartz_shuriken", new RangedProfile(6.5, 1, 2.20, 0, 0.0, 0.0, 1.0, "Consumed", "Sharp throwing star"));
        ranged.put("industrialforegoing:infinity_launcher", new RangedProfile(16.0, 1, 1.40, 0, 0.0, 2.0, 1.0, "Biofuel / FE", "Scaling tier launcher"));
        ranged.put("industrialforegoing:infinity_trident", new RangedProfile(16.0, 1, 1.40, 0, 0.0, 2.5, 1.0, "FE (Returning)", "Scaling tier trident"));
        ranged.put("orbital_railgun:orbital_railgun", new RangedProfile(80.0, 1, 1.0 / 120.0, 0, 0.0, 0.0, 1.0, "Orbital Strike (120s CD)", "16-block orbital annihilation beam"));
        // Eternal Starlight Ranged
        ranged.put("eternal_starlight:starfall_longbow", new RangedProfile(12.0, 1, 0.90, 0, 0.0, 2.5, 1.0, "Arrow", "Summons starfall on hit"));
        ranged.put("eternal_starlight:bow_of_blood", new RangedProfile(11.5, 1, 1.00, 0, 0.0, 2.0, 1.0, "Arrow", "Blood-empowered shots"));
        ranged.put("eternal_starlight:crystal_crossbow", new RangedProfile(12.0, 1, 0.85, 0, 0.0, 1.5, 1.0, "Arrow", "Crystal-piercing bolts"));
        ranged.put("eternal_starlight:mechanical_crossbow", new RangedProfile(13.0, 1, 1.10, 0, 0.0, 1.5, 1.0, "Arrow", "High-tension autoload"));
        ranged.put("eternal_starlight:moonring_bow", new RangedProfile(13.5, 1, 1.05, 0, 0.0, 3.0, 1.0, "Arrow", "Lunar energy arrows"));
        ranged.put("eternal_starlight:wilt_crossbow", new RangedProfile(12.5, 1, 0.90, 0, 0.0, 2.0, 1.0, "Arrow", "Inflicts Wither"));
        ranged.put("eternal_starlight:flowglaze_bow", new RangedProfile(12.0, 1, 1.00, 0, 0.0, 2.0, 1.0, "Arrow", "Freezing crystal arrows"));
        ranged.put("eternal_starlight:chakram", new RangedProfile(10.0, 1, 1.30, 0, 0.0, 0.0, 1.0, "Self (Returning)", "Returning thrown blade"));
        ranged.put("eternal_starlight:glacite_boomerang", new RangedProfile(11.0, 1, 1.25, 0, 0.0, 1.2, 1.0, "Self (Returning)", "Chilling boomerang"));
        ranged.put("eternal_starlight:thermal_springstone_boomerang", new RangedProfile(11.5, 1, 1.25, 0, 0.0, 1.5, 1.0, "Self (Returning)", "Burning boomerang"));
        RANGED_PROFILES = Collections.unmodifiableMap(ranged);

        // --- Bullets, Shells, Darts & Arrows ---
        Map<String, AmmoProfile> ammo = new LinkedHashMap<>();
        ammo.put("minecraft:arrow", new AmmoProfile(0.0, 0.0, "Standard projectile (uses bow/crossbow base damage)", "Bows & Crossbows"));
        ammo.put("minecraft:spectral_arrow", new AmmoProfile(0.0, 0.0, "Applies Glowing (10s) to hit targets", "Bows & Crossbows"));
        ammo.put("minecraft:tipped_arrow", new AmmoProfile(0.0, 1.5, "Applies potion effect on hit (Poison/Harming adds bonus dmg)", "Bows & Crossbows"));
        ammo.put("aether:golden_dart", new AmmoProfile(0.0, 0.0, "Base 4.0 dart damage", "Aether Dart Shooters"));
        ammo.put("aether:poison_dart", new AmmoProfile(0.0, 2.0, "Inflicts Poison DoT on hit", "Aether Dart Shooters"));
        ammo.put("aether:enchanted_dart", new AmmoProfile(2.0, 0.0, "+2.0 bonus Ranged Damage over Golden Dart", "Aether Dart Shooters"));
        ammo.put("terramity:copper_round", new AmmoProfile(0.0, 0.0, "Light caliber (damage determined by firearm)", "Flintlock, Basic Pistol, Blunderbuss, Flare Gun"));
        ammo.put("terramity:gold_round", new AmmoProfile(0.0, 0.0, "Medium caliber (damage determined by firearm)", "Basic/Elite/Auto/Burst Rifles, Advanced & Plague Pistols"));
        ammo.put("terramity:daemonium_shotshells", new AmmoProfile(0.0, 0.0, "6-pellet spread buckshot (damage determined by shotgun)", "Sawed-Off & Pump-Action Shotguns"));
        ammo.put("terramity:dimlite_round", new AmmoProfile(0.0, 0.0, "High-velocity armor-piercing heavy caliber", "Anti-Material Rifle"));
        ammo.put("terramity:iridium_round", new AmmoProfile(0.0, 1.5, "High-rate Shadowflame minigun rounds", "Vulcan Minigun"));
        ammo.put("terramity:antimatter_round", new AmmoProfile(0.0, 0.0, "Ultra-velocity endgame antimatter round", "Antimatter Rifle"));
        ammo.put("terramity:virentium_rocket", new AmmoProfile(0.0, 4.0, "Explosive ordnance payload (AoE blast)", "Rocket Launcher & Meteor Cannon"));
        ammo.put("terramity:throwing_bomb", new AmmoProfile(0.0, 2.0, "Explosive cannon ammo / throwable bomb", "Handcannon"));
        ammo.put("terramity:shadowflame_bullet", new AmmoProfile(0.0, 1.5, "Inflicts Shadowflame burn on hit", "Shadowflame Firearms"));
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
        addSet(armor, "botania:manasteel", 3, 8, 5, 3, 1.5, 0.0);                      // 19 total, 6 tough (was 15/0!)
        addSet(armor, "terramity:virentium_armor", 3, 9, 6, 3, 2.0, 0.0);              // 21 total, 8 tough (trimmed from 24/12!)
        addSet(armor, "terramity:cosmilite_armor", 3, 9, 6, 3, 2.0, 0.0);              // 21 total, 8 tough (trimmed from 24/12!)
        addSet(armor, "eternal_starlight:amaramber", 3, 7, 6, 3, 1.0, 0.0);            // 19 total, 4 tough (was 14/0)
        addSet(armor, "eternal_starlight:deepsilver", 3, 8, 6, 3, 1.5, 0.1);           // 20 total, 6 tough (was 15/2)
        addSet(armor, "eternal_starlight:thermal_springstone", 3, 8, 6, 3, 1.5, 0.0);  // 20 total, 6 tough (was 16/2)
        addSet(armor, "eternal_starlight:glacite", 3, 8, 6, 3, 1.5, 0.0);              // 20 total, 6 tough (was 17/2)

        // T3 fixes (Target 21-25 armor, 10-14 tough — ALL strictly >= Diamond 20/8!)
        addSet(armor, "minecraft:netherite", 3, 9, 7, 3, 3.0, 0.1);                    // 22 total, 12 tough, 0.4 KB (true upgrade over Diamond!)
        addSet(armor, "terramity:ruby_armor", 4, 9, 6, 4, 3.0, 0.05);                  // 23 total, 12 tough (was 20/8!)
        addSet(armor, "botania:elementium", 3, 9, 7, 3, 3.0, 0.05);                    // 22 total, 12 tough (was 15/0!)
        addBloodMagicLiving(armor, 3, 9, 7, 3, 2.5, 0.05);                             // 22 total, 10 tough (was 15/0!)
        addSet(armor, "malum:soul_stained_steel", 4, 9, 6, 4, 3.0, 0.05);              // 23 total, 12 tough (was 18/4!)
        addSet(armor, "forbidden_arcanus:mortem", 3, 9, 6, 3, 2.5, 0.0);               // 21 total, 10 tough (was 11/4!)
        addSet(armor, "forbidden_arcanus:draco_arcanus", 4, 10, 7, 4, 3.5, 0.1);       // 25 total, 14 tough (trimmed from 30!)
        addSet(armor, "terramity:conductite_armor", 4, 10, 7, 4, 3.5, 0.1);            // 25 total, 14 tough (trimmed from 28/16!)
        armor.put("terramity:conductite_scouter_helmet", new ArmorPieceTarget(4, 3.5, 0.1));
        addSet(armor, "eternal_starlight:unrealium", 3, 9, 7, 3, 3.0, 0.05);           // 22 total, 12 tough (was 20/2!)

        // T4 fixes (Target 26-30 armor, 14-18 tough — ALL strictly > T3!)
        addSet(armor, "terramity:onyx_armor", 5, 9, 8, 5, 4.0, 0.1);                   // 27 total, 16 tough (was 20/8 Diamond-tier!)
        addSet(armor, "mekanismtools:osmium", 4, 10, 8, 4, 3.5, 0.05);                 // 26 total, 14 tough (was 21/12)
        addSet(armor, "mekanismtools:refined_glowstone", 4, 10, 8, 4, 4.0, 0.05);      // 26 total, 16 tough (was 20/0!)
        addSet(armor, "botania:terrasteel", 5, 9, 8, 5, 4.0, 0.1);                     // 27 total, 16 tough (was 20/12!)
        addSet(armor, "enigmaticlegacy:etherium", 5, 10, 8, 5, 4.5, 0.1);              // 28 total, 18 tough (was 24/16)
        addSet(armor, "forbidden_arcanus:tyr", 5, 11, 9, 5, 4.5, 0.15);                // 30 total, 18 tough (trimmed from 37!)
        ARMOR_OVERRIDES = Collections.unmodifiableMap(armor);

        // --- Boss Max HP Rebalance Targets (aligned to Synota Tier 1-4 DPS curves) ---
        Map<String, Double> bosses = new LinkedHashMap<>();
        // Tier 1 Frontier Bosses (~10.5 DPS -> 25-40s solo TTK)
        bosses.put("mowziesmobs:frostmaw", 215.0);                                     // Was 250 HP
        bosses.put("bosses_of_mass_destruction:void_blossom", 230.0);                  // Was 350 HP (Tier 1 Frontier Boss)
        // Tier 2 Aether & BiC Bosses (~13.5 DPS -> 35-50s solo TTK)
        bosses.put("aether:slider", 260.0);                                            // Was 400 HP (pickaxe-only!)
        bosses.put("aether:valkyrie_queen", 300.0);                                    // Was 500 HP!
        bosses.put("aether:sun_spirit", 320.0);                                        // Was 500 HP!
        bosses.put("born_in_chaos_v1:lord_pumpkinhead", 360.0);                        // Was 666 HP + 20 armor!
        bosses.put("born_in_chaos_v1:lord_pumpkinhead_withouta_horse", 240.0);         // Was 400 HP!
        bosses.put("born_in_chaos_v1:lord_pumpkinhead_head", 140.0);                   // Was 200 HP!
        // Tier 3-4 BOMD Bosses (prevent melting too fast at T3/T4 DPS)
        bosses.put("bosses_of_mass_destruction:gauntlet", 360.0);                      // Was 250 HP (T3 Nether)
        bosses.put("bosses_of_mass_destruction:lich", 380.0);                          // Was 300 HP (T3)
        bosses.put("bosses_of_mass_destruction:obsidilith", 480.0);                    // Was 300 HP (T4 End)
        BOSS_TARGET_MAX_HP = Collections.unmodifiableMap(bosses);
    }

    private static void addSet(Map<String, ArmorPieceTarget> map, String prefix,
                               int helm, int chest, int legs, int boots,
                               double tough, double kbRes) {
        map.put(prefix + "_helmet", new ArmorPieceTarget(helm, tough, kbRes));
        map.put(prefix + "_chestplate", new ArmorPieceTarget(chest, tough, kbRes));
        map.put(prefix + "_leggings", new ArmorPieceTarget(legs, tough, kbRes));
        map.put(prefix + "_boots", new ArmorPieceTarget(boots, tough, kbRes));
    }

    private static void addBloodMagicLiving(Map<String, ArmorPieceTarget> map,
                                            int helm, int chest, int legs, int boots,
                                            double tough, double kbRes) {
        map.put("bloodmagic:livinghelmet", new ArmorPieceTarget(helm, tough, kbRes));
        map.put("bloodmagic:livingplate", new ArmorPieceTarget(chest, tough, kbRes));
        map.put("bloodmagic:livingleggings", new ArmorPieceTarget(legs, tough, kbRes));
        map.put("bloodmagic:livingboots", new ArmorPieceTarget(boots, tough, kbRes));
    }
}
