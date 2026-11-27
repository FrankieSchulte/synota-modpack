package com.synota.oracle.context;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Safely reads a player's unlocked Synota progression tiers and stages with ZERO hard mod dependencies.
 *
 * <p>Checks in priority/union order:
 * <ol>
 *   <li>{@code synota_core_progress} compound inside {@link ServerPlayer#getPersistentData()}</li>
 *   <li>Optional reflection into AStages ({@code com.alessandro.astages.util.AStagesUtil})</li>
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
    private static Method astagesGetStagesMethod = null;
    private static Method astagesHasStageMethod = null;
    private static Method kubejsStagesGetMethod = null;
    private static Method kubejsStagesGetAllMethod = null;

    private StageInspector() {}

    public record StageProfile(
            int partyTier,
            int techTier,
            int magicTier,
            List<String> unlockedStages,
            List<String> sources
    ) {
        public boolean hasStage(String stageId) {
            return unlockedStages.contains(stageId);
        }

        public String partyTierName() {
            return switch (partyTier) {
                case 0 -> "Tier 0: Primitive Homestead";
                case 1 -> "Tier 1: The Frontier & Forges";
                case 2 -> "Tier 2: Sky & Steel";
                case 3 -> "Tier 3: Scorched Depths";
                case 4 -> "Tier 4: Void & Mastery";
                case 5 -> "Tier 5: Magitech Convergence";
                default -> "Tier " + partyTier;
            };
        }
    }

    public static StageProfile inspect(ServerPlayer player) {
        ensureReflectionInit();

        Set<String> stages = new LinkedHashSet<>();
        List<String> sources = new ArrayList<>();

        int partyTier = -1;
        int techTier = -1;
        int magicTier = -1;

        // 1. synota_core persistent NBT (zero dependency!)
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

        // 2. AStages optional reflection
        if (collectAStages(player, stages)) {
            sources.add("astages");
        }

        // 3. KubeJS optional reflection
        if (collectKubeJsStages(player, stages)) {
            sources.add("kubejs");
        }

        // 4. Vanilla entity tags fallback (KubeJS TagStages & manual tags)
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
        return new StageProfile(partyTier, techTier, magicTier, List.copyOf(sortedStages), List.copyOf(sources));
    }

    private static boolean collectAStages(ServerPlayer player, Set<String> out) {
        boolean anyRead = false;
        if (astagesGetStagesMethod != null) {
            try {
                Object result = astagesGetStagesMethod.invoke(null, player);
                if (result instanceof Iterable<?> iterable) {
                    anyRead = true;
                    for (Object elem : iterable) {
                        if (elem instanceof String s && !s.isBlank()) {
                            out.add(s);
                        }
                    }
                }
            } catch (Throwable ignored) {
                // Soft fallback
            }
        }
        if (!anyRead && astagesHasStageMethod != null) {
            try {
                for (String canonical : CANONICAL_STAGES) {
                    Object res = astagesHasStageMethod.invoke(null, player, canonical);
                    anyRead = true;
                    if (Boolean.TRUE.equals(res)) {
                        out.add(canonical);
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
            // AStagesUtil lookup (AStages 2.5.x for 1.20.1)
            try {
                Class<?> utilClass = Class.forName("com.alessandro.astages.util.AStagesUtil");
                try {
                    astagesGetStagesMethod = utilClass.getMethod("getStages", Player.class);
                } catch (NoSuchMethodException ignored) {
                    try {
                        astagesGetStagesMethod = utilClass.getMethod("getStages", ServerPlayer.class);
                    } catch (NoSuchMethodException ignored2) {
                        astagesGetStagesMethod = null;
                    }
                }
                try {
                    astagesHasStageMethod = utilClass.getMethod("hasStage", Player.class, String.class);
                } catch (NoSuchMethodException ignored) {
                    try {
                        astagesHasStageMethod = utilClass.getMethod("hasStage", ServerPlayer.class, String.class);
                    } catch (NoSuchMethodException ignored2) {
                        astagesHasStageMethod = null;
                    }
                }
            } catch (Throwable ignored) {
                astagesGetStagesMethod = null;
                astagesHasStageMethod = null;
            }

            // KubeJS Stages lookup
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
