package com.synota.core.client;

import com.synota.core.SynotaCore;
import com.synota.core.config.SynotaConfig;
import com.synota.core.network.ShowBannerPacket;
import com.synota.core.network.ShowToastPacket;
import com.synota.core.progression.FrontierTier;
import com.synota.core.progression.LockedContentHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Client-side locked-item / locked-portal HUD bridge:
 * 1. Promotes AStages / Synota lock system messages ("✖ Locked: ...", "✖ The ... Portal is sealed!")
 *    into animated Frontier HUD Toasts & Danger Banners (optionally suppressing duplicate chat spam).
 * 2. Adds crisp Frontier Guild tier-lock tooltip lines for #synota:tier_1..5_locked items while under-tiered.
 * 3. Pulses the hotbar Lock Pill whenever an under-tiered player attempts to swing or use a locked item.
 */
@Mod.EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
public final class LockedFeedbackClientHandler {
    private static final Pattern TIER_NUMBER_PATTERN = Pattern.compile("tier\\s*([1-5])", Pattern.CASE_INSENSITIVE);
    private static long lastPortalBannerMs = 0L;
    private static long lastLockToastMs = 0L;
    private static String lastLockText = "";

    private LockedFeedbackClientHandler() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onSystemChat(ClientChatReceivedEvent.System event) {
        if (!SynotaConfig.CLIENT.enableLockedItemHud.get()) return;
        String raw = event.getMessage().getString();
        if (raw == null || raw.isBlank()) return;
        String clean = raw.trim();
        String lower = clean.toLowerCase(Locale.ROOT);

        // 1. Sealed Dimension Portals (Nether / End / Aether)
        if ((clean.startsWith("✖") || lower.contains("portal is sealed"))
                && lower.contains("portal is sealed")) {
            long now = Util.getMillis();
            if (now - lastPortalBannerMs >= 3500L) {
                lastPortalBannerMs = now;
                String stripped = clean.replaceFirst("^[✖×xX\\s]+", "").trim();
                int tier = inferTierFromMessage(stripped, lower.contains("end") ? 4 : (lower.contains("nether") ? 3 : 2));
                String title = lower.contains("nether") ? "NETHER PORTAL SEALED"
                        : (lower.contains("end") ? "END PORTAL SEALED"
                        : (lower.contains("aether") ? "AETHER PORTAL SEALED" : "DIMENSION SEALED"));
                String subtitle = stripped;
                int bangIdx = stripped.indexOf('!');
                if (bangIdx > 0 && bangIdx + 1 < stripped.length()) {
                    subtitle = stripped.substring(bangIdx + 1).trim();
                }
                ClientProgressState.pushMilestoneBanner(ShowBannerPacket.Style.DANGER_WARNING, tier, title, subtitle);
            }
            if (SynotaConfig.CLIENT.suppressDuplicateLockChat.get()) {
                event.setCanceled(true);
            }
            return;
        }

        // 2. AStages Soft-Loot Locked Tools / Armor / Stations
        if (clean.startsWith("✖ Locked:") || lower.startsWith("locked: requires")) {
            String stripped = clean.replaceFirst("^[✖×\\s]*Locked:\\s*", "").trim();
            long now = Util.getMillis();
            if (!stripped.equals(lastLockText) || (now - lastLockToastMs) >= 900L) {
                lastLockToastMs = now;
                lastLockText = stripped;
                ClientProgressState.pushToast(ShowToastPacket.Kind.LOCKED, "Tier-Locked Equipment", stripped);
            } else {
                ClientProgressState.triggerLockPulse();
            }
            if (SynotaConfig.CLIENT.suppressDuplicateLockChat.get()) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        if (!SynotaConfig.CLIENT.enableLockedItemHud.get()) return;
        if (event.getEntity() == null) return;
        if (event.getEntity().isCreative() || event.getEntity().isSpectator()) return;

        int reqTier = LockedContentHandler.getRequiredTierForItem(event.getItemStack());
        if (reqTier <= 0 || ClientProgressState.getPartyTier() >= reqTier) return;

        // Avoid adding a duplicate lock line if AStages or KubeJS already appended one
        for (Component line : event.getToolTip()) {
            String s = line.getString().toLowerCase(Locale.ROOT);
            if (s.contains("locked") && s.contains("tier")) {
                return;
            }
        }

        FrontierTier tier = FrontierTier.byLevel(reqTier);
        event.getToolTip().add(
                Component.literal("✖ ")
                        .withStyle(ChatFormatting.RED)
                        .append(Component.translatable("synota_core.hud.locked_item_tooltip", tier.roman, tier.displayName)
                                .withStyle(ChatFormatting.GOLD))
        );
    }

    @SubscribeEvent
    public static void onClientRightClick(PlayerInteractEvent.RightClickItem event) {
        if (!event.getLevel().isClientSide()) return;
        pulseIfLocked(event.getItemStack());
    }

    @SubscribeEvent
    public static void onClientLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (!event.getLevel().isClientSide()) return;
        pulseIfLocked(event.getItemStack());
    }

    @SubscribeEvent
    public static void onClientAttackEntity(AttackEntityEvent event) {
        if (event.getEntity() == null || !event.getEntity().level().isClientSide()) return;
        var main = event.getEntity().getMainHandItem();
        pulseIfLocked(main.isEmpty() ? event.getEntity().getOffhandItem() : main);
    }

    private static void pulseIfLocked(net.minecraft.world.item.ItemStack stack) {
        if (!SynotaConfig.CLIENT.enableLockedItemHud.get()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isCreative() || mc.player.isSpectator()) return;
        int reqTier = LockedContentHandler.getRequiredTierForItem(stack);
        if (reqTier > 0 && ClientProgressState.getPartyTier() < reqTier) {
            ClientProgressState.triggerLockPulse();
        }
    }

    private static int inferTierFromMessage(String text, int fallback) {
        Matcher m = TIER_NUMBER_PATTERN.matcher(text);
        if (m.find()) {
            try {
                return Integer.parseInt(m.group(1));
            } catch (NumberFormatException ignored) {
            }
        }
        return fallback;
    }
}
