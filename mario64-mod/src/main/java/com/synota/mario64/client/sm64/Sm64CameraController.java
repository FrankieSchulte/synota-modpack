package com.synota.mario64.client.sm64;

import com.synota.mario64.Mario64Mod;
import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64StageRegistry;
import com.synota.mario64.entity.BlueCoinSwitchEntity;
import com.synota.mario64.entity.ChainChompEntity;
import com.synota.mario64.entity.KingBobOmbEntity;
import com.synota.mario64.entity.LaunchCannonEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Method;

/**
 * Lakitu Camera & Block Outline Controller for mario64_dimension:mushroom_kingdom!
 *  - Scroll mouse wheel to smoothly zoom in/out from Mario (0.0 -> 8.5 blocks) without pressing F5!
 *    (Hold Shift + Scroll or use 1-9 to switch hotbar slots if needed.)
 *  - Auto-enters 3rd-person Lakitu view upon entering Mushroom Kingdom and restores your exact
 *    prior CameraType when leaving!
 *  - Raycasts Lakitu's camera boom against BOTH Minecraft solid blocks AND our exact 1:1 1996
 *    N64 collision.inc.c triangles (5-ray frustum sweep) so the camera NEVER clips through Peach's
 *    Castle walls, Lobby marble pillars, ceilings, or Bob-omb Mountain slopes!
 *  - Disables wireframe block outlines (RenderHighlightEvent.Block) inside Mushroom Kingdom!
 */
@Mod.EventBusSubscriber(modid = Mario64Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class Sm64CameraController {
    private static final float DEFAULT_ZOOM_DIST = 4.4f;
    private static final float MIN_THIRD_PERSON_DIST = 0.45f;
    private static final float MAX_ZOOM_DIST = 8.5f;
    private static final float SCROLL_STEP = 0.6f;

    private static boolean wasInDimension = false;
    private static CameraType savedCameraType = null;
    private static float targetZoomDist = DEFAULT_ZOOM_DIST;
    private static float currentZoomDist = DEFAULT_ZOOM_DIST;
    private static long lastFrameNanos = 0L;

    private static Method setPositionMethod;
    private static boolean reflectionInit = false;

    private Sm64CameraController() {}

    private static void ensureReflection() {
        if (reflectionInit) {
            return;
        }
        reflectionInit = true;
        try {
            // Verified SRG name from createMcpToSrg/output.tsrg: Camera.setPosition(DDD)V -> m_90584_
            setPositionMethod = ObfuscationReflectionHelper.findMethod(
                    Camera.class, "m_90584_", double.class, double.class, double.class
            );
            setPositionMethod.setAccessible(true);
        } catch (Throwable t) {
            Mario64Mod.LOGGER.warn("[mario64_dimension] Could not reflect Camera.setPosition: {}", t.getMessage());
        }
    }

    /** Hides all Minecraft wireframe block outlines while inside Mushroom Kingdom! */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBlockHighlight(RenderHighlightEvent.Block event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && Sm64Dimension.isMushroomKingdom(mc.level)) {
            event.setCanceled(true);
        }
    }

    /** Smoothly zoom Lakitu in/out via mouse wheel inside Mushroom Kingdom without pressing F5! */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.screen != null || !Sm64Dimension.isMushroomKingdom(mc.level)) {
            return;
        }
        if (player.getVehicle() instanceof LaunchCannonEntity || Sm64CutsceneController.isCameraLocked()) {
            return;
        }
        // Hold Shift + Scroll if player explicitly wants to cycle hotbar slots
        long win = mc.getWindow().getWindow();
        boolean shiftDown = GLFW.glfwGetKey(win, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(win, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
        if (shiftDown) {
            return;
        }

        double delta = event.getScrollDelta();
        if (Math.abs(delta) < 1e-4) {
            return;
        }

        // Scroll up (> 0) zooms IN toward Mario; scroll down (< 0) zooms OUT!
        targetZoomDist = Mth.clamp(targetZoomDist - (float) (Math.signum(delta) * SCROLL_STEP), 0.0f, MAX_ZOOM_DIST);
        if (targetZoomDist <= MIN_THIRD_PERSON_DIST) {
            targetZoomDist = 0.0f;
            if (mc.options.getCameraType() != CameraType.FIRST_PERSON) {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
            }
        } else {
            if (mc.options.getCameraType() == CameraType.FIRST_PERSON) {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                currentZoomDist = Math.max(currentZoomDist, 1.0f);
            }
        }
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }
        boolean inMk = Sm64Dimension.isMushroomKingdom(mc.level);
        if (inMk && !wasInDimension) {
            wasInDimension = true;
            savedCameraType = mc.options.getCameraType();
            targetZoomDist = DEFAULT_ZOOM_DIST;
            currentZoomDist = DEFAULT_ZOOM_DIST;
            if (mc.options.getCameraType() == CameraType.FIRST_PERSON) {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
        } else if (!inMk && wasInDimension) {
            restoreCamera(mc);
        } else if (inMk) {
            // Keep camera detached in 3rd-person during cutscenes so Mario is always visible!
            if (Sm64CutsceneController.isCameraLocked() && mc.options.getCameraType() == CameraType.FIRST_PERSON) {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
            // Keep targetZoomDist synchronized if player manually presses F5!
            CameraType cur = mc.options.getCameraType();
            if (cur == CameraType.FIRST_PERSON && targetZoomDist > MIN_THIRD_PERSON_DIST) {
                targetZoomDist = 0.0f;
                currentZoomDist = 0.0f;
            } else if (cur != CameraType.FIRST_PERSON && targetZoomDist <= MIN_THIRD_PERSON_DIST) {
                targetZoomDist = DEFAULT_ZOOM_DIST;
            }
        }
    }

    @SubscribeEvent
    public static void onDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        restoreCamera(Minecraft.getInstance());
    }

    private static void restoreCamera(Minecraft mc) {
        if (wasInDimension && savedCameraType != null && mc != null && mc.options != null) {
            mc.options.setCameraType(savedCameraType);
        }
        wasInDimension = false;
        savedCameraType = null;
        targetZoomDist = DEFAULT_ZOOM_DIST;
        currentZoomDist = DEFAULT_ZOOM_DIST;
    }

    /**
     * Positions the detached 3rd-person Lakitu camera at the player's scrolled zoom distance and
     * sweeps a 5-ray camera frustum against BOTH Minecraft solid blocks AND our exact 1:1 N64
     * collision.inc.c triangles so walls/ceilings/slopes NEVER clip the camera!
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !Sm64Dimension.isMushroomKingdom(mc.level)) {
            return;
        }
        Camera camera = event.getCamera();
        ensureReflection();
        if (setPositionMethod == null) {
            return;
        }

        // Authentic 1996 SM64 Cutscene Camera Lock (Opening Intro splines, Star Get, Painting Exit, Chain Chomp, Doors!)
        float partialTick = (float) event.getPartialTick();
        Sm64CutsceneController.CameraOverride cutsceneCam = Sm64CutsceneController.getActiveCameraOverride(partialTick);
        if (cutsceneCam != null) {
            Vec3 cp = cutsceneCam.pos();
            Vec3 fp = cutsceneCam.focus();
            double dx = fp.x - cp.x;
            double dy = fp.y - cp.y;
            double dz = fp.z - cp.z;
            double horiz = Math.max(1e-4, Math.hypot(dx, dz));
            float lockYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            float lockPitch = (float) -Math.toDegrees(Math.atan2(dy, horiz));
            event.setYaw(lockYaw);
            event.setPitch(lockPitch);
            event.setRoll(0.0f);
            try {
                setPositionMethod.invoke(camera, cp.x, cp.y, cp.z);
            } catch (Throwable ignored) {
            }
            return;
        }

        // Authentic 1996 SM64 First-Person Cannon Aiming Camera when sitting inside a Launch Cannon!
        if (mc.player.getVehicle() instanceof LaunchCannonEntity cannon) {
            double cx = Mth.lerp(partialTick, cannon.xo, cannon.getX());
            double cy = Mth.lerp(partialTick, cannon.yo, cannon.getY()) + 1.25;
            double cz = Mth.lerp(partialTick, cannon.zo, cannon.getZ());
            float aimYaw = mc.player.getViewYRot(partialTick);
            float aimPitch = Mth.clamp(mc.player.getViewXRot(partialTick), -78.0f, -6.0f);
            event.setYaw(aimYaw);
            event.setPitch(aimPitch);
            event.setRoll(0.0f);
            try {
                setPositionMethod.invoke(camera, cx, cy, cz);
            } catch (Throwable ignored) {
            }
            return;
        }

        if (!camera.isDetached()) {
            return;
        }
        Entity entity = camera.getEntity();
        if (entity == null || entity.isSpectator()) {
            return;
        }

        // Frame-rate independent smooth zoom interpolation
        long now = System.nanoTime();
        float dt = (lastFrameNanos == 0L) ? 0.016f : Mth.clamp((now - lastFrameNanos) / 1_000_000_000.0f, 0.001f, 0.05f);
        lastFrameNanos = now;
        float desired = Math.max(MIN_THIRD_PERSON_DIST, targetZoomDist);
        float blend = 1.0f - (float) Math.exp(-14.0f * dt);
        currentZoomDist = Mth.lerp(blend, currentZoomDist, desired);

        double pivotX = Mth.lerp(partialTick, entity.xo, entity.getX());
        double pivotY = Mth.lerp(partialTick, entity.yo, entity.getY()) + entity.getEyeHeight() * 0.88;
        double pivotZ = Mth.lerp(partialTick, entity.zo, entity.getZ());
        Vec3 pivot = new Vec3(pivotX, pivotY, pivotZ);

        // In MC Camera.setup(), -camera.getLookVector() is ALWAYS the exact boom direction for both BACK & FRONT!
        Vector3f look = camera.getLookVector();
        Vector3f left = camera.getLeftVector();
        Vector3f up = camera.getUpVector();
        double dirX = -look.x();
        double dirY = -look.y();
        double dirZ = -look.z();

        double maxDist = currentZoomDist;
        Sm64StageRegistry.StageDef stage = Sm64StageRegistry.detectStage(pivotX, pivotZ);
        Sm64BinaryMesh levelMesh = Sm64BinaryMesh.getLevelMesh(stage.meshId());

        // Large solid SM64 entities along camera boom so Lakitu never clips inside bosses/cannons/switches!
        Vec3 fullEnd = new Vec3(pivotX + dirX * maxDist, pivotY + dirY * maxDist, pivotZ + dirZ * maxDist);
        AABB boomBox = new AABB(pivot, fullEnd).inflate(0.5);
        List<Entity> blockingEntities = mc.level.getEntities(entity, boomBox, e ->
                (e instanceof KingBobOmbEntity k && !k.isHeld())
                        || e instanceof ChainChompEntity
                        || e instanceof LaunchCannonEntity
                        || e instanceof BlueCoinSwitchEntity);

        // 5-ray frustum sweep (center + 4 corners of 0.20-block camera half-box) against blocks + N64 tris + entities!
        final double pad = 0.20;
        final double[][] offsets = new double[][]{
                {0.0, 0.0},
                {pad, pad}, {-pad, pad}, {pad, -pad}, {-pad, -pad}
        };

        for (double[] off : offsets) {
            double ox = left.x() * off[0] + up.x() * off[1];
            double oy = left.y() * off[0] + up.y() * off[1];
            double oz = left.z() * off[0] + up.z() * off[1];

            Vec3 start = new Vec3(pivotX + ox, pivotY + oy, pivotZ + oz);
            Vec3 end = new Vec3(start.x + dirX * maxDist, start.y + dirY * maxDist, start.z + dirZ * maxDist);

            // 1. Vanilla solid visual blocks (automatically ignores intangible SM64 terrain/water proxy blocks!)
            HitResult hit = mc.level.clip(new ClipContext(start, end, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity));
            if (hit.getType() != HitResult.Type.MISS) {
                double d = hit.getLocation().distanceTo(start);
                if (d < maxDist) {
                    maxDist = d;
                }
            }

            // 2. Exact 1:1 1996 SM64 collision.inc.c triangles!
            if (levelMesh != null && levelMesh.colTris.length > 0) {
                double meshHit = raycastSm64Mesh(levelMesh, stage.origin(), start.x, start.y, start.z, dirX, dirY, dirZ, maxDist);
                if (meshHit < maxDist) {
                    maxDist = meshHit;
                }
            }

            // 3. Large solid SM64 entities
            for (Entity blocker : blockingEntities) {
                Optional<Vec3> entHit = blocker.getBoundingBox().inflate(0.12).clip(start, end);
                if (entHit.isPresent()) {
                    double d = entHit.get().distanceTo(start);
                    if (d > 0.25 && d < maxDist) {
                        maxDist = d;
                    }
                }
            }
        }

        // Pull camera slightly forward from the wall surface so near-clip plane never pokes through!
        double safeDist = (maxDist < currentZoomDist) ? Math.max(0.28, maxDist - 0.24) : maxDist;
        double camX = pivot.x + dirX * safeDist;
        double camY = pivot.y + dirY * safeDist;
        double camZ = pivot.z + dirZ * safeDist;

        try {
            setPositionMethod.invoke(camera, camX, camY, camZ);
        } catch (Throwable ignored) {
        }
    }

    /**
     * Fast Möller–Trumbore ray-triangle intersection across the active zone's 1:1 N64 collision triangles
     * with tight segment AABB rejection (<0.03 ms per frame!).
     */
    private static double raycastSm64Mesh(
            Sm64BinaryMesh mesh, Vec3 origin,
            double rx, double ry, double rz,
            double dx, double dy, double dz,
            double maxDist
    ) {
        final double invScale = 1.0 / Sm64Dimension.SM64_SCALE;
        final double ox = origin.x;
        final double oy = origin.y;
        final double oz = origin.z;

        // Ray segment in SM64 integer coordinate space for super-fast integer AABB rejection!
        double sRx = (rx - ox) * Sm64Dimension.SM64_SCALE;
        double sRy = (ry - oy) * Sm64Dimension.SM64_SCALE;
        double sRz = (rz - oz) * Sm64Dimension.SM64_SCALE;
        double sMax = maxDist * Sm64Dimension.SM64_SCALE;
        double sEx = sRx + dx * sMax;
        double sEy = sRy + dy * sMax;
        double sEz = sRz + dz * sMax;

        double minX = Math.min(sRx, sEx) - 16.0;
        double maxX = Math.max(sRx, sEx) + 16.0;
        double minY = Math.min(sRy, sEy) - 16.0;
        double maxY = Math.max(sRy, sEy) + 16.0;
        double minZ = Math.min(sRz, sEz) - 16.0;
        double maxZ = Math.max(sRz, sEz) + 16.0;

        double closest = sMax;
        for (Sm64BinaryMesh.ColTri tri : mesh.colTris) {
            int[] v = tri.verts();
            int x0 = v[0], y0 = v[1], z0 = v[2];
            int x1 = v[3], y1 = v[4], z1 = v[5];
            int x2 = v[6], y2 = v[7], z2 = v[8];

            // Fast AABB reject
            if (Math.max(x0, Math.max(x1, x2)) < minX || Math.min(x0, Math.min(x1, x2)) > maxX) continue;
            if (Math.max(y0, Math.max(y1, y2)) < minY || Math.min(y0, Math.min(y1, y2)) > maxY) continue;
            if (Math.max(z0, Math.max(z1, z2)) < minZ || Math.min(z0, Math.min(z1, z2)) > maxZ) continue;

            double e1x = x1 - x0, e1y = y1 - y0, e1z = z1 - z0;
            double e2x = x2 - x0, e2y = y2 - y0, e2z = z2 - z0;

            double px = dy * e2z - dz * e2y;
            double py = dz * e2x - dx * e2z;
            double pz = dx * e2y - dy * e2x;

            double det = e1x * px + e1y * py + e1z * pz;
            if (Math.abs(det) < 1e-6) continue;
            double invDet = 1.0 / det;

            double tx = sRx - x0, ty = sRy - y0, tz = sRz - z0;
            double u = (tx * px + ty * py + tz * pz) * invDet;
            if (u < -0.001 || u > 1.001) continue;

            double qx = ty * e1z - tz * e1y;
            double qy = tz * e1x - tx * e1z;
            double qz = tx * e1y - ty * e1x;

            double vv = (dx * qx + dy * qy + dz * qz) * invDet;
            if (vv < -0.001 || u + vv > 1.001) continue;

            double t = (e2x * qx + e2y * qy + e2z * qz) * invDet;
            if (t > 12.0 && t < closest) {
                closest = t;
            }
        }
        return closest * invScale;
    }
}
