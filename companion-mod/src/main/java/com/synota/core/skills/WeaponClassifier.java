package com.synota.core.skills;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;

import java.util.Locale;

/**
 * Classifies held/used weapons, shields, and spells across all installed NeoForge 1.21.1 mods
 * into their exact {@link PerkSubcategory} for both combat proc gating and strong
 * weapon-affinity perk weighting on level-up.
 */
public final class WeaponClassifier {
    private WeaponClassifier() {}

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
     * Classifies a melee weapon into Heavy Weapons, Fast Blades &amp; Fists, Long Reach, or General Melee.
     */
    public static PerkSubcategory classifyMeleeWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return PerkSubcategory.MELEE_GENERAL;
        ResourceLocation rl = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String path = rl != null ? rl.getPath().toLowerCase(Locale.ROOT) : "";
        String ns = rl != null ? rl.getNamespace().toLowerCase(Locale.ROOT) : "";

        if (isSilentGearNonWeaponPart(ns, path)) {
            return PerkSubcategory.MELEE_GENERAL;
        }

        // 1. Long Reach: Spears, Halberds, Bardiches, Lances, Glaives, Tridents, Scythes, Staves
        if (stack.getItem() instanceof TridentItem
                || path.contains("spear") || path.contains("halberd") || path.contains("bardiche")
                || path.contains("lance") || path.contains("glaive") || path.contains("pike")
                || path.contains("scythe") || path.contains("trident") || path.contains("soul_render")
                || path.contains("ceraunus") || path.contains("astrape") || path.contains("earthdive")
                || path.contains("agony") || path.contains("moonless") || path.contains("antitheus")
                || (ns.equals("wom") && (path.contains("staff") || path.contains("nova") || path.contains("orbit")))
                || (ns.equals("mowziesmobs") && path.contains("sculptor_staff"))) {
            return PerkSubcategory.MELEE_REACH;
        }

        // 2. Heavy Weapons: Vanilla/EvilCraft/Oritech/BiC Maces, Greatswords, Claymores, Longswords,
        //    Axes, Greataxes, Chainsaws, Hammers, Mauls, Gavels, Cleavers, Heavy Boss Blades
        if (stack.getItem() instanceof MaceItem
                || stack.getItem() instanceof AxeItem
                || path.contains("mace") || path.contains("greatsword") || path.contains("claymore")
                || path.contains("longsword") || path.contains("flamberge") || path.contains("greataxe")
                || path.contains("waraxe") || path.contains("axe") || path.contains("hammer")
                || path.contains("maul") || path.contains("gavel") || path.contains("cleaver")
                || path.contains("paxel") || path.contains("war_pick") || path.contains("chainsaw")
                || path.contains("incinerator") || path.contains("annihilator") || path.contains("immolator")
                || path.contains("infernal_forge") || path.contains("void_forge") || path.contains("brontes")
                || path.contains("gesetz") || path.contains("solar") || path.contains("ruine")
                || path.contains("torment") || path.contains("large_sword") || path.contains("darkwarblade")
                || path.contains("tyrving") || path.contains("the_twist") || path.contains("annihilating_sword")) {
            return PerkSubcategory.MELEE_HEAVY;
        }

        // 3. Fast Blades & Fists: Daggers, Knives, Kunai, Katanas, Tachis, Sabers, Cutlasses, Rapiers, Claws, Gauntlets
        if (path.contains("dagger") || path.contains("knife") || path.contains("kunai")
                || path.contains("athame") || path.contains("katana") || path.contains("tachi")
                || path.contains("uchigatana") || path.contains("rapier") || path.contains("saber")
                || path.contains("cutlass") || path.contains("machete") || path.contains("satsujin")
                || path.contains("gauntlet") || path.contains("claw") || path.contains("glove")
                || path.contains("fist") || path.contains("knuckle") || path.contains("kama")
                || path.contains("jabberwocky") || path.contains("herrscher")) {
            return PerkSubcategory.MELEE_FAST;
        }

        return PerkSubcategory.MELEE_GENERAL;
    }

    /**
     * Classifies a ranged weapon into Bows &amp; Crossbows, Firearms &amp; Cannons, Thrown &amp; Ordnance, or General Ranged.
     */
    public static PerkSubcategory classifyRangedWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return PerkSubcategory.RANGED_GENERAL;
        ResourceLocation rl = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String path = rl != null ? rl.getPath().toLowerCase(Locale.ROOT) : "";
        String ns = rl != null ? rl.getNamespace().toLowerCase(Locale.ROOT) : "";

        if (isSilentGearNonWeaponPart(ns, path)) {
            return PerkSubcategory.RANGED_GENERAL;
        }
        if (stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem) {
            return PerkSubcategory.RANGED_ARCHERY;
        }
        if (path.contains("bow") || path.contains("crossbow")) {
            return PerkSubcategory.RANGED_ARCHERY;
        }
        if (path.contains("pistol") || path.contains("rifle") || path.contains("shotgun")
                || path.contains("gun") || path.contains("cannon") || path.contains("launcher")
                || path.contains("railgun") || path.contains("gatling") || path.contains("blaster")
                || path.contains("shoulder_weapon") || path.contains("dart_shooter")
                || path.contains("blowgun") || path.contains("portable_laser")
                || path.contains("napoleon")) {
            return PerkSubcategory.RANGED_FIREARMS;
        }
        if (stack.getItem() instanceof TridentItem
                || path.contains("chakram") || path.contains("throwing") || path.contains("kunai")
                || path.contains("boomerang") || path.contains("bomb") || path.contains("slingshot")
                || path.contains("lightning_knife") || path.contains("trident") || path.contains("spear")
                || path.contains("bardiche") || path.contains("ceraunus") || path.contains("astrape")
                || path.contains("brontes") || path.contains("shadow_glaive")) {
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
        return p.contains("shield") || p.contains("bulwark") || p.contains("aegis");
    }

    public static boolean isHoldingShield(Player player) {
        return player != null && (isShield(player.getMainHandItem()) || isShield(player.getOffhandItem()));
    }

    /**
     * Infers the currently held item's subcategory for a specific combat track (used at level-up
     * to weight perks strongly toward the weapon/shield/focus the player is actively holding).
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
                }
                return null;
            }
            case DEFENSE -> {
                if (isHoldingShield(player)) return PerkSubcategory.DEFENSE_SHIELD;
                return null;
            }
        }
        return null;
    }
}
