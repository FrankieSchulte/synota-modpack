package com.synota.mario64.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.sm64.Sm64CutsceneController;
import com.synota.mario64.client.sm64.Sm64RomTextureLoader;
import com.synota.mario64.compat.Retro64Bridge;
import com.synota.mario64.config.Mario64Config;
import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.entity.LaunchCannonEntity;
import com.synota.mario64.network.Sm64TransitionPacket;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * Authentic 1996 Super Mario 64 HUD, Fixed 4-Heart/8-Wedge Health Bar + Power Meter,
 * Signpost Dialog Box, Peach's Letter Opening Intro, Cannon Reticle & Iris Wipe Transitions!
 *
 * Also cancels Mantle's / vanilla's 10-heart PLAYER_HEALTH overlay & Retro64's raw heart overlay
 * inside mario64_dimension:mushroom_kingdom so the trailing 6 phantom red hearts NEVER appear!
 */
public final class Sm64HudOverlay {
    private static final ResourceLocation VANILLA_ICONS =
            ResourceLocation.fromNamespaceAndPath("minecraft", "textures/gui/icons.png");
    private static final ResourceLocation RETRO64_HEART_OVERLAY_ID =
            ResourceLocation.fromNamespaceAndPath("retro64", "sm64_heart_overlay");

    private Sm64HudOverlay() {}

    @Mod.EventBusSubscriber(modid = Mario64Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBusRegistration {
        @SubscribeEvent
        public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
            event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "sm64_health", Sm64HudOverlay::renderSm64HealthBar);
            event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "sm64_hud", Sm64HudOverlay::renderAuthenticSm64Hud);
            event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "sm64_dialog", Sm64HudOverlay::renderDialogAndIntro);
            event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "sm64_course_clear", Sm64HudOverlay::renderCourseClearBanner);
            event.registerAbove(VanillaGuiOverlay.CROSSHAIR.id(), "sm64_transition", Sm64HudOverlay::renderTransition);
        }
    }

    @Mod.EventBusSubscriber(modid = Mario64Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static final class OverlaySuppression {
        /**
         * Runs at HIGHEST priority BEFORE Mantle's ExtraHeartRenderHandler & Retro64's SMC64HeartOverlay!
         * Eliminates the broken 6 trailing red hearts bug cleanly inside mario64_dimension:mushroom_kingdom.
         */
        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public static void onRenderGuiOverlayPre(RenderGuiOverlayEvent.Pre event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null || !Sm64Dimension.isMushroomKingdom(mc.level)) {
                return;
            }
            ResourceLocation id = event.getOverlay().id();
            String ns = id.getNamespace();
            // Hide vanilla/Mantle/Retro64 health hearts, armor bar, hunger/saturation (AppleSkin/SoL),
            // Jade HUD, ALL boss bars, and Synota's Tier 0 Homestead HUD inside Mushroom Kingdom!
            if (id.equals(VanillaGuiOverlay.PLAYER_HEALTH.id())
                    || id.equals(RETRO64_HEART_OVERLAY_ID)
                    || id.equals(VanillaGuiOverlay.ARMOR_LEVEL.id())
                    || id.equals(VanillaGuiOverlay.FOOD_LEVEL.id())
                    || id.equals(VanillaGuiOverlay.BOSS_EVENT_PROGRESS.id())
                    || "synota_core".equals(ns)
                    || "jade".equals(ns)
                    || "appleskin".equals(ns)
                    || "solapplepie".equals(ns)) {
                event.setCanceled(true);
                return;
            }
            // Hide vanilla crosshair during cannons, cutscenes, or dialogs!
            if (id.equals(VanillaGuiOverlay.CROSSHAIR.id())
                    && (mc.player.getVehicle() instanceof LaunchCannonEntity
                    || Sm64CutsceneController.isAnyCutsceneActive()
                    || Sm64CutsceneController.isDialogOpen())) {
                event.setCanceled(true);
            }
        }

        /** Ensures NO boss health bar (King Bob-omb or any other entity) EVER appears in Mushroom Kingdom! */
        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public static void onBossEventProgress(CustomizeGuiOverlayEvent.BossEventProgress event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && Sm64Dimension.isMushroomKingdom(mc.level)) {
                event.setCanceled(true);
            }
        }
    }

    /**
     * Renders an exact 4-heart (= 8 half-hearts = SM64's 8 health wedges from 2176 max / <256 fatal)
     * Minecraft heart bar directly above the hotbar — ZERO trailing phantom red hearts! — PLUS the
     * iconic 1996 SM64 8-wedge Power Meter sliding down at top-center whenever damaged or swimming!
     */
    private static void renderSm64HealthBar(ForgeGui gui, GuiGraphics gg, float partialTick, int screenW, int screenH) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.level == null || !Sm64Dimension.isMushroomKingdom(mc.level)) {
            return;
        }
        if (mc.player.isCreative() || mc.player.isSpectator()) {
            return;
        }

        int wedges = Retro64Bridge.getMarioHealthWedges(); // 0..8 directly from SM64's 2176 (0x0880) HP!
        int barX = screenW / 2 - 91;
        int barY = screenH - 39;

        // Draw EXACTLY 4 crisp Minecraft hearts (= 8 half-hearts = 8 SM64 hits, zero extra hearts!)
        RenderSystem.enableBlend();
        for (int h = 0; h < 4; h++) {
            int hx = barX + h * 8;
            // Empty heart container
            gg.blit(VANILLA_ICONS, hx, barY, 16, 0, 9, 9);
            int rem = wedges - h * 2;
            if (rem >= 2) {
                gg.blit(VANILLA_ICONS, hx, barY, 52, 0, 9, 9); // Full red heart
            } else if (rem == 1) {
                gg.blit(VANILLA_ICONS, hx, barY, 61, 0, 9, 9); // Half red heart
            }
        }

        // Authentic 1996 SM64 Circular Power Meter (slides into top-center whenever damaged or swimming!)
        boolean showMeter = (wedges < 8) || mc.player.isInWater();
        if (showMeter) {
            ResourceLocation pmLeft = Sm64RomTextureLoader.getPowerMeterLeft();
            ResourceLocation pmRight = Sm64RomTextureLoader.getPowerMeterRight();
            if (pmLeft != null && pmRight != null) {
                int pmX = screenW / 2 - 24;
                int pmY = 8;
                gg.blit(pmLeft, pmX, pmY, 0, 0, 24, 48, 24, 48);
                gg.blit(pmRight, pmX + 24, pmY, 0, 0, 24, 48, 24, 48);
                ResourceLocation segTex = Sm64RomTextureLoader.getPowerMeterSegment(wedges);
                if (segTex != null) {
                    gg.blit(segTex, pmX + 12, pmY + 12, 0, 0, 24, 24, 24, 24);
                }
            }
        }
    }

    /**
     * Authentic 1996 Super Mario 64 Top HUD!
     * Uses the real 16x16 RGBA16 segment2 sprites extracted from baserom.us.z64:
     *  - Top-center-left: [Coin] × NN  (and ♦ X/8 when collecting Red Coins in Course 1)
     *  - Top-right:       [Star] × NN  (server-wide shared Star total, matching actual SM64!)
     *  - Launch Cannon:   Classic 1996 N64 circular Cannon Aiming Crosshair!
     */
    private static void renderAuthenticSm64Hud(ForgeGui gui, GuiGraphics gg, float partialTick, int screenW, int screenH) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.level == null) {
            return;
        }
        if (!Sm64Dimension.isMushroomKingdom(mc.level) || !Mario64Config.COMMON.showN64HudInDimension.get()) {
            return;
        }
        if (Sm64CutsceneController.isAnyCutsceneActive()) {
            return;
        }

        Font font = mc.font;
        int topY = 12;

        // 1. Classic SM64 Coin Counter (top-center-right, cleanly clear of top-left Tier Crest!)
        int coinVal = ClientSm64State.getCourseCoins();
        int starVal = ClientSm64State.getStarCount();

        int starBlockX = screenW - 76;
        int coinBlockX = screenW - 156;
        drawSm64Counter(gg, font, "coin", coinVal, coinBlockX, topY, 0xFFFFE066);
        drawSm64Counter(gg, font, "star", starVal, starBlockX, topY, 0xFFFFD84D);

        // Red coin progress pill cleanly below coins only when at least 1 Red Coin collected in Course 1
        if (ClientSm64State.isInCourseOne() && ClientSm64State.getRedCoins() > 0) {
            String redLabel = "♦ " + ClientSm64State.getRedCoins() + " / 8";
            gg.drawString(font, redLabel, coinBlockX + 4, topY + 20, 0xFFFF4D4F, true);
        }

        // Subtle wooden signpost interact hint using the player's actual Attack/Destroy keybind!
        if (!Sm64CutsceneController.isDialogOpen() && Retro64Bridge.isNearSignpost()) {
            String hint = "[" + getFriendlyKeyName(mc.options.keyAttack) + "] Read Signpost";
            int hw = font.width(hint) + 14;
            int hx = screenW / 2 - hw / 2;
            int hy = screenH - 66;
            gg.fill(hx, hy, hx + hw, hy + 15, 0xA8000000);
            gg.drawCenteredString(font, hint, screenW / 2, hy + 3, 0xFFFFFFFF);
        }

        // Tree-top balance hint cleanly at top-center (well clear of hotbar and chat!)
        if (Retro64Bridge.isClimbingTree()) {
            String hint = Retro64Bridge.isAtTreeTop()
                    ? "Tree Top! Press [Space] to Backflip off!"
                    : "Climbing Tree • [W/S] Climb • [A/D] Spin • [Space] Jump Off";
            int hw = font.width(hint) + 14;
            int hx = screenW / 2 - hw / 2;
            int hy = 34;
            gg.fill(hx, hy, hx + hw, hy + 15, 0xA8000000);
            gg.drawCenteredString(font, hint, screenW / 2, hy + 3, 0xFFFFE14D);
        }

        // Authentic 1996 SM64 Cannon Aiming Reticle when riding a Launch Cannon!
        if (mc.player.getVehicle() instanceof LaunchCannonEntity) {
            int cx = screenW / 2;
            int cy = screenH / 2;
            int col = 0xE8FFFFFF;
            // Crosshair lines + outer octagon/ring approximation
            gg.fill(cx - 26, cy - 1, cx - 8, cy + 1, col);
            gg.fill(cx + 8, cy - 1, cx + 26, cy + 1, col);
            gg.fill(cx - 1, cy - 26, cx + 1, cy - 8, col);
            gg.fill(cx - 1, cy + 8, cx + 1, cy + 26, col);
            // Circle ring (24px radius)
            for (int a = 0; a < 36; a++) {
                double rad = (Math.PI * 2.0 * a) / 36.0;
                int px = cx + (int) Math.round(Math.cos(rad) * 20.0);
                int py = cy + (int) Math.round(Math.sin(rad) * 20.0);
                gg.fill(px - 1, py - 1, px + 1, py + 1, col);
            }
            gg.drawCenteredString(font, "Press [SPACE] to FIRE!", cx, cy + 36, 0xFFFFE14D);
        }
    }

    /** Draws an authentic 1996 SM64 counter (`[icon] × 00`) using real ROM segment2 16x16 sprites! */
    private static void drawSm64Counter(GuiGraphics gg, Font font, String iconKey, int value, int x, int y, int fallbackColor) {
        ResourceLocation iconTex = Sm64RomTextureLoader.getHudSprite(iconKey);
        ResourceLocation mulTex = Sm64RomTextureLoader.getHudSprite("multiply");
        if (iconTex != null && mulTex != null) {
            RenderSystem.enableBlend();
            gg.blit(iconTex, x, y, 0, 0, 16, 16, 16, 16);
            gg.blit(mulTex, x + 16, y + 1, 0, 0, 14, 14, 14, 14);
            String numStr = String.valueOf(Math.max(0, value));
            int dx = x + 31;
            for (int i = 0; i < numStr.length(); i++) {
                ResourceLocation digitTex = Sm64RomTextureLoader.getHudSprite(String.valueOf(numStr.charAt(i)));
                if (digitTex != null) {
                    gg.blit(digitTex, dx, y, 0, 0, 15, 16, 15, 16);
                } else {
                    gg.drawString(font, String.valueOf(numStr.charAt(i)), dx + 2, y + 4, fallbackColor, true);
                }
                dx += 13;
            }
        } else {
            String sym = "star".equals(iconKey) ? "★" : "●";
            gg.drawString(font, sym + " × " + value, x, y + 4, fallbackColor, true);
        }
    }

    /** Renders the authentic 1996 SM64 Wooden Signpost Dialog Box AND Opening Peach's Letter Cutscene! */
    private static void renderDialogAndIntro(ForgeGui gui, GuiGraphics gg, float partialTick, int screenW, int screenH) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || !Sm64Dimension.isMushroomKingdom(mc.level)) {
            return;
        }
        Font font = mc.font;

        // 1. Opening Peach's Letter + Exact 1996 Lakitu N64 Spline Intro Cutscene
        if (Sm64CutsceneController.isIntroActive()) {
            String attackKey = getFriendlyKeyName(mc.options.keyAttack);
            if (Sm64CutsceneController.isWaitingForIntroStart()) {
                // First Courtyard entry: wait for player click before starting Peach's Letter!
                gg.fill(0, 0, screenW, screenH, 0xD804060E);
                int cx = screenW / 2;
                int cy = screenH / 2;
                gg.drawCenteredString(font, "★ SUPER MARIO 64 — PEACH'S CASTLE ★", cx, cy - 22, 0xFFFFE14D);
                gg.drawCenteredString(font, "Press [" + attackKey + "] to begin", cx, cy + 2, 0xFFFFFFFF);
            } else if (Sm64CutsceneController.isShowingPeachLetter()) {
                // Exact 1:1 port of print_peach_letter_message() from sm64-master/src/game/ingame_menu.c!
                // Draws the REAL 1996 parchment (3.rgba16 + 4.rgba16), real 8x16 IA4 ROM dialog font,
                // and real cursive pink "Peach" signature (5.ia8 tinted 200,80,120) directly over Peach's Castle!
                float alpha = Sm64CutsceneController.getPeachLetterAlpha();
                int cx = screenW / 2;
                int cy = screenH / 2;
                int halfW = 86;
                int fullH = 156;
                int lx = cx - halfW;
                int ly = cy - fullH / 2;

                ResourceLocation plLeft = Sm64RomTextureLoader.getPeachLetterLeft();
                ResourceLocation plRight = Sm64RomTextureLoader.getPeachLetterRight();
                ResourceLocation plSig = Sm64RomTextureLoader.getPeachSignature();

                RenderSystem.enableBlend();
                if (plLeft != null && plRight != null) {
                    RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, alpha);
                    gg.blit(plLeft, lx, ly, 0, 0, halfW, fullH, halfW, fullH);
                    gg.blit(plRight, lx + halfW, ly, 0, 0, halfW, fullH, halfW, fullH);
                } else {
                    int bgA = (int) (alpha * 235) << 24;
                    gg.fill(lx, ly, lx + halfW * 2, ly + fullH, bgA | 0x00F5E6C8);
                }

                List<String> letterLines = Sm64CutsceneController.getPeachLetterLines();
                int textY = ly + 22;
                for (String line : letterLines) {
                    com.synota.mario64.client.sm64.Sm64FontRenderer.drawMenuString(
                            gg, font, line,
                            lx + 18, textY, 0.90f,
                            0.08f, 0.08f, 0.08f, alpha
                    );
                    textY += 16;
                }

                // Real 1996 pink cursive "Peach" signature (castle_grounds_seg7_us_texture_0700EAE8, 64x32 IA8)!
                if (plSig != null) {
                    RenderSystem.enableBlend();
                    RenderSystem.setShaderColor(200f / 255f, 80f / 255f, 120f / 255f, alpha);
                    gg.blit(plSig, lx + halfW * 2 - 78, ly + fullH - 36, 0, 0, 64, 32, 64, 32);
                }
                RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
            } else {
                // Authentic 1996 SM64 cinematic letterbox bars during Lakitu flyover & Green Warp Pipe exit!
                int barH = Math.max(24, screenH / 10);
                gg.fill(0, 0, screenW, barH, 0xFF000000);
                gg.fill(0, screenH - barH, screenW, screenH, 0xFF000000);
            }
            return;
        }

        // 1b. Cinema letterbox bars during Painting Exit, Star Get, Door Animation, or Chain Chomp Freed cutscenes!
        if (Sm64CutsceneController.isCinemaCutsceneActive()) {
            int barH = Math.max(20, screenH / 12);
            gg.fill(0, 0, screenW, barH, 0xFF000000);
            gg.fill(0, screenH - barH, screenW, screenH, 0xFF000000);
        }

        // 2. Authentic 1996 SM64 Translucent Black Signpost / Buddy / Toad / Door Dialog Box
        //    Rendered with real 8x16 IA4 ROM dialog bitmap font (Sm64FontRenderer)!
        if (Sm64CutsceneController.isDialogOpen()) {
            List<String> rawLines = Sm64CutsceneController.getCurrentDialogPageLines();
            String attackKey = getFriendlyKeyName(mc.options.keyAttack);
            int maxLineW = 224;
            String[] formatted = new String[rawLines.size()];
            for (int i = 0; i < rawLines.size(); i++) {
                formatted[i] = formatDialogKeybinds(mc, rawLines.get(i));
                maxLineW = Math.max(maxLineW, formatted[i].length() * 8 + 12);
            }
            int bw = Math.min(screenW - 24, maxLineW + 28);
            int bh = 86;
            int bx = screenW / 2 - bw / 2;
            int by = 32;

            gg.fill(bx, by, bx + bw, by + bh, 0xCC000000);
            int ly = by + 10;
            for (String line : formatted) {
                com.synota.mario64.client.sm64.Sm64FontRenderer.drawMenuString(
                        gg, font, line, bx + 14, ly, 0.92f, 1.0f, 1.0f, 1.0f, 1.0f
                );
                ly += 15;
            }
            if (Sm64CutsceneController.hasMoreDialogPages()) {
                int bob = (int) (Math.sin(System.currentTimeMillis() * 0.012) * 2.0);
                int tx = bx + bw - 20;
                int ty = by + bh - 12 + bob;
                // Authentic bouncing white downward N64 dialog continuation triangle!
                for (int r = 0; r < 5; r++) {
                    gg.fill(tx - (4 - r), ty + r, tx + (4 - r) + 1, ty + r + 1, 0xFFFFFFFF);
                }
            }
            com.synota.mario64.client.sm64.Sm64FontRenderer.drawMenuString(
                    gg, font, "[" + attackKey + "]", bx + bw - 82, by + bh - 15, 0.72f, 1.0f, 0.92f, 0.35f, 0.95f
            );
        }
    }

    /** Formats a Minecraft KeyMapping cleanly into concise readable text (e.g. "Left Click", "Space", "Shift"). */
    public static String getFriendlyKeyName(KeyMapping mapping) {
        if (mapping == null) {
            return "Left Click";
        }
        String raw = mapping.getTranslatedKeyMessage().getString();
        if (raw.equalsIgnoreCase("Left Button") || raw.equalsIgnoreCase("Button 1")) {
            return "Left Click";
        }
        if (raw.equalsIgnoreCase("Right Button") || raw.equalsIgnoreCase("Button 2")) {
            return "Right Click";
        }
        if (raw.equalsIgnoreCase("Middle Button") || raw.equalsIgnoreCase("Button 3")) {
            return "Middle Click";
        }
        if (raw.equalsIgnoreCase("Left Shift") || raw.equalsIgnoreCase("Right Shift")) {
            return "Shift";
        }
        if (raw.equalsIgnoreCase("Left Control") || raw.equalsIgnoreCase("Right Control")) {
            return "Ctrl";
        }
        return raw;
    }

    /**
     * Dynamically substitutes N64 button glyphs ([A], [B], [Z], [C], [R]) in authentic 1996 SM64 sign dialogs
     * with the player's actual bound Minecraft keys!
     */
    private static String formatDialogKeybinds(Minecraft mc, String line) {
        String aKey = "[" + getFriendlyKeyName(mc.options.keyJump) + "]";
        String bKey = "[" + getFriendlyKeyName(mc.options.keyAttack) + "]";
        String zKey = "[" + getFriendlyKeyName(mc.options.keyShift) + "]";
        return line
                .replace("[A]", aKey)
                .replace("[B]", bKey)
                .replace("[Z]", zKey)
                .replace("[C]▲", "[Scroll In]")
                .replace("[C]▼", "[Scroll Out]")
                .replace("[C]▶", "[Mouse]")
                .replace("[C]◀", "[Mouse]")
                .replace("[C]", "[Scroll]")
                .replace("[R]", "[F5]");
    }

    private static void renderCourseClearBanner(ForgeGui gui, GuiGraphics gg, float partialTick, int screenW, int screenH) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (!ClientSm64State.isStarBannerActive(now)) {
            return;
        }

        float p = ClientSm64State.getStarBannerProgress(now);
        float fadeIn = Mth.clamp(p / 0.10f, 0.0f, 1.0f);
        float fadeOut = Mth.clamp((1.0f - p) / 0.16f, 0.0f, 1.0f);
        float alpha = Math.min(fadeIn, fadeOut);
        if (alpha <= 0.02f) {
            return;
        }

        Font font = mc.font;
        String header = "YOU GOT A STAR!";
        String sub = ClientSm64State.getStarBannerTitle().toUpperCase();
        String total = "SERVER STARS: ★ × " + ClientSm64State.getStarCount();

        int bw = Math.max(Math.max(font.width(header), font.width(sub)), font.width(total)) + 40;
        int bh = 54;
        int cx = screenW / 2;
        int bx = cx - bw / 2;
        int by = screenH / 2 - 78;

        int bgAlpha = (int) (alpha * 205.0f) << 24;
        int fgAlpha = (int) (alpha * 255.0f) << 24;

        gg.fill(bx, by, bx + bw, by + bh, bgAlpha | 0x00000000);
        gg.drawCenteredString(font, header, cx, by + 9, fgAlpha | 0x00FFE14D);
        gg.drawCenteredString(font, sub, cx, by + 23, fgAlpha | 0x00FFFFFF);
        gg.drawCenteredString(font, total, cx, by + 38, fgAlpha | 0x00FFD84D);
    }

    /** Authentic 1996 SM64 Transitions: White Painting Dive-In Fade & Classic Circular/Star Iris Wipe! */
    private static void renderTransition(ForgeGui gui, GuiGraphics gg, float partialTick, int screenW, int screenH) {
        float paintFade = Sm64CutsceneController.getPaintingEnterFadeAlpha();
        if (paintFade > 0.01f) {
            int alpha = Mth.clamp((int) (paintFade * 255.0f), 0, 255) << 24;
            // Smooth fade into warm SM64 Star Select ivory (#FBF9EE) so opening Star Select is 100% seamless!
            gg.fill(0, 0, screenW, screenH, alpha | 0x00FBF9EE);
            return;
        }
        long now = System.currentTimeMillis();
        if (!ClientSm64State.isTransitionActive(now)) {
            return;
        }

        float p = ClientSm64State.getTransitionProgress(now);
        float intensity = p < 0.34f
                ? Mth.sin((p / 0.34f) * (Mth.PI * 0.5f))
                : Mth.clamp(1.0f - ((p - 0.34f) / 0.66f), 0.0f, 1.0f);

        byte type = ClientSm64State.getTransitionType();
        if (type == Sm64TransitionPacket.PAINTING_SPLASH) {
            // Real 1996 SM64 Painting entry fades purely to bright white!
            int whiteAlpha = (int) (intensity * 250.0f) << 24;
            gg.fill(0, 0, screenW, screenH, whiteAlpha | 0x00FFFFFF);
        } else if (type == Sm64TransitionPacket.PIPE_CIRCLE || type == Sm64TransitionPacket.DOOR_FADE) {
            // Classic N64 circular iris wipe closing cleanly to center!
            float maxR = (float) Math.hypot(screenW * 0.5f, screenH * 0.5f);
            float holeR = maxR * (1.0f - intensity * 0.99f);
            int cx = screenW / 2;
            int cy = screenH / 2;
            int black = 0xFF000000;
            // Scanline iris circle mask (crisp circular aperture!)
            int step = 2;
            for (int y = 0; y < screenH; y += step) {
                float dy = (y + 1) - cy;
                float rem = holeR * holeR - dy * dy;
                if (rem <= 0.0f) {
                    gg.fill(0, y, screenW, Math.min(screenH, y + step), black);
                } else {
                    int dx = (int) Math.sqrt(rem);
                    int left = Math.max(0, cx - dx);
                    int right = Math.min(screenW, cx + dx);
                    if (left > 0) {
                        gg.fill(0, y, left, Math.min(screenH, y + step), black);
                    }
                    if (right < screenW) {
                        gg.fill(right, y, screenW, Math.min(screenH, y + step), black);
                    }
                }
            }
        }
    }
}
