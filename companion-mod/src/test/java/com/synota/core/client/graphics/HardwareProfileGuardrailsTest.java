package com.synota.core.client.graphics;

import com.synota.core.client.HardwareGraphicsPresetManager.Preset;
import com.synota.core.client.graphics.HardwareProfile.GraphicsBudget;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HardwareProfileGuardrailsTest {

    @Test
    void hostVm115_rtx3090_24gbRam_12threads() {
        HardwareProfile p = HardwareProfile.of(
                "NVIDIA GeForce RTX 3090/PCIe/SSE2", "NVIDIA Corporation",
                false, false, 24_576L, 8_796L, 12, 24_576, "GL_NVX"
        );
        assertEquals(Preset.HIGH, p.recommendPreset());
        GraphicsBudget b = p.resolveBudget(Preset.HIGH);
        assertEquals(10, b.renderDistance());
        assertEquals(8, b.simulationDistance());
        assertEquals(1.00, b.entityDistanceScaling());
        assertEquals(3, b.sodiumChunkBuilderThreads());
        assertFalse(b.sodiumAlwaysDeferChunkUpdatesV2());
        assertFalse(b.sodiumUseAdvancedStagingBuffers());
        assertTrue(b.sodiumUseNoErrorGlContext());
        assertEquals(40.0f, b.voxySectionRenderDistance());
        assertEquals(2, b.voxyServiceThreads());
        assertTrue(b.voxyDontUseSodiumBuilderThreads());
        assertEquals(400, b.vssMaxColumnsPerSecond());
        assertTrue(b.vssIngestBackpressure());
        assertFalse(b.vssSlowStartOnJoin());
        assertEquals(8, b.irisMaxShadowRenderDistance());
        assertEquals(2048, b.shaderShadowMapResolution());
        assertEquals(128.0f, b.shaderShadowDistance());
        assertEquals(10, b.photonSsrtSteps());
        assertEquals(12, b.photonPcfMaxSteps());
        assertFalse(b.heapTooHighForHostRam());

        // Without Voxy, HIGH keeps full vanilla RD 14 / entityDist 1.25
        GraphicsBudget noVoxy = p.resolveBudget(Preset.HIGH, false);
        assertEquals(14, noVoxy.renderDistance());
        assertEquals(1.25, noVoxy.entityDistanceScaling());
    }

    @Test
    void friend1_rtx4070_32gbRam_16threads_fullHigh() {
        HardwareProfile p = HardwareProfile.of(
                "NVIDIA GeForce RTX 4070/PCIe/SSE2", "NVIDIA Corporation",
                false, false, 32_768L, 8_192L, 16, 12_288, "GL_NVX"
        );
        assertEquals(Preset.HIGH, p.recommendPreset());
        GraphicsBudget b = p.resolveBudget(Preset.HIGH);
        assertEquals(4, b.sodiumChunkBuilderThreads());
        assertEquals(48.0f, b.voxySectionRenderDistance());
        assertEquals(3, b.voxyServiceThreads());
        assertEquals(600, b.vssMaxColumnsPerSecond());
        assertFalse(b.vssSlowStartOnJoin());
        assertEquals(2048, b.shaderShadowMapResolution());
        assertEquals("Full Hardware Budget", b.guardrailSummary());
    }

    @Test
    void friend2_rx9070xt_amdOpenGlGuardrails_andAtiFreeVramFloor() {
        // Simulate GL_TEXTURE_FREE_MEMORY_ATI reporting only 9 GB currently free on a 16 GB RX 9070 XT
        HardwareProfile p = HardwareProfile.of(
                "AMD Radeon RX 9070 XT", "ATI Technologies Inc.",
                false, false, 32_768L, 8_192L, 16, 9_216, "GL_ATI"
        );
        assertTrue(p.isAmdGpu());
        assertFalse(p.isNvidiaGpu());
        assertEquals(16_384, p.vramMb());
        assertEquals("GL_ATI+Model", p.vramSource());
        assertEquals(Preset.HIGH, p.recommendPreset());

        GraphicsBudget b = p.resolveBudget(Preset.HIGH);
        assertFalse(b.sodiumUseAdvancedStagingBuffers());
        assertFalse(b.sodiumUseNoErrorGlContext());
        assertTrue(b.epicFightForceDisableComputeShader());
        assertEquals(4, b.sodiumChunkBuilderThreads());
        assertEquals(48.0f, b.voxySectionRenderDistance());
        assertEquals(3, b.voxyServiceThreads());
        assertEquals(600, b.vssMaxColumnsPerSecond());
        assertFalse(b.vssSlowStartOnJoin());
        assertEquals(2048, b.shaderShadowMapResolution());
        assertTrue(b.guardrailSummary().contains("AMD GL Safe Mode"));
    }

    @Test
    void friend3_rtx2080_8gbVram_16gbRam_dualCliffAndHeapWarning() {
        HardwareProfile p = HardwareProfile.of(
                "NVIDIA GeForce RTX 2080/PCIe/SSE2", "NVIDIA Corporation",
                false, false, 16_384L, 10_240L, 12, 8_192, "GL_NVX"
        );
        GraphicsBudget b = p.resolveBudget(Preset.HIGH);
        assertEquals(10, b.renderDistance());
        assertEquals(2, b.sodiumChunkBuilderThreads());
        assertEquals(20.0f, b.voxySectionRenderDistance());
        assertEquals(1, b.voxyServiceThreads());
        assertEquals(250, b.vssMaxColumnsPerSecond());
        assertFalse(b.vssSlowStartOnJoin());
        assertTrue(b.vssIngestBackpressure());
        assertEquals(1024, b.shaderShadowMapResolution());
        assertEquals(96.0f, b.shaderShadowDistance());
        assertEquals(8, b.photonSsrtSteps());
        assertEquals(8, b.photonPcfMaxSteps());
        assertEquals(8, b.irisMaxShadowRenderDistance());
        assertTrue(b.heapTooHighForHostRam());
        assertTrue(b.guardrailSummary().contains("16 GB RAM Cap"));
        assertTrue(b.guardrailSummary().contains("8 GB VRAM Cap"));
    }

    @Test
    void friend4_rtx3080_10gbVram_32gbRam_16threads() {
        HardwareProfile p = HardwareProfile.of(
                "NVIDIA GeForce RTX 3080/PCIe/SSE2", "NVIDIA Corporation",
                false, false, 32_768L, 8_192L, 16, 10_240, "GL_NVX"
        );
        assertEquals(Preset.HIGH, p.recommendPreset());
        GraphicsBudget b = p.resolveBudget(Preset.HIGH);
        assertEquals(4, b.sodiumChunkBuilderThreads());
        assertEquals(28.0f, b.voxySectionRenderDistance());
        assertEquals(3, b.voxyServiceThreads());
        assertEquals(600, b.vssMaxColumnsPerSecond());
        assertEquals(2048, b.shaderShadowMapResolution());
        assertTrue(b.guardrailSummary().contains("10 GB VRAM Cap"));
    }

    @Test
    void friend5_rtx3090_16gbRam_5600x_defeatsGpuPresetTrap() {
        HardwareProfile p = HardwareProfile.of(
                "NVIDIA GeForce RTX 3090/PCIe/SSE2", "NVIDIA Corporation",
                false, false, 16_384L, 7_168L, 12, 24_576, "GL_NVX"
        );
        assertEquals(Preset.HIGH, p.recommendPreset());
        GraphicsBudget b = p.resolveBudget(Preset.HIGH);
        assertEquals(10, b.renderDistance());
        assertEquals(2, b.sodiumChunkBuilderThreads());
        assertEquals(20.0f, b.voxySectionRenderDistance());
        assertEquals(1, b.voxyServiceThreads());
        assertEquals(250, b.vssMaxColumnsPerSecond());
        assertEquals(2048, b.shaderShadowMapResolution());
        assertFalse(b.heapTooHighForHostRam()); // 7 GB heap is safe on 16 GB host
    }

    @Test
    void friend6_rtx3070_8gbVram_32gbRam_12threads() {
        HardwareProfile p = HardwareProfile.of(
                "NVIDIA GeForce RTX 3070/PCIe/SSE2", "NVIDIA Corporation",
                false, false, 32_768L, 8_192L, 12, 8_192, "GL_NVX"
        );
        assertEquals(Preset.HIGH, p.recommendPreset());
        GraphicsBudget b = p.resolveBudget(Preset.HIGH);
        assertEquals(10, b.renderDistance());
        assertEquals(3, b.sodiumChunkBuilderThreads());
        assertEquals(20.0f, b.voxySectionRenderDistance());
        assertEquals(2, b.voxyServiceThreads());
        assertEquals(600, b.vssMaxColumnsPerSecond());
        assertEquals(1024, b.shaderShadowMapResolution());
        assertEquals(96.0f, b.shaderShadowDistance());
        assertEquals(8, b.photonSsrtSteps());
        assertEquals(8, b.photonPcfMaxSteps());
        assertEquals(8, b.irisMaxShadowRenderDistance());
    }

    @Test
    void vramModelFallbackDistinguishesSimilarGpuNames() {
        assertEquals(12_288, HardwareProfile.estimateVramFromModelMb("NVIDIA GeForce RTX 3080 Ti", false, 32_768L));
        assertEquals(10_240, HardwareProfile.estimateVramFromModelMb("NVIDIA GeForce RTX 3080", false, 32_768L));
        assertEquals(11_264, HardwareProfile.estimateVramFromModelMb("NVIDIA GeForce RTX 2080 Ti", false, 32_768L));
        assertEquals(8_192, HardwareProfile.estimateVramFromModelMb("NVIDIA GeForce RTX 2080", false, 32_768L));
        assertEquals(8_192, HardwareProfile.estimateVramFromModelMb("NVIDIA GeForce RTX 3060 Ti", false, 32_768L));
        assertEquals(12_288, HardwareProfile.estimateVramFromModelMb("NVIDIA GeForce RTX 3060", false, 32_768L));
        assertEquals(16_384, HardwareProfile.estimateVramFromModelMb("NVIDIA GeForce RTX 4070 Ti SUPER", false, 32_768L));
        assertEquals(12_288, HardwareProfile.estimateVramFromModelMb("NVIDIA GeForce RTX 4070", false, 32_768L));
    }

    @Test
    void vendorDetectionDoesNotFalseMatchCorporation() {
        assertFalse(HardwareProfile.detectAmd("NVIDIA Corporation", "NVIDIA GeForce RTX 3090"));
        assertTrue(HardwareProfile.detectAmd("ATI Technologies Inc.", "AMD Radeon RX 9070 XT"));
    }
}
