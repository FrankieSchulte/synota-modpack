package com.synota.core.perf;

import com.bawnorton.mixinsquared.adjuster.tools.AdjustableAnnotationNode;
import com.bawnorton.mixinsquared.adjuster.tools.AdjustableAtNode;
import com.bawnorton.mixinsquared.adjuster.tools.AdjustableInjectNode;
import com.bawnorton.mixinsquared.api.MixinAnnotationAdjuster;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.injection.Inject;

import java.util.List;

/**
 * Relocates Passable Foliage's {@code BlockStateMixin#pfoliage_isCollisionShapeFullBlock}
 * {@code @Inject} from {@code @At("HEAD")} into the slow {@code this.cache == null} branch
 * (immediately before {@code Block.isCollisionShapeFullBlock(...)}) via MixinSquared.
 *
 * <p>Passable Foliage's handler starts with {@code if (this.cache == null && ...)} because
 * cached block states already have {@code cache.isCollisionShapeFullBlock = false} patched by
 * {@code BlockStateCacheMixin}. Injecting at {@code HEAD} with {@code cancellable = true}
 * forced a {@code CallbackInfoReturnable} allocation and handler invocation on every single
 * {@code isCollisionShapeFullBlock} query in the game (~0.93% SELF / ~3.0% active server tick
 * during {@code NaturalSpawner} checks on stone/dirt/grass).
 *
 * <p>Moving the injection point into the {@code cache == null} branch preserves 100% identical
 * behavior for uncached dynamic blocks while eliminating all overhead on cached blocks.
 */
public final class PassableFoliageAdjuster implements MixinAnnotationAdjuster {
    private static final Logger LOGGER = LoggerFactory.getLogger("synota_core");

    public static final String TARGET_MIXIN = "snownee.passablefoliage.mixin.BlockStateMixin";
    public static final String TARGET_METHOD = "pfoliage_isCollisionShapeFullBlock";
    public static final String INJECT_DESC = "Lorg/spongepowered/asm/mixin/injection/Inject;";
    public static final String AT_DESC = "Lorg/spongepowered/asm/mixin/injection/At;";
    public static final String SLOW_BRANCH_INVOKE_TARGET =
            "Lnet/minecraft/world/level/block/Block;isCollisionShapeFullBlock(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Z";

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
                && (INJECT_DESC.equals(annotationNode.desc) || annotationNode.is(Inject.class))) {
            AdjustableInjectNode inject = annotationNode.as(AdjustableInjectNode.class);
            inject.withAt(ats -> {
                AdjustableAtNode atNode = (ats != null && !ats.isEmpty())
                        ? ats.get(0)
                        : new AdjustableAtNode(new AnnotationNode(AT_DESC));
                atNode.setValue("INVOKE");
                atNode.setTarget(SLOW_BRANCH_INVOKE_TARGET);
                return List.of(atNode);
            });
            LOGGER.info(
                    "[Synota] Relocated Passable Foliage @Inject on {}#{} from HEAD into the cache==null slow branch.",
                    mixinClassName, handlerNode.name
            );
            return inject;
        }
        return annotationNode;
    }
}
