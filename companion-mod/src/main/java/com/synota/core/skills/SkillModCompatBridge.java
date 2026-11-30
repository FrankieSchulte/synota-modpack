package com.synota.core.skills;

import com.synota.core.SynotaCore;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Reflection-safe runtime bridge to Iron's Spells 'n Spellbooks and Ars Nouveau events & mana APIs.
 * Enables native "Free Spell Cast" (Zero-Cost Conduit & Astral Overcharge), "+1 Spell Level"
 * (Amplified Sigil), Runic Barrier on cast, Soul Siphon mana restore, and accurate Magic XP tracking
 * without hard compile-time dependencies.
 */
public final class SkillModCompatBridge {
    private static final Map<UUID, Long> RUNIC_BARRIER_COOLDOWN = new ConcurrentHashMap<>();

    // Iron's Spells reflection cache
    private static boolean ironsLoaded = false;
    private static Method ironsGetPlayerMagicData;
    private static Method ironsAddMana;

    // Ars Nouveau reflection cache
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

    @SuppressWarnings("unchecked")
    private static void initIronsBridge() {
        try {
            Class<? extends Event> onCastClass = (Class<? extends Event>)
                    Class.forName("io.redspace.ironsspellbooks.api.events.SpellOnCastEvent");
            Method getEntity = onCastClass.getMethod("getEntity");
            Method getManaCost = onCastClass.getMethod("getManaCost");
            Method setManaCost = onCastClass.getMethod("setManaCost", int.class);
            Method getSpellLevel = onCastClass.getMethod("getSpellLevel");
            Method setSpellLevel = onCastClass.getMethod("setSpellLevel", int.class);

            MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, onCastClass, (Consumer) evt -> {
                try {
                    Object ent = getEntity.invoke(evt);
                    if (!(ent instanceof ServerPlayer sp)) return;
                    PlayerSkillData data = PlayerSkillData.load(sp);
                    long now = sp.level().getGameTime();

                    // 1. Free-Cast check (Zero-Cost Conduit + Leyline Heart + Astral Overcharge)
                    int cost = (Integer) getManaCost.invoke(evt);
                    if (cost > 0) {
                        if (SkillActiveExecutor.isOverchargeActive(sp, now) || rollFreeCast(sp, data)) {
                            setManaCost.invoke(evt, 0);
                            notifyFreeCast(sp);
                        }
                    }

                    // 2. Amplified Sigil (+1 Spell Level proc)
                    int ampRank = data.getPerkRank("magic_spell_echo_lvl");
                    if (ampRank > 0) {
                        double chance = 0.14 + ampRank * 0.10;
                        if (sp.getRandom().nextDouble() < chance) {
                            int curLvl = (Integer) getSpellLevel.invoke(evt);
                            setSpellLevel.invoke(evt, curLvl + 1);
                            sp.displayClientMessage(Component.literal("§d✦ Amplified Sigil (+1 Spell Level)"), true);
                        }
                    }

                    // 3. Runic Barrier on cast
                    triggerRunicBarrier(sp, data, now);

                    // 4. Small cast XP (scaled mildly by original mana cost so casting utility/combat spells levels Magic)
                    int castXp = Math.max(4, Math.min(20, Math.round(cost * 0.20f)));
                    SkillCombatHandler.grantCategoryXp(sp, SkillCategory.MAGIC, castXp, false);
                } catch (Throwable t) {
                    SynotaCore.LOGGER.debug("Error handling Iron's SpellOnCastEvent: {}", t.toString());
                }
            });

            // Iron's SpellDamageEvent
            Class<? extends Event> dmgClass = (Class<? extends Event>)
                    Class.forName("io.redspace.ironsspellbooks.api.events.SpellDamageEvent");
            Method dmgGetTarget = dmgClass.getMethod("getEntity");
            Method dmgGetAmount = dmgClass.getMethod("getAmount");
            Method dmgSetAmount = dmgClass.getMethod("setAmount", float.class);
            Method dmgGetSource = dmgClass.getMethod("getSpellDamageSource");

            MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, dmgClass, (Consumer) evt -> {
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

            Class<?> magicDataClass = Class.forName("io.redspace.ironsspellbooks.api.magic.MagicData");
            ironsGetPlayerMagicData = magicDataClass.getMethod("getPlayerMagicData", LivingEntity.class);
            ironsAddMana = magicDataClass.getMethod("addMana", float.class);
            ironsLoaded = true;
            SynotaCore.LOGGER.info("Synota Roguelike Skills hooked Iron's Spells 'n Spellbooks events & mana bridge.");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("Could not initialize Iron's Spells skill bridge: {}", t.toString());
        }
    }

    @SuppressWarnings("unchecked")
    private static void initArsBridge() {
        try {
            Class<? extends Event> costClass = (Class<? extends Event>)
                    Class.forName("com.hollingsworth.arsnouveau.api.event.SpellCostCalcEvent");
            Field contextField = costClass.getField("context");
            Field costField = costClass.getField("currentCost");
            Class<?> spellContextClass = Class.forName("com.hollingsworth.arsnouveau.api.spell.SpellContext");
            Method getUnwrappedCaster = spellContextClass.getMethod("getUnwrappedCaster");

            MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, costClass, (Consumer) evt -> {
                try {
                    Object ctx = contextField.get(evt);
                    if (ctx == null) return;
                    Object caster = getUnwrappedCaster.invoke(ctx);
                    if (!(caster instanceof ServerPlayer sp)) return;

                    PlayerSkillData data = PlayerSkillData.load(sp);
                    long now = sp.level().getGameTime();
                    int cost = costField.getInt(evt);
                    if (cost > 0) {
                        if (SkillActiveExecutor.isOverchargeActive(sp, now) || rollFreeCast(sp, data)) {
                            costField.setInt(evt, 0);
                            notifyFreeCast(sp);
                        }
                        int castXp = Math.max(4, Math.min(18, Math.round(cost * 0.16f)));
                        SkillCombatHandler.grantCategoryXp(sp, SkillCategory.MAGIC, castXp, false);
                    }
                    triggerRunicBarrier(sp, data, now);
                } catch (Throwable t) {
                    SynotaCore.LOGGER.debug("Error handling Ars SpellCostCalcEvent: {}", t.toString());
                }
            });

            Class<? extends Event> dmgClass = (Class<? extends Event>)
                    Class.forName("com.hollingsworth.arsnouveau.api.event.SpellDamageEvent");
            Field casterField = dmgClass.getField("caster");
            Field targetField = dmgClass.getField("target");
            Field damageField = dmgClass.getField("damage");

            MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, dmgClass, (Consumer) evt -> {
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

    private static boolean rollFreeCast(ServerPlayer player, PlayerSkillData data) {
        int conduitRank = data.getPerkRank("magic_free_cast");
        int capstoneRank = data.getPerkRank("capstone_leyline_heart");
        double chance = 0.0;
        if (conduitRank > 0) chance += 0.10 + conduitRank * 0.12;
        if (capstoneRank > 0) chance += capstoneRank * 0.08;
        chance = Math.min(0.70, chance);
        return chance > 0.0 && player.getRandom().nextDouble() < chance;
    }

    private static void notifyFreeCast(ServerPlayer sp) {
        sp.displayClientMessage(Component.literal("§d✦ Free Spell Cast!"), true);
        sp.serverLevel().sendParticles(ParticleTypes.ENCHANT, sp.getX(), sp.getY() + 1.2, sp.getZ(), 14, 0.45, 0.45, 0.45, 0.25);
        sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.65f, 1.45f);
    }

    private static void triggerRunicBarrier(ServerPlayer sp, PlayerSkillData data, long now) {
        int rank = data.getPerkRank("magic_mana_barrier");
        if (rank <= 0) return;
        long last = RUNIC_BARRIER_COOLDOWN.getOrDefault(sp.getUUID(), 0L);
        if (now - last < 160L) return; // 8s ICD
        RUNIC_BARRIER_COOLDOWN.put(sp.getUUID(), now);
        float targetAbs = Math.max(sp.getAbsorptionAmount(), rank * 4.0f);
        sp.setAbsorptionAmount(Math.min(20.0f, targetAbs));
        sp.serverLevel().sendParticles(ParticleTypes.WITCH, sp.getX(), sp.getY() + 1.0, sp.getZ(), 10, 0.4, 0.5, 0.4, 0.04);
    }

    /**
     * Restores a fraction (e.g. 0.15 = 15%) of max mana in both Iron's Spells and Ars Nouveau if installed.
     */
    public static void restoreManaFraction(ServerPlayer player, float fraction) {
        if (player == null || fraction <= 0.0f) return;

        if (ironsLoaded && ironsGetPlayerMagicData != null && ironsAddMana != null) {
            try {
                float maxMana = 100.0f;
                Attribute attr = ForgeRegistries.ATTRIBUTES.getValue(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "max_mana"));
                if (attr != null) {
                    AttributeInstance inst = player.getAttribute(attr);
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
                Object opt = arsGetManaCap.invoke(null, player);
                if (opt instanceof LazyOptional<?> lazy) {
                    lazy.ifPresent(cap -> {
                        try {
                            int max = (Integer) arsGetMaxMana.invoke(cap);
                            arsAddMana.invoke(cap, max * (double) fraction);
                        } catch (Throwable ignored) {}
                    });
                }
            } catch (Throwable ignored) {}
        }
    }

    /**
     * Helper to check if a player holds a recognized magic item (spellbooks, staves, wands, rods) for Skill Tomes.
     */
    public static boolean isMagicItem(Player player) {
        if (player == null) return false;
        var rl = ForgeRegistries.ITEMS.getKey(player.getMainHandItem().getItem());
        if (rl == null) return false;
        String ns = rl.getNamespace();
        String path = rl.getPath();
        return ns.equals("irons_spellbooks")
                || ns.equals("ars_nouveau")
                || ns.equals("ars_elemental")
                || ns.equals("malum")
                || ns.equals("bloodmagic")
                || ns.equals("hexerei")
                || path.contains("staff")
                || path.contains("wand")
                || path.contains("spellbook")
                || path.contains("spell_book")
                || path.contains("grimoire")
                || path.contains("scepter");
    }

    public static void cleanupPlayer(UUID uuid) {
        RUNIC_BARRIER_COOLDOWN.remove(uuid);
    }
}
