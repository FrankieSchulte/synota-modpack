package com.synota.core.compat;

import com.synota.core.SynotaCore;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.lang.reflect.Method;

/**
 * Water buoyancy &amp; anti-swim safeguard for downed/bleeding players in PlayerRevive:
 * <ul>
 *   <li>Prevents bleeding players from actively swimming or diving underwater (PlayerRevive forces
 *       {@code Pose.SWIMMING} while downed, which otherwise lets players swim down and drown).</li>
 *   <li>Gently buoys downed players up to the water surface so they float passively on top of
 *       oceans/rivers/lakes instead of sinking or swimming while awaiting revival.</li>
 * </ul>
 */
public final class PlayerReviveWaterFix {
    private static volatile boolean reflectionChecked = false;
    private static volatile boolean reflectionReady = false;
    private static Method getBleedingMethod;
    private static Method isBleedingMethod;

    @SubscribeEvent
    public void onPlayerTickPost(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player == null || player.isSpectator() || !player.isAlive()) {
            return;
        }
        if (!isPlayerBleeding(player)) {
            return;
        }

        // Only intervene when the downed player is in water
        if (!player.isInWater() && !player.isUnderWater()) {
            return;
        }

        // Prevent active swim/sprint states while bleeding out
        player.setSwimming(false);
        player.setSprinting(false);

        Level level = player.level();
        double surfaceY = findWaterSurfaceY(level, player.blockPosition(), player.getY());
        // Target floating height: torso resting gently near the water surface with head clear to breathe
        double targetY = surfaceY - 0.35;
        Vec3 vel = player.getDeltaMovement();

        double newVy;
        if (player.getY() < targetY - 0.12) {
            // Smooth upward buoyancy toward the surface
            double diff = targetY - player.getY();
            double lift = Math.min(0.11, 0.045 + diff * 0.035);
            newVy = Math.max(vel.y * 0.5 + lift, 0.05);
        } else if (player.getY() > targetY + 0.10) {
            // Gentle settle back onto the surface
            newVy = Math.max(-0.02, vel.y * 0.6);
        } else {
            // Passive surface bob — block diving downward
            newVy = Math.max(0.0, vel.y * 0.35);
        }

        // Dampen active horizontal swim propulsion so downed players drift rather than swim
        double newVx = vel.x * 0.68;
        double newVz = vel.z * 0.68;
        player.setDeltaMovement(newVx, newVy, newVz);
        player.fallDistance = 0.0f;

        // Keep downed players from drowning once near or rising toward the surface
        if (player.getY() >= targetY - 0.9 && player.getAirSupply() < player.getMaxAirSupply()) {
            player.setAirSupply(Math.min(player.getMaxAirSupply(), player.getAirSupply() + 4));
        }
    }

    private static double findWaterSurfaceY(Level level, BlockPos startPos, double fallbackY) {
        BlockPos.MutableBlockPos cursor = startPos.mutable();
        double topY = fallbackY;
        boolean foundWater = false;
        for (int i = 0; i < 64; i++) {
            FluidState fs = level.getFluidState(cursor);
            if (fs.is(FluidTags.WATER)) {
                foundWater = true;
                topY = cursor.getY() + fs.getHeight(level, cursor);
                cursor.move(0, 1, 0);
            } else if (foundWater) {
                break;
            } else {
                // Player feet might be slightly above fluid block; check one below once
                if (i == 0) {
                    BlockPos below = startPos.below();
                    FluidState bfs = level.getFluidState(below);
                    if (bfs.is(FluidTags.WATER)) {
                        return below.getY() + bfs.getHeight(level, below);
                    }
                }
                break;
            }
        }
        return topY;
    }

    public static boolean isPlayerBleeding(Player player) {
        if (player == null || !ModList.get().isLoaded("playerrevive")) return false;
        if (!reflectionChecked) {
            synchronized (PlayerReviveWaterFix.class) {
                if (!reflectionChecked) {
                    reflectionChecked = true;
                    try {
                        Class<?> srvCls = Class.forName("team.creative.playerrevive.server.PlayerReviveServer");
                        Class<?> bleedingIface = Class.forName("team.creative.playerrevive.api.IBleeding");
                        getBleedingMethod = srvCls.getMethod("getBleeding", Player.class);
                        isBleedingMethod = bleedingIface.getMethod("isBleeding");
                        reflectionReady = true;
                    } catch (Throwable t) {
                        SynotaCore.LOGGER.warn("[Synota] PlayerRevive water buoyancy reflection unavailable: {}", t.toString());
                    }
                }
            }
        }
        if (!reflectionReady) return false;
        try {
            Object bleeding = getBleedingMethod.invoke(null, player);
            return bleeding != null && Boolean.TRUE.equals(isBleedingMethod.invoke(bleeding));
        } catch (Throwable ignored) {
            return false;
        }
    }
}
