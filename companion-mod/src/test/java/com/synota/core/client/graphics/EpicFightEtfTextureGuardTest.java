package com.synota.core.client.graphics;

import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class EpicFightEtfTextureGuardTest {

    private static byte[] fakePngHeader(int width, int height) {
        ByteBuffer buf = ByteBuffer.allocate(24);
        buf.put(new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A});
        buf.putInt(13); // IHDR length
        buf.put(new byte[]{'I', 'H', 'D', 'R'});
        buf.putInt(width);
        buf.putInt(height);
        return buf.array();
    }

    @Test
    void parsesValidPngIhdrDimensions() {
        long vanillaSkel = EpicFightEtfTextureGuard.parsePngHeaderDimensions(fakePngHeader(64, 32));
        long reimaginedSkel = EpicFightEtfTextureGuard.parsePngHeaderDimensions(fakePngHeader(128, 256));
        assertEquals(64, EpicFightEtfTextureGuard.unpackWidth(vanillaSkel));
        assertEquals(32, EpicFightEtfTextureGuard.unpackHeight(vanillaSkel));
        assertEquals(128, EpicFightEtfTextureGuard.unpackWidth(reimaginedSkel));
        assertEquals(256, EpicFightEtfTextureGuard.unpackHeight(reimaginedSkel));
        assertNotEquals(vanillaSkel, reimaginedSkel);
    }

    @Test
    void matchesIdenticalVanillaVariantDimensions() {
        long vanillaZombie = EpicFightEtfTextureGuard.parsePngHeaderDimensions(fakePngHeader(64, 64));
        long variantZombie = EpicFightEtfTextureGuard.parsePngHeaderDimensions(fakePngHeader(64, 64));
        assertEquals(vanillaZombie, variantZombie);
    }

    @Test
    void rejectsInvalidOrTruncatedHeaders() {
        assertEquals(-1L, EpicFightEtfTextureGuard.parsePngHeaderDimensions(null));
        assertEquals(-1L, EpicFightEtfTextureGuard.parsePngHeaderDimensions(new byte[10]));
        assertEquals(-1L, EpicFightEtfTextureGuard.parsePngHeaderDimensions(new byte[24]));
    }
}
