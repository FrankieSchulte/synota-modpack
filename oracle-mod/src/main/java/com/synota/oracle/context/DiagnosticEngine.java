package com.synota.oracle.context;

import com.synota.oracle.context.WorldContextSnapshot.DiagnosticFinding;
import com.synota.oracle.context.WorldContextSnapshot.Severity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Lightweight deterministic pre-checks run server-side before invoking the AI backend.
 * Flags concrete issues across Tinkers' Construct, Synota stage locks, Botania (Terra Plate,
 * Runic Altar, Alfheim Portal), Occultism (Pentacle/Chalk/Bowls), Malum (Spirit Altar/Pedestals),
 * Forbidden & Arcanus (Hephaestus Forge), Refined Storage (Controller FE/Disk Drive/Cables),
 * Ender IO (Capacitor/Soul), Mekanism (Infuser/Reactor/Turbine/SPS/Miner/Cardboard Box),
 * Blood Magic (Blood Altar tier/runes/LP), Hexerei (Mixing Cauldron heat/fluid),
 * Deeper & Darker (Otherside portal Sculk Veins & Heart of the Deep), Ars Nouveau,
 * and generic FE/fluid machines.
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

    /**
     * Non-X-ray fallback ore tier table (supplements #synota:tier_*_ores data tags so standalone
     * worlds and newly added Wave 2 Terramity / Skarrier Mobs ores are always protected).
     */
    private static final Map<String, Integer> FALLBACK_ORE_TIERS = Map.ofEntries(
            // Tier 1 Overworld
            Map.entry("minecraft:iron_ore", 1),
            Map.entry("minecraft:deepslate_iron_ore", 1),
            Map.entry("thermal:tin_ore", 1),
            Map.entry("thermal:deepslate_tin_ore", 1),
            Map.entry("thermal:silver_ore", 1),
            Map.entry("thermal:deepslate_silver_ore", 1),
            Map.entry("thermal:lead_ore", 1),
            Map.entry("thermal:deepslate_lead_ore", 1),
            // Tier 2 Overworld & Aether
            Map.entry("minecraft:diamond_ore", 2),
            Map.entry("minecraft:deepslate_diamond_ore", 2),
            Map.entry("minecraft:emerald_ore", 2),
            Map.entry("minecraft:deepslate_emerald_ore", 2),
            Map.entry("thermal:nickel_ore", 2),
            Map.entry("thermal:deepslate_nickel_ore", 2),
            Map.entry("aether:ambrosium_ore", 2),
            Map.entry("aether:zanite_ore", 2),
            Map.entry("aether:gravitite_ore", 2),
            // Tier 3 Nether & Phase 3 Magic Ores
            Map.entry("minecraft:ancient_debris", 3),
            Map.entry("tconstruct:cobalt_ore", 3),
            Map.entry("occultism:iesnium_ore", 3),
            Map.entry("malum:soulstone_ore", 3),
            Map.entry("malum:deepslate_soulstone_ore", 3),
            Map.entry("malum:brilliant_stone", 3),
            Map.entry("malum:brilliant_deepslate", 3),
            Map.entry("malum:cthonic_gold_ore", 3),
            Map.entry("malum:blazing_quartz_ore", 3),
            Map.entry("malum:natural_quartz_ore", 3),
            Map.entry("malum:deepslate_quartz_ore", 3),
            Map.entry("forbidden_arcanus:arcane_crystal_ore", 3),
            Map.entry("forbidden_arcanus:deepslate_arcane_crystal_ore", 3),
            Map.entry("forbidden_arcanus:xpetrified_ore", 3),
            Map.entry("forbidden_arcanus:stella_arcanum", 3),
            // Wave 2 — Terramity (all 18 JAR-verified ores, Tiers 2–4)
            Map.entry("terramity:sapphire_ore", 2),
            Map.entry("terramity:deepslate_sapphire_ore", 2),
            Map.entry("terramity:topaz_ore", 2),
            Map.entry("terramity:deepslate_topaz_ore", 2),
            Map.entry("terramity:deepslate_dimlite_ore", 2),
            Map.entry("terramity:deepslate_iridescent_ore", 3),
            Map.entry("terramity:deepslate_iridium_ore", 3),
            Map.entry("terramity:gaianite_cluster_ore", 3),
            Map.entry("terramity:nether_ruby_ore", 3),
            Map.entry("terramity:igneo_ruby_ore", 3),
            Map.entry("terramity:nether_iridium_ore", 3),
            Map.entry("terramity:daemonium_ore", 3),
            Map.entry("terramity:end_onyx_ore", 4),
            Map.entry("terramity:end_iridium_ore", 4),
            Map.entry("terramity:cosmic_ore", 4),
            Map.entry("terramity:profaned_ore", 4),
            Map.entry("terramity:bedrock_black_matter_ore", 5),
            Map.entry("terramity:decayed_black_matter_ore", 5),
            // Wave 2 — Skarrier Mobs (all 8 JAR-verified wrong_deepslate_ore_* blocks)
            Map.entry("skarrier_mobs:wrong_deepslate_ore_gold", 2),
            Map.entry("skarrier_mobs:tangled_wrong_deepslate_ore_gold", 2),
            Map.entry("skarrier_mobs:wrong_deepslate_ore_diamond", 2),
            Map.entry("skarrier_mobs:tangled_wrong_deepslate_ore_diamond", 2),
            Map.entry("skarrier_mobs:wrong_deepslate_ore_emerald", 2),
            Map.entry("skarrier_mobs:tangled_wrong_deepslate_ore_emerald", 2),
            Map.entry("skarrier_mobs:wrong_deepslate_ore_invulnerite", 3),
            Map.entry("skarrier_mobs:tangled_wrong_deepslate_ore_invulnerite", 3),
            // Phase 4 — Mekanism Preview Ores
            Map.entry("mekanism:osmium_ore", 4),
            Map.entry("mekanism:deepslate_osmium_ore", 4),
            Map.entry("mekanism:uranium_ore", 4),
            Map.entry("mekanism:deepslate_uranium_ore", 4),
            Map.entry("mekanism:fluorite_ore", 4),
            Map.entry("mekanism:deepslate_fluorite_ore", 4),
            // Wave 4b — Deep Aether, Aether Redux & Blood Magic Dungeon Ores
            Map.entry("deep_aether:skyjade_ore", 2),
            Map.entry("aether_redux:veridium_ore", 2),
            Map.entry("bloodmagic:dungeon_ore", 4)
    );

    private static final Set<String> ENDERIO_CAPACITOR_MACHINES = Set.of(
            "enderio:alloy_smelter",
            "enderio:sag_mill",
            "enderio:slice_and_splice",
            "enderio:soul_binder",
            "enderio:powered_spawner",
            "enderio:stirling_generator",
            "enderio:crafter",
            "enderio:enchanter",
            "enderio:painting_machine"
    );

    private static final Set<String> MEKANISM_CARDBOARD_BLACKLIST_MODS = Set.of(
            "waystones",
            "shippingbin",
            "bountiful",
            "lightmanscurrency",
            "lootr"
    );

    private static final Set<String> MEKANISM_CARDBOARD_BLACKLIST_BLOCKS = Set.of(
            "minecraft:spawner",
            "aether:sun_altar",
            "bloodmagic:altar",
            "hexerei:mixing_cauldron",
            "forbidden_arcanus:hephaestus_forge",
            "malum:spirit_altar",
            "occultism:golden_sacrificial_bowl",
            "cataclysm:altar_of_abyss",
            "cataclysm:altar_of_amethyst",
            "cataclysm:altar_of_fire",
            "cataclysm:altar_of_void",
            "cataclysm:boss_respawner",
            "cataclysm:cursed_tombstone"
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
            List<CuriosInspector.EquippedCurio> curios,
            List<WorldContextSnapshot.StatusEffectSummary> activeEffects,
            List<String> hotbarAndKeyItems,
            BlockPos targetPos,
            BlockState targetState,
            String targetBlockId,
            NbtSanitizer.BlockEntityInspection targetBe
    ) {
        List<DiagnosticFinding> findings = new ArrayList<>();

        // 1. Stage-lock checks on held items, player Curios/effects/trophies & target block
        checkHeldItemGate(stages, mainhand, "mainhand", findings);
        checkHeldItemGate(stages, offhand, "offhand", findings);
        checkPlayerGearAndStatusDiagnostics(stages, curios, activeEffects, hotbarAndKeyItems, findings);
        if (targetPos != null && targetState != null && targetBlockId != null) {
            checkTargetBlockGate(stages, targetBlockId, findings);
            checkTinkersDiagnostics(level, targetPos, targetState, targetBlockId, findings);
            checkArsNouveauDiagnostics(level, targetPos, targetBlockId, findings);
            checkBotaniaDiagnostics(level, targetPos, targetState, targetBlockId, findings);
            checkOccultismDiagnostics(level, targetPos, targetBlockId, findings);
            checkMalumDiagnostics(level, targetPos, targetBlockId, findings);
            checkForbiddenArcanusDiagnostics(level, targetPos, targetBlockId, mainhand, offhand, findings);
            checkRefinedStorageDiagnostics(level, targetPos, targetBlockId, targetBe, findings);
            checkEnderIoDiagnostics(level, targetPos, targetBlockId, targetBe, findings);
            checkMekanismDiagnostics(level, targetPos, targetState, targetBlockId, targetBe, mainhand, offhand, findings);
            checkBloodMagicDiagnostics(level, targetPos, targetBlockId, targetBe, findings);
            checkHexereiDiagnostics(level, targetPos, targetBlockId, targetBe, findings);
            checkDeeperDarkerDiagnostics(level, stages, targetPos, targetBlockId, mainhand, offhand, hotbarAndKeyItems, findings);
            checkGenericMachineDiagnostics(targetState, targetBlockId, targetBe, findings);
        } else {
            checkCardboardBoxHeldOnly(mainhand, offhand, findings);
            checkDeeperDarkerHeldOnly(stages, mainhand, offhand, findings);
        }

        return List.copyOf(findings);
    }

    private static void checkPlayerGearAndStatusDiagnostics(
            StageInspector.StageProfile stages,
            List<CuriosInspector.EquippedCurio> curios,
            List<WorldContextSnapshot.StatusEffectSummary> activeEffects,
            List<String> hotbarAndKeyItems,
            List<DiagnosticFinding> out
    ) {
        // Curios checks (e.g., Enigmatic Legacy Ring of the Seven Curses!)
        if (curios != null) {
            for (CuriosInspector.EquippedCurio curio : curios) {
                if ("enigmaticlegacy:cursed_ring".equals(curio.itemId())) {
                    out.add(new DiagnosticFinding(
                            Severity.INFO,
                            "curios_cursed_ring",
                            "Player has Enigmatic Legacy's Ring of the Seven Curses equipped (doubles incoming damage, makes neutral mobs hostile, fire burns endlessly, etc.).",
                            "Keep in mind the Ring of the Seven Curses is permanent unless removed with a Curse-cleansing method or admin command."
                    ));
                    break;
                }
            }
        }

        // Active harmful status effects (e.g., Mekanism Radiation!)
        if (activeEffects != null) {
            for (WorldContextSnapshot.StatusEffectSummary eff : activeEffects) {
                String idLower = eff.effectId().toLowerCase(Locale.ROOT);
                if (idLower.contains("radiation")) {
                    out.add(new DiagnosticFinding(
                            Severity.ERROR,
                            "mekanism_radiation",
                            "Player is suffering from active Radiation (" + eff.compactLabel() + ")!",
                            "Move away from any broken radioactive pipe/barrel/reactor, wear a Hazmat Suit or MekaSuit with Radiation Shielding Units, and wait for radiation to decay."
                    ));
                }
            }
        }

        // Unclaimed progression seal / boss trophy reminder sitting in hotbar or inventory
        if (hotbarAndKeyItems != null) {
            String joined = String.join(" ", hotbarAndKeyItems);
            if (stages.partyTier() == 0 && joined.contains("synota:guild_initiation_seal")) {
                out.add(new DiagnosticFinding(
                        Severity.INFO,
                        "progression_unclaimed",
                        "Player is carrying synota:guild_initiation_seal while still at Party Tier 0!",
                        "Right-click the Guild Initiation Seal to unlock Tier 1: The Frontier & Forges for your party (it stays soulbound so you can also claim the Questbook capstone)."
                ));
            } else if (stages.partyTier() == 1 && joined.contains("synota:frontier_boss_trophy")) {
                out.add(new DiagnosticFinding(
                        Severity.INFO,
                        "progression_unclaimed",
                        "Player is carrying synota:frontier_boss_trophy while still at Party Tier 1!",
                        "Right-click the Frontier Boss Trophy (or turn it in via Questbook N) to unlock Tier 2: Sky & Steel, The Aether, and +1 Curios slot."
                ));
            } else if (stages.partyTier() == 2 && joined.contains("synota:sun_spirit_trophy")) {
                out.add(new DiagnosticFinding(
                        Severity.INFO,
                        "progression_unclaimed",
                        "Player is carrying synota:sun_spirit_trophy while still at Party Tier 2!",
                        "Right-click the Sun Spirit Trophy to unlock Tier 3: Scorched Depths, unseal the Nether, and gain +1 Curios slot."
                ));
            } else if (stages.partyTier() == 3 && joined.contains("synota:nether_lord_trophy")) {
                out.add(new DiagnosticFinding(
                        Severity.INFO,
                        "progression_unclaimed",
                        "Player is carrying synota:nether_lord_trophy while still at Party Tier 3!",
                        "Right-click the Nether Lord Trophy (requires Tech III or Magic III Proof) to unlock Tier 4: Void & Mastery and unseal The End."
                ));
            }
        }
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

    // -------------------------------------------------------------------------
    // Tinkers' Construct: Seared Melter, Smeltery & Foundry
    // -------------------------------------------------------------------------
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

    // -------------------------------------------------------------------------
    // Ars Nouveau: Enchanting Apparatus & Imbuement Chamber
    // -------------------------------------------------------------------------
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

    // -------------------------------------------------------------------------
    // Botania: Terrestrial Agglomeration Plate, Runic Altar & Portal to Alfheim
    // -------------------------------------------------------------------------
    private static void checkBotaniaDiagnostics(
            ServerLevel level,
            BlockPos targetPos,
            BlockState targetState,
            String blockId,
            List<DiagnosticFinding> out
    ) {
        if (!blockId.startsWith("botania:")) {
            return;
        }

        if (blockId.equals("botania:terra_plate")) {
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
            return;
        }

        if (blockId.equals("botania:runic_altar")) {
            // Check for a Mana Spreader within 7 blocks
            boolean foundSpreader = false;
            boolean foundNonEmptyPool = false;
            int poolCount = 0;
            for (int dx = -7; dx <= 7; dx++) {
                for (int dy = -3; dy <= 3; dy++) {
                    for (int dz = -7; dz <= 7; dz++) {
                        BlockPos p = targetPos.offset(dx, dy, dz);
                        String id = blockIdOf(level.getBlockState(p));
                        if (id.startsWith("botania:") && id.contains("spreader")) {
                            foundSpreader = true;
                        } else if (id.startsWith("botania:") && id.contains("pool")) {
                            poolCount++;
                            if (readIntNbt(level, p, "mana") > 0) {
                                foundNonEmptyPool = true;
                            }
                        }
                    }
                }
            }
            if (!foundSpreader) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "botania_runic_altar",
                        "No Botania Mana Spreader detected within 7 blocks of the Runic Altar.",
                        "Place a Mana Spreader next to a Mana Pool and bind it to the Runic Altar using a Wand of the Forest (sneak-right-click Spreader, then sneak-right-click Runic Altar)."
                ));
            } else if (poolCount > 0 && !foundNonEmptyPool) {
                out.add(new DiagnosticFinding(
                        Severity.WARN,
                        "botania_runic_altar",
                        "Nearby Botania Mana Pool(s) are currently EMPTY (0 Mana).",
                        "Generate Mana with generating flora (e.g., Endoflame burning coal/charcoal) into the Mana Pool feeding your Spreader."
                ));
            }

            // Inspect Runic Altar charge progress from NBT
            BlockEntity be = level.getBlockEntity(targetPos);
            if (be != null) {
                CompoundTag tag = safeSaveNbt(be);
                int mana = tag.getInt("mana");
                int manaToGet = tag.getInt("manaToGet");
                if (manaToGet > 0 && mana >= manaToGet) {
                    out.add(new DiagnosticFinding(
                            Severity.INFO,
                            "botania_runic_altar",
                            "Runic Altar is FULLY CHARGED (" + mana + "/" + manaToGet + " Mana) and waiting to finish!",
                            "Drop 1 Livingrock onto the Runic Altar, then right-click the altar with a Wand of the Forest to craft the rune."
                    ));
                } else if (manaToGet > 0) {
                    out.add(new DiagnosticFinding(
                            Severity.INFO,
                            "botania_runic_altar",
                            "Runic Altar recipe in progress: " + mana + "/" + manaToGet + " Mana received.",
                            "Keep sending Mana via a bound Mana Spreader until the progress circle completes, then drop Livingrock and right-click with a Wand of the Forest."
                    ));
                }
            }
            return;
        }

        if (blockId.equals("botania:alfheim_portal") || blockId.equals("botania:natura_pylon")) {
            BlockPos corePos = blockId.equals("botania:alfheim_portal")
                    ? targetPos
                    : findNearestBlock(level, targetPos, 11, 4, "botania:alfheim_portal");
            if (corePos == null) {
                if (blockId.equals("botania:natura_pylon")) {
                    String underId = blockIdOf(level.getBlockState(targetPos.below()));
                    if (!underId.startsWith("botania:") || !underId.contains("pool")) {
                        out.add(new DiagnosticFinding(
                                Severity.ERROR,
                                "botania_alfheim",
                                "Natura Pylon sits on " + underId + " instead of a Botania Mana Pool.",
                                "Place each Natura Pylon directly on top of a Mana Pool (within 11 blocks of the Elven Gateway Core)."
                        ));
                    }
                }
                return;
            }

            BlockState coreState = level.getBlockState(corePos);
            String portalState = getPropertyValue(coreState, "state");
            boolean isOpen = portalState != null && !portalState.equalsIgnoreCase("off");

            // Check both candidate 5x5 vertical ring planes (XY vs ZY) centered at corePos (bottom-center of 5x5)
            AlfheimFrameCheck xy = checkAlfheimFrame(level, corePos, true);
            AlfheimFrameCheck zy = checkAlfheimFrame(level, corePos, false);
            AlfheimFrameCheck best = (xy.score() >= zy.score()) ? xy : zy;

            if (best.missingLivingwood > 0) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "botania_alfheim",
                        "Alfheim Portal 5x5 Livingwood frame is incomplete (" + best.missingLivingwood + " frame block(s) missing or wrong).",
                        "Build a 5x5 vertical ring around the Elven Gateway Core (bottom-center) using Livingwood Logs (corners optional) with at least 3 Glimmering Livingwood blocks on the sides/top."
                ));
            }
            if (best.glimmeringCount < 3) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "botania_alfheim",
                        "Alfheim Portal frame has only " + best.glimmeringCount + "/3 Glimmering Livingwood blocks.",
                        "Place at least 3 Glimmering Livingwood (e.g., center-left, center-right, and top-center of the 5x5 Livingwood frame)."
                ));
            }
            if (best.interiorBlocked > 0 && !isOpen) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "botania_alfheim",
                        "The 3x3 interior space of the Alfheim Portal has " + best.interiorBlocked + " obstructing block(s).",
                        "Clear all blocks inside the 3x3 portal opening."
                ));
            }

            // Scan 11x5x11 around Elven Gateway Core for Natura Pylons on Mana Pools
            int totalPylons = 0;
            int validPylonsOnPools = 0;
            int totalManaInPylonPools = 0;
            int emptyPylonPools = 0;
            for (int dx = -11; dx <= 11; dx++) {
                for (int dy = -2; dy <= 3; dy++) {
                    for (int dz = -11; dz <= 11; dz++) {
                        BlockPos p = corePos.offset(dx, dy, dz);
                        if (blockIdOf(level.getBlockState(p)).equals("botania:natura_pylon")) {
                            totalPylons++;
                            BlockPos poolPos = p.below();
                            String underId = blockIdOf(level.getBlockState(poolPos));
                            if (underId.startsWith("botania:") && underId.contains("pool")) {
                                validPylonsOnPools++;
                                int poolMana = readIntNbt(level, poolPos, "mana");
                                totalManaInPylonPools += poolMana;
                                if (poolMana <= 0) {
                                    emptyPylonPools++;
                                }
                            }
                        }
                    }
                }
            }

            if (validPylonsOnPools < 2) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "botania_alfheim",
                        "Found " + validPylonsOnPools + "/2 Natura Pylons sitting directly on Mana Pools within 11 blocks (total pylons seen: " + totalPylons + ").",
                        "Place at least 2 Natura Pylons directly on top of Mana Pools within 11 blocks of the Elven Gateway Core."
                ));
            } else if (!isOpen && totalManaInPylonPools < 150_000) {
                out.add(new DiagnosticFinding(
                        Severity.WARN,
                        "botania_alfheim",
                        "Natura Pylon Mana Pools hold only " + totalManaInPylonPools + " total Mana (" + emptyPylonPools + " empty); opening the Alfheim Portal requires ~150,000+ Mana across the pools.",
                        "Charge the Mana Pools under both Natura Pylons before activating the Elven Gateway Core with a Wand of the Forest."
                ));
            } else if (!isOpen && best.missingLivingwood == 0 && best.glimmeringCount >= 3 && best.interiorBlocked == 0) {
                out.add(new DiagnosticFinding(
                        Severity.INFO,
                        "botania_alfheim",
                        "Alfheim Portal frame and Natura Pylons look valid, and portal state is currently OFF.",
                        "Right-click the Elven Gateway Core with a Wand of the Forest to open the Portal to Alfheim."
                ));
            }
        }
    }

    private record AlfheimFrameCheck(int missingLivingwood, int glimmeringCount, int interiorBlocked) {
        int score() {
            return (12 - missingLivingwood) * 3 + Math.min(glimmeringCount, 3) * 4 - interiorBlocked * 2;
        }
    }

    private static AlfheimFrameCheck checkAlfheimFrame(ServerLevel level, BlockPos corePos, boolean alongX) {
        int missing = 0;
        int glimmering = 0;
        int blocked = 0;

        // 5x5 ring: horiz in [-2..2], dy in [0..4] (core is at (0,0), 4 corners optional)
        for (int h = -2; h <= 2; h++) {
            for (int dy = 0; dy <= 4; dy++) {
                if (h == 0 && dy == 0) {
                    continue; // core itself
                }
                boolean isHorizEdge = Math.abs(h) == 2;
                boolean isVertEdge = (dy == 0 || dy == 4);
                if (isHorizEdge && isVertEdge) {
                    continue; // corners are optional in Botania Alfheim portal
                }
                BlockPos p = alongX ? corePos.offset(h, dy, 0) : corePos.offset(0, dy, h);
                BlockState st = level.getBlockState(p);
                String id = blockIdOf(st);

                if (isHorizEdge || isVertEdge) {
                    boolean isGlimmering = id.startsWith("botania:") && id.contains("glimmering") && id.contains("livingwood");
                    boolean isLivingwood = id.startsWith("botania:") && id.contains("livingwood")
                            && !id.contains("planks") && !id.contains("stairs") && !id.contains("slab") && !id.contains("wall");
                    if (isGlimmering) {
                        glimmering++;
                    } else if (!isLivingwood) {
                        missing++;
                    }
                } else {
                    if (!st.isAir() && !id.equals("botania:alfheim_portal")) {
                        blocked++;
                    }
                }
            }
        }
        return new AlfheimFrameCheck(missing, glimmering, blocked);
    }

    // -------------------------------------------------------------------------
    // Occultism: Pentacles, Chalk Glyphs, Golden & Regular Sacrificial Bowls
    // -------------------------------------------------------------------------
    private static void checkOccultismDiagnostics(
            ServerLevel level,
            BlockPos targetPos,
            String blockId,
            List<DiagnosticFinding> out
    ) {
        if (!blockId.startsWith("occultism:")) {
            return;
        }

        if (blockId.equals("occultism:storage_controller")) {
            int stabilizers = 0;
            for (int dx = -5; dx <= 5; dx++) {
                for (int dy = -2; dy <= 5; dy++) {
                    for (int dz = -5; dz <= 5; dz++) {
                        String id = blockIdOf(level.getBlockState(targetPos.offset(dx, dy, dz)));
                        if (id.startsWith("occultism:storage_stabilizer")) {
                            stabilizers++;
                        }
                    }
                }
            }
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "occultism_storage",
                    "Occultism Dimensional Storage Actuator detected with " + stabilizers + " Storage Stabilizer(s) within 5 blocks.",
                    stabilizers == 0
                            ? "Base actuator works immediately; place Storage Stabilizers facing the Dimensional Matrix above it later to expand capacity."
                            : "Ensure each Storage Stabilizer faces directly toward the Dimensional Matrix block above the Storage Actuator."
            ));
            return;
        }

        boolean isPentaclePiece = blockId.equals("occultism:golden_sacrificial_bowl")
                || blockId.equals("occultism:sacrificial_bowl")
                || blockId.startsWith("occultism:chalk_glyph");
        if (!isPentaclePiece) {
            return;
        }

        BlockPos goldenBowlPos = blockId.equals("occultism:golden_sacrificial_bowl")
                ? targetPos
                : findNearestBlock(level, targetPos, 6, 2, "occultism:golden_sacrificial_bowl");
        if (goldenBowlPos == null) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "occultism_pentacle",
                    "No Golden Sacrificial Bowl found within 6 blocks.",
                    "Place an Occultism Golden Sacrificial Bowl in the exact center of the pentacle to start rituals."
            ));
            return;
        }

        // Scan 11x3x11 around the Golden Sacrificial Bowl for chalk glyphs, bowls, candles, skulls, crystals
        Map<String, Integer> chalkByColor = new LinkedHashMap<>();
        int totalChalk = 0;
        int regularBowls = 0;
        int bowlsWithItems = 0;
        int candles = 0;
        int skulls = 0;
        int crystals = 0;

        for (int dx = -6; dx <= 6; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -6; dz <= 6; dz++) {
                    BlockPos p = goldenBowlPos.offset(dx, dy, dz);
                    BlockState st = level.getBlockState(p);
                    if (st.isAir()) {
                        continue;
                    }
                    String id = blockIdOf(st);
                    if (dy == 0 && id.startsWith("occultism:chalk_glyph")) {
                        totalChalk++;
                        String color = id.replace("occultism:chalk_glyph_", "").replace("occultism:chalk_glyph", "default");
                        chalkByColor.merge(color, 1, Integer::sum);
                    } else if (id.equals("occultism:sacrificial_bowl")) {
                        regularBowls++;
                        if (hasAnyItemInBlockEntity(level, p)) {
                            bowlsWithItems++;
                        }
                    } else if (id.contains("candle")) {
                        candles++;
                    } else if (id.contains("skull") || id.contains("head")) {
                        skulls++;
                    } else if (id.equals("occultism:spirit_attuned_crystal")) {
                        crystals++;
                    }
                }
            }
        }

        if (totalChalk == 0) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "occultism_pentacle",
                    "No Occultism chalk glyphs detected on the pentacle plane around the Golden Sacrificial Bowl.",
                    "Open the Dictionary of Spirits, select your pentacle, click the eye icon to project the multiblock guide, and draw every glyph with the matching Chalk."
            ));
        } else {
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "occultism_pentacle",
                    "Pentacle scan around Golden Sacrificial Bowl: " + totalChalk + " chalk glyph(s) " + chalkByColor
                            + ", " + regularBowls + " Sacrificial Bowl(s) (" + bowlsWithItems + " holding items)"
                            + ", " + candles + " candle(s), " + skulls + " skull(s), " + crystals + " Spirit Attuned Crystal(s).",
                    "If a ritual won't start, click the preview eye in the Dictionary of Spirits to verify every chalk color/position and required candles/skulls/crystals match."
            ));
        }

        if (regularBowls == 0) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "occultism_pentacle",
                    "No regular Sacrificial Bowls detected within 6 blocks of the Golden Sacrificial Bowl.",
                    "Place regular Sacrificial Bowls near the pentacle (within 8 blocks) to hold ritual ingredients, then right-click the Golden Sacrificial Bowl with the activation item/book."
            ));
        }
    }

    // -------------------------------------------------------------------------
    // Malum: Spirit Altar, Item Pedestals/Stands & Accelerators
    // -------------------------------------------------------------------------
    private static void checkMalumDiagnostics(
            ServerLevel level,
            BlockPos targetPos,
            String blockId,
            List<DiagnosticFinding> out
    ) {
        if (!blockId.startsWith("malum:")) {
            return;
        }

        boolean isAltarPiece = blockId.equals("malum:spirit_altar")
                || blockId.contains("item_pedestal")
                || blockId.contains("item_stand")
                || blockId.equals("malum:runewood_obelisk")
                || blockId.equals("malum:brilliant_obelisk");
        if (!isAltarPiece) {
            return;
        }

        BlockPos altarPos = blockId.equals("malum:spirit_altar")
                ? targetPos
                : findNearestBlock(level, targetPos, 4, 2, "malum:spirit_altar");
        if (altarPos == null) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "malum_spirit_altar",
                    "No Malum Spirit Altar found within 4 blocks of " + blockId + ".",
                    "Place Runewood/Soulwood Item Pedestals and Item Stands within 4 blocks horizontally (and ±2 vertically) of a Spirit Altar."
            ));
            return;
        }

        BlockState aboveAltar = level.getBlockState(altarPos.above());
        if (!aboveAltar.isAir()) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "malum_spirit_altar",
                    "Block directly above the Spirit Altar is occupied by " + blockIdOf(aboveAltar) + ".",
                    "Leave air directly above the Spirit Altar so infusion items and spirits can hover cleanly."
            ));
        }

        int pedestals = 0;
        int pedestalsWithItems = 0;
        int accelerators = 0;
        int spiritJars = 0;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -4; dz <= 4; dz++) {
                    BlockPos p = altarPos.offset(dx, dy, dz);
                    String id = blockIdOf(level.getBlockState(p));
                    if (!id.startsWith("malum:")) {
                        continue;
                    }
                    if (id.contains("item_pedestal") || id.contains("item_stand")) {
                        pedestals++;
                        if (hasAnyItemInBlockEntity(level, p)) {
                            pedestalsWithItems++;
                        }
                    } else if (id.equals("malum:runewood_obelisk") || id.equals("malum:brilliant_obelisk") || id.equals("malum:twisted_tablet")) {
                        accelerators++;
                    } else if (id.equals("malum:spirit_jar")) {
                        spiritJars++;
                    }
                }
            }
        }

        if (pedestals == 0) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "malum_spirit_altar",
                    "No Malum Item Pedestals or Item Stands detected within 4 blocks of the Spirit Altar.",
                    "Place Runewood/Soulwood Item Pedestals (or Item Stands) within 4 blocks to hold extra Spirit Infusion ingredients; place the main item and Spirits directly on the Spirit Altar."
            ));
        } else {
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "malum_spirit_altar",
                    "Spirit Altar setup within 4 blocks: " + pedestals + " pedestal/stand(s) (" + pedestalsWithItems
                            + " holding items), " + accelerators + " obelisk accelerator(s), " + spiritJars + " Spirit Jar(s).",
                    "Ensure the primary ingredient AND exact required Spirits (harvested with a Crude/Soul-Stained Scythe) are placed directly onto the Spirit Altar."
            ));
        }
    }

    // -------------------------------------------------------------------------
    // Forbidden & Arcanus: Hephaestus Forge (9x9 Darkstone Floor + Pedestals)
    // -------------------------------------------------------------------------
    private static void checkForbiddenArcanusDiagnostics(
            ServerLevel level,
            BlockPos targetPos,
            String blockId,
            ItemStack mainhand,
            ItemStack offhand,
            List<DiagnosticFinding> out
    ) {
        boolean isForge = blockId.equals("forbidden_arcanus:hephaestus_forge");
        boolean isPedestal = blockId.equals("forbidden_arcanus:darkstone_pedestal")
                || blockId.equals("forbidden_arcanus:magnetized_darkstone_pedestal");
        boolean isSmithingForForge = blockId.equals("minecraft:smithing_table")
                && (itemIdOf(mainhand).equals("forbidden_arcanus:mundabitur_dust")
                || itemIdOf(offhand).equals("forbidden_arcanus:mundabitur_dust")
                || blockIdOf(level.getBlockState(targetPos.below())).startsWith("forbidden_arcanus:"));

        if (!isForge && !isPedestal && !isSmithingForForge) {
            return;
        }

        BlockPos centerPos = targetPos;
        if (isPedestal) {
            BlockPos found = findNearestBlock(level, targetPos, 4, 1, "forbidden_arcanus:hephaestus_forge");
            if (found == null) {
                found = findNearestBlock(level, targetPos, 4, 1, "minecraft:smithing_table");
            }
            if (found == null) {
                out.add(new DiagnosticFinding(
                        Severity.WARN,
                        "forbidden_arcanus_forge",
                        "No Hephaestus Forge (or Smithing Table center) found within 4 blocks of this Darkstone Pedestal.",
                        "Place Darkstone Pedestals on top of the Arcane Chiseled Polished Darkstone floor spots around your Hephaestus Forge."
                ));
                return;
            }
            centerPos = found;
            isForge = blockIdOf(level.getBlockState(centerPos)).equals("forbidden_arcanus:hephaestus_forge");
            isSmithingForForge = !isForge;
        }

        // Check center block directly underneath the Forge / Smithing Table
        String underCenterId = blockIdOf(level.getBlockState(centerPos.below()));
        boolean validCenterUnder = underCenterId.equals("forbidden_arcanus:arcane_chiseled_polished_darkstone")
                || underCenterId.equals("forbidden_arcanus:gilded_chiseled_polished_darkstone");
        if (!validCenterUnder) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "forbidden_arcanus_forge",
                    "Block directly under the Hephaestus Forge center is " + underCenterId
                            + " instead of forbidden_arcanus:arcane_chiseled_polished_darkstone (or gilded_chiseled_polished_darkstone).",
                    "Replace the center floor block directly under the Smithing Table / Hephaestus Forge with Arcane Chiseled Polished Darkstone."
            ));
        }

        // Scan the 9x9 floor at dy = -1 and count exact Darkstone variants + non-darkstone errors in inner diamond
        int polishedCount = 0;
        int arcaneChiseledCount = 0;
        int chiseledArcaneCount = 0;
        int innerNonDarkstone = 0;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                String id = blockIdOf(level.getBlockState(centerPos.offset(dx, -1, dz)));
                if (id.equals("forbidden_arcanus:polished_darkstone")) {
                    polishedCount++;
                } else if (id.equals("forbidden_arcanus:arcane_chiseled_polished_darkstone")
                        || id.equals("forbidden_arcanus:gilded_chiseled_polished_darkstone")) {
                    arcaneChiseledCount++;
                } else if (id.equals("forbidden_arcanus:chiseled_arcane_polished_darkstone")) {
                    chiseledArcaneCount++;
                } else if (Math.abs(dx) <= 3 && Math.abs(dz) <= 3 && (Math.abs(dx) + Math.abs(dz)) <= 5) {
                    innerNonDarkstone++;
                }
            }
        }

        if (polishedCount < 48 || arcaneChiseledCount < 9 || chiseledArcaneCount < 4 || innerNonDarkstone > 0) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "forbidden_arcanus_forge",
                    "Hephaestus Forge 9x9 floor counts do not match required totals: found "
                            + polishedCount + "/48 Polished Darkstone, "
                            + arcaneChiseledCount + "/9 Arcane Chiseled Polished Darkstone, "
                            + chiseledArcaneCount + "/4 Chiseled Arcane Polished Darkstone"
                            + (innerNonDarkstone > 0 ? " (" + innerNonDarkstone + " non-darkstone block(s) in inner floor)." : "."),
                    "Double-check the exact 9x9 floor (48 Polished Darkstone, 9 Arcane Chiseled Polished Darkstone, 4 Chiseled Arcane Polished Darkstone) — mixing Chiseled vs Arcane Chiseled variants is the #1 failure cause."
            ));
        } else if (isSmithingForForge) {
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "forbidden_arcanus_forge",
                    "Hephaestus Forge 9x9 Darkstone floor counts match (48/9/4) underneath the Smithing Table!",
                    "Sneak + Right-Click the Smithing Table with Mundabitur Dust (ensure no blocks/pedestals obstruct the floor before transforming)."
            ));
        }

        // Check pedestals & Arcane Crystal Obelisks on dy = 0 around an active forge
        int pedestals = 0;
        int obelisks = 0;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                if (dx == 0 && dz == 0) continue;
                String id = blockIdOf(level.getBlockState(centerPos.offset(dx, 0, dz)));
                if (id.equals("forbidden_arcanus:darkstone_pedestal") || id.equals("forbidden_arcanus:magnetized_darkstone_pedestal")) {
                    pedestals++;
                } else if (id.equals("forbidden_arcanus:arcane_crystal_obelisk")) {
                    obelisks++;
                }
            }
        }

        if (isForge && pedestals == 0) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "forbidden_arcanus_forge",
                    "No Darkstone Pedestals detected on the 9x9 platform around the Hephaestus Forge.",
                    "Place Darkstone Pedestals on the Arcane Chiseled Darkstone spots around the forge to hold ritual ingredients (and optionally an Arcane Crystal Obelisk to passively generate Aureal)."
            ));
        } else if (isForge) {
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "forbidden_arcanus_forge",
                    "Hephaestus Forge platform has " + pedestals + " Darkstone Pedestal(s) and " + obelisks + " Arcane Crystal Obelisk(s).",
                    "Rituals require Aureal, Souls, Blood, and Experience stored inside the Forge GUI — activate rituals by hitting the Forge with a Blacksmith Gavel."
            ));
        }
    }

    // -------------------------------------------------------------------------
    // Refined Storage: Controller FE, Disk Drive Disks, Cable Connectivity
    // -------------------------------------------------------------------------
    private static void checkRefinedStorageDiagnostics(
            ServerLevel level,
            BlockPos targetPos,
            String blockId,
            NbtSanitizer.BlockEntityInspection targetBe,
            List<DiagnosticFinding> out
    ) {
        if (!isRefinedStorageBlock(blockId)) {
            return;
        }

        // 1. Check immediate connectivity on 6 neighbors for non-controller network devices
        if (!blockId.equals("refinedstorage:controller") && !blockId.equals("refinedstorage:creative_controller")) {
            boolean connectedToRs = false;
            for (Direction dir : Direction.values()) {
                String neighborId = blockIdOf(level.getBlockState(targetPos.relative(dir)));
                if (isRefinedStorageBlock(neighborId) || neighborId.equals("enderio:refined_storage_conduit") || neighborId.startsWith("enderio:conduit")) {
                    connectedToRs = true;
                    break;
                }
            }
            if (!connectedToRs) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "refined_storage",
                        blockId + " is NOT touching any Refined Storage Controller, Cable, machine, or Ender IO RS Conduit.",
                        "Connect it to your Refined Storage network directly or via Refined Storage Cables / Ender IO Refined Storage Conduits."
                ));
            }
        }

        // 2. Scan 7x5x7 for Controllers (check count + FE power) and Disk Drives
        List<BlockPos> controllers = new ArrayList<>();
        for (int dx = -5; dx <= 5; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -5; dz <= 5; dz++) {
                    BlockPos p = targetPos.offset(dx, dy, dz);
                    String id = blockIdOf(level.getBlockState(p));
                    if (id.equals("refinedstorage:controller") || id.equals("refinedstorage:creative_controller")) {
                        controllers.add(p);
                    }
                }
            }
        }

        if (controllers.size() > 1) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "refined_storage",
                    "Detected " + controllers.size() + " Refined Storage Controllers within 5 blocks.",
                    "A single Refined Storage network can only have ONE Controller — two controllers connected on the same cable line will conflict and shut down."
            ));
        } else if (controllers.isEmpty()) {
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "refined_storage",
                    "No Refined Storage Controller seen within 5 blocks of " + blockId + ".",
                    "Ensure the cable run connects back to a single powered Refined Storage Controller."
            ));
        } else {
            BlockPos ctrlPos = controllers.get(0);
            String ctrlId = blockIdOf(level.getBlockState(ctrlPos));
            if (ctrlId.equals("refinedstorage:controller")) {
                int storedFe = readEnergyStored(level, ctrlPos);
                if (storedFe == 0) {
                    out.add(new DiagnosticFinding(
                            Severity.ERROR,
                            "refined_storage",
                            "Refined Storage Controller at (" + ctrlPos.getX() + ", " + ctrlPos.getY() + ", " + ctrlPos.getZ() + ") has 0 FE stored!",
                            "Feed FE power directly into the Controller using Thermal Fluxducts, Pipez Energy Pipe, or Ender IO Energy Conduits."
                    ));
                }
            }
        }

        // 3. Disk Drive empty check
        if (blockId.equals("refinedstorage:disk_drive") && targetBe != null) {
            boolean hasDisks = targetBe.occupiedSlots() > 0;
            if (!hasDisks) {
                BlockEntity be = level.getBlockEntity(targetPos);
                if (be != null) {
                    CompoundTag tag = safeSaveNbt(be);
                    if (tag.contains("Disks", Tag.TAG_COMPOUND)) {
                        CompoundTag disks = tag.getCompound("Disks");
                        if (disks.contains("Items", Tag.TAG_LIST) && !disks.getList("Items", Tag.TAG_COMPOUND).isEmpty()) {
                            hasDisks = true;
                        }
                    }
                }
            }
            if (!hasDisks) {
                out.add(new DiagnosticFinding(
                        Severity.WARN,
                        "refined_storage",
                        "Refined Storage Disk Drive has 0 Storage Disks inserted!",
                        "Craft and insert at least one Storage Disk (1k–64k Refined Storage Disk or ExtraStorage Disk) to store items in your Grid."
                ));
            }
        }
    }

    // -------------------------------------------------------------------------
    // Ender IO: Missing Capacitor Check (Alloy Smelter, SAG Mill, etc.) & Soul Binder
    // -------------------------------------------------------------------------
    private static void checkEnderIoDiagnostics(
            ServerLevel level,
            BlockPos targetPos,
            String blockId,
            NbtSanitizer.BlockEntityInspection targetBe,
            List<DiagnosticFinding> out
    ) {
        if (!blockId.startsWith("enderio:")) {
            return;
        }

        if (ENDERIO_CAPACITOR_MACHINES.contains(blockId)) {
            BlockEntity be = level.getBlockEntity(targetPos);
            boolean hasCapacitor = detectEnderIoCapacitor(be, targetBe);
            boolean zeroCapacity = targetBe != null && targetBe.energy() != null && targetBe.energy().capacity() <= 0;

            if (!hasCapacitor || zeroCapacity) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "enderio_capacitor",
                        "Ender IO " + blockId + " is MISSING a Capacitor (energy capacity = "
                                + (targetBe != null && targetBe.energy() != null ? targetBe.energy().capacity() : 0) + " FE)!",
                        "Insert a Basic Capacitor (enderio:basic_capacitor), Double-Layer Capacitor, or Octadic Capacitor into the capacitor slot — powered Ender IO machines cannot store FE or operate without one."
                ));
            }
        }

        if (blockId.equals("enderio:powered_spawner")) {
            BlockEntity be = level.getBlockEntity(targetPos);
            if (be != null) {
                String nbtStr = safeSaveNbt(be).toString();
                if (!nbtStr.contains("EntityStorage") || nbtStr.contains("EntityStorage:{}")) {
                    out.add(new DiagnosticFinding(
                            Severity.WARN,
                            "enderio_spawner",
                            "Powered Spawner does not appear to have a mob soul bound yet.",
                            "Capture a non-boss mob in a Soul Vial, combine it with a Broken Spawner in a Soul Binder, and combine that with the Powered Spawner in an Anvil (note: bosses are blacklisted)."
                    ));
                }
            }
        }
    }

    private static boolean detectEnderIoCapacitor(BlockEntity be, NbtSanitizer.BlockEntityInspection targetBe) {
        if (targetBe != null) {
            for (NbtSanitizer.ItemSlotSummary slot : targetBe.inventorySummary()) {
                if (slot.itemId().toLowerCase(Locale.ROOT).contains("capacitor")) {
                    return true;
                }
            }
        }
        if (be != null) {
            CompoundTag tag = safeSaveNbt(be);
            // Check raw serialized NBT recursively via lowercase match for capacitor item IDs or non-empty Capacitor slot
            String serialized = tag.toString().toLowerCase(Locale.ROOT);
            if (serialized.contains("capacitor")) {
                return true;
            }
            // If Ender IO reports positive max energy storage (> 0 FE), a capacitor IS installed
            if (targetBe != null && targetBe.energy() != null && targetBe.energy().capacity() > 0) {
                return true;
            }
        }
        return false;
    }

    // -------------------------------------------------------------------------
    // Mekanism: Metallurgic Infuser, Fission Reactor, Turbine, SPS, Digital Miner & Cardboard Box
    // -------------------------------------------------------------------------
    private static void checkCardboardBoxHeldOnly(ItemStack mainhand, ItemStack offhand, List<DiagnosticFinding> out) {
        if (isHoldingItem(mainhand, offhand, "mekanism:cardboard_box")) {
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "mekanism_cardboard_box",
                    "Holding Mekanism Cardboard Box (note pack blacklist).",
                    "In this modpack, Cardboard Boxes cannot relocate Waystones, Shipping Bins, Bountiful Boards, Lightman's Currency blocks, Lootr chests, Spawners, Boss Altars (Cataclysm/Aether), or Ritual Centerpieces (Hephaestus Forge, Spirit Altar, Golden Sacrificial Bowl)."
            ));
        }
    }

    private static void checkMekanismDiagnostics(
            ServerLevel level,
            BlockPos targetPos,
            BlockState targetState,
            String blockId,
            NbtSanitizer.BlockEntityInspection targetBe,
            ItemStack mainhand,
            ItemStack offhand,
            List<DiagnosticFinding> out
    ) {
        // 1. Cardboard Box blacklist check (triggers when holding Cardboard Box OR looking at one)
        boolean holdingBox = isHoldingItem(mainhand, offhand, "mekanism:cardboard_box");
        if (holdingBox || blockId.equals("mekanism:cardboard_box")) {
            if (holdingBox && isCardboardBlacklisted(blockId)) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "mekanism_cardboard_box",
                        "Target block (" + blockId + ") is BLACKLISTED from Mekanism Cardboard Box relocation in this modpack!",
                        "Waystones, Shipping Bins, Bountiful, Lightman's Currency, Lootr, Spawners, Boss Altars, and Ritual Centerpieces (Hephaestus Forge, Spirit Altar, Golden Sacrificial Bowl) cannot be boxed."
                ));
            } else {
                out.add(new DiagnosticFinding(
                        Severity.INFO,
                        "mekanism_cardboard_box",
                        "Cardboard Box pack rule: relocating Waystones, Lootr, Shipping Bins, Bountiful, Lightman's Currency, Spawners, Boss Altars, and major Ritual Centerpieces is intentionally disabled.",
                        ""
                ));
            }
        }

        if (!blockId.startsWith("mekanism:") && !blockId.startsWith("mekanismgenerators:")) {
            return;
        }

        // 2. Metallurgic Infuser & Infusing Factories
        if (blockId.equals("mekanism:metallurgic_infuser") || blockId.contains("infusing_factory")) {
            BlockEntity be = level.getBlockEntity(targetPos);
            CompoundTag tag = safeSaveNbt(be);
            boolean hasPower = hasMekanismEnergy(targetBe, tag);
            if (!hasPower) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "mekanism_infuser",
                        blockId + " has 0 FE/J energy stored.",
                        "Connect Universal Cables, Thermal Fluxducts, Pipez Energy Pipes, or Ender IO Energy Conduits (or insert Redstone in the green power slot for emergency startup)."
                ));
            }

            String infusionInfo = inspectMekanismInfusionTank(tag);
            if (infusionInfo == null) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "mekanism_infuser",
                        blockId + " has NO infusion chemical loaded (Infusion Tank is empty / 0 mB)!",
                        "Place Redstone, Coal/Carbon, Diamond, Refined Obsidian, or Tin in the yellow leftmost extra slot (run them through an Enrichment Chamber first for 8x yield!)."
                ));
            } else {
                out.add(new DiagnosticFinding(
                        Severity.INFO,
                        "mekanism_infuser",
                        blockId + " currently holds infusion chemical: " + infusionInfo + ".",
                        "Click the red 'Dump' button in the GUI if you need to switch infusion types (e.g., Carbon -> Redstone -> Diamond -> Obsidian)."
                ));
            }
            if (targetBe != null && targetBe.totalSlots() > 0 && targetBe.occupiedSlots() == 0) {
                out.add(new DiagnosticFinding(
                        Severity.INFO,
                        "mekanism_infuser",
                        "No base input item is currently loaded in " + blockId + ".",
                        "Insert the base material (e.g., Iron/Osmium/Infused Alloy/Reinforced Alloy) into the red input slot."
                ));
            }
            return;
        }

        // 3. Digital Miner
        if (blockId.equals("mekanism:digital_miner")) {
            BlockEntity be = level.getBlockEntity(targetPos);
            CompoundTag tag = safeSaveNbt(be);
            if (!hasMekanismEnergy(targetBe, tag)) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "mekanism_digital_miner",
                        "Digital Miner has 0 FE/J energy stored!",
                        "Supply continuous FE power (and install 8x Energy Upgrades to drastically cut its power draw and expand internal buffer)."
                ));
            }
            boolean hasFilters = tag.contains("filters", Tag.TAG_LIST) && !tag.getList("filters", Tag.TAG_COMPOUND).isEmpty();
            if (!hasFilters) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "mekanism_digital_miner",
                        "Digital Miner has NO mining filters configured!",
                        "Open Config -> New Filter -> Tag filter (e.g., 'forge:ores') or ItemStack/ModID filter, then click Start."
                ));
            }
            int radius = tag.contains("radius") ? tag.getInt("radius") : -1;
            String radiusNote = (radius >= 0) ? " Current radius=" + radius + " (pack cap: maxRadius=24)." : " Pack cap: maxRadius=24.";
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "mekanism_digital_miner",
                    "Digital Miner pack settings:" + radiusNote + " Anchor chunkloading is disabled (use FTB Chunks).",
                    "Note: Spawners, Cataclysm boss altars, and Terramity Bedrock/Decayed Black Matter ores are intentionally blacklisted in mekanism:miner_blacklist."
            ));
            return;
        }

        // 4. Fission Reactor
        if (blockId.startsWith("mekanismgenerators:fission_reactor_")
                || blockId.equals("mekanismgenerators:fission_fuel_assembly")
                || blockId.equals("mekanismgenerators:control_rod_assembly")
                || (blockId.equals("mekanismgenerators:reactor_glass")
                && findNearestBlock(level, targetPos, 5, 5, "mekanismgenerators:fission_reactor_casing") != null)) {
            checkMekanismFissionReactor(level, targetPos, blockId, out);
            return;
        }

        // 5. Industrial Turbine
        if (blockId.startsWith("mekanismgenerators:turbine_")
                || blockId.equals("mekanismgenerators:rotational_complex")
                || blockId.equals("mekanismgenerators:electromagnetic_coil")
                || blockId.equals("mekanismgenerators:saturating_condenser")
                || blockId.equals("mekanism:pressure_disperser")) {
            checkMekanismTurbine(level, targetPos, blockId, out);
            return;
        }

        // 6. Supercritical Phase Shifter (SPS)
        if (blockId.equals("mekanism:sps_casing")
                || blockId.equals("mekanism:sps_port")
                || blockId.equals("mekanism:supercharged_coil")) {
            checkMekanismSps(level, targetPos, blockId, targetBe, out);
        }
    }

    private static void checkMekanismFissionReactor(
            ServerLevel level,
            BlockPos center,
            String targetBlockId,
            List<DiagnosticFinding> out
    ) {
        BlockEntity be = level.getBlockEntity(center);
        CompoundTag tag = safeSaveNbt(be);
        boolean formed = hasMekanismMultiblockFormed(tag);

        int casings = 0;
        int ports = 0;
        int fuelAssemblies = 0;
        int controlRods = 0;
        int uncoveredFuelColumns = 0;

        for (int dx = -8; dx <= 8; dx++) {
            for (int dy = -5; dy <= 7; dy++) {
                for (int dz = -8; dz <= 8; dz++) {
                    BlockPos p = center.offset(dx, dy, dz);
                    String id = blockIdOf(level.getBlockState(p));
                    if (id.equals("mekanismgenerators:fission_reactor_casing")) {
                        casings++;
                    } else if (id.equals("mekanismgenerators:fission_reactor_port")) {
                        ports++;
                    } else if (id.equals("mekanismgenerators:fission_fuel_assembly")) {
                        fuelAssemblies++;
                        String aboveId = blockIdOf(level.getBlockState(p.above()));
                        if (!aboveId.equals("mekanismgenerators:fission_fuel_assembly")
                                && !aboveId.equals("mekanismgenerators:control_rod_assembly")) {
                            uncoveredFuelColumns++;
                        }
                    } else if (id.equals("mekanismgenerators:control_rod_assembly")) {
                        controlRods++;
                    }
                }
            }
        }

        if (!formed && (targetBlockId.equals("mekanismgenerators:fission_reactor_casing")
                || targetBlockId.equals("mekanismgenerators:fission_reactor_port")
                || targetBlockId.equals("mekanismgenerators:fission_reactor_logic_adapter"))) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "mekanism_fission",
                    "Fission Reactor does not show an active formed multiblock state on this block (" + casings + " casings, "
                            + ports + " ports, " + fuelAssemblies + " fuel assemblies, " + controlRods + " control rods seen nearby).",
                    "Ensure a hollow cuboid (3x4x3 up to 18x18x18) with Fission Reactor Casing on ALL 12 outer frame edges/corners (Reactor Glass & Ports go ONLY on flat faces, never edges!)."
            ));
        }
        if (ports == 0) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "mekanism_fission",
                    "No Fission Reactor Ports detected nearby!",
                    "Place 4 Fission Reactor Ports on the flat faces (Input Coolant, Output Heated Coolant/Steam, Input Fissile Fuel, Output Nuclear Waste) and shift-right-click them with a Configurator to set modes."
            ));
        } else if (ports < 4) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "mekanism_fission",
                    "Only " + ports + "/4 Fission Reactor Ports seen within scan range.",
                    "A closed-loop Fission Reactor needs 4 ports (Coolant In, Steam/Heated Coolant Out, Fissile Fuel In, Nuclear Waste Out) configured via Shift+Right-Click with a Mekanism Configurator."
            ));
        }
        if (fuelAssemblies == 0) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "mekanism_fission",
                    "No Fission Fuel Assemblies detected inside the Fission Reactor.",
                    "Place vertical columns of Fission Fuel Assemblies inside the reactor (checkerboard pattern maximizes cooling) topped with Control Rod Assemblies."
            ));
        } else if (controlRods == 0 || uncoveredFuelColumns > 0) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "mekanism_fission",
                    uncoveredFuelColumns > 0
                            ? uncoveredFuelColumns + " Fission Fuel Assembly column(s) are missing a Control Rod Assembly directly on top!"
                            : "No Control Rod Assemblies detected above the Fission Fuel Assemblies!",
                    "Place a Control Rod Assembly directly on top of EVERY vertical column of Fission Fuel Assemblies (with at least 1 block below the reactor roof)."
            ));
        }
    }

    private static void checkMekanismTurbine(
            ServerLevel level,
            BlockPos center,
            String targetBlockId,
            List<DiagnosticFinding> out
    ) {
        BlockEntity be = level.getBlockEntity(center);
        boolean formed = hasMekanismMultiblockFormed(safeSaveNbt(be));

        int rotors = 0;
        int complexes = 0;
        int dispersers = 0;
        int coils = 0;
        int valves = 0;
        int vents = 0;

        for (int dx = -8; dx <= 8; dx++) {
            for (int dy = -6; dy <= 7; dy++) {
                for (int dz = -8; dz <= 8; dz++) {
                    String id = blockIdOf(level.getBlockState(center.offset(dx, dy, dz)));
                    switch (id) {
                        case "mekanismgenerators:turbine_rotor" -> rotors++;
                        case "mekanismgenerators:rotational_complex" -> complexes++;
                        case "mekanism:pressure_disperser" -> dispersers++;
                        case "mekanismgenerators:electromagnetic_coil" -> coils++;
                        case "mekanismgenerators:turbine_valve" -> valves++;
                        case "mekanismgenerators:turbine_vent" -> vents++;
                        default -> {
                        }
                    }
                }
            }
        }

        if (!formed && (targetBlockId.equals("mekanismgenerators:turbine_casing")
                || targetBlockId.equals("mekanismgenerators:turbine_valve"))) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "mekanism_turbine",
                    "Industrial Turbine does not show a formed multiblock state (" + rotors + " rotors, "
                            + complexes + " rotational complex, " + dispersers + " pressure dispersers, "
                            + coils + " coils, " + valves + " valves, " + vents + " vents seen nearby).",
                    "Turbine must have odd X/Z base dimensions (min 5x5x5), Turbine Casing on all 12 frame edges, and Rotor + Rotational Complex centered."
            ));
        }
        if (rotors == 0) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "mekanism_turbine",
                    "No Turbine Rotor shaft detected inside the Industrial Turbine.",
                    "Build a centered vertical column of Turbine Rotors starting 1 block above the floor and right-click it with Turbine Blades."
            ));
        }
        if (complexes == 0) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "mekanism_turbine",
                    "No Rotational Complex detected inside the Industrial Turbine.",
                    "Place 1 Rotational Complex directly on top of the Turbine Rotor column and surround its entire horizontal layer with Pressure Dispersers."
            ));
        }
        if (dispersers == 0) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "mekanism_turbine",
                    "No Pressure Dispersers detected around the Rotational Complex layer.",
                    "Fill the entire interior horizontal plane level with the Rotational Complex using Pressure Dispersers."
            ));
        }
        if (coils == 0) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "mekanism_turbine",
                    "No Electromagnetic Coils detected above the Rotational Complex.",
                    "Place Electromagnetic Coils touching the top of the Rotational Complex (and each other) to generate FE power."
            ));
        }
        if (valves < 2) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "mekanism_turbine",
                    "Only " + valves + "/2 Turbine Valve(s) detected nearby.",
                    "Place at least 2 Turbine Valves (1 for Steam input, 1 for FE power output) plus Turbine Vents on the upper faces/roof."
            ));
        }
    }

    private static void checkMekanismSps(
            ServerLevel level,
            BlockPos center,
            String targetBlockId,
            NbtSanitizer.BlockEntityInspection targetBe,
            List<DiagnosticFinding> out
    ) {
        BlockEntity be = level.getBlockEntity(center);
        boolean formed = hasMekanismMultiblockFormed(safeSaveNbt(be));

        int casings = 0;
        int ports = 0;
        int coils = 0;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = -4; dy <= 4; dy++) {
                for (int dz = -4; dz <= 4; dz++) {
                    String id = blockIdOf(level.getBlockState(center.offset(dx, dy, dz)));
                    if (id.equals("mekanism:sps_casing")) {
                        casings++;
                    } else if (id.equals("mekanism:sps_port")) {
                        ports++;
                    } else if (id.equals("mekanism:supercharged_coil")) {
                        coils++;
                    }
                }
            }
        }

        if (!formed && (targetBlockId.equals("mekanism:sps_casing") || targetBlockId.equals("mekanism:sps_port"))) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "mekanism_sps",
                    "Supercritical Phase Shifter (SPS) does not appear formed yet (" + casings + " casings, " + ports + " ports, " + coils + " coils seen nearby).",
                    "SPS is a 7x7x7 chamfered sphere/cube (60 SPS Casings on edges, Structural/Reactor Glass or SPS Ports on the 6 flat 3x3 center faces)."
            ));
        }
        if (ports < 3) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "mekanism_sps",
                    "Only " + ports + " SPS Port(s) detected nearby (typical SPS needs 3+: Polonium input, Antimatter output, and 1+ Power input port).",
                    "Place SPS Ports on the flat faces — configure the Antimatter output port by Shift+Right-Clicking with a Mekanism Configurator."
            ));
        }
        if (coils == 0) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "mekanism_sps",
                    "No Supercharged Coil (mekanism:supercharged_coil) detected inside the SPS!",
                    "Attach at least 1 Supercharged Coil directly onto the INSIDE face of an SPS Port and feed high FE power into that port."
            ));
        }
        if (targetBlockId.equals("mekanism:sps_port") && targetBe != null && targetBe.energy() != null && targetBe.energy().stored() == 0) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "mekanism_sps",
                    "This SPS Port has 0 FE stored.",
                    "Power SPS Ports connected to Supercharged Coils with high-tier FE generation (1,000 mB Polonium + massive FE -> 1 mB Antimatter)."
            ));
        }
    }

    private static boolean hasMekanismEnergy(NbtSanitizer.BlockEntityInspection be, CompoundTag tag) {
        if (be != null && be.energy() != null && be.energy().stored() > 0) {
            return true;
        }
        if (tag != null && tag.contains("EnergyContainers", Tag.TAG_LIST)) {
            var list = tag.getList("EnergyContainers", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                String stored = list.getCompound(i).getString("stored");
                if (!stored.isBlank() && !stored.equals("0") && !stored.equals("0.0")) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String inspectMekanismInfusionTank(CompoundTag tag) {
        if (tag == null || !tag.contains("InfusionTanks", Tag.TAG_LIST)) {
            return null;
        }
        var list = tag.getList("InfusionTanks", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag tank = list.getCompound(i);
            if (tank.contains("stored", Tag.TAG_COMPOUND)) {
                CompoundTag stored = tank.getCompound("stored");
                long amount = stored.getLong("amount");
                String type = stored.getString("infuseTypeName");
                if (amount > 0 && !type.isBlank()) {
                    return type + " (" + amount + " mB)";
                }
            }
        }
        return null;
    }

    private static boolean hasMekanismMultiblockFormed(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) {
            return false;
        }
        if (tag.getBoolean("formed") || tag.getBoolean("hasStructure")) {
            return true;
        }
        if (tag.contains("inventoryID", Tag.TAG_STRING) && !tag.getString("inventoryID").isBlank()) {
            return true;
        }
        if (tag.contains("multiblock", Tag.TAG_COMPOUND) && !tag.getCompound("multiblock").isEmpty()) {
            return true;
        }
        return tag.contains("burnRate") || tag.contains("coolantTank") || tag.contains("steamTank");
    }

    private static boolean isHoldingItem(ItemStack mainhand, ItemStack offhand, String expectedId) {
        return expectedId.equals(itemIdOf(mainhand)) || expectedId.equals(itemIdOf(offhand));
    }

    private static boolean isCardboardBlacklisted(String blockId) {
        if (MEKANISM_CARDBOARD_BLACKLIST_BLOCKS.contains(blockId)) {
            return true;
        }
        int colon = blockId.indexOf(':');
        if (colon > 0) {
            String ns = blockId.substring(0, colon);
            return MEKANISM_CARDBOARD_BLACKLIST_MODS.contains(ns);
        }
        return false;
    }

    // -------------------------------------------------------------------------
    // Wave 4b — Blood Magic: Blood Altar Tier, Runes & Life Essence (LP)
    // -------------------------------------------------------------------------
    private static void checkBloodMagicDiagnostics(
            ServerLevel level,
            BlockPos targetPos,
            String targetBlockId,
            NbtSanitizer.BlockEntityInspection targetBe,
            List<DiagnosticFinding> out
    ) {
        if (!targetBlockId.startsWith("bloodmagic:")) {
            return;
        }
        boolean isAltar = targetBlockId.equals("bloodmagic:altar");
        boolean isRune = targetBlockId.contains("rune");
        if (!isAltar && !isRune) {
            return;
        }

        BlockPos altarPos = isAltar
                ? targetPos
                : findNearestBlock(level, targetPos, 6, 4, "bloodmagic:altar");
        if (altarPos == null) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "bloodmagic_altar",
                    "No Blood Altar (bloodmagic:altar) detected within 6 blocks of this Blood Rune.",
                    "Place a Blood Altar in the center and arrange Blood Runes in rings below it (Tier 2: 8 runes at y-1; Tier 3: +20 runes at y-2 and 4 Glowstone/Sea Lantern pillar caps at ±3, y+1, ±3)."
            ));
            return;
        }

        BlockEntity altarBe = level.getBlockEntity(altarPos);
        CompoundTag rootTag = safeSaveNbt(altarBe);
        CompoundTag altarTag = rootTag.contains("bloodAltar", Tag.TAG_COMPOUND)
                ? rootTag.getCompound("bloodAltar")
                : rootTag;

        int currentBlood = -1;
        int capacity = -1;
        int reportedTier = 0;
        if (altarTag.contains("currentBlood")) {
            currentBlood = altarTag.getInt("currentBlood");
        }
        if (altarTag.contains("capacity")) {
            capacity = altarTag.getInt("capacity");
        }
        if (altarTag.contains("upgradeLevel")) {
            reportedTier = altarTag.getInt("upgradeLevel");
        } else if (altarTag.contains("tier")) {
            reportedTier = altarTag.getInt("tier");
        }

        // Fallback to FluidHandler capability if NBT keys weren't populated
        if (currentBlood < 0) {
            if (isAltar && targetBe != null && !targetBe.fluidTanks().isEmpty()) {
                currentBlood = targetBe.fluidTanks().get(0).amountMb();
                capacity = targetBe.fluidTanks().get(0).capacityMb();
            } else if (altarBe != null) {
                final int[] bloodCap = new int[]{-1, -1};
                try {
                    altarBe.getCapability(ForgeCapabilities.FLUID_HANDLER).ifPresent(handler -> {
                        if (handler.getTanks() > 0) {
                            bloodCap[0] = handler.getFluidInTank(0).getAmount();
                            bloodCap[1] = handler.getTankCapacity(0);
                        }
                    });
                } catch (Throwable ignored) {
                }
                currentBlood = bloodCap[0];
                capacity = bloodCap[1];
            }
        }

        // Tier 2 ring: 8 runes at dy=-1 around the altar
        int t2Runes = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                if (isBloodMagicRune(blockIdOf(level.getBlockState(altarPos.offset(dx, -1, dz))))) {
                    t2Runes++;
                }
            }
        }

        // Tier 3 ring: 20 runes at dy=-2 (5 per side) + 4 corner pillars topped with Glowstone/Sea Lantern at (±3, +1, ±3)
        int t3Runes = 0;
        for (int d = -2; d <= 2; d++) {
            if (isBloodMagicRune(blockIdOf(level.getBlockState(altarPos.offset(-3, -2, d))))) t3Runes++;
            if (isBloodMagicRune(blockIdOf(level.getBlockState(altarPos.offset(3, -2, d))))) t3Runes++;
            if (isBloodMagicRune(blockIdOf(level.getBlockState(altarPos.offset(d, -2, -3))))) t3Runes++;
            if (isBloodMagicRune(blockIdOf(level.getBlockState(altarPos.offset(d, -2, 3))))) t3Runes++;
        }
        int t3Caps = 0;
        int t3PillarBlocks = 0;
        int[] signs = new int[]{-1, 1};
        for (int sx : signs) {
            for (int sz : signs) {
                String capId = blockIdOf(level.getBlockState(altarPos.offset(sx * 3, 1, sz * 3)));
                if (capId.equals("minecraft:glowstone") || capId.equals("minecraft:sea_lantern")) {
                    t3Caps++;
                }
                BlockState mid1 = level.getBlockState(altarPos.offset(sx * 3, -1, sz * 3));
                BlockState mid2 = level.getBlockState(altarPos.offset(sx * 3, 0, sz * 3));
                if (!mid1.isAir()) t3PillarBlocks++;
                if (!mid2.isAir()) t3PillarBlocks++;
            }
        }

        // Tier 4 ring (only validate if player has begun placing runes at dy=-3): 28 runes + 4 Bloodstone Brick caps at (±5, +2, ±5)
        int t4Runes = 0;
        for (int d = -3; d <= 3; d++) {
            if (isBloodMagicRune(blockIdOf(level.getBlockState(altarPos.offset(-5, -3, d))))) t4Runes++;
            if (isBloodMagicRune(blockIdOf(level.getBlockState(altarPos.offset(5, -3, d))))) t4Runes++;
            if (isBloodMagicRune(blockIdOf(level.getBlockState(altarPos.offset(d, -3, -5))))) t4Runes++;
            if (isBloodMagicRune(blockIdOf(level.getBlockState(altarPos.offset(d, -3, 5))))) t4Runes++;
        }
        int t4Caps = 0;
        if (t4Runes > 0) {
            for (int sx : signs) {
                for (int sz : signs) {
                    String capId = blockIdOf(level.getBlockState(altarPos.offset(sx * 5, 2, sz * 5)));
                    if (capId.startsWith("bloodmagic:") && capId.contains("bloodstonebrick")) {
                        t4Caps++;
                    }
                }
            }
        }

        int inferredTier = 1;
        if (t2Runes == 8) {
            inferredTier = 2;
            if (t3Runes == 20 && t3Caps == 4 && t3PillarBlocks == 8) {
                inferredTier = 3;
                if (t4Runes == 28 && t4Caps == 4) {
                    inferredTier = 4;
                }
            }
        }
        int displayTier = reportedTier > 0 ? reportedTier : inferredTier;

        if (currentBlood == 0) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "bloodmagic_altar",
                    "Blood Altar (Tier " + displayTier + ") currently has 0 LP"
                            + (capacity > 0 ? " / " + capacity + " LP" : "") + ".",
                    "Right-click a Sacrificial Knife near the altar (self-sacrifice) or kill mobs next to the altar with a Dagger of Sacrifice to fill it with Life Essence (LP)."
            ));
        } else if (currentBlood > 0) {
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "bloodmagic_altar",
                    "Blood Altar is Tier " + displayTier + " with " + currentBlood
                            + (capacity > 0 ? " / " + capacity : "") + " LP (T2 runes: " + t2Runes + "/8, T3 runes: " + t3Runes + "/20, T3 caps: " + t3Caps + "/4).",
                    ""
            ));
        }

        if (t2Runes > 0 && t2Runes < 8) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "bloodmagic_altar",
                    "Blood Altar Tier 2 ring is incomplete (" + t2Runes + "/8 Blood Runes detected 1 block below the altar).",
                    "Place 8 Blood Runes in a 3x3 ring directly beneath the altar (leaving the center block under the altar empty or any block)."
            ));
        } else if (t2Runes == 8 && (t3Runes > 0 || t3Caps > 0) && (t3Runes < 20 || t3Caps < 4 || t3PillarBlocks < 8)) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "bloodmagic_altar",
                    "Blood Altar Tier 3 structure is incomplete (" + t3Runes + "/20 runes at y-2, " + t3PillarBlocks + "/8 corner pillar blocks, " + t3Caps + "/4 Glowstone/Sea Lantern caps at ±3, y+1, ±3).",
                    "Complete all 20 Blood Runes along the 4 sides 2 blocks below the altar and cap all 4 corner pillars (2 blocks high at ±3, y-1..0, ±3) with Glowstone or Sea Lanterns at y+1."
            ));
        } else if (t3Runes == 20 && t3Caps == 4 && t4Runes > 0 && (t4Runes < 28 || t4Caps < 4)) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "bloodmagic_altar",
                    "Blood Altar Tier 4 structure is incomplete (" + t4Runes + "/28 runes at y-3, " + t4Caps + "/4 Large Bloodstone Brick caps at ±5, y+2, ±5).",
                    "Complete all 28 Blood Runes 3 blocks below the altar and cap the 4 outer pillars at (±5, y+2, ±5) with Large Bloodstone Bricks."
            ));
        }
    }

    private static boolean isBloodMagicRune(String blockId) {
        return blockId.startsWith("bloodmagic:") && blockId.contains("rune");
    }

    // -------------------------------------------------------------------------
    // Wave 4b — Hexerei: Mixing Cauldron Heat Source & Fluid
    // -------------------------------------------------------------------------
    private static void checkHexereiDiagnostics(
            ServerLevel level,
            BlockPos targetPos,
            String targetBlockId,
            NbtSanitizer.BlockEntityInspection targetBe,
            List<DiagnosticFinding> out
    ) {
        if (!targetBlockId.equals("hexerei:mixing_cauldron")) {
            return;
        }

        BlockPos belowPos = targetPos.below();
        BlockState belowState = level.getBlockState(belowPos);
        String belowId = blockIdOf(belowState);

        boolean heatSourceOk = false;
        if (!isHexereiHeatBlock(belowId)) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "hexerei_cauldron",
                    "Hexerei Mixing Cauldron has " + belowId + " underneath instead of a heat source.",
                    "Place a lit Campfire, Soul Campfire, Fire, Lava, Magma Block, or lit Stove directly beneath the Mixing Cauldron."
            ));
        } else {
            String litProp = getPropertyValue(belowState, "lit");
            if ("false".equalsIgnoreCase(litProp)) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "hexerei_cauldron",
                        "Heat source underneath Mixing Cauldron (" + belowId + ") is UNLIT (lit=false)!",
                        "Light the " + belowId + " with Flint and Steel so the cauldron heats up and brews."
                ));
            } else {
                heatSourceOk = true;
            }
        }

        int fluidAmount = 0;
        String fluidName = "";
        if (targetBe != null && !targetBe.fluidTanks().isEmpty()) {
            for (NbtSanitizer.FluidTankSummary tank : targetBe.fluidTanks()) {
                if (tank.amountMb() > 0) {
                    fluidAmount = tank.amountMb();
                    fluidName = tank.fluidId();
                    break;
                }
            }
        }
        if (fluidAmount <= 0) {
            CompoundTag tag = safeSaveNbt(level.getBlockEntity(targetPos));
            CompoundTag fluidTag = null;
            if (tag.contains("fluid", Tag.TAG_COMPOUND)) {
                fluidTag = tag.getCompound("fluid");
            } else if (tag.contains("Fluid", Tag.TAG_COMPOUND)) {
                fluidTag = tag.getCompound("Fluid");
            } else if (tag.contains("FluidTank", Tag.TAG_COMPOUND)) {
                fluidTag = tag.getCompound("FluidTank");
            }
            if (fluidTag != null) {
                fluidAmount = fluidTag.getInt("Amount");
                fluidName = fluidTag.getString("FluidName");
            } else if (tag.contains("Amount")) {
                fluidAmount = tag.getInt("Amount");
                fluidName = tag.getString("FluidName");
            }
        }

        if (fluidAmount <= 0) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "hexerei_cauldron",
                    "Hexerei Mixing Cauldron is currently EMPTY (0 mB fluid).",
                    "Right-click the cauldron with a Water Bucket (or Tallow, Blood, or Lava depending on the Book of Shadows recipe) before adding ingredients."
            ));
        } else if (heatSourceOk) {
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "hexerei_cauldron",
                    "Hexerei Mixing Cauldron is heated by " + belowId + " and contains " + fluidAmount + " mB of "
                            + (fluidName.isBlank() ? "fluid" : fluidName) + ".",
                    ""
            ));
        }
    }

    private static boolean isHexereiHeatBlock(String id) {
        return id.equals("minecraft:fire")
                || id.equals("minecraft:soul_fire")
                || id.equals("minecraft:lava")
                || id.equals("minecraft:magma_block")
                || id.equals("minecraft:campfire")
                || id.equals("minecraft:soul_campfire")
                || id.contains("campfire")
                || id.contains("stove")
                || id.contains("brazier")
                || id.contains("magma");
    }

    // -------------------------------------------------------------------------
    // Wave 4b — Deeper and Darker: The Otherside Portal & Heart of the Deep
    // -------------------------------------------------------------------------
    private static void checkDeeperDarkerDiagnostics(
            ServerLevel level,
            StageInspector.StageProfile stages,
            BlockPos targetPos,
            String targetBlockId,
            ItemStack mainhand,
            ItemStack offhand,
            List<String> hotbarAndKeyItems,
            List<DiagnosticFinding> out
    ) {
        boolean lookingAtPortal = targetBlockId.equals("deeperdarker:otherside_portal");
        boolean lookingAtFrame = targetBlockId.equals("minecraft:reinforced_deepslate");
        boolean holdingHeart = isHoldingItem(mainhand, offhand, "deeperdarker:heart_of_the_deep");

        if (!lookingAtPortal && !lookingAtFrame) {
            if (holdingHeart) {
                checkDeeperDarkerHeldOnly(stages, mainhand, offhand, out);
            }
            return;
        }

        if (lookingAtPortal) {
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "deeperdarker_otherside",
                    "This Otherside Portal (deeperdarker:otherside_portal) is active and leads to The Otherside dimension.",
                    "Watch out for Stalkers, Shriek Worms, and Shattered elites inside — bring Resonarium/Tier 3+ combat gear and clear Sculk Jaw traps."
            ));
            if (stages.partyTier() < 3) {
                out.add(new DiagnosticFinding(
                        Severity.WARN,
                        "deeperdarker_otherside",
                        "Player is at Party Tier " + stages.partyTier() + ", while Deeper & Darker (The Otherside) is balanced for Tier 3-4+ progression.",
                        "Gear up to at least Tier 3 (Scorched Depths) before pushing deep into The Otherside or Ancient Temples."
                ));
            }
            return;
        }

        // Looking at minecraft:reinforced_deepslate (Ancient City Otherside Portal frame)
        boolean portalActiveNearby = false;
        int frameSculkVeins = 0;
        for (int dx = -8; dx <= 8; dx++) {
            for (int dy = -5; dy <= 5; dy++) {
                for (int dz = -8; dz <= 8; dz++) {
                    BlockPos p = targetPos.offset(dx, dy, dz);
                    String id = blockIdOf(level.getBlockState(p));
                    if (id.equals("deeperdarker:otherside_portal")) {
                        portalActiveNearby = true;
                    } else if (id.equals("minecraft:sculk_vein") && isAdjacentToBlock(level, p, "minecraft:reinforced_deepslate")) {
                        frameSculkVeins++;
                    }
                }
            }
        }

        boolean hasHeart = holdingHeart;
        if (!hasHeart && hotbarAndKeyItems != null) {
            for (String entry : hotbarAndKeyItems) {
                if (entry.contains("deeperdarker:heart_of_the_deep")) {
                    hasHeart = true;
                    break;
                }
            }
        }

        if (portalActiveNearby) {
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "deeperdarker_otherside",
                    "This Reinforced Deepslate frame already has an active Otherside Portal nearby!",
                    ""
            ));
        } else {
            if (frameSculkVeins > 0) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "deeperdarker_otherside",
                        "Found " + frameSculkVeins + " Sculk Vein block(s) still clinging to the Reinforced Deepslate portal frame!",
                        "Clear EVERY single Sculk Vein off the inner edges of the Ancient City Reinforced Deepslate frame — even one leftover Sculk Vein prevents lighting the Otherside Portal."
                ));
            }
            if (!hasHeart) {
                out.add(new DiagnosticFinding(
                        Severity.WARN,
                        "deeperdarker_otherside",
                        "No Heart of the Deep (deeperdarker:heart_of_the_deep) detected in your hands or inventory.",
                        "Defeat a Warden to obtain a Heart of the Deep, remove all Sculk Veins from the Reinforced Deepslate frame, and right-click the inner frame with the Heart of the Deep."
                ));
            } else if (frameSculkVeins == 0) {
                out.add(new DiagnosticFinding(
                        Severity.INFO,
                        "deeperdarker_otherside",
                        "Reinforced Deepslate frame has 0 nearby Sculk Veins and you have a Heart of the Deep ready!",
                        "Right-click the inner Reinforced Deepslate frame with your Heart of the Deep to ignite the Otherside Portal (make sure the whole inner rectangle is open air)."
                ));
            }
        }

        if (stages.partyTier() < 3) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "deeperdarker_otherside",
                    "Player is at Party Tier " + stages.partyTier() + "; The Otherside is recommended for Party Tier 3-4+.",
                    "You can scout Ancient Cities earlier, but bringing Tier 3+ gear (Netherite/Resonarium/Tier 3 magic) is strongly recommended before entering The Otherside."
            ));
        }
    }

    private static void checkDeeperDarkerHeldOnly(
            StageInspector.StageProfile stages,
            ItemStack mainhand,
            ItemStack offhand,
            List<DiagnosticFinding> out
    ) {
        if (!isHoldingItem(mainhand, offhand, "deeperdarker:heart_of_the_deep")) {
            return;
        }
        out.add(new DiagnosticFinding(
                Severity.INFO,
                "deeperdarker_otherside",
                "Player is holding a Heart of the Deep (used to open Deeper & Darker's Otherside Portal).",
                "Find the large Reinforced Deepslate portal frame in the center of an Ancient City, break ALL Sculk Veins touching the inner frame, and right-click the frame with the Heart of the Deep."
        ));
        if (stages.partyTier() < 3) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "deeperdarker_otherside",
                    "Party Tier is currently " + stages.partyTier() + "; The Otherside is balanced for Tier 3-4+ combat.",
                    "Stock up on hearty meals and Tier 3+ gear before stepping through."
            ));
        }
    }

    private static boolean isAdjacentToBlock(ServerLevel level, BlockPos pos, String expectedId) {
        for (Direction dir : Direction.values()) {
            if (expectedId.equals(blockIdOf(level.getBlockState(pos.relative(dir))))) {
                return true;
            }
        }
        return false;
    }

    // -------------------------------------------------------------------------
    // Generic Modded Machines: FE Energy & Fluid Tanks
    // -------------------------------------------------------------------------
    private static void checkGenericMachineDiagnostics(
            BlockState state,
            String blockId,
            NbtSanitizer.BlockEntityInspection be,
            List<DiagnosticFinding> out
    ) {
        if (be == null) {
            return;
        }
        if (be.energy() != null && be.energy().capacity() > 0 && be.energy().stored() == 0 && be.energy().canReceive()
                && !blockId.equals("refinedstorage:controller")
                && !blockId.equals("mekanism:metallurgic_infuser")
                && !blockId.contains("infusing_factory")
                && !blockId.equals("mekanism:digital_miner")
                && !blockId.equals("mekanism:sps_port")) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "machine_power",
                    blockId + " has 0 / " + be.energy().capacity() + " FE stored.",
                    "Connect an RF generator (e.g., Thermal Dynamo, Ender IO Stirling Generator) via Thermal Fluxducts, Pipez Energy Pipe, or Ender IO Energy Conduits."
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
            if (allEmpty && totalCap > 0
                    && !blockId.startsWith("tconstruct:")
                    && !blockId.equals("bloodmagic:altar")
                    && !blockId.equals("hexerei:mixing_cauldron")) {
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

    // -------------------------------------------------------------------------
    // Shared Helpers
    // -------------------------------------------------------------------------
    private static boolean isRefinedStorageBlock(String id) {
        return id.startsWith("refinedstorage:")
                || id.startsWith("extrastorage:")
                || id.startsWith("cabletiers:")
                || id.startsWith("refinedstorageaddons:");
    }

    private static int readEnergyStored(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) {
            return -1;
        }
        final int[] stored = new int[]{-1};
        try {
            be.getCapability(ForgeCapabilities.ENERGY).ifPresent(e -> stored[0] = e.getEnergyStored());
        } catch (Throwable ignored) {
        }
        if (stored[0] >= 0) {
            return stored[0];
        }
        CompoundTag tag = safeSaveNbt(be);
        if (tag.contains("Energy")) {
            return tag.getInt("Energy");
        }
        return -1;
    }

    private static int readIntNbt(ServerLevel level, BlockPos pos, String key) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) {
            return 0;
        }
        return safeSaveNbt(be).getInt(key);
    }

    private static boolean hasAnyItemInBlockEntity(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) {
            return false;
        }
        final boolean[] found = new boolean[]{false};
        try {
            be.getCapability(ForgeCapabilities.ITEM_HANDLER).ifPresent(handler -> {
                for (int i = 0; i < Math.min(handler.getSlots(), 27); i++) {
                    if (!handler.getStackInSlot(i).isEmpty()) {
                        found[0] = true;
                        break;
                    }
                }
            });
        } catch (Throwable ignored) {
        }
        if (found[0]) {
            return true;
        }
        CompoundTag tag = safeSaveNbt(be);
        if (tag.contains("inventory", Tag.TAG_COMPOUND)) {
            CompoundTag inv = tag.getCompound("inventory");
            if (inv.contains("Items", Tag.TAG_LIST) && !inv.getList("Items", Tag.TAG_COMPOUND).isEmpty()) {
                return true;
            }
        }
        if (tag.contains("Items", Tag.TAG_LIST) && !tag.getList("Items", Tag.TAG_COMPOUND).isEmpty()) {
            return true;
        }
        return false;
    }

    private static CompoundTag safeSaveNbt(BlockEntity be) {
        if (be == null) {
            return new CompoundTag();
        }
        try {
            return be.saveWithoutMetadata();
        } catch (Throwable ignored) {
            return new CompoundTag();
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
        CompoundTag tag = safeSaveNbt(be);
        return tag.contains("tank") && tag.getCompound("tank").getInt("Amount") > 0;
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

    private static String itemIdOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return key != null ? key.toString() : "";
    }

    private static int inferFallbackItemOrBlockTier(String id) {
        if (id == null || id.isBlank()) {
            return 0;
        }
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
                || id.equals("thermal:machine_frame")
                || id.startsWith("thermal:machine_")
                || id.startsWith("thermal:dynamo_")
                || id.equals("mob_grinding_utils:saw")
                || id.equals("aether:altar")
                || id.equals("aether:freezer")) {
            return 2;
        }
        if (id.startsWith("minecraft:netherite_")
                || id.equals("tconstruct:foundry_controller")
                || id.equals("tconstruct:scorched_alloyer")
                || id.equals("irons_spellbooks:blaze_spell_book")
                || id.equals("irons_spellbooks:necronomicon_spell_book")
                || id.startsWith("refinedstorage:")
                || id.startsWith("extrastorage:")
                || id.equals("enderio:primitive_alloy_smelter")
                || id.equals("enderio:alloy_smelter")
                || id.equals("enderio:sag_mill")
                || id.equals("enderio:slice_and_splice")
                || id.equals("enderio:soul_binder")
                || id.equals("enderio:powered_spawner")
                || id.startsWith("industrialforegoing:machine_frame")
                || id.equals("occultism:storage_controller")
                || id.equals("occultism:dimensional_mineshaft")
                || id.equals("occultism:golden_sacrificial_bowl")
                || id.equals("malum:spirit_altar")
                || id.equals("forbidden_arcanus:hephaestus_forge")
                || id.equals("botania:alfheim_portal")) {
            return 3;
        }
        if (id.equals("irons_spellbooks:netherite_spell_book")
                || id.equals("irons_spellbooks:dragonskin_spell_book")
                || id.equals("ars_nouveau:archmage_spell_book")
                || id.equals("rsinfinitybooster:dimension_card")
                || id.startsWith("mekanism:")
                || id.startsWith("mekanismgenerators:")
                || id.startsWith("mekanismtools:")) {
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
