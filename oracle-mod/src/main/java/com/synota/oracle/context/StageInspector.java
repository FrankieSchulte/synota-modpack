package com.synota.oracle.context;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.attachment.AttachmentType;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Safely reads a player's live Synota progression tiers, unlocked stages, deterministic boss
 * checklist, and live AStages item restrictions with ZERO hard mod dependencies.
 *
 * <p>Checks in priority/union order:
 * <ol>
 *   <li>Optional reflection into {@code synota_core}'s NeoForge Data Attachment
 *       ({@code com.synota.core.attachment.SynotaAttachments.PROGRESSION})</li>
 *   <li>Legacy {@code synota_core_progress} compound inside {@link ServerPlayer#getPersistentData()}</li>
 *   <li>Optional reflection into AStages 2.5.x ({@code AStagesUtil} / {@code AStagesHelper} / {@code ARestrictionManager})</li>
 *   <li>Optional reflection into KubeJS ({@code dev.latvian.mods.kubejs.stages.Stages})</li>
 *   <li>Vanilla scoreboard tags ({@link ServerPlayer#getTags()}) matching canonical stage prefixes</li>
 * </ol>
 */
public final class StageInspector {
    public static final List<String> CANONICAL_STAGES = List.of(
            "tier_0_homestead",
            "tier_1_frontier",
            "tier_2_sky_and_steel",
            "tier_3_scorched_depths",
            "tier_4_void_mastery",
            "tier_5_convergence",
            "tech_t1_foundry",
            "tech_t2_industrial",
            "tech_t3_logistics",
            "tech_t4_quantum",
            "magic_t1_initiate",
            "magic_t2_botanical",
            "magic_t3_occult",
            "magic_t4_archmage",
            "magitech_synergy_early",
            "magitech_synergy_apex",
            "boss_t1_frontier_slain",
            "boss_t2_sun_spirit_slain",
            "boss_t3_nether_lord_slain",
            "boss_t4_guardians_slain",
            "boss_t5_apex_conquered",
            "curios_slot_t1",
            "curios_slot_t2",
            "curios_slot_t4"
    );

    private static final String SYNOTA_CORE_NBT_ROOT = "synota_core_progress";

    private static volatile boolean reflectionInitialized = false;

    // synota_core NeoForge Data Attachment reflection handles
    private static Field synotaProgressionField = null;
    private static volatile Method synotaGetPartyTierMethod = null;
    private static volatile Method synotaGetTechTierMethod = null;
    private static volatile Method synotaGetMagicTierMethod = null;

    // AStages reflection handles (stages + optional AHolder + live ITEM_INSTANCE restrictions)
    private static Class<?> astagesHolderClass = null;
    private static Method astagesHolderPlayerFactory = null;
    private static Method astagesGetStagesMethod = null;
    private static boolean astagesGetStagesTakesHolder = false;
    private static Method astagesHasStageMethod = null;
    private static boolean astagesHasStageTakesHolder = false;

    private static Object astagesItemRestrictionManager = null;
    private static Method astagesGetItemRestrictionMethod = null;
    private static boolean astagesItemRestrictionTakesHolder = false;
    private static boolean astagesItemRestrictionTakesItem = false;
    private static volatile Method astagesRestrictionGetStageMethod = null;

    // KubeJS Stages reflection handles
    private static Method kubejsStagesGetMethod = null;
    private static Method kubejsStagesGetAllMethod = null;

    private StageInspector() {}

    public record BossChecklist(
            List<String> slainMilestones,
            int nextTier,
            String nextTierName,
            String nextStage,
            List<String> remainingBosses,
            String missingProof,
            String trophiesHeld,
            String unlockRequirement
    ) {}

    public record StageProfile(
            int partyTier,
            int techTier,
            int magicTier,
            List<String> unlockedStages,
            List<String> sources,
            BossChecklist bossChecklist
    ) {
        public boolean hasStage(String stageId) {
            return stageId != null && unlockedStages.contains(stageId);
        }

        public String partyTierName() {
            return tierDisplayName(partyTier);
        }
    }

    public static String tierDisplayName(int tier) {
        return switch (tier) {
            case 0 -> "Tier 0: Primitive Homestead";
            case 1 -> "Tier 1: The Frontier & Forges";
            case 2 -> "Tier 2: Sky & Steel";
            case 3 -> "Tier 3: Scorched Depths";
            case 4 -> "Tier 4: Void & Mastery";
            case 5 -> "Tier 5: Magitech Convergence";
            default -> "Tier " + tier;
        };
    }

    public static String tierStageId(int tier) {
        return switch (tier) {
            case 1 -> "tier_1_frontier";
            case 2 -> "tier_2_sky_and_steel";
            case 3 -> "tier_3_scorched_depths";
            case 4 -> "tier_4_void_mastery";
            case 5 -> "tier_5_convergence";
            default -> "tier_0_homestead";
        };
    }

    public static int tierForStageId(String stageId) {
        if (stageId == null || stageId.isBlank()) {
            return 0;
        }
        return switch (stageId.trim().toLowerCase(Locale.ROOT)) {
            case "tier_1_frontier", "tech_t1_foundry", "magic_t1_initiate" -> 1;
            case "tier_2_sky_and_steel", "tech_t2_industrial", "magic_t2_botanical", "magitech_synergy_early" -> 2;
            case "tier_3_scorched_depths", "tech_t3_logistics", "magic_t3_occult" -> 3;
            case "tier_4_void_mastery", "tech_t4_quantum", "magic_t4_archmage" -> 4;
            case "tier_5_convergence", "magitech_synergy_apex" -> 5;
            default -> 0;
        };
    }

    public static StageProfile inspect(ServerPlayer player) {
        ensureReflectionInit();

        Set<String> stages = new LinkedHashSet<>();
        List<String> sources = new ArrayList<>();

        int partyTier = -1;
        int techTier = -1;
        int magicTier = -1;

        // 1. synota_core NeoForge 1.21.1 Data Attachment (authoritative live sync)
        int[] attachmentTiers = readSynotaCoreAttachment(player);
        if (attachmentTiers != null) {
            partyTier = attachmentTiers[0];
            techTier = attachmentTiers[1];
            magicTier = attachmentTiers[2];
            sources.add("synota_core_attachment");
        } else {
            // 2. Legacy synota_core persistent NBT fallback
            CompoundTag persistent = player.getPersistentData();
            if (persistent.contains(SYNOTA_CORE_NBT_ROOT, Tag.TAG_COMPOUND)) {
                CompoundTag core = persistent.getCompound(SYNOTA_CORE_NBT_ROOT);
                if (core.contains("party_tier")) {
                    partyTier = clamp(core.getInt("party_tier"), 0, 5);
                }
                if (core.contains("tech_tier")) {
                    techTier = clamp(core.getInt("tech_tier"), 0, 4);
                }
                if (core.contains("magic_tier")) {
                    magicTier = clamp(core.getInt("magic_tier"), 0, 4);
                }
                sources.add("synota_core_nbt");
            }
        }

        // 3. AStages optional reflection
        if (collectAStages(player, stages)) {
            sources.add("astages");
        }

        // 4. KubeJS optional reflection
        if (collectKubeJsStages(player, stages)) {
            sources.add("kubejs");
        }

        // 5. Vanilla entity tags fallback (KubeJS TagStages & manual tags)
        boolean foundTagStage = false;
        for (String tag : player.getTags()) {
            if (isCanonicalOrStageLike(tag)) {
                stages.add(tag);
                foundTagStage = true;
            }
        }
        if (foundTagStage) {
            sources.add("entity_tags");
        }

        // Infer or reconcile tiers from discovered stage IDs
        int inferredParty = inferPartyTier(stages);
        int inferredTech = inferTechTier(stages);
        int inferredMagic = inferMagicTier(stages);

        partyTier = Math.max(Math.max(partyTier, 0), inferredParty);
        techTier = Math.max(Math.max(techTier, 0), inferredTech);
        magicTier = Math.max(Math.max(magicTier, 0), inferredMagic);

        // If standalone test world has neither synota_core nor AStages/KubeJS stages, note standalone mode
        if (sources.isEmpty()) {
            sources.add("standalone_default");
        }

        List<String> sortedStages = new ArrayList<>(stages);
        Collections.sort(sortedStages);
        BossChecklist checklist = computeBossChecklist(player, partyTier, techTier, magicTier, stages);
        return new StageProfile(
                partyTier,
                techTier,
                magicTier,
                List.copyOf(sortedStages),
                List.copyOf(sources),
                checklist
        );
    }

    /**
     * Queries AStages' live item restriction manager via fail-safe reflection to determine if
     * {@code stack} is currently restricted for {@code player} by an AStages item/mod/tag rule.
     *
     * @return the missing AStages stage ID (e.g. {@code "tier_2_sky_and_steel"}) if locked, or {@code null}
     *         if unrestricted or if AStages is absent/unreachable.
     */
    public static String findAStagesItemRestrictionStage(
            ServerPlayer player,
            StageProfile stages,
            ItemStack stack
    ) {
        if (player == null || stack == null || stack.isEmpty()) {
            return null;
        }
        ensureReflectionInit();
        if (astagesItemRestrictionManager == null || astagesGetItemRestrictionMethod == null) {
            return null;
        }
        try {
            Object playerArg = astagesItemRestrictionTakesHolder
                    ? createAStagesHolder(player)
                    : player;
            if (playerArg == null) {
                return null;
            }
            Object itemArg = astagesItemRestrictionTakesItem ? stack.getItem() : stack;
            Object restriction = astagesGetItemRestrictionMethod.invoke(astagesItemRestrictionManager, playerArg, itemArg);
            if (restriction == null) {
                return null;
            }
            String requiredStage = readRestrictionStage(restriction);
            if (requiredStage == null || requiredStage.isBlank()) {
                return null;
            }
            // Guard against any overload that returns a restriction even when the player already unlocked the stage
            if (stages != null && stages.hasStage(requiredStage)) {
                return null;
            }
            int reqTier = tierForStageId(requiredStage);
            if (stages != null && reqTier > 0 && requiredStage.startsWith("tier_") && stages.partyTier() >= reqTier) {
                return null;
            }
            return requiredStage.trim();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String readRestrictionStage(Object restriction) {
        if (restriction == null) {
            return null;
        }
        try {
            Method m = astagesRestrictionGetStageMethod;
            if (m == null || !m.getDeclaringClass().isInstance(restriction)) {
                m = restriction.getClass().getMethod("getStage");
                astagesRestrictionGetStageMethod = m;
            }
            Object res = m.invoke(restriction);
            return (res instanceof String s && !s.isBlank()) ? s : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static int[] readSynotaCoreAttachment(ServerPlayer player) {
        if (synotaProgressionField == null || player == null) {
            return null;
        }
        try {
            Object supplierObj = synotaProgressionField.get(null);
            if (!(supplierObj instanceof Supplier<?> supplier)) {
                return null;
            }
            Object typeObj = supplier.get();
            if (!(typeObj instanceof AttachmentType<?> attachmentType)) {
                return null;
            }
            if (!player.hasData(attachmentType)) {
                return null;
            }
            Object data = player.getData(attachmentType);
            if (data == null) {
                return null;
            }
            Method partyM = synotaGetPartyTierMethod;
            Method techM = synotaGetTechTierMethod;
            Method magicM = synotaGetMagicTierMethod;
            if (partyM == null || techM == null || magicM == null) {
                Class<?> dataCls = data.getClass();
                partyM = dataCls.getMethod("getPartyTier");
                techM = dataCls.getMethod("getTechTier");
                magicM = dataCls.getMethod("getMagicTier");
                synotaGetPartyTierMethod = partyM;
                synotaGetTechTierMethod = techM;
                synotaGetMagicTierMethod = magicM;
            }
            int party = clamp(((Number) partyM.invoke(data)).intValue(), 0, 5);
            int tech = clamp(((Number) techM.invoke(data)).intValue(), 0, 4);
            int magic = clamp(((Number) magicM.invoke(data)).intValue(), 0, 4);
            return new int[]{party, tech, magic};
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static BossChecklist computeBossChecklist(
            ServerPlayer player,
            int partyTier,
            int techTier,
            int magicTier,
            Set<String> stages
    ) {
        List<String> slain = new ArrayList<>();
        if (stages.contains("boss_t1_frontier_slain") || partyTier >= 2) {
            slain.add("Tier 1 Frontier Guardian (boss_t1_frontier_slain)");
        }
        if (stages.contains("boss_t2_sun_spirit_slain") || partyTier >= 3) {
            slain.add("Aether Sun Spirit (boss_t2_sun_spirit_slain)");
        }
        if (stages.contains("boss_t3_nether_lord_slain") || partyTier >= 4) {
            slain.add("Tier 3 Nether Lord (boss_t3_nether_lord_slain)");
        }
        if (stages.contains("boss_t4_guardians_slain") || partyTier >= 5) {
            slain.add("2+ Tier 4 Cataclysm Guardians (boss_t4_guardians_slain)");
        }
        if (stages.contains("boss_t5_apex_conquered")) {
            slain.add("Tier 5 Apex Finale (boss_t5_apex_conquered)");
        }

        if (partyTier <= 0) {
            int seals = countPlayerItem(player, "synota:guild_initiation_seal");
            String held = seals > 0 ? (seals + "x synota:guild_initiation_seal in inventory — right-click to unlock Tier 1") : "";
            return new BossChecklist(
                    List.copyOf(slain),
                    1,
                    tierDisplayName(1),
                    tierStageId(1),
                    List.of(),
                    "",
                    held,
                    "Craft and right-click the Guild Initiation Seal (synota:guild_initiation_seal) to unlock Tier 1: The Frontier & Forges."
            );
        }

        if (partyTier == 1) {
            int trophies = countPlayerItem(player, "synota:frontier_boss_trophy");
            String held = trophies > 0 ? (trophies + "x synota:frontier_boss_trophy in inventory — right-click to unlock Tier 2") : "";
            return new BossChecklist(
                    List.copyOf(slain),
                    2,
                    tierDisplayName(2),
                    tierStageId(2),
                    List.of(
                            "Ferrous Wroughtnaut (Mowzie's Mobs)",
                            "Frostmaw (Mowzie's Mobs)",
                            "Umvuthi (Mowzie's Mobs)",
                            "Void Blossom (Bosses of Mass Destruction)"
                    ),
                    "",
                    held,
                    "Defeat any 1 Frontier Guardian (Ferrous Wroughtnaut, Frostmaw, Umvuthi, or Void Blossom) for synota:frontier_boss_trophy and right-click it to unlock Tier 2, The Aether, and +1 Curios slot."
            );
        }

        if (partyTier == 2) {
            int trophies = countPlayerItem(player, "synota:sun_spirit_trophy");
            String held = trophies > 0 ? (trophies + "x synota:sun_spirit_trophy in inventory — right-click to unlock Tier 3") : "";
            return new BossChecklist(
                    List.copyOf(slain),
                    3,
                    tierDisplayName(3),
                    tierStageId(3),
                    List.of("Aether Sun Spirit (Aether Gold Dungeon)"),
                    "",
                    held,
                    "Defeat the Aether Sun Spirit in an Aether Gold Dungeon for synota:sun_spirit_trophy and right-click it to unlock Tier 3, unseal The Nether & Eternal Starlight, and gain +1 Curios slot."
            );
        }

        if (partyTier == 3) {
            boolean hasT3Proof = techTier >= 3 || magicTier >= 3
                    || stages.contains("tech_t3_logistics") || stages.contains("magic_t3_occult");
            String missingProof = hasT3Proof
                    ? ""
                    : "Requires Tech III (tech_t3_logistics / Logistics Core Seal) or Magic III (magic_t3_occult / Spirit Conduit Seal)";
            int trophies = countPlayerItem(player, "synota:nether_lord_trophy");
            String held = trophies > 0
                    ? (trophies + "x synota:nether_lord_trophy in inventory" + (hasT3Proof ? " — right-click to unlock Tier 4" : " (waiting on Tech III or Magic III Proof)"))
                    : "";
            String req = "Defeat Cataclysm Netherite Monstrosity (Soul Blacksmith) or Ignis (Burning Arena) for synota:nether_lord_trophy"
                    + (hasT3Proof ? " (Tech/Magic III Proof met)" : " AND unlock Tech III or Magic III Proof")
                    + " to unlock Tier 4 and unseal The End.";
            return new BossChecklist(
                    List.copyOf(slain),
                    4,
                    tierDisplayName(4),
                    tierStageId(4),
                    List.of(
                            "Netherite Monstrosity (Cataclysm — Soul Blacksmith)",
                            "Ignis (Cataclysm — Burning Arena)"
                    ),
                    missingProof,
                    held,
                    req
            );
        }

        if (partyTier == 4) {
            boolean hasT4Proof = techTier >= 4 || magicTier >= 4
                    || stages.contains("tech_t4_quantum") || stages.contains("magic_t4_archmage");
            String missingProof = hasT4Proof
                    ? ""
                    : "Requires Tech IV (tech_t4_quantum / Quantum Singularity Seal) or Magic IV (magic_t4_archmage / Archmage Astral Seal)";
            int trophies = countPlayerItem(player, "synota:void_guardian_trophy");
            String held = trophies > 0
                    ? (trophies + "/2 synota:void_guardian_trophy in inventory"
                            + (trophies >= 2 && hasT4Proof ? " — right-click stack of 2 to unlock Tier 5" : ""))
                    : "";
            String req = "Defeat 2+ Tier 4 Cataclysm Guardians (Ender Guardian, The Harbinger, The Leviathan, Ancient Remnant, Maledictus, or Scylla) for 2x synota:void_guardian_trophy"
                    + (hasT4Proof ? " (Tech/Magic IV Proof met)" : " AND unlock Tech IV or Magic IV Proof")
                    + " to unlock Tier 5: Magitech Convergence & +1 Curios slot.";
            return new BossChecklist(
                    List.copyOf(slain),
                    5,
                    tierDisplayName(5),
                    tierStageId(5),
                    List.of(
                            "Ender Guardian (Cataclysm — Ruined Citadel)",
                            "The Harbinger (Cataclysm — Ancient Factory)",
                            "The Leviathan (Cataclysm — Sunken City)",
                            "Ancient Remnant (Cataclysm — Cursed Pyramid)",
                            "Maledictus (Cataclysm — Frosted Prison)",
                            "Scylla (Cataclysm — Acropolis)"
                    ),
                    missingProof,
                    held,
                    req
            );
        }

        // Tier 5: Magitech Convergence
        if (stages.contains("boss_t5_apex_conquered")) {
            return new BossChecklist(
                    List.copyOf(slain),
                    5,
                    "Frontier Guild Hall of Fame (Complete)",
                    "boss_t5_apex_conquered",
                    List.of(),
                    "",
                    "",
                    "All 5 Party Tiers and the Tier 5 Magitech Convergence Apex Finale are complete."
            );
        }

        boolean hasTech4 = techTier >= 4 || stages.contains("tech_t4_quantum");
        boolean hasMagic4 = magicTier >= 4 || stages.contains("magic_t4_archmage");
        String missingProof = "";
        if (!hasTech4 && !hasMagic4) {
            missingProof = "Needs both Tech IV (tech_proof_t4) and Magic IV (magic_proof_t4) — solo or pooled with teammates";
        } else if (!hasTech4) {
            missingProof = "Needs Tech IV (tech_proof_t4) — solo or pooled with a Tech teammate";
        } else if (!hasMagic4) {
            missingProof = "Needs Magic IV (magic_proof_t4) — solo or pooled with a Magic teammate";
        }
        int catalysts = countPlayerItem(player, "synota:convergence_catalyst");
        int apexTrophies = countPlayerItem(player, "synota:apex_guild_trophy");
        String held = "";
        if (apexTrophies > 0) {
            held = apexTrophies + "x synota:apex_guild_trophy in inventory — right-click to complete Hall of Fame";
        } else if (catalysts > 0) {
            held = catalysts + "x synota:convergence_catalyst in inventory — right-click in open air for the Convergence Ritual";
        }
        return new BossChecklist(
                List.copyOf(slain),
                5,
                "Tier 5: Magitech Convergence (Apex Finale)",
                "boss_t5_apex_conquered",
                List.of("Apex Finale: Convergence Catalyst Ritual & Hall of Fame"),
                missingProof,
                held,
                "Combine Tech IV (synota:tech_proof_t4) + Magic IV (synota:magic_proof_t4) mastery to craft and activate synota:convergence_catalyst for the Tier 5 Apex Finale."
        );
    }

    private static int countPlayerItem(ServerPlayer player, String targetItemId) {
        if (player == null || targetItemId == null || targetItemId.isBlank()) {
            return 0;
        }
        int total = 0;
        var inv = player.getInventory();
        int size = inv.getContainerSize();
        for (int i = 0; i < size; i++) {
            ItemStack st = inv.getItem(i);
            if (st.isEmpty()) {
                continue;
            }
            ResourceLocation key = BuiltInRegistries.ITEM.getKey(st.getItem());
            if (key != null && targetItemId.equals(key.toString())) {
                total += st.getCount();
            }
        }
        return total;
    }

    private static Object createAStagesHolder(ServerPlayer player) {
        if (astagesHolderPlayerFactory == null || player == null) {
            return null;
        }
        try {
            return astagesHolderPlayerFactory.invoke(null, player);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean collectAStages(ServerPlayer player, Set<String> out) {
        boolean anyRead = false;
        if (astagesGetStagesMethod != null) {
            try {
                Object arg = astagesGetStagesTakesHolder ? createAStagesHolder(player) : player;
                if (arg != null) {
                    Object result = astagesGetStagesMethod.invoke(null, arg);
                    if (result instanceof Iterable<?> iterable) {
                        anyRead = true;
                        for (Object elem : iterable) {
                            if (elem instanceof String s && !s.isBlank()) {
                                out.add(s);
                            }
                        }
                    }
                }
            } catch (Throwable ignored) {
                // Soft fallback
            }
        }
        if (!anyRead && astagesHasStageMethod != null) {
            try {
                Object arg = astagesHasStageTakesHolder ? createAStagesHolder(player) : player;
                if (arg != null) {
                    for (String canonical : CANONICAL_STAGES) {
                        Object res = astagesHasStageMethod.invoke(null, arg, canonical);
                        anyRead = true;
                        if (Boolean.TRUE.equals(res)) {
                            out.add(canonical);
                        }
                    }
                }
            } catch (Throwable ignored) {
                // Soft fallback
            }
        }
        return anyRead;
    }

    private static boolean collectKubeJsStages(ServerPlayer player, Set<String> out) {
        if (kubejsStagesGetMethod == null || kubejsStagesGetAllMethod == null) {
            return false;
        }
        try {
            Object stagesObj = kubejsStagesGetMethod.invoke(null, player);
            if (stagesObj == null) {
                return false;
            }
            Object result = kubejsStagesGetAllMethod.invoke(stagesObj);
            if (result instanceof Iterable<?> iterable) {
                for (Object elem : iterable) {
                    if (elem instanceof String s && !s.isBlank()) {
                        out.add(s);
                    }
                }
                return true;
            }
        } catch (Throwable ignored) {
            // Soft fallback
        }
        return false;
    }

    private static void ensureReflectionInit() {
        if (reflectionInitialized) {
            return;
        }
        synchronized (StageInspector.class) {
            if (reflectionInitialized) {
                return;
            }

            // 1. synota_core NeoForge 1.21.1 Data Attachment (com.synota.core.attachment.SynotaAttachments.PROGRESSION)
            try {
                Class<?> attachClass = Class.forName("com.synota.core.attachment.SynotaAttachments");
                synotaProgressionField = attachClass.getField("PROGRESSION");
            } catch (Throwable ignored) {
                synotaProgressionField = null;
            }

            // 2. AStages AHolder helper (AStages 2.5.x 1.21.1 optional wrapper)
            try {
                Class<?> holderCls = Class.forName("com.alessandro.astages.api.holder.AHolder");
                astagesHolderClass = holderCls;
                for (String factoryName : new String[]{"player", "serverPlayer", "of"}) {
                    Method factory = findStaticMethod(holderCls, factoryName, Player.class);
                    if (factory == null) {
                        factory = findStaticMethod(holderCls, factoryName, ServerPlayer.class);
                    }
                    if (factory != null) {
                        astagesHolderPlayerFactory = factory;
                        break;
                    }
                }
            } catch (Throwable ignored) {
                astagesHolderClass = null;
                astagesHolderPlayerFactory = null;
            }

            // 3. AStagesUtil / AStagesHelper stage query methods
            for (String utilClassName : new String[]{
                    "com.alessandro.astages.util.AStagesUtil",
                    "com.alessandro.astages.api.AStagesHelper",
                    "com.alessandro.astages.api.AStagesUtil"
            }) {
                if (astagesGetStagesMethod != null && astagesHasStageMethod != null) {
                    break;
                }
                try {
                    Class<?> utilClass = Class.forName(utilClassName);
                    if (astagesGetStagesMethod == null) {
                        Method m = findFirstStaticMethod(utilClass, new String[]{"getStages", "getPlayerStages"}, Player.class, ServerPlayer.class);
                        if (m != null) {
                            astagesGetStagesMethod = m;
                            astagesGetStagesTakesHolder = false;
                        } else if (astagesHolderClass != null && astagesHolderPlayerFactory != null) {
                            Method hm = findStaticMethod(utilClass, "getStages", astagesHolderClass);
                            if (hm != null) {
                                astagesGetStagesMethod = hm;
                                astagesGetStagesTakesHolder = true;
                            }
                        }
                    }
                    if (astagesHasStageMethod == null) {
                        Method m = findFirstStaticTwoArgMethod(utilClass, new String[]{"hasStage", "playerHasStage"}, Player.class, ServerPlayer.class, String.class);
                        if (m != null) {
                            astagesHasStageMethod = m;
                            astagesHasStageTakesHolder = false;
                        } else if (astagesHolderClass != null && astagesHolderPlayerFactory != null) {
                            Method hm = findStaticTwoArgMethod(utilClass, "hasStage", astagesHolderClass, String.class);
                            if (hm != null) {
                                astagesHasStageMethod = hm;
                                astagesHasStageTakesHolder = true;
                            }
                        }
                    }
                } catch (Throwable ignored) {
                    // Try next candidate
                }
            }

            // 4. AStages ARestrictionManager.ITEM_INSTANCE live item restriction lookup
            for (String mgrClassName : new String[]{
                    "com.alessandro.astages.core.ARestrictionManager",
                    "com.alessandro.astages.api.ARestrictionManager"
            }) {
                if (astagesItemRestrictionManager != null && astagesGetItemRestrictionMethod != null) {
                    break;
                }
                try {
                    Class<?> mgrClass = Class.forName(mgrClassName);
                    Field itemInstField = mgrClass.getField("ITEM_INSTANCE");
                    Object itemManager = itemInstField.get(null);
                    if (itemManager != null) {
                        resolveItemRestrictionMethod(itemManager);
                    }
                } catch (Throwable ignored) {
                    // Optional
                }
            }

            // 5. KubeJS Stages lookup
            try {
                Class<?> stagesClass = Class.forName("dev.latvian.mods.kubejs.stages.Stages");
                Method getMethod = stagesClass.getMethod("get", Player.class);
                Method getAllMethod = stagesClass.getMethod("getAll");
                kubejsStagesGetMethod = getMethod;
                kubejsStagesGetAllMethod = getAllMethod;
            } catch (Throwable ignored) {
                kubejsStagesGetMethod = null;
                kubejsStagesGetAllMethod = null;
            }

            reflectionInitialized = true;
        }
    }

    private static void resolveItemRestrictionMethod(Object itemManager) {
        Class<?> cls = itemManager.getClass();
        Method best = null;
        boolean bestHolder = false;
        boolean bestItem = false;
        int bestScore = -1;

        for (Method m : cls.getMethods()) {
            if (!"getRestriction".equals(m.getName()) || m.getParameterCount() != 2) {
                continue;
            }
            Class<?>[] p = m.getParameterTypes();
            boolean takesPlayer = p[0].isAssignableFrom(ServerPlayer.class);
            boolean takesHolder = astagesHolderClass != null && astagesHolderPlayerFactory != null
                    && p[0].isAssignableFrom(astagesHolderClass);
            if (!takesPlayer && !takesHolder) {
                continue;
            }
            boolean takesStack = p[1].isAssignableFrom(ItemStack.class);
            boolean takesItem = !takesStack && p[1].isAssignableFrom(Item.class);
            if (!takesStack && !takesItem) {
                continue;
            }
            int score = (takesPlayer ? 4 : 2) + (takesStack ? 2 : 1);
            if (score > bestScore) {
                bestScore = score;
                best = m;
                bestHolder = !takesPlayer && takesHolder;
                bestItem = takesItem;
            }
        }

        if (best != null) {
            astagesItemRestrictionManager = itemManager;
            astagesGetItemRestrictionMethod = best;
            astagesItemRestrictionTakesHolder = bestHolder;
            astagesItemRestrictionTakesItem = bestItem;
        }
    }

    private static Method findStaticMethod(Class<?> cls, String name, Class<?> param0) {
        try {
            return cls.getMethod(name, param0);
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }

    private static Method findStaticTwoArgMethod(Class<?> cls, String name, Class<?> param0, Class<?> param1) {
        try {
            return cls.getMethod(name, param0, param1);
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }

    private static Method findFirstStaticMethod(Class<?> cls, String[] names, Class<?> p0a, Class<?> p0b) {
        for (String name : names) {
            Method m = findStaticMethod(cls, name, p0a);
            if (m != null) return m;
            m = findStaticMethod(cls, name, p0b);
            if (m != null) return m;
        }
        return null;
    }

    private static Method findFirstStaticTwoArgMethod(
            Class<?> cls,
            String[] names,
            Class<?> p0a,
            Class<?> p0b,
            Class<?> p1
    ) {
        for (String name : names) {
            Method m = findStaticTwoArgMethod(cls, name, p0a, p1);
            if (m != null) return m;
            m = findStaticTwoArgMethod(cls, name, p0b, p1);
            if (m != null) return m;
        }
        return null;
    }

    private static boolean isCanonicalOrStageLike(String tag) {
        if (CANONICAL_STAGES.contains(tag)) {
            return true;
        }
        return tag.startsWith("tier_")
                || tag.startsWith("tech_t")
                || tag.startsWith("magic_t")
                || tag.startsWith("magitech_")
                || tag.startsWith("boss_t")
                || tag.startsWith("curios_slot_");
    }

    private static int inferPartyTier(Set<String> stages) {
        if (stages.contains("tier_5_convergence")) return 5;
        if (stages.contains("tier_4_void_mastery")) return 4;
        if (stages.contains("tier_3_scorched_depths")) return 3;
        if (stages.contains("tier_2_sky_and_steel")) return 2;
        if (stages.contains("tier_1_frontier")) return 1;
        return 0;
    }

    private static int inferTechTier(Set<String> stages) {
        if (stages.contains("tech_t4_quantum")) return 4;
        if (stages.contains("tech_t3_logistics")) return 3;
        if (stages.contains("tech_t2_industrial")) return 2;
        if (stages.contains("tech_t1_foundry")) return 1;
        return 0;
    }

    private static int inferMagicTier(Set<String> stages) {
        if (stages.contains("magic_t4_archmage")) return 4;
        if (stages.contains("magic_t3_occult")) return 3;
        if (stages.contains("magic_t2_botanical")) return 2;
        if (stages.contains("magic_t1_initiate")) return 1;
        return 0;
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }
}
