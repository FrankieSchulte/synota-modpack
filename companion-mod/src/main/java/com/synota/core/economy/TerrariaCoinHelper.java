package com.synota.core.economy;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Canonical 4-tier Terraria 100:1 coin system mapped onto Lightman's Currency items:
 * 100 Copper (coin_copper) = 1 Silver (coin_iron)
 * 100 Silver (coin_iron)   = 1 Gold (coin_gold)
 * 100 Gold (coin_gold)     = 1 Platinum (coin_emerald)
 */
public final class TerrariaCoinHelper {
    public static final String COPPER_ID = "lightmanscurrency:coin_copper";
    public static final String SILVER_ID = "lightmanscurrency:coin_iron";
    public static final String GOLD_ID = "lightmanscurrency:coin_gold";
    public static final String PLATINUM_ID = "lightmanscurrency:coin_emerald";

    public static final long COPPER_VALUE = 1L;
    public static final long SILVER_VALUE = 100L;
    public static final long GOLD_VALUE = 10_000L;
    public static final long PLATINUM_VALUE = 1_000_000L;

    public static final ResourceLocation COPPER_RL = ResourceLocation.fromNamespaceAndPath("lightmanscurrency", "coin_copper");
    public static final ResourceLocation SILVER_RL = ResourceLocation.fromNamespaceAndPath("lightmanscurrency", "coin_iron");
    public static final ResourceLocation GOLD_RL = ResourceLocation.fromNamespaceAndPath("lightmanscurrency", "coin_gold");
    public static final ResourceLocation PLATINUM_RL = ResourceLocation.fromNamespaceAndPath("lightmanscurrency", "coin_emerald");

    private static final Map<String, Long> ALL_COIN_VALUES = Map.ofEntries(
            Map.entry(COPPER_ID, COPPER_VALUE),
            Map.entry(SILVER_ID, SILVER_VALUE),
            Map.entry(GOLD_ID, GOLD_VALUE),
            Map.entry(PLATINUM_ID, PLATINUM_VALUE),
            // Coin piles (9 coins) and coin blocks (4 piles = 36 coins) from MasterCoinList.json
            Map.entry("lightmanscurrency:coinpile_copper", 9L * COPPER_VALUE),
            Map.entry("lightmanscurrency:coinblock_copper", 36L * COPPER_VALUE),
            Map.entry("lightmanscurrency:coinpile_iron", 9L * SILVER_VALUE),
            Map.entry("lightmanscurrency:coinblock_iron", 36L * SILVER_VALUE),
            Map.entry("lightmanscurrency:coinpile_gold", 9L * GOLD_VALUE),
            Map.entry("lightmanscurrency:coinblock_gold", 36L * GOLD_VALUE),
            Map.entry("lightmanscurrency:coinpile_emerald", 9L * PLATINUM_VALUE),
            Map.entry("lightmanscurrency:coinblock_emerald", 36L * PLATINUM_VALUE),
            // Defensive support if creative-only high tiers ever appear
            Map.entry("lightmanscurrency:coin_diamond", 100_000_000L),
            Map.entry("lightmanscurrency:coin_netherite", 10_000_000_000L)
    );

    private TerrariaCoinHelper() {}

    public static boolean isLightmansWallet(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return id != null
                && "lightmanscurrency".equals(id.getNamespace())
                && id.getPath().startsWith("wallet");
    }

    public static boolean isCoreTerrariaCoin(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null || !"lightmanscurrency".equals(id.getNamespace())) return false;
        String path = id.getPath();
        return "coin_copper".equals(path)
                || "coin_iron".equals(path)
                || "coin_gold".equals(path)
                || "coin_emerald".equals(path);
    }

    public static long getUnitCopperValue(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0L;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null) return 0L;
        return ALL_COIN_VALUES.getOrDefault(id.toString(), 0L);
    }

    public static long getStackCopperValue(ItemStack stack) {
        long unit = getUnitCopperValue(stack);
        if (unit <= 0L) return 0L;
        return unit * (long) stack.getCount();
    }

    public static boolean isCoinOrCoinBlock(ItemStack stack) {
        return getUnitCopperValue(stack) > 0L;
    }

    /**
     * Converts a copper total into canonical max-64 stacks of Platinum, Gold, Silver, and Copper coins.
     */
    public static List<ItemStack> toTerrariaCoinStacks(long totalCopper) {
        List<ItemStack> result = new ArrayList<>();
        if (totalCopper <= 0L) return result;

        long rem = totalCopper;
        long platinum = rem / PLATINUM_VALUE;
        rem %= PLATINUM_VALUE;
        long gold = rem / GOLD_VALUE;
        rem %= GOLD_VALUE;
        long silver = rem / SILVER_VALUE;
        long copper = rem % SILVER_VALUE;

        appendStacks(result, PLATINUM_RL, platinum);
        appendStacks(result, GOLD_RL, gold);
        appendStacks(result, SILVER_RL, silver);
        appendStacks(result, COPPER_RL, copper);
        return result;
    }

    private static void appendStacks(List<ItemStack> target, ResourceLocation itemId, long count) {
        if (count <= 0L) return;
        Item item = ForgeRegistries.ITEMS.getValue(itemId);
        if (item == null) return;
        int maxStack = Math.max(1, item.getMaxStackSize(new ItemStack(item)));
        long remaining = count;
        while (remaining > 0L) {
            int chunk = (int) Math.min(remaining, maxStack);
            target.add(new ItemStack(item, chunk));
            remaining -= chunk;
        }
    }

    public static String formatTerrariaCoins(long totalCopper) {
        if (totalCopper <= 0L) return "0c";
        long platinum = totalCopper / PLATINUM_VALUE;
        long rem = totalCopper % PLATINUM_VALUE;
        long gold = rem / GOLD_VALUE;
        rem %= GOLD_VALUE;
        long silver = rem / SILVER_VALUE;
        long copper = rem % SILVER_VALUE;

        StringBuilder sb = new StringBuilder();
        if (platinum > 0L) sb.append(platinum).append("p ");
        if (gold > 0L) sb.append(gold).append("g ");
        if (silver > 0L) sb.append(silver).append("s ");
        if (copper > 0L || sb.isEmpty()) sb.append(copper).append("c");
        return sb.toString().trim();
    }
}
