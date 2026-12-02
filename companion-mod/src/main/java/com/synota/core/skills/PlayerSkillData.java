package com.synota.core.skills;

import com.synota.core.attachment.SynotaAttachments;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Per-player persistent state for Synota's Roguelike Combat Mastery system.
 * Tracks per-category levels, XP, perk ranks, exact per-level choice history (enabling targeted
 * level rerolls via Reroll Points), pending 3-card drafts, and weapon/pick subcategory affinities.
 */
public final class PlayerSkillData {
    public static final String NBT_ROOT = "synota_roguelike_skills";
    public static final int MAX_LEVEL_CAP = 50;

    public record LevelChoice(int level, String perkId) {
        public CompoundTag toTag() {
            CompoundTag t = new CompoundTag();
            t.putInt("level", level);
            t.putString("perk", perkId);
            return t;
        }

        public static LevelChoice fromTag(CompoundTag t) {
            return new LevelChoice(t.getInt("level"), t.getString("perk"));
        }
    }

    public record PendingDraft(
            SkillCategory category,
            int levelReached,
            boolean legendaryGuaranteed,
            List<String> offerIds,
            boolean isReroll,
            String replacingPerkId
    ) {
        public CompoundTag toTag() {
            CompoundTag t = new CompoundTag();
            t.putString("category", category.id);
            t.putInt("level", levelReached);
            t.putBoolean("legendary", legendaryGuaranteed);
            t.putBoolean("reroll", isReroll);
            t.putString("replacing", replacingPerkId == null ? "" : replacingPerkId);
            ListTag list = new ListTag();
            for (String id : offerIds) {
                list.add(StringTag.valueOf(id));
            }
            t.put("offers", list);
            return t;
        }

        public static PendingDraft fromTag(CompoundTag t) {
            SkillCategory cat = SkillCategory.byId(t.getString("category"));
            int lvl = t.getInt("level");
            boolean leg = t.getBoolean("legendary") || t.getBoolean("mythic") || SkillRegistry.isGuaranteedLegendaryLevel(lvl);
            boolean reroll = t.getBoolean("reroll");
            String rep = t.getString("replacing");
            List<String> offers = new ArrayList<>();
            ListTag list = t.getList("offers", Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) {
                String id = list.getString(i);
                if (SkillRegistry.get(id) != null) {
                    offers.add(id);
                }
            }
            return new PendingDraft(cat, lvl, leg, Collections.unmodifiableList(offers), reroll, rep);
        }
    }

    private final int[] levels = new int[SkillCategory.values().length];
    private final int[] xp = new int[SkillCategory.values().length];
    private final Map<String, Integer> perkRanks = new LinkedHashMap<>();
    private final Map<SkillCategory, List<LevelChoice>> levelHistory = new EnumMap<>(SkillCategory.class);
    private final List<PendingDraft> pendingDrafts = new ArrayList<>();
    private final PerkSubcategory[] lastUsedSubcategory = new PerkSubcategory[SkillCategory.values().length];
    private final PerkSubcategory[] lastPickedSubcategory = new PerkSubcategory[SkillCategory.values().length];
    private int rerollPoints = 0;
    private long undyingCooldownUntilMs = 0L;

    public PlayerSkillData() {
        for (SkillCategory c : SkillCategory.values()) {
            levelHistory.put(c, new ArrayList<>());
        }
    }

    public static int getTierCap(int partyTier) {
        if (partyTier <= 0) return 5;
        return Math.min(MAX_LEVEL_CAP, partyTier * 10);
    }

    public static int xpRequiredForNextLevel(int currentLevel) {
        int lvl = Math.max(0, currentLevel);
        return (int) Math.round(70.0 + lvl * 28.0 + lvl * lvl * 1.6);
    }

    public int getLevel(SkillCategory cat) {
        return levels[cat.ordinal()];
    }

    public void setLevel(SkillCategory cat, int level) {
        levels[cat.ordinal()] = Math.max(0, Math.min(MAX_LEVEL_CAP, level));
    }

    public int getXp(SkillCategory cat) {
        return xp[cat.ordinal()];
    }

    public void setXp(SkillCategory cat, int value) {
        xp[cat.ordinal()] = Math.max(0, value);
    }

    public int getTotalLevels() {
        int sum = 0;
        for (int l : levels) sum += l;
        return sum;
    }

    public int getRerollPoints() {
        return rerollPoints;
    }

    public void setRerollPoints(int points) {
        this.rerollPoints = Math.max(0, points);
    }

    public void addRerollPoints(int delta) {
        this.rerollPoints = Math.max(0, this.rerollPoints + delta);
    }

    public long getUndyingCooldownUntilMs() {
        return undyingCooldownUntilMs;
    }

    public void setUndyingCooldownUntilMs(long epochMs) {
        this.undyingCooldownUntilMs = Math.max(0L, epochMs);
    }

    public PerkSubcategory getLastUsedSubcategory(SkillCategory cat) {
        return lastUsedSubcategory[cat.ordinal()];
    }

    public void setLastUsedSubcategory(SkillCategory cat, PerkSubcategory sub) {
        if (cat != null && sub != null && sub.category == cat) {
            lastUsedSubcategory[cat.ordinal()] = sub;
        }
    }

    public PerkSubcategory getLastPickedSubcategory(SkillCategory cat) {
        return lastPickedSubcategory[cat.ordinal()];
    }

    public void setLastPickedSubcategory(SkillCategory cat, PerkSubcategory sub) {
        if (cat != null && sub != null && sub.category == cat) {
            lastPickedSubcategory[cat.ordinal()] = sub;
        }
    }

    public int getPerkRank(String perkId) {
        return perkRanks.getOrDefault(perkId, 0);
    }

    public Map<String, Integer> getPerkRanksView() {
        return Collections.unmodifiableMap(perkRanks);
    }

    public void addPerkRank(String perkId) {
        SkillPerk perk = SkillRegistry.get(perkId);
        if (perk == null) return;
        int cur = perkRanks.getOrDefault(perkId, 0);
        if (cur < perk.maxRank) {
            perkRanks.put(perkId, cur + 1);
        }
    }

    public void decrementPerkRank(String perkId) {
        if (perkId == null || perkId.isEmpty()) return;
        int cur = perkRanks.getOrDefault(perkId, 0);
        if (cur <= 1) {
            perkRanks.remove(perkId);
        } else {
            perkRanks.put(perkId, cur - 1);
        }
    }

    public List<LevelChoice> getLevelHistory(SkillCategory cat) {
        return Collections.unmodifiableList(levelHistory.getOrDefault(cat, List.of()));
    }

    public LevelChoice findLevelChoice(SkillCategory cat, int level) {
        for (LevelChoice lc : levelHistory.getOrDefault(cat, List.of())) {
            if (lc.level() == level) return lc;
        }
        return null;
    }

    public void recordLevelChoice(SkillCategory cat, int level, String perkId) {
        List<LevelChoice> list = levelHistory.computeIfAbsent(cat, k -> new ArrayList<>());
        list.removeIf(lc -> lc.level() == level);
        list.add(new LevelChoice(level, perkId));
        list.sort(Comparator.comparingInt(LevelChoice::level));
    }

    public boolean hasPendingRerollFor(SkillCategory cat, int level) {
        for (PendingDraft d : pendingDrafts) {
            if (d.isReroll() && d.category() == cat && d.levelReached() == level) return true;
        }
        return false;
    }

    public List<PendingDraft> getPendingDrafts() {
        return Collections.unmodifiableList(pendingDrafts);
    }

    public boolean hasPendingDrafts() {
        return !pendingDrafts.isEmpty();
    }

    public PendingDraft peekNextDraft() {
        return pendingDrafts.isEmpty() ? null : pendingDrafts.get(0);
    }

    public int countPendingDraftsFor(SkillCategory category) {
        int count = 0;
        for (PendingDraft d : pendingDrafts) {
            if (d.category() == category) count++;
        }
        return count;
    }

    public void enqueueDraft(PendingDraft draft) {
        if (draft != null && !draft.offerIds().isEmpty()) {
            pendingDrafts.add(draft);
        }
    }

    public void enqueueDraftFront(PendingDraft draft) {
        if (draft != null && !draft.offerIds().isEmpty()) {
            pendingDrafts.add(0, draft);
        }
    }

    public PendingDraft pollDraft(int index) {
        if (index < 0 || index >= pendingDrafts.size()) return null;
        return pendingDrafts.remove(index);
    }

    public void replacePendingDrafts(List<PendingDraft> updated) {
        pendingDrafts.clear();
        if (updated == null) return;
        for (PendingDraft d : updated) {
            if (d != null && !d.offerIds().isEmpty()) {
                pendingDrafts.add(d);
            }
        }
    }

    public void clearCategoryPerks(SkillCategory category) {
        perkRanks.entrySet().removeIf(e -> {
            SkillPerk p = SkillRegistry.get(e.getKey());
            return p == null || p.category == category;
        });
        levelHistory.get(category).clear();
        pendingDrafts.removeIf(d -> d.category() == category);
        lastPickedSubcategory[category.ordinal()] = null;
    }

    public void clearAll() {
        for (int i = 0; i < levels.length; i++) {
            levels[i] = 0;
            xp[i] = 0;
            lastUsedSubcategory[i] = null;
            lastPickedSubcategory[i] = null;
        }
        perkRanks.clear();
        for (SkillCategory c : SkillCategory.values()) {
            levelHistory.get(c).clear();
        }
        pendingDrafts.clear();
        undyingCooldownUntilMs = 0L;
    }

    public CompoundTag toTag() {
        CompoundTag root = new CompoundTag();
        CompoundTag lvls = new CompoundTag();
        CompoundTag xps = new CompoundTag();
        CompoundTag usedSub = new CompoundTag();
        CompoundTag pickSub = new CompoundTag();
        CompoundTag histTag = new CompoundTag();

        for (SkillCategory c : SkillCategory.values()) {
            lvls.putInt(c.id, levels[c.ordinal()]);
            xps.putInt(c.id, xp[c.ordinal()]);
            PerkSubcategory u = lastUsedSubcategory[c.ordinal()];
            if (u != null) usedSub.putString(c.id, u.id);
            PerkSubcategory p = lastPickedSubcategory[c.ordinal()];
            if (p != null) pickSub.putString(c.id, p.id);

            ListTag hList = new ListTag();
            for (LevelChoice lc : levelHistory.get(c)) {
                hList.add(lc.toTag());
            }
            histTag.put(c.id, hList);
        }
        root.put("levels", lvls);
        root.put("xp", xps);
        root.put("last_used_sub", usedSub);
        root.put("last_picked_sub", pickSub);
        root.put("history", histTag);
        root.putInt("reroll_points", rerollPoints);
        if (undyingCooldownUntilMs > 0L) {
            root.putLong("undying_cd_until_ms", undyingCooldownUntilMs);
        }

        CompoundTag ranks = new CompoundTag();
        for (Map.Entry<String, Integer> entry : perkRanks.entrySet()) {
            if (entry.getValue() > 0) {
                ranks.putInt(entry.getKey(), entry.getValue());
            }
        }
        root.put("perks", ranks);

        ListTag drafts = new ListTag();
        for (PendingDraft d : pendingDrafts) {
            drafts.add(d.toTag());
        }
        root.put("pending_drafts", drafts);
        return root;
    }

    public static PlayerSkillData fromTag(CompoundTag root) {
        PlayerSkillData data = new PlayerSkillData();
        if (root == null || root.isEmpty()) return data;

        CompoundTag lvls = root.getCompound("levels");
        CompoundTag xps = root.getCompound("xp");
        CompoundTag usedSub = root.getCompound("last_used_sub");
        CompoundTag pickSub = root.getCompound("last_picked_sub");
        CompoundTag histTag = root.getCompound("history");

        for (SkillCategory c : SkillCategory.values()) {
            // Backward compatibility: migrate legacy "armor" key -> "defense"
            int lv = lvls.contains(c.id) ? lvls.getInt(c.id) : (c == SkillCategory.DEFENSE ? lvls.getInt("armor") : 0);
            int xpVal = xps.contains(c.id) ? xps.getInt(c.id) : (c == SkillCategory.DEFENSE ? xps.getInt("armor") : 0);
            data.levels[c.ordinal()] = Math.max(0, Math.min(MAX_LEVEL_CAP, lv));
            data.xp[c.ordinal()] = Math.max(0, xpVal);

            PerkSubcategory u = PerkSubcategory.byId(usedSub.getString(c.id));
            if (u != null && u.category == c) data.lastUsedSubcategory[c.ordinal()] = u;
            PerkSubcategory p = PerkSubcategory.byId(pickSub.getString(c.id));
            if (p != null && p.category == c) data.lastPickedSubcategory[c.ordinal()] = p;

            ListTag hList = histTag.getList(c.id, Tag.TAG_COMPOUND);
            List<LevelChoice> target = data.levelHistory.get(c);
            for (int i = 0; i < hList.size(); i++) {
                LevelChoice lc = LevelChoice.fromTag(hList.getCompound(i));
                if (lc.level() > 0 && SkillRegistry.get(lc.perkId()) != null) {
                    target.add(lc);
                }
            }
            target.sort(Comparator.comparingInt(LevelChoice::level));
        }

        data.rerollPoints = Math.max(0, root.getInt("reroll_points"));
        data.undyingCooldownUntilMs = Math.max(0L, root.getLong("undying_cd_until_ms"));

        CompoundTag ranks = root.getCompound("perks");
        for (String key : ranks.getAllKeys()) {
            SkillPerk p = SkillRegistry.get(key);
            int val = ranks.getInt(key);
            if (p != null && val > 0) {
                data.perkRanks.put(key, Math.min(p.maxRank, val));
            }
        }

        // Backfill history cleanly if loading a pre-history Draft 1 save
        for (SkillCategory c : SkillCategory.values()) {
            List<LevelChoice> h = data.levelHistory.get(c);
            if (h.isEmpty() && !data.perkRanks.isEmpty()) {
                int lvCursor = 1;
                for (Map.Entry<String, Integer> e : data.perkRanks.entrySet()) {
                    SkillPerk p = SkillRegistry.get(e.getKey());
                    if (p != null && p.category == c) {
                        for (int k = 0; k < e.getValue(); k++) {
                            h.add(new LevelChoice(lvCursor++, p.id));
                        }
                    }
                }
            }
        }

        ListTag drafts = root.getList("pending_drafts", Tag.TAG_COMPOUND);
        for (int i = 0; i < drafts.size(); i++) {
            PendingDraft d = PendingDraft.fromTag(drafts.getCompound(i));
            if (!d.offerIds().isEmpty()) {
                data.pendingDrafts.add(d);
            }
        }
        return data;
    }

    public static PlayerSkillData load(Player player) {
        if (player == null) return new PlayerSkillData();
        CompoundTag legacy = player.getPersistentData();
        if (legacy.contains(NBT_ROOT, Tag.TAG_COMPOUND)) {
            PlayerSkillData migrated = fromTag(legacy.getCompound(NBT_ROOT));
            player.setData(SynotaAttachments.SKILL_DATA, migrated);
            legacy.remove(NBT_ROOT);
            return migrated;
        }
        return player.getData(SynotaAttachments.SKILL_DATA);
    }

    public static void save(Player player, PlayerSkillData data) {
        if (player == null || data == null) return;
        player.setData(SynotaAttachments.SKILL_DATA, data);
    }
}
