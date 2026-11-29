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
    // 4. Painting Enter & Exit Cutscenes (Grand Lobby <-> Course Paintings)
    // =========================================================================
    private static boolean paintingEnterActive = false;
    private static int paintingEnterTicks = 0;
    private static String paintingEnterCourseId = "bob";
    private static Vec3 paintingEnterStartPos = Vec3.ZERO;
    private static Vec3 paintingEnterDir = new Vec3(-1.0, 0.0, 0.0);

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
    private static float doorFaceRad = 0.0f;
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
                // Exact 1996 camera.c intro_peach_move_camera_start_to_pipe():
                // sIntroStartToPipe* are rotated 180 deg in XZ (-x, y, -z) + offset by Green Warp Pipe (-1328, 260, 4664)!
                // sIntroPipeToDialog* are already in Castle Grounds world coordinates!
                splineStartPos = parseSpline(root, "sIntroStartToPipePosition", true);
                splineStartFocus = parseSpline(root, "sIntroStartToPipeFocus", true);
                splinePipePos = parseSpline(root, "sIntroPipeToDialogPosition", false);
                splinePipeFocus = parseSpline(root, "sIntroPipeToDialogFocus", false);
            }
        } catch (Exception ex) {
            Mario64Mod.LOGGER.warn("[mario64_dimension] Could not load intro_splines.json: {}", ex.getMessage());
        }
    }

    private static List<SplinePoint> parseSpline(JsonObject root, String key, boolean reflectAndPipeOffset) {
        if (!root.has(key)) {
            return Collections.emptyList();
        }
        List<SplinePoint> out = new ArrayList<>();
        Vec3 o = Sm64Dimension.ORIGIN_COURTYARD;
        double pipeOx = -1328.0 / Sm64Dimension.SM64_SCALE;
        double pipeOy = 260.0 / Sm64Dimension.SM64_SCALE;
        double pipeOz = 4664.0 / Sm64Dimension.SM64_SCALE;
        for (JsonElement el : root.getAsJsonArray(key)) {
            JsonArray arr = el.getAsJsonArray();
            if (arr.size() >= 5) {
                double rx = arr.get(2).getAsDouble();
                double ry = arr.get(3).getAsDouble();
                double rz = arr.get(4).getAsDouble();
                double wx = reflectAndPipeOffset ? (o.x - rx + pipeOx) : (o.x + rx);
                double wy = reflectAndPipeOffset ? (o.y + ry + pipeOy) : (o.y + ry);
                double wz = reflectAndPipeOffset ? (o.z - rz + pipeOz) : (o.z + rz);
                out.add(new SplinePoint(
                        arr.get(0).getAsInt(),
                        arr.get(1).getAsFloat(),
                        new Vec3(wx, wy, wz)
                ));
            }
        }
        return Collections.unmodifiableList(out);
    }

    /** Exact 1996 camera.c move_point_along_spline() speed step (converted from 30Hz N64 frames to 20Hz MC ticks). */
    private static float computeSplineTickDelta(List<SplinePoint> speedSpline, float curSeg) {
        int n = speedSpline.size();
        if (n < 4) {
            return 0.05f;
        }
        int seg = Mth.clamp((int) Math.floor(curSeg), 0, n - 4);
        float u = Mth.clamp(curSeg - seg, 0.0f, 1.0f);
        float sp1 = speedSpline.get(seg + 1).speed();
        float sp2 = speedSpline.get(seg + 2).speed();
        float firstSpeed = (sp1 > 0.5f) ? (1.0f / sp1) : 0.025f;
        float secondSpeed = (sp2 > 0.5f) ? (1.0f / sp2) : firstSpeed;
        float perFrame30Hz = (secondSpeed - firstSpeed) * u + firstSpeed;
        // 1 MC tick (50ms) = 1.5 N64 frames (33.3ms); clamp cleanly so no segment ever stalls!
        return Mth.clamp(perFrame30Hz * 1.5f, 0.012f, 0.25f);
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
        Retro64Bridge.playRomFanfare("SEQ_EVENT_CUTSCENE_INTRO", 640);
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

    /**
     * Exact 1996 SM64 Peach's Letter shot: looks gracefully across Peach's Castle stained-glass tower
     * against the bright N64 blue sky so 3D Princess Peach hovers upright directly over the stained glass!
     */
    private static CameraOverride getPeachLetterCamera() {
        Vec3 o = Sm64Dimension.ORIGIN_COURTYARD;
        // Peach's Castle stained-glass window sits around (0, 2100, -1850) -> MC (0, 99.1, -16.8)!
        Vec3 camPos = new Vec3(o.x - 1.5, o.y + 23.0, o.z + 11.0);
        Vec3 focus = new Vec3(o.x, o.y + 23.6, o.z - 16.5);
        return new CameraOverride(camPos, focus);
    }

    /** Places 3D Princess Peach cleanly upright in front of Peach's Castle stained-glass tower beside her letter! */
    public static Vec3 getIntroPeachWorldPos(float partialTick) {
        if (getIntroPeachAlpha() <= 0.01f) {
            return null;
        }
        CameraOverride co = getPeachLetterCamera();
        Vec3 cam = co.pos();
        Vec3 dir = co.focus().subtract(cam).normalize();
        Vec3 right = new Vec3(-dir.z, 0.0, dir.x).normalize();
        double bob = Math.sin((introStageTicks + partialTick) * 0.08) * 0.09;
        // Hover gracefully upright just right-of-center in front of the stained glass, clearly framed next to the letter!
        return cam.add(dir.scale(4.6)).add(right.scale(1.65)).add(0.0, -0.82 + bob, 0.0);
    }

    /** Places 3D Lakitu Cameraman swooping down to greet Mario as he pops out of the Green Warp Pipe! */
    public static Vec3 getIntroLakituWorldPos(float partialTick) {
        if (introStage == IntroStage.NONE || introStage == IntroStage.WAIT_FOR_CLICK || introStage == IntroStage.PEACH_LETTER) {
            return null;
        }
        Vec3 pipeWorld = Sm64Dimension.fromSm64(Sm64Dimension.ORIGIN_COURTYARD, -1328, 260, 4664);
        double t = introStageTicks + partialTick;
        if (introStage == IntroStage.LAKITU_FLYOVER) {
            int maxSeg = Math.max(1, splineStartPos.size() - 4);
            if (introSplineSeg < maxSeg - 2.5f) {
                return null;
            }
            float p = Mth.clamp((introSplineSeg - (maxSeg - 2.5f)) / 2.5f, 0.0f, 1.0f);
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
    // 4. Painting Enter Dive-In Splash & Exit Cutscenes (Grand Lobby <-> Courses)
    // =========================================================================
    /**
     * Exact 1996 SM64 Painting Dive-In Splash Animation!
     * Plays the 24-tick (1.2s) ripple + dive into the liquid canvas + smooth white fade BEFORE
     * opening the Course Star Select Screen (instead of snapping straight to the menu!).
     */
    public static void startPaintingEnterCutscene(String courseId) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (paintingEnterActive) {
            return;
        }
        paintingEnterActive = true;
        paintingEnterTicks = 0;
        paintingEnterCourseId = (courseId == null || courseId.isEmpty()) ? "bob" : courseId;
        if (player != null) {
            paintingEnterStartPos = player.position();
            // Dive straight into the painting canvas (Bob-omb painting faces +X so canvas is along -X)
            Vec3 toPainting = Sm64Dimension.LOBBY_BOB_PAINTING_CENTER.subtract(paintingEnterStartPos);
            Vec3 flat = new Vec3(toPainting.x, 0.0, toPainting.z);
            paintingEnterDir = (flat.lengthSqr() > 1e-4) ? flat.normalize() : new Vec3(-1.0, 0.0, 0.0);
            float faceRad = (float) Math.atan2(paintingEnterDir.x, paintingEnterDir.z);
            Retro64Bridge.setMarioFaceAngle(faceRad);
            Sm64ParticleManager.spawnBurst(
                    com.synota.mario64.network.Sm64ParticlePacket.WATER_SPLASH,
                    paintingEnterStartPos.x, paintingEnterStartPos.y + 0.6, paintingEnterStartPos.z,
                    8, 0.9f, 1.15f, 0xFFFFFF
            );
        }
        Retro64Bridge.playRomSound("SOUND_MENU_ENTER_HOLE");
    }

    /** Smooth 0.0 -> 1.0 bright ivory-white screen fade during the 24-tick painting jump-in splash! */
    public static float getPaintingEnterFadeAlpha() {
        if (!paintingEnterActive) {
            return 0.0f;
        }
        if (paintingEnterTicks < 6) {
            return 0.0f;
        }
        return Mth.clamp((paintingEnterTicks - 6) / 16.0f, 0.0f, 1.0f);
    }

    public static void startPaintingExitCutscene(boolean victoryStar) {
        // Cancel Star Get cutscene immediately so Mario NEVER stays stuck in ACT_STAR_DANCE_EXIT!
        starCutsceneActive = false;
        doorCutsceneActive = false;
        paintingEnterActive = false;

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
        doorExitPos = exitPos;
        doorWalkYawDeg = walkYawDeg;

        // Compute exact straight-through doorway walk direction directly from door center -> exitPos!
        Vec3 walkDir = new Vec3(exitPos.x - center.x, 0.0, exitPos.z - center.z);
        if (walkDir.lengthSqr() < 1e-4) {
            double rad = Math.toRadians(walkYawDeg);
            walkDir = new Vec3(-Math.sin(rad), 0.0, Math.cos(rad));
        } else {
            walkDir = walkDir.normalize();
        }
        // Align Mario cleanly onto the doorway centerline so he walks straight through without drifting sideways!
        doorStartPos = new Vec3(center.x - walkDir.x * 1.35, center.y, center.z - walkDir.z * 1.35);
        Vec3 side = new Vec3(-walkDir.z, 0.0, walkDir.x);
        doorCamPos = center.subtract(walkDir.scale(4.2)).add(side.scale(1.6)).add(0.0, 2.05, 0.0);

        doorFaceRad = (float) Math.atan2(walkDir.x, walkDir.z);
        Retro64Bridge.teleportMario(doorStartPos);
        Retro64Bridge.setMarioFaceAngle(doorFaceRad);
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

        doorFaceRad = (float) Math.atan2(walkDir.x, walkDir.z);
        Retro64Bridge.teleportMario(doorStartPos);
        Retro64Bridge.setMarioFaceAngle(doorFaceRad);
        Retro64Bridge.setMarioAction(starSlidingDoor ? Retro64Bridge.ACT_ENTERING_STAR_DOOR : Retro64Bridge.ACT_PUSHING_DOOR);
    }

    public static boolean isDoorCutsceneActive() {
        return doorCutsceneActive;
    }

    /** Re-applied every render frame right after libsm64's fixedUpdate so Mario NEVER turns sideways in doors! */
    public static float getActiveDoorFaceRad() {
        return doorFaceRad;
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
                || paintingEnterActive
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
                return getPeachLetterCamera();
            }
            if (introStage == IntroStage.LAKITU_FLYOVER) {
                float step = computeSplineTickDelta(splineStartFocus, introSplineSeg);
                float t = introSplineSeg + partialTick * step;
                Vec3 spPos = evalBSpline(splineStartPos, t);
                Vec3 spFoc = evalBSpline(splineStartFocus, t);
                // Smoothly blend out of Peach's stained-glass frame into the exact N64 flyover spline over first 28 ticks!
                if (introStageTicks < 28) {
                    CameraOverride letterCam = getPeachLetterCamera();
                    float b = Mth.clamp((introStageTicks + partialTick) / 28.0f, 0.0f, 1.0f);
                    float smooth = b * b * (3.0f - 2.0f * b);
                    spPos = letterCam.pos().lerp(spPos, smooth);
                    spFoc = letterCam.focus().lerp(spFoc, smooth);
                }
                return new CameraOverride(spPos, spFoc);
            }
            // PIPE_EMERGE / PIPE_RETRACT: second exact N64 spline focusing cleanly on Mario popping out of pipe!
            float step = computeSplineTickDelta(splinePipeFocus, introSplineSeg);
            float t = introSplineSeg + partialTick * step;
            Vec3 pos = evalBSpline(splinePipePos, t);
            Vec3 foc = evalBSpline(splinePipeFocus, t);
            if (player != null && introStage == IntroStage.PIPE_RETRACT) {
                foc = foc.lerp(player.position().add(0, 0.9, 0), 0.55);
            }
            return new CameraOverride(pos, foc);
        }

        // 1b. Painting Enter Dive-In Splash (watches Mario dive into the rippling liquid canvas!)
        if (paintingEnterActive) {
            Vec3 camPos = Sm64Dimension.LOBBY_NEAR_PAINTING.add(2.8, 1.9, 2.2);
            Vec3 focus = Sm64Dimension.LOBBY_BOB_PAINTING_CENTER;
            return new CameraOverride(camPos, focus);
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
                // Exact 1996 camera.c move_point_along_spline() stepping along sIntroStartToPipeFocus!
                introSplineSeg += computeSplineTickDelta(splineStartFocus, introSplineSeg);
                if (introSplineSeg >= maxSeg || introStageTicks >= 640) {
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
                introSplineSeg = Math.min(maxSeg, introSplineSeg + computeSplineTickDelta(splinePipeFocus, introSplineSeg));
                if (introStageTicks >= 32) {
                    introStage = IntroStage.PIPE_RETRACT;
                    introStageTicks = 0;
                    Retro64Bridge.playRomSound("SOUND_GENERAL_QUIET_POUND1");
                }
            } else if (introStage == IntroStage.PIPE_RETRACT) {
                int maxSeg = Math.max(1, splinePipePos.size() - 4);
                introSplineSeg = Math.min(maxSeg, introSplineSeg + computeSplineTickDelta(splinePipeFocus, introSplineSeg));
                // Smoothly retract the Green Warp Pipe completely underground over 24 ticks!
                introPipeSinkBlocks = Math.min(1.85f, (introStageTicks / 24.0f) * 1.85f);
                if (introStageTicks >= 30) {
                    introStage = IntroStage.NONE;
                    introPipeSinkBlocks = 1.85f;
                    Retro64Bridge.setMarioAction(Retro64Bridge.ACT_IDLE);
                }
            }
            return;
        }

        // 1b. Painting Enter Dive-In Splash -> opens Star Select right as screen finishes fading to white!
        if (paintingEnterActive) {
            paintingEnterTicks++;
            if (player != null && paintingEnterTicks <= 18) {
                float p = paintingEnterTicks / 18.0f;
                Vec3 pos = paintingEnterStartPos.add(
                        paintingEnterDir.x * (p * 1.15),
                        Math.sin(p * Math.PI) * 0.45,
                        paintingEnterDir.z * (p * 1.15)
                );
                Retro64Bridge.teleportMario(pos);
            }
            if (paintingEnterTicks == 8) {
                Sm64ParticleManager.spawnBurst(
                        com.synota.mario64.network.Sm64ParticlePacket.SPARKLE,
                        Sm64Dimension.LOBBY_BOB_PAINTING_CENTER.x + 0.5,
                        Sm64Dimension.LOBBY_BOB_PAINTING_CENTER.y,
                        Sm64Dimension.LOBBY_BOB_PAINTING_CENTER.z,
                        8, 1.1f, 1.0f, 0xFFF3B0
                );
            }
            if (paintingEnterTicks >= 24) {
                paintingEnterActive = false;
                String cid = paintingEnterCourseId;
                mc.setScreen(new Sm64StarSelectScreen(cid));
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
            // Re-apply doorway face angle every tick so libsm64 ACT_PUSHING_DOOR NEVER rotates Mario sideways!
            Retro64Bridge.setMarioFaceAngle(doorFaceRad);
            int walkStart = doorIsArrivalClose ? 1 : (doorUnlockingStar ? 16 : 6);
            int walkEnd = doorTotalTicks - 10;
            if (!doorIsArrivalClose && doorUnlockingStar && doorTicks == 16) {
                Retro64Bridge.setMarioAction(doorIsStarSliding ? Retro64Bridge.ACT_ENTERING_STAR_DOOR : Retro64Bridge.ACT_PUSHING_DOOR);
                Retro64Bridge.setMarioFaceAngle(doorFaceRad);
            }
            if (doorTicks >= walkStart && doorTicks <= walkEnd) {
                float f = (doorTicks - walkStart) / (float) Math.max(1, walkEnd - walkStart);
                float smooth = f * f * (3.0f - 2.0f * f);
                Vec3 pos = doorStartPos.lerp(doorExitPos, smooth);
                Retro64Bridge.teleportMario(pos);
                Retro64Bridge.setMarioFaceAngle(doorFaceRad);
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
                Retro64Bridge.setMarioFaceAngle(doorFaceRad);
            }
        }
    }

    public static void resetAll() {
        introStage = IntroStage.NONE;
        introPipeSinkBlocks = 1.85f;
        dialogLines = Collections.emptyList();
        dialogPage = 0;
        starCutsceneActive = false;
        paintingEnterActive = false;
        paintingExitActive = false;
        chompCutsceneActive = false;
        doorCutsceneActive = false;
        doorIsArrivalClose = false;
    }
}
