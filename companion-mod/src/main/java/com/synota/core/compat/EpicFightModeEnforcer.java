package com.synota.core.compat;

import com.synota.core.SynotaCore;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side Epic Fight progression &amp; feel enforcer (NeoForge 1.21.1):
 * 1. On ServerStartedEvent, disables Epic Fight's manual mode-switch gamerule (canSwitchPlayerMode /
 *    canSwitchCombat) and heavy fall-landing animation gamerule (hasFallAnimation) on existing &amp; new worlds.
 * 2. Keeps players in Epic Fight mode on login, respawn, and dimension travel via fail-safe MethodHandle
 *    resolution (avoiding {@code Class.getMethod}, which triggers client-only {@code LocalPlayer} classloading
 *    on dedicated servers via sibling methods on {@code EpicFightCapabilities}) while guarding any
 *    future retro64 / mario64_dimension cleanly.
 */
public final class EpicFightModeEnforcer {
    private static final String MARIO64_NAMESPACE = "mario64_dimension";

    private static volatile boolean reflectionChecked = false;
    private static MethodHandle getServerPlayerPatchHandle = null;
    private static MethodHandle getEntityPatchHandle = null;
    private static Class<?> playerPatchClass = null;
    private static MethodHandle isEpicFightModeHandle = null;
    private static MethodHandle toEpicFightModeHandle = null;
    private static MethodHandle getSkillHandle = null;
    private static MethodHandle containerGetSkillHandle = null;
    private static MethodHandle containerSetSkillHandle = null;
    private static MethodHandle deferredGetHandle = null;
    private static Object comboAttacksSlot = null;
    private static Object knockdownWakeupSlot = null;
    private static Object comboAttacksHolder = null;
    private static Object knockdownWakeupHolder = null;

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
    public void onServerTick(ServerTickEvent.Post event) {
        if (pendingModeChecks.isEmpty()) return;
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
        if (player == null || !ModList.get().isLoaded("retro64")) return false;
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
        if ((getServerPlayerPatchHandle == null && getEntityPatchHandle == null)
                || playerPatchClass == null
                || toEpicFightModeHandle == null) {
            return;
        }
        try {
            Object patch = getServerPlayerPatchHandle != null
                    ? getServerPlayerPatchHandle.invoke(player)
                    : getEntityPatchHandle.invoke((Entity) player, playerPatchClass);
            if (patch == null || !playerPatchClass.isInstance(patch)) return;
            boolean alreadyEpicFight = isEpicFightModeHandle != null
                    && Boolean.TRUE.equals(isEpicFightModeHandle.invoke(patch));
            if (!alreadyEpicFight) {
                toEpicFightModeHandle.invoke(patch, true);
            }
            ensureServerDefaultSkillSlot(player, patch, comboAttacksSlot, comboAttacksHolder, "COMBO_ATTACKS");
            ensureServerDefaultSkillSlot(player, patch, knockdownWakeupSlot, knockdownWakeupHolder, "KNOCKDOWN_WAKEUP");
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] Epic Fight mode sync skipped for {}: {}", player.getScoreboardName(), t.getMessage());
        }
    }

    private static void ensureServerDefaultSkillSlot(
            ServerPlayer player,
            Object patch,
            Object slot,
            Object skillHolder,
            String label
    ) {
        if (getSkillHandle == null || containerGetSkillHandle == null
                || containerSetSkillHandle == null || deferredGetHandle == null
                || slot == null || skillHolder == null) {
            return;
        }
        try {
            Object container = getSkillHandle.invoke(patch, slot);
            if (container == null) return;
            if (containerGetSkillHandle.invoke(container) == null) {
                Object skill = deferredGetHandle.invoke(skillHolder);
                if (skill != null) {
                    containerSetSkillHandle.invoke(container, skill);
                    SynotaCore.LOGGER.info("[Synota] Restored missing Epic Fight {} skill slot for {}", label, player.getScoreboardName());
                }
            }
        } catch (Throwable ignored) {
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
                MethodHandles.Lookup lookup = MethodHandles.publicLookup();

                // Use MethodHandles.Lookup.findStatic with exact descriptors instead of Class.getMethod:
                // EpicFightCapabilities declares getLocalPlayerPatch(LocalPlayer), so reflective method
                // enumeration triggers RuntimeDistCleaner crashes on DEDICATED_SERVER.
                MethodHandle serverPatchMh = null;
                MethodHandle entityPatchMh = null;
                try {
                    Class<?> serverPatchCls = Class.forName("yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch");
                    serverPatchMh = lookup.findStatic(
                            capCls,
                            "getServerPlayerPatch",
                            MethodType.methodType(serverPatchCls, ServerPlayer.class)
                    );
                } catch (Throwable ignored) {
                    Class<?> entityPatchCls = Class.forName("yesman.epicfight.world.capabilities.entitypatch.EntityPatch");
                    entityPatchMh = lookup.findStatic(
                            capCls,
                            "getEntityPatch",
                            MethodType.methodType(entityPatchCls, Entity.class, Class.class)
                    );
                }

                MethodHandle isMode = lookup.findVirtual(patchCls, "isEpicFightMode", MethodType.methodType(boolean.class));
                MethodHandle toMode = lookup.findVirtual(patchCls, "toEpicFightMode", MethodType.methodType(void.class, boolean.class));

                getServerPlayerPatchHandle = serverPatchMh;
                getEntityPatchHandle = entityPatchMh;
                playerPatchClass = patchCls;
                isEpicFightModeHandle = isMode;
                toEpicFightModeHandle = toMode;

                try {
                    Class<?> skillSlotIface = Class.forName("yesman.epicfight.skill.SkillSlot");
                    Class<?> skillSlotsEnum = Class.forName("yesman.epicfight.skill.SkillSlots");
                    Class<?> containerCls = Class.forName("yesman.epicfight.skill.SkillContainer");
                    Class<?> skillCls = Class.forName("yesman.epicfight.skill.Skill");
                    Class<?> skillsCls = Class.forName("yesman.epicfight.registry.entries.EpicFightSkills");

                    getSkillHandle = lookup.findVirtual(patchCls, "getSkill", MethodType.methodType(containerCls, skillSlotIface));
                    containerGetSkillHandle = lookup.findVirtual(containerCls, "getSkill", MethodType.methodType(skillCls));
                    containerSetSkillHandle = lookup.findVirtual(containerCls, "setSkill", MethodType.methodType(boolean.class, skillCls));
                    comboAttacksSlot = skillSlotsEnum.getField("COMBO_ATTACKS").get(null);
                    knockdownWakeupSlot = skillSlotsEnum.getField("KNOCKDOWN_WAKEUP").get(null);
                    comboAttacksHolder = skillsCls.getField("COMBO_ATTACKS").get(null);
                    knockdownWakeupHolder = skillsCls.getField("KNOCKDOWN_WAKEUP").get(null);
                    if (comboAttacksHolder != null) {
                        deferredGetHandle = lookup.findVirtual(java.util.function.Supplier.class, "get", MethodType.methodType(Object.class));
                    }
                } catch (Throwable ignored) {
                }

                SynotaCore.LOGGER.info("[Synota] Epic Fight server mode enforcer active.");
            } catch (Throwable t) {
                SynotaCore.LOGGER.warn("[Synota] Epic Fight server reflection unavailable: {}", t.getMessage());
            }
        }
    }
}
