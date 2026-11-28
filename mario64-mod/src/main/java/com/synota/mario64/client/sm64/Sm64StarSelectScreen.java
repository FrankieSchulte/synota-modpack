package com.synota.mario64.client.sm64;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.synota.mario64.client.ClientSm64State;
import com.synota.mario64.compat.Retro64Bridge;
import com.synota.mario64.dimension.Sm64Stars;
import com.synota.mario64.network.Sm64ActSelectPacket;
import com.synota.mario64.network.Sm64Network;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/**
 * Direct 1:1 port of Super Mario 64's 1996 Star Select Menu (src/menu/star_select.c)!
 *  - Authentic warm off-white full-screen canvas matching star_select.c
 *  - Exact 1996 COURSE 1 (colorful 16x16 ROM HUD font) + BOB-OMB BATTLEFIELD (8x16 IA4 ROM font)
 *  - 6 live rotating 3D N64 Power Stars (star.sm64actor) floating across the center:
 *      * Collected stars shine golden; uncollected stars glow translucent icy-blue
 *      * Selected star smoothly grows to 1.32x and spins faster (bhv_act_selector_star_type_loop!)
 *  - Floating 1..6 ROM numerals above each 3D Star, bouncing cursor triangle below, exact Act title,
 *    MY SCORE + coin icon + 100-Coin Star badge, SEQ_MENU_STAR_SELECT music, and "Let's-a go!" launch!
 */
public final class Sm64StarSelectScreen extends Screen {
    private static final Sm64Stars[] COURSE_ACTS = new Sm64Stars[]{
            Sm64Stars.KING_BOBOMB_SUMMIT,
            Sm64Stars.FOOTRACE_WITH_KOOPA,
            Sm64Stars.FLOATING_SKY_ISLAND,
            Sm64Stars.EIGHT_RED_COINS,
            Sm64Stars.MARIO_WINGS_TO_SKY,
            Sm64Stars.CHAIN_CHOMP_FREED
    };

    private int selectedIdx = 0;
    private final float[] starScales = new float[]{1f, 1f, 1f, 1f, 1f, 1f};
    private final float[] starAngles = new float[6];
    private boolean launched = false;
    private long lastFrameNs = 0L;
    private final long openMs = System.currentTimeMillis();

    public Sm64StarSelectScreen() {
        super(Component.literal("COURSE 1 - BOB-OMB BATTLEFIELD"));
    }

    @Override
    protected void init() {
        super.init();
        // Default selection to first uncollected Act Star (just like star_select.c!)
        for (int i = 0; i < COURSE_ACTS.length; i++) {
            if (!ClientSm64State.hasCollectedStar(COURSE_ACTS[i].id)) {
                selectedIdx = i;
                break;
            }
        }
        Retro64Bridge.playRomFanfare("SEQ_MENU_STAR_SELECT", 1200);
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

        long nowNs = System.nanoTime();
        float dt = (lastFrameNs == 0L) ? 0.016f : Mth.clamp((nowNs - lastFrameNs) / 1_000_000_000.0f, 0.001f, 0.05f);
        lastFrameNs = nowNs;

        // Authentic 1996 SM64 warm ivory Act Select backdrop (no cheesy boxes!)
        gg.fill(0, 0, w, h, 0xFFFBF9EE);

        // 1. "COURSE 1" in authentic colorful 1996 SM64 chunky HUD font!
        Sm64FontRenderer.drawHudStringCentered(gg, this.font, "COURSE 1", cx, Math.max(18, h / 11), 1.15f);

        // 2. "BOB-OMB BATTLEFIELD" in authentic 1996 SM64 menu font!
        Sm64FontRenderer.drawMenuStringCentered(
                gg, this.font, "BOB-OMB BATTLEFIELD",
                cx, Math.max(44, h / 11 + 26), 1.25f,
                0.08f, 0.08f, 0.12f, 1.0f
        );

        // 3. Optional 100-Coin Star floating badge (render_100_coin_star in star_select.c!)
        if (ClientSm64State.hasCollectedStar(Sm64Stars.ONE_HUNDRED_COINS.id)) {
            int badgeX = cx + Math.min(138, w / 3);
            int badgeY = Math.max(36, h / 11 + 12);
            render3DStarInGui(gg, badgeX, badgeY, 14.0f, (System.currentTimeMillis() % 10000L) * 0.16f, true);
        }

        // 4. Row of 6 rotating 3D N64 Power Stars (bhv_act_selector_star_type_loop)!
        int spacing = Math.min(54, Math.max(34, (w - 80) / COURSE_ACTS.length));
        int startX = cx - (spacing * (COURSE_ACTS.length - 1)) / 2;
        int starRowY = h / 2 + 4;

        for (int i = 0; i < COURSE_ACTS.length; i++) {
            int sx = startX + i * spacing;
            boolean sel = (i == selectedIdx);
            boolean collected = ClientSm64State.hasCollectedStar(COURSE_ACTS[i].id);

            // Smooth scale & spin speed matching exact 1996 bhv_act_selector_star_type_loop!
            float targetScale = sel ? 1.32f : 0.88f;
            starScales[i] = Mth.lerp(Math.min(1.0f, dt * 10.0f), starScales[i], targetScale);
            float spinSpeed = sel ? 210.0f : 72.0f;
            starAngles[i] = (starAngles[i] + spinSpeed * dt) % 360.0f;

            // Act number "1".."6" floating cleanly above each 3D Star (exact star_select.c layout!)
            float numColor = sel ? 0.08f : 0.35f;
            Sm64FontRenderer.drawMenuStringCentered(
                    gg, this.font, String.valueOf(i + 1),
                    sx, starRowY - 38, sel ? 1.15f : 1.0f,
                    numColor, numColor, numColor, 1.0f
            );

            // Render actual 3D star.sm64actor mesh!
            render3DStarInGui(gg, sx, starRowY, 18.0f * starScales[i], starAngles[i], collected);

            // Bouncing authentic SM64 red/gold selection arrow beneath the active Star!
            if (sel) {
                float bob = Mth.sin((System.currentTimeMillis() - openMs) * 0.012f) * 2.5f;
                int ay = (int) (starRowY + 25 + bob);
                // Crisp upward triangle pointer
                for (int row = 0; row < 6; row++) {
                    gg.fill(sx - row, ay + row, sx + row + 1, ay + row + 1, 0xFFDC2626);
                }
            }
        }

        // 5. Selected Act Title centered cleanly below the 6 3D Stars!
        Sm64Stars active = COURSE_ACTS[selectedIdx];
        Sm64FontRenderer.drawMenuStringCentered(
                gg, this.font, active.title.toUpperCase(),
                cx, starRowY + 42, 1.15f,
                0.08f, 0.08f, 0.12f, 1.0f
        );

        // 6. Authentic "MY SCORE" + Coin counter at bottom center (print_hud_my_score_coins in star_select.c!)
        int scoreY = Math.min(h - 36, starRowY + 72);
        int coins = ClientSm64State.getCourseCoins();
        String scoreLine = "MY SCORE  " + "× " + coins;
        Sm64FontRenderer.drawMenuStringCentered(
                gg, this.font, scoreLine,
                cx, scoreY, 1.0f,
                0.14f, 0.14f, 0.18f, 0.92f
        );
    }

    /** Renders the compiled 1996 3D star.sm64actor directly in GUI space with proper 3D depth sorting! */
    private void render3DStarInGui(GuiGraphics gg, int x, int y, float sizePx, float angleDeg, boolean collected) {
        PoseStack ps = gg.pose();
        ps.pushPose();
        ps.translate(x, y, 150.0f);
        // Flip Y for GUI screen coordinates (positive Y points downward in GUI!)
        ps.scale(sizePx, -sizePx, sizePx);
        ps.mulPose(Axis.YP.rotationDegrees(angleDeg));

        RenderSystem.enableDepthTest();
        Lighting.setupForFlatItems();
        MultiBufferSource.BufferSource buf = Minecraft.getInstance().renderBuffers().bufferSource();
        if (collected) {
            Sm64LevelMeshRenderer.renderActorMesh("star", ps, buf, LightTexture.FULL_BRIGHT, 1.0f, 0.94f, 0.25f, 1.0f);
        } else {
            // Uncollected Act Star: classic SM64 translucent icy-blue silhouette Star!
            Sm64LevelMeshRenderer.renderActorMesh("star", ps, buf, LightTexture.FULL_BRIGHT, 0.35f, 0.58f, 0.95f, 0.55f);
        }
        buf.endBatch();
        Lighting.setupFor3DItems();
        RenderSystem.disableDepthTest();
        ps.popPose();
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        int hit = hitTestStar(mouseX, mouseY);
        if (hit >= 0 && hit != selectedIdx) {
            selectedIdx = hit;
            Retro64Bridge.playRomSound("SOUND_MENU_CHANGE_SELECT");
        }
        super.mouseMoved(mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int hit = hitTestStar(mouseX, mouseY);
        if (hit >= 0) {
            selectedIdx = hit;
            confirmAndLaunch();
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            confirmAndLaunch();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_A) {
            selectedIdx = (selectedIdx + COURSE_ACTS.length - 1) % COURSE_ACTS.length;
            Retro64Bridge.playRomSound("SOUND_MENU_CHANGE_SELECT");
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT || keyCode == GLFW.GLFW_KEY_D) {
            selectedIdx = (selectedIdx + 1) % COURSE_ACTS.length;
            Retro64Bridge.playRomSound("SOUND_MENU_CHANGE_SELECT");
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_SPACE) {
            confirmAndLaunch();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            Retro64Bridge.stopBackgroundMusic();
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private int hitTestStar(double mouseX, double mouseY) {
        int spacing = Math.min(54, Math.max(34, (this.width - 80) / COURSE_ACTS.length));
        int startX = this.width / 2 - (spacing * (COURSE_ACTS.length - 1)) / 2;
        int starRowY = this.height / 2 + 4;
        if (Math.abs(mouseY - starRowY) > 36) {
            return -1;
        }
        for (int i = 0; i < COURSE_ACTS.length; i++) {
            int sx = startX + i * spacing;
            if (Math.abs(mouseX - sx) <= spacing * 0.48) {
                return i;
            }
        }
        return -1;
    }

    private void confirmAndLaunch() {
        if (launched || (System.currentTimeMillis() - openMs) < 180L) {
            return;
        }
        launched = true;
        Retro64Bridge.stopBackgroundMusic();
        Retro64Bridge.playRomSound("SOUND_MENU_STAR_SOUND_LETS_A_GO");
        Sm64Network.sendToServer(new Sm64ActSelectPacket(Sm64ActSelectPacket.C2S_ENTER_COURSE_ACT, selectedIdx + 1));
        onClose();
    }
}
