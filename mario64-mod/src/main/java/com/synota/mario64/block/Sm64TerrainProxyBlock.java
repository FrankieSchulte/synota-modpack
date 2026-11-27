package com.synota.mario64.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/**
 * Invisible collision proxy placed beneath walkable 1:1 N64 floor triangles.
 * Tagged in #retro64:collision/intangible so Retro64's libsm64 completely ignores it
 * (colliding ONLY with smooth 1:1 sloped N64 triangles!) while Minecraft mobs, servers,
 * and non-Retro64 fallback players have rock-solid terrain underneath.
 */
public class Sm64TerrainProxyBlock extends Block {
    public Sm64TerrainProxyBlock() {
        super(BlockBehaviour.Properties.of()
                .mapColor(MapColor.NONE)
                .strength(-1.0f, 3600000.0f)
                .sound(SoundType.GRASS)
                .noOcclusion()
                .noLootTable());
    }

    @Override
    @SuppressWarnings("deprecation")
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0f;
    }
}
