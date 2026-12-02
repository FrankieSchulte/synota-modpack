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

    /**
     * Registers reflection-safe mod-specific weapon fire lock listeners (e.g., Scorched Guns Neoforged
     * {@code GunFireEvent.Pre}, which fires via custom network packet rather than vanilla {@code RightClickItem}).
     */
    public void registerDynamicModListeners() {
        if (ModList.get().isLoaded("scguns")) {
            initScorchedGunsFireLock();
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
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            enforceEquippedArmor(player);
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
