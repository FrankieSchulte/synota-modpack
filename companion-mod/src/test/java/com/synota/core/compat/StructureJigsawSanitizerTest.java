package com.synota.core.compat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StructureJigsawSanitizerTest {

    @Test
    void extractsBlockIdFromPlainAndStatefulFinalStates() {
        assertEquals(
                "twilightforest:bamboo_banister",
                StructureJigsawSanitizer.extractBlockId("twilightforest:bamboo_banister[extended=false,facing=west,shape=tall]")
        );
        assertEquals(
                "minecraft:air",
                StructureJigsawSanitizer.extractBlockId("minecraft:air")
        );
        assertEquals(
                "minecraft:chest",
                StructureJigsawSanitizer.extractBlockId("minecraft:chest[facing=north]{LootTable:\"minecraft:chests/simple_dungeon\"}")
        );
        assertEquals(
                "minecraft:spawner",
                StructureJigsawSanitizer.extractBlockId("minecraft:spawner{SpawnData:{}}")
        );
    }

    @Test
    void rejectsBlankAndMalformedFinalStates() {
        assertNull(StructureJigsawSanitizer.extractBlockId(null));
        assertNull(StructureJigsawSanitizer.extractBlockId(""));
        assertNull(StructureJigsawSanitizer.extractBlockId("   "));
        assertNull(StructureJigsawSanitizer.extractBlockId("[facing=north]"));
        assertNull(StructureJigsawSanitizer.extractBlockId("{id:\"minecraft:chest\"}"));
    }

    @Test
    void detectsPropertiesAndInlineNbt() {
        assertFalse(StructureJigsawSanitizer.hasPropertiesOrNbt(null));
        assertFalse(StructureJigsawSanitizer.hasPropertiesOrNbt("minecraft:air"));
        assertTrue(StructureJigsawSanitizer.hasPropertiesOrNbt("minecraft:oak_stairs[facing=east]"));
        assertTrue(StructureJigsawSanitizer.hasPropertiesOrNbt("minecraft:chest{Items:[]}"));
    }
}
