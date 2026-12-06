package com.synota.core.client.graphics;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.*;

class StreamsShaderCompatTest {

    @BeforeEach
    void resetState() {
        StreamsShaderCompat.onShaderPackLoadStart(null);
    }

    @Test
    void patchesPhotonWaterFilesAndSetsActiveFlag() {
        assertFalse(StreamsShaderCompat.isStreamFlowTaggingEnabled());

        String vsh = String.join("\r\n",
                "#if defined PROGRAM_GBUFFERS_WATER",
                "out vec2 atlas_tile_coord;",
                "out vec3 position_tangent;",
                "flat out vec2 atlas_tile_offset;",
                "flat out vec2 atlas_tile_scale;",
                "#endif",
                "void main() {",
                "#if defined PROGRAM_GBUFFERS_WATER",
                "    tint.a = 1.0;",
                "#endif",
                "}"
        );
        String patchedVsh = StreamsShaderCompat.patchShaderSourceByPath("/shaders/program/gbuffers_all_translucent.vsh", vsh);
        assertNotSame(vsh, patchedVsh);
        assertTrue(patchedVsh.contains("flat out float synota_stream_flow;"));
        assertTrue(patchedVsh.contains("synota_stream_flow = (material_mask == uint(MATERIAL_WATER) && mc_Entity.y < 0.5) ? 1.0 : 0.0;"));
        assertTrue(StreamsShaderCompat.isStreamFlowTaggingEnabled());
        // Idempotent when re-applied
        assertSame(patchedVsh, StreamsShaderCompat.patchShaderSourceByPath("/shaders/program/gbuffers_all_translucent.vsh", patchedVsh));

        String fsh = String.join("\n",
                "#if defined PROGRAM_GBUFFERS_WATER",
                "in vec2 atlas_tile_coord;",
                "in vec3 position_tangent;",
                "flat in vec2 atlas_tile_offset;",
                "flat in vec2 atlas_tile_scale;",
                "#endif",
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
        String patchedFsh = StreamsShaderCompat.patchShaderSourceByPath("/shaders/program/gbuffers_all_translucent.fsh", fsh);
        assertNotSame(fsh, patchedFsh);
        assertTrue(patchedFsh.contains("flat in float synota_stream_flow;"));
        assertTrue(patchedFsh.contains("vec2 tangent_flow = (-world_flow * tbn_fixed).xy;"));

        String waterNormal = String.join("\n",
                "    float[WATER_WAVE_ITERATIONS] wave_noise;",
                "    vec2 noise_coord = (coord + vec2(0.0, 0.25 * t)) * noise_frequency;",
                "              (coord + vec2(0.0, height_variation_scroll_speed * t))",
                "                  * height_variation_frequency"
        );
        String patchedNormal = StreamsShaderCompat.patchShaderSourceByPath("/shaders/include/surface/water_normal.glsl", waterNormal);
        assertNotSame(waterNormal, patchedNormal);
        assertTrue(patchedNormal.contains("vec2 synota_noise_scroll_dir = wave_rot[0][0] > 0.99 ? -wave_dir : vec2(0.0, 1.0);"));
    }

    @Test
    void patchesSolasWaterFiles() {
        String prog = String.join("\r\n",
                "flat in int mat;",
                "flat out int mat;",
                "    mat = int(mc_Entity.x + 0.5);"
        );
        String patchedProg = StreamsShaderCompat.patchShaderSourceByPath("/shaders/programs/gbuffers_water.glsl", prog);
        assertNotSame(prog, patchedProg);
        assertTrue(patchedProg.contains("flat in vec2 synota_flow_xz;"));
        assertTrue(patchedProg.contains("#define SYNOTA_HAS_FLOW_XZ"));
        assertTrue(patchedProg.contains("flat out vec2 synota_flow_xz;"));
        assertTrue(patchedProg.contains("if (mat == 10001 && mc_Entity.y < 0.5 && abs(gl_Normal.y) > 0.5)"));
        assertTrue(StreamsShaderCompat.isStreamFlowTaggingEnabled());

        String normals = String.join("\n",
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
                "\tmat3 tbnMatrix = mat3(tangent.x, binormal.x, normal.x,",
                "\t\t\t\t\t\t  tangent.y, binormal.y, normal.y,",
                "\t\t\t\t\t\t  tangent.z, binormal.z, normal.z);"
        );
        String patchedNormals = StreamsShaderCompat.patchShaderSourceByPath("/shaders/lib/water/waternormals.glsl", normals);
        assertNotSame(normals, patchedNormals);
        assertTrue(patchedNormals.contains("#ifdef SYNOTA_HAS_FLOW_XZ"));
        assertTrue(patchedNormals.contains("windB = -synota_flow_xz * (flowSpeed * 0.75);"));
        assertTrue(patchedNormals.contains("binormal = normalize(gbufferModelView[2].xyz);"));
    }

    @Test
    void patchesMakeUpWaterFiles() {
        String vsh = String.join("\n",
                "varying vec3 waterNormal;",
                "varying float blockType;",
                "    // Special entities",
                "    blockType = 0.0;  // 3 - Water, 2 - Glass, ? - Other",
                "    if(mc_Entity.x == ENTITY_WATER) {  // Water",
                "        blockType = 3.0;",
                "    } else if(mc_Entity.x == ENTITY_STAINED) {  // Glass",
                "        blockType = 2.0;",
                "    }"
        );
        String patchedVsh = StreamsShaderCompat.patchShaderSourceByPath("/shaders/common/water_blocks_vertex.glsl", vsh);
        assertNotSame(vsh, patchedVsh);
        assertTrue(patchedVsh.contains("varying vec2 synota_flow_xz;"));
        assertTrue(patchedVsh.contains("cross(at_tangent.xyz, gl_Normal) * at_tangent.w"));
        assertTrue(StreamsShaderCompat.isStreamFlowTaggingEnabled());

        String fsh = "varying vec3 waterNormal;\nvarying float blockType;\n";
        String patchedFsh = StreamsShaderCompat.patchShaderSourceByPath("/shaders/common/water_blocks_fragment.glsl", fsh);
        assertNotSame(fsh, patchedFsh);
        assertTrue(patchedFsh.contains("varying vec2 synota_flow_xz;"));
        assertTrue(patchedFsh.contains("#define SYNOTA_HAS_FLOW_XZ"));

        String lib = String.join("\n",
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
        String patchedLib = StreamsShaderCompat.patchShaderSourceByPath("/shaders/lib/water.glsl", lib);
        assertNotSame(lib, patchedLib);
        assertTrue(patchedLib.contains("off1 = -synota_flow_xz * (frameTimeCounter * 0.08);"));
    }

    @Test
    void leavesUnrecognizedShaderPackUntouchedAndDisablesTagging() {
        String custom = "void main() { gl_FragColor = vec4(1.0); }";
        assertSame(custom, StreamsShaderCompat.patchShaderSourceByPath("/shaders/program/gbuffers_all_translucent.fsh", custom));
        assertFalse(StreamsShaderCompat.isStreamFlowTaggingEnabled());
    }

    @Test
    void verifiesRealShaderArchivesWhenPresentLocally() throws IOException {
        assertZipFilePatches(Path.of("/tmp/streams_shader_audit/photon.zip"), "shaders/program/gbuffers_all_translucent.vsh", "synota_stream_flow");
        assertZipFilePatches(Path.of("/tmp/streams_shader_audit/photon.zip"), "shaders/program/gbuffers_all_translucent.fsh", "stream_flowing");
        assertZipFilePatches(Path.of("/tmp/streams_shader_audit/photon.zip"), "shaders/include/surface/water_normal.glsl", "synota_noise_scroll_dir");
        assertZipFilePatches(Path.of("/tmp/streams_shader_audit/solas.zip"), "shaders/programs/gbuffers_water.glsl", "synota_flow_xz");
        assertZipFilePatches(Path.of("/tmp/streams_shader_audit/solas.zip"), "shaders/lib/water/waterNormals.glsl", "synotaFlowing");
        assertZipFilePatches(Path.of("/tmp/streams_shader_audit/makeup.zip"), "shaders/common/water_blocks_vertex.glsl", "synota_flow_xz");
        assertZipFilePatches(Path.of("/tmp/streams_shader_audit/makeup.zip"), "shaders/common/water_blocks_fragment.glsl", "synota_flow_xz");
        assertZipFilePatches(Path.of("/tmp/streams_shader_audit/makeup.zip"), "shaders/lib/water.glsl", "synota_flow_xz");
    }

    private static void assertZipFilePatches(Path zipPath, String entryName, String expectedToken) throws IOException {
        if (!Files.exists(zipPath)) {
            return;
        }
        try (ZipFile zf = new ZipFile(zipPath.toFile())) {
            ZipEntry entry = zf.getEntry(entryName);
            assertNotNull(entry, "Missing " + entryName + " in " + zipPath);
            String original = new String(zf.getInputStream(entry).readAllBytes(), StandardCharsets.UTF_8);
            String patched = StreamsShaderCompat.patchShaderSource(Path.of("/" + entryName), original);
            assertNotSame(original, patched, "Patch did not apply to " + entryName + " in " + zipPath);
            assertTrue(patched.contains(expectedToken), "Patched " + entryName + " missing " + expectedToken);
            assertEquals(countPreprocessorDelta(original), countPreprocessorDelta(patched),
                    "Unbalanced #if/#endif after patching " + entryName);
            assertEquals(countBraceDelta(original), countBraceDelta(patched),
                    "Unbalanced braces after patching " + entryName);
        }
    }

    private static int countPreprocessorDelta(String glsl) {
        int depth = 0;
        for (String line : glsl.replace("\r\n", "\n").split("\n")) {
            String t = line.trim();
            if (t.startsWith("#if ") || t.startsWith("#ifdef ") || t.startsWith("#ifndef ")) {
                depth++;
            } else if (t.startsWith("#endif")) {
                depth--;
            }
        }
        return depth;
    }

    private static int countBraceDelta(String glsl) {
        int depth = 0;
        for (int i = 0; i < glsl.length(); i++) {
            char c = glsl.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
            }
        }
        return depth;
    }
}
