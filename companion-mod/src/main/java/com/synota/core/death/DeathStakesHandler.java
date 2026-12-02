package com.synota.core.death;

import com.synota.core.attachment.SynotaAttachments;
import com.synota.core.config.SynotaConfig;
import com.synota.core.economy.LightmansWalletBridge;
import com.synota.core.economy.TerrariaCoinHelper;
import com.synota.core.network.ShowToastPacket;
import com.synota.core.network.SynotaNetwork;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Selective Death Stakes harmonized with PlayerRevive, Corpse, Curios, Aether Accessories,
 * Scorched Guns ExoSuit, and Lightman's Currency:
 * - Persists soulbound items (including Lightman's Currency wallets, equipped or carried!) in the
 *   NeoForge Data Attachment {@code synota_core:death_stakes} (with {@code copyOnDeath()}) so
 *   disconnects or server restarts before clicking Respawn never lose items.
 * - Aggregates ALL unbanked carried wealth (loose coins, coin piles/blocks, and wallet coins) into a single
 *   Terraria 100:1 copper total so single high-tier coins make proper change instead of suffering 100% loss.
 * - Respects Lightman's Currency's keepWallet / coinDropPercent gamerules so players are never double-taxed.
 * - Runs a late {@link EventPriority#LOW} pass on {@link LivingDropsEvent} strictly AFTER The Aether 1.5.10's
 *   embedded Accessories ({@code AccessoriesForge.onEntityDeath} @ {@code NORMAL}) and Curios ({@code NORMAL})
 *   and strictly BEFORE Corpse ({@code LOWEST}) so soulbound accessories/curios respawn directly with the player
 *   while normal Aether accessories and Scorched Guns ExoSuit armor (whose upgrades/pouches live in
 *   {@code DataComponents.CUSTOM_DATA} on the worn armor stacks) flow cleanly into Corpse.
 */
public final class DeathStakesHandler {
    public static final TagKey<Item> SOULBOUND_TAG = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "soulbound"));

    private static final String LEGACY_NBT_STAKES = "synota_core_death_stakes";
    private static final String KEY_SOULBOUND_LIST = "soulbound_items";
    private static final String KEY_EQUIPPED_WALLET = "equipped_wallet";
    private static final String KEY_HAS_REPORT = "has_report";
    private static final String KEY_REPORT_SOULBOUND = "report_soulbound";
    private static final String KEY_REPORT_SCATTERED = "report_scattered";
    private static final String KEY_REPORT_TOLLED = "report_tolled";
    private static final String KEY_REPORT_VOID = "report_void";

    private static final Set<String> BUILTIN_SOULBOUND_IDS = Set.of(
            "synota:guild_charter",
            "synota:convergence_catalyst",
            "synota:guild_initiation_seal",
            "synota:frontier_boss_trophy",
            "synota:sun_spirit_trophy",
            "synota:nether_lord_trophy",
            "synota:void_guardian_trophy",
            "synota:apex_guild_trophy"
    );

    /**
     * Tracks the item ID of the player's equipped wallet recorded at LivingDeathEvent (HIGHEST)
     * so if Curios drops it into LivingDropsEvent before our HIGH handler runs, we re-equip it
     * straight back into the wallet slot on respawn!
     */
    private final Map<UUID, String> equippedWalletBeforeDeath = new ConcurrentHashMap<>();

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onPlayerDeath(LivingDeathEvent event) {
        if (!SynotaConfig.SERVER.enableSelectiveDeathStakes.get()) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;

        ItemStack equipped = LightmansWalletBridge.getEquippedWallet(player);
        if (TerrariaCoinHelper.isLightmansWallet(equipped)) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(equipped.getItem());
            equippedWalletBeforeDeath.put(player.getUUID(), id.toString());
        } else {
            equippedWalletBeforeDeath.remove(player.getUUID());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onPlayerDrops(LivingDropsEvent event) {
        if (!SynotaConfig.SERVER.enableSelectiveDeathStakes.get()) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;

        ServerLevel level = player.serverLevel();
        boolean protectSoulbound = SynotaConfig.SERVER.protectSoulboundItems.get();
        boolean keepWallets = SynotaConfig.SERVER.keepWalletsSoulbound.get();
        boolean riskWalletCoins = SynotaConfig.SERVER.riskWalletCoins.get();
        int lossPct = SynotaConfig.SERVER.unbankedCoinLossPercent.get();
        int feePct = SynotaConfig.SERVER.guildRecoveryFeePercent.get();
        boolean scatterPhysically = SynotaConfig.SERVER.dropLostCoinsPhysically.get();
        boolean glowScattered = SynotaConfig.SERVER.glowScatteredCoins.get();

        boolean lightmansKeepWallet = LightmansWalletBridge.isLightmansKeepWalletEnabled(level);
        int lightmansDropPct = LightmansWalletBridge.getLightmansCoinDropPercent(level);
        boolean canTaxEquippedWallet = riskWalletCoins && lightmansDropPct <= 0;

        String prevEquippedWalletId = equippedWalletBeforeDeath.remove(player.getUUID());

        List<ItemStack> keptStacks = new ArrayList<>();
        ItemStack savedEquippedWallet = ItemStack.EMPTY;

        // Track loose coins & dropped wallets separately so we compute exact aggregate Terraria change
        List<ItemEntity> looseCoinEntities = new ArrayList<>();
        long looseCopperTotal = 0L;

        List<ItemStack> droppedWalletStacks = new ArrayList<>();
        List<ItemEntity> droppedWalletEntities = new ArrayList<>();

        Iterator<ItemEntity> it = event.getDrops().iterator();
        while (it.hasNext()) {
            ItemEntity dropEntity = it.next();
            ItemStack stack = dropEntity.getItem();
            if (stack.isEmpty()) continue;

            // 1. Lightman's Currency Wallets present in LivingDropsEvent (inventory or Curios-dropped)
            if (TerrariaCoinHelper.isLightmansWallet(stack)) {
                droppedWalletStacks.add(stack);
                droppedWalletEntities.add(dropEntity);
                continue;
            }

            // 2. Standard Soulbound items (#synota:soulbound, custom_data, trophies, Soulbound enchant)
            if (protectSoulbound && isSoulbound(stack)) {
                keptStacks.add(stack.copy());
                it.remove();
                continue;
            }

            // 3. Loose carried coins / coin piles / coin blocks
            long stackVal = TerrariaCoinHelper.getStackCopperValue(stack);
            if (stackVal > 0L) {
                looseCoinEntities.add(dropEntity);
                looseCopperTotal += stackVal;
            }
        }

        // 4. Check if an equipped wallet is STILL in the player's equipped slot (not yet dropped by Curios/Lightman's)
        ItemStack liveEquippedWallet = LightmansWalletBridge.getEquippedWallet(player);
        boolean hasLiveEquippedWallet = TerrariaCoinHelper.isLightmansWallet(liveEquippedWallet);

        // Sum aggregate unbanked carried copper value across all taxable sources
        long walletCopperTotal = 0L;
        if (riskWalletCoins) {
            for (ItemStack w : droppedWalletStacks) {
                walletCopperTotal += LightmansWalletBridge.getWalletCopperValue(w);
            }
        }
        long equippedWalletCopper = (hasLiveEquippedWallet && canTaxEquippedWallet)
                ? LightmansWalletBridge.getWalletCopperValue(liveEquippedWallet)
                : 0L;

        long totalTaxableCopper = looseCopperTotal + walletCopperTotal + equippedWalletCopper;
        long scatteredCopper = 0L;
        long tolledCopper = 0L;
        boolean diedInVoid = player.getY() < level.getMinBuildHeight();

        if (lossPct > 0 && totalTaxableCopper > 0L) {
            long totalRisked = Math.round(totalTaxableCopper * (lossPct / 100.0));
            totalRisked = Math.min(totalTaxableCopper, totalRisked);

            if (totalRisked > 0L) {
                tolledCopper = feePct > 0 ? Math.min(totalRisked, Math.round(totalRisked * (feePct / 100.0))) : 0L;
                long candidateScatter = totalRisked - tolledCopper;
                if (scatterPhysically && !diedInVoid) {
                    scatteredCopper = candidateScatter;
                } else {
                    // Fold unrecoverable void / non-scatter coins cleanly into the report
                    tolledCopper += candidateScatter;
                }

                long remainingToDeduct = totalRisked;

                // Deduct from loose carried coins first, making exact 100:1 change back into drops (for Corpse)
                if (remainingToDeduct > 0L && looseCopperTotal > 0L) {
                    long deductLoose = Math.min(looseCopperTotal, remainingToDeduct);
                    long looseRemaining = looseCopperTotal - deductLoose;
                    remainingToDeduct -= deductLoose;

                    for (ItemEntity coinEnt : looseCoinEntities) {
                        event.getDrops().remove(coinEnt);
                    }
                    if (looseRemaining > 0L) {
                        for (ItemStack change : TerrariaCoinHelper.toTerrariaCoinStacks(looseRemaining)) {
                            event.getDrops().add(new ItemEntity(level, player.getX(), player.getY(), player.getZ(), change));
                        }
                    }
                }

                // Deduct from dropped wallets next, preserving non-coin items & making exact 100:1 change inside wallet
                if (remainingToDeduct > 0L && riskWalletCoins) {
                    for (ItemStack walletStack : droppedWalletStacks) {
                        if (remainingToDeduct <= 0L) break;
                        long deducted = deductCopperFromWallet(walletStack, remainingToDeduct, player);
                        remainingToDeduct -= deducted;
                    }
                }

                // Deduct from live equipped wallet last (when not already taxed by Lightman's coinDropPercent)
                if (remainingToDeduct > 0L && hasLiveEquippedWallet && canTaxEquippedWallet) {
                    long deducted = deductCopperFromWallet(liveEquippedWallet, remainingToDeduct, player);
                    if (deducted > 0L) {
                        LightmansWalletBridge.setEquippedWallet(player, liveEquippedWallet);
                    }
                }
            }
        }

        // 5. Preserve wallets as soulbound (both carried & equipped!)
        if (keepWallets) {
            boolean matchedPrevEquipped = false;
            for (int i = 0; i < droppedWalletStacks.size(); i++) {
                ItemStack walletStack = droppedWalletStacks.get(i);
                ItemEntity walletEnt = droppedWalletEntities.get(i);
                event.getDrops().remove(walletEnt);

                ResourceLocation wid = BuiltInRegistries.ITEM.getKey(walletStack.getItem());
                if (!matchedPrevEquipped
                        && savedEquippedWallet.isEmpty()
                        && prevEquippedWalletId != null
                        && prevEquippedWalletId.equals(wid.toString())) {
                    savedEquippedWallet = walletStack.copy();
                    matchedPrevEquipped = true;
                } else {
                    keptStacks.add(walletStack.copy());
                }
            }

            // If equipped wallet is still in the slot and Lightman's keepWallet gamerule is OFF,
            // pull it into persistent soulbound storage now so Lightman's NORMAL handler won't drop it into Corpse!
            if (hasLiveEquippedWallet && !lightmansKeepWallet) {
                savedEquippedWallet = liveEquippedWallet.copy();
                LightmansWalletBridge.setEquippedWallet(player, ItemStack.EMPTY);
            }
        }

        // 6. Physically scatter non-tolled risked coins around the death site (outside Corpse's sweep!)
        if (scatteredCopper > 0L) {
            List<ItemStack> toScatter = TerrariaCoinHelper.toTerrariaCoinStacks(scatteredCopper);
            double px = player.getX();
            double py = player.getY() + 0.35;
            double pz = player.getZ();
            for (int i = 0; i < toScatter.size(); i++) {
                ItemStack coinStack = toScatter.get(i);
                double angle = (Math.PI * 2.0 * i) / Math.max(1, toScatter.size()) + level.random.nextDouble() * 0.4;
                double speed = 0.14 + level.random.nextDouble() * 0.08;
                ItemEntity coinEntity = new ItemEntity(level, px, py, pz, coinStack);
                coinEntity.setDeltaMovement(Math.cos(angle) * speed, 0.24, Math.sin(angle) * speed);
                coinEntity.setDefaultPickUpDelay();
                if (glowScattered) {
                    coinEntity.setGlowingTag(true);
                }
                level.addFreshEntity(coinEntity);
            }
        }

        int totalSoulboundPreserved = keptStacks.size() + (savedEquippedWallet.isEmpty() ? 0 : 1);
        boolean shouldReport = SynotaConfig.SERVER.sendRespawnStakesReport.get()
                && (totalSoulboundPreserved > 0 || scatteredCopper > 0L || tolledCopper > 0L);

        // 7. Save soulbound items + equipped wallet + report to Data Attachment (survives disconnects/restarts!)
        if (totalSoulboundPreserved > 0 || shouldReport) {
            savePendingStakes(player, keptStacks, savedEquippedWallet, shouldReport, totalSoulboundPreserved, scatteredCopper, tolledCopper, diedInVoid);
        }
    }

    /**
     * Late drop pass running strictly AFTER {@code Accessories} (The Aether 1.5.10) and {@code Curios}
     * append their dropped equipment at {@link EventPriority#NORMAL}, and strictly BEFORE {@code Corpse}
     * sweeps all remaining {@link LivingDropsEvent#getDrops()} into the corpse at {@link EventPriority#LOWEST}.
     * Rescues any late-dropped Soulbound accessory/curio or Lightman's wallet into {@code DEATH_STAKES},
     * while leaving normal Aether accessories untouched so Corpse stores them safely in {@code additionalItems}.
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public void onPlayerDropsLate(LivingDropsEvent event) {
        if (!SynotaConfig.SERVER.enableSelectiveDeathStakes.get()) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;

        boolean protectSoulbound = SynotaConfig.SERVER.protectSoulboundItems.get();
        boolean keepWallets = SynotaConfig.SERVER.keepWalletsSoulbound.get();
        if (!protectSoulbound && !keepWallets) return;

        List<ItemStack> lateRescued = new ArrayList<>();
        Iterator<ItemEntity> it = event.getDrops().iterator();
        while (it.hasNext()) {
            ItemEntity dropEntity = it.next();
            ItemStack stack = dropEntity.getItem();
            if (stack.isEmpty()) continue;

            if (keepWallets && TerrariaCoinHelper.isLightmansWallet(stack)) {
                lateRescued.add(stack.copy());
                it.remove();
            } else if (protectSoulbound && isSoulbound(stack)) {
                lateRescued.add(stack.copy());
                it.remove();
            }
        }

        if (!lateRescued.isEmpty()) {
            appendLateSoulboundItems(player, lateRescued);
        }
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered()) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        restorePendingStakes(player);
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!player.isAlive()) return;
        // Safety net: if a player disconnected/restarted mid-respawn, restore any pending soulbound items!
        if (!getOrMigrateStakes(player).isEmpty()) {
            restorePendingStakes(player);
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        equippedWalletBeforeDeath.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        equippedWalletBeforeDeath.clear();
    }

    private static CompoundTag getOrMigrateStakes(ServerPlayer player) {
        CompoundTag stakes = player.getData(SynotaAttachments.DEATH_STAKES);
        CompoundTag legacy = player.getPersistentData();
        if (legacy.contains(LEGACY_NBT_STAKES, Tag.TAG_COMPOUND)) {
            CompoundTag oldStakes = legacy.getCompound(LEGACY_NBT_STAKES);
            if (!oldStakes.isEmpty() && stakes.isEmpty()) {
                stakes.merge(oldStakes);
            }
            legacy.remove(LEGACY_NBT_STAKES);
        }
        return stakes;
    }

    private static void savePendingStakes(
            ServerPlayer player,
            List<ItemStack> keptStacks,
            ItemStack equippedWallet,
            boolean hasReport,
            int soulboundCount,
            long scatteredCopper,
            long tolledCopper,
            boolean diedInVoid
    ) {
        HolderLookup.Provider provider = player.registryAccess();
        CompoundTag root = getOrMigrateStakes(player);
        ListTag list = root.contains(KEY_SOULBOUND_LIST, Tag.TAG_LIST)
                ? root.getList(KEY_SOULBOUND_LIST, Tag.TAG_COMPOUND)
                : new ListTag();

        for (ItemStack stack : keptStacks) {
            if (!stack.isEmpty()) {
                list.add(stack.save(provider));
            }
        }
        if (!list.isEmpty()) {
            root.put(KEY_SOULBOUND_LIST, list);
        }

        if (!equippedWallet.isEmpty()) {
            root.put(KEY_EQUIPPED_WALLET, equippedWallet.save(provider));
        }

        if (hasReport) {
            root.putBoolean(KEY_HAS_REPORT, true);
            root.putInt(KEY_REPORT_SOULBOUND, soulboundCount);
            root.putLong(KEY_REPORT_SCATTERED, scatteredCopper);
            root.putLong(KEY_REPORT_TOLLED, tolledCopper);
            root.putBoolean(KEY_REPORT_VOID, diedInVoid);
        }

        player.setData(SynotaAttachments.DEATH_STAKES, root);
    }

    private static void appendLateSoulboundItems(ServerPlayer player, List<ItemStack> extraStacks) {
        HolderLookup.Provider provider = player.registryAccess();
        CompoundTag root = getOrMigrateStakes(player);
        ListTag list = root.contains(KEY_SOULBOUND_LIST, Tag.TAG_LIST)
                ? root.getList(KEY_SOULBOUND_LIST, Tag.TAG_COMPOUND)
                : new ListTag();

        int added = 0;
        for (ItemStack stack : extraStacks) {
            if (!stack.isEmpty()) {
                list.add(stack.save(provider));
                added++;
            }
        }
        if (added <= 0) return;

        root.put(KEY_SOULBOUND_LIST, list);
        if (SynotaConfig.SERVER.sendRespawnStakesReport.get()) {
            root.putBoolean(KEY_HAS_REPORT, true);
            root.putInt(KEY_REPORT_SOULBOUND, root.getInt(KEY_REPORT_SOULBOUND) + added);
        }

        player.setData(SynotaAttachments.DEATH_STAKES, root);
    }

    private static void restorePendingStakes(ServerPlayer player) {
        CompoundTag current = getOrMigrateStakes(player);
        if (current.isEmpty()) return;

        // Clear immediately before giving items so no exception or re-entry can ever duplicate items
        CompoundTag root = current.copy();
        player.setData(SynotaAttachments.DEATH_STAKES, new CompoundTag());
        HolderLookup.Provider provider = player.registryAccess();

        // 1. Re-equip soulbound equipped wallet straight back into the wallet slot (fallback to inventory)
        if (root.contains(KEY_EQUIPPED_WALLET, Tag.TAG_COMPOUND)) {
            ItemStack wallet = ItemStack.parseOptional(provider, root.getCompound(KEY_EQUIPPED_WALLET));
            if (!wallet.isEmpty()) {
                boolean reEquipped = LightmansWalletBridge.getEquippedWallet(player).isEmpty()
                        && LightmansWalletBridge.setEquippedWallet(player, wallet);
                if (!reEquipped && !player.getInventory().add(wallet)) {
                    player.drop(wallet, false);
                }
            }
        }

        // 2. Restore soulbound inventory items & carried wallets
        if (root.contains(KEY_SOULBOUND_LIST, Tag.TAG_LIST)) {
            ListTag list = root.getList(KEY_SOULBOUND_LIST, Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                ItemStack stack = ItemStack.parseOptional(provider, list.getCompound(i));
                if (!stack.isEmpty() && !player.getInventory().add(stack)) {
                    player.drop(stack, false);
                }
            }
        }

        // 3. Send animated Death Stakes Respawn Report toast
        if (root.getBoolean(KEY_HAS_REPORT)) {
            long scattered = root.getLong(KEY_REPORT_SCATTERED);
            long tolled = root.getLong(KEY_REPORT_TOLLED);
            int soulboundCount = root.getInt(KEY_REPORT_SOULBOUND);
            boolean diedInVoid = root.getBoolean(KEY_REPORT_VOID);

            StringBuilder sub = new StringBuilder();
            if (scattered > 0L) {
                sub.append(TerrariaCoinHelper.formatTerrariaCoins(scattered)).append(" scattered");
            }
            if (tolled > 0L) {
                if (!sub.isEmpty()) sub.append(" · ");
                sub.append(TerrariaCoinHelper.formatTerrariaCoins(tolled))
                        .append(diedInVoid ? " lost to the Void" : " Guild toll");
            }
            if (soulboundCount > 0) {
                if (!sub.isEmpty()) sub.append(" · ");
                sub.append(soulboundCount).append(" soulbound kept");
            }
            if (sub.isEmpty()) {
                sub.append("Banked wealth remained safe.");
            }
            SynotaNetwork.sendToPlayer(player, new ShowToastPacket(
                    ShowToastPacket.Kind.DEATH_STAKES,
                    "Frontier Death Stakes",
                    sub.toString()
            ));
        }
    }

    /**
     * Deducts up to {@code copperToDeduct} from a Lightman's Currency wallet ItemStack,
     * preserving non-coin items and writing exact Terraria 100:1 change back into the wallet.
     */
    private static long deductCopperFromWallet(ItemStack walletStack, long copperToDeduct, ServerPlayer owner) {
        LightmansWalletBridge.WalletContents contents = LightmansWalletBridge.readWalletInventory(walletStack);
        if (contents.capacity() <= 0 || contents.slots().isEmpty()) return 0L;

        long walletTotal = 0L;
        for (ItemStack st : contents.slots()) {
            walletTotal += TerrariaCoinHelper.getStackCopperValue(st);
        }
        if (walletTotal <= 0L) return 0L;

        long deducted = Math.min(walletTotal, copperToDeduct);
        long remaining = walletTotal - deducted;

        List<ItemStack> updatedSlots = new ArrayList<>(contents.capacity());
        for (int i = 0; i < contents.capacity(); i++) {
            ItemStack st = i < contents.slots().size() ? contents.slots().get(i) : ItemStack.EMPTY;
            if (!st.isEmpty() && TerrariaCoinHelper.isCoinOrCoinBlock(st)) {
                updatedSlots.add(ItemStack.EMPTY);
            } else {
                updatedSlots.add(st.copy());
            }
        }

        List<ItemStack> changeStacks = TerrariaCoinHelper.toTerrariaCoinStacks(remaining);
        List<ItemStack> overflow = new ArrayList<>();
        for (ItemStack coinStack : changeStacks) {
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

        LightmansWalletBridge.writeWalletInventory(walletStack, updatedSlots, owner);

        // If change overflowed a tiny full wallet, place extra coins safely in drops rather than deleting them
        if (!overflow.isEmpty() && owner != null) {
            ServerLevel level = owner.serverLevel();
            for (ItemStack extra : overflow) {
                level.addFreshEntity(new ItemEntity(level, owner.getX(), owner.getY() + 0.2, owner.getZ(), extra));
            }
        }
        return deducted;
    }

    public static boolean isSoulbound(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(SOULBOUND_TAG)) return true;
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null && customData.copyTag().getBoolean("synota_soulbound")) return true;

        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (BUILTIN_SOULBOUND_IDS.contains(id.toString())) {
            return true;
        }

        ItemEnchantments enchants = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchants.entrySet()) {
            if (entry.getIntValue() <= 0) continue;
            boolean match = entry.getKey().unwrapKey()
                    .map(k -> k.location().getPath().toLowerCase(Locale.ROOT).contains("soulbound"))
                    .orElse(false);
            if (match) return true;
        }
        return false;
    }

    /**
     * Computes total unbanked carried copper value (inventory coins + carried wallets + equipped wallet)
     * for diagnostic commands like /synota status.
     */
    public static long computeTotalCarriedCopper(ServerPlayer player) {
        long total = 0L;
        for (ItemStack st : player.getInventory().items) {
            if (TerrariaCoinHelper.isLightmansWallet(st)) {
                total += LightmansWalletBridge.getWalletCopperValue(st);
            } else {
                total += TerrariaCoinHelper.getStackCopperValue(st);
            }
        }
        for (ItemStack st : player.getInventory().offhand) {
            if (TerrariaCoinHelper.isLightmansWallet(st)) {
                total += LightmansWalletBridge.getWalletCopperValue(st);
            } else {
                total += TerrariaCoinHelper.getStackCopperValue(st);
            }
        }
        ItemStack equipped = LightmansWalletBridge.getEquippedWallet(player);
        if (TerrariaCoinHelper.isLightmansWallet(equipped)) {
            total += LightmansWalletBridge.getWalletCopperValue(equipped);
        }
        return total;
    }

    public static String formatTerrariaCoins(long totalCopper) {
        return TerrariaCoinHelper.formatTerrariaCoins(totalCopper);
    }
}
