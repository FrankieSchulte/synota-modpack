package com.synota.mario64.client.sm64;

import com.synota.mario64.compat.Retro64Bridge;
import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.network.Sm64ActSelectPacket;
import com.synota.mario64.network.Sm64Network;
import net.minecraft.client.Minecraft;

import java.util.Collections;
import java.util.List;

/**
 * Manages authentic 1996 SM64 client-side presentation states:
 *  1. Opening Peach's Letter + Lakitu Intro Cutscene (first Courtyard entry or /sm64 intro)
 *  2. Readable 1996 Wooden Signpost Dialog Box (paginated 4 lines per page!)
 *  3. Course Clear Star Dance -> automatic Course 1 exit back to Peach's Castle Lobby!
 */
public final class Sm64CutsceneController {
    // 1. Opening Peach Letter + Lakitu Intro Cutscene
    private static boolean introActive = false;
    private static long introStartMs = 0L;
    private static final long INTRO_LETTER_MS = 4800L;
    private static final long INTRO_TOTAL_MS = 7600L;
    private static boolean introPlayedThisSession = false;

    // 2. Active Wooden Signpost Dialog Box
    private static List<String> dialogLines = Collections.emptyList();
    private static int dialogPage = 0;
    private static final int LINES_PER_PAGE = 4;

    // 3. Star Dance -> Course 1 Exit Cutscene
    private static int starExitCountdownTicks = -1;

    private Sm64CutsceneController() {}

    public static void triggerOpeningIntroIfFirstTime() {
        if (introPlayedThisSession) {
            return;
        }
        startOpeningIntro();
    }

    public static void startOpeningIntro() {
        introPlayedThisSession = true;
        introActive = true;
        introStartMs = System.currentTimeMillis();
        Retro64Bridge.playRomFanfare("SEQ_EVENT_PEACH_MESSAGE", 160);
    }

    public static boolean isIntroActive() {
        if (!introActive) {
            return false;
        }
        long elapsed = System.currentTimeMillis() - introStartMs;
        if (elapsed >= INTRO_TOTAL_MS) {
            introActive = false;
            Retro64Bridge.playRomSound("SOUND_MENU_EXIT_PIPE");
            return false;
        }
        return true;
    }

    public static long getIntroElapsedMs() {
        return System.currentTimeMillis() - introStartMs;
    }

    public static boolean isShowingPeachLetter() {
        return isIntroActive() && getIntroElapsedMs() < INTRO_LETTER_MS;
    }

    public static void skipIntro() {
        if (introActive) {
            introActive = false;
            Retro64Bridge.playRomSound("SOUND_MENU_EXIT_PIPE");
        }
    }

    // =========================================================================
    // Readable 1996 Wooden Signpost Dialog Box
    // =========================================================================
    public static void openDialog(List<String> lines) {
        if (lines == null || lines.isEmpty()) {
            return;
        }
        dialogLines = lines;
        dialogPage = 0;
        Retro64Bridge.playRomSound("SOUND_MENU_MESSAGE_APPEAR");
    }

    public static boolean isDialogOpen() {
        return !dialogLines.isEmpty();
    }

    public static List<String> getCurrentDialogPageLines() {
        if (dialogLines.isEmpty()) {
            return Collections.emptyList();
        }
        int start = dialogPage * LINES_PER_PAGE;
        int end = Math.min(dialogLines.size(), start + LINES_PER_PAGE);
        if (start >= dialogLines.size()) {
            return Collections.emptyList();
        }
        return dialogLines.subList(start, end);
    }

    public static boolean hasMoreDialogPages() {
        return (dialogPage + 1) * LINES_PER_PAGE < dialogLines.size();
    }

    public static void advanceOrCloseDialog() {
        if (dialogLines.isEmpty()) {
            return;
        }
        if (hasMoreDialogPages()) {
            dialogPage++;
            Retro64Bridge.playRomSound("SOUND_MENU_MESSAGE_NEXT_PAGE");
        } else {
            closeDialog();
        }
    }

    public static void closeDialog() {
        if (!dialogLines.isEmpty()) {
            dialogLines = Collections.emptyList();
            dialogPage = 0;
            Retro64Bridge.playRomSound("SOUND_MENU_MESSAGE_DISAPPEAR");
        }
    }

    // =========================================================================
    // Star Get Victory Dance -> Automatic Course Exit (unless No-Exit Star like 100-Coin Star!)
    // =========================================================================
    public static void startStarGetSequence(boolean exitsCourse) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && Sm64Dimension.isMushroomKingdom(mc.level)) {
            Sm64Dimension.Zone zone = Sm64Dimension.detectZone(mc.player.getZ());
            boolean shouldExit = exitsCourse && (zone == Sm64Dimension.Zone.BOBOMB);
            // Play Mario's authentic 1996 Star Dance animation (ACT_STAR_DANCE_EXIT vs ACT_STAR_DANCE_NO_EXIT)!
            Retro64Bridge.triggerStarDanceAnimation(shouldExit);
            if (shouldExit) {
                starExitCountdownTicks = 76; // 3.8s star fanfare + victory dance, then cleanly exit to Lobby!
            }
        }
    }

    public static void tick() {
        if (starExitCountdownTicks > 0) {
            starExitCountdownTicks--;
            if (starExitCountdownTicks == 0) {
                starExitCountdownTicks = -1;
                Sm64Network.sendToServer(new Sm64ActSelectPacket(Sm64ActSelectPacket.C2S_EXIT_COURSE_AFTER_STAR, 0));
            }
        }
    }

    public static void resetAll() {
        introActive = false;
        dialogLines = Collections.emptyList();
        dialogPage = 0;
        starExitCountdownTicks = -1;
    }
}
