package com.synota.core.combat;

import com.synota.core.config.SynotaConfig;
import com.synota.core.progression.CoopBossLootHandler;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Light proximity-based multiplayer boss scaling for Synota co-op fights.
 *
 * <p>When multiple alive survival/adventure players engage a boss within the configured radius
 * (default 48 blocks), the boss scales cleanly:
 * <ul>
 *   <li><b>Max HP</b>: {@code +35%} per extra player (MULTIPLY_TOTAL, capped at 6 players -> 2.75x)</li>
 *   <li><b>Outgoing Damage</b>: {@code +8%} per extra player (light bump across melee &amp; ranged/spell hits, capped at +40%)</li>
 * </ul>
 *
 * <p>To prevent mid-fight heal/reset cheesing by running in and out of radius, each engaged boss
 * tracks a persistent NBT high-water mark ({@code synota_coop_peak_players}). Scaling only steps UP
 * during active combat (preserving exact HP percentage on mid-fight scale-ups), and only resets back
 * to solo scaling if zero eligible players remain within the disengage radius for 60 seconds while
 * the boss is at full health (&ge;99.5% HP).
 */
public final class BossCoopScalingHandler {
    private static final UUID COOP_BOSS_HP_UUID = UUID.fromString("e31a9b01-7c2d-4e5a-9b01-51a07a000010");
    private static final String NBT_COOP_PEAK_PLAYERS = "synota_coop_peak_players";
    private static final long RESET_GRACE_TICKS = 1200L; // 60 seconds at full HP with no nearby players

    private static final Set<String> NON_SCALABLE_APPENDAGES = Set.of(
            "block_factorys_bosses:kraken_tentacle"
    );

    private static final class TrackedBoss {
        final ResourceLocation dimId;
        long emptyFullHpSinceTick;

        TrackedBoss(ResourceLocation dimId) {
            this.dimId = dimId;
            this.emptyFullHpSinceTick = 0L;
        }
    }

    private final Map<UUID, TrackedBoss> trackedBosses = new ConcurrentHashMap<>();

    public static boolean isScalableBoss(Mob mob) {
        if (mob == null) return false;
        ResourceLocation typeId = ForgeRegistries.ENTITY_TYPES.getKey(mob.getType());
        if (typeId != null) {
            String fullId = typeId.toString();
            if (NON_SCALABLE_APPENDAGES.contains(fullId)) {
                return false;
            }
            if (CombatBalanceTable.BOSS_TARGET_MAX_HP.containsKey(fullId)) {
                return true;
            }
        }
        return CoopBossLootHandler.isBoss(mob);
    }

    @SubscribeEvent
    public void onBossReload(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof Mob boss) || !isScalableBoss(boss)) return;

        int savedPeak = boss.getPersistentData().getInt(NBT_COOP_PEAK_PLAYERS);
        if (savedPeak <= 1) return;

        if (!SynotaConfig.SERVER.enableCoopBossScaling.get()) {
            clearCoopScaling(boss);
            return;
        }

        if (event.getLevel() instanceof ServerLevel sl) {
            trackedBosses.putIfAbsent(boss.getUUID(), new TrackedBoss(sl.dimension().location()));
        }
    }

    /**
     * Applies light outgoing damage scaling uniformly across melee, projectile, and spell hits
     * dealt by co-op scaled bosses without double-scaling or requiring an ATTACK_DAMAGE attribute.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onBossDealDamage(LivingHurtEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0.0f) return;
        if (event.getEntity().level().isClientSide()) return;
        if (!SynotaConfig.SERVER.enableCoopBossScaling.get()) return;

        Entity attacker = event.getSource().getEntity();
        if (!(attacker instanceof Mob boss) || attacker == event.getEntity()) return;

        int peak = boss.getPersistentData().getInt(NBT_COOP_PEAK_PLAYERS);
        if (peak <= 1) return;
        if (event.getEntity() instanceof Mob victimMob && isScalableBoss(victimMob)) return;

        double dmgPerExtra = SynotaConfig.SERVER.coopBossDamagePerExtraPlayer.get();
        if (dmgPerExtra <= 0.0) return;

        int maxPlayers = SynotaConfig.SERVER.coopBossMaxScaledPlayers.get();
        int clampedExtra = Math.max(0, Math.min(maxPlayers, peak) - 1);
        if (clampedExtra > 0) {
            event.setAmount((float) (event.getAmount() * (1.0 + dmgPerExtra * clampedExtra)));
        }
    }

    /**
     * Engages co-op proximity scaling immediately when any player damages a boss.
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public void onBossDamaged(LivingHurtEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0.0f) return;
        if (event.getEntity().level().isClientSide()) return;
        if (!SynotaConfig.SERVER.enableCoopBossScaling.get()) return;
        if (!(event.getEntity() instanceof Mob boss) || !isScalableBoss(boss)) return;
        if (!(boss.level() instanceof ServerLevel level)) return;

        ServerPlayer attacker = resolvePlayerFromSource(event.getSource(), boss.getServer());
        if (attacker == null || attacker.isSpectator()) return;

        TrackedBoss tracked = trackedBosses.computeIfAbsent(
                boss.getUUID(),
                k -> new TrackedBoss(level.dimension().location())
        );
        tracked.emptyFullHpSinceTick = 0L;
        evaluateBossScaling(boss, level, tracked, level.getGameTime());
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        if (server == null || trackedBosses.isEmpty()) return;
        if (server.getTickCount() % 40 != 0) return;

        boolean enabled = SynotaConfig.SERVER.enableCoopBossScaling.get();
        Iterator<Map.Entry<UUID, TrackedBoss>> it = trackedBosses.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, TrackedBoss> entry = it.next();
            TrackedBoss tracked = entry.getValue();
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, tracked.dimId));
            if (level == null) {
                it.remove();
                continue;
            }
            Entity entity = level.getEntity(entry.getKey());
            if (!(entity instanceof Mob boss) || !boss.isAlive()) {
                it.remove();
                continue;
            }
            if (!enabled) {
                clearCoopScaling(boss);
                it.remove();
                continue;
            }

            boolean shouldUntrack = evaluateBossScaling(boss, level, tracked, level.getGameTime());
            if (shouldUntrack) {
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public void onBossDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        trackedBosses.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        trackedBosses.clear();
    }

    /**
     * Evaluates nearby alive survival players around an engaged boss and steps up its co-op
     * scaling modifier if a new high-water player count is reached. Returns {@code true} if the
     * boss has been completely abandoned at full HP and was reset back to solo scaling.
     */
    private static boolean evaluateBossScaling(Mob boss, ServerLevel level, TrackedBoss tracked, long nowTick) {
        int radius = SynotaConfig.SERVER.coopBossScalingRadius.get();
        int maxPlayers = SynotaConfig.SERVER.coopBossMaxScaledPlayers.get();
        double hpPerExtra = SynotaConfig.SERVER.coopBossHpPerExtraPlayer.get();

        double radiusSq = (double) radius * radius;
        double disengageRadius = Math.max(64.0, radius + 16.0);
        double disengageSq = disengageRadius * disengageRadius;

        List<ServerPlayer> nearbyEligible = new ArrayList<>();
        boolean anyWithinDisengage = false;

        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isSpectator() || player.isCreative()) continue;
            double distSq = player.distanceToSqr(boss);
            if (distSq <= disengageSq) {
                anyWithinDisengage = true;
                if (distSq <= radiusSq) {
                    nearbyEligible.add(player);
                }
            }
        }

        int currentPeak = Math.max(1, boss.getPersistentData().getInt(NBT_COOP_PEAK_PLAYERS));
        int effectiveCount = Math.min(maxPlayers, Math.max(1, nearbyEligible.size()));

        // High-water step-up (never scales down mid-fight to prevent exit/re-enter heal cheese)
        if (effectiveCount > currentPeak) {
            applyCoopHpScaling(boss, effectiveCount, hpPerExtra);
            boss.getPersistentData().putInt(NBT_COOP_PEAK_PLAYERS, effectiveCount);
            tracked.emptyFullHpSinceTick = 0L;

            int bonusHpPct = (int) Math.round((effectiveCount - 1) * hpPerExtra * 100.0);
            if (bonusHpPct > 0) {
                Component msg = Component.literal(
                        "§6⚔ Co-op Boss Scaling: §e" + boss.getDisplayName().getString()
                                + " §7scaled for §f" + effectiveCount + " players §7(+" + bonusHpPct + "% HP)"
                );
                for (ServerPlayer player : nearbyEligible) {
                    player.displayClientMessage(msg, true);
                }
            }
            return false;
        }

        // Only reset if the boss is abandoned (0 players in disengage radius) AND back at full HP for 60s
        boolean atFullHp = boss.getHealth() >= boss.getMaxHealth() * 0.995f;
        if (!anyWithinDisengage && atFullHp) {
            if (tracked.emptyFullHpSinceTick == 0L) {
                tracked.emptyFullHpSinceTick = nowTick;
            } else if (nowTick - tracked.emptyFullHpSinceTick >= RESET_GRACE_TICKS) {
                clearCoopScaling(boss);
                return true;
            }
        } else {
            tracked.emptyFullHpSinceTick = 0L;
        }
        return false;
    }

    private static void applyCoopHpScaling(Mob boss, int playerCount, double hpPerExtra) {
        AttributeInstance maxHp = boss.getAttribute(Attributes.MAX_HEALTH);
        if (maxHp == null) return;

        float oldMax = boss.getMaxHealth();
        float healthRatio = oldMax > 0.0f ? Math.min(1.0f, boss.getHealth() / oldMax) : 1.0f;

        if (maxHp.getModifier(COOP_BOSS_HP_UUID) != null) {
            maxHp.removeModifier(COOP_BOSS_HP_UUID);
        }

        double bonusFrac = Math.max(0.0, (playerCount - 1) * hpPerExtra);
        if (bonusFrac > 0.001) {
            maxHp.addPermanentModifier(new AttributeModifier(
                    COOP_BOSS_HP_UUID,
                    "synota_coop_boss_hp",
                    bonusFrac,
                    AttributeModifier.Operation.MULTIPLY_TOTAL
            ));
        }

        float newMax = boss.getMaxHealth();
        if (boss.isAlive() && newMax > 0.0f) {
            boss.setHealth(Math.max(1.0f, Math.min(newMax, healthRatio * newMax)));
        }
    }

    private static void clearCoopScaling(Mob boss) {
        AttributeInstance maxHp = boss.getAttribute(Attributes.MAX_HEALTH);
        if (maxHp != null && maxHp.getModifier(COOP_BOSS_HP_UUID) != null) {
            maxHp.removeModifier(COOP_BOSS_HP_UUID);
            if (boss.getHealth() > boss.getMaxHealth()) {
                boss.setHealth(boss.getMaxHealth());
            }
        }
        boss.getPersistentData().remove(NBT_COOP_PEAK_PLAYERS);
    }

    private static ServerPlayer resolvePlayerFromSource(DamageSource source, MinecraftServer server) {
        if (source == null || server == null) return null;
        Entity entity = source.getEntity();
        if (entity instanceof ServerPlayer sp) return sp;

        Entity direct = source.getDirectEntity();
        if (direct instanceof ServerPlayer sp) return sp;
        if (direct instanceof Projectile proj && proj.getOwner() instanceof ServerPlayer sp) return sp;

        if (entity != null) {
            CompoundTag pd = entity.getPersistentData();
            if (pd.hasUUID("synota_summon_owner")) {
                return server.getPlayerList().getPlayer(pd.getUUID("synota_summon_owner"));
            }
            if (entity instanceof OwnableEntity own && own.getOwnerUUID() != null) {
                return server.getPlayerList().getPlayer(own.getOwnerUUID());
            }
        }
        return null;
    }
}
