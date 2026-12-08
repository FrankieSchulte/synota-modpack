package com.synota.core.compat;

import com.synota.core.SynotaCore;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side stability &amp; lifecycle safeguards for PlayerRevive 2.1.x:
 * <ol>
 *   <li>Fixes {@code PlayerReviveServer.removePlayerAsHelper(Player)} (called via mixin) so it
 *       only posts {@code ReviveCancelEvent} when the player was actually reviving someone AND
 *       always sends {@code HelperPacket(null, false)} to clear the rescuer's revive HUD.</li>
 *   <li>Sanitizes bleeding players on every server tick: heals corrupt {@code health <= 0} zombie
 *       bleed-out states, prunes stale/disconnected/out-of-range helpers from
 *       {@code revivingPlayers} (sending {@code HelperPacket(null, false)}), and drives a stalled
 *       timer watchdog so no downed player's bleed timer or revive bar can ever freeze.</li>
 *   <li>Cleans up residual bleeding state and active helpers whenever a bleeding player truly dies
 *       or respawns (patching upstream {@code ReviveEventServer.playerDied} leaving
 *       {@code bleeding=true} on lethal deaths while downed).</li>
 * </ol>
 */
public final class PlayerReviveServerFixes {
    public static final int STALL_THRESHOLD_TICKS = 25;

    private static volatile boolean reflectionChecked = false;
    private static volatile boolean reflectionReady = false;

    private static Method prGetBleeding;
    private static Method prSendUpdatePacket;
    private static Method prRevive;
    private static Method prKill;

    private static Method bleedingIsBleeding;
    private static Method bleedingTick;
    private static Method bleedingRevived;
    private static Method bleedingBledOut;
    private static Method bleedingTimeLeft;
    private static Method bleedingGetProgress;
    private static Method bleedingRevivingPlayers;
    private static Method bleedingReviveMethod;

    private static Object prNetwork;
    private static Method networkSendToClient;
    private static Constructor<?> helperPacketCtor;
    private static Constructor<?> reviveCancelEventCtor;

    private static Object prConfig;
    private static Field cfgBleedingField;
    private static Field cfgBleedingHealthField;
    private static Field cfgReviveField;
    private static Field cfgReviveMaxDistanceField;

    private record BleedProgressSample(int timeLeft, float progress, int stalledTicks, boolean loggedStall) {}

    private final Map<UUID, BleedProgressSample> bleedWatchdog = new ConcurrentHashMap<>();

    /**
     * Pure watchdog state transition helper (unit-tested).
     */
    public static int nextStalledTicks(
            int prevTimeLeft,
            float prevProgress,
            int curTimeLeft,
            float curProgress,
            int prevStalledTicks
    ) {
        if (prevTimeLeft == curTimeLeft && Float.compare(prevProgress, curProgress) == 0) {
            return prevStalledTicks + 1;
        }
        return 0;
    }

    /**
     * Pure helper validity check for server-side {@code revivingPlayers} sanitization (unit-tested).
     */
    public static boolean isHelperInvalid(
            boolean helperNull,
            boolean helperRemoved,
            boolean helperAlive,
            boolean helperSpectator,
            boolean helperBleeding,
            boolean sameDimension,
            double distance,
            double maxDistance
    ) {
        if (helperNull || helperRemoved || !helperAlive || helperSpectator || helperBleeding || !sameDimension) {
            return true;
        }
        return !Double.isFinite(distance) || distance > Math.max(1.0, maxDistance) + 0.5;
    }

    /**
     * Replacement body for {@code PlayerReviveServer.removePlayerAsHelper(Player)} invoked from
     * {@code PlayerReviveRemoveHelperMixin}. Only cancels when the helper was actually reviving a
     * downed player, and immediately notifies the helper client via {@code HelperPacket(null, false)}.
     */
    @SuppressWarnings("unchecked")
    public static void removePlayerAsHelperCleanly(Player helper) {
        if (helper == null || !ensureReflection()) return;
        MinecraftServer server = helper.getServer();
        if (server == null) return;

        boolean removedAny = false;
        for (ServerPlayer target : server.getPlayerList().getPlayers()) {
            try {
                Object bleeding = prGetBleeding.invoke(null, target);
                if (bleeding == null) continue;
                Object listObj = bleedingRevivingPlayers.invoke(bleeding);
                if (!(listObj instanceof List<?> rawList) || rawList.isEmpty()) continue;
                List<Player> helpers = (List<Player>) rawList;
                if (helpers.remove(helper)) {
                    removedAny = true;
                    postReviveCancelEvent(helper, target);
                }
            } catch (Throwable ignored) {
            }
        }
        if (removedAny && helper instanceof ServerPlayer helperSp) {
            sendClearHelperPacket(helperSp);
        }
    }

    @SubscribeEvent
    @SuppressWarnings("unchecked")
    public void onServerTick(ServerTickEvent.Post event) {
        if (!ModList.get().isLoaded("playerrevive") || !ensureReflection()) return;
        MinecraftServer server = event.getServer();
        if (server == null) return;

        double maxDistance = getConfiguredMaxDistance();
        float bleedingHealth = getConfiguredBleedingHealth();

        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            try {
                Object bleeding = prGetBleeding.invoke(null, sp);
                if (bleeding == null || !Boolean.TRUE.equals(bleedingIsBleeding.invoke(bleeding))) {
                    bleedWatchdog.remove(sp.getUUID());
                    continue;
                }

                // 1. Heal corrupt zombie bleed-out (health <= 0 while isBleeding == true)
                //    which otherwise causes ReviveEventServer.playerTick to return early on !isAlive().
                if (sp.getHealth() <= 0.0f && !sp.isRemoved()) {
                    boolean bledOut = Boolean.TRUE.equals(bleedingBledOut.invoke(bleeding));
                    int timeLeft = ((Number) bleedingTimeLeft.invoke(bleeding)).intValue();
                    if (bledOut || timeLeft <= 0) {
                        SynotaCore.LOGGER.warn("[Synota] Completing stuck bleed-out kill for {} (health<=0, timeLeft={}).",
                                sp.getScoreboardName(), timeLeft);
                        bleedWatchdog.remove(sp.getUUID());
                        prKill.invoke(null, sp);
                        continue;
                    } else if (sp.deathTime > 0) {
                        SynotaCore.LOGGER.warn("[Synota] Clearing stale PlayerRevive bleeding state on dying player {}.",
                                sp.getScoreboardName());
                        bleedWatchdog.remove(sp.getUUID());
                        clearBleedingState(sp, bleeding);
                        continue;
                    } else {
                        SynotaCore.LOGGER.warn("[Synota] Restoring downed health ({}) for {} so PlayerRevive timer can tick.",
                                bleedingHealth, sp.getScoreboardName());
                        sp.setHealth(Math.min(sp.getMaxHealth(), Math.max(2.0f, bleedingHealth)));
                    }
                }

                // 2. Prune invalid, disconnected, cross-dimension, or out-of-range helpers
                Object listObj = bleedingRevivingPlayers.invoke(bleeding);
                if (listObj instanceof List<?> rawList && !rawList.isEmpty()) {
                    List<Player> helpers = (List<Player>) rawList;
                    Iterator<Player> it = helpers.iterator();
                    while (it.hasNext()) {
                        Player h = it.next();
                        boolean invalid = isHelperInvalid(
                                h == null,
                                h != null && h.isRemoved(),
                                h != null && h.isAlive(),
                                h != null && h.isSpectator(),
                                h != null && PlayerReviveWaterFix.isPlayerBleeding(h),
                                h != null && h.level() == sp.level(),
                                h != null ? h.distanceTo(sp) : Double.POSITIVE_INFINITY,
                                maxDistance
                        );
                        if (invalid) {
                            it.remove();
                            if (h != null) {
                                postReviveCancelEvent(h, sp);
                                if (h instanceof ServerPlayer hsp) {
                                    sendClearHelperPacket(hsp);
                                }
                            }
                        }
                    }
                }

                // 3. Frozen-timer / frozen-progress watchdog
                int curTimeLeft = ((Number) bleedingTimeLeft.invoke(bleeding)).intValue();
                float curProgress = ((Number) bleedingGetProgress.invoke(bleeding)).floatValue();
                BleedProgressSample prev = bleedWatchdog.get(sp.getUUID());
                if (prev == null) {
                    bleedWatchdog.put(sp.getUUID(), new BleedProgressSample(curTimeLeft, curProgress, 0, false));
                } else {
                    int stalled = nextStalledTicks(prev.timeLeft(), prev.progress(), curTimeLeft, curProgress, prev.stalledTicks());
                    if (stalled >= STALL_THRESHOLD_TICKS) {
                        if (!prev.loggedStall()) {
                            SynotaCore.LOGGER.warn("[Synota] PlayerRevive bleed timer stalled for {} (timeLeft={}, progress={}) — driving recovery tick.",
                                    sp.getScoreboardName(), curTimeLeft, curProgress);
                        }
                        bleedingTick.invoke(bleeding, sp);
                        prSendUpdatePacket.invoke(null, sp);
                        if (Boolean.TRUE.equals(bleedingRevived.invoke(bleeding))) {
                            bleedWatchdog.remove(sp.getUUID());
                            prRevive.invoke(null, sp);
                            continue;
                        }
                        if (Boolean.TRUE.equals(bleedingBledOut.invoke(bleeding))) {
                            bleedWatchdog.remove(sp.getUUID());
                            prKill.invoke(null, sp);
                            continue;
                        }
                        int afterTime = ((Number) bleedingTimeLeft.invoke(bleeding)).intValue();
                        float afterProg = ((Number) bleedingGetProgress.invoke(bleeding)).floatValue();
                        bleedWatchdog.put(sp.getUUID(), new BleedProgressSample(afterTime, afterProg, STALL_THRESHOLD_TICKS, true));
                    } else {
                        bleedWatchdog.put(sp.getUUID(), new BleedProgressSample(curTimeLeft, curProgress, stalled, prev.loggedStall()));
                    }
                }
            } catch (Throwable ignored) {
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlayerDiedFinal(LivingDeathEvent event) {
        if (event.isCanceled()) return;
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        if (!ModList.get().isLoaded("playerrevive") || !ensureReflection()) return;
        try {
            Object bleeding = prGetBleeding.invoke(null, sp);
            if (bleeding != null && Boolean.TRUE.equals(bleedingIsBleeding.invoke(bleeding))) {
                bleedWatchdog.remove(sp.getUUID());
                clearBleedingState(sp, bleeding);
            }
        } catch (Throwable ignored) {
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        bleedWatchdog.remove(sp.getUUID());
        if (!ModList.get().isLoaded("playerrevive") || !ensureReflection()) return;
        try {
            Object bleeding = prGetBleeding.invoke(null, sp);
            if (bleeding != null && Boolean.TRUE.equals(bleedingIsBleeding.invoke(bleeding))) {
                SynotaCore.LOGGER.info("[Synota] Clearing residual PlayerRevive bleeding flag on respawn for {}.", sp.getScoreboardName());
                clearBleedingState(sp, bleeding);
            }
            sendClearHelperPacket(sp);
        } catch (Throwable ignored) {
        }
    }

    @SubscribeEvent
    public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Player player = event.getEntity();
        bleedWatchdog.remove(player.getUUID());
        if (!player.level().isClientSide()) {
            removePlayerAsHelperCleanly(player);
        }
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        bleedWatchdog.clear();
    }

    @SuppressWarnings("unchecked")
    private static void clearBleedingState(ServerPlayer sp, Object bleeding) {
        try {
            Object listObj = bleedingRevivingPlayers.invoke(bleeding);
            if (listObj instanceof List<?> rawList && !rawList.isEmpty()) {
                List<Player> helpers = (List<Player>) rawList;
                for (Player h : helpers) {
                    if (h != null) {
                        postReviveCancelEvent(h, sp);
                        if (h instanceof ServerPlayer hsp) {
                            sendClearHelperPacket(hsp);
                        }
                    }
                }
                helpers.clear();
            }
            bleedingReviveMethod.invoke(bleeding, sp);
            sp.getPersistentData().remove("playerrevive:bleeding");
            sp.setForcedPose(null);
            prSendUpdatePacket.invoke(null, sp);
        } catch (Throwable ignored) {
        }
    }

    private static void postReviveCancelEvent(Player helper, Player target) {
        if (reviveCancelEventCtor == null) return;
        try {
            Object evt = reviveCancelEventCtor.newInstance(helper, target);
            if (evt instanceof Event neoforgeEvent) {
                NeoForge.EVENT_BUS.post(neoforgeEvent);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void sendClearHelperPacket(ServerPlayer helperSp) {
        if (prNetwork == null || networkSendToClient == null || helperPacketCtor == null || helperSp == null) return;
        try {
            Object pkt = helperPacketCtor.newInstance(null, false);
            networkSendToClient.invoke(prNetwork, pkt, helperSp);
        } catch (Throwable ignored) {
        }
    }

    private static double getConfiguredMaxDistance() {
        try {
            if (prConfig != null && cfgReviveField != null && cfgReviveMaxDistanceField != null) {
                Object rev = cfgReviveField.get(prConfig);
                if (rev != null) {
                    double d = cfgReviveMaxDistanceField.getDouble(rev);
                    if (Double.isFinite(d) && d > 0.0) return d;
                }
            }
        } catch (Throwable ignored) {
        }
        return 3.0;
    }

    private static float getConfiguredBleedingHealth() {
        try {
            if (prConfig != null && cfgBleedingField != null && cfgBleedingHealthField != null) {
                Object bleed = cfgBleedingField.get(prConfig);
                if (bleed != null) {
                    int h = cfgBleedingHealthField.getInt(bleed);
                    if (h > 0) return (float) h;
                }
            }
        } catch (Throwable ignored) {
        }
        return 10.0f;
    }

    private static boolean ensureReflection() {
        if (reflectionChecked) return reflectionReady;
        synchronized (PlayerReviveServerFixes.class) {
            if (reflectionChecked) return reflectionReady;
            reflectionChecked = true;
            if (!ModList.get().isLoaded("playerrevive")) return false;
            try {
                Class<?> prMain = Class.forName("team.creative.playerrevive.PlayerRevive");
                Class<?> srvCls = Class.forName("team.creative.playerrevive.server.PlayerReviveServer");
                Class<?> bleedingIface = Class.forName("team.creative.playerrevive.api.IBleeding");
                Class<?> helperPktCls = Class.forName("team.creative.playerrevive.packet.HelperPacket");
                Class<?> cancelEvtCls = Class.forName("team.creative.playerrevive.api.event.ReviveCancelEvent");
                Class<?> creativePacketCls = Class.forName("team.creative.creativecore.common.network.CreativePacket");

                prGetBleeding = srvCls.getMethod("getBleeding", Player.class);
                prSendUpdatePacket = srvCls.getMethod("sendUpdatePacket", Player.class);
                prRevive = srvCls.getMethod("revive", Player.class);
                prKill = srvCls.getMethod("kill", Player.class);

                bleedingIsBleeding = bleedingIface.getMethod("isBleeding");
                bleedingTick = bleedingIface.getMethod("tick", Player.class);
                bleedingRevived = bleedingIface.getMethod("revived");
                bleedingBledOut = bleedingIface.getMethod("bledOut");
                bleedingTimeLeft = bleedingIface.getMethod("timeLeft");
                bleedingGetProgress = bleedingIface.getMethod("getProgress");
                bleedingRevivingPlayers = bleedingIface.getMethod("revivingPlayers");
                bleedingReviveMethod = bleedingIface.getMethod("revive", Player.class);

                prNetwork = prMain.getField("NETWORK").get(null);
                if (prNetwork != null) {
                    networkSendToClient = prNetwork.getClass().getMethod("sendToClient", creativePacketCls, ServerPlayer.class);
                }
                helperPacketCtor = helperPktCls.getConstructor(UUID.class, boolean.class);
                reviveCancelEventCtor = cancelEvtCls.getConstructor(Player.class, Player.class);

                prConfig = prMain.getField("CONFIG").get(null);
                if (prConfig != null) {
                    cfgBleedingField = prConfig.getClass().getField("bleeding");
                    cfgBleedingHealthField = cfgBleedingField.getType().getField("bleedingHealth");
                    cfgReviveField = prConfig.getClass().getField("revive");
                    cfgReviveMaxDistanceField = cfgReviveField.getType().getField("maxDistance");
                }

                reflectionReady = true;
            } catch (Throwable t) {
                SynotaCore.LOGGER.warn("[Synota] PlayerRevive server fixes reflection unavailable: {}", t.toString());
            }
            return reflectionReady;
        }
    }
}
