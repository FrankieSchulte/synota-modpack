package com.synota.core.compat;

import com.synota.core.SynotaCore;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side Epic Fight progression & feel enforcer:
 * 1. On ServerStartedEvent, disables Epic Fight's manual mode-switch gamerule (canSwitchPlayerMode /
 *    canSwitchCombat) and heavy fall-landing animation gamerule (hasFallAnimation) on EXISTING worlds
 *    as well as newly created worlds.
 * 2. Keeps players in Epic Fight mode on login, respawn, and dimension travel — while explicitly
 *    leaving any mario64_dimension:* dimension untouched so Retro64 Mario mode works cleanly.
 */
public final class EpicFightModeEnforcer {
    private static final String MARIO64_NAMESPACE = "mario64_dimension";

    private static volatile boolean reflectionChecked = false;
    private static Method getEntityPatchMethod = null;
    private static Class<?> playerPatchClass = null;
    private static Method isEpicFightModeMethod = null;
    private static Method toEpicFightModeMethod = null;

    private final Map<UUID, Integer> pendingModeChecks = new ConcurrentHashMap<>();

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        if (!ModList.get().isLoaded("epicfight")) return;
        enforceEpicFightGameRules(event.getServer());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!ModList.get().isLoaded("epicfight")) return;
        if (event.getEntity() instanceof ServerPlayer sp && !isMario64Dimension(sp)) {
            ensureEpicFightMode(sp);
            pendingModeChecks.put(sp.getUUID(), 5);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!ModList.get().isLoaded("epicfight")) return;
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        if (isMario64Dimension(sp)) {
            pendingModeChecks.remove(sp.getUUID());
            return;
        }
        ensureEpicFightMode(sp);
        pendingModeChecks.put(sp.getUUID(), 5);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!ModList.get().isLoaded("epicfight")) return;
        if (event.getEntity() instanceof ServerPlayer sp && !isMario64Dimension(sp)) {
            ensureEpicFightMode(sp);
            pendingModeChecks.put(sp.getUUID(), 5);
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        pendingModeChecks.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || pendingModeChecks.isEmpty()) return;
        MinecraftServer server = event.getServer();
        if (server == null) return;

        Iterator<Map.Entry<UUID, Integer>> it = pendingModeChecks.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Integer> entry = it.next();
            int remaining = entry.getValue() - 1;
            if (remaining > 0) {
                entry.setValue(remaining);
                continue;
            }
            it.remove();
            ServerPlayer sp = server.getPlayerList().getPlayer(entry.getKey());
            if (sp != null && !isMario64Dimension(sp)) {
                ensureEpicFightMode(sp);
            }
        }
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        pendingModeChecks.clear();
    }

    public static boolean isMario64Dimension(ServerPlayer player) {
        if (player == null) return false;
        ResourceLocation dimId = player.serverLevel().dimension().location();
        return MARIO64_NAMESPACE.equals(dimId.getNamespace());
    }

    private static void enforceEpicFightGameRules(MinecraftServer server) {
        if (server == null) return;
        GameRules rules = server.getGameRules();
        try {
            GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
                @Override
                public void visitBoolean(GameRules.Key<GameRules.BooleanValue> key, GameRules.Type<GameRules.BooleanValue> type) {
                    String id = key.getId();
                    if ("canSwitchPlayerMode".equals(id)
                            || "canSwitchCombat".equals(id)
                            || "hasFallAnimation".equals(id)) {
                        GameRules.BooleanValue rule = rules.getRule(key);
                        if (rule != null && rule.get()) {
                            rule.set(false, server);
                            SynotaCore.LOGGER.info("[Synota] Enforced Epic Fight gamerule {} = false", id);
                        }
                    }
                }
            });
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Failed enforcing Epic Fight gamerules: {}", t.getMessage());
        }
    }

    private static void ensureEpicFightMode(ServerPlayer player) {
        if (player == null || isMario64Dimension(player)) return;
        ensureReflection();
        if (getEntityPatchMethod == null || playerPatchClass == null || toEpicFightModeMethod == null) {
            return;
        }
        try {
            Object patch = getEntityPatchMethod.invoke(null, player, playerPatchClass);
            if (patch == null) return;
            boolean alreadyEpicFight = isEpicFightModeMethod != null
                    && Boolean.TRUE.equals(isEpicFightModeMethod.invoke(patch));
            if (!alreadyEpicFight) {
                toEpicFightModeMethod.invoke(patch, true);
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] Epic Fight mode sync skipped for {}: {}", player.getScoreboardName(), t.getMessage());
        }
    }

    private static void ensureReflection() {
        if (reflectionChecked) return;
        synchronized (EpicFightModeEnforcer.class) {
            if (reflectionChecked) return;
            reflectionChecked = true;
            if (!ModList.get().isLoaded("epicfight")) return;
            try {
                Class<?> capCls = Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities");
                Class<?> patchCls = Class.forName("yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch");

                // Use exact getMethod(Entity.class, Class.class) instead of getMethods() so Forge's
                // RuntimeDistCleaner on DEDICATED_SERVER never resolves unrelated client-only overloads
                // whose signatures reference LocalPlayer.
                Method foundGetPatch = null;
                try {
                    foundGetPatch = capCls.getMethod("getEntityPatch", net.minecraft.world.entity.Entity.class, Class.class);
                } catch (NoSuchMethodException ignored) {
                    foundGetPatch = capCls.getMethod("getEntityPatch", Object.class, Class.class);
                }
                if (foundGetPatch == null) {
                    SynotaCore.LOGGER.warn("[Synota] Could not locate EpicFightCapabilities.getEntityPatch(entity, Class).");
                    return;
                }

                getEntityPatchMethod = foundGetPatch;
                playerPatchClass = patchCls;
                isEpicFightModeMethod = patchCls.getMethod("isEpicFightMode");
                toEpicFightModeMethod = patchCls.getMethod("toEpicFightMode", boolean.class);
                SynotaCore.LOGGER.info("[Synota] Epic Fight server mode enforcer active (all non-SM64 dimensions).");
            } catch (Throwable t) {
                SynotaCore.LOGGER.warn("[Synota] Epic Fight server reflection unavailable: {}", t.getMessage());
            }
        }
    }
}
