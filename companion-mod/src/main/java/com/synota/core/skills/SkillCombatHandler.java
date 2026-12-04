package com.synota.core.skills;

import com.synota.core.network.ShowToastPacket;
import com.synota.core.network.SyncSkillStatePacket;
import com.synota.core.network.SynotaNetwork;
import com.synota.core.progression.ProgressionSyncHandler;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Core server gameplay engine for Synota's Roguelike Combat Mastery system (Draft 2).
 * Handles:
 * - 4 combat tracks (Melee, Ranged, Magic [incl. Healing/Summoning/Support], Defense [Armor + Shields])
 * - Tier-capped leveling (T0: 5, T1: 10..T5: 50) with 44/30/20/5/1% rarity odds & guaranteed 3-Legendary every 5 levels
 * - Strong held/recent weapon & spell affinity + mild last-picked subcategory affinity
 * - Level history tracking & targeted Level Rerolls via Reroll Points
 * - Full suite of Melee (Heavy/Fast/Reach), Ranged (Archery/Firearms/Thrown), Magic, and Defense/Shield combat procs
 */
public final class SkillCombatHandler {
    private static final float MAX_SITUATIONAL_BONUS = 1.20f; // Caps additive perk multiplier at 2.20x (~3.2x total non-crit with attributes)
    private static final float MAX_TOTAL_DEFENSE_DR = 0.40f;  // Caps combined Defense handler DR so players cannot reach 100% immortality
    private static final int MAX_ACTIVE_BLEEDS = 256;
    private static final long BUFF_ITEM_ICD_MS = 4000L;
    private static final long SHIELD_PROC_ICD_MS = 1500L;
    private static final long TWIN_ECHO_ICD_MS = 750L;

    private static final ThreadLocal<Boolean> IN_SKILL_PROC = ThreadLocal.withInitial(() -> false);

    private static final Map<UUID, Long> DEFENSE_XP_LAST_TICK = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> SHIELD_HEAL_LAST_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> SIPHON_LAST_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> REACTIVE_AEGIS_LAST_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> VANGUARD_OATH_LAST_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> MIRROR_AEGIS_LAST_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> SHOCKWAVE_PARRY_LAST_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> BUFF_ITEM_LAST_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> TWIN_ECHO_LAST_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> SPELLBLADE_MANA_LAST_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> HEAVY_JUGG_LAST_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> HEMORRHAGE_HEAL_LAST_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> THROWN_HEAL_LAST_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> ADRENALINE_LAST_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> IRON_WILL_LAST_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> KILL_HEAL_LAST_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> SHIELD_SANC_LAST_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> SHIELD_RIPOSTE_UNTIL_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Float> CHARGE_FRACTION = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> HEAVY_HIT_COUNTER = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> SPELLBLADE_HIT_COUNTER = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> FIREARM_HIT_COUNTER = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> ENERGY_HIT_COUNTER = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> SPELL_HIT_COUNTER = new ConcurrentHashMap<>();
    private static final Map<UUID, FastComboState> FAST_COMBOS = new ConcurrentHashMap<>();
    private static final Map<UUID, FastComboState> THROWN_COMBOS = new ConcurrentHashMap<>();
    private static final Map<UUID, HunterMark> HUNTER_MARKS = new ConcurrentHashMap<>();

    private static final List<ScheduledDoubleStrike> DOUBLE_STRIKES = new ArrayList<>();
    private static final List<ScheduledArcaneEcho> ARCANE_ECHOS = new ArrayList<>();
    private static final Map<BleedKey, ActiveBleed> BLEEDS = new ConcurrentHashMap<>();

    private record FastComboState(int stacks, long untilTick) {}
    private record HunterMark(long untilTick, float bonusMult) {}
    private record BleedKey(UUID targetId, UUID attackerId, boolean magic) {}
    private record ScheduledDoubleStrike(UUID playerId, UUID targetId, String dimId, float damage, int ticksLeft) {}
    private record ScheduledArcaneEcho(UUID playerId, String dimId, Vec3 pos, float damage, int ticksLeft) {}
    private record ActiveBleed(UUID playerId, UUID targetId, String dimId, float damagePerTick, int ticksLeft, boolean magic) {}

    // -------------------------------------------------------------------------
    // SAFE PROC HELPERS
    // -------------------------------------------------------------------------
    public static void dealSkillDamage(ServerPlayer attacker, LivingEntity target, DamageSource source, float amount) {
        if (target == null || !target.isAlive() || amount <= 0.0f) return;
        boolean prev = IN_SKILL_PROC.get();
        IN_SKILL_PROC.set(true);
        try {
            target.hurt(source, amount);
        } finally {
            IN_SKILL_PROC.set(prev);
        }
    }

    /**
     * Used strictly by Twin Echo Strike (scheduled 3 ticks after primary swing on the same target)
     * so the echo hit lands without globally stripping i-frames for other attacks.
     */
    private static void dealEchoDamage(ServerPlayer attacker, LivingEntity target, DamageSource source, float amount) {
        if (target == null || !target.isAlive() || amount <= 0.0f) return;
        boolean prev = IN_SKILL_PROC.get();
        IN_SKILL_PROC.set(true);
        int prevInvuln = target.invulnerableTime;
        try {
            target.invulnerableTime = 0;
            target.hurt(source, amount);
        } finally {
            target.invulnerableTime = Math.max(target.invulnerableTime, prevInvuln);
            IN_SKILL_PROC.set(prev);
        }
    }

    public static void applyBleed(ServerPlayer attacker, LivingEntity target, float totalDamage, int durationTicks) {
        upsertBleed(attacker, target, totalDamage, durationTicks, false);
    }

    public static void applyMagicScorch(ServerPlayer attacker, LivingEntity target, float totalDamage, int durationTicks) {
        upsertBleed(attacker, target, totalDamage, durationTicks, true);
    }

    private static void upsertBleed(ServerPlayer attacker, LivingEntity target, float totalDamage, int durationTicks, boolean magic) {
        if (attacker == null || target == null || !target.isAlive() || totalDamage <= 0.0f || durationTicks <= 0) return;
        BleedKey key = new BleedKey(target.getUUID(), attacker.getUUID(), magic);
        if (!BLEEDS.containsKey(key) && BLEEDS.size() >= MAX_ACTIVE_BLEEDS) return;
        int pulses = Math.max(1, durationTicks / 15);
        float dmgPerTick = totalDamage / pulses;
        String dimId = attacker.serverLevel().dimension().location().toString();
        BLEEDS.compute(key, (k, existing) -> {
            float dpt = existing != null ? Math.max(existing.damagePerTick(), dmgPerTick) : dmgPerTick;
            int ticks = existing != null ? Math.max(existing.ticksLeft(), durationTicks) : durationTicks;
            return new ActiveBleed(attacker.getUUID(), target.getUUID(), dimId, dpt, ticks, magic);
        });
    }

    public static int computeBonusPierce(PlayerSkillData data) {
        int bonus = data.getPerkRank("ranged_piercing_volley") + data.getPerkRank("ranged_leg_rail_pierce") * 2;
        return Math.min(10, bonus);
    }

    public static void syncToClient(ServerPlayer player, PlayerSkillData data, boolean newlyLeveled) {
        if (player == null || data == null) return;
        SynotaNetwork.sendToPlayer(player, new SyncSkillStatePacket(data.toTag(), newlyLeveled));
    }

    public static void syncPlayerNow(ServerPlayer player) {
        if (player == null) return;
        PlayerSkillData data = PlayerSkillData.load(player);
        if (sanitizePendingDrafts(player, data)) {
            PlayerSkillData.save(player, data);
        }
        SkillAttributeApplier.applyAll(player, data);
        syncToClient(player, data, false);
    }

    /**
     * Removes or re-rolls any offer inside queued {@link PlayerSkillData.PendingDraft}s whose perk
     * has reached {@code maxRank} (for example, when multiple drafts were queued before picking a
     * perk to max rank, or during a multi-level respec). Returns {@code true} if any draft changed.
     */
    private static boolean sanitizePendingDrafts(ServerPlayer player, PlayerSkillData data) {
        if (player == null || data == null || !data.hasPendingDrafts()) return false;
        Map<String, Integer> liveRanks = data.getPerkRanksView();
        List<PlayerSkillData.PendingDraft> existing = data.getPendingDrafts();
        List<PlayerSkillData.PendingDraft> updated = new ArrayList<>(existing.size());
        boolean changed = false;

        for (PlayerSkillData.PendingDraft draft : existing) {
            String replacingId = (draft.isReroll() && draft.replacingPerkId() != null) ? draft.replacingPerkId() : "";
            List<String> kept = new ArrayList<>(draft.offerIds().size());
            boolean draftNeedsFix = false;

            for (String id : draft.offerIds()) {
                SkillPerk p = SkillRegistry.get(id);
                if (p == null || kept.contains(id)) {
                    draftNeedsFix = true;
                    continue;
                }
                int curRank = liveRanks.getOrDefault(id, 0);
                // Even during a reroll, exclude the replaced perk and any perk already at maxRank
                if (curRank >= p.maxRank || (!replacingId.isEmpty() && id.equals(replacingId))) {
                    draftNeedsFix = true;
                    continue;
                }
                kept.add(id);
            }

            if (!draftNeedsFix && !kept.isEmpty()) {
                updated.add(draft);
                continue;
            }

            changed = true;
            PerkSubcategory weaponSub = resolveWeaponAffinity(player, data, draft.category());
            PerkSubcategory pickedSub = data.getLastPickedSubcategory(draft.category());
            List<String> fresh = SkillRegistry.rollThreeOffers(
                    draft.category(),
                    draft.levelReached(),
                    liveRanks,
                    weaponSub,
                    pickedSub,
                    replacingId.isEmpty() ? null : replacingId,
                    player.getRandom()
            );

            List<String> merged = new ArrayList<>(kept);
            for (String candidate : fresh) {
                if (merged.size() >= 3) break;
                if (!merged.contains(candidate)) {
                    merged.add(candidate);
                }
            }

            if (!merged.isEmpty()) {
                updated.add(new PlayerSkillData.PendingDraft(
                        draft.category(),
                        draft.levelReached(),
                        draft.legendaryGuaranteed(),
                        java.util.Collections.unmodifiableList(merged),
                        draft.isReroll(),
                        draft.replacingPerkId()
                ));
            } else {
                // Entire category has zero unmaxed perks left — refund a Reroll Point instead of stalling
                data.addRerollPoints(1);
            }
        }

        if (changed) {
            data.replacePendingDrafts(updated);
        }
        return changed;
    }

    // -------------------------------------------------------------------------
    // XP, LEVELING, AFFINITY WEIGHTING & REROLL ENGINE
    // -------------------------------------------------------------------------
    private static PerkSubcategory resolveWeaponAffinity(ServerPlayer player, PlayerSkillData data, SkillCategory cat) {
        PerkSubcategory held = WeaponClassifier.detectHeldSubcategory(player, cat);
        if (held != null) return held;
        PerkSubcategory recent = data.getLastUsedSubcategory(cat);
        return recent != null ? recent : PerkSubcategory.generalFor(cat);
    }

    public static int grantCategoryXp(ServerPlayer player, SkillCategory cat, int amount, boolean silentIfCapped) {
        if (player == null || cat == null || amount <= 0 || player.isSpectator()) return 0;
        PlayerSkillData data = PlayerSkillData.load(player);
        int partyTier = ProgressionSyncHandler.getPartyTier(player);
        int tierCap = PlayerSkillData.getTierCap(partyTier);

        int curLvl = data.getLevel(cat);
        if (curLvl >= tierCap) {
            int req = PlayerSkillData.xpRequiredForNextLevel(curLvl);
            if (data.getXp(cat) < req - 1) {
                data.setXp(cat, Math.min(req - 1, data.getXp(cat) + amount));
                PlayerSkillData.save(player, data);
                syncToClient(player, data, false);
            }
            return 0;
        }

        int curXp = data.getXp(cat) + amount;
        int levelsGained = 0;
        PerkSubcategory weaponSub = resolveWeaponAffinity(player, data, cat);
        PerkSubcategory pickedSub = data.getLastPickedSubcategory(cat);

        while (curLvl < tierCap) {
            int req = PlayerSkillData.xpRequiredForNextLevel(curLvl);
            if (curXp < req) break;
            curXp -= req;
            curLvl++;
            levelsGained++;
            boolean legGuaranteed = SkillRegistry.isGuaranteedLegendaryLevel(curLvl);
            List<String> offers = SkillRegistry.rollThreeOffers(
                    cat, curLvl, data.getPerkRanksView(), weaponSub, pickedSub, null, player.getRandom()
            );
            data.enqueueDraft(new PlayerSkillData.PendingDraft(cat, curLvl, legGuaranteed, offers, false, ""));
        }

        if (curLvl >= tierCap) {
            int capReq = PlayerSkillData.xpRequiredForNextLevel(curLvl);
            curXp = Math.min(curXp, Math.max(0, capReq - 1));
        }

        data.setLevel(cat, curLvl);
        data.setXp(cat, curXp);
        PlayerSkillData.save(player, data);

        if (levelsGained > 0) {
            boolean leg = SkillRegistry.isGuaranteedLegendaryLevel(curLvl);
            String title = leg
                    ? (cat.displayName + " Lv. " + curLvl + " · LEGENDARY DRAFT!")
                    : (cat.displayName + " Level " + curLvl + " Reached");
            String sub = "Press K to choose 1 of 3 upgrades (" + data.getPendingDrafts().size() + " pending)";
            SynotaNetwork.sendToPlayer(player, new ShowToastPacket(ShowToastPacket.Kind.UNLOCK, title, sub));
            if (leg) {
                player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.85f, 1.15f);
            } else {
                player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.75f, 1.25f);
            }
            syncToClient(player, data, true);
        } else {
            syncToClient(player, data, false);
        }
        return levelsGained;
    }

    public static int grantLevels(ServerPlayer player, SkillCategory cat, int count, boolean ignoreTierCap) {
        if (player == null || cat == null || count <= 0) return 0;
        PlayerSkillData data = PlayerSkillData.load(player);
        int partyTier = ProgressionSyncHandler.getPartyTier(player);
        int cap = ignoreTierCap ? PlayerSkillData.MAX_LEVEL_CAP : PlayerSkillData.getTierCap(partyTier);
        int gained = 0;
        int curLvl = data.getLevel(cat);
        PerkSubcategory weaponSub = resolveWeaponAffinity(player, data, cat);
        PerkSubcategory pickedSub = data.getLastPickedSubcategory(cat);

        for (int i = 0; i < count && curLvl < cap; i++) {
            curLvl++;
            gained++;
            boolean leg = SkillRegistry.isGuaranteedLegendaryLevel(curLvl);
            List<String> offers = SkillRegistry.rollThreeOffers(
                    cat, curLvl, data.getPerkRanksView(), weaponSub, pickedSub, null, player.getRandom()
            );
            data.enqueueDraft(new PlayerSkillData.PendingDraft(cat, curLvl, leg, offers, false, ""));
        }
        if (gained > 0) {
            data.setLevel(cat, curLvl);
            PlayerSkillData.save(player, data);
            SynotaNetwork.sendToPlayer(player, new ShowToastPacket(
                    ShowToastPacket.Kind.UNLOCK,
                    cat.displayName + " Level " + curLvl + "!",
                    "Press K to draft 1 of 3 upgrades (" + data.getPendingDrafts().size() + " pending)"
            ));
            syncToClient(player, data, true);
        }
        return gained;
    }

    public static void addRerollPoints(ServerPlayer player, int amount) {
        if (player == null || amount <= 0) return;
        PlayerSkillData data = PlayerSkillData.load(player);
        data.addRerollPoints(amount);
        PlayerSkillData.save(player, data);
        syncToClient(player, data, false);
    }

    public static void handleRerollLevel(ServerPlayer player, SkillCategory cat, int targetLevel) {
        if (player == null || cat == null || targetLevel <= 0) return;
        PlayerSkillData data = PlayerSkillData.load(player);
        if (data.getRerollPoints() <= 0) {
            player.displayClientMessage(Component.literal("§cYou need a Reroll Point to reroll a past level's perk."), true);
            return;
        }
        PlayerSkillData.LevelChoice existing = data.findLevelChoice(cat, targetLevel);
        if (existing == null || data.hasPendingRerollFor(cat, targetLevel)) return;

        data.addRerollPoints(-1);
        PerkSubcategory weaponSub = resolveWeaponAffinity(player, data, cat);
        PerkSubcategory pickedSub = data.getLastPickedSubcategory(cat);
        boolean leg = SkillRegistry.isGuaranteedLegendaryLevel(targetLevel);

        List<String> offers = SkillRegistry.rollThreeOffers(
                cat, targetLevel, data.getPerkRanksView(), weaponSub, pickedSub, existing.perkId(), player.getRandom()
        );
        data.enqueueDraftFront(new PlayerSkillData.PendingDraft(cat, targetLevel, leg, offers, true, existing.perkId()));
        PlayerSkillData.save(player, data);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.7f, 1.3f);
        syncToClient(player, data, false);
    }

    public static void handlePickOffer(ServerPlayer player, int draftIndex, int choiceIndex) {
        if (player == null) return;
        PlayerSkillData data = PlayerSkillData.load(player);
        List<PlayerSkillData.PendingDraft> list = data.getPendingDrafts();
        if (list.isEmpty()) return;

        int safeIdx = (draftIndex >= 0 && draftIndex < list.size()) ? draftIndex : 0;
        PlayerSkillData.PendingDraft draft = data.pollDraft(safeIdx);
        if (draft == null) return;
        if (choiceIndex < 0 || choiceIndex >= draft.offerIds().size()) {
            data.enqueueDraftFront(draft);
            return;
        }

        String pickedId = draft.offerIds().get(choiceIndex);
        SkillPerk perk = SkillRegistry.get(pickedId);
        if (perk == null) return;

        // Guard: NEVER allow claiming a perk that is already at maxRank (re-roll the draft cleanly instead)
        boolean replacingSelf = draft.isReroll() && pickedId.equals(draft.replacingPerkId());
        if (!replacingSelf && data.getPerkRank(pickedId) >= perk.maxRank) {
            data.enqueueDraftFront(draft);
            sanitizePendingDrafts(player, data);
            PlayerSkillData.save(player, data);
            syncToClient(player, data, false);
            player.displayClientMessage(Component.literal("§eThat perk is already maxed — refreshed draft options!"), true);
            return;
        }

        // If this was a targeted level reroll, cleanly remove 1 rank of the replaced perk first
        if (draft.isReroll() && draft.replacingPerkId() != null && !draft.replacingPerkId().isEmpty()) {
            data.decrementPerkRank(draft.replacingPerkId());
        }

        data.addPerkRank(pickedId);
        data.recordLevelChoice(draft.category(), draft.levelReached(), pickedId);
        data.setLastPickedSubcategory(draft.category(), perk.subcategory);

        // Immediately strip/re-roll any queued drafts that still offered this newly maxed perk!
        sanitizePendingDrafts(player, data);

        int newRank = data.getPerkRank(pickedId);
        PlayerSkillData.save(player, data);
        SkillAttributeApplier.applyAll(player, data);
        syncToClient(player, data, false);

        player.serverLevel().playSound(
                null,
                player.blockPosition(),
                perk.rarity == SkillRarity.LEGENDARY || perk.rarity == SkillRarity.EPIC
                        ? SoundEvents.ENCHANTMENT_TABLE_USE
                        : SoundEvents.EXPERIENCE_ORB_PICKUP,
                SoundSource.PLAYERS,
                0.85f,
                perk.rarity == SkillRarity.LEGENDARY ? 1.35f : 1.15f
        );
        String verb = draft.isReroll() ? "Rerolled Lv." + draft.levelReached() + " → " : "Unlocked ";
        player.displayClientMessage(Component.literal("§6✦ " + verb + "§f" + perk.name + " §7(Rank " + newRank + ")"), true);
    }

    public static int respecPlayer(ServerPlayer player, SkillCategory optionalSingle) {
        if (player == null) return 0;
        PlayerSkillData data = PlayerSkillData.load(player);
        int draftsQueued = 0;

        SkillCategory[] targets = optionalSingle == null ? SkillCategory.values() : new SkillCategory[]{optionalSingle};
        for (SkillCategory cat : targets) {
            int lvl = data.getLevel(cat);
            PerkSubcategory weaponSub = resolveWeaponAffinity(player, data, cat);
            data.clearCategoryPerks(cat);
            for (int lv = 1; lv <= lvl; lv++) {
                boolean leg = SkillRegistry.isGuaranteedLegendaryLevel(lv);
                List<String> offers = SkillRegistry.rollThreeOffers(cat, lv, Map.of(), weaponSub, null, null, player.getRandom());
                data.enqueueDraft(new PlayerSkillData.PendingDraft(cat, lv, leg, offers, false, ""));
                draftsQueued++;
            }
        }
        PlayerSkillData.save(player, data);
        SkillAttributeApplier.applyAll(player, data);
        syncToClient(player, data, draftsQueued > 0);
        return draftsQueued;
    }

    public static void resetPlayerAll(ServerPlayer player) {
        if (player == null) return;
        PlayerSkillData data = PlayerSkillData.load(player);
        data.clearAll();
        PlayerSkillData.save(player, data);
        SkillAttributeApplier.applyAll(player, data);
        syncToClient(player, data, false);
    }

    public static SkillCategory inferHeldCategory(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        if (WeaponClassifier.classifyRangedWeapon(held) != PerkSubcategory.RANGED_GENERAL) {
            return SkillCategory.RANGED;
        }
        if (SkillModCompatBridge.isMagicItem(player)) {
            return SkillCategory.MAGIC;
        }
        if (WeaponClassifier.isShield(held) || WeaponClassifier.isShield(player.getOffhandItem())) {
            return SkillCategory.DEFENSE;
        }
        return SkillCategory.MELEE;
    }

    // -------------------------------------------------------------------------
    // MAGIC DAMAGE HOOK (Invoked by SkillModCompatBridge AND vanilla/mod magic hits)
    // -------------------------------------------------------------------------
    public static float handleMagicDamageDealt(ServerPlayer sp, LivingEntity target, float amount) {
        return handleMagicDamageDealt(sp, target, amount, true);
    }

    /**
     * Applies Magic roguelike combat procs (Astral Surge crit, Arcane Scorch, Chain Conduit, Astral Echo)
     * and grants Magic XP. When {@code externalModManaged} is {@code false} (i.e. generic magic hits such as
     * Botania, Malum, Terramity, or Forbidden &amp; Arcanus staves routed via {@code LivingHurtEvent} rather than
     * Iron's Spells or Ars Nouveau attribute-scaled bridges), applies the Spell Weave / Archmage Focus /
     * Leyline Heart percentage bonus directly so non-Iron's/Ars magic weapons scale cleanly without double-dipping.
     */
    public static float handleMagicDamageDealt(ServerPlayer sp, LivingEntity target, float amount, boolean externalModManaged) {
        if (IN_SKILL_PROC.get() || sp == null || target == null || amount <= 0.0f) return amount;
        if (target instanceof Player) return amount;

        PlayerSkillData data = PlayerSkillData.load(sp);
        data.setLastUsedSubcategory(SkillCategory.MAGIC, PerkSubcategory.MAGIC_OFFENSE);
        PlayerSkillData.save(sp, data);

        float bonusMult = 0.0f;
        if (!externalModManaged) {
            bonusMult += data.getPerkRank("magic_spell_weave") * 0.015f
                    + data.getPerkRank("magic_archmage_focus") * 0.025f
                    + data.getPerkRank("magic_leg_leyline_heart") * 0.04f;
        }
        HunterMark mark = HUNTER_MARKS.get(target.getUUID());
        if (mark != null && mark.untilTick() > sp.level().getGameTime()) {
            bonusMult += mark.bonusMult();
        }
        int overflowRank = data.getPerkRank("magic_overflow_focus");
        if (overflowRank > 0 && SkillModCompatBridge.getManaFraction(sp) >= 0.70f) {
            bonusMult += overflowRank * 0.07f;
        }
        int magExecRank = data.getPerkRank("magic_offense_execute");
        if (magExecRank > 0 && target.getHealth() <= target.getMaxHealth() * 0.40f) {
            bonusMult += magExecRank * 0.09f;
        }
        int magGiantRank = data.getPerkRank("magic_offense_giant");
        if (magGiantRank > 0 && target.getMaxHealth() >= 80.0f) {
            bonusMult += magGiantRank * 0.08f;
        }
        float out = amount * (1.0f + Math.min(MAX_SITUATIONAL_BONUS, bonusMult));

        // Rime Conduit (Frostbite chill + bonus dmg)
        int frostRank = data.getPerkRank("magic_offense_frostbite");
        if (frostRank > 0 && sp.getRandom().nextDouble() < (0.16 + frostRank * 0.08)) {
            out += frostRank * 2.0f;
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
            sp.serverLevel().sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY() + 1.0, target.getZ(), 8, 0.3, 0.4, 0.3, 0.04);
        }

        // Astral Surge (Spell Crit)
        int critRank = data.getPerkRank("magic_spell_crit");
        if (critRank > 0 && sp.getRandom().nextDouble() < (0.09 + critRank * 0.06)) {
            out *= 1.60f;
            sp.serverLevel().sendParticles(ParticleTypes.WITCH, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 10, 0.3, 0.3, 0.3, 0.1);
        }

        // Arcane Scorch (DoT)
        int burnRank = data.getPerkRank("magic_elemental_burn");
        if (burnRank > 0) {
            applyMagicScorch(sp, target, out * (0.07f * burnRank), 60);
        }

        // Chain Conduit (Chain Lightning to 2 nearby foes)
        int chainRank = data.getPerkRank("magic_chain_spark");
        if (chainRank > 0 && sp.getRandom().nextDouble() < (0.16 + chainRank * 0.08)) {
            float chainDmg = out * (0.32f + chainRank * 0.09f);
            List<LivingEntity> nearby = findHostileNeighbors(sp, target, 5.5);
            int hit = 0;
            for (LivingEntity nb : nearby) {
                if (hit >= 2) break;
                dealSkillDamage(sp, nb, sp.damageSources().indirectMagic(sp, sp), chainDmg);
                drawParticleLine(sp.serverLevel(), target.getBoundingBox().getCenter(), nb.getBoundingBox().getCenter(), ParticleTypes.ELECTRIC_SPARK, 8);
                hit++;
            }
        }

        // Astral Echo (Delayed AoE explosion 0.4s later)
        int echoRank = data.getPerkRank("magic_leg_astral_echo");
        if (echoRank > 0 && sp.getRandom().nextDouble() < (0.20 + (echoRank - 1) * 0.15)) {
            float echoDmg = out * (0.40f + echoRank * 0.12f);
            ARCANE_ECHOS.add(new ScheduledArcaneEcho(sp.getUUID(), sp.serverLevel().dimension().location().toString(), target.getBoundingBox().getCenter(), echoDmg, 8));
        }

        // Supernova Convergence (Legendary: every 5th spell hit erupts in 4.5b arcane nova)
        int novaRank = data.getPerkRank("magic_leg_cataclysm_nova");
        if (novaRank > 0) {
            int c = SPELL_HIT_COUNTER.getOrDefault(sp.getUUID(), 0) + 1;
            if (c >= 5) {
                SPELL_HIT_COUNTER.put(sp.getUUID(), 0);
                float novaDmg = out * (0.55f + novaRank * 0.15f);
                sp.serverLevel().sendParticles(ParticleTypes.EXPLOSION, target.getX(), target.getY() + 0.8, target.getZ(), 2, 0.5, 0.3, 0.5, 0.0);
                sp.serverLevel().sendParticles(ParticleTypes.DRAGON_BREATH, target.getX(), target.getY() + 0.8, target.getZ(), 24, 1.2, 0.6, 1.2, 0.08);
                sp.serverLevel().playSound(null, target.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85f, 1.2f);
                for (LivingEntity nb : findHostileNeighbors(sp, target, 4.5)) {
                    dealSkillDamage(sp, nb, sp.damageSources().indirectMagic(sp, sp), novaDmg);
                }
            } else {
                SPELL_HIT_COUNTER.put(sp.getUUID(), c);
            }
        }

        int xp = computeOffenseXp(sp, target, out);
        if (xp > 0) {
            grantCategoryXp(sp, SkillCategory.MAGIC, xp, true);
        }
        return out;
    }

    // -------------------------------------------------------------------------
    // NEOFORGE COMBAT EVENTS
    // -------------------------------------------------------------------------
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (!(event.getEntity() instanceof ServerPlayer defender)) return;
        if (defender.isCreative() || defender.isSpectator()) return;
        DamageSource src = event.getSource();
        if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;

        // Ghost Step + Mirage Step + Windwalker + Immortal Bulwark — chance to negate hit completely (capped at 25%)
        if (src.getEntity() != null || src.getDirectEntity() != null) {
            PlayerSkillData data = PlayerSkillData.load(defender);
            int ghostRank = data.getPerkRank("def_leg_ghost_step");
            int mirageRank = data.getPerkRank("def_leg_phantom_stride");
            int bulwarkRank = data.getPerkRank("def_leg_immortal_bulwark");
            int windRank = data.getPerkRank("def_evasion_projectile_dodge");
            double chance = 0.0;
            if (ghostRank > 0) chance += 0.06 + (ghostRank - 1) * 0.06;
            if (mirageRank > 0) chance += mirageRank * 0.04;
            if (bulwarkRank > 0) chance += bulwarkRank * 0.02;
            if (windRank > 0 && (src.is(DamageTypeTags.IS_PROJECTILE) || src.getDirectEntity() instanceof Projectile)) {
                chance += 0.08 + windRank * 0.05;
            }
            chance = Math.min(0.25, chance);
            if (chance > 0.0 && defender.getRandom().nextDouble() < chance) {
                event.setCanceled(true);
                defender.serverLevel().sendParticles(ParticleTypes.END_ROD, defender.getX(), defender.getY() + 1.0, defender.getZ(), 14, 0.4, 0.6, 0.4, 0.08);
                defender.serverLevel().playSound(null, defender.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.55f, 1.65f);
                if (mirageRank > 0) {
                    defender.heal(mirageRank * 2.0f);
                    defender.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 1, true, false));
                }
                int counterRank = data.getPerkRank("def_evasion_counterstep");
                if (counterRank > 0) {
                    defender.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 60, 0, true, false));
                    if (src.getEntity() instanceof LivingEntity livingAtk && livingAtk != defender && !(livingAtk instanceof Player)) {
                        dealSkillDamage(defender, livingAtk, defender.damageSources().playerAttack(defender), 5.0f + counterRank * 3.0f);
                    }
                }
                defender.displayClientMessage(Component.literal("§b✦ Evasion — Hit Negated!"), true);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.NORMAL)
    public void onLivingDamagePre(LivingDamageEvent.Pre event) {
        if (event.getEntity().level().isClientSide()) return;
        if (IN_SKILL_PROC.get()) return;

        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        float amount = event.getNewDamage();
        if (amount <= 0.0f) return;

        // ---------------------------------------------------------------------
        // A. DEFENDER SIDE (DEFENSE TRACK: ARMOR & SHIELDS)
        // ---------------------------------------------------------------------
        if (victim instanceof ServerPlayer defender && !defender.isCreative() && !defender.isSpectator()) {
            PlayerSkillData defData = PlayerSkillData.load(defender);
            long now = defender.level().getGameTime();
            long nowMs = System.currentTimeMillis();

            // 1. Shield Brace + Unbreakable Bastion (passive DR while holding a shield, capped at 20%)
            float shieldDr = 0.0f;
            if (WeaponClassifier.isHoldingShield(defender)) {
                int braceRank = defData.getPerkRank("def_shield_brace");
                int bastionRank = defData.getPerkRank("def_leg_bastion_wall");
                if (braceRank > 0) shieldDr += 0.03f + braceRank * 0.02f;
                if (bastionRank > 0) shieldDr += bastionRank * 0.04f;
                shieldDr = Math.min(0.20f, shieldDr);
            }

            // 2. Last Stand (<40% HP damage reduction + Regen, capped at 25%)
            float lastStandDr = 0.0f;
            int lastStandRank = defData.getPerkRank("def_last_stand");
            if (lastStandRank > 0 && defender.getHealth() <= defender.getMaxHealth() * 0.40f) {
                lastStandDr = Math.min(0.25f, 0.09f + lastStandRank * 0.05f);
                if (!defender.hasEffect(MobEffects.REGENERATION)) {
                    defender.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, true, false));
                }
            }

            // 3. Vanguard Aura & Vanguard's Oath (nearby co-op ally protection, capped at 18%)
            float bestAllyAura = 0.0f;
            ServerPlayer oathOwner = null;
            for (ServerPlayer ally : defender.serverLevel().players()) {
                if (ally == defender || !ally.isAlive()) continue;
                double distSq = ally.distanceToSqr(defender);
                if (distSq > 144.0) continue;
                PlayerSkillData allyData = PlayerSkillData.load(ally);
                if (distSq <= 100.0) {
                    int auraRank = allyData.getPerkRank("def_guardian_aura");
                    if (auraRank > 0) bestAllyAura = Math.max(bestAllyAura, 0.04f + auraRank * 0.03f);
                }
                int oathRank = allyData.getPerkRank("def_leg_vanguard_oath");
                if (oathRank > 0) {
                    bestAllyAura = Math.max(bestAllyAura, 0.06f + oathRank * 0.04f);
                    oathOwner = ally;
                }
            }
            float allyAuraDr = Math.min(0.18f, bestAllyAura);

            // 3b. Situational elemental/projectile/phalanx/iron-will/graze DR (all rolled into the single 40% MAX_TOTAL_DEFENSE_DR cap!)
            float extraDr = 0.0f;
            if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_EXPLOSION)) {
                int fireRank = defData.getPerkRank("def_fireproof");
                if (fireRank > 0) extraDr += fireRank * 0.06f;
            }
            if (source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() instanceof Projectile) {
                int projRank = defData.getPerkRank("def_projectile_plate");
                if (projRank > 0) extraDr += projRank * 0.05f;
            }
            String defMsgId = source.getMsgId() == null ? "" : source.getMsgId().toLowerCase(Locale.ROOT);
            if (defMsgId.contains("wither") || defMsgId.contains("poison") || defMsgId.contains("magic")) {
                int elemRank = defData.getPerkRank("def_elemental_ward");
                if (elemRank > 0) extraDr += elemRank * 0.06f;
            }
            int phalanxRank = defData.getPerkRank("melee_reach_phalanx");
            if (phalanxRank > 0 && WeaponClassifier.classifyMeleeWeapon(defender.getMainHandItem()) == PerkSubcategory.MELEE_REACH
                    && source.getEntity() != null && source.getEntity().distanceToSqr(defender) <= 12.25) {
                extraDr += phalanxRank * 0.03f;
            }
            int ironWillRank = defData.getPerkRank("def_iron_will");
            if (ironWillRank > 0 && amount >= 4.0f && defender.getHealth() >= defender.getMaxHealth() * 0.75f) {
                long lastIw = IRON_WILL_LAST_MS.getOrDefault(defender.getUUID(), 0L);
                if (nowMs - lastIw >= 8000L) {
                    IRON_WILL_LAST_MS.put(defender.getUUID(), nowMs);
                    extraDr += 0.08f + ironWillRank * 0.06f;
                }
            }
            int grazeRank = defData.getPerkRank("def_evasion_graze");
            boolean grazed = false;
            if (grazeRank > 0 && defender.getRandom().nextDouble() < (0.05 + grazeRank * 0.03)) {
                grazed = true;
                extraDr += 0.40f;
            }

            // Apply single capped total Defense perk DR (max 40% combined) to prevent 100% immortality
            float totalDr = Math.min(MAX_TOTAL_DEFENSE_DR, shieldDr + lastStandDr + allyAuraDr + extraDr);
            if (totalDr > 0.0f) {
                amount *= (1.0f - totalDr);
            }
            if (grazed) {
                int counterRank = defData.getPerkRank("def_evasion_counterstep");
                if (counterRank > 0) {
                    defender.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 60, 0, true, false));
                    if (source.getEntity() instanceof LivingEntity livingAtk && livingAtk != defender && !(livingAtk instanceof Player)) {
                        dealSkillDamage(defender, livingAtk, defender.damageSources().playerAttack(defender), 5.0f + counterRank * 3.0f);
                    }
                }
            }

            // Adrenaline Rush (Speed II on hit, 6s ICD) & Quicksilver Blood (debuff cleanse)
            int adrRank = defData.getPerkRank("def_evasion_adrenaline");
            if (adrRank > 0 && source.getEntity() != null) {
                long lastAdr = ADRENALINE_LAST_MS.getOrDefault(defender.getUUID(), 0L);
                if (nowMs - lastAdr >= 6000L) {
                    ADRENALINE_LAST_MS.put(defender.getUUID(), nowMs);
                    defender.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, (2 + adrRank) * 20, 1, true, false));
                }
            }
            int cleanseRank = defData.getPerkRank("def_evasion_cleanse");
            if (cleanseRank > 0 && defender.getRandom().nextDouble() < (0.20 + cleanseRank * 0.15)) {
                defender.removeEffect(MobEffects.POISON);
                defender.removeEffect(MobEffects.WITHER);
                defender.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            }

            if (oathOwner != null && amount >= 4.0f) {
                long lastOath = VANGUARD_OATH_LAST_MS.getOrDefault(oathOwner.getUUID(), 0L);
                if (nowMs - lastOath >= 8000L) {
                    VANGUARD_OATH_LAST_MS.put(oathOwner.getUUID(), nowMs);
                    defender.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 1, true, false));
                    oathOwner.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 1, true, false));
                }
            }

            // 4. Reactive Aegis on heavy hit (12s wall-clock ICD)
            int reactiveRank = defData.getPerkRank("def_reactive_shield");
            if (reactiveRank > 0 && amount >= 4.0f) {
                long last = REACTIVE_AEGIS_LAST_MS.getOrDefault(defender.getUUID(), 0L);
                if (nowMs - last >= 12000L) {
                    REACTIVE_AEGIS_LAST_MS.put(defender.getUUID(), nowMs);
                    float abs = Math.min(18.0f, Math.max(defender.getAbsorptionAmount(), reactiveRank * 3.0f));
                    defender.setAbsorptionAmount(abs);
                    defender.serverLevel().sendParticles(ParticleTypes.WAX_ON, defender.getX(), defender.getY() + 1.0, defender.getZ(), 10, 0.4, 0.5, 0.4, 0.05);
                }
            }

            // 5. Award Defense XP on real enemy hits (environmental cheese excluded!)
            Entity trueAttacker = source.getEntity();
            if (trueAttacker != null && trueAttacker != defender && !(trueAttacker instanceof Player)) {
                PerkSubcategory defSub = WeaponClassifier.detectHeldSubcategory(defender, SkillCategory.DEFENSE);
                defData.setLastUsedSubcategory(SkillCategory.DEFENSE, defSub != null ? defSub : PerkSubcategory.DEFENSE_ARMOR);
                PlayerSkillData.save(defender, defData);
                long lastXp = DEFENSE_XP_LAST_TICK.getOrDefault(defender.getUUID(), 0L);
                if (now - lastXp >= 10L) {
                    DEFENSE_XP_LAST_TICK.put(defender.getUUID(), now);
                    int defXp = Math.max(3, Math.min(36, Math.round(amount * 2.4f)));
                    grantCategoryXp(defender, SkillCategory.DEFENSE, defXp, true);
                }
            }

            event.setNewDamage(amount);
            return;
        }

        // ---------------------------------------------------------------------
        // B. SUMMON ATTACKER SIDE (Summons award Magic XP + Summoning Procs!)
        // ---------------------------------------------------------------------
        Entity trueAttacker = source.getEntity();
        if (trueAttacker != null && !(trueAttacker instanceof Player) && !(victim instanceof Player)) {
            ServerPlayer summonOwner = resolveSummonOwner(trueAttacker, victim.getServer());
            if (summonOwner != null && summonOwner.serverLevel() == victim.level()) {
                amount = processSummonHit(summonOwner, trueAttacker, victim, amount);
                event.setNewDamage(amount);
                return;
            }
        }

        // ---------------------------------------------------------------------
        // C. PLAYER ATTACKER SIDE (MELEE / RANGED / GENERIC MAGIC)
        // ---------------------------------------------------------------------
        if (!(trueAttacker instanceof ServerPlayer attacker) || victim == attacker || victim instanceof Player) return;

        String msgId = source.getMsgId() == null ? "" : source.getMsgId().toLowerCase(Locale.ROOT);
        String srcClass = source.getClass().getName();
        if (srcClass.contains("ironsspellbooks") || srcClass.contains("arsnouveau")) {
            return;
        }

        PlayerSkillData atkData = PlayerSkillData.load(attacker);
        long now = attacker.level().getGameTime();

        float markBonus = 0.0f;
        HunterMark existingMark = HUNTER_MARKS.get(victim.getUUID());
        if (existingMark != null && existingMark.untilTick() > now) {
            markBonus = existingMark.bonusMult();
        }

        Entity direct = source.getDirectEntity();
        ResourceLocation directTypeId = direct != null ? BuiltInRegistries.ENTITY_TYPE.getKey(direct.getType()) : null;
        boolean isScgunsProjectile = directTypeId != null && "scguns".equals(directTypeId.getNamespace());
        PerkSubcategory heldRangedSub = WeaponClassifier.classifyRangedWeapon(attacker.getMainHandItem());
        boolean isScgunsBeamOrShot = WeaponClassifier.isScorchedGun(attacker.getMainHandItem())
                && (direct != attacker || msgId.contains("bullet") || msgId.contains("beam")
                || msgId.contains("laser") || msgId.contains("scguns"));
        boolean isProjectile = source.is(DamageTypeTags.IS_PROJECTILE)
                || direct instanceof Projectile
                || isScgunsProjectile
                || isScgunsBeamOrShot
                || msgId.contains("arrow") || msgId.contains("trident") || msgId.contains("bullet")
                || msgId.contains("shot") || msgId.contains("gun") || msgId.contains("laser")
                || (direct != attacker && heldRangedSub != PerkSubcategory.RANGED_GENERAL);

        boolean isMagic = !isProjectile && (
                source.is(DamageTypeTags.WITCH_RESISTANT_TO)
                        || msgId.contains("magic") || msgId.contains("sonic")
                        || msgId.contains("spell") || msgId.contains("soul") || msgId.contains("arcane")
                        || SkillModCompatBridge.isMagicItem(attacker)
        );

        if (isProjectile) {
            boolean isSplitArrow = direct != null && direct.getPersistentData().getBoolean("synota_split_arrow");
            PerkSubcategory rangedSub = inferProjectileSubcategory(attacker, direct, msgId);
            if (!isSplitArrow) {
                atkData.setLastUsedSubcategory(SkillCategory.RANGED, rangedSub);
                PlayerSkillData.save(attacker, atkData);
            }
            amount = processRangedHit(attacker, victim, rangedSub, atkData, amount, markBonus, now, isSplitArrow);
            if (!isSplitArrow) {
                int xp = computeOffenseXp(attacker, victim, amount);
                if (xp > 0) grantCategoryXp(attacker, SkillCategory.RANGED, xp, true);
            }
        } else if (isMagic) {
            amount = handleMagicDamageDealt(attacker, victim, amount, false);
        } else if (direct == attacker || msgId.contains("player") || msgId.contains("mob") || msgId.contains("slash") || msgId.contains("epicfight")) {
            PerkSubcategory meleeSub = WeaponClassifier.classifyMeleeWeapon(attacker.getMainHandItem());
            atkData.setLastUsedSubcategory(SkillCategory.MELEE, meleeSub);
            PlayerSkillData.save(attacker, atkData);
            amount = processMeleeHit(attacker, victim, meleeSub, atkData, amount, markBonus, now);
            int xp = computeOffenseXp(attacker, victim, amount);
            if (xp > 0) grantCategoryXp(attacker, SkillCategory.MELEE, xp, true);
        }

        event.setNewDamage(amount);
    }

    private float processSummonHit(ServerPlayer owner, Entity summonEntity, LivingEntity target, float amount) {
        PlayerSkillData data = PlayerSkillData.load(owner);
        data.setLastUsedSubcategory(SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUMMONING);
        PlayerSkillData.save(owner, data);

        float out = amount;
        // Iron's Spellbooks summons already scale via the owner's irons_spellbooks:summon_damage attribute.
        // Only apply a single capped fallback multiplier for non-Iron's summons (e.g. Ars/vanilla tamed) so summon damage never double-dips!
        ResourceLocation summonTypeId = BuiltInRegistries.ENTITY_TYPE.getKey(summonEntity.getType());
        boolean isIronsSummon = "irons_spellbooks".equals(summonTypeId.getNamespace());
        if (!isIronsSummon) {
            float mult = data.getPerkRank("magic_summon_bond") * 0.04f
                    + data.getPerkRank("magic_summon_vigor") * 0.06f
                    + data.getPerkRank("magic_summon_frenzy") * 0.09f
                    + data.getPerkRank("magic_leg_sovereign_legion") * 0.12f;
            if (mult > 0.0f) {
                out *= (1.0f + Math.min(1.15f, mult));
            }
        }

        // Pack Commander Weakness + Spiteful Minions Bleed + Undying Minions + Ravenous Horde
        if (data.getPerkRank("magic_summon_frenzy") > 0) {
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
        }
        int thornsRank = data.getPerkRank("magic_summon_thorns");
        if (thornsRank > 0 && owner.getRandom().nextDouble() < (0.18 + thornsRank * 0.08)) {
            applyBleed(owner, target, 2.0f + thornsRank * 2.0f, 60);
        }
        int fortRank = data.getPerkRank("magic_summon_fortitude");
        if (fortRank > 0) {
            if (summonEntity instanceof LivingEntity livingSummon) {
                livingSummon.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 80, 0, true, false));
            }
            if (target.getMaxHealth() >= 80.0f) {
                out *= (1.0f + fortRank * 0.06f);
            }
        }
        int hordeRank = data.getPerkRank("magic_summon_execution");
        if (hordeRank > 0 && target.getHealth() <= target.getMaxHealth() * 0.50f) {
            out *= (1.0f + hordeRank * 0.11f);
        }

        // Soul-Link Pact (restore Mana + 0.5 heart)
        int linkRank = data.getPerkRank("magic_summon_siphon");
        if (linkRank > 0 && owner.getRandom().nextDouble() < (0.18 + linkRank * 0.10)) {
            SkillModCompatBridge.restoreManaFraction(owner, 0.04f);
            owner.heal(1.0f);
        }

        // Soul Detonation (Legendary AoE nova on summon hit!)
        int detRank = data.getPerkRank("magic_leg_soul_detonation");
        if (detRank > 0 && owner.getRandom().nextDouble() < (0.18 + detRank * 0.10)) {
            float novaDmg = 4.0f + detRank * 3.0f;
            owner.serverLevel().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, target.getX(), target.getY() + 0.9, target.getZ(), 16, 0.7, 0.5, 0.7, 0.05);
            for (LivingEntity nb : findHostileNeighbors(owner, target, 3.5)) {
                dealSkillDamage(owner, nb, owner.damageSources().indirectMagic(owner, owner), novaDmg);
                nb.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
            }
        }

        int xp = computeOffenseXp(owner, target, out);
        if (xp > 0) {
            grantCategoryXp(owner, SkillCategory.MAGIC, Math.min(28, xp), true);
        }
        return out;
    }

    private float processMeleeHit(ServerPlayer attacker, LivingEntity target, PerkSubcategory sub, PlayerSkillData data, float amount, float markBonus, long now) {
        float bonusMult = markBonus;
        boolean triggerColossus = false;
        int colRank = 0;
        boolean triggerSkewer = false;
        boolean triggerSpellstrike = false;
        int spellstrikeRank = 0;
        long nowMs = System.currentTimeMillis();

        // Aegis Riposte (bonus damage on next attack within 3s of blocking!)
        int riposteRank = data.getPerkRank("def_shield_retaliate");
        if (riposteRank > 0) {
            Long until = SHIELD_RIPOSTE_UNTIL_MS.get(attacker.getUUID());
            if (until != null && nowMs <= until) {
                SHIELD_RIPOSTE_UNTIL_MS.remove(attacker.getUUID());
                bonusMult += riposteRank * 0.12f;
            }
        }

        // 1. Collect all situational Melee bonuses additively (prevents 25x–29x multiplicative explosions!)
        if (sub == PerkSubcategory.MELEE_HEAVY) {
            bonusMult += data.getPerkRank("melee_heavy_blow") * 0.03f
                    + data.getPerkRank("melee_heavy_poise") * 0.03f
                    + data.getPerkRank("melee_heavy_heft") * 0.05f
                    + data.getPerkRank("melee_heavy_crush") * 0.07f
                    + data.getPerkRank("melee_heavy_juggernaut") * 0.06f;

            int breakerRank = data.getPerkRank("melee_heavy_breaker");
            if (breakerRank > 0 && target.getArmorValue() > 0) {
                bonusMult += breakerRank * 0.05f;
            }
            int titanRank = data.getPerkRank("melee_leg_titan_cleaver");
            if (titanRank > 0 && target.getMaxHealth() >= 80.0f) {
                bonusMult += titanRank * 0.12f;
            }
            int juggRank = data.getPerkRank("melee_heavy_juggernaut");
            if (juggRank > 0) {
                long lastJugg = HEAVY_JUGG_LAST_MS.getOrDefault(attacker.getUUID(), 0L);
                if (nowMs - lastJugg >= 4000L) {
                    HEAVY_JUGG_LAST_MS.put(attacker.getUUID(), nowMs);
                    float abs = Math.min(12.0f, Math.max(attacker.getAbsorptionAmount(), juggRank * 2.0f));
                    attacker.setAbsorptionAmount(abs);
                }
            }

            // Crushing Blows Slow + Weaken
            int crushRank = data.getPerkRank("melee_heavy_crush");
            if (crushRank > 0 && attacker.getRandom().nextDouble() < (0.15 + crushRank * 0.10)) {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 1));
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 50, 0));
            }

            // Colossus Shatter (Legendary: every 3rd heavy hit AoE shockwave!)
            colRank = data.getPerkRank("melee_leg_colossus_slam");
            if (colRank > 0) {
                int c = HEAVY_HIT_COUNTER.getOrDefault(attacker.getUUID(), 0) + 1;
                if (c >= 3) {
                    HEAVY_HIT_COUNTER.put(attacker.getUUID(), 0);
                    triggerColossus = true;
                } else {
                    HEAVY_HIT_COUNTER.put(attacker.getUUID(), c);
                }
            }
        } else if (sub == PerkSubcategory.MELEE_FAST) {
            bonusMult += data.getPerkRank("melee_fast_edge") * 0.05f
                    + data.getPerkRank("melee_fast_footwork") * 0.03f
                    + data.getPerkRank("melee_fast_flurry") * 0.04f;

            // Shadowstep Strike (+10%/r while sprinting or attacking from behind)
            int backstabRank = data.getPerkRank("melee_fast_backstab");
            if (backstabRank > 0) {
                boolean behind = attacker.getLookAngle().normalize().dot(target.getLookAngle().normalize()) > 0.35;
                if (attacker.isSprinting() || behind) {
                    bonusMult += backstabRank * 0.10f;
                }
            }

            // Crimson Rupture (+10%/r vs Bleeding foes & heal 0.5h on 2s ICD)
            int hemRank = data.getPerkRank("melee_fast_hemorrhage");
            if (hemRank > 0 && BLEEDS.containsKey(new BleedKey(target.getUUID(), attacker.getUUID(), false))) {
                bonusMult += hemRank * 0.10f;
                long lastHem = HEMORRHAGE_HEAL_LAST_MS.getOrDefault(attacker.getUUID(), 0L);
                if (nowMs - lastHem >= 2000L) {
                    HEMORRHAGE_HEAL_LAST_MS.put(attacker.getUUID(), nowMs);
                    attacker.heal(1.0f);
                }
            }

            // Blade Dance (Legendary: consecutive fast hits build bonus damage & Haste)
            int danceRank = data.getPerkRank("melee_leg_phantom_flurry");
            if (danceRank > 0) {
                FastComboState st = FAST_COMBOS.get(attacker.getUUID());
                int nextStacks = (st != null && st.untilTick() > now) ? Math.min(4, st.stacks() + 1) : 1;
                FAST_COMBOS.put(attacker.getUUID(), new FastComboState(nextStacks, now + 80L));
                bonusMult += nextStacks * (0.0175f * danceRank);
                if (nextStacks >= 3) {
                    attacker.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 80, 0, true, false));
                }
            }
        } else if (sub == PerkSubcategory.MELEE_REACH) {
            bonusMult += data.getPerkRank("melee_reach_poise") * 0.03f
                    + data.getPerkRank("melee_reach_stride") * 0.025f
                    + data.getPerkRank("melee_reach_reap") * 0.04f
                    + data.getPerkRank("melee_reach_thrust") * 0.05f;

            // Keep At Bay (+bonus dmg at 2.4+ blocks + knockback)
            int zoneRank = data.getPerkRank("melee_reach_zone");
            if (zoneRank > 0 && attacker.distanceTo(target) >= 2.4f) {
                bonusMult += zoneRank * 0.09f;
                Vec3 push = target.position().subtract(attacker.position()).normalize().scale(0.35);
                target.push(push.x, 0.12, push.z);
            }

            // Longarm Skewer (Legendary: pierce foes in a 4.5-block line ahead!)
            int skewRank = data.getPerkRank("melee_leg_spear_tempest");
            if (skewRank > 0) {
                bonusMult += skewRank * 0.14f;
                triggerSkewer = true;
            }
        } else if (sub == PerkSubcategory.MELEE_SPELLBLADE) {
            bonusMult += data.getPerkRank("melee_spellblade_edge") * 0.03f
                    + data.getPerkRank("melee_spellblade_flow") * 0.02f
                    + data.getPerkRank("melee_spellblade_power") * 0.04f
                    + data.getPerkRank("melee_spellblade_rend") * 0.06f;

            // Channeling Strikes (restore Mana on 1.5s ICD)
            int flowRank = data.getPerkRank("melee_spellblade_flow");
            if (flowRank > 0) {
                long lastMana = SPELLBLADE_MANA_LAST_MS.getOrDefault(attacker.getUUID(), 0L);
                if (nowMs - lastMana >= 1500L) {
                    SPELLBLADE_MANA_LAST_MS.put(attacker.getUUID(), nowMs);
                    SkillModCompatBridge.restoreManaFraction(attacker, flowRank * 0.02f);
                }
            }

            // Runic Sundering (Arcane Scorch on hit)
            int rendRank = data.getPerkRank("melee_spellblade_rend");
            if (rendRank > 0) {
                applyMagicScorch(attacker, target, 2.0f + rendRank * 2.0f, 60);
            }

            // Aetheric Overdrive (Legendary: bonus damage scaled by current Mana)
            int overRank = data.getPerkRank("melee_leg_spellblade_overload");
            if (overRank > 0) {
                bonusMult += overRank * 0.12f * SkillModCompatBridge.getManaFraction(attacker);
            }

            // Spellstrike Surge (every 4th Spellblade hit triggers 3.2b arcane AoE)
            spellstrikeRank = data.getPerkRank("melee_spellblade_surge");
            if (spellstrikeRank > 0) {
                int c = SPELLBLADE_HIT_COUNTER.getOrDefault(attacker.getUUID(), 0) + 1;
                if (c >= 4) {
                    SPELLBLADE_HIT_COUNTER.put(attacker.getUUID(), 0);
                    triggerSpellstrike = true;
                } else {
                    SPELLBLADE_HIT_COUNTER.put(attacker.getUUID(), c);
                }
            }
        }

        // 2. Executioner (<35% HP), Bloodlust (<70% self HP) & Giant Slayer (80+ max HP)
        int execRank = data.getPerkRank("melee_executioner");
        if (execRank > 0 && target.getHealth() <= target.getMaxHealth() * 0.35f) {
            bonusMult += execRank * 0.10f;
        }
        int bloodRank = data.getPerkRank("melee_berserker_blood");
        if (bloodRank > 0) {
            float hpRatio = attacker.getHealth() / Math.max(1.0f, attacker.getMaxHealth());
            if (hpRatio < 0.70f) {
                float missingFrac = Math.min(1.0f, (0.70f - hpRatio) / 0.55f);
                bonusMult += missingFrac * (bloodRank * 0.08f);
            }
        }
        int giantRank = data.getPerkRank("melee_giant_slayer");
        if (giantRank > 0 && target.getMaxHealth() >= 80.0f) {
            bonusMult += giantRank * 0.09f;
        }

        // Apply single capped additive multiplier (~3.2x max non-crit including attribute scaling)
        float out = amount * (1.0f + Math.min(MAX_SITUATIONAL_BONUS, bonusMult));

        // Reaper's Harvest flat missing-HP bonus (boss-capped)
        int reaperRank = data.getPerkRank("melee_leg_reaper_harvest");
        if (reaperRank > 0) {
            float missing = Math.max(0.0f, target.getMaxHealth() - target.getHealth());
            out += Math.min(12.0f * reaperRank, missing * (0.035f * reaperRank));
        }

        // 3. Brutal Criticals
        int critRank = data.getPerkRank("melee_brutal_crit");
        if (critRank > 0 && attacker.getRandom().nextDouble() < (0.08 + critRank * 0.06)) {
            out *= 1.60f;
            attacker.serverLevel().sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 10, 0.3, 0.3, 0.3, 0.15);
            attacker.serverLevel().playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 0.8f, 1.25f);
            if (sub == PerkSubcategory.MELEE_REACH && data.getPerkRank("melee_reach_impale") > 0) {
                attacker.heal(data.getPerkRank("melee_reach_impale") * 1.0f);
            }
        }

        // Trigger Heavy Colossus Shatter & Reach Longarm Skewer using final scaled out damage
        if (triggerColossus) {
            float slamDmg = out * (0.50f + colRank * 0.15f);
            attacker.serverLevel().sendParticles(ParticleTypes.EXPLOSION, target.getX(), target.getY() + 0.5, target.getZ(), 3, 0.6, 0.2, 0.6, 0.0);
            attacker.serverLevel().playSound(null, target.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.55f, 0.75f);
            for (LivingEntity nb : findHostileNeighbors(attacker, target, 3.8)) {
                dealSkillDamage(attacker, nb, attacker.damageSources().playerAttack(attacker), slamDmg);
                nb.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
            }
        }
        if (triggerSkewer) {
            Vec3 eye = attacker.getEyePosition();
            Vec3 look = attacker.getLookAngle().normalize();
            AABB lineBox = attacker.getBoundingBox().expandTowards(look.scale(4.5)).inflate(0.8);
            int hitExtra = 0;
            for (LivingEntity cand : attacker.serverLevel().getEntitiesOfClass(LivingEntity.class, lineBox, e -> isHostileTarget(attacker, e) && e != target)) {
                Vec3 to = cand.getBoundingBox().getCenter().subtract(eye);
                double proj = to.dot(look);
                if (proj > 0.5 && proj <= 4.8 && cand.getBoundingBox().inflate(0.65).contains(eye.add(look.scale(proj)))) {
                    dealSkillDamage(attacker, cand, attacker.damageSources().playerAttack(attacker), out * 0.80f);
                    hitExtra++;
                }
            }
            if (hitExtra > 0 && data.getPerkRank("melee_reach_impale") > 0) {
                attacker.heal(data.getPerkRank("melee_reach_impale") * 1.0f);
            }
        }
        if (triggerSpellstrike) {
            float burstDmg = out * (0.35f + spellstrikeRank * 0.12f);
            attacker.serverLevel().sendParticles(ParticleTypes.WITCH, target.getX(), target.getY() + 0.9, target.getZ(), 18, 0.8, 0.4, 0.8, 0.06);
            attacker.serverLevel().playSound(null, target.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7f, 1.4f);
            for (LivingEntity nb : findHostileNeighbors(attacker, target, 3.2)) {
                dealSkillDamage(attacker, nb, attacker.damageSources().indirectMagic(attacker, attacker), burstDmg);
            }
        }

        // 4. Serrated Wounds Bleed (double proc chance on Fast Blades!)
        int bleedRank = data.getPerkRank("melee_serrated_bleed");
        if (bleedRank > 0) {
            double chance = (0.14 + bleedRank * 0.08) * (sub == PerkSubcategory.MELEE_FAST ? 1.75 : 1.0);
            if (attacker.getRandom().nextDouble() < Math.min(0.85, chance)) {
                applyBleed(attacker, target, 2.0f + bleedRank * 2.0f, 60);
            }
        }

        // 5. Sweeping Cleave
        int cleaveRank = data.getPerkRank("melee_sweeping_cleave");
        if (cleaveRank > 0) {
            double rad = (sub == PerkSubcategory.MELEE_HEAVY || sub == PerkSubcategory.MELEE_REACH) ? 3.4 : 2.8;
            float cleaveDmg = out * (0.20f + cleaveRank * 0.09f);
            List<LivingEntity> nearby = findHostileNeighbors(attacker, target, rad);
            for (LivingEntity nb : nearby) {
                dealSkillDamage(attacker, nb, attacker.damageSources().playerAttack(attacker), cleaveDmg);
            }
            if (!nearby.isEmpty()) {
                attacker.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY() + 1.0, target.getZ(), 1, 0, 0, 0, 0);
            }
        }

        // 6. Twin Echo Strike (Legendary Double Strike: 25/45/65% chance for 45/55/65% dmg, 0.75s ICD)
        int dblRank = data.getPerkRank("melee_leg_double_strike");
        if (dblRank > 0) {
            long lastEcho = TWIN_ECHO_LAST_MS.getOrDefault(attacker.getUUID(), 0L);
            if (nowMs - lastEcho >= TWIN_ECHO_ICD_MS) {
                double chance = Math.min(0.65, 0.25 + (dblRank - 1) * 0.20);
                if (attacker.getRandom().nextDouble() < chance) {
                    TWIN_ECHO_LAST_MS.put(attacker.getUUID(), nowMs);
                    float echoMult = 0.45f + (dblRank - 1) * 0.10f;
                    DOUBLE_STRIKES.add(new ScheduledDoubleStrike(
                            attacker.getUUID(),
                            target.getUUID(),
                            attacker.serverLevel().dimension().location().toString(),
                            out * echoMult,
                            3
                    ));
                }
            }
        }
        return out;
    }

    private float processRangedHit(ServerPlayer attacker, LivingEntity target, PerkSubcategory sub, PlayerSkillData data, float amount, float markBonus, long now, boolean isSplitArrow) {
        float bonusMult = markBonus;
        boolean triggerSixShooter = false;
        int sixShooterRank = 0;
        boolean triggerHypernova = false;
        int hypernovaRank = 0;
        long nowMs = System.currentTimeMillis();

        // Skirmisher's Grace (+4%/r while moving/kiting)
        int skirmRank = data.getPerkRank("ranged_skirmisher");
        if (skirmRank > 0 && attacker.getDeltaMovement().horizontalDistanceSqr() > 0.004) {
            bonusMult += skirmRank * 0.04f;
        }

        // 1. Collect all situational Ranged bonuses additively
        if (sub == PerkSubcategory.RANGED_ARCHERY) {
            bonusMult += data.getPerkRank("ranged_archery_eagle_eye") * 0.09f;
        } else if (sub == PerkSubcategory.RANGED_FIREARMS) {
            bonusMult += data.getPerkRank("ranged_rifled_barrel") * 0.03f
                    + data.getPerkRank("ranged_firearm_recoil") * 0.03f
                    + data.getPerkRank("ranged_firearm_haste") * 0.04f;
            if (attacker.distanceTo(target) <= 8.0f) {
                int pbRank = data.getPerkRank("ranged_point_blank");
                if (pbRank > 0) {
                    bonusMult += pbRank * 0.10f;
                    if (!isSplitArrow) {
                        Vec3 push = target.position().subtract(attacker.position()).normalize().scale(0.45);
                        target.push(push.x, 0.18, push.z);
                    }
                }
            }
            int tungRank = data.getPerkRank("ranged_armor_pierce_rounds");
            if (tungRank > 0 && target.getMaxHealth() >= 50.0f) {
                bonusMult += tungRank * 0.11f;
            }
            sixShooterRank = data.getPerkRank("ranged_firearm_deadman");
            if (sixShooterRank > 0 && !isSplitArrow) {
                int c = FIREARM_HIT_COUNTER.getOrDefault(attacker.getUUID(), 0) + 1;
                if (c >= 6) {
                    FIREARM_HIT_COUNTER.put(attacker.getUUID(), 0);
                    triggerSixShooter = true;
                    bonusMult += sixShooterRank * 0.18f;
                } else {
                    FIREARM_HIT_COUNTER.put(attacker.getUUID(), c);
                }
            }
        } else if (sub == PerkSubcategory.RANGED_ENERGY_HEAVY) {
            bonusMult += data.getPerkRank("ranged_energy_capacitor") * 0.035f
                    + data.getPerkRank("ranged_energy_focus") * 0.05f;
            int meltRank = data.getPerkRank("ranged_energy_melt");
            if (meltRank > 0 && (target.getArmorValue() > 0 || target.getMaxHealth() >= 60.0f)) {
                bonusMult += meltRank * 0.08f;
            }
            hypernovaRank = data.getPerkRank("ranged_leg_ion_overcharge");
            if (hypernovaRank > 0 && !isSplitArrow) {
                int c = ENERGY_HIT_COUNTER.getOrDefault(attacker.getUUID(), 0) + 1;
                if (c >= 4) {
                    ENERGY_HIT_COUNTER.put(attacker.getUUID(), 0);
                    triggerHypernova = true;
                } else {
                    ENERGY_HIT_COUNTER.put(attacker.getUUID(), c);
                }
            }
        } else if (sub == PerkSubcategory.RANGED_THROWN) {
            bonusMult += data.getPerkRank("ranged_balanced_grip") * 0.04f
                    + data.getPerkRank("ranged_thrown_velocity") * 0.04f
                    + data.getPerkRank("ranged_thrown_bleed") * 0.05f
                    + data.getPerkRank("ranged_leg_phantom_return") * 0.16f;
            int crippleRank = data.getPerkRank("ranged_thrown_cripple");
            if (crippleRank > 0 && target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) {
                bonusMult += crippleRank * 0.07f;
            }
            int vampRank = data.getPerkRank("ranged_thrown_vampire");
            if (vampRank > 0 && BLEEDS.containsKey(new BleedKey(target.getUUID(), attacker.getUUID(), false))) {
                bonusMult += vampRank * 0.08f;
            }
            int recallRank = data.getPerkRank("ranged_thrown_recall");
            if (recallRank > 0) {
                FastComboState st = THROWN_COMBOS.get(attacker.getUUID());
                int nextStacks = (st != null && st.untilTick() > now) ? Math.min(4, st.stacks() + 1) : 1;
                THROWN_COMBOS.put(attacker.getUUID(), new FastComboState(nextStacks, now + 80L));
                bonusMult += nextStacks * (0.015f * recallRank);
            }
        }

        int longshotRank = data.getPerkRank("ranged_longshot");
        if (longshotRank > 0) {
            double dist = Math.min(24.0, attacker.distanceTo(target));
            bonusMult += (float) (dist / 24.0) * (0.10f * longshotRank);
        }
        int railRank = data.getPerkRank("ranged_leg_rail_pierce");
        if (railRank > 0) {
            bonusMult += railRank * 0.12f;
        }

        // Apply single capped additive multiplier
        float out = amount * (1.0f + Math.min(MAX_SITUATIONAL_BONUS, bonusMult));

        // Twin Volley split arrows only deal base scaled damage — skip all secondary procs to prevent 3x proc loops!
        if (isSplitArrow) {
            return out;
        }

        if (sub == PerkSubcategory.RANGED_ARCHERY) {
            int barbedRank = data.getPerkRank("ranged_archery_barbed");
            if (barbedRank > 0 && attacker.getRandom().nextDouble() < (0.20 + barbedRank * 0.10)) {
                applyBleed(attacker, target, 2.0f + barbedRank * 2.0f, 60);
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 0));
            }
            int skyRank = data.getPerkRank("ranged_leg_skyfall_rain");
            if (skyRank > 0 && attacker.getRandom().nextDouble() < (0.22 + skyRank * 0.12)) {
                float rainDmg = out * 0.55f;
                attacker.serverLevel().sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY() + 2.5, target.getZ(), 18, 1.2, 0.6, 1.2, 0.06);
                attacker.serverLevel().playSound(null, target.blockPosition(), SoundEvents.ARROW_HIT, SoundSource.PLAYERS, 0.8f, 1.4f);
                for (LivingEntity nb : findHostileNeighbors(attacker, target, 3.5)) {
                    dealSkillDamage(attacker, nb, attacker.damageSources().arrow(null, attacker), rainDmg);
                }
            }
        } else if (sub == PerkSubcategory.RANGED_FIREARMS) {
            int hollowRank = data.getPerkRank("ranged_firearm_hollow");
            if (hollowRank > 0 && attacker.getRandom().nextDouble() < (0.16 + hollowRank * 0.08)) {
                applyBleed(attacker, target, 2.0f + hollowRank * 2.0f, 60);
            }
        } else if (sub == PerkSubcategory.RANGED_ENERGY_HEAVY) {
            if (data.getPerkRank("ranged_energy_focus") > 0) {
                target.igniteForSeconds(3.0f);
            }
            if (data.getPerkRank("ranged_energy_melt") > 0) {
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
            }
            int arcRank = data.getPerkRank("ranged_energy_arc");
            if (arcRank > 0 && attacker.getRandom().nextDouble() < (0.16 + arcRank * 0.08)) {
                float arcDmg = out * 0.45f;
                int hit = 0;
                for (LivingEntity nb : findHostileNeighbors(attacker, target, 6.0)) {
                    if (hit >= 2) break;
                    dealSkillDamage(attacker, nb, attacker.damageSources().indirectMagic(attacker, attacker), arcDmg);
                    drawParticleLine(attacker.serverLevel(), target.getBoundingBox().getCenter(), nb.getBoundingBox().getCenter(), ParticleTypes.ELECTRIC_SPARK, 8);
                    hit++;
                }
            }
            if (triggerHypernova) {
                float novaDmg = out * (0.60f + hypernovaRank * 0.15f);
                detonateSafeSplash(attacker, target, novaDmg, 4.2, true);
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, true, false));
            }
        } else if (sub == PerkSubcategory.RANGED_THROWN) {
            int jaggedRank = data.getPerkRank("ranged_thrown_bleed");
            if (jaggedRank > 0 && attacker.getRandom().nextDouble() < (0.18 + jaggedRank * 0.10)) {
                applyBleed(attacker, target, 2.0f + jaggedRank * 2.0f, 60);
            }
            if (data.getPerkRank("ranged_thrown_cripple") > 0) {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 1));
            }
            int stormRank = data.getPerkRank("ranged_thrown_storm");
            if (stormRank > 0) {
                float cleaveDmg = out * (0.28f + stormRank * 0.08f);
                for (LivingEntity nb : findHostileNeighbors(attacker, target, 3.2)) {
                    dealSkillDamage(attacker, nb, attacker.damageSources().thrown(attacker, attacker), cleaveDmg);
                }
            }
            int vampRank = data.getPerkRank("ranged_thrown_vampire");
            if (vampRank > 0) {
                long lastTh = THROWN_HEAL_LAST_MS.getOrDefault(attacker.getUUID(), 0L);
                if (nowMs - lastTh >= 1500L) {
                    THROWN_HEAL_LAST_MS.put(attacker.getUUID(), nowMs);
                    attacker.heal(vampRank * 1.0f);
                }
            }

            // Phantom Volley (Legendary thrown echo hit to nearby enemy!)
            int phRank = data.getPerkRank("ranged_leg_phantom_return");
            if (phRank > 0 && attacker.getRandom().nextDouble() < (0.35 + phRank * 0.20)) {
                List<LivingEntity> nearby = findHostileNeighbors(attacker, target, 7.0);
                if (!nearby.isEmpty()) {
                    LivingEntity echoTarget = nearby.get(0);
                    dealSkillDamage(attacker, echoTarget, attacker.damageSources().thrown(attacker, attacker), out * 0.75f);
                    drawParticleLine(attacker.serverLevel(), target.getBoundingBox().getCenter(), echoTarget.getBoundingBox().getCenter(), ParticleTypes.CRIT, 8);
                }
            }
        }

        // Crit (Pinpoint Focus + Eagle-Eye Draw + Six-Shooter Showdown + Apex Deadeye)
        int critRank = data.getPerkRank("ranged_pinpoint_crit");
        int deadeyeRank = data.getPerkRank("ranged_leg_deadeye");
        int eagleRank = sub == PerkSubcategory.RANGED_ARCHERY ? data.getPerkRank("ranged_archery_eagle_eye") : 0;
        double critChance = (critRank > 0 ? 0.09 + critRank * 0.06 : 0.0) + deadeyeRank * 0.08 + eagleRank * 0.06;
        if (triggerSixShooter || (critChance > 0.0 && attacker.getRandom().nextDouble() < Math.min(0.75, critChance))) {
            out *= (deadeyeRank > 0 ? 1.75f : 1.65f);
            attacker.serverLevel().sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 10, 0.25, 0.25, 0.25, 0.12);
        }

        // Cryo Rounds
        int frostRank = data.getPerkRank("ranged_frost_tips");
        if (frostRank > 0 && attacker.getRandom().nextDouble() < (0.15 + frostRank * 0.10)) {
            out += frostRank * 2.0f;
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
            attacker.serverLevel().sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY() + 1.0, target.getZ(), 8, 0.3, 0.4, 0.3, 0.04);
        }

        // Hunter's Mark
        int markRank = data.getPerkRank("ranged_hunter_mark");
        if (markRank > 0) {
            HUNTER_MARKS.put(target.getUUID(), new HunterMark(now + 100L, 0.05f + markRank * 0.04f));
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, true, false));
        }

        // Explosive Payload (projectile-agnostic terrain-safe blast)
        int blastRank = data.getPerkRank("ranged_explosive_heads");
        if (blastRank > 0 && attacker.getRandom().nextDouble() < (0.12 + blastRank * 0.07)) {
            detonateSafeSplash(attacker, target, out * (0.30f + blastRank * 0.10f), 3.0, false);
        }

        // Cluster Ordnance (Legendary for Heavy Ordnance, Firearms & Thrown!)
        if (sub == PerkSubcategory.RANGED_ENERGY_HEAVY || sub == PerkSubcategory.RANGED_FIREARMS || sub == PerkSubcategory.RANGED_THROWN) {
            int ordRank = data.getPerkRank("ranged_leg_ordnance");
            if (ordRank > 0 && attacker.getRandom().nextDouble() < (0.22 + ordRank * 0.14)) {
                detonateSafeSplash(attacker, target, out * 0.60f, 3.6, true);
            }
        }

        // Ricochet Barrage (Legendary projectile-agnostic bounce!)
        int ricoRank = data.getPerkRank("ranged_leg_ricochet");
        if (ricoRank > 0 && attacker.getRandom().nextDouble() < Math.min(0.95, 0.35 + (ricoRank - 1) * 0.30)) {
            List<LivingEntity> nearby = findHostileNeighbors(attacker, target, 9.0);
            if (!nearby.isEmpty()) {
                LivingEntity bounce = nearby.get(0);
                dealSkillDamage(attacker, bounce, attacker.damageSources().playerAttack(attacker), out * 0.70f);
                drawParticleLine(attacker.serverLevel(), target.getBoundingBox().getCenter(), bounce.getBoundingBox().getCenter(), ParticleTypes.END_ROD, 10);
                attacker.serverLevel().playSound(null, target.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6f, 1.75f);
            }
        }

        // Siphoning Shots (1s wall-clock ICD)
        int siphonRank = data.getPerkRank("ranged_vampiric_quiver");
        if (siphonRank > 0) {
            long last = SIPHON_LAST_MS.getOrDefault(attacker.getUUID(), 0L);
            if (nowMs - last >= 1000L) {
                SIPHON_LAST_MS.put(attacker.getUUID(), nowMs);
                attacker.heal(siphonRank * 1.0f);
            }
        }
        return out;
    }

    /**
     * Tracks right-click use of genuine active Support items (Spell Horn, Music Sheet, Warhorns,
     * active Aether support totems, spell scrolls, throwable potions) with a 4-second per-player ICD.
     * Explicitly excludes Totem of Undying and passive revive totems!
     */
    @SubscribeEvent
    public void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || sp.getCooldowns().isOnCooldown(stack.getItem())) return;

        ResourceLocation rl = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String ns = rl.getNamespace();
        String path = rl.getPath().toLowerCase(Locale.ROOT);

        // Explicitly block Totem of Undying and passive death/revive totems from triggering support auras or XP!
        if (path.contains("totem_of_undying") || path.contains("death_totem")) {
            return;
        }

        boolean isActiveSupportItem = path.contains("spell_horn")
                || path.contains("music_sheet")
                || path.contains("warhorn")
                || path.equals("aerwhale_totem")
                || path.equals("moa_totem")
                || path.equals("zephyr_totem")
                || stack.getItem() instanceof ThrowablePotionItem
                || ("irons_spellbooks".equals(ns) && path.contains("scroll"));

        if (isActiveSupportItem) {
            long nowMs = System.currentTimeMillis();
            long lastBuff = BUFF_ITEM_LAST_MS.getOrDefault(sp.getUUID(), 0L);
            if (nowMs - lastBuff >= BUFF_ITEM_ICD_MS) {
                BUFF_ITEM_LAST_MS.put(sp.getUUID(), nowMs);
                PlayerSkillData data = PlayerSkillData.load(sp);
                data.setLastUsedSubcategory(SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUPPORT);
                PlayerSkillData.save(sp, data);
                SkillModCompatBridge.triggerSupportBuffAuras(sp, data);
                grantCategoryXp(sp, SkillCategory.MAGIC, 10, true);
            }
        } else if (path.contains("flask_cannon")) {
            PlayerSkillData data = PlayerSkillData.load(sp);
            data.setLastUsedSubcategory(SkillCategory.MAGIC, PerkSubcategory.MAGIC_HEALING);
            PlayerSkillData.save(sp, data);
        }
    }

    @SubscribeEvent
    public void onShieldBlock(LivingShieldBlockEvent event) {
        if (!event.getBlocked()) return;
        if (event.getEntity().level().isClientSide()) return;
        if (!(event.getEntity() instanceof ServerPlayer defender)) return;
        Entity attacker = event.getDamageSource().getEntity();
        if (attacker == null || attacker == defender || attacker instanceof Player) return;

        PlayerSkillData data = PlayerSkillData.load(defender);
        data.setLastUsedSubcategory(SkillCategory.DEFENSE, PerkSubcategory.DEFENSE_SHIELD);
        PlayerSkillData.save(defender, data);

        long now = defender.level().getGameTime();
        long nowMs = System.currentTimeMillis();
        long lastXp = DEFENSE_XP_LAST_TICK.getOrDefault(defender.getUUID(), 0L);
        if (now - lastXp >= 10L) {
            DEFENSE_XP_LAST_TICK.put(defender.getUUID(), now);
            grantCategoryXp(defender, SkillCategory.DEFENSE, 14, true);
        }

        float blocked = event.getBlockedDamage();

        // 1. Sturdy Guard + Shield Repulse + Counter-Guard direct counter damage
        float counterDmg = data.getPerkRank("def_shield_poise") * 2.0f;
        int repulseRank = data.getPerkRank("def_shield_push");
        if (repulseRank > 0) counterDmg += 2.0f + repulseRank * 2.0f;
        int bashRank = data.getPerkRank("def_shield_bash");
        if (bashRank > 0) counterDmg += 3.0f + bashRank * 3.0f;

        if (attacker instanceof LivingEntity livingAttacker) {
            if (counterDmg > 0.0f) {
                dealSkillDamage(defender, livingAttacker, defender.damageSources().thorns(defender), counterDmg);
            }
            int fortKbRank = data.getPerkRank("def_shield_fortify");
            if (repulseRank > 0 || bashRank > 0 || fortKbRank > 0) {
                Vec3 push = livingAttacker.position().subtract(defender.position()).normalize().scale(0.50 + repulseRank * 0.12 + fortKbRank * 0.04);
                livingAttacker.push(push.x, 0.25, push.z);
            }
            if (data.getPerkRank("def_shield_retaliate") > 0) {
                SHIELD_RIPOSTE_UNTIL_MS.put(defender.getUUID(), nowMs + 3000L);
            }
            int sancBannerRank = data.getPerkRank("def_shield_sanctuary");
            if (sancBannerRank > 0) {
                long lastSanc = SHIELD_SANC_LAST_MS.getOrDefault(defender.getUUID(), 0L);
                if (nowMs - lastSanc >= 6000L) {
                    SHIELD_SANC_LAST_MS.put(defender.getUUID(), nowMs);
                    float abs = Math.min(12.0f, sancBannerRank * 2.0f);
                    for (ServerPlayer ally : defender.serverLevel().players()) {
                        if (ally != defender && ally.isAlive() && ally.distanceToSqr(defender) <= 64.0 && ally.getAbsorptionAmount() < abs) {
                            ally.setAbsorptionAmount(abs);
                        }
                    }
                }
            }
            if (bashRank > 0) {
                livingAttacker.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
                if (defender.getRandom().nextDouble() < 0.25) {
                    event.setShieldDamage(0.0f);
                }
            }
        }

        // 2. Bulwark Mending & Unbreakable Bastion heal-on-block (1.5s ICD)
        int mendRank = data.getPerkRank("def_shield_mending");
        int bastionRank = data.getPerkRank("def_leg_bastion_wall");
        if (mendRank > 0 || bastionRank > 0) {
            long lastHeal = SHIELD_HEAL_LAST_MS.getOrDefault(defender.getUUID(), 0L);
            if (nowMs - lastHeal >= SHIELD_PROC_ICD_MS) {
                SHIELD_HEAL_LAST_MS.put(defender.getUUID(), nowMs);
                defender.heal(mendRank * 1.0f + bastionRank * 2.0f);
                if (bastionRank > 0) {
                    for (ServerPlayer ally : defender.serverLevel().players()) {
                        if (ally.isAlive() && ally.distanceToSqr(defender) <= 100.0) {
                            ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 0, true, false));
                        }
                    }
                }
            }
        }

        // 3. Shockwave Parry (4-block AoE Slowness II + Absorption, 1.5s ICD)
        int shockRank = data.getPerkRank("def_shield_shockwave");
        if (shockRank > 0) {
            long lastShock = SHOCKWAVE_PARRY_LAST_MS.getOrDefault(defender.getUUID(), 0L);
            if (nowMs - lastShock >= SHIELD_PROC_ICD_MS) {
                SHOCKWAVE_PARRY_LAST_MS.put(defender.getUUID(), nowMs);
                float abs = Math.min(16.0f, Math.max(defender.getAbsorptionAmount(), shockRank * 2.0f));
                defender.setAbsorptionAmount(abs);
                for (LivingEntity nb : findHostileNeighbors(defender, defender, 4.0)) {
                    nb.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                }
                defender.serverLevel().sendParticles(ParticleTypes.CLOUD, defender.getX(), defender.getY() + 0.6, defender.getZ(), 14, 1.2, 0.2, 1.2, 0.05);
            }
        }

        // 4. Mirror Aegis (Legendary: reflect 80%..185% blocked dmg in a 4-block blast, 1.5s ICD!)
        int mirrorRank = data.getPerkRank("def_leg_mirror_aegis");
        if (mirrorRank > 0 && blocked > 0.5f) {
            long lastMirror = MIRROR_AEGIS_LAST_MS.getOrDefault(defender.getUUID(), 0L);
            if (nowMs - lastMirror >= SHIELD_PROC_ICD_MS) {
                MIRROR_AEGIS_LAST_MS.put(defender.getUUID(), nowMs);
                float blastDmg = Math.min(45.0f, blocked * (0.80f + mirrorRank * 0.35f));
                defender.setAbsorptionAmount(Math.min(18.0f, Math.max(defender.getAbsorptionAmount(), 4.0f)));
                defender.serverLevel().sendParticles(ParticleTypes.END_ROD, defender.getX(), defender.getY() + 1.0, defender.getZ(), 20, 1.4, 0.5, 1.4, 0.08);
                defender.serverLevel().playSound(null, defender.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.8f, 1.35f);
                for (LivingEntity nb : findHostileNeighbors(defender, defender, 4.0)) {
                    dealSkillDamage(defender, nb, defender.damageSources().thorns(defender), blastDmg);
                    nb.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 1));
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide()) return;

        // 1. Undying Resolve (Defense Legendary cheat death — persisted to PlayerSkillData NBT so relogging NEVER resets cooldown!)
        if (event.getEntity() instanceof ServerPlayer sp && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            PlayerSkillData data = PlayerSkillData.load(sp);
            int undyingRank = data.getPerkRank("def_leg_undying_resolve");
            if (undyingRank > 0) {
                long nowMs = System.currentTimeMillis();
                long cdMs = (155L - undyingRank * 20L) * 1000L;
                if (nowMs >= data.getUndyingCooldownUntilMs()) {
                    data.setUndyingCooldownUntilMs(nowMs + cdMs);
                    PlayerSkillData.save(sp, data);
                    event.setCanceled(true);
                    sp.setHealth(4.0f);
                    sp.setAbsorptionAmount(Math.max(sp.getAbsorptionAmount(), 8.0f));
                    sp.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 3));
                    sp.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
                    sp.serverLevel().sendParticles(ParticleTypes.TOTEM_OF_UNDYING, sp.getX(), sp.getY() + 1.0, sp.getZ(), 40, 0.5, 0.8, 0.5, 0.35);
                    sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0f, 1.0f);
                    sp.displayClientMessage(Component.literal("§6✦ Undying Resolve saved you from death!"), true);
                    return;
                }
            }
        }

        // 2. Summon kill triggers (Sovereign Legion + Soul Siphon)
        LivingEntity dead = event.getEntity();
        Entity killer = event.getSource().getEntity();
        if (killer != null && !(killer instanceof Player) && !(dead instanceof Player)) {
            ServerPlayer owner = resolveSummonOwner(killer, dead.getServer());
            if (owner != null) {
                PlayerSkillData data = PlayerSkillData.load(owner);
                int legionRank = data.getPerkRank("magic_leg_sovereign_legion");
                if (legionRank > 0) owner.heal(legionRank * 2.0f);
                int siphonRank = data.getPerkRank("magic_mana_siphon");
                if (siphonRank > 0) {
                    SkillModCompatBridge.restoreManaFraction(owner, siphonRank * 0.10f);
                    owner.heal(siphonRank * 1.0f);
                }
                if (dead.getMaxHealth() >= 100.0f && isHostileTarget(owner, dead)) {
                    grantCategoryXp(owner, SkillCategory.MAGIC, 65, true);
                }
                return;
            }
        }

        // 3. Player kill triggers & Boss kill XP bonus
        if (!(killer instanceof ServerPlayer sp) || dead instanceof Player) return;
        PlayerSkillData data = PlayerSkillData.load(sp);
        DamageSource src = event.getSource();
        String msgId = src.getMsgId() == null ? "" : src.getMsgId().toLowerCase(Locale.ROOT);
        String srcCls = src.getClass().getName();
        boolean magicKill = srcCls.contains("ironsspellbooks") || srcCls.contains("arsnouveau")
                || src.is(DamageTypeTags.WITCH_RESISTANT_TO) || msgId.contains("magic") || msgId.contains("spell");
        boolean rangedKill = src.is(DamageTypeTags.IS_PROJECTILE) || src.getDirectEntity() instanceof Projectile;
        boolean meleeKill = !magicKill && !rangedKill;

        if (meleeKill) {
            int momRank = data.getPerkRank("melee_momentum");
            if (momRank > 0) {
                int dur = (2 + momRank * 2) * 20;
                sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, dur, 1, true, false));
                sp.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, dur, 0, true, false));
            }
            int reaperRank = data.getPerkRank("melee_leg_reaper_harvest");
            if (reaperRank > 0) sp.heal(reaperRank * 2.0f);

            PerkSubcategory killedSub = WeaponClassifier.classifyMeleeWeapon(sp.getMainHandItem());
            if (killedSub == PerkSubcategory.MELEE_HEAVY) {
                int quakeRank = data.getPerkRank("melee_heavy_quake");
                if (quakeRank > 0) {
                    float qDmg = 3.0f + quakeRank * 2.0f;
                    sp.serverLevel().sendParticles(ParticleTypes.EXPLOSION, dead.getX(), dead.getY() + 0.5, dead.getZ(), 2, 0.5, 0.2, 0.5, 0.0);
                    for (LivingEntity nb : findHostileNeighbors(sp, dead, 3.2)) {
                        dealSkillDamage(sp, nb, sp.damageSources().playerAttack(sp), qDmg);
                        nb.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 1));
                    }
                }
            } else if (killedSub == PerkSubcategory.MELEE_REACH) {
                int vortRank = data.getPerkRank("melee_reach_vortex");
                if (vortRank > 0) {
                    sp.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, (3 + vortRank) * 20, 0, true, false));
                }
            } else if (killedSub == PerkSubcategory.MELEE_SPELLBLADE) {
                int overRank = data.getPerkRank("melee_leg_spellblade_overload");
                if (overRank > 0) {
                    SkillModCompatBridge.restoreManaFraction(sp, overRank * 0.06f);
                }
            }
        }

        if (rangedKill) {
            PerkSubcategory rSub = WeaponClassifier.classifyRangedWeapon(sp.getMainHandItem());
            if (rSub == PerkSubcategory.RANGED_ARCHERY) {
                int windStepRank = data.getPerkRank("ranged_archery_wind_step");
                if (windStepRank > 0) {
                    int dur = (2 + windStepRank * 2) * 20;
                    sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, dur, 1, true, false));
                    sp.addEffect(new MobEffectInstance(MobEffects.JUMP, dur, 0, true, false));
                }
            } else if (rSub == PerkSubcategory.RANGED_FIREARMS) {
                int gsRank = data.getPerkRank("ranged_firearm_gunslinger");
                if (gsRank > 0) {
                    sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, (2 + gsRank * 2) * 20, 0, true, false));
                }
            }
        }

        if (magicKill) {
            int siphonRank = data.getPerkRank("magic_mana_siphon");
            if (siphonRank > 0) {
                SkillModCompatBridge.restoreManaFraction(sp, siphonRank * 0.10f);
                sp.heal(siphonRank * 1.0f);
            }
            int arcMomRank = data.getPerkRank("magic_arcane_momentum");
            if (arcMomRank > 0) {
                sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, (3 + arcMomRank * 2) * 20, 0, true, false));
                SkillModCompatBridge.restoreManaFraction(sp, arcMomRank * 0.06f);
            }
        }

        // Battle Hardened (Defense kill heal, 2s ICD)
        int juggKillRank = data.getPerkRank("def_juggernaut_regen");
        if (juggKillRank > 0) {
            long nowMs = System.currentTimeMillis();
            long lastKh = KILL_HEAL_LAST_MS.getOrDefault(sp.getUUID(), 0L);
            if (nowMs - lastKh >= 2000L) {
                KILL_HEAL_LAST_MS.put(sp.getUUID(), nowMs);
                sp.heal(juggKillRank * 1.0f);
            }
        }

        if (dead.getMaxHealth() >= 100.0f && isHostileTarget(sp, dead)) {
            SkillCategory bonusCat = magicKill ? SkillCategory.MAGIC : (rangedKill ? SkillCategory.RANGED : SkillCategory.MELEE);
            grantCategoryXp(sp, bonusCat, 65, true);
        }
    }

    @SubscribeEvent
    public void onUseItemTick(LivingEntityUseItemEvent.Tick event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        ItemStack stack = event.getItem();
        if (!(stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem || stack.getItem() instanceof ProjectileWeaponItem)) {
            return;
        }
        PlayerSkillData data = PlayerSkillData.load(sp);
        double speedBonus = data.getPerkRank("ranged_quick_draw") * 0.06
                + data.getPerkRank("ranged_deadeye_charge") * 0.11
                + data.getPerkRank("ranged_leg_deadeye") * 0.15;
        if (speedBonus <= 0.01) return;

        float acc = CHARGE_FRACTION.getOrDefault(sp.getUUID(), 0.0f) + (float) speedBonus;
        int extraTicks = (int) Math.floor(acc);
        CHARGE_FRACTION.put(sp.getUUID(), acc - extraTicks);
        if (extraTicks > 0 && event.getDuration() > 1) {
            event.setDuration(Math.max(1, event.getDuration() - extraTicks));
        }
    }

    @SubscribeEvent
    public void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof AbstractArrow arrow)) return;
        CompoundTag tag = arrow.getPersistentData();
        if (tag.getBoolean("synota_skill_arrow")) return;
        if (!(arrow.getOwner() instanceof ServerPlayer sp)) return;

        tag.putBoolean("synota_skill_arrow", true);
        PlayerSkillData data = PlayerSkillData.load(sp);

        int bonusPierce = computeBonusPierce(data);
        if (bonusPierce > 0) {
            setArrowPierceLevel(arrow, (byte) Math.min(12, arrow.getPierceLevel() + bonusPierce));
        }

        int saverRank = data.getPerkRank("ranged_ammo_saver");
        if (saverRank > 0 && sp.getRandom().nextDouble() < saverRank * 0.10
                && !sp.isCreative() && arrow.pickup == AbstractArrow.Pickup.ALLOWED) {
            sp.getInventory().add(new ItemStack(Items.ARROW));
            arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        }

        int multiRank = data.getPerkRank("ranged_leg_twin_volley");
        if (multiRank > 0) {
            double chance = multiRank >= 3 ? 1.0 : 0.35 * multiRank;
            if (sp.getRandom().nextDouble() < chance) {
                spawnSplitArrows(sp, arrow);
            }
        }
    }

    private static void spawnSplitArrows(ServerPlayer sp, AbstractArrow original) {
        ServerLevel level = sp.serverLevel();
        Vec3 vel = original.getDeltaMovement();
        double speed = vel.length();
        if (speed < 0.25) return;
        Vec3 dir = vel.normalize();
        Vec3 right = dir.cross(new Vec3(0.0, 1.0, 0.0));
        right = right.lengthSqr() < 1e-4 ? new Vec3(1.0, 0.0, 0.0) : right.normalize();

        for (double off : new double[]{-0.095, 0.095}) {
            Vec3 splitDir = dir.add(right.scale(off)).normalize();
            Arrow bonus = new Arrow(level, sp, new ItemStack(Items.ARROW), null);
            bonus.setPos(original.getX(), original.getY(), original.getZ());
            bonus.setBaseDamage(original.getBaseDamage() * 0.72);
            bonus.setCritArrow(original.isCritArrow());
            setArrowPierceLevel(bonus, (byte) Math.min(12, original.getPierceLevel()));
            bonus.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            bonus.getPersistentData().putBoolean("synota_skill_arrow", true);
            bonus.getPersistentData().putBoolean("synota_split_arrow", true);
            bonus.setDeltaMovement(splitDir.scale(speed));
            level.addFreshEntity(bonus);
        }
    }

    // -------------------------------------------------------------------------
    // SERVER TICK LOOP (Double Strikes, Arcane Echoes, Bleeds, Firearm Cooldown Haste)
    // -------------------------------------------------------------------------
    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server == null) return;

        // 1. Scheduled Twin Echo Double Strikes
        if (!DOUBLE_STRIKES.isEmpty()) {
            Iterator<ScheduledDoubleStrike> it = DOUBLE_STRIKES.iterator();
            List<ScheduledDoubleStrike> next = new ArrayList<>();
            while (it.hasNext()) {
                ScheduledDoubleStrike s = it.next();
                it.remove();
                if (s.ticksLeft() > 1) {
                    next.add(new ScheduledDoubleStrike(s.playerId(), s.targetId(), s.dimId(), s.damage(), s.ticksLeft() - 1));
                    continue;
                }
                ServerPlayer sp = server.getPlayerList().getPlayer(s.playerId());
                if (sp == null || !sp.serverLevel().dimension().location().toString().equals(s.dimId())) continue;
                Entity targetEnt = sp.serverLevel().getEntity(s.targetId());
                if (targetEnt instanceof LivingEntity target && target.isAlive()) {
                    dealEchoDamage(sp, target, sp.damageSources().playerAttack(sp), s.damage());
                    sp.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(), 1, 0, 0, 0, 0);
                    sp.serverLevel().sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(), 8, 0.25, 0.25, 0.25, 0.12);
                    sp.serverLevel().playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.7f, 1.45f);
                }
            }
            DOUBLE_STRIKES.addAll(next);
        }

        // 2. Scheduled Astral Echo AoE bursts
        if (!ARCANE_ECHOS.isEmpty()) {
            Iterator<ScheduledArcaneEcho> it = ARCANE_ECHOS.iterator();
            List<ScheduledArcaneEcho> next = new ArrayList<>();
            while (it.hasNext()) {
                ScheduledArcaneEcho e = it.next();
                it.remove();
                if (e.ticksLeft() > 1) {
                    next.add(new ScheduledArcaneEcho(e.playerId(), e.dimId(), e.pos(), e.damage(), e.ticksLeft() - 1));
                    continue;
                }
                ServerPlayer sp = server.getPlayerList().getPlayer(e.playerId());
                if (sp == null || !sp.serverLevel().dimension().location().toString().equals(e.dimId())) continue;
                ServerLevel lvl = sp.serverLevel();
                Vec3 c = e.pos();
                lvl.sendParticles(ParticleTypes.DRAGON_BREATH, c.x, c.y, c.z, 18, 0.8, 0.6, 0.8, 0.08);
                lvl.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.35f);
                AABB box = new AABB(c, c).inflate(3.0);
                for (LivingEntity nb : lvl.getEntitiesOfClass(LivingEntity.class, box, m -> isHostileTarget(sp, m))) {
                    dealSkillDamage(sp, nb, sp.damageSources().indirectMagic(sp, sp), e.damage());
                }
            }
            ARCANE_ECHOS.addAll(next);
        }

        // 3. Bounded Bleeds & Arcane Scorch ticks (never strips target invulnerableTime!)
        if (!BLEEDS.isEmpty()) {
            Iterator<Map.Entry<BleedKey, ActiveBleed>> it = BLEEDS.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<BleedKey, ActiveBleed> entry = it.next();
                ActiveBleed b = entry.getValue();
                ServerPlayer sp = server.getPlayerList().getPlayer(b.playerId());
                if (sp == null || !sp.serverLevel().dimension().location().toString().equals(b.dimId())) {
                    it.remove();
                    continue;
                }
                Entity targetEnt = sp.serverLevel().getEntity(b.targetId());
                if (!(targetEnt instanceof LivingEntity target) || !target.isAlive()) {
                    it.remove();
                    continue;
                }

                if (b.ticksLeft() % 15 == 0) {
                    DamageSource ds = b.magic() ? sp.damageSources().indirectMagic(sp, sp) : sp.damageSources().playerAttack(sp);
                    dealSkillDamage(sp, target, ds, b.damagePerTick());
                    sp.serverLevel().sendParticles(
                            b.magic() ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.DAMAGE_INDICATOR,
                            target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                            3, 0.2, 0.3, 0.2, 0.04
                    );
                }
                if (b.ticksLeft() > 1) {
                    entry.setValue(new ActiveBleed(b.playerId(), b.targetId(), b.dimId(), b.damagePerTick(), b.ticksLeft() - 1, b.magic()));
                } else {
                    it.remove();
                }
            }
        }

        // 4. Quick Reloader + Thermal Venting + Apex Deadeye — tick down firearm/ordnance/laser item cooldowns faster!
        if (server.getTickCount() % 5 == 0) {
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                ItemStack held = sp.getMainHandItem();
                if (!held.isEmpty() && sp.getCooldowns().isOnCooldown(held.getItem())) {
                    PerkSubcategory rSub = WeaponClassifier.classifyRangedWeapon(held);
                    if (rSub == PerkSubcategory.RANGED_FIREARMS || rSub == PerkSubcategory.RANGED_ENERGY_HEAVY) {
                        PlayerSkillData data = PlayerSkillData.load(sp);
                        double haste = data.getPerkRank("ranged_leg_deadeye") * 0.15
                                + (rSub == PerkSubcategory.RANGED_ENERGY_HEAVY
                                ? data.getPerkRank("ranged_energy_cooling") * 0.06
                                : data.getPerkRank("ranged_firearm_haste") * 0.08);
                        if (haste > 0.01 && sp.getRandom().nextDouble() < Math.min(0.85, haste)) {
                            sp.getCooldowns().tick();
                        }
                    }
                }
            }
        }

        // 5. Periodic Unstoppable Slowness immunity & Hunter's Mark cleanup
        if (server.getTickCount() % 20 == 0) {
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                if (sp.isAlive() && sp.getHealth() >= sp.getMaxHealth() * 0.50f && sp.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) {
                    if (PlayerSkillData.load(sp).getPerkRank("def_unstoppable") > 0) {
                        sp.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                    }
                }
            }
            long now = server.overworld().getGameTime();
            HUNTER_MARKS.entrySet().removeIf(e -> e.getValue().untilTick() <= now);
        }

        // 6. Periodic pruning of expired wall-clock cooldown maps
        if (server.getTickCount() % 200 == 0) {
            long nowMs = System.currentTimeMillis();
            SHIELD_HEAL_LAST_MS.entrySet().removeIf(e -> nowMs - e.getValue() > 30_000L);
            SIPHON_LAST_MS.entrySet().removeIf(e -> nowMs - e.getValue() > 30_000L);
            REACTIVE_AEGIS_LAST_MS.entrySet().removeIf(e -> nowMs - e.getValue() > 60_000L);
            VANGUARD_OATH_LAST_MS.entrySet().removeIf(e -> nowMs - e.getValue() > 60_000L);
            MIRROR_AEGIS_LAST_MS.entrySet().removeIf(e -> nowMs - e.getValue() > 30_000L);
            SHOCKWAVE_PARRY_LAST_MS.entrySet().removeIf(e -> nowMs - e.getValue() > 30_000L);
            BUFF_ITEM_LAST_MS.entrySet().removeIf(e -> nowMs - e.getValue() > 30_000L);
            TWIN_ECHO_LAST_MS.entrySet().removeIf(e -> nowMs - e.getValue() > 30_000L);
            SPELLBLADE_MANA_LAST_MS.entrySet().removeIf(e -> nowMs - e.getValue() > 30_000L);
            HEAVY_JUGG_LAST_MS.entrySet().removeIf(e -> nowMs - e.getValue() > 30_000L);
            HEMORRHAGE_HEAL_LAST_MS.entrySet().removeIf(e -> nowMs - e.getValue() > 30_000L);
            THROWN_HEAL_LAST_MS.entrySet().removeIf(e -> nowMs - e.getValue() > 30_000L);
            ADRENALINE_LAST_MS.entrySet().removeIf(e -> nowMs - e.getValue() > 30_000L);
            IRON_WILL_LAST_MS.entrySet().removeIf(e -> nowMs - e.getValue() > 30_000L);
            KILL_HEAL_LAST_MS.entrySet().removeIf(e -> nowMs - e.getValue() > 30_000L);
            SHIELD_SANC_LAST_MS.entrySet().removeIf(e -> nowMs - e.getValue() > 30_000L);
            SHIELD_RIPOSTE_UNTIL_MS.entrySet().removeIf(e -> nowMs > e.getValue());
        }
    }

    // -------------------------------------------------------------------------
    // LIFECYCLE & PERSISTENCE
    // -------------------------------------------------------------------------
    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) syncPlayerNow(sp);
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        DEFENSE_XP_LAST_TICK.remove(id);
        CHARGE_FRACTION.remove(id);
        HEAVY_HIT_COUNTER.remove(id);
        SPELLBLADE_HIT_COUNTER.remove(id);
        FIREARM_HIT_COUNTER.remove(id);
        ENERGY_HIT_COUNTER.remove(id);
        SPELL_HIT_COUNTER.remove(id);
        FAST_COMBOS.remove(id);
        THROWN_COMBOS.remove(id);
        SHIELD_RIPOSTE_UNTIL_MS.remove(id);
        // Active combat cooldowns (Reactive Aegis, Vanguard Oath, Shield Procs, Buff ICD) intentionally survive relogging
        // and Undying Resolve is persisted directly in PlayerSkillData NBT!
        SkillModCompatBridge.cleanupPlayer(id);
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        DEFENSE_XP_LAST_TICK.clear();
        SHIELD_HEAL_LAST_MS.clear();
        SIPHON_LAST_MS.clear();
        REACTIVE_AEGIS_LAST_MS.clear();
        VANGUARD_OATH_LAST_MS.clear();
        MIRROR_AEGIS_LAST_MS.clear();
        SHOCKWAVE_PARRY_LAST_MS.clear();
        BUFF_ITEM_LAST_MS.clear();
        TWIN_ECHO_LAST_MS.clear();
        SPELLBLADE_MANA_LAST_MS.clear();
        HEAVY_JUGG_LAST_MS.clear();
        HEMORRHAGE_HEAL_LAST_MS.clear();
        THROWN_HEAL_LAST_MS.clear();
        ADRENALINE_LAST_MS.clear();
        IRON_WILL_LAST_MS.clear();
        KILL_HEAL_LAST_MS.clear();
        SHIELD_SANC_LAST_MS.clear();
        SHIELD_RIPOSTE_UNTIL_MS.clear();
        CHARGE_FRACTION.clear();
        HEAVY_HIT_COUNTER.clear();
        SPELLBLADE_HIT_COUNTER.clear();
        FIREARM_HIT_COUNTER.clear();
        ENERGY_HIT_COUNTER.clear();
        SPELL_HIT_COUNTER.clear();
        FAST_COMBOS.clear();
        THROWN_COMBOS.clear();
        HUNTER_MARKS.clear();
        DOUBLE_STRIKES.clear();
        ARCANE_ECHOS.clear();
        BLEEDS.clear();
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) syncPlayerNow(sp);
    }

    @SubscribeEvent
    public void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) syncPlayerNow(sp);
    }

    // -------------------------------------------------------------------------
    // INTERNAL HELPERS
    // -------------------------------------------------------------------------
    private static PerkSubcategory inferProjectileSubcategory(ServerPlayer attacker, Entity direct, String msgId) {
        PerkSubcategory held = WeaponClassifier.classifyRangedWeapon(attacker.getMainHandItem());
        if (held != PerkSubcategory.RANGED_GENERAL) return held;
        if (direct instanceof AbstractArrow && !(direct instanceof net.minecraft.world.entity.projectile.ThrownTrident)) {
            return PerkSubcategory.RANGED_ARCHERY;
        }
        String dName = direct != null ? direct.getType().toString().toLowerCase(Locale.ROOT) : "";
        ResourceLocation directTypeId = direct != null ? BuiltInRegistries.ENTITY_TYPE.getKey(direct.getType()) : null;
        if (directTypeId != null && "scguns".equals(directTypeId.getNamespace())) {
            String p = directTypeId.getPath().toLowerCase(Locale.ROOT);
            if (p.contains("grenade") || p.contains("bomb")) {
                return PerkSubcategory.RANGED_THROWN;
            }
            return PerkSubcategory.RANGED_FIREARMS;
        }
        if (dName.contains("laser") || dName.contains("rocket") || dName.contains("cannon")
                || dName.contains("railgun") || dName.contains("plasma") || dName.contains("beam")) {
            return PerkSubcategory.RANGED_ENERGY_HEAVY;
        }
        if (dName.contains("bullet") || dName.contains("gun") || dName.contains("dart")) {
            return PerkSubcategory.RANGED_FIREARMS;
        }
        if (dName.contains("trident") || dName.contains("kunai") || dName.contains("chakram")
                || dName.contains("dagger") || dName.contains("spear") || dName.contains("bomb") || msgId.contains("trident")) {
            return PerkSubcategory.RANGED_THROWN;
        }
        return PerkSubcategory.RANGED_GENERAL;
    }

    private static ServerPlayer resolveSummonOwner(Entity attacker, MinecraftServer server) {
        if (attacker == null || server == null) return null;
        CompoundTag pd = attacker.getPersistentData();
        if (pd.hasUUID("synota_summon_owner")) {
            return server.getPlayerList().getPlayer(pd.getUUID("synota_summon_owner"));
        }
        if (attacker instanceof OwnableEntity own && own.getOwnerUUID() != null) {
            return server.getPlayerList().getPlayer(own.getOwnerUUID());
        }
        return null;
    }

    private static void detonateSafeSplash(ServerPlayer attacker, LivingEntity center, float splashDmg, double radius, boolean applyWeakness) {
        attacker.serverLevel().sendParticles(ParticleTypes.EXPLOSION, center.getX(), center.getY() + 0.8, center.getZ(), 2, 0.35, 0.35, 0.35, 0.0);
        attacker.serverLevel().playSound(null, center.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.55f, 1.35f);
        for (LivingEntity nb : findHostileNeighbors(attacker, center, radius)) {
            dealSkillDamage(attacker, nb, attacker.damageSources().explosion(attacker, attacker), splashDmg);
            if (applyWeakness) {
                nb.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
            }
        }
    }

    private static List<LivingEntity> findHostileNeighbors(ServerPlayer owner, LivingEntity center, double radius) {
        return owner.serverLevel().getEntitiesOfClass(
                LivingEntity.class,
                center.getBoundingBox().inflate(radius),
                e -> e != center && isHostileTarget(owner, e)
        );
    }

    private static boolean isHostileTarget(ServerPlayer owner, LivingEntity e) {
        if (e == null || e == owner || !e.isAlive() || e.isInvulnerable()) return false;
        if (e instanceof Player || e instanceof AbstractVillager) return false;
        if (e instanceof TamableAnimal ta && ta.isTame()) return false;
        if (e.getPersistentData().hasUUID("synota_summon_owner")) return false;
        if (e instanceof Enemy) return true;
        if (e instanceof Mob m) {
            return m.getTarget() == owner || m.getTarget() instanceof Player || m.isAggressive();
        }
        return false;
    }

    private static int computeOffenseXp(ServerPlayer attacker, LivingEntity target, float damage) {
        if (target == null || damage <= 0.0f || !isHostileTarget(attacker, target)) return 0;
        float cappedDmg = Math.min(damage, Math.max(4.0f, target.getMaxHealth()));
        return Math.max(2, Math.min(48, Math.round(cappedDmg * 1.45f)));
    }

    private static volatile java.lang.reflect.Method arrowSetPierceMethod = null;
    private static volatile boolean arrowSetPierceResolved = false;

    private static void setArrowPierceLevel(AbstractArrow arrow, byte level) {
        if (!arrowSetPierceResolved) {
            arrowSetPierceResolved = true;
            try {
                java.lang.reflect.Method m = AbstractArrow.class.getDeclaredMethod("setPierceLevel", byte.class);
                m.setAccessible(true);
                arrowSetPierceMethod = m;
            } catch (Throwable ignored) {
            }
        }
        if (arrowSetPierceMethod != null) {
            try {
                arrowSetPierceMethod.invoke(arrow, level);
            } catch (Throwable ignored) {
            }
        }
    }

    private static void drawParticleLine(ServerLevel level, Vec3 a, Vec3 b, net.minecraft.core.particles.ParticleOptions particle, int steps) {
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) Math.max(1, steps);
            level.sendParticles(particle, a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.z + (b.z - a.z) * t, 1, 0.04, 0.04, 0.04, 0.0);
        }
    }
}
