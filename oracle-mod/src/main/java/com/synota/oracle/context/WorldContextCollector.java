package com.synota.oracle.context;

import com.synota.oracle.config.OracleConfig;
import com.synota.oracle.context.WorldContextSnapshot.DiagnosticFinding;
import com.synota.oracle.context.WorldContextSnapshot.NearbyScanContext;
import com.synota.oracle.context.WorldContextSnapshot.NotableBlockPos;
import com.synota.oracle.context.WorldContextSnapshot.PlayerContext;
import com.synota.oracle.context.WorldContextSnapshot.TargetBlockContext;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Captures a complete, immutable {@link WorldContextSnapshot} strictly on the server thread.
 *
 * <p>Enforces non-X-ray protection: disguised locked ores above the player's Party Tier are
 * reported as their disguise stone/deepslate/netherrack block rather than leaking hidden veins.
 */
public final class WorldContextCollector {
    private static final int MAX_COUNT_ENTRIES = 18;
    private static final int MAX_NOTABLE_BLOCKS = 24;

    private static final Set<String> BACKGROUND_TERRAIN_IDS = Set.of(
            "minecraft:air",
            "minecraft:cave_air",
            "minecraft:void_air",
            "minecraft:stone",
            "minecraft:deepslate",
            "minecraft:dirt",
            "minecraft:grass_block",
            "minecraft:coarse_dirt",
            "minecraft:podzol",
            "minecraft:sand",
            "minecraft:red_sand",
            "minecraft:gravel",
            "minecraft:granite",
            "minecraft:diorite",
            "minecraft:andesite",
            "minecraft:tuff",
            "minecraft:netherrack",
            "minecraft:end_stone",
            "minecraft:bedrock",
            "minecraft:water",
            "minecraft:snow",
            "minecraft:short_grass",
            "minecraft:grass",
            "minecraft:tall_grass",
            "minecraft:oak_leaves",
            "minecraft:birch_leaves",
            "minecraft:spruce_leaves",
            "minecraft:dark_oak_leaves",
            "minecraft:jungle_leaves",
            "minecraft:acacia_leaves"
    );

    private WorldContextCollector() {}

    public static WorldContextSnapshot capture(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos playerPos = player.blockPosition();
        StageInspector.StageProfile stages = StageInspector.inspect(player);

        String dimension = level.dimension().location().toString();
        String biome = level.getBiome(playerPos)
                .unwrapKey()
                .map(k -> k.location().toString())
                .orElse("unknown");

        int maxNbtChars = OracleConfig.SERVER.maxNbtChars.get();
        ItemStack mainhandStack = player.getMainHandItem();
        ItemStack offhandStack = player.getOffhandItem();
        NbtSanitizer.ItemInspection mainhand = NbtSanitizer.inspectItem(mainhandStack, maxNbtChars);
        NbtSanitizer.ItemInspection offhand = NbtSanitizer.inspectItem(offhandStack, maxNbtChars);

        PlayerContext playerCtx = new PlayerContext(
                player.getGameProfile().getName(),
                player.gameMode.getGameModeForPlayer().getName(),
                dimension,
                biome,
                playerPos.getX(),
                playerPos.getY(),
                playerPos.getZ(),
                player.getHealth(),
                player.getMaxHealth(),
                player.getFoodData().getFoodLevel(),
                stages,
                mainhand,
                offhand
        );

        // Raycast looked-at block
        double reach = OracleConfig.SERVER.raycastDistance.get();
        Vec3 eyePos = player.getEyePosition();
        Vec3 lookVec = player.getLookAngle();
        Vec3 endPos = eyePos.add(lookVec.scale(reach));

        BlockHitResult hit = level.clip(new ClipContext(
                eyePos,
                endPos,
                ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE,
                player
        ));
        if (hit.getType() != HitResult.Type.BLOCK) {
            hit = level.clip(new ClipContext(
                    eyePos,
                    endPos,
                    ClipContext.Block.OUTLINE,
                    ClipContext.Fluid.SOURCE_ONLY,
                    player
            ));
        }

        TargetBlockContext targetCtx = null;
        BlockPos targetPos = null;
        BlockState targetState = null;
        String targetBlockId = null;
        NbtSanitizer.BlockEntityInspection targetBe = null;

        if (hit.getType() == HitResult.Type.BLOCK) {
            targetPos = hit.getBlockPos();
            targetState = level.getBlockState(targetPos);
            String rawId = blockIdOf(targetState);

            // Non-X-ray masking for disguised locked ores above the player's current Party Tier
            String maskedId = maskLockedOreIfNeeded(targetState, rawId, stages.partyTier());
            boolean isMaskedOre = !maskedId.equals(rawId);
            targetBlockId = maskedId;

            double distance = eyePos.distanceTo(Vec3.atCenterOf(targetPos));
            Map<String, String> props = isMaskedOre ? Map.of() : extractBlockStateProperties(targetState);
            String displayName = isMaskedOre
                    ? friendlyDisguiseName(maskedId)
                    : targetState.getBlock().getName().getString();

            if (!isMaskedOre && OracleConfig.SERVER.includeBlockEntityNbt.get()) {
                BlockEntity be = level.getBlockEntity(targetPos);
                if (be != null) {
                    targetBe = NbtSanitizer.inspectBlockEntity(be, maxNbtChars);
                }
            }

            targetCtx = new TargetBlockContext(
                    targetBlockId,
                    displayName,
                    targetPos.getX(),
                    targetPos.getY(),
                    targetPos.getZ(),
                    distance,
                    props,
                    targetBe
            );
        }

        // Compact 3D scan around target block (or player feet if looking at air)
        NearbyScanContext nearbyScan = null;
        if (OracleConfig.SERVER.includeNearbyScan.get()) {
            BlockPos scanCenter = targetPos != null ? targetPos : playerPos;
            nearbyScan = scanNeighborhood(
                    level,
                    scanCenter,
                    OracleConfig.SERVER.scanHorizontalRadius.get(),
                    OracleConfig.SERVER.scanVerticalRadius.get(),
                    stages.partyTier()
            );
        }

        // Deterministic pre-checks
        List<DiagnosticFinding> diagnostics = DiagnosticEngine.runDiagnostics(
                level,
                stages,
                mainhandStack,
                offhandStack,
                targetPos,
                targetState,
                targetBlockId,
                targetBe
        );

        return new WorldContextSnapshot(playerCtx, targetCtx, nearbyScan, diagnostics);
    }

    private static NearbyScanContext scanNeighborhood(
            ServerLevel level,
            BlockPos center,
            int rHoriz,
            int rVert,
            int playerPartyTier
    ) {
        Map<String, Integer> rawCounts = new LinkedHashMap<>();
        List<NotableBlockPos> notable = new ArrayList<>();

        for (int dy = -rVert; dy <= rVert; dy++) {
            for (int dx = -rHoriz; dx <= rHoriz; dx++) {
                for (int dz = -rHoriz; dz <= rHoriz; dz++) {
                    BlockPos p = center.offset(dx, dy, dz);
                    BlockState st = level.getBlockState(p);
                    if (st.isAir()) {
                        continue;
                    }
                    String rawId = blockIdOf(st);
                    String id = maskLockedOreIfNeeded(st, rawId, playerPartyTier);
                    if (BACKGROUND_TERRAIN_IDS.contains(id)) {
                        continue;
                    }

                    rawCounts.merge(id, 1, Integer::sum);

                    if (notable.size() < MAX_NOTABLE_BLOCKS && isNotableStructureOrMachineBlock(id, level.getBlockEntity(p) != null)) {
                        String summary = compactStateHighlight(st);
                        notable.add(new NotableBlockPos(id, dx, dy, dz, summary));
                    }
                }
            }
        }

        // Sort counts descending and cap at MAX_COUNT_ENTRIES
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(rawCounts.entrySet());
        sorted.sort(Comparator.comparingInt((Map.Entry<String, Integer> e) -> e.getValue()).reversed());
        Map<String, Integer> topCounts = new LinkedHashMap<>();
        for (int i = 0; i < Math.min(sorted.size(), MAX_COUNT_ENTRIES); i++) {
            Map.Entry<String, Integer> entry = sorted.get(i);
            topCounts.put(entry.getKey(), entry.getValue());
        }

        return new NearbyScanContext(
                center.getX(),
                center.getY(),
                center.getZ(),
                rHoriz,
                rVert,
                topCounts,
                List.copyOf(notable)
        );
    }

    private static boolean isNotableStructureOrMachineBlock(String id, boolean hasBlockEntity) {
        if (hasBlockEntity) {
            return true;
        }
        return id.contains("controller")
                || id.contains("drain")
                || id.contains("tank")
                || id.contains("gauge")
                || id.contains("faucet")
                || id.contains("basin")
                || id.contains("table")
                || id.contains("melter")
                || id.contains("heater")
                || id.contains("portal")
                || id.contains("altar")
                || id.contains("plate")
                || id.contains("pedestal")
                || id.contains("pylon")
                || id.contains("spreader")
                || id.contains("pool")
                || id.contains("bowl")
                || id.contains("chalk_glyph")
                || id.contains("obelisk")
                || id.contains("forge")
                || id.contains("disk_drive")
                || id.contains("alloy_smelter")
                || id.contains("sag_mill")
                || id.contains("conduit")
                || id.contains("pipe")
                || id.contains("cable");
    }

    private static String compactStateHighlight(BlockState state) {
        StringBuilder sb = new StringBuilder();
        for (Property<?> prop : state.getProperties()) {
            String name = prop.getName();
            if (name.equals("in_structure")
                    || name.equals("facing")
                    || name.equals("active")
                    || name.equals("lit")
                    || name.equals("powered")) {
                if (!sb.isEmpty()) {
                    sb.append(',');
                }
                sb.append(name).append('=').append(state.getValue(prop));
            }
        }
        return sb.isEmpty() ? "" : "[" + sb + "]";
    }

    private static Map<String, String> extractBlockStateProperties(BlockState state) {
        Map<String, String> props = new LinkedHashMap<>();
        for (Property<?> prop : state.getProperties()) {
            props.put(prop.getName(), String.valueOf(state.getValue(prop)));
        }
        return props;
    }

    private static String maskLockedOreIfNeeded(BlockState state, String rawId, int playerPartyTier) {
        int requiredTier = DiagnosticEngine.getRequiredTierForOre(state, rawId);
        if (requiredTier <= 0 || playerPartyTier >= requiredTier) {
            return rawId;
        }
        if (rawId.startsWith("aether:")) {
            return "aether:holystone";
        }
        if (rawId.contains("deepslate") || rawId.contains("black_matter_ore") || rawId.equals("terramity:gaianite_cluster_ore") || rawId.equals("malum:cthonic_gold_ore")) {
            return "minecraft:deepslate";
        }
        if (rawId.contains("end_") || rawId.equals("terramity:cosmic_ore") || rawId.equals("terramity:profaned_ore")) {
            return "minecraft:end_stone";
        }
        if (rawId.equals("minecraft:ancient_debris")
                || rawId.equals("tconstruct:cobalt_ore")
                || rawId.equals("occultism:iesnium_ore")
                || rawId.equals("malum:blazing_quartz_ore")
                || rawId.equals("terramity:igneo_ruby_ore")
                || rawId.equals("terramity:daemonium_ore")
                || rawId.contains("nether")) {
            return "minecraft:netherrack";
        }
        return "minecraft:stone";
    }

    private static String friendlyDisguiseName(String maskedId) {
        return switch (maskedId) {
            case "aether:holystone" -> "Holystone";
            case "minecraft:deepslate" -> "Deepslate";
            case "minecraft:netherrack" -> "Netherrack";
            case "minecraft:end_stone" -> "End Stone";
            default -> "Stone";
        };
    }

    private static String blockIdOf(BlockState state) {
        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        return key != null ? key.toString() : "unknown";
    }
}
