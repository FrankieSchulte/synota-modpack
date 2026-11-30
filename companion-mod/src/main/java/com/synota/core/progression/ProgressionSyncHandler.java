package com.synota.core.progression;

import com.synota.core.config.SynotaConfig;
import com.synota.core.network.SyncPlayerProgressPacket;
import com.synota.core.network.SynotaNetwork;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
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
