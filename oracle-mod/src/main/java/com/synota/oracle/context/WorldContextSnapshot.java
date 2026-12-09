package com.synota.oracle.context;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.List;
import java.util.Map;

/**
 * Immutable server-side snapshot of player state (progression, gear, Curios, status effects, hotbar),
 * looked-at entity or block/BlockEntity, nearby notable entities, compact 3D neighborhood scan,
 * live {@link net.minecraft.world.item.crafting.RecipeManager} entries, and deterministic diagnostics.
 * Safe to pass across threads to background HTTP workers.
 */
public record WorldContextSnapshot(
        PlayerContext player,
        CompanionContext companion,
        MushroomKingdomContext mushroomKingdom,
        TargetEntityContext targetEntity,
        TargetBlockContext targetBlock,
        List<NearbyEntitySummary> nearbyEntities,
        NearbyScanContext nearbyScan,
        List<RecipeLookupHelper.LiveRecipeSummary> liveRecipes,
        ItemLockDiagnosis heldItemLock,
        TargetLockDiagnosis targetLock,
        List<DiagnosticFinding> diagnostics,
        AdminContext adminContext
) {
    public boolean isMushroomKingdom() {
        return mushroomKingdom != null;
    }

    public boolean isAdminAuthorized() {
        return adminContext != null && adminContext.authorized();
    }

    public record OnlinePlayerLocation(
            String username,
            String dimension,
            int x,
            int y,
            int z,
            float health,
            float maxHealth
    ) {}

    public record AdminContext(
            boolean authorized,
            boolean orbitalRailgunAvailable,
            String farLookPos,
            long dayTime,
            boolean raining,
            boolean thundering,
            List<OnlinePlayerLocation> onlinePlayers
    ) {}

    public record ItemLockDiagnosis(
            String hand,
            String itemId,
            String displayName,
            int requiredTier,
            String requiredStage,
            int currentTier,
            String source,
            String howToUnlock
    ) {}

    public record TargetLockDiagnosis(
            String blockId,
            String displayName,
            int requiredTier,
            String requiredStage,
            int currentTier,
            String source,
            String howToUnlock
    ) {}

    public record MushroomKingdomContext(
            String area,
            int starsCollected,
            int totalStars,
            List<String> collectedStars,
            List<String> remainingStars,
            int coins,
            int redCoins,
            boolean chainChompFreed,
            boolean sunCarpetStarSpawned,
            boolean redCoinStarSpawned,
            boolean wingCapUnlocked,
            boolean cannonsUnlocked,
            int activeCourseAct
    ) {}

    public record CompanionContext(
            String location,
            String mode,
            double distanceBlocks,
            boolean muffledInBag,
            boolean recentlyPunched,
            int karma,
            String affinityBand,
            String personalityMode,
            Map<String, String> rememberedFacts
    ) {}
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

    public record StatusEffectSummary(
            String effectId,
            int level,
            int durationSeconds,
            boolean infinite,
            boolean beneficial
    ) {
        public String compactLabel() {
            String dur = infinite ? "inf" : (durationSeconds + "s");
            return effectId + " lv" + level + " (" + dur + ")";
        }
    }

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
            FtbQuestsInspector.QuestProgressSummary nextQuests,
            NbtSanitizer.ItemInspection mainhand,
            NbtSanitizer.ItemInspection offhand,
            Map<String, NbtSanitizer.ItemInspection> armor,
            List<CuriosInspector.EquippedCurio> curios,
            List<StatusEffectSummary> activeEffects,
            List<String> hotbarAndKeyItems
    ) {}

    public record TargetEntityContext(
            String entityId,
            String displayName,
            int x,
            int y,
            int z,
            double distance,
            boolean living,
            float health,
            float maxHealth,
            int armorValue,
            boolean bossLike,
            List<StatusEffectSummary> statusEffects,
            String droppedItemSummary
    ) {}

    public record NearbyEntitySummary(
            String entityId,
            String displayName,
            float health,
            float maxHealth,
            double distance,
            boolean bossLike
    ) {}

    public record TargetBlockContext(
            String blockId,
            String displayName,
            int x,
            int y,
            int z,
            double distance,
            String hitFace,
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

    public String primaryFocusLabel() {
        if (targetEntity != null) {
            return targetEntity.displayName();
        }
        if (targetBlock != null) {
            return targetBlock.displayName();
        }
        return null;
    }

    public JsonObject toJson() {
        JsonObject root = new JsonObject();
        boolean inSm64 = isMushroomKingdom();
        if (inSm64) {
            root.addProperty("world_mode", "mushroom_kingdom");
            root.add("mushroom_kingdom", serializeMushroomKingdom(mushroomKingdom));
            root.add("player", serializePlayerMushroomKingdom(player, mushroomKingdom));
        } else {
            root.add("player", serializePlayer(player));
        }
        if (companion != null) {
            root.add("companion", serializeCompanion(companion));
        }
        if (targetEntity != null) {
            root.add("target_entity", inSm64 ? serializeTargetEntitySm64(targetEntity) : serializeTargetEntity(targetEntity));
        }
        if (targetBlock != null) {
            root.add("target_block", inSm64 ? serializeTargetSm64(targetBlock) : serializeTarget(targetBlock));
        }
        if (nearbyEntities != null && !nearbyEntities.isEmpty()) {
            JsonArray arr = new JsonArray();
            for (NearbyEntitySummary ne : nearbyEntities) {
                JsonObject obj = new JsonObject();
                if (!inSm64) {
                    obj.addProperty("id", ne.entityId());
                }
                obj.addProperty("name", ne.displayName());
                if (ne.maxHealth() > 0.0f) {
                    obj.addProperty("hp", Math.round(ne.health()) + "/" + Math.round(ne.maxHealth()));
                }
                obj.addProperty("distance", Math.round(ne.distance() * 10.0) / 10.0);
                if (ne.bossLike()) {
                    obj.addProperty("boss", true);
                }
                arr.add(obj);
            }
            root.add("nearby_entities", arr);
        }
        if (!inSm64 && nearbyScan != null && (!nearbyScan.blockCounts().isEmpty() || !nearbyScan.notableBlocks().isEmpty())) {
            root.add("nearby_scan", serializeNearby(nearbyScan));
        } else if (inSm64 && nearbyScan != null && !nearbyScan.notableBlocks().isEmpty()) {
            JsonArray landmarks = new JsonArray();
            for (NotableBlockPos nb : nearbyScan.notableBlocks()) {
                landmarks.add(nb.blockId());
            }
            root.add("nearby_landmarks", landmarks);
        }
        if (!inSm64 && liveRecipes != null && !liveRecipes.isEmpty()) {
            JsonArray recArr = new JsonArray();
            for (RecipeLookupHelper.LiveRecipeSummary rec : liveRecipes) {
                JsonObject rObj = new JsonObject();
                rObj.addProperty("id", rec.recipeId());
                rObj.addProperty("type", rec.recipeType());
                rObj.addProperty("output", rec.outputCount() + "x " + rec.outputItemId());
                JsonArray ingArr = new JsonArray();
                for (String ing : rec.ingredients()) {
                    ingArr.add(ing);
                }
                rObj.add("ingredients", ingArr);
                recArr.add(rObj);
            }
            root.add("live_recipes", recArr);
        }
        if (!inSm64 && heldItemLock != null) {
            root.add("held_item_lock", serializeHeldItemLock(heldItemLock));
        }
        if (!inSm64 && targetLock != null) {
            root.add("target_lock", serializeTargetLock(targetLock));
        }
        if (!inSm64 && !diagnostics.isEmpty()) {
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
        if (adminContext != null && adminContext.authorized()) {
            root.add("admin_context", serializeAdminContext(adminContext));
        }
        return root;
    }

    private static JsonObject serializeAdminContext(AdminContext admin) {
        JsonObject obj = new JsonObject();
        obj.addProperty("authorized", true);
        obj.addProperty("orbital_railgun_available", admin.orbitalRailgunAvailable());
        if (admin.farLookPos() != null && !admin.farLookPos().isBlank()) {
            obj.addProperty("look_target_far", admin.farLookPos());
        }
        obj.addProperty("day_time", admin.dayTime());
        obj.addProperty("raining", admin.raining());
        obj.addProperty("thundering", admin.thundering());
        if (admin.onlinePlayers() != null && !admin.onlinePlayers().isEmpty()) {
            JsonArray players = new JsonArray();
            for (OnlinePlayerLocation pl : admin.onlinePlayers()) {
                JsonObject pObj = new JsonObject();
                pObj.addProperty("name", pl.username());
                pObj.addProperty("dimension", pl.dimension());
                pObj.addProperty("pos", pl.x() + ", " + pl.y() + ", " + pl.z());
                pObj.addProperty("hp", Math.round(pl.health()) + "/" + Math.round(pl.maxHealth()));
                players.add(pObj);
            }
            obj.add("online_players", players);
        }
        return obj;
    }

    private static JsonObject serializeHeldItemLock(ItemLockDiagnosis lock) {
        JsonObject obj = new JsonObject();
        obj.addProperty("hand", lock.hand());
        obj.addProperty("item", lock.itemId());
        if (lock.displayName() != null && !lock.displayName().isBlank()) {
            obj.addProperty("display_name", lock.displayName());
        }
        if (lock.requiredTier() > 0) {
            obj.addProperty("required_tier", lock.requiredTier());
        }
        obj.addProperty("stage", lock.requiredStage());
        obj.addProperty("current_tier", lock.currentTier());
        obj.addProperty("how_to_unlock", lock.howToUnlock());
        return obj;
    }

    private static JsonObject serializeTargetLock(TargetLockDiagnosis lock) {
        JsonObject obj = new JsonObject();
        obj.addProperty("block", lock.blockId());
        if (lock.displayName() != null && !lock.displayName().isBlank()) {
            obj.addProperty("display_name", lock.displayName());
        }
        if (lock.requiredTier() > 0) {
            obj.addProperty("required_tier", lock.requiredTier());
        }
        obj.addProperty("stage", lock.requiredStage());
        obj.addProperty("current_tier", lock.currentTier());
        obj.addProperty("how_to_unlock", lock.howToUnlock());
        return obj;
    }

    private static JsonObject serializeMushroomKingdom(MushroomKingdomContext mk) {
        JsonObject obj = new JsonObject();
        obj.addProperty("area", mk.area());
        obj.addProperty("power_stars", mk.starsCollected() + "/" + mk.totalStars());
        obj.addProperty("coins", mk.coins());
        obj.addProperty("red_coins", mk.redCoins() + "/8");
        obj.addProperty("wing_cap_unlocked", mk.wingCapUnlocked());
        obj.addProperty("cannons_unlocked", mk.cannonsUnlocked());
        if (mk.activeCourseAct() > 0) {
            obj.addProperty("active_act", mk.activeCourseAct());
        }
        obj.addProperty("chain_chomp_freed", mk.chainChompFreed());
        obj.addProperty("sun_carpet_star_spawned", mk.sunCarpetStarSpawned());
        obj.addProperty("red_coin_star_spawned", mk.redCoinStarSpawned());
        if (!mk.collectedStars().isEmpty()) {
            JsonArray arr = new JsonArray();
            for (String s : mk.collectedStars()) arr.add(s);
            obj.add("collected_stars", arr);
        }
        if (!mk.remainingStars().isEmpty()) {
            JsonArray arr = new JsonArray();
            for (String s : mk.remainingStars()) arr.add(s);
            obj.add("remaining_stars", arr);
        }
        return obj;
    }

    private static JsonObject serializePlayerMushroomKingdom(PlayerContext p, MushroomKingdomContext mk) {
        JsonObject obj = new JsonObject();
        obj.addProperty("name", p.username());
        obj.addProperty("area", mk.area());
        obj.addProperty("position", p.x() + ", " + p.y() + ", " + p.z());
        obj.addProperty("health", Math.round(p.health()) + "/" + Math.round(p.maxHealth()));
        return obj;
    }

    private static JsonObject serializeTargetEntitySm64(TargetEntityContext e) {
        JsonObject obj = new JsonObject();
        obj.addProperty("name", e.displayName());
        obj.addProperty("distance", Math.round(e.distance() * 10.0) / 10.0);
        if (e.living() && e.maxHealth() > 0.0f) {
            obj.addProperty("hp", Math.round(e.health()) + "/" + Math.round(e.maxHealth()));
            if (e.bossLike()) {
                obj.addProperty("boss", true);
            }
        }
        return obj;
    }

    private static JsonObject serializeTargetSm64(TargetBlockContext t) {
        JsonObject obj = new JsonObject();
        obj.addProperty("landmark", t.displayName());
        obj.addProperty("distance", Math.round(t.distance() * 10.0) / 10.0);
        return obj;
    }

    private static JsonObject serializeCompanion(CompanionContext c) {
        JsonObject obj = new JsonObject();
        obj.addProperty("location", c.location());
        obj.addProperty("mode", c.mode());
        if (c.distanceBlocks() >= 0.0) {
            obj.addProperty("distance_blocks", Math.round(c.distanceBlocks() * 10.0) / 10.0);
        }
        obj.addProperty("muffled_in_bag", c.muffledInBag());
        if (c.muffledInBag()) {
            obj.addProperty("note", "You are inside the player's bag; it is dark and your voice sounds muffled.");
        }
        if (c.recentlyPunched()) {
            obj.addProperty("recently_punched", true);
        }
        obj.addProperty("karma", c.karma());
        obj.addProperty("affinity_band", c.affinityBand());
        obj.addProperty("personality_mode", c.personalityMode());
        if (c.rememberedFacts() != null && !c.rememberedFacts().isEmpty()) {
            JsonObject factsObj = new JsonObject();
            for (Map.Entry<String, String> entry : c.rememberedFacts().entrySet()) {
                factsObj.addProperty(entry.getKey(), entry.getValue());
            }
            obj.add("remembered_facts", factsObj);
        }
        return obj;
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
        if (p.stages().bossChecklist() != null) {
            StageInspector.BossChecklist bc = p.stages().bossChecklist();
            JsonObject bcObj = new JsonObject();
            JsonArray slainArr = new JsonArray();
            for (String s : bc.slainMilestones()) {
                slainArr.add(s);
            }
            bcObj.add("slain", slainArr);
            bcObj.addProperty("next_tier", bc.nextTier());
            bcObj.addProperty("next_tier_name", bc.nextTierName());
            bcObj.addProperty("next_stage", bc.nextStage());
            if (!bc.remainingBosses().isEmpty()) {
                JsonArray remArr = new JsonArray();
                for (String b : bc.remainingBosses()) {
                    remArr.add(b);
                }
                bcObj.add("remaining_bosses", remArr);
            }
            if (bc.missingProof() != null && !bc.missingProof().isBlank()) {
                bcObj.addProperty("missing_proof", bc.missingProof());
            }
            if (bc.trophiesHeld() != null && !bc.trophiesHeld().isBlank()) {
                bcObj.addProperty("trophies_held", bc.trophiesHeld());
            }
            bcObj.addProperty("unlock_requirement", bc.unlockRequirement());
            prog.add("boss_checklist", bcObj);
        }
        if (p.nextQuests() != null) {
            FtbQuestsInspector.QuestProgressSummary nq = p.nextQuests();
            JsonObject nqObj = new JsonObject();
            nqObj.addProperty("chapter", nq.chapterTitle());
            nqObj.addProperty("completed", nq.completedInChapter());
            nqObj.addProperty("total", nq.totalInChapter());
            if (!nq.nextQuests().isEmpty()) {
                JsonArray avail = new JsonArray();
                for (String title : nq.nextQuests()) {
                    avail.add(title);
                }
                nqObj.add("available", avail);
            }
            prog.add("next_quests", nqObj);
        }
        obj.add("progression", prog);

        if (p.mainhand() != null) {
            obj.add("mainhand", serializeItem(p.mainhand()));
        }
        if (p.offhand() != null) {
            obj.add("offhand", serializeItem(p.offhand()));
        }
        if (p.armor() != null && !p.armor().isEmpty()) {
            JsonObject armorObj = new JsonObject();
            for (Map.Entry<String, NbtSanitizer.ItemInspection> entry : p.armor().entrySet()) {
                armorObj.add(entry.getKey(), serializeItem(entry.getValue()));
            }
            obj.add("armor", armorObj);
        }
        if (p.curios() != null && !p.curios().isEmpty()) {
            JsonArray curiosArr = new JsonArray();
            for (CuriosInspector.EquippedCurio c : p.curios()) {
                String label = c.slotType() + ":" + c.itemId();
                if (c.componentSummary() != null && !c.componentSummary().isBlank()) {
                    label = label + " " + c.componentSummary();
                }
                curiosArr.add(label);
            }
            obj.add("curios", curiosArr);
        }
        if (p.activeEffects() != null && !p.activeEffects().isEmpty()) {
            JsonArray effArr = new JsonArray();
            for (StatusEffectSummary eff : p.activeEffects()) {
                effArr.add(eff.compactLabel());
            }
            obj.add("status_effects", effArr);
        }
        if (p.hotbarAndKeyItems() != null && !p.hotbarAndKeyItems().isEmpty()) {
            JsonArray hbArr = new JsonArray();
            for (String item : p.hotbarAndKeyItems()) {
                hbArr.add(item);
            }
            obj.add("hotbar_and_key_items", hbArr);
        }
        return obj;
    }

    private static JsonObject serializeTargetEntity(TargetEntityContext e) {
        JsonObject obj = new JsonObject();
        obj.addProperty("id", e.entityId());
        obj.addProperty("name", e.displayName());
        obj.addProperty("pos", e.x() + ", " + e.y() + ", " + e.z());
        obj.addProperty("distance", Math.round(e.distance() * 10.0) / 10.0);
        if (e.living()) {
            obj.addProperty("hp", Math.round(e.health()) + "/" + Math.round(e.maxHealth()));
            if (e.armorValue() > 0) {
                obj.addProperty("armor", e.armorValue());
            }
            if (e.bossLike()) {
                obj.addProperty("boss", true);
            }
            if (e.statusEffects() != null && !e.statusEffects().isEmpty()) {
                JsonArray effArr = new JsonArray();
                for (StatusEffectSummary eff : e.statusEffects()) {
                    effArr.add(eff.compactLabel());
                }
                obj.add("status_effects", effArr);
            }
        }
        if (e.droppedItemSummary() != null && !e.droppedItemSummary().isBlank()) {
            obj.addProperty("dropped_item", e.droppedItemSummary());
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
        if (t.hitFace() != null && !t.hitFace().isBlank()) {
            obj.addProperty("hit_face", t.hitFace());
        }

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
                if (be.energy().probedSide() != null && !"any".equals(be.energy().probedSide())) {
                    e.addProperty("side", be.energy().probedSide());
                }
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
                if (be.fluidSide() != null && !"any".equals(be.fluidSide())) {
                    beObj.addProperty("fluid_side", be.fluidSide());
                }
            }
            if (be.totalSlots() > 0) {
                JsonObject inv = new JsonObject();
                inv.addProperty("occupied_slots", be.occupiedSlots());
                inv.addProperty("total_slots", be.totalSlots());
                if (be.itemSide() != null && !"any".equals(be.itemSide())) {
                    inv.addProperty("side", be.itemSide());
                }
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
