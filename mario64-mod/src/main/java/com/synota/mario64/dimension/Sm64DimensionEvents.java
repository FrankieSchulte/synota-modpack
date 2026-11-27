package com.synota.mario64.dimension;

import com.synota.mario64.Mario64Mod;
import com.synota.mario64.config.Mario64Config;
import com.synota.mario64.entity.BobOmbEntity;
import com.synota.mario64.entity.ChainChompEntity;
import com.synota.mario64.entity.GoombaEntity;
import com.synota.mario64.entity.KingBobOmbEntity;
import com.synota.mario64.movement.Sm64MovementPhysics;
import com.synota.mario64.network.Sm64TransitionPacket;
import com.synota.mario64.registry.ModBlocks;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Core server gameplay events for mario64_dimension:mushroom_kingdom:
 * - Castle front doorway <-> Grand Lobby seamless transition
 * - Sun Carpet gaze-up secret Star (#5)
 * - Lakitu Void Rescue (Y < 10 -> safe return to area warp pad, zero lost gear!)
 * - Rolling boulder hazards along Bob-omb Mountain's upper spiral slope
 * - No fall damage + grief protection + zero vanilla natural mob spawns
 */
@Mod.EventBusSubscriber(modid = Mario64Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Sm64DimensionEvents {
    private static final Map<UUID, Integer> SUN_GAZE_TICKS = new HashMap<>();
    private static final Map<UUID, Sm64Dimension.Zone> LAST_ZONE = new HashMap<>();

    // Rolling boulder hazard waypoints descending the upper Bob-omb Mountain spiral!
    private static final Vec3[] BOULDER_PATH = new Vec3[]{
            new Vec3(-2.0, 94.5, 612.0),
            new Vec3(-10.5, 89.5, 614.5),
            new Vec3(-14.5, 85.0, 624.0),
            new Vec3(-8.5, 81.0, 635.5),
            new Vec3(6.5, 78.0, 637.0),
            new Vec3(17.0, 74.5, 626.0)
    };
    private static int boulderTick = 0;

    private Sm64DimensionEvents() {}

    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel sl && Sm64Dimension.isMushroomKingdom(sl)) {
            Sm64StructurePlacer.ensurePlaced(sl);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && sp.level() instanceof ServerLevel sl) {
            if (Sm64Dimension.isMushroomKingdom(sl)) {
                Sm64StructurePlacer.ensurePlaced(sl);
                Sm64Warper.syncHudToPlayer(sp, sl);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && sp.level() instanceof ServerLevel sl) {
            if (Sm64Dimension.isMushroomKingdom(sl)) {
                Sm64StructurePlacer.ensurePlaced(sl);
                Sm64Warper.syncHudToPlayer(sp, sl);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        CompoundTag oldData = event.getOriginal().getPersistentData();
        if (oldData.contains(Sm64Warper.RETURN_TAG_KEY)) {
            event.getEntity().getPersistentData().put(
                    Sm64Warper.RETURN_TAG_KEY,
                    oldData.getCompound(Sm64Warper.RETURN_TAG_KEY).copy()
            );
        }
    }

    @SubscribeEvent
    public static void onLivingFall(LivingFallEvent event) {
        if (event.getEntity() instanceof Player player && Sm64MovementPhysics.isSm64MovementActive(player)) {
            // Authentic SM64 fun: ZERO fall damage inside Mushroom Kingdom!
            event.setDamageMultiplier(0.0f);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level) || !Sm64Dimension.isMushroomKingdom(level)) {
            return;
        }

        // 1. Lakitu Void Rescue! Falling below Y = 10 safely fishes you back to the current area's warp pad!
        if (player.getY() < 10.0) {
            Sm64Dimension.Zone zone = Sm64Dimension.detectZone(player.getZ());
            player.stopRiding();
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
            player.teleportTo(level, zone.spawnPos.x, zone.spawnPos.y + 0.5, zone.spawnPos.z, zone.spawnYaw, 0.0f);
            player.hurtMarked = true;
            level.playSound(null, player.blockPosition(), ModSounds.LAKITU_RESCUE.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
            level.sendParticles(ParticleTypes.CLOUD, zone.spawnPos.x, zone.spawnPos.y + 0.5, zone.spawnPos.z, 18, 0.5, 0.3, 0.5, 0.05);
            player.displayClientMessage(
                    Component.literal("☁ Lakitu fished you out of the void! Zero lost gear — try a Triple Jump next time!")
                            .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    true
            );
            return;
        }

        // 2. Seamless Castle Front Doorway <-> Grand Lobby walk-through warps!
        double px = player.getX();
        double py = player.getY();
        double pz = player.getZ();

        // Courtyard Front Castle Doorway -> Grand Lobby
        if (px >= -2.8 && px <= 2.8 && py >= 65.0 && py <= 72.0 && pz >= -1.8 && pz <= 3.0) {
            if (Sm64Warper.canWarpNow(player)) {
                Sm64Warper.warpToZone(player, Sm64Dimension.Zone.LOBBY, Sm64TransitionPacket.DOOR_FADE);
                return;
            }
        }
        // Grand Lobby Exit Doorway -> Courtyard Front Steps
        if (px >= -2.8 && px <= 2.8 && py >= 64.0 && py <= 71.0 && pz >= 215.5 && pz <= 218.7) {
            if (Sm64Warper.canWarpNow(player)) {
                Sm64Warper.warpToCourtyardFrontSteps(player);
                return;
            }
        }

        // 3. Iconic Castle Sun Carpet Secret Star (#5)!
        // Stand on the glowing Sun Carpet in Grand Lobby and look straight up into the ceiling light!
        BlockPos under = player.blockPosition().below();
        boolean onSunCarpet = level.getBlockState(under).getBlock() == ModBlocks.SUN_CARPET.get()
                || level.getBlockState(player.blockPosition()).getBlock() == ModBlocks.SUN_CARPET.get();
        if (onSunCarpet && player.getXRot() <= -64.0f) {
            int ticks = SUN_GAZE_TICKS.getOrDefault(player.getUUID(), 0) + 1;
            SUN_GAZE_TICKS.put(player.getUUID(), ticks);
            if (ticks % 4 == 0) {
                level.sendParticles(ParticleTypes.END_ROD, px, py + 2.2, pz, 4, 0.4, 0.6, 0.4, 0.05);
            }
            if (ticks == 10) {
                level.playSound(null, player.blockPosition(), ModSounds.STAR_DOOR_CHIME.get(), SoundSource.PLAYERS, 0.7f, 1.35f);
                player.displayClientMessage(
                        Component.literal("☀ A warm beam of sunlight shines down from the tower ceiling...")
                                .withStyle(ChatFormatting.YELLOW),
                        true
                );
            }
            if (ticks >= 28) {
                SUN_GAZE_TICKS.put(player.getUUID(), 0);
                Sm64SavedData data = Sm64SavedData.get(level);
                if (!data.isSunCarpetStarSpawned()) {
                    data.setSunCarpetStarSpawned(true);
                    Sm64StructurePlacer.spawnPowerStar(level, Sm64Stars.CASTLE_SUN_CARPET, Sm64Dimension.SUN_CARPET_STAR_POS);
                    level.playSound(null, player.blockPosition(), ModSounds.STAR_SPAWN.get(), SoundSource.MASTER, 1.2f, 1.0f);
                    level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, 0.5, 67.5, 240.5, 45, 0.7, 0.9, 0.7, 0.22);
                    player.sendSystemMessage(
                            Component.literal("★ Secret Discovered! A Power Star descended onto Peach's Castle Sun Carpet!")
                                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    );
                }
            }
        } else {
            SUN_GAZE_TICKS.remove(player.getUUID());
        }

        // 4. Sync HUD whenever player switches zone or periodically
        Sm64Dimension.Zone currentZone = Sm64Dimension.detectZone(pz);
        if (LAST_ZONE.get(player.getUUID()) != currentZone || player.tickCount % 60 == 0) {
            LAST_ZONE.put(player.getUUID(), currentZone);
            Sm64Warper.syncHudToPlayer(player, level);
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        if (!Sm64Dimension.isMushroomKingdom(level) || level.players().isEmpty()) {
            return;
        }

        // Rolling Boulder Hazard cascading down Bob-omb Mountain's upper spiral!
        boulderTick = (boulderTick + 1) % 100;
        if (boulderTick < 60 && boulderTick % 2 == 0) {
            float progress = boulderTick / 60.0f;
            float scaled = progress * (BOULDER_PATH.length - 1);
            int seg = Math.min(BOULDER_PATH.length - 2, (int) scaled);
            float frac = scaled - seg;
            Vec3 pos = BOULDER_PATH[seg].lerp(BOULDER_PATH[seg + 1], frac);

            // Only emit particles/collision if a player is near Bob-omb Mountain!
            boolean playerNear = false;
            for (ServerPlayer sp : level.players()) {
                if (sp.distanceToSqr(pos) < 3600.0) {
                    playerNear = true;
                    break;
                }
            }
            if (playerNear) {
                level.sendParticles(
                        new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBBLESTONE.defaultBlockState()),
                        pos.x, pos.y + 0.6, pos.z,
                        14, 0.45, 0.45, 0.45, 0.08
                );
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos.x, pos.y + 0.2, pos.z, 2, 0.2, 0.1, 0.2, 0.01);
                if (boulderTick % 12 == 0) {
                    level.playSound(null, BlockPos.containing(pos), SoundEvents.STONE_BREAK, SoundSource.AMBIENT, 0.65f, 0.6f);
                }

                // Knock back players who don't jump over the rolling boulder!
                for (ServerPlayer sp : level.players()) {
                    if (sp.isCreative() || sp.isSpectator()) {
                        continue;
                    }
                    if (sp.position().distanceToSqr(pos) < 2.25) {
                        Vec3 knock = sp.position().subtract(pos).normalize();
                        sp.hurt(level.damageSources().fallingBlock(sp), 2.0f);
                        sp.setDeltaMovement(knock.x * 0.65, 0.45, knock.z * 0.65);
                        sp.hurtMarked = true;
                        sp.displayClientMessage(Component.literal("Watch out for rolling boulders!").withStyle(ChatFormatting.YELLOW), true);
                    }
                }
            }
        }
    }

    // =========================================================================
    // Grief Protection & Zero Vanilla Natural Mob Spawns inside Mushroom Kingdom
    // =========================================================================
    private static boolean canEditDimension(Player player) {
        return !Mario64Config.COMMON.protectDimensionFromGriefing.get()
                || (player != null && player.isCreative() && player.hasPermissions(2));
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel sl && Sm64Dimension.isMushroomKingdom(sl)) {
            if (!canEditDimension(event.getPlayer())) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel sl && Sm64Dimension.isMushroomKingdom(sl)) {
            Player player = event.getEntity() instanceof Player p ? p : null;
            if (!canEditDimension(player)) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel sl && Sm64Dimension.isMushroomKingdom(sl)) {
            // Explosions inside Mushroom Kingdom NEVER break a single block!
            event.getAffectedBlocks().clear();
        }
    }

    @SubscribeEvent
    public static void onMobFinalizeSpawn(MobSpawnEvent.FinalizeSpawn event) {
        if (event.getLevel() instanceof ServerLevel sl && Sm64Dimension.isMushroomKingdom(sl)) {
            Entity e = event.getEntity();
            boolean isSm64Mob = e instanceof GoombaEntity
                    || e instanceof BobOmbEntity
                    || e instanceof ChainChompEntity
                    || e instanceof KingBobOmbEntity;
            if (!isSm64Mob) {
                event.setSpawnCancelled(true);
            }
        }
    }
}
