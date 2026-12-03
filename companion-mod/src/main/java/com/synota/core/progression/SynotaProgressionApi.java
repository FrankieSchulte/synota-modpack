package com.synota.core.progression;

import com.synota.core.attachment.SynotaAttachments;
import com.synota.core.death.DeathStakesHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Reflection-friendly public static progression API for external companion mods (e.g., Agent 6's
 * {@code synota_oracle} / Verity AI assistant).
 *
 * <p>All method signatures intentionally use only standard JDK and Minecraft types
 * ({@link ServerPlayer}, {@link ItemStack}, {@code int}, {@code boolean}, {@link String}, {@link Map})
 * so external mods can invoke them cleanly via reflection with zero compile-time dependency on
 * {@code synota_core}.
 */
public final class SynotaProgressionApi {
    private SynotaProgressionApi() {}

    /**
     * Returns the player's synced party Frontier Tier ({@code 0..5}) directly from
     * {@link SynotaAttachments#PROGRESSION}.
     */
    public static int getPartyTier(ServerPlayer player) {
        return player == null ? 0 : ProgressionSyncHandler.getPartyTier(player);
    }

    /**
     * Returns the player's personal Tech branch tier ({@code 0..4}).
     */
    public static int getTechTier(ServerPlayer player) {
        return player == null ? 0 : ProgressionSyncHandler.getTechTier(player);
    }

    /**
     * Returns the player's personal Magic branch tier ({@code 0..4}).
     */
    public static int getMagicTier(ServerPlayer player) {
        return player == null ? 0 : ProgressionSyncHandler.getMagicTier(player);
    }

    /**
     * Returns the hard lock tier ({@code 1..5}) required to wield/use/equip {@code stack},
     * or {@code 0} if the item is not tier-locked.
     */
    public static int getRequiredTier(ItemStack stack) {
        return LockedContentHandler.getRequiredTierForItem(stack);
    }

    /**
     * Returns the display/JEI tier ({@code 0..5}) assigned to {@code stack},
     * or {@code -1} if the item is not tagged in {@code #synota:tier_0..5}.
     */
    public static int getDisplayTier(ItemStack stack) {
        return LockedContentHandler.getDisplayTierForItem(stack);
    }

    /**
     * Returns {@code true} if {@code stack} is currently locked for {@code player}
     * (always {@code false} for Creative/Spectator players or unlocked items).
     */
    public static boolean isItemLockedFor(ServerPlayer player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty()) return false;
        if (player.isCreative() || player.isSpectator()) return false;
        int reqTier = LockedContentHandler.getRequiredTierForItem(stack);
        return reqTier > 0 && ProgressionSyncHandler.getPartyTier(player) < reqTier;
    }

    /**
     * Returns a clear, player-facing explanation of why {@code stack} is locked for {@code player},
     * including required tier, current party tier, and the exact unlock hint — or {@code ""} if unlocked.
     */
    public static String describeLockReason(ServerPlayer player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty()) return "";
        if (player.isCreative() || player.isSpectator()) return "";

        int reqTier = LockedContentHandler.getRequiredTierForItem(stack);
        if (reqTier <= 0) return "";

        int partyTier = ProgressionSyncHandler.getPartyTier(player);
        if (partyTier >= reqTier) return "";

        FrontierTier required = FrontierTier.byLevel(reqTier);
        FrontierTier current = FrontierTier.byLevel(partyTier);
        return "Locked: requires Tier " + required.roman + " (" + required.displayName
                + ") — you are currently Tier " + current.roman + " (" + current.displayName
                + "). Unlock requirement: " + required.unlockRequirementHint() + ".";
    }

    /**
     * Returns a concise single-line progression &amp; held-item status summary ideal for
     * injecting directly into Verity's live player context.
     */
    public static String getProgressionSummary(ServerPlayer player) {
        if (player == null) return "Unknown player";

        int party = ProgressionSyncHandler.getPartyTier(player);
        int tech = ProgressionSyncHandler.getTechTier(player);
        int magic = ProgressionSyncHandler.getMagicTier(player);
        FrontierTier cur = FrontierTier.byLevel(party);
        boolean earlySyn = ProgressionSyncHandler.hasEarlySynergy(tech, magic);
        boolean apexSyn = ProgressionSyncHandler.hasApexSynergy(tech, magic);

        StringBuilder sb = new StringBuilder();
        sb.append("Party Tier ").append(party).append(" (").append(cur.displayName).append(")");
        sb.append(" | Tech Tier ").append(tech);
        sb.append(" | Magic Tier ").append(magic);
        if (apexSyn) {
            sb.append(" | Synergy: Apex Magitech Convergence");
        } else if (earlySyn) {
            sb.append(" | Synergy: Early Magitech");
        }
        if (party < 5) {
            FrontierTier next = FrontierTier.byLevel(party + 1);
            sb.append(" | Next Gate: Tier ").append(next.roman)
                    .append(" (").append(next.displayName).append(") — ")
                    .append(next.unlockRequirementHint());
        } else {
            sb.append(" | Next Gate: Max Tier Achieved");
        }

        ItemStack main = player.getMainHandItem();
        if (!main.isEmpty()) {
            String lockReason = describeLockReason(player, main);
            if (!lockReason.isEmpty()) {
                sb.append(" | Mainhand (").append(main.getHoverName().getString()).append("): ").append(lockReason);
            } else {
                int displayTier = getDisplayTier(main);
                if (displayTier >= 0) {
                    sb.append(" | Mainhand (").append(main.getHoverName().getString())
                            .append("): Unlocked (Tier ").append(displayTier).append(")");
                }
            }
        }

        ItemStack off = player.getOffhandItem();
        if (!off.isEmpty()) {
            String offLock = describeLockReason(player, off);
            if (!offLock.isEmpty()) {
                sb.append(" | Offhand (").append(off.getHoverName().getString()).append("): ").append(offLock);
            }
        }

        return sb.toString();
    }

    /**
     * Returns a structured, unmodifiable snapshot map of the player's live Synota progression,
     * held-item lock state, and carried unbanked coin balance for programmatic diagnostics.
     */
    public static Map<String, Object> getProgressionSnapshot(ServerPlayer player) {
        if (player == null) return Map.of();

        int party = ProgressionSyncHandler.getPartyTier(player);
        int tech = ProgressionSyncHandler.getTechTier(player);
        int magic = ProgressionSyncHandler.getMagicTier(player);
        FrontierTier cur = FrontierTier.byLevel(party);

        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        long carriedCopper = DeathStakesHandler.computeTotalCarriedCopper(player);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("partyTier", party);
        out.put("partyTierRoman", cur.roman);
        out.put("partyTierName", cur.displayName);
        out.put("techTier", tech);
        out.put("magicTier", magic);
        out.put("earlySynergy", ProgressionSyncHandler.hasEarlySynergy(tech, magic));
        out.put("apexSynergy", ProgressionSyncHandler.hasApexSynergy(tech, magic));
        if (party < 5) {
            FrontierTier next = FrontierTier.byLevel(party + 1);
            out.put("nextTier", party + 1);
            out.put("nextTierName", next.displayName);
            out.put("nextTierHint", next.unlockRequirementHint());
        } else {
            out.put("nextTier", 5);
            out.put("nextTierName", cur.displayName);
            out.put("nextTierHint", "Magitech Convergence Achieved");
        }
        out.put("mainHandLocked", isItemLockedFor(player, main));
        out.put("mainHandRequiredTier", getRequiredTier(main));
        out.put("mainHandLockReason", describeLockReason(player, main));
        out.put("offHandLocked", isItemLockedFor(player, off));
        out.put("offHandRequiredTier", getRequiredTier(off));
        out.put("offHandLockReason", describeLockReason(player, off));
        out.put("carriedCopper", carriedCopper);
        out.put("carriedCoinsFormatted", DeathStakesHandler.formatTerrariaCoins(carriedCopper));
        return Collections.unmodifiableMap(out);
    }
}
