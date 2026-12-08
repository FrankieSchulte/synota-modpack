package com.synota.core.perf;

import com.synota.core.client.SynotaSettingsMigration;
import com.synota.core.client.graphics.StreamsShaderCompat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ServerPerfAndPhotonShadowTest {

    @Test
    void caelusFastPathSkipsIdleMobsAndAllowsCleanupTickAfterUnequip() {
        // Players always run Caelus tick
        assertFalse(SynotaEntityTickFastPath.decideCaelusSkip(true, true, false));
        // Idle non-player mob with empty chest and no prior chest skips in O(1)
        assertTrue(SynotaEntityTickFastPath.decideCaelusSkip(false, true, false));
        // Non-player mob wearing chest item runs Caelus
        assertFalse(SynotaEntityTickFastPath.decideCaelusSkip(false, false, false));
        // Non-player mob that just unequipped chest item gets one cleanup tick
        assertFalse(SynotaEntityTickFastPath.decideCaelusSkip(false, true, true));
    }

    @Test
    void artifactsFastPathSkipsIdleMobsAndAllowsCleanupTickAfterUnequip() {
        assertFalse(SynotaEntityTickFastPath.decideArtifactsSkip(true, true, true, false, false));
        assertTrue(SynotaEntityTickFastPath.decideArtifactsSkip(false, true, true, false, false));
        assertFalse(SynotaEntityTickFastPath.decideArtifactsSkip(false, false, true, false, false));
        assertFalse(SynotaEntityTickFastPath.decideArtifactsSkip(false, true, false, false, false));
        assertFalse(SynotaEntityTickFastPath.decideArtifactsSkip(false, true, true, true, false));
        assertFalse(SynotaEntityTickFastPath.decideArtifactsSkip(false, true, true, false, true));
    }

    @Test
    void photonPcssPatchFreezesDitherEnforcesSampleFloorAndTightensFoliagePenumbra() {
        String samplePcss = String.join("\n",
                "    int step_count",
                "        = int(SHADOW_PCF_STEPS_MIN + SHADOW_PCF_STEPS_SCALE * filter_scale);",
                "    step_count = min(step_count, SHADOW_PCF_STEPS_MAX);",
                "    float dither = texelFetch(noisetex, ivec2(gl_FragCoord.xy) & 511, 0).b;",
                "    dither = r1(frameCounter, dither);",
                "#ifdef SHADOW_VPS",
                "    float penumbra_size = 0.0;",
                "#else",
                "    float penumbra_size",
                "        = sqrt(0.5) * shadow_map_pixel_size * SHADOW_PENUMBRA_SCALE;",
                "",
                "    // Increase blur radius to approximate subsurface scattering",
                "    penumbra_size *= 1.0 + 7.0 * sss_amount;",
                "#endif"
        );

        String patched = StreamsShaderCompat.patchShaderSourceByPath(
                "/shaders/include/lighting/shadows/pcss.glsl",
                samplePcss
        );
        assertNotEquals(samplePcss, patched);
        assertTrue(patched.contains("synota_no_taa_flicker"));
        assertTrue(patched.contains("step_count = max(step_count, 12);"));
        assertTrue(patched.contains("if (NoL < 1e-3 && sss_amount <= eps)"));
        assertTrue(patched.contains("penumbra_size *= 1.0 + 2.0 * sss_amount;"));
    }

    @Test
    void migrationV16ReEnablesCleanPhotonPcfShadows(@TempDir Path tmp) throws Exception {
        Path photonTxt = tmp.resolve("photon_v1.4.zip.txt");
        Files.writeString(photonTxt, String.join("\n",
                "SHADOW_PCF=false",
                "SHADOW_VPS=false",
                "SHADOW_SSRT=false",
                "TAA=false"
        ) + "\n", StandardCharsets.UTF_8);

        assertTrue(SynotaSettingsMigration.migratePhotonShadowsV16(photonTxt));
        String updated = Files.readString(photonTxt, StandardCharsets.UTF_8);
        assertTrue(updated.contains("SHADOW_PCF=true"));
        assertTrue(updated.contains("SHADOW_PCF_STEPS_MIN=12"));
        assertTrue(updated.contains("SHADOW_PCF_STEPS_MAX=16"));
        assertTrue(updated.contains("SHADOW_PENUMBRA_SCALE=0.8"));
        assertTrue(updated.contains("SHADOW_VPS=false"));
        assertTrue(updated.contains("TAA=false"));
    }
}
