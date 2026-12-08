package com.synota.core.progression;

import com.synota.core.SynotaCore;
import com.synota.core.combat.CombatBalanceTable;
import com.synota.core.skills.WeaponClassifier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;

import java.util.Locale;
import java.util.Set;

/**
 * Aligns item {@link DataComponents#RARITY} across Synota 2.0's 350+ mods so players can tell
 * at a glance—via item name colors, Loot Beams Refork light beams, and Legendary Tooltips gilded
 * borders—whether a dropped item is common clutter or a valuable Tier 1-5 relic, weapon, armor,
 * trophy, coin, or endgame machine.
 *
 * <p>Strictly upgrades rarity floors (never downgrades an item whose upstream rarity is already
 * higher) and leaves everyday terrain blocks, seeds, stone/wood gear, and Copper coins as
 * {@link Rarity#COMMON} so loot beams stay crisp and noise-free.
 */
public final class ItemRarityHandler {
    private static final Set<String> EPIC_SIMPLYSWORDS = Set.of(
            "simplyswords:arcanethyst", "simplyswords:awakened_lichblade", "simplyswords:brimstone_claymore",
            "simplyswords:caelestis", "simplyswords:dawnquiver", "simplyswords:dreadtide",
            "simplyswords:enigma", "simplyswords:harbinger", "simplyswords:hearthflame",
            "simplyswords:ionbound_stormscale", "simplyswords:livyatan", "simplyswords:mjolnir",
            "simplyswords:ribboncleaver", "simplyswords:riftmane", "simplyswords:soulkeeper",
            "simplyswords:soulpyre", "simplyswords:soulrender", "simplyswords:soulstalker",
            "simplyswords:stars_edge", "simplyswords:stormbringer", "simplyswords:storms_edge",
            "simplyswords:sunfire", "simplyswords:the_devourer", "simplyswords:thunderbrand",
            "simplyswords:watcher_claymore", "simplyswords:watching_warglaive"
    );

    private static final Set<String> RARE_SIMPLYSWORDS = Set.of(
            "simplyswords:bramblethorn", "simplyswords:molten_edge", "simplyswords:wickpiercer",
            "simplyswords:whisperwind", "simplyswords:magiblade", "simplyswords:emberblade",
            "simplyswords:frostfall", "simplyswords:flamewind", "simplyswords:frostbite",
            "simplyswords:toxic_longsword", "simplyswords:twilight_emblem", "simplyswords:slumbering_lichblade",
            "simplyswords:waking_lichblade", "simplyswords:twisted_blade"
    );

    private static final Set<String> EPIC_SCGUNS = Set.of(
            "scguns:astella", "scguns:carapice", "scguns:dark_matter", "scguns:dozier_rl",
            "scguns:earths_corpse", "scguns:flayed_god", "scguns:gauss_rifle", "scguns:locust",
            "scguns:lone_wonder", "scguns:nervepinch", "scguns:newborn_cyst", "scguns:plasgun",
            "scguns:prima_materia", "scguns:rat_king_and_queen", "scguns:raygun", "scguns:sculk_resonator",
            "scguns:shellurker", "scguns:sterilizer", "scguns:super_shotgun", "scguns:terra_incognita",
            "scguns:weevil"
    );

    private ItemRarityHandler() {}

    public static void onModifyDefaultComponents(ModifyDefaultComponentsEvent event) {
        int upgraded = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            ResourceLocation rl = BuiltInRegistries.ITEM.getKey(item);
            Rarity target = resolveSynotaRarity(item, rl);
            if (target == null || target == Rarity.COMMON) continue;

            Rarity current = item.components().getOrDefault(DataComponents.RARITY, Rarity.COMMON);
            if (target.ordinal() > current.ordinal()) {
                final Rarity finalTarget = target;
                event.modify(item, builder -> builder.set(DataComponents.RARITY, finalTarget));
                upgraded++;
            }
        }
        SynotaCore.LOGGER.info("Synota ItemRarityHandler aligned default rarity tiers on {} items for Loot Beams & Legendary Tooltips.", upgraded);
    }

    private static Rarity resolveSynotaRarity(Item item, ResourceLocation rl) {
        String ns = rl.getNamespace().toLowerCase(Locale.ROOT);
        String path = rl.getPath().toLowerCase(Locale.ROOT);
        String id = ns + ":" + path;

        // 1. Terraria-Standard Lightman's Currency Coins
        if ("lightmanscurrency".equals(ns)) {
            if ("coin_emerald".equals(path)) return Rarity.EPIC;      // Platinum Coin
            if ("coin_gold".equals(path)) return Rarity.RARE;         // Gold Coin
            if ("coin_iron".equals(path)) return Rarity.UNCOMMON;     // Silver Coin
            return Rarity.COMMON;
        }

        // 2. Custom Synota Progression Items (defense-in-depth alongside KubeJS startup .rarity())
        if ("synota".equals(ns)) {
            if (path.contains("void_guardian") || path.contains("apex_") || path.contains("convergence_")
                    || path.contains("nether_lord") || path.endsWith("_t4") || path.equals("skill_tome_major")) {
                return Rarity.EPIC;
            }
            if (path.contains("trophy") || path.contains("reroll") || path.endsWith("_t3")) {
                return Rarity.RARE;
            }
            return Rarity.UNCOMMON;
        }

        // 3. Tier 4-5 Apex & Boss Endgame Gear (EPIC)
        if ("orbital_railgun".equals(ns)) return Rarity.EPIC;
        if ("modern_industrialization".equals(ns) && path.startsWith("quantum_")) return Rarity.EPIC;
        if ("extended_industrialization".equals(ns)) {
            if (path.contains("quantum") || path.equals("nano_gravichestplate")
                    || path.equals("processing_array") || path.equals("tesla_tower")
                    || path.equals("nano_saber") || path.equals("ultimate_laser_drill")) {
                return Rarity.EPIC;
            }
            if (path.startsWith("nano_") || path.equals("nyano_helmet")
                    || path.equals("electric_chainsaw") || path.equals("electric_mining_drill")
                    || path.contains("hv_solar") || path.contains("lethal_tesla")) {
                return Rarity.RARE;
            }
            if (path.equals("steam_chainsaw") || path.contains("large_steam") || path.contains("large_electric")) {
                return Rarity.UNCOMMON;
            }
            return Rarity.COMMON;
        }
        if ("mekanism".equals(ns)) {
            if (path.startsWith("mekasuit_") || path.equals("meka_tool") || path.startsWith("qio_")
                    || path.contains("antimatter") || path.contains("polonium") || path.contains("plutonium")) {
                return Rarity.EPIC;
            }
            if (path.equals("digital_miner") || path.equals("atomic_disassembler")
                    || path.equals("electric_bow") || path.equals("jetpack_armored")) {
                return Rarity.RARE;
            }
            return Rarity.COMMON;
        }
        if ("mekanismtools".equals(ns)) {
            if (path.startsWith("refined_obsidian_")) return Rarity.EPIC;
            if (path.startsWith("refined_glowstone_") || path.startsWith("osmium_")) return Rarity.RARE;
            return Rarity.COMMON;
        }
        if ("cataclysm".equals(ns)) {
            if (isCombatOrGear(item, path) || path.contains("ignitium") || path.contains("cursium")
                    || path.contains("witherite") || path.equals("void_core")
                    || path.equals("essence_of_the_storm") || path.contains("_eye")) {
                return Rarity.EPIC;
            }
            return Rarity.COMMON;
        }
        if ("cataclysm_spellbooks".equals(ns) && (isCombatOrGear(item, path) || path.contains("spell_book") || path.contains("staff") || path.contains("disc_driver"))) {
            return Rarity.EPIC;
        }
        if ("block_factorys_bosses".equals(ns)) {
            if (path.startsWith("knight_") || path.startsWith("dragon_") || path.startsWith("kraken_")) return Rarity.EPIC;
            if (isCombatOrGear(item, path)) return Rarity.RARE;
            return Rarity.COMMON;
        }
        if ("industrialforegoing".equals(ns) && path.startsWith("infinity_")) return Rarity.EPIC;
        if ("oritech".equals(ns)) {
            if (path.startsWith("promethium_") || path.startsWith("exo_") || path.contains("enderic_")) return Rarity.EPIC;
            if (path.equals("chainsaw") || path.equals("electric_mace")) return Rarity.RARE;
            return Rarity.COMMON;
        }
        if ("justdirethings".equals(ns)) {
            if (path.startsWith("eclipsealloy_") || path.equals("time_wand")) return Rarity.EPIC;
            if (path.startsWith("celestigem_")) return Rarity.RARE;
            if (path.startsWith("blazegold_") || path.startsWith("ferricore_")) return Rarity.UNCOMMON;
            return Rarity.COMMON;
        }
        if ("naturesaura".equals(ns)) {
            if (path.startsWith("depth_")) return Rarity.EPIC;
            if (path.startsWith("sky_")) return Rarity.RARE;
            if (path.startsWith("infused_iron_")) return Rarity.UNCOMMON;
            return Rarity.COMMON;
        }
        if ("forbidden_arcanus".equals(ns)) {
            if (path.startsWith("tyr_") || path.equals("eternal_stella") || path.startsWith("draco_arcanus_")) return Rarity.EPIC;
            if (path.startsWith("mortem_") || path.startsWith("deorum_") || path.equals("hephaestus_forge")
                    || path.equals("stella_arcanum") || path.equals("arcane_crystal")) {
                return Rarity.RARE;
            }
            return Rarity.COMMON;
        }
        if ("evilcraft".equals(ns)) {
            if (path.equals("mace_of_destruction")) return Rarity.EPIC;
            if (path.equals("mace_of_distortion") || path.contains("vengeance_ring")
                    || path.equals("blood_extractor") || path.contains("broom")) {
                return Rarity.RARE;
            }
            return Rarity.COMMON;
        }
        if ("enigmaticlegacyplus".equals(ns)) {
            if (path.startsWith("etherium_") || path.equals("annihilating_sword")
                    || path.equals("dragon_breath_bow") || path.equals("cursed_ring")
                    || path.equals("the_cube") || path.equals("cosmic_heart")
                    || path.equals("astral_breaker") || path.equals("eye_of_nebula")
                    || path.equals("enigmatic_amulet")) {
                return Rarity.EPIC;
            }
            if (path.contains("ring") || path.contains("amulet") || path.contains("stone")
                    || path.contains("heart") || path.contains("core") || path.contains("charm")
                    || path.contains("blessing") || path.contains("totem") || isCombatOrGear(item, path)) {
                return Rarity.RARE;
            }
            return Rarity.COMMON;
        }
        if ("simplyswords".equals(ns)) {
            if (EPIC_SIMPLYSWORDS.contains(id)) return Rarity.EPIC;
            if (RARE_SIMPLYSWORDS.contains(id) || path.startsWith("netherite_") || path.startsWith("runic_")) return Rarity.RARE;
            if (path.startsWith("diamond_") || path.startsWith("gold_") || path.startsWith("iron_")) return Rarity.UNCOMMON;
            return Rarity.COMMON;
        }
        if ("wom".equals(ns)) {
            if (path.equals("tormented_mind") || path.equals("ender_blaster") || path.equals("blackstar")
                    || path.equals("solar") || path.equals("herrscher") || path.equals("gesetz")
                    || path.equals("moonless") || path.equals("ruine") || path.equals("satsujin")
                    || path.equals("antitheus")) {
                return Rarity.EPIC;
            }
            if (path.contains("netherite")) return Rarity.RARE;
            if (isCombatOrGear(item, path)) return Rarity.UNCOMMON;
            return Rarity.COMMON;
        }

        // 4. Scorched Guns Firearms
        if ("scguns".equals(ns)) {
            if (EPIC_SCGUNS.contains(id)) return Rarity.EPIC;
            if (WeaponClassifier.isScorchedGun(item)) {
                return (path.contains("cog") || path.contains("cyclone") || path.contains("freyr")
                        || path.contains("gale") || path.contains("brawler") || path.contains("crusader")
                        || path.contains("sequoia") || path.contains("soul_") || path.contains("sculk"))
                        ? Rarity.RARE
                        : Rarity.UNCOMMON;
            }
            if (path.contains("blueprint")) return Rarity.UNCOMMON;
            return Rarity.COMMON;
        }

        // 5. Tier 2-3 Bosses, Magic, Dimensions, Curios & Tech Highlights (RARE / UNCOMMON)
        if ("relics".equals(ns) || "artifacts".equals(ns)) {
            if (!path.contains("mimic_spawn_egg") && !path.contains("campsite")) {
                return Rarity.RARE;
            }
            return Rarity.COMMON;
        }
        if ("eternal_starlight".equals(ns)) {
            if (path.startsWith("unrealium_") || path.startsWith("starfire_")) return Rarity.EPIC;
            if (isCombatOrGear(item, path) || path.contains("deepsilver_") || path.contains("glacite_")
                    || path.contains("thermal_springstone_") || path.contains("moonring_")) {
                return Rarity.RARE;
            }
            return Rarity.COMMON;
        }
        if ("aether".equals(ns) || "deep_aether".equals(ns)) {
            if (path.startsWith("valkyrie_") || path.startsWith("phoenix_") || path.startsWith("gravitite_")
                    || path.startsWith("stratus_") || path.startsWith("storm")
                    || path.equals("flaming_sword") || path.equals("lightning_sword")
                    || path.equals("holy_sword") || path.equals("vampire_blade")
                    || path.equals("hammer_of_kingbdogz") || path.equals("blade_of_luck")
                    || path.equals("life_shard")) {
                return Rarity.RARE;
            }
            if (path.startsWith("zanite_") || path.startsWith("skyjade_") || path.contains("cape")
                    || path.contains("ring") || path.contains("pendant") || path.contains("necklace")
                    || path.contains("gloves") || path.equals("golden_feather") || path.equals("iron_bubble")
                    || path.equals("repulsion_shield") || path.equals("wind_shield")) {
                return Rarity.UNCOMMON;
            }
            return Rarity.COMMON;
        }
        if ("irons_spellbooks".equals(ns)) {
            if (path.equals("legendary_ink") || path.equals("legendary_spell_book") || path.equals("dragonskin_spell_book")) {
                return Rarity.EPIC;
            }
            if (path.equals("epic_ink") || path.contains("spell_book") || path.contains("staff")
                    || isCombatOrGear(item, path)) {
                return Rarity.RARE;
            }
            if (path.contains("ink") || path.contains("rune") || path.contains("ring") || path.contains("necklace")) {
                return Rarity.UNCOMMON;
            }
            return Rarity.COMMON;
        }
        if ("born_in_chaos_v1".equals(ns)) {
            if (path.contains("darkwarblade") || path.contains("nightmare_scythe") || path.contains("soulbane")
                    || path.contains("dark_metal") || path.contains("lord_pumpkinhead")
                    || path.equals("death_totem") || path.equals("pumpkinhandgun")) {
                return Rarity.RARE;
            }
            if (isCombatOrGear(item, path)) return Rarity.UNCOMMON;
            return Rarity.COMMON;
        }
        if ("malum".equals(ns)) {
            if (path.equals("weight_of_worlds") || path.equals("edge_of_deliverance")
                    || path.equals("sundering_anchor") || path.equals("tyrving")
                    || path.startsWith("malignant_") || path.startsWith("soul_stained_steel_")) {
                return Rarity.RARE;
            }
            if (isCombatOrGear(item, path) || path.contains("trinket") || path.contains("ring") || path.contains("necklace")) {
                return Rarity.UNCOMMON;
            }
            return Rarity.COMMON;
        }
        if ("occultism".equals(ns)) {
            if (path.startsWith("iesnium_") || path.equals("otherworld_goggles")
                    || path.equals("storage_controller") || path.equals("dimensional_matrix")) {
                return Rarity.RARE;
            }
            if (path.contains("satchel") || path.contains("book_of_binding")) return Rarity.UNCOMMON;
            return Rarity.COMMON;
        }
        if ("mowziesmobs".equals(ns) || "bosses_of_mass_destruction".equals(ns)) {
            if (isCombatOrGear(item, path) || path.contains("visage") || path.contains("helm")
                    || path.contains("crystal") || path.contains("anima") || path.contains("heart")
                    || path.contains("eye") || path.contains("lily")) {
                return Rarity.RARE;
            }
            return Rarity.COMMON;
        }
        if ("ars_nouveau".equals(ns) || "ars_elemental".equals(ns) || "ars_additions".equals(ns)) {
            if (path.equals("archmage_spell_book") || path.contains("archmage_")) return Rarity.RARE;
            if (path.contains("spell_book") || path.contains("spell_bow") || path.contains("spell_crossbow")
                    || path.contains("wand") || path.contains("ring") || path.contains("amulet")
                    || path.contains("charm") || path.contains("bangle") || path.equals("storage_lectern")
                    || path.equals("warp_index") || isCombatOrGear(item, path)) {
                return Rarity.UNCOMMON;
            }
            return Rarity.COMMON;
        }
        if ("hexerei".equals(ns)) {
            if (path.contains("broom") || path.startsWith("witch_")) return Rarity.UNCOMMON;
            return Rarity.COMMON;
        }
        if ("hybrid_aquatic".equals(ns)) {
            if (path.contains("karkinos") || path.contains("seashell_spear") || path.contains("coral_blade")
                    || path.startsWith("diving_") || path.startsWith("turtle_")) {
                return Rarity.RARE;
            }
            if (path.contains("plushie") || path.contains("lure") || path.contains("hook") || isCombatOrGear(item, path)) {
                return Rarity.UNCOMMON;
            }
            return Rarity.COMMON;
        }
        if ("tide".equals(ns)) {
            if (path.equals("dragonfin_boots") || path.contains("netherite_fishing_rod")
                    || path.contains("diamond_fishing_rod")) {
                return Rarity.RARE;
            }
            if (path.contains("fishing_rod") || path.contains("crate") || path.contains("hook") || path.contains("bobber")) {
                return Rarity.UNCOMMON;
            }
            return Rarity.COMMON;
        }
        if ("smallships".equals(ns)) {
            if (path.endsWith("_cog") || path.endsWith("_brigg") || path.endsWith("_galley")
                    || path.endsWith("_drakkar") || path.equals("cannon")) {
                return Rarity.UNCOMMON;
            }
            return Rarity.COMMON;
        }
        if ("beachparty".equals(ns)) {
            if (path.equals("sunglasses") || path.equals("swim_wings") || path.startsWith("rubber_ring")
                    || path.equals("beach_hat") || path.equals("trunks") || path.equals("bikini")
                    || path.equals("crocs")) {
                return Rarity.UNCOMMON;
            }
            return Rarity.COMMON;
        }
        if ("reliquary".equals(ns)) {
            if (path.equals("handgun") || path.contains("charm") || path.contains("lantern")
                    || path.contains("coin") || path.contains("staff") || path.contains("rod")
                    || path.contains("chalice") || path.contains("tome")) {
                return Rarity.UNCOMMON;
            }
            return Rarity.COMMON;
        }
        if ("epicfight".equals(ns) && path.equals("skillbook")) return Rarity.RARE;
        if (("naturescompass".equals(ns) || "explorerscompass".equals(ns) || "waystones".equals(ns))
                && (path.contains("compass") || path.contains("waystone") || path.contains("warp_stone"))) {
            return Rarity.UNCOMMON;
        }
        if ("refinedstorage".equals(ns) && (path.contains("controller") || path.contains("crafting_grid") || path.contains("64k"))) {
            return Rarity.RARE;
        }
        if ("fluxnetworks".equals(ns) && (path.equals("flux_controller") || path.equals("flux_plug") || path.equals("flux_point"))) {
            return Rarity.RARE;
        }
        if ("powah".equals(ns) && (path.endsWith("_nitro") || path.endsWith("_spirited"))) {
            return Rarity.RARE;
        }
        if ("enderio".equals(ns) && path.startsWith("dark_steel_")) return Rarity.RARE;
        if ("compactmachines".equals(ns) && path.equals("personal_shrinking_device")) return Rarity.RARE;

        // 6. Vanilla High-Value Gems & Gear (keeps diamonds, netherite, boss drops visible at a glance!)
        if ("minecraft".equals(ns)) {
            if (path.startsWith("netherite_") || path.equals("ancient_debris") || path.equals("heavy_core")
                    || path.equals("mace") || path.equals("trident") || path.equals("heart_of_the_sea")) {
                return Rarity.RARE;
            }
            if (path.equals("diamond") || path.startsWith("diamond_") || path.equals("emerald")
                    || path.equals("blaze_rod") || path.equals("ghast_tear") || path.equals("ender_pearl")) {
                return Rarity.UNCOMMON;
            }
            return Rarity.COMMON;
        }

        // 7. Catch-all for any remaining balanced weapons/armors from CombatBalanceTable
        if (CombatBalanceTable.MELEE_OVERRIDES.containsKey(id)
                || CombatBalanceTable.ARMOR_OVERRIDES.containsKey(id)
                || CombatBalanceTable.RANGED_PROFILES.containsKey(id)) {
            return Rarity.UNCOMMON;
        }
        return Rarity.COMMON;
    }

    private static boolean isCombatOrGear(Item item, String path) {
        return item instanceof SwordItem
                || item instanceof ArmorItem
                || item instanceof BowItem
                || item instanceof CrossbowItem
                || item instanceof TridentItem
                || item instanceof MaceItem
                || path.contains("sword") || path.contains("axe") || path.contains("hammer")
                || path.contains("scythe") || path.contains("spear") || path.contains("blade")
                || path.contains("bow") || path.contains("gauntlet") || path.contains("shield")
                || path.contains("helmet") || path.contains("chestplate") || path.contains("leggings") || path.contains("boots");
    }
}
