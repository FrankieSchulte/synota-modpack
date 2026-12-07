package com.synota.core.mixin;

import com.google.common.collect.ImmutableList;
import com.synota.core.client.graphics.StreamsShaderCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.file.Path;

/**
 * Intercepts Iris's {@code IncludeGraph} shader source loading to inject directional stream-flow
 * support into Photon, Solas, and MakeUp UltraFast water shaders in memory without modifying
 * upstream shaderpack archives.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.shaderpack.include.IncludeGraph", remap = false)
public abstract class IrisIncludeGraphStreamFlowMixin {

    @Inject(
            method = "<init>(Ljava/nio/file/Path;Lcom/google/common/collect/ImmutableList;Z)V",
            at = @At("HEAD"),
            require = 0,
            remap = false
    )
    private static void synota$onShaderPackLoadStart(
            Path root,
            ImmutableList<?> startingPaths,
            boolean isZip,
            CallbackInfo ci
    ) {
        StreamsShaderCompat.onShaderPackLoadStart(root);
    }

    @Inject(
            method = "readFile(Ljava/nio/file/Path;)Ljava/lang/String;",
            at = @At("RETURN"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private static void synota$patchWaterFlowShader(Path path, CallbackInfoReturnable<String> cir) {
        String original = cir.getReturnValue();
        if (original == null) {
            return;
        }
        String patched = StreamsShaderCompat.patchShaderSource(path, original);
        if (patched != original) {
            cir.setReturnValue(patched);
        }
    }
}
