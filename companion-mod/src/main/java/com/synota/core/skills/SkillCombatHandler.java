package com.synota.core.skills;

import com.synota.core.network.ShowToastPacket;
import com.synota.core.network.SyncSkillStatePacket;
import com.synota.core.network.SynotaNetwork;
import com.synota.core.progression.FrontierTier;
import com.synota.core.progression.ProgressionSyncHandler;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Core server gameplay engine for Synota's Roguelike Combat Mastery system.
 * Handles 4-category XP gain, Tier-capped level-ups, 3-card offer generation,
 * all custom combat procs (Double Strike, Extra Pierce, Multishot, Ghost Step,
 * Hunter's Mark, Chain Conduit, Astral Echo, Undying Resolve, etc.), and persistence.
 */
public final class SkillCombatHandler {
    private static final ThreadLocal<Boolean> IN_SKILL_PROC = ThreadLocal.withInitial(() -> false);

    private static final Map<UUID, Long> ARMOR_XP_LAST_TICK = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> SIPHON_LAST_TICK = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> REACTIVE_AEGIS_LAST_TICK = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> UNDYING_LAST_TICK = new ConcurrentHashMap<>();
    private static final Map<UUID, Float> CHARGE_FRACTION = new ConcurrentHashMap<>();
    private static final Map<UUID, List<DamageSample>> RECENT_DAMAGE_TAKEN = new ConcurrentHashMap<>();
    private static final Map<UUID, HunterMark> HUNTER_MARKS = new ConcurrentHashMap<>();

    private static final List<ScheduledDoubleStrike> DOUBLE_STRIKES = new ArrayList<>();
    private static final List<ScheduledArcaneEcho> ARCANE_ECHOS = new ArrayList<>();
    private static final List<ActiveBleed> BLEEDS = new ArrayList<>();

    private record DamageSample(long tick, float amount) {}
    private record HunterMark(long untilTick, float bonusMult) {}
    private record ScheduledDoubleStrike(UUID playerId, UUID targetId, String dimId, float damage, int ticksLeft) {}
    private record ScheduledArcaneEcho(UUID playerId, String dimId, Vec3 pos, float damage, int ticksLeft) {}
    private record ActiveBleed(UUID playerId, UUID targetId, String dimId, float damagePerTick, int ticksLeft, boolean magic) {}

    // -------------------------------------------------------------------------
    // SAFE PROCS / HELPER API
    // -------------------------------------------------------------------------
    public static void dealSkillDamage(ServerPlayer attacker, LivingEntity target, DamageSource source, float amount) {
        if (target == null || !target.isAlive() || amount <= 0.0f) return;
        boolean prev = IN_SKILL_PROC.get();
        IN_SKILL_PROC.set(true);
        try {
            target.invulnerableTime = 0;
            target.hurt(source, amount);
        } finally {
            IN_SKILL_PROC.set(prev);
        }
    }

    public static void applyBleed(ServerPlayer attacker, LivingEntity target, float totalDamage, int durationTicks) {
        if (attacker == null || target == null || !target.isAlive() || durationTicks <= 0) return;
        int pulses = Math.max(1, durationTicks / 15);
        float perPulse = totalDamage / pulses;
        BLEEDS.add(new ActiveBleed(attacker.getUUID(), target.getUUID(), attacker.serverLevel().dimension().location().toString(), perPulse, durationTicks, false));
    }

    public static void applyMagicScorch(ServerPlayer attacker, LivingEntity target, float totalDamage, int durationTicks) {
        if (attacker == null || target == null || !target.isAlive() || durationTicks <= 0) return;
        int pulses = Math.max(1, durationTicks / 15);
        float perPulse = totalDamage / pulses;
        BLEEDS.add(new ActiveBleed(attacker.getUUID(), target.getUUID(), attacker.serverLevel().dimension().location().toString(), perPulse, durationTicks, true));
    }

    public static int computeBonusPierce(PlayerSkillData data) {
        int bonus = 0;
        bonus += data.getPerkRank("ranged_piercing_volley");
        bonus += data.getPerkRank("ranged_rail_pierce") * 2;
        bonus += data.getPerkRank("capstone_phantom_quiver");
        return Math.min(10, bonus);
    }

    public static float consumeRecentDamageTaken(ServerPlayer player) {
        List<DamageSample> list = RECENT_DAMAGE_TAKEN.remove(player.getUUID());
        if (list == null || list.isEmpty()) return 0.0f;
        long cutoff = player.level().getGameTime() - 160L;
        float sum = 0.0f;
        for (DamageSample s : list) {
            if (s.tick() >= cutoff) sum += s.amount();
        }
        return sum;
    }

    public static void syncToClient(ServerPlayer player, PlayerSkillData data, boolean newlyLeveled) {
        if (player == null || data == null) return;
        long now = player.level().getGameTime();
        SynotaNetwork.sendToPlayer(player, new SyncSkillStatePacket(data.toTag(now), newlyLeveled));
    }

    public static void syncPlayerNow(ServerPlayer player) {
        if (player == null) return;
        PlayerSkillData data = PlayerSkillData.load(player);
        SkillAttributeApplier.applyAll(player, data);
        syncToClient(player, data, false);
    }

    // -------------------------------------------------------------------------
    // XP & LEVELING ENGINE (Tier-Capped, 3-Card Draft Generator)
    // -------------------------------------------------------------------------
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

        while (curLvl < tierCap) {
            int req = PlayerSkillData.xpRequiredForNextLevel(curLvl);
            if (curXp < req) break;
            curXp -= req;
            curLvl++;
            levelsGained++;
            boolean mythic = SkillRegistry.isMythicLevel(curLvl);
            List<String> offers = SkillRegistry.rollThreeOffers(cat, curLvl, partyTier, data.getPerkRanksView(), player.getRandom());
            data.enqueueDraft(new PlayerSkillData.PendingDraft(cat, curLvl, mythic, offers));
        }

        // Clamp banked XP cleanly below next threshold if we just hit the Tier cap
        if (curLvl >= tierCap) {
            int capReq = PlayerSkillData.xpRequiredForNextLevel(curLvl);
            curXp = Math.min(curXp, Math.max(0, capReq - 1));
        }

        data.setLevel(cat, curLvl);
        data.setXp(cat, curXp);
        PlayerSkillData.save(player, data);

        if (levelsGained > 0) {
            boolean mythic = SkillRegistry.isMythicLevel(curLvl);
            String title = mythic
                    ? (cat.displayName + " Lv. " + curLvl + " · MYTHIC DRAFT!")
                    : (cat.displayName + " Level " + curLvl + " Reached");
            String sub = "Press K to choose 1 of 3 upgrades (" + data.getPendingDrafts().size() + " pending)";
            SynotaNetwork.sendToPlayer(player, new ShowToastPacket(ShowToastPacket.Kind.UNLOCK, title, sub));
            if (mythic) {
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
        for (int i = 0; i < count && curLvl < cap; i++) {
            curLvl++;
            gained++;
            boolean mythic = SkillRegistry.isMythicLevel(curLvl);
            List<String> offers = SkillRegistry.rollThreeOffers(cat, curLvl, partyTier, data.getPerkRanksView(), player.getRandom());
            data.enqueueDraft(new PlayerSkillData.PendingDraft(cat, curLvl, mythic, offers));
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

    public static void handlePickOffer(ServerPlayer player, int draftIndex, int choiceIndex) {
        if (player == null) return;
        PlayerSkillData data = PlayerSkillData.load(player);
        List<PlayerSkillData.PendingDraft> list = data.getPendingDrafts();
        if (list.isEmpty()) return;

        int safeIdx = (draftIndex >= 0 && draftIndex < list.size()) ? draftIndex : 0;
        PlayerSkillData.PendingDraft draft = data.pollDraft(safeIdx);
        if (draft == null) return;
        if (choiceIndex < 0 || choiceIndex >= draft.offerIds().size()) {
            // Re-enqueue if invalid index
            data.enqueueDraft(draft);
            return;
        }

        String pickedId = draft.offerIds().get(choiceIndex);
        SkillPerk perk = SkillRegistry.get(pickedId);
        if (perk == null) return;

        data.addPerkRank(pickedId);
        int newRank = data.getPerkRank(pickedId);
        PlayerSkillData.save(player, data);
        SkillAttributeApplier.applyAll(player, data);
        syncToClient(player, data, false);

        player.serverLevel().playSound(
                null,
                player.blockPosition(),
                perk.rarity == SkillRarity.MYTHIC || perk.rarity == SkillRarity.LEGENDARY
                        ? SoundEvents.ENCHANTMENT_TABLE_USE
                        : SoundEvents.EXPERIENCE_ORB_PICKUP,
                SoundSource.PLAYERS,
                0.85f,
                perk.rarity == SkillRarity.MYTHIC ? 1.3f : 1.15f
        );
        player.displayClientMessage(Component.literal("§6✦ Unlocked §f" + perk.name + " §7(Rank " + newRank + ")"), true);
    }

    public static void handleEquipActive(ServerPlayer player, int slot, String perkId) {
        if (player == null) return;
        PlayerSkillData data = PlayerSkillData.load(player);
        data.setEquippedActive(slot, perkId);
        PlayerSkillData.save(player, data);
        syncToClient(player, data, false);
    }

    public static int respecPlayer(ServerPlayer player, SkillCategory optionalSingle) {
        if (player == null) return 0;
        PlayerSkillData data = PlayerSkillData.load(player);
        int partyTier = ProgressionSyncHandler.getPartyTier(player);
        int draftsQueued = 0;

        SkillCategory[] targets = optionalSingle == null ? SkillCategory.values() : new SkillCategory[]{optionalSingle};
        for (SkillCategory cat : targets) {
            int lvl = data.getLevel(cat);
            data.clearCategoryPerks(cat);
            for (int lv = 1; lv <= lvl; lv++) {
                boolean mythic = SkillRegistry.isMythicLevel(lv);
                List<String> offers = SkillRegistry.rollThreeOffers(cat, lv, partyTier, Map.of(), player.getRandom());
                data.enqueueDraft(new PlayerSkillData.PendingDraft(cat, lv, mythic, offers));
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
        if (held.getItem() instanceof BowItem || held.getItem() instanceof CrossbowItem
                || held.getItem() instanceof ProjectileWeaponItem || held.getItem() instanceof TridentItem) {
            return SkillCategory.RANGED;
        }
        if (SkillModCompatBridge.isMagicItem(player)) {
            return SkillCategory.MAGIC;
        }
        if (held.getItem() instanceof net.minecraft.world.item.ShieldItem) {
            return SkillCategory.ARMOR;
        }
        ResourceLocation rl = ForgeRegistries.ITEMS.getKey(held.getItem());
        if (rl != null) {
            String path = rl.getPath().toLowerCase(Locale.ROOT);
            if (path.contains("gun") || path.contains("rifle") || path.contains("pistol") || path.contains("blaster") || path.contains("bow")) {
                return SkillCategory.RANGED;
            }
        }
        return SkillCategory.MELEE;
    }

    // -------------------------------------------------------------------------
    // MAGIC DAMAGE HOOK (Invoked by SkillModCompatBridge AND vanilla magic hits)
    // -------------------------------------------------------------------------
    public static float handleMagicDamageDealt(ServerPlayer sp, LivingEntity target, float amount, boolean fromModEvent) {
        if (IN_SKILL_PROC.get() || sp == null || target == null || amount <= 0.0f) return amount;
        if (target instanceof Player) return amount;

        PlayerSkillData data = PlayerSkillData.load(sp);
        float out = amount;

        // 1. Hunter's Mark party bonus
        HunterMark mark = HUNTER_MARKS.get(target.getUUID());
        if (mark != null && mark.untilTick() > sp.level().getGameTime()) {
            out *= (1.0f + mark.bonusMult());
        }

        // 2. Astral Surge (Spell Crit)
        int critRank = data.getPerkRank("magic_spell_crit");
        if (critRank > 0) {
            double chance = 0.10 + critRank * 0.08;
            if (sp.getRandom().nextDouble() < chance) {
                out *= 1.65f;
                sp.serverLevel().sendParticles(ParticleTypes.WITCH, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 10, 0.3, 0.3, 0.3, 0.1);
            }
        }

        // 3. Arcane Scorch (DoT)
        int burnRank = data.getPerkRank("magic_elemental_burn");
        if (burnRank > 0) {
            applyMagicScorch(sp, target, out * (0.08f * burnRank), 60);
        }

        // 4. Chain Conduit (Chain Lightning to 2 nearby enemies)
        int chainRank = data.getPerkRank("magic_chain_spark");
        if (chainRank > 0) {
            double chance = 0.18 + chainRank * 0.10;
            if (sp.getRandom().nextDouble() < chance) {
                float chainDmg = out * (0.35f + chainRank * 0.10f);
                List<LivingEntity> nearby = sp.serverLevel().getEntitiesOfClass(
                        LivingEntity.class,
                        target.getBoundingBox().inflate(5.5),
                        e -> e != sp && e != target && e.isAlive() && !(e instanceof Player) && !(e instanceof TamableAnimal ta && ta.isTame())
                );
                int hit = 0;
                for (LivingEntity nb : nearby) {
                    if (hit >= 2) break;
                    dealSkillDamage(sp, nb, sp.damageSources().indirectMagic(sp, sp), chainDmg);
                    drawParticleLine(sp.serverLevel(), target.getBoundingBox().getCenter(), nb.getBoundingBox().getCenter(), ParticleTypes.ELECTRIC_SPARK, 8);
                    hit++;
                }
            }
        }

        // 5. Astral Echo (Delayed AoE explosion 0.4s later)
        int echoRank = data.getPerkRank("magic_twin_resonance");
        if (echoRank > 0) {
            double chance = 0.15 + echoRank * 0.12;
            if (sp.getRandom().nextDouble() < chance) {
                float echoDmg = out * (0.45f + echoRank * 0.15f);
                ARCANE_ECHOS.add(new ScheduledArcaneEcho(sp.getUUID(), sp.serverLevel().dimension().location().toString(), target.getBoundingBox().getCenter(), echoDmg, 8));
            }
        }

        // 6. Magic XP (scaled by damage, capped against target max HP so chickens don't grant boss XP)
        int xp = computeOffenseXp(target, out);
        if (xp > 0) {
            grantCategoryXp(sp, SkillCategory.MAGIC, xp, true);
        }
        return out;
    }

    // -------------------------------------------------------------------------
    // FORGE COMBAT EVENTS
    // -------------------------------------------------------------------------
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onLivingAttack(LivingAttackEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (!(event.getEntity() instanceof ServerPlayer defender)) return;
        if (defender.isCreative() || defender.isSpectator()) return;
        DamageSource src = event.getSource();
        if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;

        // Ghost Step + Immortal Bulwark — chance to take ZERO damage when hit!
        if (src.getEntity() != null || src.getDirectEntity() != null) {
            PlayerSkillData data = PlayerSkillData.load(defender);
            int ghostRank = data.getPerkRank("armor_phase_dodge");
            int bulwarkRank = data.getPerkRank("capstone_immortal_bulwark");
            double chance = 0.0;
            if (ghostRank > 0) chance += 0.06 + ghostRank * 0.08;
            if (bulwarkRank > 0) chance += bulwarkRank * 0.05;
            chance = Math.min(0.45, chance);
            if (chance > 0.0 && defender.getRandom().nextDouble() < chance) {
                event.setCanceled(true);
                defender.serverLevel().sendParticles(ParticleTypes.END_ROD, defender.getX(), defender.getY() + 1.0, defender.getZ(), 14, 0.4, 0.6, 0.4, 0.08);
                defender.serverLevel().playSound(null, defender.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.55f, 1.65f);
                defender.displayClientMessage(Component.literal("§b✦ Ghost Step — Hit Negated!"), true);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.NORMAL)
    public void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (IN_SKILL_PROC.get()) return;

        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        float amount = event.getAmount();
        if (amount <= 0.0f) return;

        // ---------------------------------------------------------------------
        // A. DEFENDER SIDE (ARMOR TRACK & CO-OP DEFENSE PROCS)
        // ---------------------------------------------------------------------
        if (victim instanceof ServerPlayer defender && !defender.isCreative() && !defender.isSpectator()) {
            PlayerSkillData defData = PlayerSkillData.load(defender);
            long now = defender.level().getGameTime();

            // 1. Last Stand (<40% HP damage reduction + Regen)
            int lastStandRank = defData.getPerkRank("armor_last_stand");
            if (lastStandRank > 0 && defender.getHealth() <= defender.getMaxHealth() * 0.40f) {
                float dr = Math.min(0.45f, 0.14f + lastStandRank * 0.08f);
                amount *= (1.0f - dr);
                if (!defender.hasEffect(MobEffects.REGENERATION)) {
                    defender.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, true, false));
                }
            }

            // 2. Vanguard Aura (nearby teammate has armor_guardian_aura!)
            float bestAllyAura = 0.0f;
            for (ServerPlayer ally : defender.serverLevel().players()) {
                if (ally == defender || !ally.isAlive() || ally.distanceToSqr(defender) > 100.0) continue;
                int auraRank = PlayerSkillData.load(ally).getPerkRank("armor_guardian_aura");
                if (auraRank > 0) {
                    bestAllyAura = Math.max(bestAllyAura, 0.06f + auraRank * 0.04f);
                }
            }
            if (bestAllyAura > 0.0f) {
                amount *= (1.0f - Math.min(0.25f, bestAllyAura));
            }

            // 3. Reactive Aegis on heavy hit (>= 4 dmg)
            int reactiveRank = defData.getPerkRank("armor_reactive_shield");
            if (reactiveRank > 0 && amount >= 4.0f) {
                long last = REACTIVE_AEGIS_LAST_TICK.getOrDefault(defender.getUUID(), 0L);
                if (now - last >= 240L) {
                    REACTIVE_AEGIS_LAST_TICK.put(defender.getUUID(), now);
                    float abs = Math.min(20.0f, Math.max(defender.getAbsorptionAmount(), reactiveRank * 4.0f));
                    defender.setAbsorptionAmount(abs);
                    defender.serverLevel().sendParticles(ParticleTypes.WAX_ON, defender.getX(), defender.getY() + 1.0, defender.getZ(), 10, 0.4, 0.5, 0.4, 0.05);
                }
            }

            // 4. Record recent combat damage taken for Vengeful Nova & award Armor XP
            Entity trueAttacker = source.getEntity();
            if (trueAttacker != null && trueAttacker != defender && !(trueAttacker instanceof Player)) {
                RECENT_DAMAGE_TAKEN.computeIfAbsent(defender.getUUID(), k -> new ArrayList<>())
                        .add(new DamageSample(now, amount));
                long lastXp = ARMOR_XP_LAST_TICK.getOrDefault(defender.getUUID(), 0L);
                if (now - lastXp >= 10L) {
                    ARMOR_XP_LAST_TICK.put(defender.getUUID(), now);
                    int armorXp = Math.max(3, Math.min(36, Math.round(amount * 2.4f)));
                    grantCategoryXp(defender, SkillCategory.ARMOR, armorXp, true);
                }
            }

            event.setAmount(amount);
            return;
        }

        // ---------------------------------------------------------------------
        // B. ATTACKER SIDE (MELEE / RANGED / GENERIC MAGIC TRACKS)
        // ---------------------------------------------------------------------
        Entity trueAttacker = source.getEntity();
        if (!(trueAttacker instanceof ServerPlayer attacker) || victim == attacker || victim instanceof Player) return;

        // Skip duplicate Iron's / Ars spell damage already processed by SkillModCompatBridge
        String msgId = source.getMsgId() == null ? "" : source.getMsgId().toLowerCase(Locale.ROOT);
        String srcClass = source.getClass().getName();
        if (srcClass.contains("ironsspellbooks") || srcClass.contains("arsnouveau")) {
            return;
        }

        PlayerSkillData atkData = PlayerSkillData.load(attacker);
        long now = attacker.level().getGameTime();

        // Apply Hunter's Mark co-op amplification first
        HunterMark existingMark = HUNTER_MARKS.get(victim.getUUID());
        if (existingMark != null && existingMark.untilTick() > now) {
            amount *= (1.0f + existingMark.bonusMult());
        }

        // Classify damage type: Ranged vs Magic vs Melee
        Entity direct = source.getDirectEntity();
        boolean isProjectile = source.is(DamageTypeTags.IS_PROJECTILE)
                || direct instanceof Projectile
                || msgId.contains("arrow")
                || msgId.contains("trident")
                || msgId.contains("bullet")
                || msgId.contains("shot");

        boolean isMagic = !isProjectile && (
                source.is(DamageTypeTags.WITCH_RESISTANT_TO)
                        || msgId.contains("magic")
                        || msgId.contains("sonic")
                        || msgId.contains("spell")
                        || msgId.contains("soul")
                        || msgId.contains("arcane")
                        || SkillModCompatBridge.isMagicItem(attacker)
        );

        if (isProjectile) {
            amount = processRangedHit(attacker, victim, direct, atkData, amount, now);
            int xp = computeOffenseXp(victim, amount);
            if (xp > 0) grantCategoryXp(attacker, SkillCategory.RANGED, xp, true);
        } else if (isMagic) {
            amount = handleMagicDamageDealt(attacker, victim, amount, false);
        } else if (direct == attacker || msgId.contains("player") || msgId.contains("mob") || msgId.contains("slash") || msgId.contains("epicfight")) {
            amount = processMeleeHit(attacker, victim, atkData, amount, now);
            int xp = computeOffenseXp(victim, amount);
            if (xp > 0) grantCategoryXp(attacker, SkillCategory.MELEE, xp, true);
        }

        event.setAmount(amount);
    }

    private float processMeleeHit(ServerPlayer attacker, LivingEntity target, PlayerSkillData data, float amount, long now) {
        float out = amount;

        // 1. Executioner (<35% HP)
        int execRank = data.getPerkRank("melee_executioner");
        if (execRank > 0 && target.getHealth() <= target.getMaxHealth() * 0.35f) {
            out *= (1.0f + execRank * 0.12f);
        }

        // 2. Giant Slayer (80+ max HP)
        int giantRank = data.getPerkRank("melee_giant_slayer");
        if (giantRank > 0 && target.getMaxHealth() >= 80.0f) {
            out *= (1.0f + giantRank * 0.12f);
        }

        // 3. Reaper's Harvest (% missing HP bonus, capped for bosses)
        int reaperRank = data.getPerkRank("melee_reaper_harvest");
        if (reaperRank > 0) {
            float missing = Math.max(0.0f, target.getMaxHealth() - target.getHealth());
            float bonus = Math.min(18.0f * reaperRank, missing * (0.04f * reaperRank));
            out += bonus;
        }

        // 4. Brutal Criticals
        int critRank = data.getPerkRank("melee_brutal_crit");
        if (critRank > 0 && attacker.getRandom().nextDouble() < (0.08 + critRank * 0.08)) {
            out *= 1.65f;
            attacker.serverLevel().sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 10, 0.3, 0.3, 0.3, 0.15);
            attacker.serverLevel().playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 0.8f, 1.25f);
        }

        // 5. Serrated Bleed
        int bleedRank = data.getPerkRank("melee_serrated_bleed");
        if (bleedRank > 0 && attacker.getRandom().nextDouble() < (0.15 + bleedRank * 0.10)) {
            applyBleed(attacker, target, 2.0f + bleedRank * 2.0f, 60);
        }

        // 6. Sweeping Cleave
        int cleaveRank = data.getPerkRank("melee_sweeping_cleave");
        if (cleaveRank > 0) {
            float cleaveDmg = out * (0.24f + cleaveRank * 0.10f);
            List<LivingEntity> nearby = attacker.serverLevel().getEntitiesOfClass(
                    LivingEntity.class,
                    target.getBoundingBox().inflate(2.8),
                    e -> e != attacker && e != target && e.isAlive() && !(e instanceof Player) && !(e instanceof TamableAnimal ta && ta.isTame())
            );
            for (LivingEntity nb : nearby) {
                dealSkillDamage(attacker, nb, attacker.damageSources().playerAttack(attacker), cleaveDmg);
            }
            if (!nearby.isEmpty()) {
                attacker.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY() + 1.0, target.getZ(), 1, 0, 0, 0, 0);
            }
        }

        // 7. Twin Echo Strike (Double Strike! Guaranteed during Bloodlust Frenzy)
        int dblRank = data.getPerkRank("melee_double_strike");
        boolean bloodlust = SkillActiveExecutor.isBloodlustActive(attacker, now);
        if (dblRank > 0 || bloodlust) {
            double chance = bloodlust ? 1.0 : (dblRank >= 3 ? 1.0 : 0.35 * dblRank);
            if (attacker.getRandom().nextDouble() < chance) {
                float echoMult = dblRank > 0 ? (0.55f + dblRank * 0.10f) : 0.60f;
                DOUBLE_STRIKES.add(new ScheduledDoubleStrike(
                        attacker.getUUID(),
                        target.getUUID(),
                        attacker.serverLevel().dimension().location().toString(),
                        out * echoMult,
                        3
                ));
            }
        }
        return out;
    }

    private float processRangedHit(ServerPlayer attacker, LivingEntity target, Entity projectile, PlayerSkillData data, float amount, long now) {
        float out = amount;

        // 1. Marksman's Distance (up to +12% per rank at 24 blocks)
        int longshotRank = data.getPerkRank("ranged_longshot");
        if (longshotRank > 0) {
            double dist = Math.min(24.0, attacker.distanceTo(target));
            float factor = (float) (dist / 24.0) * (0.12f * longshotRank);
            out *= (1.0f + factor);
        }

        // 2. Skewering Lance bonus piercing damage
        int railRank = data.getPerkRank("ranged_rail_pierce");
        if (railRank > 0) {
            out *= (1.0f + railRank * 0.12f);
        }

        // 3. Pinpoint Focus Crit
        int critRank = data.getPerkRank("ranged_pinpoint_crit");
        if (critRank > 0 && attacker.getRandom().nextDouble() < (0.10 + critRank * 0.08)) {
            out *= 1.70f;
            attacker.serverLevel().sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 10, 0.25, 0.25, 0.25, 0.12);
        }

        // 4. Frostbite Tips
        int frostRank = data.getPerkRank("ranged_frost_tips");
        if (frostRank > 0 && attacker.getRandom().nextDouble() < (0.15 + frostRank * 0.12)) {
            out += frostRank * 2.0f;
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
            attacker.serverLevel().sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY() + 1.0, target.getZ(), 8, 0.3, 0.4, 0.3, 0.04);
        }

        // 5. Hunter's Mark (co-op team amplification!)
        int markRank = data.getPerkRank("ranged_hunter_mark");
        if (markRank > 0) {
            HUNTER_MARKS.put(target.getUUID(), new HunterMark(now + 100L, 0.06f + markRank * 0.04f));
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, true, false));
        }

        // 6. Blast Arrows (terrain-safe splash!)
        int blastRank = data.getPerkRank("ranged_explosive_heads");
        if (blastRank > 0 && attacker.getRandom().nextDouble() < (0.12 + blastRank * 0.08)) {
            float splashDmg = out * (0.35f + blastRank * 0.10f);
            attacker.serverLevel().sendParticles(ParticleTypes.EXPLOSION, target.getX(), target.getY() + 0.8, target.getZ(), 2, 0.3, 0.3, 0.3, 0.0);
            attacker.serverLevel().playSound(null, target.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.55f, 1.4f);
            List<LivingEntity> nearby = attacker.serverLevel().getEntitiesOfClass(
                    LivingEntity.class,
                    target.getBoundingBox().inflate(3.0),
                    e -> e != attacker && e != target && e.isAlive() && !(e instanceof Player) && !(e instanceof TamableAnimal ta && ta.isTame())
            );
            for (LivingEntity nb : nearby) {
                dealSkillDamage(attacker, nb, attacker.damageSources().explosion(attacker, attacker), splashDmg);
            }
        }

        // 7. Siphoning Shots (0.8s ICD heal)
        int siphonRank = data.getPerkRank("ranged_vampiric_quiver");
        if (siphonRank > 0) {
            long last = SIPHON_LAST_TICK.getOrDefault(attacker.getUUID(), 0L);
            if (now - last >= 16L) {
                SIPHON_LAST_TICK.put(attacker.getUUID(), now);
                attacker.heal(siphonRank * 1.0f);
            }
        }
        return out;
    }

    @SubscribeEvent
    public void onShieldBlock(ShieldBlockEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (!(event.getEntity() instanceof ServerPlayer defender)) return;
        Entity attacker = event.getDamageSource().getEntity();
        if (attacker == null || attacker == defender || attacker instanceof Player) return;

        // Reward Armor XP for skillful blocking!
        long now = defender.level().getGameTime();
        long lastXp = ARMOR_XP_LAST_TICK.getOrDefault(defender.getUUID(), 0L);
        if (now - lastXp >= 10L) {
            ARMOR_XP_LAST_TICK.put(defender.getUUID(), now);
            grantCategoryXp(defender, SkillCategory.ARMOR, 14, true);
        }

        // Counter-Guard shield bash perk
        PlayerSkillData data = PlayerSkillData.load(defender);
        int bashRank = data.getPerkRank("armor_shield_bash");
        if (bashRank > 0 && attacker instanceof LivingEntity livingAttacker) {
            float counterDmg = 4.0f + bashRank * 3.0f;
            dealSkillDamage(defender, livingAttacker, defender.damageSources().thorns(defender), counterDmg);
            Vec3 push = livingAttacker.position().subtract(defender.position()).normalize().scale(0.65);
            livingAttacker.push(push.x, 0.25, push.z);
            defender.heal(bashRank * 1.0f);
            defender.serverLevel().sendParticles(ParticleTypes.CRIT, livingAttacker.getX(), livingAttacker.getY() + 1.0, livingAttacker.getZ(), 10, 0.3, 0.3, 0.3, 0.1);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide()) return;

        // 1. Undying Resolve (player cheat death)
        if (event.getEntity() instanceof ServerPlayer sp && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            PlayerSkillData data = PlayerSkillData.load(sp);
            int undyingRank = data.getPerkRank("armor_undying_resolve");
            if (undyingRank > 0) {
                long now = sp.level().getGameTime();
                long cdTicks = (140L - undyingRank * 25L) * 20L;
                long last = UNDYING_LAST_TICK.getOrDefault(sp.getUUID(), -999999L);
                if (now - last >= cdTicks) {
                    UNDYING_LAST_TICK.put(sp.getUUID(), now);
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

        // 2. Kill-trigger perks & Boss kill XP bonus
        Entity killer = event.getSource().getEntity();
        LivingEntity dead = event.getEntity();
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
            int reaperRank = data.getPerkRank("melee_reaper_harvest");
            if (reaperRank > 0) {
                sp.heal(reaperRank * 2.0f);
            }
        }

        if (magicKill) {
            int siphonRank = data.getPerkRank("magic_mana_siphon");
            if (siphonRank > 0) {
                SkillModCompatBridge.restoreManaFraction(sp, siphonRank * 0.12f);
                sp.heal(siphonRank * 1.0f);
            }
        }

        // Boss kill bonus XP!
        if (dead.getMaxHealth() >= 100.0f) {
            SkillCategory bonusCat = magicKill ? SkillCategory.MAGIC : (rangedKill ? SkillCategory.RANGED : SkillCategory.MELEE);
            grantCategoryXp(sp, bonusCat, 65, true);
        }
    }

    /**
     * Quick Draw / Deadeye Tension / Hawkeye Overdrive — accelerates bow & crossbow draw speed!
     */
    @SubscribeEvent
    public void onUseItemTick(LivingEntityUseItemEvent.Tick event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        ItemStack stack = event.getItem();
        if (!(stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem || stack.getItem() instanceof ProjectileWeaponItem)) {
            return;
        }
        PlayerSkillData data = PlayerSkillData.load(sp);
        double speedBonus = 0.0;
        speedBonus += data.getPerkRank("ranged_quick_draw") * 0.08;
        speedBonus += data.getPerkRank("ranged_deadeye_charge") * 0.15;
        speedBonus += data.getPerkRank("capstone_phantom_quiver") * 0.20;
        if (SkillActiveExecutor.isHawkeyeActive(sp, sp.level().getGameTime())) {
            speedBonus += 0.60;
        }
        if (speedBonus <= 0.01) return;

        float acc = CHARGE_FRACTION.getOrDefault(sp.getUUID(), 0.0f) + (float) speedBonus;
        int extraTicks = (int) Math.floor(acc);
        CHARGE_FRACTION.put(sp.getUUID(), acc - extraTicks);
        if (extraTicks > 0 && event.getDuration() > 1) {
            event.setDuration(Math.max(1, event.getDuration() - extraTicks));
        }
    }

    /**
     * Applies Extra Pierce (+1 / +2 targets), Quiver Conservation arrow refund,
     * and Twin Volley (+2 split bonus arrows!) whenever a player fires an arrow/bolt.
     */
    @SubscribeEvent
    public void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof AbstractArrow arrow)) return;
        CompoundTag tag = arrow.getPersistentData();
        if (tag.getBoolean("synota_skill_arrow")) return;
        if (!(arrow.getOwner() instanceof ServerPlayer sp)) return;

        tag.putBoolean("synota_skill_arrow", true);
        PlayerSkillData data = PlayerSkillData.load(sp);
        long now = sp.level().getGameTime();
        boolean hawkeye = SkillActiveExecutor.isHawkeyeActive(sp, now);

        // 1. Extra Pierce (Piercing Shafts + Skewering Lance + Apex Deadeye)
        int bonusPierce = computeBonusPierce(data);
        if (bonusPierce > 0) {
            byte nextPierce = (byte) Math.min(12, arrow.getPierceLevel() + bonusPierce);
            arrow.setPierceLevel(nextPierce);
        }

        // 2. Quiver Conservation (refund arrow)
        int saverRank = data.getPerkRank("ranged_ammo_saver");
        if ((hawkeye || (saverRank > 0 && sp.getRandom().nextDouble() < saverRank * 0.12))
                && !sp.isCreative()
                && arrow.pickup == AbstractArrow.Pickup.ALLOWED) {
            sp.getInventory().add(new ItemStack(Items.ARROW));
            arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        }

        // 3. Twin Volley (2 bonus split arrows!)
        int multiRank = data.getPerkRank("ranged_multishot_fan");
        if (hawkeye || multiRank > 0) {
            double chance = hawkeye ? 1.0 : (multiRank >= 3 ? 1.0 : 0.40 * multiRank);
            if (sp.getRandom().nextDouble() < chance) {
                spawnSplitArrows(sp, arrow, bonusPierce);
            }
        }
    }

    private static void spawnSplitArrows(ServerPlayer sp, AbstractArrow original, int bonusPierce) {
        ServerLevel level = sp.serverLevel();
        Vec3 vel = original.getDeltaMovement();
        double speed = vel.length();
        if (speed < 0.25) return;
        Vec3 dir = vel.normalize();
        Vec3 up = new Vec3(0.0, 1.0, 0.0);
        Vec3 right = dir.cross(up);
        if (right.lengthSqr() < 1e-4) right = new Vec3(1.0, 0.0, 0.0);
        else right = right.normalize();

        double[] offsets = new double[]{-0.095, 0.095};
        for (double off : offsets) {
            Vec3 splitDir = dir.add(right.scale(off)).normalize();
            Arrow bonus = new Arrow(level, sp);
            bonus.setPos(original.getX(), original.getY(), original.getZ());
            bonus.setBaseDamage(original.getBaseDamage() * 0.72);
            bonus.setCritArrow(original.isCritArrow());
            bonus.setPierceLevel((byte) Math.min(12, original.getPierceLevel()));
            bonus.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            bonus.getPersistentData().putBoolean("synota_skill_arrow", true);
            bonus.setDeltaMovement(splitDir.scale(speed));
            level.addFreshEntity(bonus);
        }
    }

    // -------------------------------------------------------------------------
    // SERVER TICK LOOP (Double Strikes, Arcane Echoes, Bleeds, Unstoppable)
    // -------------------------------------------------------------------------
    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        if (server == null) return;

        SkillActiveExecutor.tickServer(server);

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
                    dealSkillDamage(sp, target, sp.damageSources().playerAttack(sp), s.damage());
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
                for (LivingEntity nb : lvl.getEntitiesOfClass(LivingEntity.class, box, m -> m != sp && m.isAlive() && !(m instanceof Player) && !(m instanceof TamableAnimal ta && ta.isTame()))) {
                    dealSkillDamage(sp, nb, sp.damageSources().indirectMagic(sp, sp), e.damage());
                }
            }
            ARCANE_ECHOS.addAll(next);
        }

        // 3. Active Bleeds & Arcane Scorch ticks
        if (!BLEEDS.isEmpty()) {
            Iterator<ActiveBleed> it = BLEEDS.iterator();
            List<ActiveBleed> next = new ArrayList<>();
            while (it.hasNext()) {
                ActiveBleed b = it.next();
                it.remove();
                ServerPlayer sp = server.getPlayerList().getPlayer(b.playerId());
                if (sp == null || !sp.serverLevel().dimension().location().toString().equals(b.dimId())) continue;
                Entity targetEnt = sp.serverLevel().getEntity(b.targetId());
                if (!(targetEnt instanceof LivingEntity target) || !target.isAlive()) continue;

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
                    next.add(new ActiveBleed(b.playerId(), b.targetId(), b.dimId(), b.damagePerTick(), b.ticksLeft() - 1, b.magic()));
                }
            }
            BLEEDS.addAll(next);
        }

        // 4. Periodic check every 20 ticks for Unstoppable Slowness immunity & cleaning old Hunter's Marks
        if (server.getTickCount() % 20 == 0) {
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                if (sp.isAlive() && sp.getHealth() >= sp.getMaxHealth() * 0.50f && sp.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) {
                    if (PlayerSkillData.load(sp).getPerkRank("armor_juggernaut_stride") > 0) {
                        sp.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                    }
                }
            }
            long now = server.overworld().getGameTime();
            HUNTER_MARKS.entrySet().removeIf(e -> e.getValue().untilTick() <= now);
        }
    }

    // -------------------------------------------------------------------------
    // LIFECYCLE & PERSISTENCE
    // -------------------------------------------------------------------------
    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            syncPlayerNow(sp);
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        ARMOR_XP_LAST_TICK.remove(id);
        SIPHON_LAST_TICK.remove(id);
        REACTIVE_AEGIS_LAST_TICK.remove(id);
        UNDYING_LAST_TICK.remove(id);
        CHARGE_FRACTION.remove(id);
        RECENT_DAMAGE_TAKEN.remove(id);
        SkillActiveExecutor.cleanupPlayer(id);
        SkillModCompatBridge.cleanupPlayer(id);
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            syncPlayerNow(sp);
        }
    }

    @SubscribeEvent
    public void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            syncPlayerNow(sp);
        }
    }

    @SubscribeEvent
    public void onPlayerClone(PlayerEvent.Clone event) {
        CompoundTag oldRoot = event.getOriginal().getPersistentData().getCompound(PlayerSkillData.NBT_ROOT);
        if (!oldRoot.isEmpty()) {
            event.getEntity().getPersistentData().put(PlayerSkillData.NBT_ROOT, oldRoot.copy());
        }
    }

    private static int computeOffenseXp(LivingEntity target, float damage) {
        if (target == null || damage <= 0.0f) return 0;
        float cappedDmg = Math.min(damage, Math.max(4.0f, target.getMaxHealth()));
        return Math.max(2, Math.min(48, Math.round(cappedDmg * 1.45f)));
    }

    private static void drawParticleLine(ServerLevel level, Vec3 a, Vec3 b, net.minecraft.core.particles.ParticleOptions particle, int steps) {
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) Math.max(1, steps);
            double x = a.x + (b.x - a.x) * t;
            double y = a.y + (b.y - a.y) * t;
            double z = a.z + (b.z - a.z) * t;
            level.sendParticles(particle, x, y, z, 1, 0.04, 0.04, 0.04, 0.0);
        }
    }
}
