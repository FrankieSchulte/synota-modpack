package com.synota.oracle.context;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.minecraft.core.Direction;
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
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Extracts sanitized, size-capped Forge capability summaries (FE energy, fluid tanks, inventory stacks)
 * with sided {@link Direction} fallback (null -> hitFace -> cardinal faces) and filtered NBT snapshots
 * from BlockEntities and ItemStacks without leaking huge or sensitive payloads.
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

        ResourceLocation beKey = ForgeRegistries.BLOCK_ENTITY_TYPES.getKey(be.getType());
        String beType = beKey != null ? beKey.toString() : be.getClass().getSimpleName();

        // 1. Forge Energy capability with sided fallback (null -> hitFace -> all 6 sides)
        EnergySummary energySummary = null;
        SidedCapResult<IEnergyStorage> energyCap = probeCapability(be, ForgeCapabilities.ENERGY, hitFace);
        if (energyCap != null) {
            IEnergyStorage storage = energyCap.capability();
            // If unsided returned 0 capacity, also check hitFace/other sides (common for Thermal/Mekanism/Ender IO!)
            if (storage.getMaxEnergyStored() <= 0 && energyCap.side() == null) {
                SidedCapResult<IEnergyStorage> sided = probeSidedOnly(be, ForgeCapabilities.ENERGY, hitFace);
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

        // 2. Forge Fluid Handler capability with sided fallback
        List<FluidTankSummary> tanks = new ArrayList<>();
        String fluidSide = null;
        SidedCapResult<IFluidHandler> fluidCap = probeCapability(be, ForgeCapabilities.FLUID_HANDLER, hitFace);
        if (fluidCap != null) {
            IFluidHandler handler = fluidCap.capability();
            if (handler.getTanks() <= 0 && fluidCap.side() == null) {
                SidedCapResult<IFluidHandler> sided = probeSidedOnly(be, ForgeCapabilities.FLUID_HANDLER, hitFace);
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
                    ResourceLocation flKey = ForgeRegistries.FLUIDS.getKey(stack.getFluid());
                    fluidId = flKey != null ? flKey.toString() : "unknown";
                    amount = stack.getAmount();
                }
                tanks.add(new FluidTankSummary(i, fluidId, amount, capacity));
            }
        }

        // 3. Forge Item Handler capability with sided fallback (compact aggregated stack counts)
        List<ItemSlotSummary> items = new ArrayList<>();
        String itemSide = null;
        int totalSlots = 0;
        int occupiedSlots = 0;
        SidedCapResult<IItemHandler> itemCap = probeCapability(be, ForgeCapabilities.ITEM_HANDLER, hitFace);
        if (itemCap != null) {
            IItemHandler handler = itemCap.capability();
            if (handler.getSlots() <= 0 && itemCap.side() == null) {
                SidedCapResult<IItemHandler> sided = probeSidedOnly(be, ForgeCapabilities.ITEM_HANDLER, hitFace);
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
        }

        // 4. Sanitized & capped raw NBT (captures mod-specific fields like Tinkers structure/fuel, Botania mana, Ars source, Mekanism InfusionTanks)
        JsonObject nbtJson = new JsonObject();
        boolean truncated = false;
        try {
            CompoundTag rawTag = be.saveWithoutMetadata();
            boolean skipRawItems = totalSlots > 0;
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

    private static <T> SidedCapResult<T> probeCapability(BlockEntity be, Capability<T> cap, Direction hitFace) {
        T unsided = tryGetCapability(be, cap, null);
        if (unsided != null) {
            return new SidedCapResult<>(unsided, null);
        }
        return probeSidedOnly(be, cap, hitFace);
    }

    private static <T> SidedCapResult<T> probeSidedOnly(BlockEntity be, Capability<T> cap, Direction hitFace) {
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

    private static <T> T tryGetCapability(BlockEntity be, Capability<T> cap, Direction side) {
        try {
            return be.getCapability(cap, side).resolve().orElse(null);
        } catch (Throwable ignored) {
            return null;
        }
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
