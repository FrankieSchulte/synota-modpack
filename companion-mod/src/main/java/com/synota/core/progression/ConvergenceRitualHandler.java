package com.synota.core.progression;

import com.synota.core.network.ShowBannerPacket;
import com.synota.core.network.SynotaNetwork;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Powers the Tier V Magitech Convergence in-world ritual spectacle:
 * Twin counter-rotating Tech (gold/spark) and Magic (violet/soulfire) particle helixes rise for 3s,
 * culminating in a harmless visual lightning bolt, prismatic burst ring, harmonic chord, and
 * server-wide Tier V Convergence Banner. Triggered via /synota convergence <player> [Title | Subtitle].
 */
public final class ConvergenceRitualHandler {
    private static final int CLIMAX_TICK = 60;
    private static final int TOTAL_TICKS = 100;

    private static final List<ActiveRitual> ACTIVE_RITUALS = new CopyOnWriteArrayList<>();

    private static final class ActiveRitual {
        final ServerLevel level;
        final double x;
        final double y;
        final double z;
        final String title;
        final String subtitle;
        final boolean broadcastToAll;
        final ServerPlayer initiator;
        int tick = 0;

        ActiveRitual(ServerLevel level, double x, double y, double z, String title, String subtitle, boolean broadcastToAll, ServerPlayer initiator) {
            this.level = level;
            this.x = x;
            this.y = y;
            this.z = z;
            this.title = title;
            this.subtitle = subtitle;
            this.broadcastToAll = broadcastToAll;
            this.initiator = initiator;
        }
    }

    public static void startRitual(ServerPlayer initiator, String title, String subtitle, boolean broadcastToAll) {
        ServerLevel level = initiator.serverLevel();
        ACTIVE_RITUALS.add(new ActiveRitual(
                level,
                initiator.getX(),
                initiator.getY() + 0.4,
                initiator.getZ(),
                title,
                subtitle,
                broadcastToAll,
                initiator
        ));
        level.playSound(null, initiator.getX(), initiator.getY(), initiator.getZ(),
                SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.85f, 0.75f);
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (ACTIVE_RITUALS.isEmpty()) return;

        MinecraftServer server = event.getServer();
        Iterator<ActiveRitual> it = ACTIVE_RITUALS.iterator();
        while (it.hasNext()) {
            ActiveRitual r = it.next();
            r.tick++;

            if (r.tick < CLIMAX_TICK) {
                spawnChargingHelix(r);
                if (r.tick % 12 == 0) {
                    float pitch = 0.75f + (r.tick / (float) CLIMAX_TICK) * 0.90f;
                    r.level.playSound(null, r.x, r.y, r.z,
                            SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.70f, pitch);
                }
            } else if (r.tick == CLIMAX_TICK) {
                triggerClimax(server, r);
            } else if (r.tick <= TOTAL_TICKS) {
                spawnAfterglow(r);
            } else {
                ACTIVE_RITUALS.remove(r);
            }
        }
    }

    private static void spawnChargingHelix(ActiveRitual r) {
        float progress = r.tick / (float) CLIMAX_TICK;
        double radius = 3.4 * (1.0 - 0.72 * progress);
        double height = progress * 4.2;
        double angle = r.tick * 0.34;

        // Tech arm (golden sparks + radiant rods)
        double tx = r.x + Math.cos(angle) * radius;
        double tz = r.z + Math.sin(angle) * radius;
        r.level.sendParticles(ParticleTypes.END_ROD, tx, r.y + height, tz, 2, 0.04, 0.04, 0.04, 0.01);
        r.level.sendParticles(ParticleTypes.ELECTRIC_SPARK, tx, r.y + height, tz, 2, 0.08, 0.08, 0.08, 0.02);

        // Magic arm (opposite spiral: soulfire cyan + arcane portal runes)
        double mx = r.x + Math.cos(angle + Math.PI) * radius;
        double mz = r.z + Math.sin(angle + Math.PI) * radius;
        r.level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, mx, r.y + height, mz, 2, 0.04, 0.04, 0.04, 0.01);
        r.level.sendParticles(ParticleTypes.PORTAL, mx, r.y + height + 0.2, mz, 4, 0.12, 0.12, 0.12, 0.04);

        // Ground convergence circle
        if (r.tick % 2 == 0) {
            double ringAngle = r.tick * 0.55;
            r.level.sendParticles(ParticleTypes.ENCHANT,
                    r.x + Math.cos(ringAngle) * 2.2,
                    r.y + 0.15,
                    r.z + Math.sin(ringAngle) * 2.2,
                    2, 0.05, 0.05, 0.05, 0.02);
        }
    }

    private static void triggerClimax(MinecraftServer server, ActiveRitual r) {
        // Harmless visual-only lightning bolt at ritual nexus
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(r.level);
        if (bolt != null) {
            bolt.moveTo(r.x, r.y, r.z);
            bolt.setVisualOnly(true);
            r.level.addFreshEntity(bolt);
        }

        // Radial prismatic burst ring
        for (int i = 0; i < 24; i++) {
            double a = (Math.PI * 2.0 * i) / 24.0;
            double vx = Math.cos(a) * 0.35;
            double vz = Math.sin(a) * 0.35;
            r.level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, r.x, r.y + 1.4, r.z, 0, vx, 0.18, vz, 0.8);
            r.level.sendParticles(ParticleTypes.END_ROD, r.x, r.y + 1.8, r.z, 0, vx * 1.2, 0.24, vz * 1.2, 0.7);
        }
        r.level.sendParticles(ParticleTypes.FIREWORK, r.x, r.y + 2.4, r.z, 40, 0.6, 0.8, 0.6, 0.18);

        r.level.playSound(null, r.x, r.y, r.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0f, 1.15f);

        ShowBannerPacket pkt = new ShowBannerPacket(ShowBannerPacket.Style.MILESTONE, 5, r.title, r.subtitle);
        if (r.broadcastToAll && server != null) {
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                SynotaNetwork.sendToPlayer(sp, pkt);
            }
        } else if (r.initiator != null && r.initiator.isAlive()) {
            SynotaNetwork.sendToPlayer(r.initiator, pkt);
        }
    }

    private static void spawnAfterglow(ActiveRitual r) {
        if (r.tick % 2 != 0) return;
        double a = r.tick * 0.7;
        double rad = 1.4 + (r.tick % 5) * 0.35;
        r.level.sendParticles(ParticleTypes.END_ROD,
                r.x + Math.cos(a) * rad,
                r.y + 2.8,
                r.z + Math.sin(a) * rad,
                2, 0.3, 0.4, 0.3, 0.01);
        r.level.sendParticles(ParticleTypes.ENCHANT,
                r.x - Math.cos(a) * rad,
                r.y + 1.5,
                r.z - Math.sin(a) * rad,
                3, 0.4, 0.5, 0.4, 0.02);
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        ACTIVE_RITUALS.clear();
    }
}
