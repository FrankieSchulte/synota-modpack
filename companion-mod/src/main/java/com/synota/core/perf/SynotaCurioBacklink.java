package com.synota.core.perf;

/**
 * Duck interface mixed into Curios {@code CurioStacksHandler} and {@code DynamicStackHandler}
 * so slot mutations immediately invalidate the owning {@link SynotaCurioCacheHolder}.
 */
public interface SynotaCurioBacklink {
    void synota$bindCurioCacheOwner(SynotaCurioCacheHolder owner);
}
