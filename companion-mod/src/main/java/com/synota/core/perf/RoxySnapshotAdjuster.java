package com.synota.core.perf;

import com.bawnorton.mixinsquared.adjuster.tools.AdjustableAnnotationNode;
import com.bawnorton.mixinsquared.api.MixinAnnotationAdjuster;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/**
 * Replaces Roxy's heavy ByteBuf + {@code recalcBlockCounts()} Voxy chunk-section snapshot
 * hooks on {@code me.cortex.voxy.common.world.service.VoxelIngestService} when neither Create
 * nor Create: Copycats+ is installed.
 *
 * <p>Because Roxy registers NeoForge mod-locator services ({@code IModFileCandidateLocator}),
 * {@code RoxyCopycatsCompat} itself loads in NeoForge's service/plugins layer where Sponge
 * Mixin cannot transform it. However, Roxy's {@code RoxyVoxyIngestSnapshotMixin} mixes into
 * Voxy's game-layer {@code VoxelIngestService}, where MixinSquared can cleanly strip Roxy's
 * three snapshot hooks so {@code VoxyIngestFastCloneMixin} can perform a direct
 * {@code PalettedContainer.copy()} + precomputed-count snapshot (~50x faster, ~15% Render
 * thread CPU reclaimed during flight).
 *
 * <p>If {@code create} or {@code copycats} is present, all three Roxy hooks are left untouched
 * so Copycat block-entity materialization continues to work unchanged.
 */
public final class RoxySnapshotAdjuster implements MixinAnnotationAdjuster {
    private static final Logger LOGGER = LoggerFactory.getLogger("synota_core");

    public static final String TARGET_MIXIN = "net.rasanovum.roxy.mixin.RoxyVoxyIngestSnapshotMixin";
    public static final String WRAP_CHUNK_METHOD = "roxy$wrapChunkSnapshot";
    public static final String SNAPSHOT_SECTION_METHOD = "roxy$snapshotChunkSection";
    public static final String ENQUEUE_RAW_METHOD = "roxy$enqueueRawSnapshot";

    public static final String WRAP_METHOD_DESC =
            "Lcom/llamalad7/mixinextras/injector/wrapmethod/WrapMethod;";
    public static final String WRAP_OPERATION_DESC =
            "Lcom/llamalad7/mixinextras/injector/wrapoperation/WrapOperation;";

    private static volatile boolean chunkSnapshotStripped = false;
    private static volatile boolean rawSnapshotStripped = false;
    private static final AtomicBoolean LOGGED_STRIP = new AtomicBoolean(false);

    private final BooleanSupplier copycatModDetector;

    public RoxySnapshotAdjuster() {
        this(RoxySnapshotAdjuster::isCopycatModLoaded);
    }

    RoxySnapshotAdjuster(BooleanSupplier copycatModDetector) {
        this.copycatModDetector = copycatModDetector;
    }

    public static boolean isChunkSnapshotStripped() {
        return chunkSnapshotStripped;
    }

    public static boolean isRawSnapshotStripped() {
        return rawSnapshotStripped;
    }

    static void resetForTests() {
        chunkSnapshotStripped = false;
        rawSnapshotStripped = false;
        LOGGED_STRIP.set(false);
    }

    @Override
    public AdjustableAnnotationNode adjust(
            List<String> targetClassNames,
            String mixinClassName,
            MethodNode handlerNode,
            AdjustableAnnotationNode annotationNode
    ) {
        if (!TARGET_MIXIN.equals(mixinClassName) || handlerNode == null || annotationNode == null) {
            return annotationNode;
        }
        if (copycatModDetector.getAsBoolean()) {
            return annotationNode;
        }

        String methodName = handlerNode.name;
        String desc = annotationNode.desc;

        if (WRAP_CHUNK_METHOD.equals(methodName) && WRAP_METHOD_DESC.equals(desc)) {
            logStrippedOnce();
            return null;
        }
        if (SNAPSHOT_SECTION_METHOD.equals(methodName) && WRAP_OPERATION_DESC.equals(desc)) {
            chunkSnapshotStripped = true;
            logStrippedOnce();
            return null;
        }
        if (ENQUEUE_RAW_METHOD.equals(methodName) && WRAP_METHOD_DESC.equals(desc)) {
            rawSnapshotStripped = true;
            logStrippedOnce();
            return null;
        }
        return annotationNode;
    }

    private static void logStrippedOnce() {
        if (LOGGED_STRIP.compareAndSet(false, true)) {
            LOGGER.info(
                    "[Synota] Replaced Roxy ByteBuf Voxy section snapshot ({}) with direct PalettedContainer fast-clone.",
                    TARGET_MIXIN
            );
        }
    }

    private static boolean isCopycatModLoaded() {
        try {
            LoadingModList modList = LoadingModList.get();
            if (modList == null) {
                return false;
            }
            return modList.getModFileById("create") != null
                    || modList.getModFileById("copycats") != null;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
