package com.synota.mario64.dimension;

import com.synota.mario64.Mario64Mod;
import com.synota.mario64.config.Mario64Config;
import com.synota.mario64.entity.BobOmbEntity;
import com.synota.mario64.entity.ChainChompEntity;
import com.synota.mario64.entity.GoombaEntity;
import com.synota.mario64.entity.KingBobOmbEntity;
import com.synota.mario64.entity.KoopaQuickEntity;
import com.synota.mario64.movement.Sm64MovementPhysics;
import com.synota.mario64.network.Sm64HealthPacket;
import com.synota.mario64.network.Sm64Network;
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
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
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
 * - Seamless 1:1 Peach's Castle Front Door <-> Grand Lobby transitions
 * - Sun Carpet gaze-up secret Star (#5) at exact 1996 Lobby Sun Carpet coordinates
 * - Lakitu Void Rescue (Y < 42 -> safe return to area warp pad with zero lost gear!)
 * - Rolling boulder hazards cascading down the 1:1 Bob-omb Mountain slope
 * - Zero fall damage + grief protection + zero vanilla natural mob spawns
 */
@Mod.EventBusSubscriber(modid = Mario64Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Sm64DimensionEvents {
    private static final Map<UUID, Integer> SUN_GAZE_TICKS = new HashMap<>();
    private static final Map<UUID, Sm64Dimension.Zone> LAST_ZONE = new HashMap<>();

    // Rolling boulder hazard waypoints descending the real 1:1 1996 Bob-omb Mountain slope!
    private static final Vec3[] BOULDER_PATH = new Vec3[]{
            Sm64Dimension.fromSm64(Sm64Dimension.ORIGIN_BOBOMB, 3603, 3700, -7070),
            Sm64Dimension.fromSm64(Sm64Dimension.ORIGIN_BOBOMB, 5150, 3050, -6920),
            Sm64Dimension.fromSm64(Sm64Dimension.ORIGIN_BOBOMB, 6349, 2140, -7066),
            Sm64Dimension.fromSm64(Sm64Dimension.ORIGIN_BOBOMB, 6888, 2060, -5608),
            Sm64Dimension.fromSm64(Sm64Dimension.ORIGIN_BOBOMB, 5950, 1780, -4550),
            Sm64Dimension.fromSm64(Sm64Dimension.ORIGIN_BOBOMB, 4700, 1420, -3400)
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
            event.setDamageMultiplier(0.0f);
            event.setCanceled(true);
        }
    }

    /**
     * Routes all enemy/hazard hits inside Mushroom Kingdom through exact 1996 SM64 8-wedge health
     * (2176 max HP, <256 fatal, -64 HP/frame in libsm64!) so Mario takes authentic SM64 hit counts
     * without vanilla Minecraft hearts desyncing or dropping player gear!
     */
    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!Sm64Dimension.isMushroomKingdom(player.level()) || player.isCreative() || player.isSpectator()) {
            return;
        }
        Entity src = event.getSource().getEntity();
        int wedges = 1;
        if (src instanceof ChainChompEntity || src instanceof KingBobOmbEntity || src instanceof BobOmbEntity) {
            wedges = 2; // Heavy SM64 enemies deal 2 wedges (= 512 HP at -64/frame)!
        } else if (event.getAmount() >= 4.0f) {
            wedges = 2;
        }
        Vec3 srcPos = (src != null) ? src.position() : player.position().add(player.getLookAngle());
        Sm64Network.sendToPlayer(player, new Sm64HealthPacket(-wedges, srcPos.x, srcPos.y, srcPos.z));
        event.setCanceled(true);
    }

    /** Safety net: prevents any bypass-damage mod from triggering vanilla/Undertale/PlayerRevive death inside Mushroom Kingdom! */
    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && Sm64Dimension.isMushroomKingdom(player.level())) {
            event.setCanceled(true);
            player.setHealth(player.getMaxHealth());
            Sm64Warper.warpToZone(player, Sm64Dimension.Zone.LOBBY, Sm64TransitionPacket.PIPE_CIRCLE);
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

        // 1. Lakitu Void Rescue! Falling below Y = 42 safely fishes you back to the current area's warp pad!
        if (player.getY() < 42.0) {
            Sm64Dimension.Zone zone = Sm64Dimension.detectZone(player.getZ());
            player.stopRiding();
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
            double tx = zone.spawnPos.x;
            double ty = zone.spawnPos.y + 0.5;
            double tz = zone.spawnPos.z;
            Sm64Network.sendToPlayer(player, new Sm64TransitionPacket(Sm64TransitionPacket.PIPE_CIRCLE, zone.displayName, true, tx, ty, tz));
            player.teleportTo(level, tx, ty, tz, zone.spawnYaw, 0.0f);
            player.hurtMarked = true;
            level.playSound(null, player.blockPosition(), ModSounds.LAKITU_RESCUE.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
            level.sendParticles(ParticleTypes.CLOUD, tx, ty, tz, 18, 0.5, 0.3, 0.5, 0.05);
            player.displayClientMessage(
                    Component.literal("☁ Lakitu fished you out of the void! Zero lost gear — try a Triple Jump next time!")
                            .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    true
            );
            return;
        }

        double px = player.getX();
        double py = player.getY();
        double pz = player.getZ();

        // 2. Seamless 1:1 Peach's Castle Front Doorway <-> Grand Lobby walk-through warps!
        Vec3 frontDoor = Sm64Dimension.COURTYARD_FRONT_DOOR;
        if (Math.hypot(px - frontDoor.x, pz - frontDoor.z) < 2.8 && Math.abs(py - frontDoor.y) < 3.5) {
            if (Sm64Warper.canWarpNow(player)) {
                Sm64Warper.warpToZone(player, Sm64Dimension.Zone.LOBBY, Sm64TransitionPacket.DOOR_FADE);
                return;
            }
        }
        Vec3 exitDoor = Sm64Dimension.LOBBY_EXIT_DOOR;
        if (Math.hypot(px - exitDoor.x, pz - exitDoor.z) < 2.8 && Math.abs(py - exitDoor.y) < 3.5) {
            if (Sm64Warper.canWarpNow(player)) {
                Sm64Warper.warpToCourtyardFrontSteps(player);
                return;
            }
        }

        // 3. Iconic Castle Sun Carpet Secret Star (#5)!
        // Stand on the glowing Sun Carpet at exact 1996 Lobby coordinates (-1024, 0, 717) & look up!
        Vec3 sun = Sm64Dimension.LOBBY_SUN_CARPET;
        boolean nearLobbySun = Math.hypot(px - sun.x, pz - sun.z) <= 4.0 && Math.abs(py - sun.y) <= 3.5;
        BlockPos under = player.blockPosition().below();
        boolean onSunCarpetBlock = level.getBlockState(under).getBlock() == ModBlocks.SUN_CARPET.get()
                || level.getBlockState(player.blockPosition()).getBlock() == ModBlocks.SUN_CARPET.get();

        if ((nearLobbySun || onSunCarpetBlock) && player.getXRot() <= -60.0f) {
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
                    Vec3 starPos = Sm64Dimension.SUN_CARPET_STAR_POS;
                    Sm64StructurePlacer.spawnPowerStar(level, Sm64Stars.CASTLE_SUN_CARPET, starPos);
                    level.playSound(null, player.blockPosition(), ModSounds.STAR_SPAWN.get(), SoundSource.MASTER, 1.2f, 1.0f);
                    level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, starPos.x, starPos.y + 0.5, starPos.z, 45, 0.7, 0.9, 0.7, 0.22);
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

        // Rolling Boulder Hazard cascading down Bob-omb Mountain's upper slope!
        boulderTick = (boulderTick + 1) % 110;
        if (boulderTick < 72 && boulderTick % 2 == 0) {
            float progress = boulderTick / 72.0f;
            float scaled = progress * (BOULDER_PATH.length - 1);
            int seg = Math.min(BOULDER_PATH.length - 2, (int) scaled);
            float frac = scaled - seg;
            Vec3 pos = BOULDER_PATH[seg].lerp(BOULDER_PATH[seg + 1], frac);

            boolean playerNear = false;
            for (ServerPlayer sp : level.players()) {
                if (sp.distanceToSqr(pos) < 4200.0) {
                    playerNear = true;
                    break;
                }
            }
            if (playerNear) {
                level.sendParticles(
                        new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBBLESTONE.defaultBlockState()),
                        pos.x, pos.y + 0.7, pos.z,
                        16, 0.55, 0.55, 0.55, 0.08
                );
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos.x, pos.y + 0.25, pos.z, 2, 0.25, 0.1, 0.25, 0.01);
                if (boulderTick % 12 == 0) {
                    level.playSound(null, BlockPos.containing(pos), SoundEvents.STONE_BREAK, SoundSource.AMBIENT, 0.65f, 0.6f);
                }

                for (ServerPlayer sp : level.players()) {
                    if (sp.isCreative() || sp.isSpectator()) {
                        continue;
                    }
                    if (sp.position().distanceToSqr(pos) < 2.6) {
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
                    || e instanceof KingBobOmbEntity
                    || e instanceof KoopaQuickEntity;
            if (!isSm64Mob) {
                event.setSpawnCancelled(true);
            }
        }
    }
}
