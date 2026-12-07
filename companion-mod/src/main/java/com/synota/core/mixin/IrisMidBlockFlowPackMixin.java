package com.synota.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.synota.core.client.graphics.StreamsShaderCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Intercepts {@code ExtendedDataHelper.computeMidBlock} inside Iris's {@code XHFPTerrainVertex.write}
 * so water top-surface vertices tagged with {@link StreamsShaderCompat#FLOW_MIDBLOCK_SENTINEL}
 * carry smooth per-corner horizontal flow bytes {@code (flowX, 0, flowZ)} in {@code at_midBlock}.
 *
 * <p>Because Iris copies {@code localPosX/Y/Z} across Sodium's {@code TranslucentGeometryCollector}
 * via {@code ChunkVertexExtension.iris$copyData}, storing the quantized corner flow in those fields
 * survives translucent sorting untouched and leaves all non-flowing blocks at zero extra cost.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.vertices.sodium.terrain.XHFPTerrainVertex", remap = false)
public abstract class IrisMidBlockFlowPackMixin {

    @WrapOperation(
            method = "write(JI[Lnet/caffeinemc/mods/sodium/client/render/chunk/vertex/format/ChunkVertexEncoder$Vertex;I)J",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/irisshaders/iris/vertices/ExtendedDataHelper;computeMidBlock(FFFIII)I",
                    remap = false
            ),
            require = 0,
            remap = false
    )
    private int synota$packWaterCornerFlow(
            float x,
            float y,
            float z,
            int localX,
            int localY,
            int localZ,
            Operation<Integer> original
    ) {
        if (localY == StreamsShaderCompat.FLOW_MIDBLOCK_SENTINEL) {
            return (localX & 0xFF) | ((localZ & 0xFF) << 16);
        }
        return original.call(x, y, z, localX, localY, localZ);
    }
}
