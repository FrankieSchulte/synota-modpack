package com.synota.core.economy;

import com.synota.core.SynotaCore;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Allows players to pay for FTB Quests Market {@code ItemTask} trades (any {@code consume_items: true}
 * task requiring a Terraria core coin: copper/silver/gold/platinum) directly from their equipped or
 * carried Lightman's Currency Wallet(s) and loose inventory coins, with automatic 100:1 change.
 *
 * <p>Uses cached fail-safe reflection against FTB Quests' {@code TeamData}, {@code Task}, and {@code Quest}
 * so {@code synota_core} keeps zero compile-time dependency on FTB Quests.
 */
public final class QuestMarketWalletPayment {
    private static volatile boolean reflectionInit = false;
    private static Method teamDataIsCompleted;
    private static Method teamDataGetProgress;
    private static Method teamDataAddProgress;
    private static Method taskGetQuest;
    private static Method questGetTasks;

    private QuestMarketWalletPayment() {}

    /**
     * Pure value-deduction breakdown across a sequence of coin pools (equipped wallet, carried wallets, loose coins).
     * Used by unit tests and runtime deduction to guarantee exact lossless copper conservation.
     */
    public record PoolDeductionPlan(boolean affordable, long totalAvailable, long[] deductFromPool) {}

    /**
     * Computes exact per-pool copper deductions in priority order so {@code sum(deductFromPool) == neededCopper}
     * whenever {@code totalAvailable >= neededCopper}, or returns {@code affordable = false} with all zeros.
     */
    public static PoolDeductionPlan planPoolDeductions(long[] poolBalances, long neededCopper) {
        long[] planned = new long[poolBalances.length];
        if (neededCopper <= 0L) {
            return new PoolDeductionPlan(true, sumLongsSafe(poolBalances), planned);
        }
        long total = sumLongsSafe(poolBalances);
        if (total < neededCopper) {
            return new PoolDeductionPlan(false, total, planned);
        }
        long remaining = neededCopper;
        for (int i = 0; i < poolBalances.length && remaining > 0L; i++) {
            long avail = Math.max(0L, poolBalances[i]);
            long take = Math.min(avail, remaining);
            planned[i] = take;
            remaining -= take;
        }
        return new PoolDeductionPlan(true, total, planned);
    }

    private static long sumLongsSafe(long[] values) {
        long sum = 0L;
        for (long v : values) {
            if (v > 0L) {
                sum = (Long.MAX_VALUE - sum < v) ? Long.MAX_VALUE : (sum + v);
            }
        }
        return sum;
    }

    /**
     * Intercepts {@code ItemTask.submitTask(TeamData, ServerPlayer, ItemStack)} for consume-item Terraria coin tasks.
     *
     * @return {@code true} if this handler handled (or intentionally rejected) the submission and vanilla
     *         {@code ItemTask.submitTask} should be cancelled; {@code false} to fall through to vanilla FTB Quests.
     */
    public static boolean tryHandleCoinTaskSubmit(
            Object task,
            Object teamData,
            @Nullable ServerPlayer player,
            @Nullable ItemStack craftedItem,
            @Nullable ItemStack requiredStack,
            long maxProgress,
            boolean consumesResources,
            boolean taskScreenOnly,
            boolean onlyFromCrafting
    ) {
        if (!consumesResources || taskScreenOnly || onlyFromCrafting) return false;
        if (craftedItem != null && !craftedItem.isEmpty()) return false;
        if (player == null || task == null || teamData == null) return false;
        if (requiredStack == null || requiredStack.isEmpty()) return false;
        if (!TerrariaCoinHelper.isCoreTerrariaCoin(requiredStack)) return false;
        if (maxProgress <= 0L) return false;

        long unitCopper = TerrariaCoinHelper.getUnitCopperValue(requiredStack);
        if (unitCopper <= 0L) return false;

        ensureFtbReflection(task.getClass(), teamData.getClass());
        if (teamDataIsCompleted == null || teamDataGetProgress == null || teamDataAddProgress == null) {
            return false;
        }

        try {
            if (Boolean.TRUE.equals(teamDataIsCompleted.invoke(teamData, task))) {
                return false;
            }

            // Guard sibling StageTask prerequisites on stage-gated Market permits (e.g. "Requires Tier 1: Frontier")
            // so players cannot accidentally spend wallet coins on a permit they cannot claim yet.
            if (hasIncompleteSiblingStageTask(task, teamData)) {
                player.displayClientMessage(
                        Component.literal("§cUnlock the required Tier stage first before purchasing this trade!"),
                        true
                );
                playDeclineSound(player);
                return true;
            }

            long currentProgress = ((Number) teamDataGetProgress.invoke(teamData, task)).longValue();
            long remainingItems = maxProgress - currentProgress;
            if (remainingItems <= 0L) {
                return false;
            }

            long neededCopper;
            try {
                neededCopper = Math.multiplyExact(remainingItems, unitCopper);
            } catch (ArithmeticException overflow) {
                return false;
            }

            // Never race with an actively open Lightman's WalletMenu
            boolean canUseWallets = !LightmansWalletBridge.isWalletMenuOpen(player);

            ItemStack equippedWallet = canUseWallets ? LightmansWalletBridge.getEquippedWallet(player) : ItemStack.EMPTY;
            boolean hasEquippedWallet = TerrariaCoinHelper.isLightmansWallet(equippedWallet);

            Inventory inv = player.getInventory();
            List<ItemStack> carriedWallets = new ArrayList<>();
            if (canUseWallets) {
                for (ItemStack st : inv.items) {
                    if (TerrariaCoinHelper.isLightmansWallet(st)) {
                        carriedWallets.add(st);
                    }
                }
                for (ItemStack st : inv.offhand) {
                    if (TerrariaCoinHelper.isLightmansWallet(st)) {
                        carriedWallets.add(st);
                    }
                }
            }

            // Build pool balances in deduction priority: Equipped Wallet -> Carried Wallets -> Loose Inventory Core Coins
            int poolCount = (hasEquippedWallet ? 1 : 0) + carriedWallets.size() + 1;
            long[] balances = new long[poolCount];
            int idx = 0;
            if (hasEquippedWallet) {
                balances[idx++] = getWalletCoreCopper(equippedWallet);
            }
            for (ItemStack w : carriedWallets) {
                balances[idx++] = getWalletCoreCopper(w);
            }
            balances[idx] = getLooseInventoryCoreCopper(inv);

            PoolDeductionPlan plan = planPoolDeductions(balances, neededCopper);
            if (!plan.affordable()) {
                player.displayClientMessage(
                        Component.literal("§cNot enough coins: need §e"
                                + TerrariaCoinHelper.formatTerrariaCoins(neededCopper)
                                + " §c(have §f"
                                + TerrariaCoinHelper.formatTerrariaCoins(plan.totalAvailable())
                                + "§c in wallet & inventory)"),
                        true
                );
                playDeclineSound(player);
                return true;
            }

            // Execute planned deductions atomically (equipped wallet -> carried wallets -> loose coins)
            int p = 0;
            boolean equippedMutated = false;
            boolean invMutated = false;
            long totalDeducted = 0L;

            if (hasEquippedWallet) {
                long toTake = plan.deductFromPool()[p++];
                if (toTake > 0L) {
                    long taken = deductCoreCopperFromWallet(equippedWallet, toTake, player);
                    totalDeducted += taken;
                    if (taken > 0L) {
                        equippedMutated = true;
                    }
                }
            }

            for (ItemStack w : carriedWallets) {
                long toTake = plan.deductFromPool()[p++];
                if (toTake > 0L) {
                    long taken = deductCoreCopperFromWallet(w, toTake, player);
                    totalDeducted += taken;
                    if (taken > 0L) {
                        invMutated = true;
                    }
                }
            }

            long looseToTake = plan.deductFromPool()[p];
            if (looseToTake > 0L) {
                ResourceLocation reqId = BuiltInRegistries.ITEM.getKey(requiredStack.getItem());
                long taken = deductCoreCopperFromInventory(player, looseToTake, reqId.toString(), unitCopper);
                totalDeducted += taken;
                if (taken > 0L) {
                    invMutated = true;
                }
            }

            if (totalDeducted < neededCopper) {
                // Defensive guard: should never happen because plan checked exact balances first
                SynotaCore.LOGGER.warn("Quest market wallet deduction mismatch for {}: expected {}c, took {}c",
                        player.getGameProfile().getName(), neededCopper, totalDeducted);
                return false;
            }

            if (equippedMutated) {
                LightmansWalletBridge.setEquippedWallet(player, equippedWallet);
            }
            if (invMutated) {
                inv.setChanged();
            }
            player.containerMenu.broadcastChanges();

            // Complete the FTB Quests coin task cleanly
            teamDataAddProgress.invoke(teamData, task, remainingItems);

            // Immediately refresh the player's Terraria Coin HUD and clear any stale breakdown ceiling
            WalletCoinCondenser.syncCoinBalanceNow(player);

            long remainingWealth = Math.max(0L, plan.totalAvailable() - neededCopper);
            player.displayClientMessage(
                    Component.literal("§6✦ Paid §e"
                            + TerrariaCoinHelper.formatTerrariaCoins(neededCopper)
                            + " §7from wallet & coins §8(balance: §f"
                            + TerrariaCoinHelper.formatTerrariaCoins(remainingWealth)
                            + "§8)"),
                    true
            );
            player.level().playSound(
                    null,
                    player.getX(), player.getY(), player.getZ(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP,
                    SoundSource.PLAYERS,
                    0.38f,
                    1.32f
            );
            return true;
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("FTB Quests wallet payment hook failed cleanly; falling back to vanilla submit: {}", t.getMessage());
            return false;
        }
    }

    private static boolean hasIncompleteSiblingStageTask(Object thisTask, Object teamData) {
        if (taskGetQuest == null || questGetTasks == null || teamDataIsCompleted == null) return false;
        try {
            Object quest = taskGetQuest.invoke(thisTask);
            if (quest == null) return false;
            Object tasksObj = questGetTasks.invoke(quest);
            if (!(tasksObj instanceof Collection<?> tasks)) return false;
            for (Object sibling : tasks) {
                if (sibling == null || sibling == thisTask) continue;
                String clsName = sibling.getClass().getName();
                if (clsName.endsWith(".StageTask") || clsName.contains("StageTask")) {
                    if (!Boolean.TRUE.equals(teamDataIsCompleted.invoke(teamData, sibling))) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static void playDeclineSound(ServerPlayer player) {
        player.level().playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.VILLAGER_NO,
                SoundSource.PLAYERS,
                0.35f,
                1.0f
        );
    }

    /**
     * Sums ONLY core Terraria coin value (copper/silver/gold/platinum) inside a wallet,
     * leaving decorative coin piles/blocks and any non-coin items untouched.
     */
    public static long getWalletCoreCopper(ItemStack walletStack) {
        LightmansWalletBridge.WalletContents contents = LightmansWalletBridge.readWalletInventory(walletStack);
        long total = 0L;
        for (ItemStack st : contents.slots()) {
            if (!st.isEmpty() && TerrariaCoinHelper.isCoreTerrariaCoin(st)) {
                total += TerrariaCoinHelper.getStackCopperValue(st);
            }
        }
        return total;
    }

    private static long getLooseInventoryCoreCopper(Inventory inv) {
        long total = 0L;
        for (ItemStack st : inv.items) {
            if (!st.isEmpty() && TerrariaCoinHelper.isCoreTerrariaCoin(st)) {
                total += TerrariaCoinHelper.getStackCopperValue(st);
            }
        }
        for (ItemStack st : inv.offhand) {
            if (!st.isEmpty() && TerrariaCoinHelper.isCoreTerrariaCoin(st)) {
                total += TerrariaCoinHelper.getStackCopperValue(st);
            }
        }
        return total;
    }

    /**
     * Deducts up to {@code copperToDeduct} from core Terraria coins inside a wallet ItemStack,
     * preserving non-core-coin items and placing exact 100:1 Terraria change back inside the wallet
     * (safely overflowing into player inventory / drops if a small wallet is completely packed).
     */
    private static long deductCoreCopperFromWallet(ItemStack walletStack, long copperToDeduct, ServerPlayer owner) {
        LightmansWalletBridge.WalletContents contents = LightmansWalletBridge.readWalletInventory(walletStack);
        if (contents.capacity() <= 0 || contents.slots().isEmpty()) return 0L;

        long walletTotal = 0L;
        for (ItemStack st : contents.slots()) {
            if (!st.isEmpty() && TerrariaCoinHelper.isCoreTerrariaCoin(st)) {
                walletTotal += TerrariaCoinHelper.getStackCopperValue(st);
            }
        }
        if (walletTotal <= 0L) return 0L;

        long deducted = Math.min(walletTotal, copperToDeduct);
        long remaining = walletTotal - deducted;

        List<ItemStack> updatedSlots = new ArrayList<>(contents.capacity());
        for (int i = 0; i < contents.capacity(); i++) {
            ItemStack st = i < contents.slots().size() ? contents.slots().get(i) : ItemStack.EMPTY;
            if (!st.isEmpty() && TerrariaCoinHelper.isCoreTerrariaCoin(st)) {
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

        if (!overflow.isEmpty() && owner != null) {
            for (ItemStack extra : overflow) {
                if (!owner.getInventory().add(extra)) {
                    owner.drop(extra, false);
                }
            }
        }
        return deducted;
    }

    /**
     * Deducts exact {@code copperToDeduct} from loose core Terraria coins in the player's inventory/offhand.
     * Prefers shrinking matching-denomination stacks directly when exact, and falls back to making
     * exact 100:1 Terraria change across all loose core coins when higher/lower denominations must be split.
     */
    private static long deductCoreCopperFromInventory(
            ServerPlayer player,
            long copperToDeduct,
            String preferredCoinId,
            long preferredUnitCopper
    ) {
        Inventory inv = player.getInventory();
        long remaining = copperToDeduct;

        // Fast path: if we can cleanly shrink exact matching denomination stacks without breaking other coins
        if (preferredUnitCopper > 0L && (remaining % preferredUnitCopper) == 0L) {
            long exactAvailable = countMatchingLooseCoins(inv, preferredCoinId);
            long exactNeeded = remaining / preferredUnitCopper;
            if (exactAvailable >= exactNeeded) {
                long leftCount = exactNeeded;
                leftCount = shrinkMatchingInList(inv.items, preferredCoinId, leftCount);
                if (leftCount > 0L) {
                    leftCount = shrinkMatchingInList(inv.offhand, preferredCoinId, leftCount);
                }
                return (exactNeeded - leftCount) * preferredUnitCopper;
            }
        }

        // General path: aggregate all loose core Terraria coins, deduct exact copper, and return 100:1 change
        long looseTotal = getLooseInventoryCoreCopper(inv);
        if (looseTotal <= 0L) return 0L;

        long deducted = Math.min(looseTotal, remaining);
        long changeCopper = looseTotal - deducted;

        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack st = inv.items.get(i);
            if (!st.isEmpty() && TerrariaCoinHelper.isCoreTerrariaCoin(st)) {
                inv.items.set(i, ItemStack.EMPTY);
            }
        }
        for (int i = 0; i < inv.offhand.size(); i++) {
            ItemStack st = inv.offhand.get(i);
            if (!st.isEmpty() && TerrariaCoinHelper.isCoreTerrariaCoin(st)) {
                inv.offhand.set(i, ItemStack.EMPTY);
            }
        }

        for (ItemStack change : TerrariaCoinHelper.toTerrariaCoinStacks(changeCopper)) {
            if (!inv.add(change)) {
                player.drop(change, false);
            }
        }
        return deducted;
    }

    private static long countMatchingLooseCoins(Inventory inv, String coinId) {
        long count = 0L;
        for (ItemStack st : inv.items) {
            if (!st.isEmpty() && coinId.equals(BuiltInRegistries.ITEM.getKey(st.getItem()).toString())) {
                count += st.getCount();
            }
        }
        for (ItemStack st : inv.offhand) {
            if (!st.isEmpty() && coinId.equals(BuiltInRegistries.ITEM.getKey(st.getItem()).toString())) {
                count += st.getCount();
            }
        }
        return count;
    }

    private static long shrinkMatchingInList(List<ItemStack> slots, String coinId, long toTake) {
        long remaining = toTake;
        for (int i = 0; i < slots.size() && remaining > 0L; i++) {
            ItemStack st = slots.get(i);
            if (!st.isEmpty() && coinId.equals(BuiltInRegistries.ITEM.getKey(st.getItem()).toString())) {
                int take = (int) Math.min(remaining, st.getCount());
                st.shrink(take);
                if (st.isEmpty()) {
                    slots.set(i, ItemStack.EMPTY);
                }
                remaining -= take;
            }
        }
        return remaining;
    }

    private static void ensureFtbReflection(Class<?> taskClass, Class<?> teamDataClass) {
        if (reflectionInit) return;
        synchronized (QuestMarketWalletPayment.class) {
            if (reflectionInit) return;
            teamDataIsCompleted = findCompatibleMethod(teamDataClass, "isCompleted", taskClass);
            teamDataGetProgress = findCompatibleMethod(teamDataClass, "getProgress", taskClass);
            teamDataAddProgress = findCompatibleMethod(teamDataClass, "addProgress", taskClass, long.class);
            taskGetQuest = findZeroArgMethod(taskClass, "getQuest");
            if (taskGetQuest != null) {
                questGetTasks = findZeroArgMethod(taskGetQuest.getReturnType(), "getTasks");
            }
            reflectionInit = true;
        }
    }

    @Nullable
    private static Method findZeroArgMethod(Class<?> owner, String name) {
        try {
            return owner.getMethod(name);
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Nullable
    private static Method findCompatibleMethod(Class<?> owner, String name, Class<?>... argTypes) {
        for (Method m : owner.getMethods()) {
            if (!name.equals(m.getName())) continue;
            Class<?>[] params = m.getParameterTypes();
            if (params.length != argTypes.length) continue;
            boolean ok = true;
            for (int i = 0; i < params.length; i++) {
                if (params[i].isPrimitive()) {
                    if (params[i] != argTypes[i]) {
                        ok = false;
                        break;
                    }
                } else if (!params[i].isAssignableFrom(argTypes[i])) {
                    ok = false;
                    break;
                }
            }
            if (ok) return m;
        }
        return null;
    }
}
