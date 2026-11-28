package com.synota.mario64.client.sm64;

import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.ClientSm64State;
import com.synota.mario64.compat.Retro64Bridge;
import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64StageRegistry;
import com.synota.mario64.dimension.Sm64Stars;
import com.synota.mario64.network.Sm64ActSelectPacket;
import com.synota.mario64.network.Sm64Network;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Authentic 1996 Super Mario 64 Pause Screen (src/game/ingame_menu.c) + Zero-Mixin PauseScreen hook!
 *  - Press [P] inside Mushroom Kingdom OR click "★ SM64 PAUSE / EXIT COURSE" on Minecraft's Esc menu!
 *  - Displays PAUSE in colorful 16x16 ROM HUD font, current Course name, collected vs uncollected
 *    Star icons (real ROM star_filled / star_hollow!), MY SCORE, and arrow-selectable CONTINUE / EXIT COURSE!
 */
@Mod.EventBusSubscriber(modid = Mario64Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class Sm64PauseScreen extends Screen {
    private final Sm64StageRegistry.StageDef stage;
    private final List<String> options = new ArrayList<>();
    private int selectedIdx = 0;

    public Sm64PauseScreen() {
        super(Component.literal("PAUSE"));
        Minecraft mc = Minecraft.getInstance();
        this.stage = (mc.player != null)
                ? Sm64StageRegistry.detectStage(mc.player.position())
                : Sm64StageRegistry.COURTYARD;
        options.add("CONTINUE");
        if (stage.isCourse()) {
            options.add("EXIT COURSE");
        }
    }

    /** Zero-mixin hook adding a clean "★ SM64 PAUSE / EXIT COURSE" button right onto Minecraft's Esc menu! */
    @SubscribeEvent
    public static void onPauseScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof PauseScreen pauseScreen)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !Sm64Dimension.isMushroomKingdom(mc.level)) {
            return;
        }
        Sm64StageRegistry.StageDef st = Sm64StageRegistry.detectStage(mc.player.position());
        String label = st.isCourse() ? "★ SM64 Pause / Exit Course" : "★ SM64 Star Checklist";
        int bw = 204;
        int bx = pauseScreen.width / 2 - bw / 2;
        int by = Math.max(8, pauseScreen.height / 4 - 16);
        event.addListener(Button.builder(Component.literal(label), btn -> mc.setScreen(new Sm64PauseScreen()))
                .bounds(bx, by, bw, 20)
                .build());
    }

    @Override
    protected void init() {
        super.init();
        Retro64Bridge.playRomSound("SOUND_MENU_PAUSE");
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
        int w = this.width;
        int h = this.height;
        int cx = w / 2;

        // Authentic 1996 SM64 dark translucent pause curtain
        gg.fill(0, 0, w, h, 0xB8000000);

        // 1. Big colorful ROM HUD "PAUSE" header
        Sm64FontRenderer.drawHudStringCentered(gg, this.font, "PAUSE", cx, Math.max(24, h / 7), 1.35f);

        // 2. Stage title + Star row (filled vs hollow ROM star glyphs!)
        int infoY = Math.max(60, h / 7 + 34);
        String header = stage.courseNum() > 0
                ? "COURSE " + stage.courseNum() + "  " + stage.displayName().toUpperCase()
                : stage.displayName().toUpperCase();
        Sm64FontRenderer.drawMenuStringCentered(gg, this.font, header, cx, infoY, 1.15f, 1f, 0.92f, 0.45f, 1f);

        // Draw collected/uncollected Star badges for this stage (or all Stars in Castle!)
        List<Sm64Stars> showStars = stage.isCourse()
                ? stage.actStars()
                : List.of(Sm64Stars.values());
        int starRowY = infoY + 22;
        int spacing = Math.min(20, Math.max(12, (w - 80) / Math.max(1, showStars.size())));
        int startX = cx - (spacing * (showStars.size() - 1)) / 2;
        ResourceLocation filledTex = Sm64RomTextureLoader.getMenuFontGlyph("star_filled");
        ResourceLocation hollowTex = Sm64RomTextureLoader.getMenuFontGlyph("star_hollow");
        for (int i = 0; i < showStars.size(); i++) {
            boolean got = ClientSm64State.hasCollectedStar(showStars.get(i).id);
            ResourceLocation tex = got ? filledTex : hollowTex;
            int sx = startX + i * spacing;
            if (tex != null) {
                gg.blit(tex, sx - 6, starRowY, 0, 0, 12, 16, 12, 16);
            } else {
                gg.drawCenteredString(this.font, got ? "★" : "☆", sx, starRowY + 4, got ? 0xFFFFD84D : 0xFF888888);
            }
        }

        // 3. Score / Stars summary line
        int scoreY = starRowY + 26;
        String summary = stage.isCourse()
                ? "COINS " + ClientSm64State.getCourseCoins() + "   MY SCORE " + ClientSm64State.getBestCourseCoins()
                : "POWER STARS  " + ClientSm64State.getStarCount() + " / " + Sm64Stars.TOTAL_STARS;
        Sm64FontRenderer.drawMenuStringCentered(gg, this.font, summary, cx, scoreY, 1.0f, 0.9f, 0.95f, 1f, 0.92f);

        // 4. Interactive Menu Options ("CONTINUE", "EXIT COURSE")
        int optStartY = Math.max(h / 2 + 12, scoreY + 28);
        for (int i = 0; i < options.size(); i++) {
            int oy = optStartY + i * 24;
            boolean sel = (i == selectedIdx);
            String text = (sel ? "> " : "  ") + options.get(i);
            float r = sel ? 1.0f : 0.78f;
            float g = sel ? 0.92f : 0.78f;
            float b = sel ? 0.35f : 0.82f;
            Sm64FontRenderer.drawMenuStringCentered(gg, this.font, text, cx, oy, sel ? 1.25f : 1.1f, r, g, b, 1.0f);
        }

        // Subtle footer hint
        Sm64FontRenderer.drawMenuStringCentered(
                gg, this.font, "UP/DOWN SELECT   SPACE/CLICK CONFIRM   ESC RESUME",
                cx, h - 28, 0.80f, 0.75f, 0.78f, 0.85f, 0.85f
        );
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        int hit = hitTestOption(mouseY);
        if (hit >= 0 && hit != selectedIdx) {
            selectedIdx = hit;
            Retro64Bridge.playRomSound("SOUND_MENU_CHANGE_SELECT");
        }
        super.mouseMoved(mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            int hit = hitTestOption(mouseY);
            if (hit >= 0) {
                selectedIdx = hit;
                activateSelected();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_UP || keyCode == GLFW.GLFW_KEY_W) {
            selectedIdx = (selectedIdx + options.size() - 1) % options.size();
            Retro64Bridge.playRomSound("SOUND_MENU_CHANGE_SELECT");
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_DOWN || keyCode == GLFW.GLFW_KEY_S) {
            selectedIdx = (selectedIdx + 1) % options.size();
            Retro64Bridge.playRomSound("SOUND_MENU_CHANGE_SELECT");
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_SPACE) {
            activateSelected();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_P) {
            Retro64Bridge.playRomSound("SOUND_MENU_PAUSE_2");
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private int hitTestOption(double mouseY) {
        int infoY = Math.max(60, this.height / 7 + 34);
        int optStartY = Math.max(this.height / 2 + 12, infoY + 76);
        for (int i = 0; i < options.size(); i++) {
            int oy = optStartY + i * 24;
            if (mouseY >= oy - 4 && mouseY <= oy + 18) {
                return i;
            }
        }
        return -1;
    }

    private void activateSelected() {
        String chosen = options.get(selectedIdx);
        if ("EXIT COURSE".equals(chosen)) {
            Retro64Bridge.playRomSound("SOUND_MENU_PAUSE_2");
            Sm64Network.sendToServer(new Sm64ActSelectPacket(Sm64ActSelectPacket.C2S_EXIT_COURSE_PAUSE, 0, stage.id()));
            onClose();
        } else {
            Retro64Bridge.playRomSound("SOUND_MENU_PAUSE_2");
            onClose();
        }
    }
}
