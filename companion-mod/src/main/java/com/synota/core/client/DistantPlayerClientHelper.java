package com.synota.core.client;

import com.synota.core.config.SynotaConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.lang.reflect.Method;

/**
 * Pure client-side helpers and projective proxy geometry math for rendering distant {@link RemotePlayer}s
 * (and their mounts) cleanly at 1,200+ blocks away without clipping against {@code zFar}, breaking
 * Iris/Photon/Solas shader {@code far} uniforms, or casting bogus local shadows during Iris shadow passes.
 */
public final class DistantPlayerClientHelper {
    private static volatile boolean irisChecked = false;
    private static Method irisAreShadowsRendering = null;

    private DistantPlayerClientHelper() {}

    /**
     * Returns configured max distant player render distance in blocks (0 = disabled).
     */
    public static int getClientRenderDistance() {
        try {
            return SynotaConfig.CLIENT.distantPlayerRenderDistance.get();
        } catch (IllegalStateException ignored) {
            return 2048;
        }
    }

    /**
     * True if {@code entity} is a {@link RemotePlayer} or a vehicle currently carrying a {@link RemotePlayer}.
     */
    public static boolean isDistantPlayerOrMount(@Nullable Entity entity) {
        if (entity == null) return false;
        if (entity instanceof RemotePlayer) return true;
        if (!entity.isVehicle()) return false;
        for (Entity passenger : entity.getIndirectPassengers()) {
            if (passenger instanceof RemotePlayer) {
                return true;
            }
        }
        return false;
    }

    /**
     * True if any {@link RemotePlayer} (or its vehicle) currently occupies {@code blockPos} in an unloaded section.
     * Used to bypass {@code LevelRenderer.isSectionCompiled} strictly for distant players.
     */
    public static boolean isDistantPlayerAt(@Nullable ClientLevel level, BlockPos blockPos) {
        if (level == null || getClientRenderDistance() <= 0) return false;
        for (AbstractClientPlayer p : level.players()) {
            if (!(p instanceof RemotePlayer)) continue;
            if (p.blockPosition().equals(blockPos)) {
                return true;
            }
            Entity rootVehicle = p.getRootVehicle();
            if (rootVehicle != p && rootVehicle.blockPosition().equals(blockPos)) {
                return true;
            }
        }
        return false;
    }

    /**
     * True if {@code entity} stands in a chunk that is not currently loaded on the client.
     */
    public static boolean isInUnloadedChunk(Entity entity) {
        if (entity == null || entity.level() == null) return false;
        BlockPos pos = entity.blockPosition();
        return !entity.level().hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }

    /**
     * Safe proxy distance strictly inside OpenGL's far clip plane ({@code depthFar}) and strictly outside
     * vanilla loaded render chunks so nearby walls/hills naturally occlude distant players via the depth buffer.
     */
    public static double computeProxyDistance(double depthFar) {
        double safeFar = Math.max(256.0, depthFar);
        return Math.min(safeFar * 0.85, Math.max(192.0, safeFar - 48.0));
    }

    /**
     * Uniform projective scale factor {@code s = proxyDist / actualDist} when {@code actualDist > proxyDist},
     * or {@code 1.0} when the entity already lies cleanly within {@code proxyDist}.
     *
     * <p>Scaling a 3D entity's camera-relative translation AND model vertices uniformly by {@code s} produces
     * sub-pixel identical screen projection at any FOV (including Spyglass / CinematicZoom) while preventing
     * {@code zFar} clipping and keeping {@code PoseStack} surface normals unit-length.
     */
    public static double computeProxyScale(double actualDist, double depthFar) {
        if (actualDist <= 0.0 || !Double.isFinite(actualDist)) return 1.0;
        double proxyDist = computeProxyDistance(depthFar);
        if (actualDist <= proxyDist) {
            return 1.0;
        }
        return proxyDist / actualDist;
    }

    /**
     * Scales an entity's world-space culling {@link AABB} inward along camera rays by {@code scale}
     * so vanilla {@code Frustum.isVisible} tests the exact screen-space cone without failing on {@code zFar}.
     */
    public static AABB scaleAabbTowardCamera(AABB aabb, double camX, double camY, double camZ, double scale) {
        if (scale >= 0.999999) {
            return aabb;
        }
        return new AABB(
                camX + (aabb.minX - camX) * scale,
                camY + (aabb.minY - camY) * scale,
                camZ + (aabb.minZ - camZ) * scale,
                camX + (aabb.maxX - camX) * scale,
                camY + (aabb.maxY - camY) * scale,
                camZ + (aabb.maxZ - camZ) * scale
        );
    }

    public static double currentDepthFar() {
        Minecraft mc = Minecraft.getInstance();
        return mc.gameRenderer != null ? mc.gameRenderer.getDepthFar() : 768.0;
    }

    /**
     * Returns true when Iris is currently executing its shadow-map pass so distant unloaded-chunk
     * proxy players never cast stray shadows into the local shadow frustum.
     */
    public static boolean isIrisShadowPass() {
        if (!irisChecked) {
            synchronized (DistantPlayerClientHelper.class) {
                if (!irisChecked) {
                    try {
                        Class<?> cls = Class.forName("net.irisshaders.iris.shadows.ShadowRenderingState");
                        irisAreShadowsRendering = cls.getMethod("areShadowsCurrentlyBeingRendered");
                    } catch (Throwable ignored) {
                        irisAreShadowsRendering = null;
                    }
                    irisChecked = true;
                }
            }
        }
        if (irisAreShadowsRendering == null) return false;
        try {
            return Boolean.TRUE.equals(irisAreShadowsRendering.invoke(null));
        } catch (Throwable ignored) {
            return false;
        }
    }
}
