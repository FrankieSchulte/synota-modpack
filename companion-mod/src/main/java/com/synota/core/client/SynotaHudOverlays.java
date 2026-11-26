package com.synota.core.client;

import com.synota.core.SynotaCore;
import com.synota.core.config.SynotaConfig;
import com.synota.core.network.ShowBannerPacket;
import com.synota.core.network.ShowToastPacket;
import com.synota.core.progression.FrontierTier;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * Renders the cohesive Frontier Guild HUD Suite:
 * 1. Valheim-style Biome & Tier Entry Banner (top-center)
 * 2. Elden Ring / Valheim Milestone & Boss Triumph Fanfare (upper-center with shimmer motes)
 * 3. Compact Frontier Guild Tier Crest Medallion (top-left / bottom-left)
 * 4. Animated Slide-In Notification Toasts (Death Stakes, Locked Warnings, Mastery Unlocks)
 */
@Mod.EventBusSubscriber(modid = SynotaCore.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SynotaHudOverlays {
    private SynotaHudOverlays() {}

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "synota_tier_crest", SynotaHudOverlays::renderTierCrest);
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

        int primaryRgb = danger ? FrontierTheme.DANGER_RED : bTier.primaryRgb;
        int accentRgb = danger ? FrontierTheme.DANGER_AMBER : bTier.accentRgb;
        int titleRgb = danger ? 0xFFF0EC : bTier.titleRgb;

        // Subtle crimson danger pulse along top edge when entering an under-tiered zone
        if (danger) {
            float pulse = (float) (0.55 + 0.45 * Math.sin(elapsed * 4.2f));
            FrontierTheme.drawDangerEdgePulse(gg, screenW, screenH, alpha * pulse);
        }

        int cx = screenW / 2;
        int baseY = SynotaConfig.CLIENT.biomeBannerYOffset.get() + Math.round((1.0f - fadeIn) * -8.0f);

        String titleText = banner.biomeName();
        String tierPill = danger
                ? ("⚠ TIER " + bTier.roman + " DANGER · " + bTier.unlockRequirementHint().toUpperCase())
                : ("TIER " + bTier.roman + " · " + bTier.displayName.toUpperCase() + "  ·  " + banner.regionTag());

        float titleScale = 1.45f * (0.95f + 0.05f * fadeIn);
        int scaledTitleW = Math.round(font.width(titleText) * titleScale);
        int subW = font.width(tierPill);
        int ruleTargetHalf = Math.max(72, Math.min(screenW / 3, Math.max(scaledTitleW, subW) / 2 + 22));
        int ruleHalf = Math.round(ruleTargetHalf * FrontierTheme.easeOutCubic(elapsed / 0.85f));

        // Soft atmospheric horizontal gradient ribbon behind text (no clunky box!)
        int ribbonHalf = ruleTargetHalf + 24;
        gg.fillGradient(
                cx - ribbonHalf, baseY - 6,
                cx + ribbonHalf, baseY + 34,
                FrontierTheme.withAlpha(0x090B10, alpha * 0.42f),
                FrontierTheme.withAlpha(0x090B10, alpha * 0.08f)
        );

        // Scaled Biome Name (Valheim feel)
        gg.pose().pushPose();
        gg.pose().translate(cx, baseY, 0.0f);
        gg.pose().scale(titleScale, titleScale, 1.0f);
        gg.drawCenteredString(font, titleText, 0, 0, FrontierTheme.withAlpha(titleRgb, alpha));
        gg.pose().popPose();

        // Expanding ornate gilded divider rule with shimmer
        float shimmer = elapsed * 0.55f;
        FrontierTheme.drawOrnateRule(gg, cx, baseY + 17, ruleHalf, alpha, primaryRgb, accentRgb, shimmer);

        // Subtitle / Tier Status line
        int subColor = danger
                ? FrontierTheme.lerpRgb(FrontierTheme.DANGER_AMBER, 0xFFCCCC, 0.35f + 0.35f * (float) Math.sin(elapsed * 5.0f))
                : accentRgb;
        gg.pose().pushPose();
        gg.pose().translate(cx, baseY + 23, 0.0f);
        gg.pose().scale(0.82f, 0.82f, 1.0f);
        gg.drawCenteredString(font, tierPill, 0, 0, FrontierTheme.withAlpha(subColor, alpha * 0.96f));
        gg.pose().popPose();
    }

    // ------------------------------------------------------------------------
    // 2. Cinematic Center-Upper Milestone & Boss Triumph Fanfare
    // ------------------------------------------------------------------------
    private static void renderMilestoneFanfare(ForgeGui gui, GuiGraphics gg, float partialTick, int screenW, int screenH) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;

        long now = Util.getMillis();
        ClientProgressState.ActiveMilestoneBanner banner = ClientProgressState.getActiveMilestone(now);
        if (banner == null) return;

        float elapsed = (now - banner.startMs()) / 1000.0f;
        float total = banner.durationMs() / 1000.0f;
        float intro = FrontierTheme.easeOutCubic(elapsed / 0.70f);
        float outro = 1.0f - FrontierTheme.easeInCubic((elapsed - (total - 0.95f)) / 0.95f);
        float alpha = FrontierTheme.clamp01(Math.min(intro, outro));
        if (alpha <= 0.01f) return;

        Font font = mc.font;
        FrontierTier tier = banner.tier();
        boolean isDanger = banner.style() == ShowBannerPacket.Style.DANGER_WARNING;
        boolean isBoss = banner.style() == ShowBannerPacket.Style.BOSS_TRIUMPH;

        int primaryRgb = isDanger ? FrontierTheme.DANGER_RED : (isBoss ? 0xF5B942 : tier.primaryRgb);
        int accentRgb = isDanger ? FrontierTheme.DANGER_AMBER : (isBoss ? 0xFFF2B2 : tier.accentRgb);

        int cx = screenW / 2;
        int cy = Math.max(54, screenH / 5) + Math.round((1.0f - intro) * 10.0f);

        float titleScale = 1.75f * (0.90f + 0.10f * FrontierTheme.easeOutBack(Math.min(1.0f, elapsed / 0.75f)));
        int titleW = Math.round(font.width(banner.title()) * titleScale);
        int subW = font.width(banner.subtitle());
        int maxHalf = Math.max(105, Math.min(screenW / 2 - 24, Math.max(titleW, subW) / 2 + 34));
        int ruleHalf = Math.round(maxHalf * FrontierTheme.easeOutCubic(elapsed / 0.85f));

        // Subtle dark atmospheric veil behind center banner
        gg.fillGradient(
                cx - maxHalf - 28, cy - 22,
                cx + maxHalf + 28, cy + 40,
                FrontierTheme.withAlpha(0x06080E, alpha * 0.0f),
                FrontierTheme.withAlpha(0x06080E, alpha * 0.62f)
        );
        gg.fillGradient(
                cx - maxHalf - 28, cy + 40,
                cx + maxHalf + 28, cy + 62,
                FrontierTheme.withAlpha(0x06080E, alpha * 0.62f),
                FrontierTheme.withAlpha(0x06080E, alpha * 0.0f)
        );

        // Rising golden/arcane HUD motes
        FrontierTheme.drawFloatingMotes(gg, cx, cy + 12, maxHalf, 28, elapsed, alpha, primaryRgb, accentRgb, 18);

        // Top & bottom ornate expanding rules
        float shimmer = elapsed * 0.45f;
        FrontierTheme.drawOrnateRule(gg, cx, cy - 8, (int) (ruleHalf * 0.82f), alpha * 0.85f, primaryRgb, accentRgb, shimmer);
        FrontierTheme.drawOrnateRule(gg, cx, cy + 26, ruleHalf, alpha, primaryRgb, accentRgb, shimmer + 0.5f);

        // Main Title
        gg.pose().pushPose();
        gg.pose().translate(cx, cy + 2, 0.0f);
        gg.pose().scale(titleScale, titleScale, 1.0f);
        gg.drawCenteredString(font, banner.title(), 0, 0, FrontierTheme.withAlpha(accentRgb, alpha));
        gg.pose().popPose();

        // Subtitle
        if (!banner.subtitle().isEmpty()) {
            gg.drawCenteredString(font, banner.subtitle(), cx, cy + 33, FrontierTheme.withAlpha(FrontierTheme.TEXT_LIGHT, alpha * 0.94f));
        }
    }

    // ------------------------------------------------------------------------
    // 3. Compact Frontier Guild Tier Crest Medallion (Corner HUD)
    // ------------------------------------------------------------------------
    private static void renderTierCrest(ForgeGui gui, GuiGraphics gg, float partialTick, int screenW, int screenH) {
        if (!SynotaConfig.CLIENT.enableTierCrestHud.get()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.options.renderDebug || mc.player == null) return;

        Font font = mc.font;
        FrontierTier tier = FrontierTier.byLevel(ClientProgressState.getPartyTier());
        int techT = ClientProgressState.getTechTier();
        int magicT = ClientProgressState.getMagicTier();

        String tierLabel = "TIER " + tier.roman;
        String subLabel = tier.displayName;

        int boxW = Math.max(92, font.width(subLabel) + 34);
        int boxH = 24;
        int x = 8;
        int y = (SynotaConfig.CLIENT.tierCrestPosition.get() == SynotaConfig.CrestPosition.BOTTOM_LEFT)
                ? (screenH - boxH - 8)
                : 8;

        float shimmer = (Util.getMillis() % 6000L) / 6000.0f;
        FrontierTheme.drawFrontierPanel(gg, x, y, boxW, boxH, 0.88f, tier.primaryRgb, tier.accentRgb, shimmer);

        // Diamond Tier Emblem inside left edge
        int emblemCx = x + 13;
        int emblemCy = y + 12;
        gg.fill(emblemCx - 5, emblemCy - 5, emblemCx + 6, emblemCy + 6, FrontierTheme.withAlpha(tier.primaryRgb, 0.25f));
        gg.fill(emblemCx - 4, emblemCy - 4, emblemCx + 5, emblemCy + 5, FrontierTheme.withAlpha(tier.primaryRgb, 0.85f));
        gg.fill(emblemCx - 3, emblemCy - 3, emblemCx + 4, emblemCy + 4, FrontierTheme.withAlpha(FrontierTheme.OBSIDIAN_TOP, 0.95f));
        gg.drawCenteredString(font, tier.roman, emblemCx + 1, emblemCy - 4, FrontierTheme.withAlpha(tier.accentRgb, 1.0f));

        // Tier text + tiny Tech / Magic specialization pips
        gg.pose().pushPose();
        gg.pose().translate(x + 24, y + 4, 0.0f);
        gg.pose().scale(0.82f, 0.82f, 1.0f);
        gg.drawString(font, tierLabel, 0, 0, FrontierTheme.withAlpha(tier.accentRgb, 0.98f), true);
        gg.pose().popPose();

        gg.pose().pushPose();
        gg.pose().translate(x + 24, y + 13, 0.0f);
        gg.pose().scale(0.75f, 0.75f, 1.0f);
        gg.drawString(font, subLabel, 0, 0, FrontierTheme.withAlpha(FrontierTheme.TEXT_MUTED, 0.92f), false);
        gg.pose().popPose();

        // Tech & Magic branch status pips in top-right of crest
        int pipRight = x + boxW - 6;
        if (magicT > 0) {
            gg.fill(pipRight - 4, y + 4, pipRight, y + 8, FrontierTheme.withAlpha(FrontierTheme.MAGIC_VIOLET, 0.95f));
            pipRight -= 6;
        }
        if (techT > 0) {
            gg.fill(pipRight - 4, y + 4, pipRight, y + 8, FrontierTheme.withAlpha(FrontierTheme.TECH_AMBER, 0.95f));
        }
    }

    // ------------------------------------------------------------------------
    // 4. Animated Slide-In Frontier Guild Toast Cards (Left stack, clear of minimap)
    // ------------------------------------------------------------------------
    private static void renderToasts(ForgeGui gui, GuiGraphics gg, float partialTick, int screenW, int screenH) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;

        long now = Util.getMillis();
        List<ClientProgressState.ActiveToast> toasts = ClientProgressState.snapshotToasts(now);
        if (toasts.isEmpty()) return;

        Font font = mc.font;
        int startY = (SynotaConfig.CLIENT.enableTierCrestHud.get()
                && SynotaConfig.CLIENT.tierCrestPosition.get() == SynotaConfig.CrestPosition.TOP_LEFT)
                ? 38 : 10;

        int stackY = startY;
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

            int titleW = font.width(iconGlyph + " " + toast.title());
            int subW = Math.round(font.width(toast.subtitle()) * 0.82f);
            int w = Math.max(145, Math.min(280, Math.max(titleW, subW) + 22));
            int h = toast.subtitle().isEmpty() ? 22 : 30;
            int x = 8 - Math.round((1.0f - vis) * (w + 16));

            FrontierTheme.drawFrontierPanel(gg, x, stackY, w, h, vis * 0.94f, primaryRgb, accentRgb, elapsed * 0.4f);

            gg.drawString(font, iconGlyph + " " + toast.title(), x + 8, stackY + 5, FrontierTheme.withAlpha(accentRgb, vis), true);
            if (!toast.subtitle().isEmpty()) {
                gg.pose().pushPose();
                gg.pose().translate(x + 8, stackY + 17, 0.0f);
                gg.pose().scale(0.82f, 0.82f, 1.0f);
                gg.drawString(font, toast.subtitle(), 0, 0, FrontierTheme.withAlpha(FrontierTheme.TEXT_LIGHT, vis * 0.90f), false);
                gg.pose().popPose();
            }

            // Draining progress bar along bottom edge
            float remaining = FrontierTheme.clamp01(1.0f - (elapsed / total));
            int barW = Math.round((w - 4) * remaining);
            if (barW > 0) {
                gg.fill(x + 2, stackY + h - 2, x + 2 + barW, stackY + h - 1, FrontierTheme.withAlpha(accentRgb, vis * 0.85f));
            }

            stackY += h + 5;
        }
    }
}
