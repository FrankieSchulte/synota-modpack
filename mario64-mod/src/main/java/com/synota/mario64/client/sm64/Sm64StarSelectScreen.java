package com.synota.mario64.client.sm64;

import com.synota.mario64.client.ClientSm64State;
import com.synota.mario64.compat.Retro64Bridge;
import com.synota.mario64.dimension.Sm64Stars;
import com.synota.mario64.network.Sm64ActSelectPacket;
import com.synota.mario64.network.Sm64Network;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/**
 * Authentic 1996 Super Mario 64 Course 1 Star Select Screen!
 * Opens cleanly when jumping into the Bob-omb Battlefield liquid painting in Peach's Castle Lobby.
 * Displays the classic warm white SM64 Act Select board, 6 selectable Star icons (golden for
 * server-collected Stars, silver/outlined for missing Stars), real Act names, and launches into
 * Course 1 with "Let's-a go!" upon selection!
 */
public final class Sm64StarSelectScreen extends Screen {
    private static final Sm64Stars[] COURSE_STARS = new Sm64Stars[]{
            Sm64Stars.KING_BOBOMB_SUMMIT,
            Sm64Stars.CHAIN_CHOMP_FREED,
            Sm64Stars.EIGHT_RED_COINS,
            Sm64Stars.FLOATING_SKY_ISLAND,
            Sm64Stars.CASTLE_SUN_CARPET,
            Sm64Stars.COURTYARD_MOAT_SECRET
    };

    private int selectedIdx = 0;
    private boolean launched = false;
    private final long openMs = System.currentTimeMillis();

    public Sm64StarSelectScreen() {
        super(Component.literal("COURSE 1 - BOB-OMB BATTLEFIELD"));
    }

    @Override
    protected void init() {
        super.init();
        // Default focus to the first uncollected Star!
        for (int i = 0; i < COURSE_STARS.length; i++) {
            if (!ClientSm64State.hasCollectedStar(COURSE_STARS[i].id)) {
                selectedIdx = i;
                break;
            }
        }
        Retro64Bridge.playRomSound("SOUND_MENU_STAR_SOUND_OKEY_DOKEY");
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

        // Classic bright warm-white 1996 SM64 Star Select backdrop
        gg.fill(0, 0, w, h, 0xF5F6F4EA);
        // Subtle top/bottom N64 blue-gold trim
        gg.fill(0, 0, w, 6, 0xFF1D4ED8);
        gg.fill(0, h - 6, w, h, 0xFF1D4ED8);

        // Course Header
        gg.drawCenteredString(this.font, "COURSE 1", cx, 26, 0xFF1E3A8A);
        gg.drawCenteredString(this.font, "BOB-OMB BATTLEFIELD", cx, 42, 0xFF111827);

        // Server-wide Star total badge
        String serverTotal = "★ × " + ClientSm64State.getStarCount() + " / " + Sm64Stars.TOTAL_STARS;
        gg.drawCenteredString(this.font, serverTotal, cx, 58, 0xFFD97706);

        // 6 Star cards in classic horizontal row!
        int spacing = Math.min(62, (w - 60) / COURSE_STARS.length);
        int startX = cx - (spacing * (COURSE_STARS.length - 1)) / 2;
        int starY = h / 2 - 14;
        float t = (System.currentTimeMillis() - openMs) / 1000.0f;

        ResourceLocation starSprite = Sm64RomTextureLoader.getHudSprite("star");

        for (int i = 0; i < COURSE_STARS.length; i++) {
            int sx = startX + i * spacing;
            int boxLeft = sx - 24;
            int boxTop = starY - 26;
            int boxRight = sx + 24;
            int boxBottom = starY + 26;

            boolean hovered = mouseX >= boxLeft && mouseX <= boxRight && mouseY >= boxTop && mouseY <= boxBottom;
            if (hovered && selectedIdx != i) {
                selectedIdx = i;
                Retro64Bridge.playRomSound("SOUND_MENU_CHANGE_SELECT");
            }

            boolean selected = (i == selectedIdx);
            boolean collected = ClientSm64State.hasCollectedStar(COURSE_STARS[i].id);

            // Selection ring + animated bounce
            int bob = selected ? Math.round(Mth.sin(t * 7.0f) * 3.0f) : 0;
            if (selected) {
                gg.fill(boxLeft - 2, boxTop - 2, boxRight + 2, boxBottom + 2, 0xFF2563EB);
                gg.fill(boxLeft, boxTop, boxRight, boxBottom, 0xFFFFFBEB);
            } else {
                gg.fill(boxLeft, boxTop, boxRight, boxBottom, 0xFFE5E7EB);
            }

            // Star number above icon
            gg.drawCenteredString(this.font, String.valueOf(i + 1), sx, boxTop + 4, selected ? 0xFF1D4ED8 : 0xFF4B5563);

            // Authentic 1996 ROM Star sprite (full bright gold if collected, muted translucent outline if not!)
            if (starSprite != null) {
                if (collected) {
                    gg.setColor(1.0f, 1.0f, 1.0f, 1.0f);
                } else {
                    gg.setColor(0.55f, 0.58f, 0.65f, 0.45f);
                }
                gg.blit(starSprite, sx - 12, starY - 6 + bob, 0, 0, 24, 24, 24, 24);
                gg.setColor(1.0f, 1.0f, 1.0f, 1.0f);
            } else {
                gg.drawCenteredString(this.font, collected ? "★" : "☆", sx, starY + 2 + bob,
                        collected ? 0xFFF59E0B : 0xFF6B7280);
            }
        }

        // Classic SM64 Centered Selected Act Title & Hint
        Sm64Stars active = COURSE_STARS[selectedIdx];
        int titleY = starY + 46;
        gg.drawCenteredString(this.font, active.title.toUpperCase(), cx, titleY, 0xFF111827);
        gg.drawCenteredString(this.font, active.hint, cx, titleY + 15, 0xFF4B5563);

        // Prompt footer
        gg.drawCenteredString(this.font, "[Click / Space / Enter] Let's-a Go!   •   [Esc] Stay in Castle Lobby",
                cx, h - 26, 0xFF374151);

        super.render(gg, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            confirmSelection();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_A) {
            selectedIdx = (selectedIdx + COURSE_STARS.length - 1) % COURSE_STARS.length;
            Retro64Bridge.playRomSound("SOUND_MENU_CHANGE_SELECT");
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT || keyCode == GLFW.GLFW_KEY_D) {
            selectedIdx = (selectedIdx + 1) % COURSE_STARS.length;
            Retro64Bridge.playRomSound("SOUND_MENU_CHANGE_SELECT");
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_SPACE) {
            confirmSelection();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void confirmSelection() {
        if (launched) {
            return;
        }
        launched = true;
        Retro64Bridge.playRomSound("SOUND_MENU_STAR_SOUND_LETS_A_GO");
        Sm64Network.sendToServer(new Sm64ActSelectPacket(Sm64ActSelectPacket.C2S_ENTER_COURSE_ACT, selectedIdx));
        this.onClose();
    }
}
