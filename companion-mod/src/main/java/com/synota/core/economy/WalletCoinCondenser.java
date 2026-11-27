package com.synota.core.economy;

import com.synota.core.config.SynotaConfig;
import com.synota.core.death.DeathStakesHandler;
import com.synota.core.network.SyncCoinBalancePacket;
import com.synota.core.network.SynotaNetwork;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Automatically condenses 100:1 Terraria coin chains (Copper -> Silver -> Gold -> Platinum)
 * inside ALL carried and equipped Lightman's Currency wallets — including Leather & Copper starter wallets
 * that lack Lightman's built-in auto-convert toggle — and syncs live carried coin balances to the client HUD.
 */
public final class WalletCoinCondenser {
    private static final int CHECK_INTERVAL_TICKS = 10;
    private final Set<UUID> dirtyPlayers = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> lastSyncedCopper = new ConcurrentHashMap<>();

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayer player)) return;
        if (!player.isAlive()) return;

        boolean flagged = dirtyPlayers.remove(player.getUUID());
        if (!flagged && ((player.tickCount + player.getId()) % CHECK_INTERVAL_TICKS) != 0) {
            return;
        }

        if (SynotaConfig.SERVER.enableWalletAutoCondense.get()) {
            if (LightmansWalletBridge.isWalletMenuOpen(player)) {
                if (flagged) {
                    dirtyPlayers.add(player.getUUID());
                }
            } else if (condenseAllWallets(player) > 0) {
                player.level().playSound(
                        null,
                        player.getX(), player.getY(), player.getZ(),
                        SoundEvents.EXPERIENCE_ORB_PICKUP,
                        SoundSource.PLAYERS,
                        0.38f,
                        1.68f
                );
            }
        }

        // Sync live carried coin total to client HUD only when changed (zero idle packets!)
        syncCoinBalanceIfChanged(player, false);
    }

    @SubscribeEvent
    public void onContainerClosed(PlayerContainerEvent.Close event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        dirtyPlayers.add(player.getUUID());
    }

    @SubscribeEvent
    public void onItemPickup(EntityItemPickupEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (TerrariaCoinHelper.isCoinOrCoinBlock(event.getItem().getItem())
                || TerrariaCoinHelper.isLightmansWallet(event.getItem().getItem())) {
            dirtyPlayers.add(player.getUUID());
        }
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
        dirtyPlayers.remove(uid);
        lastSyncedCopper.remove(uid);
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        dirtyPlayers.clear();
        lastSyncedCopper.clear();
    }

    private void syncCoinBalanceIfChanged(ServerPlayer player, boolean silentInitial) {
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

    private void syncCoinBalanceForce(ServerPlayer player, boolean silentInitial) {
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

        // 1. Equipped wallet (native slot or Curios wallet slot)
        ItemStack equipped = LightmansWalletBridge.getEquippedWallet(player);
        if (TerrariaCoinHelper.isLightmansWallet(equipped)) {
            if (condenseWalletStack(equipped, player)) {
                LightmansWalletBridge.setEquippedWallet(player, equipped);
                updatedWallets++;
            }
        }

        // 2. Inventory & offhand wallets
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
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(st.getItem());
            if (id == null) continue;
            switch (id.toString()) {
                case TerrariaCoinHelper.COPPER_ID -> copperCount += st.getCount();
                case TerrariaCoinHelper.SILVER_ID -> silverCount += st.getCount();
                case TerrariaCoinHelper.GOLD_ID -> goldCount += st.getCount();
                case TerrariaCoinHelper.PLATINUM_ID -> platinumCount += st.getCount();
                default -> {
                }
            }
        }

        // Fast-path: nothing reaches the 100:1 threshold — zero writes!
        if (copperCount < 100L && silverCount < 100L && goldCount < 100L) {
            return false;
        }

        long totalCopper = copperCount * TerrariaCoinHelper.COPPER_VALUE
                + silverCount * TerrariaCoinHelper.SILVER_VALUE
                + goldCount * TerrariaCoinHelper.GOLD_VALUE
                + platinumCount * TerrariaCoinHelper.PLATINUM_VALUE;

        List<ItemStack> upgradedCoins = TerrariaCoinHelper.toTerrariaCoinStacks(totalCopper);

        // Preserve every non-core-coin slot untouched, clear core coin slots
        List<ItemStack> updatedSlots = new ArrayList<>(contents.capacity());
        for (int i = 0; i < contents.capacity(); i++) {
            ItemStack existing = i < slots.size() ? slots.get(i) : ItemStack.EMPTY;
            if (!existing.isEmpty() && TerrariaCoinHelper.isCoreTerrariaCoin(existing)) {
                updatedSlots.add(ItemStack.EMPTY);
            } else {
                updatedSlots.add(existing.copy());
            }
        }

        // Fill upgraded coin stacks cleanly into empty slots inside the wallet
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

        // Safety net: never lose coins even if a tiny wallet is packed with non-coin stacks
        for (ItemStack extra : overflow) {
            if (!player.getInventory().add(extra)) {
                player.drop(extra, false);
            }
        }
        return true;
    }
}
