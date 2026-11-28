package com.synota.mario64.client.sm64;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.compat.Retro64Bridge;
import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64StageRegistry;
import com.synota.mario64.entity.ChainChompEntity;
import com.synota.mario64.network.Sm64ActSelectPacket;
import com.synota.mario64.network.Sm64Network;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Authentic 1996 Super Mario 64 Cutscene, Camera Lock & Dialog Controller!
 * Directly evaluates the exact 1996 N64 data & state machines from sm64-master:
 *  1. Opening Intro Cutscene (click-to-start -> Peach's Letter DIALOG_020 -> exact N64 cubic B-Spline
 *     camera swoop sIntroStartToPipe -> sIntroPipeToDialog -> Mario jumping out of Green Warp Pipe
 *     ACT_EMERGE_FROM_PIPE -> pipe smoothly sinking underground!)
 *  2. Star Get Cutscene (locks camera in front of Mario + turns Mario to face camera -> clean ACT_IDLE
 *     reset for no-exit stars, or Painting Exit Cutscene for Course 1 stars!)
 *  3. Painting Exit Cutscene (Mario leaps out of Bob-omb Painting ACT_EXIT_AIRBORNE -> lands -> adjusts
 *     hat ACT_EXIT_LAND_SAVE_DIALOG -> unlocks cleanly to ACT_IDLE!)
 *  4. Chain Chomp Freed Cutscene (locks camera onto Chain Chomp snapping free & smashing the Iron Gate!)
 *  5. Castle Door & Star Door Cutscene (locks camera & input while Mario opens/unlocks & walks through!)
 *  6. Wooden Signpost & Star Door Dialog Boxes (paginated 4 lines/page, Attack/Destroy key only!)
 */
public final class Sm64CutsceneController {
    public record CameraOverride(Vec3 pos, Vec3 focus) {}

    private record SplinePoint(int index, float speed, Vec3 worldPos) {}

    private static final ResourceLocation INTRO_SPLINES_ID =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "sm64/intro_splines.json");

    // Exact N64 Opening Intro spline data loaded from intro_splines.json
    private static boolean splinesLoaded = false;
    private static List<String> peachLetterLines = List.of(
            "Dear Mario:", "Please come to the", "castle. I've baked",
            "a cake for you.", "Yours truly--", "Princess Toadstool"
    );
    private static List<SplinePoint> splineStartPos = Collections.emptyList();
    private static List<SplinePoint> splineStartFocus = Collections.emptyList();
    private static List<SplinePoint> splinePipePos = Collections.emptyList();
    private static List<SplinePoint> splinePipeFocus = Collections.emptyList();

    // =========================================================================
    // 1. Opening Intro Cutscene state machine
    // =========================================================================
    private enum IntroStage {
        NONE,
        WAIT_FOR_CLICK,
        PEACH_LETTER,
        LAKITU_FLYOVER,
        PIPE_EMERGE,
        PIPE_RETRACT
    }

    private static IntroStage introStage = IntroStage.NONE;
    private static boolean introPlayedThisSession = false;
    private static float introSplineSeg = 0.0f;
    private static int introStageTicks = 0;
    private static float introPipeSinkBlocks = 0.0f;

    // =========================================================================
    // 2. Active Dialog Box (Wooden Signposts & Locked Star Doors)
    // =========================================================================
    private static List<String> dialogLines = Collections.emptyList();
    private static int dialogPage = 0;
    private static boolean dialogFromSignpost = false;
    private static final int LINES_PER_PAGE = 4;

    // =========================================================================
    // 3. Star Get Cutscene state
    // =========================================================================
    private static boolean starCutsceneActive = false;
    private static boolean starCutsceneExitsCourse = false;
    private static int starCutsceneTicks = 0;
    private static Vec3 starCamPos = null;
    private static Vec3 starCamFocus = null;
    private static float starMarioFaceRad = 0.0f;

    // =========================================================================
    // 4. Painting Exit Cutscene state (Course 1 -> Grand Lobby)
    // =========================================================================
    private static boolean paintingExitActive = false;
    private static boolean paintingExitVictory = true;
    private static int paintingExitTicks = 0;
    private static boolean paintingExitLanded = false;
    private static int paintingExitLandTicks = 0;

    // =========================================================================
    // 5. Chain Chomp Freed Cutscene state
    // =========================================================================
    private static boolean chompCutsceneActive = false;
    private static int chompCutsceneTicks = 0;

    // =========================================================================
    // 6. Real 1996 Castle Door / Star Door Cutscene state
    // =========================================================================
    private static boolean doorCutsceneActive = false;
    private static boolean doorIsStarSliding = false;
    private static boolean doorUnlockingStar = false;
    private static boolean doorIsArrivalClose = false;
    private static int doorTicks = 0;
    private static int doorTotalTicks = 46;
    private static Vec3 doorCenter = Vec3.ZERO;
    private static Vec3 doorStartPos = Vec3.ZERO;
    private static Vec3 doorExitPos = Vec3.ZERO;
    private static float doorWalkYawDeg = 0.0f;
    private static Vec3 doorCamPos = Vec3.ZERO;

    private Sm64CutsceneController() {}

    // =========================================================================
    // JSON Loading (exact 1996 intro splines & Peach's Letter DIALOG_020)
    // =========================================================================
    private static void ensureSplinesLoaded() {
        if (splinesLoaded) {
            return;
        }
        splinesLoaded = true;
        try (InputStream stream = Sm64RomTextureLoader.openModResource(
                INTRO_SPLINES_ID, "/assets/mario64_dimension/sm64/intro_splines.json")) {
            if (stream == null) {
                return;
            }
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                if (root.has("letter_lines")) {
                    List<String> lines = new ArrayList<>();
                    for (JsonElement el : root.getAsJsonArray("letter_lines")) {
                        lines.add(el.getAsString());
                    }
                    if (!lines.isEmpty()) {
                        peachLetterLines = Collections.unmodifiableList(lines);
                    }
                }
                splineStartPos = parseSpline(root, "sIntroStartToPipePosition");
                splineStartFocus = parseSpline(root, "sIntroStartToPipeFocus");
                splinePipePos = parseSpline(root, "sIntroPipeToDialogPosition");
                splinePipeFocus = parseSpline(root, "sIntroPipeToDialogFocus");
            }
        } catch (Exception ex) {
            Mario64Mod.LOGGER.warn("[mario64_dimension] Could not load intro_splines.json: {}", ex.getMessage());
        }
    }

    private static List<SplinePoint> parseSpline(JsonObject root, String key) {
        if (!root.has(key)) {
            return Collections.emptyList();
        }
        List<SplinePoint> out = new ArrayList<>();
        Vec3 o = Sm64Dimension.ORIGIN_COURTYARD;
        for (JsonElement el : root.getAsJsonArray(key)) {
            JsonArray arr = el.getAsJsonArray();
            if (arr.size() >= 5) {
                out.add(new SplinePoint(
                        arr.get(0).getAsInt(),
                        arr.get(1).getAsFloat(),
                        new Vec3(o.x + arr.get(2).getAsDouble(), o.y + arr.get(3).getAsDouble(), o.z + arr.get(4).getAsDouble())
                ));
            }
        }
        return Collections.unmodifiableList(out);
    }

    /** Evaluates an authentic 1996 N64 uniform cubic B-spline at continuous segment parameter `t`. */
    private static Vec3 evalBSpline(List<SplinePoint> pts, float t) {
        int n = pts.size();
        if (n == 0) {
            return Sm64Dimension.COURTYARD_SPAWN.add(0, 4, 8);
        }
        if (n < 4) {
            return pts.get(0).worldPos();
        }
        int maxSeg = n - 4;
        float clamped = Mth.clamp(t, 0.0f, (float) maxSeg);
        int idx = Math.min(maxSeg, (int) clamped);
        float u = clamped - idx;
        if (idx == maxSeg && clamped >= maxSeg) {
            u = 1.0f;
        }
        float u2 = u * u;
        float u3 = u2 * u;
        float om = 1.0f - u;
        double b0 = (om * om * om) / 6.0;
        double b1 = (3.0 * u3 - 6.0 * u2 + 4.0) / 6.0;
        double b2 = (-3.0 * u3 + 3.0 * u2 + 3.0 * u + 1.0) / 6.0;
        double b3 = u3 / 6.0;

        Vec3 p0 = pts.get(idx).worldPos();
        Vec3 p1 = pts.get(idx + 1).worldPos();
        Vec3 p2 = pts.get(idx + 2).worldPos();
        Vec3 p3 = pts.get(idx + 3).worldPos();
        return new Vec3(
                p0.x * b0 + p1.x * b1 + p2.x * b2 + p3.x * b3,
                p0.y * b0 + p1.y * b1 + p2.y * b2 + p3.y * b3,
                p0.z * b0 + p1.z * b1 + p2.z * b2 + p3.z * b3
        );
    }

    // =========================================================================
    // 1. Opening Intro Cutscene public API
    // =========================================================================
    public static void triggerOpeningIntroIfFirstTime() {
        if (introPlayedThisSession) {
            return;
        }
        startOpeningIntro(true);
    }

    public static void startOpeningIntro(boolean waitForClick) {
        ensureSplinesLoaded();
        introPlayedThisSession = true;
        introSplineSeg = 0.0f;
        introStageTicks = 0;
        introPipeSinkBlocks = 0.0f;
        Retro64Bridge.stopBackgroundMusic();
        if (waitForClick) {
            introStage = IntroStage.WAIT_FOR_CLICK;
        } else {
            beginPeachLetter();
        }
    }

    public static void confirmIntroStart() {
        if (introStage == IntroStage.WAIT_FOR_CLICK) {
            beginPeachLetter();
        }
    }

    private static void beginPeachLetter() {
        introStage = IntroStage.PEACH_LETTER;
        introStageTicks = 0;
        Retro64Bridge.playRomFanfare("SEQ_EVENT_PEACH_MESSAGE", 240);
        Retro64Bridge.playRomSound("SOUND_PEACH_DEAR_MCHAR");
    }

    public static void advancePeachLetter() {
        if (introStage != IntroStage.PEACH_LETTER) {
            return;
        }
        introStage = IntroStage.LAKITU_FLYOVER;
        introSplineSeg = 0.0f;
        introStageTicks = 0;
        Retro64Bridge.playRomSound("SOUND_MENU_MESSAGE_DISAPPEAR");
        Retro64Bridge.playRomFanfare("SEQ_EVENT_CUTSCENE_INTRO", 320);
    }

    public static boolean isIntroActive() {
        return introStage != IntroStage.NONE;
    }

    public static boolean isWaitingForIntroStart() {
        return introStage == IntroStage.WAIT_FOR_CLICK;
    }

    public static boolean isShowingPeachLetter() {
        return introStage == IntroStage.PEACH_LETTER;
    }

    /** Matches print_peach_letter_message() gCutsceneMsgFade fade-in (0.0 -> 1.0 over ~18 ticks). */
    public static float getPeachLetterAlpha() {
        if (introStage != IntroStage.PEACH_LETTER) {
            return 0.0f;
        }
        return Mth.clamp(introStageTicks / 18.0f, 0.0f, 1.0f);
    }

    /**
     * Exact 1996 intro_peach.inc.c translucent Princess Peach fade-in over Peach's Castle stained-glass
     * window while her letter is read, then smooth fade-out as Lakitu starts the Courtyard flyover!
     */
    public static float getIntroPeachAlpha() {
        if (introStage == IntroStage.PEACH_LETTER) {
            if (introStageTicks < 10) {
                return 0.0f;
            }
            return Mth.clamp((introStageTicks - 10) / 28.0f, 0.0f, 0.86f);
        }
        if (introStage == IntroStage.LAKITU_FLYOVER && introStageTicks < 20) {
            return 0.86f * (1.0f - (introStageTicks / 20.0f));
        }
        return 0.0f;
    }

    /** Places 3D Princess Peach cleanly in front of the intro camera over Peach's Castle stained glass. */
    public static Vec3 getIntroPeachWorldPos(float partialTick) {
        if (getIntroPeachAlpha() <= 0.01f) {
            return null;
        }
        ensureSplinesLoaded();
        Vec3 cam = evalBSpline(splineStartPos, 0.0f);
        Vec3 foc = evalBSpline(splineStartFocus, 0.0f);
        Vec3 dir = foc.subtract(cam);
        if (dir.lengthSqr() < 1e-4) {
            dir = new Vec3(0.0, 0.0, -1.0);
        } else {
            dir = dir.normalize();
        }
        Vec3 right = new Vec3(-dir.z, 0.0, dir.x).normalize();
        double bob = Math.sin((introStageTicks + partialTick) * 0.09) * 0.12;
        return cam.add(dir.scale(5.0)).add(right.scale(1.55)).add(0.0, -0.95 + bob, 0.0);
    }

    /** Places 3D Lakitu Cameraman swooping down to greet Mario as he pops out of the Green Warp Pipe! */
    public static Vec3 getIntroLakituWorldPos(float partialTick) {
        if (introStage == IntroStage.NONE || introStage == IntroStage.WAIT_FOR_CLICK || introStage == IntroStage.PEACH_LETTER) {
            return null;
        }
        Vec3 pipeWorld = Sm64Dimension.fromSm64(Sm64Dimension.ORIGIN_COURTYARD, -1328, 260, 4664);
        double t = introStageTicks + partialTick;
        if (introStage == IntroStage.LAKITU_FLYOVER) {
            if (introStageTicks < 115) {
                return null;
            }
            float p = Mth.clamp((float) ((t - 115.0) / 60.0), 0.0f, 1.0f);
            float ease = p * p * (3.0f - 2.0f * p);
            Vec3 highStart = pipeWorld.add(6.5, 9.5, -10.0);
            Vec3 hoverEnd = pipeWorld.add(2.4, 3.1, -3.2);
            return highStart.lerp(hoverEnd, ease);
        }
        if (introStage == IntroStage.PIPE_EMERGE) {
            double bob = Math.sin(t * 0.18) * 0.18;
            return pipeWorld.add(2.2, 2.9 + bob, -3.0);
        }
        // PIPE_RETRACT: Lakitu glides gracefully back up and behind Mario to assume normal gameplay camera!
        float p = Mth.clamp((float) (t / 28.0), 0.0f, 1.0f);
        float ease = p * p;
        return pipeWorld.add(2.2 - ease * 2.2, 2.9 + ease * 3.8, -3.0 + ease * 7.5);
    }

    public static List<String> getPeachLetterLines() {
        ensureSplinesLoaded();
        return peachLetterLines;
    }

    /** Hides Mario underground inside the Green Warp Pipe until Stage 3 (PIPE_EMERGE)! */
    public static boolean isMarioHiddenInPipe() {
        return introStage == IntroStage.WAIT_FOR_CLICK
                || introStage == IntroStage.PEACH_LETTER
                || introStage == IntroStage.LAKITU_FLYOVER;
    }

    /** Green Arrival Warp Pipe is ONLY rendered during the opening intro, then retracts completely underground! */
    public static boolean isIntroPipeVisible() {
        return introStage != IntroStage.NONE && introPipeSinkBlocks < 1.82f;
    }

    public static float getIntroPipeSinkBlocks() {
        return introPipeSinkBlocks;
    }

    // =========================================================================
    // 2. Dialog Box API (Wooden Signposts & Star Door rejection)
    // =========================================================================
    public static void openDialog(List<String> lines) {
        openDialog(lines, false);
    }

    public static void openSignDialog(List<String> lines) {
        openDialog(lines, true);
    }

    private static void openDialog(List<String> lines, boolean fromSignpost) {
        if (lines == null || lines.isEmpty()) {
            return;
        }
        dialogLines = lines;
        dialogPage = 0;
        dialogFromSignpost = fromSignpost;
        Retro64Bridge.playRomSound("SOUND_MENU_MESSAGE_APPEAR");
    }

    public static void closeSignDialogIfOpen() {
        if (dialogFromSignpost && !dialogLines.isEmpty()) {
            closeDialog();
        }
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
            dialogFromSignpost = false;
            Retro64Bridge.playRomSound("SOUND_MENU_MESSAGE_DISAPPEAR");
        }
    }

    // =========================================================================
    // 3. Star Get Victory Cutscene (Camera Locked + Mario Faces Camera!)
    // =========================================================================
    public static void startStarGetSequence(boolean exitsCourse) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !Sm64Dimension.isMushroomKingdom(mc.level)) {
            return;
        }
        boolean shouldExit = exitsCourse && Sm64StageRegistry.detectStage(player.position()).isCourse();

        // Position locked camera cleanly in front of Mario looking right at him, and turn Mario to face camera!
        float curYawRad = Retro64Bridge.getMarioFaceAngle();
        double fwdX = Math.sin(curYawRad);
        double fwdZ = Math.cos(curYawRad);
        Vec3 mp = player.position();
        starCamPos = new Vec3(mp.x + fwdX * 3.4, mp.y + 1.35, mp.z + fwdZ * 3.4);
        starCamFocus = new Vec3(mp.x, mp.y + 0.92, mp.z);
        // Face directly toward camera (atan2(dx, dz) in SM64 radians!)
        starMarioFaceRad = (float) Math.atan2(starCamPos.x - mp.x, starCamPos.z - mp.z);

        starCutsceneActive = true;
        starCutsceneExitsCourse = shouldExit;
        starCutsceneTicks = 0;

        Retro64Bridge.setMarioFaceAngle(starMarioFaceRad);
        Retro64Bridge.triggerStarDanceAnimation(shouldExit);
    }

    // =========================================================================
    // 4. Painting Exit Cutscene (Course 1 -> Grand Lobby)
    // =========================================================================
    public static void startPaintingExitCutscene(boolean victoryStar) {
        // Cancel Star Get cutscene immediately so Mario NEVER stays stuck in ACT_STAR_DANCE_EXIT!
        starCutsceneActive = false;
        doorCutsceneActive = false;

        paintingExitActive = true;
        paintingExitVictory = victoryStar;
        paintingExitTicks = 0;
        paintingExitLanded = false;
        paintingExitLandTicks = 0;

        // Spawn right at Bob-omb Painting canvas, facing +X (+PI/2 in SM64 radians) & leap out!
        Vec3 exitOrigin = Sm64Dimension.LOBBY_PAINTING_EXIT_POS;
        Retro64Bridge.teleportMario(exitOrigin);
        Retro64Bridge.setMarioFaceAngle((float) (Math.PI * 0.5));
        Retro64Bridge.setMarioAction(Retro64Bridge.ACT_EXIT_AIRBORNE);
        Retro64Bridge.launchMarioVelocity(new Vec3(0.32, 0.30, 0.0));
        Retro64Bridge.playRomSound("SOUND_MCHAR_WAAAOOOW");
    }

    // =========================================================================
    // 5. Chain Chomp Freed Cutscene
    // =========================================================================
    public static void startChainChompFreedCutscene() {
        chompCutsceneActive = true;
        chompCutsceneTicks = 0;
        Retro64Bridge.playRomFanfare("SEQ_EVENT_SOLVE_PUZZLE", 70);
        Retro64Bridge.playRomSound("SOUND_GENERAL_CHAIN_CHOMP1");
    }

    // =========================================================================
    // 6. Real 1996 Castle Door / Star Door Cutscene
    // =========================================================================
    public static void startDoorCutscene(
            boolean starSlidingDoor,
            boolean unlockingStarDoor,
            Vec3 center,
            float walkYawDeg,
            Vec3 exitPos
    ) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        doorCutsceneActive = true;
        doorIsStarSliding = starSlidingDoor;
        doorUnlockingStar = unlockingStarDoor;
        doorIsArrivalClose = false;
        doorTicks = 0;
        doorTotalTicks = unlockingStarDoor ? 58 : 44;
        doorCenter = center;
        doorStartPos = player.position();
        doorExitPos = exitPos;
        doorWalkYawDeg = walkYawDeg;

        // Place cinematic camera slightly behind & to the side of the doorway looking through!
        Vec3 walkDir = new Vec3(exitPos.x - doorStartPos.x, 0.0, exitPos.z - doorStartPos.z);
        if (walkDir.lengthSqr() < 1e-4) {
            walkDir = new Vec3(0.0, 0.0, -1.0);
        } else {
            walkDir = walkDir.normalize();
        }
        Vec3 side = new Vec3(-walkDir.z, 0.0, walkDir.x);
        doorCamPos = center.subtract(walkDir.scale(4.2)).add(side.scale(1.6)).add(0.0, 2.05, 0.0);

        float faceRad = (float) Math.atan2(walkDir.x, walkDir.z);
        Retro64Bridge.setMarioFaceAngle(faceRad);
        if (unlockingStarDoor) {
            Retro64Bridge.setMarioAction(Retro64Bridge.ACT_UNLOCKING_STAR_DOOR);
            Retro64Bridge.playRomSound("SOUND_GENERAL_STAR_DOOR_OPEN");
            Retro64Bridge.playRomFanfare("SEQ_EVENT_SOLVE_PUZZLE", 50);
        } else if (starSlidingDoor) {
            Retro64Bridge.setMarioAction(Retro64Bridge.ACT_ENTERING_STAR_DOOR);
            Retro64Bridge.playRomSound("SOUND_GENERAL_STAR_DOOR_OPEN");
        } else {
            Retro64Bridge.setMarioAction(Retro64Bridge.ACT_PUSHING_DOOR);
            Retro64Bridge.playRomSound("SOUND_GENERAL_OPEN_WOOD_DOOR");
        }
    }

    /**
     * Exact 1996 SM64 destination-room Door Closing Cutscene!
     * Spawns Mario right in the open destination doorway, steps him cleanly forward into the room
     * while the double doors swing shut behind him, then hands control back with Lakitu behind him!
     */
    public static void startDoorArrivalCloseCutscene(
            boolean starSlidingDoor,
            Vec3 center,
            float walkYawDeg,
            Vec3 stepOutPos
    ) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        doorCutsceneActive = true;
        doorIsStarSliding = starSlidingDoor;
        doorUnlockingStar = false;
        doorIsArrivalClose = true;
        doorTicks = 0;
        doorTotalTicks = 28;
        doorCenter = center;
        doorStartPos = new Vec3(center.x, stepOutPos.y, center.z);
        doorExitPos = stepOutPos;
        doorWalkYawDeg = walkYawDeg;

        Vec3 walkDir = new Vec3(stepOutPos.x - center.x, 0.0, stepOutPos.z - center.z);
        if (walkDir.lengthSqr() < 1e-4) {
            double rad = Math.toRadians(walkYawDeg);
            walkDir = new Vec3(-Math.sin(rad), 0.0, Math.cos(rad));
        } else {
            walkDir = walkDir.normalize();
        }
        Vec3 side = new Vec3(-walkDir.z, 0.0, walkDir.x);
        // Classic 1996 SM64 arrival shot: camera ahead & slightly off-axis watching Mario step out as doors swing shut!
        doorCamPos = stepOutPos.add(walkDir.scale(4.1)).add(side.scale(1.65)).add(0.0, 2.05, 0.0);

        float faceRad = (float) Math.atan2(walkDir.x, walkDir.z);
        Retro64Bridge.teleportMario(doorStartPos);
        Retro64Bridge.setMarioFaceAngle(faceRad);
        Retro64Bridge.setMarioAction(starSlidingDoor ? Retro64Bridge.ACT_ENTERING_STAR_DOOR : Retro64Bridge.ACT_PUSHING_DOOR);
    }

    public static void cancelDoorCutsceneOnWarp() {
        if (doorCutsceneActive && !doorIsArrivalClose) {
            doorCutsceneActive = false;
            Retro64Bridge.setMarioAction(Retro64Bridge.ACT_IDLE);
        }
    }

    // =========================================================================
    // Unified Status & Camera Lock Queries
    // =========================================================================
    public static boolean isAnyCutsceneActive() {
        return introStage != IntroStage.NONE
                || starCutsceneActive
                || paintingExitActive
                || chompCutsceneActive
                || doorCutsceneActive;
    }

    public static boolean isCinemaCutsceneActive() {
        return starCutsceneActive || paintingExitActive || chompCutsceneActive || doorCutsceneActive;
    }

    public static boolean isInputLocked() {
        return isAnyCutsceneActive() || isDialogOpen();
    }

    public static boolean isCameraLocked() {
        return isAnyCutsceneActive();
    }

    /**
     * Returns the exact locked camera position & look-at target for Sm64CameraController whenever
     * ANY 1996 SM64 cutscene is playing, or null for normal Lakitu player control!
     */
    public static CameraOverride getActiveCameraOverride(float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        // 1. Opening Intro Cutscene (exact N64 cubic B-Splines!)
        if (introStage != IntroStage.NONE) {
            ensureSplinesLoaded();
            if (introStage == IntroStage.WAIT_FOR_CLICK || introStage == IntroStage.PEACH_LETTER) {
                return new CameraOverride(evalBSpline(splineStartPos, 0.0f), evalBSpline(splineStartFocus, 0.0f));
            }
            if (introStage == IntroStage.LAKITU_FLYOVER) {
                float t = introSplineSeg + partialTick * 0.115f;
                return new CameraOverride(evalBSpline(splineStartPos, t), evalBSpline(splineStartFocus, t));
            }
            // PIPE_EMERGE / PIPE_RETRACT: second exact N64 spline focusing cleanly on Mario popping out of pipe!
            float t = introSplineSeg + partialTick * 0.14f;
            Vec3 pos = evalBSpline(splinePipePos, t);
            Vec3 foc = evalBSpline(splinePipeFocus, t);
            if (player != null && introStage == IntroStage.PIPE_RETRACT) {
                foc = foc.lerp(player.position().add(0, 0.9, 0), 0.55);
            }
            return new CameraOverride(pos, foc);
        }

        // 2. Star Get Cutscene (locked in front of Mario!)
        if (starCutsceneActive && starCamPos != null && starCamFocus != null) {
            return new CameraOverride(starCamPos, starCamFocus);
        }

        // 3. Painting Exit Cutscene (inside Bob-omb painting room watching Mario fly out & adjust hat!)
        if (paintingExitActive && player != null) {
            Vec3 camPos = Sm64Dimension.LOBBY_NEAR_PAINTING.add(3.6, 2.15, 2.65);
            Vec3 focus = new Vec3(
                    Mth.lerp(partialTick, player.xo, player.getX()),
                    Mth.lerp(partialTick, player.yo, player.getY()) + 0.95,
                    Mth.lerp(partialTick, player.zo, player.getZ())
            );
            return new CameraOverride(camPos, focus);
        }

        // 4. Chain Chomp Freed Cutscene (tracks Chain Chomp lunging through the Iron Gate!)
        if (chompCutsceneActive && mc.level != null) {
            Vec3 gatePos = Sm64Dimension.CHAIN_CHOMP_GATE_POS;
            Vec3 camPos = Sm64Dimension.fromSm64(Sm64Dimension.ORIGIN_BOBOMB, -350, 1280, 1150);
            Vec3 focus = gatePos.add(0.0, 2.2, 0.0);
            List<ChainChompEntity> chomps = mc.level.getEntitiesOfClass(ChainChompEntity.class,
                    new AABB(gatePos.x - 24, gatePos.y - 10, gatePos.z - 24, gatePos.x + 24, gatePos.y + 18, gatePos.z + 24));
            if (!chomps.isEmpty() && chompCutsceneTicks < 52) {
                ChainChompEntity cc = chomps.get(0);
                Vec3 ccPos = new Vec3(
                        Mth.lerp(partialTick, cc.xo, cc.getX()),
                        Mth.lerp(partialTick, cc.yo, cc.getY()) + 1.0,
                        Mth.lerp(partialTick, cc.zo, cc.getZ())
                );
                focus = ccPos.lerp(gatePos.add(0, 2.0, 0), 0.35);
            } else {
                // Pan onto Star #2 glowing behind the smashed gate!
                focus = Sm64Dimension.CHAIN_CHOMP_STAR_POS;
            }
            return new CameraOverride(camPos, focus);
        }

        // 5. Real 1996 Door Cutscene (locked looking smoothly through the doorway!)
        if (doorCutsceneActive) {
            Vec3 focus = (player != null)
                    ? doorCenter.add(0, 1.0, 0).lerp(player.position().add(0, 0.9, 0), 0.45)
                    : doorCenter.add(0, 1.0, 0);
            return new CameraOverride(doorCamPos, focus);
        }

        return null;
    }

    // =========================================================================
    // Per-Tick Cutscene Sequencer (20 TPS)
    // =========================================================================
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        // 1. Opening Intro Cutscene
        if (introStage != IntroStage.NONE) {
            introStageTicks++;
            if (introStage == IntroStage.WAIT_FOR_CLICK || introStage == IntroStage.PEACH_LETTER) {
                // Keep Mario tucked cleanly at pipe spawn while waiting
                if (player != null) {
                    Retro64Bridge.teleportMario(Sm64Dimension.COURTYARD_SPAWN);
                }
            } else if (introStage == IntroStage.LAKITU_FLYOVER) {
                int maxSeg = Math.max(1, splineStartPos.size() - 4);
                int curIdx = Mth.clamp((int) introSplineSeg, 0, Math.max(0, splineStartPos.size() - 1));
                float sp = splineStartPos.isEmpty() ? 20.0f : Math.max(12.0f, splineStartPos.get(curIdx).speed());
                // Match authentic ~8.5s castle flyover duration
                introSplineSeg += (sp / 185.0f);
                if (introSplineSeg >= maxSeg || introStageTicks >= 175) {
                    introStage = IntroStage.PIPE_EMERGE;
                    introSplineSeg = 0.0f;
                    introStageTicks = 0;
                    // Pop Mario straight out of the Green Warp Pipe!
                    Vec3 pipeTop = Sm64Dimension.fromSm64(Sm64Dimension.ORIGIN_COURTYARD, -1328, 320, 4664);
                    Retro64Bridge.teleportMario(pipeTop);
                    Retro64Bridge.setMarioFaceAngle((float) Math.PI); // Facing -Z straight toward Peach's Castle!
                    Retro64Bridge.setMarioAction(Retro64Bridge.ACT_EMERGE_FROM_PIPE);
                    Retro64Bridge.launchMarioVelocity(new Vec3(0.0, 0.56, -0.14));
                    Retro64Bridge.playRomSound("SOUND_MENU_EXIT_PIPE");
                }
            } else if (introStage == IntroStage.PIPE_EMERGE) {
                int maxSeg = Math.max(1, splinePipePos.size() - 4);
                introSplineSeg = Math.min(maxSeg, introSplineSeg + 0.14f);
                if (introStageTicks >= 28) {
                    introStage = IntroStage.PIPE_RETRACT;
                    introStageTicks = 0;
                    Retro64Bridge.playRomSound("SOUND_GENERAL_QUIET_POUND1");
                }
            } else if (introStage == IntroStage.PIPE_RETRACT) {
                int maxSeg = Math.max(1, splinePipePos.size() - 4);
                introSplineSeg = Math.min(maxSeg, introSplineSeg + 0.12f);
                // Smoothly retract the Green Warp Pipe completely underground over 24 ticks!
                introPipeSinkBlocks = Math.min(1.85f, (introStageTicks / 24.0f) * 1.85f);
                if (introStageTicks >= 28) {
                    introStage = IntroStage.NONE;
                    introPipeSinkBlocks = 1.85f;
                    Retro64Bridge.setMarioAction(Retro64Bridge.ACT_IDLE);
                }
            }
            return;
        }

        // 2. Star Get Cutscene
        if (starCutsceneActive) {
            starCutsceneTicks++;
            // Re-lock Mario facing camera during the victory pose!
            if (starCutsceneTicks <= 12 || starCutsceneTicks % 6 == 0) {
                Retro64Bridge.setMarioFaceAngle(starMarioFaceRad);
            }
            if (starCutsceneTicks >= 76) {
                starCutsceneActive = false;
                if (starCutsceneExitsCourse) {
                    Sm64Network.sendToServer(new Sm64ActSelectPacket(Sm64ActSelectPacket.C2S_EXIT_COURSE_AFTER_STAR, 0));
                } else {
                    // Explicitly clear ACT_STAR_DANCE_NO_EXIT -> ACT_IDLE so Mario NEVER gets stuck!
                    Retro64Bridge.setMarioAction(Retro64Bridge.ACT_IDLE);
                }
            }
            return;
        }

        // 3. Painting Exit Cutscene (Course 1 -> Grand Lobby)
        if (paintingExitActive && player != null) {
            paintingExitTicks++;
            if (!paintingExitLanded) {
                // Arc cleanly out of the painting until touching the Lobby room floor (~Y = 82.85)!
                if (paintingExitTicks > 6 && (player.onGround() || player.getY() <= Sm64Dimension.LOBBY_NEAR_PAINTING.y + 0.25 || paintingExitTicks >= 28)) {
                    paintingExitLanded = true;
                    paintingExitLandTicks = 0;
                    if (paintingExitVictory) {
                        // Authentic 1996 SM64: Mario lands from the painting & adjusts his cap!
                        Vec3 camPos = Sm64Dimension.LOBBY_NEAR_PAINTING.add(3.6, 2.15, 2.65);
                        float faceCam = (float) Math.atan2(camPos.x - player.getX(), camPos.z - player.getZ());
                        Retro64Bridge.setMarioFaceAngle(faceCam);
                        Retro64Bridge.setMarioAction(Retro64Bridge.ACT_EXIT_LAND_SAVE_DIALOG);
                        Retro64Bridge.playRomSound("SOUND_MCHAR_OKEY_DOKEY");
                    } else {
                        Retro64Bridge.setMarioAction(Retro64Bridge.ACT_IDLE);
                    }
                }
            } else {
                paintingExitLandTicks++;
                int hold = paintingExitVictory ? 34 : 12;
                if (paintingExitLandTicks >= hold) {
                    paintingExitActive = false;
                    // Guarantee clean transition back to idle standing control!
                    Retro64Bridge.setMarioAction(Retro64Bridge.ACT_IDLE);
                }
            }
            return;
        }

        // 4. Chain Chomp Freed Cutscene
        if (chompCutsceneActive) {
            chompCutsceneTicks++;
            if (chompCutsceneTicks == 34) {
                Retro64Bridge.playRomSound("SOUND_GENERAL_STAR_APPEARS");
            }
            if (chompCutsceneTicks >= 78) {
                chompCutsceneActive = false;
            }
            return;
        }

        // 5. Real 1996 Castle Door / Star Door Cutscene (both exit walk-through & destination arrival close!)
        if (doorCutsceneActive && player != null) {
            doorTicks++;
            int walkStart = doorIsArrivalClose ? 1 : (doorUnlockingStar ? 16 : 6);
            int walkEnd = doorTotalTicks - 10;
            if (!doorIsArrivalClose && doorUnlockingStar && doorTicks == 16) {
                Retro64Bridge.setMarioAction(doorIsStarSliding ? Retro64Bridge.ACT_ENTERING_STAR_DOOR : Retro64Bridge.ACT_PUSHING_DOOR);
            }
            if (doorTicks >= walkStart && doorTicks <= walkEnd) {
                float f = (doorTicks - walkStart) / (float) Math.max(1, walkEnd - walkStart);
                float smooth = f * f * (3.0f - 2.0f * f);
                Vec3 pos = doorStartPos.lerp(doorExitPos, smooth);
                Retro64Bridge.teleportMario(pos);
                if (!Retro64Bridge.isRetro64MarioActive()) {
                    player.setPos(pos.x, pos.y, pos.z);
                }
            }
            if (doorTicks == doorTotalTicks - 10) {
                Retro64Bridge.playRomSound(doorIsStarSliding ? "SOUND_GENERAL_STAR_DOOR_CLOSE" : "SOUND_GENERAL_CLOSE_WOOD_DOOR");
            }
            if (doorTicks >= doorTotalTicks) {
                doorCutsceneActive = false;
                doorIsArrivalClose = false;
                Retro64Bridge.setMarioAction(Retro64Bridge.ACT_IDLE);
            }
        }
    }

    public static void resetAll() {
        introStage = IntroStage.NONE;
        introPipeSinkBlocks = 1.85f;
        dialogLines = Collections.emptyList();
        dialogPage = 0;
        starCutsceneActive = false;
        paintingExitActive = false;
        chompCutsceneActive = false;
        doorCutsceneActive = false;
        doorIsArrivalClose = false;
    }
}
