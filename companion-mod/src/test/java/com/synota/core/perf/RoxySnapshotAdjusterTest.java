package com.synota.core.perf;

import com.bawnorton.mixinsquared.adjuster.tools.AdjustableAnnotationNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.MethodNode;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RoxySnapshotAdjusterTest {

    @BeforeEach
    void resetState() {
        RoxySnapshotAdjuster.resetForTests();
    }

    @Test
    void stripsAllThreeRoxyHooksWhenNoCopycatModPresent() {
        RoxySnapshotAdjuster adjuster = new RoxySnapshotAdjuster(() -> false);
        List<String> targets = List.of("me.cortex.voxy.common.world.service.VoxelIngestService");

        MethodNode wrapChunk = new MethodNode();
        wrapChunk.name = RoxySnapshotAdjuster.WRAP_CHUNK_METHOD;
        AdjustableAnnotationNode wrapChunkAnn = AdjustableAnnotationNode.fromNode(
                new AnnotationNode(RoxySnapshotAdjuster.WRAP_METHOD_DESC)
        );
        assertNull(adjuster.adjust(targets, RoxySnapshotAdjuster.TARGET_MIXIN, wrapChunk, wrapChunkAnn));

        MethodNode snapshotSection = new MethodNode();
        snapshotSection.name = RoxySnapshotAdjuster.SNAPSHOT_SECTION_METHOD;
        AdjustableAnnotationNode snapshotSectionAnn = AdjustableAnnotationNode.fromNode(
                new AnnotationNode(RoxySnapshotAdjuster.WRAP_OPERATION_DESC)
        );
        assertNull(adjuster.adjust(targets, RoxySnapshotAdjuster.TARGET_MIXIN, snapshotSection, snapshotSectionAnn));
        assertTrue(RoxySnapshotAdjuster.isChunkSnapshotStripped());

        MethodNode enqueueRaw = new MethodNode();
        enqueueRaw.name = RoxySnapshotAdjuster.ENQUEUE_RAW_METHOD;
        AdjustableAnnotationNode enqueueRawAnn = AdjustableAnnotationNode.fromNode(
                new AnnotationNode(RoxySnapshotAdjuster.WRAP_METHOD_DESC)
        );
        assertNull(adjuster.adjust(targets, RoxySnapshotAdjuster.TARGET_MIXIN, enqueueRaw, enqueueRawAnn));
        assertTrue(RoxySnapshotAdjuster.isRawSnapshotStripped());

        // Must ignore unrelated mixins and unrelated methods
        assertSame(wrapChunkAnn, adjuster.adjust(targets, "com.example.OtherMixin", wrapChunk, wrapChunkAnn));
        MethodNode other = new MethodNode();
        other.name = "roxy$somethingElse";
        assertSame(wrapChunkAnn, adjuster.adjust(targets, RoxySnapshotAdjuster.TARGET_MIXIN, other, wrapChunkAnn));
    }

    @Test
    void preservesRoxyHooksWhenCopycatModPresent() {
        RoxySnapshotAdjuster adjuster = new RoxySnapshotAdjuster(() -> true);
        List<String> targets = List.of("me.cortex.voxy.common.world.service.VoxelIngestService");

        MethodNode snapshotSection = new MethodNode();
        snapshotSection.name = RoxySnapshotAdjuster.SNAPSHOT_SECTION_METHOD;
        AdjustableAnnotationNode snapshotSectionAnn = AdjustableAnnotationNode.fromNode(
                new AnnotationNode(RoxySnapshotAdjuster.WRAP_OPERATION_DESC)
        );
        assertSame(snapshotSectionAnn, adjuster.adjust(targets, RoxySnapshotAdjuster.TARGET_MIXIN, snapshotSection, snapshotSectionAnn));

        MethodNode enqueueRaw = new MethodNode();
        enqueueRaw.name = RoxySnapshotAdjuster.ENQUEUE_RAW_METHOD;
        AdjustableAnnotationNode enqueueRawAnn = AdjustableAnnotationNode.fromNode(
                new AnnotationNode(RoxySnapshotAdjuster.WRAP_METHOD_DESC)
        );
        assertSame(enqueueRawAnn, adjuster.adjust(targets, RoxySnapshotAdjuster.TARGET_MIXIN, enqueueRaw, enqueueRawAnn));

        assertFalse(RoxySnapshotAdjuster.isChunkSnapshotStripped());
        assertFalse(RoxySnapshotAdjuster.isRawSnapshotStripped());
    }
}
