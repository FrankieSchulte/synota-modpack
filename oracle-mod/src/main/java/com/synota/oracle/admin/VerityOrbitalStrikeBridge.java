package com.synota.oracle.admin;

import com.synota.oracle.SynotaOracle;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

/**
 * Optional zero-dependency reflection bridge into {@code Orbital Railgun: Renewed}
 * ({@code io.github.mishkis.orbital_railgun}) so Admin Verity can call down a genuine orbital
 * sky-beam strike at any coordinate (complete with the orbital charge sound, raymarched beam,
 * gravity vortex, and client shader sync for players within 500 blocks).
 *
 * <p>Falls back cleanly to a clustered lightning + high-power blast strike if {@code orbital_railgun}
 * is not installed.
 */
public final class VerityOrbitalStrikeBridge {
    private static final String MOD_ID = "orbital_railgun";
    private static final double SYNC_BOX_SIZE = 500.0;

    private static volatile boolean reflectionInitialized = false;
    private static volatile boolean reflectionAvailable = false;

    private static Field activeStrikesField;
    private static Constructor<?> strikeCtor;
    private static Constructor<?> clientSyncPayloadCtor;
    private static Field railgunShootSoundField;

    private VerityOrbitalStrikeBridge() {}

    public record StrikeResult(
            boolean success,
            boolean usedOrbitalRailgunMod,
            BlockPos pos,
            int notifiedPlayers,
            String detail
    ) {}

    public static boolean isOrbitalRailgunLoaded() {
        try {
            return ModList.get() != null && ModList.get().isLoaded(MOD_ID);
        } catch (Throwable ignored) {
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    public static StrikeResult triggerStrike(ServerLevel level, BlockPos pos) {
        if (level == null || pos == null) {
            return new StrikeResult(false, false, BlockPos.ZERO, 0, "Invalid target level or position.");
        }

        // Ensure target chunk is loaded so strike explosion & entity scan resolve cleanly
        level.getChunkAt(pos);

        if (isOrbitalRailgunLoaded()) {
            initReflectionOnce();
            if (reflectionAvailable) {
                try {
                    Object soundHolderObj = railgunShootSoundField.get(null);
                    if (soundHolderObj instanceof DeferredHolder<?, ?> holder) {
                        Object soundObj = holder.get();
                        if (soundObj instanceof SoundEvent shootSound) {
                            level.playSound(null, pos, shootSound, SoundSource.PLAYERS, 1.0f, 1.0f);
                        }
                    }

                    AABB box = AABB.ofSize(pos.getCenter(), SYNC_BOX_SIZE, SYNC_BOX_SIZE, SYNC_BOX_SIZE);
                    List<Entity> affected = new ArrayList<>(level.getEntities((Entity) null, box));

                    Object strikeObj = strikeCtor.newInstance(
                            pos,
                            affected,
                            level.getServer().getTickCount(),
                            level.dimension()
                    );
                    Queue<Object> queue = (Queue<Object>) activeStrikesField.get(null);
                    queue.add(strikeObj);

                    CustomPacketPayload syncPayload = (CustomPacketPayload) clientSyncPayloadCtor.newInstance(pos);
                    int notified = 0;
                    for (Entity entity : affected) {
                        if (entity instanceof ServerPlayer sp && !sp.hasDisconnected()) {
                            PacketDistributor.sendToPlayer(sp, syncPayload);
                            notified++;
                        }
                    }

                    return new StrikeResult(
                            true,
                            true,
                            pos,
                            notified,
                            "Orbital Railgun strike locked on (" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")"
                    );
                } catch (Throwable t) {
                    SynotaOracle.LOGGER.warn("[Verity Admin] Orbital Railgun reflection strike failed, using vanilla fallback: {}", t.toString());
                }
            }
        }

        // Graceful fallback when Orbital Railgun mod is absent
        return triggerVanillaFallbackStrike(level, pos);
    }

    private static StrikeResult triggerVanillaFallbackStrike(ServerLevel level, BlockPos pos) {
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.5;
        double cz = pos.getZ() + 0.5;

        int[][] offsets = {{0, 0}, {3, 0}, {-3, 0}, {0, 3}, {0, -3}};
        for (int[] off : offsets) {
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
            if (bolt != null) {
                bolt.moveTo(cx + off[0], cy, cz + off[1]);
                level.addFreshEntity(bolt);
            }
        }
        level.playSound(null, pos, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 2.0f, 0.7f);
        level.explode(null, cx, cy, cz, 8.0f, true, Level.ExplosionInteraction.TNT);

        return new StrikeResult(
                true,
                false,
                pos,
                0,
                "Orbital bombardment strike at (" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ") [vanilla fallback]"
        );
    }

    private static synchronized void initReflectionOnce() {
        if (reflectionInitialized) {
            return;
        }
        reflectionInitialized = true;
        try {
            Class<?> managerCls = Class.forName("io.github.mishkis.orbital_railgun.util.OrbitalRailgunStrikeManager");
            Class<?> strikeCls = Class.forName("io.github.mishkis.orbital_railgun.util.OrbitalRailgunStrikeManager$Strike");
            Class<?> syncPayloadCls = Class.forName("io.github.mishkis.orbital_railgun.network.ClientSyncPayload");
            Class<?> soundsCls = Class.forName("io.github.mishkis.orbital_railgun.sound.OrbitalRailgunSounds");

            activeStrikesField = managerCls.getField("activeStrikes");
            strikeCtor = strikeCls.getConstructor(BlockPos.class, List.class, int.class, ResourceKey.class);
            clientSyncPayloadCtor = syncPayloadCls.getConstructor(BlockPos.class);
            railgunShootSoundField = soundsCls.getField("RAILGUN_SHOOT");

            reflectionAvailable = true;
            SynotaOracle.LOGGER.info("[Verity Admin] Orbital Railgun strike bridge initialized.");
        } catch (Throwable t) {
            reflectionAvailable = false;
            SynotaOracle.LOGGER.warn("[Verity Admin] Could not bind Orbital Railgun internals (will use vanilla strike fallback): {}", t.toString());
        }
    }
}
