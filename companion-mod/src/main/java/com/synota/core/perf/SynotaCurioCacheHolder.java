package com.synota.core.perf;

import net.minecraft.world.entity.LivingEntity;

import java.util.Map;

/**
 * Duck interface mixed into {@code top.theillusivec4.curios.common.capability.CurioInventory}
 * to provide a persistent, revision-invalidated O(1) lookup snapshot per entity attachment.
 */
public interface SynotaCurioCacheHolder {
    SynotaCurioSnapshot synota$getOrBuildSnapshot(LivingEntity wearer);

    void synota$invalidateCurioCache();

    boolean synota$isMarkDeserialized();

    Map<String, ?> synota$getRawCuriosMap();
}
