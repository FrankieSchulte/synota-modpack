package com.synota.mario64.block;

import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64Warper;
import com.synota.mario64.network.PaintingSplashPacket;
import com.synota.mario64.network.Sm64ActSelectPacket;
import com.synota.mario64.network.Sm64Network;
import com.synota.mario64.network.Sm64TransitionPacket;
import com.synota.mario64.registry.ModBlocks;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Drives the iconic Super Mario 64 liquid-surface painting portal!
 * Tracks real-time 3D radial splash waves (u, v, startTimeMs, strength) rendered by
 * PaintingPortalRenderer, triggers ripples when players approach or dive in, and
 * warps players with splash particles & sound into Peach's Castle or Bob-omb Battlefield!
 */
public class PaintingPortalBlockEntity extends BlockEntity {
    public static final class Ripple {
        public final float u;
        public final float v;
        public final long startTimeMs;
        public final float strength;

        public Ripple(float u, float v, long startTimeMs, float strength) {
            this.u = u;
            this.v = v;
            this.startTimeMs = startTimeMs;
            this.strength = strength;
        }
    }

    private final List<Ripple> ripples = new ArrayList<>();
    private int proximityCooldown = 0;

    public PaintingPortalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.PAINTING_PORTAL_BE.get(), pos, state);
    }

    public boolean isBobombCourse() {
        return getBlockState().getBlock() instanceof PaintingPortalBlock p && p.isBobombCourse();
    }

    /** Half-width/height in blocks of the rendered liquid canvas (2.79 -> exact 1:1 614-unit SM64 Bob-omb Painting, 1.5 -> 3x3 in Overworld). */
    public float getCanvasHalfSize() {
        return isBobombCourse() ? 2.79f : 1.5f;
    }

    public void addRipple(float u, float v, float strength) {
        long now = System.currentTimeMillis();
        ripples.add(new Ripple(Mth.clamp(u, 0.0f, 1.0f), Mth.clamp(v, 0.0f, 1.0f), now, strength));
        if (ripples.size() > 12) {
            ripples.remove(0);
        }
    }

    public List<Ripple> getActiveRipples(long nowMs) {
        Iterator<Ripple> it = ripples.iterator();
        while (it.hasNext()) {
            if (nowMs - it.next().startTimeMs > 2600L) {
                it.remove();
            }
        }
        return ripples;
    }

    @Override
    public AABB getRenderBoundingBox() {
        // Ensure 5x5 / 3x3 painting canvas never frustum-culls under Vanilla, Embeddium, or Oculus!
        return new AABB(worldPosition).inflate(4.5);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, PaintingPortalBlockEntity be) {
        if (!(state.getBlock() instanceof PaintingPortalBlock portalBlock)) {
            return;
        }
        Direction facing = state.getValue(PaintingPortalBlock.FACING);
        float half = be.getCanvasHalfSize();
        AABB canvasBox = computePortalAABB(pos, facing, half, be.isBobombCourse() ? 1.15 : 0.72);
        AABB senseBox = computePortalAABB(pos, facing, half + 0.4f, 2.6);

        if (level.isClientSide) {
            // Subtle local ripple whenever any player moves close to the liquid painting surface!
            if (be.proximityCooldown > 0) {
                be.proximityCooldown--;
            } else {
                List<Player> nearby = level.getEntitiesOfClass(Player.class, senseBox);
                for (Player p : nearby) {
                    if (p.getDeltaMovement().lengthSqr() > 0.004) {
                        float[] uv = projectToCanvasUV(pos, facing, half, p.position().add(0, p.getBbHeight() * 0.5, 0));
                        be.addRipple(uv[0], uv[1], 0.35f);
                        be.proximityCooldown = 6;
                        break;
                    }
                }
            }
            return;
        }

        // Server-side splash & warp detection
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        List<ServerPlayer> jumpers = serverLevel.getEntitiesOfClass(ServerPlayer.class, canvasBox);
        for (ServerPlayer player : jumpers) {
            if (!Sm64Warper.canWarpNow(player)) {
                continue;
            }
            Vec3 center = player.position().add(0, player.getBbHeight() * 0.5, 0);
            float[] uv = projectToCanvasUV(pos, facing, half, center);

            // Broadcast huge liquid splash wave to all nearby clients!
            Sm64Network.sendAround(serverLevel, pos, 48.0, new PaintingSplashPacket(pos, uv[0], uv[1], 1.45f));

            // Spray glistening liquid water/sparkle droplets outward along the painting normal!
            Vec3 out = Vec3.atLowerCornerOf(facing.getNormal()).scale(0.35);
            serverLevel.sendParticles(
                    ParticleTypes.SPLASH,
                    center.x + out.x, center.y, center.z + out.z,
                    42, 0.85, 0.85, 0.85, 0.25
            );
            serverLevel.sendParticles(
                    ParticleTypes.BUBBLE_POP,
                    center.x + out.x, center.y, center.z + out.z,
                    20, 0.7, 0.7, 0.7, 0.12
            );
            serverLevel.sendParticles(
                    ParticleTypes.END_ROD,
                    center.x + out.x, center.y, center.z + out.z,
                    18, 0.65, 0.65, 0.65, 0.08
            );

            serverLevel.playSound(null, pos, ModSounds.PAINTING_SPLASH.get(), SoundSource.BLOCKS, 1.0f, 1.0f);

            if (portalBlock.isBobombCourse()) {
                // Authentic 1996 SM64: jumping into the Bob-omb Painting opens the Course 1 Star Select Screen!
                Sm64Warper.markWarpCooldown(player);
                Sm64Warper.syncHudToPlayer(player, serverLevel);
                Sm64Network.sendToPlayer(player, new Sm64ActSelectPacket(Sm64ActSelectPacket.S2C_OPEN_STAR_SELECT, 0));
            } else {
                Sm64Warper.warpToZone(player, Sm64Dimension.Zone.COURTYARD, Sm64TransitionPacket.PAINTING_SPLASH);
            }
        }
    }

    private static AABB computePortalAABB(BlockPos pos, Direction facing, float halfSpan, double halfDepth) {
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.5;
        double cz = pos.getZ() + 0.5;
        if (facing.getAxis() == Direction.Axis.X) {
            return new AABB(cx - halfDepth, cy - halfSpan, cz - halfSpan, cx + halfDepth, cy + halfSpan, cz + halfSpan);
        }
        return new AABB(cx - halfSpan, cy - halfSpan, cz - halfDepth, cx + halfSpan, cy + halfSpan, cz + halfDepth);
    }

    public static float[] projectToCanvasUV(BlockPos pos, Direction facing, float halfSpan, Vec3 worldPos) {
        double dx = worldPos.x - (pos.getX() + 0.5);
        double dy = worldPos.y - (pos.getY() + 0.5);
        double dz = worldPos.z - (pos.getZ() + 0.5);
        double horiz = switch (facing) {
            case NORTH -> -dx;
            case SOUTH -> dx;
            case EAST -> -dz;
            case WEST -> dz;
            default -> dx;
        };
        float u = (float) ((horiz / (halfSpan * 2.0)) + 0.5);
        float v = (float) (0.5 - (dy / (halfSpan * 2.0)));
        return new float[]{Mth.clamp(u, 0.05f, 0.95f), Mth.clamp(v, 0.05f, 0.95f)};
    }
}
