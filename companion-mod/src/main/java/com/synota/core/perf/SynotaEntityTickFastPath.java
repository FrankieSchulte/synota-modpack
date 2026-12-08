package com.synota.core.perf;

import com.synota.core.SynotaCore;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

/**
 * Lossless server-side O(1) fast paths for high-frequency per-entity tick listeners
 * identified via live Spark profiling on multi-player worlds:
 * <ul>
 *   <li><b>Curios</b> ({@code CuriosEventHandler.tick}): skips non-player mobs that have no
 *       {@code CurioInventory} attachment (avoiding lazy allocation + capability construction on
 *       every wild mob) and throttles attached empty non-player inventories to a 40-tick sweep.</li>
 *   <li><b>Accessories</b> ({@code AccessoriesEventHandler.onLivingEntityTick}): skips non-player
 *       mobs with no {@code HOLDER_ATTACHMENT_TYPE} data or verified-empty containers, avoiding
 *       4 container/map allocations and per-slot {@code SlotReference}/{@code String} churn every
 *       tick across 1,000+ entities.</li>
 *   <li><b>Caelus</b> ({@code CaelusEvents.livingTick}): skips non-player mobs with an empty
 *       chest slot (after allowing one final cleanup tick if they previously wore a chest item),
 *       avoiding per-tick {@code AttributeInstance.removeModifier} map lookups.</li>
 *   <li><b>Artifacts</b> ({@code ArtifactHooks.livingUpdate}): skips non-player mobs with no
 *       equipped Curios/Accessories and no held Umbrella (while keeping
 *       {@code onKittySlippersLivingUpdate} intact so creepers still flee Kitty Slippers).</li>
 * </ul>
 */
public final class SynotaEntityTickFastPath {
    private static final int EMPTY_ATTACHED_SWEEP_INTERVAL = 40;

    // Lazily resolved Accessories bridge (zero compile-time dependency)
    private static volatile boolean accessoriesBridgeInit = false;
    private static volatile boolean accessoriesBridgeAvailable = false;
    private static AttachmentType<?> accessoriesHolderAttachment;
    private static Field accessoriesInvalidStacksField;
    private static Field accessoriesPendingUpdatesField;
    private static MethodHandle mhHolderGetSlotContainers;
    private static MethodHandle mhContainerGetAccessories;
    private static MethodHandle mhContainerGetCosmetics;
    private static MethodHandle mhSimpleContainerIsEmpty;

    // Lazily resolved Artifacts UmbrellaItem class
    private static volatile boolean umbrellaClassInit = false;
    private static Class<?> umbrellaItemClass;

    private SynotaEntityTickFastPath() {}

    /**
     * Fast path for {@code top.theillusivec4.curios.common.event.CuriosEventHandler#tick}.
     */
    public static boolean shouldSkipCuriosTick(EntityTickEvent.Post event) {
        if (event == null) {
            return false;
        }
        Entity entity = event.getEntity();
        if (!(entity instanceof LivingEntity living)) {
            return true;
        }
        if (living instanceof Player) {
            return false;
        }
        int status = SynotaCurioSnapshot.getNonPlayerEmptyStatus(living);
        if (status == 2) {
            // Never had a CurioInventory attachment -> completely idle (also avoids lazy attachment!)
            return true;
        }
        if (status == 1) {
            // Attached but snapshot verified empty -> only run full tick every 40 ticks as a safety sweep
            return (living.tickCount % EMPTY_ATTACHED_SWEEP_INTERVAL) != 0;
        }
        return false;
    }

    /**
     * Fast path for {@code io.wispforest.accessories.impl.AccessoriesEventHandler#onLivingEntityTick}.
     */
    public static boolean shouldSkipAccessoriesTick(LivingEntity entity) {
        if (entity == null || entity.isRemoved()) {
            return true;
        }
        if (entity instanceof Player) {
            return false;
        }
        int status = getNonPlayerAccessoriesEmptyStatus(entity);
        if (status == 2) {
            return true;
        }
        if (status == 1) {
            return (entity.tickCount % EMPTY_ATTACHED_SWEEP_INTERVAL) != 0;
        }
        return false;
    }

    /**
     * Fast path for {@code com.illusivesoulworks.caelus.common.CaelusEvents#livingTick}.
     */
    public static boolean shouldSkipCaelusTick(LivingEntity living) {
        if (living == null || living instanceof Player) {
            return false;
        }
        boolean chestEmpty = living.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
        if (!(living instanceof SynotaLivingTickFlags flags)) {
            return false;
        }
        if (!chestEmpty) {
            flags.synota$setHadCaelusChest(true);
            return false;
        }
        if (flags.synota$hadCaelusChest()) {
            // Allow one final tick so Caelus removes any transient elytra modifier cleanly
            flags.synota$setHadCaelusChest(false);
            return false;
        }
        return true;
    }

    /**
     * Fast path for {@code artifacts.event.ArtifactHooks#livingUpdate}.
     * Note: {@code onKittySlippersLivingUpdate} runs separately before {@code livingUpdate},
     * so creepers fleeing players wearing Kitty Slippers remain unaffected.
     */
    public static boolean shouldSkipArtifactsLivingUpdate(LivingEntity living) {
        if (living == null || living instanceof Player) {
            return false;
        }
        if (!(living instanceof SynotaLivingTickFlags flags)) {
            return false;
        }
        boolean curiosEmpty = SynotaCurioSnapshot.getNonPlayerEmptyStatus(living) > 0;
        boolean accessoriesEmpty = getNonPlayerAccessoriesEmptyStatus(living) > 0;
        boolean holdingUmbrella = isHoldingUmbrella(living);

        if (!curiosEmpty || !accessoriesEmpty || holdingUmbrella) {
            flags.synota$setHadArtifactsActivity(true);
            return false;
        }
        if (flags.synota$hadArtifactsActivity()) {
            // Allow one final tick so Artifacts clears any expired dynamic attribute modifiers
            flags.synota$setHadArtifactsActivity(false);
            return false;
        }
        return true;
    }

    /**
     * Pure decision helper exposed for unit testing Caelus idle-mob state machine transitions.
     */
    public static boolean decideCaelusSkip(boolean isPlayer, boolean chestEmpty, boolean hadChestPreviously) {
        if (isPlayer) return false;
        if (!chestEmpty) return false;
        return !hadChestPreviously;
    }

    /**
     * Pure decision helper exposed for unit testing Artifacts idle-mob state machine transitions.
     */
    public static boolean decideArtifactsSkip(
            boolean isPlayer,
            boolean curiosEmpty,
            boolean accessoriesEmpty,
            boolean holdingUmbrella,
            boolean hadActivityPreviously
    ) {
        if (isPlayer) return false;
        if (!curiosEmpty || !accessoriesEmpty || holdingUmbrella) return false;
        return !hadActivityPreviously;
    }

    private static boolean isHoldingUmbrella(LivingEntity living) {
        ItemStack main = living.getMainHandItem();
        ItemStack off = living.getOffhandItem();
        if (main.isEmpty() && off.isEmpty()) {
            return false;
        }
        Class<?> umbrellaCls = resolveUmbrellaClass();
        if (umbrellaCls == null) {
            // Conservative fallback if class could not be resolved
            return true;
        }
        return (!main.isEmpty() && umbrellaCls.isInstance(main.getItem()))
                || (!off.isEmpty() && umbrellaCls.isInstance(off.getItem()));
    }

    private static Class<?> resolveUmbrellaClass() {
        if (!umbrellaClassInit) {
            synchronized (SynotaEntityTickFastPath.class) {
                if (!umbrellaClassInit) {
                    try {
                        umbrellaItemClass = Class.forName("artifacts.item.UmbrellaItem");
                    } catch (Throwable ignored) {
                        umbrellaItemClass = null;
                    } finally {
                        umbrellaClassInit = true;
                    }
                }
            }
        }
        return umbrellaItemClass;
    }

    /**
     * @return {@code 2} if non-player entity has no Accessories holder attachment at all,
     *         {@code 1} if attached holder has zero invalid stacks, zero pending container updates,
     *         and all slot containers are empty, or {@code 0} if Accessories must run.
     */
    @SuppressWarnings("unchecked")
    static int getNonPlayerAccessoriesEmptyStatus(LivingEntity entity) {
        if (entity == null || entity instanceof Player) {
            return 0;
        }
        ensureAccessoriesBridge();
        if (!accessoriesBridgeAvailable || accessoriesHolderAttachment == null) {
            return 0;
        }
        AttachmentType<Object> att = (AttachmentType<Object>) accessoriesHolderAttachment;
        if (!entity.hasData(att)) {
            return 2;
        }
        try {
            Object holder = entity.getData(att);
            if (holder == null) {
                return 2;
            }
            if (accessoriesInvalidStacksField != null) {
                Object invalid = accessoriesInvalidStacksField.get(holder);
                if (invalid instanceof List<?> list && !list.isEmpty()) {
                    return 0;
                }
            }
            if (accessoriesPendingUpdatesField != null) {
                Object pending = accessoriesPendingUpdatesField.get(holder);
                if (pending instanceof Map<?, ?> map && !map.isEmpty()) {
                    return 0;
                }
            }
            if (mhHolderGetSlotContainers == null
                    || mhContainerGetAccessories == null
                    || mhContainerGetCosmetics == null
                    || mhSimpleContainerIsEmpty == null) {
                return 0;
            }
            Map<?, ?> containers = (Map<?, ?>) mhHolderGetSlotContainers.invoke(holder);
            if (containers == null || containers.isEmpty()) {
                return 1;
            }
            for (Object container : containers.values()) {
                if (container == null) continue;
                Object acc = mhContainerGetAccessories.invoke(container);
                if (acc != null && !(boolean) mhSimpleContainerIsEmpty.invoke(acc)) {
                    return 0;
                }
                Object cos = mhContainerGetCosmetics.invoke(container);
                if (cos != null && !(boolean) mhSimpleContainerIsEmpty.invoke(cos)) {
                    return 0;
                }
            }
            return 1;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private static void ensureAccessoriesBridge() {
        if (accessoriesBridgeInit) {
            return;
        }
        synchronized (SynotaEntityTickFastPath.class) {
            if (accessoriesBridgeInit) {
                return;
            }
            try {
                Class<?> forgeCls = Class.forName("io.wispforest.accessories.neoforge.AccessoriesForge");
                Field attField = forgeCls.getField("HOLDER_ATTACHMENT_TYPE");
                Object attObj = attField.get(null);
                if (attObj instanceof AttachmentType<?> att) {
                    accessoriesHolderAttachment = att;
                }

                Class<?> holderCls = Class.forName("io.wispforest.accessories.impl.AccessoriesHolderImpl");
                Class<?> containerCls = Class.forName("io.wispforest.accessories.api.AccessoriesContainer");
                Class<?> simpleContainerCls = Class.forName("io.wispforest.accessories.impl.ExpandedSimpleContainer");

                accessoriesInvalidStacksField = holderCls.getField("invalidStacks");
                accessoriesPendingUpdatesField = holderCls.getDeclaredField("containersRequiringUpdates");
                accessoriesPendingUpdatesField.setAccessible(true);

                Field slotContainersField = holderCls.getDeclaredField("slotContainers");
                slotContainersField.setAccessible(true);

                MethodHandles.Lookup lookup = MethodHandles.lookup();
                mhHolderGetSlotContainers = lookup.unreflectGetter(slotContainersField);
                mhContainerGetAccessories = lookup.findVirtual(
                        containerCls, "getAccessories", MethodType.methodType(simpleContainerCls));
                mhContainerGetCosmetics = lookup.findVirtual(
                        containerCls, "getCosmeticAccessories", MethodType.methodType(simpleContainerCls));
                mhSimpleContainerIsEmpty = lookup.findVirtual(
                        simpleContainerCls, "isEmpty", MethodType.methodType(boolean.class));

                accessoriesBridgeAvailable = (accessoriesHolderAttachment != null);
                if (accessoriesBridgeAvailable) {
                    SynotaCore.LOGGER.info("[Synota] Server entity tick fast paths active (Curios, Accessories, Caelus, Artifacts).");
                }
            } catch (Throwable t) {
                accessoriesBridgeAvailable = false;
                SynotaCore.LOGGER.debug("[Synota] Accessories tick fast path inactive: {}", t.getMessage());
            } finally {
                accessoriesBridgeInit = true;
            }
        }
    }
}
