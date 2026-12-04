package com.synota.core.perf;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * O(1) server-side tracker for loaded entities carrying Incendium's {@code in.ticking_entity} tag.
 *
 * <p>Syncs two fail-open scoreboard flags ({@code $synota.no_ticking_mobs} and
 * {@code $synota.no_ticking_other} inside objective {@code in.dummy}) only when the loaded count
 * flips between zero and non-zero (plus a 100-tick self-healing refresh). When zero entities
 * carry the tag (the common case outside active Nether Incendium zones), our optimized
 * {@code incendium:clocks/main} skips both per-tick full-world {@code @e[...]} entity scans.
 */
public final class IncendiumTickTagTracker {
    public static final String TARGET_TAG = "in.ticking_entity";
    private static final String OBJECTIVE_NAME = "in.dummy";
    private static final ScoreHolder HOLDER_NO_MOBS = ScoreHolder.forNameOnly("$synota.no_ticking_mobs");
    private static final ScoreHolder HOLDER_NO_OTHER = ScoreHolder.forNameOnly("$synota.no_ticking_other");

    private static final Set<Entity> TICKING_MOBS = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Set<Entity> TICKING_OTHER = Collections.newSetFromMap(new IdentityHashMap<>());

    private static int lastSyncedNoMobs = -1;
    private static int lastSyncedNoOther = -1;
    private static int refreshCountdown = 0;

    public static void onTagAdded(Entity entity) {
        if (entity == null || entity.level().isClientSide() || entity.isRemoved()) {
            return;
        }
        if (entity instanceof LivingEntity) {
            if (!(entity instanceof Player)) {
                TICKING_MOBS.add(entity);
            }
        } else {
            TICKING_OTHER.add(entity);
        }
    }

    public static void onTagRemoved(Entity entity) {
        if (entity == null) {
            return;
        }
        if (!TICKING_MOBS.isEmpty()) {
            TICKING_MOBS.remove(entity);
        }
        if (!TICKING_OTHER.isEmpty()) {
            TICKING_OTHER.remove(entity);
        }
    }

    private static void pruneRemoved() {
        if (!TICKING_MOBS.isEmpty()) {
            TICKING_MOBS.removeIf(e -> e.isRemoved() || !e.getTags().contains(TARGET_TAG));
        }
        if (!TICKING_OTHER.isEmpty()) {
            TICKING_OTHER.removeIf(e -> e.isRemoved() || !e.getTags().contains(TARGET_TAG));
        }
    }

    private static void resetAll() {
        TICKING_MOBS.clear();
        TICKING_OTHER.clear();
        lastSyncedNoMobs = -1;
        lastSyncedNoOther = -1;
        refreshCountdown = 0;
    }

    @SubscribeEvent
    public void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        Entity entity = event.getEntity();
        if (entity.getTags().contains(TARGET_TAG)) {
            onTagAdded(entity);
        }
    }

    @SubscribeEvent
    public void onEntityLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        onTagRemoved(event.getEntity());
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        resetAll();
    }

    @SubscribeEvent
    public void onServerTickPre(ServerTickEvent.Pre event) {
        boolean periodicRefresh = false;
        if (--refreshCountdown <= 0) {
            refreshCountdown = 100;
            pruneRemoved();
            periodicRefresh = true;
        }

        int noMobs = TICKING_MOBS.isEmpty() ? 1 : 0;
        int noOther = TICKING_OTHER.isEmpty() ? 1 : 0;
        if (!periodicRefresh && noMobs == lastSyncedNoMobs && noOther == lastSyncedNoOther) {
            return;
        }

        MinecraftServer server = event.getServer();
        Scoreboard scoreboard = server.getScoreboard();
        Objective obj = scoreboard.getObjective(OBJECTIVE_NAME);
        if (obj == null) {
            lastSyncedNoMobs = -1;
            lastSyncedNoOther = -1;
            return;
        }

        scoreboard.getOrCreatePlayerScore(HOLDER_NO_MOBS, obj).set(noMobs);
        scoreboard.getOrCreatePlayerScore(HOLDER_NO_OTHER, obj).set(noOther);
        lastSyncedNoMobs = noMobs;
        lastSyncedNoOther = noOther;
    }
}
