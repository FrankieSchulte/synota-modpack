package com.synota.core.combat;

import com.google.common.collect.Multimap;
import com.synota.core.skills.PerkSubcategory;
import com.synota.core.skills.WeaponClassifier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Collection;
import java.util.Locale;
import java.util.Map;

/**
 * Computes unified expected DPS, damage track, ammo info, and perk subcategory metadata
 * for every melee weapon, ranged weapon (guns, bows, crossbows, thrown), magic implement,
 * shield, and bullet/arrow across all installed mods.
 */
public final class WeaponDpsCalculator {
    private WeaponDpsCalculator() {}

    public enum DamageTrack {
        MELEE("Melee", "Melee Damage", "Melee Combat XP", 0xF5B942),
        RANGED("Ranged", "Ranged Damage", "Ranged Combat XP", 0x5CE1A8),
        MAGIC("Magic", "Magic Damage", "Magic Combat XP", 0xC68BFF),
        HYBRID_MELEE_MAGIC("Melee + Magic", "Melee / Magic Damage", "Melee & Magic XP", 0xE6A4FF),
        SHIELD("Defense", "Shield", "Defense XP", 0x6DB8FF),
        AMMO("Ammo", "Ammo", "Ranged Ammunition", 0x99E6C4),
        NONE("", "", "", 0xAAAAAA);

        public final String shortLabel;
        public final String damageLabel;
        public final String xpLabel;
        public final int accentRgb;

        DamageTrack(String shortLabel, String damageLabel, String xpLabel, int accentRgb) {
            this.shortLabel = shortLabel;
            this.damageLabel = damageLabel;
            this.xpLabel = xpLabel;
            this.accentRgb = accentRgb;
        }
    }

    public record WeaponAnalysis(
            DamageTrack track,
            PerkSubcategory perkSubcategory,
            double meleeDamage,
            double meleeAttackSpeed,
            double meleeExpectedDps,
            double meleeAbilityDps,
            double armorPiercePct,
            String meleeAbilityNote,
            CombatBalanceTable.RangedProfile rangedProfile,
            double rangedPerShotDamage,
            double rangedFireRate,
            double rangedExpectedDps,
            CombatBalanceTable.AmmoProfile ammoProfile
    ) {
        public boolean hasMeleeStats() {
            return meleeDamage > 0.0 && meleeAttackSpeed > 0.0 && meleeExpectedDps > 0.0;
        }

        public boolean hasRangedStats() {
            return rangedProfile != null && rangedExpectedDps > 0.0;
        }
    }

    public static WeaponAnalysis analyze(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return empty();
        }
        Item item = stack.getItem();
        ResourceLocation rl = ForgeRegistries.ITEMS.getKey(item);
        if (rl == null) {
            return empty();
        }
        String id = rl.toString();
        String ns = rl.getNamespace().toLowerCase(Locale.ROOT);
        String path = rl.getPath().toLowerCase(Locale.ROOT);

        // 1. Check Ammunition (bullets, rounds, shells, darts, arrows)
        CombatBalanceTable.AmmoProfile ammo = CombatBalanceTable.AMMO_PROFILES.get(id);
        if (ammo == null && (item instanceof ArrowItem || path.endsWith("_round") || path.endsWith("_bullet")
                || path.endsWith("_shotshells") || path.endsWith("_dart"))) {
            ammo = new CombatBalanceTable.AmmoProfile(0.0, 0.0, "Ammunition (damage determined by launcher)", "Compatible Ranged Weapons");
        }
        if (ammo != null) {
            return new WeaponAnalysis(DamageTrack.AMMO, PerkSubcategory.RANGED_GENERAL,
                    0, 0, 0, 0, 0, "", null, 0, 0, 0, ammo);
        }

        // 2. Check Shields
        if (WeaponClassifier.isShield(stack)) {
            return new WeaponAnalysis(DamageTrack.SHIELD, PerkSubcategory.DEFENSE_SHIELD,
                    0, 0, 0, 0, 0, "", null, 0, 0, 0, null);
        }

        // 3. Check Ranged Weapons (explicit profile OR generic Bow/Crossbow/Gun/Thrown fallback)
        CombatBalanceTable.RangedProfile rangedProfile = CombatBalanceTable.RANGED_PROFILES.get(id);
        PerkSubcategory rangedSub = WeaponClassifier.classifyRangedWeapon(stack);
        boolean isExplicitRanged = rangedProfile != null;
        if (rangedProfile == null) {
            if (item instanceof BowItem) {
                rangedProfile = new CombatBalanceTable.RangedProfile(9.0, 1, 0.90, 0, 0.0, 0.0, 1.0, "Arrow", "Full draw");
            } else if (item instanceof CrossbowItem) {
                rangedProfile = new CombatBalanceTable.RangedProfile(9.0, 1, 0.80, 0, 0.0, 0.0, 1.0, "Arrow / Firework", "Loaded bolt");
            }
        }

        // 4. Inspect Live MAINHAND Attributes for Melee / Magic weapons
        Multimap<Attribute, AttributeModifier> mods = stack.getAttributeModifiers(EquipmentSlot.MAINHAND);
        double meleeDmg = 0.0;
        double meleeSpd = 0.0;
        double armorPiercePct = 0.0;
        boolean hasAttackDmgMod = mods.containsKey(Attributes.ATTACK_DAMAGE) && !mods.get(Attributes.ATTACK_DAMAGE).isEmpty();

        if (hasAttackDmgMod) {
            meleeDmg = computeAttributeValue(1.0, mods.get(Attributes.ATTACK_DAMAGE));
            meleeSpd = Math.max(0.25, computeAttributeValue(4.0, mods.get(Attributes.ATTACK_SPEED)));

            // Factor live Sharpness / Fire Aspect enchants
            int sharp = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SHARPNESS, stack);
            if (sharp > 0) {
                meleeDmg += 0.5 * sharp + 0.5;
            }
            // Read live Epic Fight armor_negation & Puffish armor_shred attributes if present
            for (Map.Entry<Attribute, Collection<AttributeModifier>> entry : mods.asMap().entrySet()) {
                ResourceLocation attrKey = ForgeRegistries.ATTRIBUTES.getKey(entry.getKey());
                if (attrKey == null) continue;
                String ak = attrKey.toString();
                if ("epicfight:armor_negation".equals(ak)) {
                    armorPiercePct += computeAttributeValue(0.0, entry.getValue());
                } else if ("puffish_attributes:armor_shred".equals(ak)) {
                    armorPiercePct += computeAttributeValue(0.0, entry.getValue()) * 100.0;
                }
            }
        }

        // Distinguish Magic weapons & Spellblades from pure Melee weapons
        boolean isPureMagic = isPureMagicImplement(ns, path, hasAttackDmgMod, meleeDmg);
        boolean isSpellblade = isHybridSpellblade(ns, path, mods);

        // Compute Melee Expected DPS (only for genuine weapons, not bare pickaxes/shovels/hoes unless combat-typed)
        boolean isCombatMelee = hasAttackDmgMod && meleeDmg > 1.0 && !isPureUtilityTool(item, path);
        double meleeAbilityDps = 0.0;
        String meleeAbilityNote = "";
        double meleeExpectedDps = 0.0;
        if (isCombatMelee) {
            CombatBalanceTable.AbilityBonus ab = CombatBalanceTable.MELEE_ABILITIES.get(id);
            if (ab != null) {
                meleeAbilityDps += ab.bonusDps();
                armorPiercePct += ab.extraArmorPiercePct();
                meleeAbilityNote = ab.note();
            }
            int fireAspect = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.FIRE_ASPECT, stack);
            if (fireAspect > 0) {
                meleeAbilityDps += 1.2 * fireAspect;
            }
            armorPiercePct = Math.min(100.0, Math.max(0.0, armorPiercePct));
            // Against benchmark mid-tier armored mob (12 armor, ~38% mitigation), armor piercing adds up to +35% effective DPS
            double pierceMult = 1.0 + 0.35 * (armorPiercePct / 100.0);
            meleeExpectedDps = (meleeDmg * meleeSpd) * pierceMult + meleeAbilityDps;
        }

        // Compute Ranged Expected DPS with live enchants (Power, Flame, Quick Charge, Multishot, Terramity gun enchants)
        double rangedShotDmg = 0.0;
        double rangedRate = 0.0;
        double rangedDps = 0.0;
        if (rangedProfile != null) {
            double dmgMult = 1.0;
            double fireMult = 1.0;
            double reloadMult = 1.0;
            double extraDps = 0.0;

            int power = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.POWER_ARROWS, stack);
            if (power > 0) {
                dmgMult *= (1.0 + 0.25 * (power + 1));
            }
            int flame = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.FLAMING_ARROWS, stack);
            if (flame > 0) {
                extraDps += 1.2;
            }
            int quickCharge = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.QUICK_CHARGE, stack);
            if (quickCharge > 0) {
                fireMult *= 1.0 / Math.max(0.35, 1.0 - 0.20 * quickCharge);
            }
            int multishot = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.MULTISHOT, stack);
            if (multishot > 0) {
                dmgMult *= 1.35; // Effective multi-target / close spread boost
            }
            int piercing = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.PIERCING, stack);
            if (piercing > 0) {
                dmgMult *= (1.0 + 0.06 * piercing);
            }

            // Terramity gun enchantments (dynamic lookup by ResourceLocation)
            int sharper = getEnchantLevelById(stack, "terramity:sharper_rounds");
            if (sharper > 0) {
                dmgMult *= (1.0 + 0.12 * sharper);
            }
            int rapidReload = getEnchantLevelById(stack, "terramity:rapid_reload");
            if (rapidReload > 0) {
                reloadMult *= 1.65;
            }

            rangedShotDmg = rangedProfile.totalShotDamage() * dmgMult;
            rangedRate = rangedProfile.shotsPerSec() * fireMult;
            rangedDps = rangedProfile.sustainedDps(dmgMult, fireMult, reloadMult) + extraDps;
        }

        // Decide primary DamageTrack & PerkSubcategory
        if (rangedProfile != null && (isExplicitRanged || rangedSub != PerkSubcategory.RANGED_GENERAL)) {
            // Dual-mode weapons (Trident, Spears, Ceraunus, Astrape) keep melee stats too,
            // while pure bows/guns report RANGED as primary track
            boolean dualThrown = (item instanceof TridentItem || path.contains("spear") || path.contains("bardiche")
                    || path.contains("ceraunus") || path.contains("astrape")) && isCombatMelee;
            if (dualThrown) {
                PerkSubcategory sub = WeaponClassifier.classifyMeleeWeapon(stack);
                return new WeaponAnalysis(DamageTrack.MELEE, sub,
                        meleeDmg, meleeSpd, meleeExpectedDps, meleeAbilityDps, armorPiercePct, meleeAbilityNote,
                        rangedProfile, rangedShotDmg, rangedRate, rangedDps, null);
            }
            PerkSubcategory sub = rangedSub != PerkSubcategory.RANGED_GENERAL ? rangedSub : PerkSubcategory.RANGED_ARCHERY;
            return new WeaponAnalysis(DamageTrack.RANGED, sub,
                    0, 0, 0, 0, 0, "",
                    rangedProfile, rangedShotDmg, rangedRate, rangedDps, null);
        }

        if (isPureMagic) {
            PerkSubcategory magicSub = classifyMagicItemSubcategory(path);
            return new WeaponAnalysis(DamageTrack.MAGIC, magicSub,
                    isCombatMelee ? meleeDmg : 0, isCombatMelee ? meleeSpd : 0, isCombatMelee ? meleeExpectedDps : 0,
                    meleeAbilityDps, armorPiercePct, meleeAbilityNote,
                    null, 0, 0, 0, null);
        }

        if (isCombatMelee) {
            PerkSubcategory meleeSub = WeaponClassifier.classifyMeleeWeapon(stack);
            DamageTrack track = isSpellblade ? DamageTrack.HYBRID_MELEE_MAGIC : DamageTrack.MELEE;
            return new WeaponAnalysis(track, meleeSub,
                    meleeDmg, meleeSpd, meleeExpectedDps, meleeAbilityDps, armorPiercePct, meleeAbilityNote,
                    null, 0, 0, 0, null);
        }

        return empty();
    }

    private static WeaponAnalysis empty() {
        return new WeaponAnalysis(DamageTrack.NONE, null, 0, 0, 0, 0, 0, "", null, 0, 0, 0, null);
    }

    private static double computeAttributeValue(double base, Collection<AttributeModifier> modifiers) {
        if (modifiers == null || modifiers.isEmpty()) return base;
        double sumAdd = base;
        double multBase = 0.0;
        double multTotal = 1.0;
        for (AttributeModifier mod : modifiers) {
            switch (mod.getOperation()) {
                case ADDITION -> sumAdd += mod.getAmount();
                case MULTIPLY_BASE -> multBase += mod.getAmount();
                case MULTIPLY_TOTAL -> multTotal *= (1.0 + mod.getAmount());
            }
        }
        return sumAdd * (1.0 + multBase) * multTotal;
    }

    private static int getEnchantLevelById(ItemStack stack, String rlStr) {
        ResourceLocation rl = ResourceLocation.tryParse(rlStr);
        if (rl == null) return 0;
        Enchantment ench = ForgeRegistries.ENCHANTMENTS.getValue(rl);
        return ench == null ? 0 : EnchantmentHelper.getItemEnchantmentLevel(ench, stack);
    }

    private static boolean isPureUtilityTool(Item item, String path) {
        // Keep Swords, Axes, Paxels, Scythes, Hammers, Knives, Claws, Spears, Gavels, Tridents, Modded Weapons;
        // skip plain mining/digging tools (pickaxe, shovel, hoe, shears, wrench, brush)
        if (item instanceof SwordItem) return false;
        if (path.contains("paxel") || path.contains("waraxe") || path.contains("greataxe")
                || path.contains("battleaxe") || path.contains("hammer") || path.contains("scythe")
                || path.contains("gavel") || path.contains("knife") || path.contains("dagger")
                || path.contains("claw") || path.contains("spear") || path.contains("lance")
                || path.contains("halberd") || path.contains("bardiche") || path.contains("glaive")
                || path.contains("blade") || path.contains("sword") || path.contains("claymore")
                || path.contains("katana") || path.contains("tachi") || path.contains("rapier")
                || path.contains("gauntlet") || path.contains("mace") || path.contains("maul")
                || path.contains("cleaver") || path.contains("axe")) {
            // Exclude non-combat utility items containing "pickaxe"
            if (path.contains("pickaxe") || path.contains("mattock")) return true;
            return false;
        }
        if (path.contains("pickaxe") || path.contains("shovel") || path.contains("spade")
                || path.contains("hoe") || path.contains("shears") || path.contains("wrench")
                || path.contains("excavator") || path.contains("drill") || path.contains("saw")
                || path.contains("chisel") || path.contains("sickle") || path.contains("trowel")
                || path.contains("brush") || path.contains("fishing_rod")) {
            return true;
        }
        return (item instanceof TieredItem) && !(item instanceof SwordItem);
    }

    private static boolean isPureMagicImplement(String ns, String path, boolean hasAttackDmgMod, double meleeDmg) {
        if (ns.equals("wom") && path.contains("staff")) return false; // WoM staves are melee polearms!
        if (ns.equals("mowziesmobs") && path.contains("sculptor_staff")) return false; // Melee polearm
        if (path.contains("spell_book") || path.contains("spellbook") || path.contains("grimoire")
                || path.contains("wand") || path.contains("scepter") || path.contains("sceptre")
                || path.contains("artificer_cane") || path.contains("ice_crystal")
                || path.contains("flask_cannon") || path.contains("caster_tome")
                || (path.contains("staff") && !ns.equals("wom") && !path.contains("bo_staff"))) {
            return true;
        }
        if (ns.equals("irons_spellbooks") && !hasAttackDmgMod) {
            return path.contains("book") || path.contains("staff") || path.contains("orb");
        }
        return false;
    }

    private static boolean isHybridSpellblade(String ns, String path, Multimap<Attribute, AttributeModifier> mods) {
        if (ns.equals("ars_nouveau") && path.contains("enchanters_sword")) return true;
        if (ns.equals("irons_spellbooks") && (path.contains("sword") || path.contains("blade")
                || path.contains("rapier") || path.contains("flamberge") || path.contains("scythe")
                || path.contains("spellbreaker"))) {
            return true;
        }
        for (Attribute attr : mods.keySet()) {
            ResourceLocation k = ForgeRegistries.ATTRIBUTES.getKey(attr);
            if (k != null && (k.getNamespace().equals("irons_spellbooks") || k.getPath().contains("spell_power"))) {
                return true;
            }
        }
        return false;
    }

    private static PerkSubcategory classifyMagicItemSubcategory(String path) {
        if (path.contains("flask_cannon") || path.contains("heal")) return PerkSubcategory.MAGIC_HEALING;
        if (path.contains("summon") || path.contains("horn") || path.contains("necro")) return PerkSubcategory.MAGIC_SUMMONING;
        if (path.contains("totem") || path.contains("support") || path.contains("ward")) return PerkSubcategory.MAGIC_SUPPORT;
        return PerkSubcategory.MAGIC_OFFENSE;
    }
}
