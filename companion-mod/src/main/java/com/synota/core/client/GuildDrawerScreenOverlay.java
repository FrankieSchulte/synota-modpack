package com.synota.core.client;

import com.synota.core.SynotaCore;
import com.synota.core.config.SynotaConfig;
import com.synota.core.economy.TerrariaCoinHelper;
import com.synota.core.progression.BiomeTierResolver;
import com.synota.core.progression.FrontierTier;
import com.synota.core.progression.ProgressionSyncHandler;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Expandable Frontier Guild Summary Drawer & Inventory Coin Peek (zero extra keybinds!):
 * - On PauseScreen: shows the Frontier Tier Crest, live Terraria Coin balance, and expanded Guild Summary Card
 *   neatly in the top-left corner (clear of centered pause buttons).
 * - On Inventory / Container / Market / ATM screens: shows the Tier Crest & live Terraria Coin Pill in the top-left,
 *   and smoothly expands the Frontier Guild Summary Drawer when the cursor hovers over the top-left badge.
 */
@Mod.EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
public final class GuildDrawerScreenOverlay {
    private static final String[] TECH_BRANCH_NAMES = {
            "Unchosen",
            "Foundry & Flux",
            "Thermal Automation",
            "Conduits & Storage",
            "Mekanism & Autocrafting"
    };

    private static final String[] MAGIC_BRANCH_NAMES = {
            "Unchosen",
            "Apprentice Arcana",
            "Source & Mana",
            "Spirits & Soul Alchemy",
            "Gaia & Hephaestus"
    };

    private static float drawerOpenProgress = 0.0f;

    private GuildDrawerScreenOverlay() {}

    @SubscribeEvent
    public static void onScreenRenderPost(ScreenEvent.Render.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        Screen screen = event.getScreen();
        boolean isPause = screen instanceof PauseScreen;
        boolean isContainer = screen instanceof AbstractContainerScreen<?>;
        if (!isPause && !isContainer) {
            drawerOpenProgress = 0.0f;
            return;
        }

        boolean showCoins = SynotaConfig.CLIENT.coinHudMode.get() != SynotaConfig.CoinHudMode.OFF;
        boolean allowDrawer = SynotaConfig.CLIENT.enableGuildSummaryDrawer.get();
        if (!showCoins && !allowDrawer) return;

        GuiGraphics gg = event.getGuiGraphics();
        Font font = mc.font;
        long now = Util.getMillis();

        int x = 8;
        int y = 8;
        int[] crestBounds = SynotaHudOverlays.computeTierCrestBounds(font, screen.width, screen.height);
        int crestW = crestBounds[2];

        // 1. Render compact Tier Crest in top-left of Pause/Container screens when drawer or crest is enabled
        if (allowDrawer || SynotaConfig.CLIENT.enableTierCrestHud.get()) {
            SynotaHudOverlays.drawTierCrestAt(gg, font, x, y, crestW, now, 0.96f);
        }

        int coinY = y + SynotaHudOverlays.CREST_HEIGHT + 3;
        int coinW = 0;
        if (showCoins) {
            coinW = SynotaHudOverlays.drawCoinBalancePill(gg, font, x, coinY, 0.96f, false, now);
        }

        if (!allowDrawer) {
            drawerOpenProgress = 0.0f;
            return;
        }

        int drawerY = showCoins ? (coinY + SynotaHudOverlays.COIN_PILL_HEIGHT + 4) : (y + SynotaHudOverlays.CREST_HEIGHT + 4);
        int drawerW = Math.max(178, crestW);
        int drawerH = computeDrawerHeight();

        int mx = event.getMouseX();
        int my = event.getMouseY();
        boolean hoveringHeader = mx >= x - 2 && mx <= x + Math.max(crestW, coinW) + 4
                && my >= y - 2 && my <= drawerY + 4;
        boolean hoveringDrawer = drawerOpenProgress > 0.15f
                && mx >= x - 2 && mx <= x + drawerW + 4
                && my >= drawerY - 4 && my <= drawerY + drawerH + 4;

        boolean wantOpen = isPause || hoveringHeader || hoveringDrawer;
        if (wantOpen) {
            drawerOpenProgress = Math.min(1.0f, drawerOpenProgress + (isPause ? 0.25f : 0.16f));
        } else {
            drawerOpenProgress = Math.max(0.0f, drawerOpenProgress - 0.14f);
        }

        if (drawerOpenProgress <= 0.03f) {
            // Subtle muted hover cue on inventory screens so players naturally discover the drawer
            if (isContainer) {
                gg.pose().pushPose();
                gg.pose().translate(x + 4, drawerY + 1, 0.0f);
                gg.pose().scale(0.68f, 0.68f, 1.0f);
                gg.drawString(font, "Hover crest for Guild Ledger", 0, 0, FrontierTheme.withAlpha(FrontierTheme.TEXT_MUTED, 0.55f), false);
                gg.pose().popPose();
            }
            return;
        }

        float eased = FrontierTheme.easeOutCubic(drawerOpenProgress);
        drawGuildSummaryDrawer(gg, font, x, drawerY - Math.round((1.0f - eased) * 6.0f), drawerW, drawerH, eased, now);
    }

    private static int computeDrawerHeight() {
        boolean synergy = ProgressionSyncHandler.hasEarlySynergy(ClientProgressState.getTechTier(), ClientProgressState.getMagicTier());
        return synergy ? 96 : 85;
    }

    private static void drawGuildSummaryDrawer(GuiGraphics gg, Font font, int x, int y, int w, int h, float alpha, long now) {
        int party = ClientProgressState.getPartyTier();
        int tech = ClientProgressState.getTechTier();
        int magic = ClientProgressState.getMagicTier();
        FrontierTier curTier = FrontierTier.byLevel(party);
        boolean earlySynergy = ProgressionSyncHandler.hasEarlySynergy(tech, magic);
        boolean apexSynergy = ProgressionSyncHandler.hasApexSynergy(tech, magic);

        FrontierTheme.drawFrontierPanel(gg, x, y, w, h, 0.94f * alpha, curTier.primaryRgb, curTier.accentRgb, (now % 6500L) / 6500.0f, false);

        int padX = x + 8;
        int curY = y + 7;

        // Section 1: Next Gate
        String nextGateHeader = party >= 5 ? "Frontier Mastery" : ("Next Gate · Tier " + FrontierTier.byLevel(party + 1).roman);
        String nextGateText = party >= 5
                ? "Magitech Convergence Achieved!"
                : FrontierTier.byLevel(party + 1).unlockRequirementHint();
        drawSmallLine(gg, font, padX, curY, nextGateHeader, FrontierTheme.BRASS_BRIGHT, alpha, 0.76f, true);
        curY += 9;
        drawSmallLine(gg, font, padX, curY, trimToWidth(font, nextGateText, w - 16, 0.72f), FrontierTheme.TEXT_LIGHT, alpha * 0.94f, 0.72f, false);
        curY += 11;

        // Subtle divider hairline
        gg.fill(padX, curY - 2, x + w - 8, curY - 1, FrontierTheme.withAlpha(curTier.primaryRgb, alpha * 0.30f));
        curY += 2;

        // Section 2: Tech & Magic Mastery branches
        String techName = TECH_BRANCH_NAMES[Math.max(0, Math.min(4, tech))];
        String magicName = MAGIC_BRANCH_NAMES[Math.max(0, Math.min(4, magic))];
        drawSmallLine(gg, font, padX, curY, "Tech " + toRomanZero(tech) + " · " + techName, FrontierTheme.TECH_AMBER, alpha, 0.74f, false);
        SynotaHudOverlays.drawMasteryPips(gg, x + w - 27, curY + 1, tech, FrontierTheme.TECH_AMBER, alpha);
        curY += 10;

        drawSmallLine(gg, font, padX, curY, "Magic " + toRomanZero(magic) + " · " + magicName, FrontierTheme.MAGIC_VIOLET, alpha, 0.74f, false);
        SynotaHudOverlays.drawMasteryPips(gg, x + w - 27, curY + 1, magic, FrontierTheme.MAGIC_VIOLET, alpha);
        curY += 10;

        if (earlySynergy) {
            String synLabel = apexSynergy ? "✦ Apex Magitech Convergence Active" : "✦ Early Magitech Synergy Active";
            drawSmallLine(gg, font, padX, curY, synLabel, FrontierTheme.SYNERGY_CYAN, alpha, 0.72f, true);
            curY += 11;
        }

        // Subtle divider hairline
        gg.fill(padX, curY - 1, x + w - 8, curY, FrontierTheme.withAlpha(curTier.primaryRgb, alpha * 0.30f));
        curY += 3;

        // Section 3: Current Biome & Tier Safety
        BiomeTierResolver.BiomePresentation biome = ClientProgressState.getCurrentBiomePresentation();
        if (biome != null) {
            boolean danger = ClientProgressState.isCurrentlyInDangerBiome();
            String regionLine = biome.biomeName() + " · Tier " + biome.tier().roman + (danger ? " (Danger)" : " (Safe)");
            int regionCol = danger ? FrontierTheme.DANGER_AMBER : 0x9BE0A8;
            drawSmallLine(gg, font, padX, curY, trimToWidth(font, regionLine, w - 16, 0.72f), regionCol, alpha, 0.72f, false);
        } else {
            drawSmallLine(gg, font, padX, curY, "Region · Scouting Wilds", FrontierTheme.TEXT_MUTED, alpha, 0.72f, false);
        }
        curY += 10;

        // Section 4: Unbanked Death-Stakes Risk Reminder (with inline miniature Terraria coin sprites!)
        long carried = ClientProgressState.getCarriedCopper();
        int riskPct = ClientProgressState.getUnbankedRiskPercent();
        if (carried > 0L && riskPct > 0) {
            long atRisk = Math.round(carried * (riskPct / 100.0));
            String riskLine = "At Risk (" + riskPct + "%): " + TerrariaCoinHelper.formatTerrariaCoins(atRisk) + " — Bank at ATM";
            var tokens = SynotaHudOverlays.parseInlineCoinTokens(riskLine, 0xFFD27D);
            var lines = SynotaHudOverlays.wrapInlineCoinTokens(font, tokens, w - 16, 0.70f);
            if (!lines.isEmpty()) {
                SynotaHudOverlays.drawInlineCoinLine(gg, font, lines.get(0), padX, curY, 0.70f, alpha * 0.96f, false);
            }
        } else {
            drawSmallLine(gg, font, padX, curY, "Banked savings are 100% protected", FrontierTheme.TEXT_MUTED, alpha * 0.90f, 0.70f, false);
        }
    }

    private static void drawSmallLine(GuiGraphics gg, Font font, int x, int y, String text, int rgb, float alpha, float scale, boolean shadow) {
        gg.pose().pushPose();
        gg.pose().translate(x, y, 0.0f);
        gg.pose().scale(scale, scale, 1.0f);
        gg.drawString(font, text, 0, 0, FrontierTheme.withAlpha(rgb, alpha), shadow);
        gg.pose().popPose();
    }

    private static String trimToWidth(Font font, String text, int maxPx, float scale) {
        int scaledW = Math.round(font.width(text) * scale);
        if (scaledW <= maxPx) return text;
        int budget = Math.max(20, Math.round((maxPx - 8) / scale));
        return font.plainSubstrByWidth(text, budget) + "…";
    }

    private static String toRomanZero(int level) {
        return switch (level) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            default -> "0";
        };
    }
}
