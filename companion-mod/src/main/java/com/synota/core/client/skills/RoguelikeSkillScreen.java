package com.synota.core.client.skills;

import com.synota.core.client.ClientProgressState;
import com.synota.core.client.FrontierTheme;
import com.synota.core.config.SynotaConfig;
import com.synota.core.network.EquipActiveSkillPacket;
import com.synota.core.network.PickSkillOfferPacket;
import com.synota.core.network.SynotaNetwork;
import com.synota.core.progression.FrontierTier;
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
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Synota Frontier Roguelike Combat Mastery Screen (opened with K).
 * Supports two seamless modes:
 * 1. Pending 3-Card Roguelike Draft: presents 3 rarity-rolled upgrade cards (or 3 Mythic Major
 *    Abilities every 5 levels) with animated metallic rarity borders, icons, rank deltas, and instant claim.
 * 2. Build Overview & Active Loadout: displays all 4 combat categories (Melee, Ranged, Magic, Armor)
 *    with per-tier level caps, XP progress bars, unlocked perks & stacks, Active Ability Slot 1/2
 *    assignment, a 1-click Life Skills (Pufferfish) shortcut, and an Auto-Popup toggle.
 */
public final class RoguelikeSkillScreen extends Screen {
    private boolean draftMode;
    private SkillCategory selectedCategory = SkillCategory.MELEE;
    private boolean showAllCategories = false;
    private int scrollOffset = 0;
    private int maxScroll = 0;
    private final long openedMs;
    private final Map<String, ItemStack> iconCache = new HashMap<>();

    // Click hitboxes recomputed cleanly during render for 100% scale-safe hit detection
    private final List<HitRect> hitboxes = new ArrayList<>();

    private record HitRect(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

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
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (!draftMode && maxScroll > 0) {
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) Math.round(delta * 22.0)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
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
        long now = Util.getMillis();
        float elapsed = (now - openedMs) / 1000.0f;
        float intro = FrontierTheme.easeOutCubic(elapsed / 0.28f);

        PlayerSkillData data = ClientSkillState.getData();
        if (draftMode && !data.hasPendingDrafts()) {
            draftMode = false;
        }

        // Deep obsidian atmospheric backdrop
        gg.fillGradient(0, 0, this.width, this.height, FrontierTheme.withAlpha(0x06080E, 0.84f), FrontierTheme.withAlpha(0x0D111C, 0.90f));

        int frameW = Math.min(this.width - 20, 444);
        int frameH = Math.min(this.height - 18, 286);
        int fx = (this.width - frameW) / 2;
        int fy = (this.height - frameH) / 2;

        SkillCategory themeCat = draftMode && data.hasPendingDrafts()
                ? data.peekNextDraft().category()
                : selectedCategory;

        FrontierTheme.drawFrontierPanel(gg, fx, fy, frameW, frameH, 0.96f, themeCat.primaryRgb, themeCat.accentRgb, (now % 9000L) / 9000.0f, false);

        renderHeaderBar(gg, fx, fy, frameW, data, mouseX, mouseY, now);

        if (draftMode && data.hasPendingDrafts()) {
            renderDraftView(gg, fx, fy + 34, frameW, frameH - 38, data, mouseX, mouseY, elapsed, intro, now);
        } else {
            renderOverviewView(gg, fx, fy + 34, frameW, frameH - 38, data, mouseX, mouseY, now);
        }

        super.render(gg, mouseX, mouseY, partialTick);
    }

    // -------------------------------------------------------------------------
    // TOP HEADER BAR
    // -------------------------------------------------------------------------
    private void renderHeaderBar(GuiGraphics gg, int fx, int fy, int frameW, PlayerSkillData data, int mouseX, int mouseY, long now) {
        int partyTier = ClientProgressState.getPartyTier();
        FrontierTier ft = FrontierTier.byLevel(partyTier);
        int tierCap = PlayerSkillData.getTierCap(partyTier);

        // Title + Tier Cap
        gg.drawString(this.font, "COMBAT MASTERY", fx + 10, fy + 8, FrontierTheme.withAlpha(FrontierTheme.BRASS_BRIGHT, 1.0f), true);
        String capText = "Tier " + ft.roman + " Cap: Lv." + tierCap + "/track";
        gg.pose().pushPose();
        gg.pose().translate(fx + 10, fy + 19, 0.0f);
        gg.pose().scale(0.76f, 0.76f, 1.0f);
        gg.drawString(this.font, capText, 0, 0, FrontierTheme.withAlpha(FrontierTheme.TEXT_MUTED, 0.95f), false);
        gg.pose().popPose();

        // Right-side utility buttons: [Close X], [Life Skills], [Auto-Popup: OFF/ON], [Pending Drafts / View Build]
        int cursorX = fx + frameW - 8;

        // Close button
        int closeW = 16;
        cursorX -= closeW;
        drawActionPill(gg, cursorX, fy + 7, closeW, 16, "X", 0x994040, 0xFFB0B0, mouseX, mouseY, () -> {
            playUiClick(0.95f);
            this.onClose();
        });
        cursorX -= 4;

        // Life Skills (Pufferfish Mining/Farming/Exploration)
        String lifeLbl = "Life Skills";
        int lifeW = Math.round(this.font.width(lifeLbl) * 0.78f) + 12;
        cursorX -= lifeW;
        drawActionPill(gg, cursorX, fy + 7, lifeW, 16, lifeLbl, 0x3D8A66, 0x9EFFD0, mouseX, mouseY, () -> {
            playUiClick(1.1f);
            this.onClose();
            SkillKeyBindings.openPufferfishLifeSkills();
        });
        cursorX -= 4;

        // Auto-Popup toggle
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

        // Toggle between Pending Draft & Build Overview when drafts exist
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

        // Subtle divider line below header
        gg.fill(fx + 6, fy + 30, fx + frameW - 6, fy + 31, FrontierTheme.withAlpha(FrontierTheme.BRASS_MID, 0.45f));
    }

    // -------------------------------------------------------------------------
    // MODE A: 3-CARD ROGUELIKE DRAFT VIEW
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
        boolean mythic = draft.mythic();
        int cx = x + w / 2;

        if (mythic) {
            FrontierTheme.drawFloatingMotes(gg, cx, y + h / 2, w / 2 - 20, h / 2 - 16, elapsed, 0.55f, SkillRarity.MYTHIC.primaryRgb, SkillRarity.MYTHIC.accentRgb, 18);
        }

        String bannerTitle = mythic
                ? (cat.displayName.toUpperCase() + " LEVEL " + draft.levelReached() + " — MYTHIC ABILITY DRAFT")
                : (cat.displayName.toUpperCase() + " LEVEL " + draft.levelReached() + " — CHOOSE AN UPGRADE");
        int titleCol = mythic ? SkillRarity.MYTHIC.accentRgb : cat.accentRgb;
        gg.drawCenteredString(this.font, bannerTitle, cx, y + 4, FrontierTheme.withAlpha(titleCol, 1.0f));

        String queueSub = data.getPendingDrafts().size() > 1
                ? ("Pending Draft 1 of " + data.getPendingDrafts().size() + " · Click a card to claim")
                : (mythic ? "Every 5 levels unlocks a major active ability or capstone" : "Pick 1 of 3 rolled upgrades");
        gg.pose().pushPose();
        gg.pose().translate(cx, y + 16, 0.0f);
        gg.pose().scale(0.80f, 0.80f, 1.0f);
        gg.drawCenteredString(this.font, queueSub, 0, 0, FrontierTheme.withAlpha(FrontierTheme.TEXT_MUTED, 0.95f));
        gg.pose().popPose();

        List<String> offers = draft.offerIds();
        int count = Math.min(3, offers.size());
        int gap = 10;
        int cardW = Math.min(132, (w - 24 - gap * (count - 1)) / Math.max(1, count));
        int cardH = Math.min(198, h - 38);
        int totalW = cardW * count + gap * (count - 1);
        int startX = x + (w - totalW) / 2;
        int baseCardY = y + 30 + Math.max(0, (h - 36 - cardH) / 2);

        for (int i = 0; i < count; i++) {
            final int choiceIdx = i;
            SkillPerk perk = SkillRegistry.get(offers.get(i));
            if (perk == null) continue;

            int cardX = startX + i * (cardW + gap);
            boolean hovered = mouseX >= cardX && mouseX < cardX + cardW && mouseY >= baseCardY && mouseY < baseCardY + cardH;
            int liftY = hovered ? -4 : 0;
            int cardY = baseCardY + liftY + Math.round((1.0f - intro) * (12 + i * 5));

            SkillRarity rar = perk.rarity;
            int curRank = data.getPerkRank(perk.id);
            int nextRank = Math.min(perk.maxRank, curRank + 1);

            int borderPrimary = hovered ? FrontierTheme.lerpRgb(rar.primaryRgb, 0xFFFFFF, 0.25f) : rar.primaryRgb;
            int borderAccent = hovered ? FrontierTheme.lerpRgb(rar.accentRgb, 0xFFFFFF, 0.35f) : rar.accentRgb;

            // Soft rarity glow behind hovered / legendary / mythic cards
            if (hovered || rar.hasMotes) {
                int glowPad = hovered ? 3 : 2;
                gg.fill(cardX - glowPad, cardY - glowPad, cardX + cardW + glowPad, cardY + cardH + glowPad,
                        FrontierTheme.withAlpha(rar.primaryRgb, hovered ? 0.30f : 0.14f));
            }

            float shimmer = ((now % (rar.hasMotes ? 2800L : 5200L)) / (float) (rar.hasMotes ? 2800L : 5200L)) + i * 0.27f;
            FrontierTheme.drawFrontierPanel(gg, cardX, cardY, cardW, cardH, 0.98f, borderPrimary, borderAccent, shimmer, false);

            // Rarity header ribbon
            gg.fillGradient(cardX + 2, cardY + 2, cardX + cardW - 2, cardY + 18,
                    FrontierTheme.withAlpha(rar.primaryRgb, 0.36f),
                    FrontierTheme.withAlpha(rar.primaryRgb, 0.10f));
            String rarityLabel = perk.activeAbility
                    ? ("★ " + rar.displayName.toUpperCase() + " ACTIVE")
                    : rar.displayName.toUpperCase();
            gg.pose().pushPose();
            gg.pose().translate(cardX + cardW / 2.0f, cardY + 6.5f, 0.0f);
            gg.pose().scale(0.76f, 0.76f, 1.0f);
            gg.drawCenteredString(this.font, rarityLabel, 0, 0, FrontierTheme.withAlpha(rar.accentRgb, 1.0f));
            gg.pose().popPose();

            // Item icon medallion
            int iconBoxX = cardX + cardW / 2 - 12;
            int iconBoxY = cardY + 24;
            gg.fill(iconBoxX, iconBoxY, iconBoxX + 24, iconBoxY + 24, FrontierTheme.withAlpha(0x0B0E16, 0.92f));
            gg.fill(iconBoxX, iconBoxY, iconBoxX + 24, iconBoxY + 1, FrontierTheme.withAlpha(rar.primaryRgb, 0.7f));
            gg.fill(iconBoxX, iconBoxY + 23, iconBoxX + 24, iconBoxY + 24, FrontierTheme.withAlpha(rar.primaryRgb, 0.7f));
            gg.fill(iconBoxX, iconBoxY, iconBoxX + 1, iconBoxY + 24, FrontierTheme.withAlpha(rar.primaryRgb, 0.7f));
            gg.fill(iconBoxX + 23, iconBoxY, iconBoxX + 24, iconBoxY + 24, FrontierTheme.withAlpha(rar.primaryRgb, 0.7f));
            gg.renderFakeItem(resolveIcon(perk.iconItemId), iconBoxX + 4, iconBoxY + 4);

            // Perk title (wrapped cleanly to 2 lines max)
            List<FormattedCharSequence> nameLines = this.font.split(Component.literal(perk.name), cardW - 12);
            int nameY = cardY + 54;
            for (int ln = 0; ln < Math.min(2, nameLines.size()); ln++) {
                gg.drawCenteredString(this.font, nameLines.get(ln), cardX + cardW / 2, nameY + ln * 10, FrontierTheme.withAlpha(FrontierTheme.TEXT_LIGHT, 1.0f));
            }

            // Rank pill ("NEW" or "Rank 1 -> 2")
            String rankText = curRank == 0
                    ? ("NEW · Max " + perk.maxRank)
                    : ("Rank " + curRank + " → " + nextRank + " / " + perk.maxRank);
            if (perk.activeAbility) {
                rankText += " · " + perk.cooldownSecondsForRank(nextRank) + "s CD";
            }
            int rankY = nameY + Math.min(2, nameLines.size()) * 10 + 3;
            gg.pose().pushPose();
            gg.pose().translate(cardX + cardW / 2.0f, rankY, 0.0f);
            gg.pose().scale(0.72f, 0.72f, 1.0f);
            gg.drawCenteredString(this.font, rankText, 0, 0, FrontierTheme.withAlpha(rar.accentRgb, 0.95f));
            gg.pose().popPose();

            // Divider
            gg.fill(cardX + 10, rankY + 10, cardX + cardW - 10, rankY + 11, FrontierTheme.withAlpha(rar.primaryRgb, 0.35f));

            // Description wrapped inside card
            int descTop = rankY + 15;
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

            // Bottom Claim CTA bar
            int btnY = cardY + cardH - 18;
            gg.fill(cardX + 4, btnY, cardX + cardW - 4, cardY + cardH - 4,
                    FrontierTheme.withAlpha(hovered ? rar.primaryRgb : 0x1E2534, hovered ? 0.85f : 0.85f));
            gg.pose().pushPose();
            gg.pose().translate(cardX + cardW / 2.0f, btnY + 3.5f, 0.0f);
            gg.pose().scale(0.78f, 0.78f, 1.0f);
            gg.drawCenteredString(this.font, hovered ? "CLICK TO CLAIM" : "SELECT", 0, 0,
                    FrontierTheme.withAlpha(hovered ? 0xFFFFFF : rar.accentRgb, 1.0f));
            gg.pose().popPose();

            if (rar.hasMotes && hovered) {
                FrontierTheme.drawFloatingMotes(gg, cardX + cardW / 2, cardY + cardH / 2, cardW / 2 - 6, cardH / 2 - 10, elapsed, 0.75f, rar.primaryRgb, rar.accentRgb, 8);
            }

            hitboxes.add(new HitRect(cardX, cardY, cardW, cardH, () -> {
                playUiClick(rar == SkillRarity.MYTHIC || rar == SkillRarity.LEGENDARY ? 1.35f : 1.15f);
                SynotaNetwork.sendToServer(new PickSkillOfferPacket(0, choiceIdx));
            }));
        }
    }

    // -------------------------------------------------------------------------
    // MODE B: BUILD OVERVIEW, XP BARS & ACTIVE ABILITY LOADOUT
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

        // 1. Category Tabs Row (Melee, Ranged, Magic, Armor, All)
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
                    scrollOffset = 0;
                });

        // 2. Category XP & Tier Cap Bar + Active Ability Loadout Bar
        int stripY = tabY + tabH + 5;
        int leftW = (w - 22) * 58 / 100;
        int rightW = (w - 22) - leftW - 6;
        int stripH = 44;

        // Left box: Category XP progress
        int boxX = x + 8;
        FrontierTheme.drawFrontierPanel(gg, boxX, stripY, leftW, stripH, 0.90f,
                showAllCategories ? FrontierTheme.BRASS_MID : selectedCategory.primaryRgb,
                showAllCategories ? FrontierTheme.BRASS_BRIGHT : selectedCategory.accentRgb,
                (now % 8000L) / 8000.0f, false);

        if (showAllCategories) {
            gg.drawString(this.font, "All Combat Builds", boxX + 8, stripY + 6, FrontierTheme.withAlpha(FrontierTheme.BRASS_BRIGHT, 1.0f), true);
            String summary = "Total Levels: " + data.getTotalLevels() + " · Unique Perks: " + data.getPerkRanksView().size();
            gg.pose().pushPose();
            gg.pose().translate(boxX + 8, stripY + 19, 0.0f);
            gg.pose().scale(0.78f, 0.78f, 1.0f);
            gg.drawString(this.font, summary, 0, 0, FrontierTheme.withAlpha(FrontierTheme.TEXT_LIGHT, 0.95f), false);
            gg.drawString(this.font, "Every 5 levels in a track unlocks a Mythic Ability draft.", 0, 13, FrontierTheme.withAlpha(FrontierTheme.TEXT_MUTED, 0.92f), false);
            gg.pose().popPose();
        } else {
            int lvl = data.getLevel(selectedCategory);
            int curXp = data.getXp(selectedCategory);
            int reqXp = PlayerSkillData.xpRequiredForNextLevel(lvl);
            boolean atCap = lvl >= tierCap;
            int nextMythic = ((lvl / 5) + 1) * 5;

            gg.renderFakeItem(resolveIcon(selectedCategory.iconItemId), boxX + 6, stripY + 5);
            gg.drawString(this.font, selectedCategory.displayName + " Lv. " + lvl + " / " + tierCap, boxX + 26, stripY + 6,
                    FrontierTheme.withAlpha(selectedCategory.accentRgb, 1.0f), true);

            String xpText = atCap
                    ? (lvl >= PlayerSkillData.MAX_LEVEL_CAP ? "MAX LEVEL" : "TIER CAP · Unlock Next Tier")
                    : (curXp + " / " + reqXp + " XP · Mythic at Lv." + Math.min(50, nextMythic));
            gg.pose().pushPose();
            gg.pose().translate(boxX + 26, stripY + 17, 0.0f);
            gg.pose().scale(0.74f, 0.74f, 1.0f);
            gg.drawString(this.font, xpText, 0, 0, FrontierTheme.withAlpha(atCap ? FrontierTheme.DANGER_AMBER : FrontierTheme.TEXT_MUTED, 0.95f), false);
            gg.pose().popPose();

            // XP Progress bar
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

            gg.pose().pushPose();
            gg.pose().translate(boxX + 8, stripY + 35, 0.0f);
            gg.pose().scale(0.68f, 0.68f, 1.0f);
            gg.drawString(this.font, selectedCategory.xpHint, 0, 0, FrontierTheme.withAlpha(FrontierTheme.TEXT_MUTED, 0.85f), false);
            gg.pose().popPose();
        }

        // Right box: Active Loadout Slots [Z] & [C]
        int actX = boxX + leftW + 6;
        FrontierTheme.drawFrontierPanel(gg, actX, stripY, rightW, stripH, 0.90f, SkillRarity.MYTHIC.primaryRgb, SkillRarity.MYTHIC.accentRgb, (now % 7000L) / 7000.0f, false);
        gg.pose().pushPose();
        gg.pose().translate(actX + 7, stripY + 5, 0.0f);
        gg.pose().scale(0.76f, 0.76f, 1.0f);
        gg.drawString(this.font, "EQUIPPED ACTIVES (2 SLOTS)", 0, 0, FrontierTheme.withAlpha(SkillRarity.MYTHIC.accentRgb, 0.98f), true);
        gg.pose().popPose();

        int slotW = (rightW - 18) / 2;
        for (int s = 0; s < PlayerSkillData.ACTIVE_SLOTS; s++) {
            int sx = actX + 7 + s * (slotW + 4);
            int sy = stripY + 15;
            String eqId = data.getEquippedActive(s);
            SkillPerk eqPerk = SkillRegistry.get(eqId);
            String keyLbl = SkillKeyBindings.shortKeyLabel(s == 0 ? SkillKeyBindings.ACTIVE_SKILL_1 : SkillKeyBindings.ACTIVE_SKILL_2);

            gg.fill(sx, sy, sx + slotW, sy + 23, FrontierTheme.withAlpha(0x0B0F18, 0.92f));
            int borderCol = eqPerk != null ? eqPerk.category.primaryRgb : 0x3A4354;
            gg.fill(sx, sy, sx + slotW, sy + 1, FrontierTheme.withAlpha(borderCol, 0.85f));
            gg.fill(sx, sy + 22, sx + slotW, sy + 23, FrontierTheme.withAlpha(borderCol, 0.85f));

            gg.pose().pushPose();
            gg.pose().translate(sx + 4, sy + 3, 0.0f);
            gg.pose().scale(0.70f, 0.70f, 1.0f);
            gg.drawString(this.font, "[" + keyLbl + "] Slot " + (s + 1), 0, 0, FrontierTheme.withAlpha(FrontierTheme.BRASS_BRIGHT, 0.95f), false);
            String eqName = eqPerk != null ? trimToWidth(eqPerk.name, Math.round((slotW - 8) / 0.70f)) : "Empty (Lv.5+)";
            gg.drawString(this.font, eqName, 0, 12, FrontierTheme.withAlpha(eqPerk != null ? FrontierTheme.TEXT_LIGHT : FrontierTheme.TEXT_MUTED, 0.95f), false);
            gg.pose().popPose();
        }

        // 3. Scrollable Unlocked Upgrades List
        int listX = x + 8;
        int listY = stripY + stripH + 6;
        int listW = w - 16;
        int listH = (y + h) - listY - 6;

        gg.fill(listX, listY, listX + listW, listY + listH, FrontierTheme.withAlpha(0x090C13, 0.82f));
        gg.fill(listX, listY, listX + listW, listY + 1, FrontierTheme.withAlpha(FrontierTheme.BRASS_DARK, 0.75f));

        List<SkillPerk> unlocked = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : data.getPerkRanksView().entrySet()) {
            if (entry.getValue() <= 0) continue;
            SkillPerk p = SkillRegistry.get(entry.getKey());
            if (p == null) continue;
            if (showAllCategories || p.category == selectedCategory) {
                unlocked.add(p);
            }
        }
        // Sort Mythic -> Legendary -> Epic -> Rare -> Common, then name
        unlocked.sort(Comparator.<SkillPerk>comparingInt(p -> -p.rarity.ordinal()).thenComparing(p -> p.name));

        if (unlocked.isEmpty()) {
            maxScroll = 0;
            scrollOffset = 0;
            String emptyMsg = data.hasPendingDrafts()
                    ? "You have pending level-up drafts ready! Click 'Draft' above to choose upgrades."
                    : (showAllCategories
                    ? "No combat perks unlocked yet. Fight mobs, cast spells, fire bows, or block hits to level up."
                    : ("No " + selectedCategory.displayName + " perks unlocked yet. " + selectedCategory.xpHint + "."));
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
            gg.fill(rx, ry, rx + colW, ry + rowH, FrontierTheme.withAlpha(0x131824, 0.94f));
            gg.fill(rx, ry, rx + 2, ry + rowH, FrontierTheme.withAlpha(rar.primaryRgb, 0.95f));
            gg.fill(rx, ry, rx + colW, ry + 1, FrontierTheme.withAlpha(rar.primaryRgb, 0.45f));
            gg.fill(rx, ry + rowH - 1, rx + colW, ry + rowH, FrontierTheme.withAlpha(rar.primaryRgb, 0.30f));

            gg.renderFakeItem(resolveIcon(perk.iconItemId), rx + 5, ry + 9);

            // Title + Rank badge
            String title = perk.name + "  x" + rank;
            gg.pose().pushPose();
            gg.pose().translate(rx + 25, ry + 4, 0.0f);
            gg.pose().scale(0.80f, 0.80f, 1.0f);
            gg.drawString(this.font, title, 0, 0, FrontierTheme.withAlpha(rar.accentRgb, 1.0f), true);
            gg.pose().popPose();

            // Description (2 crisp lines max)
            int maxDescW = Math.round((colW - (perk.activeAbility ? 76 : 30)) / 0.70f);
            List<FormattedCharSequence> dLines = this.font.split(Component.literal(perk.describeForRank(rank)), maxDescW);
            for (int ln = 0; ln < Math.min(2, dLines.size()); ln++) {
                gg.pose().pushPose();
                gg.pose().translate(rx + 25, ry + 14 + ln * 8, 0.0f);
                gg.pose().scale(0.70f, 0.70f, 1.0f);
                gg.drawString(this.font, dLines.get(ln), 0, 0, FrontierTheme.withAlpha(FrontierTheme.TEXT_MUTED, 0.94f), false);
                gg.pose().popPose();
            }

            // Active Ability quick-assign buttons ([Slot 1] / [Slot 2])
            if (perk.activeAbility) {
                boolean in0 = perk.id.equals(data.getEquippedActive(0));
                boolean in1 = perk.id.equals(data.getEquippedActive(1));
                int bx = rx + colW - 46;
                drawSlotMiniBtn(gg, bx, ry + 4, 42, 12, in0 ? "★ Slot 1" : "Set S1", in0, mouseX, mouseY, listY, listY + listH, () -> {
                    playUiClick(1.2f);
                    SynotaNetwork.sendToServer(new EquipActiveSkillPacket(0, perk.id));
                });
                drawSlotMiniBtn(gg, bx, ry + 18, 42, 12, in1 ? "★ Slot 2" : "Set S2", in1, mouseX, mouseY, listY, listY + listH, () -> {
                    playUiClick(1.2f);
                    SynotaNetwork.sendToServer(new EquipActiveSkillPacket(1, perk.id));
                });
            }
        }
        gg.disableScissor();

        // Scrollbar indicator if needed
        if (maxScroll > 0) {
            int barX = listX + listW - 4;
            int trackH = listH - 8;
            int thumbH = Math.max(16, Math.round(trackH * (listH / (float) contentH)));
            int thumbY = listY + 4 + Math.round((trackH - thumbH) * (scrollOffset / (float) maxScroll));
            gg.fill(barX, listY + 4, barX + 2, listY + listH - 4, FrontierTheme.withAlpha(0x283042, 0.7f));
            gg.fill(barX, thumbY, barX + 2, thumbY + thumbH, FrontierTheme.withAlpha(FrontierTheme.BRASS_BRIGHT, 0.9f));
        }
    }

    private void drawTabButton(
            GuiGraphics gg,
            int x,
            int y,
            int w,
            int h,
            String label,
            int primaryRgb,
            int accentRgb,
            boolean selected,
            int mouseX,
            int mouseY,
            Runnable onClick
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
            GuiGraphics gg,
            int x,
            int y,
            int w,
            int h,
            String label,
            int primaryRgb,
            int accentRgb,
            int mouseX,
            int mouseY,
            Runnable onClick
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
        gg.pose().scale(0.78f, 0.78f, 1.0f);
        gg.drawCenteredString(this.font, label, 0, 0, FrontierTheme.withAlpha(hover ? 0xFFFFFF : accentRgb, 1.0f));
        gg.pose().popPose();

        hitboxes.add(new HitRect(x, y, w, h, onClick));
    }

    private void drawSlotMiniBtn(
            GuiGraphics gg,
            int x,
            int y,
            int w,
            int h,
            String label,
            boolean equipped,
            int mouseX,
            int mouseY,
            int clipTop,
            int clipBottom,
            Runnable onClick
    ) {
        boolean visible = y >= clipTop && y + h <= clipBottom;
        boolean hover = visible && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        int bg = equipped ? SkillRarity.MYTHIC.primaryRgb : (hover ? 0x394560 : 0x1E2534);
        gg.fill(x, y, x + w, y + h, FrontierTheme.withAlpha(bg, equipped ? 0.55f : 0.92f));
        gg.fill(x, y, x + w, y + 1, FrontierTheme.withAlpha(equipped ? SkillRarity.MYTHIC.accentRgb : 0x56647E, 0.85f));
        gg.pose().pushPose();
        gg.pose().translate(x + w / 2.0f, y + 3.0f, 0.0f);
        gg.pose().scale(0.68f, 0.68f, 1.0f);
        gg.drawCenteredString(this.font, label, 0, 0, FrontierTheme.withAlpha(equipped ? 0xFFF2B2 : 0xDDE4F0, 1.0f));
        gg.pose().popPose();
        if (visible) {
            hitboxes.add(new HitRect(x, y, w, h, onClick));
        }
    }

    private ItemStack resolveIcon(String itemId) {
        return iconCache.computeIfAbsent(itemId, id -> {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            Item item = rl != null ? ForgeRegistries.ITEMS.getValue(rl) : null;
            return item != null && item != Items.AIR ? new ItemStack(item) : new ItemStack(Items.NETHER_STAR);
        });
    }

    private String trimToWidth(String text, int maxW) {
        if (this.font.width(text) <= maxW) return text;
        String t = text;
        while (t.length() > 3 && this.font.width(t + "..") > maxW) {
            t = t.substring(0, t.length() - 1);
        }
        return t + "..";
    }
}
