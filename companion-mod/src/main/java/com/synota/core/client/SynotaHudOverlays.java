package com.synota.core.client;

import com.synota.core.SynotaCore;
import com.synota.core.client.skills.ClientSkillState;
import com.synota.core.client.skills.SkillKeyBindings;
import com.synota.core.config.SynotaConfig;
import com.synota.core.economy.TerrariaCoinHelper;
import com.synota.core.network.ShowBannerPacket;
import com.synota.core.network.ShowToastPacket;
import com.synota.core.progression.FrontierTier;
import com.synota.core.progression.LockedContentHandler;
import com.synota.core.progression.ProgressionSyncHandler;
import com.synota.core.skills.PlayerSkillData;
import com.synota.core.skills.SkillPerk;
import com.synota.core.skills.SkillRarity;
import com.synota.core.skills.SkillRegistry;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Renders the cohesive Frontier Guild HUD Suite:
 * 1. Valheim-style Biome & Tier Entry Banner (top-center, feathered veil, Title Case & biome-tuned themes)
 * 2. Elden Ring / Valheim Milestone & Boss Triumph Fanfare (upper-center with shimmer motes & bloom)
 * 3. Compact Frontier Guild Tier Crest Medallion (4-corner configurable, 15x15 beveled medallion, 4-pip Tech/Magic bars)
 * 4. Live Terraria Coin HUD Counter (auto-hide on coin change or persistent, rendering 1:1 coin icons & +/- delta)
 * 5. Animated Slide-In Notification Toasts (auto-wrapped multi-line text, smooth vertical spring glide)
 * 6. Proactive Held Locked-Item HUD Pill (sleek minimal lock badge above hotbar when holding under-tiered gear)
 */
@Mod.EventBusSubscriber(modid = SynotaCore.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SynotaHudOverlays {
    public static final int CREST_HEIGHT = 26;
    public static final int COIN_PILL_HEIGHT = 16;

    private static float lockedPillAlpha = 0.0f;
    private static int lastLockedPillTier = 0;

    private static ItemStack cachedCopperIcon = ItemStack.EMPTY;
    private static ItemStack cachedSilverIcon = ItemStack.EMPTY;
    private static ItemStack cachedGoldIcon = ItemStack.EMPTY;
    private static ItemStack cachedPlatinumIcon = ItemStack.EMPTY;
    private static boolean coinIconsResolved = false;

    private static final Pattern INLINE_COIN_TOKEN = Pattern.compile("(?<![A-Za-z0-9])(\\d+)([pPgGsScC])(?![A-Za-z0-9])");

    public record InlineToken(String text, ItemStack coinIcon, String fallbackSuffix, int rgb, boolean leadingSpace) {
        public boolean isCoin() {
            return coinIcon != null;
        }
    }

    private SynotaHudOverlays() {}

    /**
     * Suppresses live HUD crest/coin/lock overlays whenever a non-chat screen (Inventory, Chest,
     * Wallet, Pause, Questbook, etc.) is open so {@link GuildDrawerScreenOverlay} is the sole
     * screen-aware renderer on container and pause screens with zero duplicate banners.
     */
    private static boolean isNonChatScreenOpen(Minecraft mc) {
        return mc.screen != null && !(mc.screen instanceof ChatScreen);
    }

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "synota_tier_crest", SynotaHudOverlays::renderTierCrest);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "synota_coin_hud", SynotaHudOverlays::renderCoinHud);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "synota_locked_item_pill", SynotaHudOverlays::renderLockedItemPill);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "synota_biome_banner", SynotaHudOverlays::renderBiomeBanner);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "synota_milestone_fanfare", SynotaHudOverlays::renderMilestoneFanfare);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "synota_toasts", SynotaHudOverlays::renderToasts);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "synota_roguelike_skills", SynotaHudOverlays::renderRoguelikeSkillsHud);
    }

    // ------------------------------------------------------------------------
    // 1. Valheim-Style Biome & Tier Entry Banner
    // ------------------------------------------------------------------------
    private static void renderBiomeBanner(ForgeGui gui, GuiGraphics gg, float partialTick, int screenW, int screenH) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;

        long now = Util.getMillis();
        ClientProgressState.ActiveBiomeBanner banner = ClientProgressState.getActiveBiomeBanner(now);
        if (banner == null) return;

        // Avoid visual clash if a major Milestone Fanfare is playing simultaneously
        if (ClientProgressState.getActiveMilestone(now) != null) return;

        float elapsed = (now - banner.startMs()) / 1000.0f;
        float total = banner.durationMs() / 1000.0f;
        float fadeIn = FrontierTheme.easeOutCubic(elapsed / 0.65f);
        float fadeOut = 1.0f - FrontierTheme.easeInCubic((elapsed - (total - 0.85f)) / 0.85f);
        float alpha = FrontierTheme.clamp01(Math.min(fadeIn, fadeOut));
        if (alpha <= 0.01f) return;

        Font font = mc.font;
        FrontierTier bTier = banner.biomeTier();
        boolean danger = banner.isDanger();

        int primaryRgb = danger ? FrontierTheme.DANGER_RED : banner.primaryRgb();
        int accentRgb = danger ? FrontierTheme.DANGER_AMBER : banner.accentRgb();
        int titleRgb = danger ? 0xFFF0EC : banner.titleRgb();

        if (danger) {
            float pulse = (float) (0.55 + 0.45 * Math.sin(elapsed * 4.4f));
            FrontierTheme.drawDangerEdgePulse(gg, screenW, screenH, alpha * pulse);
        }

        int cx = screenW / 2;
        int baseY = SynotaConfig.CLIENT.biomeBannerYOffset.get() + Math.round((1.0f - fadeIn) * -8.0f);

        String titleText = banner.biomeName();
        String tierPill = danger
                ? ("⚠ Tier " + bTier.roman + " Danger · " + bTier.unlockRequirementHint())
                : ("Tier " + bTier.roman + " · " + banner.flavorTag() + " · " + banner.regionTag());

        float titleIntro = FrontierTheme.easeOutCubic((elapsed - 0.08f) / 0.55f);
        float subIntro = FrontierTheme.easeOutCubic((elapsed - 0.22f) / 0.52f);
        float titleAlpha = alpha * titleIntro;
        float subAlpha = alpha * subIntro;

        float titleScale = 1.48f * (0.94f + 0.06f * titleIntro);
        int scaledTitleW = Math.round(font.width(titleText) * titleScale);
        int subW = Math.round(font.width(tierPill) * 0.82f);
        int ruleTargetHalf = Math.max(76, Math.min(screenW / 3, Math.max(scaledTitleW, subW) / 2 + 24));
        int ruleHalf = Math.round(ruleTargetHalf * FrontierTheme.easeOutCubic(elapsed / 0.78f));

        FrontierTheme.drawFeatheredVeil(gg, cx, baseY - 9, baseY + 36, ruleTargetHalf + 34, alpha, 0x07090F, 0.56f);

        if (bTier.level >= 2 || danger) {
            FrontierTheme.drawFloatingMotes(gg, cx, baseY + 14, ruleTargetHalf, 16, elapsed, alpha * 0.65f, primaryRgb, accentRgb, 10);
        }

        FrontierTheme.drawBloomCenteredString(gg, font, titleText, cx, baseY, titleScale, titleRgb, primaryRgb, titleAlpha);

        float shimmer = elapsed * 0.58f;
        FrontierTheme.drawOrnateRule(gg, cx, baseY + 18, ruleHalf, alpha, primaryRgb, accentRgb, shimmer);

        if (subAlpha > 0.01f) {
            int subColor = danger
                    ? FrontierTheme.lerpRgb(FrontierTheme.DANGER_AMBER, 0xFFCCCC, 0.35f + 0.35f * (float) Math.sin(elapsed * 5.2f))
                    : accentRgb;
            gg.pose().pushPose();
            gg.pose().translate(cx, baseY + 24, 0.0f);
            gg.pose().scale(0.82f, 0.82f, 1.0f);
            gg.drawCenteredString(font, tierPill, 0, 0, FrontierTheme.withAlpha(subColor, subAlpha * 0.96f));
            gg.pose().popPose();
        }
    }

    // ------------------------------------------------------------------------
    // 2. Cinematic Center-Upper Milestone, Boss Triumph & Portal Seal Fanfare
    // ------------------------------------------------------------------------
    private static void renderMilestoneFanfare(ForgeGui gui, GuiGraphics gg, float partialTick, int screenW, int screenH) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;

        long now = Util.getMillis();
        ClientProgressState.ActiveMilestoneBanner banner = ClientProgressState.getActiveMilestone(now);
        if (banner == null) return;

        float elapsed = (now - banner.startMs()) / 1000.0f;
        float total = banner.durationMs() / 1000.0f;
        float intro = FrontierTheme.easeOutCubic(elapsed / 0.68f);
        float outro = 1.0f - FrontierTheme.easeInCubic((elapsed - (total - 0.95f)) / 0.95f);
        float alpha = FrontierTheme.clamp01(Math.min(intro, outro));
        if (alpha <= 0.01f) return;

        Font font = mc.font;
        FrontierTier tier = banner.tier();
        boolean isDanger = banner.style() == ShowBannerPacket.Style.DANGER_WARNING;
        boolean isBoss = banner.style() == ShowBannerPacket.Style.BOSS_TRIUMPH;

        int primaryRgb = isDanger ? FrontierTheme.DANGER_RED : (isBoss ? 0xF5B942 : tier.primaryRgb);
        int accentRgb = isDanger ? FrontierTheme.DANGER_AMBER : (isBoss ? 0xFFF2B2 : tier.accentRgb);

        if (isDanger) {
            float pulse = (float) (0.55 + 0.45 * Math.sin(elapsed * 5.0f));
            FrontierTheme.drawDangerEdgePulse(gg, screenW, screenH, alpha * pulse);
        }

        int cx = screenW / 2;
        int cy = Math.max(54, screenH / 5) + Math.round((1.0f - intro) * 10.0f);

        float titleIntro = FrontierTheme.easeOutBack(Math.min(1.0f, Math.max(0.0f, (elapsed - 0.06f) / 0.72f)));
        float subIntro = FrontierTheme.easeOutCubic((elapsed - 0.28f) / 0.55f);

        float titleScale = (isBoss ? 1.85f : 1.72f) * (0.88f + 0.12f * titleIntro);
        int titleW = Math.round(font.width(banner.title()) * titleScale);
        int subW = font.width(banner.subtitle());
        int maxHalf = Math.max(112, Math.min(screenW / 2 - 24, Math.max(titleW, subW) / 2 + 36));
        int ruleHalf = Math.round(maxHalf * FrontierTheme.easeOutCubic(elapsed / 0.80f));

        FrontierTheme.drawFeatheredVeil(gg, cx, cy - 26, cy + 62, maxHalf + 42, alpha, 0x05070C, 0.72f);

        if (elapsed < 0.75f) {
            float burst = (1.0f - elapsed / 0.75f);
            int burstHalf = Math.round(maxHalf * (0.4f + 0.8f * (1.0f - burst)));
            FrontierTheme.drawFeatheredVeil(gg, cx, cy - 10, cy + 28, burstHalf, alpha * burst * 0.55f, accentRgb, 0.42f);
        }

        int moteCount = isBoss ? 28 : 20;
        FrontierTheme.drawFloatingMotes(gg, cx, cy + 12, maxHalf + 8, 30, elapsed, alpha, primaryRgb, accentRgb, moteCount);

        float shimmer = elapsed * 0.48f;
        FrontierTheme.drawOrnateRule(gg, cx, cy - 9, (int) (ruleHalf * 0.82f), alpha * 0.88f, primaryRgb, accentRgb, shimmer);
        FrontierTheme.drawOrnateRule(gg, cx, cy + 27, ruleHalf, alpha, primaryRgb, accentRgb, shimmer + 0.5f);

        FrontierTheme.drawBloomCenteredString(gg, font, banner.title(), cx, cy + 1, titleScale, accentRgb, primaryRgb, alpha);

        if (!banner.subtitle().isEmpty() && subIntro > 0.01f) {
            gg.drawCenteredString(
                    font,
                    banner.subtitle(),
                    cx,
                    cy + 34,
                    FrontierTheme.withAlpha(FrontierTheme.TEXT_LIGHT, alpha * subIntro * 0.95f)
            );
        }
    }

    // ------------------------------------------------------------------------
    // 3. Compact Frontier Guild Tier Crest Medallion (4-Corner HUD)
    // ------------------------------------------------------------------------
    private static void renderTierCrest(ForgeGui gui, GuiGraphics gg, float partialTick, int screenW, int screenH) {
        if (!SynotaConfig.CLIENT.enableTierCrestHud.get()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.options.renderDebug || mc.player == null || isNonChatScreenOpen(mc)) return;

        int[] bounds = computeTierCrestBounds(mc.font, screenW, screenH);
        drawTierCrestAt(gg, mc.font, bounds[0], bounds[1], bounds[2], Util.getMillis(), 1.0f);
    }

    /**
     * Computes {x, y, width, height} of the Tier Crest so both HUD overlays and the expandable Guild Drawer share exact geometry.
     */
    public static int[] computeTierCrestBounds(Font font, int screenW, int screenH) {
        FrontierTier tier = FrontierTier.byLevel(ClientProgressState.getPartyTier());
        int techT = ClientProgressState.getTechTier();
        int magicT = ClientProgressState.getMagicTier();
        boolean earlySynergy = ProgressionSyncHandler.hasEarlySynergy(techT, magicT);
        boolean inDanger = ClientProgressState.isCurrentlyInDangerBiome();

        String tierLabel = "Tier " + tier.roman;
        String subLabel = tier.displayName;

        boolean showBranchBars = techT > 0 || magicT > 0;
        int textLeftPad = 27;
        int rightPad = 9;
        int branchAreaW = showBranchBars ? (earlySynergy ? 29 : 23) : 0;
        int dangerAreaW = inDanger ? 12 : 0;
        int topRowW = textLeftPad + Math.round(font.width(tierLabel) * 0.85f) + (branchAreaW + dangerAreaW > 0 ? 8 + branchAreaW + dangerAreaW : 0) + rightPad;
        int subRowW = textLeftPad + Math.round(font.width(subLabel) * 0.76f) + rightPad;
        int boxW = Math.max(98, Math.max(topRowW, subRowW));

        SynotaConfig.CrestPosition pos = SynotaConfig.CLIENT.tierCrestPosition.get();
        int xOff = SynotaConfig.CLIENT.tierCrestXOffset.get();
        int yOff = SynotaConfig.CLIENT.tierCrestYOffset.get();

        int x = switch (pos) {
            case TOP_RIGHT, BOTTOM_RIGHT -> screenW - boxW - 8 + xOff;
            default -> 8 + xOff;
        };
        int y = switch (pos) {
            case BOTTOM_LEFT, BOTTOM_RIGHT -> screenH - CREST_HEIGHT - 8 + yOff;
            default -> 8 + yOff;
        };
        return new int[]{x, y, boxW, CREST_HEIGHT};
    }

    public static void drawTierCrestAt(GuiGraphics gg, Font font, int x, int y, int boxW, long now, float alpha) {
        FrontierTier tier = FrontierTier.byLevel(ClientProgressState.getPartyTier());
        int techT = ClientProgressState.getTechTier();
        int magicT = ClientProgressState.getMagicTier();
        boolean earlySynergy = ProgressionSyncHandler.hasEarlySynergy(techT, magicT);
        boolean apexSynergy = ProgressionSyncHandler.hasApexSynergy(techT, magicT);
        boolean inDanger = ClientProgressState.isCurrentlyInDangerBiome();

        String tierLabel = "Tier " + tier.roman;
        String subLabel = tier.displayName;
        boolean showBranchBars = techT > 0 || magicT > 0;
        int textLeftPad = 27;

        float tierUpElapsed = (now - ClientProgressState.getLastTierUpMs()) / 1000.0f;
        float flare = (tierUpElapsed >= 0.0f && tierUpElapsed < 1.5f)
                ? (1.0f - FrontierTheme.easeOutCubic(tierUpElapsed / 1.5f))
                : 0.0f;

        float dangerPulse = inDanger ? (float) (0.50 + 0.50 * Math.sin(now / 260.0)) : 0.0f;
        int panelPrimary = inDanger
                ? FrontierTheme.lerpRgb(tier.primaryRgb, FrontierTheme.DANGER_RED, 0.50f * dangerPulse)
                : (flare > 0.01f ? FrontierTheme.lerpRgb(tier.primaryRgb, FrontierTheme.BRASS_BRIGHT, flare * 0.7f) : tier.primaryRgb);
        int panelAccent = apexSynergy
                ? FrontierTheme.lerpRgb(FrontierTheme.BRASS_BRIGHT, FrontierTheme.SYNERGY_CYAN, (float) (0.5 + 0.5 * Math.sin(now / 500.0)))
                : (earlySynergy ? FrontierTheme.lerpRgb(tier.accentRgb, FrontierTheme.SYNERGY_CYAN, 0.35f) : tier.accentRgb);

        float shimmer = ((now % 5500L) / 5500.0f) + flare * 0.5f;
        FrontierTheme.drawFrontierPanel(gg, x, y, boxW, CREST_HEIGHT, 0.90f * alpha, panelPrimary, panelAccent, shimmer, false);
        FrontierTheme.drawDiamondEmblem(gg, font, x + 13, y + 13, tier.roman, alpha, panelPrimary, panelAccent, flare);

        gg.pose().pushPose();
        gg.pose().translate(x + textLeftPad, y + 5, 0.0f);
        gg.pose().scale(0.85f, 0.85f, 1.0f);
        gg.drawString(font, tierLabel, 0, 0, FrontierTheme.withAlpha(tier.accentRgb, 0.98f * alpha), true);
        gg.pose().popPose();

        gg.pose().pushPose();
        gg.pose().translate(x + textLeftPad, y + 15, 0.0f);
        gg.pose().scale(0.76f, 0.76f, 1.0f);
        gg.drawString(font, subLabel, 0, 0, FrontierTheme.withAlpha(FrontierTheme.TEXT_MUTED, 0.92f * alpha), false);
        gg.pose().popPose();

        int rightCursor = x + boxW - 6;
        if (inDanger) {
            int warnCol = FrontierTheme.lerpRgb(FrontierTheme.DANGER_AMBER, FrontierTheme.DANGER_RED, dangerPulse);
            gg.pose().pushPose();
            gg.pose().translate(rightCursor - 6, y + 5, 0.0f);
            gg.pose().scale(0.82f, 0.82f, 1.0f);
            gg.drawString(font, "⚠", 0, 0, FrontierTheme.withAlpha(warnCol, 0.95f * alpha), true);
            gg.pose().popPose();
            rightCursor -= 11;
        }

        if (showBranchBars) {
            int barX = rightCursor - 19;
            drawMasteryPips(gg, barX, y + 5, techT, FrontierTheme.TECH_AMBER, alpha);
            drawMasteryPips(gg, barX, y + 10, magicT, FrontierTheme.MAGIC_VIOLET, alpha);

            if (earlySynergy) {
                int synCol = apexSynergy
                        ? FrontierTheme.lerpRgb(FrontierTheme.BRASS_BRIGHT, FrontierTheme.SYNERGY_CYAN, (float) (0.5 + 0.5 * Math.sin(now / 360.0)))
                        : FrontierTheme.SYNERGY_CYAN;
                gg.fill(barX - 4, y + 7, barX - 2, y + 9, FrontierTheme.withAlpha(synCol, 0.95f * alpha));
                gg.fill(barX - 3, y + 6, barX - 2, y + 10, FrontierTheme.withAlpha(0xFFFFFF, (apexSynergy ? 0.95f : 0.70f) * alpha));
            }
        }
    }

    public static void drawMasteryPips(GuiGraphics gg, int x, int y, int level, int activeRgb, float alpha) {
        for (int i = 0; i < 4; i++) {
            int px = x + i * 5;
            boolean filled = i < level;
            int col = filled
                    ? FrontierTheme.withAlpha(activeRgb, 0.96f * alpha)
                    : FrontierTheme.withAlpha(0x3A4254, 0.55f * alpha);
            gg.fill(px, y, px + 3, y + 3, col);
            if (filled) {
                gg.fill(px, y, px + 2, y + 1, FrontierTheme.withAlpha(0xFFFFFF, 0.45f * alpha));
            }
        }
    }

    // ------------------------------------------------------------------------
    // 4. Live Terraria Coin HUD Counter (Auto-Hide on Change or Persistent)
    // ------------------------------------------------------------------------
    private static void renderCoinHud(ForgeGui gui, GuiGraphics gg, float partialTick, int screenW, int screenH) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.options.renderDebug || mc.player == null || isNonChatScreenOpen(mc)) return;

        long now = Util.getMillis();
        float alpha = computeCoinHudAlpha(now);
        if (alpha <= 0.02f) return;

        int[] crest = computeTierCrestBounds(mc.font, screenW, screenH);
        SynotaConfig.CrestPosition pos = SynotaConfig.CLIENT.tierCrestPosition.get();
        boolean crestEnabled = SynotaConfig.CLIENT.enableTierCrestHud.get();

        int y;
        if (pos == SynotaConfig.CrestPosition.BOTTOM_LEFT || pos == SynotaConfig.CrestPosition.BOTTOM_RIGHT) {
            y = crestEnabled ? (crest[1] - COIN_PILL_HEIGHT - 3) : (screenH - COIN_PILL_HEIGHT - 8);
        } else {
            y = crestEnabled ? (crest[1] + CREST_HEIGHT + 3) : 8;
        }

        int pillW = measureCoinPillWidth(mc.font, ClientProgressState.getCarriedCopper());
        int x;
        if (pos == SynotaConfig.CrestPosition.TOP_RIGHT || pos == SynotaConfig.CrestPosition.BOTTOM_RIGHT) {
            x = screenW - pillW - 8 + SynotaConfig.CLIENT.tierCrestXOffset.get();
        } else {
            x = 8 + SynotaConfig.CLIENT.tierCrestXOffset.get() - Math.round((1.0f - alpha) * 10.0f);
        }

        drawCoinBalancePill(gg, mc.font, x, y, alpha, true, now);
    }

    public static float computeCoinHudAlpha(long nowMs) {
        SynotaConfig.CoinHudMode mode = SynotaConfig.CLIENT.coinHudMode.get();
        if (mode == SynotaConfig.CoinHudMode.OFF) return 0.0f;
        if (mode == SynotaConfig.CoinHudMode.ALWAYS) return 1.0f;

        long lastChange = ClientProgressState.getLastCoinChangeMs();
        if (lastChange <= 0L) return 0.0f;
        float elapsed = (nowMs - lastChange) / 1000.0f;
        if (elapsed < 0.0f || elapsed > 5.5f) return 0.0f;
        float in = FrontierTheme.easeOutCubic(elapsed / 0.35f);
        float out = 1.0f - FrontierTheme.easeInCubic((elapsed - 4.7f) / 0.8f);
        return FrontierTheme.clamp01(Math.min(in, out));
    }

    private static void ensureCoinIcons() {
        if (coinIconsResolved) return;
        coinIconsResolved = true;
        cachedCopperIcon = resolveIcon(TerrariaCoinHelper.COPPER_RL);
        cachedSilverIcon = resolveIcon(TerrariaCoinHelper.SILVER_RL);
        cachedGoldIcon = resolveIcon(TerrariaCoinHelper.GOLD_RL);
        cachedPlatinumIcon = resolveIcon(TerrariaCoinHelper.PLATINUM_RL);
    }

    private static ItemStack resolveIcon(ResourceLocation rl) {
        Item item = ForgeRegistries.ITEMS.getValue(rl);
        return item != null ? new ItemStack(item) : ItemStack.EMPTY;
    }

    public static int measureCoinPillWidth(Font font, long totalCopper) {
        ensureCoinIcons();
        long platinum = totalCopper / TerrariaCoinHelper.PLATINUM_VALUE;
        long rem = totalCopper % TerrariaCoinHelper.PLATINUM_VALUE;
        long gold = rem / TerrariaCoinHelper.GOLD_VALUE;
        rem %= TerrariaCoinHelper.GOLD_VALUE;
        long silver = rem / TerrariaCoinHelper.SILVER_VALUE;
        long copper = rem % TerrariaCoinHelper.SILVER_VALUE;

        int w = 10;
        int segments = 0;
        if (platinum > 0L) { w += segmentWidth(font, String.valueOf(platinum), "p", !cachedPlatinumIcon.isEmpty()); segments++; }
        if (gold > 0L)     { w += segmentWidth(font, String.valueOf(gold), "g", !cachedGoldIcon.isEmpty()); segments++; }
        if (silver > 0L)   { w += segmentWidth(font, String.valueOf(silver), "s", !cachedSilverIcon.isEmpty()); segments++; }
        if (copper > 0L || segments == 0) { w += segmentWidth(font, String.valueOf(copper), "c", !cachedCopperIcon.isEmpty()); segments++; }
        if (segments > 1) {
            w += (segments - 1) * 5;
        }
        return Math.max(38, w);
    }

    private static int segmentWidth(Font font, String numberText, String fallbackSuffix, boolean hasIcon) {
        String shown = hasIcon ? numberText : (numberText + fallbackSuffix);
        return (hasIcon ? 11 : 0) + Math.round(font.width(shown) * 0.80f);
    }

    /**
     * Renders the compact live Terraria coin counter pill using the actual 1:1 coin sprites.
     * Returns the rendered pill width in pixels.
     */
    public static int drawCoinBalancePill(GuiGraphics gg, Font font, int x, int y, float alpha, boolean showDelta, long nowMs) {
        ensureCoinIcons();
        long totalCopper = ClientProgressState.getCarriedCopper();
        int pillW = measureCoinPillWidth(font, totalCopper);

        FrontierTheme.drawFrontierPanel(gg, x, y, pillW, COIN_PILL_HEIGHT, 0.88f * alpha, FrontierTheme.BRASS_MID, FrontierTheme.BRASS_BRIGHT, (nowMs % 6500L) / 6500.0f, false);

        long platinum = totalCopper / TerrariaCoinHelper.PLATINUM_VALUE;
        long rem = totalCopper % TerrariaCoinHelper.PLATINUM_VALUE;
        long gold = rem / TerrariaCoinHelper.GOLD_VALUE;
        rem %= TerrariaCoinHelper.GOLD_VALUE;
        long silver = rem / TerrariaCoinHelper.SILVER_VALUE;
        long copper = rem % TerrariaCoinHelper.SILVER_VALUE;

        int cx = x + 5;
        int drawn = 0;
        if (platinum > 0L) {
            cx = drawCoinSegment(gg, font, cx, y, cachedPlatinumIcon, String.valueOf(platinum), "p", 0xE2E8FF, alpha);
            drawn++;
        }
        if (gold > 0L) {
            if (drawn > 0) cx += 5;
            cx = drawCoinSegment(gg, font, cx, y, cachedGoldIcon, String.valueOf(gold), "g", 0xFFE47A, alpha);
            drawn++;
        }
        if (silver > 0L) {
            if (drawn > 0) cx += 5;
            cx = drawCoinSegment(gg, font, cx, y, cachedSilverIcon, String.valueOf(silver), "s", 0xD6DEE8, alpha);
            drawn++;
        }
        if (copper > 0L || drawn == 0) {
            if (drawn > 0) cx += 5;
            int col = (totalCopper == 0L) ? FrontierTheme.TEXT_MUTED : 0xEB9C6E;
            drawCoinSegment(gg, font, cx, y, cachedCopperIcon, String.valueOf(copper), "c", col, alpha);
        }

        // Animated +/- delta float badge beside pill right after picking up / spending coins (with inline coin sprites!)
        if (showDelta && ClientProgressState.getLastCoinDeltaCopper() != 0L) {
            float deltaSec = (nowMs - ClientProgressState.getLastCoinChangeMs()) / 1000.0f;
            if (deltaSec >= 0.0f && deltaSec < 3.2f) {
                float dAlpha = alpha * (1.0f - FrontierTheme.easeInCubic((deltaSec - 2.3f) / 0.9f));
                long delta = ClientProgressState.getLastCoinDeltaCopper();
                String deltaStr = (delta > 0L ? "+" : "-") + TerrariaCoinHelper.formatTerrariaCoins(Math.abs(delta));
                int dCol = delta > 0L ? 0x82EBAA : 0xF57A7A;
                List<InlineToken> deltaTokens = parseInlineCoinTokens(deltaStr, dCol);
                drawInlineCoinLine(gg, font, deltaTokens, x + pillW + 5, Math.round(y + 4.5f - Math.min(2.0f, deltaSec * 1.2f)), 0.80f, dAlpha, true);
            }
        }
        return pillW;
    }

    private static int drawCoinSegment(GuiGraphics gg, Font font, int x, int y, ItemStack icon, String numberText, String fallbackSuffix, int textRgb, float alpha) {
        int cur = x;
        boolean hasIcon = !icon.isEmpty();
        if (hasIcon) {
            if (alpha >= 0.28f) {
                gg.pose().pushPose();
                gg.pose().translate(cur - 1.0f, y + 2.5f, 0.0f);
                gg.pose().scale(0.68f, 0.68f, 1.0f);
                gg.renderFakeItem(icon, 0, 0);
                gg.pose().popPose();
            }
            cur += 11;
        }
        String shown = hasIcon ? numberText : (numberText + fallbackSuffix);
        gg.pose().pushPose();
        gg.pose().translate(cur, y + 5.0f, 0.0f);
        gg.pose().scale(0.80f, 0.80f, 1.0f);
        gg.drawString(font, shown, 0, 0, FrontierTheme.withAlpha(textRgb, alpha * 0.96f), true);
        gg.pose().popPose();
        return cur + Math.round(font.width(shown) * 0.80f);
    }

    // ------------------------------------------------------------------------
    // 5. Proactive Held Locked-Item HUD Pill (Cleanly Above Held-Item Name & Actionbar)
    // ------------------------------------------------------------------------
    private static void renderLockedItemPill(ForgeGui gui, GuiGraphics gg, float partialTick, int screenW, int screenH) {
        if (!SynotaConfig.CLIENT.enableLockedItemHud.get()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.player.isCreative() || mc.player.isSpectator() || isNonChatScreenOpen(mc)) {
            lockedPillAlpha = 0.0f;
            return;
        }

        int partyTier = ClientProgressState.getPartyTier();
        ItemStack main = mc.player.getMainHandItem();
        int reqTier = LockedContentHandler.getRequiredTierForItem(main);
        if (reqTier <= partyTier) {
            ItemStack off = mc.player.getOffhandItem();
            int offReq = LockedContentHandler.getRequiredTierForItem(off);
            if (offReq > partyTier) {
                reqTier = offReq;
            } else {
                reqTier = 0;
            }
        }

        if (reqTier > partyTier) {
            lastLockedPillTier = reqTier;
            lockedPillAlpha = Math.min(1.0f, lockedPillAlpha + 0.14f);
        } else {
            lockedPillAlpha = Math.max(0.0f, lockedPillAlpha - 0.12f);
        }
        if (lockedPillAlpha <= 0.02f || lastLockedPillTier <= 0) return;

        long now = Util.getMillis();
        float pulseSec = (now - ClientProgressState.getLastLockPulseMs()) / 1000.0f;
        float pulse = (pulseSec >= 0.0f && pulseSec < 0.45f)
                ? (1.0f - FrontierTheme.easeOutCubic(pulseSec / 0.45f))
                : 0.0f;
        int shakeX = pulse > 0.01f ? Math.round((float) Math.sin(pulseSec * 46.0f) * pulse * 3.0f) : 0;

        Font font = mc.font;
        FrontierTier tier = FrontierTier.byLevel(lastLockedPillTier);
        String label = "✖ Locked · Tier " + tier.roman + " (" + tier.unlockRequirementHint() + ")";

        float scale = 0.80f;
        int textW = Math.round(font.width(label) * scale);
        int w = textW + 16;
        int h = 15;
        int x = (screenW - w) / 2 + shakeX;

        // Dynamically clear BOTH vanilla/AStages held-item tooltip ("Unfamiliar Item") and the actionbar line
        // across all GUI scales (2, 3, 4) and variable heart/armor/oxygen bar heights.
        int hudStackHeight = Math.max(gui.leftHeight, gui.rightHeight);
        int anchorBottom = Math.min(screenH - hudStackHeight - 16, screenH - 74);
        int y = Math.max(40, anchorBottom - h);

        int primary = FrontierTheme.lerpRgb(FrontierTheme.DANGER_RED, 0xFF7B7B, pulse * 0.65f);
        int accent = FrontierTheme.lerpRgb(FrontierTheme.DANGER_AMBER, 0xFFFFFF, pulse * 0.55f);
        FrontierTheme.drawFrontierPanel(gg, x, y, w, h, lockedPillAlpha * 0.90f, primary, accent, (now % 4500L) / 4500.0f, true);

        gg.pose().pushPose();
        gg.pose().translate(x + 8, y + 4.5f, 0.0f);
        gg.pose().scale(scale, scale, 1.0f);
        gg.drawString(font, label, 0, 0, FrontierTheme.withAlpha(accent, lockedPillAlpha), true);
        gg.pose().popPose();
    }

    // ------------------------------------------------------------------------
    // 6. Animated Slide-In Frontier Guild Toast Cards (Inline Coin Sprites & Spring-Gliding)
    // ------------------------------------------------------------------------
    private static void renderToasts(ForgeGui gui, GuiGraphics gg, float partialTick, int screenW, int screenH) {
        if (!SynotaConfig.CLIENT.enableToasts.get()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;

        long now = Util.getMillis();
        List<ClientProgressState.ActiveToast> toasts = ClientProgressState.snapshotToasts(now);
        if (toasts.isEmpty()) return;

        Font font = mc.font;
        boolean crestTopLeft = SynotaConfig.CLIENT.enableTierCrestHud.get()
                && SynotaConfig.CLIENT.tierCrestPosition.get() == SynotaConfig.CrestPosition.TOP_LEFT;
        boolean coinTopLeftVisible = SynotaConfig.CLIENT.tierCrestPosition.get() == SynotaConfig.CrestPosition.TOP_LEFT
                && computeCoinHudAlpha(now) > 0.05f;

        int startY = crestTopLeft ? (40 + Math.max(0, SynotaConfig.CLIENT.tierCrestYOffset.get())) : 10;
        if (coinTopLeftVisible) {
            startY += COIN_PILL_HEIGHT + 4;
        }

        int targetY = startY;
        for (ClientProgressState.ActiveToast toast : toasts) {
            float elapsed = (now - toast.startMs()) / 1000.0f;
            float total = toast.durationMs() / 1000.0f;
            float slideIn = FrontierTheme.easeOutCubic(elapsed / 0.42f);
            float slideOut = 1.0f - FrontierTheme.easeInCubic((elapsed - (total - 0.50f)) / 0.50f);
            float vis = FrontierTheme.clamp01(Math.min(slideIn, slideOut));
            if (vis <= 0.01f) continue;

            int primaryRgb;
            int accentRgb;
            String iconGlyph;
            switch (toast.kind()) {
                case UNLOCK -> {
                    primaryRgb = 0x5AD68A;
                    accentRgb = 0xC6FFE0;
                    iconGlyph = "★";
                }
                case LOCKED -> {
                    primaryRgb = FrontierTheme.DANGER_RED;
                    accentRgb = FrontierTheme.DANGER_AMBER;
                    iconGlyph = "✖";
                }
                case DEATH_STAKES -> {
                    primaryRgb = 0xD94848;
                    accentRgb = 0xFFD27D;
                    iconGlyph = "☠";
                }
                default -> {
                    primaryRgb = FrontierTheme.BRASS_MID;
                    accentRgb = FrontierTheme.BRASS_BRIGHT;
                    iconGlyph = "◆";
                }
            }

            float pulseSec = (now - toast.lastPulseMs()) / 1000.0f;
            float arriveFlash = (pulseSec >= 0.0f && pulseSec < 0.45f) ? (1.0f - pulseSec / 0.45f) : 0.0f;
            int flashAccent = FrontierTheme.lerpRgb(accentRgb, 0xFFFFFF, arriveFlash * 0.55f);

            int maxPanelW = Math.min(284, screenW / 2 - 12);
            int titleW = font.width(iconGlyph + " " + toast.title());

            boolean useInlineCoins = toast.kind() == ShowToastPacket.Kind.DEATH_STAKES
                    && !toast.subtitle().isEmpty()
                    && INLINE_COIN_TOKEN.matcher(toast.subtitle()).find();

            int w;
            int h;
            List<FormattedCharSequence> plainSubLines = List.of();
            List<List<InlineToken>> coinSubLines = List.of();

            if (useInlineCoins) {
                ensureCoinIcons();
                List<InlineToken> tokens = parseInlineCoinTokens(toast.subtitle(), FrontierTheme.TEXT_LIGHT);
                coinSubLines = wrapInlineCoinTokens(font, tokens, maxPanelW - 18, 0.82f);
                int maxSubW = 0;
                for (List<InlineToken> line : coinSubLines) {
                    maxSubW = Math.max(maxSubW, measureInlineCoinLine(font, line, 0.82f));
                }
                w = Math.max(154, Math.min(maxPanelW, Math.max(titleW, maxSubW) + 20));
                h = 20 + coinSubLines.size() * 10 + 4;
            } else {
                int wrapBudgetUnscaled = Math.max(120, Math.round((maxPanelW - 18) / 0.82f));
                plainSubLines = toast.subtitle().isEmpty()
                        ? List.of()
                        : font.split(Component.literal(toast.subtitle()), wrapBudgetUnscaled);

                int maxSubLineW = 0;
                for (FormattedCharSequence line : plainSubLines) {
                    maxSubLineW = Math.max(maxSubLineW, Math.round(font.width(line) * 0.82f));
                }
                w = Math.max(148, Math.min(maxPanelW, Math.max(titleW, maxSubLineW) + 20));
                h = plainSubLines.isEmpty() ? 22 : (20 + plainSubLines.size() * 9 + 4);
            }

            int drawY = Math.round(toast.stepY(targetY));
            int x = 8 - Math.round((1.0f - vis) * (w + 18));

            FrontierTheme.drawFrontierPanel(gg, x, drawY, w, h, vis * 0.94f, primaryRgb, flashAccent, elapsed * 0.24f, true);

            gg.drawString(font, iconGlyph + " " + toast.title(), x + 8, drawY + 5, FrontierTheme.withAlpha(flashAccent, vis), true);

            if (useInlineCoins) {
                int lineY = drawY + 17;
                for (List<InlineToken> line : coinSubLines) {
                    drawInlineCoinLine(gg, font, line, x + 8, lineY, 0.82f, vis * 0.96f, false);
                    lineY += 10;
                }
            } else if (!plainSubLines.isEmpty()) {
                int lineY = drawY + 17;
                for (FormattedCharSequence line : plainSubLines) {
                    gg.pose().pushPose();
                    gg.pose().translate(x + 8, lineY, 0.0f);
                    gg.pose().scale(0.82f, 0.82f, 1.0f);
                    gg.drawString(font, line, 0, 0, FrontierTheme.withAlpha(FrontierTheme.TEXT_LIGHT, vis * 0.92f), false);
                    gg.pose().popPose();
                    lineY += 9;
                }
            }

            float remaining = FrontierTheme.clamp01(1.0f - (elapsed / total));
            int barW = Math.round((w - 4) * remaining);
            if (barW > 0) {
                gg.fill(x + 2, drawY + h - 2, x + 2 + barW, drawY + h - 1, FrontierTheme.withAlpha(flashAccent, vis * 0.86f));
            }

            targetY += h + 5;
        }
    }

    // ------------------------------------------------------------------------
    // Inline Miniature Terraria Coin Text Parser & Renderer (Death Stakes / Risk Readouts)
    // ------------------------------------------------------------------------
    public static List<InlineToken> parseInlineCoinTokens(String text, int defaultTextRgb) {
        ensureCoinIcons();
        List<InlineToken> tokens = new ArrayList<>();
        if (text == null || text.isEmpty()) return tokens;

        String[] words = text.split("\\s+");
        for (int i = 0; i < words.length; i++) {
            String word = words[i];
            if (word.isEmpty()) continue;
            boolean leadSpace = i > 0;
            Matcher m = INLINE_COIN_TOKEN.matcher(word);
            if (!m.find()) {
                tokens.add(new InlineToken(word, null, "", defaultTextRgb, leadSpace));
                continue;
            }
            int cursor = 0;
            boolean firstPart = true;
            do {
                if (m.start() > cursor) {
                    tokens.add(new InlineToken(word.substring(cursor, m.start()), null, "", defaultTextRgb, firstPart && leadSpace));
                    firstPart = false;
                }
                String num = m.group(1);
                String unit = m.group(2).toLowerCase(Locale.ROOT);
                ItemStack icon = coinIconForUnit(unit);
                int rgb = coinColorForUnit(unit);
                tokens.add(new InlineToken(num, icon, unit, rgb, firstPart && leadSpace));
                firstPart = false;
                cursor = m.end();
            } while (m.find());

            if (cursor < word.length()) {
                tokens.add(new InlineToken(word.substring(cursor), null, "", defaultTextRgb, false));
            }
        }
        return tokens;
    }

    public static List<List<InlineToken>> wrapInlineCoinTokens(Font font, List<InlineToken> tokens, int maxWidthPx, float scale) {
        List<List<InlineToken>> lines = new ArrayList<>();
        List<InlineToken> current = new ArrayList<>();
        int curWidth = 0;

        for (InlineToken tok : tokens) {
            boolean spaceBefore = !current.isEmpty() && tok.leadingSpace();
            int tokW = measureInlineToken(font, tok, scale, spaceBefore);
            if (!current.isEmpty() && curWidth + tokW > maxWidthPx) {
                lines.add(current);
                current = new ArrayList<>();
                curWidth = 0;
                spaceBefore = false;
                tokW = measureInlineToken(font, tok, scale, false);
            }
            current.add(spaceBefore ? tok : new InlineToken(tok.text(), tok.coinIcon(), tok.fallbackSuffix(), tok.rgb(), false));
            curWidth += tokW;
        }
        if (!current.isEmpty()) {
            lines.add(current);
        }
        return lines;
    }

    public static int measureInlineCoinLine(Font font, List<InlineToken> line, float scale) {
        int total = 0;
        for (int i = 0; i < line.size(); i++) {
            InlineToken tok = line.get(i);
            total += measureInlineToken(font, tok, scale, i > 0 && tok.leadingSpace());
        }
        return total;
    }

    private static int measureInlineToken(Font font, InlineToken tok, float scale, boolean includeLeadingSpace) {
        int spaceW = includeLeadingSpace ? Math.max(2, Math.round(font.width(" ") * scale)) : 0;
        if (!tok.isCoin()) {
            return spaceW + Math.round(font.width(tok.text()) * scale);
        }
        boolean hasIcon = !tok.coinIcon().isEmpty();
        if (!hasIcon) {
            return spaceW + Math.round(font.width(tok.text() + tok.fallbackSuffix()) * scale);
        }
        int iconW = Math.max(8, Math.round(16 * (scale * 0.72f)));
        return spaceW + Math.round(font.width(tok.text()) * scale) + 1 + iconW;
    }

    public static int drawInlineCoinLine(
            GuiGraphics gg,
            Font font,
            List<InlineToken> line,
            int x,
            int y,
            float scale,
            float alpha,
            boolean dropShadow
    ) {
        int cx = x;
        int spaceW = Math.max(2, Math.round(font.width(" ") * scale));
        float iconScale = scale * 0.72f;
        int iconAdvance = Math.max(8, Math.round(16 * iconScale));

        for (int i = 0; i < line.size(); i++) {
            InlineToken tok = line.get(i);
            if (i > 0 && tok.leadingSpace()) {
                cx += spaceW;
            }
            if (!tok.isCoin()) {
                gg.pose().pushPose();
                gg.pose().translate(cx, y, 0.0f);
                gg.pose().scale(scale, scale, 1.0f);
                gg.drawString(font, tok.text(), 0, 0, FrontierTheme.withAlpha(tok.rgb(), alpha), dropShadow);
                gg.pose().popPose();
                cx += Math.round(font.width(tok.text()) * scale);
            } else {
                boolean hasIcon = !tok.coinIcon().isEmpty();
                String numShown = hasIcon ? tok.text() : (tok.text() + tok.fallbackSuffix());
                gg.pose().pushPose();
                gg.pose().translate(cx, y, 0.0f);
                gg.pose().scale(scale, scale, 1.0f);
                gg.drawString(font, numShown, 0, 0, FrontierTheme.withAlpha(tok.rgb(), alpha), dropShadow);
                gg.pose().popPose();
                cx += Math.round(font.width(numShown) * scale);

                if (hasIcon) {
                    cx += 1;
                    if (alpha >= 0.25f) {
                        gg.pose().pushPose();
                        gg.pose().translate(cx - 1.0f, y - 1.5f, 0.0f);
                        gg.pose().scale(iconScale, iconScale, 1.0f);
                        gg.renderFakeItem(tok.coinIcon(), 0, 0);
                        gg.pose().popPose();
                    }
                    cx += iconAdvance;
                }
            }
        }
        return cx - x;
    }

    private static ItemStack coinIconForUnit(String unit) {
        return switch (unit) {
            case "p" -> cachedPlatinumIcon;
            case "g" -> cachedGoldIcon;
            case "s" -> cachedSilverIcon;
            default -> cachedCopperIcon;
        };
    }

    private static int coinColorForUnit(String unit) {
        return switch (unit) {
            case "p" -> 0xE2E8FF;
            case "g" -> 0xFFE47A;
            case "s" -> 0xD6DEE8;
            default -> 0xEB9C6E;
        };
    }

    // ------------------------------------------------------------------------
    // 7. Roguelike Combat Mastery HUD: Active Ability Slots [Z]/[C] & Pending Draft Pill
    // ------------------------------------------------------------------------
    private static void renderRoguelikeSkillsHud(ForgeGui gui, GuiGraphics gg, float partialTick, int screenW, int screenH) {
        if (!SynotaConfig.CLIENT.enableSkillHudOverlays.get()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.options.renderDebug || mc.player == null || isNonChatScreenOpen(mc)) return;

        PlayerSkillData data = ClientSkillState.getData();
        long now = Util.getMillis();
        Font font = mc.font;

        // A. Active Ability Cooldown Slots right beside the hotbar (symmetrical to offhand slot)
        SkillPerk slot0 = SkillRegistry.get(data.getEquippedActive(0));
        SkillPerk slot1 = SkillRegistry.get(data.getEquippedActive(1));
        boolean hasAnyActive = slot0 != null || slot1 != null;

        int baseX = screenW / 2 + 98;
        int slotY = screenH - 27;
        int tileSize = 24;

        if (hasAnyActive) {
            for (int s = 0; s < PlayerSkillData.ACTIVE_SLOTS; s++) {
                SkillPerk perk = (s == 0) ? slot0 : slot1;
                if (perk == null) continue;
                int sx = baseX + s * (tileSize + 4);
                int remTicks = ClientSkillState.getCooldownRemainingTicks(s);
                int totTicks = ClientSkillState.getCooldownTotalTicks(s);
                boolean ready = remTicks <= 0;

                int primary = ready ? perk.category.primaryRgb : 0x3E4658;
                int accent = ready ? perk.category.accentRgb : 0x8A94A8;
                float shimmer = ready ? ((now % 4200L) / 4200.0f + s * 0.4f) : 0.0f;

                FrontierTheme.drawFrontierPanel(gg, sx, slotY, tileSize, tileSize, 0.92f, primary, accent, shimmer, false);

                ItemStack icon = resolveIcon(ResourceLocation.tryParse(perk.iconItemId));
                if (!icon.isEmpty()) {
                    gg.renderFakeItem(icon, sx + 4, slotY + 4);
                }

                // Cooldown vertical curtain + crisp remaining seconds readout
                if (!ready) {
                    float frac = FrontierTheme.clamp01(remTicks / (float) Math.max(1, totTicks));
                    int overlayH = Math.max(2, Math.round((tileSize - 2) * frac));
                    gg.fill(sx + 1, slotY + tileSize - 1 - overlayH, sx + tileSize - 1, slotY + tileSize - 1,
                            FrontierTheme.withAlpha(0x07090E, 0.72f));
                    String secStr = remTicks >= 200
                            ? String.valueOf((int) Math.ceil(remTicks / 20.0))
                            : String.format("%.1f", remTicks / 20.0f);
                    gg.pose().pushPose();
                    gg.pose().translate(sx + tileSize / 2.0f, slotY + 8.5f, 200.0f);
                    gg.pose().scale(0.76f, 0.76f, 1.0f);
                    gg.drawCenteredString(font, secStr, 0, 0, FrontierTheme.withAlpha(0xFFFFFF, 0.98f));
                    gg.pose().popPose();
                }

                // Keybind badge in bottom-right corner
                String keyLbl = SkillKeyBindings.shortKeyLabel(s == 0 ? SkillKeyBindings.ACTIVE_SKILL_1 : SkillKeyBindings.ACTIVE_SKILL_2);
                gg.pose().pushPose();
                gg.pose().translate(sx + tileSize - 2, slotY + tileSize - 7, 210.0f);
                gg.pose().scale(0.68f, 0.68f, 1.0f);
                int kw = font.width(keyLbl);
                gg.drawString(font, keyLbl, -kw, 0, FrontierTheme.withAlpha(ready ? FrontierTheme.BRASS_BRIGHT : 0xAAB4C6, 0.98f), true);
                gg.pose().popPose();
            }
        }

        // B. Pending Roguelike Draft Pill (pulses cleanly beside/above hotbar right edge)
        if (data.hasPendingDrafts()) {
            PlayerSkillData.PendingDraft next = data.peekNextDraft();
            boolean mythic = next != null && next.mythic();
            int pendingCount = data.getPendingDrafts().size();
            String openKey = SkillKeyBindings.shortKeyLabel(SkillKeyBindings.OPEN_SKILLS);
            String label = (mythic ? "★ Mythic Draft" : "✦ " + pendingCount + " Draft" + (pendingCount > 1 ? "s" : ""))
                    + " [" + openKey + "]";

            float pulse = (float) (0.55 + 0.45 * Math.sin(now / 320.0));
            int prim = mythic ? SkillRarity.MYTHIC.primaryRgb : SkillRarity.LEGENDARY.primaryRgb;
            int acc = FrontierTheme.lerpRgb(mythic ? SkillRarity.MYTHIC.accentRgb : SkillRarity.LEGENDARY.accentRgb, 0xFFFFFF, pulse * 0.35f);

            float scale = 0.78f;
            int textW = Math.round(font.width(label) * scale);
            int pillW = textW + 12;
            int pillH = 14;
            int pillX = Math.min(screenW - pillW - 6, baseX);
            int pillY = hasAnyActive ? (slotY - pillH - 4) : (screenH - pillH - 8);

            FrontierTheme.drawFrontierPanel(gg, pillX, pillY, pillW, pillH, 0.94f, prim, acc, (now % 3000L) / 3000.0f, true);
            gg.pose().pushPose();
            gg.pose().translate(pillX + 6, pillY + 4.0f, 0.0f);
            gg.pose().scale(scale, scale, 1.0f);
            gg.drawString(font, label, 0, 0, FrontierTheme.withAlpha(acc, 1.0f), true);
            gg.pose().popPose();
        }
    }
}
