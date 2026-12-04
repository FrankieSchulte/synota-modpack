package com.synota.core.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;

import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;

/**
 * Universal client-side typing detector used to lock InvMove movement keys whenever the player
 * is typing in ANY text field — including JEI's overlay search box ({@code GuiTextFieldFilter},
 * which extends {@link EditBox} outside the active {@link Screen}'s child hierarchy), nested
 * container text boxes, Creative Search, FTB Library text boxes, and mod config inputs.
 */
public final class SynotaTypingLockTracker {
    private static final List<WeakReference<EditBox>> FOCUSED_EDIT_BOXES = new LinkedList<>();
    private static WeakReference<Screen> lastTrackedScreen = new WeakReference<>(null);
    private static volatile boolean ftbChecked = false;
    private static volatile Class<?> ftbScreenWrapperClass = null;
    private static volatile Method ftbGetGuiMethod = null;
    private static volatile Method ftbGetFocusedWidgetMethod = null;

    private SynotaTypingLockTracker() {}

    public static synchronized void onEditBoxFocusChanged(EditBox box, boolean focused) {
        if (box == null) return;
        syncCurrentScreen();
        if (focused) {
            pruneAndMaybeAdd(box);
        } else {
            removeBox(box);
        }
    }

    public static synchronized void onEditBoxInput(EditBox box) {
        if (box == null) return;
        syncCurrentScreen();
        if (box.isFocused() && box.isVisible() && box.isActive()) {
            pruneAndMaybeAdd(box);
        }
    }

    public static synchronized boolean isAnyTextInputFocused(Screen screen) {
        Minecraft mc = Minecraft.getInstance();
        if (screen == null || mc == null) {
            FOCUSED_EDIT_BOXES.clear();
            return false;
        }
        syncCurrentScreen();

        // 1. Check any globally focused EditBox (catches JEI GuiTextFieldFilter & all overlay boxes!)
        Iterator<WeakReference<EditBox>> it = FOCUSED_EDIT_BOXES.iterator();
        while (it.hasNext()) {
            EditBox box = it.next().get();
            if (box == null || !box.isFocused() || !box.isVisible() || !box.isActive()) {
                it.remove();
                continue;
            }
            if (box.canConsumeInput()) {
                return true;
            }
        }

        // 2. Recursively inspect the active screen's focused widget chain & nested children
        if (hasFocusedTextWidget(screen, 0)) {
            return true;
        }

        // 3. Check FTB Library ScreenWrapper focused text widgets
        return isFtbTextBoxFocused(screen);
    }

    public static void releaseMovementKeys() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.options == null) return;
        Options opts = mc.options;
        opts.keyUp.setDown(false);
        opts.keyDown.setDown(false);
        opts.keyLeft.setDown(false);
        opts.keyRight.setDown(false);
        opts.keyJump.setDown(false);
        opts.keySprint.setDown(false);
    }

    private static void syncCurrentScreen() {
        Minecraft mc = Minecraft.getInstance();
        Screen current = mc != null ? mc.screen : null;
        if (current != lastTrackedScreen.get()) {
            FOCUSED_EDIT_BOXES.clear();
            lastTrackedScreen = new WeakReference<>(current);
        }
    }

    private static void pruneAndMaybeAdd(EditBox target) {
        boolean found = false;
        Iterator<WeakReference<EditBox>> it = FOCUSED_EDIT_BOXES.iterator();
        while (it.hasNext()) {
            EditBox existing = it.next().get();
            if (existing == null) {
                it.remove();
            } else if (existing == target) {
                found = true;
            }
        }
        if (!found) {
            FOCUSED_EDIT_BOXES.add(new WeakReference<>(target));
        }
    }

    private static void removeBox(EditBox target) {
        FOCUSED_EDIT_BOXES.removeIf(ref -> {
            EditBox b = ref.get();
            return b == null || b == target;
        });
    }

    private static boolean hasFocusedTextWidget(GuiEventListener listener, int depth) {
        if (listener == null || depth > 8) return false;
        if (listener instanceof EditBox eb) {
            return eb.isFocused() && eb.isVisible() && eb.isActive() && eb.canConsumeInput();
        }
        if (listener instanceof MultiLineEditBox mlb) {
            return mlb.isFocused() && mlb.visible && mlb.active;
        }
        if (listener instanceof ContainerEventHandler container) {
            GuiEventListener focused = container.getFocused();
            if (focused != null && focused != listener && hasFocusedTextWidget(focused, depth + 1)) {
                return true;
            }
            for (GuiEventListener child : container.children()) {
                if (child == null || child == listener) continue;
                if (child instanceof EditBox eb && eb.isFocused() && eb.isVisible() && eb.isActive() && eb.canConsumeInput()) {
                    return true;
                }
                if (child instanceof MultiLineEditBox mlb && mlb.isFocused() && mlb.visible && mlb.active) {
                    return true;
                }
                if (child instanceof ContainerEventHandler && hasFocusedTextWidget(child, depth + 1)) {
                    return true;
                }
                if (child.isFocused() && isTextWidgetClassName(child.getClass().getSimpleName())) {
                    return true;
                }
            }
        }
        return listener.isFocused() && isTextWidgetClassName(listener.getClass().getSimpleName());
    }

    private static boolean isTextWidgetClassName(String simpleName) {
        if (simpleName == null || simpleName.isEmpty()) return false;
        String lower = simpleName.toLowerCase(Locale.ROOT);
        return lower.contains("editbox")
                || lower.contains("textfield")
                || lower.contains("textbox")
                || lower.contains("searchbox")
                || lower.contains("searchbar")
                || lower.contains("textinput");
    }

    private static boolean isFtbTextBoxFocused(Screen screen) {
        if (!ftbChecked) {
            ftbChecked = true;
            try {
                ftbScreenWrapperClass = Class.forName("dev.ftb.mods.ftblibrary.ui.ScreenWrapper");
                ftbGetGuiMethod = ftbScreenWrapperClass.getMethod("getGui");
                Class<?> baseScreen = Class.forName("dev.ftb.mods.ftblibrary.ui.BaseScreen");
                ftbGetFocusedWidgetMethod = baseScreen.getMethod("getFocusedWidget");
            } catch (Throwable ignored) {
                ftbScreenWrapperClass = null;
            }
        }
        if (ftbScreenWrapperClass == null || !ftbScreenWrapperClass.isInstance(screen)) {
            return false;
        }
        try {
            Object gui = ftbGetGuiMethod.invoke(screen);
            if (gui == null) return false;
            Object focused = ftbGetFocusedWidgetMethod.invoke(gui);
            if (focused == null) return false;
            return isTextWidgetClassName(focused.getClass().getSimpleName());
        } catch (Throwable ignored) {
            return false;
        }
    }
}
