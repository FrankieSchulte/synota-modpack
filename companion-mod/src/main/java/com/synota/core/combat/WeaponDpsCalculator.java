package com.synota.core.combat;

import com.synota.core.progression.LockedContentHandler;
import com.synota.core.skills.PerkSubcategory;
import com.synota.core.skills.WeaponClassifier;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Computes unified expected DPS, damage track, ammo info, and perk subcategory metadata
 * for every melee weapon, ranged weapon (bows, crossbows, Scorched Guns firearms, lasers, cannons, thrown),
 * magic implement, shield, and arrow/dart/bullet across all installed NeoForge 1.21.1 mods.
 */
public final class WeaponDpsCalculator {
    private static volatile boolean scgunsReflectResolved = false;
    private static volatile Method scgunsGetModifiedGun = null;
    private static volatile Method scgunsGetGeneral = null;
    private static volatile Method scgunsGetProjectile = null;
    private static volatile Method scgunsGetReloads = null;
    private static volatile Method scgunsGenGetRate = null;
    private static volatile Method scgunsGenGetProjAmt = null;
    private static volatile Method scgunsGenGetBurstAmt = null;
    private static volatile Method scgunsGenGetBurstCooldown = null;
    private static volatile Method scgunsGenGetFireMode = null;
    private static volatile Method scgunsProjGetDamage = null;
    private static volatile Method scgunsProjGetItem = null;
    private static volatile Method scgunsRelGetMaxAmmo = null;
    private static volatile Method scgunsRelGetReloadTimer = null;
    private static volatile Method scgunsRelGetEmptyMagTimer = null;
    private static volatile Method scgunsRelGetReloadType = null;
    private static volatile Method scgunsRelGetReloadAmount = null;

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
        ResourceLocation rl = BuiltInRegistries.ITEM.getKey(item);
        String id = rl.toString();
        String ns = rl.getNamespace().toLowerCase(Locale.ROOT);
        String path = rl.getPath().toLowerCase(Locale.ROOT);

        // Skip Silent Gear crafting parts, blueprints, templates & materials
        if (WeaponClassifier.isSilentGearNonWeaponPart(ns, path)) {
            return empty();
        }

        // 1. Check Ammunition (arrows, darts, Scorched Guns rounds/shells/cells, Reliquary bullets)
        CombatBalanceTable.AmmoProfile ammo = CombatBalanceTable.AMMO_PROFILES.get(id);
        if (ammo == null && (item instanceof ArrowItem || path.endsWith("_dart")
                || ("scguns".equals(ns) && isScorchedGunAmmoPath(path))
                || ("reliquary".equals(ns) && (path.endsWith("_bullet") || path.endsWith("_magazine"))))) {
            String compat = "scguns".equals(ns) ? "Scorched Guns Firearms"
                    : ("reliquary".equals(ns) ? "Reliquary Hunter's Handgun" : "Compatible Ranged Weapons");
            ammo = new CombatBalanceTable.AmmoProfile(0.0, 0.0, "Ammunition (damage determined by firearm/launcher)", compat);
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

        // 3. Check Ranged Weapons (explicit profile, live Scorched Guns reflection profile, OR generic Bow/Crossbow fallback)
        CombatBalanceTable.RangedProfile rangedProfile = CombatBalanceTable.RANGED_PROFILES.get(id);
        if (rangedProfile == null && WeaponClassifier.isScorchedGun(item)) {
            rangedProfile = resolveScorchedGunProfile(stack);
        }
        PerkSubcategory rangedSub = WeaponClassifier.classifyRangedWeapon(stack);
        boolean isExplicitRanged = rangedProfile != null;
        if (rangedProfile == null) {
            if (item instanceof BowItem) {
                rangedProfile = new CombatBalanceTable.RangedProfile(9.0, 1, 0.90, 0, 0.0, 0.0, 1.0, "Arrow", "Full draw");
            } else if (item instanceof CrossbowItem) {
                rangedProfile = new CombatBalanceTable.RangedProfile(9.0, 1, 0.80, 0, 0.0, 0.0, 1.0, "Arrow / Firework", "Loaded bolt");
            }
        }

        // 4. Inspect Live MAINHAND Attributes for Melee / Magic weapons (1.21.1 DataComponent-aware!)
        Map<Holder<Attribute>, List<AttributeModifier>> mods = new LinkedHashMap<>();
        stack.forEachModifier(EquipmentSlot.MAINHAND, (attr, mod) ->
                mods.computeIfAbsent(attr, k -> new ArrayList<>()).add(mod));

        double meleeDmg = 0.0;
        double meleeSpd = 0.0;
        double armorPiercePct = 0.0;
        List<AttributeModifier> attackDmgMods = mods.get(Attributes.ATTACK_DAMAGE);
        boolean hasAttackDmgMod = attackDmgMods != null && !attackDmgMods.isEmpty();

        if (hasAttackDmgMod) {
            meleeDmg = computeAttributeValue(1.0, attackDmgMods);
            meleeSpd = Math.max(0.25, computeAttributeValue(4.0, mods.get(Attributes.ATTACK_SPEED)));

            // Factor live Sharpness enchant
            int sharp = getEnchantLevelById(stack, "minecraft:sharpness");
            if (sharp > 0) {
                meleeDmg += 0.5 * sharp + 0.5;
            }
            // Factor 1.21.1 Mace enchantments (Breach armor bypass + Density smash bonus)
            int breach = getEnchantLevelById(stack, "minecraft:breach");
            if (breach > 0) {
                armorPiercePct += Math.min(60.0, 15.0 * breach);
            }
            // Read live Epic Fight armor_negation & Puffish armor_shred attributes if present
            for (Map.Entry<Holder<Attribute>, List<AttributeModifier>> entry : mods.entrySet()) {
                ResourceLocation attrKey = BuiltInRegistries.ATTRIBUTE.getKey(entry.getKey().value());
                if (attrKey == null) continue;
                String ak = attrKey.toString();
                if ("epicfight:armor_negation".equals(ak)) {
                    armorPiercePct += computeAttributeValue(0.0, entry.getValue());
                } else if ("puffish_attributes:armor_shred".equals(ak)) {
                    double shredVal = computeAttributeValue(1.0, entry.getValue()) - 1.0;
                    armorPiercePct += Math.max(0.0, shredVal) * 100.0;
                }
            }
        }

        // Distinguish Magic weapons & Spellblades from pure Melee weapons
        boolean isPureMagic = isPureMagicImplement(ns, path, hasAttackDmgMod, meleeDmg);
        boolean isSpellblade = isHybridSpellblade(ns, path, mods);

        // Compute Melee Expected DPS (only for genuine weapons, not bare pickaxes/shovels/hoes unless combat-typed or explicitly overridden)
        boolean isCombatMelee = hasAttackDmgMod && meleeDmg > 1.0 && !isPureUtilityTool(item, id, path);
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
            int fireAspect = getEnchantLevelById(stack, "minecraft:fire_aspect");
            if (fireAspect > 0) {
                meleeAbilityDps += 1.2 * fireAspect;
            }
            int density = getEnchantLevelById(stack, "minecraft:density");
            if (density > 0) {
                meleeAbilityDps += 0.75 * density;
            }
            armorPiercePct = Math.min(100.0, Math.max(0.0, armorPiercePct));
            // Against benchmark mid-tier armored mob (12 armor, ~38% mitigation), armor piercing adds up to +35% effective DPS
            double pierceMult = 1.0 + 0.35 * (armorPiercePct / 100.0);
            meleeExpectedDps = (meleeDmg * meleeSpd) * pierceMult + meleeAbilityDps;
        }

        // Compute Ranged Expected DPS with live vanilla enchants (Power, Flame, Quick Charge, Multishot, Piercing)
        double rangedShotDmg = 0.0;
        double rangedRate = 0.0;
        double rangedDps = 0.0;
        if (rangedProfile != null) {
            double dmgMult = 1.0;
            double fireMult = 1.0;
            double reloadMult = 1.0;
            double extraDps = 0.0;

            int power = getEnchantLevelById(stack, "minecraft:power");
            if (power > 0) {
                dmgMult *= (1.0 + 0.25 * (power + 1));
            }
            int flame = getEnchantLevelById(stack, "minecraft:flame");
            if (flame > 0) {
                extraDps += 1.2;
            }
            int quickCharge = getEnchantLevelById(stack, "minecraft:quick_charge");
            if (quickCharge > 0) {
                fireMult *= 1.0 / Math.max(0.35, 1.0 - 0.20 * quickCharge);
            }
            int multishot = getEnchantLevelById(stack, "minecraft:multishot");
            if (multishot > 0) {
                dmgMult *= 1.35;
            }
            int piercing = getEnchantLevelById(stack, "minecraft:piercing");
            if (piercing > 0) {
                dmgMult *= (1.0 + 0.06 * piercing);
            }
            // Scorched Guns firearm enchantments (Trigger Finger, Quick Hands, Heavy Shot, Puncturing)
            if ("scguns".equals(ns)) {
                int triggerFinger = getEnchantLevelById(stack, "scguns:trigger_finger");
                if (triggerFinger > 0) {
                    fireMult *= (1.0 + 0.12 * triggerFinger);
                }
                int quickHands = getEnchantLevelById(stack, "scguns:quick_hands");
                if (quickHands > 0) {
                    reloadMult *= (1.0 + 0.15 * quickHands);
                }
                int heavyShot = getEnchantLevelById(stack, "scguns:heavy_shot");
                if (heavyShot > 0) {
                    dmgMult *= (1.0 + 0.10 * heavyShot);
                }
                int puncturing = getEnchantLevelById(stack, "scguns:puncturing");
                if (puncturing > 0) {
                    dmgMult *= (1.0 + 0.06 * puncturing);
                }
            }

            rangedShotDmg = rangedProfile.totalShotDamage() * dmgMult;
            rangedRate = rangedProfile.shotsPerSec() * fireMult;
            rangedDps = rangedProfile.sustainedDps(dmgMult, fireMult, reloadMult) + extraDps;
        }

        // Decide primary DamageTrack & PerkSubcategory
        if (rangedProfile != null && (isExplicitRanged || rangedSub != PerkSubcategory.RANGED_GENERAL)) {
            boolean dualThrown = !"scguns".equals(ns) && (item instanceof TridentItem || path.contains("spear")
                    || path.contains("bardiche") || path.contains("ceraunus") || path.contains("astrape")
                    || path.contains("trident")) && isCombatMelee;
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

    /**
     * Reads live modified gun stats from Scorched Guns Neoforged ({@code top.ribs.scguns.item.GunItem})
     * via cached reflection and applies {@link CombatBalanceTable#computeScorchedGunScale(int, double, double)}
     * so live combat damage and tooltips remain 100% synchronized across all 141 firearms.
     */
    public static CombatBalanceTable.RangedProfile resolveScorchedGunProfile(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !WeaponClassifier.isScorchedGun(stack.getItem())) {
            return null;
        }
        initScorchedGunReflection();
        if (scgunsGetModifiedGun == null || scgunsGetGeneral == null || scgunsGetProjectile == null || scgunsGetReloads == null) {
            return null;
        }
        try {
            Object gun = scgunsGetModifiedGun.invoke(stack.getItem(), stack);
            if (gun == null) return null;
            Object general = scgunsGetGeneral.invoke(gun);
            Object proj = scgunsGetProjectile.invoke(gun);
            Object reloads = scgunsGetReloads.invoke(gun);
            if (general == null || proj == null || reloads == null) return null;

            double rawTotalShotDmg = ((Number) scgunsProjGetDamage.invoke(proj)).doubleValue();
            if (rawTotalShotDmg <= 0.0) return null;

            int pellets = Math.max(1, ((Number) scgunsGenGetProjAmt.invoke(general)).intValue());
            int rateTicks = Math.max(1, ((Number) scgunsGenGetRate.invoke(general)).intValue());
            double shotsPerSec = 20.0 / rateTicks;

            // Factor burst-fire cooldowns (fixes 7 burst firearms like locust, super_shotgun, weevil, etc. being over-nerfed 2x-2.5x)
            if (scgunsGenGetBurstAmt != null && scgunsGenGetBurstCooldown != null) {
                int burstAmt = ((Number) scgunsGenGetBurstAmt.invoke(general)).intValue();
                int burstCd = ((Number) scgunsGenGetBurstCooldown.invoke(general)).intValue();
                String fireModeStr = scgunsGenGetFireMode != null && scgunsGenGetFireMode.invoke(general) != null
                        ? scgunsGenGetFireMode.invoke(general).toString().toUpperCase(Locale.ROOT)
                        : "";
                if (burstAmt > 1 && burstCd > 0 && (fireModeStr.isEmpty() || fireModeStr.contains("BURST"))) {
                    double burstCycleTicks = (double) (burstAmt - 1) * rateTicks + burstCd;
                    shotsPerSec = (20.0 * burstAmt) / Math.max(1.0, burstCycleTicks);
                }
            }

            int magSize = Math.max(1, ((Number) scgunsRelGetMaxAmmo.invoke(reloads)).intValue());
            int reloadTicks = Math.max(1, ((Number) scgunsRelGetReloadTimer.invoke(reloads)).intValue());
            int emptyMagTicks = scgunsRelGetEmptyMagTimer != null
                    ? Math.max(0, ((Number) scgunsRelGetEmptyMagTimer.invoke(reloads)).intValue())
                    : 0;
            int reloadAmt = Math.max(1, ((Number) scgunsRelGetReloadAmount.invoke(reloads)).intValue());
            Object reloadTypeObj = scgunsRelGetReloadType.invoke(reloads);
            String reloadType = reloadTypeObj != null ? reloadTypeObj.toString().toLowerCase(Locale.ROOT) : "";
            double reloadSec = reloadType.contains("manual")
                    ? ((reloadTicks / 20.0) * ((double) magSize / reloadAmt)) + (emptyMagTicks / 20.0)
                    : ((reloadTicks + emptyMagTicks) / 20.0);

            double fireCycle = magSize / shotsPerSec;
            double rawSustainedDps = (rawTotalShotDmg * magSize) / Math.max(0.05, fireCycle + reloadSec);

            int tier = LockedContentHandler.getDisplayTierForItem(stack);
            if (tier <= 0) {
                tier = rawSustainedDps >= 40.0 ? 4 : (rawSustainedDps >= 22.0 ? 3 : (rawSustainedDps >= 14.0 ? 2 : 1));
            }
            double scale = CombatBalanceTable.computeScorchedGunScale(tier, rawTotalShotDmg, rawSustainedDps);

            String ammoLabel = "Firearm Ammo";
            Object ammoItemObj = scgunsProjGetItem.invoke(proj);
            if (ammoItemObj instanceof Item ammoItem) {
                String translated = ammoItem.getDescription().getString();
                if (translated != null && !translated.isBlank()) {
                    ammoLabel = translated;
                }
            }
            String note = scale < 0.99
                    ? String.format(Locale.ROOT, "Tier %d balanced (%.0f%%)", tier, scale * 100.0)
                    : (scale > 1.01
                    ? String.format(Locale.ROOT, "Tier %d tuned (+%.0f%%)", tier, (scale - 1.0) * 100.0)
                    : "Scorched Guns firearm");

            // Scorched Guns divides projectile.damage across projectileAmount pellets
            double dmgPerPellet = rawTotalShotDmg / pellets;
            return new CombatBalanceTable.RangedProfile(
                    dmgPerPellet,
                    pellets,
                    shotsPerSec,
                    magSize,
                    reloadSec,
                    0.0,
                    scale,
                    ammoLabel,
                    note
            );
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void initScorchedGunReflection() {
        if (scgunsReflectResolved) return;
        scgunsReflectResolved = true;
        try {
            Class<?> gunItemCls = Class.forName("top.ribs.scguns.item.GunItem");
            Class<?> gunCls = Class.forName("top.ribs.scguns.common.Gun");
            Class<?> genCls = Class.forName("top.ribs.scguns.common.Gun$General");
            Class<?> projCls = Class.forName("top.ribs.scguns.common.Gun$Projectile");
            Class<?> relCls = Class.forName("top.ribs.scguns.common.Gun$Reloads");
            scgunsGetModifiedGun = gunItemCls.getMethod("getModifiedGun", ItemStack.class);
            scgunsGetGeneral = gunCls.getMethod("getGeneral");
            scgunsGetProjectile = gunCls.getMethod("getProjectile");
            scgunsGetReloads = gunCls.getMethod("getReloads");
            scgunsGenGetRate = genCls.getMethod("getRate");
            scgunsGenGetProjAmt = genCls.getMethod("getProjectileAmount");
            try { scgunsGenGetBurstAmt = genCls.getMethod("getBurstAmount"); } catch (Throwable ignored) {}
            try { scgunsGenGetBurstCooldown = genCls.getMethod("getBurstCooldown"); } catch (Throwable ignored) {}
            try { scgunsGenGetFireMode = genCls.getMethod("getFireMode"); } catch (Throwable ignored) {}
            scgunsProjGetDamage = projCls.getMethod("getDamage");
            scgunsProjGetItem = projCls.getMethod("getItem");
            scgunsRelGetMaxAmmo = relCls.getMethod("getMaxAmmo");
            scgunsRelGetReloadTimer = relCls.getMethod("getReloadTimer");
            try { scgunsRelGetEmptyMagTimer = relCls.getMethod("getEmptyMagTimer"); } catch (Throwable ignored) {}
            scgunsRelGetReloadType = relCls.getMethod("getReloadType");
            scgunsRelGetReloadAmount = relCls.getMethod("getReloadAmount");
        } catch (Throwable ignored) {
            scgunsGetModifiedGun = null;
        }
    }

    private static boolean isScorchedGunAmmoPath(String path) {
        if (path.contains("unfinished_") || path.contains("mold") || path.contains("casing") || path.contains("box")) {
            return false;
        }
        return path.endsWith("_round") || path.endsWith("_bullet") || path.endsWith("_shell")
                || path.endsWith("_cell") || path.endsWith("_slug") || path.endsWith("buckshot")
                || path.equals("grapeshot") || path.equals("powder_and_ball") || path.equals("shotball")
                || path.equals("shulkshot") || path.equals("microjet") || path.equals("rocket")
                || path.equals("energy_core") || path.equals("blaze_fuel");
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
            switch (mod.operation()) {
                case ADD_VALUE -> sumAdd += mod.amount();
                case ADD_MULTIPLIED_BASE -> multBase += mod.amount();
                case ADD_MULTIPLIED_TOTAL -> multTotal *= (1.0 + mod.amount());
            }
        }
        return sumAdd * (1.0 + multBase) * multTotal;
    }

    private static int getEnchantLevelById(ItemStack stack, String rlStr) {
        ItemEnchantments enchants = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (enchants.isEmpty()) return 0;
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchants.entrySet()) {
            boolean matches = entry.getKey().unwrapKey()
                    .map(k -> k.location().toString().equals(rlStr))
                    .orElse(false);
            if (matches) {
                return entry.getIntValue();
            }
        }
        return 0;
    }

    private static boolean isPureUtilityTool(Item item, String id, String path) {
        if (item instanceof SwordItem || item instanceof MaceItem) return false;
        // Any tool explicitly given a combat melee ability (e.g. extended_industrialization:ultimate_laser_drill) displays combat DPS
        if (CombatBalanceTable.MELEE_ABILITIES.containsKey(id)) return false;
        if (path.contains("paxel") || path.contains("waraxe") || path.contains("war_axe")
                || path.contains("greataxe") || path.contains("battleaxe") || path.contains("hammer")
                || path.contains("scythe") || path.contains("gavel") || path.contains("knife")
                || path.contains("dagger") || path.contains("claw") || path.contains("spear")
                || path.contains("lance") || path.contains("halberd") || path.contains("bardiche")
                || path.contains("glaive") || path.contains("blade") || path.contains("sword")
                || path.contains("claymore") || path.contains("katana") || path.contains("tachi")
                || path.contains("rapier") || path.contains("saber") || path.contains("cutlass")
                || path.contains("machete") || path.contains("gauntlet") || path.contains("mace")
                || path.contains("maul") || path.contains("cleaver") || path.contains("chainsaw")
                || path.contains("chakram") || path.contains("twinblade") || path.endsWith("_sai")
                || path.contains("flamberge") || path.contains("bayonet") || path.contains("axe")) {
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
        if (ns.equals("wom") && path.contains("staff")) return false;
        if (ns.equals("mowziesmobs") && path.contains("sculptor_staff")) return false;
        if (path.contains("spell_book") || path.contains("spellbook") || path.contains("grimoire")
                || path.contains("wand") || path.contains("scepter") || path.contains("sceptre")
                || path.contains("artificer_cane") || path.contains("ice_crystal")
                || path.contains("flask_cannon") || path.contains("caster_tome")
                || path.contains("disc_driver") || path.contains("unwinding_chaos")
                || (path.contains("staff") && !ns.equals("wom") && !path.contains("bo_staff"))) {
            return true;
        }
        if ((ns.equals("irons_spellbooks") || ns.equals("cataclysm_spellbooks")) && !hasAttackDmgMod) {
            return path.contains("book") || path.contains("staff") || path.contains("orb") || path.contains("disc_driver");
        }
        return false;
    }

    private static boolean isHybridSpellblade(String ns, String path, Map<Holder<Attribute>, List<AttributeModifier>> mods) {
        if (ns.equals("ars_nouveau") && path.contains("enchanters_sword")) return true;
        if ((ns.equals("irons_spellbooks") || ns.equals("cataclysm_spellbooks"))
                && (path.contains("sword") || path.contains("blade")
                || path.contains("rapier") || path.contains("flamberge") || path.contains("scythe")
                || path.contains("katana") || path.contains("dagger")
                || path.contains("spellbreaker") || path.contains("spellstealer") || path.contains("spirit_sunderer")
                || path.contains("hellrazor") || path.contains("magehunter") || path.contains("misery") || path.contains("twilight_gale")
                || path.contains("hellfire_forge") || path.contains("the_berserker") || path.contains("the_combuster")
                || path.contains("the_nightstalker") || path.contains("burst_sheath")
                || path.contains("gauntlet") || path.contains("power_glove") || path.contains("soul_brazier"))) {
            return true;
        }
        if (ns.equals("simplyswords") && (path.startsWith("magi") || path.equals("arcanethyst") || path.equals("caelestis"))) {
            return true;
        }
        for (Holder<Attribute> attr : mods.keySet()) {
            ResourceLocation k = BuiltInRegistries.ATTRIBUTE.getKey(attr.value());
            if (k != null && (k.getNamespace().equals("irons_spellbooks")
                    || k.getNamespace().equals("cataclysm_spellbooks")
                    || k.getPath().contains("spell_power"))) {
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
