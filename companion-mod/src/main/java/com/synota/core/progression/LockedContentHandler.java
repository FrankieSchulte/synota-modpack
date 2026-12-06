package com.synota.core.progression;

import com.synota.core.SynotaCore;
import com.synota.core.config.SynotaConfig;
import com.synota.core.network.ShowToastPacket;
import com.synota.core.network.SynotaNetwork;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CartographyTableBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.LoomBlock;
import net.minecraft.world.level.block.SmithingTableBlock;
import net.minecraft.world.level.block.StonecutterBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Canonical data-driven Tier lock tags (#synota:tier_1..5_locked items, #synota:tier_1..4_ores blocks),
 * hard server-side combat / item-use / armor-slot enforcement (Epic Fight Battle Mode safe),
 * and non-X-ray server feedback when an under-tiered player breaks a disguised locked ore vein.
 */
public final class LockedContentHandler {
    public static final TagKey<Item> TIER_0_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_0"));
    public static final TagKey<Item> TIER_1_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_1"));
    public static final TagKey<Item> TIER_2_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_2"));
    public static final TagKey<Item> TIER_3_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_3"));
    public static final TagKey<Item> TIER_4_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_4"));
    public static final TagKey<Item> TIER_5_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_5"));

    public static final TagKey<Item> TIER_1_LOCKED_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_1_locked"));
    public static final TagKey<Item> TIER_2_LOCKED_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_2_locked"));
    public static final TagKey<Item> TIER_3_LOCKED_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_3_locked"));
    public static final TagKey<Item> TIER_4_LOCKED_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_4_locked"));
    public static final TagKey<Item> TIER_5_LOCKED_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_5_locked"));

    public static final TagKey<Block> TIER_1_ORES = BlockTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_1_ores"));
    public static final TagKey<Block> TIER_2_ORES = BlockTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_2_ores"));
    public static final TagKey<Block> TIER_3_ORES = BlockTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_3_ores"));
    public static final TagKey<Block> TIER_4_ORES = BlockTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_4_ores"));

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
    };

    private static final long LOCK_FEEDBACK_COOLDOWN_MS = 1500L;

    private final Map<String, Long> lastOreHintByPlayerTier = new ConcurrentHashMap<>();
    private final Map<String, Long> lastLockFeedbackByKey = new ConcurrentHashMap<>();

    // Cached reflective access to AStages' live AOreManager so the "Vein crumbled to stone"
    // toast only ever fires when AStages is actually hiding/disguising that ore for the player.
    private static volatile boolean astagesOreLookupInitialized = false;
    private static volatile Object astagesOreManagerInstance = null;
    private static volatile Method astagesHolderServerAndPlayer = null;
    private static volatile Method astagesOreGetRestriction = null;

    private Method curiosGetInventoryMethod;
    private Method curiosSetEquippedMethod;
    private Method curiosGetCuriosMapMethod;
    private Method curioStacksHandlerGetStacksMethod;
    private Method curioDynamicGetSlotsMethod;
    private Method curioDynamicGetStackInSlotMethod;

    /**
     * Registers reflection-safe mod-specific weapon/curio/spell lock listeners:
     * - Scorched Guns {@code GunFireEvent.Pre} (custom network packet bypasses RightClickItem)
     * - Curios {@code CurioCanEquipEvent} &amp; {@code CurioChangeEvent} (prevents dragging locked curios/spellbooks into Curios slots)
     * - Iron's Spellbooks {@code SpellPreCastEvent} (prevents keybind casting from locked Curios spellbooks or held staves/scrolls)
     */
    public void registerDynamicModListeners() {
        if (ModList.get().isLoaded("scguns")) {
            initScorchedGunsFireLock();
        }
        if (ModList.get().isLoaded("curios")) {
            initCuriosEquipLock();
        }
        if (ModList.get().isLoaded("irons_spellbooks")) {
            initIronsSpellsCastLock();
        }
    }

    private <T extends Event> void addHighPriorityListener(Class<T> eventClass, Consumer<T> handler) {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, eventClass, handler);
    }

    private void initScorchedGunsFireLock() {
        try {
            Class<? extends Event> gunFirePreClass =
                    Class.forName("top.ribs.scguns.event.GunFireEvent$Pre").asSubclass(Event.class);
            Method getEntity = gunFirePreClass.getMethod("getEntity");
            Method getStack = gunFirePreClass.getMethod("getStack");

            addHighPriorityListener(gunFirePreClass, evt -> {
                try {
                    Object entityObj = getEntity.invoke(evt);
                    if (!(entityObj instanceof ServerPlayer player)) return;
                    if (player.isCreative() || player.isSpectator()) return;

                    Object stackObj = getStack.invoke(evt);
                    ItemStack stack = (stackObj instanceof ItemStack is && !is.isEmpty())
                            ? is
                            : player.getMainHandItem();
                    int reqTier = getRequiredTierForItem(stack);
                    if (reqTier <= 0) return;

                    int partyTier = ProgressionSyncHandler.getPartyTier(player);
                    if (partyTier >= reqTier) return;

                    if (evt instanceof ICancellableEvent cancellable) {
                        cancellable.setCanceled(true);
                    }
                    sendLockedToast(player, "firearm", reqTier, "to fire");
                } catch (Throwable t) {
                    SynotaCore.LOGGER.debug("Error checking Scorched Guns tier lock: {}", t.toString());
                }
            });
            SynotaCore.LOGGER.info("Synota LockedContentHandler hooked Scorched Guns GunFireEvent.Pre for tier firearm locks.");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("Could not initialize Scorched Guns fire lock hook: {}", t.toString());
        }
    }

    private void initCuriosEquipLock() {
        try {
            Class<?> curiosApiClass = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            Class<?> handlerClass = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
            Class<?> stacksHandlerClass = Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler");
            Class<?> dynamicHandlerClass = Class.forName("top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler");

            curiosGetInventoryMethod = curiosApiClass.getMethod("getCuriosInventory", net.minecraft.world.entity.LivingEntity.class);
            curiosSetEquippedMethod = handlerClass.getMethod("setEquippedCurio", String.class, int.class, ItemStack.class);
            curiosGetCuriosMapMethod = handlerClass.getMethod("getCurios");
            curioStacksHandlerGetStacksMethod = stacksHandlerClass.getMethod("getStacks");
            curioDynamicGetSlotsMethod = dynamicHandlerClass.getMethod("getSlots");
            curioDynamicGetStackInSlotMethod = dynamicHandlerClass.getMethod("getStackInSlot", int.class);

            Class<? extends Event> canEquipClass =
                    Class.forName("top.theillusivec4.curios.api.event.CurioCanEquipEvent").asSubclass(Event.class);
            Method canEquipGetEntity = canEquipClass.getMethod("getEntity");
            Method canEquipGetStack = canEquipClass.getMethod("getStack");
            Method canEquipSetResult = canEquipClass.getMethod("setEquipResult", TriState.class);

            addHighPriorityListener(canEquipClass, evt -> {
                try {
                    Object ent = canEquipGetEntity.invoke(evt);
                    if (!(ent instanceof ServerPlayer player)) return;
                    if (player.isCreative() || player.isSpectator()) return;

                    Object stackObj = canEquipGetStack.invoke(evt);
                    if (!(stackObj instanceof ItemStack stack) || stack.isEmpty()) return;

                    int reqTier = getRequiredTierForItem(stack);
                    if (reqTier <= 0) return;

                    int partyTier = ProgressionSyncHandler.getPartyTier(player);
                    if (partyTier >= reqTier) return;

                    canEquipSetResult.invoke(evt, TriState.FALSE);
                    sendLockedToast(player, "curio", reqTier, "to equip");
                } catch (Throwable t) {
                    SynotaCore.LOGGER.debug("Error checking CurioCanEquipEvent tier lock: {}", t.toString());
                }
            });

            Class<? extends Event> changeClass =
                    Class.forName("top.theillusivec4.curios.api.event.CurioChangeEvent").asSubclass(Event.class);
            Method changeGetEntity = changeClass.getMethod("getEntity");
            Method changeGetId = changeClass.getMethod("getIdentifier");
            Method changeGetSlot = changeClass.getMethod("getSlotIndex");
            Method changeGetTo = changeClass.getMethod("getTo");

            addHighPriorityListener(changeClass, evt -> {
                try {
                    Object ent = changeGetEntity.invoke(evt);
                    if (!(ent instanceof ServerPlayer player)) return;
                    if (player.isCreative() || player.isSpectator()) return;

                    Object toObj = changeGetTo.invoke(evt);
                    if (!(toObj instanceof ItemStack toStack) || toStack.isEmpty()) return;

                    int reqTier = getRequiredTierForItem(toStack);
                    if (reqTier <= 0) return;

                    int partyTier = ProgressionSyncHandler.getPartyTier(player);
                    if (partyTier >= reqTier) return;

                    String slotId = String.valueOf(changeGetId.invoke(evt));
                    int slotIdx = (Integer) changeGetSlot.invoke(evt);
                    Object optObj = curiosGetInventoryMethod.invoke(null, player);
                    if (optObj instanceof java.util.Optional<?> opt && opt.isPresent()) {
                        ItemStack bounce = toStack.copy();
                        curiosSetEquippedMethod.invoke(opt.get(), slotId, slotIdx, ItemStack.EMPTY);
                        returnItemSafely(player, bounce);
                        syncPlayerInventory(player);
                        sendLockedToast(player, "curio", reqTier, "to equip");
                    }
                } catch (Throwable t) {
                    SynotaCore.LOGGER.debug("Error checking CurioChangeEvent tier lock: {}", t.toString());
                }
            });
            SynotaCore.LOGGER.info("Synota LockedContentHandler hooked Curios CurioCanEquipEvent & CurioChangeEvent for tier curio/spellbook locks.");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("Could not initialize Curios tier lock hook: {}", t.toString());
        }
    }

    private void initIronsSpellsCastLock() {
        try {
            Class<? extends Event> preCastClass =
                    Class.forName("io.redspace.ironsspellbooks.api.events.SpellPreCastEvent").asSubclass(Event.class);
            Method getEntity = preCastClass.getMethod("getEntity");
            Method getCastSource = preCastClass.getMethod("getCastSource");

            addHighPriorityListener(preCastClass, evt -> {
                try {
                    Object ent = getEntity.invoke(evt);
                    if (!(ent instanceof ServerPlayer player)) return;
                    if (player.isCreative() || player.isSpectator()) return;

                    int partyTier = ProgressionSyncHandler.getPartyTier(player);
                    String castSourceName = String.valueOf(getCastSource.invoke(evt));
                    int lockedTier = 0;

                    // 1. Check held casting item (scroll, staff, wand, spellblade, spellbook in hand)
                    if (!"SPELLBOOK".equalsIgnoreCase(castSourceName)) {
                        int mainReq = getRequiredTierForItem(player.getMainHandItem());
                        if (mainReq > partyTier) lockedTier = Math.max(lockedTier, mainReq);
                        int offReq = getRequiredTierForItem(player.getOffhandItem());
                        if (offReq > partyTier) lockedTier = Math.max(lockedTier, offReq);
                    }

                    // 2. Check equipped Curios spellbook slot (bounces any illegally equipped spellbook too)
                    int curioReq = findHighestLockedCurioTier(player, partyTier, "spellbook");
                    if (curioReq > partyTier) {
                        lockedTier = Math.max(lockedTier, curioReq);
                        enforceEquippedCurios(player);
                    }

                    if (lockedTier > partyTier) {
                        if (evt instanceof ICancellableEvent cancellable) {
                            cancellable.setCanceled(true);
                        }
                        sendLockedToast(player, "spell", lockedTier, "to cast");
                    }
                } catch (Throwable t) {
                    SynotaCore.LOGGER.debug("Error checking Iron's Spells SpellPreCastEvent tier lock: {}", t.toString());
                }
            });
            SynotaCore.LOGGER.info("Synota LockedContentHandler hooked Iron's Spells SpellPreCastEvent for tier spellbook/cast locks.");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("Could not initialize Iron's Spells pre-cast tier lock hook: {}", t.toString());
        }
    }

    private int findHighestLockedCurioTier(ServerPlayer player, int partyTier, String filterSlotId) {
        if (curiosGetInventoryMethod == null || curiosGetCuriosMapMethod == null) return 0;
        int highest = 0;
        try {
            Object optObj = curiosGetInventoryMethod.invoke(null, player);
            if (!(optObj instanceof java.util.Optional<?> opt) || opt.isEmpty()) return 0;
            Object mapObj = curiosGetCuriosMapMethod.invoke(opt.get());
            if (!(mapObj instanceof Map<?, ?> map)) return 0;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String slotId = String.valueOf(entry.getKey());
                if (filterSlotId != null && !filterSlotId.equals(slotId)) continue;
                Object stacks = curioStacksHandlerGetStacksMethod.invoke(entry.getValue());
                int count = (Integer) curioDynamicGetSlotsMethod.invoke(stacks);
                for (int i = 0; i < count; i++) {
                    Object stackObj = curioDynamicGetStackInSlotMethod.invoke(stacks, i);
                    if (stackObj instanceof ItemStack is && !is.isEmpty()) {
                        int req = getRequiredTierForItem(is);
                        if (req > partyTier) highest = Math.max(highest, req);
                    }
                }
            }
        } catch (Throwable ignored) {}
        return highest;
    }

    private void enforceEquippedCurios(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) return;
        if (curiosGetInventoryMethod == null || curiosGetCuriosMapMethod == null || curiosSetEquippedMethod == null) return;
        int partyTier = ProgressionSyncHandler.getPartyTier(player);
        int highestLockedTier = 0;
        try {
            Object optObj = curiosGetInventoryMethod.invoke(null, player);
            if (!(optObj instanceof java.util.Optional<?> opt) || opt.isEmpty()) return;
            Object handler = opt.get();
            Object mapObj = curiosGetCuriosMapMethod.invoke(handler);
            if (!(mapObj instanceof Map<?, ?> map)) return;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String slotId = String.valueOf(entry.getKey());
                Object stacks = curioStacksHandlerGetStacksMethod.invoke(entry.getValue());
                int count = (Integer) curioDynamicGetSlotsMethod.invoke(stacks);
                for (int i = 0; i < count; i++) {
                    Object stackObj = curioDynamicGetStackInSlotMethod.invoke(stacks, i);
                    if (stackObj instanceof ItemStack is && !is.isEmpty()) {
                        int req = getRequiredTierForItem(is);
                        if (req > partyTier) {
                            ItemStack bounce = is.copy();
                            curiosSetEquippedMethod.invoke(handler, slotId, i, ItemStack.EMPTY);
                            returnItemSafely(player, bounce);
                            highestLockedTier = Math.max(highestLockedTier, req);
                        }
                    }
                }
            }
            if (highestLockedTier > 0) {
                syncPlayerInventory(player);
                sendLockedToast(player, "curio", highestLockedTier, "to equip");
            }
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("Error enforcing equipped Curios on login/respawn: {}", t.toString());
        }
    }

    public static int getRequiredTierForItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0;
        if (stack.is(TIER_5_LOCKED_ITEMS)) return 5;
        if (stack.is(TIER_4_LOCKED_ITEMS)) return 4;
        if (stack.is(TIER_3_LOCKED_ITEMS)) return 3;
        if (stack.is(TIER_2_LOCKED_ITEMS)) return 2;
        if (stack.is(TIER_1_LOCKED_ITEMS)) return 1;
        return 0;
    }

    /**
     * Resolves the progression display tier (0..5) for JEI-searchable tooltip badges,
     * covering #synota:tier_0..5 and #synota:tier_1..5_locked.
     * Returns -1 if the item is not assigned to any Synota tier tag.
     */
    public static int getDisplayTierForItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return -1;
        int lockedTier = getRequiredTierForItem(stack);
        if (lockedTier > 0) return lockedTier;
        if (stack.is(TIER_5_ITEMS)) return 5;
        if (stack.is(TIER_4_ITEMS)) return 4;
        if (stack.is(TIER_3_ITEMS)) return 3;
        if (stack.is(TIER_2_ITEMS)) return 2;
        if (stack.is(TIER_1_ITEMS)) return 1;
        if (stack.is(TIER_0_ITEMS)) return 0;
        return -1;
    }

    public static int getRequiredTierForOre(BlockState state) {
        if (state == null) return 0;
        if (state.is(TIER_4_ORES)) return 4;
        if (state.is(TIER_3_ORES)) return 3;
        if (state.is(TIER_2_ORES)) return 2;
        if (state.is(TIER_1_ORES)) return 1;
        return 0;
    }

    // ------------------------------------------------------------------------
    // 1. Hard Server-Side Combat Locks (Vanilla + Epic Fight Battle Mode Safe)
    // ------------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onAttackEntity(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.isCreative() || player.isSpectator()) return;

        int partyTier = ProgressionSyncHandler.getPartyTier(player);
        int reqTier = resolveHeldCombatLockTier(player, partyTier);
        if (reqTier <= partyTier) return;

        event.setCanceled(true);
        sendLockedToast(player, "combat", reqTier, "to wield");
    }

    /**
     * Enforces weapon tier locks at LivingIncomingDamageEvent so Epic Fight Battle Mode swings,
     * weapon skills, and projectiles cannot deal damage with locked weapons.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.isCanceled()) return;
        DamageSource source = event.getSource();
        if (source == null || source.is(DamageTypes.THORNS)) return;
        if (!(source.getEntity() instanceof ServerPlayer player)) return;
        if (player.isCreative() || player.isSpectator()) return;
        // Skip indirect passive DoT ticks (burn/poison/wither) with no direct attacker/projectile
        if (source.getDirectEntity() == null) return;

        int partyTier = ProgressionSyncHandler.getPartyTier(player);
        int reqTier = resolveHeldCombatLockTier(player, partyTier);
        if (reqTier <= partyTier) return;

        event.setCanceled(true);
        sendLockedToast(player, "combat", reqTier, "to wield");
    }

    private static int resolveHeldCombatLockTier(ServerPlayer player, int partyTier) {
        ItemStack main = player.getMainHandItem();
        int mainReq = getRequiredTierForItem(main);
        if (mainReq > partyTier) {
            return mainReq;
        }
        ItemStack off = player.getOffhandItem();
        if (off.isEmpty()) return 0;
        // Enforce offhand locked weapon if main hand is empty OR player is dual-wielding a locked non-block combat item
        if (main.isEmpty() || !(off.getItem() instanceof BlockItem)) {
            int offReq = getRequiredTierForItem(off);
            if (offReq > partyTier) {
                return offReq;
            }
        }
        return 0;
    }

    // ------------------------------------------------------------------------
    // 2. Hard Server-Side Item Use, Firearm, Staff & Right-Click Equip Locks
    // ------------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.isCreative() || player.isSpectator()) return;

        ItemStack stack = event.getItemStack();
        int reqTier = getRequiredTierForItem(stack);
        if (reqTier <= 0) return;

        int partyTier = ProgressionSyncHandler.getPartyTier(player);
        if (partyTier >= reqTier) return;

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        boolean armor = isArmorLike(player, stack);
        sendLockedToast(player, armor ? "armor" : "use", reqTier, armor ? "to equip" : "to use");
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.isCreative() || player.isSpectator()) return;

        ItemStack stack = event.getItemStack();
        int reqTier = getRequiredTierForItem(stack);
        if (reqTier <= 0) return;

        int partyTier = ProgressionSyncHandler.getPartyTier(player);
        if (partyTier >= reqTier) return;

        // Always deny using/placing/firing/equipping the locked item on a block
        event.setUseItem(TriState.FALSE);

        // Allow opening chests, crafting tables, doors, ATMs, and waystones while holding locked loot (when not sneaking)
        if (!player.isSecondaryUseActive() && isInteractiveBlock(event.getLevel(), event.getPos())) {
            return;
        }

        event.setUseBlock(TriState.FALSE);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        boolean armor = isArmorLike(player, stack);
        sendLockedToast(player, armor ? "armor" : "use", reqTier, armor ? "to equip" : "to use");
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.isCreative() || player.isSpectator()) return;
        if (event.getTarget() instanceof AbstractVillager || event.getTarget() instanceof Player) return;

        ItemStack stack = event.getItemStack();
        int reqTier = getRequiredTierForItem(stack);
        if (reqTier <= 0) return;

        int partyTier = ProgressionSyncHandler.getPartyTier(player);
        if (partyTier >= reqTier) return;

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        boolean armor = isArmorLike(player, stack);
        sendLockedToast(player, armor ? "armor" : "use", reqTier, armor ? "to equip" : "to use");
    }

    private static boolean isArmorLike(Player player, ItemStack stack) {
        return !stack.isEmpty() && player.getEquipmentSlotForItem(stack).getType() == EquipmentSlot.Type.HUMANOID_ARMOR;
    }

    private static boolean isInteractiveBlock(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (level.getBlockEntity(pos) != null) return true;
        if (state.getMenuProvider(level, pos) != null) return true;
        Block block = state.getBlock();
        return block instanceof DoorBlock
                || block instanceof TrapDoorBlock
                || block instanceof FenceGateBlock
                || block instanceof BedBlock
                || block instanceof CraftingTableBlock
                || block instanceof ButtonBlock
                || block instanceof LeverBlock
                || block instanceof AnvilBlock
                || block instanceof GrindstoneBlock
                || block instanceof LoomBlock
                || block instanceof CartographyTableBlock
                || block instanceof SmithingTableBlock
                || block instanceof StonecutterBlock;
    }

    // ------------------------------------------------------------------------
    // 3. Hard Server-Side Armor Slot Enforcement (Lossless Bounce to Inventory)
    // ------------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.isCreative() || player.isSpectator()) return;

        EquipmentSlot slot = event.getSlot();
        if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) return;

        ItemStack newStack = event.getTo();
        int reqTier = getRequiredTierForItem(newStack);
        if (reqTier <= 0) return;

        int partyTier = ProgressionSyncHandler.getPartyTier(player);
        if (partyTier >= reqTier) return;

        ItemStack bounce = newStack.copy();
        player.setItemSlot(slot, ItemStack.EMPTY);
        returnItemSafely(player, bounce);
        syncPlayerInventory(player);
        sendLockedToast(player, "armor", reqTier, "to equip");
    }

    /**
     * Runs at LOWEST priority so KubeJS/ProgressionSyncHandler tier sync on login finishes first,
     * then safely bounces any pre-equipped locked armor back into the player's inventory.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            enforceEquippedArmor(player);
            enforceEquippedCurios(player);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            enforceEquippedArmor(player);
            enforceEquippedCurios(player);
        }
    }

    private void enforceEquippedArmor(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) return;
        int partyTier = ProgressionSyncHandler.getPartyTier(player);
        int highestLockedTier = 0;

        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack equipped = player.getItemBySlot(slot);
            int reqTier = getRequiredTierForItem(equipped);
            if (reqTier > partyTier) {
                ItemStack bounce = equipped.copy();
                player.setItemSlot(slot, ItemStack.EMPTY);
                returnItemSafely(player, bounce);
                highestLockedTier = Math.max(highestLockedTier, reqTier);
            }
        }

        if (highestLockedTier > 0) {
            syncPlayerInventory(player);
            sendLockedToast(player, "armor", highestLockedTier, "to equip");
        }
    }

    private static void returnItemSafely(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    private static void syncPlayerInventory(ServerPlayer player) {
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        if (player.containerMenu != player.inventoryMenu) {
            player.containerMenu.broadcastChanges();
        }
    }

    private void sendLockedToast(ServerPlayer player, String category, int requiredTier, String actionVerb) {
        long nowMs = Util.getMillis();
        String key = player.getUUID() + ":" + category + ":" + requiredTier;
        Long last = lastLockFeedbackByKey.get(key);
        if (last != null && (nowMs - last) < LOCK_FEEDBACK_COOLDOWN_MS) {
            return;
        }
        lastLockFeedbackByKey.put(key, nowMs);

        FrontierTier tier = FrontierTier.byLevel(requiredTier);
        SynotaNetwork.sendToPlayer(player, new ShowToastPacket(
                ShowToastPacket.Kind.LOCKED,
                "Tier-Locked Equipment",
                "Requires Tier " + tier.roman + " " + actionVerb + " · " + tier.unlockRequirementHint()
        ));
    }

    // ------------------------------------------------------------------------
    // 4. Non-X-Ray Disguised Locked Ore Break Feedback
    // ------------------------------------------------------------------------

    /**
     * Purely observational post-check on ore breaking (never cancels or alters AStages cobblestone drops).
     * Only triggers AFTER a disguised locked ore is already broken, preventing any X-ray scouting while
     * clearly teaching under-tiered miners why the vein crumbled to stone.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled()) return;
        if (!SynotaConfig.SERVER.enableLockedOreBreakFeedback.get()) return;
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        if (player.isCreative() || player.isSpectator()) return;

        int requiredTier = getRequiredTierForOre(event.getState());
        if (requiredTier <= 0) return;

        int playerTier = ProgressionSyncHandler.getPartyTier(player);
        if (playerTier >= requiredTier) return;

        // Verify with AStages that this ore block is actually disguised/restricted for this player.
        // Never show a false "Vein crumbled to stone" toast for ores the player can already see and mine.
        if (!isOreActuallyRestrictedByAStages(player, event.getState())) {
            return;
        }

        long nowMs = Util.getMillis();
        long cooldownMs = SynotaConfig.SERVER.lockedOreHintCooldownSeconds.get() * 1000L;
        String key = player.getUUID() + ":" + requiredTier;
        Long last = lastOreHintByPlayerTier.get(key);
        if (last != null && (nowMs - last) < cooldownMs) {
            return;
        }
        lastOreHintByPlayerTier.put(key, nowMs);

        FrontierTier tier = FrontierTier.byLevel(requiredTier);
        SynotaNetwork.sendToPlayer(player, new ShowToastPacket(
                ShowToastPacket.Kind.LOCKED,
                "Sealed Tier " + tier.roman + " Vein",
                "Vein crumbled to stone · " + tier.unlockRequirementHint()
        ));
    }

    /**
     * Queries AStages' live {@code ARestrictionManager.ORE_INSTANCE.getRestriction(AHolder.serverAndPlayer(player), state)}
     * so we never show a "Vein crumbled to stone" toast when the player can actually see and harvest the ore.
     */
    private static boolean isOreActuallyRestrictedByAStages(ServerPlayer player, BlockState state) {
        if (!ModList.get().isLoaded("astages")) {
            return false;
        }
        try {
            if (!astagesOreLookupInitialized) {
                synchronized (LockedContentHandler.class) {
                    if (!astagesOreLookupInitialized) {
                        Class<?> managerCls = Class.forName("com.alessandro.astages.engine.ARestrictionManager");
                        Object oreManager = managerCls.getField("ORE_INSTANCE").get(null);
                        Class<?> holderCls = Class.forName("com.alessandro.astages.api.holder.AHolder");
                        Method serverAndPlayer = holderCls.getMethod("serverAndPlayer", Player.class);
                        Method getRestriction = oreManager.getClass().getMethod("getRestriction", holderCls, BlockState.class);

                        astagesOreManagerInstance = oreManager;
                        astagesHolderServerAndPlayer = serverAndPlayer;
                        astagesOreGetRestriction = getRestriction;
                        astagesOreLookupInitialized = true;
                    }
                }
            }
            if (astagesOreManagerInstance == null || astagesHolderServerAndPlayer == null || astagesOreGetRestriction == null) {
                return false;
            }
            Object holder = astagesHolderServerAndPlayer.invoke(null, player);
            Object restriction = astagesOreGetRestriction.invoke(astagesOreManagerInstance, holder, state);
            return restriction != null;
        } catch (Throwable t) {
            SynotaCore.LOGGER.debug("[Synota] AStages ore restriction check failed: {}", t.toString());
            return false;
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID uid = event.getEntity().getUUID();
        String prefix = uid + ":";
        lastOreHintByPlayerTier.keySet().removeIf(k -> k.startsWith(prefix));
        lastLockFeedbackByKey.keySet().removeIf(k -> k.startsWith(prefix));
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        lastOreHintByPlayerTier.clear();
        lastLockFeedbackByKey.clear();
    }
}
