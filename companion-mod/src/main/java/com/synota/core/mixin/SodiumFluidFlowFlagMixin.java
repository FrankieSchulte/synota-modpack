package com.synota.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.synota.core.client.graphics.StreamsShaderCompat;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tags flowing water top quads in Sodium's {@code DefaultFluidRenderer} (per chunk-builder worker
 * instance) by clearing Iris's {@code isFluid} vertex bit ({@code mc_Entity.y = 0}) when a
 * Synota-patched shaderpack is active.
 *
 * <p>Because Sodium already rotates top-face water UVs to align {@code +V} (tangent-space
 * bitangent) with {@code FluidState.getFlow(level, pos)}, clearing {@code mc_Entity.y} cleanly
 * signals flat flowing streams (such as Streams Reflowing rivers) across all 360 degrees —
 * including exact due-South currents — while keeping still lakes and oceans at {@code 1.0}.
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.DefaultFluidRenderer", remap = false)
public abstract class SodiumFluidFlowFlagMixin {

    @Unique
    private boolean synota$flowingWater;

    @Inject(
            method = "render(Lnet/caffeinemc/mods/sodium/client/world/LevelSlice;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/caffeinemc/mods/sodium/client/render/chunk/translucent_sorting/TranslucentGeometryCollector;Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/buffers/ChunkModelBuilder;Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/material/Material;Lnet/caffeinemc/mods/sodium/client/model/color/ColorProvider;[Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V",
            at = @At("HEAD"),
            require = 0,
            remap = false
    )
    private void synota$resetFlowingWaterHead(
            @Coerce Object level,
            BlockState blockState,
            FluidState fluidState,
            BlockPos pos,
            BlockPos offset,
            @Coerce Object collector,
            @Coerce Object builder,
            @Coerce Object material,
            @Coerce Object colorProvider,
            TextureAtlasSprite[] sprites,
            CallbackInfo ci
    ) {
        this.synota$flowingWater = false;
    }

    @Inject(
            method = "render(Lnet/caffeinemc/mods/sodium/client/world/LevelSlice;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/caffeinemc/mods/sodium/client/render/chunk/translucent_sorting/TranslucentGeometryCollector;Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/buffers/ChunkModelBuilder;Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/material/Material;Lnet/caffeinemc/mods/sodium/client/model/color/ColorProvider;[Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V",
            at = @At("RETURN"),
            require = 0,
            remap = false
    )
    private void synota$resetFlowingWaterReturn(
            @Coerce Object level,
            BlockState blockState,
            FluidState fluidState,
            BlockPos pos,
            BlockPos offset,
            @Coerce Object collector,
            @Coerce Object builder,
            @Coerce Object material,
            @Coerce Object colorProvider,
            TextureAtlasSprite[] sprites,
            CallbackInfo ci
    ) {
        this.synota$flowingWater = false;
    }

    @WrapOperation(
            method = "render(Lnet/caffeinemc/mods/sodium/client/world/LevelSlice;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/caffeinemc/mods/sodium/client/render/chunk/translucent_sorting/TranslucentGeometryCollector;Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/buffers/ChunkModelBuilder;Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/material/Material;Lnet/caffeinemc/mods/sodium/client/model/color/ColorProvider;[Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/material/FluidState;getFlow(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/Vec3;",
                    remap = false
            ),
            require = 0,
            remap = false
    )
    private Vec3 synota$captureWaterFlow(
            FluidState fluidState,
            BlockGetter level,
            BlockPos pos,
            Operation<Vec3> original
    ) {
        Vec3 flow = original.call(fluidState, level, pos);
        if (flow != null
                && StreamsShaderCompat.isStreamFlowTaggingEnabled()
                && fluidState.is(FluidTags.WATER)
                && (flow.x * flow.x + flow.z * flow.z) > 1.0e-6) {
            this.synota$flowingWater = true;
        }
        return flow;
    }

    @Inject(
            method = "writeQuad(Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/buffers/ChunkModelBuilder;Lnet/caffeinemc/mods/sodium/client/render/chunk/translucent_sorting/TranslucentGeometryCollector;Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/material/Material;Lnet/minecraft/core/BlockPos;Lnet/caffeinemc/mods/sodium/client/model/quad/ModelQuadView;Lnet/caffeinemc/mods/sodium/client/model/quad/properties/ModelQuadFacing;Z)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/caffeinemc/mods/sodium/client/model/quad/ModelQuadView;getSprite()Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;",
                    remap = false
            ),
            require = 0,
            remap = false
    )
    private void synota$markFlowingWaterQuad(
            @Coerce Object builder,
            @Coerce Object collector,
            @Coerce Object material,
            BlockPos offset,
            @Coerce Object quad,
            @Coerce Object facing,
            boolean flip,
            CallbackInfo ci
    ) {
        if (this.synota$flowingWater && (flip || !StreamsShaderCompat.isNegYFacing(facing))) {
            StreamsShaderCompat.markFlowingWaterVertices(this);
        }
    }
}
