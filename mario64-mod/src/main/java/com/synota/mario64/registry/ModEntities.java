package com.synota.mario64.registry;

import com.synota.mario64.Mario64Mod;
import com.synota.mario64.entity.BlueCoinSwitchEntity;
import com.synota.mario64.entity.BlueFishEntity;
import com.synota.mario64.entity.BobOmbBuddyEntity;
import com.synota.mario64.entity.BobOmbEntity;
import com.synota.mario64.entity.BowlingBallEntity;
import com.synota.mario64.entity.CapSwitchEntity;
import com.synota.mario64.entity.ChainChompEntity;
import com.synota.mario64.entity.ChainChompGateEntity;
import com.synota.mario64.entity.CheckerboardPlatformEntity;
import com.synota.mario64.entity.CoinEntity;
import com.synota.mario64.entity.GoombaEntity;
import com.synota.mario64.entity.KingBobOmbEntity;
import com.synota.mario64.entity.KoopaFlagEntity;
import com.synota.mario64.entity.KoopaQuickEntity;
import com.synota.mario64.entity.LaunchCannonEntity;
import com.synota.mario64.entity.PowerStarEntity;
import com.synota.mario64.entity.SeesawPlatformEntity;
import com.synota.mario64.entity.SkyCoinRingEntity;
import com.synota.mario64.entity.Sm64DoorEntity;
import com.synota.mario64.entity.ToadEntity;
import com.synota.mario64.entity.WaterBombEntity;
import com.synota.mario64.entity.WoodenPostEntity;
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

    public static final RegistryObject<EntityType<CheckerboardPlatformEntity>> CHECKERBOARD_PLATFORM = ENTITIES.register("checkerboard_platform", () ->
            EntityType.Builder.of(CheckerboardPlatformEntity::new, MobCategory.MISC)
                    .sized(3.2f, 0.8f)
                    .clientTrackingRange(16)
                    .updateInterval(2)
                    .build("checkerboard_platform"));

    public static final RegistryObject<EntityType<SeesawPlatformEntity>> SEESAW_PLATFORM = ENTITIES.register("seesaw_platform", () ->
            EntityType.Builder.of(SeesawPlatformEntity::new, MobCategory.MISC)
                    .sized(3.2f, 1.0f)
                    .clientTrackingRange(16)
                    .updateInterval(1)
                    .build("seesaw_platform"));

    public static final RegistryObject<EntityType<ChainChompGateEntity>> CHAIN_CHOMP_GATE = ENTITIES.register("chain_chomp_gate", () ->
            EntityType.Builder.of(ChainChompGateEntity::new, MobCategory.MISC)
                    .sized(4.5f, 5.8f)
                    .clientTrackingRange(16)
                    .updateInterval(2)
                    .build("chain_chomp_gate"));

    public static final RegistryObject<EntityType<BlueFishEntity>> BLUE_FISH = ENTITIES.register("blue_fish", () ->
            EntityType.Builder.of(BlueFishEntity::new, MobCategory.WATER_AMBIENT)
                    .sized(0.75f, 0.55f)
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build("blue_fish"));

    public static final RegistryObject<EntityType<Sm64DoorEntity>> SM64_DOOR = ENTITIES.register("sm64_door", () ->
            EntityType.Builder.of(Sm64DoorEntity::new, MobCategory.MISC)
                    .sized(1.45f, 2.35f)
                    .clientTrackingRange(14)
                    .updateInterval(1)
                    .build("sm64_door"));

    public static final RegistryObject<EntityType<BowlingBallEntity>> BOWLING_BALL = ENTITIES.register("bowling_ball", () ->
            EntityType.Builder.of(BowlingBallEntity::new, MobCategory.MISC)
                    .sized(1.85f, 1.85f)
                    .clientTrackingRange(16)
                    .updateInterval(1)
                    .build("bowling_ball"));

    public static final RegistryObject<EntityType<BobOmbBuddyEntity>> BOBOMB_BUDDY = ENTITIES.register("bobomb_buddy", () ->
            EntityType.Builder.of(BobOmbBuddyEntity::new, MobCategory.CREATURE)
                    .sized(0.75f, 0.85f)
                    .clientTrackingRange(12)
                    .updateInterval(3)
                    .build("bobomb_buddy"));

    public static final RegistryObject<EntityType<SkyCoinRingEntity>> SKY_COIN_RING = ENTITIES.register("sky_coin_ring", () ->
            EntityType.Builder.of(SkyCoinRingEntity::new, MobCategory.MISC)
                    .sized(3.8f, 3.8f)
                    .clientTrackingRange(20)
                    .updateInterval(4)
                    .build("sky_coin_ring"));

    public static final RegistryObject<EntityType<ToadEntity>> TOAD = ENTITIES.register("toad", () ->
            EntityType.Builder.of(ToadEntity::new, MobCategory.CREATURE)
                    .sized(0.75f, 1.05f)
                    .clientTrackingRange(12)
                    .updateInterval(3)
                    .build("toad"));

    public static final RegistryObject<EntityType<CapSwitchEntity>> CAP_SWITCH = ENTITIES.register("cap_switch", () ->
            EntityType.Builder.of(CapSwitchEntity::new, MobCategory.MISC)
                    .sized(2.4f, 1.2f)
                    .clientTrackingRange(16)
                    .updateInterval(2)
                    .build("cap_switch"));

    public static final RegistryObject<EntityType<WoodenPostEntity>> WOODEN_POST = ENTITIES.register("wooden_post", () ->
            EntityType.Builder.of(WoodenPostEntity::new, MobCategory.MISC)
                    .sized(0.85f, 2.2f)
                    .clientTrackingRange(12)
                    .updateInterval(2)
                    .build("wooden_post"));

    public static final RegistryObject<EntityType<WaterBombEntity>> WATER_BOMB = ENTITIES.register("water_bomb", () ->
            EntityType.Builder.of(WaterBombEntity::new, MobCategory.MISC)
                    .sized(1.4f, 1.4f)
                    .clientTrackingRange(18)
                    .updateInterval(1)
                    .build("water_bomb"));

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
