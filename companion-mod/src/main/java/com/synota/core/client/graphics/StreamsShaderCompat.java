package com.synota.core.client.graphics;

import com.synota.core.SynotaCore;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Runtime compatibility bridge enabling directional river & stream water flow in shaders
 * (Photon, Solas, and MakeUp UltraFast) for flat flowing water such as Streams Reflowing.
 *
 * <p>How it works without redistributing shaderpacks or touching Streams Reflowing internals:
 * <ol>
 *   <li>Streams Reflowing uses standard {@code minecraft:water} with a downstream vector returned
 *       by vanilla {@code FluidState.getFlow(BlockGetter, BlockPos)}.</li>
 *   <li>Sodium's {@code DefaultFluidRenderer} rotates top-face water UVs to align {@code +V}
 *       (and thus Iris's tangent-space bitangent {@code cross(at_tangent.xyz, gl_Normal) * at_tangent.w})
 *       with the exact 360-degree downstream flow unit vector.</li>
 *   <li>For flowing water top quads, {@link com.synota.core.mixin.SodiumFluidFlowFlagMixin} clears
 *       the Iris fluid-bit ({@code mc_Entity.y = 0} vs {@code 1} for still water) — a bit unused by
 *       Photon, Solas, and MakeUp — so even exact due-South streams (whose rotated tangent matches
 *       still water) are distinguished reliably from calm lakes and oceans.</li>
 *   <li>{@link com.synota.core.mixin.IrisIncludeGraphStreamFlowMixin} patches Photon, Solas, and
 *       MakeUp water GLSL sources in memory on load so flat flowing water drives Gerstner waves,
 *       parallax, and normal-map scrolling directly downstream while still water stays unchanged.</li>
 * </ol>
 */
public final class StreamsShaderCompat {

    private static volatile boolean activePackPatched = false;
    private static final Set<String> loggedPatchedFiles = ConcurrentHashMap.newKeySet();

    // Cached reflection/MethodHandle bridge into Sodium DefaultFluidRenderer.vertices + Iris ChunkVertexExtension
    private static volatile boolean vertexBridgeInitialized = false;
    private static volatile boolean vertexBridgeAvailable = false;
    private static MethodHandle mhGetVertices;
    private static Class<?> chunkVertexExtClass;
    private static MethodHandle mhGetBlockEmission;
    private static MethodHandle mhGetBlockId;
    private static MethodHandle mhGetLocalX;
    private static MethodHandle mhGetLocalY;
    private static MethodHandle mhGetLocalZ;
    private static MethodHandle mhSetData;

    // Cached ModelQuadFacing.NEG_Y enum constant for excluding bottom faces without compiling against internal Sodium classes
    private static volatile boolean negYInitialized = false;
    private static Object negYFacingConstant;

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
     * Returns {@code true} if {@code facing} is Sodium's {@code ModelQuadFacing.NEG_Y}.
     */
    public static boolean isNegYFacing(Object facing) {
        if (facing == null) {
            return false;
        }
        if (!negYInitialized) {
            initNegYFacing(facing);
        }
        return facing == negYFacingConstant;
    }

    private static void initNegYFacing(Object sampleFacing) {
        try {
            Class<?> cls = sampleFacing.getClass();
            if (cls.isEnum()) {
                for (Object constant : cls.getEnumConstants()) {
                    if ("NEG_Y".equals(((Enum<?>) constant).name())) {
                        negYFacingConstant = constant;
                        break;
                    }
                }
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] Unable to resolve ModelQuadFacing.NEG_Y: {}", t.getMessage());
        } finally {
            negYInitialized = true;
        }
    }

    /**
     * Clears Iris's {@code renderType} ({@code isFluid}, exposed as {@code mc_Entity.y}) from
     * {@code 1} to {@code 0} on all 4 vertices of the current quad in Sodium's
     * {@code DefaultFluidRenderer}, preserving {@code blockId}, {@code lightEmission}, and local
     * coordinates.
     */
    public static void markFlowingWaterVertices(Object fluidRenderer) {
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
            Class<?> extClass = chunkVertexExtClass;
            for (int i = 0; i < vertices.length; i++) {
                Object v = vertices[i];
                if (v == null || !extClass.isInstance(v)) {
                    continue;
                }
                byte emission = (byte) mhGetBlockEmission.invokeExact(v);
                int blockId = (int) mhGetBlockId.invokeExact(v);
                int localX = (int) mhGetLocalX.invokeExact(v);
                int localY = (int) mhGetLocalY.invokeExact(v);
                int localZ = (int) mhGetLocalZ.invokeExact(v);
                mhSetData.invokeExact(v, emission, (byte) 0, blockId, localX, localY, localZ);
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

            Class<?> ext = Class.forName("net.irisshaders.iris.vertices.sodium.terrain.ChunkVertexExtension");
            chunkVertexExtClass = ext;

            mhGetBlockEmission = lookup.findVirtual(ext, "getBlockEmission", MethodType.methodType(byte.class))
                    .asType(MethodType.methodType(byte.class, Object.class));
            mhGetBlockId = lookup.findVirtual(ext, "getBlockId", MethodType.methodType(int.class))
                    .asType(MethodType.methodType(int.class, Object.class));
            mhGetLocalX = lookup.findVirtual(ext, "getLocalPosX", MethodType.methodType(int.class))
                    .asType(MethodType.methodType(int.class, Object.class));
            mhGetLocalY = lookup.findVirtual(ext, "getLocalPosY", MethodType.methodType(int.class))
                    .asType(MethodType.methodType(int.class, Object.class));
            mhGetLocalZ = lookup.findVirtual(ext, "getLocalPosZ", MethodType.methodType(int.class))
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
     * Pure string-path entry point (package/public for unit testing).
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
        if (original.contains("synota_stream_flow") || original.contains("synota_flow_xz") || original.contains("synota_noise_scroll_dir")) {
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
            SynotaCore.LOGGER.info("[Synota] Enabled Streams Reflowing directional water flow for {} ({})", shaderName, path);
        }
        return patched;
    }

    // =========================================================================
    // Photon Shader v1.4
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
                "flat out float synota_stream_flow;",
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
                "    synota_stream_flow = (material_mask == uint(MATERIAL_WATER) && mc_Entity.y < 0.5) ? 1.0 : 0.0;",
                "#else",
                "    synota_stream_flow = 0.0;",
                "#endif"
        );

        if (!src.contains(outAnchor) || !src.contains(mainAnchor)) {
            return null;
        }
        String res = replaceOnce(src, outAnchor, outReplacement);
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
                "flat in float synota_stream_flow;",
                "#endif"
        );

        String flowAnchor = String.join("\n",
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
                "            }"
        );
        String flowReplacement = String.join("\n",
                "            bool vertical_side = abs(flat_normal.y) < eps;",
                "            bool stream_flowing = !vertical_side && synota_stream_flow > 0.5;",
                "            bool flowing_water = abs(flat_normal.y) < 0.99 || vertical_side || stream_flowing;",
                "",
                "            vec2 flow_dir = vec2(0.0);",
                "            if (vertical_side) {",
                "                // Calculate downward direction in tangent space.",
                "                flow_dir = (vec3(0.0, 1.0, 0.0) * tbn_fixed).xy;",
                "            } else if (stream_flowing && dot(tbn[1].xz, tbn[1].xz) > 1e-4) {",
                "                vec3 world_flow = normalize(vec3(tbn[1].x, 0.0, tbn[1].z));",
                "                vec2 tangent_flow = (-world_flow * tbn_fixed).xy;",
                "                flow_dir = dot(tangent_flow, tangent_flow) > 1e-4",
                "                    ? normalize(tangent_flow)",
                "                    : vec2(0.0);",
                "            } else {",
                "                flow_dir",
                "                    = flowing_water ? normalize(flat_normal.xz) : vec2(0.0);",
                "            }"
        );

        if (!src.contains(inAnchor) || !src.contains(flowAnchor)) {
            return null;
        }
        String res = replaceOnce(src, inAnchor, inReplacement);
        return replaceOnce(res, flowAnchor, flowReplacement);
    }

    private static String patchPhotonWaterNormal(String src) {
        String noiseAnchor = String.join("\n",
                "    float[WATER_WAVE_ITERATIONS] wave_noise;",
                "    vec2 noise_coord = (coord + vec2(0.0, 0.25 * t)) * noise_frequency;"
        );
        String noiseReplacement = String.join("\n",
                "    vec2 synota_noise_scroll_dir = wave_rot[0][0] > 0.99 ? -wave_dir : vec2(0.0, 1.0);",
                "    float[WATER_WAVE_ITERATIONS] wave_noise;",
                "    vec2 noise_coord = (coord + synota_noise_scroll_dir * (0.25 * t)) * noise_frequency;"
        );

        String heightVarAnchor = String.join("\n",
                "              (coord + vec2(0.0, height_variation_scroll_speed * t))",
                "                  * height_variation_frequency"
        );
        String heightVarReplacement = String.join("\n",
                "              (coord + synota_noise_scroll_dir * (height_variation_scroll_speed * t))",
                "                  * height_variation_frequency"
        );

        if (!src.contains(noiseAnchor) || !src.contains(heightVarAnchor)) {
            return null;
        }
        String res = replaceOnce(src, noiseAnchor, noiseReplacement);
        return replaceOnce(res, heightVarAnchor, heightVarReplacement);
    }

    // =========================================================================
    // Solas Shader V3.9
    // =========================================================================

    private static String patchSolasWaterProgram(String src) {
        String fshInAnchor = "flat in int mat;";
        String fshInReplacement = "flat in int mat;\nflat in vec2 synota_flow_xz;\n#define SYNOTA_HAS_FLOW_XZ";

        String vshOutAnchor = "flat out int mat;";
        String vshOutReplacement = "flat out int mat;\nflat out vec2 synota_flow_xz;";

        String vshMatAnchor = "    mat = int(mc_Entity.x + 0.5);";
        String vshMatReplacement = String.join("\n",
                "    mat = int(mc_Entity.x + 0.5);",
                "    synota_flow_xz = vec2(0.0);",
                "    #if defined IS_IRIS && !defined GBUFFERS_WATER_COLORWHEEL",
                "    if (mat == 10001 && mc_Entity.y < 0.5 && abs(gl_Normal.y) > 0.5) {",
                "        vec3 synota_world_flow = mat3(gbufferModelViewInverse) * binormal;",
                "        if (dot(synota_world_flow.xz, synota_world_flow.xz) > 1e-4) {",
                "            synota_flow_xz = normalize(synota_world_flow.xz);",
                "        }",
                "    }",
                "    #endif"
        );

        if (!src.contains(fshInAnchor) || !src.contains(vshOutAnchor) || !src.contains(vshMatAnchor)) {
            return null;
        }
        String res = replaceOnce(src, fshInAnchor, fshInReplacement);
        res = replaceOnce(res, vshOutAnchor, vshOutReplacement);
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
                "\t#endif"
        );

        String heightReplacement = String.join("\n",
                "    vec2 wind = vec2(frameTimeCounter) * 0.5 * WATER_NORMAL_SPEED;",
                "\tvec2 windA = wind;",
                "\tvec2 windB = wind;",
                "\tbool synotaFlowing = false;",
                "\t#ifdef SYNOTA_HAS_FLOW_XZ",
                "\tif (dot(synota_flow_xz, synota_flow_xz) > 0.01) {",
                "\t\tsynotaFlowing = true;",
                "\t\tfloat flowSpeed = frameTimeCounter * 1.8 * WATER_NORMAL_SPEED;",
                "\t\twindA = synota_flow_xz * flowSpeed;",
                "\t\twindB = -synota_flow_xz * (flowSpeed * 0.75);",
                "\t}",
                "\t#endif",
                "",
                "\toffset /= 256.0;",
                "\tworldPos.xz -= worldPos.y * 0.2;",
                "",
                "\t#if WATER_NORMALS == 1",
                "\tfloat noiseA = texture(noisetex, (worldPos.xz - windA) / 256.0 + offset).g;",
                "\tfloat noiseB = texture(noisetex, (worldPos.xz + windB) / 48.0 + offset).g;",
                "\t#elif WATER_NORMALS == 2",
                "\tfloat noiseA = texture(noisetex, (worldPos.xz - windA) / 256.0 + offset).r * 1.25;",
                "\tfloat noiseB = texture(noisetex, (worldPos.xz + windB) / 96.0 + offset).r;",
                "\tnoiseA *= noiseA; noiseB *= noiseB;",
                "\t#elif WATER_NORMALS == 3",
                "\tvec2 synotaCoordA = synotaFlowing ? worldPos.xz : vec2(worldPos.x, worldPos.z * 0.75 + worldPos.x * 0.25);",
                "\tfloat noiseA = texture(noisetex, (synotaCoordA - windA) / 256.0 + offset).r;",
                "\tfloat noiseB = texture(noisetex, (worldPos.xz + windB) / 48.0 + offset).r;",
                "    noiseA *= noiseA * 1.5;",
                "\t#endif"
        );

        String tbnAnchor = String.join("\n",
                "\tmat3 tbnMatrix = mat3(tangent.x, binormal.x, normal.x,",
                "\t\t\t\t\t\t  tangent.y, binormal.y, normal.y,",
                "\t\t\t\t\t\t  tangent.z, binormal.z, normal.z);"
        );

        String tbnReplacement = String.join("\n",
                "\t#ifdef SYNOTA_HAS_FLOW_XZ",
                "\tif (dot(synota_flow_xz, synota_flow_xz) > 0.01) {",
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
    // MakeUp UltraFast 9.6b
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
                "        #ifdef IS_IRIS",
                "            if (mc_Entity.y < 0.5 && abs(gl_Normal.y) > 0.5) {",
                "                vec3 synota_world_flow = mat3(gbufferModelViewInverse) * normalize(gl_NormalMatrix * cross(at_tangent.xyz, gl_Normal) * at_tangent.w);",
                "                if (dot(synota_world_flow.xz, synota_world_flow.xz) > 0.0001) {",
                "                    synota_flow_xz = normalize(synota_world_flow.xz);",
                "                }",
                "                tangent = normalize(gbufferModelView[0].xyz);",
                "                binormal = normalize(gbufferModelView[2].xyz) * (gl_Normal.y >= 0.0 ? 1.0 : -1.0);",
                "            }",
                "        #endif",
                "    } else if(mc_Entity.x == ENTITY_STAINED) {  // Glass",
                "        blockType = 2.0;",
                "    }"
        );

        if (!src.contains(varAnchor) || !src.contains(entityAnchor)) {
            return null;
        }
        String res = replaceOnce(src, varAnchor, varReplacement);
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
                "    wave_3 *= 0.66;"
        );

        String wavesReplacement = String.join("\n",
                "vec3 normal_waves(vec3 pos) {",
                "    float speed = frameTimeCounter * .025;",
                "    vec2 off1 = vec2(speed, speed);",
                "    vec2 off2 = vec2(-speed, -speed);",
                "    vec2 off3 = vec2(speed, -speed);",
                "    #ifdef SYNOTA_HAS_FLOW_XZ",
                "        if (dot(synota_flow_xz, synota_flow_xz) > 0.01) {",
                "            off1 = -synota_flow_xz * (frameTimeCounter * 0.08);",
                "            off2 = -synota_flow_xz * (frameTimeCounter * 0.039);",
                "            off3 = -synota_flow_xz * (frameTimeCounter * 0.22);",
                "        }",
                "    #endif",
                "    vec2 wave_1 =",
                "        texture2D(noisetex, ((pos.xy - pos.z * 0.2) * 0.05) + off1).rg;",
                "    wave_1 = wave_1 - .5;",
                "    vec2 wave_2 =",
                "        texture2D(noisetex, ((pos.xy - pos.z * 0.2) * 0.03125) + off2).rg;",
                "    wave_2 = wave_2 - .5;",
                "    vec2 wave_3 =",
                "        texture2D(noisetex, ((pos.xy - pos.z * 0.2) * 0.125) + off3).rg;",
                "    wave_3 = wave_3 - .5;",
                "    wave_3 *= 0.66;"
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
