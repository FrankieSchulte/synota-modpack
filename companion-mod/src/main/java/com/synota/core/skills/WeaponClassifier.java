package com.synota.core.skills;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;

import java.util.Locale;
import java.util.Set;

/**
 * Classifies held/used weapons, shields, and spells across all installed NeoForge 1.21.1 mods
 * into their exact {@link PerkSubcategory} for both combat proc gating and strong
 * weapon-affinity perk weighting on level-up.
 */
public final class WeaponClassifier {
    private static volatile boolean scgunsClassResolved = false;
    private static volatile Class<?> scgunsGunItemClass = null;

    /**
     * Scorched Guns 1.5 energy, plasma, laser, gauss, rocket, grenade, and heavy cannon paths
     * routed to {@link PerkSubcategory#RANGED_ENERGY_HEAVY} instead of standard ballistic firearms.
     */
    private static final Set<String> SCGUNS_HEAVY_ENERGY = Set.of(
            "arc_worker", "astella", "blasphemy", "blooper", "bomb_lance",
            "cr4k_mining_laser", "dark_matter", "dozier_rl", "earths_corpse",
            "echoes_2", "fencer_thumper", "flayed_god", "freyr", "gauss_rifle",
            "gyrojet_pistol", "hammer_gl", "hullbreaker", "hyperbaria",
            "laser_musket", "llr_director", "locust", "newborn_cyst",
            "plasgun", "plasmabuss", "prima_materia", "pulsar",
            "pyroclastic_flow", "railworker", "raygun", "red_raydar",
            "rocket_rifle", "sculk_resonator", "shard_culler", "shellurker",
            "soul_drummer", "sterilizer", "terra_incognita", "teslock_rifle",
            "thunderhead", "whizzbanger"
    );

    private WeaponClassifier() {}

    /**
     * Reflection-safe check for any Scorched Guns Neoforged firearm ({@code top.ribs.scguns.item.GunItem}).
     */
    public static boolean isScorchedGun(Item item) {
        if (item == null) return false;
        if (!scgunsClassResolved) {
            scgunsClassResolved = true;
            try {
                scgunsGunItemClass = Class.forName("top.ribs.scguns.item.GunItem");
            } catch (Throwable ignored) {
                scgunsGunItemClass = null;
            }
        }
        return scgunsGunItemClass != null && scgunsGunItemClass.isInstance(item);
    }

    public static boolean isScorchedGun(ItemStack stack) {
        return stack != null && !stack.isEmpty() && isScorchedGun(stack.getItem());
    }

    public static boolean isHeavyEnergyScorchedGunPath(String path) {
        return path != null && SCGUNS_HEAVY_ENERGY.contains(path.toLowerCase(Locale.ROOT));
    }

    /**
     * Guards against Silent Gear crafting parts, blueprints, templates, and linings being
     * misclassified as full weapons when inspected by path token.
     */
    public static boolean isSilentGearNonWeaponPart(String ns, String path) {
        if (!"silentgear".equals(ns)) return false;
        return path.contains("blueprint")
                || path.contains("template")
                || path.endsWith("_part")
                || path.endsWith("_head")
                || path.endsWith("_blade")
                || path.endsWith("_rod")
                || path.endsWith("_tip")
                || path.endsWith("_grip")
                || path.endsWith("_binding")
                || path.endsWith("_lining")
                || path.endsWith("_coating")
                || path.endsWith("_fletching")
                || path.endsWith("_bowstring")
                || path.endsWith("_casing")
                || path.endsWith("_plates")
                || path.endsWith("_shard")
                || path.endsWith("_fragment")
                || path.endsWith("_ingot")
                || path.endsWith("_nugget")
                || path.endsWith("_dust")
                || path.endsWith("_ore")
                || path.endsWith("_block")
                || path.contains("guide_book");
    }

    /**
     * Classifies a melee weapon into Spellblades &amp; Runic, Long Reach, Heavy Weapons,
     * Fast Blades &amp; Fists, or General Melee.
     */
    public static PerkSubcategory classifyMeleeWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return PerkSubcategory.MELEE_GENERAL;
        ResourceLocation rl = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String path = rl != null ? rl.getPath().toLowerCase(Locale.ROOT) : "";
        String ns = rl != null ? rl.getNamespace().toLowerCase(Locale.ROOT) : "";

        if (isSilentGearNonWeaponPart(ns, path)) {
            return PerkSubcategory.MELEE_GENERAL;
        }

        // 0. Spellblades & Runic: Melee+Magic hybrid weapons across Cataclysm: Spellbooks,
        //    Iron's Spells, Ars Nouveau/Elemental, Simply Swords Runic/Arcane, Malum Spirit arms,
        //    Eternal Starlight starlight/energy blades, Reliquary Magicbane, Forbidden & Arcanus Draco Arcanus
        if (isSpellbladeWeapon(ns, path)) {
            return PerkSubcategory.MELEE_SPELLBLADE;
        }

        // 1. Long Reach: Spears, Halberds, Bardiches, Lances, Glaives, Warglaives, Tridents, Scythes, Staves, Simply Swords Reach Uniques
        if (stack.getItem() instanceof TridentItem
                || path.contains("spear") || path.contains("halberd") || path.contains("bardiche")
                || path.contains("lance") || path.contains("glaive") || path.contains("pike")
                || path.contains("scythe") || path.contains("trident") || path.contains("soul_render")
                || path.contains("soulrender") || path.contains("soulpyre") || path.contains("icewhisper")
                || path.contains("thunderbrand") || path.contains("livyatan")
                || path.contains("wickpiercer") || path.contains("frostfall") || path.contains("flamewind")
                || path.contains("tempest") || path.contains("dreadtide")
                || path.contains("dawnquiver") || path.contains("riftmane") || path.contains("ribboncleaver")
                || path.contains("ceraunus") || path.contains("astrape") || path.contains("earthdive")
                || path.contains("agony") || path.contains("moonless") || path.contains("antitheus")
                || path.contains("birch_branches")
                || (ns.equals("wom") && (path.contains("staff") || path.contains("nova") || path.contains("orbit") || path.contains("blackstar")))
                || (ns.equals("mowziesmobs") && path.contains("sculptor_staff"))) {
            return PerkSubcategory.MELEE_REACH;
        }

        // 2. Heavy Weapons: Vanilla/EvilCraft/Oritech/BiC/Simply Swords/Cataclysm Maces, Greatswords,
        //    Claymores, Longswords, Axes, Greataxes, Chainsaws, Greathammers, Hammers, Mauls, Cleavers, Heavy Boss Blades
        if (stack.getItem() instanceof MaceItem
                || stack.getItem() instanceof AxeItem
                || path.contains("mace") || path.contains("greatsword") || path.contains("claymore")
                || path.contains("longsword") || path.contains("flamberge") || path.contains("greataxe")
                || path.contains("waraxe") || path.contains("war_axe") || (path.contains("axe") && !path.contains("pickaxe"))
                || path.contains("hammer") || path.contains("maul") || path.contains("gavel")
                || path.contains("cleaver") || path.contains("paxel") || path.contains("war_pick")
                || path.contains("chainsaw") || path.contains("incinerator") || path.contains("annihilator")
                || path.contains("immolator") || path.contains("infernal_forge") || path.contains("void_forge")
                || path.contains("brontes") || path.contains("gesetz")
                || path.contains("solar") || path.contains("ruine") || path.contains("torment")
                || path.contains("large_sword") || path.contains("darkwarblade")
                || path.contains("the_twist") || path.contains("annihilating_sword")
                || path.contains("mjolnir") || path.contains("hearthflame") || path.contains("soulkeeper")
                || path.contains("enigma") || path.contains("hiveheart")
                || path.contains("the_devourer") || path.contains("sword_on_a_stick") || path.contains("waxweaver")
                || path.contains("sunfire") || path.contains("harbinger") || path.contains("stormbringer")
                || path.contains("soul_brazier") || path.contains("meat_shredder")
                || path.contains("glistering_morning_star") || path.contains("ender_slayer")
                || path.contains("mercy_cross") || path.contains("soulbane")
                || path.contains("supreme_measure") || path.contains("icy_sweetness")) {
            return PerkSubcategory.MELEE_HEAVY;
        }

        // 3. Fast Blades & Fists: Daggers, Knives, Kunai, Katanas, Tachis, Sabers, Cutlasses, Rapiers,
        //    Twinblades, Sais, Simply Swords Chakrams & Fast Uniques, Claws, Gauntlets, Bayonets
        if (path.contains("dagger") || path.contains("knife") || path.contains("kunai")
                || path.contains("athame") || path.contains("katana") || path.contains("tachi")
                || path.contains("uchigatana") || path.contains("rapier") || path.contains("saber")
                || path.contains("cutlass") || path.contains("machete") || path.contains("satsujin")
                || path.contains("twinblade") || path.equals("sai") || path.endsWith("_sai")
                || path.contains("bayonet")
                || path.contains("gauntlet") || path.contains("claw") || path.contains("glove")
                || path.contains("fist") || path.contains("knuckle") || path.contains("kama")
                || path.contains("jabberwocky") || path.contains("herrscher")
                || path.contains("khopesh") || path.contains("bokken") || path.contains("pig_slayer")
                || ("simplyswords".equals(ns) && (path.contains("chakram")
                        || path.contains("emberblade") || path.contains("emberlash")
                        || path.contains("bramblethorn") || path.contains("molten_edge")
                        || path.contains("storms_edge") || path.contains("stars_edge")
                        || path.contains("shadowsting") || path.contains("soulstealer")
                        || path.contains("soulstalker") || path.contains("whisperwind")
                        || path.contains("bloodwake") || path.contains("chompolotl")
                        || path.contains("dreadwhisper") || path.contains("gloampiercer")
                        || path.contains("stormscale") || path.contains("wraithfang")
                        || path.contains("wraithmaw") || path.contains("twisted_blade")
                        || path.contains("twilight")))) {
            return PerkSubcategory.MELEE_FAST;
        }

        return PerkSubcategory.MELEE_GENERAL;
    }

    /**
     * Returns true for hybrid Spellblade / Runic / Spirit-infused melee weapons that bridge
     * melee strikes and arcane/soul energy.
     */
    public static boolean isSpellbladeWeapon(String ns, String path) {
        if (ns == null || path == null) return false;
        if ("cataclysm_spellbooks".equals(ns)) {
            return path.contains("flamberge") || path.contains("forge") || path.contains("murasama")
                    || path.contains("spirit_sunderer") || path.contains("spellstealer")
                    || path.contains("the_berserker") || path.contains("the_combuster")
                    || path.contains("the_nightstalker") || path.contains("burst_sheath")
                    || path.contains("gauntlet_of_power");
        }
        if ("irons_spellbooks".equals(ns)) {
            return path.contains("rapier") || path.contains("flamberge") || path.contains("spellbreaker")
                    || path.contains("hellrazor") || path.contains("magehunter") || path.contains("misery")
                    || path.contains("twilight_gale") || path.contains("boreal_blade")
                    || path.contains("decrepit_scythe") || path.contains("truthseeker")
                    || path.contains("sword") || path.contains("blade") || path.contains("greatsword");
        }
        if ("ars_nouveau".equals(ns) || "ars_elemental".equals(ns)) {
            return path.contains("enchanters_sword") || path.contains("enchanters_scythe")
                    || path.contains("enchanters_blade");
        }
        if ("simplyswords".equals(ns)) {
            return path.startsWith("runic_") || path.contains("magiblade") || path.contains("magiscythe")
                    || path.contains("magispear") || path.contains("magic_estoc")
                    || path.contains("arcanethyst") || path.contains("caelestis")
                    || path.contains("lichblade") || path.contains("decaying_relic")
                    || path.contains("dormant_relic") || path.contains("righteous_relic")
                    || path.contains("tainted_relic");
        }
        if ("malum".equals(ns)) {
            return path.contains("soul_stained_steel_sword") || path.contains("soul_stained_steel_scythe")
                    || path.contains("soul_stained_steel_axe") || path.contains("tyrving")
                    || path.contains("edge_of_deliverance") || path.contains("weight_of_worlds")
                    || path.contains("unwinding_chaos");
        }
        if ("eternal_starlight".equals(ns)) {
            return path.contains("rage_of_stars") || path.contains("energy_sword")
                    || path.contains("starfire_sword") || path.contains("moonring_greatsword")
                    || path.contains("shattered_sword");
        }
        if ("reliquary".equals(ns) && path.contains("magicbane")) {
            return true;
        }
        if ("forbidden_arcanus".equals(ns) && path.contains("draco_arcanus_sword")) {
            return true;
        }
        return false;
    }

    /**
     * Classifies a ranged weapon into Bows &amp; Crossbows, Ballistic Firearms, Heavy Ordnance &amp; Lasers,
     * Thrown &amp; Boomerangs, or General Ranged.
     */
    public static PerkSubcategory classifyRangedWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return PerkSubcategory.RANGED_GENERAL;
        ResourceLocation rl = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String path = rl != null ? rl.getPath().toLowerCase(Locale.ROOT) : "";
        String ns = rl != null ? rl.getNamespace().toLowerCase(Locale.ROOT) : "";

        if (isScorchedGun(stack.getItem())) {
            return isHeavyEnergyScorchedGunPath(path)
                    ? PerkSubcategory.RANGED_ENERGY_HEAVY
                    : PerkSubcategory.RANGED_FIREARMS;
        }

        if (isSilentGearNonWeaponPart(ns, path) || "simplyswords".equals(ns)) {
            return PerkSubcategory.RANGED_GENERAL;
        }

        // Heavy Ordnance & Energy Weapons (Lasers, Railguns, Shoulder Cannons, Plasma Blasters, Launchers)
        if (path.contains("railgun") || path.contains("laser_gatling") || path.contains("portable_laser")
                || path.contains("shoulder_weapon") || path.contains("ender_blaster")
                || path.contains("infinity_launcher") || path.contains("disc_driver")
                || path.contains("gauntlet_of_gattling") || path.contains("cannon")
                || path.contains("launcher") || path.contains("blaster")
                || path.contains("plasgun") || path.contains("raygun")) {
            return PerkSubcategory.RANGED_ENERGY_HEAVY;
        }

        if (stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem) {
            return PerkSubcategory.RANGED_ARCHERY;
        }
        if ((!path.contains("bowl") && !path.contains("rainbow") && !path.contains("elbow") && path.contains("bow"))
                || path.contains("crossbow") || path.contains("wrath_of_the_desert")) {
            return PerkSubcategory.RANGED_ARCHERY;
        }

        // Ballistic Firearms & Sidearms
        if (path.contains("pistol") || path.contains("rifle") || path.contains("shotgun")
                || (!path.contains("portalgun") && path.contains("gun")) || path.contains("gatling") || path.contains("dart_shooter")
                || path.contains("blowgun") || path.contains("blunderbuss") || path.contains("musket")
                || path.contains("napoleon")) {
            return PerkSubcategory.RANGED_FIREARMS;
        }

        // Thrown & Boomerangs
        if (stack.getItem() instanceof TridentItem
                || path.contains("chakram") || path.contains("throwing") || path.contains("kunai")
                || path.contains("boomerang") || path.contains("bomb") || path.contains("grenade")
                || path.contains("slingshot") || path.contains("lightning_knife") || path.contains("trident")
                || path.contains("spear") || path.contains("bardiche") || path.contains("ceraunus")
                || path.contains("astrape") || path.contains("brontes") || path.contains("shadow_glaive")
                || path.contains("sundering_anchor")) {
            return PerkSubcategory.RANGED_THROWN;
        }
        return PerkSubcategory.RANGED_GENERAL;
    }

    /**
     * Classifies an Iron's Spell ID or Ars Nouveau glyph/spell string into Healing, Summoning, Support, or Offense.
     */
    public static PerkSubcategory classifySpellId(String rawSpellId) {
        if (rawSpellId == null || rawSpellId.isBlank()) return PerkSubcategory.MAGIC_OFFENSE;
        String s = rawSpellId.toLowerCase(Locale.ROOT);

        if (s.contains("heal") || s.contains("blessing_of_life") || s.contains("regeneration")
                || s.contains("cleanse") || s.contains("cure") || s.contains("restore")) {
            return PerkSubcategory.MAGIC_HEALING;
        }
        if (s.contains("summon") || s.contains("raise_dead") || s.contains("raise_hell")
                || s.contains("wisp") || s.contains("decoy") || s.contains("minion") || s.contains("necro")) {
            return PerkSubcategory.MAGIC_SUMMONING;
        }
        if (s.contains("fortify") || s.contains("oakskin") || s.contains("charge")
                || s.contains("haste") || s.contains("heartstop") || s.contains("angel_wing")
                || s.contains("evasion") || s.contains("abyssal_shroud") || s.contains("shield")
                || s.contains("bubble") || s.contains("invisibility") || s.contains("slowfall")
                || s.contains("echoing_strikes") || s.contains("aegis") || s.contains("horn")
                || s.contains("ward") || s.contains("totem") || s.contains("guiding_bolt")) {
            return PerkSubcategory.MAGIC_SUPPORT;
        }
        return PerkSubcategory.MAGIC_OFFENSE;
    }

    /**
     * Checks if an ItemStack is a shield (vanilla or modded).
     */
    public static boolean isShield(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.getItem() instanceof ShieldItem) return true;
        ResourceLocation rl = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (rl == null) return false;
        String ns = rl.getNamespace().toLowerCase(Locale.ROOT);
        String p = rl.getPath().toLowerCase(Locale.ROOT);
        if (isSilentGearNonWeaponPart(ns, p)) return false;
        return p.contains("shield") || p.contains("bulwark") || p.contains("aegis") || p.contains("targe");
    }

    public static boolean isHoldingShield(Player player) {
        return player != null && (isShield(player.getMainHandItem()) || isShield(player.getOffhandItem()));
    }

    /**
     * Infers the currently held item's subcategory for a specific combat track (used at level-up
     * to weight perks strongly toward the weapon/shield/armor style the player is actively using).
     */
    public static PerkSubcategory detectHeldSubcategory(Player player, SkillCategory category) {
        if (player == null) return null;
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();

        switch (category) {
            case MELEE -> {
                if (!main.isEmpty()) {
                    PerkSubcategory sub = classifyMeleeWeapon(main);
                    if (sub != PerkSubcategory.MELEE_GENERAL) return sub;
                    if (main.getItem() instanceof SwordItem) return PerkSubcategory.MELEE_GENERAL;
                }
                return null;
            }
            case RANGED -> {
                if (!main.isEmpty()) {
                    PerkSubcategory sub = classifyRangedWeapon(main);
                    if (sub != PerkSubcategory.RANGED_GENERAL) return sub;
                }
                if (!off.isEmpty()) {
                    PerkSubcategory sub = classifyRangedWeapon(off);
                    if (sub != PerkSubcategory.RANGED_GENERAL) return sub;
                }
                return null;
            }
            case MAGIC -> {
                ResourceLocation rl = BuiltInRegistries.ITEM.getKey(main.getItem());
                if (rl != null) {
                    String p = rl.getPath().toLowerCase(Locale.ROOT);
                    if (p.contains("spell_horn") || p.contains("music_sheet") || p.contains("totem")) {
                        return PerkSubcategory.MAGIC_SUPPORT;
                    }
                    if (p.contains("summon") || p.contains("monstrous_horn") || p.contains("wilden_horn")) {
                        return PerkSubcategory.MAGIC_SUMMONING;
                    }
                    if (p.contains("flask_cannon")) {
                        return PerkSubcategory.MAGIC_HEALING;
                    }
                    if ("cataclysm_spellbooks".equals(rl.getNamespace())
                            && (p.contains("staff") || p.contains("spell_book") || p.contains("disc_driver"))) {
                        return PerkSubcategory.MAGIC_OFFENSE;
                    }
                    if (p.contains("unwinding_chaos")) {
                        return PerkSubcategory.MAGIC_OFFENSE;
                    }
                }
                return null;
            }
            case DEFENSE -> {
                if (isHoldingShield(player)) return PerkSubcategory.DEFENSE_SHIELD;
                // Light-armored / agile builds (armor <= 12 or fast/ranged/magic loadout without shield) lean Evasion
                if (player.getArmorValue() <= 12) return PerkSubcategory.DEFENSE_EVASION;
                PerkSubcategory mainMelee = classifyMeleeWeapon(main);
                PerkSubcategory mainRanged = classifyRangedWeapon(main);
                if (mainMelee == PerkSubcategory.MELEE_FAST || mainRanged != PerkSubcategory.RANGED_GENERAL) {
                    return PerkSubcategory.DEFENSE_EVASION;
                }
                return PerkSubcategory.DEFENSE_ARMOR;
            }
        }
        return null;
    }
}
