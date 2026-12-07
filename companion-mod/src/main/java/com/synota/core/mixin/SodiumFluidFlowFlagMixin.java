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
 * Computes smooth 2x2 corner-averaged horizontal flow vectors per top-surface water block in
 * Sodium's {@code DefaultFluidRenderer} (per chunk-builder worker thread) and writes them onto each
 * corner vertex for Iris's {@code at_midBlock} flow-map shader bridge.
 *
 * <p>Because every water block sharing a corner computes the identical 2x2 neighborhood average
 * (including still water blocks bordering a flowing stream), flow direction and speed are
 * mathematically continuous across every block and chunk boundary, eliminating 1x1 block seams.
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.DefaultFluidRenderer", remap = false)
public abstract class SodiumFluidFlowFlagMixin {

    @Unique
    private boolean synota$hasCornerFlow;

    @Unique
    private final BlockPos.MutableBlockPos synota$flowScratchPos = new BlockPos.MutableBlockPos();

    @Unique
    private final float[] synota$cellFx = new float[9];

    @Unique
    private final float[] synota$cellFz = new float[9];

    @Unique
    private final boolean[] synota$cellWater = new boolean[9];

    @Unique
    private final byte[] synota$cornerFx = new byte[4];

    @Unique
    private final byte[] synota$cornerFz = new byte[4];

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
        this.synota$hasCornerFlow = false;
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
        this.synota$hasCornerFlow = false;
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
        if (StreamsShaderCompat.isStreamFlowTaggingEnabled() && fluidState.is(FluidTags.WATER)) {
            this.synota$hasCornerFlow = StreamsShaderCompat.computeCornerFlow(
                    level,
                    pos,
                    flow,
                    this.synota$flowScratchPos,
                    this.synota$cellFx,
                    this.synota$cellFz,
                    this.synota$cellWater,
                    this.synota$cornerFx,
                    this.synota$cornerFz
            );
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
        if (this.synota$hasCornerFlow && StreamsShaderCompat.isTopWaterQuad(facing, flip)) {
            StreamsShaderCompat.applyCornerFlowToVertices(this, offset, this.synota$cornerFx, this.synota$cornerFz);
        }
    }
}
