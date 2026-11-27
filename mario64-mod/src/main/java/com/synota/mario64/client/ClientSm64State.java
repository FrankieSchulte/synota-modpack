package com.synota.mario64.client;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Client-side state for the minimal N64 HUD, Course Clear banner, move combo indicator,
 * and SM64 screen-wipe transitions.
 */
public final class ClientSm64State {
    private static final Set<String> COLLECTED_STARS = new HashSet<>();
    private static int courseCoins = 0;
    private static int redCoins = 0;
    private static String zoneName = "Peach's Castle Courtyard";
    private static boolean inCourseOne = false;

    // Move combo indicator badge
    private static String activeMoveLabel = "";
    private static int activeMoveColor = 0xFFD93D;
    private static long activeMoveStartMs = 0L;
    private static final long MOVE_BADGE_DURATION_MS = 1400L;

    // Course Clear Star celebration banner
    private static String starBannerTitle = "";
    private static boolean starBannerNew = true;
    private static long starBannerStartMs = 0L;
    private static final long STAR_BANNER_DURATION_MS = 4600L;

    // Screen-wipe transition (PIPE_CIRCLE | PAINTING_SPLASH | DOOR_FADE)
    private static byte transitionType = 0;
    private static String transitionSubtitle = "";
    private static long transitionStartMs = 0L;
    private static final long TRANSITION_DURATION_MS = 950L;

    private ClientSm64State() {}

    public static void syncHud(Set<String> stars, int coins, int red, String zone, boolean courseOne) {
        COLLECTED_STARS.clear();
        COLLECTED_STARS.addAll(stars);
        courseCoins = coins;
        redCoins = red;
        zoneName = zone;
        inCourseOne = courseOne;
    }

    public static Set<String> getCollectedStars() {
        return Collections.unmodifiableSet(COLLECTED_STARS);
    }

    public static boolean hasCollectedStar(String starId) {
        return COLLECTED_STARS.contains(starId);
    }

    public static int getStarCount() {
        return COLLECTED_STARS.size();
    }

    public static int getCourseCoins() {
        return courseCoins;
    }

    public static int getRedCoins() {
        return redCoins;
    }

    public static String getZoneName() {
        return zoneName;
    }

    public static boolean isInCourseOne() {
        return inCourseOne;
    }

    public static void triggerMoveBadge(String label, int colorRgb) {
        activeMoveLabel = label;
        activeMoveColor = colorRgb;
        activeMoveStartMs = System.currentTimeMillis();
    }

    public static String getActiveMoveLabel(long nowMs) {
        if (activeMoveLabel.isEmpty() || nowMs - activeMoveStartMs > MOVE_BADGE_DURATION_MS) {
            return "";
        }
        return activeMoveLabel;
    }

    public static float getActiveMoveProgress(long nowMs) {
        return Math.min(1.0f, Math.max(0.0f, (nowMs - activeMoveStartMs) / (float) MOVE_BADGE_DURATION_MS));
    }

    public static int getActiveMoveColor() {
        return activeMoveColor;
    }

    public static void triggerStarBanner(String title, boolean isNewStar, Set<String> updatedStars) {
        COLLECTED_STARS.clear();
        COLLECTED_STARS.addAll(updatedStars);
        starBannerTitle = title;
        starBannerNew = isNewStar;
        starBannerStartMs = System.currentTimeMillis();
    }

    public static boolean isStarBannerActive(long nowMs) {
        return !starBannerTitle.isEmpty() && (nowMs - starBannerStartMs) < STAR_BANNER_DURATION_MS;
    }

    public static String getStarBannerTitle() {
        return starBannerTitle;
    }

    public static boolean isStarBannerNew() {
        return starBannerNew;
    }

    public static float getStarBannerProgress(long nowMs) {
        return Math.min(1.0f, Math.max(0.0f, (nowMs - starBannerStartMs) / (float) STAR_BANNER_DURATION_MS));
    }

    public static void triggerTransition(byte type, String subtitle) {
        transitionType = type;
        transitionSubtitle = subtitle;
        transitionStartMs = System.currentTimeMillis();
    }

    public static boolean isTransitionActive(long nowMs) {
        return transitionStartMs > 0L && (nowMs - transitionStartMs) < TRANSITION_DURATION_MS;
    }

    public static byte getTransitionType() {
        return transitionType;
    }

    public static String getTransitionSubtitle() {
        return transitionSubtitle;
    }

    public static float getTransitionProgress(long nowMs) {
        return Math.min(1.0f, Math.max(0.0f, (nowMs - transitionStartMs) / (float) TRANSITION_DURATION_MS));
    }
}
