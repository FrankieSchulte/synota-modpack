package com.synota.mario64.registry;

import com.synota.mario64.Mario64Mod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Consumer;

/**
 * Invisible #minecraft:water-tagged fluid filling Peach's Castle Moat so Retro64's
 * Utils.findWaterLevel() natively activates authentic 1996 libsm64 swimming, diving,
 * and breaststroke while our smooth animated 3D N64 moat water mesh handles all visuals!
 */
public final class ModFluids {
    private static final ResourceLocation TRANSPARENT_TEX =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "block/sm64_transparent");

    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, Mario64Mod.MOD_ID);
    public static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(ForgeRegistries.FLUIDS, Mario64Mod.MOD_ID);

    public static final RegistryObject<FluidType> SM64_WATER_TYPE = FLUID_TYPES.register("sm64_water", () ->
            new FluidType(FluidType.Properties.create()
                    .canSwim(true)
                    .canDrown(false)
                    .supportsBoating(false)
                    .density(1000)
                    .viscosity(1000)) {
                @Override
                public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                    consumer.accept(new IClientFluidTypeExtensions() {
                        @Override
                        public ResourceLocation getStillTexture() {
                            return TRANSPARENT_TEX;
                        }

                        @Override
                        public ResourceLocation getFlowingTexture() {
                            return TRANSPARENT_TEX;
                        }

                        @Override
                        public int getTintColor() {
                            return 0x00FFFFFF;
                        }
                    });
                }
            });

    public static final RegistryObject<FlowingFluid> SM64_WATER =
            FLUIDS.register("sm64_water", () -> new ForgeFlowingFluid.Source(fluidProps()));
    public static final RegistryObject<FlowingFluid> SM64_WATER_FLOWING =
            FLUIDS.register("sm64_water_flowing", () -> new ForgeFlowingFluid.Flowing(fluidProps()));

    private static ForgeFlowingFluid.Properties fluidProps() {
        return new ForgeFlowingFluid.Properties(SM64_WATER_TYPE, SM64_WATER, SM64_WATER_FLOWING)
                .slopeFindDistance(1)
                .levelDecreasePerBlock(8);
    }

    private ModFluids() {}

    public static void register(IEventBus bus) {
        FLUID_TYPES.register(bus);
        FLUIDS.register(bus);
    }
}
