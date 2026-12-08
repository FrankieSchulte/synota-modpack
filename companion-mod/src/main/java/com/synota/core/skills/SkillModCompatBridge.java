package com.synota.core.skills;

import com.synota.core.SynotaCore;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Reflection-safe runtime bridge to Iron's Spells 'n Spellbooks and Ars Nouveau events & mana APIs.
 * Supports:
 * - Offense, Healing, Summoning & Party Buff spell classification (updates Magic subcategory affinity!)
 * - Free Spell Cast procs (Zero-Cost Conduit + Leyline Heart)
 * - Amplified Sigil (+1 Spell Level)
 * - Healing perks via SpellHealEvent (bonus heal, Speed I, AoE Radiant Overflow, Cleanse, Sanctuary Light overheal shields)
 * - Summoning perks via SpellSummonEvent (owner tagging, Minion Vigor & Sovereign Legion buffs)
 * - Support Buff auras on buff casts (Lingering Blessing, Aegis Chant, Warhorn Resonance, Archon's Chorus)
 */
public final class SkillModCompatBridge {
    private static final long CAST_XP_ICD_MS = 2500L;
    private static final long SUPPORT_WARD_ICD_MS = 8000L;
    private static final long HEAL_MARTYR_ICD_MS = 6000L;

    private static final Map<UUID, Long> SUPPORT_WARD_LAST_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> HEAL_MARTYR_LAST_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> SUPPORT_AURA_LAST_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> IRONS_CAST_XP_LAST_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> HEAL_XP_LAST_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> ARS_CAST_XP_LAST_MS = new ConcurrentHashMap<>();

    private static boolean ironsLoaded = false;
    private static Method ironsGetPlayerMagicData;
    private static Method ironsAddMana;

    private static boolean arsLoaded = false;
    private static Method arsGetManaCap;
    private static Method arsAddMana;
    private static Method arsGetMaxMana;

    private SkillModCompatBridge() {}

    public static void registerDynamicListeners() {
        if (ModList.get().isLoaded("irons_spellbooks")) {
            initIronsBridge();
        }
        if (ModList.get().isLoaded("ars_nouveau")) {
            initArsBridge();
        }
    }

    private static <T extends Event> void addDynamicListener(Class<T> eventClass, Consumer<T> handler) {
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, eventClass, handler);
    }

    private static void initIronsBridge() {
        try {
            // 1. SpellOnCastEvent
            Class<? extends Event> onCastClass =
                    Class.forName("io.redspace.ironsspellbooks.api.events.SpellOnCastEvent").asSubclass(Event.class);
            Method getEntity = onCastClass.getMethod("getEntity");
            Method getSpellId = onCastClass.getMethod("getSpellId");
            Method getManaCost = onCastClass.getMethod("getManaCost");
            Method setManaCost = onCastClass.getMethod("setManaCost", int.class);
            Method getSpellLevel = onCastClass.getMethod("getSpellLevel");
            Method setSpellLevel = onCastClass.getMethod("setSpellLevel", int.class);

            addDynamicListener(onCastClass, evt -> {
                try {
                    Object ent = getEntity.invoke(evt);
                    if (!(ent instanceof ServerPlayer sp)) return;
                    String spellId = String.valueOf(getSpellId.invoke(evt));
                    PerkSubcategory sub = WeaponClassifier.classifySpellId(spellId);

                    PlayerSkillData data = PlayerSkillData.load(sp);
                    data.setLastUsedSubcategory(SkillCategory.MAGIC, sub);
                    PlayerSkillData.save(sp, data);

                    // Free-Cast check (Zero-Cost Conduit + Leyline Heart)
                    int cost = (Integer) getManaCost.invoke(evt);
                    if (cost > 0 && rollFreeCast(sp, data)) {
                        setManaCost.invoke(evt, 0);
                        notifyFreeCast(sp);
                    }

                    // Amplified Sigil (+1 Spell Level: 8/16/24%)
                    int ampRank = data.getPerkRank("magic_spell_echo_lvl");
                    if (ampRank > 0 && sp.getRandom().nextDouble() < Math.min(0.24, ampRank * 0.08)) {
                        int curLvl = (Integer) getSpellLevel.invoke(evt);
                        setSpellLevel.invoke(evt, curLvl + 1);
                        sp.displayClientMessage(Component.literal("§d✦ Amplified Sigil (+1 Spell Level)"), true);
                    }

                    // Support/Buff aura procs when casting support spells (2.5s ICD)
                    long nowMs = System.currentTimeMillis();
                    if (sub == PerkSubcategory.MAGIC_SUPPORT && cost > 0) {
                        long lastAura = SUPPORT_AURA_LAST_MS.getOrDefault(sp.getUUID(), 0L);
                        if (nowMs - lastAura >= CAST_XP_ICD_MS) {
                            SUPPORT_AURA_LAST_MS.put(sp.getUUID(), nowMs);
                            triggerSupportBuffAuras(sp, data);
                        }
                    }

                    // Magic cast XP (requires non-zero cost & 2.5s ICD; Healing XP is gated on actual HP restored in SpellHealEvent)
                    if (cost > 0 && sub != PerkSubcategory.MAGIC_HEALING) {
                        long lastCastXp = IRONS_CAST_XP_LAST_MS.getOrDefault(sp.getUUID(), 0L);
                        if (nowMs - lastCastXp >= CAST_XP_ICD_MS) {
                            IRONS_CAST_XP_LAST_MS.put(sp.getUUID(), nowMs);
                            int baseXp = (sub == PerkSubcategory.MAGIC_SUPPORT)
                                    ? Math.max(6, Math.min(20, Math.round(cost * 0.28f)))
                                    : Math.max(4, Math.min(14, Math.round(cost * 0.16f)));
                            SkillCombatHandler.grantCategoryXp(sp, SkillCategory.MAGIC, baseXp, false);
                        }
                    }
                } catch (Throwable t) {
                    SynotaCore.LOGGER.debug("Error handling Iron's SpellOnCastEvent: {}", t.toString());
                }
            });

            // 2. SpellDamageEvent
            Class<? extends Event> dmgClass =
                    Class.forName("io.redspace.ironsspellbooks.api.events.SpellDamageEvent").asSubclass(Event.class);
            Method dmgGetTarget = dmgClass.getMethod("getEntity");
            Method dmgGetAmount = dmgClass.getMethod("getAmount");
            Method dmgSetAmount = dmgClass.getMethod("setAmount", float.class);
            Method dmgGetSource = dmgClass.getMethod("getSpellDamageSource");

            addDynamicListener(dmgClass, evt -> {
                try {
                    Object targetObj = dmgGetTarget.invoke(evt);
                    Object srcObj = dmgGetSource.invoke(evt);
                    if (!(targetObj instanceof LivingEntity target) || !(srcObj instanceof DamageSource ds)) return;
                    Entity attacker = ds.getEntity();
                    if (!(attacker instanceof ServerPlayer sp) || target == sp) return;

                    float amount = (Float) dmgGetAmount.invoke(evt);
                    if (amount <= 0.0f) return;

                    float modified = SkillCombatHandler.handleMagicDamageDealt(sp, target, amount, true);
                    if (Math.abs(modified - amount) > 0.01f) {
                        dmgSetAmount.invoke(evt, modified);
                    }
                } catch (Throwable t) {
                    SynotaCore.LOGGER.debug("Error handling Iron's SpellDamageEvent: {}", t.toString());
                }
            });

            // 3. SpellHealEvent (Healing Magic XP, Affinity & Restoration Perks!)
            Class<? extends Event> healClass =
                    Class.forName("io.redspace.ironsspellbooks.api.events.SpellHealEvent").asSubclass(Event.class);
            Method healGetCaster = healClass.getMethod("getEntity");
            Method healGetTarget = healClass.getMethod("getTargetEntity");
            Method healGetAmount = healClass.getMethod("getHealAmount");

            addDynamicListener(healClass, evt -> {
                try {
                    Object casterObj = healGetCaster.invoke(evt);
                    Object targetObj = healGetTarget.invoke(evt);
                    if (!(casterObj instanceof ServerPlayer sp) || !(targetObj instanceof LivingEntity target)) return;
                    float healAmt = (Float) healGetAmount.invoke(evt);
                    if (healAmt <= 0.0f) return;
                    handleHealingSpell(sp, target, healAmt);
                } catch (Throwable t) {
                    SynotaCore.LOGGER.debug("Error handling Iron's SpellHealEvent: {}", t.toString());
                }
            });

            // 4. SpellSummonEvent (Summoning Magic Affinity, Owner Tag & Minion Buffs!)
            Class<? extends Event> sumClass =
                    Class.forName("io.redspace.ironsspellbooks.api.events.SpellSummonEvent").asSubclass(Event.class);
            Method sumGetCaster = sumClass.getMethod("getCaster");
            Method sumGetCreature = sumClass.getMethod("getCreature");

            addDynamicListener(sumClass, evt -> {
                try {
                    Object casterObj = sumGetCaster.invoke(evt);
                    Object mobObj = sumGetCreature.invoke(evt);
                    if (!(casterObj instanceof ServerPlayer sp) || !(mobObj instanceof LivingEntity summon)) return;
                    handleSummonSpawned(sp, summon);
                } catch (Throwable t) {
                    SynotaCore.LOGGER.debug("Error handling Iron's SpellSummonEvent: {}", t.toString());
                }
            });

            Class<?> magicDataClass = Class.forName("io.redspace.ironsspellbooks.api.magic.MagicData");
            ironsGetPlayerMagicData = magicDataClass.getMethod("getPlayerMagicData", LivingEntity.class);
            ironsAddMana = magicDataClass.getMethod("addMana", float.class);
            ironsLoaded = true;
            SynotaCore.LOGGER.info("Synota Roguelike Skills hooked Iron's Spells (Cast, Damage, Heal, Summon & Mana).");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("Could not initialize Iron's Spells skill bridge: {}", t.toString());
        }
    }

    private static void initArsBridge() {
        try {
            Class<? extends Event> costClass =
                    Class.forName("com.hollingsworth.arsnouveau.api.event.SpellCostCalcEvent").asSubclass(Event.class);
            Field contextField = costClass.getField("context");
            Field costField = costClass.getField("currentCost");
            Class<?> spellContextClass = Class.forName("com.hollingsworth.arsnouveau.api.spell.SpellContext");
            Method getUnwrappedCaster = spellContextClass.getMethod("getUnwrappedCaster");
            Method getSpell = spellContextClass.getMethod("getSpell");

            addDynamicListener(costClass, evt -> {
                try {
                    Object ctx = contextField.get(evt);
                    if (ctx == null) return;
                    Object caster = getUnwrappedCaster.invoke(ctx);
                    if (!(caster instanceof ServerPlayer sp)) return;

                    int cost = costField.getInt(evt);
                    if (cost > 0) {
                        PlayerSkillData data = PlayerSkillData.load(sp);
                        if (rollFreeCast(sp, data)) {
                            costField.setInt(evt, 0);
                            notifyFreeCast(sp);
                        }
                    }
                } catch (Throwable t) {
                    SynotaCore.LOGGER.debug("Error handling Ars SpellCostCalcEvent: {}", t.toString());
                }
            });

            // Award Ars Nouveau Magic XP & support auras ONLY when a spell actually resolves (never on failed/OOM casts!)
            Class<? extends Event> resolvePostClass =
                    Class.forName("com.hollingsworth.arsnouveau.api.event.SpellResolveEvent$Post").asSubclass(Event.class);
            Field resolveShooterField = resolvePostClass.getField("shooter");
            Field resolveSpellField = resolvePostClass.getField("spell");

            addDynamicListener(resolvePostClass, evt -> {
                try {
                    Object shooterObj = resolveShooterField.get(evt);
                    if (!(shooterObj instanceof ServerPlayer sp)) return;

                    Object spellObj = resolveSpellField.get(evt);
                    String spellDesc = spellObj != null ? spellObj.toString() : "";
                    PerkSubcategory sub = WeaponClassifier.classifySpellId(spellDesc);

                    PlayerSkillData data = PlayerSkillData.load(sp);
                    data.setLastUsedSubcategory(SkillCategory.MAGIC, sub);
                    PlayerSkillData.save(sp, data);

                    long nowMs = System.currentTimeMillis();
                    if (sub == PerkSubcategory.MAGIC_SUPPORT) {
                        long lastAura = SUPPORT_AURA_LAST_MS.getOrDefault(sp.getUUID(), 0L);
                        if (nowMs - lastAura >= CAST_XP_ICD_MS) {
                            SUPPORT_AURA_LAST_MS.put(sp.getUUID(), nowMs);
                            triggerSupportBuffAuras(sp, data);
                        }
                    }
                    long lastArsXp = ARS_CAST_XP_LAST_MS.getOrDefault(sp.getUUID(), 0L);
                    if (nowMs - lastArsXp >= CAST_XP_ICD_MS) {
                        ARS_CAST_XP_LAST_MS.put(sp.getUUID(), nowMs);
                        SkillCombatHandler.grantCategoryXp(sp, SkillCategory.MAGIC, 8, false);
                    }
                } catch (Throwable t) {
                    SynotaCore.LOGGER.debug("Error handling Ars SpellResolveEvent.Post: {}", t.toString());
                }
            });

            Class<? extends Event> dmgClass =
                    Class.forName("com.hollingsworth.arsnouveau.api.event.SpellDamageEvent").asSubclass(Event.class);
            Field casterField = dmgClass.getField("caster");
            Field targetField = dmgClass.getField("target");
            Field damageField = dmgClass.getField("damage");

            addDynamicListener(dmgClass, evt -> {
                try {
                    Object caster = casterField.get(evt);
                    Object targetObj = targetField.get(evt);
                    if (!(caster instanceof ServerPlayer sp) || !(targetObj instanceof LivingEntity target) || target == sp) return;
                    float dmg = damageField.getFloat(evt);
                    if (dmg <= 0.0f) return;
                    float modified = SkillCombatHandler.handleMagicDamageDealt(sp, target, dmg, true);
                    if (Math.abs(modified - dmg) > 0.01f) {
                        damageField.setFloat(evt, modified);
                    }
                } catch (Throwable t) {
                    SynotaCore.LOGGER.debug("Error handling Ars SpellDamageEvent: {}", t.toString());
                }
            });

            Class<?> capRegClass = Class.forName("com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry");
            arsGetManaCap = capRegClass.getMethod("getMana", LivingEntity.class);
            Class<?> manaCapClass = Class.forName("com.hollingsworth.arsnouveau.api.mana.IManaCap");
            arsAddMana = manaCapClass.getMethod("addMana", double.class);
            arsGetMaxMana = manaCapClass.getMethod("getMaxMana");
            arsLoaded = true;
            SynotaCore.LOGGER.info("Synota Roguelike Skills hooked Ars Nouveau events & mana bridge.");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("Could not initialize Ars Nouveau skill bridge: {}", t.toString());
        }
    }

    public static void handleHealingSpell(ServerPlayer caster, LivingEntity target, float baseHeal) {
        if (caster == null || target == null || baseHeal <= 0.0f) return;
        PlayerSkillData data = PlayerSkillData.load(caster);
        data.setLastUsedSubcategory(SkillCategory.MAGIC, PerkSubcategory.MAGIC_HEALING);
        PlayerSkillData.save(caster, data);

        // 1. Bonus healing percentage (Mending Grace + Gentle Conduit + Soothing Light + Sanctuary Light)
        float bonusPct = data.getPerkRank("magic_mending_grace") * 0.06f
                + data.getPerkRank("magic_heal_efficiency") * 0.05f
                + data.getPerkRank("magic_soothing_light") * 0.10f
                + data.getPerkRank("magic_leg_overheal_sanctuary") * 0.16f;
        float extraHeal = baseHeal * bonusPct;
        float missingBefore = Math.max(0.0f, target.getMaxHealth() - target.getHealth());
        if (extraHeal > 0.05f) {
            target.heal(extraHeal);
        }

        // 2. Soothing Light Speed I
        if (data.getPerkRank("magic_soothing_light") > 0) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 80, 0, true, false));
        }

        // 3. Purifying Light (Resistance I + Cleanse negative effects)
        int purifyRank = data.getPerkRank("magic_healing_cleanse");
        if (purifyRank > 0) {
            target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, (3 + purifyRank * 2) * 20, 0, true, false));
            target.removeEffect(MobEffects.POISON);
            target.removeEffect(MobEffects.WITHER);
            target.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        }

        // 4. Radiant Overflow (AoE teammate heal pulse)
        int pulseRank = data.getPerkRank("magic_radiant_pulse");
        if (pulseRank > 0) {
            float pulseHeal = pulseRank * 2.0f;
            for (ServerPlayer ally : caster.serverLevel().players()) {
                if (ally != target && ally.isAlive() && ally.distanceToSqr(caster) <= 49.0) {
                    ally.heal(pulseHeal);
                    caster.serverLevel().sendParticles(ParticleTypes.HEART, ally.getX(), ally.getY() + 1.4, ally.getZ(), 2, 0.25, 0.2, 0.25, 0.0);
                }
            }
        }

        // 4b. Mercy's Reach (extra heal on the lowest-HP ally within 12b)
        int mercyRank = data.getPerkRank("magic_heal_mend_ally");
        if (mercyRank > 0) {
            ServerPlayer lowest = null;
            float lowestRatio = 1.0f;
            for (ServerPlayer ally : caster.serverLevel().players()) {
                if (!ally.isAlive() || ally.distanceToSqr(caster) > 144.0) continue;
                float ratio = ally.getHealth() / Math.max(1.0f, ally.getMaxHealth());
                if (ratio < lowestRatio) {
                    lowestRatio = ratio;
                    lowest = ally;
                }
            }
            if (lowest != null) {
                lowest.heal(mercyRank * 2.0f);
                caster.serverLevel().sendParticles(ParticleTypes.HEART, lowest.getX(), lowest.getY() + 1.5, lowest.getZ(), 3, 0.25, 0.2, 0.25, 0.0);
            }
        }

        // 4c. Divine Grace (caster gains Absorption HP on heal cast, 6s ICD)
        int martyrRank = data.getPerkRank("magic_heal_martyr_ward");
        if (martyrRank > 0) {
            long nowMs = System.currentTimeMillis();
            long last = HEAL_MARTYR_LAST_MS.getOrDefault(caster.getUUID(), 0L);
            if (nowMs - last >= HEAL_MARTYR_ICD_MS) {
                HEAL_MARTYR_LAST_MS.put(caster.getUUID(), nowMs);
                float abs = Math.min(14.0f, Math.max(caster.getAbsorptionAmount(), martyrRank * 3.0f));
                caster.setAbsorptionAmount(abs);
            }
        }

        // 5. Sanctuary Light (Legendary: excess healing converts to Absorption HP + Regen I!)
        int sancRank = data.getPerkRank("magic_leg_overheal_sanctuary");
        if (sancRank > 0) {
            float totalHeal = baseHeal + extraHeal;
            float overheal = Math.max(0.0f, totalHeal - missingBefore);
            if (overheal > 0.25f) {
                float cap = 4.0f + sancRank * 2.0f;
                float nextAbs = Math.min(cap, target.getAbsorptionAmount() + Math.min(cap, overheal));
                target.setAbsorptionAmount(nextAbs);
                target.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 0, true, false));
                caster.serverLevel().sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY() + 1.1, target.getZ(), 8, 0.35, 0.4, 0.35, 0.03);
            }
        }

        // 6. Grant Magic XP ONLY when target actually needed healing (> 0.5 missing HP) with a 2.5s per-caster ICD
        if (missingBefore > 0.5f) {
            long nowMs = System.currentTimeMillis();
            long lastHealXp = HEAL_XP_LAST_MS.getOrDefault(caster.getUUID(), 0L);
            if (nowMs - lastHealXp >= CAST_XP_ICD_MS) {
                HEAL_XP_LAST_MS.put(caster.getUUID(), nowMs);
                float actualHealed = Math.min(baseHeal + extraHeal, missingBefore);
                int xp = Math.max(4, Math.min(24, Math.round(actualHealed * (target != caster ? 2.6f : 1.5f))));
                SkillCombatHandler.grantCategoryXp(caster, SkillCategory.MAGIC, xp, true);
            }
        }
    }

    public static void handleSummonSpawned(ServerPlayer caster, LivingEntity summon) {
        if (caster == null || summon == null) return;
        summon.getPersistentData().putUUID("synota_summon_owner", caster.getUUID());
        PlayerSkillData data = PlayerSkillData.load(caster);
        data.setLastUsedSubcategory(SkillCategory.MAGIC, PerkSubcategory.MAGIC_SUMMONING);
        PlayerSkillData.save(caster, data);

        int vigorRank = data.getPerkRank("magic_summon_vigor");
        if (vigorRank > 0) {
            summon.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 1200, 0, true, false));
            summon.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1200, 0, true, false));
        }
        int legionRank = data.getPerkRank("magic_leg_sovereign_legion");
        if (legionRank > 0) {
            summon.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1200, 1, true, false));
        }
        long nowMs = System.currentTimeMillis();
        long lastXp = IRONS_CAST_XP_LAST_MS.getOrDefault(caster.getUUID(), 0L);
        if (nowMs - lastXp >= CAST_XP_ICD_MS) {
            IRONS_CAST_XP_LAST_MS.put(caster.getUUID(), nowMs);
            SkillCombatHandler.grantCategoryXp(caster, SkillCategory.MAGIC, 8, true);
        }
    }

    public static void triggerSupportBuffAuras(ServerPlayer sp, PlayerSkillData data) {
        if (sp == null || data == null) return;
        ServerLevel level = sp.serverLevel();
        float durMult = 1.0f + data.getPerkRank("magic_ward_cadence") * 0.08f;

        // 1. Lingering Blessing (Speed I to nearby allies)
        int boonRank = data.getPerkRank("magic_boon_echo");
        if (boonRank > 0) {
            int ticks = Math.round((3 + boonRank * 2) * 20 * durMult);
            for (ServerPlayer ally : level.players()) {
                if (ally.isAlive() && ally.distanceToSqr(sp) <= 100.0) {
                    ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 0, true, false));
                }
            }
        }

        // 2. Aegis Chant (Absorption shield to self + allies, 8s ICD)
        int wardRank = data.getPerkRank("magic_support_ward");
        if (wardRank > 0) {
            long nowMs = System.currentTimeMillis();
            long last = SUPPORT_WARD_LAST_MS.getOrDefault(sp.getUUID(), 0L);
            if (nowMs - last >= SUPPORT_WARD_ICD_MS) {
                SUPPORT_WARD_LAST_MS.put(sp.getUUID(), nowMs);
                float abs = Math.min(12.0f, wardRank * 2.0f);
                for (ServerPlayer ally : level.players()) {
                    if (ally.isAlive() && ally.distanceToSqr(sp) <= 100.0 && ally.getAbsorptionAmount() < abs) {
                        ally.setAbsorptionAmount(abs);
                    }
                }
            }
        }

        // 3. Warhorn Resonance (Strength I & Haste I to nearby allies)
        int hornRank = data.getPerkRank("magic_support_haste_aura");
        if (hornRank > 0) {
            int ticks = Math.round((4 + hornRank * 2) * 20 * durMult);
            for (ServerPlayer ally : level.players()) {
                if (ally.isAlive() && ally.distanceToSqr(sp) <= 144.0) {
                    ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, ticks, 0, true, false));
                    ally.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, ticks, 0, true, false));
                }
            }
        }

        // 4. Archon's Chorus (Legendary: Resistance I, Speed II & Absorption to teammates within 12 blocks!)
        int chorusRank = data.getPerkRank("magic_leg_rallying_hymn");
        if (chorusRank > 0) {
            int ticks = Math.round(160 * durMult);
            float abs = Math.min(14.0f, 2.0f + chorusRank * 2.0f);
            for (ServerPlayer ally : level.players()) {
                if (ally.isAlive() && ally.distanceToSqr(sp) <= 144.0) {
                    ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, ticks, 0, true, false));
                    ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 1, true, false));
                    if (ally.getAbsorptionAmount() < abs) {
                        ally.setAbsorptionAmount(abs);
                    }
                    level.sendParticles(ParticleTypes.END_ROD, ally.getX(), ally.getY() + 1.2, ally.getZ(), 8, 0.35, 0.4, 0.35, 0.04);
                }
            }
        }

        // 5. Inspiring Aura (restore Mana to nearby allies)
        int clarityRank = data.getPerkRank("magic_support_clarity");
        if (clarityRank > 0) {
            float frac = clarityRank * 0.06f;
            for (ServerPlayer ally : level.players()) {
                if (ally != sp && ally.isAlive() && ally.distanceToSqr(sp) <= 100.0) {
                    restoreManaFraction(ally, frac);
                }
            }
        }

        // 6. Sanctified Chant (Resistance I to nearby allies)
        int bulwarkRank = data.getPerkRank("magic_support_bulwark");
        if (bulwarkRank > 0) {
            int ticks = Math.round((3 + bulwarkRank * 2) * 20 * durMult);
            for (ServerPlayer ally : level.players()) {
                if (ally.isAlive() && ally.distanceToSqr(sp) <= 100.0) {
                    ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, ticks, 0, true, false));
                }
            }
        }
    }

    private static boolean rollFreeCast(ServerPlayer player, PlayerSkillData data) {
        int conduitRank = data.getPerkRank("magic_leg_free_cast");
        int capstoneRank = data.getPerkRank("magic_leg_leyline_heart");
        double chance = 0.0;
        if (conduitRank > 0) chance += 0.10 + (conduitRank - 1) * 0.075;
        if (capstoneRank > 0) chance += capstoneRank * 0.03;
        chance = Math.min(0.25, chance);
        return chance > 0.0 && player.getRandom().nextDouble() < chance;
    }

    private static void notifyFreeCast(ServerPlayer sp) {
        sp.displayClientMessage(Component.literal("§d✦ Free Spell Cast!"), true);
        sp.serverLevel().sendParticles(ParticleTypes.ENCHANT, sp.getX(), sp.getY() + 1.2, sp.getZ(), 14, 0.45, 0.45, 0.45, 0.25);
        sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.65f, 1.45f);
    }

    public static void restoreManaFraction(ServerPlayer player, float fraction) {
        if (player == null || fraction <= 0.0f) return;

        if (ironsLoaded && ironsGetPlayerMagicData != null && ironsAddMana != null) {
            try {
                float maxMana = 100.0f;
                Optional<Holder.Reference<Attribute>> attrOpt = BuiltInRegistries.ATTRIBUTE
                        .getHolder(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "max_mana"));
                if (attrOpt.isPresent()) {
                    AttributeInstance inst = player.getAttribute(attrOpt.get());
                    if (inst != null && inst.getValue() > 0.0) {
                        maxMana = (float) inst.getValue();
                    }
                }
                Object md = ironsGetPlayerMagicData.invoke(null, player);
                if (md != null) {
                    ironsAddMana.invoke(md, maxMana * fraction);
                }
            } catch (Throwable ignored) {}
        }

        if (arsLoaded && arsGetManaCap != null && arsAddMana != null && arsGetMaxMana != null) {
            try {
                Object raw = arsGetManaCap.invoke(null, player);
                Object cap = (raw instanceof Optional<?> opt) ? opt.orElse(null) : raw;
                if (cap != null) {
                    int max = (Integer) arsGetMaxMana.invoke(cap);
                    arsAddMana.invoke(cap, max * (double) fraction);
                }
            } catch (Throwable ignored) {}
        }
    }

    /**
     * Returns the player's highest current mana ratio (0.0..1.0) across Iron's Spells and Ars Nouveau
     * for mana-threshold perks ({@code magic_overflow_focus}, {@code melee_leg_spellblade_overload}).
     */
    public static float getManaFraction(ServerPlayer player) {
        if (player == null) return 0.5f;
        float best = -1.0f;
        if (ironsLoaded && ironsGetPlayerMagicData != null) {
            try {
                float maxMana = 100.0f;
                Optional<Holder.Reference<Attribute>> attrOpt = BuiltInRegistries.ATTRIBUTE
                        .getHolder(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "max_mana"));
                if (attrOpt.isPresent()) {
                    AttributeInstance inst = player.getAttribute(attrOpt.get());
                    if (inst != null && inst.getValue() > 0.0) {
                        maxMana = (float) inst.getValue();
                    }
                }
                Object md = ironsGetPlayerMagicData.invoke(null, player);
                if (md != null) {
                    Method getMana = md.getClass().getMethod("getMana");
                    float cur = ((Number) getMana.invoke(md)).floatValue();
                    best = Math.max(best, Math.max(0.0f, Math.min(1.0f, cur / Math.max(1.0f, maxMana))));
                }
            } catch (Throwable ignored) {}
        }
        if (arsLoaded && arsGetManaCap != null && arsGetMaxMana != null) {
            try {
                Object raw = arsGetManaCap.invoke(null, player);
                Object cap = (raw instanceof Optional<?> opt) ? opt.orElse(null) : raw;
                if (cap != null) {
                    int max = (Integer) arsGetMaxMana.invoke(cap);
                    Method getCur = cap.getClass().getMethod("getCurrentMana");
                    double cur = ((Number) getCur.invoke(cap)).doubleValue();
                    best = Math.max(best, (float) Math.max(0.0, Math.min(1.0, cur / Math.max(1, max))));
                }
            } catch (Throwable ignored) {}
        }
        return best >= 0.0f ? best : 0.75f;
    }

    public static boolean isMagicItem(Player player) {
        if (player == null) return false;
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty()) return false;
        ResourceLocation rl = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String path = rl.getPath().toLowerCase(Locale.ROOT);

        // Never hijack melee or ranged weapons (e.g. Simply Swords, Scorched Guns, Malum scythes, Ars swords/bows, Cataclysm Spellbooks melee blades)
        if (WeaponClassifier.isScorchedGun(stack)
                || "simplyswords".equals(rl.getNamespace())
                || stack.getItem() instanceof SwordItem
                || stack.getItem() instanceof AxeItem
                || path.contains("sword")
                || path.contains("scythe")
                || path.contains("axe")
                || path.contains("dagger")
                || path.contains("knife")
                || path.contains("glaive")
                || path.contains("spear")
                || path.contains("halberd")
                || path.contains("hammer")
                || path.contains("katana")
                || path.contains("blade")
                || path.contains("cleaver")
                || path.contains("mace")
                || path.contains("bow")
                || path.contains("flamberge")
                || path.contains("gauntlet")
                || path.contains("glove")
                || path.contains("forge")
                || path.contains("spellstealer")
                || path.contains("spirit_sunderer")
                || path.contains("the_berserker")
                || path.contains("the_combuster")
                || path.contains("the_nightstalker")
                || path.contains("burst_sheath")
                || path.contains("soul_brazier")) {
            return false;
        }

        return path.contains("staff")
                || path.contains("wand")
                || path.contains("spellbook")
                || path.contains("spell_book")
                || path.contains("grimoire")
                || path.contains("scepter")
                || path.contains("spell_horn")
                || path.contains("music_sheet")
                || path.contains("caster")
                || path.contains("tome")
                || path.contains("codex")
                || path.contains("disc_driver")
                || path.contains("unwinding_chaos");
    }

    public static void cleanupPlayer(UUID uuid) {
        long nowMs = System.currentTimeMillis();
        SUPPORT_WARD_LAST_MS.computeIfPresent(uuid, (k, v) -> (nowMs - v >= SUPPORT_WARD_ICD_MS) ? null : v);
        SUPPORT_AURA_LAST_MS.computeIfPresent(uuid, (k, v) -> (nowMs - v >= CAST_XP_ICD_MS) ? null : v);
        IRONS_CAST_XP_LAST_MS.computeIfPresent(uuid, (k, v) -> (nowMs - v >= CAST_XP_ICD_MS) ? null : v);
        HEAL_XP_LAST_MS.computeIfPresent(uuid, (k, v) -> (nowMs - v >= CAST_XP_ICD_MS) ? null : v);
        ARS_CAST_XP_LAST_MS.computeIfPresent(uuid, (k, v) -> (nowMs - v >= CAST_XP_ICD_MS) ? null : v);
    }
}
