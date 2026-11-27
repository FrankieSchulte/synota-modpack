package com.synota.mario64.registry;

import com.synota.mario64.Mario64Mod;
import com.synota.mario64.block.ExclamationBlock;
import com.synota.mario64.block.PaintingPortalBlock;
import com.synota.mario64.block.PaintingPortalBlockEntity;
import com.synota.mario64.block.Sm64TerrainProxyBlock;
import com.synota.mario64.block.Sm64WaterProxyBlock;
import com.synota.mario64.block.StarDoorBlock;
import com.synota.mario64.block.SunCarpetBlock;
import com.synota.mario64.block.WarpPipeBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, Mario64Mod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, Mario64Mod.MOD_ID);

    public static final RegistryObject<Block> GREEN_WARP_PIPE =
            BLOCKS.register("green_warp_pipe", () -> new WarpPipeBlock(false));
    public static final RegistryObject<Block> RETURN_WARP_PIPE =
            BLOCKS.register("return_warp_pipe", () -> new WarpPipeBlock(true));
    public static final RegistryObject<Block> CASTLE_PAINTING_PORTAL =
            BLOCKS.register("castle_painting_portal", () -> new PaintingPortalBlock(false));
    public static final RegistryObject<Block> PAINTING_BOBOMB_PORTAL =
            BLOCKS.register("painting_bobomb_portal", () -> new PaintingPortalBlock(true));

    public static final RegistryObject<Block> PEACH_STAINED_GLASS =
            BLOCKS.register("peach_stained_glass", () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PINK)
                    .strength(1.5f, 6.0f)
                    .sound(SoundType.GLASS)
                    .lightLevel(s -> 11)));

    public static final RegistryObject<Block> CHECKERED_CASTLE_TILE =
            BLOCKS.register("checkered_castle_tile", () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.QUARTZ)
                    .strength(2.5f, 6.0f)
                    .sound(SoundType.STONE)));

    public static final RegistryObject<Block> SUN_CARPET =
            BLOCKS.register("sun_carpet", SunCarpetBlock::new);

    public static final RegistryObject<Block> STAR_DOOR =
            BLOCKS.register("star_door", StarDoorBlock::new);

    public static final RegistryObject<Block> EXCLAMATION_BLOCK =
            BLOCKS.register("exclamation_block", ExclamationBlock::new);

    public static final RegistryObject<Block> COURSE_WARP_PAD =
            BLOCKS.register("course_warp_pad", () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .strength(3.0f, 9.0f)
                    .sound(SoundType.STONE)
                    .lightLevel(s -> 4)));

    public static final RegistryObject<Block> SM64_TERRAIN_PROXY =
            BLOCKS.register("sm64_terrain_proxy", Sm64TerrainProxyBlock::new);
    public static final RegistryObject<Block> SM64_WATER_PROXY =
            BLOCKS.register("sm64_water_proxy", Sm64WaterProxyBlock::new);

    @SuppressWarnings("ConstantConditions")
    public static final RegistryObject<BlockEntityType<PaintingPortalBlockEntity>> PAINTING_PORTAL_BE =
            BLOCK_ENTITIES.register("painting_portal", () -> BlockEntityType.Builder.of(
                    PaintingPortalBlockEntity::new,
                    CASTLE_PAINTING_PORTAL.get(),
                    PAINTING_BOBOMB_PORTAL.get()
            ).build(null));

    private ModBlocks() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        BLOCK_ENTITIES.register(bus);
    }
}
