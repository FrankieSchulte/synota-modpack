package com.synota.oracle.context;

import com.synota.oracle.context.WorldContextSnapshot.DiagnosticFinding;
import com.synota.oracle.context.WorldContextSnapshot.Severity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Lightweight deterministic pre-checks run server-side before invoking the AI backend.
 * Flags concrete issues (Tinkers' Smeltery/Foundry/Melter mistakes, Synota stage locks,
 * unpowered FE machines, empty fluid tanks, Ars Nouveau / Botania / Refined Storage setup issues)
 * so both /oracle inspect and the LLM get grounded facts.
 */
public final class DiagnosticEngine {
    public static final TagKey<Item> TIER_1_LOCKED_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_1_locked"));
    public static final TagKey<Item> TIER_2_LOCKED_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_2_locked"));
    public static final TagKey<Item> TIER_3_LOCKED_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_3_locked"));
    public static final TagKey<Item> TIER_4_LOCKED_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_4_locked"));

    public static final TagKey<Block> TIER_1_ORES = BlockTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_1_ores"));
    public static final TagKey<Block> TIER_2_ORES = BlockTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_2_ores"));
    public static final TagKey<Block> TIER_3_ORES = BlockTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_3_ores"));
    public static final TagKey<Block> TIER_4_ORES = BlockTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_4_ores"));

    private static final Map<String, Integer> FALLBACK_ORE_TIERS = Map.ofEntries(
            Map.entry("minecraft:iron_ore", 1),
            Map.entry("minecraft:deepslate_iron_ore", 1),
            Map.entry("thermal:tin_ore", 1),
            Map.entry("thermal:deepslate_tin_ore", 1),
            Map.entry("thermal:silver_ore", 1),
            Map.entry("thermal:deepslate_silver_ore", 1),
            Map.entry("thermal:lead_ore", 1),
            Map.entry("thermal:deepslate_lead_ore", 1),
            Map.entry("minecraft:diamond_ore", 2),
            Map.entry("minecraft:deepslate_diamond_ore", 2),
            Map.entry("minecraft:emerald_ore", 2),
            Map.entry("minecraft:deepslate_emerald_ore", 2),
            Map.entry("thermal:nickel_ore", 2),
            Map.entry("thermal:deepslate_nickel_ore", 2),
            Map.entry("minecraft:ancient_debris", 3),
            Map.entry("tconstruct:cobalt_ore", 3)
    );

    private DiagnosticEngine() {}

    public static int getRequiredTierForOre(BlockState state, String blockId) {
        if (state != null) {
            if (state.is(TIER_4_ORES)) return 4;
            if (state.is(TIER_3_ORES)) return 3;
            if (state.is(TIER_2_ORES)) return 2;
            if (state.is(TIER_1_ORES)) return 1;
        }
        return FALLBACK_ORE_TIERS.getOrDefault(blockId, 0);
    }

    public static int getRequiredTierForItem(ItemStack stack, String itemId) {
        if (stack != null && !stack.isEmpty()) {
            if (stack.is(TIER_4_LOCKED_ITEMS)) return 4;
            if (stack.is(TIER_3_LOCKED_ITEMS)) return 3;
            if (stack.is(TIER_2_LOCKED_ITEMS)) return 2;
            if (stack.is(TIER_1_LOCKED_ITEMS)) return 1;
        }
        return inferFallbackItemOrBlockTier(itemId);
    }

    public static List<DiagnosticFinding> runDiagnostics(
            ServerLevel level,
            StageInspector.StageProfile stages,
            ItemStack mainhand,
            ItemStack offhand,
            BlockPos targetPos,
            BlockState targetState,
            String targetBlockId,
            NbtSanitizer.BlockEntityInspection targetBe
    ) {
        List<DiagnosticFinding> findings = new ArrayList<>();

        // 1. Stage-lock checks on held items & target block
        checkHeldItemGate(stages, mainhand, "mainhand", findings);
        checkHeldItemGate(stages, offhand, "offhand", findings);
        if (targetPos != null && targetState != null && targetBlockId != null) {
            checkTargetBlockGate(stages, targetBlockId, findings);
            checkTinkersDiagnostics(level, targetPos, targetState, targetBlockId, findings);
            checkGenericMachineDiagnostics(targetState, targetBlockId, targetBe, findings);
            checkArsNouveauDiagnostics(level, targetPos, targetBlockId, findings);
            checkBotaniaDiagnostics(level, targetPos, targetBlockId, findings);
            checkRefinedStorageDiagnostics(level, targetPos, targetBlockId, targetBe, findings);
        }

        return List.copyOf(findings);
    }

    private static void checkHeldItemGate(
            StageInspector.StageProfile stages,
            ItemStack stack,
            String handLabel,
            List<DiagnosticFinding> out
    ) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        String itemId = key != null ? key.toString() : "";
        int reqTier = getRequiredTierForItem(stack, itemId);
        if (reqTier > 0 && stages.partyTier() < reqTier) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "progression_gate",
                    "Item in " + handLabel + " (" + itemId + ") requires " + tierStageId(reqTier)
                            + " (Party Tier " + reqTier + "), but player is at Party Tier " + stages.partyTier() + ".",
                    unlockHintForTier(reqTier)
            ));
        }
    }

    private static void checkTargetBlockGate(
            StageInspector.StageProfile stages,
            String blockId,
            List<DiagnosticFinding> out
    ) {
        if (blockId.equals("minecraft:nether_portal") && stages.partyTier() < 3) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "progression_gate",
                    "The Nether Portal is sealed until tier_3_scorched_depths (Party Tier 3); player is at Party Tier " + stages.partyTier() + ".",
                    unlockHintForTier(3)
            ));
            return;
        }
        if ((blockId.equals("minecraft:end_portal_frame") || blockId.equals("minecraft:end_portal")) && stages.partyTier() < 4) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "progression_gate",
                    "The End Portal is sealed until tier_4_void_mastery (Party Tier 4); player is at Party Tier " + stages.partyTier() + ".",
                    unlockHintForTier(4)
            ));
            return;
        }
        if (blockId.equals("aether:aether_portal") && stages.partyTier() < 2) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "progression_gate",
                    "The Aether Portal is sealed until tier_2_sky_and_steel (Party Tier 2); player is at Party Tier " + stages.partyTier() + ".",
                    unlockHintForTier(2)
            ));
            return;
        }

        int reqTier = inferFallbackItemOrBlockTier(blockId);
        if (reqTier > 0 && stages.partyTier() < reqTier) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "progression_gate",
                    "Target block (" + blockId + ") is gated to " + tierStageId(reqTier)
                            + " (Party Tier " + reqTier + "), while player is at Party Tier " + stages.partyTier() + ".",
                    unlockHintForTier(reqTier)
            ));
        }
    }

    private static void checkTinkersDiagnostics(
            ServerLevel level,
            BlockPos targetPos,
            BlockState targetState,
            String targetBlockId,
            List<DiagnosticFinding> out
    ) {
        if (!targetBlockId.startsWith("tconstruct:")) {
            return;
        }

        // Case A: Seared Melter (mini 1-block smeltery)
        if (targetBlockId.equals("tconstruct:seared_melter")) {
            BlockPos belowPos = targetPos.below();
            BlockState belowState = level.getBlockState(belowPos);
            String belowId = blockIdOf(belowState);
            boolean validHeatSource = belowId.equals("tconstruct:seared_heater")
                    || isTinkersFuelTank(belowId, true);
            if (!validHeatSource) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "tconstruct_melter",
                        "Seared Melter has " + belowId + " directly underneath instead of a heat source.",
                        "Place a Seared Heater (burns coal/wood) or a Seared Fuel Tank/Gauge (filled with Lava) directly below the Seared Melter."
                ));
            } else if (isTinkersFuelTank(belowId, true)) {
                checkFuelTankFluid(level, belowPos, belowId, "tconstruct_melter", out);
            }
            return;
        }

        // Case B: Smeltery or Foundry (look at controller directly OR find nearby controller if looking at a seared/scorched wall/drain/tank)
        boolean isSearedPart = targetBlockId.contains("seared") || targetBlockId.equals("tconstruct:smeltery_controller");
        boolean isScorchedPart = targetBlockId.contains("scorched") || targetBlockId.equals("tconstruct:foundry_controller");
        if (!isSearedPart && !isScorchedPart) {
            return;
        }

        boolean isSmeltery = isSearedPart && !targetBlockId.equals("tconstruct:foundry_controller");
        String expectedController = isSmeltery ? "tconstruct:smeltery_controller" : "tconstruct:foundry_controller";
        BlockPos controllerPos = targetBlockId.equals(expectedController)
                ? targetPos
                : findNearestBlock(level, targetPos, 4, 3, expectedController);

        if (controllerPos == null) {
            if (targetBlockId.contains("drain") || targetBlockId.contains("tank") || targetBlockId.contains("bricks")) {
                out.add(new DiagnosticFinding(
                        Severity.WARN,
                        "tconstruct_multiblock",
                        "No " + expectedController + " found within 4 blocks of this Tinkers' structure block.",
                        isSmeltery
                                ? "Craft a Smeltery Controller (pour molten Copper onto a Seared Heater in a Casting Basin) and place it on a flat wall face."
                                : "Craft a Foundry Controller (pour molten Obsidian onto a Scorched Heater) and place it on a flat wall face."
                ));
            }
            return;
        }

        BlockState controllerState = level.getBlockState(controllerPos);
        String inStructureVal = getPropertyValue(controllerState, "in_structure");
        boolean formed = "true".equalsIgnoreCase(inStructureVal);
        String category = isSmeltery ? "tconstruct_smeltery" : "tconstruct_foundry";
        String familyLabel = isSmeltery ? "Smeltery" : "Foundry";
        String materialWord = isSmeltery ? "Seared" : "Scorched";

        if ("false".equalsIgnoreCase(inStructureVal)) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    category,
                    familyLabel + " Controller reports in_structure=false (multiblock is NOT formed).",
                    "Fix the structural issues below until the controller lights up with an orange/obsidian frame."
            ));
        }

        // Controller orientation & corner check using horizontal facing
        Direction facing = controllerState.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? controllerState.getValue(BlockStateProperties.HORIZONTAL_FACING)
                : null;
        if (facing != null) {
            BlockPos backPos = controllerPos.relative(facing.getOpposite());
            BlockState backState = level.getBlockState(backPos);
            String backId = blockIdOf(backState);
            boolean backIsEmpty = backState.isAir()
                    || !backState.getFluidState().isEmpty()
                    || backState.getCollisionShape(level, backPos).isEmpty();

            BlockState leftState = level.getBlockState(controllerPos.relative(facing.getCounterClockWise()));
            BlockState rightState = level.getBlockState(controllerPos.relative(facing.getClockWise()));
            String leftId = blockIdOf(leftState);
            String rightId = blockIdOf(rightState);
            boolean leftValid = isValidTinkersWall(leftId, isSmeltery);
            boolean rightValid = isValidTinkersWall(rightId, isSmeltery);

            if (!backIsEmpty) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        category,
                        familyLabel + " Controller is blocked directly behind it by " + backId + " (or placed on a corner/facing sideways).",
                        "Place the controller on a flat exterior wall face so the space immediately behind it is hollow air inside the " + familyLabel + "."
                ));
            } else if (!formed && (leftValid ^ rightValid)) {
                // One horizontal neighbor is a seared/scorched wall and the other is air/non-seared -> classic corner placement check
                Direction openSide = leftValid ? facing.getClockWise() : facing.getCounterClockWise();
                BlockPos diagBackOpen = backPos.relative(openSide);
                String diagBackOpenId = blockIdOf(level.getBlockState(diagBackOpen));
                if (!isValidTinkersWall(diagBackOpenId, isSmeltery)) {
                    out.add(new DiagnosticFinding(
                            Severity.ERROR,
                            category,
                            familyLabel + " Controller appears to be sitting on a corner or open wall end (only one side connects to a " + materialWord + " wall).",
                            "Move the controller off the corner onto a flat wall face so it encloses the hollow interior properly."
                    ));
                }
            }

            // Check the floor block underneath the interior directly behind the controller (up to 3 blocks down)
            if (backIsEmpty) {
                boolean foundFloor = false;
                for (int dy = 1; dy <= 3; dy++) {
                    BlockPos floorProbe = backPos.below(dy);
                    BlockState floorState = level.getBlockState(floorProbe);
                    if (floorState.isAir()) {
                        continue;
                    }
                    String floorId = blockIdOf(floorState);
                    if (isValidTinkersFloor(floorId, isSmeltery)) {
                        foundFloor = true;
                    } else {
                        out.add(new DiagnosticFinding(
                                Severity.ERROR,
                                category,
                                "Invalid " + familyLabel + " floor block directly under the interior: " + floorId + ".",
                                "Replace the entire interior floor with solid " + materialWord + " Bricks/Stone (do NOT use Glass, Tanks, or plain Stone/Cobblestone in the floor)."
                        ));
                        foundFloor = true;
                    }
                    break;
                }
                if (!foundFloor) {
                    out.add(new DiagnosticFinding(
                            Severity.ERROR,
                            category,
                            "No solid " + materialWord + " floor detected beneath the hollow space behind the controller.",
                            "Build a complete rectangular floor of " + materialWord + " Bricks underneath the interior."
                    ));
                }
            }
        }

        // Scan neighborhood around controller for fuel tank, drain, mixed seared/scorched blocks, or misplaced tanks/glass in floor
        List<BlockPos> fuelTanks = new ArrayList<>();
        boolean hasDrain = false;
        boolean hasMixedBlocks = false;
        Set<String> suspectBlocks = new LinkedHashSet<>();

        int controllerY = controllerPos.getY();
        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = -2; dy <= 3; dy++) {
                for (int dz = -4; dz <= 4; dz++) {
                    BlockPos p = controllerPos.offset(dx, dy, dz);
                    BlockState st = level.getBlockState(p);
                    if (st.isAir()) {
                        continue;
                    }
                    String id = blockIdOf(st);
                    if (isTinkersFuelTank(id, isSmeltery)) {
                        fuelTanks.add(p);
                    }
                    if ((isSmeltery && (id.equals("tconstruct:seared_drain") || id.equals("tconstruct:seared_duct") || id.equals("tconstruct:seared_chute")))
                            || (!isSmeltery && (id.equals("tconstruct:scorched_drain") || id.equals("tconstruct:scorched_duct") || id.equals("tconstruct:scorched_chute")))) {
                        hasDrain = true;
                    }
                    if (isSmeltery && id.startsWith("tconstruct:scorched_")) {
                        hasMixedBlocks = true;
                    } else if (!isSmeltery && id.startsWith("tconstruct:seared_")) {
                        hasMixedBlocks = true;
                    }

                    // Flag tanks/glass sitting at floor level (controllerY - 1) when not formed
                    if (!formed && p.getY() == controllerY - 1 && (id.contains("glass") || id.contains("tank") || id.contains("gauge"))
                            && id.startsWith("tconstruct:")) {
                        suspectBlocks.add(id + " at floor level (y=" + p.getY() + ")");
                    }
                }
            }
        }

        if (hasMixedBlocks) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    category,
                    "Mixed Seared and Scorched Tinkers' blocks detected around the " + familyLabel + ".",
                    isSmeltery
                            ? "A Smeltery must use ONLY Seared blocks (never Scorched)."
                            : "A Foundry must use ONLY Scorched blocks (never Seared) and requires all 4 corner columns filled."
            ));
        }

        if (!suspectBlocks.isEmpty()) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    category,
                    "Possible floor placement error: " + String.join(", ", suspectBlocks) + ".",
                    "Tanks, gauges, and glass belong in the walls (same height as or above the controller), not in the floor layer."
            ));
        }

        if (fuelTanks.isEmpty()) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    category,
                    "No " + materialWord + " Fuel Tank or Fuel Gauge found in the " + familyLabel + " walls.",
                    "Place a " + materialWord + " Fuel Tank (or Fuel Gauge) in the wall next to the controller and fill it with Lava."
            ));
        } else {
            boolean anyFuelPresent = false;
            for (BlockPos tankPos : fuelTanks) {
                if (hasFluidInBlockEntity(level, tankPos)) {
                    anyFuelPresent = true;
                    break;
                }
            }
            if (!anyFuelPresent) {
                out.add(new DiagnosticFinding(
                        Severity.WARN,
                        category,
                        materialWord + " Fuel Tank found, but it is currently EMPTY (0 mB).",
                        "Right-click the tank with a Lava Bucket (or Blazing Blood) so the " + familyLabel + " can melt ores."
                ));
            }
        }

        if (!hasDrain) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    category,
                    "No " + materialWord + " Drain detected in the " + familyLabel + " walls.",
                    "Add a " + materialWord + " Drain with a Seared/Scorched Faucet above a Casting Table or Casting Basin to pour out molten metal."
            ));
        }

        if (!isSmeltery && !formed) {
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    category,
                    "Reminder for Tinkers' Foundry: unlike the Smeltery, a Foundry requires ALL 4 vertical corner columns to be filled with Scorched blocks.",
                    "Check all 4 corners of the Foundry walls and ensure no Seared blocks are mixed in."
            ));
        }
    }

    private static void checkFuelTankFluid(
            ServerLevel level,
            BlockPos tankPos,
            String tankId,
            String category,
            List<DiagnosticFinding> out
    ) {
        if (!hasFluidInBlockEntity(level, tankPos)) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    category,
                    "Fuel tank (" + tankId + ") underneath is EMPTY (0 mB).",
                    "Right-click it with a Lava Bucket to supply heat."
            ));
        }
    }

    private static void checkGenericMachineDiagnostics(
            BlockState state,
            String blockId,
            NbtSanitizer.BlockEntityInspection be,
            List<DiagnosticFinding> out
    ) {
        if (be == null) {
            return;
        }
        if (be.energy() != null && be.energy().capacity() > 0 && be.energy().stored() == 0 && be.energy().canReceive()) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "machine_power",
                    blockId + " has 0 / " + be.energy().capacity() + " FE stored.",
                    "Connect an RF generator (e.g., Thermal Dynamo, Mekanism Generator) via Pipez/Thermal/Ender IO energy cables."
            ));
        }
        if (!be.fluidTanks().isEmpty()) {
            boolean allEmpty = true;
            int totalCap = 0;
            for (NbtSanitizer.FluidTankSummary tank : be.fluidTanks()) {
                totalCap += tank.capacityMb();
                if (tank.amountMb() > 0) {
                    allEmpty = false;
                    break;
                }
            }
            if (allEmpty && totalCap > 0 && !blockId.startsWith("tconstruct:")) {
                out.add(new DiagnosticFinding(
                        Severity.INFO,
                        "machine_fluid",
                        blockId + " fluid tank(s) are currently empty (0 / " + totalCap + " mB).",
                        ""
                ));
            }
        }
        String activeProp = getPropertyValue(state, "active");
        if ("false".equalsIgnoreCase(activeProp)) {
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "machine_state",
                    blockId + " blockstate reports active=false.",
                    ""
            ));
        }
    }

    private static void checkArsNouveauDiagnostics(
            ServerLevel level,
            BlockPos targetPos,
            String blockId,
            List<DiagnosticFinding> out
    ) {
        if (blockId.equals("ars_nouveau:enchanting_apparatus")) {
            String belowId = blockIdOf(level.getBlockState(targetPos.below()));
            if (!belowId.equals("ars_nouveau:arcane_core")) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "ars_nouveau",
                        "Enchanting Apparatus has " + belowId + " below it instead of an Arcane Core.",
                        "Place an Arcane Core directly underneath the Enchanting Apparatus and surround it with Arcane Pedestals (and a filled Source Jar within 5 blocks for Source recipes)."
                ));
            }
        } else if (blockId.equals("ars_nouveau:imbuement_chamber")) {
            BlockPos jar = findNearestBlock(level, targetPos, 5, 2, "ars_nouveau:source_jar");
            if (jar == null) {
                out.add(new DiagnosticFinding(
                        Severity.INFO,
                        "ars_nouveau",
                        "No Source Jar detected within 5 blocks of the Imbuement Chamber.",
                        "Imbuement Chambers slowly generate passive Source for Source Gems, but placing a filled Source Jar nearby dramatically speeds up crafting."
                ));
            }
        }
    }

    private static void checkBotaniaDiagnostics(
            ServerLevel level,
            BlockPos targetPos,
            String blockId,
            List<DiagnosticFinding> out
    ) {
        if (blockId.equals("botania:terra_plate")) {
            // 3x3 checkerboard underneath: 5 Livingrock (center + 4 corners) and 4 Lapis Blocks (cardinal edges)
            int badLivingrock = 0;
            int badLapis = 0;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    String id = blockIdOf(level.getBlockState(targetPos.offset(dx, -1, dz)));
                    boolean isLapisSpot = (Math.abs(dx) + Math.abs(dz)) == 1;
                    if (isLapisSpot) {
                        if (!id.equals("minecraft:lapis_block")) {
                            badLapis++;
                        }
                    } else {
                        if (!id.equals("botania:livingrock")) {
                            badLivingrock++;
                        }
                    }
                }
            }
            if (badLivingrock > 0 || badLapis > 0) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "botania_terra_plate",
                        "Terrestrial Agglomeration Plate 3x3 base is incomplete (" + badLivingrock + " Livingrock and " + badLapis + " Lapis Block spots wrong).",
                        "Build a 3x3 checkerboard directly under the plate: Livingrock in the center + 4 corners, and Lapis Lazuli Blocks on the 4 cardinal sides."
                ));
            }
        }
    }

    private static void checkRefinedStorageDiagnostics(
            ServerLevel level,
            BlockPos targetPos,
            String blockId,
            NbtSanitizer.BlockEntityInspection be,
            List<DiagnosticFinding> out
    ) {
        if (!blockId.startsWith("refinedstorage:")) {
            return;
        }
        if (blockId.contains("grid") || blockId.equals("refinedstorage:disk_drive") || blockId.equals("refinedstorage:crafter")) {
            BlockPos controller = findNearestBlock(level, targetPos, 5, 3, "refinedstorage:controller");
            if (controller == null && (be == null || be.energy() == null)) {
                out.add(new DiagnosticFinding(
                        Severity.INFO,
                        "refined_storage",
                        "No Refined Storage Controller seen within 5 blocks of " + blockId + ".",
                        "Every Refined Storage network needs exactly one powered Controller connected by Refined Storage Cables (not Create/AE2)."
                ));
            }
        }
    }

    private static boolean hasFluidInBlockEntity(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) {
            return false;
        }
        final boolean[] hasFluid = new boolean[]{false};
        try {
            be.getCapability(ForgeCapabilities.FLUID_HANDLER).ifPresent(handler -> {
                for (int i = 0; i < handler.getTanks(); i++) {
                    FluidStack fs = handler.getFluidInTank(i);
                    if (!fs.isEmpty() && fs.getAmount() > 0) {
                        hasFluid[0] = true;
                        break;
                    }
                }
            });
        } catch (Throwable ignored) {
        }
        if (hasFluid[0]) {
            return true;
        }
        // Fallback NBT check for Tinkers' tank tag {tank: {Amount: ...}}
        try {
            var tag = be.saveWithoutMetadata();
            if (tag.contains("tank") && tag.getCompound("tank").getInt("Amount") > 0) {
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static BlockPos findNearestBlock(ServerLevel level, BlockPos center, int rHoriz, int rVert, String targetId) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int dx = -rHoriz; dx <= rHoriz; dx++) {
            for (int dy = -rVert; dy <= rVert; dy++) {
                for (int dz = -rHoriz; dz <= rHoriz; dz++) {
                    BlockPos p = center.offset(dx, dy, dz);
                    if (targetId.equals(blockIdOf(level.getBlockState(p)))) {
                        double dist = p.distSqr(center);
                        if (dist < bestDist) {
                            bestDist = dist;
                            best = p;
                        }
                    }
                }
            }
        }
        return best;
    }

    private static boolean isTinkersFuelTank(String id, boolean isSmeltery) {
        if (isSmeltery) {
            return id.equals("tconstruct:seared_fuel_tank")
                    || id.equals("tconstruct:seared_fuel_gauge")
                    || id.equals("tconstruct:seared_ingot_tank")
                    || id.equals("tconstruct:seared_ingot_gauge");
        }
        return id.equals("tconstruct:scorched_fuel_tank")
                || id.equals("tconstruct:scorched_fuel_gauge")
                || id.equals("tconstruct:scorched_ingot_tank")
                || id.equals("tconstruct:scorched_ingot_gauge");
    }

    private static boolean isValidTinkersWall(String id, boolean isSmeltery) {
        if (isSmeltery) {
            return id.startsWith("tconstruct:seared_") || id.equals("tconstruct:smeltery_controller");
        }
        return id.startsWith("tconstruct:scorched_") || id.equals("tconstruct:foundry_controller");
    }

    private static boolean isValidTinkersFloor(String id, boolean isSmeltery) {
        if (!isValidTinkersWall(id, isSmeltery)) {
            return false;
        }
        // Glass, tanks, gauges, lanterns, and controllers are NOT valid Smeltery/Foundry floor blocks
        return !id.contains("glass")
                && !id.contains("tank")
                && !id.contains("gauge")
                && !id.contains("lantern")
                && !id.contains("controller");
    }

    private static String getPropertyValue(BlockState state, String propName) {
        for (Property<?> prop : state.getProperties()) {
            if (prop.getName().equals(propName)) {
                return String.valueOf(state.getValue(prop));
            }
        }
        return null;
    }

    private static String blockIdOf(BlockState state) {
        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        return key != null ? key.toString() : "unknown";
    }

    private static int inferFallbackItemOrBlockTier(String id) {
        if (id == null || id.isBlank()) {
            return 0;
        }
        // Tier 1 stations & iron gear
        if (id.equals("tconstruct:seared_melter")
                || id.equals("tconstruct:smeltery_controller")
                || id.equals("irons_spellbooks:scroll_forge")
                || id.equals("irons_spellbooks:inscription_table")
                || id.equals("irons_spellbooks:arcane_anvil")
                || id.equals("irons_spellbooks:alchemist_cauldron")
                || id.equals("irons_spellbooks:copper_spell_book")
                || id.equals("irons_spellbooks:iron_spell_book")
                || id.equals("ars_nouveau:novice_spell_book")
                || id.equals("ars_nouveau:imbuement_chamber")
                || id.equals("ars_nouveau:enchanting_apparatus")
                || id.equals("ars_nouveau:scribes_table")
                || id.startsWith("waystones:")
                || id.startsWith("minecraft:iron_pickaxe")
                || id.startsWith("minecraft:iron_sword")
                || id.startsWith("minecraft:iron_axe")
                || id.startsWith("minecraft:iron_shovel")
                || id.startsWith("minecraft:iron_hoe")
                || id.startsWith("minecraft:iron_helmet")
                || id.startsWith("minecraft:iron_chestplate")
                || id.startsWith("minecraft:iron_leggings")
                || id.startsWith("minecraft:iron_boots")) {
            return 1;
        }
        // Tier 2 diamond gear, Thermal machines, Ars apprentice, Botania Runic/Terrasteel
        if (id.startsWith("minecraft:diamond_pickaxe")
                || id.startsWith("minecraft:diamond_sword")
                || id.startsWith("minecraft:diamond_axe")
                || id.startsWith("minecraft:diamond_shovel")
                || id.startsWith("minecraft:diamond_hoe")
                || id.startsWith("minecraft:diamond_helmet")
                || id.startsWith("minecraft:diamond_chestplate")
                || id.startsWith("minecraft:diamond_leggings")
                || id.startsWith("minecraft:diamond_boots")
                || id.equals("ars_nouveau:apprentice_spell_book")
                || id.equals("ars_nouveau:storage_lectern")
                || id.equals("irons_spellbooks:gold_spell_book")
                || id.equals("irons_spellbooks:diamond_spell_book")
                || id.equals("botania:runic_altar")
                || id.equals("botania:terra_plate")
                || id.startsWith("thermal:machine_")) {
            return 2;
        }
        // Tier 3 Netherite, Foundry, Refined Storage, Ender IO, Industrial Foregoing, Occultism, Malum
        if (id.startsWith("minecraft:netherite_")
                || id.equals("tconstruct:foundry_controller")
                || id.equals("tconstruct:scorched_alloyer")
                || id.equals("irons_spellbooks:blaze_spell_book")
                || id.equals("irons_spellbooks:necronomicon_spell_book")
                || id.startsWith("refinedstorage:")
                || id.equals("enderio:alloy_smelter")
                || id.equals("enderio:powered_spawner")
                || id.startsWith("industrialforegoing:machine_frame")
                || id.equals("occultism:storage_controller")
                || id.equals("occultism:dimensional_mineshaft")
                || id.equals("malum:spirit_altar")) {
            return 3;
        }
        // Tier 4 Mekanism, Archmage spellbooks
        if (id.equals("irons_spellbooks:netherite_spell_book")
                || id.equals("irons_spellbooks:dragonskin_spell_book")
                || id.equals("ars_nouveau:archmage_spell_book")
                || id.startsWith("mekanism:")
                || id.startsWith("mekanismgenerators:")) {
            return 4;
        }
        return 0;
    }

    private static String tierStageId(int tier) {
        return switch (tier) {
            case 1 -> "tier_1_frontier";
            case 2 -> "tier_2_sky_and_steel";
            case 3 -> "tier_3_scorched_depths";
            case 4 -> "tier_4_void_mastery";
            case 5 -> "tier_5_convergence";
            default -> "tier_0_homestead";
        };
    }

    private static String unlockHintForTier(int tier) {
        return switch (tier) {
            case 1 -> "Craft and right-click the Guild Initiation Seal (synota:guild_initiation_seal) in Tier 0 to unlock Tier 1.";
            case 2 -> "Defeat a Tier 1 Frontier Guardian (Ferrous Wroughtnaut, Frostmaw, Umvuthi, or Void Blossom) and claim the Frontier Boss Trophy.";
            case 3 -> "Defeat the Aether Sun Spirit in Tier 2 and claim the Sun Spirit Trophy to unlock Tier 3 & unseal the Nether.";
            case 4 -> "Defeat Netherite Monstrosity or Ignis AND unlock Tech III or Magic III Proof to claim the Nether Lord Trophy & unseal The End.";
            case 5 -> "Defeat 2+ Tier 4 Cataclysm Guardians + Tech IV or Magic IV Proof to unlock Tier 5 Convergence.";
            default -> "Check your Questbook (N) for the next Frontier Guild milestone.";
        };
    }
}
