package com.synota.core.coop;

import com.synota.core.SynotaCore;
import com.synota.core.config.SynotaConfig;
import com.synota.core.network.ShowToastPacket;
import com.synota.core.network.SynotaNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Co-op Teammate Downed HUD Alert handler integrated safely with PlayerRevive (zero hard dependency).
 * When a player enters PlayerRevive's bleeding-out state, alerts nearby teammates in the same dimension
 * with a crisp directional toast (e.g., "42m NE · Revive before bleedout!").
 */
public final class CoopDownedAlertHandler {
    private static final int CHECK_INTERVAL_TICKS = 15;
    private static final String[] COMPASS_8 = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

    private static volatile boolean reflectionChecked = false;
    private static Method prGetBleeding;
    private static Method prIsPlayerBleeding;
    private static Method bleedingIsBleeding;

    private final Set<UUID> currentlyDowned = ConcurrentHashMap.newKeySet();
    private int tickCounter = 0;

    private static void ensureInit() {
        if (reflectionChecked) return;
        synchronized (CoopDownedAlertHandler.class) {
            if (reflectionChecked) return;
            if (ModList.get().isLoaded("playerrevive")) {
                try {
                    Class<?> srvCls = Class.forName("team.creative.playerrevive.server.PlayerReviveServer");
                    try {
                        prGetBleeding = srvCls.getMethod("getBleeding", Player.class);
                    } catch (NoSuchMethodException ignored) {
                    }
                    try {
                        prIsPlayerBleeding = srvCls.getMethod("isPlayerBleeding", Player.class);
                    } catch (NoSuchMethodException ignored) {
                    }
                    SynotaCore.LOGGER.debug("Hooked PlayerReviveServer for Co-op Downed HUD alerts.");
                } catch (Throwable t) {
                    SynotaCore.LOGGER.debug("Optional PlayerRevive hook skipped: {}", t.getMessage());
                }
            }
            reflectionChecked = true;
        }
    }

    private static boolean isPlayerDowned(ServerPlayer player) {
        ensureInit();
        if (prIsPlayerBleeding != null) {
            try {
                Object res = prIsPlayerBleeding.invoke(null, player);
                if (res instanceof Boolean b) return b;
            } catch (Throwable ignored) {
            }
        }
        if (prGetBleeding != null) {
            try {
                Object bleeding = prGetBleeding.invoke(null, player);
                if (bleeding != null) {
                    if (bleedingIsBleeding == null) {
                        bleedingIsBleeding = bleeding.getClass().getMethod("isBleeding");
                    }
                    Object res = bleedingIsBleeding.invoke(bleeding);
                    if (res instanceof Boolean b) return b;
                }
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!SynotaConfig.SERVER.enableCoopDownedAlerts.get()) return;
        ensureInit();
        if (prGetBleeding == null && prIsPlayerBleeding == null) return;

        tickCounter++;
        if (tickCounter < CHECK_INTERVAL_TICKS) return;
        tickCounter = 0;

        MinecraftServer server = event.getServer();
        if (server == null) return;

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.isAlive()) {
                currentlyDowned.remove(player.getUUID());
                continue;
            }
            boolean downedNow = isPlayerDowned(player);
            if (downedNow) {
                if (currentlyDowned.add(player.getUUID())) {
                    broadcastDownedAlert(server, player);
                }
            } else {
                currentlyDowned.remove(player.getUUID());
            }
        }
    }

    private static void broadcastDownedAlert(MinecraftServer server, ServerPlayer downed) {
        int maxRadius = SynotaConfig.SERVER.coopDownedAlertRadius.get();
        double maxDistSq = maxRadius > 0 ? (double) maxRadius * (double) maxRadius : Double.MAX_VALUE;
        int notifiedCount = 0;

        for (ServerPlayer ally : server.getPlayerList().getPlayers()) {
            if (ally.getUUID().equals(downed.getUUID())) continue;
            if (!ally.isAlive() || ally.isSpectator()) continue;
            if (!ally.level().dimension().equals(downed.level().dimension())) continue;

            double dx = downed.getX() - ally.getX();
            double dy = downed.getY() - ally.getY();
            double dz = downed.getZ() - ally.getZ();
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq > maxDistSq) continue;

            int meters = Math.max(1, (int) Math.round(Math.sqrt(distSq)));
            String compass = formatCompassDirection(dx, dz);
            String elevation = Math.abs(dy) >= 12.0 ? (dy > 0 ? " (above)" : " (below)") : "";

            SynotaNetwork.sendToPlayer(ally, new ShowToastPacket(
                    ShowToastPacket.Kind.DEATH_STAKES,
                    "Teammate Downed: " + downed.getScoreboardName(),
                    meters + "m " + compass + elevation + " · Revive before bleedout!"
            ));
            notifiedCount++;
        }

        if (notifiedCount > 0) {
            SynotaNetwork.sendToPlayer(downed, new ShowToastPacket(
                    ShowToastPacket.Kind.INFO,
                    "Distress Beacon Sent",
                    notifiedCount + " nearby teammate" + (notifiedCount == 1 ? "" : "s") + " alerted to your position"
            ));
        }
    }

    /**
     * Converts Minecraft world delta (+X = East, +Z = South, -Z = North, -X = West) into 8-way compass label.
     */
    public static String formatCompassDirection(double dx, double dz) {
        if (Math.abs(dx) < 0.01 && Math.abs(dz) < 0.01) return "Here";
        // Angle clockwise from North (-Z): atan2(dx, -dz)
        double deg = Math.toDegrees(Math.atan2(dx, -dz));
        if (deg < 0.0) deg += 360.0;
        int idx = (int) Math.round(deg / 45.0) % 8;
        return COMPASS_8[idx];
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        currentlyDowned.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        currentlyDowned.clear();
    }
}
