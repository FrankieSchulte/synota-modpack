package com.synota.oracle.context;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Extracts sanitized, size-capped NeoForge 1.21.1 capability summaries (FE energy, fluid tanks, inventory stacks)
 * with sided {@link Direction} fallback (null -> hitFace -> cardinal faces), BlockEntity NBT snapshots,
 * and ItemStack 1.21.1 Data Component / enchantment summaries without leaking huge or sensitive payloads.
 */
public final class NbtSanitizer {
    private static final int MAX_DEPTH = 4;
    private static final int MAX_LIST_ELEMENTS = 10;
    private static final int MAX_COMPOUND_KEYS = 24;
    private static final int MAX_STRING_LEN = 120;

    private static final Set<String> SKIPPED_KEYS = Set.of(
            "x", "y", "z", "id", "keepPacked",
            "ForgeCaps", "neoforge:attachments", "SkullOwner", "RecipesUsed",
            "Owner", "OwnerUUID", "owner", "owner_uuid", "UUID", "uuid",
            "LootTable", "LootTableSeed", "CustomName",
            "Attributes", "AttributeModifiers"
    );

    private static final Set<String> SKIPPED_COMPONENT_IDS = Set.of(
            "minecraft:damage",
            "minecraft:max_damage",
            "minecraft:repair_cost",
            "minecraft:enchantments",
            "minecraft:stored_enchantments",
            "minecraft:custom_data",
            "minecraft:custom_name",
            "minecraft:item_name",
            "minecraft:lore",
            "minecraft:attribute_modifiers",
            "minecraft:hide_additional_tooltip",
            "minecraft:hide_tooltip",
            "minecraft:unbreakable",
            "minecraft:rarity"
    );

    private NbtSanitizer() {}

    public record EnergySummary(int stored, int capacity, boolean canReceive, boolean canExtract, String probedSide) {}

    public record FluidTankSummary(int tankIndex, String fluidId, int amountMb, int capacityMb) {}

    public record ItemSlotSummary(String itemId, int count) {}

    public record BlockEntityInspection(
            String blockEntityType,
            EnergySummary energy,
            List<FluidTankSummary> fluidTanks,
            String fluidSide,
            List<ItemSlotSummary> inventorySummary,
            String itemSide,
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

    private record SidedCapResult<T>(T capability, Direction side) {
        String sideLabel() {
            return side == null ? "any" : side.getName();
        }
    }

    public static BlockEntityInspection inspectBlockEntity(BlockEntity be, int maxNbtChars) {
        return inspectBlockEntity(be, null, maxNbtChars);
    }

    public static BlockEntityInspection inspectBlockEntity(BlockEntity be, Direction hitFace, int maxNbtChars) {
        if (be == null) {
            return null;
        }

        ResourceLocation beKey = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType());
        String beType = beKey != null ? beKey.toString() : be.getClass().getSimpleName();

        // 1. NeoForge Energy capability with sided fallback (null -> hitFace -> all 6 sides)
        EnergySummary energySummary = null;
        SidedCapResult<IEnergyStorage> energyCap = probeCapability(be, Capabilities.EnergyStorage.BLOCK, hitFace);
        if (energyCap != null) {
            IEnergyStorage storage = energyCap.capability();
            // If unsided returned 0 capacity, also check hitFace/other sides (common for Oritech/Mekanism/Ender IO/MI!)
            if (storage.getMaxEnergyStored() <= 0 && energyCap.side() == null) {
                SidedCapResult<IEnergyStorage> sided = probeSidedOnly(be, Capabilities.EnergyStorage.BLOCK, hitFace);
                if (sided != null && sided.capability().getMaxEnergyStored() > 0) {
                    energyCap = sided;
                    storage = sided.capability();
                }
            }
            energySummary = new EnergySummary(
                    storage.getEnergyStored(),
                    storage.getMaxEnergyStored(),
                    storage.canReceive(),
                    storage.canExtract(),
                    energyCap.sideLabel()
            );
        }

        // 2. NeoForge Fluid Handler capability with sided fallback
        List<FluidTankSummary> tanks = new ArrayList<>();
        String fluidSide = null;
        SidedCapResult<IFluidHandler> fluidCap = probeCapability(be, Capabilities.FluidHandler.BLOCK, hitFace);
        if (fluidCap != null) {
            IFluidHandler handler = fluidCap.capability();
            if (handler.getTanks() <= 0 && fluidCap.side() == null) {
                SidedCapResult<IFluidHandler> sided = probeSidedOnly(be, Capabilities.FluidHandler.BLOCK, hitFace);
                if (sided != null && sided.capability().getTanks() > 0) {
                    fluidCap = sided;
                    handler = sided.capability();
                }
            }
            fluidSide = fluidCap.sideLabel();
            int count = Math.min(handler.getTanks(), 8);
            for (int i = 0; i < count; i++) {
                FluidStack stack = handler.getFluidInTank(i);
                int capacity = handler.getTankCapacity(i);
                String fluidId = "minecraft:empty";
                int amount = 0;
                if (!stack.isEmpty()) {
                    ResourceLocation flKey = BuiltInRegistries.FLUID.getKey(stack.getFluid());
                    fluidId = flKey != null ? flKey.toString() : "unknown";
                    amount = stack.getAmount();
                }
                tanks.add(new FluidTankSummary(i, fluidId, amount, capacity));
            }
        }

        // 3. NeoForge Item Handler capability with sided fallback (compact aggregated stack counts)
        List<ItemSlotSummary> items = new ArrayList<>();
        String itemSide = null;
        int totalSlots = 0;
        int occupiedSlots = 0;
        SidedCapResult<IItemHandler> itemCap = probeCapability(be, Capabilities.ItemHandler.BLOCK, hitFace);
        if (itemCap != null) {
            IItemHandler handler = itemCap.capability();
            if (handler.getSlots() <= 0 && itemCap.side() == null) {
                SidedCapResult<IItemHandler> sided = probeSidedOnly(be, Capabilities.ItemHandler.BLOCK, hitFace);
                if (sided != null && sided.capability().getSlots() > 0) {
                    itemCap = sided;
                    handler = sided.capability();
                }
            }
            itemSide = itemCap.sideLabel();
            totalSlots = handler.getSlots();
            Map<String, Integer> counts = new LinkedHashMap<>();
            int inspectCap = Math.min(totalSlots, 108);
            for (int i = 0; i < inspectCap; i++) {
                ItemStack st = handler.getStackInSlot(i);
                if (!st.isEmpty()) {
                    occupiedSlots++;
                    ResourceLocation itemKey = BuiltInRegistries.ITEM.getKey(st.getItem());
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
        }

        // 4. Sanitized & capped raw NBT (captures mod-specific fields like Productive Metalworks/Oritech/MI/Ars/Mekanism)
        JsonObject nbtJson = new JsonObject();
        boolean truncated = false;
        try {
            Level level = be.getLevel();
            if (level != null) {
                CompoundTag rawTag = be.saveWithoutMetadata(level.registryAccess());
                boolean skipRawItems = totalSlots > 0;
                SanitizeBudget budget = new SanitizeBudget(Math.max(200, maxNbtChars));
                JsonElement converted = sanitizeCompound(rawTag, 0, skipRawItems, budget);
                if (converted instanceof JsonObject obj) {
                    nbtJson = obj;
                }
                truncated = budget.truncated;
            }
        } catch (Throwable ignored) {
        }

        return new BlockEntityInspection(
                beType,
                energySummary,
                List.copyOf(tanks),
                fluidSide,
                List.copyOf(items),
                itemSide,
                totalSlots,
                occupiedSlots,
                nbtJson,
                truncated
        );
    }

    private static <T> SidedCapResult<T> probeCapability(BlockEntity be, BlockCapability<T, Direction> cap, Direction hitFace) {
        T unsided = tryGetCapability(be, cap, null);
        if (unsided != null) {
            return new SidedCapResult<>(unsided, null);
        }
        return probeSidedOnly(be, cap, hitFace);
    }

    private static <T> SidedCapResult<T> probeSidedOnly(BlockEntity be, BlockCapability<T, Direction> cap, Direction hitFace) {
        if (hitFace != null) {
            T onHit = tryGetCapability(be, cap, hitFace);
            if (onHit != null) {
                return new SidedCapResult<>(onHit, hitFace);
            }
        }
        for (Direction dir : Direction.values()) {
            if (dir == hitFace) {
                continue;
            }
            T onDir = tryGetCapability(be, cap, dir);
            if (onDir != null) {
                return new SidedCapResult<>(onDir, dir);
            }
        }
        return null;
    }

    private static <T> T tryGetCapability(BlockEntity be, BlockCapability<T, Direction> cap, Direction side) {
        try {
            Level level = be.getLevel();
            if (level == null) {
                return null;
            }
            return level.getCapability(cap, be.getBlockPos(), be.getBlockState(), be, side);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static ItemInspection inspectItem(ItemStack stack, int maxNbtChars) {
        return inspectItem(stack, null, maxNbtChars);
    }

    public static ItemInspection inspectItem(ItemStack stack, HolderLookup.Provider registries, int maxNbtChars) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        ResourceLocation itemKey = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String itemId = itemKey != null ? itemKey.toString() : "unknown";
        String displayName = stack.getHoverName().getString();

        // 1.21.1 Data-Driven Enchantments (regular + stored enchantments on books)
        List<String> enchants = new ArrayList<>();
        ItemEnchantments itemEnch = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (itemEnch.isEmpty()) {
            itemEnch = stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
        }
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : itemEnch.entrySet()) {
            String enchId = entry.getKey().unwrapKey()
                    .map(k -> k.location().toString())
                    .orElse(entry.getKey().getRegisteredName());
            enchants.add(enchId + ":" + entry.getIntValue());
        }

        // 1.21.1 ItemStack Data Components (CUSTOM_DATA + non-default modded/vanilla components)
        JsonObject componentsJson = new JsonObject();
        SanitizeBudget budget = new SanitizeBudget(Math.max(150, Math.min(maxNbtChars, 600)));

        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        if (!customData.isEmpty()) {
            JsonElement converted = sanitizeCompound(customData.copyTag(), 0, false, budget);
            if (converted instanceof JsonObject obj) {
                for (Map.Entry<String, JsonElement> e : obj.entrySet()) {
                    componentsJson.add(e.getKey(), e.getValue());
                }
            }
        }

        DynamicOps<Tag> nbtOps = registries != null
                ? RegistryOps.create(NbtOps.INSTANCE, registries)
                : NbtOps.INSTANCE;

        int compsAdded = componentsJson.size();
        for (Map.Entry<DataComponentType<?>, Optional<?>> patchEntry : stack.getComponentsPatch().entrySet()) {
            if (compsAdded >= MAX_COMPOUND_KEYS || budget.remaining <= 8) {
                break;
            }
            Optional<?> optVal = patchEntry.getValue();
            if (optVal.isEmpty()) {
                continue;
            }
            DataComponentType<?> compType = patchEntry.getKey();
            ResourceLocation compKey = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(compType);
            if (compKey == null) {
                continue;
            }
            String compId = compKey.toString();
            if (SKIPPED_COMPONENT_IDS.contains(compId)) {
                continue;
            }
            Tag encoded = encodeDataComponent(compType, optVal.get(), nbtOps);
            if (encoded == null) {
                continue;
            }
            if (!budget.consume(compId.length() + 4)) {
                break;
            }
            JsonElement sanitized = sanitizeTag(encoded, 1, budget);
            if (sanitized != null) {
                componentsJson.add(compId, sanitized);
                compsAdded++;
            }
        }

        return new ItemInspection(
                itemId,
                displayName,
                stack.getCount(),
                stack.isDamageableItem() ? stack.getDamageValue() : 0,
                stack.isDamageableItem() ? stack.getMaxDamage() : 0,
                List.copyOf(enchants),
                componentsJson
        );
    }

    @SuppressWarnings("unchecked")
    private static <T> Tag encodeDataComponent(DataComponentType<T> type, Object rawValue, DynamicOps<Tag> ops) {
        try {
            Codec<T> codec = type.codec();
            if (codec == null) {
                return null;
            }
            return codec.encodeStart(ops, (T) rawValue).result().orElse(null);
        } catch (Throwable ignored) {
            return null;
        }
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
