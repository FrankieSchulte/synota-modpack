package com.synota.mario64.client.sm64;

import com.synota.mario64.Mario64Mod;
import com.synota.mario64.compat.Retro64Bridge;
import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.entity.CheckerboardPlatformEntity;
import com.synota.mario64.entity.SeesawPlatformEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Client-side dynamic N64 collision manager wrapping Retro64's libsm64 moving surface objects
 * (sm64_surface_object_create / sm64_surface_object_move / sm64_surface_object_delete).
 *
 * Powers real-time moving, tilting, sinking, and opening N64 collision for:
 *  - Course 1 Checkerboard Elevators (checkerboard_platform.sm64actor)
 *  - Course 1 Tilting Seesaw Platform (seesaw_platform.sm64actor)
 *  - Chain Chomp Ground-Poundable Wooden Post (poundable_pole.sm64actor)
 *  - Chain Chomp Iron Cage Gate (chain_chomp_gate.sm64actor)
 *  - All 1996 Peach's Castle Doors & Star Doors!
 */
@Mod.EventBusSubscriber(modid = Mario64Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class Sm64DynamicCollision {
    private static final class Entry {
        int handle = -1;
        Object surfArrRef;
        Object surfObjRef;
        long lastTouchTick;
        final String key;

        Entry(String key) {
            this.key = key;
        }
    }

    private static final Map<String, Entry> ACTIVE = new HashMap<>();
    private static long tickCounter = 0L;

    private Sm64DynamicCollision() {}

    /**
     * Creates or updates a live moving N64 collision surface object from a compiled .sm64actor's
     * embedded collision.inc.c triangles!
     *
     * @param key       unique stable ID (e.g. "entity_" + entity.getId())
     * @param actorId   actor mesh id (e.g. "checkerboard_platform", "seesaw_platform", "poundable_pole", "chain_chomp_gate")
     * @param worldPos  world position in Minecraft blocks
     * @param rotXDeg   Euler pitch in degrees
     * @param rotYDeg   Euler yaw in degrees
     * @param rotZDeg   Euler roll in degrees
     * @param scaleX    X scale factor applied to collision vertices
     * @param scaleY    Y scale factor applied to collision vertices
     * @param scaleZ    Z scale factor applied to collision vertices
     */
    public static void updateActorCollision(
            String key,
            String actorId,
            Vec3 worldPos,
            float rotXDeg, float rotYDeg, float rotZDeg,
            float scaleX, float scaleY, float scaleZ
    ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator() || mc.player.getAbilities().flying
                || !Retro64Bridge.isRetro64MarioActive() || !Retro64Bridge.isDynamicCollisionReady()) {
            return;
        }
        Entry entry = ACTIVE.get(key);
        if (entry == null) {
            Sm64BinaryMesh mesh = Sm64BinaryMesh.getActorMesh(actorId);
            if (mesh == null || mesh.colTris.length == 0) {
                return;
            }
            List<Sm64BinaryMesh.ColTri> scaled = new ArrayList<>(mesh.colTris.length);
            boolean thickenSeesaw = "seesaw_platform".equals(actorId);
            for (Sm64BinaryMesh.ColTri ct : mesh.colTris) {
                int[] v = ct.verts();
                int[] sv = new int[9];
                for (int i = 0; i < 9; i += 3) {
                    int vy = v[i + 1];
                    // Thicken seesaw underside downward so Mario NEVER tunnels through the thin 51-unit deck!
                    if (thickenSeesaw && vy <= 2) {
                        vy = -120;
                    }
                    sv[i] = Math.round(v[i] * scaleX);
                    sv[i + 1] = Math.round(vy * scaleY);
                    sv[i + 2] = Math.round(v[i + 2] * scaleZ);
                }
                scaled.add(new Sm64BinaryMesh.ColTri(ct.type(), ct.terrain(), sv));
            }
            entry = createInternal(key, scaled, worldPos, rotXDeg, rotYDeg, rotZDeg);
            if (entry != null) {
                ACTIVE.put(key, entry);
            }
        } else {
            moveInternal(entry, worldPos, rotXDeg, rotYDeg, rotZDeg);
        }
        if (entry != null) {
            entry.lastTouchTick = tickCounter;
        }
    }

    /**
     * Creates or updates a live moving N64 collision box (used for closed 1996 Doors & Star Doors!).
     * Bounds are specified in local Minecraft blocks relative to the door pivot.
     */
    public static void updateBoxCollision(
            String key,
            Vec3 worldPos,
            float rotYDeg,
            float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ
    ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator() || mc.player.getAbilities().flying
                || !Retro64Bridge.isRetro64MarioActive() || !Retro64Bridge.isDynamicCollisionReady()) {
            return;
        }
        Entry entry = ACTIVE.get(key);
        if (entry == null) {
            int x0 = Math.round(minX * (float) Sm64Dimension.SM64_SCALE);
            int y0 = Math.round(minY * (float) Sm64Dimension.SM64_SCALE);
            int z0 = Math.round(minZ * (float) Sm64Dimension.SM64_SCALE);
            int x1 = Math.round(maxX * (float) Sm64Dimension.SM64_SCALE);
            int y1 = Math.round(maxY * (float) Sm64Dimension.SM64_SCALE);
            int z1 = Math.round(maxZ * (float) Sm64Dimension.SM64_SCALE);
            List<Sm64BinaryMesh.ColTri> tris = buildBoxTris(x0, y0, z0, x1, y1, z1);
            entry = createInternal(key, tris, worldPos, 0.0f, rotYDeg, 0.0f);
            if (entry != null) {
                ACTIVE.put(key, entry);
            }
        } else {
            moveInternal(entry, worldPos, 0.0f, rotYDeg, 0.0f);
        }
        if (entry != null) {
            entry.lastTouchTick = tickCounter;
        }
    }

    /**
     * Updates every nearby moving platform & seesaw inside libsm64 at exact sub-frame partialTick
     * immediately BEFORE Retro64 runs mCharTick() — eliminating all standing jitter & deck fall-through!
     */
    public static void syncMovingPlatformsForFrame(Level level, Player player, float partialTick) {
        if (level == null || player == null || player.isSpectator() || player.getAbilities().flying
                || !Retro64Bridge.isRetro64MarioActive() || !Retro64Bridge.isDynamicCollisionReady()) {
            return;
        }
        AABB box = player.getBoundingBox().inflate(28.0, 20.0, 28.0);
        for (CheckerboardPlatformEntity plat : level.getEntitiesOfClass(CheckerboardPlatformEntity.class, box)) {
            Vec3 pos = plat.computeWorldPos(partialTick);
            float pitch = plat.computePitchDeg(partialTick);
            updateActorCollision("checker_" + plat.getId(), "checkerboard_platform", pos, pitch, 0.0f, 0.0f, 0.7f, 1.5f, 0.7f);
        }
        for (SeesawPlatformEntity seesaw : level.getEntitiesOfClass(SeesawPlatformEntity.class, box)) {
            float pitch = seesaw.getSmoothedPitchDeg(partialTick);
            float yaw = seesaw.getPlatformYawDeg();
            updateActorCollision("seesaw_" + seesaw.getId(), "seesaw_platform", seesaw.position(), pitch, yaw, 0.0f, 1.0f, 1.0f, 1.0f);
        }
    }

    public static void removeCollision(String key) {
        Entry entry = ACTIVE.remove(key);
        if (entry != null && entry.handle >= 0) {
            Retro64Bridge.deleteDynamicSurfaceObject(entry.handle);
            entry.handle = -1;
            entry.surfArrRef = null;
            entry.surfObjRef = null;
        }
    }

    public static void clearAll() {
        for (Entry e : ACTIVE.values()) {
            if (e.handle >= 0) {
                Retro64Bridge.deleteDynamicSurfaceObject(e.handle);
            }
        }
        ACTIVE.clear();
    }

    private static Entry createInternal(
            String key,
            List<Sm64BinaryMesh.ColTri> tris,
            Vec3 worldPos,
            float rx, float ry, float rz
    ) {
        Retro64Bridge.DynamicSurfaceHandle h = Retro64Bridge.createDynamicSurfaceObject(tris, worldPos, rx, ry, rz);
        if (h == null || h.handle() < 0) {
            return null;
        }
        Entry e = new Entry(key);
        e.handle = h.handle();
        e.surfArrRef = h.surfArrRef();
        e.surfObjRef = h.surfObjRef();
        e.lastTouchTick = tickCounter;
        return e;
    }

    private static void moveInternal(Entry entry, Vec3 worldPos, float rx, float ry, float rz) {
        if (entry.handle < 0) {
            return;
        }
        Retro64Bridge.moveDynamicSurfaceObject(entry.handle, worldPos, rx, ry, rz);
    }

    private static List<Sm64BinaryMesh.ColTri> buildBoxTris(int x0, int y0, int z0, int x1, int y1, int z1) {
        List<Sm64BinaryMesh.ColTri> out = new ArrayList<>(12);
        // Front (+Z)
        addQuad(out, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        // Back (-Z)
        addQuad(out, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
        // Left (-X)
        addQuad(out, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        // Right (+X)
        addQuad(out, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
        // Top (+Y)
        addQuad(out, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
        return out;
    }

    private static void addQuad(List<Sm64BinaryMesh.ColTri> out,
                                int ax, int ay, int az,
                                int bx, int by, int bz,
                                int cx, int cy, int cz,
                                int dx, int dy, int dz) {
        out.add(new Sm64BinaryMesh.ColTri((short) 0, (short) 0, new int[]{ax, ay, az, bx, by, bz, cx, cy, cz}));
        out.add(new Sm64BinaryMesh.ColTri((short) 0, (short) 0, new int[]{ax, ay, az, cx, cy, cz, dx, dy, dz}));
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator() || mc.player.getAbilities().flying || !Retro64Bridge.isRetro64MarioActive()) {
            if (!ACTIVE.isEmpty()) {
                clearAll();
            }
            return;
        }
        tickCounter++;
        // Automatically garbage-collect stale collision surfaces whose entities despawned or unloaded (> 12 ticks unseen)
        if (tickCounter % 10 == 0 && !ACTIVE.isEmpty()) {
            Iterator<Map.Entry<String, Entry>> it = ACTIVE.entrySet().iterator();
            while (it.hasNext()) {
                Entry e = it.next().getValue();
                if (tickCounter - e.lastTouchTick > 15) {
                    if (e.handle >= 0) {
                        Retro64Bridge.deleteDynamicSurfaceObject(e.handle);
                    }
                    it.remove();
                }
            }
        }
    }

    @SubscribeEvent
    public static void onDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        clearAll();
    }
}
