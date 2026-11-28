package com.synota.mario64.dimension;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.block.ExclamationBlock;
import com.synota.mario64.block.WarpPipeBlock;
import com.synota.mario64.client.sm64.Sm64LevelObjects;
import com.synota.mario64.entity.BlueCoinSwitchEntity;
import com.synota.mario64.entity.BlueFishEntity;
import com.synota.mario64.entity.BobOmbBuddyEntity;
import com.synota.mario64.entity.BobOmbEntity;
import com.synota.mario64.entity.BowlingBallEntity;
import com.synota.mario64.entity.CapSwitchEntity;
import com.synota.mario64.entity.ChainChompEntity;
import com.synota.mario64.entity.ChainChompGateEntity;
import com.synota.mario64.entity.CheckerboardPlatformEntity;
import com.synota.mario64.entity.CoinEntity;
import com.synota.mario64.entity.GoombaEntity;
import com.synota.mario64.entity.KingBobOmbEntity;
import com.synota.mario64.entity.KoopaFlagEntity;
import com.synota.mario64.entity.KoopaQuickEntity;
import com.synota.mario64.entity.LaunchCannonEntity;
import com.synota.mario64.entity.PowerStarEntity;
import com.synota.mario64.entity.SeesawPlatformEntity;
import com.synota.mario64.entity.SkyCoinRingEntity;
import com.synota.mario64.entity.Sm64DoorEntity;
import com.synota.mario64.entity.ToadEntity;
import com.synota.mario64.entity.WaterBombEntity;
import com.synota.mario64.entity.WoodenPostEntity;
import com.synota.mario64.registry.ModBlocks;
import com.synota.mario64.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Automatically places the invisible walkable terrain-proxy .nbt templates & interactive SM64
 * landmarks (Return Pipes, Liquid Bob-omb Painting, '!' Blocks) for the 1:1 1996 Peach's Castle
 * Courtyard, Grand Lobby, and Bob-omb Battlefield on first dimension load (idempotent via Sm64SavedData)
 * and spawns/resets all course entities at their exact 1996 SM64 coordinates!
 */
public final class Sm64StructurePlacer {
    private static final ResourceLocation LAYOUT_JSON =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "structures/layout.json");

    // Fallback world origins matching compile_sm64_decomp.py
    private static final Map<String, BlockPos> DEFAULT_ORIGINS = Map.of(
            "courtyard", new BlockPos(-75, 62, -74),
            "lobby", new BlockPos(-68, 69, 243),
            "bobomb_battlefield", new BlockPos(-75, 75, 575),
            "totwc", new BlockPos(437, 4, -75)
    );

    private Sm64StructurePlacer() {}

    /** Ensures the dimension border & Courtyard entry stage are ready (lazy on-demand for all other stages!). */
    public static void ensurePlaced(ServerLevel level) {
        ensureStagePlaced(level, Sm64StageRegistry.COURTYARD);
    }

    /**
     * Lazy on-demand per-stage placement! Scales cleanly to 30+ SM64 stages by only placing a stage's
     * invisible proxy .nbt template and spawning its entities when a player first visits that stage.
     */
    public static void ensureStagePlaced(ServerLevel level, Sm64StageRegistry.StageDef stage) {
        if (!Sm64Dimension.isMushroomKingdom(level) || stage == null) {
            return;
        }
        configureWorldBorder(level);
        Sm64SavedData data = Sm64SavedData.get(level);
        if (data.getSchemaVersion() < Sm64SavedData.CURRENT_SCHEMA_VERSION) {
            if (data.isStructuresPlaced() && data.getSchemaVersion() < 2) {
                Mario64Mod.LOGGER.info("[mario64_dimension] Auto-migrating v1 blocky Mushroom Kingdom world -> 1:1 1996 SM64!");
                clearLegacyV1Regions(level);
            }
            data.clearPlacedStages();
            data.setStructuresPlaced(true);
            data.setSchemaVersion(Sm64SavedData.CURRENT_SCHEMA_VERSION);
        }
        if (data.isStagePlaced(stage.id())) {
            return;
        }
        placeSingleStructure(level, stage.nbtTemplate());
        if ("courtyard".equals(stage.id()) || "bob".equals(stage.id())) {
            clearLegacyProps(level);
        }
        spawnStageEntities(level, stage);
        data.markStagePlaced(stage.id());
        Mario64Mod.LOGGER.info("[mario64_dimension] Lazily placed 1:1 stage '{}' ({})", stage.id(), stage.displayName());
    }

    public static void forceRebuildStructures(ServerLevel level) {
        configureWorldBorder(level);
        clearLegacyV1Regions(level);
        Sm64SavedData data = Sm64SavedData.get(level);
        data.clearPlacedStages();
        data.setStructuresPlaced(true);
        data.setSchemaVersion(Sm64SavedData.CURRENT_SCHEMA_VERSION);
        for (Sm64StageRegistry.StageDef stage : Sm64StageRegistry.allStages()) {
            placeSingleStructure(level, stage.nbtTemplate());
        }
        clearLegacyProps(level);
        for (Sm64StageRegistry.StageDef stage : Sm64StageRegistry.allStages()) {
            spawnStageEntities(level, stage);
            data.markStagePlaced(stage.id());
        }
    }

    public static void resetStage(ServerLevel level, Sm64StageRegistry.StageDef stage) {
        if (stage == null) {
            return;
        }
        switch (stage.id()) {
            case "bob" -> resetCourse(level);
            case "totwc" -> resetTotwcCourse(level);
            case "courtyard" -> {
                spawnCourtyardEntities(level);
                spawnStageDoors(level, stage);
            }
            case "lobby" -> {
                spawnLobbyEntities(level);
                spawnStageDoors(level, stage);
            }
            default -> spawnStageEntities(level, stage);
        }
    }

    private static void spawnStageEntities(ServerLevel level, Sm64StageRegistry.StageDef stage) {
        switch (stage.id()) {
            case "courtyard" -> {
                spawnCourtyardEntities(level);
                spawnStageDoors(level, stage);
            }
            case "lobby" -> {
                spawnLobbyEntities(level);
                spawnStageDoors(level, stage);
            }
            case "bob" -> resetCourse(level);
            case "totwc" -> resetTotwcCourse(level);
            default -> {}
        }
    }

    /** Removes any legacy bootleg WarpPipeBlocks & blocky oak-log stakes from pre-v5 worlds! */
    private static void clearLegacyProps(ServerLevel level) {
        BlockState air = Blocks.AIR.defaultBlockState();
        // Clear old blocky oak-log Chain Chomp stake
        BlockPos stake = Sm64Dimension.CHAIN_CHOMP_STAKE_BASE;
        for (int dy = 0; dy <= 4; dy++) {
            BlockPos bp = stake.above(dy);
            Block b = level.getBlockState(bp).getBlock();
            if (b == Blocks.STRIPPED_OAK_LOG || b == Blocks.OAK_SLAB) {
                level.setBlock(bp, air, Block.UPDATE_CLIENTS);
            }
        }
        // Clear old bootleg WarpPipeBlocks near Courtyard spawn (-12, 82, 42) and BoB spawn (-60, 80, 709)
        BlockPos[] oldPipeCenters = new BlockPos[]{
                new BlockPos(-12, 82, 42),
                new BlockPos(-60, 80, 709)
        };
        for (BlockPos c : oldPipeCenters) {
            for (int dx = -4; dx <= 4; dx++) {
                for (int dy = -3; dy <= 4; dy++) {
                    for (int dz = -4; dz <= 4; dz++) {
                        BlockPos bp = c.offset(dx, dy, dz);
                        if (level.getBlockState(bp).getBlock() instanceof WarpPipeBlock) {
                            level.setBlock(bp, air, Block.UPDATE_CLIENTS);
                        }
                    }
                }
            }
        }
    }

    private static void clearLegacyV1Regions(ServerLevel level) {
        clearBoxToAir(level, -44, 54, -44, 44, 112, 44);
        clearBoxToAir(level, -26, 60, 212, 26, 94, 268);
        clearBoxToAir(level, -46, 56, 552, 46, 116, 652);
    }

    private static void clearBoxToAir(ServerLevel level, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = minY; y <= maxY; y++) {
                    mpos.set(x, y, z);
                    if (!level.getBlockState(mpos).isAir()) {
                        level.setBlock(mpos, air, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    private static void configureWorldBorder(ServerLevel level) {
        WorldBorder border = level.getWorldBorder();
        border.setCenter(512.0, 512.0);
        border.setSize(6000.0);
    }

    private static void placeSingleStructure(ServerLevel level, String templateName) {
        Map<String, BlockPos> origins = loadLayoutOrigins(level);
        BlockPos origin = origins.getOrDefault(templateName, DEFAULT_ORIGINS.get(templateName));
        if (origin == null) {
            Mario64Mod.LOGGER.error("[mario64_dimension] No layout origin found for template '{}'", templateName);
            return;
        }
        StructurePlaceSettings settings = new StructurePlaceSettings().setIgnoreEntities(true);
        ResourceLocation templateId = ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, templateName);
        Optional<StructureTemplate> opt = level.getStructureManager().get(templateId);
        if (opt.isEmpty()) {
            Mario64Mod.LOGGER.error("[mario64_dimension] Missing structure template: {}", templateId);
            return;
        }
        StructureTemplate template = opt.get();
        Vec3i size = template.getSize();
        preloadChunks(level, origin, size);
        template.placeInWorld(level, origin, origin, settings, level.random, Block.UPDATE_CLIENTS);
        Mario64Mod.LOGGER.info("[mario64_dimension] Placed 1:1 proxy template '{}' ({}x{}x{}) at {}",
                templateId, size.getX(), size.getY(), size.getZ(), origin);
    }

    private static Map<String, BlockPos> loadLayoutOrigins(ServerLevel level) {
        Map<String, BlockPos> result = new LinkedHashMap<>();
        try {
            Optional<Resource> res = level.getServer().getResourceManager().getResource(LAYOUT_JSON);
            if (res.isPresent()) {
                try (InputStreamReader reader = new InputStreamReader(res.get().open(), StandardCharsets.UTF_8)) {
                    JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                    for (Map.Entry<String, JsonElement> e : root.entrySet()) {
                        JsonObject obj = e.getValue().getAsJsonObject();
                        JsonArray arr = obj.getAsJsonArray("origin");
                        if (arr != null && arr.size() == 3) {
                            result.put(e.getKey(), new BlockPos(arr.get(0).getAsInt(), arr.get(1).getAsInt(), arr.get(2).getAsInt()));
                        }
                    }
                }
            }
        } catch (Exception ex) {
            Mario64Mod.LOGGER.warn("[mario64_dimension] Could not read layout.json, using defaults: {}", ex.getMessage());
        }
        if (result.isEmpty()) {
            result.putAll(DEFAULT_ORIGINS);
        }
        return result;
    }

    private static void preloadChunks(ServerLevel level, BlockPos origin, Vec3i size) {
        int minCx = origin.getX() >> 4;
        int maxCx = (origin.getX() + size.getX()) >> 4;
        int minCz = origin.getZ() >> 4;
        int maxCz = (origin.getZ() + size.getZ()) >> 4;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                level.getChunk(cx, cz);
            }
        }
    }

    public static void spawnCourtyardEntities(ServerLevel level) {
        preloadChunks(level, new BlockPos(-76, 62, -76), new Vec3i(152, 88, 140));
        AABB courtyardBox = new AABB(-85, 55, -85, 85, 165, 85);
        discardSm64EntitiesIn(level, courtyardBox);

        // Star #6: Secret of the Castle Moat (shimmering cleanly beneath the castle moat water!)
        spawnPowerStar(level, Sm64Stars.COURTYARD_MOAT_SECRET, Sm64Dimension.MOAT_SECRET_STAR_POS);

        // Authentic 1996 SM64 Underwater Schooling Blue Fish swimming inside Peach's Castle moat!
        for (Vec3 schoolCenter : Sm64Dimension.MOAT_FISH_SCHOOLS) {
            for (int i = 0; i < 5; i++) {
                BlueFishEntity fish = ModEntities.BLUE_FISH.get().create(level);
                if (fish != null) {
                    double ox = (level.random.nextDouble() - 0.5) * 4.0;
                    double oy = (level.random.nextDouble() - 0.5) * 1.4;
                    double oz = (level.random.nextDouble() - 0.5) * 4.0;
                    fish.setHomeAnchor(schoolCenter);
                    fish.moveTo(schoolCenter.x + ox, Math.min(78.1, schoolCenter.y + oy), schoolCenter.z + oz,
                            level.random.nextFloat() * 360.0f, 0.0f);
                    level.addFreshEntity(fish);
                }
            }
        }
    }

    /** Spawns all 3 exact 1996 Peach's Castle Grand Lobby Toads (including Toad #2 Secret Star NPC!). */
    public static void spawnLobbyEntities(ServerLevel level) {
        preloadChunks(level, new BlockPos(-72, 68, 240), new Vec3i(130, 50, 90));
        AABB lobbyBox = new AABB(-85, 55, 225, 85, 165, 360);
        discardSm64EntitiesIn(level, lobbyBox);
        for (int i = 0; i < Sm64Dimension.LOBBY_TOAD_SPOTS.length; i++) {
            ToadEntity toad = ModEntities.TOAD.get().create(level);
            if (toad != null) {
                Vec3 pos = Sm64Dimension.LOBBY_TOAD_SPOTS[i];
                float yaw = Sm64Dimension.LOBBY_TOAD_YAWS[i % Sm64Dimension.LOBBY_TOAD_YAWS.length];
                toad.setToadIndex(i);
                toad.moveTo(pos.x, pos.y, pos.z, yaw, 0.0f);
                level.addFreshEntity(toad);
            }
        }
    }

    /** Spawns authentic 1996 SM64 Castle Doors & Star Doors for a single stage from level_objects.json! */
    public static void spawnStageDoors(ServerLevel level, Sm64StageRegistry.StageDef stage) {
        if ("courtyard".equals(stage.id())) {
            preloadChunks(level, new BlockPos(-76, 62, -76), new Vec3i(152, 88, 140));
            discardDoorsIn(level, new AABB(-85, 55, -85, 85, 165, 85));
        } else if ("lobby".equals(stage.id())) {
            preloadChunks(level, new BlockPos(-72, 68, 240), new Vec3i(130, 50, 90));
            discardDoorsIn(level, new AABB(-85, 55, 225, 85, 165, 360));
        }
        Sm64LevelObjects.ZoneObjects objs = Sm64LevelObjects.getForStage(stage);
        int spawned = 0;
        for (Sm64LevelObjects.DoorSpot d : objs.doors()) {
            Sm64DoorEntity door = ModEntities.SM64_DOOR.get().create(level);
            if (door != null) {
                Vec3 wp = d.worldPos(stage);
                door.configure(d.model(), d.yaw(), d.stars(), d.doubleDoor(), d.warpTo());
                door.moveTo(wp.x, wp.y, wp.z, d.yaw(), 0.0f);
                level.addFreshEntity(door);
                spawned++;
            }
        }
        Mario64Mod.LOGGER.info("[mario64_dimension] Spawned {} authentic 1996 SM64 doors for {}", spawned, stage.displayName());
    }

    /** Spawns Tower of the Wing Cap (totwc): Giant Red Cap Switch, Red '!' Box, 47 sky yellow coins & 8 Red Coins! */
    public static void resetTotwcCourse(ServerLevel level) {
        Sm64SavedData data = Sm64SavedData.get(level);
        data.resetCourseProgress("totwc");
        preloadChunks(level, new BlockPos(437, 4, -75), new Vec3i(150, 97, 150));
        AABB totwcBox = new AABB(430, 0, -85, 595, 130, 85);
        discardSm64EntitiesIn(level, totwcBox);

        BlockPos redBoxPos = new BlockPos(512, 64, -5);
        BlockState st = level.getBlockState(redBoxPos);
        if (st.getBlock() == ModBlocks.EXCLAMATION_BLOCK.get()) {
            level.setBlockAndUpdate(redBoxPos, st.setValue(ExclamationBlock.ACTIVE, true));
        }

        // Giant Red Wing Cap '!' Switch atop the central stone tower!
        CapSwitchEntity capSwitch = ModEntities.CAP_SWITCH.get().create(level);
        if (capSwitch != null) {
            Vec3 cp = Sm64Dimension.TOTWC_CAP_SWITCH_POS;
            capSwitch.setSwitchColor(CapSwitchEntity.COLOR_RED);
            capSwitch.moveTo(cp.x, cp.y, cp.z, 0.0f, 0.0f);
            level.addFreshEntity(capSwitch);
        }

        Sm64LevelObjects.ZoneObjects objs = Sm64LevelObjects.getForStage(Sm64StageRegistry.TOTWC);
        Vec3 o = Sm64StageRegistry.TOTWC.origin();
        for (Vec3 rel : objs.coins()) {
            spawnYellowCoin(level, o.add(rel));
        }
        List<Vec3> reds = objs.redCoins();
        for (int i = 0; i < reds.size(); i++) {
            CoinEntity red = ModEntities.RED_COIN.get().create(level);
            if (red != null) {
                Vec3 rp = o.add(reds.get(i));
                red.setRedCoinIndex(i);
                red.moveTo(rp.x, rp.y, rp.z, 0.0f, 0.0f);
                level.addFreshEntity(red);
            }
        }
    }

    public static void resetCourse(ServerLevel level) {
        Sm64SavedData data = Sm64SavedData.get(level);
        data.resetCourseProgress();
        clearLegacyProps(level);

        // Reactivate all 3 exact 1996 '!' Exclamation Blocks across Bob-omb Battlefield!
        BlockPos[] exBlocks = new BlockPos[]{
                new BlockPos(34, 112, 667),   // Red Wing Cap ! Box on Floating Sky Island
                new BlockPos(4, 83, 709),     // Yellow ! Box in starting meadow
                new BlockPos(-61, 92, 630)    // Yellow ! Box on upper ridge
        };
        for (BlockPos bp : exBlocks) {
            BlockState st = level.getBlockState(bp);
            if (st.getBlock() == ModBlocks.EXCLAMATION_BLOCK.get()) {
                level.setBlockAndUpdate(bp, st.setValue(ExclamationBlock.ACTIVE, true));
            }
        }

        spawnBobombCourseEntities(level);
    }

    public static void spawnBobombCourseEntities(ServerLevel level) {
        preloadChunks(level, new BlockPos(-78, 70, 570), new Vec3i(156, 65, 160));
        AABB bbBox = new AABB(-92, 60, 560, 92, 155, 740);
        discardSm64EntitiesIn(level, bbBox);

        Vec3 o = Sm64Dimension.ORIGIN_BOBOMB;
        int activeAct = Sm64SavedData.get(level).getActiveCourseAct("bob");

        // 1. Authentic 1996 Act-Specific Spawning:
        //    Act 1 -> King Bob-omb atop Summit Arena (1636, 4345, -5567)!
        //    Act 2 -> Koopa the Quick at base + Summit Finish Flag (no King Bob-omb blocking the flag!)
        if (activeAct == 1) {
            KingBobOmbEntity king = ModEntities.KING_BOB_OMB.get().create(level);
            if (king != null) {
                Vec3 c = Sm64Dimension.SUMMIT_ARENA_CENTER;
                king.moveTo(c.x, c.y, c.z, 180.0f, 0.0f);
                level.addFreshEntity(king);
            }
        } else if (activeAct == 2) {
            KoopaQuickEntity koopa = ModEntities.KOOPA_QUICK.get().create(level);
            if (koopa != null) {
                Vec3 ks = Sm64Dimension.KOOPA_START_POS;
                koopa.moveTo(ks.x, ks.y, ks.z, -135.0f, 0.0f);
                level.addFreshEntity(koopa);
            }
            KoopaFlagEntity flag = ModEntities.KOOPA_FLAG.get().create(level);
            if (flag != null) {
                Vec3 kf = Sm64Dimension.KOOPA_FLAG_POS;
                flag.moveTo(kf.x, kf.y, kf.z, 0.0f, 0.0f);
                level.addFreshEntity(flag);
            }
        }

        // 2. Chain Chomp tethered to its authentic 3D wooden post (260, 735, 1920), plus Iron Cage Gate & Star #6 behind it!
        ChainChompEntity chomp = ModEntities.CHAIN_CHOMP.get().create(level);
        if (chomp != null) {
            chomp.setAnchorPos(Sm64Dimension.CHAIN_CHOMP_STAKE_BASE);
            Vec3 chompStart = Sm64Dimension.fromSm64(o, 760, 810, 1920);
            chomp.moveTo(chompStart.x, chompStart.y, chompStart.z, 90.0f, 0.0f);
            level.addFreshEntity(chomp);
        }
        ChainChompGateEntity gate = ModEntities.CHAIN_CHOMP_GATE.get().create(level);
        if (gate != null) {
            Vec3 gp = Sm64Dimension.CHAIN_CHOMP_GATE_POS;
            gate.setGateYaw(Sm64Dimension.CHAIN_CHOMP_GATE_YAW);
            gate.moveTo(gp.x, gp.y, gp.z, Sm64Dimension.CHAIN_CHOMP_GATE_YAW, 0.0f);
            level.addFreshEntity(gate);
        }
        // Star #6 sits visibly behind the Iron Cage Gate from the start (authentic 1996 SM64!)
        spawnPowerStar(level, Sm64Stars.CHAIN_CHOMP_FREED, Sm64Dimension.CHAIN_CHOMP_STAR_POS);

        // 2b. Course 1 Moving Platforms: Alternating Checkerboard Elevators (1612, 300, 4611) & Tilting Seesaw (-2303, 717, 1024)!
        double cbZOff = 145.0 / Sm64Dimension.SM64_SCALE;
        Vec3 cbBase = Sm64Dimension.CHECKERBOARD_GROUP_POS;
        for (int slot = 0; slot <= 1; slot++) {
            CheckerboardPlatformEntity plat = ModEntities.CHECKERBOARD_PLATFORM.get().create(level);
            if (plat != null) {
                double pz = cbBase.z + (slot == 0 ? -cbZOff : cbZOff);
                plat.configure(cbBase.y, slot);
                plat.moveTo(cbBase.x, cbBase.y, pz, 0.0f, 0.0f);
                level.addFreshEntity(plat);
            }
        }
        SeesawPlatformEntity seesaw = ModEntities.SEESAW_PLATFORM.get().create(level);
        if (seesaw != null) {
            Vec3 sp = Sm64Dimension.SEESAW_PLATFORM_POS;
            seesaw.setPlatformYaw(Sm64Dimension.SEESAW_PLATFORM_YAW);
            seesaw.moveTo(sp.x, sp.y, sp.z, Sm64Dimension.SEESAW_PLATFORM_YAW, 0.0f);
            level.addFreshEntity(seesaw);
        }

        // 3. Interactive Launch Cannons (sealed with 3D Hatch Lids until talking to Pink Cannon Buddy DIALOG_004!)
        spawnCannon(level, Sm64Dimension.LAUNCH_CANNON_POS, 178.0f, -38.0f);        // Meadow hill cannon -> Sky Island!
        spawnCannon(level, Sm64Dimension.LAUNCH_CANNON_START_POS, -145.0f, -32.0f); // Starting meadow cannon!
        spawnCannon(level, Sm64Dimension.LAUNCH_CANNON_ISLAND_POS, 155.0f, -24.0f); // Floating Sky Island cannon!

        // 3b. Blue Coin Switch (5x5 = 25 coins!)
        BlueCoinSwitchEntity bcs = ModEntities.BLUE_COIN_SWITCH.get().create(level);
        if (bcs != null) {
            Vec3 bp = Sm64Dimension.BLUE_COIN_SWITCH_POS;
            bcs.moveTo(bp.x, bp.y, bp.z, 0.0f, 0.0f);
            level.addFreshEntity(bcs);
        }

        // 4. Floating Sky Island Power Star (#3)!
        spawnPowerStar(level, Sm64Stars.FLOATING_SKY_ISLAND, Sm64Dimension.SKY_ISLAND_STAR_POS);

        // 5. All 8 EXACT 1996 Red Coins from bob/areas/1/macro.inc.c!
        Sm64LevelObjects.ZoneObjects bobObjs = Sm64LevelObjects.getForStage(Sm64StageRegistry.BOB);
        List<Vec3> jsonReds = bobObjs.redCoins();
        if (!jsonReds.isEmpty()) {
            for (int i = 0; i < jsonReds.size(); i++) {
                CoinEntity red = ModEntities.RED_COIN.get().create(level);
                if (red != null) {
                    Vec3 rp = o.add(jsonReds.get(i));
                    red.setRedCoinIndex(i);
                    red.moveTo(rp.x, rp.y, rp.z, 0.0f, 0.0f);
                    level.addFreshEntity(red);
                }
            }
        } else {
            for (int i = 0; i < Sm64Dimension.BOBOMB_RED_COINS.length; i++) {
                Vec3 rp = Sm64Dimension.BOBOMB_RED_COINS[i];
                CoinEntity red = ModEntities.RED_COIN.get().create(level);
                if (red != null) {
                    red.setRedCoinIndex(i);
                    red.moveTo(rp.x, rp.y, rp.z, 0.0f, 0.0f);
                    level.addFreshEntity(red);
                }
            }
        }

        // 6. All 28 exact 1996 macro.inc.c Yellow Coins (3x5 lines, 1x8 ring, 5 singles — 146+ total course coins!)
        for (Vec3 relCoin : bobObjs.coins()) {
            spawnYellowCoin(level, o.add(relCoin));
        }

        // 6b. All 4 exact 1996 5-Coin Spin-Around Wooden Posts (4 x 5 = 20 coins!)
        for (Vec3 relPost : bobObjs.woodenPosts()) {
            WoodenPostEntity post = ModEntities.WOODEN_POST.get().create(level);
            if (post != null) {
                Vec3 wp = o.add(relPost);
                post.moveTo(wp.x, wp.y, wp.z, 0.0f, 0.0f);
                level.addFreshEntity(post);
            }
        }

        // 6c. All 3 exact 1996 Falling Water Bomb Spawners over the Course 1 bridges & slopes!
        List<Vec3> wbSpawners = bobObjs.waterBombSpawners();
        for (int i = 0; i < wbSpawners.size(); i++) {
            WaterBombEntity wb = ModEntities.WATER_BOMB.get().create(level);
            if (wb != null) {
                wb.configureSpawner(o.add(wbSpawners.get(i)), 40 + i * 45);
                level.addFreshEntity(wb);
            }
        }

        // 7. Goombas at exact 1996 bob/areas/1/macro.inc.c coordinates!
        Vec3[] goombaSpots = new Vec3[]{
                Sm64Dimension.fromSm64(o, -2713, 190, 5778),
                Sm64Dimension.fromSm64(o, -342, 435, 5433),
                Sm64Dimension.fromSm64(o, 3640, 810, 6280),
                Sm64Dimension.fromSm64(o, 3920, 810, 6100),
                Sm64Dimension.fromSm64(o, 6060, 915, 2000),
                Sm64Dimension.fromSm64(o, -6050, 810, 1250),
                Sm64Dimension.fromSm64(o, -5780, 810, 1250)
        };
        for (Vec3 gp : goombaSpots) {
            GoombaEntity g = ModEntities.GOOMBA.get().create(level);
            if (g != null) {
                g.moveTo(gp.x, gp.y, gp.z, level.random.nextFloat() * 360.0f, 0.0f);
                level.addFreshEntity(g);
            }
        }

        // 8. Wind-up Bob-ombs at exact 1996 bob/areas/1/macro.inc.c patrol coordinates!
        Vec3[] bobombSpots = new Vec3[]{
                Sm64Dimension.fromSm64(o, 2350, 795, 3700),
                Sm64Dimension.fromSm64(o, -1900, 45, 3450),
                Sm64Dimension.fromSm64(o, -2650, 45, 1750),
                Sm64Dimension.fromSm64(o, -1400, 45, -950),
                Sm64Dimension.fromSm64(o, -1750, 45, -2800),
                Sm64Dimension.fromSm64(o, -3080, 45, -5200),
                Sm64Dimension.fromSm64(o, -3688, 925, -3813),
                Sm64Dimension.fromSm64(o, -4629, 1065, -1772),
                Sm64Dimension.fromSm64(o, 6888, 2045, -5608)
        };
        for (Vec3 bp : bobombSpots) {
            BobOmbEntity b = ModEntities.BOB_OMB.get().create(level);
            if (b != null) {
                b.moveTo(bp.x, bp.y, bp.z, level.random.nextFloat() * 360.0f, 0.0f);
                level.addFreshEntity(b);
            }
        }

        // 9. Exact 1996 3D Rolling Iron Bowling Balls (2 staggered along bob_seg7_metal_ball_path0 + 3 pit balls)!
        int[] mountainPhases = new int[]{0, 9};
        for (int phase : mountainPhases) {
            BowlingBallEntity ball = ModEntities.BOWLING_BALL.get().create(level);
            if (ball != null) {
                ball.configureMountainPath(phase);
                level.addFreshEntity(ball);
            }
        }
        for (int i = 0; i < Sm64Dimension.PIT_BOWLING_BALLS.length; i++) {
            BowlingBallEntity pitBall = ModEntities.BOWLING_BALL.get().create(level);
            if (pitBall != null) {
                pitBall.configurePitPatrol(Sm64Dimension.PIT_BOWLING_BALLS[i], i);
                level.addFreshEntity(pitBall);
            }
        }

        // 10. Friendly Pink Bob-omb Buddies (DIALOG_001 start meadow, DIALOG_004 cannon helper, DIALOG_002 island)!
        int[] buddyDialogs = new int[]{
                BobOmbBuddyEntity.DIALOG_START_MEADOW,
                BobOmbBuddyEntity.DIALOG_CANNON,
                BobOmbBuddyEntity.DIALOG_ISLAND
        };
        for (int i = 0; i < Sm64Dimension.BOBOMB_BUDDY_SPOTS.length; i++) {
            BobOmbBuddyEntity buddy = ModEntities.BOBOMB_BUDDY.get().create(level);
            if (buddy != null) {
                Vec3 pos = Sm64Dimension.BOBOMB_BUDDY_SPOTS[i];
                buddy.setDialogId(buddyDialogs[i % buddyDialogs.length]);
                buddy.moveTo(pos.x, pos.y, pos.z, 0.0f, 0.0f);
                level.addFreshEntity(buddy);
            }
        }

        // 11. Exact 1996 5 Floating Sky Coin Rings for Star #5 ("Mario Wings to the Sky")!
        for (int i = 0; i < Sm64Dimension.SKY_COIN_RINGS.length; i++) {
            SkyCoinRingEntity ring = ModEntities.SKY_COIN_RING.get().create(level);
            if (ring != null) {
                Vec3 rp = Sm64Dimension.SKY_COIN_RINGS[i];
                ring.setRingIndex(i);
                ring.moveTo(rp.x, rp.y, rp.z, 0.0f, 0.0f);
                level.addFreshEntity(ring);
            }
        }
    }

    private static void spawnCannon(ServerLevel level, Vec3 pos, float defaultYaw, float defaultPitch) {
        LaunchCannonEntity cannon = ModEntities.LAUNCH_CANNON.get().create(level);
        if (cannon != null) {
            cannon.setDefaultAim(defaultYaw, defaultPitch);
            cannon.moveTo(pos.x, pos.y, pos.z, defaultYaw, 0.0f);
            level.addFreshEntity(cannon);
        }
    }

    public static void spawnPowerStar(ServerLevel level, Sm64Stars star, Vec3 pos) {
        PowerStarEntity entity = ModEntities.POWER_STAR.get().create(level);
        if (entity != null) {
            entity.configure(star);
            entity.moveTo(pos.x, pos.y, pos.z, 0.0f, 0.0f);
            level.addFreshEntity(entity);
        }
    }

    private static void spawnYellowCoin(ServerLevel level, Vec3 pos) {
        CoinEntity coin = ModEntities.YELLOW_COIN.get().create(level);
        if (coin != null) {
            coin.moveTo(pos.x, pos.y, pos.z, 0.0f, 0.0f);
            level.addFreshEntity(coin);
        }
    }

    private static void discardSm64EntitiesIn(ServerLevel level, AABB box) {
        List<Entity> existing = level.getEntities((Entity) null, box, e ->
                e instanceof PowerStarEntity
                        || e instanceof CoinEntity
                        || e instanceof GoombaEntity
                        || e instanceof BobOmbEntity
                        || e instanceof ChainChompEntity
                        || e instanceof ChainChompGateEntity
                        || e instanceof CheckerboardPlatformEntity
                        || e instanceof SeesawPlatformEntity
                        || e instanceof BlueFishEntity
                        || e instanceof KingBobOmbEntity
                        || e instanceof KoopaQuickEntity
                        || e instanceof KoopaFlagEntity
                        || e instanceof BlueCoinSwitchEntity
                        || e instanceof LaunchCannonEntity
                        || e instanceof BowlingBallEntity
                        || e instanceof BobOmbBuddyEntity
                        || e instanceof SkyCoinRingEntity
                        || e instanceof ToadEntity
                        || e instanceof CapSwitchEntity
                        || e instanceof WoodenPostEntity
                        || e instanceof WaterBombEntity);
        for (Entity e : existing) {
            e.discard();
        }
    }

    private static void discardDoorsIn(ServerLevel level, AABB box) {
        List<Entity> existing = level.getEntities((Entity) null, box, e -> e instanceof Sm64DoorEntity);
        for (Entity e : existing) {
            e.discard();
        }
    }
}
