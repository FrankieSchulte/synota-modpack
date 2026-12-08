package com.synota.oracle.context;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.synota.oracle.context.WorldContextSnapshot.DiagnosticFinding;
import com.synota.oracle.context.WorldContextSnapshot.ItemLockDiagnosis;
import com.synota.oracle.context.WorldContextSnapshot.Severity;
import com.synota.oracle.context.WorldContextSnapshot.TargetLockDiagnosis;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Lightweight deterministic pre-checks run server-side before invoking the AI backend.
 * Flags concrete issues across Synota 2.0 (NeoForge 1.21.1) stage locks, Productive Metalworks
 * (Foundry/Fuel/Drain/Casting), Silent Gear & Silent Gear Metalworks, Powah! (Reactor, Energizing Orb,
 * Thermo/Magmator/Solar/Furnator/Ender Cell), Flux Networks, Functional Storage (Drawers/Void/Controller),
 * Compact Machines, Apothic Enchanting (Eterna/Quanta/Arcana & bookshelf obstructions), Scorched Guns,
 * Reliquified Artifacts / Relics / Reliquary, Enigmatic Legacy+ Cursed Ring, Occultism, Malum,
 * Forbidden & Arcanus (Hephaestus Forge), Refined Storage 2, Ender IO, Mekanism, Hexerei, Ars Nouveau,
 * and generic NeoForge BlockCapability FE/fluid machines.
 */
public final class DiagnosticEngine {
    public static final TagKey<Item> TIER_1_LOCKED_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_1_locked"));
    public static final TagKey<Item> TIER_2_LOCKED_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_2_locked"));
    public static final TagKey<Item> TIER_3_LOCKED_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_3_locked"));
    public static final TagKey<Item> TIER_4_LOCKED_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_4_locked"));
    public static final TagKey<Item> TIER_5_LOCKED_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_5_locked"));

    public static final TagKey<Block> TIER_1_ORES = BlockTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_1_ores"));
    public static final TagKey<Block> TIER_2_ORES = BlockTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_2_ores"));
    public static final TagKey<Block> TIER_3_ORES = BlockTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_3_ores"));
    public static final TagKey<Block> TIER_4_ORES = BlockTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_4_ores"));

    /**
     * Non-X-ray fallback ore tier table (supplements #synota:tier_*_ores data tags for Synota 2.0
     * NeoForge 1.21.1 worlds).
     */
    private static final Map<String, Integer> FALLBACK_ORE_TIERS = Map.ofEntries(
            // Tier 1 Overworld
            Map.entry("minecraft:iron_ore", 1),
            Map.entry("minecraft:deepslate_iron_ore", 1),
            Map.entry("scguns:anthralite_ore", 1),
            Map.entry("scguns:deepslate_anthralite_ore", 1),
            Map.entry("scguns:sulfur_ore", 1),
            Map.entry("scguns:deepslate_sulfur_ore", 1),
            Map.entry("scguns:phosphorite", 1),
            // Tier 2 Overworld & Aether
            Map.entry("minecraft:diamond_ore", 2),
            Map.entry("minecraft:deepslate_diamond_ore", 2),
            Map.entry("minecraft:emerald_ore", 2),
            Map.entry("minecraft:deepslate_emerald_ore", 2),
            Map.entry("oritech:nickel_ore", 2),
            Map.entry("oritech:deepslate_nickel_ore", 2),
            Map.entry("aether:ambrosium_ore", 2),
            Map.entry("aether:zanite_ore", 2),
            Map.entry("aether:gravitite_ore", 2),
            Map.entry("deep_aether:skyjade_ore", 2),
            Map.entry("aethersdelight:arkenium_ore", 2),
            // Tier 3 Nether, Eternal Starlight & Magic Ores
            Map.entry("minecraft:ancient_debris", 3),
            Map.entry("silentgear:crimson_iron_ore", 3),
            Map.entry("scguns:nether_sulfur_ore", 3),
            Map.entry("scguns:vehement_coal_ore", 3),
            Map.entry("evilcraft:dark_ore", 3),
            Map.entry("evilcraft:dark_ore_deepslate", 3),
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
            // Tier 4 Endgame & End Ores
            Map.entry("mekanism:osmium_ore", 4),
            Map.entry("mekanism:deepslate_osmium_ore", 4),
            Map.entry("mekanism:uranium_ore", 4),
            Map.entry("mekanism:deepslate_uranium_ore", 4),
            Map.entry("mekanism:fluorite_ore", 4),
            Map.entry("mekanism:deepslate_fluorite_ore", 4),
            Map.entry("oritech:platinum_ore", 4),
            Map.entry("oritech:deepslate_platinum_ore", 4),
            Map.entry("oritech:endstone_platinum_ore", 4),
            Map.entry("silentgear:azure_silver_ore", 4)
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
            "minecraft:trial_spawner",
            "minecraft:vault",
            "aether:sun_altar",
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

    public static int getTaggedRequiredTierForItem(ItemStack stack) {
        if (stack != null && !stack.isEmpty()) {
            if (stack.is(TIER_5_LOCKED_ITEMS)) return 5;
            if (stack.is(TIER_4_LOCKED_ITEMS)) return 4;
            if (stack.is(TIER_3_LOCKED_ITEMS)) return 3;
            if (stack.is(TIER_2_LOCKED_ITEMS)) return 2;
            if (stack.is(TIER_1_LOCKED_ITEMS)) return 1;
        }
        return 0;
    }

    public static int getRequiredTierForItem(ItemStack stack, String itemId) {
        int tagged = getTaggedRequiredTierForItem(stack);
        if (tagged > 0) {
            return tagged;
        }
        return inferFallbackItemOrBlockTier(itemId);
    }

    /**
     * Checks mainhand first (then offhand) against {@code #synota:tier_1_locked..tier_5_locked},
     * live AStages item restrictions, and conservative fallback tier rules.
     */
    public static ItemLockDiagnosis diagnoseHeldItemLock(
            ServerPlayer player,
            StageInspector.StageProfile stages,
            ItemStack mainhand,
            ItemStack offhand
    ) {
        ItemLockDiagnosis mainLock = diagnoseItemLock(player, stages, mainhand, "mainhand");
        if (mainLock != null) {
            return mainLock;
        }
        return diagnoseItemLock(player, stages, offhand, "offhand");
    }

    public static ItemLockDiagnosis diagnoseItemLock(
            ServerPlayer player,
            StageInspector.StageProfile stages,
            ItemStack stack,
            String handLabel
    ) {
        if (stages == null || stack == null || stack.isEmpty()) {
            return null;
        }
        String itemId = itemIdOf(stack);
        String displayName = stack.getHoverName().getString();
        int currentTier = stages.partyTier();

        // 1. Canonical #synota:tier_1_locked..tier_5_locked item tags
        int taggedTier = getTaggedRequiredTierForItem(stack);
        if (taggedTier > 0 && currentTier < taggedTier) {
            String stage = tierStageId(taggedTier);
            return new ItemLockDiagnosis(
                    handLabel,
                    itemId,
                    displayName,
                    taggedTier,
                    stage,
                    currentTier,
                    "synota_tag",
                    unlockHintForTier(taggedTier)
            );
        }

        // 2. Live AStages item/mod/tag restriction reflection (fail-safe)
        String astagesStage = StageInspector.findAStagesItemRestrictionStage(player, stages, stack);
        if (astagesStage != null && !astagesStage.isBlank()) {
            int reqTier = StageInspector.tierForStageId(astagesStage);
            return new ItemLockDiagnosis(
                    handLabel,
                    itemId,
                    displayName,
                    reqTier,
                    astagesStage,
                    currentTier,
                    "astages",
                    unlockHintForStage(astagesStage, reqTier)
            );
        }

        // 3. Conservative fallback tier table (works even if tags aren't loaded in standalone dev)
        int fallbackTier = inferFallbackItemOrBlockTier(itemId);
        if (fallbackTier > 0 && currentTier < fallbackTier) {
            String stage = tierStageId(fallbackTier);
            return new ItemLockDiagnosis(
                    handLabel,
                    itemId,
                    displayName,
                    fallbackTier,
                    stage,
                    currentTier,
                    "fallback_tier",
                    unlockHintForTier(fallbackTier)
            );
        }
        return null;
    }

    /**
     * Checks a looked-at block/workstation/portal for stage locks while strictly respecting
     * non-X-ray ore masking (masked ores NEVER leak their hidden block identity).
     */
    public static TargetLockDiagnosis diagnoseTargetBlockLock(
            ServerPlayer player,
            StageInspector.StageProfile stages,
            BlockState targetState,
            String targetBlockId,
            boolean targetIsMaskedOre
    ) {
        if (stages == null || targetIsMaskedOre || targetBlockId == null || targetBlockId.isBlank()) {
            return null;
        }
        int currentTier = stages.partyTier();
        String displayName = targetState != null
                ? targetState.getBlock().getName().getString()
                : targetBlockId;

        if (targetBlockId.equals("minecraft:nether_portal") && currentTier < 3) {
            return new TargetLockDiagnosis(
                    targetBlockId,
                    displayName,
                    3,
                    tierStageId(3),
                    currentTier,
                    "dimension_gate",
                    unlockHintForTier(3)
            );
        }
        if ((targetBlockId.equals("minecraft:end_portal_frame") || targetBlockId.equals("minecraft:end_portal")) && currentTier < 4) {
            return new TargetLockDiagnosis(
                    targetBlockId,
                    displayName,
                    4,
                    tierStageId(4),
                    currentTier,
                    "dimension_gate",
                    unlockHintForTier(4)
            );
        }
        if (targetBlockId.equals("aether:aether_portal") && currentTier < 2) {
            return new TargetLockDiagnosis(
                    targetBlockId,
                    displayName,
                    2,
                    tierStageId(2),
                    currentTier,
                    "dimension_gate",
                    unlockHintForTier(2)
            );
        }

        if (targetState != null) {
            Item asItem = targetState.getBlock().asItem();
            if (asItem != Items.AIR) {
                ItemStack blockStack = new ItemStack(asItem);
                int taggedTier = getTaggedRequiredTierForItem(blockStack);
                if (taggedTier > 0 && currentTier < taggedTier) {
                    return new TargetLockDiagnosis(
                            targetBlockId,
                            displayName,
                            taggedTier,
                            tierStageId(taggedTier),
                            currentTier,
                            "synota_tag",
                            unlockHintForTier(taggedTier)
                    );
                }
                String astagesStage = StageInspector.findAStagesItemRestrictionStage(player, stages, blockStack);
                if (astagesStage != null && !astagesStage.isBlank()) {
                    int reqTier = StageInspector.tierForStageId(astagesStage);
                    return new TargetLockDiagnosis(
                            targetBlockId,
                            displayName,
                            reqTier,
                            astagesStage,
                            currentTier,
                            "astages",
                            unlockHintForStage(astagesStage, reqTier)
                    );
                }
            }
        }

        int fallbackTier = inferFallbackItemOrBlockTier(targetBlockId);
        if (fallbackTier > 0 && currentTier < fallbackTier) {
            return new TargetLockDiagnosis(
                    targetBlockId,
                    displayName,
                    fallbackTier,
                    tierStageId(fallbackTier),
                    currentTier,
                    "fallback_tier",
                    unlockHintForTier(fallbackTier)
            );
        }
        return null;
    }

    public static List<DiagnosticFinding> runDiagnostics(
            ServerPlayer player,
            ServerLevel level,
            StageInspector.StageProfile stages,
            ItemStack mainhand,
            ItemStack offhand,
            NbtSanitizer.ItemInspection mainhandInspection,
            NbtSanitizer.ItemInspection offhandInspection,
            List<CuriosInspector.EquippedCurio> curios,
            List<WorldContextSnapshot.StatusEffectSummary> activeEffects,
            List<String> hotbarAndKeyItems,
            BlockPos targetPos,
            BlockState targetState,
            String targetBlockId,
            boolean targetIsMaskedOre,
            NbtSanitizer.BlockEntityInspection targetBe
    ) {
        List<DiagnosticFinding> findings = new ArrayList<>();

        // 1. Stage-lock checks on held items, player Curios/Data Components/effects/trophies & target block
        checkHeldItemGate(player, stages, mainhand, "mainhand", findings);
        checkHeldItemGate(player, stages, offhand, "offhand", findings);
        checkPlayerGearAndStatusDiagnostics(
                level,
                stages,
                mainhand,
                offhand,
                mainhandInspection,
                offhandInspection,
                curios,
                activeEffects,
                hotbarAndKeyItems,
                findings
        );
        if (targetPos != null && targetState != null && targetBlockId != null) {
            checkTargetBlockGate(player, stages, targetState, targetBlockId, targetIsMaskedOre, findings);
            checkProductiveMetalworksDiagnostics(level, targetPos, targetState, targetBlockId, targetBe, findings);
            checkPowahDiagnostics(level, targetPos, targetState, targetBlockId, targetBe, findings);
            checkFluxNetworksDiagnostics(level, targetPos, targetBlockId, targetBe, findings);
            checkFunctionalStorageDiagnostics(level, targetPos, targetBlockId, targetBe, findings);
            checkCompactMachinesDiagnostics(level, targetPos, targetBlockId, targetBe, mainhand, offhand, hotbarAndKeyItems, findings);
            checkApothicEnchantingDiagnostics(level, targetPos, targetBlockId, findings);
            checkScorchedGunsBlockDiagnostics(targetBlockId, targetBe, findings);
            checkWave5HomesteadDiagnostics(level, targetPos, targetBlockId, targetBe, findings);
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
            checkGenericMachineDiagnostics(targetState, targetBlockId, targetBe, findings);
        } else {
            checkCardboardBoxHeldOnly(mainhand, offhand, findings);
        }

        return List.copyOf(findings);
    }

    private static void checkPlayerGearAndStatusDiagnostics(
            ServerLevel level,
            StageInspector.StageProfile stages,
            ItemStack mainhand,
            ItemStack offhand,
            NbtSanitizer.ItemInspection mainhandInspection,
            NbtSanitizer.ItemInspection offhandInspection,
            List<CuriosInspector.EquippedCurio> curios,
            List<WorldContextSnapshot.StatusEffectSummary> activeEffects,
            List<String> hotbarAndKeyItems,
            List<DiagnosticFinding> out
    ) {
        // Curios checks: Enigmatic Legacy+ Ring of the Seven Curses + Reliquified Artifacts / Relics / Reliquary
        List<String> relicArtifacts = new ArrayList<>();
        if (curios != null) {
            for (CuriosInspector.EquippedCurio curio : curios) {
                String cid = curio.itemId();
                if ("enigmaticlegacyplus:cursed_ring".equals(cid) || "enigmaticlegacy:cursed_ring".equals(cid)) {
                    out.add(new DiagnosticFinding(
                            Severity.INFO,
                            "curios_cursed_ring",
                            "Player has Enigmatic Legacy+'s Ring of the Seven Curses equipped (" + cid
                                    + ": doubles incoming damage, makes neutral mobs hostile, fire burns endlessly, etc.).",
                            "Keep in mind the Ring of the Seven Curses is opt-in and permanent unless removed with a Curse-cleansing method or admin command."
                    ));
                } else if (cid.startsWith("artifacts:") || cid.startsWith("relics:") || cid.startsWith("reliquified_artifacts:")) {
                    String entry = curio.displayName() + " (" + cid + ")";
                    if (curio.componentSummary() != null && !curio.componentSummary().isBlank()) {
                        entry = entry + " [" + curio.componentSummary() + "]";
                    }
                    relicArtifacts.add(entry);
                } else if (cid.startsWith("reliquary:") && curio.componentSummary() != null
                        && curio.componentSummary().toLowerCase(Locale.ROOT).contains("\"enabled\":false")) {
                    out.add(new DiagnosticFinding(
                            Severity.INFO,
                            "reliquary_curio",
                            "Equipped Reliquary accessory " + curio.displayName() + " (" + cid + ") is currently toggled OFF (enabled=false).",
                            "Sneak-right-click or toggle the item in your inventory/hand to re-enable its effect."
                    ));
                }
            }
        }

        // Held item 1.21.1 Data Component checks: Scorched Guns, Silent Gear / Metalworks, Reliquified Artifacts / Relics / Reliquary
        checkHeldSpecialItem(mainhand, mainhandInspection, "mainhand", relicArtifacts, out);
        checkHeldSpecialItem(offhand, offhandInspection, "offhand", relicArtifacts, out);

        if (!relicArtifacts.isEmpty()) {
            int shown = Math.min(relicArtifacts.size(), 4);
            String preview = String.join(", ", relicArtifacts.subList(0, shown))
                    + (relicArtifacts.size() > shown ? " (+" + (relicArtifacts.size() - shown) + " more)" : "");
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "reliquified_artifacts",
                    "Detected " + relicArtifacts.size() + " Reliquified Artifact/Relic item(s): " + preview + ".",
                    "Reliquified Artifacts adds Relics-style XP leveling and ability upgrades to Artifacts curios — actively trigger their effects to gain XP and spend ability points in the Relic Research/Upgrade UI."
            ));
        }

        // Compact Machines pocket dimension reminder
        if (level != null && "compactmachines:compact_world".equals(level.dimension().location().toString())) {
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "compact_machines",
                    "Player is currently inside a Compact Machines pocket room (compactmachines:compact_world).",
                    "Sneak + Right-Click with a Personal Shrinking Device to exit back to the machine block, use Tunnels to route FE/items/fluids/RS2 cables through walls, and claim + force-load this room chunk with FTB Chunks if automation must stay active."
            ));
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

    private static void checkHeldSpecialItem(
            ItemStack stack,
            NbtSanitizer.ItemInspection inspection,
            String handLabel,
            List<String> relicArtifactsOut,
            List<DiagnosticFinding> out
    ) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        String itemId = itemIdOf(stack);
        JsonObject comps = inspection != null ? inspection.sanitizedNbt() : null;

        // 1. Scorched Guns Neoforged (scguns:*)
        if (itemId.startsWith("scguns:")) {
            Integer ammo = findIntInJson(comps, "AmmoCount", "ammo", "scguns:ammo", "Ammo");
            Boolean ignoreAmmo = findBoolInJson(comps, "IgnoreAmmo", "ignore_ammo");
            if (ammo != null && !Boolean.TRUE.equals(ignoreAmmo)) {
                if (ammo <= 0) {
                    out.add(new DiagnosticFinding(
                            Severity.WARN,
                            "scguns_ammo",
                            "Scorched Guns weapon in " + handLabel + " (" + itemId + ") has 0 ammo loaded!",
                            "Keep matching cartridges or shells in your inventory and press R (Synota reload key) to reload; press Page Down to modify attachments."
                    ));
                } else {
                    out.add(new DiagnosticFinding(
                            Severity.INFO,
                            "scguns_ammo",
                            "Scorched Guns weapon in " + handLabel + " (" + itemId + ") has " + ammo + " round(s) loaded.",
                            "Reload with R and open attachment modification with Page Down (block-griefing explosions and nightly raids are disabled in Synota 2.0)."
                    ));
                }
            }
            return;
        }

        // 2. Silent Gear Metalworks casts (sgearmetalworks:*) & Silent Gear tools/weapons/armor (silentgear:*)
        if (itemId.startsWith("sgearmetalworks:")) {
            if (itemId.contains("cast")) {
                out.add(new DiagnosticFinding(
                        Severity.INFO,
                        "sgearmetalworks",
                        "Holding Silent Gear Metalworks cast (" + itemId + ") in " + handLabel + ".",
                        "Place this cast on a Productive Metalworks Casting Table beneath a Foundry Drain to pour molten Silent Gear alloys (Crimson Iron, Crimson Steel, Azure Silver, Azure Electrum, Blaze Gold) directly into tool or armor parts."
                ));
            }
            return;
        }
        if (itemId.startsWith("silentgear:")) {
            if (stack.isDamageableItem() && stack.getMaxDamage() > 0) {
                int remaining = stack.getMaxDamage() - stack.getDamageValue();
                if (remaining <= 1 || remaining <= Math.max(1, stack.getMaxDamage() / 10)) {
                    out.add(new DiagnosticFinding(
                            Severity.WARN,
                            "silent_gear",
                            "Silent Gear item in " + handLabel + " (" + itemId + ") is broken or critically low (" + remaining + "/" + stack.getMaxDamage() + " durability).",
                            "Silent Gear equipment never disappears when broken — repair it using a Silent Gear Repair Kit or matching main material in a crafting grid (or open Silent Gear item info with Keypad 4)."
                    ));
                }
            }
            return;
        }

        // 3. Reliquified Artifacts / Relics held in hand
        if (itemId.startsWith("artifacts:") || itemId.startsWith("relics:") || itemId.startsWith("reliquified_artifacts:")) {
            String summary = stack.getHoverName().getString() + " (" + itemId + " in " + handLabel + ")";
            if (comps != null && comps.size() > 0) {
                String raw = comps.toString();
                summary = summary + " [" + (raw.length() > 110 ? raw.substring(0, 110) + "..." : raw) + "]";
            }
            relicArtifactsOut.add(summary);
            return;
        }

        // 4. Reliquary Reincarnations (reliquary:*)
        if (itemId.startsWith("reliquary:")) {
            Boolean enabled = findBoolInJson(comps, "enabled", "reliquary:enabled");
            if (Boolean.FALSE.equals(enabled)) {
                out.add(new DiagnosticFinding(
                        Severity.INFO,
                        "reliquary",
                        "Reliquary item in " + handLabel + " (" + itemId + ") is currently toggled OFF (enabled=false).",
                        "Sneak + Right-Click while holding it to toggle its effect back ON."
                ));
            }
            if (itemId.equals("reliquary:alkahestry_tome")) {
                Integer charge = findIntInJson(comps, "charge", "reliquary:charge");
                if (charge != null && charge <= 0) {
                    out.add(new DiagnosticFinding(
                            Severity.WARN,
                            "reliquary",
                            "Alkahestry Tome in " + handLabel + " has 0 charge!",
                            "Combine the Alkahestry Tome with Redstone, Redstone Blocks, or Glowstone in a crafting grid to recharge it."
                    ));
                }
            }
        }
    }

    private static void checkHeldItemGate(
            ServerPlayer player,
            StageInspector.StageProfile stages,
            ItemStack stack,
            String handLabel,
            List<DiagnosticFinding> out
    ) {
        ItemLockDiagnosis lock = diagnoseItemLock(player, stages, stack, handLabel);
        if (lock != null) {
            String tierText = lock.requiredTier() > 0
                    ? (" (Party Tier " + lock.requiredTier() + ")")
                    : "";
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "progression_gate",
                    "Item in " + lock.hand() + " (" + lock.itemId() + ") is soft-loot locked — requires "
                            + lock.requiredStage() + tierText
                            + ", while player is at Party Tier " + lock.currentTier() + ".",
                    lock.howToUnlock()
            ));
        }
    }

    private static void checkTargetBlockGate(
            ServerPlayer player,
            StageInspector.StageProfile stages,
            BlockState targetState,
            String blockId,
            boolean targetIsMaskedOre,
            List<DiagnosticFinding> out
    ) {
        TargetLockDiagnosis lock = diagnoseTargetBlockLock(player, stages, targetState, blockId, targetIsMaskedOre);
        if (lock != null) {
            String tierText = lock.requiredTier() > 0
                    ? (" (Party Tier " + lock.requiredTier() + ")")
                    : "";
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "progression_gate",
                    "Target block (" + lock.blockId() + ") is gated to " + lock.requiredStage() + tierText
                            + ", while player is at Party Tier " + lock.currentTier() + ".",
                    lock.howToUnlock()
            ));
        }
    }

    // -------------------------------------------------------------------------
    // Synota 2.0 — Productive Metalworks Foundry (+ Silent Gear Metalworks Casts)
    // -------------------------------------------------------------------------
    private static void checkProductiveMetalworksDiagnostics(
            ServerLevel level,
            BlockPos targetPos,
            BlockState targetState,
            String targetBlockId,
            NbtSanitizer.BlockEntityInspection targetBe,
            List<DiagnosticFinding> out
    ) {
        if (!targetBlockId.startsWith("productivemetalworks:")) {
            return;
        }

        if (targetBlockId.contains("casting_table") || targetBlockId.contains("casting_basin")) {
            boolean hasDrainAboveOrBeside = false;
            for (Direction dir : Direction.values()) {
                String nId = blockIdOf(level.getBlockState(targetPos.relative(dir)));
                if (nId.startsWith("productivemetalworks:") && (nId.contains("tap") || nId.contains("drain"))) {
                    hasDrainAboveOrBeside = true;
                    break;
                }
            }
            if (!hasDrainAboveOrBeside) {
                String above2 = blockIdOf(level.getBlockState(targetPos.above(2)));
                if (above2.startsWith("productivemetalworks:") && (above2.contains("tap") || above2.contains("drain"))) {
                    hasDrainAboveOrBeside = true;
                }
            }
            if (!hasDrainAboveOrBeside) {
                out.add(new DiagnosticFinding(
                        Severity.WARN,
                        "productivemetalworks_casting",
                        "No Productive Metalworks Foundry Tap or Drain detected adjacent to/above this " + targetBlockId + ".",
                        "Place a Foundry Tap on a Foundry Drain directly above the Casting Table/Basin (and place a Silent Gear Metalworks cast on the Casting Table to pour Silent Gear tool/armor parts)."
                ));
            }
            return;
        }

        boolean isFoundryBlock = targetBlockId.contains("foundry")
                || targetBlockId.contains("fire_brick")
                || targetBlockId.contains("tank")
                || targetBlockId.contains("window");
        if (!isFoundryBlock) {
            return;
        }

        BlockPos controllerPos = targetBlockId.contains("foundry_controller")
                ? targetPos
                : findNearestBlockByPrefix(level, targetPos, 4, 3, "productivemetalworks:", "foundry_controller");
        if (controllerPos == null) {
            if (targetBlockId.contains("drain") || targetBlockId.contains("tank")) {
                out.add(new DiagnosticFinding(
                        Severity.WARN,
                        "productivemetalworks_foundry",
                        "No Productive Metalworks Foundry Controller detected within 4 blocks of " + targetBlockId + ".",
                        "Place a Foundry Controller on a flat exterior wall face of your Fire Brick Foundry multiblock."
                ));
            }
            return;
        }

        BlockState ctrlState = level.getBlockState(controllerPos);
        String attachedProp = getPropertyValue(ctrlState, "attached");
        if (attachedProp == null) {
            attachedProp = getPropertyValue(ctrlState, "in_structure");
        }
        boolean unformed = "false".equalsIgnoreCase(attachedProp);
        if (unformed) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "productivemetalworks_foundry",
                    "Productive Metalworks Foundry Controller reports unformed state (" + attachedProp + ").",
                    "Build a hollow rectangular Fire Brick shell with a solid Fire Brick floor, walls at least 1 block high, Foundry Controller on a flat wall face, plus a Foundry Tank and Foundry Drain."
            ));
        }

        List<BlockPos> fuelTanks = new ArrayList<>();
        boolean hasDrain = false;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = -2; dy <= 4; dy++) {
                for (int dz = -4; dz <= 4; dz++) {
                    BlockPos p = controllerPos.offset(dx, dy, dz);
                    String id = blockIdOf(level.getBlockState(p));
                    if (!id.startsWith("productivemetalworks:")) {
                        continue;
                    }
                    if (id.contains("tank")) {
                        fuelTanks.add(p);
                    }
                    if (id.contains("drain")) {
                        hasDrain = true;
                    }
                }
            }
        }

        if (fuelTanks.isEmpty()) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "productivemetalworks_foundry",
                    "No Productive Metalworks Foundry Tank detected in the Foundry walls!",
                    "Place a Foundry Tank in the Foundry wall and fill it with Lava (or another hot fuel) so the Foundry can melt ores and Silent Gear metals."
            ));
        } else {
            boolean anyFuel = false;
            for (BlockPos tankPos : fuelTanks) {
                if (hasFluidInBlockEntity(level, tankPos)) {
                    anyFuel = true;
                    break;
                }
            }
            if (!anyFuel) {
                out.add(new DiagnosticFinding(
                        Severity.WARN,
                        "productivemetalworks_foundry",
                        "Foundry Tank(s) detected, but they are currently EMPTY (0 mB fuel)!",
                        "Right-click the Foundry Tank with a Lava Bucket to supply melting heat."
                ));
            }
        }

        if (!hasDrain) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "productivemetalworks_foundry",
                    "No Productive Metalworks Foundry Drain detected in the Foundry walls.",
                    "Place a Foundry Drain with a Foundry Tap above a Casting Table/Basin to cast ingots, blocks, or Silent Gear Metalworks parts."
            ));
        }
    }

    // -------------------------------------------------------------------------
    // Wave 4 — Powah! (Rearchitected): Reactor, Energizing Orb/Rods, Thermo, Magmator, Solar, Furnator, Ender Cell
    // -------------------------------------------------------------------------
    private static void checkPowahDiagnostics(
            ServerLevel level,
            BlockPos targetPos,
            BlockState targetState,
            String blockId,
            NbtSanitizer.BlockEntityInspection targetBe,
            List<DiagnosticFinding> out
    ) {
        if (!blockId.startsWith("powah:")) {
            return;
        }

        BlockEntity be = level.getBlockEntity(targetPos);
        CompoundTag tag = safeSaveNbt(be);
        int storedFe = targetBe != null && targetBe.energy() != null ? targetBe.energy().stored() : -1;
        int capFe = targetBe != null && targetBe.energy() != null ? targetBe.energy().capacity() : -1;

        // 1. Powah! Reactor multiblock (3x4x3 = 36 blocks)
        if (blockId.startsWith("powah:reactor_")) {
            int reactorBlocks = 0;
            for (int dx = -3; dx <= 3; dx++) {
                for (int dy = -3; dy <= 3; dy++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        if (blockIdOf(level.getBlockState(targetPos.offset(dx, dy, dz))).startsWith("powah:reactor_")) {
                            reactorBlocks++;
                        }
                    }
                }
            }
            String nbtLower = tag.toString().toLowerCase(Locale.ROOT);
            boolean built = tag.getBoolean("built") || nbtLower.contains("built:1b") || reactorBlocks >= 36;
            if (!built) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "powah_reactor",
                        "Powah! Reactor multiblock is incomplete (" + reactorBlocks + "/36 reactor blocks detected nearby).",
                        "Hold 36 matching-tier Powah! Reactor blocks and place one on clear 3x4x3 ground to auto-assemble the full reactor."
                ));
                return;
            }

            boolean hasFluidCoolant = false;
            if (targetBe != null) {
                for (NbtSanitizer.FluidTankSummary tk : targetBe.fluidTanks()) {
                    if (tk.amountMb() > 0) {
                        hasFluidCoolant = true;
                        break;
                    }
                }
            }
            if (!hasFluidCoolant) {
                out.add(new DiagnosticFinding(
                        Severity.WARN,
                        "powah_reactor",
                        "Powah! Reactor liquid coolant tank appears EMPTY (0 mB)!",
                        "Pipe Water continuously into the Reactor for cooling, and optionally add Dry Ice/Snow/Ice (solid coolant), Coal/Charcoal (carbon), and Redstone to boost efficiency."
                ));
            }
            boolean hasUraninite = nbtLower.contains("uraninite")
                    || (targetBe != null && targetBe.occupiedSlots() > 0);
            if (!hasUraninite) {
                out.add(new DiagnosticFinding(
                        Severity.WARN,
                        "powah_reactor",
                        "Powah! Reactor appears to have no Uraninite fuel loaded.",
                        "Supply powah:uraninite — in Synota 2.0, Powah uraninite ore is suppressed, so craft Uraninite from Mekanism Uranium in an Energizing Orb (or via the starter recipe in JEI)."
                ));
            }
            if (capFe > 0) {
                out.add(new DiagnosticFinding(
                        Severity.INFO,
                        "powah_reactor",
                        "Powah! Reactor energy buffer: " + storedFe + " / " + capFe + " FE (Synota balanced output: 600 to 64,000 FE/t from Starter to Nitro).",
                        ""
                ));
            }
            return;
        }

        // 2. Energizing Orb & Energizing Rods (4-block default range)
        if (blockId.equals("powah:energizing_orb")) {
            int rods = 0;
            int poweredRods = 0;
            for (int dx = -4; dx <= 4; dx++) {
                for (int dy = -4; dy <= 4; dy++) {
                    for (int dz = -4; dz <= 4; dz++) {
                        BlockPos p = targetPos.offset(dx, dy, dz);
                        if (blockIdOf(level.getBlockState(p)).startsWith("powah:energizing_rod_")) {
                            rods++;
                            if (readEnergyStored(level, p) > 0) {
                                poweredRods++;
                            }
                        }
                    }
                }
            }
            if (rods == 0) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "powah_energizing",
                        "No Powah! Energizing Rods detected within 4 blocks of this Energizing Orb!",
                        "Place one or more Energizing Rods within 4 blocks of the Energizing Orb and supply FE power to the rods (the orb itself does not accept cables)."
                ));
            } else if (poweredRods == 0) {
                out.add(new DiagnosticFinding(
                        Severity.WARN,
                        "powah_energizing",
                        "Detected " + rods + " Energizing Rod(s) nearby, but 0 have FE stored!",
                        "Connect FE cables or a Flux Point directly to the base of each Energizing Rod."
                ));
            } else {
                out.add(new DiagnosticFinding(
                        Severity.INFO,
                        "powah_energizing",
                        "Energizing Orb has " + poweredRods + "/" + rods + " powered Energizing Rod(s) in range.",
                        ""
                ));
            }
            return;
        }
        if (blockId.startsWith("powah:energizing_rod_")) {
            BlockPos orb = findNearestBlock(level, targetPos, 4, 4, "powah:energizing_orb");
            if (orb == null) {
                out.add(new DiagnosticFinding(
                        Severity.WARN,
                        "powah_energizing",
                        "No Powah! Energizing Orb detected within 4 blocks of this Energizing Rod.",
                        "Place an Energizing Orb within 4 blocks (and link with a Powah Wrench if needed)."
                ));
            }
            if (storedFe == 0 && capFe > 0) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "powah_energizing",
                        blockId + " has 0 / " + capFe + " FE stored!",
                        "Connect FE power directly to the base of the Energizing Rod."
                ));
            }
            return;
        }

        // 3. Thermo Generator (heat source directly underneath + Water coolant)
        if (blockId.startsWith("powah:thermo_generator_")) {
            String belowId = blockIdOf(level.getBlockState(targetPos.below()));
            boolean validHeat = belowId.equals("minecraft:lava")
                    || belowId.equals("minecraft:magma_block")
                    || belowId.equals("powah:blazing_crystal_block")
                    || belowId.contains("lava")
                    || belowId.contains("magma")
                    || belowId.contains("blazing_crystal")
                    || belowId.equals("minecraft:fire")
                    || belowId.equals("minecraft:soul_fire");
            if (!validHeat) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "powah_thermo",
                        "Powah! Thermo Generator sits on " + belowId + " instead of a heat source!",
                        "Place Lava, a Magma Block, or a Blazing Crystal Block (highest passive heat) directly underneath the Thermo Generator."
                ));
            }
            boolean hasCoolant = false;
            if (targetBe != null) {
                for (NbtSanitizer.FluidTankSummary tk : targetBe.fluidTanks()) {
                    if (tk.amountMb() > 0) {
                        hasCoolant = true;
                        break;
                    }
                }
            }
            if (!hasCoolant) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "powah_thermo",
                        "Powah! Thermo Generator coolant tank is EMPTY (0 mB)!",
                        "Pipe Water into the Thermo Generator (e.g., from an infinite water source or Sink) — it produces 0 FE without coolant."
                ));
            }
            return;
        }

        // 4. Magmator (fluid lava fuel)
        if (blockId.startsWith("powah:magmator_")) {
            boolean hasLava = false;
            if (targetBe != null) {
                for (NbtSanitizer.FluidTankSummary tk : targetBe.fluidTanks()) {
                    if (tk.amountMb() > 0) {
                        hasLava = true;
                        break;
                    }
                }
            }
            if (!hasLava) {
                out.add(new DiagnosticFinding(
                        Severity.WARN,
                        "powah_magmator",
                        "Powah! Magmator fuel tank is EMPTY (0 mB)!",
                        "Right-click with a Lava Bucket or pipe Lava into the Magmator to generate FE."
                ));
            }
            return;
        }

        // 5. Solar Panel (sky visibility)
        if (blockId.startsWith("powah:solar_panel_")) {
            if (!level.canSeeSky(targetPos.above())) {
                out.add(new DiagnosticFinding(
                        Severity.ERROR,
                        "powah_solar",
                        "Powah! Solar Panel is obstructed from the sky!",
                        "Remove solid blocks above the Solar Panel (or add a Lens of Ender upgrade so it can generate power underground)."
                ));
            }
            return;
        }

        // 6. Furnator (solid fuel)
        if (blockId.startsWith("powah:furnator_") && targetBe != null && targetBe.occupiedSlots() == 0 && storedFe <= 0) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "powah_furnator",
                    "Powah! Furnator has no solid fuel loaded and 0 FE stored.",
                    "Insert Coal, Charcoal, or burnable solid fuel into the Furnator."
            ));
            return;
        }

        // 7. Ender Cell / Ender Gate
        if (blockId.startsWith("powah:ender_cell_") || blockId.startsWith("powah:ender_gate_")) {
            int channel = tag.contains("channel") ? tag.getInt("channel") : 0;
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "powah_ender",
                    blockId + " active on Ender channel " + (channel + 1)
                            + (capFe > 0 ? " (" + storedFe + " / " + capFe + " FE)." : "."),
                    capFe == 0
                            ? "Shift-click Energy Cells or Batteries into an Ender Cell's GUI on this channel to add storage capacity."
                            : ""
            ));
        }
    }

    // -------------------------------------------------------------------------
    // Wave 4 — Flux Networks: Network Binding, Plug/Point Adjacency, Controller & Storage
    // -------------------------------------------------------------------------
    private static void checkFluxNetworksDiagnostics(
            ServerLevel level,
            BlockPos targetPos,
            String blockId,
            NbtSanitizer.BlockEntityInspection targetBe,
            List<DiagnosticFinding> out
    ) {
        if (!blockId.startsWith("fluxnetworks:")) {
            return;
        }
        BlockEntity be = level.getBlockEntity(targetPos);
        CompoundTag tag = safeSaveNbt(be);
        int networkId = -1;
        if (tag.contains("networkID")) {
            networkId = tag.getInt("networkID");
        } else if (tag.contains("network_id")) {
            networkId = tag.getInt("network_id");
        } else if (tag.contains("NetworkID")) {
            networkId = tag.getInt("NetworkID");
        }

        if (networkId <= 0) {
            out.add(new DiagnosticFinding(
                    Severity.ERROR,
                    "fluxnetworks",
                    blockId + " is NOT connected to any Flux Network (networkID=" + networkId + ")!",
                    "Right-click it, open Network Selection to create or pick a Flux Network, and ensure the network has both a Flux Plug (input) and Flux Point (output)."
            ));
            return;
        }

        if (blockId.equals("fluxnetworks:flux_plug")) {
            if (!hasAdjacentEnergyCapability(level, targetPos)) {
                out.add(new DiagnosticFinding(
                        Severity.WARN,
                        "fluxnetworks",
                        "Flux Plug (network #" + networkId + ") is not touching any FE-capable generator, battery, or energy cable!",
                        "Place the Flux Plug directly against an FE power source or energy storage block to feed energy into your Flux Network."
                ));
            } else {
                out.add(new DiagnosticFinding(
                        Severity.INFO,
                        "fluxnetworks",
                        "Flux Plug is bound to Flux Network #" + networkId + " and touching an FE block.",
                        "If transfer seems capped, open the Plug GUI to check Transfer Limit / Bypass Limit and Priority."
                ));
            }
        } else if (blockId.equals("fluxnetworks:flux_point")) {
            if (!hasAdjacentEnergyCapability(level, targetPos)) {
                out.add(new DiagnosticFinding(
                        Severity.WARN,
                        "fluxnetworks",
                        "Flux Point (network #" + networkId + ") is not touching any FE-accepting machine, cable, or battery!",
                        "Place the Flux Point directly against the machine or energy pipe you want to power."
                ));
            } else {
                out.add(new DiagnosticFinding(
                        Severity.INFO,
                        "fluxnetworks",
                        "Flux Point is bound to Flux Network #" + networkId + " and touching an FE block.",
                        "Verify your Flux Plug side has active FE generation and check Transfer Limit / Bypass Limit if throughput looks low."
                ));
            }
        } else if (blockId.equals("fluxnetworks:flux_controller")) {
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "fluxnetworks",
                    "Flux Controller is active on Flux Network #" + networkId + ".",
                    "Open the Wireless Charging tab inside the Flux Controller to enable cross-dimension wireless charging for your inventory, armor, and Curios."
            ));
        } else if (blockId.contains("flux_storage")) {
            long energy = tag.contains("energy") ? tag.getLong("energy")
                    : (targetBe != null && targetBe.energy() != null ? targetBe.energy().stored() : 0L);
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "fluxnetworks",
                    blockId + " on Flux Network #" + networkId + " holds " + energy + " FE.",
                    ""
            ));
        }
    }

    // -------------------------------------------------------------------------
    // Wave 4 — Functional Storage: Drawer Fill %, Lock/Void Upgrades & Storage Controller
    // -------------------------------------------------------------------------
    private static void checkFunctionalStorageDiagnostics(
            ServerLevel level,
            BlockPos targetPos,
            String blockId,
            NbtSanitizer.BlockEntityInspection targetBe,
            List<DiagnosticFinding> out
    ) {
        if (!blockId.startsWith("functionalstorage:")) {
            return;
        }

        BlockEntity be = level.getBlockEntity(targetPos);
        CompoundTag tag = safeSaveNbt(be);
        String nbtLower = tag.toString().toLowerCase(Locale.ROOT);

        // 1. Storage Controller / Controller Extension
        if (blockId.contains("controller")) {
            int linkedCount = -1;
            if (tag.contains("connectedDrawers", Tag.TAG_COMPOUND)) {
                CompoundTag conn = tag.getCompound("connectedDrawers");
                if (conn.contains("connectedDrawers", Tag.TAG_LIST)) {
                    linkedCount = conn.getList("connectedDrawers", Tag.TAG_COMPOUND).size();
                } else if (conn.contains("drawers", Tag.TAG_LIST)) {
                    linkedCount = conn.getList("drawers", Tag.TAG_COMPOUND).size();
                }
            }
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "functionalstorage",
                    "Functional Storage " + (blockId.contains("extension") ? "Controller Extension" : "Storage Controller")
                            + (linkedCount >= 0 ? " (" + linkedCount + " linked drawer(s))." : " detected."),
                    "Use a Linking Tool (right-click Controller, then drawers within range) to connect drawers, and attach a Refined Storage 2 External Storage (high priority) to expose all linked drawers to your RS2 Grid."
            ));
            return;
        }

        // 2. Fluid Drawers
        if (blockId.contains("fluid_")) {
            boolean hasVoid = nbtLower.contains("void_upgrade");
            boolean locked = tag.getBoolean("locked") || nbtLower.contains("locked:1b");
            int fullTanks = 0;
            StringBuilder tankDesc = new StringBuilder();
            if (targetBe != null) {
                for (NbtSanitizer.FluidTankSummary tk : targetBe.fluidTanks()) {
                    if (tk.amountMb() > 0 && tk.capacityMb() > 0) {
                        if (!tankDesc.isEmpty()) tankDesc.append(", ");
                        int pct = (int) Math.min(100, (tk.amountMb() * 100L) / tk.capacityMb());
                        tankDesc.append(tk.fluidId()).append(" ").append(tk.amountMb()).append("/").append(tk.capacityMb()).append(" mB (").append(pct).append("%)");
                        if (pct >= 95) {
                            fullTanks++;
                        }
                    }
                }
            }
            if (fullTanks > 0 && !hasVoid) {
                out.add(new DiagnosticFinding(
                        Severity.WARN,
                        "functionalstorage",
                        "Fluid Drawer is >=95% full (" + tankDesc + ") with NO Void Upgrade installed!",
                        "Install a Functional Storage Void Upgrade to void excess fluid safely, or add Copper/Gold/Diamond/Netherite Storage Upgrades."
                ));
            } else {
                out.add(new DiagnosticFinding(
                        Severity.INFO,
                        "functionalstorage",
                        "Fluid Drawer [" + (locked ? "locked" : "unlocked") + ", " + (hasVoid ? "void upgrade ON" : "no void upgrade")
                                + "]: " + (tankDesc.isEmpty() ? "empty" : tankDesc.toString()) + ".",
                        ""
                ));
            }
            return;
        }

        // 3. Item / Compacting / Ender Drawers & Armory Cabinet
        boolean hasVoid = nbtLower.contains("void_upgrade");
        boolean locked = tag.getBoolean("locked") || nbtLower.contains("locked:1b");
        boolean nearFull = false;
        List<String> slotSummaries = new ArrayList<>();

        if (be != null) {
            try {
                IItemHandler handler = level.getCapability(
                        Capabilities.ItemHandler.BLOCK,
                        targetPos,
                        level.getBlockState(targetPos),
                        be,
                        null
                );
                if (handler != null) {
                    int slots = Math.min(handler.getSlots(), 8);
                    for (int i = 0; i < slots; i++) {
                        ItemStack st = handler.getStackInSlot(i);
                        int limit = handler.getSlotLimit(i);
                        if (!st.isEmpty() && limit > 0) {
                            int pct = (int) Math.min(100, (st.getCount() * 100L) / limit);
                            if (pct >= 95) {
                                nearFull = true;
                            }
                            if (slotSummaries.size() < 4) {
                                slotSummaries.add(itemIdOf(st) + " " + st.getCount() + "/" + limit + " (" + pct + "%)");
                            }
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        if (nearFull && !hasVoid) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "functionalstorage",
                    "Functional Storage drawer is >=95% full (" + String.join(", ", slotSummaries) + ") with NO Void Upgrade installed!",
                    "Insert a Void Upgrade (functionalstorage:void_upgrade) to prevent farm/pipe backstuffing, or add Storage Upgrades (Copper/Gold/Diamond/Netherite) to expand capacity."
            ));
        } else {
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "functionalstorage",
                    "Functional Storage drawer [" + (locked ? "locked" : "unlocked") + ", " + (hasVoid ? "void upgrade ON" : "no void upgrade")
                            + "]: " + (slotSummaries.isEmpty() ? "empty" : String.join(", ", slotSummaries)) + ".",
                    locked ? "" : "Use a Configuration Tool to lock the drawer so emptied slots remember their assigned item."
            ));
        }
    }

    // -------------------------------------------------------------------------
    // Wave 4 — Compact Machines: Machine Cube, Personal Shrinking Device & Tunnels
    // -------------------------------------------------------------------------
    private static void checkCompactMachinesDiagnostics(
            ServerLevel level,
            BlockPos targetPos,
            String blockId,
            NbtSanitizer.BlockEntityInspection targetBe,
            ItemStack mainhand,
            ItemStack offhand,
            List<String> hotbarAndKeyItems,
            List<DiagnosticFinding> out
    ) {
        if (!blockId.startsWith("compactmachines:")) {
            return;
        }

        if (blockId.contains("tunnel")) {
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "compact_machines",
                    "Compact Machines Tunnel (" + blockId + ") detected.",
                    "Match the tunnel wall side with the exterior face of the Compact Machine cube to pipe items, fluids, FE, or Refined Storage 2 cables in and out."
            ));
            return;
        }

        if (blockId.contains("machine")) {
            BlockEntity be = level.getBlockEntity(targetPos);
            CompoundTag tag = safeSaveNbt(be);
            String roomCode = "";
            if (tag.contains("room_code", Tag.TAG_STRING)) {
                roomCode = tag.getString("room_code");
            } else if (tag.contains("room", Tag.TAG_STRING)) {
                roomCode = tag.getString("room");
            }
            boolean hasPsd = isHoldingItem(mainhand, offhand, "compactmachines:personal_shrinking_device")
                    || (hotbarAndKeyItems != null && String.join(" ", hotbarAndKeyItems).contains("compactmachines:personal_shrinking_device"));
            if (!hasPsd) {
                out.add(new DiagnosticFinding(
                        Severity.INFO,
                        "compact_machines",
                        "Compact Machine block" + (roomCode.isBlank() ? "" : " (room: " + roomCode + ")")
                                + " — player is not carrying a Personal Shrinking Device in hotbar/key inventory.",
                        "Craft and right-click with a Personal Shrinking Device (compactmachines:personal_shrinking_device) to enter the pocket room; claim + force-load the interior room with FTB Chunks if machines must stay running."
                ));
            } else {
                out.add(new DiagnosticFinding(
                        Severity.INFO,
                        "compact_machines",
                        "Compact Machine block" + (roomCode.isBlank() ? "" : " (room: " + roomCode + ")") + " ready — Personal Shrinking Device detected.",
                        "Right-click with the Personal Shrinking Device to enter, use Tunnels to route FE/items/fluids through walls, and force-load the interior room with FTB Chunks for always-on farms."
                ));
            }
        }
    }

    // -------------------------------------------------------------------------
    // Wave 4 — Apothic Enchanting (Standalone Enchanting Ladder — NO Apotheosis Affix Loot)
    // -------------------------------------------------------------------------
    private static void checkApothicEnchantingDiagnostics(
            ServerLevel level,
            BlockPos targetPos,
            String blockId,
            List<DiagnosticFinding> out
    ) {
        boolean isTable = blockId.equals("minecraft:enchanting_table")
                || blockId.equals("apothic_enchanting:apothic_enchanting_table");
        boolean isLibrary = blockId.equals("apothic_enchanting:library")
                || blockId.equals("apothic_enchanting:ender_library");
        boolean isShelf = blockId.startsWith("apothic_enchanting:") && blockId.contains("shelf");

        if (isLibrary) {
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "apothic_enchanting",
                    "Apothic Enchanting " + (blockId.contains("ender") ? "Library of Alexandria (Ender Library)" : "Enchantment Library") + " detected.",
                    "Insert enchanted books to store them as enchantment points and extract exact desired levels anytime (note: Synota 2.0 installs standalone Apothic Enchanting only — full Apotheosis affix loot/bosses are NOT installed)."
            ));
            return;
        }
        if (!isTable && !isShelf) {
            return;
        }

        BlockPos tablePos = isTable ? targetPos : findNearestBlock(level, targetPos, 3, 2, "minecraft:enchanting_table");
        if (tablePos == null && isShelf) {
            tablePos = findNearestBlock(level, targetPos, 3, 2, "apothic_enchanting:apothic_enchanting_table");
        }
        if (tablePos == null) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "apothic_enchanting",
                    "No Enchanting Table detected within 3 blocks of " + blockId + ".",
                    "Place Apothic bookshelves in the standard 5x2x5 ring (1 block gap) around an Enchanting Table to boost Eterna, Quanta, and Arcana."
            ));
            return;
        }

        // Check inner 3x2x3 ring for obstructing blocks (torches, carpets, snow layers block bookshelf power!)
        int obstructions = 0;
        Set<String> obstructingIds = new LinkedHashSet<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                for (int dy = 0; dy <= 1; dy++) {
                    BlockState st = level.getBlockState(tablePos.offset(dx, dy, dz));
                    if (!st.isAir()) {
                        obstructions++;
                        if (obstructingIds.size() < 4) {
                            obstructingIds.add(blockIdOf(st));
                        }
                    }
                }
            }
        }

        // Scan outer 5x2x5 ring for vanilla & Apothic bookshelves
        int vanillaShelves = 0;
        int apothicShelves = 0;
        Map<String, Integer> apothicTypes = new LinkedHashMap<>();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) != 2 && Math.abs(dz) != 2) continue;
                for (int dy = 0; dy <= 1; dy++) {
                    String id = blockIdOf(level.getBlockState(tablePos.offset(dx, dy, dz)));
                    if (id.equals("minecraft:bookshelf")) {
                        vanillaShelves++;
                    } else if (id.startsWith("apothic_enchanting:") && id.contains("shelf")) {
                        apothicShelves++;
                        String shortName = id.substring("apothic_enchanting:".length());
                        apothicTypes.merge(shortName, 1, Integer::sum);
                    }
                }
            }
        }

        if (obstructions > 0) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "apothic_enchanting",
                    "Detected " + obstructions + " obstructing block(s) in the 1-block gap around the Enchanting Table: "
                            + String.join(", ", obstructingIds) + "!",
                    "Clear ALL blocks (including torches, carpets, and snow) from the inner 3x2x3 air gap between the Enchanting Table and bookshelves or Eterna/Quanta/Arcana stats will be blocked."
            ));
        }

        String shelfBreakdown = vanillaShelves + " vanilla bookshelf(s), " + apothicShelves + " Apothic shelf(s)"
                + (apothicTypes.isEmpty() ? "" : " " + apothicTypes);
        out.add(new DiagnosticFinding(
                Severity.INFO,
                "apothic_enchanting",
                "Apothic Enchanting setup detected: " + shelfBreakdown + ".",
                "Progression ladder: Seashelf -> Hellshelf -> Deepshelf/Sculkshelf -> Endshelf/Draconic Endshelf boost Eterna (max level), Quanta (variance/treasure), and Arcana (rarity/extra enchants). Standalone Apothic Enchanting only — full Apotheosis affix loot is NOT installed."
        ));
    }

    // -------------------------------------------------------------------------
    // Wave 4 — Scorched Guns Neoforged Workstations & Turrets
    // -------------------------------------------------------------------------
    private static void checkScorchedGunsBlockDiagnostics(
            String blockId,
            NbtSanitizer.BlockEntityInspection targetBe,
            List<DiagnosticFinding> out
    ) {
        if (!blockId.startsWith("scguns:")) {
            return;
        }
        if (blockId.contains("turret")) {
            if (targetBe != null && targetBe.totalSlots() > 0 && targetBe.occupiedSlots() == 0) {
                out.add(new DiagnosticFinding(
                        Severity.WARN,
                        "scguns_turret",
                        "Scorched Guns turret (" + blockId + ") has NO ammunition loaded!",
                        "Insert matching cartridges/shells into the turret's ammo slots so it can defend your base."
                ));
            }
        } else if (blockId.contains("gun_bench") || blockId.contains("macerator") || blockId.contains("press")) {
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "scguns_workstation",
                    "Scorched Guns workstation (" + blockId + ") detected.",
                    "Check JEI for firearm blueprints, Anthralite/Sulfur/Phosphorite ammo recipes, and attachment upgrades (R reloads guns, Page Down modifies attachments)."
            ));
        }
    }

    // -------------------------------------------------------------------------
    // Wave 5 — Brewin' and Chewin' Keg & Animal Feeding Trough
    // -------------------------------------------------------------------------
    private static void checkWave5HomesteadDiagnostics(
            ServerLevel level,
            BlockPos targetPos,
            String blockId,
            NbtSanitizer.BlockEntityInspection targetBe,
            List<DiagnosticFinding> out
    ) {
        if (blockId.equals("brewinandchewin:keg")) {
            int heatBlocks = 0;
            int coldBlocks = 0;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        String nId = blockIdOf(level.getBlockState(targetPos.offset(dx, dy, dz)));
                        if (isHexereiHeatBlock(nId)) {
                            heatBlocks++;
                        } else if (nId.contains("ice") || nId.equals("minecraft:snow_block") || nId.equals("minecraft:powder_snow")) {
                            coldBlocks++;
                        }
                    }
                }
            }
            String tempState = (heatBlocks > coldBlocks)
                    ? ("Warm/Hot (" + heatBlocks + " heat vs " + coldBlocks + " cold blocks nearby)")
                    : (coldBlocks > heatBlocks
                            ? ("Chilly/Cold (" + coldBlocks + " cold vs " + heatBlocks + " heat blocks nearby)")
                            : "Normal (balanced temperature)");
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "brewinandchewin_keg",
                    "Brewin' and Chewin' Keg temperature environment: " + tempState + ".",
                    "Fermenting recipes require specific Keg temperatures (place Ice/Packed Ice/Snow nearby for Cold/Chilly, or Campfire/Magma/Stove/Lava for Warm/Hot; works with Hands-On Delight)."
            ));
            return;
        }

        if (blockId.contains("feeding_trough")) {
            if (targetBe != null && targetBe.totalSlots() > 0 && targetBe.occupiedSlots() == 0) {
                out.add(new DiagnosticFinding(
                        Severity.INFO,
                        "animal_feeding_trough",
                        "Animal Feeding Trough is currently empty.",
                        "Add wheat, carrots, seeds, or matching animal feed so nearby livestock automatically eat and breed."
                ));
            }
        }
    }

    // -------------------------------------------------------------------------
    // Legacy Tinkers' Construct (kept dormant if mod not loaded)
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
                            "Feed FE power directly into the Controller using Powah! Energy Cables, Flux Points, Oritech Energy Pipes, Pipez Energy Pipes, or Ender IO Energy Conduits."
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
                        "Connect Universal Cables, Powah! Energy Cables, Flux Points, Pipez Energy Pipes, or Ender IO Energy Conduits (or insert Redstone in the green power slot for emergency startup)."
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
                        "Open Config -> New Filter -> Tag filter (e.g., 'c:ores') or ItemStack/ModID filter, then click Start."
                ));
            }
            int radius = tag.contains("radius") ? tag.getInt("radius") : -1;
            String radiusNote = (radius >= 0) ? " Current radius=" + radius + " (pack cap: maxRadius=24)." : " Pack cap: maxRadius=24.";
            out.add(new DiagnosticFinding(
                    Severity.INFO,
                    "mekanism_digital_miner",
                    "Digital Miner pack settings:" + radiusNote + " Anchor chunkloading is disabled (use FTB Chunks).",
                    "Note: Spawners, Trial Spawners, Vaults, and Cataclysm boss altars are intentionally blacklisted in mekanism:miner_blacklist."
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
                try {
                    IFluidHandler handler = level.getCapability(
                            Capabilities.FluidHandler.BLOCK,
                            altarPos,
                            level.getBlockState(altarPos),
                            altarBe,
                            null
                    );
                    if (handler != null && handler.getTanks() > 0) {
                        currentBlood = handler.getFluidInTank(0).getAmount();
                        capacity = handler.getTankCapacity(0);
                    }
                } catch (Throwable ignored) {
                }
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
                && !blockId.startsWith("powah:energizing_rod_")
                && !blockId.startsWith("powah:furnator_")
                && !blockId.startsWith("fluxnetworks:")
                && !blockId.equals("mekanism:metallurgic_infuser")
                && !blockId.contains("infusing_factory")
                && !blockId.equals("mekanism:digital_miner")
                && !blockId.equals("mekanism:sps_port")) {
            out.add(new DiagnosticFinding(
                    Severity.WARN,
                    "machine_power",
                    blockId + " has 0 / " + be.energy().capacity() + " FE stored.",
                    "Connect an FE generator (e.g., Powah! Thermo/Magmator/Reactor, Oritech generator, or Ender IO Stirling Generator) via Powah! Cables, Flux Networks, Pipez Energy Pipes, or Ender IO Energy Conduits."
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
                    && !blockId.startsWith("productivemetalworks:")
                    && !blockId.startsWith("powah:thermo_generator_")
                    && !blockId.startsWith("powah:magmator_")
                    && !blockId.startsWith("powah:reactor_")
                    && !blockId.startsWith("functionalstorage:")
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
                || id.startsWith("refinedstorage_quartz_arsenal:")
                || id.startsWith("extrastorage:")
                || id.startsWith("cabletiers:")
                || id.startsWith("refinedstorageaddons:");
    }

    private static boolean hasAdjacentEnergyCapability(ServerLevel level, BlockPos pos) {
        for (Direction dir : Direction.values()) {
            BlockPos neighborPos = pos.relative(dir);
            BlockEntity neighborBe = level.getBlockEntity(neighborPos);
            if (neighborBe == null) {
                continue;
            }
            BlockState neighborState = level.getBlockState(neighborPos);
            try {
                IEnergyStorage cap = level.getCapability(
                        Capabilities.EnergyStorage.BLOCK,
                        neighborPos,
                        neighborState,
                        neighborBe,
                        dir.getOpposite()
                );
                if (cap == null) {
                    cap = level.getCapability(
                            Capabilities.EnergyStorage.BLOCK,
                            neighborPos,
                            neighborState,
                            neighborBe,
                            null
                    );
                }
                if (cap != null) {
                    return true;
                }
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    private static BlockPos findNearestBlockByPrefix(
            ServerLevel level,
            BlockPos center,
            int rHoriz,
            int rVert,
            String namespacePrefix,
            String requiredSubstring
    ) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int dx = -rHoriz; dx <= rHoriz; dx++) {
            for (int dy = -rVert; dy <= rVert; dy++) {
                for (int dz = -rHoriz; dz <= rHoriz; dz++) {
                    BlockPos p = center.offset(dx, dy, dz);
                    String id = blockIdOf(level.getBlockState(p));
                    if (id.startsWith(namespacePrefix) && id.contains(requiredSubstring)) {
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

    private static Integer findIntInJson(JsonObject obj, String... keys) {
        if (obj == null || obj.size() == 0) {
            return null;
        }
        for (String key : keys) {
            if (obj.has(key) && obj.get(key).isJsonPrimitive()) {
                try {
                    return obj.get(key).getAsInt();
                } catch (Throwable ignored) {
                }
            }
        }
        for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
            if (entry.getValue() instanceof JsonObject child) {
                Integer nested = findIntInJson(child, keys);
                if (nested != null) {
                    return nested;
                }
            }
        }
        return null;
    }

    private static Boolean findBoolInJson(JsonObject obj, String... keys) {
        if (obj == null || obj.size() == 0) {
            return null;
        }
        for (String key : keys) {
            if (obj.has(key) && obj.get(key).isJsonPrimitive()) {
                try {
                    if (obj.get(key).getAsJsonPrimitive().isBoolean()) {
                        return obj.get(key).getAsBoolean();
                    }
                    if (obj.get(key).getAsJsonPrimitive().isNumber()) {
                        return obj.get(key).getAsInt() != 0;
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
            if (entry.getValue() instanceof JsonObject child) {
                Boolean nested = findBoolInJson(child, keys);
                if (nested != null) {
                    return nested;
                }
            }
        }
        return null;
    }

    private static int readEnergyStored(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) {
            return -1;
        }
        try {
            BlockState st = level.getBlockState(pos);
            IEnergyStorage e = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, st, be, null);
            if (e != null) {
                return e.getEnergyStored();
            }
        } catch (Throwable ignored) {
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
        try {
            BlockState st = level.getBlockState(pos);
            IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, st, be, null);
            if (handler != null) {
                for (int i = 0; i < Math.min(handler.getSlots(), 27); i++) {
                    if (!handler.getStackInSlot(i).isEmpty()) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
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
        if (be == null || be.getLevel() == null) {
            return new CompoundTag();
        }
        try {
            return be.saveWithoutMetadata(be.getLevel().registryAccess());
        } catch (Throwable ignored) {
            return new CompoundTag();
        }
    }

    private static boolean hasFluidInBlockEntity(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) {
            return false;
        }
        try {
            BlockState st = level.getBlockState(pos);
            IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, st, be, null);
            if (handler != null) {
                for (int i = 0; i < handler.getTanks(); i++) {
                    FluidStack fs = handler.getFluidInTank(i);
                    if (!fs.isEmpty() && fs.getAmount() > 0) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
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
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return key != null ? key.toString() : "unknown";
    }

    private static String itemIdOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key != null ? key.toString() : "";
    }

    private static int inferFallbackItemOrBlockTier(String id) {
        if (id == null || id.isBlank()) {
            return 0;
        }
        if ((id.startsWith("productivemetalworks:") && id.contains("foundry_controller"))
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
                || id.equals("naturesaura:nature_altar")
                || id.equals("naturesaura:offering_table")
                || id.equals("mob_grinding_utils:saw")
                || id.equals("aether:altar")
                || id.equals("aether:freezer")) {
            return 2;
        }
        if (id.startsWith("minecraft:netherite_")
                || id.equals("irons_spellbooks:blaze_spell_book")
                || id.equals("irons_spellbooks:necronomicon_spell_book")
                || id.startsWith("refinedstorage:")
                || id.startsWith("refinedstorage_quartz_arsenal:")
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
                || id.equals("evilcraft:blood_infuser")) {
            return 3;
        }
        if (id.equals("modern_industrialization:quantum_machine_hull")
                || id.equals("modern_industrialization:quantum_machine_casing")
                || id.equals("modern_industrialization:quantum_sword")
                || id.equals("modern_industrialization:quantum_upgrade")
                || id.equals("modern_industrialization:quantum_helmet")
                || id.equals("modern_industrialization:quantum_chestplate")
                || id.equals("modern_industrialization:quantum_leggings")
                || id.equals("modern_industrialization:quantum_boots")) {
            return 5;
        }
        if (id.equals("irons_spellbooks:netherite_spell_book")
                || id.equals("irons_spellbooks:dragonskin_spell_book")
                || id.equals("ars_nouveau:archmage_spell_book")
                || id.equals("rsinfinitybooster:dimension_card")
                || id.equals("orbital_railgun:orbital_railgun")
                || id.startsWith("mekanism:")
                || id.startsWith("mekanismgenerators:")
                || id.startsWith("mekanismtools:")) {
            return 4;
        }
        return 0;
    }

    private static String tierStageId(int tier) {
        return StageInspector.tierStageId(tier);
    }

    private static String unlockHintForStage(String stageId, int requiredTier) {
        if (stageId != null) {
            switch (stageId.trim().toLowerCase(Locale.ROOT)) {
                case "tech_t1_foundry" -> {
                    return "Craft and submit the Foundry Seal (synota:tech_proof_t1) in Chapter 1 to unlock Tech I.";
                }
                case "tech_t2_industrial" -> {
                    return "Craft and submit the Industrial Alloy Seal (synota:tech_proof_t2) in Chapter 2 to unlock Tech II.";
                }
                case "tech_t3_logistics" -> {
                    return "Craft and submit the Logistics Core Seal (synota:tech_proof_t3) in Chapter 3 to unlock Tech III.";
                }
                case "tech_t4_quantum" -> {
                    return "Craft and submit the Quantum Singularity Seal (synota:tech_proof_t4) in Chapter 4 to unlock Tech IV.";
                }
                case "magic_t1_initiate" -> {
                    return "Craft and submit the Arcane Initiate Seal (synota:magic_proof_t1) in Chapter 1 to unlock Magic I.";
                }
                case "magic_t2_botanical" -> {
                    return "Craft and submit the Verdant Aura Seal (synota:magic_proof_t2) in Chapter 2 to unlock Magic II.";
                }
                case "magic_t3_occult" -> {
                    return "Craft and submit the Spirit Conduit Seal (synota:magic_proof_t3) in Chapter 3 to unlock Magic III.";
                }
                case "magic_t4_archmage" -> {
                    return "Craft and submit the Archmage Astral Seal (synota:magic_proof_t4) in Chapter 4 to unlock Magic IV.";
                }
                default -> {
                    // Fall through to party tier unlock hint below
                }
            }
        }
        if (requiredTier > 0) {
            return unlockHintForTier(requiredTier);
        }
        return "Unlock stage '" + stageId + "' in your Questbook (N) to use this item.";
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
