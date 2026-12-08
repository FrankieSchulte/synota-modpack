package com.synota.core.perf;

import com.synota.core.SynotaCore;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Immutable per-{@code CurioInventory} snapshot providing zero-allocation O(1) lookups
 * for Curios ({@code findFirstCurio}, {@code findCurios}), Enigmatic Legacy+
 * ({@code getCurio}, {@code hasCurio}), and Relics ({@code CuriosRelicContainer} /
 * {@code InventoryRelicContainer} / {@code HandRelicContainer}).
 *
 * <p>All reflective/MethodHandle resolution occurs once at first initialization and only
 * runs during snapshot rebuilds (on equip/unequip/sync). Hot-path lookups execute pure
 * {@link IdentityHashMap} or flat array reads with zero allocations and zero reflection.
 */
public final class SynotaCurioSnapshot {
    public static final SynotaCurioSnapshot EMPTY_VALID = new SynotaCurioSnapshot(
            null, null, new Object[0], new ItemStack[0], new ItemStack[0], false, Long.MIN_VALUE
    );

    private static final ItemStack[] EMPTY_STACKS = new ItemStack[0];
    private static final Object[] EMPTY_OBJECTS = new Object[0];

    // Lazily resolved reflection/MethodHandle bridge for Curios (zero hard compile/runtime dep)
    private static volatile boolean curiosBridgeInitialized = false;
    private static volatile boolean curiosBridgeAvailable = false;
    private static AttachmentType<?> curiosInventoryAttachment;
    private static Class<?> curioStacksHandlerClass;
    private static Class<?> dynamicStackHandlerClass;
    private static MethodHandle mhGetStacks;
    private static MethodHandle mhGetActiveStates;
    private static MethodHandle mhGetRenders;
    private static MethodHandle mhGetSlots;
    private static MethodHandle mhGetStackInSlot;
    private static MethodHandle mhNewSlotContext;
    private static MethodHandle mhNewSlotResult;

    // Lazily resolved Relics bridge (zero hard compile/runtime dep)
    private static volatile boolean relicsBridgeInitialized = false;
    private static Class<?> iRelicItemClass;
    private static Class<?> curiosRelicContainerClass;
    private static Class<?> inventoryRelicContainerClass;
    private static Class<?> handRelicContainerClass;

    private final IdentityHashMap<Item, Optional<Object>> activeFirstByItem;
    private final IdentityHashMap<Item, ItemStack> activeFirstStackByItem;
    private final IdentityHashMap<Item, List<Object>> activeListByItem;
    private final Object[] allActiveSlotResults;
    private final ItemStack[] allActiveStacks;
    private final ItemStack[] relicStacks;
    private final boolean hasCustomHandler;
    private final long builtGameTime;

    private SynotaCurioSnapshot(
            IdentityHashMap<Item, Optional<Object>> activeFirstByItem,
            IdentityHashMap<Item, List<Object>> activeListByItem,
            Object[] allActiveSlotResults,
            ItemStack[] allActiveStacks,
            ItemStack[] relicStacks,
            boolean hasCustomHandler,
            long builtGameTime
    ) {
        this.activeFirstByItem = activeFirstByItem;
        this.activeFirstStackByItem = null;
        this.activeListByItem = activeListByItem;
        this.allActiveSlotResults = allActiveSlotResults;
        this.allActiveStacks = allActiveStacks;
        this.relicStacks = relicStacks;
        this.hasCustomHandler = hasCustomHandler;
        this.builtGameTime = builtGameTime;
    }

    private SynotaCurioSnapshot(
            IdentityHashMap<Item, Optional<Object>> activeFirstByItem,
            IdentityHashMap<Item, ItemStack> activeFirstStackByItem,
            IdentityHashMap<Item, List<Object>> activeListByItem,
            Object[] allActiveSlotResults,
            ItemStack[] allActiveStacks,
            ItemStack[] relicStacks,
            boolean hasCustomHandler,
            long builtGameTime
    ) {
        this.activeFirstByItem = activeFirstByItem;
        this.activeFirstStackByItem = activeFirstStackByItem;
        this.activeListByItem = activeListByItem;
        this.allActiveSlotResults = allActiveSlotResults;
        this.allActiveStacks = allActiveStacks;
        this.relicStacks = relicStacks;
        this.hasCustomHandler = hasCustomHandler;
        this.builtGameTime = builtGameTime;
    }

    public boolean isValidForTick(long gameTime) {
        return !hasCustomHandler || builtGameTime == gameTime;
    }

    public boolean isEmpty() {
        return allActiveStacks.length == 0;
    }

    /**
     * O(1) lookup for {@code findFirstCurio(Item)}. Verifies in-place stack liveness to
     * protect against callers mutating a stack via {@code stack.shrink(1)}.
     *
     * @return cached Optional if valid, or {@code null} if an in-place mutation requires rebuild.
     */
    public Optional<Object> findFirst(Item item) {
        if (activeFirstByItem == null) {
            return Optional.empty();
        }
        Optional<Object> hit = activeFirstByItem.get(item);
        if (hit == null) {
            return Optional.empty();
        }
        ItemStack stack = activeFirstStackByItem != null ? activeFirstStackByItem.get(item) : null;
        if (stack != null && (stack.isEmpty() || stack.getItem() != item)) {
            return null; // In-place mutation detected -> trigger rebuild
        }
        return hit;
    }

    /**
     * O(1) lookup returning the equipped {@link ItemStack} directly, or {@link ItemStack#EMPTY}
     * if not equipped, or {@code null} if an in-place mutation requires rebuild.
     */
    public ItemStack findFirstStack(Item item) {
        if (activeFirstStackByItem == null) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = activeFirstStackByItem.get(item);
        if (stack == null) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty() || stack.getItem() != item) {
            return null; // In-place mutation detected -> trigger rebuild
        }
        return stack;
    }

    /**
     * O(1) lookup for {@code findCurios(Item)}. Returns a fresh mutable list copy when non-empty
     * so callers that mutate the returned list cannot corrupt the snapshot, or {@code null} if
     * an in-place stack mutation requires rebuild.
     */
    public List<Object> findAll(Item item) {
        if (activeListByItem == null) {
            return new ArrayList<>(0);
        }
        List<Object> hits = activeListByItem.get(item);
        if (hits == null || hits.isEmpty()) {
            return new ArrayList<>(0);
        }
        ItemStack firstStack = activeFirstStackByItem != null ? activeFirstStackByItem.get(item) : null;
        if (firstStack != null && (firstStack.isEmpty() || firstStack.getItem() != item)) {
            return null;
        }
        return new ArrayList<>(hits);
    }

    /**
     * Scans only populated active slots (typically 0-8 entries) for predicate queries.
     *
     * @return Optional result, or {@code null} if an in-place empty stack requires rebuild.
     */
    public Optional<Object> findFirstMatchingActive(Predicate<ItemStack> predicate) {
        ItemStack[] stacks = this.allActiveStacks;
        int len = stacks.length;
        if (len == 0) {
            return Optional.empty();
        }
        for (int i = 0; i < len; i++) {
            ItemStack stack = stacks[i];
            if (stack.isEmpty()) {
                return null; // In-place mutation -> rebuild cleanly
            }
            if (predicate.test(stack)) {
                return Optional.of(this.allActiveSlotResults[i]);
            }
        }
        return Optional.empty();
    }

    /**
     * Feeds cached Relics items directly to {@code consumer}. Returns {@code false} if an
     * in-place empty mutation was spotted and a rebuild is needed.
     */
    public boolean visitRelics(Consumer<ItemStack> consumer) {
        ItemStack[] relics = this.relicStacks;
        int len = relics.length;
        if (len == 0) {
            return true;
        }
        for (int i = 0; i < len; i++) {
            if (relics[i].isEmpty()) {
                return false;
            }
        }
        for (int i = 0; i < len; i++) {
            consumer.accept(relics[i]);
        }
        return true;
    }

    /**
     * Checks cached Relics slots for an exact {@link Item} match.
     *
     * @return {@code 1} if present, {@code 0} if definitely absent, or {@code -1} if an in-place
     *         empty mutation was spotted and a rebuild is needed.
     */
    public int hasRelicItemStatus(Item item) {
        ItemStack[] relics = this.relicStacks;
        int len = relics.length;
        if (len == 0) {
            return 0;
        }
        for (int i = 0; i < len; i++) {
            ItemStack stack = relics[i];
            if (stack.isEmpty()) {
                return -1;
            }
            if (stack.getItem() == item) {
                return 1;
            }
        }
        return 0;
    }

    /**
     * Conservative O(1) check for whether {@code entity} may have {@code item} equipped in any
     * Curios slot (regardless of active state, matching {@code CuriosRelicContainer}).
     *
     * @return {@code false} only when {@code entity} is guaranteed NOT to have {@code item} in
     *         Curios; returns {@code true} conservatively on any bridge/deserialization fallback.
     */
    @SuppressWarnings("unchecked")
    public static boolean mayHaveCurioRelicItem(LivingEntity entity, Item item) {
        if (entity == null || item == null) {
            return false;
        }
        ensureCuriosBridge();
        if (!curiosBridgeAvailable || curiosInventoryAttachment == null) {
            return true;
        }
        AttachmentType<Object> att = (AttachmentType<Object>) curiosInventoryAttachment;
        if (!entity.hasData(att)) {
            return false;
        }
        Object inv = entity.getData(att);
        if (!(inv instanceof SynotaCurioCacheHolder holder) || holder.synota$isMarkDeserialized()) {
            return true;
        }
        SynotaCurioSnapshot snap = holder.synota$getOrBuildSnapshot(entity);
        if (snap == null) {
            return true;
        }
        int status = snap.hasRelicItemStatus(item);
        if (status < 0) {
            holder.synota$invalidateCurioCache();
            snap = holder.synota$getOrBuildSnapshot(entity);
            if (snap == null) {
                return true;
            }
            status = snap.hasRelicItemStatus(item);
        }
        return status != 0;
    }

    public static SynotaCurioSnapshot build(
            SynotaCurioCacheHolder owner,
            LivingEntity wearer,
            Map<String, ?> curiosMap
    ) {
        ensureCuriosBridge();
        if (!curiosBridgeAvailable || curiosMap == null || curiosMap.isEmpty()) {
            long gameTime = (wearer != null && wearer.level() != null) ? wearer.level().getGameTime() : 0L;
            return new SynotaCurioSnapshot(null, null, null, EMPTY_OBJECTS, EMPTY_STACKS, EMPTY_STACKS, false, gameTime);
        }

        ensureRelicsBridge();
        Class<?> relicCls = iRelicItemClass;
        long gameTime = (wearer != null && wearer.level() != null) ? wearer.level().getGameTime() : 0L;

        IdentityHashMap<Item, Optional<Object>> firstByItem = null;
        IdentityHashMap<Item, ItemStack> firstStackByItem = null;
        IdentityHashMap<Item, List<Object>> listByItem = null;
        List<Object> allResults = null;
        List<ItemStack> allStacks = null;
        List<ItemStack> allRelics = null;
        boolean customHandler = false;

        try {
            for (Map.Entry<String, ?> entry : curiosMap.entrySet()) {
                String slotId = entry.getKey();
                Object stacksHandler = entry.getValue();
                if (stacksHandler == null) continue;

                if (stacksHandler instanceof SynotaCurioBacklink backlink) {
                    backlink.synota$bindCurioCacheOwner(owner);
                } else if (curioStacksHandlerClass == null || !curioStacksHandlerClass.isInstance(stacksHandler)) {
                    customHandler = true;
                }

                Object dynHandler = mhGetStacks.invoke(stacksHandler);
                if (dynHandler == null) continue;

                if (dynHandler instanceof SynotaCurioBacklink dynBacklink) {
                    dynBacklink.synota$bindCurioCacheOwner(owner);
                } else if (dynamicStackHandlerClass == null || !dynamicStackHandlerClass.isInstance(dynHandler)) {
                    customHandler = true;
                }

                int slots = (int) mhGetSlots.invoke(dynHandler);
                if (slots <= 0) continue;

                @SuppressWarnings("unchecked")
                NonNullList<Boolean> activeStates = (NonNullList<Boolean>) mhGetActiveStates.invoke(stacksHandler);
                @SuppressWarnings("unchecked")
                NonNullList<Boolean> renders = (NonNullList<Boolean>) mhGetRenders.invoke(stacksHandler);

                int activeLen = activeStates != null ? activeStates.size() : 0;
                int rendersLen = renders != null ? renders.size() : 0;

                for (int i = 0; i < slots; i++) {
                    ItemStack stack = (ItemStack) mhGetStackInSlot.invoke(dynHandler, i);
                    if (stack == null || stack.isEmpty()) continue;

                    // Relics CuriosRelicContainer visits ALL slots regardless of activeState
                    if (relicCls != null && relicCls.isInstance(stack.getItem())) {
                        if (allRelics == null) allRelics = new ArrayList<>(4);
                        allRelics.add(stack);
                    }

                    boolean active = (activeLen <= i) || Boolean.TRUE.equals(activeStates.get(i));
                    if (!active) continue;

                    boolean visible = (rendersLen > i) && Boolean.TRUE.equals(renders.get(i));
                    Object slotCtx = mhNewSlotContext.invoke(slotId, wearer, i, false, visible);
                    Object slotRes = mhNewSlotResult.invoke(slotCtx, stack);

                    if (allResults == null) {
                        allResults = new ArrayList<>(8);
                        allStacks = new ArrayList<>(8);
                        firstByItem = new IdentityHashMap<>(8);
                        firstStackByItem = new IdentityHashMap<>(8);
                        listByItem = new IdentityHashMap<>(8);
                    }
                    allResults.add(slotRes);
                    allStacks.add(stack);

                    Item item = stack.getItem();
                    if (!firstByItem.containsKey(item)) {
                        firstByItem.put(item, Optional.of(slotRes));
                        firstStackByItem.put(item, stack);
                    }
                    List<Object> perItem = listByItem.get(item);
                    if (perItem == null) {
                        perItem = new ArrayList<>(2);
                        listByItem.put(item, perItem);
                    }
                    perItem.add(slotRes);
                }
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] Curio snapshot build fallback: {}", t.getMessage());
            return null;
        }

        if (allResults == null && allRelics == null && !customHandler) {
            return EMPTY_VALID;
        }

        return new SynotaCurioSnapshot(
                firstByItem,
                firstStackByItem,
                listByItem,
                allResults != null ? allResults.toArray(EMPTY_OBJECTS) : EMPTY_OBJECTS,
                allStacks != null ? allStacks.toArray(EMPTY_STACKS) : EMPTY_STACKS,
                allRelics != null ? allRelics.toArray(EMPTY_STACKS) : EMPTY_STACKS,
                customHandler,
                gameTime
        );
    }

    /**
     * Conservative O(1) check for whether a non-player {@link LivingEntity} has no Curios
     * inventory attached (or has a verified-empty, already-deserialized Curios snapshot).
     *
     * <p>Returns {@code 2} if the entity has no Curios data attachment at all (safe to skip 100%
     * of ticks without lazily allocating a {@code CurioInventory}), {@code 1} if an attached
     * {@code CurioInventory} has a verified-empty snapshot, or {@code 0} if Curios must run.
     */
    @SuppressWarnings("unchecked")
    public static int getNonPlayerEmptyStatus(LivingEntity entity) {
        if (entity == null || entity instanceof Player) {
            return 0;
        }
        ensureCuriosBridge();
        if (!curiosBridgeAvailable || curiosInventoryAttachment == null) {
            return 0;
        }
        AttachmentType<Object> att = (AttachmentType<Object>) curiosInventoryAttachment;
        if (!entity.hasData(att)) {
            return 2;
        }
        Object inv = entity.getData(att);
        if (!(inv instanceof SynotaCurioCacheHolder holder) || holder.synota$isMarkDeserialized()) {
            return 0;
        }
        SynotaCurioSnapshot snap = holder.synota$getOrBuildSnapshot(entity);
        return (snap != null && snap.isEmpty()) ? 1 : 0;
    }

    /**
     * Resolves the persistent {@link SynotaCurioCacheHolder} directly from the entity's
     * {@code CuriosRegistry.INVENTORY} attachment (same object referenced by
     * {@code CurioInventoryCapability.curioInventory}), or {@code null} if unavailable.
     */
    @SuppressWarnings("unchecked")
    public static SynotaCurioCacheHolder getHolderDirect(LivingEntity entity) {
        if (entity == null) return null;
        ensureCuriosBridge();
        if (!curiosBridgeAvailable || curiosInventoryAttachment == null) {
            return null;
        }
        AttachmentType<Object> att = (AttachmentType<Object>) curiosInventoryAttachment;
        if (!entity.hasData(att)) {
            return null;
        }
        Object inv = entity.getData(att);
        return (inv instanceof SynotaCurioCacheHolder holder) ? holder : null;
    }

    /**
     * Direct attachment-level lookup used by {@code EnigmaticHandlerCacheMixin} to avoid
     * allocating {@code CurioInventoryCapability}, {@code Optional}, and {@code getEntitySlots()}
     * on every tick.
     *
     * @return equipped {@link ItemStack}, {@link ItemStack#EMPTY} if not equipped, or {@code null}
     *         if fallback to standard Curios path is required (e.g. uninitialized deserialized NBT).
     */
    public static ItemStack findFirstActiveStackDirect(LivingEntity entity, Item item) {
        if (entity == null || item == null) {
            return ItemStack.EMPTY;
        }
        ensureCuriosBridge();
        if (!curiosBridgeAvailable || curiosInventoryAttachment == null) {
            return null;
        }
        @SuppressWarnings("unchecked")
        AttachmentType<Object> att = (AttachmentType<Object>) curiosInventoryAttachment;
        if (!entity.hasData(att)) {
            return ItemStack.EMPTY;
        }
        Object inv = entity.getData(att);
        if (!(inv instanceof SynotaCurioCacheHolder holder)) {
            return null;
        }
        if (holder.synota$isMarkDeserialized()) {
            return null; // Let CurioInventoryCapability constructor run reset() cleanly
        }
        SynotaCurioSnapshot snap = holder.synota$getOrBuildSnapshot(entity);
        if (snap == null) {
            return null;
        }
        ItemStack stack = snap.findFirstStack(item);
        if (stack == null) {
            // In-place stack mutation detected -> invalidate and rebuild once
            holder.synota$invalidateCurioCache();
            snap = holder.synota$getOrBuildSnapshot(entity);
            if (snap == null) {
                return null;
            }
            stack = snap.findFirstStack(item);
            return stack != null ? stack : ItemStack.EMPTY;
        }
        return stack;
    }

    /**
     * Fast path for {@code SlottedRelicContainer.visitRelics} across the 3 built-in Relics containers
     * (Curios, Player Inventory, Hands), eliminating 70+ {@code *RelicStackReference} allocations
     * per {@code RelicStacks.lookup} call.
     *
     * @return {@code true} if handled, {@code false} to fall through to vanilla Relics implementation.
     */
    @SuppressWarnings("unchecked")
    public static boolean tryFastVisitRelics(Object container, LivingEntity entity, Consumer<ItemStack> consumer) {
        if (entity == null || consumer == null) {
            return true;
        }
        ensureRelicsBridge();
        Class<?> relicCls = iRelicItemClass;
        if (relicCls == null) {
            return false;
        }

        Class<?> containerCls = container.getClass();
        if (containerCls == curiosRelicContainerClass) {
            ensureCuriosBridge();
            if (!curiosBridgeAvailable || curiosInventoryAttachment == null) {
                return false;
            }
            AttachmentType<Object> att = (AttachmentType<Object>) curiosInventoryAttachment;
            if (!entity.hasData(att)) {
                return true;
            }
            Object inv = entity.getData(att);
            if (!(inv instanceof SynotaCurioCacheHolder holder) || holder.synota$isMarkDeserialized()) {
                return false;
            }
            SynotaCurioSnapshot snap = holder.synota$getOrBuildSnapshot(entity);
            if (snap == null) {
                return false;
            }
            if (!snap.visitRelics(consumer)) {
                holder.synota$invalidateCurioCache();
                snap = holder.synota$getOrBuildSnapshot(entity);
                if (snap == null) {
                    return false;
                }
                snap.visitRelics(consumer);
            }
            return true;
        }

        if (containerCls == inventoryRelicContainerClass) {
            if (entity instanceof Player player) {
                Inventory inv = player.getInventory();
                visitList(inv.items, relicCls, consumer);
                visitList(inv.armor, relicCls, consumer);
                visitList(inv.offhand, relicCls, consumer);
            }
            return true;
        }

        if (containerCls == handRelicContainerClass) {
            ItemStack main = entity.getMainHandItem();
            if (!main.isEmpty() && relicCls.isInstance(main.getItem())) {
                consumer.accept(main);
            }
            ItemStack off = entity.getOffhandItem();
            if (!off.isEmpty() && relicCls.isInstance(off.getItem())) {
                consumer.accept(off);
            }
            return true;
        }

        return false;
    }

    private static void visitList(NonNullList<ItemStack> list, Class<?> relicCls, Consumer<ItemStack> consumer) {
        int size = list.size();
        for (int i = 0; i < size; i++) {
            ItemStack stack = list.get(i);
            if (!stack.isEmpty() && relicCls.isInstance(stack.getItem())) {
                consumer.accept(stack);
            }
        }
    }

    /**
     * Registers a dynamic NeoForge listener on {@code CurioChangeEvent} as a belt-and-suspenders
     * invalidation safety net alongside direct {@code DynamicStackHandler} / {@code CurioStacksHandler} hooks.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void registerDynamicCurioChangeListener() {
        ensureCuriosBridge();
        if (!curiosBridgeAvailable || curiosInventoryAttachment == null) {
            return;
        }
        try {
            Class<? extends LivingEvent> eventCls = (Class<? extends LivingEvent>)
                    Class.forName("top.theillusivec4.curios.api.event.CurioChangeEvent");
            AttachmentType<Object> att = (AttachmentType<Object>) curiosInventoryAttachment;
            NeoForge.EVENT_BUS.addListener(eventCls, (Consumer) ev -> {
                LivingEntity entity = ((LivingEvent) ev).getEntity();
                if (entity != null && entity.hasData(att)) {
                    Object inv = entity.getData(att);
                    if (inv instanceof SynotaCurioCacheHolder holder) {
                        holder.synota$invalidateCurioCache();
                    }
                }
            });
            SynotaCore.LOGGER.info("[Synota] Curios O(1) lookup cache + Relics/Enigmatic fast paths active.");
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] CurioChangeEvent dynamic listener skipped: {}", t.getMessage());
        }
    }

    private static void ensureCuriosBridge() {
        if (curiosBridgeInitialized) return;
        synchronized (SynotaCurioSnapshot.class) {
            if (curiosBridgeInitialized) return;
            try {
                MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                Class<?> regCls = Class.forName("top.theillusivec4.curios.common.CuriosRegistry");
                Field invField = regCls.getField("INVENTORY");
                Object supplierObj = invField.get(null);
                if (supplierObj instanceof Supplier<?> sup) {
                    curiosInventoryAttachment = (AttachmentType<?>) sup.get();
                }

                Class<?> iStacksHandler = Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler");
                Class<?> iDynHandler = Class.forName("top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler");
                Class<?> slotCtxCls = Class.forName("top.theillusivec4.curios.api.SlotContext");
                Class<?> slotResCls = Class.forName("top.theillusivec4.curios.api.SlotResult");

                curioStacksHandlerClass = Class.forName("top.theillusivec4.curios.common.inventory.CurioStacksHandler");
                dynamicStackHandlerClass = Class.forName("top.theillusivec4.curios.common.inventory.DynamicStackHandler");

                mhGetStacks = lookup.findVirtual(iStacksHandler, "getStacks", MethodType.methodType(iDynHandler));
                mhGetActiveStates = lookup.findVirtual(iStacksHandler, "getActiveStates", MethodType.methodType(NonNullList.class));
                mhGetRenders = lookup.findVirtual(iStacksHandler, "getRenders", MethodType.methodType(NonNullList.class));
                mhGetSlots = lookup.findVirtual(iDynHandler, "getSlots", MethodType.methodType(int.class));
                mhGetStackInSlot = lookup.findVirtual(iDynHandler, "getStackInSlot", MethodType.methodType(ItemStack.class, int.class));
                mhNewSlotContext = lookup.findConstructor(slotCtxCls,
                        MethodType.methodType(void.class, String.class, LivingEntity.class, int.class, boolean.class, boolean.class));
                mhNewSlotResult = lookup.findConstructor(slotResCls,
                        MethodType.methodType(void.class, slotCtxCls, ItemStack.class));

                curiosBridgeAvailable = (curiosInventoryAttachment != null);
            } catch (Throwable t) {
                curiosBridgeAvailable = false;
                SynotaCore.LOGGER.debug("[Synota] Curios bridge inactive: {}", t.getMessage());
            } finally {
                curiosBridgeInitialized = true;
            }
        }
    }

    private static void ensureRelicsBridge() {
        if (relicsBridgeInitialized) return;
        synchronized (SynotaCurioSnapshot.class) {
            if (relicsBridgeInitialized) return;
            try {
                iRelicItemClass = Class.forName("it.hurts.sskirillss.relics.api.relics.IRelicItem");
                curiosRelicContainerClass = Class.forName("it.hurts.sskirillss.relics.relic_containers.CuriosRelicContainer");
                inventoryRelicContainerClass = Class.forName("it.hurts.sskirillss.relics.relic_containers.InventoryRelicContainer");
                handRelicContainerClass = Class.forName("it.hurts.sskirillss.relics.relic_containers.HandRelicContainer");
            } catch (Throwable ignored) {
                iRelicItemClass = null;
            } finally {
                relicsBridgeInitialized = true;
            }
        }
    }

    public static List<Object> emptyMutableList() {
        return Collections.emptyList();
    }
}
