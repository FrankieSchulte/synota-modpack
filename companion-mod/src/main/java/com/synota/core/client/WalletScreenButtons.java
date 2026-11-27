package com.synota.core.client;

import com.synota.core.SynotaCore;
import com.synota.core.economy.LightmansWalletBridge;
import com.synota.core.economy.TerrariaCoinHelper;
import com.synota.core.network.SynotaNetwork;
import com.synota.core.network.WalletActionPacket;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Method;
import java.util.Locale;

/**
 * Injects two crisp Frontier-styled utility buttons above Lightman's Currency's WalletScreen
 * (working for ALL wallet tiers starting from Basic Leather Wallet):
 * 1. "Auto Pick-Up: ON/OFF" — toggles wallet NBT synota_auto_pickup (routes picked-up coins into wallet & condenses 100:1)
 * 2. "Break Down" — losslessly splits 1 coin into 100 (64 + 36) lower-tier coins (Click: lowest tier · Shift+Click: highest tier)
 */
@Mod.EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
public final class WalletScreenButtons {
    private static volatile boolean autoPickupState = true;
    private static FrontierWalletButton activeAutoPickupButton = null;

    private WalletScreenButtons() {}

    public static void applyServerState(boolean enabled) {
        autoPickupState = enabled;
        if (activeAutoPickupButton != null) {
            activeAutoPickupButton.setMessage(Component.literal(enabled ? "Auto Pick-Up: ON" : "Auto Pick-Up: OFF"));
            activeAutoPickupButton.setActiveIndicator(enabled);
        }
    }

    @SubscribeEvent
    public static void onScreenInitPost(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        if (!isLightmansWalletScreen(screen)) {
            activeAutoPickupButton = null;
            return;
        }
        if (!(screen instanceof AbstractContainerScreen<?> cs)) return;

        // Read immediate local fallback state from client menu wallet NBT to avoid 1-frame flicker
        autoPickupState = readInitialClientAutoPickup(cs);

        int guiLeft = cs.getGuiLeft();
        int guiTop = cs.getGuiTop();
        int guiW = cs.getXSize();
        int guiH = cs.getYSize();

        int autoW = 98;
        int breakW = 70;
        int gap = 4;
        int totalW = autoW + gap + breakW;
        int btnH = 18;

        // Position cleanly above the wallet GUI header (falls back below GUI on ultra-short windows)
        int startX = guiLeft + Math.max(0, (guiW - totalW) / 2);
        int startY = (guiTop >= btnH + 6) ? (guiTop - btnH - 4) : (guiTop + guiH + 4);

        FrontierWalletButton autoBtn = new FrontierWalletButton(
                startX,
                startY,
                autoW,
                btnH,
                Component.literal(autoPickupState ? "Auto Pick-Up: ON" : "Auto Pick-Up: OFF"),
                btn -> SynotaNetwork.sendToServer(new WalletActionPacket(WalletActionPacket.Action.TOGGLE_AUTO_PICKUP)),
                true
        );
        autoBtn.setActiveIndicator(autoPickupState);
        autoBtn.setTooltip(Tooltip.create(Component.literal(
                "Toggle automatic coin pickup into your equipped wallet (with 100:1 condensing).\nWhen OFF, picked-up coins go to your inventory."
        )));

        FrontierWalletButton breakBtn = new FrontierWalletButton(
                startX + autoW + gap,
                startY,
                breakW,
                btnH,
                Component.literal("Break Down"),
                btn -> SynotaNetwork.sendToServer(new WalletActionPacket(
                        Screen.hasShiftDown()
                                ? WalletActionPacket.Action.BREAK_DOWN_HIGHEST
                                : WalletActionPacket.Action.BREAK_DOWN_LOWEST
                )),
                false
        );
        breakBtn.setTooltip(Tooltip.create(Component.literal(
                "Losslessly split 1 coin into 100 (64 + 36) lower-tier coins.\nClick: Lowest breakable tier (e.g. 1 Silver → 100 Copper)\nShift+Click: Highest breakable tier"
        )));

        activeAutoPickupButton = autoBtn;
        event.addListener(autoBtn);
        event.addListener(breakBtn);

        // Request authoritative NBT state from server immediately on open
        SynotaNetwork.sendToServer(new WalletActionPacket(WalletActionPacket.Action.QUERY_STATE));
    }

    private static boolean isLightmansWalletScreen(Screen screen) {
        if (screen == null) return false;
        String name = screen.getClass().getName().toLowerCase(Locale.ROOT);
        return name.contains("lightmanscurrency") && name.contains("wallet");
    }

    private static boolean readInitialClientAutoPickup(AbstractContainerScreen<?> screen) {
        Object menu = screen.getMenu();
        if (menu != null) {
            for (String methodName : new String[]{"getWallet", "getWalletItem"}) {
                try {
                    Method m = menu.getClass().getMethod(methodName);
                    Object res = m.invoke(menu);
                    if (res instanceof ItemStack st && TerrariaCoinHelper.isLightmansWallet(st)) {
                        return LightmansWalletBridge.isAutoPickupEnabled(st);
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        return true;
    }

    /**
     * Frontier Guild styled compact button matching Synota Core's obsidian & brass HUD theme.
     */
    private static final class FrontierWalletButton extends Button {
        private final boolean hasToggleDot;
        private boolean activeIndicator = true;

        FrontierWalletButton(int x, int y, int width, int height, Component message, OnPress onPress, boolean hasToggleDot) {
            super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
            this.hasToggleDot = hasToggleDot;
        }

        void setActiveIndicator(boolean active) {
            this.activeIndicator = active;
        }

        @Override
        public void renderWidget(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
            boolean hovered = this.isHoveredOrFocused();
            long now = Util.getMillis();

            int primaryRgb;
            int accentRgb;
            if (hasToggleDot) {
                primaryRgb = activeIndicator
                        ? (hovered ? 0x6FE39A : 0x4BB874)
                        : (hovered ? FrontierTheme.BRASS_BRIGHT : FrontierTheme.BRASS_MID);
                accentRgb = activeIndicator ? 0xB8FFD0 : FrontierTheme.TEXT_MUTED;
            } else {
                primaryRgb = hovered ? FrontierTheme.BRASS_BRIGHT : FrontierTheme.BRASS_MID;
                accentRgb = hovered ? 0xFFF2B2 : FrontierTheme.BRASS_BRIGHT;
            }

            float shimmer = hovered ? ((now % 2600L) / 2600.0f) : ((now % 7000L) / 7000.0f);
            FrontierTheme.drawFrontierPanel(gg, getX(), getY(), width, height, 0.94f, primaryRgb, accentRgb, shimmer, false);

            Font font = Minecraft.getInstance().font;
            String label = getMessage().getString();
            float scale = 0.78f;

            if (hasToggleDot) {
                int dotCol = activeIndicator ? 0x62E68F : 0x7A8499;
                int dotX = getX() + 5;
                int dotY = getY() + (height / 2) - 2;
                gg.fill(dotX, dotY, dotX + 4, dotY + 4, FrontierTheme.withAlpha(dotCol, 0.95f));
                if (activeIndicator) {
                    gg.fill(dotX + 1, dotY + 1, dotX + 3, dotY + 3, FrontierTheme.withAlpha(0xFFFFFF, 0.65f));
                }
                int textX = getX() + 12;
                int textY = getY() + Math.round((height - 7 * scale) / 2.0f);
                gg.pose().pushPose();
                gg.pose().translate(textX, textY, 0.0f);
                gg.pose().scale(scale, scale, 1.0f);
                gg.drawString(font, label, 0, 0, FrontierTheme.withAlpha(hovered ? 0xFFFFFF : accentRgb, 0.98f), true);
                gg.pose().popPose();
            } else {
                int textW = Math.round(font.width(label) * scale);
                int textX = getX() + (width - textW) / 2;
                int textY = getY() + Math.round((height - 7 * scale) / 2.0f);
                gg.pose().pushPose();
                gg.pose().translate(textX, textY, 0.0f);
                gg.pose().scale(scale, scale, 1.0f);
                gg.drawString(font, label, 0, 0, FrontierTheme.withAlpha(hovered ? 0xFFFFFF : accentRgb, 0.98f), true);
                gg.pose().popPose();
            }
        }
    }
}
