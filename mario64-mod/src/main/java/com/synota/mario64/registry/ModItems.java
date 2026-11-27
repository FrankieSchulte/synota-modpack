package com.synota.mario64.registry;

import com.synota.mario64.Mario64Mod;
import com.synota.mario64.item.PlumbersCapItem;
import com.synota.mario64.item.PowerStarTrophyItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, Mario64Mod.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Mario64Mod.MOD_ID);

    // Keepsake items
    public static final RegistryObject<Item> POWER_STAR_TROPHY =
            ITEMS.register("power_star_trophy", PowerStarTrophyItem::new);
    public static final RegistryObject<Item> PLUMBERS_CAP =
            ITEMS.register("plumbers_cap", PlumbersCapItem::new);

    // Block items
    public static final RegistryObject<Item> GREEN_WARP_PIPE = blockItem("green_warp_pipe", ModBlocks.GREEN_WARP_PIPE);
    public static final RegistryObject<Item> RETURN_WARP_PIPE = blockItem("return_warp_pipe", ModBlocks.RETURN_WARP_PIPE);
    public static final RegistryObject<Item> CASTLE_PAINTING_PORTAL = blockItem("castle_painting_portal", ModBlocks.CASTLE_PAINTING_PORTAL);
    public static final RegistryObject<Item> PAINTING_BOBOMB_PORTAL = blockItem("painting_bobomb_portal", ModBlocks.PAINTING_BOBOMB_PORTAL);
    public static final RegistryObject<Item> PEACH_STAINED_GLASS = blockItem("peach_stained_glass", ModBlocks.PEACH_STAINED_GLASS);
    public static final RegistryObject<Item> CHECKERED_CASTLE_TILE = blockItem("checkered_castle_tile", ModBlocks.CHECKERED_CASTLE_TILE);
    public static final RegistryObject<Item> SUN_CARPET = blockItem("sun_carpet", ModBlocks.SUN_CARPET);
    public static final RegistryObject<Item> STAR_DOOR = blockItem("star_door", ModBlocks.STAR_DOOR);
    public static final RegistryObject<Item> EXCLAMATION_BLOCK = blockItem("exclamation_block", ModBlocks.EXCLAMATION_BLOCK);
    public static final RegistryObject<Item> COURSE_WARP_PAD = blockItem("course_warp_pad", ModBlocks.COURSE_WARP_PAD);

    public static final RegistryObject<CreativeModeTab> MARIO64_TAB = TABS.register("mario64_tab", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.mario64_dimension"))
                    .icon(() -> new ItemStack(POWER_STAR_TROPHY.get()))
                    .displayItems((params, output) -> {
                        output.accept(GREEN_WARP_PIPE.get());
                        output.accept(RETURN_WARP_PIPE.get());
                        output.accept(CASTLE_PAINTING_PORTAL.get());
                        output.accept(PAINTING_BOBOMB_PORTAL.get());
                        output.accept(POWER_STAR_TROPHY.get());
                        output.accept(PLUMBERS_CAP.get());
                        output.accept(PEACH_STAINED_GLASS.get());
                        output.accept(CHECKERED_CASTLE_TILE.get());
                        output.accept(SUN_CARPET.get());
                        output.accept(STAR_DOOR.get());
                        output.accept(EXCLAMATION_BLOCK.get());
                        output.accept(COURSE_WARP_PAD.get());
                    })
                    .build()
    );

    private ModItems() {}

    private static RegistryObject<Item> blockItem(String name, RegistryObject<Block> block) {
        return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        TABS.register(bus);
    }
}
