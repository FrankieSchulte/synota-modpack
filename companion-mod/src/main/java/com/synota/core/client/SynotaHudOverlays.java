package com.synota.core.client;

import com.synota.core.SynotaCore;
import com.synota.core.config.SynotaConfig;
import com.synota.core.economy.TerrariaCoinHelper;
import com.synota.core.network.ShowBannerPacket;
import com.synota.core.progression.FrontierTier;
import com.synota.core.progression.LockedContentHandler;
import com.synota.core.progression.ProgressionSyncHandler;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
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

import java.util.List;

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

    private SynotaHudOverlays() {}

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "synota_tier_crest", SynotaHudOverlays::renderTierCrest);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "synota_coin_hud", SynotaHudOverlays::renderCoinHud);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "synota_locked_item_pill", SynotaHudOverlays::renderLockedItemPill);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "synota_biome_banner", SynotaHudOverlays::renderBiomeBanner);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "synota_milestone_fanfare", SynotaHudOverlays::renderMilestoneFanfare);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "synota_toasts", SynotaHudOverlays::renderToasts);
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
        if (mc.options.hideGui || mc.options.renderDebug || mc.player == null) return;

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
        if (mc.options.hideGui || mc.options.renderDebug || mc.player == null) return;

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
        if (platinum > 0L) { w += segmentWidth(font, platinum + "p", !cachedPlatinumIcon.isEmpty()); segments++; }
        if (gold > 0L)     { w += segmentWidth(font, gold + "g", !cachedGoldIcon.isEmpty()); segments++; }
        if (silver > 0L)   { w += segmentWidth(font, silver + "s", !cachedSilverIcon.isEmpty()); segments++; }
        if (copper > 0L || segments == 0) { w += segmentWidth(font, copper + "c", !cachedCopperIcon.isEmpty()); segments++; }
        if (segments > 1) {
            w += (segments - 1) * 5;
        }
        return Math.max(46, w);
    }

    private static int segmentWidth(Font font, String text, boolean hasIcon) {
        return (hasIcon ? 11 : 0) + Math.round(font.width(text) * 0.80f);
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
            cx = drawCoinSegment(gg, font, cx, y, cachedPlatinumIcon, platinum + "p", 0xE2E8FF, alpha);
            drawn++;
        }
        if (gold > 0L) {
            if (drawn > 0) cx += 5;
            cx = drawCoinSegment(gg, font, cx, y, cachedGoldIcon, gold + "g", 0xFFE47A, alpha);
            drawn++;
        }
        if (silver > 0L) {
            if (drawn > 0) cx += 5;
            cx = drawCoinSegment(gg, font, cx, y, cachedSilverIcon, silver + "s", 0xD6DEE8, alpha);
            drawn++;
        }
        if (copper > 0L || drawn == 0) {
            if (drawn > 0) cx += 5;
            int col = (totalCopper == 0L) ? FrontierTheme.TEXT_MUTED : 0xEB9C6E;
            drawCoinSegment(gg, font, cx, y, cachedCopperIcon, copper + "c", col, alpha);
        }

        // Animated +/- delta float badge beside pill right after picking up / spending coins
        if (showDelta && ClientProgressState.getLastCoinDeltaCopper() != 0L) {
            float deltaSec = (nowMs - ClientProgressState.getLastCoinChangeMs()) / 1000.0f;
            if (deltaSec >= 0.0f && deltaSec < 3.2f) {
                float dAlpha = alpha * (1.0f - FrontierTheme.easeInCubic((deltaSec - 2.3f) / 0.9f));
                long delta = ClientProgressState.getLastCoinDeltaCopper();
                String deltaStr = (delta > 0L ? "+" : "-") + TerrariaCoinHelper.formatTerrariaCoins(Math.abs(delta));
                int dCol = delta > 0L ? 0x82EBAA : 0xF57A7A;
                gg.pose().pushPose();
                gg.pose().translate(x + pillW + 5, y + 4.5f - Math.min(2.0f, deltaSec * 1.2f), 0.0f);
                gg.pose().scale(0.80f, 0.80f, 1.0f);
                gg.drawString(font, deltaStr, 0, 0, FrontierTheme.withAlpha(dCol, dAlpha), true);
                gg.pose().popPose();
            }
        }
        return pillW;
    }

    private static int drawCoinSegment(GuiGraphics gg, Font font, int x, int y, ItemStack icon, String text, int textRgb, float alpha) {
        int cur = x;
        if (!icon.isEmpty() && alpha >= 0.28f) {
            gg.pose().pushPose();
            gg.pose().translate(cur - 1.0f, y + 2.5f, 0.0f);
            gg.pose().scale(0.68f, 0.68f, 1.0f);
            gg.renderFakeItem(icon, 0, 0);
            gg.pose().popPose();
            cur += 11;
        }
        gg.pose().pushPose();
        gg.pose().translate(cur, y + 5.0f, 0.0f);
        gg.pose().scale(0.80f, 0.80f, 1.0f);
        gg.drawString(font, text, 0, 0, FrontierTheme.withAlpha(textRgb, alpha * 0.96f), true);
        gg.pose().popPose();
        return cur + Math.round(font.width(text) * 0.80f);
    }

    // ------------------------------------------------------------------------
    // 5. Proactive Held Locked-Item HUD Pill (Above Hotbar)
    // ------------------------------------------------------------------------
    private static void renderLockedItemPill(ForgeGui gui, GuiGraphics gg, float partialTick, int screenW, int screenH) {
        if (!SynotaConfig.CLIENT.enableLockedItemHud.get()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.player.isCreative() || mc.player.isSpectator()) {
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
        int y = screenH - 59;

        int primary = FrontierTheme.lerpRgb(FrontierTheme.DANGER_RED, 0xFF7B7B, pulse * 0.65f);
        int accent = FrontierTheme.lerpRgb(FrontierTheme.DANGER_AMBER, 0xFFFFFF, pulse * 0.55f);
        FrontierTheme.drawFrontierPanel(gg, x, y, w, h, lockedPillAlpha * 0.90f, primary, accent, (now % 4000L) / 4000.0f, true);

        gg.pose().pushPose();
        gg.pose().translate(x + 8, y + 4.5f, 0.0f);
        gg.pose().scale(scale, scale, 1.0f);
        gg.drawString(font, label, 0, 0, FrontierTheme.withAlpha(accent, lockedPillAlpha), true);
        gg.pose().popPose();
    }

    // ------------------------------------------------------------------------
    // 6. Animated Slide-In Frontier Guild Toast Cards (Wrapped & Spring-Gliding)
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

            int maxPanelW = Math.min(276, screenW / 2 - 12);
            int titleW = font.width(iconGlyph + " " + toast.title());
            int wrapBudgetUnscaled = Math.max(120, Math.round((maxPanelW - 18) / 0.82f));
            List<FormattedCharSequence> subLines = toast.subtitle().isEmpty()
                    ? List.of()
                    : font.split(Component.literal(toast.subtitle()), wrapBudgetUnscaled);

            int maxSubLineW = 0;
            for (FormattedCharSequence line : subLines) {
                maxSubLineW = Math.max(maxSubLineW, Math.round(font.width(line) * 0.82f));
            }

            int w = Math.max(148, Math.min(maxPanelW, Math.max(titleW, maxSubLineW) + 20));
            int h = subLines.isEmpty() ? 22 : (20 + subLines.size() * 9 + 4);

            int drawY = Math.round(toast.stepY(targetY));
            int x = 8 - Math.round((1.0f - vis) * (w + 18));

            FrontierTheme.drawFrontierPanel(gg, x, drawY, w, h, vis * 0.94f, primaryRgb, flashAccent, elapsed * 0.42f, true);

            gg.drawString(font, iconGlyph + " " + toast.title(), x + 8, drawY + 5, FrontierTheme.withAlpha(flashAccent, vis), true);

            if (!subLines.isEmpty()) {
                int lineY = drawY + 17;
                for (FormattedCharSequence line : subLines) {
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
}
