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
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * Expandable Frontier Guild Summary Drawer & Inventory Coin Peek (zero extra keybinds!):
 * - On PauseScreen: dynamically computes space left of the centered Pause buttons ((width - 208)/2 - 14),
 *   narrowing/clamping or collapsing to hover-only on compact windows so it NEVER clips "Back to Game".
 * - On AbstractContainerScreen (Inventory / Market / Chest / Wallet): positions cleanly BELOW FTB Library's
 *   top-left sidebar buttons (scanning top-left widgets + safe floor y >= 66) and clamps/scales strictly
 *   clear of the container GUI left edge (getGuiLeft() - 6).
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
        int y;
        int availW;
        boolean autoExpand;

        if (isPause) {
            y = 8;
            // Centered Pause menu button column spans [width/2 - 102 .. width/2 + 102] (width 204)
            availW = (screen.width - 208) / 2 - 14;
            autoExpand = availW >= 160;
        } else {
            AbstractContainerScreen<?> cs = (AbstractContainerScreen<?>) screen;
            // Stay cleanly below FTB Library's top-left sidebar buttons (y=0..60) and any other top-left widgets!
            y = computeSafeContainerTopY(cs);
            availW = cs.getGuiLeft() - 14;
            autoExpand = false;
        }

        // Skip cleanly on ultra-tight windows where even a compact header would clip UI
        if (availW < 76) {
            drawerOpenProgress = 0.0f;
            return;
        }

        int[] crestBounds = SynotaHudOverlays.computeTierCrestBounds(font, screen.width, screen.height);
        int rawCrestW = crestBounds[2];
        float headerScale = Math.min(1.0f, availW / (float) Math.max(1, rawCrestW));
        int scaledCrestW = Math.round(rawCrestW * headerScale);
        int scaledCrestH = Math.round(SynotaHudOverlays.CREST_HEIGHT * headerScale);

        boolean drawCrest = allowDrawer || SynotaConfig.CLIENT.enableTierCrestHud.get();
        if (drawCrest) {
            if (headerScale < 0.995f) {
                gg.pose().pushPose();
                gg.pose().translate(x, y, 0.0f);
                gg.pose().scale(headerScale, headerScale, 1.0f);
                SynotaHudOverlays.drawTierCrestAt(gg, font, 0, 0, rawCrestW, now, 0.96f);
                gg.pose().popPose();
            } else {
                SynotaHudOverlays.drawTierCrestAt(gg, font, x, y, rawCrestW, now, 0.96f);
            }
        }

        int coinY = drawCrest ? (y + scaledCrestH + 3) : y;
        int scaledCoinW = 0;
        int scaledCoinH = 0;
        if (showCoins) {
            int rawCoinW = SynotaHudOverlays.measureCoinPillWidth(font, ClientProgressState.getCarriedCopper());
            float coinScale = Math.min(1.0f, availW / (float) Math.max(1, rawCoinW));
            scaledCoinW = Math.round(rawCoinW * coinScale);
            scaledCoinH = Math.round(SynotaHudOverlays.COIN_PILL_HEIGHT * coinScale);
            if (coinScale < 0.995f) {
                gg.pose().pushPose();
                gg.pose().translate(x, coinY, 0.0f);
                gg.pose().scale(coinScale, coinScale, 1.0f);
                SynotaHudOverlays.drawCoinBalancePill(gg, font, 0, 0, 0.96f, false, now);
                gg.pose().popPose();
            } else {
                SynotaHudOverlays.drawCoinBalancePill(gg, font, x, coinY, 0.96f, false, now);
            }
        }

        if (!allowDrawer) {
            drawerOpenProgress = 0.0f;
            return;
        }

        int drawerY = showCoins ? (coinY + scaledCoinH + 4) : (y + scaledCrestH + 4);
        int logicalDrawerW = Math.min(184, Math.max(146, availW));
        float drawerScale = Math.min(1.0f, availW / (float) logicalDrawerW);

        // Pre-wrap Unbanked Risk line so drawer height adapts cleanly without clipping bottom edge
        List<List<SynotaHudOverlays.InlineToken>> riskLines = buildRiskLines(font, logicalDrawerW - 16);
        int logicalDrawerH = computeDrawerHeight(riskLines.size());

        int drawnDrawerW = Math.round(logicalDrawerW * drawerScale);
        int drawnDrawerH = Math.round(logicalDrawerH * drawerScale);

        int mx = event.getMouseX();
        int my = event.getMouseY();
        int headerMaxW = Math.max(scaledCrestW, scaledCoinW);
        boolean hoveringHeader = mx >= x - 2 && mx <= x + headerMaxW + 4
                && my >= y - 2 && my <= drawerY + 4;
        boolean hoveringDrawer = drawerOpenProgress > 0.15f
                && mx >= x - 2 && mx <= x + drawnDrawerW + 4
                && my >= drawerY - 4 && my <= drawerY + drawnDrawerH + 4;

        boolean wantOpen = autoExpand || hoveringHeader || hoveringDrawer;
        if (wantOpen) {
            drawerOpenProgress = Math.min(1.0f, drawerOpenProgress + (autoExpand ? 0.25f : 0.16f));
        } else {
            drawerOpenProgress = Math.max(0.0f, drawerOpenProgress - 0.14f);
        }

        if (drawerOpenProgress <= 0.03f) {
            if (isContainer || !autoExpand) {
                gg.pose().pushPose();
                gg.pose().translate(x + 3, drawerY + 1, 0.0f);
                gg.pose().scale(0.66f, 0.66f, 1.0f);
                gg.drawString(font, "Hover crest for Guild Ledger", 0, 0, FrontierTheme.withAlpha(FrontierTheme.TEXT_MUTED, 0.58f), false);
                gg.pose().popPose();
            }
            return;
        }

        float eased = FrontierTheme.easeOutCubic(drawerOpenProgress);
        int slideY = drawerY - Math.round((1.0f - eased) * 6.0f);
        // Clamp drawer vertically if it would extend below the bottom of a short window
        if (slideY + drawnDrawerH > screen.height - 6) {
            slideY = Math.max(6, screen.height - drawnDrawerH - 6);
        }

        gg.pose().pushPose();
        gg.pose().translate(x, slideY, 260.0f);
        if (drawerScale < 0.995f) {
            gg.pose().scale(drawerScale, drawerScale, 1.0f);
        }
        drawGuildSummaryDrawer(gg, font, 0, 0, logicalDrawerW, logicalDrawerH, eased, now, riskLines);
        gg.pose().popPose();
    }

    /**
     * Computes a safe top Y on container screens strictly below FTB Library's top-left sidebar buttons
     * (which draw at y = 0..60) AND below any other visible top-left widgets registered on the screen.
     */
    private static int computeSafeContainerTopY(AbstractContainerScreen<?> screen) {
        int maxBottom = 60; // Safe baseline clearing FTB Library's top-left sidebar buttons
        for (GuiEventListener child : screen.children()) {
            if (child instanceof AbstractWidget widget && widget.visible) {
                if (widget.getX() < 100 && widget.getY() < 140) {
                    maxBottom = Math.max(maxBottom, widget.getY() + widget.getHeight());
                }
            }
        }
        return Math.min(screen.height - 80, Math.max(66, maxBottom + 6));
    }

    private static List<List<SynotaHudOverlays.InlineToken>> buildRiskLines(Font font, int maxWidthPx) {
        long carried = ClientProgressState.getCarriedCopper();
        int riskPct = ClientProgressState.getUnbankedRiskPercent();
        if (carried <= 0L || riskPct <= 0) {
            return List.of();
        }
        long atRisk = Math.round(carried * (riskPct / 100.0));
        String riskLine = "At Risk (" + riskPct + "%): " + TerrariaCoinHelper.formatTerrariaCoins(atRisk) + " — Bank at ATM";
        var tokens = SynotaHudOverlays.parseInlineCoinTokens(riskLine, 0xFFD27D);
        return SynotaHudOverlays.wrapInlineCoinTokens(font, tokens, maxWidthPx, 0.70f);
    }

    private static int computeDrawerHeight(int riskLineCount) {
        boolean synergy = ProgressionSyncHandler.hasEarlySynergy(ClientProgressState.getTechTier(), ClientProgressState.getMagicTier());
        int base = synergy ? 96 : 85;
        if (riskLineCount > 1) {
            base += (riskLineCount - 1) * 9;
        }
        return base;
    }

    private static void drawGuildSummaryDrawer(
            GuiGraphics gg,
            Font font,
            int x,
            int y,
            int w,
            int h,
            float alpha,
            long now,
            List<List<SynotaHudOverlays.InlineToken>> riskLines
    ) {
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

        gg.fill(padX, curY - 2, x + w - 8, curY - 1, FrontierTheme.withAlpha(curTier.primaryRgb, alpha * 0.30f));
        curY += 2;

        // Section 2: Tech & Magic Mastery branches
        String techName = TECH_BRANCH_NAMES[Math.max(0, Math.min(4, tech))];
        String magicName = MAGIC_BRANCH_NAMES[Math.max(0, Math.min(4, magic))];
        int branchTextMaxW = w - 38;
        drawSmallLine(gg, font, padX, curY, trimToWidth(font, "Tech " + toRomanZero(tech) + " · " + techName, branchTextMaxW, 0.72f), FrontierTheme.TECH_AMBER, alpha, 0.72f, false);
        SynotaHudOverlays.drawMasteryPips(gg, x + w - 27, curY + 1, tech, FrontierTheme.TECH_AMBER, alpha);
        curY += 10;

        drawSmallLine(gg, font, padX, curY, trimToWidth(font, "Magic " + toRomanZero(magic) + " · " + magicName, branchTextMaxW, 0.72f), FrontierTheme.MAGIC_VIOLET, alpha, 0.72f, false);
        SynotaHudOverlays.drawMasteryPips(gg, x + w - 27, curY + 1, magic, FrontierTheme.MAGIC_VIOLET, alpha);
        curY += 10;

        if (earlySynergy) {
            String synLabel = apexSynergy ? "✦ Apex Magitech Convergence" : "✦ Early Magitech Synergy";
            drawSmallLine(gg, font, padX, curY, trimToWidth(font, synLabel, w - 16, 0.72f), FrontierTheme.SYNERGY_CYAN, alpha, 0.72f, true);
            curY += 11;
        }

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
        if (!riskLines.isEmpty()) {
            for (List<SynotaHudOverlays.InlineToken> line : riskLines) {
                SynotaHudOverlays.drawInlineCoinLine(gg, font, line, padX, curY, 0.70f, alpha * 0.96f, false);
                curY += 9;
            }
        } else {
            drawSmallLine(gg, font, padX, curY, trimToWidth(font, "Banked savings are 100% protected", w - 16, 0.70f), FrontierTheme.TEXT_MUTED, alpha * 0.90f, 0.70f, false);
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
