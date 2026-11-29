package com.synota.mario64.movement;

import com.synota.mario64.block.ExclamationBlock;
import com.synota.mario64.config.Mario64Config;
import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.entity.BlueCoinSwitchEntity;
import com.synota.mario64.entity.BobOmbEntity;
import com.synota.mario64.entity.CapSwitchEntity;
import com.synota.mario64.entity.ChainChompEntity;
import com.synota.mario64.entity.GoombaEntity;
import com.synota.mario64.entity.KingBobOmbEntity;
import com.synota.mario64.entity.KoopaQuickEntity;
import com.synota.mario64.entity.LaunchCannonEntity;
import com.synota.mario64.entity.WoodenPostEntity;
import com.synota.mario64.network.Sm64MovePacket;
import com.synota.mario64.network.Sm64ParticlePacket;
import com.synota.mario64.registry.ModItems;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shared eligibility checks and authoritative server-side effects for pure-Java SM64 movement:
 * Triple Jump, Long Jump, Backflip, Ground Pound (breaks '!' blocks, drives Chain Chomp stake,
 * squashes Goombas cleanly with zero player damage, bonus-stuns King Bob-omb), Wall Kick, and Launch Cannon firing.
 */
public final class Sm64MovementPhysics {
    private static final Map<UUID, Long> GROUND_POUND_GRACE_UNTIL = new ConcurrentHashMap<>();

    private Sm64MovementPhysics() {}

    /** True while a player is descending in or just landing a Ground Pound (protects against Goomba contact damage!). */
    public static boolean isPlayerGroundPounding(Player player) {
        if (player == null) {
            return false;
        }
        long until = GROUND_POUND_GRACE_UNTIL.getOrDefault(player.getUUID(), 0L);
        return System.currentTimeMillis() < until;
    }

    public static boolean isSm64MovementActive(Player player) {
        if (player == null) {
            return false;
        }
        if (Sm64Dimension.isMushroomKingdom(player.level())) {
            return true;
        }
        return Mario64Config.COMMON.enableMovementWithCapInOverworld.get()
                && player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.PLUMBERS_CAP.get());
    }

    public static void handleServerAction(ServerPlayer player, Sm64MovePacket msg) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }

        // Launch Cannon firing works whenever riding a LaunchCannonEntity!
        if (msg.action() == Sm64MovePacket.ACTION_CANNON_FIRE) {
            if (player.getVehicle() instanceof LaunchCannonEntity cannon) {
                cannon.fireRider(player);
            }
            return;
        }

        if (!isSm64MovementActive(player)) {
            return;
        }

        player.resetFallDistance();
        Vec3 pos = player.position();

        switch (msg.action()) {
            case Sm64MovePacket.ACTION_JUMP_1 -> {
                level.playSound(null, player.blockPosition(), ModSounds.JUMP_1.get(), SoundSource.PLAYERS, 0.55f, 1.0f);
                Sm64ParticlePacket.send(level, Sm64ParticlePacket.WALK_SMOKE, pos.x, pos.y + 0.05, pos.z, 3, 0.35f, 0.7f);
            }
            case Sm64MovePacket.ACTION_JUMP_2 -> {
                level.playSound(null, player.blockPosition(), ModSounds.JUMP_2.get(), SoundSource.PLAYERS, 0.72f, 1.08f);
                Sm64ParticlePacket.send(level, Sm64ParticlePacket.WALK_SMOKE, pos.x, pos.y + 0.1, pos.z, 5, 0.45f, 0.85f);
            }
            case Sm64MovePacket.ACTION_JUMP_3 -> {
                level.playSound(null, player.blockPosition(), ModSounds.JUMP_3.get(), SoundSource.PLAYERS, 0.92f, 1.15f);
                Sm64ParticlePacket.send(level, Sm64ParticlePacket.WALK_SMOKE, pos.x, pos.y + 0.15, pos.z, 6, 0.55f, 1.0f);
                Sm64ParticlePacket.send(level, Sm64ParticlePacket.SPARKLE, pos.x, pos.y + 0.35, pos.z, 6, 0.55f, 0.9f, 0xFFE866);
            }
            case Sm64MovePacket.ACTION_LONG_JUMP -> {
                level.playSound(null, player.blockPosition(), ModSounds.LONG_JUMP.get(), SoundSource.PLAYERS, 0.85f, 1.0f);
                Sm64ParticlePacket.send(level, Sm64ParticlePacket.WALK_SMOKE, pos.x, pos.y + 0.15, pos.z, 6, 0.5f, 0.95f);
            }
            case Sm64MovePacket.ACTION_BACKFLIP -> {
                level.playSound(null, player.blockPosition(), ModSounds.JUMP_2.get(), SoundSource.PLAYERS, 0.80f, 1.22f);
                Sm64ParticlePacket.send(level, Sm64ParticlePacket.WALK_SMOKE, pos.x, pos.y + 0.15, pos.z, 5, 0.45f, 0.85f);
            }
            case Sm64MovePacket.ACTION_GROUND_POUND_START -> {
                GROUND_POUND_GRACE_UNTIL.put(player.getUUID(), System.currentTimeMillis() + 1800L);
                level.playSound(null, player.blockPosition(), ModSounds.GROUND_POUND_SPIN.get(), SoundSource.PLAYERS, 0.8f, 1.05f);
                Sm64ParticlePacket.send(level, Sm64ParticlePacket.SPARKLE, pos.x, pos.y + 0.45, pos.z, 4, 0.4f, 0.8f);
            }
            case Sm64MovePacket.ACTION_GROUND_POUND_LAND -> {
                GROUND_POUND_GRACE_UNTIL.put(player.getUUID(), System.currentTimeMillis() + 450L);
                handleGroundPoundImpact(level, player);
            }
            case Sm64MovePacket.ACTION_WALL_KICK -> {
                level.playSound(null, player.blockPosition(), ModSounds.WALL_KICK.get(), SoundSource.PLAYERS, 0.88f, 1.05f);
                double wx = pos.x - msg.dirX() * 0.45;
                double wz = pos.z - msg.dirZ() * 0.45;
                Sm64ParticlePacket.send(level, Sm64ParticlePacket.WALK_SMOKE, wx, pos.y + 0.65, wz, 6, 0.45f, 0.95f);
            }
            case Sm64MovePacket.ACTION_PUNCH_HIT -> handlePunchOrDiveHit(level, player);
            default -> {
            }
        }
    }

    private static void handlePunchOrDiveHit(ServerLevel level, ServerPlayer player) {
        Vec3 p = player.position();
        // Trigger any '!' Exclamation Blocks within punch reach!
        BlockPos center = player.blockPosition();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 2; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos bp = center.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(bp);
                    if (state.getBlock() instanceof ExclamationBlock) {
                        ExclamationBlock.triggerBox(level, bp, state, player);
                    }
                }
            }
        }
        // Let Retro64 Mario punches/dives/kicks grab/throw King Bob-omb, challenge Koopa, and knock Goombas/Bob-ombs!
        AABB strikeBox = player.getBoundingBox().inflate(2.1, 1.3, 2.1);
        for (KingBobOmbEntity king : level.getEntitiesOfClass(KingBobOmbEntity.class, strikeBox.inflate(1.2))) {
            king.tryGrabOrThrow(player);
        }
        for (KoopaQuickEntity koopa : level.getEntitiesOfClass(KoopaQuickEntity.class, strikeBox.inflate(0.9))) {
            koopa.tryStartRace(player);
        }
        for (GoombaEntity goomba : level.getEntitiesOfClass(GoombaEntity.class, strikeBox)) {
            goomba.squashBy(player, false);
        }
        for (BobOmbEntity bob : level.getEntitiesOfClass(BobOmbEntity.class, strikeBox.inflate(0.7))) {
            if (bob.tryGrabOrThrow(player)) {
                break;
            }
        }
    }

    private static void handleGroundPoundImpact(ServerLevel level, ServerPlayer player) {
        Vec3 p = player.position();
        player.resetFallDistance();
        level.playSound(null, player.blockPosition(), ModSounds.GROUND_POUND_THUD.get(), SoundSource.PLAYERS, 1.0f, 1.0f);

        // Iconic 1996 SM64 radial 8-puff Ground Pound dust ring (actors/stomp_smoke)!
        Sm64ParticlePacket.send(level, Sm64ParticlePacket.STOMP_SMOKE, p.x, p.y + 0.08, p.z, 8, 1.15f, 1.05f);

        // 1. Trigger any '!' Exclamation Blocks beneath or adjacent to the slam!
        BlockPos center = player.blockPosition();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -2; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos bp = center.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(bp);
                    if (state.getBlock() instanceof ExclamationBlock) {
                        ExclamationBlock.triggerBox(level, bp, state, player);
                    }
                }
            }
        }

        // 2. Drive down Chain Chomp's 3D wooden post if Ground-Pounding on top of it!
        AABB stakeSearch = new AABB(p.x - 14, p.y - 6, p.z - 14, p.x + 14, p.y + 6, p.z + 14);
        for (ChainChompEntity chomp : level.getEntitiesOfClass(ChainChompEntity.class, stakeSearch)) {
            if (!chomp.isFreed()) {
                Vec3 postPos = chomp.getWoodenPostPos();
                double horizDistSq = Math.pow(p.x - postPos.x, 2) + Math.pow(p.z - postPos.z, 2);
                if (horizDistSq <= 2.56 && Math.abs(p.y - postPos.y) <= 3.5) {
                    chomp.onStakeGroundPounded(level, player);
                }
            }
        }

        // 2b. Activate any 1996 Blue Coin Switch, Cap Switch, or Wooden Post beneath/beside the Ground Pound!
        AABB switchBox = player.getBoundingBox().inflate(2.2, 1.8, 2.2);
        for (BlueCoinSwitchEntity sw : level.getEntitiesOfClass(BlueCoinSwitchEntity.class, switchBox)) {
            sw.activate(level, player);
        }
        for (CapSwitchEntity capSw : level.getEntitiesOfClass(CapSwitchEntity.class, switchBox.inflate(0.5))) {
            capSw.pressSwitch(level, player);
        }
        for (WoodenPostEntity post : level.getEntitiesOfClass(WoodenPostEntity.class, switchBox)) {
            post.onGroundPoundHit(level);
        }

        // 3. Stomp Goombas, launch Bob-ombs, and deal 2.5x bonus damage + stun to King Bob-omb!
        AABB impactBox = player.getBoundingBox().inflate(2.7, 1.4, 2.7);
        for (GoombaEntity goomba : level.getEntitiesOfClass(GoombaEntity.class, impactBox)) {
            goomba.squashBy(player, false);
        }
        for (BobOmbEntity bob : level.getEntitiesOfClass(BobOmbEntity.class, impactBox)) {
            bob.ignite();
            Vec3 away = bob.position().subtract(p).normalize();
            bob.setDeltaMovement(away.x * 0.7, 0.45, away.z * 0.7);
        }
        AABB bossBox = player.getBoundingBox().inflate(3.4, 2.0, 3.4);
        for (KingBobOmbEntity king : level.getEntitiesOfClass(KingBobOmbEntity.class, bossBox)) {
            king.onGroundPoundHit(player);
        }
    }
}
