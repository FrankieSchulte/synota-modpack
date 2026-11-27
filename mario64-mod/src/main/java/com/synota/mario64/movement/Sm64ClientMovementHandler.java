package com.synota.mario64.movement;

import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.ClientSm64State;
import com.synota.mario64.compat.Retro64Bridge;
import com.synota.mario64.entity.LaunchCannonEntity;
import com.synota.mario64.network.Sm64MovePacket;
import com.synota.mario64.network.Sm64Network;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Pure-Java client-side SM64 movement controller (zero mixins, 100% Embeddium/Oculus/Epic Fight safe!).
 * Runs responsive local physics for Triple Jump, Long Jump, Backflip, Ground Pound, Wall Kick,
 * and Launch Cannon firing while syncing every move cleanly to the server via Sm64MovePacket.
 */
@Mod.EventBusSubscriber(modid = Mario64Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class Sm64ClientMovementHandler {
    private static boolean prevJumpDown = false;
    private static boolean prevShiftDown = false;
    private static boolean wasOnGround = true;

    private static int jumpCombo = 0;          // 0 -> ready, 1 -> jumped once, 2 -> double jumped, 3 -> triple jumped
    private static int landGraceTicks = 0;     // ~7-tick window after landing to escalate combo!
    private static int airTicks = 0;
    private static int wallKickCooldown = 0;
    private static Direction lastWallKickNormal = null;

    // Ground Pound phases: 0 = none, 1 = 6-tick mid-air hang, 2 = fast downward slam
    private static int groundPoundPhase = 0;
    private static int groundPoundHangTicks = 0;
    private static int groundPoundCooldown = 0;

    private Sm64ClientMovementHandler() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.isPaused() || mc.screen != null) {
            resetState();
            return;
        }

        boolean jumpDown = mc.options.keyJump.isDown();
        boolean shiftDown = mc.options.keyShift.isDown();
        boolean jumpPressed = jumpDown && !prevJumpDown;
        boolean shiftPressed = shiftDown && !prevShiftDown;
        prevJumpDown = jumpDown;
        prevShiftDown = shiftDown;

        // 1. Launch Cannon Fire on Jump press while riding! (Works in BOTH Retro64 & pure-Java modes)
        if (player.getVehicle() instanceof LaunchCannonEntity) {
            if (jumpPressed) {
                Sm64Network.sendToServer(new Sm64MovePacket(Sm64MovePacket.ACTION_CANNON_FIRE, 0, 0, 0));
                ClientSm64State.triggerMoveBadge("★ CANNON BLAST! ★", 0xFF9F1C);
            }
            return;
        }

        // Step aside completely whenever Retro64's native libsm64 Mario is driving physics!
        if (Retro64Bridge.isRetro64MarioActive()) {
            resetState();
            return;
        }

        if (!Sm64MovementPhysics.isSm64MovementActive(player)
                || player.getAbilities().flying
                || player.isInWater()
                || player.onClimbable()
                || player.isPassenger()) {
            resetState();
            return;
        }

        if (wallKickCooldown > 0) wallKickCooldown--;
        if (groundPoundCooldown > 0) groundPoundCooldown--;

        boolean onGround = player.onGround();

        // 2. Active Ground Pound State Machine!
        if (groundPoundPhase == 1) {
            // Brief 6-tick crisp mid-air freeze/stall before slamming straight down
            player.setDeltaMovement(0.0, 0.0, 0.0);
            groundPoundHangTicks--;
            if (groundPoundHangTicks <= 0) {
                groundPoundPhase = 2;
                player.setDeltaMovement(0.0, -1.35, 0.0);
            }
            wasOnGround = onGround;
            return;
        } else if (groundPoundPhase == 2) {
            if (onGround) {
                groundPoundPhase = 0;
                groundPoundCooldown = 10;
                jumpCombo = 0;
                landGraceTicks = 0;
                player.setDeltaMovement(0.0, 0.0, 0.0);
                player.resetFallDistance();
                Sm64Network.sendToServer(new Sm64MovePacket(Sm64MovePacket.ACTION_GROUND_POUND_LAND, 0, -1, 0));
                ClientSm64State.triggerMoveBadge("GROUND POUND!", 0xFF6B35);
            } else {
                player.setDeltaMovement(0.0, -1.35, 0.0);
                player.resetFallDistance();
            }
            wasOnGround = onGround;
            return;
        }

        // 3. Track ground / airborne transitions & Triple Jump grace window (~7 ticks!)
        if (onGround) {
            if (!wasOnGround) {
                // Just landed!
                lastWallKickNormal = null;
                if (jumpCombo == 1 || jumpCombo == 2) {
                    landGraceTicks = 7;
                } else {
                    jumpCombo = 0;
                    landGraceTicks = 0;
                }
            } else if (landGraceTicks > 0) {
                landGraceTicks--;
                if (landGraceTicks == 0) {
                    jumpCombo = 0;
                }
            }
            airTicks = 0;
        } else {
            airTicks++;
        }

        Vec3 vel = player.getDeltaMovement();
        double horizSpeed = Math.hypot(vel.x, vel.z);

        // 4. Ground Maneuvers: Long Jump, Backflip, and 1-2-3 Triple Jump!
        if (jumpPressed && (onGround || airTicks <= 2)) {
            Vec3 look = player.getLookAngle();
            Vec3 flatLook = new Vec3(look.x, 0.0, look.z);
            if (flatLook.lengthSqr() > 1e-4) {
                flatLook = flatLook.normalize();
            } else {
                flatLook = new Vec3(0, 0, 1);
            }

            if (shiftDown) {
                if (player.isSprinting() || horizSpeed > 0.13) {
                    // LONG JUMP! Fast, low, exhilarating forward arc!
                    player.setDeltaMovement(flatLook.x * 0.88, 0.46, flatLook.z * 0.88);
                    jumpCombo = 0;
                    landGraceTicks = 0;
                    Sm64Network.sendToServer(new Sm64MovePacket(
                            Sm64MovePacket.ACTION_LONG_JUMP, (float) flatLook.x, 0.46f, (float) flatLook.z));
                    ClientSm64State.triggerMoveBadge("LONG JUMP!", 0x4CC9F0);
                } else {
                    // BACKFLIP! Classic high vertical leap with slight backward drift!
                    player.setDeltaMovement(-flatLook.x * 0.24, 0.74, -flatLook.z * 0.24);
                    jumpCombo = 0;
                    landGraceTicks = 0;
                    Sm64Network.sendToServer(new Sm64MovePacket(
                            Sm64MovePacket.ACTION_BACKFLIP, (float) -flatLook.x, 0.74f, (float) -flatLook.z));
                    ClientSm64State.triggerMoveBadge("BACKFLIP!", 0xF72585);
                }
            } else {
                // TRIPLE JUMP ESCALATION (1.0x -> 1.35x -> 1.85x)!
                boolean canEscalate = landGraceTicks > 0;
                if (canEscalate && jumpCombo == 2 && (horizSpeed > 0.08 || player.input.forwardImpulse > 0.1f)) {
                    // TRIPLE JUMP (1.85x)!
                    jumpCombo = 3;
                    landGraceTicks = 0;
                    double boostX = vel.x + flatLook.x * 0.16;
                    double boostZ = vel.z + flatLook.z * 0.16;
                    player.setDeltaMovement(boostX, 0.814, boostZ);
                    Sm64Network.sendToServer(new Sm64MovePacket(
                            Sm64MovePacket.ACTION_JUMP_3, (float) boostX, 0.814f, (float) boostZ));
                    ClientSm64State.triggerMoveBadge("★ TRIPLE JUMP! ★", 0xFFD93D);
                } else if (canEscalate && jumpCombo == 1) {
                    // DOUBLE JUMP (1.35x)!
                    jumpCombo = 2;
                    landGraceTicks = 0;
                    player.setDeltaMovement(vel.x, 0.594, vel.z);
                    Sm64Network.sendToServer(new Sm64MovePacket(
                            Sm64MovePacket.ACTION_JUMP_2, (float) vel.x, 0.594f, (float) vel.z));
                    ClientSm64State.triggerMoveBadge("DOUBLE JUMP!", 0xA8E6CF);
                } else {
                    // SINGLE JUMP (1.0x)
                    jumpCombo = 1;
                    landGraceTicks = 0;
                    player.setDeltaMovement(vel.x, 0.44, vel.z);
                    Sm64Network.sendToServer(new Sm64MovePacket(
                            Sm64MovePacket.ACTION_JUMP_1, (float) vel.x, 0.44f, (float) vel.z));
                }
            }
            wasOnGround = false;
            return;
        }

        // 5. Airborne Maneuver: WALL KICK!
        if (!onGround && jumpPressed && airTicks >= 3 && wallKickCooldown == 0) {
            Direction kickNormal = findWallKickNormal(player);
            if (kickNormal != null && kickNormal != lastWallKickNormal) {
                double kx = kickNormal.getStepX() * 0.48;
                double kz = kickNormal.getStepZ() * 0.48;
                player.setDeltaMovement(kx, 0.64, kz);
                player.resetFallDistance();
                wallKickCooldown = 5;
                lastWallKickNormal = kickNormal;
                jumpCombo = 0;
                Sm64Network.sendToServer(new Sm64MovePacket(
                        Sm64MovePacket.ACTION_WALL_KICK, (float) kickNormal.getStepX(), 0.64f, (float) kickNormal.getStepZ()));
                ClientSm64State.triggerMoveBadge("WALL KICK!", 0x72EFDD);
                wasOnGround = false;
                return;
            }
        }

        // 6. Airborne Maneuver: GROUND POUND (Sneak while airborne!)
        if (!onGround && shiftPressed && airTicks >= 4 && groundPoundCooldown == 0) {
            // Confirm at least ~0.4 blocks above ground so quick shift-taps on slopes don't false-fire
            BlockPos below = BlockPos.containing(player.getX(), player.getY() - 0.55, player.getZ());
            if (player.level().getBlockState(below).getCollisionShape(player.level(), below).isEmpty()) {
                groundPoundPhase = 1;
                groundPoundHangTicks = 6;
                player.setDeltaMovement(0.0, 0.0, 0.0);
                Sm64Network.sendToServer(new Sm64MovePacket(Sm64MovePacket.ACTION_GROUND_POUND_START, 0, 0, 0));
                ClientSm64State.triggerMoveBadge("GROUND POUND!", 0xFF6B35);
            }
        }

        wasOnGround = onGround;
    }

    /**
     * Checks the 4 cardinal directions around the player's torso for a solid wall to kick away from.
     * Returns the outward kick normal (direction away from the wall), or null if no wall is touching.
     */
    private static Direction findWallKickNormal(LocalPlayer player) {
        double reach = 0.58;
        Direction[] dirs = new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
        for (Direction wallDir : dirs) {
            BlockPos low = BlockPos.containing(
                    player.getX() + wallDir.getStepX() * reach,
                    player.getY() + 0.45,
                    player.getZ() + wallDir.getStepZ() * reach
            );
            BlockPos high = low.above();
            if (!player.level().getBlockState(low).getCollisionShape(player.level(), low).isEmpty()
                    || !player.level().getBlockState(high).getCollisionShape(player.level(), high).isEmpty()) {
                return wallDir.getOpposite();
            }
        }
        return null;
    }

    private static void resetState() {
        jumpCombo = 0;
        landGraceTicks = 0;
        airTicks = 0;
        groundPoundPhase = 0;
        groundPoundHangTicks = 0;
        lastWallKickNormal = null;
    }
}
