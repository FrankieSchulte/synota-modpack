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
import com.synota.mario64.registry.ModItems;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Shared eligibility checks and authoritative server-side effects for pure-Java SM64 movement:
 * Triple Jump, Long Jump, Backflip, Ground Pound (breaks '!' blocks, drives Chain Chomp stake,
 * squashes Goombas, bonus-stuns King Bob-omb), Wall Kick, and Launch Cannon firing.
 */
public final class Sm64MovementPhysics {
    private Sm64MovementPhysics() {}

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
                level.sendParticles(ParticleTypes.CLOUD, pos.x, pos.y + 0.05, pos.z, 4, 0.2, 0.05, 0.2, 0.02);
            }
            case Sm64MovePacket.ACTION_JUMP_2 -> {
                level.playSound(null, player.blockPosition(), ModSounds.JUMP_2.get(), SoundSource.PLAYERS, 0.72f, 1.08f);
                level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + 0.15, pos.z, 10, 0.35, 0.1, 0.35, 0.05);
            }
            case Sm64MovePacket.ACTION_JUMP_3 -> {
                level.playSound(null, player.blockPosition(), ModSounds.JUMP_3.get(), SoundSource.PLAYERS, 0.92f, 1.15f);
                level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.x, pos.y + 0.25, pos.z, 22, 0.45, 0.2, 0.45, 0.12);
                level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + 0.3, pos.z, 12, 0.4, 0.2, 0.4, 0.08);
            }
            case Sm64MovePacket.ACTION_LONG_JUMP -> {
                level.playSound(null, player.blockPosition(), ModSounds.LONG_JUMP.get(), SoundSource.PLAYERS, 0.85f, 1.0f);
                level.sendParticles(ParticleTypes.CLOUD, pos.x, pos.y + 0.2, pos.z, 14, 0.35, 0.1, 0.35, 0.08);
            }
            case Sm64MovePacket.ACTION_BACKFLIP -> {
                level.playSound(null, player.blockPosition(), ModSounds.JUMP_2.get(), SoundSource.PLAYERS, 0.80f, 1.22f);
                level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + 0.25, pos.z, 12, 0.35, 0.15, 0.35, 0.06);
            }
            case Sm64MovePacket.ACTION_GROUND_POUND_START -> {
                level.playSound(null, player.blockPosition(), ModSounds.GROUND_POUND_SPIN.get(), SoundSource.PLAYERS, 0.8f, 1.05f);
                level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + 0.5, pos.z, 10, 0.4, 0.2, 0.4, 0.04);
            }
            case Sm64MovePacket.ACTION_GROUND_POUND_LAND -> handleGroundPoundImpact(level, player);
            case Sm64MovePacket.ACTION_WALL_KICK -> {
                level.playSound(null, player.blockPosition(), ModSounds.WALL_KICK.get(), SoundSource.PLAYERS, 0.88f, 1.05f);
                double wx = pos.x - msg.dirX() * 0.45;
                double wz = pos.z - msg.dirZ() * 0.45;
                level.sendParticles(ParticleTypes.CLOUD, wx, pos.y + 0.7, wz, 12, 0.25, 0.3, 0.25, 0.06);
                level.sendParticles(ParticleTypes.CRIT, wx, pos.y + 0.7, wz, 8, 0.25, 0.25, 0.25, 0.08);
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

        // Expanding radial shockwave particle ring!
        for (int i = 0; i < 18; i++) {
            double ang = (Math.PI * 2.0 * i) / 18.0;
            double rx = p.x + Math.cos(ang) * 1.15;
            double rz = p.z + Math.sin(ang) * 1.15;
            level.sendParticles(ParticleTypes.CLOUD, rx, p.y + 0.12, rz, 1, Math.cos(ang) * 0.14, 0.04, Math.sin(ang) * 0.14, 0.05);
            level.sendParticles(ParticleTypes.CRIT, rx, p.y + 0.15, rz, 1, Math.cos(ang) * 0.18, 0.1, Math.sin(ang) * 0.18, 0.08);
        }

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
