package com.synota.core.perf;

import com.bawnorton.mixinsquared.adjuster.tools.AdjustableAnnotationNode;
import com.bawnorton.mixinsquared.api.MixinAnnotationAdjuster;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Surgically strips the {@code @WrapMethod} annotation from C2ME's
 * {@code MixinServerChunkManager#instrumentGetChunk} via MixinSquared (bundled inside C2ME).
 *
 * <p>C2ME's {@code instrumentGetChunk} wraps every {@code ServerChunkCache.getChunk()} call
 * with a MixinExtras {@code @WrapMethod} that allocates {@code new Object[4]} and boxes three
 * primitives even on the main-thread fast path (~1.91% server wall / 3.6% active tick SELF).
 * Stripping only {@code instrumentGetChunk} preserves {@code instrumentAwaitChunk} and C2ME's
 * {@code setCurrentSyncLoad} priority scheduling intact.
 *
 * <p>Registered via {@code META-INF/services/com.bawnorton.mixinsquared.api.MixinAnnotationAdjuster};
 * never loaded if C2ME/MixinSquared is absent (zero hard runtime dependency).
 */
public final class C2meInstrumentationAdjuster implements MixinAnnotationAdjuster {
    private static final Logger LOGGER = LoggerFactory.getLogger("synota_core");
    public static final String TARGET_MIXIN =
            "com.ishland.c2me.base.mixin.instrumentation.MixinServerChunkManager";
    public static final String TARGET_METHOD = "instrumentGetChunk";
    public static final String WRAP_METHOD_DESC =
            "Lcom/llamalad7/mixinextras/injector/wrapmethod/WrapMethod;";

    @Override
    public AdjustableAnnotationNode adjust(
            List<String> targetClassNames,
            String mixinClassName,
            MethodNode handlerNode,
            AdjustableAnnotationNode annotationNode
    ) {
        if (TARGET_MIXIN.equals(mixinClassName)
                && handlerNode != null
                && TARGET_METHOD.equals(handlerNode.name)
                && annotationNode != null
                && WRAP_METHOD_DESC.equals(annotationNode.desc)) {
            LOGGER.info("[Synota] Disabled C2ME per-call @WrapMethod on {}#{} (preserving instrumentAwaitChunk).",
                    mixinClassName, handlerNode.name);
            return null;
        }
        return annotationNode;
    }
}
