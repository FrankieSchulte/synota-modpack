package com.synota.core.progression;

import com.synota.core.config.SynotaConfig;
import com.synota.core.network.ShowToastPacket;
import com.synota.core.network.SynotaNetwork;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Canonical data-driven Tier lock tags (#synota:tier_1..4_locked items, #synota:tier_1..4_ores blocks)
 * and non-X-ray server feedback when an under-tiered player breaks a disguised locked ore vein.
 */
public final class LockedContentHandler {
    public static final TagKey<Item> TIER_1_LOCKED_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_1_locked"));
    public static final TagKey<Item> TIER_2_LOCKED_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_2_locked"));
    public static final TagKey<Item> TIER_3_LOCKED_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_3_locked"));
    public static final TagKey<Item> TIER_4_LOCKED_ITEMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_4_locked"));

    public static final TagKey<Block> TIER_1_ORES = BlockTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_1_ores"));
    public static final TagKey<Block> TIER_2_ORES = BlockTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_2_ores"));
    public static final TagKey<Block> TIER_3_ORES = BlockTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_3_ores"));
    public static final TagKey<Block> TIER_4_ORES = BlockTags.create(ResourceLocation.fromNamespaceAndPath("synota", "tier_4_ores"));

    private final Map<String, Long> lastOreHintByPlayerTier = new ConcurrentHashMap<>();

    public static int getRequiredTierForItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0;
        if (stack.is(TIER_4_LOCKED_ITEMS)) return 4;
        if (stack.is(TIER_3_LOCKED_ITEMS)) return 3;
        if (stack.is(TIER_2_LOCKED_ITEMS)) return 2;
        if (stack.is(TIER_1_LOCKED_ITEMS)) return 1;
        return 0;
    }

    public static int getRequiredTierForOre(BlockState state) {
        if (state == null) return 0;
        if (state.is(TIER_4_ORES)) return 4;
        if (state.is(TIER_3_ORES)) return 3;
        if (state.is(TIER_2_ORES)) return 2;
        if (state.is(TIER_1_ORES)) return 1;
        return 0;
    }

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
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        lastOreHintByPlayerTier.clear();
    }
}
