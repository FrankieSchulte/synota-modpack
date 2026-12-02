package com.synota.oracle.context;

import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Lightweight server-thread lookup against Minecraft's live {@link net.minecraft.world.item.crafting.RecipeManager}
 * (including KubeJS overrides and all loaded mods) for held items and looked-at blocks.
 *
 * <p>Gives the AI exact live 1.21.1 recipes so it never falls back on stale pretraining guesses.
 */
public final class RecipeLookupHelper {
    private static final int MAX_RECIPES_PER_ITEM = 2;
    private static final int MAX_TOTAL_RECIPES = 4;

    private static final Set<String> TRIVIAL_ITEMS = Set.of(
            "minecraft:air",
            "minecraft:stone",
            "minecraft:cobblestone",
            "minecraft:deepslate",
            "minecraft:cobbled_deepslate",
            "minecraft:dirt",
            "minecraft:grass_block",
            "minecraft:sand",
            "minecraft:gravel",
            "minecraft:netherrack",
            "minecraft:end_stone",
            "minecraft:torch",
            "minecraft:stick"
    );

    private RecipeLookupHelper() {}

    public record LiveRecipeSummary(
            String recipeId,
            String recipeType,
            String outputItemId,
            int outputCount,
            List<String> ingredients
    ) {}

    public static List<LiveRecipeSummary> lookupRelevantRecipes(
            ServerLevel level,
            ItemStack mainhand,
            Item targetBlockItem
    ) {
        Set<Item> wantedItems = new LinkedHashSet<>();
        addIfInteresting(wantedItems, mainhand != null && !mainhand.isEmpty() ? mainhand.getItem() : null);
        addIfInteresting(wantedItems, targetBlockItem);
        if (wantedItems.isEmpty()) {
            return List.of();
        }

        RegistryAccess registryAccess = level.registryAccess();
        Map<Item, Integer> foundPerItem = new LinkedHashMap<>();
        List<LiveRecipeSummary> results = new ArrayList<>();

        for (RecipeHolder<?> holder : level.getRecipeManager().getRecipes()) {
            if (results.size() >= MAX_TOTAL_RECIPES) {
                break;
            }
            Recipe<?> recipe = holder.value();
            ItemStack output;
            try {
                output = recipe.getResultItem(registryAccess);
            } catch (Throwable ignored) {
                continue;
            }
            if (output == null || output.isEmpty()) {
                continue;
            }
            Item outItem = output.getItem();
            if (!wantedItems.contains(outItem)) {
                continue;
            }
            int currentCount = foundPerItem.getOrDefault(outItem, 0);
            if (currentCount >= MAX_RECIPES_PER_ITEM) {
                continue;
            }

            List<String> ingredientList = summarizeIngredients(recipe);
            if (ingredientList.isEmpty()) {
                // Skip non-standard / fluid-only custom recipes that don't populate getIngredients()
                continue;
            }

            ResourceLocation typeKey = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
            ResourceLocation outKey = BuiltInRegistries.ITEM.getKey(outItem);
            results.add(new LiveRecipeSummary(
                    holder.id().toString(),
                    typeKey != null ? typeKey.toString() : "unknown",
                    outKey != null ? outKey.toString() : "unknown",
                    output.getCount(),
                    ingredientList
            ));
            foundPerItem.put(outItem, currentCount + 1);
        }

        return List.copyOf(results);
    }

    private static void addIfInteresting(Set<Item> set, Item item) {
        if (item == null || item == Items.AIR) {
            return;
        }
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
        String id = key != null ? key.toString() : "";
        if (!id.isEmpty() && !TRIVIAL_ITEMS.contains(id)) {
            set.add(item);
        }
    }

    private static List<String> summarizeIngredients(Recipe<?> recipe) {
        NonNullList<Ingredient> rawIngredients;
        try {
            rawIngredients = recipe.getIngredients();
        } catch (Throwable ignored) {
            return List.of();
        }
        if (rawIngredients == null || rawIngredients.isEmpty()) {
            return List.of();
        }

        Map<String, Integer> aggregated = new LinkedHashMap<>();
        for (Ingredient ing : rawIngredients) {
            if (ing == null || ing.isEmpty()) {
                continue;
            }
            ItemStack[] matching = ing.getItems();
            if (matching == null || matching.length == 0) {
                continue;
            }
            ResourceLocation firstKey = BuiltInRegistries.ITEM.getKey(matching[0].getItem());
            String label = firstKey != null ? firstKey.toString() : matching[0].getHoverName().getString();
            if (matching.length > 1) {
                label = label + " (or " + (matching.length - 1) + " alt)";
            }
            aggregated.merge(label, 1, Integer::sum);
        }

        List<String> out = new ArrayList<>(aggregated.size());
        for (Map.Entry<String, Integer> entry : aggregated.entrySet()) {
            out.add(entry.getValue() + "x " + entry.getKey());
        }
        return List.copyOf(out);
    }
}
