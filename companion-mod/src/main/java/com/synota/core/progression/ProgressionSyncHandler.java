package com.synota.core.progression;

import com.synota.core.SynotaCore;
import com.synota.core.config.SynotaConfig;
import com.synota.core.network.SyncPlayerProgressPacket;
import com.synota.core.network.SynotaNetwork;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Persists and synchronizes each player's unlocked Party Tier and Tech/Magic branch tiers
 * from server to client so Valheim-style Biome Banners and the Frontier Crest HUD stay exact.
 */
public final class ProgressionSyncHandler {
    private static final String NBT_ROOT = "synota_core_progress";
    private static final String KEY_PARTY = "party_tier";
    private static final String KEY_TECH = "tech_tier";
    private static final String KEY_MAGIC = "magic_tier";

    /**
     * Canonical tier stage IDs matching docs/stages_and_tiers.md and 00_stage_constants.js.
     * Index 0 (tier_0_homestead) is KubeJS-only and never passed to AStages.
     */
    public static final String[] TIER_STAGE_IDS = {
            "tier_0_homestead",
            "tier_1_frontier",
            "tier_2_sky_and_steel",
            "tier_3_scorched_depths",
            "tier_4_void_mastery",
            "tier_5_convergence"
    };

    private static volatile boolean kubeJsChecked = false;
    private static Method kubeJsStagesGet;
    private static Method kubeJsStagesHas;
    private static Method kubeJsStagesAdd;
    private static Method kubeJsStagesRemove;

    public static void setProgress(ServerPlayer player, int partyTier, int techTier, int magicTier) {
        CompoundTag root = getOrCreateTag(player);
        root.putInt(KEY_PARTY, clamp(partyTier, 0, 5));
        root.putInt(KEY_TECH, clamp(techTier, 0, 4));
        root.putInt(KEY_MAGIC, clamp(magicTier, 0, 4));
        syncToClient(player);
        com.synota.core.skills.SkillCombatHandler.syncPlayerNow(player);
    }

    public static void setPartyTier(ServerPlayer player, int partyTier) {
        CompoundTag root = getOrCreateTag(player);
        root.putInt(KEY_PARTY, Math.max(root.getInt(KEY_PARTY), clamp(partyTier, 0, 5)));
        syncToClient(player);
        com.synota.core.skills.SkillCombatHandler.syncPlayerNow(player);
    }

    /**
     * Sets the player's party tier directly (allowing both upgrades and downgrades) and syncs
     * progression & Combat Mastery level cap immediately to the client.
     */
    public static void setPartyTierExact(ServerPlayer player, int partyTier) {
        CompoundTag root = getOrCreateTag(player);
        root.putInt(KEY_PARTY, clamp(partyTier, 0, 5));
        syncToClient(player);
        com.synota.core.skills.SkillCombatHandler.syncPlayerNow(player);
    }

    /**
     * Moves a player cleanly to any tier (0..5), synchronizing KubeJS stages, AStages (or GameStages),
     * synota_core NBT progression, client HUD state, and Combat Mastery level cap.
     */
    public static void setPlayerTierWithStages(ServerPlayer player, int targetTier) {
        int clamped = clamp(targetTier, 0, 5);
        MinecraftServer server = player.getServer();
        String playerName = player.getScoreboardName();
        boolean hasAStages = ModList.get().isLoaded("astages");
        boolean hasGameStages = !hasAStages && ModList.get().isLoaded("gamestages");
        CommandSourceStack silentSource = server != null
                ? server.createCommandSourceStack().withSuppressedOutput().withPermission(4)
                : null;

        // 1. Revoke all tier stages strictly above targetTier first so listeners never see stale higher tiers
        for (int t = clamped + 1; t < TIER_STAGE_IDS.length; t++) {
            String stage = TIER_STAGE_IDS[t];
            removeKubeJsStage(player, stage);
            if (silentSource != null) {
                if (hasAStages) {
                    runSilentCommand(server, silentSource, "astages remove " + playerName + " " + stage);
                } else if (hasGameStages) {
                    runSilentCommand(server, silentSource, "gamestage remove " + playerName + " " + stage);
                }
            }
        }

        // 2. Ensure Tier 0 homestead stage exists in KubeJS (never passed to AStages)
        addKubeJsStage(player, TIER_STAGE_IDS[0]);

        // 3. Grant all tier stages 1..targetTier cleanly
        for (int t = 1; t <= clamped; t++) {
            String stage = TIER_STAGE_IDS[t];
            addKubeJsStage(player, stage);
            if (silentSource != null) {
                if (hasAStages) {
                    runSilentCommand(server, silentSource, "astages add " + playerName + " " + stage);
                } else if (hasGameStages) {
                    runSilentCommand(server, silentSource, "gamestage add " + playerName + " " + stage);
                }
            }
        }

        // 4. Commit exact party tier and sync HUD + Combat Mastery level cap last
        setPartyTierExact(player, clamped);
    }

    /**
     * Returns the player's currently active canonical tier stages (from KubeJS stages if loaded,
     * otherwise derived from the player's synced Party Tier).
     */
    public static List<String> getActiveTierStages(ServerPlayer player) {
        List<String> active = new ArrayList<>();
        Object kjsStages = getKubeJsStagesObj(player);
        if (kjsStages != null && kubeJsStagesHas != null) {
            for (String stage : TIER_STAGE_IDS) {
                try {
                    if (Boolean.TRUE.equals(kubeJsStagesHas.invoke(kjsStages, stage))) {
                        active.add(stage);
                    }
                } catch (Throwable ignored) {
                }
            }
            return active;
        }
        int party = getPartyTier(player);
        for (int t = 0; t <= party && t < TIER_STAGE_IDS.length; t++) {
            active.add(TIER_STAGE_IDS[t]);
        }
        return active;
    }

    private static void runSilentCommand(MinecraftServer server, CommandSourceStack source, String command) {
        try {
            server.getCommands().performPrefixedCommand(source, command);
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("Silent stage command '{}' skipped: {}", command, t.getMessage());
        }
    }

    private static void ensureKubeJsReflection() {
        if (kubeJsChecked) return;
        synchronized (ProgressionSyncHandler.class) {
            if (kubeJsChecked) return;
            kubeJsChecked = true;
            if (!ModList.get().isLoaded("kubejs")) return;
            try {
                Class<?> stagesCls = Class.forName("dev.latvian.mods.kubejs.stages.Stages");
                kubeJsStagesGet = stagesCls.getMethod("get", Player.class);
                kubeJsStagesHas = stagesCls.getMethod("has", String.class);
                kubeJsStagesAdd = stagesCls.getMethod("add", String.class);
                kubeJsStagesRemove = stagesCls.getMethod("remove", String.class);
            } catch (Throwable t) {
                SynotaCore.LOGGER.debug("Optional KubeJS Stages bridge unavailable: {}", t.getMessage());
            }
        }
    }

    private static Object getKubeJsStagesObj(Player player) {
        ensureKubeJsReflection();
        if (kubeJsStagesGet == null) return null;
        try {
            return kubeJsStagesGet.invoke(null, player);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void addKubeJsStage(Player player, String stage) {
        Object stages = getKubeJsStagesObj(player);
        if (stages == null || kubeJsStagesAdd == null) return;
        try {
            kubeJsStagesAdd.invoke(stages, stage);
        } catch (Throwable ignored) {
        }
    }

    private static void removeKubeJsStage(Player player, String stage) {
        Object stages = getKubeJsStagesObj(player);
        if (stages == null || kubeJsStagesRemove == null) return;
        try {
            kubeJsStagesRemove.invoke(stages, stage);
        } catch (Throwable ignored) {
        }
    }

    public static void setTechTier(ServerPlayer player, int techTier) {
        CompoundTag root = getOrCreateTag(player);
        root.putInt(KEY_TECH, Math.max(root.getInt(KEY_TECH), clamp(techTier, 0, 4)));
        syncToClient(player);
    }

    public static void setMagicTier(ServerPlayer player, int magicTier) {
        CompoundTag root = getOrCreateTag(player);
        root.putInt(KEY_MAGIC, Math.max(root.getInt(KEY_MAGIC), clamp(magicTier, 0, 4)));
        syncToClient(player);
    }

    public static int getPartyTier(Player player) {
        return getOrCreateTag(player).getInt(KEY_PARTY);
    }

    public static int getTechTier(Player player) {
        return getOrCreateTag(player).getInt(KEY_TECH);
    }

    public static int getMagicTier(Player player) {
        return getOrCreateTag(player).getInt(KEY_MAGIC);
    }

    public static boolean hasEarlySynergy(int techTier, int magicTier) {
        return techTier >= 2 && magicTier >= 2;
    }

    public static boolean hasApexSynergy(int techTier, int magicTier) {
        return techTier >= 4 && magicTier >= 4;
    }

    public static void syncToClient(ServerPlayer player) {
        CompoundTag root = getOrCreateTag(player);
        SynotaNetwork.sendToPlayer(player, new SyncPlayerProgressPacket(
                root.getInt(KEY_PARTY),
                root.getInt(KEY_TECH),
                root.getInt(KEY_MAGIC),
                parseOverrides()
        ));
    }

    public static void syncAllOnlinePlayers(MinecraftServer server) {
        if (server == null) return;
        Map<String, Integer> overrides = parseOverrides();
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            CompoundTag root = getOrCreateTag(sp);
            SynotaNetwork.sendToPlayer(sp, new SyncPlayerProgressPacket(
                    root.getInt(KEY_PARTY),
                    root.getInt(KEY_TECH),
                    root.getInt(KEY_MAGIC),
                    overrides
            ));
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            syncToClient(sp);
        }
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            syncToClient(sp);
        }
    }

    @SubscribeEvent
    public void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            syncToClient(sp);
        }
    }

    @SubscribeEvent
    public void onPlayerClone(PlayerEvent.Clone event) {
        CompoundTag oldRoot = event.getOriginal().getPersistentData().getCompound(NBT_ROOT);
        if (!oldRoot.isEmpty()) {
            event.getEntity().getPersistentData().put(NBT_ROOT, oldRoot.copy());
        }
    }

    private static CompoundTag getOrCreateTag(Player player) {
        CompoundTag persistent = player.getPersistentData();
        if (!persistent.contains(NBT_ROOT, 10)) {
            persistent.put(NBT_ROOT, new CompoundTag());
        }
        return persistent.getCompound(NBT_ROOT);
    }

    public static Map<String, Integer> parseOverrides() {
        Map<String, Integer> map = new HashMap<>();
        for (String entry : SynotaConfig.SERVER.customBiomeTierOverrides.get()) {
            int eq = entry.indexOf('=');
            if (eq <= 0 || eq >= entry.length() - 1) continue;
            String key = entry.substring(0, eq).trim();
            try {
                int tier = Integer.parseInt(entry.substring(eq + 1).trim());
                map.put(key, clamp(tier, 0, 5));
            } catch (NumberFormatException ignored) {
            }
        }
        return map;
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }
}
