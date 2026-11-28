package com.synota.mario64.dimension;

import com.synota.mario64.Mario64Mod;
import com.synota.mario64.config.Mario64Config;
import com.synota.mario64.entity.BlueFishEntity;
import com.synota.mario64.entity.BobOmbBuddyEntity;
import com.synota.mario64.entity.BobOmbEntity;
import com.synota.mario64.entity.BowlingBallEntity;
import com.synota.mario64.entity.CapSwitchEntity;
import com.synota.mario64.entity.ChainChompEntity;
import com.synota.mario64.entity.GoombaEntity;
import com.synota.mario64.entity.KingBobOmbEntity;
import com.synota.mario64.entity.KoopaQuickEntity;
import com.synota.mario64.entity.SkyCoinRingEntity;
import com.synota.mario64.entity.ToadEntity;
import com.synota.mario64.entity.WaterBombEntity;
import com.synota.mario64.entity.WoodenPostEntity;
import com.synota.mario64.movement.Sm64MovementPhysics;
import com.synota.mario64.network.Sm64ActSelectPacket;
import com.synota.mario64.network.Sm64HealthPacket;
import com.synota.mario64.network.Sm64Network;
import com.synota.mario64.network.Sm64TransitionPacket;
import com.synota.mario64.registry.ModBlocks;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Core server gameplay events for mario64_dimension:mushroom_kingdom:
 * - Authentic 1996 SM64 Sun Carpet gaze-up secret Star (#5) & Bob-omb Mountain Secret Teleporters (0B<->0C, 0D<->0E)
 * - Lakitu Void Rescue (Y < 42 -> safe return to area warp pad with zero lost gear!)
 * - Anti-cheese protection: cancels modded item right-click, non-Mario melee/ranged attacks,
 *   Ender Pearls, and Elytra/Caelus/Mekanism flight (while preserving Waystone block exit & Creative OP)
 * - Zero fall damage + grief protection + zero vanilla natural mob spawns
 */
@Mod.EventBusSubscriber(modid = Mario64Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Sm64DimensionEvents {
    private static final Map<UUID, Integer> SUN_GAZE_TICKS = new HashMap<>();
    private static final Map<UUID, String> LAST_STAGE = new HashMap<>();
    private static final Map<UUID, Integer> TELEPORT_CHARGE_TICKS = new HashMap<>();
    private static final Map<UUID, Long> TELEPORT_COOLDOWN_UNTIL = new HashMap<>();
    private static final ThreadLocal<Boolean> ALLOW_SM64_ATTACK = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private Sm64DimensionEvents() {}

    /** Runs an authentic SM64 Mario attack (ground pound / throw slam) exempt from vanilla weapon anti-cheese. */
    public static void runSm64Attack(Runnable action) {
        ALLOW_SM64_ATTACK.set(Boolean.TRUE);
        try {
            action.run();
        } finally {
            ALLOW_SM64_ATTACK.set(Boolean.FALSE);
        }
    }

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
                Sm64StructurePlacer.ensureStagePlaced(sl, Sm64StageRegistry.detectStage(sp.position()));
                Sm64Warper.syncHudToPlayer(sp, sl);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && sp.level() instanceof ServerLevel sl) {
            if (Sm64Dimension.isMushroomKingdom(sl)) {
                Sm64StructurePlacer.ensureStagePlaced(sl, Sm64StageRegistry.detectStage(sp.position()));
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

        if (!player.isCreative() && !player.isSpectator()) {
            // Anti-cheese flight suppression (Elytra, Caelus, Mekanism jetpack/creative flight)
            if (player.isFallFlying()) {
                player.stopFallFlying();
            }
            if (player.getAbilities().flying || player.getAbilities().mayfly) {
                player.getAbilities().flying = false;
                player.getAbilities().mayfly = false;
                player.onUpdateAbilities();
            }
        }

        // 1. 2D Stage Death Plane / Lakitu Void Rescue!
        //    In Tower of the Wing Cap (totwc), falling below Y=48 warps Mario cleanly back onto Peach's Castle Lobby Sun Carpet!
        Sm64StageRegistry.StageDef currentStage = Sm64StageRegistry.detectStage(player.getX(), player.getZ());
        if (player.getY() < currentStage.deathPlaneY()) {
            if ("totwc".equals(currentStage.id())) {
                Sm64Warper.exitCurrentCourse(player, false);
                player.displayClientMessage(
                        Component.literal("☀ You drifted down from the clouds back to Peach's Castle Grand Lobby!")
                                .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD),
                        true
                );
                return;
            }
            player.stopRiding();
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
            double tx = currentStage.spawnPos().x;
            double ty = currentStage.spawnPos().y + 0.5;
            double tz = currentStage.spawnPos().z;
            Sm64Network.sendToPlayer(player, new Sm64TransitionPacket(
                    Sm64TransitionPacket.PIPE_CIRCLE, currentStage.displayName(), true, tx, ty, tz));
            player.teleportTo(level, tx, ty, tz, currentStage.spawnYaw(), 0.0f);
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

        // 2. Authentic 1996 SM64 Lobby Sun Carpet Gaze-Up -> Warps straight into Tower of the Wing Cap (totwc)!
        Vec3 sun = Sm64Dimension.LOBBY_SUN_CARPET;
        boolean nearLobbySun = "lobby".equals(currentStage.id())
                && Math.hypot(px - sun.x, pz - sun.z) <= 4.0
                && Math.abs(py - sun.y) <= 3.5;
        BlockPos under = player.blockPosition().below();
        boolean onSunCarpetBlock = "lobby".equals(currentStage.id())
                && (level.getBlockState(under).getBlock() == ModBlocks.SUN_CARPET.get()
                || level.getBlockState(player.blockPosition()).getBlock() == ModBlocks.SUN_CARPET.get());

        if ((nearLobbySun || onSunCarpetBlock) && player.getXRot() <= -60.0f) {
            int ticks = SUN_GAZE_TICKS.getOrDefault(player.getUUID(), 0) + 1;
            SUN_GAZE_TICKS.put(player.getUUID(), ticks);
            if (ticks % 4 == 0) {
                level.sendParticles(ParticleTypes.END_ROD, px, py + 2.2, pz, 4, 0.4, 0.6, 0.4, 0.05);
            }
            if (ticks == 10) {
                level.playSound(null, player.blockPosition(), ModSounds.STAR_DOOR_CHIME.get(), SoundSource.PLAYERS, 0.7f, 1.35f);
                player.displayClientMessage(
                        Component.literal("☀ A warm beam of sunlight pulls you upward toward the Tower of the Wing Cap...")
                                .withStyle(ChatFormatting.YELLOW),
                        true
                );
            }
            if (ticks >= 28 && Sm64Warper.canWarpNow(player)) {
                SUN_GAZE_TICKS.put(player.getUUID(), 0);
                Sm64SavedData.get(level).resetRunCoins(player.getUUID());
                Sm64Warper.warpToStage(player, Sm64StageRegistry.TOTWC, Sm64TransitionPacket.PIPE_CIRCLE);
                player.displayClientMessage(
                        Component.literal("★ Tower of the Wing Cap! Step on the Red '!' Switch to unlock Wing Cap Boxes!")
                                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                        true
                );
                return;
            }
        } else {
            SUN_GAZE_TICKS.remove(player.getUUID());
        }

        // 3. Authentic 1996 Bob-omb Mountain Bidirectional Secret Teleporters (WARP_NODE_0B<->0C & 0D<->0E)!
        if ("bob".equals(currentStage.id()) && !player.isSpectator()) {
            long nowMs = System.currentTimeMillis();
            long cdUntil = TELEPORT_COOLDOWN_UNTIL.getOrDefault(player.getUUID(), 0L);
            if (nowMs >= cdUntil) {
                Vec3 destPad = null;
                Vec3 curPad = null;
                for (Vec3[] pair : Sm64Dimension.BOB_TELEPORTER_PAIRS) {
                    if (player.position().distanceToSqr(pair[0]) <= 1.65 * 1.65) {
                        curPad = pair[0];
                        destPad = pair[1];
                        break;
                    }
                    if (player.position().distanceToSqr(pair[1]) <= 1.65 * 1.65) {
                        curPad = pair[1];
                        destPad = pair[0];
                        break;
                    }
                }
                if (destPad != null && curPad != null) {
                    int charge = TELEPORT_CHARGE_TICKS.getOrDefault(player.getUUID(), 0) + 1;
                    TELEPORT_CHARGE_TICKS.put(player.getUUID(), charge);
                    if (charge % 2 == 0) {
                        level.sendParticles(ParticleTypes.END_ROD, curPad.x, curPad.y + 0.6, curPad.z, 5, 0.4, 0.5, 0.4, 0.04);
                        level.sendParticles(ParticleTypes.PORTAL, curPad.x, curPad.y + 0.8, curPad.z, 8, 0.4, 0.5, 0.4, 0.08);
                    }
                    if (charge >= 16) {
                        TELEPORT_CHARGE_TICKS.remove(player.getUUID());
                        TELEPORT_COOLDOWN_UNTIL.put(player.getUUID(), nowMs + 5000L);
                        double tx = destPad.x;
                        double ty = destPad.y + 0.35;
                        double tz = destPad.z;
                        Sm64Network.sendToPlayer(player, new Sm64ActSelectPacket(Sm64ActSelectPacket.S2C_PLAY_TELEPORT_SFX, 0));
                        Sm64Network.sendToPlayer(player, new Sm64TransitionPacket(Sm64TransitionPacket.PIPE_CIRCLE, "", true, tx, ty, tz));
                        player.setDeltaMovement(Vec3.ZERO);
                        player.resetFallDistance();
                        player.teleportTo(level, tx, ty, tz, player.getYRot(), 0.0f);
                        player.hurtMarked = true;
                        level.sendParticles(ParticleTypes.END_ROD, tx, ty + 0.8, tz, 24, 0.5, 0.6, 0.5, 0.12);
                    }
                } else {
                    TELEPORT_CHARGE_TICKS.remove(player.getUUID());
                }
            }
        } else {
            TELEPORT_CHARGE_TICKS.remove(player.getUUID());
        }

        // 4. Lazy on-demand stage placement & HUD sync whenever player switches stage or periodically!
        if (!currentStage.id().equals(LAST_STAGE.get(player.getUUID())) || player.tickCount % 60 == 0) {
            LAST_STAGE.put(player.getUUID(), currentStage.id());
            Sm64StructurePlacer.ensureStagePlaced(level, currentStage);
            Sm64Warper.syncHudToPlayer(player, level);
        }
    }

    // =========================================================================
    // Anti-Cheese Protection (blocks modded weapons, items, flight & Ender Pearls;
    // preserves OP Creative testing & Waystone block exit out of Mushroom Kingdom!)
    // =========================================================================
    private static boolean isCreativeOp(Player player) {
        return player != null && player.isCreative() && player.hasPermissions(2);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (player == null || !Sm64Dimension.isMushroomKingdom(player.level()) || isCreativeOp(player)) {
            return;
        }
        // Allow Waystone warp stones / scrolls ONLY if item registry path mentions "waystone" or "warp_stone"
        // so players can always leave Mushroom Kingdom cleanly if they used a Waystone item!
        var itemId = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(event.getItemStack().getItem());
        if (itemId != null && "waystones".equals(itemId.getNamespace())) {
            return;
        }
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingAttack(LivingAttackEvent event) {
        if (Boolean.TRUE.equals(ALLOW_SM64_ATTACK.get())) {
            return;
        }
        if (!Sm64Dimension.isMushroomKingdom(event.getEntity().level())) {
            return;
        }
        Entity attacker = event.getSource().getEntity();
        if (attacker instanceof Player player && !isCreativeOp(player)) {
            // Cancel ALL vanilla/modded melee, ranged, bow, sword, gun & Epic Fight player attacks inside MK!
            // Authentic Mario punches, kicks, stomps & ground pounds run cleanly through Sm64MovementPhysics!
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEnderPearlTeleport(EntityTeleportEvent.EnderPearl event) {
        Entity entity = event.getEntity();
        if (entity != null && Sm64Dimension.isMushroomKingdom(entity.level())) {
            if (!(entity instanceof Player p) || !isCreativeOp(p)) {
                event.setCanceled(true);
            }
        }
    }

    // =========================================================================
    // Grief Protection & Zero Vanilla Natural Mob Spawns inside Mushroom Kingdom
    // =========================================================================
    private static boolean canEditDimension(Player player) {
        return !Mario64Config.COMMON.protectDimensionFromGriefing.get()
                || isCreativeOp(player);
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
                    || e instanceof BobOmbBuddyEntity
                    || e instanceof ToadEntity
                    || e instanceof CapSwitchEntity
                    || e instanceof WoodenPostEntity
                    || e instanceof WaterBombEntity
                    || e instanceof BowlingBallEntity
                    || e instanceof SkyCoinRingEntity
                    || e instanceof ChainChompEntity
                    || e instanceof KingBobOmbEntity
                    || e instanceof KoopaQuickEntity
                    || e instanceof BlueFishEntity;
            if (!isSm64Mob) {
                event.setSpawnCancelled(true);
            }
        }
    }
}
