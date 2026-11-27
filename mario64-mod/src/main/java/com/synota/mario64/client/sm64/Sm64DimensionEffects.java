package com.synota.mario64.client.sm64;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.dimension.Sm64Dimension;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.minecraftforge.client.event.RenderBlockScreenEffectEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/**
 * Custom DimensionSpecialEffects & Fog Overrides for mario64_dimension:mushroom_kingdom:
 *  1. Completely disables vanilla Minecraft blocky clouds (authentic 1996 SM64 skybox only!)
 *  2. Completely disables Minecraft's murky underwater fog & dark blue tint so swimming in
 *     Peach's Castle moat stays crystal-clear like real 1996 Super Mario 64!
 */
public final class Sm64DimensionEffects extends DimensionSpecialEffects {
    public Sm64DimensionEffects() {
        // Float.NaN cloud level + renderClouds returning true completely suppresses Minecraft clouds!
        super(Float.NaN, true, SkyType.NORMAL, false, false);
    }

    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 fogColor, float brightness) {
        // Constant bright N64 sky haze, never darkens to night!
        return new Vec3(0.55, 0.78, 1.0);
    }

    @Override
    public boolean isFoggyAt(int x, int z) {
        return false;
    }

    @Override
    public boolean renderClouds(
            ClientLevel level,
            int ticks,
            float partialTick,
            PoseStack poseStack,
            double camX,
            double camY,
            double camZ,
            Matrix4f projectionMatrix
    ) {
        // Returning true tells LevelRenderer we handled cloud rendering (drawing none!)
        return true;
    }

    @Mod.EventBusSubscriber(modid = Mario64Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBusRegistration {
        @SubscribeEvent
        public static void onRegisterDimensionEffects(RegisterDimensionSpecialEffectsEvent event) {
            event.register(Sm64Dimension.DIMENSION_ID, new Sm64DimensionEffects());
        }
    }

    @Mod.EventBusSubscriber(modid = Mario64Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static final class FogOverrides {
        /** Eliminates Minecraft's opaque underwater fog inside Mushroom Kingdom so the moat is crystal clear! */
        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public static void onRenderFog(ViewportEvent.RenderFog event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || !Sm64Dimension.isMushroomKingdom(mc.level)) {
                return;
            }
            Camera cam = event.getCamera();
            if (cam.getFluidInCamera() == FogType.WATER) {
                event.setNearPlaneDistance(256.0f);
                event.setFarPlaneDistance(512.0f);
                RenderSystem.setShaderFogStart(256.0f);
                RenderSystem.setShaderFogEnd(512.0f);
                event.setCanceled(true);
            }
        }

        /** Keeps clear light N64 aquatic color instead of murky dark Minecraft underwater fog! */
        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public static void onComputeFogColor(ViewportEvent.ComputeFogColor event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || !Sm64Dimension.isMushroomKingdom(mc.level)) {
                return;
            }
            if (event.getCamera().getFluidInCamera() == FogType.WATER) {
                event.setRed(0.32f);
                event.setGreen(0.68f);
                event.setBlue(0.95f);
            }
        }

        /** Also hides Minecraft's murky underwater texture tint overlay when Mario swims in the moat! */
        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public static void onBlockScreenOverlay(RenderBlockScreenEffectEvent event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && Sm64Dimension.isMushroomKingdom(mc.level)
                    && event.getOverlayType() == RenderBlockScreenEffectEvent.OverlayType.WATER) {
                event.setCanceled(true);
            }
        }
    }
}
