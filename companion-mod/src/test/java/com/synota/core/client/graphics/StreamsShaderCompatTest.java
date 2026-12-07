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
    void cornerAveragingIsBitIdenticalAcrossCurvingAndStillBoundaries() {
        // 4x4 water patch:
        // Columns x=0,1: still lake (0, 0)
        // Column x=2: flowing East (1, 0)
        // Column x=3: curving South-East (0.707, 0.707)
        float[][] worldFx = {
                {0f, 0f, 1f, 0.70710678f},
                {0f, 0f, 1f, 0.70710678f},
                {0f, 0f, 1f, 0.70710678f},
                {0f, 0f, 1f, 0.70710678f},
        };
        float[][] worldFz = {
                {0f, 0f, 0f, 0.70710678f},
                {0f, 0f, 0f, 0.70710678f},
                {0f, 0f, 0f, 0.70710678f},
                {0f, 0f, 0f, 0.70710678f},
        };

        // Block (x=1, z=1) is STILL water bordering the stream at x=2
        byte[] stillFx = new byte[4], stillFz = new byte[4];
        boolean stillHasFlow = evalBlock(worldFx, worldFz, 1, 1, stillFx, stillFz);
        assertTrue(stillHasFlow, "Still block adjacent to stream must smooth-blend on its shared edge");
        assertEquals(0, stillFx[0]); // far edge (cx=0, cz=0) is calm
        assertEquals(0, stillFx[1]); // far edge (cx=0, cz=1) is calm
        assertTrue(stillFx[2] > 50); // shared edge (cx=1, cz=0) smoothly ramps to ~0.5 (64)
        assertTrue(stillFx[3] > 50); // shared edge (cx=1, cz=1) smoothly ramps to ~0.5 (64)

        // Block (x=2, z=1) is FLOWING stream block sharing edge x=2 with block (1, 1) and edge x=3 with curving block (3, 1)
        byte[] streamFx = new byte[4], streamFz = new byte[4];
        boolean streamHasFlow = evalBlock(worldFx, worldFz, 2, 1, streamFx, streamFz);
        assertTrue(streamHasFlow);

        // Shared corners between still block (1,1) [cx=1] and stream block (2,1) [cx=0] MUST be bit-identical
        assertEquals(stillFx[2], streamFx[0]);
        assertEquals(stillFz[2], streamFz[0]);
        assertEquals(stillFx[3], streamFx[1]);
        assertEquals(stillFz[3], streamFz[1]);

        // Narrow 1-block-wide stream between solid banks (non-water cells excluded from denominator)
        float[] cellFx = new float[9];
        float[] cellFz = new float[9];
        boolean[] cellWater = new boolean[9];
        // Center column (dx=0 -> gx=1) is water flowing North (0, -1); sides gx=0 and gx=2 are dirt
        for (int gz = 0; gz < 3; gz++) {
            cellWater[1 * 3 + gz] = true;
            cellFz[1 * 3 + gz] = -1.0f;
        }
        byte[] narrowFx = new byte[4], narrowFz = new byte[4];
        assertTrue(StreamsShaderCompat.averageCornersFromGrid(cellFx, cellFz, cellWater, narrowFx, narrowFz));
        for (int c = 0; c < 4; c++) {
            assertEquals(0, narrowFx[c]);
            assertEquals(-127, narrowFz[c], "1-block stream between banks must preserve full 1.0x speed");
        }
    }

    private static boolean evalBlock(float[][] wfx, float[][] wfz, int bx, int bz, byte[] outFx, byte[] outFz) {
        float[] cfx = new float[9];
        float[] cfz = new float[9];
        boolean[] cw = new boolean[9];
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int idx = (dx + 1) * 3 + (dz + 1);
                cw[idx] = true;
                cfx[idx] = wfx[bz + dz][bx + dx];
                cfz[idx] = wfz[bz + dz][bx + dx];
            }
        }
        return StreamsShaderCompat.averageCornersFromGrid(cfx, cfz, cw, outFx, outFz);
    }

    @Test
    void leavesUnrecognizedShaderPackUntouchedAndDisablesTagging() {
        String custom = "void main() { gl_FragColor = vec4(1.0); }";
        assertSame(custom, StreamsShaderCompat.patchShaderSourceByPath("/shaders/program/gbuffers_all_translucent.fsh", custom));
        assertFalse(StreamsShaderCompat.isStreamFlowTaggingEnabled());
    }

    @Test
    void verifiesRealShaderArchivesWhenPresentLocally() throws IOException {
        Path dir = Path.of("/tmp/shader_audit");
        if (!Files.isDirectory(dir)) {
            dir = Path.of("/tmp/flowmap_audit");
        }
        if (!Files.isDirectory(dir)) {
            return;
        }
        // Photon flow-map water + !TAA anti-flicker + sleek misty rain
        assertZipFilePatches(dir.resolve("photon.zip"), "shaders/program/gbuffers_all_translucent.vsh", "at_midBlock");
        assertZipFilePatches(dir.resolve("photon.zip"), "shaders/program/gbuffers_all_translucent.fsh", "synota_get_flow_water_normal");
        assertZipFilePatches(dir.resolve("photon.zip"), "shaders/program/gbuffers_all_translucent.fsh", "synota_no_taa_flicker");
        assertZipFilePatches(dir.resolve("photon.zip"), "shaders/include/surface/water_normal.glsl", "synota_flow_phases");
        assertZipFilePatches(dir.resolve("photon.zip"), "shaders/include/lighting/shadows/pcss.glsl", "synota_no_taa_flicker");
        assertZipFilePatches(dir.resolve("photon.zip"), "shaders/include/lighting/shadows/ssrt.glsl", "synota_no_taa_flicker");
        assertZipFilePatches(dir.resolve("photon.zip"), "shaders/program/c0_vl.fsh", "synota_no_taa_flicker");
        assertZipFilePatches(dir.resolve("photon.zip"), "shaders/program/d1_clouds.fsh", "synota_no_taa_flicker");
        assertZipFilePatches(dir.resolve("photon.zip"), "shaders/program/d4_deferred_shading.fsh", "synota_no_taa_flicker");
        assertZipFilePatches(dir.resolve("photon.zip"), "shaders/include/lighting/specular_lighting.glsl", "synota_no_taa_flicker");
        assertZipFilePatches(dir.resolve("photon.zip"), "shaders/program/gbuffers_weather.vsh", "synota_weather_fix");
        assertZipFilePatches(dir.resolve("photon.zip"), "shaders/program/gbuffers_weather.fsh", "synota_weather_fix");

        // Solas seamless flow-map water (VSH world-aligned TBN before viewVector, no unbounded sWind stretch)
        assertZipFilePatches(dir.resolve("solas.zip"), "shaders/programs/gbuffers_water.glsl", "at_midBlock");
        assertZipFilePatches(dir.resolve("solas.zip"), "shaders/lib/water/waterNormals.glsl", "synotaFlowLen");

        // MakeUp UltraFast seamless flow-map water (no unbounded sSpeed stretch)
        assertZipFilePatches(dir.resolve("makeup.zip"), "shaders/common/water_blocks_vertex.glsl", "at_midBlock");
        assertZipFilePatches(dir.resolve("makeup.zip"), "shaders/common/water_blocks_fragment.glsl", "SYNOTA_HAS_FLOW_XZ");
        assertZipFilePatches(dir.resolve("makeup.zip"), "shaders/lib/water.glsl", "synota_sample_makeup_waves");
        assertTrue(StreamsShaderCompat.isStreamFlowTaggingEnabled());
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
            // Idempotent when re-applied
            assertSame(patched, StreamsShaderCompat.patchShaderSource(Path.of("/" + entryName), patched));
            assertEquals(countPreprocessorDelta(original), countPreprocessorDelta(patched),
                    "Unbalanced #if/#endif after patching " + entryName);
            assertEquals(countBraceDelta(original), countBraceDelta(patched),
                    "Unbalanced braces after patching " + entryName);
            assertEquals(countParenDelta(original), countParenDelta(patched),
                    "Unbalanced parens after patching " + entryName);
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
            if (c == '{') depth++;
            else if (c == '}') depth--;
        }
        return depth;
    }

    private static int countParenDelta(String glsl) {
        int depth = 0;
        for (int i = 0; i < glsl.length(); i++) {
            char c = glsl.charAt(i);
            if (c == '(') depth++;
            else if (c == ')') depth--;
        }
        return depth;
    }
}
