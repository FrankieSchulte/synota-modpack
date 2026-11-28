package com.synota.mario64.client;

import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.model.BobOmbModel;
import com.synota.mario64.client.model.ChainChompModel;
import com.synota.mario64.client.model.CoinModel;
import com.synota.mario64.client.model.GoombaModel;
import com.synota.mario64.client.model.KingBobOmbModel;
import com.synota.mario64.client.model.LaunchCannonModel;
import com.synota.mario64.client.model.PowerStarModel;
import com.synota.mario64.client.render.BlueCoinSwitchRenderer;
import com.synota.mario64.client.render.BlueFishRenderer;
import com.synota.mario64.client.render.BobOmbBuddyRenderer;
import com.synota.mario64.client.render.BobOmbRenderer;
import com.synota.mario64.client.render.BowlingBallRenderer;
import com.synota.mario64.client.render.CapSwitchRenderer;
import com.synota.mario64.client.render.ChainChompGateRenderer;
import com.synota.mario64.client.render.ChainChompRenderer;
import com.synota.mario64.client.render.CheckerboardPlatformRenderer;
import com.synota.mario64.client.render.CoinRenderer;
import com.synota.mario64.client.render.GoombaRenderer;
import com.synota.mario64.client.render.KingBobOmbRenderer;
import com.synota.mario64.client.render.KoopaFlagRenderer;
import com.synota.mario64.client.render.KoopaQuickRenderer;
import com.synota.mario64.client.render.LaunchCannonRenderer;
import com.synota.mario64.client.render.PaintingPortalRenderer;
import com.synota.mario64.client.render.PowerStarRenderer;
import com.synota.mario64.client.render.SeesawPlatformRenderer;
import com.synota.mario64.client.render.SkyCoinRingRenderer;
import com.synota.mario64.client.render.Sm64DoorRenderer;
import com.synota.mario64.client.render.ToadRenderer;
import com.synota.mario64.client.render.WaterBombRenderer;
import com.synota.mario64.client.render.WoodenPostRenderer;
import com.synota.mario64.registry.ModBlocks;
import com.synota.mario64.registry.ModEntities;
import com.synota.mario64.registry.ModFluids;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Pure Forge client renderer registration (ZERO mixins — 100% Embeddium, Oculus & Epic Fight safe!).
 */
@Mod.EventBusSubscriber(modid = Mario64Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void onRegisterLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(PowerStarModel.LAYER_LOCATION, PowerStarModel::createBodyLayer);
        event.registerLayerDefinition(CoinModel.LAYER_LOCATION, CoinModel::createBodyLayer);
        event.registerLayerDefinition(GoombaModel.LAYER_LOCATION, GoombaModel::createBodyLayer);
        event.registerLayerDefinition(BobOmbModel.LAYER_LOCATION, BobOmbModel::createBodyLayer);
        event.registerLayerDefinition(ChainChompModel.LAYER_LOCATION, ChainChompModel::createBodyLayer);
        event.registerLayerDefinition(KingBobOmbModel.LAYER_LOCATION, KingBobOmbModel::createBodyLayer);
        event.registerLayerDefinition(LaunchCannonModel.LAYER_LOCATION, LaunchCannonModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.POWER_STAR.get(), PowerStarRenderer::new);
        event.registerEntityRenderer(ModEntities.YELLOW_COIN.get(), CoinRenderer::new);
        event.registerEntityRenderer(ModEntities.RED_COIN.get(), CoinRenderer::new);
        event.registerEntityRenderer(ModEntities.BLUE_COIN.get(), CoinRenderer::new);
        event.registerEntityRenderer(ModEntities.BLUE_COIN_SWITCH.get(), BlueCoinSwitchRenderer::new);
        event.registerEntityRenderer(ModEntities.KOOPA_QUICK.get(), KoopaQuickRenderer::new);
        event.registerEntityRenderer(ModEntities.KOOPA_FLAG.get(), KoopaFlagRenderer::new);
        event.registerEntityRenderer(ModEntities.GOOMBA.get(), GoombaRenderer::new);
        event.registerEntityRenderer(ModEntities.BOB_OMB.get(), BobOmbRenderer::new);
        event.registerEntityRenderer(ModEntities.CHAIN_CHOMP.get(), ChainChompRenderer::new);
        event.registerEntityRenderer(ModEntities.KING_BOB_OMB.get(), KingBobOmbRenderer::new);
        event.registerEntityRenderer(ModEntities.LAUNCH_CANNON.get(), LaunchCannonRenderer::new);
        event.registerEntityRenderer(ModEntities.CHECKERBOARD_PLATFORM.get(), CheckerboardPlatformRenderer::new);
        event.registerEntityRenderer(ModEntities.SEESAW_PLATFORM.get(), SeesawPlatformRenderer::new);
        event.registerEntityRenderer(ModEntities.CHAIN_CHOMP_GATE.get(), ChainChompGateRenderer::new);
        event.registerEntityRenderer(ModEntities.BLUE_FISH.get(), BlueFishRenderer::new);
        event.registerEntityRenderer(ModEntities.SM64_DOOR.get(), Sm64DoorRenderer::new);
        event.registerEntityRenderer(ModEntities.BOWLING_BALL.get(), BowlingBallRenderer::new);
        event.registerEntityRenderer(ModEntities.BOBOMB_BUDDY.get(), BobOmbBuddyRenderer::new);
        event.registerEntityRenderer(ModEntities.SKY_COIN_RING.get(), SkyCoinRingRenderer::new);
        event.registerEntityRenderer(ModEntities.TOAD.get(), ToadRenderer::new);
        event.registerEntityRenderer(ModEntities.CAP_SWITCH.get(), CapSwitchRenderer::new);
        event.registerEntityRenderer(ModEntities.WOODEN_POST.get(), WoodenPostRenderer::new);
        event.registerEntityRenderer(ModEntities.WATER_BOMB.get(), WaterBombRenderer::new);

        event.registerBlockEntityRenderer(ModBlocks.PAINTING_PORTAL_BE.get(), PaintingPortalRenderer::new);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemBlockRenderTypes.setRenderLayer(ModFluids.SM64_WATER.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(ModFluids.SM64_WATER_FLOWING.get(), RenderType.translucent());
        });
    }
}
