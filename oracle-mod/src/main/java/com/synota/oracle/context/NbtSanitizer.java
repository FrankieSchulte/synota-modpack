package com.synota.oracle.context;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Extracts sanitized, size-capped Forge capability summaries (FE energy, fluid tanks, inventory stacks)
 * and filtered NBT snapshots from BlockEntities and ItemStacks without leaking huge or sensitive payloads.
 */
public final class NbtSanitizer {
    private static final int MAX_DEPTH = 4;
    private static final int MAX_LIST_ELEMENTS = 10;
    private static final int MAX_COMPOUND_KEYS = 24;
    private static final int MAX_STRING_LEN = 120;

    private static final Set<String> SKIPPED_KEYS = Set.of(
            "x", "y", "z", "id", "keepPacked",
            "ForgeCaps", "SkullOwner", "RecipesUsed",
            "Owner", "OwnerUUID", "owner", "owner_uuid", "UUID", "uuid",
            "LootTable", "LootTableSeed", "CustomName",
            "Attributes", "AttributeModifiers"
    );

    private NbtSanitizer() {}

    public record EnergySummary(int stored, int capacity, boolean canReceive, boolean canExtract) {}

    public record FluidTankSummary(int tankIndex, String fluidId, int amountMb, int capacityMb) {}

    public record ItemSlotSummary(String itemId, int count) {}

    public record BlockEntityInspection(
            String blockEntityType,
            EnergySummary energy,
            List<FluidTankSummary> fluidTanks,
            List<ItemSlotSummary> inventorySummary,
            int totalSlots,
            int occupiedSlots,
            JsonObject sanitizedNbt,
            boolean nbtTruncated
    ) {}

    public record ItemInspection(
            String itemId,
            String displayName,
            int count,
            int damage,
            int maxDamage,
            List<String> enchantments,
            JsonObject sanitizedNbt
    ) {}

    public static BlockEntityInspection inspectBlockEntity(BlockEntity be, int maxNbtChars) {
        if (be == null) {
            return null;
        }

        ResourceLocation beKey = ForgeRegistries.BLOCK_ENTITY_TYPES.getKey(be.getType());
        String beType = beKey != null ? beKey.toString() : be.getClass().getSimpleName();

        // 1. Forge Energy capability (mod-agnostic FE/RF inspection)
        final EnergySummary[] energyHolder = new EnergySummary[1];
        try {
            be.getCapability(ForgeCapabilities.ENERGY).ifPresent(storage ->
                    energyHolder[0] = new EnergySummary(
                            storage.getEnergyStored(),
                            storage.getMaxEnergyStored(),
                            storage.canReceive(),
                            storage.canExtract()
                    )
            );
        } catch (Throwable ignored) {
            // Some modded BlockEntities throw if queried without a side; fail gracefully
        }

        // 2. Forge Fluid Handler capability (mod-agnostic fluid tanks)
        List<FluidTankSummary> tanks = new ArrayList<>();
        try {
            be.getCapability(ForgeCapabilities.FLUID_HANDLER).ifPresent(handler -> {
                int count = Math.min(handler.getTanks(), 8);
                for (int i = 0; i < count; i++) {
                    FluidStack stack = handler.getFluidInTank(i);
                    int capacity = handler.getTankCapacity(i);
                    String fluidId = "minecraft:empty";
                    int amount = 0;
                    if (!stack.isEmpty()) {
                        ResourceLocation flKey = ForgeRegistries.FLUIDS.getKey(stack.getFluid());
                        fluidId = flKey != null ? flKey.toString() : "unknown";
                        amount = stack.getAmount();
                    }
                    tanks.add(new FluidTankSummary(i, fluidId, amount, capacity));
                }
            });
        } catch (Throwable ignored) {
        }

        // 3. Forge Item Handler capability (compact aggregated stack counts)
        List<ItemSlotSummary> items = new ArrayList<>();
        final int[] slotCounts = new int[]{0, 0}; // [totalSlots, occupiedSlots]
        try {
            be.getCapability(ForgeCapabilities.ITEM_HANDLER).ifPresent(handler -> {
                int slots = handler.getSlots();
                slotCounts[0] = slots;
                Map<String, Integer> counts = new LinkedHashMap<>();
                int inspectCap = Math.min(slots, 108);
                for (int i = 0; i < inspectCap; i++) {
                    ItemStack st = handler.getStackInSlot(i);
                    if (!st.isEmpty()) {
                        slotCounts[1]++;
                        ResourceLocation itemKey = ForgeRegistries.ITEMS.getKey(st.getItem());
                        String id = itemKey != null ? itemKey.toString() : "unknown";
                        counts.merge(id, st.getCount(), Integer::sum);
                    }
                }
                int added = 0;
                for (Map.Entry<String, Integer> entry : counts.entrySet()) {
                    if (added++ >= 16) {
                        break;
                    }
                    items.add(new ItemSlotSummary(entry.getKey(), entry.getValue()));
                }
            });
        } catch (Throwable ignored) {
        }

        // 4. Sanitized & capped raw NBT (captures mod-specific fields like Tinkers structure/fuel, Botania mana, Ars source, furnace BurnTime)
        JsonObject nbtJson = new JsonObject();
        boolean truncated = false;
        try {
            CompoundTag rawTag = be.saveWithoutMetadata();
            boolean skipRawItems = slotCounts[0] > 0;
            SanitizeBudget budget = new SanitizeBudget(Math.max(200, maxNbtChars));
            JsonElement converted = sanitizeCompound(rawTag, 0, skipRawItems, budget);
            if (converted instanceof JsonObject obj) {
                nbtJson = obj;
            }
            truncated = budget.truncated;
        } catch (Throwable ignored) {
        }

        return new BlockEntityInspection(
                beType,
                energyHolder[0],
                List.copyOf(tanks),
                List.copyOf(items),
                slotCounts[0],
                slotCounts[1],
                nbtJson,
                truncated
        );
    }

    public static ItemInspection inspectItem(ItemStack stack, int maxNbtChars) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        ResourceLocation itemKey = ForgeRegistries.ITEMS.getKey(stack.getItem());
        String itemId = itemKey != null ? itemKey.toString() : "unknown";
        String displayName = stack.getHoverName().getString();

        List<String> enchants = new ArrayList<>();
        Map<Enchantment, Integer> enchMap = EnchantmentHelper.getEnchantments(stack);
        for (Map.Entry<Enchantment, Integer> entry : enchMap.entrySet()) {
            ResourceLocation enchKey = ForgeRegistries.ENCHANTMENTS.getKey(entry.getKey());
            String enchId = enchKey != null ? enchKey.toString() : "unknown";
            enchants.add(enchId + ":" + entry.getValue());
        }

        JsonObject nbtJson = new JsonObject();
        CompoundTag tag = stack.getTag();
        if (tag != null && !tag.isEmpty()) {
            SanitizeBudget budget = new SanitizeBudget(Math.max(150, Math.min(maxNbtChars, 600)));
            JsonElement converted = sanitizeCompound(tag, 0, false, budget);
            if (converted instanceof JsonObject obj) {
                nbtJson = obj;
            }
        }

        return new ItemInspection(
                itemId,
                displayName,
                stack.getCount(),
                stack.isDamageableItem() ? stack.getDamageValue() : 0,
                stack.isDamageableItem() ? stack.getMaxDamage() : 0,
                List.copyOf(enchants),
                nbtJson
        );
    }

    private static final class SanitizeBudget {
        int remaining;
        boolean truncated;

        SanitizeBudget(int maxChars) {
            this.remaining = maxChars;
        }

        boolean consume(int chars) {
            if (remaining <= 0) {
                truncated = true;
                return false;
            }
            remaining -= chars;
            if (remaining < 0) {
                truncated = true;
                return false;
            }
            return true;
        }
    }

    private static JsonObject sanitizeCompound(CompoundTag compound, int depth, boolean skipInventoryLists, SanitizeBudget budget) {
        JsonObject out = new JsonObject();
        if (depth > MAX_DEPTH || !budget.consume(2)) {
            budget.truncated = true;
            return out;
        }

        int keysAdded = 0;
        for (String key : compound.getAllKeys()) {
            if (keysAdded >= MAX_COMPOUND_KEYS) {
                budget.truncated = true;
                break;
            }
            if (shouldSkipKey(key, skipInventoryLists)) {
                continue;
            }
            Tag child = compound.get(key);
            if (child == null) {
                continue;
            }
            if (!budget.consume(key.length() + 4)) {
                break;
            }
            JsonElement sanitized = sanitizeTag(child, depth + 1, budget);
            if (sanitized != null) {
                out.add(key, sanitized);
                keysAdded++;
            }
        }
        return out;
    }

    private static JsonElement sanitizeTag(Tag tag, int depth, SanitizeBudget budget) {
        if (tag instanceof NumericTag num) {
            Number number = num.getAsNumber();
            String s = String.valueOf(number);
            if (!budget.consume(s.length() + 1)) {
                return null;
            }
            return new JsonPrimitive(number);
        }
        if (tag instanceof StringTag str) {
            String val = str.getAsString();
            if (val.length() > MAX_STRING_LEN) {
                val = val.substring(0, MAX_STRING_LEN) + "...";
                budget.truncated = true;
            }
            if (!budget.consume(val.length() + 3)) {
                return null;
            }
            return new JsonPrimitive(val);
        }
        if (tag instanceof CompoundTag compound) {
            if (depth >= MAX_DEPTH) {
                budget.truncated = true;
                return new JsonPrimitive("{...}");
            }
            return sanitizeCompound(compound, depth, false, budget);
        }
        if (tag instanceof ListTag list) {
            if (depth >= MAX_DEPTH) {
                budget.truncated = true;
                return new JsonPrimitive("[list:" + list.size() + "]");
            }
            JsonArray arr = new JsonArray();
            int cap = Math.min(list.size(), MAX_LIST_ELEMENTS);
            for (int i = 0; i < cap; i++) {
                JsonElement elem = sanitizeTag(list.get(i), depth + 1, budget);
                if (elem == null) {
                    break;
                }
                arr.add(elem);
            }
            if (list.size() > cap) {
                arr.add("... +" + (list.size() - cap) + " more");
                budget.truncated = true;
            }
            return arr;
        }
        if (tag instanceof ByteArrayTag ba) {
            String summary = "[bytes:" + ba.size() + "]";
            return budget.consume(summary.length()) ? new JsonPrimitive(summary) : null;
        }
        if (tag instanceof IntArrayTag ia) {
            if (ia.size() <= 6) {
                JsonArray arr = new JsonArray();
                for (int v : ia.getAsIntArray()) {
                    arr.add(v);
                }
                return budget.consume(ia.size() * 4) ? arr : null;
            }
            String summary = "[ints:" + ia.size() + "]";
            return budget.consume(summary.length()) ? new JsonPrimitive(summary) : null;
        }
        if (tag instanceof LongArrayTag la) {
            String summary = "[longs:" + la.size() + "]";
            return budget.consume(summary.length()) ? new JsonPrimitive(summary) : null;
        }
        return null;
    }

    private static boolean shouldSkipKey(String key, boolean skipInventoryLists) {
        if (SKIPPED_KEYS.contains(key)) {
            return true;
        }
        String lower = key.toLowerCase(Locale.ROOT);
        if (lower.contains("uuid") || lower.contains("token") || lower.contains("secret") || lower.contains("password")) {
            return true;
        }
        if (skipInventoryLists && (key.equals("Items") || key.equals("Inventory") || key.equals("inventory") || key.equals("items"))) {
            return true;
        }
        return false;
    }
}
