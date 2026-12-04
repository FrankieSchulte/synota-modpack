package com.synota.core.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.synota.core.SynotaCore;
import com.synota.core.economy.TerrariaCoinHelper;
import com.synota.core.progression.LockedContentHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Unified tooltip polish & normalization for ScrubNub Synota's Suite (NeoForge 1.21.1):
 * <ol>
 *   <li>Ensures AStages-hidden items always display {@code Unfamiliar Item (Tier X)} instead of bare
 *       {@code Unfamiliar Item}.</li>
 *   <li>Displays Shipping Bin sell prices with genuine inline Terraria coin sprites
 *       ({@code synota:coins} bitmap font referencing {@code lightmanscurrency:item/coin_*.png})
 *       and authentic coin colors (Copper, Silver, Gold, Platinum).</li>
 *   <li>Moves Modern Industrialization's {@code Total Energy Stored: ... EU} line and skipped
 *       mod-added descriptive/spec tooltips (e.g. Sophisticated Storage barrel stats) behind the
 *       same {@code Hold Ctrl} expand system used by Item Descriptions, keeping core stats,
 *       enchantments, durability, sell value, and mod footer always visible.</li>
 * </ol>
 */
public final class SynotaTooltipEnhancer {
    private static final ResourceLocation COIN_FONT = ResourceLocation.fromNamespaceAndPath("synota", "coins");
    private static final String GLYPH_COPPER = "\uE001";
    private static final String GLYPH_SILVER = "\uE002";
    private static final String GLYPH_GOLD = "\uE003";
    private static final String GLYPH_PLATINUM = "\uE004";

    private static final int COLOR_LABEL = 0xA0A8B8;
    private static final int COLOR_BATCH = 0x8A93A6;
    private static final int COLOR_COPPER = 0xEB9C6E;
    private static final int COLOR_SILVER = 0xD6DEE8;
    private static final int COLOR_GOLD = 0xFFE47A;
    private static final int COLOR_PLATINUM = 0xE2E8FF;
    private static final int COLOR_HINT = 0xAAAAAA;

    private static final Style COIN_ICON_STYLE = Style.EMPTY
            .withFont(COIN_FONT)
            .withColor(0xFFFFFF)
            .withItalic(false)
            .withBold(false);

    // Shipping Bin client reflection cache (rebuilt automatically whenever trades sync)
    private static boolean shippingReflectionChecked = false;
    private static Method sbGetTradeManagerMethod = null;
    private static Method sbGetTradesMethod = null;
    private static Method sbTradeInputMethod = null;
    private static Method sbTradeOutputMethod = null;
    private static Method sbInputIngredientMethod = null;
    private static Method sbInputCountMethod = null;

    private static Map<?, ?> lastTradesRef = null;
    private static int lastTradesSize = -1;
    private static Map<Item, SellPriceInfo> sellPriceCache = new IdentityHashMap<>();

    private record SellPriceInfo(long copperValue, int batchCount) {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onItemTooltip(ItemTooltipEvent event) {
        try {
            ItemStack stack = event.getItemStack();
            if (stack == null || stack.isEmpty()) return;
            List<Component> lines = event.getToolTip();
            if (lines == null || lines.isEmpty()) return;

            // 1. Defensive fallback: rewrite bare "Unfamiliar Item" -> "Unfamiliar Item (Tier X)"
            normalizeUnfamiliarTitle(stack, lines);

            // 1b. Universal deduplication: drop identical duplicate effect/description lines added by
            //     overlapping tooltip mods (e.g. Delight addons + FoodEffectTooltips)
            deduplicateTooltipLines(lines);

            // 2. Fold Total Energy Stored + skipped mod-added info tooltips behind Hold Ctrl
            boolean ctrlHeld = isControlDownSafely();
            boolean foldedAny = false;
            if (!ctrlHeld) {
                foldedAny = foldSecondaryTooltipLines(stack, lines);
            }

            // 3. Inject Shipping Bin Sell Price line (with real inline Terraria coin icons & colors)
            SellPriceInfo sellPrice = lookupSellPrice(stack);
            if (sellPrice != null && sellPrice.copperValue() > 0L) {
                insertSellPriceLine(lines, buildSellPriceComponent(sellPrice));
            }

            // 4. Ensure a consistent Hold-Ctrl hint exists whenever we folded lines and no Ctrl hint is shown
            if (foldedAny && !hasCtrlHintLine(lines)) {
                insertCtrlHintLine(lines);
            }
        } catch (Throwable t) {
            // Never let tooltip enhancement throw inside JEI or inventory rendering
            SynotaCore.LOGGER.debug("[Synota] Tooltip enhancement skipped: {}", t.toString());
        }
    }

    // ------------------------------------------------------------------------
    // 1. Unfamiliar Item (Tier X)
    // ------------------------------------------------------------------------
    private static void normalizeUnfamiliarTitle(ItemStack stack, List<Component> lines) {
        Component title = lines.get(0);
        if (title == null) return;
        String plain = title.getString().trim();
        if (!plain.equalsIgnoreCase("Unfamiliar Item")) return;

        int tier = LockedContentHandler.getRequiredTierForItem(stack);
        if (tier <= 0) {
            tier = LockedContentHandler.getDisplayTierForItem(stack);
        }
        if (tier > 0) {
            lines.set(0, Component.literal("Unfamiliar Item (Tier " + tier + ")").withStyle(title.getStyle()));
        }
    }

    // ------------------------------------------------------------------------
    // 1b. Universal Tooltip Line Deduplication
    // ------------------------------------------------------------------------
    private static void deduplicateTooltipLines(List<Component> lines) {
        if (lines.size() <= 2) return;

        Set<String> seen = new HashSet<>(lines.size());
        List<Component> deduped = new ArrayList<>(lines.size());
        deduped.add(lines.get(0));

        boolean removedAny = false;
        for (int i = 1; i < lines.size(); i++) {
            Component comp = lines.get(i);
            String plain = comp != null ? comp.getString() : "";
            String trimmed = plain.trim();

            // Always preserve blank spacing lines & container stack listings ("Cobblestone x64")
            if (trimmed.isEmpty() || isContainerQuantityLine(trimmed)) {
                deduped.add(comp);
                continue;
            }

            String normalized = trimmed.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
            if (!seen.add(normalized)) {
                removedAny = true;
                continue;
            }
            deduped.add(comp);
        }

        if (removedAny) {
            lines.clear();
            lines.addAll(deduped);
        }
    }

    private static boolean isContainerQuantityLine(String trimmed) {
        // Preserve repeated shulker/bundle item counts like "Cobblestone x64" or separator rules
        if (trimmed.startsWith("---") || trimmed.startsWith("===")) return true;
        int idx = trimmed.lastIndexOf(" x");
        if (idx > 0 && idx + 2 < trimmed.length()) {
            for (int i = idx + 2; i < trimmed.length(); i++) {
                if (!Character.isDigit(trimmed.charAt(i))) return false;
            }
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------------
    // 2. Fold Total Energy Stored & Skipped Mod Tooltips Under Hold-Ctrl
    // ------------------------------------------------------------------------
    private static boolean foldSecondaryTooltipLines(ItemStack stack, List<Component> lines) {
        if (lines.size() <= 1) return false;

        Set<String> enchantmentNames = collectEnchantmentNames(stack);
        int modFooterIdx = findModNameFooterIndex(lines);

        List<Component> kept = new ArrayList<>(lines.size());
        kept.add(lines.get(0)); // Always keep display name

        boolean hidAny = false;
        boolean inAttributeSection = false;

        for (int i = 1; i < lines.size(); i++) {
            Component comp = lines.get(i);
            String plain = comp.getString();
            String trimmed = plain.trim();

            // Always preserve mod footer and everything below it (e.g. F3+H IDs / mod name)
            if (modFooterIdx >= 0 && i >= modFooterIdx) {
                kept.add(comp);
                continue;
            }

            // Blank line: defer trimming duplicates until end, keep if directly before attribute header
            if (trimmed.isEmpty()) {
                kept.add(comp);
                inAttributeSection = false;
                continue;
            }

            // Always hide Modern Industrialization's "Total Energy Stored: ... EU" unless Ctrl is held
            if (isTotalEnergyStoredLine(comp, trimmed)) {
                hidAny = true;
                continue;
            }

            // Always keep essential gameplay lines visible
            if (isAlwaysVisibleLine(comp, trimmed, enchantmentNames, inAttributeSection)) {
                if (isAttributeHeader(comp, trimmed)) {
                    inAttributeSection = true;
                }
                kept.add(comp);
                continue;
            }

            // Any remaining non-essential descriptive/spec line (e.g. Sophisticated Storage
            // "1 slot, 64x base stack size multiplier", Silent Gear material hints, mod prose)
            // gets folded cleanly under Hold-Ctrl!
            if (isCollapsibleModTooltipLine(comp, trimmed)) {
                hidAny = true;
                continue;
            }

            kept.add(comp);
        }

        if (!hidAny) return false;

        // Clean up leading/trailing/double empty separator lines created by hiding entries
        List<Component> cleaned = new ArrayList<>(kept.size());
        for (int i = 0; i < kept.size(); i++) {
            Component c = kept.get(i);
            boolean empty = c.getString().trim().isEmpty();
            if (empty) {
                if (cleaned.size() <= 1) continue; // No blank line right under title
                if (cleaned.get(cleaned.size() - 1).getString().trim().isEmpty()) continue; // No double blanks
                if (i == kept.size() - 1) continue; // No trailing blank
                // Don't leave a blank line directly before mod name / hint footer
                if (i + 1 < kept.size()) {
                    String nextTrim = kept.get(i + 1).getString().trim();
                    if (isCtrlHint(kept.get(i + 1), nextTrim) || isLikelyModNameFooter(kept.get(i + 1), i + 1 == kept.size() - 1)) {
                        continue;
                    }
                }
            }
            cleaned.add(c);
        }

        lines.clear();
        lines.addAll(cleaned);
        return true;
    }

    private static boolean isTotalEnergyStoredLine(Component comp, String trimmed) {
        if (containsTranslationKey(comp, "text.modern_industrialization.BaseEuTotalStored")) {
            return true;
        }
        return trimmed.startsWith("Total Energy Stored:");
    }

    private static boolean isAttributeHeader(Component comp, String trimmed) {
        if (containsTranslationKeyPrefix(comp, "item.modifiers.")) return true;
        String lower = trimmed.toLowerCase(Locale.ROOT);
        return lower.startsWith("when in ") || lower.startsWith("when on ") || lower.startsWith("when worn");
    }

    private static boolean isAlwaysVisibleLine(Component comp, String trimmed, Set<String> enchantmentNames, boolean inAttributeSection) {
        // Ctrl/Shift/Alt hints from Item Descriptions, Equipment Compare, Create, etc.
        if (isCtrlHint(comp, trimmed) || isKeybindHint(trimmed)) return true;

        // Attribute headers & modifier lines
        if (isAttributeHeader(comp, trimmed)) return true;
        if (inAttributeSection && (trimmed.startsWith("+") || trimmed.startsWith("-") || Character.isDigit(trimmed.charAt(0)))) {
            return true;
        }
        if (containsTranslationKeyPrefix(comp, "attribute.modifier.")
                || containsTranslationKeyPrefix(comp, "attribute.name.")) {
            return true;
        }

        // WeaponTooltipHandler & Synota progression lines
        if (trimmed.startsWith("⚡") || trimmed.startsWith("✦") || trimmed.startsWith("◈")
                || trimmed.startsWith("• Ammo:") || trimmed.startsWith("• Special:")
                || trimmed.startsWith("✖") || trimmed.startsWith("Sell Value:")
                || trimmed.contains("Bonus Damage") || trimmed.contains("uses weapon's Ranged Damage")
                || trimmed.startsWith("Synota Balance:") || trimmed.startsWith("Synota Unification:")
                || trimmed.startsWith("Submit in Tier") || trimmed.startsWith("Crafted from")
                || trimmed.startsWith("Open Combat Mastery") || trimmed.startsWith("Right-click")) {
            return true;
        }

        // Enchantments (both regular and stored in enchanted books)
        if (!enchantmentNames.isEmpty() && enchantmentNames.contains(trimmed)) {
            return true;
        }
        if (containsTranslationKeyPrefix(comp, "enchantment.")) return true;

        // Durability, Potion effects, Dye color, Smithing template essentials, F3+H advanced info
        if (containsTranslationKey(comp, "item.durability")
                || containsTranslationKey(comp, "item.dyed")
                || containsTranslationKey(comp, "item.color")
                || containsTranslationKeyPrefix(comp, "effect.")
                || containsTranslationKeyPrefix(comp, "potion.")
                || containsTranslationKeyPrefix(comp, "item.minecraft.smithing_template.")
                || containsTranslationKeyPrefix(comp, "container.shulkerBox.")
                || containsTranslationKey(comp, "item.components")
                || containsTranslationKey(comp, "item.nbt_tags")) {
            return true;
        }

        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("durability:")
                || lower.startsWith("components:")
                || lower.startsWith("nbt:")
                || lower.startsWith("#")
                || lower.startsWith("worth ")
                || lower.startsWith("sell value:")
                || lower.startsWith("food:")
                || lower.startsWith("nutrition:")
                || lower.startsWith("saturation:")
                || lower.startsWith("applies to:")
                || lower.startsWith("ingredients:")) {
            return true;
        }

        // F3+H namespaced item ID (e.g. "minecraft:light_blue_wool")
        if (!trimmed.contains(" ") && trimmed.contains(":") && trimmed.indexOf(':') > 0 && trimmed.indexOf(':') < trimmed.length() - 1) {
            return true;
        }

        // Silent Gear material badge stays concise, UNLESS it's just the unconfigured "[Not Bound]" prompt
        if (trimmed.startsWith("SGear Material")) {
            return !trimmed.contains("[Not Bound]");
        }

        return false;
    }

    private static boolean isCollapsibleModTooltipLine(Component comp, String trimmed) {
        // Silent Gear "[Not Bound]" prompt
        if (trimmed.startsWith("SGear Material") && trimmed.contains("[Not Bound]")) {
            return true;
        }

        // Check dominant color of the line: informational/spec tooltips from mods are almost always
        // gray (#AAAAAA), dark gray (#555555), muted gray, white, or italic lore.
        // We leave bright status colors (red warnings, blue potion effects, etc.) untouched unless matched above.
        TextColor color = resolveEffectiveColor(comp);
        if (color == null) {
            // Unstyled plain text lines added by mods (like storage specs or descriptions)
            return trimmed.length() >= 8;
        }
        int rgb = color.getValue();
        // Gray (0xAAAAAA), Dark Gray (0x555555), White (0xFFFFFF), muted grays, or light slate
        if (rgb == 0xAAAAAA || rgb == 0x555555 || rgb == 0xFFFFFF || isMutedGray(rgb)) {
            return true;
        }
        // Italic flavor text from mods (excluding blue italic mod name, already protected by modFooterIdx)
        if (comp.getStyle().isItalic() && rgb != 0x5555FF) {
            return true;
        }
        return false;
    }

    private static boolean isMutedGray(int rgb) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        int max = Math.max(r, Math.max(g, b));
        int min = Math.min(r, Math.min(g, b));
        return (max - min) <= 28 && max >= 0x40;
    }

    private static TextColor resolveEffectiveColor(Component comp) {
        if (comp.getStyle().getColor() != null) {
            return comp.getStyle().getColor();
        }
        for (Component sib : comp.getSiblings()) {
            TextColor c = sib.getStyle().getColor();
            if (c != null) return c;
        }
        return null;
    }

    private static Set<String> collectEnchantmentNames(ItemStack stack) {
        Set<String> names = new HashSet<>();
        addEnchantNames(names, stack.get(DataComponents.ENCHANTMENTS));
        addEnchantNames(names, stack.get(DataComponents.STORED_ENCHANTMENTS));
        return names;
    }

    private static void addEnchantNames(Set<String> out, ItemEnchantments enchants) {
        if (enchants == null || enchants.isEmpty()) return;
        for (var entry : enchants.entrySet()) {
            Component full = net.minecraft.world.item.enchantment.Enchantment.getFullname(entry.getKey(), entry.getIntValue());
            out.add(full.getString().trim());
        }
    }

    // ------------------------------------------------------------------------
    // 3. Shipping Bin Live Sell Price Lookup & Terraria Coin Formatting
    // ------------------------------------------------------------------------
    private static SellPriceInfo lookupSellPrice(ItemStack stack) {
        if (stack.isEmpty() || !ModList.get().isLoaded("shippingbin")) return null;
        ensureSellPriceCacheFresh();
        return sellPriceCache.get(stack.getItem());
    }

    private static void ensureSellPriceCacheFresh() {
        ensureShippingReflection();
        if (sbGetTradeManagerMethod == null || sbGetTradesMethod == null) return;
        try {
            Object manager = sbGetTradeManagerMethod.invoke(null);
            if (manager == null) return;
            Object tradesObj = sbGetTradesMethod.invoke(manager);
            if (!(tradesObj instanceof Map<?, ?> trades)) return;

            if (trades == lastTradesRef && trades.size() == lastTradesSize) {
                return;
            }

            Map<Item, SellPriceInfo> rebuilt = new IdentityHashMap<>();
            for (Object trade : trades.values()) {
                if (trade == null) continue;
                Object input = sbTradeInputMethod.invoke(trade);
                Object outputObj = sbTradeOutputMethod.invoke(trade);
                if (input == null || !(outputObj instanceof ItemStack outputStack) || outputStack.isEmpty()) {
                    continue;
                }
                long copperValue = TerrariaCoinHelper.getStackCopperValue(outputStack);
                if (copperValue <= 0L) continue;

                Object ingObj = sbInputIngredientMethod.invoke(input);
                int batchCount = ((Number) sbInputCountMethod.invoke(input)).intValue();
                if (!(ingObj instanceof Ingredient ingredient) || batchCount <= 0) continue;

                SellPriceInfo info = new SellPriceInfo(copperValue, batchCount);
                for (ItemStack match : ingredient.getItems()) {
                    if (match.isEmpty()) continue;
                    Item item = match.getItem();
                    SellPriceInfo existing = rebuilt.get(item);
                    // Prefer single-item trades or highest value per unit if duplicates exist
                    if (existing == null || (double) info.copperValue() / info.batchCount() > (double) existing.copperValue() / existing.batchCount()) {
                        rebuilt.put(item, info);
                    }
                }
            }

            sellPriceCache = rebuilt;
            lastTradesRef = trades;
            lastTradesSize = trades.size();
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] Shipping Bin trade cache refresh skipped: {}", t.toString());
        }
    }

    private static void ensureShippingReflection() {
        if (shippingReflectionChecked) return;
        shippingReflectionChecked = true;
        try {
            Class<?> modClientCls = Class.forName("tfar.shippingbin.client.ModClient");
            Class<?> tradeMgrCls = Class.forName("tfar.shippingbin.trades.TradeManager");
            Class<?> tradeCls = Class.forName("tfar.shippingbin.trades.Trade");
            Class<?> inputCls = Class.forName("tfar.shippingbin.IngredientAndCount");

            sbGetTradeManagerMethod = modClientCls.getMethod("getTradeManager");
            sbGetTradesMethod = tradeMgrCls.getMethod("getTrades");
            sbTradeInputMethod = tradeCls.getMethod("input");
            sbTradeOutputMethod = tradeCls.getMethod("output");
            sbInputIngredientMethod = inputCls.getMethod("ingredient");
            sbInputCountMethod = inputCls.getMethod("count");
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] Shipping Bin tooltip price reflection unavailable: {}", t.toString());
        }
    }

    private static MutableComponent buildSellPriceComponent(SellPriceInfo info) {
        MutableComponent line = Component.literal("Sell Value: ")
                .withStyle(Style.EMPTY.withColor(COLOR_LABEL).withItalic(false));

        long totalCopper = info.copperValue();
        long platinum = totalCopper / TerrariaCoinHelper.PLATINUM_VALUE;
        long rem = totalCopper % TerrariaCoinHelper.PLATINUM_VALUE;
        long gold = rem / TerrariaCoinHelper.GOLD_VALUE;
        rem %= TerrariaCoinHelper.GOLD_VALUE;
        long silver = rem / TerrariaCoinHelper.SILVER_VALUE;
        long copper = rem % TerrariaCoinHelper.SILVER_VALUE;

        boolean first = true;
        if (platinum > 0L) {
            appendCoinSegment(line, platinum, GLYPH_PLATINUM, COLOR_PLATINUM, !first);
            first = false;
        }
        if (gold > 0L) {
            appendCoinSegment(line, gold, GLYPH_GOLD, COLOR_GOLD, !first);
            first = false;
        }
        if (silver > 0L) {
            appendCoinSegment(line, silver, GLYPH_SILVER, COLOR_SILVER, !first);
            first = false;
        }
        if (copper > 0L || first) {
            appendCoinSegment(line, copper, GLYPH_COPPER, COLOR_COPPER, !first);
        }

        if (info.batchCount() > 1) {
            line.append(Component.literal(" (per " + info.batchCount() + ")")
                    .withStyle(Style.EMPTY.withColor(COLOR_BATCH).withItalic(false)));
        }
        return line;
    }

    private static void appendCoinSegment(MutableComponent line, long count, String glyph, int colorRgb, boolean leadingSpace) {
        if (leadingSpace) {
            line.append(Component.literal(" ").withStyle(Style.EMPTY.withItalic(false)));
        }
        line.append(Component.literal(String.valueOf(count))
                .withStyle(Style.EMPTY.withColor(colorRgb).withItalic(false)));
        line.append(Component.literal(glyph).withStyle(COIN_ICON_STYLE));
    }

    // ------------------------------------------------------------------------
    // 4. Clean Insertion Ordering (Sell Value -> [Ctrl] Hint -> Mod Name Footer)
    // ------------------------------------------------------------------------
    private static void insertSellPriceLine(List<Component> lines, Component sellLine) {
        // Avoid duplicates
        for (Component existing : lines) {
            if (existing.getString().startsWith("Sell Value:")) return;
        }
        int insertIdx = findFooterInsertIndex(lines, true);
        lines.add(insertIdx, sellLine);
    }

    private static void insertCtrlHintLine(List<Component> lines) {
        int insertIdx = findFooterInsertIndex(lines, false);
        MutableComponent hint = Component.literal("Hold ")
                .append(Component.literal("[Ctrl]"))
                .append(Component.literal(": "))
                .append(Component.translatable("hint.item_descriptions.hint"))
                .withStyle(Style.EMPTY.withColor(COLOR_HINT).withItalic(true));
        lines.add(insertIdx, hint);
    }

    private static int findFooterInsertIndex(List<Component> lines, boolean beforeHints) {
        int idx = lines.size();
        for (int i = lines.size() - 1; i >= 1; i--) {
            Component c = lines.get(i);
            String trimmed = c.getString().trim();
            boolean isFooter = isLikelyModNameFooter(c, i == lines.size() - 1)
                    || isAdvancedIdOrNbtLine(c, trimmed)
                    || (beforeHints && (isCtrlHint(c, trimmed) || isKeybindHint(trimmed)));
            if (isFooter) {
                idx = i;
            } else {
                break;
            }
        }
        return idx;
    }

    private static int findModNameFooterIndex(List<Component> lines) {
        int idx = -1;
        for (int i = lines.size() - 1; i >= 1; i--) {
            Component c = lines.get(i);
            String trimmed = c.getString().trim();
            if (isLikelyModNameFooter(c, i == lines.size() - 1) || isAdvancedIdOrNbtLine(c, trimmed)) {
                idx = i;
            } else {
                break;
            }
        }
        return idx;
    }

    private static boolean isLikelyModNameFooter(Component comp, boolean isLastLine) {
        if (!isLastLine) return false;
        Style st = comp.getStyle();
        TextColor col = st.getColor();
        return st.isItalic() && col != null && (col.getValue() == 0x5555FF || col.getValue() == 5592575);
    }

    private static boolean isAdvancedIdOrNbtLine(Component comp, String trimmed) {
        if (containsTranslationKey(comp, "item.components") || containsTranslationKey(comp, "item.nbt_tags")) {
            return true;
        }
        if (trimmed.startsWith("Components:") || trimmed.startsWith("NBT:") || trimmed.startsWith("#")) {
            return true;
        }
        return !trimmed.contains(" ") && trimmed.contains(":") && trimmed.indexOf(':') > 0 && trimmed.indexOf(':') < trimmed.length() - 1;
    }

    private static boolean hasCtrlHintLine(List<Component> lines) {
        for (int i = 1; i < lines.size(); i++) {
            Component c = lines.get(i);
            if (isCtrlHint(c, c.getString().trim())) return true;
        }
        return false;
    }

    private static boolean isCtrlHint(Component comp, String trimmed) {
        if (containsTranslationKey(comp, "hint.item_descriptions.hint")
                || containsTranslationKey(comp, "hint.item_descriptions.hint_inverted")) {
            return true;
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        return (lower.contains("ctrl") && (lower.contains("hold") || lower.contains("show") || lower.contains("press") || lower.contains("more")))
                || lower.contains("show more...");
    }

    private static boolean isKeybindHint(String trimmed) {
        String lower = trimmed.toLowerCase(Locale.ROOT);
        return (lower.startsWith("hold ") || lower.startsWith("press "))
                && (lower.contains("shift") || lower.contains("alt") || lower.contains("ctrl") || lower.contains("["));
    }

    private static boolean isControlDownSafely() {
        try {
            if (!RenderSystem.isOnRenderThread()) return false;
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.getWindow() == null) return false;
            return Screen.hasControlDown();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean containsTranslationKey(Component comp, String targetKey) {
        if (comp == null) return false;
        ComponentContents contents = comp.getContents();
        if (contents instanceof TranslatableContents tc) {
            if (targetKey.equals(tc.getKey())) return true;
            for (Object arg : tc.getArgs()) {
                if (arg instanceof Component c && containsTranslationKey(c, targetKey)) return true;
            }
        }
        for (Component sib : comp.getSiblings()) {
            if (containsTranslationKey(sib, targetKey)) return true;
        }
        return false;
    }

    private static boolean containsTranslationKeyPrefix(Component comp, String prefix) {
        if (comp == null) return false;
        ComponentContents contents = comp.getContents();
        if (contents instanceof TranslatableContents tc) {
            if (tc.getKey().startsWith(prefix)) return true;
            for (Object arg : tc.getArgs()) {
                if (arg instanceof Component c && containsTranslationKeyPrefix(c, prefix)) return true;
            }
        }
        for (Component sib : comp.getSiblings()) {
            if (containsTranslationKeyPrefix(sib, prefix)) return true;
        }
        return false;
    }
}
