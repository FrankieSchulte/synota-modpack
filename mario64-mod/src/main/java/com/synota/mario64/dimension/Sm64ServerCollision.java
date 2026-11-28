package com.synota.mario64.dimension;

import com.synota.mario64.Mario64Mod;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.GZIPInputStream;

/**
 * Pure-Java, dedicated-server-safe exact 1996 N64 collision floor sampler!
 * Reads ONLY the collision triangles from /assets/mario64_dimension/sm64/<meshId>.sm64mesh
 * and indexes upward-facing floor triangles into a 4x4-block spatial hash grid for O(1)
 * microsecond floor Y queries so Goombas, Bob-ombs, King Bob-omb, Bob-omb Buddies & Toads
 * walk smoothly glued onto curved N64 slopes instead of snagging on 1-block proxy stairs!
 */
public final class Sm64ServerCollision {
    private static final int CELL_SIZE = 4; // 4x4 MC blocks per spatial bucket
    private static final double INV_SCALE = 1.0 / Sm64Dimension.SM64_SCALE;

    private record FloorTri(
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float minX, float maxX, float minZ, float maxZ
    ) {}

    private static final class StageGrid {
        final Map<Long, List<FloorTri>> buckets = new HashMap<>();

        void add(FloorTri t) {
            int cx0 = (int) Math.floor(t.minX / CELL_SIZE);
            int cx1 = (int) Math.floor(t.maxX / CELL_SIZE);
            int cz0 = (int) Math.floor(t.minZ / CELL_SIZE);
            int cz1 = (int) Math.floor(t.maxZ / CELL_SIZE);
            for (int cx = cx0; cx <= cx1; cx++) {
                for (int cz = cz0; cz <= cz1; cz++) {
                    long key = (((long) cx) << 32) ^ (cz & 0xFFFFFFFFL);
                    buckets.computeIfAbsent(key, k -> new ArrayList<>(4)).add(t);
                }
            }
        }

        double sampleFloorY(double lx, double ly, double lz, double maxUp, double maxDown) {
            int cx = (int) Math.floor(lx / CELL_SIZE);
            int cz = (int) Math.floor(lz / CELL_SIZE);
            long key = (((long) cx) << 32) ^ (cz & 0xFFFFFFFFL);
            List<FloorTri> tris = buckets.get(key);
            if (tris == null || tris.isEmpty()) {
                return Double.NaN;
            }
            double bestY = Double.NaN;
            double bestDiff = Double.MAX_VALUE;
            for (FloorTri t : tris) {
                if (lx < t.minX - 0.04 || lx > t.maxX + 0.04 || lz < t.minZ - 0.04 || lz > t.maxZ + 0.04) {
                    continue;
                }
                double denom = (t.z1 - t.z2) * (t.x0 - t.x2) + (t.x2 - t.x1) * (t.z0 - t.z2);
                if (Math.abs(denom) < 1e-6) {
                    continue;
                }
                double w0 = ((t.z1 - t.z2) * (lx - t.x2) + (t.x2 - t.x1) * (lz - t.z2)) / denom;
                double w1 = ((t.z2 - t.z0) * (lx - t.x2) + (t.x0 - t.x2) * (lz - t.z2)) / denom;
                double w2 = 1.0 - w0 - w1;
                if (w0 >= -0.02 && w1 >= -0.02 && w2 >= -0.02) {
                    double y = w0 * t.y0 + w1 * t.y1 + w2 * t.y2;
                    double delta = y - ly;
                    if (delta <= maxUp && delta >= -maxDown) {
                        double abs = Math.abs(delta);
                        if (abs < bestDiff) {
                            bestDiff = abs;
                            bestY = y;
                        }
                    }
                }
            }
            return bestY;
        }
    }

    private static final Map<String, StageGrid> CACHE = new ConcurrentHashMap<>();

    private Sm64ServerCollision() {}

    /**
     * Samples the exact 1996 N64 floor surface Y in Minecraft world coordinates near (wx, wy, wz),
     * or returns Double.NaN if no N64 floor triangle lies within [-maxDown, +maxUp] blocks.
     */
    public static double sampleFloorY(Sm64StageRegistry.StageDef stage, double wx, double wy, double wz, double maxUp, double maxDown) {
        if (stage == null) {
            return Double.NaN;
        }
        StageGrid grid = CACHE.computeIfAbsent(stage.meshId(), Sm64ServerCollision::loadGrid);
        if (grid == null) {
            return Double.NaN;
        }
        double lx = wx - stage.origin().x;
        double ly = wy - stage.origin().y;
        double lz = wz - stage.origin().z;
        double localFloor = grid.sampleFloorY(lx, ly, lz, maxUp, maxDown);
        return Double.isNaN(localFloor) ? Double.NaN : (stage.origin().y + localFloor);
    }

    /** Convenience helper for entity ticks inside Mushroom Kingdom! */
    public static double sampleFloorY(double wx, double wy, double wz) {
        return sampleFloorY(Sm64StageRegistry.detectStage(wx, wz), wx, wy, wz, 1.35, 2.25);
    }

    private static StageGrid loadGrid(String meshId) {
        String path = "/assets/mario64_dimension/sm64/" + meshId + ".sm64mesh";
        try (InputStream raw = Mario64Mod.class.getResourceAsStream(path)) {
            if (raw == null) {
                return null;
            }
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw)))) {
                byte m0 = in.readByte(), m1 = in.readByte(), m2 = in.readByte(), m3 = in.readByte();
                if (m0 != 'S' || m1 != 'M' || m2 != '6' || m3 != '4') {
                    return null;
                }
                int version = in.readUnsignedShort();
                if (version != 1) {
                    return null;
                }
                // 1. Skip texture table (19 bytes each)
                int texCount = in.readUnsignedShort();
                skipFully(in, (long) texCount * 19L);

                // 2. Skip visual batches cleanly (header 8 bytes + triCount * 3 * 36 bytes)
                int batchCount = in.readUnsignedShort();
                for (int b = 0; b < batchCount; b++) {
                    skipFully(in, 4L); // texIdx(2) + layer(1) + cull(1)
                    int triCount = in.readInt();
                    skipFully(in, (long) triCount * 3L * 36L);
                }

                // 3. Read collision triangles & index upward-facing walkable floors!
                int colCount = in.readInt();
                StageGrid grid = new StageGrid();
                int floorCount = 0;
                for (int c = 0; c < colCount; c++) {
                    short type = in.readShort();
                    in.readShort(); // terrain
                    int ix0 = in.readInt(), iy0 = in.readInt(), iz0 = in.readInt();
                    int ix1 = in.readInt(), iy1 = in.readInt(), iz1 = in.readInt();
                    int ix2 = in.readInt(), iy2 = in.readInt(), iz2 = in.readInt();
                    if (type == 0x000A) { // SURFACE_DEATH_PLANE
                        continue;
                    }

                    double ux = ix1 - ix0, uy = iy1 - iy0, uz = iz1 - iz0;
                    double vx = ix2 - ix0, vy = iy2 - iy0, vz = iz2 - iz0;
                    double nx = uy * vz - uz * vy;
                    double ny = uz * vx - ux * vz;
                    double nz = ux * vy - uy * vx;
                    double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
                    if (len > 1e-3 && (ny / len) > 0.30) {
                        float x0 = (float) (ix0 * INV_SCALE), y0 = (float) (iy0 * INV_SCALE), z0 = (float) (iz0 * INV_SCALE);
                        float x1 = (float) (ix1 * INV_SCALE), y1 = (float) (iy1 * INV_SCALE), z1 = (float) (iz1 * INV_SCALE);
                        float x2 = (float) (ix2 * INV_SCALE), y2 = (float) (iy2 * INV_SCALE), z2 = (float) (iz2 * INV_SCALE);
                        grid.add(new FloorTri(
                                x0, y0, z0, x1, y1, z1, x2, y2, z2,
                                Math.min(x0, Math.min(x1, x2)), Math.max(x0, Math.max(x1, x2)),
                                Math.min(z0, Math.min(z1, z2)), Math.max(z0, Math.max(z1, z2))
                        ));
                        floorCount++;
                    }
                }
                Mario64Mod.LOGGER.info("[mario64_dimension] Indexed {} server-side N64 floor triangles for {}", floorCount, meshId);
                return grid;
            }
        } catch (Exception ex) {
            Mario64Mod.LOGGER.warn("[mario64_dimension] Could not load server collision for {}: {}", meshId, ex.getMessage());
            return null;
        }
    }

    private static void skipFully(DataInputStream in, long bytes) throws java.io.IOException {
        long rem = bytes;
        while (rem > 0) {
            long skipped = in.skip(rem);
            if (skipped <= 0) {
                in.readByte();
                rem--;
            } else {
                rem -= skipped;
            }
        }
    }
}
