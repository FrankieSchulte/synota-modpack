package com.synota.core.perf;

import com.bawnorton.mixinsquared.adjuster.tools.AdjustableAnnotationNode;
import com.bawnorton.mixinsquared.adjuster.tools.AdjustableAtNode;
import com.bawnorton.mixinsquared.adjuster.tools.AdjustableInjectNode;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.MethodNode;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PassableFoliageAdjusterTest {

    @Test
    void movesHeadInjectIntoCacheNullSlowBranch() {
        PassableFoliageAdjuster adjuster = new PassableFoliageAdjuster();
        List<String> targets = List.of("net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase");

        MethodNode handler = new MethodNode();
        handler.name = PassableFoliageAdjuster.TARGET_METHOD;

        AnnotationNode headAt = new AnnotationNode(PassableFoliageAdjuster.AT_DESC);
        headAt.values = new ArrayList<>(List.of("value", "HEAD"));

        AnnotationNode rawInject = new AnnotationNode(PassableFoliageAdjuster.INJECT_DESC);
        rawInject.values = new ArrayList<>(List.of(
                "method", new ArrayList<>(List.of("isCollisionShapeFullBlock")),
                "at", new ArrayList<>(List.of(headAt)),
                "cancellable", Boolean.TRUE
        ));

        AdjustableAnnotationNode adjusted = adjuster.adjust(
                targets,
                PassableFoliageAdjuster.TARGET_MIXIN,
                handler,
                AdjustableAnnotationNode.fromNode(rawInject)
        );
        assertNotNull(adjusted);

        AdjustableInjectNode inject = adjusted.as(AdjustableInjectNode.class);
        assertTrue(inject.getCancellable());
        List<AdjustableAtNode> ats = inject.getAt();
        assertEquals(1, ats.size());
        assertEquals("INVOKE", ats.get(0).getValue());
        assertEquals(PassableFoliageAdjuster.SLOW_BRANCH_INVOKE_TARGET, ats.get(0).getTarget());

        // Must not touch other Passable Foliage handlers or other mixins
        MethodNode otherMethod = new MethodNode();
        otherMethod.name = "pfoliage_getCollisionShape";
        AdjustableAnnotationNode untouched = AdjustableAnnotationNode.fromNode(new AnnotationNode(PassableFoliageAdjuster.INJECT_DESC));
        assertSame(untouched, adjuster.adjust(targets, PassableFoliageAdjuster.TARGET_MIXIN, otherMethod, untouched));
        assertSame(untouched, adjuster.adjust(targets, "com.example.OtherMixin", handler, untouched));
    }
}
