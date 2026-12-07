package com.synota.core.client.skills;

import com.synota.core.client.ClientProgressState;
import com.synota.core.client.FrontierTheme;
import com.synota.core.config.SynotaConfig;
import com.synota.core.network.PickSkillOfferPacket;
import com.synota.core.network.RerollLevelPacket;
import com.synota.core.network.SynotaNetwork;
import com.synota.core.progression.FrontierTier;
import com.synota.core.skills.PerkSubcategory;
import com.synota.core.skills.PlayerSkillData;
import com.synota.core.skills.SkillCategory;
import com.synota.core.skills.SkillPerk;
import com.synota.core.skills.SkillRarity;
import com.synota.core.skills.SkillRegistry;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Synota Frontier Roguelike Combat Mastery Screen (opened with K).
 * Preserves the Frontier Obsidian & Brass theme and supports:
 * 1. Pending 3-Card Roguelike Draft (normal 44/30/20/5/1% rarity rolls, guaranteed 3-Legendary every 5 levels,
 *    and targeted Level Reroll replacement drafts).
 * 2. Build Overview across Melee, Ranged, Magic (incl. Healing/Summoning/Support), and Defense (Armor + Shields),
 *    with a Summary view and a Level History view where players spend Reroll Points to reroll any past level.
 */
public final class RoguelikeSkillScreen extends Screen {
    private boolean draftMode;
    private SkillCategory selectedCategory = SkillCategory.MELEE;
    private boolean showAllCategories = false;
    private boolean historyView = false;
    private int scrollOffset = 0;
    private int maxScroll = 0;
    private final long openedMs;
    private final Map<String, ItemStack> iconCache = new HashMap<>();

    private final List<HitRect> hitboxes = new ArrayList<>();
    private HoveredPerkTooltip hoveredTooltip = null;

    private record HitRect(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private record HoveredPerkTooltip(SkillPerk perk, int displayRank, String rankLabel) {}

    public RoguelikeSkillScreen(boolean startInDraftMode) {
        super(Component.literal("Frontier Combat Mastery"));
        this.draftMode = startInDraftMode;
        this.openedMs = Util.getMillis();
        PlayerSkillData data = ClientSkillState.getData();
        if (data.hasPendingDrafts()) {
            this.selectedCategory = data.peekNextDraft().category();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (SkillKeyBindings.OPEN_SKILLS.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!draftMode && maxScroll > 0) {
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) Math.round(scrollY * 22.0)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void renderBackground(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
        // Custom obsidian gradient backdrop is rendered inside render() without double-blurring.
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (int i = hitboxes.size() - 1; i >= 0; i--) {
                HitRect hr = hitboxes.get(i);
                if (hr.contains(mouseX, mouseY)) {
                    hr.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void playUiClick(float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), pitch, 0.7f));
    }

    @Override
    public void render(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
        hitboxes.clear();
        hoveredTooltip = null;
        long now = Util.getMillis();
        float elapsed = (now - openedMs) / 1000.0f;
        float intro = FrontierTheme.easeOutCubic(elapsed / 0.28f);

        PlayerSkillData data = ClientSkillState.getData();
        if (draftMode && !data.hasPendingDrafts()) {
            draftMode = false;
        }

        gg.fillGradient(0, 0, this.width, this.height, FrontierTheme.withAlpha(0x06080E, 0.84f), FrontierTheme.withAlpha(0x0D111C, 0.90f));

        int frameW = Math.min(this.width - 20, 444);
        int frameH = Math.min(this.height - 18, 286);
        int fx = (this.width - frameW) / 2;
        int fy = (this.height - frameH) / 2;

        SkillCategory themeCat = draftMode && data.hasPendingDrafts()
                ? data.peekNextDraft().category()
                : selectedCategory;

        FrontierTheme.drawFrontierPanel(gg, fx, fy, frameW, frameH, 0.96f, themeCat.primaryRgb, themeCat.accentRgb, (now % 9000L) / 9000.0f, false);

        renderHeaderBar(gg, fx, fy, frameW, data, mouseX, mouseY);

        if (draftMode && data.hasPendingDrafts()) {
            renderDraftView(gg, fx, fy + 34, frameW, frameH - 38, data, mouseX, mouseY, elapsed, intro, now);
        } else {
            renderOverviewView(gg, fx, fy + 34, frameW, frameH - 38, data, mouseX, mouseY, now);
        }

        super.render(gg, mouseX, mouseY, partialTick);

        if (hoveredTooltip != null) {
            renderPerkTooltip(gg, hoveredTooltip, mouseX, mouseY);
        }
    }

    // -------------------------------------------------------------------------
    // HEADER BAR
    // -------------------------------------------------------------------------
    private void renderHeaderBar(GuiGraphics gg, int fx, int fy, int frameW, PlayerSkillData data, int mouseX, int mouseY) {
        int partyTier = ClientProgressState.getPartyTier();
        FrontierTier ft = FrontierTier.byLevel(partyTier);
        int tierCap = PlayerSkillData.getTierCap(partyTier);

        gg.drawString(this.font, "COMBAT MASTERY", fx + 10, fy + 7, FrontierTheme.withAlpha(FrontierTheme.BRASS_BRIGHT, 1.0f), true);
        String capText = "Tier " + ft.roman + " Cap: Lv." + tierCap + " · Rerolls: " + data.getRerollPoints();
        gg.pose().pushPose();
        gg.pose().translate(fx + 10, fy + 19, 0.0f);
        gg.pose().scale(0.76f, 0.76f, 1.0f);
        gg.drawString(this.font, capText, 0, 0, FrontierTheme.withAlpha(data.getRerollPoints() > 0 ? 0xFFE37D : FrontierTheme.TEXT_MUTED, 0.96f), false);
        gg.pose().popPose();

        int cursorX = fx + frameW - 8;

        int closeW = 16;
        cursorX -= closeW;
        drawActionPill(gg, cursorX, fy + 7, closeW, 16, "X", 0x994040, 0xFFB0B0, mouseX, mouseY, () -> {
            playUiClick(0.95f);
            this.onClose();
        });
        cursorX -= 4;

        String lifeLbl = "Life Skills";
        int lifeW = Math.round(this.font.width(lifeLbl) * 0.78f) + 12;
        cursorX -= lifeW;
        drawActionPill(gg, cursorX, fy + 7, lifeW, 16, lifeLbl, 0x3D8A66, 0x9EFFD0, mouseX, mouseY, () -> {
            playUiClick(1.1f);
            this.onClose();
            SkillKeyBindings.openPufferfishLifeSkills();
        });
        cursorX -= 4;

        boolean autoOpen = SynotaConfig.CLIENT.autoOpenSkillDraftOnLevelUp.get();
        String autoLbl = autoOpen ? "Popup: ON" : "Popup: OFF";
        int autoW = Math.round(this.font.width(autoLbl) * 0.78f) + 10;
        cursorX -= autoW;
        drawActionPill(gg, cursorX, fy + 7, autoW, 16, autoLbl,
                autoOpen ? 0xC9963B : 0x454D5E,
                autoOpen ? 0xFFE699 : 0xB8C0D0,
                mouseX, mouseY, () -> {
                    playUiClick(autoOpen ? 0.9f : 1.2f);
                    SynotaConfig.CLIENT.autoOpenSkillDraftOnLevelUp.set(!autoOpen);
                    SynotaConfig.CLIENT.autoOpenSkillDraftOnLevelUp.save();
                });
        cursorX -= 4;

        if (data.hasPendingDrafts()) {
            String modeLbl = draftMode
                    ? "View Build"
                    : ("✦ Draft (" + data.getPendingDrafts().size() + ")");
            int modeW = Math.round(this.font.width(modeLbl) * 0.78f) + 12;
            cursorX -= modeW;
            int pCol = draftMode ? 0x4E5C75 : 0xD98B26;
            int aCol = draftMode ? 0xDDE6F5 : 0xFFE98A;
            drawActionPill(gg, cursorX, fy + 7, modeW, 16, modeLbl, pCol, aCol, mouseX, mouseY, () -> {
                playUiClick(1.15f);
                draftMode = !draftMode;
                scrollOffset = 0;
            });
        }

        gg.fill(fx + 6, fy + 30, fx + frameW - 6, fy + 31, FrontierTheme.withAlpha(FrontierTheme.BRASS_MID, 0.45f));
    }

    // -------------------------------------------------------------------------
    // MODE A: 3-CARD ROGUELIKE DRAFT VIEW (LEVEL-UP OR TARGETED REROLL)
    // -------------------------------------------------------------------------
    private void renderDraftView(
            GuiGraphics gg,
            int x,
            int y,
            int w,
            int h,
            PlayerSkillData data,
            int mouseX,
            int mouseY,
            float elapsed,
            float intro,
            long now
    ) {
        PlayerSkillData.PendingDraft draft = data.peekNextDraft();
        if (draft == null) return;

        SkillCategory cat = draft.category();
        boolean legendary = draft.legendaryGuaranteed();
        boolean isReroll = draft.isReroll();
        boolean isTargetedReroll = isReroll && draft.replacingPerkId() != null && !draft.replacingPerkId().isEmpty();
        boolean isRespecDraft = isReroll && !isTargetedReroll;
        int cx = x + w / 2;

        if (legendary) {
            FrontierTheme.drawFloatingMotes(gg, cx, y + h / 2, w / 2 - 20, h / 2 - 16, elapsed, 0.55f, SkillRarity.LEGENDARY.primaryRgb, SkillRarity.LEGENDARY.accentRgb, 18);
        }

        String bannerTitle;
        if (isTargetedReroll) {
            bannerTitle = "REROLLING " + cat.displayName.toUpperCase() + " LEVEL " + draft.levelReached()
                    + (legendary ? " (LEGENDARY)" : "");
        } else if (isRespecDraft) {
            bannerTitle = "RESPEC " + cat.displayName.toUpperCase() + " LEVEL " + draft.levelReached()
                    + (legendary ? " (LEGENDARY)" : "");
        } else if (legendary) {
            bannerTitle = cat.displayName.toUpperCase() + " LEVEL " + draft.levelReached() + " — GUARANTEED LEGENDARY DRAFT";
        } else {
            bannerTitle = cat.displayName.toUpperCase() + " LEVEL " + draft.levelReached() + " — CHOOSE AN UPGRADE";
        }
        int titleCol = legendary ? SkillRarity.LEGENDARY.accentRgb : cat.accentRgb;
        gg.drawCenteredString(this.font, bannerTitle, cx, y + 4, FrontierTheme.withAlpha(titleCol, 1.0f));

        String queueSub;
        if (isTargetedReroll) {
            SkillPerk oldPerk = SkillRegistry.get(draft.replacingPerkId());
            queueSub = "Replacing: " + (oldPerk != null ? oldPerk.name : draft.replacingPerkId()) + " · 3 random perks across all subtracks";
        } else if (isRespecDraft) {
            if (data.getPendingDrafts().size() > 1) {
                queueSub = "Respec Draft 1 of " + data.getPendingDrafts().size() + " · 3 random perks across all subtracks";
            } else {
                queueSub = "Pick 1 of 3 random upgrades across all subtracks";
            }
        } else if (data.getPendingDrafts().size() > 1) {
            queueSub = "Pending Draft 1 of " + data.getPendingDrafts().size() + " · Weighted toward your active weapon & build";
        } else if (legendary) {
            queueSub = "Every 5 levels guarantees 3 Legendary perks to choose from";
        } else {
            queueSub = "Pick 1 of 3 upgrades · Weighted toward your active weapon & recent picks";
        }
        gg.pose().pushPose();
        gg.pose().translate(cx, y + 16, 0.0f);
        gg.pose().scale(0.78f, 0.78f, 1.0f);
        gg.drawCenteredString(this.font, queueSub, 0, 0, FrontierTheme.withAlpha(FrontierTheme.TEXT_MUTED, 0.95f));
        gg.pose().popPose();

        List<String> rawOffers = draft.offerIds();
        List<Integer> validChoiceIndices = new ArrayList<>(3);
        List<SkillPerk> validPerks = new ArrayList<>(3);
        for (int i = 0; i < rawOffers.size() && validPerks.size() < 3; i++) {
            SkillPerk p = SkillRegistry.get(rawOffers.get(i));
            if (p != null && data.getPerkRank(p.id) < p.maxRank) {
                validChoiceIndices.add(i);
                validPerks.add(p);
            }
        }
        int count = validPerks.size();
        if (count == 0) {
            gg.drawCenteredString(this.font, "All perks in this track are maxed out!", cx, y + h / 2, FrontierTheme.withAlpha(FrontierTheme.TEXT_MUTED, 0.95f));
            return;
        }
        int gap = 10;
        int cardW = Math.min(132, (w - 24 - gap * (count - 1)) / Math.max(1, count));
        int cardH = Math.min(198, h - 38);
        int totalW = cardW * count + gap * (count - 1);
        int startX = x + (w - totalW) / 2;
        int baseCardY = y + 30 + Math.max(0, (h - 36 - cardH) / 2);

        for (int i = 0; i < count; i++) {
            final int choiceIdx = validChoiceIndices.get(i);
            SkillPerk perk = validPerks.get(i);

            int cardX = startX + i * (cardW + gap);
            boolean hovered = mouseX >= cardX && mouseX < cardX + cardW && mouseY >= baseCardY && mouseY < baseCardY + cardH;
            int liftY = hovered ? -4 : 0;
            int cardY = baseCardY + liftY + Math.round((1.0f - intro) * (12 + i * 5));

            SkillRarity rar = perk.rarity;
            int curRank = data.getPerkRank(perk.id);
            int nextRank = Math.min(perk.maxRank, curRank + 1);

            int borderPrimary = hovered ? FrontierTheme.lerpRgb(rar.primaryRgb, 0xFFFFFF, 0.25f) : rar.primaryRgb;
            int borderAccent = hovered ? FrontierTheme.lerpRgb(rar.accentRgb, 0xFFFFFF, 0.35f) : rar.accentRgb;

            if (hovered || rar.hasMotes) {
                int glowPad = hovered ? 3 : 2;
                gg.fill(cardX - glowPad, cardY - glowPad, cardX + cardW + glowPad, cardY + cardH + glowPad,
                        FrontierTheme.withAlpha(rar.primaryRgb, hovered ? 0.30f : 0.14f));
            }

            float shimmer = ((now % (rar.hasMotes ? 2800L : 5200L)) / (float) (rar.hasMotes ? 2800L : 5200L)) + i * 0.27f;
            FrontierTheme.drawFrontierPanel(gg, cardX, cardY, cardW, cardH, 0.98f, borderPrimary, borderAccent, shimmer, false);

            // Rarity ribbon
            gg.fillGradient(cardX + 2, cardY + 2, cardX + cardW - 2, cardY + 18,
                    FrontierTheme.withAlpha(rar.primaryRgb, 0.36f),
                    FrontierTheme.withAlpha(rar.primaryRgb, 0.10f));
            String rarityLabel = (rar == SkillRarity.LEGENDARY ? "★ " : "") + rar.displayName.toUpperCase();
            gg.pose().pushPose();
            gg.pose().translate(cardX + cardW / 2.0f, cardY + 6.5f, 0.0f);
            gg.pose().scale(0.76f, 0.76f, 1.0f);
            gg.drawCenteredString(this.font, rarityLabel, 0, 0, FrontierTheme.withAlpha(rar.accentRgb, 1.0f));
            gg.pose().popPose();

            // Icon medallion
            int iconBoxX = cardX + cardW / 2 - 12;
            int iconBoxY = cardY + 23;
            gg.fill(iconBoxX, iconBoxY, iconBoxX + 24, iconBoxY + 24, FrontierTheme.withAlpha(0x0B0E16, 0.92f));
            gg.fill(iconBoxX, iconBoxY, iconBoxX + 24, iconBoxY + 1, FrontierTheme.withAlpha(rar.primaryRgb, 0.7f));
            gg.fill(iconBoxX, iconBoxY + 23, iconBoxX + 24, iconBoxY + 24, FrontierTheme.withAlpha(rar.primaryRgb, 0.7f));
            gg.fill(iconBoxX, iconBoxY, iconBoxX + 1, iconBoxY + 24, FrontierTheme.withAlpha(rar.primaryRgb, 0.7f));
            gg.fill(iconBoxX + 23, iconBoxY, iconBoxX + 24, iconBoxY + 24, FrontierTheme.withAlpha(rar.primaryRgb, 0.7f));
            gg.renderFakeItem(resolveIcon(perk.iconItemId), iconBoxX + 4, iconBoxY + 4);

            // Title
            List<FormattedCharSequence> nameLines = this.font.split(Component.literal(perk.name), cardW - 12);
            int nameY = cardY + 51;
            for (int ln = 0; ln < Math.min(2, nameLines.size()); ln++) {
                gg.drawCenteredString(this.font, nameLines.get(ln), cardX + cardW / 2, nameY + ln * 10, FrontierTheme.withAlpha(FrontierTheme.TEXT_LIGHT, 1.0f));
            }

            // Subcategory + Rank subtitle
            String subRank = perk.subcategory.displayName + " · "
                    + (curRank == 0 ? ("NEW (Max " + perk.maxRank + ")") : ("R" + curRank + "→" + nextRank));
            int rankY = nameY + Math.min(2, nameLines.size()) * 10 + 2;
            gg.pose().pushPose();
            gg.pose().translate(cardX + cardW / 2.0f, rankY, 0.0f);
            gg.pose().scale(0.70f, 0.70f, 1.0f);
            gg.drawCenteredString(this.font, subRank, 0, 0, FrontierTheme.withAlpha(rar.accentRgb, 0.95f));
            gg.pose().popPose();

            gg.fill(cardX + 10, rankY + 9, cardX + cardW - 10, rankY + 10, FrontierTheme.withAlpha(rar.primaryRgb, 0.35f));

            // Description
            int descTop = rankY + 14;
            int descMaxW = Math.round((cardW - 14) / 0.78f);
            List<FormattedCharSequence> descLines = this.font.split(Component.literal(perk.describeForRank(nextRank)), descMaxW);
            int maxDescLines = Math.max(2, (cardY + cardH - 22 - descTop) / 9);
            for (int ln = 0; ln < Math.min(maxDescLines, descLines.size()); ln++) {
                gg.pose().pushPose();
                gg.pose().translate(cardX + 7, descTop + ln * 9, 0.0f);
                gg.pose().scale(0.78f, 0.78f, 1.0f);
                gg.drawString(this.font, descLines.get(ln), 0, 0, FrontierTheme.withAlpha(FrontierTheme.TEXT_MUTED, 0.98f), false);
                gg.pose().popPose();
            }

            // Bottom CTA bar
            int btnY = cardY + cardH - 18;
            gg.fill(cardX + 4, btnY, cardX + cardW - 4, cardY + cardH - 4,
                    FrontierTheme.withAlpha(hovered ? rar.primaryRgb : 0x1E2534, 0.88f));
            gg.pose().pushPose();
            gg.pose().translate(cardX + cardW / 2.0f, btnY + 3.5f, 0.0f);
            gg.pose().scale(0.78f, 0.78f, 1.0f);
            gg.drawCenteredString(this.font, hovered ? (isTargetedReroll ? "REPLACE PERK" : "CLICK TO CLAIM") : "SELECT", 0, 0,
                    FrontierTheme.withAlpha(hovered ? 0xFFFFFF : rar.accentRgb, 1.0f));
            gg.pose().popPose();

            if (rar.hasMotes && hovered) {
                FrontierTheme.drawFloatingMotes(gg, cardX + cardW / 2, cardY + cardH / 2, cardW / 2 - 6, cardH / 2 - 10, elapsed, 0.75f, rar.primaryRgb, rar.accentRgb, 8);
            }

            if (hovered) {
                String tipRank = curRank == 0
                        ? ("New · Max " + perk.maxRank)
                        : ("Rank " + curRank + " → " + nextRank + " / " + perk.maxRank);
                hoveredTooltip = new HoveredPerkTooltip(perk, nextRank, tipRank);
            }

            hitboxes.add(new HitRect(cardX, cardY, cardW, cardH, () -> {
                playUiClick(rar == SkillRarity.LEGENDARY || rar == SkillRarity.EPIC ? 1.35f : 1.15f);
                SynotaNetwork.sendToServer(new PickSkillOfferPacket(0, choiceIdx));
            }));
        }
    }

    // -------------------------------------------------------------------------
    // MODE B: BUILD OVERVIEW & LEVEL HISTORY (WITH PER-LEVEL REROLL)
    // -------------------------------------------------------------------------
    private void renderOverviewView(
            GuiGraphics gg,
            int x,
            int y,
            int w,
            int h,
            PlayerSkillData data,
            int mouseX,
            int mouseY,
            long now
    ) {
        int partyTier = ClientProgressState.getPartyTier();
        int tierCap = PlayerSkillData.getTierCap(partyTier);

        // 1. Category Tabs Row (Melee, Ranged, Magic, Defense, All)
        int tabX = x + 8;
        int tabY = y + 2;
        int tabH = 18;
        int tabGap = 4;
        int tabW = (w - 16 - tabGap * 4) / 5;

        for (SkillCategory cat : SkillCategory.values()) {
            boolean active = !showAllCategories && selectedCategory == cat;
            int pending = data.countPendingDraftsFor(cat);
            String label = cat.displayName + " " + data.getLevel(cat) + (pending > 0 ? " ★" : "");
            drawTabButton(gg, tabX, tabY, tabW, tabH, label, cat.primaryRgb, cat.accentRgb, active, mouseX, mouseY, () -> {
                playUiClick(1.05f);
                showAllCategories = false;
                selectedCategory = cat;
                scrollOffset = 0;
            });
            tabX += tabW + tabGap;
        }
        drawTabButton(gg, tabX, tabY, tabW, tabH, "All (" + data.getTotalLevels() + ")",
                FrontierTheme.BRASS_MID, FrontierTheme.BRASS_BRIGHT, showAllCategories, mouseX, mouseY, () -> {
                    playUiClick(1.05f);
                    showAllCategories = true;
                    historyView = false;
                    scrollOffset = 0;
                });

        // 2. Category XP Strip + Reroll / View Mode Box
        int stripY = tabY + tabH + 5;
        int leftW = (w - 22) * 63 / 100;
        int rightW = (w - 22) - leftW - 6;
        int stripH = 44;

        int boxX = x + 8;
        FrontierTheme.drawFrontierPanel(gg, boxX, stripY, leftW, stripH, 0.90f,
                showAllCategories ? FrontierTheme.BRASS_MID : selectedCategory.primaryRgb,
                showAllCategories ? FrontierTheme.BRASS_BRIGHT : selectedCategory.accentRgb,
                (now % 8000L) / 8000.0f, false);

        if (showAllCategories) {
            gg.drawString(this.font, "All Combat Builds", boxX + 8, stripY + 10, FrontierTheme.withAlpha(FrontierTheme.BRASS_BRIGHT, 1.0f), true);
            String summary = trimToWidth(
                    "Total Levels: " + data.getTotalLevels() + " · Unique Perks: " + data.getPerkRanksView().size(),
                    leftW - 16,
                    0.76f
            );
            gg.pose().pushPose();
            gg.pose().translate(boxX + 8, stripY + 25, 0.0f);
            gg.pose().scale(0.76f, 0.76f, 1.0f);
            gg.drawString(this.font, summary, 0, 0, FrontierTheme.withAlpha(FrontierTheme.TEXT_LIGHT, 0.95f), false);
            gg.pose().popPose();
        } else {
            int lvl = data.getLevel(selectedCategory);
            int curXp = data.getXp(selectedCategory);
            int reqXp = PlayerSkillData.xpRequiredForNextLevel(lvl);
            boolean atCap = lvl >= tierCap;
            int nextLeg = ((lvl / 5) + 1) * 5;
            PerkSubcategory aff = data.getLastUsedSubcategory(selectedCategory);

            gg.renderFakeItem(resolveIcon(selectedCategory.iconItemId), boxX + 6, stripY + 5);
            gg.drawString(this.font, selectedCategory.displayName + " Lv. " + lvl + " / " + tierCap, boxX + 26, stripY + 6,
                    FrontierTheme.withAlpha(selectedCategory.accentRgb, 1.0f), true);

            String xpRaw = atCap
                    ? (lvl >= PlayerSkillData.MAX_LEVEL_CAP ? "MAX LEVEL" : "TIER CAP · Unlock Next Tier")
                    : (curXp + " / " + reqXp + " XP · Legendary Lv." + Math.min(50, nextLeg));
            String xpText = trimToWidth(xpRaw, leftW - 34, 0.72f);
            gg.pose().pushPose();
            gg.pose().translate(boxX + 26, stripY + 17, 0.0f);
            gg.pose().scale(0.72f, 0.72f, 1.0f);
            gg.drawString(this.font, xpText, 0, 0, FrontierTheme.withAlpha(atCap ? FrontierTheme.DANGER_AMBER : FrontierTheme.TEXT_MUTED, 0.95f), false);
            gg.pose().popPose();

            int barX = boxX + 8;
            int barY = stripY + 28;
            int barW = leftW - 16;
            gg.fill(barX, barY, barX + barW, barY + 5, FrontierTheme.withAlpha(0x0B0E16, 0.95f));
            float frac = atCap ? 1.0f : FrontierTheme.clamp01(curXp / (float) Math.max(1, reqXp));
            int fillW = Math.round(barW * frac);
            if (fillW > 0) {
                gg.fillGradient(barX, barY, barX + fillW, barY + 5,
                        FrontierTheme.withAlpha(selectedCategory.primaryRgb, 0.95f),
                        FrontierTheme.withAlpha(selectedCategory.accentRgb, 0.95f));
            }

            String affRaw = aff != null
                    ? ("Focus: " + aff.displayName)
                    : selectedCategory.xpHint;
            String affText = trimToWidth(affRaw, leftW - 16, 0.68f);
            gg.pose().pushPose();
            gg.pose().translate(boxX + 8, stripY + 35, 0.0f);
            gg.pose().scale(0.68f, 0.68f, 1.0f);
            gg.drawString(this.font, affText, 0, 0, FrontierTheme.withAlpha(FrontierTheme.TEXT_MUTED, 0.88f), false);
            gg.pose().popPose();
        }

        // Right box: Reroll Points & Summary/History Toggle
        int rrX = boxX + leftW + 6;
        int rrPts = data.getRerollPoints();
        FrontierTheme.drawFrontierPanel(gg, rrX, stripY, rightW, stripH, 0.90f,
                rrPts > 0 ? SkillRarity.LEGENDARY.primaryRgb : FrontierTheme.BRASS_DARK,
                rrPts > 0 ? SkillRarity.LEGENDARY.accentRgb : FrontierTheme.BRASS_MID,
                (now % 7000L) / 7000.0f, false);

        gg.pose().pushPose();
        gg.pose().translate(rrX + 7, stripY + 5, 0.0f);
        gg.pose().scale(0.76f, 0.76f, 1.0f);
        gg.drawString(this.font, "REROLL POINTS: " + rrPts, 0, 0,
                FrontierTheme.withAlpha(rrPts > 0 ? 0xFFE37D : FrontierTheme.TEXT_MUTED, 1.0f), true);
        gg.pose().popPose();

        int btnW = (rightW - 18) / 2;
        drawActionPill(gg, rrX + 7, stripY + 20, btnW, 17, "Summary",
                !historyView ? FrontierTheme.BRASS_MID : 0x353E52,
                !historyView ? FrontierTheme.BRASS_BRIGHT : 0xB8C0D0,
                mouseX, mouseY, () -> {
                    playUiClick(1.05f);
                    historyView = false;
                    scrollOffset = 0;
                });
        drawActionPill(gg, rrX + 7 + btnW + 4, stripY + 20, btnW, 17,
                rrPts > 0 ? "Reroll Lv" : "History",
                historyView ? SkillRarity.LEGENDARY.primaryRgb : (rrPts > 0 ? 0x7A571E : 0x353E52),
                historyView ? SkillRarity.LEGENDARY.accentRgb : (rrPts > 0 ? 0xFFE37D : 0xB8C0D0),
                mouseX, mouseY, () -> {
                    playUiClick(1.1f);
                    showAllCategories = false;
                    historyView = true;
                    scrollOffset = 0;
                });

        // 3. Main Scrollable List (Summary Perks OR Per-Level Reroll History)
        int listX = x + 8;
        int listY = stripY + stripH + 6;
        int listW = w - 16;
        int listH = (y + h) - listY - 6;

        gg.fill(listX, listY, listX + listW, listY + listH, FrontierTheme.withAlpha(0x090C13, 0.82f));
        gg.fill(listX, listY, listX + listW, listY + 1, FrontierTheme.withAlpha(FrontierTheme.BRASS_DARK, 0.75f));

        if (historyView && !showAllCategories) {
            renderLevelHistoryList(gg, listX, listY, listW, listH, data, mouseX, mouseY);
        } else {
            renderSummaryPerkList(gg, listX, listY, listW, listH, data, mouseX, mouseY);
        }
    }

    private void renderLevelHistoryList(GuiGraphics gg, int listX, int listY, int listW, int listH, PlayerSkillData data, int mouseX, int mouseY) {
        List<PlayerSkillData.LevelChoice> history = data.getLevelHistory(selectedCategory);
        if (history.isEmpty()) {
            maxScroll = 0;
            scrollOffset = 0;
            String msg = "No claimed level perks in " + selectedCategory.displayName + " yet. Claim a draft to see its level history here.";
            List<FormattedCharSequence> lines = this.font.split(Component.literal(msg), listW - 36);
            int cy = listY + listH / 2 - lines.size() * 5;
            for (int i = 0; i < lines.size(); i++) {
                gg.drawCenteredString(this.font, lines.get(i), listX + listW / 2, cy + i * 11, FrontierTheme.withAlpha(FrontierTheme.TEXT_MUTED, 0.92f));
            }
            return;
        }

        int rowH = 26;
        int rowGap = 4;
        int contentH = history.size() * (rowH + rowGap) + 8;
        maxScroll = Math.max(0, contentH - listH);
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));

        int rrPts = data.getRerollPoints();
        gg.enableScissor(listX + 1, listY + 1, listX + listW - 1, listY + listH - 1);
        for (int i = 0; i < history.size(); i++) {
            PlayerSkillData.LevelChoice entry = history.get(i);
            SkillPerk perk = SkillRegistry.get(entry.perkId());
            if (perk == null) continue;

            int ry = listY + 5 + i * (rowH + rowGap) - scrollOffset;
            if (ry + rowH < listY || ry > listY + listH) continue;

            int rx = listX + 6;
            int rw = listW - 16;
            SkillRarity rar = perk.rarity;
            boolean legSlot = SkillRegistry.isGuaranteedLegendaryLevel(entry.level());
            boolean inListBounds = mouseX >= listX && mouseX < listX + listW && mouseY >= listY && mouseY < listY + listH;
            boolean rowHovered = inListBounds && mouseX >= rx && mouseX < rx + rw && mouseY >= ry && mouseY < ry + rowH;

            gg.fill(rx, ry, rx + rw, ry + rowH, FrontierTheme.withAlpha(rowHovered ? 0x1A2133 : 0x131824, 0.94f));
            gg.fill(rx, ry, rx + 2, ry + rowH, FrontierTheme.withAlpha(rowHovered ? rar.accentRgb : rar.primaryRgb, 0.95f));
            gg.fill(rx, ry, rx + rw, ry + 1, FrontierTheme.withAlpha(rowHovered ? rar.accentRgb : rar.primaryRgb, rowHovered ? 0.72f : 0.42f));
            gg.fill(rx, ry + rowH - 1, rx + rw, ry + rowH, FrontierTheme.withAlpha(rowHovered ? rar.accentRgb : rar.primaryRgb, rowHovered ? 0.60f : 0.30f));
            gg.fill(rx + rw - 1, ry, rx + rw, ry + rowH, FrontierTheme.withAlpha(rowHovered ? rar.accentRgb : rar.primaryRgb, rowHovered ? 0.65f : 0.38f));

            // Level pill ("Lv. 5 ★" or "Lv. 3")
            String lvLbl = "Lv." + entry.level() + (legSlot ? " ★" : "");
            gg.pose().pushPose();
            gg.pose().translate(rx + 6, ry + 9, 0.0f);
            gg.pose().scale(0.80f, 0.80f, 1.0f);
            gg.drawString(this.font, lvLbl, 0, 0, FrontierTheme.withAlpha(legSlot ? 0xFFE37D : FrontierTheme.TEXT_LIGHT, 1.0f), true);
            gg.pose().popPose();

            gg.renderFakeItem(resolveIcon(perk.iconItemId), rx + 40, ry + 5);

            String title = trimToWidth(perk.name + "  [" + rar.displayName + " · " + perk.subcategory.displayName + "]", rw - 120, 0.78f);
            gg.pose().pushPose();
            gg.pose().translate(rx + 60, ry + 4, 0.0f);
            gg.pose().scale(0.78f, 0.78f, 1.0f);
            gg.drawString(this.font, title, 0, 0, FrontierTheme.withAlpha(rar.accentRgb, 1.0f), true);
            gg.pose().popPose();

            int maxDescW = Math.round((rw - 126) / 0.70f);
            List<FormattedCharSequence> dLines = this.font.split(Component.literal(perk.describeForRank(1)), maxDescW);
            if (!dLines.isEmpty()) {
                gg.pose().pushPose();
                gg.pose().translate(rx + 60, ry + 15, 0.0f);
                gg.pose().scale(0.70f, 0.70f, 1.0f);
                gg.drawString(this.font, dLines.get(0), 0, 0, FrontierTheme.withAlpha(FrontierTheme.TEXT_MUTED, 0.92f), false);
                gg.pose().popPose();
            }

            if (rowHovered) {
                int totalRank = Math.max(1, data.getPerkRank(perk.id));
                hoveredTooltip = new HoveredPerkTooltip(
                        perk,
                        totalRank,
                        "Lv." + entry.level() + " Pick · Stacks: " + totalRank + " / " + perk.maxRank
                );
            }

            // [Reroll] button on right
            int bx = rx + rw - 54;
            int by = ry + 5;
            boolean alreadyQueued = data.hasPendingRerollFor(selectedCategory, entry.level());
            boolean canReroll = rrPts > 0 && !alreadyQueued;
            boolean visible = by >= listY && by + 16 <= listY + listH;
            boolean hover = visible && canReroll && mouseX >= bx && mouseX < bx + 50 && mouseY >= by && mouseY < by + 16;

            int bgCol = alreadyQueued ? 0x2F3B2E : (canReroll ? (hover ? SkillRarity.LEGENDARY.primaryRgb : 0x5A3F15) : 0x1D2230);
            int txtCol = alreadyQueued ? 0x9CF5BD : (canReroll ? 0xFFF2B2 : 0x6A7285);
            gg.fill(bx, by, bx + 50, by + 16, FrontierTheme.withAlpha(bgCol, 0.92f));
            gg.fill(bx, by, bx + 50, by + 1, FrontierTheme.withAlpha(canReroll ? SkillRarity.LEGENDARY.accentRgb : 0x353E52, 0.85f));
            gg.pose().pushPose();
            gg.pose().translate(bx + 25.0f, by + 4.8f, 0.0f);
            gg.pose().scale(0.74f, 0.74f, 1.0f);
            gg.drawCenteredString(this.font, alreadyQueued ? "Queued" : "Reroll", 0, 0, FrontierTheme.withAlpha(txtCol, 1.0f));
            gg.pose().popPose();

            if (visible && canReroll) {
                final int lvlToReroll = entry.level();
                final SkillCategory catToReroll = selectedCategory;
                hitboxes.add(new HitRect(bx, by, 50, 16, () -> {
                    playUiClick(1.25f);
                    SynotaNetwork.sendToServer(new RerollLevelPacket(catToReroll, lvlToReroll));
                    draftMode = true;
                }));
            }
        }
        gg.disableScissor();
        drawScrollbar(gg, listX, listY, listW, listH, contentH);
    }

    private void renderSummaryPerkList(GuiGraphics gg, int listX, int listY, int listW, int listH, PlayerSkillData data, int mouseX, int mouseY) {
        List<SkillPerk> unlocked = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : data.getPerkRanksView().entrySet()) {
            if (entry.getValue() <= 0) continue;
            SkillPerk p = SkillRegistry.get(entry.getKey());
            if (p == null) continue;
            if (showAllCategories || p.category == selectedCategory) {
                unlocked.add(p);
            }
        }
        unlocked.sort(Comparator.<SkillPerk>comparingInt(p -> -p.rarity.ordinal()).thenComparing(p -> p.name));

        if (unlocked.isEmpty()) {
            maxScroll = 0;
            scrollOffset = 0;
            String emptyMsg = data.hasPendingDrafts()
                    ? "You have pending level-up drafts ready! Click 'Draft' above to choose upgrades."
                    : (showAllCategories
                    ? "No combat perks unlocked yet. Fight mobs, cast spells, shoot projectiles, or block hits to level up."
                    : ("No " + selectedCategory.displayName + " perks yet. Train with " + selectedCategory.xpHint.toLowerCase(Locale.ROOT) + "."));
            List<FormattedCharSequence> lines = this.font.split(Component.literal(emptyMsg), listW - 36);
            int cy = listY + listH / 2 - lines.size() * 5;
            for (int i = 0; i < lines.size(); i++) {
                gg.drawCenteredString(this.font, lines.get(i), listX + listW / 2, cy + i * 11, FrontierTheme.withAlpha(FrontierTheme.TEXT_MUTED, 0.92f));
            }
            return;
        }

        int rowH = 34;
        int rowGap = 4;
        int cols = 2;
        int colW = (listW - 14 - rowGap) / cols;
        int rows = (unlocked.size() + cols - 1) / cols;
        int contentH = rows * (rowH + rowGap) + 8;
        maxScroll = Math.max(0, contentH - listH);
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));

        boolean inListBounds = mouseX >= listX && mouseX < listX + listW && mouseY >= listY && mouseY < listY + listH;
        gg.enableScissor(listX + 1, listY + 1, listX + listW - 1, listY + listH - 1);
        for (int i = 0; i < unlocked.size(); i++) {
            SkillPerk perk = unlocked.get(i);
            int rank = data.getPerkRank(perk.id);
            int col = i % cols;
            int row = i / cols;
            int rx = listX + 5 + col * (colW + rowGap);
            int ry = listY + 5 + row * (rowH + rowGap) - scrollOffset;
            if (ry + rowH < listY || ry > listY + listH) continue;

            SkillRarity rar = perk.rarity;
            boolean cardHovered = inListBounds && mouseX >= rx && mouseX < rx + colW && mouseY >= ry && mouseY < ry + rowH;
            gg.fill(rx, ry, rx + colW, ry + rowH, FrontierTheme.withAlpha(cardHovered ? 0x1B2234 : 0x131824, 0.94f));
            gg.fill(rx, ry, rx + 2, ry + rowH, FrontierTheme.withAlpha(cardHovered ? rar.accentRgb : rar.primaryRgb, 0.95f));
            gg.fill(rx, ry, rx + colW, ry + 1, FrontierTheme.withAlpha(cardHovered ? rar.accentRgb : rar.primaryRgb, cardHovered ? 0.75f : 0.45f));
            gg.fill(rx, ry + rowH - 1, rx + colW, ry + rowH, FrontierTheme.withAlpha(cardHovered ? rar.accentRgb : rar.primaryRgb, cardHovered ? 0.60f : 0.30f));
            gg.fill(rx + colW - 1, ry, rx + colW, ry + rowH, FrontierTheme.withAlpha(cardHovered ? rar.accentRgb : rar.primaryRgb, cardHovered ? 0.65f : 0.38f));

            gg.renderFakeItem(resolveIcon(perk.iconItemId), rx + 5, ry + 9);

            String title = trimToWidth(perk.name + "  x" + rank, colW - 30, 0.80f);
            gg.pose().pushPose();
            gg.pose().translate(rx + 25, ry + 4, 0.0f);
            gg.pose().scale(0.80f, 0.80f, 1.0f);
            gg.drawString(this.font, title, 0, 0, FrontierTheme.withAlpha(rar.accentRgb, 1.0f), true);
            gg.pose().popPose();

            int maxDescW = Math.round((colW - 30) / 0.70f);
            List<FormattedCharSequence> dLines = this.font.split(Component.literal(perk.describeForRank(rank)), maxDescW);
            for (int ln = 0; ln < Math.min(2, dLines.size()); ln++) {
                gg.pose().pushPose();
                gg.pose().translate(rx + 25, ry + 14 + ln * 8, 0.0f);
                gg.pose().scale(0.70f, 0.70f, 1.0f);
                gg.drawString(this.font, dLines.get(ln), 0, 0, FrontierTheme.withAlpha(FrontierTheme.TEXT_MUTED, 0.94f), false);
                gg.pose().popPose();
            }

            if (cardHovered) {
                hoveredTooltip = new HoveredPerkTooltip(perk, rank, "Stacks: " + rank + " / " + perk.maxRank);
            }
        }
        gg.disableScissor();
        drawScrollbar(gg, listX, listY, listW, listH, contentH);
    }

    private void renderPerkTooltip(GuiGraphics gg, HoveredPerkTooltip tip, int mouseX, int mouseY) {
        SkillPerk perk = tip.perk();
        SkillRarity rar = perk.rarity;
        List<FormattedCharSequence> lines = new ArrayList<>();

        String namePrefix = rar == SkillRarity.LEGENDARY ? "★ " : "";
        Component titleLine = Component.literal(namePrefix + perk.name)
                .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(rar.accentRgb)).withBold(true));
        Component metaLine = Component.literal(rar.displayName + " · " + perk.subcategory.displayName + " · " + tip.rankLabel())
                .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(rar.primaryRgb)));
        Component descLine = Component.literal(perk.describeForRank(tip.displayRank()))
                .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(FrontierTheme.TEXT_LIGHT)));

        int maxTooltipW = 210;
        lines.addAll(this.font.split(titleLine, maxTooltipW));
        lines.addAll(this.font.split(metaLine, maxTooltipW));
        lines.addAll(this.font.split(descLine, maxTooltipW));

        gg.renderTooltip(this.font, lines, mouseX, mouseY);
    }

    private String trimToWidth(String text, int maxPx, float scale) {
        if (text == null || text.isEmpty()) return "";
        if (Math.round(this.font.width(text) * scale) <= maxPx) return text;
        int ellipsisW = Math.round(this.font.width("…") * scale);
        int budget = Math.max(12, Math.round((maxPx - ellipsisW) / scale));
        return this.font.plainSubstrByWidth(text, budget) + "…";
    }

    private void drawScrollbar(GuiGraphics gg, int listX, int listY, int listW, int listH, int contentH) {
        if (maxScroll <= 0) return;
        int barX = listX + listW - 4;
        int trackH = listH - 8;
        int thumbH = Math.max(16, Math.round(trackH * (listH / (float) contentH)));
        int thumbY = listY + 4 + Math.round((trackH - thumbH) * (scrollOffset / (float) maxScroll));
        gg.fill(barX, listY + 4, barX + 2, listY + listH - 4, FrontierTheme.withAlpha(0x283042, 0.7f));
        gg.fill(barX, thumbY, barX + 2, thumbY + thumbH, FrontierTheme.withAlpha(FrontierTheme.BRASS_BRIGHT, 0.9f));
    }

    private void drawTabButton(
            GuiGraphics gg, int x, int y, int w, int h, String label,
            int primaryRgb, int accentRgb, boolean selected, int mouseX, int mouseY, Runnable onClick
    ) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        int bg = selected ? primaryRgb : (hover ? 0x252D3F : 0x141925);
        float bgAlpha = selected ? 0.34f : 0.90f;
        gg.fill(x, y, x + w, y + h, FrontierTheme.withAlpha(bg, bgAlpha));
        int border = selected ? accentRgb : (hover ? primaryRgb : 0x353E52);
        gg.fill(x, y, x + w, y + 1, FrontierTheme.withAlpha(border, 0.9f));
        gg.fill(x, y + h - 1, x + w, y + h, FrontierTheme.withAlpha(border, 0.9f));
        gg.fill(x, y, x + 1, y + h, FrontierTheme.withAlpha(border, 0.9f));
        gg.fill(x + w - 1, y, x + w, y + h, FrontierTheme.withAlpha(border, 0.9f));

        gg.pose().pushPose();
        gg.pose().translate(x + w / 2.0f, y + 5.5f, 0.0f);
        gg.pose().scale(0.80f, 0.80f, 1.0f);
        gg.drawCenteredString(this.font, label, 0, 0, FrontierTheme.withAlpha(selected ? 0xFFFFFF : accentRgb, 1.0f));
        gg.pose().popPose();

        hitboxes.add(new HitRect(x, y, w, h, onClick));
    }

    private void drawActionPill(
            GuiGraphics gg, int x, int y, int w, int h, String label,
            int primaryRgb, int accentRgb, int mouseX, int mouseY, Runnable onClick
    ) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        gg.fill(x, y, x + w, y + h, FrontierTheme.withAlpha(hover ? primaryRgb : 0x161B28, hover ? 0.55f : 0.92f));
        int border = hover ? accentRgb : primaryRgb;
        gg.fill(x, y, x + w, y + 1, FrontierTheme.withAlpha(border, 0.9f));
        gg.fill(x, y + h - 1, x + w, y + h, FrontierTheme.withAlpha(border, 0.9f));
        gg.fill(x, y, x + 1, y + h, FrontierTheme.withAlpha(border, 0.9f));
        gg.fill(x + w - 1, y, x + w, y + h, FrontierTheme.withAlpha(border, 0.9f));

        gg.pose().pushPose();
        gg.pose().translate(x + w / 2.0f, y + 4.8f, 0.0f);
        gg.pose().scale(0.76f, 0.76f, 1.0f);
        gg.drawCenteredString(this.font, label, 0, 0, FrontierTheme.withAlpha(hover ? 0xFFFFFF : accentRgb, 1.0f));
        gg.pose().popPose();

        hitboxes.add(new HitRect(x, y, w, h, onClick));
    }

    private ItemStack resolveIcon(String itemId) {
        return iconCache.computeIfAbsent(itemId, id -> {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            Item item = rl != null ? BuiltInRegistries.ITEM.get(rl) : Items.AIR;
            return item != Items.AIR ? new ItemStack(item) : new ItemStack(Items.NETHER_STAR);
        });
    }
}
