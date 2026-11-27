package com.synota.mario64.dimension;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.block.ExclamationBlock;
import com.synota.mario64.entity.BobOmbEntity;
import com.synota.mario64.entity.ChainChompEntity;
import com.synota.mario64.entity.CoinEntity;
import com.synota.mario64.entity.GoombaEntity;
import com.synota.mario64.entity.KingBobOmbEntity;
import com.synota.mario64.entity.LaunchCannonEntity;
import com.synota.mario64.entity.PowerStarEntity;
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
 * Automatically places the three generated SM64 .nbt structure templates (courtyard, lobby, bobomb_battlefield)
 * into mario64_dimension:mushroom_kingdom on first load (idempotent via Sm64SavedData) and spawns/resets
 * all course entities cleanly.
 */
public final class Sm64StructurePlacer {
    private static final ResourceLocation LAYOUT_JSON =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "structures/layout.json");

    // Fallback world origins matching generate_sm64_structures.py
    private static final Map<String, BlockPos> DEFAULT_ORIGINS = Map.of(
            "courtyard", new BlockPos(-36, 57, -40),
            "lobby", new BlockPos(-20, 63, 216),
            "bobomb_battlefield", new BlockPos(-40, 59, 556)
    );

    private Sm64StructurePlacer() {}

    public static void ensurePlaced(ServerLevel level) {
        if (!Sm64Dimension.isMushroomKingdom(level)) {
            return;
        }
        configureWorldBorder(level);
        Sm64SavedData data = Sm64SavedData.get(level);
        if (data.isStructuresPlaced()) {
            return;
        }
        placeAllStructures(level);
        spawnCourtyardEntities(level);
        spawnBobombCourseEntities(level);
        data.setStructuresPlaced(true);
        Mario64Mod.LOGGER.info("[mario64_dimension] Placed Peach's Castle Courtyard, Grand Lobby, and Bob-omb Battlefield!");
    }

    public static void forceRebuildStructures(ServerLevel level) {
        configureWorldBorder(level);
        placeAllStructures(level);
        Sm64SavedData.get(level).setStructuresPlaced(true);
        resetCourse(level);
    }

    private static void configureWorldBorder(ServerLevel level) {
        WorldBorder border = level.getWorldBorder();
        border.setCenter(0.0, 310.0);
        border.setSize(1024.0);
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
            Mario64Mod.LOGGER.info("[mario64_dimension] Placed template '{}' ({}x{}x{}) at {}",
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
        // Clear existing courtyard entities cleanly first
        AABB courtyardBox = new AABB(-48, 50, -48, 48, 120, 48);
        discardSm64EntitiesIn(level, courtyardBox);

        // Star #6: Secret of the Castle Moat (inside waterfall grotto!)
        spawnPowerStar(level, Sm64Stars.COURTYARD_MOAT_SECRET, Sm64Dimension.MOAT_SECRET_STAR_POS);

        // Cheerful Yellow Coins along the bridge, garden, and upper balcony!
        Vec3[] courtyardCoins = new Vec3[]{
                new Vec3(0.5, 66.2, -16.0),
                new Vec3(0.5, 66.4, -13.0),
                new Vec3(0.5, 66.2, -10.0),
                new Vec3(-10.5, 65.5, -24.5),
                new Vec3(10.5, 65.5, -24.5),
                new Vec3(0.5, 74.6, -5.0),  // Upper castle balcony reward for Triple Jump / Backflip!
                new Vec3(-3.5, 74.6, -5.0),
                new Vec3(4.5, 74.6, -5.0)
        };
        for (Vec3 c : courtyardCoins) {
            spawnYellowCoin(level, c);
        }
    }

    public static void resetCourse(ServerLevel level) {
        Sm64SavedData data = Sm64SavedData.get(level);
        data.resetCourseProgress();

        // Restore Chain Chomp's wooden stake & iron-bar star gate!
        BlockPos stake = Sm64Dimension.CHAIN_CHOMP_STAKE_BASE;
        level.setBlockAndUpdate(stake, Blocks.STRIPPED_OAK_LOG.defaultBlockState());
        level.setBlockAndUpdate(stake.above(1), Blocks.STRIPPED_OAK_LOG.defaultBlockState());
        level.setBlockAndUpdate(stake.above(2), Blocks.STRIPPED_OAK_LOG.defaultBlockState());
        level.setBlockAndUpdate(stake.above(3), Blocks.OAK_SLAB.defaultBlockState());
        for (int y = 66; y <= 69; y++) {
            for (int z = 593; z <= 597; z++) {
                level.setBlockAndUpdate(new BlockPos(-26, y, z), Blocks.IRON_BARS.defaultBlockState());
            }
        }

        // Reactivate all ! Blocks across Bob-omb Battlefield
        BlockPos[] exBlocks = new BlockPos[]{
                new BlockPos(8, 67, 568),
                new BlockPos(28, 93, 603),
                new BlockPos(20, 74, 613),
                new BlockPos(10, 67, -25)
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
        // Preload Bob-omb Battlefield chunks before scanning/spawning
        preloadChunks(level, new BlockPos(-45, 58, 550), new Vec3i(92, 60, 102));

        AABB bbBox = new AABB(-56, 50, 540, 56, 130, 660);
        discardSm64EntitiesIn(level, bbBox);

        // 1. King Bob-omb atop Summit Arena!
        KingBobOmbEntity king = ModEntities.KING_BOB_OMB.get().create(level);
        if (king != null) {
            Vec3 c = Sm64Dimension.SUMMIT_ARENA_CENTER;
            king.moveTo(c.x, c.y, c.z, 180.0f, 0.0f);
            level.addFreshEntity(king);
        }

        // 2. Chain Chomp tethered to its wooden stake!
        ChainChompEntity chomp = ModEntities.CHAIN_CHOMP.get().create(level);
        if (chomp != null) {
            chomp.setAnchorPos(Sm64Dimension.CHAIN_CHOMP_STAKE_BASE);
            chomp.moveTo(-17.0, 66.2, 595.5, 90.0f, 0.0f);
            level.addFreshEntity(chomp);
        }

        // 3. Interactive Launch Cannon aimed at Floating Sky Island!
        LaunchCannonEntity cannon = ModEntities.LAUNCH_CANNON.get().create(level);
        if (cannon != null) {
            Vec3 cp = Sm64Dimension.LAUNCH_CANNON_POS;
            cannon.moveTo(cp.x, cp.y, cp.z, -20.0f, 0.0f);
            level.addFreshEntity(cannon);
        }

        // 4. Floating Sky Island Power Star (#4)!
        spawnPowerStar(level, Sm64Stars.FLOATING_SKY_ISLAND, Sm64Dimension.SKY_ISLAND_STAR_POS);

        // 5. All 8 Red Coins at classic landmarks!
        for (int i = 0; i < Sm64Dimension.BOBOMB_RED_COINS.length; i++) {
            Vec3 rp = Sm64Dimension.BOBOMB_RED_COINS[i];
            CoinEntity red = ModEntities.RED_COIN.get().create(level);
            if (red != null) {
                red.setRedCoinIndex(i);
                red.moveTo(rp.x, rp.y, rp.z, 0.0f, 0.0f);
                level.addFreshEntity(red);
            }
        }

        // 6. Yellow Coins across starting meadow, bridge, seesaw, tunnel & spiral trail
        Vec3[] yellowCoins = new Vec3[]{
                new Vec3(0.5, 65.6, 568.5),
                new Vec3(0.5, 65.6, 572.5),
                new Vec3(0.5, 65.6, 576.5),
                new Vec3(-6.5, 65.6, 573.5),
                new Vec3(12.5, 65.6, 575.5),
                new Vec3(14.5, 67.2, 593.5),
                new Vec3(14.5, 69.2, 597.5),
                new Vec3(14.5, 70.6, 603.5),
                new Vec3(14.5, 70.6, 609.5),
                new Vec3(0.5, 66.8, 605.5),
                new Vec3(0.5, 66.8, 613.5),
                new Vec3(29.5, 91.8, 605.5),
                new Vec3(33.5, 91.8, 603.5),
                new Vec3(-20.5, 66.5, 624.5),
                new Vec3(-12.5, 73.5, 639.5),
                new Vec3(17.5, 77.5, 625.5),
                new Vec3(12.5, 86.5, 612.5),
                new Vec3(-6.5, 92.5, 614.5)
        };
        for (Vec3 yc : yellowCoins) {
            spawnYellowCoin(level, yc);
        }

        // 7. Goombas patrolling the meadow & hillsides
        Vec3[] goombaSpots = new Vec3[]{
                new Vec3(-8.5, 65.2, 566.5),
                new Vec3(9.5, 65.2, 573.5),
                new Vec3(-4.5, 66.2, 596.5),
                new Vec3(7.5, 66.2, 598.5),
                new Vec3(21.5, 73.2, 615.5),
                new Vec3(-16.5, 66.2, 614.5)
        };
        for (Vec3 gp : goombaSpots) {
            GoombaEntity g = ModEntities.GOOMBA.get().create(level);
            if (g != null) {
                g.moveTo(gp.x, gp.y, gp.z, level.random.nextFloat() * 360.0f, 0.0f);
                level.addFreshEntity(g);
            }
        }

        // 8. Wind-up Bob-ombs patrolling the battlefield & mountain!
        Vec3[] bobombSpots = new Vec3[]{
                new Vec3(-14.5, 65.2, 577.5),
                new Vec3(15.5, 65.2, 581.5),
                new Vec3(-7.5, 66.2, 601.5),
                new Vec3(9.5, 66.2, 603.5),
                new Vec3(16.5, 81.5, 628.5)
        };
        for (Vec3 bp : bobombSpots) {
            BobOmbEntity b = ModEntities.BOB_OMB.get().create(level);
            if (b != null) {
                b.moveTo(bp.x, bp.y, bp.z, level.random.nextFloat() * 360.0f, 0.0f);
                level.addFreshEntity(b);
            }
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
                        || e instanceof KingBobOmbEntity
                        || e instanceof LaunchCannonEntity);
        for (Entity e : existing) {
            e.discard();
        }
    }
}
