package com.synota.core.client;

import com.synota.core.combat.CombatBalanceTable;
import com.synota.core.combat.WeaponDpsCalculator;
import com.synota.core.skills.PerkSubcategory;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;
import java.util.Locale;

/**
 * Enhances weapon, ammo, and shield tooltips across all mods:
 * <ul>
 *   <li>Distinguishes damage types ("Melee Damage" / "Ranged Damage" / "Magic Damage") so players
 *       immediately see which skill XP track a weapon trains.</li>
 *   <li>Displays Ranged Damage, Fire Rate (Attack Speed), Magazine/Reload, and Ammo bonuses for all
 *       bows, crossbows, firearms, cannons, thrown weapons, and bullets/arrows/darts.</li>
 *   <li>Displays computed Expected DPS (accounting for swing/fire speed, armor piercing, and cooldown abilities).</li>
 *   <li>Displays the exact Roguelike Perk Subcategory (e.g. Long Reach, Heavy Weapon, Fast Blade, Archery,
 *       Firearms, Thrown) so players know which passive perks buff the item and can filter by it in JEI.</li>
 * </ul>
 */
public final class WeaponTooltipHandler {

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onItemTooltip(ItemTooltipEvent event) {
        try {
            handleItemTooltip(event);
        } catch (Throwable ignored) {
            // Never let tooltip analysis throw during async Creative Search indexing
        }
    }

    private void handleItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return;

        WeaponDpsCalculator.WeaponAnalysis analysis = WeaponDpsCalculator.analyze(stack);
        if (analysis.track() == WeaponDpsCalculator.DamageTrack.NONE) return;

        List<Component> lines = event.getToolTip();

        // 1. Relabel vanilla "Attack Damage" line -> "Melee Damage" / "Magic Damage" / "Melee / Magic Damage"
        int lastAttrLineIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            Component line = lines.get(i);
            String plain = line.getString();
            boolean isAttackDmgLine = containsTranslationKey(line, "attribute.name.generic.attack_damage")
                    || plain.contains("Attack Damage");
            boolean isAttackSpdLine = containsTranslationKey(line, "attribute.name.generic.attack_speed")
                    || plain.contains("Attack Speed");
            if (isAttackDmgLine) {
                lastAttrLineIdx = i;
                if (analysis.track() == WeaponDpsCalculator.DamageTrack.MELEE
                        || analysis.track() == WeaponDpsCalculator.DamageTrack.MAGIC
                        || analysis.track() == WeaponDpsCalculator.DamageTrack.HYBRID_MELEE_MAGIC) {
                    String replaced = plain.replace("Attack Damage", analysis.track().damageLabel);
                    Style effectiveStyle = line.getStyle();
                    if (effectiveStyle.getColor() == null) {
                        for (Component sibling : line.getSiblings()) {
                            if (sibling.getStyle().getColor() != null) {
                                effectiveStyle = sibling.getStyle();
                                break;
                            }
                        }
                    }
                    if (effectiveStyle.getColor() == null) {
                        effectiveStyle = Style.EMPTY.withColor(ChatFormatting.DARK_GREEN);
                    }
                    lines.set(i, Component.literal(replaced).withStyle(effectiveStyle));
                }
            } else if (isAttackSpdLine) {
                lastAttrLineIdx = i;
            }
        }

        // Determine clean insertion point (right after attribute block if present, else before advanced ID / mod footer)
        int insertIdx = findInsertIndex(lines, lastAttrLineIdx);

        // 2. Ammo / Bullet / Arrow / Dart Tooltip
        if (analysis.track() == WeaponDpsCalculator.DamageTrack.AMMO && analysis.ammoProfile() != null) {
            CombatBalanceTable.AmmoProfile ap = analysis.ammoProfile();
            if (ap.bonusDamage() > 0.0) {
                lines.add(insertIdx++, Component.literal(" +" + fmt1(ap.bonusDamage()) + " Ranged Damage")
                        .withStyle(ChatFormatting.DARK_GREEN));
            } else {
                lines.add(insertIdx++, Component.literal(" +0.0 Bonus Damage (uses weapon's Ranged Damage)")
                        .withStyle(ChatFormatting.GRAY));
            }
            if (ap.dotBonusDps() > 0.0) {
                lines.add(insertIdx++, Component.literal(" ⚡ +" + fmt1(ap.dotBonusDps()) + " Est. Bonus DPS")
                        .withStyle(ChatFormatting.GOLD));
            }
            if (ap.effectSummary() != null && !ap.effectSummary().isEmpty()) {
                lines.add(insertIdx++, Component.literal(" • " + ap.effectSummary())
                        .withStyle(ChatFormatting.AQUA));
            }
            if (ap.compatibleWeapons() != null && !ap.compatibleWeapons().isEmpty()) {
                lines.add(insertIdx++, Component.literal(" ◈ Ammo For: " + ap.compatibleWeapons())
                        .withStyle(ChatFormatting.GRAY));
            }
            return;
        }

        // 3. Shield Tooltip
        if (analysis.track() == WeaponDpsCalculator.DamageTrack.SHIELD) {
            lines.add(insertIdx++, Component.literal("✦ XP Track: Defense Combat")
                    .withStyle(Style.EMPTY.withColor(analysis.track().accentRgb)));
            lines.add(insertIdx++, Component.literal("◈ Perk Class: Shieldcraft (Defense Perks)")
                    .withStyle(ChatFormatting.AQUA));
            return;
        }

        // 4. Ranged Weapon Stats (Ranged Damage, Attack Speed, Mag/Reload, Est. DPS)
        if (analysis.hasRangedStats()) {
            CombatBalanceTable.RangedProfile rp = analysis.rangedProfile();
            String dmgText;
            if (rp.pellets() > 1) {
                double perPellet = analysis.rangedPerShotDamage() / rp.pellets();
                dmgText = " " + fmt1(analysis.rangedPerShotDamage()) + " Ranged Damage (" + rp.pellets() + "x" + fmt1(perPellet) + ")";
            } else {
                dmgText = " " + fmt1(analysis.rangedPerShotDamage()) + " Ranged Damage";
            }
            lines.add(insertIdx++, Component.literal(dmgText).withStyle(ChatFormatting.DARK_GREEN));

            String spdText = " " + fmt2(analysis.rangedFireRate()) + " Attack Speed (shots/s)";
            if (rp.magSize() > 0 && rp.reloadSeconds() > 0.0) {
                spdText += " · Mag " + rp.magSize() + " (" + fmt1(rp.reloadSeconds()) + "s reload)";
            }
            lines.add(insertIdx++, Component.literal(spdText).withStyle(ChatFormatting.DARK_GREEN));

            String dpsLine = " ⚡ Est. Ranged DPS: " + fmt1(analysis.rangedExpectedDps());
            if (rp.bonusDps() > 0.0) {
                dpsLine += " (+" + fmt1(rp.bonusDps()) + " ability)";
            }
            lines.add(insertIdx++, Component.literal(dpsLine).withStyle(ChatFormatting.GOLD));

            if (rp.ammoLabel() != null && !rp.ammoLabel().isEmpty()) {
                String meta = " • Ammo: " + rp.ammoLabel();
                if (rp.note() != null && !rp.note().isEmpty()) {
                    meta += " · " + rp.note();
                }
                lines.add(insertIdx++, Component.literal(meta).withStyle(ChatFormatting.GRAY));
            }
        }

        // 5. Melee Expected DPS Summary
        if (analysis.hasMeleeStats()) {
            StringBuilder dps = analysis.meleeExpectedDps() >= 1000.0
                    ? new StringBuilder(" ⚡ Est. DPS: Apex (").append(Math.round(analysis.meleeDamage())).append(" DMG)")
                    : new StringBuilder(" ⚡ Est. DPS: ").append(fmt1(analysis.meleeExpectedDps()));
            boolean hasBreakdown = analysis.meleeAbilityDps() > 0.05 || analysis.armorPiercePct() > 0.5;
            if (hasBreakdown) {
                dps.append(" (");
                boolean needDot = false;
                if (analysis.meleeAbilityDps() > 0.05) {
                    dps.append("+").append(fmt1(analysis.meleeAbilityDps())).append(" ability");
                    needDot = true;
                }
                if (analysis.armorPiercePct() > 0.5) {
                    if (needDot) dps.append(" · ");
                    dps.append("+").append(Math.round(analysis.armorPiercePct())).append("% pierce");
                }
                dps.append(")");
            }
            lines.add(insertIdx++, Component.literal(dps.toString()).withStyle(ChatFormatting.GOLD));
            if (analysis.meleeAbilityNote() != null && !analysis.meleeAbilityNote().isEmpty()) {
                lines.add(insertIdx++, Component.literal(" • Special: " + analysis.meleeAbilityNote())
                        .withStyle(ChatFormatting.GRAY));
            }
        }

        // 6. Combat Skill XP Track & Perk Subcategory (JEI-searchable!)
        lines.add(insertIdx++, Component.literal("✦ XP Track: " + analysis.track().xpLabel)
                .withStyle(Style.EMPTY.withColor(analysis.track().accentRgb)));

        if (analysis.perkSubcategory() != null) {
            lines.add(insertIdx++, Component.literal("◈ Perk Class: " + formatPerkClassLabel(analysis.perkSubcategory()))
                    .withStyle(ChatFormatting.AQUA));
        }
    }

    private static String formatPerkClassLabel(PerkSubcategory sub) {
        return switch (sub) {
            case MELEE_HEAVY -> "Heavy Weapon (Axes, Greatswords, Hammers)";
            case MELEE_FAST -> "Fast Blade & Fist (Daggers, Katanas, Gauntlets)";
            case MELEE_REACH -> "Long Reach (Polearms, Spears, Scythes)";
            case MELEE_SPELLBLADE -> "Spellblade & Runic (Arcane & Soul-Infused Blades)";
            case MELEE_GENERAL -> "General Melee (Swords & Blades)";
            case RANGED_ARCHERY -> "Archery (Bows & Crossbows)";
            case RANGED_FIREARMS -> "Ballistic Firearms (Pistols, Shotguns, Rifles)";
            case RANGED_ENERGY_HEAVY -> "Heavy Ordnance & Lasers (Cannons, Plasma, Railguns)";
            case RANGED_THROWN -> "Thrown & Boomerangs (Spears, Chakrams, Boomerangs)";
            case RANGED_GENERAL -> "General Ranged";
            case MAGIC_OFFENSE -> "Arcane Offense (Magic Spells & Staves)";
            case MAGIC_HEALING -> "Restoration Magic (Healing & Flasks)";
            case MAGIC_SUMMONING -> "Summoning Magic (Minions & Conjuration)";
            case MAGIC_SUPPORT -> "Party Support Magic (Buffs & Wards)";
            case MAGIC_GENERAL -> "General Magic";
            case DEFENSE_SHIELD -> "Shieldcraft (Shields & Guard)";
            case DEFENSE_EVASION -> "Agility & Evasion (Light Armor & Dodge)";
            case DEFENSE_ARMOR -> "Armor & Vitality";
        };
    }

    private static int findInsertIndex(List<Component> lines, int lastAttrLineIdx) {
        if (lastAttrLineIdx >= 0 && lastAttrLineIdx + 1 <= lines.size()) {
            return lastAttrLineIdx + 1;
        }
        // Insert before dark-gray item ID / mod name footer if present
        for (int i = lines.size() - 1; i >= 1; i--) {
            String s = lines.get(i).getString();
            if (s.contains(":") || lines.get(i).getStyle().isItalic()) {
                continue;
            }
            return i + 1;
        }
        return lines.size();
    }

    private static boolean containsTranslationKey(Component comp, String targetKey) {
        if (comp == null) return false;
        ComponentContents contents = comp.getContents();
        if (contents instanceof TranslatableContents tc) {
            if (targetKey.equals(tc.getKey())) return true;
            for (Object arg : tc.getArgs()) {
                if (arg instanceof Component c && containsTranslationKey(c, targetKey)) {
                    return true;
                }
            }
        }
        for (Component sibling : comp.getSiblings()) {
            if (containsTranslationKey(sibling, targetKey)) return true;
        }
        return false;
    }

    private static String fmt1(double v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }

    private static String fmt2(double v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }
}
