package com.synota.oracle.registry;

import com.synota.oracle.SynotaOracle;
import com.synota.oracle.entity.VerityEntity;
import com.synota.oracle.item.VerityOrbItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Forge DeferredRegisters for Verity's physical 3D sphere entity ({@code synota_oracle:verity})
 * and pocketable orb item ({@code synota_oracle:verity_orb}).
 */
public final class VerityRegistry {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, SynotaOracle.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, SynotaOracle.MOD_ID);

    public static final RegistryObject<EntityType<VerityEntity>> VERITY_ENTITY = ENTITIES.register(
            "verity",
            () -> EntityType.Builder.<VerityEntity>of(VerityEntity::new, MobCategory.MISC)
                    .sized(0.56f, 0.56f)
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .fireImmune()
                    .build(ResourceLocation.fromNamespaceAndPath(SynotaOracle.MOD_ID, "verity").toString())
    );

    public static final RegistryObject<Item> VERITY_ORB = ITEMS.register(
            "verity_orb",
            () -> new VerityOrbItem(new Item.Properties().stacksTo(1).fireResistant())
    );

    private VerityRegistry() {}

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(VerityRegistry::onEntityAttributes);
        modBus.addListener(VerityRegistry::onBuildCreativeTab);
    }

    private static void onEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(VERITY_ENTITY.get(), VerityEntity.createAttributes().build());
    }

    private static void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(VERITY_ORB);
        }
    }
}
