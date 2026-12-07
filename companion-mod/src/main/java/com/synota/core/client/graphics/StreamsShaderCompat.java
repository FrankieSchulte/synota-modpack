package com.synota.core.client.graphics;

import com.synota.core.SynotaCore;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Seamless Valve-style Flow-Map compatibility bridge enabling smooth directional river &amp; stream
 * water flow in shaders (Photon, Solas, and MakeUp UltraFast) for flat &amp; curving flowing water
 * such as Streams Reflowing.
 *
 * <p>Architecture:
 * <ol>
 *   <li><b>Corner-Averaged Flow Field</b> ({@link com.synota.core.mixin.SodiumFluidFlowFlagMixin}):
 *       During chunk meshing, averages {@code FluidState.getFlow} across the 2x2 water neighborhood
 *       at each of the 4 top-face corners (including still water blocks bordering a flowing stream),
 *       so all blocks sharing a corner receive bit-identical flow vectors.</li>
 *   <li><b>Per-Vertex Transport via {@code at_midBlock}</b> ({@link com.synota.core.mixin.IrisMidBlockFlowPackMixin}):
 *       Stores each corner's quantized {@code (flowX, flowZ)} bytes in {@code ChunkVertexExtension}'s
 *       {@code localPosX/Z} (flagged by {@link #FLOW_MIDBLOCK_SENTINEL} in {@code localPosY} and
 *       {@code renderType = 0}), which automatically survives Sodium's translucent sorting and packs
 *       directly into Iris's signed-byte {@code at_midBlock.xz} vertex attribute for hardware bilinear
 *       interpolation across every triangle.</li>
 *   <li><b>Dual-Phase Flow-Map Advection</b> ({@link com.synota.core.mixin.IrisIncludeGraphStreamFlowMixin}):
 *       Patches Photon, Solas, and MakeUp water shaders in memory to advect a world-aligned wave field
 *       along {@code -synota_flow_xz} with two half-cycle-shifted phases, spatial phase jitter, and
 *       energy-preserving contrast normalization — eliminating both world-coordinate phase jumps and
 *       block-edge still/flowing cutoffs.</li>
 * </ol>
 */
public final class StreamsShaderCompat {

    /**
     * Impossible chunk-local Y sentinel signaling {@link com.synota.core.mixin.IrisMidBlockFlowPackMixin}
     * to pack {@code (localX, 0, localZ)} directly as signed flow bytes into {@code at_midBlock}.
     */
    public static final int FLOW_MIDBLOCK_SENTINEL = Integer.MIN_VALUE + 0x5359;

    private static volatile boolean activePackPatched = false;
    private static final Set<String> loggedPatchedFiles = ConcurrentHashMap.newKeySet();

    // Cached reflection/MethodHandle bridge into Sodium DefaultFluidRenderer.vertices + Vertex.x/z + Iris ChunkVertexExtension
    private static volatile boolean vertexBridgeInitialized = false;
    private static volatile boolean vertexBridgeAvailable = false;
    private static MethodHandle mhGetVertices;
    private static MethodHandle mhGetVertexX;
    private static MethodHandle mhGetVertexZ;
    private static Class<?> chunkVertexExtClass;
    private static MethodHandle mhGetBlockEmission;
    private static MethodHandle mhGetBlockId;
    private static MethodHandle mhSetData;

    // Cached ModelQuadFacing enum constants for top-water-quad detection without compiling against internal Sodium classes
    private static volatile boolean facingConstantsInitialized = false;
    private static Object facingPosY;
    private static Object facingNegY;
    private static Object facingUnassigned;

    private StreamsShaderCompat() {}

    /**
     * Called at the start of Iris's {@code IncludeGraph} construction for a newly loaded shader pack.
     */
    public static void onShaderPackLoadStart(Path root) {
        activePackPatched = false;
        loggedPatchedFiles.clear();
    }

    /**
     * Returns {@code true} when the currently loaded Iris shader pack has Synota's directional
     * stream-flow GLSL patches applied.
     */
    public static boolean isStreamFlowTaggingEnabled() {
        return activePackPatched;
    }

    /**
     * Returns {@code true} for water top quads (flat top, flipped underwater underside, or sloped top)
     * and {@code false} for vertical waterfall sides and bottom faces.
     */
    public static boolean isTopWaterQuad(Object facing, boolean flip) {
        if (facing == null) {
            return false;
        }
        if (!facingConstantsInitialized) {
            initFacingConstants(facing);
        }
        return facing == facingPosY || facing == facingUnassigned || (facing == facingNegY && flip);
    }

    private static void initFacingConstants(Object sampleFacing) {
        try {
            Class<?> cls = sampleFacing.getClass();
            if (cls.isEnum()) {
                for (Object constant : cls.getEnumConstants()) {
                    String name = ((Enum<?>) constant).name();
                    if ("POS_Y".equals(name)) {
                        facingPosY = constant;
                    } else if ("NEG_Y".equals(name)) {
                        facingNegY = constant;
                    } else if ("UNASSIGNED".equals(name)) {
                        facingUnassigned = constant;
                    }
                }
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] Unable to resolve ModelQuadFacing constants: {}", t.getMessage());
        } finally {
            facingConstantsInitialized = true;
        }
    }

    /**
     * Samples the 3x3 horizontal water neighborhood around {@code pos} and averages each of the
     * 4 top-face corners over its 2x2 water cells.
     *
     * <p>Corner index layout: {@code (cx << 1) | cz}, where {@code cx, cz in {0, 1}}:
     * <ul>
     *   <li>{@code 0}: {@code (bx, bz)}</li>
     *   <li>{@code 1}: {@code (bx, bz + 1)}</li>
     *   <li>{@code 2}: {@code (bx + 1, bz)}</li>
     *   <li>{@code 3}: {@code (bx + 1, bz + 1)}</li>
     * </ul>
     *
     * @return {@code true} if at least one corner has non-zero flow; {@code false} for calm oceans/lakes.
     */
    public static boolean computeCornerFlow(
            BlockGetter level,
            BlockPos pos,
            Vec3 centerFlow,
            BlockPos.MutableBlockPos scratchPos,
            float[] cellFx,
            float[] cellFz,
            boolean[] cellWater,
            byte[] outCornerFx,
            byte[] outCornerFz
    ) {
        int bx = pos.getX();
        int by = pos.getY();
        int bz = pos.getZ();
        boolean anyNonZero = false;

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int idx = (dx + 1) * 3 + (dz + 1);
                if (dx == 0 && dz == 0) {
                    cellWater[idx] = true;
                    if (storeNormalizedHorizontalFlow(centerFlow, cellFx, cellFz, idx)) {
                        anyNonZero = true;
                    }
                } else {
                    scratchPos.set(bx + dx, by, bz + dz);
                    FluidState fs = level.getFluidState(scratchPos);
                    if (fs.is(FluidTags.WATER)) {
                        cellWater[idx] = true;
                        Vec3 nf = fs.getFlow(level, scratchPos);
                        if (storeNormalizedHorizontalFlow(nf, cellFx, cellFz, idx)) {
                            anyNonZero = true;
                        }
                    } else {
                        cellWater[idx] = false;
                        cellFx[idx] = 0.0f;
                        cellFz[idx] = 0.0f;
                    }
                }
            }
        }

        if (!anyNonZero) {
            return false;
        }
        return averageCornersFromGrid(cellFx, cellFz, cellWater, outCornerFx, outCornerFz);
    }

    /**
     * Pure grid-averaging helper (package-private for deterministic unit testing).
     * Grid index is {@code (gx) * 3 + (gz)} for {@code gx, gz in 0..2} (center is {@code (1, 1)}).
     */
    static boolean averageCornersFromGrid(
            float[] cellFx,
            float[] cellFz,
            boolean[] cellWater,
            byte[] outCornerFx,
            byte[] outCornerFz
    ) {
        boolean anyNonZeroByte = false;
        for (int cx = 0; cx <= 1; cx++) {
            for (int cz = 0; cz <= 1; cz++) {
                float sx = 0.0f;
                float sz = 0.0f;
                int count = 0;
                for (int ox = 0; ox <= 1; ox++) {
                    int gx = cx + ox; // cx=0 -> {0,1}, cx=1 -> {1,2}
                    for (int oz = 0; oz <= 1; oz++) {
                        int gz = cz + oz; // cz=0 -> {0,1}, cz=1 -> {1,2}
                        int cellIdx = gx * 3 + gz;
                        if (cellWater[cellIdx]) {
                            sx += cellFx[cellIdx];
                            sz += cellFz[cellIdx];
                            count++;
                        }
                    }
                }
                int cornerIdx = (cx << 1) | cz;
                if (count > 0) {
                    float ax = sx / count;
                    float az = sz / count;
                    byte qx = quantizeFlowByte(ax);
                    byte qz = quantizeFlowByte(az);
                    outCornerFx[cornerIdx] = qx;
                    outCornerFz[cornerIdx] = qz;
                    if (qx != 0 || qz != 0) {
                        anyNonZeroByte = true;
                    }
                } else {
                    outCornerFx[cornerIdx] = 0;
                    outCornerFz[cornerIdx] = 0;
                }
            }
        }
        return anyNonZeroByte;
    }

    private static boolean storeNormalizedHorizontalFlow(Vec3 flow, float[] cellFx, float[] cellFz, int idx) {
        if (flow == null) {
            cellFx[idx] = 0.0f;
            cellFz[idx] = 0.0f;
            return false;
        }
        double lenSq = flow.x * flow.x + flow.z * flow.z;
        if (lenSq > 1.0e-6) {
            double invLen = 1.0 / Math.sqrt(lenSq);
            cellFx[idx] = (float) (flow.x * invLen);
            cellFz[idx] = (float) (flow.z * invLen);
            return true;
        }
        cellFx[idx] = 0.0f;
        cellFz[idx] = 0.0f;
        return false;
    }

    static byte quantizeFlowByte(float v) {
        float clamped = Math.max(-1.0f, Math.min(1.0f, v));
        return (byte) Math.round(clamped * 127.0f);
    }

    /**
     * Writes each corner's quantized {@code (flowX, flowZ)} into the 4 vertices of Sodium's
     * {@code DefaultFluidRenderer}, matching each vertex by its local {@code (x, z)} corner position
     * so it is immune to quad flip or diagonal-triangulation vertex rotation.
     */
    public static void applyCornerFlowToVertices(
            Object fluidRenderer,
            BlockPos offset,
            byte[] cornerFx,
            byte[] cornerFz
    ) {
        if (!vertexBridgeInitialized) {
            initVertexBridge(fluidRenderer);
        }
        if (!vertexBridgeAvailable) {
            return;
        }

        try {
            Object[] vertices = (Object[]) mhGetVertices.invokeExact(fluidRenderer);
            if (vertices == null) {
                return;
            }
            float ox = (float) offset.getX();
            float oz = (float) offset.getZ();
            Class<?> extClass = chunkVertexExtClass;

            for (int i = 0; i < vertices.length; i++) {
                Object v = vertices[i];
                if (v == null || !extClass.isInstance(v)) {
                    continue;
                }
                float vx = (float) mhGetVertexX.invokeExact(v);
                float vz = (float) mhGetVertexZ.invokeExact(v);
                int cx = (vx - ox) > 0.5f ? 1 : 0;
                int cz = (vz - oz) > 0.5f ? 1 : 0;
                int idx = (cx << 1) | cz;

                byte emission = (byte) mhGetBlockEmission.invokeExact(v);
                int blockId = (int) mhGetBlockId.invokeExact(v);
                mhSetData.invokeExact(
                        v,
                        emission,
                        (byte) 0,
                        blockId,
                        (int) cornerFx[idx],
                        FLOW_MIDBLOCK_SENTINEL,
                        (int) cornerFz[idx]
                );
            }
        } catch (Throwable t) {
            vertexBridgeAvailable = false;
            SynotaCore.LOGGER.warn("[Synota] Disabling stream-flow vertex tagging after bridge error: {}", t.getMessage());
        }
    }

    private static synchronized void initVertexBridge(Object fluidRenderer) {
        if (vertexBridgeInitialized) {
            return;
        }
        try {
            MethodHandles.Lookup lookup = MethodHandles.lookup();

            Field verticesField = fluidRenderer.getClass().getDeclaredField("vertices");
            verticesField.setAccessible(true);
            mhGetVertices = lookup.unreflectGetter(verticesField)
                    .asType(MethodType.methodType(Object[].class, Object.class));

            Class<?> vertexClass = Class.forName(
                    "net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexEncoder$Vertex"
            );
            Field xField = vertexClass.getField("x");
            Field zField = vertexClass.getField("z");
            mhGetVertexX = lookup.unreflectGetter(xField)
                    .asType(MethodType.methodType(float.class, Object.class));
            mhGetVertexZ = lookup.unreflectGetter(zField)
                    .asType(MethodType.methodType(float.class, Object.class));

            Class<?> ext = Class.forName("net.irisshaders.iris.vertices.sodium.terrain.ChunkVertexExtension");
            chunkVertexExtClass = ext;

            mhGetBlockEmission = lookup.findVirtual(ext, "getBlockEmission", MethodType.methodType(byte.class))
                    .asType(MethodType.methodType(byte.class, Object.class));
            mhGetBlockId = lookup.findVirtual(ext, "getBlockId", MethodType.methodType(int.class))
                    .asType(MethodType.methodType(int.class, Object.class));
            mhSetData = lookup.findVirtual(
                            ext,
                            "iris$setData",
                            MethodType.methodType(void.class, byte.class, byte.class, int.class, int.class, int.class, int.class)
                    )
                    .asType(MethodType.methodType(void.class, Object.class, byte.class, byte.class, int.class, int.class, int.class, int.class));

            vertexBridgeAvailable = true;
        } catch (Throwable t) {
            vertexBridgeAvailable = false;
            SynotaCore.LOGGER.debug("[Synota] Iris/Sodium vertex bridge unavailable (Iris absent?): {}", t.getMessage());
        } finally {
            vertexBridgeInitialized = true;
        }
    }

    /**
     * Patches recognized Photon, Solas, or MakeUp UltraFast water GLSL files in memory.
     * Returns the exact {@code source} reference untouched if the file does not match.
     */
    public static String patchShaderSource(Path path, String source) {
        if (path == null || source == null || source.isEmpty()) {
            return source;
        }
        String normalizedPath = path.toString().replace('\\', '/').toLowerCase(Locale.ROOT);
        return patchShaderSourceByPath(normalizedPath, source);
    }

    /**
     * Pure string-path entry point (public for unit testing).
     */
    public static String patchShaderSourceByPath(String normalizedLowerPath, String source) {
        if (normalizedLowerPath == null || source == null || source.isEmpty()) {
            return source;
        }

        // --- Photon Shader (v1.4+) ---
        if (normalizedLowerPath.endsWith("/program/gbuffers_all_translucent.vsh")) {
            return applyPatch("Photon", normalizedLowerPath, source, StreamsShaderCompat::patchPhotonTranslucentVsh);
        }
        if (normalizedLowerPath.endsWith("/program/gbuffers_all_translucent.fsh")) {
            return applyPatch("Photon", normalizedLowerPath, source, StreamsShaderCompat::patchPhotonTranslucentFsh);
        }
        if (normalizedLowerPath.endsWith("/include/surface/water_normal.glsl")) {
            return applyPatch("Photon", normalizedLowerPath, source, StreamsShaderCompat::patchPhotonWaterNormal);
        }

        // --- Solas Shader (V3.9+) ---
        if (normalizedLowerPath.endsWith("/programs/gbuffers_water.glsl")) {
            return applyPatch("Solas", normalizedLowerPath, source, StreamsShaderCompat::patchSolasWaterProgram);
        }
        if (normalizedLowerPath.endsWith("/lib/water/waternormals.glsl")) {
            return applyPatch("Solas", normalizedLowerPath, source, StreamsShaderCompat::patchSolasWaterNormals);
        }

        // --- MakeUp UltraFast (9.6b+) ---
        if (normalizedLowerPath.endsWith("/common/water_blocks_vertex.glsl")) {
            return applyPatch("MakeUp", normalizedLowerPath, source, StreamsShaderCompat::patchMakeUpWaterVsh);
        }
        if (normalizedLowerPath.endsWith("/common/water_blocks_fragment.glsl")) {
            return applyPatch("MakeUp", normalizedLowerPath, source, StreamsShaderCompat::patchMakeUpWaterFsh);
        }
        if (normalizedLowerPath.endsWith("/lib/water.glsl")) {
            return applyPatch("MakeUp", normalizedLowerPath, source, StreamsShaderCompat::patchMakeUpWaterLib);
        }

        return source;
    }

    @FunctionalInterface
    private interface Patcher {
        String apply(String normalizedLfSource);
    }

    private static String applyPatch(String shaderName, String path, String original, Patcher patcher) {
        if (original.contains("synota_flow_xz") || original.contains("synota_get_flow_water_normal")) {
            activePackPatched = true;
            return original;
        }
        String lf = original.indexOf('\r') >= 0 ? original.replace("\r\n", "\n").replace('\r', '\n') : original;
        String patched = patcher.apply(lf);
        if (patched == null || patched.equals(lf)) {
            return original;
        }
        activePackPatched = true;
        if (loggedPatchedFiles.add(shaderName + ":" + path)) {
            SynotaCore.LOGGER.info("[Synota] Enabled seamless flow-map stream water for {} ({})", shaderName, path);
        }
        return patched;
    }

    // =========================================================================
    // Photon Shader v1.4 (Corner-Interpolated Dual-Phase Flow Map)
    // =========================================================================

    private static String patchPhotonTranslucentVsh(String src) {
        String outAnchor = String.join("\n",
                "#if defined PROGRAM_GBUFFERS_WATER",
                "out vec2 atlas_tile_coord;",
                "out vec3 position_tangent;",
                "flat out vec2 atlas_tile_offset;",
                "flat out vec2 atlas_tile_scale;",
                "#endif"
        );
        String outReplacement = String.join("\n",
                "#if defined PROGRAM_GBUFFERS_WATER",
                "out vec2 atlas_tile_coord;",
                "out vec3 position_tangent;",
                "flat out vec2 atlas_tile_offset;",
                "flat out vec2 atlas_tile_scale;",
                "out vec2 synota_flow_xz;",
                "#endif"
        );

        String attrAnchor = "attribute vec2 mc_midTexCoord;";
        String attrReplacement = String.join("\n",
                "attribute vec2 mc_midTexCoord;",
                "#if defined PROGRAM_GBUFFERS_WATER && defined IS_IRIS && !defined COLORWHEEL",
                "attribute vec3 at_midBlock;",
                "#endif"
        );

        String mainAnchor = String.join("\n",
                "#if defined PROGRAM_GBUFFERS_WATER",
                "    tint.a = 1.0;"
        );
        String mainReplacement = String.join("\n",
                "#if defined PROGRAM_GBUFFERS_WATER",
                "    tint.a = 1.0;",
                "#if defined IS_IRIS && !defined COLORWHEEL",
                "    synota_flow_xz = (material_mask == uint(MATERIAL_WATER) && mc_Entity.y < 0.5)",
                "        ? clamp(at_midBlock.xz * (1.0 / 127.0), vec2(-1.0), vec2(1.0))",
                "        : vec2(0.0);",
                "#else",
                "    synota_flow_xz = vec2(0.0);",
                "#endif"
        );

        if (!src.contains(outAnchor) || !src.contains(attrAnchor) || !src.contains(mainAnchor)) {
            return null;
        }
        String res = replaceOnce(src, outAnchor, outReplacement);
        res = replaceOnce(res, attrAnchor, attrReplacement);
        return replaceOnce(res, mainAnchor, mainReplacement);
    }

    private static String patchPhotonTranslucentFsh(String src) {
        String inAnchor = String.join("\n",
                "#if defined PROGRAM_GBUFFERS_WATER",
                "in vec2 atlas_tile_coord;",
                "in vec3 position_tangent;",
                "flat in vec2 atlas_tile_offset;",
                "flat in vec2 atlas_tile_scale;",
                "#endif"
        );
        String inReplacement = String.join("\n",
                "#if defined PROGRAM_GBUFFERS_WATER",
                "in vec2 atlas_tile_coord;",
                "in vec3 position_tangent;",
                "flat in vec2 atlas_tile_offset;",
                "flat in vec2 atlas_tile_scale;",
                "in vec2 synota_flow_xz;",
                "#endif"
        );

        String waterBlockAnchor = String.join("\n",
                "#ifdef WATER_WAVES",
                "        if (true) {",
                "            vec3 flat_normal = tbn[2];",
                "",
                "#ifdef LOD_MOD_ACTIVE",
                "            mat3 tbn_fixed = tbn;",
                "            if (normal.y > 0.99) {",
                "                // Top surface: Use hardcoded TBN matrix pointing upwards that",
                "                // is the same for LoD water and regular water",
                "                tbn_fixed = mat3(",
                "                    vec3(1.0, 0.0, 0.0),",
                "                    vec3(0.0, 0.0, 1.0),",
                "                    vec3(0.0, 1.0, 0.0)",
                "                );",
                "            }",
                "#else",
                "#define tbn_fixed tbn",
                "#endif",
                "",
                "            vec3 world_pos = position_scene + cameraPosition;",
                "",
                "            vec2 coord = -(world_pos * tbn_fixed).xy;",
                "",
                "            bool vertical_side = abs(flat_normal.y) < eps;",
                "            bool flowing_water = abs(flat_normal.y) < 0.99 || vertical_side;",
                "",
                "            vec2 flow_dir = vec2(0.0);",
                "            if (vertical_side) {",
                "                // Calculate downward direction in tangent space.",
                "                flow_dir = (vec3(0.0, 1.0, 0.0) * tbn_fixed).xy;",
                "            } else {",
                "                flow_dir",
                "                    = flowing_water ? normalize(flat_normal.xz) : vec2(0.0);",
                "            }",
                "",
                "#ifdef WATER_PARALLAX",
                "            vec3 direction_tangent = direction_world * tbn_fixed;",
                "            coord = get_water_parallax_coord(",
                "                direction_tangent,",
                "                coord,",
                "                flow_dir,",
                "                flowing_water",
                "            );",
                "#endif",
                "",
                "            normal_tangent = get_water_normal(",
                "                world_pos,",
                "                flat_normal,",
                "                coord,",
                "                flow_dir,",
                "                light_levels.y,",
                "                flowing_water",
                "            );",
                "            normal = tbn_fixed * normal_tangent;",
                "        }",
                "#endif"
        );

        String waterBlockReplacement = String.join("\n",
                "#ifdef WATER_WAVES",
                "        if (true) {",
                "            vec3 flat_normal = tbn[2];",
                "            bool vertical_side = abs(flat_normal.y) < eps;",
                "",
                "            // World-aligned tangent frame on all horizontal & sloped water surfaces so",
                "            // wave coordinates never jump across rotated flow UVs or chunk/LoD borders.",
                "            mat3 tbn_fixed = tbn;",
                "            if (!vertical_side) {",
                "                vec3 wt = normalize(vec3(1.0, 0.0, 0.0) - flat_normal * flat_normal.x);",
                "                vec3 wb = normalize(cross(wt, flat_normal)) * (flat_normal.y >= 0.0 ? 1.0 : -1.0);",
                "                tbn_fixed = mat3(wt, wb, flat_normal);",
                "            }",
                "",
                "            vec3 world_pos = position_scene + cameraPosition;",
                "            vec2 coord = -(world_pos * tbn_fixed).xy;",
                "            float stream_speed = !vertical_side ? length(synota_flow_xz) : 0.0;",
                "",
                "            if (stream_speed > 1e-3) {",
                "                vec2 stream_flow = (-vec3(synota_flow_xz.x, 0.0, synota_flow_xz.y) * tbn_fixed).xy;",
                "#ifdef WATER_PARALLAX",
                "                vec3 direction_tangent = direction_world * tbn_fixed;",
                "                coord = synota_get_flow_water_parallax(",
                "                    direction_tangent,",
                "                    coord,",
                "                    stream_flow,",
                "                    stream_speed",
                "                );",
                "#endif",
                "                normal_tangent = synota_get_flow_water_normal(",
                "                    world_pos,",
                "                    flat_normal,",
                "                    coord,",
                "                    stream_flow,",
                "                    stream_speed,",
                "                    light_levels.y",
                "                );",
                "            } else {",
                "                bool flowing_water = abs(flat_normal.y) < 0.99 || vertical_side;",
                "                vec2 flow_dir = vec2(0.0);",
                "                if (vertical_side) {",
                "                    flow_dir = (vec3(0.0, 1.0, 0.0) * tbn_fixed).xy;",
                "                } else {",
                "                    flow_dir = flowing_water ? normalize(flat_normal.xz) : vec2(0.0);",
                "                }",
                "#ifdef WATER_PARALLAX",
                "                vec3 direction_tangent = direction_world * tbn_fixed;",
                "                coord = get_water_parallax_coord(",
                "                    direction_tangent,",
                "                    coord,",
                "                    flow_dir,",
                "                    flowing_water",
                "                );",
                "#endif",
                "                normal_tangent = get_water_normal(",
                "                    world_pos,",
                "                    flat_normal,",
                "                    coord,",
                "                    flow_dir,",
                "                    light_levels.y,",
                "                    flowing_water",
                "                );",
                "            }",
                "            normal = tbn_fixed * normal_tangent;",
                "        }",
                "#endif"
        );

        if (!src.contains(inAnchor) || !src.contains(waterBlockAnchor)) {
            return null;
        }
        String res = replaceOnce(src, inAnchor, inReplacement);
        return replaceOnce(res, waterBlockAnchor, waterBlockReplacement);
    }

    private static String patchPhotonWaterNormal(String src) {
        String endAnchor = "#endif // INCLUDE_MISC_WATER_NORMAL";
        String flowFunctions = String.join("\n",
                "void synota_flow_phases(vec2 coord, out float phase0, out float phase1, out float blend) {",
                "    const float cycle = 2.4;",
                "    float jitter = texture(noisetex, coord * 0.015).x * cycle;",
                "    float t_flow = (frameTimeCounter * WATER_WAVE_SPEED_FLOWING + jitter) / cycle;",
                "    phase0 = fract(t_flow);",
                "    phase1 = fract(phase0 + 0.5);",
                "    blend = abs(2.0 * phase0 - 1.0);",
                "}",
                "",
                "vec3 synota_get_flow_water_normal(",
                "    vec3 world_pos,",
                "    vec3 flat_normal,",
                "    vec2 coord,",
                "    vec2 stream_flow,",
                "    float flow_strength,",
                "    float skylight",
                ") {",
                "    vec2 wave_dir;",
                "    mat2 wave_rot;",
                "    float t;",
                "    water_waves_setup(false, vec2(0.0), wave_dir, wave_rot, t);",
                "",
                "    float phase0, phase1, blend;",
                "    synota_flow_phases(coord, phase0, phase1, blend);",
                "",
                "    const float flow_dist = 3.6;",
                "    vec2 off0 = stream_flow * ((phase0 - 0.5) * flow_dist);",
                "    vec2 off1 = stream_flow * ((phase1 - 0.5) * flow_dist);",
                "",
                "    const float h = 0.1;",
                "    float w0a = get_water_height(coord - off0, wave_dir, wave_rot, t);",
                "    float w0b = get_water_height(coord - off1, wave_dir, wave_rot, t);",
                "    float w1a = get_water_height(coord + vec2(h, 0.0) - off0, wave_dir, wave_rot, t);",
                "    float w1b = get_water_height(coord + vec2(h, 0.0) - off1, wave_dir, wave_rot, t);",
                "    float w2a = get_water_height(coord + vec2(0.0, h) - off0, wave_dir, wave_rot, t);",
                "    float w2b = get_water_height(coord + vec2(0.0, h) - off1, wave_dir, wave_rot, t);",
                "",
                "    float wave0 = mix(w0a, w0b, blend);",
                "    float wave1 = mix(w1a, w1b, blend);",
                "    float wave2 = mix(w2a, w2b, blend);",
                "",
                "    float strength_t = clamp(flow_strength, 0.0, 1.0);",
                "#if defined WORLD_OVERWORLD",
                "    float still_influence = mix(0.01, 0.04 + 0.15 * rainStrength, dampen(skylight));",
                "    float normal_influence = mix(still_influence, max(still_influence, 0.085), strength_t);",
                "#else",
                "    float normal_influence = mix(0.04, 0.08, strength_t);",
                "#endif",
                "    normal_influence *= smoothstep(",
                "        0.0,",
                "        0.15,",
                "        abs(dot(flat_normal, normalize(world_pos - cameraPosition)))",
                "    );",
                "    normal_influence *= WATER_WAVE_STRENGTH;",
                "",
                "    float contrast = mix(1.0, inversesqrt(blend * blend + (1.0 - blend) * (1.0 - blend)), strength_t);",
                "    vec3 normal = vec3(wave1 - wave0, wave2 - wave0, h);",
                "    normal.xy *= normal_influence * contrast;",
                "",
                "    return normalize(normal);",
                "}",
                "",
                "vec2 synota_get_flow_water_parallax(",
                "    vec3 tangent_dir,",
                "    vec2 coord,",
                "    vec2 stream_flow,",
                "    float flow_strength",
                ") {",
                "    const int step_count = 4;",
                "    const float parallax_depth = 0.2;",
                "",
                "    vec2 wave_dir;",
                "    mat2 wave_rot;",
                "    float t;",
                "    water_waves_setup(false, vec2(0.0), wave_dir, wave_rot, t);",
                "",
                "    float phase0, phase1, blend;",
                "    synota_flow_phases(coord, phase0, phase1, blend);",
                "",
                "    const float flow_dist = 3.6;",
                "    vec2 off0 = stream_flow * ((phase0 - 0.5) * flow_dist);",
                "    vec2 off1 = stream_flow * ((phase1 - 0.5) * flow_dist);",
                "",
                "    vec2 ray_step = tangent_dir.xy * rcp(-tangent_dir.z) * parallax_depth",
                "        * rcp(float(step_count));",
                "",
                "    float depth_value = mix(",
                "        get_water_height(coord - off0, wave_dir, wave_rot, t),",
                "        get_water_height(coord - off1, wave_dir, wave_rot, t),",
                "        blend",
                "    );",
                "    float depth_march = 0.0;",
                "    float depth_previous = depth_value;",
                "",
                "    while (depth_march < depth_value) {",
                "        coord += ray_step;",
                "        depth_previous = depth_value;",
                "        depth_value = mix(",
                "            get_water_height(coord - off0, wave_dir, wave_rot, t),",
                "            get_water_height(coord - off1, wave_dir, wave_rot, t),",
                "            blend",
                "        );",
                "        depth_march += rcp(float(step_count));",
                "    }",
                "",
                "    float depth_before = depth_previous - depth_march + rcp(float(step_count));",
                "    float depth_after = depth_value - depth_march;",
                "",
                "    return mix(",
                "        coord,",
                "        coord - ray_step,",
                "        depth_after / (depth_after - depth_before)",
                "    );",
                "}",
                "",
                "#endif // INCLUDE_MISC_WATER_NORMAL"
        );

        if (!src.contains(endAnchor)) {
            return null;
        }
        return replaceOnce(src, endAnchor, flowFunctions);
    }

    // =========================================================================
    // Solas Shader V3.9 (Corner-Interpolated Dual-Phase Flow Map)
    // =========================================================================

    private static String patchSolasWaterProgram(String src) {
        String fshInAnchor = "flat in int mat;";
        String fshInReplacement = "flat in int mat;\nin vec2 synota_flow_xz;\n#define SYNOTA_HAS_FLOW_XZ";

        String vshOutAnchor = "flat out int mat;";
        String vshOutReplacement = "flat out int mat;\nout vec2 synota_flow_xz;";

        String vshAttrAnchor = "attribute vec4 mc_Entity;";
        String vshAttrReplacement = String.join("\n",
                "attribute vec4 mc_Entity;",
                "#if defined IS_IRIS && !defined GBUFFERS_WATER_COLORWHEEL",
                "attribute vec3 at_midBlock;",
                "#endif"
        );

        String vshMatAnchor = "    mat = int(mc_Entity.x + 0.5);";
        String vshMatReplacement = String.join("\n",
                "    mat = int(mc_Entity.x + 0.5);",
                "    synota_flow_xz = vec2(0.0);",
                "    #if defined IS_IRIS && !defined GBUFFERS_WATER_COLORWHEEL",
                "    if (mat == 10001 && mc_Entity.y < 0.5 && abs(gl_Normal.y) > 0.5) {",
                "        synota_flow_xz = clamp(at_midBlock.xz * (1.0 / 127.0), vec2(-1.0), vec2(1.0));",
                "    }",
                "    #endif"
        );

        if (!src.contains(fshInAnchor) || !src.contains(vshOutAnchor) || !src.contains(vshAttrAnchor) || !src.contains(vshMatAnchor)) {
            return null;
        }
        String res = replaceOnce(src, fshInAnchor, fshInReplacement);
        res = replaceOnce(res, vshOutAnchor, vshOutReplacement);
        res = replaceOnce(res, vshAttrAnchor, vshAttrReplacement);
        return replaceOnce(res, vshMatAnchor, vshMatReplacement);
    }

    private static String patchSolasWaterNormals(String src) {
        String heightAnchor = String.join("\n",
                "    vec2 wind = vec2(frameTimeCounter) * 0.5 * WATER_NORMAL_SPEED;",
                "",
                "\toffset /= 256.0;",
                "\tworldPos.xz -= worldPos.y * 0.2;",
                "",
                "\t#if WATER_NORMALS == 1",
                "\tfloat noiseA = texture(noisetex, (worldPos.xz - wind) / 256.0 + offset).g;",
                "\tfloat noiseB = texture(noisetex, (worldPos.xz + wind) / 48.0 + offset).g;",
                "\t#elif WATER_NORMALS == 2",
                "\tfloat noiseA = texture(noisetex, (worldPos.xz - wind) / 256.0 + offset).r * 1.25;",
                "\tfloat noiseB = texture(noisetex, (worldPos.xz + wind) / 96.0 + offset).r;",
                "\tnoiseA *= noiseA; noiseB *= noiseB;",
                "\t#elif WATER_NORMALS == 3",
                "\tfloat noiseA = texture(noisetex, (vec2(worldPos.x, worldPos.z * 0.75 + worldPos.x * 0.25) - wind) / 256.0 + offset).r;",
                "\tfloat noiseB = texture(noisetex, (worldPos.xz + wind) / 48.0 + offset).r;",
                "    noiseA *= noiseA * 1.5;",
                "\t#endif",
                "\t",
                "\t#if WATER_NORMALS > 0",
                "\tnoise = mix(noiseA, noiseB, WATER_NORMAL_DETAIL);",
                "\t#endif"
        );

        String heightReplacement = String.join("\n",
                "    vec2 wind = vec2(frameTimeCounter) * 0.5 * WATER_NORMAL_SPEED;",
                "\toffset /= 256.0;",
                "\tworldPos.xz -= worldPos.y * 0.2;",
                "",
                "\t#ifdef SYNOTA_HAS_FLOW_XZ",
                "\tfloat synotaFlowLen = length(synota_flow_xz);",
                "\tif (synotaFlowLen > 0.001) {",
                "\t\tconst float cycle = 2.6;",
                "\t\tconst float flowDist = 4.4;",
                "\t\tfloat jitter = texture(noisetex, worldPos.xz / 128.0).r * cycle;",
                "\t\tfloat tFlow = (frameTimeCounter * WATER_NORMAL_SPEED + jitter) / cycle;",
                "\t\tfloat p0 = fract(tFlow);",
                "\t\tfloat p1 = fract(p0 + 0.5);",
                "\t\tfloat blend = abs(2.0 * p0 - 1.0);",
                "\t\tvec2 adv0 = worldPos.xz - synota_flow_xz * ((p0 - 0.5) * flowDist);",
                "\t\tvec2 adv1 = worldPos.xz - synota_flow_xz * ((p1 - 0.5) * flowDist);",
                "\t\tvec2 sWind = wind * mix(1.0, 0.25, clamp(synotaFlowLen, 0.0, 1.0));",
                "\t\t#if WATER_NORMALS == 1",
                "\t\tfloat nA0 = texture(noisetex, (adv0 - sWind) / 256.0 + offset).g;",
                "\t\tfloat nB0 = texture(noisetex, (adv0 + sWind) / 48.0 + offset).g;",
                "\t\tfloat nA1 = texture(noisetex, (adv1 - sWind) / 256.0 + offset).g;",
                "\t\tfloat nB1 = texture(noisetex, (adv1 + sWind) / 48.0 + offset).g;",
                "\t\tnoise = mix(mix(nA0, nB0, WATER_NORMAL_DETAIL), mix(nA1, nB1, WATER_NORMAL_DETAIL), blend);",
                "\t\t#elif WATER_NORMALS == 2",
                "\t\tfloat nA0 = texture(noisetex, (adv0 - sWind) / 256.0 + offset).r * 1.25;",
                "\t\tfloat nB0 = texture(noisetex, (adv0 + sWind) / 96.0 + offset).r;",
                "\t\tnA0 *= nA0; nB0 *= nB0;",
                "\t\tfloat nA1 = texture(noisetex, (adv1 - sWind) / 256.0 + offset).r * 1.25;",
                "\t\tfloat nB1 = texture(noisetex, (adv1 + sWind) / 96.0 + offset).r;",
                "\t\tnA1 *= nA1; nB1 *= nB1;",
                "\t\tnoise = mix(mix(nA0, nB0, WATER_NORMAL_DETAIL), mix(nA1, nB1, WATER_NORMAL_DETAIL), blend);",
                "\t\t#elif WATER_NORMALS == 3",
                "\t\tfloat nA0 = texture(noisetex, (adv0 - sWind) / 256.0 + offset).r;",
                "\t\tfloat nB0 = texture(noisetex, (adv0 + sWind) / 48.0 + offset).r;",
                "\t\tnA0 *= nA0 * 1.5;",
                "\t\tfloat nA1 = texture(noisetex, (adv1 - sWind) / 256.0 + offset).r;",
                "\t\tfloat nB1 = texture(noisetex, (adv1 + sWind) / 48.0 + offset).r;",
                "\t\tnA1 *= nA1 * 1.5;",
                "\t\tnoise = mix(mix(nA0, nB0, WATER_NORMAL_DETAIL), mix(nA1, nB1, WATER_NORMAL_DETAIL), blend);",
                "\t\t#endif",
                "\t} else {",
                "\t#endif",
                "\t#if WATER_NORMALS == 1",
                "\tfloat noiseA = texture(noisetex, (worldPos.xz - wind) / 256.0 + offset).g;",
                "\tfloat noiseB = texture(noisetex, (worldPos.xz + wind) / 48.0 + offset).g;",
                "\t#elif WATER_NORMALS == 2",
                "\tfloat noiseA = texture(noisetex, (worldPos.xz - wind) / 256.0 + offset).r * 1.25;",
                "\tfloat noiseB = texture(noisetex, (worldPos.xz + wind) / 96.0 + offset).r;",
                "\tnoiseA *= noiseA; noiseB *= noiseB;",
                "\t#elif WATER_NORMALS == 3",
                "\tfloat noiseA = texture(noisetex, (vec2(worldPos.x, worldPos.z * 0.75 + worldPos.x * 0.25) - wind) / 256.0 + offset).r;",
                "\tfloat noiseB = texture(noisetex, (worldPos.xz + wind) / 48.0 + offset).r;",
                "    noiseA *= noiseA * 1.5;",
                "\t#endif",
                "\t",
                "\t#if WATER_NORMALS > 0",
                "\tnoise = mix(noiseA, noiseB, WATER_NORMAL_DETAIL);",
                "\t#endif",
                "\t#ifdef SYNOTA_HAS_FLOW_XZ",
                "\t}",
                "\t#endif"
        );

        String tbnAnchor = String.join("\n",
                "\tmat3 tbnMatrix = mat3(tangent.x, binormal.x, normal.x,",
                "\t\t\t\t\t\t  tangent.y, binormal.y, normal.y,",
                "\t\t\t\t\t\t  tangent.z, binormal.z, normal.z);"
        );

        String tbnReplacement = String.join("\n",
                "\t#ifdef SYNOTA_HAS_FLOW_XZ",
                "\tif (abs(dot(normal, upVec)) > 0.5) {",
                "\t\ttangent = eastVec;",
                "\t\tbinormal = normalize(gbufferModelView[2].xyz);",
                "\t}",
                "\t#endif",
                "\tmat3 tbnMatrix = mat3(tangent.x, binormal.x, normal.x,",
                "\t\t\t\t\t\t  tangent.y, binormal.y, normal.y,",
                "\t\t\t\t\t\t  tangent.z, binormal.z, normal.z);"
        );

        if (!src.contains(heightAnchor) || !src.contains(tbnAnchor)) {
            return null;
        }
        String res = replaceOnce(src, heightAnchor, heightReplacement);
        return replaceOnce(res, tbnAnchor, tbnReplacement);
    }

    // =========================================================================
    // MakeUp UltraFast 9.6b (Corner-Interpolated Dual-Phase Flow Map)
    // =========================================================================

    private static String patchMakeUpWaterVsh(String src) {
        String varAnchor = String.join("\n",
                "varying vec3 waterNormal;",
                "varying float blockType;"
        );
        String varReplacement = String.join("\n",
                "varying vec3 waterNormal;",
                "varying float blockType;",
                "varying vec2 synota_flow_xz;"
        );

        String attrAnchor = "attribute vec4 at_tangent;";
        String attrReplacement = String.join("\n",
                "attribute vec4 at_tangent;",
                "#ifdef IS_IRIS",
                "attribute vec3 at_midBlock;",
                "#endif"
        );

        String entityAnchor = String.join("\n",
                "    // Special entities",
                "    blockType = 0.0;  // 3 - Water, 2 - Glass, ? - Other",
                "    if(mc_Entity.x == ENTITY_WATER) {  // Water",
                "        blockType = 3.0;",
                "    } else if(mc_Entity.x == ENTITY_STAINED) {  // Glass",
                "        blockType = 2.0;",
                "    }"
        );
        String entityReplacement = String.join("\n",
                "    // Special entities",
                "    blockType = 0.0;  // 3 - Water, 2 - Glass, ? - Other",
                "    synota_flow_xz = vec2(0.0);",
                "    if(mc_Entity.x == ENTITY_WATER) {  // Water",
                "        blockType = 3.0;",
                "        if (abs(gl_Normal.y) > 0.5) {",
                "            tangent = normalize(gbufferModelView[0].xyz);",
                "            binormal = normalize(gbufferModelView[2].xyz) * (gl_Normal.y >= 0.0 ? 1.0 : -1.0);",
                "            #ifdef IS_IRIS",
                "                if (mc_Entity.y < 0.5) {",
                "                    synota_flow_xz = clamp(at_midBlock.xz * (1.0 / 127.0), vec2(-1.0), vec2(1.0));",
                "                }",
                "            #endif",
                "        }",
                "    } else if(mc_Entity.x == ENTITY_STAINED) {  // Glass",
                "        blockType = 2.0;",
                "    }"
        );

        if (!src.contains(varAnchor) || !src.contains(attrAnchor) || !src.contains(entityAnchor)) {
            return null;
        }
        String res = replaceOnce(src, varAnchor, varReplacement);
        res = replaceOnce(res, attrAnchor, attrReplacement);
        return replaceOnce(res, entityAnchor, entityReplacement);
    }

    private static String patchMakeUpWaterFsh(String src) {
        String varAnchor = String.join("\n",
                "varying vec3 waterNormal;",
                "varying float blockType;"
        );
        String varReplacement = String.join("\n",
                "varying vec3 waterNormal;",
                "varying float blockType;",
                "varying vec2 synota_flow_xz;",
                "#define SYNOTA_HAS_FLOW_XZ"
        );

        if (!src.contains(varAnchor)) {
            return null;
        }
        return replaceOnce(src, varAnchor, varReplacement);
    }

    private static String patchMakeUpWaterLib(String src) {
        String wavesAnchor = String.join("\n",
                "vec3 normal_waves(vec3 pos) {",
                "    float speed = frameTimeCounter * .025;",
                "    vec2 wave_1 =",
                "        texture2D(noisetex, ((pos.xy - pos.z * 0.2) * 0.05) + vec2(speed, speed)).rg;",
                "    wave_1 = wave_1 - .5;",
                "    vec2 wave_2 =",
                "        texture2D(noisetex, ((pos.xy - pos.z * 0.2) * 0.03125) - speed).rg;",
                "    wave_2 = wave_2 - .5;",
                "    vec2 wave_3 =",
                "        texture2D(noisetex, ((pos.xy - pos.z * 0.2) * 0.125) + vec2(speed, -speed)).rg;",
                "    wave_3 = wave_3 - .5;",
                "    wave_3 *= 0.66;",
                "",
                "    vec2 partialWave = wave_1 + wave_2 + wave_3;"
        );

        String wavesReplacement = String.join("\n",
                "vec2 synota_sample_makeup_waves(vec2 basePos, float speed) {",
                "    vec2 w1 = texture2D(noisetex, (basePos * 0.05) + vec2(speed, speed)).rg - .5;",
                "    vec2 w2 = texture2D(noisetex, (basePos * 0.03125) - speed).rg - .5;",
                "    vec2 w3 = (texture2D(noisetex, (basePos * 0.125) + vec2(speed, -speed)).rg - .5) * 0.66;",
                "    return w1 + w2 + w3;",
                "}",
                "",
                "vec3 normal_waves(vec3 pos) {",
                "    float speed = frameTimeCounter * .025;",
                "    vec2 basePos = pos.xy - pos.z * 0.2;",
                "    vec2 partialWave;",
                "    #ifdef SYNOTA_HAS_FLOW_XZ",
                "        float flowLen = length(synota_flow_xz);",
                "        if (flowLen > 0.001) {",
                "            float cycle = 2.6;",
                "            float flowDist = 4.4;",
                "            float jitter = texture2D(noisetex, basePos * 0.01).r * cycle;",
                "            float tFlow = (frameTimeCounter + jitter) / cycle;",
                "            float p0 = fract(tFlow);",
                "            float p1 = fract(p0 + 0.5);",
                "            float blend = abs(2.0 * p0 - 1.0);",
                "            float sSpeed = speed * mix(1.0, 0.25, clamp(flowLen, 0.0, 1.0));",
                "            vec2 pw0 = synota_sample_makeup_waves(basePos - synota_flow_xz * ((p0 - 0.5) * flowDist), sSpeed);",
                "            vec2 pw1 = synota_sample_makeup_waves(basePos - synota_flow_xz * ((p1 - 0.5) * flowDist), sSpeed);",
                "            float contrast = mix(1.0, inversesqrt(blend * blend + (1.0 - blend) * (1.0 - blend)), clamp(flowLen, 0.0, 1.0));",
                "            partialWave = mix(pw0, pw1, blend) * contrast;",
                "        } else {",
                "            partialWave = synota_sample_makeup_waves(basePos, speed);",
                "        }",
                "    #else",
                "        partialWave = synota_sample_makeup_waves(basePos, speed);",
                "    #endif"
        );

        if (!src.contains(wavesAnchor)) {
            return null;
        }
        return replaceOnce(src, wavesAnchor, wavesReplacement);
    }

    private static String replaceOnce(String source, String target, String replacement) {
        int idx = source.indexOf(target);
        if (idx < 0) {
            return source;
        }
        return source.substring(0, idx) + replacement + source.substring(idx + target.length());
    }
}
