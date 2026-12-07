package com.synota.core.economy;

import com.synota.core.config.SynotaConfig;
import com.synota.core.death.DeathStakesHandler;
import com.synota.core.network.SyncCoinBalancePacket;
import com.synota.core.network.SyncWalletUiPacket;
import com.synota.core.network.SynotaNetwork;
import com.synota.core.network.WalletActionPacket;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Unified Terraria 100:1 Coin & Wallet Economy Engine (Copper -> Silver -> Gold -> Platinum):
 * 1. In-Wallet Auto-Convert: Condenses 100:1 inside ALL wallet tiers (from Basic Leather Wallet upward)
 *    immediately when coins are deposited/picked up — including live while WalletMenu is open!
 * 2. Auto Pick-Up Toggle (wallet NBT "synota_auto_pickup", default true): Routes ground Terraria coin
 *    pickups directly into the equipped wallet and condenses 100:1 on arrival.
 * 3. Pickup-Only Loose Coin Condensation: When Auto Pick-Up is OFF (or no wallet is equipped), ground
 *    coin pickups condense 100:1 on pickup ONLY — never re-converting coins sitting in main player
 *    inventory so players can freely hold >100 of any coin tier after breaking coins down or withdrawing!
 * 4. Lossless 100:1 Break Down Action: Splits 1 higher-tier coin into exact 100 (64 + 36) lower-tier
 *    coins inside the wallet (overflowing safely into player inventory) without auto-convert undoing it.
 */
public final class WalletCoinCondenser {
    private static final int CLOSED_CHECK_INTERVAL_TICKS = 10;
    private static final int OPEN_MENU_CHECK_INTERVAL_TICKS = 2;

    private static final Set<UUID> dirtyBalanceSync = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> pendingPickupInventoryCondense = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Long> lastSyncedCopper = new ConcurrentHashMap<>();

    /**
     * After a player clicks "Break Down", suppresses automatic re-condensation for that player's wallet
     * until the wallet's total copper value INCREASES (indicating a fresh coin deposit or pickup).
     */
    private static final Map<UUID, Long> breakdownCeilingCopper = new ConcurrentHashMap<>();

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!player.isAlive()) return;

        UUID uid = player.getUUID();

        // 1. One-shot ground-pickup inventory condense (ONLY when Auto Pick-Up was OFF / no equipped wallet)
        if (pendingPickupInventoryCondense.remove(uid)) {
            if (SynotaConfig.SERVER.enableWalletAutoCondense.get() && condensePlayerInventoryOnce(player)) {
                playCondenseChime(player);
            }
            dirtyBalanceSync.add(uid);
        }

        boolean menuOpen = LightmansWalletBridge.isWalletMenuOpen(player);
        boolean flagged = dirtyBalanceSync.remove(uid);

        if (menuOpen) {
            if (!flagged && ((player.tickCount + player.getId()) % OPEN_MENU_CHECK_INTERVAL_TICKS) != 0) {
                return;
            }
            if (SynotaConfig.SERVER.enableWalletAutoCondense.get()) {
                condenseOpenWalletMenuIfAllowed(player);
            }
            syncCoinBalanceIfChanged(player, false);
            return;
        }

        if (!flagged && ((player.tickCount + player.getId()) % CLOSED_CHECK_INTERVAL_TICKS) != 0) {
            return;
        }

        if (SynotaConfig.SERVER.enableWalletAutoCondense.get()) {
            condenseClosedWalletsIfAllowed(player);
        }

        syncCoinBalanceIfChanged(player, false);
    }

    @SubscribeEvent
    public void onContainerClosed(PlayerContainerEvent.Close event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        dirtyBalanceSync.add(player.getUUID());
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onItemPickup(ItemEntityPickupEvent.Pre event) {
        if (event.canPickup() == TriState.FALSE) return;
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;

        ItemEntity itemEntity = event.getItemEntity();
        ItemStack picked = itemEntity.getItem();
        if (picked.isEmpty()) return;

        if (TerrariaCoinHelper.isLightmansWallet(picked)) {
            dirtyBalanceSync.add(player.getUUID());
            return;
        }

        if (!TerrariaCoinHelper.isCoreTerrariaCoin(picked)) return;

        UUID uid = player.getUUID();
        dirtyBalanceSync.add(uid);

        // Route picked-up Terraria coins directly into equipped wallet if Auto Pick-Up is ON!
        ItemStack equippedWallet = LightmansWalletBridge.getEquippedWallet(player);
        if (TerrariaCoinHelper.isLightmansWallet(equippedWallet)
                && LightmansWalletBridge.isAutoPickupEnabled(equippedWallet)
                && !LightmansWalletBridge.isWalletMenuOpen(player)) {

            // New coin deposit clears any prior Break Down suppression so incoming coins condense cleanly
            breakdownCeilingCopper.remove(uid);

            InsertResult res = insertCoinIntoWalletAndCondense(
                    equippedWallet,
                    picked,
                    player,
                    SynotaConfig.SERVER.enableWalletAutoCondense.get()
            );

            if (res.absorbedCount() > 0) {
                LightmansWalletBridge.setEquippedWallet(player, equippedWallet);

                if (res.remainder().isEmpty()) {
                    // 100% absorbed into wallet — deny vanilla pickup so it never duplicates into inventory
                    picked.setCount(0);
                    itemEntity.discard();
                    event.setCanPickup(TriState.FALSE);
                    player.level().playSound(
                            null,
                            player.getX(), player.getY(), player.getZ(),
                            SoundEvents.ITEM_PICKUP,
                            SoundSource.PLAYERS,
                            0.25f,
                            ((player.getRandom().nextFloat() - player.getRandom().nextFloat()) * 0.7f + 1.0f) * 2.0f
                    );
                } else {
                    // Partial absorption (wallet completely full): let vanilla pick up remainder & condense on pickup
                    picked.setCount(res.remainder().getCount());
                    pendingPickupInventoryCondense.add(uid);
                }

                if (res.condensed()) {
                    playCondenseChime(player);
                }
                syncCoinBalanceIfChanged(player, false);
                return;
            }
        }

        // Auto Pick-Up OFF (or no equipped wallet): allow vanilla inventory pickup + one-shot pickup-only condense
        pendingPickupInventoryCondense.add(uid);
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncCoinBalanceForce(player, true);
        }
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncCoinBalanceForce(player, true);
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID uid = event.getEntity().getUUID();
        dirtyBalanceSync.remove(uid);
        pendingPickupInventoryCondense.remove(uid);
        lastSyncedCopper.remove(uid);
        breakdownCeilingCopper.remove(uid);
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        dirtyBalanceSync.clear();
        pendingPickupInventoryCondense.clear();
        lastSyncedCopper.clear();
        breakdownCeilingCopper.clear();
    }

    // ------------------------------------------------------------------------
    // C2S Wallet Screen Button Actions (Auto Pick-Up Toggle & 100:1 Break Down)
    // ------------------------------------------------------------------------
    public static void handleWalletAction(ServerPlayer player, WalletActionPacket.Action action) {
        if (player == null || !LightmansWalletBridge.isWalletMenuOpen(player)) return;

        ItemStack openWallet = LightmansWalletBridge.resolveOpenWalletStack(player);
        switch (action) {
            case QUERY_STATE -> {
                boolean enabled = TerrariaCoinHelper.isLightmansWallet(openWallet)
                        && LightmansWalletBridge.isAutoPickupEnabled(openWallet);
                SynotaNetwork.sendToPlayer(player, new SyncWalletUiPacket(enabled));
            }
            case TOGGLE_AUTO_PICKUP -> {
                if (!TerrariaCoinHelper.isLightmansWallet(openWallet)) return;
                boolean next = !LightmansWalletBridge.isAutoPickupEnabled(openWallet);
                LightmansWalletBridge.setAutoPickupEnabled(openWallet, next);
                LightmansWalletBridge.syncOpenWalletStack(player, openWallet);
                SynotaNetwork.sendToPlayer(player, new SyncWalletUiPacket(next));
                player.level().playSound(
                        null,
                        player.getX(), player.getY(), player.getZ(),
                        SoundEvents.UI_BUTTON_CLICK.value(),
                        SoundSource.PLAYERS,
                        0.45f,
                        next ? 1.25f : 0.85f
                );
            }
            case BREAK_DOWN_LOWEST -> performBreakDownInOpenWallet(player, false);
            case BREAK_DOWN_HIGHEST -> performBreakDownInOpenWallet(player, true);
        }
    }

    /**
     * Losslessly splits 1 higher-tier coin into exact 100 (64 + 36) lower-tier coins inside the open WalletMenu
     * (overflowing safely into player inventory if wallet slots are full) and suppresses re-condensation
     * until new coins are deposited.
     */
    private static void performBreakDownInOpenWallet(ServerPlayer player, boolean highestFirst) {
        List<Slot> coinSlots = LightmansWalletBridge.getLiveWalletCoinSlots(player);
        if (coinSlots.isEmpty()) return;

        // Ordered Silver -> Gold -> Platinum (lowest first) or Platinum -> Gold -> Silver (highest first)
        String[] fromIds = highestFirst
                ? new String[]{TerrariaCoinHelper.PLATINUM_ID, TerrariaCoinHelper.GOLD_ID, TerrariaCoinHelper.SILVER_ID}
                : new String[]{TerrariaCoinHelper.SILVER_ID, TerrariaCoinHelper.GOLD_ID, TerrariaCoinHelper.PLATINUM_ID};
        ResourceLocation[] toRls = highestFirst
                ? new ResourceLocation[]{TerrariaCoinHelper.GOLD_RL, TerrariaCoinHelper.SILVER_RL, TerrariaCoinHelper.COPPER_RL}
                : new ResourceLocation[]{TerrariaCoinHelper.COPPER_RL, TerrariaCoinHelper.SILVER_RL, TerrariaCoinHelper.GOLD_RL};

        for (int tierIdx = 0; tierIdx < fromIds.length; tierIdx++) {
            String sourceId = fromIds[tierIdx];
            Slot sourceSlot = null;
            for (Slot s : coinSlots) {
                ItemStack st = s.getItem();
                if (!st.isEmpty()) {
                    ResourceLocation id = BuiltInRegistries.ITEM.getKey(st.getItem());
                    if (sourceId.equals(id.toString())) {
                        sourceSlot = s;
                        break;
                    }
                }
            }
            if (sourceSlot == null) continue;

            Item targetItem = BuiltInRegistries.ITEM.get(toRls[tierIdx]);
            if (targetItem == Items.AIR) return;

            // 1. Remove exactly 1 coin of the source tier
            ItemStack srcStack = sourceSlot.getItem().copy();
            srcStack.shrink(1);
            sourceSlot.set(srcStack.isEmpty() ? ItemStack.EMPTY : srcStack);
            sourceSlot.setChanged();

            // 2. Insert exactly 100 (64 + 36) coins of the lower tier into the wallet slots first
            int remaining = 100;
            int maxStack = Math.max(1, new ItemStack(targetItem).getMaxStackSize());

            // Pass A: top off existing partial stacks of the lower tier in wallet slots
            for (Slot s : coinSlots) {
                if (remaining <= 0) break;
                ItemStack cur = s.getItem();
                if (!cur.isEmpty() && cur.getItem() == targetItem && cur.getCount() < maxStack) {
                    int add = Math.min(remaining, maxStack - cur.getCount());
                    ItemStack updated = cur.copy();
                    updated.grow(add);
                    s.set(updated);
                    s.setChanged();
                    remaining -= add;
                }
            }

            // Pass B: fill empty wallet slots with clean 64 + 36 chunks
            for (Slot s : coinSlots) {
                if (remaining <= 0) break;
                if (s.getItem().isEmpty()) {
                    int add = Math.min(remaining, maxStack);
                    s.set(new ItemStack(targetItem, add));
                    s.setChanged();
                    remaining -= add;
                }
            }

            // Pass C: lossless overflow straight into player inventory (or drop if inventory also full)
            while (remaining > 0) {
                int add = Math.min(remaining, maxStack);
                ItemStack overflow = new ItemStack(targetItem, add);
                if (!player.getInventory().add(overflow)) {
                    player.drop(overflow, false);
                }
                remaining -= add;
            }

            // Record breakdown ceiling so auto-condenser keeps broken-down coins split until new deposits arrive!
            long postSplitWalletCopper = sumCopperInSlots(coinSlots);
            breakdownCeilingCopper.put(player.getUUID(), postSplitWalletCopper);

            player.containerMenu.broadcastChanges();
            syncCoinBalanceIfChanged(player, false);

            player.level().playSound(
                    null,
                    player.getX(), player.getY(), player.getZ(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP,
                    SoundSource.PLAYERS,
                    0.42f,
                    0.82f
            );
            return;
        }
    }

    // ------------------------------------------------------------------------
    // Live Open-Menu Wallet Condensation & Closed-Wallet Condensation
    // ------------------------------------------------------------------------
    private static void condenseOpenWalletMenuIfAllowed(ServerPlayer player) {
        List<Slot> coinSlots = LightmansWalletBridge.getLiveWalletCoinSlots(player);
        if (coinSlots.isEmpty()) return;

        long copperCount = 0L;
        long silverCount = 0L;
        long goldCount = 0L;
        long platinumCount = 0L;

        for (Slot slot : coinSlots) {
            ItemStack st = slot.getItem();
            if (st.isEmpty()) continue;
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(st.getItem());
            switch (id.toString()) {
                case TerrariaCoinHelper.COPPER_ID -> copperCount += st.getCount();
                case TerrariaCoinHelper.SILVER_ID -> silverCount += st.getCount();
                case TerrariaCoinHelper.GOLD_ID -> goldCount += st.getCount();
                case TerrariaCoinHelper.PLATINUM_ID -> platinumCount += st.getCount();
                default -> {
                }
            }
        }

        long totalCopper = copperCount * TerrariaCoinHelper.COPPER_VALUE
                + silverCount * TerrariaCoinHelper.SILVER_VALUE
                + goldCount * TerrariaCoinHelper.GOLD_VALUE
                + platinumCount * TerrariaCoinHelper.PLATINUM_VALUE;

        // Respect Break Down suppression until wallet wealth increases (new coin deposit!)
        Long ceiling = breakdownCeilingCopper.get(player.getUUID());
        if (ceiling != null) {
            if (totalCopper <= ceiling) {
                return;
            }
            breakdownCeilingCopper.remove(player.getUUID());
        }

        if (copperCount < 100L && silverCount < 100L && goldCount < 100L) {
            return;
        }

        List<ItemStack> upgraded = TerrariaCoinHelper.toTerrariaCoinStacks(totalCopper);

        // Clear only core Terraria coin slots, leaving any non-coin stacks untouched
        for (Slot slot : coinSlots) {
            if (!slot.getItem().isEmpty() && TerrariaCoinHelper.isCoreTerrariaCoin(slot.getItem())) {
                slot.set(ItemStack.EMPTY);
                slot.setChanged();
            }
        }

        List<ItemStack> overflow = new ArrayList<>();
        for (ItemStack coinStack : upgraded) {
            boolean placed = false;
            for (Slot slot : coinSlots) {
                if (slot.getItem().isEmpty()) {
                    slot.set(coinStack);
                    slot.setChanged();
                    placed = true;
                    break;
                }
            }
            if (!placed) {
                overflow.add(coinStack);
            }
        }

        for (ItemStack extra : overflow) {
            if (!player.getInventory().add(extra)) {
                player.drop(extra, false);
            }
        }

        player.containerMenu.broadcastChanges();
        playCondenseChime(player);
    }

    private static void condenseClosedWalletsIfAllowed(ServerPlayer player) {
        UUID uid = player.getUUID();
        Long ceiling = breakdownCeilingCopper.get(uid);
        if (ceiling != null) {
            long currentWalletWealth = computeAllWalletsCopper(player);
            if (currentWalletWealth <= ceiling) {
                return;
            }
            breakdownCeilingCopper.remove(uid);
        }

        if (condenseAllWallets(player) > 0) {
            playCondenseChime(player);
        }
    }

    private static long computeAllWalletsCopper(ServerPlayer player) {
        long total = 0L;
        ItemStack eq = LightmansWalletBridge.getEquippedWallet(player);
        if (TerrariaCoinHelper.isLightmansWallet(eq)) {
            total += LightmansWalletBridge.getWalletCopperValue(eq);
        }
        Inventory inv = player.getInventory();
        for (ItemStack st : inv.items) {
            if (TerrariaCoinHelper.isLightmansWallet(st)) {
                total += LightmansWalletBridge.getWalletCopperValue(st);
            }
        }
        for (ItemStack st : inv.offhand) {
            if (TerrariaCoinHelper.isLightmansWallet(st)) {
                total += LightmansWalletBridge.getWalletCopperValue(st);
            }
        }
        return total;
    }

    private static long sumCopperInSlots(List<Slot> slots) {
        long total = 0L;
        for (Slot s : slots) {
            total += TerrariaCoinHelper.getStackCopperValue(s.getItem());
        }
        return total;
    }

    private record InsertResult(int absorbedCount, ItemStack remainder, boolean condensed) {}

    /**
     * Inserts picked-up Terraria coins directly into a wallet ItemStack and condenses 100:1 on arrival.
     * Never loses a single coin — returns any overflow remainder cleanly if the wallet is full.
     */
    private static InsertResult insertCoinIntoWalletAndCondense(
            ItemStack walletStack,
            ItemStack picked,
            ServerPlayer player,
            boolean autoCondense
    ) {
        LightmansWalletBridge.WalletContents contents = LightmansWalletBridge.readWalletInventory(walletStack);
        if (contents.capacity() <= 0) {
            return new InsertResult(0, picked.copy(), false);
        }

        List<ItemStack> slots = new ArrayList<>(contents.capacity());
        for (int i = 0; i < contents.capacity(); i++) {
            slots.add(i < contents.slots().size() ? contents.slots().get(i).copy() : ItemStack.EMPTY);
        }

        // First: compute whether combined (existing + picked) condenses and fits in the wallet's free coin slots!
        long existingCopper = 0L;
        long existingSilver = 0L;
        long existingGold = 0L;
        long existingPlatinum = 0L;
        int coinSlotCount = 0;

        for (ItemStack st : slots) {
            if (st.isEmpty()) {
                coinSlotCount++;
                continue;
            }
            if (TerrariaCoinHelper.isCoreTerrariaCoin(st)) {
                coinSlotCount++;
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(st.getItem());
                switch (id.toString()) {
                    case TerrariaCoinHelper.COPPER_ID -> existingCopper += st.getCount();
                    case TerrariaCoinHelper.SILVER_ID -> existingSilver += st.getCount();
                    case TerrariaCoinHelper.GOLD_ID -> existingGold += st.getCount();
                    case TerrariaCoinHelper.PLATINUM_ID -> existingPlatinum += st.getCount();
                    default -> {
                    }
                }
            }
        }

        if (autoCondense) {
            long addVal = TerrariaCoinHelper.getStackCopperValue(picked);
            long combinedCopper = existingCopper * TerrariaCoinHelper.COPPER_VALUE
                    + existingSilver * TerrariaCoinHelper.SILVER_VALUE
                    + existingGold * TerrariaCoinHelper.GOLD_VALUE
                    + existingPlatinum * TerrariaCoinHelper.PLATINUM_VALUE
                    + addVal;

            String pickedId = BuiltInRegistries.ITEM.getKey(picked.getItem()).toString();
            long newCopperCount = existingCopper + (TerrariaCoinHelper.COPPER_ID.equals(pickedId) ? picked.getCount() : 0);
            long newSilverCount = existingSilver + (TerrariaCoinHelper.SILVER_ID.equals(pickedId) ? picked.getCount() : 0);
            long newGoldCount = existingGold + (TerrariaCoinHelper.GOLD_ID.equals(pickedId) ? picked.getCount() : 0);
            boolean didCondense = (newCopperCount >= 100L || newSilverCount >= 100L || newGoldCount >= 100L);

            List<ItemStack> condensedStacks = TerrariaCoinHelper.toTerrariaCoinStacks(combinedCopper);
            if (condensedStacks.size() <= coinSlotCount) {
                for (int i = 0; i < slots.size(); i++) {
                    if (!slots.get(i).isEmpty() && TerrariaCoinHelper.isCoreTerrariaCoin(slots.get(i))) {
                        slots.set(i, ItemStack.EMPTY);
                    }
                }
                int idx = 0;
                for (ItemStack cs : condensedStacks) {
                    while (idx < slots.size() && !slots.get(idx).isEmpty()) {
                        idx++;
                    }
                    if (idx < slots.size()) {
                        slots.set(idx++, cs);
                    }
                }
                LightmansWalletBridge.writeWalletInventory(walletStack, slots, player);
                return new InsertResult(picked.getCount(), ItemStack.EMPTY, didCondense);
            }
        }

        // Standard slot-by-slot insertion (when autoCondense is off or wallet is completely packed)
        int remaining = picked.getCount();
        int maxStack = Math.max(1, picked.getMaxStackSize());
        for (int i = 0; i < slots.size() && remaining > 0; i++) {
            ItemStack cur = slots.get(i);
            if (!cur.isEmpty() && ItemStack.isSameItemSameComponents(cur, picked) && cur.getCount() < maxStack) {
                int add = Math.min(remaining, maxStack - cur.getCount());
                cur.grow(add);
                remaining -= add;
            }
        }
        for (int i = 0; i < slots.size() && remaining > 0; i++) {
            if (slots.get(i).isEmpty()) {
                int add = Math.min(remaining, maxStack);
                ItemStack placed = picked.copy();
                placed.setCount(add);
                slots.set(i, placed);
                remaining -= add;
            }
        }

        int absorbed = picked.getCount() - remaining;
        if (absorbed > 0) {
            LightmansWalletBridge.writeWalletInventory(walletStack, slots, player);
        }
        ItemStack remStack = remaining > 0 ? picked.copyWithCount(remaining) : ItemStack.EMPTY;
        return new InsertResult(absorbed, remStack, false);
    }

    /**
     * One-shot 100:1 condensation on player main inventory — ONLY invoked right after a ground coin pickup
     * when wallet Auto Pick-Up is OFF or no wallet is equipped. Never runs on idle/withdrawn inventory coins.
     */
    private static boolean condensePlayerInventoryOnce(ServerPlayer player) {
        Inventory inv = player.getInventory();
        String[][] chain = {
                {TerrariaCoinHelper.COPPER_ID, TerrariaCoinHelper.SILVER_ID},
                {TerrariaCoinHelper.SILVER_ID, TerrariaCoinHelper.GOLD_ID},
                {TerrariaCoinHelper.GOLD_ID, TerrariaCoinHelper.PLATINUM_ID}
        };
        ResourceLocation[] toRls = {
                TerrariaCoinHelper.SILVER_RL,
                TerrariaCoinHelper.GOLD_RL,
                TerrariaCoinHelper.PLATINUM_RL
        };

        boolean convertedAny = false;
        for (int tier = 0; tier < chain.length; tier++) {
            String fromId = chain[tier][0];
            int total = 0;
            for (int i = 0; i < inv.items.size(); i++) {
                ItemStack st = inv.items.get(i);
                if (!st.isEmpty()) {
                    ResourceLocation id = BuiltInRegistries.ITEM.getKey(st.getItem());
                    if (fromId.equals(id.toString())) {
                        total += st.getCount();
                    }
                }
            }
            if (total >= 100) {
                int upgrades = total / 100;
                int toRemove = upgrades * 100;
                for (int i = 0; i < inv.items.size() && toRemove > 0; i++) {
                    ItemStack st = inv.items.get(i);
                    if (!st.isEmpty()) {
                        ResourceLocation id = BuiltInRegistries.ITEM.getKey(st.getItem());
                        if (fromId.equals(id.toString())) {
                            int take = Math.min(st.getCount(), toRemove);
                            st.shrink(take);
                            toRemove -= take;
                        }
                    }
                }
                Item upgradedItem = BuiltInRegistries.ITEM.get(toRls[tier]);
                if (upgradedItem != Items.AIR) {
                    int maxStack = Math.max(1, new ItemStack(upgradedItem).getMaxStackSize());
                    int left = upgrades;
                    while (left > 0) {
                        int chunk = Math.min(left, maxStack);
                        ItemStack stack = new ItemStack(upgradedItem, chunk);
                        if (!inv.add(stack)) {
                            player.drop(stack, false);
                        }
                        left -= chunk;
                    }
                }
                inv.setChanged();
                convertedAny = true;
            }
        }
        return convertedAny;
    }

    private static void playCondenseChime(ServerPlayer player) {
        player.level().playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.EXPERIENCE_ORB_PICKUP,
                SoundSource.PLAYERS,
                0.38f,
                1.68f
        );
    }

    public static void syncCoinBalanceNow(ServerPlayer player) {
        if (player == null) return;
        breakdownCeilingCopper.remove(player.getUUID());
        dirtyBalanceSync.remove(player.getUUID());
        syncCoinBalanceIfChanged(player, false);
    }

    private static void syncCoinBalanceIfChanged(ServerPlayer player, boolean silentInitial) {
        long current = DeathStakesHandler.computeTotalCarriedCopper(player);
        Long prev = lastSyncedCopper.get(player.getUUID());
        if (prev == null || prev.longValue() != current) {
            lastSyncedCopper.put(player.getUUID(), current);
            int riskPct = SynotaConfig.SERVER.enableSelectiveDeathStakes.get()
                    ? SynotaConfig.SERVER.unbankedCoinLossPercent.get()
                    : 0;
            SynotaNetwork.sendToPlayer(player, new SyncCoinBalancePacket(current, riskPct, silentInitial || prev == null));
        }
    }

    private static void syncCoinBalanceForce(ServerPlayer player, boolean silentInitial) {
        long current = DeathStakesHandler.computeTotalCarriedCopper(player);
        lastSyncedCopper.put(player.getUUID(), current);
        int riskPct = SynotaConfig.SERVER.enableSelectiveDeathStakes.get()
                ? SynotaConfig.SERVER.unbankedCoinLossPercent.get()
                : 0;
        SynotaNetwork.sendToPlayer(player, new SyncCoinBalancePacket(current, riskPct, silentInitial));
    }

    /**
     * Condenses every carried and equipped Lightman's Currency wallet for the player.
     * Returns the number of wallets that were upgraded.
     */
    public static int condenseAllWallets(ServerPlayer player) {
        if (player == null || LightmansWalletBridge.isWalletMenuOpen(player)) return 0;

        int updatedWallets = 0;

        ItemStack equipped = LightmansWalletBridge.getEquippedWallet(player);
        if (TerrariaCoinHelper.isLightmansWallet(equipped)) {
            if (condenseWalletStack(equipped, player)) {
                LightmansWalletBridge.setEquippedWallet(player, equipped);
                updatedWallets++;
            }
        }

        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack st = inv.items.get(i);
            if (TerrariaCoinHelper.isLightmansWallet(st) && condenseWalletStack(st, player)) {
                inv.setChanged();
                updatedWallets++;
            }
        }
        for (int i = 0; i < inv.offhand.size(); i++) {
            ItemStack st = inv.offhand.get(i);
            if (TerrariaCoinHelper.isLightmansWallet(st) && condenseWalletStack(st, player)) {
                inv.setChanged();
                updatedWallets++;
            }
        }

        return updatedWallets;
    }

    /**
     * Condenses 100 Copper -> 1 Silver -> 1 Gold -> 1 Platinum inside a single wallet ItemStack.
     * Preserves all non-Terraria-coin items in their original slots.
     */
    public static boolean condenseWalletStack(ItemStack walletStack, ServerPlayer player) {
        LightmansWalletBridge.WalletContents contents = LightmansWalletBridge.readWalletInventory(walletStack);
        if (contents.capacity() <= 0 || contents.slots().isEmpty()) return false;

        long copperCount = 0L;
        long silverCount = 0L;
        long goldCount = 0L;
        long platinumCount = 0L;

        List<ItemStack> slots = contents.slots();
        for (ItemStack st : slots) {
            if (st.isEmpty()) continue;
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(st.getItem());
            switch (id.toString()) {
                case TerrariaCoinHelper.COPPER_ID -> copperCount += st.getCount();
                case TerrariaCoinHelper.SILVER_ID -> silverCount += st.getCount();
                case TerrariaCoinHelper.GOLD_ID -> goldCount += st.getCount();
                case TerrariaCoinHelper.PLATINUM_ID -> platinumCount += st.getCount();
                default -> {
                }
            }
        }

        if (copperCount < 100L && silverCount < 100L && goldCount < 100L) {
            return false;
        }

        long totalCopper = copperCount * TerrariaCoinHelper.COPPER_VALUE
                + silverCount * TerrariaCoinHelper.SILVER_VALUE
                + goldCount * TerrariaCoinHelper.GOLD_VALUE
                + platinumCount * TerrariaCoinHelper.PLATINUM_VALUE;

        List<ItemStack> upgradedCoins = TerrariaCoinHelper.toTerrariaCoinStacks(totalCopper);

        List<ItemStack> updatedSlots = new ArrayList<>(contents.capacity());
        for (int i = 0; i < contents.capacity(); i++) {
            ItemStack existing = i < slots.size() ? slots.get(i) : ItemStack.EMPTY;
            if (!existing.isEmpty() && TerrariaCoinHelper.isCoreTerrariaCoin(existing)) {
                updatedSlots.add(ItemStack.EMPTY);
            } else {
                updatedSlots.add(existing.copy());
            }
        }

        List<ItemStack> overflow = new ArrayList<>();
        for (ItemStack coinStack : upgradedCoins) {
            boolean placed = false;
            for (int i = 0; i < updatedSlots.size(); i++) {
                if (updatedSlots.get(i).isEmpty()) {
                    updatedSlots.set(i, coinStack);
                    placed = true;
                    break;
                }
            }
            if (!placed) {
                overflow.add(coinStack);
            }
        }

        LightmansWalletBridge.writeWalletInventory(walletStack, updatedSlots, player);

        for (ItemStack extra : overflow) {
            if (!player.getInventory().add(extra)) {
                player.drop(extra, false);
            }
        }
        return true;
    }
}
