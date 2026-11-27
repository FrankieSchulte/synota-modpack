package com.synota.mario64.registry;

import com.synota.mario64.Mario64Mod;
import com.synota.mario64.entity.BlueCoinSwitchEntity;
import com.synota.mario64.entity.BobOmbEntity;
import com.synota.mario64.entity.ChainChompEntity;
import com.synota.mario64.entity.CoinEntity;
import com.synota.mario64.entity.GoombaEntity;
import com.synota.mario64.entity.KingBobOmbEntity;
import com.synota.mario64.entity.KoopaFlagEntity;
import com.synota.mario64.entity.KoopaQuickEntity;
import com.synota.mario64.entity.LaunchCannonEntity;
import com.synota.mario64.entity.PowerStarEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = Mario64Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Mario64Mod.MOD_ID);

    public static final RegistryObject<EntityType<PowerStarEntity>> POWER_STAR = ENTITIES.register("power_star", () ->
            EntityType.Builder.of(PowerStarEntity::new, MobCategory.MISC)
                    .sized(0.95f, 0.95f)
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build("power_star"));

    public static final RegistryObject<EntityType<CoinEntity>> YELLOW_COIN = ENTITIES.register("yellow_coin", () ->
            EntityType.Builder.of(CoinEntity::new, MobCategory.MISC)
                    .sized(0.6f, 0.7f)
                    .clientTrackingRange(8)
                    .updateInterval(3)
                    .build("yellow_coin"));

    public static final RegistryObject<EntityType<CoinEntity>> RED_COIN = ENTITIES.register("red_coin", () ->
            EntityType.Builder.of(CoinEntity::new, MobCategory.MISC)
                    .sized(0.65f, 0.75f)
                    .clientTrackingRange(10)
                    .updateInterval(3)
                    .build("red_coin"));

    public static final RegistryObject<EntityType<CoinEntity>> BLUE_COIN = ENTITIES.register("blue_coin", () ->
            EntityType.Builder.of(CoinEntity::new, MobCategory.MISC)
                    .sized(0.75f, 0.85f)
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build("blue_coin"));

    public static final RegistryObject<EntityType<BlueCoinSwitchEntity>> BLUE_COIN_SWITCH = ENTITIES.register("blue_coin_switch", () ->
            EntityType.Builder.of(BlueCoinSwitchEntity::new, MobCategory.MISC)
                    .sized(1.1f, 0.75f)
                    .clientTrackingRange(10)
                    .updateInterval(3)
                    .build("blue_coin_switch"));

    public static final RegistryObject<EntityType<KoopaQuickEntity>> KOOPA_QUICK = ENTITIES.register("koopa_quick", () ->
            EntityType.Builder.of(KoopaQuickEntity::new, MobCategory.CREATURE)
                    .sized(1.45f, 2.25f)
                    .clientTrackingRange(14)
                    .updateInterval(2)
                    .build("koopa_quick"));

    public static final RegistryObject<EntityType<KoopaFlagEntity>> KOOPA_FLAG = ENTITIES.register("koopa_flag", () ->
            EntityType.Builder.of(KoopaFlagEntity::new, MobCategory.MISC)
                    .sized(0.8f, 3.6f)
                    .clientTrackingRange(16)
                    .updateInterval(10)
                    .build("koopa_flag"));

    public static final RegistryObject<EntityType<GoombaEntity>> GOOMBA = ENTITIES.register("goomba", () ->
            EntityType.Builder.of(GoombaEntity::new, MobCategory.MONSTER)
                    .sized(0.75f, 0.85f)
                    .clientTrackingRange(8)
                    .build("goomba"));

    public static final RegistryObject<EntityType<BobOmbEntity>> BOB_OMB = ENTITIES.register("bob_omb", () ->
            EntityType.Builder.of(BobOmbEntity::new, MobCategory.MONSTER)
                    .sized(0.75f, 0.85f)
                    .clientTrackingRange(8)
                    .build("bob_omb"));

    public static final RegistryObject<EntityType<ChainChompEntity>> CHAIN_CHOMP = ENTITIES.register("chain_chomp", () ->
            EntityType.Builder.of(ChainChompEntity::new, MobCategory.MONSTER)
                    .sized(1.55f, 1.55f)
                    .clientTrackingRange(10)
                    .build("chain_chomp"));

    public static final RegistryObject<EntityType<KingBobOmbEntity>> KING_BOB_OMB = ENTITIES.register("king_bob_omb", () ->
            EntityType.Builder.of(KingBobOmbEntity::new, MobCategory.MONSTER)
                    .sized(1.85f, 2.35f)
                    .clientTrackingRange(12)
                    .build("king_bob_omb"));

    public static final RegistryObject<EntityType<LaunchCannonEntity>> LAUNCH_CANNON = ENTITIES.register("launch_cannon", () ->
            EntityType.Builder.of(LaunchCannonEntity::new, MobCategory.MISC)
                    .sized(1.25f, 1.25f)
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build("launch_cannon"));

    private ModEntities() {}

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
    }

    @SubscribeEvent
    public static void onEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(GOOMBA.get(), GoombaEntity.createAttributes().build());
        event.put(BOB_OMB.get(), BobOmbEntity.createAttributes().build());
        event.put(CHAIN_CHOMP.get(), ChainChompEntity.createAttributes().build());
        event.put(KING_BOB_OMB.get(), KingBobOmbEntity.createAttributes().build());
        event.put(KOOPA_QUICK.get(), KoopaQuickEntity.createAttributes().build());
    }
}
