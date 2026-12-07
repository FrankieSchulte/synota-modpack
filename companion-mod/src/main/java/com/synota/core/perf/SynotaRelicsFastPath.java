package com.synota.core.perf;

import com.synota.core.SynotaCore;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Registry;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.List;
import java.util.function.Supplier;

/**
 * Zero-Stream, zero-allocation fast paths for Relics' {@code RelicStacks} and
 * {@code RelicStacks$Lookup} hot per-mob queries ({@code LeafyMantleItem.onLivingTick},
 * {@code GlitchyMantleItem.canPhase/canWalkOnAir}, {@code RollerSkateItem}, etc.).
 *
 * <p>Two complementary layers:
 * <ol>
 *   <li><b>O(1) Absent-Relic Bypass</b>: When {@code RelicsRegistries.RELIC_CONTAINER_REGISTRY}
 *       contains only the 3 built-in containers (Curios, Hands, Player Inventory), checks
 *       hands, O(1) cached Curios ({@link SynotaCurioSnapshot#mayHaveCurioRelicItem}), and
 *       (for players only) vanilla inventory slots with pure reference comparisons. If absent,
 *       returns an empty {@code RelicStacks} / {@code RelicStacks$Lookup} immediately —
 *       bypassing {@code RelicContainer.locate}, {@code IdentityHashMap}, {@code ArrayList},
 *       registry iteration, and Java Stream pipelines.</li>
 *   <li><b>Zero-Stream Empty Operations</b>: Short-circuits {@code Lookup.select},
 *       {@code RelicStacks.filter}, {@code getStacks}, {@code contains}, {@code any},
 *       {@code count}, {@code sum}, {@code max}, and {@code min} when {@code entries} or
 *       {@code sources} is empty.</li>
 * </ol>
 */
public final class SynotaRelicsFastPath {
    private static volatile boolean bridgeInitialized = false;
    private static volatile boolean bridgeAvailable = false;

    private static Class<?> iRelicItemClass;
    private static Class<?> curiosContainerClass;
    private static Class<?> handContainerClass;
    private static Class<?> inventoryContainerClass;
    private static Registry<?> relicContainerRegistry;

    private static MethodHandle mhNewRelicStacks;
    private static MethodHandle mhNewLookup;

    private static volatile boolean glitchyMantleResolved = false;
    private static volatile Item glitchyMantleItem = null;

    // Cached once RELIC_CONTAINER_REGISTRY is populated: 0 = unknown, 1 = builtin-only, -1 = custom exists
    private static volatile int containerRegistryState = 0;

    private SynotaRelicsFastPath() {}

    /**
     * O(1) short-circuit for {@code GlitchyMantleItem#canWalkOnAir} and {@code #canPhase}, which
     * otherwise allocate a {@code RelicStacks$Lookup}, {@code RelicStacks}, and Java {@code Stream}
     * on every block collision shape query even when the entity lacks a Glitchy Mantle.
     */
    public static boolean definitelyLacksGlitchyMantle(LivingEntity entity) {
        if (entity == null) {
            return true;
        }
        Item mantle = resolveGlitchyMantleItem();
        if (mantle == null) {
            return false;
        }
        return definitelyLacksRelic(entity, mantle);
    }

    private static Item resolveGlitchyMantleItem() {
        Item cached = glitchyMantleItem;
        if (cached != null) {
            return cached;
        }
        if (glitchyMantleResolved) {
            return null;
        }
        try {
            Class<?> itemsCls = Class.forName("it.hurts.sskirillss.relics.init.RelicsItems");
            Field field = itemsCls.getField("GLITCHY_MANTLE");
            Object holder = field.get(null);
            if (holder instanceof Supplier<?> supplier) {
                Object val = supplier.get();
                if (val instanceof Item item) {
                    glitchyMantleItem = item;
                    glitchyMantleResolved = true;
                    return item;
                }
            }
        } catch (ClassNotFoundException | NoSuchFieldException e) {
            glitchyMantleResolved = true;
        } catch (Throwable ignored) {
            // Registry may not be bound yet during early startup; retry on next call
        }
        return null;
    }

    /**
     * Returns {@code true} only if {@code entity} is 100% guaranteed not to hold {@code item}
     * in any registered {@code RelicContainer}. Conservatively returns {@code false} if any
     * custom third-party container is registered or any bridge/cache check cannot be verified.
     */
    public static boolean definitelyLacksRelic(LivingEntity entity, Item item) {
        if (entity == null || item == null) {
            return true;
        }
        ensureBridge();
        if (!bridgeAvailable) {
            return false;
        }
        if (iRelicItemClass != null && !iRelicItemClass.isInstance(item)) {
            return true;
        }
        if (!hasOnlyBuiltinContainers()) {
            return false;
        }

        // 1. HandRelicContainer check (2 reference comparisons)
        ItemStack main = entity.getMainHandItem();
        if (!main.isEmpty() && main.getItem() == item) {
            return false;
        }
        ItemStack off = entity.getOffhandItem();
        if (!off.isEmpty() && off.getItem() == item) {
            return false;
        }

        // 2. CuriosRelicContainer O(1) cached check (2 ns for normal mobs without Curios attachment)
        if (SynotaCurioSnapshot.mayHaveCurioRelicItem(entity, item)) {
            return false;
        }

        // 3. InventoryRelicContainer check (players only — skipped completely for all non-player mobs!)
        if (entity instanceof Player player) {
            Inventory inv = player.getInventory();
            if (containsItem(inv.items, item) || containsItem(inv.armor, item) || containsItem(inv.offhand, item)) {
                return false;
            }
        }

        return true;
    }

    public static Object newEmptyRelicStacks(LivingEntity entity) {
        ensureBridge();
        MethodHandle mh = mhNewRelicStacks;
        if (mh == null) {
            return null;
        }
        try {
            return mh.invoke(entity, List.of());
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static Object newEmptyLookup(LivingEntity entity) {
        ensureBridge();
        MethodHandle mh = mhNewLookup;
        if (mh == null) {
            return null;
        }
        try {
            return mh.invoke(entity, List.of());
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean containsItem(NonNullList<ItemStack> list, Item item) {
        int size = list.size();
        for (int i = 0; i < size; i++) {
            ItemStack stack = list.get(i);
            if (!stack.isEmpty() && stack.getItem() == item) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasOnlyBuiltinContainers() {
        int state = containerRegistryState;
        if (state != 0) {
            return state > 0;
        }
        Registry<?> reg = relicContainerRegistry;
        if (reg == null) {
            return false;
        }
        int count = 0;
        for (Object container : reg) {
            count++;
            if (container == null) {
                containerRegistryState = -1;
                return false;
            }
            Class<?> cls = container.getClass();
            if (cls != curiosContainerClass && cls != handContainerClass && cls != inventoryContainerClass) {
                containerRegistryState = -1;
                SynotaCore.LOGGER.info(
                        "[Synota] Detected custom RelicContainer ({}); keeping full Relics container scan.",
                        cls.getName()
                );
                return false;
            }
        }
        if (count > 0) {
            containerRegistryState = 1;
            SynotaCore.LOGGER.info(
                    "[Synota] Relics O(1) absent-relic & zero-stream fast path active ({} built-in containers).",
                    count
            );
            return true;
        }
        return false;
    }

    private static void ensureBridge() {
        if (bridgeInitialized) {
            return;
        }
        synchronized (SynotaRelicsFastPath.class) {
            if (bridgeInitialized) {
                return;
            }
            try {
                Class<?> relicStacksCls = Class.forName("it.hurts.sskirillss.relics.utils.RelicStacks");
                Class<?> lookupCls = Class.forName("it.hurts.sskirillss.relics.utils.RelicStacks$Lookup");
                iRelicItemClass = Class.forName("it.hurts.sskirillss.relics.api.relics.IRelicItem");
                curiosContainerClass = Class.forName("it.hurts.sskirillss.relics.relic_containers.CuriosRelicContainer");
                handContainerClass = Class.forName("it.hurts.sskirillss.relics.relic_containers.HandRelicContainer");
                inventoryContainerClass = Class.forName("it.hurts.sskirillss.relics.relic_containers.InventoryRelicContainer");

                Class<?> registriesCls = Class.forName("it.hurts.sskirillss.relics.init.RelicsRegistries");
                Field regField = registriesCls.getField("RELIC_CONTAINER_REGISTRY");
                relicContainerRegistry = (Registry<?>) regField.get(null);

                Constructor<?> rsCtor = relicStacksCls.getDeclaredConstructor(LivingEntity.class, List.class);
                rsCtor.setAccessible(true);
                mhNewRelicStacks = MethodHandles.lookup().unreflectConstructor(rsCtor);

                Constructor<?> lkCtor = lookupCls.getDeclaredConstructor(LivingEntity.class, List.class);
                lkCtor.setAccessible(true);
                mhNewLookup = MethodHandles.lookup().unreflectConstructor(lkCtor);

                bridgeAvailable = (relicContainerRegistry != null && mhNewRelicStacks != null && mhNewLookup != null);
            } catch (Throwable t) {
                bridgeAvailable = false;
                SynotaCore.LOGGER.debug("[Synota] Relics fast path bridge inactive: {}", t.getMessage());
            } finally {
                bridgeInitialized = true;
            }
        }
    }
}
