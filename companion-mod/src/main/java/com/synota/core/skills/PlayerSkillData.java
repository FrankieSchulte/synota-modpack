package com.synota.core.skills;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Per-player persistent state for Synota's Roguelike Combat Mastery system.
 * Stored under {@code player.getPersistentData().getCompound("synota_roguelike_skills")}
 * and cloned across death/respawn so levels, perks, active loadouts, and pending drafts are never lost.
 */
public final class PlayerSkillData {
    public static final String NBT_ROOT = "synota_roguelike_skills";
    public static final int MAX_LEVEL_CAP = 50;
    public static final int ACTIVE_SLOTS = 2;

    public record PendingDraft(SkillCategory category, int levelReached, boolean mythic, List<String> offerIds) {
        public CompoundTag toTag() {
            CompoundTag t = new CompoundTag();
            t.putString("category", category.id);
            t.putInt("level", levelReached);
            t.putBoolean("mythic", mythic);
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
            boolean mythic = t.getBoolean("mythic");
            List<String> offers = new ArrayList<>();
            ListTag list = t.getList("offers", Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) {
                String id = list.getString(i);
                if (SkillRegistry.get(id) != null) {
                    offers.add(id);
                }
            }
            return new PendingDraft(cat, lvl, mythic, Collections.unmodifiableList(offers));
        }
    }

    private final int[] levels = new int[SkillCategory.values().length];
    private final int[] xp = new int[SkillCategory.values().length];
    private final Map<String, Integer> perkRanks = new LinkedHashMap<>();
    private final List<PendingDraft> pendingDrafts = new ArrayList<>();
    private final String[] equippedActives = new String[]{"", ""};
    private final long[] activeCooldownUntilTick = new long[]{0L, 0L};
    // Transitory client display cooldown remaining ticks (populated during network sync)
    private final int[] syncedCooldownRemainingTicks = new int[]{0, 0};
    private final int[] syncedCooldownTotalTicks = new int[]{1, 1};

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
        // Auto-equip new active ability into first free slot if not already equipped
        if (perk.activeAbility && !isEquipped(perkId)) {
            for (int i = 0; i < ACTIVE_SLOTS; i++) {
                if (equippedActives[i] == null || equippedActives[i].isEmpty()) {
                    equippedActives[i] = perkId;
                    break;
                }
            }
        }
    }

    public boolean isEquipped(String perkId) {
        if (perkId == null || perkId.isEmpty()) return false;
        for (String s : equippedActives) {
            if (perkId.equals(s)) return true;
        }
        return false;
    }

    public String getEquippedActive(int slot) {
        if (slot < 0 || slot >= ACTIVE_SLOTS) return "";
        return equippedActives[slot] == null ? "" : equippedActives[slot];
    }

    public void setEquippedActive(int slot, String perkId) {
        if (slot < 0 || slot >= ACTIVE_SLOTS) return;
        String clean = perkId == null ? "" : perkId;
        if (!clean.isEmpty()) {
            SkillPerk p = SkillRegistry.get(clean);
            if (p == null || !p.activeAbility || getPerkRank(clean) <= 0) return;
            // If already in the other slot, swap cleanly
            int other = slot == 0 ? 1 : 0;
            if (clean.equals(equippedActives[other])) {
                equippedActives[other] = equippedActives[slot];
            }
        }
        equippedActives[slot] = clean;
    }

    public long getCooldownUntilTick(int slot) {
        if (slot < 0 || slot >= ACTIVE_SLOTS) return 0L;
        return activeCooldownUntilTick[slot];
    }

    public void setCooldownUntilTick(int slot, long gameTick) {
        if (slot < 0 || slot >= ACTIVE_SLOTS) return;
        activeCooldownUntilTick[slot] = Math.max(0L, gameTick);
    }

    public int getSyncedCooldownRemaining(int slot) {
        if (slot < 0 || slot >= ACTIVE_SLOTS) return 0;
        return syncedCooldownRemainingTicks[slot];
    }

    public int getSyncedCooldownTotal(int slot) {
        if (slot < 0 || slot >= ACTIVE_SLOTS) return 1;
        return Math.max(1, syncedCooldownTotalTicks[slot]);
    }

    public void setSyncedCooldown(int slot, int remainingTicks, int totalTicks) {
        if (slot < 0 || slot >= ACTIVE_SLOTS) return;
        syncedCooldownRemainingTicks[slot] = Math.max(0, remainingTicks);
        syncedCooldownTotalTicks[slot] = Math.max(1, totalTicks);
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

    public PendingDraft peekNextDraftFor(SkillCategory category) {
        for (PendingDraft d : pendingDrafts) {
            if (d.category() == category) return d;
        }
        return null;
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

    public PendingDraft pollDraft(int index) {
        if (index < 0 || index >= pendingDrafts.size()) return null;
        return pendingDrafts.remove(index);
    }

    public void clearCategoryPerks(SkillCategory category) {
        perkRanks.entrySet().removeIf(e -> {
            SkillPerk p = SkillRegistry.get(e.getKey());
            return p == null || p.category == category;
        });
        pendingDrafts.removeIf(d -> d.category() == category);
        for (int i = 0; i < ACTIVE_SLOTS; i++) {
            SkillPerk p = SkillRegistry.get(equippedActives[i]);
            if (p != null && p.category == category) {
                equippedActives[i] = "";
                activeCooldownUntilTick[i] = 0L;
            }
        }
    }

    public void clearAll() {
        for (int i = 0; i < levels.length; i++) {
            levels[i] = 0;
            xp[i] = 0;
        }
        perkRanks.clear();
        pendingDrafts.clear();
        for (int i = 0; i < ACTIVE_SLOTS; i++) {
            equippedActives[i] = "";
            activeCooldownUntilTick[i] = 0L;
            syncedCooldownRemainingTicks[i] = 0;
            syncedCooldownTotalTicks[i] = 1;
        }
    }

    public CompoundTag toTag(long currentGameTick) {
        CompoundTag root = new CompoundTag();
        CompoundTag lvls = new CompoundTag();
        CompoundTag xps = new CompoundTag();
        for (SkillCategory c : SkillCategory.values()) {
            lvls.putInt(c.id, levels[c.ordinal()]);
            xps.putInt(c.id, xp[c.ordinal()]);
        }
        root.put("levels", lvls);
        root.put("xp", xps);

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

        root.putString("active_0", equippedActives[0] == null ? "" : equippedActives[0]);
        root.putString("active_1", equippedActives[1] == null ? "" : equippedActives[1]);
        root.putLong("cd_until_0", activeCooldownUntilTick[0]);
        root.putLong("cd_until_1", activeCooldownUntilTick[1]);

        // Also serialize relative remaining cooldown ticks for crisp client HUD sync
        for (int i = 0; i < ACTIVE_SLOTS; i++) {
            int rem = currentGameTick > 0L
                    ? (int) Math.max(0L, activeCooldownUntilTick[i] - currentGameTick)
                    : syncedCooldownRemainingTicks[i];
            SkillPerk p = SkillRegistry.get(equippedActives[i]);
            int tot = (p != null && p.activeAbility)
                    ? Math.max(20, p.cooldownSecondsForRank(getPerkRank(p.id)) * 20)
                    : syncedCooldownTotalTicks[i];
            root.putInt("cd_rem_" + i, rem);
            root.putInt("cd_tot_" + i, Math.max(tot, rem));
        }
        return root;
    }

    public static PlayerSkillData fromTag(CompoundTag root) {
        PlayerSkillData data = new PlayerSkillData();
        if (root == null || root.isEmpty()) return data;

        CompoundTag lvls = root.getCompound("levels");
        CompoundTag xps = root.getCompound("xp");
        for (SkillCategory c : SkillCategory.values()) {
            data.levels[c.ordinal()] = Math.max(0, Math.min(MAX_LEVEL_CAP, lvls.getInt(c.id)));
            data.xp[c.ordinal()] = Math.max(0, xps.getInt(c.id));
        }

        CompoundTag ranks = root.getCompound("perks");
        for (String key : ranks.getAllKeys()) {
            SkillPerk p = SkillRegistry.get(key);
            int val = ranks.getInt(key);
            if (p != null && val > 0) {
                data.perkRanks.put(key, Math.min(p.maxRank, val));
            }
        }

        ListTag drafts = root.getList("pending_drafts", Tag.TAG_COMPOUND);
        for (int i = 0; i < drafts.size(); i++) {
            PendingDraft d = PendingDraft.fromTag(drafts.getCompound(i));
            if (!d.offerIds().isEmpty()) {
                data.pendingDrafts.add(d);
            }
        }

        data.equippedActives[0] = root.getString("active_0");
        data.equippedActives[1] = root.getString("active_1");
        data.activeCooldownUntilTick[0] = root.getLong("cd_until_0");
        data.activeCooldownUntilTick[1] = root.getLong("cd_until_1");
        data.syncedCooldownRemainingTicks[0] = root.getInt("cd_rem_0");
        data.syncedCooldownRemainingTicks[1] = root.getInt("cd_rem_1");
        data.syncedCooldownTotalTicks[0] = Math.max(1, root.getInt("cd_tot_0"));
        data.syncedCooldownTotalTicks[1] = Math.max(1, root.getInt("cd_tot_1"));
        return data;
    }

    public static PlayerSkillData load(Player player) {
        CompoundTag persistent = player.getPersistentData();
        if (!persistent.contains(NBT_ROOT, Tag.TAG_COMPOUND)) {
            return new PlayerSkillData();
        }
        return fromTag(persistent.getCompound(NBT_ROOT));
    }

    public static void save(Player player, PlayerSkillData data) {
        long gameTick = player.level().getGameTime();
        player.getPersistentData().put(NBT_ROOT, data.toTag(gameTick));
    }
}
