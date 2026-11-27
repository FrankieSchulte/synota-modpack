package com.synota.mario64.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * Glowing Sun Carpet inset in Peach's Castle Grand Lobby.
 * Standing on this block and looking straight up into the ceiling light grants a secret Power Star!
 */
public class SunCarpetBlock extends Block {
    public SunCarpetBlock() {
        super(BlockBehaviour.Properties.of()
                .mapColor(MapColor.GOLD)
                .strength(2.0f, 6.0f)
                .sound(SoundType.WOOL)
                .lightLevel(s -> 9));
    }
}
