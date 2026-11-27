package com.synota.oracle.entity;

import com.synota.oracle.item.VerityOrbItem;
import com.synota.oracle.memory.VerityPlayerData;
import com.synota.oracle.registry.VerityRegistry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side lifecycle manager ensuring each player has at most one active physical {@link VerityEntity},
 * handling {@code /verity summon}, {@code /verity pocket}, {@code /verity follow}, {@code /verity stay},
 * cross-dimension following, and bag/world location inspection for WorldContext &amp; muffled audio.
 */
public final class VerityCompanionManager {
    private static final Map<UUID, UUID> OWNER_TO_ENTITY = new ConcurrentHashMap<>();

    private VerityCompanionManager() {}

    public record CompanionPresence(
            String location,   // "floating_nearby" | "floating_far" | "in_bag_muffled" | "held_in_hand" | "not_summoned"
            String mode,       // "following" | "staying" | "pocketed" | "not_summoned"
            double distanceBlocks,
            boolean muffledInBag,
            VerityEntity activeEntity
    ) {}

    public static void unregisterEntity(UUID ownerUuid, UUID entityUuid) {
        if (ownerUuid == null || entityUuid == null) return;
        OWNER_TO_ENTITY.remove(ownerUuid, entityUuid);
    }

    public static void clearCache() {
        OWNER_TO_ENTITY.clear();
    }

    /**
     * Locates the player's currently spawned {@link VerityEntity} across loaded levels (if any).
     */
    public static VerityEntity findActiveVerity(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return null;
        }
        UUID ownerId = player.getUUID();
        UUID cachedId = OWNER_TO_ENTITY.get(ownerId);
        if (cachedId != null) {
            for (ServerLevel lvl : server.getAllLevels()) {
                Entity e = lvl.getEntity(cachedId);
                if (e instanceof VerityEntity ve && ve.isAlive() && ve.isOwnedBy(player)) {
                    return ve;
                }
            }
            OWNER_TO_ENTITY.remove(ownerId, cachedId);
        }

        // Fallback search near the player in current level (e.g., right after chunk/world reload)
        ServerLevel currentLevel = player.serverLevel();
        AABB box = player.getBoundingBox().inflate(96.0);
        List<VerityEntity> nearby = currentLevel.getEntitiesOfClass(
                VerityEntity.class,
                box,
                ve -> ve.isAlive() && ve.isOwnedBy(player)
        );
        if (!nearby.isEmpty()) {
            VerityEntity found = nearby.get(0);
            OWNER_TO_ENTITY.put(ownerId, found.getUUID());
            return found;
        }
        return null;
    }

    /**
     * Summons or moves the player's Verity entity cleanly to {@code pos} in the player's current dimension.
     * Removes any duplicate Verity instances or spare Verity Orb items when invoked via command.
     */
    public static VerityEntity summonAt(ServerPlayer player, Vec3 pos, boolean stripOrbFromInventory) {
        ServerLevel targetLevel = player.serverLevel();
        VerityEntity existing = findActiveVerity(player);
        String prevExpr = "neutral";
        if (existing != null) {
            prevExpr = existing.getExpression();
            if (existing.level() == targetLevel) {
                existing.teleportTo(pos.x, pos.y, pos.z);
                existing.setDeltaMovement(Vec3.ZERO);
                existing.setStaying(false);
                VerityPlayerData.setStaying(player, false);
                if (stripOrbFromInventory) {
                    removeOrbsFromInventory(player);
                }
                OWNER_TO_ENTITY.put(player.getUUID(), existing.getUUID());
                return existing;
            }
            existing.discard();
            OWNER_TO_ENTITY.remove(player.getUUID());
        }

        VerityEntity fresh = VerityRegistry.VERITY_ENTITY.get().create(targetLevel);
        if (fresh == null) {
            return null;
        }
        fresh.moveTo(pos.x, pos.y, pos.z, player.getYRot() + 180.0f, 0.0f);
        fresh.setOwnerUuid(player.getUUID());
        fresh.setExpression(prevExpr);
        fresh.setStaying(false);
        VerityPlayerData.setStaying(player, false);
        targetLevel.addFreshEntity(fresh);
        OWNER_TO_ENTITY.put(player.getUUID(), fresh.getUUID());

        if (stripOrbFromInventory) {
            removeOrbsFromInventory(player);
        }
        return fresh;
    }

    public static VerityEntity summonBesideOwner(ServerPlayer player) {
        return summonAt(player, VerityEntity.computeShoulderTarget(player), true);
    }

    /**
     * Tucks the player's Verity into their inventory as a {@code synota_oracle:verity_orb}.
     */
    public static boolean pocketVerity(ServerPlayer player) {
        VerityEntity existing = findActiveVerity(player);
        if (existing != null) {
            ItemStack orb = VerityOrbItem.createFromEntity(existing, player);
            existing.discard();
            OWNER_TO_ENTITY.remove(player.getUUID());
            if (!hasOrbInInventory(player)) {
                if (!player.getInventory().add(orb)) {
                    player.drop(orb, false);
                }
            }
            return true;
        }
        if (hasOrbInInventory(player)) {
            return false; // Already pocketed
        }
        ItemStack orb = VerityOrbItem.createDefault(player);
        if (!player.getInventory().add(orb)) {
            player.drop(orb, false);
        }
        return true;
    }

    /**
     * Sets Follow or Stay mode, summoning Verity beside the player if following and not currently in-world.
     */
    public static VerityEntity setFollowOrStay(ServerPlayer player, boolean stay) {
        VerityPlayerData.setStaying(player, stay);
        VerityEntity existing = findActiveVerity(player);
        if (existing != null) {
            existing.setStaying(stay);
            return existing;
        }
        if (!stay) {
            return summonBesideOwner(player);
        }
        return null;
    }

    /**
     * Smoothly brings Verity into the new dimension when its owner passes through a portal while in Follow mode.
     */
    public static void handlePlayerChangedDimension(ServerPlayer player) {
        if (VerityPlayerData.isStaying(player) || hasOrbInInventory(player)) {
            return;
        }
        VerityEntity existing = findActiveVerity(player);
        if (existing != null && !existing.isStaying() && existing.level() != player.serverLevel()) {
            summonAt(player, VerityEntity.computeShoulderTarget(player), false);
        }
    }

    /**
     * Inspects whether Verity is floating nearby, floating far away, held in hand, tucked inside
     * the player's bag (muffled!), or not summoned.
     */
    public static CompanionPresence inspectPresence(ServerPlayer player) {
        VerityEntity active = findActiveVerity(player);
        if (active != null && active.level() == player.serverLevel()) {
            double dist = active.position().distanceTo(player.position());
            String loc = dist <= 18.0 ? "floating_nearby" : "floating_far";
            String mode = active.isStaying() ? "staying" : "following";
            return new CompanionPresence(loc, mode, dist, false, active);
        }

        if (isHoldingOrb(player)) {
            return new CompanionPresence("held_in_hand", "pocketed", 0.3, false, null);
        }
        if (hasOrbInInventory(player)) {
            return new CompanionPresence("in_bag_muffled", "pocketed", 0.0, true, null);
        }
        if (active != null) {
            // Active in another dimension
            return new CompanionPresence("other_dimension", active.isStaying() ? "staying" : "following", -1.0, false, active);
        }
        return new CompanionPresence("not_summoned", "not_summoned", -1.0, false, null);
    }

    public static boolean isHoldingOrb(ServerPlayer player) {
        return player.getMainHandItem().is(VerityRegistry.VERITY_ORB.get())
                || player.getOffhandItem().is(VerityRegistry.VERITY_ORB.get());
    }

    public static boolean hasOrbInInventory(ServerPlayer player) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(VerityRegistry.VERITY_ORB.get())) {
                return true;
            }
        }
        return false;
    }

    private static void removeOrbsFromInventory(ServerPlayer player) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (st.is(VerityRegistry.VERITY_ORB.get())) {
                inv.setItem(i, ItemStack.EMPTY);
            }
        }
    }
}
