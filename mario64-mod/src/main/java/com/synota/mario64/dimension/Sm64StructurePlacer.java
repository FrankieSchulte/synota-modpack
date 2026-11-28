package com.synota.mario64.dimension;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.block.ExclamationBlock;
import com.synota.mario64.block.WarpPipeBlock;
import com.synota.mario64.entity.BlueCoinSwitchEntity;
import com.synota.mario64.entity.BlueFishEntity;
import com.synota.mario64.entity.BobOmbBuddyEntity;
import com.synota.mario64.entity.BobOmbEntity;
import com.synota.mario64.entity.BowlingBallEntity;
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

import java.io.InputStream;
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
            "bobomb_battlefield", new BlockPos(-75, 75, 575)
    );

    private Sm64StructurePlacer() {}

    public static void ensurePlaced(ServerLevel level) {
        if (!Sm64Dimension.isMushroomKingdom(level)) {
            return;
        }
        configureWorldBorder(level);
        Sm64SavedData data = Sm64SavedData.get(level);
        if (data.isStructuresPlaced() && data.getSchemaVersion() >= Sm64SavedData.CURRENT_SCHEMA_VERSION) {
            return;
        }
        if (data.isStructuresPlaced() && data.getSchemaVersion() < 2) {
            Mario64Mod.LOGGER.info("[mario64_dimension] Auto-migrating v1 blocky Mushroom Kingdom world -> 1:1 1996 SM64!");
            clearLegacyV1Regions(level);
        }
        placeAllStructures(level);
        clearLegacyProps(level);
        spawnCourtyardEntities(level);
        spawnCastleDoors(level);
        resetCourse(level);
        data.setStructuresPlaced(true);
        data.setSchemaVersion(Sm64SavedData.CURRENT_SCHEMA_VERSION);
        Mario64Mod.LOGGER.info("[mario64_dimension] Placed 1:1 SM64 Peach's Castle Courtyard, Grand Lobby, and Bob-omb Battlefield!");
    }

    public static void forceRebuildStructures(ServerLevel level) {
        configureWorldBorder(level);
        clearLegacyV1Regions(level);
        placeAllStructures(level);
        clearLegacyProps(level);
        Sm64SavedData data = Sm64SavedData.get(level);
        data.setStructuresPlaced(true);
        data.setSchemaVersion(Sm64SavedData.CURRENT_SCHEMA_VERSION);
        spawnCourtyardEntities(level);
        spawnCastleDoors(level);
        resetCourse(level);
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
        border.setCenter(0.0, 325.0);
        border.setSize(1200.0);
    }

    private static void placeAllStructures(ServerLevel level) {
        Map<String, BlockPos> origins = loadLayoutOrigins(level);
        StructurePlaceSettings settings = new StructurePlaceSettings().setIgnoreEntities(true);

        for (Map.Entry<String, BlockPos> entry : origins.entrySet()) {
            String zone = entry.getKey();
            BlockPos origin = entry.getValue();
            ResourceLocation templateId = ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, zone);
            Optional<StructureTemplate> opt = level.getStructureManager().get(templateId);
            if (opt.isEmpty()) {
                Mario64Mod.LOGGER.error("[mario64_dimension] Missing structure template: {}", templateId);
                continue;
            }
            StructureTemplate template = opt.get();
            Vec3i size = template.getSize();
            preloadChunks(level, origin, size);
            template.placeInWorld(level, origin, origin, settings, level.random, Block.UPDATE_CLIENTS);
            Mario64Mod.LOGGER.info("[mario64_dimension] Placed 1:1 proxy template '{}' ({}x{}x{}) at {}",
                    templateId, size.getX(), size.getY(), size.getZ(), origin);
        }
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

    /**
     * Spawns all exact 1996 SM64 Castle Doors & Star Doors for Peach's Castle Courtyard (2 front double doors)
     * and Grand Lobby (11 interior, Star & double doors) directly from level_objects.json!
     */
    public static void spawnCastleDoors(ServerLevel level) {
        preloadChunks(level, new BlockPos(-76, 62, -76), new Vec3i(152, 88, 140));
        preloadChunks(level, new BlockPos(-72, 68, 240), new Vec3i(130, 50, 90));
        discardDoorsIn(level, new AABB(-85, 55, -85, 85, 165, 85));
        discardDoorsIn(level, new AABB(-85, 55, 225, 85, 165, 360));

        try (InputStream stream = Mario64Mod.class.getResourceAsStream("/assets/mario64_dimension/sm64/level_objects.json")) {
            if (stream == null) {
                return;
            }
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                spawnZoneDoorsFromJson(level, root, Sm64Dimension.Zone.COURTYARD);
                spawnZoneDoorsFromJson(level, root, Sm64Dimension.Zone.LOBBY);
            }
        } catch (Exception ex) {
            Mario64Mod.LOGGER.error("[mario64_dimension] Could not spawn SM64 doors from level_objects.json: {}", ex.getMessage());
        }
    }

    private static void spawnZoneDoorsFromJson(ServerLevel level, JsonObject root, Sm64Dimension.Zone zone) {
        if (!root.has(zone.meshId)) {
            return;
        }
        JsonObject zoneObj = root.getAsJsonObject(zone.meshId);
        if (!zoneObj.has("doors")) {
            return;
        }
        int spawned = 0;
        for (JsonElement elem : zoneObj.getAsJsonArray("doors")) {
            JsonObject d = elem.getAsJsonObject();
            Sm64DoorEntity door = ModEntities.SM64_DOOR.get().create(level);
            if (door != null) {
                String model = d.get("model").getAsString();
                double wx = zone.origin.x + d.get("x").getAsDouble();
                double wy = zone.origin.y + d.get("y").getAsDouble();
                double wz = zone.origin.z + d.get("z").getAsDouble();
                float yaw = d.get("yaw").getAsFloat();
                int stars = d.get("stars").getAsInt();
                boolean dbl = d.get("doubleDoor").getAsBoolean();
                String warpTo = d.has("warpTo") ? d.get("warpTo").getAsString() : "";
                door.configure(model, yaw, stars, dbl, warpTo);
                door.moveTo(wx, wy, wz, yaw, 0.0f);
                level.addFreshEntity(door);
                spawned++;
            }
        }
        Mario64Mod.LOGGER.info("[mario64_dimension] Spawned {} authentic 1996 SM64 doors for {}", spawned, zone.displayName);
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

        // 1. King Bob-omb atop exact 1996 Summit Arena (1636, 4345, -5567)!
        KingBobOmbEntity king = ModEntities.KING_BOB_OMB.get().create(level);
        if (king != null) {
            Vec3 c = Sm64Dimension.SUMMIT_ARENA_CENTER;
            king.moveTo(c.x, c.y, c.z, 180.0f, 0.0f);
            level.addFreshEntity(king);
        }

        // 2. Chain Chomp tethered to its authentic 3D wooden post (260, 735, 1920), plus Iron Cage Gate & Star #2 behind it!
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
        // Star #2 sits visibly behind the Iron Cage Gate from the start (authentic 1996 SM64!)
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

        // 3. Interactive Launch Cannons at exact 1996 bob/areas/1/macro.inc.c cannon pits!
        spawnCannon(level, Sm64Dimension.LAUNCH_CANNON_POS, 178.0f, -38.0f);        // Meadow hill cannon -> Sky Island!
        spawnCannon(level, Sm64Dimension.LAUNCH_CANNON_START_POS, -145.0f, -32.0f); // Starting meadow cannon!
        spawnCannon(level, Sm64Dimension.LAUNCH_CANNON_ISLAND_POS, 155.0f, -24.0f); // Floating Sky Island cannon!

        // 3b. Koopa the Quick at exact 1996 (-4004, 0, 5221), Summit Finish Flag (3304, 4242, -4603), & Blue Coin Switch!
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
        BlueCoinSwitchEntity bcs = ModEntities.BLUE_COIN_SWITCH.get().create(level);
        if (bcs != null) {
            Vec3 bp = Sm64Dimension.BLUE_COIN_SWITCH_POS;
            bcs.moveTo(bp.x, bp.y, bp.z, 0.0f, 0.0f);
            level.addFreshEntity(bcs);
        }

        // 4. Floating Sky Island Power Star (#4)!
        spawnPowerStar(level, Sm64Stars.FLOATING_SKY_ISLAND, Sm64Dimension.SKY_ISLAND_STAR_POS);

        // 5. All 8 EXACT 1996 Red Coins from bob/areas/1/macro.inc.c!
        for (int i = 0; i < Sm64Dimension.BOBOMB_RED_COINS.length; i++) {
            Vec3 rp = Sm64Dimension.BOBOMB_RED_COINS[i];
            CoinEntity red = ModEntities.RED_COIN.get().create(level);
            if (red != null) {
                red.setRedCoinIndex(i);
                red.moveTo(rp.x, rp.y, rp.z, 0.0f, 0.0f);
                level.addFreshEntity(red);
            }
        }

        // 6. Yellow Coins along exact 1996 macro_coin_line_horizontal & landmarks!
        Vec3[] yellowCoins = new Vec3[]{
                Sm64Dimension.fromSm64(o, -4800, 60, 6200),
                Sm64Dimension.fromSm64(o, -3800, 60, 6000),
                Sm64Dimension.fromSm64(o, -2800, 220, 5800),
                Sm64Dimension.fromSm64(o, -129, 80, 5668),
                Sm64Dimension.fromSm64(o, 120, 80, 5668),
                Sm64Dimension.fromSm64(o, 370, 80, 5668),
                Sm64Dimension.fromSm64(o, 1230, 830, 3258),
                Sm64Dimension.fromSm64(o, -6060, 1100, -5340),
                Sm64Dimension.fromSm64(o, 1851, 2970, -2234),
                Sm64Dimension.fromSm64(o, 2100, 2970, -2234),
                Sm64Dimension.fromSm64(o, 4836, 3130, -2707),
                Sm64Dimension.fromSm64(o, 4600, 3130, -2707),
                Sm64Dimension.fromSm64(o, 3603, 3710, -7070),
                Sm64Dimension.fromSm64(o, 4700, 3140, 1500),
                Sm64Dimension.fromSm64(o, 5100, 3140, 1500)
        };
        for (Vec3 yc : yellowCoins) {
            spawnYellowCoin(level, yc);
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
                        || e instanceof SkyCoinRingEntity);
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
