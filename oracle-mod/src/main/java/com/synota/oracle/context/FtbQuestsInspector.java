package com.synota.oracle.context;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * 100% fail-safe, zero-hard-dependency reflection inspector for FTB Quests
 * ({@code dev.ftb.mods.ftbquests.quest.ServerQuestFile}).
 *
 * <p>Locates the player's current-tier mainline chapter ({@code tier_0_homestead} through
 * {@code tier_5_magitech_convergence}) and extracts the top 3-5 currently unlocked, incomplete
 * quest titles so Verity can answer "What should we do next?" with exact live questbook guidance.
 */
public final class FtbQuestsInspector {
    private static final int MAX_NEXT_QUESTS = 5;
    private static final int MAX_TITLE_CHARS = 64;

    private static volatile boolean reflectionInitialized = false;
    private static Field serverQuestFileInstanceField = null;
    private static Method getTeamDataByPlayerMethod = null;
    private static Method getTeamDataByUuidMethod = null;
    private static Method getAllChaptersMethod = null;
    private static Method getChapterGroupsMethod = null;

    // Lazily bound per runtime class (zero compile-time dependency on FTB Quests)
    private static volatile Method chapterGroupGetChaptersMethod = null;
    private static volatile Method chapterGetFilenameMethod = null;
    private static volatile Method chapterGetTitleMethod = null;
    private static volatile Method chapterGetRawTitleMethod = null;
    private static volatile Method chapterGetQuestsMethod = null;

    private static volatile Method teamDataIsCompletedMethod = null;
    private static volatile Method teamDataCanStartTasksMethod = null;
    private static volatile Method teamDataAreDepsCompleteMethod = null;

    private static volatile Method questGetTitleMethod = null;
    private static volatile Method questGetRawTitleMethod = null;
    private static volatile Method questIsOptionalMethod = null;
    private static volatile Method questGetXMethod = null;

    private FtbQuestsInspector() {}

    public record QuestProgressSummary(
            String chapterTitle,
            int completedInChapter,
            int totalInChapter,
            List<String> nextQuests
    ) {}

    private record CandidateQuest(
            String title,
            boolean optional,
            double xPos,
            int orderIndex
    ) {}

    public static QuestProgressSummary inspectNextQuests(ServerPlayer player, int partyTier) {
        if (player == null) {
            return null;
        }
        ensureReflectionInit();
        if (serverQuestFileInstanceField == null) {
            return null;
        }

        try {
            Object questFile = serverQuestFileInstanceField.get(null);
            if (questFile == null) {
                return null;
            }

            Object teamData = resolveTeamData(questFile, player);
            if (teamData == null) {
                return null;
            }

            List<Object> chapters = resolveAllChapters(questFile);
            if (chapters.isEmpty()) {
                return null;
            }

            Object targetChapter = findCurrentTierChapter(chapters, partyTier);
            if (targetChapter == null) {
                return null;
            }

            String chapterTitle = readChapterTitle(targetChapter, partyTier);
            List<Object> quests = readChapterQuests(targetChapter);
            if (quests.isEmpty()) {
                return new QuestProgressSummary(chapterTitle, 0, 0, List.of());
            }

            int totalCount = 0;
            int completedCount = 0;
            List<CandidateQuest> unlockedIncomplete = new ArrayList<>();

            for (int idx = 0; idx < quests.size(); idx++) {
                Object quest = quests.get(idx);
                if (quest == null) {
                    continue;
                }
                totalCount++;
                if (isQuestCompleted(teamData, quest)) {
                    completedCount++;
                    continue;
                }
                if (!isQuestUnlocked(teamData, quest)) {
                    continue;
                }
                String title = readQuestTitle(quest);
                if (title.isBlank()) {
                    continue;
                }
                boolean optional = isQuestOptional(quest);
                double xPos = readQuestX(quest, idx);
                unlockedIncomplete.add(new CandidateQuest(title, optional, xPos, idx));
            }

            // Mainline non-optional quests first, then left-to-right along the quest tree
            unlockedIncomplete.sort(Comparator
                    .comparing((CandidateQuest c) -> c.optional())
                    .thenComparingDouble(CandidateQuest::xPos)
                    .thenComparingInt(CandidateQuest::orderIndex));

            List<String> topTitles = new ArrayList<>(Math.min(MAX_NEXT_QUESTS, unlockedIncomplete.size()));
            for (CandidateQuest c : unlockedIncomplete) {
                if (!topTitles.contains(c.title())) {
                    topTitles.add(c.title());
                    if (topTitles.size() >= MAX_NEXT_QUESTS) {
                        break;
                    }
                }
            }

            return new QuestProgressSummary(
                    chapterTitle,
                    completedCount,
                    totalCount,
                    List.copyOf(topTitles)
            );
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Object resolveTeamData(Object questFile, ServerPlayer player) throws Exception {
        Object res = null;
        if (getTeamDataByPlayerMethod != null) {
            res = getTeamDataByPlayerMethod.invoke(questFile, player);
        } else if (getTeamDataByUuidMethod != null) {
            res = getTeamDataByUuidMethod.invoke(questFile, player.getUUID());
        }
        if (res instanceof Optional<?> opt) {
            return opt.orElse(null);
        }
        return res;
    }

    private static List<Object> resolveAllChapters(Object questFile) throws Exception {
        List<Object> out = new ArrayList<>();
        if (getAllChaptersMethod != null) {
            Object raw = getAllChaptersMethod.invoke(questFile);
            if (raw instanceof Iterable<?> iterable) {
                for (Object ch : iterable) {
                    if (ch != null) {
                        out.add(ch);
                    }
                }
                return out;
            }
        }
        if (getChapterGroupsMethod != null) {
            Object groupsRaw = getChapterGroupsMethod.invoke(questFile);
            if (groupsRaw instanceof Iterable<?> groups) {
                for (Object group : groups) {
                    if (group == null) {
                        continue;
                    }
                    Method getCh = chapterGroupGetChaptersMethod;
                    if (getCh == null || !getCh.getDeclaringClass().isInstance(group)) {
                        getCh = findNoArgMethod(group.getClass(), "getChapters");
                        chapterGroupGetChaptersMethod = getCh;
                    }
                    if (getCh == null) {
                        continue;
                    }
                    Object chList = getCh.invoke(group);
                    if (chList instanceof Iterable<?> chIter) {
                        for (Object ch : chIter) {
                            if (ch != null) {
                                out.add(ch);
                            }
                        }
                    }
                }
            }
        }
        return out;
    }

    private static Object findCurrentTierChapter(List<Object> chapters, int partyTier) {
        int clampedTier = Math.max(0, Math.min(5, partyTier));
        String filePrefix = "tier_" + clampedTier + "_";
        String exactFile = "tier_" + clampedTier;
        String titlePrefix = "tier " + clampedTier;

        Object titleFallback = null;
        for (Object chapter : chapters) {
            String filename = readChapterFilename(chapter);
            if (!filename.isBlank()) {
                String norm = filename.toLowerCase(Locale.ROOT);
                if (norm.endsWith(".snbt")) {
                    norm = norm.substring(0, norm.length() - 5);
                }
                if (norm.startsWith(filePrefix) || norm.equals(exactFile)) {
                    return chapter;
                }
            }
            if (titleFallback == null) {
                String title = readChapterTitle(chapter, clampedTier).toLowerCase(Locale.ROOT);
                if (title.startsWith(titlePrefix + ":") || title.startsWith(titlePrefix + " ")) {
                    titleFallback = chapter;
                }
            }
        }
        return titleFallback;
    }

    private static String readChapterFilename(Object chapter) {
        try {
            Method m = chapterGetFilenameMethod;
            if (m == null || !m.getDeclaringClass().isInstance(chapter)) {
                m = findNoArgMethod(chapter.getClass(), "getFilename");
                chapterGetFilenameMethod = m;
            }
            if (m != null) {
                Object res = m.invoke(chapter);
                if (res instanceof String s) {
                    return s.trim();
                }
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    private static String readChapterTitle(Object chapter, int partyTier) {
        String raw = invokeTitleMethods(chapter, true);
        if (!raw.isBlank()) {
            return raw;
        }
        return StageInspector.tierDisplayName(partyTier);
    }

    private static String readQuestTitle(Object quest) {
        return invokeTitleMethods(quest, false);
    }

    private static String invokeTitleMethods(Object target, boolean isChapter) {
        try {
            Method titleM = isChapter ? chapterGetTitleMethod : questGetTitleMethod;
            if (titleM == null || !titleM.getDeclaringClass().isInstance(target)) {
                titleM = findNoArgMethod(target.getClass(), "getTitle");
                if (isChapter) {
                    chapterGetTitleMethod = titleM;
                } else {
                    questGetTitleMethod = titleM;
                }
            }
            if (titleM != null) {
                String extracted = extractText(titleM.invoke(target));
                if (!extracted.isBlank()) {
                    return extracted;
                }
            }

            Method rawM = isChapter ? chapterGetRawTitleMethod : questGetRawTitleMethod;
            if (rawM == null || !rawM.getDeclaringClass().isInstance(target)) {
                rawM = findNoArgMethod(target.getClass(), "getRawTitle");
                if (isChapter) {
                    chapterGetRawTitleMethod = rawM;
                } else {
                    questGetRawTitleMethod = rawM;
                }
            }
            if (rawM != null) {
                return extractText(rawM.invoke(target));
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    private static List<Object> readChapterQuests(Object chapter) {
        List<Object> out = new ArrayList<>();
        try {
            Method m = chapterGetQuestsMethod;
            if (m == null || !m.getDeclaringClass().isInstance(chapter)) {
                m = findNoArgMethod(chapter.getClass(), "getQuests");
                chapterGetQuestsMethod = m;
            }
            if (m != null) {
                Object raw = m.invoke(chapter);
                if (raw instanceof Iterable<?> iter) {
                    for (Object q : iter) {
                        if (q != null) {
                            out.add(q);
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    private static boolean isQuestCompleted(Object teamData, Object quest) {
        try {
            Method m = teamDataIsCompletedMethod;
            if (m == null || !m.getDeclaringClass().isInstance(teamData)
                    || !m.getParameterTypes()[0].isAssignableFrom(quest.getClass())) {
                m = findSingleArgMethod(teamData.getClass(), "isCompleted", quest.getClass());
                teamDataIsCompletedMethod = m;
            }
            if (m != null) {
                return Boolean.TRUE.equals(m.invoke(teamData, quest));
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static boolean isQuestUnlocked(Object teamData, Object quest) {
        try {
            Method canStart = teamDataCanStartTasksMethod;
            if (canStart == null || !canStart.getDeclaringClass().isInstance(teamData)
                    || !canStart.getParameterTypes()[0].isAssignableFrom(quest.getClass())) {
                canStart = findSingleArgMethod(teamData.getClass(), "canStartTasks", quest.getClass());
                teamDataCanStartTasksMethod = canStart;
            }
            if (canStart != null) {
                return Boolean.TRUE.equals(canStart.invoke(teamData, quest));
            }

            Method deps = teamDataAreDepsCompleteMethod;
            if (deps == null || !deps.getDeclaringClass().isInstance(teamData)
                    || !deps.getParameterTypes()[0].isAssignableFrom(quest.getClass())) {
                deps = findSingleArgMethod(teamData.getClass(), "areDependenciesComplete", quest.getClass());
                teamDataAreDepsCompleteMethod = deps;
            }
            if (deps != null) {
                return Boolean.TRUE.equals(deps.invoke(teamData, quest));
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static boolean isQuestOptional(Object quest) {
        try {
            Method m = questIsOptionalMethod;
            if (m == null || !m.getDeclaringClass().isInstance(quest)) {
                m = findNoArgMethod(quest.getClass(), "isOptional");
                questIsOptionalMethod = m;
            }
            if (m != null) {
                return Boolean.TRUE.equals(m.invoke(quest));
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static double readQuestX(Object quest, int fallbackIdx) {
        try {
            Method m = questGetXMethod;
            if (m == null || !m.getDeclaringClass().isInstance(quest)) {
                m = findNoArgMethod(quest.getClass(), "getX");
                questGetXMethod = m;
            }
            if (m != null) {
                Object val = m.invoke(quest);
                if (val instanceof Number n) {
                    return n.doubleValue();
                }
            }
        } catch (Throwable ignored) {
        }
        return fallbackIdx;
    }

    private static String extractText(Object raw) {
        String text = null;
        if (raw instanceof Component comp) {
            text = comp.getString();
        } else if (raw instanceof String s) {
            text = s;
        }
        if (text == null || text.isBlank()) {
            return "";
        }
        // Strip legacy Minecraft formatting codes (§a, &a) and SNBT escaped ampersands
        String cleaned = text
                .replace("\\\\&", "&")
                .replace("\\&", "&")
                .replaceAll("§[0-9a-fk-orA-FK-OR]", "")
                .replaceAll("\\s+", " ")
                .trim();
        if (cleaned.length() > MAX_TITLE_CHARS) {
            cleaned = cleaned.substring(0, MAX_TITLE_CHARS - 3).trim() + "...";
        }
        return cleaned;
    }

    private static void ensureReflectionInit() {
        if (reflectionInitialized) {
            return;
        }
        synchronized (FtbQuestsInspector.class) {
            if (reflectionInitialized) {
                return;
            }
            try {
                Class<?> sqfClass = Class.forName("dev.ftb.mods.ftbquests.quest.ServerQuestFile");
                serverQuestFileInstanceField = sqfClass.getField("INSTANCE");

                // Match getOrCreateTeamData(Entity/Player/ServerPlayer) first, then UUID overloads
                for (Method m : sqfClass.getMethods()) {
                    if (m.getParameterCount() != 1) {
                        continue;
                    }
                    String name = m.getName();
                    Class<?> p0 = m.getParameterTypes()[0];
                    if ("getOrCreateTeamData".equals(name)) {
                        if (p0.isAssignableFrom(ServerPlayer.class)) {
                            getTeamDataByPlayerMethod = m;
                        } else if (p0.isAssignableFrom(UUID.class) && getTeamDataByUuidMethod == null) {
                            getTeamDataByUuidMethod = m;
                        }
                    } else if (("getNullableTeamData".equals(name) || "getTeamData".equals(name))
                            && p0.isAssignableFrom(UUID.class)
                            && getTeamDataByUuidMethod == null) {
                        getTeamDataByUuidMethod = m;
                    }
                }

                getAllChaptersMethod = findNoArgMethod(sqfClass, "getAllChapters");
                getChapterGroupsMethod = findNoArgMethod(sqfClass, "getChapterGroups");
            } catch (Throwable ignored) {
                serverQuestFileInstanceField = null;
                getTeamDataByPlayerMethod = null;
                getTeamDataByUuidMethod = null;
                getAllChaptersMethod = null;
                getChapterGroupsMethod = null;
            }
            reflectionInitialized = true;
        }
    }

    private static Method findNoArgMethod(Class<?> cls, String name) {
        try {
            return cls.getMethod(name);
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }

    private static Method findSingleArgMethod(Class<?> cls, String name, Class<?> argClass) {
        Method best = null;
        for (Method m : cls.getMethods()) {
            if (name.equals(m.getName()) && m.getParameterCount() == 1
                    && m.getParameterTypes()[0].isAssignableFrom(argClass)) {
                best = m;
                if (m.getParameterTypes()[0].equals(argClass)) {
                    return m;
                }
            }
        }
        return best;
    }
}
