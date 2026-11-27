package com.synota.core.economy;

import com.synota.core.SynotaCore;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Zero-dependency compatibility bridge for Lightman's Currency (1.20.1 2.1–2.3.x) & Curios wallets.
 * Uses native Lightman's / Curios APIs via cached fail-safe reflection with a clean NBT "Items" fallback
 * so synota_core remains lightweight and crash-free regardless of installed optional mods.
 */
public final class LightmansWalletBridge {
    public static final String NBT_AUTO_PICKUP = "synota_auto_pickup";

    private static volatile boolean initialized = false;

    // Lightman's Currency WalletItem inventory methods
    private static Method walletItemGetDataWrapper; // WalletItem.getDataWrapper(ItemStack)
    private static Method dataWrapperGetContents;   // WalletDataWrapper.getContents() -> Container
    private static Method dataWrapperSetContents;   // WalletDataWrapper.setContents(Container, LivingEntity)
    private static Method walletItemGetInventory;   // Legacy: WalletItem.getWalletInventory(ItemStack) -> Container
    private static Method walletItemPutInventory;   // Legacy: WalletItem.putWalletInventory(ItemStack, Container)

    // Lightman's Currency equipped wallet handler lookup
    private static Method walletCapLazyGet;         // WalletCapability.lazyGetWalletHandler(LivingEntity)
    private static Method walletAttachGet;          // 2.3+ WalletHandler.get(LivingEntity)
    private static Method walletHandlerGetWallet;   // IWalletHandler / WalletHandler.getWallet() -> ItemStack
    private static Method walletHandlerSetWallet;   // IWalletHandler / WalletHandler.setWallet(ItemStack)
    private static volatile boolean walletItemClassProbed = false;

    // Curios fallback lookup
    private static Method curiosGetInventory;       // CuriosApi.getCuriosInventory(LivingEntity)
    private static Method curiosGetStacksHandler;   // ICuriosItemHandler.getStacksHandler(String)
    private static Method curiosGetCuriosMap;       // ICuriosItemHandler.getCurios()
    private static Method stacksHandlerGetStacks;   // ICurioStacksHandler.getStacks()

    private LightmansWalletBridge() {}

    public record WalletContents(List<ItemStack> slots, int capacity) {}

    private static void ensureInit() {
        if (initialized) return;
        synchronized (LightmansWalletBridge.class) {
            if (initialized) return;
            initLightmansReflection();
            initCuriosReflection();
            initialized = true;
        }
    }

    private static void initLightmansReflection() {
        if (!ModList.get().isLoaded("lightmanscurrency")) return;

        // 1. WalletItem content wrappers (2.2 / 2.3 and 2.1 fallback)
        String[] walletItemCandidates = {
                "io.github.lightman314.lightmanscurrency.common.items.WalletItem",
                "io.github.lightman314.lightmanscurrency.common.items.wallet.WalletItem"
        };
        for (String clsName : walletItemCandidates) {
            try {
                Class<?> walletItemCls = Class.forName(clsName);
                try {
                    Method m = walletItemCls.getMethod("getDataWrapper", ItemStack.class);
                    Class<?> wrapperCls = m.getReturnType();
                    Method getC = wrapperCls.getMethod("getContents");
                    Method setC = findSetContentsMethod(wrapperCls);
                    if (setC != null) {
                        walletItemGetDataWrapper = m;
                        dataWrapperGetContents = getC;
                        dataWrapperSetContents = setC;
                        SynotaCore.LOGGER.debug("Hooked Lightman's Currency WalletDataWrapper via {}", clsName);
                        break;
                    }
                } catch (NoSuchMethodException ignored) {
                }
                try {
                    Method getInv = walletItemCls.getMethod("getWalletInventory", ItemStack.class);
                    Method putInv = walletItemCls.getMethod("putWalletInventory", ItemStack.class, Container.class);
                    walletItemGetInventory = getInv;
                    walletItemPutInventory = putInv;
                    SynotaCore.LOGGER.debug("Hooked Lightman's Currency legacy WalletItem inventory via {}", clsName);
                    break;
                } catch (NoSuchMethodException ignored) {
                }
            } catch (ClassNotFoundException ignored) {
            } catch (Throwable t) {
                SynotaCore.LOGGER.debug("Optional Lightman's WalletItem hook skipped for {}: {}", clsName, t.getMessage());
            }
        }

        // 2. Equipped Wallet capability / attachment lookup
        String[] walletCapCandidates = {
                "io.github.lightman314.lightmanscurrency.common.capability.wallet.WalletCapability",
                "io.github.lightman314.lightmanscurrency.api.misc.player.WalletCapability"
        };
        for (String clsName : walletCapCandidates) {
            try {
                Class<?> capCls = Class.forName(clsName);
                Method lazyGet = capCls.getMethod("lazyGetWalletHandler", LivingEntity.class);
                walletCapLazyGet = lazyGet;
                SynotaCore.LOGGER.debug("Hooked Lightman's Currency WalletCapability via {}", clsName);
                break;
            } catch (Throwable ignored) {
            }
        }

        // 3. Lightman's 2.3+ WalletHandler.get(LivingEntity) fallback
        String[] walletAttachCandidates = {
                "io.github.lightman314.lightmanscurrency.common.attachments.WalletHandler",
                "io.github.lightman314.lightmanscurrency.common.capability.wallet.WalletHandler"
        };
        for (String clsName : walletAttachCandidates) {
            try {
                Class<?> handlerCls = Class.forName(clsName);
                Method getM = handlerCls.getMethod("get", LivingEntity.class);
                walletAttachGet = getM;
                SynotaCore.LOGGER.debug("Hooked Lightman's Currency WalletHandler.get via {}", clsName);
                break;
            } catch (Throwable ignored) {
            }
        }
    }

    /**
     * Package-agnostic runtime probe: inspects the actual runtime class hierarchy of a wallet ItemStack
     * so Lightman's Currency updates that move WalletItem packages still bind natively!
     */
    private static void probeWalletItemClassIfNeeded(ItemStack walletStack) {
        if (walletItemClassProbed || walletItemGetDataWrapper != null || walletItemGetInventory != null) return;
        walletItemClassProbed = true;
        Class<?> cls = walletStack.getItem().getClass();
        while (cls != null && cls != Object.class) {
            try {
                Method m = cls.getMethod("getDataWrapper", ItemStack.class);
                Class<?> wrapperCls = m.getReturnType();
                Method getC = wrapperCls.getMethod("getContents");
                Method setC = findSetContentsMethod(wrapperCls);
                if (setC != null) {
                    walletItemGetDataWrapper = m;
                    dataWrapperGetContents = getC;
                    dataWrapperSetContents = setC;
                    SynotaCore.LOGGER.debug("Dynamically hooked WalletDataWrapper on {}", cls.getName());
                    return;
                }
            } catch (Throwable ignored) {
            }
            try {
                Method getInv = cls.getMethod("getWalletInventory", ItemStack.class);
                Method putInv = cls.getMethod("putWalletInventory", ItemStack.class, Container.class);
                walletItemGetInventory = getInv;
                walletItemPutInventory = putInv;
                SynotaCore.LOGGER.debug("Dynamically hooked WalletItem inventory on {}", cls.getName());
                return;
            } catch (Throwable ignored) {
            }
            cls = cls.getSuperclass();
        }
    }

    @Nullable
    private static Method findSetContentsMethod(Class<?> wrapperCls) {
        for (Method m : wrapperCls.getMethods()) {
            if (!"setContents".equals(m.getName())) continue;
            Class<?>[] params = m.getParameterTypes();
            if (params.length == 2
                    && Container.class.isAssignableFrom(params[0])
                    && LivingEntity.class.isAssignableFrom(params[1])) {
                return m;
            }
            if (params.length == 1 && Container.class.isAssignableFrom(params[0])) {
                return m;
            }
        }
        return null;
    }

    private static void initCuriosReflection() {
        if (!ModList.get().isLoaded("curios")) return;
        try {
            Class<?> curiosApi = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            curiosGetInventory = curiosApi.getMethod("getCuriosInventory", LivingEntity.class);
            Class<?> handlerCls = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
            curiosGetStacksHandler = handlerCls.getMethod("getStacksHandler", String.class);
            curiosGetCuriosMap = handlerCls.getMethod("getCurios");
            Class<?> stacksHandlerCls = Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler");
            stacksHandlerGetStacks = stacksHandlerCls.getMethod("getStacks");
            SynotaCore.LOGGER.debug("Hooked Curios API for wallet slot compatibility.");
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("Optional Curios wallet hook skipped: {}", t.getMessage());
        }
    }

    /**
     * Returns true if the player currently has a Lightman's Currency Wallet GUI open,
     * so background ticks never race with an active WalletMenu container.
     */
    public static boolean isWalletMenuOpen(ServerPlayer player) {
        if (player == null || player.containerMenu == null) return false;
        String cls = player.containerMenu.getClass().getName().toLowerCase(Locale.ROOT);
        return cls.contains("lightmanscurrency") && cls.contains("wallet");
    }

    /**
     * Reads the player's currently equipped Lightman's Currency wallet (native wallet slot or Curios slot).
     */
    public static ItemStack getEquippedWallet(ServerPlayer player) {
        if (player == null) return ItemStack.EMPTY;
        ensureInit();

        // 1. Lightman's native WalletCapability (also delegates to Curios when active)
        ItemStack viaLightmans = getEquippedViaLightmans(player);
        if (!viaLightmans.isEmpty() && TerrariaCoinHelper.isLightmansWallet(viaLightmans)) {
            return viaLightmans;
        }

        // 2. Direct Curios slot scan fallback
        ItemStack viaCurios = getEquippedViaCurios(player);
        if (!viaCurios.isEmpty() && TerrariaCoinHelper.isLightmansWallet(viaCurios)) {
            return viaCurios;
        }

        return ItemStack.EMPTY;
    }

    /**
     * Sets (or clears with ItemStack.EMPTY) the player's equipped wallet slot.
     * Returns true if successfully written to either Lightman's native slot or Curios wallet slot.
     */
    public static boolean setEquippedWallet(ServerPlayer player, ItemStack newWallet) {
        if (player == null) return false;
        ensureInit();

        if (setEquippedViaLightmans(player, newWallet)) {
            return true;
        }
        return setEquippedViaCurios(player, newWallet);
    }

    private static ItemStack getEquippedViaLightmans(ServerPlayer player) {
        Object handler = resolveLightmansWalletHandler(player);
        if (handler == null) return ItemStack.EMPTY;
        try {
            if (walletHandlerGetWallet == null) {
                walletHandlerGetWallet = handler.getClass().getMethod("getWallet");
            }
            Object res = walletHandlerGetWallet.invoke(handler);
            if (res instanceof ItemStack stack) {
                return stack;
            }
        } catch (Throwable ignored) {
        }
        return ItemStack.EMPTY;
    }

    private static boolean setEquippedViaLightmans(ServerPlayer player, ItemStack newWallet) {
        Object handler = resolveLightmansWalletHandler(player);
        if (handler == null) return false;
        try {
            if (walletHandlerSetWallet == null) {
                walletHandlerSetWallet = handler.getClass().getMethod("setWallet", ItemStack.class);
            }
            walletHandlerSetWallet.invoke(handler, newWallet);
            return true;
        } catch (Throwable ignored) {
        }
        return false;
    }

    @Nullable
    private static Object resolveLightmansWalletHandler(ServerPlayer player) {
        if (walletCapLazyGet != null) {
            try {
                Object lazyObj = walletCapLazyGet.invoke(null, player);
                if (lazyObj instanceof LazyOptional<?> opt && opt.isPresent()) {
                    Object handler = opt.orElse(null);
                    if (handler != null) return handler;
                }
            } catch (Throwable ignored) {
            }
        }
        if (walletAttachGet != null) {
            try {
                Object handler = walletAttachGet.invoke(null, player);
                if (handler != null) return handler;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static ItemStack getEquippedViaCurios(ServerPlayer player) {
        if (curiosGetInventory == null || stacksHandlerGetStacks == null) return ItemStack.EMPTY;
        try {
            Object lazyObj = curiosGetInventory.invoke(null, player);
            if (!(lazyObj instanceof LazyOptional<?> opt) || !opt.isPresent()) return ItemStack.EMPTY;
            Object curiosHandler = opt.orElse(null);
            if (curiosHandler == null) return ItemStack.EMPTY;

            // Check canonical "wallet" curio slot first
            if (curiosGetStacksHandler != null) {
                Object optSlot = curiosGetStacksHandler.invoke(curiosHandler, "wallet");
                if (optSlot instanceof Optional<?> slotOpt && slotOpt.isPresent()) {
                    ItemStack found = findWalletInCurioHandler(slotOpt.get());
                    if (!found.isEmpty()) return found;
                }
            }

            // Fallback: scan all curio slots for a wallet item
            if (curiosGetCuriosMap != null) {
                Object mapObj = curiosGetCuriosMap.invoke(curiosHandler);
                if (mapObj instanceof Map<?, ?> map) {
                    for (Object slotHandler : map.values()) {
                        ItemStack found = findWalletInCurioHandler(slotHandler);
                        if (!found.isEmpty()) return found;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack findWalletInCurioHandler(Object slotHandler) throws Exception {
        Object stacksObj = stacksHandlerGetStacks.invoke(slotHandler);
        if (stacksObj instanceof IItemHandlerModifiable inv) {
            for (int i = 0; i < inv.getSlots(); i++) {
                ItemStack st = inv.getStackInSlot(i);
                if (TerrariaCoinHelper.isLightmansWallet(st)) {
                    return st;
                }
            }
        }
        return ItemStack.EMPTY;
    }

    private static boolean setEquippedViaCurios(ServerPlayer player, ItemStack newWallet) {
        if (curiosGetInventory == null || stacksHandlerGetStacks == null) return false;
        try {
            Object lazyObj = curiosGetInventory.invoke(null, player);
            if (!(lazyObj instanceof LazyOptional<?> opt) || !opt.isPresent()) return false;
            Object curiosHandler = opt.orElse(null);
            if (curiosHandler == null) return false;

            // If clearing or replacing an existing wallet, find where it currently sits
            if (curiosGetCuriosMap != null) {
                Object mapObj = curiosGetCuriosMap.invoke(curiosHandler);
                if (mapObj instanceof Map<?, ?> map) {
                    for (Object slotHandler : map.values()) {
                        Object stacksObj = stacksHandlerGetStacks.invoke(slotHandler);
                        if (stacksObj instanceof IItemHandlerModifiable inv) {
                            for (int i = 0; i < inv.getSlots(); i++) {
                                if (TerrariaCoinHelper.isLightmansWallet(inv.getStackInSlot(i))) {
                                    inv.setStackInSlot(i, newWallet);
                                    return true;
                                }
                            }
                        }
                    }
                }
            }

            // If equipping into an empty "wallet" curio slot
            if (!newWallet.isEmpty() && curiosGetStacksHandler != null) {
                Object optSlot = curiosGetStacksHandler.invoke(curiosHandler, "wallet");
                if (optSlot instanceof Optional<?> slotOpt && slotOpt.isPresent()) {
                    Object stacksObj = stacksHandlerGetStacks.invoke(slotOpt.get());
                    if (stacksObj instanceof IItemHandlerModifiable inv && inv.getSlots() > 0 && inv.getStackInSlot(0).isEmpty()) {
                        inv.setStackInSlot(0, newWallet);
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /**
     * Reads all item slots currently stored inside a Lightman's Currency wallet ItemStack.
     */
    public static WalletContents readWalletInventory(ItemStack walletStack) {
        if (!TerrariaCoinHelper.isLightmansWallet(walletStack)) {
            return new WalletContents(List.of(), 0);
        }
        ensureInit();
        probeWalletItemClassIfNeeded(walletStack);

        // 1. Native Lightman's 2.2/2.3 WalletDataWrapper
        if (walletItemGetDataWrapper != null && dataWrapperGetContents != null) {
            try {
                Object wrapper = walletItemGetDataWrapper.invoke(null, walletStack);
                if (wrapper != null) {
                    Object contObj = dataWrapperGetContents.invoke(wrapper);
                    if (contObj instanceof Container container) {
                        int size = container.getContainerSize();
                        List<ItemStack> items = new ArrayList<>(size);
                        for (int i = 0; i < size; i++) {
                            items.add(container.getItem(i).copy());
                        }
                        return new WalletContents(items, size);
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        // 2. Legacy Lightman's WalletItem.getWalletInventory
        if (walletItemGetInventory != null) {
            try {
                Object contObj = walletItemGetInventory.invoke(null, walletStack);
                if (contObj instanceof Container container) {
                    int size = container.getContainerSize();
                    List<ItemStack> items = new ArrayList<>(size);
                    for (int i = 0; i < size; i++) {
                        items.add(container.getItem(i).copy());
                    }
                    return new WalletContents(items, size);
                }
            } catch (Throwable ignored) {
            }
        }

        // 3. Direct NBT "Items" fallback
        return readWalletFromNbt(walletStack);
    }

    /**
     * Writes updated item slots back into a Lightman's Currency wallet ItemStack.
     */
    public static boolean writeWalletInventory(ItemStack walletStack, List<ItemStack> slots, @Nullable LivingEntity owner) {
        if (!TerrariaCoinHelper.isLightmansWallet(walletStack)) return false;
        ensureInit();
        probeWalletItemClassIfNeeded(walletStack);

        int cap = Math.max(slots.size(), guessDefaultWalletSlots(walletStack));
        SimpleContainer container = new SimpleContainer(cap);
        for (int i = 0; i < Math.min(slots.size(), cap); i++) {
            container.setItem(i, slots.get(i).copy());
        }

        // 1. Native Lightman's 2.2/2.3 WalletDataWrapper
        if (walletItemGetDataWrapper != null && dataWrapperSetContents != null) {
            try {
                Object wrapper = walletItemGetDataWrapper.invoke(null, walletStack);
                if (wrapper != null) {
                    if (dataWrapperSetContents.getParameterCount() == 2) {
                        dataWrapperSetContents.invoke(wrapper, container, owner);
                    } else {
                        dataWrapperSetContents.invoke(wrapper, container);
                    }
                    return true;
                }
            } catch (Throwable ignored) {
            }
        }

        // 2. Legacy Lightman's WalletItem.putWalletInventory
        if (walletItemPutInventory != null) {
            try {
                walletItemPutInventory.invoke(null, walletStack, container);
                return true;
            } catch (Throwable ignored) {
            }
        }

        // 3. Direct NBT "Items" fallback
        writeWalletToNbt(walletStack, slots);
        return true;
    }

    private static WalletContents readWalletFromNbt(ItemStack walletStack) {
        int cap = guessDefaultWalletSlots(walletStack);
        CompoundTag tag = walletStack.getTag();
        NonNullList<ItemStack> list = NonNullList.withSize(cap, ItemStack.EMPTY);
        if (tag != null && tag.contains("Items", Tag.TAG_LIST)) {
            ListTag itemsTag = tag.getList("Items", Tag.TAG_COMPOUND);
            int maxSlot = cap - 1;
            for (int i = 0; i < itemsTag.size(); i++) {
                CompoundTag entry = itemsTag.getCompound(i);
                int slot = entry.getInt("Slot");
                if (slot > maxSlot) {
                    maxSlot = slot;
                }
            }
            if (maxSlot + 1 > cap) {
                cap = maxSlot + 1;
                list = NonNullList.withSize(cap, ItemStack.EMPTY);
            }
            for (int i = 0; i < itemsTag.size(); i++) {
                CompoundTag entry = itemsTag.getCompound(i);
                int slot = entry.getInt("Slot");
                if (slot >= 0 && slot < cap) {
                    list.set(slot, ItemStack.of(entry));
                }
            }
        }
        return new WalletContents(new ArrayList<>(list), cap);
    }

    private static void writeWalletToNbt(ItemStack walletStack, List<ItemStack> slots) {
        CompoundTag tag = walletStack.getOrCreateTag();
        ListTag listTag = new ListTag();
        for (int i = 0; i < slots.size(); i++) {
            ItemStack st = slots.get(i);
            if (!st.isEmpty()) {
                CompoundTag entry = new CompoundTag();
                entry.putByte("Slot", (byte) i);
                st.save(entry);
                listTag.add(entry);
            }
        }
        tag.put("Items", listTag);
    }

    private static int guessDefaultWalletSlots(ItemStack walletStack) {
        String id = String.valueOf(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(walletStack.getItem()));
        if (id.contains("nether_star") || id.contains("ender_dragon")) return 36;
        if (id.contains("netherite")) return 30;
        if (id.contains("diamond")) return 24;
        if (id.contains("emerald")) return 18;
        if (id.contains("gold")) return 12;
        if (id.contains("iron")) return 12;
        if (id.contains("copper")) return 6;
        return 6;
    }

    /**
     * Reads Lightman's Currency's custom "coinDropPercent" gamerule via vanilla GameRules visitor (zero reflection).
     */
    public static int getLightmansCoinDropPercent(ServerLevel level) {
        AtomicInteger found = new AtomicInteger(0);
        GameRules rules = level.getGameRules();
        GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
            @Override
            public void visitInteger(GameRules.Key<GameRules.IntegerValue> key, GameRules.Type<GameRules.IntegerValue> type) {
                if ("coinDropPercent".equalsIgnoreCase(key.getId())) {
                    found.set(rules.getInt(key));
                }
            }
        });
        return found.get();
    }

    /**
     * Reads Lightman's Currency's custom "keepWallet" gamerule via vanilla GameRules visitor (zero reflection).
     */
    public static boolean isLightmansKeepWalletEnabled(ServerLevel level) {
        AtomicBoolean found = new AtomicBoolean(false);
        GameRules rules = level.getGameRules();
        GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
            @Override
            public void visitBoolean(GameRules.Key<GameRules.BooleanValue> key, GameRules.Type<GameRules.BooleanValue> type) {
                if ("keepWallet".equalsIgnoreCase(key.getId())) {
                    found.set(rules.getBoolean(key));
                }
            }
        });
        return found.get();
    }

    /**
     * Sums total Terraria copper value stored inside a wallet ItemStack.
     */
    public static long getWalletCopperValue(ItemStack walletStack) {
        WalletContents contents = readWalletInventory(walletStack);
        long total = 0L;
        for (ItemStack st : contents.slots()) {
            total += TerrariaCoinHelper.getStackCopperValue(st);
        }
        return total;
    }

    /**
     * Returns whether Synota's Auto Pick-Up toggle is enabled on this wallet (defaults to true for all wallet tiers).
     */
    public static boolean isAutoPickupEnabled(ItemStack walletStack) {
        if (!TerrariaCoinHelper.isLightmansWallet(walletStack)) return false;
        CompoundTag tag = walletStack.getTag();
        return tag == null || !tag.contains(NBT_AUTO_PICKUP) || tag.getBoolean(NBT_AUTO_PICKUP);
    }

    /**
     * Persists Synota's Auto Pick-Up flag on a wallet ItemStack's NBT.
     */
    public static void setAutoPickupEnabled(ItemStack walletStack, boolean enabled) {
        if (!TerrariaCoinHelper.isLightmansWallet(walletStack)) return;
        walletStack.getOrCreateTag().putBoolean(NBT_AUTO_PICKUP, enabled);
    }

    /**
     * Locates the ItemStack backing the player's currently open Lightman's Currency WalletMenu
     * (works for both equipped wallets and wallets right-clicked from main/offhand inventory).
     */
    public static ItemStack resolveOpenWalletStack(ServerPlayer player) {
        if (player == null || !isWalletMenuOpen(player)) return ItemStack.EMPTY;

        // 1. Probe Lightman's WalletMenuBase.getWallet() reflectively (exact authoritative reference!)
        Object menu = player.containerMenu;
        for (String methodName : new String[]{"getWallet", "getWalletItem"}) {
            try {
                Method m = menu.getClass().getMethod(methodName);
                Object res = m.invoke(menu);
                if (res instanceof ItemStack st && TerrariaCoinHelper.isLightmansWallet(st)) {
                    return st;
                }
            } catch (Throwable ignored) {
            }
        }

        // 2. Fallback: check held hands first, then equipped wallet slot
        if (TerrariaCoinHelper.isLightmansWallet(player.getMainHandItem())) {
            return player.getMainHandItem();
        }
        if (TerrariaCoinHelper.isLightmansWallet(player.getOffhandItem())) {
            return player.getOffhandItem();
        }
        return getEquippedWallet(player);
    }

    /**
     * Syncs a mutated open wallet ItemStack (e.g. after toggling synota_auto_pickup) back to its slot/capability.
     */
    public static void syncOpenWalletStack(ServerPlayer player, ItemStack walletStack) {
        if (player == null || !TerrariaCoinHelper.isLightmansWallet(walletStack)) return;

        boolean syncedEquipped = false;
        if (isWalletMenuOpen(player)) {
            try {
                Method isEq = player.containerMenu.getClass().getMethod("isEquippedWallet");
                Object res = isEq.invoke(player.containerMenu);
                if (res instanceof Boolean b && b) {
                    setEquippedWallet(player, walletStack);
                    syncedEquipped = true;
                }
            } catch (Throwable ignored) {
            }
        }
        if (!syncedEquipped) {
            ItemStack eq = getEquippedWallet(player);
            if (!eq.isEmpty() && eq == walletStack) {
                setEquippedWallet(player, walletStack);
            } else {
                player.getInventory().setChanged();
            }
        }
    }

    /**
     * Returns all live coin Slot instances inside the player's currently open WalletMenu
     * (strictly excluding player inventory slots and non-coin upgrade/display slots).
     */
    public static List<Slot> getLiveWalletCoinSlots(ServerPlayer player) {
        List<Slot> result = new ArrayList<>();
        if (player == null || !isWalletMenuOpen(player)) return result;

        Item copperItem = ForgeRegistries.ITEMS.getValue(TerrariaCoinHelper.COPPER_RL);
        ItemStack copperProbe = copperItem != null ? new ItemStack(copperItem) : ItemStack.EMPTY;

        for (Slot slot : player.containerMenu.slots) {
            if (slot == null || slot.container == player.getInventory()) continue;
            if (slot.getMaxStackSize() <= 1) continue;
            ItemStack cur = slot.getItem();
            if ((!cur.isEmpty() && TerrariaCoinHelper.isCoreTerrariaCoin(cur))
                    || (!copperProbe.isEmpty() && slot.mayPlace(copperProbe))) {
                result.add(slot);
            }
        }
        return result;
    }
}
