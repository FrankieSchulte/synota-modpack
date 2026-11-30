package com.synota.core.skills;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Executes all 12 Mythic Activatable Abilities (3 per combat category) and ticks ongoing
 * world effects (Void Singularity vortex, Aegis Dome aura, and timed overdrive buff expirations).
 */
public final class SkillActiveExecutor {
    private static final Map<UUID, Long> BLOODLUST_UNTIL = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> HAWKEYE_UNTIL = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> OVERCHARGE_UNTIL = new ConcurrentHashMap<>();

    private static final List<ActiveSingularity> SINGULARITIES = new ArrayList<>();
    private static final List<ActiveAegisDome> AEGIS_DOMES = new ArrayList<>();

    private record ActiveSingularity(UUID ownerId, String dimensionId, Vec3 center, int remainingTicks, float implodeDamage) {}
    private record ActiveAegisDome(UUID ownerId, String dimensionId, int remainingTicks, int rank) {}

    private SkillActiveExecutor() {}

    public static boolean isBloodlustActive(ServerPlayer p, long now) {
        return BLOODLUST_UNTIL.getOrDefault(p.getUUID(), 0L) > now;
    }

    public static boolean isHawkeyeActive(ServerPlayer p, long now) {
        return HAWKEYE_UNTIL.getOrDefault(p.getUUID(), 0L) > now;
    }

    public static boolean isOverchargeActive(ServerPlayer p, long now) {
        return OVERCHARGE_UNTIL.getOrDefault(p.getUUID(), 0L) > now;
    }

    public static void cleanupPlayer(UUID uuid) {
        BLOODLUST_UNTIL.remove(uuid);
        HAWKEYE_UNTIL.remove(uuid);
        OVERCHARGE_UNTIL.remove(uuid);
    }

    public static boolean triggerSlot(ServerPlayer player, int slot) {
        if (player == null || !player.isAlive() || player.isSpectator()) return false;
        if (slot < 0 || slot >= PlayerSkillData.ACTIVE_SLOTS) return false;

        PlayerSkillData data = PlayerSkillData.load(player);
        String perkId = data.getEquippedActive(slot);
        if (perkId == null || perkId.isEmpty()) return false;

        SkillPerk perk = SkillRegistry.get(perkId);
        int rank = data.getPerkRank(perkId);
        if (perk == null || !perk.activeAbility || rank <= 0) return false;

        long now = player.level().getGameTime();
        long cdUntil = data.getCooldownUntilTick(slot);
        if (cdUntil > now) {
            float sec = (cdUntil - now) / 20.0f;
            player.displayClientMessage(Component.literal("§7" + perk.name + " recharging (" + String.format("%.1fs", sec) + ")"), true);
            return false;
        }

        // Apply Grandmaster's Tempo cooldown reduction if unlocked
        int cdSec = perk.cooldownSecondsForRank(rank);
        int tempoRank = data.getPerkRank("capstone_blade_mastery");
        if (tempoRank > 0) {
            cdSec = Math.max(5, Math.round(cdSec * (1.0f - tempoRank * 0.12f)));
        }
        int cdTicks = cdSec * 20;

        boolean fired = switch (perkId) {
            case "active_whirlwind_cleave" -> execWhirlwindCleave(player, rank);
            case "active_titan_slam" -> execTitanSlam(player, rank);
            case "active_bloodlust_frenzy" -> execBloodlustFrenzy(player, data, rank, now);
            case "active_arrow_barrage" -> execArrowBarrage(player, data, rank);
            case "active_piercing_railshot" -> execPiercingRailshot(player, rank);
            case "active_hawkeye_overdrive" -> execHawkeyeOverdrive(player, data, rank, now);
            case "active_arcane_nova" -> execArcaneNova(player, rank);
            case "active_mana_overcharge" -> execManaOvercharge(player, data, rank, now);
            case "active_gravity_singularity" -> execGravitySingularity(player, rank);
            case "active_aegis_dome" -> execAegisDome(player, rank);
            case "active_shockwave_taunt" -> execShockwaveTaunt(player, rank);
            case "active_vengeful_pulse" -> execVengefulPulse(player, rank);
            default -> false;
        };

        if (!fired) return false;

        data.setCooldownUntilTick(slot, now + cdTicks);
        data.setSyncedCooldown(slot, cdTicks, cdTicks);
        PlayerSkillData.save(player, data);
        SkillCombatHandler.syncToClient(player, data, false);
        return true;
    }

    // -------------------------------------------------------------------------
    // MELEE ACTIVES
    // -------------------------------------------------------------------------
    private static boolean execWhirlwindCleave(ServerPlayer p, int rank) {
        ServerLevel level = p.serverLevel();
        float baseAtk = (float) Math.max(5.0, p.getAttributeValue(Attributes.ATTACK_DAMAGE));
        float dmg = baseAtk * (2.0f + rank * 0.40f);
        double radius = 4.5;

        level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.3f, 0.75f);
        level.playSound(null, p.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_2, SoundSource.PLAYERS, 0.8f, 1.15f);
        for (int i = 0; i < 36; i++) {
            double ang = (Math.PI * 2.0 * i) / 36.0;
            double r = 2.0 + (i % 3) * 0.85;
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, p.getX() + Math.cos(ang) * r, p.getY() + 1.0, p.getZ() + Math.sin(ang) * r, 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.CRIT, p.getX() + Math.cos(ang) * radius * 0.85, p.getY() + 0.9, p.getZ() + Math.sin(ang) * radius * 0.85, 1, 0.05, 0.05, 0.05, 0.12);
        }

        List<LivingEntity> targets = findHostileOrMobTargets(p, p.position(), radius);
        for (LivingEntity t : targets) {
            SkillCombatHandler.dealSkillDamage(p, t, p.damageSources().playerAttack(p), dmg);
            SkillCombatHandler.applyBleed(p, t, 3.0f + rank * 2.0f, 60);
            Vec3 push = t.position().subtract(p.position()).normalize().scale(0.65);
            t.push(push.x, 0.25, push.z);
        }
        p.displayClientMessage(Component.literal("§c✦ Whirlwind Cleave! §7(" + targets.size() + " hit)"), true);
        return true;
    }

    private static boolean execTitanSlam(ServerPlayer p, int rank) {
        ServerLevel level = p.serverLevel();
        float baseAtk = (float) Math.max(6.0, p.getAttributeValue(Attributes.ATTACK_DAMAGE));
        float dmg = baseAtk * (2.2f + rank * 0.45f);
        double radius = 5.5;

        level.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.1f, 0.7f);
        level.playSound(null, p.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.7f, 0.65f);
        for (int i = 0; i < 42; i++) {
            double ang = (Math.PI * 2.0 * i) / 42.0;
            level.sendParticles(ParticleTypes.EXPLOSION, p.getX() + Math.cos(ang) * 3.0, p.getY() + 0.2, p.getZ() + Math.sin(ang) * 3.0, 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.CLOUD, p.getX() + Math.cos(ang) * 4.8, p.getY() + 0.3, p.getZ() + Math.sin(ang) * 4.8, 1, 0.1, 0.1, 0.1, 0.05);
        }

        List<LivingEntity> targets = findHostileOrMobTargets(p, p.position(), radius);
        for (LivingEntity t : targets) {
            SkillCombatHandler.dealSkillDamage(p, t, p.damageSources().playerAttack(p), dmg);
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 3));
            t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 1));
            t.push(0.0, 0.48, 0.0);
        }
        p.displayClientMessage(Component.literal("§c✦ Titan's Earthshatter! §7(" + targets.size() + " staggered)"), true);
        return true;
    }

    private static boolean execBloodlustFrenzy(ServerPlayer p, PlayerSkillData data, int rank, long now) {
        int ticks = (5 + rank * 2) * 20;
        BLOODLUST_UNTIL.put(p.getUUID(), now + ticks);
        SkillAttributeApplier.applyAll(p, data);
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 1, false, true));
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.7f, 1.35f);
        p.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE, p.getX(), p.getY() + 1.0, p.getZ(), 30, 0.6, 0.8, 0.6, 0.1);
        p.displayClientMessage(Component.literal("§c✦ Bloodlust Frenzy active for " + (ticks / 20) + "s!"), true);
        return true;
    }

    // -------------------------------------------------------------------------
    // RANGED ACTIVES
    // -------------------------------------------------------------------------
    private static boolean execArrowBarrage(ServerPlayer p, PlayerSkillData data, int rank) {
        ServerLevel level = p.serverLevel();
        int count = 5 + rank * 2;
        Vec3 look = p.getLookAngle().normalize();
        Vec3 up = new Vec3(0.0, 1.0, 0.0);
        Vec3 right = look.cross(up);
        if (right.lengthSqr() < 1e-4) right = new Vec3(1.0, 0.0, 0.0);
        else right = right.normalize();

        int pierce = 1 + SkillCombatHandler.computeBonusPierce(data);
        double baseDmg = 4.2 + rank * 1.1;

        for (int i = 0; i < count; i++) {
            float offset = (i - (count - 1) / 2.0f) * 0.095f;
            Vec3 dir = look.add(right.scale(offset)).normalize();
            Arrow arrow = new Arrow(level, p);
            arrow.setBaseDamage(baseDmg);
            arrow.setCritArrow(true);
            arrow.setPierceLevel((byte) Math.min(12, pierce));
            arrow.pickup = Arrow.Pickup.CREATIVE_ONLY;
            arrow.setPos(p.getX(), p.getEyeY() - 0.1, p.getZ());
            arrow.shoot(dir.x, dir.y, dir.z, 3.1f, 0.4f);
            arrow.getPersistentData().putBoolean("synota_skill_arrow", true);
            level.addFreshEntity(arrow);
        }

        level.playSound(null, p.blockPosition(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1.1f, 1.15f);
        level.playSound(null, p.blockPosition(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 0.9f, 1.35f);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getEyeY(), p.getZ(), 18, 0.5, 0.4, 0.5, 0.1);
        p.displayClientMessage(Component.literal("§a✦ Arrow Barrage! §7(" + count + " piercing arrows)"), true);
        return true;
    }

    private static boolean execPiercingRailshot(ServerPlayer p, int rank) {
        ServerLevel level = p.serverLevel();
        Vec3 start = p.getEyePosition();
        Vec3 look = p.getLookAngle().normalize();
        double maxDist = 36.0;

        float dmg = 14.0f + rank * 6.0f + (float) Math.max(0.0, p.getAttributeValue(Attributes.ATTACK_DAMAGE)) * 0.8f;

        List<LivingEntity> hitList = new ArrayList<>();
        AABB beamBox = p.getBoundingBox().expandTowards(look.scale(maxDist)).inflate(1.5);
        for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, beamBox, e -> isValidTarget(p, e))) {
            Vec3 toEnt = candidate.getBoundingBox().getCenter().subtract(start);
            double proj = toEnt.dot(look);
            if (proj < 0.0 || proj > maxDist) continue;
            Vec3 closest = start.add(look.scale(proj));
            if (candidate.getBoundingBox().inflate(0.75).contains(closest)) {
                hitList.add(candidate);
            }
        }

        for (double d = 1.0; d <= maxDist; d += 0.85) {
            Vec3 pt = start.add(look.scale(d));
            level.sendParticles(ParticleTypes.END_ROD, pt.x, pt.y, pt.z, 1, 0.02, 0.02, 0.02, 0.0);
            if (((int) d) % 3 == 0) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pt.x, pt.y, pt.z, 2, 0.08, 0.08, 0.08, 0.02);
            }
        }

        for (LivingEntity t : hitList) {
            SkillCombatHandler.dealSkillDamage(p, t, p.damageSources().arrow(new Arrow(level, p), p), dmg);
            level.sendParticles(ParticleTypes.CRIT, t.getX(), t.getY() + t.getBbHeight() * 0.5, t.getZ(), 12, 0.3, 0.3, 0.3, 0.15);
        }

        level.playSound(null, p.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.7f, 1.6f);
        p.displayClientMessage(Component.literal("§a✦ Starlight Railshot! §7(" + hitList.size() + " pierced)"), true);
        return true;
    }

    private static boolean execHawkeyeOverdrive(ServerPlayer p, PlayerSkillData data, int rank, long now) {
        int ticks = (5 + rank * 2) * 20;
        HAWKEYE_UNTIL.put(p.getUUID(), now + ticks);
        SkillAttributeApplier.applyAll(p, data);
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 1, false, true));
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.0f, 1.6f);
        p.serverLevel().sendParticles(ParticleTypes.GLOW, p.getX(), p.getY() + 1.0, p.getZ(), 24, 0.5, 0.8, 0.5, 0.08);
        p.displayClientMessage(Component.literal("§a✦ Hawkeye Overdrive active for " + (ticks / 20) + "s!"), true);
        return true;
    }

    // -------------------------------------------------------------------------
    // MAGIC ACTIVES
    // -------------------------------------------------------------------------
    private static boolean execArcaneNova(ServerPlayer p, int rank) {
        ServerLevel level = p.serverLevel();
        float dmg = 12.0f + rank * 6.0f + ProgressionTierBonus(p);
        double radius = 6.0;

        level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.3f, 0.75f);
        level.playSound(null, p.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 1.0f, 0.85f);
        for (int i = 0; i < 48; i++) {
            double ang = (Math.PI * 2.0 * i) / 48.0;
            double r = 1.5 + (i % 4) * 1.35;
            level.sendParticles(ParticleTypes.DRAGON_BREATH, p.getX() + Math.cos(ang) * r, p.getY() + 0.9, p.getZ() + Math.sin(ang) * r, 1, 0.05, 0.05, 0.05, 0.04);
            level.sendParticles(ParticleTypes.WITCH, p.getX() + Math.cos(ang) * radius * 0.9, p.getY() + 1.1, p.getZ() + Math.sin(ang) * radius * 0.9, 1, 0.05, 0.05, 0.05, 0.05);
        }

        List<LivingEntity> targets = findHostileOrMobTargets(p, p.position(), radius);
        for (LivingEntity t : targets) {
            SkillCombatHandler.dealSkillDamage(p, t, p.damageSources().indirectMagic(p, p), dmg);
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 2));
            Vec3 push = t.position().subtract(p.position()).normalize().scale(0.85);
            t.push(push.x, 0.30, push.z);
        }
        p.displayClientMessage(Component.literal("§d✦ Arcane Supernova! §7(" + targets.size() + " blasted)"), true);
        return true;
    }

    private static boolean execManaOvercharge(ServerPlayer p, PlayerSkillData data, int rank, long now) {
        int ticks = (5 + rank * 2) * 20;
        OVERCHARGE_UNTIL.put(p.getUUID(), now + ticks);
        SkillAttributeApplier.applyAll(p, data);
        SkillModCompatBridge.restoreManaFraction(p, 0.50f);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.85f, 1.45f);
        p.serverLevel().sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + 1.2, p.getZ(), 40, 0.7, 0.9, 0.7, 0.45);
        p.displayClientMessage(Component.literal("§d✦ Astral Overcharge! 100% Free Casts for " + (ticks / 20) + "s!"), true);
        return true;
    }

    private static boolean execGravitySingularity(ServerPlayer p, int rank) {
        ServerLevel level = p.serverLevel();
        Vec3 center = p.getEyePosition().add(p.getLookAngle().normalize().scale(7.5));
        float dmg = 14.0f + rank * 6.0f + ProgressionTierBonus(p);
        SINGULARITIES.add(new ActiveSingularity(
                p.getUUID(),
                level.dimension().location().toString(),
                center,
                50, // 2.5 seconds
                dmg
        ));
        level.playSound(null, center.x, center.y, center.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.1f, 0.55f);
        p.displayClientMessage(Component.literal("§d✦ Void Singularity summoned!"), true);
        return true;
    }

    // -------------------------------------------------------------------------
    // ARMOR ACTIVES
    // -------------------------------------------------------------------------
    private static boolean execAegisDome(ServerPlayer p, int rank) {
        int ticks = (5 + rank) * 20;
        AEGIS_DOMES.add(new ActiveAegisDome(p.getUUID(), p.serverLevel().dimension().location().toString(), ticks, rank));
        applyAegisPulse(p, rank);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1.1f, 1.2f);
        p.displayClientMessage(Component.literal("§b✦ Aegis Dome deployed for " + (ticks / 20) + "s!"), true);
        return true;
    }

    private static boolean execShockwaveTaunt(ServerPlayer p, int rank) {
        ServerLevel level = p.serverLevel();
        double radius = 8.0;
        float abs = Math.min(20.0f, Math.max(p.getAbsorptionAmount(), 6.0f + rank * 2.0f));
        p.setAbsorptionAmount(abs);

        level.playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.3f, 0.7f);
        level.playSound(null, p.blockPosition(), SoundEvents.IRON_GOLEM_REPAIR, SoundSource.PLAYERS, 0.9f, 0.85f);
        for (int i = 0; i < 36; i++) {
            double ang = (Math.PI * 2.0 * i) / 36.0;
            level.sendParticles(ParticleTypes.WAX_ON, p.getX() + Math.cos(ang) * 4.5, p.getY() + 0.8, p.getZ() + Math.sin(ang) * 4.5, 1, 0.1, 0.2, 0.1, 0.05);
        }

        List<LivingEntity> targets = findHostileOrMobTargets(p, p.position(), radius);
        for (LivingEntity t : targets) {
            t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
            t.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
            if (t instanceof Mob mob) {
                mob.setTarget(p);
            }
        }
        p.displayClientMessage(Component.literal("§b✦ Bastion Shockwave! §7(" + targets.size() + " taunted)"), true);
        return true;
    }

    private static boolean execVengefulPulse(ServerPlayer p, int rank) {
        ServerLevel level = p.serverLevel();
        float stored = SkillCombatHandler.consumeRecentDamageTaken(p);
        float armorVal = (float) p.getAttributeValue(Attributes.ARMOR);
        float dmg = Math.min(80.0f, 8.0f + armorVal * 0.55f + stored * 0.55f + rank * 3.0f);
        float heal = p.getMaxHealth() * (0.15f + rank * 0.05f);
        p.heal(heal);

        level.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.95f, 0.95f);
        for (int i = 0; i < 36; i++) {
            double ang = (Math.PI * 2.0 * i) / 36.0;
            level.sendParticles(ParticleTypes.FLAME, p.getX() + Math.cos(ang) * 3.5, p.getY() + 1.0, p.getZ() + Math.sin(ang) * 3.5, 1, 0.08, 0.08, 0.08, 0.08);
        }

        List<LivingEntity> targets = findHostileOrMobTargets(p, p.position(), 6.0);
        for (LivingEntity t : targets) {
            SkillCombatHandler.dealSkillDamage(p, t, p.damageSources().thorns(p), dmg);
            Vec3 push = t.position().subtract(p.position()).normalize().scale(0.6);
            t.push(push.x, 0.25, push.z);
        }
        p.displayClientMessage(Component.literal("§b✦ Vengeful Nova! §7(" + String.format("%.1f", dmg) + " dmg · +" + String.format("%.1f", heal / 2.0f) + " hearts)"), true);
        return true;
    }

    // -------------------------------------------------------------------------
    // SERVER TICK FOR ONGOING ACTIVES & EXPIRING OVERDRIVES
    // -------------------------------------------------------------------------
    public static void tickServer(MinecraftServer server) {
        if (server == null) return;

        // 1. Expire temporary attribute overdrives cleanly
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            long now = sp.level().getGameTime();
            boolean changed = false;
            Long b = BLOODLUST_UNTIL.get(sp.getUUID());
            if (b != null && b <= now) { BLOODLUST_UNTIL.remove(sp.getUUID()); changed = true; }
            Long h = HAWKEYE_UNTIL.get(sp.getUUID());
            if (h != null && h <= now) { HAWKEYE_UNTIL.remove(sp.getUUID()); changed = true; }
            Long o = OVERCHARGE_UNTIL.get(sp.getUUID());
            if (o != null && o <= now) { OVERCHARGE_UNTIL.remove(sp.getUUID()); changed = true; }
            if (changed) {
                SkillAttributeApplier.applyAll(sp, PlayerSkillData.load(sp));
            }
        }

        // 2. Tick Void Singularities
        Iterator<ActiveSingularity> sit = SINGULARITIES.iterator();
        List<ActiveSingularity> nextSings = new ArrayList<>();
        while (sit.hasNext()) {
            ActiveSingularity s = sit.next();
            sit.remove();
            ServerPlayer owner = server.getPlayerList().getPlayer(s.ownerId());
            if (owner == null || !owner.serverLevel().dimension().location().toString().equals(s.dimensionId())) continue;
            ServerLevel level = owner.serverLevel();
            Vec3 c = s.center();

            if (s.remainingTicks() % 2 == 0) {
                level.sendParticles(ParticleTypes.PORTAL, c.x, c.y, c.z, 12, 1.4, 1.4, 1.4, 0.4);
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y, c.z, 6, 0.35, 0.35, 0.35, 0.08);
            }
            for (LivingEntity mob : findHostileOrMobTargets(owner, c, 7.5)) {
                Vec3 pull = c.subtract(mob.position()).normalize().scale(0.18);
                mob.setDeltaMovement(mob.getDeltaMovement().scale(0.75).add(pull));
                mob.hurtMarked = true;
            }
            if (s.remainingTicks() <= 1) {
                level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.0f, 1.35f);
                level.sendParticles(ParticleTypes.DRAGON_BREATH, c.x, c.y, c.z, 36, 1.8, 1.8, 1.8, 0.12);
                for (LivingEntity mob : findHostileOrMobTargets(owner, c, 6.0)) {
                    SkillCombatHandler.dealSkillDamage(owner, mob, owner.damageSources().indirectMagic(owner, owner), s.implodeDamage());
                }
            } else {
                nextSings.add(new ActiveSingularity(s.ownerId(), s.dimensionId(), c, s.remainingTicks() - 1, s.implodeDamage()));
            }
        }
        SINGULARITIES.addAll(nextSings);

        // 3. Tick Aegis Domes (co-op party sanctuary!)
        Iterator<ActiveAegisDome> dit = AEGIS_DOMES.iterator();
        List<ActiveAegisDome> nextDomes = new ArrayList<>();
        while (dit.hasNext()) {
            ActiveAegisDome d = dit.next();
            dit.remove();
            ServerPlayer owner = server.getPlayerList().getPlayer(d.ownerId());
            if (owner == null || !owner.isAlive() || !owner.serverLevel().dimension().location().toString().equals(d.dimensionId())) continue;
            if (d.remainingTicks() % 10 == 0) {
                applyAegisPulse(owner, d.rank());
            }
            if (d.remainingTicks() > 1) {
                nextDomes.add(new ActiveAegisDome(d.ownerId(), d.dimensionId(), d.remainingTicks() - 1, d.rank()));
            }
        }
        AEGIS_DOMES.addAll(nextDomes);
    }

    private static void applyAegisPulse(ServerPlayer owner, int rank) {
        ServerLevel level = owner.serverLevel();
        double r = 7.0;
        for (int i = 0; i < 24; i++) {
            double ang = (Math.PI * 2.0 * i) / 24.0;
            level.sendParticles(ParticleTypes.END_ROD, owner.getX() + Math.cos(ang) * r, owner.getY() + 0.35, owner.getZ() + Math.sin(ang) * r, 1, 0, 0.05, 0, 0.01);
        }
        float absGoal = Math.min(16.0f, 4.0f + rank * 2.0f);
        for (ServerPlayer ally : level.players()) {
            if (ally.distanceToSqr(owner) <= r * r) {
                ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 35, 1, true, false));
                if (ally.getAbsorptionAmount() < absGoal) {
                    ally.setAbsorptionAmount(absGoal);
                }
            }
        }
    }

    private static float ProgressionTierBonus(ServerPlayer p) {
        return com.synota.core.progression.ProgressionSyncHandler.getPartyTier(p) * 3.0f;
    }

    private static List<LivingEntity> findHostileOrMobTargets(ServerPlayer owner, Vec3 center, double radius) {
        AABB box = new AABB(center, center).inflate(radius);
        return owner.serverLevel().getEntitiesOfClass(
                LivingEntity.class,
                box,
                e -> isValidTarget(owner, e) && e.position().distanceToSqr(center) <= radius * radius
        );
    }

    private static boolean isValidTarget(ServerPlayer owner, LivingEntity e) {
        if (e == null || e == owner || !e.isAlive() || e.isInvulnerable()) return false;
        if (e instanceof ServerPlayer) return false;
        if (e instanceof net.minecraft.world.entity.TamableAnimal ta && ta.isTame()) return false;
        return true;
    }
}
