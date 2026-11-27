package com.synota.oracle.context;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.List;
import java.util.Map;

/**
 * Immutable server-side snapshot of player state, looked-at block/BlockEntity,
 * compact 3D neighborhood scan, and deterministic diagnostics.
 * Safe to pass across threads to background HTTP workers.
 */
public record WorldContextSnapshot(
        PlayerContext player,
        TargetBlockContext targetBlock,
        NearbyScanContext nearbyScan,
        List<DiagnosticFinding> diagnostics
) {
    public enum Severity {
        ERROR,
        WARN,
        INFO
    }

    public record DiagnosticFinding(
            Severity severity,
            String category,
            String message,
            String suggestion
    ) {}

    public record PlayerContext(
            String username,
            String gamemode,
            String dimension,
            String biome,
            int x,
            int y,
            int z,
            float health,
            float maxHealth,
            int foodLevel,
            StageInspector.StageProfile stages,
            NbtSanitizer.ItemInspection mainhand,
            NbtSanitizer.ItemInspection offhand
    ) {}

    public record TargetBlockContext(
            String blockId,
            String displayName,
            int x,
            int y,
            int z,
            double distance,
            Map<String, String> blockStateProperties,
            NbtSanitizer.BlockEntityInspection blockEntity
    ) {}

    public record NotableBlockPos(
            String blockId,
            int dx,
            int dy,
            int dz,
            String stateSummary
    ) {}

    public record NearbyScanContext(
            int centerX,
            int centerY,
            int centerZ,
            int radiusHorizontal,
            int radiusVertical,
            Map<String, Integer> blockCounts,
            List<NotableBlockPos> notableBlocks
    ) {}

    public JsonObject toJson() {
        JsonObject root = new JsonObject();
        root.add("player", serializePlayer(player));
        if (targetBlock != null) {
            root.add("target_block", serializeTarget(targetBlock));
        }
        if (nearbyScan != null && (!nearbyScan.blockCounts().isEmpty() || !nearbyScan.notableBlocks().isEmpty())) {
            root.add("nearby_scan", serializeNearby(nearbyScan));
        }
        if (!diagnostics.isEmpty()) {
            JsonArray diagArr = new JsonArray();
            for (DiagnosticFinding finding : diagnostics) {
                JsonObject obj = new JsonObject();
                obj.addProperty("severity", finding.severity().name());
                obj.addProperty("category", finding.category());
                obj.addProperty("message", finding.message());
                if (finding.suggestion() != null && !finding.suggestion().isBlank()) {
                    obj.addProperty("suggestion", finding.suggestion());
                }
                diagArr.add(obj);
            }
            root.add("diagnostics", diagArr);
        }
        return root;
    }

    private static JsonObject serializePlayer(PlayerContext p) {
        JsonObject obj = new JsonObject();
        obj.addProperty("username", p.username());
        obj.addProperty("gamemode", p.gamemode());
        obj.addProperty("dimension", p.dimension());
        obj.addProperty("biome", p.biome());
        obj.addProperty("pos", p.x() + ", " + p.y() + ", " + p.z());
        obj.addProperty("health", Math.round(p.health()) + "/" + Math.round(p.maxHealth()));
        obj.addProperty("food", p.foodLevel());

        JsonObject prog = new JsonObject();
        prog.addProperty("party_tier", p.stages().partyTier());
        prog.addProperty("party_tier_name", p.stages().partyTierName());
        prog.addProperty("tech_tier", p.stages().techTier());
        prog.addProperty("magic_tier", p.stages().magicTier());
        if (!p.stages().unlockedStages().isEmpty()) {
            JsonArray arr = new JsonArray();
            for (String st : p.stages().unlockedStages()) {
                arr.add(st);
            }
            prog.add("stages", arr);
        }
        obj.add("progression", prog);

        if (p.mainhand() != null) {
            obj.add("mainhand", serializeItem(p.mainhand()));
        }
        if (p.offhand() != null) {
            obj.add("offhand", serializeItem(p.offhand()));
        }
        return obj;
    }

    private static JsonObject serializeItem(NbtSanitizer.ItemInspection item) {
        JsonObject obj = new JsonObject();
        obj.addProperty("id", item.itemId());
        obj.addProperty("name", item.displayName());
        obj.addProperty("count", item.count());
        if (item.maxDamage() > 0) {
            obj.addProperty("durability", (item.maxDamage() - item.damage()) + "/" + item.maxDamage());
        }
        if (!item.enchantments().isEmpty()) {
            JsonArray arr = new JsonArray();
            for (String e : item.enchantments()) {
                arr.add(e);
            }
            obj.add("enchantments", arr);
        }
        if (item.sanitizedNbt() != null && item.sanitizedNbt().size() > 0) {
            obj.add("nbt", item.sanitizedNbt());
        }
        return obj;
    }

    private static JsonObject serializeTarget(TargetBlockContext t) {
        JsonObject obj = new JsonObject();
        obj.addProperty("id", t.blockId());
        obj.addProperty("name", t.displayName());
        obj.addProperty("pos", t.x() + ", " + t.y() + ", " + t.z());
        obj.addProperty("distance", Math.round(t.distance() * 10.0) / 10.0);

        if (!t.blockStateProperties().isEmpty()) {
            JsonObject props = new JsonObject();
            for (Map.Entry<String, String> entry : t.blockStateProperties().entrySet()) {
                props.addProperty(entry.getKey(), entry.getValue());
            }
            obj.add("blockstate", props);
        }

        if (t.blockEntity() != null) {
            NbtSanitizer.BlockEntityInspection be = t.blockEntity();
            JsonObject beObj = new JsonObject();
            beObj.addProperty("type", be.blockEntityType());

            if (be.energy() != null) {
                JsonObject e = new JsonObject();
                e.addProperty("stored_fe", be.energy().stored());
                e.addProperty("capacity_fe", be.energy().capacity());
                beObj.add("energy", e);
            }
            if (!be.fluidTanks().isEmpty()) {
                JsonArray tanks = new JsonArray();
                for (NbtSanitizer.FluidTankSummary tank : be.fluidTanks()) {
                    JsonObject tk = new JsonObject();
                    tk.addProperty("tank", tank.tankIndex());
                    tk.addProperty("fluid", tank.fluidId());
                    tk.addProperty("amount_mb", tank.amountMb());
                    tk.addProperty("capacity_mb", tank.capacityMb());
                    tanks.add(tk);
                }
                beObj.add("fluid_tanks", tanks);
            }
            if (be.totalSlots() > 0) {
                JsonObject inv = new JsonObject();
                inv.addProperty("occupied_slots", be.occupiedSlots());
                inv.addProperty("total_slots", be.totalSlots());
                if (!be.inventorySummary().isEmpty()) {
                    JsonArray items = new JsonArray();
                    for (NbtSanitizer.ItemSlotSummary slot : be.inventorySummary()) {
                        items.add(slot.itemId() + " x" + slot.count());
                    }
                    inv.add("contents", items);
                }
                beObj.add("inventory", inv);
            }
            if (be.sanitizedNbt() != null && be.sanitizedNbt().size() > 0) {
                beObj.add("nbt", be.sanitizedNbt());
                if (be.nbtTruncated()) {
                    beObj.addProperty("nbt_truncated", true);
                }
            }
            obj.add("block_entity", beObj);
        }
        return obj;
    }

    private static JsonObject serializeNearby(NearbyScanContext scan) {
        JsonObject obj = new JsonObject();
        obj.addProperty("center", scan.centerX() + ", " + scan.centerY() + ", " + scan.centerZ());
        obj.addProperty("box", (scan.radiusHorizontal() * 2 + 1) + "x" + (scan.radiusVertical() * 2 + 1) + "x" + (scan.radiusHorizontal() * 2 + 1));

        if (!scan.blockCounts().isEmpty()) {
            JsonObject counts = new JsonObject();
            for (Map.Entry<String, Integer> entry : scan.blockCounts().entrySet()) {
                counts.addProperty(entry.getKey(), entry.getValue());
            }
            obj.add("counts", counts);
        }
        if (!scan.notableBlocks().isEmpty()) {
            JsonArray arr = new JsonArray();
            for (NotableBlockPos nb : scan.notableBlocks()) {
                StringBuilder desc = new StringBuilder();
                desc.append(nb.blockId())
                        .append(" @(")
                        .append(nb.dx()).append(',').append(nb.dy()).append(',').append(nb.dz())
                        .append(')');
                if (nb.stateSummary() != null && !nb.stateSummary().isBlank()) {
                    desc.append(' ').append(nb.stateSummary());
                }
                arr.add(desc.toString());
            }
            obj.add("notable_blocks", arr);
        }
        return obj;
    }
}
