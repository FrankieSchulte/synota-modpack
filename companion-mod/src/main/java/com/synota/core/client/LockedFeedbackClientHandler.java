package com.synota.core.client;

import com.synota.core.SynotaCore;
import com.synota.core.config.SynotaConfig;
import com.synota.core.network.ShowBannerPacket;
import com.synota.core.network.ShowToastPacket;
import com.synota.core.progression.LockedContentHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.lang.reflect.Method;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Client-side locked-item / locked-portal HUD bridge:
 * 1. Promotes AStages / Synota lock system messages ("✖ Locked: ...", "✖ The ... Portal is sealed!")
 *    into animated Frontier HUD Toasts & Danger Banners (optionally suppressing duplicate chat spam).
 * 2. Stamps color-coded JEI-searchable Tier badges ("Tier 0 · Homestead" .. "Tier 5 · Convergence")
 *    onto every item in #synota:tier_0..5, appending "(Locked)" when hovered by an under-tiered
 *    survival player and avoiding duplicates with KubeJS.
 * 3. Pulses the hotbar Lock Pill whenever an under-tiered player attempts to swing, use, or fire a locked item.
 */
@EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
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

    /**
     * Stamps a clean, color-coded Tier badge on every #synota:tier_0..5 item.
     * Runs at LOW priority after KubeJS 00_synota_tooltips.js and works even when
     * {@code event.getEntity() == null} so JEI's tooltip search index picks up
     * plain "tier 0" .. "tier 5" searches across the entire pack.
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        int displayTier = LockedContentHandler.getDisplayTierForItem(stack);
        if (displayTier < 0) return;

        // Avoid duplicate Tier lines with KubeJS 00_synota_tooltips.js or other tier badges
        for (Component existing : event.getToolTip()) {
            if (existing.getString().contains("Tier ")) {
                return;
            }
        }

        String badgeText = switch (displayTier) {
            case 0 -> "Tier 0 · Homestead";
            case 1 -> "Tier 1 · Frontier";
            case 2 -> "Tier 2 · Sky & Steel";
            case 3 -> "Tier 3 · Scorched Depths";
            case 4 -> "Tier 4 · Void & Mastery";
            case 5 -> "Tier 5 · Convergence";
            default -> "";
        };
        if (badgeText.isEmpty()) return;

        ChatFormatting color = switch (displayTier) {
            case 0 -> ChatFormatting.GREEN;
            case 1 -> ChatFormatting.AQUA;
            case 2 -> ChatFormatting.GOLD;
            case 3 -> ChatFormatting.RED;
            case 4 -> ChatFormatting.LIGHT_PURPLE;
            case 5 -> ChatFormatting.GOLD;
            default -> ChatFormatting.GRAY;
        };

        MutableComponent line = Component.literal(badgeText).withStyle(color);

        // Append (Locked) live when hovered by an under-tiered survival player (keep JEI null-entity index clean)
        Player player = event.getEntity();
        if (player != null && !player.isCreative() && !player.isSpectator()) {
            int reqTier = LockedContentHandler.getRequiredTierForItem(stack);
            if (reqTier > 0 && ClientProgressState.getPartyTier() < reqTier) {
                line.append(Component.literal(" (Locked)").withStyle(ChatFormatting.GRAY));
            }
        }

        event.getToolTip().add(line);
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

    /**
     * Optional client-side hook on Scorched Guns' {@code GunFireEvent.Pre} so trying to fire
     * a tier-locked firearm immediately pulses the hotbar Lock Pill and prevents client recoil/sound desync.
     */
    public static void registerDynamicClientListeners() {
        if (!ModList.get().isLoaded("scguns")) return;
        try {
            Class<? extends Event> gunFirePreClass =
                    Class.forName("top.ribs.scguns.event.GunFireEvent$Pre").asSubclass(Event.class);
            Method getStack = gunFirePreClass.getMethod("getStack");
            Method isClient = gunFirePreClass.getMethod("isClient");
            addClientListener(gunFirePreClass, evt -> {
                try {
                    if (!Boolean.TRUE.equals(isClient.invoke(evt))) return;
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.player == null || mc.player.isCreative() || mc.player.isSpectator()) return;
                    Object stackObj = getStack.invoke(evt);
                    ItemStack stack = (stackObj instanceof ItemStack is && !is.isEmpty())
                            ? is
                            : mc.player.getMainHandItem();
                    int reqTier = LockedContentHandler.getRequiredTierForItem(stack);
                    if (reqTier > 0 && ClientProgressState.getPartyTier() < reqTier) {
                        if (evt instanceof ICancellableEvent cancellable) {
                            cancellable.setCanceled(true);
                        }
                        if (SynotaConfig.CLIENT.enableLockedItemHud.get()) {
                            ClientProgressState.triggerLockPulse();
                        }
                    }
                } catch (Throwable ignored) {}
            });
        } catch (Throwable ignored) {}
    }

    private static <T extends Event> void addClientListener(Class<T> eventClass, Consumer<T> handler) {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, eventClass, handler);
    }

    private static void pulseIfLocked(ItemStack stack) {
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
