package com.synota.core.perf;

import com.bawnorton.mixinsquared.adjuster.tools.AdjustableAnnotationNode;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.MethodNode;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class C2meInstrumentationAdjusterTest {

    @Test
    void stripsOnlyInstrumentGetChunkWrapMethod() {
        C2meInstrumentationAdjuster adjuster = new C2meInstrumentationAdjuster();
        List<String> targets = List.of("net.minecraft.server.level.ServerChunkCache");

        MethodNode getChunkMethod = new MethodNode();
        getChunkMethod.name = "instrumentGetChunk";
        AdjustableAnnotationNode wrapMethodAnn = AdjustableAnnotationNode.fromNode(
                new AnnotationNode(C2meInstrumentationAdjuster.WRAP_METHOD_DESC)
        );

        assertNull(adjuster.adjust(targets, C2meInstrumentationAdjuster.TARGET_MIXIN, getChunkMethod, wrapMethodAnn));

        // Must preserve instrumentAwaitChunk (@WrapOperation)
        MethodNode awaitChunkMethod = new MethodNode();
        awaitChunkMethod.name = "instrumentAwaitChunk";
        AdjustableAnnotationNode wrapOpAnn = AdjustableAnnotationNode.fromNode(
                new AnnotationNode("Lcom/llamalad7/mixinextras/injector/wrapoperation/WrapOperation;")
        );
        assertSame(wrapOpAnn, adjuster.adjust(targets, C2meInstrumentationAdjuster.TARGET_MIXIN, awaitChunkMethod, wrapOpAnn));

        // Must not touch other mixin classes
        assertSame(wrapMethodAnn, adjuster.adjust(targets, "com.example.OtherMixin", getChunkMethod, wrapMethodAnn));
    }
}
