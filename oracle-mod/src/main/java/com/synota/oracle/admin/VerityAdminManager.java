package com.synota.oracle.admin;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Server-authoritative persistent registry of players explicitly granted Verity Admin permissions
 * via {@code /verity admin <username>}.
 *
 * <p><strong>Security invariant:</strong> OP status ({@code hasPermissions(2)}) NEVER grants
 * Verity Admin by default. A player MUST be explicitly present in this world-saved registry before
 * Verity will unlock admin command instructions or execute any admin world action on their behalf.
 */
public final class VerityAdminManager {
    private static final String DATA_NAME = "synota_verity_admins";
    private static final Pattern VALID_MC_USERNAME = Pattern.compile("^[A-Za-z0-9_]{3,16}$");

    private VerityAdminManager() {}

    public record AdminEntry(String displayName, UUID uuid, boolean online) {}

    public record GrantResult(
            boolean success,
            boolean alreadyAdmin,
            String displayName,
            ServerPlayer onlineTarget,
            String errorMessage
    ) {
        public static GrantResult granted(String displayName, ServerPlayer onlineTarget) {
            return new GrantResult(true, false, displayName, onlineTarget, "");
        }

        public static GrantResult already(String displayName, ServerPlayer onlineTarget) {
            return new GrantResult(true, true, displayName, onlineTarget, "");
        }

        public static GrantResult fail(String errorMessage) {
            return new GrantResult(false, false, "", null, errorMessage);
        }
    }

    public record RevokeResult(
            boolean success,
            boolean wasAdmin,
            String displayName,
            ServerPlayer onlineTarget,
            String errorMessage
    ) {
        public static RevokeResult revoked(String displayName, ServerPlayer onlineTarget) {
            return new RevokeResult(true, true, displayName, onlineTarget, "");
        }

        public static RevokeResult notAdmin(String displayName) {
            return new RevokeResult(true, false, displayName, null, "");
        }

        public static RevokeResult fail(String errorMessage) {
            return new RevokeResult(false, false, "", null, errorMessage);
        }
    }

    /**
     * Strictly checks whether {@code player} has been explicitly granted Verity Admin permissions.
     * OP players return {@code false} unless explicitly granted via {@code /verity admin <username>}.
     */
    public static boolean isVerityAdmin(ServerPlayer player) {
        if (player == null) {
            return false;
        }
        MinecraftServer server = player.getServer();
        if (server == null) {
            return false;
        }
        VerityAdminSavedData data = getData(server);
        if (data == null) {
            return false;
        }
        return data.isAdminAndReconcile(player.getUUID(), player.getGameProfile().getName());
    }

    /**
     * Called on player login to promote any pending offline username grant into a UUID entry and
     * refresh stored display names after Mojang account renames.
     */
    public static void onPlayerLogin(ServerPlayer player) {
        if (player == null || player.getServer() == null) {
            return;
        }
        VerityAdminSavedData data = getData(player.getServer());
        if (data != null) {
            data.isAdminAndReconcile(player.getUUID(), player.getGameProfile().getName());
        }
    }

    public static GrantResult grant(MinecraftServer server, String rawTarget, ServerPlayer caller) {
        if (server == null) {
            return GrantResult.fail("Server is not ready.");
        }
        String target = rawTarget == null ? "" : rawTarget.trim();
        if (target.isEmpty()) {
            return GrantResult.fail("Usage: /verity admin <username>");
        }
        VerityAdminSavedData data = getData(server);
        if (data == null) {
            return GrantResult.fail("Could not access world storage for Verity Admin list.");
        }

        // Support @s shorthand when executed by a player
        if (target.equalsIgnoreCase("@s")) {
            if (caller == null) {
                return GrantResult.fail("Console cannot use @s — specify a player username.");
            }
            boolean added = data.addByUuid(caller.getUUID(), caller.getGameProfile().getName());
            return added
                    ? GrantResult.granted(caller.getGameProfile().getName(), caller)
                    : GrantResult.already(caller.getGameProfile().getName(), caller);
        }

        // 1. Online player match (case-insensitive)
        ServerPlayer online = findOnlinePlayer(server, target);
        if (online != null) {
            String exactName = online.getGameProfile().getName();
            boolean added = data.addByUuid(online.getUUID(), exactName);
            return added
                    ? GrantResult.granted(exactName, online)
                    : GrantResult.already(exactName, online);
        }

        // 2. Cached offline GameProfile match (usercache.json)
        GameProfileCache profileCache = server.getProfileCache();
        if (profileCache != null) {
            Optional<GameProfile> cached = profileCache.get(target);
            if (cached.isPresent() && cached.get().getId() != null) {
                GameProfile gp = cached.get();
                String exactName = gp.getName() != null && !gp.getName().isBlank() ? gp.getName() : target;
                boolean added = data.addByUuid(gp.getId(), exactName);
                return added
                        ? GrantResult.granted(exactName, null)
                        : GrantResult.already(exactName, null);
            }
        }

        // 3. Pending offline username grant (validated MC username, auto-promoted on next login)
        if (!VALID_MC_USERNAME.matcher(target).matches()) {
            return GrantResult.fail("'" + target + "' is not an online player or valid Minecraft username.");
        }
        boolean added = data.addPendingName(target);
        return added
                ? GrantResult.granted(target, null)
                : GrantResult.already(target, null);
    }

    public static RevokeResult revoke(MinecraftServer server, String rawTarget, ServerPlayer caller) {
        if (server == null) {
            return RevokeResult.fail("Server is not ready.");
        }
        String target = rawTarget == null ? "" : rawTarget.trim();
        if (target.isEmpty()) {
            return RevokeResult.fail("Usage: /verity admin revoke <username>");
        }
        VerityAdminSavedData data = getData(server);
        if (data == null) {
            return RevokeResult.fail("Could not access world storage for Verity Admin list.");
        }

        if (target.equalsIgnoreCase("@s")) {
            if (caller == null) {
                return RevokeResult.fail("Console cannot use @s — specify a player username.");
            }
            boolean removed = data.removeByUuidOrName(caller.getUUID(), caller.getGameProfile().getName());
            return removed
                    ? RevokeResult.revoked(caller.getGameProfile().getName(), caller)
                    : RevokeResult.notAdmin(caller.getGameProfile().getName());
        }

        ServerPlayer online = findOnlinePlayer(server, target);
        if (online != null) {
            String exactName = online.getGameProfile().getName();
            boolean removed = data.removeByUuidOrName(online.getUUID(), exactName);
            return removed
                    ? RevokeResult.revoked(exactName, online)
                    : RevokeResult.notAdmin(exactName);
        }

        UUID cachedUuid = null;
        String displayName = target;
        GameProfileCache profileCache = server.getProfileCache();
        if (profileCache != null) {
            Optional<GameProfile> cached = profileCache.get(target);
            if (cached.isPresent() && cached.get().getId() != null) {
                cachedUuid = cached.get().getId();
                if (cached.get().getName() != null && !cached.get().getName().isBlank()) {
                    displayName = cached.get().getName();
                }
            }
        }

        String removedName = data.removeMatching(cachedUuid, displayName);
        if (removedName != null) {
            return RevokeResult.revoked(removedName, null);
        }
        return RevokeResult.notAdmin(displayName);
    }

    public static List<AdminEntry> listAdmins(MinecraftServer server) {
        if (server == null) {
            return List.of();
        }
        VerityAdminSavedData data = getData(server);
        if (data == null) {
            return List.of();
        }
        List<AdminEntry> entries = new ArrayList<>();
        for (Map.Entry<UUID, String> e : data.snapshotByUuid().entrySet()) {
            ServerPlayer online = server.getPlayerList().getPlayer(e.getKey());
            String name = online != null ? online.getGameProfile().getName() : e.getValue();
            entries.add(new AdminEntry(name, e.getKey(), online != null && !online.hasDisconnected()));
        }
        for (String pending : data.snapshotPendingNames()) {
            entries.add(new AdminEntry(pending + " (pending login)", null, false));
        }
        entries.sort(Comparator.comparing(a -> a.displayName().toLowerCase(Locale.ROOT)));
        return List.copyOf(entries);
    }

    public static List<String> listAdminNamesForSuggestions(MinecraftServer server) {
        if (server == null) {
            return List.of();
        }
        VerityAdminSavedData data = getData(server);
        if (data == null) {
            return List.of();
        }
        Set<String> names = new LinkedHashSet<>();
        for (Map.Entry<UUID, String> e : data.snapshotByUuid().entrySet()) {
            ServerPlayer online = server.getPlayerList().getPlayer(e.getKey());
            names.add(online != null ? online.getGameProfile().getName() : e.getValue());
        }
        names.addAll(data.snapshotPendingNames());
        return List.copyOf(names);
    }

    private static ServerPlayer findOnlinePlayer(MinecraftServer server, String name) {
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (sp.getGameProfile().getName().equalsIgnoreCase(name)) {
                return sp;
            }
        }
        return null;
    }

    private static VerityAdminSavedData getData(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        if (overworld == null) {
            return null;
        }
        return overworld.getDataStorage().computeIfAbsent(VerityAdminSavedData.FACTORY, DATA_NAME);
    }

    // -------------------------------------------------------------------------
    // World-Persisted SavedData
    // -------------------------------------------------------------------------
    public static final class VerityAdminSavedData extends SavedData {
        private static final String KEY_ADMINS = "admins";
        private static final String KEY_PENDING = "pending_names";
        private static final String KEY_UUID = "uuid";
        private static final String KEY_NAME = "name";

        static final SavedData.Factory<VerityAdminSavedData> FACTORY =
                new SavedData.Factory<>(VerityAdminSavedData::new, VerityAdminSavedData::load);

        private final Map<UUID, String> adminsByUuid = new LinkedHashMap<>();
        private final Map<String, String> pendingByLower = new LinkedHashMap<>();

        public VerityAdminSavedData() {}

        public static VerityAdminSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
            VerityAdminSavedData data = new VerityAdminSavedData();
            if (tag.contains(KEY_ADMINS, Tag.TAG_LIST)) {
                ListTag list = tag.getList(KEY_ADMINS, Tag.TAG_COMPOUND);
                for (int i = 0; i < list.size(); i++) {
                    CompoundTag entry = list.getCompound(i);
                    String rawUuid = entry.getString(KEY_UUID);
                    String name = entry.getString(KEY_NAME);
                    if (!rawUuid.isBlank()) {
                        try {
                            UUID uuid = UUID.fromString(rawUuid);
                            data.adminsByUuid.put(uuid, name.isBlank() ? rawUuid : name);
                        } catch (IllegalArgumentException ignored) {
                            // Ignore malformed legacy entry
                        }
                    }
                }
            }
            if (tag.contains(KEY_PENDING, Tag.TAG_LIST)) {
                ListTag pending = tag.getList(KEY_PENDING, Tag.TAG_STRING);
                for (int i = 0; i < pending.size(); i++) {
                    String name = pending.getString(i).trim();
                    if (!name.isBlank()) {
                        data.pendingByLower.put(name.toLowerCase(Locale.ROOT), name);
                    }
                }
            }
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag adminList = new ListTag();
            synchronized (this) {
                for (Map.Entry<UUID, String> entry : adminsByUuid.entrySet()) {
                    CompoundTag item = new CompoundTag();
                    item.putString(KEY_UUID, entry.getKey().toString());
                    item.putString(KEY_NAME, entry.getValue());
                    adminList.add(item);
                }
                ListTag pendingList = new ListTag();
                for (String pendingName : pendingByLower.values()) {
                    pendingList.add(StringTag.valueOf(pendingName));
                }
                tag.put(KEY_ADMINS, adminList);
                tag.put(KEY_PENDING, pendingList);
            }
            return tag;
        }

        synchronized boolean isAdminAndReconcile(UUID uuid, String currentName) {
            if (uuid == null) {
                return false;
            }
            String cleanName = (currentName == null || currentName.isBlank()) ? uuid.toString() : currentName;
            String lower = cleanName.toLowerCase(Locale.ROOT);
            if (adminsByUuid.containsKey(uuid)) {
                if (!cleanName.equals(adminsByUuid.get(uuid))) {
                    adminsByUuid.put(uuid, cleanName);
                    setDirty();
                }
                if (pendingByLower.remove(lower) != null) {
                    setDirty();
                }
                return true;
            }
            if (pendingByLower.remove(lower) != null) {
                adminsByUuid.put(uuid, cleanName);
                setDirty();
                return true;
            }
            return false;
        }

        synchronized boolean addByUuid(UUID uuid, String displayName) {
            String cleanName = (displayName == null || displayName.isBlank()) ? uuid.toString() : displayName;
            pendingByLower.remove(cleanName.toLowerCase(Locale.ROOT));
            if (adminsByUuid.containsKey(uuid)) {
                if (!cleanName.equals(adminsByUuid.get(uuid))) {
                    adminsByUuid.put(uuid, cleanName);
                    setDirty();
                }
                return false;
            }
            adminsByUuid.put(uuid, cleanName);
            setDirty();
            return true;
        }

        synchronized boolean addPendingName(String displayName) {
            String lower = displayName.toLowerCase(Locale.ROOT);
            for (String existingName : adminsByUuid.values()) {
                if (existingName.equalsIgnoreCase(displayName)) {
                    return false;
                }
            }
            if (pendingByLower.containsKey(lower)) {
                return false;
            }
            pendingByLower.put(lower, displayName);
            setDirty();
            return true;
        }

        synchronized boolean removeByUuidOrName(UUID uuid, String displayName) {
            return removeMatching(uuid, displayName) != null;
        }

        synchronized String removeMatching(UUID uuid, String displayName) {
            String removed = null;
            if (uuid != null) {
                removed = adminsByUuid.remove(uuid);
            }
            if (displayName != null && !displayName.isBlank()) {
                String lower = displayName.toLowerCase(Locale.ROOT);
                String pendingRemoved = pendingByLower.remove(lower);
                if (removed == null && pendingRemoved != null) {
                    removed = pendingRemoved;
                }
                UUID matchedUuid = null;
                for (Map.Entry<UUID, String> e : adminsByUuid.entrySet()) {
                    if (e.getValue().equalsIgnoreCase(displayName)) {
                        matchedUuid = e.getKey();
                        break;
                    }
                }
                if (matchedUuid != null) {
                    String byName = adminsByUuid.remove(matchedUuid);
                    if (removed == null) {
                        removed = byName;
                    }
                }
            }
            if (removed != null) {
                setDirty();
            }
            return removed;
        }

        synchronized Map<UUID, String> snapshotByUuid() {
            return new LinkedHashMap<>(adminsByUuid);
        }

        synchronized List<String> snapshotPendingNames() {
            return new ArrayList<>(pendingByLower.values());
        }
    }
}
